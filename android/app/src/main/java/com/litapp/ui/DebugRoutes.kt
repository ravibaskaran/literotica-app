package com.litapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.litapp.data.Work

/**
 * Debug-only navigation for the capture harness: an intent extra names a route
 * and the app opens it, so paired light and dark captures can be taken without
 * tapping through the UI. It is wired only in debuggable builds.
 */
@Composable
fun DebugRouteEffect(state: AppState, route: String?) {
    LaunchedEffect(route, state.ready) {
        if (route == null || !state.ready) return@LaunchedEffect
        val work: Work? = state.works.firstOrNull { it.id == "work:21" }
        when (route) {
            "browse" -> state.tab = Route.Browse
            "search" -> state.tab = Route.Search
            "live-account" -> state.tab = Route.LiveAccount
            "explore" -> state.tab = Route.Explore
            "library" -> state.tab = Route.Library
            "account" -> state.tab = Route.Account
            "member-activity" -> state.tab = Route.MemberActivity
            "member-lists" -> state.tab = Route.MemberLists
            "author-workspace" -> state.tab = Route.AuthorWorkspace
            "manage-works" -> state.tab = Route.ManageWorks
            "member-settings" -> state.tab = Route.MemberSettings
            "history" -> state.tab = Route.History
            "lists" -> state.tab = Route.DeviceLists
            "downloads" -> state.tab = Route.Library
            "download-lab" -> state.tab = Route.Downloads
            "offline" -> state.tab = Route.Offline
            "privacy" -> state.tab = Route.Privacy
            "appearance" -> state.tab = Route.Appearance
            "details" -> work?.let { state.openDetails(it) }
            "details-illustrated" -> state.works.firstOrNull { it.id == "work:55" }
                ?.let { state.openDetails(it) }
            "reader" -> work?.let { state.openReader(it) }
            "poetry" -> state.works.firstOrNull { it.id == "work:60" }?.let { state.openReader(it) }
            "audio" -> state.works.firstOrNull { it.id == "work:73" }?.let { state.openReader(it) }
            "illustrated-reader" -> state.works.firstOrNull { it.id == "work:55" }?.let { state.openReader(it) }
            "contents" -> work?.let { state.openContents(it, 0) }
            "bookmarks" -> work?.let { state.openContents(it, 1) }
            "find" -> work?.let { state.openFind(it) }
            "reader-settings" -> state.tab = Route.ReaderSettings
            "save" -> work?.let { state.openSaveDestination(it) }
            // Leaves a real bookmark and a stored position behind, so the
            // Bookmarks tab and the progress lines have something to show.
            "bookmark-now" -> work?.let {
                state.openReader(it, 3L, 12L)
                state.bookmark("Keeper's lamp")
            }
            else -> Unit
        }
    }
}
