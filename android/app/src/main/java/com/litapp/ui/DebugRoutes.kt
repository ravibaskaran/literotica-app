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
        val work: Work? = state.works.firstOrNull { it.blockCount > 0 } ?: state.works.firstOrNull()
        when (route) {
            "browse" -> state.tab = Route.Browse
            "search" -> state.tab = Route.Search
            "live-account" -> state.tab = Route.LiveAccount
            "library", "downloads" -> state.tab = Route.Library
            "history" -> state.tab = Route.History
            "lists" -> state.tab = Route.DeviceLists
            "offline" -> state.tab = Route.Offline
            "privacy" -> state.tab = Route.Privacy
            "appearance" -> state.tab = Route.Appearance
            "details" -> work?.let { state.openDetails(it) }
            "reader" -> work?.let { state.openReader(it) }
            "contents" -> work?.let { state.openContents(it, 0) }
            "bookmarks" -> work?.let { state.openContents(it, 1) }
            "find" -> work?.let { state.openFind(it) }
            "reader-settings" -> state.tab = Route.ReaderSettings
            "save" -> work?.let { state.openSaveDestination(it) }
            "bookmark-now" -> work?.let {
                state.openReader(it, 0L, 0L)
                state.bookmark("Saved marker")
            }
            else -> Unit
        }
    }
}
