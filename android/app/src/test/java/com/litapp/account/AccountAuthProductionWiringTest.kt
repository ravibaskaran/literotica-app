package com.litapp.account

import com.litapp.core.DEFAULT_AUTH_ORIGIN
import com.litapp.core.FreshAuthAttemptToken
import com.litapp.core.FreshAuthTransportResult
import com.litapp.core.FreshIssuanceProof
import com.litapp.core.MemberReadAcceptance
import com.litapp.core.MemberSession
import com.litapp.core.issueFreshProof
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
 * H-02 v2 production-boundary regression coverage. Exercises the real NativeAuthOrchestrator,
 * production gate, fresh proof binding, member read acceptance, MemberVaultOwner and the
 * Account UI/state helpers that AppState and LiveAccountScreen call. Offline, deterministic,
 * synthetic data only.
 */
class AccountAuthProductionWiringTest {
    private val now = 1_000L
    private val candidate = MemberSession("synthetic-jwt", 42L, "member", now + 600)
    private val apiAuthOrigin = DEFAULT_AUTH_ORIGIN

    private fun issued(
        token: FreshAuthAttemptToken,
        session: MemberSession = candidate,
        username: String = "member",
        password: String = "synthetic-password",
    ): FreshAuthTransportResult = FreshAuthTransportResult.Issued(
        session = session,
        proof = token.issueFreshProof(session, DEFAULT_AUTH_ORIGIN, username, password),
    )

    private class FakeTransport(
        private val fresh: (String, String, FreshAuthAttemptToken) -> FreshAuthTransportResult,
        private val read: (String) -> MemberReadAcceptance = { MemberReadAcceptance.Accepted(0) },
        private val onExchange: () -> Unit = {},
        private val onRead: () -> Unit = {},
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
            onExchange()
            return fresh(username, password, attempt)
        }

        override suspend fun verifyMemberRead(jwt: String): MemberReadAcceptance {
            readCalls += 1
            onRead()
            return read(jwt)
        }
    }

    private fun assertVerified(
        outcome: NativeAuthOutcome,
        session: MemberSession,
        persistence: NativeAuthPersistence,
    ): FreshIssuanceProof {
        assertTrue("Expected Verified but was $outcome", outcome is NativeAuthOutcome.Verified)
        val verified = outcome as NativeAuthOutcome.Verified
        assertEquals(session, verified.session)
        assertEquals(persistence, verified.persistence)
        assertNotNull(verified.proof)
        return verified.proof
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
        memberLoginGate(
            identityContractAvailability(),
            APPROVED_IDENTITY_VERIFIER_INSTALLED,
            APPROVED_RESTART_PROOF_INSTALLED,
        )

    private fun approved(mode: NativeAuthMode): () -> MemberLoginPolicy = {
        memberLoginGate(
            IdentityContractAvailability.Approved("approved-ref"),
            verifierInstalled = true,
            restartProofApproved = mode == NativeAuthMode.Persistent,
        )
    }

    @Test
    fun productionDefaultGateRequiresOptInAndRestoresSavedLoginAfterRestart() = runBlocking {
        val gate = productionGate()
        assertEquals(NativeAuthMode.Persistent, gate.mode)
        assertTrue(gate.canShowCredentialForm)
        assertTrue(gate.canCallLoginNetwork)
        assertTrue(gate.canSaveToken)
        assertTrue(gate.canRestoreToVerified)
        assertTrue(gate.persistenceOptInRequired)
        assertTrue(shouldOfferRememberOption(gate.mode, gate.persistenceOptInRequired))

        val optedOutVault = FakeVault()
        val optedOutTransport = FakeTransport(
            fresh = { username, password, token -> issued(token, username = username, password = password) },
            read = { MemberReadAcceptance.Accepted(0) },
        )
        val optedOutOrchestrator = NativeAuthOrchestrator(
            transport = optedOutTransport,
            vaultOwner = MemberVaultOwner(optedOutVault),
            gate = { gate },
            expectedAuthOrigin = apiAuthOrigin,
            nowEpochSeconds = { now },
        )
        var promotedWithoutOptIn = false
        val optedOut = optedOutOrchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            1L,
            isCurrent = { true },
        ) { _, _ ->
            promotedWithoutOptIn = true
            true
        }
        assertVerified(optedOut, candidate, NativeAuthPersistence.OptedOut)
        assertTrue(promotedWithoutOptIn)
        assertEquals(0, optedOutVault.saveCalls.get())

        val vault = FakeVault()
        val transport = FakeTransport(
            fresh = { username, password, token -> issued(token, username = username, password = password) },
            read = { MemberReadAcceptance.Accepted(0) },
        )
        val owner = MemberVaultOwner(vault)
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
            vaultOwner = owner,
            gate = { gate },
            expectedAuthOrigin = apiAuthOrigin,
            nowEpochSeconds = { now },
        )
        var promoted = false
        val saved = orchestrator.attemptSignIn(
            "member",
            "synthetic-password",
            2L,
            persistOptIn = true,
            isCurrent = { true },
        ) { _, _ ->
            promoted = true
            true
        }
        assertVerified(saved, candidate, NativeAuthPersistence.Saved(false))
        assertTrue(promoted)
        assertEquals(1, vault.saveCalls.get())
        assertEquals(candidate, vault.record)

        // Process restart: a fresh owner reads the saved encrypted record and revalidates through
        // the bounded member read without replaying a password.
        val restartedOwner = MemberVaultOwner(vault)
        val restartedRead = restartedOwner.read(restartedOwner.beginAttempt()) as MemberVaultReadResult.Fresh
        assertEquals(VaultReadOutcome.Restored(candidate), restartedRead.outcome)
        val recheckTransport = FakeTransport(
            fresh = { _, _, _ -> error("Cold restore must not replay credentials") },
            read = { MemberReadAcceptance.Accepted(0) },
        )
        val restartedOrchestrator = NativeAuthOrchestrator(
            transport = recheckTransport,
            vaultOwner = restartedOwner,
            gate = { gate },
            expectedAuthOrigin = apiAuthOrigin,
            nowEpochSeconds = { now },
        )
        val recheck = restartedOrchestrator.recheckHeldSession(
            session = candidate,
            generation = 3L,
            origin = MemberVerificationOrigin.ColdRestore,
            isCurrent = { true },
        )
        assertTrue(recheck is NativeMemberRecheckOutcome.Verified)
        assertEquals(0, recheckTransport.exchangeCalls)
        assertEquals(1, recheckTransport.readCalls)

        assertEquals(
            AccountScreenSurface.SignInForm,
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
            ChallengeCompletionAction.ReturnToCredentialEntry,
            challengeCompletionAction(canShowCredentialForm = gate.canShowCredentialForm, hasSession = false),
        )
    }

    @Test
    fun transportFailuresAndExceptionsNeverVerifyPromoteOrSave() = runBlocking {
        val failures = listOf(
            FreshAuthTransportResult.Rejected("synthetic denied"),
            FreshAuthTransportResult.Failure("synthetic failed"),
            FreshAuthTransportResult.Offline("synthetic offline"),
            FreshAuthTransportResult.RateLimited("synthetic limited"),
            FreshAuthTransportResult.Unavailable("synthetic unavailable"),
        )
        failures.forEach { result ->
            val transport = FakeTransport(fresh = { _, _, _ -> result })
            val vault = FakeVault()
            val orchestrator = NativeAuthOrchestrator(
                transport = transport,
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
            assertEquals(0, transport.readCalls)
            assertFalse(promoted)
            assertEquals(0, vault.readCalls.get())
            assertEquals(0, vault.saveCalls.get())
            assertEquals(0, vault.clearCalls.get())
        }

        val throwing = object : NativeAuthTransport {
            override suspend fun exchangeFresh(
                username: String,
                password: String,
                generation: Long,
                attempt: FreshAuthAttemptToken,
            ): FreshAuthTransportResult = throw IllegalStateException("synthetic transport failure")

            override suspend fun verifyMemberRead(jwt: String): MemberReadAcceptance =
                MemberReadAcceptance.Accepted(0)
        }
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = throwing,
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
        assertFalse(promoted)
        assertEquals(0, vault.saveCalls.get())
    }

    @Test
    fun sessionOnlyNeverTouchesVaultEvenWhenBackendReportsPendingCleanup() = runBlocking {
        val vault = FakeVault().apply {
            record = MemberSession("old-synthetic-jwt", 7L, "old", now + 100)
            pendingCleanup = true
        }
        val owner = MemberVaultOwner(vault)
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(
                fresh = { username, password, token ->
                    issued(token, username = username, password = password)
                },
            ),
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

        assertVerified(outcome, candidate, NativeAuthPersistence.NotPersisted)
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
            transport = FakeTransport(
                fresh = { username, password, token ->
                    events += "login"
                    issued(token, username = username, password = password)
                },
                read = {
                    events += "read"
                    MemberReadAcceptance.Accepted(0)
                },
            ),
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

        assertVerified(outcome, candidate, NativeAuthPersistence.Saved(false))
        assertEquals(listOf("login", "read", "promote", "save"), events)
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
            transport = FakeTransport(
                fresh = { username, password, token ->
                    issued(token, username = username, password = password)
                },
            ),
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
    fun persistentWithoutVaultOwnerStillPromotesInMemoryButReportsFailedPersistence(): Unit = runBlocking {
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(
                fresh = { username, password, token ->
                    issued(token, username = username, password = password)
                },
            ),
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
        assertVerified(
            outcome,
            candidate,
            NativeAuthPersistence.Failed(VaultFailureReason.StorageInaccessible, pendingClearResolved = false),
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
    fun failedSignOutAndLocalRemovalKeepPresenceHonestAndNeverClaimServerRevocation() = runBlocking {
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

        val vault = FakeVault()
        vault.record = MemberSession("jwt-saved", 42L, "member", now + 900)
        vault.clearPlan = VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible)
        val removalOwner = MemberVaultOwner(vault)
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        val held = vault.record!!
        controller.rememberVerified(held)

        val removalOutcome = removalOwner.invalidate()
        assertTrue(removalOutcome is VaultClearOutcome.Failed)
        val pending = removalOwner.hasPendingClear()
        assertTrue(pending)

        listOf(
            MemberCredentialPresence.Present to MemberCredentialPresence.Present,
            MemberCredentialPresence.ReadFailed to MemberCredentialPresence.ReadFailed,
        ).forEach { (prior, expected) ->
            val presence = credentialPresenceAfterClearAttempt(removalOutcome, prior)
            assertEquals(expected, presence)
            assertTrue(shouldOfferVaultClearRetry(pending))
            assertFalse(shouldOfferSavedLoginRemoval(presence, pending))
        }
        val failedMessage = localSignOutResultMessage(MemberSignOutKind.LocalRemoval, removalOutcome)
        assertTrue(failedMessage.contains("Couldn't remove the saved login from this device"))
        assertFalse(failedMessage.contains("Saved login removed"))
        assertFalse(failedMessage.contains("server"))
        assertFalse(shouldCallRemoteLogout(MemberSignOutKind.LocalRemoval, hasSessionJwt = true))

        // Local removal drops the in-memory session while pending cleanup still blocks restore.
        controller.onLogout()
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())
        assertEquals(
            VaultReadOutcome.Absent,
            (removalOwner.read(removalOwner.beginAttempt()) as MemberVaultReadResult.Fresh).outcome,
        )
        assertEquals(0, vault.readCalls.get())

        vault.clearPlan = VaultClearOutcome.Cleared
        assertEquals(VaultClearOutcome.Cleared, removalOwner.retryPendingClear())
        assertFalse(removalOwner.hasPendingClear())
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
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(
                fresh = { username, password, token ->
                    issued(token, username = username, password = password)
                },
                read = {
                    coordinator.resetLocal(MemberSessionStatus.SignedOut)
                    memory.onLogout()
                    MemberReadAcceptance.Accepted(0)
                },
            ),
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
        val transport = object : NativeAuthTransport {
            override suspend fun exchangeFresh(
                username: String,
                password: String,
                generation: Long,
                attempt: FreshAuthAttemptToken,
            ): FreshAuthTransportResult {
                val session = if (username == "memberA") accountA else accountB
                return issued(attempt, session, username = username, password = password)
            }

            override suspend fun verifyMemberRead(jwt: String): MemberReadAcceptance {
                if (jwt == accountA.jwt) {
                    verifyEntered.countDown()
                    releaseVerify.await()
                }
                return MemberReadAcceptance.Accepted(0)
            }
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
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
    fun confirmedInvalidSavedLoginClearsDurablyOnlyInPersistentMode() = runBlocking {
        val vault = FakeVault().apply { record = candidate }
        val owner = MemberVaultOwner(vault)
        assertNull(clearRejectedSavedCredential(NativeAuthMode.SessionOnly, owner))
        assertEquals(0, vault.clearCalls.get())
        assertEquals(candidate, vault.record)

        assertEquals(VaultClearOutcome.Cleared, clearRejectedSavedCredential(NativeAuthMode.Persistent, owner))
        assertEquals(1, vault.clearCalls.get())
        assertNull(vault.record)
        assertFalse(owner.hasPendingClear())
    }

    @Test
    fun persistentOptOutStaysProcessMemoryOnlyAcrossRotationAndNeverWritesVault() = runBlocking {
        val vault = FakeVault()
        val gate = approved(NativeAuthMode.Persistent)
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(
                fresh = { username, password, token ->
                    issued(token, username = username, password = password)
                },
            ),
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

        assertVerified(outcome, candidate, NativeAuthPersistence.OptedOut)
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

}
