package com.litapp.ui

import com.litapp.core.LiveSubmission

internal data class NewStoriesPaginationState(
    val items: List<LiveSubmission> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val total: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
    val challengeUrl: String? = null,
    val generation: Long = 0L,
    val failedTargetPage: Int? = null,
    val scrollToTopRequest: Long = 0L,
)

internal data class NewStoriesPaginationRequest(
    val page: Int,
    val generation: Long,
    val previousFailedTargetPage: Int? = null,
)

internal data class NewStoriesVerificationSession(
    val generation: Long,
)

internal sealed interface NewStoriesLoadOutcome {
    data class Success(
        val items: List<LiveSubmission>,
        val page: Int,
        val totalPages: Int,
        val total: Int,
    ) : NewStoriesLoadOutcome

    data class Failure(
        val message: String,
        val challengeUrl: String? = null,
    ) : NewStoriesLoadOutcome
}

internal object NewStoriesPaginationPolicy {
    fun initialState(): NewStoriesPaginationState = NewStoriesPaginationState()

    fun beginRequest(
        state: NewStoriesPaginationState,
        requestedPage: Int,
    ): Pair<NewStoriesPaginationState, NewStoriesPaginationRequest> {
        val safePage = requestedPage.coerceAtLeast(1)
        val generation = state.generation + 1L
        val previousFailedTargetPage = state.failedTargetPage
        return state.copy(
            loading = true,
            error = null,
            challengeUrl = null,
            generation = generation,
            failedTargetPage = null,
        ) to NewStoriesPaginationRequest(
            page = safePage,
            generation = generation,
            previousFailedTargetPage = previousFailedTargetPage,
        )
    }

    fun isCurrent(
        state: NewStoriesPaginationState,
        request: NewStoriesPaginationRequest,
    ): Boolean = request.generation == state.generation

    fun cancelRequest(
        state: NewStoriesPaginationState,
        request: NewStoriesPaginationRequest,
    ): NewStoriesPaginationState {
        if (!isCurrent(state, request)) return state
        val previousFailedTargetPage = request.previousFailedTargetPage
            ?: return state.copy(loading = false)
        return state.copy(
            loading = false,
            error = "Could not read new stories.",
            challengeUrl = null,
            failedTargetPage = previousFailedTargetPage,
        )
    }

    fun completeRequest(
        state: NewStoriesPaginationState,
        request: NewStoriesPaginationRequest,
        outcome: NewStoriesLoadOutcome,
    ): NewStoriesPaginationState {
        if (!isCurrent(state, request)) return state
        return when (outcome) {
            is NewStoriesLoadOutcome.Success -> state.copy(
                items = outcome.items,
                page = outcome.page,
                totalPages = outcome.totalPages,
                total = outcome.total,
                loading = false,
                error = null,
                challengeUrl = null,
                failedTargetPage = null,
                scrollToTopRequest = state.scrollToTopRequest + 1L,
            )
            is NewStoriesLoadOutcome.Failure -> state.copy(
                loading = false,
                error = outcome.message,
                challengeUrl = outcome.challengeUrl,
                failedTargetPage = request.page,
                scrollToTopRequest = state.scrollToTopRequest + 1L,
            )
        }
    }

    fun retryTargetPage(state: NewStoriesPaginationState): Int =
        state.failedTargetPage ?: state.page

    fun beginVerification(state: NewStoriesPaginationState): NewStoriesVerificationSession =
        NewStoriesVerificationSession(generation = state.generation)

    fun verificationTargetPage(
        state: NewStoriesPaginationState,
        session: NewStoriesVerificationSession,
    ): Int? {
        if (session.generation != state.generation) return null
        return state.failedTargetPage ?: state.page
    }

    fun resetForLanguageChange(state: NewStoriesPaginationState): NewStoriesPaginationState =
        state.copy(
            items = emptyList(),
            page = 1,
            totalPages = 1,
            total = 0,
            loading = false,
            error = null,
            challengeUrl = null,
            generation = state.generation + 1L,
            failedTargetPage = null,
        )
}
