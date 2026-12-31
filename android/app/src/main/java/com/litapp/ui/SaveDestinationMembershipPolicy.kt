package com.litapp.ui

sealed interface SaveDestinationMutationResult {
    data object Committed : SaveDestinationMutationResult
    data class RefreshFailed(val message: String = "") : SaveDestinationMutationResult
    data class Failed(val message: String = "") : SaveDestinationMutationResult

    companion object {
        fun refreshFailed(message: String = ""): SaveDestinationMutationResult = RefreshFailed(message)
        fun failed(message: String = ""): SaveDestinationMutationResult = Failed(message)
    }
}

internal enum class SaveDestinationRetry {
    SavedWorks,
    Lists,
}

internal data class SaveDestinationFeedback(
    val message: String,
    val retry: SaveDestinationRetry? = null,
)

internal enum class SaveDestinationListTarget {
    Add,
    Remove,
}

internal data class SaveDestinationMembershipKey(
    val workId: String,
    val revision: Long,
)

internal data class SaveDestinationMembershipRequest(
    val key: SaveDestinationMembershipKey,
    val generation: Long,
)

internal data class SaveDestinationMembershipState(
    val key: SaveDestinationMembershipKey? = null,
    val generation: Long = 0L,
    val loading: Boolean = true,
    val memberListIds: Set<Long>? = null,
    val error: String? = null,
)

internal object SaveDestinationMembershipPolicy {
    const val MEMBERSHIP_ERROR = "Couldn't check this work's device lists."
    const val SAVED_FAILED = "Couldn't update saved works on this device."

    fun savedTarget(saved: Boolean): Boolean = !saved

    fun savedRefreshFailedMessage(target: Boolean): String =
        if (target) {
            "Saved on this device, but the list couldn't refresh. Retry."
        } else {
            "Removed from saved works on this device, but the list couldn't refresh. Retry."
        }

    fun listFailedMessage(listName: String): String = "Couldn't update $listName."

    fun listRefreshFailedMessage(
        listName: String,
        target: SaveDestinationListTarget,
    ): String = when (target) {
        SaveDestinationListTarget.Add -> "Added to $listName, but the list couldn't refresh. Retry."
        SaveDestinationListTarget.Remove -> "Removed from $listName, but the list couldn't refresh. Retry."
    }

    fun key(workId: String, revision: Long): SaveDestinationMembershipKey =
        SaveDestinationMembershipKey(workId, revision)

    /**
     * Starts a keyed membership read. Every call gets a new generation, so any
     * older in-flight read or read-back is rejected even at the same revision.
     */
    fun beginLoad(
        state: SaveDestinationMembershipState,
        workId: String,
        revision: Long,
    ): Pair<SaveDestinationMembershipState, SaveDestinationMembershipRequest> {
        val nextKey = key(workId, revision)
        val generation = state.generation + 1L
        val next = SaveDestinationMembershipState(
            key = nextKey,
            generation = generation,
            loading = true,
            memberListIds = null,
            error = null,
        )
        return next to SaveDestinationMembershipRequest(nextKey, generation)
    }

    fun isCurrent(
        state: SaveDestinationMembershipState,
        request: SaveDestinationMembershipRequest,
        liveWorkId: String?,
        liveRevision: Long,
    ): Boolean =
        liveWorkId == request.key.workId &&
            liveRevision == request.key.revision &&
            state.key == request.key &&
            state.generation == request.generation

    /** Discards stale responses (old key or generation) and null (revision moved during read). */
    fun completeLoad(
        state: SaveDestinationMembershipState,
        request: SaveDestinationMembershipRequest,
        liveWorkId: String?,
        liveRevision: Long,
        result: Set<Long>?,
    ): SaveDestinationMembershipState {
        if (!isCurrent(state, request, liveWorkId, liveRevision) || result == null) return state
        return state.copy(
            loading = false,
            memberListIds = result,
            error = null,
        )
    }

    fun failLoad(
        state: SaveDestinationMembershipState,
        request: SaveDestinationMembershipRequest,
        liveWorkId: String?,
        liveRevision: Long,
        message: String = MEMBERSHIP_ERROR,
    ): SaveDestinationMembershipState {
        if (!isCurrent(state, request, liveWorkId, liveRevision)) return state
        return state.copy(
            loading = false,
            memberListIds = null,
            error = message,
        )
    }

    /** Clears an actionable snapshot and bumps the generation to cancel older same-key reads. */
    fun invalidate(
        state: SaveDestinationMembershipState,
        workId: String,
        revision: Long,
    ): SaveDestinationMembershipState = SaveDestinationMembershipState(
        key = key(workId, revision),
        generation = state.generation + 1L,
        loading = true,
        memberListIds = null,
        error = null,
    )

    fun memberListIdsFor(
        state: SaveDestinationMembershipState,
        workId: String,
        revision: Long,
    ): Set<Long>? {
        if (state.key != key(workId, revision)) return null
        if (state.loading || state.error != null) return null
        return state.memberListIds
    }

    fun errorFor(
        state: SaveDestinationMembershipState,
        workId: String,
        revision: Long,
    ): String? {
        if (state.key != key(workId, revision)) return null
        return state.error
    }

    fun isActionable(
        state: SaveDestinationMembershipState,
        workId: String,
        revision: Long,
    ): Boolean = memberListIdsFor(state, workId, revision) != null

    fun listToggleTarget(
        state: SaveDestinationMembershipState,
        workId: String,
        revision: Long,
        listId: Long,
    ): SaveDestinationListTarget? {
        val ids = memberListIdsFor(state, workId, revision) ?: return null
        return if (listId in ids) SaveDestinationListTarget.Remove else SaveDestinationListTarget.Add
    }

    fun mutationCommitted(result: SaveDestinationMutationResult): Boolean =
        result !is SaveDestinationMutationResult.Failed

    fun savedFeedback(
        result: SaveDestinationMutationResult,
        target: Boolean,
    ): SaveDestinationFeedback? = when (result) {
        SaveDestinationMutationResult.Committed -> null
        is SaveDestinationMutationResult.RefreshFailed -> SaveDestinationFeedback(
            message = result.message.ifBlank { savedRefreshFailedMessage(target) },
            retry = SaveDestinationRetry.SavedWorks,
        )
        is SaveDestinationMutationResult.Failed -> SaveDestinationFeedback(
            message = result.message.ifBlank { SAVED_FAILED },
            retry = null,
        )
    }

    fun listFeedback(
        result: SaveDestinationMutationResult,
        listName: String,
        target: SaveDestinationListTarget,
    ): SaveDestinationFeedback? = when (result) {
        SaveDestinationMutationResult.Committed -> null
        is SaveDestinationMutationResult.RefreshFailed -> SaveDestinationFeedback(
            message = result.message.ifBlank { listRefreshFailedMessage(listName, target) },
            retry = SaveDestinationRetry.Lists,
        )
        is SaveDestinationMutationResult.Failed -> SaveDestinationFeedback(
            message = result.message.ifBlank { listFailedMessage(listName) },
            retry = null,
        )
    }
}
