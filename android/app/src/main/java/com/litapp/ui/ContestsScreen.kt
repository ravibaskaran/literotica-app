package com.litapp.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LiveSearchSort
import kotlinx.coroutines.launch

private const val CONTESTS_URL = "https://www.literotica.com/contests/"

@Composable
internal fun ContestsScreen(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val sortChoices = listOf(
        LiveSearchSort.DateDesc to "Newest",
        LiveSearchSort.DateAsc to "Oldest",
        LiveSearchSort.VoteDesc to "Votes",
        LiveSearchSort.CommentsDesc to "Comments",
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text(
                "Contests",
                color = palette.ink,
                fontSize = 36.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                "Browse published contest winners natively, or open Literotica for active contest rules and entries.",
                color = palette.mut,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            )
            OutlinedButton(
                onClick = { openPinnedSiteBrowser(context, CONTESTS_URL) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(bottom = 12.dp),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("Open contests on Literotica", color = palette.act)
            }
            Text(
                "Contest winners",
                color = palette.ink,
                fontSize = 22.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
            ) {
                sortChoices.forEach { (sort, label) ->
                    SelectableChip(label, state.contestsSort == sort, palette) {
                        scope.launch { state.setContestsSort(sort) }
                    }
                }
            }
            if (state.liveCategories.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                ) {
                    SelectableChip("All categories", state.contestsCategoryId == null, palette) {
                        scope.launch { state.setContestsCategory(null) }
                    }
                    state.liveCategories.forEach { category ->
                        SelectableChip(category.name, state.contestsCategoryId == category.id, palette) {
                            scope.launch { state.setContestsCategory(category.id) }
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
                onRetry = { scope.launch { state.retryLastLiveSubmission() } },
                onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
            )
            LiveStatusBanner(
                error = state.contestsError,
                challengeUrl = state.contestsChallengeUrl,
                palette = palette,
                onRetry = { scope.launch { state.loadContests(reset = true) } },
                onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.loadContests(reset = true) } },
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        if (state.contestsLoading && state.contestsItems.isEmpty()) {
            item {
                Text("Loading contest winners…", color = palette.mut, fontSize = 15.sp, modifier = Modifier.padding(vertical = 18.dp))
            }
        } else if (state.contestsItems.isEmpty() && state.contestsError == null && state.contestsChallengeUrl == null) {
            item {
                Text("No contest winners found for this filter.", color = palette.mut, fontSize = 15.sp, modifier = Modifier.padding(vertical = 18.dp))
            }
        }
        items(state.contestsItems, key = { it.workId }) { winner ->
            LiveSubmissionRow(winner, palette) { scope.launch { state.openLiveSubmission(winner) } }
        }
        if (state.contestsPage < state.contestsTotalPages) {
            item {
                OutlinedButton(
                    onClick = { scope.launch { state.loadMoreContests() } },
                    enabled = !state.contestsLoading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = palette.act)
                    Text(
                        if (state.contestsLoading) "Loading…" else "More winners",
                        color = palette.act,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
