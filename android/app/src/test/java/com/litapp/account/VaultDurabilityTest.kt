package com.litapp.account

import com.litapp.core.MemberSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultDurabilityTest {
    @Test
    fun backendWithoutPendingCleanupSupportDefaultsFalse() {
        val legacy = object : MemberVaultBackend {
            override fun read(): VaultReadOutcome = VaultReadOutcome.Absent
            override fun save(session: MemberSession): VaultWriteOutcome = VaultWriteOutcome.Saved
            override fun clearDurably(): VaultClearOutcome = VaultClearOutcome.Cleared
        }
        assertFalse(legacy.hasPendingCleanup())
    }

    @Test
    fun orderingDecisionAndClearGuardRejectStaleSignedOutAndCrossAccountTokens() {
        // Stale generation is skipped; matching generations proceed.
        assertEquals(
            VaultOrderingDecision.Skip,
            orderingDecision(VaultOperationToken(1L), currentGeneration = 2L),
        )
        assertEquals(
            VaultOrderingDecision.Proceed,
            orderingDecision(VaultOperationToken(2L), currentGeneration = 2L),
        )
        assertEquals(
            VaultOrderingDecision.Skip,
            orderingDecision(VaultOperationToken(1L), currentGeneration = 3L),
        )
        assertEquals(
            VaultOrderingDecision.Proceed,
            orderingDecision(VaultOperationToken(3L), currentGeneration = 3L),
        )

        // Logout advances generation and marks the session signed out.
        val fromA = VaultOperationToken(accountGeneration = 1L)
        assertEquals(VaultOrderingDecision.Proceed, orderingDecision(fromA, currentGeneration = 1L))
        assertEquals(
            VaultOrderingDecision.Skip,
            orderingDecision(fromA, currentGeneration = 2L, signedOut = true),
        )
        assertEquals(
            VaultOrderingDecision.Skip,
            orderingDecision(fromA, currentGeneration = 1L, signedOut = true),
        )

        // Logout bumps to 2 and B login bumps to 3; A's delayed save must not overwrite B.
        val fromB = VaultOperationToken(accountGeneration = 3L)
        assertEquals(VaultOrderingDecision.Skip, orderingDecision(fromA, currentGeneration = 3L))
        assertEquals(VaultOrderingDecision.Proceed, orderingDecision(fromB, currentGeneration = 3L))

        // An old clear cannot erase a newer login.
        val oldClear = VaultOperationToken(accountGeneration = 2L)
        assertFalse(shouldClearVault(oldClear.accountGeneration, currentGeneration = 3L))
        assertTrue(shouldClearVault(3L, currentGeneration = 3L))
        assertEquals(
            VaultOrderingDecision.Skip,
            orderingDecision(oldClear, currentGeneration = 3L),
        )
    }
}
