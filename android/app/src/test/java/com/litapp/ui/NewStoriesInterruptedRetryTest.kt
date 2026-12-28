package com.litapp.ui

import com.litapp.core.DownloadPermission
import com.litapp.core.LiveSubmission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewStoriesInterruptedRetryTest {

    private fun submission(id: Int): LiveSubmission = LiveSubmission(
        id = id,
        title = "Story $id",
        slug = "story-$id",
        description = "",
        authorName = "Fictional Author",
        authorId = 1,
        categoryId = 26,
        categoryName = "Fiction",
        wordsCount = 1000,
        rateAll = 0.0,
        downloadPermission = DownloadPermission.Denied,
        isHot = false,
        isNew = true,
        writersPick = false,
        contestWinner = false,
        tags = emptyList(),
        series = null,
        type = "story",
    )

    private fun pageItems(page: Int, count: Int = 2): List<LiveSubmission> =
        (1..count).map { index -> submission(page * 100 + index) }

    private fun success(
        page: Int,
        items: List<LiveSubmission> = pageItems(page),
        totalPages: Int = 10,
        total: Int = 100,
    ): NewStoriesLoadOutcome.Success = NewStoriesLoadOutcome.Success(
        items = items,
        page = page,
        totalPages = totalPages,
        total = total,
    )

    private fun failure(
        message: String = "Offline.",
        challengeUrl: String? = null,
    ): NewStoriesLoadOutcome.Failure = NewStoriesLoadOutcome.Failure(
        message = message,
        challengeUrl = challengeUrl,
    )

    private fun loadedPage1(totalPages: Int = 10): NewStoriesPaginationState {
        val (pending, request) = NewStoriesPaginationPolicy.beginRequest(
            NewStoriesPaginationPolicy.initialState(),
            requestedPage = 1,
        )
        return NewStoriesPaginationPolicy.completeRequest(
            pending,
            request,
            success(page = 1, totalPages = totalPages),
        )
    }

    private fun failedJumpTo(
        page: Int,
        message: String = "Could not load page $page.",
        challengeUrl: String? = null,
    ): NewStoriesPaginationState {
        val initial = loadedPage1(totalPages = 10)
        val (pending, request) = NewStoriesPaginationPolicy.beginRequest(initial, page)
        return NewStoriesPaginationPolicy.completeRequest(
            pending,
            request,
            failure(message, challengeUrl),
        )
    }

    @Test
    fun cancelled_retry_preserves_failed_target_and_usable_retry_without_stale_challenge() {
        val initial = loadedPage1(totalPages = 10)
        val displayedItems = initial.items
        val (pendingFailure, failureRequest) = NewStoriesPaginationPolicy.beginRequest(initial, 5)
        val failed = NewStoriesPaginationPolicy.completeRequest(
            pendingFailure,
            failureRequest,
            failure("Verify to continue.", "https://literotica.com/verify"),
        )
        val session = NewStoriesPaginationPolicy.beginVerification(failed)
        assertEquals(5, NewStoriesPaginationPolicy.retryTargetPage(failed))

        val (pendingRetry, retryRequest) = NewStoriesPaginationPolicy.beginRequest(
            failed,
            NewStoriesPaginationPolicy.retryTargetPage(failed),
        )
        assertEquals(5, retryRequest.page)
        assertTrue(pendingRetry.loading)
        assertNull(pendingRetry.error)
        assertNull(pendingRetry.challengeUrl)
        assertNull(pendingRetry.failedTargetPage)

        val cancelled = NewStoriesPaginationPolicy.cancelRequest(pendingRetry, retryRequest)

        assertFalse(cancelled.loading)
        assertEquals(1, cancelled.page)
        assertEquals(displayedItems, cancelled.items)
        assertEquals(initial.totalPages, cancelled.totalPages)
        assertEquals(initial.total, cancelled.total)
        assertEquals(failed.scrollToTopRequest, cancelled.scrollToTopRequest)
        assertNull(cancelled.challengeUrl)
        assertNotNull(cancelled.error)
        assertNotEquals("Verify to continue.", cancelled.error)
        assertEquals(5, cancelled.failedTargetPage)
        assertEquals(5, NewStoriesPaginationPolicy.retryTargetPage(cancelled))
        assertNull(NewStoriesPaginationPolicy.verificationTargetPage(cancelled, session))

        val afterStaleFailureCompletion = NewStoriesPaginationPolicy.completeRequest(
            cancelled,
            failureRequest,
            success(page = 5),
        )
        assertEquals(cancelled, afterStaleFailureCompletion)

        val (recoveredPending, recoveredRequest) = NewStoriesPaginationPolicy.beginRequest(
            cancelled,
            NewStoriesPaginationPolicy.retryTargetPage(cancelled),
        )
        assertEquals(5, recoveredRequest.page)
        val recovered = NewStoriesPaginationPolicy.completeRequest(
            recoveredPending,
            recoveredRequest,
            success(page = 5),
        )
        assertEquals(5, recovered.page)
        assertEquals(pageItems(5), recovered.items)
        assertFalse(recovered.loading)
        assertNull(recovered.error)
        assertNull(recovered.challengeUrl)
        assertNull(recovered.failedTargetPage)
    }

    @Test
    fun first_cancellation_from_clean_page_keeps_no_failed_target_or_error() {
        val initial = loadedPage1()
        val (pending, request) = NewStoriesPaginationPolicy.beginRequest(initial, 4)
        assertTrue(pending.loading)

        val cancelled = NewStoriesPaginationPolicy.cancelRequest(pending, request)

        assertFalse(cancelled.loading)
        assertEquals(1, cancelled.page)
        assertEquals(initial.items, cancelled.items)
        assertNull(cancelled.error)
        assertNull(cancelled.challengeUrl)
        assertNull(cancelled.failedTargetPage)
        assertEquals(1, NewStoriesPaginationPolicy.retryTargetPage(cancelled))
        assertEquals(initial.generation + 1L, cancelled.generation)
    }

    @Test
    fun stale_cancellation_and_completion_of_cancelled_retry_do_not_disturb_newer_request() {
        val failed = failedJumpTo(page = 5)
        val (pendingRetry, retryRequest) = NewStoriesPaginationPolicy.beginRequest(
            failed,
            NewStoriesPaginationPolicy.retryTargetPage(failed),
        )
        val (pendingNewer, newerRequest) = NewStoriesPaginationPolicy.beginRequest(pendingRetry, 2)
        assertTrue(pendingNewer.loading)
        assertEquals(2, newerRequest.page)

        val afterStaleCancel = NewStoriesPaginationPolicy.cancelRequest(pendingNewer, retryRequest)
        assertEquals(pendingNewer, afterStaleCancel)
        assertTrue(afterStaleCancel.loading)
        assertNull(afterStaleCancel.failedTargetPage)

        val afterStaleRetrySuccess = NewStoriesPaginationPolicy.completeRequest(
            afterStaleCancel,
            retryRequest,
            success(page = 5),
        )
        assertEquals(pendingNewer, afterStaleRetrySuccess)
        assertTrue(afterStaleRetrySuccess.loading)

        val afterStaleRetryFailure = NewStoriesPaginationPolicy.completeRequest(
            afterStaleCancel,
            retryRequest,
            failure("Offline."),
        )
        assertEquals(pendingNewer, afterStaleRetryFailure)
        assertTrue(afterStaleRetryFailure.loading)

        val newer = NewStoriesPaginationPolicy.completeRequest(
            pendingNewer,
            newerRequest,
            success(page = 2),
        )
        assertEquals(2, newer.page)
        assertEquals(pageItems(2), newer.items)
        assertFalse(newer.loading)
        assertNull(newer.error)
        assertNull(newer.challengeUrl)
        assertNull(newer.failedTargetPage)
    }

    @Test
    fun language_reset_during_pending_retry_clears_target_and_ignores_stale_callbacks_and_cancel() {
        val failed = failedJumpTo(
            page = 5,
            message = "Verify to continue.",
            challengeUrl = "https://literotica.com/verify",
        )
        val session = NewStoriesPaginationPolicy.beginVerification(failed)
        val (pendingRetry, retryRequest) = NewStoriesPaginationPolicy.beginRequest(
            failed,
            NewStoriesPaginationPolicy.retryTargetPage(failed),
        )

        val reset = NewStoriesPaginationPolicy.resetForLanguageChange(pendingRetry)

        assertTrue(reset.items.isEmpty())
        assertEquals(1, reset.page)
        assertNull(reset.error)
        assertNull(reset.challengeUrl)
        assertNull(reset.failedTargetPage)
        assertFalse(reset.loading)
        assertEquals(1, NewStoriesPaginationPolicy.retryTargetPage(reset))
        assertEquals(pendingRetry.generation + 1L, reset.generation)

        assertEquals(reset, NewStoriesPaginationPolicy.cancelRequest(reset, retryRequest))
        assertEquals(
            reset,
            NewStoriesPaginationPolicy.completeRequest(reset, retryRequest, success(page = 5)),
        )
        assertEquals(
            reset,
            NewStoriesPaginationPolicy.completeRequest(reset, retryRequest, failure("Offline.")),
        )
        assertNull(NewStoriesPaginationPolicy.verificationTargetPage(reset, session))
    }

    @Test
    fun newer_request_after_cancelled_retry_wins_and_success_clears_restored_failure() {
        val failed = failedJumpTo(page = 5)
        val (pendingRetry, retryRequest) = NewStoriesPaginationPolicy.beginRequest(
            failed,
            NewStoriesPaginationPolicy.retryTargetPage(failed),
        )
        val cancelled = NewStoriesPaginationPolicy.cancelRequest(pendingRetry, retryRequest)
        assertEquals(5, NewStoriesPaginationPolicy.retryTargetPage(cancelled))

        val (pendingNewer, newerRequest) = NewStoriesPaginationPolicy.beginRequest(cancelled, 2)
        assertTrue(pendingNewer.loading)
        assertNull(pendingNewer.error)
        assertNull(pendingNewer.challengeUrl)
        assertNull(pendingNewer.failedTargetPage)
        assertEquals(2, newerRequest.page)

        val newer = NewStoriesPaginationPolicy.completeRequest(
            pendingNewer,
            newerRequest,
            success(page = 2),
        )
        assertEquals(2, newer.page)
        assertEquals(pageItems(2), newer.items)
        assertFalse(newer.loading)
        assertNull(newer.error)
        assertNull(newer.challengeUrl)
        assertNull(newer.failedTargetPage)
        assertEquals(2, NewStoriesPaginationPolicy.retryTargetPage(newer))
    }
}
