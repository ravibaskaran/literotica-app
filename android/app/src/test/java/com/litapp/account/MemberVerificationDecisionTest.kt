package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberVerificationDecisionTest {
    private val approved = IdentityContractAvailability.Approved("approved-ref")
    private val unavailable = memberLoginGate(IdentityContractAvailability.Unavailable(), verifierInstalled = false)
    private val productionDefault = memberLoginGate(
        identityContractAvailability(),
        APPROVED_IDENTITY_VERIFIER_INSTALLED,
        APPROVED_RESTART_PROOF_INSTALLED,
    )
    private val sessionOnly = memberLoginGate(approved, verifierInstalled = true)
    private val persistent = memberLoginGate(approved, verifierInstalled = true, restartProofApproved = true)

    @Test
    fun productionDefaultAllowsFreshAndRetryButKeepsColdRestoreFailClosed() {
        assertEquals(NativeAuthMode.SessionOnly, productionDefault.mode)
        assertTrue(memberVerificationCapability(MemberVerificationOrigin.FreshSignIn, productionDefault).canVerify)
        assertTrue(memberVerificationCapability(MemberVerificationOrigin.ForegroundRetry, productionDefault).canVerify)
        val cold = memberVerificationCapability(MemberVerificationOrigin.ColdRestore, productionDefault)
        assertFalse(cold.canVerify)
        val coldDecision = decideMemberVerification(
            MemberVerificationOrigin.ColdRestore,
            IdentityConfirmationOutcome.Confirmed(42L, "approved-ref"),
            productionDefault,
        )
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.RestartProofNotApproved),
            coldDecision.outcome,
        )
        assertFalse(coldDecision.canExposePrivateContent)
    }

    @Test
    fun originsDoNotShareOneTransportAssumption() {
        val freshSessionOnly = memberVerificationCapability(MemberVerificationOrigin.FreshSignIn, sessionOnly)
        assertTrue(freshSessionOnly.canVerify)
        assertTrue(freshSessionOnly.usesLoginTransport)
        assertFalse(freshSessionOnly.usesSavedCredential)
        assertFalse(freshSessionOnly.persistenceCapableAfterSuccess)

        val freshPersistent = memberVerificationCapability(MemberVerificationOrigin.FreshSignIn, persistent)
        assertTrue(freshPersistent.canVerify)
        assertTrue(freshPersistent.usesLoginTransport)
        assertTrue(freshPersistent.persistenceCapableAfterSuccess)

        val retry = memberVerificationCapability(MemberVerificationOrigin.ForegroundRetry, sessionOnly)
        assertTrue(retry.canVerify)
        assertFalse(retry.usesLoginTransport)
        assertFalse(retry.usesSavedCredential)
        assertFalse(retry.persistenceCapableAfterSuccess)

        val coldSessionOnly = memberVerificationCapability(MemberVerificationOrigin.ColdRestore, sessionOnly)
        assertFalse(coldSessionOnly.canVerify)
        assertFalse(coldSessionOnly.usesSavedCredential)
        assertFalse(coldSessionOnly.persistenceCapableAfterSuccess)

        val coldPersistent = memberVerificationCapability(MemberVerificationOrigin.ColdRestore, persistent)
        assertTrue(coldPersistent.canVerify)
        assertFalse(coldPersistent.usesLoginTransport)
        assertTrue(coldPersistent.usesSavedCredential)
        assertFalse(coldPersistent.persistenceCapableAfterSuccess)
    }

    @Test
    fun productionUnavailableFailsClosedForEveryOrigin() {
        val confirmed = IdentityConfirmationOutcome.Confirmed(42L, "approved-ref")
        MemberVerificationOrigin.entries.forEach { origin ->
            val capability = memberVerificationCapability(origin, unavailable)
            assertFalse(capability.canVerify)
            assertFalse(capability.usesLoginTransport)
            assertFalse(capability.usesSavedCredential)

            val decision = decideMemberVerification(origin, confirmed, unavailable)
            assertEquals(
                IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract),
                decision.outcome,
            )
            assertFalse(decision.canExposePrivateContent)
            assertTrue(decision.shouldQuarantineCredentials)
            assertTrue(decision.preservesGuestAccess)
            assertNotNull(decision.explanation)
        }
    }

    @Test
    fun supportedOriginsShareTheSameVerificationDecision() {
        val outcomes = listOf(
            IdentityConfirmationOutcome.Confirmed(42L, "approved-ref"),
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.ListResponseOnly),
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.RevokedCredentials),
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline),
        )
        outcomes.forEach { outcome ->
            val expected = decideIdentity(outcome)
            MemberVerificationOrigin.entries.forEach { origin ->
                assertEquals(expected, decideMemberVerification(origin, outcome, persistent))
            }
        }
    }

    @Test
    fun coldRestoreInSessionOnlyCannotBorrowFreshSignInSuccess() {
        val confirmed = IdentityConfirmationOutcome.Confirmed(42L, "approved-ref")
        val fresh = decideMemberVerification(MemberVerificationOrigin.FreshSignIn, confirmed, sessionOnly)
        assertEquals(IdentityStatusHint.Verified, fresh.nextStatusHint)
        assertTrue(fresh.canExposePrivateContent)

        val cold = decideMemberVerification(MemberVerificationOrigin.ColdRestore, confirmed, sessionOnly)
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.RestartProofNotApproved),
            cold.outcome,
        )
        assertEquals(IdentityStatusHint.Locked, cold.nextStatusHint)
        assertFalse(cold.canExposePrivateContent)
        assertTrue(cold.shouldQuarantineCredentials)
        assertFalse(cold.shouldClearSession)
        assertTrue(cold.preservesGuestAccess)
    }

    @Test
    fun failClosedHelperMatchesSharedDecisionForEveryOrigin() {
        MemberVerificationOrigin.entries.forEach { origin ->
            assertEquals(
                decideMemberVerification(
                    origin,
                    IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract),
                    unavailable,
                ),
                failClosedVerificationDecision(origin, unavailable),
            )
        }
        val coldSessionOnly = failClosedVerificationDecision(
            MemberVerificationOrigin.ColdRestore,
            sessionOnly,
        )
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.RestartProofNotApproved),
            coldSessionOnly.outcome,
        )
    }

    @Test
    fun retryCapabilityIsIndependentFromFreshSignInFormCapability() {
        val retryOnly = persistent.copy(
            canShowCredentialForm = false,
            canCallLoginNetwork = false,
            canRecheckHeldSession = true,
        )
        assertTrue(memberVerificationCapability(MemberVerificationOrigin.ForegroundRetry, retryOnly).canVerify)
        assertFalse(memberVerificationCapability(MemberVerificationOrigin.FreshSignIn, retryOnly).canVerify)
        assertFalse(
            memberVerificationCapability(
                MemberVerificationOrigin.ForegroundRetry,
                retryOnly.copy(canRecheckHeldSession = false),
            ).canVerify,
        )
    }

    @Test
    fun retryBoundIsOnlyGrantedForTransientSupportedOutcomes() {
        val transient = IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline)
        val supported = decideMemberVerification(
            MemberVerificationOrigin.ForegroundRetry,
            transient,
            sessionOnly,
            retryBound = 2,
        )
        assertTrue(supported.allowRetry)
        assertEquals(2, supported.retryBound)

        val unsupported = decideMemberVerification(
            MemberVerificationOrigin.ColdRestore,
            transient,
            sessionOnly,
            retryBound = 2,
        )
        assertFalse(unsupported.allowRetry)
        assertEquals(0, unsupported.retryBound)
    }
}
