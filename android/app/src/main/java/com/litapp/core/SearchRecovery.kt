package com.litapp.core

import com.litapp.data.SearchFilters
import com.litapp.data.SearchSort
import com.litapp.data.SearchSpec

enum class SearchConstraintKind {
    Query,
    ExactPhrase,
    Author,
    IncludedTags,
    IncludedCategories,
    ExcludedTags,
    ExcludedCategories,
    Flags,
    Sort,
}

data class SearchDraftState(val query: String, val spec: SearchSpec) {
    val filters: SearchFilters get() = spec.filters
}

data class RemovedSearchConstraint(
    val kind: SearchConstraintKind,
    val label: String,
    val previous: SearchDraftState,
)

private fun SearchDraftState.withFilters(filters: SearchFilters): SearchDraftState =
    copy(spec = spec.copy(filters = filters))

/** Removes exactly one active constraint while preserving every other choice. */
internal fun removeConstraint(draft: SearchDraftState, kind: SearchConstraintKind): SearchDraftState =
    when (kind) {
        SearchConstraintKind.Query ->
            draft.copy(query = "", spec = draft.spec.copy(query = ""))
        SearchConstraintKind.ExactPhrase ->
            draft.withFilters(draft.filters.copy(exactPhrase = false))
        SearchConstraintKind.Author ->
            draft.withFilters(draft.filters.copy(author = null))
        SearchConstraintKind.IncludedTags ->
            draft.withFilters(draft.filters.copy(tags = emptySet()))
        SearchConstraintKind.IncludedCategories ->
            draft.withFilters(draft.filters.copy(categories = emptySet()))
        SearchConstraintKind.ExcludedTags ->
            draft.withFilters(draft.filters.copy(excludedTags = emptySet()))
        SearchConstraintKind.ExcludedCategories ->
            draft.withFilters(draft.filters.copy(excludedCategories = emptySet()))
        SearchConstraintKind.Flags ->
            draft.withFilters(draft.filters.copy(popular = false, winner = false, editorsChoice = false))
        SearchConstraintKind.Sort ->
            draft.copy(spec = draft.spec.copy(sort = SearchSort.Title, filters = draft.filters.copy(liveSort = null)))
    }

internal fun swapQueryToAuthor(draft: SearchDraftState): SearchDraftState {
    val author = draft.query.trim()
    if (author.isEmpty()) return draft
    return draft.copy(
        query = "",
        spec = draft.spec.copy(
            query = "",
            filters = draft.filters.copy(author = author, exactPhrase = false),
        ),
    )
}

internal fun exactPhraseDraft(draft: SearchDraftState): SearchDraftState =
    draft.copy(
        spec = draft.spec.copy(
            query = draft.query,
            filters = draft.filters.copy(exactPhrase = true),
        ),
    )

internal fun broadDraft(draft: SearchDraftState): SearchDraftState =
    draft.withFilters(draft.filters.copy(exactPhrase = false))

internal fun broadenSearch(draft: SearchDraftState): SearchDraftState = broadDraft(draft)

/** True when the raw query contains a blank comma-separated term (or is blank). */
internal fun hasBlankTerms(draft: SearchDraftState): Boolean =
    draft.query.split(',').any { it.isBlank() }

/** Trimmed query terms with blank comma-separated terms omitted. */
internal fun clearedQueryTerms(draft: SearchDraftState): String =
    draft.query.split(',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")

internal fun activeSearchConstraints(draft: SearchDraftState): List<Pair<SearchConstraintKind, String>> {
    val filters = draft.filters
    return buildList {
        if (draft.query.isNotBlank()) add(SearchConstraintKind.Query to "search term")
        if (filters.exactPhrase) add(SearchConstraintKind.ExactPhrase to "exact phrase")
        if (!filters.author.isNullOrBlank()) add(SearchConstraintKind.Author to "author")
        if (filters.tags.isNotEmpty()) add(SearchConstraintKind.IncludedTags to "included tags")
        if (filters.categories.isNotEmpty()) add(SearchConstraintKind.IncludedCategories to "included categories")
        if (filters.excludedTags.isNotEmpty()) add(SearchConstraintKind.ExcludedTags to "excluded tags")
        if (filters.excludedCategories.isNotEmpty()) add(SearchConstraintKind.ExcludedCategories to "excluded categories")
        if (filters.popular || filters.winner || filters.editorsChoice) add(SearchConstraintKind.Flags to "highlights")
        if (filters.liveSort != null || draft.spec.sort != SearchSort.Title) add(SearchConstraintKind.Sort to "sort")
    }
}

internal fun searchDraftHasConstraints(draft: SearchDraftState): Boolean =
    activeSearchConstraints(draft).isNotEmpty()

internal fun shouldShowSearchRecovery(
    hasSubmitted: Boolean,
    loading: Boolean,
    failure: String?,
    challengeUrl: String?,
    unsupported: Boolean,
    total: Int,
    hiddenCount: Int,
): Boolean = hasSubmitted &&
    !loading &&
    failure == null &&
    challengeUrl == null &&
    !unsupported &&
    total == 0 &&
    hiddenCount == 0
