package com.litapp.account

/**
 * Native sign-in capability split. Unavailable requests no credentials.
 * SessionOnly allows a verified login for this process only and never persists.
 * Persistent additionally allows a saved token to be restored and rechecked after
 * restart, and is only granted with an approved restart proof.
 */
enum class NativeAuthMode {
    Unavailable,
    SessionOnly,
    Persistent,
}

/**
 * A-02 login gate. Native credential collection and network sign-in require an
 * approved identity contract and a usable installed verifier. Token persistence
 * and cold restore additionally require an approved restart proof. The gate
 * never confirms identity itself.
 */
data class MemberLoginPolicy(
    val canShowCredentialForm: Boolean,
    val canCallLoginNetwork: Boolean,
    val canSaveToken: Boolean,
    val canRestoreToVerified: Boolean,
    val showClearSavedLogin: Boolean,
    val headline: String,
    val explanation: String,
    val mode: NativeAuthMode = NativeAuthMode.Unavailable,
    /** Capability says saving is possible; the user must still opt in explicitly before any write. */
    val persistenceOptInRequired: Boolean = false,
    /** Rechecking a held session is a distinct capability from showing/using fresh sign-in. */
    val canRecheckHeldSession: Boolean = canShowCredentialForm,
) {
    val preservesGuestAccess: Boolean get() = true
}

private const val LOGIN_AVAILABLE_HEADLINE = "Native sign-in available"

/** H-02 v2 fresh session exchange + session-dependent member read adapter is installed in production. */
internal const val APPROVED_IDENTITY_VERIFIER_INSTALLED = true

/**
 * H-02 v2 session-dependent member read is the approved password-free restart proof:
 * a saved JWT is revalidated through the bounded Current Activity member read before
 * private content unlocks, and never replays a password.
 */
internal const val APPROVED_RESTART_PROOF_INSTALLED = true

internal fun memberLoginGate(
    contract: IdentityContractAvailability?,
    verifierInstalled: Boolean = false,
    restartProofApproved: Boolean = false,
): MemberLoginPolicy {
    val approved = hasApprovedFreshSessionContract(contract)
    val mode = when {
        !approved || !verifierInstalled -> NativeAuthMode.Unavailable
        restartProofApproved -> NativeAuthMode.Persistent
        else -> NativeAuthMode.SessionOnly
    }
    if (mode == NativeAuthMode.Persistent) {
        return MemberLoginPolicy(
            canShowCredentialForm = true,
            canCallLoginNetwork = true,
            canSaveToken = true,
            canRestoreToVerified = true,
            showClearSavedLogin = true,
            headline = LOGIN_AVAILABLE_HEADLINE,
            explanation = "You can keep this login on this device while the session is valid. If it expires, use your password manager or sign in again.",
            mode = NativeAuthMode.Persistent,
            persistenceOptInRequired = true,
            canRecheckHeldSession = true,
        )
    }
    if (mode == NativeAuthMode.SessionOnly) {
        return MemberLoginPolicy(
            canShowCredentialForm = true,
            canCallLoginNetwork = true,
            canSaveToken = false,
            canRestoreToVerified = false,
            showClearSavedLogin = true,
            headline = LOGIN_AVAILABLE_HEADLINE,
            explanation = "Sign-in is available for this app session.",
            mode = NativeAuthMode.SessionOnly,
            canRecheckHeldSession = true,
        )
    }
    return MemberLoginPolicy(
        canShowCredentialForm = false,
        canCallLoginNetwork = false,
        canSaveToken = false,
        canRestoreToVerified = false,
        showClearSavedLogin = true,
        headline = memberStatusLabel(MemberSessionStatus.IdentityLocked),
        explanation = "Sign-in isn't available in this version. You can remove a saved login; your Library stays unchanged.",
        mode = NativeAuthMode.Unavailable,
    )
}

internal fun memberSignInAllowed(
    contract: IdentityContractAvailability?,
    verifierInstalled: Boolean = false,
    restartProofApproved: Boolean = false,
): Boolean {
    val gate = memberLoginGate(contract, verifierInstalled, restartProofApproved)
    return gate.canShowCredentialForm && gate.canCallLoginNetwork
}

internal fun memberTokenSaveAllowed(
    contract: IdentityContractAvailability?,
    verifierInstalled: Boolean = false,
    restartProofApproved: Boolean = false,
): Boolean = memberLoginGate(contract, verifierInstalled, restartProofApproved).canSaveToken
