package com.litapp.account

import com.litapp.core.MemberSession

enum class VaultFailureReason {
    KeyMissing,
    StorageInaccessible,
    CorruptRecord,
    KeyStoreUnavailable,
    EncryptionFailed,
    Unknown,
}

sealed interface VaultReadOutcome {
    data object Absent : VaultReadOutcome
    data class Restored(val session: MemberSession) : VaultReadOutcome
    data class TransientFailure(val reason: VaultFailureReason) : VaultReadOutcome
    data class Unrecoverable(val reason: VaultFailureReason) : VaultReadOutcome
}

sealed interface VaultWriteOutcome {
    data object Saved : VaultWriteOutcome
    data class Failed(val reason: VaultFailureReason) : VaultWriteOutcome
}

internal enum class VaultRecordState { Absent, Complete, Partial }

internal fun vaultRecordState(ivBase64: String?, blobBase64: String?): VaultRecordState =
    when {
        ivBase64 == null && blobBase64 == null -> VaultRecordState.Absent
        ivBase64.isNullOrBlank() || blobBase64.isNullOrBlank() -> VaultRecordState.Partial
        else -> VaultRecordState.Complete
    }

/** Returns null when a complete record still needs key lookup and decryption. */
internal fun classifyVaultRecord(ivBase64: String?, blobBase64: String?): VaultReadOutcome? =
    when (vaultRecordState(ivBase64, blobBase64)) {
        VaultRecordState.Absent -> VaultReadOutcome.Absent
        VaultRecordState.Partial -> VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        VaultRecordState.Complete -> null
    }

internal fun vaultSessionOutcome(
    jwt: String?,
    userId: Long,
    username: String?,
    expiresAtEpochSeconds: Long,
): VaultReadOutcome =
    if (jwt.isNullOrBlank() || userId <= 0L) {
        VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
    } else {
        VaultReadOutcome.Restored(
            MemberSession(
                jwt = jwt,
                userId = userId,
                username = username.orEmpty(),
                expiresAtEpochSeconds = expiresAtEpochSeconds,
            ),
        )
    }

internal fun isValidGcmIvSize(sizeBytes: Int): Boolean = sizeBytes == 12

internal fun vaultWriteOutcome(committed: Boolean): VaultWriteOutcome =
    if (committed) {
        VaultWriteOutcome.Saved
    } else {
        VaultWriteOutcome.Failed(VaultFailureReason.StorageInaccessible)
    }
