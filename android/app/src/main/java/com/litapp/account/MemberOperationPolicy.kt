package com.litapp.account

/**
 * Pure ownership token for one member section operation. [begin] starts a new
 * latest operation, [cancel] invalidates it, and [finish] releases ownership
 * exactly once so an older coroutine's finally block cannot clear newer busy UI.
 */
internal class LatestOperation {
    private var nextToken: Long = 0L

    @Volatile
    var current: Long = 0L
        private set

    @Synchronized
    fun begin(): Long {
        nextToken += 1
        current = nextToken
        return current
    }

    @Synchronized
    fun cancel() {
        nextToken += 1
        current = 0L
    }

    fun isCurrent(token: Long): Boolean = token != 0L && token == current

    @Synchronized
    fun finish(token: Long): Boolean {
        if (!isCurrent(token)) return false
        current = 0L
        return true
    }
}

/** List contents request identity: changing any field requires clearing rows, page and scroll. */
internal data class MemberListRequestContext(
    val listId: Int?,
    val query: String,
    val page: Int,
) {
    fun changedFrom(previous: MemberListRequestContext?): Boolean =
        previous == null ||
            listId != previous.listId ||
            query != previous.query ||
            page != previous.page
}

/**
 * Activity request identity. Only switching Current/Archive clears visible rows;
 * a load-more page or a same-context retry keeps the existing feed in place.
 */
internal data class MemberActivityRequestContext(
    val archived: Boolean,
    val cursor: String? = null,
    val loadMore: Boolean = false,
) {
    fun changedFrom(previous: MemberActivityRequestContext?): Boolean =
        previous == null || archived != previous.archived
}

/** Keep the in-session collection draft unless a new list or applied query replaces it. */
internal fun nextMemberListQueryDraft(
    currentDraft: String,
    requestedQuery: String,
    queryChanged: Boolean,
): String = if (queryChanged) requestedQuery else currentDraft

internal fun shouldPublishSectionResult(
    resultGeneration: Long,
    currentGeneration: Long,
    operationCurrent: Boolean,
): Boolean = !isStaleMemberResult(resultGeneration, currentGeneration) && operationCurrent

internal fun shouldClearBusy(operationCurrent: Boolean, generationCurrent: Boolean): Boolean =
    operationCurrent && generationCurrent

/**
 * AC-01: a list intent is bound to the session generation observed before any suspension.
 * Expiry, logout, account switch or replacement invalidates the whole intent, including
 * selection, draft, flags and results.
 */
internal fun memberListIntentStillOwned(
    boundGeneration: Long,
    currentGeneration: Long,
): Boolean = !isStaleMemberResult(boundGeneration, currentGeneration)

/**
 * AC-01: a missing session may only render an explicit restricted list state while the same
 * session still owns the screen. Expired, signed-out or identity-locked states never revive
 * a selected list, query or draft.
 */
internal fun memberListMayRenderRestrictedState(
    boundGeneration: Long,
    currentGeneration: Long,
    sessionPresent: Boolean,
    status: MemberSessionStatus,
): Boolean = memberListIntentStillOwned(boundGeneration, currentGeneration) &&
    sessionPresent &&
    status !in setOf(
        MemberSessionStatus.SignedOut,
        MemberSessionStatus.ExpiredOrRevoked,
        MemberSessionStatus.IdentityLocked,
        MemberSessionStatus.Restoring,
    )
