package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Test

class MemberCollectionLoadStateTest {
    private fun state(
        hasSelectedList: Boolean = true,
        loading: Boolean = false,
        loaded: Boolean = false,
        itemCount: Int = 0,
        error: String? = null,
        challengeUrl: String? = null,
        interrupted: Boolean = false,
        restricted: Boolean = false,
    ) = memberCollectionLoadState(
        hasSelectedList,
        loading,
        loaded,
        itemCount,
        error,
        challengeUrl,
        interrupted,
        restricted,
    )

    @Test
    fun collectionLoadStatePrecedenceCoversEveryOutcome() {
        assertEquals(MemberCollectionLoadState.NotRequested, state(hasSelectedList = false))
        assertEquals(
            MemberCollectionLoadState.Loading,
            state(loading = true, error = "offline", loaded = false),
        )
        assertEquals(
            MemberCollectionLoadState.ChallengeRequired,
            state(challengeUrl = "https://www.literotica.com/verify", error = "verify"),
        )
        assertEquals(MemberCollectionLoadState.Restricted, state(restricted = true, error = "denied"))
        assertEquals(
            MemberCollectionLoadState.Interrupted,
            state(loaded = false, itemCount = 0, interrupted = true),
        )
        assertEquals(
            MemberCollectionLoadState.Failed,
            state(loaded = false, itemCount = 0, error = "Couldn't load these stories. Try again."),
        )
        assertEquals(MemberCollectionLoadState.NotRequested, state(loaded = false, itemCount = 0))
        assertEquals(MemberCollectionLoadState.Empty, state(loaded = true, itemCount = 0))
        assertEquals(MemberCollectionLoadState.Loaded, state(loaded = true, itemCount = 2))
    }
}
