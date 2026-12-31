package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveDestinationMembershipPolicyTest {

    @Test
    fun membershipIsNotActionableUntilCurrentSnapshotIsLoaded() {
        val initial = SaveDestinationMembershipState()
        assertNull(SaveDestinationMembershipPolicy.memberListIdsFor(initial, "w1", 1L))
        assertNull(SaveDestinationMembershipPolicy.errorFor(initial, "w1", 1L))
        assertFalse(SaveDestinationMembershipPolicy.isActionable(initial, "w1", 1L))
        assertNull(SaveDestinationMembershipPolicy.listToggleTarget(initial, "w1", 1L, 10L))

        val (loading, request) = SaveDestinationMembershipPolicy.beginLoad(initial, "w1", 1L)
        assertEquals(SaveDestinationMembershipPolicy.key("w1", 1L), loading.key)
        assertTrue(loading.loading)
        assertNull(SaveDestinationMembershipPolicy.memberListIdsFor(loading, "w1", 1L))
        assertNull(SaveDestinationMembershipPolicy.listToggleTarget(loading, "w1", 1L, 10L))

        val loaded = SaveDestinationMembershipPolicy.completeLoad(
            state = loading,
            request = request,
            liveWorkId = "w1",
            liveRevision = 1L,
            result = setOf(10L, 20L),
        )
        assertEquals(setOf(10L, 20L), SaveDestinationMembershipPolicy.memberListIdsFor(loaded, "w1", 1L))
        assertNull(SaveDestinationMembershipPolicy.errorFor(loaded, "w1", 1L))
        assertTrue(SaveDestinationMembershipPolicy.isActionable(loaded, "w1", 1L))
        assertEquals(
            SaveDestinationListTarget.Remove,
            SaveDestinationMembershipPolicy.listToggleTarget(loaded, "w1", 1L, 10L),
        )
        assertEquals(
            SaveDestinationListTarget.Add,
            SaveDestinationMembershipPolicy.listToggleTarget(loaded, "w1", 1L, 30L),
        )
    }

    @Test
    fun revisionChangeInvalidatesOldSnapshotAndRejectsOldCompletion() {
        val (loading, request) = SaveDestinationMembershipPolicy.beginLoad(
            SaveDestinationMembershipState(),
            "w1",
            1L,
        )
        val loaded = SaveDestinationMembershipPolicy.completeLoad(
            state = loading,
            request = request,
            liveWorkId = "w1",
            liveRevision = 1L,
            result = setOf(10L),
        )

        assertNull(SaveDestinationMembershipPolicy.memberListIdsFor(loaded, "w1", 2L))
        assertFalse(SaveDestinationMembershipPolicy.isActionable(loaded, "w1", 2L))
        assertNull(SaveDestinationMembershipPolicy.listToggleTarget(loaded, "w1", 2L, 10L))

        val (loading2, request2) = SaveDestinationMembershipPolicy.beginLoad(loaded, "w1", 2L)
        assertEquals(SaveDestinationMembershipPolicy.key("w1", 2L), loading2.key)
        assertTrue(loading2.loading)
        assertNull(SaveDestinationMembershipPolicy.memberListIdsFor(loading2, "w1", 2L))

        val stale = SaveDestinationMembershipPolicy.completeLoad(
            state = loaded,
            request = request,
            liveWorkId = "w1",
            liveRevision = 2L,
            result = setOf(99L),
        )
        assertEquals(loaded, stale)

        val complete2 = SaveDestinationMembershipPolicy.completeLoad(
            state = loading2,
            request = request2,
            liveWorkId = "w1",
            liveRevision = 2L,
            result = setOf(20L),
        )
        assertEquals(setOf(20L), SaveDestinationMembershipPolicy.memberListIdsFor(complete2, "w1", 2L))

        val lateOldCompletion = SaveDestinationMembershipPolicy.completeLoad(
            state = complete2,
            request = request,
            liveWorkId = "w1",
            liveRevision = 2L,
            result = setOf(10L),
        )
        assertEquals(complete2, lateOldCompletion)
        assertEquals(setOf(20L), SaveDestinationMembershipPolicy.memberListIdsFor(lateOldCompletion, "w1", 2L))
    }

    @Test
    fun staleErrorIsNotShownForNewRevision() {
        val (loading, request) = SaveDestinationMembershipPolicy.beginLoad(
            SaveDestinationMembershipState(),
            "w1",
            1L,
        )
        val failed = SaveDestinationMembershipPolicy.failLoad(
            state = loading,
            request = request,
            liveWorkId = "w1",
            liveRevision = 1L,
        )
        assertEquals(SaveDestinationMembershipPolicy.MEMBERSHIP_ERROR, SaveDestinationMembershipPolicy.errorFor(failed, "w1", 1L))
        assertNull(SaveDestinationMembershipPolicy.memberListIdsFor(failed, "w1", 1L))
        assertNull(SaveDestinationMembershipPolicy.errorFor(failed, "w1", 2L))

        val staleFailure = SaveDestinationMembershipPolicy.failLoad(
            state = loading,
            request = request,
            liveWorkId = "w1",
            liveRevision = 2L,
        )
        assertEquals(loading, staleFailure)
    }

    @Test
    fun newerGenerationRejectsOlderCompletionAndFailure() {
        val (loading1, request1) = SaveDestinationMembershipPolicy.beginLoad(
            SaveDestinationMembershipState(),
            "w1",
            5L,
        )
        val (loading2, request2) = SaveDestinationMembershipPolicy.beginLoad(loading1, "w1", 5L)
        assertTrue(loading2.generation > loading1.generation)

        assertEquals(
            loading2,
            SaveDestinationMembershipPolicy.completeLoad(
                state = loading2,
                request = request1,
                liveWorkId = "w1",
                liveRevision = 5L,
                result = setOf(1L),
            ),
        )
        assertEquals(
            loading2,
            SaveDestinationMembershipPolicy.failLoad(
                state = loading2,
                request = request1,
                liveWorkId = "w1",
                liveRevision = 5L,
            ),
        )

        val loaded = SaveDestinationMembershipPolicy.completeLoad(
            state = loading2,
            request = request2,
            liveWorkId = "w1",
            liveRevision = 5L,
            result = setOf(2L),
        )
        assertEquals(setOf(2L), SaveDestinationMembershipPolicy.memberListIdsFor(loaded, "w1", 5L))
        assertEquals(
            loaded,
            SaveDestinationMembershipPolicy.failLoad(
                state = loaded,
                request = request1,
                liveWorkId = "w1",
                liveRevision = 5L,
            ),
        )
    }

    @Test
    fun nullReadAndWrongWorkAreDiscarded() {
        val (loading, request) = SaveDestinationMembershipPolicy.beginLoad(
            SaveDestinationMembershipState(),
            "w1",
            3L,
        )

        val afterNull = SaveDestinationMembershipPolicy.completeLoad(
            state = loading,
            request = request,
            liveWorkId = "w1",
            liveRevision = 3L,
            result = null,
        )
        assertEquals(loading, afterNull)
        assertNull(SaveDestinationMembershipPolicy.memberListIdsFor(afterNull, "w1", 3L))
        assertFalse(SaveDestinationMembershipPolicy.isActionable(afterNull, "w1", 3L))

        val afterWrongWork = SaveDestinationMembershipPolicy.completeLoad(
            state = loading,
            request = request,
            liveWorkId = "w2",
            liveRevision = 3L,
            result = setOf(4L),
        )
        assertEquals(loading, afterWrongWork)
    }

    @Test
    fun invalidateClearsSnapshotAndCancelsInFlightRead() {
        val (loading, request) = SaveDestinationMembershipPolicy.beginLoad(
            SaveDestinationMembershipState(),
            "w1",
            4L,
        )
        val loaded = SaveDestinationMembershipPolicy.completeLoad(
            state = loading,
            request = request,
            liveWorkId = "w1",
            liveRevision = 4L,
            result = setOf(7L),
        )

        val invalidated = SaveDestinationMembershipPolicy.invalidate(loaded, "w1", 4L)
        assertTrue(invalidated.loading)
        assertNull(SaveDestinationMembershipPolicy.memberListIdsFor(invalidated, "w1", 4L))
        assertFalse(SaveDestinationMembershipPolicy.isActionable(invalidated, "w1", 4L))
        assertNull(SaveDestinationMembershipPolicy.listToggleTarget(invalidated, "w1", 4L, 7L))
        assertTrue(invalidated.generation > loaded.generation)
        assertEquals(
            invalidated,
            SaveDestinationMembershipPolicy.completeLoad(
                state = invalidated,
                request = request,
                liveWorkId = "w1",
                liveRevision = 4L,
                result = setOf(7L),
            ),
        )

        val (reload, reloadRequest) = SaveDestinationMembershipPolicy.beginLoad(invalidated, "w1", 4L)
        val reloaded = SaveDestinationMembershipPolicy.completeLoad(
            state = reload,
            request = reloadRequest,
            liveWorkId = "w1",
            liveRevision = 4L,
            result = setOf(8L),
        )
        assertEquals(setOf(8L), SaveDestinationMembershipPolicy.memberListIdsFor(reloaded, "w1", 4L))
    }

    @Test
    fun savedTargetIsExplicitOppositeOfCurrentState() {
        assertTrue(SaveDestinationMembershipPolicy.savedTarget(saved = false))
        assertFalse(SaveDestinationMembershipPolicy.savedTarget(saved = true))
    }

    @Test
    fun savedMutationResultClassifiesFeedbackAndRetry() {
        assertNull(SaveDestinationMembershipPolicy.savedFeedback(SaveDestinationMutationResult.Committed, true))
        assertNull(SaveDestinationMembershipPolicy.savedFeedback(SaveDestinationMutationResult.Committed, false))

        val savedRefresh = SaveDestinationMembershipPolicy.savedFeedback(
            SaveDestinationMutationResult.RefreshFailed(),
            target = true,
        )!!
        assertEquals("Saved on this device, but the list couldn't refresh. Retry.", savedRefresh.message)
        assertEquals(SaveDestinationRetry.SavedWorks, savedRefresh.retry)

        val removedRefresh = SaveDestinationMembershipPolicy.savedFeedback(
            SaveDestinationMutationResult.refreshFailed(),
            target = false,
        )!!
        assertEquals(
            "Removed from saved works on this device, but the list couldn't refresh. Retry.",
            removedRefresh.message,
        )
        assertEquals(SaveDestinationRetry.SavedWorks, removedRefresh.retry)

        val failed = SaveDestinationMembershipPolicy.savedFeedback(
            SaveDestinationMutationResult.failed(),
            target = true,
        )!!
        assertEquals("Couldn't update saved works on this device.", failed.message)
        assertNull(failed.retry)

        val detailed = SaveDestinationMembershipPolicy.savedFeedback(
            SaveDestinationMutationResult.RefreshFailed("Read-back failed."),
            target = true,
        )!!
        assertEquals("Read-back failed.", detailed.message)
        assertEquals(SaveDestinationRetry.SavedWorks, detailed.retry)
    }

    @Test
    fun listMutationResultClassifiesFeedbackAndRetry() {
        assertNull(
            SaveDestinationMembershipPolicy.listFeedback(
                SaveDestinationMutationResult.Committed,
                "Reading later",
                SaveDestinationListTarget.Add,
            ),
        )

        val addRefresh = SaveDestinationMembershipPolicy.listFeedback(
            SaveDestinationMutationResult.RefreshFailed(),
            "Reading later",
            SaveDestinationListTarget.Add,
        )!!
        assertEquals("Added to Reading later, but the list couldn't refresh. Retry.", addRefresh.message)
        assertEquals(SaveDestinationRetry.Lists, addRefresh.retry)

        val removeRefresh = SaveDestinationMembershipPolicy.listFeedback(
            SaveDestinationMutationResult.RefreshFailed(),
            "Reading later",
            SaveDestinationListTarget.Remove,
        )!!
        assertEquals("Removed from Reading later, but the list couldn't refresh. Retry.", removeRefresh.message)
        assertEquals(SaveDestinationRetry.Lists, removeRefresh.retry)

        val failed = SaveDestinationMembershipPolicy.listFeedback(
            SaveDestinationMutationResult.Failed(),
            "Reading later",
            SaveDestinationListTarget.Add,
        )!!
        assertEquals("Couldn't update Reading later.", failed.message)
        assertNull(failed.retry)
    }

    @Test
    fun mutationCommitClassificationAndHelpers() {
        assertTrue(SaveDestinationMembershipPolicy.mutationCommitted(SaveDestinationMutationResult.Committed))
        assertTrue(SaveDestinationMembershipPolicy.mutationCommitted(SaveDestinationMutationResult.RefreshFailed()))
        assertFalse(SaveDestinationMembershipPolicy.mutationCommitted(SaveDestinationMutationResult.Failed()))
        assertTrue(SaveDestinationMutationResult.refreshFailed("x") is SaveDestinationMutationResult.RefreshFailed)
        assertTrue(SaveDestinationMutationResult.failed("y") is SaveDestinationMutationResult.Failed)
    }
}
