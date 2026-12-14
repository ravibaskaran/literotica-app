package com.litapp.data

enum class SearchScope { Stories, Poetry, Members }
enum class SearchSort { Title, WordCount }

/** Immutable committed request. Its value equality is the identity used to bind continuations. */
data class SearchFilters(
    val categories: Set<String> = emptySet(),
    val author: String? = null,
    val tags: Set<String> = emptySet(),
    val popular: Boolean = false,
    val winner: Boolean = false,
    val editorsChoice: Boolean = false,
    val liveSort: String? = null,
)

/** Trim, drop blank, and sort tag input without case-folding or inventing source semantics. */
fun normalizeSearchTags(input: String): Set<String> = input
    .split(',')
    .map(String::trim)
    .filter(String::isNotEmpty)
    .distinct()
    .sorted()
    .toCollection(LinkedHashSet())

data class SearchSpec(
    val query: String = "",
    val scope: SearchScope = SearchScope.Stories,
    val sort: SearchSort = SearchSort.Title,
    val filters: SearchFilters = SearchFilters(),
) {
    fun unsupportedConstraint(capabilities: SearchSourceCapabilities): SearchConstraint? = when {
        query.isNotBlank() && SearchConstraint.Words !in capabilities.supportedConstraints -> SearchConstraint.Words
        filters.tags.isNotEmpty() && SearchConstraint.Tags !in capabilities.supportedConstraints -> SearchConstraint.Tags
        filters.categories.isNotEmpty() && SearchConstraint.Categories !in capabilities.supportedConstraints -> SearchConstraint.Categories
        else -> null
    }
}

/** A continuation is valid only for the exact query, scope, sort, and filters that created it. */
data class SearchCursor(val spec: SearchSpec, val offset: Int)

data class SearchPage(
    val spec: SearchSpec,
    val works: List<Work>,
    val offset: Int,
    val total: Int,
    val previous: SearchCursor?,
    val next: SearchCursor?,
)

enum class SearchConstraint { Words, Tags, Categories }

/** Explicit per-source support. An absent capability must not be treated as an empty result. */
data class SearchSourceCapabilities(
    val supportedConstraints: Set<SearchConstraint> = emptySet(),
)

sealed interface SearchOutcome {
    data class Results(val page: SearchPage) : SearchOutcome
    data class Unsupported(val constraint: SearchConstraint) : SearchOutcome
}

data class SearchListPosition(val index: Int = 0, val offset: Int = 0) {
    fun save(index: Int, offset: Int) = SearchListPosition(index.coerceAtLeast(0), offset.coerceAtLeast(0))
}
