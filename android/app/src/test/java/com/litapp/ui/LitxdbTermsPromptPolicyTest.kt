package com.litapp.ui

import com.litapp.litxdb.LitxdbDisabledReason
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LitxdbTermsPromptPolicyTest {

    @Test
    fun onlyAMissingConfirmationOpensTheTermsPrompt() {
        assertTrue(shouldOpenLitxdbTermsPrompt(LitxdbDisabledReason.TermsRequired))
    }

    @Test
    fun blockersTheConfirmationCannotFixDoNotOpenTheTermsPrompt() {
        listOf(
            LitxdbDisabledReason.AgeHandoffUnsupported,
            LitxdbDisabledReason.NetworkPolicyUnconfirmed,
            LitxdbDisabledReason.ProviderDisabled,
            LitxdbDisabledReason.UnsupportedLanguage,
            null,
        ).forEach { reason ->
            assertFalse("terms prompt opened for $reason", shouldOpenLitxdbTermsPrompt(reason))
        }
    }
}
