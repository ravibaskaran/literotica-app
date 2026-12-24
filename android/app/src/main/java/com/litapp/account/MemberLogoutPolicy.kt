package com.litapp.account

/** Removing a saved login is local-only; an active sign-out holds a session. */
enum class MemberSignOutKind { LocalRemoval, ActiveSignOut }

/** Only an active sign-out holding a session JWT may contact the site. */
fun shouldCallRemoteLogout(kind: MemberSignOutKind, hasSessionJwt: Boolean): Boolean =
    kind == MemberSignOutKind.ActiveSignOut && hasSessionJwt

/** Shared command selection: only a verified in-memory session is an active sign-out. */
fun signOutKindForCurrentState(hasSession: Boolean, status: MemberSessionStatus): MemberSignOutKind =
    if (hasSession && status == MemberSessionStatus.Verified) {
        MemberSignOutKind.ActiveSignOut
    } else {
        MemberSignOutKind.LocalRemoval
    }

enum class RemoteLogoutStatus { NotAttempted, Accepted, Rejected, Unknown }

/** Bounded HTTP outcomes that may result from a remote logout attempt. */
enum class RemoteLogoutHttpOutcome {
    NotAttempted,
    Ok,
    Unauthorized,
    NotFound,
    Challenge,
    Offline,
    RateLimited,
    Unavailable,
}

/**
 * Only [RemoteLogoutHttpOutcome.Ok] proves the server accepted the logout.
 *
 * Unauthorized is Rejected: the server refused the token, which does not prove
 * revocation because the token may already be expired or refused. NotFound and
 * transport, challenge and rate-limit outcomes are Unknown; a 404 must never be
 * read as success because it does not prove the session ended.
 */
fun classifyRemoteLogoutStatus(httpOutcome: RemoteLogoutHttpOutcome): RemoteLogoutStatus = when (httpOutcome) {
    RemoteLogoutHttpOutcome.Ok -> RemoteLogoutStatus.Accepted
    RemoteLogoutHttpOutcome.Unauthorized -> RemoteLogoutStatus.Rejected
    RemoteLogoutHttpOutcome.NotAttempted -> RemoteLogoutStatus.NotAttempted
    RemoteLogoutHttpOutcome.NotFound,
    RemoteLogoutHttpOutcome.Challenge,
    RemoteLogoutHttpOutcome.Offline,
    RemoteLogoutHttpOutcome.RateLimited,
    RemoteLogoutHttpOutcome.Unavailable,
    -> RemoteLogoutStatus.Unknown
}

/**
 * User-facing result of a local sign-out. A durable clear announces the local
 * result. Any other outcome, including a null clear, warns that the saved login
 * could not be fully removed and needs a retry; it never claims a server result.
 */
fun localSignOutResultMessage(kind: MemberSignOutKind, clearOutcome: VaultClearOutcome?): String {
    if (clearOutcome?.isDurableSuccess() == true) {
        return when (kind) {
            MemberSignOutKind.LocalRemoval -> "Saved login removed from this device."
            MemberSignOutKind.ActiveSignOut -> "Signed out on this device."
        }
    }
    return when (kind) {
        MemberSignOutKind.LocalRemoval ->
            "Couldn't remove the saved login from this device. Retry before closing the app."
        MemberSignOutKind.ActiveSignOut ->
            checkNotNull(logoutWarningForClear(clearOutcome as? VaultClearOutcome.Failed ?: VaultClearOutcome.Failed()))
    }
}

/** A late callback from a previous account generation must not touch the new account. */
fun isAccountSwitchStale(resultGeneration: Long, currentGeneration: Long): Boolean =
    resultGeneration != currentGeneration
