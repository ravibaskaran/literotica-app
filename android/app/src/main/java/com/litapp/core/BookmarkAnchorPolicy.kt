package com.litapp.core

/** One candidate position for a bookmark, before the core resolves it to an anchor. */
data class BookmarkAnchorCandidate(
    val ordinal: Long,
    val utf16Offset: Long,
)

/** Identity of a recent bookmark tap, used to suppress an accidental double tap. */
data class BookmarkTap(
    val workId: String,
    val revisionId: Long,
    val ordinal: Long,
    val utf16Offset: Long,
)

internal const val BOOKMARK_DUPLICATE_TAP_WINDOW_MS = 1_500L

/** A viewport candidate captured before an explicit selection must not overwrite it. */
internal fun proseCandidateIsCurrent(capturedSelectionGeneration: Long, currentSelectionGeneration: Long): Boolean =
    capturedSelectionGeneration == currentSelectionGeneration

/**
 * Picks the bookmark anchor:
 * - a passive reading position recorded after a deliberate selection wins, so
 *   tapping A, scrolling to B and bookmarking reopens at B while the reader's
 *   selection marker stays untouched;
 * - otherwise an intentional explicit selection wins over an older passive
 *   sample;
 * - without a selection, the valid passive reading position wins over a stale
 *   auto-resume `selectedOrdinal`;
 * - the selected/focus position is only the fallback when no passive sample exists.
 *
 * [passiveIsNewer] must be true only when a passive viewport sample committed
 * after the current explicit selection.
 */
internal fun bookmarkAnchor(
    explicitSelection: Boolean,
    selectedOrdinal: Long?,
    selectedOffset: Long,
    passiveOrdinal: Long?,
    passiveOffset: Long,
    blockCount: Long,
    passiveIsNewer: Boolean = false,
): BookmarkAnchorCandidate? {
    fun valid(ordinal: Long?, offset: Long): BookmarkAnchorCandidate? =
        if (ordinal != null && blockCount > 0L && ordinal in 0 until blockCount && offset >= 0L) {
            BookmarkAnchorCandidate(ordinal, offset)
        } else {
            null
        }

    val selected = valid(selectedOrdinal, selectedOffset)
    val passive = valid(passiveOrdinal, passiveOffset)
    return when {
        !explicitSelection -> passive ?: selected
        passiveIsNewer -> passive ?: selected
        else -> selected ?: passive
    }
}

internal fun isAccidentalDuplicateBookmark(
    last: BookmarkTap?,
    lastAtMs: Long,
    candidate: BookmarkTap,
    nowMs: Long,
): Boolean = last != null &&
    last == candidate &&
    nowMs >= lastAtMs &&
    nowMs - lastAtMs < BOOKMARK_DUPLICATE_TAP_WINDOW_MS

internal fun isSameBookmarkPosition(first: BookmarkTap, second: BookmarkTap): Boolean =
    first.workId == second.workId &&
        first.revisionId == second.revisionId &&
        first.ordinal == second.ordinal &&
        first.utf16Offset == second.utf16Offset

internal fun bookmarkSavedMessage(ordinal: Long): String =
    "Bookmark saved at paragraph ${ordinal + 1}."

internal fun bookmarkAlreadySavedMessage(): String = "Bookmark already saved here."

internal fun bookmarkUnavailableMessage(): String = "Choose a passage before bookmarking."

internal fun bookmarkSaveFailedMessage(): String = "Couldn't save bookmark."
