package com.litapp.ui

import com.litapp.data.LocalList
import com.litapp.data.StorageStats
import com.litapp.data.Work
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestoreRefreshTest {
    private fun work(id: String) = Work(
        id = id,
        coverKey = id,
        title = "Title $id",
        author = "Author",
        category = "Fiction",
        contentType = "story",
        wordCount = 100L,
        blockCount = 2L,
        chapterCount = 1L,
        revisionId = 1L,
    )

    private fun list(id: Long, name: String) = LocalList(
        id = id,
        name = name,
        position = id,
        itemCount = 1L,
        createdAt = 1L,
    )

    private fun stats() = StorageStats(1, 2, 3, 4, 5, 6, 7)

    private suspend fun healthyRefresh(previous: LocalList? = list(1, "Favorites")): BackupRestoreRefreshOutcome =
        loadBackupRestoreRefresh(
            previousSelectedList = previous,
            readWorks = { listOf(work("w1")) },
            readSaved = { listOf(work("s1")) },
            readHistory = { listOf(work("h1")) },
            readOffline = { listOf(work("o1")) },
            readLists = { listOf(list(2, "Favorites"), list(1, "Other")) },
            readListItems = { listOf(work("item-$it")) },
            readMemberWorkIds = { listOf("w1", "item-1").toSet() },
            readStorageStats = { stats() },
            reloadReadingStates = {},
        )

    @Test
    fun successfulRefreshReturnsCompleteSnapshotWithSelectedListResolvedById() = runBlocking {
        val outcome = healthyRefresh()
        assertTrue(outcome is BackupRestoreRefreshOutcome.Refreshed)
        val data = (outcome as BackupRestoreRefreshOutcome.Refreshed).data
        assertEquals(listOf("w1"), data.works.map { it.id })
        assertEquals(1L, data.selectedList?.id)
        assertEquals(listOf("item-1"), data.listItems.map { it.id })
        assertEquals(setOf("w1", "item-1"), data.localListMemberWorkIds)
        assertEquals(7L, data.storageStats.dbBytes)
    }

    @Test
    fun selectedListFallsBackToNameOnlyWhenIdIsMissing() = runBlocking {
        val outcome = loadBackupRestoreRefresh(
            previousSelectedList = list(9, "Favorites"),
            readWorks = { emptyList() },
            readSaved = { emptyList() },
            readHistory = { emptyList() },
            readOffline = { emptyList() },
            readLists = { listOf(list(2, "Favorites")) },
            readListItems = { listOf(work("item-$it")) },
            readMemberWorkIds = { emptySet() },
            readStorageStats = { stats() },
            reloadReadingStates = {},
        )
        val data = (outcome as BackupRestoreRefreshOutcome.Refreshed).data
        assertEquals(2L, data.selectedList?.id)
    }

    @Test
    fun eachFailedReadReturnsFailedAndNeverPartialData() = runBlocking {
        val failing: List<suspend () -> BackupRestoreRefreshOutcome> = listOf(
            { loadBackupRestoreRefresh(list(1, "Favorites"), { error("works") }, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptySet() }, { stats() }, {}) },
            { loadBackupRestoreRefresh(null, { emptyList() }, { error("saved") }, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptySet() }, { stats() }, {}) },
            { loadBackupRestoreRefresh(null, { emptyList() }, { emptyList() }, { error("history") }, { emptyList() }, { emptyList() }, { emptyList() }, { emptySet() }, { stats() }, {}) },
            { loadBackupRestoreRefresh(null, { emptyList() }, { emptyList() }, { emptyList() }, { error("offline") }, { emptyList() }, { emptyList() }, { emptySet() }, { stats() }, {}) },
            { loadBackupRestoreRefresh(null, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { error("lists") }, { emptyList() }, { emptySet() }, { stats() }, {}) },
            { loadBackupRestoreRefresh(list(1, "Favorites"), { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { listOf(list(1, "Favorites")) }, { error("items") }, { emptySet() }, { stats() }, {}) },
            { loadBackupRestoreRefresh(null, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { error("members") }, { stats() }, {}) },
            { loadBackupRestoreRefresh(null, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptySet() }, { error("stats") }, {}) },
            { loadBackupRestoreRefresh(null, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptyList() }, { emptySet() }, { stats() }, { error("reading states") }) },
        )
        failing.forEachIndexed { index, call ->
            assertEquals("case $index", BackupRestoreRefreshOutcome.Failed, call())
        }
    }

    @Test
    fun cancellationFromInjectReadIsRethrownNotTurnedIntoFailure() = runBlocking {
        val thrown = runCatching {
            loadBackupRestoreRefresh(
                previousSelectedList = null,
                readWorks = { throw CancellationException("cancelled") },
                readSaved = { emptyList() },
                readHistory = { emptyList() },
                readOffline = { emptyList() },
                readLists = { emptyList() },
                readListItems = { emptyList() },
                readMemberWorkIds = { emptySet() },
                readStorageStats = { stats() },
                reloadReadingStates = {},
            )
        }.exceptionOrNull()
        assertTrue(thrown is CancellationException)
    }
}
