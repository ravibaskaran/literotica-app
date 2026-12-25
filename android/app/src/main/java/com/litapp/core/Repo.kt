package com.litapp.core

import com.litapp.data.Anchor
import com.litapp.data.AppendLivePageResult
import com.litapp.data.BackupExportResult
import com.litapp.data.Block
import com.litapp.data.Bookmark
import com.litapp.data.DownloadJob
import com.litapp.data.DownloadStorageUsage
import com.litapp.data.GlobalHit
import com.litapp.data.Highlight
import com.litapp.data.LocalList
import com.litapp.data.Located
import com.litapp.data.MAX_LOCAL_BACKUP_BYTES
import com.litapp.data.PartialReaderOpen
import com.litapp.data.ReaderManifest
import com.litapp.data.ReadingJump
import com.litapp.data.ReadingNote
import com.litapp.data.ReadingQueueItem
import com.litapp.data.ReadingSession
import com.litapp.data.ReadingStateRow
import com.litapp.data.RestorePreview
import com.litapp.data.RestoreSummary
import com.litapp.data.SavedSearch
import com.litapp.data.SearchHit
import com.litapp.data.StorageStats
import com.litapp.data.Work
import org.json.JSONArray
import org.json.JSONObject

/**
 * Typed access to the Rust core. Every call carries the database path, and the
 * core answers with JSON that either holds the result or an `error` string.
 */
class Repo(private val dbPath: String) {

    private fun call(method: String, vararg pairs: Pair<String, Any?>): JSONObject {
        val request = JSONObject().put("method", method).put("dbPath", dbPath)
        for ((key, value) in pairs) {
            request.put(key, value ?: JSONObject.NULL)
        }
        val reply = JSONObject(Native.call(request.toString()))
        val error = reply.optString("error", "")
        if (error.isNotEmpty()) error("core error in $method: $error")
        return reply
    }

    private fun array(reply: JSONObject, key: String): JSONArray =
        reply.optJSONArray(key) ?: JSONArray()

    fun seed(payload: String): Boolean {        val reply = JSONObject(
            Native.call(
                JSONObject()
                    .put("method", "seed")
                    .put("dbPath", dbPath)
                    .put("payload", JSONObject(payload))
                    .toString(),
            ),
        )
        val error = reply.optString("error", "")
        if (error.isNotEmpty()) error("core error in seed: $error")
        return !reply.getBoolean("skipped")
    }

    fun listWorks(collection: String): List<Work> {
        val items = call("list_works", "collection" to collection).optJSONArray("works")
            ?: JSONArray()
        return (0 until items.length()).map { Work.from(items.getJSONObject(it)) }
    }

    fun openWork(workId: String): Work? {
        val reply = call("open_work", "workId" to workId)
        return if (reply.isNull("work")) null else Work.from(reply.getJSONObject("work"))
    }

    fun openReader(workId: String): ReaderManifest? {
        val reply = call("open_reader", "workId" to workId)
        return if (reply.isNull("manifest")) null else ReaderManifest.from(reply.getJSONObject("manifest"))
    }

    fun readBlocks(revisionId: Long, from: Long, limit: Long, byteBudget: Long): List<Block> {
        val reply = call(
            "read_blocks",
            "revisionId" to revisionId,
            "from" to from,
            "limit" to limit,
            "byteBudget" to byteBudget,
        )
        val items = reply.optJSONArray("blocks") ?: JSONArray()
        return (0 until items.length()).map { Block.from(items.getJSONObject(it)) }
    }

    /** Reads every block of a revision through the bounded window API. */
    fun loadAllBlocks(revisionId: Long): List<Block> {
        val out = ArrayList<Block>()
        var from = 0L
        while (true) {
            val page = readBlocks(revisionId, from, 32, 65_536)
            if (page.isEmpty()) break
            out.addAll(page)
            from = page.last().ordinal + 1
        }
        return out
    }

    fun anchorForBlock(revisionId: Long, ordinal: Long, utf16Offset: Long): Anchor? {
        val reply = call(
            "anchor_for_block",
            "revisionId" to revisionId,
            "ordinal" to ordinal,
            "utf16Offset" to utf16Offset,
        )
        return if (reply.isNull("anchor")) null else Anchor.from(reply.getJSONObject("anchor"))
    }

    fun locate(workId: String, anchor: Anchor): Located =
        Located.from(call("locate", "workId" to workId, "anchor" to anchor.toJson()))

    fun savePosition(workId: String, anchor: Anchor) {
        call("save_position", "workId" to workId, "anchor" to anchor.toJson())
    }

    fun getPosition(workId: String): Anchor? {
        val reply = call("get_position", "workId" to workId)
        return if (reply.isNull("anchor")) null else Anchor.from(reply.getJSONObject("anchor"))
    }

    fun addBookmark(workId: String, anchor: Anchor, note: String?): Long =
        call("add_bookmark", "workId" to workId, "anchor" to anchor.toJson(), "note" to note)
            .getLong("id")

    fun listBookmarks(workId: String): List<Bookmark> {
        val items = call("list_bookmarks", "workId" to workId).optJSONArray("bookmarks") ?: JSONArray()
        return (0 until items.length()).map { Bookmark.from(items.getJSONObject(it)) }
    }

    fun deleteBookmark(id: Long) {
        call("delete_bookmark", "id" to id)
    }

    fun updateBookmark(id: Long, note: String?) {
        call("update_bookmark", "id" to id, "note" to note)
    }

    fun clearHistory(): Long = call("clear_history").getLong("deleted")

    fun storageStats(): StorageStats =
        StorageStats.from(call("storage_stats").getJSONObject("stats"))

    fun setSaved(workId: String, saved: Boolean) {
        call("set_saved", "workId" to workId, "saved" to saved)
    }

    fun isSaved(workId: String): Boolean =
        call("is_saved", "workId" to workId).getBoolean("saved")

    fun touchHistory(workId: String) {
        call("touch_history", "workId" to workId)
    }

    fun searchLocal(workId: String, query: String, limit: Long = 50): List<SearchHit> {
        val items = call("search_local", "workId" to workId, "query" to query, "limit" to limit)
            .optJSONArray("hits") ?: JSONArray()
        return (0 until items.length()).map {
            val item = items.getJSONObject(it)
            SearchHit(ordinal = item.getLong("ordinal"), snippet = item.getString("snippet"))
        }
    }

    /** Full-text search across every stored work. */
    fun searchAll(query: String, limit: Long = 50): List<GlobalHit> {
        val items = call("search_all", "query" to query, "limit" to limit)
            .optJSONArray("hits") ?: JSONArray()
        return (0 until items.length()).map { GlobalHit.from(items.getJSONObject(it)) }
    }

    fun lists(): List<LocalList> {
        val items = call("list_lists").optJSONArray("lists") ?: JSONArray()
        return (0 until items.length()).map { LocalList.from(items.getJSONObject(it)) }
    }

    fun createList(name: String): Long = call("create_list", "name" to name).getLong("id")

    fun renameList(id: Long, name: String) {
        call("rename_list", "id" to id, "name" to name)
    }

    fun deleteList(id: Long) {
        call("delete_list", "id" to id)
    }

    fun moveList(id: Long, position: Long) {
        call("move_list", "id" to id, "position" to position)
    }

    /** False when the work is already in the list. */
    fun addToList(listId: Long, workId: String): Boolean =
        call("add_to_list", "listId" to listId, "workId" to workId).getBoolean("added")

    fun removeFromList(listId: Long, workId: String) {
        call("remove_from_list", "listId" to listId, "workId" to workId)
    }

    fun listItems(listId: Long): List<Work> {
        val items = call("list_items", "listId" to listId).optJSONArray("works") ?: JSONArray()
        return (0 until items.length()).map { Work.from(items.getJSONObject(it)) }
    }

    fun exportLocalMetadataBackup(): BackupExportResult =
        BackupExportResult.from(call("export_local_metadata_backup"))

    fun previewLocalMetadataRestore(backupJson: String): RestorePreview {
        require(backupJson.toByteArray(Charsets.UTF_8).size <= MAX_LOCAL_BACKUP_BYTES) {
            "backup exceeds maximum size"
        }
        return RestorePreview.from(
            call("preview_local_metadata_restore", "backupJson" to backupJson).getJSONObject("preview"),
        )
    }

    fun restoreLocalMetadataBackup(backupJson: String): RestoreSummary {
        require(backupJson.toByteArray(Charsets.UTF_8).size <= MAX_LOCAL_BACKUP_BYTES) {
            "backup exceeds maximum size"
        }
        return RestoreSummary.from(
            call("restore_local_metadata_backup", "backupJson" to backupJson).getJSONObject("summary"),
        )
    }

    fun upsertLiveWork(
        workId: String,
        coverKey: String,
        title: String,
        author: String,
        category: String,
        contentType: String,
        sourceId: String,
        chapters: List<Pair<String, List<String>>>,
        markDownloaded: Boolean,
        downloadGeneration: Long? = null,
    ): Work {
        val chapterArray = JSONArray()
        for ((chapterTitle, paragraphs) in chapters) {
            val paragraphArray = JSONArray()
            paragraphs.forEach(paragraphArray::put)
            chapterArray.put(JSONObject().put("title", chapterTitle).put("paragraphs", paragraphArray))
        }
        val payload = JSONObject()
            .put("workId", workId)
            .put("coverKey", coverKey)
            .put("title", title)
            .put("author", author)
            .put("category", category)
            .put("contentType", contentType)
            .put("sourceId", sourceId)
            .put("chapters", chapterArray)
            .put("markDownloaded", markDownloaded)
        if (downloadGeneration != null) {
            payload.put("downloadGeneration", downloadGeneration)
        }
        return Work.from(call("upsert_live_work", "payload" to payload).getJSONObject("work"))
    }

    fun beginPartialLiveWork(
        workId: String,
        coverKey: String,
        title: String,
        author: String,
        category: String,
        contentType: String,
        sourceId: String,
        pagesTotal: Int,
        firstPage: List<String>,
    ): PartialReaderOpen {
        val firstPageArray = JSONArray()
        firstPage.forEach(firstPageArray::put)
        val payload = JSONObject()
            .put("workId", workId)
            .put("coverKey", coverKey)
            .put("title", title)
            .put("author", author)
            .put("category", category)
            .put("contentType", contentType)
            .put("sourceId", sourceId)
            .put("pagesTotal", pagesTotal)
            .put("firstPage", firstPageArray)
        return PartialReaderOpen.from(call("begin_partial_live_work", "payload" to payload))
    }

    fun appendLivePage(
        workId: String,
        revisionId: Long,
        pageNumber: Int,
        paragraphs: List<String>,
    ): AppendLivePageResult {
        val array = JSONArray()
        paragraphs.forEach(array::put)
        return AppendLivePageResult.from(
            call(
                "append_live_page",
                "workId" to workId,
                "revisionId" to revisionId,
                "pageNumber" to pageNumber,
                "paragraphs" to array,
            ),
        )
    }

    fun evictStalePartialSessions(cutoffCreatedAt: Long): Long =
        call("evict_partial_sessions", "cutoffCreatedAt" to cutoffCreatedAt).optLong("removed", 0L)

    fun hasDownloadedCopy(workId: String): Boolean {
        val reply = call("download_status", "downloadId" to workId)
        return !reply.has("coreError") && reply.optBoolean("downloaded", false)
    }

    fun removeDownload(workId: String): Boolean {
        val reply = call("remove_download", "downloadId" to workId)
        return !reply.has("coreError") && reply.optBoolean("removed", false)
    }

    fun enqueueDownloadJob(
        workId: String,
        slug: String,
        title: String,
        author: String,
        category: String,
        contentType: String,
        allowDownload: Boolean,
    ): DownloadJob {
        val input = JSONObject()
            .put("workId", workId)
            .put("slug", slug)
            .put("title", title)
            .put("author", author)
            .put("category", category)
            .put("contentType", contentType)
            .put("allowDownload", allowDownload)
        return DownloadJob.from(
            call("enqueue_download", "input" to input).getJSONObject("job"),
        )
    }

    fun listDownloadJobs(): List<DownloadJob> {
        val items = call("list_download_jobs").optJSONArray("jobs") ?: JSONArray()
        return (0 until items.length()).map { DownloadJob.from(items.getJSONObject(it)) }
    }

    fun getDownloadJob(workId: String): DownloadJob? {
        val reply = call("get_download_job_row", "workId" to workId)
        return if (reply.isNull("job")) null else DownloadJob.from(reply.getJSONObject("job"))
    }

    fun startDownloadJob(workId: String, generation: Long) {
        call("start_download", "workId" to workId, "generation" to generation)
    }

    fun setDownloadJobProgress(workId: String, generation: Long, pagesDone: Int, pagesTotal: Int) {
        call(
            "set_download_progress",
            "workId" to workId,
            "generation" to generation,
            "pagesDone" to pagesDone,
            "pagesTotal" to pagesTotal,
        )
    }

    fun pauseDownloadJob(workId: String, generation: Long) {
        call("pause_download_job", "workId" to workId, "generation" to generation)
    }

    fun waitDownloadJob(workId: String, generation: Long, reason: String) {
        call("wait_download_job", "workId" to workId, "generation" to generation, "reason" to reason)
    }

    fun failDownloadJob(workId: String, generation: Long, message: String) {
        call("fail_download_job", "workId" to workId, "generation" to generation, "message" to message)
    }

    fun resumeDownloadJob(workId: String): DownloadJob =
        DownloadJob.from(call("resume_download_job", "workId" to workId).getJSONObject("job"))

    fun cancelDownloadJob(workId: String) {
        call("cancel_download_job", "workId" to workId)
    }

    fun recoverInterruptedDownloadJobs(): List<DownloadJob> {
        val items = call("recover_interrupted_download_jobs").optJSONArray("jobs") ?: JSONArray()
        return (0 until items.length()).map { DownloadJob.from(items.getJSONObject(it)) }
    }

    fun downloadStorage(): DownloadStorageUsage =
        DownloadStorageUsage.from(call("download_storage").getJSONObject("storage"))

    fun saveSearch(name: String, payload: String): SavedSearch =
        SavedSearch.from(call("save_search", "name" to name, "payload" to payload).getJSONObject("search"))

    fun listSavedSearches(): List<SavedSearch> {
        val items = call("list_saved_searches").optJSONArray("items") ?: JSONArray()
        return (0 until items.length()).map { SavedSearch.from(items.getJSONObject(it)) }
    }

    fun renameSavedSearch(id: Long, newName: String): SavedSearch =
        SavedSearch.from(call("rename_saved_search", "id" to id, "newName" to newName).getJSONObject("search"))

    fun deleteSavedSearch(id: Long) {
        call("delete_saved_search", "id" to id)
    }

    fun getSearchPref(key: String): String? {
        val reply = call("get_search_pref", "key" to key)
        return if (reply.isNull("value")) null else reply.optString("value").takeIf { it.isNotBlank() }
    }

    fun setSearchPref(key: String, value: String?) {
        call("set_search_pref", "key" to key, "value" to value.orEmpty())
    }

    fun clearSearchPref(key: String) {
        call("clear_search_pref", "key" to key)
    }

    fun setReadingStatus(workId: String, status: String, source: String) {
        call("set_reading_status", "workId" to workId, "status" to status, "source" to source)
    }

    fun listReadingStates(): List<ReadingStateRow> {
        val items = call("list_reading_states").optJSONArray("items") ?: JSONArray()
        return (0 until items.length()).map { ReadingStateRow.from(items.getJSONObject(it)) }
    }

    fun getReadingState(workId: String): ReadingStateRow? {
        val reply = call("get_reading_state", "workId" to workId)
        return if (reply.isNull("state")) null else ReadingStateRow.from(reply.getJSONObject("state"))
    }

    fun enqueueReadingQueue(
        workId: String,
        slug: String,
        title: String,
        author: String,
        category: String,
        contentType: String,
    ): ReadingQueueItem {
        val input = JSONObject()
            .put("workId", workId)
            .put("slug", slug)
            .put("title", title)
            .put("author", author)
            .put("category", category)
            .put("contentType", contentType)
        return ReadingQueueItem.from(
            call("enqueue_reading_queue", "input" to input).getJSONObject("item"),
        )
    }

    fun listReadingQueue(): List<ReadingQueueItem> {
        val items = call("list_reading_queue").optJSONArray("items") ?: JSONArray()
        return (0 until items.length()).map { ReadingQueueItem.from(items.getJSONObject(it)) }
    }

    fun removeReadingQueue(workId: String) {
        call("remove_reading_queue", "workId" to workId)
    }

    fun moveReadingQueue(workId: String, direction: Int) {
        call("move_reading_queue", "workId" to workId, "direction" to direction)
    }

    fun pushReadingJump(workId: String, anchor: Anchor, kind: String, label: String? = null): ReadingJump {
        val input = JSONObject()
            .put("workId", workId)
            .put("anchor", anchor.toJson())
            .put("kind", kind)
            .put("label", label)
        return ReadingJump.from(call("push_reading_jump", "input" to input).getJSONObject("jump"))
    }

    fun listReadingJumps(workId: String): List<ReadingJump> {
        val items = call("list_reading_jumps", "workId" to workId).optJSONArray("jumps") ?: JSONArray()
        return (0 until items.length()).map { ReadingJump.from(items.getJSONObject(it)) }
    }

    fun deleteReadingJump(id: Long) {
        call("delete_reading_jump", "id" to id)
    }

    fun clearReadingJumps(workId: String) {
        call("clear_reading_jumps", "workId" to workId)
    }

    fun addHighlight(
        workId: String,
        revisionId: Long,
        startOrdinal: Long,
        startOffset: Long,
        endOrdinal: Long,
        endOffset: Long,
        color: String? = null,
        note: String? = null,
    ): Highlight {
        val input = JSONObject()
            .put("workId", workId)
            .put("revisionId", revisionId)
            .put("startOrdinal", startOrdinal)
            .put("startOffset", startOffset)
            .put("endOrdinal", endOrdinal)
            .put("endOffset", endOffset)
            .put("color", color)
            .put("note", note)
        return Highlight.from(call("add_highlight", "input" to input).getJSONObject("highlight"))
    }

    fun listHighlights(workId: String): List<Highlight> {
        val items = call("list_highlights", "workId" to workId).optJSONArray("highlights") ?: JSONArray()
        return (0 until items.length()).map { Highlight.from(items.getJSONObject(it)) }
    }

    fun updateHighlight(id: Long, color: String?, note: String?): Highlight? {
        val reply = call("update_highlight", "id" to id, "color" to color, "note" to note)
        return if (reply.isNull("highlight")) null else Highlight.from(reply.getJSONObject("highlight"))
    }

    fun deleteHighlight(id: Long) {
        call("delete_highlight", "id" to id)
    }

    fun listReadingNotes(): List<ReadingNote> {
        val items = call("list_reading_notes").optJSONArray("notes") ?: JSONArray()
        return (0 until items.length()).map { ReadingNote.from(items.getJSONObject(it)) }
    }

    fun saveReadingSession(
        workId: String,
        revisionId: Long,
        clientSessionId: String,
        startedAt: Long,
        endedAt: Long,
        activeMs: Long,
        wordsEstimate: Long,
    ): ReadingSession {
        val input = JSONObject()
            .put("workId", workId)
            .put("revisionId", revisionId)
            .put("clientSessionId", clientSessionId)
            .put("startedAt", startedAt)
            .put("endedAt", endedAt)
            .put("activeMs", activeMs)
            .put("wordsEstimate", wordsEstimate)
        return ReadingSession.from(call("save_reading_session", "input" to input).getJSONObject("session"))
    }

    fun listReadingSessions(): List<ReadingSession> {
        val items = call("list_reading_sessions").optJSONArray("sessions") ?: JSONArray()
        return (0 until items.length()).map { ReadingSession.from(items.getJSONObject(it)) }
    }

    fun clearReadingSessions() {
        call("clear_reading_sessions")
    }
}
