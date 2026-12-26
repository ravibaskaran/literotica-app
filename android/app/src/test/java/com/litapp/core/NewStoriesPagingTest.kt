package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NewStoriesPagingTest {

    private fun sampleSub(
        id: Int,
        slug: String = "story-$id",
        type: String = "story",
    ) = LiveSubmission(
        id = id,
        title = "Story $id",
        slug = slug,
        description = "",
        authorName = "Author",
        authorId = 1,
        categoryId = 26,
        categoryName = "Mature",
        wordsCount = 1000,
        rateAll = 0.0,
        downloadPermission = DownloadPermission.Denied,
        isHot = false,
        isNew = true,
        writersPick = false,
        contestWinner = false,
        tags = emptyList(),
        series = null,
        type = type,
    )

    @Test
    fun buildNewStoriesPageFiltersAudioDedupesAndPreservesOrder() {
        val submissions = listOf(
            sampleSub(id = 1, slug = "alpha"),
            sampleSub(id = 2, slug = "audio-1", type = "audio"),
            sampleSub(id = 3, slug = "beta"),
            sampleSub(id = 4, slug = "alpha"),
            sampleSub(id = 5, slug = "gamma"),
        )

        val result = LiteroticaApiClient.buildNewStoriesPage(
            submissions = submissions,
            requestedPage = 2,
            totalCount = 826634,
        )

        assertEquals(listOf(1, 3, 5), result.items.map { it.id })
        assertEquals(82664, result.totalPages)
        assertEquals(2, result.page)
        assertEquals(826634, result.total)
        assertEquals(10, LiteroticaApiClient.NEW_STORIES_PAGE_SIZE)
    }

    @Test
    fun buildNewStoriesPageClampsPageAndTotalsToValidRange() {
        val submissions = listOf(sampleSub(id = 1))

        assertEquals(1, LiteroticaApiClient.buildNewStoriesPage(submissions, 0, 95).page)
        assertEquals(1, LiteroticaApiClient.buildNewStoriesPage(submissions, -3, 95).page)
        assertEquals(10, LiteroticaApiClient.buildNewStoriesPage(submissions, 999, 95).totalPages)
        assertEquals(10, LiteroticaApiClient.buildNewStoriesPage(submissions, 999, 95).page)

        val negativeTotal = LiteroticaApiClient.buildNewStoriesPage(submissions, 5, -42)
        assertEquals(0, negativeTotal.total)
        assertEquals(1, negativeTotal.totalPages)
        assertEquals(1, negativeTotal.page)

        val zeroTotal = LiteroticaApiClient.buildNewStoriesPage(emptyList(), 4, 0)
        assertEquals(0, zeroTotal.total)
        assertEquals(1, zeroTotal.totalPages)
        assertEquals(1, zeroTotal.page)
        assertEquals(emptyList<LiveSubmission>(), zeroTotal.items)
    }

    @Test
    fun buildNewStoriesPageRespectsExplicitPageSize() {
        val result = LiteroticaApiClient.buildNewStoriesPage(
            submissions = emptyList(),
            requestedPage = 3,
            totalCount = 41,
            pageSize = 20,
        )
        assertEquals(3, result.totalPages)
        assertEquals(3, result.page)
        assertEquals(41, result.total)
    }

    @Test
    fun validatePageJumpAcceptsInRangeAsciiDigitsOnly() {
        val totalPages = 82664

        assertEquals(1, LiteroticaApiClient.validatePageJump("1", totalPages))
        assertEquals(5, LiteroticaApiClient.validatePageJump(" 5 ", totalPages))
        assertEquals(82664, LiteroticaApiClient.validatePageJump("82664", totalPages))
        assertEquals(5, LiteroticaApiClient.validatePageJump("005", totalPages))

        assertNull(LiteroticaApiClient.validatePageJump("", totalPages))
        assertNull(LiteroticaApiClient.validatePageJump("   ", totalPages))
        assertNull(LiteroticaApiClient.validatePageJump("0", totalPages))
        assertNull(LiteroticaApiClient.validatePageJump("-1", totalPages))
        assertNull(LiteroticaApiClient.validatePageJump("+1", totalPages))
        assertNull(LiteroticaApiClient.validatePageJump("abc", totalPages))
        assertNull(LiteroticaApiClient.validatePageJump("1.5", totalPages))
        assertNull(LiteroticaApiClient.validatePageJump("1 2", totalPages))
        assertNull(LiteroticaApiClient.validatePageJump("999999", totalPages))
        assertNull(LiteroticaApiClient.validatePageJump("123456789012345", totalPages))
        assertNull(LiteroticaApiClient.validatePageJump("١", totalPages))
    }

    @Test
    fun validatePageJumpTreatsNonPositiveTotalPagesAsOne() {
        assertEquals(1, LiteroticaApiClient.validatePageJump("1", 0))
        assertNull(LiteroticaApiClient.validatePageJump("2", 0))

        assertEquals(1, LiteroticaApiClient.validatePageJump("1", -5))
        assertNull(LiteroticaApiClient.validatePageJump("0", -5))
        assertNull(LiteroticaApiClient.validatePageJump("2", -5))
    }

    @Test
    fun stepPageClampsWithinBounds() {
        assertEquals(1, LiteroticaApiClient.stepPage(1, -1, 5))
        assertEquals(5, LiteroticaApiClient.stepPage(5, 1, 5))
        assertEquals(4, LiteroticaApiClient.stepPage(3, 1, 5))
        assertEquals(2, LiteroticaApiClient.stepPage(3, -1, 5))
        assertEquals(5, LiteroticaApiClient.stepPage(2, 100, 5))
        assertEquals(1, LiteroticaApiClient.stepPage(2, -100, 5))
        assertEquals(1, LiteroticaApiClient.stepPage(1, 1, 0))
        assertEquals(1, LiteroticaApiClient.stepPage(1, -1, -3))
    }
}
