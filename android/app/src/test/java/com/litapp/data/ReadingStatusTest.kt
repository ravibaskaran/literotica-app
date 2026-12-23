package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingStatusTest {

    @Test
    fun deriveReadingStatusFollowsCompletionThenPositionTimestamps() {
        assertEquals(ReadingStatus.Unread, deriveReadingStatus(null, null))
        assertEquals(
            ReadingStatus.Completed,
            deriveReadingStatus(StoredReadingMark("completed", "explicit", 100), 500),
        )
        assertEquals(
            ReadingStatus.Completed,
            deriveReadingStatus(StoredReadingMark("completed", "auto_end", 100), null),
        )
        assertEquals(
            ReadingStatus.Unread,
            deriveReadingStatus(StoredReadingMark("unread", "explicit", 100), null),
        )
        assertEquals(
            ReadingStatus.Unread,
            deriveReadingStatus(StoredReadingMark("unread", "explicit", 100), 100),
        )
        assertEquals(
            ReadingStatus.Unread,
            deriveReadingStatus(StoredReadingMark("unread", "explicit", 100), 50),
        )
        assertEquals(
            ReadingStatus.InProgress,
            deriveReadingStatus(StoredReadingMark("unread", "explicit", 100), 101),
        )
        assertEquals(ReadingStatus.InProgress, deriveReadingStatus(null, 10))
    }

    @Test
    fun estimateReadingMinutesUsesCredibleBoundsAndProgress() {
        assertNull(estimateReadingMinutes(0, 0.5))
        assertNull(estimateReadingMinutes(-10, null))
        assertEquals(
            ReadingEstimate(totalMinutes = 1, remainingMinutes = 1),
            estimateReadingMinutes(1, 0.0),
        )
        assertEquals(
            ReadingEstimate(totalMinutes = 10, remainingMinutes = 5),
            estimateReadingMinutes(2200, 0.5),
        )
        assertEquals(
            ReadingEstimate(totalMinutes = 10, remainingMinutes = 8),
            estimateReadingMinutes(2200, 0.25),
        )
        assertEquals(
            ReadingEstimate(totalMinutes = 10, remainingMinutes = 0),
            estimateReadingMinutes(2200, 1.0),
        )
        assertNull(estimateReadingMinutes(2200, 1.2)?.remainingMinutes)
        assertNull(estimateReadingMinutes(2200, -0.1)?.remainingMinutes)
        assertNull(estimateReadingMinutes(2200, null)?.remainingMinutes)
        assertEquals(10, estimateReadingMinutes(2200, Double.NaN)?.totalMinutes)
        assertNull(estimateReadingMinutes(2200, Double.NaN)?.remainingMinutes)
    }

    @Test
    fun labelsAndDetailTextsAreStable() {
        assertEquals("Unread", readingStatusLabel(ReadingStatus.Unread))
        assertEquals("In progress", readingStatusLabel(ReadingStatus.InProgress))
        assertEquals("Completed", readingStatusLabel(ReadingStatus.Completed))
        assertEquals(
            "In progress · 5 min left",
            readingStatusDetail(ReadingStatus.InProgress, ReadingEstimate(10, 5)),
        )
        assertEquals(
            "In progress",
            readingStatusDetail(ReadingStatus.InProgress, ReadingEstimate(10, null)),
        )
        assertEquals(
            "Unread · about 8 min",
            readingStatusDetail(ReadingStatus.Unread, ReadingEstimate(8, 8)),
        )
        assertEquals("Completed", readingStatusDetail(ReadingStatus.Completed, null))
        assertEquals("about 8 min", searchRowReadingText(ReadingStatus.Unread, ReadingEstimate(8, 8)))
        assertEquals(null, searchRowReadingText(ReadingStatus.Unread, null))
    }

    @Test
    fun partialIncompleteLabelsSuppressWholeWorkEstimatesAndCounts() {
        assertEquals(
            "In progress · loading",
            readingStatusDetail(ReadingStatus.InProgress, ReadingEstimate(10, 5), partialIncomplete = true),
        )
        assertEquals(
            "Unread",
            readingStatusDetail(ReadingStatus.Unread, ReadingEstimate(8, 8), partialIncomplete = true),
        )
        assertEquals(
            "In progress · loading",
            searchRowReadingText(ReadingStatus.InProgress, null, partialIncomplete = true),
        )
        assertNull(searchRowReadingText(ReadingStatus.Unread, ReadingEstimate(8, 8), partialIncomplete = true))
        assertEquals("1,000 words loaded", wordCountLabel("1,000", partialIncomplete = true))
        assertEquals("1,000 words", wordCountLabel("1,000", partialIncomplete = false))
    }

    @Test
    fun readingEstimateForStatusRequiresCredibleCountsAndProgress() {
        assertNull(readingEstimateForStatus(ReadingStatus.Unread, 0, null))
        assertNull(readingEstimateForStatus(ReadingStatus.InProgress, 0, 0.5))
        assertNull(readingEstimateForStatus(ReadingStatus.InProgress, -5, 0.5))
        assertNull(readingEstimateForStatus(ReadingStatus.Completed, 2200, 0.5))
        assertNull(readingEstimateForStatus(ReadingStatus.Unread, 2200, 0.5, partialIncomplete = true))

        val unread = readingEstimateForStatus(ReadingStatus.Unread, 2200, null)
        assertEquals(10, unread?.totalMinutes)
        assertNull(unread?.remainingMinutes)

        val inProgress = readingEstimateForStatus(ReadingStatus.InProgress, 2200, 0.25)
        assertEquals(10, inProgress?.totalMinutes)
        assertEquals(8, inProgress?.remainingMinutes)

        val clampedHigh = readingEstimateForStatus(ReadingStatus.InProgress, 2200, 1.5)
        assertEquals(10, clampedHigh?.totalMinutes)
        assertNull(clampedHigh?.remainingMinutes)

        val clampedLow = readingEstimateForStatus(ReadingStatus.InProgress, 2200, -0.25)
        assertEquals(10, clampedLow?.totalMinutes)
        assertNull(clampedLow?.remainingMinutes)

        val completeProgress = readingEstimateForStatus(ReadingStatus.InProgress, 2200, 1.0)
        assertEquals(0, completeProgress?.remainingMinutes)
    }

    @Test
    fun readingStateRowsDeriveStatusAndClampedProgress() {
        val completed = ReadingStateRow(
            workId = "lit:a",
            status = "completed",
            source = "explicit",
            markUpdatedAt = 100,
            positionUpdatedAt = 500,
            positionOrdinal = 0,
            positionBlockCount = 4,
        )
        assertEquals(ReadingStatus.Completed, readingStatusFromRow(completed))
        assertEquals(0.25, progressFraction(completed)!!, 0.0001)
        assertTrue(progressFraction(completed)!! in 0.0..1.0)

        val unreadAfterPosition = ReadingStateRow(
            workId = "lit:b",
            status = "unread",
            source = "explicit",
            markUpdatedAt = 200,
            positionUpdatedAt = 100,
            positionOrdinal = 1,
            positionBlockCount = 2,
        )
        assertEquals(ReadingStatus.Unread, readingStatusFromRow(unreadAfterPosition))
        assertEquals(1.0, progressFraction(unreadAfterPosition)!!, 0.0001)

        val positionOnly = ReadingStateRow(
            workId = "lit:c",
            positionUpdatedAt = 50,
            positionOrdinal = 3,
            positionBlockCount = 2,
        )
        assertEquals(ReadingStatus.InProgress, readingStatusFromRow(positionOnly))
        assertEquals(1.0, progressFraction(positionOnly)!!, 0.0001)

        val noPosition = ReadingStateRow(workId = "lit:d")
        assertEquals(ReadingStatus.Unread, readingStatusFromRow(noPosition))
        assertNull(progressFraction(noPosition))
        assertNull(progressFraction(positionOnly.copy(positionBlockCount = 0)))
        assertEquals(ReadingEstimate(10, 5), estimateReadingMinutes(2200, progressFraction(completed.copy(positionOrdinal = 0, positionBlockCount = 2))))
    }
}
