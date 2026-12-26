package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkAnchorPolicyTest {
    @Test
    fun viewportSampleCapturedBeforeSelectionCannotOverrideIt() {
        assertFalse(proseCandidateIsCurrent(capturedSelectionGeneration = 2L, currentSelectionGeneration = 3L))
        assertTrue(proseCandidateIsCurrent(capturedSelectionGeneration = 3L, currentSelectionGeneration = 3L))
        // Selected A remains the anchor when the stale B sample is rejected.
        val candidate = bookmarkAnchor(
            explicitSelection = true,
            selectedOrdinal = 2,
            selectedOffset = 10,
            passiveOrdinal = 9,
            passiveOffset = 5,
            blockCount = 20,
            passiveIsNewer = false,
        )
        assertEquals(BookmarkAnchorCandidate(2, 10), candidate)
    }

    @Test
    fun withoutExplicitSelectionPassiveAnchorBeatsStaleRestoredSelection() {
        val candidate = bookmarkAnchor(
            explicitSelection = false,
            selectedOrdinal = 0,
            selectedOffset = 0,
            passiveOrdinal = 12,
            passiveOffset = 34,
            blockCount = 50,
        )
        assertEquals(BookmarkAnchorCandidate(12, 34), candidate)
    }

    @Test
    fun freshStoryScrollThenBookmarkUsesPassiveWhenSelectionIsNull() {
        val candidate = bookmarkAnchor(
            explicitSelection = false,
            selectedOrdinal = null,
            selectedOffset = 0,
            passiveOrdinal = 4,
            passiveOffset = 19,
            blockCount = 10,
        )
        assertEquals(BookmarkAnchorCandidate(4, 19), candidate)
    }

    @Test
    fun explicitSelectionIsPreservedEvenWhenPassiveIsNewer() {
        val candidate = bookmarkAnchor(
            explicitSelection = true,
            selectedOrdinal = 8,
            selectedOffset = 3,
            passiveOrdinal = 12,
            passiveOffset = 34,
            blockCount = 50,
        )
        assertEquals(BookmarkAnchorCandidate(8, 3), candidate)
    }

    @Test
    fun tapAScrollToBThenBookmarkUsesNewerPassiveWithoutClearingSelection() {
        val candidate = bookmarkAnchor(
            explicitSelection = true,
            selectedOrdinal = 3,
            selectedOffset = 7,
            passiveOrdinal = 18,
            passiveOffset = 42,
            blockCount = 50,
            passiveIsNewer = true,
        )
        assertEquals(BookmarkAnchorCandidate(18, 42), candidate)
    }

    @Test
    fun deliberateSelectionWithoutNewerScrollStillWins() {
        val candidate = bookmarkAnchor(
            explicitSelection = true,
            selectedOrdinal = 3,
            selectedOffset = 7,
            passiveOrdinal = 18,
            passiveOffset = 42,
            blockCount = 50,
            passiveIsNewer = false,
        )
        assertEquals(BookmarkAnchorCandidate(3, 7), candidate)
    }

    @Test
    fun reopenAtBThenBookmarkingAgainMatchesTheSamePosition() {
        val saved = BookmarkTap("work:a", 7, 18, 42)
        val reopened = BookmarkTap("work:a", 7, 18, 42)
        assertTrue(isSameBookmarkPosition(saved, reopened))
        assertTrue(isAccidentalDuplicateBookmark(saved, 1_000, reopened, 1_400))
    }

    @Test
    fun invalidPassiveFallsBackToSelectedAndInvalidAllReturnsNull() {
        assertEquals(
            BookmarkAnchorCandidate(2, 5),
            bookmarkAnchor(
                explicitSelection = false,
                selectedOrdinal = 2,
                selectedOffset = 5,
                passiveOrdinal = 99,
                passiveOffset = 0,
                blockCount = 10,
            ),
        )
        assertNull(
            bookmarkAnchor(
                explicitSelection = false,
                selectedOrdinal = null,
                selectedOffset = 0,
                passiveOrdinal = null,
                passiveOffset = 0,
                blockCount = 0,
            ),
        )
        assertNull(
            bookmarkAnchor(
                explicitSelection = true,
                selectedOrdinal = 1,
                selectedOffset = -1,
                passiveOrdinal = 2,
                passiveOffset = -3,
                blockCount = 10,
            ),
        )
    }

    @Test
    fun accidentalDuplicateTapIsOnlySuppressedInsideWindowForSameCandidate() {
        val tap = BookmarkTap("work:a", 7, 4, 19)
        assertFalse(isAccidentalDuplicateBookmark(null, 0, tap, 1_000))
        assertTrue(isAccidentalDuplicateBookmark(tap, 1_000, tap, 1_200))
        assertFalse(isAccidentalDuplicateBookmark(tap, 1_000, tap, 2_600))
        assertFalse(isAccidentalDuplicateBookmark(tap, 1_000, tap.copy(ordinal = 5), 1_200))
        assertFalse(isAccidentalDuplicateBookmark(tap, 1_000, tap, 999))
    }

    @Test
    fun existingBookmarkAtSamePositionIsNotDuplicatedLater() {
        val tap = BookmarkTap("work:a", 7, 4, 19)
        assertTrue(isSameBookmarkPosition(tap, tap.copy()))
        assertFalse(isSameBookmarkPosition(tap, tap.copy(revisionId = 8)))
        assertFalse(isSameBookmarkPosition(tap, tap.copy(ordinal = 5)))
        assertFalse(isSameBookmarkPosition(tap, tap.copy(utf16Offset = 20)))
        assertFalse(isSameBookmarkPosition(tap, tap.copy(workId = "work:b")))
    }

    @Test
    fun savedBookmarkFeedbackIsClearAndDistinctFromAutoResume() {
        assertEquals("Bookmark saved at paragraph 5.", bookmarkSavedMessage(4))
        assertEquals("Bookmark already saved here.", bookmarkAlreadySavedMessage())
        assertEquals("Choose a passage before bookmarking.", bookmarkUnavailableMessage())
        assertEquals("Couldn't save bookmark.", bookmarkSaveFailedMessage())
    }
}
