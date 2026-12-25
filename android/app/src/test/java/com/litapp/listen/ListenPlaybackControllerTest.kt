package com.litapp.listen

import com.litapp.data.Block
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

    override fun stop() {
        stopCount += 1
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
        savedConsents += consent
        return true
    }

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
    fun narrowingConsentStopsActiveNarrationBeforeReportingSaveFailure() {
        val engine = FakeEngine(autoSpeak = false)
        val platform = FakePlatform(
            installedEngines = listOf(googleBothInstall),
            consent = googleOnlineConsent,
            failConsentSave = true,
        ).also { it.enqueueEngine(engine) }
        val controller = controller(platform)
        controller.start(document(listOf("Hello."), sourcePolicy = sourceAllowsOffDevice), ListenAnchor(0L, 0L))
        assertTrue(controller.state.value.isActive)

        assertFalse(controller.setLocalOnly(true))
        assertTrue(engine.shutdownCount >= 1)
        assertTrue(controller.state.value.status == ListenPlaybackStatus.Idle)
        assertEquals(googleOnlineConsent, controller.consent.value)
        assertTrue(controller.state.value.message.orEmpty().contains("couldn't be saved"))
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
    fun serviceDestroyStopsOnlyActiveSpeechNotPausedOrGapStates() {
        assertTrue(
            serviceDestroyShouldStopPlayback(
                ListenPlaybackState(status = ListenPlaybackStatus.Playing),
            ),
        )
        assertTrue(
            serviceDestroyShouldStopPlayback(
                ListenPlaybackState(status = ListenPlaybackStatus.Preparing),
            ),
        )
        assertFalse(
            serviceDestroyShouldStopPlayback(
                ListenPlaybackState(status = ListenPlaybackStatus.Paused, workId = "lit:test"),
            ),
        )
        assertFalse(
            serviceDestroyShouldStopPlayback(
                ListenPlaybackState(status = ListenPlaybackStatus.Gap, workId = "lit:test"),
            ),
        )
        assertFalse(
            serviceDestroyShouldStopPlayback(
                ListenPlaybackState(status = ListenPlaybackStatus.PausedForPrivacy, workId = "lit:test"),
            ),
        )
        assertFalse(
            serviceDestroyShouldStopPlayback(
                ListenPlaybackState(status = ListenPlaybackStatus.Exhausted, workId = "lit:test"),
            ),
        )
        assertFalse(
            serviceDestroyShouldStopPlayback(
                ListenPlaybackState(status = ListenPlaybackStatus.Completed, workId = "lit:test"),
            ),
        )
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
}
