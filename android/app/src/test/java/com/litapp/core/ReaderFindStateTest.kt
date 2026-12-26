package com.litapp.core

import com.litapp.data.SearchHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderFindStateTest {
    private val hits = listOf(
        SearchHit(ordinal = 2, snippet = "sea glass"),
        SearchHit(ordinal = 5, snippet = "sea wall"),
        SearchHit(ordinal = 9, snippet = "sea light"),
    )

    @Test
    fun sameWorkRevisionKeepsQueryResultsSelectionAndListPosition() {
        val saved = findStateFor(null, "work:a", 7)
            .withQuery("sea")
            .withResults("sea", hits)
            .select(1)
            .saveListPosition(3, 44)

        val reentered = findStateFor(saved, "work:a", 7)
        assertSame(saved, reentered)
        assertEquals("sea", reentered.query)
        assertEquals("sea", reentered.searchedQuery)
        assertEquals(hits, reentered.hits)
        assertEquals(1, reentered.selectedIndex)
        assertEquals(3, reentered.listIndex)
        assertEquals(44, reentered.listOffset)
    }

    @Test
    fun workOrRevisionChangeInvalidatesFindState() {
        val saved = findStateFor(null, "work:a", 7)
            .withQuery("sea")
            .withResults("sea", hits)
            .select(2)
            .saveListPosition(2, 10)

        val otherWork = findStateFor(saved, "work:b", 7)
        assertEquals(ReaderFindState(workId = "work:b", revisionId = 7), otherWork)

        val otherRevision = findStateFor(saved, "work:a", 8)
        assertEquals(ReaderFindState(workId = "work:a", revisionId = 8), otherRevision)
    }

    @Test
    fun loadedCoverageGrowthInvalidatesSettledSearchAndKeepsQuery() {
        val saved = findStateFor(null, "work:a", 7, coverageKey = findCoverageKey(1, 3, 10))
            .withQuery("sea")
            .withResults("sea", listOf(hits.first()))
            .select(0)
            .saveListPosition(2, 12)
        assertEquals("sea", saved.searchedQuery)
        assertEquals(1, saved.hits.size)

        val grown = findStateFor(saved, "work:a", 7, coverageKey = findCoverageKey(2, 3, 20))
        assertEquals("sea", grown.query)
        assertEquals("", grown.searchedQuery)
        assertTrue(grown.hits.isEmpty())
        assertEquals(-1, grown.selectedIndex)
        assertEquals(0, grown.listIndex)
        assertEquals(0, grown.listOffset)
        assertFalse(findSearchSkippable(grown.searchedQuery, "sea", grown.searchFailed))
    }

    @Test
    fun repeatedSameResultsPreserveSelectionAndScroll() {
        val saved = findStateFor(null, "work:a", 7)
            .withResults("sea", hits)
            .select(2)
            .saveListPosition(1, 20)

        val same = saved.withResults("sea", hits)
        assertSame(saved, same)
        assertEquals(2, same.selectedIndex)
        assertEquals(1, same.listIndex)
        assertEquals(20, same.listOffset)
    }

    @Test
    fun newQueryAndNewResultsResetSelectionAndListPosition() {
        val saved = findStateFor(null, "work:a", 7)
            .withResults("sea", hits)
            .select(2)
            .saveListPosition(2, 20)

        val edited = saved.withQuery("seag")
        assertEquals(-1, edited.selectedIndex)
        assertEquals(2, edited.listIndex)

        val newResults = edited.withQuery("seag").withResults("seag", listOf(hits.first()))
        assertEquals("seag", newResults.searchedQuery)
        assertEquals(-1, newResults.selectedIndex)
        assertEquals(0, newResults.listIndex)
        assertEquals(0, newResults.listOffset)
    }

    @Test
    fun navigationWrapsBothBoundariesAndHandlesNoResults() {
        assertEquals(-1, nextFindMatchIndex(-1, 0))
        assertEquals(-1, previousFindMatchIndex(0, 0))

        assertEquals(0, nextFindMatchIndex(-1, 3))
        assertEquals(0, previousFindMatchIndex(-1, 3))
        assertEquals(1, nextFindMatchIndex(0, 3))
        assertEquals(2, nextFindMatchIndex(1, 3))
        assertEquals(0, nextFindMatchIndex(2, 3))
        assertEquals(2, previousFindMatchIndex(0, 3))
        assertEquals(1, previousFindMatchIndex(2, 3))

        var state = findStateFor(null, "work:a", 7).withResults("sea", hits)
        val visited = mutableListOf<Long>()
        repeat(4) {
            val index = state.nextMatchIndex()
            state = state.select(index)
            visited += state.selectedHit!!.ordinal
        }
        assertEquals(listOf(2L, 5L, 9L, 2L), visited)
    }

    @Test
    fun failureIsDistinctFromAGenuineEmptyResult() {
        val empty = findStateFor(null, "work:a", 7).withResults("zzz", emptyList())
        assertEquals("zzz", empty.searchedQuery)
        assertEquals(false, empty.searchFailed)
        assertTrue(empty.hits.isEmpty())

        val failed = findStateFor(null, "work:a", 7).withSearchFailure("zzz")
        assertEquals("zzz", failed.searchedQuery)
        assertEquals(true, failed.searchFailed)
        assertTrue(failed.hits.isEmpty())
    }

    @Test
    fun unchangedFailedQueryCanRetryButSettledEmptyResultDoesNot() {
        val failed = findStateFor(null, "work:a", 7).withQuery("zzz").withSearchFailure("zzz")
        assertFalse(findSearchSkippable(failed.searchedQuery, "zzz", failed.searchFailed))
        assertFalse(findSearchSkippable(failed.searchedQuery, "zzz", failed.searchFailed, force = true))

        val empty = findStateFor(null, "work:a", 7).withQuery("zzz").withResults("zzz", emptyList())
        assertTrue(findSearchSkippable(empty.searchedQuery, "zzz", empty.searchFailed))
        assertFalse(findSearchSkippable(empty.searchedQuery, "zzz", empty.searchFailed, force = true))
        assertFalse(findSearchSkippable(empty.searchedQuery, "other", empty.searchFailed))
    }

    @Test
    fun sameQueryRetryFailureKeepsMatchAndResultsThenSuccessPreservesSelection() {
        val shown = findStateFor(null, "work:a", 7)
            .withQuery("sea")
            .withResults("sea", hits)
            .select(1)
            .saveListPosition(2, 18)

        val failedOnce = shown.withSearchFailure("sea")
        assertEquals(true, failedOnce.searchFailed)
        assertEquals("sea", failedOnce.searchedQuery)
        assertEquals(hits, failedOnce.hits)
        assertEquals(1, failedOnce.selectedIndex)
        assertEquals(2, failedOnce.listIndex)
        assertEquals(18, failedOnce.listOffset)

        // Same query retried and succeeded with identical results keeps the match.
        val recovered = failedOnce.withResults("sea", hits)
        assertEquals(false, recovered.searchFailed)
        assertEquals(1, recovered.selectedIndex)
        assertEquals(2, recovered.listIndex)
        assertEquals(18, recovered.listOffset)
        assertEquals(shown.copy(searchFailed = false), recovered)

        // A failure for an edited query must not carry the old query's matches.
        val different = shown.withQuery("seag").withSearchFailure("seag")
        assertEquals(true, different.searchFailed)
        assertEquals("seag", different.searchedQuery)
        assertTrue(different.hits.isEmpty())
        assertEquals(-1, different.selectedIndex)
        assertEquals(0, different.listIndex)
        assertEquals(0, different.listOffset)
    }

    @Test
    fun staleSearchResultIsRejectedAfterWorkRevisionOrQueryChange() {
        val state = findStateFor(null, "work:a", 7).withQuery("sea").withResults("sea", hits)

        assertTrue(findResultIsCurrent("work:a", 7, "sea", "work:a", state, 7))
        assertFalse(findResultIsCurrent("work:b", 7, "sea", "work:b", state, 7))
        assertFalse(findResultIsCurrent("work:a", 8, "sea", "work:a", state, 8))
        assertFalse(findResultIsCurrent("work:a", 7, "seag", "work:a", state, 7))
        assertFalse(findResultIsCurrent("work:a", 7, "sea", null, state, 7))

        val movedRevision = findStateFor(state, "work:a", 8)
        assertFalse(findResultIsCurrent("work:a", 7, "sea", "work:a", movedRevision, 7))
        assertFalse(findResultIsCurrent("work:a", 7, "sea", "work:a", state, 8))
        assertEquals(false, movedRevision.searchFailed)
        assertTrue(movedRevision.hits.isEmpty())
    }

    @Test
    fun editingQueryClearsFailureSoNewQueryStartsClean() {
        val failed = findStateFor(null, "work:a", 7)
            .withQuery("zzz")
            .withSearchFailure("zzz")

        val edited = failed.withQuery("sea")
        assertEquals(false, edited.searchFailed)
        assertEquals("sea", edited.query)
        assertEquals("zzz", edited.searchedQuery)

        // Returning to the failed query before another search keeps its failure.
        assertEquals(true, failed.withQuery("sea").withQuery("zzz").searchFailed)
    }

    @Test
    fun specialCharactersStayLiteralForHighlightingAndPassageOffset() {
        assertEquals("a+b [c]", findHighlightNeedle("  \"a+b [c]\" "))
        assertEquals(3L, findMatchOffset("xx A+B [C] yy", "\"a+b [c]\""))
        assertEquals(0L, findMatchOffset("no match", "a+b [c]"))
        assertEquals(0L, findMatchOffset("anything", "   "))

        val empty = ReaderFindState(workId = "work:a", revisionId = 1)
            .withQuery("a+b [c]")
            .withResults("a+b [c]", emptyList())
        assertTrue(empty.hits.isEmpty())
        assertEquals(-1, empty.nextMatchIndex())
        assertEquals(-1, empty.previousMatchIndex())
        assertNull(empty.selectedHit)
        assertEquals("a+b [c]", findHighlightNeedle("\"a+b [c]\""))

        val text = "The lantern room held a [quiet] sea-glass light."
        val query = "\"[quiet] sea-glass\""
        assertEquals("[quiet] sea-glass", findHighlightNeedle(query))
        assertEquals(text.indexOf("[quiet] sea-glass").toLong(), findMatchOffset(text, query))
        assertEquals(0L, findMatchOffset(text, "missing"))
    }
}
