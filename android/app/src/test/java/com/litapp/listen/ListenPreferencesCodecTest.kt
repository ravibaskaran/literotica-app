package com.litapp.listen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenPreferencesCodecTest {
    private val routeA = SpeechRoute(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-local-a",
        localeTag = "en-US",
        networkRequired = false,
    )
    private val routeB = SpeechRoute(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-local-b",
        localeTag = "en-US",
        networkRequired = true,
    )

    @Test
    fun entriesRoundTripThroughCodec() {
        val entries = listOf(
            ListenPreferenceEntry(routeA, enabled = true),
            ListenPreferenceEntry(routeB, enabled = false),
        )
        val encoded = encodeListenPreferenceEntries(entries)
        assertEquals(entries, decodeListenPreferenceEntries(encoded))
        assertEquals(emptyList<ListenPreferenceEntry>(), decodeListenPreferenceEntries(encodeListenPreferenceEntries(emptyList())))
    }

    @Test
    fun explicitEmptyStoredLanguageListIsPreserved() {
        val stored = mapOf(
            listenRoutesPreferenceKey("en-US") to encodeListenPreferenceEntries(emptyList()),
        )
        val decoded = decodeListenRoutes(setOf("en-US")) { tag ->
            stored[listenRoutesPreferenceKey(tag)]
        }

        assertTrue(decoded.containsKey("en-US"))
        assertEquals(emptyList<ListenPreferenceEntry>(), decoded["en-US"])
        val preferences = ListenPreferences(routesByLanguage = decoded)
        assertTrue(hasStoredPreferenceEntries(preferences, "en-US"))
        assertTrue(ensurePreferenceEntries(preferences, "en-US", emptyList(), ListenConsentState()).isEmpty())
    }

    @Test
    fun removedVoicesStayRemovedAcrossReload() {
        val languages = setOf("en-US")
        val stored = mutableMapOf<String, String>()

        fun save(preferences: ListenPreferences) {
            stored.clear()
            preferences.routesByLanguage.forEach { (tag, entries) ->
                stored[listenRoutesPreferenceKey(tag)] = encodeListenPreferenceEntries(entries)
            }
        }

        fun load(): ListenPreferences = ListenPreferences(
            routesByLanguage = decodeListenRoutes(languages) { tag ->
                stored[listenRoutesPreferenceKey(tag)]
            },
        )

        save(ListenPreferences(routesByLanguage = mapOf("en-US" to listOf(ListenPreferenceEntry(routeA)))))
        assertEquals(listOf(ListenPreferenceEntry(routeA)), load().entriesFor("en-US"))

        val remaining = emptyList<ListenPreferenceEntry>()
        save(ListenPreferences(routesByLanguage = mapOf("en-US" to remaining)))
        val reloaded = load()
        assertTrue(hasStoredPreferenceEntries(reloaded, "en-US"))
        assertTrue(reloaded.entriesFor("en-US").isEmpty())
    }

    @Test
    fun absentLanguageKeyFallsBackWithoutInventingStoredEntry() {
        val decoded = decodeListenRoutes(setOf("en-US")) { null }
        assertFalse(decoded.containsKey("en-US"))
        assertFalse(hasStoredPreferenceEntries(ListenPreferences(routesByLanguage = decoded), "en-US"))
    }
}
