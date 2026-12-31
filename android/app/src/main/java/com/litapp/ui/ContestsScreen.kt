package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LiveSearchSort
import kotlinx.coroutines.launch

private const val CONTESTS_URL = "https://www.literotica.com/contests/"

internal data class ContestsEmptyCopy(val title: String, val body: String)

internal fun contestsEmptyCopy(categoryFiltered: Boolean): ContestsEmptyCopy = if (categoryFiltered) {
    ContestsEmptyCopy(
        title = "No contest winners",
        body = "No winners matched this category filter.",
    )
} else {
    ContestsEmptyCopy(
        title = "No contest winners",
        body = "No contest winners are available to show.",
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContestsScreen(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensityTokens.current
    val dark = LocalIsDarkTheme.current
    var showCategorySheet by remember { mutableStateOf(false) }
    var browserError by remember { mutableStateOf(false) }
    val sortChoices = listOf(
        LiveSearchSort.DateDesc to "Newest",
        LiveSearchSort.VoteDesc to "Votes",
        LiveSearchSort.CommentsDesc to "Comments",
        LiveSearchSort.DateAsc to "Oldest",
    )
    val selectedCategoryName = state.liveCategories.firstOrNull { it.id == state.contestsCategoryId }?.name ?: "All"
    // NX-12: sort/category change closes the panel; paging appends keep the same key.
    val contestsInfoKey = StoryDisclosureState.listKey(
        "Contests",
        "winners",
        query = "${state.contestsSort}:${state.contestsCategoryId}",
    )
    val contestWorkIds = state.contestsItems.map { it.workId }
    LaunchedEffect(contestsInfoKey, contestWorkIds) {
        state.syncStoryInfo(contestsInfoKey, contestWorkIds)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Contests",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "WINNERS",
                    color = ChickletPalettes.goldText(dark),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp,
                )
            }

            // Compact featured browser-handoff banner card
            val bannerShape = RoundedCornerShape(14.dp)
            val bannerBg = ChickletPalettes.alertWarmSurface(dark)
            val bannerBorder = ChickletPalettes.accentBarGold(dark).copy(alpha = 0.22f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .background(bannerBg, bannerShape)
                    .border(1.dp, bannerBorder, bannerShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Active rules & entries",
                        color = palette.ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (dark) ChickletPalettes.GoldDark else ChickletPalettes.contests(false).fill)
                        .clickable(role = Role.Button) {
                            browserError = !openPinnedSiteBrowser(context, CONTESTS_URL)
                        }
                        .semantics { contentDescription = "Open contests on the website" }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            LitIcons.Globe,
                            contentDescription = null,
                            tint = palette.on,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            "Open site",
                            color = palette.on,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (browserError) {
                Text(
                    BROWSER_UNAVAILABLE_MESSAGE,
                    color = palette.acc,
                    fontSize = 12.5.sp,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            EditorialTabRow(
                labels = sortChoices.map { it.second },
                selectedIndex = sortChoices.indexOfFirst { it.first == state.contestsSort }.coerceAtLeast(0),
                palette = palette,
                onSelect = { idx -> scope.launch { state.setContestsSort(sortChoices[idx].first) } },
                modifier = Modifier.padding(bottom = 8.dp),
            )

            ChoiceFlowRow(
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                if (state.liveCategories.isNotEmpty()) {
                    FlowChip(
                        label = "Category: $selectedCategoryName ▾",
                        selected = false,
                        palette = palette,
                        onClick = { showCategorySheet = true },
                        role = Role.Button,
                    )
                }
                TextButton(
                    onClick = { state.openHelpEditorial(from = Route.Contests) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Open archives and rules" },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(
                        "Archives & rules",
                        color = palette.act,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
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
            if (state.contestsItems.isEmpty()) {
                LiveStatusBanner(
                    error = state.contestsError,
                    challengeUrl = state.contestsChallengeUrl,
                    palette = palette,
                    onRetry = { scope.launch { state.loadContests(reset = true) } },
                    onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.loadContests(reset = true) } },
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
        if (state.contestsLoading && state.contestsItems.isEmpty()) {
            item {
                Text(
                    "Loading contest winners…",
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .padding(vertical = 18.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else if (state.contestsItems.isEmpty() && state.contestsError == null && state.contestsChallengeUrl == null) {
            item {
                val emptyCopy = contestsEmptyCopy(categoryFiltered = state.contestsCategoryId != null)
                EmptyStateIllustration(
                    icon = LitIcons.Trophy,
                    title = emptyCopy.title,
                    body = emptyCopy.body,
                    palette = palette,
                )
            }
        }
        items(state.contestsItems, key = { it.workId }) { winner ->
            LiveSubmissionRow(
                winner,
                palette,
                isSaved = winner.workId in state.downloadedIds,
                expanded = state.storyInfoOpen(contestsInfoKey, winner.workId),
                withInfo = true,
                primaryLabel = state.storyPrimaryLabel(winner.workId),
                onToggleInfo = { state.toggleStoryInfo(contestsInfoKey, winner.workId) },
            ) {
                state.launchUiLoad { state.openStoryFromSubmission(winner) }
            }
        }
        if (state.contestsItems.isNotEmpty() &&
            (state.contestsError != null || state.contestsChallengeUrl != null)
        ) {
            item {
                LiveStatusBanner(
                    error = state.contestsError,
                    challengeUrl = state.contestsChallengeUrl,
                    palette = palette,
                    onRetry = { scope.launch { state.loadMoreContests() } },
                    onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.loadMoreContests() } },
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
        if (state.contestsPage < state.contestsTotalPages) {
            item {
                OutlinedButton(
                    onClick = { scope.launch { state.loadMoreContests() } },
                    enabled = !state.contestsLoading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = palette.act)
                    Text(
                        if (state.contestsLoading) "Loading…" else "More winners",
                        color = palette.act,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showCategorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showCategorySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.bg,
        ) {
            val sheetGap = density.gridGap
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(sheetGap),
            ) {
                item {
                    Text(
                        "Filter by category",
                        color = palette.ink,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                item {
                    TagChip(
                        label = "All categories",
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        modifier = Modifier.fillMaxWidth(),
                        selected = state.contestsCategoryId == null,
                        role = Role.RadioButton,
                        fillWidth = true,
                        onClick = {
                            showCategorySheet = false
                            scope.launch { state.setContestsCategory(null) }
                        },
                    )
                }
                items(state.liveCategories, key = { it.id }) { category ->
                    TagChip(
                        label = category.name,
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        modifier = Modifier.fillMaxWidth(),
                        selected = state.contestsCategoryId == category.id,
                        role = Role.RadioButton,
                        fillWidth = true,
                        onClick = {
                            showCategorySheet = false
                            scope.launch { state.setContestsCategory(category.id) }
                        },
                    )
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}
