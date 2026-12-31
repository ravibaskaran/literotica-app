package com.litapp.ui

import com.litapp.core.PaginatedReadingLayout
import com.litapp.core.PaginationOptions
import com.litapp.core.anchorForDisplayPage
import com.litapp.core.displayPageForAnchor
import com.litapp.core.paginateBlocks
import com.litapp.data.Block
import com.litapp.listen.ListenPlaybackStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditReader0_4_21Test {

    private fun paginatedLayout(): PaginatedReadingLayout = paginateBlocks(
        blocks = listOf(
            Block(ordinal = 0L, chapterIndex = 0L, text = "a".repeat(10)),
            Block(ordinal = 1L, chapterIndex = 0L, text = "b".repeat(10)),
            Block(ordinal = 2L, chapterIndex = 0L, text = "c".repeat(10)),
        ),
        options = PaginationOptions(charBudget = 10, paragraphGapChars = 0),
    )

    @Test
    fun settingsReflowRestoresPendingPostFlushScrollNotStaleFocus() {
        val settings = ReaderSettings()
        val tracker = ReaderRestoreTriggerTracker()
        assertFalse("initial restore must not be treated as a settings reflow", tracker.shouldFlushPendingCandidate(settings))
        assertFalse("repeating the same settings is not a reflow", tracker.shouldFlushPendingCandidate(settings))
        assertTrue("changed settings must flush the pending accepted scroll", tracker.shouldFlushPendingCandidate(settings.copy(fontScale = 1.2f)))
        assertFalse("a later programmatic focus restore is not a reflow", tracker.shouldFlushPendingCandidate(settings.copy(fontScale = 1.2f)))

        val staleFocus = 5L
        val staleOffset = 50L
        val pending = ProseViewportCandidate(20L, 20L)
        var livePassive: ReaderPositionTarget? = ReaderPositionTarget(staleFocus, staleOffset)
        var lastCommitted: ProseViewportCandidate? = null
        var saved: ProseViewportCandidate? = null
        val currentGeneration = 0L
        fun flush(candidate: ProseViewportCandidate?, capturedGeneration: Long) {
            if (candidate != null && shouldCommitProseViewportSave(
                    candidate,
                    lastCommitted,
                    capturedGeneration,
                    currentGeneration,
                )
            ) {
                saved = candidate
                lastCommitted = candidate
                livePassive = ReaderPositionTarget(candidate.ordinal, candidate.utf16Offset)
            }
        }

        flush(pending, capturedGeneration = 0L)
        val restored = resolveProseRestoreTarget(
            passivePosition = livePassive,
            focusOrdinal = staleFocus,
            restoredOrdinal = staleFocus,
            selectedOffset = staleOffset,
        )
        assertEquals(pending, saved)
        assertEquals(ProseRestoreTarget(20L, 20L), restored)
        assertEquals(saved?.ordinal, restored?.ordinal)
        assertEquals(saved?.utf16Offset, restored?.utf16Offset)
        assertFalse("old sampler finally stays idempotent", shouldCommitProseViewportSave(
            pending,
            lastCommitted,
            capturedSelectionGeneration = 0L,
            currentSelectionGeneration = currentGeneration,
        ))
    }

    @Test
    fun programmaticJumpWithNewGenerationRejectsPendingCandidate() {
        val pending = ProseViewportCandidate(20L, 20L)
        val lastCommitted: ProseViewportCandidate? = null
        val currentGeneration = 1L
        assertFalse(
            shouldCommitProseViewportSave(
                pending,
                lastCommitted,
                capturedSelectionGeneration = 0L,
                currentSelectionGeneration = currentGeneration,
            ),
        )
        val liveTarget = ReaderPositionTarget(30L, 4L)
        assertEquals(
            ProseRestoreTarget(30L, 4L),
            resolveProseRestoreTarget(
                passivePosition = liveTarget,
                focusOrdinal = 30L,
                restoredOrdinal = 5L,
                selectedOffset = 0L,
            ),
        )
    }

    @Test
    fun explicitSelectionWinsOverOlderPassivePositionForReflowRestore() {
        assertEquals(
            ProseRestoreTarget(40L, 9L),
            resolveProseRestoreTarget(
                passivePosition = ReaderPositionTarget(20L, 20L),
                focusOrdinal = 20L,
                restoredOrdinal = 10L,
                selectedOffset = 9L,
                selectedOrdinal = 40L,
                hasExplicitSelection = true,
                passiveSinceSelection = false,
            ),
        )
        assertEquals(
            ProseRestoreTarget(20L, 20L),
            resolveProseRestoreTarget(
                passivePosition = ReaderPositionTarget(20L, 20L),
                focusOrdinal = 20L,
                restoredOrdinal = 10L,
                selectedOffset = 9L,
                selectedOrdinal = 40L,
                hasExplicitSelection = true,
                passiveSinceSelection = true,
            ),
        )
    }

    @Test
    fun paginatedDisplayPageUsesPassivePositionInsteadOfOlderFocus() {
        val layout = paginatedLayout()
        val third = anchorForDisplayPage(layout, 2)!!
        assertEquals(
            2,
            resolveReaderDisplayPageIndex(
                layout,
                focusOrdinal = 0L,
                selectedOrdinal = 0L,
                selectedOffset = 0L,
                passivePosition = ReaderPositionTarget(third.ordinal, third.utf16Offset.toLong()),
                hasExplicitSelection = false,
                passiveSinceSelection = false,
            ),
        )
    }

    @Test
    fun initialAndClampedRestoreTargetsStayUnchanged() {
        assertNull(resolveProseRestoreTarget(null, null, null, 0L))
        assertEquals(
            ProseRestoreTarget(9L, 4L),
            resolveProseRestoreTarget(
                passivePosition = null,
                focusOrdinal = 9L,
                restoredOrdinal = 20L,
                selectedOffset = 4L,
            ),
        )
    }

    @Test
    fun paginatedDisplayPageFollowsProgrammaticPositionAndKeepsManualStartAnchor() {
        val layout = paginatedLayout()
        assertEquals(3, layout.displayPageCount)
        val first = anchorForDisplayPage(layout, 0)!!
        val second = anchorForDisplayPage(layout, 1)!!
        val third = anchorForDisplayPage(layout, 2)!!

        assertEquals(
            0,
            resolveReaderDisplayPageIndex(
                layout,
                focusOrdinal = first.ordinal,
                selectedOrdinal = first.ordinal,
                selectedOffset = first.utf16Offset.toLong(),
                passivePosition = null,
                hasExplicitSelection = false,
                passiveSinceSelection = false,
            ),
        )
        assertEquals(
            2,
            resolveReaderDisplayPageIndex(
                layout,
                focusOrdinal = third.ordinal,
                selectedOrdinal = third.ordinal,
                selectedOffset = third.utf16Offset.toLong(),
                passivePosition = ReaderPositionTarget(third.ordinal, third.utf16Offset.toLong()),
                hasExplicitSelection = false,
                passiveSinceSelection = true,
            ),
        )
        // Manual Next/Previous selects the new page's start anchor, so resolving
        // that position yields the page already shown and cannot fight the turn.
        assertEquals(1, displayPageForAnchor(layout, second))
        assertEquals(
            1,
            resolveReaderDisplayPageIndex(
                layout,
                focusOrdinal = first.ordinal,
                selectedOrdinal = second.ordinal,
                selectedOffset = second.utf16Offset.toLong(),
                passivePosition = null,
                hasExplicitSelection = true,
                passiveSinceSelection = false,
            ),
        )
        // A later passive reading position wins over an older explicit selection.
        assertEquals(
            2,
            resolveReaderDisplayPageIndex(
                layout,
                focusOrdinal = third.ordinal,
                selectedOrdinal = first.ordinal,
                selectedOffset = first.utf16Offset.toLong(),
                passivePosition = ReaderPositionTarget(third.ordinal, third.utf16Offset.toLong()),
                hasExplicitSelection = true,
                passiveSinceSelection = true,
            ),
        )
        assertEquals(
            0,
            resolveReaderDisplayPageIndex(
                PaginatedReadingLayout(),
                null,
                null,
                0L,
                null,
                false,
                false,
            ),
        )
    }

    @Test
    fun pausedAndPlayingListenSessionsSuspendReaderDragWithoutTerminalStates() {
        for (status in listOf(
            ListenPlaybackStatus.Preparing,
            ListenPlaybackStatus.Playing,
            ListenPlaybackStatus.Paused,
            ListenPlaybackStatus.PausedForPrivacy,
            ListenPlaybackStatus.PausedForFocus,
            ListenPlaybackStatus.Gap,
        )) {
            assertTrue("expected live session for $status", listenFollowSessionIsLive("work:a", status))
        }
        for (status in listOf(
            ListenPlaybackStatus.Idle,
            ListenPlaybackStatus.Completed,
            ListenPlaybackStatus.Exhausted,
            ListenPlaybackStatus.Failed,
        )) {
            assertFalse("terminal/idle session must not suspend follow: $status", listenFollowSessionIsLive("work:a", status))
        }
        assertFalse(listenFollowSessionIsLive(null, ListenPlaybackStatus.Playing))
    }

    @Test
    fun notificationPermissionIsRequestedOnlyOnTiramisuWithActivityAndNoGrant() {
        assertFalse(requiresListenNotificationPermission(sdkInt = 32, hasActivity = true, permissionGranted = false))
        assertFalse(requiresListenNotificationPermission(sdkInt = 33, hasActivity = false, permissionGranted = false))
        assertFalse(requiresListenNotificationPermission(sdkInt = 33, hasActivity = true, permissionGranted = true))
        assertTrue(requiresListenNotificationPermission(sdkInt = 33, hasActivity = true, permissionGranted = false))
        assertTrue(requiresListenNotificationPermission(sdkInt = 34, hasActivity = true, permissionGranted = false))
    }
}
