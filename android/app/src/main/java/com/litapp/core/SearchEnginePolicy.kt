package com.litapp.core

import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.SearchEngine
import com.litapp.data.SearchFilters
import com.litapp.data.SearchSpec
import com.litapp.data.Work

/** One active default choice; an explicit default and Remember last used never both apply. */
enum class SearchEnginePreferenceOption {
    OfficialDefault,
    LitxdbDefault,
    RememberLastUsed,
}

data class SearchEnginePreference(
    val option: SearchEnginePreferenceOption = SearchEnginePreferenceOption.OfficialDefault,
    val lastUsed: SearchEngine? = null,
)

data class DefaultEngineDecision(
    val engine: SearchEngine,
    val fellBackToOfficial: Boolean,
    val explanation: String,
)

fun canSelectEngine(engine: SearchEngine, litxdbAvailable: Boolean): Boolean =
    engine == SearchEngine.Literotica || litxdbAvailable

/** Literotica is the installation default. Unavailable LitXDB never blocks official search. */
fun resolveDefaultEngine(
    preference: SearchEnginePreference,
    litxdbAvailable: Boolean,
): DefaultEngineDecision = when (preference.option) {
    SearchEnginePreferenceOption.OfficialDefault -> DefaultEngineDecision(
        engine = SearchEngine.Literotica,
        fellBackToOfficial = false,
        explanation = "Literotica is the default search engine.",
    )
    SearchEnginePreferenceOption.LitxdbDefault -> if (litxdbAvailable) {
        DefaultEngineDecision(
            engine = SearchEngine.LitXdb,
            fellBackToOfficial = false,
            explanation = "LitXDB is the selected default search engine.",
        )
    } else {
        DefaultEngineDecision(
            engine = SearchEngine.Literotica,
            fellBackToOfficial = true,
            explanation = "LitXDB is unavailable, so Literotica is used instead.",
        )
    }
    SearchEnginePreferenceOption.RememberLastUsed -> when (preference.lastUsed) {
        SearchEngine.LitXdb -> if (litxdbAvailable) {
            DefaultEngineDecision(
                engine = SearchEngine.LitXdb,
                fellBackToOfficial = false,
                explanation = "Using the last used search engine, LitXDB.",
            )
        } else {
            DefaultEngineDecision(
                engine = SearchEngine.Literotica,
                fellBackToOfficial = true,
                explanation = "The last used search engine, LitXDB, is unavailable, so Literotica is used instead.",
            )
        }
        SearchEngine.Literotica -> DefaultEngineDecision(
            engine = SearchEngine.Literotica,
            fellBackToOfficial = false,
            explanation = "Using the last used search engine, Literotica.",
        )
        null -> DefaultEngineDecision(
            engine = SearchEngine.Literotica,
            fellBackToOfficial = false,
            explanation = "No search engine has been used yet, so Literotica is used.",
        )
    }
}

/** Records an intentional selection without changing the explicit or last-used mode. */
fun recordLastUsed(
    preference: SearchEnginePreference,
    engine: SearchEngine,
    litxdbAvailable: Boolean,
): SearchEnginePreference =
    if (canSelectEngine(engine, litxdbAvailable)) preference.copy(lastUsed = engine) else preference

/** Per-provider search state retained for the current session. */
data class SearchEngineSnapshot(
    val engine: SearchEngine,
    val draftQuery: String = "",
    val draftFilters: SearchFilters = SearchFilters(),
    val draftLitxdbOptions: LitXdbSearchOptions = LitXdbSearchOptions(),
    val draftAvailableTime: AvailableTimeOption? = null,
    val committedSpec: SearchSpec? = null,
    val results: List<Work> = emptyList(),
    val pagingOffset: Int = 0,
    val pagingTotal: Int = 0,
    val hasPrev: Boolean = false,
    val hasNext: Boolean = false,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
    val hasSubmitted: Boolean = false,
    val openInfoWorkId: String? = null,
    val hiddenCount: Int = 0,
    val pageSize: Int = 25,
    val unsupportedMediaOnPage: Int = 0,
    val excludedOnPage: Int = 0,
    val readHiddenOnPage: Int = 0,
    val descriptions: Map<String, String> = emptyMap(),
    val litxdbWorkIds: Set<String> = emptySet(),
)

/**
 * [perEngine] contains only providers that have a session. A missing optional
 * provider means the next switch to it is the first switch and may seed keywords.
 */
data class SearchEngineSessions(
    val active: SearchEngine = SearchEngine.Literotica,
    val perEngine: Map<SearchEngine, SearchEngineSnapshot> = initialSearchEngineSnapshots(),
) {
    fun snapshot(engine: SearchEngine = active): SearchEngineSnapshot =
        perEngine[engine] ?: SearchEngineSnapshot(engine = engine)

    internal fun withSnapshot(snapshot: SearchEngineSnapshot): SearchEngineSessions =
        copy(perEngine = perEngine + (snapshot.engine to snapshot))
}

fun initialSearchEngineSnapshots(): Map<SearchEngine, SearchEngineSnapshot> =
    mapOf(SearchEngine.Literotica to SearchEngineSnapshot(engine = SearchEngine.Literotica))

fun initialSearchEngineSessions(): SearchEngineSessions = SearchEngineSessions()

data class EngineSwitchOutcome(
    val accepted: Boolean,
    val active: SearchEngine,
    val sessions: SearchEngineSessions,
    val copiedTypedKeywordsOnly: Boolean,
    val submitted: Boolean = false,
)

/**
 * Switches without submitting. A target with no prior session receives only
 * [typedDraft] verbatim; a target with a session restores it unchanged.
 */
fun switchEngine(
    sessions: SearchEngineSessions,
    target: SearchEngine,
    typedDraft: String,
    litxdbAvailable: Boolean,
): EngineSwitchOutcome {
    if (!canSelectEngine(target, litxdbAvailable)) {
        return EngineSwitchOutcome(
            accepted = false,
            active = sessions.active,
            sessions = sessions,
            copiedTypedKeywordsOnly = false,
            submitted = false,
        )
    }
    if (target == sessions.active) {
        return EngineSwitchOutcome(
            accepted = true,
            active = sessions.active,
            sessions = sessions,
            copiedTypedKeywordsOnly = false,
            submitted = false,
        )
    }
    if (sessions.perEngine.containsKey(target)) {
        return EngineSwitchOutcome(
            accepted = true,
            active = target,
            sessions = sessions.copy(active = target),
            copiedTypedKeywordsOnly = false,
            submitted = false,
        )
    }
    val seeded = SearchEngineSnapshot(engine = target, draftQuery = typedDraft)
    return EngineSwitchOutcome(
        accepted = true,
        active = target,
        sessions = sessions.withSnapshot(seeded).copy(active = target),
        copiedTypedKeywordsOnly = true,
        submitted = false,
    )
}

/** Back from Reader returns to the engine that opened the work without submitting. */
fun backFromReader(
    sessions: SearchEngineSessions,
    originEngine: SearchEngine,
    litxdbAvailable: Boolean,
): EngineSwitchOutcome {
    if (!canSelectEngine(originEngine, litxdbAvailable)) {
        return EngineSwitchOutcome(
            accepted = false,
            active = sessions.active,
            sessions = sessions,
            copiedTypedKeywordsOnly = false,
            submitted = false,
        )
    }
    val next = if (originEngine in sessions.perEngine) {
        sessions.copy(active = originEngine)
    } else {
        sessions.withSnapshot(SearchEngineSnapshot(engine = originEngine)).copy(active = originEngine)
    }
    return EngineSwitchOutcome(
        accepted = true,
        active = originEngine,
        sessions = next,
        copiedTypedKeywordsOnly = false,
        submitted = false,
    )
}

fun updateDraft(
    sessions: SearchEngineSessions,
    engine: SearchEngine = sessions.active,
    draftQuery: String = sessions.snapshot(engine).draftQuery,
    draftFilters: SearchFilters = sessions.snapshot(engine).draftFilters,
    draftLitxdbOptions: LitXdbSearchOptions = sessions.snapshot(engine).draftLitxdbOptions,
    draftAvailableTime: AvailableTimeOption? = sessions.snapshot(engine).draftAvailableTime,
): SearchEngineSessions = sessions.withSnapshot(
    sessions.snapshot(engine).copy(
        draftQuery = draftQuery,
        draftFilters = draftFilters,
        draftLitxdbOptions = draftLitxdbOptions,
        draftAvailableTime = draftAvailableTime,
    ),
)

/** Commits a search for the active engine and resets result position and open info. */
fun commitSearch(
    sessions: SearchEngineSessions,
    spec: SearchSpec,
    results: List<Work> = emptyList(),
    pagingOffset: Int = 0,
    pagingTotal: Int = 0,
    hasPrev: Boolean = false,
    hasNext: Boolean = false,
): SearchEngineSessions {
    val engine = sessions.active
    return sessions.withSnapshot(
        sessions.snapshot(engine).copy(
            committedSpec = spec.copy(engine = engine),
            results = results,
            pagingOffset = pagingOffset.coerceAtLeast(0),
            pagingTotal = pagingTotal.coerceAtLeast(0),
            hasPrev = hasPrev,
            hasNext = hasNext,
            scrollIndex = 0,
            scrollOffset = 0,
            hasSubmitted = true,
            openInfoWorkId = null,
        ),
    )
}

fun updateScroll(
    sessions: SearchEngineSessions,
    index: Int,
    offset: Int,
    engine: SearchEngine = sessions.active,
): SearchEngineSessions = sessions.withSnapshot(
    sessions.snapshot(engine).copy(
        scrollIndex = index.coerceAtLeast(0),
        scrollOffset = offset.coerceAtLeast(0),
    ),
)

fun updateOpenInfo(
    sessions: SearchEngineSessions,
    workId: String?,
    engine: SearchEngine = sessions.active,
): SearchEngineSessions = sessions.withSnapshot(
    sessions.snapshot(engine).copy(openInfoWorkId = workId),
)

/** Drops one provider's state. If it was active, returns to official search without submitting. */
fun clearEngineState(
    sessions: SearchEngineSessions,
    engine: SearchEngine,
): SearchEngineSessions {
    val remaining = sessions.perEngine - engine
    val active = if (sessions.active == engine) SearchEngine.Literotica else sessions.active
    val perEngine = if (active in remaining) {
        remaining
    } else {
        remaining + (active to SearchEngineSnapshot(engine = active))
    }
    return SearchEngineSessions(active = active, perEngine = perEngine)
}

data class EngineDisableOutcome(
    val sessions: SearchEngineSessions,
    val cancelledPendingRequests: Boolean,
    val generation: Long,
    val submitted: Boolean = false,
)

/**
 * Withdraws LitXDB: cancels pending work via a fresh generation, clears only
 * LitXDB session state, and returns to Literotica with official state intact.
 */
fun onEngineDisabled(
    sessions: SearchEngineSessions,
    currentGeneration: Long,
): EngineDisableOutcome {
    val official = sessions.perEngine[SearchEngine.Literotica]
        ?: SearchEngineSnapshot(engine = SearchEngine.Literotica)
    return EngineDisableOutcome(
        sessions = SearchEngineSessions(
            active = SearchEngine.Literotica,
            perEngine = mapOf(SearchEngine.Literotica to official),
        ),
        cancelledPendingRequests = true,
        generation = nextGeneration(currentGeneration),
        submitted = false,
    )
}

data class SearchRequestIdentity(
    val engine: SearchEngine,
    val generation: Long,
    val spec: SearchSpec,
)

fun nextGeneration(currentGeneration: Long): Long = currentGeneration + 1

fun recordRequest(
    engine: SearchEngine,
    spec: SearchSpec,
    currentGeneration: Long,
): SearchRequestIdentity = SearchRequestIdentity(
    engine = engine,
    generation = nextGeneration(currentGeneration),
    spec = spec,
)

fun isCurrentSearchRequest(
    identity: SearchRequestIdentity,
    activeEngine: SearchEngine,
    activeGeneration: Long,
): Boolean = identity.engine == activeEngine && identity.generation == activeGeneration
