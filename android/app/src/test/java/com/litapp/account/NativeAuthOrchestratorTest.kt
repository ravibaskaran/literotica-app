package com.litapp.account

import com.litapp.core.DEFAULT_AUTH_ORIGIN
import com.litapp.core.FreshAuthAttemptToken
import com.litapp.core.FreshAuthTransportResult
import com.litapp.core.FreshIssuanceProof
import com.litapp.core.MemberReadAcceptance
import com.litapp.core.MemberReadIssue
import com.litapp.core.MemberSession
import com.litapp.core.issueFreshProof
import com.litapp.core.newFreshAuthAttemptToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * H-02 v2 production orchestration coverage: exercises the real NativeAuthOrchestrator
 * used by AppState, including gate, fresh proof binding, member read acceptance, stale
 * generations, persistence decisions, foreground recheck and SessionOnly vault isolation.
 */
class NativeAuthOrchestratorTest {
    private val now = 1_000L
    private val candidate = MemberSession("candidate-jwt", 42L, "member", now + 600)

    private fun issued(
        token: FreshAuthAttemptToken,
        session: MemberSession = candidate,
        username: String = "member",
        password: String = "pw",
        origin: String = DEFAULT_AUTH_ORIGIN,
    ): FreshAuthTransportResult = FreshAuthTransportResult.Issued(
        session = session,
        proof = token.issueFreshProof(session, origin, username, password),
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

    private class FakeVault : MemberVaultBackend {
        var readCalls = 0
        var saveCalls = 0
        var clearCalls = 0
        var saveOutcome: VaultWriteOutcome = VaultWriteOutcome.Saved
        var pendingCleanup = false
        var record: MemberSession? = null
        var onSave: (() -> Unit)? = null

        override fun read(): VaultReadOutcome {
            readCalls += 1
            return record?.let { VaultReadOutcome.Restored(it) } ?: VaultReadOutcome.Absent
        }

        override fun save(session: MemberSession): VaultWriteOutcome {
            saveCalls += 1
            onSave?.invoke()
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

    @Test
    fun sessionOnlyVerifiesThenPromotesAndNeverTouchesVault() = runBlocking {
        val events = mutableListOf<String>()
        val transport = FakeTransport(
            fresh = { _, _, token -> events += "login"; issued(token) },
            read = { events += "read"; MemberReadAcceptance.Accepted(0) },
        )
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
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
        assertVerified(outcome, candidate, NativeAuthPersistence.NotPersisted)
        assertEquals(listOf("login", "read", "promote"), events)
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
            transport = FakeTransport(
                fresh = { _, _, token -> events += "login"; issued(token) },
                read = { events += "read"; MemberReadAcceptance.Accepted(0) },
            ),
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        val outcome = orchestrator.attemptSignIn("member", "pw", 3L, isCurrent = { true }) { _, _ ->
            events += "promote"
            true
        }
        assertVerified(outcome, candidate, NativeAuthPersistence.OptedOut)
        assertEquals(listOf("login", "read", "promote"), events)
        assertEquals(0, vault.readCalls)
        assertEquals(0, vault.saveCalls)
        assertEquals(0, vault.clearCalls)
    }

    @Test
    fun failedPersistenceKeepsSessionInMemoryButReportsFailure() = runBlocking {
        val events = mutableListOf<String>()
        val vault = FakeVault().apply {
            saveOutcome = VaultWriteOutcome.Failed(VaultFailureReason.StorageInaccessible)
            onSave = { events += "save" }
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(fresh = { _, _, token -> issued(token) }),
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
            events += "promote"
            promoted = true
            true
        }
        assertTrue(promoted)
        assertEquals(listOf("promote", "save"), events)
        assertVerified(
            outcome,
            candidate,
            NativeAuthPersistence.Failed(VaultFailureReason.StorageInaccessible, pendingClearResolved = false),
        )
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
    fun optedInSessionMustPassPromotionAuthorizationBeforeVaultSave() = runBlocking {
        val events = mutableListOf<String>()
        val vault = FakeVault().apply { onSave = { events += "save" } }
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(fresh = { _, _, token -> issued(token) }),
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )

        val outcome = orchestrator.attemptSignIn(
            "member",
            "pw",
            4L,
            persistOptIn = true,
            isCurrent = { true },
        ) { session, _ ->
            events += "promote:${vault.record == null}"
            true
        }

        assertVerified(outcome, candidate, NativeAuthPersistence.Saved(pendingClearResolved = false))
        assertEquals(listOf("promote:true", "save"), events)
        assertEquals(candidate, vault.record)
    }

    @Test
    fun persistenceExceptionReturnsExplicitSessionOnlyFallbackAfterPromotionAuthorization() = runBlocking<Unit> {
        val events = mutableListOf<String>()
        val vault = FakeVault().apply {
            onSave = {
                events += "save"
                throw IllegalStateException("storage unavailable")
            }
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(fresh = { _, _, token -> issued(token) }),
            vaultOwner = MemberVaultOwner(vault),
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )

        val outcome = orchestrator.attemptSignIn(
            "member",
            "pw",
            5L,
            persistOptIn = true,
            isCurrent = { true },
        ) { _, _ ->
            events += "authorize"
            true
        }

        assertEquals(listOf("authorize", "save"), events)
        assertVerified(
            outcome,
            candidate,
            NativeAuthPersistence.Failed(VaultFailureReason.Unknown, pendingClearResolved = false),
        )
    }

    @Test
    fun unconfirmedMemberReadNeverPromotesOrSaves() = runBlocking {
        val vault = FakeVault()
        val transport = FakeTransport(
            fresh = { _, _, token -> issued(token) },
            read = { MemberReadAcceptance.Rejected(MemberReadIssue.GuestFallback, "guest") },
        )
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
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
        assertEquals(
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.MalformedReturnedIdentity),
            (outcome as NativeAuthOutcome.Unconfirmed).decision.outcome,
        )
        assertFalse(promoted)
        assertEquals(0, vault.saveCalls)
        assertEquals(0, vault.readCalls)
        assertEquals(1, transport.readCalls)
    }

    @Test
    fun memberReadUnauthorizedIsRejectedWithoutPromotionOrSave() = runBlocking {
        val vault = FakeVault()
        val orchestrator = NativeAuthOrchestrator(
            transport = FakeTransport(
                fresh = { _, _, token -> issued(token) },
                read = { MemberReadAcceptance.Unauthorized("denied") },
            ),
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
        assertEquals(
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.RevokedCredentials),
            (outcome as NativeAuthOutcome.Rejected).decision.outcome,
        )
        assertFalse(promoted)
        assertEquals(0, vault.saveCalls)
    }

    @Test
    fun candidateCheckRunsBeforeMemberReadAndRejectsBadExpiryOrSubject() = runBlocking {
        listOf(
            candidate.copy(expiresAtEpochSeconds = now),
            candidate.copy(expiresAtEpochSeconds = 0L),
            candidate.copy(expiresAtEpochSeconds = -1L),
            candidate.copy(jwt = ""),
            candidate.copy(jwt = "   "),
            candidate.copy(userId = 0L),
            candidate.copy(userId = -1L),
        ).forEach { bad ->
            val transport = FakeTransport(fresh = { _, _, token -> issued(token, bad) })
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
                "pw",
                3L,
                persistOptIn = true,
                isCurrent = { true },
            ) { _, _ ->
                promoted = true
                true
            }
            assertTrue(outcome is NativeAuthOutcome.Failure)
            assertEquals(0, transport.readCalls)
            assertFalse(promoted)
            assertEquals(0, vault.readCalls)
            assertEquals(0, vault.saveCalls)
            assertEquals(0, vault.clearCalls)
        }
    }

    @Test
    fun freshProofMismatchFailsClosedBeforeMemberRead() = runBlocking {
        val vault = FakeVault()
        suspend fun attemptWith(transport: FakeTransport): Pair<NativeAuthOutcome, Boolean> {
            var promoted = false
            val orchestrator = NativeAuthOrchestrator(
                transport = transport,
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
            ) { _, _ ->
                promoted = true
                true
            }
            return outcome to promoted
        }
        val wrongOriginTransport = FakeTransport(
            fresh = { _, _, token -> issued(token, origin = "https://www.literotica.com") },
        )
        val wrongOrigin = attemptWith(wrongOriginTransport)
        assertTrue(wrongOrigin.first is NativeAuthOutcome.Failure)
        assertFalse(wrongOrigin.second)
        assertEquals(0, wrongOriginTransport.readCalls)
        val wrongCredentialTransport = FakeTransport(
            fresh = { u, _, token -> issued(token, username = u, password = "other") },
        )
        val wrongCredential = attemptWith(wrongCredentialTransport)
        assertTrue(wrongCredential.first is NativeAuthOutcome.Failure)
        assertFalse(wrongCredential.second)
        assertEquals(0, wrongCredentialTransport.readCalls)
        assertEquals(0, vault.readCalls)
        assertEquals(0, vault.saveCalls)
        assertEquals(0, vault.clearCalls)
        val wrongAttemptTransport = FakeTransport(
            fresh = { _, _, _ ->
                val other = newFreshAuthAttemptToken(99L, 3L, DEFAULT_AUTH_ORIGIN, "member", "pw")
                issued(other)
            },
        )
        val wrongAttempt = attemptWith(wrongAttemptTransport)
        assertEquals(NativeAuthOutcome.Stale, wrongAttempt.first)
        assertFalse(wrongAttempt.second)
        assertEquals(0, wrongAttemptTransport.readCalls)
        assertEquals(0, vault.readCalls)
        assertEquals(0, vault.saveCalls)
        assertEquals(0, vault.clearCalls)
    }

    @Test
    fun staleGenerationDuringMemberReadCannotPromoteOrSave() = runBlocking {
        var current = true
        val vault = FakeVault()
        val transport = FakeTransport(
            fresh = { _, _, token -> issued(token) },
            read = {
                current = false
                MemberReadAcceptance.Accepted(0)
            },
        )
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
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
    fun challengeDuringLoginDoesNotReadPromoteOrSave() = runBlocking {
        val vault = FakeVault()
        val transport = FakeTransport(
            fresh = { _, _, _ ->
                FreshAuthTransportResult.ChallengeRequired("https://literotica.com/", "verify")
            },
        )
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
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
        assertEquals(0, transport.readCalls)
        assertFalse(promoted)
        assertEquals(0, vault.saveCalls)
    }

    @Test
    fun challengeDuringMemberReadDoesNotPromoteOrSave() = runBlocking {
        val vault = FakeVault()
        val transport = FakeTransport(
            fresh = { _, _, token -> issued(token) },
            read = { MemberReadAcceptance.Challenge("https://literotica.com/", "verify") },
        )
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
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
    fun memberReadFailuresAreDistinguishedWithoutPromotion() = runBlocking {
        val cases = listOf(
            MemberReadAcceptance.Offline("offline") to
                IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline),
            MemberReadAcceptance.RateLimited("limited") to
                IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.RateLimited),
            MemberReadAcceptance.Unavailable("unavailable") to
                IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.ServiceUnavailable),
            MemberReadAcceptance.Rejected(MemberReadIssue.UnexpectedShape, "shape") to
                IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.MalformedReturnedIdentity),
        )
        cases.forEach { (read, expected) ->
            val vault = FakeVault()
            val orchestrator = NativeAuthOrchestrator(
                transport = FakeTransport(fresh = { _, _, token -> issued(token) }, read = { read }),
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
            assertTrue("Expected Unconfirmed for $read but was $outcome", outcome is NativeAuthOutcome.Unconfirmed)
            assertEquals(expected, (outcome as NativeAuthOutcome.Unconfirmed).decision.outcome)
            assertFalse(promoted)
            assertEquals(0, vault.saveCalls)
        }
    }

    @Test
    fun cancellationDuringMemberReadPropagatesWithoutPromotionOrSave() = runBlocking {
        val vault = FakeVault()
        val transport = FakeTransport(
            fresh = { _, _, token -> issued(token) },
            read = { throw CancellationException("cancelled") },
        )
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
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
            transport = FakeTransport(fresh = { _, _, token -> issued(token) }),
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

    @Test
    fun overlappingAttemptsOnlyCurrentPendingAttemptCanPromote() = runBlocking {
        val firstEntered = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val firstSession = candidate.copy(jwt = "first-jwt", userId = 41L)
        val secondSession = candidate.copy(jwt = "second-jwt", userId = 42L)
        val transport = object : NativeAuthTransport {
            override suspend fun exchangeFresh(
                username: String,
                password: String,
                generation: Long,
                attempt: FreshAuthAttemptToken,
            ): FreshAuthTransportResult {
                if (username == "first") {
                    firstEntered.countDown()
                    releaseFirst.await()
                    return this@NativeAuthOrchestratorTest.issued(
                        attempt,
                        firstSession,
                        username = username,
                        password = password,
                    )
                }
                return this@NativeAuthOrchestratorTest.issued(
                    attempt,
                    secondSession,
                    username = username,
                    password = password,
                )
            }

            override suspend fun verifyMemberRead(jwt: String): MemberReadAcceptance =
                MemberReadAcceptance.Accepted(0)
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
            gate = approved(NativeAuthMode.SessionOnly),
            nowEpochSeconds = { now },
        )
        val first = async(Dispatchers.IO) {
            var promoted = false
            val outcome = orchestrator.attemptSignIn(
                "first",
                "pw",
                5L,
                isCurrent = { true },
            ) { _, _ ->
                promoted = true
                true
            }
            outcome to promoted
        }
        assertTrue(firstEntered.await(5, TimeUnit.SECONDS))
        var secondPromoted = false
        val secondOutcome = orchestrator.attemptSignIn(
            "second",
            "pw",
            5L,
            isCurrent = { true },
        ) { _, _ ->
            secondPromoted = true
            true
        }
        assertVerified(secondOutcome, secondSession, NativeAuthPersistence.NotPersisted)
        assertTrue(secondPromoted)
        releaseFirst.countDown()
        val (firstOutcome, firstPromoted) = first.await()
        assertEquals(NativeAuthOutcome.Stale, firstOutcome)
        assertFalse(firstPromoted)
    }

    @Test
    fun foregroundRetryRechecksHeldSessionViaMemberReadWithoutPassword() = runBlocking {
        val transport = FakeTransport(
            fresh = { _, _, _ -> error("fresh login must not be called") },
            read = { MemberReadAcceptance.Accepted(0) },
        )
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
            gate = approved(NativeAuthMode.SessionOnly),
            nowEpochSeconds = { now },
        )
        val outcome = orchestrator.recheckHeldSession(
            session = candidate,
            generation = 5L,
            origin = MemberVerificationOrigin.ForegroundRetry,
            isCurrent = { it == 5L },
        )
        assertEquals(NativeMemberRecheckOutcome.Verified(candidate), outcome)
        assertEquals(0, transport.exchangeCalls)
        assertEquals(1, transport.readCalls)
    }

    @Test
    fun foregroundRetryMapsReadFailuresWithoutFreshLogin() = runBlocking {
        val unauthorized = NativeAuthOrchestrator(
            transport = FakeTransport(
                fresh = { _, _, _ -> error("fresh login must not be called") },
                read = { MemberReadAcceptance.Unauthorized("denied") },
            ),
            gate = approved(NativeAuthMode.SessionOnly),
            nowEpochSeconds = { now },
        )
        val rejected = unauthorized.recheckHeldSession(
            candidate,
            5L,
            MemberVerificationOrigin.ForegroundRetry,
            isCurrent = { true },
        )
        assertTrue(rejected is NativeMemberRecheckOutcome.Rejected)
        assertEquals(
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.RevokedCredentials),
            (rejected as NativeMemberRecheckOutcome.Rejected).decision.outcome,
        )
        val offline = NativeAuthOrchestrator(
            transport = FakeTransport(
                fresh = { _, _, _ -> error("fresh login must not be called") },
                read = { MemberReadAcceptance.Offline("offline") },
            ),
            gate = approved(NativeAuthMode.SessionOnly),
            nowEpochSeconds = { now },
        )
        val unconfirmed = offline.recheckHeldSession(
            candidate,
            5L,
            MemberVerificationOrigin.ForegroundRetry,
            isCurrent = { true },
        )
        assertTrue(unconfirmed is NativeMemberRecheckOutcome.Unconfirmed)
        assertEquals(
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline),
            (unconfirmed as NativeMemberRecheckOutcome.Unconfirmed).decision.outcome,
        )
    }

    @Test
    fun coldRestoreAndFreshRecheckFailClosedWhenPolicyDoesNotApprove() = runBlocking {
        val unavailableGate: () -> MemberLoginPolicy = {
            memberLoginGate(IdentityContractAvailability.Unavailable(), verifierInstalled = false)
        }
        val persistentWithoutRestore: () -> MemberLoginPolicy = {
            approved(NativeAuthMode.Persistent)().copy(canRestoreToVerified = false)
        }
        val gates = listOf(
            approved(NativeAuthMode.SessionOnly) to IdentityUnconfirmedReason.RestartProofNotApproved,
            persistentWithoutRestore to IdentityUnconfirmedReason.RestartProofNotApproved,
            unavailableGate to IdentityUnconfirmedReason.NoApprovedContract,
        )
        gates.forEach { (gate, expectedReason) ->
            val transport = FakeTransport(
                fresh = { _, _, _ -> error("fresh login must not be called") },
                read = { MemberReadAcceptance.Accepted(0) },
            )
            val orchestrator = NativeAuthOrchestrator(
                transport = transport,
                gate = gate,
                nowEpochSeconds = { now },
            )
            val cold = orchestrator.recheckHeldSession(
                candidate,
                5L,
                MemberVerificationOrigin.ColdRestore,
                isCurrent = { true },
            )
            assertTrue(cold is NativeMemberRecheckOutcome.Unconfirmed)
            assertEquals(
                IdentityConfirmationOutcome.Unconfirmed(expectedReason),
                (cold as NativeMemberRecheckOutcome.Unconfirmed).decision.outcome,
            )
            val fresh = orchestrator.recheckHeldSession(
                candidate,
                5L,
                MemberVerificationOrigin.FreshSignIn,
                isCurrent = { true },
            )
            assertTrue(fresh is NativeMemberRecheckOutcome.Unconfirmed)
            assertEquals(0, transport.exchangeCalls)
            assertEquals(0, transport.readCalls)
        }
    }

    @Test
    fun persistentApprovedColdRestoreRechecksViaMemberReadAndUsesPolicyDecision() = runBlocking {
        val verifiedTransport = FakeTransport(
            fresh = { _, _, _ -> error("fresh login must not be called") },
            read = { MemberReadAcceptance.Accepted(0) },
        )
        val verifiedOrchestrator = NativeAuthOrchestrator(
            transport = verifiedTransport,
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        )
        val verified = verifiedOrchestrator.recheckHeldSession(
            candidate,
            5L,
            MemberVerificationOrigin.ColdRestore,
            isCurrent = { true },
        )
        assertEquals(NativeMemberRecheckOutcome.Verified(candidate), verified)
        assertEquals(0, verifiedTransport.exchangeCalls)
        assertEquals(1, verifiedTransport.readCalls)

        val rejectedTransport = FakeTransport(
            fresh = { _, _, _ -> error("fresh login must not be called") },
            read = { MemberReadAcceptance.Unauthorized("denied") },
        )
        val rejected = NativeAuthOrchestrator(
            transport = rejectedTransport,
            gate = approved(NativeAuthMode.Persistent),
            nowEpochSeconds = { now },
        ).recheckHeldSession(
            candidate,
            5L,
            MemberVerificationOrigin.ColdRestore,
            isCurrent = { true },
        )
        assertTrue(rejected is NativeMemberRecheckOutcome.Rejected)
        assertEquals(
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.RevokedCredentials),
            (rejected as NativeMemberRecheckOutcome.Rejected).decision.outcome,
        )
        assertEquals(0, rejectedTransport.exchangeCalls)
        assertEquals(1, rejectedTransport.readCalls)
    }

    @Test
    fun staleAndExpiredRecheckNeverCallsMemberReadOrPromotes() = runBlocking {
        val transport = FakeTransport(
            fresh = { _, _, _ -> error("fresh login must not be called") },
            read = { MemberReadAcceptance.Accepted(0) },
        )
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
            gate = approved(NativeAuthMode.SessionOnly),
            nowEpochSeconds = { now },
        )
        assertEquals(
            NativeMemberRecheckOutcome.Stale,
            orchestrator.recheckHeldSession(
                candidate,
                5L,
                MemberVerificationOrigin.ForegroundRetry,
                isCurrent = { false },
            ),
        )
        val expired = orchestrator.recheckHeldSession(
            candidate.copy(expiresAtEpochSeconds = now),
            5L,
            MemberVerificationOrigin.ForegroundRetry,
            isCurrent = { true },
        )
        assertTrue(expired is NativeMemberRecheckOutcome.Rejected)
        assertEquals(0, transport.readCalls)
    }
}
