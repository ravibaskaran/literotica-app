package com.litapp.account

import java.net.URI

/**
 * Fixed read-only browser routes only. Browser handoff never accepts arbitrary URL
 * input, user input interpolation, or browser session state.
 */
internal enum class BrowserDestination(
    val url: String,
    val title: String,
    val action: String,
) {
    // Kept only so legacy references still compile; never displayed as a fallback or tool.
    Account(
        "https://www.literotica.com/my/",
        "Account page",
        "Account page",
    ),
    ActivityAll(
        "https://www.literotica.com/my/#/activity/all",
        "All activity",
        "Open all activity in browser",
    ),
    AuthorsActivity(
        "https://www.literotica.com/my/#/activity/latest_works",
        "Authors activity",
        "Open authors activity in browser",
    ),
    Lists(
        "https://www.literotica.com/my/#/lists",
        "Reading lists",
        "Open reading lists in browser",
    ),
    FavoriteStories(
        "https://www.literotica.com/my/#/lists/favorite-stories",
        "Favorite stories",
        "Open favorite stories in browser",
    ),
    Following(
        "https://www.literotica.com/my/#/following",
        "Following",
        "Open following in browser",
    ),
    WorksPublished(
        "https://www.literotica.com/my/#/works/stories/published",
        "Published works",
        "Open published works in browser",
    ),
    SeriesManage(
        "https://www.literotica.com/my/#/series/stories",
        "Manage series",
        "Open series management in browser",
    ),
    Profile(
        "https://www.literotica.com/my/#/user/profile",
        "Profile",
        "Open profile in browser",
    ),
    EditorsProgram(
        "https://www.literotica.com/my/#/editors/editors",
        "Editors program",
        "Open editors program in browser",
    ),
    Faq(
        "https://www.literotica.com/faq/",
        "FAQ",
        "Open FAQ in browser",
    ),
}

private const val APPROVED_BROWSER_HOST = "www.literotica.com"
private val APPROVED_BROWSER_URLS: Set<String> = BrowserDestination.entries.map { it.url }.toSet()
private val APPROVED_BROWSER_PATHS: Set<String> =
    BrowserDestination.entries.mapNotNull { browserUri(it.url)?.rawPath }.toSet()
private val APPROVED_BROWSER_FRAGMENTS: Set<String> =
    BrowserDestination.entries.mapNotNull { browserUri(it.url)?.rawFragment }.toSet()

private fun browserUri(url: String): URI? = runCatching { URI(url) }.getOrNull()

/**
 * Pure validator for browser handoff URLs. Only enumerated official HTTPS routes pass;
 * arbitrary URLs, lookalike hosts, userinfo, ports, queries, credentials and injected
 * fragments are rejected.
 */
internal fun isApprovedBrowserDestination(url: String): Boolean {
    if (url !in APPROVED_BROWSER_URLS) return false
    val uri = browserUri(url) ?: return false
    val path = uri.rawPath ?: return false
    val fragment = uri.rawFragment
    return uri.scheme == "https" &&
        uri.host == APPROVED_BROWSER_HOST &&
        uri.rawAuthority == APPROVED_BROWSER_HOST &&
        uri.userInfo == null &&
        uri.port == -1 &&
        uri.rawQuery == null &&
        path in APPROVED_BROWSER_PATHS &&
        (fragment == null || fragment in APPROVED_BROWSER_FRAGMENTS)
}

/** Returns the typed destination only for an enumerated approved URL. */
internal fun browserDestinationFor(url: String?): BrowserDestination? {
    if (url == null) return null
    return BrowserDestination.entries.firstOrNull { it.url == url && isApprovedBrowserDestination(it.url) }
}

/**
 * Returns the typed destination only for enumerated display routes. Unknown, missing
 * and generic account-root URLs return null so no generic parent fallback is shown.
 */
internal fun resolveBrowserDestination(url: String?): BrowserDestination? {
    val destination = browserDestinationFor(url) ?: return null
    return destination.takeIf { it != BrowserDestination.Account }
}
