package com.litapp.account

/**
 * Where a member-session verification was started. The identity outcome decision is
 * shared, but the transport/capability differs: fresh sign-in uses the login transport,
 * foreground retry rechecks a held session, and cold restore reads a saved credential
 * and therefore requires Persistent mode with the approved restart proof (H-02 v2 member read).
 */
internal enum class MemberVerificationOrigin {
    FreshSignIn,
    ForegroundRetry,
    ColdRestore,
}

internal data class MemberVerificationCapability(
    val origin: MemberVerificationOrigin,
    val canVerify: Boolean,
    val usesLoginTransport: Boolean,
    val usesSavedCredential: Boolean,
    val persistenceCapableAfterSuccess: Boolean,
)

internal fun memberVerificationCapability(
    origin: MemberVerificationOrigin,
    policy: MemberLoginPolicy,
): MemberVerificationCapability {
    val canVerify = when (origin) {
        MemberVerificationOrigin.FreshSignIn ->
            policy.mode != NativeAuthMode.Unavailable && policy.canCallLoginNetwork
        MemberVerificationOrigin.ForegroundRetry ->
            policy.mode != NativeAuthMode.Unavailable && policy.canRecheckHeldSession
        MemberVerificationOrigin.ColdRestore ->
            policy.mode == NativeAuthMode.Persistent && policy.canRestoreToVerified
    }
    return MemberVerificationCapability(
        origin = origin,
        canVerify = canVerify,
        usesLoginTransport = origin == MemberVerificationOrigin.FreshSignIn && canVerify,
        usesSavedCredential = origin == MemberVerificationOrigin.ColdRestore && canVerify,
        persistenceCapableAfterSuccess =
            origin == MemberVerificationOrigin.FreshSignIn && canVerify && policy.canSaveToken,
    )
}

/**
 * Single verification decision for fresh sign-in, foreground retry and cold restore.
 * An origin whose transport/capability is not approved fails closed instead of borrowing
 * another lane's transport (for example SessionOnly cannot restore a saved credential).
 */
internal fun decideMemberVerification(
    origin: MemberVerificationOrigin,
    outcome: IdentityConfirmationOutcome,
    policy: MemberLoginPolicy,
    retryBound: Int = DEFAULT_IDENTITY_RECHECK_BOUND,
): IdentityDecision {
    if (!memberVerificationCapability(origin, policy).canVerify) {
        val reason = if (origin == MemberVerificationOrigin.ColdRestore &&
            policy.mode != NativeAuthMode.Unavailable
        ) {
            IdentityUnconfirmedReason.RestartProofNotApproved
        } else {
            IdentityUnconfirmedReason.NoApprovedContract
        }
        return decideIdentity(
            IdentityConfirmationOutcome.Unconfirmed(reason),
            retryBound = 0,
            sessionOnly = policy.mode == NativeAuthMode.SessionOnly,
        )
    }
    return decideIdentity(outcome, retryBound, sessionOnly = policy.mode == NativeAuthMode.SessionOnly)
}

/** Shared fail-closed decision when no approved verifier result is available for this origin. */
internal fun failClosedVerificationDecision(
    origin: MemberVerificationOrigin,
    policy: MemberLoginPolicy,
): IdentityDecision = decideMemberVerification(
    origin,
    IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract),
    policy,
)
