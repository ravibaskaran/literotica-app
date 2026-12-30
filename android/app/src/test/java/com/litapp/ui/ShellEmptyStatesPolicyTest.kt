package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellEmptyStatesPolicyTest {

    @Test
    fun historyDistinguishesNoHistoryFromFilteredNoMatches() {
        assertEquals(
            HistoryViewState.NoHistory,
            historyViewState(totalHistoryCount = 0, visibleHistoryCount = 0, matchCount = 0),
        )
        assertEquals(
            HistoryViewState.DeferredOnly,
            historyViewState(totalHistoryCount = 2, visibleHistoryCount = 0, matchCount = 0),
        )
        assertEquals(
            HistoryViewState.NoMatches,
            historyViewState(totalHistoryCount = 3, visibleHistoryCount = 3, matchCount = 0),
        )
        assertEquals(
            HistoryViewState.Results,
            historyViewState(totalHistoryCount = 3, visibleHistoryCount = 3, matchCount = 2),
        )
        assertEquals(
            HistoryViewState.Results,
            historyViewState(totalHistoryCount = 3, visibleHistoryCount = 3, matchCount = 3),
        )
        assertTrue(HistoryViewState.NoHistory != HistoryViewState.NoMatches)
    }

    @Test
    fun offlineLibraryDistinguishesNoDownloadsFromDeferredOnly() {
        assertEquals(OfflineLibraryViewState.Empty, offlineLibraryViewState(totalOfflineCount = 0, visibleCount = 0))
        assertEquals(
            OfflineLibraryViewState.DeferredOnly,
            offlineLibraryViewState(totalOfflineCount = 2, visibleCount = 0),
        )
        assertEquals(OfflineLibraryViewState.Results, offlineLibraryViewState(totalOfflineCount = 2, visibleCount = 1))
    }

    @Test
    fun deviceListsDistinguishLoadingFailureAndEmptyKinds() {
        assertNull(
            deviceListsPlaceholder(
                listCount = 0,
                hasSelectedList = false,
                selectedItemsTotal = 0,
                selectedItemsVisible = 0,
                loading = true,
                loadFailed = false,
            ),
        )
        assertNull(
            deviceListsPlaceholder(
                listCount = 0,
                hasSelectedList = false,
                selectedItemsTotal = 0,
                selectedItemsVisible = 0,
                loading = false,
                loadFailed = true,
            ),
        )
        assertNull(
            deviceListsPlaceholder(
                listCount = 2,
                hasSelectedList = false,
                selectedItemsTotal = 0,
                selectedItemsVisible = 0,
                loading = false,
                loadFailed = false,
            ),
        )
        assertNull(
            deviceListsPlaceholder(
                listCount = 2,
                hasSelectedList = true,
                selectedItemsTotal = 2,
                selectedItemsVisible = 1,
                loading = false,
                loadFailed = false,
            ),
        )
        assertEquals(
            DeviceListsPlaceholder.NoLists,
            deviceListsPlaceholder(
                listCount = 0,
                hasSelectedList = false,
                selectedItemsTotal = 0,
                selectedItemsVisible = 0,
                loading = false,
                loadFailed = false,
            ),
        )
        assertEquals(
            DeviceListsPlaceholder.EmptySelectedList,
            deviceListsPlaceholder(
                listCount = 2,
                hasSelectedList = true,
                selectedItemsTotal = 0,
                selectedItemsVisible = 0,
                loading = false,
                loadFailed = false,
            ),
        )
        assertEquals(
            DeviceListsPlaceholder.SelectedListNoStories,
            deviceListsPlaceholder(
                listCount = 2,
                hasSelectedList = true,
                selectedItemsTotal = 2,
                selectedItemsVisible = 0,
                loading = false,
                loadFailed = false,
            ),
        )
    }
}
