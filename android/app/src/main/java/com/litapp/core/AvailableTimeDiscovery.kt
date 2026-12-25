package com.litapp.core

import com.litapp.data.ReadingStateRow
import com.litapp.data.ReadingStatus
import com.litapp.data.SearchFilters
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import com.litapp.data.progressFraction
import com.litapp.data.readingEstimateForStatus
import com.litapp.data.readingStatusFromRow

enum class AvailableTimeOption(
    val id: String,
    val label: String,
    val maxMinutes: Int?,
) {
    TenMinutes("10", "Up to 10 min", 10),
    TwentyMinutes("20", "Up to 20 min", 20),
    ThirtyMinutes("30", "Up to 30 min", 30),
    SixtyMinutes("60", "Up to 60 min", 60),
    LongReads("long", "Long reads", null);

    val isLongReads: Boolean get() = this == LongReads
}

/** Holds the selected time option without losing applied filters or Back context. */
data class AvailableTimeState(
    val option: AvailableTimeOption? = null,
    val filters: SearchFilters = SearchFilters(),
    val backContext: String? = null,
) {
    fun select(option: AvailableTimeOption): AvailableTimeState = copy(option = option)
    fun clearSelection(): AvailableTimeState = copy(option = null)
}

data class AvailableTimeMatch(
    val workId: String,
    val title: String,
    val author: String,
    val estimatedMinutes: Int,
)

data class AvailableTimeResult(
    val option: AvailableTimeOption?,
    val matches: List<AvailableTimeMatch>,
    val unknownDurationWorkIds: List<String>,
    val limit: Int,
    val truncated: Boolean,
    val partial: Boolean,
    val partialResultNote: String?,
    val filters: SearchFilters,
    val backContext: String?,
) {
    val empty: Boolean get() = matches.isEmpty()
    val unknownDurationCount: Int get() = unknownDurationWorkIds.size
}

internal fun availableTimeOptions(): List<AvailableTimeOption> = AvailableTimeOption.entries.toList()

/** Unknown durations never match a bucket; long reads mean strictly over 60 minutes. */
internal fun availableTimeFits(option: AvailableTimeOption, estimatedMinutes: Int?): Boolean {
    if (estimatedMinutes == null || estimatedMinutes < 0) return false
    return when (option) {
        AvailableTimeOption.LongReads -> estimatedMinutes > 60
        else -> option.maxMinutes?.let { estimatedMinutes <= it } ?: false
    }
}

/**
 * Existing whole-work estimate for available-time discovery. Unread works use
 * total minutes, in-progress works use remaining minutes only when supported,
 * and completed, partial or unknown-length works return null (never guessed).
 */
internal fun availableTimeEstimateMinutes(
    work: Work,
    readingStates: Map<String, ReadingStateRow> = emptyMap(),
    partialIncompleteIds: Set<String> = emptySet(),
): Int? {
    val row = readingStates[work.id]
    val status = row?.let(::readingStatusFromRow) ?: ReadingStatus.Unread
    if (status == ReadingStatus.Completed) return null
    val estimate = readingEstimateForStatus(
        status = status,
        wordCount = work.wordCount,
        progressFraction = row?.let(::progressFraction),
        partialIncomplete = work.id in partialIncompleteIds || isPartialIncomplete(work),
    ) ?: return null
    return when (status) {
        ReadingStatus.Unread -> estimate.totalMinutes
        ReadingStatus.InProgress -> estimate.remainingMinutes
        ReadingStatus.Completed -> null
    }
}

/**
 * Finds works that fit the selected available time from already loaded results.
 * Applied filters and Back context are echoed unchanged, estimates come only
 * from [availableTimeEstimateMinutes], and truncation, incomplete loaded results
 * and unknown durations are reported honestly in [AvailableTimeResult].
 */
internal fun findAvailableTimeWorks(
    state: AvailableTimeState,
    works: List<Work>,
    readingStates: Map<String, ReadingStateRow> = emptyMap(),
    tagsByWorkId: Map<String, List<String>> = emptyMap(),
    partialIncompleteIds: Set<String> = emptySet(),
    limit: Int = 20,
    sourceTotal: Int? = null,
    loadedResultsIncomplete: Boolean = false,
    estimateMinutes: ((Work) -> Int?)? = null,
): AvailableTimeResult {
    val safeLimit = limit.coerceAtLeast(0)
    val option = state.option
    if (option == null) {
        return AvailableTimeResult(
            option = null,
            matches = emptyList(),
            unknownDurationWorkIds = emptyList(),
            limit = safeLimit,
            truncated = false,
            partial = false,
            partialResultNote = null,
            filters = state.filters,
            backContext = state.backContext,
        )
    }

    val loadedDistinctIds = works.map { it.id }.filter { it.isNotBlank() }.toSet()
    val localWorks = works
        .filter { it.id.isNotBlank() && !it.isDeferredMedia() }
        .distinctBy { it.id }
        .sortedWith(compareBy<Work> { it.title.lowercase() }.thenBy { it.id })
    val excludedCategories = state.filters.excludedCategories
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .toSet()
    val excludedTags = state.filters.excludedTags
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .toSet()

    val allowed = localWorks.filter { work ->
        val row = readingStates[work.id]
        val status = row?.let(::readingStatusFromRow) ?: ReadingStatus.Unread
        if (status == ReadingStatus.Completed) return@filter false
        if (state.filters.hideRead && status != ReadingStatus.Unread) return@filter false
        val category = work.category.trim().lowercase()
        if (category.isNotEmpty() && category in excludedCategories) return@filter false
        val tags = tagsByWorkId[work.id].orEmpty()
        if (tags.any { it.trim().lowercase() in excludedTags }) return@filter false
        true
    }

    val unknown = mutableListOf<String>()
    val allMatches = mutableListOf<AvailableTimeMatch>()
    for (work in allowed) {
        val minutes = if (estimateMinutes != null) {
            estimateMinutes(work)
        } else {
            availableTimeEstimateMinutes(work, readingStates, partialIncompleteIds)
        }
        if (minutes == null) {
            unknown += work.id
            continue
        }
        if (availableTimeFits(option, minutes)) {
            allMatches += AvailableTimeMatch(
                workId = work.id,
                title = work.title,
                author = work.author,
                estimatedMinutes = minutes,
            )
        }
    }
    val sortedMatches = allMatches.sortedWith(
        compareBy<AvailableTimeMatch> { it.estimatedMinutes }
            .thenBy { it.title.lowercase() }
            .thenBy { it.workId },
    )
    val returned = sortedMatches.take(safeLimit)
    val truncated = sortedMatches.size > returned.size
    val partial = loadedResultsIncomplete || (sourceTotal != null && sourceTotal > loadedDistinctIds.size)
    val notes = buildList {
        if (truncated) {
            add("Showing the first ${returned.size} of ${sortedMatches.size} matching loaded works.")
        }
        if (partial) {
            add("Based on the loaded results only; more results may exist.")
        }
        if (unknown.isNotEmpty()) {
            add(
                "${unknown.size} ${if (unknown.size == 1) "work has" else "works have"} unknown duration.",
            )
        }
    }
    return AvailableTimeResult(
        option = option,
        matches = returned,
        unknownDurationWorkIds = unknown,
        limit = safeLimit,
        truncated = truncated,
        partial = partial,
        partialResultNote = notes.takeIf { it.isNotEmpty() }?.joinToString(" "),
        filters = state.filters,
        backContext = state.backContext,
    )
}
