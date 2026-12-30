package com.litapp.listen

import com.litapp.data.Block
import com.litapp.data.Chapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private enum class FakeServiceMode { Reject, ReadyImmediately, Delayed }

private class FakeEngine(
    var initResult: SpeechEngineInitResult = SpeechEngineInitResult.Ready,
    var providerConstraint: ProviderRecipientConstraint = ProviderRecipientConstraint.SystemDefaultRequested,
    var autoSpeak: Boolean = true,
    var stopUncertainUnlessSpeechAccepted: Boolean = false,
) : ListenSpeechEngine {
    private var initializedPackage: String? = null
    override val recipientConstraint: ProviderRecipientConstraint
        get() = if (initializedPackage == null) ProviderRecipientConstraint.Unknown else providerConstraint
    override val activeVoiceName: String?
        get() = speakRequests.lastOrNull()?.route?.voiceName
    var listener: ListenSpeechEngine.Listener? = null
        private set
    var initializeCount = 0
    val speakRequests = mutableListOf<SpeechRequest>()
    var stopCount = 0
    var stopOutcome: SpeechStopOutcome = SpeechStopOutcome.Stopped
    var shutdownCount = 0

    override fun initialize(enginePackage: String, listener: ListenSpeechEngine.Listener) {
        initializeCount += 1
        initializedPackage = enginePackage
        this.listener = listener
        listener.onInit(initResult)
    }

    override fun speak(request: SpeechRequest) {
        speakRequests += request
        val activeListener = listener ?: return
        if (autoSpeak) {
            activeListener.onStart(request.utteranceId)
            activeListener.onDone(request.utteranceId)
        }
    }

    override fun stop(): SpeechStopOutcome {
        stopCount += 1
        if (stopUncertainUnlessSpeechAccepted && speakRequests.isEmpty()) return SpeechStopOutcome.Stopped
        return stopOutcome
    }

    override fun shutdown() {
        shutdownCount += 1
    }
}

private class FakePlatform(
    var online: Boolean = true,
    var now: Long = 1_000L,
    var output: AudioOutputState = AudioOutputState(hasProtectedHeadset = true, hasSpeaker = false, uncertain = false),
    var installedEngines: List<SpeechEngineInstall> = emptyList(),
    var preferences: ListenPreferences = ListenPreferences(),
    var consent: ListenConsentState = ListenConsentState(),
    var failConsentSave: Boolean = false,
    var pendingConsentRevocation: Boolean = false,
    var failPreferenceSave: Boolean = false,
    var serviceMode: FakeServiceMode = FakeServiceMode.ReadyImmediately,
    var grantFocus: Boolean = true,
    var notifyAllowed: Boolean = true,
    val engineQueue: ArrayDeque<FakeEngine> = ArrayDeque(),
) : ListenPlaybackPlatform {
    val createdEngines = mutableListOf<FakeEngine>()
    val discoveryLocales = mutableListOf<String?>()
    var discoveryCount = 0
    var focusRequests = 0
    var focusAbandons = 0
    var serviceStarts = 0
    var serviceStops = 0
    var consentSaves = 0
    var preferenceSaves = 0
    private var focusCallback: ((FocusEvent) -> Unit)? = null
    private var routeListener: ((AudioOutputState) -> Unit)? = null
    var lastServiceReady: (() -> Unit)? = null
        private set
    var lastServiceFailed: ((String?) -> Unit)? = null
        private set
    private var serviceGoneListener: (() -> Unit)? = null

    fun emitServiceGone() {
        serviceGoneListener?.invoke()
    }

    override fun setServiceGoneListener(listener: (() -> Unit)?) {
        serviceGoneListener = listener
    }
    val savedConsents = mutableListOf<ListenConsentState>()

    fun enqueueEngine(engine: FakeEngine = FakeEngine()): FakeEngine {
        engineQueue.addLast(engine)
        return engine
    }

    fun emitFocus(event: FocusEvent) {
        focusCallback?.invoke(event)
    }

    fun emitRoute(outputState: AudioOutputState) {
        output = outputState
        routeListener?.invoke(outputState)
    }

    override fun online(): Boolean = online
    override fun elapsedRealtime(): Long = now
    override fun createEngine(): ListenSpeechEngine {
        val engine = engineQueue.removeFirstOrNull() ?: FakeEngine()
        createdEngines += engine
        return engine
    }

    override fun discoverEngines(localeTag: String?, callback: (List<SpeechEngineInstall>) -> Unit) {
        discoveryCount += 1
        discoveryLocales += localeTag
        callback(installedEngines)
    }

    override fun post(block: () -> Unit) = block()
    override fun loadPreferences(): ListenPreferences = preferences
    override fun savePreferences(preferences: ListenPreferences): Boolean {
        preferenceSaves += 1
        if (failPreferenceSave) return false
        this.preferences = preferences
        return true
    }

    override fun loadConsent(): ListenConsentState = consent
    override fun saveConsent(consent: ListenConsentState): Boolean {
        consentSaves += 1
        if (failConsentSave) return false
        this.consent = consent
        pendingConsentRevocation = false
        savedConsents += consent
        return true
    }

    override fun hasPendingConsentRevocation(): Boolean = pendingConsentRevocation

    override fun currentOutput(): AudioOutputState = output
    override fun startRouteMonitor(listener: (AudioOutputState) -> Unit) {
        routeListener = listener
        listener(output)
    }

    override fun stopRouteMonitor(listener: (AudioOutputState) -> Unit) {
        if (routeListener === listener) routeListener = null
    }

    override fun requestAudioFocus(onFocusChange: (FocusEvent) -> Unit): Boolean {
        focusRequests += 1
        if (!grantFocus) return false
        focusCallback = onFocusChange
        return true
    }

    override fun abandonAudioFocus() {
        focusAbandons += 1
        focusCallback = null
    }

    override fun notificationsAllowed(): Boolean = notifyAllowed

    override fun startForegroundService(onReady: () -> Unit, onFailed: (String?) -> Unit): Boolean {
        serviceStarts += 1
        lastServiceReady = onReady
        lastServiceFailed = onFailed
        return when (serviceMode) {
            FakeServiceMode.Reject -> false
            FakeServiceMode.ReadyImmediately -> {
                onReady()
                true
            }
            FakeServiceMode.Delayed -> true
        }
    }

    override fun stopForegroundService() {
        serviceStops += 1
    }
}

class ListenPlaybackControllerTest {
    private val localVoice = SpeechVoice(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-local",
        localeTag = "en-US",
        networkRequired = false,
    )
    private val onlineVoice = localVoice.copy(voiceName = "en-us-online", networkRequired = true)
    private val googleLocalInstall = SpeechEngineInstall(
        GOOGLE_TTS_PACKAGE,
        GOOGLE_ENGINE_LABEL,
        SpeechEngineState.Ready,
        listOf(localVoice),
        isSystemDefault = true,
    )
    private val googleBothInstall = SpeechEngineInstall(
        GOOGLE_TTS_PACKAGE,
        GOOGLE_ENGINE_LABEL,
        SpeechEngineState.Ready,
        listOf(onlineVoice, localVoice),
        isSystemDefault = true,
    )
    private val localOnlyConsent = ListenConsentState(
        approvedEngines = setOf(GOOGLE_TTS_PACKAGE),
        networkApprovedEngines = emptySet(),
        localOnly = true,
    )
    private val googleOnlineConsent = ListenConsentState(
        approvedEngines = setOf(GOOGLE_TTS_PACKAGE),
        networkApprovedEngines = setOf(GOOGLE_TTS_PACKAGE),
        localOnly = false,
    )
    private val sourceAllowsOffDevice = ListenSourcePolicy(
        allowsNarration = true,
        allowsOnDeviceSynthesis = true,
        allowsOffDeviceProcessing = true,
        allowsExternalEngineProcessing = true,
        evidenceNeeded = null,
    )

    private fun document(
        blocks: List<String>,
        sourcePolicy: ListenSourcePolicy = DefaultListenSourcePolicy,
        readerEpoch: Long = 7L,
        loadedBlocks: Map<Long, Block>? = null,
        blockCount: Long = blocks.size.toLong(),
        partial: Boolean = false,
        pagesDone: Int = 0,
        pagesTotal: Int = 0,
        chapters: List<Chapter> = emptyList(),
    ): ListenDocument = ListenDocument(
        workId = "lit:test",
        revisionId = 11L,
        blockCount = blockCount,
        partial = partial,
        pagesDone = pagesDone,
        pagesTotal = pagesTotal,
        loadedBlocks = loadedBlocks ?: blocks.mapIndexed { index, text ->
            Block(index.toLong(), 0L, text)
        }.associateBy { it.ordinal },
        chapters = chapters,
        languageTag = "en-US",
        readerEpoch = readerEpoch,
        sourcePolicy = sourcePolicy,
    )

    private fun controller(
        platform: FakePlatform,
        timeouts: ListenTimeouts = ListenTimeouts(
            engineInitMs = 5_000L,
            firstAudioMs = 5_000L,
            segmentTimeoutCalculator = { _, _ -> 5_000L },
            previewMs = 5_000L,
            serviceReadyMs = 5_000L,
            failoverMaxElapsedMs = 60_000L,
            failoverMaxAttempts = 6,
            failoverMaxPerProvider = 2,
            timerTickMs = 5_000L,
            routeCheckMs = 5_000L,
        ),
    ): ListenPlaybackController =
        ListenPlaybackController(
            platform = platform,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            ioDispatcher = Dispatchers.Unconfined,
            timeouts = timeouts,
        )

    @Test
    fun consecutiveSegmentsReuseOneEngineAndFocus() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One. Two.", "Three.")), ListenAnchor(0L, 0L))

        assertEquals(1, engine.initializeCount)
        assertEquals(1, platform.focusRequests)
        assertEquals(1, platform.serviceStarts)
        assertEquals(listOf("One."), engine.speakRequests.map { it.text })
        assertTrue(controller.state.value.isActive)

        fun completeCurrent() {
            val request = engine.speakRequests.last()
            engine.listener!!.onStart(request.utteranceId)
            engine.listener!!.onDone(request.utteranceId)
        }
        completeCurrent()
        assertEquals(1, engine.initializeCount)
        assertEquals(0, engine.shutdownCount)
        assertEquals(listOf("One.", "Two."), engine.speakRequests.map { it.text })
        completeCurrent()
        assertEquals(1, engine.initializeCount)
        assertEquals(0, engine.shutdownCount)
        assertEquals(listOf("One.", "Two.", "Three."), engine.speakRequests.map { it.text })
        assertEquals(1, platform.focusRequests)
        assertTrue(controller.state.value.isActive)

        completeCurrent()
        assertEquals(ListenPlaybackStatus.Completed, controller.state.value.status)
        assertEquals(1, engine.initializeCount)
        assertEquals(1, engine.shutdownCount)
        controller.release()
    }

    @Test
    fun networkLossFailsOverToApprovedLocalVoiceAndNeverAutoUpgrades() {
        val onlineEngine = FakeEngine(autoSpeak = false)
        val localEngine = FakeEngine(autoSpeak = true)
        val platform = FakePlatform(
            online = true,
            installedEngines = listOf(googleBothInstall),
            consent = googleOnlineConsent,
        ).also {
            it.enqueueEngine(onlineEngine)
            it.enqueueEngine(localEngine)
        }
        val controller = controller(platform)
        val doc = document(listOf("Hello world."), sourcePolicy = sourceAllowsOffDevice)
        controller.start(doc, ListenAnchor(0L, 0L))
        assertEquals(1, onlineEngine.speakRequests.size)
        assertEquals(1, platform.serviceStarts)
        assertEquals(routeKey(onlineVoice.toRoute()), controller.state.value.routeKey)

        platform.now += 100L
        platform.online = false
        controller.onNetworkChanged(false)

        assertEquals(1, onlineEngine.shutdownCount)
        assertEquals(1, localEngine.initializeCount)
        assertEquals(listOf("Hello world."), localEngine.speakRequests.map { it.text })
        assertEquals(1, platform.serviceStarts)
        assertEquals(routeKey(localVoice.toRoute()), controller.state.value.routeKey)

        platform.online = true
        controller.onNetworkChanged(true)
        assertEquals(2, platform.createdEngines.size)
        assertEquals(1, onlineEngine.initializeCount)
        assertTrue(controller.state.value.status == ListenPlaybackStatus.Completed)
        controller.release()
    }

    @Test
    fun networkLossWithoutApprovedLocalVoicePausesExhausted() {
        val onlineEngine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            online = true,
            installedEngines = listOf(
                SpeechEngineInstall(
                    GOOGLE_TTS_PACKAGE,
                    GOOGLE_ENGINE_LABEL,
                    SpeechEngineState.Ready,
                    listOf(onlineVoice),
                    isSystemDefault = true,
                ),
            ),
            consent = googleOnlineConsent,
        ).also { it.enqueueEngine(onlineEngine) }
        val controller = controller(platform)
        controller.start(document(listOf("Hello world."), sourcePolicy = sourceAllowsOffDevice), ListenAnchor(0L, 0L))
        platform.online = false
        controller.onNetworkChanged(false)

        assertEquals(1, onlineEngine.shutdownCount)
        assertEquals(1, platform.createdEngines.size)
        assertEquals(ListenPlaybackStatus.Exhausted, controller.state.value.status)
        assertTrue(controller.state.value.message.orEmpty().contains("Network lost"))
        assertTrue(controller.state.value.message.orEmpty().contains("local voice"))
        controller.release()
    }

    @Test
    fun defaultSourcePolicyBlocksOnlineNarrativeBeforeAnyEngineOrService() {
        val platform = FakePlatform(
            installedEngines = listOf(
                SpeechEngineInstall(
                    GOOGLE_TTS_PACKAGE,
                    GOOGLE_ENGINE_LABEL,
                    SpeechEngineState.Ready,
                    listOf(onlineVoice),
                    isSystemDefault = true,
                ),
            ),
            consent = googleOnlineConsent,
        )
        val controller = controller(platform)
        controller.start(document(listOf("Secret prose.")), ListenAnchor(0L, 0L))

        assertEquals(0, platform.createdEngines.size)
        assertEquals(0, platform.serviceStarts)
        assertEquals(0, platform.focusRequests)
        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(ListenPauseReason.AccessLost, controller.state.value.pauseReason)
        assertTrue(controller.state.value.message.orEmpty().contains("source"))
        controller.release()
    }

    @Test
    fun defaultSourcePolicySkipsOnlineRouteAndUsesLocalGoogleWithoutPausing() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleBothInstall),
            consent = googleOnlineConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("Plain prose.")), ListenAnchor(0L, 0L))

        assertEquals(1, platform.createdEngines.size)
        assertEquals(listOf("Plain prose."), engine.speakRequests.map { it.text })
        assertEquals(routeKey(localVoice.toRoute()), routeKey(engine.speakRequests.single().route))
        assertTrue(controller.state.value.isActive)
        controller.stop()
        controller.release()
    }

    @Test
    fun prohibitedSourceBlocksLocalNarrationWithoutEngineOrService() {
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        )
        val controller = controller(platform)
        controller.start(
            document(
                listOf("Protected prose."),
                sourcePolicy = ListenSourcePolicy(
                    allowsNarration = false,
                    allowsOnDeviceSynthesis = false,
                    allowsOffDeviceProcessing = false,
                    allowsExternalEngineProcessing = false,
                    evidenceNeeded = null,
                ),
            ),
            ListenAnchor(0L, 0L),
        )
        assertEquals(0, platform.createdEngines.size)
        assertEquals(0, platform.serviceStarts)
        assertEquals(ListenPauseReason.AccessLost, controller.state.value.pauseReason)
        assertTrue(controller.state.value.message.orEmpty().contains("doesn't allow"))
        controller.release()
    }

    @Test
    fun defaultSourcePolicyAllowsLocalGoogleNarration() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("Plain prose.")), ListenAnchor(0L, 0L))

        assertEquals(1, platform.createdEngines.size)
        assertEquals(1, engine.speakRequests.size)
        assertTrue(controller.state.value.isActive)
        controller.stop()
        controller.release()
    }

    @Test
    fun disallowedOnlineRouteStillAllowsNeutralPreviewOnly() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            online = true,
            installedEngines = listOf(
                SpeechEngineInstall(
                    GOOGLE_TTS_PACKAGE,
                    GOOGLE_ENGINE_LABEL,
                    SpeechEngineState.Ready,
                    listOf(onlineVoice),
                    isSystemDefault = true,
                ),
            ),
            consent = googleOnlineConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        var result: Pair<Boolean, String?>? = null
        controller.previewVoice(onlineVoice.toRoute()) { ok, message -> result = ok to message }
        val request = engine.speakRequests.single()
        assertEquals(NEUTRAL_PREVIEW_PHRASE, request.text)
        engine.listener!!.onDone(request.utteranceId)
        assertEquals(true, result?.first)
        assertTrue(controller.state.value.workId == null)
        controller.release()
    }

    @Test
    fun failedConsentSaveKeepsPreviousGrantAndReportsFailure() {
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            failConsentSave = true,
        )
        val controller = controller(platform)
        val approved = controller.setLocalOnly(false)
        assertFalse(approved)
        assertEquals(localOnlyConsent, controller.consent.value)
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't be saved"))
        assertEquals(0, platform.createdEngines.size)

        platform.failConsentSave = false
        assertTrue(controller.setLocalOnly(false))
        assertEquals(false, controller.consent.value.localOnly)
        assertEquals(0, platform.createdEngines.size)
        assertEquals(ListenPlaybackStatus.Idle, controller.state.value.status)
        controller.release()
    }

    @Test
    fun narrowingConsentStopsActiveNarrationAndFailsClosedWhenSaveFails() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleBothInstall),
            consent = googleOnlineConsent,
            failConsentSave = true,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("Hello."), sourcePolicy = sourceAllowsOffDevice), ListenAnchor(0L, 0L))
        assertTrue(controller.state.value.isActive)
        val oldRequest = engine.speakRequests.single()

        assertFalse(controller.setLocalOnly(true))
        assertTrue(engine.shutdownCount >= 1)
        assertTrue(controller.state.value.status == ListenPlaybackStatus.Idle)
        val failClosed = effectiveConsent(googleOnlineConsent, setLocalOnly(googleOnlineConsent, true))
        assertEquals(failClosed, controller.consent.value)
        assertTrue(controller.state.value.message.orEmpty().contains("revoked"))
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't be saved"))

        engine.listener?.onStart(oldRequest.utteranceId)
        engine.listener?.onDone(oldRequest.utteranceId)
        assertEquals(ListenPlaybackStatus.Idle, controller.state.value.status)

        platform.pendingConsentRevocation = true
        platform.failConsentSave = false
        val savesBeforeRetry = platform.consentSaves
        assertTrue(controller.retryPendingConsentSave())
        assertTrue(platform.consentSaves > savesBeforeRetry)
        assertEquals(failClosed, controller.consent.value)
        assertNull(controller.state.value.message)
        // Retry must still persist when a marker write failed and no marker exists on disk.
        platform.pendingConsentRevocation = false
        val savesAfterFirstRetry = platform.consentSaves
        assertTrue(controller.retryPendingConsentSave())
        assertTrue(platform.consentSaves > savesAfterFirstRetry)
        controller.release()
    }

    @Test
    fun nonSystemDefaultProviderIsRefusedForNarrativeAndNeverSpeaks() {
        val substituted = FakeEngine(
            providerConstraint = ProviderRecipientConstraint.NonDefaultRequested,
            autoSpeak = false,
        )
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(substituted) }
        val controller = controller(platform)
        controller.start(document(listOf("Protected prose.")), ListenAnchor(0L, 0L))

        assertTrue(substituted.speakRequests.isEmpty())
        assertEquals(1, substituted.shutdownCount)
        assertEquals(ListenPlaybackStatus.Exhausted, controller.state.value.status)
        controller.release()
    }

    @Test
    fun disabledNotificationsFailClosedBeforeServiceOrEngine() {
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            notifyAllowed = false,
        )
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        assertEquals(0, platform.createdEngines.size)
        assertEquals(0, platform.serviceStarts)
        assertEquals(0, platform.focusRequests)
        assertEquals(ListenPlaybackStatus.Failed, controller.state.value.status)
        assertTrue(controller.state.value.message.orEmpty().contains("Notifications are off"))
        controller.release()
    }

    @Test
    fun rejectedForegroundServiceFailsWithoutCreatingEngineAndRetryCanStart() {
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            serviceMode = FakeServiceMode.Reject,
        )
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        assertEquals(0, platform.createdEngines.size)
        assertEquals(1, platform.serviceStarts)
        assertEquals(ListenPlaybackStatus.Failed, controller.state.value.status)
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't start"))

        val engine = platform.enqueueEngine(FakeEngine(autoSpeak = false))
        platform.serviceMode = FakeServiceMode.ReadyImmediately
        controller.retry()
        assertEquals(2, platform.serviceStarts)
        assertEquals(1, engine.initializeCount)
        assertEquals(listOf("One."), engine.speakRequests.map { it.text })
        val retriedRequest = engine.speakRequests.single()
        engine.listener?.onStart(retriedRequest.utteranceId)
        assertEquals(ListenPlaybackStatus.Playing, controller.state.value.status)
        controller.stop()
        controller.release()
    }

    @Test
    fun delayedServiceReadyWaitsBeforeEngineAndLateFailureFailsClosed() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            serviceMode = FakeServiceMode.Delayed,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        assertEquals(1, platform.serviceStarts)
        assertEquals(0, platform.createdEngines.size)
        assertEquals(0, engine.initializeCount)
        assertTrue(controller.state.value.status == ListenPlaybackStatus.Preparing)

        platform.lastServiceReady?.invoke()
        assertEquals(1, platform.createdEngines.size)
        assertEquals(1, engine.initializeCount)
        assertEquals(listOf("One."), engine.speakRequests.map { it.text })
        controller.stop()

        val failing = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            serviceMode = FakeServiceMode.Delayed,
        )
        val failingController = controller(failing)
        failingController.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        failing.lastServiceFailed?.invoke("Foreground promotion denied")
        assertEquals(ListenPlaybackStatus.Failed, failingController.state.value.status)
        assertEquals(0, failing.createdEngines.size)
        assertTrue(failing.serviceStops >= 1)
        failingController.release()
        controller.release()
    }

    @Test
    fun lateCallbacksAfterStopAreIgnored() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One. Two.")), ListenAnchor(0L, 0L))
        val request = engine.speakRequests.single()
        controller.stop()
        assertEquals(ListenPlaybackStatus.Idle, controller.state.value.status)

        engine.listener?.onStart(request.utteranceId)
        engine.listener?.onDone(request.utteranceId)
        engine.listener?.onError(request.utteranceId, SpeechEngineError.SpeakFailed)
        engine.listener?.onInit(SpeechEngineInitResult.Ready)

        assertEquals(listOf("One."), engine.speakRequests.map { it.text })
        assertEquals(ListenPlaybackStatus.Idle, controller.state.value.status)
        controller.release()
    }

    @Test
    fun focusLossPausesAndGainDoesNotAutoResume() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        assertTrue(controller.state.value.isActive)

        platform.emitFocus(FocusEvent.TransientLoss)
        assertEquals(ListenPlaybackStatus.PausedForFocus, controller.state.value.status)
        assertEquals(1, engine.shutdownCount)
        val createdBeforeGain = platform.createdEngines.size
        platform.emitFocus(FocusEvent.Gain)
        assertEquals(ListenPlaybackStatus.PausedForFocus, controller.state.value.status)
        assertEquals(createdBeforeGain, platform.createdEngines.size)
        assertTrue(engine.speakRequests.size == 1)
        controller.release()
    }

    @Test
    fun headphonesOnlyBlocksPlaybackAndPreviewOnUncertainRoute() {
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            preferences = ListenPreferences(headphonesOnly = true),
            output = AudioOutputState(hasProtectedHeadset = false, hasSpeaker = false, uncertain = true),
        )
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        assertEquals(ListenPlaybackStatus.PausedForPrivacy, controller.state.value.status)
        assertEquals(0, platform.createdEngines.size)
        assertTrue(controller.state.value.message.orEmpty().contains("route"))

        var previewResult: Pair<Boolean, String?>? = null
        controller.previewVoice(localVoice.toRoute()) { ok, message -> previewResult = ok to message }
        assertEquals(false, previewResult?.first)
        assertEquals(0, platform.createdEngines.size)
        controller.release()
    }

    @Test
    fun resumeAfterHeadphonesOnlyBlockedStartPreparesFromSavedAnchor() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            preferences = ListenPreferences(headphonesOnly = true),
            output = AudioOutputState(hasProtectedHeadset = false, hasSpeaker = false, uncertain = false),
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("Zero.", "One.")), ListenAnchor(1L, 0L))
        assertEquals(ListenPlaybackStatus.PausedForPrivacy, controller.state.value.status)
        assertEquals(0, platform.createdEngines.size)

        platform.output = AudioOutputState(hasProtectedHeadset = true, hasSpeaker = false, uncertain = false)
        controller.resume()

        assertEquals(1, engine.initializeCount)
        assertEquals(listOf("One."), engine.speakRequests.map { it.text })
        assertTrue(controller.state.value.isActive)
        controller.stop()
        controller.release()
    }

    @Test
    fun routeLossDuringPlaybackPausesBeforeNextSentenceAndDoesNotResumeOnReconnect() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            preferences = ListenPreferences(headphonesOnly = true),
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One. Two.")), ListenAnchor(0L, 0L))
        assertTrue(controller.state.value.isActive)

        platform.emitRoute(AudioOutputState(hasProtectedHeadset = false, hasSpeaker = true, uncertain = true))
        assertEquals(ListenPlaybackStatus.PausedForPrivacy, controller.state.value.status)
        assertEquals(1, engine.shutdownCount)

        val beforeReconnect = engine.speakRequests.size
        platform.emitRoute(AudioOutputState(hasProtectedHeadset = true, hasSpeaker = false, uncertain = false))
        assertEquals(ListenPlaybackStatus.PausedForPrivacy, controller.state.value.status)
        assertEquals(beforeReconnect, engine.speakRequests.size)
        controller.release()
    }

    @Test
    fun paragraphTimerBoundaryStopsBeforeNextBlockAndResumeDoesNotRepeat() {
        val first = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(first) }
        val controller = controller(platform)
        controller.start(document(listOf("One.", "Two.")), ListenAnchor(0L, 0L))
        controller.setTimer(ListenTimerOption.EndOfParagraph)
        val request = first.speakRequests.single()
        first.listener!!.onDone(request.utteranceId)

        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(ListenPauseReason.Timer, controller.state.value.pauseReason)
        assertEquals(listOf("One."), first.speakRequests.map { it.text })
        assertEquals(1, first.shutdownCount)

        val second = platform.enqueueEngine(FakeEngine(autoSpeak = false))
        controller.resume()
        assertEquals(listOf("Two."), second.speakRequests.map { it.text })
        assertTrue(controller.state.value.isActive)
        controller.stop()
        controller.release()
    }

    @Test
    fun retryStartsAFreshFailoverEpisodeAfterBudgetExhaustion() {
        val timeouts = ListenTimeouts(
            engineInitMs = 5_000L,
            firstAudioMs = 5_000L,
            segmentTimeoutCalculator = { _, _ -> 5_000L },
            previewMs = 5_000L,
            serviceReadyMs = 5_000L,
            failoverMaxElapsedMs = 60_000L,
            failoverMaxAttempts = 2,
            failoverMaxPerProvider = 5,
            timerTickMs = 5_000L,
            routeCheckMs = 5_000L,
        )
        val failOnline = FakeEngine(initResult = SpeechEngineInitResult.Failed)
        val failLocal = FakeEngine(initResult = SpeechEngineInitResult.Failed)
        val retryFail = FakeEngine(initResult = SpeechEngineInitResult.Failed)
        val retrySuccess = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            online = true,
            installedEngines = listOf(googleBothInstall),
            consent = googleOnlineConsent,
        ).also {
            it.enqueueEngine(failOnline)
            it.enqueueEngine(failLocal)
            it.enqueueEngine(retryFail)
            it.enqueueEngine(retrySuccess)
        }
        val controller = controller(platform, timeouts)
        controller.start(document(listOf("One."), sourcePolicy = sourceAllowsOffDevice), ListenAnchor(0L, 0L))
        assertEquals(2, platform.createdEngines.size)
        assertEquals(1, failOnline.shutdownCount)
        assertEquals(1, failLocal.shutdownCount)
        assertEquals(ListenPlaybackStatus.Exhausted, controller.state.value.status)

        controller.retry()
        assertEquals(4, platform.createdEngines.size)
        assertEquals(listOf("One."), retrySuccess.speakRequests.map { it.text })
        assertEquals(routeKey(onlineVoice.toRoute()), routeKey(retrySuccess.speakRequests.single().route))
        assertTrue(controller.state.value.isActive)
        controller.stop()
        controller.release()
    }

    @Test
    fun previewRequestReplacesExistingPreviewEvenWhenNewRouteIsInvalid() {
        val previewEngine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(previewEngine) }
        val controller = controller(platform)
        var firstResult: Pair<Boolean, String?>? = null
        controller.previewVoice(localVoice.toRoute()) { ok, message -> firstResult = ok to message }
        assertEquals(NEUTRAL_PREVIEW_PHRASE, previewEngine.speakRequests.single().text)

        var invalidResult: Pair<Boolean, String?>? = null
        controller.previewVoice(onlineVoice.toRoute()) { ok, message -> invalidResult = ok to message }
        assertEquals(false, invalidResult?.first)
        assertTrue(invalidResult?.second.orEmpty().contains("Approve"))
        assertTrue(previewEngine.shutdownCount >= 1)
        assertEquals(false, firstResult?.first)
        controller.release()
    }

    @Test
    fun cancelPreviewWithReasonNotifiesCallbackAndIgnoresLateCompletion() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        var result: Pair<Boolean, String?>? = null
        controller.previewVoice(localVoice.toRoute()) { ok, message -> result = ok to message }
        val request = engine.speakRequests.single()

        controller.cancelPreview("Preview cancelled.")

        assertEquals(false, result?.first)
        assertEquals("Preview cancelled.", result?.second)
        assertEquals(1, engine.shutdownCount)
        engine.listener!!.onDone(request.utteranceId)
        assertEquals("Preview cancelled.", result?.second)
        controller.release()
    }

    @Test
    fun cancelPreviewOnExitShutsDownWithoutCallbackAndAllowsNextPreview() {
        val firstEngine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(firstEngine) }
        val controller = controller(platform)
        var result: Pair<Boolean, String?>? = null
        controller.previewVoice(localVoice.toRoute()) { ok, message -> result = ok to message }
        val request = firstEngine.speakRequests.single()

        controller.cancelPreview()

        assertNull(result)
        assertEquals(1, firstEngine.shutdownCount)
        firstEngine.listener!!.onDone(request.utteranceId)
        assertNull(result)

        val secondEngine = platform.enqueueEngine(FakeEngine(autoSpeak = true))
        controller.previewVoice(localVoice.toRoute()) { ok, message -> result = ok to message }
        assertEquals(true, result?.first)
        assertNull(result?.second)
        assertEquals(NEUTRAL_PREVIEW_PHRASE, secondEngine.speakRequests.single().text)
        controller.release()
    }

    @Test
    fun previewAllowsNeutralPhraseForNonDefaultEngineButNarrationDoesNot() {
        val previewEngine = FakeEngine(
            providerConstraint = ProviderRecipientConstraint.NonDefaultRequested,
            autoSpeak = false,
        )
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(previewEngine) }
        val controller = controller(platform)
        var result: Pair<Boolean, String?>? = null
        controller.previewVoice(localVoice.toRoute()) { ok, message -> result = ok to message }
        val request = previewEngine.speakRequests.single()
        assertEquals(NEUTRAL_PREVIEW_PHRASE, request.text)
        assertTrue(request.allowUnverifiedProvider)
        previewEngine.listener!!.onDone(request.utteranceId)
        assertEquals(true, result?.first)
        controller.release()
    }

    @Test
    fun headphonesOnlySaveFailureLeavesPolicyAndStateUnchanged() {
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            failPreferenceSave = true,
        )
        val controller = controller(platform)
        controller.setHeadphonesOnly(true)
        assertFalse(controller.preferences.value.headphonesOnly)
        assertFalse(controller.state.value.headphonesOnly)
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't be saved"))
        controller.release()
    }

    @Test
    fun partialDocumentUpdateAppendsOnlyContiguousLoadedBlocksInOrder() {
        val engine = FakeEngine(autoSpeak = false)
        val block0 = Block(0L, 0L, "Zero.")
        val block1 = Block(1L, 0L, "One.")
        val block2 = Block(2L, 0L, "Two.")
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(
            document(
                blocks = emptyList(),
                loadedBlocks = mapOf(0L to block0),
                blockCount = 3L,
                partial = true,
                pagesDone = 1,
                pagesTotal = 2,
            ),
            ListenAnchor(0L, 0L),
        )
        val first = engine.speakRequests.single()
        engine.listener!!.onDone(first.utteranceId)
        assertEquals(ListenPlaybackStatus.Gap, controller.state.value.status)

        val secondEngine = platform.enqueueEngine(FakeEngine(autoSpeak = true))
        controller.updateDocumentBlocks(
            workId = "lit:test",
            revisionId = 11L,
            manifest = com.litapp.data.ReaderManifest(
                workId = "lit:test",
                revisionId = 11L,
                blockCount = 3L,
                chapters = emptyList(),
                partial = true,
                pagesTotal = 2,
                pagesDone = 2,
            ),
            blocks = listOf(block2, block1),
        )
        controller.retry()
        assertEquals(listOf("One.", "Two."), secondEngine.speakRequests.map { it.text })
        assertEquals(engine.speakRequests.map { it.text }, listOf("Zero."))
        controller.stop()
        controller.release()
    }

    @Test
    fun fallbackMessageIsShownOnlyAfterFallbackActuallyStarts() {
        val failedOnline = FakeEngine(initResult = SpeechEngineInitResult.Failed, autoSpeak = false)
        val local = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            online = true,
            installedEngines = listOf(googleBothInstall),
            consent = googleOnlineConsent,
        ).also {
            it.enqueueEngine(failedOnline)
            it.enqueueEngine(local)
        }
        val controller = controller(platform)
        controller.start(document(listOf("One."), sourcePolicy = sourceAllowsOffDevice), ListenAnchor(0L, 0L))

        assertEquals(listOf("One."), local.speakRequests.map { it.text })
        assertFalse(controller.state.value.message.orEmpty().contains("Switched"))
        assertNull(controller.state.value.lastFallbackReason)

        val request = local.speakRequests.single()
        local.listener!!.onStart(request.utteranceId)
        assertTrue(controller.state.value.message.orEmpty().contains("Switched to"))
        assertTrue(controller.state.value.lastFallbackReason.orEmpty().contains("Switched to"))
        controller.stop()
        controller.release()
    }

    @Test
    fun uncertainStopBlocksFailoverAndFurtherEngines() {
        val failing = FakeEngine(initResult = SpeechEngineInitResult.Failed, autoSpeak = false)
        failing.stopOutcome = SpeechStopOutcome.Uncertain
        val platform = FakePlatform(
            online = true,
            installedEngines = listOf(googleBothInstall),
            consent = googleOnlineConsent,
        ).also {
            it.enqueueEngine(failing)
            it.enqueueEngine(FakeEngine(autoSpeak = false))
        }
        val controller = controller(platform)
        controller.start(document(listOf("One."), sourcePolicy = sourceAllowsOffDevice), ListenAnchor(0L, 0L))

        assertEquals(1, platform.createdEngines.size)
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't be stopped"))
        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)

        controller.retry()
        assertEquals(1, platform.createdEngines.size)
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't be stopped"))
        controller.release()
    }

    @Test
    fun followUpSentenceTimesOutWithoutOnStartAtFirstAudioBudget() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(
            platform,
            ListenTimeouts(
                engineInitMs = 5_000L,
                firstAudioMs = 20L,
                segmentTimeoutCalculator = { _, _ -> 5_000L },
                previewMs = 5_000L,
                serviceReadyMs = 5_000L,
                failoverMaxElapsedMs = 60_000L,
                failoverMaxAttempts = 6,
                failoverMaxPerProvider = 2,
                timerTickMs = 5_000L,
                routeCheckMs = 5_000L,
            ),
        )
        controller.start(document(listOf("One. Two.")), ListenAnchor(0L, 0L))
        val first = engine.speakRequests.single()
        engine.listener!!.onStart(first.utteranceId)
        engine.listener!!.onDone(first.utteranceId)
        assertEquals(listOf("One.", "Two."), engine.speakRequests.map { it.text })

        Thread.sleep(120L)
        assertFalse(controller.state.value.status == ListenPlaybackStatus.Playing)
        assertFalse(controller.state.value.status == ListenPlaybackStatus.Preparing)
        assertTrue(controller.state.value.message.orEmpty().contains("No approved voice remains available"))
        controller.release()
    }

    @Test
    fun uncertainStopIsSurfacedOnUserPause() {
        val engine = FakeEngine(autoSpeak = false)
        engine.stopOutcome = SpeechStopOutcome.Uncertain
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        val request = engine.speakRequests.single()
        engine.listener!!.onStart(request.utteranceId)

        controller.pause()
        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't be stopped"))
        controller.resume()
        assertEquals(1, platform.createdEngines.size)
        controller.release()
    }

    @Test
    fun uncertainStopIsSurfacedOnUserStop() {
        val engine = FakeEngine(autoSpeak = false)
        engine.stopOutcome = SpeechStopOutcome.Uncertain
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        val request = engine.speakRequests.single()
        engine.listener!!.onStart(request.utteranceId)

        controller.stop()
        assertEquals(ListenPlaybackStatus.Idle, controller.state.value.status)
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't be stopped"))
        controller.release()
    }

    @Test
    fun betweenBlockNetworkLossWaitsForBlockAndUsesLocalVoiceOnlyAfterItStarts() {
        val onlineEngine = FakeEngine(autoSpeak = false)
        val localEngine = FakeEngine(autoSpeak = false)
        val block0 = Block(0L, 0L, "Zero.")
        val block1 = Block(1L, 0L, "One.")
        val pending = kotlinx.coroutines.CompletableDeferred<Block?>()
        val platform = FakePlatform(
            online = true,
            installedEngines = listOf(googleBothInstall),
            consent = googleOnlineConsent,
        ).also {
            it.enqueueEngine(onlineEngine)
            it.enqueueEngine(localEngine)
        }
        val controller = controller(platform)
        val doc = ListenDocument(
            workId = "lit:test",
            revisionId = 11L,
            blockCount = 2L,
            partial = false,
            pagesDone = 0,
            pagesTotal = 0,
            loadedBlocks = null,
            languageTag = "en-US",
            readerEpoch = 7L,
            sourcePolicy = sourceAllowsOffDevice,
            loadBlock = { ordinal -> if (ordinal == 0L) block0 else pending.await() },
        )
        controller.start(doc, ListenAnchor(0L, 0L))
        val request = onlineEngine.speakRequests.single()
        onlineEngine.listener!!.onStart(request.utteranceId)
        onlineEngine.listener!!.onDone(request.utteranceId)
        assertTrue(controller.state.value.status == ListenPlaybackStatus.Preparing)

        platform.online = false
        controller.onNetworkChanged(false)
        assertTrue(controller.state.value.lastFallbackReason.orEmpty().contains("network"))
        assertFalse(controller.state.value.lastFallbackReason.orEmpty().contains("Switched"))
        assertEquals(1, platform.createdEngines.size)

        // Reconnect before the block finishes loading must not re-select the online route.
        platform.online = true
        controller.onNetworkChanged(true)
        pending.complete(block1)
        assertEquals(2, platform.createdEngines.size)
        assertEquals(listOf("One."), localEngine.speakRequests.map { it.text })
        assertEquals(routeKey(localVoice.toRoute()), controller.state.value.routeKey)
        assertFalse(controller.state.value.message.orEmpty().contains("Switched"))

        localEngine.listener!!.onStart(localEngine.speakRequests.single().utteranceId)
        assertTrue(controller.state.value.message.orEmpty().contains("Switched to"))
        controller.stop()
        controller.release()
    }

    @Test
    fun betweenBlockNetworkLossWithNoLocalVoicePausesWithoutStartingAnotherEngine() {
        val onlineEngine = FakeEngine(autoSpeak = false)
        val block0 = Block(0L, 0L, "Zero.")
        val block1 = Block(1L, 0L, "One.")
        val pending = kotlinx.coroutines.CompletableDeferred<Block?>()
        val platform = FakePlatform(
            online = true,
            installedEngines = listOf(
                SpeechEngineInstall(
                    GOOGLE_TTS_PACKAGE,
                    GOOGLE_ENGINE_LABEL,
                    SpeechEngineState.Ready,
                    listOf(onlineVoice),
                    isSystemDefault = true,
                ),
            ),
            consent = googleOnlineConsent,
        ).also { it.enqueueEngine(onlineEngine) }
        val controller = controller(platform)
        controller.start(
            ListenDocument(
                workId = "lit:test",
                revisionId = 11L,
                blockCount = 2L,
                partial = false,
                pagesDone = 0,
                pagesTotal = 0,
                loadedBlocks = null,
                languageTag = "en-US",
                readerEpoch = 7L,
                sourcePolicy = sourceAllowsOffDevice,
                loadBlock = { ordinal -> if (ordinal == 0L) block0 else pending.await() },
            ),
            ListenAnchor(0L, 0L),
        )
        val request = onlineEngine.speakRequests.single()
        onlineEngine.listener!!.onStart(request.utteranceId)
        onlineEngine.listener!!.onDone(request.utteranceId)
        platform.online = false
        controller.onNetworkChanged(false)
        pending.complete(block1)

        assertEquals(1, platform.createdEngines.size)
        assertEquals(ListenPlaybackStatus.Exhausted, controller.state.value.status)
        assertTrue(controller.state.value.message.orEmpty().contains("Network lost"))
        controller.release()
    }

    @Test
    fun stopDuringSuspendedBlockLoadCancelsWithoutCreatingAnotherEngine() {
        val onlineEngine = FakeEngine(autoSpeak = false)
        val block0 = Block(0L, 0L, "Zero.")
        val block1 = Block(1L, 0L, "One.")
        val pending = kotlinx.coroutines.CompletableDeferred<Block?>()
        val platform = FakePlatform(
            online = true,
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(onlineEngine) }
        val controller = controller(platform)
        controller.start(
            ListenDocument(
                workId = "lit:test",
                revisionId = 11L,
                blockCount = 2L,
                partial = false,
                pagesDone = 0,
                pagesTotal = 0,
                loadedBlocks = null,
                languageTag = "en-US",
                readerEpoch = 7L,
                sourcePolicy = DefaultListenSourcePolicy,
                loadBlock = { ordinal -> if (ordinal == 0L) block0 else pending.await() },
            ),
            ListenAnchor(0L, 0L),
        )
        val request = onlineEngine.speakRequests.single()
        onlineEngine.listener!!.onStart(request.utteranceId)
        onlineEngine.listener!!.onDone(request.utteranceId)
        controller.stop()
        pending.complete(block1)

        assertEquals(1, platform.createdEngines.size)
        assertEquals(ListenPlaybackStatus.Idle, controller.state.value.status)
        assertTrue(platform.serviceStops >= 1)
        controller.release()
    }

    @Test
    fun serviceFailureAfterPromotionFailsClosed() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        assertNotNull(platform.lastServiceFailed)

        platform.lastServiceFailed!!.invoke("Foreground service failed after promotion")
        assertEquals(ListenPlaybackStatus.Failed, controller.state.value.status)
        assertTrue(controller.state.value.message.orEmpty().contains("failed after promotion"))
        controller.release()
    }

    @Test
    fun pausedResumeRestartsServiceAfterServiceWasDestroyed() {
        val firstEngine = FakeEngine(autoSpeak = false)
        val secondEngine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also {
            it.enqueueEngine(firstEngine)
            it.enqueueEngine(secondEngine)
        }
        val controller = controller(platform)
        controller.start(document(listOf("One. Two.")), ListenAnchor(0L, 0L))
        assertEquals(1, platform.serviceStarts)
        controller.pause()
        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)

        platform.emitServiceGone()
        controller.resume()

        assertEquals(2, platform.serviceStarts)
        assertEquals(1, secondEngine.initializeCount)
        assertEquals(listOf("One."), secondEngine.speakRequests.map { it.text })
        controller.stop()
        controller.release()
    }

    @Test
    fun latePreviewInitAfterFinishIsIgnored() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        var results = 0
        controller.previewVoice(localVoice.toRoute()) { _, _ -> results += 1 }
        val listener = engine.listener!!
        val request = engine.speakRequests.single()
        listener.onDone(request.utteranceId)
        assertEquals(1, results)
        assertEquals(1, engine.shutdownCount)
        val speaksAtFinish = engine.speakRequests.size

        listener.onInit(SpeechEngineInitResult.Ready)
        assertEquals(speaksAtFinish, engine.speakRequests.size)
        assertEquals(1, results)
        controller.release()
    }

    @Test
    fun previewTimeoutFinishesAndLatePreviewCallbacksAreIgnored() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val timeouts = ListenTimeouts(
            engineInitMs = 5_000L,
            firstAudioMs = 5_000L,
            segmentTimeoutCalculator = { _, _ -> 5_000L },
            previewMs = 20L,
            serviceReadyMs = 5_000L,
            failoverMaxElapsedMs = 60_000L,
            failoverMaxAttempts = 6,
            failoverMaxPerProvider = 2,
            timerTickMs = 5_000L,
            routeCheckMs = 5_000L,
        )
        val controller = controller(platform, timeouts)
        var result: Pair<Boolean, String?>? = null
        controller.previewVoice(localVoice.toRoute()) { ok, message -> result = ok to message }
        val request = engine.speakRequests.single()
        val listener = engine.listener!!
        Thread.sleep(120)
        assertEquals(false, result?.first)
        assertTrue(result?.second.orEmpty().contains("timed out"))
        assertEquals(1, engine.shutdownCount)
        listener.onDone(request.utteranceId)
        listener.onError(request.utteranceId, SpeechEngineError.SpeakFailed)
        assertEquals(false, result?.first)
        controller.release()
    }

    @Test
    fun initFailureBeforeSpeechFailsOverWithoutStopUncertaintyLock() {
        val failingOnline = FakeEngine(
            initResult = SpeechEngineInitResult.Failed,
            stopUncertainUnlessSpeechAccepted = true,
        ).apply {
            stopOutcome = SpeechStopOutcome.Uncertain
        }
        val local = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            online = true,
            installedEngines = listOf(googleBothInstall),
            consent = googleOnlineConsent,
        ).also {
            it.enqueueEngine(failingOnline)
            it.enqueueEngine(local)
        }
        val controller = controller(platform)
        controller.start(document(listOf("One."), sourcePolicy = sourceAllowsOffDevice), ListenAnchor(0L, 0L))

        assertEquals(1, failingOnline.shutdownCount)
        assertTrue(failingOnline.speakRequests.isEmpty())
        assertEquals(listOf("One."), local.speakRequests.map { it.text })
        assertTrue(controller.state.value.isActive)
        assertFalse(controller.state.value.message.orEmpty().contains("couldn't be stopped"))
        controller.stop()
        controller.release()
    }

    @Test
    fun previousSentenceCrossesStartingBlockBoundaryAndLoadsPriorBlock() {
        val first = FakeEngine(autoSpeak = false)
        val second = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also {
            it.enqueueEngine(first)
            it.enqueueEngine(second)
        }
        val controller = controller(platform)
        controller.start(document(listOf("Zero. One.", "Two.")), ListenAnchor(1L, 0L))
        assertEquals(listOf("Two."), first.speakRequests.map { it.text })

        controller.previousSentence()

        assertEquals(listOf("One."), second.speakRequests.map { it.text })
        assertEquals(0L, controller.state.value.segmentOrdinal)
        assertEquals(6, controller.state.value.segmentOffset)
        assertTrue(controller.state.value.isActive)
        controller.stop()
        controller.release()
    }

    @Test
    fun previousParagraphCrossesStartingBlockBoundaryToLastParagraphStart() {
        val first = FakeEngine(autoSpeak = false)
        val second = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also {
            it.enqueueEngine(first)
            it.enqueueEngine(second)
        }
        val controller = controller(platform)
        controller.start(document(listOf("Alpha.", "Beta. Gamma.", "Delta.")), ListenAnchor(2L, 0L))
        assertEquals(listOf("Delta."), first.speakRequests.map { it.text })

        controller.previousParagraph()

        assertEquals(listOf("Beta."), second.speakRequests.map { it.text })
        assertEquals(1L, controller.state.value.segmentOrdinal)
        assertEquals(0, controller.state.value.segmentOffset)
        assertTrue(controller.state.value.isActive)
        controller.stop()
        controller.release()
    }

    @Test
    fun previousSentenceSkipsEmptyBlocksWhileLoadingBackward() {
        val first = FakeEngine(autoSpeak = false)
        val second = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also {
            it.enqueueEngine(first)
            it.enqueueEngine(second)
        }
        val controller = controller(platform)
        controller.start(document(listOf("Zero.", "   ", "Two.")), ListenAnchor(2L, 0L))

        controller.previousSentence()

        assertEquals(listOf("Zero."), second.speakRequests.map { it.text })
        assertEquals(0L, controller.state.value.segmentOrdinal)
        controller.stop()
        controller.release()
    }

    @Test
    fun chapterAndPageTimerStopsOnlyAfterFinalSegmentOfFinalChapterBlock() {
        for (option in listOf(ListenTimerOption.EndOfChapter, ListenTimerOption.EndOfPage)) {
            val engine = FakeEngine(autoSpeak = false)
            val platform = FakePlatform(
                installedEngines = listOf(googleLocalInstall),
                consent = localOnlyConsent,
            ).also { it.enqueueEngine(engine) }
            val controller = controller(platform)
            controller.start(
                document(
                    listOf("First. Second."),
                    chapters = listOf(Chapter(index = 0L, title = "Page 1", firstOrdinal = 0L, blockCount = 1L)),
                ),
                ListenAnchor(0L, 0L),
            )
            controller.setTimer(option)

            val first = engine.speakRequests.single()
            engine.listener!!.onDone(first.utteranceId)
            assertEquals(listOf("First.", "Second."), engine.speakRequests.map { it.text })
            assertTrue(controller.state.value.isActive)
            assertEquals(1, engine.initializeCount)

            val second = engine.speakRequests.last()
            engine.listener!!.onDone(second.utteranceId)
            assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
            assertEquals(ListenPauseReason.Timer, controller.state.value.pauseReason)
            controller.release()
        }
    }

    @Test
    fun resumeAfterTimerAtFinalCompleteSegmentCompletesInsteadOfGap() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("First. Second.")), ListenAnchor(0L, 0L))
        controller.setTimer(ListenTimerOption.EndOfParagraph)
        val first = engine.speakRequests.single()
        engine.listener!!.onDone(first.utteranceId)
        val second = engine.speakRequests.last()
        engine.listener!!.onDone(second.utteranceId)
        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(ListenPauseReason.Timer, controller.state.value.pauseReason)

        controller.resume()

        assertEquals(ListenPlaybackStatus.Completed, controller.state.value.status)
        assertNull(controller.state.value.pauseReason)
        assertEquals(0L, controller.state.value.segmentOrdinal)
        assertEquals(14, controller.state.value.segmentOffset)
        controller.release()
    }

    @Test
    fun retryAfterTimerAtFinalCompleteSegmentCompletesInsteadOfGap() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("First. Second.")), ListenAnchor(0L, 0L))
        controller.setTimer(ListenTimerOption.EndOfParagraph)
        val first = engine.speakRequests.single()
        engine.listener!!.onDone(first.utteranceId)
        val second = engine.speakRequests.last()
        engine.listener!!.onDone(second.utteranceId)
        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)

        controller.retry()

        assertEquals(ListenPlaybackStatus.Completed, controller.state.value.status)
        assertNull(controller.state.value.pauseReason)
        assertEquals(0L, controller.state.value.segmentOrdinal)
        assertEquals(14, controller.state.value.segmentOffset)
        controller.release()
    }

    @Test
    fun resumeAndRetryAtIncompleteLoadedEndStayGap() {
        for (useRetry in listOf(false, true)) {
            val engine = FakeEngine(autoSpeak = false)
            val platform = FakePlatform(
                installedEngines = listOf(googleLocalInstall),
                consent = localOnlyConsent,
            ).also { it.enqueueEngine(engine) }
            val controller = controller(platform)
            controller.start(
                document(
                    blocks = emptyList(),
                    loadedBlocks = mapOf(0L to Block(0L, 0L, "Zero.")),
                    blockCount = 2L,
                    partial = true,
                    pagesDone = 1,
                    pagesTotal = 2,
                ),
                ListenAnchor(0L, 0L),
            )
            controller.setTimer(ListenTimerOption.EndOfParagraph)
            val request = engine.speakRequests.single()
            engine.listener!!.onDone(request.utteranceId)
            assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
            assertEquals(ListenPauseReason.Timer, controller.state.value.pauseReason)

            if (useRetry) controller.retry() else controller.resume()

            assertEquals(ListenPlaybackStatus.Gap, controller.state.value.status)
            assertTrue(controller.state.value.message.orEmpty().contains("next passage"))
            controller.release()
        }
    }

    @Test
    fun sleepTimerDoesNotTickOnCompletedSession() {
        val engine = FakeEngine(autoSpeak = true)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        assertEquals(ListenPlaybackStatus.Completed, controller.state.value.status)

        controller.setTimer(ListenTimerOption.Minutes5)
        assertEquals(ListenTimerOption.Minutes5, controller.timer.value.option)
        assertNull(controller.timer.value.deadlineElapsedMs)
        assertNull(controller.timerRemainingMs.value)
        platform.now += 10 * 60_000L
        assertEquals(ListenPlaybackStatus.Completed, controller.state.value.status)
        assertNull(controller.timerRemainingMs.value)

        val nextEngine = platform.enqueueEngine(FakeEngine(autoSpeak = false))
        platform.now = 2_000L
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        assertEquals(302_000L, controller.timer.value.deadlineElapsedMs)
        assertEquals(listOf("One."), nextEngine.speakRequests.map { it.text })
        controller.stop()
        controller.release()
    }

    @Test
    fun sleepTimerDoesNotTickOnConsentRevokedClearedSession() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        assertTrue(controller.state.value.isActive)

        controller.revokeEngine(GOOGLE_TTS_PACKAGE)
        assertEquals(ListenPlaybackStatus.Idle, controller.state.value.status)
        assertEquals(ListenPauseReason.ConsentRevoked, controller.state.value.pauseReason)
        assertEquals("lit:test", controller.state.value.workId)

        controller.setTimer(ListenTimerOption.Minutes5)
        assertEquals(ListenTimerOption.Minutes5, controller.timer.value.option)
        assertNull(controller.timer.value.deadlineElapsedMs)
        assertNull(controller.timerRemainingMs.value)
        platform.now += 10 * 60_000L
        assertEquals(ListenPlaybackStatus.Idle, controller.state.value.status)
        assertEquals(ListenPauseReason.ConsentRevoked, controller.state.value.pauseReason)
        assertNull(controller.timerRemainingMs.value)
        controller.release()
    }

    @Test
    fun sleepTimerOnIdleSessionStoresPreStartChoiceWithoutTicking() {
        val platform = FakePlatform()
        val controller = controller(platform)
        assertEquals(ListenPlaybackStatus.Idle, controller.state.value.status)

        controller.setTimer(ListenTimerOption.Minutes5)
        assertEquals(ListenTimerOption.Minutes5, controller.timer.value.option)
        assertNull(controller.timer.value.deadlineElapsedMs)
        assertNull(controller.timerRemainingMs.value)
        platform.now += 10 * 60_000L
        assertEquals(ListenPlaybackStatus.Idle, controller.state.value.status)
        assertNull(controller.timerRemainingMs.value)
        controller.release()
    }

    @Test
    fun followSaveFailureKeepsRuntimeStateAndReportsSaveError() {
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            preferences = ListenPreferences(follow = false),
            failPreferenceSave = true,
        )
        val controller = controller(platform)

        controller.setFollow(true)

        assertFalse(controller.preferences.value.follow)
        assertFalse(controller.state.value.follow)
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't be saved"))

        platform.failPreferenceSave = false
        controller.setFollow(true)
        assertTrue(controller.preferences.value.follow)
        assertTrue(controller.state.value.follow)
        assertNull(controller.state.value.message)
        controller.release()
    }

    @Test
    fun updateRouteEntriesNoOpDoesNotSaveOrPauseActiveNarration() {
        val engine = FakeEngine(autoSpeak = false)
        val entries = listOf(ListenPreferenceEntry(localVoice.toRoute()))
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            preferences = ListenPreferences(routesByLanguage = mapOf("en-US" to entries)),
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("One.")), ListenAnchor(0L, 0L))
        assertTrue(controller.state.value.isActive)
        val messageBefore = controller.state.value.message

        controller.updateRouteEntries("en_us", entries)

        assertEquals(0, platform.preferenceSaves)
        assertTrue(controller.state.value.isActive)
        assertEquals(messageBefore, controller.state.value.message)

        val changed = entries + ListenPreferenceEntry(localVoice.toRoute().copy(voiceName = "en-us-local-2"))
        controller.updateRouteEntries("en-US", changed)
        assertEquals(1, platform.preferenceSaves)
        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(ListenPauseReason.User, controller.state.value.pauseReason)
        controller.release()
    }

    @Test
    fun updateRouteEntriesSavesExplicitEmptyListInsteadOfEarlyReturning() {
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
        )
        val controller = controller(platform)

        controller.updateRouteEntries("en_us", emptyList())

        assertEquals(1, platform.preferenceSaves)
        assertEquals(
            mapOf("en-US" to emptyList<ListenPreferenceEntry>()),
            controller.preferences.value.routesByLanguage,
        )
        controller.updateRouteEntries("en-US", emptyList())
        assertEquals(1, platform.preferenceSaves)
        controller.release()
    }

    @Test
    fun consentSaveErrorTracksFailedConsentSaveAndClearsAfterRetrySuccess() {
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = localOnlyConsent,
            failConsentSave = true,
        )
        val controller = controller(platform)
        assertNull(controller.consentSaveError.value)

        assertFalse(controller.setLocalOnly(false))
        val failure = controller.consentSaveError.value
        assertNotNull(failure)
        assertTrue(failure.orEmpty().contains("couldn't be saved"))
        assertEquals(failure, controller.state.value.message)

        platform.failConsentSave = false
        assertTrue(controller.retryPendingConsentSave())
        assertNull(controller.consentSaveError.value)
        assertNull(controller.state.value.message)
        controller.release()
    }

    @Test
    fun updateRouteEntriesReorderPausesAndResumeUsesNewFirstVoice() {
        val secondVoice = localVoice.copy(voiceName = "en-us-local-2")
        val entries = listOf(
            ListenPreferenceEntry(localVoice.toRoute()),
            ListenPreferenceEntry(secondVoice.toRoute()),
        )
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall.copy(voices = listOf(localVoice, secondVoice))),
            consent = localOnlyConsent,
            preferences = ListenPreferences(routesByLanguage = mapOf("en-US" to entries)),
        ).also { it.enqueueEngine(FakeEngine(autoSpeak = false)) }
        val controller = controller(platform)
        controller.start(document(listOf("Hello world.")), ListenAnchor(0L, 0L))
        assertEquals(routeKey(localVoice.toRoute()), controller.state.value.routeKey)
        assertTrue(controller.state.value.isActive)

        controller.updateRouteEntries("en-US", listOf(entries[1], entries[0]))

        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(ListenPauseReason.User, controller.state.value.pauseReason)
        assertEquals(routeKey(secondVoice.toRoute()), controller.state.value.routeKey)
        assertTrue(controller.state.value.message.orEmpty().contains("Voice settings changed"))

        platform.enqueueEngine(FakeEngine(autoSpeak = true))
        controller.resume()
        assertEquals(
            listOf(secondVoice.voiceName),
            platform.createdEngines.last().speakRequests.map { it.route.voiceName },
        )
        assertEquals(routeKey(secondVoice.toRoute()), controller.state.value.routeKey)
        controller.release()
    }

    @Test
    fun disablingCurrentVoiceUpdatesRouteKeyAndResumeUsesEnabledVoice() {
        val secondVoice = localVoice.copy(voiceName = "en-us-local-2")
        val entries = listOf(
            ListenPreferenceEntry(localVoice.toRoute()),
            ListenPreferenceEntry(secondVoice.toRoute()),
        )
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall.copy(voices = listOf(localVoice, secondVoice))),
            consent = localOnlyConsent,
            preferences = ListenPreferences(routesByLanguage = mapOf("en-US" to entries)),
        ).also { it.enqueueEngine(FakeEngine(autoSpeak = false)) }
        val controller = controller(platform)
        controller.start(document(listOf("Hello world.")), ListenAnchor(0L, 0L))
        assertEquals(routeKey(localVoice.toRoute()), controller.state.value.routeKey)
        assertTrue(controller.state.value.isActive)

        controller.updateRouteEntries(
            "en-US",
            listOf(
                ListenPreferenceEntry(localVoice.toRoute(), enabled = false),
                ListenPreferenceEntry(secondVoice.toRoute()),
            ),
        )

        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(routeKey(secondVoice.toRoute()), controller.state.value.routeKey)

        platform.enqueueEngine(FakeEngine(autoSpeak = true))
        controller.resume()
        assertEquals(
            listOf(secondVoice.voiceName),
            platform.createdEngines.last().speakRequests.map { it.route.voiceName },
        )
        assertEquals(routeKey(secondVoice.toRoute()), controller.state.value.routeKey)
        controller.release()
    }

    @Test
    fun resetRoutePreferencesUpdatesCurrentRouteKeyAndResumeUsesDefaultVoice() {
        val secondVoice = localVoice.copy(voiceName = "en-us-local-2")
        val stored = listOf(
            ListenPreferenceEntry(secondVoice.toRoute()),
            ListenPreferenceEntry(localVoice.toRoute()),
        )
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall.copy(voices = listOf(localVoice, secondVoice))),
            consent = localOnlyConsent,
            preferences = ListenPreferences(routesByLanguage = mapOf("en-US" to stored)),
        ).also { it.enqueueEngine(FakeEngine(autoSpeak = false)) }
        val controller = controller(platform)
        controller.start(document(listOf("Hello world.")), ListenAnchor(0L, 0L))
        assertEquals(routeKey(secondVoice.toRoute()), controller.state.value.routeKey)
        assertTrue(controller.state.value.isActive)

        controller.resetRoutePreferences("en-US")

        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(routeKey(localVoice.toRoute()), controller.state.value.routeKey)

        platform.enqueueEngine(FakeEngine(autoSpeak = true))
        controller.resume()
        assertEquals(
            listOf(localVoice.voiceName),
            platform.createdEngines.last().speakRequests.map { it.route.voiceName },
        )
        assertEquals(routeKey(localVoice.toRoute()), controller.state.value.routeKey)
        controller.release()
    }

    @Test
    fun unrelatedSaveSuccessKeepsConsentSaveFailureVisibleUntilRetry() {
        val secondVoice = localVoice.copy(voiceName = "en-us-local-2")
        val entries = listOf(
            ListenPreferenceEntry(localVoice.toRoute()),
            ListenPreferenceEntry(secondVoice.toRoute()),
        )
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall.copy(voices = listOf(localVoice, secondVoice))),
            consent = localOnlyConsent,
            preferences = ListenPreferences(routesByLanguage = mapOf("en-US" to entries)),
            failConsentSave = true,
        )
        val controller = controller(platform)
        controller.discoverEngines(localeTag = "en-US")
        assertFalse(controller.setLocalOnly(false))
        val failure = controller.consentSaveError.value
        assertNotNull(failure)
        assertEquals(failure, controller.state.value.message)

        controller.updateRouteEntries("en-US", listOf(entries[1], entries[0]))
        assertEquals(failure, controller.consentSaveError.value)
        assertEquals(failure, controller.state.value.message)

        assertEquals(
            ListenVoiceApplyOutcome.Applied,
            controller.applyNarrativeVoice("en-US", localVoice.toRoute()),
        )
        assertEquals(failure, controller.consentSaveError.value)
        assertEquals(failure, controller.state.value.message)

        controller.resetRoutePreferences("en-US")
        assertEquals(failure, controller.consentSaveError.value)
        assertEquals(failure, controller.state.value.message)

        platform.failConsentSave = false
        assertTrue(controller.retryPendingConsentSave())
        assertNull(controller.consentSaveError.value)
        assertNull(controller.state.value.message)
        controller.release()
    }

    @Test
    fun applyNarrativeVoiceValidatesAndMovesSelectedVoiceWithoutAutoplay() {
        val secondVoice = localVoice.copy(voiceName = "en-us-local-2")
        val entries = listOf(
            ListenPreferenceEntry(localVoice.toRoute()),
            ListenPreferenceEntry(secondVoice.toRoute()),
        )
        val platform = FakePlatform(
            installedEngines = listOf(
                googleLocalInstall.copy(voices = listOf(localVoice, secondVoice)),
            ),
            consent = localOnlyConsent,
            preferences = ListenPreferences(routesByLanguage = mapOf("en-US" to entries)),
        )
        val controller = controller(platform)
        controller.discoverEngines(localeTag = "en-US")
        assertEquals(0, platform.createdEngines.size)

        assertEquals(
            ListenVoiceApplyOutcome.Invalid,
            controller.applyNarrativeVoice("en-US", onlineVoice.toRoute()),
        )
        assertEquals(
            ListenVoiceApplyOutcome.Invalid,
            controller.applyNarrativeVoice("fr-FR", secondVoice.toRoute()),
        )
        assertEquals(
            ListenVoiceApplyOutcome.Invalid,
            controller.applyNarrativeVoice("en-US", secondVoice.toRoute().copy(voiceName = "removed")),
        )
        assertEquals(0, platform.preferenceSaves)

        assertEquals(
            ListenVoiceApplyOutcome.Applied,
            controller.applyNarrativeVoice("en_us", secondVoice.toRoute()),
        )
        assertEquals(1, platform.preferenceSaves)
        assertEquals(
            routeKey(secondVoice.toRoute()),
            routeKey(controller.preferences.value.entriesFor("en-US").first().route),
        )
        assertEquals(routeKey(secondVoice.toRoute()), controller.state.value.routeKey)
        assertEquals(0, platform.createdEngines.size)
        assertEquals(0, platform.focusRequests)

        assertEquals(
            ListenVoiceApplyOutcome.Unchanged,
            controller.applyNarrativeVoice("en-US", secondVoice.toRoute()),
        )
        assertEquals(1, platform.preferenceSaves)
        controller.release()
    }

    @Test
    fun applyNarrativeVoiceAddsDefaultPreferenceDuplicateLocaleVoiceInOneSave() {
        val secondVoice = localVoice.copy(voiceName = "en-us-local-2")
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall.copy(voices = listOf(localVoice, secondVoice))),
            consent = localOnlyConsent,
        )
        val controller = controller(platform)
        controller.discoverEngines(localeTag = "en-US")
        assertEquals(0, platform.preferenceSaves)

        assertEquals(
            ListenVoiceApplyOutcome.Applied,
            controller.applyNarrativeVoice("en-US", secondVoice.toRoute()),
        )
        assertEquals(1, platform.preferenceSaves)
        assertEquals(
            routeKey(secondVoice.toRoute()),
            routeKey(controller.preferences.value.entriesFor("en-US").first().route),
        )
        assertTrue(controller.preferences.value.entriesFor("en-US").any {
            routeKey(it.route) == routeKey(localVoice.toRoute())
        })
        controller.release()
    }

    @Test
    fun applyNarrativeVoicePausesActiveNarrationAndResumeUsesTheNewVoice() {
        val secondVoice = localVoice.copy(voiceName = "en-us-local-2")
        val entries = listOf(
            ListenPreferenceEntry(localVoice.toRoute()),
            ListenPreferenceEntry(secondVoice.toRoute()),
        )
        val firstEngine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall.copy(voices = listOf(localVoice, secondVoice))),
            consent = localOnlyConsent,
            preferences = ListenPreferences(routesByLanguage = mapOf("en-US" to entries)),
        ).also { it.enqueueEngine(firstEngine) }
        val controller = controller(platform)
        controller.start(document(listOf("Hello world.")), ListenAnchor(0L, 0L))
        assertTrue(controller.state.value.isActive)

        assertEquals(
            ListenVoiceApplyOutcome.Unchanged,
            controller.applyNarrativeVoice("en-US", localVoice.toRoute()),
        )
        assertTrue(controller.state.value.isActive)

        platform.enqueueEngine(FakeEngine(autoSpeak = true))
        assertEquals(
            ListenVoiceApplyOutcome.Applied,
            controller.applyNarrativeVoice("en-US", secondVoice.toRoute()),
        )
        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)
        assertEquals(ListenPauseReason.User, controller.state.value.pauseReason)
        assertFalse(controller.state.value.isActive)

        controller.resume()
        assertEquals(
            listOf(secondVoice.voiceName),
            platform.createdEngines.last().speakRequests.map { it.route.voiceName },
        )
        assertEquals(routeKey(secondVoice.toRoute()), controller.state.value.routeKey)
        controller.release()
    }

    @Test
    fun applyNarrativeVoiceSaveFailureLeavesOrderAndRouteUnchanged() {
        val secondVoice = localVoice.copy(voiceName = "en-us-local-2")
        val entries = listOf(
            ListenPreferenceEntry(localVoice.toRoute()),
            ListenPreferenceEntry(secondVoice.toRoute()),
        )
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall.copy(voices = listOf(localVoice, secondVoice))),
            consent = localOnlyConsent,
            preferences = ListenPreferences(routesByLanguage = mapOf("en-US" to entries)),
            failPreferenceSave = true,
        )
        val controller = controller(platform)
        controller.discoverEngines(localeTag = "en-US")

        assertEquals(
            ListenVoiceApplyOutcome.SaveFailed,
            controller.applyNarrativeVoice("en-US", secondVoice.toRoute()),
        )
        assertEquals(entries, controller.preferences.value.entriesFor("en-US"))
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't be saved"))
        controller.release()
    }

    @Test
    fun applyNarrativeVoiceAfterFailoverClearsExclusionsAndResumeUsesSelectedVoice() {
        val firstVoice = localVoice
        val secondVoice = localVoice.copy(voiceName = "en-us-local-2")
        val entries = listOf(
            ListenPreferenceEntry(firstVoice.toRoute()),
            ListenPreferenceEntry(secondVoice.toRoute()),
        )
        val failedEngine = FakeEngine(initResult = SpeechEngineInitResult.Failed, autoSpeak = false)
        val fallbackEngine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall.copy(voices = listOf(firstVoice, secondVoice))),
            consent = localOnlyConsent,
            preferences = ListenPreferences(routesByLanguage = mapOf("en-US" to entries)),
        ).also {
            it.enqueueEngine(failedEngine)
            it.enqueueEngine(fallbackEngine)
        }
        val controller = controller(platform)
        controller.start(document(listOf("Hello world.")), ListenAnchor(0L, 0L))
        assertEquals(routeKey(secondVoice.toRoute()), controller.state.value.routeKey)
        assertTrue(routeKey(firstVoice.toRoute()) in controller.state.value.excludedRouteKeys)

        platform.enqueueEngine(FakeEngine(autoSpeak = true))
        assertEquals(
            ListenVoiceApplyOutcome.Applied,
            controller.applyNarrativeVoice("en-US", firstVoice.toRoute()),
        )
        assertTrue(controller.state.value.excludedRouteKeys.isEmpty())
        assertEquals(ListenPlaybackStatus.Paused, controller.state.value.status)

        controller.resume()
        assertEquals(
            listOf(firstVoice.voiceName),
            platform.createdEngines.last().speakRequests.map { it.route.voiceName },
        )
        assertEquals(routeKey(firstVoice.toRoute()), controller.state.value.routeKey)
        controller.release()
    }

    @Test
    fun retryPendingConsentSaveAppliesTheFailedGrant() {
        val platform = FakePlatform(
            installedEngines = listOf(googleLocalInstall),
            consent = ListenConsentState(),
            failConsentSave = true,
        )
        val controller = controller(platform)
        assertFalse(controller.approveEngine(GOOGLE_TTS_PACKAGE))
        assertEquals(emptySet<String>(), controller.consent.value.approvedEngines)

        platform.failConsentSave = false
        assertTrue(controller.retryPendingConsentSave())
        assertTrue(GOOGLE_TTS_PACKAGE in controller.consent.value.approvedEngines)
        assertTrue(GOOGLE_TTS_PACKAGE in platform.consent.approvedEngines)
        assertNull(controller.consentSaveError.value)
        controller.release()
    }

    @Test
    fun notificationsAndAudioOutputQueriesReflectPlatformState() {
        val headset = AudioOutputState(hasProtectedHeadset = true, hasSpeaker = false, uncertain = false)
        val platform = FakePlatform(output = headset, notifyAllowed = false)
        val controller = controller(platform)

        assertFalse(controller.notificationsAllowed())
        assertEquals(headset, controller.currentAudioOutput())

        platform.notifyAllowed = true
        platform.output = headset.copy(uncertain = true)
        assertTrue(controller.notificationsAllowed())
        assertTrue(controller.currentAudioOutput().uncertain)
        controller.release()
    }
}
