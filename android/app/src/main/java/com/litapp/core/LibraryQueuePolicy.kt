package com.litapp.core

import com.litapp.data.ReadingQueueItem
import com.litapp.data.ReadingStatus
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia

enum class LibraryShelfKind(val title: String) {
    Resume("Resume"),
    UpNext("Up next"),
    InProgress("In progress"),
    SavedNotStarted("Saved, not started"),
    Completed("Completed"),
}

data class LibraryShelfItem(
    val workId: String,
    val title: String,
    val author: String,
    val status: ReadingStatus,
    val savedOffline: Boolean = false,
    val queuePosition: Long? = null,
    val resume: ReadingResumeEntry? = null,
) {
    val queued: Boolean get() = queuePosition != null
}

data class LibraryShelfSection(
    val kind: LibraryShelfKind,
    val items: List<LibraryShelfItem>,
    val emptyMessage: String?,
) {
    val title: String get() = kind.title
}

data class LibraryQueueMutation(
    val items: List<ReadingQueueItem>,
    val changed: Boolean,
)

internal const val LIBRARY_RESUME_EMPTY = "Nothing to resume yet. Open a story to save your place."
internal const val LIBRARY_UP_NEXT_EMPTY = "Nothing queued yet. Add from Details or Reader."
internal const val LIBRARY_IN_PROGRESS_EMPTY = "No stories in progress."
internal const val LIBRARY_SAVED_NOT_STARTED_EMPTY = "No saved stories waiting to start."
internal const val LIBRARY_COMPLETED_EMPTY = "No completed stories yet."

private fun isDeferredContentType(contentType: String): Boolean =
    contentType.equals("audio", ignoreCase = true) || contentType.equals("poetry", ignoreCase = true)

private fun isDeferredWork(work: Work?, queueItem: ReadingQueueItem?): Boolean =
    work?.isDeferredMedia() == true ||
        (queueItem != null && isDeferredContentType(queueItem.contentType))

private fun normalizeQueuePositions(items: List<ReadingQueueItem>): List<ReadingQueueItem> =
    items.mapIndexed { index, item ->
        val position = (index + 1).toLong()
        if (item.position == position) item else item.copy(position = position)
    }

/** Canonical persistent queue order: position, then addedAt, then workId; unique by workId. */
internal fun canonicalQueueItems(queue: List<ReadingQueueItem>): List<ReadingQueueItem> =
    normalizeQueuePositions(
        queue
            .filter { it.workId.isNotBlank() }
            .distinctBy { it.workId }
            .sortedWith(
                compareBy<ReadingQueueItem> { it.position }
                    .thenBy { it.addedAt }
                    .thenBy { it.workId },
            ),
    )

/**
 * Library shelves after the downloads-first section. Returns Resume, Up next,
 * In progress, Saved, not started and Completed in that fixed order, each with
 * an honest empty message. Every work appears at most once across shelves.
 * Downloads and website lists are never represented or modified here.
 */
internal fun buildLibraryShelfSections(
    works: List<Work> = emptyList(),
    saved: List<Work> = emptyList(),
    offline: List<Work> = emptyList(),
    history: List<Work> = emptyList(),
    queue: List<ReadingQueueItem> = emptyList(),
    resumeEntries: List<ReadingResumeEntry> = emptyList(),
    statusForWorkId: (String) -> ReadingStatus = { ReadingStatus.Unread },
): List<LibraryShelfSection> {
    val offlineIds = offline.mapTo(LinkedHashSet()) { it.id }
    val historyOrder = LinkedHashMap<String, Int>()
    history.forEach { work ->
        if (work.id.isNotBlank() && work.id !in historyOrder) historyOrder[work.id] = historyOrder.size
    }
    val savedOrder = LinkedHashMap<String, Int>()
    (saved + offline).forEach { work ->
        if (work.id.isNotBlank() && work.id !in savedOrder) savedOrder[work.id] = savedOrder.size
    }
    val orderedQueue = canonicalQueueItems(queue)
    val queueById = LinkedHashMap<String, ReadingQueueItem>()
    orderedQueue.forEach { item -> if (item.workId !in queueById) queueById[item.workId] = item }
    val allWorksById = LinkedHashMap<String, Work>()
    (works + saved + offline + history).forEach { work ->
        if (work.id.isNotBlank() && work.id !in allWorksById) allWorksById[work.id] = work
    }
    orderedQueue.forEach { item ->
        if (item.workId !in allWorksById) {
            allWorksById[item.workId] = Work(
                id = item.workId,
                coverKey = item.workId,
                title = item.title,
                author = item.author,
                category = item.category,
                contentType = item.contentType,
                wordCount = 0L,
                blockCount = 0L,
                chapterCount = 1L,
                revisionId = 0L,
            )
        }
    }

    val used = LinkedHashSet<String>()
    fun shelfItem(
        workId: String,
        title: String,
        author: String,
        status: ReadingStatus,
        queuePosition: Long? = null,
        resume: ReadingResumeEntry? = null,
    ) = LibraryShelfItem(
        workId = workId,
        title = title,
        author = author,
        status = status,
        savedOffline = workId in offlineIds,
        queuePosition = queuePosition,
        resume = resume,
    )

    val resumeItems = mutableListOf<LibraryShelfItem>()
    val resumeEntry = resumeEntries.firstOrNull { entry ->
        entry.resumable &&
            entry.workId.isNotBlank() &&
            entry.workId !in used &&
            !isDeferredWork(allWorksById[entry.workId], queueById[entry.workId])
    }
    if (resumeEntry != null) {
        val work = allWorksById[resumeEntry.workId]
        resumeItems += LibraryShelfItem(
            workId = resumeEntry.workId,
            title = resumeEntry.title.ifBlank { work?.title ?: resumeEntry.workId },
            author = resumeEntry.author.ifBlank { work?.author.orEmpty() },
            status = resumeEntry.status,
            savedOffline = resumeEntry.workId in offlineIds,
            queuePosition = queueById[resumeEntry.workId]?.position,
            resume = resumeEntry,
        )
        used += resumeEntry.workId
    }

    val upNextItems = mutableListOf<LibraryShelfItem>()
    orderedQueue.forEach { item ->
        if (item.workId in used) return@forEach
        val work = allWorksById[item.workId]
        if (isDeferredWork(work, item)) return@forEach
        val status = statusForWorkId(item.workId)
        if (status == ReadingStatus.Completed) return@forEach
        upNextItems += LibraryShelfItem(
            workId = item.workId,
            title = work?.title?.takeIf { it.isNotBlank() } ?: item.title,
            author = work?.author?.takeIf { it.isNotBlank() } ?: item.author,
            status = status,
            savedOffline = item.workId in offlineIds,
            queuePosition = item.position,
        )
        used += item.workId
    }

    val inProgressItems = allWorksById.keys.asSequence()
        .filter { it !in used && !isDeferredWork(allWorksById[it], queueById[it]) }
        .filter { statusForWorkId(it) == ReadingStatus.InProgress }
        .sortedWith(
            compareBy<String> { historyOrder[it] ?: Int.MAX_VALUE }
                .thenBy { allWorksById[it]?.title.orEmpty().lowercase() }
                .thenBy { it },
        )
        .map { workId ->
            val work = allWorksById[workId]
            used += workId
            shelfItem(
                workId = workId,
                title = work?.title.orEmpty(),
                author = work?.author.orEmpty(),
                status = ReadingStatus.InProgress,
                queuePosition = queueById[workId]?.position,
            )
        }
        .toList()

    val savedNotStartedItems = allWorksById.keys.asSequence()
        .filter { it !in used && !isDeferredWork(allWorksById[it], queueById[it]) }
        .filter { it in savedOrder && statusForWorkId(it) == ReadingStatus.Unread }
        .sortedWith(
            compareBy<String> { savedOrder[it] ?: Int.MAX_VALUE }
                .thenBy { allWorksById[it]?.title.orEmpty().lowercase() }
                .thenBy { it },
        )
        .map { workId ->
            val work = allWorksById[workId]
            used += workId
            shelfItem(
                workId = workId,
                title = work?.title.orEmpty(),
                author = work?.author.orEmpty(),
                status = ReadingStatus.Unread,
                queuePosition = queueById[workId]?.position,
            )
        }
        .toList()

    val completedItems = allWorksById.keys.asSequence()
        .filter { it !in used && !isDeferredWork(allWorksById[it], queueById[it]) }
        .filter { statusForWorkId(it) == ReadingStatus.Completed }
        .sortedWith(
            compareBy<String> { historyOrder[it] ?: Int.MAX_VALUE }
                .thenBy { allWorksById[it]?.title.orEmpty().lowercase() }
                .thenBy { it },
        )
        .map { workId ->
            val work = allWorksById[workId]
            used += workId
            shelfItem(
                workId = workId,
                title = work?.title.orEmpty(),
                author = work?.author.orEmpty(),
                status = ReadingStatus.Completed,
                queuePosition = queueById[workId]?.position,
            )
        }
        .toList()

    fun section(
        kind: LibraryShelfKind,
        items: List<LibraryShelfItem>,
        emptyMessage: String,
    ) = LibraryShelfSection(
        kind = kind,
        items = items,
        emptyMessage = if (items.isEmpty()) emptyMessage else null,
    )

    return listOf(
        section(LibraryShelfKind.Resume, resumeItems, LIBRARY_RESUME_EMPTY),
        section(LibraryShelfKind.UpNext, upNextItems, LIBRARY_UP_NEXT_EMPTY),
        section(LibraryShelfKind.InProgress, inProgressItems, LIBRARY_IN_PROGRESS_EMPTY),
        section(LibraryShelfKind.SavedNotStarted, savedNotStartedItems, LIBRARY_SAVED_NOT_STARTED_EMPTY),
        section(LibraryShelfKind.Completed, completedItems, LIBRARY_COMPLETED_EMPTY),
    )
}

/**
 * Moves one queue item by direction (-1 up, +1 down) and renumbers positions
 * persistently in memory. Other works, downloads and website lists are untouched.
 */
internal fun moveQueueItem(
    queue: List<ReadingQueueItem>,
    workId: String,
    direction: Int,
): LibraryQueueMutation {
    val canonical = canonicalQueueItems(queue)
    if (direction != -1 && direction != 1) {
        return LibraryQueueMutation(canonical, changed = canonical != queue)
    }
    val index = canonical.indexOfFirst { it.workId == workId }
    if (index < 0) return LibraryQueueMutation(canonical, changed = canonical != queue)
    val target = index + direction
    if (target !in canonical.indices) {
        return LibraryQueueMutation(canonical, changed = canonical != queue)
    }
    val reordered = canonical.toMutableList()
    val moved = reordered.removeAt(index)
    reordered.add(target, moved)
    val normalized = normalizeQueuePositions(reordered)
    return LibraryQueueMutation(normalized, changed = normalized != queue)
}

/** Removes one queue item and renumbers positions persistently; absent id is a no-op. */
internal fun removeQueueItem(
    queue: List<ReadingQueueItem>,
    workId: String,
): LibraryQueueMutation {
    val canonical = canonicalQueueItems(queue)
    val remaining = normalizeQueuePositions(canonical.filterNot { it.workId == workId })
    return LibraryQueueMutation(remaining, changed = remaining != queue)
}
