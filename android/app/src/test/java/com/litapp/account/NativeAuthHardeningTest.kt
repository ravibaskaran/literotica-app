package com.litapp.account

import com.litapp.core.MemberSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeAuthHardeningTest {
    private val session = MemberSession("synthetic-jwt", 42L, "member", 2_000L)

    @Test
    fun sessionMemoryStoresAndClearsWithoutDiskState() {
        val memory = MemberSessionMemory()
        assertNull(memory.current())
        memory.store(session)
        assertEquals(session, memory.current())
        memory.clear()
        assertNull(memory.current())
    }

    @Test
    fun beginSignInClearsPreviousSessionAndPreservesPendingRoute() {
        val coordinator = MemberSessionCoordinator()
        val first = coordinator.beginSignIn()
        assertTrue(coordinator.acceptVerified(session, first))
        assertTrue(coordinator.canRequestData())
        coordinator.requestRoute(AccountSection.Lists, listId = 4)
        val second = coordinator.beginSignIn()
        assertFalse(coordinator.isCurrent(first))
        assertNull(coordinator.current)
        assertEquals(MemberSessionStatus.SignedOut, coordinator.status)
        assertFalse(coordinator.canRequestData())
        // A safe route chosen while signed out survives for the new sign-in.
        coordinator.requestRoute(AccountSection.Lists, listId = 5)
        assertEquals(5, coordinator.pendingRoute?.listId)
        assertTrue(coordinator.acceptVerified(session.copy(userId = 77L), second))
        assertEquals(5, coordinator.resumedRoute?.listId)
    }

    @Test
    fun sessionOnlyFailureCopyNeverClaimsASavedOrQuarantinedLogin() {
        val policy = memberLoginGate(
            IdentityContractAvailability.Approved(
                contractReference = H02_V2_FRESH_SESSION_CONTRACT_REFERENCE,
                method = IdentityConfirmationMethod.FreshSessionMemberRead,
            ),
            verifierInstalled = true,
        )
        assertEquals(NativeAuthMode.SessionOnly, policy.mode)
        val unconfirmed = decideMemberVerification(
            MemberVerificationOrigin.FreshSignIn,
            IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.MalformedReturnedIdentity),
            policy,
        )
        val rejected = decideMemberVerification(
            MemberVerificationOrigin.FreshSignIn,
            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.AccountMismatch),
            policy,
        )
        val offline = decideMemberVerification(
            MemberVerificationOrigin.FreshSignIn,
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline),
            policy,
        )
        listOf(unconfirmed, rejected, offline).forEach { decision ->
            val text = decision.explanation.orEmpty().lowercase()
            assertFalse(text.contains("saved login"))
            assertFalse(text.contains("saved session"))
            assertFalse(text.contains("quarantin"))
        }
        val recovery = memberRecoveryMessage(MemberSessionStatus.Unavailable, sessionOnly = true).orEmpty().lowercase()
        assertFalse(recovery.contains("saved login"))
        assertFalse(memberRecoveryMessage(MemberSessionStatus.RateLimited, sessionOnly = true).orEmpty().lowercase().contains("saved"))
    }

    private class RollbackVault : MemberVaultBackend {
        var record: MemberSession? = null
        var clearCalls = 0
        var onSave: (() -> Unit)? = null
        override fun read(): VaultReadOutcome = record?.let { VaultReadOutcome.Restored(it) } ?: VaultReadOutcome.Absent
        override fun save(session: MemberSession): VaultWriteOutcome {
            record = session
            onSave?.invoke()
            return VaultWriteOutcome.Saved
        }
        override fun clearDurably(): VaultClearOutcome {
            clearCalls += 1
            record = null
            return VaultClearOutcome.Cleared
        }
    }

    @Test
    fun staleSaveIsRolledBackBeforeItCanBeRestored() = runBlocking {
        val backend = RollbackVault()
        val owner = MemberVaultOwner(backend)
        val token = owner.beginAttempt()
        backend.onSave = {
            // A newer sign-in attempt or invalidation races while the write commits.
            owner.beginAttempt()
        }
        assertEquals(MemberVaultSaveResult.Skipped, owner.save(session, token))
        assertEquals(1, backend.clearCalls)
        assertNull(backend.record)
        val read = owner.read(owner.beginAttempt()) as MemberVaultReadResult.Fresh
        assertEquals(VaultReadOutcome.Absent, read.outcome)
    }
}
