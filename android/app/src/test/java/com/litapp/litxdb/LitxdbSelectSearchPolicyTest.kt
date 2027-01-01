package com.litapp.litxdb

import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.SearchEngine
import com.litapp.data.SearchFilters
import com.litapp.data.SearchSpec
import com.litapp.core.initialSearchEngineSessions
import com.litapp.core.switchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Synthetic stand-in for the AppState surface around LX67: the visible draft, the engine
 * chip, the local confirmation and the search path. It counts switches and searches
 * instead of touching a transport, so each exact request count below is asserted purely.
 */
private class FakeSearchSurface(
    var query: String = "",
    var languageId: Int = 1,
    var scopeKey: String = "guest-local-a",
) {
    var engineIsLitxdb = false
    var draftGeneration = 0
    var consentConfirmed = false
    var consentSaveSucceeds = true
    var providerAvailable = true
    var unavailableMessage: String? = null
    var litxdbFiltersVisible = false
    var validationError: String? = null
    var searches = 0
    var switches = 0
    val holder = LitxdbSelectIntentHolder()

    fun state(): LitxdbSelectState = LitxdbSelectState(
        alreadyActive = engineIsLitxdb,
        query = query,
        draftGeneration = draftGeneration,
        languageId = languageId,
        scopeKey = scopeKey,
        consentConfirmed = consentConfirmed,
        providerAvailable = providerAvailable,
        unavailableMessage = unavailableMessage,
        litxdbFiltersVisible = litxdbFiltersVisible,
        validationError = validationError,
    )

    fun capture(trigger: LitxdbSelectTrigger = LitxdbSelectTrigger.ExplicitSelection): Boolean =
        holder.capture(
            captureLitxdbSelectIntent(
                trigger = trigger,
                alreadyActive = engineIsLitxdb,
                visibleQuery = query,
                draftGeneration = draftGeneration,
                languageId = languageId,
                scopeKey = scopeKey,
            ),
        )

    /** Models the affirmative dialog: write the local record, then resolve the intent once. */
    fun confirm(): LitxdbSelectOutcome {
        if (consentSaveSucceeds) consentConfirmed = true
        val outcome = holder.resolve(state())
        if (outcome.action == LitxdbSelectAction.SwitchOnly ||
            outcome.action == LitxdbSelectAction.SearchOnce
        ) {
            engineIsLitxdb = true
            switches += 1
        }
        if (outcome.action == LitxdbSelectAction.SearchOnce) searches += 1
        return outcome
    }

    /** One explicit chip tap when the local confirmation already exists. */
    fun select(): LitxdbSelectOutcome {
        capture(LitxdbSelectTrigger.ExplicitSelection)
        return confirm()
    }

    fun type(text: String) {
        query = text
        draftGeneration += 1
        holder.clear()
    }

    fun switchToLiterotica() {
        engineIsLitxdb = false
        holder.clear()
    }

    fun withdraw() {
        consentConfirmed = false
        holder.clear()
    }
}

class LitxdbSelectSearchPolicyTest {
    @Test
    fun firstSelectionWithVisibleQuerySendsItOnceAfterTheConsentWriteSucceeds() {
        val surface = FakeSearchSurface(query = "  quiet sea , , ")
        assertTrue(surface.capture())

        val outcome = surface.confirm()

        assertEquals(LitxdbSelectAction.SearchOnce, outcome.action)
        assertEquals("quiet sea", outcome.query)
        assertEquals(1, surface.searches)
        assertEquals(1, surface.switches)
        assertTrue(surface.engineIsLitxdb)
        assertNull(outcome.message)
    }

    @Test
    fun blankVisibleQueryActivatesWithoutSending() {
        listOf("", "   ", ", ,").forEach { blank ->
            val surface = FakeSearchSurface(query = blank)
            assertTrue(surface.capture())

            val outcome = surface.confirm()

            assertEquals(LitxdbSelectAction.SwitchOnly, outcome.action)
            assertEquals("", outcome.query)
            assertEquals(0, surface.searches)
            assertEquals(1, surface.switches)
            assertTrue(surface.engineIsLitxdb)
        }
    }

    @Test
    fun everyExplicitSwitchBackIntoLitxdbSendsExactlyOneSearch() {
        val surface = FakeSearchSurface(query = "lighthouse")

        surface.select()
        surface.switchToLiterotica()
        surface.select()

        assertEquals(2, surface.searches)
        assertEquals(2, surface.switches)
    }

    @Test
    fun tappingTheActiveEngineIsANoOp() {
        val surface = FakeSearchSurface(query = "lighthouse")
        surface.select()
        assertEquals(1, surface.searches)

        val outcome = surface.select()

        assertEquals(LitxdbSelectAction.None, outcome.action)
        assertEquals(1, surface.searches)
        assertEquals(1, surface.switches)
    }

    @Test
    fun doubleTapOnTheAffirmativeActionSendsOneSearch() {
        val surface = FakeSearchSurface(query = "lighthouse")
        assertTrue(surface.capture())

        assertEquals(LitxdbSelectAction.SearchOnce, surface.confirm().action)
        // The second tap arrives after the first consumed the capture.
        assertEquals(LitxdbSelectAction.None, surface.confirm().action)

        assertEquals(1, surface.searches)
        assertEquals(1, surface.switches)
    }

    @Test
    fun secondCaptureIsRefusedWhileOneIsPending() {
        val surface = FakeSearchSurface(query = "lighthouse")

        assertTrue(surface.capture())
        assertFalse(surface.capture())
        assertTrue(surface.holder.hasPending())

        assertEquals(LitxdbSelectAction.SearchOnce, surface.confirm().action)
        assertEquals(1, surface.searches)
    }

    @Test
    fun privacyConfirmationRecordsOnlyAndNeverCaptures() {
        val surface = FakeSearchSurface(query = "lighthouse")

        assertFalse(surface.capture(LitxdbSelectTrigger.PrivacyConfirmation))
        assertFalse(surface.holder.hasPending())
        val outcome = surface.confirm()

        assertEquals(LitxdbSelectAction.None, outcome.action)
        assertEquals("", outcome.query)
        assertEquals(0, surface.searches)
        assertEquals(0, surface.switches)
        assertFalse(surface.engineIsLitxdb)
    }

    @Test
    fun passiveEventsNeverCaptureOrSend() {
        val surface = FakeSearchSurface(query = "lighthouse")

        assertFalse(surface.capture(LitxdbSelectTrigger.Passive))
        assertEquals(LitxdbSelectAction.None, surface.confirm().action)
        assertEquals(0, surface.searches)
        assertEquals(0, surface.switches)

        // A later deliberate selection still works: the passive events left nothing behind.
        assertTrue(surface.capture())
    }

    @Test
    fun aResolverWithoutACaptureSendsNothing() {
        val surface = FakeSearchSurface(query = "lighthouse")
        surface.consentConfirmed = true

        val outcome = surface.holder.resolve(surface.state())

        assertEquals(LitxdbSelectAction.None, outcome.action)
        assertEquals(0, surface.searches)
        assertEquals(0, surface.switches)
    }

    @Test
    fun editingTheDraftDropsThePendingIntent() {
        val surface = FakeSearchSurface(query = "sea")
        surface.capture()

        surface.type("seaside")

        val outcome = surface.confirm()
        assertEquals(LitxdbSelectAction.None, outcome.action)
        assertEquals("", outcome.query)
        assertEquals(0, surface.searches)
        assertEquals(0, surface.switches)

        // The policy also drops a capture whose visible text changed without the caller clearing it.
        val unannounced = FakeSearchSurface(query = "sea")
        unannounced.capture()
        unannounced.query = "seaside"
        assertEquals(LitxdbSelectAction.None, unannounced.confirm().action)
        assertEquals(0, unannounced.searches)
    }

    @Test
    fun aReplacedDraftGenerationDropsThePendingIntentEvenWithTheSameText() {
        val surface = FakeSearchSurface(query = "sea")
        surface.capture()

        surface.draftGeneration += 1

        assertEquals(LitxdbSelectAction.None, surface.confirm().action)
        assertEquals(0, surface.searches)
    }

    @Test
    fun accountOrLanguageChangeDropsThePendingIntent() {
        val scopeChange = FakeSearchSurface(query = "sea")
        scopeChange.capture()
        scopeChange.scopeKey = "member-42"
        assertEquals(LitxdbSelectAction.None, scopeChange.confirm().action)
        assertEquals(0, scopeChange.searches)

        val languageChange = FakeSearchSurface(query = "sea")
        languageChange.capture()
        languageChange.languageId = 2
        assertEquals(LitxdbSelectAction.None, languageChange.confirm().action)
        assertEquals(0, languageChange.searches)
    }

    @Test
    fun unsupportedLanguageBlocksWithoutSwitchingOrSending() {
        val surface = FakeSearchSurface(query = "sea", languageId = 2)
        assertTrue(surface.capture())

        val outcome = surface.confirm()

        assertEquals(LitxdbSelectAction.Blocked, outcome.action)
        assertTrue(outcome.message.orEmpty().contains("English"))
        assertFalse(outcome.retryAvailable)
        assertEquals(0, surface.searches)
        assertEquals(0, surface.switches)
        assertFalse(surface.engineIsLitxdb)
    }

    @Test
    fun providerUnavailableBlocksInsteadOfSwitching() {
        val surface = FakeSearchSurface(query = "sea")
        surface.providerAvailable = false
        surface.unavailableMessage = "LitXDB is currently unavailable."
        assertTrue(surface.capture())

        val outcome = surface.confirm()

        assertEquals(LitxdbSelectAction.Blocked, outcome.action)
        assertEquals("LitXDB is currently unavailable.", outcome.message)
        assertEquals(0, surface.searches)
        assertEquals(0, surface.switches)
    }

    @Test
    fun withdrawalInFlightDropsTheIntentAndSendsNothing() {
        val surface = FakeSearchSurface(query = "sea")
        surface.capture()

        surface.withdraw()

        val outcome = surface.confirm()
        assertEquals(LitxdbSelectAction.None, outcome.action)
        assertFalse(surface.holder.hasPending())
        assertEquals(0, surface.searches)
        assertEquals(0, surface.switches)
        assertFalse(surface.engineIsLitxdb)
    }

    @Test
    fun aWithdrawnConsentThatIsNotRestoredBlocksWithRetryAndNoRequest() {
        val surface = FakeSearchSurface(query = "sea")
        surface.consentSaveSucceeds = false
        assertTrue(surface.capture())

        val blocked = surface.confirm()

        assertEquals(LitxdbSelectAction.Blocked, blocked.action)
        assertEquals(LITXDB_SELECT_CONSENT_FAILED_MESSAGE, blocked.message)
        assertTrue(blocked.retryAvailable)
        assertEquals(0, surface.searches)
        assertEquals(0, surface.switches)
        assertFalse(surface.engineIsLitxdb)

        // The retry keeps the same captured search and sends it once storage recovers.
        surface.consentSaveSucceeds = true
        val retried = surface.confirm()

        assertEquals(LitxdbSelectAction.SearchOnce, retried.action)
        assertEquals("sea", retried.query)
        assertEquals(1, surface.searches)
        assertEquals(1, surface.switches)
    }

    @Test
    fun anInvalidVisibleDraftSwitchesWithoutSending() {
        val surface = FakeSearchSurface(query = "sea")
        surface.validationError = "Search query must be 500 characters or fewer."
        assertTrue(surface.capture())

        val outcome = surface.confirm()

        assertEquals(LitxdbSelectAction.SwitchOnly, outcome.action)
        assertEquals("Search query must be 500 characters or fewer.", outcome.message)
        assertEquals(0, surface.searches)
        assertEquals(1, surface.switches)
    }

    @Test
    fun one_shot_request_uses_the_visible_source_draft_not_the_destination_snapshot() {
        val source = initialSearchEngineSessions().let { sessions ->
            val official = sessions.snapshot(SearchEngine.Literotica).copy(draftQuery = "quiet sea")
            sessions.copy(perEngine = sessions.perEngine + (SearchEngine.Literotica to official))
        }
        val firstLitxdb = switchEngine(source, SearchEngine.LitXdb, "quiet sea", litxdbAvailable = true).sessions
        val staleDestination = firstLitxdb.copy(
            perEngine = firstLitxdb.perEngine + (
                SearchEngine.LitXdb to firstLitxdb.snapshot(SearchEngine.LitXdb).copy(draftQuery = "old litxdb draft")
                ),
        )
        val away = switchEngine(staleDestination, SearchEngine.Literotica, "quiet sea", litxdbAvailable = true).sessions
        val switched = switchEngine(away, SearchEngine.LitXdb, "quiet sea", litxdbAvailable = true)
        assertEquals("old litxdb draft", switched.sessions.snapshot(SearchEngine.LitXdb).draftQuery)

        val surface = FakeSearchSurface(query = "quiet sea")
        surface.consentConfirmed = true
        assertTrue(surface.capture())
        val outcome = surface.confirm()
        assertEquals(LitxdbSelectAction.SearchOnce, outcome.action)
        assertEquals(1, surface.searches)
        val spec = litxdbSelectionSearchSpec(
            base = SearchSpec(query = "stale destination"),
            outcome = outcome,
            filters = SearchFilters(hideRead = true),
            options = LitXdbSearchOptions(),
        )
        assertEquals("quiet sea", spec.query)
        assertEquals(SearchEngine.LitXdb, spec.engine)
        assertEquals(SearchFilters(hideRead = true), spec.filters)
        assertEquals(LitXdbSearchOptions(), spec.litxdb)
    }

    @Test
    fun recreation_does_not_replay_a_captured_selection() {
        val surface = FakeSearchSurface(query = "quiet sea")
        surface.consentConfirmed = true
        assertTrue(surface.capture())
        // A new holder stands for activity/process recreation: nothing persisted and nothing sent.
        val recreated = LitxdbSelectIntentHolder()
        assertFalse(recreated.hasPending())
        assertEquals(LitxdbSelectAction.None, recreated.resolve(surface.state()).action)
        assertEquals(0, surface.searches)
    }

    @Test
    fun retainedLitxdbFiltersTravelOnlyWhenTheyAreVisible() {
        val hidden = FakeSearchSurface(query = "sea")
        assertTrue(hidden.capture())
        assertFalse(hidden.confirm().sendLitxdbDraftOptions)

        val visible = FakeSearchSurface(query = "sea")
        visible.litxdbFiltersVisible = true
        assertTrue(visible.capture())
        assertTrue(visible.confirm().sendLitxdbDraftOptions)
    }

    @Test
    fun anEngineThatIsAlreadyActiveAtConfirmationSendsNothing() {
        val surface = FakeSearchSurface(query = "sea")
        surface.capture()

        // Another path switched the engine between the capture and the confirmation.
        surface.engineIsLitxdb = true

        val outcome = surface.confirm()
        assertEquals(LitxdbSelectAction.None, outcome.action)
        assertEquals(0, surface.searches)
        assertEquals(0, surface.switches)
    }

    @Test
    fun switchingBackToLiteroticaIsNotASelectionAndSendsNothing() {
        val surface = FakeSearchSurface(query = "sea")
        surface.select()
        assertEquals(1, surface.searches)

        surface.switchToLiterotica()

        assertEquals(1, surface.searches)
        assertEquals(1, surface.switches)
        assertFalse(surface.engineIsLitxdb)
        assertFalse(surface.holder.hasPending())
    }
}
