package com.litapp.ui

import com.litapp.account.NativeAuthMode
import com.litapp.core.proseCandidateIsCurrent
import com.litapp.listen.ListenAnchor
import com.litapp.listen.ListenPlaybackStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditState0_4_21Test {

    @Test
    fun paused_live_listen_session_suspends_follow() {
        assertTrue(listenFollowSessionIsLive("lit:story", ListenPlaybackStatus.Playing))
        assertTrue(listenFollowSessionIsLive("lit:story", ListenPlaybackStatus.Preparing))
        assertTrue(listenFollowSessionIsLive("lit:story", ListenPlaybackStatus.Paused))
        assertTrue(listenFollowSessionIsLive("lit:story", ListenPlaybackStatus.PausedForPrivacy))
        assertTrue(listenFollowSessionIsLive("lit:story", ListenPlaybackStatus.PausedForFocus))
        assertTrue(listenFollowSessionIsLive("lit:story", ListenPlaybackStatus.Gap))
        assertFalse(listenFollowSessionIsLive("lit:story", ListenPlaybackStatus.Idle))
        assertFalse(listenFollowSessionIsLive("lit:story", ListenPlaybackStatus.Completed))
        assertFalse(listenFollowSessionIsLive("lit:story", ListenPlaybackStatus.Failed))
        assertFalse(listenFollowSessionIsLive("lit:story", ListenPlaybackStatus.Exhausted))
        assertFalse(listenFollowSessionIsLive(null, ListenPlaybackStatus.Paused))
    }

    @Test
    fun explicit_selection_wins_over_stale_passive_anchor_but_newer_passive_wins() {
        assertEquals(
            ListenAnchor(ordinal = 4L, utf16Offset = 12L),
            preferredReaderListenAnchor(
                hasExplicitSelection = true,
                passiveSinceSelection = false,
                selectedOrdinal = 4L,
                selectedOffset = 12L,
                passiveOrdinal = 1L,
                passiveOffset = 3L,
                focusOrdinal = 1L,
                restoredOrdinal = 0L,
                restoredOffset = 0L,
            ),
        )
        assertEquals(
            ListenAnchor(ordinal = 6L, utf16Offset = 9L),
            preferredReaderListenAnchor(
                hasExplicitSelection = true,
                passiveSinceSelection = true,
                selectedOrdinal = 4L,
                selectedOffset = 12L,
                passiveOrdinal = 6L,
                passiveOffset = 9L,
                focusOrdinal = 1L,
                restoredOrdinal = 0L,
                restoredOffset = 0L,
            ),
        )
        // No explicit selection keeps the passive-first behavior.
        assertEquals(
            ListenAnchor(ordinal = 2L, utf16Offset = 5L),
            preferredReaderListenAnchor(
                hasExplicitSelection = false,
                passiveSinceSelection = false,
                selectedOrdinal = 4L,
                selectedOffset = 12L,
                passiveOrdinal = 2L,
                passiveOffset = 5L,
                focusOrdinal = 1L,
                restoredOrdinal = 0L,
                restoredOffset = 0L,
            ),
        )
    }

    @Test
    fun listen_anchor_falls_back_and_clamps_offsets() {
        assertEquals(
            ListenAnchor(ordinal = 7L, utf16Offset = 0L),
            preferredReaderListenAnchor(
                hasExplicitSelection = true,
                passiveSinceSelection = false,
                selectedOrdinal = null,
                selectedOffset = 0L,
                passiveOrdinal = null,
                passiveOffset = null,
                focusOrdinal = 7L,
                restoredOrdinal = 3L,
                restoredOffset = 4L,
            ),
        )
        assertEquals(
            ListenAnchor(ordinal = 3L, utf16Offset = 4L),
            preferredReaderListenAnchor(
                hasExplicitSelection = false,
                passiveSinceSelection = false,
                selectedOrdinal = null,
                selectedOffset = 0L,
                passiveOrdinal = null,
                passiveOffset = null,
                focusOrdinal = null,
                restoredOrdinal = 3L,
                restoredOffset = 4L,
            ),
        )
        assertEquals(
            ListenAnchor(ordinal = 2L, utf16Offset = 0L),
            preferredReaderListenAnchor(
                hasExplicitSelection = true,
                passiveSinceSelection = false,
                selectedOrdinal = 2L,
                selectedOffset = -5L,
                passiveOrdinal = null,
                passiveOffset = null,
                focusOrdinal = null,
                restoredOrdinal = null,
                restoredOffset = null,
            ),
        )
        assertEquals(
            ListenAnchor(0L, 0L),
            preferredReaderListenAnchor(
                hasExplicitSelection = false,
                passiveSinceSelection = false,
                selectedOrdinal = null,
                selectedOffset = 0L,
                passiveOrdinal = null,
                passiveOffset = null,
                focusOrdinal = null,
                restoredOrdinal = null,
                restoredOffset = null,
            ),
        )
    }

    @Test
    fun programmatic_listen_paragraph_jump_invalidates_pending_prose_candidate() {
        val oldGeneration = 5L
        assertEquals(5L, nextListenFollowSelectionGeneration(2L, 2L, 4L, 4L, oldGeneration))
        val offsetGeneration = nextListenFollowSelectionGeneration(2L, 2L, 4L, 9L, oldGeneration)
        assertEquals(6L, offsetGeneration)
        val nextGeneration = nextListenFollowSelectionGeneration(2L, 3L, 4L, 0L, oldGeneration)
        assertEquals(6L, nextGeneration)
        assertFalse(proseCandidateIsCurrent(oldGeneration, nextGeneration))
        assertTrue(proseCandidateIsCurrent(nextGeneration, nextGeneration))
    }

    @Test
    fun persistent_auth_transition_fences_vault_but_session_only_does_not() {
        assertTrue(shouldFenceMemberVault(NativeAuthMode.Persistent, canSaveToken = true))
        assertFalse(shouldFenceMemberVault(NativeAuthMode.Persistent, canSaveToken = false))
        assertFalse(shouldFenceMemberVault(NativeAuthMode.SessionOnly, canSaveToken = false))
        assertFalse(shouldFenceMemberVault(NativeAuthMode.SessionOnly, canSaveToken = true))
        assertFalse(shouldFenceMemberVault(NativeAuthMode.Unavailable, canSaveToken = false))
    }

    @Test
    fun browse_home_mode_changes_only_collapse_browse_home_panels() {
        assertTrue(storyInfoPanelBelongsToBrowseHome("BrowseHome|new|q17|p1|s0"))
        assertTrue(storyInfoPanelBelongsToBrowseHome("Browse|category-feed|q17|p0|s0"))
        assertTrue(storyInfoPanelBelongsToBrowseHome("NewStories|new|q17|p2|s0"))
        assertFalse(storyInfoPanelBelongsToBrowseHome("Search|results|q17|p0|s0"))
        assertFalse(storyInfoPanelBelongsToBrowseHome("Library|downloads"))
        assertFalse(storyInfoPanelBelongsToBrowseHome("AccountList|list:4|q17|p0|s1"))
        assertFalse(storyInfoPanelBelongsToBrowseHome("Details|similar|q17|p0|s0"))
    }

    @Test
    fun stale_list_identity_panel_does_not_consume_back() {
        val currentSearchKey = StoryDisclosureState.listKey("Search", "results", query = "new query")
        val oldSearchKey = StoryDisclosureState.listKey("Search", "results", query = "old query")
        assertTrue(storyInfoPanelOwnedBy(Route.Search, currentSearchKey, currentSearchKey, null))
        assertFalse(storyInfoPanelOwnedBy(Route.Search, oldSearchKey, currentSearchKey, null))

        val browseNewKey = StoryDisclosureState.listKey("BrowseHome", "new", page = 2)
        val staleBrowsePage = StoryDisclosureState.listKey("BrowseHome", "new", page = 1)
        assertTrue(storyInfoPanelOwnedBy(Route.Browse, browseNewKey, browseNewKey, null))
        assertFalse(storyInfoPanelOwnedBy(Route.Browse, staleBrowsePage, browseNewKey, null))
        // Browse Categories/Tags host no story list, so an old BrowseHome panel cannot consume Back.
        assertFalse(storyInfoPanelOwnedBy(Route.Browse, browseNewKey, null, null))

        val libraryDownloads = StoryDisclosureState.listKey("Library", "downloads")
        val libraryQueue = StoryDisclosureState.listKey("Library", "queue")
        assertTrue(storyInfoPanelOwnedBy(Route.Library, libraryDownloads, null, libraryDownloads))
        assertFalse(storyInfoPanelOwnedBy(Route.Library, libraryDownloads, null, libraryQueue))

        val historyKey = StoryDisclosureState.listKey("History", "local", query = "draft")
        assertTrue(storyInfoPanelOwnedBy(Route.History, historyKey, null, historyKey))
        assertFalse(storyInfoPanelOwnedBy(Route.History, historyKey, null, null))
        assertFalse(storyInfoPanelOwnedBy(Route.TagsHub, historyKey, null, historyKey))
    }
}
