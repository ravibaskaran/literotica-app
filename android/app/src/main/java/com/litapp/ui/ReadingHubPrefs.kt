package com.litapp.ui

/** Shared preference keys and defaults for the Reading hub toggles. */
internal object ReadingHubPrefs {
    const val COUNTS_KEY = "reading_hub_counts"
    const val SUGGESTIONS_KEY = "reading_hub_suggestions"
    const val DEFAULT_COUNTS = true
    const val DEFAULT_SUGGESTIONS = false

    fun state(counts: Boolean?, suggestions: Boolean?): ReadingHubToggleState =
        ReadingHubToggleState(
            counts = counts ?: DEFAULT_COUNTS,
            suggestions = suggestions ?: DEFAULT_SUGGESTIONS,
        )

    fun read(store: ReadingHubToggleState, counts: Boolean?, suggestions: Boolean?): ReadingHubToggleState =
        ReadingHubToggleState(
            counts = counts ?: store.counts,
            suggestions = suggestions ?: store.suggestions,
        )
}

internal data class ReadingHubToggleState(
    val counts: Boolean,
    val suggestions: Boolean,
) {
    fun withCounts(enabled: Boolean): ReadingHubToggleState = copy(counts = enabled)
    fun withSuggestions(enabled: Boolean): ReadingHubToggleState = copy(suggestions = enabled)
}
