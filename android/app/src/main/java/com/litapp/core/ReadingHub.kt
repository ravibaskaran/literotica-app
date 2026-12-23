package com.litapp.core

import com.litapp.data.ReadingQueueItem
import com.litapp.data.ReadingStatus
import com.litapp.data.SearchFilters
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia

enum class ContinueOpenDecision { LocalCopy, LiveFetch, Unavailable }

/** Local copy always wins; live fetch needs a real site identity and a client. */
internal fun continueOpenDecision(
    hasLocalBlocks: Boolean,
    hasSiteIdentity: Boolean,
    apiAvailable: Boolean,
): ContinueOpenDecision = when {
    hasLocalBlocks -> ContinueOpenDecision.LocalCopy
    hasSiteIdentity && apiAvailable -> ContinueOpenDecision.LiveFetch
    else -> ContinueOpenDecision.Unavailable
}

internal fun queueUnreadCount(
    queue: List<ReadingQueueItem>,
    statusForWorkId: (String) -> ReadingStatus,
): Int = queue.count { statusForWorkId(it.workId) == ReadingStatus.Unread }

internal fun queueOfflineCount(
    queue: List<ReadingQueueItem>,
    offlineIds: Set<String>,
): Int = queue.count { it.workId in offlineIds }

/** Queue order first, then history order; unique, in-progress only, deferred media excluded. */
internal fun continueReadingIds(
    queueIds: List<String>,
    historyIds: List<String>,
    statusForWorkId: (String) -> ReadingStatus,
    isDeferred: (String) -> Boolean,
): List<String> {
    val ordered = LinkedHashSet<String>()
    queueIds.forEach { ordered += it }
    historyIds.forEach { ordered += it }
    return ordered.filter { workId ->
        statusForWorkId(workId) == ReadingStatus.InProgress && !isDeferred(workId)
    }
}

data class ReadingHubCounts(val inProgress: Int, val completed: Int)

internal fun readingHubCounts(
    statusByWorkId: Map<String, ReadingStatus>,
    worksById: Map<String, Work>,
): ReadingHubCounts {
    var inProgress = 0
    var completed = 0
    statusByWorkId.forEach { (workId, status) ->
        if (worksById[workId]?.isDeferredMedia() == true) return@forEach
        when (status) {
            ReadingStatus.InProgress -> inProgress += 1
            ReadingStatus.Completed -> completed += 1
            ReadingStatus.Unread -> Unit
        }
    }
    return ReadingHubCounts(inProgress, completed)
}

/** Cache-only next-unread lookup; never fetches and unknown order yields null. */
internal fun cachedSeriesNextUnread(
    workId: String,
    submissionSeriesId: Int?,
    submissionId: Int?,
    seriesInfoCache: Map<Int, LiveSeriesInfo>,
    statusForWorkId: (String) -> ReadingStatus,
    savedIds: Set<String> = emptySet(),
): Pair<LiveSeriesItem, Int>? {
    val slug = workId.removePrefix("lit:")
    val infos = buildList {
        submissionSeriesId?.let { seriesId -> seriesInfoCache[seriesId]?.let { add(it) } }
        seriesInfoCache.values.forEach { info ->
            if (info.items.any { seriesWorkId(it) == workId || it.slug == slug }) add(info)
        }
    }.distinctBy { it.id }
    for (info in infos) {
        val item = info.items.firstOrNull { seriesWorkId(it) == workId || it.slug == slug }
        val currentId = item?.id ?: submissionId
        if (currentId == null) continue
        val progress = seriesNextUnread(
            series = info,
            currentId = currentId,
            statusByWorkId = statusForWorkId,
            savedIds = savedIds,
        )
        val next = progress.nextUnread
        val number = progress.nextUnreadPartNumber
        if (next != null && number != null) return next to number
    }
    return null
}

/** Explicit current filters win; an untouched default falls back to persisted filters. */
internal fun resolveSuggestionFilters(
    current: SearchFilters,
    persisted: SearchFilters?,
): SearchFilters = if (current != SearchFilters()) current else persisted ?: current

enum class LiveRetryTarget { SeriesItem, Submission, SharedStory, Spinner }

/** Most specific live retry target wins so an earlier unrelated story is never reopened. */
internal fun resolveLiveRetryTarget(
    hasSeriesItem: Boolean,
    hasSubmission: Boolean,
    hasSharedStory: Boolean,
    hasSpinnerCategory: Boolean,
): LiveRetryTarget? = when {
    hasSeriesItem -> LiveRetryTarget.SeriesItem
    hasSubmission -> LiveRetryTarget.Submission
    hasSharedStory -> LiveRetryTarget.SharedStory
    hasSpinnerCategory -> LiveRetryTarget.Spinner
    else -> null
}
