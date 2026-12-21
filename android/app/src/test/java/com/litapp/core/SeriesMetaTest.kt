package com.litapp.core

import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class SeriesMetaTest {

    @Test
    fun seriesStateLabelMapsInProgressToActiveAndEverythingElseToComplete() {
        assertEquals("Active", seriesStateLabel("in_progress"))
        assertEquals("Active", seriesStateLabel(" IN_PROGRESS "))
        assertEquals("Complete", seriesStateLabel("completed"))
        assertEquals("Complete", seriesStateLabel("complete"))
        assertEquals("Complete", seriesStateLabel(""))
        assertEquals("Complete", seriesStateLabel(null))
        assertEquals("Complete", seriesStateLabel("draft"))
    }

    @Test
    fun buildLiveSeriesMetaTrimsStripsHtmlAndCoercesCounts() {
        val meta = buildLiveSeriesMeta(
            id = 495086439,
            title = "  The Wife Games  ",
            description = " <p>Hello &amp; <b>world</b></p> ",
            state = " in_progress ",
            createdAt = " 2026-03-26T06:46:25Z ",
            modifiedAt = "null",
            viewCount = "123",
            commentsCount = null,
            favoritesCount = 7,
            listsCount = -5,
            workCount = "12",
        )
        assertEquals(495086439, meta.id)
        assertEquals("The Wife Games", meta.title)
        assertEquals("Hello & world", meta.description)
        assertEquals("in_progress", meta.state)
        assertEquals("Active", meta.statusLabel)
        assertEquals("2026-03-26T06:46:25Z", meta.createdAt)
        assertEquals("", meta.modifiedAt)
        assertEquals(123, meta.viewCount)
        assertEquals(0, meta.commentsCount)
        assertEquals(7, meta.favoritesCount)
        assertEquals(0, meta.listsCount)
        assertEquals(12, meta.workCount)
    }

    @Test
    fun buildLiveSeriesMetaTreatsNullAndBlankStringsAsEmpty() {
        val meta = buildLiveSeriesMeta(
            id = 1,
            title = "null",
            description = "null",
            state = " ",
            createdAt = null,
            modifiedAt = "NULL",
            viewCount = null,
            commentsCount = "",
            favoritesCount = "abc",
            listsCount = 0,
            workCount = -1,
        )
        assertEquals("", meta.title)
        assertEquals("", meta.description)
        assertEquals("", meta.state)
        assertEquals("Complete", meta.statusLabel)
        assertEquals("", meta.createdAt)
        assertEquals("", meta.modifiedAt)
        assertEquals(0, meta.viewCount)
        assertEquals(0, meta.commentsCount)
        assertEquals(0, meta.favoritesCount)
        assertEquals(0, meta.listsCount)
        assertEquals(0, meta.workCount)
    }

    @Test
    fun formatSeriesDateParsesIsoAndFallsBackSafely() {
        assertEquals("Mar 26, 2026", formatSeriesDate("2026-03-26T06:46:25Z", ZoneOffset.UTC))
        assertEquals("Dec 17, 2026", formatSeriesDate(" 2026-12-17T06:00:00Z ", ZoneOffset.UTC))
        assertEquals("", formatSeriesDate("", ZoneOffset.UTC))
        assertEquals("", formatSeriesDate(null, ZoneOffset.UTC))
        assertEquals("", formatSeriesDate("null", ZoneOffset.UTC))
        assertEquals("2026-03-26", formatSeriesDate("2026-03-26", ZoneOffset.UTC))
        assertEquals("not-a-date", formatSeriesDate("  not-a-date  ", ZoneOffset.UTC))
    }

    @Test
    fun formatSeriesDateParsesLiveUsFormatWithOptionalSeconds() {
        assertEquals("Jul 26, 2026", formatSeriesDate("07/26/2026 10:44:08", ZoneOffset.UTC))
        assertEquals("Jul 6, 2026", formatSeriesDate("7/6/2026 9:05", ZoneOffset.UTC))
        assertEquals("Jul 26, 2026", formatSeriesDate(" 07/26/2026 10:44:08 ", ZoneOffset.UTC))
        assertEquals("07/26/2026 10:44:08 extra", formatSeriesDate("07/26/2026 10:44:08 extra", ZoneOffset.UTC))
    }
}
