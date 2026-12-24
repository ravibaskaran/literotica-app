package com.litapp.account

import com.litapp.core.FreshAuthAttemptToken
import com.litapp.core.FreshIssuanceProof
import com.litapp.core.MemberSession
import com.litapp.core.sessionBindingDigest

/**
 * NA-02 pure candidate checks. A sign-in token candidate is eligible to be held
 * for verification only with a nonblank JWT, a positive subject and a known
 * positive expiry strictly in the future. The username is display-only and
 * never satisfies identity.
 */
internal enum class ActivationCandidateCheck {
    Eligible,
    InvalidToken,
    InvalidSubject,
    MissingExpiry,
    MalformedExpiry,
    Expired,
}

internal fun checkActivationCandidate(
    session: MemberSession,
    nowEpochSeconds: Long,
): ActivationCandidateCheck = when {
    session.jwt.isBlank() -> ActivationCandidateCheck.InvalidToken
    session.userId <= 0L -> ActivationCandidateCheck.InvalidSubject
    session.expiresAtEpochSeconds == 0L -> ActivationCandidateCheck.MissingExpiry
    session.expiresAtEpochSeconds < 0L -> ActivationCandidateCheck.MalformedExpiry
    session.expiresAtEpochSeconds <= nowEpochSeconds -> ActivationCandidateCheck.Expired
    else -> ActivationCandidateCheck.Eligible
}

internal enum class FreshProofValidation {
    Valid,
    Missing,
    WrongAttempt,
    WrongOrigin,
    WrongGeneration,
    StaleGeneration,
    CredentialMismatch,
    SessionMismatch,
}

/**
 * H-02 v2 proof binding: the proof must come from this pending attempt token, the exact
 * pinned auth origin, the expected current generation, the credential submitted on this
 * attempt, and the candidate session. Pasted, cached or restored token text cannot pass.
 */
internal fun validateFreshIssuanceProof(
    proof: FreshIssuanceProof?,
    attempt: FreshAuthAttemptToken,
    expectedOrigin: String,
    expectedGeneration: Long,
    currentGeneration: Long,
    candidate: MemberSession,
): FreshProofValidation {
    if (proof == null) return FreshProofValidation.Missing
    if (proof.attempt !== attempt) return FreshProofValidation.WrongAttempt
    if (expectedOrigin.isBlank() ||
        proof.origin != expectedOrigin ||
        attempt.expectedOrigin != expectedOrigin
    ) {
        return FreshProofValidation.WrongOrigin
    }
    if (proof.expectedGeneration != expectedGeneration || attempt.generation != expectedGeneration) {
        return FreshProofValidation.WrongGeneration
    }
    if (expectedGeneration != currentGeneration) return FreshProofValidation.StaleGeneration
    if (proof.credentialDigest != attempt.credentialDigest) return FreshProofValidation.CredentialMismatch
    if (proof.sessionDigest != sessionBindingDigest(candidate.userId, candidate.jwt)) {
        return FreshProofValidation.SessionMismatch
    }
    return FreshProofValidation.Valid
}

internal enum class CandidatePromotionDenial {
    StaleGeneration,
    IdentityNotConfirmed,
    CandidateNotEligible,
    AccountMismatch,
    ModeUnavailable,
}

internal data class CandidatePromotionDecision(
    val promoted: Boolean,
    val shouldPersist: Boolean,
    val denial: CandidatePromotionDenial?,
) {
    val preservesGuestAccess: Boolean get() = true
}

private fun denyPromotion(denial: CandidatePromotionDenial): CandidatePromotionDecision =
    CandidatePromotionDecision(promoted = false, shouldPersist = false, denial = denial)

/** Capability and explicit user consent are both required before any persistent write. */
internal fun memberPersistenceAllowed(
    mode: NativeAuthMode,
    canSaveToken: Boolean,
    persistOptIn: Boolean,
): Boolean = mode == NativeAuthMode.Persistent && canSaveToken && persistOptIn

internal fun memberPersistenceAllowed(policy: MemberLoginPolicy, persistOptIn: Boolean): Boolean =
    memberPersistenceAllowed(policy.mode, policy.canSaveToken, persistOptIn)

/**
 * Promotes a privately held candidate only for the current generation after an
 * approved verifier confirmed the same positive userId and the candidate has a
 * strictly future expiry. Persistence is granted only in Persistent mode and only
 * with explicit user opt-in. The username is never consulted.
 */
internal fun decideCandidatePromotion(
    candidate: MemberSession,
    nowEpochSeconds: Long,
    resultGeneration: Long,
    currentGeneration: Long,
    identityOutcome: IdentityConfirmationOutcome,
    mode: NativeAuthMode,
    persistOptIn: Boolean = false,
    canSaveToken: Boolean = true,
): CandidatePromotionDecision {
    if (isStaleMemberResult(resultGeneration, currentGeneration)) {
        return denyPromotion(CandidatePromotionDenial.StaleGeneration)
    }
    val confirmed = identityOutcome as? IdentityConfirmationOutcome.Confirmed
        ?: return denyPromotion(CandidatePromotionDenial.IdentityNotConfirmed)
    if (checkActivationCandidate(candidate, nowEpochSeconds) != ActivationCandidateCheck.Eligible) {
        return denyPromotion(CandidatePromotionDenial.CandidateNotEligible)
    }
    if (confirmed.accountUserId <= 0L || confirmed.accountUserId != candidate.userId) {
        return denyPromotion(CandidatePromotionDenial.AccountMismatch)
    }
    if (mode == NativeAuthMode.Unavailable) {
        return denyPromotion(CandidatePromotionDenial.ModeUnavailable)
    }
    return CandidatePromotionDecision(
        promoted = true,
        shouldPersist = memberPersistenceAllowed(mode, canSaveToken, persistOptIn),
        denial = null,
    )
}
