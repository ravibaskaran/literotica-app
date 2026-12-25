package com.litapp.core

import com.litapp.data.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesEndContinuationTest {

    private fun item(id: Int) = LiveSeriesItem(id = id, title = "Part $id", slug = "part-$id")

    private fun series(
        order: List<Int>,
        items: List<LiveSeriesItem> = order.map(::item),
    ) = LiveSeriesInfo(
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
    fun verifiedEndOffersNextKnownInstalmentInOrder() {
        val result = seriesEndContinuation(
            series = series(listOf(1, 2, 3)),
            currentId = 1,
            boundary = SeriesEndBoundary.VerifiedWorkEnd,
            statusForWorkId = statuses(),
            savedIds = setOf("lit:part-2"),
        )
        assertTrue(result.offer)
        assertEquals(SeriesEndReason.OfferNextPart, result.reason)
        assertNull(result.message)
        assertEquals(1, result.currentPartNumber)
        assertEquals(3, result.totalParts)
        val target = result.target
        assertNotNull(target)
        assertEquals("lit:part-2", target!!.workId)
        assertEquals(2, target.submissionId)
        assertEquals("Part 2", target.title)
        assertEquals("part-2", target.slug)
        assertEquals(2, target.partNumber)
        assertEquals(3, target.totalParts)
        assertTrue(target.savedOffline)
        assertFalse(target.manuallyUnread)
    }

    @Test
    fun completedNextPartsAreSkippedForNextUnreadInstalment() {
        val result = seriesEndContinuation(
            series = series(listOf(1, 2, 3, 4)),
            currentId = 1,
            boundary = SeriesEndBoundary.VerifiedWorkEnd,
            statusForWorkId = statuses(
                1 to ReadingStatus.Completed,
                2 to ReadingStatus.Completed,
                3 to ReadingStatus.InProgress,
            ),
        )
        assertTrue(result.offer)
        assertEquals("lit:part-3", result.target!!.workId)
        assertEquals(3, result.target!!.partNumber)
        assertEquals(4, result.target!!.totalParts)
        assertEquals(1, result.currentPartNumber)
    }

    @Test
    fun lastWorkAndAllRemainingCompletedReturnExplicitNoOffer() {
        val last = seriesEndContinuation(
            series = series(listOf(1, 2)),
            currentId = 2,
            boundary = SeriesEndBoundary.VerifiedWorkEnd,
            statusForWorkId = statuses(),
        )
        assertFalse(last.offer)
        assertEquals(SeriesEndReason.LastWork, last.reason)
        assertNull(last.target)
        assertEquals(2, last.currentPartNumber)
        assertEquals(2, last.totalParts)
        assertTrue(last.message!!.isNotBlank())

        val remainingDone = seriesEndContinuation(
            series = series(listOf(1, 2, 3)),
            currentId = 1,
            boundary = SeriesEndBoundary.VerifiedWorkEnd,
            statusForWorkId = statuses(
                2 to ReadingStatus.Completed,
                3 to ReadingStatus.Completed,
            ),
        )
        assertFalse(remainingDone.offer)
        assertEquals(SeriesEndReason.RemainingPartsCompleted, remainingDone.reason)
        assertNull(remainingDone.target)
        assertEquals(1, remainingDone.currentPartNumber)
        assertEquals(3, remainingDone.totalParts)
    }

    @Test
    fun gapBeforeNextPartStopsWithoutSkippingAhead() {
        val result = seriesEndContinuation(
            series = series(
                order = listOf(1, 2, 3),
                items = listOf(item(1), item(3)),
            ),
            currentId = 1,
            boundary = SeriesEndBoundary.VerifiedWorkEnd,
            statusForWorkId = statuses(),
        )
        assertFalse(result.offer)
        assertEquals(SeriesEndReason.GapBeforeNextPart, result.reason)
        assertNull(result.target)
        assertEquals(2, result.missingPartNumber)
        assertEquals(1, result.currentPartNumber)
        assertEquals(3, result.totalParts)
        assertTrue(result.message!!.isNotBlank())
    }

    @Test
    fun unknownOrderMissingSeriesAndCurrentPartReturnNoOffer() {
        val unknownOrder = seriesEndContinuation(
            series = series(emptyList(), listOf(item(1), item(2))),
            currentId = 1,
            boundary = SeriesEndBoundary.VerifiedWorkEnd,
            statusForWorkId = statuses(),
        )
        assertFalse(unknownOrder.offer)
        assertEquals(SeriesEndReason.SeriesOrderUnknown, unknownOrder.reason)
        assertNull(unknownOrder.target)

        val noSeries = seriesEndContinuation(
            series = null,
            currentId = 1,
            boundary = SeriesEndBoundary.VerifiedWorkEnd,
            statusForWorkId = statuses(),
        )
        assertFalse(noSeries.offer)
        assertEquals(SeriesEndReason.NotInSeries, noSeries.reason)

        val missingCurrent = seriesEndContinuation(
            series = series(listOf(1, 2)),
            currentId = 99,
            boundary = SeriesEndBoundary.VerifiedWorkEnd,
            statusForWorkId = statuses(),
        )
        assertFalse(missingCurrent.offer)
        assertEquals(SeriesEndReason.CurrentPartNotFound, missingCurrent.reason)
        assertNull(missingCurrent.target)
    }

    @Test
    fun manualUnreadIsRespectedAndNeverSkipped() {
        val staleStatuses = mutableMapOf(
            "lit:part-2" to ReadingStatus.Completed,
            "lit:part-3" to ReadingStatus.Unread,
        )
        val result = seriesEndContinuation(
            series = series(listOf(1, 2, 3)),
            currentId = 1,
            boundary = SeriesEndBoundary.VerifiedWorkEnd,
            statusForWorkId = { workId -> staleStatuses[workId] ?: ReadingStatus.Unread },
            manualUnreadWorkIds = setOf("lit:part-2"),
        )
        assertTrue(result.offer)
        assertEquals("lit:part-2", result.target!!.workId)
        assertEquals(2, result.target!!.partNumber)
        assertTrue(result.target!!.manuallyUnread)
        assertEquals(ReadingStatus.Completed, staleStatuses["lit:part-2"])
    }

    @Test
    fun notVerifiedEndAndPageBoundariesNeverOffer() {
        val fullSeries = series(listOf(1, 2))
        val notAtEnd = seriesEndContinuation(
            series = fullSeries,
            currentId = 1,
            boundary = SeriesEndBoundary.NotAtEnd,
            statusForWorkId = statuses(),
        )
        assertFalse(notAtEnd.offer)
        assertEquals(SeriesEndReason.NotAtVerifiedEnd, notAtEnd.reason)
        assertNull(notAtEnd.target)
        assertTrue(notAtEnd.message!!.isNotBlank())

        val displayPage = seriesEndContinuation(
            series = fullSeries,
            currentId = 1,
            boundary = SeriesEndBoundary.DisplayPageBoundary,
            statusForWorkId = statuses(),
        )
        assertFalse(displayPage.offer)
        assertEquals(SeriesEndReason.DisplayPageBoundary, displayPage.reason)
        assertNull(displayPage.target)

        val providerPage = seriesEndContinuation(
            series = fullSeries,
            currentId = 1,
            boundary = SeriesEndBoundary.ProviderPageBoundary,
            statusForWorkId = statuses(),
        )
        assertFalse(providerPage.offer)
        assertEquals(SeriesEndReason.ProviderPageBoundary, providerPage.reason)
        assertNull(providerPage.target)
    }

    @Test
    fun displayProviderPagesAndVerifiedWorkEndAreDistinct() {
        assertEquals(
            SeriesEndBoundary.VerifiedWorkEnd,
            seriesEndBoundary(
                partial = false,
                pagesDone = 0,
                pagesTotal = 0,
                blockCount = 10,
                visibleOrdinal = 9,
            ),
        )
        assertEquals(
            SeriesEndBoundary.DisplayPageBoundary,
            seriesEndBoundary(
                partial = false,
                pagesDone = 0,
                pagesTotal = 0,
                blockCount = 10,
                visibleOrdinal = 4,
                atDisplayPageEnd = true,
            ),
        )
        assertEquals(
            SeriesEndBoundary.NotAtEnd,
            seriesEndBoundary(
                partial = false,
                pagesDone = 0,
                pagesTotal = 0,
                blockCount = 10,
                visibleOrdinal = 4,
            ),
        )
        assertEquals(
            SeriesEndBoundary.ProviderPageBoundary,
            seriesEndBoundary(
                partial = true,
                pagesDone = 2,
                pagesTotal = 5,
                blockCount = 10,
                visibleOrdinal = 9,
            ),
        )
        assertEquals(
            SeriesEndBoundary.VerifiedWorkEnd,
            seriesEndBoundary(
                partial = true,
                pagesDone = 5,
                pagesTotal = 5,
                blockCount = 10,
                visibleOrdinal = 9,
            ),
        )
        assertEquals(
            SeriesEndBoundary.DisplayPageBoundary,
            seriesEndBoundary(
                partial = false,
                pagesDone = 0,
                pagesTotal = 0,
                blockCount = 10,
                visibleOrdinal = null,
                atDisplayPageEnd = true,
            ),
        )
    }

    @Test
    fun pageCountsNeverBecomeSeriesInstalments() {
        val singlePartSeries = series(
            order = listOf(1),
            items = listOf(item(1)),
        )
        val result = seriesEndContinuation(
            series = singlePartSeries,
            currentId = 1,
            boundary = seriesEndBoundary(
                partial = false,
                pagesDone = 5,
                pagesTotal = 5,
                blockCount = 100,
                visibleOrdinal = 99,
            ),
            statusForWorkId = statuses(),
        )
        assertFalse(result.offer)
        assertEquals(SeriesEndReason.LastWork, result.reason)
        assertNull(result.target)
        assertEquals(1, result.totalParts)
    }
}
