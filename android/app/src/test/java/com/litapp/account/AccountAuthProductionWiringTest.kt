package com.litapp.account

import com.litapp.core.LiveResult
import com.litapp.core.MemberSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * NA-05 production-boundary regression coverage. Exercises the real NativeAuthOrchestrator,
 * production gate, FailClosed verifier, MemberVaultOwner and the Account UI/state helpers
 * that AppState and LiveAccountScreen call. Offline, deterministic, synthetic data only.
 */
class AccountAuthProductionWiringTest {
    private val now = 1_000L
    private val candidate = MemberSession("synthetic-jwt", 42L, "member", now + 600)
    private val confirmed = IdentityConfirmationOutcome.Confirmed(42L, "approved-ref")

    private class FakeTransport(
        private val result: LiveResult<MemberSession>,
        private val onLogin: () -> Unit = {},
    ) : NativeAuthTransport {
        var loginCalls = 0
        override suspend fun login(username: String, password: String): LiveResult<MemberSession> {
            loginCalls += 1
            onLogin()
            return result
        }
    }

    private class FakeVerifier(
        private val outcome: IdentityConfirmationOutcome,
        private val onVerify: () -> Unit = {},
    ) : NativeIdentityVerifier {
        var calls = 0
        override suspend fun verify(candidate: MemberSession, generation: Long): IdentityConfirmationOutcome {
            calls += 1
            onVerify()
            return outcome
        }
    }

    private class FakeVault : MemberVaultBackend {
        val readCalls = AtomicInteger(0)
        val saveCalls = AtomicInteger(0)
        val clearCalls = AtomicInteger(0)
        val pendingCleanupCalls = AtomicInteger(0)

        @Volatile
        var savePlan: VaultWriteOutcome = VaultWriteOutcome.Saved

        @Volatile
        var clearPlan: VaultClearOutcome = VaultClearOutcome.Cleared

        @Volatile
        var pendingCleanup: Boolean = false

        @Volatile
        var record: MemberSession? = null

        @Volatile
        var onRead: (() -> Unit)? = null

        @Volatile
        var onSave: (() -> Unit)? = null

        @Volatile
        var onClear: (() -> Unit)? = null

        override fun read(): VaultReadOutcome {
            readCalls.incrementAndGet()
            onRead?.invoke()
            return record?.let { VaultReadOutcome.Restored(it) } ?: VaultReadOutcome.Absent
        }

        override fun save(session: MemberSession): VaultWriteOutcome {
            saveCalls.incrementAndGet()
            onSave?.invoke()
            val outcome = savePlan
            if (outcome == VaultWriteOutcome.Saved) {
                record = session
                pendingCleanup = false
            }
            return outcome
        }

        override fun clearDurably(): VaultClearOutcome {
            clearCalls.incrementAndGet()
            onClear?.invoke()
            val outcome = clearPlan
            when (outcome) {
                VaultClearOutcome.Cleared -> {
                    record = null
                    pendingCleanup = false
                }
                VaultClearOutcome.Durable -> {
                    pendingCleanup = record != null
                }
                is VaultClearOutcome.Failed -> Unit
            }
            return outcome
        }

        override fun hasPendingCleanup(): Boolean {
            pendingCleanupCalls.incrementAndGet()
            return pendingCleanup
        }
    }

    private fun productionGate(): MemberLoginPolicy =
        memberLoginGate(identityContractAvailability(), APPROVED_IDENTITY_VERIFIER_INSTALLED)

    private fun approved(mode: NativeAuthMode): () -> MemberLoginPolicy = {
        memberLoginGate(
            IdentityContractAvailability.Approved("approved-ref"),
            verifierInstalled = true,
            restartProofApproved = mode == NativeAuthMode.Persistent,
        )
    }

    @Test
    fun productionDefaultBlocksSignInBeforeVaultReadSaveOrPromoteAndKeepsGuestUsable() = runBlocking {
        val transport = FakeTransport(LiveResult.Ok(candidate))
        val verifier = FakeVerifier(confirmed)
        val vault = FakeVault()
        val gate = productionGate()
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
            verifier = verifier,
            vaultOwner = MemberVaultOwner(vault),
            gate = { gate },
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            1L,
            isCurrent = { true },
        ) { _, _ ->
            promoted = true
            true
        }

        assertTrue(outcome is NativeAuthOutcome.Blocked)
        assertEquals(NativeAuthMode.Unavailable, gate.mode)
        assertFalse(gate.canShowCredentialForm)
        assertFalse(gate.canCallLoginNetwork)
        assertEquals(0, transport.loginCalls)
        assertEquals(0, verifier.calls)
        assertFalse(promoted)
        assertEquals(0, vault.readCalls.get())
        assertEquals(0, vault.saveCalls.get())
        assertEquals(0, vault.clearCalls.get())

        assertEquals(
            AccountScreenSurface.GuestNoCredential,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.Absent,
                canShowCredentialForm = gate.canShowCredentialForm,
            ),
        )
        assertTrue(gate.preservesGuestAccess)
        assertTrue(guestNoCredentialBody().contains("Reading"))
        assertTrue(guestNoCredentialBody().contains("local Library"))
        assertFalse(shouldOfferSavedLoginRemoval(MemberCredentialPresence.Absent, vaultClearPending = false))
        assertEquals(
            AccountRetryAction.None,
            accountRetryAction(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.Absent,
                canVerifySession = gate.canShowCredentialForm,
            ),
        )
        assertEquals(
            ChallengeCompletionAction.None,
            challengeCompletionAction(canShowCredentialForm = gate.canShowCredentialForm, hasSession = false),
        )
    }

    @Test
    fun productionFailClosedVerifierCannotConfirmEvenWhenAnApprovedGateIsInjected() = runBlocking {
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = FailClosedNativeIdentityVerifier,
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            5L,
            isCurrent = { true },
        ) { _, _ ->
            promoted = true
            true
        }

        assertTrue(outcome is NativeAuthOutcome.Unconfirmed)
        val decision = (outcome as NativeAuthOutcome.Unconfirmed).decision
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract),
            decision.outcome,
        )
        assertFalse(decision.canExposePrivateContent)
        assertTrue(decision.preservesGuestAccess)
        assertFalse(promoted)
        assertEquals(0, vault.readCalls.get())
        assertEquals(0, vault.saveCalls.get())
        assertEquals(0, vault.clearCalls.get())
    }

    @Test
    fun transportFailuresAndExceptionsNeverVerifyPromoteOrSave() = runBlocking {
        val failures = listOf(
            LiveResult.Unauthorized("synthetic denied"),
            LiveResult.Offline("synthetic offline"),
            LiveResult.RateLimited("synthetic limited"),
            LiveResult.NotFound("synthetic missing"),
            LiveResult.Unavailable("synthetic unavailable"),
        )
        failures.forEach { result ->
            val verifier = FakeVerifier(confirmed)
            val vault = FakeVault()
            val orchestrator = NativeAuthOrchestrator(
                transport = FakeTransport(result),
                verifier = verifier,
                vaultOwner = MemberVaultOwner(vault),
                gate = approved(NativeAuthMode.Persistent),
                nowEpochSeconds = { now },
            )
            var promoted = false
            val outcome = orchestrator.attemptSignIn(
                "member",
                "synthetic-password",
                3L,
                isCurrent = { true },
            ) { _, _ ->
                promoted = true
                true
            }
            assertTrue("Expected Failure for $result", outcome is NativeAuthOutcome.Failure)
            assertEquals(0, verifier.calls)
            assertFalse(promoted)
            assertEquals(0, vault.readCalls.get())
            assertEquals(0, vault.saveCalls.get())
            assertEquals(0, vault.clearCalls.get())
        }

        val throwing = object : NativeAuthTransport {
            override suspend fun login(username: String, password: String): LiveResult<MemberSession> =
                throw IllegalStateException("synthetic transport failure")
        }
        val verifier = FakeVerifier(confirmed)
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = throwing,
            verifier = verifier,
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            3L,
            isCurrent = { true },
        ) { _, _ ->
            promoted = true
            true
        }
        assertTrue(outcome is NativeAuthOutcome.Failure)
        assertEquals(0, verifier.calls)
        assertFalse(promoted)
        assertEquals(0, vault.saveCalls.get())
    }

    @Test
    fun blankTokenAndInvalidSubjectAreRejectedBeforeVerifierOrVault() = runBlocking {
        listOf(
            candidate.copy(jwt = ""),
            candidate.copy(jwt = "   "),
            candidate.copy(userId = 0L),
            candidate.copy(userId = -1L),
        ).forEach { bad ->
            val verifier = FakeVerifier(confirmed)
            val vault = FakeVault()
            val orchestrator = NativeAuthOrchestrator(
                transport = FakeTransport(LiveResult.Ok(bad)),
                verifier = verifier,
                vaultOwner = MemberVaultOwner(vault),
                gate = approved(NativeAuthMode.Persistent),
                nowEpochSeconds = { now },
            )
            var promoted = false
            val outcome = orchestrator.attemptSignIn(
                "member",
                "synthetic-password",
                3L,
                isCurrent = { true },
            ) { _, _ ->
                promoted = true
                true
            }
            assertTrue(outcome is NativeAuthOutcome.Failure)
            assertEquals(0, verifier.calls)
            assertFalse(promoted)
            assertEquals(0, vault.readCalls.get())
            assertEquals(0, vault.saveCalls.get())
            assertEquals(0, vault.clearCalls.get())
        }
    }

    @Test
    fun sessionOnlyNeverTouchesVaultEvenWhenBackendReportsPendingCleanup() = runBlocking {
        val vault = FakeVault().apply {
            record = MemberSession("old-synthetic-jwt", 7L, "old", now + 100)
            pendingCleanup = true
        }
        val owner = MemberVaultOwner(vault)
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = FakeVerifier(confirmed),
            vaultOwner = owner,
            gate = approved(NativeAuthMode.SessionOnly),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            9L,
            isCurrent = { true },
        ) { _, _ ->
            promoted = true
            true
        }

        assertEquals(NativeAuthOutcome.Verified(candidate, NativeAuthPersistence.NotPersisted), outcome)
        assertTrue(promoted)
        assertTrue(owner.hasPendingClear())
        assertEquals(0, vault.readCalls.get())
        assertEquals(0, vault.saveCalls.get())
        assertEquals(0, vault.clearCalls.get())
    }

    @Test
    fun persistentPromotesBeforeSavingAndRecordsTheSaveOrder() = runBlocking {
        val events = mutableListOf<String>()
        val promoted = AtomicBoolean(false)
        val vault = FakeVault().apply {
            onSave = {
                assertTrue("Vault save must run after promotion", promoted.get())
                events += "save"
            }
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)) { events += "login" },
            verifier = FakeVerifier(confirmed) { events += "verify" },
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        val outcome = orchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            4L,
            persistOptIn = true,
            isCurrent = { true },
        ) { _, _ ->
            events += "promote"
            promoted.set(true)
            true
        }

        assertEquals(NativeAuthOutcome.Verified(candidate, NativeAuthPersistence.Saved(false)), outcome)
        assertEquals(listOf("login", "verify", "promote", "save"), events)
        assertEquals(1, vault.saveCalls.get())
        assertEquals(candidate, vault.record)
    }

    @Test
    fun lateSaveCompletionAfterNewerGenerationIsStaleNotVerified() = runBlocking {
        val current = AtomicBoolean(true)
        val fake = FakeVault()
        val owner = MemberVaultOwner(fake)
        val newTokenHolder = arrayOfNulls<VaultOperationToken>(1)
        fake.onSave = {
            // A newer sign-in/logout begins while this save is in flight.
            newTokenHolder[0] = owner.beginAttempt()
            current.set(false)
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = FakeVerifier(confirmed),
            vaultOwner = owner,
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            6L,
            persistOptIn = true,
            isCurrent = { current.get() },
        ) { _, _ ->
            promoted = true
            true
        }

        assertEquals(NativeAuthOutcome.Stale, outcome)
        assertTrue(promoted)
        val newToken = newTokenHolder[0]
        assertNotNull(newToken)

        fake.onSave = null
        val newer = MemberSession("newer-synthetic-jwt", 77L, "other", now + 900)
        assertEquals(MemberVaultSaveResult.Saved(false), owner.save(newer, newToken!!))
        val read = owner.read(owner.beginAttempt())
        assertEquals(
            VaultReadOutcome.Restored(newer),
            (read as MemberVaultReadResult.Fresh).outcome,
        )
    }

    @Test
    fun persistentWithoutVaultOwnerStillPromotesInMemoryButReportsFailedPersistence() = runBlocking {
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = FakeVerifier(confirmed),
            vaultOwner = null,
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            2L,
            persistOptIn = true,
            isCurrent = { true },
        ) { _, _ ->
            promoted = true
            true
        }

        assertTrue(promoted)
        assertEquals(
            NativeAuthOutcome.Verified(
                candidate,
                NativeAuthPersistence.Failed(VaultFailureReason.StorageInaccessible, pendingClearResolved = false),
            ),
            outcome,
        )
    }

    @Test
    fun signOutOutcomeWiringKeepsDurablePendingAcrossRestartAndHidesRemovalUntilResolved() = runBlocking {
        val fake = FakeVault()
        fake.record = MemberSession("jwt-a", 1L, "a", now + 900)
        val owner = MemberVaultOwner(fake)
        fake.clearPlan = VaultClearOutcome.Durable

        val outcome = owner.invalidate()
        assertEquals(VaultClearOutcome.Durable, outcome)
        assertTrue(owner.hasPendingClear())
        assertTrue(owner.hasPersistedPendingCleanup())
        assertTrue(fake.hasPendingCleanup())

        val presence = credentialPresenceAfterClearAttempt(outcome, MemberCredentialPresence.Present)
        assertEquals(MemberCredentialPresence.Absent, presence)
        assertTrue(shouldOfferVaultClearRetry(vaultClearPending = true))
        assertFalse(shouldOfferSavedLoginRemoval(presence, vaultClearPending = true))
        val message = localSignOutResultMessage(MemberSignOutKind.LocalRemoval, outcome)
        assertTrue(message.contains("cleanup"))
        assertFalse(message.contains("Saved login removed"))
        assertFalse(message.contains("server"))
        assertFalse(shouldCallRemoteLogout(MemberSignOutKind.LocalRemoval, hasSessionJwt = true))

        // Simulated process restart over the same backend.
        val restarted = MemberVaultOwner(fake)
        assertTrue(restarted.hasPendingClear())
        val readWhilePending = restarted.read(restarted.beginAttempt())
        assertEquals(
            VaultReadOutcome.Absent,
            (readWhilePending as MemberVaultReadResult.Fresh).outcome,
        )
        assertEquals(0, fake.readCalls.get())

        fake.clearPlan = VaultClearOutcome.Cleared
        assertEquals(VaultClearOutcome.Cleared, restarted.retryPendingClear())
        assertFalse(restarted.hasPendingClear())
        assertFalse(fake.hasPendingCleanup())
        assertNull(restarted.retryPendingClear())
        assertNull(logoutWarningForClear(VaultClearOutcome.Cleared))
    }

    @Test
    fun failedSignOutKeepsCredentialHonestAndNeverClaimsServerRevocation() = runBlocking {
        val fake = FakeVault()
        fake.record = MemberSession("jwt-a", 1L, "a", now + 900)
        val owner = MemberVaultOwner(fake)
        fake.clearPlan = VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible)

        val outcome = owner.invalidate()
        assertTrue(outcome is VaultClearOutcome.Failed)
        assertTrue(owner.hasPendingClear())
        assertEquals(
            MemberCredentialPresence.Present,
            credentialPresenceAfterClearAttempt(outcome, MemberCredentialPresence.Present),
        )
        assertEquals(
            MemberCredentialPresence.ReadFailed,
            credentialPresenceAfterClearAttempt(outcome, MemberCredentialPresence.ReadFailed),
        )
        // Pending clear blocks restore even though the physical record remains.
        assertEquals(
            VaultReadOutcome.Absent,
            (owner.read(owner.beginAttempt()) as MemberVaultReadResult.Fresh).outcome,
        )
        val message = localSignOutResultMessage(MemberSignOutKind.ActiveSignOut, outcome)
        assertFalse(message.contains("Signed out on the site"))
        assertFalse(message.contains("server"))
        assertEquals(
            RemoteLogoutStatus.Unknown,
            classifyRemoteLogoutStatus(RemoteLogoutHttpOutcome.NotFound),
        )
        assertTrue(shouldCallRemoteLogout(MemberSignOutKind.ActiveSignOut, hasSessionJwt = true))
    }

    @Test
    fun accountSurfaceAndControlsForCheckingLockedAvailableAndExpiredStates() {
        val production = productionGate()

        // Checking states never surface the private hub and never offer a retry or destructive removal.
        listOf(
            Triple(false, MemberSessionStatus.SignedOut, MemberCredentialPresence.Checking),
            Triple(false, MemberSessionStatus.Restoring, MemberCredentialPresence.Absent),
            Triple(true, MemberSessionStatus.Verifying, MemberCredentialPresence.Present),
        ).forEach { (hasSession, status, presence) ->
            assertEquals(
                AccountScreenSurface.Checking,
                accountScreenSurface(hasSession, status, presence, production.canShowCredentialForm),
            )
            assertFalse(hasSession && status == MemberSessionStatus.Verified)
            assertEquals(
                AccountRetryAction.None,
                accountRetryAction(
                    hasSession = hasSession,
                    status = status,
                    presence = presence,
                    canVerifySession = production.canShowCredentialForm,
                ),
            )
        }

        // Locked saved credential states distinguish present, unreadable and absent.
        assertEquals(
            AccountScreenSurface.LockedSavedCredential,
            accountScreenSurface(false, MemberSessionStatus.SignedOut, MemberCredentialPresence.Present, false),
        )
        assertEquals(
            AccountScreenSurface.LockedSavedCredential,
            accountScreenSurface(false, MemberSessionStatus.SignedOut, MemberCredentialPresence.ReadFailed, false),
        )
        assertEquals(
            AccountScreenSurface.LockedSavedCredential,
            accountScreenSurface(true, MemberSessionStatus.IdentityLocked, MemberCredentialPresence.Absent, false),
        )
        assertFalse(shouldOfferSavedLoginRemoval(MemberCredentialPresence.Absent, vaultClearPending = false))
        assertFalse(shouldOfferSavedLoginRemoval(MemberCredentialPresence.Checking, vaultClearPending = false))
        assertTrue(shouldOfferSavedLoginRemoval(MemberCredentialPresence.Present, vaultClearPending = false))
        assertTrue(shouldOfferSavedLoginRemoval(MemberCredentialPresence.ReadFailed, vaultClearPending = false))

        // SessionOnly and Persistent gates both show credential entry for a guest, never a hub.
        val sessionOnly = memberLoginGate(
            IdentityContractAvailability.Approved("approved-ref"),
            verifierInstalled = true,
        )
        val persistent = memberLoginGate(
            IdentityContractAvailability.Approved("approved-ref"),
            verifierInstalled = true,
            restartProofApproved = true,
        )
        assertEquals(NativeAuthMode.SessionOnly, sessionOnly.mode)
        assertFalse(sessionOnly.canSaveToken)
        assertEquals(NativeAuthMode.Persistent, persistent.mode)
        assertTrue(persistent.canSaveToken)
        listOf(sessionOnly, persistent).forEach { policy ->
            assertEquals(
                AccountScreenSurface.SignInForm,
                accountScreenSurface(
                    hasSession = false,
                    status = MemberSessionStatus.SignedOut,
                    presence = MemberCredentialPresence.Absent,
                    canShowCredentialForm = policy.canShowCredentialForm,
                ),
            )
            assertEquals(
                ChallengeCompletionAction.ReturnToCredentialEntry,
                challengeCompletionAction(policy.canShowCredentialForm, hasSession = false),
            )
            assertEquals(
                AccountRetryAction.None,
                accountRetryAction(
                    hasSession = false,
                    status = MemberSessionStatus.SignedOut,
                    presence = MemberCredentialPresence.Absent,
                    canVerifySession = policy.canShowCredentialForm,
                ),
            )
            assertFalse(shouldOfferSavedLoginRemoval(MemberCredentialPresence.Absent, vaultClearPending = false))
        }

        // Expired: distinct surface without sign-in, form when sign-in is available, locked if credential present.
        assertEquals(
            AccountScreenSurface.ExpiredSignedOut,
            accountScreenSurface(false, MemberSessionStatus.ExpiredOrRevoked, MemberCredentialPresence.Absent, false),
        )
        assertEquals(
            AccountScreenSurface.SignInForm,
            accountScreenSurface(false, MemberSessionStatus.ExpiredOrRevoked, MemberCredentialPresence.Absent, true),
        )
        assertEquals(
            AccountScreenSurface.LockedSavedCredential,
            accountScreenSurface(false, MemberSessionStatus.ExpiredOrRevoked, MemberCredentialPresence.Present, true),
        )
        assertEquals(
            ChallengeCompletionAction.ReturnToCredentialEntry,
            challengeCompletionAction(canShowCredentialForm = true, hasSession = false),
        )
    }

    @Test
    fun staleRestoreReadAfterNewSignInCannotLeaveAccountChecking() = runBlocking {
        val fake = FakeVault()
        val restored = MemberSession("jwt-old", 42L, "member", now + 600)
        fake.record = restored
        val owner = MemberVaultOwner(fake)
        val coordinator = MemberSessionCoordinator()

        val restoreGeneration = coordinator.beginRestore(restored)!!
        assertEquals(MemberSessionStatus.Verifying, coordinator.status)
        val readToken = owner.beginAttempt()

        val readEntered = CountDownLatch(1)
        val releaseRead = CountDownLatch(1)
        fake.onRead = {
            readEntered.countDown()
            releaseRead.await()
        }
        val readJob = async(Dispatchers.IO) { owner.read(readToken) }
        assertTrue(readEntered.await(5, TimeUnit.SECONDS))

        // A new sign-in supersedes the in-flight restore read.
        val signInGeneration = coordinator.beginSignIn()
        assertFalse(coordinator.isCurrent(restoreGeneration))
        val signInToken = owner.beginAttempt()
        releaseRead.countDown()

        assertEquals(MemberVaultReadResult.Stale, readJob.await())
        assertNull(credentialPresenceForReadResult(MemberVaultReadResult.Stale))

        // An already-aborted read returns Stale immediately without touching the backend.
        val backendReads = fake.readCalls.get()
        assertEquals(MemberVaultReadResult.Stale, owner.read(readToken))
        assertEquals(backendReads, fake.readCalls.get())

        val newer = MemberSession("jwt-new", 77L, "other", now + 900)
        assertEquals(MemberVaultSaveResult.Saved(false), owner.save(newer, signInToken))
        assertTrue(coordinator.acceptVerified(newer, signInGeneration))
        assertEquals(MemberSessionStatus.Verified, coordinator.status)

        // The stale restore outcome cannot drag the newer verified session back into Checking.
        assertNull(coordinator.applyCheckOutcome(restoreGeneration, MemberCheckOutcome.Offline))
        assertEquals(MemberSessionStatus.Verified, coordinator.status)
        assertEquals(
            AccountScreenSurface.VerifiedHub,
            accountScreenSurface(
                hasSession = true,
                status = coordinator.status,
                presence = MemberCredentialPresence.Present,
                canShowCredentialForm = false,
            ),
        )
    }

    @Test
    fun signOutDuringVerificationLeavesNoPromotedSessionOrRestorableMemory() = runBlocking {
        val coordinator = MemberSessionCoordinator()
        val memory = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        val generation = coordinator.beginSignIn()
        val verifier = object : NativeIdentityVerifier {
            override suspend fun verify(candidate: MemberSession, generation: Long): IdentityConfirmationOutcome {
                coordinator.resetLocal(MemberSessionStatus.SignedOut)
                memory.onLogout()
                return confirmed
            }
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = verifier,
            vaultOwner = null,
            gate = approved(NativeAuthMode.SessionOnly),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            generation,
            isCurrent = { coordinator.isCurrent(it) },
        ) { session, promotedGeneration ->
            promoted = true
            coordinator.acceptVerified(session, promotedGeneration).also {
                if (it) memory.rememberVerified(session)
            }
        }
        assertEquals(NativeAuthOutcome.Stale, outcome)
        assertFalse(promoted)
        assertNull(coordinator.current)
        assertFalse(coordinator.canRequestData())
        assertNull(coordinator.sessionForDataRequest(generation))
        assertEquals(MemberSessionRestore.Absent, memory.restoreForRotation())
    }

    @Test
    fun lateVerificationForAccountACannotReplaceAccountBMemory() = runBlocking {
        val coordinator = MemberSessionCoordinator()
        val memory = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        val accountA = MemberSession("synthetic-jwt-a", 42L, "memberA", now + 600)
        val accountB = MemberSession("synthetic-jwt-b", 77L, "memberB", now + 900)
        val verifyEntered = CountDownLatch(1)
        val releaseVerify = CountDownLatch(1)
        val verifier = object : NativeIdentityVerifier {
            override suspend fun verify(candidate: MemberSession, generation: Long): IdentityConfirmationOutcome {
                if (candidate.userId == accountA.userId) {
                    verifyEntered.countDown()
                    releaseVerify.await()
                    return IdentityConfirmationOutcome.Confirmed(accountA.userId, "approved-ref")
                }
                return IdentityConfirmationOutcome.Confirmed(candidate.userId, "approved-ref")
            }
        }
        val transport = object : NativeAuthTransport {
            override suspend fun login(username: String, password: String): LiveResult<MemberSession> =
                if (username == "memberA") LiveResult.Ok(accountA) else LiveResult.Ok(accountB)
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
            verifier = verifier,
            vaultOwner = null,
            gate = approved(NativeAuthMode.SessionOnly),
            nowEpochSeconds = { now },
        )
        val generationA = coordinator.beginSignIn()
        val pendingA = async(Dispatchers.IO) {
            orchestrator.attemptSignIn(
                "memberA",
                "synthetic-password",
                generationA,
                isCurrent = { coordinator.isCurrent(it) },
            ) { session, promotedGeneration ->
                coordinator.acceptVerified(session, promotedGeneration).also {
                    if (it) memory.rememberVerified(session)
                }
            }
        }
        assertTrue(verifyEntered.await(5, TimeUnit.SECONDS))

        // Account switch to B while A's verification is still in flight.
        val generationB = coordinator.beginSignIn()
        assertTrue(coordinator.acceptVerified(accountB, generationB))
        memory.rememberVerified(accountB)
        releaseVerify.countDown()

        assertEquals(NativeAuthOutcome.Stale, pendingA.await())
        assertEquals(accountB, coordinator.current)
        assertEquals(MemberSessionRestore.Verified(accountB), memory.restoreForRotation())
        // A late rejection from A's old credential must not quarantine B.
        assertFalse(memory.onSectionRejected(accountA))
        assertEquals(MemberSessionRestore.Verified(accountB), memory.restoreForRotation())
    }

    @Test
    fun persistentOptOutStaysProcessMemoryOnlyAcrossRotationAndNeverWritesVault() = runBlocking {
        val vault = FakeVault()
        val gate = approved(NativeAuthMode.Persistent)
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = FakeVerifier(confirmed),
            vaultOwner = MemberVaultOwner(vault),
            gate = gate,
            nowEpochSeconds = { now },
        )
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            1L,
            persistOptIn = false,
            isCurrent = { true },
        ) { session, _ ->
            promoted = true
            controller.rememberVerified(
                session,
                persistence = MemberMemoryPersistence.OptedOut,
                presence = MemberCredentialPresence.Absent,
            )
            true
        }

        assertEquals(NativeAuthOutcome.Verified(candidate, NativeAuthPersistence.OptedOut), outcome)
        assertTrue(promoted)
        assertEquals(0, vault.readCalls.get())
        assertEquals(0, vault.saveCalls.get())
        assertEquals(0, vault.clearCalls.get())

        // Ordinary rotation restores the opted-out session from process memory only.
        assertEquals(
            MemberSessionRestore.Verified(
                candidate,
                persistence = MemberMemoryPersistence.OptedOut,
                presence = MemberCredentialPresence.Absent,
            ),
            controller.restoreForRotation(),
        )
        // Process death drops the process-scoped memory because nothing was persisted.
        val restarted = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        assertEquals(MemberSessionRestore.Absent, restarted.restoreForRotation())
    }

    @Test
    fun failedLocalRemovalKeepsPresenceHonestHidesRemovalAndClearsOnRetryWithoutRemote() = runBlocking {
        val vault = FakeVault()
        vault.record = MemberSession("jwt-saved", 42L, "member", now + 900)
        vault.clearPlan = VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible)
        val owner = MemberVaultOwner(vault)
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        val held = vault.record!!
        controller.rememberVerified(held)

        val outcome = owner.invalidate()
        assertTrue(outcome is VaultClearOutcome.Failed)
        val pending = owner.hasPendingClear()
        assertTrue(pending)

        listOf(
            MemberCredentialPresence.Present to MemberCredentialPresence.Present,
            MemberCredentialPresence.ReadFailed to MemberCredentialPresence.ReadFailed,
        ).forEach { (prior, expected) ->
            val presence = credentialPresenceAfterClearAttempt(outcome, prior)
            assertEquals(expected, presence)
            assertTrue(shouldOfferVaultClearRetry(pending))
            assertFalse(shouldOfferSavedLoginRemoval(presence, pending))
        }
        val failedMessage = localSignOutResultMessage(MemberSignOutKind.LocalRemoval, outcome)
        assertTrue(failedMessage.contains("Couldn't remove the saved login from this device"))
        assertFalse(failedMessage.contains("Saved login removed"))
        assertFalse(failedMessage.contains("server"))
        assertFalse(shouldCallRemoteLogout(MemberSignOutKind.LocalRemoval, hasSessionJwt = true))

        // Local removal drops the in-memory session while pending cleanup still blocks restore.
        controller.onLogout()
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())
        assertEquals(
            VaultReadOutcome.Absent,
            (owner.read(owner.beginAttempt()) as MemberVaultReadResult.Fresh).outcome,
        )
        assertEquals(0, vault.readCalls.get())

        vault.clearPlan = VaultClearOutcome.Cleared
        assertEquals(VaultClearOutcome.Cleared, owner.retryPendingClear())
        assertFalse(owner.hasPendingClear())
        assertEquals(
            MemberCredentialPresence.Absent,
            credentialPresenceAfterClearAttempt(VaultClearOutcome.Cleared, MemberCredentialPresence.ReadFailed),
        )
        assertEquals(
            "Saved login removed from this device.",
            localSignOutResultMessage(MemberSignOutKind.LocalRemoval, VaultClearOutcome.Cleared),
        )
        assertFalse(shouldOfferSavedLoginRemoval(MemberCredentialPresence.Absent, vaultClearPending = false))
        assertEquals(0, vault.saveCalls.get())
    }
}
