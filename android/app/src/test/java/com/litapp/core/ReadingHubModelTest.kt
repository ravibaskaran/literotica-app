package com.litapp.core

import com.litapp.data.ReadingQueueItem
import com.litapp.data.ReadingStatus
import com.litapp.data.SearchFilters
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingHubModelTest {

    private fun work(id: String, contentType: String = "story") = Work(
        id = id,
        coverKey = id,
        title = "Title $id",
        author = "Author",
        category = "Romance",
        contentType = contentType,
        wordCount = 2200,
        blockCount = 10,
        chapterCount = 1,
        revisionId = 1,
    )

    private fun queueItem(workId: String, contentType: String = "story") = ReadingQueueItem(
        workId = workId,
        slug = workId.removePrefix("lit:"),
        title = "Title $workId",
        author = "Author",
        category = "Romance",
        contentType = contentType,
        position = 0,
        addedAt = 1,
        updatedAt = 1,
    )

    private fun item(id: Int) = LiveSeriesItem(id = id, title = "Part $id", slug = "part-$id")

    @Test
    fun continueIdsKeepQueueThenHistoryUniqueInProgressOnlyAndSkipDeferred() {
        val statuses = mapOf(
            "lit:q1" to ReadingStatus.InProgress,
            "lit:q2" to ReadingStatus.Completed,
            "lit:p2" to ReadingStatus.InProgress,
            "lit:h1" to ReadingStatus.InProgress,
            "lit:p1" to ReadingStatus.InProgress,
            "lit:h2" to ReadingStatus.Unread,
        )
        val ids = continueReadingIds(
            queueIds = listOf("lit:q1", "lit:q2", "lit:p2", "lit:q1"),
            historyIds = listOf("lit:h1", "lit:q1", "lit:p1", "lit:h2"),
            statusForWorkId = { statuses[it] ?: ReadingStatus.Unread },
            isDeferred = { it == "lit:p1" || it == "lit:p2" },
        )
        assertEquals(listOf("lit:q1", "lit:h1"), ids)
    }

    @Test
    fun queueCountsCountUnreadAndOfflineOnly() {
        val queue = listOf(queueItem("lit:a"), queueItem("lit:b"), queueItem("lit:c"))
        val statuses = mapOf(
            "lit:a" to ReadingStatus.Unread,
            "lit:b" to ReadingStatus.InProgress,
            "lit:c" to ReadingStatus.Completed,
        )
        assertEquals(1, queueUnreadCount(queue) { statuses[it] ?: ReadingStatus.Unread })
        assertEquals(2, queueOfflineCount(queue, setOf("lit:a", "lit:c", "lit:extra")))
    }

    @Test
    fun isDeferredMediaCoversAudioAndPoetryOnly() {
        assertTrue(work("lit:audio-deferred", contentType = "audio").isDeferredMedia())
        assertTrue(work("lit:poetry-deferred", contentType = "poetry").isDeferredMedia())
        assertTrue(work("lit:upper-audio", contentType = "AUDIO").isDeferredMedia())
        assertFalse(work("lit:story-visible", contentType = "story").isDeferredMedia())
    }

    @Test
    fun hubCountsExcludeDeferredMedia() {
        val worksById = mapOf(
            "lit:story" to work("lit:story"),
            "lit:done" to work("lit:done"),
            "lit:poetry" to work("lit:poetry", contentType = "poetry"),
            "lit:audio" to work("lit:audio", contentType = "audio"),
        )
        val counts = readingHubCounts(
            statusByWorkId = mapOf(
                "lit:story" to ReadingStatus.InProgress,
                "lit:done" to ReadingStatus.Completed,
                "lit:poetry" to ReadingStatus.InProgress,
                "lit:audio" to ReadingStatus.Completed,
            ),
            worksById = worksById,
        )
        assertEquals(1, counts.inProgress)
        assertEquals(1, counts.completed)
    }

    @Test
    fun cachedSeriesNextUnreadIsCacheOnlyAndNeedsConfirmedOrder() {
        val cachedButUnknownOrder = LiveSeriesInfo(
            id = 7,
            title = "Trilogy",
            url = "trilogy",
            order = emptyList(),
            items = listOf(item(1), item(2)),
        )
        assertNull(
            cachedSeriesNextUnread(
                workId = "lit:part-1",
                submissionSeriesId = 7,
                submissionId = 1,
                seriesInfoCache = mapOf(7 to cachedButUnknownOrder),
                statusForWorkId = { ReadingStatus.Unread },
            ),
        )
        assertNull(
            cachedSeriesNextUnread(
                workId = "lit:part-1",
                submissionSeriesId = 7,
                submissionId = 1,
                seriesInfoCache = emptyMap(),
                statusForWorkId = { ReadingStatus.Unread },
            ),
        )

        val confirmed = LiveSeriesInfo(
            id = 7,
            title = "Trilogy",
            url = "trilogy",
            order = listOf(1, 2, 3),
            items = listOf(item(1), item(2), item(3)),
        )
        val statuses = mapOf(
            "lit:part-1" to ReadingStatus.InProgress,
            "lit:part-2" to ReadingStatus.Completed,
            "lit:part-3" to ReadingStatus.Unread,
        )
        val next = cachedSeriesNextUnread(
            workId = "lit:part-1",
            submissionSeriesId = 7,
            submissionId = 1,
            seriesInfoCache = mapOf(7 to confirmed),
            statusForWorkId = { statuses[it] ?: ReadingStatus.Unread },
        )
        assertEquals(item(3), next?.first)
        assertEquals(3, next?.second)
    }

    @Test
    fun continueOpenDecisionPrefersLocalThenLiveThenUnavailable() {
        assertEquals(
            ContinueOpenDecision.LocalCopy,
            continueOpenDecision(hasLocalBlocks = true, hasSiteIdentity = true, apiAvailable = true),
        )
        assertEquals(
            ContinueOpenDecision.LocalCopy,
            continueOpenDecision(hasLocalBlocks = true, hasSiteIdentity = false, apiAvailable = false),
        )
        assertEquals(
            ContinueOpenDecision.LiveFetch,
            continueOpenDecision(hasLocalBlocks = false, hasSiteIdentity = true, apiAvailable = true),
        )
        assertEquals(
            ContinueOpenDecision.Unavailable,
            continueOpenDecision(hasLocalBlocks = false, hasSiteIdentity = false, apiAvailable = true),
        )
        assertEquals(
            ContinueOpenDecision.Unavailable,
            continueOpenDecision(hasLocalBlocks = false, hasSiteIdentity = true, apiAvailable = false),
        )
    }

    @Test
    fun suggestionFiltersUseExplicitCurrentThenPersistedFallback() {
        val persisted = SearchFilters(excludedCategories = setOf("horror"), hideRead = true)
        assertEquals(persisted, resolveSuggestionFilters(SearchFilters(), persisted))
        assertEquals(SearchFilters(), resolveSuggestionFilters(SearchFilters(), null))
        val current = SearchFilters(excludedCategories = setOf("drama"))
        assertEquals(current, resolveSuggestionFilters(current, persisted))
        assertTrue(resolveSuggestionFilters(SearchFilters(), persisted).hideRead)
    }

    @Test
    fun liveRetryTargetPrefersMostSpecificTarget() {
        assertEquals(
            LiveRetryTarget.SeriesItem,
            resolveLiveRetryTarget(true, true, true, true),
        )
        assertEquals(
            LiveRetryTarget.Submission,
            resolveLiveRetryTarget(false, true, true, true),
        )
        assertEquals(
            LiveRetryTarget.SharedStory,
            resolveLiveRetryTarget(false, false, true, true),
        )
        assertEquals(
            LiveRetryTarget.Spinner,
            resolveLiveRetryTarget(false, false, false, true),
        )
        assertNull(resolveLiveRetryTarget(false, false, false, false))
    }
}
