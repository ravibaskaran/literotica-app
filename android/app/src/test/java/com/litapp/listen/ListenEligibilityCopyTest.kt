package com.litapp.listen

import com.litapp.ui.LISTEN_ELIGIBILITY_EXPLANATION
import com.litapp.ui.LISTEN_NOTIFICATION_SETTINGS_MESSAGE
import com.litapp.ui.LISTEN_PREVIEW_ONLY_DETAIL
import com.litapp.ui.LISTEN_PROVIDER_NOT_DEFAULT_DETAIL
import com.litapp.ui.listenCanAddNarrativeRoute
import com.litapp.ui.listenDisplayMessage
import com.litapp.ui.listenEngineDetail
import com.litapp.ui.listenNarrationSummary
import com.litapp.ui.listenRouteEligibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenEligibilityCopyTest {
    private val onlineVoice = SpeechVoice(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-online",
        localeTag = "en-US",
        networkRequired = true,
    )
    private val localVoice = SpeechVoice(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-local",
        localeTag = "en-US",
        networkRequired = false,
    )
    private val externalLocalVoice = SpeechVoice(
        enginePackage = "com.example.tts",
        engineLabel = "Example TTS",
        voiceName = "external-local",
        localeTag = "en-US",
        networkRequired = false,
    )
    private val onlineConsent = applyConsentChoice(ListenConsentState(), ListenConsentChoice.GoogleOnline)
    private val localConsent = applyConsentChoice(ListenConsentState(), ListenConsentChoice.LocalOnly)

    private fun engine(
        packageName: String = GOOGLE_TTS_PACKAGE,
        label: String = GOOGLE_ENGINE_LABEL,
        voices: List<SpeechVoice>,
        state: SpeechEngineState = SpeechEngineState.Ready,
        isSystemDefault: Boolean = true,
    ) = SpeechEngineInstall(
        enginePackage = packageName,
        engineLabel = label,
        state = state,
        voices = voices,
        isSystemDefault = isSystemDefault,
    )

    private fun candidates(
        engines: List<SpeechEngineInstall>,
        consent: ListenConsentState,
        entries: List<ListenPreferenceEntry>,
        locale: String = "en-US",
    ): List<ListenRouteCandidate> = resolveRouteCandidates(
        localeTag = locale,
        engines = engines,
        consent = consent,
        preferences = ListenPreferences(routesByLanguage = mapOf("en-US" to entries)),
    )

    @Test
    fun localGoogleOnSystemDefaultCanNarrate() {
        val route = localVoice.toRoute()
        val resolved = candidates(
            listOf(engine(voices = listOf(localVoice))),
            localConsent,
            listOf(ListenPreferenceEntry(route)),
        )
        val eligibility = listenRouteEligibility(route, resolved.single(), localConsent)

        assertTrue(eligibility.canNarrate)
        assertTrue(eligibility.narratableIfEnabled)
        assertFalse(eligibility.previewOnly)
        assertTrue(eligibility.canPrefer)
        assertTrue(eligibility.canToggleEnabled)
        assertTrue(eligibility.canReorder)
        assertEquals("Narrates stories", eligibility.statusLabel)
        assertNull(eligibility.detail)
    }

    @Test
    fun onlineGoogleIsPreviewOnlyEvenWhenApproved() {
        val route = onlineVoice.toRoute()
        val resolved = candidates(
            listOf(engine(voices = listOf(onlineVoice, localVoice))),
            onlineConsent,
            listOf(ListenPreferenceEntry(route), ListenPreferenceEntry(localVoice.toRoute())),
        )
        val candidate = resolved.first { it.route == route }
        assertNull(candidate.availability)
        assertTrue(candidate.authorized)

        val eligibility = listenRouteEligibility(route, candidate, onlineConsent)

        assertFalse(eligibility.canNarrate)
        assertTrue(eligibility.previewOnly)
        assertFalse(eligibility.canPrefer)
        assertFalse(eligibility.canToggleEnabled)
        assertFalse(eligibility.canReorder)
        assertEquals("Neutral preview only", eligibility.statusLabel)
        assertEquals(LISTEN_PREVIEW_ONLY_DETAIL, eligibility.detail)
    }

    @Test
    fun unapprovedPreviewOnlyVoiceIsLabeledPreviewOnlyWithApprovalStep() {
        val route = onlineVoice.toRoute()
        val resolved = candidates(
            listOf(engine(voices = listOf(onlineVoice, localVoice))),
            ListenConsentState(),
            listOf(ListenPreferenceEntry(route)),
        )

        val eligibility = listenRouteEligibility(route, resolved.single(), ListenConsentState())

        assertFalse(eligibility.canNarrate)
        assertTrue(eligibility.previewOnly)
        assertEquals("Neutral preview only", eligibility.statusLabel)
        assertTrue(eligibility.detail.orEmpty().startsWith(LISTEN_PREVIEW_ONLY_DETAIL))
        assertTrue(eligibility.detail.orEmpty().contains("Consent and privacy"))
    }

    @Test
    fun approvedExternalEngineIsPreviewOnlyAndCannotBePreferred() {
        val externalConsent = approveEngine(onlineConsent, "com.example.tts")
        val route = externalLocalVoice.toRoute()
        val resolved = candidates(
            listOf(engine("com.example.tts", "Example TTS", listOf(externalLocalVoice))),
            externalConsent,
            listOf(ListenPreferenceEntry(route)),
        )

        val eligibility = listenRouteEligibility(route, resolved.single(), externalConsent)

        assertFalse(eligibility.canNarrate)
        assertTrue(eligibility.previewOnly)
        assertFalse(eligibility.canPrefer)
        assertFalse(eligibility.canReorder)
        assertEquals("Neutral preview only", eligibility.statusLabel)
        assertFalse(listenCanAddNarrativeRoute(route, listOf(engine("com.example.tts", "Example TTS", listOf(externalLocalVoice))), externalConsent))
    }

    @Test
    fun nonDefaultGoogleIsPreviewOnlyUntilGoogleIsSystemDefault() {
        val route = localVoice.toRoute()
        val engines = listOf(engine(voices = listOf(localVoice), isSystemDefault = false))
        val resolved = candidates(engines, localConsent, listOf(ListenPreferenceEntry(route)))
        assertEquals(SpeechAvailabilityIssue.ProviderNotDefault, resolved.single().availability)

        val eligibility = listenRouteEligibility(route, resolved.single(), localConsent)

        assertFalse(eligibility.canNarrate)
        assertTrue(eligibility.previewOnly)
        assertFalse(eligibility.canPrefer)
        assertFalse(eligibility.canToggleEnabled)
        assertFalse(eligibility.canReorder)
        assertEquals("Neutral preview only", eligibility.statusLabel)
        assertEquals(LISTEN_PROVIDER_NOT_DEFAULT_DETAIL, eligibility.detail)
        assertFalse(listenCanAddNarrativeRoute(route, engines, localConsent))
    }

    @Test
    fun unapprovedLocalGoogleDisablesNarrativeControlsAndExplainsApproval() {
        val route = localVoice.toRoute()
        val engines = listOf(engine(voices = listOf(localVoice)))
        val noConsent = ListenConsentState()
        val resolved = candidates(engines, noConsent, listOf(ListenPreferenceEntry(route)))

        val eligibility = listenRouteEligibility(route, resolved.single(), noConsent)

        assertFalse(eligibility.canNarrate)
        assertFalse(eligibility.previewOnly)
        assertFalse(eligibility.canPrefer)
        assertFalse(eligibility.canToggleEnabled)
        assertFalse(eligibility.canReorder)
        assertEquals("Engine not approved", eligibility.statusLabel)
        assertTrue(eligibility.detail.orEmpty().contains("Consent and privacy"))
        assertFalse(listenCanAddNarrativeRoute(route, engines, noConsent))
    }

    @Test
    fun disabledLocalGoogleCanBeEnabledButNotPreferredYet() {
        val route = localVoice.toRoute()
        val resolved = candidates(
            listOf(engine(voices = listOf(localVoice))),
            localConsent,
            listOf(ListenPreferenceEntry(route, enabled = false)),
        )

        val eligibility = listenRouteEligibility(route, resolved.single(), localConsent)

        assertFalse(eligibility.canNarrate)
        assertTrue(eligibility.narratableIfEnabled)
        assertFalse(eligibility.canPrefer)
        assertTrue(eligibility.canToggleEnabled)
        assertFalse(eligibility.canReorder)
        assertEquals("Disabled", eligibility.statusLabel)
        assertTrue(eligibility.detail.orEmpty().contains("turned off"))
    }

    @Test
    fun missingVoiceDataExplainsAndroidDownloadSteps() {
        val route = localVoice.toRoute()
        val engines = listOf(engine(voices = listOf(localVoice), state = SpeechEngineState.MissingData))
        val resolved = candidates(engines, localConsent, listOf(ListenPreferenceEntry(route)))

        val eligibility = listenRouteEligibility(route, resolved.single(), localConsent)

        assertEquals("Voice data missing", eligibility.statusLabel)
        assertTrue(eligibility.detail.orEmpty().contains("Install voice data"))
        assertTrue(eligibility.detail.orEmpty().contains("Text-to-speech output"))
    }

    @Test
    fun narrationSummaryPicksActualLocalGoogleRouteEvenIfOnlineIsFirst() {
        val engines = listOf(engine(voices = listOf(onlineVoice, localVoice)))
        val entries = listOf(ListenPreferenceEntry(onlineVoice.toRoute()), ListenPreferenceEntry(localVoice.toRoute()))
        val resolved = candidates(engines, onlineConsent, entries)

        val summary = listenNarrationSummary("en-US", engines, onlineConsent, resolved, entries)

        assertNotNull(summary.narratableRoute)
        assertEquals(localVoice.voiceName, summary.narratableRoute?.voiceName)
        assertTrue(summary.headline.startsWith("Story narration will use:"))
        assertTrue(summary.headline.contains(localVoice.voiceName))
        assertFalse(summary.headline.contains(onlineVoice.voiceName))
        assertTrue(summary.steps.isEmpty())
    }

    @Test
    fun narrationSummaryGivesInstallStepsWhenGoogleIsAbsent() {
        val engines = listOf(engine("com.example.other", "Other TTS", emptyList()))
        val summary = listenNarrationSummary("en-US", engines, onlineConsent, emptyList(), emptyList())

        assertNull(summary.narratableRoute)
        assertTrue(summary.headline.contains("Google Speech Recognition & Synthesis"))
        assertTrue(summary.steps.any { it.contains("Android Settings > Apps") })
        assertTrue(summary.steps.any { it.contains("Refresh engines") })
    }

    @Test
    fun narrationSummaryGivesSystemDefaultStepsWhenGoogleIsNotDefault() {
        val engines = listOf(engine(voices = listOf(localVoice), isSystemDefault = false))
        val entries = listOf(ListenPreferenceEntry(localVoice.toRoute()))
        val resolved = candidates(engines, localConsent, entries)

        val summary = listenNarrationSummary("en-US", engines, localConsent, resolved, entries)

        assertNull(summary.narratableRoute)
        assertTrue(summary.headline.contains("system default"))
        assertTrue(summary.steps.any { it.contains("Text-to-speech output") && it.contains("preferred engine") })
        assertTrue(summary.steps.any { it.contains("Neutral preview still works") })
    }

    @Test
    fun narrationSummaryGivesVoiceDataStepsWhenDataIsMissing() {
        val engines = listOf(engine(voices = listOf(localVoice), state = SpeechEngineState.MissingData))
        val entries = listOf(ListenPreferenceEntry(localVoice.toRoute()))
        val resolved = candidates(engines, localConsent, entries)

        val summary = listenNarrationSummary("en-US", engines, localConsent, resolved, entries)

        assertTrue(summary.headline.contains("voice data is missing"))
        assertTrue(summary.steps.any { it.contains("Install voice data") && it.contains("Refresh engines") })
    }

    @Test
    fun narrationSummaryAsksForConsentBeforeLocalNarration() {
        val engines = listOf(engine(voices = listOf(localVoice)))
        val entries = listOf(ListenPreferenceEntry(localVoice.toRoute()))
        val resolved = candidates(engines, ListenConsentState(), entries)

        val summary = listenNarrationSummary("en-US", engines, ListenConsentState(), resolved, entries)

        assertTrue(summary.headline.contains("isn't approved"))
        assertTrue(summary.steps.any { it.contains("Consent and privacy") })
    }

    @Test
    fun narrationSummaryAsksToAddOrEnableLocalGoogleVoice() {
        val engines = listOf(engine(voices = listOf(onlineVoice, localVoice)))

        val missingEntries = listOf(ListenPreferenceEntry(onlineVoice.toRoute()))
        val missingCandidates = candidates(engines, onlineConsent, missingEntries)
        val addSummary = listenNarrationSummary("en-US", engines, onlineConsent, missingCandidates, missingEntries)
        assertTrue(addSummary.steps.any { it.contains("Add a local Google voice") })
        assertTrue(addSummary.steps.any { it.contains("Neutral preview still works") })

        val disabledEntries = listOf(
            ListenPreferenceEntry(onlineVoice.toRoute()),
            ListenPreferenceEntry(localVoice.toRoute(), enabled = false),
        )
        val disabledCandidates = candidates(engines, onlineConsent, disabledEntries)
        val enableSummary = listenNarrationSummary("en-US", engines, onlineConsent, disabledCandidates, disabledEntries)
        assertTrue(enableSummary.steps.any { it.contains("Enable a local Google voice") })
    }

    @Test
    fun narrationSummaryExplainsMissingLocalVoiceDataWhenOnlyOnlineExists() {
        val engines = listOf(engine(voices = listOf(onlineVoice)))
        val entries = listOf(ListenPreferenceEntry(onlineVoice.toRoute()))
        val resolved = candidates(engines, onlineConsent, entries)

        val summary = listenNarrationSummary("en-US", engines, onlineConsent, resolved, entries)

        assertTrue(summary.steps.any { it.contains("No local Google voice is installed") })
        assertTrue(summary.steps.any { it.contains("Install voice data") })
    }

    @Test
    fun sharedEligibilityCopyMatchesOwnerDecision() {
        val lower = LISTEN_ELIGIBILITY_EXPLANATION.lowercase()
        assertTrue(lower.contains("local google voices"))
        assertTrue(lower.contains("can narrate stories"))
        assertTrue(lower.contains("neutral preview only"))
        assertTrue(lower.contains("does not enable story narration"))
    }

    @Test
    fun engineDetailExplainsPreviewOnlyAndMissingPrerequisites() {
        val external = engine("com.example.tts", "Example TTS", listOf(externalLocalVoice))
        assertTrue(listenEngineDetail(external, "en-US", onlineConsent).orEmpty().contains("Neutral preview only"))
        assertTrue(
            listenEngineDetail(engine(voices = listOf(localVoice)), "en-US", ListenConsentState())
                .orEmpty().contains("Approve Google speech engine"),
        )
        assertTrue(
            listenEngineDetail(engine(voices = listOf(localVoice), isSystemDefault = false), "en-US", localConsent)
                .orEmpty().contains("preferred engine"),
        )
        assertNull(listenEngineDetail(engine(voices = listOf(localVoice)), "en-US", localConsent))
    }

    @Test
    fun notificationFailureMessageUsesRealAndroidSettingsSteps() {
        val controllerMessage =
            "Notifications are off. Enable notifications to allow background narration, or keep the app open and retry."
        val mapped = listenDisplayMessage(controllerMessage)

        assertEquals(LISTEN_NOTIFICATION_SETTINGS_MESSAGE, mapped)
        assertTrue(mapped.orEmpty().contains("Android Settings > Apps > LitApp > Notifications"))
        assertTrue(mapped.orEmpty().contains("Listening playback channel"))
        assertTrue(mapped.orEmpty().contains("does not bypass"))
        assertFalse(mapped.orEmpty().lowercase().contains("keep the app open and retry"))
        assertEquals(LISTEN_PREVIEW_ONLY_DETAIL, listenDisplayMessage("Narration for Google isn't allowed for this source yet. Only neutral voice preview is available."))
        assertEquals("Preparing narration.", listenDisplayMessage("Preparing narration."))
        assertNull(listenDisplayMessage(null))
    }
}
