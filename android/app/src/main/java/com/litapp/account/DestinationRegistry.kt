package com.litapp.account

import java.net.URI
import java.time.LocalDate

internal enum class DestinationKey {
    SIGN_IN,
    CONTROL_PANEL,
    MY_HOME,
    ALL_ACTIVITY,
    WORKS_ACTIVITY,
    MY_ACTIVITY,
    LATEST_WORKS,
    OPTIONS,
    WORKS,
    NEW_WORK,
    DRAFTS,
    PENDING,
    PUBLISHED,
    SENT_BACK,
    MY_FAVORITES,
    READ_LATER,
    LISTS,
    FOLLOWING,
    FOLLOWERS,
    MY_SERIES,
    EDITORS,
    CONTESTS,
    MANAGE_COMMENTS,
    WORK_SETTINGS,
    MY_PROFILE,
    EDIT_PROFILE,
    TOY_STORE,
    HELP,
    LOGOUT,
    OTHER_INTERACTIONS,
}

internal enum class SessionDependency { NONE, REQUIRED }

/** Explicit observation, not a runtime sign-in or session state. */
internal enum class SignedOutTarget { SIGN_IN_PAGE, NOT_OBSERVED }

/** Static launch metadata only. This record contains no member content or account state. */
internal data class Destination(
    val key: DestinationKey,
    val label: String,
    val officialOrigin: URI?,
    /** Only populated for a route with documented target evidence. Never inferred at runtime. */
    val target: URI?,
    /** Human-readable route used when the exact destination has not been verified. */
    val breadcrumb: String?,
    /** Null explicitly means no route validation has been recorded. */
    val lastValidated: LocalDate?,
    val sessionDependency: SessionDependency,
    /** Explicitly record even that the signed-out landing is not observed. */
    val signedOutTarget: SignedOutTarget?,
) {
    val previewDetail: String get() = target?.toASCIIString() ?: breadcrumb.orEmpty()
}

/** These are the 16 rows in ACCOUNT-COVERAGE.md, not member records. */
internal enum class AccountMatrixRow {
    SIGN_IN, CONTROL_PANEL, MY_HOME, OPTIONS, WORKS, FAVORITES, LISTS, FOLLOWING,
    MY_SERIES, EDITORS, CONTESTS, PROFILE, TOY_STORE, HELP, LOGOUT, OTHER_INTERACTIONS,
}

internal object DestinationRegistry {
    private val literoticaOrigin = URI("https://www.literotica.com")
    private val panelRoot = URI("https://www.literotica.com/my/")
    private fun destination(
        key: DestinationKey,
        label: String,
        breadcrumb: String,
        session: SessionDependency = SessionDependency.REQUIRED,
    ) = Destination(key, label, literoticaOrigin, null, breadcrumb, null, session, SignedOutTarget.NOT_OBSERVED)

    /** Information is static and based on checked project docs, not a site lookup here. */
    val destinations: List<Destination> = listOf(
        Destination(DestinationKey.SIGN_IN, "Sign in or switch account", literoticaOrigin, null,
            "Account → Sign in or switch account", null, SessionDependency.NONE, SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.CONTROL_PANEL, "Open member control panel", literoticaOrigin, panelRoot,
            "Account → Open member control panel", LocalDate.of(2026, 12, 8),
            SessionDependency.REQUIRED, SignedOutTarget.SIGN_IN_PAGE),
        destination(DestinationKey.MY_HOME, "My Home", "Account → My Home"),
        destination(DestinationKey.ALL_ACTIVITY, "All activity", "Account → My Home → All Activity"),
        destination(DestinationKey.WORKS_ACTIVITY, "Works activity", "Account → My Home → Works Activity"),
        destination(DestinationKey.MY_ACTIVITY, "My activity", "Account → My Home → My Activity"),
        destination(DestinationKey.LATEST_WORKS, "Latest works", "Account → My Home → Latest works"),
        destination(DestinationKey.OPTIONS, "My Options", "Account → Profile and options → My Options"),
        destination(DestinationKey.WORKS, "Works", "Account → Author workspace → Works"),
        destination(DestinationKey.NEW_WORK, "New work", "Account → Author workspace → New work"),
        destination(DestinationKey.DRAFTS, "Drafts", "Account → Author workspace → Works → Drafts"),
        destination(DestinationKey.PENDING, "Pending", "Account → Author workspace → Works → Pending"),
        destination(DestinationKey.PUBLISHED, "Published", "Account → Author workspace → Works → Published"),
        destination(DestinationKey.SENT_BACK, "Sent Back", "Account → Author workspace → Works → Sent Back"),
        destination(DestinationKey.MY_FAVORITES, "My Favorites", "Account → My Favorites and Lists → My Favorites"),
        destination(DestinationKey.READ_LATER, "Read Later", "Account → My Favorites and Lists → Read Later"),
        destination(DestinationKey.LISTS, "Custom lists", "Account → My Favorites and Lists → Custom lists"),
        destination(DestinationKey.FOLLOWING, "Following", "Account → My Home → Following"),
        destination(DestinationKey.FOLLOWERS, "Followers", "Account → My Home → Followers"),
        destination(DestinationKey.MY_SERIES, "My Series", "Account → Author workspace → My Series"),
        destination(DestinationKey.EDITORS, "Editors", "Account → Author workspace → Editors"),
        destination(DestinationKey.CONTESTS, "Contests", "Account → Author workspace → Contests"),
        destination(DestinationKey.MANAGE_COMMENTS, "Manage comments and voting", "Account → Author workspace → Published work → Comments"),
        destination(DestinationKey.WORK_SETTINGS, "Work settings", "Account → Author workspace → Published work → Settings"),
        destination(DestinationKey.MY_PROFILE, "My Profile", "Account → Profile and options → My Profile"),
        destination(DestinationKey.EDIT_PROFILE, "Edit profile", "Account → Profile and options → Edit profile"),
        destination(DestinationKey.TOY_STORE, "Toy Store", "Account → Profile and options → Toy Store", SessionDependency.NONE),
        destination(DestinationKey.HELP, "Help", "Account → Profile and options → Help", SessionDependency.NONE),
        destination(DestinationKey.LOGOUT, "Sign out of Literotica", "Account → Profile and options → Sign out of Literotica"),
        destination(DestinationKey.OTHER_INTERACTIONS, "Forum and live chat", "Account → Other member interactions", SessionDependency.NONE),
    )

    /** The explicit matrix map is metadata, not part of a destination record. */
    val accountMatrixCoverage: Map<AccountMatrixRow, Set<DestinationKey>> = mapOf(
        AccountMatrixRow.SIGN_IN to setOf(DestinationKey.SIGN_IN),
        AccountMatrixRow.CONTROL_PANEL to setOf(DestinationKey.CONTROL_PANEL),
        AccountMatrixRow.MY_HOME to setOf(DestinationKey.MY_HOME),
        AccountMatrixRow.OPTIONS to setOf(DestinationKey.OPTIONS),
        AccountMatrixRow.WORKS to setOf(DestinationKey.WORKS, DestinationKey.NEW_WORK),
        AccountMatrixRow.FAVORITES to setOf(DestinationKey.MY_FAVORITES),
        AccountMatrixRow.LISTS to setOf(DestinationKey.READ_LATER, DestinationKey.LISTS),
        AccountMatrixRow.FOLLOWING to setOf(DestinationKey.FOLLOWING),
        AccountMatrixRow.MY_SERIES to setOf(DestinationKey.MY_SERIES),
        AccountMatrixRow.EDITORS to setOf(DestinationKey.EDITORS),
        AccountMatrixRow.CONTESTS to setOf(DestinationKey.CONTESTS),
        AccountMatrixRow.PROFILE to setOf(DestinationKey.MY_PROFILE, DestinationKey.EDIT_PROFILE),
        AccountMatrixRow.TOY_STORE to setOf(DestinationKey.TOY_STORE),
        AccountMatrixRow.HELP to setOf(DestinationKey.HELP),
        AccountMatrixRow.LOGOUT to setOf(DestinationKey.LOGOUT),
        AccountMatrixRow.OTHER_INTERACTIONS to setOf(DestinationKey.OTHER_INTERACTIONS),
    )

    /** Returns validation errors rather than guessing a target for incomplete or unverified records. */
    fun validationErrors(records: List<Destination> = destinations): List<String> = buildList {
        if (records.map { it.key }.distinct().size != records.size) add("destination keys must be unique")
        records.forEach { destination ->
            val prefix = destination.key.name
            if (destination.label.isBlank()) add("$prefix: label is required")
            val origin = destination.officialOrigin
            if (!isLiteroticaOrigin(origin)) add("$prefix: official HTTPS Literotica origin is required")
            if (destination.target == null) {
                if (destination.breadcrumb.isNullOrBlank()) add("$prefix: target or breadcrumb is required")
                if (destination.lastValidated != null) add("$prefix: unverified breadcrumb cannot have a validation date")
            } else {
                if (destination.key != DestinationKey.CONTROL_PANEL || destination.target != panelRoot) {
                    add("$prefix: only the exact control panel root has verified target evidence")
                }
                if (origin == null || !isSameOrigin(destination.target, origin)) {
                    add("$prefix: target must match its official origin")
                }
                if (destination.lastValidated == null) add("$prefix: target evidence needs a validation date")
            }
            if (destination.sessionDependency == SessionDependency.REQUIRED && destination.signedOutTarget == null) {
                add("$prefix: required session needs an explicit signed-out target observation")
            }
        }
    }

    private fun isLiteroticaOrigin(uri: URI?): Boolean = uri != null && uri.isAbsolute &&
        uri.scheme.equals("https", ignoreCase = true) &&
        uri.host.equals("www.literotica.com", ignoreCase = true) &&
        uri.rawUserInfo == null && (uri.port == -1 || uri.port == 443) &&
        (uri.rawPath.isNullOrEmpty() || uri.rawPath == "/") && uri.rawQuery == null && uri.rawFragment == null

    private fun isSameOrigin(target: URI, origin: URI): Boolean =
        target.scheme.equals(origin.scheme, ignoreCase = true) &&
            target.host.equals(origin.host, ignoreCase = true) && target.port == origin.port &&
            target.rawUserInfo == null && target.rawQuery == null && target.rawFragment == null
}
