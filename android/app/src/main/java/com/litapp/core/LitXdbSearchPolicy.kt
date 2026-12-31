package com.litapp.core

import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.LitXdbTagGroup
import com.litapp.data.LitXdbTagLogic
import com.litapp.data.SearchEngine
import com.litapp.data.SearchSpec

internal const val LITXDB_MAX_QUERY_CHARS = 500
internal const val LITXDB_MAX_FILTER_ITEMS = 50
internal const val LITXDB_MAX_FILTER_ITEM_CHARS = 120
internal const val LITXDB_MAX_EXCLUDED_TAGS = 20
internal const val LITXDB_MAX_TAG_GROUPS = 5
internal const val LITXDB_MAX_WORDS_BOUND = 10_000_000
internal const val LITXDB_MAX_PAGE = 10_000
internal const val LITXDB_PAGE_SIZE = 25

/** Only modes observed in the browser trace are exposed. */
internal val litxdbSupportedSorts = listOf(
    com.litapp.data.LitXdbSort.Rating,
    com.litapp.data.LitXdbSort.Newest,
    com.litapp.data.LitXdbSort.Views,
)

/** Only the four-star threshold was observed; other values remain model-valid but hidden. */
internal val litxdbExposedRatingThresholds = listOf(4)

internal fun litxdbQueryForRequest(query: String): String = query.trim()

internal fun litxdbSupportsLanguage(languageId: Int): Boolean =
    languageId == LitLanguage.English.id

internal fun litxdbLanguageError(languageId: Int): String? =
    if (litxdbSupportsLanguage(languageId)) null else "LitXDB search is available for English only."

private fun validateItem(value: String, label: String): String? {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return "$label values cannot be blank."
    if (trimmed.length > LITXDB_MAX_FILTER_ITEM_CHARS) {
        return "$label values must be $LITXDB_MAX_FILTER_ITEM_CHARS characters or fewer."
    }
    return null
}

private fun normalized(value: String): String = value.trim().lowercase()

internal fun normalizedLitxdbOptions(options: LitXdbSearchOptions): LitXdbSearchOptions =
    options.copy(
        categories = options.categories.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
        tagGroups = options.tagGroups.map { group ->
            LitXdbTagGroup(
                tags = group.tags.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
                logic = group.logic,
            )
        },
        excludedTags = options.excludedTags.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
    )

/** Returns a user-facing validation message, or null when the LitXDB options are safe to send/store. */
internal fun validateLitxdbOptions(options: LitXdbSearchOptions): String? {
    if (options.minRating != null && options.minRating !in 1..5) {
        return "Choose a rating between 1 and 5."
    }
    for ((value, label) in listOf(options.minWords to "Minimum words", options.maxWords to "Maximum words")) {
        if (value != null && value !in 1..LITXDB_MAX_WORDS_BOUND) {
            return "$label must be between 1 and $LITXDB_MAX_WORDS_BOUND."
        }
    }
    if (options.minWords != null && options.maxWords != null && options.minWords > options.maxWords) {
        return "Minimum words cannot be greater than maximum words."
    }
    if (options.sort !in litxdbSupportedSorts) return "That sort mode is not available for LitXDB."

    if (options.categories.size > LITXDB_MAX_FILTER_ITEMS) {
        return "Use at most $LITXDB_MAX_FILTER_ITEMS categories."
    }
    for (category in options.categories) {
        validateItem(category, "Category")?.let { return it }
    }
    if (options.tagGroups.size > LITXDB_MAX_TAG_GROUPS) {
        return "Use at most $LITXDB_MAX_TAG_GROUPS tag groups."
    }
    val seenTags = mutableSetOf<String>()
    var totalTags = 0
    for (group in options.tagGroups) {
        val normalizedGroup = group.tags.map { normalized(it) }.filter { it.isNotEmpty() }.distinct()
        if (normalizedGroup.isEmpty()) return "Each tag group needs at least one tag."
        for (tag in group.tags) {
            validateItem(tag, "Tag")?.let { return it }
        }
        totalTags += normalizedGroup.size
        for (tag in normalizedGroup) {
            if (!seenTags.add(tag)) return "A tag can appear in only one group."
        }
    }
    if (totalTags > LITXDB_MAX_FILTER_ITEMS) {
        return "Use at most $LITXDB_MAX_FILTER_ITEMS tags."
    }
    if (options.excludedTags.size > LITXDB_MAX_EXCLUDED_TAGS) {
        return "Exclude at most $LITXDB_MAX_EXCLUDED_TAGS tags."
    }
    val excluded = options.excludedTags.map { normalized(it) }.filter { it.isNotEmpty() }
    for (tag in options.excludedTags) {
        validateItem(tag, "Excluded tag")?.let { return it }
    }
    if (excluded.any { it in seenTags }) return "A tag cannot be both included and excluded."
    return null
}

/** Official-only remote filters must not silently cross into a LitXDB search. */
internal fun validateLitxdbSpec(spec: SearchSpec): String? {
    if (spec.engine != SearchEngine.LitXdb) return null
    if (spec.query.length > LITXDB_MAX_QUERY_CHARS) {
        return "Search query must be $LITXDB_MAX_QUERY_CHARS characters or fewer."
    }
    if (spec.sort != com.litapp.data.SearchSort.Title) {
        return "That sort choice is not available for LitXDB."
    }
    val filters = spec.filters
    if (filters.tags.isNotEmpty() ||
        filters.categories.isNotEmpty() ||
        !filters.author.isNullOrBlank() ||
        filters.popular ||
        filters.winner ||
        filters.editorsChoice ||
        filters.liveSort != null ||
        filters.excludedTags.isNotEmpty() ||
        filters.excludedCategories.isNotEmpty() ||
        filters.exactPhrase
    ) {
        return "Literotica-only filters cannot be used with LitXDB."
    }
    return validateLitxdbOptions(spec.litxdb)
}

internal fun validateLitxdbRequest(spec: SearchSpec, languageId: Int): String? =
    validateLitxdbSpec(spec) ?: litxdbLanguageError(languageId)

internal fun litxdbRequestPageSize(pageSize: Int): Int =
    pageSize.coerceIn(1, LITXDB_PAGE_SIZE)

internal fun litxdbRequestPage(page: Int): Int = page.coerceIn(0, LITXDB_MAX_PAGE)

internal fun LitXdbTagGroup.normalized(): LitXdbTagGroup = LitXdbTagGroup(
    tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
    logic = logic,
)
