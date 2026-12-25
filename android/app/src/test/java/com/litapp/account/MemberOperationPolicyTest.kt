package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberOperationPolicyTest {

    @Test
    fun noOperationIsCurrentBeforeBegin() {
        val operation = LatestOperation()
        assertEquals(0L, operation.current)
        assertFalse(operation.isCurrent(0L))
        assertFalse(operation.finish(0L))
    }

    @Test
    fun oldCompletionAfterNewOperationIsIgnored() {
        val operation = LatestOperation()
        val old = operation.begin()
        val newer = operation.begin()

        assertFalse(operation.isCurrent(old))
        assertTrue(operation.isCurrent(newer))
        assertEquals(newer, operation.current)
        assertFalse(operation.finish(old))
        assertTrue(operation.isCurrent(newer))
        assertFalse(shouldPublishSectionResult(7L, 7L, operation.isCurrent(old)))
        assertTrue(shouldPublishSectionResult(7L, 7L, operation.isCurrent(newer)))
    }

    @Test
    fun twoSearchesSameAccountLatestWins() {
        val search = LatestOperation()
        var busy = false
        val first = search.begin()
        busy = true
        val second = search.begin()
        busy = true

        assertFalse(shouldPublishSectionResult(9L, 9L, search.isCurrent(first)))
        assertTrue(shouldPublishSectionResult(9L, 9L, search.isCurrent(second)))
        assertFalse(shouldClearBusy(search.finish(first), generationCurrent = true))
        assertTrue(busy)
        assertTrue(shouldClearBusy(search.finish(second), generationCurrent = true))
        busy = false
        assertFalse(busy)
    }

    @Test
    fun archiveSwitchRejectsOldResultAndClearsRows() {
        val currentContext = MemberActivityRequestContext(
            archived = false,
            cursor = null,
            loadMore = false,
        )
        val archivedContext = MemberActivityRequestContext(
            archived = true,
            cursor = null,
            loadMore = false,
        )
        assertTrue(archivedContext.changedFrom(currentContext))

        val operation = LatestOperation()
        val oldCurrent = operation.begin()
        val newArchived = operation.begin()
        assertFalse(shouldPublishSectionResult(3L, 3L, operation.isCurrent(oldCurrent)))
        assertTrue(shouldPublishSectionResult(3L, 3L, operation.isCurrent(newArchived)))
    }

    @Test
    fun listIdQueryAndRequestedPageChangesClearRowsScrollAndPage() {
        val first = MemberListRequestContext(listId = 10, query = "space", page = 2)
        assertFalse(first.copy().changedFrom(first))
        assertTrue(first.copy(listId = 11).changedFrom(first))
        assertTrue(first.copy(query = "romance").changedFrom(first))
        assertTrue(first.copy(page = 3).changedFrom(first))
        assertTrue(first.changedFrom(null))
    }

    @Test
    fun collectionDraftKeepsUnsubmittedTextUntilContextChangesOrQueryApplies() {
        assertEquals("draft", nextMemberListQueryDraft("draft", "draft", queryChanged = false))
        assertEquals("typed", nextMemberListQueryDraft("typed", "old", queryChanged = false))
        assertEquals("server", nextMemberListQueryDraft("typed", "server", queryChanged = true))
        assertEquals("", nextMemberListQueryDraft("typed", "", queryChanged = true))
    }

    @Test
    fun cancellationInvalidatesOperationAndDoesNotReuseToken() {
        val operation = LatestOperation()
        val cancelled = operation.begin()
        operation.cancel()

        assertEquals(0L, operation.current)
        assertFalse(operation.isCurrent(cancelled))
        assertFalse(operation.finish(cancelled))

        val next = operation.begin()
        assertTrue(operation.isCurrent(next))
        assertFalse(operation.isCurrent(cancelled))
        assertTrue(next > cancelled)
    }

    @Test
    fun exceptionFinallyFromOldOperationDoesNotClearNewerBusyFlag() {
        val operation = LatestOperation()
        var busy = false
        val old = operation.begin()
        busy = true
        val newer = operation.begin()
        busy = true

        try {
            throw IllegalStateException("old request failed")
        } catch (error: IllegalStateException) {
            assertEquals("old request failed", error.message)
        } finally {
            if (shouldClearBusy(operation.finish(old), generationCurrent = true)) busy = false
        }
        assertTrue(busy)
        assertTrue(operation.isCurrent(newer))

        try {
            // Newer operation completes normally.
        } finally {
            if (shouldClearBusy(operation.finish(newer), generationCurrent = true)) busy = false
        }
        assertFalse(busy)
    }

    @Test
    fun sameContextRetryPreservesRowsAndSupersedesFailedOperation() {
        val activity = MemberActivityRequestContext(
            archived = false,
            cursor = "cursor-1",
            loadMore = true,
        )
        assertFalse(activity.copy().changedFrom(activity))

        val list = MemberListRequestContext(listId = 4, query = "", page = 1)
        assertFalse(list.copy().changedFrom(list))

        val operation = LatestOperation()
        val failed = operation.begin()
        val retry = operation.begin()
        assertFalse(operation.isCurrent(failed))
        assertTrue(operation.isCurrent(retry))
    }

    @Test
    fun staleGenerationIsRejectedEvenWhenOperationIsCurrent() {
        assertTrue(shouldPublishSectionResult(7L, 7L, operationCurrent = true))
        assertFalse(shouldPublishSectionResult(6L, 7L, operationCurrent = true))
        assertFalse(shouldPublishSectionResult(7L, 7L, operationCurrent = false))
        assertTrue(shouldClearBusy(operationCurrent = true, generationCurrent = true))
        assertFalse(shouldClearBusy(operationCurrent = true, generationCurrent = false))
        assertFalse(shouldClearBusy(operationCurrent = false, generationCurrent = true))
    }

    @Test
    fun loadMoreSameArchivePreservesRowsWhileArchiveSwitchClearsThem() {
        val initial = MemberActivityRequestContext(archived = false, cursor = null, loadMore = false)
        val loadMore = MemberActivityRequestContext(archived = false, cursor = "cursor-1", loadMore = true)
        val nextLoadMore = MemberActivityRequestContext(archived = false, cursor = "cursor-2", loadMore = true)
        val archivedLoadMore = MemberActivityRequestContext(archived = true, cursor = "cursor-2", loadMore = true)

        assertFalse(loadMore.changedFrom(initial))
        assertFalse(nextLoadMore.changedFrom(loadMore))
        assertFalse(loadMore.copy().changedFrom(loadMore))
        assertTrue(archivedLoadMore.changedFrom(nextLoadMore))
    }

    @Test
    fun finishReleasesBusyOwnershipOnlyOnce() {
        val operation = LatestOperation()
        val token = operation.begin()

        assertTrue(operation.finish(token))
        assertFalse(operation.isCurrent(token))
        assertEquals(0L, operation.current)
        assertFalse(operation.finish(token))
        assertFalse(shouldClearBusy(operation.isCurrent(token), generationCurrent = true))
    }

    @Test
    fun ac01ListIntentIsBoundToOriginalGenerationBeforeSuspension() {
        assertTrue(memberListIntentStillOwned(4L, 4L))
        assertFalse(memberListIntentStillOwned(4L, 5L))
        val activeStatuses = listOf(
            MemberSessionStatus.Verified,
            MemberSessionStatus.ChallengeRequired,
            MemberSessionStatus.Unavailable,
        )
        activeStatuses.forEach { status ->
            assertTrue(
                "same session $status may show explicit restricted state",
                memberListMayRenderRestrictedState(4L, 4L, sessionPresent = true, status = status),
            )
        }
        assertFalse(memberListMayRenderRestrictedState(4L, 5L, sessionPresent = true, status = MemberSessionStatus.Verified))
        assertFalse(memberListMayRenderRestrictedState(4L, 4L, sessionPresent = false, status = MemberSessionStatus.Verified))
        listOf(
            MemberSessionStatus.SignedOut,
            MemberSessionStatus.ExpiredOrRevoked,
            MemberSessionStatus.IdentityLocked,
            MemberSessionStatus.Restoring,
        ).forEach { status ->
            assertFalse(
                "expired/signed-out $status must not revive private list state",
                memberListMayRenderRestrictedState(4L, 4L, sessionPresent = true, status = status),
            )
        }
    }
}
