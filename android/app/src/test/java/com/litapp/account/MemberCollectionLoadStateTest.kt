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
    fun noSelectionIsNotRequested() {
        assertEquals(MemberCollectionLoadState.NotRequested, state(hasSelectedList = false))
    }

    @Test
    fun loadingWinsBeforeAnyFailureState() {
        assertEquals(
            MemberCollectionLoadState.Loading,
            state(loading = true, error = "offline", loaded = false),
        )
    }

    @Test
    fun challengeAndRestrictedAreDistinct() {
        assertEquals(
            MemberCollectionLoadState.ChallengeRequired,
            state(challengeUrl = "https://www.literotica.com/verify", error = "verify"),
        )
        assertEquals(MemberCollectionLoadState.Restricted, state(restricted = true, error = "denied"))
    }

    @Test
    fun interruptedRequestNeverLooksLikeAnEmptyList() {
        val value = state(loaded = false, itemCount = 0, interrupted = true)
        assertEquals(MemberCollectionLoadState.Interrupted, value)
    }

    @Test
    fun failedRequestNeverLooksLikeAnEmptyList() {
        val value = state(loaded = false, itemCount = 0, error = "Couldn't load these stories. Try again.")
        assertEquals(MemberCollectionLoadState.Failed, value)
    }

    @Test
    fun onlyACompletedLoadedResponseCanBeEmpty() {
        assertEquals(MemberCollectionLoadState.NotRequested, state(loaded = false, itemCount = 0))
        assertEquals(MemberCollectionLoadState.Empty, state(loaded = true, itemCount = 0))
        assertEquals(MemberCollectionLoadState.Loaded, state(loaded = true, itemCount = 2))
    }
}
