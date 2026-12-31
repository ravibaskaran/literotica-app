package com.litapp.data

/** Provider-owned sort modes observed in the LitXDB search trace. */
enum class LitXdbSort(val apiValue: String, val label: String) {
    Rating("rating", "Rating"),
    Newest("newest", "Newest"),
    Views("views", "Views"),
}

enum class LitXdbTagLogic(val apiValue: String, val label: String) {
    Any("or", "Any"),
    All("and", "All"),
}

data class LitXdbTagGroup(
    val tags: Set<String> = emptySet(),
    val logic: LitXdbTagLogic = LitXdbTagLogic.Any,
)

/**
 * LitXDB-only committed options. Official [SearchFilters] remain independent so
 * switching engines never transfers hidden filters or history.
 */
data class LitXdbSearchOptions(
    val minRating: Int? = null,
    val minWords: Int? = null,
    val maxWords: Int? = null,
    val includeSeries: Boolean = false,
    val sort: LitXdbSort = LitXdbSort.Rating,
    val categories: Set<String> = emptySet(),
    val tagGroups: List<LitXdbTagGroup> = emptyList(),
    val excludedTags: Set<String> = emptySet(),
) {
    val isDefault: Boolean get() = this == LitXdbSearchOptions()
}

/** One validated provider item before conversion to the shared native row model. */
data class LitXdbSearchItem(
    val slug: String,
    val url: String,
    val site: String? = null,
    val title: String,
    val description: String = "",
    val author: String,
    val category: String = "",
    val tags: List<String> = emptyList(),
    val rating: Double? = null,
    val ratingCount: Int? = null,
    val views: Int? = null,
    val favorites: Int? = null,
    val wordCount: Int? = null,
    val seriesWords: Int? = null,
    val published: String? = null,
    val chapter: Int? = null,
    val hosted: Boolean = false,
    val gone: Boolean = false,
)

data class LitXdbLookupSuggestion(val name: String, val count: Int? = null)

data class LitXdbSearchPage(
    val total: Int,
    val items: List<LitXdbSearchItem>,
    val page: Int,
    val pageSize: Int,
) {
    val totalPages: Int
        get() = if (pageSize <= 0) {
            0
        } else {
            ((total.toLong().coerceAtLeast(0L) + pageSize - 1L) / pageSize)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()
        }

    val hasPrevious: Boolean get() = page > 0
    val hasNext: Boolean get() = page + 1 < totalPages
}
