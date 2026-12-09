package com.litapp.account

import java.net.URI
import java.time.LocalDate

internal enum class DestinationKey {
    SIGN_IN,
    CONTROL_PANEL,
    MY_HOME,
    OPTIONS,
    WORKS,
    MY_FAVORITES,
    LISTS,
    FOLLOWING,
    MY_SERIES,
    EDITORS,
    CONTESTS,
    MY_PROFILE,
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

internal object DestinationRegistry {
    private val literoticaOrigin = URI("https://www.literotica.com")
    private val panelRoot = URI("https://www.literotica.com/my/")

    /** Information is static and based on the checked project docs, not a site lookup here. */
    val destinations: List<Destination> = listOf(
        Destination(DestinationKey.SIGN_IN, "Sign in or switch account", literoticaOrigin, null,
            "Account → Sign in or switch account", null, SessionDependency.NONE, SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.CONTROL_PANEL, "Open member control panel", literoticaOrigin, panelRoot,
            "Account → Open member control panel", LocalDate.of(2026, 12, 8),
            SessionDependency.REQUIRED, SignedOutTarget.SIGN_IN_PAGE),
        Destination(DestinationKey.MY_HOME, "My Home", literoticaOrigin, null,
            "Account → My Home", null, SessionDependency.REQUIRED, SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.OPTIONS, "My Options", literoticaOrigin, null,
            "Account → Profile and options → My Options", null, SessionDependency.REQUIRED,
            SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.WORKS, "Works or New work", literoticaOrigin, null,
            "Account → Author workspace → Works or New work", null, SessionDependency.REQUIRED,
            SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.MY_FAVORITES, "My Favorites", literoticaOrigin, null,
            "Account → My Favorites and Lists → My Favorites", null, SessionDependency.REQUIRED,
            SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.LISTS, "Lists", literoticaOrigin, null,
            "Account → My Favorites and Lists", null, SessionDependency.REQUIRED, SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.FOLLOWING, "Following", literoticaOrigin, null,
            "Account → Following", null, SessionDependency.REQUIRED, SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.MY_SERIES, "My Series", literoticaOrigin, null,
            "Account → Author workspace → My Series", null, SessionDependency.REQUIRED,
            SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.EDITORS, "Editors", literoticaOrigin, null,
            "Account → Author workspace → Editors", null, SessionDependency.REQUIRED,
            SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.CONTESTS, "Contests", literoticaOrigin, null,
            "Account → Author workspace → Contests", null, SessionDependency.REQUIRED,
            SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.MY_PROFILE, "My Profile", literoticaOrigin, null,
            "Account → Profile and options → My Profile", null, SessionDependency.REQUIRED,
            SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.TOY_STORE, "Toy Store", literoticaOrigin, null,
            "Account → Profile and options → Toy Store", null, SessionDependency.REQUIRED,
            SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.HELP, "Help", literoticaOrigin, null,
            "Account → Profile and options → Help", null, SessionDependency.NONE, SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.LOGOUT, "Sign out of Literotica", literoticaOrigin, null,
            "Account → Profile and options → Sign out of Literotica", null, SessionDependency.REQUIRED,
            SignedOutTarget.NOT_OBSERVED),
        Destination(DestinationKey.OTHER_INTERACTIONS, "Other member interactions", literoticaOrigin, null,
            "Open the relevant Literotica story or community page", null, SessionDependency.NONE,
            SignedOutTarget.NOT_OBSERVED),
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
