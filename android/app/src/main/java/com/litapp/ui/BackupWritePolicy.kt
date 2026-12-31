package com.litapp.ui

import com.litapp.data.BackupExportResult
import java.io.InputStream
import java.io.OutputStream
import kotlin.coroutines.cancellation.CancellationException

// Pure backup-export policy: staging freshness, chunked write, read-back check.
// No Android types, so the host unit tests exercise every branch with fake streams.

/** 64 KiB keeps the write interruptible without holding a second copy of the file. */
internal const val BACKUP_WRITE_CHUNK_BYTES = 64 * 1024

/** What one attempt to place a backup payload in the user's chosen document achieved. */
sealed interface BackupWriteOutcome {
    /** Written and read back byte for byte. */
    data class Verified(val bytes: Int) : BackupWriteOutcome

    /** Written, but the provider would not let us read it back to compare. */
    data class WrittenUnverified(val bytes: Int) : BackupWriteOutcome

    /** Write or read-back comparison failed. [destinationOpened] marks a possibly partial file. */
    data class Failed(val destinationOpened: Boolean) : BackupWriteOutcome

    /** Stopped at a cancellation point. [destinationOpened] as above. */
    data class Cancelled(val destinationOpened: Boolean) : BackupWriteOutcome
}

/** Android document I/O, supplied by the screen so AppState keeps no Context. */
interface BackupByteSink {
    suspend fun write(payload: ByteArray, destinationUri: String): BackupWriteOutcome
}

/**
 * The single in-memory retry slot. It holds what the user approved, never a path on disk,
 * and a new export or restore replaces or clears it.
 */
data class BackupWriteRetry(val export: BackupExportResult, val destinationUri: String)

/**
 * Writes [payload] and, where the provider allows, reads the destination back to compare.
 * The destination is not touched until the first cancellation check passes, so a write the
 * user abandoned before it started cannot shorten an existing backup.
 */
internal fun writeBackupPayload(
    payload: ByteArray,
    openOutput: () -> OutputStream,
    openVerifyInput: () -> InputStream,
    isCancelled: () -> Boolean = { false },
    chunkBytes: Int = BACKUP_WRITE_CHUNK_BYTES,
): BackupWriteOutcome {
    if (isCancelled()) return BackupWriteOutcome.Cancelled(destinationOpened = false)
    var opened = false
    try {
        openOutput().use { out ->
            opened = true
            var offset = 0
            while (offset < payload.size) {
                if (isCancelled()) return BackupWriteOutcome.Cancelled(destinationOpened = true)
                val end = minOf(offset + chunkBytes, payload.size)
                out.write(payload, offset, end - offset)
                offset = end
            }
            out.flush()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        return BackupWriteOutcome.Failed(destinationOpened = opened)
    }
    return when (verifyWritten(payload, openVerifyInput)) {
        Verification.Match -> BackupWriteOutcome.Verified(payload.size)
        Verification.Mismatch -> BackupWriteOutcome.Failed(destinationOpened = true)
        Verification.Unavailable -> BackupWriteOutcome.WrittenUnverified(payload.size)
    }
}

private enum class Verification { Match, Mismatch, Unavailable }

/** A denied or unsupported read means "not verified", never a success and never a mismatch. */
private fun verifyWritten(payload: ByteArray, openVerifyInput: () -> InputStream): Verification {
    val input = try {
        openVerifyInput()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        return Verification.Unavailable
    }
    return try {
        input.use { stream ->
            val buffer = ByteArray(BACKUP_WRITE_CHUNK_BYTES)
            var offset = 0
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                if (offset + read > payload.size) return@use Verification.Mismatch
                for (index in 0 until read) {
                    if (buffer[index] != payload[offset + index]) return@use Verification.Mismatch
                }
                offset += read
            }
            if (offset == payload.size) Verification.Match else Verification.Mismatch
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        Verification.Unavailable
    }
}

private val EXPORT_TIMESTAMP_FIELD = Regex("\"exportedAtMillis\":\\d+")

/**
 * Export envelope identity with the export timestamp masked, so re-exporting unchanged local
 * data compares equal while any metadata, permission or revision change does not. If the Rust
 * encoder ever renames the field, every comparison differs: nothing is written and the preview
 * is refreshed, so the failure mode stays safe.
 */
internal fun backupPayloadIdentity(backupJson: String): String =
    backupJson.replace(EXPORT_TIMESTAMP_FIELD, "\"exportedAtMillis\":0")

/** A preview may only export when the fresh export still matches what the user approved. */
internal fun isStagedExportStillCurrent(staged: BackupExportResult, fresh: BackupExportResult): Boolean =
    staged.copy(backupJson = "") == fresh.copy(backupJson = "") &&
        backupPayloadIdentity(staged.backupJson) == backupPayloadIdentity(fresh.backupJson)
