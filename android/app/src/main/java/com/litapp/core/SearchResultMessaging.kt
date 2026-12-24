package com.litapp.core

/** Per-page search counts after client-side filtering, with server totals kept intact. */
data class SearchResultCounts(
    val serverTotal: Int,
    val shownOnPage: Int,
    val unsupportedMediaOnPage: Int = 0,
    val excludedOnPage: Int = 0,
    val readHiddenOnPage: Int = 0,
    val hasPreviousPage: Boolean = false,
    val hasNextPage: Boolean = false,
) {
    val localHiddenOnPage: Int get() = excludedOnPage + readHiddenOnPage
    val hiddenOnPage: Int get() = localHiddenOnPage + unsupportedMediaOnPage
    val serverPageSize: Int get() = shownOnPage + hiddenOnPage
}

internal enum class SearchResultsState {
    Loading,
    Cancelled,
    Error,
    Challenge,
    UnsupportedConstraint,
    NotSubmitted,
    AllLocalHidden,
    AllUnsupportedMedia,
    EmptyPageWithServerTotal,
    EmptyServerResults,
    Results,
}

internal data class SearchMessage(val title: String, val body: String)

internal fun classifySearchResults(
    hasSubmitted: Boolean,
    loading: Boolean,
    cancelled: Boolean,
    failure: String?,
    challengeUrl: String?,
    unsupportedConstraint: Boolean,
    counts: SearchResultCounts,
): SearchResultsState = when {
    loading -> SearchResultsState.Loading
    cancelled -> SearchResultsState.Cancelled
    challengeUrl != null -> SearchResultsState.Challenge
    failure != null -> SearchResultsState.Error
    unsupportedConstraint -> SearchResultsState.UnsupportedConstraint
    !hasSubmitted -> SearchResultsState.NotSubmitted
    counts.shownOnPage > 0 -> SearchResultsState.Results
    counts.localHiddenOnPage > 0 -> SearchResultsState.AllLocalHidden
    counts.unsupportedMediaOnPage > 0 -> SearchResultsState.AllUnsupportedMedia
    counts.serverTotal > 0 -> SearchResultsState.EmptyPageWithServerTotal
    else -> SearchResultsState.EmptyServerResults
}

internal fun pluralize(count: Int, singular: String, plural: String = "${singular}s"): String =
    "$count ${if (count == 1) singular else plural}"

/** Server range with unsupported media and locally hidden items still counted in the page span. */
internal fun searchResultRangeText(offset: Int, counts: SearchResultCounts): String {
    if (counts.serverTotal <= 0) return pluralize(counts.shownOnPage, "result")
    if (counts.serverPageSize <= 0) return "0 of ${pluralize(counts.serverTotal, "result")}"
    return "${offset + 1}–${offset + counts.serverPageSize} of ${counts.serverTotal}"
}

internal fun searchHiddenNote(counts: SearchResultCounts): String? {
    if (counts.hiddenOnPage <= 0) return null
    return "${pluralize(counts.hiddenOnPage, "item")} on this page not shown: " +
        hiddenDetails(counts).joinToString(", ") + "."
}

internal fun searchEmptyMessage(
    state: SearchResultsState,
    counts: SearchResultCounts,
): SearchMessage? = when (state) {
    SearchResultsState.AllLocalHidden -> SearchMessage(
        title = "All results on this page are hidden",
        body = listOfNotNull(
            "${pluralize(counts.hiddenOnPage, "item")} on this page " +
                "${if (counts.hiddenOnPage == 1) "is" else "are"} not shown: " +
                hiddenDetails(counts).joinToString(", ") + ".",
            "Excluded tags/categories and Hide read apply to loaded results only.",
            pageHint(counts),
        ).joinToString(" "),
    )

    SearchResultsState.AllUnsupportedMedia -> SearchMessage(
        title = "No supported stories on this page",
        body = listOfNotNull(
            "The server reported ${pluralize(counts.serverTotal, "result")}, but " +
                "${pluralize(counts.unsupportedMediaOnPage, "item")} on this page " +
                "${if (counts.unsupportedMediaOnPage == 1) "is" else "are"} unsupported media " +
                "(such as audio) and not shown in story results.",
            pageHint(counts),
        ).joinToString(" "),
    )

    SearchResultsState.EmptyPageWithServerTotal -> SearchMessage(
        title = "No results on this page",
        body = listOfNotNull(
            "The server reported ${pluralize(counts.serverTotal, "result")}, but none are on this page.",
            pageHint(counts),
        ).joinToString(" "),
    )

    else -> null
}

private fun hiddenDetails(counts: SearchResultCounts): List<String> = buildList {
    if (counts.excludedOnPage > 0) add("${counts.excludedOnPage} excluded by tags or categories")
    if (counts.readHiddenOnPage > 0) add("${counts.readHiddenOnPage} hidden by Hide read")
    if (counts.unsupportedMediaOnPage > 0) add("${counts.unsupportedMediaOnPage} unsupported media")
}

private fun pageHint(counts: SearchResultCounts): String? = when {
    counts.hasNextPage && counts.hasPreviousPage -> "Use Prev or Next to check other pages."
    counts.hasNextPage -> "Use Next to check the next page."
    counts.hasPreviousPage -> "Use Prev to check earlier pages."
    else -> null
}
