package com.litapp.core

import kotlin.math.floor

/**
 * Authoritative resolution of the returned story page position, shared by the
 * queue and full-fetch paths.
 *
 * Only the documented/parser aliases `current_page` and `content_page` are
 * authoritative. Other metadata fields (for example `page` or `page_number`)
 * are ignored here. Positions are documented as one-based; no zero-based
 * conversion is attempted. A JSON null is treated as absent, matching the
 * existing parser. Requested page, server evidence and total page count are
 * validated separately.
 */
private const val MAX_STORY_POSITION_TEXT_CHARS = 16

internal enum class StoryPagePositionCategory {
    Resolved,
    Missing,
    Malformed,
    Conflicting,
    OutOfRange,
    WrongForRequest,
}

internal sealed interface StoryPagePositionResult {
    val category: StoryPagePositionCategory

    data class Resolved(val position: Int) : StoryPagePositionResult {
        override val category: StoryPagePositionCategory
            get() = StoryPagePositionCategory.Resolved
    }

    data object Missing : StoryPagePositionResult {
        override val category: StoryPagePositionCategory
            get() = StoryPagePositionCategory.Missing
    }

    data object Malformed : StoryPagePositionResult {
        override val category: StoryPagePositionCategory
            get() = StoryPagePositionCategory.Malformed
    }

    data object Conflicting : StoryPagePositionResult {
        override val category: StoryPagePositionCategory
            get() = StoryPagePositionCategory.Conflicting
    }

    data object OutOfRange : StoryPagePositionResult {
        override val category: StoryPagePositionCategory
            get() = StoryPagePositionCategory.OutOfRange
    }

    data object WrongForRequest : StoryPagePositionResult {
        override val category: StoryPagePositionCategory
            get() = StoryPagePositionCategory.WrongForRequest
    }
}

/** Fixed user-safe text; never includes response values. */
internal fun StoryPagePositionResult.message(): String = when (this) {
    is StoryPagePositionResult.Resolved -> "Story page position is verified."
    StoryPagePositionResult.Missing -> "Story page position is missing."
    StoryPagePositionResult.Malformed -> "Story page position is invalid."
    StoryPagePositionResult.Conflicting -> "Story page position metadata is conflicting."
    StoryPagePositionResult.OutOfRange -> "Story page position is out of range."
    StoryPagePositionResult.WrongForRequest -> "Story page position did not match the requested page."
}

private sealed interface ParsedPosition {
    data class Valid(val position: Int) : ParsedPosition
    data object Absent : ParsedPosition
    data object Malformed : ParsedPosition
    data object OutOfRange : ParsedPosition
}

internal fun resolveStoryPagePosition(
    meta: Map<String, StoryMetaValue>,
    requestedPage: Int,
    pagesCount: Int,
): StoryPagePositionResult {
    val max = LiteroticaApiClient.MAX_STORY_PAGES
    if (pagesCount !in 1..max ||
        requestedPage !in 1..max ||
        requestedPage > pagesCount
    ) {
        return StoryPagePositionResult.OutOfRange
    }

    val present = listOf(
        meta[StoryMetaCandidate.CurrentPage.key] ?: StoryMetaValue.Absent,
        meta[StoryMetaCandidate.ContentPage.key] ?: StoryMetaValue.Absent,
    ).filter { it !is StoryMetaValue.Absent && it !is StoryMetaValue.Null }
    if (present.isEmpty()) return StoryPagePositionResult.Missing

    val parsed = present.map(::parsePositionValue)
    if (present.size > 1) {
        val valid = parsed.filterIsInstance<ParsedPosition.Valid>()
        if (valid.size != present.size || valid.map { it.position }.distinct().size != 1) {
            // Any bad alias, or differing valid aliases, is authoritative conflict.
            return StoryPagePositionResult.Conflicting
        }
    }
    val position = when (val first = parsed.first()) {
        is ParsedPosition.Valid -> first.position
        ParsedPosition.Malformed -> return StoryPagePositionResult.Malformed
        ParsedPosition.OutOfRange -> return StoryPagePositionResult.OutOfRange
        ParsedPosition.Absent -> return StoryPagePositionResult.Missing
    }
    if (position > pagesCount) return StoryPagePositionResult.OutOfRange
    if (position != requestedPage) return StoryPagePositionResult.WrongForRequest
    return StoryPagePositionResult.Resolved(position)
}

private fun parsePositionValue(value: StoryMetaValue): ParsedPosition = when (value) {
    StoryMetaValue.Absent, StoryMetaValue.Null -> ParsedPosition.Absent
    is StoryMetaValue.Integer -> {
        val raw = value.value
        if (raw in 1L..LiteroticaApiClient.MAX_STORY_PAGES.toLong()) {
            ParsedPosition.Valid(raw.toInt())
        } else {
            ParsedPosition.OutOfRange
        }
    }
    is StoryMetaValue.Decimal -> {
        val raw = value.value
        when {
            !raw.isFinite() || raw != floor(raw) -> ParsedPosition.Malformed
            raw < 1.0 || raw > LiteroticaApiClient.MAX_STORY_PAGES.toDouble() -> ParsedPosition.OutOfRange
            else -> ParsedPosition.Valid(raw.toInt())
        }
    }
    is StoryMetaValue.Text -> parsePositionText(value.value)
    is StoryMetaValue.Flag, StoryMetaValue.Other -> ParsedPosition.Malformed
}

private fun parsePositionText(raw: String): ParsedPosition {
    if (raw.length > MAX_STORY_POSITION_TEXT_CHARS) return ParsedPosition.Malformed
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ParsedPosition.Malformed
    val negative = trimmed.startsWith("-")
    val body = when {
        negative -> trimmed.drop(1)
        trimmed.startsWith("+") -> trimmed.drop(1)
        else -> trimmed
    }
    if (body.isEmpty() || body.any { it !in '0'..'9' }) return ParsedPosition.Malformed
    if (body.length > 9) return ParsedPosition.OutOfRange
    val magnitude = body.toLongOrNull() ?: return ParsedPosition.OutOfRange
    val parsed = if (negative) -magnitude else magnitude
    return if (parsed in 1L..LiteroticaApiClient.MAX_STORY_PAGES.toLong()) {
        ParsedPosition.Valid(parsed.toInt())
    } else {
        ParsedPosition.OutOfRange
    }
}
