package com.litapp.ui

import com.litapp.core.DownloadPermission
import com.litapp.core.LiveSubmission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewStoriesPaginationPolicyTest {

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
        totalPages: Int = 5,
        total: Int = 50,
    ): NewStoriesLoadOutcome.Success = NewStoriesLoadOutcome.Success(
        items = items,
        page = page,
        totalPages = totalPages,
        total = total,
    )

    private fun failure(
        message: String = "Offline",
        challengeUrl: String? = null,
    ): NewStoriesLoadOutcome.Failure = NewStoriesLoadOutcome.Failure(
        message = message,
        challengeUrl = challengeUrl,
    )

    private fun loadedPage1(totalPages: Int = 5): NewStoriesPaginationState {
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

    @Test
    fun next_failure_keeps_displayed_page_and_content_and_retries_failed_page() {
        val initial = loadedPage1()
        val originalItems = initial.items
        val (pending, request) = NewStoriesPaginationPolicy.beginRequest(initial, 2)

        val failed = NewStoriesPaginationPolicy.completeRequest(
            pending,
            request,
            failure("Could not load page 2."),
        )

        assertEquals(1, failed.page)
        assertEquals(originalItems, failed.items)
        assertFalse(failed.loading)
        assertEquals("Could not load page 2.", failed.error)
        assertEquals(2, NewStoriesPaginationPolicy.retryTargetPage(failed))
        assertEquals(2, failed.failedTargetPage)
    }

    @Test
    fun manual_verification_after_failure_recovers_failed_page() {
        val initial = loadedPage1()
        val (pendingFailure, failedRequest) = NewStoriesPaginationPolicy.beginRequest(initial, 2)
        val failed = NewStoriesPaginationPolicy.completeRequest(
            pendingFailure,
            failedRequest,
            failure("Verify to continue.", "https://literotica.com/verify"),
        )
        val session = NewStoriesPaginationPolicy.beginVerification(failed)

        val target = NewStoriesPaginationPolicy.verificationTargetPage(failed, session)

        assertEquals(2, target)
        val (pendingRecovery, recoveryRequest) = NewStoriesPaginationPolicy.beginRequest(failed, target!!)
        val recovered = NewStoriesPaginationPolicy.completeRequest(
            pendingRecovery,
            recoveryRequest,
            success(page = 2, items = pageItems(2)),
        )
        assertEquals(2, recovered.page)
        assertEquals(pageItems(2), recovered.items)
        assertNull(recovered.error)
        assertNull(recovered.challengeUrl)
        assertNull(recovered.failedTargetPage)
    }

    @Test
    fun jump_failure_keeps_displayed_page_and_retries_requested_page() {
        val initial = loadedPage1(totalPages = 10)
        val originalItems = initial.items
        val (pending, request) = NewStoriesPaginationPolicy.beginRequest(initial, 5)

        val failed = NewStoriesPaginationPolicy.completeRequest(
            pending,
            request,
            failure("Could not load page 5."),
        )

        assertEquals(1, failed.page)
        assertEquals(originalItems, failed.items)
        assertEquals("Could not load page 5.", failed.error)
        assertEquals(5, NewStoriesPaginationPolicy.retryTargetPage(failed))
        assertEquals(5, failed.failedTargetPage)
    }

    @Test
    fun previous_failure_keeps_displayed_page_and_retries_requested_page() {
        val initial = loadedPage1()
        val (pendingPage3, requestPage3) = NewStoriesPaginationPolicy.beginRequest(initial, 3)
        val page3 = NewStoriesPaginationPolicy.completeRequest(
            pendingPage3,
            requestPage3,
            success(page = 3),
        )
        val originalItems = page3.items
        val (pending, request) = NewStoriesPaginationPolicy.beginRequest(page3, 2)

        val failed = NewStoriesPaginationPolicy.completeRequest(
            pending,
            request,
            failure("Could not load page 2."),
        )

        assertEquals(3, failed.page)
        assertEquals(originalItems, failed.items)
        assertEquals(2, NewStoriesPaginationPolicy.retryTargetPage(failed))
        assertEquals(2, failed.failedTargetPage)
    }

    @Test
    fun repeated_failure_keeps_failed_target_and_successful_retry_clears_it() {
        val initial = loadedPage1()
        val (pendingFirst, firstRequest) = NewStoriesPaginationPolicy.beginRequest(initial, 2)
        val firstFailure = NewStoriesPaginationPolicy.completeRequest(
            pendingFirst,
            firstRequest,
            failure("Still offline."),
        )
        assertEquals(2, NewStoriesPaginationPolicy.retryTargetPage(firstFailure))
        assertEquals(2, firstFailure.failedTargetPage)

        val (pendingSecond, secondRequest) = NewStoriesPaginationPolicy.beginRequest(
            firstFailure,
            NewStoriesPaginationPolicy.retryTargetPage(firstFailure),
        )
        assertEquals(firstFailure.generation + 1L, pendingSecond.generation)
        assertEquals(2, secondRequest.page)
        val secondFailure = NewStoriesPaginationPolicy.completeRequest(
            pendingSecond,
            secondRequest,
            failure("Still offline."),
        )
        assertEquals(1, secondFailure.page)
        assertEquals(2, NewStoriesPaginationPolicy.retryTargetPage(secondFailure))
        assertEquals(2, secondFailure.failedTargetPage)
        assertEquals("Still offline.", secondFailure.error)
        assertTrue(secondFailure.generation > firstFailure.generation)

        val (pendingRecovery, recoveryRequest) = NewStoriesPaginationPolicy.beginRequest(
            secondFailure,
            NewStoriesPaginationPolicy.retryTargetPage(secondFailure),
        )
        assertEquals(2, recoveryRequest.page)
        val recovered = NewStoriesPaginationPolicy.completeRequest(
            pendingRecovery,
            recoveryRequest,
            success(page = 2),
        )
        assertEquals(2, recovered.page)
        assertEquals(pageItems(2), recovered.items)
        assertNull(recovered.failedTargetPage)
        assertNull(recovered.error)
    }

    @Test
    fun stale_completion_is_ignored_and_newer_request_applies() {
        val initial = loadedPage1()
        val (pendingA, requestA) = NewStoriesPaginationPolicy.beginRequest(initial, 2)
        val (pendingB, requestB) = NewStoriesPaginationPolicy.beginRequest(pendingA, 3)

        val afterStaleA = NewStoriesPaginationPolicy.completeRequest(
            pendingB,
            requestA,
            success(page = 2),
        )
        assertEquals(pendingB, afterStaleA)
        assertTrue(afterStaleA.loading)

        val afterB = NewStoriesPaginationPolicy.completeRequest(
            afterStaleA,
            requestB,
            success(page = 3),
        )
        assertEquals(3, afterB.page)
        assertEquals(pageItems(3), afterB.items)
        assertFalse(afterB.loading)
    }

    @Test
    fun stale_verification_callback_from_older_generation_is_ignored() {
        val initial = loadedPage1()
        val (pendingFailure, failedRequest) = NewStoriesPaginationPolicy.beginRequest(initial, 2)
        val failed = NewStoriesPaginationPolicy.completeRequest(
            pendingFailure,
            failedRequest,
            failure("Verify to continue.", "https://literotica.com/verify"),
        )
        val session = NewStoriesPaginationPolicy.beginVerification(failed)
        val (pendingNewer, newerRequest) = NewStoriesPaginationPolicy.beginRequest(failed, 3)

        assertNull(NewStoriesPaginationPolicy.verificationTargetPage(pendingNewer, session))

        val newer = NewStoriesPaginationPolicy.completeRequest(
            pendingNewer,
            newerRequest,
            success(page = 3),
        )
        assertEquals(3, newer.page)
        assertNull(NewStoriesPaginationPolicy.verificationTargetPage(newer, session))
    }

    @Test
    fun language_change_reset_clears_state_and_ignores_stale_completion_and_callback() {
        val initial = loadedPage1()
        val (pendingFailure, failedRequest) = NewStoriesPaginationPolicy.beginRequest(initial, 2)
        val failed = NewStoriesPaginationPolicy.completeRequest(
            pendingFailure,
            failedRequest,
            failure("Challenge required.", "https://literotica.com/verify"),
        )
        val session = NewStoriesPaginationPolicy.beginVerification(failed)
        val generationBefore = failed.generation

        val reset = NewStoriesPaginationPolicy.resetForLanguageChange(failed)

        assertEquals(1, reset.page)
        assertTrue(reset.items.isEmpty())
        assertNull(reset.error)
        assertNull(reset.challengeUrl)
        assertNull(reset.failedTargetPage)
        assertFalse(reset.loading)
        assertEquals(generationBefore + 1L, reset.generation)

        val staleCompletion = NewStoriesPaginationPolicy.completeRequest(
            reset,
            failedRequest,
            success(page = 2),
        )
        assertEquals(reset, staleCompletion)
        assertNull(NewStoriesPaginationPolicy.verificationTargetPage(reset, session))
    }

    @Test
    fun empty_result_success_clears_failure_and_requests_scroll_to_top() {
        val initial = loadedPage1()
        val (pendingFailure, failedRequest) = NewStoriesPaginationPolicy.beginRequest(initial, 2)
        val failed = NewStoriesPaginationPolicy.completeRequest(
            pendingFailure,
            failedRequest,
            failure("Offline."),
        )
        val (pendingRecovery, recoveryRequest) = NewStoriesPaginationPolicy.beginRequest(failed, 2)
        val recovered = NewStoriesPaginationPolicy.completeRequest(
            pendingRecovery,
            recoveryRequest,
            success(page = 2, items = emptyList(), totalPages = 5, total = 50),
        )

        assertNull(recovered.error)
        assertNull(recovered.challengeUrl)
        assertNull(recovered.failedTargetPage)
        assertEquals(2, recovered.page)
        assertTrue(recovered.items.isEmpty())
        assertFalse(recovered.loading)
        assertEquals(failed.scrollToTopRequest + 1L, recovered.scrollToTopRequest)
    }

    @Test
    fun failure_and_success_increment_scroll_to_top_request() {
        val initial = loadedPage1()
        val scrollBeforeFailure = initial.scrollToTopRequest
        val (pendingFailure, failedRequest) = NewStoriesPaginationPolicy.beginRequest(initial, 2)
        val failed = NewStoriesPaginationPolicy.completeRequest(
            pendingFailure,
            failedRequest,
            failure("Offline."),
        )
        assertEquals(scrollBeforeFailure + 1L, failed.scrollToTopRequest)

        val (pendingRecovery, recoveryRequest) = NewStoriesPaginationPolicy.beginRequest(failed, 2)
        val recovered = NewStoriesPaginationPolicy.completeRequest(
            pendingRecovery,
            recoveryRequest,
            success(page = 2),
        )
        assertEquals(failed.scrollToTopRequest + 1L, recovered.scrollToTopRequest)
    }

    @Test
    fun cancellation_clears_loading_and_preserves_displayed_page_and_content() {
        val initial = loadedPage1()
        val (pending, request) = NewStoriesPaginationPolicy.beginRequest(initial, 2)
        assertTrue(pending.loading)

        val cancelled = NewStoriesPaginationPolicy.cancelRequest(pending, request)

        assertFalse(cancelled.loading)
        assertEquals(1, cancelled.page)
        assertEquals(initial.items, cancelled.items)
        assertEquals(initial.totalPages, cancelled.totalPages)
        assertEquals(initial.total, cancelled.total)
        assertNull(cancelled.error)
        assertNull(cancelled.challengeUrl)
        assertNull(cancelled.failedTargetPage)
        assertEquals(1, NewStoriesPaginationPolicy.retryTargetPage(cancelled))
        assertEquals(initial.generation + 1L, cancelled.generation)

        val (retryPending, retryRequest) = NewStoriesPaginationPolicy.beginRequest(cancelled, 2)
        assertTrue(retryPending.loading)
        assertEquals(cancelled.generation + 1L, retryPending.generation)
        assertEquals(2, retryRequest.page)
        val recovered = NewStoriesPaginationPolicy.completeRequest(
            retryPending,
            retryRequest,
            success(page = 2),
        )
        assertEquals(2, recovered.page)
        assertEquals(pageItems(2), recovered.items)
    }

    @Test
    fun stale_cancellation_does_not_clear_newer_request_loading() {
        val initial = loadedPage1()
        val (pendingA, requestA) = NewStoriesPaginationPolicy.beginRequest(initial, 2)
        val (pendingB, _) = NewStoriesPaginationPolicy.beginRequest(pendingA, 3)

        val afterStaleCancel = NewStoriesPaginationPolicy.cancelRequest(pendingB, requestA)

        assertEquals(pendingB, afterStaleCancel)
        assertTrue(afterStaleCancel.loading)
    }

    @Test
    fun new_request_supersedes_previous_failure_while_preserving_displayed_content() {
        val initial = loadedPage1()
        val (pendingFailure, failedRequest) = NewStoriesPaginationPolicy.beginRequest(initial, 2)
        val failed = NewStoriesPaginationPolicy.completeRequest(
            pendingFailure,
            failedRequest,
            failure("Offline."),
        )
        assertEquals(2, failed.failedTargetPage)
        assertEquals("Offline.", failed.error)

        val (pending, request) = NewStoriesPaginationPolicy.beginRequest(failed, 2)

        assertTrue(pending.loading)
        assertNull(pending.error)
        assertNull(pending.challengeUrl)
        assertNull(pending.failedTargetPage)
        assertEquals(1, pending.page)
        assertEquals(initial.items, pending.items)
        assertEquals(initial.totalPages, pending.totalPages)
        assertEquals(initial.total, pending.total)
        assertEquals(failed.generation + 1L, pending.generation)
        assertEquals(2, request.page)
    }

    @Test
    fun unexpected_fetch_failure_preserves_content_and_records_failed_target() {
        val initial = loadedPage1()
        val (pending, request) = NewStoriesPaginationPolicy.beginRequest(initial, 2)

        val failed = NewStoriesPaginationPolicy.completeRequest(
            pending,
            request,
            failure("Could not read new stories."),
        )

        assertFalse(failed.loading)
        assertEquals("Could not read new stories.", failed.error)
        assertEquals(1, failed.page)
        assertEquals(initial.items, failed.items)
        assertEquals(2, failed.failedTargetPage)
        assertEquals(2, NewStoriesPaginationPolicy.retryTargetPage(failed))
    }
}
