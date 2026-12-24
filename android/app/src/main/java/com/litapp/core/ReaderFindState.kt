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
) {
    val selectedHit: SearchHit? get() = hits.getOrNull(selectedIndex)

    fun withQuery(query: String): ReaderFindState =
        if (query == this.query) this
        else copy(query = query, selectedIndex = -1)

    fun withResults(query: String, hits: List<SearchHit>): ReaderFindState =
        if (query == searchedQuery && hits == this.hits) this
        else copy(
            query = query,
            searchedQuery = query,
            hits = hits,
            selectedIndex = -1,
            listIndex = 0,
            listOffset = 0,
        )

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
internal fun findStateFor(existing: ReaderFindState?, workId: String, revisionId: Long): ReaderFindState =
    if (existing != null && existing.workId == workId && existing.revisionId == revisionId) existing
    else ReaderFindState(workId = workId, revisionId = revisionId)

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
