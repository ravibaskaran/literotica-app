package com.litapp.core

import android.util.Log
import com.litapp.account.APPROVED_IDENTITY_VERIFIER_INSTALLED
import com.litapp.account.RemoteLogoutHttpOutcome
import com.litapp.account.RemoteLogoutStatus
import com.litapp.account.classifyRemoteLogoutStatus
import com.litapp.account.identityContractAvailability
import com.litapp.account.memberLoginGate
import com.litapp.account.memberSignInAllowed
import com.litapp.data.SearchSort
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

internal enum class AuthRequestStage { Login, Check, Logout, MemberRestore }

internal enum class AuthNetworkFailure { Dns, Timeout, Tls, Connect, Io }

internal fun classifyAuthNetworkFailure(error: IOException): AuthNetworkFailure {
    var cause: Throwable? = error
    val seen = HashSet<Throwable>()
    while (cause != null && seen.add(cause)) {
        when (cause) {
            is AuthReplayBlockedException -> return AuthNetworkFailure.Io
            is UnknownHostException -> return AuthNetworkFailure.Dns
            is SocketTimeoutException -> return AuthNetworkFailure.Timeout
            is InterruptedIOException -> return AuthNetworkFailure.Timeout
            is SSLException -> return AuthNetworkFailure.Tls
            is ConnectException, is NoRouteToHostException, is SocketException ->
                return AuthNetworkFailure.Connect
        }
        cause = cause.cause
    }
    return AuthNetworkFailure.Io
}

internal fun authNetworkMessage(stage: AuthRequestStage, failure: AuthNetworkFailure): String {
    val prefix = when (stage) {
        AuthRequestStage.Login -> "Sign-in network failure:"
        AuthRequestStage.Check -> "Token verification network failure:"
        AuthRequestStage.Logout -> "Sign-out network failure:"
        AuthRequestStage.MemberRestore -> "Session verification network failure:"
    }
    val detail = when (failure) {
        AuthNetworkFailure.Dns -> "DNS lookup failed. Check your connection and retry."
        AuthNetworkFailure.Timeout -> "The connection timed out. Check your connection and retry."
        AuthNetworkFailure.Tls -> "A secure connection could not be established. Retry later."
        AuthNetworkFailure.Connect -> "Could not connect. Check your connection and retry."
        AuthNetworkFailure.Io -> "The request could not be completed. Check your connection and retry."
    }
    return "$prefix $detail"
}

internal class AuthReplayBlockedException : InterruptedIOException("auth_replay_blocked")

/** One tag per logical request. OkHttp may select another address before this is entered. */
internal class AuthReplayGuard(val stage: AuthRequestStage) {
    private val attempted = java.util.concurrent.atomic.AtomicBoolean(false)

    fun beginAttempt() {
        if (!attempted.compareAndSet(false, true)) throw AuthReplayBlockedException()
    }
}

internal class AuthReplayBlockingInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val guard = chain.request().tag(AuthReplayGuard::class.java)
            ?: throw AuthReplayBlockedException()
        guard.beginAttempt()
        return chain.proceed(chain.request())
    }
}

enum class LiveSearchSort {
    Relevant,
    DateDesc,
    DateAsc,
    VoteDesc,
    VoteAsc,
    CommentsDesc,
    CommentsAsc,
}

internal fun LiveSearchSort.apiValue(): String? = when (this) {
    LiveSearchSort.Relevant -> null
    LiveSearchSort.DateDesc -> "date desc"
    LiveSearchSort.DateAsc -> "date asc"
    LiveSearchSort.VoteDesc -> "vote desc"
    LiveSearchSort.VoteAsc -> "vote asc"
    LiveSearchSort.CommentsDesc -> "comments desc"
    LiveSearchSort.CommentsAsc -> "comments asc"
}

internal fun shouldIncludeKeywordSearchQuery(query: String, author: String?): Boolean =
    query.isNotBlank() || author.isNullOrBlank()

enum class TagSort { MostUsed, Alphabetical }

internal fun filterAndSortTags(
    tags: List<LiveTag>,
    query: String,
    sort: TagSort,
): List<LiveTag> {
    val cleanQuery = query.trim().lowercase()
    val filtered = tags.asSequence()
        .filter { it.isBanned == 0 }
        .filter { cleanQuery.isEmpty() || it.tag.lowercase().contains(cleanQuery) }
        .toList()
    return when (sort) {
        TagSort.MostUsed -> filtered.sortedWith(
            compareByDescending<LiveTag> { it.count }.thenBy { it.tag.lowercase() },
        )
        TagSort.Alphabetical -> filtered.sortedBy { it.tag.lowercase() }
    }
}

internal fun SearchSort.toLiveSort(): LiveSearchSort = when (this) {
    SearchSort.Title -> LiveSearchSort.Relevant
    SearchSort.WordCount -> LiveSearchSort.VoteDesc
}

enum class LiveFeedOrder {
    TopRated,
    MostRead,
    MostFavorited,
    New,
    Random;

    val isRanked: Boolean
        get() = this == TopRated || this == MostRead || this == MostFavorited
}

internal fun sortPopularSubmissions(
    items: List<LiveSubmission>,
    order: LiveFeedOrder,
): List<LiveSubmission> = when (order) {
    LiveFeedOrder.TopRated -> items.sortedWith(
        compareByDescending<LiveSubmission> { it.rateAll }
            .thenByDescending { it.rateCount }
            .thenByDescending { it.viewCount }
            .thenBy { it.id },
    )
    LiveFeedOrder.MostRead -> items.sortedWith(
        compareByDescending<LiveSubmission> { it.viewCount }
            .thenByDescending { it.rateAll }
            .thenBy { it.id },
    )
    LiveFeedOrder.MostFavorited -> items.sortedWith(
        compareByDescending<LiveSubmission> { it.favoriteCount }
            .thenByDescending { it.readingListsCount }
            .thenByDescending { it.viewCount }
            .thenBy { it.id },
    )
    else -> items
}

/**
 * Bounded HTTPS client matching the documented `ManMike512/lit_app_flutter`
 * endpoint pattern on pinned Literotica origins. Never bypasses Cloudflare
 * challenges or scrapes browser cookies.
 */
class LiteroticaApiClient(
    private val config: EndpointConfig,
    private val diagnosticsAllowed: Boolean = false,
) {

    private val storyPageDiagnostics = StoryPageDiagnosticsObserver()

    /** Debug builds only, opt-in; no-op in release builds. */
    fun setStoryPageDiagnosticsEnabled(enabled: Boolean) {
        if (diagnosticsAllowed) storyPageDiagnostics.setEnabled(enabled)
    }

    private val cloudflareCookies = ConcurrentHashMap<String, String>()
    internal val discoveryCache = DiscoveryCache()
    @Volatile
    private var cloudflareUserAgent: String? = null

    fun setCloudflareClearance(userAgent: String, cookies: Map<String, String>) {
        if (userAgent.isNotBlank()) {
            cloudflareUserAgent = userAgent
        }
        // Replace, never merge with, an earlier clearance from another retry/account.
        cloudflareCookies.clear()
        cookies.forEach { (name, value) ->
            if (isClearanceCookieName(name) && value.isNotBlank()) {
                cloudflareCookies[name] = value
            }
        }
    }

    fun clearCloudflareClearance() {
        cloudflareCookies.clear()
        cloudflareUserAgent = null
    }

    private val cloudflareHeaderInterceptor = Interceptor { chain ->
        val original = chain.request()
        if (!isPinnedOrigin(original.url)) return@Interceptor chain.proceed(original)
        val ua = cloudflareUserAgent
        val hasCfCookies = cloudflareCookies.isNotEmpty()
        if (ua.isNullOrBlank() && !hasCfCookies) return@Interceptor chain.proceed(original)
        val builder = original.newBuilder()
        if (!ua.isNullOrBlank()) {
            builder.header("User-Agent", ua)
        }
        if (hasCfCookies) {
            val existing = original.header("Cookie").orEmpty()
            val merged = LinkedHashMap<String, String>()
            cloudflareCookies.forEach { (k, v) ->
                if (isClearanceCookieName(k)) merged[k] = v
            }
            if (existing.isNotBlank()) {
                existing.split(';').forEach { part ->
                    val idx = part.indexOf('=')
                    if (idx > 0) {
                        val k = part.substring(0, idx).trim()
                        val v = part.substring(idx + 1).trim()
                        if (k.isNotEmpty()) merged[k] = v
                    }
                }
            }
            if (merged.isNotEmpty()) {
                builder.header("Cookie", merged.entries.joinToString("; ") { "${it.key}=${it.value}" })
            }
        }
        chain.proceed(builder.build())
    }

    private val publicClient = OkHttpClient.Builder()
        .cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(false)
        .callTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .addInterceptor(cloudflareHeaderInterceptor)
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            if (response.code == 503) response.newBuilder().removeHeader("Retry-After").build()
            else response
        }
        .build()

    /** Creates an isolated login attempt with pre-send route recovery and replay blocking. */
    internal fun beginAuthAttempt(): AuthAttempt {
        val cookies = AuthAttemptCookieJar()
        if (cloudflareCookies.isNotEmpty()) {
            cookies.seedClearance(config.authBaseUrl, cloudflareCookies)
        }
        val client = authRecoveryClient(publicClient).newBuilder().cookieJar(cookies).build()
        return AuthAttempt(cookies, client)
    }

    private fun authRecoveryClient(base: OkHttpClient): OkHttpClient = base.newBuilder()
        .retryOnConnectionFailure(true)
        .addNetworkInterceptor(AuthReplayBlockingInterceptor())
        .build()

    internal fun logoutTransportPlan(): LogoutTransportPlan =
        LogoutTransportPlan(client = authRecoveryClient(publicClient), cookiesToClearAfter = null)

    fun fetchCategories(languageId: Int = config.languageId): LiveResult<List<LiveCategory>> {
        val paramsJson = JSONObject()
            .put("period", "all")
            .put("language", languageId)
            .put("public_domain", true)
            .toString()
        val url = "${config.apiV3BaseUrl}stories/categories?params=${encodeParam(paramsJson)}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val arr = JSONArray(res.value)
                val list = (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val type = obj.optString("type", "story")
                    LiveCategory(
                        id = parseFlexibleInt(obj.opt("id")),
                        name = obj.optString("name"),
                        pageUrl = obj.optString("pageUrl"),
                        submissionCount = parseSubmissionCount(obj.opt("submission_count")),
                        type = type,
                    )
                }.filter { it.id > 1 && it.name.isNotBlank() && it.type == "story" }
                    .sortedBy { it.name.lowercase() }
                LiveResult.Ok(list)
            }.getOrElse { LiveResult.Unavailable("Could not read categories response.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchCategoryFeed(
        categoryId: Int,
        order: LiveFeedOrder,
        page: Int = 1,
        limit: Int = 25,
    ): LiveResult<LivePagedSubmissions> {
        val filters = JSONArray()
            .put(JSONObject().put("property", "type").put("value", "story"))
            .put(JSONObject().put("property", "category_id").put("value", categoryId))
        if (order == LiveFeedOrder.Random) {
            filters.put(JSONObject().put("property", "random").put("value", "yes"))
        } else if (order == LiveFeedOrder.New) {
            filters.put(JSONObject().put("property", "newonly").put("value", "yes"))
        }
        val url = "${config.apiV1BaseUrl}submissions" +
            "?filter=${encodeParam(filters.toString())}" +
            "&appid=${encodeParam(config.submissionsAppId)}" +
            "&apikey=${encodeParam(config.submissionsApiKey)}" +
            "&page=${page.coerceAtLeast(1)}" +
            "&limit=${limit.coerceIn(1, 50)}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val json = JSONObject(res.value)
                val meta = json.optJSONObject("meta")
                val arr = json.optJSONArray("submissions") ?: JSONArray()
                val items = (0 until arr.length()).mapNotNull { idx ->
                    arr.optJSONObject(idx)?.let(LiveSubmission::from)
                }.filter { !it.type.equals("audio", ignoreCase = true) }
                LiveResult.Ok(
                    LivePagedSubmissions(
                        items = items,
                        page = meta?.optInt("page", page) ?: page,
                        totalPages = meta?.optInt("pages", 1) ?: 1,
                        total = parseFlexibleInt(json.opt("total")),
                    ),
                )
            }.getOrElse { LiveResult.Unavailable("Could not read category feed.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchPopularStories(
        categoryId: Int,
        period: LivePeriod = LivePeriod.Month,
        page: Int = 1,
    ): LiveResult<LivePagedSubmissions> {
        val safeCat = categoryId.coerceAtLeast(0)
        val safePage = page.coerceAtLeast(1)
        val cacheKey = "popular:$safeCat:${period.apiValue}:$safePage"
        discoveryCache.get<LivePagedSubmissions>(cacheKey)?.let { return LiveResult.Ok(it) }
        val paramsJson = JSONObject()
            .put("period", period.apiValue)
            .put("page", safePage)
            .toString()
        val url = "${config.apiV3BaseUrl}stories/popular/$safeCat?params=${encodeParam(paramsJson)}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val parsed = parsePopularStoriesResponse(res.value, safePage)
                discoveryCache.put(cacheKey, parsed)
                LiveResult.Ok(parsed)
            }.getOrElse { LiveResult.Unavailable("Could not read popular stories.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchNewStories(page: Int = 1): LiveResult<LivePagedSubmissions> {
        val safePage = page.coerceAtLeast(1)
        val paramsJson = JSONObject()
            .put("page", safePage)
            .toString()
        val url = "${config.apiV3BaseUrl}stories/new?params=${encodeParam(paramsJson)}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                LiveResult.Ok(parseNewStoriesResponse(res.value, safePage))
            }.getOrElse { LiveResult.Unavailable("Could not read new stories.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchPopularTags(limit: Int = 100, languageId: Int = config.languageId): LiveResult<List<LiveTag>> =
        when (val res = fetchPopularTagsWithMeta(limit = limit, period = LivePeriod.All, languageId = languageId)) {
            is LiveResult.Ok -> LiveResult.Ok(res.value.tags)
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }

    fun fetchPopularTagsWithMeta(
        limit: Int = 500,
        period: LivePeriod = LivePeriod.All,
        languageId: Int = config.languageId,
    ): LiveResult<LiveTagsResult> {
        val safeLimit = limit.coerceIn(1, 500)
        val cacheKey = "tags:$safeLimit:${period.apiValue}:$languageId"
        discoveryCache.get<LiveTagsResult>(cacheKey)?.let { return LiveResult.Ok(it) }
        val paramsJson = JSONObject()
            .put("limit", safeLimit)
            .put("periodCheck", true)
            .put("period", period.apiValue)
            .put("language", languageId)
            .toString()
        val url = "${config.apiV3BaseUrl}tagsportal/top?params=${encodeParam(paramsJson)}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val json = JSONObject(res.value)
                val checksObj = json.optJSONObject("meta")?.optJSONObject("period_checks")
                val availablePeriods = if (checksObj != null) {
                    buildSet {
                        if (parseFlexibleInt(checksObj.opt("today")) > 0) add(LivePeriod.Today)
                        if (parseFlexibleInt(checksObj.opt("week")) > 0) add(LivePeriod.Week)
                        if (parseFlexibleInt(checksObj.opt("month")) > 0) add(LivePeriod.Month)
                        if (parseFlexibleInt(checksObj.opt("year")) > 0) add(LivePeriod.Year)
                        if (parseFlexibleInt(checksObj.opt("allperiod")) > 0) add(LivePeriod.All)
                    }.ifEmpty { LivePeriod.entries.toSet() }
                } else {
                    LivePeriod.entries.toSet()
                }
                val arr = json.optJSONArray("tags") ?: JSONArray()
                val list = (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val tag = obj.optString("tag").trim()
                    if (tag.isEmpty()) return@mapNotNull null
                    LiveTag(
                        id = parseFlexibleInt(obj.opt("id")),
                        tag = tag,
                        count = parseFlexibleInt(obj.opt("cnt")),
                        isBanned = parseFlexibleInt(obj.opt("is_banned")),
                    )
                }.filter { it.isBanned == 0 }
                val result = LiveTagsResult(list, availablePeriods)
                discoveryCache.put(cacheKey, result)
                LiveResult.Ok(result)
            }.getOrElse { LiveResult.Unavailable("Could not read popular tags.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchTopAuthors(
        period: LivePeriod = LivePeriod.Month,
        page: Int = 1,
    ): LiveResult<LivePagedAuthors> {
        val safePeriod = if (period in supportedAuthorTopPeriods) period else LivePeriod.Month
        val safePage = page.coerceAtLeast(1)
        val cacheKey = "authors:top:${safePeriod.apiValue}:$safePage"
        discoveryCache.get<LivePagedAuthors>(cacheKey)?.let { return LiveResult.Ok(it) }
        val paramsJson = JSONObject()
            .put("period", safePeriod.apiValue)
            .put("page", safePage)
            .toString()
        val url = "${config.apiV3BaseUrl}authors/top?params=${encodeParam(paramsJson)}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val json = JSONObject(res.value)
                val total = parseFlexibleInt(json.optJSONObject("meta")?.opt("authors_count"))
                val arr = json.optJSONArray("users") ?: JSONArray()
                val items = (0 until arr.length()).mapNotNull { idx ->
                    arr.optJSONObject(idx)?.let(LiveAuthorDirectoryItem::from)?.takeIf { it.username.isNotBlank() }
                }.distinctBy { it.userId.takeIf { id -> id > 0 } ?: it.username.lowercase().hashCode() }
                val parsed = LivePagedAuthors(
                    items = items,
                    page = safePage,
                    totalPages = computePagedTotalPages(total, AUTHORS_PAGE_SIZE),
                    total = total,
                )
                discoveryCache.put(cacheKey, parsed)
                LiveResult.Ok(parsed)
            }.getOrElse { LiveResult.Unavailable("Could not read top authors.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchNewAuthors(
        page: Int = 1,
        limit: Int = 25,
    ): LiveResult<LivePagedAuthors> {
        val safePage = page.coerceAtLeast(1)
        val safeLimit = limit.coerceIn(1, 50)
        val cacheKey = "authors:new:$safePage:$safeLimit"
        discoveryCache.get<LivePagedAuthors>(cacheKey)?.let { return LiveResult.Ok(it) }
        val paramsJson = JSONObject()
            .put("page", safePage)
            .put("limit", safeLimit)
            .toString()
        val url = "${config.apiV3BaseUrl}authors/new?params=${encodeParam(paramsJson)}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val json = JSONObject(res.value)
                val arr = json.optJSONArray("data") ?: JSONArray()
                val items = (0 until arr.length()).mapNotNull { idx ->
                    arr.optJSONObject(idx)?.let(LiveAuthorDirectoryItem::from)?.takeIf { it.username.isNotBlank() }
                }.distinctBy { it.userId.takeIf { id -> id > 0 } ?: it.username.lowercase().hashCode() }
                val hasMore = items.size >= safeLimit
                val parsed = LivePagedAuthors(
                    items = items,
                    page = safePage,
                    totalPages = if (hasMore) safePage + 1 else safePage,
                    total = 0,
                )
                discoveryCache.put(cacheKey, parsed)
                LiveResult.Ok(parsed)
            }.getOrElse { LiveResult.Unavailable("Could not read new authors.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchRandomAuthors(): LiveResult<List<LiveAuthorDirectoryItem>> {
        val paramsJson = JSONObject().put("page", 1).toString()
        val url = "${config.apiV3BaseUrl}authors/random?params=${encodeParam(paramsJson)}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val arr = JSONArray(res.value)
                val items = (0 until arr.length()).mapNotNull { idx ->
                    arr.optJSONObject(idx)?.let(LiveAuthorDirectoryItem::from)
                }
                LiveResult.Ok(normalizeRandomAuthors(items))
            }.getOrElse { LiveResult.Unavailable("Could not read random authors.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun searchAuthors(
        query: String,
        genders: Set<String> = emptySet(),
        page: Int = 1,
        languageId: Int = config.languageId,
    ): LiveResult<LivePagedAuthors> {
        if (!isAuthorSearchQueryValid(query)) {
            return LiveResult.Unavailable("Enter an author name to search.")
        }
        val safePage = page.coerceAtLeast(1)
        val params = JSONObject()
            .put("q", query.trim())
            .put("page", safePage)
            .put("languages", JSONArray().put(languageId))
            .put("user_type", "authors")
        if (genders.isNotEmpty()) {
            val sexArr = JSONArray()
            genders.forEach(sexArr::put)
            params.put("sex", sexArr)
        }
        val url = "${config.apiV3BaseUrl}search/members?params=${encodeParam(params.toString())}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val json = JSONObject(res.value)
                val meta = json.optJSONObject("meta")
                val pageSize = meta?.optInt("pageSize", AUTHORS_PAGE_SIZE)?.coerceAtLeast(1) ?: AUTHORS_PAGE_SIZE
                val total = meta?.optInt("total", 0) ?: 0
                val arr = json.optJSONArray("data") ?: JSONArray()
                val items = (0 until arr.length()).mapNotNull { idx ->
                    arr.optJSONObject(idx)?.let(LiveAuthorDirectoryItem::from)?.takeIf { it.username.isNotBlank() }
                }
                LiveResult.Ok(
                    LivePagedAuthors(
                        items = items,
                        page = safePage,
                        totalPages = computePagedTotalPages(total, pageSize),
                        total = total,
                    ),
                )
            }.getOrElse { LiveResult.Unavailable("Could not read author search results.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun searchStories(
        query: String,
        tags: Set<String> = emptySet(),
        categoryIds: List<Int> = emptyList(),
        author: String? = null,
        sort: LiveSearchSort = LiveSearchSort.Relevant,
        popular: Boolean = false,
        winner: Boolean = false,
        editorsChoice: Boolean = false,
        page: Int = 1,
        languageId: Int = config.languageId,
    ): LiveResult<LivePagedSubmissions> {
        val params = JSONObject()
            .put("page", page.coerceAtLeast(1))
            .put("languages", JSONArray().put(languageId))
        if (tags.isNotEmpty()) {
            params.put("q", tags.joinToString(", "))
            params.put("where", "tags")
        } else if (shouldIncludeKeywordSearchQuery(query, author)) {
            params.put("q", query.trim())
        }
        if (categoryIds.isNotEmpty()) {
            val catArr = JSONArray()
            categoryIds.forEach(catArr::put)
            params.put("categories", catArr)
        }
        if (!author.isNullOrBlank()) params.put("author", author.trim())
        if (popular) params.put("popular", true)
        if (winner) params.put("winner", true)
        if (editorsChoice) params.put("editorsChoice", true)
        sort.apiValue()?.let { params.put("sort", it) }

        val url = "${config.apiV3BaseUrl}search/stories?params=${encodeParam(params.toString())}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val json = JSONObject(res.value)
                val meta = json.optJSONObject("meta")
                val pageSize = meta?.optInt("pageSize", 25)?.coerceAtLeast(1) ?: 25
                val total = meta?.optInt("total", 0) ?: 0
                val totalPages = ((total + pageSize - 1) / pageSize).coerceAtLeast(1)
                val arr = json.optJSONArray("data") ?: JSONArray()
                val parsedItems = (0 until arr.length()).mapNotNull { idx ->
                    arr.optJSONObject(idx)?.let(LiveSubmission::from)
                }
                val items = parsedItems.filter { !it.type.equals("audio", ignoreCase = true) }
                LiveResult.Ok(
                    LivePagedSubmissions(
                        items = items,
                        page = page.coerceAtLeast(1),
                        totalPages = totalPages,
                        total = total,
                        unsupportedMediaCount = parsedItems.size - items.size,
                        pageSize = pageSize,
                    ),
                )
            }.getOrElse { LiveResult.Unavailable("Could not read search results.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchStoryPage(slug: String, page: Int = 1): LiveResult<LiveStoryPage> {
        val cleanSlug = normalizeStorySlug(slug)
        val safePage = page.coerceAtLeast(1)
        val paramsJson = JSONObject().put("contentPage", safePage).toString()
        val url = "${config.apiV3BaseUrl}stories/$cleanSlug?params=${encodeParam(paramsJson)}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val json = JSONObject(res.value)
                val meta = json.optJSONObject("meta")
                val rawPagesCount = meta?.opt("pages_count")
                val parsedPagesCount = when (rawPagesCount) {
                    is Number -> {
                        val value = rawPagesCount.toDouble()
                        if (value.isFinite() && value == Math.floor(value) &&
                            value >= Int.MIN_VALUE.toDouble() && value <= Int.MAX_VALUE.toDouble()
                        ) {
                            value.toInt()
                        } else {
                            null
                        }
                    }
                    is String -> rawPagesCount.trim().toIntOrNull()
                    else -> null
                }
                if (!validateStoryPageCount(parsedPagesCount)) {
                    return LiveResult.Unavailable("Story page count is missing or unsupported.")
                }
                val totalPages = parsedPagesCount ?: return LiveResult.Unavailable("Story page count is missing or unsupported.")
                val subObj = json.optJSONObject("submission")
                    ?: return LiveResult.Unavailable("Story metadata missing.")
                val submission = LiveSubmission.from(subObj)
                if (cleanSlug.isEmpty() || normalizeStorySlug(submission.slug) != cleanSlug) {
                    return LiveResult.Unavailable("Story metadata did not match the requested story.")
                }
                val pageText = readableStoryPageText(json.opt("pageText"))
                    ?: return LiveResult.Unavailable("Story page $safePage has no readable text.")
                val paragraphs = parseStoryPageText(pageText)
                if (paragraphs.isEmpty()) {
                    return LiveResult.Unavailable("Story page $safePage has no readable text.")
                }
                val metaMap = StoryMetaCandidate.entries.associate { candidate ->
                    candidate.key to classifyStoryMetaValue(
                        present = meta != null && meta.has(candidate.key),
                        isNull = meta == null || meta.isNull(candidate.key),
                        raw = meta?.opt(candidate.key),
                    )
                }
                if (diagnosticsAllowed && storyPageDiagnostics.enabled) {
                    storyPageDiagnostics.observe(safePage, metaMap)?.let { report ->
                        Log.d("LitAppPageStructure", report.render())
                    }
                }
                val returnedPosition = when (val resolved = resolveStoryPagePosition(metaMap, safePage, totalPages)) {
                    is StoryPagePositionResult.Resolved -> resolved.position
                    StoryPagePositionResult.Missing -> null
                    StoryPagePositionResult.Malformed,
                    StoryPagePositionResult.Conflicting,
                    StoryPagePositionResult.OutOfRange,
                    StoryPagePositionResult.WrongForRequest,
                    -> return LiveResult.Unavailable(resolved.message())
                }
                val problem = validatePageIdentity(
                    requestedSlug = cleanSlug,
                    requestedPage = safePage,
                    expectedPagesCount = totalPages,
                    returnedSlug = submission.slug,
                    returnedPagesCount = totalPages,
                    returnedPosition = returnedPosition,
                    paragraphs = paragraphs,
                )
                if (problem != null) return LiveResult.Unavailable(problem)
                LiveResult.Ok(LiveStoryPage(totalPages, submission, paragraphs, returnedPosition))
            }.getOrElse { LiveResult.Unavailable("Could not read story page.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchSimilarStories(slug: String): LiveResult<List<LiveSubmission>> {
        val cleanSlug = normalizeStorySlug(slug)
        if (cleanSlug.isEmpty()) return LiveResult.NotFound("Requested story or item was not found.")
        val url = "${config.apiV3BaseUrl}stories/$cleanSlug/similar"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val arr = JSONArray(res.value)
                val list = (0 until arr.length()).mapNotNull { idx ->
                    arr.optJSONObject(idx)?.let(LiveSubmission::from)
                }.filter { !it.type.equals("audio", ignoreCase = true) && it.slug != cleanSlug }.distinctBy { it.slug }
                LiveResult.Ok(list)
            }.getOrElse { LiveResult.Unavailable("Could not read similar stories.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchSeriesWorks(seriesId: Int): LiveResult<List<LiveSubmission>> {
        val url = "${config.apiV3BaseUrl}series/$seriesId/works"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val arr = JSONArray(res.value)
                val list = (0 until arr.length()).mapNotNull { idx ->
                    arr.optJSONObject(idx)?.let(LiveSubmission::from)
                }.filter { !it.type.equals("audio", ignoreCase = true) }.distinctBy { it.slug }
                LiveResult.Ok(list)
            }.getOrElse { LiveResult.Unavailable("Could not read series works.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchSeriesMeta(seriesId: Int): LiveResult<LiveSeriesMeta> {
        val url = "${config.apiV3BaseUrl}series/$seriesId"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val root = JSONObject(res.value)
                val dataObj = root.optJSONObject("data") ?: root
                val meta = LiveSeriesMeta.from(dataObj)
                if (meta.id <= 0 && meta.title.isBlank()) {
                    LiveResult.Unavailable("Could not read series details.")
                } else {
                    LiveResult.Ok(meta)
                }
            }.getOrElse { LiveResult.Unavailable("Could not read series details.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchStoryComments(slug: String, page: Int = 1): LiveResult<LivePagedComments> {
        val cleanSlug = normalizeStorySlug(slug)
        if (cleanSlug.isEmpty()) return LiveResult.NotFound("Requested story or item was not found.")
        val safePage = page.coerceAtLeast(1)
        val paramsJson = JSONObject().put("page", safePage).toString()
        val url = "${config.apiV3BaseUrl}stories/$cleanSlug/comments?params=${encodeParam(paramsJson)}"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                LiveResult.Ok(parseStoryCommentsResponse(res.value, safePage))
            }.getOrElse { LiveResult.Unavailable("Could not read comments.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchAuthorProfile(userId: Int): LiveResult<LiveAuthorProfile> {
        val url = "${config.apiV3BaseUrl}authors/$userId"
        return when (val res = executeGet(publicClient, url)) {
            is LiveResult.Ok -> runCatching {
                val trimmed = res.value.trim()
                val obj = if (trimmed.startsWith("[")) {
                    JSONArray(trimmed).optJSONObject(0) ?: return LiveResult.NotFound("Author not found.")
                } else JSONObject(trimmed)
                val rawBio = cleanProfileString(obj.optString("biography"))
                    .ifBlank { obj.optString("bio") }
                LiveResult.Ok(
                    buildLiveAuthorProfile(
                        userId = parseFlexibleInt(obj.opt("id")).takeIf { it > 0 } ?: parseFlexibleInt(obj.opt("userid")),
                        username = obj.optString("username"),
                        bio = rawBio,
                        storiesCount = parseFlexibleInt(obj.opt("stories_count")),
                        seriesCount = parseFlexibleInt(obj.opt("series_count")),
                        submissionsCount = parseFlexibleInt(obj.opt("submissions_count")),
                        followersCount = parseFlexibleInt(obj.opt("followers_count")),
                        followingsCount = parseFlexibleInt(obj.opt("followings_count")),
                        commentsCount = parseFlexibleInt(obj.opt("comments_count")),
                        favoriteStoriesCount = parseFlexibleInt(obj.opt("favorite_stories_count")),
                        joinDate = obj.optString("joindate"),
                        location = obj.optString("location"),
                        homepage = obj.optString("homepage"),
                        userTitle = obj.optString("usertitle"),
                    ),
                )
            }.getOrElse { LiveResult.Unavailable("Could not read author profile.") }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    internal fun authOrigin(): String = authOriginOf(config.authBaseUrl)

    /**
     * H-02 v2 fresh exchange. One isolated attempt performs login then check on the
     * pinned auth origin with exact HTTP 200, strict response/cookie/token checks and
     * clears the temporary cookie jar on every exit. The returned proof is bound to
     * this attempt, origin, generation and credential/session.
     */
    internal fun exchangeFresh(
        username: String,
        password: String,
        attemptToken: FreshAuthAttemptToken,
    ): FreshAuthTransportResult {
        val contract = identityContractAvailability()
        if (!memberSignInAllowed(contract, verifierInstalled = APPROVED_IDENTITY_VERIFIER_INSTALLED)) {
            return FreshAuthTransportResult.Unavailable(
                memberLoginGate(contract, verifierInstalled = APPROVED_IDENTITY_VERIFIER_INSTALLED).explanation,
            )
        }
        val loginName = username.trim()
        if (!areLoginCredentialsWellFormed(loginName, password)) {
            return FreshAuthTransportResult.Rejected("Enter your username and password.")
        }
        val origin = authOrigin()
        if (attemptToken.expectedOrigin != origin) {
            return FreshAuthTransportResult.Failure("Could not verify this sign-in. Try again.")
        }
        val attempt = beginAuthAttempt()
        return try {
            val loginUrl = "${config.authBaseUrl}login"
            val loginHttpUrl = loginUrl.toHttpUrlOrNull()
                ?: return FreshAuthTransportResult.Failure("Could not sign in. Try again.")
            if (!isExactAuthEndpoint(loginHttpUrl, "login")) {
                return FreshAuthTransportResult.Failure("Could not sign in. Try again.")
            }
            val body = JSONObject()
                .put("login", loginName)
                .put("password", password)
                .toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())
            val loginRequest = Request.Builder().url(loginUrl).post(body)
                .header("Accept", "application/json")
                .build()
            when (val loginRes = executeAuthRequest(attempt.client, loginRequest, AuthRequestStage.Login)) {
                is LiveResult.Ok -> when (validateLoginResponseBody(loginRes.value)) {
                    LoginBodyCheck.Accepted -> Unit
                    LoginBodyCheck.ChallengePage -> return FreshAuthTransportResult.ChallengeRequired(
                        verifyUrl = challengeTargetFor(loginHttpUrl),
                        message = "Cloudflare verification required. Tap Verify in app to complete the security check, then retry.",
                    )
                    else -> return FreshAuthTransportResult.Failure("Could not sign in. Try again.")
                }
                is LiveResult.ChallengeRequired -> return FreshAuthTransportResult.ChallengeRequired(
                    verifyUrl = loginRes.verifyUrl,
                    message = loginRes.message,
                )
                is LiveResult.Offline -> return FreshAuthTransportResult.Offline(loginRes.message)
                is LiveResult.Unauthorized -> return FreshAuthTransportResult.Rejected("Invalid username or password.")
                is LiveResult.RateLimited -> return FreshAuthTransportResult.RateLimited(loginRes.message)
                is LiveResult.NotFound -> return FreshAuthTransportResult.Rejected("Invalid username or password.")
                is LiveResult.Unavailable -> return FreshAuthTransportResult.Unavailable(loginRes.message)
            }
            if (classifyAuthCookieContext(attempt.cookies.loadForRequest(config.authBaseUrl), config.authBaseUrl) !=
                AuthCookieContext.SessionCookiePresent
            ) {
                return FreshAuthTransportResult.Failure("Could not establish a sign-in session. Try again.")
            }
            val nowEpochSeconds = System.currentTimeMillis() / 1000L
            val checkUrl = "${config.authBaseUrl}check?timestamp=$nowEpochSeconds"
            val checkHttpUrl = checkUrl.toHttpUrlOrNull()
                ?: return FreshAuthTransportResult.Failure("Could not verify member token.")
            if (!isExactAuthEndpoint(checkHttpUrl, "check")) {
                return FreshAuthTransportResult.Failure("Could not verify member token.")
            }
            val checkRequest = Request.Builder().url(checkUrl).get()
                .header("Accept", "application/json")
                .build()
            val tokenRes = executeAuthRequest(attempt.client, checkRequest, AuthRequestStage.Check)
            val rawToken = when (tokenRes) {
                is LiveResult.Ok -> tokenRes.value
                is LiveResult.ChallengeRequired -> return FreshAuthTransportResult.ChallengeRequired(
                    verifyUrl = tokenRes.verifyUrl,
                    message = tokenRes.message,
                )
                is LiveResult.Offline -> return FreshAuthTransportResult.Offline(tokenRes.message)
                is LiveResult.Unauthorized -> return FreshAuthTransportResult.Rejected("Could not verify member token.")
                is LiveResult.RateLimited -> return FreshAuthTransportResult.RateLimited(tokenRes.message)
                is LiveResult.NotFound -> return FreshAuthTransportResult.Rejected("Could not verify member token.")
                is LiveResult.Unavailable -> return FreshAuthTransportResult.Unavailable(tokenRes.message)
            }
            val session = parseStrictJwtResponse(rawToken, nowEpochSeconds)
                ?: return FreshAuthTransportResult.Rejected("Could not verify member token.")
            if (classifyAuthCookieContext(attempt.cookies.loadForRequest(config.authBaseUrl), config.authBaseUrl) !=
                AuthCookieContext.SessionCookiePresent
            ) {
                return FreshAuthTransportResult.Failure("Could not establish a sign-in session. Try again.")
            }
            val proof = attemptToken.issueFreshProof(session, origin, loginName, password)
            FreshAuthTransportResult.Issued(session, proof)
        } finally {
            // Short-lived login cookies never outlive the attempt, including every exit path.
            attempt.close()
        }
    }

    /**
     * Session-dependent member read for H-02 v2 acceptance and held-session recheck.
     * Uses only the existing Current published-story Activity endpoint with the raw JWT
     * and no caller-selected user ID. A public 200 or local token decode cannot pass.
     */
    internal fun verifyMemberRead(jwt: String): MemberReadAcceptance {
        val token = jwt.trim()
        if (!isStrictJwtTokenFormat(token) ||
            parseStrictJwtResponse(token, System.currentTimeMillis() / 1000L) == null
        ) {
            return MemberReadAcceptance.Rejected(MemberReadIssue.InvalidToken, "Sign in again.")
        }
        val params = "{\"chunked\":1,\"limit\":25}"
        val url = "${config.apiV3BaseUrl}activity/wall?params=${encodeParam(params)}"
        val httpUrl = url.toHttpUrlOrNull()
            ?: return MemberReadAcceptance.Unavailable("Could not verify this session.")
        if (!isExactMemberReadEndpoint(httpUrl)) {
            return MemberReadAcceptance.Rejected(MemberReadIssue.UnexpectedShape, "Could not verify this session.")
        }
        val request = Request.Builder().url(url).get()
            .header("Accept", "application/json")
            .header("Authorization", token)
            .build()
        val client = authRecoveryClient(publicClient)
        return when (val res = executeRequest(
            client,
            request,
            requireExactOk = true,
            authStage = AuthRequestStage.MemberRestore,
        )) {
            is LiveResult.Ok -> when (val check = validateActivityWallBody(res.value)) {
                is ActivityWallBodyResult.Valid -> MemberReadAcceptance.Accepted(check.dataCount)
                is ActivityWallBodyResult.Rejected -> when (check.reason) {
                    ActivityWallRejection.ChallengePage -> MemberReadAcceptance.Challenge(
                        verifyUrl = challengeTargetFor(httpUrl),
                        message = "Cloudflare verification required. Tap Verify in app to complete the security check, then retry.",
                    )
                    ActivityWallRejection.GuestFallback -> MemberReadAcceptance.Rejected(
                        MemberReadIssue.GuestFallback,
                        "Sign in required or session expired.",
                    )
                    else -> MemberReadAcceptance.Rejected(
                        MemberReadIssue.UnexpectedShape,
                        "Could not verify this session. Sign in again.",
                    )
                }
            }
            is LiveResult.ChallengeRequired -> MemberReadAcceptance.Challenge(res.verifyUrl, res.message)
            is LiveResult.Offline -> MemberReadAcceptance.Offline(res.message)
            is LiveResult.Unauthorized -> MemberReadAcceptance.Unauthorized(res.message)
            is LiveResult.RateLimited -> MemberReadAcceptance.RateLimited(res.message)
            is LiveResult.NotFound -> MemberReadAcceptance.Unavailable("Could not verify this session.")
            is LiveResult.Unavailable -> MemberReadAcceptance.Unavailable(res.message)
        }
    }

    fun logout(jwt: String): RemoteLogoutStatus {
        val plan = logoutTransportPlan()
        val url = "${config.authBaseUrl}session/logout"
        val body = "{}".toRequestBody("application/json; charset=utf-8".toMediaType())
        val res = try {
            executePost(plan.client, url, body, jwt, authStage = AuthRequestStage.Logout)
        } finally {
            plan.cookiesToClearAfter?.clear()
        }
        val outcome = when (res) {
            is LiveResult.Ok -> RemoteLogoutHttpOutcome.Ok
            is LiveResult.Unauthorized -> RemoteLogoutHttpOutcome.Unauthorized
            is LiveResult.ChallengeRequired -> RemoteLogoutHttpOutcome.Challenge
            is LiveResult.Offline -> RemoteLogoutHttpOutcome.Offline
            is LiveResult.RateLimited -> RemoteLogoutHttpOutcome.RateLimited
            is LiveResult.NotFound -> RemoteLogoutHttpOutcome.NotFound
            is LiveResult.Unavailable -> RemoteLogoutHttpOutcome.Unavailable
        }
        return classifyRemoteLogoutStatus(outcome)
    }

    fun fetchActivity(
        jwt: String,
        archived: Boolean,
        lastId: String? = null,
        limit: Int = 25,
    ): LiveResult<LiveActivityPage> {
        val params = JSONObject().put("chunked", 1).put("limit", limit.coerceIn(1, 50))
        if (!lastId.isNullOrBlank()) params.put("last_id", lastId.toLongOrNull() ?: lastId)
        val path = if (archived) "activity/old/wall" else "activity/wall"
        val url = "${config.apiV3BaseUrl}$path?params=${encodeParam(params.toString())}"
        return when (val res = executeGet(publicClient, url, jwt)) {
            is LiveResult.Ok -> {
                if (validateActivityWallBody(res.value) !is ActivityWallBodyResult.Valid) {
                    return LiveResult.Unavailable("Could not read activity feed.")
                }
                runCatching {
                    val json = JSONObject(res.value)
                    val arr = json.optJSONArray("data") ?: JSONArray()
                    val rawIds = (0 until arr.length()).mapNotNull { idx ->
                        arr.optJSONObject(idx)?.opt("id")?.toString()?.takeIf { it.isNotBlank() }
                    }
                    val out = (0 until arr.length()).mapNotNull { idx ->
                        val row = arr.optJSONObject(idx) ?: return@mapNotNull null
                        if (row.optString("action") != "published-story") return@mapNotNull null
                        val what = row.optJSONObject("what") ?: return@mapNotNull null
                        val who = row.optJSONObject("who")
                        val sub = LiveSubmission.from(what)
                        if (sub.type.equals("audio", ignoreCase = true)) return@mapNotNull null
                        LiveActivityRow(
                            id = row.opt("id")?.toString() ?: sub.id.toString(),
                            timestampSec = row.optLong("when", 0L),
                            actorName = who?.optString("username").orEmpty().ifBlank { sub.authorName },
                            submission = sub,
                        )
                    }
                    LiveResult.Ok(
                        LiveActivityPage(
                            rows = out,
                            nextCursor = rawIds.lastOrNull(),
                            rawCount = arr.length(),
                        ),
                    )
                }.getOrElse { LiveResult.Unavailable("Could not read activity feed.") }
            }
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchUserLists(jwt: String, userId: Long): LiveResult<List<LiveUserList>> {
        val url = "${config.apiV3BaseUrl}users/$userId/lists"
        return when (val res = executeGet(publicClient, url, jwt)) {
            is LiveResult.Ok -> decodeUserListsBody(res.value)
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    fun fetchUserListItems(
        jwt: String,
        userId: Long,
        listUrl: String,
        query: String = "",
        page: Int = 1,
        expectedListId: Int = 0,
    ): LiveResult<LiveUserListContents> {
        val params = JSONObject()
            .put("s", query.trim())
            .put("page", page.coerceAtLeast(1).toString())
            .put("sort", "dateadd")
        val safeListUrl = normalizeMemberListSlugForList(listUrl)
        if (safeListUrl.isEmpty() || expectedListId <= 0) {
            return LiveResult.Unavailable("Could not read list entries.")
        }
        val url = "${config.apiV3BaseUrl}users/$userId/lists/$safeListUrl?params=${encodeParam(params.toString())}"
        return when (val res = executeGet(publicClient, url, jwt)) {
            is LiveResult.Ok -> decodeUserListItemsBody(res.value, expectedListId, safeListUrl, page)
            is LiveResult.ChallengeRequired -> res
            is LiveResult.Offline -> res
            is LiveResult.Unauthorized -> res
            is LiveResult.RateLimited -> res
            is LiveResult.NotFound -> res
            is LiveResult.Unavailable -> res
        }
    }

    private fun executeGet(client: OkHttpClient, url: String, jwt: String? = null): LiveResult<String> {
        val builder = Request.Builder().url(url).get()
            .header("Accept", "application/json")
        if (!jwt.isNullOrBlank()) builder.header("Authorization", jwt)
        return executeRequest(client, builder.build())
    }

    private fun executePost(
        client: OkHttpClient,
        url: String,
        body: okhttp3.RequestBody,
        jwt: String? = null,
        authStage: AuthRequestStage? = null,
    ): LiveResult<String> {
        val builder = Request.Builder().url(url).post(body)
            .header("Accept", "application/json")
        if (!jwt.isNullOrBlank()) builder.header("Authorization", jwt)
        return executeRequest(client, builder.build(), authStage = authStage)
    }

    private fun executeAuthRequest(
        client: OkHttpClient,
        request: Request,
        stage: AuthRequestStage,
    ): LiveResult<String> {
        if (!isExactPinnedOrigin(request.url, config.authBaseUrl)) {
            return LiveResult.Unavailable("Blocked unpinned origin.")
        }
        return executeRequest(
            client = client,
            request = request,
            requireExactOk = true,
            maxResponseBytes = MAX_AUTH_RESPONSE_BYTES,
            authStage = stage,
        )
    }

    private fun isExactPinnedOrigin(url: HttpUrl, base: HttpUrl): Boolean =
        EndpointConfig.isPinnedOrigin(url) &&
            EndpointConfig.isPinnedOrigin(base) &&
            url.host == base.host &&
            url.port == base.port

    private fun isExactAuthEndpoint(url: HttpUrl, endpoint: String): Boolean {
        if (!isExactPinnedOrigin(url, config.authBaseUrl)) return false
        val basePath = config.authBaseUrl.encodedPath.trimEnd('/')
        val expectedPath = if (endpoint == "login") {
            if (basePath.isEmpty()) "/login" else "$basePath/login"
        } else {
            if (basePath.isEmpty()) "/$endpoint" else "$basePath/$endpoint"
        }
        if (url.encodedPath != expectedPath) return false
        return if (endpoint == "login") {
            url.query == null
        } else {
            url.queryParameterNames == setOf("timestamp") &&
                url.queryParameter("timestamp")?.toLongOrNull() != null
        }
    }

    private fun isExactMemberReadEndpoint(url: HttpUrl): Boolean {
        if (!isExactPinnedOrigin(url, config.apiV3BaseUrl)) return false
        val basePath = config.apiV3BaseUrl.encodedPath.trimEnd('/')
        val expectedPath = if (basePath.isEmpty()) "/activity/wall" else "$basePath/activity/wall"
        return url.encodedPath == expectedPath &&
            url.queryParameterNames == setOf("params")
    }

    private fun challengeTargetFor(url: HttpUrl): String =
        if (isExactPinnedOrigin(url, config.authBaseUrl)) {
            "${authOriginOf(config.authBaseUrl)}/"
        } else {
            config.siteOrigin.toString()
        }

    private fun executeRequest(
        client: OkHttpClient,
        request: Request,
        requireExactOk: Boolean = false,
        maxResponseBytes: Int = MAX_RESPONSE_BYTES,
        authStage: AuthRequestStage? = null,
    ): LiveResult<String> {
        if (!isPinnedOrigin(request.url)) {
            return LiveResult.Unavailable("Blocked unpinned origin.")
        }
        val taggedRequest = if (authStage != null) {
            request.newBuilder().tag(AuthReplayGuard::class.java, AuthReplayGuard(authStage)).build()
        } else {
            request
        }
        return try {
            client.newCall(taggedRequest).execute().use { response ->
                val code = response.code
                val cfMitigated = response.header("Cf-Mitigated")?.trim().orEmpty()
                val rawBody = readBoundedString(response.body, maxResponseBytes)
                val challengeTarget = challengeTargetFor(request.url)
                if (cfMitigated.equals("challenge", ignoreCase = true) ||
                    (code in listOf(403, 503) && looksLikeCloudflareChallenge(rawBody))
                ) {
                    return LiveResult.ChallengeRequired(
                        verifyUrl = challengeTarget,
                        message = "Cloudflare verification required. Tap Verify in app to complete the security check, then retry.",
                    )
                }
                val success = code == 200 || (!requireExactOk && code in 200..299)
                when {
                    success -> rawBody?.let { LiveResult.Ok(it) }
                        ?: LiveResult.Unavailable("Response exceeded size limit.")
                    code == 401 -> LiveResult.Unauthorized("Sign in required or session expired.")
                    code == 403 -> LiveResult.ChallengeRequired(
                        verifyUrl = challengeTarget,
                        message = "Access denied or Cloudflare verification required (HTTP 403).",
                    )
                    code == 404 -> LiveResult.NotFound("Requested story or item was not found.")
                    code == 429 -> LiveResult.RateLimited("Too many requests. Please wait a moment and retry.")
                    else -> LiveResult.Unavailable("Literotica returned HTTP $code.")
                }
            }
        } catch (error: IOException) {
            val message = authStage?.let { stage ->
                authNetworkMessage(stage, classifyAuthNetworkFailure(error))
            } ?: "Could not reach Literotica. Check your connection and retry."
            LiveResult.Offline(message)
        }
    }

    private fun isPinnedOrigin(url: HttpUrl): Boolean = EndpointConfig.isPinnedOrigin(url) &&
        (url.host == config.apiV3BaseUrl.host ||
            url.host == config.apiV1BaseUrl.host ||
            url.host == config.authBaseUrl.host ||
            url.host == config.siteOrigin.host)

    private fun readBoundedString(body: okhttp3.ResponseBody?, maxBytes: Int = MAX_RESPONSE_BYTES): String? {
        body ?: return ""
        val contentLength = body.contentLength()
        if (contentLength > maxBytes) return null
        val stream = body.byteStream()
        val buf = ByteArray(8192)
        val out = ByteArrayOutputStream()
        while (true) {
            val count = stream.read(buf, 0, minOf(buf.size, maxBytes - out.size() + 1))
            if (count == -1) break
            if (out.size() + count > maxBytes) return null
            out.write(buf, 0, count)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun encodeParam(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    companion object {
        private const val MAX_RESPONSE_BYTES = 4 * 1024 * 1024
        internal const val POPULAR_PAGE_SIZE = 10
        internal const val NEW_STORIES_PAGE_SIZE = 10
        internal const val AUTHORS_PAGE_SIZE = 50
        internal const val MAX_STORY_PAGES = 200

        internal fun normalizeStorySlug(raw: String): String {
            val slug = raw.trim().trim('/')
            return if (isSafeStorySlug(slug)) slug else ""
        }

        internal fun validateStoryPageCount(pagesCount: Int?): Boolean =
            pagesCount != null && pagesCount in 1..MAX_STORY_PAGES

        internal val supportedAuthorTopPeriods = listOf(
            LivePeriod.Today,
            LivePeriod.Week,
            LivePeriod.Month,
            LivePeriod.Year,
        )

        internal fun computePagedTotalPages(total: Int, pageSize: Int): Int =
            if (total > 0 && pageSize > 0) (total + pageSize - 1) / pageSize else 1

        internal fun isAuthorSearchQueryValid(query: String): Boolean = query.isNotBlank()

        internal fun parsePopularStoriesResponse(raw: String, page: Int): LivePagedSubmissions {
            val json = JSONObject(raw)
            val meta = json.optJSONObject("meta")
            val total = parseFlexibleInt(meta?.opt("submissions_count"))
            val totalPages = computePagedTotalPages(total, POPULAR_PAGE_SIZE)
            val arr = json.optJSONArray("submissions") ?: JSONArray()
            val items = (0 until arr.length()).mapNotNull { idx ->
                arr.optJSONObject(idx)?.let(LiveSubmission::from)
            }.filter { !it.type.equals("audio", ignoreCase = true) }.distinctBy { it.workId }
            return LivePagedSubmissions(
                items = items,
                page = page.coerceAtLeast(1),
                totalPages = totalPages,
                total = total,
            )
        }

        internal fun buildNewStoriesPage(
            submissions: List<LiveSubmission>,
            requestedPage: Int,
            totalCount: Int,
            pageSize: Int = NEW_STORIES_PAGE_SIZE,
        ): LivePagedSubmissions {
            val total = totalCount.coerceAtLeast(0)
            val totalPages = computePagedTotalPages(total, pageSize)
            val items = submissions.filter { !it.type.equals("audio", ignoreCase = true) }.distinctBy { it.workId }
            return LivePagedSubmissions(
                items = items,
                page = requestedPage.coerceIn(1, totalPages),
                totalPages = totalPages,
                total = total,
            )
        }

        internal fun parseNewStoriesResponse(raw: String, page: Int): LivePagedSubmissions {
            val json = JSONObject(raw)
            val total = parseFlexibleInt(json.optJSONObject("meta")?.opt("submissions_count"))
            val arr = json.optJSONArray("submissions") ?: JSONArray()
            val submissions = (0 until arr.length()).mapNotNull { idx ->
                arr.optJSONObject(idx)?.let(LiveSubmission::from)
            }
            return buildNewStoriesPage(submissions, page, total)
        }

        internal fun parseStoryCommentsResponse(raw: String, requestedPage: Int = 1): LivePagedComments {
            val json = JSONObject(raw)
            val meta = json.optJSONObject("meta")
            val page = parseFlexibleInt(meta?.opt("current_page")).takeIf { it > 0 }
                ?: requestedPage.coerceAtLeast(1)
            val lastPage = parseFlexibleInt(meta?.opt("last_page")).coerceAtLeast(1)
            val total = parseFlexibleInt(meta?.opt("total")).coerceAtLeast(0)
            val perPage = parseFlexibleInt(meta?.opt("per_page")).coerceAtLeast(0)
            val arr = json.optJSONArray("data") ?: JSONArray()
            val items = (0 until arr.length()).mapNotNull { idx ->
                arr.optJSONObject(idx)?.let(LiveComment::from)
            }.distinctBy { it.id }
            return LivePagedComments(
                items = items,
                page = page,
                lastPage = lastPage,
                total = total,
                perPage = perPage,
            )
        }

        internal fun validatePageJump(raw: String, totalPages: Int): Int? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.length > 9) return null
            if (!trimmed.all { it in '0'..'9' }) return null
            val page = trimmed.toIntOrNull() ?: return null
            val maxPage = totalPages.coerceAtLeast(1)
            return page.takeIf { it in 1..maxPage }
        }

        internal fun stepPage(current: Int, delta: Int, totalPages: Int): Int {
            val maxPage = totalPages.coerceAtLeast(1)
            return (current.toLong() + delta.toLong()).coerceIn(1L, maxPage.toLong()).toInt()
        }

        private fun looksLikeCloudflareChallenge(body: String?): Boolean {
            if (body.isNullOrBlank()) return false
            return body.contains("cf-browser-verification", ignoreCase = true) ||
                body.contains("challenge-platform", ignoreCase = true) ||
                body.contains("Just a moment", ignoreCase = true) ||
                body.contains("__cf_chl_", ignoreCase = true)
        }

        internal fun parseJwtSession(
            jwt: String,
            nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
        ): MemberSession? {
            val trimmed = jwt.trim()
            if (trimmed.isEmpty()) return null
            if (!isStrictJwtTokenFormat(trimmed)) return null
            val parts = trimmed.split('.')
            val expectedParts = 3
            if (parts.size != expectedParts) return null
            return runCatching {
                val payloadBytes = Base64.getUrlDecoder().decode(parts[1])
                val claims = JwtClaimParser.parseFlatObject(String(payloadBytes, Charsets.UTF_8))
                    ?: return null
                val userId = numericClaim(claims["sub"]) ?: return null
                if (userId <= 0L) return null
                for (alias in listOf("userid", "user_id", "uid")) {
                    if (claims.containsKey(alias)) {
                        val aliasId = numericClaim(claims[alias]) ?: return null
                        if (aliasId != userId) return null
                    }
                }
                val exp = numericClaim(claims["exp"]) ?: return null
                if (exp <= 0L || nowEpochSeconds >= exp) return null
                val name = (claims["username"] as? String).orEmpty().trim().ifBlank {
                    (claims["name"] as? String).orEmpty().trim()
                }
                // H-02: claims are decoded labels, not independent identity confirmation.
                MemberSession(trimmed, userId, name, exp)
            }.getOrNull()
        }

        private fun numericClaim(raw: Any?): Long? = when (raw) {
            is Long -> raw
            is Int -> raw.toLong()
            is Number -> raw.toDouble()
                .takeIf { it.isFinite() && it == Math.floor(it) }
                ?.toLong()
            is String -> raw.trim().toLongOrNull()
            else -> null
        }

        internal fun readableStoryPageText(raw: Any?): String? = raw as? String

        internal fun parseStoryPageText(raw: String): List<String> {
            if (raw.isBlank()) return emptyList()
            val normalized = raw
                .replace("\r\n", "\n")
                .replace(Regex("(?i)<br\\s*/?>"), "\n")
                .replace(Regex("(?i)</(p|div|h[1-6]|li|blockquote)>"), "\n\n")
                .replace(Regex("(?i)<(p|div|h[1-6]|li|blockquote)(\\s[^>]*)?>"), "")
            return normalized
                .split(Regex("\n{2,}"))
                .map { stripHtml(it).trim() }
                .filter { it.isNotEmpty() }
        }

        internal fun stripHtml(raw: String): String {
            if (raw.isBlank()) return ""
            val noTags = raw.replace(Regex("<[^>]+>"), "")
            return decodeEntities(noTags).replace(Regex("[ \t]+"), " ").trim()
        }

        private fun decodeEntities(input: String): String {
            var out = input
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&ldquo;", "\"")
                .replace("&rdquo;", "\"")
                .replace("&lsquo;", "'")
                .replace("&rsquo;", "'")
                .replace("&hellip;", "...")
                .replace("&mdash;", ", ")
                .replace("&ndash;", "-")
            out = Regex("&#(\\d+);").replace(out) { m ->
                m.groupValues[1].toIntOrNull()?.let { code ->
                    runCatching { String(Character.toChars(code)) }.getOrNull()
                } ?: m.value
            }
            out = Regex("&#x([0-9a-fA-F]+);").replace(out) { m ->
                m.groupValues[1].toIntOrNull(16)?.let { code ->
                    runCatching { String(Character.toChars(code)) }.getOrNull()
                } ?: m.value
            }
            return out
        }
    }
}

private fun jsonValueToPlain(value: Any?): Any? = when (value) {
    null, JSONObject.NULL -> null
    is JSONObject -> LinkedHashMap<String, Any?>().also { out ->
        val keys = value.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            out[key] = jsonValueToPlain(value.opt(key))
        }
    }
    is JSONArray -> (0 until value.length()).map { idx -> jsonValueToPlain(value.opt(idx)) }
    is Map<*, *> -> LinkedHashMap<String, Any?>().also { out ->
        for ((key, entry) in value) {
            if (key is String) out[key] = jsonValueToPlain(entry)
        }
    }
    is List<*> -> value.map { jsonValueToPlain(it) }
    else -> value
}

private fun plainToJsonObject(map: Map<String, Any?>): JSONObject {
    val obj = JSONObject()
    for ((key, value) in map) obj.put(key, plainToJsonValue(value))
    return obj
}

private fun plainToJsonValue(value: Any?): Any? = when (value) {
    null -> JSONObject.NULL
    is Map<*, *> -> JSONObject().also { obj ->
        for ((key, entry) in value) {
            if (key is String) obj.put(key, plainToJsonValue(entry))
        }
    }
    is List<*> -> JSONArray().also { arr -> value.forEach { arr.put(plainToJsonValue(it)) } }
    else -> value
}

/** Production decoder for the user-lists index JSON; shared with credential-free host tests. */
internal fun decodeUserListsBody(raw: String): LiveResult<List<LiveUserList>> = runCatching {
    val arr = JSONArray(raw)
    val out = (0 until arr.length()).mapNotNull { idx ->
        val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
        val plain = jsonValueToPlain(obj) as? Map<*, *> ?: return@mapNotNull null
        val map = plain.entries.associate { (k, v) -> k.toString() to v }
        decodeUserListIndexEntry(map)
    }
    LiveResult.Ok(out)
}.getOrElse { LiveResult.Unavailable("Could not read website lists.") }

/** Production decoder for the user-list detail JSON; shared with credential-free host tests. */
internal fun decodeUserListItemsBody(
    raw: String,
    expectedListId: Int,
    requestedSlug: String,
    requestedPage: Int,
): LiveResult<LiveUserListContents> = runCatching {
    val json = JSONObject(raw)
    val plain = jsonValueToPlain(json) as? Map<*, *>
        ?: return@runCatching LiveResult.Unavailable("Could not read list entries.")
    val map = plain.entries.associate { (k, v) -> k.toString() to v }
    when (val decoded = decodeUserListContents(
        payload = map,
        requestedListId = expectedListId,
        requestedSlug = requestedSlug,
        requestedPage = requestedPage,
        storyDecoder = { itemMap ->
            runCatching { LiveSubmission.from(plainToJsonObject(itemMap)) }.getOrNull()
        },
    )) {
        is UserListDecodeResult.Ok -> LiveResult.Ok(decoded.contents)
        is UserListDecodeResult.Failure -> LiveResult.Unavailable(
            when (decoded.reason) {
                UserListDecodeFailure.MissingList -> "Could not read list identity."
                UserListDecodeFailure.IdentityMismatch -> "List details did not match the selected list."
                UserListDecodeFailure.MissingWorks,
                UserListDecodeFailure.MissingWorksData,
                UserListDecodeFailure.MalformedMetadata,
                -> "Could not read list entries."
            },
        )
    }
}.getOrElse { LiveResult.Unavailable("Could not read list entries.") }
