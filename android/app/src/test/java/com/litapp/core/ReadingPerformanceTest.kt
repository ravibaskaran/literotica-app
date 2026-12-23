package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingPerformanceTest {

    @Test
    fun medianHandlesOddEvenEmptyAndSingleValues() {
        assertNull(medianMillis(emptyList()))
        assertEquals(42L, medianMillis(listOf(42L)))
        assertEquals(20L, medianMillis(listOf(10L, 30L, 20L)))
        assertEquals(15L, medianMillis(listOf(10L, 20L)))
        assertEquals(11L, medianMillis(listOf(10L, 11L)))
        assertEquals(25L, medianMillis(listOf(100L, 10L, 20L, 30L)))
    }

    @Test
    fun summarizeReadingTimingsReportsCountAndMediansAndSkipsNullTotals() {
        val empty = summarizeReadingTimings(emptyList())
        assertEquals(0, empty.count)
        assertNull(empty.medianFirstParagraphMs)
        assertNull(empty.medianTotalReadyMs)

        val summary = summarizeReadingTimings(
            listOf(
                ReadingTimingSample(120L, 800L),
                ReadingTimingSample(90L, null),
                ReadingTimingSample(150L, 1200L),
            ),
        )
        assertEquals(3, summary.count)
        assertEquals(120L, summary.medianFirstParagraphMs)
        assertEquals(1000L, summary.medianTotalReadyMs)

        val allNullTotals = summarizeReadingTimings(
            listOf(ReadingTimingSample(80L), ReadingTimingSample(100L)),
        )
        assertEquals(2, allNullTotals.count)
        assertEquals(90L, allNullTotals.medianFirstParagraphMs)
        assertNull(allNullTotals.medianTotalReadyMs)
    }
}
