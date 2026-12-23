package com.litapp.core

import com.litapp.data.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesContinuationTest {

    private fun item(id: Int) = LiveSeriesItem(id = id, title = "Part $id", slug = "part-$id")

    private fun series(order: List<Int>, items: List<LiveSeriesItem>) = LiveSeriesInfo(
        id = 7,
        title = "Trilogy",
        url = "trilogy",
        order = order,
        items = items,
    )

    private fun statuses(vararg pairs: Pair<Int, ReadingStatus>): (String) -> ReadingStatus {
        val map = pairs.associate { (id, status) -> "lit:part-$id" to status }
        return { workId -> map[workId] ?: ReadingStatus.Unread }
    }

    @Test
    fun confirmedOrderYieldsDirectNextPart() {
        val s = series(listOf(1, 2, 3), listOf(item(1), item(2), item(3)))
        assertEquals(item(2), seriesNextPart(s, 1))
        assertEquals(item(3), seriesNextPart(s, 2))
        assertNull(seriesNextPart(s, 3))
        assertNull(seriesNextPart(s, 99))
        assertEquals(2, confirmedSeriesPartNumber(s, 2))
        assertNull(confirmedSeriesPartNumber(s, 99))
    }

    @Test
    fun unknownOrderDoesNotGuessFromItemOrder() {
        val s = series(emptyList(), listOf(item(5), item(6)))
        assertFalse(hasConfirmedSeriesOrder(s))
        assertNull(seriesNextPart(s, 5))
        assertNull(confirmedSeriesPartNumber(s, 5))
        val progress = seriesProgress(s, statuses(), emptySet(), currentId = 5)
        assertFalse(progress.confirmedOrder)
        assertTrue(progress.unknown)
        assertNull(progress.nextUnread)
        assertNull(progress.nextUnreadPartNumber)
        assertFalse(progress.complete)
        assertEquals(0, progress.partsTotal)
        assertTrue(progress.parts.isEmpty())
    }

    @Test
    fun missingPartStopsNextUnreadWithoutSkippingAhead() {
        val s = series(listOf(1, 2, 3), listOf(item(1), item(3)))
        assertNull(seriesNextPart(s, 1))
        val progress = seriesNextUnread(s, 1, statuses(1 to ReadingStatus.InProgress))
        assertNull(progress.nextUnread)
        assertNull(progress.nextUnreadPartNumber)
        assertEquals(2, progress.missingPartNumber)
        assertEquals(3, progress.partsTotal)
        assertFalse(progress.complete)
    }

    @Test
    fun nextUnreadSkipsCompletedPartsAfterCurrent() {
        val s = series(listOf(1, 2, 3, 4), listOf(item(1), item(2), item(3), item(4)))
        val progress = seriesNextUnread(
            s,
            currentId = 1,
            statusByWorkId = statuses(
                1 to ReadingStatus.Completed,
                2 to ReadingStatus.Completed,
                3 to ReadingStatus.InProgress,
                4 to ReadingStatus.Unread,
            ),
        )
        assertEquals(item(3), progress.nextUnread)
        assertEquals(3, progress.nextUnreadPartNumber)
        assertEquals(4, progress.partsTotal)
        assertEquals(2, progress.partsCompleted)
        assertEquals(3, progress.partsStarted)
        assertFalse(progress.complete)
        assertFalse(progress.unknown)
    }

    @Test
    fun currentInProgressIsExcludedFromNextUnread() {
        val s = series(listOf(1, 2), listOf(item(1), item(2)))
        val progress = seriesNextUnread(
            s,
            currentId = 1,
            statusByWorkId = statuses(1 to ReadingStatus.InProgress, 2 to ReadingStatus.Unread),
        )
        assertEquals(item(2), progress.nextUnread)
        assertEquals(2, progress.nextUnreadPartNumber)
    }

    @Test
    fun allCompletedSeriesIsComplete() {
        val s = series(listOf(1, 2), listOf(item(1), item(2)))
        val progress = seriesNextUnread(
            s,
            currentId = 2,
            statusByWorkId = statuses(1 to ReadingStatus.Completed, 2 to ReadingStatus.Completed),
        )
        assertNull(progress.nextUnread)
        assertTrue(progress.complete)
        assertEquals(2, progress.partsCompleted)
    }

    @Test
    fun currentNotInConfirmedOrderIsUnknown() {
        val s = series(listOf(1, 2), listOf(item(1), item(2), item(9)))
        assertNull(seriesNextPart(s, 9))
        val progress = seriesNextUnread(s, 9, statuses())
        assertTrue(progress.unknown)
        assertNull(progress.nextUnread)
        assertFalse(progress.complete)
    }

    @Test
    fun seriesDetailWithoutCurrentPicksFirstUnreadFromStart() {
        val s = series(listOf(1, 2, 3), listOf(item(1), item(2), item(3)))
        val progress = seriesNextUnread(
            s,
            currentId = null,
            statusByWorkId = statuses(
                1 to ReadingStatus.Completed,
                2 to ReadingStatus.InProgress,
                3 to ReadingStatus.Unread,
            ),
        )
        assertEquals(item(2), progress.nextUnread)
        assertEquals(2, progress.nextUnreadPartNumber)
        assertEquals(1, progress.partsCompleted)
    }

    @Test
    fun progressReportsSavedOfflineFlagsAndCounts() {
        val s = series(listOf(1, 2), listOf(item(1), item(2)))
        val progress = seriesProgress(
            s,
            statuses(1 to ReadingStatus.Completed, 2 to ReadingStatus.Unread),
            savedIds = setOf("lit:part-1"),
            currentId = null,
        )
        assertEquals(2, progress.partsTotal)
        assertEquals(1, progress.partsCompleted)
        assertEquals(1, progress.partsStarted)
        assertEquals(2, progress.parts.size)
        assertTrue(progress.parts[0].savedOffline)
        assertFalse(progress.parts[1].savedOffline)
        assertEquals(1, progress.parts[0].partNumber)
        assertEquals(2, progress.parts[1].partNumber)
        assertEquals(item(2), progress.nextUnread)
    }

    @Test
    fun progressDoesNotClaimCompleteWhenPartIsMissing() {
        val s = series(listOf(1, 2), listOf(item(1)))
        val progress = seriesProgress(
            s,
            statuses(1 to ReadingStatus.Completed),
            savedIds = emptySet(),
            currentId = null,
        )
        assertEquals(2, progress.partsTotal)
        assertEquals(1, progress.partsCompleted)
        assertEquals(2, progress.missingPartNumber)
        assertFalse(progress.complete)
        assertNull(progress.nextUnread)
    }

    @Test
    fun effectiveSeriesInfoKeepsConfirmedOrderFromEitherSource() {
        val embedded = LiveSeriesInfo(7, "Trilogy", "trilogy", listOf(1, 2), emptyList())
        val cached = LiveSeriesInfo(
            id = 7,
            title = "Trilogy",
            url = "trilogy",
            order = emptyList(),
            items = listOf(item(1), item(2)),
        )
        val merged = effectiveSeriesInfo(embedded, cached)
        assertEquals(listOf(1, 2), merged.order)
        assertEquals(2, merged.items.size)
        assertTrue(hasConfirmedSeriesOrder(merged))
    }
}
