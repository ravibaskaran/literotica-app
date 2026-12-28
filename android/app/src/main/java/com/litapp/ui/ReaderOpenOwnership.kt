package com.litapp.ui

/** Identity for one Reader open intent. Only the latest current request may publish state. */
internal data class ReaderOpenRequest(val id: Long)

/**
 * Single-owner token for Reader opens. AppState calls [begin] before mutating open-related
 * state, gates every state/navigation side effect with [isCurrent], and calls [finish] in
 * finally. [finish] clears loading only when the request still owns it, so a stale, cancelled
 * or superseded open can never clear a newer open's liveReaderLoading flag.
 */
internal class ReaderOpenOwnership {
    private var lastId = 0L
    private var current: ReaderOpenRequest? = null
    var loading: Boolean = false
        private set

    fun begin(loading: Boolean): ReaderOpenRequest {
        val request = ReaderOpenRequest(++lastId)
        current = request
        this.loading = loading
        return request
    }

    fun isCurrent(request: ReaderOpenRequest): Boolean = current == request

    /** Updates loading only for the current owner; returns whether the update applied. */
    fun setLoading(request: ReaderOpenRequest, loading: Boolean): Boolean {
        if (current != request) return false
        this.loading = loading
        return true
    }

    /** Finishes only the current request and clears its busy flag; stale finishes are no-ops. */
    fun finish(request: ReaderOpenRequest): Boolean {
        if (current != request) return false
        current = null
        loading = false
        return true
    }

    /** Cancels only the current request; stale cancellation never touches a newer owner. */
    fun cancel(request: ReaderOpenRequest): Boolean = finish(request)

    /** Fences all in-flight opens (Back, language change, external navigation). */
    fun invalidate(): Boolean {
        val hadOwner = current != null
        current = null
        loading = false
        return hadOwner
    }

    val currentRequest: ReaderOpenRequest? get() = current
}
