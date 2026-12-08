package com.litapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.litapp.core.Repo
import com.litapp.data.Anchor
import com.litapp.data.Block
import com.litapp.data.Located
import com.litapp.data.ReaderManifest
import com.litapp.data.Work

enum class Route { Explore, Search, Library, Account, Details, Reader, Appearance }

data class ReaderState(
    val work: Work,
    val manifest: ReaderManifest,
    val blocks: List<Block>,
    val restored: Located?,
    val restoredAnchor: Anchor?,
    val selectedOrdinal: Long?,
    val selectedOffset: Long,
    val message: String?,
)

/**
 * Route state for the first offline build. The plan's ViewModel layer arrives
 * with the M2 browser work; until then this holder keeps the same shape:
 * state in one place, loading off the main thread, nothing inferred about the
 * site.
 */
class AppState(
    private val repo: Repo,
    private val themeStore: ThemeStore,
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
    var reader by mutableStateOf<ReaderState?>(null)
        private set
    var themeMode by mutableStateOf(themeStore.mode)
        private set

    suspend fun load() {
        try {
            seedJson?.let { repo.seed(it) }
            works = repo.listWorks("all")
            saved = repo.listWorks("saved")
            history = repo.listWorks("history")
            ready = true
        } catch (error: Throwable) {
            failure = error.message ?: error::class.java.simpleName
        }
    }

    fun chooseTheme(mode: ThemeMode) {
        themeMode = mode
        themeStore.mode = mode
    }

    fun openDetails(work: Work) {
        selected = work
        tab = Route.Details
    }

    fun backToTab() {
        tab = when (tab) {
            Route.Details, Route.Reader, Route.Appearance -> Route.Explore
            else -> tab
        }
    }

    suspend fun openReader(work: Work) {
        val manifest = repo.openReader(work.id) ?: return
        val blocks = repo.loadAllBlocks(manifest.revisionId)
        val stored = repo.getPosition(work.id)
        val located = stored?.let { repo.locate(work.id, it) }
        repo.touchHistory(work.id)
        history = repo.listWorks("history")
        reader = ReaderState(
            work = work,
            manifest = manifest,
            blocks = blocks,
            restored = located,
            restoredAnchor = stored,
            selectedOrdinal = located?.ordinal,
            selectedOffset = located?.offset ?: 0L,
            message = restoredCopy(located),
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

    suspend fun toggleSaved(work: Work) {
        repo.setSaved(work.id, !repo.isSaved(work.id))
        saved = repo.listWorks("saved")
    }

    fun isSaved(work: Work): Boolean = saved.any { it.id == work.id }

    fun closeReader() {
        reader = null
        tab = Route.Details
    }
}
