package com.litapp.core

/**
 * The deliberate navigation actions that may record a jump origin (RC-02).
 * Ordinary scrolling is deliberately absent: it must never push history.
 */
enum class JumpKind(val label: String) {
    Contents("Contents"),
    Find("Find"),
    Bookmark("Bookmark"),
}

/**
 * One reading anchor left before a deliberate jump. Returning to it restores
 * this anchor and never creates or edits a bookmark.
 */
data class ReadingJumpEntry(
    val workId: String,
    val revisionId: Long,
    val anchorOrdinal: Long,
    val anchorUtf16Offset: Long,
    val kind: JumpKind,
    val label: String? = null,
    val createdAt: Long = 0L,
) {
    /** Same position in the same revision of the same work, regardless of why it was recorded. */
    fun sameAnchor(other: ReadingJumpEntry): Boolean =
        workId == other.workId &&
            revisionId == other.revisionId &&
            anchorOrdinal == other.anchorOrdinal &&
            anchorUtf16Offset == other.anchorUtf16Offset

    internal val hasValidAnchor: Boolean
        get() = workId.isNotBlank() &&
            revisionId >= 0L &&
            anchorOrdinal >= 0L &&
            anchorUtf16Offset >= 0L
}

/** Result of returning to the previous jump anchor; [entry] is null when nothing can unwind. */
data class ReadingJumpUnwind(
    val entry: ReadingJumpEntry?,
    val history: ReadingJumpHistory,
)

/**
 * Bounded per-work jump history, ordered newest first, holding at most
 * [MAX_ENTRIES_PER_WORK] entries for each work. Only explicit Contents, Find and
 * Bookmark jumps push here; ordinary scroll never calls [push], so reading scroll
 * cannot flood history. Consecutive pushes of the same anchor are deduplicated.
 */
data class ReadingJumpHistory(
    val entries: List<ReadingJumpEntry> = emptyList(),
) {
    val isEmpty: Boolean get() = entries.isEmpty()

    fun entriesForWork(workId: String): List<ReadingJumpEntry> =
        entries.filter { it.workId == workId }

    /** Records the anchor being left before a deliberate jump. */
    fun push(entry: ReadingJumpEntry): ReadingJumpHistory {
        if (!entry.hasValidAnchor) return this
        if (entriesForWork(entry.workId).firstOrNull()?.sameAnchor(entry) == true) return this
        val next = listOf(entry) + entries
        val counts = HashMap<String, Int>()
        val kept = ArrayList<ReadingJumpEntry>(minOf(next.size, entries.size + 1))
        for (candidate in next) {
            val count = counts[candidate.workId] ?: 0
            if (count < MAX_ENTRIES_PER_WORK) {
                kept.add(candidate)
                counts[candidate.workId] = count + 1
            }
        }
        return copy(entries = kept)
    }

    /** Newest entry overall, or newest entry for [workId] when supplied. */
    fun peek(workId: String? = null): ReadingJumpEntry? =
        if (workId == null) entries.firstOrNull() else entriesForWork(workId).firstOrNull()

    /** Removes and returns the newest entry, which Return restores without creating a bookmark. */
    fun unwind(workId: String? = null): ReadingJumpUnwind {
        val index = (if (workId == null) {
            entries.indices.firstOrNull()
        } else {
            entries.indices.firstOrNull { entries[it].workId == workId }
        }) ?: return ReadingJumpUnwind(null, this)
        val entry = entries[index]
        return ReadingJumpUnwind(entry, copy(entries = entries.filterIndexed { i, _ -> i != index }))
    }

    /** Drops entries for [workId] whose revision or anchor is invalid in the current copy. */
    fun clearInvalid(workId: String, revisionId: Long, blockCount: Long): ReadingJumpHistory {
        val filtered = entries.filter { entry ->
            entry.workId != workId ||
                (entry.hasValidAnchor &&
                    entry.revisionId == revisionId &&
                    entry.anchorOrdinal < blockCount)
        }
        return if (filtered.size == entries.size) this else copy(entries = filtered)
    }

    fun clearWork(workId: String): ReadingJumpHistory {
        val filtered = entries.filter { it.workId != workId }
        return if (filtered.size == entries.size) this else copy(entries = filtered)
    }

    companion object {
        const val MAX_ENTRIES_PER_WORK = 20
    }
}
