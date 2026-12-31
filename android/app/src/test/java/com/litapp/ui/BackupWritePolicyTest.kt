package com.litapp.ui

import com.litapp.data.BackupExportResult
import com.litapp.data.BackupPreview
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Host fake streams: no Android, no provider, no org.json runtime. */
class BackupWritePolicyTest {
    private val payload = "{\"format\":\"litapp-local-backup\"}".toByteArray()

    /** Fails only after [limit] bytes reach the destination, like a provider that drops out. */
    private class FailingAfter(private val limit: Int) : OutputStream() {
        val written = ByteArrayOutputStream()
        override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
        override fun write(b: ByteArray, off: Int, len: Int) {
            if (written.size() + len > limit) {
                val allowed = (limit - written.size()).coerceAtLeast(0)
                written.write(b, off, allowed)
                throw IOException("injected provider failure")
            }
            written.write(b, off, len)
        }
    }

    private fun readBack(bytes: ByteArray): () -> InputStream = { ByteArrayInputStream(bytes) }

    @Test
    fun successWritesEveryByteAndVerifiesTheReadBack() {
        val out = ByteArrayOutputStream()
        val outcome = writeBackupPayload(
            payload = payload,
            openOutput = { out },
            // Reads what actually landed in the destination, not a pre-write snapshot.
            openVerifyInput = { ByteArrayInputStream(out.toByteArray()) },
            chunkBytes = 4,
        )
        assertEquals(BackupWriteOutcome.Verified(payload.size), outcome)
        assertArrayEquals(payload, out.toByteArray())
    }

    @Test
    fun providerThatRefusesReadBackIsWrittenButNotVerified() {
        val refused = writeBackupPayload(
            payload = payload,
            openOutput = { ByteArrayOutputStream() },
            openVerifyInput = { throw SecurityException("read not granted") },
        )
        assertEquals(BackupWriteOutcome.WrittenUnverified(payload.size), refused)

        val unsupported = writeBackupPayload(
            payload = payload,
            openOutput = { ByteArrayOutputStream() },
            openVerifyInput = { throw UnsupportedOperationException("not seekable") },
        )
        assertEquals(BackupWriteOutcome.WrittenUnverified(payload.size), unsupported)
    }

    @Test
    fun writeFailureIsAFailureAndMarksTheDestination() {
        val failing = FailingAfter(0)
        val outcome = writeBackupPayload(
            payload = payload,
            openOutput = { failing },
            openVerifyInput = readBack(ByteArray(0)),
        )
        assertEquals(BackupWriteOutcome.Failed(destinationOpened = true), outcome)
        assertEquals(0, failing.written.size())
    }

    @Test
    fun destinationThatCannotBeOpenedIsAFailureWithoutTouchingTheFile() {
        val outcome = writeBackupPayload(
            payload = payload,
            openOutput = { throw IOException("could not open destination file") },
            openVerifyInput = readBack(payload),
        )
        assertEquals(BackupWriteOutcome.Failed(destinationOpened = false), outcome)
    }

    @Test
    fun partialWriteKeepsOnlyAPrefixAndReportsFailure() {
        val failing = FailingAfter(5)
        val outcome = writeBackupPayload(
            payload = payload,
            openOutput = { failing },
            openVerifyInput = readBack(payload),
            chunkBytes = 4,
        )
        assertEquals(BackupWriteOutcome.Failed(destinationOpened = true), outcome)
        assertTrue(failing.written.size() < payload.size)
        assertArrayEquals(payload.copyOfRange(0, failing.written.size()), failing.written.toByteArray())
    }

    @Test
    fun cancellationBeforeOpeningLeavesTheDestinationUntouched() {
        var opened = false
        val outcome = writeBackupPayload(
            payload = payload,
            openOutput = {
                opened = true
                ByteArrayOutputStream()
            },
            openVerifyInput = readBack(payload),
            isCancelled = { true },
        )
        assertEquals(BackupWriteOutcome.Cancelled(destinationOpened = false), outcome)
        assertFalse(opened)
    }

    @Test
    fun cancellationMidWriteStopsAfterTheChunkAndFlagsTheDestination() {
        val out = ByteArrayOutputStream()
        var checks = 0
        val outcome = writeBackupPayload(
            payload = payload,
            openOutput = { out },
            openVerifyInput = readBack(payload),
            // False at the start and for the first chunk, true before the second.
            isCancelled = { checks++ >= 2 },
            chunkBytes = 4,
        )
        assertEquals(BackupWriteOutcome.Cancelled(destinationOpened = true), outcome)
        assertEquals(4, out.size())
    }

    @Test
    fun mismatchedReadBackIsFailureNotVerification() {
        val outcome = writeBackupPayload(
            payload = payload,
            openOutput = { ByteArrayOutputStream() },
            openVerifyInput = readBack(ByteArray(payload.size) { 'x'.code.toByte() }),
        )
        assertEquals(BackupWriteOutcome.Failed(destinationOpened = true), outcome)
    }

    @Test
    fun readBackLongerThanThePayloadIsAMismatch() {
        val longer = payload + "trailing".toByteArray()
        val outcome = writeBackupPayload(
            payload = payload,
            openOutput = { ByteArrayOutputStream() },
            openVerifyInput = readBack(longer),
        )
        assertEquals(BackupWriteOutcome.Failed(destinationOpened = true), outcome)
    }

    @Test
    fun readBackShorterThanThePayloadIsAMismatch() {
        val outcome = writeBackupPayload(
            payload = payload,
            openOutput = { ByteArrayOutputStream() },
            openVerifyInput = readBack(payload.copyOfRange(0, payload.size - 1)),
        )
        assertEquals(BackupWriteOutcome.Failed(destinationOpened = true), outcome)
    }

    @Test
    fun emptyPayloadIsStillWrittenAndVerified() {
        val outcome = writeBackupPayload(
            payload = ByteArray(0),
            openOutput = { ByteArrayOutputStream() },
            openVerifyInput = readBack(ByteArray(0)),
        )
        assertEquals(BackupWriteOutcome.Verified(0), outcome)
    }

    private fun preview(counts: Int = 1, downloaded: Int = 0) = BackupPreview(
        version = 2,
        historyCount = counts,
        positionCount = counts,
        bookmarkCount = counts,
        savedCount = counts,
        listCount = 1,
        listItemCount = counts,
        downloadedWorkCount = downloaded,
        storyTextIncluded = downloaded > 0,
        accountDataIncluded = false,
        anchorExcerptIncluded = false,
    )

    private fun export(
        json: String = "{\"format\":\"litapp-local-backup\",\"version\":2,\"exportedAtMillis\":1000}",
        counts: Int = 1,
        downloaded: Int = 0,
        excludedByPermission: Int = 0,
    ) = BackupExportResult(
        backupJson = json,
        preview = preview(counts, downloaded),
        excludedDownloadedWorks = excludedByPermission,
        excludedByPermission = excludedByPermission,
        excludedByCount = 0,
        excludedByValidation = 0,
        excludedBySize = 0,
    )

    @Test
    fun reExportOfUnchangedDataIsStillCurrentDespiteTheNewTimestamp() {
        val staged = export(json = "{\"format\":\"litapp-local-backup\",\"version\":2,\"exportedAtMillis\":1000}")
        val fresh = export(json = "{\"format\":\"litapp-local-backup\",\"version\":2,\"exportedAtMillis\":9999}")
        assertTrue(isStagedExportStillCurrent(staged, fresh))
        assertTrue(backupPayloadIdentity(staged.backupJson) == backupPayloadIdentity(fresh.backupJson))
    }

    @Test
    fun metadataCountChangeMakesTheStagedPreviewStale() {
        val staged = export(counts = 1)
        assertFalse(isStagedExportStillCurrent(staged, export(counts = 2)))
    }

    @Test
    fun permissionOrRevisionChangeMakesTheStagedPreviewStale() {
        val staged = export(downloaded = 2, excludedByPermission = 0)
        assertFalse(isStagedExportStillCurrent(staged, export(downloaded = 0, excludedByPermission = 2)))
    }

    @Test
    fun payloadBodyChangeMakesTheStagedPreviewStale() {
        val staged = export(json = "{\"exportedAtMillis\":1000,\"history\":[{\"workId\":\"lit:a\"}]}")
        val fresh = export(json = "{\"exportedAtMillis\":1000,\"history\":[{\"workId\":\"lit:b\"}]}")
        assertFalse(isStagedExportStillCurrent(staged, fresh))
    }

    @Test
    fun identityMasksOnlyTheExportTimestamp() {
        val json = "{\"exportedAtMillis\":123,\"lastAccessSeconds\":123,\"savedAtSeconds\":456}"
        assertEquals(
            "{\"exportedAtMillis\":0,\"lastAccessSeconds\":123,\"savedAtSeconds\":456}",
            backupPayloadIdentity(json),
        )
    }
}
