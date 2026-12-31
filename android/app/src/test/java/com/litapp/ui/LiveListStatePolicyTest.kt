package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class LiveListStatePolicyTest {

    @Test
    fun detailsKeyChangesWithWorkId() {
        assertEquals(LiveListStatePolicy.detailsKey(42L), LiveListStatePolicy.detailsKey(42L))
        assertNotEquals(LiveListStatePolicy.detailsKey(42L), LiveListStatePolicy.detailsKey(43L))
    }

    @Test
    fun seriesKeyPrefersIdAndFallsBackToNormalizedTitle() {
        assertEquals("series:7", LiveListStatePolicy.seriesKey(7, "Original Title"))
        assertEquals("series:7", LiveListStatePolicy.seriesKey(7, "Changed Title"))
        assertEquals(
            LiveListStatePolicy.seriesKey(null, "  Harbor  Light "),
            LiveListStatePolicy.seriesKey(0, "harbor light"),
        )
        assertNotEquals(
            LiveListStatePolicy.seriesKey(null, "Harbor Light"),
            LiveListStatePolicy.seriesKey(null, "Quiet Meadow"),
        )
    }

    @Test
    fun authorKeyPrefersIdAndFallsBackToNormalizedUsername() {
        assertEquals("author:12", LiveListStatePolicy.authorKey(12, "Writer"))
        assertEquals("author:12", LiveListStatePolicy.authorKey(12, "RenamedWriter"))
        assertEquals(
            LiveListStatePolicy.authorKey(0, "  MixedCase "),
            LiveListStatePolicy.authorKey(0, "mixedcase"),
        )
        assertNotEquals(
            LiveListStatePolicy.authorKey(0, "alice"),
            LiveListStatePolicy.authorKey(0, "bob"),
        )
    }

    @Test
    fun keyedUiStateReusesSameKeyAndResetsWhenKeyChanges() {
        val states = KeyedUiState { Any() }
        val first = states.stateFor("details:1")
        assertSame(first, states.stateFor("details:1"))

        val second = states.stateFor("details:2")
        assertNotSame(first, second)
        assertSame(second, states.stateFor("details:2"))

        val returned = states.stateFor("details:1")
        assertSame(first, returned)
        assertSame(returned, states.stateFor("details:1"))
    }
}
