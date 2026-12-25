package com.litapp.core

import com.litapp.data.ReadingStateRow
import com.litapp.data.ReadingStatus
import com.litapp.data.Work
import com.litapp.data.estimateReadingMinutes
import com.litapp.data.isDeferredMedia
import com.litapp.data.readingStatusFromRow

/**
 * One locally derived Library shelf. Work IDs are deduplicated and ordered
 * deterministically for the supplied metadata; [empty] is derived from
 * [workIds] so an empty shelf never claims content.
 */
data class LibraryShelf(
    val id: String,
    val title: String,
    val reason: String,
    val workIds: List<String>,
) {
    val empty: Boolean get() = workIds.isEmpty()
}

internal const val LIBRARY_SHELF_SHORT_MAX_MINUTES = 30
internal const val LIBRARY_SHELF_LONG_MIN_MINUTES = 61
internal const val LIBRARY_SHELF_RECENTLY_COMPLETED_DEFAULT_LIMIT = 5
internal const val LIBRARY_SHELF_FREQUENT_AUTHOR_MIN_WORKS = 2

/**
 * Derives local-only shelves from local work metadata and reading states.
 *
 * Unknown lengths are left out of length shelves instead of being guessed,
 * deferred audio/poetry is excluded, and completion comes only from the shared
 * reading-state rule: an opening alone is not completion, and an explicit
 * unread mark keeps the work unread.
 */
internal fun buildLibraryShelves(
    works: List<Work>,
    readingStates: Map<String, ReadingStateRow> = emptyMap(),
    series: List<LiveSeriesInfo> = emptyList(),
    recentlyCompletedLimit: Int = LIBRARY_SHELF_RECENTLY_COMPLETED_DEFAULT_LIMIT,
    estimateMinutes: (Work) -> Int? = { work -> estimateReadingMinutes(work.wordCount, null)?.totalMinutes },
): List<LibraryShelf> {
    val localWorks = works
        .asSequence()
        .filter { it.id.isNotBlank() && !it.isDeferredMedia() }
        .distinctBy { it.id }
        .toList()
    val statusByWorkId: (String) -> ReadingStatus = { workId ->
        readingStates[workId]?.let(::readingStatusFromRow) ?: ReadingStatus.Unread
    }

    val shortReads = localWorks
        .mapNotNull { work ->
            val minutes = estimateMinutes(work) ?: return@mapNotNull null
            if (minutes <= LIBRARY_SHELF_SHORT_MAX_MINUTES) work to minutes else null
        }
        .sortedWith(
            compareBy<Pair<Work, Int>> { it.second }
                .thenBy { it.first.title.lowercase() }
                .thenBy { it.first.id },
        )
        .map { it.first.id }

    val longReads = localWorks
        .mapNotNull { work ->
            val minutes = estimateMinutes(work) ?: return@mapNotNull null
            if (minutes >= LIBRARY_SHELF_LONG_MIN_MINUTES) work to minutes else null
        }
        .sortedWith(
            compareByDescending<Pair<Work, Int>> { it.second }
                .thenBy { it.first.title.lowercase() }
                .thenBy { it.first.id },
        )
        .map { it.first.id }

    data class SeriesCandidate(val seriesTitle: String, val seriesId: Int, val workId: String)

    val unfinishedSeries = series
        .sortedWith(
            compareBy<LiveSeriesInfo> { it.id }
                .thenBy { it.title.lowercase() }
                .thenBy { it.url },
        )
        .distinctBy { it.id }
        .mapNotNull { info ->
            val progress = seriesProgress(info, statusByWorkId, currentId = null)
            if (!progress.confirmedOrder || progress.complete || progress.partsStarted == 0) {
                return@mapNotNull null
            }
            val next = progress.nextUnread ?: return@mapNotNull null
            if (next.slug.isBlank()) return@mapNotNull null
            SeriesCandidate(info.title.lowercase(), info.id, seriesWorkId(next))
        }
        .sortedWith(
            compareBy<SeriesCandidate> { it.seriesTitle }
                .thenBy { it.seriesId }
                .thenBy { it.workId },
        )
        .map { it.workId }
        .distinct()

    val recentlyCompleted = localWorks
        .mapNotNull { work ->
            val row = readingStates[work.id] ?: return@mapNotNull null
            if (readingStatusFromRow(row) != ReadingStatus.Completed) return@mapNotNull null
            val completedAt = row.markUpdatedAt ?: row.positionUpdatedAt ?: Long.MIN_VALUE
            work to completedAt
        }
        .sortedWith(
            compareByDescending<Pair<Work, Long>> { it.second }
                .thenBy { it.first.title.lowercase() }
                .thenBy { it.first.id },
        )
        .map { it.first.id }
        .take(recentlyCompletedLimit.coerceAtLeast(0))

    val authorCounts = localWorks
        .map { it.author.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .groupingBy { it }
        .eachCount()
    val frequentAuthorWorks = localWorks
        .filter { work ->
            val author = work.author.trim().lowercase()
            author.isNotEmpty() &&
                (authorCounts[author] ?: 0) >= LIBRARY_SHELF_FREQUENT_AUTHOR_MIN_WORKS &&
                statusByWorkId(work.id) != ReadingStatus.Completed
        }
        .sortedWith(
            compareByDescending<Work> { authorCounts[it.author.trim().lowercase()] ?: 0 }
                .thenBy { it.author.trim().lowercase() }
                .thenBy { it.title.lowercase() }
                .thenBy { it.id },
        )
        .map { it.id }

    return listOf(
        LibraryShelf(
            id = "short_reads",
            title = "Short reads",
            reason = "Known length of $LIBRARY_SHELF_SHORT_MAX_MINUTES minutes or less",
            workIds = shortReads,
        ),
        LibraryShelf(
            id = "long_reads",
            title = "Long reads",
            reason = "Known length over 60 minutes",
            workIds = longReads,
        ),
        LibraryShelf(
            id = "unfinished_series",
            title = "Unfinished series",
            reason = "Started series with an unread next part",
            workIds = unfinishedSeries,
        ),
        LibraryShelf(
            id = "recently_completed",
            title = "Recently completed",
            reason = "Completed locally, newest first",
            workIds = recentlyCompleted,
        ),
        LibraryShelf(
            id = "frequent_authors",
            title = "Frequent authors",
            reason = "Unfinished works by authors with multiple local works",
            workIds = frequentAuthorWorks,
        ),
    )
}
