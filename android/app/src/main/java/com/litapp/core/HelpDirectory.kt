package com.litapp.core

/**
 * Verified browser-only Literotica destinations (no public JSON; see
 * docs/delivery/PUBLIC-FOCUS-SOURCE.md). Each opens in the pinned site browser.
 */
internal data class HelpLink(val title: String, val subtitle: String, val url: String)

internal data class HelpGroup(val title: String, val links: List<HelpLink>)

internal fun helpDirectory(): List<HelpGroup> = listOf(
    HelpGroup(
        title = "Discover & archives",
        links = listOf(
            HelpLink(
                title = "Series Directory",
                subtitle = "All series on Literotica. Opens in pinned browser.",
                url = "https://www.literotica.com/series",
            ),
            HelpLink(
                title = "Story Comments Hub",
                subtitle = "Latest story comments. Opens in pinned browser.",
                url = "https://www.literotica.com/comments/stories",
            ),
            HelpLink(
                title = "Themed Contests & Archives (2001–present)",
                subtitle = "Contest themes and past archives. Opens in pinned browser.",
                url = "https://www.literotica.com/contests/",
            ),
            HelpLink(
                title = "Official Monthly Awards Series",
                subtitle = "Readers’ monthly award winners. Opens in pinned browser.",
                url = "https://www.literotica.com/series/se/literotica-readers-monthly-awards",
            ),
        ),
    ),
    HelpGroup(
        title = "Help & writing",
        links = listOf(
            HelpLink(
                title = "FAQ",
                subtitle = "8 categories: Stories, Publishing, Membership, Control Panel, Audio, Contests, Chat, Forum. Opens in pinned browser.",
                url = "https://www.literotica.com/faq/",
            ),
            HelpLink(
                title = "Writer's Resources",
                subtitle = "Guides and tools for authors. Opens in pinned browser.",
                url = "https://www.literotica.com/resources/writer-resources",
            ),
        ),
    ),
    HelpGroup(
        title = "Policies & support",
        links = listOf(
            HelpLink(
                title = "Terms of Service",
                subtitle = "Site terms of use. Opens in pinned browser.",
                url = "https://www.literotica.com/resources/tos",
            ),
            HelpLink(
                title = "Privacy Policy",
                subtitle = "How site data is handled. Opens in pinned browser.",
                url = "https://www.literotica.com/resources/privacy",
            ),
            HelpLink(
                title = "DMCA Notice",
                subtitle = "Copyright takedown policy. Opens in pinned browser.",
                url = "https://www.literotica.com/resources/dmca",
            ),
            HelpLink(
                title = "18 U.S.C. 2257",
                subtitle = "Compliance statement. Opens in pinned browser.",
                url = "https://www.literotica.com/resources/2257_info",
            ),
            HelpLink(
                title = "Report a Problem",
                subtitle = "Report a bug or site issue. Opens in pinned browser.",
                url = "https://www.literotica.com/stories/quest/bug_report.php",
            ),
        ),
    ),
    HelpGroup(
        title = "Books",
        links = listOf(
            HelpLink(
                title = "Print Books",
                subtitle = "Literotica print books. Opens in pinned browser.",
                url = "https://www.literotica.com/book/",
            ),
        ),
    ),
)
