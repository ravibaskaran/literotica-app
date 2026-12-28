package com.litapp.core

import com.litapp.data.SearchFilters
import com.litapp.data.SearchSort
import com.litapp.data.SearchSpec

internal const val MAX_EXCLUDED_SEARCH_TERMS = 20
internal const val MAX_EXCLUDED_SEARCH_CATEGORIES = 20

/** Trim, split on commas, lowercase, distinct and drop blanks. */
internal fun normalizeSearchTerms(text: String): Set<String> = text
    .split(',')
    .map { it.trim().lowercase() }
    .filter { it.isNotEmpty() }
    .distinct()
    .sorted()
    .toCollection(LinkedHashSet())

private fun normalizedSet(values: Set<String>): Set<String> =
    values.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

/**
 * Reject contradictory include/exclude choices and excessive exclusion lists
 * before a search request is sent or a preset is saved. Null means valid.
 */
internal fun validateSearchExclusions(filters: SearchFilters): String? {
    val categories = normalizedSet(filters.categories)
    val excludedCategories = normalizedSet(filters.excludedCategories)
    if (categories.any { it in excludedCategories }) {
        return "A category cannot be both included and excluded."
    }
    val tags = normalizedSet(filters.tags)
    val excludedTags = normalizedSet(filters.excludedTags)
    if (tags.any { it in excludedTags }) {
        return "A tag cannot be both included and excluded."
    }
    if (excludedTags.size > MAX_EXCLUDED_SEARCH_TERMS) {
        return "Exclude at most $MAX_EXCLUDED_SEARCH_TERMS tags."
    }
    if (excludedCategories.size > MAX_EXCLUDED_SEARCH_CATEGORIES) {
        return "Exclude at most $MAX_EXCLUDED_SEARCH_CATEGORIES categories."
    }
    return null
}

internal fun effectiveSearchQuery(query: String, exactPhrase: Boolean): String {
    val cleaned = cleanedQueryTerms(query)
    if (!exactPhrase || cleaned.isEmpty()) return cleaned
    val raw = cleaned.removeSurrounding("\"")
    return "\"$raw\""
}

internal fun isExcludedSubmission(submission: LiveSubmission, filters: SearchFilters): Boolean {
    val excludedTags = normalizedSet(filters.excludedTags)
    if (excludedTags.isNotEmpty() &&
        submission.tags.any { it.trim().lowercase() in excludedTags }
    ) {
        return true
    }
    val excludedCategories = normalizedSet(filters.excludedCategories)
    if (excludedCategories.isNotEmpty() &&
        submission.categoryName.trim().lowercase() in excludedCategories
    ) {
        return true
    }
    return false
}

internal fun hasLocalResultFilters(filters: SearchFilters): Boolean =
    filters.excludedTags.isNotEmpty() ||
        filters.excludedCategories.isNotEmpty() ||
        filters.hideRead

internal fun shouldAutoApplyDefaultPreset(
    pending: Boolean,
    pinnedId: Long?,
    draftQuery: String,
    explicitQuery: Boolean,
): Boolean = pending &&
    pinnedId != null &&
    draftQuery.isBlank() &&
    !explicitQuery

private fun sortDescription(spec: SearchSpec): String? {
    spec.filters.liveSort?.let { sort ->
        return when (sort) {
            "date desc" -> "Newest"
            "date asc" -> "Oldest"
            "vote desc" -> "Votes (high)"
            "vote asc" -> "Votes (low)"
            "comments desc" -> "Comments"
            "comments asc" -> "Comments (low)"
            "relevant" -> "Relevance"
            else -> sort
        }
    }
    return if (spec.sort == SearchSort.WordCount) "Word count" else null
}

/** Human-readable restrictions without the language entry. */
internal fun describeSearchFilters(
    spec: SearchSpec,
    availableTimeOption: AvailableTimeOption? = null,
): List<String> = buildList {
    val query = cleanedQueryTerms(spec.query)
    if (query.isNotEmpty()) add("Query: $query")
    if (spec.filters.exactPhrase) add("Exact phrase")
    spec.filters.author?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Author: $it") }
    if (spec.filters.categories.isNotEmpty()) {
        add("Categories: ${spec.filters.categories.sorted().joinToString(", ")}")
    }
    if (spec.filters.tags.isNotEmpty()) {
        add("Tags: ${spec.filters.tags.sorted().joinToString(", ")}")
    }
    if (spec.filters.excludedCategories.isNotEmpty()) {
        add("Excluded categories: ${spec.filters.excludedCategories.sorted().joinToString(", ")}")
    }
    if (spec.filters.excludedTags.isNotEmpty()) {
        add("Excluded tags: ${spec.filters.excludedTags.sorted().joinToString(", ")}")
    }
    if (spec.filters.hideRead) add("Hide read")
    if (spec.filters.popular) add("Popular")
    if (spec.filters.winner) add("Contest winner")
    if (spec.filters.editorsChoice) add("Editor's choice")
    availableTimeOption?.let { add("Time limit: ${it.label}") }
    sortDescription(spec)?.let { add("Sort: $it") }
}

internal fun describeSearchRestrictions(
    spec: SearchSpec,
    languageId: Int,
    availableTimeOption: AvailableTimeOption? = null,
): List<String> =
    describeSearchFilters(spec, availableTimeOption) + "Language: ${LitLanguage.fromId(languageId).englishName}"

internal fun describeSearchSummary(
    spec: SearchSpec,
    languageId: Int,
    availableTimeOption: AvailableTimeOption? = null,
): String =
    if (describeSearchFilters(spec, availableTimeOption).isEmpty() && cleanedQueryTerms(spec.query).isEmpty()) {
        "No filters"
    } else {
        describeSearchRestrictions(spec, languageId, availableTimeOption).joinToString(" · ")
    }
