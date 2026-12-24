package com.litapp.account

import com.litapp.core.MemberReadAcceptance
import com.litapp.core.MemberReadIssue

/**
 * H-02 identity policy. List success, decoded JWT claims, a fresh login response
 * and local expiry are never independent identity confirmation. H-02 v2 uses an
 * application trust decision: a fresh attempt-bound issuance followed by a
 * session-dependent Current Activity member read. Cold restore remains separate
 * and fail-closed until an approved restart proof exists.
 */
internal enum class IdentityConfirmationMethod {
    IndependentApproved,
    FreshSessionMemberRead,
    LoginResponseOnly,
    None,
}

internal const val DEFAULT_IDENTITY_RECHECK_BOUND = 1
internal const val H02_V2_FRESH_SESSION_CONTRACT_REFERENCE = "h-02-v2-fresh-session-member-read"
internal const val NO_APPROVED_IDENTITY_CONTRACT_REASON =
    "No approved independent identity confirmation contract is available."

internal sealed interface IdentityContractAvailability {
    val method: IdentityConfirmationMethod

    data class Approved(
        val contractReference: String,
        override val method: IdentityConfirmationMethod = IdentityConfirmationMethod.IndependentApproved,
    ) : IdentityContractAvailability

    data class Unavailable(
        override val method: IdentityConfirmationMethod = IdentityConfirmationMethod.None,
        val reason: String = NO_APPROVED_IDENTITY_CONTRACT_REASON,
    ) : IdentityContractAvailability
}

/** Production H-02 v2 state: fresh session issuance + session-dependent member read is approved. */
internal fun identityContractAvailability(): IdentityContractAvailability =
    IdentityContractAvailability.Approved(
        contractReference = H02_V2_FRESH_SESSION_CONTRACT_REFERENCE,
        method = IdentityConfirmationMethod.FreshSessionMemberRead,
    )

internal fun hasApprovedIndependentIdentityContract(
    contract: IdentityContractAvailability = identityContractAvailability(),
): Boolean {
    val approved = contract as? IdentityContractAvailability.Approved ?: return false
    return approved.method == IdentityConfirmationMethod.IndependentApproved &&
        approved.contractReference.isNotBlank()
}

internal fun hasApprovedFreshSessionContract(
    contract: IdentityContractAvailability?,
): Boolean {
    val approved = contract as? IdentityContractAvailability.Approved ?: return false
    if (approved.contractReference.isBlank()) return false
    return approved.method == IdentityConfirmationMethod.IndependentApproved ||
        approved.method == IdentityConfirmationMethod.FreshSessionMemberRead
}

internal enum class IdentityUnconfirmedReason {
    NoApprovedContract,
    ListResponseOnly,
    DecodedTokenClaims,
    LoginResponseOnly,
    ExpiryAdvisoryOnly,
    ClockChanged,
    RestrictedScope,
    MalformedReturnedIdentity,
    RestartProofNotApproved,
}

internal enum class IdentityRejectedReason {
    RevokedCredentials,
    AccountMismatch,
    InvalidExpectedAccount,
}

internal enum class IdentityTransientReason {
    ChallengeRequired,
    Offline,
    Timeout,
    RateLimited,
    ServiceUnavailable,
    NotFound,
}

internal sealed interface IdentityConfirmationOutcome {
    data class Confirmed(
        val accountUserId: Long,
        val contractReference: String,
    ) : IdentityConfirmationOutcome

    data class Unconfirmed(val reason: IdentityUnconfirmedReason) : IdentityConfirmationOutcome
    data class Rejected(val reason: IdentityRejectedReason) : IdentityConfirmationOutcome
    data class TransientFailure(val reason: IdentityTransientReason) : IdentityConfirmationOutcome
}

internal enum class IdentityStatusHint {
    Verified,
    Locked,
    ChallengeRequired,
    SessionEnded,
    Unavailable,
    RateLimited,
}

internal data class IdentityDecision(
    val outcome: IdentityConfirmationOutcome,
    val canExposePrivateContent: Boolean,
    val shouldQuarantineCredentials: Boolean,
    val shouldClearSession: Boolean,
    val nextStatusHint: IdentityStatusHint,
    val explanation: String?,
    val allowRetry: Boolean,
    val retryBound: Int,
) {
    val preservesGuestAccess: Boolean get() = true
}

internal enum class ExpiryAdvisory {
    Active,
    Expired,
    Absent,
    Malformed,
    ClockMovedBackward,
}

internal fun assessLocalExpiry(
    expiresAtEpochSeconds: Long,
    nowEpochSeconds: Long,
    previousNowEpochSeconds: Long? = null,
): ExpiryAdvisory = when {
    expiresAtEpochSeconds < 0L -> ExpiryAdvisory.Malformed
    expiresAtEpochSeconds == 0L -> ExpiryAdvisory.Absent
    previousNowEpochSeconds != null && nowEpochSeconds < previousNowEpochSeconds -> ExpiryAdvisory.ClockMovedBackward
    nowEpochSeconds >= expiresAtEpochSeconds -> ExpiryAdvisory.Expired
    else -> ExpiryAdvisory.Active
}

internal enum class LocalIdentityEvidence {
    ListResponseOk,
    DecodedTokenClaims,
    LoginResponse,
}

internal fun evaluateLocalIdentityEvidence(evidence: LocalIdentityEvidence): IdentityConfirmationOutcome =
    when (evidence) {
        LocalIdentityEvidence.ListResponseOk ->
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.ListResponseOnly)
        LocalIdentityEvidence.DecodedTokenClaims ->
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.DecodedTokenClaims)
        LocalIdentityEvidence.LoginResponse ->
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.LoginResponseOnly)
    }

internal fun evaluateExpiryAdvisory(advisory: ExpiryAdvisory): IdentityConfirmationOutcome = when (advisory) {
    ExpiryAdvisory.ClockMovedBackward ->
        IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.ClockChanged)
    ExpiryAdvisory.Active,
    ExpiryAdvisory.Expired,
    ExpiryAdvisory.Absent,
    ExpiryAdvisory.Malformed,
    -> IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.ExpiryAdvisoryOnly)
}

/**
 * Maps the session-dependent Current Activity acceptance read into the shared identity
 * outcome. Accepted empty and accepted rows both confirm only the session's parsed
 * subject as routing hints; the server still controls access to every endpoint.
 */
internal fun classifyMemberReadAcceptance(
    acceptance: MemberReadAcceptance,
    accountUserId: Long,
): IdentityConfirmationOutcome = when (acceptance) {
    is MemberReadAcceptance.Accepted ->
        if (accountUserId <= 0L) {
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.InvalidExpectedAccount)
        } else {
            IdentityConfirmationOutcome.Confirmed(accountUserId, H02_V2_FRESH_SESSION_CONTRACT_REFERENCE)
        }
    is MemberReadAcceptance.Rejected -> when (acceptance.issue) {
        MemberReadIssue.GuestFallback,
        MemberReadIssue.UnexpectedShape,
        MemberReadIssue.InvalidToken,
        -> IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.MalformedReturnedIdentity)
    }
    is MemberReadAcceptance.Challenge ->
        IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.ChallengeRequired)
    is MemberReadAcceptance.Unauthorized ->
        IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.RevokedCredentials)
    is MemberReadAcceptance.Offline ->
        IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline)
    is MemberReadAcceptance.RateLimited ->
        IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.RateLimited)
    is MemberReadAcceptance.Unavailable ->
        IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.ServiceUnavailable)
}

internal fun evaluateReturnedIdentity(
    expectedUserId: Long,
    returnedUserId: Long?,
    contract: IdentityContractAvailability,
): IdentityConfirmationOutcome {
    if (!hasApprovedIndependentIdentityContract(contract)) {
        return IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract)
    }
    val approved = contract as IdentityContractAvailability.Approved
    if (expectedUserId <= 0L) {
        return IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.InvalidExpectedAccount)
    }
    if (returnedUserId == null || returnedUserId <= 0L) {
        return IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.MalformedReturnedIdentity)
    }
    if (returnedUserId != expectedUserId) {
        return IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.AccountMismatch)
    }
    return IdentityConfirmationOutcome.Confirmed(expectedUserId, approved.contractReference)
}

internal enum class IdentityCheckSignal {
    Unauthorized401,
    Forbidden403,
    RestrictedScope,
    ChallengeRequired,
    Offline,
    Timeout,
    RateLimited429,
    ServiceUnavailable,
    NotFound,
}

internal fun classifyIdentityCheckSignal(signal: IdentityCheckSignal): IdentityConfirmationOutcome = when (signal) {
    IdentityCheckSignal.Unauthorized401 ->
        IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.RevokedCredentials)
    IdentityCheckSignal.Forbidden403,
    IdentityCheckSignal.RestrictedScope,
    -> IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.RestrictedScope)
    IdentityCheckSignal.ChallengeRequired ->
        IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.ChallengeRequired)
    IdentityCheckSignal.Offline ->
        IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline)
    IdentityCheckSignal.Timeout ->
        IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Timeout)
    IdentityCheckSignal.RateLimited429 ->
        IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.RateLimited)
    IdentityCheckSignal.ServiceUnavailable ->
        IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.ServiceUnavailable)
    IdentityCheckSignal.NotFound ->
        IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.NotFound)
}

internal fun decideIdentity(
    outcome: IdentityConfirmationOutcome,
    retryBound: Int = DEFAULT_IDENTITY_RECHECK_BOUND,
    sessionOnly: Boolean = false,
): IdentityDecision = when (outcome) {
    is IdentityConfirmationOutcome.Confirmed -> IdentityDecision(
        outcome = outcome,
        canExposePrivateContent = true,
        shouldQuarantineCredentials = false,
        shouldClearSession = false,
        nextStatusHint = IdentityStatusHint.Verified,
        explanation = null,
        allowRetry = false,
        retryBound = 0,
    )
    is IdentityConfirmationOutcome.Unconfirmed -> IdentityDecision(
        outcome = outcome,
        canExposePrivateContent = false,
        shouldQuarantineCredentials = true,
        shouldClearSession = false,
        nextStatusHint = IdentityStatusHint.Locked,
        explanation = identityExplanationFor(outcome.reason, sessionOnly),
        allowRetry = false,
        retryBound = 0,
    )
    is IdentityConfirmationOutcome.Rejected -> IdentityDecision(
        outcome = outcome,
        canExposePrivateContent = false,
        shouldQuarantineCredentials = true,
        shouldClearSession = true,
        nextStatusHint = IdentityStatusHint.SessionEnded,
        explanation = identityExplanationFor(outcome.reason, sessionOnly),
        allowRetry = false,
        retryBound = 0,
    )
    is IdentityConfirmationOutcome.TransientFailure -> {
        val bound = retryBound.coerceAtLeast(0)
        IdentityDecision(
            outcome = outcome,
            canExposePrivateContent = false,
            shouldQuarantineCredentials = true,
            shouldClearSession = false,
            nextStatusHint = when (outcome.reason) {
                IdentityTransientReason.ChallengeRequired -> IdentityStatusHint.ChallengeRequired
                IdentityTransientReason.RateLimited -> IdentityStatusHint.RateLimited
                IdentityTransientReason.Offline,
                IdentityTransientReason.Timeout,
                IdentityTransientReason.ServiceUnavailable,
                IdentityTransientReason.NotFound,
                -> IdentityStatusHint.Unavailable
            },
            explanation = identityExplanationFor(outcome.reason, sessionOnly),
            allowRetry = bound > 0,
            retryBound = bound,
        )
    }
}

internal enum class IdentityRecheckDenial {
    StaleGeneration,
    AlreadyInFlight,
    RetryBoundReached,
}

internal sealed interface IdentityRecheckDecision {
    data class Recheck(
        val resultGeneration: Long,
        val retryBound: Int,
    ) : IdentityRecheckDecision

    data class Deny(val reason: IdentityRecheckDenial) : IdentityRecheckDecision
}

internal fun decideIdentityRecheck(
    resultGeneration: Long,
    currentGeneration: Long,
    rejectedGeneration: Long?,
    completedRechecks: Int,
    recheckInFlight: Boolean,
    retryBound: Int = DEFAULT_IDENTITY_RECHECK_BOUND,
): IdentityRecheckDecision {
    if (resultGeneration != currentGeneration) {
        return IdentityRecheckDecision.Deny(IdentityRecheckDenial.StaleGeneration)
    }
    if (recheckInFlight) {
        return IdentityRecheckDecision.Deny(IdentityRecheckDenial.AlreadyInFlight)
    }
    val bound = retryBound.coerceAtLeast(0)
    if (bound == 0) {
        return IdentityRecheckDecision.Deny(IdentityRecheckDenial.RetryBoundReached)
    }
    val completed = if (rejectedGeneration == null || rejectedGeneration == resultGeneration) {
        completedRechecks.coerceAtLeast(0)
    } else {
        0
    }
    if (completed >= bound) {
        return IdentityRecheckDecision.Deny(IdentityRecheckDenial.RetryBoundReached)
    }
    return IdentityRecheckDecision.Recheck(resultGeneration, bound)
}

private fun identityExplanationFor(
    reason: IdentityUnconfirmedReason,
    sessionOnly: Boolean = false,
): String = when (reason) {
    IdentityUnconfirmedReason.NoApprovedContract ->
        "Private account content stays locked because this app has no approved independent way to confirm " +
            "your Literotica identity. This is a known native blocker, not a section error, and signing in " +
            "again does not replace the missing check. Guest and public features remain available."
    IdentityUnconfirmedReason.ListResponseOnly ->
        "Private account content stays locked. A Lists response is not proof of your identity; an approved " +
            "independent identity check is required."
    IdentityUnconfirmedReason.DecodedTokenClaims ->
        "Private account content stays locked. Decoded sign-in token claims are not proof of your identity; " +
            "an approved independent identity check is required."
    IdentityUnconfirmedReason.LoginResponseOnly ->
        "Private account content stays locked. A fresh login response alone is not an approved independent " +
            "identity check, and no extra endpoint was probed."
    IdentityUnconfirmedReason.ExpiryAdvisoryOnly ->
        "Private account content stays locked. A missing, malformed or expired local expiry time is advisory " +
            "only and does not confirm or revoke your identity."
    IdentityUnconfirmedReason.ClockChanged ->
        "Private account content stays locked. The device clock changed, so local expiry cannot confirm " +
            "your identity. Retry an approved check when the clock is stable."
    IdentityUnconfirmedReason.RestrictedScope ->
        if (sessionOnly) {
            "Private account content stays locked because Literotica did not allow enough access to confirm " +
                "this account. Sign in again."
        } else {
            "Private account content stays locked because Literotica did not allow enough access to confirm " +
                "this account. Your saved login is kept on this device."
        }
    IdentityUnconfirmedReason.MalformedReturnedIdentity ->
        if (sessionOnly) {
            "Private account content stays locked because the confirmation response was missing or malformed. " +
                "Sign in again."
        } else {
            "Private account content stays locked because the identity response was missing or malformed. " +
                "Your saved login is kept on this device; retry later."
        }
    IdentityUnconfirmedReason.RestartProofNotApproved ->
        if (sessionOnly) {
            "Sign in again for this session; private account content stays locked."
        } else {
            "Saved login cannot be restored to a verified session without an approved password-free restart " +
                "proof. Sign in again for this session; private account content stays locked."
        }
}

private fun identityExplanationFor(
    reason: IdentityRejectedReason,
    sessionOnly: Boolean = false,
): String = when (reason) {
    IdentityRejectedReason.RevokedCredentials ->
        "Your session has ended or was revoked. Sign in again to view member content."
    IdentityRejectedReason.AccountMismatch ->
        if (sessionOnly) {
            "The confirmed account did not match this sign-in. Sign in again to view member content."
        } else {
            "The confirmed identity did not match the account saved on this device. Sign in again to view member content."
        }
    IdentityRejectedReason.InvalidExpectedAccount ->
        if (sessionOnly) {
            "This sign-in could not be identified safely. Sign in again to view member content."
        } else {
            "The saved account could not be identified safely. Sign in again to view member content."
        }
}

private fun identityExplanationFor(
    reason: IdentityTransientReason,
    sessionOnly: Boolean = false,
): String = when (reason) {
    IdentityTransientReason.ChallengeRequired ->
        "Literotica needs a manual verification before member content can load. Complete verification in " +
            "the app, then retry."
    IdentityTransientReason.Offline ->
        if (sessionOnly) {
            "Couldn't reach Literotica to confirm this session. Retry when connected."
        } else {
            "Couldn't reach Literotica to confirm your session. Your saved login is quarantined on this device; " +
                "retry when connected."
        }
    IdentityTransientReason.Timeout ->
        if (sessionOnly) {
            "Literotica took too long to confirm this session. Retry when connected."
        } else {
            "Literotica took too long to confirm your session. Your saved login is quarantined on this device; " +
                "retry when connected."
        }
    IdentityTransientReason.RateLimited ->
        if (sessionOnly) {
            "Literotica is rate limiting requests. Retry later."
        } else {
            "Literotica is rate limiting identity checks. Your saved login is quarantined on this device; retry later."
        }
    IdentityTransientReason.ServiceUnavailable ->
        if (sessionOnly) {
            "Literotica could not confirm this session right now. Retry later."
        } else {
            "Literotica could not confirm your session right now. Your saved login is quarantined on this device; " +
                "retry later."
        }
    IdentityTransientReason.NotFound ->
        if (sessionOnly) {
            "The confirmation check was not available. Retry later."
        } else {
            "The identity check was not available. Your saved login is quarantined on this device; retry later."
        }
}
