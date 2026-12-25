package com.litapp.core

/** What Find can honestly search for the current copy of a work (FN-01). */
enum class FindCoverageMode(val label: String) {
    LoadedPagesOnly("Loaded pages only"),
    CompleteOfflineCopy("Complete offline copy"),
    WholeStory("Whole story"),
}

/**
 * Chooses Find coverage from what is actually available. Complete coverage needs
 * a known positive page total and every page loaded; whole-story mode also needs
 * explicit permission, so a partial or unverified copy can never claim it.
 */
internal fun findCoverageMode(
    loadedPages: Int,
    totalPages: Int,
    offlineComplete: Boolean,
    wholeStoryPermitted: Boolean = false,
): FindCoverageMode {
    val safeLoaded = loadedPages.coerceAtLeast(0)
    val complete = totalPages > 0 && safeLoaded >= totalPages
    return when {
        complete && wholeStoryPermitted -> FindCoverageMode.WholeStory
        complete && offlineComplete -> FindCoverageMode.CompleteOfflineCopy
        else -> FindCoverageMode.LoadedPagesOnly
    }
}

/** Honest disclosure for [mode]; never reports a partial or unverified copy as the whole story. */
internal fun findCoverageMessage(
    mode: FindCoverageMode,
    loadedPages: Int,
    totalPages: Int,
): String {
    val loaded = loadedPages.coerceAtLeast(0)
    val complete = totalPages > 0 && loaded >= totalPages
    return when {
        mode == FindCoverageMode.WholeStory && complete -> "Searching whole story"
        mode == FindCoverageMode.CompleteOfflineCopy && complete -> "Searching complete offline copy"
        totalPages > 0 -> "Searching loaded pages only ($loaded of $totalPages loaded)"
        loaded > 0 -> "Searching loaded pages only ($loaded loaded)"
        else -> "Searching loaded pages only"
    }
}

/**
 * Searching, editing the query or moving between coverage modes never moves the
 * reading anchor. Only an explicit jump, recorded through [ReadingJumpHistory], does.
 */
internal fun findSearchShiftsReadingAnchor(mode: FindCoverageMode): Boolean = when (mode) {
    FindCoverageMode.LoadedPagesOnly,
    FindCoverageMode.CompleteOfflineCopy,
    FindCoverageMode.WholeStory,
    -> false
}
