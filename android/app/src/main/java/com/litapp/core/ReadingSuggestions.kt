package com.litapp.core

import com.litapp.data.ReadingStatus
import com.litapp.data.SavedSearch
import com.litapp.data.SearchFilters
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia

data class ReadingSuggestion(
    val workId: String,
    val title: String,
    val author: String,
    val reason: String,
)

private data class SavedSearchRule(
    val name: String,
    val categories: Set<String>,
    val excludedCategories: Set<String>,
    val author: String?,
)

private fun normalized(value: String): String = value.trim().lowercase()

private fun unescapeJson(value: String): String = buildString {
    var escaping = false
    for (char in value) {
        if (escaping) {
            append(char)
            escaping = false
        } else if (char == '\\') {
            escaping = true
        } else {
            append(char)
        }
    }
}

private fun quotedJsonValues(fragment: String): Set<String> =
    Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(fragment)
        .map { unescapeJson(it.groupValues[1]).trim() }
        .filter { it.isNotEmpty() }
        .map { it.lowercase() }
        .toSet()

private fun jsonStringArray(payload: String, key: String): Set<String> {
    val match = Regex("\"$key\"\\s*:\\s*\\[([^\\]]*)\\]").find(payload) ?: return emptySet()
    return quotedJsonValues(match.groupValues[1])
}

private fun jsonOptionalString(payload: String, key: String): String? {
    val match = Regex("\"$key\"\\s*:\\s*(null|\"((?:[^\"\\\\]|\\\\.)*)\")").find(payload) ?: return null
    if (match.groupValues[1] == "null") return null
    return unescapeJson(match.groupValues[2]).trim().takeIf { it.isNotEmpty() }?.lowercase()
}

private fun savedSearchRules(savedSearches: List<SavedSearch>): List<SavedSearchRule> =
    savedSearches.map { saved ->
        SavedSearchRule(
            name = saved.name,
            categories = jsonStringArray(saved.payload, "categories"),
            excludedCategories = jsonStringArray(saved.payload, "excludedCategories"),
            author = jsonOptionalString(saved.payload, "author"),
        )
    }

/**
 * Explainable local-only suggestions from known work metadata, reading history,
 * active search exclusions/hide-read and saved-search categories/authors.
 * Never reads remote submissions or invents tag metadata for local works.
 */
internal fun buildLocalSuggestions(
    history: List<Work>,
    candidates: List<Work>,
    readingStates: Map<String, ReadingStatus>,
    filters: SearchFilters,
    savedSearches: List<SavedSearch>,
    limit: Int = 3,
): List<ReadingSuggestion> {
    if (history.isEmpty() || limit <= 0) return emptyList()
    val recentHistory = history.filter { it.id.isNotBlank() }
    if (recentHistory.isEmpty()) return emptyList()
    val historyIds = recentHistory.map { it.id }.toSet()
    val excludedCategories = filters.excludedCategories
        .map(::normalized)
        .filter { it.isNotEmpty() }
        .toSet()
    val rules = savedSearchRules(savedSearches)
    val seenIds = mutableSetOf<String>()
    data class Ranked(val suggestion: ReadingSuggestion, val historyIndex: Int, val reasonPriority: Int)
    val ranked = mutableListOf<Ranked>()
    for (candidate in candidates) {
        if (candidate.id.isBlank() || !seenIds.add(candidate.id)) continue
        if (candidate.id in historyIds) continue
        if (candidate.isDeferredMedia()) continue
        val category = normalized(candidate.category)
        if (category.isNotEmpty() && category in excludedCategories) continue
        val status = readingStates[candidate.id] ?: ReadingStatus.Unread
        if (status == ReadingStatus.Completed) continue
        if (filters.hideRead && status != ReadingStatus.Unread) continue

        var matchIndex = -1
        var reasonPriority = 2
        var reason: String? = null
        for ((index, read) in recentHistory.withIndex()) {
            if (candidate.author.isNotBlank() && normalized(candidate.author) == normalized(read.author)) {
                matchIndex = index
                reasonPriority = 0
                reason = "More by ${candidate.author}"
                break
            }
            if (category.isNotEmpty() && category == normalized(read.category)) {
                matchIndex = index
                reasonPriority = 1
                reason = "Because you read ${candidate.category} stories"
                break
            }
        }
        if (reason == null) {
            val author = normalized(candidate.author)
            val saved = rules.firstOrNull { rule ->
                (category.isNotEmpty() && category in rule.categories) ||
                    (author.isNotEmpty() && rule.author == author)
            }?.takeIf { rule -> category.isEmpty() || category !in rule.excludedCategories }
            if (saved != null && saved.name.isNotBlank()) {
                matchIndex = recentHistory.size
                reasonPriority = 2
                reason = "In your saved search ${saved.name}"
            }
        }
        val resolvedReason = reason ?: continue
        ranked += Ranked(
            suggestion = ReadingSuggestion(
                workId = candidate.id,
                title = candidate.title,
                author = candidate.author,
                reason = resolvedReason,
            ),
            historyIndex = matchIndex,
            reasonPriority = reasonPriority,
        )
    }
    return ranked
        .sortedWith(
            compareBy<Ranked> { it.historyIndex }
                .thenBy { it.reasonPriority }
                .thenBy { it.suggestion.title.lowercase() }
                .thenBy { it.suggestion.workId },
        )
        .map { it.suggestion }
        .take(limit)
}
