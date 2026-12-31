package com.litapp.litxdb

import java.io.InterruptedIOException
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.Interceptor
import okhttp3.Response

/** Non-sensitive reason a LitXDB request failed before an HTTP response was available. */
enum class LitxdbTransportFailure { Dns, Connect, Tls, Timeout, Cancelled, UnknownIo }

/** Stable transport error codes. Never derived from exception text, addresses or input. */
internal object LitxdbErrorCode {
    const val DISALLOWED_REQUEST = "disallowed_request"
    const val RESPONSE_TOO_LARGE = "response_too_large"
    const val CANCELLED = "cancelled"
    const val DNS_FAILURE = "dns_failure"
    const val CONNECT_FAILURE = "connect_failure"
    const val TLS_FAILURE = "tls_failure"
    const val TIMEOUT = "timeout"
    const val IO_FAILURE = "io_failure"
}

/**
 * Thrown when a second outbound attempt for one logical request is reached. InterruptedIOException
 * makes OkHttp's RetryAndFollowUpInterceptor stop instead of trying further routes.
 */
internal class LitxdbReplayBlockedException : InterruptedIOException("litxdb_replay_blocked")

/** First-response metadata kept so a refused follow-up can be classified by its real status. */
internal data class LitxdbStoredResponse(
    val status: Int,
    val headers: Map<String, String>,
)

/** Attached to one logical request; permits exactly one outbound HTTP attempt. */
internal class LitxdbReplayGuard {
    private val attempted = AtomicBoolean(false)
    private val cancelRequestedFlag = AtomicBoolean(false)

    @Volatile
    private var lastResponse: LitxdbStoredResponse? = null

    val cancelRequested: Boolean get() = cancelRequestedFlag.get()
    val lastResponseOrNull: LitxdbStoredResponse? get() = lastResponse

    fun beginAttempt() {
        if (!attempted.compareAndSet(false, true)) throw LitxdbReplayBlockedException()
    }

    /** Set by cancelActive before the call is cancelled, to tell caller cancellation from a deadline. */
    fun requestCancel() {
        cancelRequestedFlag.set(true)
    }

    fun recordResponse(response: Response) {
        val headers = LinkedHashMap<String, String>(response.headers.size)
        for (index in 0 until response.headers.size) {
            headers[response.headers.name(index)] = response.headers.value(index)
        }
        lastResponse = LitxdbStoredResponse(response.code, headers)
    }
}

/**
 * Network interceptors run after the connection is established but before CallServerInterceptor
 * writes the request, so a tagged retry or 408/503/421 follow-up is refused without blocking
 * OkHttp's pre-connection route fallback for unreachable addresses.
 */
internal class LitxdbReplayBlockingInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val guard = chain.request().tag(LitxdbReplayGuard::class.java)
        guard?.beginAttempt()
        val response = chain.proceed(chain.request())
        guard?.recordResponse(response)
        return response
    }
}
