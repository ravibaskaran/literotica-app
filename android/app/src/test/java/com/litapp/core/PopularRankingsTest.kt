package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PopularRankingsTest {

    private fun sampleSub(
        id: Int,
        rateAll: Double = 0.0,
        rateCount: Int = 0,
        viewCount: Int = 0,
        favoriteCount: Int = 0,
        readingListsCount: Int = 0,
    ) = LiveSubmission(
        id = id,
        title = "Story $id",
        slug = "story-$id",
        description = "",
        authorName = "Author",
        authorId = 1,
        categoryId = 26,
        categoryName = "Mature",
        wordsCount = 1000,
        rateAll = rateAll,
        downloadPermission = DownloadPermission.Denied,
        isHot = false,
        isNew = false,
        writersPick = false,
        contestWinner = false,
        tags = emptyList(),
        series = null,
        type = "story",
        viewCount = viewCount,
        favoriteCount = favoriteCount,
        rateCount = rateCount,
        readingListsCount = readingListsCount,
    )

    @Test
    fun sortPopularSubmissionsHandlesMetricsAndTieBreakers() {
        val items = listOf(
            sampleSub(id = 3, rateAll = 4.9, rateCount = 10, viewCount = 100, favoriteCount = 2, readingListsCount = 5),
            sampleSub(id = 1, rateAll = 4.9, rateCount = 25, viewCount = 500, favoriteCount = 2, readingListsCount = 9),
            sampleSub(id = 2, rateAll = 4.5, rateCount = 5, viewCount = 500, favoriteCount = 8, readingListsCount = 1),
        )

        assertEquals(listOf(1, 3, 2), sortPopularSubmissions(items, LiveFeedOrder.TopRated).map { it.id })
        assertEquals(listOf(1, 2, 3), sortPopularSubmissions(items, LiveFeedOrder.MostRead).map { it.id })
        assertEquals(listOf(2, 1, 3), sortPopularSubmissions(items, LiveFeedOrder.MostFavorited).map { it.id })
    }

    @Test
    fun sortPopularSubmissionsHandlesAllZeroMetricsDeterministically() {
        val items = listOf(sampleSub(id = 30), sampleSub(id = 10), sampleSub(id = 20))
        assertEquals(listOf(10, 20, 30), sortPopularSubmissions(items, LiveFeedOrder.MostFavorited).map { it.id })
        assertEquals(listOf(10, 20, 30), sortPopularSubmissions(items, LiveFeedOrder.MostRead).map { it.id })
        assertEquals(listOf(10, 20, 30), sortPopularSubmissions(items, LiveFeedOrder.TopRated).map { it.id })
    }

    @Test
    fun computePagedTotalPagesHandlesTenPerPageAndEmpty() {
        assertEquals(1, LiteroticaApiClient.computePagedTotalPages(0, LiteroticaApiClient.POPULAR_PAGE_SIZE))
        assertEquals(1, LiteroticaApiClient.computePagedTotalPages(10, LiteroticaApiClient.POPULAR_PAGE_SIZE))
        assertEquals(14, LiteroticaApiClient.computePagedTotalPages(138, LiteroticaApiClient.POPULAR_PAGE_SIZE))
    }
}
