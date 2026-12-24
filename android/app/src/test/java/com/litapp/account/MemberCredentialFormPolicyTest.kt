package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberCredentialFormPolicyTest {
    @Test
    fun formStartsMaskedWithoutRetainedCredentials() {
        val form = CredentialFormState()
        assertEquals("", form.username)
        assertEquals("", form.password)
        assertTrue(form.obscurePassword)
    }

    @Test
    fun submitClearsPasswordAndReturnsToMasked() {
        val form = CredentialFormState("reader", "secret", obscurePassword = false)
        val after = form.afterPasswordSubmit()
        assertEquals("reader", after.username)
        assertEquals("", after.password)
        assertTrue(after.obscurePassword)
    }

    @Test
    fun cancelAndFailureClearOrMaskSensitiveState() {
        val revealed = CredentialFormState("reader", "secret", obscurePassword = false)
        assertTrue(revealed.afterCancel().obscurePassword)
        assertEquals("", revealed.afterCancel().password)
        assertTrue(revealed.afterSubmitFailure().obscurePassword)
        assertTrue(revealed.togglePasswordVisibility().obscurePassword)
        assertFalse(revealed.togglePasswordVisibility().togglePasswordVisibility().obscurePassword)
    }

    @Test
    fun toStringNeverRendersThePassword() {
        val form = CredentialFormState("reader", "secret-value", obscurePassword = true)
        assertFalse(form.toString().contains("secret-value"))
        assertTrue(form.toString().contains("password=<redacted>"))
    }

    @Test
    fun passwordKeyboardRemainsSensitiveWhileRevealed() {
        assertTrue(passwordKeyboardIsSensitive(obscure = true))
        assertTrue(passwordKeyboardIsSensitive(obscure = false))
    }
}
