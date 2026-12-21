package com.litapp.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LitLanguage
import com.litapp.core.LiveSeriesMeta
import com.litapp.core.formatSeriesDate
import com.litapp.core.seriesStateLabel
import java.util.Locale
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

internal class LiveCatalogueNavigation {
    val categoryList = LazyListState()
    val tagsHubList = LazyListState()
    val authorsHubList = LazyListState()
    val contestsList = LazyListState()
    val newStoriesList = LazyListState()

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
            Route.NewStories -> state.tab = Route.Browse
            Route.CategoryFeed, Route.TagsHub, Route.Contests, Route.AuthorsHub -> state.tab = Route.Browse
            else -> state.tab = Route.Browse
        }
    }
}

@Composable
internal fun LiveCatalogueScreen(state: AppState, nav: LiveCatalogueNavigation, palette: Palette) {
    val scope = rememberCoroutineScope()
    when (state.tab) {
        Route.Browse -> {
            CategoriesScreen(
                categories = state.liveCategories,
                onSearchStories = { state.openSearch(fromBrowse = true) },
                onOpenCategory = { selected -> scope.launch { state.openLiveCategoryFeed(selected) } },
                palette = palette,
                listState = nav.categoryList,
                popularTags = state.popularTags,
                onOpenPopularTag = if (state.isLiveEnabled) state::openSearchFromPopularTag else null,
                onOpenTopStories = if (state.isLiveEnabled) ({ scope.launch { state.openTopStories() } }) else null,
                onOpenTagsHub = if (state.isLiveEnabled) ({ scope.launch { state.openTagsHub() } }) else null,
                onOpenContests = if (state.isLiveEnabled) ({ scope.launch { state.openContests() } }) else null,
                onOpenAuthorsHub = if (state.isLiveEnabled) ({ scope.launch { state.openAuthorsHub() } }) else null,
                onOpenNewStories = if (state.isLiveEnabled) ({ scope.launch { state.openNewStories() } }) else null,
                onOpenFilters = state::openSearchFilters,
                browseLoading = state.liveCategoriesLoading,
                browseError = state.liveCategoriesError,
                browseChallengeUrl = state.liveBrowseChallengeUrl,
                onRetryBrowse = { scope.launch { state.loadLiveBrowse() } },
                onVerifyBrowse = { url -> state.openCloudflareVerify(url) { state.loadLiveBrowse() } },
            )
        }
        Route.CategoryFeed -> {
            val liveCat = state.activeLiveCategory ?: return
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
                onRetry = { scope.launch { state.openLiveCategoryFeed(liveCat, state.liveFeedOrder, state.liveFeedPeriod) } },
                onVerifyFeed = { url -> state.openCloudflareVerify(url) { state.openLiveCategoryFeed(liveCat, state.liveFeedOrder, state.liveFeedPeriod) } },
                onOpenSubmission = { sub -> scope.launch { state.openLiveSubmission(sub) } },
                onDismissReaderError = state::dismissLiveReaderError,
                onRetryReader = { scope.launch { state.retryLastLiveSubmission() } },
                onVerifyReader = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
                onSpinStory = if (state.isLiveEnabled && liveCat.id > 0) {
                    { scope.launch { state.spinRandomStory(liveCat) } }
                } else null,
                spinnerBusy = state.spinnerBusy,
                mixedLanguageCaveat = state.language != LitLanguage.English,
                palette = palette,
            )
        }
        Route.Series -> LiveSeriesScreen(state, palette)
        Route.Author -> LiveAuthorScreen(state, palette)
        Route.TagsHub -> TagsHubScreen(state, palette, nav.tagsHubList)
        Route.AuthorsHub -> AuthorsHubScreen(state, palette, nav.authorsHubList)
        Route.Contests -> ContestsScreen(state, palette, nav.contestsList)
        Route.NewStories -> NewStoriesScreen(state, palette, nav.newStoriesList)
        else -> Unit
    }
}

@Composable
private fun LiveSeriesScreen(state: AppState, palette: Palette) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            SectionKicker("Series", palette, modifier = Modifier.padding(top = 4.dp))
            Text(
                state.liveSeriesTitle.ifBlank { state.liveSeriesMeta?.title.orEmpty() }.ifBlank { "Series" },
                color = palette.ink,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            )
            LiveStoryLoadingNotice(
                loading = state.liveReaderLoading,
                error = state.liveReaderError,
                challengeUrl = state.liveReaderChallengeUrl,
                palette = palette,
                onDismiss = state::dismissLiveReaderError,
                onRetry = { scope.launch { state.retryLastLiveSubmission() } },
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
        }
        if (state.liveSeriesLoading) {
            item { Text("Loading series works…", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
        } else if (state.liveSeriesWorks.isEmpty() && state.liveSeriesError == null) {
            item { Text("No works returned in this series.", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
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
                    LiveSubmissionRow(sub, palette) { scope.launch { state.openLiveSubmission(sub) } }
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
                        fontSize = 12.sp,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                    )
                }
                if (updated.isNotEmpty()) {
                    Text(
                        "Updated $updated",
                        color = palette.mut,
                        fontSize = 12.sp,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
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
                SectionKicker("About this series", palette)
                Text(
                    meta.description,
                    color = palette.ink,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun LiveAuthorScreen(state: AppState, palette: Palette) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    val profile = state.liveAuthorProfile ?: return
    LazyColumn(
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
                    SectionKicker("Author", palette)
                    Text(
                        profile.username,
                        color = palette.ink,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                    )
                    if (state.liveAuthorWorks.isNotEmpty()) {
                        Text(
                            "${state.liveAuthorWorks.size} loaded",
                            color = palette.act,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        )
                    }
                    if (profile.bio.isNotBlank()) {
                        Text(
                            profile.bio,
                            color = palette.mut,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
            }
            LiveStoryLoadingNotice(
                loading = state.liveReaderLoading,
                error = state.liveReaderError,
                challengeUrl = state.liveReaderChallengeUrl,
                palette = palette,
                onDismiss = state::dismissLiveReaderError,
                onRetry = { scope.launch { state.retryLastLiveSubmission() } },
                onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
            )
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
        if (state.liveAuthorLoading && state.liveAuthorWorks.isEmpty()) {
            item { Text("Loading author works…", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
        } else if (state.liveAuthorWorks.isEmpty() && state.liveAuthorError == null) {
            item { Text("No stories found for this author.", color = palette.mut, modifier = Modifier.padding(vertical = 12.dp)) }
        }
        items(state.liveAuthorWorks, key = { it.workId }) { sub ->
            LiveSubmissionRow(sub, palette) { scope.launch { state.openLiveSubmission(sub) } }
        }
        if (state.liveAuthorPage < state.liveAuthorTotalPages) {
            item {
                OutlinedButton(
                    onClick = { scope.launch { state.loadMoreLiveAuthorWorks() } },
                    enabled = !state.liveAuthorLoading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (state.liveAuthorLoading) "Loading…" else "More works", color = palette.act)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
