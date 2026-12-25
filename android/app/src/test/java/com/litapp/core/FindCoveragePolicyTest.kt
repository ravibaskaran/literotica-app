package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FindCoveragePolicyTest {
    @Test
    fun partialPagesOnlyEverSearchLoadedPages() {
        assertEquals(
            FindCoverageMode.LoadedPagesOnly,
            findCoverageMode(loadedPages = 2, totalPages = 6, offlineComplete = true, wholeStoryPermitted = true),
        )
        assertEquals(
            "Searching loaded pages only (2 of 6 loaded)",
            findCoverageMessage(FindCoverageMode.LoadedPagesOnly, loadedPages = 2, totalPages = 6),
        )
    }

    @Test
    fun completeOfflineCopyIsReportedOnlyWithKnownCompleteCoverage() {
        assertEquals(
            FindCoverageMode.CompleteOfflineCopy,
            findCoverageMode(loadedPages = 6, totalPages = 6, offlineComplete = true),
        )
        assertEquals(
            "Searching complete offline copy",
            findCoverageMessage(FindCoverageMode.CompleteOfflineCopy, loadedPages = 6, totalPages = 6),
        )
    }

    @Test
    fun wholeStoryRequiresCompleteCoverageAndExplicitPermission() {
        assertEquals(
            FindCoverageMode.WholeStory,
            findCoverageMode(loadedPages = 6, totalPages = 6, offlineComplete = false, wholeStoryPermitted = true),
        )
        assertEquals(
            FindCoverageMode.WholeStory,
            findCoverageMode(loadedPages = 6, totalPages = 6, offlineComplete = true, wholeStoryPermitted = true),
        )
        assertEquals(
            "Searching whole story",
            findCoverageMessage(FindCoverageMode.WholeStory, loadedPages = 6, totalPages = 6),
        )
    }

    @Test
    fun completePagesWithoutOfflineFlagOrPermissionStayLoadedOnly() {
        assertEquals(
            FindCoverageMode.LoadedPagesOnly,
            findCoverageMode(loadedPages = 6, totalPages = 6, offlineComplete = false),
        )
        assertEquals(
            "Searching loaded pages only (6 of 6 loaded)",
            findCoverageMessage(FindCoverageMode.LoadedPagesOnly, loadedPages = 6, totalPages = 6),
        )
    }

    @Test
    fun unknownOrNonPositiveTotalsStayUnknownAndNeverClaimWholeStory() {
        assertEquals(
            FindCoverageMode.LoadedPagesOnly,
            findCoverageMode(loadedPages = 3, totalPages = 0, offlineComplete = true, wholeStoryPermitted = true),
        )
        assertEquals(
            "Searching loaded pages only (3 loaded)",
            findCoverageMessage(FindCoverageMode.LoadedPagesOnly, loadedPages = 3, totalPages = 0),
        )
        assertEquals(
            "Searching loaded pages only",
            findCoverageMessage(FindCoverageMode.LoadedPagesOnly, loadedPages = 0, totalPages = -1),
        )
        assertEquals(
            FindCoverageMode.LoadedPagesOnly,
            findCoverageMode(loadedPages = -2, totalPages = 4, offlineComplete = true, wholeStoryPermitted = true),
        )
        assertEquals(
            "Searching loaded pages only (0 of 4 loaded)",
            findCoverageMessage(FindCoverageMode.LoadedPagesOnly, loadedPages = -2, totalPages = 4),
        )
    }

    @Test
    fun messageNeverClaimsWholeStoryFromPartialInputs() {
        assertEquals(
            "Searching loaded pages only (2 of 6 loaded)",
            findCoverageMessage(FindCoverageMode.WholeStory, loadedPages = 2, totalPages = 6),
        )
        assertEquals(
            "Searching loaded pages only (2 of 6 loaded)",
            findCoverageMessage(FindCoverageMode.CompleteOfflineCopy, loadedPages = 2, totalPages = 6),
        )
        assertEquals(
            "Searching loaded pages only (3 loaded)",
            findCoverageMessage(FindCoverageMode.WholeStory, loadedPages = 3, totalPages = 0),
        )
    }

    @Test
    fun searchingNeverShiftsTheReadingAnchor() {
        assertEquals(
            listOf("LoadedPagesOnly", "CompleteOfflineCopy", "WholeStory"),
            FindCoverageMode.entries.map { it.name },
        )
        FindCoverageMode.entries.forEach { mode ->
            assertFalse(findSearchShiftsReadingAnchor(mode))
        }
    }
}
