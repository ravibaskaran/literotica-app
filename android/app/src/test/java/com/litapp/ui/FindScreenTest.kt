package com.litapp.ui

import com.litapp.core.ReaderFindState
import com.litapp.core.findCoverageLabel
import com.litapp.core.findHighlightNeedle
import com.litapp.core.findMatchOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FindScreenTest {
    @Test
    fun partialCoverageLabelStaysTruthful() {
        val partial = findCoverageLabel(partial = true, pagesLoaded = 2, pagesTotal = 5)
        assertNotNull(partial)
        assertTrue(partial!!.contains("2 of 5"))
        assertTrue(partial.contains("loaded pages only"))
        assertNull(findCoverageLabel(partial = false, pagesLoaded = 5, pagesTotal = 5))
        assertNull(findCoverageLabel(partial = true, pagesLoaded = 5, pagesTotal = 5))
    }

    @Test
    fun noResultsAndSpecialCharacterQueriesStayUsable() {
        val empty = ReaderFindState(workId = "work:a", revisionId = 1)
            .withQuery("a+b [c]")
            .withResults("a+b [c]", emptyList())

        assertTrue(empty.hits.isEmpty())
        assertEquals(-1, empty.nextMatchIndex())
        assertEquals(-1, empty.previousMatchIndex())
        assertNull(empty.selectedHit)
        assertEquals("a+b [c]", findHighlightNeedle("\"a+b [c]\""))
    }

    @Test
    fun failureCopyAppearsOnlyForTheUnchangedFailedQuery() {
        assertTrue(findFailureVisible("quiet", "quiet", searchFailed = true))
        assertFalse(findFailureVisible("quiet", "quiet", searchFailed = false))
        assertFalse(findFailureVisible("quiet sea", "quiet", searchFailed = true))
        assertFalse(findFailureVisible("", "", searchFailed = true))
    }

    @Test
    fun quotedQueryOpensTheLiteralPassageOffset() {
        val text = "The lantern room held a [quiet] sea-glass light."
        val query = "\"[quiet] sea-glass\""
        assertEquals("[quiet] sea-glass", findHighlightNeedle(query))
        assertEquals(text.indexOf("[quiet] sea-glass").toLong(), findMatchOffset(text, query))
        assertEquals(0L, findMatchOffset(text, "missing"))
    }
}
