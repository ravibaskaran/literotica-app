package com.litapp.account

import com.litapp.core.LiveResult
import com.litapp.core.MemberSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * NA-05 production orchestration coverage: exercises the real NativeAuthOrchestrator
 * used by AppState, including gate, candidate checks, verification order, stale
 * generations, persistence decisions and SessionOnly vault isolation.
 */
class NativeAuthOrchestratorTest {
    private val now = 1_000L
    private val candidate = MemberSession("candidate-jwt", 42L, "member", now + 600)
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
        var readCalls = 0
        var saveCalls = 0
        var clearCalls = 0
        var saveOutcome: VaultWriteOutcome = VaultWriteOutcome.Saved
        var pendingCleanup = false
        var record: MemberSession? = null

        override fun read(): VaultReadOutcome {
            readCalls += 1
            return record?.let { VaultReadOutcome.Restored(it) } ?: VaultReadOutcome.Absent
        }

        override fun save(session: MemberSession): VaultWriteOutcome {
            saveCalls += 1
            if (saveOutcome == VaultWriteOutcome.Saved) record = session
            return saveOutcome
        }

        override fun clearDurably(): VaultClearOutcome {
            clearCalls += 1
            record = null
            pendingCleanup = false
            return VaultClearOutcome.Cleared
        }

        override fun hasPendingCleanup(): Boolean = pendingCleanup
    }

    private fun approved(mode: NativeAuthMode): () -> MemberLoginPolicy = {
        memberLoginGate(
            IdentityContractAvailability.Approved("approved-ref"),
            verifierInstalled = true,
            restartProofApproved = mode == NativeAuthMode.Persistent,
        )
    }

    @Test
    fun sessionOnlyVerifiesThenPromotesAndNeverTouchesVault() = runBlocking {
        val events = mutableListOf<String>()
        val transport = FakeTransport(LiveResult.Ok(candidate)) { events += "login" }
        val verifier = FakeVerifier(confirmed) { events += "verify" }
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
            verifier = verifier,
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.SessionOnly),
            nowEpochSeconds = { now },
        )
        var promotedSession: MemberSession? = null
        val outcome = orchestrator.attemptSignIn("member", "pw", 7L, isCurrent = { it == 7L }) { session, _ ->
            events += "promote"
            promotedSession = session
            true
        }
        assertEquals(NativeAuthOutcome.Verified(candidate, NativeAuthPersistence.NotPersisted), outcome)
        assertEquals(listOf("login", "verify", "promote"), events)
        assertEquals(candidate, promotedSession)
        assertEquals(0, vault.readCalls)
        assertEquals(0, vault.saveCalls)
        assertEquals(0, vault.clearCalls)
    }

    @Test
    fun persistentWithoutOptInPromotesInMemoryAndNeverTouchesVault() = runBlocking {
        val events = mutableListOf<String>()
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)) { events += "login" },
            verifier = FakeVerifier(confirmed) { events += "verify" },
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        val outcome = orchestrator.attemptSignIn("member", "pw", 3L, isCurrent = { true }) { _, _ ->
            events += "promote"
            true
        }
        assertEquals(NativeAuthOutcome.Verified(candidate, NativeAuthPersistence.OptedOut), outcome)
        assertEquals(listOf("login", "verify", "promote"), events)
        assertEquals(0, vault.readCalls)
        assertEquals(0, vault.saveCalls)
        assertEquals(0, vault.clearCalls)
    }

    @Test
    fun failedPersistenceKeepsSessionInMemoryButReportsFailure() = runBlocking {
        val vault = FakeVault().apply {
            saveOutcome = VaultWriteOutcome.Failed(VaultFailureReason.StorageInaccessible)
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = FakeVerifier(confirmed),
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "pw",
            3L,
            persistOptIn = true,
            isCurrent = { true },
        ) { _, _ ->
            promoted = true
            true
        }
        assertTrue(promoted)
        val expected = NativeAuthOutcome.Verified(
            candidate,
            NativeAuthPersistence.Failed(VaultFailureReason.StorageInaccessible, pendingClearResolved = false),
        )
        assertEquals(expected, outcome)
        val persistence = (outcome as NativeAuthOutcome.Verified).persistence
        assertFalse(persistence is NativeAuthPersistence.Saved)
        assertEquals(
            null,
            credentialPresenceAfterSave(
                MemberVaultSaveResult.Failed(VaultFailureReason.StorageInaccessible, pendingClearResolved = false),
            ),
        )
    }

    @Test
    fun unconfirmedIdentityNeverPromotesOrSaves() = runBlocking {
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = FakeVerifier(IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.ListResponseOnly)),
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "pw",
            3L,
            persistOptIn = true,
            isCurrent = { true },
        ) { _, _ ->
            promoted = true
            true
        }
        assertTrue(outcome is NativeAuthOutcome.Unconfirmed)
        assertFalse(promoted)
        assertEquals(0, vault.saveCalls)
        assertEquals(0, vault.readCalls)
    }

    @Test
    fun mismatchedConfirmedIdentityIsRejectedWithoutPromotionOrSave() = runBlocking {
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = FakeVerifier(IdentityConfirmationOutcome.Confirmed(99L, "approved-ref")),
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "pw",
            3L,
            persistOptIn = true,
            isCurrent = { true },
        ) { _, _ ->
            promoted = true
            true
        }
        assertTrue(outcome is NativeAuthOutcome.Rejected)
        assertFalse(promoted)
        assertEquals(0, vault.saveCalls)
    }

    @Test
    fun staleGenerationDuringVerificationCannotPromoteOrSave() = runBlocking {
        var current = true
        val vault = FakeVault()
        val verifier = FakeVerifier(confirmed) { current = false }
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = verifier,
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "pw",
            3L,
            persistOptIn = true,
            isCurrent = { current },
        ) { _, _ ->
            promoted = true
            true
        }
        assertEquals(NativeAuthOutcome.Stale, outcome)
        assertFalse(promoted)
        assertEquals(0, vault.saveCalls)
    }

    @Test
    fun expiredOrMissingExpiryCandidateNeverVerifiesPromotesOrSaves() = runBlocking {
        listOf(
            candidate.copy(expiresAtEpochSeconds = now),
            candidate.copy(expiresAtEpochSeconds = 0L),
            candidate.copy(expiresAtEpochSeconds = -1L),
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
                "pw",
                3L,
                persistOptIn = true,
                isCurrent = { true },
            ) { _, _ ->
                promoted = true
                true
            }
            assertTrue(outcome is NativeAuthOutcome.Failure)
            assertEquals(0, verifier.calls)
            assertFalse(promoted)
            assertEquals(0, vault.saveCalls)
        }
    }

    @Test
    fun challengeDoesNotPromoteOrSave() = runBlocking {
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.ChallengeRequired("https://literotica.com/", "verify")),
            verifier = FakeVerifier(confirmed),
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        var promoted = false
        val outcome = orchestrator.attemptSignIn(
            "member",
            "pw",
            3L,
            persistOptIn = true,
            isCurrent = { true },
        ) { _, _ ->
            promoted = true
            true
        }
        assertTrue(outcome is NativeAuthOutcome.Challenge)
        assertFalse(promoted)
        assertEquals(0, vault.saveCalls)
    }

    @Test
    fun cancellationDuringVerificationPropagatesWithoutPromotionOrSave() = runBlocking {
        val vault = FakeVault()
        val verifier = object : NativeIdentityVerifier {
            override suspend fun verify(candidate: MemberSession, generation: Long): IdentityConfirmationOutcome {
                throw CancellationException("cancelled")
            }
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = verifier,
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        var promoted = false
        var cancelled = false
        try {
            orchestrator.attemptSignIn(
                "member",
                "pw",
                3L,
                persistOptIn = true,
                isCurrent = { true },
            ) { _, _ ->
                promoted = true
                true
            }
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
        assertFalse(promoted)
        assertEquals(0, vault.saveCalls)
    }

    @Test
    fun promoteCallbackRejectingGenerationIsStale() = runBlocking {
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(LiveResult.Ok(candidate)),
            verifier = FakeVerifier(confirmed),
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        val outcome = orchestrator.attemptSignIn(
            "member",
            "pw",
            3L,
            persistOptIn = true,
            isCurrent = { true },
        ) { _, _ -> false }
        assertEquals(NativeAuthOutcome.Stale, outcome)
        assertEquals(0, vault.saveCalls)
    }
}
