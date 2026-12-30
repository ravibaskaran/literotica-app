package com.litapp.ui

import com.litapp.listen.AudioOutputState
import com.litapp.listen.GOOGLE_ENGINE_LABEL
import com.litapp.listen.GOOGLE_TTS_PACKAGE
import com.litapp.listen.ListenConsentState
import com.litapp.listen.ListenPauseReason
import com.litapp.listen.ListenPlaybackStatus
import com.litapp.listen.ListenPreferenceEntry
import com.litapp.listen.ListenPreferences
import com.litapp.listen.ListenTimerOption
import com.litapp.listen.SpeechEngineInstall
import com.litapp.listen.SpeechEngineState
import com.litapp.listen.SpeechVoice
import com.litapp.listen.privacyMessage
import com.litapp.listen.toRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenSettingsPolicyTest {
    private val localVoice = SpeechVoice(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-x-sfg-local",
        localeTag = "en-US",
        networkRequired = false,
    )
    private val onlineVoice = localVoice.copy(voiceName = "en-us-x-tpf-network", networkRequired = true)
    private val localConsent = ListenConsentState(
        approvedEngines = setOf(GOOGLE_TTS_PACKAGE),
        networkApprovedEngines = emptySet(),
        localOnly = true,
    )

    private fun googleEngine(
        voices: List<SpeechVoice> = listOf(localVoice),
        state: SpeechEngineState = SpeechEngineState.Ready,
        isSystemDefault: Boolean = true,
    ) = SpeechEngineInstall(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        state = state,
        voices = voices,
        isSystemDefault = isSystemDefault,
    )

    private fun otherEngine() = SpeechEngineInstall(
        enginePackage = "com.example.tts",
        engineLabel = "Example TTS",
        state = SpeechEngineState.Ready,
        voices = listOf(localVoice.copy(enginePackage = "com.example.tts", engineLabel = "Example TTS")),
        isSystemDefault = false,
    )

    private fun input(
        engines: List<SpeechEngineInstall> = listOf(googleEngine()),
        consent: ListenConsentState = localConsent,
        preferences: ListenPreferences = ListenPreferences.Default,
        discovering: Boolean = false,
        discoveryRequested: Boolean = true,
        notificationsAllowed: Boolean? = true,
        audioOutput: AudioOutputState? = AudioOutputState(true, false, false),
        playbackStatus: ListenPlaybackStatus = ListenPlaybackStatus.Idle,
        pauseReason: ListenPauseReason? = null,
        playbackMessage: String? = null,
        consentMessage: String? = null,
        consentDismissed: Boolean = false,
    ) = ListenBlockerInput(
        localeTag = "en-US",
        engines = engines,
        consent = consent,
        preferences = preferences,
        discovering = discovering,
        discoveryRequested = discoveryRequested,
        notificationsAllowed = notificationsAllowed,
        audioOutput = audioOutput,
        playbackStatus = playbackStatus,
        pauseReason = pauseReason,
        playbackMessage = playbackMessage,
        consentMessage = consentMessage,
        consentDismissed = consentDismissed,
    )

    @Test
    fun timerShortcutsKeepAllTenChoicesAndSelectedNonShortcutVisibleWhenCollapsed() {
        assertEquals(
            listOf(
                ListenTimerOption.Off,
                ListenTimerOption.Minutes15,
                ListenTimerOption.Minutes30,
                ListenTimerOption.EndOfPage,
            ),
            LISTEN_TIMER_SHORTCUTS,
        )
        val all = LISTEN_TIMER_SHORTCUTS + LISTEN_TIMER_ADDITIONAL
        assertEquals(10, all.size)
        assertEquals(ListenTimerOption.values().toSet(), all.toSet())

        assertEquals(LISTEN_TIMER_SHORTCUTS, listenTimerVisibleOptions(ListenTimerOption.Off, expanded = false))
        val collapsedSelected = listenTimerVisibleOptions(ListenTimerOption.EndOfChapter, expanded = false)
        assertEquals(5, collapsedSelected.size)
        assertTrue(ListenTimerOption.EndOfChapter in collapsedSelected)
        assertTrue(LISTEN_TIMER_SHORTCUTS.all { it in collapsedSelected })

        val expanded = listenTimerVisibleOptions(ListenTimerOption.EndOfChapter, expanded = true)
        assertEquals(10, expanded.size)
        assertEquals(all.toSet(), expanded.toSet())
        assertEquals("More times", listenTimerMoreLabel(expanded = false))
        assertEquals("Fewer times", listenTimerMoreLabel(expanded = true))
        assertEquals("Timer remaining 1:05", listenTimerRemainingLabel(65_000L))
        assertNull(listenTimerRemainingLabel(null))
        assertNull(listenHeadphoneUncertaintyNote(headphonesOnly = false))
        assertNotNull(listenHeadphoneUncertaintyNote(headphonesOnly = true))
    }

    @Test
    fun readyLocalGoogleVoiceHasNoBlockerAndUsesLocalRoute() {
        val engines = listOf(googleEngine(listOf(onlineVoice, localVoice)))
        val blocker = listenPrimaryBlocker(input(engines = engines))

        assertNull(blocker)
        assertEquals(
            localVoice.toRoute(),
            listenEffectiveNarratableRoute("en-US", engines, localConsent, ListenPreferences.Default),
        )
        assertNull(
            listenPrimaryBlocker(
                input(
                    engines = engines,
                    playbackStatus = ListenPlaybackStatus.Paused,
                    pauseReason = ListenPauseReason.Timer,
                    playbackMessage = privacyMessage(ListenPauseReason.Timer),
                ),
            ),
        )
    }

    @Test
    fun discoveryAndEnginePrerequisitesSelectOneSpecificBlocker() {
        assertEquals(
            ListenBlockerKind.Discovery,
            listenPrimaryBlocker(input(engines = emptyList(), discovering = true))?.kind,
        )
        assertEquals(
            ListenBlockerKind.Discovery,
            listenPrimaryBlocker(input(engines = emptyList(), discoveryRequested = false))?.kind,
        )
        assertEquals(
            ListenBlockerKind.EngineAbsent,
            listenPrimaryBlocker(input(engines = emptyList(), discovering = false))?.kind,
        )
        assertEquals(
            ListenBlockerKind.EngineAbsent,
            listenPrimaryBlocker(input(engines = listOf(otherEngine())))?.kind,
        )
        assertEquals(
            ListenBlockerKind.ProviderNotDefault,
            listenPrimaryBlocker(input(engines = listOf(googleEngine(isSystemDefault = false))))?.kind,
        )
        assertEquals(
            ListenBlockerKind.EngineInitFailure,
            listenPrimaryBlocker(input(engines = listOf(googleEngine(state = SpeechEngineState.InitFailure))))?.kind,
        )
        assertEquals(
            ListenBlockerKind.UnsupportedLanguage,
            listenPrimaryBlocker(input(engines = listOf(googleEngine(state = SpeechEngineState.UnsupportedLanguage))))?.kind,
        )
        assertEquals(
            ListenBlockerKind.MissingData,
            listenPrimaryBlocker(input(engines = listOf(googleEngine(state = SpeechEngineState.MissingData))))?.kind,
        )
    }

    @Test
    fun missingVoiceCopyUsesGrammaticalLocalePhrase() {
        val blocker = listenPrimaryBlocker(
            input(engines = listOf(googleEngine(state = SpeechEngineState.MissingData))),
        )
        assertNotNull(blocker)
        assertTrue(blocker?.headline.orEmpty().startsWith("Download a voice for "))
        assertFalse(blocker?.headline.orEmpty().contains("Download a English", ignoreCase = true))
        assertFalse(blocker?.headline.orEmpty().contains("Download a en-US"))
    }

    @Test
    fun consentRequiredOffersAllowAndNotNowWithoutImplicitGrant() {
        val required = listenPrimaryBlocker(input(consent = ListenConsentState()))
        assertNotNull(required)
        assertEquals(ListenBlockerKind.ConsentRequired, required?.kind)
        assertEquals(ListenBlockerAction.AllowLocalGoogle, required?.primaryAction)
        assertEquals(ListenBlockerAction.DismissConsent, required?.secondaryAction)
        assertEquals("Not now", required?.secondaryLabel)
        assertTrue(required?.detail.orEmpty().contains("on this device"))

        val declined = listenPrimaryBlocker(input(consent = ListenConsentState(), consentDismissed = true))
        assertEquals(ListenBlockerKind.ConsentDeclined, declined?.kind)
        assertEquals(ListenBlockerAction.None, declined?.primaryAction)
        assertTrue(declined?.detail.orEmpty().contains("stays off"))
    }

    @Test
    fun consentSaveFailureShowsRetry() {
        val failure = "Consent couldn't be saved. Your previous permission was kept. Check storage and try again."
        val blocker = listenPrimaryBlocker(input(consentMessage = failure))

        assertEquals(ListenBlockerKind.ConsentSaveFailed, blocker?.kind)
        assertEquals(failure, blocker?.detail)
        assertEquals(ListenBlockerAction.RetryConsentSave, blocker?.primaryAction)
        assertEquals("Retry saving consent", blocker?.primaryLabel)
        assertEquals(blocker, listenConsentSaveBlocker(failure))
        assertNull(listenConsentSaveBlocker("Voice order couldn't be saved. Check storage and try again."))
        assertNull(listenConsentSaveBlocker(null))
    }

    @Test
    fun collapsedVoiceAccessSummaryRequiresOnlineApprovalAndNotLocalOnly() {
        assertEquals("Google · Local voices only", listenVoiceAccessSummary(localConsent))
        assertEquals(
            "Google · Online samples allowed",
            listenVoiceAccessSummary(
                localConsent.copy(localOnly = false, networkApprovedEngines = setOf(GOOGLE_TTS_PACKAGE)),
            ),
        )
        assertEquals(
            "Google · Online samples off",
            listenVoiceAccessSummary(localConsent.copy(localOnly = false, networkApprovedEngines = emptySet())),
        )
        assertEquals(
            "Google · Local voices only",
            listenVoiceAccessSummary(
                localConsent.copy(localOnly = true, networkApprovedEngines = setOf(GOOGLE_TTS_PACKAGE)),
            ),
        )
    }

    @Test
    fun disabledMissingAndEmptySavedVoicesAreDistinguished() {
        val disabled = ListenPreferences(
            routesByLanguage = mapOf(
                "en-US" to listOf(ListenPreferenceEntry(localVoice.toRoute(), enabled = false)),
            ),
        )
        val disabledBlocker = listenPrimaryBlocker(input(preferences = disabled))
        assertEquals(ListenBlockerKind.VoiceDisabled, disabledBlocker?.kind)
        assertEquals(ListenBlockerAction.OpenVoicePicker, disabledBlocker?.primaryAction)

        val missingRoute = localVoice.copy(voiceName = "en-us-removed-local").toRoute()
        val missing = ListenPreferences(
            routesByLanguage = mapOf("en-US" to listOf(ListenPreferenceEntry(missingRoute))),
        )
        val missingBlocker = listenPrimaryBlocker(input(preferences = missing))
        assertEquals(ListenBlockerKind.VoiceUnavailable, missingBlocker?.kind)
        assertEquals(ListenBlockerAction.OpenVoicePicker, missingBlocker?.primaryAction)

        val empty = ListenPreferences(routesByLanguage = mapOf("en-US" to emptyList()))
        assertEquals(ListenBlockerKind.NoVoiceToChoose, listenPrimaryBlocker(input(preferences = empty))?.kind)

        val noLocalData = listOf(googleEngine(listOf(onlineVoice)))
        assertEquals(
            ListenBlockerKind.NoLocalVoiceData,
            listenPrimaryBlocker(input(engines = noLocalData))?.kind,
        )
    }

    @Test
    fun notificationAndHeadphoneBlockersAppearBeforePlay() {
        val notifications = listenPrimaryBlocker(input(notificationsAllowed = false))
        assertEquals(ListenBlockerKind.NotificationsOff, notifications?.kind)
        assertTrue(notifications?.detail.orEmpty().contains("Narration channel"))
        assertTrue(notifications?.detail.orEmpty().contains("notifications", ignoreCase = true))

        val headphonesPrefs = ListenPreferences.Default.copy(headphonesOnly = true)
        val noHeadset = listenPrimaryBlocker(
            input(
                preferences = headphonesPrefs,
                audioOutput = AudioOutputState(hasProtectedHeadset = false, hasSpeaker = true, uncertain = false),
            ),
        )
        assertEquals(ListenBlockerKind.HeadphonesRequired, noHeadset?.kind)

        val uncertain = listenPrimaryBlocker(
            input(
                preferences = headphonesPrefs,
                audioOutput = AudioOutputState(hasProtectedHeadset = false, hasSpeaker = true, uncertain = true),
            ),
        )
        assertEquals(ListenBlockerKind.RouteUncertain, uncertain?.kind)

        val unknown = listenPrimaryBlocker(input(preferences = headphonesPrefs, audioOutput = null))
        assertEquals(ListenBlockerKind.RouteUncertain, unknown?.kind)

        val allowed = listenPrimaryBlocker(
            input(
                preferences = headphonesPrefs,
                audioOutput = AudioOutputState(hasProtectedHeadset = true, hasSpeaker = false, uncertain = false),
            ),
        )
        assertNull(allowed)
    }

    @Test
    fun playbackFaultsAndNotificationMessagesAreObservable() {
        val failed = listenPrimaryBlocker(
            input(playbackStatus = ListenPlaybackStatus.Failed, playbackMessage = "Narration failed."),
        )
        assertEquals(ListenBlockerKind.PlaybackFault, failed?.kind)
        assertEquals(ListenBlockerAction.RetryPlayback, failed?.primaryAction)
        assertEquals("Narration failed.", failed?.detail)

        val notificationFailure = listenPrimaryBlocker(
            input(
                notificationsAllowed = null,
                playbackStatus = ListenPlaybackStatus.Failed,
                playbackMessage = "Notifications are off. Enable notifications to allow background narration.",
            ),
        )
        assertEquals(ListenBlockerKind.NotificationsOff, notificationFailure?.kind)

        val focus = listenPrimaryBlocker(
            input(
                playbackStatus = ListenPlaybackStatus.PausedForFocus,
                pauseReason = ListenPauseReason.FocusLost,
                playbackMessage = privacyMessage(ListenPauseReason.FocusLost),
            ),
        )
        assertEquals(ListenBlockerKind.PlaybackFault, focus?.kind)
        assertTrue(focus?.detail.orEmpty().contains("audio focus", ignoreCase = true))
    }

    @Test
    fun consentAndStatusCopyStayExplicitAndLocalOnly() {
        assertTrue(LISTEN_CONSENT_BLOCKER_TITLE.contains("Allow local narration"))
        assertTrue(LISTEN_CONSENT_LOCAL_DETAIL.contains("Google Speech Recognition & Synthesis"))
        assertTrue(LISTEN_CONSENT_LOCAL_DETAIL.contains("on this device"))
        assertTrue(LISTEN_CONSENT_LOCAL_DETAIL.contains("tap Play"))
        assertTrue(LISTEN_CONSENT_LOCAL_DETAIL.contains("withdraw"))
        assertEquals("Not now", LISTEN_CONSENT_NOT_NOW)
        assertTrue(LISTEN_CONSENT_DECLINED_DETAIL.contains("stays off"))
        assertFalse(LISTEN_CONSENT_DECLINED_DETAIL.contains("Allow local Google"))
        assertEquals("Google · On this device", listenProviderLocalityLabel(localVoice.toRoute()))
        assertEquals("Google · Online voice", listenProviderLocalityLabel(onlineVoice.toRoute()))
        assertEquals("Lower", listenPitchLabel(0.85f))
        assertEquals("Normal", listenPitchLabel(1.0f))
        assertEquals("Higher", listenPitchLabel(1.15f))
    }
}
