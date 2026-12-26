package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderQuickSheetHelpersTest {

    private fun seriesItem(id: Int, slug: String = "part-$id") =
        LiveSeriesItem(id = id, title = "Part $id", slug = slug)

    private fun sampleSubmission(id: Int, slug: String = "story-$id") = LiveSubmission(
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
        isNew = false,
        writersPick = false,
        contestWinner = false,
        tags = emptyList(),
        series = null,
        type = "story",
    )

    @Test
    fun canonicalStoryUrlTrimsWhitespaceAndSlashes() {
        assertEquals("https://www.literotica.com/s/my-story", canonicalStoryUrl("my-story"))
        assertEquals("https://www.literotica.com/s/my-story", canonicalStoryUrl("  /my-story/  "))
        assertEquals("https://www.literotica.com/s/a/b", canonicalStoryUrl("/a/b/"))
    }

    @Test
    fun seriesWithOrderAndItemsResolvesPartsAndNext() {
        val items = listOf(seriesItem(11), seriesItem(22), seriesItem(33))
        val series = LiveSeriesInfo(
            id = 7,
            title = "Trilogy",
            url = "trilogy",
            order = listOf(11, 22, 33),
            items = items,
        )

        assertEquals(3, series.partCount)
        assertEquals(1, series.partNumberFor(11))
        assertEquals(2, series.partNumberFor(22))
        assertEquals(3, series.partNumberFor(33))
        assertNull(series.partNumberFor(99))

        assertEquals(items[1], series.nextPart(11))
        assertEquals(items[2], series.nextPart(22))
        assertNull(series.nextPart(33))
        assertNull(series.nextPart(99))
    }

    @Test
    fun seriesOrderUsesOrderNotItemsWhenTheyDiffer() {
        val items = listOf(seriesItem(22), seriesItem(11), seriesItem(33))
        val series = LiveSeriesInfo(
            id = 7,
            title = "Out of order",
            url = "out-of-order",
            order = listOf(11, 22, 33),
            items = items,
        )

        assertEquals(1, series.partNumberFor(11))
        assertEquals(seriesItem(22), series.nextPart(11))
        assertEquals(seriesItem(33), series.nextPart(22))
        assertNull(series.nextPart(33))
    }

    @Test
    fun seriesFallsBackToItemsWhenOrderIsEmpty() {
        val items = listOf(seriesItem(5), seriesItem(6))
        val series = LiveSeriesInfo(
            id = 8,
            title = "Items only",
            url = "items-only",
            order = emptyList(),
            items = items,
        )

        assertEquals(2, series.partCount)
        assertEquals(1, series.partNumberFor(5))
        assertEquals(2, series.partNumberFor(6))
        assertNull(series.partNumberFor(7))
        assertEquals(seriesItem(6), series.nextPart(5))
        assertNull(series.nextPart(6))
        assertNull(series.nextPart(7))
    }

    @Test
    fun seriesMissingItemsStillReportsOrderCountAndPartNumbers() {
        val series = LiveSeriesInfo(
            id = 9,
            title = "Order only",
            url = "order-only",
            order = listOf(101, 102),
        )

        assertEquals(2, series.partCount)
        assertEquals(1, series.partNumberFor(101))
        assertEquals(2, series.partNumberFor(102))
        assertNull(series.partNumberFor(103))
        assertNull(series.nextPart(101))
        assertNull(series.nextPart(102))
    }

    @Test
    fun seriesPartNumberFallsBackToItemsWhenIdMissingFromOrder() {
        val items = listOf(seriesItem(11), seriesItem(44))
        val series = LiveSeriesInfo(
            id = 10,
            title = "Mixed",
            url = "mixed",
            order = listOf(11),
            items = items,
        )

        assertEquals(1, series.partNumberFor(11))
        assertEquals(2, series.partNumberFor(44))
        assertNull(series.nextPart(44))
        assertNull(series.nextPart(11))
    }

    @Test
    fun copiedSubmissionForNextPartKeepsWorkIdConsistent() {
        val base = sampleSubmission(id = 10, slug = "base-story")
        val part = LiveSeriesItem(id = 20, title = "Next Story", slug = "next-story")

        val placeholder = base.copy(id = part.id, title = part.title, slug = part.slug)

        assertEquals(20, placeholder.id)
        assertEquals("Next Story", placeholder.title)
        assertEquals("next-story", placeholder.slug)
        assertEquals("lit:next-story", placeholder.workId)
        assertEquals("lit:base-story", base.workId)
    }
}
