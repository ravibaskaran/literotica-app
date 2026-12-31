package com.litapp.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LitLanguage
import com.litapp.core.LiveSeriesMeta
import com.litapp.core.authorContactUrl
import com.litapp.core.authorFavoritesUrl
import com.litapp.core.authorProfileStats
import com.litapp.core.formatSeriesDate
import com.litapp.core.sanitizeExternalHomepage
import com.litapp.core.seriesProgress
import com.litapp.core.seriesStateLabel
import com.litapp.core.seriesWorkId
import com.litapp.data.readingStatusLabel
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal val liveCatalogueRoutes = setOf(
    Route.CategoryFeed,
    Route.Series,
    Route.Author,
    Route.TagsHub,
    Route.Contests,
    Route.AuthorsHub,
    Route.NewStories,
)

internal object LiveListStatePolicy {
    fun detailsKey(workId: String): String = "details:$workId"
    fun detailsKey(workId: Long): String = detailsKey(workId.toString())

    fun seriesKey(seriesId: Int?, seriesTitle: String): String {
        val id = seriesId?.takeIf { it > 0 }
        return if (id != null) "series:$id" else "series-title:${seriesTitle.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")}"
    }

    fun authorKey(authorId: Int, username: String): String {
        val id = authorId.takeIf { it > 0 }
        return if (id != null) "author:$id" else "author-name:${username.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")}"
    }
}

internal class KeyedUiState<T : Any>(private val create: () -> T) {
    private val states = LinkedHashMap<String, T>()

    fun stateFor(key: String): T {
        states.remove(key)?.let { existing ->
            states[key] = existing
            return existing
        }
        return create().also { value ->
            if (states.size >= 16) {
                val oldest = states.keys.firstOrNull() ?: return@also
                states.remove(oldest)
            }
            states[key] = value
        }
    }
}

internal class LiveCatalogueNavigation {
    val categoryList = LazyListState()
    private val categoryFeedStates = KeyedUiState<LazyListState> { LazyListState() }
    val tagsHubList = LazyListState()
    val authorsHubList = LazyListState()
    val contestsList = LazyListState()
    val newStoriesList = LazyListState()
    val browseTopStoriesList = LazyListState()
    private val detailsStates = KeyedUiState<LazyListState> { LazyListState() }
    private val seriesStates = KeyedUiState<LazyListState> { LazyListState() }
    private val authorStates = KeyedUiState<LazyListState> { LazyListState() }

    fun detailsList(workId: String): LazyListState =
        detailsStates.stateFor(LiveListStatePolicy.detailsKey(workId))

    fun detailsList(workId: Long): LazyListState = detailsList(workId.toString())

    fun categoryFeedList(categoryId: Int, languageId: Int, order: String, period: String): LazyListState =
        categoryFeedStates.stateFor("feed:$categoryId|$languageId|$order|$period")

    fun seriesList(seriesId: Int?, seriesTitle: String): LazyListState =
        seriesStates.stateFor(LiveListStatePolicy.seriesKey(seriesId, seriesTitle))

    fun authorList(authorId: Int, username: String): LazyListState =
        authorStates.stateFor(LiveListStatePolicy.authorKey(authorId, username))

    fun back(state: AppState) {
        when (state.tab) {
            Route.Series -> {
                val origin = state.liveSeriesOriginRoute()
                state.clearLiveSeriesAndAuthor()
                state.tab = origin
            }
            Route.Author -> {
                state.clearLiveSeriesAndAuthor()
                state.tab = state.authorOriginRoute()
            }
            Route.NewStories -> {
                state.returnBrowseHomeToNew()
                state.tab = Route.Browse
            }
            Route.CategoryFeed, Route.TagsHub, Route.Contests, Route.AuthorsHub -> state.tab = Route.Browse
            else -> state.tab = Route.Browse
        }
    }
}

@Composable
internal fun LiveCatalogueScreen(
    state: AppState,
    nav: LiveCatalogueNavigation,
    palette: Palette,
    onOpenLanguage: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    when (state.tab) {
        Route.Browse -> BrowseHomeScreen(state, nav, palette, onOpenLanguage)
        Route.CategoryFeed -> {
            val liveCat = state.activeLiveCategory ?: return
            LiveCategoryFeedScreen(
                category = liveCat,
                items = state.liveFeedItems,
                order = state.liveFeedOrder,
                period = state.liveFeedPeriod,
                storyInfoState = state,
                loading = state.liveFeedLoading,
                hasMore = state.liveFeedPage < state.liveFeedTotalPages,
                error = state.liveFeedError,
                challengeUrl = state.liveFeedChallengeUrl,
                readerLoading = state.liveReaderLoading,
                readerError = state.liveReaderError,
                readerChallengeUrl = state.liveReaderChallengeUrl,
                onOrderChange = { order -> scope.launch { state.setLiveFeedOrder(order) } },
                onPeriodChange = { period -> scope.launch { state.setLiveFeedPeriod(period) } },
                onMore = { scope.launch { state.loadMoreLiveFeed() } },
                onRetry = { scope.launch { state.openLiveCategoryFeed(liveCat, state.liveFeedOrder, state.liveFeedPeriod) } },
                onVerifyFeed = { url -> state.openCloudflareVerify(url) { state.openLiveCategoryFeed(liveCat, state.liveFeedOrder, state.liveFeedPeriod) } },
                onVerifyMore = { url -> state.openCloudflareVerify(url) { state.loadMoreLiveFeed() } },
                onOpenSubmission = { sub -> state.launchUiLoad { state.openStoryFromSubmission(sub) } },
                onDismissReaderError = state::dismissLiveReaderError,
                onRetryReader = { state.launchUiLoad { state.retryLastLiveSubmission() } },
                onVerifyReader = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
                onSpinStory = if (state.isLiveEnabled && liveCat.id > 0) {
                    { state.launchUiLoad { state.spinRandomStory(liveCat) } }
                } else null,
                spinnerBusy = state.spinnerBusy,
                mixedLanguageCaveat = state.language != LitLanguage.English,
                savedIds = state.downloadedIds,
                palette = palette,
                listState = nav.categoryFeedList(
                    liveCat.id,
                    state.language.id,
                    state.liveFeedOrder.name,
                    state.liveFeedPeriod.name,
                ),
            )
        }
        Route.Series -> LiveSeriesScreen(
            state,
            palette,
            nav.seriesList(state.liveSeriesId, state.liveSeriesTitle.ifBlank { state.liveSeriesMeta?.title.orEmpty() }),
        )
        Route.Author -> LiveAuthorScreen(
            state,
            palette,
            nav.authorList(state.liveAuthorProfile?.userId ?: 0, state.liveAuthorProfile?.username.orEmpty()),
        )
        Route.TagsHub -> TagsHubScreen(state, palette, nav.tagsHubList)
        Route.AuthorsHub -> AuthorsHubScreen(state, palette, nav.authorsHubList)
        Route.Contests -> ContestsScreen(state, palette, nav.contestsList)
        Route.NewStories -> NewStoriesScreen(state, palette, nav.newStoriesList)
        else -> Unit
    }
}

/** NX-11: Reading Desk Browse home host with one shared search row, mode tabs and All hubs. */
@Composable
internal fun BrowseHomeScreen(
    state: AppState,
    nav: LiveCatalogueNavigation,
    palette: Palette,
    onOpenLanguage: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    var showAllHubs by rememberSaveable { mutableStateOf(false) }
    val modes = BrowseHomePolicy.modes()
    val surface = BrowseHomePolicy.surfaceFor(state.tab, state.browseHomeMode)
    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = density.gutter)) {
            BrowseSearchRow(
                palette = palette,
                onSearchStories = { state.openSearch(fromBrowse = true) },
                onOpenFilters = { state.openSearchFilters(Route.Browse) },
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            )
            EditorialTabRow(
                labels = modes.map { BrowseHomePolicy.modeLabel(it) },
                selectedIndex = modes.indexOf(state.browseHomeMode).coerceAtLeast(0),
                palette = palette,
                onSelect = { idx ->
                    modes.getOrNull(idx)?.let { mode ->
                        scope.launch { state.chooseBrowseHomeMode(mode) }
                    }
                },
            )
            // Keep All hubs immediately reachable when the New feed has no content yet;
            // once loaded it moves below the lead as in the Reading Desk reference.
            val isNewSurface = surface == null || surface == BrowseHomeSurface.NewStories
            val newFeedEmpty = isNewSurface && state.newStoriesItems.isEmpty()
            if (!isNewSurface || newFeedEmpty) {
                BrowseHubsRow(
                    palette = palette,
                    onOpenAllHubs = { showAllHubs = true },
                )
            }
        }
        if (surface == BrowseHomeSurface.Categories || surface == BrowseHomeSurface.Tags) {
            Box(modifier = Modifier.padding(horizontal = density.gutter)) {
                LiveStoryLoadingNotice(
                    loading = state.liveReaderLoading,
                    error = state.liveReaderError,
                    challengeUrl = state.liveReaderChallengeUrl,
                    palette = palette,
                    onDismiss = state::dismissLiveReaderError,
                    onRetry = { state.launchUiLoad { state.retryLastLiveSubmission() } },
                    onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
                )
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (surface) {
                BrowseHomeSurface.NewStories, null -> NewStoriesFeed(
                    state = state,
                    palette = palette,
                    listState = nav.newStoriesList,
                    disclosureRoute = "BrowseHome",
                    showTitle = false,
                    afterLead = if (state.newStoriesItems.isNotEmpty()) {
                        {
                            BrowseHubsRow(
                                palette = palette,
                                onOpenAllHubs = { showAllHubs = true },
                                showNewStoriesHeading = true,
                            )
                        }
                    } else {
                        null
                    },
                )
                BrowseHomeSurface.TopStories -> BrowseTopStoriesSurface(
                    state = state,
                    palette = palette,
                    listState = nav.browseTopStoriesList,
                )
                BrowseHomeSurface.Categories -> BrowseCategoriesSurface(
                    state = state,
                    palette = palette,
                    listState = nav.categoryList,
                )
                BrowseHomeSurface.Tags -> TagsHubScreen(state, palette, nav.tagsHubList)
            }
        }
    }
    if (showAllHubs) {
        AllHubsDialog(
            state = state,
            palette = palette,
            scope = scope,
            onDismiss = { showAllHubs = false },
            onOpenLanguage = onOpenLanguage,
        )
    }
}

@Composable
private fun BrowseHubsRow(
    palette: Palette,
    onOpenAllHubs: () -> Unit,
    showNewStoriesHeading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showNewStoriesHeading) {
            SectionHeading(
                "More new stories",
                palette,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        TagChip(
            label = "All hubs",
            variant = TagChipVariant.Navigation,
            palette = palette,
            onClick = onOpenAllHubs,
            a11yLabel = "All hubs",
        )
    }
}

@Composable
private fun BrowseTopStoriesSurface(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    val liveCat = state.activeLiveCategory
    if (liveCat == null) {
        val density = LocalDensityTokens.current
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiveStatusBanner(
                error = state.liveFeedError,
                challengeUrl = state.liveFeedChallengeUrl,
                palette = palette,
                onRetry = { scope.launch { state.chooseBrowseHomeMode(BrowseHomeMode.TopStories) } },
                onVerifyInApp = { url ->
                    state.openCloudflareVerify(url) { state.chooseBrowseHomeMode(BrowseHomeMode.TopStories) }
                },
            )
            if (state.liveFeedError == null && state.liveFeedChallengeUrl == null) {
                Text(
                    if (state.liveFeedLoading) "Loading Top Stories…" else "No Top Stories loaded yet.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (!state.liveFeedLoading) {
                    OutlinedButton(
                        onClick = { scope.launch { state.chooseBrowseHomeMode(BrowseHomeMode.TopStories) } },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            "Load Top Stories",
                            color = palette.act,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        return
    }
    LiveCategoryFeedScreen(
        category = liveCat,
        items = state.liveFeedItems,
        order = state.liveFeedOrder,
        period = state.liveFeedPeriod,
        loading = state.liveFeedLoading,
        hasMore = state.liveFeedPage < state.liveFeedTotalPages,
        error = state.liveFeedError,
        challengeUrl = state.liveFeedChallengeUrl,
        readerLoading = state.liveReaderLoading,
        readerError = state.liveReaderError,
        readerChallengeUrl = state.liveReaderChallengeUrl,
        onOrderChange = { order -> scope.launch { state.setLiveFeedOrder(order) } },
        onPeriodChange = { period -> scope.launch { state.setLiveFeedPeriod(period) } },
        onMore = { scope.launch { state.loadMoreLiveFeed() } },
        onRetry = { scope.launch { state.reloadLiveFeedInPlace() } },
        onVerifyFeed = { url -> state.openCloudflareVerify(url) { state.reloadLiveFeedInPlace() } },
        onVerifyMore = { url -> state.openCloudflareVerify(url) { state.loadMoreLiveFeed() } },
        onOpenSubmission = { sub -> state.launchUiLoad { state.openStoryFromSubmission(sub) } },
        onDismissReaderError = state::dismissLiveReaderError,
        onRetryReader = { state.launchUiLoad { state.retryLastLiveSubmission() } },
        onVerifyReader = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
        onSpinStory = if (state.isLiveEnabled && liveCat.id > 0) {
            { state.launchUiLoad { state.spinRandomStory(liveCat) } }
        } else null,
        spinnerBusy = state.spinnerBusy,
        mixedLanguageCaveat = state.language != LitLanguage.English,
        savedIds = state.downloadedIds,
        palette = palette,
        listState = listState,
        storyInfoState = state,
    )
}

@Composable
private fun AllHubsDialog(
    state: AppState,
    palette: Palette,
    scope: CoroutineScope,
    onDismiss: () -> Unit,
    onOpenLanguage: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "All hubs",
                color = palette.ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                GroupedCard(palette) {
                    GroupedRow(
                        title = "Top Stories",
                        subtitle = "Ranked & trending",
                        icon = Icons.Filled.Star,
                        palette = palette,
                        onClick = {
                            onDismiss()
                            scope.launch { state.chooseBrowseHomeMode(BrowseHomeMode.TopStories) }
                        },
                    )
                    GroupedRow(
                        title = "Categories",
                        subtitle = "Browse A–Z with story counts",
                        icon = LitIcons.BookOpen,
                        palette = palette,
                        onClick = {
                            onDismiss()
                            scope.launch { state.chooseBrowseHomeMode(BrowseHomeMode.Categories) }
                        },
                    )
                    GroupedRow(
                        title = "Tags",
                        subtitle = "Top tags by period",
                        icon = LitIcons.Hash,
                        palette = palette,
                        onClick = {
                            onDismiss()
                            scope.launch { state.chooseBrowseHomeMode(BrowseHomeMode.Tags) }
                        },
                    )
                    GroupedRow(
                        title = "Authors",
                        subtitle = "Top, new & search",
                        icon = Icons.Filled.Person,
                        palette = palette,
                        onClick = {
                            onDismiss()
                            state.launchUiLoad { state.openAuthorsHub() }
                        },
                    )
                    GroupedRow(
                        title = "Contests",
                        subtitle = "Winners & awards",
                        icon = LitIcons.Trophy,
                        palette = palette,
                        onClick = {
                            onDismiss()
                            state.launchUiLoad { state.openContests() }
                        },
                    )
                    GroupedRow(
                        title = "Language",
                        subtitle = "Catalogue language",
                        icon = LitIcons.Globe,
                        palette = palette,
                        onClick = {
                            onDismiss()
                            onOpenLanguage()
                        },
                    )
                    GroupedRow(
                        title = "Story Spinner",
                        subtitle = "Open a random story",
                        icon = LitIcons.Play,
                        palette = palette,
                        showDivider = false,
                        onClick = {
                            onDismiss()
                            state.launchUiLoad { state.spinRandomStoryFromBrowse() }
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Close", color = palette.act, fontSize = 15.sp)
            }
        },
    )
}

@Composable
private fun LiveSeriesScreen(state: AppState, palette: Palette, listState: LazyListState) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    val seriesInfo = state.currentLiveSeriesInfo()
    val progress = seriesInfo?.let { info ->
        seriesProgress(
            series = info,
            statusByWorkId = { workId -> state.readingStatusFor(workId) },
            savedIds = state.downloadedIds,
            currentId = null,
        )
    }
    // NX-12: stable per-series list identity (no paging here; identity changes close the panel).
    val seriesInfoKey = StoryDisclosureState.listKey(
        "Series",
        "works:${state.liveSeriesId ?: state.liveSeriesTitle}",
    )
    val seriesWorkIds = state.liveSeriesWorks.map { it.workId }
    LaunchedEffect(seriesInfoKey, seriesWorkIds) {
        state.syncStoryInfo(seriesInfoKey, seriesWorkIds)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            FieldLabel("Series", palette, modifier = Modifier.padding(top = 4.dp))
            Text(
                state.liveSeriesTitle.ifBlank { state.liveSeriesMeta?.title.orEmpty() }.ifBlank { "Series" },
                color = palette.ink,
                style = AppType.screenTitle,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            )
            LiveStoryLoadingNotice(
                loading = state.liveReaderLoading,
                error = state.liveReaderError,
                challengeUrl = state.liveReaderChallengeUrl,
                palette = palette,
                onDismiss = state::dismissLiveReaderError,
                onRetry = { state.launchUiLoad { state.retryLastLiveSubmission() } },
                onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
            )
            LiveStatusBanner(
                error = state.liveSeriesError,
                challengeUrl = state.liveSeriesChallengeUrl,
                palette = palette,
                onRetry = {
                    state.liveSeriesId?.let { id ->
                        scope.launch {
                            state.openLiveSeries(
                                id,
                                state.liveSeriesTitle,
                                from = state.liveSeriesOriginRoute(),
                            )
                        }
                    }
                },
                onVerifyInApp = { url ->
                    state.openCloudflareVerify(url) {
                        state.liveSeriesId?.let { id ->
                            state.openLiveSeries(
                                id,
                                state.liveSeriesTitle,
                                from = state.liveSeriesOriginRoute(),
                            )
                        }
                    }
                },
            )
            state.liveSeriesMeta?.let { meta ->
                SeriesMetadataBlock(
                    meta = meta,
                    worksCount = state.liveSeriesWorks.size,
                    palette = palette,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (progress != null) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (progress.confirmedOrder) {
                        Text(
                            "${progress.partsCompleted} of ${progress.partsTotal} parts completed",
                            color = palette.ink,
                            style = AppType.control.copy(fontFeatureSettings = TABULAR_NUMS),
                        )
                        progress.missingPartNumber?.let { missing ->
                            Text(
                                "Part $missing missing",
                                color = palette.acc,
                                style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                            )
                        }
                        val next = progress.nextUnread
                        when {
                            next != null && progress.nextUnreadPartNumber != null -> {
                                val saved = seriesWorkId(next) in state.downloadedIds
                                OutlinedButton(
                                    onClick = { state.launchUiLoad { state.openSeriesItem(next) } },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        "Next unread: Part ${progress.nextUnreadPartNumber}",
                                        color = palette.act,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                                    )
                                }
                                Text(
                                    "Next: ${next.title} · ${if (saved) "Saved offline" else "Not saved offline"}",
                                    color = palette.mut,
                                    style = AppType.supporting,
                                )
                            }
                            progress.complete -> Text("Series complete", color = palette.mut, style = AppType.supporting)
                            progress.missingPartNumber != null -> Unit
                            else -> Text("No unread parts in this series", color = palette.mut, style = AppType.supporting)
                        }
                    } else {
                        Text(com.litapp.account.SERIES_ORDER_UNAVAILABLE_LABEL, color = palette.mut, style = AppType.supporting)
                    }
                }
            }
        }
        if (state.liveSeriesLoading) {
            item {
                Text(
                    "Loading series works…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else if (state.liveSeriesWorks.isEmpty() && state.liveSeriesError == null && state.liveSeriesChallengeUrl == null) {
            item {
                Text(
                    "No works returned in this series.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        itemsIndexed(state.liveSeriesWorks, key = { _, sub -> sub.workId }) { idx, sub ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    String.format(Locale.US, "%02d", idx + 1),
                    color = if (idx == 0) palette.acc else palette.mut,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                    modifier = Modifier.width(28.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    Column {
                        val partState = progress?.parts?.firstOrNull { it.item.id == sub.id }
                        val status = partState?.status ?: state.readingStatusFor(sub.workId)
                        val saved = partState?.savedOffline ?: (sub.workId in state.downloadedIds)
                        LiveSubmissionRow(
                            sub,
                            palette,
                            isSaved = saved,
                            expanded = state.storyInfoOpen(seriesInfoKey, sub.workId),
                            withInfo = true,
                            primaryLabel = state.storyPrimaryLabel(sub.workId),
                            onToggleInfo = { state.toggleStoryInfo(seriesInfoKey, sub.workId) },
                        ) {
                            state.launchUiLoad { state.openStoryFromSubmission(sub) }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                readingStatusLabel(status),
                                color = palette.act,
                                style = AppType.supporting.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                if (saved) "Saved offline" else "Not saved offline",
                                color = palette.mut,
                                style = AppType.supporting,
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesMetadataBlock(
    meta: LiveSeriesMeta,
    worksCount: Int,
    palette: Palette,
    modifier: Modifier = Modifier,
) {
    val status = seriesStateLabel(meta.state)
    val active = status == "Active"
    val started = formatSeriesDate(meta.createdAt)
    val updated = formatSeriesDate(meta.modifiedAt)
    val stats = listOf(
        "Views" to meta.viewCount,
        "Favs" to meta.favoritesCount,
        "Comments" to meta.commentsCount,
        "Lists" to meta.listsCount,
        "Parts" to (meta.workCount.takeIf { it > 0 } ?: worksCount),
    )
    Column(
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "Series status: $status"
            },
        ) {
            Text(
                status,
                color = if (active) palette.on else palette.act,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
                modifier = Modifier
                    .background(if (active) palette.act else palette.soft, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        if (started.isNotEmpty() || updated.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (started.isNotEmpty()) {
                    Text(
                        "Started $started",
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                    )
                }
                if (updated.isNotEmpty()) {
                    Text(
                        "Updated $updated",
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                    )
                }
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            stats.forEach { (label, value) ->
                Column(
                    modifier = Modifier
                        .background(palette.panel, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .semantics(mergeDescendants = true) { contentDescription = "$label: $value" },
                ) {
                    Text(
                        value.toString(),
                        color = palette.ink,
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                    )
                    Text(
                        label.uppercase(Locale.US),
                        color = palette.mut,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
        if (meta.description.isNotBlank()) {
            Column(modifier = Modifier.padding(top = 2.dp)) {
                SectionHeading("About this series", palette)
                Text(
                    meta.description,
                    color = palette.ink,
                    style = AppType.body,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveAuthorScreen(state: AppState, palette: Palette, listState: LazyListState) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    val context = LocalContext.current
    val profile = state.liveAuthorProfile ?: return
    var bioExpanded by rememberSaveable(profile.userId, profile.bio) { mutableStateOf(false) }
    var bioHasOverflow by remember(profile.userId, profile.bio) { mutableStateOf(false) }
    var browserMessage by remember { mutableStateOf<String?>(null) }
    var pendingHomepage by remember { mutableStateOf<String?>(null) }
    val stats = authorProfileStats(profile)
    val homepage = sanitizeExternalHomepage(profile.homepage)
    val favoritesUrl = authorFavoritesUrl(profile.username)
    val contactUrl = authorContactUrl(profile.username)
    val browserError = BROWSER_UNAVAILABLE_MESSAGE
    // NX-12: stable per-author list identity; paging appends keep the same key.
    val authorInfoKey = StoryDisclosureState.listKey(
        "Author",
        "works",
        query = profile.userId.takeIf { it > 0 }?.toString() ?: profile.username,
    )
    val authorWorkIds = state.liveAuthorWorks.map { it.workId }
    LaunchedEffect(authorInfoKey, authorWorkIds) {
        state.syncStoryInfo(authorInfoKey, authorWorkIds)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp)
                    .background(palette.panel, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MonogramAvatar(name = profile.username, size = 54.dp)
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel("Author", palette)
                    Text(
                        profile.username,
                        color = palette.ink,
                        style = AppType.sectionTitle,
                    )
                    if (profile.userTitle.isNotBlank()) {
                        Text(
                            profile.userTitle,
                            color = palette.act,
                            style = AppType.supporting.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                    if (profile.location.isNotBlank() || profile.joinDate.isNotBlank()) {
                        FlowRow(
                            modifier = Modifier.padding(top = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (profile.location.isNotBlank()) {
                                Text(profile.location, color = palette.mut, style = AppType.supporting)
                            }
                            if (profile.joinDate.isNotBlank()) {
                                Text(
                                    "Joined ${profile.joinDate}",
                                    color = palette.mut,
                                    style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                                )
                            }
                        }
                    }
                }
            }
            LiveStoryLoadingNotice(
                loading = state.liveReaderLoading,
                error = state.liveReaderError,
                challengeUrl = state.liveReaderChallengeUrl,
                palette = palette,
                onDismiss = state::dismissLiveReaderError,
                onRetry = { state.launchUiLoad { state.retryLastLiveSubmission() } },
                onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
            )
            if (state.liveAuthorWorks.isEmpty()) {
                LiveStatusBanner(
                    error = state.liveAuthorError,
                    challengeUrl = state.liveAuthorChallengeUrl,
                    palette = palette,
                    onRetry = {
                        scope.launch {
                            state.openLiveAuthor(
                                profile.userId,
                                profile.username,
                                from = state.authorOriginRoute(),
                            )
                        }
                    },
                    onVerifyInApp = { url ->
                        state.openCloudflareVerify(url) {
                            state.openLiveAuthor(profile.userId, profile.username, from = state.authorOriginRoute())
                        }
                    },
                )
            }
            if (stats.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    stats.forEach { (label, value) ->
                        Column(
                            modifier = Modifier
                                .background(palette.panel, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .semantics(mergeDescendants = true) { contentDescription = "$label: $value" },
                        ) {
                            Text(
                                value.toString(),
                                color = palette.ink,
                                fontSize = 16.sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                            )
                            Text(
                                label.uppercase(Locale.US),
                                color = palette.mut,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
            if (profile.bio.isNotBlank()) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    SectionHeading("About", palette)
                    Text(
                        profile.bio,
                        color = palette.ink,
                        style = AppType.body,
                        maxLines = if (bioExpanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { result -> if (!bioExpanded) bioHasOverflow = result.hasVisualOverflow },
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (bioExpanded || bioHasOverflow) {
                        AppButton(
                            label = if (bioExpanded) "Show less" else "Read more",
                            onClick = { bioExpanded = !bioExpanded },
                            palette = palette,
                            style = AppButtonStyle.Text,
                            modifier = Modifier.semantics {
                                contentDescription = if (bioExpanded) "Show less biography" else "Read more biography"
                            },
                        )
                    }
                }
            }
            if (profile.username.isNotBlank()) {
                GroupedCard(palette, modifier = Modifier.padding(bottom = 4.dp)) {
                    GroupedRow(
                        title = "Favorites",
                        subtitle = "Author's favorites · Pinned browser",
                        icon = Icons.Filled.FavoriteBorder,
                        palette = palette,
                        showDivider = true,
                        onClick = {
                            browserMessage = null
                            if (favoritesUrl == null || !openPinnedSiteBrowser(context, favoritesUrl)) {
                                browserMessage = browserError
                            }
                        },
                    )
                    GroupedRow(
                        title = "Contact Author",
                        subtitle = "Author page · Pinned browser",
                        icon = Icons.Filled.Person,
                        palette = palette,
                        showDivider = homepage != null,
                        onClick = {
                            browserMessage = null
                            if (contactUrl == null || !openPinnedSiteBrowser(context, contactUrl)) {
                                browserMessage = browserError
                            }
                        },
                    )
                    if (homepage != null) {
                        GroupedRow(
                            title = "Homepage",
                            subtitle = "External browser · $homepage",
                            icon = LitIcons.BookOpen,
                            palette = palette,
                            showDivider = false,
                            onClick = {
                                browserMessage = null
                                pendingHomepage = homepage
                            },
                        )
                    }
                }
                if (browserMessage != null) {
                    Text(
                        browserMessage.orEmpty(),
                        color = palette.acc,
                        style = AppType.supporting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            SectionHeading("Works", palette, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp))
        }
        if (state.liveAuthorLoading && state.liveAuthorWorks.isEmpty()) {
            item {
                Text(
                    "Loading author works…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else if (state.liveAuthorWorks.isEmpty() && state.liveAuthorError == null && state.liveAuthorChallengeUrl == null) {
            item {
                Text(
                    "No stories found for this author.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        items(state.liveAuthorWorks, key = { it.workId }) { sub ->
            LiveSubmissionRow(
                sub,
                palette,
                isSaved = sub.workId in state.downloadedIds,
                expanded = state.storyInfoOpen(authorInfoKey, sub.workId),
                withInfo = true,
                primaryLabel = state.storyPrimaryLabel(sub.workId),
                onToggleInfo = { state.toggleStoryInfo(authorInfoKey, sub.workId) },
            ) {
                state.launchUiLoad { state.openStoryFromSubmission(sub) }
            }
        }
        if (state.liveAuthorWorks.isNotEmpty() &&
            (state.liveAuthorError != null || state.liveAuthorChallengeUrl != null)
        ) {
            item {
                LiveStatusBanner(
                    error = state.liveAuthorError,
                    challengeUrl = state.liveAuthorChallengeUrl,
                    palette = palette,
                    onRetry = { scope.launch { state.loadMoreLiveAuthorWorks() } },
                    onVerifyInApp = { url ->
                        state.openCloudflareVerify(url) { state.loadMoreLiveAuthorWorks() }
                    },
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
        if (state.liveAuthorPage < state.liveAuthorTotalPages) {
            item {
                AppButton(
                    label = if (state.liveAuthorLoading) "Loading…" else "More works",
                    onClick = { scope.launch { state.loadMoreLiveAuthorWorks() } },
                    palette = palette,
                    enabled = !state.liveAuthorLoading,
                    style = AppButtonStyle.Secondary,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    val pendingUrl = pendingHomepage
    if (pendingUrl != null) {
        AlertDialog(
            onDismissRequest = { pendingHomepage = null },
            title = {
                Text(
                    "Open external homepage?",
                    color = palette.ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(pendingUrl, color = palette.mut, fontSize = 13.sp)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingHomepage = null
                        val opened = try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(pendingUrl))
                                    .addCategory(Intent.CATEGORY_BROWSABLE),
                            )
                            true
                        } catch (_: ActivityNotFoundException) {
                            false
                        } catch (_: SecurityException) {
                            false
                        }
                        browserMessage = if (opened) null else browserError
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Open external browser", color = palette.act, fontSize = 15.sp)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingHomepage = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel", color = palette.mut, fontSize = 15.sp)
                }
            },
        )
    }
}
