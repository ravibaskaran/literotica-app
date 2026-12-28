package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LiteroticaApiClient
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun NewStoriesScreen(state: AppState, palette: Palette, listState: LazyListState) {
    NewStoriesFeed(
        state = state,
        palette = palette,
        listState = listState,
        disclosureRoute = "NewStories",
        showTitle = true,
    )
}

/**
 * NX-11: bounded New Stories feed shared by the Reading Desk Browse home (New) and the
 * legacy Route.NewStories wrapper, so lead promotion, paging and disclosure live in one place.
 */
@Composable
internal fun NewStoriesFeed(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
    disclosureRoute: String,
    showTitle: Boolean,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    var jumpInput by rememberSaveable { mutableStateOf("") }

    // NX-12: one stable identity per loaded page (a page load replaces items, never appends).
    val newStoriesInfoKey = StoryDisclosureState.listKey(disclosureRoute, "new", page = state.newStoriesPage)
    val newStoriesIds = state.newStoriesItems.map { it.workId }
    LaunchedEffect(newStoriesInfoKey, newStoriesIds) {
        state.syncStoryInfo(newStoriesInfoKey, newStoriesIds)
    }
    // NX-11: first valid story in feed order becomes the lead, shown once and excluded below.
    val lead = BrowseHomePolicy.leadFor(state.newStoriesItems)
    val rowItems = BrowseHomePolicy.rowsAfterLead(state.newStoriesItems)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            if (showTitle) {
                FieldLabel("Latest", palette, modifier = Modifier.padding(top = 4.dp))
                Text(
                    "New Stories",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            if (state.newStoriesTotal > 0) {
                Text(
                    "${String.format(Locale.US, "%,d", state.newStoriesTotal)} stories",
                    color = palette.act,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                    modifier = Modifier.padding(
                        top = if (showTitle) 2.dp else 4.dp,
                        bottom = density.sectionGap,
                    ),
                )
            } else {
                Spacer(Modifier.height(if (showTitle) density.sectionGap else 4.dp))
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
                error = state.newStoriesError,
                challengeUrl = state.newStoriesChallengeUrl,
                palette = palette,
                onRetry = { scope.launch { state.loadNewStoriesPage(state.newStoriesPage) } },
                onVerifyInApp = { url ->
                    state.openCloudflareVerify(url) { state.loadNewStoriesPage(state.newStoriesPage) }
                },
                modifier = Modifier.padding(bottom = density.sectionGap),
            )
        }
        lead?.let { story ->
            item(key = "lead-${story.workId}") {
                val leadDuration = StoryDurationPolicy.label(story.wordsCount)
                val leadExpanded = state.storyInfoOpen(newStoriesInfoKey, story.workId)
                val openLead: () -> Unit = { scope.launch { state.openStoryFromSubmission(story) } }
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.soft)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button, onClick = openLead)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = StorySelectorPolicy.openLabel(
                                        story.title,
                                        story.authorName,
                                        leadDuration,
                                        "Read",
                                    )
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Jacket(
                                coverKey = story.workId,
                                title = story.title,
                                category = story.categoryName.ifBlank { "STORY" },
                                surface = palette.soft,
                                modifier = Modifier.width(84.dp).height(116.dp),
                                cornerRadius = 8.dp,
                            )
                            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                if (story.categoryName.isNotBlank()) {
                                    Text(
                                        story.categoryName.uppercase(Locale.US),
                                        color = palette.act,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    story.title,
                                    color = palette.ink,
                                    style = AppType.storyTitle.copy(fontSize = 20.sp, lineHeight = 25.sp),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                                if (story.authorName.isNotBlank()) {
                                    Text(
                                        story.authorName,
                                        color = palette.mut,
                                        fontSize = 13.5.sp,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                                if (leadDuration != null) {
                                    Text(
                                        leadDuration,
                                        color = palette.mut,
                                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        }
                        StoryInfoButton(
                            expanded = leadExpanded,
                            title = story.title,
                            onClick = { state.toggleStoryInfo(newStoriesInfoKey, story.workId) },
                            palette = palette,
                            modifier = Modifier.background(palette.panel, RoundedCornerShape(10.dp)),
                        )
                    }
                    if (leadExpanded) {
                        StoryInfoPanel(
                            category = story.categoryName,
                            duration = leadDuration,
                            synopsis = StorySynopsisPolicy.clean(story.description),
                            primaryLabel = "Read",
                            onPrimary = openLead,
                            onCollapse = { state.toggleStoryInfo(newStoriesInfoKey, story.workId) },
                            palette = palette,
                        )
                    }
                }
            }
        }
        if (state.newStoriesLoading && state.newStoriesItems.isEmpty()) {
            item {
                Text(
                    "Loading new stories…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else if (
            state.newStoriesItems.isEmpty() &&
            state.newStoriesError == null &&
            state.newStoriesChallengeUrl == null
        ) {
            item {
                EmptyStateIllustration(
                    icon = LitIcons.BookOpen,
                    title = "No new stories",
                    body = if (state.newStoriesPage > 1) {
                        "Nothing was returned for this page. Go back to page 1 or try again."
                    } else {
                        "Nothing was returned for this page. Try again."
                    },
                    palette = palette,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    ctaLabel = if (state.newStoriesPage > 1) "Go to page 1" else "Retry",
                    onCta = {
                        scope.launch {
                            state.loadNewStoriesPage(if (state.newStoriesPage > 1) 1 else state.newStoriesPage)
                        }
                    },
                )
            }
        }
        items(rowItems, key = { it.workId }) { sub ->
            LiveSubmissionRow(
                submission = sub,
                palette = palette,
                isSaved = sub.workId in state.downloadedIds,
                onOpen = { scope.launch { state.openStoryFromSubmission(sub) } },
                expanded = state.storyInfoOpen(newStoriesInfoKey, sub.workId),
                withInfo = true,
                primaryLabel = state.storyPrimaryLabel(sub.workId),
                onToggleInfo = { state.toggleStoryInfo(newStoriesInfoKey, sub.workId) },
            )
        }
        if (state.newStoriesItems.isNotEmpty() || state.newStoriesTotalPages > 1) {
            item {
                val totalPages = state.newStoriesTotalPages.coerceAtLeast(1)
                val currentPage = state.newStoriesPage.coerceIn(1, totalPages)
                val trimmedJump = jumpInput.trim()
                val jumpTarget = LiteroticaApiClient.validatePageJump(jumpInput, totalPages)
                val canJump = jumpTarget != null && !state.newStoriesLoading
                val submitJump = {
                    if (jumpTarget != null && !state.newStoriesLoading) {
                        jumpInput = ""
                        scope.launch { state.loadNewStoriesPage(jumpTarget) }
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Page $currentPage of $totalPages",
                        color = palette.mut,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val canPrev = !state.newStoriesLoading && currentPage > 1
                        val canNext = !state.newStoriesLoading && currentPage < totalPages
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    state.loadNewStoriesPage(
                                        LiteroticaApiClient.stepPage(currentPage, -1, totalPages),
                                    )
                                }
                            },
                            enabled = canPrev,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                "Prev",
                                color = if (canPrev) palette.act else palette.mut,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    state.loadNewStoriesPage(
                                        LiteroticaApiClient.stepPage(currentPage, 1, totalPages),
                                    )
                                }
                            },
                            enabled = canNext,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                "Next",
                                color = if (canNext) palette.act else palette.mut,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    TonalField(
                        value = jumpInput,
                        onValueChange = { jumpInput = it },
                        placeholder = "Page #",
                        palette = palette,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitJump() }),
                        a11yLabel = "Page number",
                        minHeight = 48.dp,
                        trailing = {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable(enabled = canJump, role = Role.Button, onClick = submitJump)
                                    .semantics { contentDescription = "Go to page" }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "Go",
                                    color = if (canJump) palette.act else palette.mut,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        },
                    )
                    if (trimmedJump.isNotEmpty() && jumpTarget == null) {
                        Text(
                            "Enter a page from 1 to $totalPages.",
                            color = palette.acc,
                            style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
