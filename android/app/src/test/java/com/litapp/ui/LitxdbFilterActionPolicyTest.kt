package com.litapp.ui

import com.litapp.core.SearchResultsState
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Exactly one "Edit LitXDB filters" control per state: the results-header action or the CTA inside
 * an empty/all-hidden block. Pure policy, so no Compose runtime and no device render is involved.
 */
class LitxdbFilterActionPolicyTest {

    /** (hasRows = true, hasRows = false) per state; the values are the contract, not a mirror of the code. */
    private val expectation: Map<SearchResultsState, Pair<LitxdbFilterAction, LitxdbFilterAction>> = mapOf(
        SearchResultsState.NotSubmitted to (LitxdbFilterAction.EmptyState to LitxdbFilterAction.EmptyState),
        SearchResultsState.AllLocalHidden to (LitxdbFilterAction.EmptyState to LitxdbFilterAction.EmptyState),
        // EmptyServerResults is only reached with no rows, so only the hasRows = false cell is live.
        SearchResultsState.EmptyServerResults to (LitxdbFilterAction.Header to LitxdbFilterAction.EmptyState),
        SearchResultsState.Results to (LitxdbFilterAction.Header to LitxdbFilterAction.EmptyState),
        SearchResultsState.Loading to (LitxdbFilterAction.Header to LitxdbFilterAction.Header),
        SearchResultsState.Cancelled to (LitxdbFilterAction.Header to LitxdbFilterAction.Header),
        SearchResultsState.Error to (LitxdbFilterAction.Header to LitxdbFilterAction.Header),
        SearchResultsState.Challenge to (LitxdbFilterAction.Header to LitxdbFilterAction.Header),
        SearchResultsState.UnsupportedConstraint to (LitxdbFilterAction.Header to LitxdbFilterAction.Header),
        SearchResultsState.AllUnsupportedMedia to (LitxdbFilterAction.Header to LitxdbFilterAction.Header),
        SearchResultsState.EmptyPageWithServerTotal to (LitxdbFilterAction.Header to LitxdbFilterAction.Header),
    )

    @Test
    fun everyResultsStateHasOneExhaustiveExpectation() {
        assertEquals(SearchResultsState.entries.toSet(), expectation.keys)

        for (state in SearchResultsState.entries) {
            val (withRows, withoutRows) = expectation.getValue(state)
            assertEquals("$state hasRows=true", withRows, LitxdbFilterActionPolicy.forState(state, hasRows = true))
            assertEquals("$state hasRows=false", withoutRows, LitxdbFilterActionPolicy.forState(state, hasRows = false))
        }
    }

    @Test
    fun initialAndAllHiddenStatesUseTheirOwnEmptyStateAction() {
        for (state in listOf(SearchResultsState.NotSubmitted, SearchResultsState.AllLocalHidden)) {
            for (hasRows in listOf(false, true)) {
                assertEquals("$state hasRows=$hasRows", LitxdbFilterAction.EmptyState, LitxdbFilterActionPolicy.forState(state, hasRows))
            }
        }
        assertEquals(
            LitxdbFilterAction.EmptyState,
            LitxdbFilterActionPolicy.forState(SearchResultsState.EmptyServerResults, hasRows = false),
        )
    }

    @Test
    fun resultsWithRowsKeepTheHeaderAction() {
        assertEquals(
            LitxdbFilterAction.Header,
            LitxdbFilterActionPolicy.forState(SearchResultsState.Results, hasRows = true),
        )
        assertEquals(
            LitxdbFilterAction.EmptyState,
            LitxdbFilterActionPolicy.forState(SearchResultsState.Results, hasRows = false),
        )
    }
}
