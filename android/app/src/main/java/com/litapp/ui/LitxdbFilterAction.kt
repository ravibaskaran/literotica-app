package com.litapp.ui

import com.litapp.core.SearchResultsState

/** Which LitXDB filter control a search state shows; exactly one is chosen per state. */
internal enum class LitxdbFilterAction {
    /** "Edit LitXDB filters" in the results header. */
    Header,

    /** CTA inside the initial, empty-results or all-hidden block. */
    EmptyState
}

internal object LitxdbFilterActionPolicy {
    fun forState(resultsState: SearchResultsState, hasRows: Boolean): LitxdbFilterAction = when (resultsState) {
        // The initial empty state and the all-hidden block each carry their own CTA.
        SearchResultsState.NotSubmitted,
        SearchResultsState.AllLocalHidden -> LitxdbFilterAction.EmptyState

        // EmptySearchResults is reached only when no rows render, so its CTA is the only action.
        SearchResultsState.EmptyServerResults,
        SearchResultsState.Results -> if (hasRows) LitxdbFilterAction.Header else LitxdbFilterAction.EmptyState

        SearchResultsState.Loading,
        SearchResultsState.Cancelled,
        SearchResultsState.Error,
        SearchResultsState.Challenge,
        SearchResultsState.UnsupportedConstraint,
        SearchResultsState.AllUnsupportedMedia,
        SearchResultsState.EmptyPageWithServerTotal -> LitxdbFilterAction.Header
    }
}
