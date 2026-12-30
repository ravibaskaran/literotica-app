package com.litapp.account

/** Marker persisted when a member session is durably invalidated. */
const val VAULT_SESSION_STATE_KEY = "session_state"
const val VAULT_SESSION_STATE_SIGNED_OUT = "signed_out"

fun isSignedOutMarker(value: String?): Boolean = value == VAULT_SESSION_STATE_SIGNED_OUT

/** Pending cleanup means the signed-out marker committed but IV/blob keys were left behind. */
fun isPendingCleanupState(marker: String?, hasIv: Boolean, hasBlob: Boolean): Boolean =
    isSignedOutMarker(marker) && (hasIv || hasBlob)

/**
 * Generation-tagged permission to touch the vault. Logout, confirmed rejection and a
 * new sign-in advance the generation so delayed saves or cleanup from an older
 * account are skipped and cannot restore account A or erase account B.
 */
data class VaultOperationToken(val accountGeneration: Long)

sealed interface VaultClearOutcome {
    /** Record removal and signed-out marker committed together (physical deletion complete). */
    data object Cleared : VaultClearOutcome

    /**
     * Record removal failed but the signed-out marker committed; stale blob is unreadable.
     * Logical sign-out succeeded, but physical cleanup is still owed and should be retried.
     */
    data object Durable : VaultClearOutcome

    /** Neither record removal nor marker committed; the vault may still restore. */
    data class Failed(
        val reason: VaultFailureReason = VaultFailureReason.StorageInaccessible,
        val retryRecommended: Boolean = true,
    ) : VaultClearOutcome
}

/** Logical sign-out succeeded (Cleared or Durable); not proof of physical deletion. */
fun VaultClearOutcome.isDurableSuccess(): Boolean =
    this is VaultClearOutcome.Cleared || this is VaultClearOutcome.Durable

/** Maps caught commit results (exception counts as false) to an honest clear outcome. */
fun vaultClearOutcome(removalCommitted: Boolean, markerCommitted: Boolean): VaultClearOutcome = when {
    removalCommitted -> VaultClearOutcome.Cleared
    markerCommitted -> VaultClearOutcome.Durable
    else -> VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible, retryRecommended = true)
}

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

/** Null only for physical deletion; Durable and Failed keep a truthful cleanup warning. */
fun logoutWarningForClear(outcome: VaultClearOutcome): String? = when (outcome) {
    VaultClearOutcome.Cleared -> null
    VaultClearOutcome.Durable ->
        "Signed out on this device, but stored login data still needs cleanup. Retry cleanup before closing the app."
    is VaultClearOutcome.Failed ->
        "Signed out on this device, but the saved login could not be fully removed and may still restore. Sign out again before closing the app."
}

/** Clear copy when an expired/rejected saved login is removed without a sign-out action. */
fun savedLoginClearWarningFor(outcome: VaultClearOutcome): String? = when (outcome) {
    VaultClearOutcome.Cleared -> null
    VaultClearOutcome.Durable -> "Saved login was cleared but storage still needs cleanup. Retry cleanup."
    is VaultClearOutcome.Failed -> "Saved login couldn't be removed. Retry cleanup."
}
