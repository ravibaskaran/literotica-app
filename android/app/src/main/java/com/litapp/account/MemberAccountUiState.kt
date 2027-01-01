package com.litapp.account

import com.litapp.core.AuthNetworkFailure
import com.litapp.core.AuthRequestStage
import com.litapp.core.authNetworkMessage

/**
 * Top-level Account screen surface derived from session, status, saved-credential
 * presence and login policy. Keeps checking, guest, locked and verified states
 * separate so the UI never flashes a login form, private content or a destructive
 * action while storage is still being read.
 */
internal enum class AccountScreenSurface {
    Checking,
    SignInForm,
    GuestNoCredential,
    ExpiredSignedOut,
    LockedSavedCredential,
    UnverifiedSession,
    VerifiedHub,
}

internal fun accountScreenSurface(
    hasSession: Boolean,
    status: MemberSessionStatus,
    presence: MemberCredentialPresence,
    canShowCredentialForm: Boolean,
): AccountScreenSurface = when {
    hasSession && status == MemberSessionStatus.Verified -> AccountScreenSurface.VerifiedHub
    presence == MemberCredentialPresence.Checking -> AccountScreenSurface.Checking
    status == MemberSessionStatus.Restoring -> AccountScreenSurface.Checking
    hasSession && status == MemberSessionStatus.Verifying -> AccountScreenSurface.Checking
    hasSession && status == MemberSessionStatus.IdentityLocked -> AccountScreenSurface.LockedSavedCredential
    hasSession -> AccountScreenSurface.UnverifiedSession
    // After confirmed local expiry/rejection the credential form must stay reachable even
    // while a failed clear leaves a saved record present; shared feedback offers cleanup retry.
    !hasSession && status == MemberSessionStatus.ExpiredOrRevoked &&
        canShowCredentialForm -> AccountScreenSurface.SignInForm
    canOfferRemoveSavedLogin(presence) -> AccountScreenSurface.LockedSavedCredential
    canShowCredentialForm && !hasSession -> AccountScreenSurface.SignInForm
    !hasSession && status == MemberSessionStatus.ExpiredOrRevoked -> AccountScreenSurface.ExpiredSignedOut
    else -> AccountScreenSurface.GuestNoCredential
}

internal const val SIGN_IN_UNAVAILABLE_HEADLINE = "Sign-in isn't available in this version."

internal fun guestNoCredentialBody(): String =
    "Reading, search and your local Library still work without signing in."

internal fun expiredSignedOutBody(canSignIn: Boolean): String =
    if (canSignIn) {
        "Your session has ended. Sign in again to view member content. Reading and your local Library still work."
    } else {
        "Your session has ended. Reading and your local Library still work."
    }

internal enum class MemberSignInFieldError { UsernameRequired, PasswordRequired }

internal fun memberSignInValidation(username: String, password: String): MemberSignInFieldError? = when {
    username.isBlank() -> MemberSignInFieldError.UsernameRequired
    password.isBlank() -> MemberSignInFieldError.PasswordRequired
    else -> null
}

internal fun memberSignInValidationMessage(error: MemberSignInFieldError): String = when (error) {
    MemberSignInFieldError.UsernameRequired -> "Enter your Literotica username or email."
    MemberSignInFieldError.PasswordRequired -> "Enter your password."
}

/** Remember is offered only in the opt-in Persistent mode; SessionOnly and Unavailable never show it. */
internal fun shouldOfferRememberOption(mode: NativeAuthMode, persistenceOptInRequired: Boolean): Boolean =
    mode == NativeAuthMode.Persistent && persistenceOptInRequired

internal const val SIGNED_IN_STATUS_LABEL = "Signed in"

internal fun signedInStatusLabel(): String = SIGNED_IN_STATUS_LABEL

/**
 * AUTH67 opt-in label. The saved JWT still expires; LitApp stores no password, so
 * recovery is an on-device password manager or manual entry. Never promise more.
 */
internal const val REMEMBER_SIGN_IN_LABEL =
    "Keep me signed in on this device while my session is valid. " +
        "If it expires, you can use your password manager."

internal enum class MemberAuthRecoveryKind {
    None,
    BadCredentials,
    Offline,
    Timeout,
    ManualChallenge,
    SectionDenied,
    ExpiredSession,
    RateLimited,
    ServiceUnavailable,
    VerificationUnconfirmed,
}

internal data class MemberAuthRecovery(
    val kind: MemberAuthRecoveryKind,
    val title: String,
    val message: String,
    val canRetry: Boolean,
    val requiresReEntry: Boolean,
    val isChallenge: Boolean,
)

// Only display messages generated from known stages and failure categories, never raw transport text.
private val authConnectionErrors = AuthRequestStage.entries.flatMap { stage ->
    AuthNetworkFailure.entries.map { failure -> authNetworkMessage(stage, failure) to failure }
}.toMap()

/**
 * Pure recovery copy classifier. Separates bad credentials, offline, timeout, manual
 * challenge, section denial and expiry without echoing raw errors or secrets into actions.
 */
internal fun memberAuthRecovery(
    authError: String?,
    challengeUrl: String?,
    sessionStatus: MemberSessionStatus,
    hasSession: Boolean,
    canShowCredentialForm: Boolean,
): MemberAuthRecovery {
    val error = authError?.trim().orEmpty()
    val lower = error.lowercase()
    val challenge = challengeUrl != null ||
        sessionStatus == MemberSessionStatus.ChallengeRequired ||
        lower.contains("cloudflare") ||
        lower.contains("verification required")
    if (challenge) {
        return MemberAuthRecovery(
            kind = MemberAuthRecoveryKind.ManualChallenge,
            title = "Verification required",
            message = error.ifBlank { "Literotica needs a manual verification before member content can load." },
            canRetry = false,
            requiresReEntry = !hasSession,
            isChallenge = true,
        )
    }
    authConnectionErrors[error]?.let { failure ->
        val timedOut = failure == AuthNetworkFailure.Timeout
        return MemberAuthRecovery(
            kind = if (timedOut) MemberAuthRecoveryKind.Timeout else MemberAuthRecoveryKind.Offline,
            title = if (timedOut) "Connection timed out" else "Connection problem",
            message = error,
            canRetry = true,
            requiresReEntry = !hasSession,
            isChallenge = false,
        )
    }
    val badCredentials = lower.contains("invalid username or password") ||
        lower.contains("incorrect username or password") ||
        lower.contains("bad credentials") ||
        (!hasSession && sessionStatus == MemberSessionStatus.SignedOut &&
            lower.contains("sign in required or session expired"))
    if (badCredentials) {
        return MemberAuthRecovery(
            kind = MemberAuthRecoveryKind.BadCredentials,
            title = "Sign-in failed",
            message = "Invalid username or password. Re-enter your credentials to try again.",
            canRetry = false,
            requiresReEntry = true,
            isChallenge = false,
        )
    }
    if (lower.contains("access denied") || (lower.contains("denied") && lower.contains("section"))) {
        return MemberAuthRecovery(
            kind = MemberAuthRecoveryKind.SectionDenied,
            title = "Access denied",
            message = error.ifBlank {
                "Access denied for this section. Private views stay locked. Sign in again to retry."
            },
            canRetry = false,
            requiresReEntry = canShowCredentialForm,
            isChallenge = false,
        )
    }
    if (sessionStatus == MemberSessionStatus.ExpiredOrRevoked ||
        lower.contains("session has ended") ||
        lower.contains("session expired") ||
        lower.contains("expired") ||
        lower.contains("sign in required")
    ) {
        return MemberAuthRecovery(
            kind = MemberAuthRecoveryKind.ExpiredSession,
            title = "Session expired",
            message = "Your session has ended. Sign in again to view member content.",
            canRetry = false,
            requiresReEntry = canShowCredentialForm,
            isChallenge = false,
        )
    }
    if (lower.contains("timed out") || lower.contains("timeout")) {
        return MemberAuthRecovery(
            kind = MemberAuthRecoveryKind.Timeout,
            title = "Sign-in timed out",
            message = "The request timed out. Check your connection and try again.",
            canRetry = true,
            requiresReEntry = !hasSession,
            isChallenge = false,
        )
    }
    if (lower.contains("could not reach") ||
        lower.contains("offline") ||
        lower.contains("check your connection") ||
        lower.contains("connection unavailable") ||
        lower.contains("no connection") ||
        lower.contains("network")
    ) {
        return MemberAuthRecovery(
            kind = MemberAuthRecoveryKind.Offline,
            title = "Could not reach Literotica",
            message = "Could not reach Literotica. Check your connection and try again.",
            canRetry = true,
            requiresReEntry = !hasSession,
            isChallenge = false,
        )
    }
    if (lower.contains("too many requests") || lower.contains("rate limit")) {
        return MemberAuthRecovery(
            kind = MemberAuthRecoveryKind.RateLimited,
            title = "Too many requests",
            message = "Literotica is rate limiting requests. Try again later.",
            canRetry = true,
            requiresReEntry = !hasSession,
            isChallenge = false,
        )
    }
    if (lower.contains("could not verify") || lower.contains("could not confirm")) {
        return MemberAuthRecovery(
            kind = MemberAuthRecoveryKind.VerificationUnconfirmed,
            title = "Could not confirm session",
            message = error.ifBlank { "Couldn't confirm your session. Private member content stays locked." },
            canRetry = true,
            requiresReEntry = !hasSession && canShowCredentialForm,
            isChallenge = false,
        )
    }
    if (error.isNotBlank() || sessionStatus == MemberSessionStatus.Unavailable) {
        return MemberAuthRecovery(
            kind = MemberAuthRecoveryKind.ServiceUnavailable,
            title = if (hasSession) "Session unverified" else "Sign-in failed",
            message = error.ifBlank {
                "Couldn't confirm your session with Literotica. Private member content stays locked. Retry when connected."
            },
            canRetry = true,
            requiresReEntry = !hasSession && canShowCredentialForm,
            isChallenge = false,
        )
    }
    return MemberAuthRecovery(
        kind = MemberAuthRecoveryKind.None,
        title = "",
        message = "",
        canRetry = false,
        requiresReEntry = false,
        isChallenge = false,
    )
}

internal fun shouldOfferSessionRetry(
    recovery: MemberAuthRecovery,
    retryAction: AccountRetryAction,
    hasSession: Boolean,
): Boolean = hasSession &&
    retryAction == AccountRetryAction.VerifySession &&
    recovery.kind != MemberAuthRecoveryKind.ManualChallenge &&
    recovery.kind != MemberAuthRecoveryKind.SectionDenied &&
    recovery.kind != MemberAuthRecoveryKind.ExpiredSession

internal fun shouldOfferReEntry(
    recovery: MemberAuthRecovery,
    hasSession: Boolean,
    canShowCredentialForm: Boolean,
): Boolean = hasSession &&
    canShowCredentialForm &&
    (recovery.kind == MemberAuthRecoveryKind.SectionDenied ||
        recovery.kind == MemberAuthRecoveryKind.ExpiredSession)

/** Only observed sort options per collection; do not infer identical options everywhere. */
internal fun memberListAllowedSorts(kind: MemberCollectionKind): List<MemberListSort> = when (kind) {
    MemberCollectionKind.FavoriteStories -> listOf(
        MemberListSort.DateAdded,
        MemberListSort.TitleAZ,
    )
    else -> listOf(MemberListSort.DateAdded)
}

internal fun lockedSavedLoginHeadline(presence: MemberCredentialPresence): String = when (presence) {
    MemberCredentialPresence.ReadFailed -> "Saved login couldn't be read"
    else -> "Saved login couldn't be verified"
}

internal fun lockedSavedLoginBody(
    presence: MemberCredentialPresence,
    failureReason: VaultFailureReason?,
): String = when (presence) {
    MemberCredentialPresence.ReadFailed -> credentialReadFailureMessage(failureReason)
    MemberCredentialPresence.Absent ->
        "This session couldn't be verified and no saved login remains on this device. " +
            "Member Activity and website Lists stay locked. Reading and your local Library still work."
    else ->
        "A saved login is still on this device, but it couldn't be verified. " +
            "Member Activity and website Lists stay locked. Reading and your local Library still work."
}

internal enum class AccountRetryAction { None, ReadSavedLogin, VerifySession }

private val RETRYABLE_SESSION_STATUSES: Set<MemberSessionStatus> = setOf(
    MemberSessionStatus.Unavailable,
    MemberSessionStatus.ChallengeRequired,
    MemberSessionStatus.RateLimited,
)

/**
 * Retry is offered only when it can change the outcome: a failed vault read can be
 * re-read, and re-checking a session requires an approved verifier. A locked identity
 * never offers a futile "Confirm session" action.
 */
internal fun accountRetryAction(
    hasSession: Boolean,
    status: MemberSessionStatus,
    presence: MemberCredentialPresence,
    canVerifySession: Boolean,
    failureReason: VaultFailureReason? = null,
): AccountRetryAction = when {
    !hasSession && presence == MemberCredentialPresence.ReadFailed &&
        failureReason !in PERMANENT_READ_FAILURES -> AccountRetryAction.ReadSavedLogin
    hasSession && canVerifySession && status in RETRYABLE_SESSION_STATUSES -> AccountRetryAction.VerifySession
    else -> AccountRetryAction.None
}

private val PERMANENT_READ_FAILURES: Set<VaultFailureReason?> = setOf(
    VaultFailureReason.KeyMissing,
    VaultFailureReason.CorruptRecord,
)

internal enum class ChallengeCompletionAction {
    /** Return to credential entry; never replay a cleared password or fall back to vault restore. */
    ReturnToCredentialEntry,

    /** Re-check the original session for this request. */
    RetryOriginalSession,

    /** No retry action is meaningful. */
    None,
}

internal fun challengeCompletionAction(
    canShowCredentialForm: Boolean,
    hasSession: Boolean,
): ChallengeCompletionAction = when {
    canShowCredentialForm && !hasSession -> ChallengeCompletionAction.ReturnToCredentialEntry
    hasSession -> ChallengeCompletionAction.RetryOriginalSession
    else -> ChallengeCompletionAction.None
}

/** Removal is hidden while a pending clear is being retried through its dedicated retry action. */
internal fun shouldOfferSavedLoginRemoval(
    presence: MemberCredentialPresence,
    vaultClearPending: Boolean,
): Boolean = canOfferRemoveSavedLogin(presence) && !vaultClearPending

internal fun shouldOfferVaultClearRetry(vaultClearPending: Boolean): Boolean = vaultClearPending

/**
 * Confirmation wording for local-only saved-login removal. Null when there is no
 * saved or unreadable record, so the confirmation never appears without a credential.
 */
internal data class SavedLoginRemovalConfirmation(
    val buttonLabel: String,
    val helperText: String,
    val dialogTitle: String,
    val dialogMessage: String,
    val confirmLabel: String,
    val dismissLabel: String,
)

internal fun savedLoginRemovalConfirmation(
    presence: MemberCredentialPresence,
): SavedLoginRemovalConfirmation? = if (!canOfferRemoveSavedLogin(presence)) {
    null
} else {
    SavedLoginRemovalConfirmation(
        buttonLabel = "Remove saved login from this device",
        helperText = "Removes only the saved login from this device. Local Library, history, bookmarks, " +
            "lists and downloads stay untouched. It does not sign out the website.",
        dialogTitle = "Remove saved login?",
        dialogMessage = "Removes the saved login from this device only. It does not sign you out on the " +
            "website. Local Library, history, bookmarks, lists and downloads stay untouched.",
        confirmLabel = "Remove",
        dismissLabel = "Cancel",
    )
}

internal const val LOCAL_DEVICE_SOURCE_LABEL = "On this device"
internal const val HOME_PREVIEW_HEADING = "Latest published stories"
internal const val HOME_CONTINUE_HEADING = "Continue reading"

/**
 * Lists/Collections are the same website-lists index. Following is website-only and
 * grouped under the single secondary Website tools section.
 */
internal fun normalizeAccountSection(section: AccountSection): AccountSection = when (section) {
    AccountSection.Lists -> AccountSection.Collections
    AccountSection.Following -> AccountSection.Tools
    else -> section
}

internal fun accountSectionLabel(section: AccountSection): String = when (section) {
    AccountSection.Home -> "Home"
    AccountSection.Activity -> "Activity"
    AccountSection.Collections, AccountSection.Lists -> "Collections"
    AccountSection.Following, AccountSection.Tools -> WEBSITE_TOOLS_SECTION_TITLE
}

internal data class AccountPrimaryTab(val section: AccountSection, val label: String)

internal fun primaryAccountTabs(): List<AccountPrimaryTab> = listOf(
    AccountPrimaryTab(AccountSection.Home, accountSectionLabel(AccountSection.Home)),
    AccountPrimaryTab(AccountSection.Activity, accountSectionLabel(AccountSection.Activity)),
    AccountPrimaryTab(AccountSection.Collections, accountSectionLabel(AccountSection.Collections)),
)

internal fun accountSectionForRoute(route: PendingMemberRoute): AccountSection =
    normalizeAccountSection(route.section)

internal fun isMemberListDetail(section: AccountSection, hasSelectedList: Boolean): Boolean =
    hasSelectedList && normalizeAccountSection(section) == AccountSection.Collections

internal fun resumedRouteListId(route: PendingMemberRoute?): Int? =
    route?.takeIf { normalizeAccountSection(it.section) == AccountSection.Collections }?.listId

/**
 * Keeps waiting while the list index is still loading; clears the pending list id
 * once the index is loaded and the intended list is no longer present.
 */
internal fun resolveResumedListId(
    resumedListId: Int?,
    availableListIds: Set<Int>,
    listsLoaded: Boolean,
): Int? = when {
    resumedListId == null -> null
    resumedListId in availableListIds -> resumedListId
    listsLoaded -> null
    else -> resumedListId
}

internal data class CollectionShortcutPresentation(
    val subtitle: String,
    val sourceLabel: String,
    val useNativeRead: Boolean,
)

/**
 * Loading or failed website lists must not be presented as a missing collection;
 * only a completed, successful read that lacks the row says it was not returned.
 */
internal fun collectionShortcutPresentation(
    title: String,
    info: MemberCollectionInfo?,
    listsLoaded: Boolean,
    listsLoading: Boolean,
    listsFailed: Boolean,
    listsRestricted: Boolean = false,
    listsInterrupted: Boolean = false,
): CollectionShortcutPresentation {
    val native = info?.canOpenNativeList == true && !listsRestricted && !listsInterrupted
    val subtitle = when {
        listsRestricted -> "Lists aren't available for this account. Sign in again."
        listsInterrupted -> "Loading lists was interrupted."
        info != null -> if (native) "" else info.explanation
        listsFailed -> "Couldn't load lists."
        listsLoading -> "Loading"
        !listsLoaded -> "Not loaded yet."
        else -> "$title wasn't found. Refresh to try again."
    }
    val source = if (native) "" else if (listsLoaded && info != null && !info.canOpenNativeList) "Website" else ""
    return CollectionShortcutPresentation(
        subtitle = subtitle,
        sourceLabel = source,
        useNativeRead = native,
    )
}
internal enum class CollectionShortcutOpenMode {
    NativeList,
    PendingNativeShortcut,
    Unavailable,
    WebsiteFallback,
}

/** One launch policy for Favorites/Read Later shortcuts: native when proven, never an automatic browser jump. */
internal fun collectionShortcutOpenMode(
    presentation: CollectionShortcutPresentation,
    info: MemberCollectionInfo?,
    listsLoading: Boolean,
    listsLoaded: Boolean,
    listsFailed: Boolean,
    listsRestricted: Boolean = false,
    listsInterrupted: Boolean = false,
): CollectionShortcutOpenMode = when {
    presentation.useNativeRead && !listsRestricted && !listsInterrupted -> CollectionShortcutOpenMode.NativeList
    listsFailed || listsRestricted || listsInterrupted -> CollectionShortcutOpenMode.Unavailable
    info != null -> if (info.canOpenNativeList) CollectionShortcutOpenMode.NativeList else CollectionShortcutOpenMode.WebsiteFallback
    listsLoading -> CollectionShortcutOpenMode.PendingNativeShortcut
    else -> CollectionShortcutOpenMode.Unavailable
}
