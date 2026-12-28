package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudflareCookieGateTest {
    @Test
    fun pageLoadWaitsForInitialClearCompletion() {
        val gate = CloudflareCookieGate()
        assertNull(gate.requestVerify("test-agent", emptyMap()))
        val clear = gate.start()
        assertNotNull(clear)
        val startToken = clear!!.token
        assertEquals(CloudflareCookieGate.State.Starting, gate.state)
        assertFalse(gate.canVerify())
        assertTrue(gate.canCancel())

        assertTrue(gate.onClearComplete(startToken + 1).isEmpty())
        assertEquals(CloudflareCookieGate.State.Starting, gate.state)
        assertFalse(gate.canVerify())
        assertNull(gate.start())

        assertEquals(
            listOf(CloudflareCookieStep.LoadPage),
            gate.onClearComplete(startToken),
        )
        assertEquals(CloudflareCookieGate.State.Ready, gate.state)
        assertTrue(gate.canVerify())
    }

    @Test
    fun verifyHandsOffOnlyAfterClearCompletesAndOnlyOnce() {
        val gate = readyGate()
        val clearance = mutableMapOf("sample" to "value")
        val clear = gate.requestVerify("test-agent", clearance)
        assertNotNull(clear)
        val clearToken = clear!!.token
        clearance["sample"] = "changed-after-tap"
        assertEquals(CloudflareCookieGate.State.Verifying, gate.state)
        assertFalse(gate.canVerify())
        assertFalse(gate.canCancel())
        assertNull(gate.requestVerify("other", mapOf("other" to "value")))
        assertNull(gate.requestCancel())

        assertTrue(gate.onClearComplete(clearToken + 99).isEmpty())
        val steps = gate.onClearComplete(clearToken)
        assertEquals(
            listOf(
                CloudflareCookieStep.Verified(
                    CloudflareClearance("test-agent", mapOf("sample" to "value")),
                ),
            ),
            steps,
        )
        assertEquals(CloudflareCookieGate.State.Completed, gate.state)
        assertTrue(gate.onClearComplete(clearToken).isEmpty())
        assertNull(gate.requestVerify("again", emptyMap()))
        assertNull(gate.requestCancel())
    }

    @Test
    fun cancelBeforeReadyReusesInitialClearAndDoesNotLoadPage() {
        val gate = CloudflareCookieGate()
        val clear = gate.start()!!
        assertNull(gate.requestCancel())
        assertEquals(CloudflareCookieGate.State.Cancelling, gate.state)
        assertFalse(gate.canVerify())
        assertFalse(gate.canCancel())
        assertNull(gate.requestCancel())
        assertEquals(
            listOf(CloudflareCookieStep.Cancelled),
            gate.onClearComplete(clear.token),
        )
        assertEquals(CloudflareCookieGate.State.Completed, gate.state)
        assertTrue(gate.onClearComplete(clear.token).isEmpty())
    }

    @Test
    fun cancelFromReadyWaitsForOwnClearCompletion() {
        val gate = readyGate()
        val clear = gate.requestCancel()!!
        assertEquals(CloudflareCookieGate.State.Cancelling, gate.state)
        assertTrue(gate.onClearComplete(clear.token + 1).isEmpty())
        assertEquals(
            listOf(CloudflareCookieStep.Cancelled),
            gate.onClearComplete(clear.token),
        )
        assertEquals(CloudflareCookieGate.State.Completed, gate.state)
        assertTrue(gate.onClearComplete(clear.token).isEmpty())
    }

    @Test
    fun disposeInvalidatesPendingVerifyAndRequestsFreshClear() {
        val gate = readyGate()
        val verifyClear = gate.requestVerify("test-agent", mapOf("sample" to "value"))!!
        val disposeClear = gate.onDispose()!!
        assertTrue(disposeClear.token != verifyClear.token)
        assertEquals(CloudflareCookieGate.State.Disposed, gate.state)
        assertTrue(gate.onClearComplete(verifyClear.token).isEmpty())
        assertTrue(gate.onClearComplete(disposeClear.token).isEmpty())
        assertNull(gate.requestVerify("test-agent", emptyMap()))
        assertNull(gate.requestCancel())
        assertNull(gate.onDispose())
    }

    @Test
    fun disposeDuringInitialClearNeverLoadsOrVerifies() {
        val gate = CloudflareCookieGate()
        val startClear = gate.start()!!
        val disposeClear = gate.onDispose()!!
        assertTrue(disposeClear.token != startClear.token)
        assertTrue(gate.onClearComplete(startClear.token).isEmpty())
        assertTrue(gate.onClearComplete(disposeClear.token).isEmpty())
        assertEquals(CloudflareCookieGate.State.Disposed, gate.state)
    }

    @Test
    fun disposeDuringPendingCancelNeverCallsBack() {
        val gate = readyGate()
        val cancelClear = gate.requestCancel()!!
        val disposeClear = gate.onDispose()!!
        assertTrue(disposeClear.token != cancelClear.token)
        assertTrue(gate.onClearComplete(cancelClear.token).isEmpty())
        assertTrue(gate.onClearComplete(disposeClear.token).isEmpty())
        assertEquals(CloudflareCookieGate.State.Disposed, gate.state)
    }

    @Test
    fun reopenedSessionNeedsFreshClearAndIgnoresOldSessionCallbacks() {
        val oldGate = readyGate()
        val oldVerify = oldGate.requestVerify("old-agent", mapOf("sample" to "old"))!!
        val newGate = CloudflareCookieGate()
        val newStart = newGate.start()!!
        assertEquals(CloudflareCookieGate.State.Starting, newGate.state)

        assertNotNull(oldGate.onDispose())
        assertTrue(oldGate.onClearComplete(oldVerify.token).isEmpty())

        assertTrue(newGate.onClearComplete(newStart.token + 1).isEmpty())
        assertEquals(CloudflareCookieGate.State.Starting, newGate.state)
        assertEquals(
            listOf(CloudflareCookieStep.LoadPage),
            newGate.onClearComplete(newStart.token),
        )
        assertEquals(CloudflareCookieGate.State.Ready, newGate.state)
        val newVerify = newGate.requestVerify("new-agent", mapOf("fresh" to "value"))
        assertNotNull(newVerify)
        assertEquals(CloudflareCookieGate.State.Verifying, newGate.state)
        assertTrue(newGate.onClearComplete(newStart.token).isEmpty())
        assertEquals(
            listOf(
                CloudflareCookieStep.Verified(
                    CloudflareClearance("new-agent", mapOf("fresh" to "value")),
                ),
            ),
            newGate.onClearComplete(newVerify!!.token),
        )
    }

    private fun readyGate(): CloudflareCookieGate {
        val gate = CloudflareCookieGate()
        val clear = gate.start()!!
        assertEquals(listOf(CloudflareCookieStep.LoadPage), gate.onClearComplete(clear.token))
        assertEquals(CloudflareCookieGate.State.Ready, gate.state)
        return gate
    }
}
