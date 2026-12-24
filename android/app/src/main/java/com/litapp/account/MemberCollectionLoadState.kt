package com.litapp.account

/**
 * Distinct lifecycle states for a signed-in website collection page so an
 * interrupted, failed or restricted request never renders as a successful empty list.
 */
enum class MemberCollectionLoadState {
    NotRequested,
    Loading,
    Loaded,
    Empty,
    Interrupted,
    Failed,
    Restricted,
    ChallengeRequired,
}

internal fun memberCollectionLoadState(
    hasSelectedList: Boolean,
    loading: Boolean,
    loaded: Boolean,
    itemCount: Int,
    error: String?,
    challengeUrl: String?,
    interrupted: Boolean,
    restricted: Boolean,
): MemberCollectionLoadState = when {
    !hasSelectedList -> MemberCollectionLoadState.NotRequested
    loading -> MemberCollectionLoadState.Loading
    challengeUrl != null -> MemberCollectionLoadState.ChallengeRequired
    restricted -> MemberCollectionLoadState.Restricted
    interrupted -> MemberCollectionLoadState.Interrupted
    error != null -> MemberCollectionLoadState.Failed
    loaded && itemCount > 0 -> MemberCollectionLoadState.Loaded
    loaded -> MemberCollectionLoadState.Empty
    else -> MemberCollectionLoadState.NotRequested
}
