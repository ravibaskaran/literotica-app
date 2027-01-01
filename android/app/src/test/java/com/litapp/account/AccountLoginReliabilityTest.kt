package com.litapp.account

import com.litapp.core.FreshAuthAttemptToken
import com.litapp.core.FreshAuthTransportResult
import com.litapp.core.MemberReadAcceptance
import com.litapp.core.MemberSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AUTH67 login-reliability matrix. One deterministic case per disposition the account
 * contract must keep apart: local expiry boundary, valid cold restore after reboot,
 * transient failure then recovery, one denied section, confirmed rejection, explicit
 * sign-out, opt-out/save-failure policy and malformed versus temporary storage.
 *
 * Synthetic clock, vault and member read only; no network, Android runtime or real
 * credentials. AppState wiring is reviewed separately, not exercised here.
 */
class AccountLoginReliabilityTest {
    private val now = 1_000L
    private val session = MemberSession("jwt-42", 42L, "member", now + 600)

    private fun persistentPolicy(): MemberLoginPolicy = memberLoginGate(
        identityContractAvailability(),
        verifierInstalled = APPROVED_IDENTITY_VERIFIER_INSTALLED,
        restartProofApproved = APPROVED_RESTART_PROOF_INSTALLED,
    )

    private fun MemberVaultReadResult.freshOutcome(): VaultReadOutcome? =
        (this as? MemberVaultReadResult.Fresh)?.outcome

    /** Held-session transport: a recheck must never start a fresh credential exchange. */
    private class FakeReadTransport(
        private val read: (String) -> MemberReadAcceptance,
    ) : NativeAuthTransport {
        var exchangeCalls = 0
        var readCalls = 0

        override suspend fun exchangeFresh(
            username: String,
            password: String,
            generation: Long,
            attempt: FreshAuthAttemptToken,
        ): FreshAuthTransportResult {
            exchangeCalls += 1
            error("held-session recheck must not exchange fresh credentials")
        }

        override suspend fun verifyMemberRead(jwt: String): MemberReadAcceptance {
            readCalls += 1
            return read(jwt)
        }
    }

    private class FakeVault(
        var record: MemberSession? = null,
        var signedOut: Boolean = false,
        var readOverride: VaultReadOutcome? = null,
    ) : MemberVaultBackend {
        var readCalls = 0
        var saveCalls = 0
        var clearCalls = 0

        override fun hasPendingCleanup(): Boolean = signedOut && record != null

        override fun read(): VaultReadOutcome {
            readCalls += 1
            readOverride?.let { return it }
            if (signedOut) return VaultReadOutcome.Absent
            return record?.let { VaultReadOutcome.Restored(it) } ?: VaultReadOutcome.Absent
        }

        override fun save(session: MemberSession): VaultWriteOutcome {
            saveCalls += 1
            record = session
            signedOut = false
            return VaultWriteOutcome.Saved
        }

        override fun clearDurably(): VaultClearOutcome {
            clearCalls += 1
            record = null
            signedOut = true
            return VaultClearOutcome.Cleared
        }
    }

    @Test
    fun expiryBoundaryBlocksUseWithoutClaimingServerRejection() {
        val atBoundary = session.copy(expiresAtEpochSeconds = now)

        assertEquals(ActivationCandidateCheck.Eligible, checkActivationCandidate(session, now - 1))
        assertEquals(ActivationCandidateCheck.Expired, checkActivationCandidate(atBoundary, now))
        assertEquals(ActivationCandidateCheck.Expired, checkActivationCandidate(atBoundary, now + 1))
        assertFalse(isLocallyExpired(session, now - 1))
        assertTrue(isLocallyExpired(atBoundary, now))

        val decision = decideIdentity(evaluateExpiryAdvisory(assessLocalExpiry(now, now)))
        assertFalse(decision.canExposePrivateContent)
        assertTrue(decision.shouldQuarantineCredentials)
        assertFalse(decision.shouldClearSession)
        assertEquals(IdentityStatusHint.Locked, decision.nextStatusHint)
    }

    @Test
    fun justExpiredSavedSessionIsRejectedWithoutSendingItOrExchangingCredentials() = runBlocking {
        val transport = FakeReadTransport { MemberReadAcceptance.Accepted(0) }
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
            gate = { persistentPolicy() },
            nowEpochSeconds = { now },
        )

        val outcome = orchestrator.recheckHeldSession(
            session = session.copy(expiresAtEpochSeconds = now),
            generation = 1L,
            origin = MemberVerificationOrigin.ColdRestore,
            isCurrent = { true },
        )

        assertTrue(outcome is NativeMemberRecheckOutcome.Rejected)
        assertEquals(
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.SessionExpiredLocally),
            (outcome as NativeMemberRecheckOutcome.Rejected).decision.outcome,
        )
        // A local expiry is refused without ever being reported as a server revocation.
        assertFalse(outcome.decision.explanation.orEmpty().contains("revoked"))
        assertEquals(0, transport.readCalls)
        assertEquals(0, transport.exchangeCalls)
    }

    @Test
    fun validSavedSessionSurvivesRebootAndUnlocksOnlyAfterVerifiedRead() = runBlocking {
        val vault = FakeVault(record = session)
        val owner = MemberVaultOwner(vault)

        val read = owner.read(owner.beginAttempt()).freshOutcome()
        assertEquals(VaultReadOutcome.Restored(session), read)
        val restored = (read as VaultReadOutcome.Restored).session

        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(restored)!!
        assertEquals(MemberSessionStatus.Verifying, coordinator.status)
        assertFalse(coordinator.canRequestData())

        assertTrue(coordinator.beginVerification(generation))
        val transport = FakeReadTransport { MemberReadAcceptance.Accepted(0) }
        val recheck = NativeAuthOrchestrator(
            transport = transport,
            gate = { persistentPolicy() },
            nowEpochSeconds = { now },
        ).recheckHeldSession(
            session = restored,
            generation = generation,
            origin = MemberVerificationOrigin.ColdRestore,
            isCurrent = coordinator::isCurrent,
        )

        assertEquals(NativeMemberRecheckOutcome.Verified(restored), recheck)
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertTrue(coordinator.canRequestData())
        assertEquals(session, coordinator.sessionForDataRequest(generation))
        assertEquals(1, transport.readCalls)
        assertEquals(0, transport.exchangeCalls)
        assertEquals(0, vault.clearCalls)
        assertEquals(session, vault.record)
    }

    @Test
    fun transientOfflineKeepsSavedLoginAndRecoversOnSameGeneration() = runBlocking {
        val vault = FakeVault(record = session)
        val owner = MemberVaultOwner(vault)
        assertEquals(VaultReadOutcome.Restored(session), owner.read(owner.beginAttempt()).freshOutcome())

        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        assertTrue(coordinator.beginVerification(generation))

        val offline = NativeAuthOrchestrator(
            transport = FakeReadTransport { MemberReadAcceptance.Offline("offline") },
            gate = { persistentPolicy() },
            nowEpochSeconds = { now },
        ).recheckHeldSession(
            session = session,
            generation = generation,
            origin = MemberVerificationOrigin.ColdRestore,
            isCurrent = coordinator::isCurrent,
        )
        assertTrue(offline is NativeMemberRecheckOutcome.Unconfirmed)
        val outcome = memberCheckOutcomeForRecheck((offline as NativeMemberRecheckOutcome.Unconfirmed).decision)
        assertEquals(MemberCheckOutcome.Offline, outcome)
        assertFalse(shouldClearSessionAfterRecheck(outcome))
        assertEquals(MemberSessionStatus.Unavailable, coordinator.applyCheckOutcome(generation, outcome))

        // Locked private views, saved login retained, ownership unchanged for a later retry.
        assertEquals(session, coordinator.current)
        assertFalse(coordinator.canRequestData())
        assertEquals(0, vault.clearCalls)
        assertEquals(session, vault.record)

        assertTrue(coordinator.beginVerification(generation))
        val recovered = NativeAuthOrchestrator(
            transport = FakeReadTransport { MemberReadAcceptance.Accepted(0) },
            gate = { persistentPolicy() },
            nowEpochSeconds = { now },
        ).recheckHeldSession(
            session = session,
            generation = generation,
            origin = MemberVerificationOrigin.ForegroundRetry,
            isCurrent = coordinator::isCurrent,
        )
        assertEquals(NativeMemberRecheckOutcome.Verified(session), recovered)
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertTrue(coordinator.canRequestData())
    }

    @Test
    fun oneDeniedSectionQuarantinesHeldSessionWithoutClearingIt() {
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        controller.rememberVerified(session, presence = MemberCredentialPresence.Present)

        assertTrue(controller.onSectionRejected(session))
        assertTrue(controller.isQuarantined())
        val quarantined = controller.restoreForRotation()
        assertTrue(quarantined is MemberSessionRestore.Quarantined)
        assertEquals(session, (quarantined as MemberSessionRestore.Quarantined).session)

        // A late 401 from a different credential cannot quarantine the held session.
        assertFalse(controller.onSectionRejected(session.copy(jwt = "jwt-other")))

        // Only an explicit sign-out drops it.
        controller.onLogout()
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())
    }

    @Test
    fun confirmedRejectionEndsTheSessionAndStalesLateSuccess() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))

        val rejected = NativeMemberRecheckOutcome.Rejected(
            decideMemberVerification(
                MemberVerificationOrigin.ForegroundRetry,
                IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.RevokedCredentials),
                persistentPolicy(),
            ),
        )
        assertEquals(MemberCheckOutcome.Unauthorized, memberCheckOutcomeForRecheck(rejected.decision))
        assertTrue(shouldClearSessionAfterRecheck(MemberCheckOutcome.Unauthorized))

        assertEquals(
            MemberSessionStatus.ExpiredOrRevoked,
            coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Unauthorized),
        )
        assertNull(coordinator.current)
        assertFalse(coordinator.isCurrent(generation))
        assertNull(coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertFalse(coordinator.canRequestData())
    }

    @Test
    fun transientFailureKeepsOwnershipWhileExplicitSignOutInvalidatesIt() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))

        assertEquals(MemberSessionStatus.RateLimited, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.RateLimited))
        assertEquals(generation, coordinator.generation)
        assertEquals(session, coordinator.current)
        assertTrue(coordinator.isCurrent(generation))

        coordinator.resetLocal(MemberSessionStatus.SignedOut)
        assertTrue(coordinator.generation > generation)
        assertFalse(coordinator.isCurrent(generation))
        assertNull(coordinator.current)
        assertFalse(coordinator.canRequestData())
    }

    @Test
    fun storageAndClockAdvisoriesNeverImplySilentRemoval() {
        // Temporary key-store/storage failure: unreadable, retryable, never "erased".
        val transient = VaultReadOutcome.TransientFailure(VaultFailureReason.KeyStoreUnavailable)
        assertEquals(MemberCredentialPresence.ReadFailed, credentialPresenceForReadOutcome(transient))
        assertTrue(credentialReadFailureMessage(VaultFailureReason.KeyStoreUnavailable).contains("not erased"))
        assertEquals(
            AccountRetryAction.ReadSavedLogin,
            accountRetryAction(
                hasSession = false,
                status = MemberSessionStatus.Unavailable,
                presence = MemberCredentialPresence.ReadFailed,
                canVerifySession = true,
                failureReason = VaultFailureReason.KeyStoreUnavailable,
            ),
        )

        // Malformed record: needs removal or a new sign-in, not an endless retry.
        val corrupt = VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        assertEquals(MemberCredentialPresence.ReadFailed, credentialPresenceForReadOutcome(corrupt))
        assertEquals(
            AccountRetryAction.None,
            accountRetryAction(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.ReadFailed,
                canVerifySession = true,
                failureReason = VaultFailureReason.CorruptRecord,
            ),
        )

        // A backward clock is its own advisory and is never a rejection.
        val backward = assessLocalExpiry(
            session.expiresAtEpochSeconds,
            now,
            previousNowEpochSeconds = now + 60,
        )
        assertEquals(ExpiryAdvisory.ClockMovedBackward, backward)
        val decision = decideIdentity(evaluateExpiryAdvisory(backward))
        assertEquals(
            IdentityUnconfirmedReason.ClockChanged,
            (decision.outcome as IdentityConfirmationOutcome.Unconfirmed).reason,
        )
        assertFalse(decision.canExposePrivateContent)
        assertFalse(decision.shouldClearSession)
    }

    @Test
    fun rememberSignInLabelKeepsTheOptInTruthful() {
        assertEquals(
            "Keep me signed in on this device while my session is valid. " +
                "If it expires, you can use your password manager.",
            REMEMBER_SIGN_IN_LABEL,
        )
        assertFalse(REMEMBER_SIGN_IN_LABEL.contains("forever"))
        assertFalse(REMEMBER_SIGN_IN_LABEL.contains("always"))
    }
}
