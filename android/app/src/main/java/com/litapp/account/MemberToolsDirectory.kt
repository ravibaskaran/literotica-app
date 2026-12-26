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

internal const val WEBSITE_TOOLS_SECTION_TITLE = "Website tools"
internal const val WEBSITE_TOOLS_ENTRY_SUBTITLE =
    "Following, activity filters, creator, profile and support open on literotica.com. " +
        "Website sign-in is separate from this app session."
internal const val WEBSITE_SIGN_IN_REQUIRED_LABEL = "Website sign-in required"
internal const val NO_WEBSITE_SIGN_IN_REQUIRED_LABEL = "No website sign-in required"

private const val PUBLIC_FAQ_PREFIX = "https://www.literotica.com/faq/"

/** One destination login policy: only the observed public FAQ route skips site sign-in. */
internal fun browserDestinationRequiresSiteSignIn(destination: BrowserDestination): Boolean =
    !destination.url.startsWith(PUBLIC_FAQ_PREFIX)

internal data class MemberToolHandoffLabel(
    val destinationTitle: String,
    val destinationSummary: String,
    val signInRequirement: String,
    val visibleSourceLabel: String,
    val spokenLabel: String,
)

/** One handoff label policy shared by website tools and collection browser fallbacks. */
internal fun websiteHandoffLabel(
    sourceLabel: String,
    title: String,
    subtitle: String,
    destination: BrowserDestination,
    requiresSiteSignIn: Boolean = browserDestinationRequiresSiteSignIn(destination),
    actionLabel: String = destination.action,
): MemberToolHandoffLabel {
    val signInRequirement = if (requiresSiteSignIn) {
        WEBSITE_SIGN_IN_REQUIRED_LABEL
    } else {
        NO_WEBSITE_SIGN_IN_REQUIRED_LABEL
    }
    val destinationSummary = "Opens ${destination.title} on literotica.com"
    val visibleSourceLabel = listOf(sourceLabel, destination.title, signInRequirement)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    val spokenLabel = "$title. $actionLabel. $destinationSummary. $signInRequirement. $subtitle"
    return MemberToolHandoffLabel(
        destinationTitle = destination.title,
        destinationSummary = destinationSummary,
        signInRequirement = signInRequirement,
        visibleSourceLabel = visibleSourceLabel,
        spokenLabel = spokenLabel,
    )
}

internal fun memberToolHandoffLabel(row: MemberToolRow): MemberToolHandoffLabel =
    websiteHandoffLabel(
        sourceLabel = row.sourceLabel,
        title = row.title,
        subtitle = row.subtitle,
        destination = row.browserDestination,
        requiresSiteSignIn = row.requiresSiteSignIn,
        actionLabel = row.actionLabel,
    )

/**
 * Pure member-tools directory. Every row is a labelled browser handoff to an enumerated
 * named [BrowserDestination]. Unobserved routes are hidden; no generic account fallback is shown.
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
            subtitle = "Opens website All Activity. Published Current/Archive in the app is a native subset, not All Activity.",
            destination = BrowserDestination.ActivityAll,
        ),
        websiteTool(
            id = "authors_activity_latest_works",
            title = "Authors Activity: Latest Works",
            subtitle = "Opens website Authors Activity latest works. Native followed-author feed is not enabled without verified scope.",
            destination = BrowserDestination.AuthorsActivity,
        ),
        websiteTool(
            id = "following",
            title = "Following",
            subtitle = "Opens website Following. Website-first; no follow or unfollow action is available in the app.",
            destination = BrowserDestination.Following,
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
            id = "help_faq",
            title = "Help & FAQ",
            subtitle = "Opens website FAQ and help page in the pinned browser; public page, no site sign-in required.",
            destination = BrowserDestination.Faq,
        ),
    ),
)

private fun websiteTool(
    id: String,
    title: String,
    subtitle: String,
    destination: BrowserDestination,
): MemberToolRow = MemberToolRow(
    id = id,
    title = title,
    subtitle = subtitle,
    sourceLabel = "Website",
    browserDestination = destination,
    requiresSiteSignIn = browserDestinationRequiresSiteSignIn(destination),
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
    val destinations = mutableSetOf<BrowserDestination>()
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
            if (row.browserDestination == BrowserDestination.Account) {
                errors += "row $rowLabel must not use the generic account fallback destination"
            }
            if (!destinations.add(row.browserDestination)) {
                errors += "row $rowLabel duplicates browser destination: ${row.browserDestination}"
            }
            if (row.requiresSiteSignIn != browserDestinationRequiresSiteSignIn(row.browserDestination)) {
                errors += "row $rowLabel site sign-in label must match its destination"
            }
            if (row.actionLabel != row.browserDestination.action) {
                errors += "row $rowLabel actionLabel must match its destination action"
            }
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
