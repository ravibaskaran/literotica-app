package com.litapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.litapp.core.Repo
import com.litapp.core.FixtureDownloadPreview
import com.litapp.data.Anchor
import com.litapp.data.BackupExportResult
import com.litapp.data.Block
import com.litapp.data.Bookmark
import com.litapp.data.ChapterProgress
import com.litapp.data.ContentsState
import com.litapp.data.FixtureSearch
import com.litapp.data.FixtureSearchRequests
import com.litapp.data.GlobalHit
import com.litapp.data.LocalList
import com.litapp.data.Located
import com.litapp.data.ReaderManifest
import com.litapp.data.ReaderWindowModel
import com.litapp.data.RestorePreview
import com.litapp.data.RestoreSummary
import com.litapp.data.SearchHit
import com.litapp.data.SearchCursor
import com.litapp.data.SearchConstraint
import com.litapp.data.SearchFilters
import com.litapp.data.SearchListPosition
import com.litapp.data.SearchOutcome
import com.litapp.data.SearchSort
import com.litapp.data.SearchSpec
import com.litapp.data.normalizeSearchTags
import com.litapp.data.StorageStats
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class Route {
    Browse, LiveAccount,
    Explore, Search, AdvancedFilters, Library, Account, Details, Reader, Appearance,
    Contents, Find, History, Privacy, ReaderSettings, SaveDestination,
    DeviceLists, Downloads, Offline, Categories, CategoryFeed, Tags, TagResults,
    FixtureSeries, FixtureAuthor, Awards, FixtureFeedback,
    MemberActivity, MemberLists, AuthorWorkspace, ManageWorks, MemberSettings, Audio,
}

internal fun maySaveProsePosition(
    sampledWorkId: String,
    sampledRevisionId: Long,
    sampledEpoch: Long,
    currentWorkId: String,
    currentRevisionId: Long,
    currentEpoch: Long,
    contentType: String,
): Boolean = sampledWorkId == currentWorkId &&
    sampledRevisionId > 0L && sampledRevisionId == currentRevisionId &&
    sampledEpoch == currentEpoch &&
    contentType != "poetry" && contentType != "audio"

data class ReaderPositionTarget(val ordinal: Long, val utf16Offset: Long)

internal fun readerResumeOrdinal(
    passivePosition: ReaderPositionTarget?,
    explicitOrdinal: Long?,
    restoredOrdinal: Long?,
): Long? = passivePosition?.ordinal ?: explicitOrdinal ?: restoredOrdinal

internal fun readerResumeOffset(passivePosition: ReaderPositionTarget?, explicitOffset: Long): Long =
    passivePosition?.utf16Offset ?: explicitOffset

internal fun readerReturnRoute(origin: Route, previous: Route): Route = when (origin) {
    Route.Reader, Route.Contents, Route.Find, Route.ReaderSettings -> previous
    else -> origin
}

data class ReaderState(
    val epoch: Long,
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
    val window: ReaderWindowModel? = null,
    /** Latest passive progress, distinct from the explicit selected/bookmark marker. */
    val passivePosition: ReaderPositionTarget? = null,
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

    var tab by mutableStateOf(Route.Browse)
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
    private var saveFrom = Route.Details
    private var audioFrom = Route.Details
    private var readerFrom = Route.Browse
    private var readerEpoch = 0L
    var audioWork by mutableStateOf<Work?>(null)
        private set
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

    var searchSpec by mutableStateOf(SearchSpec())
        private set
    var searchDraftQuery by mutableStateOf("")
        private set
    var searchAdvancedQuery by mutableStateOf("")
        private set
    var searchAdvancedTagsText by mutableStateOf("")
        private set
    var searchHasSubmitted by mutableStateOf(false)
        private set
    private var searchOrigin by mutableStateOf<Route?>(null)
    val searchFromBrowse: Boolean get() = searchOrigin != null
    var searchEntryFocusRequested by mutableStateOf(false)
        private set
    var searchCorpus by mutableStateOf<List<Work>>(emptyList())
        private set
    var searchableStories by mutableStateOf<List<Work>>(emptyList())
        private set
    var searchPage by mutableStateOf(FixtureSearch.page(emptyList(), searchSpec))
        private set
    var searchPending by mutableStateOf(false)
        private set
    var searchCancelled by mutableStateOf(false)
        private set
    var searchFailure by mutableStateOf<String?>(null)
        private set
    var searchUnsupportedConstraint by mutableStateOf<SearchConstraint?>(null)
        private set
    var searchGeneration by mutableStateOf(0L)
        private set
    var searchListPosition by mutableStateOf(SearchListPosition())
        private set
    val searchListFirstVisibleIndex: Int get() = searchListPosition.index
    val searchListFirstVisibleOffset: Int get() = searchListPosition.offset
    private val searchRequests = FixtureSearchRequests()
    private var requestedSearchCursor: SearchCursor? = null
    var searchDraftFilters by mutableStateOf(SearchFilters())
        private set
    var searchDraftSort by mutableStateOf(SearchSort.Title)
        private set

    var themeMode by mutableStateOf(themeStore.mode)
        private set
    var readerSettings by mutableStateOf(readerSettingsStore.load())
        private set
    var imagesEnabled by mutableStateOf(imagesStore.enabled)
        private set

    suspend fun load() {
        failure = null
        try {
            seedJson?.let { repo.seed(it) }
            works = repo.listWorks("all")
            val seededKeys = seedJson?.let { payload ->
                val seedWorks = JSONObject(payload).optJSONArray("works")
                if (seedWorks == null) emptySet() else (0 until seedWorks.length()).mapNotNull { index ->
                    seedWorks.optJSONObject(index)?.optString("key")?.takeIf(String::isNotBlank)
                }.toSet()
            }.orEmpty()
            searchCorpus = FixtureSearch.bundledWorks(works, seededKeys).filterNot(Work::isDeferredMedia)
            searchableStories = FixtureSearch.readableStories(searchCorpus)
            saved = repo.listWorks("saved")
            history = repo.listWorks("history")
            offline = repo.listWorks("offline")
            lists = repo.lists()
            if (searchHasSubmitted) requestSearch(requestedSearchCursor)
            ready = true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            failure = error.message ?: error::class.java.simpleName
        }
    }

    suspend fun refreshDownloads() {
        offline = repo.listWorks("offline")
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

    fun searchQuery(query: String) {
        searchDraftQuery = query
    }

    fun openSearch(fromBrowse: Boolean) {
        searchOrigin = if (fromBrowse) tab else null
        searchEntryFocusRequested = fromBrowse
        tab = Route.Search
    }

    fun consumeSearchEntryFocus() {
        searchEntryFocusRequested = false
    }

    fun submitSearch() {
        searchSpec = searchSpec.copy(query = searchDraftQuery)
        searchHasSubmitted = true
        requestSearch(resetPosition = true)
    }

    fun openSearchFilters() {
        searchAdvancedQuery = searchDraftQuery
        searchDraftFilters = searchSpec.filters
        searchAdvancedTagsText = searchDraftFilters.tags.sorted().joinToString(", ")
        searchDraftSort = searchSpec.sort
        tab = Route.AdvancedFilters
    }

    fun editSearchFilters(filters: SearchFilters) {
        searchDraftFilters = filters
    }

    fun editSearchAdvancedQuery(query: String) {
        searchAdvancedQuery = query
    }

    fun editSearchTags(input: String) {
        searchAdvancedTagsText = input
        searchDraftFilters = searchDraftFilters.copy(tags = normalizeSearchTags(input))
    }

    fun applySearchFilters() {
        searchDraftQuery = searchAdvancedQuery
        searchSpec = searchSpec.copy(query = searchDraftQuery, filters = searchDraftFilters, sort = searchDraftSort)
        searchHasSubmitted = true
        requestSearch(resetPosition = true)
        tab = Route.Search
    }

    fun resetSearchFilters() {
        searchDraftFilters = SearchFilters()
        searchAdvancedTagsText = ""
        searchDraftSort = SearchSort.Title
    }

    fun clearSearchFilters() {
        searchAdvancedQuery = searchDraftQuery
        resetSearchFilters()
        applySearchFilters()
    }

    fun editSearchSort(sort: SearchSort) {
        searchDraftSort = sort
    }

    fun searchPage(cursor: SearchCursor) {
        requestSearch(cursor, resetPosition = true)
    }

    private fun requestSearch(cursor: SearchCursor? = null, resetPosition: Boolean = false) {
        val spec = searchSpec
        val unsupported = spec.unsupportedConstraint(FixtureSearch.capabilities)
        if (unsupported != null) {
            searchGeneration = searchRequests.cancel()
            requestedSearchCursor = null
            searchHasSubmitted = true
            searchPending = false
            searchCancelled = false
            searchFailure = null
            searchUnsupportedConstraint = unsupported
            return
        }
        if (cursor != null && cursor.spec != spec) {
            searchGeneration = searchRequests.cancel()
            requestedSearchCursor = null
            searchPending = false
            searchCancelled = false
            searchFailure = "Search changed. Apply the current filters before paging."
            searchUnsupportedConstraint = null
            return
        }

        requestedSearchCursor = cursor
        if (resetPosition) searchListPosition = SearchListPosition()
        searchPending = true
        searchCancelled = false
        searchFailure = null
        searchUnsupportedConstraint = null
        val stories = searchableStories
        val request = searchRequests.submit(
            spec = spec,
            search = { FixtureSearch.search(stories, spec, cursor) },
            onResult = { outcome ->
                when (outcome) {
                    is SearchOutcome.Results -> searchPage = outcome.page
                    is SearchOutcome.Unsupported -> searchUnsupportedConstraint = outcome.constraint
                }
                searchPending = false
            },
            onFailure = { error ->
                searchFailure = error.message ?: error::class.java.simpleName
                searchPending = false
            },
        )
        searchGeneration = request.generation
    }

    fun cancelSearch() {
        if (!searchPending) return
        searchGeneration = searchRequests.cancel()
        searchPending = false
        searchCancelled = true
    }

    fun searchAgain() {
        requestSearch(requestedSearchCursor)
    }

    fun closeSearch() = searchRequests.close()

    fun saveSearchListPosition(index: Int, offset: Int) {
        searchListPosition = searchListPosition.save(index, offset)
    }

    fun openSaveDestination(work: Work) {
        saveSheetWork = work
        saveFrom = if (tab == Route.Reader) Route.Reader else Route.Details
        tab = Route.SaveDestination
    }

    fun backToTab() {
        tab = when (tab) {
            Route.Details -> detailsFrom.takeIf { it != Route.Details } ?: Route.Explore
            Route.Search -> searchOrigin?.also { searchOrigin = null } ?: Route.Search
            Route.AdvancedFilters -> Route.Search
            Route.Reader -> readerFrom
            Route.Privacy, Route.History, Route.DeviceLists, Route.Offline, Route.Downloads -> Route.Library
            Route.Appearance -> Route.Library
            Route.Contents, Route.Find, Route.ReaderSettings -> Route.Reader
            Route.SaveDestination -> saveFrom
            Route.Audio -> audioFrom
            Route.ManageWorks -> Route.AuthorWorkspace
            Route.MemberActivity, Route.MemberLists, Route.AuthorWorkspace, Route.MemberSettings -> Route.Account
            else -> tab
        }
    }

    suspend fun openReader(work: Work, startOrdinal: Long? = null, startOffset: Long = 0L) {
        val epoch = ++readerEpoch
        val origin = tab
        if (work.contentType == "audio") {
            audioWork = work
            audioFrom = tab
            tab = Route.Audio
            return
        }
        val manifest = repo.openReader(work.id) ?: run {
            if (tab == origin) openDetails(work)
            return
        }
        val window = if (work.contentType != "poetry" && manifest.blockCount in 257L..Int.MAX_VALUE.toLong() - 1) {
            ReaderWindowModel(manifest)
        } else null
        val blocks = if (window == null) repo.loadAllBlocks(manifest.revisionId) else emptyList()
        val stored = repo.getPosition(work.id)
        val located = stored?.let { repo.locate(work.id, it) }
        repo.touchHistory(work.id)
        history = repo.listWorks("history")
        // An explicit target wins over the stored position: opening a chapter or a
        // bookmark must land there, not on the last place the reader stopped.
        val focus = startOrdinal ?: located?.ordinal
        if (tab != origin || readerEpoch != epoch) return
        readerFrom = readerReturnRoute(origin, readerFrom)
        reader = ReaderState(
            epoch = epoch,
            work = work,
            manifest = manifest,
            blocks = blocks,
            restored = located,
            restoredAnchor = stored,
            selectedOrdinal = focus,
            selectedOffset = if (startOrdinal != null) startOffset else located?.offset ?: 0L,
            message = if (startOrdinal != null) null else restoredCopy(located),
            focusOrdinal = focus,
            window = window,
        )
        tab = Route.Reader
    }

    internal suspend fun loadReaderBlock(window: ReaderWindowModel, ordinal: Long): Block? =
        withContext(Dispatchers.IO) {
            window.blockAt(ordinal) { from, limit, budget ->
                repo.readBlocks(window.manifest.revisionId, from, limit, budget)
            }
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

    /** Save a position inside a stanza without creating an additional bookmark. */
    suspend fun savePoetryPosition(ordinal: Long, offset: Long) {
        val current = reader ?: return
        if (current.work.contentType != "poetry") return
        val anchor = repo.anchorForBlock(current.manifest.revisionId, ordinal, offset) ?: return
        repo.savePosition(current.work.id, anchor)
        if (reader?.work?.id == current.work.id) {
            reader = reader?.copy(selectedOrdinal = ordinal, selectedOffset = anchor.utf16Offset, focusOrdinal = ordinal)
        }
    }

    /**
     * Persist passive prose progress only for the reader/revision that produced
     * the viewport sample. The Rust anchor API rejects missing revisions and
     * out-of-range ordinals/offsets; keep those failures from replacing a valid
     * last position.
     */
    fun saveProsePosition(workId: String, revisionId: Long, epoch: Long, ordinal: Long, offset: Long): Boolean {
        if (!maySaveProsePosition(workId, revisionId, epoch, reader?.work?.id ?: workId,
                reader?.manifest?.revisionId ?: revisionId, reader?.epoch ?: readerEpoch,
                reader?.work?.contentType ?: "prose") || readerEpoch != epoch) return false
        return try {
            val anchor = repo.anchorForBlock(revisionId, ordinal, offset) ?: return false
            if (anchor.revisionId != revisionId || anchor.ordinal != ordinal) return false
            val latest = reader
            if (readerEpoch != epoch || latest?.let {
                    !maySaveProsePosition(workId, revisionId, epoch, it.work.id, it.manifest.revisionId, it.epoch, it.work.contentType)
                } == true) return false
            repo.savePosition(workId, anchor)
            if (readerEpoch == epoch) {
                reader = reader?.takeIf { it.epoch == epoch }?.copy(
                    passivePosition = ReaderPositionTarget(ordinal, anchor.utf16Offset),
                )
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun bookmark(note: String? = null) {
        val current = reader ?: return
        val ordinal = current.selectedOrdinal ?: return
        val anchor = repo.anchorForBlock(current.manifest.revisionId, ordinal, current.selectedOffset)
            ?: return
        repo.addBookmark(current.work.id, anchor, note)
        reader = current.copy(
            restored = repo.locate(current.work.id, anchor),
            restoredAnchor = anchor,
            message = "Saved paragraph ${ordinal + 1}, offset ${anchor.utf16Offset}.",
        )
    }

    fun closeReader() {
        reader = null
        tab = readerFrom
    }
    /** Loads chapters, progress and bookmarks for the Contents screen. */
    suspend fun openContents(work: Work, startTab: Int = 0) {
        val manifest = repo.openReader(work.id) ?: return
        val stored = repo.getPosition(work.id)
        val located = stored?.let { repo.locate(work.id, it) }
        val chapters = manifest.chapters.map { chapter ->
            val state = chapterState(located?.ordinal, chapter.firstOrdinal, chapter.blockCount)
            val percent = chapterPercent(
                state = state,
                positionOrdinal = located?.ordinal,
                offset = located?.offset ?: 0L,
                blockLength = located?.blockLength ?: 0L,
                firstOrdinal = chapter.firstOrdinal,
                blockCount = chapter.blockCount,
            )
            ChapterProgress(
                index = chapter.index,
                title = chapter.title,
                firstOrdinal = chapter.firstOrdinal,
                blockCount = chapter.blockCount,
                state = state.name.lowercase(),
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
        readerFrom = readerReturnRoute(tab, readerFrom)
        tab = Route.Contents
    }

    suspend fun openChapter(work: Work, chapterIndex: Long) {
        val chapter = contents?.chapters?.firstOrNull { it.index == chapterIndex } ?: return
        openReader(work, chapter.firstOrdinal, 0L)
    }

    suspend fun openBookmark(bookmark: Bookmark) {
        val work = repo.openWork(bookmark.workId) ?: return
        val target = repo.locate(work.id, bookmark.anchor)
        openReader(work, target.ordinal, target.offset)
        reader = reader?.copy(message = when (target.resolution) {
            "exact" -> "Opened your bookmark."
            "moved" -> "Opened your bookmark in its new position."
            "clamped" -> "Opened the closest surviving position."
            else -> "Your bookmark is no longer in this revision."
        })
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
        readerFrom = readerReturnRoute(tab, readerFrom)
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

    suspend fun exportLocalMetadataBackup(): BackupExportResult = withContext(Dispatchers.IO) {
        repo.exportLocalMetadataBackup()
    }

    suspend fun previewLocalMetadataRestore(backupJson: String): RestorePreview = withContext(Dispatchers.IO) {
        repo.previewLocalMetadataRestore(backupJson)
    }

    suspend fun restoreLocalMetadataBackup(backupJson: String): RestoreSummary {
        val summary = withContext(Dispatchers.IO) { repo.restoreLocalMetadataBackup(backupJson) }
        val updatedWorks = withContext(Dispatchers.IO) { repo.listWorks("all") }
        val updatedSaved = withContext(Dispatchers.IO) { repo.listWorks("saved") }
        val updatedHistory = withContext(Dispatchers.IO) { repo.listWorks("history") }
        val updatedOffline = withContext(Dispatchers.IO) { repo.listWorks("offline") }
        val updatedLists = withContext(Dispatchers.IO) { repo.lists() }
        val currentSelectedList = selectedList?.let { current ->
            updatedLists.firstOrNull { it.id == current.id } ?: updatedLists.firstOrNull { it.name == current.name }
        }
        val updatedListItems = currentSelectedList?.let { list ->
            withContext(Dispatchers.IO) { repo.listItems(list.id) }
        }.orEmpty()
        val updatedStats = withContext(Dispatchers.IO) { repo.storageStats() }
        works = updatedWorks
        saved = updatedSaved
        history = updatedHistory
        offline = updatedOffline
        lists = updatedLists
        selectedList = currentSelectedList
        listItems = updatedListItems
        storageStats = updatedStats
        selected = selected?.let { current -> updatedWorks.firstOrNull { it.id == current.id } ?: current }
        reader = null
        contents = null
        return summary
    }

    /**
     * True only when the work has a real site identity. Seeded demo works never
     * do, so a public action is never offered for them.
     */
    fun hasSiteIdentity(work: Work): Boolean =
        work.id != FixtureDownloadPreview.workId && !work.coverKey.startsWith("work:")

    private fun workFor(workId: String): Work? = works.firstOrNull { it.id == workId }
}
