package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderQuickSheetHelpersTest {

    private fun seriesItem(id: Int, slug: String = "part-$id") =
        LiveSeriesItem(id = id, title = "Part $id", slug = slug)

    @Test
    fun canonicalStoryUrlTrimsWhitespaceAndSlashes() {
        assertEquals("https://www.literotica.com/s/my-story", canonicalStoryUrl("my-story"))
        assertEquals("https://www.literotica.com/s/my-story", canonicalStoryUrl("  /my-story/  "))
        assertEquals("https://www.literotica.com/s/a/b", canonicalStoryUrl("/a/b/"))
    }

    @Test
    fun seriesResolvesPartsAndNextFromOrderOrItemsFallback() {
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

        val outOfOrderItems = listOf(seriesItem(22), seriesItem(11), seriesItem(33))
        val outOfOrder = LiveSeriesInfo(
            id = 7,
            title = "Out of order",
            url = "out-of-order",
            order = listOf(11, 22, 33),
            items = outOfOrderItems,
        )
        assertEquals(1, outOfOrder.partNumberFor(11))
        assertEquals(seriesItem(22), outOfOrder.nextPart(11))
        assertEquals(seriesItem(33), outOfOrder.nextPart(22))
        assertNull(outOfOrder.nextPart(33))

        val itemsOnlyList = listOf(seriesItem(5), seriesItem(6))
        val itemsOnly = LiveSeriesInfo(
            id = 8,
            title = "Items only",
            url = "items-only",
            order = emptyList(),
            items = itemsOnlyList,
        )
        assertEquals(2, itemsOnly.partCount)
        assertEquals(1, itemsOnly.partNumberFor(5))
        assertEquals(2, itemsOnly.partNumberFor(6))
        assertNull(itemsOnly.partNumberFor(7))
        assertEquals(seriesItem(6), itemsOnly.nextPart(5))
        assertNull(itemsOnly.nextPart(6))
        assertNull(itemsOnly.nextPart(7))
    }

    @Test
    fun seriesWithoutCompleteItemsStillReportsOrderCountAndPartNumbers() {
        val orderOnly = LiveSeriesInfo(
            id = 9,
            title = "Order only",
            url = "order-only",
            order = listOf(101, 102),
        )
        assertEquals(2, orderOnly.partCount)
        assertEquals(1, orderOnly.partNumberFor(101))
        assertEquals(2, orderOnly.partNumberFor(102))
        assertNull(orderOnly.partNumberFor(103))
        assertNull(orderOnly.nextPart(101))
        assertNull(orderOnly.nextPart(102))

        val mixedItems = listOf(seriesItem(11), seriesItem(44))
        val mixed = LiveSeriesInfo(
            id = 10,
            title = "Mixed",
            url = "mixed",
            order = listOf(11),
            items = mixedItems,
        )
        assertEquals(1, mixed.partNumberFor(11))
        assertEquals(2, mixed.partNumberFor(44))
        assertNull(mixed.nextPart(44))
        assertNull(mixed.nextPart(11))
    }
}
