package com.litapp.litxdb

import com.litapp.core.SearchEnginePreference
import com.litapp.core.SearchEnginePreferenceOption
import com.litapp.core.SearchEngineSessions
import com.litapp.core.SearchEngineSnapshot
import com.litapp.core.cleanedQueryTerms
import com.litapp.core.initialSearchEngineSessions
import com.litapp.core.litxdbSupportsLanguage
import com.litapp.core.onEngineDisabled
import com.litapp.core.recordLastUsed
import com.litapp.core.resolveDefaultEngine
import com.litapp.core.switchEngine
import com.litapp.core.updateDraft
import com.litapp.core.validateLitxdbRequest
import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.SearchEngine
import com.litapp.data.SearchFilters
import com.litapp.data.SearchSort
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
 * Counts what the app would put on the wire at the [LitxdbHttpTransport] boundary. Every request
 * is answered from a fixed synthetic page, so no socket is opened and no user query can leave
 * this test.
 *
 * Logical searches are counted here, above the client. Connection attempts (address fallback,
 * retries, timeouts) live below this interface inside [LitxdbOkHttpTransport] and are covered by
 * [LitxdbOkHttpTransportTest.recoveryReachesTheNextAddressAndSendsExactlyOneRequest]: two connect
 * attempts still produce one HTTP request, so a connect attempt is never another logical search.
 */
private class CountingTransport(
    private val beforeResponse: ((index: Int) -> Unit)? = null,
    private val response: (LitxdbHttpRequest, Int) -> LitxdbHttpResponse = { _, _ ->
        LitxdbHttpResponse(status = 200, body = """{"total":0,"results":[]}""")
    },
) : LitxdbHttpTransport {
    val executed = CopyOnWriteArrayList<LitxdbHttpRequest>()

    override fun execute(request: LitxdbHttpRequest): LitxdbHttpResponse {
        executed.add(request)
        val index = executed.size
        beforeResponse?.invoke(index)
        return response(request, index)
    }

    val searchPosts: List<LitxdbHttpRequest>
        get() = executed.filter { it.method == LitxdbHttpMethod.POST && it.url == "https://litxdb.com/api/search" }
}

private class MemoryTermsStore : LitXdbTermsStore {
    var failWrites: Boolean = false
    private val values = mutableMapOf<String, String>()

    override fun read(scopeKey: String): String? = values[scopeKey]

    override fun write(scopeKey: String, value: String): Boolean {
        if (failWrites) return false
        values[scopeKey] = value
        return true
    }

    override fun clear(scopeKey: String): Boolean {
        values.remove(scopeKey)
        return true
    }
}

/**
 * Test host for the real [LitxdbSelectDispatch]. It mirrors only AppState's field storage and
 * field transitions, and uses the production policies and request pipeline underneath:
 *
 * - capture/resolve/switch/submit sequencing: real [LitxdbSelectDispatch]
 * - consent persistence: real [LitXdbTermsRepository] and [LitXdbTermsPolicy]
 * - age handoff: real [LitxdbAgeHandoffController] with [LocalOnlyLitxdbAgeHandoff]
 * - provider switching: real [SearchEngineSessions], [updateDraft], [switchEngine],
 *   [recordLastUsed], [resolveDefaultEngine] and [onEngineDisabled]
 * - validation: real [validateLitxdbRequest]
 * - request building, single-flight cancellation and publication: real [LitxdbSearchClient],
 *   [buildLitxdbSearchRequest], [StorySearchRequests] and [CountingTransport]
 *
 * AppState's request-result field mapping and Compose state writes stay AppState-only.
 */
private class ProductionSelectHarness(
    initialDraft: String = "",
    initialEngine: SearchEngine = SearchEngine.Literotica,
    consentConfirmed: Boolean = false,
    val transport: CountingTransport = CountingTransport(),
    val scopeKey: String = "guest-local",
    var languageId: Int = 1,
) : AutoCloseable {
    var draft: String = initialDraft
    var advancedDraft: String = initialDraft
    var engine: SearchEngine = initialEngine
    var sessions: SearchEngineSessions = initialSearchEngineSessions()
    var draftGeneration = 0
    var searchEnginePreference = SearchEnginePreference()
    var searchSpec = SearchSpec(engine = initialEngine)
    var searchDraftFilters = SearchFilters()
    var litxdbDraftOptions = LitXdbSearchOptions()
    var litxdbDraftError: String? = null
    var searchDraftError: String? = null
    var searchEngineNotice: String? = null
    var searchEntryFocusRequested = false
    var litxdbTermsPromptVisible = false
    var litxdbTermsMessage: String? = null
    var litxdbWithdrawalFailed = false
    var litxdbFiltersVisible = false
    var searchHasSubmitted = false
    var termsStatus: LitXdbTermsStatus = LitXdbTermsStatus.MISSING
    var availability: LitxdbProviderAvailability = LitxdbProviderAvailability.Disabled(
        LitxdbDisabledReason.ProviderDisabled,
        LITXDB_SELECT_UNAVAILABLE_MESSAGE,
    )

    private var controller: LitxdbAgeHandoffController? = null
    val termsStore = MemoryTermsStore()
    val termsRepository: LitXdbTermsRepository
    val requests = StorySearchRequests()
    val client = LitxdbSearchClient(transport)
    val published = CopyOnWriteArrayList<SearchSpec>()
    val failures = CopyOnWriteArrayList<String>()

    @Volatile
    private var lastDone: CountDownLatch? = null
    var lastRequest: StorySearchRequests.Request? = null
        private set
    lateinit var dispatch: LitxdbSelectDispatch
        private set

    init {
        if (consentConfirmed) {
            termsStore.write(scopeKey, LitXdbTermsPolicy.encode(LitXdbTermsPolicy.accept()))
        }
        termsRepository = LitXdbTermsRepository(termsStore, scopeKey)
        refreshAvailability()
        dispatch = LitxdbSelectDispatch(object : LitxdbSelectDispatch.Host {
            override fun selectionState(): LitxdbSelectState {
                val candidate = SearchSpec(
                    query = cleanedQueryTerms(draft),
                    scope = searchSpec.scope,
                    sort = SearchSort.Title,
                    filters = SearchFilters(),
                    engine = SearchEngine.LitXdb,
                    litxdb = LitXdbSearchOptions(),
                )
                return LitxdbSelectState(
                    alreadyActive = engine == SearchEngine.LitXdb,
                    query = draft,
                    draftGeneration = draftGeneration,
                    languageId = languageId,
                    scopeKey = scopeKey,
                    consentConfirmed = termsStatus == LitXdbTermsStatus.CONFIRMED,
                    providerAvailable = availability is LitxdbProviderAvailability.Available,
                    unavailableMessage = (availability as? LitxdbProviderAvailability.Disabled)?.message,
                    litxdbFiltersVisible = litxdbFiltersVisible,
                    validationError = validateLitxdbRequest(candidate, languageId),
                )
            }

            override fun currentSearchSpec(): SearchSpec = searchSpec
            override fun currentLitxdbDraftOptions(): LitXdbSearchOptions = litxdbDraftOptions
            override fun switchToLitxdb(): Boolean = switchSearchEngineState(SearchEngine.LitXdb)

            override fun applySelectionSearch(spec: SearchSpec, options: LitXdbSearchOptions) {
                draft = spec.query
                advancedDraft = spec.query
                searchDraftFilters = spec.filters
                litxdbDraftOptions = options
                litxdbDraftError = null
                searchDraftError = null
                searchSpec = spec
                submitSearchFromHost()
            }

            override fun restoreVisibleDraft(draft: String) {
                this@ProductionSelectHarness.draft = draft
                advancedDraft = draft
            }

            override fun focusQueryInput() {
                searchEntryFocusRequested = true
            }

            override fun setDraftError(message: String) {
                litxdbDraftError = message
                searchDraftError = message
            }

            override fun setEngineNotice(message: String?) {
                searchEngineNotice = message
            }

            override fun setTermsMessage(message: String?) {
                litxdbTermsMessage = message
            }

            override fun confirmConsent(): Boolean {
                ensureController()
                val confirmed = termsRepository.confirm()
                refreshAvailability()
                return confirmed
            }

            override fun isAgeHandoffReady(): Boolean {
                ensureController()
                val current = controller
                return current != null && current.isActive && !current.isPending
            }

            override fun activateAgeHandoff(): LitxdbActivationOutcome? {
                ensureController()
                return controller?.activateFromExplicitSelection(
                    termsStatus,
                    litxdbSupportsLanguage(languageId),
                )
            }

            override fun finishTermsConfirmation() {
                litxdbTermsPromptVisible = false
                litxdbTermsMessage = null
                litxdbWithdrawalFailed = false
                searchEngineNotice = null
            }
        })
    }

    private fun ensureController() {
        if (controller == null) {
            controller = LitxdbAgeHandoffController(
                initialMechanism = LocalOnlyLitxdbAgeHandoff,
                networkPolicyApproved = true,
                providerEnabled = true,
                scopeKey = scopeKey,
            )
        }
    }

    private fun refreshAvailability() {
        val raw = termsStore.read(scopeKey)
        var status = LitXdbTermsPolicy.status(raw)
        if (!termsRepository.isAllowed && status == LitXdbTermsStatus.CONFIRMED) {
            status = LitXdbTermsStatus.MISSING
        }
        termsStatus = status
        availability = litxdbProviderAvailability(
            termsStatus = status,
            mode = controller?.lastMechanismMode ?: LocalOnlyLitxdbAgeHandoff.mode,
            networkPolicyApproved = true,
            providerEnabled = true,
            languageSupported = litxdbSupportsLanguage(languageId),
        )
    }

    fun type(text: String) {
        dispatch.clearIntent()
        draftGeneration += 1
        draft = text
        advancedDraft = text
    }

    /** AppState.submitSearch: the Search button sends the current draft deliberately. */
    fun pressSearch(): StorySearchRequests.Request {
        dispatch.clearIntent()
        val query = cleanedQueryTerms(draft)
        draft = query
        advancedDraft = query
        searchSpec = searchSpec.copy(query = query)
        searchHasSubmitted = true
        return requestSearch()
    }

    private fun submitSearchFromHost() {
        val query = cleanedQueryTerms(draft)
        draft = query
        advancedDraft = query
        searchSpec = searchSpec.copy(query = query)
        searchHasSubmitted = true
        requestSearch()
    }

    private fun requestSearch(): StorySearchRequests.Request {
        val spec = searchSpec.copy(query = cleanedQueryTerms(searchSpec.query))
        if (spec != searchSpec) searchSpec = spec
        check(spec.engine == SearchEngine.LitXdb) { "host harness models LitXDB search only" }
        val done = CountDownLatch(1)
        lastDone = done
        val request = requests.submit(
            spec = spec,
            search = { client.search(spec.query, spec.litxdb, page = 0) },
            onResult = { outcome ->
                if (outcome is LitxdbClientOutcome.Success) {
                    published.add(spec)
                } else {
                    failures.add(outcome.toString())
                }
                done.countDown()
            },
            onFailure = { error ->
                failures.add(error::class.java.simpleName)
                done.countDown()
            },
        )
        lastRequest = request
        return request
    }

    fun drained() {
        val done = lastDone ?: return
        assertTrue("dispatch did not finish", done.await(5, TimeUnit.SECONDS))
    }

    fun requestTermsPrompt() {
        dispatch.clearIntent()
        litxdbTermsPromptVisible = true
        litxdbTermsMessage = null
    }

    fun dismissTermsPrompt() {
        dispatch.clearIntent()
        litxdbTermsPromptVisible = false
        litxdbTermsMessage = null
    }

    fun switchToOfficial(): Boolean = switchSearchEngineState(SearchEngine.Literotica)

    private fun switchSearchEngineState(target: SearchEngine): Boolean {
        val current = SearchEngineSnapshot(
            engine = engine,
            draftQuery = draft,
            draftFilters = searchDraftFilters,
            draftLitxdbOptions = litxdbDraftOptions,
            committedSpec = if (searchHasSubmitted) searchSpec else null,
            hasSubmitted = searchHasSubmitted,
        )
        val updatedSessions = updateDraft(
            sessions,
            draftQuery = draft,
            draftFilters = searchDraftFilters,
            draftLitxdbOptions = litxdbDraftOptions,
        ).let { state ->
            state.copy(perEngine = state.perEngine + (engine to current), active = engine)
        }
        val available = availability is LitxdbProviderAvailability.Available
        val switched = switchEngine(updatedSessions, target, draft, available)
        if (!switched.accepted) {
            dispatch.clearIntent()
            searchEngineNotice = LITXDB_SELECT_UNAVAILABLE_MESSAGE
            return false
        }
        sessions = switched.sessions
        applySearchEngineSnapshot(switched.sessions.snapshot(target))
        searchEngineNotice = if (switched.copiedTypedKeywordsOnly) {
            "Only your typed keywords were copied."
        } else null
        searchEnginePreference = recordLastUsed(searchEnginePreference, target, available)
        return true
    }

    private fun applySearchEngineSnapshot(snapshot: SearchEngineSnapshot) {
        dispatch.clearIntent()
        requests.cancel()
        client.cancelActive()
        engine = snapshot.engine
        draft = snapshot.draftQuery
        advancedDraft = snapshot.draftQuery
        searchDraftFilters = if (snapshot.engine == SearchEngine.LitXdb) {
            SearchFilters(hideRead = snapshot.draftFilters.hideRead)
        } else {
            snapshot.draftFilters
        }
        litxdbDraftOptions = snapshot.draftLitxdbOptions
        litxdbDraftError = null
        searchHasSubmitted = snapshot.hasSubmitted
        val committed = snapshot.committedSpec
        searchSpec = if (snapshot.hasSubmitted && committed != null) {
            committed.copy(engine = snapshot.engine)
        } else {
            SearchSpec(
                query = snapshot.draftQuery,
                engine = snapshot.engine,
                litxdb = if (snapshot.engine == SearchEngine.LitXdb) snapshot.draftLitxdbOptions else LitXdbSearchOptions(),
                filters = searchDraftFilters,
            )
        }
        if (snapshot.engine == SearchEngine.LitXdb) refreshAvailability()
    }

    /** AppState.restoreLitxdbState: startup or preference restore picks an engine, never a search. */
    fun restoreActiveEngine(target: SearchEngine) {
        dispatch.clearIntent()
        val decision = resolveDefaultEngine(
            SearchEnginePreference(SearchEnginePreferenceOption.RememberLastUsed, target),
            availability is LitxdbProviderAvailability.Available,
        )
        engine = decision.engine
        if (decision.engine == SearchEngine.LitXdb &&
            availability is LitxdbProviderAvailability.Available
        ) {
            ensureController()
            controller?.restore(termsStatus, litxdbSupportsLanguage(languageId))
        }
        sessions = SearchEngineSessions(
            active = decision.engine,
            perEngine = mapOf(decision.engine to SearchEngineSnapshot(engine = decision.engine)),
        )
        if (decision.engine == SearchEngine.LitXdb) {
            searchDraftFilters = SearchFilters(hideRead = searchDraftFilters.hideRead)
        }
        searchSpec = searchSpec.copy(
            engine = decision.engine,
            litxdb = if (decision.engine == SearchEngine.LitXdb) litxdbDraftOptions else LitXdbSearchOptions(),
            filters = if (decision.engine == SearchEngine.LitXdb) searchDraftFilters else searchSpec.filters,
        )
        searchEngineNotice = if (decision.fellBackToOfficial) decision.explanation else null
    }

    /** AppState.applySavedSearch for a LitXDB preset: a draft only, never a search. */
    fun applySavedLitxdbPreset(query: String, options: LitXdbSearchOptions = LitXdbSearchOptions()) {
        dispatch.clearIntent()
        if (engine != SearchEngine.LitXdb) {
            check(switchSearchEngineState(SearchEngine.LitXdb))
        }
        val cleaned = cleanedQueryTerms(query)
        draft = cleaned
        advancedDraft = cleaned
        litxdbDraftOptions = options
        searchDraftError = null
        litxdbDraftError = null
        searchSpec = SearchSpec(query = cleaned, engine = SearchEngine.LitXdb, litxdb = options)
        searchHasSubmitted = false
        searchEngineNotice = null
    }

    fun withdrawLitxdbTerms(): Boolean {
        ensureController()
        dispatch.clearIntent()
        val outcome = termsRepository.withdrawOutcome()
        controller?.withdraw()
        refreshAvailability()
        disableLitxdbProviderState()
        litxdbWithdrawalFailed = outcome == LitXdbWithdrawalOutcome.UNSAVED
        if (outcome == LitXdbWithdrawalOutcome.CLEARED) searchEngineNotice = null
        litxdbTermsMessage = when (outcome) {
            LitXdbWithdrawalOutcome.CLEARED -> "18+ confirmation withdrawn."
            LitXdbWithdrawalOutcome.REPLACED ->
                "18+ confirmation withdrawn. A disabled record stays on this device because it couldn't be erased."
            LitXdbWithdrawalOutcome.UNSAVED -> "Couldn't clear your 18+ confirmation. Retry."
        }
        return outcome == LitXdbWithdrawalOutcome.CLEARED
    }

    private fun disableLitxdbProviderState() {
        val wasLitxdbActive = engine == SearchEngine.LitXdb || searchSpec.engine == SearchEngine.LitXdb
        val handoff = controller
        if (handoff != null && handoff.isActive) handoff.deactivate()
        val outcome = onEngineDisabled(sessions, 0L)
        sessions = outcome.sessions
        litxdbDraftOptions = LitXdbSearchOptions()
        litxdbDraftError = null
        if (wasLitxdbActive) {
            requests.cancel()
            client.cancelActive()
            applySearchEngineSnapshot(outcome.sessions.snapshot(SearchEngine.Literotica))
        } else {
            engine = SearchEngine.Literotica
            searchSpec = searchSpec.copy(engine = SearchEngine.Literotica, litxdb = LitXdbSearchOptions())
        }
    }

    override fun close() {
        requests.close()
    }
}

class LitxdbSelectDispatchIntegrationTest {

    @Test
    fun aDeliberateValidSelectionPutsExactlyOneLogicalSearchOnTheWire() {
        val path = ProductionSelectHarness(
            initialDraft = "  synthetic draft , ",
            consentConfirmed = true,
        )
        path.sessions = path.sessions.withLitxdbSnapshot("retained litxdb draft")
        try {
            assertTrue(path.dispatch.selectLitxdb())
            path.drained()

            assertEquals(1, path.transport.executed.size)
            assertEquals(1, path.transport.searchPosts.size)
            assertEquals(1, path.published.size)
            assertEquals(SearchEngine.LitXdb, path.engine)
            assertEquals("synthetic draft", path.draft)
            assertEquals("synthetic draft", path.published.single().query)
            assertEquals(SearchEngine.LitXdb, path.published.single().engine)
            assertTrue(path.transport.searchPosts.single().body.orEmpty().contains("\"q\":\"synthetic draft\""))
        } finally {
            path.close()
        }
    }

    @Test
    fun aFirstTimeConfirmationSearchesOnceOnlyForAValidNonblankDraft() {
        val valid = ProductionSelectHarness(initialDraft = "synthetic draft")
        val blank = ProductionSelectHarness(initialDraft = "")
        val invalid = ProductionSelectHarness(initialDraft = "synthetic " + "x".repeat(500))
        try {
            listOf(valid, blank, invalid).forEach { path ->
                assertFalse(path.termsStatus == LitXdbTermsStatus.CONFIRMED)
                assertTrue(path.dispatch.capture(LitxdbSelectTrigger.ExplicitSelection))
                path.litxdbTermsPromptVisible = true
                assertTrue(path.dispatch.confirmTerms())
                path.drained()
            }

            assertEquals(LitXdbTermsStatus.CONFIRMED, valid.termsStatus)
            assertEquals(1, valid.transport.searchPosts.size)
            assertEquals(1, valid.published.size)
            assertEquals("synthetic draft", valid.published.single().query)
            assertEquals(SearchEngine.LitXdb, valid.engine)
            assertFalse(valid.litxdbTermsPromptVisible)

            assertEquals(LitXdbTermsStatus.CONFIRMED, blank.termsStatus)
            assertEquals(SearchEngine.LitXdb, blank.engine)
            assertEquals("", blank.draft)
            assertTrue(blank.transport.executed.isEmpty())
            assertTrue(blank.published.isEmpty())

            assertEquals(LitXdbTermsStatus.CONFIRMED, invalid.termsStatus)
            assertEquals(SearchEngine.LitXdb, invalid.engine)
            assertEquals("synthetic " + "x".repeat(500), invalid.draft)
            assertEquals("Search query must be 500 characters or fewer.", invalid.litxdbDraftError)
            assertEquals("Search query must be 500 characters or fewer.", invalid.searchDraftError)
            assertTrue(invalid.transport.executed.isEmpty())
            assertTrue(invalid.published.isEmpty())
        } finally {
            valid.close()
            blank.close()
            invalid.close()
        }
    }

    @Test
    fun blankAndInvalidSelectionsSwitchWithoutSendingAndKeepTheVisibleText() {
        val tooLong = "synthetic " + "x".repeat(500)
        val blank = ProductionSelectHarness(initialDraft = "", consentConfirmed = true)
        blank.sessions = blank.sessions.withLitxdbSnapshot("retained litxdb draft")
        val invalid = ProductionSelectHarness(initialDraft = tooLong, consentConfirmed = true)
        invalid.sessions = invalid.sessions.withLitxdbSnapshot("retained litxdb draft")
        try {
            assertTrue(blank.dispatch.selectLitxdb())
            assertTrue(invalid.dispatch.selectLitxdb())
            blank.drained()
            invalid.drained()

            assertEquals(SearchEngine.LitXdb, blank.engine)
            assertEquals("", blank.draft)
            assertEquals("", blank.advancedDraft)
            assertTrue("the blank switch leaves the field ready to edit", blank.searchEntryFocusRequested)
            assertTrue(blank.transport.executed.isEmpty())
            assertTrue(blank.published.isEmpty())

            assertEquals(SearchEngine.LitXdb, invalid.engine)
            assertEquals(tooLong, invalid.draft)
            assertEquals(tooLong, invalid.advancedDraft)
            assertEquals("Search query must be 500 characters or fewer.", invalid.litxdbDraftError)
            assertEquals("Search query must be 500 characters or fewer.", invalid.searchDraftError)
            assertTrue(invalid.searchEntryFocusRequested)
            assertTrue(invalid.transport.executed.isEmpty())
            assertTrue(invalid.published.isEmpty())
        } finally {
            blank.close()
            invalid.close()
        }
    }

    @Test
    fun privacyOnlyConfirmationDismissalFailedConsentAndWithdrawalSendNothing() {
        val privacy = ProductionSelectHarness(initialDraft = "synthetic draft")
        privacy.requestTermsPrompt()
        try {
            assertTrue(privacy.dispatch.confirmTerms())
            privacy.drained()

            assertEquals(LitXdbTermsStatus.CONFIRMED, privacy.termsStatus)
            assertEquals(SearchEngine.Literotica, privacy.engine)
            assertFalse(privacy.litxdbTermsPromptVisible)
            assertTrue(privacy.transport.executed.isEmpty())
            assertTrue(privacy.published.isEmpty())
        } finally {
            privacy.close()
        }

        val dismissed = ProductionSelectHarness(initialDraft = "synthetic draft")
        try {
            assertTrue(dismissed.dispatch.capture(LitxdbSelectTrigger.ExplicitSelection))
            dismissed.dismissTermsPrompt()
            assertFalse(dismissed.dispatch.hasPending())
            dismissed.drained()

            assertTrue(dismissed.transport.executed.isEmpty())
        } finally {
            dismissed.close()
        }

        val failed = ProductionSelectHarness(initialDraft = "synthetic draft")
        failed.termsStore.failWrites = true
        try {
            assertTrue(failed.dispatch.capture(LitxdbSelectTrigger.ExplicitSelection))
            assertFalse(failed.dispatch.confirmTerms())
            failed.drained()

            assertEquals(LITXDB_SELECT_CONSENT_FAILED_MESSAGE, failed.litxdbTermsMessage)
            assertEquals(SearchEngine.Literotica, failed.engine)
            assertTrue(failed.dispatch.hasPending())
            assertTrue(failed.transport.executed.isEmpty())
        } finally {
            failed.close()
        }

        val withdrawn = ProductionSelectHarness(
            initialDraft = "synthetic draft",
            consentConfirmed = true,
        )
        withdrawn.restoreActiveEngine(SearchEngine.LitXdb)
        assertTrue(withdrawn.dispatch.capture(LitxdbSelectTrigger.ExplicitSelection))
        try {
            assertTrue(withdrawn.withdrawLitxdbTerms())
            assertFalse(withdrawn.dispatch.hasPending())
            withdrawn.drained()

            assertEquals(SearchEngine.Literotica, withdrawn.engine)
            assertTrue(withdrawn.transport.executed.isEmpty())
            assertTrue(withdrawn.published.isEmpty())

            // A late confirmation delivery after withdrawal has no captured selection.
            assertTrue(withdrawn.dispatch.confirmTerms())
            withdrawn.drained()
            assertTrue(withdrawn.transport.executed.isEmpty())
        } finally {
            withdrawn.close()
        }
    }

    @Test
    fun rapidInteractionDuplicatesSendOnlyOneLogicalSearch() {
        val chip = ProductionSelectHarness(
            initialDraft = "synthetic draft",
            consentConfirmed = true,
        )
        try {
            assertTrue(chip.dispatch.selectLitxdb())
            // The engine is now active, so a rapid second chip tap is inert.
            assertTrue(chip.dispatch.selectLitxdb())
            chip.drained()

            assertEquals(1, chip.transport.searchPosts.size)
            assertEquals(1, chip.published.size)
        } finally {
            chip.close()
        }

        val dialog = ProductionSelectHarness(
            initialDraft = "synthetic draft",
            consentConfirmed = true,
        )
        try {
            assertTrue(dialog.dispatch.capture(LitxdbSelectTrigger.ExplicitSelection))
            assertFalse(
                "a second capture while one is pending is refused",
                dialog.dispatch.capture(LitxdbSelectTrigger.ExplicitSelection),
            )
            // Two affirmative deliveries for one capture still run once.
            assertTrue(dialog.dispatch.confirmTerms())
            assertTrue(dialog.dispatch.confirmTerms())
            dialog.drained()

            assertEquals(1, dialog.transport.searchPosts.size)
            assertEquals(1, dialog.published.size)
            assertEquals(SearchEngine.LitXdb, dialog.engine)
        } finally {
            dialog.close()
        }
    }

    @Test
    fun typingRestorationRecompositionPresetLoadingAndActiveEngineTapsSendNothing() {
        val path = ProductionSelectHarness(initialDraft = "", consentConfirmed = true)
        try {
            path.type("synthetic one")
            path.type("synthetic two")
            repeat(3) {
                assertFalse(path.dispatch.hasPending())
                assertEquals(SearchEngine.Literotica, path.engine)
            }
            path.restoreActiveEngine(SearchEngine.LitXdb)
            path.applySavedLitxdbPreset("synthetic preset")
            assertTrue(path.dispatch.selectLitxdb())
            path.drained()

            assertEquals(SearchEngine.LitXdb, path.engine)
            assertEquals("synthetic preset", path.draft)
            assertTrue("typing, restore, preset and active taps may not search", path.transport.executed.isEmpty())
            assertTrue(path.published.isEmpty())
        } finally {
            path.close()
        }
    }

    @Test
    fun recreationNeverReplaysAPendingSelection() {
        val before = ProductionSelectHarness(initialDraft = "synthetic draft", consentConfirmed = true)
        try {
            assertTrue(before.dispatch.capture(LitxdbSelectTrigger.ExplicitSelection))
            val after = ProductionSelectHarness(initialDraft = "synthetic draft", consentConfirmed = true)
            try {
                assertFalse(after.dispatch.hasPending())
                after.restoreActiveEngine(SearchEngine.LitXdb)
                after.dispatch.selectLitxdb()
                after.drained()

                assertTrue(after.transport.executed.isEmpty())
                assertTrue(after.published.isEmpty())
                assertTrue(before.transport.executed.isEmpty())
            } finally {
                after.close()
            }
        } finally {
            before.close()
        }
    }

    @Test
    fun switchingBackRestoresTheOfficialProviderStateWithoutSearching() {
        val path = ProductionSelectHarness(
            initialDraft = "official words",
            consentConfirmed = true,
        )
        path.searchDraftFilters = SearchFilters(hideRead = true)
        path.searchSpec = SearchSpec(query = "official words", filters = SearchFilters(hideRead = true))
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
            assertTrue(path.dispatch.selectLitxdb())
            path.drained()
            assertEquals(1, path.transport.searchPosts.size)

            path.type("litxdb only words")
            assertTrue(path.switchToOfficial())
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
    fun aSupersededSelectionNeverReplacesNewerResults() {
        val firstStarted = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val transport = CountingTransport(
            beforeResponse = { index ->
                if (index == 1) {
                    firstStarted.countDown()
                    try {
                        releaseFirst.await(5, TimeUnit.SECONDS)
                    } catch (_: InterruptedException) {
                        // Model a stale response that still returns after being superseded.
                    }
                }
            },
        )
        val path = ProductionSelectHarness(
            initialDraft = "synthetic first",
            consentConfirmed = true,
            transport = transport,
        )
        try {
            assertTrue(path.dispatch.selectLitxdb())
            assertTrue("first search never reached the transport", firstStarted.await(5, TimeUnit.SECONDS))
            val firstRequest = path.lastRequest ?: error("missing first request")

            path.type("synthetic second")
            val secondRequest = path.pressSearch()
            releaseFirst.countDown()
            path.drained()

            assertFalse(path.requests.isCurrent(firstRequest))
            assertTrue(path.requests.isCurrent(secondRequest))
            assertEquals(1, path.published.size)
            assertEquals("synthetic second", path.published.single().query)
            assertEquals(2, path.transport.searchPosts.size)
            assertTrue(path.transport.searchPosts.last().body.orEmpty().contains("\"q\":\"synthetic second\""))
        } finally {
            releaseFirst.countDown()
            path.close()
        }
    }

    @Test
    fun noSelectionRequestCarriesRetainedFiltersOrIdentityData() {
        val path = ProductionSelectHarness(initialDraft = "synthetic draft", consentConfirmed = true)
        path.litxdbDraftOptions = LitXdbSearchOptions(
            minRating = 4,
            categories = setOf("Synthetic Category"),
            excludedTags = setOf("synthetic-excluded"),
        )
        path.litxdbFiltersVisible = false
        try {
            assertTrue(path.dispatch.selectLitxdb())
            path.drained()

            assertEquals(1, path.transport.searchPosts.size)
            val request = path.transport.searchPosts.single()
            val body = request.body.orEmpty()
            assertEquals(LitXdbSearchOptions(), path.published.single().litxdb)
            assertEquals("https://litxdb.com/api/search", request.url)
            assertFalse("hidden retained filters must not travel", body.contains("Synthetic Category"))
            assertFalse(body.contains("synthetic-excluded"))
            listOf("cookie", "authorization", "dob", "birth", "\"age\"", "18+", "guest-local", "scope").forEach { forbidden ->
                assertFalse("request carried $forbidden", body.lowercase().contains(forbidden))
            }
            assertNull(request.body?.takeIf { it.contains("18+") })
        } finally {
            path.close()
        }
    }

    @Test
    fun failedConsentWriteKeepsTheCapturedSelectionAndRetrySendsOneSearch() {
        val path = ProductionSelectHarness(initialDraft = "synthetic draft")
        path.termsStore.failWrites = true
        try {
            assertTrue(path.dispatch.capture(LitxdbSelectTrigger.ExplicitSelection))
            path.litxdbTermsPromptVisible = true
            assertFalse(path.dispatch.confirmTerms())
            assertEquals(LITXDB_SELECT_CONSENT_FAILED_MESSAGE, path.litxdbTermsMessage)
            assertTrue(path.dispatch.hasPending())
            assertEquals(LitXdbTermsStatus.MISSING, path.termsStatus)
            assertTrue(path.transport.executed.isEmpty())

            path.termsStore.failWrites = false
            assertTrue(path.dispatch.confirmTerms())
            path.drained()

            assertEquals(LitXdbTermsStatus.CONFIRMED, path.termsStatus)
            assertFalse(path.litxdbTermsPromptVisible)
            assertEquals(SearchEngine.LitXdb, path.engine)
            assertEquals(1, path.transport.searchPosts.size)
            assertEquals(1, path.published.size)
            assertEquals("synthetic draft", path.published.single().query)
        } finally {
            path.close()
        }
    }

    @Test
    fun oneFailureIsOneLogicalSearchAndConnectionFallbackStaysBelowTheTransportBoundary() {
        val transport = CountingTransport(
            response = { _, _ ->
                LitxdbHttpResponse(status = 0, error = LitxdbErrorCode.DNS_FAILURE)
            },
        )
        val path = ProductionSelectHarness(
            initialDraft = "synthetic draft",
            consentConfirmed = true,
            transport = transport,
        )
        try {
            assertTrue(path.dispatch.selectLitxdb())
            path.drained()

            assertEquals("one deliberate selection is one logical client call", 1, transport.executed.size)
            assertEquals(1, transport.searchPosts.size)
            assertEquals(1, path.failures.size)
            assertTrue(path.published.isEmpty())
        } finally {
            path.close()
        }
    }
}

/** Seeds an earlier LitXDB session so the switch has a destination snapshot to restore. */
private fun SearchEngineSessions.withLitxdbSnapshot(draftQuery: String): SearchEngineSessions =
    copy(
        perEngine = perEngine + (
            SearchEngine.LitXdb to SearchEngineSnapshot(
                engine = SearchEngine.LitXdb,
                draftQuery = draftQuery,
            )
            ),
    )
