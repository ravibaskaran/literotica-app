package com.litapp.core

import com.litapp.data.Bookmark
import com.litapp.data.Chapter

enum class ReaderTimelineKind(val spokenName: String) {
    Chapter("Chapter"),
    Bookmark("Bookmark"),
    Progress("Current position"),
}

/**
 * One accessible timeline row. [loaded] is false when the anchor points at a
 * page that is not part of the loaded copy; such rows are never treated as read.
 */
data class ReaderTimelineItem(
    val id: String,
    val kind: ReaderTimelineKind,
    val anchorOrdinal: Long,
    val anchorUtf16Offset: Long,
    val revisionId: Long,
    val loaded: Boolean,
    val label: String,
    val title: String? = null,
    val chapterIndex: Long? = null,
    val bookmarkId: Long? = null,
)

/** Timeline model for one work revision. Unknown totals stay null instead of being guessed. */
data class ReaderTimeline(
    val workId: String,
    val revisionId: Long,
    val items: List<ReaderTimelineItem>,
    /** Null when the chapter total is unknown; never inferred from a partial copy. */
    val totalChapters: Int?,
    /** Null when the block total is unknown; never inferred from loaded blocks. */
    val totalBlocks: Long?,
    val loadedBlocks: Long,
    val pagesLoaded: Int,
    /** Null when the page total is unknown. */
    val totalPages: Int?,
    val partialCoverage: Boolean,
    /** 0..100 only for a complete copy with a known positive total; otherwise null. */
    val percent: Int?,
    val currentOrdinal: Long?,
    val currentOffset: Long,
)

data class TimelineJumpTarget(
    val workId: String,
    val revisionId: Long,
    val ordinal: Long,
    val utf16Offset: Long,
    val itemId: String,
    val label: String,
)

/**
 * Preview state before a timeline jump: selecting an item proposes [target];
 * [canConfirm] is true only when a valid target for [selectionId] exists.
 */
data class TimelineJumpPreview(
    val selectionId: String? = null,
    val target: TimelineJumpTarget? = null,
    val message: String? = null,
) {
    val canConfirm: Boolean get() = target != null && selectionId == target.itemId
}

internal fun timelinePartialIncomplete(partial: Boolean, pagesLoaded: Int, pagesTotal: Int): Boolean =
    partial && (pagesTotal <= 0 || pagesLoaded < pagesTotal)

/**
 * Builds chapter, bookmark and progress timeline rows with accessible labels.
 * Missing pages in a partial or long work are marked unavailable, never read.
 */
internal fun buildReaderTimeline(
    workId: String,
    revisionId: Long,
    chapters: List<Chapter>,
    loadedBlocks: Long,
    bookmarks: List<Bookmark> = emptyList(),
    currentOrdinal: Long? = null,
    currentOffset: Long = 0L,
    totalBlocks: Long? = null,
    totalChapters: Int? = null,
    partial: Boolean = false,
    pagesLoaded: Int = 0,
    pagesTotal: Int = 0,
): ReaderTimeline {
    val safeLoadedBlocks = loadedBlocks.coerceAtLeast(0L)
    val safePagesLoaded = pagesLoaded.coerceAtLeast(0)
    val safePagesTotal = pagesTotal.coerceAtLeast(0)
    val partialIncomplete = timelinePartialIncomplete(partial, safePagesLoaded, safePagesTotal)
    val knownTotalBlocks = totalBlocks?.takeIf { it > 0L }
    val completeCoverage = !partialIncomplete &&
        knownTotalBlocks != null &&
        safeLoadedBlocks >= knownTotalBlocks
    val knownTotalPages = safePagesTotal.takeIf { it > 0 }
    val knownTotalChapters = totalChapters?.takeIf { it > 0 }
        ?: if (completeCoverage && chapters.isNotEmpty()) chapters.size else null
    val safeCurrent = currentOrdinal?.takeIf { it >= 0L }
    val safeOffset = currentOffset.coerceAtLeast(0L)
    val percent = if (completeCoverage && safeCurrent != null && knownTotalBlocks != null) {
        ((safeCurrent * 100L) / knownTotalBlocks).toInt().coerceIn(0, 100)
    } else {
        null
    }

    val chapterItems = chapters
        .filter { it.firstOrdinal >= 0L && it.blockCount >= 0L }
        .sortedWith(compareBy<Chapter> { it.firstOrdinal }.thenBy { it.index })
        .map { chapter ->
            val loaded = chapter.firstOrdinal < safeLoadedBlocks
            ReaderTimelineItem(
                id = "chapter:${chapter.index}",
                kind = ReaderTimelineKind.Chapter,
                anchorOrdinal = chapter.firstOrdinal,
                anchorUtf16Offset = 0L,
                revisionId = revisionId,
                loaded = loaded,
                label = timelineChapterLabel(chapter, safeCurrent, loaded),
                title = chapter.title,
                chapterIndex = chapter.index,
            )
        }

    val bookmarkItems = bookmarks
        .filter { it.anchor.ordinal >= 0L && it.anchor.utf16Offset >= 0L }
        .sortedWith(compareBy<Bookmark> { it.anchor.ordinal }.thenBy { it.id })
        .map { bookmark ->
            val sameRevision = bookmark.anchor.revisionId == revisionId
            val loaded = sameRevision &&
                bookmark.anchor.ordinal < safeLoadedBlocks &&
                bookmark.anchor.utf16Offset >= 0L
            ReaderTimelineItem(
                id = "bookmark:${bookmark.id}",
                kind = ReaderTimelineKind.Bookmark,
                anchorOrdinal = bookmark.anchor.ordinal,
                anchorUtf16Offset = bookmark.anchor.utf16Offset,
                revisionId = bookmark.anchor.revisionId,
                loaded = loaded,
                label = timelineBookmarkLabel(bookmark, revisionId, loaded),
                title = bookmark.note?.trim()?.takeIf { it.isNotEmpty() } ?: bookmark.snippet,
                chapterIndex = bookmark.chapterIndex,
                bookmarkId = bookmark.id,
            )
        }

    val progressItems = if (safeCurrent != null) {
        val loaded = safeCurrent < safeLoadedBlocks
        listOf(
            ReaderTimelineItem(
                id = "progress",
                kind = ReaderTimelineKind.Progress,
                anchorOrdinal = safeCurrent,
                anchorUtf16Offset = safeOffset,
                revisionId = revisionId,
                loaded = loaded,
                label = timelineProgressLabel(chapters, safeCurrent, loaded, percent),
                title = "Current position",
            ),
        )
    } else {
        emptyList()
    }

    val items = (chapterItems + bookmarkItems + progressItems).sortedWith(
        compareBy<ReaderTimelineItem> { it.anchorOrdinal }
            .thenBy { it.kind.ordinal }
            .thenBy { it.id },
    )

    return ReaderTimeline(
        workId = workId,
        revisionId = revisionId,
        items = items,
        totalChapters = knownTotalChapters,
        totalBlocks = knownTotalBlocks,
        loadedBlocks = safeLoadedBlocks,
        pagesLoaded = safePagesLoaded,
        totalPages = knownTotalPages,
        partialCoverage = partialIncomplete ||
            (knownTotalBlocks != null && safeLoadedBlocks < knownTotalBlocks),
        percent = percent,
        currentOrdinal = safeCurrent,
        currentOffset = safeOffset,
    )
}

private fun timelineChapterLabel(
    chapter: Chapter,
    currentOrdinal: Long?,
    loaded: Boolean,
): String {
    val title = chapter.title.trim().ifEmpty { "Untitled" }
    val base = "Chapter ${chapter.index + 1}, $title, starts at paragraph ${chapter.firstOrdinal + 1}"
    val status = when {
        !loaded -> "not loaded yet"
        currentOrdinal == null -> "unread"
        chapter.blockCount > 0L && currentOrdinal >= chapter.firstOrdinal + chapter.blockCount -> "finished"
        currentOrdinal >= chapter.firstOrdinal -> "current chapter"
        else -> "unread"
    }
    return "$base, $status"
}

private fun timelineBookmarkLabel(
    bookmark: Bookmark,
    revisionId: Long,
    loaded: Boolean,
): String {
    val chapter = bookmark.chapterTitle.trim().ifEmpty { "Chapter ${bookmark.chapterIndex + 1}" }
    val note = bookmark.note?.trim()?.takeIf { it.isNotEmpty() }
    val base = buildString {
        append("Bookmark in ")
        append(chapter)
        append(", paragraph ")
        append(bookmark.anchor.ordinal + 1)
        if (note != null) {
            append(", note: ")
            append(note)
        }
    }
    val limit = when {
        bookmark.anchor.revisionId != revisionId -> ", from an earlier copy"
        !loaded -> ", not loaded yet"
        else -> ""
    }
    return base + limit
}

private fun timelineProgressLabel(
    chapters: List<Chapter>,
    currentOrdinal: Long,
    loaded: Boolean,
    percent: Int?,
): String {
    val chapter = chapters
        .filter { it.firstOrdinal >= 0L && it.blockCount > 0L }
        .sortedBy { it.firstOrdinal }
        .lastOrNull { currentOrdinal >= it.firstOrdinal && currentOrdinal < it.firstOrdinal + it.blockCount }
    return buildString {
        append("Current position, paragraph ")
        append(currentOrdinal + 1)
        if (chapter != null) {
            val title = chapter.title.trim().ifEmpty { "Chapter ${chapter.index + 1}" }
            append(", ")
            append(title)
        }
        if (percent != null) {
            append(", ")
            append(percent)
            append(" percent read")
        }
        if (!loaded) append(", not loaded yet")
    }
}

/** Proposes a jump target for [selectionId] without moving the reader until confirmed (RC-02 return). */
internal fun previewTimelineJump(
    workId: String,
    revisionId: Long,
    items: List<ReaderTimelineItem>,
    selectionId: String,
): TimelineJumpPreview {
    val item = items.firstOrNull { it.id == selectionId }
        ?: return TimelineJumpPreview(
            selectionId = selectionId,
            message = "That timeline item is no longer available.",
        )
    if (item.revisionId != revisionId) {
        return TimelineJumpPreview(
            selectionId = selectionId,
            message = "That timeline item is from an earlier copy.",
        )
    }
    if (!item.loaded || item.anchorOrdinal < 0L || item.anchorUtf16Offset < 0L) {
        return TimelineJumpPreview(
            selectionId = selectionId,
            message = "That passage isn't loaded yet.",
        )
    }
    return TimelineJumpPreview(
        selectionId = selectionId,
        target = TimelineJumpTarget(
            workId = workId,
            revisionId = revisionId,
            ordinal = item.anchorOrdinal,
            utf16Offset = item.anchorUtf16Offset,
            itemId = item.id,
            label = item.label,
        ),
    )
}

/** Returns the jump target only once a valid preview selection is confirmed. */
internal fun confirmTimelineJump(preview: TimelineJumpPreview): TimelineJumpTarget? =
    preview.target?.takeIf { preview.canConfirm }
