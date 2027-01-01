package com.litapp.core

import com.litapp.data.Work
import java.net.URI
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

sealed interface LiveResult<out T> {
    data class Ok<T>(val value: T) : LiveResult<T>
    data class ChallengeRequired(val verifyUrl: String, val message: String) : LiveResult<Nothing>
    data class Offline(val message: String) : LiveResult<Nothing>
    data class Unauthorized(val message: String) : LiveResult<Nothing>
    data class RateLimited(val message: String) : LiveResult<Nothing>
    data class NotFound(val message: String) : LiveResult<Nothing>
    data class Unavailable(val message: String) : LiveResult<Nothing>
}

enum class LivePeriod(val apiValue: String, val label: String) {
    Today("today", "Today"),
    Week("week", "Week"),
    Month("month", "Month"),
    Year("year", "Year"),
    All("all", "All time"),
}

enum class LitLanguage(
    val id: Int,
    val nativeName: String,
    val englishName: String,
    val code: String,
) {
    English(1, "English", "English", "EN"),
    Spanish(2, "Español", "Spanish", "ES"),
    German(3, "Deutsch", "German", "DE"),
    French(4, "Français", "French", "FR"),
    Dutch(5, "Nederlands", "Dutch", "NL"),
    Italian(6, "Italiano", "Italian", "IT"),
    Romanian(7, "Română", "Romanian", "RO"),
    Portuguese(8, "Português", "Portuguese", "PT");

    companion object {
        fun fromId(id: Int?): LitLanguage =
            entries.firstOrNull { it.id == id } ?: English
    }
}

data class LiveCategory(
    val id: Int,
    val name: String,
    val pageUrl: String,
    val submissionCount: Int,
    val type: String,
)

data class LiveTag(
    val id: Int,
    val tag: String,
    val count: Int,
    val isBanned: Int,
)

data class LiveTagsResult(
    val tags: List<LiveTag>,
    val availablePeriods: Set<LivePeriod> = LivePeriod.entries.toSet(),
)

data class LiveSeriesItem(
    val id: Int,
    val title: String,
    val slug: String,
)

data class LiveSeriesInfo(
    val id: Int,
    val title: String,
    val url: String,
    val order: List<Int>,
    val items: List<LiveSeriesItem> = emptyList(),
) {
    val partCount: Int get() = if (order.isNotEmpty()) order.size else items.size

    fun partNumberFor(submissionId: Int): Int? {
        val orderIndex = order.indexOf(submissionId)
        if (orderIndex >= 0) return orderIndex + 1
        val itemIndex = items.indexOfFirst { it.id == submissionId }
        return if (itemIndex >= 0) itemIndex + 1 else null
    }

    fun nextPart(submissionId: Int): LiveSeriesItem? {
        if (order.isNotEmpty()) {
            val index = order.indexOf(submissionId)
            if (index < 0) return null
            val nextId = order.getOrNull(index + 1) ?: return null
            return items.firstOrNull { it.id == nextId }
        }
        val index = items.indexOfFirst { it.id == submissionId }
        if (index < 0) return null
        return items.getOrNull(index + 1)
    }
}

data class LiveSeriesMeta(
    val id: Int,
    val title: String,
    val description: String,
    val state: String,
    val createdAt: String,
    val modifiedAt: String,
    val viewCount: Int,
    val commentsCount: Int,
    val favoritesCount: Int,
    val listsCount: Int,
    val workCount: Int,
) {
    val statusLabel: String get() = seriesStateLabel(state)

    companion object {
        fun from(json: JSONObject): LiveSeriesMeta {
            val obj = json.optJSONObject("data") ?: json
            return buildLiveSeriesMeta(
                id = parseFlexibleInt(obj.opt("id")),
                title = obj.optString("title"),
                description = obj.optString("description"),
                state = obj.optString("state"),
                createdAt = obj.optString("created_at"),
                modifiedAt = obj.optString("modified_at"),
                viewCount = obj.opt("view_count"),
                commentsCount = obj.opt("comments_count"),
                favoritesCount = obj.opt("favorites_count"),
                listsCount = obj.opt("lists_count"),
                workCount = obj.opt("work_count"),
            )
        }
    }
}

internal fun seriesStateLabel(state: String?): String =
    if (state?.trim().equals("in_progress", ignoreCase = true)) "Active" else "Complete"

private fun cleanSeriesString(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed.equals("null", ignoreCase = true)) "" else trimmed
}

internal fun buildLiveSeriesMeta(
    id: Int,
    title: String?,
    description: String?,
    state: String?,
    createdAt: String?,
    modifiedAt: String?,
    viewCount: Any?,
    commentsCount: Any?,
    favoritesCount: Any?,
    listsCount: Any?,
    workCount: Any?,
): LiveSeriesMeta = LiveSeriesMeta(
    id = id,
    title = cleanSeriesString(title),
    description = LiteroticaApiClient.stripHtml(cleanSeriesString(description)),
    state = cleanSeriesString(state),
    createdAt = cleanSeriesString(createdAt),
    modifiedAt = cleanSeriesString(modifiedAt),
    viewCount = parseFlexibleInt(viewCount).coerceAtLeast(0),
    commentsCount = parseFlexibleInt(commentsCount).coerceAtLeast(0),
    favoritesCount = parseFlexibleInt(favoritesCount).coerceAtLeast(0),
    listsCount = parseFlexibleInt(listsCount).coerceAtLeast(0),
    workCount = parseFlexibleInt(workCount).coerceAtLeast(0),
)

private val SERIES_DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val SERIES_LIVE_DATE_FORMATTER = DateTimeFormatter.ofPattern("M/d/yyyy H:mm[:ss]", Locale.US)

internal fun formatSeriesDate(raw: String?, zone: ZoneId = ZoneId.systemDefault()): String {
    val trimmed = cleanSeriesString(raw)
    if (trimmed.isEmpty()) return ""
    val zoned = runCatching { Instant.parse(trimmed).atZone(zone) }.getOrNull()
        ?: runCatching {
            LocalDateTime.parse(trimmed, SERIES_LIVE_DATE_FORMATTER).atZone(zone)
        }.getOrNull()
        ?: return trimmed
    return zoned.format(SERIES_DATE_FORMATTER)
}

data class LiveAuthorProfile(
    val userId: Int,
    val username: String,
    val bio: String,
    val storiesCount: Int,
    val seriesCount: Int,
    val followersCount: Int = 0,
    val submissionsCount: Int = 0,
    val followingsCount: Int = 0,
    val commentsCount: Int = 0,
    val favoriteStoriesCount: Int = 0,
    val joinDate: String = "",
    val location: String = "",
    val homepage: String = "",
    val userTitle: String = "",
)

internal fun cleanProfileString(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed.equals("null", ignoreCase = true)) "" else trimmed
}

private fun cleanAuthorString(raw: String?): String = cleanProfileString(raw)

internal fun buildLiveAuthorProfile(
    userId: Int,
    username: String?,
    bio: String?,
    storiesCount: Int,
    seriesCount: Int,
    submissionsCount: Int,
    followersCount: Int,
    followingsCount: Int,
    commentsCount: Int,
    favoriteStoriesCount: Int,
    joinDate: String?,
    location: String?,
    homepage: String?,
    userTitle: String?,
): LiveAuthorProfile {
    val safeStories = storiesCount.coerceAtLeast(0)
    val safeSubmissions = submissionsCount.coerceAtLeast(0)
    return LiveAuthorProfile(
        userId = userId,
        username = cleanProfileString(username),
        bio = LiteroticaApiClient.stripHtml(cleanProfileString(bio)),
        storiesCount = safeStories.takeIf { it > 0 } ?: safeSubmissions,
        seriesCount = seriesCount.coerceAtLeast(0),
        followersCount = followersCount.coerceAtLeast(0),
        submissionsCount = safeSubmissions,
        followingsCount = followingsCount.coerceAtLeast(0),
        commentsCount = commentsCount.coerceAtLeast(0),
        favoriteStoriesCount = favoriteStoriesCount.coerceAtLeast(0),
        joinDate = cleanProfileString(joinDate),
        location = cleanProfileString(location),
        homepage = cleanProfileString(homepage),
        userTitle = cleanProfileString(userTitle),
    )
}

internal fun sanitizeExternalHomepage(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return null
    if (trimmed.any { it.isWhitespace() }) return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    if (uri.host.isNullOrBlank()) return null
    return trimmed
}

private fun encodeAuthorPathSegment(username: String): String? {
    val trimmed = username.trim()
    if (trimmed.isEmpty()) return null
    return URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20")
}

internal fun authorContactUrl(username: String): String? {
    val encoded = encodeAuthorPathSegment(username) ?: return null
    return "https://www.literotica.com/authors/$encoded"
}

internal fun authorFavoritesUrl(username: String): String? {
    val contact = authorContactUrl(username) ?: return null
    return "$contact/favorites"
}

internal fun authorProfileStats(profile: LiveAuthorProfile): List<Pair<String, Int>> = buildList {
    val submissions = profile.submissionsCount.takeIf { it > 0 } ?: profile.storiesCount
    if (submissions > 0) add("Submissions" to submissions)
    if (profile.followersCount > 0) add("Followers" to profile.followersCount)
    if (profile.followingsCount > 0) add("Following" to profile.followingsCount)
    if (profile.commentsCount > 0) add("Comments" to profile.commentsCount)
    if (profile.favoriteStoriesCount > 0) add("Fav stories" to profile.favoriteStoriesCount)
}

internal fun buildAuthorDirectoryItem(
    userId: Int,
    username: String?,
    userTitle: String?,
    bio: String?,
    storiesCount: Int,
    followersCount: Int,
    favoriteStoriesCount: Int,
    joinDate: String?,
    lastUpdate: String?,
): LiveAuthorDirectoryItem = LiveAuthorDirectoryItem(
    userId = userId,
    username = cleanAuthorString(username),
    userTitle = cleanAuthorString(userTitle),
    bio = cleanAuthorString(bio),
    storiesCount = storiesCount.coerceAtLeast(0),
    followersCount = followersCount.coerceAtLeast(0),
    favoriteStoriesCount = favoriteStoriesCount.coerceAtLeast(0),
    joinDate = cleanAuthorString(joinDate),
    lastUpdate = cleanAuthorString(lastUpdate),
)

internal fun normalizeRandomAuthors(items: List<LiveAuthorDirectoryItem>): List<LiveAuthorDirectoryItem> {
    val seen = mutableSetOf<Any>()
    val out = mutableListOf<LiveAuthorDirectoryItem>()
    items.forEach { item ->
        val name = item.username.trim()
        if (name.isEmpty()) return@forEach
        val cleaned = if (name != item.username) item.copy(username = name) else item
        val key: Any = cleaned.userId.takeIf { it > 0 } ?: name.lowercase(Locale.US)
        if (seen.add(key)) out.add(cleaned)
    }
    return out
}

internal fun formatCompactCount(count: Int): String {
    if (count <= 0) return "0"
    if (count < 1_000) return count.toString()
    if (count < 999_950) {
        val thousands = String.format(Locale.US, "%.1f", count / 1_000.0).removeSuffix(".0")
        return "${thousands}k"
    }
    val millions = String.format(Locale.US, "%.1f", count / 1_000_000.0).removeSuffix(".0")
    return "${millions}m"
}

data class LiveAuthorDirectoryItem(
    val userId: Int,
    val username: String,
    val userTitle: String,
    val bio: String,
    val storiesCount: Int,
    val followersCount: Int,
    val favoriteStoriesCount: Int,
    val joinDate: String,
    val lastUpdate: String,
) {
    companion object {
        fun from(json: JSONObject): LiveAuthorDirectoryItem {
            val uid = parseFlexibleInt(json.opt("userid")).takeIf { it > 0 }
                ?: parseFlexibleInt(json.opt("id"))
            val bioText = json.optString("bio").takeIf { it.isNotBlank() && it != "null" }
                ?: json.optString("biography").takeIf { it.isNotBlank() && it != "null" }
                ?: ""
            val stories = parseFlexibleInt(json.opt("stories_count")).takeIf { it > 0 }
                ?: parseFlexibleInt(json.opt("stories_and_series_count")).takeIf { it > 0 }
                ?: parseFlexibleInt(json.opt("submissions_count"))
            return buildAuthorDirectoryItem(
                userId = uid,
                username = json.optString("username"),
                userTitle = json.optString("usertitle"),
                bio = bioText,
                storiesCount = stories,
                followersCount = parseFlexibleInt(json.opt("followers_count")),
                favoriteStoriesCount = parseFlexibleInt(json.opt("favorite_stories_count")),
                joinDate = json.optString("joindate"),
                lastUpdate = json.optString("last_update"),
            )
        }
    }
}

data class LivePagedAuthors(
    val items: List<LiveAuthorDirectoryItem>,
    val page: Int,
    val totalPages: Int,
    val total: Int,
)

/** Strict tri-state download permission: only an explicit affirmative value allows saving. */
enum class DownloadPermission {
    Allowed,
    Denied,
    Unknown,
}

internal fun parseDownloadPermission(value: Any?): DownloadPermission = when (value) {
    is Boolean -> if (value) DownloadPermission.Allowed else DownloadPermission.Denied
    is Number -> {
        val number = value.toDouble()
        when {
            !number.isFinite() -> DownloadPermission.Unknown
            number == 1.0 -> DownloadPermission.Allowed
            number == 0.0 -> DownloadPermission.Denied
            else -> DownloadPermission.Unknown
        }
    }
    is String -> when (value.trim().lowercase()) {
        "1", "true", "yes" -> DownloadPermission.Allowed
        "0", "false", "no" -> DownloadPermission.Denied
        else -> DownloadPermission.Unknown
    }
    else -> DownloadPermission.Unknown
}

internal fun downloadEligibilityFor(permission: DownloadPermission): DownloadEligibility = when (permission) {
    DownloadPermission.Allowed -> DownloadEligibility.KnownAllowed
    DownloadPermission.Denied -> DownloadEligibility.KnownDenied
    DownloadPermission.Unknown -> DownloadEligibility.Unknown
}

internal fun downloadPermissionRefusalMessage(permission: DownloadPermission): String? = when (permission) {
    DownloadPermission.Allowed -> null
    DownloadPermission.Denied -> "Downloads are off for this story."
    DownloadPermission.Unknown -> "Download availability is unknown. Refresh story details and try again."
}

internal fun downloadEnqueueBlockMessage(permission: DownloadPermission): String? = when (permission) {
    DownloadPermission.Allowed -> null
    DownloadPermission.Denied -> "Downloads are off for this story."
    DownloadPermission.Unknown -> "Check availability before downloading."
}

internal fun availabilityCheckMessage(permission: DownloadPermission): String = when (permission) {
    DownloadPermission.Allowed -> "Downloads are available."
    DownloadPermission.Denied -> "Downloads are off for this story."
    DownloadPermission.Unknown -> "Download availability is still unknown."
}

internal data class AvailabilityCheckOutcome(val message: String, val canDownload: Boolean)

internal fun availabilityOutcomeForPage(permission: DownloadPermission, pagesCount: Int): AvailabilityCheckOutcome = when {
    permission == DownloadPermission.Denied ->
        AvailabilityCheckOutcome("Downloads are off for this story.", false)
    permission == DownloadPermission.Unknown ->
        AvailabilityCheckOutcome("Download availability is still unknown.", false)
    pagesCount > 1 ->
        AvailabilityCheckOutcome(
            "Multi-page stories can't be saved offline in this release. You can still read this story online.",
            false,
        )
    pagesCount == 1 ->
        AvailabilityCheckOutcome("Downloads are available.", true)
    else -> AvailabilityCheckOutcome("Download availability is unknown. Try again.", false)
}

data class LiveSubmission(
    val id: Int,
    val title: String,
    val slug: String,
    val description: String,
    val authorName: String,
    val authorId: Int,
    val categoryId: Int,
    val categoryName: String,
    val wordsCount: Int,
    val rateAll: Double,
    val downloadPermission: DownloadPermission = DownloadPermission.Unknown,
    val isHot: Boolean,
    val isNew: Boolean,
    val writersPick: Boolean,
    val contestWinner: Boolean,
    val tags: List<String>,
    val series: LiveSeriesInfo?,
    val type: String,
    val rank: Int = 0,
    val viewCount: Int = 0,
    val favoriteCount: Int = 0,
    val rateCount: Int = 0,
    val readingListsCount: Int = 0,
    val contests: List<String> = emptyList(),
    val commentCount: Int = 0,
) {
    val workId: String get() = "lit:$slug"
    val contentType: String
        get() = when (type.lowercase()) {
            "poem" -> "poetry"
            "audio" -> "audio"
            else -> "story"
        }

    fun toWork(): Work = Work(
        id = workId,
        coverKey = workId,
        title = title,
        author = authorName.ifBlank { "Literotica Author" },
        category = categoryName.ifBlank { "Story" }.uppercase(),
        contentType = contentType,
        wordCount = wordsCount.toLong(),
        blockCount = 0L,
        chapterCount = 1L,
        revisionId = 0L,
        tags = tags,
    )

    companion object {
        fun from(json: JSONObject): LiveSubmission {
            val authorObj = json.optJSONObject("author") ?: json.optJSONObject("user")
            val authorName = authorObj?.optString("username")
                ?.takeIf { it.isNotBlank() }
                ?: json.optString("authorname")
            val authorId = authorObj?.let { parseFlexibleInt(it.opt("id")).takeIf { id -> id > 0 } ?: parseFlexibleInt(it.opt("userid")) }
                ?: 0
            val catInfo = json.optJSONObject("category_info")
            val catId = parseFlexibleInt(json.opt("category_id")).takeIf { it > 0 }
                ?: parseFlexibleInt(json.opt("category"))
            val catName = catInfo?.optString("type").orEmpty()
            val rawUrl = normalizeLiveSlug(json.optString("url"))
            val title = json.optString("name").takeIf { it.isNotBlank() }
                ?: json.optString("title")
            val tagsArray = json.optJSONArray("tags") ?: JSONArray()
            val tags = (0 until tagsArray.length()).mapNotNull { idx ->
                tagsArray.optJSONObject(idx)?.optString("tag")?.takeIf { it.isNotBlank() }
            }
            val seriesObj = json.optJSONObject("series")
            val seriesMeta = seriesObj?.optJSONObject("meta")
            val series = seriesMeta?.let { meta ->
                val sid = parseFlexibleInt(meta.opt("id"))
                if (sid > 0) {
                    val orderArr = meta.optJSONArray("order") ?: JSONArray()
                    val order = (0 until orderArr.length()).mapNotNull { idx ->
                        parseFlexibleInt(orderArr.opt(idx)).takeIf { it > 0 }
                    }
                    val itemsArr = seriesObj.optJSONArray("items") ?: JSONArray()
                    val items = (0 until itemsArr.length()).mapNotNull { idx ->
                        val item = itemsArr.optJSONObject(idx) ?: return@mapNotNull null
                        val itemId = parseFlexibleInt(item.opt("id"))
                        val itemSlug = normalizeLiveSlug(item.optString("url"))
                        if (itemId <= 0 || itemSlug.isBlank()) null
                        else LiveSeriesItem(id = itemId, title = item.optString("title"), slug = itemSlug)
                    }
                    LiveSeriesInfo(
                        id = sid,
                        title = meta.optString("title"),
                        url = meta.optString("url"),
                        order = order,
                        items = items,
                    )
                } else null
            }
            val rate = json.optString("rate").toDoubleOrNull()
                ?: json.optDouble("rate_all", 0.0).takeIf { !it.isNaN() }
                ?: 0.0
            val contestsArr = json.optJSONArray("contests") ?: JSONArray()
            val contests = (0 until contestsArr.length()).mapNotNull { idx ->
                when (val raw = contestsArr.opt(idx)) {
                    is String -> raw.trim().takeIf { it.isNotEmpty() }
                    is JSONObject -> raw.optString("title").takeIf { it.isNotBlank() }
                        ?: raw.optString("name").takeIf { it.isNotBlank() }
                    else -> null
                }
            }
            return LiveSubmission(
                id = parseFlexibleInt(json.opt("id")),
                title = title,
                slug = rawUrl.ifBlank { "story-${parseFlexibleInt(json.opt("id"))}" },
                description = json.optString("description"),
                authorName = authorName,
                authorId = authorId,
                categoryId = catId,
                categoryName = catName,
                wordsCount = parseFlexibleInt(json.opt("words_count")),
                rateAll = rate,
                downloadPermission = parseDownloadPermission(json.opt("allow_download")),
                isHot = parseFlexibleBool(json.opt("is_hot")),
                isNew = parseFlexibleBool(json.opt("is_new")),
                writersPick = parseFlexibleBool(json.opt("writers_pick")),
                contestWinner = parseFlexibleBool(json.opt("contest_winner")),
                tags = tags,
                series = series,
                type = json.optString("type", "story"),
                rank = parseFlexibleInt(json.opt("rank")),
                viewCount = parseFlexibleInt(json.opt("view_count")),
                favoriteCount = parseFlexibleInt(json.opt("favorite_count")),
                rateCount = parseFlexibleInt(json.opt("rate_count")),
                readingListsCount = parseFlexibleInt(json.opt("reading_lists_count")),
                contests = contests,
                commentCount = parseFlexibleInt(json.opt("comment_count")),
            )
        }
    }
}

data class LivePagedSubmissions(
    val items: List<LiveSubmission>,
    val page: Int,
    val totalPages: Int,
    val total: Int,
    /** Server items removed client-side because their media type is not shown in story results. */
    val unsupportedMediaCount: Int = 0,
    val pageSize: Int = 25,
)

data class LiveStoryPage(
    val pagesCount: Int,
    val submission: LiveSubmission,
    val paragraphs: List<String>,
    /** Authoritative returned page position when the response supplies one. */
    val returnedPosition: Int? = null,
)

data class LiveComment(
    val id: Int,
    val dateEpochSec: Long,
    val rate: Int,
    val text: String,
    val title: String,
    val authorName: String,
    val authorId: Int,
) {
    val displayAuthor: String get() = authorName.ifBlank { "Anonymous" }
    val hasProfile: Boolean get() = authorId > 0

    companion object {
        fun from(json: JSONObject): LiveComment {
            val authorObj = json.optJSONObject("author")
            val rawText = json.optString("text").takeIf { it != "null" }.orEmpty()
            return buildLiveComment(
                id = parseFlexibleInt(json.opt("id")),
                dateEpochSec = parseFlexibleLong(json.opt("date")),
                rate = parseFlexibleInt(json.opt("rate")),
                text = LiteroticaApiClient.stripHtml(rawText).trim(),
                title = json.optString("title").takeIf { it != "null" }.orEmpty().trim(),
                rawAuthorName = authorObj?.optString("username"),
                rawAuthorId = authorObj?.opt("userid"),
            )
        }
    }
}

internal fun buildLiveComment(
    id: Int,
    dateEpochSec: Long,
    rate: Int,
    text: String,
    title: String,
    rawAuthorName: String?,
    rawAuthorId: Any?,
): LiveComment {
    val trimmedName = rawAuthorName?.trim().orEmpty()
    val authorName = if (trimmedName.isEmpty() || trimmedName.equals("null", ignoreCase = true)) {
        "Anonymous"
    } else {
        trimmedName
    }
    return LiveComment(
        id = id,
        dateEpochSec = dateEpochSec,
        rate = rate,
        text = text,
        title = title,
        authorName = authorName,
        authorId = parseFlexibleInt(rawAuthorId).coerceAtLeast(0),
    )
}

data class LivePagedComments(
    val items: List<LiveComment>,
    val page: Int,
    val lastPage: Int,
    val total: Int,
    val perPage: Int,
)

enum class CommentSort(val label: String) {
    OldestFirst("Oldest First"),
    NewestFirst("Newest First"),
}

internal fun sortComments(comments: List<LiveComment>, sort: CommentSort): List<LiveComment> =
    when (sort) {
        CommentSort.OldestFirst -> comments.sortedWith(
            compareBy<LiveComment> { it.dateEpochSec }.thenBy { it.id },
        )
        CommentSort.NewestFirst -> comments.sortedWith(
            compareByDescending<LiveComment> { it.dateEpochSec }.thenByDescending { it.id },
        )
    }

private val COMMENT_DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

internal fun formatCommentDate(epochSec: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    if (epochSec <= 0L) return ""
    return Instant.ofEpochSecond(epochSec).atZone(zone).format(COMMENT_DATE_FORMATTER)
}

data class LiveActivityRow(
    val id: String,
    val timestampSec: Long,
    val actorName: String,
    val submission: LiveSubmission,
)

data class LiveActivityPage(
    val rows: List<LiveActivityRow>,
    val nextCursor: String?,
    val rawCount: Int,
)

data class LiveUserList(
    val id: Int,
    val title: String,
    val urlName: String,
    val description: String,
    val storiesCount: Int,
    val isPrivate: Boolean,
    /** Raw stable media type reported by the list index; empty/unknown is never treated as story. */
    val submissionType: String = "",
    /** Raw privacy value; null/unknown stays unknown instead of being guessed public. */
    val privacyRaw: String? = null,
    /** True only when the server supplied a valid non-negative stories_count. */
    val storiesCountKnown: Boolean = false,
)

data class LiveUserListContents(
    val list: LiveUserList,
    val items: List<LiveSubmission>,
    val currentPage: Int,
    val lastPage: Int,
    val total: Int,
    /** Items explicitly reported as non-story media; counted honestly, never opened as stories. */
    val unsupportedEntryCount: Int = 0,
    /** Items with missing/unsafe identity or missing/unrecognised media type; fail closed. */
    val invalidEntryCount: Int = 0,
)

/** Pure list-entry evidence validation before any story action is enabled. */
internal enum class LiveListEntryKind { Story, UnsupportedMedia, Invalid }

private val LIST_ENTRY_STORY_TYPES = setOf("story", "stories")
private val LIST_ENTRY_NON_STORY_TYPES = setOf(
    "poem", "poems", "audio", "original_audio", "illustra", "illustration", "illustrations",
    "artwork", "art", "image", "images", "picture", "pictures", "sg", "story_game", "story_games",
    "game", "games", "comic", "comics",
)
private val SAFE_LIST_ENTRY_SLUG = Regex("^[A-Za-z0-9._-]+$")

internal fun safeListItemSlug(raw: String?): String {
    val slug = raw?.trim()?.trim('/').orEmpty()
    if (slug.isEmpty() || slug == "." || slug == ".." || slug.contains("..") ||
        !SAFE_LIST_ENTRY_SLUG.matches(slug)
    ) return ""
    return slug
}

internal fun classifyListItem(
    rawType: Any?,
    id: Int,
    rawUrl: String?,
    title: String?,
): LiveListEntryKind {
    val type = when (rawType) {
        is String -> rawType.trim().lowercase()
        else -> ""
    }
    if (type.isEmpty() || type == "null") return LiveListEntryKind.Invalid
    if (type in LIST_ENTRY_NON_STORY_TYPES) return LiveListEntryKind.UnsupportedMedia
    if (type !in LIST_ENTRY_STORY_TYPES) return LiveListEntryKind.Invalid
    val slug = safeListItemSlug(normalizeLiveSlug(rawUrl.orEmpty()))
    if (id <= 0 || slug.isEmpty() || title.isNullOrBlank()) return LiveListEntryKind.Invalid
    return LiveListEntryKind.Story
}

internal fun listIdentityMatches(
    requestedListId: Int,
    requestedSlug: String,
    returnedId: Int,
    returnedSlug: String?,
): Boolean {
    if (requestedListId <= 0) return false
    val requested = normalizeMemberListSlugForList(requestedSlug)
    if (requested.isEmpty()) return false
    if (returnedId > 0 && returnedId != requestedListId) return false
    val rawReturned = returnedSlug?.trim().orEmpty()
    val returnedSlugPresent = rawReturned.isNotEmpty() && !rawReturned.equals("null", ignoreCase = true)
    if (returnedSlugPresent) {
        val returned = normalizeMemberListSlugForList(rawReturned)
        if (returned.isEmpty() || returned != requested) return false
    }
    return returnedId == requestedListId || returnedSlugPresent
}

private val SAFE_LIST_SLUG = Regex("^[a-z0-9._-]+$")

internal fun normalizeMemberListSlugForList(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return ""
    val slug = trimmed.trim('/').lowercase()
    if (slug == "." || slug == ".." || slug.contains("..")) return ""
    return if (SAFE_LIST_SLUG.matches(slug)) slug else ""
}

internal fun canonicalStoryUrl(slug: String): String =
    "https://www.literotica.com/s/" + slug.trim().trim('/')

private val STORY_SLUG_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9_-]{0,199}$")

internal fun isSafeStorySlug(slug: String): Boolean = STORY_SLUG_PATTERN.matches(slug)

internal fun normalizeLiveSlug(raw: String): String {
    val slug = raw
        .trim()
        .removePrefix("https://www.literotica.com/s/")
        .removePrefix("https://www.literotica.com/i/")
        .removePrefix("https://literotica.com/s/")
        .removePrefix("https://literotica.com/i/")
        .trim('/')
    return if (isSafeStorySlug(slug)) slug else ""
}

internal sealed interface StrictIntValue {
    data object Absent : StrictIntValue
    data class Valid(val value: Int) : StrictIntValue
    data object Invalid : StrictIntValue
}

private fun strictWholeNumber(value: Number): Long? = when (value) {
    is Int -> value.toLong()
    is Long -> value
    is Short -> value.toLong()
    is Byte -> value.toLong()
    is Double -> if (value.isFinite() && value == Math.rint(value) &&
        value >= Int.MIN_VALUE.toDouble() && value <= Int.MAX_VALUE.toDouble()
    ) value.toLong() else null
    is Float -> if (value.isFinite() && value == Math.rint(value.toDouble()) &&
        value >= Int.MIN_VALUE.toFloat() && value <= Int.MAX_VALUE.toFloat()
    ) value.toLong() else null
    else -> null
}

/** Strict integer parsing: only real whole numbers or signed decimal strings, never truncation. */
internal fun parseStrictIntValue(value: Any?): StrictIntValue = when (value) {
    null, JSONObject.NULL -> StrictIntValue.Absent
    is Number -> {
        val whole = strictWholeNumber(value)
        if (whole == null || whole < Int.MIN_VALUE || whole > Int.MAX_VALUE) {
            StrictIntValue.Invalid
        } else {
            StrictIntValue.Valid(whole.toInt())
        }
    }
    is String -> {
        val text = value.trim()
        if (text.isEmpty() || !Regex("^-?[0-9]+$").matches(text)) {
            StrictIntValue.Invalid
        } else {
            val whole = text.toLongOrNull()
            if (whole == null || whole < Int.MIN_VALUE || whole > Int.MAX_VALUE) {
                StrictIntValue.Invalid
            } else {
                StrictIntValue.Valid(whole.toInt())
            }
        }
    }
    else -> StrictIntValue.Invalid
}

internal fun parseStrictPositiveInt(value: Any?): StrictIntValue = when (val parsed = parseStrictIntValue(value)) {
    is StrictIntValue.Valid -> if (parsed.value > 0) parsed else StrictIntValue.Invalid
    else -> parsed
}

internal fun parseStrictNonNegativeInt(value: Any?): StrictIntValue = when (val parsed = parseStrictIntValue(value)) {
    is StrictIntValue.Valid -> if (parsed.value >= 0) parsed else StrictIntValue.Invalid
    else -> parsed
}

internal sealed interface StrictTextValue {
    data object Absent : StrictTextValue
    data class Valid(val text: String) : StrictTextValue
    data object Invalid : StrictTextValue
}

/** Strict optional string fields; null-like or blank strings are absent, wrong JSON types are invalid. */
internal fun parseStrictText(value: Any?, blankIsAbsent: Boolean = true): StrictTextValue = when (value) {
    null, JSONObject.NULL -> StrictTextValue.Absent
    is String -> {
        val trimmed = value.trim()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true) || trimmed.equals("undefined", ignoreCase = true)) {
            if (blankIsAbsent) StrictTextValue.Absent else StrictTextValue.Invalid
        } else {
            StrictTextValue.Valid(value)
        }
    }
    else -> StrictTextValue.Invalid
}

internal fun strictTextOrNull(value: StrictTextValue): String? =
    (value as? StrictTextValue.Valid)?.text

internal enum class UserListDecodeFailure {
    MissingList,
    MissingWorks,
    MissingWorksData,
    IdentityMismatch,
    MalformedMetadata,
}

internal sealed interface UserListDecodeResult {
    data class Ok(val contents: LiveUserListContents) : UserListDecodeResult
    data class Failure(val reason: UserListDecodeFailure) : UserListDecodeResult
}

private fun asStringMap(value: Any?): Map<String, Any?>? {
    if (value !is Map<*, *>) return null
    val out = LinkedHashMap<String, Any?>()
    for ((key, entry) in value) {
        if (key !is String) return null
        out[key] = entry
    }
    return out
}

private fun canonicalMediaType(raw: String): String = when (raw.trim().lowercase()) {
    "story", "stories" -> "story"
    "poem", "poems" -> "poem"
    "audio", "audios", "original_audio" -> "audio"
    "illustra", "illustration", "illustrations" -> "illustration"
    "image", "images", "picture", "pictures" -> "image"
    "artwork", "art" -> "artwork"
    "sg", "story_game", "story_games", "game", "games" -> "story_game"
    "comic", "comics" -> "comic"
    else -> raw.trim().lowercase()
}

private fun strictMediaTypeSignal(
    typeValue: StrictTextValue,
    subtypeValue: StrictTextValue,
): Pair<String?, Boolean> {
    // returns selected type and whether a conflict or malformed signal was found
    if (typeValue is StrictTextValue.Invalid || subtypeValue is StrictTextValue.Invalid) return null to true
    val a = strictTextOrNull(typeValue)?.trim()?.lowercase()
    val b = strictTextOrNull(subtypeValue)?.trim()?.lowercase()
    if (a != null && b != null && canonicalMediaType(a) != canonicalMediaType(b)) return null to true
    return (a ?: b) to false
}

private fun privacyRawString(value: Any?): String? = when (value) {
    null, JSONObject.NULL -> null
    is String -> value.trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    is Number, is Boolean -> value.toString()
    else -> null
}

/** Pure list-index entry decoder shared with production; malformed IDs become non-positive, never a guessed valid ID. */
internal fun decodeUserListIndexEntry(raw: Map<String, Any?>): LiveUserList {
    val id = (parseStrictPositiveInt(raw["id"]) as? StrictIntValue.Valid)?.value ?: 0
    val title = strictTextOrNull(parseStrictText(raw["title"], blankIsAbsent = true)).orEmpty()
    val urlName = strictTextOrNull(parseStrictText(raw["urlname"], blankIsAbsent = true)).orEmpty()
    val description = strictTextOrNull(parseStrictText(raw["description"], blankIsAbsent = true)).orEmpty()
    val count = parseStrictNonNegativeInt(raw["stories_count"])
    val typeSignal = strictMediaTypeSignal(
        parseStrictText(raw["type"], blankIsAbsent = true),
        parseStrictText(raw["submission_type"], blankIsAbsent = true),
    )
    val privacyRaw = privacyRawString(raw["is_private"])
    val isPrivate = privacyRaw == "1" || privacyRaw.equals("true", ignoreCase = true)
    return LiveUserList(
        id = id,
        title = title,
        urlName = urlName,
        description = description,
        storiesCount = (count as? StrictIntValue.Valid)?.value ?: 0,
        isPrivate = isPrivate,
        submissionType = if (typeSignal.second) "" else typeSignal.first.orEmpty(),
        privacyRaw = privacyRaw,
        storiesCountKnown = count is StrictIntValue.Valid,
    )
}

/** Pure works.data decoder shared with production; every identity/media decision fails closed. */
internal fun decodeUserListContents(
    payload: Map<String, Any?>,
    requestedListId: Int,
    requestedSlug: String,
    requestedPage: Int,
    storyDecoder: (Map<String, Any?>) -> LiveSubmission?,
): UserListDecodeResult {
    val listMap = asStringMap(payload["list"]) ?: return UserListDecodeResult.Failure(UserListDecodeFailure.MissingList)
    val worksMap = asStringMap(payload["works"]) ?: return UserListDecodeResult.Failure(UserListDecodeFailure.MissingWorks)
    if (!worksMap.containsKey("data")) {
        return UserListDecodeResult.Failure(UserListDecodeFailure.MissingWorksData)
    }
    val dataList = worksMap["data"] as? List<*> ?: return UserListDecodeResult.Failure(UserListDecodeFailure.MissingWorksData)
    val metaMap: Map<String, Any?> = when (val metaValue = worksMap["meta"]) {
        null, JSONObject.NULL -> emptyMap()
        is Map<*, *> -> asStringMap(metaValue) ?: return UserListDecodeResult.Failure(UserListDecodeFailure.MalformedMetadata)
        else -> return UserListDecodeResult.Failure(UserListDecodeFailure.MalformedMetadata)
    }

    val parsedReturnedId = parseStrictPositiveInt(listMap["id"])
    if (parsedReturnedId is StrictIntValue.Invalid) {
        return UserListDecodeResult.Failure(UserListDecodeFailure.IdentityMismatch)
    }
    val returnedId = (parsedReturnedId as? StrictIntValue.Valid)?.value ?: 0
    val parsedSlug = parseStrictText(listMap["urlname"], blankIsAbsent = false)
    if (parsedSlug is StrictTextValue.Invalid) {
        return UserListDecodeResult.Failure(UserListDecodeFailure.IdentityMismatch)
    }
    val returnedSlugRaw = strictTextOrNull(parsedSlug)
    if (!listIdentityMatches(requestedListId, requestedSlug, returnedId, returnedSlugRaw)) {
        return UserListDecodeResult.Failure(UserListDecodeFailure.IdentityMismatch)
    }

    val parsedTitle = parseStrictText(listMap["title"], blankIsAbsent = true)
    val parsedDescription = parseStrictText(listMap["description"], blankIsAbsent = true)
    if (parsedTitle is StrictTextValue.Invalid || parsedDescription is StrictTextValue.Invalid) {
        return UserListDecodeResult.Failure(UserListDecodeFailure.MalformedMetadata)
    }
    val listTypeSignal = strictMediaTypeSignal(
        parseStrictText(listMap["type"], blankIsAbsent = true),
        parseStrictText(listMap["submission_type"], blankIsAbsent = true),
    )
    if (listTypeSignal.second && (
            parseStrictText(listMap["type"], blankIsAbsent = true) is StrictTextValue.Invalid ||
                parseStrictText(listMap["submission_type"], blankIsAbsent = true) is StrictTextValue.Invalid
            )
    ) {
        return UserListDecodeResult.Failure(UserListDecodeFailure.MalformedMetadata)
    }
    val storiesCount = parseStrictNonNegativeInt(listMap["stories_count"])
    val privacyRaw = privacyRawString(listMap["is_private"])
    val isPrivate = privacyRaw == "1" || privacyRaw.equals("true", ignoreCase = true)
    val normalizedRequestedSlug = normalizeMemberListSlugForList(requestedSlug)
    val effectiveSlug = strictTextOrNull(parsedSlug)?.let(::normalizeMemberListSlugForList)
        ?.takeIf { it.isNotEmpty() } ?: normalizedRequestedSlug
    val returnedList = LiveUserList(
        id = returnedId.takeIf { it > 0 } ?: requestedListId,
        title = strictTextOrNull(parsedTitle).orEmpty(),
        urlName = effectiveSlug,
        description = strictTextOrNull(parsedDescription).orEmpty(),
        storiesCount = (storiesCount as? StrictIntValue.Valid)?.value ?: 0,
        isPrivate = isPrivate,
        submissionType = if (listTypeSignal.second) "" else listTypeSignal.first.orEmpty(),
        privacyRaw = privacyRaw,
        storiesCountKnown = storiesCount is StrictIntValue.Valid,
    )

    val items = ArrayList<LiveSubmission>()
    val seenWorkIds = HashSet<String>()
    var unsupported = 0
    var invalid = 0
    for (entry in dataList) {
        val itemMap = asStringMap(entry)
        if (itemMap == null) {
            invalid += 1
            continue
        }
        val itemTypeSignal = strictMediaTypeSignal(
            parseStrictText(itemMap["type"], blankIsAbsent = true),
            parseStrictText(itemMap["submission_type"], blankIsAbsent = true),
        )
        val rawType = itemTypeSignal.first
        val typeInvalid = itemTypeSignal.second
        val parsedId = parseStrictPositiveInt(itemMap["id"])
        val id = (parsedId as? StrictIntValue.Valid)?.value ?: 0
        val rawUrl = strictTextOrNull(parseStrictText(itemMap["url"], blankIsAbsent = true)).orEmpty()
        val nameValue = parseStrictText(itemMap["name"], blankIsAbsent = true)
        val titleValue = parseStrictText(itemMap["title"], blankIsAbsent = true)
        val title = strictTextOrNull(nameValue) ?: strictTextOrNull(titleValue).orEmpty()
        val titleMalformed = nameValue is StrictTextValue.Invalid || titleValue is StrictTextValue.Invalid
        val kind = if (typeInvalid) {
            LiveListEntryKind.Invalid
        } else {
            classifyListItem(rawType, id, rawUrl, title)
        }
        when (kind) {
            LiveListEntryKind.UnsupportedMedia -> unsupported += 1
            LiveListEntryKind.Invalid -> invalid += 1
            LiveListEntryKind.Story -> {
                val slug = safeListItemSlug(normalizeLiveSlug(rawUrl))
                val parsed = if (titleMalformed) null else storyDecoder(itemMap)
                if (parsed == null || parsed.id <= 0 || parsed.id != id || slug.isEmpty() || parsed.title.isBlank()) {
                    invalid += 1
                } else {
                    val story = parsed.copy(type = "story", slug = slug)
                    if (!seenWorkIds.add(story.workId)) {
                        invalid += 1
                    } else {
                        items.add(story)
                    }
                }
            }
        }
    }

    val currentPage = (parseStrictPositiveInt(metaMap["current_page"]) as? StrictIntValue.Valid)?.value
        ?: requestedPage.coerceAtLeast(1)
    val lastPage = (parseStrictPositiveInt(metaMap["last_page"]) as? StrictIntValue.Valid)?.value ?: 1
    val total = (parseStrictNonNegativeInt(metaMap["total"]) as? StrictIntValue.Valid)?.value ?: dataList.size
    return UserListDecodeResult.Ok(
        LiveUserListContents(
            list = returnedList,
            items = items,
            currentPage = currentPage,
            lastPage = lastPage,
            total = total,
            unsupportedEntryCount = unsupported,
            invalidEntryCount = invalid,
        ),
    )
}

internal fun parseFlexibleInt(value: Any?): Int = when (value) {
    is Number -> value.toInt()
    is String -> value.trim().toIntOrNull() ?: 0
    else -> 0
}

internal fun parseFlexibleLong(value: Any?): Long = when (value) {
    is Number -> value.toLong()
    is String -> value.trim().toLongOrNull() ?: 0L
    else -> 0L
}

internal fun parseSubmissionCount(value: Any?): Int = parseFlexibleInt(value).coerceAtLeast(0)

internal fun parseFlexibleBool(value: Any?): Boolean = when (value) {
    is Boolean -> value
    is Number -> value.toInt() != 0
    is String -> value.equals("yes", ignoreCase = true) ||
        value.equals("true", ignoreCase = true) ||
        value == "1"
    else -> false
}
