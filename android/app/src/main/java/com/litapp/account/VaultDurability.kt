package com.litapp.account

/** Marker persisted when a member session is durably invalidated. */
const val VAULT_SESSION_STATE_KEY = "session_state"
const val VAULT_SESSION_STATE_SIGNED_OUT = "signed_out"

fun isSignedOutMarker(value: String?): Boolean = value == VAULT_SESSION_STATE_SIGNED_OUT

/**
 * Generation-tagged permission to touch the vault. Logout, confirmed rejection and a
 * new sign-in advance the generation so delayed saves or cleanup from an older
 * account are skipped and cannot restore account A or erase account B.
 */
data class VaultOperationToken(val accountGeneration: Long)

sealed interface VaultClearOutcome {
    /** Record removal and signed-out marker committed together. */
    data object Cleared : VaultClearOutcome

    /** Record removal failed but the signed-out marker committed; stale blob is unreadable. */
    data object Durable : VaultClearOutcome

    /** Neither record removal nor marker committed; the vault may still restore. */
    data class Failed(
        val reason: VaultFailureReason = VaultFailureReason.StorageInaccessible,
        val retryRecommended: Boolean = true,
    ) : VaultClearOutcome
}

fun VaultClearOutcome.isDurableSuccess(): Boolean =
    this is VaultClearOutcome.Cleared || this is VaultClearOutcome.Durable

/** Maps caught commit results (exception counts as false) to an honest clear outcome. */
fun vaultClearOutcome(removalCommitted: Boolean, markerCommitted: Boolean): VaultClearOutcome = when {
    removalCommitted -> VaultClearOutcome.Cleared
    markerCommitted -> VaultClearOutcome.Durable
    else -> VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible, retryRecommended = true)
}

/** A marker blocks restoration even when a stale encrypted record is still present. */
fun canRestoreAfterInvalidation(markerPresent: Boolean, recordPresent: Boolean): Boolean =
    !markerPresent && recordPresent

fun shouldWriteVault(operationGeneration: Long, currentGeneration: Long): Boolean =
    operationGeneration == currentGeneration

fun shouldClearVault(operationGeneration: Long, currentGeneration: Long): Boolean =
    operationGeneration == currentGeneration

enum class VaultOrderingDecision { Proceed, Skip }

fun orderingDecision(
    token: VaultOperationToken,
    currentGeneration: Long,
    signedOut: Boolean = false,
): VaultOrderingDecision =
    if (!signedOut && token.accountGeneration == currentGeneration) {
        VaultOrderingDecision.Proceed
    } else {
        VaultOrderingDecision.Skip
    }

fun logoutWarningForClear(outcome: VaultClearOutcome): String? = when (outcome) {
    VaultClearOutcome.Cleared, VaultClearOutcome.Durable -> null
    is VaultClearOutcome.Failed ->
        "Signed out on this device, but the saved login could not be fully removed. Sign out again before closing the app."
}
