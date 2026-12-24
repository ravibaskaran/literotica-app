package com.litapp.account

import com.litapp.core.MemberReadAcceptance
import com.litapp.core.MemberReadIssue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberIdentityPolicyTest {
    @Test
    fun productionFreshSessionContractIsApprovedWithoutIndependentViewerAndLoginResponseCannotConfirm() {
        val availability = identityContractAvailability()
        assertTrue(availability is IdentityContractAvailability.Approved)
        assertEquals(IdentityConfirmationMethod.FreshSessionMemberRead, availability.method)
        assertFalse(hasApprovedIndependentIdentityContract())
        assertFalse(hasApprovedIndependentIdentityContract(availability))
        assertTrue(hasApprovedFreshSessionContract(availability))

        val nonApproved = listOf(
            IdentityContractAvailability.Unavailable(IdentityConfirmationMethod.LoginResponseOnly),
            IdentityContractAvailability.Approved(""),
            IdentityContractAvailability.Approved("approved-ref", IdentityConfirmationMethod.LoginResponseOnly),
            IdentityContractAvailability.Approved("approved-ref", IdentityConfirmationMethod.None),
        )
        nonApproved.forEach { contract ->
            assertFalse(hasApprovedIndependentIdentityContract(contract))
            assertFalse(hasApprovedFreshSessionContract(contract))
            assertEquals(
                IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract),
                evaluateReturnedIdentity(42L, 42L, contract),
            )
        }
        assertTrue(hasApprovedIndependentIdentityContract(IdentityContractAvailability.Approved("approved-ref")))
    }

    @Test
    fun memberReadAcceptanceConfirmsOnlyAcceptedSessionReadAndDistinguishesFailures() {
        assertEquals(
            IdentityConfirmationOutcome.Confirmed(42L, H02_V2_FRESH_SESSION_CONTRACT_REFERENCE),
            classifyMemberReadAcceptance(MemberReadAcceptance.Accepted(0), 42L),
        )
        assertEquals(
            IdentityConfirmationOutcome.Confirmed(42L, H02_V2_FRESH_SESSION_CONTRACT_REFERENCE),
            classifyMemberReadAcceptance(MemberReadAcceptance.Accepted(3), 42L),
        )
        assertEquals(
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.InvalidExpectedAccount),
            classifyMemberReadAcceptance(MemberReadAcceptance.Accepted(0), 0L),
        )
        listOf(
            MemberReadIssue.GuestFallback,
            MemberReadIssue.UnexpectedShape,
            MemberReadIssue.InvalidToken,
        ).forEach { issue ->
            assertEquals(
                IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.MalformedReturnedIdentity),
                classifyMemberReadAcceptance(MemberReadAcceptance.Rejected(issue, "rejected"), 42L),
            )
        }
        assertEquals(
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.ChallengeRequired),
            classifyMemberReadAcceptance(MemberReadAcceptance.Challenge("https://literotica.com/", "verify"), 42L),
        )
        assertEquals(
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.RevokedCredentials),
            classifyMemberReadAcceptance(MemberReadAcceptance.Unauthorized("denied"), 42L),
        )
        assertEquals(
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline),
            classifyMemberReadAcceptance(MemberReadAcceptance.Offline("offline"), 42L),
        )
        assertEquals(
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.RateLimited),
            classifyMemberReadAcceptance(MemberReadAcceptance.RateLimited("limited"), 42L),
        )
        assertEquals(
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.ServiceUnavailable),
            classifyMemberReadAcceptance(MemberReadAcceptance.Unavailable("unavailable"), 42L),
        )
    }

    @Test
    fun listSuccessDecodedClaimsAndLoginResponseNeverConfirm() {
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.ListResponseOnly),
            evaluateLocalIdentityEvidence(LocalIdentityEvidence.ListResponseOk),
        )
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.DecodedTokenClaims),
            evaluateLocalIdentityEvidence(LocalIdentityEvidence.DecodedTokenClaims),
        )
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.LoginResponseOnly),
            evaluateLocalIdentityEvidence(LocalIdentityEvidence.LoginResponse),
        )
        LocalIdentityEvidence.entries.forEach { evidence ->
            val outcome = evaluateLocalIdentityEvidence(evidence)
            val decision = decideIdentity(outcome)
            assertFalse(decision.canExposePrivateContent)
            assertTrue(decision.shouldQuarantineCredentials)
            assertFalse(decision.shouldClearSession)
            assertEquals(IdentityStatusHint.Locked, decision.nextStatusHint)
            assertTrue(decision.preservesGuestAccess)
        }
    }

    @Test
    fun approvedContractConfirmsOnlyMatchingAccountAndRejectsMismatch() {
        val contract = IdentityContractAvailability.Approved("approved-ref")
        val confirmed = evaluateReturnedIdentity(42L, 42L, contract)
        assertEquals(IdentityConfirmationOutcome.Confirmed(42L, "approved-ref"), confirmed)
        val confirmedDecision = decideIdentity(confirmed)
        assertTrue(confirmedDecision.canExposePrivateContent)
        assertFalse(confirmedDecision.shouldQuarantineCredentials)
        assertFalse(confirmedDecision.shouldClearSession)
        assertEquals(IdentityStatusHint.Verified, confirmedDecision.nextStatusHint)
        assertNull(confirmedDecision.explanation)
        assertTrue(confirmedDecision.preservesGuestAccess)

        val mismatch = evaluateReturnedIdentity(42L, 99L, contract)
        assertEquals(
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.AccountMismatch),
            mismatch,
        )
        val mismatchDecision = decideIdentity(mismatch)
        assertFalse(mismatchDecision.canExposePrivateContent)
        assertTrue(mismatchDecision.shouldQuarantineCredentials)
        assertTrue(mismatchDecision.shouldClearSession)
        assertEquals(IdentityStatusHint.SessionEnded, mismatchDecision.nextStatusHint)
        assertFalse(mismatchDecision.allowRetry)
        assertTrue(mismatchDecision.preservesGuestAccess)

        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.MalformedReturnedIdentity),
            evaluateReturnedIdentity(42L, null, contract),
        )
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.MalformedReturnedIdentity),
            evaluateReturnedIdentity(42L, 0L, contract),
        )
        assertEquals(
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.InvalidExpectedAccount),
            evaluateReturnedIdentity(0L, 42L, contract),
        )
    }

    @Test
    fun absentMalformedExpiredAndActiveExpiryAreOnlyAdvisory() {
        assertEquals(ExpiryAdvisory.Active, assessLocalExpiry(2_000L, 1_000L))
        assertEquals(ExpiryAdvisory.Expired, assessLocalExpiry(1_000L, 1_000L))
        assertEquals(ExpiryAdvisory.Absent, assessLocalExpiry(0L, 999_999L))
        assertEquals(ExpiryAdvisory.Malformed, assessLocalExpiry(-1L, 1_000L))

        ExpiryAdvisory.entries.forEach { advisory ->
            val outcome = evaluateExpiryAdvisory(advisory)
            val expectedReason = if (advisory == ExpiryAdvisory.ClockMovedBackward) {
                IdentityUnconfirmedReason.ClockChanged
            } else {
                IdentityUnconfirmedReason.ExpiryAdvisoryOnly
            }
            assertEquals(
                IdentityConfirmationOutcome.Unconfirmed(expectedReason),
                outcome,
            )
            assertTrue(outcome is IdentityConfirmationOutcome.Unconfirmed)
            val decision = decideIdentity(outcome)
            assertFalse(decision.canExposePrivateContent)
            assertTrue(decision.shouldQuarantineCredentials)
            assertFalse(decision.shouldClearSession)
            assertEquals(IdentityStatusHint.Locked, decision.nextStatusHint)
            assertTrue(decision.preservesGuestAccess)
        }
    }

    @Test
    fun clockChangesNeverConfirmOrRejectIdentity() {
        val movedBackward = assessLocalExpiry(
            expiresAtEpochSeconds = 2_000L,
            nowEpochSeconds = 500L,
            previousNowEpochSeconds = 1_000L,
        )
        assertEquals(ExpiryAdvisory.ClockMovedBackward, movedBackward)
        val backwardOutcome = evaluateExpiryAdvisory(movedBackward)
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.ClockChanged),
            backwardOutcome,
        )
        assertFalse(decideIdentity(backwardOutcome).shouldClearSession)

        val jumpedForward = assessLocalExpiry(
            expiresAtEpochSeconds = 2_000L,
            nowEpochSeconds = 100_000L,
            previousNowEpochSeconds = 1_000L,
        )
        assertEquals(ExpiryAdvisory.Expired, jumpedForward)
        val forwardOutcome = evaluateExpiryAdvisory(jumpedForward)
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.ExpiryAdvisoryOnly),
            forwardOutcome,
        )
        val forwardDecision = decideIdentity(forwardOutcome)
        assertFalse(forwardDecision.canExposePrivateContent)
        assertFalse(forwardDecision.shouldClearSession)
        assertTrue(forwardDecision.preservesGuestAccess)
    }

    @Test
    fun identityCheckSignalsMapTransientRejectedAndUnconfirmedWithoutPretendingExpiry() {
        val unauthorized = classifyIdentityCheckSignal(IdentityCheckSignal.Unauthorized401)
        assertEquals(
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.RevokedCredentials),
            unauthorized,
        )
        val unauthorizedDecision = decideIdentity(unauthorized)
        assertTrue(unauthorizedDecision.shouldClearSession)
        assertEquals(IdentityStatusHint.SessionEnded, unauthorizedDecision.nextStatusHint)
        assertFalse(unauthorizedDecision.allowRetry)
        assertTrue(unauthorizedDecision.preservesGuestAccess)

        listOf(
            IdentityCheckSignal.Forbidden403,
            IdentityCheckSignal.RestrictedScope,
        ).forEach { signal ->
            val outcome = classifyIdentityCheckSignal(signal)
            assertEquals(
                IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.RestrictedScope),
                outcome,
            )
            val decision = decideIdentity(outcome)
            assertFalse(decision.canExposePrivateContent)
            assertTrue(decision.shouldQuarantineCredentials)
            assertFalse(decision.shouldClearSession)
            assertEquals(IdentityStatusHint.Locked, decision.nextStatusHint)
            assertFalse(decision.allowRetry)
            assertTrue(decision.preservesGuestAccess)
        }

        val transientCases = listOf(
            IdentityCheckSignal.ChallengeRequired to
                (IdentityTransientReason.ChallengeRequired to IdentityStatusHint.ChallengeRequired),
            IdentityCheckSignal.Offline to
                (IdentityTransientReason.Offline to IdentityStatusHint.Unavailable),
            IdentityCheckSignal.Timeout to
                (IdentityTransientReason.Timeout to IdentityStatusHint.Unavailable),
            IdentityCheckSignal.RateLimited429 to
                (IdentityTransientReason.RateLimited to IdentityStatusHint.RateLimited),
            IdentityCheckSignal.ServiceUnavailable to
                (IdentityTransientReason.ServiceUnavailable to IdentityStatusHint.Unavailable),
            IdentityCheckSignal.NotFound to
                (IdentityTransientReason.NotFound to IdentityStatusHint.Unavailable),
        )
        transientCases.forEach { (signal, expected) ->
            val (reason, statusHint) = expected
            val outcome = classifyIdentityCheckSignal(signal)
            assertEquals(IdentityConfirmationOutcome.TransientFailure(reason), outcome)
            val decision = decideIdentity(outcome)
            assertFalse(decision.canExposePrivateContent)
            assertTrue(decision.shouldQuarantineCredentials)
            assertFalse(decision.shouldClearSession)
            assertEquals(statusHint, decision.nextStatusHint)
            assertTrue(decision.allowRetry)
            assertEquals(DEFAULT_IDENTITY_RECHECK_BOUND, decision.retryBound)
            assertTrue(decision.preservesGuestAccess)
        }
    }

    @Test
    fun noApprovedContractLocksPrivateContentWithNativeBlockerExplanationAndGuestAccess() {
        val outcome = evaluateReturnedIdentity(42L, 42L, identityContractAvailability())
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract),
            outcome,
        )
        val decision = decideIdentity(outcome)
        assertFalse(decision.canExposePrivateContent)
        assertTrue(decision.shouldQuarantineCredentials)
        assertFalse(decision.shouldClearSession)
        assertEquals(IdentityStatusHint.Locked, decision.nextStatusHint)
        assertFalse(decision.allowRetry)
        assertEquals(0, decision.retryBound)
        assertTrue(decision.preservesGuestAccess)
        val explanation = decision.explanation
        assertNotNull(explanation)
        assertTrue(explanation!!.contains("native blocker", ignoreCase = true))
        assertTrue(explanation.contains("approved", ignoreCase = true))
        assertTrue(explanation.contains("Guest", ignoreCase = true))
    }

    @Test
    fun concurrentOrRepeatedRejectionAllowsOneRecheckPerGeneration() {
        val first = decideIdentityRecheck(
            resultGeneration = 7L,
            currentGeneration = 7L,
            rejectedGeneration = 7L,
            completedRechecks = 0,
            recheckInFlight = false,
        )
        assertEquals(IdentityRecheckDecision.Recheck(7L, 1), first)

        val concurrent = decideIdentityRecheck(
            resultGeneration = 7L,
            currentGeneration = 7L,
            rejectedGeneration = 7L,
            completedRechecks = 0,
            recheckInFlight = true,
        )
        assertEquals(
            IdentityRecheckDecision.Deny(IdentityRecheckDenial.AlreadyInFlight),
            concurrent,
        )

        val repeated = decideIdentityRecheck(
            resultGeneration = 7L,
            currentGeneration = 7L,
            rejectedGeneration = 7L,
            completedRechecks = 1,
            recheckInFlight = false,
        )
        assertEquals(
            IdentityRecheckDecision.Deny(IdentityRecheckDenial.RetryBoundReached),
            repeated,
        )

        val repeatedWithoutMarker = decideIdentityRecheck(
            resultGeneration = 7L,
            currentGeneration = 7L,
            rejectedGeneration = null,
            completedRechecks = 1,
            recheckInFlight = false,
        )
        assertEquals(
            IdentityRecheckDecision.Deny(IdentityRecheckDenial.RetryBoundReached),
            repeatedWithoutMarker,
        )

        val stale = decideIdentityRecheck(
            resultGeneration = 6L,
            currentGeneration = 7L,
            rejectedGeneration = 6L,
            completedRechecks = 0,
            recheckInFlight = false,
        )
        assertEquals(
            IdentityRecheckDecision.Deny(IdentityRecheckDenial.StaleGeneration),
            stale,
        )

        val nextGeneration = decideIdentityRecheck(
            resultGeneration = 8L,
            currentGeneration = 8L,
            rejectedGeneration = 7L,
            completedRechecks = 1,
            recheckInFlight = false,
        )
        assertEquals(IdentityRecheckDecision.Recheck(8L, 1), nextGeneration)
    }

    @Test
    fun retryBoundCanBeConfiguredAndZeroDisablesRetry() {
        assertEquals(
            IdentityRecheckDecision.Deny(IdentityRecheckDenial.RetryBoundReached),
            decideIdentityRecheck(
                resultGeneration = 1L,
                currentGeneration = 1L,
                rejectedGeneration = null,
                completedRechecks = 0,
                recheckInFlight = false,
                retryBound = 0,
            ),
        )
        assertEquals(
            IdentityRecheckDecision.Recheck(1L, 2),
            decideIdentityRecheck(
                resultGeneration = 1L,
                currentGeneration = 1L,
                rejectedGeneration = 1L,
                completedRechecks = 1,
                recheckInFlight = false,
                retryBound = 2,
            ),
        )
        assertEquals(
            IdentityRecheckDecision.Deny(IdentityRecheckDenial.RetryBoundReached),
            decideIdentityRecheck(
                resultGeneration = 1L,
                currentGeneration = 1L,
                rejectedGeneration = 1L,
                completedRechecks = 2,
                recheckInFlight = false,
                retryBound = 2,
            ),
        )

        val configured = decideIdentity(
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline),
            retryBound = 2,
        )
        assertTrue(configured.allowRetry)
        assertEquals(2, configured.retryBound)

        val disabled = decideIdentity(
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline),
            retryBound = 0,
        )
        assertFalse(disabled.allowRetry)
        assertEquals(0, disabled.retryBound)
    }

    @Test
    fun everyOutcomePreservesGuestAccessAndOnlyConfirmedExposesPrivateContent() {
        val outcomes = mutableListOf<IdentityConfirmationOutcome>(
            IdentityConfirmationOutcome.Confirmed(42L, "approved-ref"),
        )
        IdentityUnconfirmedReason.entries.forEach {
            outcomes += IdentityConfirmationOutcome.Unconfirmed(it)
        }
        IdentityRejectedReason.entries.forEach {
            outcomes += IdentityConfirmationOutcome.Rejected(it)
        }
        IdentityTransientReason.entries.forEach {
            outcomes += IdentityConfirmationOutcome.TransientFailure(it)
        }

        outcomes.forEach { outcome ->
            val decision = decideIdentity(outcome)
            assertTrue(decision.preservesGuestAccess)
            assertEquals(outcome is IdentityConfirmationOutcome.Confirmed, decision.canExposePrivateContent)
            if (outcome !is IdentityConfirmationOutcome.Confirmed) {
                assertTrue(decision.shouldQuarantineCredentials)
                assertNotNull(decision.explanation)
                assertTrue(decision.explanation!!.isNotBlank())
            }
            when (outcome) {
                is IdentityConfirmationOutcome.Confirmed -> {
                    assertFalse(decision.shouldQuarantineCredentials)
                    assertFalse(decision.shouldClearSession)
                    assertEquals(IdentityStatusHint.Verified, decision.nextStatusHint)
                    assertNull(decision.explanation)
                }
                is IdentityConfirmationOutcome.Unconfirmed -> {
                    assertFalse(decision.shouldClearSession)
                    assertEquals(IdentityStatusHint.Locked, decision.nextStatusHint)
                    assertFalse(decision.allowRetry)
                    assertEquals(0, decision.retryBound)
                }
                is IdentityConfirmationOutcome.Rejected -> {
                    assertTrue(decision.shouldClearSession)
                    assertEquals(IdentityStatusHint.SessionEnded, decision.nextStatusHint)
                    assertFalse(decision.allowRetry)
                    assertEquals(0, decision.retryBound)
                }
                is IdentityConfirmationOutcome.TransientFailure -> {
                    assertFalse(decision.shouldClearSession)
                    assertTrue(decision.allowRetry)
                    assertEquals(DEFAULT_IDENTITY_RECHECK_BOUND, decision.retryBound)
                }
            }
        }
    }
}
