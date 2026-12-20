package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LiveCategory
import com.litapp.core.LiveFeedOrder
import com.litapp.core.LivePeriod
import com.litapp.core.LiveSubmission
import com.litapp.core.LiveTag
import java.util.Locale

@Composable
fun CategoriesScreen(
    categories: List<LiveCategory>,
    onSearchStories: () -> Unit,
    onOpenCategory: (LiveCategory) -> Unit,
    palette: Palette,
    listState: LazyListState = rememberLazyListState(),
    popularTags: List<LiveTag> = emptyList(),
    onOpenPopularTag: ((String) -> Unit)? = null,
    onOpenTopStories: (() -> Unit)? = null,
    onOpenTagsHub: (() -> Unit)? = null,
    onOpenContests: (() -> Unit)? = null,
    onOpenAuthorsHub: (() -> Unit)? = null,
    browseLoading: Boolean = false,
    browseError: String? = null,
    browseChallengeUrl: String? = null,
    onRetryBrowse: (() -> Unit)? = null,
    onVerifyBrowse: ((String) -> Unit)? = null,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text("Categories", color = palette.ink, fontSize = 36.sp, fontFamily = FontFamily.Serif)
            OutlinedButton(
                onClick = onSearchStories,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp),
            ) { Text("Search stories", color = palette.act) }
            if (onOpenTopStories != null || onOpenTagsHub != null || onOpenContests != null || onOpenAuthorsHub != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp),
                ) {
                    onOpenTopStories?.let { ShortcutChip("Top stories", palette, it) }
                    onOpenTagsHub?.let { ShortcutChip("Tags", palette, it) }
                    onOpenContests?.let { ShortcutChip("Contests", palette, it) }
                    onOpenAuthorsHub?.let { ShortcutChip("Authors", palette, it) }
                }
            }
            if (browseError != null || browseChallengeUrl != null) {
                LiveStatusBanner(
                    error = browseError,
                    challengeUrl = browseChallengeUrl,
                    palette = palette,
                    onRetry = onRetryBrowse,
                    onVerifyInApp = onVerifyBrowse,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            if (popularTags.isNotEmpty() && onOpenPopularTag != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Popular tags",
                        color = palette.ink,
                        fontSize = 22.sp,
                        fontFamily = FontFamily.Serif,
                    )
                    if (onOpenTagsHub != null) {
                        Text(
                            "See all",
                            color = palette.act,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.heightIn(min = 48.dp)
                                .clickable(onClick = onOpenTagsHub)
                                .padding(horizontal = 6.dp, vertical = 12.dp)
                                .semantics { contentDescription = "See all tags" },
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    popularTags.take(20).forEach { tag ->
                        SelectedTagChip(tag.tag, palette) { onOpenPopularTag(tag.tag) }
                    }
                }
            }
            Text(
                "Browse A–Z",
                color = palette.ink,
                fontSize = 25.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
            )
        }
        if (browseLoading && categories.isEmpty()) {
            item {
                Text(
                    "Loading categories…",
                    color = palette.mut,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        } else if (categories.isEmpty() && browseError == null && browseChallengeUrl == null) {
            item {
                Text(
                    "No categories loaded yet. Connect and retry, or open Library for offline downloads.",
                    color = palette.mut,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
        items(categories, key = { it.id }) { category ->
            CatalogueCategoryRow(category, palette, onOpenCategory)
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
internal fun LiveCategoryFeedScreen(
    category: LiveCategory,
    items: List<LiveSubmission>,
    order: LiveFeedOrder,
    period: LivePeriod,
    loading: Boolean,
    hasMore: Boolean,
    error: String?,
    challengeUrl: String?,
    readerLoading: Boolean,
    readerError: String?,
    readerChallengeUrl: String?,
    onOrderChange: (LiveFeedOrder) -> Unit,
    onPeriodChange: (LivePeriod) -> Unit,
    onMore: () -> Unit,
    onRetry: () -> Unit,
    onVerifyFeed: ((String) -> Unit)? = null,
    onOpenSubmission: (LiveSubmission) -> Unit,
    onDismissReaderError: () -> Unit,
    onRetryReader: (() -> Unit)? = null,
    onVerifyReader: ((String) -> Unit)? = null,
    palette: Palette,
    listState: LazyListState = rememberLazyListState(),
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text(
                category.name,
                color = palette.ink,
                fontSize = 36.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 8.dp, bottom = 14.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
            ) {
                LiveFeedOrder.entries.forEach { candidate ->
                    SelectableChip(candidate.liveLabel(), order == candidate, palette) { onOrderChange(candidate) }
                }
            }
            if (order.isRanked) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
                ) {
                    LivePeriod.entries.forEach { candidate ->
                        SelectableChip(candidate.label, period == candidate, palette) { onPeriodChange(candidate) }
                    }
                }
                Text(
                    "Sorted by ${order.sortCaption()} within loaded ${period.label.lowercase()} results.",
                    color = palette.mut,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            LiveStoryLoadingNotice(
                loading = readerLoading,
                error = readerError,
                challengeUrl = readerChallengeUrl,
                palette = palette,
                onDismiss = onDismissReaderError,
                onRetry = onRetryReader,
                onVerifyInApp = onVerifyReader,
            )
            LiveStatusBanner(
                error = error,
                challengeUrl = challengeUrl,
                palette = palette,
                onRetry = onRetry,
                onVerifyInApp = onVerifyFeed,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        if (loading && items.isEmpty()) {
            item { Text("Loading stories…", color = palette.mut, fontSize = 15.sp, modifier = Modifier.padding(vertical = 20.dp)) }
        } else if (items.isEmpty() && error == null && challengeUrl == null) {
            item {
                Column(modifier = Modifier.padding(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (order.isRanked && period == LivePeriod.Today) {
                            "No stories ranked yet for Today."
                        } else {
                            "No stories found in this feed."
                        },
                        color = palette.mut,
                        fontSize = 15.sp,
                    )
                    if (order.isRanked && period == LivePeriod.Today) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShortcutChip("Try Week", palette) { onPeriodChange(LivePeriod.Week) }
                            ShortcutChip("Try Month", palette) { onPeriodChange(LivePeriod.Month) }
                        }
                    }
                }
            }
        }
        items(items, key = { it.workId }) { sub ->
            LiveSubmissionRow(sub, palette, extraMetric = sub.metricLabel(order)) { onOpenSubmission(sub) }
        }
        if (hasMore) {
            item {
                OutlinedButton(
                    onClick = onMore,
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = palette.act)
                    Text(
                        if (loading) "Loading…" else "More stories",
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

private fun LiveFeedOrder.liveLabel(): String = when (this) {
    LiveFeedOrder.TopRated -> "Top Rated"
    LiveFeedOrder.MostRead -> "Most Read"
    LiveFeedOrder.MostFavorited -> "Most Favorited"
    LiveFeedOrder.New -> "New"
    LiveFeedOrder.Random -> "Random"
}

private fun LiveFeedOrder.sortCaption(): String = when (this) {
    LiveFeedOrder.TopRated -> "rating"
    LiveFeedOrder.MostRead -> "views"
    LiveFeedOrder.MostFavorited -> "favorites"
    else -> "order"
}

private fun LiveSubmission.metricLabel(order: LiveFeedOrder): String? = when (order) {
    LiveFeedOrder.TopRated -> when {
        rateAll > 0.0 && rateCount > 0 -> String.format(Locale.US, "%.1f (%d votes)", rateAll, rateCount)
        rateAll > 0.0 -> String.format(Locale.US, "%.1f rating", rateAll)
        else -> null
    }
    LiveFeedOrder.MostRead -> if (viewCount > 0) "$viewCount views" else null
    LiveFeedOrder.MostFavorited -> if (favoriteCount > 0) "$favoriteCount favorites" else null
    else -> null
}

@Composable
private fun CatalogueCategoryRow(category: LiveCategory, palette: Palette, onOpen: (LiveCategory) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onOpen(category) }
                .semantics(mergeDescendants = true) { contentDescription = "Open ${category.name} category" }
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(category.name, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
internal fun SelectableChip(label: String, selected: Boolean, palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier.heightIn(min = 48.dp).border(1.dp, if (selected) palette.act else palette.rule, RoundedCornerShape(24.dp))
            .background(if (selected) palette.soft else Color.Transparent, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp)
            .semantics { contentDescription = "$label${if (selected) ", selected" else ""}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = palette.act, modifier = Modifier.size(16.dp))
        Text(
            label,
            color = if (selected) palette.act else palette.ink,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(start = if (selected) 3.dp else 0.dp),
        )
    }
}

@Composable
internal fun ShortcutChip(label: String, palette: Palette, onClick: () -> Unit) {
    Text(
        label,
        color = palette.ink,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.heightIn(min = 48.dp)
            .border(1.dp, palette.rule, RoundedCornerShape(24.dp))
            .background(palette.panel, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .semantics { contentDescription = "Open $label" },
    )
}

@Composable
private fun SelectedTagChip(label: String, palette: Palette, onRemove: () -> Unit) {
    Text(
        label,
        color = palette.act,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.heightIn(min = 48.dp).border(1.dp, palette.act, RoundedCornerShape(24.dp))
            .background(palette.soft, RoundedCornerShape(24.dp)).clickable(onClick = onRemove)
            .padding(horizontal = 13.dp, vertical = 10.dp).semantics { contentDescription = "Selected tag $label" },
    )
}
