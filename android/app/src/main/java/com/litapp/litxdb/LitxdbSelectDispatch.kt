package com.litapp.litxdb

import com.litapp.core.normalizedLitxdbOptions
import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.SearchFilters
import com.litapp.data.SearchSpec

/**
 * Production orchestration for one-action LitXDB selection. It owns the capture, resolve,
 * provider switch and single submit sequence; the host only applies field transitions and
 * supplies the current visible state. No Android imports so JVM integration tests can run it
 * against the real request builder, client and [com.litapp.data.StorySearchRequests].
 */
class LitxdbSelectDispatch(private val host: Host) {
    interface Host {
        fun selectionState(): LitxdbSelectState
        fun currentSearchSpec(): SearchSpec
        fun currentLitxdbDraftOptions(): LitXdbSearchOptions
        fun switchToLitxdb(): Boolean
        fun applySelectionSearch(spec: SearchSpec, options: LitXdbSearchOptions)
        fun restoreVisibleDraft(draft: String)
        fun focusQueryInput()
        fun setDraftError(message: String)
        fun setEngineNotice(message: String?)
        fun setTermsMessage(message: String?)
        fun confirmConsent(): Boolean
        fun isAgeHandoffReady(): Boolean
        fun activateAgeHandoff(): LitxdbActivationOutcome?
        fun finishTermsConfirmation()
    }

    private val intentHolder = LitxdbSelectIntentHolder()

    fun hasPending(): Boolean = intentHolder.hasPending()

    fun clearIntent() {
        intentHolder.clear()
    }

    fun capture(trigger: LitxdbSelectTrigger): Boolean {
        val state = host.selectionState()
        return intentHolder.capture(
            captureLitxdbSelectIntent(
                trigger = trigger,
                alreadyActive = state.alreadyActive,
                visibleQuery = state.query,
                draftGeneration = state.draftGeneration,
                languageId = state.languageId,
                scopeKey = state.scopeKey,
            ),
        )
    }

    /** The engine chip entry point: active taps only ensure activation; switches capture and run once. */
    fun selectLitxdb(): Boolean {
        if (host.selectionState().alreadyActive) return activateAlreadyActiveLitxdb()
        capture(LitxdbSelectTrigger.ExplicitSelection)
        val activated = host.activateAgeHandoff()
        if (activated == null || !activated.active || activated.pending) {
            intentHolder.clear()
            host.setEngineNotice(activated?.message ?: LITXDB_SELECT_UNAVAILABLE_MESSAGE)
            return false
        }
        return resolveAndSwitch()
    }

    /** Tapping the already-active LitXDB chip activates the handoff but never searches. */
    fun activateAlreadyActiveLitxdb(): Boolean {
        if (host.isAgeHandoffReady()) return true
        val outcome = host.activateAgeHandoff()
        if (outcome == null || !outcome.active || outcome.pending) {
            host.setEngineNotice(outcome?.message ?: LITXDB_SELECT_UNAVAILABLE_MESSAGE)
            return false
        }
        return true
    }

    /** The 18+ dialog affirmative action: persist, revalidate the captured selection and run it once. */
    fun confirmTerms(): Boolean {
        val confirmed = host.confirmConsent()
        if (!confirmed) {
            host.setTermsMessage(LITXDB_SELECT_CONSENT_FAILED_MESSAGE)
            return false
        }
        val state = host.selectionState()
        val outcome = intentHolder.resolve(state)
        val visibleDraft = state.query
        if (outcome.action == LitxdbSelectAction.Blocked) {
            host.setTermsMessage(outcome.message)
            return false
        }
        if (outcome.action == LitxdbSelectAction.SwitchOnly ||
            outcome.action == LitxdbSelectAction.SearchOnce
        ) {
            val activated = host.activateAgeHandoff()
            if (activated == null || !activated.active || activated.pending) {
                host.setTermsMessage(activated?.message ?: LITXDB_SELECT_UNAVAILABLE_MESSAGE)
                capture(LitxdbSelectTrigger.ExplicitSelection)
                return false
            }
            if (!host.switchToLitxdb()) {
                host.setTermsMessage("Couldn't switch to LitXDB. Try again.")
                capture(LitxdbSelectTrigger.ExplicitSelection)
                return false
            }
            when (outcome.action) {
                LitxdbSelectAction.SearchOnce -> submitSelection(outcome)
                else -> applySwitchOnly(outcome, visibleDraft)
            }
        }
        host.finishTermsConfirmation()
        return true
    }

    private fun resolveAndSwitch(): Boolean {
        val state = host.selectionState()
        val outcome = intentHolder.resolve(state)
        // The switch applies LitXDB's retained snapshot over the visible fields, so the text
        // the user is looking at is captured before the switch and restored after it.
        val visibleDraft = state.query
        when (outcome.action) {
            LitxdbSelectAction.None -> return false
            LitxdbSelectAction.Blocked -> {
                host.setEngineNotice(outcome.message)
                return false
            }
            LitxdbSelectAction.SwitchOnly, LitxdbSelectAction.SearchOnce -> Unit
        }
        if (!host.switchToLitxdb()) {
            host.setTermsMessage("Couldn't switch to LitXDB. Try again.")
            return false
        }
        when (outcome.action) {
            LitxdbSelectAction.SearchOnce -> submitSelection(outcome)
            else -> applySwitchOnly(outcome, visibleDraft)
        }
        return true
    }

    private fun applySwitchOnly(outcome: LitxdbSelectOutcome, visibleDraft: String) {
        host.restoreVisibleDraft(outcome.visibleDraft ?: visibleDraft)
        if (outcome.focusInput) host.focusQueryInput()
        outcome.message?.let(host::setDraftError)
    }

    private fun submitSelection(outcome: LitxdbSelectOutcome) {
        val options = if (outcome.sendLitxdbDraftOptions) {
            normalizedLitxdbOptions(host.currentLitxdbDraftOptions())
        } else {
            LitXdbSearchOptions()
        }
        val filters = SearchFilters()
        val spec = litxdbSelectionSearchSpec(
            base = host.currentSearchSpec(),
            outcome = outcome,
            filters = filters,
            options = options,
        )
        host.applySelectionSearch(spec, options)
        host.setEngineNotice(null)
    }
}
