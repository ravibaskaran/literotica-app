package com.litapp.account

import com.litapp.core.DEFAULT_AUTH_ORIGIN
import com.litapp.core.MemberSession
import com.litapp.core.issueFreshProof
import com.litapp.core.newFreshAuthAttemptToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeAuthPolicyTest {
    private val now = 1_000L
    private val valid = MemberSession("jwt-1", 42L, "member", now + 60)
    private val confirmed = IdentityConfirmationOutcome.Confirmed(42L, "approved-ref")

    @Test
    fun eligibleRequiresTokenSubjectAndStrictlyFutureExpiry() {
        assertEquals(ActivationCandidateCheck.Eligible, checkActivationCandidate(valid, now))
        assertEquals(
            ActivationCandidateCheck.Eligible,
            checkActivationCandidate(valid.copy(expiresAtEpochSeconds = now + 1), now),
        )
    }

    @Test
    fun rejectsBlankTokenAndInvalidSubject() {
        assertEquals(
            ActivationCandidateCheck.InvalidToken,
            checkActivationCandidate(valid.copy(jwt = ""), now),
        )
        assertEquals(
            ActivationCandidateCheck.InvalidToken,
            checkActivationCandidate(valid.copy(jwt = "   "), now),
        )
        assertEquals(
            ActivationCandidateCheck.InvalidSubject,
            checkActivationCandidate(valid.copy(userId = 0L), now),
        )
        assertEquals(
            ActivationCandidateCheck.InvalidSubject,
            checkActivationCandidate(valid.copy(userId = -5L), now),
        )
    }

    @Test
    fun rejectsMissingMalformedAndExpiredLifetime() {
        assertEquals(
            ActivationCandidateCheck.MissingExpiry,
            checkActivationCandidate(valid.copy(expiresAtEpochSeconds = 0L), now),
        )
        assertEquals(
            ActivationCandidateCheck.MalformedExpiry,
            checkActivationCandidate(valid.copy(expiresAtEpochSeconds = -1L), now),
        )
        assertEquals(
            ActivationCandidateCheck.Expired,
            checkActivationCandidate(valid.copy(expiresAtEpochSeconds = now), now),
        )
        assertEquals(
            ActivationCandidateCheck.Expired,
            checkActivationCandidate(valid.copy(expiresAtEpochSeconds = now - 10), now),
        )
    }

    @Test
    fun sessionOnlyPromotesWithoutPersisting() {
        val decision = decideCandidatePromotion(
            candidate = valid,
            nowEpochSeconds = now,
            resultGeneration = 3L,
            currentGeneration = 3L,
            identityOutcome = confirmed,
            mode = NativeAuthMode.SessionOnly,
        )
        assertTrue(decision.promoted)
        assertFalse(decision.shouldPersist)
        assertNull(decision.denial)
        assertTrue(decision.preservesGuestAccess)
    }

    @Test
    fun persistentPromotesAndPersistsOnlyWithExplicitOptIn() {
        val decision = decideCandidatePromotion(
            candidate = valid,
            nowEpochSeconds = now,
            resultGeneration = 3L,
            currentGeneration = 3L,
            identityOutcome = confirmed,
            mode = NativeAuthMode.Persistent,
            persistOptIn = true,
        )
        assertTrue(decision.promoted)
        assertTrue(decision.shouldPersist)
        assertNull(decision.denial)
    }

    @Test
    fun persistentWithoutExplicitOptInPromotesButNeverPersists() {
        val decision = decideCandidatePromotion(
            candidate = valid,
            nowEpochSeconds = now,
            resultGeneration = 3L,
            currentGeneration = 3L,
            identityOutcome = confirmed,
            mode = NativeAuthMode.Persistent,
        )
        assertTrue(decision.promoted)
        assertFalse(decision.shouldPersist)
        assertNull(decision.denial)

        val sessionOnly = decideCandidatePromotion(
            candidate = valid,
            nowEpochSeconds = now,
            resultGeneration = 3L,
            currentGeneration = 3L,
            identityOutcome = confirmed,
            mode = NativeAuthMode.SessionOnly,
            persistOptIn = true,
        )
        assertTrue(sessionOnly.promoted)
        assertFalse(sessionOnly.shouldPersist)
    }

    @Test
    fun persistenceRequiresCapabilityAndUserConsentSeparately() {
        val approved = IdentityContractAvailability.Approved("approved-ref")
        val unavailable = memberLoginGate(IdentityContractAvailability.Unavailable(), verifierInstalled = false)
        val sessionOnly = memberLoginGate(approved, verifierInstalled = true)
        val persistent = memberLoginGate(approved, verifierInstalled = true, restartProofApproved = true)

        assertFalse(memberPersistenceAllowed(unavailable, persistOptIn = true))
        assertFalse(memberPersistenceAllowed(sessionOnly, persistOptIn = true))
        assertFalse(memberPersistenceAllowed(persistent, persistOptIn = false))
        assertTrue(memberPersistenceAllowed(persistent, persistOptIn = true))
    }

    @Test
    fun staleGenerationCannotPromote() {
        val decision = decideCandidatePromotion(
            candidate = valid,
            nowEpochSeconds = now,
            resultGeneration = 2L,
            currentGeneration = 3L,
            identityOutcome = confirmed,
            mode = NativeAuthMode.Persistent,
        )
        assertFalse(decision.promoted)
        assertFalse(decision.shouldPersist)
        assertEquals(CandidatePromotionDenial.StaleGeneration, decision.denial)
    }

    @Test
    fun unconfirmedIdentityCannotPromote() {
        val outcomes = listOf(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.LoginResponseOnly),
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.DecodedTokenClaims),
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract),
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.AccountMismatch),
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline),
        )
        outcomes.forEach { outcome ->
            val decision = decideCandidatePromotion(
                candidate = valid,
                nowEpochSeconds = now,
                resultGeneration = 3L,
                currentGeneration = 3L,
                identityOutcome = outcome,
                mode = NativeAuthMode.Persistent,
            )
            assertFalse(decision.promoted)
            assertFalse(decision.shouldPersist)
            assertEquals(CandidatePromotionDenial.IdentityNotConfirmed, decision.denial)
        }
    }

    @Test
    fun ineligibleCandidateCannotPromote() {
        val ineligible = listOf(
            valid.copy(jwt = ""),
            valid.copy(userId = 0L),
            valid.copy(expiresAtEpochSeconds = 0L),
            valid.copy(expiresAtEpochSeconds = -1L),
            valid.copy(expiresAtEpochSeconds = now),
        )
        ineligible.forEach { candidate ->
            val decision = decideCandidatePromotion(
                candidate = candidate,
                nowEpochSeconds = now,
                resultGeneration = 3L,
                currentGeneration = 3L,
                identityOutcome = confirmed,
                mode = NativeAuthMode.Persistent,
            )
            assertFalse(decision.promoted)
            assertFalse(decision.shouldPersist)
            assertEquals(CandidatePromotionDenial.CandidateNotEligible, decision.denial)
        }
    }

    @Test
    fun confirmedIdentityMustMatchCandidateUserIdEvenWhenUsernameMatches() {
        val mismatched = decideCandidatePromotion(
            candidate = valid,
            nowEpochSeconds = now,
            resultGeneration = 3L,
            currentGeneration = 3L,
            identityOutcome = IdentityConfirmationOutcome.Confirmed(43L, "approved-ref"),
            mode = NativeAuthMode.Persistent,
        )
        assertFalse(mismatched.promoted)
        assertFalse(mismatched.shouldPersist)
        assertEquals(CandidatePromotionDenial.AccountMismatch, mismatched.denial)

        val invalidConfirmed = decideCandidatePromotion(
            candidate = valid,
            nowEpochSeconds = now,
            resultGeneration = 3L,
            currentGeneration = 3L,
            identityOutcome = IdentityConfirmationOutcome.Confirmed(0L, "approved-ref"),
            mode = NativeAuthMode.Persistent,
        )
        assertFalse(invalidConfirmed.promoted)
        assertEquals(CandidatePromotionDenial.AccountMismatch, invalidConfirmed.denial)
    }

    @Test
    fun usernameIsDisplayOnlyAndNeverBlocksOrSatisfiesIdentity() {
        val displayOnly = decideCandidatePromotion(
            candidate = valid.copy(username = "   "),
            nowEpochSeconds = now,
            resultGeneration = 3L,
            currentGeneration = 3L,
            identityOutcome = confirmed,
            mode = NativeAuthMode.SessionOnly,
        )
        assertTrue(displayOnly.promoted)
        assertFalse(displayOnly.shouldPersist)

        // A matching typed username without a confirmed matching userId is not identity.
        val unconfirmed = decideCandidatePromotion(
            candidate = valid.copy(userId = 42L, username = "member"),
            nowEpochSeconds = now,
            resultGeneration = 3L,
            currentGeneration = 3L,
            identityOutcome = IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.LoginResponseOnly),
            mode = NativeAuthMode.SessionOnly,
        )
        assertFalse(unconfirmed.promoted)
        assertEquals(CandidatePromotionDenial.IdentityNotConfirmed, unconfirmed.denial)
    }

    @Test
    fun freshProofMustBindAttemptOriginGenerationCredentialAndSession() {
        val attempt = newFreshAuthAttemptToken(1L, 7L, DEFAULT_AUTH_ORIGIN, "member", "pw")
        val proof = attempt.issueFreshProof(valid, DEFAULT_AUTH_ORIGIN, "member", "pw")
        assertEquals(
            FreshProofValidation.Valid,
            validateFreshIssuanceProof(proof, attempt, DEFAULT_AUTH_ORIGIN, 7L, 7L, valid),
        )
        assertEquals(
            FreshProofValidation.Missing,
            validateFreshIssuanceProof(null, attempt, DEFAULT_AUTH_ORIGIN, 7L, 7L, valid),
        )
        val otherAttempt = newFreshAuthAttemptToken(2L, 7L, DEFAULT_AUTH_ORIGIN, "member", "pw")
        val otherProof = otherAttempt.issueFreshProof(valid, DEFAULT_AUTH_ORIGIN, "member", "pw")
        assertEquals(
            FreshProofValidation.WrongAttempt,
            validateFreshIssuanceProof(otherProof, attempt, DEFAULT_AUTH_ORIGIN, 7L, 7L, valid),
        )
        assertEquals(
            FreshProofValidation.WrongOrigin,
            validateFreshIssuanceProof(proof, attempt, "https://www.literotica.com", 7L, 7L, valid),
        )
        assertEquals(
            FreshProofValidation.WrongOrigin,
            validateFreshIssuanceProof(
                attempt.issueFreshProof(valid, "https://www.literotica.com", "member", "pw"),
                attempt,
                DEFAULT_AUTH_ORIGIN,
                7L,
                7L,
                valid,
            ),
        )
        assertEquals(
            FreshProofValidation.WrongGeneration,
            validateFreshIssuanceProof(proof, attempt, DEFAULT_AUTH_ORIGIN, 8L, 7L, valid),
        )
        assertEquals(
            FreshProofValidation.StaleGeneration,
            validateFreshIssuanceProof(proof, attempt, DEFAULT_AUTH_ORIGIN, 7L, 8L, valid),
        )
        assertEquals(
            FreshProofValidation.CredentialMismatch,
            validateFreshIssuanceProof(
                attempt.issueFreshProof(valid, DEFAULT_AUTH_ORIGIN, "member", "other-pw"),
                attempt,
                DEFAULT_AUTH_ORIGIN,
                7L,
                7L,
                valid,
            ),
        )
        assertEquals(
            FreshProofValidation.SessionMismatch,
            validateFreshIssuanceProof(
                proof,
                attempt,
                DEFAULT_AUTH_ORIGIN,
                7L,
                7L,
                valid.copy(jwt = "other-jwt"),
            ),
        )
        assertEquals(
            FreshProofValidation.SessionMismatch,
            validateFreshIssuanceProof(
                proof,
                attempt,
                DEFAULT_AUTH_ORIGIN,
                7L,
                7L,
                valid.copy(userId = 99L),
            ),
        )
    }

    @Test
    fun unavailableModeNeverPromotesOrPersists() {
        val decision = decideCandidatePromotion(
            candidate = valid,
            nowEpochSeconds = now,
            resultGeneration = 3L,
            currentGeneration = 3L,
            identityOutcome = confirmed,
            mode = NativeAuthMode.Unavailable,
        )
        assertFalse(decision.promoted)
        assertFalse(decision.shouldPersist)
        assertEquals(CandidatePromotionDenial.ModeUnavailable, decision.denial)
    }
}
