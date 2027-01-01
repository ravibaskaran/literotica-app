package com.litapp.account

import com.litapp.core.FreshAuthAttemptToken
import com.litapp.core.FreshAuthTransportResult
import com.litapp.core.MemberReadAcceptance
import com.litapp.core.MemberSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AUTH68 saved-login diagnosis matrix. Each case pins one disposition the account contract
 * must keep apart, using a synthetic clock, a fake vault and a fake member read only: no
 * network, no Android runtime, no real credentials. AppState integration is reported as a
 * proposed hunk, not exercised here.
 */
class SavedLoginDiagnosisTest {
    private val now = 1_000L
    private val session = MemberSession("jwt-42", 42L, "fixture-reader", now + 600)

    private fun persistentPolicy(): MemberLoginPolicy = memberLoginGate(
        identityContractAvailability(),
        verifierInstalled = APPROVED_IDENTITY_VERIFIER_INSTALLED,
        restartProofApproved = APPROVED_RESTART_PROOF_INSTALLED,
    )

    private fun MemberVaultReadResult.freshOutcome(): VaultReadOutcome? =
        (this as? MemberVaultReadResult.Fresh)?.outcome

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
            error("a saved-login recheck must never exchange fresh credentials")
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
    fun everyDiagnosisIsDistinctAndOnlyTransientOnesKeepTheRecord() {
        assertEquals(13, SavedLoginDiagnosis.entries.size)
        assertEquals(13, SavedLoginDiagnosis.entries.toSet().size)
        val transient = setOf(
            SavedLoginDiagnosis.NetworkTemporary,
            SavedLoginDiagnosis.RateLimited,
            SavedLoginDiagnosis.VerificationChallenge,
            SavedLoginDiagnosis.StorageUnavailable,
        )
        transient.forEach { diagnosis ->
            assertNotNull(savedLoginExplanation(diagnosis))
            assertNotNull(savedLoginExplanation(diagnosis, sessionOnly = true))
        }
        // Nothing to explain once the saved login is healthy, absent, or deliberately removed.
        listOf(
            SavedLoginDiagnosis.NoSavedLogin,
            SavedLoginDiagnosis.SessionOnly,
            SavedLoginDiagnosis.SavedWriteSucceeded,
            SavedLoginDiagnosis.Restored,
            SavedLoginDiagnosis.RemovedByUser,
        ).forEach { assertNull(savedLoginExplanation(it)) }
    }

    @Test
    fun immediateProcessRecreationKeepsMemoryInProcessAndReloadsFromTheVault() = runBlocking {
        MemberSessionStateRegistry.resetForTests()
        try {
            val controller = MemberSessionStateController(nowEpochSeconds = { now })
            controller.rememberVerified(session, presence = MemberCredentialPresence.Present)
            // Activity recreation: process memory still holds the verified session.
            assertTrue(controller.restoreForRotation() is MemberSessionRestore.Verified)

            // Process death drops that memory; the vault read is the only restore path.
            MemberSessionStateRegistry.resetForTests()
            assertEquals(
                MemberSessionRestore.Absent,
                MemberSessionStateRegistry.forProcess().restoreForRotation(),
            )
            val vault = FakeVault(record = session)
            val owner = MemberVaultOwner(vault)
            val read = VaultReadOutcome.Restored(session)
            assertEquals(read, owner.read(owner.beginAttempt()).freshOutcome())
            assertEquals(SavedLoginDiagnosis.Restored, savedLoginDiagnosisForRead(read, pendingClear = false))
            assertEquals(0, vault.clearCalls)
        } finally {
            MemberSessionStateRegistry.resetForTests()
        }
    }

    @Test
    fun aValidSavedSessionIsStillUsableAfterSimulatedElapsedTime() = runBlocking {
        val vault = FakeVault(record = session)
        val owner = MemberVaultOwner(vault)
        // Half the lifetime passes between launches; the record is unchanged and still eligible.
        val later = now + 300
        assertEquals(ActivationCandidateCheck.Eligible, checkActivationCandidate(session, later))
        val read = VaultReadOutcome.Restored(session)
        assertEquals(read, owner.read(owner.beginAttempt()).freshOutcome())
        assertEquals(
            SavedLoginDiagnosis.Restored,
            savedLoginDiagnosisForRead(read, pendingClear = false),
        )
        assertEquals(0, vault.clearCalls)
        assertEquals(session, vault.record)
    }

    @Test
    fun anAppUpdateWithTheSameSigningKeyKeepsThePayloadContractAndOnlyALostKeyIsUnrecoverable() {
        // The encrypted payload carries the same four fields across builds, so an in-place
        // update that keeps prefs and the key alias decodes the same session.
        val decoded = vaultSessionOutcome(
            jwt = "jwt-legacy",
            userId = 7L,
            username = "member",
            expiresAtEpochSeconds = now + 86_400L,
        )
        assertEquals(
            VaultReadOutcome.Restored(MemberSession("jwt-legacy", 7L, "member", now + 86_400L)),
            decoded,
        )
        assertEquals(SavedLoginDiagnosis.Restored, savedLoginDiagnosisForRead(decoded, pendingClear = false))
        // A complete record still needs key lookup; only a partial one is corrupt.
        assertNull(classifyVaultRecord("aXY=", "YmxvYg=="))
        assertEquals(
            VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord),
            classifyVaultRecord("aXY=", null),
        )
        // A changed signing key or cleared key store surfaces as a missing key, never as "no record".
        val missingKey = VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        assertEquals(SavedLoginDiagnosis.Unrecoverable, savedLoginDiagnosisForRead(missingKey, pendingClear = false))
        assertNotEquals(SavedLoginDiagnosis.NoSavedLogin, savedLoginDiagnosisForRead(missingKey, pendingClear = false))
    }

    @Test
    fun expiryBoundaryIsLocalAndNeverReportedAsAServerRejection() {
        val atBoundary = session.copy(expiresAtEpochSeconds = now)

        assertEquals(ActivationCandidateCheck.Eligible, checkActivationCandidate(session, now - 1))
        assertEquals(SavedLoginDiagnosis.Restored, savedLoginDiagnosisForVerification(ActivationCandidateCheck.Eligible))
        assertEquals(ActivationCandidateCheck.Expired, checkActivationCandidate(atBoundary, now))
        assertEquals(
            SavedLoginDiagnosis.LocallyExpired,
            savedLoginDiagnosisForVerification(checkActivationCandidate(atBoundary, now)),
        )
        assertEquals(
            SavedLoginDiagnosis.LocallyExpired,
            savedLoginDiagnosisForVerification(checkActivationCandidate(atBoundary, now + 1)),
        )
        listOf(ActivationCandidateCheck.MissingExpiry, ActivationCandidateCheck.MalformedExpiry).forEach {
            assertEquals(SavedLoginDiagnosis.LocallyExpired, savedLoginDiagnosisForVerification(it))
        }
        listOf(ActivationCandidateCheck.InvalidToken, ActivationCandidateCheck.InvalidSubject).forEach {
            assertEquals(SavedLoginDiagnosis.Unrecoverable, savedLoginDiagnosisForVerification(it))
        }
        assertNotEquals(
            SavedLoginDiagnosis.ServerRejected,
            savedLoginDiagnosisForVerification(ActivationCandidateCheck.Expired),
        )
        assertFalse(savedLoginExplanation(SavedLoginDiagnosis.LocallyExpired)!!.contains("revoked"))
    }

    @Test
    fun offlineStartupKeepsTheSavedLoginAndRecoversOnRetry() = runBlocking {
        val vault = FakeVault(record = session)
        val owner = MemberVaultOwner(vault)
        val read = owner.read(owner.beginAttempt()).freshOutcome()
        assertEquals(SavedLoginDiagnosis.Restored, savedLoginDiagnosisForRead(read!!, pendingClear = false))

        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        assertTrue(coordinator.beginVerification(generation))
        val offline = NativeAuthOrchestrator(
            transport = FakeReadTransport { MemberReadAcceptance.Offline("offline") },
            gate = { persistentPolicy() },
            nowEpochSeconds = { now },
        ).recheckHeldSession(session, generation, MemberVerificationOrigin.ColdRestore, coordinator::isCurrent)
        val offlineOutcome = memberCheckOutcomeForRecheck((offline as NativeMemberRecheckOutcome.Unconfirmed).decision)
        assertEquals(SavedLoginDiagnosis.NetworkTemporary, savedLoginDiagnosisForCheck(offlineOutcome))
        assertFalse(shouldClearSessionAfterRecheck(offlineOutcome))
        assertEquals(MemberSessionStatus.Unavailable, coordinator.applyCheckOutcome(generation, offlineOutcome))
        // The record and the held session both survive; only private reads are locked.
        assertFalse(coordinator.canRequestData())
        assertEquals(session, coordinator.current)
        assertEquals(0, vault.clearCalls)
        assertEquals(session, vault.record)

        assertTrue(coordinator.beginVerification(generation))
        val recovered = NativeAuthOrchestrator(
            transport = FakeReadTransport { MemberReadAcceptance.Accepted(0) },
            gate = { persistentPolicy() },
            nowEpochSeconds = { now },
        ).recheckHeldSession(session, generation, MemberVerificationOrigin.ForegroundRetry, coordinator::isCurrent)
        assertEquals(NativeMemberRecheckOutcome.Verified(session), recovered)
        assertEquals(SavedLoginDiagnosis.Restored, savedLoginDiagnosisForCheck(MemberCheckOutcome.Ok))
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertTrue(coordinator.canRequestData())
        assertEquals(0, vault.clearCalls)
    }

    @Test
    fun temporaryStorageFailureIsRetryableAndNeverClaimsErasure() = runBlocking {
        val vault = FakeVault(
            record = session,
            readOverride = VaultReadOutcome.TransientFailure(VaultFailureReason.KeyStoreUnavailable),
        )
        val owner = MemberVaultOwner(vault)
        val failedRead = owner.read(owner.beginAttempt()).freshOutcome()!!
        assertEquals(
            SavedLoginDiagnosis.StorageUnavailable,
            savedLoginDiagnosisForRead(failedRead, pendingClear = false),
        )
        assertTrue(savedLoginExplanation(SavedLoginDiagnosis.StorageUnavailable)!!.contains("not erased"))
        assertEquals(0, vault.clearCalls)
        assertEquals(session, vault.record)

        // The same owner recovers without touching the record.
        vault.readOverride = null
        val recovered = owner.read(owner.beginAttempt()).freshOutcome()!!
        assertEquals(SavedLoginDiagnosis.Restored, savedLoginDiagnosisForRead(recovered, pendingClear = false))
        assertEquals(0, vault.clearCalls)
        assertEquals(session, vault.record)
    }

    @Test
    fun confirmedRejectionDiagnosedAndDurablyCleaned() = runBlocking {
        val vault = FakeVault(record = session)
        val owner = MemberVaultOwner(vault)
        val rejected = NativeAuthOrchestrator(
            transport = FakeReadTransport { MemberReadAcceptance.Unauthorized("denied") },
            gate = { persistentPolicy() },
            nowEpochSeconds = { now },
        ).recheckHeldSession(session, 1L, MemberVerificationOrigin.ForegroundRetry) { true }
        val decisionOutcome = memberCheckOutcomeForRecheck((rejected as NativeMemberRecheckOutcome.Rejected).decision)
        assertEquals(SavedLoginDiagnosis.ServerRejected, savedLoginDiagnosisForCheck(decisionOutcome))
        assertTrue(shouldClearSessionAfterRecheck(decisionOutcome))

        assertEquals(
            VaultClearOutcome.Cleared,
            clearRejectedSavedCredential(NativeAuthMode.Persistent, owner),
        )
        assertEquals(1, vault.clearCalls)
        val afterClear = owner.read(owner.beginAttempt()).freshOutcome()
        assertEquals(VaultReadOutcome.Absent, afterClear)
        assertEquals(
            SavedLoginDiagnosis.NoSavedLogin,
            savedLoginDiagnosisForRead(afterClear!!, pendingClear = owner.hasPendingClear()),
        )
    }

    @Test
    fun logoutRacingInFlightVerificationCannotRepublishTheSession() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        assertTrue(coordinator.beginVerification(generation))
        assertEquals(MemberSessionStatus.Verifying, coordinator.status)

        // Logout lands while the authorized read is still in flight.
        coordinator.resetLocal(MemberSessionStatus.SignedOut)
        assertNull(coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertNull(coordinator.current)
        assertFalse(coordinator.canRequestData())
        assertFalse(coordinator.isCurrent(generation))
    }

    @Test
    fun vaultFenceKindsDifferAndOnlyInvalidationDeletesTheSavedRecord() = runBlocking {
        val vault = FakeVault(record = session)
        val owner = MemberVaultOwner(vault)
        val inFlightSave = owner.beginAttempt()

        // A generation-only fence skips the pending write and leaves the saved record readable.
        // AppState does not use this for a cancelled sign-in: that attempt may already have
        // committed its own write, so only a registered invalidation is safe there.
        val fence = owner.beginAttempt()
        assertEquals(MemberVaultSaveResult.Skipped, owner.save(session.copy(userId = 43L), inFlightSave))
        assertEquals(0, vault.saveCalls)
        assertFalse(owner.hasPendingClear())
        assertEquals(VaultReadOutcome.Restored(session), owner.read(fence).freshOutcome())
        assertEquals(0, vault.clearCalls)

        // The registered invalidation durably clears, which is what cancel, remove and sign-out use.
        assertEquals(VaultClearOutcome.Cleared, owner.completeInvalidation(owner.beginInvalidation()))
        assertEquals(1, vault.clearCalls)
        assertEquals(VaultReadOutcome.Absent, owner.read(owner.beginAttempt()).freshOutcome())
        assertEquals(
            SavedLoginDiagnosis.NoSavedLogin,
            savedLoginDiagnosisForRead(VaultReadOutcome.Absent, pendingClear = owner.hasPendingClear()),
        )
        assertEquals(
            SavedLoginDiagnosis.RemovedByUser,
            savedLoginDiagnosisForRead(VaultReadOutcome.Absent, pendingClear = true),
        )
    }

    @Test
    fun repeatedForegroundAndBackgroundVerifiesOncePerAttempt() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        assertTrue(coordinator.beginVerification(generation))
        // Background then foreground again while the check is in flight: no second request.
        assertFalse(coordinator.beginVerification(generation))
        coordinator.finishVerification(generation)
        assertEquals(MemberSessionStatus.Verifying, coordinator.status)
        // After a transient result the same generation may be retried explicitly.
        assertEquals(MemberSessionStatus.Unavailable, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Unavailable))
        assertTrue(needsVerificationBeforeUse(session, MemberSessionStatus.Unavailable, now))
        assertFalse(canUseMemberCredentials(MemberSessionStatus.Unavailable, quarantined = true))
        assertTrue(coordinator.beginVerification(generation))
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertTrue(coordinator.canRequestData())
    }

    @Test
    fun sessionOnlyAndOptedOutSelectionsNeverReportASavedLogin() {
        assertEquals(
            SavedLoginDiagnosis.SessionOnly,
            savedLoginDiagnosisForWrite(NativeAuthPersistence.NotPersisted),
        )
        assertEquals(
            SavedLoginDiagnosis.SessionOnly,
            savedLoginDiagnosisForWrite(NativeAuthPersistence.OptedOut),
        )
        assertEquals(
            SavedLoginDiagnosis.SavedWriteSucceeded,
            savedLoginDiagnosisForWrite(NativeAuthPersistence.Saved(pendingClearResolved = false)),
        )
        assertEquals(
            SavedLoginDiagnosis.SaveWriteFailed,
            savedLoginDiagnosisForWrite(
                NativeAuthPersistence.Failed(VaultFailureReason.StorageInaccessible, pendingClearResolved = false),
            ),
        )
        assertNull(savedLoginExplanation(SavedLoginDiagnosis.SessionOnly, sessionOnly = true))
        assertEquals(
            persistenceWarningForWrite(true),
            savedLoginExplanation(SavedLoginDiagnosis.SaveWriteFailed),
        )
    }

    @Test
    fun pendingClearOutranksEveryStoredReadOutcomeSoNoSavedLoginIsClaimed() {
        val outcomes = listOf(
            VaultReadOutcome.Restored(session),
            VaultReadOutcome.TransientFailure(VaultFailureReason.KeyStoreUnavailable),
            VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord),
            VaultReadOutcome.Absent,
        )
        outcomes.forEach { outcome ->
            val diagnosis = savedLoginDiagnosisForRead(outcome, pendingClear = true)
            assertEquals(SavedLoginDiagnosis.RemovedByUser, diagnosis)
            assertNull(savedLoginExplanation(diagnosis))
        }
    }

    @Test
    fun checkOutcomeMappingCoversEveryMemberResultWithoutInventingIdentityLockCopy() {
        assertEquals(SavedLoginDiagnosis.Restored, savedLoginDiagnosisForCheck(MemberCheckOutcome.Ok))
        assertEquals(SavedLoginDiagnosis.ServerRejected, savedLoginDiagnosisForCheck(MemberCheckOutcome.Unauthorized))
        listOf(
            MemberCheckOutcome.Offline,
            MemberCheckOutcome.NotFound,
            MemberCheckOutcome.Unavailable,
        ).forEach { outcome ->
            assertEquals(SavedLoginDiagnosis.NetworkTemporary, savedLoginDiagnosisForCheck(outcome))
        }
        assertEquals(
            SavedLoginDiagnosis.RateLimited,
            savedLoginDiagnosisForCheck(MemberCheckOutcome.RateLimited),
        )
        assertEquals(
            SavedLoginDiagnosis.VerificationChallenge,
            savedLoginDiagnosisForCheck(MemberCheckOutcome.Challenge(null)),
        )
        assertNull(savedLoginDiagnosisForCheck(MemberCheckOutcome.IdentityUnconfirmed))
    }

    @Test
    fun transientRecoveryCopyOnlyClaimsASavedLoginWhenTheRecordCanExist() {
        listOf(SavedLoginDiagnosis.NetworkTemporary, SavedLoginDiagnosis.RateLimited).forEach { diagnosis ->
            val sessionOnly = savedLoginExplanation(diagnosis, sessionOnly = true)!!
            val saved = savedLoginExplanation(diagnosis, sessionOnly = false)!!
            assertFalse(
                "$diagnosis session-only copy claimed a saved login",
                sessionOnly.contains("saved login", ignoreCase = true),
            )
            assertTrue(
                "$diagnosis saved copy should say the saved login is kept",
                saved.contains("saved login", ignoreCase = true),
            )
            assertTrue("$diagnosis session-only copy should still offer a retry", sessionOnly.contains("retry", ignoreCase = true))
        }
        val challenge = savedLoginExplanation(SavedLoginDiagnosis.VerificationChallenge, sessionOnly = false)!!
        assertFalse(challenge.contains("saved login", ignoreCase = true))
    }

    @Test
    fun diagnosisCopyCarriesNoCredentialsCookiesOrResponseText() {
        val forbidden = listOf(session.jwt, session.username, "http", "cookie", "Bearer", "\n")
        SavedLoginDiagnosis.entries.mapNotNull { savedLoginExplanation(it) }.forEach { copy ->
            forbidden.forEach { needle ->
                assertFalse("copy leaked $needle", copy.contains(needle, ignoreCase = true))
            }
            assertTrue(copy.isNotBlank())
        }
    }
}
