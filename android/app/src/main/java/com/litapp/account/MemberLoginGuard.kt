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
    val showBrowserControlPanel: Boolean,
    val showClearSavedLogin: Boolean,
    val headline: String,
    val explanation: String,
    val browserButtonLabel: String,
    val mode: NativeAuthMode = NativeAuthMode.Unavailable,
    /** Capability says saving is possible; the user must still opt in explicitly before any write. */
    val persistenceOptInRequired: Boolean = false,
    /** Rechecking a held session is a distinct capability from showing/using fresh sign-in. */
    val canRecheckHeldSession: Boolean = canShowCredentialForm,
) {
    val preservesGuestAccess: Boolean get() = true
}

private const val LOGIN_AVAILABLE_HEADLINE = "Native sign-in available"

/** Single production switch: no approved verifier adapter is installed until A-03 enables it. */
internal const val APPROVED_IDENTITY_VERIFIER_INSTALLED = false

/** No approved password-free restart proof exists, so Persistent (A) stays off in production. */
internal const val APPROVED_RESTART_PROOF_INSTALLED = false

internal fun memberLoginGate(
    contract: IdentityContractAvailability?,
    verifierInstalled: Boolean = false,
    restartProofApproved: Boolean = false,
): MemberLoginPolicy {
    val approved = contract != null &&
        contract is IdentityContractAvailability.Approved &&
        hasApprovedIndependentIdentityContract(contract)
    val browserLabel = BrowserDestination.Account.action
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
            showBrowserControlPanel = true,
            showClearSavedLogin = true,
            headline = LOGIN_AVAILABLE_HEADLINE,
            explanation = "An approved identity verifier is installed and restart proof is approved, so native " +
                "sign-in is enabled for this session and can be saved for password-free restart only with " +
                "your explicit opt-in. Without opt-in nothing is saved. " +
                "Identity is confirmed only by the verifier result; sign-in is not assumed to unlock member features. " +
                "Restoring after restart still requires an approved identity recheck.",
            browserButtonLabel = browserLabel,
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
            showBrowserControlPanel = true,
            showClearSavedLogin = true,
            headline = LOGIN_AVAILABLE_HEADLINE,
            explanation = "An approved identity verifier is installed, so native sign-in is enabled in session-only " +
                "mode. Identity is confirmed only by the verifier result; sign-in is not assumed to unlock member " +
                "features. No persistence: the login is not saved on this device, and cold restore stays disabled " +
                "until a separate restart proof is approved.",
            browserButtonLabel = browserLabel,
            mode = NativeAuthMode.SessionOnly,
            canRecheckHeldSession = true,
        )
    }
    val recovery = memberRecoveryMessage(MemberSessionStatus.IdentityLocked).orEmpty()
    val reason = if (approved) {
        "An approved identity contract is recorded, but no usable verifier is installed in this build."
    } else {
        NO_APPROVED_IDENTITY_CONTRACT_REASON
    }
    return MemberLoginPolicy(
        canShowCredentialForm = false,
        canCallLoginNetwork = false,
        canSaveToken = false,
        canRestoreToVerified = false,
        showBrowserControlPanel = true,
        showClearSavedLogin = true,
        headline = memberStatusLabel(MemberSessionStatus.IdentityLocked),
        explanation = "$recovery $reason Native sign-in is disabled and no credentials are requested. " +
            "Website sign-in does not sign you in to this app. You can clear a previously saved login on this device; " +
            "local Library stays untouched.",
        browserButtonLabel = browserLabel,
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
