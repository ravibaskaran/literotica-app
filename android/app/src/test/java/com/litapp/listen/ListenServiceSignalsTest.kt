package com.litapp.listen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenServiceSignalsTest {
    @Test
    fun readyIsScopedToCurrentStartTokenAndFiresOnce() {
        val gate = ListenServiceSignalGate()
        var readyCount = 0
        val failures = mutableListOf<String?>()
        val first = gate.beginStart({ readyCount += 1 }, { failures += it })
        assertEquals(1L, first)
        assertTrue(gate.acceptsAction(first))
        assertTrue(gate.ready(first))
        assertEquals(1, readyCount)
        assertEquals(ListenServiceSignalGate.Phase.Ready, gate.currentPhase)
        assertFalse(gate.ready(first))
        assertEquals(1, readyCount)

        val second = gate.beginStart({ readyCount += 10 }, { failures += it })
        assertEquals(2L, second)
        assertFalse(gate.ready(first))
        assertFalse(gate.failed(first, "old failure"))
        assertEquals(1, readyCount)
        assertTrue(failures.isEmpty())
        assertTrue(gate.ready(second))
        assertEquals(11, readyCount)
    }

    @Test
    fun failureCallbackStaysActiveAfterReady() {
        val gate = ListenServiceSignalGate()
        val failures = mutableListOf<String?>()
        var readyCount = 0
        val token = gate.beginStart({ readyCount += 1 }, { failures += it })
        assertTrue(gate.ready(token))
        assertEquals(1, readyCount)
        assertTrue(gate.failed(token, "Background narration couldn't start."))
        assertEquals(listOf("Background narration couldn't start."), failures)
        assertEquals(0L, gate.currentToken)
        assertFalse(gate.acceptsAction(token))
        assertFalse(gate.failed(token, "duplicate"))
        assertEquals(1, failures.size)
    }

    @Test
    fun oldServiceDestroyedDuringRapidRestartCannotAffectNewerStart() {
        val gate = ListenServiceSignalGate()
        val events = mutableListOf<String>()
        val old = gate.beginStart({ events += "old-ready" }, { events += "old-failed:$it" })
        val fresh = gate.beginStart({ events += "new-ready" }, { events += "new-failed:$it" })
        assertTrue(fresh > old)
        assertFalse(gate.ready(old))
        assertFalse(gate.failed(old, "old"))
        assertFalse(gate.destroyed(old, "old destroyed"))
        assertTrue(events.isEmpty())
        assertTrue(gate.isCurrent(fresh))
        assertTrue(gate.ready(fresh))
        assertEquals(listOf("new-ready"), events)
        assertTrue(gate.failed(fresh, "new failure"))
        assertEquals(listOf("new-ready", "new-failed:new failure"), events)
    }

    @Test
    fun timeoutFailsClosedAndIgnoresLateReadyAndFailure() {
        val gate = ListenServiceSignalGate()
        var readyCount = 0
        val failures = mutableListOf<String?>()
        val token = gate.beginStart({ readyCount += 1 }, { failures += it })
        assertTrue(gate.timedOut(token, "Background narration didn't start in time."))
        assertEquals(listOf("Background narration didn't start in time."), failures)
        assertEquals(0, readyCount)
        assertEquals(0L, gate.currentToken)
        assertFalse(gate.isCurrent(token))
        assertFalse(gate.acceptsAction(token))
        assertFalse(gate.ready(token))
        assertFalse(gate.failed(token, "late failure"))
        assertFalse(gate.timedOut(token, "late timeout"))
        assertFalse(gate.destroyed(token, "late destroy"))
        assertEquals(0, readyCount)
        assertEquals(1, failures.size)
    }

    @Test
    fun lateTimeoutAfterReadyIsIgnoredAndFailureStaysArmed() {
        val gate = ListenServiceSignalGate()
        val failures = mutableListOf<String?>()
        var readyCount = 0
        val token = gate.beginStart({ readyCount += 1 }, { failures += it })
        assertTrue(gate.ready(token))
        assertFalse(gate.timedOut(token, "late timeout"))
        assertTrue(failures.isEmpty())
        assertEquals(ListenServiceSignalGate.Phase.Ready, gate.currentPhase)
        assertTrue(gate.acceptsAction(token))
        assertTrue(gate.failed(token, "promotion failed"))
        assertEquals(listOf("promotion failed"), failures)
    }

    @Test
    fun stopThenRestartIgnoresOldSignalsAndActions() {
        val gate = ListenServiceSignalGate()
        val events = mutableListOf<String>()
        val first = gate.beginStart({ events += "first-ready" }, { events += "first-failed" })
        assertTrue(gate.acceptsAction(first))
        assertTrue(gate.cancel())
        assertEquals(ListenServiceSignalGate.Phase.Idle, gate.currentPhase)
        assertFalse(gate.acceptsAction(first))
        assertFalse(gate.isCurrent(first))
        assertFalse(gate.ready(first))
        assertFalse(gate.failed(first, "late"))
        assertFalse(gate.destroyed(first, "late"))

        val second = gate.beginStart({ events += "second-ready" }, { events += "second-failed" })
        assertTrue(second > first)
        assertFalse(gate.cancel(first))
        assertTrue(gate.isCurrent(second))
        assertFalse(gate.acceptsAction(first))
        assertTrue(gate.acceptsAction(second))
        assertTrue(gate.ready(second))
        assertEquals(listOf("second-ready"), events)
    }

    @Test
    fun failedOrStoppedStartRejectsStaleNotificationActions() {
        val gate = ListenServiceSignalGate()
        val token = gate.beginStart({}, { _ -> })
        assertTrue(gate.acceptsAction(token))
        assertTrue(gate.failed(token, "failed"))
        assertFalse(gate.acceptsAction(token))

        val next = gate.beginStart({}, { _ -> })
        assertTrue(gate.acceptsAction(next))
        assertFalse(gate.acceptsAction(token))
        assertTrue(gate.ready(next))
        assertTrue(gate.acceptsAction(next))
        assertFalse(gate.acceptsAction(0L))
        assertTrue(gate.cancel(next))
        assertFalse(gate.acceptsAction(next))
        assertFalse(gate.acceptsAction(0L))
    }

    @Test
    fun destroyingReadyServiceInvalidatesTokenWithoutFailingRecoveryState() {
        val gate = ListenServiceSignalGate()
        var failedCount = 0
        var readyCount = 0
        val token = gate.beginStart({ readyCount += 1 }, { failedCount += 1 })
        assertTrue(gate.ready(token))
        assertTrue(gate.destroyed(token, "destroyed"))
        assertEquals(1, readyCount)
        assertEquals(0, failedCount)
        assertEquals(0L, gate.currentToken)
        assertEquals(ListenServiceSignalGate.Phase.Idle, gate.currentPhase)
        assertFalse(gate.acceptsAction(token))
        assertFalse(gate.ready(token))
        assertFalse(gate.failed(token, "late"))
        assertEquals(0, failedCount)
    }

    @Test
    fun destroyingUnpromotedCurrentServiceReportsFailureOnce() {
        val gate = ListenServiceSignalGate()
        val failures = mutableListOf<String?>()
        val token = gate.beginStart({}, { failures += it })
        assertTrue(gate.destroyed(token, "Background narration couldn't start."))
        assertEquals(listOf("Background narration couldn't start."), failures)
        assertFalse(gate.destroyed(token, "duplicate"))
        assertEquals(1, failures.size)
        assertFalse(gate.ready(token))
    }

    @Test
    fun serviceDestroyStopsOnlyActivePlaybackAndKeepsRecoveryStates() {
        for (status in listOf(ListenPlaybackStatus.Preparing, ListenPlaybackStatus.Playing)) {
            assertTrue(status.name, serviceDestroyShouldStopPlayback(ListenPlaybackState(status = status)))
        }
        for (status in listOf(
            ListenPlaybackStatus.Idle,
            ListenPlaybackStatus.Paused,
            ListenPlaybackStatus.PausedForPrivacy,
            ListenPlaybackStatus.PausedForFocus,
            ListenPlaybackStatus.Gap,
            ListenPlaybackStatus.Exhausted,
            ListenPlaybackStatus.Completed,
            ListenPlaybackStatus.Failed,
        )) {
            assertFalse(
                status.name,
                serviceDestroyShouldStopPlayback(ListenPlaybackState(status = status, workId = "work")),
            )
        }
    }
}
