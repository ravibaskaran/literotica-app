package com.litapp.core

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

internal data class ResponseRecord(
    val bytes: ByteArray,
    val finalUrl: HttpUrl,
    val status: Int,
    val contentType: String?,
    val charset: String?,
    val generation: Long,
)

internal enum class TransportError {
    ChallengeConfirmed, Restricted, NotFoundRemote, Unavailable, Offline, PayloadTooLarge,
}

internal enum class CoreError {
    NotFoundLocal, UnsupportedMarkup, StaleGeneration, StorageFailure, AnchorNotFound,
}

internal enum class ReaderFailure {
    VerificationRequired, Restricted, NotFoundRemote, Unavailable, Offline, PayloadTooLarge,
    NotFoundLocal, UnsupportedMarkup, StaleGeneration, StorageFailure, AnchorNotFound,
}

internal fun TransportError.readerFailure() = when (this) {
    TransportError.ChallengeConfirmed -> ReaderFailure.VerificationRequired
    TransportError.Restricted -> ReaderFailure.Restricted
    TransportError.NotFoundRemote -> ReaderFailure.NotFoundRemote
    TransportError.Unavailable -> ReaderFailure.Unavailable
    TransportError.Offline -> ReaderFailure.Offline
    TransportError.PayloadTooLarge -> ReaderFailure.PayloadTooLarge
}

internal fun CoreError.readerFailure() = when (this) {
    CoreError.NotFoundLocal -> ReaderFailure.NotFoundLocal
    CoreError.UnsupportedMarkup -> ReaderFailure.UnsupportedMarkup
    CoreError.StaleGeneration -> ReaderFailure.StaleGeneration
    CoreError.StorageFailure -> ReaderFailure.StorageFailure
    CoreError.AnchorNotFound -> ReaderFailure.AnchorNotFound
}

internal sealed interface FetchResult {
    data class Body(val record: ResponseRecord) : FetchResult
    data class Failed(val error: TransportError) : FetchResult
    data object Cancelled : FetchResult
}

/** Anonymous, bounded GETs. No app screen starts this transport in the offline build. */
internal class PublicTransport(private val origin: HttpUrl, private val byteLimit: Int) {
    init { require(byteLimit > 0) }

    private val client = OkHttpClient.Builder()
        .cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(false)
        .callTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        // 503 + Retry-After: 0 can trigger OkHttp's own immediate follow-up.
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            if (response.code == 503) response.newBuilder().removeHeader("Retry-After").build()
            else response
        }
        .build()

    fun request(url: HttpUrl, generation: Long, offline: Boolean = false) = RequestRun(url, generation, offline)

    internal inner class RequestRun(
        private val url: HttpUrl,
        private val generation: Long,
        private val offline: Boolean,
    ) {
        private val lock = Any()
        @Volatile private var cancelled = false
        private var activeCall: Call? = null

        fun cancel() = synchronized(lock) {
            cancelled = true
            activeCall?.cancel()
        }

        // Serializes the handoff with cancellation. It cannot interrupt a native call already begun.
        fun <T> handOff(record: ResponseRecord, parse: (ResponseRecord) -> T): T? = synchronized(lock) {
            if (cancelled) null else parse(record)
        }

        fun fetch(): FetchResult {
            if (cancelled) return FetchResult.Cancelled
            if (offline) return FetchResult.Failed(TransportError.Offline)
            var target = url
            repeat(6) {
                if (cancelled) return FetchResult.Cancelled
                if (!sameOrigin(target) || target.username.isNotEmpty() || target.password.isNotEmpty()) {
                    return FetchResult.Failed(TransportError.Restricted)
                }
                val call = client.newCall(Request.Builder().url(target).get().build())
                synchronized(lock) {
                    if (cancelled) return FetchResult.Cancelled
                    activeCall = call
                }
                try {
                    call.execute().use { response ->
                        val status = response.code
                        if (status !in 200..299 && response.header("Cf-Mitigated")
                                ?.trim().equals("challenge", ignoreCase = true)) {
                            return FetchResult.Failed(TransportError.ChallengeConfirmed)
                        }
                        if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                            target = response.header("Location")?.let(target::resolve)
                                ?: return FetchResult.Failed(TransportError.Unavailable)
                            return@use
                        }
                        if (status !in 200..299) return FetchResult.Failed(when (status) {
                            401, 403, 451 -> TransportError.Restricted
                            404 -> TransportError.NotFoundRemote
                            else -> TransportError.Unavailable
                        })
                        val body = response.body ?: return FetchResult.Failed(TransportError.Unavailable)
                        val length = body.contentLength()
                        if (length > byteLimit) return FetchResult.Failed(TransportError.PayloadTooLarge)
                        // OkHttp transparently decompresses gzip. The actual bytes, not the header, set the limit.
                        val stream = body.byteStream()
                        val buffer = ByteArray(minOf(8192, byteLimit))
                        val out = ByteArrayOutputStream(buffer.size)
                        while (true) {
                            if (cancelled) return FetchResult.Cancelled
                            val count = stream.read(buffer, 0, minOf(buffer.size.toLong(),
                                byteLimit.toLong() - out.size() + 1).toInt())
                            if (count == -1) break
                            if (count > byteLimit - out.size()) {
                                return FetchResult.Failed(TransportError.PayloadTooLarge)
                            }
                            out.write(buffer, 0, count)
                        }
                        if (cancelled) return FetchResult.Cancelled
                        if (length >= 0 && length != out.size().toLong()) {
                            return FetchResult.Failed(TransportError.Unavailable)
                        }
                        return FetchResult.Body(ResponseRecord(out.toByteArray(), target, status,
                            response.header("Content-Type"), body.contentType()?.charset()?.name(), generation))
                    }
                } catch (_: IOException) {
                    if (cancelled) return FetchResult.Cancelled
                    return FetchResult.Failed(TransportError.Unavailable)
                } finally {
                    synchronized(lock) { activeCall = null }
                }
            }
            return FetchResult.Failed(TransportError.Unavailable)
        }
    }

    private fun sameOrigin(url: HttpUrl) = url.scheme == origin.scheme &&
        url.host == origin.host && url.port == origin.port
}
