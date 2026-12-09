package com.litapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.litapp.core.Repo
import com.litapp.data.Anchor
import com.litapp.data.Block
import com.litapp.data.Bookmark
import com.litapp.data.ChapterProgress
import com.litapp.data.ContentsState
import com.litapp.data.GlobalHit
import com.litapp.data.LocalList
import com.litapp.data.Located
import com.litapp.data.ReaderManifest
import com.litapp.data.SearchHit
import com.litapp.data.StorageStats
import com.litapp.data.Work

enum class Route {
    Explore, Search, Library, Account, Details, Reader, Appearance,
    Contents, Find, History, Privacy, ReaderSettings, SaveDestination,
    DeviceLists, Downloads, Offline,
}

data class ReaderState(
    val work: Work,
    val manifest: ReaderManifest,
    val blocks: List<Block>,
    val restored: Located?,
    val restoredAnchor: Anchor?,
    val selectedOrdinal: Long?,
    val selectedOffset: Long,
    val message: String?,
    /** The paragraph the reader must scroll to, which may differ from the stored position. */
    val focusOrdinal: Long? = null,
)

/**
 * Route state for the offline build. Loading happens off the main thread, state
 * lives in one place, and nothing here infers anything about the site.
 */
class AppState(
    private val repo: Repo,
    private val themeStore: ThemeStore,
    private val readerSettingsStore: ReaderSettingsStore,
    private val imagesStore: ImagesStore,
    private val seedJson: String?,
) {
    var ready by mutableStateOf(false)
        private set
    var failure by mutableStateOf<String?>(null)
        private set
    var works by mutableStateOf<List<Work>>(emptyList())
        private set
    var saved by mutableStateOf<List<Work>>(emptyList())
        private set
    var history by mutableStateOf<List<Work>>(emptyList())
        private set

    var tab by mutableStateOf(Route.Explore)
    var selected by mutableStateOf<Work?>(null)
    /** Where Back returns to from a work's details, so a list keeps its place. */
    private var detailsFrom by mutableStateOf(Route.Explore)
    var reader by mutableStateOf<ReaderState?>(null)
        private set
    var contents by mutableStateOf<ContentsState?>(null)
        private set
    var contentsTab by mutableStateOf(0)
    var findWork by mutableStateOf<Work?>(null)
    var findQuery by mutableStateOf("")
    var findHits by mutableStateOf<List<SearchHit>>(emptyList())
        private set
    var saveSheetWork by mutableStateOf<Work?>(null)
    var storageStats by mutableStateOf<StorageStats?>(null)
        private set

    /** Private local lists, and the works in the one being viewed. */
    var lists by mutableStateOf<List<LocalList>>(emptyList())
        private set
    var selectedList by mutableStateOf<LocalList?>(null)
    var listItems by mutableStateOf<List<Work>>(emptyList())
        private set
    /** Works with stored text, which is what "ready offline" means here. */
    var offline by mutableStateOf<List<Work>>(emptyList())
        private set
    var globalQuery by mutableStateOf("")
    var globalHits by mutableStateOf<List<GlobalHit>>(emptyList())
        private set

    var themeMode by mutableStateOf(themeStore.mode)
        private set
    var readerSettings by mutableStateOf(readerSettingsStore.load())
        private set
    var imagesEnabled by mutableStateOf(imagesStore.enabled)
        private set

    suspend fun load() {
        try {
            seedJson?.let { repo.seed(it) }
            works = repo.listWorks("all")
            saved = repo.listWorks("saved")
            history = repo.listWorks("history")
            offline = repo.listWorks("offline")
            lists = repo.lists()
            ready = true
        } catch (error: Throwable) {
            failure = error.message ?: error::class.java.simpleName
        }
    }

    fun chooseImages(enabled: Boolean) {
        imagesEnabled = enabled
        imagesStore.enabled = enabled
    }

    suspend fun refreshLists() {
        lists = repo.lists()
    }

    /** Returns false when the name is blank, because the core rejects it. */
    suspend fun createList(name: String): Boolean {
        if (name.isBlank()) return false
        repo.createList(name)
        refreshLists()
        return true
    }

    suspend fun renameList(id: Long, name: String): Boolean {
        if (name.isBlank()) return false
        repo.renameList(id, name)
        refreshLists()
        selectedList = lists.firstOrNull { it.id == id } ?: selectedList
        return true
    }

    suspend fun deleteList(id: Long) {
        repo.deleteList(id)
        if (selectedList?.id == id) {
            selectedList = null
            listItems = emptyList()
        }
        refreshLists()
    }

    suspend fun moveList(id: Long, position: Long) {
        repo.moveList(id, position)
        refreshLists()
    }

    suspend fun addToList(listId: Long, workId: String): Boolean {
        val added = repo.addToList(listId, workId)
        refreshLists()
        if (selectedList?.id == listId) listItems = repo.listItems(listId)
        return added
    }

    suspend fun removeFromList(listId: Long, workId: String) {
        repo.removeFromList(listId, workId)
        refreshLists()
        if (selectedList?.id == listId) listItems = repo.listItems(listId)
    }

    suspend fun openList(list: LocalList) {
        selectedList = list
        listItems = repo.listItems(list.id)
    }

    /** Cross-work search over stored text only, for the offline screen. */
    suspend fun searchEverywhere(query: String) {
        globalQuery = query
        globalHits = if (query.isBlank()) emptyList() else repo.searchAll(query)
    }

    suspend fun openGlobalHit(hit: GlobalHit) {
        val work = works.firstOrNull { it.id == hit.workId } ?: return
        openReader(work, hit.ordinal, 0L)
    }

    fun chooseTheme(mode: ThemeMode) {
        themeMode = mode
        themeStore.mode = mode
    }

    fun applyReaderSettings(settings: ReaderSettings) {
        readerSettings = settings
        readerSettingsStore.save(settings)
    }

    fun openDetails(work: Work) {
        detailsFrom = tab
        selected = work
        tab = Route.Details
    }

    fun openSaveDestination(work: Work) {
        saveSheetWork = work
        tab = Route.SaveDestination
    }

    fun backToTab() {
        tab = when (tab) {
            Route.Details -> detailsFrom.takeIf { it != Route.Details } ?: Route.Explore
            Route.Reader, Route.Appearance, Route.Privacy -> Route.Explore
            Route.Contents, Route.Find, Route.ReaderSettings -> Route.Reader
            Route.SaveDestination -> Route.Details
            else -> tab
        }
    }

    suspend fun openReader(work: Work, startOrdinal: Long? = null, startOffset: Long = 0L) {
        val manifest = repo.openReader(work.id) ?: return
        val blocks = repo.loadAllBlocks(manifest.revisionId)
        val stored = repo.getPosition(work.id)
        val located = stored?.let { repo.locate(work.id, it) }
        repo.touchHistory(work.id)
        history = repo.listWorks("history")
        // An explicit target wins over the stored position: opening a chapter or a
        // bookmark must land there, not on the last place the reader stopped.
        val focus = startOrdinal ?: located?.ordinal
        reader = ReaderState(
            work = work,
            manifest = manifest,
            blocks = blocks,
            restored = located,
            restoredAnchor = stored,
            selectedOrdinal = focus,
            selectedOffset = if (startOrdinal != null) startOffset else located?.offset ?: 0L,
            message = if (startOrdinal != null) null else restoredCopy(located),
            focusOrdinal = focus,
        )
        tab = Route.Reader
    }

    private fun restoredCopy(located: Located?): String? = when (located?.resolution) {
        null -> null
        "exact" -> "Resumed at your saved position."
        "moved" -> "Resumed near your bookmark."
        "clamped" -> "Resumed at the end of the paragraph."
        else -> "Your bookmark is no longer in this revision."
    }

    fun select(ordinal: Long, offset: Long) {
        val current = reader ?: return
        reader = current.copy(selectedOrdinal = ordinal, selectedOffset = offset)
    }

    suspend fun bookmark(note: String? = null) {
        val current = reader ?: return
        val ordinal = current.selectedOrdinal ?: return
        val anchor = repo.anchorForBlock(current.manifest.revisionId, ordinal, current.selectedOffset)
            ?: return
        repo.addBookmark(current.work.id, anchor, note)
        repo.savePosition(current.work.id, anchor)
        reader = current.copy(
            restored = repo.locate(current.work.id, anchor),
            restoredAnchor = anchor,
            message = "Saved paragraph ${ordinal + 1}, offset ${anchor.utf16Offset}.",
        )
    }

    fun closeReader() {
        reader = null
        tab = Route.Details
    }
    /** Loads chapters, progress and bookmarks for the Contents screen. */
    suspend fun openContents(work: Work, startTab: Int = 0) {
        val manifest = repo.openReader(work.id) ?: return
        val stored = repo.getPosition(work.id)
        val located = stored?.let { repo.locate(work.id, it) }
        val chapters = manifest.chapters.map { chapter ->
            val state = when {
                located == null -> "unread"
                located.ordinal < chapter.firstOrdinal -> "finished"
                located.ordinal >= chapter.firstOrdinal + chapter.blockCount -> "finished"
                else -> "current"
            }
            val percent = if (state == "current" && located != null) {
                val done = located.ordinal - chapter.firstOrdinal
                val fraction = if (located.blockLength > 0) {
                    located.offset.toDouble() / located.blockLength.toDouble()
                } else {
                    1.0
                }
                (((done + fraction) / chapter.blockCount.toDouble()) * 100).toInt().coerceIn(0, 100)
            } else {
                0
            }
            ChapterProgress(
                index = chapter.index,
                title = chapter.title,
                firstOrdinal = chapter.firstOrdinal,
                blockCount = chapter.blockCount,
                state = state,
                percent = percent,
            )
        }
        contents = ContentsState(
            work = work,
            chapters = chapters,
            bookmarks = repo.listBookmarks(work.id),
            anchorOrdinal = located?.ordinal,
        )
        contentsTab = startTab
        tab = Route.Contents
    }

    suspend fun openChapter(work: Work, chapterIndex: Long) {
        val chapter = contents?.chapters?.firstOrNull { it.index == chapterIndex } ?: return
        openReader(work, chapter.firstOrdinal, 0L)
    }

    suspend fun openBookmark(bookmark: Bookmark) {
        openReader(
            workFor(bookmark.workId) ?: return,
            bookmark.anchor.ordinal,
            bookmark.anchor.utf16Offset,
        )
    }

    suspend fun deleteBookmark(bookmark: Bookmark) {
        repo.deleteBookmark(bookmark.id)
        contents = contents?.copy(bookmarks = repo.listBookmarks(bookmark.workId))
    }

    suspend fun setBookmarkNote(bookmark: Bookmark, note: String?) {
        repo.updateBookmark(bookmark.id, note)
        contents = contents?.copy(bookmarks = repo.listBookmarks(bookmark.workId))
    }

    fun openFind(work: Work) {
        findWork = work
        findQuery = ""
        findHits = emptyList()
        tab = Route.Find
    }

    suspend fun searchInWork(query: String) {
        val work = findWork ?: return
        findQuery = query
        findHits = if (query.isBlank()) emptyList() else repo.searchLocal(work.id, query)
    }

    suspend fun openSearchHit(hit: SearchHit) {
        val work = findWork ?: return
        openReader(work, hit.ordinal, 0L)
    }

    suspend fun toggleSaved(work: Work) {
        repo.setSaved(work.id, !repo.isSaved(work.id))
        saved = repo.listWorks("saved")
    }

    fun isSaved(work: Work): Boolean = saved.any { it.id == work.id }

    suspend fun clearHistory() {
        repo.clearHistory()
        history = repo.listWorks("history")
    }

    suspend fun refreshStorageStats() {
        storageStats = repo.storageStats()
    }

    /**
     * True only when the work has a real site identity. Seeded demo works never
     * do, so a public action is never offered for them.
     */
    fun hasSiteIdentity(work: Work): Boolean = !work.coverKey.startsWith("work:")

    private fun workFor(workId: String): Work? = works.firstOrNull { it.id == workId }
}
