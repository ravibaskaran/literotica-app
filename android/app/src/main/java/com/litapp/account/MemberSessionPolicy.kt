package com.litapp.account

import com.litapp.core.MemberSession

/** Account-scoped section identity used for the optional post-sign-in return route. */
enum class AccountSection { Home, Activity, Lists, Collections, Following, Tools }

/**
 * In-memory pending destination only. It is never serialized or written to disk,
 * so private routes and queries do not survive logout or process death.
 */
data class PendingMemberRoute(
    val section: AccountSection,
    val expectedUserId: Long? = null,
    val listId: Int? = null,
)

enum class MemberSessionStatus {
    SignedOut,
    Restoring,
    Verifying,
    Verified,
    Unavailable,
    ChallengeRequired,
    ExpiredOrRevoked,
    RateLimited,
    /** No approved independent identity contract: keep private member UI locked. */
    IdentityLocked,
}

/** Result of a bounded authorized member request, classified without exposing private data. */
sealed interface MemberCheckOutcome {
    data object Ok : MemberCheckOutcome
    data object Unauthorized : MemberCheckOutcome
    data object Offline : MemberCheckOutcome
    data class Challenge(val verifyUrl: String?) : MemberCheckOutcome
    data object RateLimited : MemberCheckOutcome
    data object NotFound : MemberCheckOutcome
    data object Unavailable : MemberCheckOutcome
    /** Independent identity confirmation is unavailable; credentials stay quarantined. */
    data object IdentityUnconfirmed : MemberCheckOutcome
}

internal fun isValidRestoredSession(session: MemberSession): Boolean =
    session.jwt.isNotBlank() && session.userId > 0L

internal fun hasKnownLocalExpiry(session: MemberSession): Boolean =
    session.expiresAtEpochSeconds > 0L

/**
 * A local clock value is advisory only. A passed or missing expiry is not proof
 * of server revocation; callers verify with a bounded authorized request first.
 */
internal fun isLocallyExpired(session: MemberSession, nowEpochSeconds: Long): Boolean =
    hasKnownLocalExpiry(session) && nowEpochSeconds >= session.expiresAtEpochSeconds

internal fun needsVerificationBeforeUse(
    session: MemberSession?,
    status: MemberSessionStatus,
    nowEpochSeconds: Long,
): Boolean = session != null && (
    (status != MemberSessionStatus.Verified && status != MemberSessionStatus.IdentityLocked) ||
        (status == MemberSessionStatus.Verified &&
            checkActivationCandidate(session, nowEpochSeconds) != ActivationCandidateCheck.Eligible)
    )

/**
 * Cold restore/foreground recheck keeps transient failures retryable instead of locking
 * the saved login behind the non-retryable IdentityLocked surface.
 */
internal fun memberCheckOutcomeForRecheck(decision: IdentityDecision): MemberCheckOutcome =
    when (val outcome = decision.outcome) {
        is IdentityConfirmationOutcome.TransientFailure -> when (outcome.reason) {
            IdentityTransientReason.ChallengeRequired -> MemberCheckOutcome.Unavailable
            IdentityTransientReason.Offline, IdentityTransientReason.Timeout -> MemberCheckOutcome.Offline
            IdentityTransientReason.RateLimited -> MemberCheckOutcome.RateLimited
            IdentityTransientReason.ServiceUnavailable, IdentityTransientReason.NotFound -> MemberCheckOutcome.Unavailable
        }
        is IdentityConfirmationOutcome.Rejected -> MemberCheckOutcome.Unauthorized
        is IdentityConfirmationOutcome.Confirmed -> MemberCheckOutcome.Ok
        is IdentityConfirmationOutcome.Unconfirmed -> MemberCheckOutcome.IdentityUnconfirmed
    }

internal fun classifyMemberCheck(outcome: MemberCheckOutcome): MemberSessionStatus = when (outcome) {
    MemberCheckOutcome.Ok -> MemberSessionStatus.Verified
    MemberCheckOutcome.Unauthorized -> MemberSessionStatus.ExpiredOrRevoked
    MemberCheckOutcome.Offline -> MemberSessionStatus.Unavailable
    is MemberCheckOutcome.Challenge -> MemberSessionStatus.ChallengeRequired
    MemberCheckOutcome.RateLimited -> MemberSessionStatus.RateLimited
    MemberCheckOutcome.IdentityUnconfirmed -> MemberSessionStatus.IdentityLocked
    MemberCheckOutcome.NotFound,
    MemberCheckOutcome.Unavailable,
    -> MemberSessionStatus.Unavailable
}

/** Only a confirmed Unauthorized check may clear a stored session or require a fresh sign-in. */
internal fun shouldClearSessionAfterRecheck(outcome: MemberCheckOutcome): Boolean =
    outcome == MemberCheckOutcome.Unauthorized

internal fun canUseMemberCredentials(status: MemberSessionStatus, quarantined: Boolean): Boolean =
    status == MemberSessionStatus.Verified && !quarantined

internal fun isStaleMemberResult(resultGeneration: Long, currentGeneration: Long): Boolean =
    resultGeneration != currentGeneration

internal fun shouldResumePendingRoute(
    pending: PendingMemberRoute?,
    resultGeneration: Long,
    currentGeneration: Long,
    verifiedUserId: Long,
    status: MemberSessionStatus,
    cancelled: Boolean = false,
): Boolean {
    if (pending == null || cancelled) return false
    if (isStaleMemberResult(resultGeneration, currentGeneration)) return false
    if (status != MemberSessionStatus.Verified) return false
    return pending.expectedUserId == null || pending.expectedUserId == verifiedUserId
}

internal fun persistenceWarningForWrite(failed: Boolean): String? =
    if (failed) {
        "Signed in for this session, but the login could not be saved on this device. You will need to sign in again after the app closes."
    } else {
        null
    }

internal fun memberRecoveryMessage(
    status: MemberSessionStatus,
    sessionOnly: Boolean = false,
): String? = when (status) {
    MemberSessionStatus.SignedOut -> null
    MemberSessionStatus.Restoring ->
        if (sessionOnly) "Checking your session." else "Checking your saved session on this device."
    MemberSessionStatus.Verifying -> "Confirming your session with Literotica."
    MemberSessionStatus.Verified -> null
    MemberSessionStatus.Unavailable ->
        if (sessionOnly) {
            "Couldn't reach Literotica to confirm this session. Retry when connected."
        } else {
            "Couldn't reach Literotica to confirm your session. Your saved login is kept on this device; retry when connected."
        }
    MemberSessionStatus.ChallengeRequired -> "Literotica needs a manual verification before member content can load."
    MemberSessionStatus.ExpiredOrRevoked -> "Your session has ended. Sign in again to view member content."
    MemberSessionStatus.RateLimited ->
        if (sessionOnly) "Literotica is rate limiting requests. Retry later."
        else "Literotica is rate limiting requests. Your saved login is kept; retry later."
    MemberSessionStatus.IdentityLocked ->
        if (sessionOnly) {
            "This app cannot confirm this sign-in right now. Sign in again later. Public browsing and reading still work without signing in."
        } else {
            "This app cannot independently confirm your Literotica identity yet. Member Activity and website Lists stay locked. Public browsing and reading still work without signing in; use the website in your browser for account tools."
        }
}

internal fun memberStatusLabel(status: MemberSessionStatus): String = when (status) {
    MemberSessionStatus.SignedOut -> "Signed out"
    MemberSessionStatus.Restoring -> "Restoring session"
    MemberSessionStatus.Verifying -> "Confirming session"
    MemberSessionStatus.Verified -> "Session confirmed"
    MemberSessionStatus.Unavailable -> "Session unverified"
    MemberSessionStatus.ChallengeRequired -> "Verification required"
    MemberSessionStatus.ExpiredOrRevoked -> "Sign-in required"
    MemberSessionStatus.RateLimited -> "Session unverified"
    MemberSessionStatus.IdentityLocked -> "Identity confirmation unavailable"
}
