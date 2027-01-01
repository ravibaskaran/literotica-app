package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberLoginGuardTest {
    private val approved = IdentityContractAvailability.Approved("approved-ref")
    private val unavailable = IdentityContractAvailability.Unavailable()

    @Test
    fun productionDefaultsArePersistentWithExplicitOptInAndApprovedRestore() {
        assertTrue(APPROVED_IDENTITY_VERIFIER_INSTALLED)
        assertTrue(APPROVED_RESTART_PROOF_INSTALLED)
        val contract = identityContractAvailability()
        assertTrue(contract is IdentityContractAvailability.Approved)
        assertEquals(IdentityConfirmationMethod.FreshSessionMemberRead, contract.method)
        val gate = memberLoginGate(
            contract,
            APPROVED_IDENTITY_VERIFIER_INSTALLED,
            APPROVED_RESTART_PROOF_INSTALLED,
        )
        assertEquals(NativeAuthMode.Persistent, gate.mode)
        assertTrue(gate.canShowCredentialForm)
        assertTrue(gate.canCallLoginNetwork)
        assertTrue(gate.canSaveToken)
        assertTrue(gate.canRestoreToVerified)
        assertTrue(gate.persistenceOptInRequired)
        assertTrue(
            memberSignInAllowed(
                contract,
                APPROVED_IDENTITY_VERIFIER_INSTALLED,
                APPROVED_RESTART_PROOF_INSTALLED,
            ),
        )
        assertTrue(
            memberTokenSaveAllowed(
                contract,
                APPROVED_IDENTITY_VERIFIER_INSTALLED,
                APPROVED_RESTART_PROOF_INSTALLED,
            ),
        )
        assertTrue(shouldOfferRememberOption(gate.mode, gate.persistenceOptInRequired))
    }

    @Test
    fun unavailableGatesBlockAllStagesAndKeepGuest() {
        val gate = memberLoginGate(unavailable)
        assertEquals(NativeAuthMode.Unavailable, gate.mode)
        assertFalse(gate.canShowCredentialForm)
        assertFalse(gate.canCallLoginNetwork)
        assertFalse(gate.canSaveToken)
        assertFalse(gate.canRestoreToVerified)
        assertEquals(memberStatusLabel(MemberSessionStatus.IdentityLocked), gate.headline)
        assertTrue(gate.explanation.contains("isn't available"))
        assertTrue(gate.preservesGuestAccess)

        val approvedWithoutVerifier = memberLoginGate(approved)
        assertEquals(NativeAuthMode.Unavailable, approvedWithoutVerifier.mode)
        assertFalse(approvedWithoutVerifier.canShowCredentialForm)
        assertFalse(approvedWithoutVerifier.canCallLoginNetwork)
        assertFalse(approvedWithoutVerifier.canSaveToken)
        assertFalse(approvedWithoutVerifier.canRestoreToVerified)
        assertTrue(approvedWithoutVerifier.explanation.contains("isn't available"))

        val verifierAlone = memberLoginGate(unavailable, verifierInstalled = true)
        assertEquals(NativeAuthMode.Unavailable, verifierAlone.mode)
        assertFalse(verifierAlone.canShowCredentialForm)
        assertFalse(verifierAlone.canCallLoginNetwork)
        assertFalse(verifierAlone.canSaveToken)
        assertFalse(verifierAlone.canRestoreToVerified)

        val restartProofAlone = memberLoginGate(unavailable, verifierInstalled = false, restartProofApproved = true)
        assertEquals(NativeAuthMode.Unavailable, restartProofAlone.mode)
        assertFalse(restartProofAlone.canShowCredentialForm)
        assertFalse(restartProofAlone.canCallLoginNetwork)
        assertFalse(restartProofAlone.canSaveToken)
        assertFalse(restartProofAlone.canRestoreToVerified)
    }

    @Test
    fun approvedContractAndVerifierWithoutRestartProofIsSessionOnly() {
        val sessionOnly = memberLoginGate(approved, verifierInstalled = true)
        assertEquals(NativeAuthMode.SessionOnly, sessionOnly.mode)
        assertTrue(sessionOnly.canShowCredentialForm)
        assertTrue(sessionOnly.canCallLoginNetwork)
        assertFalse(sessionOnly.canSaveToken)
        assertFalse(sessionOnly.canRestoreToVerified)
        assertFalse(sessionOnly.persistenceOptInRequired)
        assertTrue(sessionOnly.preservesGuestAccess)
        assertTrue(sessionOnly.explanation.contains("app session"))
        assertEquals("Native sign-in available", sessionOnly.headline)
        assertFalse(sessionOnly.headline == "Session confirmed")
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
        assertTrue(gate.explanation.contains("keep this login on this device while the session is valid"))
        assertTrue(gate.explanation.contains("password manager"))
    }

    @Test
    fun unavailableGateShowsBrowserControlPanelAndClearSavedLogin() {
        val gate = memberLoginGate(unavailable)
        assertTrue(gate.showClearSavedLogin)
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
    fun tokenSaveAndSignInGuardsRequireApprovedContractAndInstalledVerifier() {
        assertFalse(memberTokenSaveAllowed(unavailable))
        assertFalse(memberTokenSaveAllowed(approved))
        assertFalse(memberTokenSaveAllowed(null))
        assertFalse(memberTokenSaveAllowed(unavailable, verifierInstalled = true))
        assertFalse(memberTokenSaveAllowed(approved, verifierInstalled = true))
        assertFalse(memberTokenSaveAllowed(approved, verifierInstalled = true, restartProofApproved = false))
        assertFalse(memberTokenSaveAllowed(unavailable, verifierInstalled = true, restartProofApproved = true))
        assertTrue(memberTokenSaveAllowed(approved, verifierInstalled = true, restartProofApproved = true))

        assertFalse(memberSignInAllowed(unavailable))
        assertFalse(memberSignInAllowed(approved))
        assertFalse(memberSignInAllowed(approved, verifierInstalled = false))
        assertFalse(memberSignInAllowed(unavailable, verifierInstalled = true))
        assertTrue(memberSignInAllowed(approved, verifierInstalled = true))
        assertTrue(memberSignInAllowed(approved, verifierInstalled = true, restartProofApproved = true))
    }
}
