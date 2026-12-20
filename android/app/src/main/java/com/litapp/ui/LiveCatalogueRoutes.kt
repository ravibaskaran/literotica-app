package com.litapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

internal val liveCatalogueRoutes = setOf(
    Route.CategoryFeed,
    Route.Series,
    Route.Author,
    Route.TagsHub,
    Route.Contests,
    Route.AuthorsHub,
)

internal class LiveCatalogueNavigation {
    val categoryList = LazyListState()
    val tagsHubList = LazyListState()
    val authorsHubList = LazyListState()
    val contestsList = LazyListState()

    fun back(state: AppState) {
        when (state.tab) {
            Route.Series -> {
                state.clearLiveSeriesAndAuthor()
                state.tab = Route.Details
            }
            Route.Author -> {
                state.clearLiveSeriesAndAuthor()
                state.tab = state.authorOriginRoute()
            }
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
                palette = palette,
            )
        }
        Route.Series -> LiveSeriesScreen(state, palette)
        Route.Author -> LiveAuthorScreen(state, palette)
        Route.TagsHub -> TagsHubScreen(state, palette, nav.tagsHubList)
        Route.AuthorsHub -> AuthorsHubScreen(state, palette, nav.authorsHubList)
        Route.Contests -> ContestsScreen(state, palette, nav.contestsList)
        else -> Unit
    }
}

@Composable
private fun LiveSeriesScreen(state: AppState, palette: Palette) {
    val scope = rememberCoroutineScope()
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text("SERIES", color = palette.acc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(state.liveSeriesTitle.ifBlank { "Series" }, color = palette.ink, fontSize = 32.sp, fontFamily = FontFamily.Serif)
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
                onRetry = { state.liveSeriesId?.let { id -> scope.launch { state.openLiveSeries(id, state.liveSeriesTitle) } } },
                onVerifyInApp = { url ->
                    state.openCloudflareVerify(url) {
                        state.liveSeriesId?.let { id -> state.openLiveSeries(id, state.liveSeriesTitle) }
                    }
                },
            )
        }
        if (state.liveSeriesLoading) {
            item { Text("Loading series works…", color = palette.mut) }
        } else if (state.liveSeriesWorks.isEmpty() && state.liveSeriesError == null) {
            item { Text("No works returned in this series.", color = palette.mut) }
        }
        items(state.liveSeriesWorks, key = { it.workId }) { sub ->
            LiveSubmissionRow(sub, palette) { scope.launch { state.openLiveSubmission(sub) } }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun LiveAuthorScreen(state: AppState, palette: Palette) {
    val scope = rememberCoroutineScope()
    val profile = state.liveAuthorProfile ?: return
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text("AUTHOR", color = palette.acc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(profile.username, color = palette.ink, fontSize = 32.sp, fontFamily = FontFamily.Serif)
            if (profile.bio.isNotBlank()) {
                Text(profile.bio, color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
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
                onRetry = { scope.launch { state.openLiveAuthor(profile.userId, profile.username) } },
                onVerifyInApp = { url ->
                    state.openCloudflareVerify(url) { state.openLiveAuthor(profile.userId, profile.username) }
                },
            )
        }
        if (state.liveAuthorLoading && state.liveAuthorWorks.isEmpty()) {
            item { Text("Loading author works…", color = palette.mut) }
        } else if (state.liveAuthorWorks.isEmpty() && state.liveAuthorError == null) {
            item { Text("No stories found for this author.", color = palette.mut) }
        }
        items(state.liveAuthorWorks, key = { it.workId }) { sub ->
            LiveSubmissionRow(sub, palette) { scope.launch { state.openLiveSubmission(sub) } }
        }
        if (state.liveAuthorPage < state.liveAuthorTotalPages) {
            item {
                OutlinedButton(
                    onClick = { scope.launch { state.loadMoreLiveAuthorWorks() } },
                    enabled = !state.liveAuthorLoading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(if (state.liveAuthorLoading) "Loading…" else "More works", color = palette.act)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
