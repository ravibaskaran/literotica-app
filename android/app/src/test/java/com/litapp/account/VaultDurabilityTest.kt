package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultDurabilityTest {
    @Test
    fun staleGenerationSaveIsSkipped() {
        assertTrue(shouldWriteVault(operationGeneration = 2L, currentGeneration = 2L))
        assertFalse(shouldWriteVault(operationGeneration = 1L, currentGeneration = 2L))
        assertEquals(
            VaultOrderingDecision.Skip,
            orderingDecision(VaultOperationToken(1L), currentGeneration = 3L),
        )
        assertEquals(
            VaultOrderingDecision.Proceed,
            orderingDecision(VaultOperationToken(3L), currentGeneration = 3L),
        )
    }

    @Test
    fun logoutThenDelayedSaveIsSkipped() {
        val fromA = VaultOperationToken(accountGeneration = 1L)
        assertEquals(VaultOrderingDecision.Proceed, orderingDecision(fromA, currentGeneration = 1L))
        // Logout advances generation and marks the session signed out.
        assertEquals(
            VaultOrderingDecision.Skip,
            orderingDecision(fromA, currentGeneration = 2L, signedOut = true),
        )
        assertEquals(
            VaultOrderingDecision.Skip,
            orderingDecision(fromA, currentGeneration = 1L, signedOut = true),
        )
    }

    @Test
    fun aSaveThenLogoutThenBLoginOnlyAllowsCurrentOwner() {
        val fromA = VaultOperationToken(accountGeneration = 1L)
        val fromB = VaultOperationToken(accountGeneration = 3L)
        assertTrue(shouldWriteVault(fromA.accountGeneration, currentGeneration = 1L))
        // Logout bumps to 2 and B login bumps to 3; A's delayed save must not overwrite B.
        assertFalse(shouldWriteVault(fromA.accountGeneration, currentGeneration = 3L))
        assertTrue(shouldWriteVault(fromB.accountGeneration, currentGeneration = 3L))
    }

    @Test
    fun oldClearCannotEraseNewLogin() {
        val oldClear = VaultOperationToken(accountGeneration = 2L)
        assertFalse(shouldClearVault(oldClear.accountGeneration, currentGeneration = 3L))
        assertTrue(shouldClearVault(3L, currentGeneration = 3L))
        assertEquals(
            VaultOrderingDecision.Skip,
            orderingDecision(oldClear, currentGeneration = 3L),
        )
    }
}
