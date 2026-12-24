package com.litapp.account

import com.litapp.core.MemberSession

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

/**
 * Promotes a privately held candidate only for the current generation after an
 * approved verifier confirmed the same positive userId and the candidate has a
 * strictly future expiry. Persistence is granted only in Persistent mode.
 * The username is never consulted.
 */
internal fun decideCandidatePromotion(
    candidate: MemberSession,
    nowEpochSeconds: Long,
    resultGeneration: Long,
    currentGeneration: Long,
    identityOutcome: IdentityConfirmationOutcome,
    mode: NativeAuthMode,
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
        shouldPersist = mode == NativeAuthMode.Persistent,
        denial = null,
    )
}
