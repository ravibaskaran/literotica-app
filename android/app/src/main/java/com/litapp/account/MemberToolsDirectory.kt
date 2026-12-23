package com.litapp.account

internal data class MemberToolRow(
    val id: String,
    val title: String,
    val subtitle: String,
    val sourceLabel: String,
    val browserDestination: BrowserDestination,
    val requiresSiteSignIn: Boolean,
    val actionLabel: String,
)

internal data class MemberToolGroup(
    val id: String,
    val title: String,
    val rows: List<MemberToolRow>,
)

/**
 * Pure member-tools directory. Every row is a labelled browser handoff to an enumerated
 * [BrowserDestination]; unobserved routes use the verified Control Panel root.
 */
internal fun memberToolGroups(): List<MemberToolGroup> = listOf(
    creatorToolsGroup(),
    settingsGroup(),
    supportGroup(),
    activityHandoffGroup(),
)

internal fun activityHandoffGroup(): MemberToolGroup = MemberToolGroup(
    id = "activity",
    title = "Activity & following",
    rows = listOf(
        websiteTool(
            id = "activity_all",
            title = "All Activity",
            subtitle = "Opens website All Activity. Published Current/Archived in the app is a native subset, not All Activity.",
            destination = BrowserDestination.ActivityAll,
        ),
        websiteTool(
            id = "activity_works",
            title = "Works Activity",
            subtitle = "Opens website Works Activity via the Control Panel root; no direct route fragment was observed.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "activity_my_activity",
            title = "My Activity",
            subtitle = "Opens website My Activity via the Control Panel root; no direct route fragment was observed.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "activity_my_comments",
            title = "My Comments",
            subtitle = "Opens website My Comments via the Control Panel root; comments are not read in the app.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "authors_activity_latest_works",
            title = "Authors Activity: Latest Works",
            subtitle = "Opens website Authors Activity latest works. Native followed-author feed is not enabled without verified scope.",
            destination = BrowserDestination.AuthorsActivity,
        ),
        websiteTool(
            id = "authors_activity_news_updates",
            title = "News Updates",
            subtitle = "Opens website News Updates via the Control Panel root; content availability is unconfirmed.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "following",
            title = "Following",
            subtitle = "Opens website Following. Website-first; no follow or unfollow action is available in the app.",
            destination = BrowserDestination.Following,
        ),
        websiteTool(
            id = "followers",
            title = "Followers",
            subtitle = "Opens website Followers via the Control Panel root. Website-first; no follow or unfollow action is available in the app.",
            destination = BrowserDestination.Account,
        ),
    ),
)

private fun creatorToolsGroup(): MemberToolGroup = MemberToolGroup(
    id = "creator",
    title = "Creator tools",
    rows = listOf(
        websiteTool(
            id = "works_published",
            title = "Published",
            subtitle = "Opens website to view or manage published works. No native summary is shown without authorized published data.",
            destination = BrowserDestination.WorksPublished,
        ),
        websiteTool(
            id = "works_drafts",
            title = "Drafts",
            subtitle = "Opens website for Drafts via the Control Panel root. Draft bodies are never opened or stored in the app.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "works_pending",
            title = "Pending",
            subtitle = "Opens website for Pending works via the Control Panel root.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "works_sent_back",
            title = "Sent Back",
            subtitle = "Opens website for Sent Back works via the Control Panel root.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "works_stats",
            title = "Download Story Stats",
            subtitle = "Opens website for story stats; stats are never downloaded automatically.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "series_manage",
            title = "Series (Beta) manage",
            subtitle = "Opens website for Series (Beta) creator management. This is not Reader series progression.",
            destination = BrowserDestination.SeriesManage,
        ),
    ),
)

private fun settingsGroup(): MemberToolGroup = MemberToolGroup(
    id = "settings",
    title = "Settings",
    rows = listOf(
        websiteTool(
            id = "profile",
            title = "Profile",
            subtitle = "Opens website for My Profile. Profile fields are not copied into the app.",
            destination = BrowserDestination.Profile,
        ),
        websiteTool(
            id = "options",
            title = "Options",
            subtitle = "Opens website for My Options via the Control Panel root; no direct route fragment was observed.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "notifications",
            title = "Notifications",
            subtitle = "Opens website for My Notifications. Local new indicators and device preferences do not change website settings.",
            destination = BrowserDestination.Account,
        ),
    ),
)

private fun supportGroup(): MemberToolGroup = MemberToolGroup(
    id = "support",
    title = "Support & editorial",
    rows = listOf(
        websiteTool(
            id = "editors_program",
            title = "Editors Program",
            subtitle = "Opens website for the Editors Program in the pinned browser.",
            destination = BrowserDestination.EditorsProgram,
        ),
        websiteTool(
            id = "help",
            title = "Help",
            subtitle = "Opens website Help in the pinned browser; public page, no site sign-in required.",
            destination = BrowserDestination.Faq,
            requiresSiteSignIn = false,
        ),
        websiteTool(
            id = "faq",
            title = "FAQ",
            subtitle = "Opens website FAQ in the pinned browser; public page, no site sign-in required.",
            destination = BrowserDestination.Faq,
            requiresSiteSignIn = false,
        ),
        websiteTool(
            id = "feedback",
            title = "Feedback",
            subtitle = "Opens website Feedback via the Control Panel root; no composer is opened automatically and messages are never inspected.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "new_feedback",
            title = "New Feedback",
            subtitle = "Opens website New Feedback via the Control Panel root; no composer is opened automatically and feedback is never submitted by the app.",
            destination = BrowserDestination.Account,
        ),
        websiteTool(
            id = "my_feedback",
            title = "My Feedback",
            subtitle = "Opens website My Feedback via the Control Panel root; feedback messages are never inspected.",
            destination = BrowserDestination.Account,
        ),
    ),
)

private fun websiteTool(
    id: String,
    title: String,
    subtitle: String,
    destination: BrowserDestination,
    requiresSiteSignIn: Boolean = true,
): MemberToolRow = MemberToolRow(
    id = id,
    title = title,
    subtitle = subtitle,
    sourceLabel = "Website",
    browserDestination = destination,
    requiresSiteSignIn = requiresSiteSignIn,
    actionLabel = destination.action,
)

private val UNSAFE_TOOL_TEXT = Regex(
    """[{}]|https?://|token\s*=|Bearer\s|eyJ|password|secret|[?&](apikey|api_key|key|auth)=""",
    RegexOption.IGNORE_CASE,
)

internal fun validateMemberTools(groups: List<MemberToolGroup>): List<String> {
    val errors = mutableListOf<String>()
    val groupIds = mutableSetOf<String>()
    val rowIds = mutableSetOf<String>()
    if (groups.isEmpty()) errors += "member tool directory must not be empty"
    groups.forEach { group ->
        val groupLabel = group.id.ifBlank { "<blank group id>" }
        if (group.id.isBlank()) errors += "group id must not be blank"
        if (!groupIds.add(group.id)) errors += "duplicate group id: ${group.id}"
        if (group.title.isBlank()) errors += "group $groupLabel title must not be blank"
        if (group.rows.isEmpty()) errors += "group $groupLabel must contain at least one row"
        validateToolText(group.id, "group $groupLabel id", errors)
        validateToolText(group.title, "group $groupLabel title", errors)
        group.rows.forEach { row ->
            val rowLabel = row.id.ifBlank { "<blank row id>" }
            if (row.id.isBlank()) errors += "row id must not be blank"
            if (!rowIds.add(row.id)) errors += "duplicate row id: ${row.id}"
            validateToolText(row.id, "group $groupLabel row $rowLabel id", errors)
            if (row.title.isBlank()) errors += "row $rowLabel title must not be blank"
            validateToolText(row.title, "row $rowLabel title", errors)
            if (row.subtitle.isBlank()) errors += "row $rowLabel subtitle must not be blank"
            validateToolText(row.subtitle, "row $rowLabel subtitle", errors)
            if (row.sourceLabel.isBlank()) errors += "row $rowLabel sourceLabel must not be blank"
            validateToolText(row.sourceLabel, "row $rowLabel sourceLabel", errors)
            if (row.actionLabel.isBlank()) errors += "row $rowLabel actionLabel must not be blank"
            validateToolText(row.actionLabel, "row $rowLabel actionLabel", errors)
            val url = row.browserDestination.url
            if (!isApprovedBrowserDestination(url)) {
                errors += "row $rowLabel browser destination is not approved: $url"
            }
        }
    }
    return errors
}

private fun validateToolText(value: String, label: String, errors: MutableList<String>) {
    if (UNSAFE_TOOL_TEXT.containsMatchIn(value)) {
        errors += "$label must not contain interpolation placeholders, URLs, queries or secrets"
    }
}
