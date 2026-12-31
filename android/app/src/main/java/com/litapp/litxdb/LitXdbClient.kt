package com.litapp.litxdb

import com.litapp.core.LITXDB_MAX_PAGE
import com.litapp.core.LITXDB_MAX_QUERY_CHARS
import com.litapp.core.LITXDB_PAGE_SIZE
import com.litapp.core.litxdbQueryForRequest
import com.litapp.core.normalizedLitxdbOptions
import com.litapp.core.validateLitxdbOptions
import com.litapp.data.LitXdbLookupSuggestion
import com.litapp.data.LitXdbSearchItem
import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.LitXdbSearchPage
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.CancellationException
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

const val LITXDB_BASE_URL = "https://litxdb.com"
const val LITXDB_MAX_RESPONSE_BYTES = 512 * 1024
internal const val LITXDB_MAX_RESULTS = 100
internal const val LITXDB_MAX_LOOKUP_RESULTS = 50
internal const val LITXDB_MAX_PREFIX_CHARS = 80
internal const val LITXDB_MAX_LOOKUP_NAME_CHARS = 120
private const val LITXDB_MAX_SLUG_CHARS = 200
private const val LITXDB_MAX_URL_CHARS = 2048
private const val LITXDB_MAX_TITLE_CHARS = 300
private const val LITXDB_MAX_DESCRIPTION_CHARS = 8000
private const val LITXDB_MAX_AUTHOR_CHARS = 120
private const val LITXDB_MAX_CATEGORY_CHARS = 120
private const val LITXDB_MAX_SITE_CHARS = 120
private const val LITXDB_MAX_TAG_CHARS = 120
private const val LITXDB_MAX_TAGS_PER_ITEM = 50
private const val LITXDB_MAX_PUBLISHED_CHARS = 64

private val LITXDB_ALLOWED_PATHS = setOf("/api/search", "/api/categories", "/api/tags", "/api/authors")
private val LITXDB_JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

enum class LitxdbHttpMethod { GET, POST }

data class LitxdbHttpRequest(
    val method: LitxdbHttpMethod,
    val url: String,
    val body: String? = null,
)

data class LitxdbHttpResponse(
    val status: Int,
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
    /** Stable [LitxdbErrorCode] value; never exception text or input data. */
    val error: String? = null,
)

interface LitxdbHttpTransport {
    fun execute(request: LitxdbHttpRequest): LitxdbHttpResponse

    /** Cancels any blocking call owned by this transport without changing allowlist policy. */
    fun cancelActive() {}
}

/** Pure URL allowlist: exact https://litxdb.com origin, exact paths, query only for tag/author prefixes. */
fun isAllowedLitxdbUrl(url: String): Boolean {
    if (url.length > 2048) return false
    val prefix = "$LITXDB_BASE_URL/"
    if (!url.startsWith(prefix)) return false
    val rest = url.removePrefix(LITXDB_BASE_URL)
    if (rest.contains('#') || rest.contains('@')) return false
    val queryIndex = rest.indexOf('?')
    val path = if (queryIndex >= 0) rest.substring(0, queryIndex) else rest
    if (path !in LITXDB_ALLOWED_PATHS) return false
    if (queryIndex < 0) return path == "/api/search" || path == "/api/categories"
    if (path != "/api/tags" && path != "/api/authors") return false
    val query = rest.substring(queryIndex + 1)
    if (!query.startsWith("q=")) return false
    return isEncodedQueryValue(query.removePrefix("q="))
}

private fun isEncodedQueryValue(value: String): Boolean {
    if (value.isEmpty()) return false
    var index = 0
    while (index < value.length) {
        val ch = value[index]
        if (ch == '%') {
            if (index + 2 >= value.length) return false
            if (hexDigit(value[index + 1]) < 0 || hexDigit(value[index + 2]) < 0) return false
            index += 3
        } else if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch in "-._~") {
            index += 1
        } else {
            return false
        }
    }
    return true
}

private fun hexDigit(ch: Char): Int = when (ch) {
    in '0'..'9' -> ch.code - '0'.code
    in 'a'..'f' -> ch.code - 'a'.code + 10
    in 'A'..'F' -> ch.code - 'A'.code + 10
    else -> -1
}

fun isAllowedLitxdbRequest(request: LitxdbHttpRequest): Boolean {
    if (!isAllowedLitxdbUrl(request.url)) return false
    return when (request.method) {
        LitxdbHttpMethod.POST ->
            request.url == "$LITXDB_BASE_URL/api/search" && !request.body.isNullOrBlank()
        LitxdbHttpMethod.GET ->
            request.body == null && (
                request.url == "$LITXDB_BASE_URL/api/categories" ||
                    request.url.startsWith("$LITXDB_BASE_URL/api/tags?q=") ||
                    request.url.startsWith("$LITXDB_BASE_URL/api/authors?q=")
                )
    }
}

sealed interface LitxdbBuildResult {
    data class Built(val request: LitxdbHttpRequest) : LitxdbBuildResult
    data class Invalid(val message: String) : LitxdbBuildResult
}

/** RFC 3986 percent-encoding for the lookup prefix query value. */
internal fun encodeLitxdbQueryComponent(value: String): String {
    val bytes = value.toByteArray(Charsets.UTF_8)
    val out = StringBuilder(bytes.size)
    for (byte in bytes) {
        val code = byte.toInt() and 0xFF
        val ch = code.toChar()
        if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch in "-._~") {
            out.append(ch)
        } else {
            out.append('%')
            out.append("0123456789ABCDEF"[code shr 4])
            out.append("0123456789ABCDEF"[code and 0x0F])
        }
    }
    return out.toString()
}

fun buildLitxdbSearchRequest(
    query: String,
    options: LitXdbSearchOptions,
    page: Int,
    pageSize: Int = LITXDB_PAGE_SIZE,
): LitxdbBuildResult {
    if (query.length > LITXDB_MAX_QUERY_CHARS) {
        return LitxdbBuildResult.Invalid("Search query must be $LITXDB_MAX_QUERY_CHARS characters or fewer.")
    }
    validateLitxdbOptions(options)?.let { return LitxdbBuildResult.Invalid(it) }
    if (page !in 0..LITXDB_MAX_PAGE) {
        return LitxdbBuildResult.Invalid("Page must be between 0 and $LITXDB_MAX_PAGE.")
    }
    if (pageSize !in 1..LITXDB_PAGE_SIZE) {
        return LitxdbBuildResult.Invalid("Page size must be between 1 and $LITXDB_PAGE_SIZE.")
    }
    val normalized = normalizedLitxdbOptions(options)
    val body = LinkedHashMap<String, Any?>()
    body["v"] = 1
    val trimmedQuery = litxdbQueryForRequest(query)
    if (trimmedQuery.isNotEmpty()) body["q"] = trimmedQuery
    val groups = normalized.tagGroups.map { group ->
        linkedMapOf<String, Any?>(
            "tags" to group.tags.sorted(),
            "logic" to group.logic.apiValue,
        )
    }
    body["tags"] = linkedMapOf<String, Any?>(
        "include" to groups,
        "exclude" to normalized.excludedTags.sorted(),
    )
    body["authors"] = linkedMapOf<String, Any?>(
        "include" to emptyList<String>(),
        "exclude" to emptyList<String>(),
    )
    body["categories"] = linkedMapOf<String, Any?>(
        "include" to normalized.categories.sorted(),
        "exclude" to emptyList<String>(),
    )
    normalized.minRating?.let { body["min_rating"] = it }
    val hasWords = normalized.minWords != null || normalized.maxWords != null || normalized.includeSeries
    if (hasWords) {
        val words = LinkedHashMap<String, Any?>()
        normalized.minWords?.let { words["min"] = it }
        normalized.maxWords?.let { words["max"] = it }
        if (normalized.includeSeries) words["series"] = true
        body["words"] = words
    }
    body["sort"] = listOf(normalized.sort.apiValue)
    body["page"] = page
    body["page_size"] = pageSize
    return LitxdbBuildResult.Built(
        LitxdbHttpRequest(
            method = LitxdbHttpMethod.POST,
            url = "$LITXDB_BASE_URL/api/search",
            body = LitXdbJson.encode(body),
        )
    )
}

fun buildLitxdbCategoriesRequest(): LitxdbHttpRequest =
    LitxdbHttpRequest(method = LitxdbHttpMethod.GET, url = "$LITXDB_BASE_URL/api/categories")

fun buildLitxdbTagsRequest(prefix: String): LitxdbBuildResult =
    buildLitxdbLookupRequest("/api/tags", prefix)

fun buildLitxdbAuthorsRequest(prefix: String): LitxdbBuildResult =
    buildLitxdbLookupRequest("/api/authors", prefix)

private fun buildLitxdbLookupRequest(path: String, prefix: String): LitxdbBuildResult {
    if (prefix.length > LITXDB_MAX_PREFIX_CHARS) {
        return LitxdbBuildResult.Invalid("Lookup prefix must be $LITXDB_MAX_PREFIX_CHARS characters or fewer.")
    }
    val trimmed = prefix.trim()
    if (trimmed.isEmpty()) return LitxdbBuildResult.Invalid("Enter a prefix to look up.")
    val url = "$LITXDB_BASE_URL$path?q=${encodeLitxdbQueryComponent(trimmed)}"
    return LitxdbBuildResult.Built(LitxdbHttpRequest(method = LitxdbHttpMethod.GET, url = url))
}

data class LitxdbParsedPage(
    val page: LitXdbSearchPage,
    val rejectedCount: Int,
)

sealed interface LitxdbClientOutcome {
    data class Success(val parsed: LitxdbParsedPage) : LitxdbClientOutcome
    data class RateLimited(val retryAfterSeconds: Int? = null, val message: String) : LitxdbClientOutcome
    data class Challenge(val message: String) : LitxdbClientOutcome
    data class Unavailable(
        val message: String,
        val retryable: Boolean,
        val failure: LitxdbTransportFailure? = null,
    ) : LitxdbClientOutcome
    data class Schema(val message: String) : LitxdbClientOutcome
    data class Rejected(val message: String) : LitxdbClientOutcome
}

sealed interface LitxdbLookupOutcome {
    data class Success(val suggestions: List<LitXdbLookupSuggestion>) : LitxdbLookupOutcome
    data class RateLimited(val retryAfterSeconds: Int? = null, val message: String) : LitxdbLookupOutcome
    data class Challenge(val message: String) : LitxdbLookupOutcome
    data class Unavailable(
        val message: String,
        val retryable: Boolean,
        val failure: LitxdbTransportFailure? = null,
    ) : LitxdbLookupOutcome
    data class Schema(val message: String) : LitxdbLookupOutcome
    data class Rejected(val message: String) : LitxdbLookupOutcome
}

class LitxdbSearchClient(private val transport: LitxdbHttpTransport) {
    fun cancelActive() {
        transport.cancelActive()
    }

    fun search(
        query: String,
        options: LitXdbSearchOptions,
        page: Int,
        pageSize: Int = LITXDB_PAGE_SIZE,
    ): LitxdbClientOutcome {
        val request = when (val built = buildLitxdbSearchRequest(query, options, page, pageSize)) {
            is LitxdbBuildResult.Built -> built.request
            is LitxdbBuildResult.Invalid -> return LitxdbClientOutcome.Rejected(built.message)
        }
        return when (val result = perform(request)) {
            is BodyResult.Failure -> result.failure.toClientOutcome()
            is BodyResult.Body -> parseSearchBody(result.text, page, pageSize)
        }
    }

    fun lookupCategories(): LitxdbLookupOutcome =
        executeLookup(buildLitxdbCategoriesRequest())

    fun lookupTags(prefix: String): LitxdbLookupOutcome =
        when (val built = buildLitxdbTagsRequest(prefix)) {
            is LitxdbBuildResult.Built -> executeLookup(built.request)
            is LitxdbBuildResult.Invalid -> LitxdbLookupOutcome.Rejected(built.message)
        }

    fun lookupAuthors(prefix: String): LitxdbLookupOutcome =
        when (val built = buildLitxdbAuthorsRequest(prefix)) {
            is LitxdbBuildResult.Built -> executeLookup(built.request)
            is LitxdbBuildResult.Invalid -> LitxdbLookupOutcome.Rejected(built.message)
        }

    private fun executeLookup(request: LitxdbHttpRequest): LitxdbLookupOutcome =
        when (val result = perform(request)) {
            is BodyResult.Failure -> result.failure.toLookupOutcome()
            is BodyResult.Body -> parseLookupBody(result.text)
        }

    private fun perform(request: LitxdbHttpRequest): BodyResult {
        val response = try {
            transport.execute(request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return BodyResult.Failure(unavailable(LitxdbTransportFailure.UnknownIo))
        }
        val error = response.error
        if (error != null) {
            if (error == LitxdbErrorCode.CANCELLED) throw CancellationException("LitXDB request cancelled")
            return BodyResult.Failure(failureForTransportError(error, response.status))
        }
        val headers = response.headers
        if (headerValue(headers, "cf-mitigated")?.trim()?.equals("challenge", ignoreCase = true) == true) {
            return BodyResult.Failure(HttpFailure.Challenge("LitXDB requires a browser check."))
        }
        when (response.status) {
            200 -> Unit
            408 -> return BodyResult.Failure(unavailable(LitxdbTransportFailure.Timeout))
            403 -> return BodyResult.Failure(HttpFailure.Challenge("LitXDB requires a browser check."))
            429 -> return BodyResult.Failure(
                HttpFailure.RateLimited(
                    retryAfterSeconds = parseRetryAfter(headerValue(headers, "retry-after")),
                    message = "LitXDB is rate limiting requests.",
                )
            )
            in 500..599 -> return BodyResult.Failure(
                HttpFailure.Unavailable("LitXDB is temporarily unavailable.", retryable = true)
            )
            in 400..499 -> return BodyResult.Failure(HttpFailure.Rejected("LitXDB rejected the request."))
            0 -> return BodyResult.Failure(unavailable(LitxdbTransportFailure.UnknownIo))
            else -> return BodyResult.Failure(HttpFailure.Rejected("Unexpected LitXDB response status."))
        }
        val declared = headerValue(headers, "content-length")?.trim()?.toLongOrNull()
        if (declared != null && declared > LITXDB_MAX_RESPONSE_BYTES) {
            return BodyResult.Failure(HttpFailure.Unavailable("LitXDB response is too large.", retryable = false))
        }
        val body = response.body ?: ""
        if (body.length > LITXDB_MAX_RESPONSE_BYTES ||
            body.toByteArray(Charsets.UTF_8).size > LITXDB_MAX_RESPONSE_BYTES
        ) {
            return BodyResult.Failure(HttpFailure.Unavailable("LitXDB response is too large.", retryable = false))
        }
        return BodyResult.Body(body)
    }
}

/**
 * Isolated OkHttp transport for https://litxdb.com only. No cookies, credentials or redirects.
 * Connection recovery may try another system address before a request is written; the per-request
 * guard refuses every retry or follow-up after the first outbound request.
 */
class LitxdbOkHttpTransport internal constructor(
    dns: Dns = Dns.SYSTEM,
    socketFactory: SocketFactory? = null,
    sslSocketFactory: SSLSocketFactory? = null,
    trustManager: X509TrustManager? = null,
    connectionRecovery: Boolean = true,
    connectTimeoutMillis: Long = 10_000,
    readTimeoutMillis: Long = 15_000,
    writeTimeoutMillis: Long = 10_000,
    callTimeoutMillis: Long = 20_000,
) : LitxdbHttpTransport {
    constructor() : this(
        Dns.SYSTEM,
        null,
        null,
        null,
        true,
        10_000,
        15_000,
        10_000,
        20_000,
    )

    private val activeLock = Any()
    private val activeCalls = mutableMapOf<Call, LitxdbReplayGuard>()

    override fun cancelActive() {
        val active = synchronized(activeLock) { activeCalls.toList() }
        active.forEach { (call, guard) ->
            guard.requestCancel()
            call.cancel()
        }
    }

    private val client: OkHttpClient = litxdbHttpClient(
        dns = dns,
        socketFactory = socketFactory,
        sslSocketFactory = sslSocketFactory,
        trustManager = trustManager,
        connectionRecovery = connectionRecovery,
        connectTimeoutMillis = connectTimeoutMillis,
        readTimeoutMillis = readTimeoutMillis,
        writeTimeoutMillis = writeTimeoutMillis,
        callTimeoutMillis = callTimeoutMillis,
    )

    override fun execute(request: LitxdbHttpRequest): LitxdbHttpResponse {
        if (!isAllowedLitxdbRequest(request)) {
            return LitxdbHttpResponse(status = 0, error = LitxdbErrorCode.DISALLOWED_REQUEST)
        }
        val guard = LitxdbReplayGuard()
        val builder = Request.Builder()
            .url(request.url)
            .header("Accept", "application/json")
            .tag(LitxdbReplayGuard::class.java, guard)
        when (request.method) {
            LitxdbHttpMethod.GET -> builder.get()
            LitxdbHttpMethod.POST -> builder.post(request.body.orEmpty().toRequestBody(LITXDB_JSON_MEDIA_TYPE))
        }
        val call = client.newCall(builder.build())
        synchronized(activeLock) { activeCalls[call] = guard }
        return try {
            call.execute().use { response ->
                val headers = LinkedHashMap<String, String>()
                for (index in 0 until response.headers.size) {
                    headers[response.headers.name(index)] = response.headers.value(index)
                }
                val responseBody = response.body
                if (responseBody == null) {
                    LitxdbHttpResponse(status = response.code, headers = headers, body = "", error = null)
                } else {
                    val declared = responseBody.contentLength()
                    if (declared > LITXDB_MAX_RESPONSE_BYTES) {
                        LitxdbHttpResponse(
                            status = response.code,
                            headers = headers,
                            body = null,
                            error = LitxdbErrorCode.RESPONSE_TOO_LARGE,
                        )
                    } else {
                        val bytes = responseBody.byteStream().use { readBounded(it, LITXDB_MAX_RESPONSE_BYTES) }
                        if (bytes == null) {
                            LitxdbHttpResponse(
                                status = response.code,
                                headers = headers,
                                body = null,
                                error = LitxdbErrorCode.RESPONSE_TOO_LARGE,
                            )
                        } else {
                            LitxdbHttpResponse(
                                status = response.code,
                                headers = headers,
                                body = String(bytes, Charsets.UTF_8),
                                error = null,
                            )
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: LitxdbReplayBlockedException) {
            if (call.isCanceled()) {
                LitxdbHttpResponse(status = 0, error = litxdbErrorCodeFor(e, call, guard))
            } else {
                val stored = guard.lastResponseOrNull
                if (stored != null) {
                    LitxdbHttpResponse(
                        status = stored.status,
                        headers = stored.headers,
                        body = null,
                        error = null,
                    )
                } else {
                    LitxdbHttpResponse(status = 0, error = LitxdbErrorCode.IO_FAILURE)
                }
            }
        } catch (e: Exception) {
            LitxdbHttpResponse(status = 0, error = litxdbErrorCodeFor(e, call, guard))
        } finally {
            synchronized(activeLock) { activeCalls -= call }
        }
    }

    private fun readBounded(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}

private fun litxdbHttpClient(
    dns: Dns,
    socketFactory: SocketFactory?,
    sslSocketFactory: SSLSocketFactory?,
    trustManager: X509TrustManager?,
    connectionRecovery: Boolean,
    connectTimeoutMillis: Long,
    readTimeoutMillis: Long,
    writeTimeoutMillis: Long,
    callTimeoutMillis: Long,
): OkHttpClient {
    require((sslSocketFactory == null) == (trustManager == null)) {
        "sslSocketFactory and trustManager must be provided together"
    }
    val builder = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .cookieJar(CookieJar.NO_COOKIES)
        .retryOnConnectionFailure(connectionRecovery)
        .dns(dns)
        .addNetworkInterceptor(LitxdbReplayBlockingInterceptor())
        .connectTimeout(connectTimeoutMillis, TimeUnit.MILLISECONDS)
        .readTimeout(readTimeoutMillis, TimeUnit.MILLISECONDS)
        .writeTimeout(writeTimeoutMillis, TimeUnit.MILLISECONDS)
        .callTimeout(callTimeoutMillis, TimeUnit.MILLISECONDS)
    if (socketFactory != null) builder.socketFactory(socketFactory)
    if (sslSocketFactory != null && trustManager != null) {
        builder.sslSocketFactory(sslSocketFactory, trustManager)
    }
    return builder.build()
}

private fun litxdbErrorCodeFor(e: Exception, call: Call, guard: LitxdbReplayGuard): String = when {
    call.isCanceled() && (guard.cancelRequested || Thread.currentThread().isInterrupted) ->
        LitxdbErrorCode.CANCELLED
    // OkHttp cancels the call when the call deadline expires; that is a timeout, not a caller cancellation.
    call.isCanceled() -> LitxdbErrorCode.TIMEOUT
    e is InterruptedException || Thread.currentThread().isInterrupted -> LitxdbErrorCode.CANCELLED
    e is LitxdbReplayBlockedException -> LitxdbErrorCode.IO_FAILURE
    e is UnknownHostException -> LitxdbErrorCode.DNS_FAILURE
    e is SocketTimeoutException -> LitxdbErrorCode.TIMEOUT
    e is InterruptedIOException -> LitxdbErrorCode.TIMEOUT
    e is SSLException -> LitxdbErrorCode.TLS_FAILURE
    e is ConnectException -> LitxdbErrorCode.CONNECT_FAILURE
    e is NoRouteToHostException -> LitxdbErrorCode.CONNECT_FAILURE
    e is SocketException -> LitxdbErrorCode.CONNECT_FAILURE
    else -> LitxdbErrorCode.IO_FAILURE
}

private sealed interface BodyResult {
    data class Body(val text: String) : BodyResult
    data class Failure(val failure: HttpFailure) : BodyResult
}

private sealed interface HttpFailure {
    data class RateLimited(val retryAfterSeconds: Int?, val message: String) : HttpFailure
    data class Challenge(val message: String) : HttpFailure
    data class Unavailable(
        val message: String,
        val retryable: Boolean,
        val failure: LitxdbTransportFailure? = null,
    ) : HttpFailure
    data class Rejected(val message: String) : HttpFailure
}

private fun HttpFailure.toClientOutcome(): LitxdbClientOutcome = when (this) {
    is HttpFailure.RateLimited -> LitxdbClientOutcome.RateLimited(retryAfterSeconds = retryAfterSeconds, message = message)
    is HttpFailure.Challenge -> LitxdbClientOutcome.Challenge(message)
    is HttpFailure.Unavailable -> LitxdbClientOutcome.Unavailable(
        message = message,
        retryable = retryable,
        failure = failure,
    )
    is HttpFailure.Rejected -> LitxdbClientOutcome.Rejected(message)
}

private fun HttpFailure.toLookupOutcome(): LitxdbLookupOutcome = when (this) {
    is HttpFailure.RateLimited -> LitxdbLookupOutcome.RateLimited(retryAfterSeconds = retryAfterSeconds, message = message)
    is HttpFailure.Challenge -> LitxdbLookupOutcome.Challenge(message)
    is HttpFailure.Unavailable -> LitxdbLookupOutcome.Unavailable(
        message = message,
        retryable = retryable,
        failure = failure,
    )
    is HttpFailure.Rejected -> LitxdbLookupOutcome.Rejected(message)
}

private fun unavailable(failure: LitxdbTransportFailure, retryable: Boolean = true): HttpFailure.Unavailable =
    HttpFailure.Unavailable(
        message = when (failure) {
            LitxdbTransportFailure.Dns -> "Couldn't find LitXDB. Check your connection and try again."
            LitxdbTransportFailure.Connect -> "Couldn't connect to LitXDB. Check your connection and try again."
            LitxdbTransportFailure.Tls -> "Couldn't make a secure connection to LitXDB. Try again later."
            LitxdbTransportFailure.Timeout -> "LitXDB didn't respond in time. Try again."
            LitxdbTransportFailure.Cancelled, LitxdbTransportFailure.UnknownIo ->
                "Couldn't reach LitXDB. Check your connection and try again."
        },
        retryable = retryable,
        failure = failure,
    )

private fun failureForTransportError(code: String, status: Int): HttpFailure = when (code) {
    LitxdbErrorCode.DISALLOWED_REQUEST -> HttpFailure.Rejected("LitXDB request was not allowed.")
    LitxdbErrorCode.RESPONSE_TOO_LARGE -> HttpFailure.Unavailable("LitXDB response is too large.", retryable = false)
    LitxdbErrorCode.DNS_FAILURE, "UnknownHostException" -> unavailable(LitxdbTransportFailure.Dns)
    LitxdbErrorCode.CONNECT_FAILURE, "ConnectException" -> unavailable(LitxdbTransportFailure.Connect)
    LitxdbErrorCode.TLS_FAILURE, "SSLHandshakeException" -> unavailable(LitxdbTransportFailure.Tls)
    LitxdbErrorCode.TIMEOUT, "SocketTimeoutException", "InterruptedIOException" ->
        unavailable(LitxdbTransportFailure.Timeout)
    LitxdbErrorCode.IO_FAILURE -> unavailable(LitxdbTransportFailure.UnknownIo)
    else -> unavailable(LitxdbTransportFailure.UnknownIo, retryable = status == 0)
}

private fun headerValue(headers: Map<String, String>, name: String): String? =
    headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

private fun parseRetryAfter(value: String?): Int? {
    val text = value?.trim() ?: return null
    if (text.isEmpty() || text.any { it !in '0'..'9' }) return null
    return text.toIntOrNull()
}

private fun parseSearchBody(body: String, page: Int, pageSize: Int): LitxdbClientOutcome {
    val root = LitXdbJson.parseOrNull(body) as? LitxdbJsonValue.Obj
        ?: return LitxdbClientOutcome.Schema("LitXDB returned malformed or unexpected JSON.")
    val totalNumber = root.fields["total"] as? LitxdbJsonValue.Num
        ?: return LitxdbClientOutcome.Schema("LitXDB response is missing a valid total.")
    val total = totalNumber.toNonNegativeIntOrNull()
        ?: return LitxdbClientOutcome.Schema("LitXDB response is missing a valid total.")
    val results = root.fields["results"] as? LitxdbJsonValue.Arr
        ?: return LitxdbClientOutcome.Schema("LitXDB response is missing a results array.")
    if (results.items.size > LITXDB_MAX_RESULTS) {
        return LitxdbClientOutcome.Schema("LitXDB response has too many results.")
    }
    val items = ArrayList<LitXdbSearchItem>(results.items.size)
    var rejected = 0
    for (entry in results.items) {
        val item = parseSearchItem(entry)
        if (item == null) rejected += 1 else items.add(item)
    }
    return LitxdbClientOutcome.Success(
        LitxdbParsedPage(
            page = LitXdbSearchPage(
                total = total,
                items = items,
                page = page,
                pageSize = pageSize,
            ),
            rejectedCount = rejected,
        )
    )
}

private fun parseLookupBody(body: String): LitxdbLookupOutcome {
    val root = LitXdbJson.parseOrNull(body)
        ?: return LitxdbLookupOutcome.Schema("LitXDB returned malformed JSON.")
    val list = when (root) {
        is LitxdbJsonValue.Arr -> root.items
        is LitxdbJsonValue.Obj -> {
            val wrapped = root.fields["results"] ?: root.fields["data"] ?: root.fields["items"]
                ?: return LitxdbLookupOutcome.Schema("LitXDB returned an unexpected response shape.")
            (wrapped as? LitxdbJsonValue.Arr)?.items
                ?: return LitxdbLookupOutcome.Schema("LitXDB returned an unexpected response shape.")
        }
        else -> return LitxdbLookupOutcome.Schema("LitXDB returned an unexpected response shape.")
    }
    if (list.size > LITXDB_MAX_LOOKUP_RESULTS) {
        return LitxdbLookupOutcome.Schema("LitXDB returned too many suggestions.")
    }
    val suggestions = ArrayList<LitXdbLookupSuggestion>(list.size)
    try {
        for (entry in list) {
            val obj = entry as? LitxdbJsonValue.Obj ?: throw MalformedItem()
            val name = obj.requiredText("name", LITXDB_MAX_LOOKUP_NAME_CHARS)
            val count = obj.optionalNonNegativeInt("count")
            suggestions.add(LitXdbLookupSuggestion(name = name, count = count))
        }
    } catch (e: MalformedItem) {
        return LitxdbLookupOutcome.Schema("LitXDB returned an invalid suggestion.")
    }
    return LitxdbLookupOutcome.Success(suggestions)
}

private class MalformedItem : Exception()

private fun LitxdbJsonValue.Num.toNonNegativeIntOrNull(): Int? {
    if (raw.any { it == '.' || it == 'e' || it == 'E' }) return null
    val value = raw.toLongOrNull() ?: return null
    if (value < 0 || value > Int.MAX_VALUE) return null
    return value.toInt()
}

private fun LitxdbJsonValue.Obj.requiredText(key: String, maxChars: Int): String {
    val raw = (fields[key] as? LitxdbJsonValue.Str)?.value ?: throw MalformedItem()
    if (raw.length > maxChars) throw MalformedItem()
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) throw MalformedItem()
    return trimmed
}

private fun LitxdbJsonValue.Obj.optionalText(key: String, maxChars: Int): String? {
    val field = fields[key] ?: return null
    if (field is LitxdbJsonValue.Null) return null
    val raw = (field as? LitxdbJsonValue.Str)?.value ?: throw MalformedItem()
    if (raw.length > maxChars) throw MalformedItem()
    return raw.trim()
}

private fun LitxdbJsonValue.Obj.optionalNullableText(key: String, maxChars: Int): String? {
    val text = optionalText(key, maxChars) ?: return null
    return if (text.isEmpty()) null else text
}

private fun LitxdbJsonValue.Obj.optionalTags(key: String): List<String> {
    val field = fields[key] ?: return emptyList()
    if (field is LitxdbJsonValue.Null) return emptyList()
    val array = field as? LitxdbJsonValue.Arr ?: throw MalformedItem()
    if (array.items.size > LITXDB_MAX_TAGS_PER_ITEM) throw MalformedItem()
    val tags = ArrayList<String>(array.items.size)
    for (entry in array.items) {
        val raw = (entry as? LitxdbJsonValue.Str)?.value ?: throw MalformedItem()
        if (raw.length > LITXDB_MAX_TAG_CHARS) throw MalformedItem()
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) throw MalformedItem()
        tags.add(trimmed)
    }
    return tags
}

private fun LitxdbJsonValue.Obj.optionalFiniteDouble(key: String): Double? {
    val field = fields[key] ?: return null
    if (field is LitxdbJsonValue.Null) return null
    val number = field as? LitxdbJsonValue.Num ?: throw MalformedItem()
    val value = number.raw.toDoubleOrNull() ?: throw MalformedItem()
    if (!value.isFinite()) throw MalformedItem()
    return value
}

private fun LitxdbJsonValue.Obj.optionalNonNegativeInt(key: String): Int? {
    val field = fields[key] ?: return null
    if (field is LitxdbJsonValue.Null) return null
    val number = field as? LitxdbJsonValue.Num ?: throw MalformedItem()
    return number.toNonNegativeIntOrNull() ?: throw MalformedItem()
}

private fun LitxdbJsonValue.Obj.optionalBoolean(key: String, default: Boolean): Boolean {
    val field = fields[key] ?: return default
    if (field is LitxdbJsonValue.Null) return default
    return (field as? LitxdbJsonValue.Bool)?.value ?: throw MalformedItem()
}

private fun parseSearchItem(value: LitxdbJsonValue): LitXdbSearchItem? =
    try {
        val obj = value as? LitxdbJsonValue.Obj ?: throw MalformedItem()
        val slug = obj.requiredText("slug", LITXDB_MAX_SLUG_CHARS)
        val url = obj.requiredText("url", LITXDB_MAX_URL_CHARS)
        val title = obj.requiredText("title", LITXDB_MAX_TITLE_CHARS)
        val author = obj.requiredText("author", LITXDB_MAX_AUTHOR_CHARS)
        LitXdbSearchItem(
            slug = slug,
            url = url,
            site = obj.optionalNullableText("site", LITXDB_MAX_SITE_CHARS),
            title = title,
            description = obj.optionalText("description", LITXDB_MAX_DESCRIPTION_CHARS).orEmpty(),
            author = author,
            category = obj.optionalText("category", LITXDB_MAX_CATEGORY_CHARS).orEmpty(),
            tags = obj.optionalTags("tags"),
            rating = obj.optionalFiniteDouble("rating"),
            ratingCount = obj.optionalNonNegativeInt("rating_count"),
            views = obj.optionalNonNegativeInt("views"),
            favorites = obj.optionalNonNegativeInt("favorites"),
            wordCount = obj.optionalNonNegativeInt("word_count"),
            seriesWords = obj.optionalNonNegativeInt("series_words"),
            published = obj.optionalNullableText("published", LITXDB_MAX_PUBLISHED_CHARS),
            chapter = obj.optionalNonNegativeInt("chapter"),
            hosted = obj.optionalBoolean("hosted", false),
            gone = obj.optionalBoolean("gone", false),
        )
    } catch (e: MalformedItem) {
        null
    }
