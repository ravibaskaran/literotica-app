package com.litapp.listen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenProviderPolicyTest {

    private val localRoute = SpeechRoute(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-x-sfg-local",
        localeTag = "en-US",
        networkRequired = false,
    )

    @Test
    fun systemDefaultRequestIsTheOnlyNarrativeConstrainedRecipient() {
        assertEquals(
            ProviderRecipientConstraint.SystemDefaultRequested,
            recipientConstraint(GOOGLE_TTS_PACKAGE, GOOGLE_TTS_PACKAGE),
        )
        assertTrue(isRecipientConstrainedForNarrative(ProviderRecipientConstraint.SystemDefaultRequested))
        assertEquals(
            ProviderRecipientConstraint.NonDefaultRequested,
            recipientConstraint("com.example.tts", GOOGLE_TTS_PACKAGE),
        )
        assertFalse(isRecipientConstrainedForNarrative(ProviderRecipientConstraint.NonDefaultRequested))
    }

    @Test
    fun missingOrBlankRequestedOrDefaultIsUnknownAndNeverNarrativeSafe() {
        assertEquals(ProviderRecipientConstraint.Unknown, recipientConstraint("  ", GOOGLE_TTS_PACKAGE))
        assertEquals(ProviderRecipientConstraint.Unknown, recipientConstraint(GOOGLE_TTS_PACKAGE, null))
        assertEquals(ProviderRecipientConstraint.Unknown, recipientConstraint(GOOGLE_TTS_PACKAGE, ""))
        assertFalse(isRecipientConstrainedForNarrative(ProviderRecipientConstraint.Unknown))
    }

    @Test
    fun voiceNotInstalledFeatureUsesExactMatchAndHandlesNullSet() {
        val feature = "notInstalled"

        assertTrue(voiceMarkedNotInstalled(setOf("foo", feature), feature))
        assertFalse(voiceMarkedNotInstalled(setOf("foo", "notInstalled.extra"), feature))
        assertFalse(voiceMarkedNotInstalled(setOf("NOTINSTALLED"), feature))
        assertFalse(voiceMarkedNotInstalled(emptySet(), feature))
        assertFalse(voiceMarkedNotInstalled(null, feature))
        assertFalse(voiceMarkedNotInstalled(setOf(feature), ""))
    }

    @Test
    fun currentSystemDefaultMatchingRequestedIsTheOnlyUnblockedNarrativeSpeak() {
        val rejection = providerSpeakRejection(
            initialized = true,
            requestedPackage = GOOGLE_TTS_PACKAGE,
            routePackage = GOOGLE_TTS_PACKAGE,
            systemDefaultAtInit = GOOGLE_TTS_PACKAGE,
            currentSystemDefault = GOOGLE_TTS_PACKAGE,
        )
        assertEquals(ProviderSpeakRejection.None, rejection)
        assertFalse(isProviderRequestBlocked(rejection, allowUnverifiedProvider = false))
    }

    @Test
    fun defaultEngineChangingAfterInitIsRejectedAsDefaultEngineChanged() {
        val rejection = providerSpeakRejection(
            initialized = true,
            requestedPackage = GOOGLE_TTS_PACKAGE,
            routePackage = GOOGLE_TTS_PACKAGE,
            systemDefaultAtInit = GOOGLE_TTS_PACKAGE,
            currentSystemDefault = "com.example.other.tts",
        )
        assertEquals(ProviderSpeakRejection.DefaultEngineChanged, rejection)
        assertTrue(isProviderRequestBlocked(rejection, allowUnverifiedProvider = false))
        assertFalse(isProviderRequestBlocked(rejection, allowUnverifiedProvider = true))
    }

    @Test
    fun routePackageChangeIsRejectedAsPackageChanged() {
        val rejection = providerSpeakRejection(
            initialized = true,
            requestedPackage = GOOGLE_TTS_PACKAGE,
            routePackage = "com.example.tts",
            systemDefaultAtInit = "com.example.tts",
            currentSystemDefault = "com.example.tts",
        )
        assertEquals(ProviderSpeakRejection.PackageChanged, rejection)
        assertTrue(isProviderRequestBlocked(rejection, allowUnverifiedProvider = false))
        assertTrue(isProviderRequestBlocked(rejection, allowUnverifiedProvider = true))
    }

    @Test
    fun nonDefaultAndUnknownDefaultFailClosedForNarrative() {
        val nonDefault = providerSpeakRejection(
            initialized = true,
            requestedPackage = "com.example.tts",
            routePackage = "com.example.tts",
            systemDefaultAtInit = GOOGLE_TTS_PACKAGE,
            currentSystemDefault = GOOGLE_TTS_PACKAGE,
        )
        assertEquals(ProviderSpeakRejection.NotSystemDefault, nonDefault)
        assertTrue(isProviderRequestBlocked(nonDefault, allowUnverifiedProvider = false))
        assertFalse(isProviderRequestBlocked(nonDefault, allowUnverifiedProvider = true))

        val unknownCurrent = providerSpeakRejection(
            initialized = true,
            requestedPackage = GOOGLE_TTS_PACKAGE,
            routePackage = GOOGLE_TTS_PACKAGE,
            systemDefaultAtInit = GOOGLE_TTS_PACKAGE,
            currentSystemDefault = null,
        )
        assertEquals(ProviderSpeakRejection.SystemDefaultUnknown, unknownCurrent)
        assertTrue(isProviderRequestBlocked(unknownCurrent, allowUnverifiedProvider = false))

        val blankCurrent = providerSpeakRejection(
            initialized = true,
            requestedPackage = GOOGLE_TTS_PACKAGE,
            routePackage = GOOGLE_TTS_PACKAGE,
            systemDefaultAtInit = GOOGLE_TTS_PACKAGE,
            currentSystemDefault = "  ",
        )
        assertEquals(ProviderSpeakRejection.SystemDefaultUnknown, blankCurrent)

        val unknownAtInit = providerSpeakRejection(
            initialized = true,
            requestedPackage = "com.example.tts",
            routePackage = "com.example.tts",
            systemDefaultAtInit = null,
            currentSystemDefault = GOOGLE_TTS_PACKAGE,
        )
        assertEquals(ProviderSpeakRejection.NotSystemDefault, unknownAtInit)
    }

    @Test
    fun uninitializedOrMissingPackageIsRejectedEvenForPreview() {
        val notInitialized = providerSpeakRejection(
            initialized = false,
            requestedPackage = GOOGLE_TTS_PACKAGE,
            routePackage = GOOGLE_TTS_PACKAGE,
            systemDefaultAtInit = null,
            currentSystemDefault = GOOGLE_TTS_PACKAGE,
        )
        assertEquals(ProviderSpeakRejection.NotInitialized, notInitialized)
        assertTrue(isProviderRequestBlocked(notInitialized, allowUnverifiedProvider = true))

        val blankRequested = providerSpeakRejection(
            initialized = true,
            requestedPackage = "  ",
            routePackage = GOOGLE_TTS_PACKAGE,
            systemDefaultAtInit = GOOGLE_TTS_PACKAGE,
            currentSystemDefault = GOOGLE_TTS_PACKAGE,
        )
        assertEquals(ProviderSpeakRejection.NotInitialized, blankRequested)
        assertTrue(isProviderRequestBlocked(blankRequested, allowUnverifiedProvider = true))
    }

    @Test
    fun voiceMatchRequiresNameExactLocaleNetworkModeAndInstalledState() {
        val feature = "notInstalled"
        val matching = SpeechVoiceMatchCandidate(
            name = localRoute.voiceName,
            localeTag = "en-us",
            networkRequired = false,
            features = setOf("someFeature"),
        )
        assertTrue(voiceMatchesRoute(matching, localRoute, feature))

        assertFalse(
            voiceMatchesRoute(matching.copy(name = "other-voice"), localRoute, feature),
        )
        assertFalse(
            voiceMatchesRoute(matching.copy(name = "   "), localRoute, feature),
        )
        assertFalse(
            voiceMatchesRoute(matching.copy(name = null), localRoute, feature),
        )
    }

    @Test
    fun sameNamedVoiceSubstitutionWithDifferentLocaleNetworkOrInstallStateFailsClosed() {
        val feature = "notInstalled"
        val matching = SpeechVoiceMatchCandidate(
            name = localRoute.voiceName,
            localeTag = "en-US",
            networkRequired = false,
            features = emptySet(),
        )

        val otherRegion = matching.copy(localeTag = "en-GB")
        assertFalse(voiceMatchesRoute(otherRegion, localRoute, feature))

        val otherLanguage = matching.copy(localeTag = "fr-FR")
        assertFalse(voiceMatchesRoute(otherLanguage, localRoute, feature))

        val onlineSubstitute = matching.copy(networkRequired = true)
        assertFalse(voiceMatchesRoute(onlineSubstitute, localRoute, feature))

        val unknownNetwork = matching.copy(networkRequired = null)
        assertFalse(voiceMatchesRoute(unknownNetwork, localRoute, feature))

        val missingData = matching.copy(features = setOf(feature))
        assertFalse(voiceMatchesRoute(missingData, localRoute, feature))

        val missingLocale = matching.copy(localeTag = null)
        assertFalse(voiceMatchesRoute(missingLocale, localRoute, feature))
    }
}
