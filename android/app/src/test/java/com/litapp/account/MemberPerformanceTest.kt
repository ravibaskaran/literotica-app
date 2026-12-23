package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberPerformanceTest {
    @Test
    fun timingSummaryReportsMedianRangeSampleSizeAndFailures() {
        val summary = summarizeTimingRange(listOf(900L, 100L, 500L), failures = 2)
        assertEquals(3, summary.sampleSize)
        assertEquals(500L, summary.medianMs)
        assertEquals(100L, summary.minMs)
        assertEquals(900L, summary.maxMs)
        assertEquals(2, summary.failures)
        assertTrue(timingReportLine("account restore", summary).contains("n=3"))
        assertTrue(timingReportLine("account restore", summary).contains("failures=2"))
    }

    @Test
    fun emptyTimingReportDoesNotInventNumbers() {
        val summary = summarizeTimingRange(emptyList(), failures = 1)
        assertEquals(0, summary.sampleSize)
        assertNull(summary.medianMs)
        assertNull(summary.minMs)
        assertNull(summary.maxMs)
        assertTrue(timingReportLine("reader", summary).contains("median=n/a"))
    }

    @Test
    fun negativeTimingsClampAndEvenMedianAveragesMiddleValues() {
        val summary = summarizeTimingRange(listOf(-10L, 200L, 400L, 1000L))
        assertEquals(4, summary.sampleSize)
        assertEquals(300L, summary.medianMs)
        assertEquals(0L, summary.minMs)
        assertEquals(1000L, summary.maxMs)
    }

    @Test
    fun sectionRequestCountsAreSeparateAndBoundedToAddedFields() {
        val counts = MemberSectionRequestCounts(
            verificationChecks = 1,
            activityPages = 2,
            listIndexLoads = 1,
            listItemPages = 3,
        )
        assertEquals(7, counts.total)
        val line = requestReportLine("member", counts)
        assertTrue(line.contains("verification=1"))
        assertTrue(line.contains("activity=2"))
        assertTrue(line.contains("listIndex=1"))
        assertTrue(line.contains("listItems=3"))
    }

    @Test
    fun duplicateImplicitHydrationIsDetectedButExplicitRefreshIsAllowed() {
        val requests = listOf(
            "activity" to false,
            "activity" to false,
            "lists" to false,
            "lists" to true,
            "lists" to false,
        )
        assertEquals(2, duplicateSectionHydrationCount(requests))
        assertEquals(0, duplicateSectionHydrationCount(listOf("activity" to true, "activity" to true)))
    }
}
