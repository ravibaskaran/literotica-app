package com.litapp.data

import org.json.JSONObject

data class Work(
    val id: String,
    val coverKey: String,
    val title: String,
    val author: String,
    val category: String,
    val contentType: String,
    val wordCount: Long,
    val blockCount: Long,
    val chapterCount: Long,
    val revisionId: Long,
) {
    companion object {
        fun from(json: JSONObject) = Work(
            id = json.getString("id"),
            coverKey = json.getString("coverKey"),
            title = json.getString("title"),
            author = json.getString("author"),
            category = json.getString("category"),
            contentType = json.getString("contentType"),
            wordCount = json.getLong("wordCount"),
            blockCount = json.getLong("blockCount"),
            chapterCount = json.getLong("chapterCount"),
            revisionId = json.getLong("revisionId"),
        )
    }
}

data class Chapter(
    val index: Long,
    val title: String,
    val firstOrdinal: Long,
    val blockCount: Long,
) {
    companion object {
        fun from(json: JSONObject) = Chapter(
            index = json.getLong("index"),
            title = json.getString("title"),
            firstOrdinal = json.getLong("firstOrdinal"),
            blockCount = json.getLong("blockCount"),
        )
    }
}

data class Block(
    val ordinal: Long,
    val chapterIndex: Long,
    val text: String,
) {
    companion object {
        fun from(json: JSONObject) = Block(
            ordinal = json.getLong("ordinal"),
            chapterIndex = json.getLong("chapterIndex"),
            text = json.getString("text"),
        )
    }
}

data class ReaderManifest(
    val workId: String,
    val revisionId: Long,
    val blockCount: Long,
    val chapters: List<Chapter>,
) {
    companion object {
        fun from(json: JSONObject): ReaderManifest {
            val chapters = json.getJSONArray("chapters")
            return ReaderManifest(
                workId = json.getString("workId"),
                revisionId = json.getLong("revisionId"),
                blockCount = json.getLong("blockCount"),
                chapters = (0 until chapters.length()).map { Chapter.from(chapters.getJSONObject(it)) },
            )
        }
    }
}

data class Anchor(
    val revisionId: Long,
    val ordinal: Long,
    val textHash: String,
    val utf16Offset: Long,
    val lead: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("revisionId", revisionId)
        .put("ordinal", ordinal)
        .put("textHash", textHash)
        .put("utf16Offset", utf16Offset)
        .put("lead", lead)

    companion object {
        fun from(json: JSONObject) = Anchor(
            revisionId = json.getLong("revisionId"),
            ordinal = json.getLong("ordinal"),
            textHash = json.getString("textHash"),
            utf16Offset = json.getLong("utf16Offset"),
            lead = json.getString("lead"),
        )
    }
}

data class Located(
    val ordinal: Long,
    val offset: Long,
    val resolution: String,
    val blockLength: Long,
) {
    companion object {
        fun from(json: JSONObject) = Located(
            ordinal = json.getLong("ordinal"),
            offset = json.getLong("offset"),
            resolution = json.getString("resolution"),
            blockLength = json.getLong("blockLength"),
        )
    }
}

data class Bookmark(
    val id: Long,
    val workId: String,
    val anchor: Anchor,
    val note: String?,
    val snippet: String,
    val chapterIndex: Long,
    val chapterTitle: String,
    val createdAt: Long,
) {
    companion object {
        fun from(json: JSONObject) = Bookmark(
            id = json.getLong("id"),
            workId = json.getString("workId"),
            anchor = Anchor.from(json.getJSONObject("anchor")),
            note = if (json.isNull("note")) null else json.getString("note"),
            snippet = json.getString("snippet"),
            chapterIndex = json.getLong("chapterIndex"),
            chapterTitle = json.getString("chapterTitle"),
            createdAt = json.getLong("createdAt"),
        )
    }
}
