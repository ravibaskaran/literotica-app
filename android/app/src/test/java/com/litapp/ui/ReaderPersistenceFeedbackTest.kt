package com.litapp.ui

import java.io.IOException
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPersistenceFeedbackTest {

    @Test
    fun failureMessagesAreDistinctAndNeverClaimTheWriteSucceeded() {
        val history = ReaderPersistenceFailure.History.message
        val progress = ReaderPersistenceFailure.Progress.message

        assertTrue(history != progress)
        listOf(history, progress).forEach { message ->
            assertTrue("unexpected copy: $message", message.startsWith("Couldn't"))
            assertTrue("unexpected copy: $message", message.endsWith("."))
        }
        assertEquals(
            "Couldn't add this work to History on this device.",
            history,
        )
        assertEquals(
            "Couldn't save your place on this device. Retrying as you read.",
            progress,
        )
    }

    @Test
    fun repeatedFailureKeepsOneNoticeAndOtherCopyIsReplaced() {
        val progress = ReaderPersistenceFailure.Progress.message
        val history = ReaderPersistenceFailure.History.message

        assertEquals(progress, readerPersistenceNotice(ReaderPersistenceFailure.Progress, null))
        assertNull(readerPersistenceNotice(ReaderPersistenceFailure.Progress, progress))
        assertEquals(
            progress,
            readerPersistenceNotice(ReaderPersistenceFailure.Progress, "Resumed at your saved position."),
        )
        assertEquals(
            history,
            readerPersistenceNotice(ReaderPersistenceFailure.History, progress),
        )
        assertNull(readerPersistenceNotice(ReaderPersistenceFailure.History, history))
    }

    @Test
    fun openMessageKeepsTheStartNoticeAndAddsTheHistoryFailure() {
        assertNull(readerOpenMessage(null, historyFailed = false))
        assertEquals(
            "Resumed near your bookmark.",
            readerOpenMessage("Resumed near your bookmark.", historyFailed = false),
        )
        assertEquals(
            ReaderPersistenceFailure.History.message,
            readerOpenMessage(null, historyFailed = true),
        )
        assertEquals(
            ReaderPersistenceFailure.History.message,
            readerOpenMessage("   ", historyFailed = true),
        )
        assertEquals(
            "Resumed near your bookmark. ${ReaderPersistenceFailure.History.message}",
            readerOpenMessage("Resumed near your bookmark.", historyFailed = true),
        )
    }

    @Test
    fun cancellationIsNeverTreatedAsARecoverableFailure() {
        assertTrue(isRecoverableReaderFailure(IOException("disk full")))
        assertTrue(isRecoverableReaderFailure(IllegalStateException("closed")))
        assertFalse(isRecoverableReaderFailure(CancellationException("cancelled")))
    }
}
