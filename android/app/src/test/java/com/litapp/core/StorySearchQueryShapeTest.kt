package com.litapp.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorySearchQueryShapeTest {
    @Test
    fun authorOnlySearchOmitsBlankKeywordButPreservesOtherQueryModes() {
        assertFalse(shouldIncludeKeywordSearchQuery("  ", "example-author"))
        assertTrue(shouldIncludeKeywordSearchQuery("lighthouse", "example-author"))
        assertTrue(shouldIncludeKeywordSearchQuery("", null))
        assertTrue(shouldIncludeKeywordSearchQuery("", "   "))
    }
}
