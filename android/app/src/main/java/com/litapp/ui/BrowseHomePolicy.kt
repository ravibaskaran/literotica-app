package com.litapp.ui

import com.litapp.core.LiveSubmission

/**
 * Reading Desk NX-11 home contract: the top-level Browse route opens the story-first
 * New feed by default, with Top Stories, Categories and Tags reachable in place.
 */
enum class BrowseHomeMode(val label: String) {
    New("New"),
    TopStories("Top Stories"),
    Categories("Categories"),
    Tags("Tags"),
}

internal enum class BrowseHomeSurface {
    NewStories,
    TopStories,
    Categories,
    Tags,
}

internal object BrowseHomePolicy {
    fun initialMode(): BrowseHomeMode = BrowseHomeMode.New

    fun modes(): List<BrowseHomeMode> = BrowseHomeMode.entries

    fun modeLabel(mode: BrowseHomeMode): String = mode.label

    /** Top-level Browse renders the Reading Desk home; New is always the default surface. */
    fun surfaceFor(tab: Route, mode: BrowseHomeMode): BrowseHomeSurface? = when (tab) {
        Route.Browse -> when (mode) {
            BrowseHomeMode.New -> BrowseHomeSurface.NewStories
            BrowseHomeMode.TopStories -> BrowseHomeSurface.TopStories
            BrowseHomeMode.Categories -> BrowseHomeSurface.Categories
            BrowseHomeMode.Tags -> BrowseHomeSurface.Tags
        }
        else -> null
    }

    /** First work with a real title and slug; blank or invalid entries never become the lead. */
    fun leadIndex(items: List<LiveSubmission>): Int =
        items.indexOfFirst { it.title.isNotBlank() && it.slug.isNotBlank() }

    fun leadFor(items: List<LiveSubmission>): LiveSubmission? {
        val index = leadIndex(items)
        return if (index >= 0) items[index] else null
    }

    /** NX-11: load Top Stories when a category feed is active or the all-category feed has never loaded. */
    fun shouldLoadTopStories(
        activeCategoryId: Int?,
        hasItems: Boolean,
        loading: Boolean,
        error: String?,
        challengeUrl: String?,
    ): Boolean = activeCategoryId != 0 || (!hasItems && !loading && (error != null || challengeUrl != null))

    fun shouldLoadCategories(
        hasCategories: Boolean,
        loading: Boolean,
        error: String?,
        challengeUrl: String?,
    ): Boolean = !hasCategories && !loading && error == null && challengeUrl == null

    fun shouldLoadTags(
        hasTags: Boolean,
        loading: Boolean,
        error: String?,
        challengeUrl: String?,
    ): Boolean = !hasTags && !loading && error == null && challengeUrl == null

    /** Every feed item except the promoted lead, preserving source order. */
    fun rowsAfterLead(items: List<LiveSubmission>): List<LiveSubmission> {
        val index = leadIndex(items)
        return if (index >= 0) items.filterIndexed { i, _ -> i != index } else items
    }
}
