package com.litapp.listen

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.litapp.data.Block
import com.litapp.data.Chapter
import com.litapp.data.ReaderManifest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class ListenDocument(
    val workId: String,
    val revisionId: Long,
    val blockCount: Long,
    val partial: Boolean,
    val pagesDone: Int,
    val pagesTotal: Int,
    val loadedBlocks: Map<Long, Block>?,
    val chapters: List<Chapter> = emptyList(),
    val languageTag: String = "en",
    val readerEpoch: Long = 0L,
    val loadBlock: (suspend (Long) -> Block?)? = null,
) {
    val partialIncomplete: Boolean
        get() = partial && pagesTotal > 0 && pagesDone < pagesTotal
    val completeCoverage: Boolean
        get() = blockCount > 0L && !partialIncomplete

    suspend fun blockAt(ordinal: Long): Block? {
        if (ordinal !in 0 until blockCount) return null
        loadedBlocks?.let { return it[ordinal] }
        return loadBlock?.invoke(ordinal)
    }

    fun hasOrdinal(ordinal: Long): Boolean =
        ordinal in 0 until blockCount && (loadedBlocks == null || ordinal in loadedBlocks)

    fun withBlocks(blocks: List<Block>): ListenDocument {
        val existing = loadedBlocks ?: return this
        val merged = LinkedHashMap<Long, Block>(existing.size + blocks.size)
        existing.forEach { (k, v) -> merged[k] = v }
        blocks.forEach { block -> if (block.ordinal !in merged) merged[block.ordinal] = block }
        return copy(loadedBlocks = merged)
    }
}

data class ListenActiveRange(
    val ordinal: Long,
    val startOffset: Int,
    val endOffset: Int,
)

sealed class ListenPlaybackEvent {
    data class Confirmed(
        val workId: String,
        val revisionId: Long,
        val readerEpoch: Long,
        val anchor: ListenAnchor,
        val segmentIndex: Int,
        val isEndOfParagraph: Boolean,
        val isEndOfPage: Boolean,
        val isEndOfChapter: Boolean,
        val completeRevision: Boolean,
        val completed: Boolean,
    ) : ListenPlaybackEvent()

    data class PositionChanged(
        val workId: String,
        val revisionId: Long,
        val readerEpoch: Long,
        val anchor: ListenAnchor,
    ) : ListenPlaybackEvent()

    data class Stopped(val workId: String, val revisionId: Long, val readerEpoch: Long) : ListenPlaybackEvent()
}

/**
 * Process-scoped playback runtime. One controller owns the active engine,
 * queue, timer, focus and service; Compose screens and the service only send
 * commands and observe state.
 */
object ListenPlaybackRuntime {
    @Volatile
    private var instance: ListenPlaybackController? = null

    fun controller(context: Context): ListenPlaybackController {
        instance?.let { return it }
        synchronized(this) {
            instance?.let { return it }
            return ListenPlaybackController(context.applicationContext).also { instance = it }
        }
    }

    fun existing(): ListenPlaybackController? = instance

    fun release(controller: ListenPlaybackController) {
        synchronized(this) {
            if (instance === controller) instance = null
        }
        controller.release()
    }
}

class ListenPlaybackController(
    context: Context,
    private val engineFactory: ListenSpeechEngineFactory = AndroidListenSpeechEngineFactory(context),
    private val routeMonitor: AndroidAudioRouteMonitor = AndroidAudioRouteMonitor(context),
    private val catalog: AndroidTtsCatalog = AndroidTtsCatalog(context),
    private val store: ListenPreferencesStore = ListenPreferencesStore(context),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val online: () -> Boolean = { listenDefaultOnline(context) },
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val initialPreferences = store.loadPreferences()
    val consent = MutableStateFlow(store.loadConsent())
    val preferences = MutableStateFlow(initialPreferences)
    val engines = MutableStateFlow<List<SpeechEngineInstall>>(emptyList())
    val discovering = MutableStateFlow(false)
    val state = MutableStateFlow(
        ListenPlaybackState(
            follow = initialPreferences.follow,
            headphonesOnly = initialPreferences.headphonesOnly,
        ),
    )
    val activeRange = MutableStateFlow<ListenActiveRange?>(null)
    val timer = MutableStateFlow(stopTimerState())
    val timerRemainingMs = MutableStateFlow<Long?>(null)
    val events = MutableSharedFlow<ListenPlaybackEvent>(extraBufferCapacity = 32)

    private var document: ListenDocument? = null
    private var segments: List<SpeechSegment> = emptyList()
    private var segmentIndex: Int? = null
    private var confirmedSegmentIndex: Int? = null
    private var generation = 0L
    private var currentRoute: SpeechRoute? = null
    private var currentEngine: ListenSpeechEngine? = null
    private var engineReady = false
    private var pendingUtteranceId: String? = null
    private var engineInitJob: Job? = null
    private var audioTimeoutJob: Job? = null
    private var segmentTimeoutJob: Job? = null
    private var timerJob: Job? = null
    private var timerState = ListenTimerState()
    private var excludedRouteKeys: Set<String> = emptySet()
    private var attemptedRouteKeys: Set<String> = emptySet()
    private var discoveryAttempted = false
    private var discoveredLocaleTag: String? = null
    private var pendingDiscoveryLocaleTag: String? = null
    private var discoveryCallbacks = mutableListOf<(List<SpeechEngineInstall>) -> Unit>()
    private var focusHeld = false
    private var previewGeneration = 0L
    private var previewEngine: ListenSpeechEngine? = null
    private var previewTimeoutJob: Job? = null
    private var previewUtteranceId: String? = null
    private var previewCallback: ((Boolean, String?) -> Unit)? = null
    private var routeMonitorListener: ((AudioOutputState) -> Unit)? = null

    private val focusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener { change -> mainHandler.post { onFocusChange(change) } }
            .build()

    init {
        routeMonitorListener = { output -> onRouteChanged(output) }
        routeMonitorListener?.let { routeMonitor.start(it) }
    }

    fun discoverEngines(
        force: Boolean = false,
        localeTag: String? = null,
        onDone: ((List<SpeechEngineInstall>) -> Unit)? = null,
    ) {
        if (onDone != null) discoveryCallbacks += onDone
        if (discovering.value) return
        if (discoveryAttempted && !force && engines.value.isNotEmpty()) {
            finishDiscovery(engines.value)
            return
        }
        discovering.value = true
        discoveryAttempted = true
        pendingDiscoveryLocaleTag = localeTag ?: discoveredLocaleTag
        catalog.discover(localeTag) { found ->
            mainHandler.post {
                engines.value = found
                discoveredLocaleTag = pendingDiscoveryLocaleTag
                discovering.value = false
                finishDiscovery(found)
            }
        }
    }

    private fun finishDiscovery(found: List<SpeechEngineInstall>) {
        val callbacks = discoveryCallbacks.toList()
        discoveryCallbacks.clear()
        callbacks.forEach { it(found) }
        if (state.value.status == ListenPlaybackStatus.Preparing && currentEngine == null) {
            // Discovery was requested before the first attempt; continue the pending start once.
            val doc = document
            val idx = segmentIndex
            if (doc != null && idx != null) beginAttempt(preferred = currentRoute)
        }
    }

    fun applyConsentChoice(choice: ListenConsentChoice) {
        setConsent(applyConsentChoice(consent.value, choice))
    }

    fun setConsent(value: ListenConsentState) {
        consent.value = value
        store.saveConsent(value)
        val active = currentRoute
        if (state.value.isActive && active != null && !isRouteAuthorized(active, value)) {
            stopForPrivacy(if (value.localOnly && active.networkRequired) ListenPauseReason.ConsentRevoked else ListenPauseReason.ConsentRevoked)
        }
    }

    fun approveEngine(enginePackage: String) = setConsent(approveEngine(consent.value, enginePackage))
    fun revokeEngine(enginePackage: String) = setConsent(revokeEngine(consent.value, enginePackage))
    fun setNetworkApproval(enginePackage: String, approved: Boolean) =
        setConsent(setNetworkApproval(consent.value, enginePackage, approved))
    fun setLocalOnly(localOnly: Boolean) = setConsent(setLocalOnly(consent.value, localOnly))

    fun updateRouteEntries(localeTag: String, entries: List<ListenPreferenceEntry>) {
        val normalized = normalizeLocaleTag(localeTag)
        val updated = preferences.value.copy(
            routesByLanguage = preferences.value.routesByLanguage + (normalized to entries),
        )
        preferences.value = updated
        store.savePreferences(updated)
        pauseForSettingsChange()
    }

    fun resetRoutePreferences(localeTag: String) {
        val normalized = normalizeLocaleTag(localeTag)
        val updated = preferences.value.copy(routesByLanguage = preferences.value.routesByLanguage - normalized)
        preferences.value = updated
        store.savePreferences(updated)
        pauseForSettingsChange()
    }

    private fun pauseForSettingsChange() {
        if (!state.value.isActive) return
        pauseSession(
            ListenPauseReason.User,
            "Voice settings changed. Tap Play to restart.",
            stopService = true,
        )
        currentRoute = null
    }

    fun setRate(rate: Float) {
        val updated = preferences.value.copy(rate = rate.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.5f) ?: 1f)
        updatePreferences(updated)
        restartActiveSegmentIfSpeaking()
    }

    fun setPitch(pitch: Float) {
        val updated = preferences.value.copy(pitch = pitch.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1f)
        updatePreferences(updated)
        restartActiveSegmentIfSpeaking()
    }

    fun setFollow(follow: Boolean) {
        val updated = preferences.value.copy(follow = follow)
        updatePreferences(updated)
        updateState { it.copy(follow = follow) }
    }

    fun setHeadphonesOnly(enabled: Boolean) {
        val updated = preferences.value.copy(headphonesOnly = enabled)
        updatePreferences(updated)
        updateState { it.copy(headphonesOnly = enabled) }
        if (enabled && (state.value.isActive || state.value.status == ListenPlaybackStatus.Preparing)) {
            val result = evaluateHeadphonesOnly(true, routeMonitor.currentOutput())
            if (result != HeadphonePolicyResult.Allowed) {
                stopForPrivacy(
                    if (result == HeadphonePolicyResult.BlockedUncertain) {
                        ListenPauseReason.RouteUncertain
                    } else {
                        ListenPauseReason.HeadphonesLost
                    },
                )
            }
        }
    }

    fun setTimer(option: ListenTimerOption) {
        val noSession = state.value.workId == null && !state.value.isActive
        if (noSession) {
            // Store a pre-start choice without ticking until a story actually starts.
            timerState = if (option == ListenTimerOption.Off) {
                stopTimerState()
            } else {
                ListenTimerState(option = option, deadlineElapsedMs = null, running = true)
            }
            timer.value = timerState
            timerRemainingMs.value = null
            timerJob?.cancel()
            timerJob = null
            return
        }
        timerState = startTimer(option, SystemClock.elapsedRealtime())
        timer.value = timerState
        if (option == ListenTimerOption.Off || timerState.deadlineElapsedMs == null) {
            timerRemainingMs.value = null
            timerJob?.cancel()
            timerJob = null
            return
        }
        startTimerTicker()
    }

    private fun updatePreferences(updated: ListenPreferences) {
        preferences.value = updated
        store.savePreferences(updated)
    }



    fun start(document: ListenDocument, anchor: ListenAnchor) {
        val preservedTimer = timerState
        stopInternal(notify = false)
        this.document = document
        segments = emptyList()
        segmentIndex = null
        confirmedSegmentIndex = null
        excludedRouteKeys = emptySet()
        attemptedRouteKeys = emptySet()
        currentRoute = null
        activeRange.value = null
        timerState = if (preservedTimer.option == ListenTimerOption.Off) {
            stopTimerState()
        } else if (preservedTimer.running && preservedTimer.deadlineElapsedMs != null) {
            preservedTimer
        } else {
            startTimer(preservedTimer.option, SystemClock.elapsedRealtime())
        }
        timer.value = timerState
        timerRemainingMs.value = null
        timerJob?.cancel()
        timerJob = null
        if (timerState.option != ListenTimerOption.Off && timerState.deadlineElapsedMs != null) {
            startTimerTicker()
        }
        val token = ++generation
        state.value = state.value.copy(
            status = ListenPlaybackStatus.Preparing,
            pauseReason = null,
            workId = document.workId,
            revisionId = document.revisionId,
            segmentIndex = null,
            segmentOrdinal = anchor.ordinal,
            segmentOffset = anchor.utf16Offset.coerceAtLeast(0L).toInt(),
            confirmedSegmentIndex = null,
            routeKey = null,
            attemptedRouteKeys = emptySet(),
            excludedRouteKeys = emptySet(),
            lastFallbackReason = null,
            message = "Preparing narration.",
            follow = preferences.value.follow,
            headphonesOnly = preferences.value.headphonesOnly,
        )
        if (preferences.value.headphonesOnly) {
            val policy = evaluateHeadphonesOnly(true, routeMonitor.currentOutput())
            if (policy != HeadphonePolicyResult.Allowed) {
                pauseSession(
                    if (policy == HeadphonePolicyResult.BlockedUncertain) ListenPauseReason.RouteUncertain
                    else ListenPauseReason.HeadphonesLost,
                    stopService = true,
                )
                return
            }
        }
        scope.launch {
            val prepared = prepareStartIndex(document, anchor, token)
            if (token != generation || this@ListenPlaybackController.document !== document) return@launch
            when (prepared) {
                null -> pauseSession(ListenPauseReason.Gap, "This passage isn't loaded yet.", stopService = true)
                PreparedStart.End -> completeSession(anchor = ListenAnchor(anchor.ordinal, anchor.utf16Offset.coerceAtLeast(0L)))
                is PreparedStart.Ready -> {
                    segmentIndex = prepared.index
                    confirmedSegmentIndex = null
                    state.value = state.value.copy(segmentIndex = prepared.index)
                    activeRange.value = rangeForSegment(segments[prepared.index])
                    beginAttempt(preferred = null)
                }
            }
        }
    }

    private sealed class PreparedStart {
        data class Ready(val index: Int) : PreparedStart()
        object End : PreparedStart()
    }

    private suspend fun prepareStartIndex(document: ListenDocument, anchor: ListenAnchor, token: Long): PreparedStart? {
        val fromOrdinal = anchor.ordinal
        if (fromOrdinal !in 0 until document.blockCount) {
            return if (document.completeCoverage && fromOrdinal >= document.blockCount) PreparedStart.End else null
        }
        var ordinal = fromOrdinal
        var requested = anchor
        var guard = 0
        while (ordinal in 0 until document.blockCount && guard < 16) {
            guard += 1
            val block = withContext(Dispatchers.IO) { runCatching { document.blockAt(ordinal) }.getOrNull() }
                ?: return null
            val blockSegments = segmentBlock(block)
            if (blockSegments.isEmpty()) {
                ordinal += 1
                requested = ListenAnchor(ordinal, 0L)
                continue
            }
            val index = findSegmentIndexForAnchor(blockSegments, requested)
            if (index != null) {
                if (token == generation) segments = blockSegments
                return PreparedStart.Ready(index)
            }
            ordinal += 1
            requested = ListenAnchor(ordinal, 0L)
        }
        return if (document.completeCoverage && ordinal >= document.blockCount) PreparedStart.End else null
    }

    private fun beginAttempt(preferred: SpeechRoute?) {
        val doc = document ?: return
        val index = segmentIndex ?: return
        if (index !in segments.indices) return
        if (preferences.value.headphonesOnly) {
            val policy = evaluateHeadphonesOnly(true, routeMonitor.currentOutput())
            if (policy != HeadphonePolicyResult.Allowed) {
                pauseSession(
                    if (policy == HeadphonePolicyResult.BlockedUncertain) ListenPauseReason.RouteUncertain
                    else ListenPauseReason.HeadphonesLost,
                    stopService = true,
                )
                return
            }
        }
        if (!requestAudioFocus()) {
            pauseSession(ListenPauseReason.FocusDenied, stopService = true)
            return
        }
        if (!discoveryAttempted || discoveredLocaleTag != doc.languageTag) {
            state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Checking installed voices.")
            if (!discovering.value) {
                discoverEngines(
                    force = discoveryAttempted,
                    localeTag = doc.languageTag,
                )
            }
            return
        }
        val candidates = resolveRouteCandidates(
            localeTag = doc.languageTag,
            engines = engines.value,
            consent = consent.value,
            preferences = preferences.value,
            offline = !online(),
        )
        val usable = usableRouteCandidates(candidates)
            .filter { routeKey(it.route) !in excludedRouteKeys }
        val preferredKey = preferred?.let(::routeKey)
        val chosen = usable.firstOrNull { preferredKey != null && routeKey(it.route) == preferredKey }
            ?: usable.firstOrNull()
        if (chosen == null) {
            val reason = exhaustedMessage(candidates)
            pauseSession(ListenPauseReason.EngineExhausted, reason, stopService = true)
            return
        }
        startCandidate(chosen.route, doc, index)
    }

    private fun startCandidate(route: SpeechRoute, doc: ListenDocument, index: Int) {
        if (preferences.value.headphonesOnly) {
            val policy = evaluateHeadphonesOnly(true, routeMonitor.currentOutput())
            if (policy != HeadphonePolicyResult.Allowed) {
                pauseSession(
                    if (policy == HeadphonePolicyResult.BlockedUncertain) ListenPauseReason.RouteUncertain
                    else ListenPauseReason.HeadphonesLost,
                    privacyMessage(
                        if (policy == HeadphonePolicyResult.BlockedUncertain) ListenPauseReason.RouteUncertain
                        else ListenPauseReason.HeadphonesLost,
                    ),
                    stopService = true,
                )
                return
            }
        }
        if (!requestAudioFocus()) {
            pauseSession(ListenPauseReason.FocusDenied, privacyMessage(ListenPauseReason.FocusDenied), stopService = true)
            return
        }
        val token = ++generation
        cancelAttemptJobs()
        shutdownCurrentEngine()
        currentRoute = route
        engineReady = false
        pendingUtteranceId = null
        attemptedRouteKeys = attemptedRouteKeys + routeKey(route)
        state.value = state.value.copy(
            status = ListenPlaybackStatus.Preparing,
            pauseReason = null,
            routeKey = routeKey(route),
            segmentIndex = index,
            segmentOrdinal = segments.getOrNull(index)?.ordinal,
            segmentOffset = segments.getOrNull(index)?.startOffset ?: 0,
            attemptedRouteKeys = attemptedRouteKeys,
            excludedRouteKeys = excludedRouteKeys,
            message = "Starting ${route.engineLabel} (${if (route.networkRequired) "online voice" else "local voice"}).",
            follow = preferences.value.follow,
            headphonesOnly = preferences.value.headphonesOnly,
        )
        activeRange.value = segments.getOrNull(index)?.let(::rangeForSegment)
        ListenPlaybackService.ensureStarted(appContext)
        val engine = engineFactory.create()
        currentEngine = engine
        val listener = object : ListenSpeechEngine.Listener {
            override fun onInit(result: SpeechEngineInitResult) {
                if (token != generation || currentEngine !== engine) return
                engineInitJob?.cancel()
                engineInitJob = null
                if (result != SpeechEngineInitResult.Ready) {
                    handleAttemptFailure(route, SpeechEngineError.InitFailed, token)
                    return
                }
                engineReady = true
                speakSegment(engine, route, index, token)
            }

            override fun onStart(utteranceId: String) {
                if (token != generation || currentEngine !== engine || utteranceId != pendingUtteranceId) return
                audioTimeoutJob?.cancel()
                audioTimeoutJob = null
                if (state.value.status == ListenPlaybackStatus.Preparing) {
                    state.value = state.value.copy(status = ListenPlaybackStatus.Playing, message = null)
                }
            }

            override fun onDone(utteranceId: String) {
                if (token != generation || currentEngine !== engine || utteranceId != pendingUtteranceId) return
                handleSegmentDone(engine, route, index, token)
            }

            override fun onError(utteranceId: String, error: SpeechEngineError) {
                if (token != generation || currentEngine !== engine || utteranceId != pendingUtteranceId) return
                handleAttemptFailure(route, error, token)
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                // Stop is an explicit cancellation path; never treat it as a provider failure.
            }
        }
        engineInitJob = scope.launch {
            delay(ENGINE_INIT_TIMEOUT_MS)
            if (token == generation && currentEngine === engine && !engineReady) {
                handleAttemptFailure(route, SpeechEngineError.InitFailed, token)
            }
        }
        engine.initialize(route.enginePackage, listener)
    }

    private fun speakSegment(engine: ListenSpeechEngine, route: SpeechRoute, index: Int, token: Long) {
        val segment = segments.getOrNull(index) ?: return
        cancelAudioTimeouts()
        pendingUtteranceId = "lit-$token-${routeKey(route).hashCode()}-$index"
        activeRange.value = rangeForSegment(segment)
        state.value = state.value.copy(
            segmentIndex = index,
            segmentOrdinal = segment.ordinal,
            segmentOffset = segment.startOffset,
            routeKey = routeKey(route),
        )
        val utteranceId = pendingUtteranceId ?: return
        val request = SpeechRequest(
            text = segment.text,
            utteranceId = utteranceId,
            route = route,
            rate = preferences.value.rate,
            pitch = preferences.value.pitch,
        )
        engine.speak(request)
        audioTimeoutJob = scope.launch {
            delay(FIRST_AUDIO_TIMEOUT_MS)
            if (token == generation && pendingUtteranceId == utteranceId &&
                state.value.status != ListenPlaybackStatus.Playing
            ) {
                handleAttemptFailure(route, SpeechEngineError.SpeakFailed, token)
            }
        }
        segmentTimeoutJob = scope.launch {
            val timeout = segmentTimeoutMs(segment.text.length, preferences.value.rate) ?: 30_000L
            delay(timeout)
            if (token == generation && pendingUtteranceId == utteranceId) {
                handleAttemptFailure(route, SpeechEngineError.SpeakFailed, token)
            }
        }
    }

    private fun handleSegmentDone(engine: ListenSpeechEngine, route: SpeechRoute, index: Int, token: Long) {
        if (token != generation) return
        cancelAttemptTimeouts()
        pendingUtteranceId = null
        confirmedSegmentIndex = index
        val segment = segments.getOrNull(index) ?: return
        val nextKnown = segments.getOrNull(index + 1)?.takeIf { next ->
            (next.ordinal == segment.ordinal && next.indexInBlock == segment.indexInBlock + 1) ||
                (next.ordinal == segment.ordinal + 1 && next.indexInBlock == 0)
        }
        val anchor = when {
            nextKnown != null -> confirmedAnchorAfterSegment(segment, nextKnown)
            segment.ordinal + 1 < (document?.blockCount ?: 0L) -> ListenAnchor(segment.ordinal + 1, 0L)
            else -> confirmedAnchorAfterSegment(segment, null)
        }
        val boundary = boundaryFlags(segment)
        val completeRevision = document?.completeCoverage == true
        val isLastSegment = when {
            nextKnown != null -> false
            segment.ordinal + 1 < (document?.blockCount ?: 0L) -> false
            else -> true
        }
        events.tryEmit(
            ListenPlaybackEvent.Confirmed(
                workId = document?.workId.orEmpty(),
                revisionId = document?.revisionId ?: 0L,
                readerEpoch = document?.readerEpoch ?: 0L,
                anchor = anchor,
                segmentIndex = index,
                isEndOfParagraph = segment.isParagraphEnd,
                isEndOfPage = boundary.first,
                isEndOfChapter = boundary.second,
                completeRevision = completeRevision,
                completed = isLastSegment && completeRevision,
            ),
        )
        attemptedRouteKeys = emptySet()
        val nextResumeIndex = if (nextKnown != null) index + 1 else null
        updateState {
            it.copy(
                status = ListenPlaybackStatus.Playing,
                confirmedSegmentIndex = index,
                attemptedRouteKeys = emptySet(),
                segmentIndex = nextResumeIndex,
                segmentOrdinal = segment.ordinal,
                segmentOffset = segment.startOffset,
            )
        }
        if (timerStopBoundary(timerState.option, segment.isParagraphEnd, boundary.first, boundary.second) ||
            timerExpired(timerState, SystemClock.elapsedRealtime())
        ) {
            segmentIndex = nextResumeIndex
            pauseSession(ListenPauseReason.Timer, stopService = true)
            return
        }
        val doc = document
        if (doc == null) {
            completeSession(anchor)
            return
        }
        if (nextKnown == null) {
            // The next segment may be on the next block; release this engine before loading.
            shutdownEngineOnly()
            val advanceToken = ++generation
            activeRange.value = null
            state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Loading the next passage.")
            scope.launch {
                val nextIndex = advanceToNextIndex(index, advanceToken)
                if (advanceToken != generation) return@launch
                when (nextIndex) {
                    null -> {
                        segmentIndex = null
                        if (doc.completeCoverage) {
                            completeSession(anchor)
                        } else {
                            pauseSession(ListenPauseReason.Gap, "Paused while the next passage loads.", stopService = true)
                        }
                    }
                    is NextIndex.Gap -> {
                        segmentIndex = null
                        pauseSession(ListenPauseReason.Gap, "Paused while the next passage loads.", stopService = true)
                    }
                    is NextIndex.End -> {
                        segmentIndex = null
                        completeSession(anchor)
                    }
                    is NextIndex.Ready -> {
                        segmentIndex = nextIndex.index
                        confirmedSegmentIndex = index
                        state.value = state.value.copy(segmentIndex = nextIndex.index, confirmedSegmentIndex = index)
                        activeRange.value = segments.getOrNull(nextIndex.index)?.let(::rangeForSegment)
                        beginAttempt(preferred = route)
                    }
                }
            }
        } else {
            val nextIndex = index + 1
            ++generation
            cancelAttemptJobs()
            shutdownEngineOnly()
            segmentIndex = nextIndex
            state.value = state.value.copy(segmentIndex = nextIndex, status = ListenPlaybackStatus.Playing)
            activeRange.value = segments.getOrNull(nextIndex)?.let(::rangeForSegment)
            beginAttempt(preferred = route)
        }
    }

    private sealed class NextIndex {
        data class Ready(val index: Int) : NextIndex()
        object Gap : NextIndex()
        object End : NextIndex()
    }

    private suspend fun advanceToNextIndex(currentIndex: Int, token: Long): NextIndex? {
        val doc = document ?: return null
        val current = segments.getOrNull(currentIndex) ?: return null
        var ordinal = current.ordinal + 1
        if (ordinal >= doc.blockCount) {
            return if (doc.completeCoverage) NextIndex.End else NextIndex.Gap
        }
        var guard = 0
        while (ordinal in 0 until doc.blockCount && guard < 16) {
            guard += 1
            val existingIndex = segments.indexOfFirst { it.ordinal == ordinal }
            if (existingIndex >= 0) return NextIndex.Ready(existingIndex)
            val block = withContext(Dispatchers.IO) { runCatching { doc.blockAt(ordinal) }.getOrNull() }
                ?: return NextIndex.Gap
            val newSegments = segmentBlock(block)
            if (newSegments.isEmpty()) {
                ordinal += 1
                continue
            }
            if (token != generation) return null
            val start = segments.size
            segments = segments + newSegments
            return NextIndex.Ready(start)
        }
        return if (doc.completeCoverage && ordinal >= doc.blockCount) NextIndex.End else NextIndex.Gap
    }

    private fun handleAttemptFailure(route: SpeechRoute, error: SpeechEngineError, token: Long) {
        if (token != generation) return
        val doc = document ?: return
        val failedKey = routeKey(route)
        cancelAttemptJobs()
        shutdownCurrentEngine()
        pendingUtteranceId = null
        engineReady = false
        excludedRouteKeys = excludedRouteKeys + failedKey
        // A stale callback from the old engine can never reach here after the generation bump.
        ++generation
        val candidates = resolveRouteCandidates(
            doc.languageTag,
            engines.value,
            consent.value,
            preferences.value,
            offline = !online(),
        )
        val orderedKeys = usableRouteCandidates(candidates).map { routeKey(it.route) }
        val decision = planFailover(
            orderedUsableRouteKeys = orderedKeys,
            attemptedRouteKeys = attemptedRouteKeys,
            excludedRouteKeys = excludedRouteKeys - failedKey,
            failedRouteKey = failedKey,
        )
        val nextRoute = decision.nextRouteKey?.let { key ->
            usableRouteCandidates(candidates).firstOrNull { routeKey(it.route) == key }?.route
        }
        val failureLabel = failureReasonLabel(route, error)
        if (decision.exhausted || nextRoute == null) {
            updateState {
                it.copy(
                    excludedRouteKeys = excludedRouteKeys,
                    lastFallbackReason = failureLabel,
                )
            }
            pauseSession(
                ListenPauseReason.EngineExhausted,
                "No approved voice remains available. Retry or choose a voice.",
                stopService = true,
            )
            return
        }
        val index = segmentIndex
        if (index == null || index !in segments.indices) {
            pauseSession(ListenPauseReason.EngineExhausted, "No approved voice remains available.", stopService = true)
            return
        }
        // The token is incremented by startCandidate; record the reason for the selected fallback.
        attemptedRouteKeys = attemptedRouteKeys + routeKey(nextRoute)
        state.value = state.value.copy(
            excludedRouteKeys = excludedRouteKeys,
            lastFallbackReason = "$failureLabel Switched to ${nextRoute.engineLabel}.",
            message = "Switched to ${nextRoute.engineLabel}.",
        )
        startCandidate(nextRoute, doc, index)
    }

    private fun failureReasonLabel(route: SpeechRoute, error: SpeechEngineError): String {
        val label = route.engineLabel
        return when (error) {
            SpeechEngineError.Network -> "$label lost its network voice."
            SpeechEngineError.VoiceUnavailable -> "$label's voice is unavailable."
            SpeechEngineError.EngineMismatch -> "$label could not confirm the selected voice."
            SpeechEngineError.SpeakFailed -> "$label could not speak this sentence."
            SpeechEngineError.InitFailed -> "$label could not start."
            SpeechEngineError.Audio -> "$label reported an audio error."
            SpeechEngineError.Stopped -> "$label stopped."
            SpeechEngineError.Unknown -> "$label failed."
        }
    }

    fun pause() {
        if (!state.value.isActive && state.value.status != ListenPlaybackStatus.Preparing) return
        pauseSession(ListenPauseReason.User, message = null, stopService = false)
    }

    /** Explicit host-driven pause for challenge, access loss, revision change, or network loss. */
    fun pauseForReason(reason: ListenPauseReason, message: String? = null) {
        if (state.value.workId == null) return
        if (!state.value.isActive && state.value.status != ListenPlaybackStatus.Preparing &&
            state.value.status != ListenPlaybackStatus.Gap
        ) return
        pauseSession(reason, message ?: privacyMessage(reason), stopService = true)
    }

    fun onNetworkChanged(online: Boolean) {
        if (online) return
        if (currentRoute?.networkRequired == true && state.value.isActive) {
            pauseSession(ListenPauseReason.NetworkLost, privacyMessage(ListenPauseReason.NetworkLost), stopService = true)
        }
    }

    fun release() {
        stopInternal(notify = false)
        cancelPreview()
        routeMonitorListener?.let { routeMonitor.stop(it) }
        routeMonitorListener = null
        scope.cancel()
    }

    fun resume() {
        val currentStatus = state.value.status
        if (currentStatus == ListenPlaybackStatus.Gap) {
            retry()
            return
        }
        if (currentStatus != ListenPlaybackStatus.Paused &&
            currentStatus != ListenPlaybackStatus.PausedForPrivacy &&
            currentStatus != ListenPlaybackStatus.PausedForFocus
        ) return
        val doc = document ?: return
        if (segmentIndex == null) {
            // Paused after a confirmed segment at a gap; advance first if possible.
            val confirmed = confirmedSegmentIndex
            if (confirmed != null) {
                val retryToken = ++generation
                state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Preparing narration.")
                scope.launch {
                    val next = advanceToNextIndex(confirmed, retryToken)
                    if (retryToken != generation) return@launch
                    when (next) {
                        is NextIndex.Ready -> {
                            segmentIndex = next.index
                            beginAttempt(preferred = currentRoute)
                        }
                        else -> pauseSession(
                            ListenPauseReason.Gap,
                            if (next is NextIndex.End && doc.completeCoverage) "End of story reached."
                            else "Paused while the next passage loads.",
                            stopService = true,
                        )
                    }
                }
                return
            }
            return
        }
        if (!requestAudioFocus()) {
            pauseSession(ListenPauseReason.FocusDenied, stopService = true)
            return
        }
        state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Preparing narration.", pauseReason = null)
        beginAttempt(preferred = currentRoute)
    }

    fun retry() {
        val doc = document ?: return
        val idx = segmentIndex
        excludedRouteKeys = resetFailoverForUserRetry()
        attemptedRouteKeys = resetFailoverForUserRetry()
        updateState { it.copy(excludedRouteKeys = emptySet(), attemptedRouteKeys = emptySet(), lastFallbackReason = null) }
        if (idx == null) {
            val confirmed = confirmedSegmentIndex
            if (confirmed != null) {
                val token = ++generation
                state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Preparing narration.")
                scope.launch {
                    val next = advanceToNextIndex(confirmed, token)
                    if (token != generation) return@launch
                    when (next) {
                        is NextIndex.Ready -> {
                            segmentIndex = next.index
                            beginAttempt(preferred = currentRoute)
                        }
                        else -> pauseSession(
                            ListenPauseReason.Gap,
                            if (next is NextIndex.End && doc.completeCoverage) "End of story reached."
                            else "Paused while the next passage loads.",
                            stopService = true,
                        )
                    }
                }
                return
            }
            // Initial gap before any segment was confirmed: re-prepare from the saved passage anchor.
            val anchor = ListenAnchor(
                state.value.segmentOrdinal ?: 0L,
                (state.value.segmentOffset ?: 0).toLong().coerceAtLeast(0L),
            )
            val token = ++generation
            state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Preparing narration.", pauseReason = null)
            scope.launch {
                val prepared = prepareStartIndex(doc, anchor, token)
                if (token != generation) return@launch
                when (prepared) {
                    null -> pauseSession(ListenPauseReason.Gap, "This passage isn't loaded yet.", stopService = true)
                    PreparedStart.End -> completeSession(anchor)
                    is PreparedStart.Ready -> {
                        segmentIndex = prepared.index
                        confirmedSegmentIndex = null
                        state.value = state.value.copy(segmentIndex = prepared.index, segmentOrdinal = segments[prepared.index].ordinal, segmentOffset = segments[prepared.index].startOffset)
                        activeRange.value = rangeForSegment(segments[prepared.index])
                        beginAttempt(preferred = currentRoute)
                    }
                }
            }
            return
        }
        if (!requestAudioFocus()) {
            pauseSession(ListenPauseReason.FocusDenied, stopService = true)
            return
        }
        state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Preparing narration.", pauseReason = null)
        beginAttempt(preferred = currentRoute)
    }

    fun stop() {
        stopInternal(notify = true)
    }

    private fun stopInternal(notify: Boolean) {
        cancelPreview()
        val workId = document?.workId
        val revisionId = document?.revisionId ?: 0L
        val readerEpoch = document?.readerEpoch ?: 0L
        generation += 1
        cancelAttemptJobs()
        shutdownCurrentEngine()
        abandonAudioFocus()
        timerJob?.cancel()
        timerJob = null
        timerState = stopTimerState()
        timer.value = timerState
        timerRemainingMs.value = null
        activeRange.value = null
        document = null
        segments = emptyList()
        segmentIndex = null
        confirmedSegmentIndex = null
        currentRoute = null
        excludedRouteKeys = emptySet()
        attemptedRouteKeys = emptySet()
        state.value = ListenPlaybackState(
            follow = preferences.value.follow,
            headphonesOnly = preferences.value.headphonesOnly,
        )
        ListenPlaybackService.stopService(appContext)
        if (notify && workId != null) {
            events.tryEmit(ListenPlaybackEvent.Stopped(workId, revisionId, readerEpoch))
        }
    }

    private fun pauseSession(reason: ListenPauseReason, message: String? = null, stopService: Boolean) {
        generation += 1
        cancelAttemptJobs()
        shutdownCurrentEngine()
        abandonAudioFocus()
        activeRange.value = if (reason == ListenPauseReason.User || reason == ListenPauseReason.FocusLost ||
            reason == ListenPauseReason.FocusDenied
        ) {
            segmentIndex?.let { idx -> segments.getOrNull(idx)?.let(::rangeForSegment) }
        } else null
        if (reason == ListenPauseReason.Timer || reason == ListenPauseReason.ContentInvalidated ||
            reason == ListenPauseReason.ConsentRevoked || reason == ListenPauseReason.RevisionChanged ||
            reason == ListenPauseReason.AccessLost
        ) {
            timerJob?.cancel()
            timerJob = null
            timerState = stopTimerState()
            timer.value = timerState
            timerRemainingMs.value = null
        }
        val base = state.value.copy(
            confirmedSegmentIndex = confirmedSegmentIndex,
            excludedRouteKeys = excludedRouteKeys,
            attemptedRouteKeys = attemptedRouteKeys,
            segmentIndex = segmentIndex,
            segmentOrdinal = segmentIndex?.let { segments.getOrNull(it)?.ordinal } ?: state.value.segmentOrdinal,
            segmentOffset = segmentIndex?.let { segments.getOrNull(it)?.startOffset } ?: state.value.segmentOffset,
        )
        state.value = stateAfterStop(base, reason, message)
        if (reason == ListenPauseReason.ContentInvalidated || reason == ListenPauseReason.ConsentRevoked) {
            document = null
            segments = emptyList()
            segmentIndex = null
            confirmedSegmentIndex = null
            currentRoute = null
            excludedRouteKeys = emptySet()
            attemptedRouteKeys = emptySet()
        }
        if (stopService) ListenPlaybackService.stopService(appContext)
    }

    private fun stopForPrivacy(reason: ListenPauseReason) {
        pauseSession(reason, privacyMessage(reason), stopService = true)
    }

    private fun completeSession(anchor: ListenAnchor) {
        val doc = document
        generation += 1
        cancelAttemptJobs()
        shutdownCurrentEngine()
        abandonAudioFocus()
        timerJob?.cancel()
        timerJob = null
        timerState = stopTimerState()
        timer.value = timerState
        timerRemainingMs.value = null
        activeRange.value = null
        segmentIndex = null
        state.value = state.value.copy(
            status = ListenPlaybackStatus.Completed,
            pauseReason = null,
            message = "Narration complete.",
            segmentOrdinal = anchor.ordinal,
            segmentOffset = anchor.utf16Offset.coerceAtLeast(0L).toInt(),
            confirmedSegmentIndex = confirmedSegmentIndex,
        )
        ListenPlaybackService.stopService(appContext)
    }

    fun nextSentence() = seekRelative(1, paragraph = false)
    fun previousSentence() = seekRelative(-1, paragraph = false)
    fun nextParagraph() = seekRelative(1, paragraph = true)
    fun previousParagraph() = seekRelative(-1, paragraph = true)

    private fun seekRelative(direction: Int, paragraph: Boolean) {
        val doc = document ?: return
        if (state.value.status == ListenPlaybackStatus.Completed ||
            state.value.status == ListenPlaybackStatus.Idle ||
            state.value.status == ListenPlaybackStatus.Gap
        ) return
        val current = segmentIndex
        if (current == null) {
            val confirmed = confirmedSegmentIndex ?: return
            if (direction < 0) {
                applySeek(doc, confirmed)
                return
            }
            // Advance from the last confirmed segment; never wrap to the story start.
            val token = ++generation
            cancelAttemptJobs()
            shutdownCurrentEngine()
            pendingUtteranceId = null
            activeRange.value = null
            state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Loading the next passage.")
            scope.launch {
                val next = advanceToNextIndex(confirmed, token)
                if (token != generation) return@launch
                val lastAnchor = segments.getOrNull(confirmed)?.let { confirmedAnchorAfterSegment(it, null) }
                    ?: ListenAnchor(0L, 0L)
                when (next) {
                    is NextIndex.Ready -> applySeek(doc, next.index)
                    is NextIndex.Gap, null -> pauseSession(
                        ListenPauseReason.Gap,
                        "Paused while the next passage loads.",
                        stopService = true,
                    )
                    is NextIndex.End -> {
                        events.tryEmit(
                            ListenPlaybackEvent.PositionChanged(doc.workId, doc.revisionId, doc.readerEpoch, lastAnchor),
                        )
                        completeSession(lastAnchor)
                    }
                }
            }
            return
        }
        val target = if (paragraph) {
            if (direction > 0) nextParagraphStartIndex(segments, current)
            else previousParagraphStartIndex(segments, current)
        } else {
            nextControlSegment(current, direction, segments.size)
        }
        if (target == null) {
            if (direction > 0) {
                // Try loading the next block on demand.
                val base = current
                val token = ++generation
                cancelAttemptJobs()
                shutdownCurrentEngine()
                pendingUtteranceId = null
                activeRange.value = null
                state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Loading the next passage.")
                scope.launch {
                    val next = advanceToNextIndex(base, token)
                    if (token != generation) return@launch
                    val lastAnchor = segments.getOrNull(base)?.let { confirmedAnchorAfterSegment(it, null) }
                        ?: ListenAnchor(0L, 0L)
                    when (next) {
                        is NextIndex.Ready -> applySeek(doc, next.index)
                        is NextIndex.End -> {
                            events.tryEmit(
                                ListenPlaybackEvent.PositionChanged(doc.workId, doc.revisionId, doc.readerEpoch, lastAnchor),
                            )
                            completeSession(lastAnchor)
                        }
                        is NextIndex.Gap, null -> {
                            val anchor = segments.getOrNull(base)?.let { s ->
                                if (s.ordinal + 1 < doc.blockCount) ListenAnchor(s.ordinal + 1, 0L)
                                else ListenAnchor(s.ordinal, s.endOffset.toLong())
                            } ?: return@launch
                            events.tryEmit(ListenPlaybackEvent.PositionChanged(doc.workId, doc.revisionId, doc.readerEpoch, anchor))
                            pauseSession(
                                ListenPauseReason.Gap,
                                "Paused while the next passage loads.",
                                stopService = true,
                            )
                        }
                    }
                }
            }
            return
        }
        applySeek(doc, target)
    }

    private fun applySeek(doc: ListenDocument, target: Int) {
        val segment = segments.getOrNull(target) ?: return
        val wasActive = state.value.isActive
        val token = ++generation
        cancelAttemptJobs()
        shutdownCurrentEngine()
        pendingUtteranceId = null
        segmentIndex = target
        confirmedSegmentIndex = target - 1
        activeRange.value = rangeForSegment(segment)
        events.tryEmit(
            ListenPlaybackEvent.PositionChanged(
                doc.workId,
                doc.revisionId,
                doc.readerEpoch,
                segmentStartAnchor(segment),
            ),
        )
        updateState {
            it.copy(
                status = if (wasActive) ListenPlaybackStatus.Preparing else it.status,
                segmentIndex = target,
                confirmedSegmentIndex = target - 1,
                segmentOrdinal = segment.ordinal,
                segmentOffset = segment.startOffset,
                message = if (wasActive) "Preparing narration." else it.message,
            )
        }
        if (wasActive) {
            if (!requestAudioFocus()) {
                pauseSession(ListenPauseReason.FocusDenied, stopService = true)
                return
            }
            beginAttempt(preferred = currentRoute)
        }
    }

    fun updateDocumentBlocks(
        workId: String,
        revisionId: Long,
        manifest: ReaderManifest,
        blocks: List<Block>,
    ) {
        val doc = document ?: return
        if (doc.workId != workId || doc.revisionId != revisionId) return
        if (manifest.revisionId != revisionId) return
        if (blocks.isEmpty()) return
        val updated = doc.withBlocks(blocks).copy(
            blockCount = manifest.blockCount,
            partial = manifest.partial,
            pagesDone = manifest.pagesDone,
            pagesTotal = manifest.pagesTotal,
            chapters = manifest.chapters,
        )
        document = updated
        if (updated.loadedBlocks != null) {
            // Append only contiguous loaded ordinals after the segmented tail so narration never skips a block.
            val known = segments.mapTo(mutableSetOf()) { speechSegmentKey(it) }
            var nextOrdinal = (segments.maxOfOrNull { it.ordinal } ?: -1L) + 1
            val additions = mutableListOf<SpeechSegment>()
            while (nextOrdinal >= 0 && nextOrdinal < updated.blockCount) {
                val block = updated.loadedBlocks[nextOrdinal] ?: break
                val newSegments = segmentBlock(block).filter { speechSegmentKey(it) !in known }
                additions += newSegments
                nextOrdinal += 1
            }
            if (additions.isNotEmpty()) segments = segments + additions
        }
    }

    fun previewVoice(route: SpeechRoute, callback: (Boolean, String?) -> Unit) {
        val currentStatus = state.value.status
        if (state.value.workId != null && currentStatus != ListenPlaybackStatus.Idle &&
            currentStatus != ListenPlaybackStatus.Completed &&
            currentStatus != ListenPlaybackStatus.Failed &&
            currentStatus != ListenPlaybackStatus.Exhausted
        ) {
            callback(false, "Stop narration before previewing a voice.")
            return
        }
        if (!isRouteAuthorized(route, consent.value)) {
            callback(false, "Approve this engine and voice mode before previewing.")
            return
        }
        if (route.networkRequired && !online()) {
            callback(false, "Online voice is unavailable while offline.")
            return
        }
        previewTimeoutJob?.cancel()
        runCatching { previewEngine?.shutdown() }
        previewEngine = null
        val token = ++previewGeneration
        previewCallback = callback
        val engine = engineFactory.create()
        previewEngine = engine
        val utteranceId = "lit-preview-$token"
        previewUtteranceId = utteranceId
        var completed = false
        fun finish(ok: Boolean, message: String?) {
            if (completed || token != previewGeneration) return
            completed = true
            previewTimeoutJob?.cancel()
            previewTimeoutJob = null
            previewUtteranceId = null
            runCatching { previewEngine?.stop() }
            runCatching { previewEngine?.shutdown() }
            previewEngine = null
            val cb = previewCallback
            previewCallback = null
            cb?.invoke(ok, message)
        }
        val listener = object : ListenSpeechEngine.Listener {
            override fun onInit(result: SpeechEngineInitResult) {
                if (token != previewGeneration) return
                if (result != SpeechEngineInitResult.Ready) {
                    finish(false, "This engine could not start.")
                    return
                }
                engine.speak(
                    SpeechRequest(
                        text = NEUTRAL_PREVIEW_PHRASE,
                        utteranceId = utteranceId,
                        route = route,
                        rate = preferences.value.rate,
                        pitch = preferences.value.pitch,
                    ),
                )
            }

            override fun onStart(utteranceId: String) = Unit
            override fun onDone(utteranceId: String) {
                if (utteranceId == previewUtteranceId) finish(true, null)
            }
            override fun onError(utteranceId: String, error: SpeechEngineError) {
                if (utteranceId == previewUtteranceId) finish(false, "This voice could not speak the preview.")
            }
            override fun onStop(utteranceId: String?, interrupted: Boolean) = Unit
        }
        previewTimeoutJob = scope.launch {
            delay(PREVIEW_TIMEOUT_MS)
            finish(false, "The voice preview timed out.")
        }
        engine.initialize(route.enginePackage, listener)
    }

    fun cancelPreview() {
        previewGeneration += 1
        previewCallback = null
        previewTimeoutJob?.cancel()
        previewTimeoutJob = null
        previewUtteranceId = null
        runCatching { previewEngine?.stop() }
        runCatching { previewEngine?.shutdown() }
        previewEngine = null
    }

    private fun restartActiveSegmentIfSpeaking() {
        if (!state.value.isActive) return
        val doc = document ?: return
        val idx = segmentIndex ?: return
        val route = currentRoute ?: return
        currentEngine?.stop()
        shutdownEngineOnly()
        val token = ++generation
        cancelAttemptJobs()
        pendingUtteranceId = null
        state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Updating speech settings.")
        startCandidate(route, doc, idx)
    }

    private fun onFocusChange(change: Int) {
        val event = when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> FocusEvent.PermanentLoss
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            -> FocusEvent.TransientLoss
            AudioManager.AUDIOFOCUS_GAIN -> FocusEvent.Gain
            else -> FocusEvent.None
        }
        val playing = state.value.isActive
        when (focusAction(event, playing)) {
            FocusAction.Pause -> {
                // Keep focusHeld until pauseSession abandons the request; losing focus is not a release.
                pauseSession(ListenPauseReason.FocusLost, privacyMessage(ListenPauseReason.FocusLost), stopService = false)
            }
            FocusAction.DoNotStart -> abandonAudioFocus()
            FocusAction.None, FocusAction.Ignore -> Unit
        }
    }

    private fun onRouteChanged(output: AudioOutputState) {
        if (!preferences.value.headphonesOnly) return
        if (!state.value.isActive) return
        if (routeLossRequiresPause(true, output)) {
            val reason = if (output.uncertain) ListenPauseReason.RouteUncertain else ListenPauseReason.HeadphonesLost
            stopForPrivacy(reason)
        }
    }

    private fun requestAudioFocus(): Boolean {
        val manager = audioManager ?: return true
        if (focusHeld) return true
        val result = runCatching { manager.requestAudioFocus(focusRequest) }
            .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focusHeld = false
            return false
        }
        focusHeld = true
        return true
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        if (!focusHeld) return
        runCatching { manager.abandonAudioFocusRequest(focusRequest) }
        focusHeld = false
    }

    private fun shutdownEngineOnly() {
        val engine = currentEngine ?: return
        currentEngine = null
        engineReady = false
        runCatching { engine.stop() }
        runCatching { engine.shutdown() }
    }

    private fun shutdownCurrentEngine() {
        shutdownEngineOnly()
        pendingUtteranceId = null
    }

    private fun cancelAttemptTimeouts() {
        audioTimeoutJob?.cancel()
        audioTimeoutJob = null
        segmentTimeoutJob?.cancel()
        segmentTimeoutJob = null
    }

    private fun cancelAttemptJobs() {
        engineInitJob?.cancel()
        engineInitJob = null
        cancelAttemptTimeouts()
    }

    private fun cancelAudioTimeouts() {
        audioTimeoutJob?.cancel()
        audioTimeoutJob = null
        segmentTimeoutJob?.cancel()
        segmentTimeoutJob = null
    }

    private fun startTimerTicker() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (timerState.running && timerState.deadlineElapsedMs != null) {
                val now = SystemClock.elapsedRealtime()
                if (timerExpired(timerState, now)) {
                    timerRemainingMs.value = 0L
                    pauseSession(ListenPauseReason.Timer, null, stopService = true)
                    return@launch
                }
                timerRemainingMs.value = remainingTimerMillis(timerState, now)
                delay(500L)
            }
        }
    }

    private fun updateState(transform: (ListenPlaybackState) -> ListenPlaybackState) {
        state.value = transform(state.value)
    }

    private fun rangeForSegment(segment: SpeechSegment): ListenActiveRange =
        ListenActiveRange(segment.ordinal, segment.startOffset, segment.endOffset)

    private fun boundaryFlags(segment: SpeechSegment): Pair<Boolean, Boolean> {
        val chapters = document?.chapters.orEmpty()
        val chapter = chapters.lastOrNull { it.firstOrdinal <= segment.ordinal } ?: return false to false
        val lastOrdinal = chapter.firstOrdinal + chapter.blockCount - 1
        val isChapterEnd = chapter.blockCount > 0L && segment.ordinal == lastOrdinal
        return isChapterEnd to isChapterEnd
    }

    private fun exhaustedMessage(candidates: List<ListenRouteCandidate>): String {
        val issues = candidates.mapNotNull { it.availability }.toSet()
        return when {
            candidates.isEmpty() -> "No speech voices were found for this language."
            issues.all { it == SpeechAvailabilityIssue.NotApproved || it == SpeechAvailabilityIssue.NetworkNotApproved || it == SpeechAvailabilityIssue.LocalOnlyExcluded } ->
                "No approved voice is available for this language. Choose a voice in Listening settings."
            issues.contains(SpeechAvailabilityIssue.Offline) && issues.contains(SpeechAvailabilityIssue.LocalOnlyExcluded) ->
                "Offline. Choose a local voice or connect to the network."
            issues.contains(SpeechAvailabilityIssue.EngineAbsent) && issues.all { it == SpeechAvailabilityIssue.EngineAbsent } ->
                "The selected speech engine is not installed."
            issues.contains(SpeechAvailabilityIssue.MissingData) ->
                "The voice data is missing. Choose another installed voice."
            else -> "No usable speech voice is available. Open Listening settings to choose one."
        }
    }

    private companion object {
        const val PREVIEW_TIMEOUT_MS = 8_000L
        fun stopTimerState() = ListenTimerState()
    }
}

private fun listenDefaultOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
