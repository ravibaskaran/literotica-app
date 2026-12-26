package com.litapp.core

import com.litapp.data.SearchHit

/**
 * In-memory Find session for one work revision. It is never written to disk or
 * backup: find queries are private reading context.
 */
data class ReaderFindState(
    val workId: String = "",
    val revisionId: Long = 0L,
    val query: String = "",
    val searchedQuery: String = "",
    val hits: List<SearchHit> = emptyList(),
    val selectedIndex: Int = -1,
    val listIndex: Int = 0,
    val listOffset: Int = 0,
    /** True when local search failed for [searchedQuery]; distinct from zero matches. */
    val searchFailed: Boolean = false,
    /** Retains the failed query while the user edits away and back before another search. */
    val failedQuery: String = "",
    /** Loaded coverage when the search last settled; growth invalidates the result. */
    val coverageKey: String = "",
) {
    val selectedHit: SearchHit? get() = hits.getOrNull(selectedIndex)

    fun withQuery(query: String): ReaderFindState =
        if (query == this.query) this
        else copy(
            query = query,
            selectedIndex = -1,
            searchFailed = query == searchedQuery && (searchFailed || failedQuery == query),
        )

    fun withResults(query: String, hits: List<SearchHit>): ReaderFindState =
        if (query == searchedQuery && hits == this.hits) {
            if (!searchFailed && failedQuery.isEmpty()) {
                this
            } else {
                copy(query = query, searchFailed = false, failedQuery = "")
            }
        } else copy(
            query = query,
            searchedQuery = query,
            hits = hits,
            selectedIndex = -1,
            listIndex = 0,
            listOffset = 0,
            searchFailed = false,
            failedQuery = "",
        )

    /**
     * Marks a failed local search without turning it into an empty result. A
     * retry of the same query keeps any results/selection already shown for it;
     * a failure for a different query drops the stale ones.
     */
    fun withSearchFailure(query: String): ReaderFindState {
        val sameQuery = query == searchedQuery
        return if (sameQuery && searchFailed) this
        else copy(
            query = query,
            searchedQuery = query,
            searchFailed = true,
            failedQuery = query,
            hits = if (sameQuery) hits else emptyList(),
            selectedIndex = if (sameQuery) selectedIndex else -1,
            listIndex = if (sameQuery) listIndex else 0,
            listOffset = if (sameQuery) listOffset else 0,
        )
    }

    fun select(index: Int): ReaderFindState =
        if (index !in hits.indices) this else copy(selectedIndex = index)

    fun saveListPosition(index: Int, offset: Int): ReaderFindState {
        val safeIndex = index.coerceAtLeast(0)
        val safeOffset = offset.coerceAtLeast(0)
        return if (safeIndex == listIndex && safeOffset == listOffset) this
        else copy(listIndex = safeIndex, listOffset = safeOffset)
    }

    fun nextMatchIndex(): Int = nextFindMatchIndex(selectedIndex, hits.size)

    fun previousMatchIndex(): Int = previousFindMatchIndex(selectedIndex, hits.size)
}

/** Keeps the Find session only for the same work revision; any change invalidates it. */
internal fun findStateFor(
    existing: ReaderFindState?,
    workId: String,
    revisionId: Long,
    coverageKey: String = existing?.coverageKey.orEmpty(),
): ReaderFindState = when {
    existing == null || existing.workId != workId || existing.revisionId != revisionId ->
        ReaderFindState(workId = workId, revisionId = revisionId, coverageKey = coverageKey)
    existing.coverageKey == coverageKey -> existing
    else -> existing.copy(
        coverageKey = coverageKey,
        searchedQuery = "",
        hits = emptyList(),
        selectedIndex = -1,
        searchFailed = false,
        failedQuery = "",
        listIndex = 0,
        listOffset = 0,
    )
}

internal fun findCoverageKey(
    pagesDone: Int,
    pagesTotal: Int,
    blockCount: Long,
): String = "$pagesDone/$pagesTotal/$blockCount"

/**
 * True when an unchanged query already has a settled answer (matches or a
 * genuine empty result), so reentry must not search again. A failed query is
 * not settled: the same query may be retried unless the caller forces a search.
 */
internal fun findSearchSkippable(
    searchedQuery: String,
    query: String,
    searchFailed: Boolean,
    force: Boolean = false,
): Boolean = !force && searchedQuery == query && !searchFailed

/**
 * Guards an async local search result against work, revision, query or live
 * reader revision changes that happened while the search was running.
 */
internal fun findResultIsCurrent(
    requestWorkId: String,
    requestRevisionId: Long,
    requestQuery: String,
    findWorkId: String?,
    state: ReaderFindState,
    liveRevisionId: Long,
    liveCoverageKey: String = state.coverageKey,
): Boolean = findWorkId == requestWorkId &&
    state.workId == requestWorkId &&
    state.revisionId == requestRevisionId &&
    liveRevisionId == requestRevisionId &&
    state.coverageKey == liveCoverageKey &&
    state.query == requestQuery

/** Wraps at both ends so repeated navigation always progresses through every match. */
internal fun nextFindMatchIndex(currentIndex: Int, matchCount: Int): Int = when {
    matchCount <= 0 -> -1
    currentIndex !in 0 until matchCount -> 0
    else -> (currentIndex + 1) % matchCount
}

internal fun previousFindMatchIndex(currentIndex: Int, matchCount: Int): Int = when {
    matchCount <= 0 -> -1
    currentIndex !in 0 until matchCount -> 0
    else -> (currentIndex - 1 + matchCount) % matchCount
}

/** Mirrors the core search normalization so highlighting matches the returned hits. */
internal fun findHighlightNeedle(query: String): String = query.trim().replace("\"", "")

/** First literal match offset for opening the exact passage; special characters are not regex. */
internal fun findMatchOffset(text: String, query: String): Long {
    val needle = findHighlightNeedle(query)
    if (needle.isEmpty()) return 0L
    val index = text.indexOf(needle, ignoreCase = true)
    return if (index >= 0) index.toLong() else 0L
}
