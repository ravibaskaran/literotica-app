package com.litapp.core

import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.LitXdbSort
import com.litapp.data.SearchEngine
import com.litapp.data.SearchFilters
import com.litapp.data.SearchSort
import com.litapp.data.SearchSpec
import com.litapp.data.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEnginePolicyTest {

    private fun work(id: String) = Work(
        id = id,
        coverKey = "cover-$id",
        title = "Title $id",
        author = "Author",
        category = "Category",
        contentType = "story",
        wordCount = 1200,
        blockCount = 4,
        chapterCount = 1,
        revisionId = 1,
    )

    @Test
    fun preferencePrecedenceUsesOneActiveChoiceAndOfficialInstallationDefault() {
        val defaultDecision = resolveDefaultEngine(SearchEnginePreference(), litxdbAvailable = true)
        assertEquals(SearchEngine.Literotica, defaultDecision.engine)
        assertFalse(defaultDecision.fellBackToOfficial)
        assertTrue(defaultDecision.explanation.isNotBlank())

        val explicitOfficialIgnoresLastUsed = resolveDefaultEngine(
            SearchEnginePreference(SearchEnginePreferenceOption.OfficialDefault, SearchEngine.LitXdb),
            litxdbAvailable = true,
        )
        assertEquals(SearchEngine.Literotica, explicitOfficialIgnoresLastUsed.engine)
        assertFalse(explicitOfficialIgnoresLastUsed.fellBackToOfficial)

        val litxdbDefault = resolveDefaultEngine(
            SearchEnginePreference(SearchEnginePreferenceOption.LitxdbDefault),
            litxdbAvailable = true,
        )
        assertEquals(SearchEngine.LitXdb, litxdbDefault.engine)
        assertFalse(litxdbDefault.fellBackToOfficial)

        val rememberLitxdb = resolveDefaultEngine(
            SearchEnginePreference(SearchEnginePreferenceOption.RememberLastUsed, SearchEngine.LitXdb),
            litxdbAvailable = true,
        )
        assertEquals(SearchEngine.LitXdb, rememberLitxdb.engine)
        assertFalse(rememberLitxdb.fellBackToOfficial)

        val rememberOfficial = resolveDefaultEngine(
            SearchEnginePreference(SearchEnginePreferenceOption.RememberLastUsed, SearchEngine.Literotica),
            litxdbAvailable = true,
        )
        assertEquals(SearchEngine.Literotica, rememberOfficial.engine)
        assertFalse(rememberOfficial.fellBackToOfficial)

        val rememberNone = resolveDefaultEngine(
            SearchEnginePreference(SearchEnginePreferenceOption.RememberLastUsed, null),
            litxdbAvailable = true,
        )
        assertEquals(SearchEngine.Literotica, rememberNone.engine)
        assertFalse(rememberNone.fellBackToOfficial)

        assertTrue(canSelectEngine(SearchEngine.Literotica, litxdbAvailable = false))
        assertTrue(canSelectEngine(SearchEngine.LitXdb, litxdbAvailable = true))
        assertFalse(canSelectEngine(SearchEngine.LitXdb, litxdbAvailable = false))
    }

    @Test
    fun unavailableLitxdbDefaultAndLastUsedFallBackToOfficialWithReason() {
        val fallbackDefault = resolveDefaultEngine(
            SearchEnginePreference(SearchEnginePreferenceOption.LitxdbDefault),
            litxdbAvailable = false,
        )
        assertEquals(SearchEngine.Literotica, fallbackDefault.engine)
        assertTrue(fallbackDefault.fellBackToOfficial)
        assertTrue(fallbackDefault.explanation.contains("unavailable", ignoreCase = true))

        val fallbackLastUsed = resolveDefaultEngine(
            SearchEnginePreference(SearchEnginePreferenceOption.RememberLastUsed, SearchEngine.LitXdb),
            litxdbAvailable = false,
        )
        assertEquals(SearchEngine.Literotica, fallbackLastUsed.engine)
        assertTrue(fallbackLastUsed.fellBackToOfficial)
        assertTrue(fallbackLastUsed.explanation.contains("unavailable", ignoreCase = true))
    }

    @Test
    fun recordLastUsedKeepsOptionAndIgnoresDisabledProvider() {
        val explicitLitxdb = SearchEnginePreference(SearchEnginePreferenceOption.LitxdbDefault)
        val recordedOfficial = recordLastUsed(explicitLitxdb, SearchEngine.Literotica, litxdbAvailable = true)
        assertEquals(SearchEnginePreferenceOption.LitxdbDefault, recordedOfficial.option)
        assertEquals(SearchEngine.Literotica, recordedOfficial.lastUsed)

        val remember = SearchEnginePreference(SearchEnginePreferenceOption.RememberLastUsed)
        val recordedLitxdb = recordLastUsed(remember, SearchEngine.LitXdb, litxdbAvailable = true)
        assertEquals(SearchEnginePreferenceOption.RememberLastUsed, recordedLitxdb.option)
        assertEquals(SearchEngine.LitXdb, recordedLitxdb.lastUsed)

        assertEquals(remember, recordLastUsed(remember, SearchEngine.LitXdb, litxdbAvailable = false))
        assertEquals(
            recordedLitxdb,
            recordLastUsed(recordedLitxdb, SearchEngine.LitXdb, litxdbAvailable = false),
        )
    }

    @Test
    fun initialSessionsStartOnOfficialWithEmptyStateForBothEngines() {
        val sessions = initialSearchEngineSessions()
        assertEquals(SearchEngine.Literotica, sessions.active)

        val official = sessions.snapshot()
        assertEquals(SearchEngine.Literotica, official.engine)
        assertEquals("", official.draftQuery)
        assertEquals(SearchFilters(), official.draftFilters)
        assertEquals(LitXdbSearchOptions(), official.draftLitxdbOptions)
        assertNull(official.draftAvailableTime)
        assertNull(official.committedSpec)
        assertTrue(official.results.isEmpty())
        assertEquals(0, official.pagingOffset)
        assertEquals(0, official.pagingTotal)
        assertFalse(official.hasPrev)
        assertFalse(official.hasNext)
        assertEquals(0, official.scrollIndex)
        assertEquals(0, official.scrollOffset)
        assertFalse(official.hasSubmitted)
        assertNull(official.openInfoWorkId)

        val litxdb = sessions.snapshot(SearchEngine.LitXdb)
        assertEquals(SearchEngine.LitXdb, litxdb.engine)
        assertEquals("", litxdb.draftQuery)
        assertEquals(LitXdbSearchOptions(), litxdb.draftLitxdbOptions)
        assertNull(litxdb.committedSpec)
        assertTrue(litxdb.results.isEmpty())
        assertFalse(litxdb.hasSubmitted)
    }

    @Test
    fun firstSwitchCopiesOnlyTypedKeywordsAndNeverHiddenState() {
        val officialFilters = SearchFilters(
            categories = setOf("Romance"),
            author = "Writer",
            tags = setOf("office"),
            popular = true,
            winner = true,
            editorsChoice = true,
            liveSort = "date desc",
            excludedTags = setOf("outdoor"),
            excludedCategories = setOf("Sci-Fi"),
            hideRead = true,
            exactPhrase = true,
        )
        val officialSpec = SearchSpec(
            query = "hidden history",
            sort = SearchSort.WordCount,
            filters = officialFilters,
        )
        var sessions = initialSearchEngineSessions()
        sessions = updateDraft(
            sessions,
            draftQuery = "official draft",
            draftFilters = officialFilters,
            draftLitxdbOptions = LitXdbSearchOptions(minRating = 4, minWords = 1000),
            draftAvailableTime = AvailableTimeOption.TenMinutes,
        )
        sessions = commitSearch(
            sessions,
            spec = officialSpec,
            results = listOf(work("official-1")),
            pagingOffset = 25,
            pagingTotal = 100,
            hasPrev = true,
            hasNext = true,
        )
        sessions = updateScroll(sessions, 4, 120)
        sessions = updateOpenInfo(sessions, "official-1")
        val officialBefore = sessions.snapshot(SearchEngine.Literotica)

        val outcome = switchEngine(
            sessions,
            SearchEngine.LitXdb,
            typedDraft = "  lighthouse  ",
            litxdbAvailable = true,
        )

        assertTrue(outcome.accepted)
        assertEquals(SearchEngine.LitXdb, outcome.active)
        assertTrue(outcome.copiedTypedKeywordsOnly)
        assertFalse(outcome.submitted)
        assertEquals(SearchEngine.LitXdb, outcome.sessions.active)
        assertEquals(officialBefore, outcome.sessions.snapshot(SearchEngine.Literotica))

        val litxdb = outcome.sessions.snapshot(SearchEngine.LitXdb)
        assertEquals(SearchEngine.LitXdb, litxdb.engine)
        assertEquals("  lighthouse  ", litxdb.draftQuery)
        assertEquals(SearchFilters(), litxdb.draftFilters)
        assertEquals(LitXdbSearchOptions(), litxdb.draftLitxdbOptions)
        assertNull(litxdb.draftAvailableTime)
        assertNull(litxdb.committedSpec)
        assertTrue(litxdb.results.isEmpty())
        assertFalse(litxdb.hasSubmitted)
        assertEquals(0, litxdb.pagingOffset)
        assertEquals(0, litxdb.pagingTotal)
        assertFalse(litxdb.hasPrev)
        assertFalse(litxdb.hasNext)
        assertEquals(0, litxdb.scrollIndex)
        assertEquals(0, litxdb.scrollOffset)
        assertNull(litxdb.openInfoWorkId)
    }

    @Test
    fun disabledTargetIsRejectedAndActiveIsUnchanged() {
        val sessions = initialSearchEngineSessions()
        val rejectedInactive = switchEngine(
            sessions,
            SearchEngine.LitXdb,
            typedDraft = "lighthouse",
            litxdbAvailable = false,
        )
        assertFalse(rejectedInactive.accepted)
        assertEquals(SearchEngine.Literotica, rejectedInactive.active)
        assertEquals(sessions, rejectedInactive.sessions)
        assertFalse(rejectedInactive.copiedTypedKeywordsOnly)
        assertFalse(rejectedInactive.submitted)
        assertFalse(rejectedInactive.sessions.perEngine.containsKey(SearchEngine.LitXdb))

        val onLitxdb = switchEngine(
            sessions,
            SearchEngine.LitXdb,
            typedDraft = "lighthouse",
            litxdbAvailable = true,
        ).sessions
        val rejectedActive = switchEngine(
            onLitxdb,
            SearchEngine.LitXdb,
            typedDraft = "changed",
            litxdbAvailable = false,
        )
        assertFalse(rejectedActive.accepted)
        assertEquals(SearchEngine.LitXdb, rejectedActive.active)
        assertEquals(onLitxdb, rejectedActive.sessions)
        assertFalse(rejectedActive.submitted)
    }

    @Test
    fun sameEngineSwitchIsANoOpAndNeverSubmits() {
        var sessions = initialSearchEngineSessions()
        sessions = updateDraft(sessions, draftQuery = "cats")
        val outcome = switchEngine(
            sessions,
            SearchEngine.Literotica,
            typedDraft = "dogs",
            litxdbAvailable = true,
        )
        assertTrue(outcome.accepted)
        assertEquals(SearchEngine.Literotica, outcome.active)
        assertEquals(sessions, outcome.sessions)
        assertFalse(outcome.copiedTypedKeywordsOnly)
        assertFalse(outcome.submitted)
        assertEquals("cats", outcome.sessions.snapshot().draftQuery)
        assertFalse(outcome.sessions.snapshot().hasSubmitted)
    }

    @Test
    fun firstSwitchWithEmptyDraftIsStillFirstAndLaterSwitchesRestoreNotRecopy() {
        var sessions = updateDraft(initialSearchEngineSessions(), draftQuery = "official")
        val first = switchEngine(sessions, SearchEngine.LitXdb, typedDraft = "", litxdbAvailable = true)
        assertTrue(first.accepted)
        assertTrue(first.copiedTypedKeywordsOnly)
        assertFalse(first.submitted)
        assertEquals("", first.sessions.snapshot(SearchEngine.LitXdb).draftQuery)
        assertFalse(first.sessions.snapshot(SearchEngine.LitXdb).hasSubmitted)

        sessions = switchEngine(first.sessions, SearchEngine.Literotica, "x", true).sessions
        sessions = updateDraft(sessions, draftQuery = "changed official")
        val second = switchEngine(
            sessions,
            SearchEngine.LitXdb,
            typedDraft = "changed official",
            litxdbAvailable = true,
        )
        assertTrue(second.accepted)
        assertFalse(second.copiedTypedKeywordsOnly)
        assertFalse(second.submitted)
        assertEquals("", second.sessions.snapshot(SearchEngine.LitXdb).draftQuery)
        assertEquals("changed official", second.sessions.snapshot(SearchEngine.Literotica).draftQuery)
    }

    @Test
    fun subsequentSwitchesRestoreIndependentDraftCommittedResultsPagingScrollAndOpenInfo() {
        var sessions = initialSearchEngineSessions()
        sessions = updateDraft(
            sessions,
            draftQuery = "official draft",
            draftFilters = SearchFilters(tags = setOf("office"), exactPhrase = true),
            draftAvailableTime = AvailableTimeOption.TwentyMinutes,
        )
        val officialSpec = SearchSpec(
            query = "official committed",
            sort = SearchSort.WordCount,
            filters = SearchFilters(tags = setOf("office"), categories = setOf("Romance")),
        )
        sessions = commitSearch(
            sessions,
            spec = officialSpec,
            results = listOf(work("official-1"), work("official-2")),
            pagingOffset = 25,
            pagingTotal = 80,
            hasPrev = true,
            hasNext = true,
        )
        sessions = updateScroll(sessions, 2, 48)
        sessions = updateOpenInfo(sessions, "official-2")

        val firstSwitch = switchEngine(sessions, SearchEngine.LitXdb, "official draft", true)
        assertTrue(firstSwitch.copiedTypedKeywordsOnly)
        assertFalse(firstSwitch.submitted)
        sessions = firstSwitch.sessions
        val litxdbOptions = LitXdbSearchOptions(
            minRating = 4,
            minWords = 1000,
            maxWords = 5000,
            includeSeries = true,
            sort = LitXdbSort.Views,
            categories = setOf("Romance"),
            excludedTags = setOf("winter"),
        )
        sessions = updateDraft(
            sessions,
            draftQuery = "litxdb draft",
            draftLitxdbOptions = litxdbOptions,
        )
        val litxdbSpec = SearchSpec(
            query = "lighthouse",
            engine = SearchEngine.LitXdb,
            litxdb = LitXdbSearchOptions(minRating = 4, sort = LitXdbSort.Newest),
        )
        sessions = commitSearch(
            sessions,
            spec = litxdbSpec,
            results = listOf(work("litxdb-1")),
            pagingOffset = 0,
            pagingTotal = 1,
            hasPrev = false,
            hasNext = false,
        )
        sessions = updateScroll(sessions, 1, 16)
        sessions = updateOpenInfo(sessions, "litxdb-1")
        val litxdbBefore = sessions.snapshot(SearchEngine.LitXdb)
        val officialBefore = sessions.snapshot(SearchEngine.Literotica)

        val backToOfficial = switchEngine(sessions, SearchEngine.Literotica, "litxdb draft", true)
        assertTrue(backToOfficial.accepted)
        assertFalse(backToOfficial.copiedTypedKeywordsOnly)
        assertFalse(backToOfficial.submitted)
        assertEquals(SearchEngine.Literotica, backToOfficial.active)
        assertEquals(officialBefore, backToOfficial.sessions.snapshot(SearchEngine.Literotica))
        assertEquals(litxdbBefore, backToOfficial.sessions.snapshot(SearchEngine.LitXdb))

        val restoredOfficial = backToOfficial.sessions.snapshot()
        assertEquals("official draft", restoredOfficial.draftQuery)
        assertEquals(SearchFilters(tags = setOf("office"), exactPhrase = true), restoredOfficial.draftFilters)
        assertEquals(AvailableTimeOption.TwentyMinutes, restoredOfficial.draftAvailableTime)
        assertEquals(officialSpec, restoredOfficial.committedSpec)
        assertEquals("official committed", restoredOfficial.committedSpec?.query)
        assertEquals(listOf(work("official-1"), work("official-2")), restoredOfficial.results)
        assertEquals(25, restoredOfficial.pagingOffset)
        assertEquals(80, restoredOfficial.pagingTotal)
        assertTrue(restoredOfficial.hasPrev)
        assertTrue(restoredOfficial.hasNext)
        assertEquals(2, restoredOfficial.scrollIndex)
        assertEquals(48, restoredOfficial.scrollOffset)
        assertEquals("official-2", restoredOfficial.openInfoWorkId)
        assertTrue(restoredOfficial.hasSubmitted)

        val backToLitxdb = switchEngine(backToOfficial.sessions, SearchEngine.LitXdb, "official draft", true)
        assertTrue(backToLitxdb.accepted)
        assertFalse(backToLitxdb.copiedTypedKeywordsOnly)
        assertFalse(backToLitxdb.submitted)
        assertEquals(SearchEngine.LitXdb, backToLitxdb.active)
        val restoredLitxdb = backToLitxdb.sessions.snapshot()
        assertEquals("litxdb draft", restoredLitxdb.draftQuery)
        assertEquals(litxdbOptions, restoredLitxdb.draftLitxdbOptions)
        assertEquals(SearchFilters(), restoredLitxdb.draftFilters)
        assertNull(restoredLitxdb.draftAvailableTime)
        assertEquals(litxdbSpec.copy(engine = SearchEngine.LitXdb), restoredLitxdb.committedSpec)
        assertEquals("lighthouse", restoredLitxdb.committedSpec?.query)
        assertEquals(listOf(work("litxdb-1")), restoredLitxdb.results)
        assertEquals(0, restoredLitxdb.pagingOffset)
        assertEquals(1, restoredLitxdb.pagingTotal)
        assertFalse(restoredLitxdb.hasPrev)
        assertFalse(restoredLitxdb.hasNext)
        assertEquals(1, restoredLitxdb.scrollIndex)
        assertEquals(16, restoredLitxdb.scrollOffset)
        assertEquals("litxdb-1", restoredLitxdb.openInfoWorkId)
        assertTrue(restoredLitxdb.hasSubmitted)
    }

    @Test
    fun backFromReaderRestoresOriginatingEngineWithItsStateAndNeverSubmits() {
        var sessions = switchEngine(initialSearchEngineSessions(), SearchEngine.LitXdb, "lighthouse", true).sessions
        sessions = commitSearch(
            sessions,
            spec = SearchSpec(query = "lighthouse", engine = SearchEngine.LitXdb),
            results = listOf(work("litxdb-1")),
            pagingOffset = 25,
            pagingTotal = 50,
            hasPrev = true,
            hasNext = true,
        )
        sessions = updateScroll(sessions, 5, 90)
        sessions = updateOpenInfo(sessions, "litxdb-1")
        val litxdbSession = sessions.snapshot(SearchEngine.LitXdb)

        val away = switchEngine(sessions, SearchEngine.Literotica, "lighthouse", true)
        assertEquals(SearchEngine.Literotica, away.active)
        val back = backFromReader(away.sessions, originEngine = SearchEngine.LitXdb, litxdbAvailable = true)
        assertTrue(back.accepted)
        assertEquals(SearchEngine.LitXdb, back.active)
        assertFalse(back.copiedTypedKeywordsOnly)
        assertFalse(back.submitted)
        assertEquals(litxdbSession, back.sessions.snapshot(SearchEngine.LitXdb))
        assertEquals(5, back.sessions.snapshot().scrollIndex)
        assertEquals("litxdb-1", back.sessions.snapshot().openInfoWorkId)
        assertEquals("lighthouse", back.sessions.snapshot().committedSpec?.query)

        val rejected = backFromReader(away.sessions, originEngine = SearchEngine.LitXdb, litxdbAvailable = false)
        assertFalse(rejected.accepted)
        assertEquals(SearchEngine.Literotica, rejected.active)
        assertEquals(away.sessions, rejected.sessions)
        assertFalse(rejected.submitted)
    }

    @Test
    fun delayedResponseAfterSwitchingAwayAndBackIsStaleByGeneration() {
        var sessions = switchEngine(initialSearchEngineSessions(), SearchEngine.LitXdb, "lighthouse", true).sessions
        val stale = recordRequest(
            engine = SearchEngine.LitXdb,
            spec = SearchSpec(query = "lighthouse", engine = SearchEngine.LitXdb),
            currentGeneration = 0,
        )
        assertEquals(1L, stale.generation)
        assertTrue(isCurrentSearchRequest(stale, SearchEngine.LitXdb, stale.generation))

        var generation = stale.generation
        sessions = switchEngine(sessions, SearchEngine.Literotica, "lighthouse", true).sessions
        generation = nextGeneration(generation)
        assertFalse(isCurrentSearchRequest(stale, sessions.active, generation))

        sessions = switchEngine(sessions, SearchEngine.LitXdb, "lighthouse", true).sessions
        generation = nextGeneration(generation)
        assertEquals(SearchEngine.LitXdb, sessions.active)
        assertEquals(3L, generation)
        assertFalse(isCurrentSearchRequest(stale, sessions.active, generation))
        assertFalse(isCurrentSearchRequest(stale, SearchEngine.Literotica, stale.generation))

        val fresh = recordRequest(
            engine = SearchEngine.LitXdb,
            spec = SearchSpec(query = "harbor", engine = SearchEngine.LitXdb),
            currentGeneration = generation,
        )
        assertTrue(isCurrentSearchRequest(fresh, SearchEngine.LitXdb, fresh.generation))
        assertFalse(isCurrentSearchRequest(fresh, SearchEngine.LitXdb, nextGeneration(fresh.generation)))
    }

    @Test
    fun disablingLitxdbCancelsPendingClearsProviderStateAndRetainsOfficialState() {
        val officialFilters = SearchFilters(tags = setOf("office"), excludedTags = setOf("outdoor"))
        var sessions = updateDraft(
            initialSearchEngineSessions(),
            draftQuery = "official draft",
            draftFilters = officialFilters,
            draftAvailableTime = AvailableTimeOption.TenMinutes,
        )
        sessions = commitSearch(
            sessions,
            spec = SearchSpec(query = "official query", filters = officialFilters),
            results = listOf(work("official-1")),
            pagingOffset = 0,
            pagingTotal = 10,
            hasPrev = false,
            hasNext = true,
        )
        sessions = updateScroll(sessions, 3, 24)
        sessions = updateOpenInfo(sessions, "official-1")
        val officialBefore = sessions.snapshot(SearchEngine.Literotica)

        sessions = switchEngine(sessions, SearchEngine.LitXdb, "typed keyword", true).sessions
        sessions = updateDraft(
            sessions,
            draftQuery = "litxdb draft",
            draftLitxdbOptions = LitXdbSearchOptions(minRating = 4),
        )
        sessions = commitSearch(
            sessions,
            spec = SearchSpec(
                query = "litxdb query",
                engine = SearchEngine.LitXdb,
                litxdb = LitXdbSearchOptions(minRating = 4),
            ),
            results = listOf(work("litxdb-1")),
            pagingOffset = 25,
            pagingTotal = 50,
            hasPrev = true,
            hasNext = true,
        )
        sessions = updateScroll(sessions, 8, 144)
        sessions = updateOpenInfo(sessions, "litxdb-1")
        val pending = recordRequest(
            engine = SearchEngine.LitXdb,
            spec = SearchSpec(query = "litxdb pending", engine = SearchEngine.LitXdb),
            currentGeneration = 7,
        )
        assertTrue(isCurrentSearchRequest(pending, sessions.active, pending.generation))

        val disabled = onEngineDisabled(sessions, currentGeneration = pending.generation)
        assertEquals(SearchEngine.Literotica, disabled.sessions.active)
        assertTrue(disabled.cancelledPendingRequests)
        assertFalse(disabled.submitted)
        assertEquals(nextGeneration(pending.generation), disabled.generation)
        assertEquals(setOf(SearchEngine.Literotica), disabled.sessions.perEngine.keys)
        assertEquals(officialBefore, disabled.sessions.snapshot(SearchEngine.Literotica))
        assertFalse(disabled.sessions.perEngine.containsKey(SearchEngine.LitXdb))
        assertFalse(isCurrentSearchRequest(pending, disabled.sessions.active, disabled.generation))

        val clearedLitxdb = disabled.sessions.snapshot(SearchEngine.LitXdb)
        assertEquals("", clearedLitxdb.draftQuery)
        assertEquals(SearchFilters(), clearedLitxdb.draftFilters)
        assertEquals(LitXdbSearchOptions(), clearedLitxdb.draftLitxdbOptions)
        assertNull(clearedLitxdb.committedSpec)
        assertTrue(clearedLitxdb.results.isEmpty())
        assertFalse(clearedLitxdb.hasSubmitted)
        assertNull(clearedLitxdb.openInfoWorkId)

        assertEquals("official draft", disabled.sessions.snapshot().draftQuery)
        assertEquals("official query", disabled.sessions.snapshot().committedSpec?.query)
        assertEquals(listOf(work("official-1")), disabled.sessions.snapshot().results)
    }

    @Test
    fun clearEngineStateDropsOnlyTheChosenProvider() {
        var sessions = initialSearchEngineSessions()
        sessions = updateDraft(sessions, draftQuery = "official draft")
        sessions = switchEngine(sessions, SearchEngine.LitXdb, "official draft", true).sessions
        sessions = updateDraft(sessions, engine = SearchEngine.LitXdb, draftQuery = "litxdb draft")

        val clearedActive = clearEngineState(sessions, SearchEngine.LitXdb)
        assertEquals(SearchEngine.Literotica, clearedActive.active)
        assertEquals("official draft", clearedActive.snapshot().draftQuery)
        assertFalse(clearedActive.perEngine.containsKey(SearchEngine.LitXdb))

        val switchedAway = switchEngine(sessions, SearchEngine.Literotica, "", true).sessions
        val clearedInactive = clearEngineState(switchedAway, SearchEngine.LitXdb)
        assertEquals(SearchEngine.Literotica, clearedInactive.active)
        assertEquals("official draft", clearedInactive.snapshot().draftQuery)
        assertFalse(clearedInactive.perEngine.containsKey(SearchEngine.LitXdb))
    }

    @Test
    fun draftScrollAndOpenInfoHelpersKeepIndependentFields() {
        var sessions = initialSearchEngineSessions()
        sessions = updateDraft(
            sessions,
            draftQuery = "draft",
            draftFilters = SearchFilters(author = "Writer"),
            draftLitxdbOptions = LitXdbSearchOptions(minRating = 4),
            draftAvailableTime = AvailableTimeOption.ThirtyMinutes,
        )
        val edited = sessions.snapshot()
        assertEquals("draft", edited.draftQuery)
        assertEquals(SearchFilters(author = "Writer"), edited.draftFilters)
        assertEquals(LitXdbSearchOptions(minRating = 4), edited.draftLitxdbOptions)
        assertEquals(AvailableTimeOption.ThirtyMinutes, edited.draftAvailableTime)

        sessions = updateDraft(sessions, draftQuery = "draft 2", draftAvailableTime = null)
        assertEquals("draft 2", sessions.snapshot().draftQuery)
        assertNull(sessions.snapshot().draftAvailableTime)
        assertEquals(SearchFilters(author = "Writer"), sessions.snapshot().draftFilters)
        assertEquals(LitXdbSearchOptions(minRating = 4), sessions.snapshot().draftLitxdbOptions)

        sessions = updateScroll(sessions, -3, -9)
        assertEquals(0, sessions.snapshot().scrollIndex)
        assertEquals(0, sessions.snapshot().scrollOffset)

        sessions = updateScroll(sessions, 5, 77)
        assertEquals(5, sessions.snapshot().scrollIndex)
        assertEquals(77, sessions.snapshot().scrollOffset)

        sessions = updateOpenInfo(sessions, "work-1")
        assertEquals("work-1", sessions.snapshot().openInfoWorkId)
        sessions = updateOpenInfo(sessions, null)
        assertNull(sessions.snapshot().openInfoWorkId)
    }

    @Test
    fun commitSearchBindsActiveEngineAndResetsPositionAndOpenInfo() {
        var sessions = switchEngine(initialSearchEngineSessions(), SearchEngine.LitXdb, "lighthouse", true).sessions
        sessions = updateScroll(sessions, 2, 30)
        sessions = updateOpenInfo(sessions, "old")
        val spec = SearchSpec(query = "new query", litxdb = LitXdbSearchOptions(minRating = 4))

        val committed = commitSearch(
            sessions,
            spec = spec,
            results = listOf(work("w")),
            pagingOffset = 25,
            pagingTotal = 30,
            hasPrev = true,
            hasNext = false,
        )
        val snapshot = committed.snapshot()
        assertEquals(spec.copy(engine = SearchEngine.LitXdb), snapshot.committedSpec)
        assertTrue(snapshot.hasSubmitted)
        assertEquals(listOf(work("w")), snapshot.results)
        assertEquals(25, snapshot.pagingOffset)
        assertEquals(30, snapshot.pagingTotal)
        assertTrue(snapshot.hasPrev)
        assertFalse(snapshot.hasNext)
        assertEquals(0, snapshot.scrollIndex)
        assertEquals(0, snapshot.scrollOffset)
        assertNull(snapshot.openInfoWorkId)
    }
}
