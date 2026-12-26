package com.litapp.listen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenCatalogPolicyTest {

    private val voice = SpeechVoice(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-x-sfg-local",
        localeTag = "en-US",
        networkRequired = false,
    )

    @Test
    fun catalogVoiceFiltersBlankAndNotInstalledEntries() {
        assertNull(
            catalogVoice(
                GOOGLE_TTS_PACKAGE,
                GOOGLE_ENGINE_LABEL,
                CatalogVoiceSnapshot("  ", "en-US", false, notInstalled = false),
            ),
        )
        assertNull(
            catalogVoice(
                GOOGLE_TTS_PACKAGE,
                GOOGLE_ENGINE_LABEL,
                CatalogVoiceSnapshot("voice", " ", false, notInstalled = false),
            ),
        )
        assertNull(
            catalogVoice(
                GOOGLE_TTS_PACKAGE,
                GOOGLE_ENGINE_LABEL,
                CatalogVoiceSnapshot("voice", "en-US", false, notInstalled = true),
            ),
        )
    }

    @Test
    fun catalogVoiceDefaultsUnknownNetworkModeToNetworkRequired() {
        val mapped = catalogVoice(
            "com.example.tts",
            "Example TTS",
            CatalogVoiceSnapshot(
                name = "external-voice",
                localeTag = "en_gb",
                networkRequired = null,
                notInstalled = false,
                quality = 7,
                latency = 3,
            ),
        )
        assertEquals("com.example.tts", mapped?.enginePackage)
        assertEquals("Example TTS", mapped?.engineLabel)
        assertEquals("external-voice", mapped?.voiceName)
        assertEquals("en-GB", mapped?.localeTag)
        assertTrue(mapped?.networkRequired == true)
        assertEquals(7, mapped?.quality)
        assertEquals(3, mapped?.latency)
    }

    @Test
    fun catalogEngineStateNeverClaimsReadyWithoutUsableVoices() {
        assertEquals(SpeechEngineState.MissingData, catalogEngineState(emptyList(), "en-US"))
        assertEquals(SpeechEngineState.MissingData, catalogEngineState(emptyList(), null))
        assertEquals(
            SpeechEngineState.UnsupportedLanguage,
            catalogEngineState(listOf(voice), "fr-FR"),
        )
        assertEquals(SpeechEngineState.Ready, catalogEngineState(listOf(voice), "en-GB"))
        assertEquals(SpeechEngineState.Ready, catalogEngineState(listOf(voice), null))
    }

    @Test
    fun systemDefaultFlagIsExplicitAndFalseWhenUnknown() {
        assertTrue(engineIsSystemDefault(GOOGLE_TTS_PACKAGE, GOOGLE_TTS_PACKAGE))
        assertTrue(engineIsSystemDefault(" $GOOGLE_TTS_PACKAGE ", GOOGLE_TTS_PACKAGE))
        assertFalse(engineIsSystemDefault("com.example.tts", GOOGLE_TTS_PACKAGE))
        assertFalse(engineIsSystemDefault(GOOGLE_TTS_PACKAGE, null))
        assertFalse(engineIsSystemDefault(GOOGLE_TTS_PACKAGE, " "))
        assertFalse(engineIsSystemDefault("", GOOGLE_TTS_PACKAGE))
    }
}
