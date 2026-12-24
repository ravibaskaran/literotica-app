package com.litapp.account

/** How a member capability is delivered in the app. */
internal enum class CapabilityDelivery {
    Native,
    ConditionalNative,
    Browser,
    Unavailable,
}

/**
 * Explicit five-part evidence required before a ConditionalNative capability can turn on:
 * approved scope, source, response meaning, account isolation and live evidence.
 */
internal data class CapabilityEvidence(
    val scope: String = "",
    val source: String = "",
    val responseMeaning: String = "",
    val isolation: String = "",
    val live: String = "",
) {
    val isComplete: Boolean
        get() = scope.isNotBlank() &&
            source.isNotBlank() &&
            responseMeaning.isNotBlank() &&
            isolation.isNotBlank() &&
            live.isNotBlank()
}

internal data class MemberCapabilityDecision(
    val capability: String,
    val delivery: CapabilityDelivery,
    val label: String,
    val reason: String,
    val enabled: Boolean,
    /** Named browser handoff for an approved route; null when no action is shown. */
    val browserDestination: BrowserDestination? = null,
)

internal object MemberCapabilities {
    const val PUBLISHED_ACTIVITY = "published_activity"
    const val ACTIVITY_ALL = "activity_all"
    const val ACTIVITY_WORKS = "activity_works"
    const val ACTIVITY_MY_ACTIVITY = "activity_my_activity"
    const val ACTIVITY_MY_COMMENTS = "activity_my_comments"
    const val AUTHORS_ACTIVITY_LATEST_WORKS = "authors_activity_latest_works"
    const val AUTHORS_ACTIVITY_NEWS_UPDATES = "authors_activity_news_updates"
    const val WEBSITE_LISTS = "website_lists"
    const val FAVORITE_STORIES = "favorite_stories"
    const val READ_LATER = "read_later"
    const val CUSTOM_STORY_LISTS = "custom_story_lists"
    const val LIST_MEDIA_COLLECTIONS = "list_media_collections"
    const val LIST_EDIT = "list_edit"
    const val FOLLOWING = "following"
    const val FOLLOWERS = "followers"
    const val WORKS_CREATOR = "works_creator"
    const val SERIES_MANAGE = "series_manage"
    const val PROFILE = "profile"
    const val OPTIONS = "options"
    const val NOTIFICATIONS = "notifications"
    const val EDITORS_PROGRAM = "editors_program"
    const val HELP = "help"
    const val FAQ = "faq"
    const val FEEDBACK = "feedback"
    const val STORY_READ_OPEN = "story_read_open"
    const val STORY_QUEUE = "story_queue"
    const val STORY_LOCAL_SAVE = "story_local_save"
    const val STORY_DOWNLOAD_POLICY = "story_download_policy"
    const val NATIVE_SITE_WRITES = "native_site_writes"
}

private data class CapabilityDefinition(
    val delivery: CapabilityDelivery,
    val label: String,
    val reason: String,
    val browserDestination: BrowserDestination? = null,
)

private val CAPABILITY_DEFINITIONS: Map<String, CapabilityDefinition> = mapOf(
    MemberCapabilities.PUBLISHED_ACTIVITY to CapabilityDefinition(
        delivery = CapabilityDelivery.Native,
        label = "Published stories activity",
        reason = "Supported: authorized reads of activity/wall and activity/old/wall filtered to published-story events " +
            "(NATIVE-INTEGRATION-EVIDENCE.md; ACCOUNT-COVERAGE.md). This is the Current/Archive subset, not All Activity.",
    ),
    MemberCapabilities.ACTIVITY_ALL to CapabilityDefinition(
        delivery = CapabilityDelivery.Browser,
        label = "All activity",
        reason = "Website-only: All Activity is broader than published stories; use the observed My Home fragment " +
            "(ACCOUNT-COVERAGE.md).",
        browserDestination = BrowserDestination.ActivityAll,
    ),
    MemberCapabilities.ACTIVITY_WORKS to CapabilityDefinition(
        delivery = CapabilityDelivery.Unavailable,
        label = "Works activity",
        reason = "Unavailable: Works Activity has no observed route or authorized scope, so no action is shown " +
            "instead of a generic fallback (ACCOUNT-COVERAGE.md).",
    ),
    MemberCapabilities.ACTIVITY_MY_ACTIVITY to CapabilityDefinition(
        delivery = CapabilityDelivery.Unavailable,
        label = "My activity",
        reason = "Unavailable: My Activity has no observed route or authorized scope, so no action is shown " +
            "instead of a generic fallback (ACCOUNT-COVERAGE.md).",
    ),
    MemberCapabilities.ACTIVITY_MY_COMMENTS to CapabilityDefinition(
        delivery = CapabilityDelivery.Unavailable,
        label = "My comments",
        reason = "Unavailable: My Comments has no observed route or authorized scope, so no action is shown " +
            "instead of a generic fallback (ACCOUNT-COVERAGE.md).",
    ),
    MemberCapabilities.AUTHORS_ACTIVITY_LATEST_WORKS to CapabilityDefinition(
        delivery = CapabilityDelivery.ConditionalNative,
        label = "Authors latest works",
        reason = "Uses the observed Authors Activity latest works route in the browser; native followed-author reads " +
            "require verified scope, source, response meaning, account isolation and live evidence " +
            "(ACCOUNT-COVERAGE.md; P6-05.2).",
        browserDestination = BrowserDestination.AuthorsActivity,
    ),
    MemberCapabilities.AUTHORS_ACTIVITY_NEWS_UPDATES to CapabilityDefinition(
        delivery = CapabilityDelivery.Unavailable,
        label = "Authors news updates",
        reason = "Unavailable: News Updates label was observed but content availability is unconfirmed, no route was " +
            "observed and no authorized scope exists, so no action is shown (ACCOUNT-COVERAGE.md).",
    ),
    MemberCapabilities.WEBSITE_LISTS to CapabilityDefinition(
        delivery = CapabilityDelivery.Native,
        label = "Website lists (read-only)",
        reason = "Supported: authorized read-only lists index and searchable paged entries via the documented member " +
            "lists endpoints (NATIVE-INTEGRATION-EVIDENCE.md; ACCOUNT-COVERAGE.md).",
        browserDestination = BrowserDestination.Lists,
    ),
    MemberCapabilities.FAVORITE_STORIES to CapabilityDefinition(
        delivery = CapabilityDelivery.Native,
        label = "Favorite Stories",
        reason = "Read-only story collection via the existing lists endpoint; classify by stable type and ID, with " +
            "labelled browser fallback when missing or unsupported (ACCOUNT-COVERAGE.md; P6-04.1).",
        browserDestination = BrowserDestination.FavoriteStories,
    ),
    MemberCapabilities.READ_LATER to CapabilityDefinition(
        delivery = CapabilityDelivery.Native,
        label = "Read Later",
        reason = "Read-only story collection via the existing lists endpoint; the only named fallback is the observed " +
            "Reading Lists route (ACCOUNT-COVERAGE.md; P6-04.1).",
        browserDestination = BrowserDestination.Lists,
    ),
    MemberCapabilities.CUSTOM_STORY_LISTS to CapabilityDefinition(
        delivery = CapabilityDelivery.Native,
        label = "Custom story lists",
        reason = "Supported custom story collections read-only via the existing lists endpoint; unsupported media " +
            "collections and edits stay on the website (ACCOUNT-COVERAGE.md).",
        browserDestination = BrowserDestination.Lists,
    ),
    MemberCapabilities.LIST_MEDIA_COLLECTIONS to CapabilityDefinition(
        delivery = CapabilityDelivery.Browser,
        label = "Other media collections",
        reason = "Website-only: non-story media collections (audio, poems, story games) are excluded from native reads " +
            "(ACCOUNT-COVERAGE.md).",
        browserDestination = BrowserDestination.Lists,
    ),
    MemberCapabilities.LIST_EDIT to CapabilityDefinition(
        delivery = CapabilityDelivery.Browser,
        label = "Create or edit lists",
        reason = "Website-only: list creation, privacy and membership changes stay on the website through the " +
            "observed Reading Lists route (ACCOUNT-COVERAGE.md).",
        browserDestination = BrowserDestination.Lists,
    ),
    MemberCapabilities.FOLLOWING to CapabilityDefinition(
        delivery = CapabilityDelivery.ConditionalNative,
        label = "Following",
        reason = "Browser-first: native directories require explicit authorized read scope, proven responses, account " +
            "isolation and live evidence (ACCOUNT-COVERAGE.md; P6-05.4).",
        browserDestination = BrowserDestination.Following,
    ),
    MemberCapabilities.FOLLOWERS to CapabilityDefinition(
        delivery = CapabilityDelivery.ConditionalNative,
        label = "Followers",
        reason = "No separate Followers route was observed, so no browser action is shown until authorized read " +
            "scope, route and responses are proven (ACCOUNT-COVERAGE.md; P6-05.4).",
    ),
    MemberCapabilities.WORKS_CREATOR to CapabilityDefinition(
        delivery = CapabilityDelivery.Browser,
        label = "Creator works",
        reason = "Website-only creator tools; only the Published route was observed. Drafts, pending, sent back and " +
            "stats have no observed route and are hidden rather than shown as a generic fallback " +
            "(ACCOUNT-COVERAGE.md; P6-07.1).",
        browserDestination = BrowserDestination.WorksPublished,
    ),
    MemberCapabilities.SERIES_MANAGE to CapabilityDefinition(
        delivery = CapabilityDelivery.Browser,
        label = "Manage series",
        reason = "Website-only creator series management; not Reader series progression " +
            "(ACCOUNT-COVERAGE.md; P6-07.1).",
        browserDestination = BrowserDestination.SeriesManage,
    ),
    MemberCapabilities.PROFILE to CapabilityDefinition(
        delivery = CapabilityDelivery.Browser,
        label = "Profile",
        reason = "Website-only profile settings via the observed profile fragment (ACCOUNT-COVERAGE.md; P6-07.2).",
        browserDestination = BrowserDestination.Profile,
    ),
    MemberCapabilities.OPTIONS to CapabilityDefinition(
        delivery = CapabilityDelivery.Unavailable,
        label = "Options",
        reason = "Unavailable: no Options route was observed, so no action is shown instead of a generic fallback " +
            "(ACCOUNT-COVERAGE.md; P6-07.2).",
    ),
    MemberCapabilities.NOTIFICATIONS to CapabilityDefinition(
        delivery = CapabilityDelivery.Unavailable,
        label = "Notifications",
        reason = "Unavailable: local indicators never change notification settings and no route was observed, so no " +
            "action is shown (ACCOUNT-COVERAGE.md; P6-07.2).",
    ),
    MemberCapabilities.EDITORS_PROGRAM to CapabilityDefinition(
        delivery = CapabilityDelivery.Browser,
        label = "Editors program",
        reason = "Website-only editors program via the observed editors fragment (ACCOUNT-COVERAGE.md; P6-07.3).",
        browserDestination = BrowserDestination.EditorsProgram,
    ),
    MemberCapabilities.HELP to CapabilityDefinition(
        delivery = CapabilityDelivery.Browser,
        label = "Help",
        reason = "Public verified FAQ link from the existing HelpDirectory; no member account fragment was observed " +
            "(ACCOUNT-COVERAGE.md; HelpDirectory.kt).",
        browserDestination = BrowserDestination.Faq,
    ),
    MemberCapabilities.FAQ to CapabilityDefinition(
        delivery = CapabilityDelivery.Browser,
        label = "FAQ",
        reason = "Public verified FAQ link from the existing HelpDirectory " +
            "(ACCOUNT-COVERAGE.md; HelpDirectory.kt).",
        browserDestination = BrowserDestination.Faq,
    ),
    MemberCapabilities.FEEDBACK to CapabilityDefinition(
        delivery = CapabilityDelivery.Unavailable,
        label = "Feedback",
        reason = "Unavailable: feedback was observed in navigation only, with no composer, message inspection or " +
            "observed route, so no action is shown (P6-07.3).",
    ),
    MemberCapabilities.STORY_READ_OPEN to CapabilityDefinition(
        delivery = CapabilityDelivery.Native,
        label = "Read or open story",
        reason = "Native local action for a published story; preserves existing reader behavior and performs no site write.",
    ),
    MemberCapabilities.STORY_QUEUE to CapabilityDefinition(
        delivery = CapabilityDelivery.Native,
        label = "Add to local queue",
        reason = "Native local action; device queue is independent from website lists and performs no site write.",
    ),
    MemberCapabilities.STORY_LOCAL_SAVE to CapabilityDefinition(
        delivery = CapabilityDelivery.Native,
        label = "Save locally",
        reason = "Native local action; local Library saves are independent from website lists and never write to the site.",
    ),
    MemberCapabilities.STORY_DOWNLOAD_POLICY to CapabilityDefinition(
        delivery = CapabilityDelivery.Native,
        label = "Download eligible story",
        reason = "Native local action; download only an eligible published story when policy allows and never " +
            "download automatically.",
    ),
    MemberCapabilities.NATIVE_SITE_WRITES to CapabilityDefinition(
        delivery = CapabilityDelivery.Unavailable,
        label = "Native site writes",
        reason = "Unavailable natively: website edits, comments, ratings, following, feedback and list mutations stay " +
            "in the browser on pinned HTTPS destinations (AGENTS.md; ACCOUNT-COVERAGE.md).",
    ),
)

private val NETWORK_CAPABILITIES: Set<String> = setOf(
    MemberCapabilities.PUBLISHED_ACTIVITY,
    MemberCapabilities.WEBSITE_LISTS,
    MemberCapabilities.FAVORITE_STORIES,
    MemberCapabilities.READ_LATER,
    MemberCapabilities.CUSTOM_STORY_LISTS,
    MemberCapabilities.AUTHORS_ACTIVITY_LATEST_WORKS,
    MemberCapabilities.FOLLOWING,
    MemberCapabilities.FOLLOWERS,
)

internal fun registeredCapabilityIds(): Set<String> = CAPABILITY_DEFINITIONS.keys

internal fun capabilityFor(
    capability: String?,
    evidence: CapabilityEvidence? = null,
): MemberCapabilityDecision {
    val key = capability?.trim()?.lowercase().orEmpty()
    val definition = CAPABILITY_DEFINITIONS[key] ?: return unknownCapabilityDecision()
    val enabled = when (definition.delivery) {
        CapabilityDelivery.Native, CapabilityDelivery.Browser -> true
        CapabilityDelivery.ConditionalNative -> evidence?.isComplete == true
        CapabilityDelivery.Unavailable -> false
    }
    return MemberCapabilityDecision(
        capability = key,
        delivery = definition.delivery,
        label = definition.label,
        reason = definition.reason,
        enabled = enabled,
        browserDestination = definition.browserDestination,
    )
}

private fun unknownCapabilityDecision(): MemberCapabilityDecision = MemberCapabilityDecision(
    capability = "unknown",
    delivery = CapabilityDelivery.Unavailable,
    label = "Unavailable",
    reason = "Unrecognized or missing capability; no action is shown and no native request or endpoint guess is " +
        "made (ACCOUNT-COVERAGE.md).",
    enabled = false,
    browserDestination = null,
)

internal fun isNativeEnabled(decision: MemberCapabilityDecision): Boolean =
    decision.enabled &&
        (decision.delivery == CapabilityDelivery.Native || decision.delivery == CapabilityDelivery.ConditionalNative)

/** True only when the enabled native delivery uses a pinned app network request; browser handoff and local actions are false. */
internal fun requiresNetwork(decision: MemberCapabilityDecision): Boolean =
    decision.enabled && decision.capability in NETWORK_CAPABILITIES

internal fun isNativeEnabled(capability: String?, evidence: CapabilityEvidence? = null): Boolean =
    isNativeEnabled(capabilityFor(capability, evidence))

internal fun requiresNetwork(capability: String?, evidence: CapabilityEvidence? = null): Boolean =
    requiresNetwork(capabilityFor(capability, evidence))
