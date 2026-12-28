package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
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
import com.litapp.core.LiveCategory
import com.litapp.core.LiveFeedOrder
import com.litapp.core.LivePeriod
import com.litapp.core.LiveSubmission
import com.litapp.core.LiveTag
import com.litapp.core.formatCompactCount
import java.util.Locale
import kotlinx.coroutines.launch

private data class AlphaGroup(val label: String, val items: List<LiveCategory>)

private fun groupCategoriesByAlpha(categories: List<LiveCategory>): List<AlphaGroup> {
    if (categories.isEmpty()) return emptyList()
    val buckets = listOf(
        "A – C" to { ch: Char -> ch in 'A'..'C' },
        "D – G" to { ch: Char -> ch in 'D'..'G' },
        "H – M" to { ch: Char -> ch in 'H'..'M' },
        "N – R" to { ch: Char -> ch in 'N'..'R' },
        "S – Z" to { ch: Char -> ch !in 'A'..'R' },
    )
    val sorted = categories.sortedBy { it.name.lowercase(Locale.US) }
    return buckets.mapNotNull { (label, predicate) ->
        val group = sorted.filter { predicate(it.name.trim().firstOrNull()?.uppercaseChar() ?: 'Z') }
        if (group.isEmpty()) null else AlphaGroup(label, group)
    }
}

@Composable
internal fun BrowseSearchRow(
    palette: Palette,
    onSearchStories: () -> Unit,
    onOpenFilters: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // Borderless tonal search trigger with a sibling 48dp Filters control
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panel, RoundedCornerShape(12.dp))
            .padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onSearchStories)
                .semantics(mergeDescendants = true) { contentDescription = "Search stories" }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = palette.act, modifier = Modifier.size(18.dp))
            Text(
                "Search stories",
                color = palette.mut,
                fontSize = 13.5.sp,
                modifier = Modifier.padding(horizontal = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { (onOpenFilters ?: onSearchStories).invoke() }
                .semantics { contentDescription = "Filters" }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Filters",
                color = palette.on,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(palette.act, RoundedCornerShape(7.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    onOpenNewStories: (() -> Unit)? = null,
    onOpenFilters: (() -> Unit)? = null,
    browseLoading: Boolean = false,
    browseError: String? = null,
    browseChallengeUrl: String? = null,
    onRetryBrowse: (() -> Unit)? = null,
    onVerifyBrowse: ((String) -> Unit)? = null,
) {
    val density = LocalDensityTokens.current
    val dark = LocalIsDarkTheme.current
    val isCompact = density.density == LayoutDensity.Compact
    val grouped = remember(categories) { groupCategoriesByAlpha(categories) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            BrowseSearchRow(
                palette = palette,
                onSearchStories = onSearchStories,
                onOpenFilters = onOpenFilters,
                modifier = Modifier.padding(top = 4.dp, bottom = density.sectionGap),
            )

            // Solid CoverPalettes 2x2 Chicklet Hub Deck (zero fabricated counts)
            if (onOpenTopStories != null || onOpenTagsHub != null || onOpenContests != null || onOpenAuthorsHub != null) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(density.gridGap),
                    modifier = Modifier.fillMaxWidth().padding(bottom = density.sectionGap),
                ) {
                    if (onOpenTopStories != null || onOpenContests != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(density.gridGap),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            onOpenTopStories?.let {
                                HubChickletCard(
                                    title = "Top Stories",
                                    subtitle = "Ranked & trending",
                                    icon = Icons.Filled.Star,
                                    iconTint = ChickletPalettes.GoldDark,
                                    tone = ChickletPalettes.topStories(dark),
                                    onClick = it,
                                    compact = isCompact,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            onOpenContests?.let {
                                HubChickletCard(
                                    title = "Contests",
                                    subtitle = "Winners & awards",
                                    icon = LitIcons.Trophy,
                                    tone = ChickletPalettes.contests(dark),
                                    onClick = it,
                                    compact = isCompact,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    if (onOpenTagsHub != null || onOpenAuthorsHub != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(density.gridGap),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            onOpenTagsHub?.let {
                                HubChickletCard(
                                    title = "Top Tags",
                                    subtitle = "Filter by date",
                                    icon = LitIcons.Hash,
                                    tone = ChickletPalettes.topTags(dark),
                                    onClick = it,
                                    compact = isCompact,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            onOpenAuthorsHub?.let {
                                HubChickletCard(
                                    title = "Authors",
                                    subtitle = "Top, new & search",
                                    icon = Icons.Filled.Edit,
                                    tone = ChickletPalettes.authors(dark),
                                    onClick = it,
                                    compact = isCompact,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // Compact New Stories shortcut near the hub deck (no fabricated counts)
            if (onOpenNewStories != null) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(bottom = density.sectionGap),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 7.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    TagChip(
                        label = "New Stories",
                        variant = TagChipVariant.Navigation,
                        palette = palette,
                        onClick = onOpenNewStories,
                        a11yLabel = "Open New Stories",
                    )
                }
            }

            if (browseError != null || browseChallengeUrl != null) {
                LiveStatusBanner(
                    error = browseError,
                    challengeUrl = browseChallengeUrl,
                    palette = palette,
                    onRetry = onRetryBrowse,
                    onVerifyInApp = onVerifyBrowse,
                    modifier = Modifier.padding(bottom = density.sectionGap),
                )
            }

            // Neutral outlined Popular tags chicklets (ranking never implies selection)
            if (popularTags.isNotEmpty() && onOpenPopularTag != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionHeading("Popular tags", palette)
                    if (onOpenTagsHub != null) {
                        Text(
                            "See all ›",
                            color = palette.act,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(onClick = onOpenTagsHub)
                                .padding(horizontal = 4.dp, vertical = 14.dp)
                                .semantics { contentDescription = "See all tags" },
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 7.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = density.sectionGap),
                ) {
                    popularTags.take(if (isCompact) 10 else 8).forEach { tag ->
                        TagChicklet(
                            label = tag.tag,
                            tone = ChickletPalettes.normalTag(dark),
                            leadingHash = true,
                            bordered = true,
                            a11yLabel = "Search stories tagged ${tag.tag}",
                            onClick = { onOpenPopularTag(tag.tag) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionHeading("Categories", palette)
                Text(
                    "A–Z",
                    color = palette.mut,
                    style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (browseLoading && categories.isEmpty()) {
            item {
                Text(
                    "Loading categories…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else if (categories.isEmpty() && browseError == null && browseChallengeUrl == null) {
            item {
                EmptyStateIllustration(
                    icon = LitIcons.BookOpen,
                    title = "No categories loaded",
                    body = "Connect and retry, or open Library for offline downloads.",
                    palette = palette,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    ctaLabel = onRetryBrowse?.let { "Retry" },
                    onCta = onRetryBrowse,
                )
            }
        }

        grouped.forEach { group ->
            item(key = "alpha-${group.label}") {
                FieldLabel(
                    text = group.label,
                    palette = palette,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
            }
            items(group.items, key = { it.id }) { category ->
                CatalogueCategoryRow(category, palette, onOpenCategory)
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/** NX-11: Categories surface hosted inside the Reading Desk Browse home (no duplicate search/hub chrome). */
@Composable
internal fun BrowseCategoriesSurface(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    val categories = state.liveCategories
    val grouped = remember(categories) { groupCategoriesByAlpha(categories) }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionHeading("Categories", palette)
                Text(
                    "A–Z",
                    color = palette.mut,
                    style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                    fontWeight = FontWeight.Bold,
                )
            }
            if (state.liveCategoriesError != null || state.liveBrowseChallengeUrl != null) {
                LiveStatusBanner(
                    error = state.liveCategoriesError,
                    challengeUrl = state.liveBrowseChallengeUrl,
                    palette = palette,
                    onRetry = { scope.launch { state.loadLiveBrowse() } },
                    onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.loadLiveBrowse() } },
                    modifier = Modifier.padding(bottom = density.sectionGap),
                )
            }
        }
        if (state.liveCategoriesLoading && categories.isEmpty()) {
            item {
                Text(
                    "Loading categories…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else if (categories.isEmpty() && state.liveCategoriesError == null && state.liveBrowseChallengeUrl == null) {
            item {
                EmptyStateIllustration(
                    icon = LitIcons.BookOpen,
                    title = "No categories loaded",
                    body = "Connect and retry, or open Library for offline downloads.",
                    palette = palette,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    ctaLabel = "Retry",
                    onCta = { scope.launch { state.loadLiveBrowse() } },
                )
            }
        }
        grouped.forEach { group ->
            item(key = "alpha-${group.label}") {
                FieldLabel(
                    text = group.label,
                    palette = palette,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
            }
            items(group.items, key = { it.id }) { category ->
                CatalogueCategoryRow(category, palette) { selected ->
                    state.launchUiLoad { state.openLiveCategoryFeed(selected) }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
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
    onSpinStory: (() -> Unit)? = null,
    spinnerBusy: Boolean = false,
    mixedLanguageCaveat: Boolean = false,
    savedIds: Set<String> = emptySet(),
    palette: Palette,
    listState: LazyListState = rememberLazyListState(),
    storyInfoState: AppState? = null,
) {
    val density = LocalDensityTokens.current
    val orders = LiveFeedOrder.entries
    val periods = LivePeriod.entries
    // NX-12: one identity per category/order/period feed; paging appends keep it.
    val feedInfoKey = remember(category.id, order, period) {
        StoryDisclosureState.listKey(
            "Browse",
            "category-feed",
            query = "${category.id}|${order.name}|${period.name}",
        )
    }
    val feedIds = items.map { it.workId }
    LaunchedEffect(feedInfoKey, feedIds) {
        storyInfoState?.syncStoryInfo(feedInfoKey, feedIds)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text(
                category.name,
                color = palette.ink,
                style = AppType.screenTitle,
                modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
            )
            if (category.id == 0 && mixedLanguageCaveat) {
                Text(
                    "Site-wide rankings may include stories in other languages.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            // Underline mode tabs (WHAT)
            EditorialTabRow(
                labels = orders.map { it.liveLabel() },
                selectedIndex = orders.indexOf(order).coerceAtLeast(0),
                palette = palette,
                onSelect = { idx -> onOrderChange(orders[idx]) },
                modifier = Modifier.padding(bottom = 10.dp),
            )
            // Segmented period bar (WHEN)
            if (order.isRanked) {
                SegmentedPeriodBar(
                    labels = periods.map { it.shortLabel() },
                    selectedIndex = periods.indexOf(period).coerceAtLeast(0),
                    palette = palette,
                    onSelect = { idx -> onPeriodChange(periods[idx]) },
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            if (category.id > 0 && onSpinStory != null) {
                OutlinedButton(
                    onClick = onSpinStory,
                    enabled = !spinnerBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Open a random story in this category" },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        if (spinnerBusy) "Spinning…" else "Story Spinner",
                        color = if (spinnerBusy) palette.mut else palette.act,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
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
            item {
                Text(
                    "Loading stories…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(vertical = 20.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else if (items.isEmpty() && error == null && challengeUrl == null) {
            item {
                Column(
                    modifier = Modifier
                        .padding(vertical = 20.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        if (order.isRanked && period == LivePeriod.Today) {
                            "No stories ranked yet for Today."
                        } else {
                            "No stories found in this feed."
                        },
                        color = palette.mut,
                        style = AppType.supporting,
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
        itemsIndexed(items, key = { _, sub -> sub.workId }) { idx, sub ->
            if (order.isRanked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        String.format(Locale.US, "%02d", idx + 1),
                        color = if (idx == 0) palette.acc else palette.mut,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.width(28.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        LiveSubmissionRow(
                            submission = sub,
                            palette = palette,
                            extraMetric = sub.metricLabel(order),
                            isSaved = sub.workId in savedIds,
                            onOpen = { onOpenSubmission(sub) },
                            expanded = storyInfoState?.storyInfoOpen(feedInfoKey, sub.workId) == true,
                            withInfo = storyInfoState != null,
                            primaryLabel = storyInfoState?.storyPrimaryLabel(sub.workId) ?: "Read",
                            onToggleInfo = storyInfoState?.let { st ->
                                { st.toggleStoryInfo(feedInfoKey, sub.workId) }
                            },
                        )
                    }
                }
            } else {
                LiveSubmissionRow(
                    submission = sub,
                    palette = palette,
                    extraMetric = sub.metricLabel(order),
                    isSaved = sub.workId in savedIds,
                    onOpen = { onOpenSubmission(sub) },
                    expanded = storyInfoState?.storyInfoOpen(feedInfoKey, sub.workId) == true,
                    withInfo = storyInfoState != null,
                    primaryLabel = storyInfoState?.storyPrimaryLabel(sub.workId) ?: "Read",
                    onToggleInfo = storyInfoState?.let { st ->
                        { st.toggleStoryInfo(feedInfoKey, sub.workId) }
                    },
                )
            }
        }
        if (hasMore) {
            item {
                OutlinedButton(
                    onClick = onMore,
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = palette.act)
                    Text(
                        if (loading) "Loading…" else "More stories",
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
}

private fun LiveFeedOrder.liveLabel(): String = when (this) {
    LiveFeedOrder.TopRated -> "Top Rated"
    LiveFeedOrder.MostRead -> "Most Read"
    LiveFeedOrder.MostFavorited -> "Favorited"
    LiveFeedOrder.New -> "New"
    LiveFeedOrder.Random -> "Random"
}

internal fun LivePeriod.shortLabel(): String = when (this) {
    LivePeriod.Today -> "Today"
    LivePeriod.Week -> "Week"
    LivePeriod.Month -> "Month"
    LivePeriod.Year -> "Year"
    LivePeriod.All -> "All"
}

private fun LiveFeedOrder.sortCaption(): String = when (this) {
    LiveFeedOrder.TopRated -> "rating"
    LiveFeedOrder.MostRead -> "views"
    LiveFeedOrder.MostFavorited -> "favorites"
    else -> "order"
}

private fun LiveSubmission.metricLabel(order: LiveFeedOrder): String? = when (order) {
    LiveFeedOrder.TopRated -> when {
        rateAll > 0.0 && rateCount > 0 -> String.format(Locale.US, "%.1f (%d)", rateAll, rateCount)
        rateAll > 0.0 -> String.format(Locale.US, "%.1f ★", rateAll)
        else -> null
    }
    LiveFeedOrder.MostRead -> if (viewCount > 0) "$viewCount views" else null
    LiveFeedOrder.MostFavorited -> if (favoriteCount > 0) "$favoriteCount favs" else null
    else -> null
}

@Composable
private fun CatalogueCategoryRow(category: LiveCategory, palette: Palette, onOpen: (LiveCategory) -> Unit) {
    val density = LocalDensityTokens.current
    val dark = LocalIsDarkTheme.current
    val spineColor = ChickletPalettes.spineColorForKey(category.name, dark)
    val hasCount = category.submissionCount > 0
    val countLabel = if (hasCount) formatCompactCount(category.submissionCount) else ""
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = density.minTouchTarget)
                .clickable { onOpen(category) }
                .semantics(mergeDescendants = true) {
                    contentDescription = if (hasCount) {
                        "Open ${category.name} category, $countLabel stories"
                    } else {
                        "Open ${category.name} category"
                    }
                }
                .padding(vertical = density.rowVerticalPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .height(22.dp)
                        .background(spineColor, RoundedCornerShape(3.dp)),
                )
                Text(
                    category.name,
                    color = palette.ink,
                    style = AppType.storyTitle.copy(fontSize = 16.sp, lineHeight = 21.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            if (hasCount) {
                Text(
                    countLabel,
                    color = palette.mut,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act, modifier = Modifier.size(18.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
internal fun ShortcutChip(label: String, palette: Palette, onClick: () -> Unit) {
    FlowChip(label = label, selected = false, palette = palette, onClick = onClick, a11yLabel = "Open $label")
}
