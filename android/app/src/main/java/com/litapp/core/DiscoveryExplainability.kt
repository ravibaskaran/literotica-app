package com.litapp.core

import com.litapp.data.ReadingStateRow
import com.litapp.data.ReadingStatus
import com.litapp.data.SearchFilters
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import com.litapp.data.readingStatusFromRow

enum class DiscoveryReasonKind { FinishedWork, SameSeries, SameAuthor, SameTag, ColdStart }

data class ExplainableSuggestion(
    val workId: String,
    val title: String,
    val author: String,
    val reason: String,
    val kind: DiscoveryReasonKind,
)

/**
 * Opt-in discovery preference. Signals are derived from local metadata on each
 * call; only the opt-in switch and explicit hidden works belong to preferences.
 */
data class DiscoveryPreferences(
    val enabled: Boolean = false,
    val hiddenWorkIds: Set<String> = emptySet(),
) {
    fun disabled(): DiscoveryPreferences = copy(enabled = false)
    fun enabledState(): DiscoveryPreferences = copy(enabled = true)

    /** Clears explicit discovery hides while keeping the opt-in choice. */
    fun reset(): DiscoveryPreferences = DiscoveryPreferences(enabled = enabled)
}

data class ExplainableDiscoveryResult(
    val suggestions: List<ExplainableSuggestion>,
    val personalized: Boolean,
    val coldStart: Boolean,
    val disabled: Boolean,
) {
    val empty: Boolean get() = suggestions.isEmpty()
}

private fun discoveryNormalized(value: String): String = value.trim().lowercase()

private fun discoveryTags(raw: List<String>): List<String> =
    raw.map { it.trim() }
        .filter { it.isNotEmpty() }
        .sortedWith(compareBy<String> { it.lowercase() }.thenBy { it })
        .distinctBy { it.lowercase() }

private fun discoveryCompletionTimestamp(row: ReadingStateRow?): Long =
    row?.markUpdatedAt ?: row?.positionUpdatedAt ?: Long.MIN_VALUE

/**
 * Local-only, explainable discovery using authors, tags, series and completions.
 * It never ingests private lists, account collections or remote profiles.
 *
 * Hidden read works, search exclusions, completed works and deferred media are
 * never suggested. Results are deduplicated by work ID, diversified by author
 * and series where possible, then backfilled to the requested limit.
 * [resetSignals] ignores local read signals and returns the cold-start fallback
 * while still honoring exclusions and hidden works.
 */
internal fun buildExplainableDiscovery(
    works: List<Work>,
    history: List<Work> = emptyList(),
    readingStates: Map<String, ReadingStateRow> = emptyMap(),
    filters: SearchFilters = SearchFilters(),
    tagsByWorkId: Map<String, List<String>> = emptyMap(),
    series: List<LiveSeriesInfo> = emptyList(),
    preferences: DiscoveryPreferences = DiscoveryPreferences(),
    hiddenReadWorkIds: Set<String> = emptySet(),
    resetSignals: Boolean = false,
    limit: Int = 5,
    maxPerAuthor: Int = 1,
    maxPerSeries: Int = 1,
): ExplainableDiscoveryResult {
    if (!preferences.enabled) {
        return ExplainableDiscoveryResult(
            suggestions = emptyList(),
            personalized = false,
            coldStart = false,
            disabled = true,
        )
    }

    data class Ranked(val suggestion: ExplainableSuggestion, val priority: Int, val matchIndex: Int)

    val localWorks = works
        .filter { it.id.isNotBlank() && !it.isDeferredMedia() }
        .distinctBy { it.id }
    val metaById = (localWorks + history)
        .filter { it.id.isNotBlank() && !it.isDeferredMedia() }
        .distinctBy { it.id }
        .associateBy { it.id }

    val statusOf: (String) -> ReadingStatus = { workId ->
        readingStates[workId]?.let(::readingStatusFromRow) ?: ReadingStatus.Unread
    }
    val historyIds = history.map { it.id }.filter { it.isNotBlank() }.toSet()
    val historyWorks = if (resetSignals) {
        emptyList()
    } else {
        history
            .filter { it.id.isNotBlank() && !it.isDeferredMedia() }
            .distinctBy { it.id }
            .mapNotNull { metaById[it.id] }
    }
    val completedWorks = if (resetSignals) {
        emptyList()
    } else {
        metaById.values
            .filter { statusOf(it.id) == ReadingStatus.Completed }
            .sortedWith(
                compareByDescending<Work> { discoveryCompletionTimestamp(readingStates[it.id]) }
                    .thenBy { it.title.lowercase() }
                    .thenBy { it.id },
            )
    }
    val activeSignalWorks = if (resetSignals) {
        emptyList()
    } else {
        val activeHistory = historyWorks.filter { statusOf(it.id) != ReadingStatus.Completed }
        val localInProgress = localWorks
            .filter { it.id !in historyIds && statusOf(it.id) == ReadingStatus.InProgress }
            .sortedWith(compareBy<Work> { it.title.lowercase() }.thenBy { it.id })
        activeHistory + localInProgress
    }
    val coldStart = completedWorks.isEmpty() && activeSignalWorks.isEmpty()

    val normalizedTagsByWorkId = tagsByWorkId.mapValues { (_, tags) -> discoveryTags(tags) }
    val tagLowerByWorkId = normalizedTagsByWorkId.mapValues { (_, tags) ->
        tags.map { it.lowercase() }.toSet()
    }
    val seriesIdByWorkId = LinkedHashMap<String, Int>()
    series
        .sortedWith(
            compareBy<LiveSeriesInfo> { it.id }
                .thenBy { it.title.lowercase() }
                .thenBy { it.url },
        )
        .forEach { info ->
            info.items.forEach { item ->
                if (item.slug.isNotBlank()) {
                    val workId = seriesWorkId(item)
                    if (!seriesIdByWorkId.containsKey(workId)) seriesIdByWorkId[workId] = info.id
                }
            }
        }

    val excludedCategories = filters.excludedCategories
        .map(::discoveryNormalized)
        .filter { it.isNotEmpty() }
        .toSet()
    val excludedTags = filters.excludedTags
        .map(::discoveryNormalized)
        .filter { it.isNotEmpty() }
        .toSet()
    val excludedIds = preferences.hiddenWorkIds + hiddenReadWorkIds + historyIds

    val candidates = localWorks.filter { work ->
        if (work.id in excludedIds) return@filter false
        val status = statusOf(work.id)
        if (status == ReadingStatus.Completed) return@filter false
        if (filters.hideRead && status != ReadingStatus.Unread) return@filter false
        val category = discoveryNormalized(work.category)
        if (category.isNotEmpty() && category in excludedCategories) return@filter false
        val tags = tagLowerByWorkId[work.id].orEmpty()
        if (tags.any { it in excludedTags }) return@filter false
        true
    }

    val ranked: List<Ranked> = if (coldStart) {
        candidates
            .sortedWith(compareBy<Work> { it.title.lowercase() }.thenBy { it.id })
            .map { work ->
                Ranked(
                    suggestion = ExplainableSuggestion(
                        workId = work.id,
                        title = work.title,
                        author = work.author,
                        reason = "Available on this device",
                        kind = DiscoveryReasonKind.ColdStart,
                    ),
                    priority = 4,
                    matchIndex = 0,
                )
            }
    } else {
        val rankedCandidates = mutableListOf<Ranked>()
        for (work in candidates) {
            val author = discoveryNormalized(work.author)
            val tags = tagLowerByWorkId[work.id].orEmpty()
            val seriesId = seriesIdByWorkId[work.id]
            var best: Ranked? = null

            for ((index, completed) in completedWorks.withIndex()) {
                val sameAuthor = author.isNotEmpty() && author == discoveryNormalized(completed.author)
                val completedTags = tagLowerByWorkId[completed.id].orEmpty()
                val sameTag = tags.isNotEmpty() && completedTags.any { it in tags }
                val completedSeriesId = seriesIdByWorkId[completed.id]
                val sameSeries = seriesId != null && completedSeriesId == seriesId
                if (sameAuthor || sameTag || sameSeries) {
                    val finishedTitle = completed.title.trim().ifEmpty { completed.id }
                    best = Ranked(
                        suggestion = ExplainableSuggestion(
                            workId = work.id,
                            title = work.title,
                            author = work.author,
                            reason = "Because you finished $finishedTitle",
                            kind = DiscoveryReasonKind.FinishedWork,
                        ),
                        priority = 0,
                        matchIndex = index,
                    )
                    break
                }
            }

            if (best == null) {
                var seriesIndex = -1
                var authorIndex = -1
                var tagIndex = -1
                for ((index, signal) in activeSignalWorks.withIndex()) {
                    if (seriesIndex < 0 && seriesId != null && seriesIdByWorkId[signal.id] == seriesId) {
                        seriesIndex = index
                    }
                    if (authorIndex < 0 && author.isNotEmpty() && author == discoveryNormalized(signal.author)) {
                        authorIndex = index
                    }
                    val signalTags = tagLowerByWorkId[signal.id].orEmpty()
                    if (tagIndex < 0 && tags.isNotEmpty() && signalTags.any { it in tags }) {
                        tagIndex = index
                    }
                }
                best = when {
                    seriesIndex >= 0 -> Ranked(
                        suggestion = ExplainableSuggestion(
                            workId = work.id,
                            title = work.title,
                            author = work.author,
                            reason = "Same series",
                            kind = DiscoveryReasonKind.SameSeries,
                        ),
                        priority = 1,
                        matchIndex = seriesIndex,
                    )
                    authorIndex >= 0 -> Ranked(
                        suggestion = ExplainableSuggestion(
                            workId = work.id,
                            title = work.title,
                            author = work.author,
                            reason = "Same author",
                            kind = DiscoveryReasonKind.SameAuthor,
                        ),
                        priority = 2,
                        matchIndex = authorIndex,
                    )
                    tagIndex >= 0 -> {
                        val signalTags = tagLowerByWorkId[activeSignalWorks[tagIndex].id].orEmpty()
                        val displayTag = normalizedTagsByWorkId[work.id].orEmpty()
                            .firstOrNull { it.lowercase() in signalTags }
                            ?: tags.firstOrNull()
                            ?: "tag"
                        Ranked(
                            suggestion = ExplainableSuggestion(
                                workId = work.id,
                                title = work.title,
                                author = work.author,
                                reason = "Same tag: $displayTag",
                                kind = DiscoveryReasonKind.SameTag,
                            ),
                            priority = 3,
                            matchIndex = tagIndex,
                        )
                    }
                    else -> null
                }
            }
            if (best != null) rankedCandidates += best
        }
        rankedCandidates.sortedWith(
            compareBy<Ranked> { it.priority }
                .thenBy { it.matchIndex }
                .thenBy { it.suggestion.title.lowercase() }
                .thenBy { it.suggestion.workId },
        )
    }

    val safeLimit = limit.coerceAtLeast(0)
    val safeAuthorCap = maxPerAuthor.coerceAtLeast(1)
    val safeSeriesCap = maxPerSeries.coerceAtLeast(1)
    val selected = mutableListOf<ExplainableSuggestion>()
    val selectedIds = mutableSetOf<String>()
    val authorCounts = mutableMapOf<String, Int>()
    val seriesCounts = mutableMapOf<Int, Int>()

    fun trySelect(entry: Ranked, enforceCaps: Boolean): Boolean {
        val suggestion = entry.suggestion
        if (suggestion.workId in selectedIds) return false
        val authorKey = discoveryNormalized(suggestion.author)
        val seriesKey = seriesIdByWorkId[suggestion.workId]
        if (enforceCaps) {
            if (authorKey.isNotEmpty() && (authorCounts[authorKey] ?: 0) >= safeAuthorCap) return false
            if (seriesKey != null && (seriesCounts[seriesKey] ?: 0) >= safeSeriesCap) return false
        }
        selectedIds += suggestion.workId
        if (authorKey.isNotEmpty()) authorCounts[authorKey] = (authorCounts[authorKey] ?: 0) + 1
        if (seriesKey != null) seriesCounts[seriesKey] = (seriesCounts[seriesKey] ?: 0) + 1
        selected += suggestion
        return true
    }

    for (entry in ranked) {
        if (selected.size >= safeLimit) break
        trySelect(entry, enforceCaps = true)
    }
    if (selected.size < safeLimit) {
        for (entry in ranked) {
            if (selected.size >= safeLimit) break
            trySelect(entry, enforceCaps = false)
        }
    }

    return ExplainableDiscoveryResult(
        suggestions = selected,
        personalized = !coldStart,
        coldStart = coldStart,
        disabled = false,
    )
}
