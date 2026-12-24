package com.litapp.core

/**
 * Authoritative resolution of the returned story page position, shared by the
 * queue and full-fetch paths.
 *
 * PUBLIC-FOCUS-SOURCE records only `meta.pages_count` as a total. No provider-
 * approved returned-position field or revision-bound manifest has been
 * confirmed for story responses, so `current_page` and `content_page` remain
 * unconfirmed aliases and must not certify multi-page downloads. Until an
 * approved contract exists this returns Missing (single-page copies remain
 * allowed; multi-page acquisition stops early). Requested page and total page
 * count validation is unchanged.
 */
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

@Suppress("UNUSED_PARAMETER")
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
    // No approved returned-position field exists yet; observed aliases are not proof.
    return StoryPagePositionResult.Missing
}
