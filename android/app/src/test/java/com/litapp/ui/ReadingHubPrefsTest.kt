package com.litapp.ui

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class ReadingHubPrefsTest {

    @Test
    fun defaultsArePrivacyConservativeAndKeysAreDistinct() {
        assertTrue(ReadingHubPrefs.DEFAULT_COUNTS)
        assertFalse(ReadingHubPrefs.DEFAULT_SUGGESTIONS)
        assertNotEquals(ReadingHubPrefs.COUNTS_KEY, ReadingHubPrefs.SUGGESTIONS_KEY)
    }
}
