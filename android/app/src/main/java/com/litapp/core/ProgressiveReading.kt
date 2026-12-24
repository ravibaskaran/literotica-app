package com.litapp.core

import com.litapp.data.Block
import com.litapp.data.Chapter
import com.litapp.data.ReaderManifest
import com.litapp.data.Work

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

/** Honest alias for a manifest whose revision still has unloaded pages. */
internal fun isPartialIncomplete(partial: Boolean, pagesDone: Int, pagesTotal: Int): Boolean =
    isPartialPageRevision(partial, pagesDone, pagesTotal)

internal fun isPartialIncomplete(manifest: ReaderManifest): Boolean =
    isPartialIncomplete(manifest.partial, manifest.pagesDone, manifest.pagesTotal)

internal fun isPartialIncomplete(work: Work): Boolean =
    isPartialIncomplete(work.partial, work.pagesDone, work.pagesTotal)

/**
 * Shared completion rule: reaching the final block of a complete revision
 * counts as reaching the end; partial sessions never auto-complete.
 */
internal fun shouldMarkReachedEnd(
    partial: Boolean,
    pagesDone: Int,
    pagesTotal: Int,
    blockCount: Long,
    visibleOrdinal: Long?,
): Boolean =
    blockCount > 0L &&
        !isPartialPageRevision(partial, pagesDone, pagesTotal) &&
        visibleOrdinal != null &&
        visibleOrdinal == blockCount - 1

/** True when a page response no longer belongs to the active reader fetch. */
internal fun isStaleReaderPageResponse(
    generation: Long,
    currentGeneration: Long,
    workId: String,
    currentWorkId: String?,
    revisionId: Long,
    currentRevisionId: Long?,
): Boolean = generation != currentGeneration ||
    currentWorkId != workId ||
    currentRevisionId != revisionId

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
 * [responseReturnedPosition] is the authoritative returned page position when
 * the response supplies one; null is allowed for ordinary reading of a work
 * whose response carries no position, while downloads fail closed separately.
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
    responseReturnedPosition: Int? = null,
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
    if (responseReturnedPosition != null && responseReturnedPosition != expectedPage) {
        return "Story page position did not match the requested page."
    }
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

/** Inline state for a partial reading session; never contains prose. */
data class ReaderFetchStatus(
    val workId: String,
    val revisionId: Long,
    val pagesLoaded: Int,
    val pagesTotal: Int,
    val loading: Boolean = false,
    val loadingPage: Int? = null,
    val targetPage: Int? = null,
    val failedPage: Int? = null,
    val error: String? = null,
    val challengeUrl: String? = null,
    val offline: Boolean = false,
)

data class ReaderStart(
    val ordinal: Long?,
    val offset: Long,
    val message: String?,
)

/**
 * Resolves the visible start position, keeping the existing locate messages
 * and falling back explicitly when an anchor revision/ordinal is stale or
 * points past the loaded pages of a partial session.
 */
internal fun resolveReaderStart(
    startOrdinal: Long?,
    startOffset: Long,
    storedAnchorOrdinal: Long?,
    storedAnchorRevisionId: Long?,
    locatedResolution: String?,
    locatedOrdinal: Long?,
    locatedOffset: Long?,
    currentRevisionId: Long,
    blockCount: Long,
    isPartial: Boolean,
): ReaderStart {
    if (blockCount <= 0L) {
        return ReaderStart(
            null,
            0L,
            if (startOrdinal != null) "That passage isn't loaded yet." else null,
        )
    }
    if (startOrdinal != null) {
        if (startOrdinal in 0 until blockCount) {
            return ReaderStart(startOrdinal, startOffset.coerceAtLeast(0L), null)
        }
        val message = if (isPartial && startOrdinal >= blockCount) {
            "That passage is on a page that isn't loaded yet. Started at the first loaded paragraph."
        } else {
            "That passage is no longer in this copy. Started at the first paragraph."
        }
        return ReaderStart(0L, 0L, message)
    }
    if (locatedOrdinal == null || locatedResolution == null) {
        return ReaderStart(null, 0L, null)
    }
    if (locatedOrdinal !in 0 until blockCount) {
        return ReaderStart(
            0L,
            0L,
            "Your saved position is no longer in this copy. Started at the first paragraph.",
        )
    }
    val offset = (locatedOffset ?: 0L).coerceAtLeast(0L)
    return when (locatedResolution) {
        "exact" -> ReaderStart(locatedOrdinal, offset, "Resumed at your saved position.")
        "moved" -> ReaderStart(locatedOrdinal, offset, "Resumed near your bookmark.")
        "clamped" -> {
            val message = when {
                isPartial && storedAnchorOrdinal != null && storedAnchorOrdinal >= blockCount ->
                    "Resumed at the last loaded paragraph. Your saved position is on a page that isn't loaded yet."
                storedAnchorRevisionId != null && storedAnchorRevisionId != currentRevisionId ->
                    "Your saved position is from an earlier copy. Resumed at the nearest loaded paragraph."
                else -> "Resumed at the end of the paragraph."
            }
            ReaderStart(locatedOrdinal, offset, message)
        }
        else -> ReaderStart(
            0L,
            0L,
            "Your saved position is no longer in this copy. Started at the first paragraph.",
        )
    }
}

/** 1-based page number for a block ordinal using the loaded chapter rows. */
internal fun pageNumberForOrdinal(chapters: List<Chapter>, ordinal: Long): Int =
    (chapters.lastOrNull { it.firstOrdinal <= ordinal }?.index ?: 0L).toInt() + 1

/** Honest footer label for a partial session: loaded/total wording, no whole-work percent. */
internal fun partialFooterLeft(currentPage: Int, pagesLoaded: Int, pagesTotal: Int): String =
    "Page $currentPage of $pagesTotal · $pagesLoaded loaded"

/** Quick Sheet page label; partial sessions never present loaded pages as the whole work. */
internal fun quickSheetPageLabel(
    currentPage: Int,
    totalPages: Int,
    pagesLoaded: Int,
    partial: Boolean,
): String {
    val maxPage = totalPages.coerceAtLeast(1)
    val safeCurrent = currentPage.coerceIn(1, maxPage)
    return if (partial) {
        "Page $safeCurrent of $maxPage · $pagesLoaded loaded"
    } else {
        "Page $safeCurrent of $maxPage"
    }
}

/**
 * Find-in-story coverage disclosure. Search runs only over loaded blocks; no
 * approved full-story search endpoint exists for partial sessions.
 */
internal fun findCoverageLabel(partial: Boolean, pagesLoaded: Int, pagesTotal: Int): String? =
    if (isPartialPageRevision(partial, pagesLoaded, pagesTotal)) {
        "Searching loaded pages only ($pagesLoaded of $pagesTotal loaded). Full-story search isn't available until all pages are loaded."
    } else {
        null
    }

/**
 * Inline footer message for a partial reading session. Loading, failure and
 * offline states never pretend the story is complete or a failed page loaded.
 */
internal fun readerFetchFooterText(state: ReaderFetchStatus?): String? {
    if (state == null) return null
    val failed = state.failedPage
    if (failed != null) {
        return if (state.offline) {
            "Offline. Loaded pages are still available. Reconnect and retry to load page $failed of ${state.pagesTotal}."
        } else {
            val detail = state.error?.trim()?.takeIf { it.isNotEmpty() } ?: "Try again."
            "Couldn't load page $failed of ${state.pagesTotal}. $detail"
        }
    }
    if (state.loading) {
        val target = state.targetPage
        return if (target != null && target > state.pagesLoaded) {
            "Loading page $target of ${state.pagesTotal}… (${state.pagesLoaded} loaded)"
        } else {
            "Loading page ${state.loadingPage ?: (state.pagesLoaded + 1)} of ${state.pagesTotal}…"
        }
    }
    return null
}
