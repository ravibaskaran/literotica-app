package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ReadingHubPrefsTest {

    @Test
    fun defaultsMatchPrivacyConservativeToggleState() {
        val state = ReadingHubPrefs.state(counts = null, suggestions = null)
        assertEquals(ReadingHubToggleState(counts = true, suggestions = false), state)
        assertEquals(true, state.counts)
        assertEquals(false, state.suggestions)
    }

    @Test
    fun storedTogglesRoundTripAndExplicitValuesOverride() {
        val defaults = ReadingHubPrefs.state(null, null)
        val toggled = defaults.withCounts(false).withSuggestions(true)
        assertEquals(ReadingHubToggleState(counts = false, suggestions = true), toggled)

        val stored = ReadingHubPrefs.state(counts = false, suggestions = true)
        assertEquals(stored, ReadingHubPrefs.read(stored, counts = null, suggestions = null))
        assertEquals(
            ReadingHubToggleState(counts = true, suggestions = false),
            ReadingHubPrefs.read(stored, counts = true, suggestions = false),
        )
        assertEquals(defaults, toggled.withCounts(true).withSuggestions(false))
    }

    @Test
    fun preferenceKeysAreDistinct() {
        assertNotEquals(ReadingHubPrefs.COUNTS_KEY, ReadingHubPrefs.SUGGESTIONS_KEY)
    }
}
