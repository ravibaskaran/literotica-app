package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchResultMessagingTest {

    private fun state(counts: SearchResultCounts, failure: String? = null, challengeUrl: String? = null) =
        classifySearchResults(
            hasSubmitted = true,
            loading = false,
            cancelled = false,
            failure = failure,
            challengeUrl = challengeUrl,
            unsupportedConstraint = false,
            counts = counts,
        )

    @Test
    fun allFilteredPageDistinguishesExclusionsFromHideRead() {
        val excluded = SearchResultCounts(serverTotal = 10, shownOnPage = 0, excludedOnPage = 2)
        assertEquals(SearchResultsState.AllLocalHidden, state(excluded))
        val excludedMessage = searchEmptyMessage(SearchResultsState.AllLocalHidden, excluded)!!
        assertEquals("All results on this page are hidden", excludedMessage.title)
        assertTrue(excludedMessage.body.contains("2 items on this page are not shown: 2 excluded by tags or categories."))
        assertTrue(excludedMessage.body.contains("apply to loaded results only."))

        val read = SearchResultCounts(serverTotal = 10, shownOnPage = 0, readHiddenOnPage = 1)
        val readMessage = searchEmptyMessage(SearchResultsState.AllLocalHidden, read)!!
        assertTrue(readMessage.body.contains("1 item on this page is not shown: 1 hidden by Hide read."))

        val both = SearchResultCounts(
            serverTotal = 10,
            shownOnPage = 0,
            excludedOnPage = 1,
            readHiddenOnPage = 2,
        )
        val bothMessage = searchEmptyMessage(SearchResultsState.AllLocalHidden, both)!!
        assertTrue(
            bothMessage.body.contains(
                "3 items on this page are not shown: 1 excluded by tags or categories, 2 hidden by Hide read.",
            ),
        )
    }

    @Test
    fun allFilteredPageAlsoReportsUnsupportedMedia() {
        val counts = SearchResultCounts(
            serverTotal = 5,
            shownOnPage = 0,
            excludedOnPage = 1,
            unsupportedMediaOnPage = 1,
        )
        assertEquals(SearchResultsState.AllLocalHidden, state(counts))
        val message = searchEmptyMessage(SearchResultsState.AllLocalHidden, counts)!!
        assertTrue(
            message.body.contains(
                "2 items on this page are not shown: 1 excluded by tags or categories, 1 unsupported media.",
            ),
        )
    }

    @Test
    fun unsupportedMediaOnlyPageExplainsServerTotalAndLaterEligiblePages() {
        val laterPage = SearchResultCounts(
            serverTotal = 10,
            shownOnPage = 0,
            unsupportedMediaOnPage = 2,
            hasNextPage = true,
        )
        assertEquals(SearchResultsState.AllUnsupportedMedia, state(laterPage))
        val message = searchEmptyMessage(SearchResultsState.AllUnsupportedMedia, laterPage)!!
        assertEquals("No supported stories on this page", message.title)
        assertEquals(
            "The server reported 10 results, but 2 items on this page are unsupported media " +
                "(such as audio) and not shown in story results. Use Next to check the next page.",
            message.body,
        )

        val middlePage = laterPage.copy(hasPreviousPage = true)
        val middleMessage = searchEmptyMessage(SearchResultsState.AllUnsupportedMedia, middlePage)!!
        assertTrue(middleMessage.body.endsWith("Use Prev or Next to check other pages."))

        val earlierPage = laterPage.copy(hasPreviousPage = true, hasNextPage = false)
        val earlierMessage = searchEmptyMessage(SearchResultsState.AllUnsupportedMedia, earlierPage)!!
        assertTrue(earlierMessage.body.endsWith("Use Prev to check earlier pages."))
    }

    @Test
    fun unsupportedMediaOnlyPageUsesSingularGrammar() {
        val counts = SearchResultCounts(serverTotal = 1, shownOnPage = 0, unsupportedMediaOnPage = 1)
        assertEquals(SearchResultsState.AllUnsupportedMedia, state(counts))
        val message = searchEmptyMessage(SearchResultsState.AllUnsupportedMedia, counts)!!
        assertEquals(
            "The server reported 1 result, but 1 item on this page is unsupported media " +
                "(such as audio) and not shown in story results.",
            message.body,
        )
        assertEquals("1–1 of 1", searchResultRangeText(0, counts))
    }

    @Test
    fun mixedContentKeepsServerSpanAndBreaksDownHiddenReasons() {
        val counts = SearchResultCounts(
            serverTotal = 25,
            shownOnPage = 2,
            unsupportedMediaOnPage = 1,
            excludedOnPage = 1,
            readHiddenOnPage = 1,
        )
        assertEquals(SearchResultsState.Results, state(counts))
        assertEquals(5, counts.serverPageSize)
        assertEquals(2, counts.localHiddenOnPage)
        assertEquals(3, counts.hiddenOnPage)
        assertEquals(
            "3 items on this page not shown: 1 excluded by tags or categories, " +
                "1 hidden by Hide read, 1 unsupported media.",
            searchHiddenNote(counts),
        )
        assertEquals("1–5 of 25", searchResultRangeText(0, counts))
    }

    @Test
    fun emptyServerPageWithTotalKeepsTotalAndPaginationHint() {
        val counts = SearchResultCounts(
            serverTotal = 25,
            shownOnPage = 0,
            hasPreviousPage = true,
            hasNextPage = true,
        )
        assertEquals(SearchResultsState.EmptyPageWithServerTotal, state(counts))
        val message = searchEmptyMessage(SearchResultsState.EmptyPageWithServerTotal, counts)!!
        assertEquals("No results on this page", message.title)
        assertEquals(
            "The server reported 25 results, but none are on this page. Use Prev or Next to check other pages.",
            message.body,
        )
        assertEquals("0 of 25 results", searchResultRangeText(25, counts))

        val singular = SearchResultCounts(serverTotal = 1, shownOnPage = 0)
        val singularMessage = searchEmptyMessage(SearchResultsState.EmptyPageWithServerTotal, singular)!!
        assertEquals("The server reported 1 result, but none are on this page.", singularMessage.body)
        assertEquals("0 of 1 result", searchResultRangeText(0, singular))
    }

    @Test
    fun genuinelyEmptyResultsAreDistinctFromEmptyPagesWithServerTotal() {
        val empty = SearchResultCounts(serverTotal = 0, shownOnPage = 0)
        assertEquals(SearchResultsState.EmptyServerResults, state(empty))
        assertNull(searchEmptyMessage(SearchResultsState.EmptyServerResults, empty))
        assertEquals("0 results", searchResultRangeText(0, empty))
    }

    @Test
    fun errorsAndChallengeStatesWinOverEmptyResultMessaging() {
        val allHidden = SearchResultCounts(
            serverTotal = 25,
            shownOnPage = 0,
            excludedOnPage = 1,
            unsupportedMediaOnPage = 1,
        )
        assertEquals(SearchResultsState.Error, state(allHidden, failure = "Offline"))
        assertEquals(
            SearchResultsState.Challenge,
            state(allHidden, failure = "Verify", challengeUrl = "https://literotica.com/challenge"),
        )
        assertEquals(
            SearchResultsState.Loading,
            classifySearchResults(
                hasSubmitted = true,
                loading = true,
                cancelled = false,
                failure = "Offline",
                challengeUrl = null,
                unsupportedConstraint = false,
                counts = allHidden,
            ),
        )
        assertEquals(
            SearchResultsState.Cancelled,
            classifySearchResults(
                hasSubmitted = true,
                loading = false,
                cancelled = true,
                failure = null,
                challengeUrl = null,
                unsupportedConstraint = false,
                counts = allHidden,
            ),
        )
        assertEquals(
            SearchResultsState.UnsupportedConstraint,
            classifySearchResults(
                hasSubmitted = true,
                loading = false,
                cancelled = false,
                failure = null,
                challengeUrl = null,
                unsupportedConstraint = true,
                counts = allHidden,
            ),
        )
        assertEquals(
            SearchResultsState.NotSubmitted,
            classifySearchResults(
                hasSubmitted = false,
                loading = false,
                cancelled = false,
                failure = null,
                challengeUrl = null,
                unsupportedConstraint = false,
                counts = allHidden,
            ),
        )
    }

    @Test
    fun rangeTextAndHiddenNoteUseSingularPluralGrammar() {
        assertEquals("1 result", searchResultRangeText(0, SearchResultCounts(0, 1)))
        assertEquals("2 results", searchResultRangeText(0, SearchResultCounts(0, 2)))
        assertEquals(
            "1 item on this page not shown: 1 hidden by Hide read.",
            searchHiddenNote(SearchResultCounts(serverTotal = 5, shownOnPage = 1, readHiddenOnPage = 1)),
        )
        assertEquals(
            "2 items on this page not shown: 2 excluded by tags or categories.",
            searchHiddenNote(SearchResultCounts(serverTotal = 5, shownOnPage = 1, excludedOnPage = 2)),
        )
    }

    @Test
    fun livePagedSubmissionsCarriesUnsupportedMediaCountWithZeroDefault() {
        val page = LivePagedSubmissions(emptyList(), page = 1, totalPages = 1, total = 1)
        assertEquals(0, page.unsupportedMediaCount)
        assertEquals(1, page.copy(unsupportedMediaCount = 1).unsupportedMediaCount)
    }
}
