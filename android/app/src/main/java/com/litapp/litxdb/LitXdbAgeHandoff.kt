package com.litapp.litxdb

// Pure LitXDB age handoff policy. No Android imports so JVM tests can verify
// that only the affirmative 18+ status is conveyed, never age, DOB, identity,
// credentials, queries, filters or history. The live public probe on
// 2026-12-31 returned HTTP 200 from /api/search with no age header, cookie or
// parameter, so production uses the local-only gate. The controller defaults
// remain fail-closed unless MainActivity explicitly enables the provider.

const val LITXDB_LIVE_NETWORK_POLICY_APPROVED = true

private const val MESSAGE_PROVIDER_DISABLED = "LitXDB is currently unavailable."
private const val MESSAGE_TERMS_REQUIRED = "Confirm you're 18 or older to use LitXDB."
private const val MESSAGE_TERMS_RECONFIRMATION =
    "Review and confirm the updated 18+ notice to use LitXDB."
private const val MESSAGE_LANGUAGE_UNSUPPORTED = "LitXDB doesn't support the selected language."
private const val MESSAGE_AGE_HANDOFF_UNSUPPORTED =
    "LitXDB isn't available because LitApp can't share your 18+ confirmation with it in a supported way yet."
private const val MESSAGE_NETWORK_POLICY_UNCONFIRMED =
    "LitXDB is disabled until its network policy is approved."
private const val MESSAGE_RETRY_FAILED =
    "Couldn't share your 18+ confirmation with LitXDB. Try again."

enum class LitXdbAgeHandoffMode {
    Unsupported,
    LocalOnly,
    DeferredFirstRequest,
    AgeOnlyRequest,
}

sealed interface LitXdbAgeHandoffResult {
    data object Unsupported : LitXdbAgeHandoffResult
    data object LocalOnly : LitXdbAgeHandoffResult
    data object Conveyed : LitXdbAgeHandoffResult
    data object Deferred : LitXdbAgeHandoffResult
    data class Failed(val retryable: Boolean, val message: String) : LitXdbAgeHandoffResult
    data object Cancelled : LitXdbAgeHandoffResult
}

interface LitXdbAgeHandoffMechanism {
    val mode: LitXdbAgeHandoffMode

    // No arguments by design: the verified mechanism owns its protocol and this
    // API cannot carry a literal age, DOB, identity or query.
    fun conveyOnlyAffirmative(): LitXdbAgeHandoffResult
}

object UnsupportedLitxdbAgeHandoff : LitXdbAgeHandoffMechanism {
    override val mode: LitXdbAgeHandoffMode = LitXdbAgeHandoffMode.Unsupported

    override fun conveyOnlyAffirmative(): LitXdbAgeHandoffResult =
        LitXdbAgeHandoffResult.Unsupported
}

object LocalOnlyLitxdbAgeHandoff : LitXdbAgeHandoffMechanism {
    override val mode: LitXdbAgeHandoffMode = LitXdbAgeHandoffMode.LocalOnly

    override fun conveyOnlyAffirmative(): LitXdbAgeHandoffResult =
        LitXdbAgeHandoffResult.LocalOnly
}

object DeferredLitxdbAgeHandoff : LitXdbAgeHandoffMechanism {
    override val mode: LitXdbAgeHandoffMode = LitXdbAgeHandoffMode.DeferredFirstRequest

    override fun conveyOnlyAffirmative(): LitXdbAgeHandoffResult =
        LitXdbAgeHandoffResult.Deferred
}

enum class LitxdbDisabledReason {
    TermsRequired,
    AgeHandoffUnsupported,
    NetworkPolicyUnconfirmed,
    ProviderDisabled,
    UnsupportedLanguage,
}

sealed interface LitxdbProviderAvailability {
    data object Available : LitxdbProviderAvailability

    data class Disabled(
        val reason: LitxdbDisabledReason,
        val message: String,
    ) : LitxdbProviderAvailability
}

// Gate order is deliberate: withdrawn provider, local terms, language, missing
// verified handoff mechanism, then network policy approval. Every gate fails
// closed and the production defaults disable the provider.
fun litxdbProviderAvailability(
    termsStatus: LitXdbTermsStatus,
    mode: LitXdbAgeHandoffMode,
    networkPolicyApproved: Boolean = LITXDB_LIVE_NETWORK_POLICY_APPROVED,
    providerEnabled: Boolean = false,
    languageSupported: Boolean = true,
): LitxdbProviderAvailability = when {
    !providerEnabled -> LitxdbProviderAvailability.Disabled(
        reason = LitxdbDisabledReason.ProviderDisabled,
        message = MESSAGE_PROVIDER_DISABLED,
    )
    termsStatus != LitXdbTermsStatus.CONFIRMED -> LitxdbProviderAvailability.Disabled(
        reason = LitxdbDisabledReason.TermsRequired,
        message = if (termsStatus == LitXdbTermsStatus.NEEDS_RECONFIRMATION) {
            MESSAGE_TERMS_RECONFIRMATION
        } else {
            MESSAGE_TERMS_REQUIRED
        },
    )
    !languageSupported -> LitxdbProviderAvailability.Disabled(
        reason = LitxdbDisabledReason.UnsupportedLanguage,
        message = MESSAGE_LANGUAGE_UNSUPPORTED,
    )
    mode == LitXdbAgeHandoffMode.Unsupported -> LitxdbProviderAvailability.Disabled(
        reason = LitxdbDisabledReason.AgeHandoffUnsupported,
        message = MESSAGE_AGE_HANDOFF_UNSUPPORTED,
    )
    !networkPolicyApproved -> LitxdbProviderAvailability.Disabled(
        reason = LitxdbDisabledReason.NetworkPolicyUnconfirmed,
        message = MESSAGE_NETWORK_POLICY_UNCONFIRMED,
    )
    else -> LitxdbProviderAvailability.Available
}

data class LitxdbActivationOutcome(
    val active: Boolean,
    val conveyed: Boolean,
    val pending: Boolean,
    val generation: Long,
    val mode: LitXdbAgeHandoffMode?,
    val result: LitXdbAgeHandoffResult?,
    val message: String?,
    val retryAvailable: Boolean,
    val disabledReason: LitxdbDisabledReason?,
)

data class LitxdbSelectionPlan internal constructor(
    val generation: Long,
    val shouldConvey: Boolean,
    val mode: LitXdbAgeHandoffMode,
)

data class LitxdbFirstActionDecision(
    val canProceed: Boolean,
    val outcome: LitxdbActivationOutcome,
)

private sealed interface HandoffPhase {
    data object Inactive : HandoffPhase

    data class Active(
        val mode: LitXdbAgeHandoffMode,
        val conveyed: Boolean,
        val pending: Boolean,
        val awaitingCompletion: Boolean,
        val result: LitXdbAgeHandoffResult?,
    ) : HandoffPhase

    data class Failed(
        val mode: LitXdbAgeHandoffMode,
        val retryable: Boolean,
        val message: String,
        val result: LitXdbAgeHandoffResult,
    ) : HandoffPhase
}

class LitxdbAgeHandoffController(
    initialMechanism: LitXdbAgeHandoffMechanism = UnsupportedLitxdbAgeHandoff,
    private val networkPolicyApproved: Boolean = LITXDB_LIVE_NETWORK_POLICY_APPROVED,
    private val providerEnabled: Boolean = false,
    val scopeKey: String? = null,
) {
    init {
        require(scopeKey == null || scopeKey.isNotBlank()) { "scopeKey must not be blank" }
    }

    private val mechanism: LitXdbAgeHandoffMechanism = initialMechanism
    private var generation = 0L
    private var phase: HandoffPhase = HandoffPhase.Inactive
    private var restoredPreference = false
    private var lastResult: LitXdbAgeHandoffResult? = null
    private var lastDisabledReason: LitxdbDisabledReason? = null

    var lastMessage: String? = null
        private set

    val isActive: Boolean
        get() = phase is HandoffPhase.Active

    val isConveyed: Boolean
        get() = (phase as? HandoffPhase.Active)?.conveyed == true

    val isPending: Boolean
        get() = (phase as? HandoffPhase.Active)?.pending == true

    val currentGeneration: Long
        get() = generation

    val retryAvailable: Boolean
        get() = (phase as? HandoffPhase.Failed)?.retryable == true

    val lastMechanismMode: LitXdbAgeHandoffMode
        get() = mechanism.mode

    fun beginExplicitSelection(
        termsStatus: LitXdbTermsStatus,
        languageSupported: Boolean = true,
    ): LitxdbSelectionPlan {
        val mode = mechanism.mode
        if (termsStatus != LitXdbTermsStatus.CONFIRMED) {
            if (phase !is HandoffPhase.Inactive || restoredPreference) {
                invalidateState()
            }
            blockForAvailability(termsStatus, languageSupported)
            return LitxdbSelectionPlan(generation, shouldConvey = false, mode = mode)
        }

        when (val current = phase) {
            is HandoffPhase.Active ->
                return LitxdbSelectionPlan(generation, shouldConvey = false, mode = current.mode)
            is HandoffPhase.Failed ->
                return LitxdbSelectionPlan(generation, shouldConvey = false, mode = current.mode)
            HandoffPhase.Inactive -> Unit
        }

        val availability = providerAvailability(termsStatus, languageSupported)
        if (availability is LitxdbProviderAvailability.Disabled) {
            applyBlockedAvailability(availability)
            return LitxdbSelectionPlan(generation, shouldConvey = false, mode = mode)
        }

        restoredPreference = false
        lastDisabledReason = null
        lastMessage = null
        generation += 1
        return when (mode) {
            LitXdbAgeHandoffMode.LocalOnly -> {
                lastResult = LitXdbAgeHandoffResult.LocalOnly
                phase = HandoffPhase.Active(
                    mode = mode,
                    conveyed = false,
                    pending = false,
                    awaitingCompletion = false,
                    result = LitXdbAgeHandoffResult.LocalOnly,
                )
                LitxdbSelectionPlan(generation, shouldConvey = false, mode = mode)
            }
            LitXdbAgeHandoffMode.DeferredFirstRequest -> {
                lastResult = null
                phase = HandoffPhase.Active(
                    mode = mode,
                    conveyed = false,
                    pending = true,
                    awaitingCompletion = false,
                    result = null,
                )
                LitxdbSelectionPlan(generation, shouldConvey = false, mode = mode)
            }
            LitXdbAgeHandoffMode.AgeOnlyRequest -> {
                lastResult = null
                phase = HandoffPhase.Active(
                    mode = mode,
                    conveyed = false,
                    pending = true,
                    awaitingCompletion = false,
                    result = null,
                )
                LitxdbSelectionPlan(generation, shouldConvey = true, mode = mode)
            }
            LitXdbAgeHandoffMode.Unsupported -> {
                // Availability rejects Unsupported above; stay fail-closed.
                applyBlockedAvailability(
                    LitxdbProviderAvailability.Disabled(
                        reason = LitxdbDisabledReason.AgeHandoffUnsupported,
                        message = MESSAGE_AGE_HANDOFF_UNSUPPORTED,
                    ),
                )
                LitxdbSelectionPlan(generation, shouldConvey = false, mode = mode)
            }
        }
    }

    fun executeHandoff(plan: LitxdbSelectionPlan): LitxdbActivationOutcome {
        if (plan.generation != generation) return outcomeForCurrentState()
        if (!plan.shouldConvey) return outcomeForCurrentState()
        val current = phase as? HandoffPhase.Active ?: return outcomeForCurrentState()
        if (current.mode != LitXdbAgeHandoffMode.AgeOnlyRequest) return outcomeForCurrentState()
        if (current.conveyed || current.awaitingCompletion || !current.pending) {
            return outcomeForCurrentState()
        }
        return invokeMechanismForCurrentAttempt()
    }

    fun activateFromExplicitSelection(
        termsStatus: LitXdbTermsStatus,
        languageSupported: Boolean = true,
    ): LitxdbActivationOutcome =
        executeHandoff(beginExplicitSelection(termsStatus, languageSupported))

    fun retry(
        termsStatus: LitXdbTermsStatus,
        languageSupported: Boolean = true,
    ): LitxdbActivationOutcome {
        val failed = phase as? HandoffPhase.Failed ?: return outcomeForCurrentState()
        if (!failed.retryable) return outcomeForCurrentState()

        val mode = mechanism.mode
        val availability = providerAvailability(termsStatus, languageSupported)
        if (availability is LitxdbProviderAvailability.Disabled) {
            generation += 1
            applyBlockedAvailability(availability)
            return outcomeForCurrentState()
        }

        generation += 1
        restoredPreference = false
        lastDisabledReason = null
        lastMessage = null
        lastResult = null
        return when (mode) {
            LitXdbAgeHandoffMode.LocalOnly -> {
                lastResult = LitXdbAgeHandoffResult.LocalOnly
                phase = HandoffPhase.Active(
                    mode = mode,
                    conveyed = false,
                    pending = false,
                    awaitingCompletion = false,
                    result = LitXdbAgeHandoffResult.LocalOnly,
                )
                outcomeForCurrentState()
            }
            LitXdbAgeHandoffMode.Unsupported -> {
                applyBlockedAvailability(
                    LitxdbProviderAvailability.Disabled(
                        reason = LitxdbDisabledReason.AgeHandoffUnsupported,
                        message = MESSAGE_AGE_HANDOFF_UNSUPPORTED,
                    ),
                )
                outcomeForCurrentState()
            }
            LitXdbAgeHandoffMode.AgeOnlyRequest,
            LitXdbAgeHandoffMode.DeferredFirstRequest -> {
                phase = HandoffPhase.Active(
                    mode = mode,
                    conveyed = false,
                    pending = true,
                    awaitingCompletion = false,
                    result = null,
                )
                invokeMechanismForCurrentAttempt()
            }
        }
    }

    fun restore(
        termsStatus: LitXdbTermsStatus,
        languageSupported: Boolean = true,
    ): LitxdbActivationOutcome {
        generation += 1
        phase = HandoffPhase.Inactive
        restoredPreference = false
        lastResult = null
        lastMessage = null
        lastDisabledReason = null
        val availability = providerAvailability(termsStatus, languageSupported)
        if (availability is LitxdbProviderAvailability.Disabled) {
            applyBlockedAvailability(availability)
        } else {
            restoredPreference = true
        }
        return outcomeForCurrentState()
    }

    fun prepareFirstDeliberateAction(
        termsStatus: LitXdbTermsStatus,
        languageSupported: Boolean = true,
    ): LitxdbFirstActionDecision {
        val availability = providerAvailability(termsStatus, languageSupported)
        if (availability is LitxdbProviderAvailability.Disabled) {
            if (phase !is HandoffPhase.Inactive || restoredPreference) {
                invalidateState()
            }
            applyBlockedAvailability(availability)
            return LitxdbFirstActionDecision(
                canProceed = false,
                outcome = outcomeForCurrentState(),
            )
        }

        // A restored selection activates only on a deliberate action, never on
        // startup, rotation, preset load or a switch to LitXDB.
        if (phase is HandoffPhase.Inactive && restoredPreference) {
            activateFromExplicitSelection(termsStatus, languageSupported)
        } else if (phase is HandoffPhase.Inactive) {
            lastDisabledReason = null
            lastMessage = null
        }

        val current = phase
        if (current is HandoffPhase.Active) {
            return when (current.mode) {
                LitXdbAgeHandoffMode.LocalOnly -> LitxdbFirstActionDecision(
                    canProceed = true,
                    outcome = outcomeForCurrentState(),
                )
                LitXdbAgeHandoffMode.AgeOnlyRequest -> {
                    if (current.conveyed) {
                        LitxdbFirstActionDecision(true, outcomeForCurrentState())
                    } else if (current.pending && !current.awaitingCompletion) {
                        invokeMechanismForCurrentAttempt()
                        firstActionDecision()
                    } else {
                        LitxdbFirstActionDecision(false, outcomeForCurrentState())
                    }
                }
                LitXdbAgeHandoffMode.DeferredFirstRequest -> {
                    if (current.conveyed) {
                        LitxdbFirstActionDecision(true, outcomeForCurrentState())
                    } else if (current.pending && !current.awaitingCompletion) {
                        invokeMechanismForCurrentAttempt()
                        firstActionDecision()
                    } else {
                        LitxdbFirstActionDecision(false, outcomeForCurrentState())
                    }
                }
                LitXdbAgeHandoffMode.Unsupported ->
                    LitxdbFirstActionDecision(false, outcomeForCurrentState())
            }
        }
        return firstActionDecision()
    }

    fun completeHandoff(
        generation: Long,
        result: LitXdbAgeHandoffResult,
    ): LitxdbActivationOutcome {
        if (generation != this.generation) return outcomeForCurrentState()
        val current = phase as? HandoffPhase.Active ?: return outcomeForCurrentState()
        if (!current.awaitingCompletion) return outcomeForCurrentState()
        return applyMechanismResult(generation, result)
    }

    fun deactivate() {
        invalidateState()
    }

    fun withdraw() {
        invalidateState()
    }

    fun onUserChanged() {
        invalidateState()
    }

    private fun providerAvailability(
        termsStatus: LitXdbTermsStatus,
        languageSupported: Boolean,
    ): LitxdbProviderAvailability = litxdbProviderAvailability(
        termsStatus = termsStatus,
        mode = mechanism.mode,
        networkPolicyApproved = networkPolicyApproved,
        providerEnabled = providerEnabled,
        languageSupported = languageSupported,
    )

    private fun blockForAvailability(
        termsStatus: LitXdbTermsStatus,
        languageSupported: Boolean,
    ) {
        val availability = providerAvailability(termsStatus, languageSupported)
        if (availability is LitxdbProviderAvailability.Disabled) {
            applyBlockedAvailability(availability)
        }
    }

    private fun applyBlockedAvailability(availability: LitxdbProviderAvailability.Disabled) {
        phase = HandoffPhase.Inactive
        restoredPreference = false
        lastResult = null
        lastMessage = availability.message
        lastDisabledReason = availability.reason
    }

    private fun invalidateState() {
        generation += 1
        phase = HandoffPhase.Inactive
        restoredPreference = false
        lastResult = LitXdbAgeHandoffResult.Cancelled
        lastMessage = null
        lastDisabledReason = null
    }

    private fun invokeMechanismForCurrentAttempt(): LitxdbActivationOutcome {
        val current = phase as? HandoffPhase.Active ?: return outcomeForCurrentState()
        if (current.conveyed || !current.pending || current.awaitingCompletion) {
            return outcomeForCurrentState()
        }
        val result = try {
            mechanism.conveyOnlyAffirmative()
        } catch (exception: Exception) {
            LitXdbAgeHandoffResult.Failed(retryable = true, message = MESSAGE_RETRY_FAILED)
        }
        return applyMechanismResult(generation, result)
    }

    private fun applyMechanismResult(
        expectedGeneration: Long,
        result: LitXdbAgeHandoffResult,
    ): LitxdbActivationOutcome {
        if (expectedGeneration != generation) return outcomeForCurrentState()
        val current = phase as? HandoffPhase.Active ?: return outcomeForCurrentState()
        if (current.conveyed || !current.pending) return outcomeForCurrentState()
        when (result) {
            LitXdbAgeHandoffResult.Conveyed -> {
                lastResult = result
                lastMessage = null
                lastDisabledReason = null
                phase = current.copy(
                    conveyed = true,
                    pending = false,
                    awaitingCompletion = false,
                    result = result,
                )
            }
            LitXdbAgeHandoffResult.Deferred -> {
                lastResult = result
                lastMessage = null
                lastDisabledReason = null
                phase = current.copy(
                    conveyed = false,
                    pending = true,
                    awaitingCompletion = true,
                    result = result,
                )
            }
            LitXdbAgeHandoffResult.LocalOnly -> {
                lastResult = result
                lastMessage = null
                lastDisabledReason = null
                phase = current.copy(
                    conveyed = false,
                    pending = false,
                    awaitingCompletion = false,
                    result = result,
                )
            }
            is LitXdbAgeHandoffResult.Failed -> {
                lastResult = result
                lastMessage = result.message
                lastDisabledReason = null
                phase = HandoffPhase.Failed(
                    mode = current.mode,
                    retryable = result.retryable,
                    message = result.message,
                    result = result,
                )
            }
            LitXdbAgeHandoffResult.Unsupported -> {
                lastResult = result
                lastMessage = MESSAGE_AGE_HANDOFF_UNSUPPORTED
                lastDisabledReason = null
                phase = HandoffPhase.Failed(
                    mode = current.mode,
                    retryable = false,
                    message = MESSAGE_AGE_HANDOFF_UNSUPPORTED,
                    result = result,
                )
            }
            LitXdbAgeHandoffResult.Cancelled -> {
                lastResult = result
                lastMessage = null
                lastDisabledReason = null
                phase = HandoffPhase.Inactive
            }
        }
        return outcomeForCurrentState()
    }

    private fun firstActionDecision(): LitxdbFirstActionDecision {
        val current = phase
        val canProceed = if (current is HandoffPhase.Active && !current.pending) {
            when (current.mode) {
                LitXdbAgeHandoffMode.LocalOnly -> true
                LitXdbAgeHandoffMode.AgeOnlyRequest,
                LitXdbAgeHandoffMode.DeferredFirstRequest -> current.conveyed
                LitXdbAgeHandoffMode.Unsupported -> false
            }
        } else {
            false
        }
        return LitxdbFirstActionDecision(canProceed = canProceed, outcome = outcomeForCurrentState())
    }

    private fun outcomeForCurrentState(): LitxdbActivationOutcome =
        when (val current = phase) {
            HandoffPhase.Inactive -> LitxdbActivationOutcome(
                active = false,
                conveyed = false,
                pending = false,
                generation = generation,
                mode = mechanism.mode,
                result = lastResult,
                message = lastMessage,
                retryAvailable = false,
                disabledReason = lastDisabledReason,
            )
            is HandoffPhase.Active -> LitxdbActivationOutcome(
                active = true,
                conveyed = current.conveyed,
                pending = current.pending,
                generation = generation,
                mode = current.mode,
                result = current.result,
                message = lastMessage,
                retryAvailable = false,
                disabledReason = null,
            )
            is HandoffPhase.Failed -> LitxdbActivationOutcome(
                active = false,
                conveyed = false,
                pending = false,
                generation = generation,
                mode = current.mode,
                result = current.result,
                message = current.message,
                retryAvailable = current.retryable,
                disabledReason = null,
            )
        }
}
