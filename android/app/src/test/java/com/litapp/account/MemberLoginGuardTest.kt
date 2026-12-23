package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberLoginGuardTest {
    private val approved = IdentityContractAvailability.Approved("approved-ref")
    private val unavailable = IdentityContractAvailability.Unavailable()

    @Test
    fun defaultProductionGateBlocksAllStagesAndKeepsGuest() {
        val gate = memberLoginGate(unavailable)
        assertFalse(gate.canShowCredentialForm)
        assertFalse(gate.canCallLoginNetwork)
        assertFalse(gate.canSaveToken)
        assertFalse(gate.canRestoreToVerified)
        assertEquals(memberStatusLabel(MemberSessionStatus.IdentityLocked), gate.headline)
        assertTrue(gate.explanation.contains(NO_APPROVED_IDENTITY_CONTRACT_REASON))
        assertTrue(gate.preservesGuestAccess)
    }

    @Test
    fun approvedContractWithoutInstalledVerifierStillBlocksEveryStage() {
        val gate = memberLoginGate(approved)
        assertFalse(gate.canShowCredentialForm)
        assertFalse(gate.canCallLoginNetwork)
        assertFalse(gate.canSaveToken)
        assertFalse(gate.canRestoreToVerified)
        assertTrue(gate.explanation.contains("no usable verifier is installed"))
    }

    @Test
    fun installedVerifierAloneWithoutApprovedContractStillBlocksEveryStage() {
        val gate = memberLoginGate(unavailable, verifierInstalled = true)
        assertFalse(gate.canShowCredentialForm)
        assertFalse(gate.canCallLoginNetwork)
        assertFalse(gate.canSaveToken)
        assertFalse(gate.canRestoreToVerified)
    }

    @Test
    fun supportedGateEnablesFormNetworkAndSaveOnlyWhenBothArePresent() {
        val gate = memberLoginGate(approved, verifierInstalled = true)
        assertTrue(gate.canShowCredentialForm)
        assertTrue(gate.canCallLoginNetwork)
        assertTrue(gate.canSaveToken)
        assertTrue(gate.preservesGuestAccess)
    }

    @Test
    fun unavailableGateShowsBrowserControlPanelAndClearSavedLogin() {
        val gate = memberLoginGate(unavailable)
        assertTrue(gate.showBrowserControlPanel)
        assertTrue(gate.showClearSavedLogin)
        assertEquals(BrowserDestination.Account.action, gate.browserButtonLabel)
    }

    @Test
    fun nullBlankAndNonApprovedContractsAreTreatedAsUnavailable() {
        val variants = listOf(
            null,
            IdentityContractAvailability.Approved(""),
            IdentityContractAvailability.Approved("   "),
            IdentityContractAvailability.Approved("approved-ref", IdentityConfirmationMethod.LoginResponseOnly),
            IdentityContractAvailability.Approved("approved-ref", IdentityConfirmationMethod.None),
            IdentityContractAvailability.Unavailable(IdentityConfirmationMethod.LoginResponseOnly),
        )
        variants.forEach { contract ->
            val gate = memberLoginGate(contract, verifierInstalled = true)
            assertFalse(gate.canShowCredentialForm)
            assertFalse(gate.canCallLoginNetwork)
            assertFalse(gate.canSaveToken)
            assertFalse(gate.canRestoreToVerified)
            assertTrue(gate.showBrowserControlPanel)
            assertTrue(gate.showClearSavedLogin)
        }
    }

    @Test
    fun unavailableTextNeverPromisesListsOpeningOrAutoSignIn() {
        val forbidden = listOf("lists will open", "will open once", "automatically sign", "auto-sign", "auto sign")
        listOf(
            memberLoginGate(unavailable),
            memberLoginGate(approved),
            memberLoginGate(approved, verifierInstalled = true),
        ).forEach { gate ->
            val text = "${gate.headline} ${gate.explanation}".lowercase()
            forbidden.forEach { phrase -> assertFalse("Unexpected promise: $phrase", text.contains(phrase)) }
        }
    }

    @Test
    fun tokenSaveGuardDeniesUnavailableEvenWhenCalledIndependently() {
        assertFalse(memberTokenSaveAllowed(unavailable))
        assertFalse(memberTokenSaveAllowed(approved))
        assertFalse(memberTokenSaveAllowed(null))
        assertFalse(memberTokenSaveAllowed(unavailable, verifierInstalled = true))
        assertTrue(memberTokenSaveAllowed(approved, verifierInstalled = true))
    }

    @Test
    fun signInGuardRequiresApprovedContractAndInstalledVerifier() {
        assertFalse(memberSignInAllowed(unavailable))
        assertFalse(memberSignInAllowed(approved))
        assertFalse(memberSignInAllowed(approved, verifierInstalled = false))
        assertFalse(memberSignInAllowed(unavailable, verifierInstalled = true))
        assertTrue(memberSignInAllowed(approved, verifierInstalled = true))
    }

    @Test
    fun supportedGateDoesNotAssertIdentityOrColdRestore() {
        val gate = memberLoginGate(approved, verifierInstalled = true)
        assertFalse(gate.canRestoreToVerified)
        assertEquals("Native sign-in available", gate.headline)
        assertTrue(gate.explanation.contains("verifier result"))
        assertFalse(gate.headline == "Session confirmed")
    }
}
