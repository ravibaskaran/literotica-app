package com.litapp.listen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenProviderPolicyTest {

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
}
