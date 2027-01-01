package com.litapp.account

/**
 * What the local vault currently proves about a saved member login.
 * [ReadFailed] means the stored record could not be read, not that it is absent:
 * removal stays available so the user can clear an unreadable record.
 */
enum class MemberCredentialPresence {
    Checking,
    Absent,
    Present,
    ReadFailed,
}

/**
 * Maps a vault read outcome to presence. Read failures collapse to [ReadFailed];
 * callers keep the original [VaultFailureReason] and pass it to
 * [credentialReadFailureMessage] for copy.
 *
 * [hadCredential] is advisory only; the fresh outcome is authoritative. A prior
 * credential never overrides [VaultReadOutcome.Absent] (a durable signed-out
 * marker or completed clear wins), and a failed read stays [ReadFailed].
 */
@Suppress("UNUSED_PARAMETER")
fun credentialPresenceForReadOutcome(
    outcome: VaultReadOutcome,
    hadCredential: Boolean = false,
): MemberCredentialPresence = when (outcome) {
    is VaultReadOutcome.Restored -> MemberCredentialPresence.Present
    VaultReadOutcome.Absent -> MemberCredentialPresence.Absent
    is VaultReadOutcome.TransientFailure,
    is VaultReadOutcome.Unrecoverable,
    -> MemberCredentialPresence.ReadFailed
}

/** Maps a read result; [MemberVaultReadResult.Stale] returns null and must be ignored. */
fun credentialPresenceForReadResult(result: MemberVaultReadResult): MemberCredentialPresence? = when (result) {
    is MemberVaultReadResult.Fresh -> credentialPresenceForReadOutcome(result.outcome)
    MemberVaultReadResult.Stale -> null
}

/** Returns null when the caller must keep its prior presence (failed or skipped save). */
fun credentialPresenceAfterSave(result: MemberVaultSaveResult): MemberCredentialPresence? = when (result) {
    is MemberVaultSaveResult.Saved -> MemberCredentialPresence.Present
    is MemberVaultSaveResult.Failed,
    MemberVaultSaveResult.Skipped,
    -> null
}

/**
 * Cleared/Durable prove no saved login can restore. Failed means the record may
 * still restore. null is also returned for a stale or already-resolved
 * invalidation where a newer login may exist, so it stays Present. When the
 * backend itself is null (nothing stored), callers that know that may map to
 * Absent instead.
 */
fun credentialPresenceAfterClear(outcome: VaultClearOutcome?): MemberCredentialPresence = when (outcome) {
    VaultClearOutcome.Cleared,
    VaultClearOutcome.Durable,
    -> MemberCredentialPresence.Absent
    is VaultClearOutcome.Failed,
    null,
    -> MemberCredentialPresence.Present
}

/**
 * A failed clear must not turn an unreadable/corrupt saved record into a normal
 * present credential; keep [MemberCredentialPresence.ReadFailed] so removal and
 * honest read-failure copy remain available until a durable clear succeeds.
 * Likewise, a failed clear on a device that already reported no saved login
 * (SessionOnly or opted-out sign-out) must not invent a present credential.
 */
fun credentialPresenceAfterClearAttempt(
    outcome: VaultClearOutcome?,
    priorPresence: MemberCredentialPresence,
): MemberCredentialPresence = when {
    outcome?.isDurableSuccess() == true -> MemberCredentialPresence.Absent
    priorPresence == MemberCredentialPresence.ReadFailed -> MemberCredentialPresence.ReadFailed
    priorPresence == MemberCredentialPresence.Absent -> MemberCredentialPresence.Absent
    else -> credentialPresenceAfterClear(outcome)
}

/** Removal is offered only when a login exists or could not be read. */
fun canOfferRemoveSavedLogin(presence: MemberCredentialPresence): Boolean = when (presence) {
    MemberCredentialPresence.Present,
    MemberCredentialPresence.ReadFailed,
    -> true
    MemberCredentialPresence.Checking,
    MemberCredentialPresence.Absent,
    -> false
}

fun credentialPresenceLabel(presence: MemberCredentialPresence): String = when (presence) {
    MemberCredentialPresence.Checking -> "Checking saved login"
    MemberCredentialPresence.Absent -> "No saved login"
    MemberCredentialPresence.Present -> "Saved login on this device"
    MemberCredentialPresence.ReadFailed -> "Saved login could not be read"
}

/**
 * Storage, key-store and unclassified failures are treated as transient and
 * never imply the record was erased. Missing keys or a corrupt record need
 * removal or a fresh sign-in.
 */
fun credentialReadFailureMessage(reason: VaultFailureReason?): String = when (reason) {
    VaultFailureReason.KeyMissing,
    VaultFailureReason.CorruptRecord,
    -> "Saved login could not be read and needs to be removed or signed in again."
    VaultFailureReason.StorageInaccessible,
    VaultFailureReason.KeyStoreUnavailable,
    VaultFailureReason.EncryptionFailed,
    VaultFailureReason.Unknown,
    null,
    -> "Couldn't read saved login storage. It was not erased. Try again."
}
