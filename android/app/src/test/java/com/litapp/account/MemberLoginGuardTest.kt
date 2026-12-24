package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberLoginGuardTest {
    private val approved = IdentityContractAvailability.Approved("approved-ref")
    private val unavailable = IdentityContractAvailability.Unavailable()

    @Test
    fun productionDefaultsRemainUnavailable() {
        assertFalse(APPROVED_IDENTITY_VERIFIER_INSTALLED)
        assertFalse(APPROVED_RESTART_PROOF_INSTALLED)
        assertTrue(identityContractAvailability() is IdentityContractAvailability.Unavailable)
        val gate = memberLoginGate(
            identityContractAvailability(),
            APPROVED_IDENTITY_VERIFIER_INSTALLED,
            APPROVED_RESTART_PROOF_INSTALLED,
        )
        assertEquals(NativeAuthMode.Unavailable, gate.mode)
        assertFalse(gate.canShowCredentialForm)
        assertFalse(gate.canCallLoginNetwork)
        assertFalse(gate.canSaveToken)
        assertFalse(gate.canRestoreToVerified)
        assertFalse(gate.persistenceOptInRequired)
        assertFalse(
            memberSignInAllowed(
                identityContractAvailability(),
                APPROVED_IDENTITY_VERIFIER_INSTALLED,
                APPROVED_RESTART_PROOF_INSTALLED,
            ),
        )
        assertFalse(
            memberTokenSaveAllowed(
                identityContractAvailability(),
                APPROVED_IDENTITY_VERIFIER_INSTALLED,
                APPROVED_RESTART_PROOF_INSTALLED,
            ),
        )
    }

    @Test
    fun defaultProductionGateBlocksAllStagesAndKeepsGuest() {
        val gate = memberLoginGate(unavailable)
        assertEquals(NativeAuthMode.Unavailable, gate.mode)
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
        assertEquals(NativeAuthMode.Unavailable, gate.mode)
        assertFalse(gate.canShowCredentialForm)
        assertFalse(gate.canCallLoginNetwork)
        assertFalse(gate.canSaveToken)
        assertFalse(gate.canRestoreToVerified)
        assertTrue(gate.explanation.contains("no usable verifier is installed"))
    }

    @Test
    fun installedVerifierAloneWithoutApprovedContractStillBlocksEveryStage() {
        val gate = memberLoginGate(unavailable, verifierInstalled = true)
        assertEquals(NativeAuthMode.Unavailable, gate.mode)
        assertFalse(gate.canShowCredentialForm)
        assertFalse(gate.canCallLoginNetwork)
        assertFalse(gate.canSaveToken)
        assertFalse(gate.canRestoreToVerified)
    }

    @Test
    fun approvedContractAndVerifierWithoutRestartProofIsSessionOnly() {
        val gate = memberLoginGate(approved, verifierInstalled = true)
        assertEquals(NativeAuthMode.SessionOnly, gate.mode)
        assertTrue(gate.canShowCredentialForm)
        assertTrue(gate.canCallLoginNetwork)
        assertFalse(gate.canSaveToken)
        assertFalse(gate.canRestoreToVerified)
        assertFalse(gate.persistenceOptInRequired)
        assertTrue(gate.preservesGuestAccess)
        assertTrue(gate.explanation.contains("session-only"))
        assertTrue(gate.explanation.contains("No persistence"))
        assertTrue(gate.explanation.contains("not saved"))
    }

    @Test
    fun restartProofAloneWithoutContractAndVerifierStaysUnavailable() {
        val gate = memberLoginGate(unavailable, verifierInstalled = false, restartProofApproved = true)
        assertEquals(NativeAuthMode.Unavailable, gate.mode)
        assertFalse(gate.canShowCredentialForm)
        assertFalse(gate.canCallLoginNetwork)
        assertFalse(gate.canSaveToken)
        assertFalse(gate.canRestoreToVerified)
    }

    @Test
    fun persistentRequiresApprovedContractVerifierAndRestartProof() {
        val gate = memberLoginGate(approved, verifierInstalled = true, restartProofApproved = true)
        assertEquals(NativeAuthMode.Persistent, gate.mode)
        assertTrue(gate.canShowCredentialForm)
        assertTrue(gate.canCallLoginNetwork)
        assertTrue(gate.canSaveToken)
        assertTrue(gate.canRestoreToVerified)
        assertTrue(gate.persistenceOptInRequired)
        assertTrue(gate.preservesGuestAccess)
        assertTrue(gate.explanation.contains("restart proof"))
        assertTrue(gate.explanation.contains("explicit opt-in"))
        assertTrue(gate.explanation.contains("Without opt-in nothing is saved"))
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
            val gate = memberLoginGate(contract, verifierInstalled = true, restartProofApproved = true)
            assertEquals(NativeAuthMode.Unavailable, gate.mode)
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
            memberLoginGate(approved, verifierInstalled = true, restartProofApproved = true),
        ).forEach { gate ->
            val text = "${gate.headline} ${gate.explanation}".lowercase()
            forbidden.forEach { phrase -> assertFalse("Unexpected promise: $phrase", text.contains(phrase)) }
        }
    }

    @Test
    fun tokenSaveGuardDeniesUnavailableAndSessionOnly() {
        assertFalse(memberTokenSaveAllowed(unavailable))
        assertFalse(memberTokenSaveAllowed(approved))
        assertFalse(memberTokenSaveAllowed(null))
        assertFalse(memberTokenSaveAllowed(unavailable, verifierInstalled = true))
        assertFalse(memberTokenSaveAllowed(approved, verifierInstalled = true))
        assertFalse(memberTokenSaveAllowed(approved, verifierInstalled = true, restartProofApproved = false))
        assertFalse(memberTokenSaveAllowed(unavailable, verifierInstalled = true, restartProofApproved = true))
        assertTrue(memberTokenSaveAllowed(approved, verifierInstalled = true, restartProofApproved = true))
    }

    @Test
    fun signInGuardRequiresApprovedContractAndInstalledVerifierOnly() {
        assertFalse(memberSignInAllowed(unavailable))
        assertFalse(memberSignInAllowed(approved))
        assertFalse(memberSignInAllowed(approved, verifierInstalled = false))
        assertFalse(memberSignInAllowed(unavailable, verifierInstalled = true))
        assertTrue(memberSignInAllowed(approved, verifierInstalled = true))
        assertTrue(memberSignInAllowed(approved, verifierInstalled = true, restartProofApproved = true))
    }

    @Test
    fun supportedGateDoesNotAssertIdentityOrColdRestore() {
        val sessionOnly = memberLoginGate(approved, verifierInstalled = true)
        assertFalse(sessionOnly.canRestoreToVerified)
        assertEquals("Native sign-in available", sessionOnly.headline)
        assertTrue(sessionOnly.explanation.contains("verifier result"))
        assertFalse(sessionOnly.headline == "Session confirmed")
    }
}
