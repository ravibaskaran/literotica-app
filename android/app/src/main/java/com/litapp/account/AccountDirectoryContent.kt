package com.litapp.account

/** Native directory pages. These configs contain launch metadata and copy, never account data. */
internal enum class AccountDirectoryRoute {
    ACCOUNT, MEMBER_ACTIVITY, MEMBER_LISTS, AUTHOR_WORKSPACE, MANAGE_WORKS, MEMBER_SETTINGS,
}

internal data class DirectoryRowSpec(
    val key: DestinationKey,
    val explanation: String,
    val publicWarning: Boolean = false,
)

internal data class DirectorySectionSpec(val title: String, val rows: List<DirectoryRowSpec>)

internal data class AccountDirectorySpec(
    val route: AccountDirectoryRoute,
    val title: String,
    val sections: List<DirectorySectionSpec>,
    val note: String? = null,
    val primary: DestinationKey? = null,
)

internal object AccountDirectoryContent {
    val pages: Map<AccountDirectoryRoute, AccountDirectorySpec> = listOf(
        AccountDirectorySpec(
            AccountDirectoryRoute.ACCOUNT, "Your account", listOf(
                DirectorySectionSpec("Reader tools", listOf(
                    DirectoryRowSpec(DestinationKey.MY_HOME, "Activity and new works"),
                    DirectoryRowSpec(DestinationKey.MY_FAVORITES, "Public favorites and site lists", publicWarning = true),
                )),
                DirectorySectionSpec("Manage", listOf(
                    DirectoryRowSpec(DestinationKey.WORKS, "Works, series, editors and contests"),
                    DirectoryRowSpec(DestinationKey.MY_PROFILE, "Profile, options, help and sign-out"),
                )),
            ),
        ),
        AccountDirectorySpec(
            AccountDirectoryRoute.MEMBER_ACTIVITY, "My Home", listOf(
                DirectorySectionSpec("Activity", listOf(
                    DirectoryRowSpec(DestinationKey.ALL_ACTIVITY, "Updates across your account"),
                    DirectoryRowSpec(DestinationKey.WORKS_ACTIVITY, "Reader interactions on your published works"),
                    DirectoryRowSpec(DestinationKey.MY_ACTIVITY, "Your own actions"),
                    DirectoryRowSpec(DestinationKey.LATEST_WORKS, "New work from authors you follow"),
                )),
                DirectorySectionSpec("People", listOf(
                    DirectoryRowSpec(DestinationKey.FOLLOWING, "View members and unfollow"),
                    DirectoryRowSpec(DestinationKey.FOLLOWERS, "View followers and follow back"),
                )),
            ),
            note = "Review activity on the website using your browser session.",
        ),
        AccountDirectorySpec(
            AccountDirectoryRoute.MEMBER_LISTS, "Favorites & lists", listOf(
                DirectorySectionSpec("Literotica lists", listOf(
                    DirectoryRowSpec(DestinationKey.MY_FAVORITES, "Add, remove, sort or search works", publicWarning = true),
                    DirectoryRowSpec(DestinationKey.READ_LATER, "Open your site reading list"),
                    DirectoryRowSpec(DestinationKey.LISTS, "Manage membership and privacy"),
                )),
                DirectorySectionSpec("Local library", emptyList()),
            ),
            note = "Device reading lists are stored only on this device and stay separate from Literotica lists, even when names match.",
        ),
        AccountDirectorySpec(
            AccountDirectoryRoute.AUTHOR_WORKSPACE, "Author workspace", listOf(
                DirectorySectionSpec("Publishing", listOf(
                    DirectoryRowSpec(DestinationKey.WORKS, "Drafts, pending, published and sent back"),
                    DirectoryRowSpec(DestinationKey.MY_SERIES, "Create, edit and order parts"),
                    DirectoryRowSpec(DestinationKey.EDITORS, "Find or become a volunteer editor"),
                    DirectoryRowSpec(DestinationKey.CONTESTS, "Rules, challenges and results"),
                )),
                DirectorySectionSpec("Published work", listOf(
                    DirectoryRowSpec(DestinationKey.MANAGE_COMMENTS, "Open work settings on Literotica"),
                )),
            ),
            note = "Available author actions depend on the member and work type.",
            primary = DestinationKey.NEW_WORK,
        ),
        AccountDirectorySpec(
            AccountDirectoryRoute.MANAGE_WORKS, "Works", listOf(
                DirectorySectionSpec("Status", listOf(
                    DirectoryRowSpec(DestinationKey.DRAFTS, "Edit, preview and submit"),
                    DirectoryRowSpec(DestinationKey.PENDING, "View submissions awaiting review"),
                    DirectoryRowSpec(DestinationKey.PUBLISHED, "Sort, inspect and manage published work"),
                    DirectoryRowSpec(DestinationKey.SENT_BACK, "Read feedback, edit and resubmit"),
                )),
                DirectorySectionSpec("Manage published works", listOf(
                    DirectoryRowSpec(DestinationKey.MANAGE_COMMENTS, "Review on Literotica"),
                    DirectoryRowSpec(DestinationKey.WORK_SETTINGS, "Voting, comments and list membership"),
                )),
            ),
            note = "The website confirms every submission. Drafts and status details stay on Literotica.",
            primary = DestinationKey.WORKS,
        ),
        AccountDirectorySpec(
            AccountDirectoryRoute.MEMBER_SETTINGS, "Profile & options", listOf(
                DirectorySectionSpec("Profile", listOf(
                    DirectoryRowSpec(DestinationKey.MY_PROFILE, "View your public member page", publicWarning = true),
                    DirectoryRowSpec(DestinationKey.EDIT_PROFILE, "Avatar, header, biography and visibility", publicWarning = true),
                    DirectoryRowSpec(DestinationKey.OPTIONS, "Email, password, time zone and feedback"),
                )),
                DirectorySectionSpec("Other destinations", listOf(
                    DirectoryRowSpec(DestinationKey.HELP, "FAQ and support"),
                    DirectoryRowSpec(DestinationKey.TOY_STORE, "External store"),
                    DirectoryRowSpec(DestinationKey.OTHER_INTERACTIONS, "Community destinations"),
                    DirectoryRowSpec(DestinationKey.LOGOUT, "Use Logout in the website account menu"),
                )),
            ),
            note = "Some profile fields may be public. Sign out on Literotica; local downloads, lists, bookmarks and history remain under Library and Settings.",
        ),
    ).associateBy { it.route }

    fun validationErrors(): List<String> = buildList {
        val entries = DestinationRegistry.destinations.associateBy { it.key }
        if (pages.keys != AccountDirectoryRoute.entries.toSet()) add("every directory route needs a page configuration")
        pages.values.forEach { page ->
            (page.sections.flatMap { it.rows } + listOfNotNull(page.primary?.let { DirectoryRowSpec(it, "") }))
                .forEach { row ->
                    val destination = entries[row.key]
                    if (destination == null) add("${page.route}: ${row.key} has no registry destination")
                    else if (destination.label.isBlank() || destination.officialOrigin == null ||
                        (destination.target == null && destination.breadcrumb.isNullOrBlank())) {
                        add("${page.route}: ${row.key} is missing destination metadata")
                    }
                }
        }
        DestinationRegistry.accountMatrixCoverage.forEach { (row, keys) ->
            if (keys.isEmpty() || keys.any { it !in entries }) add("$row has no registry destination")
        }
    }
}
