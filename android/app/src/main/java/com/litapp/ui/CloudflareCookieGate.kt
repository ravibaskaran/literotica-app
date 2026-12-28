package com.litapp.ui

internal data class CloudflareClearance(
    val userAgent: String,
    val cookies: Map<String, String>,
)

internal sealed interface CloudflareCookieStep {
    data class ClearCookies(val token: Long) : CloudflareCookieStep
    data object LoadPage : CloudflareCookieStep
    data class Verified(val clearance: CloudflareClearance) : CloudflareCookieStep
    data object Cancelled : CloudflareCookieStep
}

/**
 * Orders WebView cookie clears around page load, verification handoff and cancel.
 * CookieManager.removeAllCookies is asynchronous, so no page load or clearance
 * callback runs until a matching completion callback is delivered. Callbacks from
 * stale sessions or superseded clears are ignored. Pure; the caller owns CookieManager.
 */
internal class CloudflareCookieGate {
    enum class State { Idle, Starting, Ready, Verifying, Cancelling, Completed, Disposed }

    var state: State = State.Idle
        private set

    private var nextToken = 0L
    private var activeToken = 0L
    private var pendingClearance: CloudflareClearance? = null

    fun start(): CloudflareCookieStep.ClearCookies? {
        if (state != State.Idle) return null
        state = State.Starting
        return nextClear()
    }

    fun canVerify(): Boolean = state == State.Ready

    fun canCancel(): Boolean = state == State.Starting || state == State.Ready

    fun requestVerify(
        userAgent: String,
        cookies: Map<String, String>,
    ): CloudflareCookieStep.ClearCookies? {
        if (!canVerify()) return null
        pendingClearance = CloudflareClearance(userAgent, cookies.toMap())
        state = State.Verifying
        return nextClear()
    }

    fun requestCancel(): CloudflareCookieStep.ClearCookies? {
        if (!canCancel()) return null
        if (state == State.Starting) {
            // Reuse the initial clear already in flight; completion cancels instead of loading.
            state = State.Cancelling
            return null
        }
        state = State.Cancelling
        return nextClear()
    }

    fun onClearComplete(token: Long): List<CloudflareCookieStep> {
        if (state == State.Disposed || token != activeToken) return emptyList()
        return when (state) {
            State.Starting -> {
                state = State.Ready
                listOf(CloudflareCookieStep.LoadPage)
            }
            State.Verifying -> {
                val clearance = pendingClearance ?: return emptyList()
                pendingClearance = null
                state = State.Completed
                listOf(CloudflareCookieStep.Verified(clearance))
            }
            State.Cancelling -> {
                pendingClearance = null
                state = State.Completed
                listOf(CloudflareCookieStep.Cancelled)
            }
            else -> emptyList()
        }
    }

    fun onDispose(): CloudflareCookieStep.ClearCookies? {
        if (state == State.Disposed) return null
        pendingClearance = null
        state = State.Disposed
        return nextClear()
    }

    private fun nextClear(): CloudflareCookieStep.ClearCookies {
        activeToken = ++nextToken
        return CloudflareCookieStep.ClearCookies(activeToken)
    }
}
