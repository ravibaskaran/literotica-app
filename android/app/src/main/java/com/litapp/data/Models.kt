package com.litapp.data

import org.json.JSONArray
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
    /** Epoch seconds of the last open, when the work is in the history collection. */
    val lastAccess: Long? = null,
    /** Chapter containing the saved reading position, when there is one. */
    val chapterIndex: Long? = null,
    val chapterTitle: String? = null,
    /** Percentage of the current chapter read, 0 to 100, when there is a position. */
    val progressPercent: Int? = null,
    /** True while the current revision is a bounded partial page session. */
    val partial: Boolean = false,
    /** Page count reported for a partial session; 0 for complete/bundled copies. */
    val pagesTotal: Int = 0,
    /** Stored page/chapter bodies for the current revision. */
    val pagesDone: Int = 0,
    /** Same-work tags when the current row came from verified live/provider metadata. */
    val tags: List<String> = emptyList(),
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
            lastAccess = if (json.isNull("lastAccess")) null else json.getLong("lastAccess"),
            chapterIndex = if (json.isNull("chapterIndex")) null else json.getLong("chapterIndex"),
            chapterTitle = if (json.isNull("chapterTitle")) null else json.getString("chapterTitle"),
            progressPercent = if (json.isNull("progressPercent")) null else json.getInt("progressPercent"),
            partial = json.optBoolean("partial", false),
            pagesTotal = json.optInt("pagesTotal", 0),
            pagesDone = json.optInt("pagesDone", 0),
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
    /** True while this is a bounded partial page session rather than a complete copy. */
    val partial: Boolean = false,
    /** Page count reported by the page API; 0 for bundled or saved copies. */
    val pagesTotal: Int = 0,
    /** Stored page/chapter bodies loaded into this revision. */
    val pagesDone: Int = 0,
) {
    companion object {
        fun from(json: JSONObject): ReaderManifest {
            val chapters = json.getJSONArray("chapters")
            return ReaderManifest(
                workId = json.getString("workId"),
                revisionId = json.getLong("revisionId"),
                blockCount = json.getLong("blockCount"),
                chapters = (0 until chapters.length()).map { Chapter.from(chapters.getJSONObject(it)) },
                partial = json.optBoolean("partial", false),
                pagesTotal = json.optInt("pagesTotal", 0),
                pagesDone = json.optInt("pagesDone", 0),
            )
        }
    }
}

data class PartialReaderOpen(
    val work: Work,
    val manifest: ReaderManifest,
    val blocks: List<Block>,
) {
    companion object {
        fun from(json: JSONObject): PartialReaderOpen {
            val items = json.optJSONArray("blocks") ?: JSONArray()
            return PartialReaderOpen(
                work = Work.from(json.getJSONObject("work")),
                manifest = ReaderManifest.from(json.getJSONObject("manifest")),
                blocks = (0 until items.length()).map { Block.from(items.getJSONObject(it)) },
            )
        }
    }
}

data class AppendLivePageResult(
    val manifest: ReaderManifest,
    val blocks: List<Block>,
    val complete: Boolean,
) {
    companion object {
        fun from(json: JSONObject): AppendLivePageResult {
            val items = json.optJSONArray("blocks") ?: JSONArray()
            return AppendLivePageResult(
                manifest = ReaderManifest.from(json.getJSONObject("manifest")),
                blocks = (0 until items.length()).map { Block.from(items.getJSONObject(it)) },
                complete = json.optBoolean("complete", false),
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

data class StorageStats(
    val works: Long,
    val blocks: Long,
    val bookmarks: Long,
    val savedWorks: Long,
    val historyEntries: Long,
    val positions: Long,
    val dbBytes: Long,
) {
    companion object {
        fun from(json: JSONObject) = StorageStats(
            works = json.getLong("works"),
            blocks = json.getLong("blocks"),
            bookmarks = json.getLong("bookmarks"),
            savedWorks = json.getLong("savedWorks"),
            historyEntries = json.getLong("historyEntries"),
            positions = json.getLong("positions"),
            dbBytes = json.getLong("dbBytes"),
        )
    }
}

data class DownloadJob(
    val workId: String,
    val slug: String,
    val title: String,
    val author: String,
    val category: String,
    val contentType: String,
    val allowDownload: Boolean,
    val state: String,
    val pagesDone: Int,
    val pagesTotal: Int,
    val lastError: String?,
    val generation: Long,
    val createdAt: Long,
    val updatedAt: Long,
) {
    companion object {
        fun from(json: JSONObject) = DownloadJob(
            workId = json.getString("workId"),
            slug = json.getString("slug"),
            title = json.getString("title"),
            author = json.getString("author"),
            category = json.getString("category"),
            contentType = json.getString("contentType"),
            allowDownload = json.optBoolean("allowDownload", false),
            state = json.getString("state"),
            pagesDone = json.optInt("pagesDone", 0),
            pagesTotal = json.optInt("pagesTotal", 0),
            lastError = if (json.isNull("lastError")) null else json.optString("lastError"),
            generation = json.getLong("generation"),
            createdAt = json.getLong("createdAt"),
            updatedAt = json.getLong("updatedAt"),
        )
    }
}

data class WorkStorageUsage(
    val workId: String,
    val bytes: Long,
) {
    companion object {
        fun from(json: JSONObject) = WorkStorageUsage(
            workId = json.getString("workId"),
            bytes = json.optLong("bytes", 0L),
        )
    }
}

data class DownloadStorageUsage(
    val savedBytes: Long,
    val cacheBytes: Long,
    val works: List<WorkStorageUsage>,
) {
    companion object {
        fun from(json: JSONObject): DownloadStorageUsage {
            val items = json.optJSONArray("works") ?: JSONArray()
            return DownloadStorageUsage(
                savedBytes = json.optLong("savedBytes", 0L),
                cacheBytes = json.optLong("cacheBytes", 0L),
                works = (0 until items.length()).map { WorkStorageUsage.from(items.getJSONObject(it)) },
            )
        }
    }
}

/** A chapter with the reader's progress through it. */
data class ChapterProgress(
    val index: Long,
    val title: String,
    val firstOrdinal: Long,
    val blockCount: Long,
    /** One of `finished`, `current`, `unread`. */
    val state: String,
    /** Percentage of the chapter read, 0 to 100, meaningful only when current. */
    val percent: Int,
)

/** Everything the Contents screen shows for one work. */
data class ContentsState(
    val work: Work,
    val chapters: List<ChapterProgress>,
    val bookmarks: List<Bookmark>,
    val anchorOrdinal: Long?,
    val partial: Boolean = false,
    val pagesLoaded: Int = 0,
    val pagesTotal: Int = 0,
)

data class SearchHit(
    val ordinal: Long,
    val snippet: String,
)

/** A match found across every stored work, for the offline search. */
data class GlobalHit(
    val workId: String,
    val workTitle: String,
    val ordinal: Long,
    val snippet: String,
) {
    companion object {
        fun from(json: JSONObject) = GlobalHit(
            workId = json.getString("workId"),
            workTitle = json.getString("workTitle"),
            ordinal = json.getLong("ordinal"),
            snippet = json.getString("snippet"),
        )
    }
}

/** A private list that exists only on this device. */
data class LocalList(
    val id: Long,
    val name: String,
    val position: Long,
    val itemCount: Long,
    val createdAt: Long,
) {
    companion object {
        fun from(json: JSONObject) = LocalList(
            id = json.getLong("id"),
            name = json.getString("name"),
            position = json.getLong("position"),
            itemCount = json.getLong("itemCount"),
            createdAt = json.getLong("createdAt"),
        )
    }
}

/** A device-local named search preset. */
data class SavedSearch(
    val id: Long,
    val name: String,
    val payload: String,
    val createdAt: Long,
    val updatedAt: Long,
) {
    companion object {
        fun from(json: JSONObject) = SavedSearch(
            id = json.getLong("id"),
            name = json.getString("name"),
            payload = json.getString("payload"),
            createdAt = json.getLong("createdAt"),
            updatedAt = json.getLong("updatedAt"),
        )
    }
}

/** Reading status mark and stored position summary for one work. */
data class ReadingStateRow(
    val workId: String,
    val status: String? = null,
    val source: String? = null,
    val markUpdatedAt: Long? = null,
    val positionUpdatedAt: Long? = null,
    val positionOrdinal: Long? = null,
    val positionBlockCount: Long? = null,
) {
    companion object {
        fun from(json: JSONObject) = ReadingStateRow(
            workId = json.getString("workId"),
            status = if (json.isNull("status")) null else json.optString("status"),
            source = if (json.isNull("source")) null else json.optString("source"),
            markUpdatedAt = if (json.isNull("markUpdatedAt")) null else json.optLong("markUpdatedAt"),
            positionUpdatedAt = if (json.isNull("positionUpdatedAt")) null else json.optLong("positionUpdatedAt"),
            positionOrdinal = if (json.isNull("positionOrdinal")) null else json.optLong("positionOrdinal"),
            positionBlockCount = if (json.isNull("positionBlockCount")) null else json.optLong("positionBlockCount"),
        )
    }
}


/** One persistent local reading-queue entry. */
data class ReadingQueueItem(
    val workId: String,
    val slug: String,
    val title: String,
    val author: String,
    val category: String,
    val contentType: String,
    val position: Long,
    val addedAt: Long,
    val updatedAt: Long,
) {
    companion object {
        fun from(json: JSONObject) = ReadingQueueItem(
            workId = json.getString("workId"),
            slug = json.getString("slug"),
            title = json.getString("title"),
            author = json.getString("author"),
            category = json.getString("category"),
            contentType = json.getString("contentType"),
            position = json.optLong("position", 0L),
            addedAt = json.optLong("addedAt", 0L),
            updatedAt = json.optLong("updatedAt", 0L),
        )
    }
}

/** Audio and poetry are retained locally but hidden from the story-first release UI. */
fun Work.isDeferredMedia(): Boolean =
    contentType.equals("audio", ignoreCase = true) || contentType.equals("poetry", ignoreCase = true)

/** One bounded, local return point for Contents, Find and Bookmark jumps. */
data class ReadingJump(
    val id: Long,
    val workId: String,
    val revisionId: Long,
    val anchor: Anchor,
    val kind: String,
    val label: String?,
    val createdAt: Long,
) {
    companion object {
        fun from(json: JSONObject) = ReadingJump(
            id = json.getLong("id"),
            workId = json.getString("workId"),
            revisionId = json.getLong("revisionId"),
            anchor = Anchor.from(json.getJSONObject("anchor")),
            kind = json.getString("kind"),
            label = if (json.isNull("label")) null else json.optString("label"),
            createdAt = json.optLong("createdAt", 0L),
        )
    }
}

/** A user highlight or attached note on a stored revision range; never contains copied prose. */
data class Highlight(
    val id: Long,
    val workId: String,
    val revisionId: Long,
    val startOrdinal: Long,
    val startOffset: Long,
    val endOrdinal: Long,
    val endOffset: Long,
    val color: String?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long,
) {
    companion object {
        fun from(json: JSONObject) = Highlight(
            id = json.getLong("id"),
            workId = json.getString("workId"),
            revisionId = json.getLong("revisionId"),
            startOrdinal = json.getLong("startOrdinal"),
            startOffset = json.getLong("startOffset"),
            endOrdinal = json.getLong("endOrdinal"),
            endOffset = json.getLong("endOffset"),
            color = if (json.isNull("color")) null else json.optString("color"),
            note = if (json.isNull("note")) null else json.optString("note"),
            createdAt = json.optLong("createdAt", 0L),
            updatedAt = json.optLong("updatedAt", 0L),
        )
    }
}

/** User-authored notes and bookmark metadata for the local journal. */
data class ReadingNote(
    val source: String,
    val id: Long,
    val workId: String,
    val workTitle: String,
    val author: String,
    val category: String,
    val revisionId: Long,
    val ordinal: Long,
    val offset: Long,
    val note: String,
    val createdAt: Long,
) {
    companion object {
        fun from(json: JSONObject) = ReadingNote(
            source = json.getString("source"),
            id = json.getLong("id"),
            workId = json.getString("workId"),
            workTitle = json.getString("workTitle"),
            author = json.getString("author"),
            category = json.getString("category"),
            revisionId = json.getLong("revisionId"),
            ordinal = json.getLong("ordinal"),
            offset = json.getLong("offset"),
            note = json.getString("note"),
            createdAt = json.optLong("createdAt", 0L),
        )
    }
}

/** One opt-in local active reading session; no telemetry leaves the device. */
data class ReadingSession(
    val id: Long,
    val workId: String,
    val revisionId: Long,
    val clientSessionId: String,
    val startedAt: Long,
    val endedAt: Long,
    val activeMs: Long,
    val wordsEstimate: Long,
    val createdAt: Long,
) {
    companion object {
        fun from(json: JSONObject) = ReadingSession(
            id = json.getLong("id"),
            workId = json.getString("workId"),
            revisionId = json.getLong("revisionId"),
            clientSessionId = json.getString("clientSessionId"),
            startedAt = json.getLong("startedAt"),
            endedAt = json.getLong("endedAt"),
            activeMs = json.getLong("activeMs"),
            wordsEstimate = json.optLong("wordsEstimate", 0L),
            createdAt = json.optLong("createdAt", 0L),
        )
    }
}

