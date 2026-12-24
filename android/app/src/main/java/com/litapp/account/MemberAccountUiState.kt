package com.litapp.account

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
    canOfferRemoveSavedLogin(presence) -> AccountScreenSurface.LockedSavedCredential
    canShowCredentialForm && !hasSession -> AccountScreenSurface.SignInForm
    !hasSession && status == MemberSessionStatus.ExpiredOrRevoked -> AccountScreenSurface.ExpiredSignedOut
    else -> AccountScreenSurface.GuestNoCredential
}

internal const val SIGN_IN_UNAVAILABLE_HEADLINE = "Sign-in isn't available in this version."

internal fun guestNoCredentialBody(): String =
    "Reading, search and your local Library still work. Open the website in your browser for account tools."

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

/** Lists and Collections are the same website-lists index; normalise so tabs and detail agree. */
internal fun normalizeAccountSection(section: AccountSection): AccountSection =
    if (section == AccountSection.Lists) AccountSection.Collections else section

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
): CollectionShortcutPresentation {
    val native = info?.supportedForNativeRead == true
    val subtitle = when {
        info != null -> info.explanation
        listsFailed -> "Website lists couldn't load. Refresh or open the website."
        listsLoading -> "Loading website lists…"
        !listsLoaded -> "Website lists aren't loaded yet. Open the website to view this collection."
        else -> "$title was not returned by the app's website lists read. Opens the website instead."
    }
    val source = when {
        native -> "Native read-only · website list"
        info != null -> "Website"
        listsFailed -> "Website · list load failed"
        listsLoading || !listsLoaded -> "Website · loading"
        else -> "Website"
    }
    return CollectionShortcutPresentation(
        subtitle = subtitle,
        sourceLabel = source,
        useNativeRead = native,
    )
}
