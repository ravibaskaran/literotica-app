package com.litapp.listen

import com.litapp.data.Block
import com.litapp.data.Chapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenPlaybackPolicyTest {
    private fun playingState(
        status: ListenPlaybackStatus = ListenPlaybackStatus.Playing,
        segmentIndex: Int? = 4,
        confirmedSegmentIndex: Int? = 3,
    ) = ListenPlaybackState(
        status = status,
        workId = "work-1",
        revisionId = 7L,
        segmentIndex = segmentIndex,
        segmentOrdinal = 12L,
        segmentOffset = 33,
        confirmedSegmentIndex = confirmedSegmentIndex,
        routeKey = "google/online",
        attemptedRouteKeys = setOf("google/online", "google/local"),
        excludedRouteKeys = setOf("google/online"),
        lastFallbackReason = "Switched voice after engine failure.",
        message = "old message",
        follow = false,
        headphonesOnly = true,
    )

    // Timer

    @Test
    fun timerDurationMillisMinutesAndBoundaryNull() {
        assertEquals(5 * 60_000L, timerDurationMillis(ListenTimerOption.Minutes5))
        assertEquals(10 * 60_000L, timerDurationMillis(ListenTimerOption.Minutes10))
        assertEquals(15 * 60_000L, timerDurationMillis(ListenTimerOption.Minutes15))
        assertEquals(30 * 60_000L, timerDurationMillis(ListenTimerOption.Minutes30))
        assertEquals(45 * 60_000L, timerDurationMillis(ListenTimerOption.Minutes45))
        assertEquals(60 * 60_000L, timerDurationMillis(ListenTimerOption.Minutes60))
        assertNull(timerDurationMillis(ListenTimerOption.Off))
        assertNull(timerDurationMillis(ListenTimerOption.EndOfParagraph))
        assertNull(timerDurationMillis(ListenTimerOption.EndOfPage))
        assertNull(timerDurationMillis(ListenTimerOption.EndOfChapter))
    }

    @Test
    fun timerLabelsMatchOptions() {
        for (option in ListenTimerOption.entries) {
            assertEquals(option.label, timerLabel(option))
        }
        assertEquals("Off", timerLabel(ListenTimerOption.Off))
        assertEquals("5 min", timerLabel(ListenTimerOption.Minutes5))
        assertEquals("End of chapter", timerLabel(ListenTimerOption.EndOfChapter))
    }

    @Test
    fun formatTimerRemainingFormatsAndClamps() {
        assertEquals("0:00", formatTimerRemaining(0L))
        assertEquals("0:00", formatTimerRemaining(-250L))
        assertEquals("0:00", formatTimerRemaining(999L))
        assertEquals("0:01", formatTimerRemaining(1_000L))
        assertEquals("1:05", formatTimerRemaining(65_000L))
        assertEquals("12:05", formatTimerRemaining(12 * 60_000L + 5_000L))
        assertEquals("60:00", formatTimerRemaining(60 * 60_000L))
    }

    @Test
    fun timerStopBoundaryPerOption() {
        assertTrue(timerStopBoundary(ListenTimerOption.EndOfParagraph, true, false, false))
        assertFalse(timerStopBoundary(ListenTimerOption.EndOfParagraph, false, true, true))
        assertTrue(timerStopBoundary(ListenTimerOption.EndOfPage, false, true, false))
        assertFalse(timerStopBoundary(ListenTimerOption.EndOfPage, true, false, true))
        assertTrue(timerStopBoundary(ListenTimerOption.EndOfChapter, false, false, true))
        assertFalse(timerStopBoundary(ListenTimerOption.EndOfChapter, true, true, false))
        assertFalse(timerStopBoundary(ListenTimerOption.Off, true, true, true))
        assertFalse(timerStopBoundary(ListenTimerOption.Minutes10, true, true, true))
    }

    @Test
    fun startTimerMinuteSetsDeadlineAndRunning() {
        val timer = startTimer(ListenTimerOption.Minutes10, nowElapsedMs = 1_000L)
        assertEquals(ListenTimerOption.Minutes10, timer.option)
        assertEquals(601_000L, timer.deadlineElapsedMs)
        assertTrue(timer.running)
    }

    @Test
    fun startTimerOffAndBoundaryStates() {
        val off = startTimer(ListenTimerOption.Off, 500L)
        assertFalse(off.running)
        assertNull(off.deadlineElapsedMs)
        assertEquals(ListenTimerOption.Off, off.option)

        val boundary = startTimer(ListenTimerOption.EndOfChapter, 500L)
        assertTrue(boundary.running)
        assertNull(boundary.deadlineElapsedMs)
        assertEquals(ListenTimerOption.EndOfChapter, boundary.option)
    }

    @Test
    fun remainingTimerMillisCountsDownAndClampsAtZero() {
        val timer = startTimer(ListenTimerOption.Minutes5, nowElapsedMs = 1_000L)
        assertEquals(300_000L, remainingTimerMillis(timer, 1_000L))
        assertEquals(240_000L, remainingTimerMillis(timer, 61_000L))
        assertEquals(0L, remainingTimerMillis(timer, 301_000L))
        assertEquals(0L, remainingTimerMillis(timer, 999_000L))
        assertNull(remainingTimerMillis(startTimer(ListenTimerOption.EndOfPage, 0L), 10L))
        assertNull(remainingTimerMillis(startTimer(ListenTimerOption.Off, 0L), 10L))
        assertNull(remainingTimerMillis(stopTimer(timer), 10L))
    }

    @Test
    fun timerExpiredAtDeadlineNotBefore() {
        val timer = startTimer(ListenTimerOption.Minutes5, nowElapsedMs = 1_000L)
        assertFalse(timerExpired(timer, 300_999L))
        assertTrue(timerExpired(timer, 301_000L))
        assertTrue(timerExpired(timer, 400_000L))
        assertFalse(timerExpired(startTimer(ListenTimerOption.EndOfPage, 0L), 10_000_000L))
        assertFalse(timerExpired(startTimer(ListenTimerOption.Off, 0L), 10_000_000L))
    }

    @Test
    fun stopTimerResetsToOff() {
        val stopped = stopTimer(startTimer(ListenTimerOption.Minutes15, 50L))
        assertEquals(ListenTimerOption.Off, stopped.option)
        assertNull(stopped.deadlineElapsedMs)
        assertFalse(stopped.running)
    }

    @Test
    fun timerCanTickOnlyForRecoverableLiveStates() {
        for (live in listOf(
            ListenPlaybackStatus.Preparing,
            ListenPlaybackStatus.Playing,
            ListenPlaybackStatus.Paused,
            ListenPlaybackStatus.PausedForPrivacy,
            ListenPlaybackStatus.PausedForFocus,
            ListenPlaybackStatus.Gap,
            ListenPlaybackStatus.Exhausted,
            ListenPlaybackStatus.Failed,
        )) {
            assertTrue(live.name, timerCanTick(live))
        }
        assertFalse(timerCanTick(ListenPlaybackStatus.Idle))
        assertFalse(timerCanTick(ListenPlaybackStatus.Completed))
    }

    @Test
    fun chapterBoundaryRequiresLastSegmentOfFinalChapterBlock() {
        val chapter = Chapter(index = 0L, title = "Page 1", firstOrdinal = 0L, blockCount = 1L)
        val segments = segmentBlock(Block(0L, 0L, "First. Second."))
        assertEquals(2, segments.size)

        assertFalse(isLastSegmentOfChapterOrPage(segments[0], listOf(chapter)))
        assertTrue(isLastSegmentOfChapterOrPage(segments[1], listOf(chapter)))
        assertFalse(isLastSegmentOfChapterOrPage(segments[1], emptyList()))
        assertFalse(
            isLastSegmentOfChapterOrPage(
                segments[1],
                listOf(Chapter(index = 0L, title = "Empty", firstOrdinal = 0L, blockCount = 0L)),
            ),
        )
    }

    @Test
    fun failoverLeavesTimerUntouched() {
        val timer = startTimer(ListenTimerOption.Minutes10, nowElapsedMs = 2_000L)
        val decision = planFailover(
            orderedUsableRouteKeys = listOf("google/online", "google/local"),
            attemptedRouteKeys = setOf("google/online"),
            excludedRouteKeys = emptySet(),
            failedRouteKey = "google/online",
        )
        assertEquals("google/local", decision.nextRouteKey)
        assertEquals(602_000L, timer.deadlineElapsedMs)
        assertTrue(timer.running)
        assertFalse(timerExpired(timer, 601_999L))
        assertTrue(timerExpired(timer, 602_000L))
    }

    // Failover

    @Test
    fun segmentTimeoutMsDeterministicAndBounded() {
        assertEquals(6_000L, segmentTimeoutMs(0, 1f))
        assertEquals(6_000L, segmentTimeoutMs(-50, 1f))
        assertEquals(6_000L, segmentTimeoutMs(24, 1f))
        assertEquals(14_000L, segmentTimeoutMs(120, 1f))
        assertEquals(9_000L, segmentTimeoutMs(120, 2f))
        assertEquals(24_000L, segmentTimeoutMs(120, 0.5f))
    }

    @Test
    fun segmentTimeoutMsClampsRateAndLength() {
        assertEquals(24_000L, segmentTimeoutMs(120, 0f))
        assertEquals(8_000L, segmentTimeoutMs(120, 10f))
        assertEquals(14_000L, segmentTimeoutMs(120, Float.NaN))
        assertEquals(60_000L, segmentTimeoutMs(1_000_000, 1f))
        assertEquals(25_000L, segmentTimeoutMs(252, 1f))
    }

    @Test
    fun planFailoverPicksFirstUsableSkippingAttemptedExcludedAndFailed() {
        val decision = planFailover(
            orderedUsableRouteKeys = listOf("a", "b", "c", "d"),
            attemptedRouteKeys = setOf("b", "a"),
            excludedRouteKeys = setOf("c"),
            failedRouteKey = "a",
        )
        assertEquals("d", decision.nextRouteKey)
        assertFalse(decision.exhausted)
        assertFalse(decision.shouldPause)
    }

    @Test
    fun planFailoverExhaustsAfterOneAttemptPerCandidate() {
        val noneLeft = planFailover(
            orderedUsableRouteKeys = listOf("a", "b"),
            attemptedRouteKeys = setOf("a", "b"),
            excludedRouteKeys = setOf("a"),
            failedRouteKey = "b",
        )
        assertNull(noneLeft.nextRouteKey)
        assertTrue(noneLeft.exhausted)
        assertTrue(noneLeft.shouldPause)

        val empty = planFailover(emptyList(), emptySet(), emptySet(), "a")
        assertNull(empty.nextRouteKey)
        assertTrue(empty.exhausted)
        assertTrue(empty.shouldPause)

        val routes = listOf("a", "b", "c")
        val first = planFailover(routes, emptySet(), emptySet(), "a")
        assertEquals("b", first.nextRouteKey)

        val second = planFailover(routes, setOf("a", "b"), setOf("a"), "b")
        assertEquals("c", second.nextRouteKey)

        val third = planFailover(routes, setOf("a", "b", "c"), setOf("a", "b"), "c")
        assertTrue(third.exhausted)
        assertNull(third.nextRouteKey)

        val again = planFailover(routes, setOf("a", "b", "c"), setOf("a", "b", "c"), "a")
        assertTrue(again.exhausted)
        assertNull(again.nextRouteKey)
    }

    @Test
    fun planFailoverDoesNotMutateInputsOrClearExclusions() {
        val routes = listOf("a", "b", "c")
        val attempted = setOf("a")
        val excluded = setOf("b")
        val decision = planFailover(routes, attempted, excluded, failedRouteKey = "a")
        assertEquals("c", decision.nextRouteKey)
        assertEquals(setOf("a"), attempted)
        assertEquals(setOf("b"), excluded)

        val kept = planFailover(routes, setOf("a", "b"), setOf("b"), failedRouteKey = "a")
        assertEquals("c", kept.nextRouteKey)
    }

    @Test
    fun resetFailoverForUserRetryStartsFreshEpisode() {
        assertTrue(resetFailoverForUserRetry().isEmpty())
        val routes = listOf("a", "b")
        val fresh = planFailover(routes, resetFailoverForUserRetry(), resetFailoverForUserRetry(), "a")
        assertEquals("b", fresh.nextRouteKey)

        val retried = planFailover(routes, emptySet(), resetFailoverForUserRetry(), "a")
        assertEquals("b", retried.nextRouteKey)
        val otherFirst = planFailover(routes, emptySet(), emptySet(), "b")
        assertEquals("a", otherFirst.nextRouteKey)
    }

    @Test
    fun failoverReasonsAreSafeGenericText() {
        val fallback = planFailover(listOf("a", "b"), emptySet(), emptySet(), "a")
        val exhausted = planFailover(listOf("a"), emptySet(), emptySet(), "a")
        assertNotNull(fallback.reason)
        assertNotNull(exhausted.reason)
        assertTrue(fallback.reason!!.contains("voice"))
        assertTrue(exhausted.reason!!.contains("voice"))
    }

    // Route and audio policy

    @Test
    fun evaluateHeadphonesOnlyNotRequiredWhenDisabled() {
        assertEquals(
            HeadphonePolicyResult.NotRequired,
            evaluateHeadphonesOnly(false, AudioOutputState(false, true, true)),
        )
        assertEquals(
            HeadphonePolicyResult.NotRequired,
            evaluateHeadphonesOnly(false, AudioOutputState(true, false, false)),
        )
    }

    @Test
    fun evaluateHeadphonesOnlyAllowed() {
        assertEquals(
            HeadphonePolicyResult.Allowed,
            evaluateHeadphonesOnly(true, AudioOutputState(true, false, false)),
        )
        assertEquals(
            HeadphonePolicyResult.Allowed,
            evaluateHeadphonesOnly(true, AudioOutputState(true, true, false)),
        )
    }

    @Test
    fun evaluateHeadphonesOnlyBlockedUncertain() {
        assertEquals(
            HeadphonePolicyResult.BlockedUncertain,
            evaluateHeadphonesOnly(true, AudioOutputState(true, true, true)),
        )
        assertEquals(
            HeadphonePolicyResult.BlockedUncertain,
            evaluateHeadphonesOnly(true, AudioOutputState(false, false, true)),
        )
    }

    @Test
    fun evaluateHeadphonesOnlyBlockedNoHeadset() {
        assertEquals(
            HeadphonePolicyResult.BlockedNoHeadset,
            evaluateHeadphonesOnly(true, AudioOutputState(false, true, false)),
        )
        assertEquals(
            HeadphonePolicyResult.BlockedNoHeadset,
            evaluateHeadphonesOnly(true, AudioOutputState(false, false, false)),
        )
    }

    @Test
    fun routeLossRequiresPauseCases() {
        assertTrue(routeLossRequiresPause(true, AudioOutputState(false, true, false)))
        assertTrue(routeLossRequiresPause(true, AudioOutputState(true, true, true)))
        assertFalse(routeLossRequiresPause(true, AudioOutputState(true, false, false)))
        assertFalse(routeLossRequiresPause(false, AudioOutputState(false, true, false)))
        assertFalse(routeLossRequiresPause(false, AudioOutputState(true, true, true)))
    }

    @Test
    fun shouldPauseForFocusAllValues() {
        assertFalse(shouldPauseForFocus(FocusLoss.None))
        assertTrue(shouldPauseForFocus(FocusLoss.Transient))
        assertTrue(shouldPauseForFocus(FocusLoss.Permanent))
        assertTrue(shouldPauseForFocus(FocusLoss.Denied))
    }

    @Test
    fun focusActionLossAndDenial() {
        assertEquals(FocusAction.Pause, focusAction(FocusEvent.TransientLoss, currentlyPlaying = true))
        assertEquals(FocusAction.None, focusAction(FocusEvent.TransientLoss, currentlyPlaying = false))
        assertEquals(FocusAction.Pause, focusAction(FocusEvent.PermanentLoss, currentlyPlaying = true))
        assertEquals(FocusAction.DoNotStart, focusAction(FocusEvent.PermanentLoss, currentlyPlaying = false))
        assertEquals(FocusAction.Pause, focusAction(FocusEvent.Denial, currentlyPlaying = true))
        assertEquals(FocusAction.DoNotStart, focusAction(FocusEvent.Denial, currentlyPlaying = false))
        assertEquals(FocusAction.None, focusAction(FocusEvent.None, currentlyPlaying = true))
    }

    @Test
    fun focusActionGainNeverResumes() {
        assertEquals(FocusAction.Ignore, focusAction(FocusEvent.Gain, currentlyPlaying = false))
        assertEquals(FocusAction.Ignore, focusAction(FocusEvent.Gain, currentlyPlaying = true))
    }

    // Segment control and state transitions

    @Test
    fun nextControlSegmentBounds() {
        assertEquals(2, nextControlSegment(1, 1, 3))
        assertEquals(0, nextControlSegment(1, -1, 3))
        assertNull(nextControlSegment(0, -1, 3))
        assertNull(nextControlSegment(2, 1, 3))
        assertEquals(0, nextControlSegment(null, 1, 3))
        assertNull(nextControlSegment(null, -1, 3))
        assertNull(nextControlSegment(1, 0, 3))
        assertNull(nextControlSegment(1, 2, 3))
        assertNull(nextControlSegment(0, 1, 0))
        assertNull(nextControlSegment(0, 1, -1))
    }

    @Test
    fun shouldAdvanceAfterConfirmedRejectsStaleCallbacks() {
        val state = playingState(segmentIndex = 2)
        assertTrue(shouldAdvanceAfterConfirmed(state, 2, utteranceCurrent = true, generationCurrent = true))
        assertFalse(shouldAdvanceAfterConfirmed(state, 2, utteranceCurrent = false, generationCurrent = true))
        assertFalse(shouldAdvanceAfterConfirmed(state, 2, utteranceCurrent = true, generationCurrent = false))
        assertFalse(shouldAdvanceAfterConfirmed(state, 1, utteranceCurrent = true, generationCurrent = true))
    }

    @Test
    fun shouldAdvanceAfterConfirmedRequiresPlayingAndMatchingSegment() {
        val preparing = playingState(status = ListenPlaybackStatus.Preparing, segmentIndex = 2)
        assertFalse(shouldAdvanceAfterConfirmed(preparing, 2, true, true))

        val paused = playingState(status = ListenPlaybackStatus.Paused, segmentIndex = 2)
        assertFalse(shouldAdvanceAfterConfirmed(paused, 2, true, true))

        val noSegment = playingState(status = ListenPlaybackStatus.Playing, segmentIndex = null)
        assertFalse(shouldAdvanceAfterConfirmed(noSegment, 2, true, true))
    }

    @Test
    fun safeResumeSegmentIndexRepeatsUnconfirmed() {
        assertEquals(4, safeResumeSegmentIndex(confirmedSegmentIndex = 2, currentSegmentIndex = 4))
        assertEquals(3, safeResumeSegmentIndex(confirmedSegmentIndex = 2, currentSegmentIndex = null))
        assertEquals(1, safeResumeSegmentIndex(confirmedSegmentIndex = 0, currentSegmentIndex = null))
        assertNull(safeResumeSegmentIndex(confirmedSegmentIndex = null, currentSegmentIndex = null))
        assertNull(safeResumeSegmentIndex(confirmedSegmentIndex = -1, currentSegmentIndex = -1))
        assertEquals(0, safeResumeSegmentIndex(confirmedSegmentIndex = -1, currentSegmentIndex = 0))
    }

    @Test
    fun stateAfterStopPauseReasonsPreserveAnchor() {
        val base = playingState()
        for (reason in listOf(
            ListenPauseReason.User,
            ListenPauseReason.Timer,
            ListenPauseReason.RevisionChanged,
            ListenPauseReason.NetworkLost,
            ListenPauseReason.AccessLost,
        )) {
            val stopped = stateAfterStop(base, reason)
            assertEquals(ListenPlaybackStatus.Paused, stopped.status)
            assertEquals(reason, stopped.pauseReason)
            assertEquals(base.copy(status = stopped.status, pauseReason = reason, message = stopped.message), stopped)
            assertEquals(3, stopped.confirmedSegmentIndex)
            assertEquals(4, stopped.segmentIndex)
            assertEquals(base.attemptedRouteKeys, stopped.attemptedRouteKeys)
            assertEquals(base.excludedRouteKeys, stopped.excludedRouteKeys)
            assertEquals(base.lastFallbackReason, stopped.lastFallbackReason)
            assertEquals(base.follow, stopped.follow)
            assertEquals(base.headphonesOnly, stopped.headphonesOnly)
        }
    }

    @Test
    fun stateAfterStopPrivacyAndFocusStatuses() {
        val base = playingState()
        for (reason in listOf(ListenPauseReason.HeadphonesLost, ListenPauseReason.RouteUncertain)) {
            val stopped = stateAfterStop(base, reason)
            assertEquals(ListenPlaybackStatus.PausedForPrivacy, stopped.status)
            assertEquals(reason, stopped.pauseReason)
            assertEquals(3, stopped.confirmedSegmentIndex)
            assertEquals(4, stopped.segmentIndex)
        }
        for (reason in listOf(ListenPauseReason.FocusLost, ListenPauseReason.FocusDenied)) {
            val stopped = stateAfterStop(base, reason)
            assertEquals(ListenPlaybackStatus.PausedForFocus, stopped.status)
            assertEquals(reason, stopped.pauseReason)
            assertEquals(3, stopped.confirmedSegmentIndex)
            assertEquals(4, stopped.segmentIndex)
        }
    }

    @Test
    fun stateAfterStopGapAndExhausted() {
        val base = playingState()
        val gap = stateAfterStop(base, ListenPauseReason.Gap)
        assertEquals(ListenPlaybackStatus.Gap, gap.status)
        assertEquals(ListenPauseReason.Gap, gap.pauseReason)
        assertEquals(3, gap.confirmedSegmentIndex)
        assertEquals(4, gap.segmentIndex)

        val exhausted = stateAfterStop(base, ListenPauseReason.EngineExhausted)
        assertEquals(ListenPlaybackStatus.Exhausted, exhausted.status)
        assertEquals(ListenPauseReason.EngineExhausted, exhausted.pauseReason)
        assertEquals(3, exhausted.confirmedSegmentIndex)
        assertEquals(base.excludedRouteKeys, exhausted.excludedRouteKeys)
    }

    @Test
    fun stateAfterStopConsentRevokedIdleKeepsAnchor() {
        val base = playingState()
        val stopped = stateAfterStop(base, ListenPauseReason.ConsentRevoked)
        assertEquals(ListenPlaybackStatus.Idle, stopped.status)
        assertEquals(ListenPauseReason.ConsentRevoked, stopped.pauseReason)
        assertNull(stopped.segmentIndex)
        assertNull(stopped.segmentOrdinal)
        assertEquals(0, stopped.segmentOffset)
        assertEquals(3, stopped.confirmedSegmentIndex)
        assertEquals("work-1", stopped.workId)
        assertEquals(7L, stopped.revisionId)
        assertEquals("google/online", stopped.routeKey)
        assertFalse(stopped.follow)
        assertTrue(stopped.headphonesOnly)
    }

    @Test
    fun stateAfterStopContentInvalidatedClearsWorkFields() {
        val base = playingState()
        val stopped = stateAfterStop(base, ListenPauseReason.ContentInvalidated)
        assertEquals(ListenPlaybackStatus.Idle, stopped.status)
        assertEquals(ListenPauseReason.ContentInvalidated, stopped.pauseReason)
        assertNull(stopped.workId)
        assertEquals(0L, stopped.revisionId)
        assertNull(stopped.segmentIndex)
        assertNull(stopped.segmentOrdinal)
        assertEquals(0, stopped.segmentOffset)
        assertNull(stopped.confirmedSegmentIndex)
        assertNull(stopped.routeKey)
        assertTrue(stopped.attemptedRouteKeys.isEmpty())
        assertTrue(stopped.excludedRouteKeys.isEmpty())
        assertNull(stopped.lastFallbackReason)
        assertFalse(stopped.follow)
        assertTrue(stopped.headphonesOnly)
        assertNotNull(stopped.message)
    }

    @Test
    fun stateAfterStopSafeMessageFallback() {
        val base = playingState()
        val timed = stateAfterStop(base, ListenPauseReason.Timer)
        assertNotNull(timed.message)
        assertTrue(timed.message!!.contains("timer"))
        assertFalse(timed.message!!.contains("work-1"))

        val custom = stateAfterStop(base, ListenPauseReason.Timer, "Stopped.")
        assertEquals("Stopped.", custom.message)

        val user = stateAfterStop(base, ListenPauseReason.User)
        assertNull(user.message)
    }

    @Test
    fun privacyMessageGenericAndNoStoryText() {
        assertNull(privacyMessage(ListenPauseReason.User))
        for (reason in ListenPauseReason.entries) {
            if (reason == ListenPauseReason.User) continue
            val message = privacyMessage(reason)
            assertNotNull(message)
            assertTrue(message!!.isNotBlank())
            assertFalse(message.contains("<"))
            assertFalse(message.contains(">"))
            assertFalse(message.contains("work-1"))
        }
        assertTrue(privacyMessage(ListenPauseReason.Timer)!!.contains("timer"))
        assertTrue(privacyMessage(ListenPauseReason.HeadphonesLost)!!.contains("headphones"))
        assertTrue(privacyMessage(ListenPauseReason.RouteUncertain)!!.contains("route"))
        assertTrue(privacyMessage(ListenPauseReason.ConsentRevoked)!!.contains("consent"))
        assertTrue(privacyMessage(ListenPauseReason.EngineExhausted)!!.contains("voice"))
    }

    @Test
    fun stateFlagsActiveAndPaused() {
        assertTrue(ListenPlaybackState(status = ListenPlaybackStatus.Preparing).isActive)
        assertTrue(ListenPlaybackState(status = ListenPlaybackStatus.Playing).isActive)
        assertFalse(ListenPlaybackState(status = ListenPlaybackStatus.Paused).isActive)
        assertFalse(ListenPlaybackState(status = ListenPlaybackStatus.Idle).isActive)
        assertFalse(ListenPlaybackState(status = ListenPlaybackStatus.Completed).isActive)

        for (paused in listOf(
            ListenPlaybackStatus.Paused,
            ListenPlaybackStatus.PausedForPrivacy,
            ListenPlaybackStatus.PausedForFocus,
            ListenPlaybackStatus.Gap,
            ListenPlaybackStatus.Exhausted,
            ListenPlaybackStatus.Failed,
        )) {
            assertTrue(paused.name, ListenPlaybackState(status = paused).isPaused)
        }
        for (notPaused in listOf(
            ListenPlaybackStatus.Idle,
            ListenPlaybackStatus.Preparing,
            ListenPlaybackStatus.Playing,
            ListenPlaybackStatus.Completed,
        )) {
            assertFalse(notPaused.name, ListenPlaybackState(status = notPaused).isPaused)
        }
    }
}
