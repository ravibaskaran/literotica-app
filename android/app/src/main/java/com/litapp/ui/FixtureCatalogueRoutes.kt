package com.litapp.ui

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.BrowseCategory
import com.litapp.data.CatalogueDirectoryFixtures
import com.litapp.data.CategoryFeedOrder
import com.litapp.data.CategoryFeedPage
import com.litapp.data.FixtureBrowse
import com.litapp.data.LocalAuthorSaves
import com.litapp.data.Work
import kotlinx.coroutines.launch

internal val fixtureCatalogueRoutes = setOf(
    Route.Categories, Route.CategoryFeed, Route.Tags, Route.TagResults,
    Route.FixtureSeries, Route.FixtureAuthor, Route.Awards, Route.FixtureFeedback,
)

internal class FixtureCatalogueNavigation(private val preferences: SharedPreferences) {
    val categoryList = LazyListState()
    private var categoryFrom = Route.Browse
    var category by mutableStateOf<BrowseCategory?>(null)
    var feed by mutableStateOf<CategoryFeedPage?>(null)
    var feedList by mutableStateOf(LazyListState())
    var tagQuery by mutableStateOf("")
    var tagDraft by mutableStateOf<List<String>>(emptyList())
    var committedTags by mutableStateOf<List<String>>(emptyList())
    var author by mutableStateOf<CatalogueDirectoryFixtures.Author?>(null)
    var selectedSeries by mutableStateOf<CatalogueDirectoryFixtures.Series?>(null)
    var seriesFrom = Route.Explore
    var authorFrom = Route.Explore
    var notice by mutableStateOf<String?>(null)
    private var authorIds by mutableStateOf(preferences.getStringSet("saved_authors", emptySet()).orEmpty().toSet())
    var seriesSaved by mutableStateOf(preferences.getBoolean("saved_series", false))
        private set

    fun openCategory(state: AppState, selected: BrowseCategory) {
        categoryFrom = state.tab
        category = selected
        setFeedOrder(state, CategoryFeedOrder.New)
        state.tab = Route.CategoryFeed
    }

    fun setFeedOrder(state: AppState, order: CategoryFeedOrder) {
        val selected = category ?: return
        feed = FixtureBrowse.categoryPage(state.searchCorpus, selected, order, pageSize = 2)
        feedList = LazyListState()
    }

    fun more(state: AppState) {
        val page = feed ?: return
        val next = page.next ?: return
        if (next.categoryId != page.category.id || next.order != page.order ||
            next.pageSize !in 1..FixtureBrowse.MAX_CATEGORY_PAGE_SIZE || next.offset < 0
        ) return
        val later = FixtureBrowse.categoryPage(state.searchCorpus, page.category, page.order, next, next.pageSize)
        feed = page.copy(works = (page.works + later.works).distinctBy { it.id }, next = later.next)
    }

    fun series(state: AppState) = CatalogueDirectoryFixtures.series(state.searchCorpus)

    fun openSeries(state: AppState, selected: CatalogueDirectoryFixtures.Series) {
        val current = CatalogueDirectoryFixtures.series(state.searchCorpus)
            ?.takeIf { it.id == selected.id } ?: return
        val currentAuthor = author
        if (state.tab == Route.FixtureAuthor && currentAuthor?.id != current.authorId) return
        if (state.tab == Route.Details && state.selected?.id !in current.entries.mapNotNull { it.bundledWork?.id }) return
        selectedSeries = current
        seriesFrom = state.tab
        state.tab = Route.FixtureSeries
    }

    fun openAuthor(state: AppState, work: Work) {
        author = CatalogueDirectoryFixtures.authors(state.searchCorpus).firstOrNull { candidate ->
            candidate.works.any { it.id == work.id }
        } ?: return
        authorFrom = state.tab
        state.tab = Route.FixtureAuthor
    }

    fun isAuthorSaved(id: String) = id in authorIds

    fun toggleAuthor(id: String) {
        val saves = LocalAuthorSaves(authorIds)
        saves.toggle(id)
        authorIds = saves.snapshot()
        preferences.edit().putStringSet("saved_authors", authorIds).apply()
    }

    fun toggleSeries() {
        seriesSaved = !seriesSaved
        preferences.edit().putBoolean("saved_series", seriesSaved).apply()
    }

    fun openWork(state: AppState, work: Work) {
        if (state.selected?.id == work.id && (
                (state.tab == Route.FixtureSeries && seriesFrom == Route.Details) ||
                    (state.tab == Route.FixtureAuthor && authorFrom == Route.Details)
                )
        ) state.tab = Route.Details
        else state.openDetails(work)
    }

    fun back(state: AppState) {
        state.tab = when (state.tab) {
            Route.CategoryFeed -> categoryFrom
            Route.TagResults -> Route.Tags
            Route.FixtureSeries -> seriesFrom
            Route.FixtureAuthor -> authorFrom
            Route.FixtureFeedback -> Route.Details
            else -> Route.Explore
        }
    }
}

@Composable
internal fun FixtureCatalogueScreen(state: AppState, nav: FixtureCatalogueNavigation, palette: Palette) {
    val scope = rememberCoroutineScope()
    when (state.tab) {
        Route.Browse, Route.Categories -> CategoriesScreen(
            FixtureBrowse.categories().filterNot { it.id == "audio" }, { state.openSearch(fromBrowse = true) },
            { nav.openCategory(state, it) }, palette, nav.categoryList,
        )
        Route.CategoryFeed -> nav.feed?.let { page ->
            CategoryFeedScreen(
                page.category, page, page.order, { nav.setFeedOrder(state, it) }, { nav.more(state) },
                { work -> scope.launch { state.openReader(work) } }, palette, listState = nav.feedList,
            )
        }
        Route.Tags -> TagsScreen(
            FixtureBrowse.tags(), nav.tagDraft, nav.tagQuery, { nav.tagQuery = it },
            { nav.tagDraft = FixtureBrowse.toggleTag(nav.tagDraft, it) }, { nav.tagDraft = emptyList() },
            {
                nav.committedTags = FixtureBrowse.commitTags(state.searchCorpus, nav.tagDraft).tagIds
                state.tab = Route.TagResults
            }, palette,
        )
        Route.TagResults -> {
            val query = FixtureBrowse.commitTags(state.searchCorpus, nav.committedTags)
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
                item {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Tag results", color = palette.ink, fontFamily = FontFamily.Serif, fontSize = 36.sp)
                        Text("Synthetic fixture works", color = palette.mut)
                        Text(query.tagIds.mapNotNull(FixtureBrowse::tag).joinToString { it.label }
                            .ifEmpty { "No tags selected" }, color = palette.act)
                        if (query.works.isEmpty()) Text("No matching fixture works.", color = palette.mut)
                    }
                }
                items(query.works, key = { it.id }) { work ->
                    TextButton(onClick = { nav.openWork(state, work) }) { Text(work.title, color = palette.act) }
                }
            }
        }
        Route.FixtureSeries -> nav.selectedSeries?.let { series ->
            SeriesScreen(series, palette, nav.seriesSaved, { nav.openWork(state, it) }, nav::toggleSeries)
        }
        Route.FixtureAuthor -> nav.author?.let { author ->
            AuthorScreen(
                author, listOfNotNull(nav.series(state)?.takeIf { it.authorId == author.id }), palette, nav.isAuthorSaved(author.id),
                { nav.notice = "Follow on website" }, { nav.toggleAuthor(author.id) },
                { nav.openWork(state, it) }, { nav.openSeries(state, it) },
            )
        }
        Route.Awards -> AwardsScreen(
            state.searchCorpus, palette,
            { id -> state.searchCorpus.firstOrNull { it.id == id }?.let { nav.openWork(state, it) } },
            { nav.notice = "Open contest on website" },
        )
        Route.FixtureFeedback -> state.selected?.let { work ->
            FeedbackScreen(work, palette, { nav.notice = "Rate on website" },
                { nav.notice = "Comment on website" }, { nav.notice = "Report on website" })
        }
        else -> Unit
    }
    nav.notice?.let { action ->
        AlertDialog(
            onDismissRequest = { nav.notice = null },
            title = { Text(action, color = palette.ink) },
            text = { Text("Fixture preview only. No website opens and no action is sent.", color = palette.mut) },
            confirmButton = { TextButton(onClick = { nav.notice = null }) { Text("Close", color = palette.act) } },
            containerColor = palette.panel,
        )
    }
}
