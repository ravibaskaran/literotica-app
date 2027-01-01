package com.litapp.account

import com.litapp.core.FreshAuthAttemptToken
import com.litapp.core.FreshAuthTransportResult
import com.litapp.core.MemberReadAcceptance
import com.litapp.core.MemberSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host-only audit checks for the saved-login lifecycle. Synthetic clocks, sessions and
 * transports only: no Android runtime, network or real credentials.
 */
class SavedLoginLifecycleAuditTest {
    private val now = 1_000L
    private val session = MemberSession("jwt-42", 42L, "fixture-reader", now + 600)

    private fun persistentPolicy(): MemberLoginPolicy = memberLoginGate(
        identityContractAvailability(),
        verifierInstalled = APPROVED_IDENTITY_VERIFIER_INSTALLED,
        restartProofApproved = APPROVED_RESTART_PROOF_INSTALLED,
    )

    private class AcceptInReadTransport(
        private val onRead: () -> Unit,
    ) : NativeAuthTransport {
        var readCalls = 0

        override suspend fun exchangeFresh(
            username: String,
            password: String,
            generation: Long,
            attempt: FreshAuthAttemptToken,
        ): FreshAuthTransportResult = error("recheck must not exchange fresh credentials")

        override suspend fun verifyMemberRead(jwt: String): MemberReadAcceptance {
            readCalls += 1
            onRead()
            return MemberReadAcceptance.Accepted(0)
        }
    }

    @Test
    fun expiryCopyCoversExpiredAndMissingExpiryWithoutClaimingASavedLogin() {
        val saved = savedLoginExplanation(SavedLoginDiagnosis.LocallyExpired)
        val sessionOnly = savedLoginExplanation(SavedLoginDiagnosis.LocallyExpired, sessionOnly = true)
        assertNotNull(saved)
        assertNotNull(sessionOnly)
        listOf(saved!!, sessionOnly!!).forEach { copy ->
            assertTrue(copy.contains("expired"))
            assertTrue(copy.contains("no valid expiry"))
            assertTrue(copy.contains("Sign in again"))
            assertTrue(copy.contains("local Library"))
            assertFalse(copy.contains("saved login", ignoreCase = true))
            assertFalse(copy.contains("saved session", ignoreCase = true))
            assertFalse(copy.contains("revoked", ignoreCase = true))
        }
    }

    @Test
    fun sessionOnlyRejectionNeverClaimsASavedLogin() {
        val sessionOnly = savedLoginExplanation(SavedLoginDiagnosis.ServerRejected, sessionOnly = true)
        val saved = savedLoginExplanation(SavedLoginDiagnosis.ServerRejected)
        assertNotNull(sessionOnly)
        assertNotNull(saved)
        assertFalse(sessionOnly!!.contains("saved login", ignoreCase = true))
        assertFalse(sessionOnly.contains("revoked", ignoreCase = true))
        assertTrue(saved!!.contains("saved login", ignoreCase = true))
    }

    @Test
    fun failedClearOfAnAbsentCredentialDoesNotInventASavedLogin() {
        val failed = VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible)
        assertEquals(
            MemberCredentialPresence.Absent,
            credentialPresenceAfterClearAttempt(failed, MemberCredentialPresence.Absent),
        )
        assertEquals(
            MemberCredentialPresence.Absent,
            credentialPresenceAfterClearAttempt(null, MemberCredentialPresence.Absent),
        )
        // A real saved credential still stays visible when its clear fails.
        assertEquals(
            MemberCredentialPresence.Present,
            credentialPresenceAfterClearAttempt(failed, MemberCredentialPresence.Present),
        )
        assertEquals(
            AccountScreenSurface.SignInForm,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.Absent,
                canShowCredentialForm = true,
            ),
        )
    }

    @Test
    fun logoutDuringAuthorizedRecheckReturnsStaleAndNeverRepublishes() = runBlocking {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        assertTrue(coordinator.beginVerification(generation))
        val transport = AcceptInReadTransport {
            coordinator.resetLocal(MemberSessionStatus.SignedOut)
        }
        val orchestrator = NativeAuthOrchestrator(
            transport = transport,
            gate = { persistentPolicy() },
            nowEpochSeconds = { now },
        )
        assertEquals(
            NativeMemberRecheckOutcome.Stale,
            orchestrator.recheckHeldSession(
                session = session,
                generation = generation,
                origin = MemberVerificationOrigin.ForegroundRetry,
                isCurrent = coordinator::isCurrent,
            ),
        )
        assertEquals(1, transport.readCalls)
        assertNull(coordinator.current)
        assertFalse(coordinator.canRequestData())
    }
}
