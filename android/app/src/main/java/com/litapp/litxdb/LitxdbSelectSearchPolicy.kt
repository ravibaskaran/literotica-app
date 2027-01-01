package com.litapp.litxdb

import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.SearchEngine
import com.litapp.data.SearchFilters
import com.litapp.data.SearchSort
import com.litapp.data.SearchSpec
import com.litapp.core.cleanedQueryTerms
import com.litapp.core.litxdbLanguageError
import com.litapp.core.litxdbSupportsLanguage

// Pure LX67 policy for one-action LitXDB selection. No Android imports: the caller
// supplies the visible draft, consent and availability facts, so every request count
// and race below is asserted on the JVM without a network client or UI.

/** Where the user asked for LitXDB. Only the first two may ever produce a search. */
enum class LitxdbSelectTrigger {
    /** The engine chip in Search, or the 18+ dialog that chip opens. */
    ExplicitSelection,

    /** The single affirmative button in the dialog an explicit selection opened. */
    TermsConfirmation,

    /** Privacy or Saved searches 18+ entry, which records the confirmation only. */
    PrivacyConfirmation,

    /** Startup, preset, snapshot restore, process recreation or recomposition. */
    Passive,
}

/** The only outcomes a selection may produce, so a caller reads one switch. */
enum class LitxdbSelectAction {
    /** Already active, stale or passive: no switch and no request. */
    None,

    /**
     * Activate LitXDB and keep the visible draft without sending it. The outcome carries that
     * draft in [LitxdbSelectOutcome.visibleDraft], because the switch restores LitXDB's earlier
     * snapshot over the visible fields and would otherwise show a query the user cannot see.
     */
    SwitchOnly,

    /** Activate LitXDB, apply the visible draft, and submit exactly one search. */
    SearchOnce,

    /** No switch and no request; [LitxdbSelectOutcome.message] explains the block. */
    Blocked,
}

/**
 * The visible draft captured before a provider switch applies its stored snapshot.
 * It holds no age, date of birth, identity, cookie or credential field by design.
 */
data class LitxdbSelectIntent(
    val trigger: LitxdbSelectTrigger,
    val alreadyActive: Boolean,
    val query: String,
    val draftGeneration: Int,
    val languageId: Int,
    val scopeKey: String,
)

/** What the caller can see at the moment the intent is confirmed. */
data class LitxdbSelectState(
    val alreadyActive: Boolean,
    val query: String,
    val draftGeneration: Int,
    val languageId: Int,
    val scopeKey: String,
    val consentConfirmed: Boolean,
    val providerAvailable: Boolean = true,
    val unavailableMessage: String? = null,
    /** True only when those retained LitXDB options are on screen while the user decides. */
    val litxdbFiltersVisible: Boolean = false,
    val validationError: String? = null,
)

data class LitxdbSelectOutcome(
    val action: LitxdbSelectAction,
    val query: String = "",
    val sendLitxdbDraftOptions: Boolean = false,
    val message: String? = null,
    val retryAvailable: Boolean = false,
    /**
     * The exact text the visible query fields held when the switch was decided. A non-search
     * switch must write it back after the destination snapshot is applied, so the fields never
     * show an older retained query instead of the blank or refused text the user is looking at.
     */
    val visibleDraft: String? = null,
    /** True when the switch leaves the query field ready to edit (blank or refused draft). */
    val focusInput: Boolean = false,
)

const val LITXDB_SELECT_UNAVAILABLE_MESSAGE = "LitXDB is currently unavailable."

const val LITXDB_SELECT_CONSENT_FAILED_MESSAGE =
    "Couldn't save your 18+ confirmation on this device. Retry."

/** Immutable capture of the visible draft; never persisted and never rebuilt from preferences. */
fun captureLitxdbSelectIntent(
    trigger: LitxdbSelectTrigger,
    alreadyActive: Boolean,
    visibleQuery: String,
    draftGeneration: Int,
    languageId: Int,
    scopeKey: String,
): LitxdbSelectIntent {
    require(scopeKey.isNotBlank()) { "scopeKey is required" }
    return LitxdbSelectIntent(trigger, alreadyActive, visibleQuery, draftGeneration, languageId, scopeKey)
}

/**
 * Revalidates a captured intent against the current visible state. A stale intent
 * returns [LitxdbSelectAction.None] rather than a nearby guess, because a wrong
 * search here is a request the user never asked for.
 */
fun resolveLitxdbSelectIntent(
    intent: LitxdbSelectIntent?,
    state: LitxdbSelectState,
): LitxdbSelectOutcome {
    val outcome = resolveLitxdbSelectIntentOutcome(intent, state)
    return outcome
}

/**
 * Builds the single LitXDB request from the captured visible selection, never from the
 * destination snapshot that the provider switch restores. Shared by AppState and host tests.
 */
fun litxdbSelectionSearchSpec(
    base: SearchSpec,
    outcome: LitxdbSelectOutcome,
    filters: SearchFilters,
    options: LitXdbSearchOptions,
): SearchSpec {
    require(outcome.action == LitxdbSelectAction.SearchOnce) { "only a SearchOnce outcome builds a request" }
    return base.copy(
        query = outcome.query,
        engine = SearchEngine.LitXdb,
        sort = SearchSort.Title,
        filters = filters,
        litxdb = options,
    )
}

private fun resolveLitxdbSelectIntentOutcome(
    intent: LitxdbSelectIntent?,
    state: LitxdbSelectState,
): LitxdbSelectOutcome {
    if (intent == null) return LitxdbSelectOutcome(LitxdbSelectAction.None)
    // Privacy records the local confirmation only, and passive events never capture one.
    if (intent.trigger == LitxdbSelectTrigger.PrivacyConfirmation ||
        intent.trigger == LitxdbSelectTrigger.Passive
    ) {
        return LitxdbSelectOutcome(LitxdbSelectAction.None)
    }
    // Tapping the active engine, or arriving after another path already switched.
    if (intent.alreadyActive || state.alreadyActive) return LitxdbSelectOutcome(LitxdbSelectAction.None)
    // Stale: account/consent scope, catalogue language or draft replaced since capture.
    if (intent.scopeKey != state.scopeKey) return LitxdbSelectOutcome(LitxdbSelectAction.None)
    if (intent.languageId != state.languageId) return LitxdbSelectOutcome(LitxdbSelectAction.None)
    if (intent.draftGeneration != state.draftGeneration) return LitxdbSelectOutcome(LitxdbSelectAction.None)
    if (cleanedQueryTerms(intent.query) != cleanedQueryTerms(state.query)) {
        return LitxdbSelectOutcome(LitxdbSelectAction.None)
    }
    if (!state.providerAvailable) {
        return LitxdbSelectOutcome(
            action = LitxdbSelectAction.Blocked,
            message = state.unavailableMessage ?: LITXDB_SELECT_UNAVAILABLE_MESSAGE,
        )
    }
    if (!litxdbSupportsLanguage(state.languageId)) {
        return LitxdbSelectOutcome(
            action = LitxdbSelectAction.Blocked,
            message = litxdbLanguageError(state.languageId) ?: LITXDB_SELECT_UNAVAILABLE_MESSAGE,
        )
    }
    // The confirmation is saved before this call; a failed write keeps the retry path.
    if (!state.consentConfirmed) {
        return LitxdbSelectOutcome(
            action = LitxdbSelectAction.Blocked,
            message = LITXDB_SELECT_CONSENT_FAILED_MESSAGE,
            retryAvailable = true,
        )
    }
    val query = cleanedQueryTerms(state.query)
    if (query.isEmpty()) {
        return LitxdbSelectOutcome(
            action = LitxdbSelectAction.SwitchOnly,
            visibleDraft = state.query,
            focusInput = true,
        )
    }
    // A draft that cannot be sent keeps the switch, the exact visible text and its feedback, and
    // sends nothing. Leaving visibleDraft null here would hand the user the older retained query.
    if (state.validationError != null) {
        return LitxdbSelectOutcome(
            action = LitxdbSelectAction.SwitchOnly,
            visibleDraft = state.query,
            focusInput = true,
            message = state.validationError,
        )
    }
    return LitxdbSelectOutcome(
        action = LitxdbSelectAction.SearchOnce,
        query = query,
        sendLitxdbDraftOptions = state.litxdbFiltersVisible,
    )
}

/**
 * Holds at most one pending capture so a fast second tap and every passive event stay
 * inert. [resolve] consumes the capture once, except after a retryable block (a failed
 * consent write), where the same visible search must still be able to run once.
 */
class LitxdbSelectIntentHolder {
    private var pending: LitxdbSelectIntent? = null

    /** Returns false when a capture is already pending, or when nothing here may search. */
    fun capture(intent: LitxdbSelectIntent): Boolean {
        if (intent.trigger == LitxdbSelectTrigger.PrivacyConfirmation ||
            intent.trigger == LitxdbSelectTrigger.Passive
        ) {
            return false
        }
        if (pending != null) return false
        pending = intent
        return true
    }

    fun hasPending(): Boolean = pending != null

    /** Drops the capture on edit, dismissal, navigation, account/language change or withdrawal. */
    fun clear() {
        pending = null
    }

    fun resolve(state: LitxdbSelectState): LitxdbSelectOutcome {
        val intent = pending ?: return LitxdbSelectOutcome(LitxdbSelectAction.None)
        val outcome = resolveLitxdbSelectIntent(intent, state)
        if (!(outcome.action == LitxdbSelectAction.Blocked && outcome.retryAvailable)) {
            pending = null
        }
        return outcome
    }
}
