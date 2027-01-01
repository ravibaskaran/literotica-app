package com.litapp.core

/**
 * TAG67: cleaned preview of the tags one story already carries.
 *
 * Pure policy so both info surfaces (Reading Desk StoryInfoPanel and the Reader Info tab) show
 * the same three tags without a request, a schema change or a second source of truth. Callers
 * pass the tags of the same work only: a mapped [LiveSubmission], or nothing.
 */
data class StoryTagPreview(
    val visible: List<String>,
    val remainingCount: Int,
) {
    val totalCount: Int get() = visible.size + remainingCount
}

const val STORY_TAG_PREVIEW_LIMIT = 3

/**
 * Up to [limit] distinct cleaned tags in the order the source supplied them, plus the count left
 * over. No ranking is inferred: an upstream list without genuine per-story ordering keeps its
 * order here. Returns null when no same-story tag survives cleanup, so callers omit the block
 * instead of showing an empty "Tags" label. A non-positive [limit] has nothing to show and
 * returns null.
 */
fun storyTagPreview(tags: List<String>?, limit: Int = STORY_TAG_PREVIEW_LIMIT): StoryTagPreview? {
    if (limit <= 0 || tags == null) return null
    val cleaned = ArrayList<String>(tags.size)
    val seen = HashSet<String>(tags.size)
    for (raw in tags) {
        val text = cleanStoryTag(raw)
        if (text.isEmpty()) continue
        // Dedupe case-insensitively, keeping the first spelling the source used.
        if (seen.add(text.lowercase())) cleaned.add(text)
    }
    if (cleaned.isEmpty()) return null
    if (cleaned.size <= limit) return StoryTagPreview(cleaned.toList(), 0)
    return StoryTagPreview(cleaned.subList(0, limit).toList(), cleaned.size - limit)
}

private val TAG_WHITESPACE = Regex("\\s+")

/** Trim, drop markup-only values and collapse mixed whitespace; keeps the display spelling. */
private fun cleanStoryTag(raw: String): String {
    val text = TAG_WHITESPACE.replace(LiteroticaApiClient.stripHtml(raw), " ").trim()
    if (text.isEmpty()) return ""
    if (text.none { it.isLetterOrDigit() }) return ""
    return text
}
