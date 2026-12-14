package com.litapp.core

import com.litapp.data.Work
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

data class LiveCategory(
    val id: Int,
    val name: String,
    val pageUrl: String,
    val storiesCount: Int,
    val type: String,
)

data class LiveTag(
    val id: Int,
    val tag: String,
    val count: Int,
    val isBanned: Int,
)

data class LiveSeriesInfo(
    val id: Int,
    val title: String,
    val url: String,
    val order: List<Int>,
)

data class LiveAuthorProfile(
    val userId: Int,
    val username: String,
    val bio: String,
    val storiesCount: Int,
    val seriesCount: Int,
)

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
    val allowDownload: Boolean,
    val isHot: Boolean,
    val isNew: Boolean,
    val writersPick: Boolean,
    val contestWinner: Boolean,
    val tags: List<String>,
    val series: LiveSeriesInfo?,
    val type: String,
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
            val rawUrl = json.optString("url")
                .removePrefix("https://www.literotica.com/s/")
                .removePrefix("https://www.literotica.com/i/")
                .removePrefix("https://literotica.com/s/")
                .removePrefix("https://literotica.com/i/")
                .trim('/')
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
                    LiveSeriesInfo(
                        id = sid,
                        title = meta.optString("title"),
                        url = meta.optString("url"),
                        order = order,
                    )
                } else null
            }
            val rate = json.optString("rate").toDoubleOrNull()
                ?: json.optDouble("rate_all", 0.0).takeIf { !it.isNaN() }
                ?: 0.0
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
                allowDownload = parseFlexibleInt(json.opt("allow_download")) != 0,
                isHot = parseFlexibleBool(json.opt("is_hot")),
                isNew = parseFlexibleBool(json.opt("is_new")),
                writersPick = parseFlexibleBool(json.opt("writers_pick")),
                contestWinner = parseFlexibleBool(json.opt("contest_winner")),
                tags = tags,
                series = series,
                type = json.optString("type", "story"),
            )
        }
    }
}

data class LivePagedSubmissions(
    val items: List<LiveSubmission>,
    val page: Int,
    val totalPages: Int,
    val total: Int,
)

data class LiveStoryPage(
    val pagesCount: Int,
    val submission: LiveSubmission,
    val paragraphs: List<String>,
)

data class LiveActivityRow(
    val id: String,
    val timestampSec: Long,
    val actorName: String,
    val submission: LiveSubmission,
)

data class LiveUserList(
    val id: Int,
    val title: String,
    val urlName: String,
    val description: String,
    val storiesCount: Int,
    val isPrivate: Boolean,
)

data class LiveUserListContents(
    val list: LiveUserList,
    val items: List<LiveSubmission>,
    val currentPage: Int,
    val lastPage: Int,
    val total: Int,
)

internal fun parseFlexibleInt(value: Any?): Int = when (value) {
    is Number -> value.toInt()
    is String -> value.trim().toIntOrNull() ?: 0
    else -> 0
}

internal fun parseFlexibleBool(value: Any?): Boolean = when (value) {
    is Boolean -> value
    is Number -> value.toInt() != 0
    is String -> value.equals("yes", ignoreCase = true) ||
        value.equals("true", ignoreCase = true) ||
        value == "1"
    else -> false
}
