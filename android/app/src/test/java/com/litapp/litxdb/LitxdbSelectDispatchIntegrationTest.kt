package com.litapp.litxdb

import com.litapp.core.SearchEngineSnapshot
import com.litapp.core.SearchEngineSessions
import com.litapp.core.cleanedQueryTerms
import com.litapp.core.initialSearchEngineSessions
import com.litapp.core.switchEngine
import com.litapp.core.updateDraft
import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.SearchEngine
import com.litapp.data.SearchFilters
import com.litapp.data.SearchSpec
import com.litapp.data.StorySearchRequests
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Counts what the app would put on the wire. Every request is answered from a fixed synthetic
 * page, so no socket is opened and no user query can leave this test.
 *
 * Logical searches are counted here, above the client. Connection attempts (address fallback,
 * retries, timeouts) live below this interface and are covered by LitxdbOkHttpTransportTest.
 */
private class CountingTransport(
    private val started: CountDownLatch? = null,
    private val gate: CountDownLatch? = null,
) : LitxdbHttpTransport {
    val executed = CopyOnWriteArrayList<LitxdbHttpRequest>()

    override fun execute(request: LitxdbHttpRequest): LitxdbHttpResponse {
        started?.countDown()
        gate?.await(5, TimeUnit.SECONDS)
        executed.add(request)
        return LitxdbHttpResponse(status = 200, body = """{"total":0,"results":[]}""")
    }

    val searchPosts: List<LitxdbHttpRequest>
        get() = executed.filter { it.method == LitxdbHttpMethod.POST && it.url == "https://litxdb.com/api/search" }
}

/**
 * Mirrors the AppState selection path on the same pieces AppState calls, so the request count is
 * asserted end to end instead of against a stand-in count:
 *
 * capture (AppState.kt 6393-6404) -> resolve (6449) -> switchSearchEngineState (6718-6767) ->
 * applySearchEngineSnapshot (6770-6800) -> submitLitxdbSelectionOnce (6430-6446) ->
 * requestSearch / requestLitxdbSearch (7405-7448, 7609-7667), with [LitxdbSearchClient] and
 * [StorySearchRequests] real and only the transport replaced.
 *
 * [restoresVisibleDraft] = false reproduces the LX68 pre-fix caller that ignored the visible draft
 * the selection outcome carried. Only synthetic text is typed here.
 */
private class SelectionPath(
    var draft: String = "",
    var restoresVisibleDraft: Boolean = true,
    started: CountDownLatch? = null,
    gate: CountDownLatch? = null,
) {
    var advancedDraft: String = draft
    var engine: SearchEngine = SearchEngine.Literotica
    var sessions: SearchEngineSessions = initialSearchEngineSessions()
    var draftGeneration = 0
    var consentConfirmed = false
    var providerAvailable = true
    var validationError: String? = null
    var litxdbFiltersVisible = false
    var litxdbDraftOptions = LitXdbSearchOptions()
    var scopeKey = "guest-local"
    var languageId = 1
    var focusRequested = false
    var draftError: String? = null
    var notice: String? = null

    val holder = LitxdbSelectIntentHolder()
    val transport = CountingTransport(started, gate)
    val client = LitxdbSearchClient(transport)
    val requests = StorySearchRequests()
    val published = CopyOnWriteArrayList<SearchSpec>()

    fun state(): LitxdbSelectState = LitxdbSelectState(
        alreadyActive = engine == SearchEngine.LitXdb,
        query = draft,
        draftGeneration = draftGeneration,
        languageId = languageId,
        scopeKey = scopeKey,
        consentConfirmed = consentConfirmed,
        providerAvailable = providerAvailable,
        litxdbFiltersVisible = litxdbFiltersVisible,
        validationError = validationError,
    )

    /** Typing in the query field (AppState.searchQuery, editSearchAdvancedQuery). */
    fun type(text: String) {
        holder.clear()
        draftGeneration += 1
        restoreDraft(text)
    }

    /** One LitXDB chip tap with the local confirmation already present. */
    fun selectLitxdb(): LitxdbSelectOutcome {
        assertTrue(
            holder.capture(
                captureLitxdbSelectIntent(
                    trigger = LitxdbSelectTrigger.ExplicitSelection,
                    alreadyActive = engine == SearchEngine.LitXdb,
                    visibleQuery = draft,
                    draftGeneration = draftGeneration,
                    languageId = languageId,
                    scopeKey = scopeKey,
                ),
            ),
        )
        return resolveAndSwitch()
    }

    /** The tap that shows the 18+ dialog: captures the intent, without resolving it yet. */
    fun captureExplicitSelection(): Boolean = holder.capture(
        captureLitxdbSelectIntent(
            trigger = LitxdbSelectTrigger.ExplicitSelection,
            alreadyActive = engine == SearchEngine.LitXdb,
            visibleQuery = draft,
            draftGeneration = draftGeneration,
            languageId = languageId,
            scopeKey = scopeKey,
        ),
    )

    /** The 18+ dialog's affirmative button (AppState.confirmLitxdbTerms, 6538-6573). */
    fun confirmTerms(consentWriteSucceeds: Boolean = true): LitxdbSelectOutcome {
        if (consentWriteSucceeds) consentConfirmed = true
        return resolveAndSwitch()
    }

    fun dismissTermsPrompt() {
        holder.clear()
    }

    private fun resolveAndSwitch(): LitxdbSelectOutcome {
        val outcome = holder.resolve(state())
        when (outcome.action) {
            LitxdbSelectAction.Blocked -> {
                notice = outcome.message
                return outcome
            }
            LitxdbSelectAction.None -> return outcome
            LitxdbSelectAction.SwitchOnly, LitxdbSelectAction.SearchOnce -> Unit
        }
        if (!switchTo(SearchEngine.LitXdb)) {
            draftError = "Couldn't switch to LitXDB. Try again."
            return outcome
        }
        when (outcome.action) {
            LitxdbSelectAction.SearchOnce -> submitSelection(outcome)
            else -> {
                if (restoresVisibleDraft) outcome.visibleDraft?.let(::restoreDraft)
                if (outcome.focusInput) focusRequested = true
                draftError = outcome.message
            }
        }
        return outcome
    }

    /** AppState.submitLitxdbSelectionOnce. */
    private fun submitSelection(outcome: LitxdbSelectOutcome) {
        val options = if (outcome.sendLitxdbDraftOptions) litxdbDraftOptions else LitXdbSearchOptions()
        restoreDraft(outcome.query)
        litxdbDraftOptions = options
        draftError = null
        val spec = litxdbSelectionSearchSpec(
            base = SearchSpec(query = outcome.query, engine = SearchEngine.LitXdb),
            outcome = outcome,
            filters = SearchFilters(),
            options = options,
        )
        dispatch(spec)
        notice = null
    }

    /** AppState.submitSearch: the Search button sends the current draft deliberately. */
    fun pressSearch(): StorySearchRequests.Request {
        holder.clear()
        val query = cleanedQueryTerms(draft)
        restoreDraft(query)
        return dispatch(
            SearchSpec(
                query = query,
                engine = engine,
                litxdb = if (engine == SearchEngine.LitXdb) litxdbDraftOptions else LitXdbSearchOptions(),
            ),
        )
    }

    /** AppState.restoreLitxdbState: startup or preference restore picks an engine, never a search. */
    fun restoreActiveEngine(target: SearchEngine) {
        holder.clear()
        engine = target
        sessions = SearchEngineSessions(
            active = target,
            perEngine = mapOf(target to SearchEngineSnapshot(engine = target)),
        )
        restoreDraft("")
    }

    /** AppState.applySavedSearch for a LitXDB preset: a draft only, never a search (7155-7196). */
    fun loadLitxdbPreset(query: String, options: LitXdbSearchOptions = LitXdbSearchOptions()) {
        holder.clear()
        switchTo(SearchEngine.LitXdb)
        restoreDraft(cleanedQueryTerms(query))
        litxdbDraftOptions = options
        draftError = null
    }

    /** AppState.switchSearchEngineState. */
    fun switchTo(target: SearchEngine): Boolean {
        sessions = updateDraft(
            sessions,
            draftQuery = draft,
            draftLitxdbOptions = litxdbDraftOptions,
        )
        val switched = switchEngine(sessions, target, draft, providerAvailable)
        if (!switched.accepted) {
            notice = "LitXDB is currently unavailable."
            return false
        }
        sessions = switched.sessions
        applySnapshot(switched.sessions.snapshot(target))
        return true
    }

    /** AppState.applySearchEngineSnapshot: cancels pending work, then restores the snapshot. */
    private fun applySnapshot(snapshot: SearchEngineSnapshot) {
        holder.clear()
        requests.cancel()
        client.cancelActive()
        engine = snapshot.engine
        restoreDraft(snapshot.draftQuery)
        litxdbDraftOptions = snapshot.draftLitxdbOptions
        draftError = null
    }

    private fun restoreDraft(text: String) {
        draft = text
        advancedDraft = text
    }

    /** AppState.requestLitxdbSearch: one dispatch, one client call, one logical search. */
    fun dispatch(spec: SearchSpec): StorySearchRequests.Request {
        val done = CountDownLatch(1)
        lastDone = done
        return requests.submit(
            spec = spec,
            search = { client.search(spec.query, spec.litxdb, page = 0) },
            onResult = {
                published.add(spec)
                done.countDown()
            },
            onFailure = { done.countDown() },
        )
    }

    private var lastDone: CountDownLatch? = null

    /** Waits for the latest logical dispatch so every count is final before asserting. */
    fun drained() {
        val done = lastDone ?: return
        assertTrue("dispatch did not finish", done.await(5, TimeUnit.SECONDS))
    }

    fun close() {
        requests.close()
    }
}

class LitxdbSelectDispatchIntegrationTest {

    @Test
    fun aDeliberateValidSelectionPutsExactlyOneSearchOnTheWire() {
        val path = SelectionPath(draft = "  synthetic draft , ")
        path.consentConfirmed = true
        try {
            val outcome = path.selectLitxdb()
            assertEquals(LitxdbSelectAction.SearchOnce, outcome.action)
            path.drained()

            assertEquals(1, path.transport.executed.size)
            assertEquals(1, path.transport.searchPosts.size)
            assertEquals(1, path.published.size)
            assertEquals(SearchEngine.LitXdb, path.engine)
            assertEquals("synthetic draft", path.draft)
            assertEquals("synthetic draft", path.published.single().query)
            assertTrue(path.transport.searchPosts.single().body.orEmpty().contains("\"q\":\"synthetic draft\""))
        } finally {
            path.close()
        }
    }

    @Test
    fun aBlankSelectionSwitchesWithoutSendingAndLeavesTheFieldBlank() {
        val path = SelectionPath(draft = "")
        path.consentConfirmed = true
        path.sessions = path.sessions.withRetainedLitxdbDraft("retained litxdb draft")
        try {
            val outcome = path.selectLitxdb()
            assertEquals(LitxdbSelectAction.SwitchOnly, outcome.action)
            path.drained()

            assertEquals(SearchEngine.LitXdb, path.engine)
            assertEquals("", path.draft)
            assertEquals("", path.advancedDraft)
            assertTrue("the blank switch leaves the field ready to edit", path.focusRequested)
            assertTrue("no request may leave for a blank draft", path.transport.executed.isEmpty())
            assertTrue("nothing may be published for a blank draft", path.published.isEmpty())
        } finally {
            path.close()
        }
    }

    @Test
    fun reproduction_ignoringTheCarriedDraftShowsTheRetainedQueryInstead() {
        // The LX68 defect: SwitchOnly carried no draft, so the restored snapshot stayed visible.
        val path = SelectionPath(draft = "", restoresVisibleDraft = false)
        path.consentConfirmed = true
        path.sessions = path.sessions.withRetainedLitxdbDraft("retained litxdb draft")
        try {
            val outcome = path.selectLitxdb()
            assertEquals(LitxdbSelectAction.SwitchOnly, outcome.action)
            path.drained()

            assertEquals("retained litxdb draft", path.draft)
            assertEquals("", outcome.visibleDraft)
            assertTrue(path.transport.executed.isEmpty())
        } finally {
            path.close()
        }
    }

    @Test
    fun anInvalidSelectionKeepsTheTextAndItsFeedbackAndSendsNothing() {
        val tooLong = "synthetic " + "x".repeat(500)
        val path = SelectionPath(draft = tooLong)
        path.consentConfirmed = true
        path.validationError = "Search query must be 500 characters or fewer."
        path.sessions = path.sessions.withRetainedLitxdbDraft("retained litxdb draft")
        try {
            val outcome = path.selectLitxdb()
            assertEquals(LitxdbSelectAction.SwitchOnly, outcome.action)
            path.drained()

            assertEquals(tooLong, path.draft)
            assertEquals("Search query must be 500 characters or fewer.", path.draftError)
            assertEquals(SearchEngine.LitXdb, path.engine)
            assertTrue(path.transport.executed.isEmpty())
            assertTrue(path.published.isEmpty())
        } finally {
            path.close()
        }
    }

    @Test
    fun aFirstTimeConfirmationSearchesOnceForAValidDraftOnly() {
        val valid = SelectionPath(draft = "synthetic draft")
        val blank = SelectionPath(draft = "")
        val invalid = SelectionPath(draft = "synthetic " + "x".repeat(500))
        invalid.validationError = "Search query must be 500 characters or fewer."
        try {
            assertTrue(valid.captureExplicitSelection())
            assertTrue(blank.captureExplicitSelection())
            assertTrue(invalid.captureExplicitSelection())
            assertEquals(LitxdbSelectAction.SearchOnce, valid.confirmTerms().action)
            assertEquals(LitxdbSelectAction.SwitchOnly, blank.confirmTerms().action)
            assertEquals(LitxdbSelectAction.SwitchOnly, invalid.confirmTerms().action)
            valid.drained()
            blank.drained()
            invalid.drained()

            assertEquals(1, valid.transport.searchPosts.size)
            assertEquals(1, valid.published.size)
            assertTrue(blank.transport.executed.isEmpty())
            assertTrue(invalid.transport.executed.isEmpty())
            assertEquals("", blank.draft)
            assertEquals("synthetic " + "x".repeat(500), invalid.draft)
            assertEquals(SearchEngine.LitXdb, invalid.engine)
            assertEquals("Search query must be 500 characters or fewer.", invalid.draftError)
        } finally {
            valid.close()
            blank.close()
            invalid.close()
        }
    }

    @Test
    fun dismissalFailedConsentPrivacyOnlyAndWithdrawalSendNothing() {
        val dismissed = SelectionPath(draft = "synthetic draft")
        dismissed.consentConfirmed = false
        dismissed.holder.capture(
            captureLitxdbSelectIntent(
                trigger = LitxdbSelectTrigger.ExplicitSelection,
                alreadyActive = false,
                visibleQuery = dismissed.draft,
                draftGeneration = 0,
                languageId = 1,
                scopeKey = dismissed.scopeKey,
            ),
        )
        dismissed.dismissTermsPrompt()
        dismissed.drained()

        val failedConsent = SelectionPath(draft = "synthetic draft")
        assertTrue(failedConsent.captureExplicitSelection())
        val blocked = failedConsent.confirmTerms(consentWriteSucceeds = false)
        failedConsent.drained()

        val privacyOnly = SelectionPath(draft = "synthetic draft")
        val privacyCaptured = privacyOnly.holder.capture(
            captureLitxdbSelectIntent(
                trigger = LitxdbSelectTrigger.PrivacyConfirmation,
                alreadyActive = false,
                visibleQuery = privacyOnly.draft,
                draftGeneration = 0,
                languageId = 1,
                scopeKey = privacyOnly.scopeKey,
            ),
        )
        privacyOnly.drained()

        // Withdrawal clears the pending capture, so a confirmation that lands after it cannot search.
        val withdrawn = SelectionPath(draft = "synthetic draft")
        withdrawn.consentConfirmed = true
        withdrawn.holder.capture(
            captureLitxdbSelectIntent(
                trigger = LitxdbSelectTrigger.ExplicitSelection,
                alreadyActive = false,
                visibleQuery = withdrawn.draft,
                draftGeneration = 0,
                languageId = 1,
                scopeKey = withdrawn.scopeKey,
            ),
        )
        withdrawn.holder.clear()
        withdrawn.consentConfirmed = false
        val afterWithdrawal = withdrawn.holder.resolve(withdrawn.state())
        withdrawn.drained()

        try {
            assertTrue("dismissal must not send a request", dismissed.transport.executed.isEmpty())
            assertEquals(LitxdbSelectAction.Blocked, blocked.action)
            assertTrue(failedConsent.transport.executed.isEmpty())
            assertEquals(SearchEngine.Literotica, failedConsent.engine)
            assertFalse("privacy-only confirmation records a local record, not a selection", privacyCaptured)
            assertTrue(privacyOnly.transport.executed.isEmpty())
            assertFalse(privacyOnly.holder.hasPending())
            assertEquals(LitxdbSelectAction.None, afterWithdrawal.action)
            assertTrue(withdrawn.transport.executed.isEmpty())
        } finally {
            dismissed.close()
            failedConsent.close()
            privacyOnly.close()
            withdrawn.close()
        }
    }

    @Test
    fun typingRestorationRecompositionPresetLoadingAndActiveEngineTapsSendNothing() {
        val path = SelectionPath()
        path.consentConfirmed = true
        try {
            path.type("synthetic one")
            path.type("synthetic two")
            // Recomposition re-reads the visible state; reading it may not send anything.
            repeat(3) {
                path.state()
                path.holder.hasPending()
            }
            path.restoreActiveEngine(SearchEngine.LitXdb)
            path.loadLitxdbPreset("synthetic preset")
            // The engine is already active, so the chip is inert.
            assertEquals(LitxdbSelectAction.None, path.selectLitxdb().action)
            path.drained()

            assertEquals("synthetic preset", path.draft)
            assertTrue("none of those events may search", path.transport.executed.isEmpty())
            assertTrue(path.published.isEmpty())
        } finally {
            path.close()
        }
    }

    @Test
    fun switchingBackKeepsTheOfficialProviderStateAndSendsNothing() {
        val path = SelectionPath(draft = "official words")
        path.consentConfirmed = true
        path.sessions = path.sessions.copy(
            perEngine = path.sessions.perEngine + (
                SearchEngine.Literotica to SearchEngineSnapshot(
                    engine = SearchEngine.Literotica,
                    draftQuery = "official words",
                    draftFilters = SearchFilters(hideRead = true),
                )
                ),
        )
        try {
            assertEquals(LitxdbSelectAction.SearchOnce, path.selectLitxdb().action)
            path.drained()
            assertEquals(1, path.transport.searchPosts.size)

            // Typed while LitXDB is active: it belongs to the LitXDB provider only.
            path.type("litxdb only words")
            assertTrue(path.switchTo(SearchEngine.Literotica))
            path.drained()

            assertEquals(SearchEngine.Literotica, path.engine)
            assertEquals("official words", path.draft)
            assertEquals("litxdb only words", path.sessions.snapshot(SearchEngine.LitXdb).draftQuery)
            assertTrue(path.sessions.snapshot(SearchEngine.Literotica).draftFilters.hideRead)
            assertEquals("switching back is not a search", 1, path.transport.executed.size)
            assertEquals(1, path.published.size)
        } finally {
            path.close()
        }
    }

    @Test
    fun aSupersededSelectionNeverReplacesTheCurrentResults() {
        val started = CountDownLatch(1)
        val gate = CountDownLatch(1)
        val path = SelectionPath(draft = "synthetic first", started = started, gate = gate)
        path.consentConfirmed = true
        try {
            val firstRequest = path.pressSearch()
            assertTrue("first search never reached the transport", started.await(5, TimeUnit.SECONDS))

            path.type("synthetic second")
            assertEquals(LitxdbSelectAction.SearchOnce, path.selectLitxdb().action)
            gate.countDown()
            path.drained()

            assertFalse(path.requests.isCurrent(firstRequest))
            assertEquals(1, path.published.size)
            assertEquals("synthetic second", path.published.single().query)
            assertTrue(path.transport.searchPosts.last().body.orEmpty().contains("\"q\":\"synthetic second\""))
        } finally {
            path.close()
        }
    }

    @Test
    fun noSelectionRequestCarriesRetainedFiltersOrIdentityData() {
        val path = SelectionPath(draft = "synthetic draft")
        path.consentConfirmed = true
        // Retained LitXDB options exist, but they are not on screen while the user decides.
        path.litxdbDraftOptions = LitXdbSearchOptions(
            minRating = 4,
            categories = setOf("Synthetic Category"),
            excludedTags = setOf("synthetic-excluded"),
        )
        path.litxdbFiltersVisible = false
        try {
            assertEquals(LitxdbSelectAction.SearchOnce, path.selectLitxdb().action)
            path.drained()

            val body = path.transport.searchPosts.single().body.orEmpty()
            assertEquals(LitXdbSearchOptions(), path.published.single().litxdb)
            assertFalse("hidden retained filters must not travel", body.contains("Synthetic Category"))
            assertFalse(body.contains("synthetic-excluded"))
            listOf("cookie", "authorization", "dob", "birth", "\"age\"").forEach { forbidden ->
                assertFalse("request carried $forbidden", body.lowercase().contains(forbidden))
            }
            assertNull(path.transport.searchPosts.single().body?.takeIf { it.contains("18+") })
        } finally {
            path.close()
        }
    }
}

/** Seeds an earlier LitXDB session so the switch has a destination snapshot to restore. */
private fun SearchEngineSessions.withRetainedLitxdbDraft(draftQuery: String): SearchEngineSessions =
    copy(
        perEngine = perEngine + (
            SearchEngine.LitXdb to SearchEngineSnapshot(
                engine = SearchEngine.LitXdb,
                draftQuery = draftQuery,
            )
            ),
    )
