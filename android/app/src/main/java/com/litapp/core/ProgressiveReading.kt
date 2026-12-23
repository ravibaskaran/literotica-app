package com.litapp.core

import com.litapp.data.Block

/**
 * A bounded page request keyed by work, revision version and page. The Rust
 * revision row is the stored session for the same triple (chapter.idx is the
 * page number minus one).
 */
data class PartialPageSession(
    val workId: String,
    val revisionId: Long,
    val page: Int,
    val pagesTotal: Int,
)

internal fun partialPageSession(
    workId: String,
    revisionId: Long,
    page: Int,
    pagesTotal: Int,
): PartialPageSession? =
    if (workId.isNotBlank() &&
        revisionId > 0L &&
        pagesTotal in 1..LiteroticaApiClient.MAX_STORY_PAGES &&
        page in 1..pagesTotal
    ) {
        PartialPageSession(workId, revisionId, page, pagesTotal)
    } else {
        null
    }

/** True while a page-based revision still has unloaded pages. */
internal fun isPartialPageRevision(partial: Boolean, pagesDone: Int, pagesTotal: Int): Boolean =
    partial && pagesTotal > 0 && pagesDone < pagesTotal

/** Next contiguous page to fetch, or null when complete or invalid. */
internal fun nextPageToFetch(pagesDone: Int, pagesTotal: Int): Int? =
    if (pagesTotal in 1..LiteroticaApiClient.MAX_STORY_PAGES &&
        pagesDone >= 0 &&
        pagesDone < pagesTotal
    ) {
        pagesDone + 1
    } else {
        null
    }

/**
 * Validates one fetched story page against the current partial revision.
 * Returns null when appendable, otherwise a short user-safe reason.
 */
internal fun canAppendStoryPage(
    revisionId: Long,
    currentRevisionId: Long,
    isPartial: Boolean,
    isDownloaded: Boolean,
    expectedPage: Int,
    pagesTotal: Int,
    responsePage: Int,
    responsePagesCount: Int,
    responseParagraphs: List<String>,
): String? {
    if (revisionId <= 0L || revisionId != currentRevisionId) {
        return "Story revision changed. Reload the story."
    }
    if (!isPartial) return "Story revision is already complete."
    if (isDownloaded) return "Saved copy cannot be changed by progressive reading."
    if (pagesTotal !in 1..LiteroticaApiClient.MAX_STORY_PAGES) {
        return "Story page count is missing or unsupported."
    }
    if (expectedPage !in 1..pagesTotal) return "Story page is beyond the page count."
    if (responsePage != expectedPage) return "Story page response did not match the requested page."
    if (responsePagesCount != pagesTotal) return "Story page count changed between pages."
    if (responseParagraphs.isEmpty()) return "Story page $expectedPage is empty."
    if (responseParagraphs.any { it.isBlank() }) {
        return "Story page $expectedPage contains an empty paragraph."
    }
    return null
}

/** Appends newly loaded blocks in ordinal order without replacing existing blocks. */
internal fun mergeAppendedBlocks(existing: List<Block>, appended: List<Block>): List<Block> {
    if (appended.isEmpty()) return existing
    val byOrdinal = LinkedHashMap<Long, Block>(existing.size + appended.size)
    existing.forEach { byOrdinal[it.ordinal] = it }
    appended.forEach { block ->
        if (block.ordinal !in byOrdinal) byOrdinal[block.ordinal] = block
    }
    return byOrdinal.values.sortedBy { it.ordinal }
}
