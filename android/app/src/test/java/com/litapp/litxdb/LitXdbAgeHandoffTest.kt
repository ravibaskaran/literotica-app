package com.litapp.litxdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class RecordingMechanism(
    override val mode: LitXdbAgeHandoffMode,
    results: List<LitXdbAgeHandoffResult> = emptyList(),
) : LitXdbAgeHandoffMechanism {
    private val queued = ArrayDeque(results)

    var calls = 0
        private set

    fun enqueue(result: LitXdbAgeHandoffResult) {
        queued.addLast(result)
    }

    override fun conveyOnlyAffirmative(): LitXdbAgeHandoffResult {
        calls += 1
        return if (queued.isEmpty()) LitXdbAgeHandoffResult.Conveyed else queued.removeFirst()
    }
}

private class ThrowingMechanism(
    override val mode: LitXdbAgeHandoffMode,
) : LitXdbAgeHandoffMechanism {
    var calls = 0
        private set

    override fun conveyOnlyAffirmative(): LitXdbAgeHandoffResult {
        calls += 1
        error("transport failed")
    }
}

private fun allowedController(
    mechanism: LitXdbAgeHandoffMechanism,
    scopeKey: String? = "guest-local-a",
): LitxdbAgeHandoffController = LitxdbAgeHandoffController(
    initialMechanism = mechanism,
    networkPolicyApproved = true,
    providerEnabled = true,
    scopeKey = scopeKey,
)

class LitXdbAgeHandoffTest {
    @Test
    fun productionDefaultsKeepControllerFailClosedWhilePolicyApproved() {
        assertTrue(LITXDB_LIVE_NETWORK_POLICY_APPROVED)
        assertEquals(LitXdbAgeHandoffMode.Unsupported, UnsupportedLitxdbAgeHandoff.mode)
        assertEquals(
            LitXdbAgeHandoffResult.Unsupported,
            UnsupportedLitxdbAgeHandoff.conveyOnlyAffirmative(),
        )

        val defaultAvailability = litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.CONFIRMED,
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
        ) as LitxdbProviderAvailability.Disabled
        assertEquals(LitxdbDisabledReason.ProviderDisabled, defaultAvailability.reason)
        assertEquals("LitXDB is currently unavailable.", defaultAvailability.message)

        val networkDefault = litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.CONFIRMED,
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            networkPolicyApproved = false,
            providerEnabled = true,
        ) as LitxdbProviderAvailability.Disabled
        assertEquals(LitxdbDisabledReason.NetworkPolicyUnconfirmed, networkDefault.reason)
        assertEquals(
            "LitXDB is disabled until its network policy is approved.",
            networkDefault.message,
        )

        val unsupported = litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.CONFIRMED,
            mode = LitXdbAgeHandoffMode.Unsupported,
            networkPolicyApproved = true,
            providerEnabled = true,
        ) as LitxdbProviderAvailability.Disabled
        assertEquals(LitxdbDisabledReason.AgeHandoffUnsupported, unsupported.reason)
        assertEquals(
            "LitXDB isn't available because LitApp can't share your 18+ confirmation with it in a supported way yet.",
            unsupported.message,
        )

        val controller = LitxdbAgeHandoffController(scopeKey = "guest-local-a")
        val outcome = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertFalse(outcome.active)
        assertFalse(outcome.conveyed)
        assertFalse(outcome.pending)
        assertFalse(outcome.retryAvailable)
        assertNull(outcome.result)
        assertEquals(LitxdbDisabledReason.ProviderDisabled, outcome.disabledReason)
        assertEquals("LitXDB is currently unavailable.", outcome.message)
        assertFalse(controller.isActive)
        assertFalse(controller.isConveyed)
        assertFalse(controller.retryAvailable)
    }

    @Test
    fun approvedLocalOnlyProductionWiringIsAvailableWithoutClaimingTransmission() {
        val availability = litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.CONFIRMED,
            mode = LocalOnlyLitxdbAgeHandoff.mode,
            networkPolicyApproved = true,
            providerEnabled = true,
        )
        assertEquals(LitxdbProviderAvailability.Available, availability)

        val controller = LitxdbAgeHandoffController(
            initialMechanism = LocalOnlyLitxdbAgeHandoff,
            networkPolicyApproved = true,
            providerEnabled = true,
            scopeKey = "guest-local-a",
        )
        val outcome = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertTrue(outcome.active)
        assertFalse(outcome.conveyed)
        assertFalse(outcome.pending)
        assertFalse(outcome.retryAvailable)
        assertEquals(LitXdbAgeHandoffResult.LocalOnly, outcome.result)
        val action = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertTrue(action.canProceed)
        assertFalse(action.outcome.conveyed)
    }

    @Test
    fun availabilityGateOrderAndMessagesAreAccurate() {
        val providerFirst = litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.MISSING,
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            networkPolicyApproved = false,
            providerEnabled = false,
            languageSupported = false,
        ) as LitxdbProviderAvailability.Disabled
        assertEquals(LitxdbDisabledReason.ProviderDisabled, providerFirst.reason)
        assertEquals("LitXDB is currently unavailable.", providerFirst.message)

        val termsMissing = litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.MISSING,
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            networkPolicyApproved = true,
            providerEnabled = true,
        ) as LitxdbProviderAvailability.Disabled
        assertEquals(LitxdbDisabledReason.TermsRequired, termsMissing.reason)
        assertEquals("Confirm you're 18 or older to use LitXDB.", termsMissing.message)

        listOf(LitXdbTermsStatus.DECLINED, LitXdbTermsStatus.INVALID).forEach { status ->
            val disabled = litxdbProviderAvailability(
                termsStatus = status,
                mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
                networkPolicyApproved = true,
                providerEnabled = true,
            ) as LitxdbProviderAvailability.Disabled
            assertEquals(LitxdbDisabledReason.TermsRequired, disabled.reason)
            assertEquals("Confirm you're 18 or older to use LitXDB.", disabled.message)
        }

        val reconfirm = litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.NEEDS_RECONFIRMATION,
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            networkPolicyApproved = true,
            providerEnabled = true,
        ) as LitxdbProviderAvailability.Disabled
        assertEquals(LitxdbDisabledReason.TermsRequired, reconfirm.reason)
        assertEquals(
            "Review and confirm the updated 18+ notice to use LitXDB.",
            reconfirm.message,
        )

        val language = litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.CONFIRMED,
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            networkPolicyApproved = true,
            providerEnabled = true,
            languageSupported = false,
        ) as LitxdbProviderAvailability.Disabled
        assertEquals(LitxdbDisabledReason.UnsupportedLanguage, language.reason)
        assertEquals("LitXDB doesn't support the selected language.", language.message)

        val unsupported = litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.CONFIRMED,
            mode = LitXdbAgeHandoffMode.Unsupported,
            networkPolicyApproved = false,
            providerEnabled = true,
        ) as LitxdbProviderAvailability.Disabled
        assertEquals(LitxdbDisabledReason.AgeHandoffUnsupported, unsupported.reason)
        assertEquals(
            "LitXDB isn't available because LitApp can't share your 18+ confirmation with it in a supported way yet.",
            unsupported.message,
        )

        val network = litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.CONFIRMED,
            mode = LitXdbAgeHandoffMode.LocalOnly,
            networkPolicyApproved = false,
            providerEnabled = true,
        ) as LitxdbProviderAvailability.Disabled
        assertEquals(LitxdbDisabledReason.NetworkPolicyUnconfirmed, network.reason)
        assertEquals(
            "LitXDB is disabled until its network policy is approved.",
            network.message,
        )

        assertEquals(
            LitxdbProviderAvailability.Available,
            litxdbProviderAvailability(
                termsStatus = LitXdbTermsStatus.CONFIRMED,
                mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
                networkPolicyApproved = true,
                providerEnabled = true,
            ),
        )
    }

    @Test
    fun explicitAgeOnlySelectionCallsMechanismExactlyOnce() {
        val mechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val controller = allowedController(mechanism)
        assertEquals(0, mechanism.calls)

        val first = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertTrue(first.active)
        assertTrue(first.conveyed)
        assertFalse(first.pending)
        assertEquals(1L, first.generation)
        assertEquals(LitXdbAgeHandoffMode.AgeOnlyRequest, first.mode)
        assertEquals(LitXdbAgeHandoffMode.AgeOnlyRequest, controller.lastMechanismMode)
        assertEquals(LitXdbAgeHandoffResult.Conveyed, first.result)
        assertNull(first.message)
        assertFalse(first.retryAvailable)
        assertNull(first.disabledReason)
        assertTrue(controller.isActive)
        assertTrue(controller.isConveyed)
        assertFalse(controller.isPending)
        assertEquals(1L, controller.currentGeneration)

        val repeated = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertEquals(first, repeated)
        assertEquals(1L, controller.currentGeneration)

        val decision = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertTrue(decision.canProceed)
        assertTrue(decision.outcome.conveyed)
        assertEquals(1, mechanism.calls)

        controller.deactivate()
        assertEquals(1, mechanism.calls)
        assertFalse(controller.isActive)
        assertFalse(controller.isConveyed)
        assertFalse(controller.isPending)
        assertFalse(controller.retryAvailable)
        assertEquals(2L, controller.currentGeneration)
    }

    @Test
    fun beginPlanCanBeCancelledBeforeExecutionWithoutTransmission() {
        val mechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val controller = allowedController(mechanism)

        val plan = controller.beginExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertEquals(1L, plan.generation)
        assertTrue(plan.shouldConvey)
        assertEquals(LitXdbAgeHandoffMode.AgeOnlyRequest, plan.mode)
        assertEquals(1L, controller.currentGeneration)
        assertTrue(controller.isActive)
        assertTrue(controller.isPending)

        val repeatedPlan = controller.beginExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertFalse(repeatedPlan.shouldConvey)
        assertEquals(plan.generation, repeatedPlan.generation)

        controller.deactivate()
        val stale = controller.executeHandoff(plan)
        assertEquals(0, mechanism.calls)
        assertFalse(controller.isActive)
        assertFalse(controller.isConveyed)
        assertFalse(stale.active)
        assertFalse(stale.conveyed)
        assertEquals(LitXdbAgeHandoffResult.Cancelled, stale.result)
        assertEquals(2L, stale.generation)

        val staleRepeated = controller.executeHandoff(repeatedPlan)
        assertEquals(0, mechanism.calls)
        assertEquals(stale, staleRepeated)

        val freshPlan = controller.beginExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertTrue(freshPlan.shouldConvey)
        assertEquals(3L, freshPlan.generation)
        val conveyed = controller.executeHandoff(freshPlan)
        assertEquals(1, mechanism.calls)
        assertTrue(conveyed.active)
        assertTrue(conveyed.conveyed)
        assertEquals(3L, controller.currentGeneration)

        val oldAfterNew = controller.executeHandoff(plan)
        assertEquals(1, mechanism.calls)
        assertTrue(oldAfterNew.conveyed)
        assertEquals(3L, oldAfterNew.generation)
    }

    @Test
    fun deferredFirstRequestWaitsForFirstDeliberateActionAndNeverDuplicates() {
        val mechanism = RecordingMechanism(LitXdbAgeHandoffMode.DeferredFirstRequest)
        val controller = allowedController(mechanism)

        val activated = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertTrue(activated.active)
        assertFalse(activated.conveyed)
        assertTrue(activated.pending)
        assertNull(activated.result)
        assertEquals(1L, activated.generation)

        val repeated = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertEquals(activated, repeated)

        val firstAction = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertTrue(firstAction.canProceed)
        assertTrue(firstAction.outcome.active)
        assertTrue(firstAction.outcome.conveyed)
        assertFalse(firstAction.outcome.pending)
        assertEquals(LitXdbAgeHandoffResult.Conveyed, firstAction.outcome.result)

        val repeatAction = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertTrue(repeatAction.canProceed)
        assertEquals(firstAction.outcome, repeatAction.outcome)
    }

    @Test
    fun localOnlyActivatesWithoutTransmissionOrFalseReceipt() {
        assertEquals(LitXdbAgeHandoffMode.LocalOnly, LocalOnlyLitxdbAgeHandoff.mode)
        assertEquals(
            LitXdbAgeHandoffResult.LocalOnly,
            LocalOnlyLitxdbAgeHandoff.conveyOnlyAffirmative(),
        )
        val mechanism = RecordingMechanism(LitXdbAgeHandoffMode.LocalOnly)
        val controller = allowedController(mechanism)

        val outcome = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertTrue(outcome.active)
        assertFalse(outcome.conveyed)
        assertFalse(outcome.pending)
        assertEquals(LitXdbAgeHandoffResult.LocalOnly, outcome.result)
        assertNull(outcome.message)
        assertFalse(controller.isConveyed)

        val repeated = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertEquals(outcome, repeated)

        val decision = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertTrue(decision.canProceed)
        assertTrue(decision.outcome.active)
        assertFalse(decision.outcome.conveyed)
    }

    @Test
    fun unsupportedModeBlocksWithZeroCalls() {
        val mechanism = RecordingMechanism(LitXdbAgeHandoffMode.Unsupported)
        val controller = allowedController(mechanism)

        val outcome = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertFalse(outcome.active)
        assertFalse(outcome.conveyed)
        assertFalse(outcome.pending)
        assertFalse(outcome.retryAvailable)
        assertNull(outcome.result)
        assertEquals(LitxdbDisabledReason.AgeHandoffUnsupported, outcome.disabledReason)
        assertEquals(
            "LitXDB isn't available because LitApp can't share your 18+ confirmation with it in a supported way yet.",
            outcome.message,
        )
        assertEquals(0L, controller.currentGeneration)

        val decision = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertFalse(decision.canProceed)
        assertFalse(decision.outcome.active)
    }

    @Test
    fun providerTermsNetworkAndLanguageGatesBlockWithZeroCalls() {
        val providerDisabledMechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val providerDisabled = LitxdbAgeHandoffController(
            initialMechanism = providerDisabledMechanism,
            networkPolicyApproved = true,
            providerEnabled = false,
        )
        val providerOutcome = providerDisabled.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, providerDisabledMechanism.calls)
        assertFalse(providerOutcome.active)
        assertEquals(LitxdbDisabledReason.ProviderDisabled, providerOutcome.disabledReason)
        assertEquals("LitXDB is currently unavailable.", providerOutcome.message)

        val networkMechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val networkController = LitxdbAgeHandoffController(
            initialMechanism = networkMechanism,
            networkPolicyApproved = false,
            providerEnabled = true,
        )
        val networkOutcome = networkController.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, networkMechanism.calls)
        assertFalse(networkOutcome.active)
        assertEquals(LitxdbDisabledReason.NetworkPolicyUnconfirmed, networkOutcome.disabledReason)
        assertEquals(
            "LitXDB is disabled until its network policy is approved.",
            networkOutcome.message,
        )

        val termsMechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val termsController = allowedController(termsMechanism)
        val blockedStatuses = listOf(
            LitXdbTermsStatus.MISSING,
            LitXdbTermsStatus.DECLINED,
            LitXdbTermsStatus.NEEDS_RECONFIRMATION,
            LitXdbTermsStatus.INVALID,
        )
        blockedStatuses.forEach { status ->
            val outcome = termsController.activateFromExplicitSelection(status)
            assertEquals(0, termsMechanism.calls)
            assertFalse(outcome.active)
            assertFalse(outcome.conveyed)
            assertFalse(outcome.pending)
            assertEquals(LitxdbDisabledReason.TermsRequired, outcome.disabledReason)
            assertEquals(
                if (status == LitXdbTermsStatus.NEEDS_RECONFIRMATION) {
                    "Review and confirm the updated 18+ notice to use LitXDB."
                } else {
                    "Confirm you're 18 or older to use LitXDB."
                },
                outcome.message,
            )
        }

        val languageMechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val languageController = allowedController(languageMechanism)
        val languageOutcome = languageController.activateFromExplicitSelection(
            termsStatus = LitXdbTermsStatus.CONFIRMED,
            languageSupported = false,
        )
        assertEquals(0, languageMechanism.calls)
        assertFalse(languageOutcome.active)
        assertEquals(LitxdbDisabledReason.UnsupportedLanguage, languageOutcome.disabledReason)
        assertEquals("LitXDB doesn't support the selected language.", languageOutcome.message)
    }

    @Test
    fun termsAcceptanceDeclineRestoreAndRotationNeverTransmit() {
        val mechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val controller = allowedController(mechanism)

        val accepted = LitXdbTermsPolicy.accept()
        val encoded = LitXdbTermsPolicy.encode(accepted)
        assertEquals(LitXdbTermsStatus.CONFIRMED, LitXdbTermsPolicy.status(encoded))
        assertTrue(
            litxdbProviderAvailability(
                termsStatus = LitXdbTermsStatus.CONFIRMED,
                mode = mechanism.mode,
                networkPolicyApproved = true,
                providerEnabled = true,
            ) is LitxdbProviderAvailability.Available
        )
        assertEquals(0, mechanism.calls)
        assertFalse(controller.isActive)

        val declined = LitXdbTermsPolicy.encode(LitXdbTermsPolicy.withdraw())
        assertEquals(LitXdbTermsStatus.DECLINED, LitXdbTermsPolicy.status(declined))
        val declinedOutcome = controller.activateFromExplicitSelection(LitXdbTermsStatus.DECLINED)
        assertEquals(0, mechanism.calls)
        assertFalse(declinedOutcome.active)
        assertEquals(LitxdbDisabledReason.TermsRequired, declinedOutcome.disabledReason)

        repeat(3) {
            val restored = controller.restore(LitXdbTermsStatus.CONFIRMED)
            assertFalse(restored.active)
            assertFalse(restored.conveyed)
            assertFalse(restored.pending)
            assertNull(restored.result)
        }
        assertEquals(0, mechanism.calls)

        val selected = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertTrue(selected.conveyed)
        assertEquals(1, mechanism.calls)

        controller.withdraw()
        val afterWithdrawal = controller.activateFromExplicitSelection(LitXdbTermsStatus.DECLINED)
        assertEquals(1, mechanism.calls)
        assertFalse(afterWithdrawal.active)
        assertFalse(controller.isActive)
        assertFalse(controller.isConveyed)
        assertEquals(LitxdbDisabledReason.TermsRequired, afterWithdrawal.disabledReason)
    }

    @Test
    fun retryableFailureRequiresExplicitRetryWithExactlyOneAdditionalCall() {
        val mechanism = RecordingMechanism(
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            results = listOf(LitXdbAgeHandoffResult.Failed(true, "Network unavailable")),
        )
        val controller = allowedController(mechanism)

        val failed = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertFalse(failed.active)
        assertFalse(failed.conveyed)
        assertFalse(failed.pending)
        assertTrue(failed.retryAvailable)
        assertEquals(
            LitXdbAgeHandoffResult.Failed(true, "Network unavailable"),
            failed.result,
        )
        assertEquals("Network unavailable", failed.message)
        assertEquals(1L, failed.generation)
        assertTrue(controller.retryAvailable)
        assertEquals("Network unavailable", controller.lastMessage)

        val repeatedActivate = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertEquals(failed, repeatedActivate)

        val firstAction = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertFalse(firstAction.canProceed)
        assertEquals(failed, firstAction.outcome)

        mechanism.enqueue(LitXdbAgeHandoffResult.Conveyed)
        val retried = controller.retry(LitXdbTermsStatus.CONFIRMED)
        assertEquals(2, mechanism.calls)
        assertTrue(retried.active)
        assertTrue(retried.conveyed)
        assertFalse(retried.pending)
        assertFalse(retried.retryAvailable)
        assertEquals(LitXdbAgeHandoffResult.Conveyed, retried.result)
        assertEquals(2L, retried.generation)
        assertFalse(controller.retryAvailable)
        assertNull(controller.lastMessage)

        val repeatedRetry = controller.retry(LitXdbTermsStatus.CONFIRMED)
        assertEquals(2, mechanism.calls)
        assertEquals(retried, repeatedRetry)
    }

    @Test
    fun nonRetryableFailureCannotRetryAndWithdrawnRetryIsBlocked() {
        val permanentMechanism = RecordingMechanism(
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            results = listOf(LitXdbAgeHandoffResult.Failed(false, "Provider rejected handoff")),
        )
        val permanentController = allowedController(permanentMechanism)
        val failed = permanentController.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, permanentMechanism.calls)
        assertFalse(failed.retryAvailable)
        assertFalse(permanentController.retryAvailable)

        val retry = permanentController.retry(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, permanentMechanism.calls)
        assertEquals(failed, retry)
        assertFalse(retry.retryAvailable)

        val withdrawnMechanism = RecordingMechanism(
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            results = listOf(LitXdbAgeHandoffResult.Failed(true, "Temporary")),
        )
        val withdrawnController = allowedController(withdrawnMechanism)
        val firstFailure = withdrawnController.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, withdrawnMechanism.calls)
        assertTrue(firstFailure.retryAvailable)

        val blocked = withdrawnController.retry(LitXdbTermsStatus.DECLINED)
        assertEquals(1, withdrawnMechanism.calls)
        assertFalse(blocked.active)
        assertFalse(blocked.retryAvailable)
        assertEquals(LitxdbDisabledReason.TermsRequired, blocked.disabledReason)
        assertEquals(2L, blocked.generation)
    }

    @Test
    fun mechanismExceptionBecomesExplicitRetryableFailure() {
        val mechanism = ThrowingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val controller = allowedController(mechanism)

        val outcome = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertFalse(outcome.active)
        assertTrue(outcome.retryAvailable)
        assertTrue(outcome.result is LitXdbAgeHandoffResult.Failed)
        assertEquals(
            "Couldn't share your 18+ confirmation with LitXDB. Try again.",
            outcome.message,
        )

        val noAutoRetry = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertEquals(outcome, noAutoRetry)
    }

    @Test
    fun deferredFirstRequestFailureNeedsExplicitRetryThenRepeatsNoDuplicate() {
        val mechanism = RecordingMechanism(
            mode = LitXdbAgeHandoffMode.DeferredFirstRequest,
            results = listOf(
                LitXdbAgeHandoffResult.Failed(true, "Offline"),
                LitXdbAgeHandoffResult.Conveyed,
            ),
        )
        val controller = allowedController(mechanism)
        controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)

        val first = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertFalse(first.canProceed)
        assertTrue(first.outcome.retryAvailable)
        assertFalse(first.outcome.active)

        val repeated = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertFalse(repeated.canProceed)
        assertEquals(first.outcome, repeated.outcome)

        val retried = controller.retry(LitXdbTermsStatus.CONFIRMED)
        assertEquals(2, mechanism.calls)
        assertTrue(retried.active)
        assertTrue(retried.conveyed)
        assertFalse(retried.retryAvailable)

        val afterRetry = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(2, mechanism.calls)
        assertTrue(afterRetry.canProceed)
        assertTrue(afterRetry.outcome.conveyed)
    }

    @Test
    fun deactivateWithdrawAndUserChangeIgnoreStaleCompletion() {
        val invalidators = listOf<(LitxdbAgeHandoffController) -> Unit>(
            { it.deactivate() },
            { it.withdraw() },
            { it.onUserChanged() },
        )
        val invalidatorNames = listOf("deactivate", "withdraw", "user change")
        invalidatorNames.forEachIndexed { index, name ->
            val invalidate = invalidators[index]
            val mechanism = RecordingMechanism(
                mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
                results = listOf(LitXdbAgeHandoffResult.Deferred),
            )
            val controller = allowedController(mechanism)
            val pending = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
            assertEquals(name, 1, mechanism.calls)
            assertTrue(name, pending.active)
            assertTrue(name, pending.pending)
            assertFalse(name, pending.conveyed)
            assertEquals(name, LitXdbAgeHandoffResult.Deferred, pending.result)
            assertEquals(name, 1L, pending.generation)

            invalidate(controller)
            assertEquals(name, 2L, controller.currentGeneration)
            assertFalse(name, controller.isActive)
            assertFalse(name, controller.isConveyed)
            assertFalse(name, controller.isPending)
            assertFalse(name, controller.retryAvailable)

            val stale = controller.completeHandoff(1L, LitXdbAgeHandoffResult.Conveyed)
            assertEquals(name, 1, mechanism.calls)
            assertFalse(name, stale.active)
            assertFalse(name, stale.conveyed)
            assertEquals(name, 2L, stale.generation)
            assertEquals(name, LitXdbAgeHandoffResult.Cancelled, stale.result)

            val currentGenerationIgnored = controller.completeHandoff(
                2L,
                LitXdbAgeHandoffResult.Conveyed,
            )
            assertEquals(name, 1, mechanism.calls)
            assertEquals(name, stale, currentGenerationIgnored)
        }
    }

    @Test
    fun lateCompletionAppliesOnlyToCurrentPendingGeneration() {
        val mechanism = RecordingMechanism(
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            results = listOf(LitXdbAgeHandoffResult.Deferred),
        )
        val controller = allowedController(mechanism)
        val pending = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertTrue(pending.pending)
        assertEquals(1, mechanism.calls)

        val repeatedActivate = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertTrue(repeatedActivate.pending)

        val blockedAction = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertFalse(blockedAction.canProceed)
        assertTrue(blockedAction.outcome.pending)

        val completed = controller.completeHandoff(1L, LitXdbAgeHandoffResult.Conveyed)
        assertEquals(1, mechanism.calls)
        assertTrue(completed.active)
        assertTrue(completed.conveyed)
        assertFalse(completed.pending)
        assertEquals(LitXdbAgeHandoffResult.Conveyed, completed.result)

        val duplicate = controller.completeHandoff(
            1L,
            LitXdbAgeHandoffResult.Failed(true, "late"),
        )
        assertEquals(1, mechanism.calls)
        assertTrue(duplicate.conveyed)
        assertFalse(duplicate.retryAvailable)
    }

    @Test
    fun deferredCompletionFailureAllowsExplicitRetry() {
        val mechanism = RecordingMechanism(
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            results = listOf(
                LitXdbAgeHandoffResult.Deferred,
                LitXdbAgeHandoffResult.Conveyed,
            ),
        )
        val controller = allowedController(mechanism)
        controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)

        val failed = controller.completeHandoff(1L, LitXdbAgeHandoffResult.Failed(true, "Timed out"))
        assertEquals(1, mechanism.calls)
        assertFalse(failed.active)
        assertTrue(failed.retryAvailable)
        assertEquals("Timed out", failed.message)

        val retried = controller.retry(LitXdbTermsStatus.CONFIRMED)
        assertEquals(2, mechanism.calls)
        assertTrue(retried.conveyed)
        assertEquals(2L, retried.generation)
    }

    @Test
    fun restoreWaitsForFirstDeliberateActionForEachMode() {
        val ageMechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val ageController = allowedController(ageMechanism)
        val restoreOne = ageController.restore(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, ageMechanism.calls)
        assertFalse(restoreOne.active)
        assertFalse(restoreOne.conveyed)
        assertFalse(restoreOne.pending)
        assertNull(restoreOne.result)
        assertEquals(1L, restoreOne.generation)

        val restoreTwo = ageController.restore(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, ageMechanism.calls)
        assertFalse(restoreTwo.active)
        assertEquals(2L, restoreTwo.generation)

        val ageAction = ageController.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, ageMechanism.calls)
        assertTrue(ageAction.canProceed)
        assertTrue(ageAction.outcome.conveyed)
        val ageRepeat = ageController.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, ageMechanism.calls)
        assertTrue(ageRepeat.canProceed)

        val deferredMechanism = RecordingMechanism(LitXdbAgeHandoffMode.DeferredFirstRequest)
        val deferredController = allowedController(deferredMechanism)
        val deferredRestore = deferredController.restore(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, deferredMechanism.calls)
        assertFalse(deferredRestore.active)
        assertEquals(1L, deferredRestore.generation)
        val deferredAction = deferredController.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, deferredMechanism.calls)
        assertTrue(deferredAction.canProceed)
        assertTrue(deferredAction.outcome.conveyed)
        val deferredRepeat = deferredController.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, deferredMechanism.calls)
        assertTrue(deferredRepeat.canProceed)

        val localMechanism = RecordingMechanism(LitXdbAgeHandoffMode.LocalOnly)
        val localController = allowedController(localMechanism)
        val localRestore = localController.restore(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, localMechanism.calls)
        assertFalse(localRestore.active)
        val localAction = localController.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, localMechanism.calls)
        assertTrue(localAction.canProceed)
        assertTrue(localAction.outcome.active)
        assertEquals(LitXdbAgeHandoffResult.LocalOnly, localAction.outcome.result)
    }

    @Test
    fun freshOrDeactivatedControllerNeverTransmitsWithoutDeliberateSelection() {
        val mechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val controller = allowedController(mechanism)

        val freshAction = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertFalse(freshAction.canProceed)
        assertFalse(freshAction.outcome.active)
        assertFalse(controller.isActive)

        val selected = controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertTrue(selected.conveyed)
        assertEquals(1, mechanism.calls)

        controller.deactivate()
        val afterSwitch = controller.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertFalse(afterSwitch.canProceed)
        assertFalse(controller.isActive)
    }

    @Test
    fun restoreWithUnmetGatesStaysInactiveAndBlocksFirstAction() {
        val mechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val networkController = LitxdbAgeHandoffController(
            initialMechanism = mechanism,
            networkPolicyApproved = false,
            providerEnabled = true,
        )
        val restored = networkController.restore(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertFalse(restored.active)
        assertEquals(LitxdbDisabledReason.NetworkPolicyUnconfirmed, restored.disabledReason)

        val action = networkController.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertFalse(action.canProceed)
        assertFalse(action.outcome.active)
        assertEquals(LitxdbDisabledReason.NetworkPolicyUnconfirmed, action.outcome.disabledReason)

        val termsController = allowedController(mechanism)
        val missingRestore = termsController.restore(LitXdbTermsStatus.MISSING)
        assertEquals(0, mechanism.calls)
        assertFalse(missingRestore.active)
        assertEquals(LitxdbDisabledReason.TermsRequired, missingRestore.disabledReason)

        val afterMissing = termsController.prepareFirstDeliberateAction(LitXdbTermsStatus.CONFIRMED)
        assertEquals(0, mechanism.calls)
        assertFalse(afterMissing.canProceed)
        assertFalse(afterMissing.outcome.active)
    }

    @Test
    fun restoreCancelsPendingWorkAndIgnoresLateCompletion() {
        val mechanism = RecordingMechanism(
            mode = LitXdbAgeHandoffMode.AgeOnlyRequest,
            results = listOf(LitXdbAgeHandoffResult.Deferred),
        )
        val controller = allowedController(mechanism)
        controller.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        val oldGeneration = controller.currentGeneration
        assertTrue(controller.isPending)

        val restored = controller.restore(LitXdbTermsStatus.CONFIRMED)
        assertEquals(1, mechanism.calls)
        assertFalse(restored.active)
        assertFalse(restored.pending)
        assertEquals(oldGeneration + 1, restored.generation)

        val late = controller.completeHandoff(oldGeneration, LitXdbAgeHandoffResult.Conveyed)
        assertEquals(1, mechanism.calls)
        assertFalse(late.active)
        assertFalse(late.conveyed)
        assertFalse(controller.isConveyed)
    }

    @Test
    fun userChangeOnlyClearsThatControllerScope() {
        val firstMechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val secondMechanism = RecordingMechanism(LitXdbAgeHandoffMode.AgeOnlyRequest)
        val first = allowedController(firstMechanism, scopeKey = "guest-local-a")
        val second = allowedController(secondMechanism, scopeKey = "guest-local-b")
        assertEquals("guest-local-a", first.scopeKey)
        assertEquals("guest-local-b", second.scopeKey)

        assertTrue(first.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED).conveyed)
        assertTrue(second.activateFromExplicitSelection(LitXdbTermsStatus.CONFIRMED).conveyed)
        assertEquals(1, firstMechanism.calls)
        assertEquals(1, secondMechanism.calls)

        val oldFirstGeneration = first.currentGeneration
        first.onUserChanged()
        assertEquals(1, firstMechanism.calls)
        assertFalse(first.isActive)
        assertFalse(first.isConveyed)
        assertFalse(first.isPending)
        assertEquals(oldFirstGeneration + 1, first.currentGeneration)
        assertEquals(
            LitXdbAgeHandoffResult.Cancelled,
            first.completeHandoff(oldFirstGeneration, LitXdbAgeHandoffResult.Conveyed).result,
        )

        assertTrue(second.isActive)
        assertTrue(second.isConveyed)
        assertEquals(1, secondMechanism.calls)
    }

    @Test
    fun mechanismContractCannotCarryPayloadOrQuery() {
        val methods = LitXdbAgeHandoffMechanism::class.java.declaredMethods
        assertTrue(methods.any { it.name == "conveyOnlyAffirmative" })
        methods.forEach { method ->
            assertEquals("method ${method.name} must take no arguments", 0, method.parameterCount)
            val lowerName = method.name.lowercase()
            listOf(
                "query",
                "search",
                "filter",
                "history",
                "cookie",
                "credential",
                "token",
                "identity",
                "dob",
            ).forEach { forbidden ->
                assertFalse(
                    "method ${method.name} must not be $forbidden",
                    lowerName.contains(forbidden),
                )
            }
        }
        assertEquals(LitXdbAgeHandoffMode.DeferredFirstRequest, DeferredLitxdbAgeHandoff.mode)
        assertEquals(
            LitXdbAgeHandoffResult.Deferred,
            DeferredLitxdbAgeHandoff.conveyOnlyAffirmative(),
        )
    }
}
