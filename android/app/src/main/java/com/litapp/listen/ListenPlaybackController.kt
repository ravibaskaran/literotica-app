package com.litapp.listen

import android.content.Context
import com.litapp.data.Block
import com.litapp.data.Chapter
import com.litapp.data.ReaderManifest
import kotlinx.coroutines.CoroutineDispatcher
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
    val sourcePolicy: ListenSourcePolicy = DefaultListenSourcePolicy,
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
            return ListenPlaybackController(AndroidListenPlaybackPlatform(context.applicationContext)).also {
                instance = it
            }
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
    private val platform: ListenPlaybackPlatform,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val timeouts: ListenTimeouts = ListenTimeouts(),
) {
    private val initialPreferences = platform.loadPreferences()
    val consent = MutableStateFlow(platform.loadConsent())
    val consentSaveError = MutableStateFlow<String?>(null)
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
    private var pendingUtteranceIndex: Int? = null
    private var pendingUtteranceStarted = false
    private var utteranceSequence = 0L
    private var engineInitJob: Job? = null
    private var audioTimeoutJob: Job? = null
    private var segmentTimeoutJob: Job? = null
    private var timerJob: Job? = null
    private var serviceTimeoutJob: Job? = null
    private var routeWatchJob: Job? = null
    private var timerState = ListenTimerState()
    private var excludedRouteKeys: Set<String> = emptySet()
    private var attemptedRouteKeys: Set<String> = emptySet()
    private var failureEpisodeStartedAt: Long? = null
    private var failureEpisodeAttempts: Int = 0
    private var failureEpisodeProviderAttempts: MutableMap<String, Int> = mutableMapOf()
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
    private var previewRoute: SpeechRoute? = null
    private var routeMonitorListener: ((AudioOutputState) -> Unit)? = null
    private var serviceReady = false
    private var serviceStarting = false
    private var pendingServiceStart: (() -> Unit)? = null
    private var pendingFallbackMessage: String? = null
    private var pendingConsentGrant: ListenConsentState? = null
    private var audioStopUncertain = false

    init {
        platform.setServiceGoneListener { serviceReady = false }
        routeMonitorListener = { output -> onRouteChanged(output) }
        routeMonitorListener?.let { platform.startRouteMonitor(it) }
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
        platform.discoverEngines(localeTag) { found ->
            platform.post {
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

    fun applyConsentChoice(choice: ListenConsentChoice): Boolean =
        setConsent(applyConsentChoice(consent.value, choice))

    /**
     * Consent changes are persisted synchronously. A narrowing change immediately suppresses
     * revoked routes and uses the narrower intersection as the fail-closed state if storage fails;
     * a failed grant keeps the previous grant and reports a distinct failure.
     */
    fun setConsent(value: ListenConsentState): Boolean {
        val previous = consent.value
        val pending = platform.hasPendingConsentRevocation()
        if (value == previous && !pending) return true
        val narrowing = consentIsNarrowing(previous, value)
        val failClosed = if (narrowing) effectiveConsent(previous, value) else previous
        val activeRoute = currentRoute
        val activeInvalidated = (state.value.isActive || state.value.status == ListenPlaybackStatus.Preparing) &&
            activeRoute != null &&
            !isRouteAuthorized(activeRoute, failClosed)
        val previewInvalidated = previewEngine != null && previewRoute?.let { !isRouteAuthorized(it, failClosed) } == true
        if (activeInvalidated) {
            cancelPreview("Speech consent changed.")
            pauseSession(ListenPauseReason.ConsentRevoked, privacyMessage(ListenPauseReason.ConsentRevoked), stopService = true)
        } else if (previewInvalidated) {
            cancelPreview("Speech consent changed.")
        }
        if (!platform.saveConsent(value)) {
            val message = if (narrowing) {
                consent.value = failClosed
                pendingConsentGrant = null
                "Speech consent was revoked for this session, but the revocation couldn't be saved. Broader permission stays blocked; retry saving."
            } else {
                pendingConsentGrant = value
                "Consent couldn't be saved. Your previous permission was kept. Check storage and try again."
            }
            reportConsentSaveFailure(message)
            return false
        }
        pendingConsentGrant = null
        consent.value = value
        clearConsentSaveError()
        return true
    }

    fun retryPendingConsentSave(): Boolean {
        val target = pendingConsentGrant ?: consent.value
        if (!platform.saveConsent(target)) {
            reportConsentSaveFailure(
                "Speech consent couldn't be saved. Broader permission stays blocked; check storage and retry saving.",
            )
            return false
        }
        pendingConsentGrant = null
        consent.value = target
        clearConsentSaveError()
        return true
    }

    private fun reportConsentSaveFailure(message: String) {
        consentSaveError.value = message
        state.value = state.value.copy(message = message)
    }

    private fun clearConsentSaveError() {
        val previous = consentSaveError.value
        consentSaveError.value = null
        val currentMessage = state.value.message ?: return
        if (currentMessage == previous || isConsentSaveErrorMessage(currentMessage)) {
            state.value = state.value.copy(message = null)
        }
    }

    fun approveEngine(enginePackage: String): Boolean = setConsent(approveEngine(consent.value, enginePackage))
    fun revokeEngine(enginePackage: String): Boolean = setConsent(revokeEngine(consent.value, enginePackage))
    fun setLocalOnly(localOnly: Boolean): Boolean = setConsent(setLocalOnly(consent.value, localOnly))

    /** One synchronous consent write for an online approval chip, so a failure cannot leave a mixed grant. */
    fun setEngineOnlineApproval(enginePackage: String, approved: Boolean): Boolean {
        val engine = enginePackage.trim()
        if (engine.isEmpty()) return false
        val current = consent.value
        val updated = if (approved) {
            current.copy(
                approvedEngines = current.approvedEngines + engine,
                networkApprovedEngines = current.networkApprovedEngines + engine,
                localOnly = false,
            )
        } else {
            current.copy(networkApprovedEngines = current.networkApprovedEngines - engine)
        }
        return setConsent(updated)
    }

    fun updateRouteEntries(localeTag: String, entries: List<ListenPreferenceEntry>) {
        val normalized = normalizeLocaleTag(localeTag)
        if (hasStoredPreferenceEntries(preferences.value, normalized) &&
            preferences.value.entriesFor(normalized) == entries
        ) {
            return
        }
        val updated = preferences.value.copy(
            routesByLanguage = preferences.value.routesByLanguage + (normalized to entries),
        )
        if (!platform.savePreferences(updated)) {
            state.value = state.value.copy(message = "Voice order couldn't be saved. Check storage and try again.")
            return
        }
        preferences.value = updated
        clearSaveErrorMessage()
        pauseForSettingsChange(normalized)
    }

    fun resetRoutePreferences(localeTag: String) {
        val normalized = normalizeLocaleTag(localeTag)
        val updated = preferences.value.copy(routesByLanguage = preferences.value.routesByLanguage - normalized)
        if (!platform.savePreferences(updated)) {
            state.value = state.value.copy(message = "Voice order couldn't be reset. Check storage and try again.")
            return
        }
        preferences.value = updated
        clearSaveErrorMessage()
        pauseForSettingsChange(normalized)
    }

    /**
     * Validate a voice against current discovery, consent, preferences and local-only policy,
     * then move it to the front without dropping disabled or removed entries.
     */
    fun applyNarrativeVoice(localeTag: String, route: SpeechRoute): ListenVoiceApplyOutcome {
        val normalized = normalizeLocaleTag(localeTag)
        if (normalized.isEmpty() || !speechLanguageMatches(route.localeTag, normalized)) {
            return ListenVoiceApplyOutcome.Invalid
        }
        if (route.networkRequired) return ListenVoiceApplyOutcome.Invalid
        if (engines.value.isEmpty()) return ListenVoiceApplyOutcome.Invalid
        val engine = engines.value.firstOrNull { it.enginePackage == route.enginePackage }
            ?: return ListenVoiceApplyOutcome.Invalid
        if (engine.state != SpeechEngineState.Ready || !engine.isSystemDefault) {
            return ListenVoiceApplyOutcome.Invalid
        }
        val key = routeKey(route)
        if (engine.voices.none { routeKey(it.toRoute()) == key }) return ListenVoiceApplyOutcome.Invalid
        val policy = document?.sourcePolicy ?: DefaultListenSourcePolicy
        if (evaluateSourceNarrativePolicy(policy, route) != SourceNarrativeDecision.Allowed) {
            return ListenVoiceApplyOutcome.Invalid
        }
        val originalCandidates = resolveRouteCandidates(
            localeTag = normalized,
            engines = engines.value,
            consent = consent.value,
            preferences = preferences.value,
            offline = !platform.online(),
        )
        val originalUsable = usableRouteCandidates(originalCandidates)
            .filter { evaluateSourceNarrativePolicy(policy, it.route) == SourceNarrativeDecision.Allowed }
        val liveRouteKey = if (
            state.value.workId != null &&
            state.value.status !in setOf(
                ListenPlaybackStatus.Idle,
                ListenPlaybackStatus.Completed,
                ListenPlaybackStatus.Failed,
                ListenPlaybackStatus.Exhausted,
            )
        ) {
            state.value.routeKey
        } else {
            null
        }
        val currentKey = liveRouteKey ?: originalUsable.firstOrNull()?.route?.let(::routeKey)
        if (currentKey == key && key !in excludedRouteKeys) return ListenVoiceApplyOutcome.Unchanged
        val baseEntries = ensurePreferenceEntries(preferences.value, normalized, engines.value, consent.value)
        val entries = if (baseEntries.any { routeKey(it.route) == key }) {
            baseEntries
        } else {
            if (preferences.value.routesByLanguage[normalized] != null) return ListenVoiceApplyOutcome.Invalid
            baseEntries + ListenPreferenceEntry(route)
        }
        val fromIndex = entries.indexOfFirst { routeKey(it.route) == key }
        if (fromIndex < 0) return ListenVoiceApplyOutcome.Invalid
        val reordered = reorderPreference(entries, fromIndex, 0)
        val updated = preferences.value.copy(
            routesByLanguage = preferences.value.routesByLanguage + (normalized to reordered),
        )
        val candidates = resolveRouteCandidates(
            localeTag = normalized,
            engines = engines.value,
            consent = consent.value,
            preferences = updated,
            offline = !platform.online(),
        )
        val target = candidates.firstOrNull { routeKey(it.route) == key }
            ?: return ListenVoiceApplyOutcome.Invalid
        if (!target.enabled || !target.authorized || target.availability != null) {
            return ListenVoiceApplyOutcome.Invalid
        }
        if (!platform.savePreferences(updated)) {
            state.value = state.value.copy(message = "Voice selection couldn't be saved. Check storage and try again.")
            return ListenVoiceApplyOutcome.SaveFailed
        }
        preferences.value = updated
        clearSaveErrorMessage()
        cancelPreview("Voice changed. Tap Play in Reader to restart.")
        if (state.value.isActive) {
            pauseSession(
                ListenPauseReason.User,
                "Voice changed. Tap Play in Reader to restart.",
                stopService = true,
            )
        }
        currentRoute = null
        excludedRouteKeys = emptySet()
        attemptedRouteKeys = emptySet()
        failureEpisodeStartedAt = null
        failureEpisodeAttempts = 0
        failureEpisodeProviderAttempts = mutableMapOf()
        pendingFallbackMessage = null
        state.value = state.value.copy(
            routeKey = key,
            excludedRouteKeys = emptySet(),
            attemptedRouteKeys = emptySet(),
            lastFallbackReason = null,
        )
        return ListenVoiceApplyOutcome.Applied
    }

    fun notificationsAllowed(): Boolean = platform.notificationsAllowed()

    fun currentAudioOutput(): AudioOutputState = platform.currentOutput()

    private fun clearSaveErrorMessage() {
        val current = state.value.message ?: return
        // A consent save failure stays visible until a later consent save succeeds or is retried.
        if (consentSaveError.value != null && current == consentSaveError.value) return
        if (current.contains("couldn't be saved") || current.contains("couldn't be reset")) {
            state.value = state.value.copy(message = null)
        }
    }

    private fun isConsentSaveErrorMessage(message: String): Boolean =
        message.contains("consent", ignoreCase = true) &&
            (message.contains("couldn't be saved") || message.contains("revocation couldn't be saved"))

    private fun pauseForSettingsChange(localeTag: String) {
        if (state.value.isActive) {
            pauseSession(
                ListenPauseReason.User,
                "Voice settings changed. Tap Play to restart.",
                stopService = true,
            )
        }
        currentRoute = null
        excludedRouteKeys = emptySet()
        attemptedRouteKeys = emptySet()
        resetFailureEpisode()
        pendingFallbackMessage = null
        val doc = document
        val locale = normalizeLocaleTag(doc?.languageTag ?: localeTag)
        val policy = doc?.sourcePolicy ?: DefaultListenSourcePolicy
        val nextRouteKey = if (locale.isEmpty()) {
            null
        } else {
            usableRouteCandidates(
                resolveRouteCandidates(
                    locale,
                    engines.value,
                    consent.value,
                    preferences.value,
                    offline = !platform.online(),
                ),
            ).map { it.route }
                .firstOrNull { evaluateSourceNarrativePolicy(policy, it) == SourceNarrativeDecision.Allowed }
                ?.let(::routeKey)
        }
        state.value = state.value.copy(
            routeKey = nextRouteKey,
            excludedRouteKeys = emptySet(),
            attemptedRouteKeys = emptySet(),
            lastFallbackReason = null,
        )
    }

    fun setRate(rate: Float) {
        val updated = preferences.value.copy(rate = rate.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.5f) ?: 1f)
        if (updatePreferences(updated)) restartActiveSegmentIfSpeaking()
    }

    fun setPitch(pitch: Float) {
        val updated = preferences.value.copy(pitch = pitch.takeIf { it.isFinite() }?.coerceIn(0.5f, 2.0f) ?: 1f)
        if (updatePreferences(updated)) restartActiveSegmentIfSpeaking()
    }

    fun setFollow(follow: Boolean): Boolean {
        val updated = preferences.value.copy(follow = follow)
        if (!updatePreferences(updated)) return false
        updateState { it.copy(follow = follow) }
        return true
    }

    fun setHeadphonesOnly(enabled: Boolean) {
        val updated = preferences.value.copy(headphonesOnly = enabled)
        if (!updatePreferences(updated)) return
        updateState { it.copy(headphonesOnly = enabled) }
        if (enabled && (state.value.isActive || previewEngine != null)) startRouteWatch()
        if (enabled && (state.value.isActive || state.value.status == ListenPlaybackStatus.Preparing)) {
            val result = evaluateHeadphonesOnly(true, platform.currentOutput())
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
        if (enabled && previewEngine != null) {
            when (evaluateHeadphonesOnly(true, platform.currentOutput())) {
                HeadphonePolicyResult.BlockedUncertain -> cancelPreview("Preview stopped because the audio route could not be confirmed.")
                HeadphonePolicyResult.BlockedNoHeadset -> cancelPreview("Preview stopped because headphones were disconnected.")
                else -> Unit
            }
        }
    }

    fun setTimer(option: ListenTimerOption) {
        val liveSession = document != null && timerCanTick(state.value.status)
        if (!liveSession) {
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
        timerState = startTimer(option, platform.elapsedRealtime())
        timer.value = timerState
        if (option == ListenTimerOption.Off || timerState.deadlineElapsedMs == null) {
            timerRemainingMs.value = null
            timerJob?.cancel()
            timerJob = null
            return
        }
        startTimerTicker()
    }

    private fun updatePreferences(updated: ListenPreferences): Boolean {
        if (!platform.savePreferences(updated)) {
            state.value = state.value.copy(message = "Listening settings couldn't be saved. Check storage and try again.")
            return false
        }
        preferences.value = updated
        if (state.value.message?.contains("Listening settings couldn't be saved") == true) {
            state.value = state.value.copy(message = null)
        }
        return true
    }



    fun start(document: ListenDocument, anchor: ListenAnchor) {
        if (audioStopUncertain) {
            failSession(previousStopUncertainMessage())
            return
        }
        val preservedTimer = timerState
        stopInternal(notify = false)
        if (audioStopUncertain) {
            failSession(previousStopUncertainMessage())
            return
        }
        this.document = document
        segments = emptyList()
        segmentIndex = null
        confirmedSegmentIndex = null
        excludedRouteKeys = emptySet()
        attemptedRouteKeys = emptySet()
        failureEpisodeStartedAt = null
        failureEpisodeAttempts = 0
        failureEpisodeProviderAttempts = mutableMapOf()
        discoveryAttempted = false
        discoveredLocaleTag = null
        currentRoute = null
        pendingFallbackMessage = null
        activeRange.value = null
        timerState = if (preservedTimer.option == ListenTimerOption.Off) {
            stopTimerState()
        } else if (preservedTimer.running && preservedTimer.deadlineElapsedMs != null) {
            preservedTimer
        } else {
            startTimer(preservedTimer.option, platform.elapsedRealtime())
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
            val policy = evaluateHeadphonesOnly(true, platform.currentOutput())
            if (policy != HeadphonePolicyResult.Allowed) {
                val reason = if (policy == HeadphonePolicyResult.BlockedUncertain) {
                    ListenPauseReason.RouteUncertain
                } else {
                    ListenPauseReason.HeadphonesLost
                }
                pauseSession(reason, privacyMessage(reason), stopService = true)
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
            val block = withContext(ioDispatcher) { runCatching { document.blockAt(ordinal) }.getOrNull() }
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
        if (!checkHeadphonesForSpeech()) return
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
            offline = !platform.online(),
        )
        val usable = usableRouteCandidates(candidates)
            .filter { routeKey(it.route) !in excludedRouteKeys }
        val sourceAllowed = usable.filter { candidate ->
            evaluateSourceNarrativePolicy(doc.sourcePolicy, candidate.route) == SourceNarrativeDecision.Allowed
        }
        val preferredKey = preferred?.let(::routeKey)
        val chosen = sourceAllowed.firstOrNull { preferredKey != null && routeKey(it.route) == preferredKey }
            ?: sourceAllowed.firstOrNull()
        if (chosen == null) {
            val firstUsable = usable.firstOrNull()
            if (firstUsable != null) {
                pauseForSourcePolicy(
                    firstUsable.route,
                    evaluateSourceNarrativePolicy(doc.sourcePolicy, firstUsable.route),
                )
                return
            }
            val reason = exhaustedMessage(candidates)
            pauseSession(ListenPauseReason.EngineExhausted, reason, stopService = true)
            return
        }
        startCandidate(chosen.route, doc, index)
    }

    private fun checkHeadphonesForSpeech(): Boolean {
        if (!preferences.value.headphonesOnly) return true
        val policy = evaluateHeadphonesOnly(true, platform.currentOutput())
        if (policy == HeadphonePolicyResult.Allowed) return true
        val reason = if (policy == HeadphonePolicyResult.BlockedUncertain) {
            ListenPauseReason.RouteUncertain
        } else {
            ListenPauseReason.HeadphonesLost
        }
        stopForPrivacy(reason)
        return false
    }

    private fun narrativeSourceDecision(route: SpeechRoute): SourceNarrativeDecision {
        val policy = document?.sourcePolicy ?: DefaultListenSourcePolicy
        return evaluateSourceNarrativePolicy(policy, route)
    }

    private fun pauseForSourcePolicy(route: SpeechRoute, decision: SourceNarrativeDecision) {
        val policy = document?.sourcePolicy ?: DefaultListenSourcePolicy
        val message = when (decision) {
            SourceNarrativeDecision.Prohibited ->
                "This source doesn't allow narrative speech synthesis. Only neutral voice preview is available."
            SourceNarrativeDecision.NeutralPreviewOnly ->
                "Narration for ${route.engineLabel} isn't allowed for this source yet. ${policy.evidenceNeeded ?: "Source permission evidence is needed."} Only neutral voice preview is available."
            SourceNarrativeDecision.Allowed -> return
        }
        pauseSession(ListenPauseReason.AccessLost, message, stopService = true)
    }

    private fun startCandidate(route: SpeechRoute, doc: ListenDocument, index: Int) {
        if (audioStopUncertain) {
            failSession(previousStopUncertainMessage())
            return
        }
        if (!checkHeadphonesForSpeech()) return
        val sourceDecision = narrativeSourceDecision(route)
        if (sourceDecision != SourceNarrativeDecision.Allowed) {
            pauseForSourcePolicy(route, sourceDecision)
            return
        }
        if (!platform.notificationsAllowed()) {
            failSession(
                "Notifications are off for LitApp. Open Android Settings > Apps > LitApp > Notifications and allow notifications. " +
                    "Keeping the app open does not bypass this background playback check.",
            )
            return
        }
        if (!requestAudioFocus()) {
            pauseSession(ListenPauseReason.FocusDenied, privacyMessage(ListenPauseReason.FocusDenied), stopService = true)
            return
        }
        startRouteWatch()
        val token = ++generation
        cancelAttemptJobs()
        val stopOutcome = shutdownCurrentEngine()
        if (stopOutcome == SpeechStopOutcome.Uncertain) {
            failSession(previousStopUncertainMessage())
            return
        }
        pendingServiceStart = null
        val previousRoute = currentRoute
        if (pendingFallbackMessage == null && previousRoute != null && routeKey(previousRoute) != routeKey(route)) {
            pendingFallbackMessage = if (previousRoute.networkRequired && !route.networkRequired) {
                "${previousRoute.engineLabel} lost its network voice. Switched to ${route.engineLabel}."
            } else {
                "Switched to ${route.engineLabel}."
            }
        }
        currentRoute = route
        engineReady = false
        pendingUtteranceId = null
        pendingUtteranceIndex = null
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
        if (serviceReady) {
            initializeEngine(route, doc, index, token)
        } else {
            pendingServiceStart = { if (token == generation) initializeEngine(route, doc, index, token) }
            if (serviceStarting) return
            serviceStarting = true
            val accepted = platform.startForegroundService(
                onReady = { handleServiceReady() },
                onFailed = { failedMessage -> handleServiceFailed(failedMessage) },
            )
            if (!accepted) {
                serviceStarting = false
                pendingServiceStart = null
                failSession("Background narration couldn't start. Keep the app open or retry.")
                return
            }
            if (serviceStarting) {
                serviceTimeoutJob?.cancel()
                serviceTimeoutJob = scope.launch {
                    delay(timeouts.serviceReadyMs)
                    if (serviceStarting) handleServiceFailed("Background narration didn't start in time.")
                }
            }
        }
    }

    private fun handleServiceReady() {
        serviceStarting = false
        serviceTimeoutJob?.cancel()
        serviceTimeoutJob = null
        serviceReady = true
        val action = pendingServiceStart
        pendingServiceStart = null
        action?.invoke()
    }

    private fun handleServiceFailed(message: String?) {
        serviceStarting = false
        serviceTimeoutJob?.cancel()
        serviceTimeoutJob = null
        serviceReady = false
        pendingServiceStart = null
        failSession(message ?: "Background narration couldn't start. Keep the app open or retry.")
    }

    private fun initializeEngine(route: SpeechRoute, doc: ListenDocument, index: Int, token: Long) {
        if (token != generation) return
        val engine = platform.createEngine()
        currentEngine = engine
        engineReady = false
        pendingUtteranceId = null
        val listener = object : ListenSpeechEngine.Listener {
            override fun onInit(result: SpeechEngineInitResult) {
                if (token != generation || currentEngine !== engine) return
                engineInitJob?.cancel()
                engineInitJob = null
                if (result != SpeechEngineInitResult.Ready) {
                    val error = if (result == SpeechEngineInitResult.EngineMismatch) {
                        SpeechEngineError.EngineMismatch
                    } else {
                        SpeechEngineError.InitFailed
                    }
                    handleAttemptFailure(route, error, token)
                    return
                }
                if (!isRecipientConstrainedForNarrative(engine.recipientConstraint)) {
                    handleAttemptFailure(route, SpeechEngineError.EngineMismatch, token)
                    return
                }
                engineReady = true
                speakSegment(engine, route, index, token)
            }

            override fun onStart(utteranceId: String) {
                if (token != generation || currentEngine !== engine || utteranceId != pendingUtteranceId) return
                pendingUtteranceStarted = true
                audioTimeoutJob?.cancel()
                audioTimeoutJob = null
                if (state.value.status == ListenPlaybackStatus.Preparing) {
                    val fallback = pendingFallbackMessage
                    pendingFallbackMessage = null
                    state.value = state.value.copy(
                        status = ListenPlaybackStatus.Playing,
                        message = fallback,
                        lastFallbackReason = fallback ?: state.value.lastFallbackReason,
                    )
                }
            }

            override fun onDone(utteranceId: String) {
                if (token != generation || currentEngine !== engine || utteranceId != pendingUtteranceId) return
                val completedIndex = pendingUtteranceIndex ?: index
                handleSegmentDone(engine, route, completedIndex, token)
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
            delay(timeouts.engineInitMs)
            if (token == generation && currentEngine === engine && !engineReady) {
                handleAttemptFailure(route, SpeechEngineError.InitFailed, token)
            }
        }
        engine.initialize(route.enginePackage, listener)
    }

    private fun speakSegment(engine: ListenSpeechEngine, route: SpeechRoute, index: Int, token: Long) {
        if (token != generation || currentEngine !== engine) return
        val segment = segments.getOrNull(index) ?: return
        if (!checkHeadphonesForSpeech()) return
        if (!isRouteAuthorized(route, consent.value)) {
            pauseSession(ListenPauseReason.ConsentRevoked, privacyMessage(ListenPauseReason.ConsentRevoked), stopService = true)
            return
        }
        val sourceDecision = narrativeSourceDecision(route)
        if (sourceDecision != SourceNarrativeDecision.Allowed) {
            pauseForSourcePolicy(route, sourceDecision)
            return
        }
        if (route.networkRequired && !platform.online()) {
            handleAttemptFailure(route, SpeechEngineError.Network, token, forceOffline = true)
            return
        }
        if (!isRecipientConstrainedForNarrative(engine.recipientConstraint)) {
            handleAttemptFailure(route, SpeechEngineError.EngineMismatch, token)
            return
        }
        cancelAudioTimeouts()
        val sequence = ++utteranceSequence
        val utteranceId = "lit-$token-$sequence-$index"
        pendingUtteranceId = utteranceId
        pendingUtteranceIndex = index
        pendingUtteranceStarted = false
        activeRange.value = rangeForSegment(segment)
        state.value = state.value.copy(
            segmentIndex = index,
            segmentOrdinal = segment.ordinal,
            segmentOffset = segment.startOffset,
            routeKey = routeKey(route),
        )
        val request = SpeechRequest(
            text = segment.text,
            utteranceId = utteranceId,
            route = route,
            rate = preferences.value.rate,
            pitch = preferences.value.pitch,
        )
        audioTimeoutJob = scope.launch {
            delay(timeouts.firstAudioMs)
            if (token == generation && currentEngine === engine && pendingUtteranceId == utteranceId &&
                !pendingUtteranceStarted
            ) {
                handleAttemptFailure(route, SpeechEngineError.SpeakFailed, token)
            }
        }
        segmentTimeoutJob = scope.launch {
            delay(timeouts.segmentTimeoutCalculator(segment.text.length, preferences.value.rate))
            if (token == generation && currentEngine === engine && pendingUtteranceId == utteranceId) {
                handleAttemptFailure(route, SpeechEngineError.SpeakFailed, token)
            }
        }
        engine.speak(request)
    }

    private fun handleSegmentDone(engine: ListenSpeechEngine, route: SpeechRoute, index: Int, token: Long) {
        if (token != generation || currentEngine !== engine) return
        cancelAttemptTimeouts()
        pendingUtteranceId = null
        pendingUtteranceIndex = null
        pendingUtteranceStarted = false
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
        failureEpisodeStartedAt = null
        failureEpisodeAttempts = 0
        failureEpisodeProviderAttempts = mutableMapOf()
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
            timerExpired(timerState, platform.elapsedRealtime())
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
        if (nextKnown != null) {
            val nextIndex = index + 1
            segmentIndex = nextIndex
            state.value = state.value.copy(
                segmentIndex = nextIndex,
                confirmedSegmentIndex = index,
                status = ListenPlaybackStatus.Playing,
            )
            activeRange.value = segments.getOrNull(nextIndex)?.let(::rangeForSegment)
            // Reuse the healthy engine and audio focus; only utterance IDs and timeouts change.
            speakSegment(engine, route, nextIndex, token)
            return
        }
        // The next segment may be on the next block; keep the healthy engine alive while loading.
        segmentIndex = null
        activeRange.value = null
        state.value = state.value.copy(
            status = ListenPlaybackStatus.Preparing,
            message = "Loading the next passage.",
            segmentIndex = null,
            confirmedSegmentIndex = index,
        )
        scope.launch {
            val nextIndex = advanceToNextIndex(index, token)
            if (token != generation) return@launch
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
                    state.value = state.value.copy(
                        segmentIndex = nextIndex.index,
                        confirmedSegmentIndex = index,
                        status = ListenPlaybackStatus.Preparing,
                        message = "Preparing narration.",
                    )
                    activeRange.value = segments.getOrNull(nextIndex.index)?.let(::rangeForSegment)
                    if (currentEngine === engine && engineReady) {
                        speakSegment(engine, route, nextIndex.index, token)
                    } else {
                        beginAttempt(preferred = route)
                    }
                }
            }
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
            val block = withContext(ioDispatcher) { runCatching { doc.blockAt(ordinal) }.getOrNull() }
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

    private fun handleAttemptFailure(
        route: SpeechRoute,
        error: SpeechEngineError,
        token: Long,
        forceOffline: Boolean = false,
    ) {
        if (token != generation) return
        val doc = document ?: return
        val failedKey = routeKey(route)
        cancelAttemptJobs()
        val stopOutcome = shutdownCurrentEngine()
        if (stopOutcome == SpeechStopOutcome.Uncertain) {
            pendingFallbackMessage = null
            pauseSession(ListenPauseReason.AccessLost, previousStopUncertainMessage(), stopService = true)
            return
        }
        pendingServiceStart = null
        pendingUtteranceId = null
        pendingUtteranceIndex = null
        engineReady = false
        excludedRouteKeys = excludedRouteKeys + failedKey
        // A stale callback from the old engine can never reach here after the generation bump.
        ++generation
        val now = platform.elapsedRealtime()
        if (failureEpisodeStartedAt == null) failureEpisodeStartedAt = now
        failureEpisodeAttempts += 1
        val failedProvider = route.enginePackage
        val providerAttempts = (failureEpisodeProviderAttempts[failedProvider] ?: 0) + 1
        failureEpisodeProviderAttempts[failedProvider] = if (error == SpeechEngineError.EngineMismatch) {
            timeouts.failoverMaxPerProvider.coerceAtLeast(providerAttempts)
        } else {
            providerAttempts
        }
        val failureLabel = failureReasonLabel(route, error)
        val offline = forceOffline || !platform.online()
        val candidates = resolveRouteCandidates(
            doc.languageTag,
            engines.value,
            consent.value,
            preferences.value,
            offline = offline,
        )
        val availableRoutes = usableRouteCandidates(candidates)
        val usable = availableRoutes
            .filter { (failureEpisodeProviderAttempts[it.route.enginePackage] ?: 0) < timeouts.failoverMaxPerProvider }
            .filter { evaluateSourceNarrativePolicy(doc.sourcePolicy, it.route) == SourceNarrativeDecision.Allowed }
        val orderedKeys = usable.map { routeKey(it.route) }
        val elapsed = now - (failureEpisodeStartedAt ?: now)
        val withinBudget = failureEpisodeAttempts < timeouts.failoverMaxAttempts &&
            elapsed <= timeouts.failoverMaxElapsedMs
        val decision = if (!withinBudget) {
            FailoverDecision(
                nextRouteKey = null,
                exhausted = true,
                shouldPause = true,
                reason = "No approved voice remains available.",
            )
        } else {
            planFailover(
                orderedUsableRouteKeys = orderedKeys,
                attemptedRouteKeys = attemptedRouteKeys,
                excludedRouteKeys = excludedRouteKeys - failedKey,
                failedRouteKey = failedKey,
            )
        }
        val nextRoute = decision.nextRouteKey?.let { key ->
            usable.firstOrNull { routeKey(it.route) == key }?.route
        }
        if (decision.exhausted || nextRoute == null) {
            updateState {
                it.copy(
                    excludedRouteKeys = excludedRouteKeys,
                    lastFallbackReason = failureLabel,
                )
            }
            val sourceBlocked = availableRoutes.firstOrNull { candidate ->
                evaluateSourceNarrativePolicy(doc.sourcePolicy, candidate.route) != SourceNarrativeDecision.Allowed
            }
            if (sourceBlocked != null) {
                pauseForSourcePolicy(
                    sourceBlocked.route,
                    evaluateSourceNarrativePolicy(doc.sourcePolicy, sourceBlocked.route),
                )
                return
            }
            val message = if (error == SpeechEngineError.Network || forceOffline) {
                "Network lost and no approved local voice is available. Retry or choose a voice."
            } else {
                "No approved voice remains available. Retry or choose a voice."
            }
            pauseSession(ListenPauseReason.EngineExhausted, message, stopService = true)
            return
        }
        val index = segmentIndex
        if (index == null || index !in segments.indices) {
            pauseSession(ListenPauseReason.EngineExhausted, "No approved voice remains available.", stopService = true)
            return
        }
        attemptedRouteKeys = attemptedRouteKeys + routeKey(nextRoute)
        pendingFallbackMessage = "$failureLabel Switched to ${nextRoute.engineLabel}."
        state.value = state.value.copy(
            excludedRouteKeys = excludedRouteKeys,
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
        if (!state.value.isActive && state.value.status != ListenPlaybackStatus.Preparing) return
        val route = currentRoute ?: return
        if (!route.networkRequired) return
        val index = segmentIndex
        if (index == null) {
            if (confirmedSegmentIndex != null && state.value.status == ListenPlaybackStatus.Preparing) {
                // Between blocks with an online engine still alive: let the next loaded block pick an offline route.
                if (shutdownCurrentEngine() == SpeechStopOutcome.Uncertain) {
                    failSession(previousStopUncertainMessage())
                    return
                }
                excludedRouteKeys = excludedRouteKeys + routeKey(route)
                state.value = state.value.copy(
                    excludedRouteKeys = excludedRouteKeys,
                    lastFallbackReason = "${route.engineLabel} lost its network voice. The next passage will use an approved local voice if available.",
                )
                return
            }
            pauseSession(ListenPauseReason.NetworkLost, privacyMessage(ListenPauseReason.NetworkLost), stopService = true)
            return
        }
        if (index !in segments.indices) {
            pauseSession(ListenPauseReason.NetworkLost, privacyMessage(ListenPauseReason.NetworkLost), stopService = true)
            return
        }
        handleAttemptFailure(route, SpeechEngineError.Network, generation, forceOffline = true)
    }

    fun release() {
        stopInternal(notify = false)
        cancelPreview()
        platform.setServiceGoneListener(null)
        routeMonitorListener?.let { platform.stopRouteMonitor(it) }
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
                        is NextIndex.End -> {
                            if (doc.completeCoverage) {
                                val lastAnchor = segments.getOrNull(confirmed)?.let { confirmedAnchorAfterSegment(it, null) }
                                    ?: ListenAnchor(0L, 0L)
                                completeSession(lastAnchor)
                            } else {
                                pauseSession(
                                    ListenPauseReason.Gap,
                                    "Paused while the next passage loads.",
                                    stopService = true,
                                )
                            }
                        }
                        is NextIndex.Gap, null -> pauseSession(
                            ListenPauseReason.Gap,
                            "Paused while the next passage loads.",
                            stopService = true,
                        )
                    }
                }
                return
            }
            // Paused before the first segment was prepared (for example headphones-only blocked start).
            retry()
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
        resetFailureEpisode()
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
                        is NextIndex.End -> {
                            if (doc.completeCoverage) {
                                val lastAnchor = segments.getOrNull(confirmed)?.let { confirmedAnchorAfterSegment(it, null) }
                                    ?: ListenAnchor(0L, 0L)
                                completeSession(lastAnchor)
                            } else {
                                pauseSession(
                                    ListenPauseReason.Gap,
                                    "Paused while the next passage loads.",
                                    stopService = true,
                                )
                            }
                        }
                        is NextIndex.Gap, null -> pauseSession(
                            ListenPauseReason.Gap,
                            "Paused while the next passage loads.",
                            stopService = true,
                        )
                    }
                }
                return
            }
            // Initial gap before any segment was confirmed: re-prepare from the saved passage anchor.
            val anchor = ListenAnchor(
                state.value.segmentOrdinal ?: 0L,
                state.value.segmentOffset.toLong().coerceAtLeast(0L),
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
        val stopOutcome = shutdownCurrentEngine()
        cancelRouteWatch()
        abandonAudioFocus()
        serviceTimeoutJob?.cancel()
        serviceTimeoutJob = null
        pendingServiceStart = null
        serviceStarting = false
        serviceReady = false
        pendingFallbackMessage = null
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
        failureEpisodeStartedAt = null
        failureEpisodeAttempts = 0
        failureEpisodeProviderAttempts = mutableMapOf()
        discoveryAttempted = false
        discoveredLocaleTag = null
        state.value = ListenPlaybackState(
            follow = preferences.value.follow,
            headphonesOnly = preferences.value.headphonesOnly,
        ).let { reset ->
            if (stopOutcome == SpeechStopOutcome.Uncertain) reset.copy(message = previousStopUncertainMessage()) else reset
        }
        platform.stopForegroundService()
        if (notify && workId != null) {
            events.tryEmit(ListenPlaybackEvent.Stopped(workId, revisionId, readerEpoch))
        }
    }

    private fun pauseSession(reason: ListenPauseReason, message: String? = null, stopService: Boolean) {
        generation += 1
        cancelAttemptJobs()
        val stopOutcome = shutdownCurrentEngine()
        val effectiveMessage = if (stopOutcome == SpeechStopOutcome.Uncertain) {
            previousStopUncertainMessage()
        } else {
            message
        }
        cancelRouteWatch()
        abandonAudioFocus()
        pendingServiceStart = null
        serviceStarting = false
        pendingFallbackMessage = null
        serviceTimeoutJob?.cancel()
        serviceTimeoutJob = null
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
        state.value = stateAfterStop(base, reason, effectiveMessage)
        if (reason == ListenPauseReason.ContentInvalidated || reason == ListenPauseReason.ConsentRevoked) {
            document = null
            segments = emptyList()
            segmentIndex = null
            confirmedSegmentIndex = null
            currentRoute = null
            excludedRouteKeys = emptySet()
            attemptedRouteKeys = emptySet()
        }
        if (stopService || !serviceReady) {
            serviceReady = false
            platform.stopForegroundService()
        }
    }

    private fun failSession(message: String) {
        generation += 1
        cancelAttemptJobs()
        val stopOutcome = shutdownCurrentEngine()
        val effectiveMessage = if (stopOutcome == SpeechStopOutcome.Uncertain) previousStopUncertainMessage() else message
        cancelRouteWatch()
        abandonAudioFocus()
        serviceTimeoutJob?.cancel()
        serviceTimeoutJob = null
        pendingServiceStart = null
        serviceStarting = false
        serviceReady = false
        pendingFallbackMessage = null
        timerJob?.cancel()
        timerJob = null
        timerState = stopTimerState()
        timer.value = timerState
        timerRemainingMs.value = null
        activeRange.value = null
        state.value = state.value.copy(
            status = ListenPlaybackStatus.Failed,
            pauseReason = ListenPauseReason.User,
            message = effectiveMessage,
            segmentIndex = segmentIndex,
            confirmedSegmentIndex = confirmedSegmentIndex,
        )
        platform.stopForegroundService()
    }

    private fun stopForPrivacy(reason: ListenPauseReason) {
        pauseSession(reason, privacyMessage(reason), stopService = true)
    }

    private fun completeSession(anchor: ListenAnchor) {
        generation += 1
        cancelAttemptJobs()
        val stopOutcome = shutdownCurrentEngine()
        cancelRouteWatch()
        abandonAudioFocus()
        serviceTimeoutJob?.cancel()
        serviceTimeoutJob = null
        pendingServiceStart = null
        serviceStarting = false
        serviceReady = false
        pendingFallbackMessage = null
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
            message = if (stopOutcome == SpeechStopOutcome.Uncertain) previousStopUncertainMessage() else "Narration complete.",
            segmentOrdinal = anchor.ordinal,
            segmentOffset = anchor.utf16Offset.coerceAtLeast(0L).toInt(),
            confirmedSegmentIndex = confirmedSegmentIndex,
        )
        platform.stopForegroundService()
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
            } else {
                val base = current
                val firstOrdinal = segments.firstOrNull()?.ordinal ?: return
                if (firstOrdinal <= 0L) return
                val token = ++generation
                cancelAttemptJobs()
                shutdownCurrentEngine()
                pendingUtteranceId = null
                activeRange.value = null
                state.value = state.value.copy(
                    status = ListenPlaybackStatus.Preparing,
                    message = "Loading the previous passage.",
                )
                scope.launch {
                    val previousSegments = loadPreviousSegments(doc, firstOrdinal, token)
                    if (token != generation) return@launch
                    if (previousSegments == null) {
                        pauseSession(
                            ListenPauseReason.Gap,
                            "Paused while the previous passage loads.",
                            stopService = true,
                        )
                        return@launch
                    }
                    val shiftedCurrent = base + previousSegments.size
                    segments = previousSegments + segments
                    val previousTarget = if (paragraph) {
                        previousParagraphStartIndex(segments, shiftedCurrent)
                    } else {
                        nextControlSegment(shiftedCurrent, -1, segments.size)
                    }
                    if (previousTarget == null) {
                        pauseSession(
                            ListenPauseReason.Gap,
                            "Paused while the previous passage loads.",
                            stopService = true,
                        )
                    } else {
                        applySeek(doc, previousTarget)
                    }
                }
            }
            return
        }
        applySeek(doc, target)
    }

    private suspend fun loadPreviousSegments(
        doc: ListenDocument,
        beforeOrdinal: Long,
        token: Long,
    ): List<SpeechSegment>? {
        var ordinal = beforeOrdinal - 1
        var guard = 0
        while (ordinal in 0 until doc.blockCount && guard < 16) {
            guard += 1
            val block = withContext(ioDispatcher) { runCatching { doc.blockAt(ordinal) }.getOrNull() }
                ?: return null
            if (token != generation) return null
            val blockSegments = segmentBlock(block)
            if (blockSegments.isNotEmpty()) return blockSegments
            ordinal -= 1
        }
        return null
    }

    private fun resetFailureEpisode() {
        failureEpisodeStartedAt = null
        failureEpisodeAttempts = 0
        failureEpisodeProviderAttempts = mutableMapOf()
    }

    private fun applySeek(doc: ListenDocument, target: Int) {
        val segment = segments.getOrNull(target) ?: return
        resetFailureEpisode()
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
        if (audioStopUncertain) {
            callback(false, previousStopUncertainMessage())
            return
        }
        if (previewEngine != null) cancelPreview("Preview cancelled.")
        if (audioStopUncertain) {
            callback(false, previousStopUncertainMessage())
            return
        }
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
        if (route.networkRequired && !platform.online()) {
            callback(false, "Online voice is unavailable while offline.")
            return
        }
        if (preferences.value.headphonesOnly) {
            val policy = evaluateHeadphonesOnly(true, platform.currentOutput())
            if (policy != HeadphonePolicyResult.Allowed) {
                callback(
                    false,
                    privacyMessage(
                        if (policy == HeadphonePolicyResult.BlockedUncertain) ListenPauseReason.RouteUncertain
                        else ListenPauseReason.HeadphonesLost,
                    ),
                )
                return
            }
        }
        val discoveredEngine = engines.value.firstOrNull { it.enginePackage == route.enginePackage }
        if (engines.value.isNotEmpty()) {
            if (discoveredEngine == null || discoveredEngine.state != SpeechEngineState.Ready) {
                callback(false, "This engine is not ready. Refresh engines and try again.")
                return
            }
            val routePresent = discoveredEngine.voices.any { candidate ->
                routeKey(candidate.toRoute()) == routeKey(route)
            }
            if (!routePresent) {
                callback(false, "This voice is unavailable on the installed engine.")
                return
            }
        }
        val token = ++previewGeneration
        previewCallback = callback
        previewRoute = route
        val engine = platform.createEngine()
        previewEngine = engine
        startRouteWatch()
        val utteranceId = "lit-preview-$token"
        previewUtteranceId = utteranceId
        var completed = false
        fun finish(ok: Boolean, message: String?) {
            if (completed || token != previewGeneration) return
            completed = true
            previewTimeoutJob?.cancel()
            previewTimeoutJob = null
            previewUtteranceId = null
            val stopOutcome = stopEngineAndRecord(previewEngine)
            previewEngine = null
            previewRoute = null
            cancelPreviewWatchIfIdle()
            val cb = previewCallback
            previewCallback = null
            val finalMessage = if (stopOutcome == SpeechStopOutcome.Uncertain) previousStopUncertainMessage() else message
            cb?.invoke(if (stopOutcome == SpeechStopOutcome.Uncertain) false else ok, finalMessage)
        }
        val listener = object : ListenSpeechEngine.Listener {
            override fun onInit(result: SpeechEngineInitResult) {
                if (completed || token != previewGeneration || previewEngine !== engine) return
                if (result != SpeechEngineInitResult.Ready) {
                    finish(false, "This engine could not start.")
                    return
                }
                if (preferences.value.headphonesOnly) {
                    val policy = evaluateHeadphonesOnly(true, platform.currentOutput())
                    if (policy != HeadphonePolicyResult.Allowed) {
                        finish(
                            false,
                            privacyMessage(
                                if (policy == HeadphonePolicyResult.BlockedUncertain) ListenPauseReason.RouteUncertain
                                else ListenPauseReason.HeadphonesLost,
                            ),
                        )
                        return
                    }
                }
                engine.speak(
                    SpeechRequest(
                        text = NEUTRAL_PREVIEW_PHRASE,
                        utteranceId = utteranceId,
                        route = route,
                        rate = preferences.value.rate,
                        pitch = preferences.value.pitch,
                        allowUnverifiedProvider = true,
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
            delay(timeouts.previewMs)
            finish(false, "The voice preview timed out.")
        }
        engine.initialize(route.enginePackage, listener)
    }

    fun cancelPreview(message: String? = null) {
        previewGeneration += 1
        val cb = previewCallback
        previewCallback = null
        previewRoute = null
        previewTimeoutJob?.cancel()
        previewTimeoutJob = null
        previewUtteranceId = null
        val engine = previewEngine
        previewEngine = null
        val stopOutcome = stopEngineAndRecord(engine)
        cancelPreviewWatchIfIdle()
        val finalMessage = if (stopOutcome == SpeechStopOutcome.Uncertain) previousStopUncertainMessage() else message
        if (cb != null && finalMessage != null) cb(false, finalMessage)
    }

    private fun restartActiveSegmentIfSpeaking() {
        if (!state.value.isActive) return
        val doc = document ?: return
        val idx = segmentIndex ?: return
        val route = currentRoute ?: return
        shutdownCurrentEngine()
        ++generation
        cancelAttemptJobs()
        pendingUtteranceId = null
        state.value = state.value.copy(status = ListenPlaybackStatus.Preparing, message = "Updating speech settings.")
        startCandidate(route, doc, idx)
    }

    private fun onFocusChange(event: FocusEvent) {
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
        if (previewEngine != null && routeLossRequiresPause(true, output)) {
            cancelPreview(
                if (output.uncertain) privacyMessage(ListenPauseReason.RouteUncertain)
                else privacyMessage(ListenPauseReason.HeadphonesLost),
            )
        }
        if (!state.value.isActive) return
        if (routeLossRequiresPause(true, output)) {
            val reason = if (output.uncertain) ListenPauseReason.RouteUncertain else ListenPauseReason.HeadphonesLost
            stopForPrivacy(reason)
        }
    }

    private fun cancelPreviewWatchIfIdle() {
        if (!state.value.isActive) cancelRouteWatch()
    }

    private fun startRouteWatch() {
        if (!preferences.value.headphonesOnly) return
        if (routeWatchJob?.isActive == true) return
        routeWatchJob = scope.launch {
            while (true) {
                delay(timeouts.routeCheckMs)
                if (!preferences.value.headphonesOnly) return@launch
                if (previewEngine != null) {
                    val previewOutput = platform.currentOutput()
                    if (routeLossRequiresPause(true, previewOutput)) {
                        cancelPreview(
                            if (previewOutput.uncertain) privacyMessage(ListenPauseReason.RouteUncertain)
                            else privacyMessage(ListenPauseReason.HeadphonesLost),
                        )
                        return@launch
                    }
                }
                if (!state.value.isActive) {
                    if (previewEngine == null) return@launch
                    continue
                }
                val output = platform.currentOutput()
                if (routeLossRequiresPause(true, output)) {
                    val reason = if (output.uncertain) ListenPauseReason.RouteUncertain
                    else ListenPauseReason.HeadphonesLost
                    stopForPrivacy(reason)
                    return@launch
                }
            }
        }
    }

    private fun cancelRouteWatch() {
        routeWatchJob?.cancel()
        routeWatchJob = null
    }

    private fun requestAudioFocus(): Boolean {
        if (focusHeld) return true
        val granted = platform.requestAudioFocus { event -> onFocusChange(event) }
        focusHeld = granted
        return granted
    }

    private fun abandonAudioFocus() {
        if (!focusHeld) return
        platform.abandonAudioFocus()
        focusHeld = false
    }

    private fun previousStopUncertainMessage(): String =
        "Previous narration couldn't be stopped. Audio won't start again in this session; restart LitApp before playing more."

    private fun stopEngineAndRecord(engine: ListenSpeechEngine?): SpeechStopOutcome {
        if (engine == null) return SpeechStopOutcome.Stopped
        val outcome = runCatching { engine.stop() }.getOrDefault(SpeechStopOutcome.Uncertain)
        if (outcome == SpeechStopOutcome.Uncertain) audioStopUncertain = true
        runCatching { engine.shutdown() }
        return outcome
    }

    private fun shutdownEngineOnly(): SpeechStopOutcome {
        val engine = currentEngine ?: return SpeechStopOutcome.Stopped
        currentEngine = null
        engineReady = false
        return stopEngineAndRecord(engine)
    }

    private fun shutdownCurrentEngine(): SpeechStopOutcome {
        val outcome = shutdownEngineOnly()
        pendingUtteranceId = null
        pendingUtteranceIndex = null
        return outcome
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
                val now = platform.elapsedRealtime()
                if (timerExpired(timerState, now)) {
                    timerRemainingMs.value = 0L
                    pauseSession(ListenPauseReason.Timer, null, stopService = true)
                    return@launch
                }
                timerRemainingMs.value = remainingTimerMillis(timerState, now)
                delay(timeouts.timerTickMs)
            }
        }
    }

    private fun updateState(transform: (ListenPlaybackState) -> ListenPlaybackState) {
        state.value = transform(state.value)
    }

    private fun rangeForSegment(segment: SpeechSegment): ListenActiveRange =
        ListenActiveRange(segment.ordinal, segment.startOffset, segment.endOffset)

    private fun boundaryFlags(segment: SpeechSegment): Pair<Boolean, Boolean> {
        // Each Chapter maps to one Reader page, so page and chapter ends share this boundary.
        val end = isLastSegmentOfChapterOrPage(segment, document?.chapters.orEmpty())
        return end to end
    }

    private fun exhaustedMessage(candidates: List<ListenRouteCandidate>): String {
        val issues = candidates.mapNotNull { it.availability }.toSet()
        return when {
            candidates.isEmpty() -> "No speech voices were found for this language."
            issues.contains(SpeechAvailabilityIssue.ProviderNotDefault) &&
                issues.all {
                    it == SpeechAvailabilityIssue.ProviderNotDefault ||
                        it == SpeechAvailabilityIssue.NotApproved ||
                        it == SpeechAvailabilityIssue.NetworkNotApproved ||
                        it == SpeechAvailabilityIssue.LocalOnlyExcluded
                } ->
                "Android can only constrain story narration to the system default speech engine. Set the engine as the system default or use neutral voice preview."
            issues.all { it == SpeechAvailabilityIssue.NotApproved || it == SpeechAvailabilityIssue.NetworkNotApproved || it == SpeechAvailabilityIssue.LocalOnlyExcluded } ->
                "No approved voice is available for this language. Choose a voice in Listening settings."
            issues.contains(SpeechAvailabilityIssue.Offline) && issues.contains(SpeechAvailabilityIssue.LocalOnlyExcluded) ->
                "Offline. Choose a local voice or connect to the network."
            issues.contains(SpeechAvailabilityIssue.Offline) ->
                "Network lost and no approved local voice is available. Retry or choose a voice."
            issues.contains(SpeechAvailabilityIssue.EngineAbsent) && issues.all { it == SpeechAvailabilityIssue.EngineAbsent } ->
                "The selected speech engine is not installed."
            issues.contains(SpeechAvailabilityIssue.MissingData) ->
                "The voice data is missing. Choose another installed voice."
            else -> "No usable speech voice is available. Open Listening settings to choose one."
        }
    }

    private companion object {
        fun stopTimerState() = ListenTimerState()
    }
}
