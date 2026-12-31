package com.litapp.ui

import com.litapp.data.LocalList
import com.litapp.data.StorageStats
import com.litapp.data.Work
import kotlinx.coroutines.CancellationException

/** All state read after a committed metadata restore, applied only as one refreshed snapshot. */
internal data class BackupRestoreRefreshData(
    val works: List<Work>,
    val saved: List<Work>,
    val history: List<Work>,
    val offline: List<Work>,
    val lists: List<LocalList>,
    val selectedList: LocalList?,
    val listItems: List<Work>,
    val localListMemberWorkIds: Set<String>,
    val storageStats: StorageStats,
)

internal sealed interface BackupRestoreRefreshOutcome {
    data class Refreshed(val data: BackupRestoreRefreshData) : BackupRestoreRefreshOutcome
    data object Failed : BackupRestoreRefreshOutcome
}

/**
 * Reads every list/collection needed after restore. Any failed read returns Failed so the
 * caller can keep the stale state cleared, warn, and retry this refresh without reapplying restore.
 */
internal suspend fun loadBackupRestoreRefresh(
    previousSelectedList: LocalList?,
    readWorks: suspend () -> List<Work>,
    readSaved: suspend () -> List<Work>,
    readHistory: suspend () -> List<Work>,
    readOffline: suspend () -> List<Work>,
    readLists: suspend () -> List<LocalList>,
    readListItems: suspend (Long) -> List<Work>,
    readMemberWorkIds: suspend (List<LocalList>) -> Set<String>,
    readStorageStats: suspend () -> StorageStats,
    reloadReadingStates: suspend () -> Unit,
): BackupRestoreRefreshOutcome = try {
    val works = readWorks()
    val saved = readSaved()
    val history = readHistory()
    val offline = readOffline()
    val lists = readLists()
    val selectedList = previousSelectedList?.let { current ->
        lists.firstOrNull { it.id == current.id } ?: lists.firstOrNull { it.name == current.name }
    }
    val listItems = selectedList?.let { readListItems(it.id) }.orEmpty()
    val memberWorkIds = readMemberWorkIds(lists)
    val storageStats = readStorageStats()
    reloadReadingStates()
    BackupRestoreRefreshOutcome.Refreshed(
        BackupRestoreRefreshData(
            works = works,
            saved = saved,
            history = history,
            offline = offline,
            lists = lists,
            selectedList = selectedList,
            listItems = listItems,
            localListMemberWorkIds = memberWorkIds,
            storageStats = storageStats,
        ),
    )
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    BackupRestoreRefreshOutcome.Failed
}
