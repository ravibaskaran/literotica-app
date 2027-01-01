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

/**
 * AUTH68 saved-login diagnosis. One value per disposition the account contract must keep
 * apart, so a lost login can be explained without a history log: the value is derived from
 * the current read/write/verification evidence and never records identifiers, expiry
 * instants, queries, cookies or raw responses. A local expiry is deliberately separate from
 * a server rejection, and every transient value implies the saved record was kept.
 */
internal enum class SavedLoginDiagnosis {
    /** Storage reports no record: never saved, or already physically removed. */
    NoSavedLogin,
    /** This build or this user's choice keeps the session for the process only. */
    SessionOnly,
    /** An opted-in write committed, so the next launch can offer the saved login. */
    SavedWriteSucceeded,
    /** An opted-in write did not commit; the session stays for this process only. */
    SaveWriteFailed,
    /** The saved record's own expiry has passed on this device's clock, not a server verdict. */
    LocallyExpired,
    /** An authorized read was refused: the saved session is no longer usable. */
    ServerRejected,
    /** Offline, timeout, not found or an unclassified service error; the record is kept. */
    NetworkTemporary,
    /** The site is rate limiting requests; the record is kept and retried later. */
    RateLimited,
    /** Manual verification is required before private content can load; the record is kept. */
    VerificationChallenge,
    /** Key-store or storage could not be read now; the record was not erased. */
    StorageUnavailable,
    /** Missing key or corrupt record: unrecoverable, needs removal or a fresh sign-in. */
    Unrecoverable,
    /** The user removed the saved login or signed out on this device. */
    RemovedByUser,
    /** A saved record was read, verified and promoted for this launch. */
    Restored,
}

/** Classifies a cold-restore vault read. A registered clear outranks whatever storage holds. */
internal fun savedLoginDiagnosisForRead(
    outcome: VaultReadOutcome,
    pendingClear: Boolean,
): SavedLoginDiagnosis = when {
    pendingClear -> SavedLoginDiagnosis.RemovedByUser
    outcome is VaultReadOutcome.Restored -> SavedLoginDiagnosis.Restored
    outcome is VaultReadOutcome.TransientFailure -> SavedLoginDiagnosis.StorageUnavailable
    outcome is VaultReadOutcome.Unrecoverable -> SavedLoginDiagnosis.Unrecoverable
    else -> SavedLoginDiagnosis.NoSavedLogin
}

/** Classifies what the sign-in attempt managed to persist, independently of read state. */
internal fun savedLoginDiagnosisForWrite(persistence: NativeAuthPersistence): SavedLoginDiagnosis =
    when (persistence) {
        is NativeAuthPersistence.Saved -> SavedLoginDiagnosis.SavedWriteSucceeded
        is NativeAuthPersistence.Failed -> SavedLoginDiagnosis.SaveWriteFailed
        NativeAuthPersistence.NotPersisted,
        NativeAuthPersistence.OptedOut,
        -> SavedLoginDiagnosis.SessionOnly
    }

/**
 * Classifies a held session before any authorized read is sent. An unusable or expired
 * record is not proof of server revocation, so it never maps to [SavedLoginDiagnosis.ServerRejected].
 */
internal fun savedLoginDiagnosisForVerification(check: ActivationCandidateCheck): SavedLoginDiagnosis =
    when (check) {
        ActivationCandidateCheck.Eligible -> SavedLoginDiagnosis.Restored
        ActivationCandidateCheck.Expired,
        ActivationCandidateCheck.MissingExpiry,
        ActivationCandidateCheck.MalformedExpiry,
        -> SavedLoginDiagnosis.LocallyExpired
        ActivationCandidateCheck.InvalidToken,
        ActivationCandidateCheck.InvalidSubject,
        -> SavedLoginDiagnosis.Unrecoverable
    }

/**
 * Classifies a bounded authorized read result. A 401 is the only confirmed rejection, but a
 * locally expired held session is reduced to the same check outcome, so classify expiry with
 * [savedLoginDiagnosisForVerification] before this call.
 * Null means the result is not a saved-login disposition: the identity lock keeps its own
 * locked surface and says nothing about whether this device holds a usable record.
 */
internal fun savedLoginDiagnosisForCheck(outcome: MemberCheckOutcome): SavedLoginDiagnosis? =
    when (outcome) {
        MemberCheckOutcome.Ok -> SavedLoginDiagnosis.Restored
        MemberCheckOutcome.Unauthorized -> SavedLoginDiagnosis.ServerRejected
        MemberCheckOutcome.Offline,
        MemberCheckOutcome.NotFound,
        MemberCheckOutcome.Unavailable,
        -> SavedLoginDiagnosis.NetworkTemporary
        MemberCheckOutcome.RateLimited -> SavedLoginDiagnosis.RateLimited
        is MemberCheckOutcome.Challenge -> SavedLoginDiagnosis.VerificationChallenge
        MemberCheckOutcome.IdentityUnconfirmed -> null
    }

/**
 * One non-sensitive explanation per diagnosis, or null when there is nothing to explain.
 * Callers assign the result, so a later success clears a stale notice without extra state.
 * Wording is shared with the existing recovery and read-failure copy to keep one voice.
 */
internal fun savedLoginExplanation(
    diagnosis: SavedLoginDiagnosis,
    sessionOnly: Boolean = false,
): String? = when (diagnosis) {
    SavedLoginDiagnosis.NoSavedLogin,
    SavedLoginDiagnosis.SessionOnly,
    SavedLoginDiagnosis.SavedWriteSucceeded,
    SavedLoginDiagnosis.Restored,
    SavedLoginDiagnosis.RemovedByUser,
    -> null
    SavedLoginDiagnosis.SaveWriteFailed -> persistenceWarningForWrite(true)
    SavedLoginDiagnosis.LocallyExpired ->
        "Your session has expired or has no valid expiry on this device. " +
            "Sign in again to keep member content available. Your local Library is unchanged."
    SavedLoginDiagnosis.ServerRejected ->
        if (sessionOnly) {
            "Literotica rejected this session. Sign in again to view member content. " +
                "Your local Library is unchanged."
        } else {
            "Literotica rejected this saved login. Sign in again to view member content. " +
                "Your local Library is unchanged."
        }
    SavedLoginDiagnosis.NetworkTemporary ->
        memberRecoveryMessage(MemberSessionStatus.Unavailable, sessionOnly)
    SavedLoginDiagnosis.RateLimited ->
        memberRecoveryMessage(MemberSessionStatus.RateLimited, sessionOnly)
    SavedLoginDiagnosis.VerificationChallenge ->
        memberRecoveryMessage(MemberSessionStatus.ChallengeRequired, sessionOnly)
    SavedLoginDiagnosis.StorageUnavailable ->
        credentialReadFailureMessage(VaultFailureReason.StorageInaccessible)
    SavedLoginDiagnosis.Unrecoverable ->
        credentialReadFailureMessage(VaultFailureReason.KeyMissing)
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
