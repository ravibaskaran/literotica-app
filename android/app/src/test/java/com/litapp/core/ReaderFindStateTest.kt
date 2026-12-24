package com.litapp.core

import com.litapp.data.SearchHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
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
    fun specialCharactersStayLiteralForHighlightingAndPassageOffset() {
        assertEquals("a+b [c]", findHighlightNeedle("  \"a+b [c]\" "))
        assertEquals(3L, findMatchOffset("xx A+B [C] yy", "\"a+b [c]\""))
        assertEquals(0L, findMatchOffset("no match", "a+b [c]"))
        assertEquals(0L, findMatchOffset("anything", "   "))
    }
}
