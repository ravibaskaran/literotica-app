package com.litapp.account

/**
 * A-02 login gate. Native credential collection, network sign-in and token
 * persistence require both an approved identity contract and a usable installed
 * verifier. The gate never confirms identity and never enables cold restore.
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
) {
    val preservesGuestAccess: Boolean get() = true
}

private const val LOGIN_AVAILABLE_HEADLINE = "Native sign-in available"

/** Single production switch: no approved verifier adapter is installed until A-03 enables it. */
internal const val APPROVED_IDENTITY_VERIFIER_INSTALLED = false

internal fun memberLoginGate(
    contract: IdentityContractAvailability?,
    verifierInstalled: Boolean = false,
): MemberLoginPolicy {
    val approved = contract != null &&
        contract is IdentityContractAvailability.Approved &&
        hasApprovedIndependentIdentityContract(contract)
    val browserLabel = BrowserDestination.Account.action
    if (approved && verifierInstalled) {
        return MemberLoginPolicy(
            canShowCredentialForm = true,
            canCallLoginNetwork = true,
            canSaveToken = true,
            // Cold restore needs its own approved proof and is not granted by fresh sign-in.
            canRestoreToVerified = false,
            showBrowserControlPanel = true,
            showClearSavedLogin = true,
            headline = LOGIN_AVAILABLE_HEADLINE,
            explanation = "An approved identity verifier is installed, so native sign-in is enabled. " +
                "Identity is confirmed only by the verifier result; sign-in is not assumed to unlock member features. " +
                "Cold restore stays disabled until a separate restore proof is approved.",
            browserButtonLabel = browserLabel,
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
    )
}

internal fun memberSignInAllowed(
    contract: IdentityContractAvailability?,
    verifierInstalled: Boolean = false,
): Boolean {
    val gate = memberLoginGate(contract, verifierInstalled)
    return gate.canShowCredentialForm && gate.canCallLoginNetwork
}

internal fun memberTokenSaveAllowed(
    contract: IdentityContractAvailability?,
    verifierInstalled: Boolean = false,
): Boolean = memberLoginGate(contract, verifierInstalled).canSaveToken
