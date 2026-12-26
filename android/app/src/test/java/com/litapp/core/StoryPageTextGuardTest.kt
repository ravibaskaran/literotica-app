package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoryPageTextGuardTest {
    @Test
    fun onlyStringPageTextIsReadableProse() {
        assertEquals("Plain story text.", LiteroticaApiClient.readableStoryPageText("Plain story text."))
        assertEquals("", LiteroticaApiClient.readableStoryPageText(""))
        assertNull(LiteroticaApiClient.readableStoryPageText(null))
        assertNull(LiteroticaApiClient.readableStoryPageText(mapOf("unexpected" to "object")))
        assertNull(LiteroticaApiClient.readableStoryPageText(listOf("array")))
        assertNull(LiteroticaApiClient.readableStoryPageText(42))
        assertNull(LiteroticaApiClient.readableStoryPageText(true))
    }
}
