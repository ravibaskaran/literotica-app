package com.litapp.core

import com.litapp.data.ReadingStateRow
import com.litapp.data.ReadingStatus
import com.litapp.data.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

private fun utcMillis(year: Int, month: Int, day: Int): Long =
    LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

class ReadingInsightsPolicyTest {

    private fun work(
        id: String = "lit:a",
        title: String = "Story A",
        author: String = "Author A",
        category: String = "Romance",
        wordCount: Long = 4400L,
        partial: Boolean = false,
    ) = Work(
        id = id,
        coverKey = "cover",
        title = title,
        author = author,
        category = category,
        contentType = "story",
        wordCount = wordCount,
        blockCount = 20,
        chapterCount = 2,
        revisionId = 1L,
        partial = partial,
    )

    private fun sessionsState(
        sessions: List<ReadingSession>,
        enabled: Boolean = true,
    ) = ReadingInsightsState(enabled = enabled, sessions = sessions)

    private fun session(
        workId: String = "lit:cal",
        startedWallMs: Long = utcMillis(2026, 1, 5),
        activeMs: Long = 60_000L,
        estimatedWords: Long = 200L,
    ) = ReadingSession(
        workId = workId,
        startedWallMs = startedWallMs,
        endedWallMs = startedWallMs + activeMs,
        activeMs = activeMs,
        estimatedWords = estimatedWords,
    )

    private fun calibratedState(): ReadingInsightsState = sessionsState(
        List(5) { index ->
            session(startedWallMs = utcMillis(2026, 1, 5) + index * 86_400_000L)
        },
    )

    @Test
    fun insightsAreOptInAndDisabledStateRecordsNothing() {
        val initial = ReadingInsightsState()
        assertFalse(initial.enabled)

        val ignoredBegin = beginReadingSession(initial, "lit:a", 0L, utcMillis(2026, 1, 5))
        assertEquals(initial, ignoredBegin)
        val ignoredEnd = endReadingSession(ignoredBegin, "lit:a", 60_000L, utcMillis(2026, 1, 5))
        assertEquals(initial, ignoredEnd)

        val disabledSummary = buildReadingInsightsSummary(initial, mapOf("lit:a" to insightsWork(work())))
        assertFalse(disabledSummary.enabled)
        assertEquals(0, disabledSummary.sessionCount)
        assertEquals(0L, disabledSummary.activeMs)
        assertEquals(ReadingTimeSource.Fallback, readingPace(initial).source)
        assertEquals(FALLBACK_READING_WORDS_PER_MINUTE, readingPace(initial).wordsPerMinute, 0.0001)

        val enabled = setReadingInsightsEnabled(initial, true)
        assertTrue(enabled.enabled)
        var state = beginReadingSession(enabled, "lit:a", 0L, utcMillis(2026, 1, 5), startProgressFraction = 0.0)
        state = recordReaderActivity(state, "lit:a", 60_000L)
        state = endReadingSession(
            state,
            "lit:a",
            60_000L,
            utcMillis(2026, 1, 5),
            endProgressFraction = 0.5,
            wordCount = 1000L,
        )
        assertEquals(1, state.sessions.size)
        assertEquals(1000L / 2, state.sessions.single().estimatedWords)
        val summary = buildReadingInsightsSummary(state, mapOf("lit:a" to insightsWork(work())))
        assertTrue(summary.enabled)
        assertEquals(60_000L, summary.activeMs)
        assertEquals(500L, summary.estimatedWords)
        assertEquals(1, summary.sessionCount)
    }

    @Test
    fun activeTimeExcludesIdleBackgroundAndDuplicateOpens() {
        val startWall = utcMillis(2026, 1, 5)
        var state = ReadingInsightsState(enabled = true)
        state = beginReadingSession(state, "lit:a", 0L, startWall, startProgressFraction = 0.0)
        val duplicateOpen = beginReadingSession(state, "lit:a", 5_000L, startWall + 5_000L)
        assertEquals(state, duplicateOpen)
        assertEquals(1, duplicateOpen.openSessions.size)

        state = recordReaderActivity(state, "lit:a", 30_000L)
        // A monotonic timestamp going backwards must never subtract time.
        state = recordReaderActivity(state, "lit:a", 10_000L)
        // A gap longer than the idle timeout is excluded.
        state = recordReaderActivity(state, "lit:a", 30_000L + 90_000L)
        // Pausing accounts for active time up to the pause, then stops.
        state = pauseReadingSession(state, "lit:a", 130_000L)
        // Background time is not counted even after returning to the foreground.
        state = resumeReadingSession(state, "lit:a", 630_000L)
        state = recordReaderActivity(state, "lit:a", 650_000L)
        state = endReadingSession(
            state,
            "lit:a",
            660_000L,
            startWall,
            endProgressFraction = 0.25,
            wordCount = 4000L,
        )
        assertEquals(1, state.sessions.size)
        val session = state.sessions.single()
        assertEquals(70_000L, session.activeMs)
        assertEquals(1000L, session.estimatedWords)
        assertTrue(state.openSessions.isEmpty())

        // Reopening after an ended session starts a fresh session instead of overlapping the first.
        state = beginReadingSession(state, "lit:a", 700_000L, startWall + 700_000L)
        state = recordReaderActivity(state, "lit:a", 720_000L)
        state = endReadingSession(state, "lit:a", 720_000L, startWall + 720_000L)
        assertEquals(2, state.sessions.size)
        assertEquals(20_000L, state.sessions.last().activeMs)
        assertEquals(90_000L, state.sessions.sumOf { it.activeMs })
    }

    @Test
    fun clockChangesDoNotCorruptMonotonicActiveTimeOrPeriodBuckets() {
        val startWall = utcMillis(2026, 1, 7)
        var state = ReadingInsightsState(enabled = true)
        state = beginReadingSession(state, "lit:a", 1_000_000L, startWall, startProgressFraction = 0.0)
        state = recordReaderActivity(state, "lit:a", 1_060_000L)
        state = endReadingSession(
            state,
            "lit:a",
            1_120_000L,
            startWall - 3_600_000L,
            endProgressFraction = 0.5,
            wordCount = 1000L,
        )
        val session = state.sessions.single()
        assertEquals(120_000L, session.activeMs)
        assertEquals(500L, session.estimatedWords)
        assertEquals(startWall, session.startedWallMs)
        assertEquals(startWall + 120_000L, session.endedWallMs)

        val works = mapOf("lit:a" to insightsWork(work("lit:a")))
        val summary = buildReadingInsightsSummary(state, works, zoneOffsetMinutes = 0)
        assertEquals(120_000L, summary.activeMs)
        assertEquals(500L, summary.estimatedWords)
        assertEquals(listOf("2026-W02"), summary.weekly.map { it.key })
        assertEquals(listOf("2026-01"), summary.monthly.map { it.key })
        assertEquals(120_000L, summary.weekly.single().activeMs)
        assertEquals(500L, summary.weekly.single().estimatedWords)
    }

    @Test
    fun summaryAggregatesCompletedWorksAuthorsCategoriesAndPeriods() {
        val state = sessionsState(
            listOf(
                session("lit:a", utcMillis(2026, 1, 7), 60_000L, 1000L),
                session("lit:a", utcMillis(2026, 1, 8), 120_000L, 2000L),
                session("lit:b", utcMillis(2026, 2, 3), 30_000L, 500L),
            ),
        )
        val works = mapOf(
            "lit:a" to InsightsWork("lit:a", "Story A", "Alice", "Romance", 5000L, ReadingStatus.Completed, 1.0, true),
            "lit:b" to InsightsWork("lit:b", "Story B", "Bob", "Drama", 3000L, ReadingStatus.InProgress, 0.5, true),
            "lit:c" to InsightsWork("lit:c", "Story C", "Alice", "Romance", 2000L, ReadingStatus.Completed, 1.0, true),
            "lit:d" to InsightsWork("lit:d", "Story D", "Dana", "Drama", 1000L, ReadingStatus.Unread, null, true),
        )
        val summary = buildReadingInsightsSummary(state, works, zoneOffsetMinutes = 0)
        assertTrue(summary.enabled)
        assertEquals(210_000L, summary.activeMs)
        assertEquals(3500L, summary.estimatedWords)
        assertEquals(3, summary.sessionCount)
        assertEquals(listOf("Story A", "Story C"), summary.completedWorks.map { it.title })

        assertEquals(listOf("2026-W02", "2026-W06"), summary.weekly.map { it.key })
        assertEquals(180_000L, summary.weekly.first().activeMs)
        assertEquals(3000L, summary.weekly.first().estimatedWords)
        assertEquals(2, summary.weekly.first().sessionCount)
        assertEquals(1, summary.weekly.first().workCount)
        assertEquals(listOf("2026-01", "2026-02"), summary.monthly.map { it.key })
        assertEquals(180_000L, summary.monthly.first().activeMs)
        assertEquals(30_000L, summary.monthly.last().activeMs)

        assertEquals(listOf("Alice", "Bob"), summary.authors.map { it.author })
        val alice = summary.authors.first()
        assertEquals(180_000L, alice.activeMs)
        assertEquals(3000L, alice.estimatedWords)
        assertEquals(2, alice.sessionCount)
        assertEquals(2, alice.completedWorks)
        val bob = summary.authors.last()
        assertEquals(30_000L, bob.activeMs)
        assertEquals(500L, bob.estimatedWords)
        assertEquals(1, bob.sessionCount)
        assertEquals(0, bob.completedWorks)

        assertEquals(listOf("Romance", "Drama"), summary.categories.map { it.category })
        assertEquals(2, summary.categories.first().completedWorks)
        assertEquals(1, summary.categories.last().sessionCount)
    }

    @Test
    fun explicitUnreadClearsCompletionAndQueueProgress() {
        val row = ReadingStateRow(
            workId = "lit:a",
            status = "unread",
            source = "explicit",
            markUpdatedAt = 200L,
            positionUpdatedAt = 100L,
            positionOrdinal = 1L,
            positionBlockCount = 2L,
        )
        val unreadWork = insightsWork(work("lit:a"), row)
        assertEquals(ReadingStatus.Unread, unreadWork.status)
        assertEquals(1.0, unreadWork.progressFraction ?: -1.0, 0.0001)

        val state = sessionsState(
            listOf(session("lit:a", utcMillis(2026, 1, 7), 60_000L, 200L)),
        )
        val summary = buildReadingInsightsSummary(state, mapOf("lit:a" to unreadWork))
        assertTrue(summary.completedWorks.isEmpty())

        val estimate = queueTimeEstimates(listOf(unreadWork), state).single()
        assertEquals(ReadingStatus.Unread, estimate.status)
        assertNotNull(estimate.totalMinutes)
        assertEquals(estimate.totalMinutes, estimate.remainingMinutes)

        val newerPosition = row.copy(positionUpdatedAt = 300L)
        assertEquals(ReadingStatus.InProgress, insightsWork(work("lit:a"), newerPosition).status)

        val completedRow = row.copy(status = "completed", markUpdatedAt = 400L)
        assertEquals(ReadingStatus.Completed, insightsWork(work("lit:a"), completedRow).status)
        val completedSummary = buildReadingInsightsSummary(state, mapOf("lit:a" to insightsWork(work("lit:a"), completedRow)))
        assertEquals(listOf("lit:a"), completedSummary.completedWorks.map { it.workId })
    }

    @Test
    fun paceCalibrationNeedsSufficientValidSamplesAndIgnoresOutliers() {
        assertEquals(200.0, paceSampleWordsPerMinute(60_000L, 200L) ?: 0.0, 0.0001)
        assertNull(paceSampleWordsPerMinute(29_999L, 200L))
        assertNull(paceSampleWordsPerMinute(MAX_PACE_SAMPLE_ACTIVE_MS + 1L, 200L))
        assertNull(paceSampleWordsPerMinute(60_000L, 0L))
        assertNull(paceSampleWordsPerMinute(60_000L, -5L))
        assertNull(paceSampleWordsPerMinute(60_000L, 10_000L))
        assertNull(paceSampleWordsPerMinute(60_000L, 10L))

        val sparse = sessionsState(List(MIN_CALIBRATION_SAMPLES - 1) { session() })
        assertNull(calibratedWordsPerMinute(sparse))
        assertEquals(ReadingTimeSource.Fallback, readingPace(sparse).source)

        val disabled = calibratedState().copy(enabled = false)
        assertNull(calibratedWordsPerMinute(disabled))
        assertEquals(ReadingTimeSource.Fallback, readingPace(disabled).source)

        val oneInvalid = sessionsState(
            List(MIN_CALIBRATION_SAMPLES - 1) { session() } + session(activeMs = 10_000L, estimatedWords = 200L),
        )
        assertNull(calibratedWordsPerMinute(oneInvalid))

        val calibrated = calibratedState()
        assertEquals(200.0, calibratedWordsPerMinute(calibrated) ?: 0.0, 0.0001)
        val pace = readingPace(calibrated)
        assertEquals(ReadingTimeSource.Calibrated, pace.source)
        assertEquals(200.0, pace.wordsPerMinute, 0.0001)

        val withOutlier = sessionsState(
            calibrated.sessions + session(activeMs = 60_000L, estimatedWords = 590L),
        )
        assertEquals(200.0, calibratedWordsPerMinute(withOutlier) ?: 0.0, 0.0001)

        val tooManyOutliers = sessionsState(
            calibrated.sessions + session(activeMs = 60_000L, estimatedWords = 590L) +
                session(activeMs = 60_000L, estimatedWords = 590L),
        )
        // Still enough inliers (5) after removing the two 590 WPM samples.
        assertEquals(200.0, calibratedWordsPerMinute(tooManyOutliers) ?: 0.0, 0.0001)
    }

    @Test
    fun estimatesUseCalibratedPaceOnlyWithValidSamplesAndFallbackOtherwise() {
        val calibrated = calibratedState()
        val calibratedEstimate = estimateReadingTime(4400L, 0.5, calibrated)
        assertNotNull(calibratedEstimate)
        assertEquals(22, calibratedEstimate!!.totalMinutes)
        assertEquals(11, calibratedEstimate.remainingMinutes)
        assertEquals(ReadingTimeSource.Calibrated, calibratedEstimate.source)
        assertEquals(200.0, calibratedEstimate.wordsPerMinute, 0.0001)

        val sparse = sessionsState(List(2) { session() })
        val fallbackEstimate = estimateReadingTime(4400L, 0.5, sparse)
        assertNotNull(fallbackEstimate)
        assertEquals(20, fallbackEstimate!!.totalMinutes)
        assertEquals(10, fallbackEstimate.remainingMinutes)
        assertEquals(ReadingTimeSource.Fallback, fallbackEstimate.source)
        assertEquals(220.0, fallbackEstimate.wordsPerMinute, 0.0001)

        val disabledFallback = estimateReadingTime(4400L, 0.5, calibrated.copy(enabled = false))
        assertNotNull(disabledFallback)
        assertEquals(ReadingTimeSource.Fallback, disabledFallback!!.source)
        assertEquals(20, disabledFallback.totalMinutes)

        assertNull(estimateReadingTime(4400L, 0.5, calibrated, totalComplete = false))
        assertNull(estimateReadingTime(0L, 0.5, calibrated))
        assertNull(estimateReadingTimeForStatus(ReadingStatus.Completed, 4400L, 0.5, calibrated))

        val unread = estimateReadingTimeForStatus(ReadingStatus.Unread, 4400L, 0.5, calibrated)
        assertNotNull(unread)
        assertEquals(22, unread!!.totalMinutes)
        assertNull(unread.remainingMinutes)

        val inProgress = estimateReadingTimeForStatus(ReadingStatus.InProgress, 4400L, 0.25, calibrated)
        assertNotNull(inProgress)
        assertEquals(22, inProgress!!.totalMinutes)
        assertEquals(17, inProgress.remainingMinutes)

        val invalidProgress = estimateReadingTime(4400L, Double.NaN, calibrated)
        assertNotNull(invalidProgress)
        assertEquals(22, invalidProgress!!.totalMinutes)
        assertNull(invalidProgress.remainingMinutes)
    }

    @Test
    fun queueEstimatesAreHonestAboutUnknownsAndUseSharedFallback() {
        val calibrated = calibratedState()
        val unread = InsightsWork("lit:unread", "Unread", "A", "C", 4400L, ReadingStatus.Unread, 0.75, true)
        val inProgress = InsightsWork("lit:progress", "Progress", "A", "C", 4400L, ReadingStatus.InProgress, 0.5, true)
        val partial = InsightsWork("lit:partial", "Partial", "A", "C", 1000L, ReadingStatus.Unread, null, false)
        val completed = InsightsWork("lit:done", "Done", "A", "C", 4400L, ReadingStatus.Completed, 1.0, true)
        val queue = listOf(unread, inProgress, partial, completed)

        val estimates = queueTimeEstimates(queue, calibrated)
        assertEquals(listOf("lit:unread", "lit:progress", "lit:partial", "lit:done"), estimates.map { it.workId })
        val unreadEstimate = estimates[0]
        assertEquals(22, unreadEstimate.totalMinutes)
        assertEquals(22, unreadEstimate.remainingMinutes)
        assertEquals(ReadingTimeSource.Calibrated, unreadEstimate.source)
        val progressEstimate = estimates[1]
        assertEquals(22, progressEstimate.totalMinutes)
        assertEquals(11, progressEstimate.remainingMinutes)
        val partialEstimate = estimates[2]
        assertNull(partialEstimate.totalMinutes)
        assertNull(partialEstimate.remainingMinutes)
        assertEquals(ReadingTimeSource.Unavailable, partialEstimate.source)
        assertFalse(partialEstimate.totalComplete)
        val completedEstimate = estimates[3]
        assertNull(completedEstimate.totalMinutes)
        assertNull(completedEstimate.remainingMinutes)
        assertEquals(ReadingTimeSource.Unavailable, completedEstimate.source)

        val fallbackEstimates = queueTimeEstimates(queue.take(2), calibrated.copy(enabled = false))
        assertEquals(20, fallbackEstimates[0].totalMinutes)
        assertEquals(20, fallbackEstimates[0].remainingMinutes)
        assertEquals(20, fallbackEstimates[1].totalMinutes)
        assertEquals(10, fallbackEstimates[1].remainingMinutes)
        assertEquals(ReadingTimeSource.Fallback, fallbackEstimates[0].source)
        assertEquals(ReadingTimeSource.Fallback, fallbackEstimates[1].source)

        val partialWork = insightsWork(work("lit:partial", partial = true))
        assertFalse(partialWork.totalComplete)
        val partialFromWork = queueTimeEstimates(listOf(partialWork), calibrated).single()
        assertNull(partialFromWork.totalMinutes)
        assertFalse(partialFromWork.totalComplete)
    }

    @Test
    fun resetDisableAndDeletionControlLocalData() {
        var state = ReadingInsightsState(enabled = true)
        state = beginReadingSession(state, "lit:a", 0L, utcMillis(2026, 1, 5), startProgressFraction = 0.0)
        state = recordReaderActivity(state, "lit:a", 60_000L)
        state = endReadingSession(
            state,
            "lit:a",
            60_000L,
            utcMillis(2026, 1, 5),
            endProgressFraction = 0.5,
            wordCount = 4400L,
        )
        state = beginReadingSession(state, "lit:b", 100_000L, utcMillis(2026, 1, 6), startProgressFraction = 0.0)
        state = recordReaderActivity(state, "lit:b", 160_000L)
        state = endReadingSession(
            state,
            "lit:b",
            160_000L,
            utcMillis(2026, 1, 6),
            endProgressFraction = 0.25,
            wordCount = 4400L,
        )
        assertEquals(2, state.sessions.size)

        val disabled = disableReadingInsights(state)
        assertFalse(disabled.enabled)
        assertEquals(2, disabled.sessions.size)
        assertTrue(disabled.openSessions.isEmpty())
        val afterDisabledBegin = beginReadingSession(disabled, "lit:c", 200_000L, utcMillis(2026, 1, 7))
        assertEquals(disabled, afterDisabledBegin)
        assertFalse(buildReadingInsightsSummary(afterDisabledBegin, emptyMap()).enabled)

        val deletedWork = deleteReadingInsightsForWork(state, "lit:a")
        assertEquals(listOf("lit:b"), deletedWork.sessions.map { it.workId })
        assertTrue(deletedWork.enabled)

        val reset = resetReadingInsights(state)
        assertTrue(reset.enabled)
        assertTrue(reset.sessions.isEmpty())
        assertTrue(reset.openSessions.isEmpty())

        val deletedAll = deleteAllReadingInsights(state)
        assertFalse(deletedAll.enabled)
        assertTrue(deletedAll.sessions.isEmpty())
        assertTrue(deletedAll.openSessions.isEmpty())
        assertEquals(ReadingTimeSource.Fallback, readingPace(deletedAll).source)
    }
}
