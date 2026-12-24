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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.CommentSort
import com.litapp.core.LiveComment
import com.litapp.core.formatCommentDate
import com.litapp.core.sortComments
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun StoryCommentsScreen(state: AppState, palette: Palette) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    val context = LocalContext.current
    var browserFailed by remember { mutableStateOf(false) }
    val cleanSlug = state.commentsStorySlug.trim().trim('/')
    val commentsUrl = "https://www.literotica.com/s/$cleanSlug/comments"
    val sortedComments = remember(state.commentsItems, state.commentsSort) {
        sortComments(state.commentsItems, state.commentsSort)
    }
    val loadedCount = state.commentsItems.size
    val metaLine = when {
        state.commentsTotal > 0 && loadedCount != state.commentsTotal ->
            "${String.format(Locale.US, "%,d", state.commentsTotal)} comments · $loadedCount loaded"
        state.commentsTotal > 0 ->
            "${String.format(Locale.US, "%,d", state.commentsTotal)} comments"
        loadedCount > 0 -> "$loadedCount comments loaded"
        else -> ""
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            FieldLabel("Comments", palette, modifier = Modifier.padding(top = 4.dp))
            Text(
                state.commentsStoryTitle.ifBlank { "Story comments" },
                color = palette.ink,
                style = AppType.screenTitle,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (metaLine.isNotBlank()) {
                Text(
                    metaLine,
                    color = palette.act,
                    style = AppType.supporting.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TABULAR_NUMS,
                    ),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.height(density.sectionGap))
            SegmentedPeriodBar(
                labels = CommentSort.entries.map { it.label },
                selectedIndex = CommentSort.entries.indexOf(state.commentsSort).coerceAtLeast(0),
                palette = palette,
                onSelect = { idx -> CommentSort.entries.getOrNull(idx)?.let(state::setCommentSort) },
            )
            Text(
                "Sort applies to comments loaded here. The server ignores sort order, so Show more pages arrive unsorted.",
                color = palette.mut,
                style = AppType.supporting,
                modifier = Modifier.padding(top = 6.dp, bottom = density.sectionGap),
            )
            LiveStatusBanner(
                error = state.commentsError,
                challengeUrl = state.commentsChallengeUrl,
                palette = palette,
                onRetry = { scope.launch { state.retryStoryComments() } },
                onVerifyInApp = { url ->
                    state.openCloudflareVerify(url) { state.retryStoryComments() }
                },
                modifier = Modifier.padding(bottom = density.sectionGap),
            )
        }
        if (state.commentsLoading && state.commentsItems.isEmpty()) {
            item {
                Text(
                    "Loading comments…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else if (
            state.commentsItems.isEmpty() &&
            state.commentsError == null &&
            state.commentsChallengeUrl == null
        ) {
            item {
                EmptyStateIllustration(
                    icon = LitIcons.BookOpen,
                    title = "No comments yet",
                    body = "Be the first to comment on Literotica in the browser.",
                    palette = palette,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        itemsIndexed(sortedComments, key = { _, comment -> comment.id }) { idx, comment ->
            CommentRow(
                comment = comment,
                palette = palette,
                onOpenAuthor = {
                    scope.launch {
                        state.openLiveAuthor(comment.authorId, comment.displayAuthor, from = Route.StoryComments)
                    }
                },
            )
            if (idx < sortedComments.lastIndex) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
            }
        }
        if (state.commentsPage < state.commentsLastPage) {
            item {
                OutlinedButton(
                    onClick = { scope.launch { state.loadMoreStoryComments() } },
                    enabled = !state.commentsLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        if (state.commentsLoading) "Loading…" else "Show more",
                        color = if (state.commentsLoading) palette.mut else palette.act,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = density.sectionGap, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SourceBadge("Opens website", SourceKind.Website, palette)
                Text(
                    "LitApp is read-only. Post or report comments on Literotica in the browser.",
                    color = palette.mut,
                    style = AppType.supporting,
                )
                OutlinedButton(
                    onClick = { browserFailed = !openPinnedSiteBrowser(context, commentsUrl) },
                    enabled = cleanSlug.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        "Open comments on Literotica ↗",
                        color = if (cleanSlug.isNotBlank()) palette.act else palette.mut,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (browserFailed) {
                    Text(
                        "No browser could open Literotica.",
                        color = palette.acc,
                        style = AppType.supporting,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: LiveComment,
    palette: Palette,
    onOpenAuthor: () -> Unit,
) {
    val density = LocalDensityTokens.current
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = density.rowVerticalPad)) {
        val headerModifier = if (comment.hasProfile) {
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onOpenAuthor)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Open author ${comment.displayAuthor}"
                }
        } else {
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
        }
        Row(
            modifier = headerModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MonogramAvatar(name = comment.displayAuthor, size = 36.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    comment.displayAuthor,
                    color = if (comment.hasProfile) palette.act else palette.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val dateText = formatCommentDate(comment.dateEpochSec)
                if (dateText.isNotBlank()) {
                    Text(
                        dateText,
                        color = palette.mut,
                        fontSize = 12.sp,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                    )
                }
            }
            if (comment.hasProfile) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.mut,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (comment.title.isNotBlank()) {
            Text(
                comment.title,
                color = palette.ink,
                style = AppType.control.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Text(
            comment.text.ifBlank { "(No text)" },
            color = if (comment.text.isBlank()) palette.mut else palette.ink,
            style = AppType.body,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
