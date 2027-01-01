package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.ReadingEstimate
import com.litapp.data.ReadingStatus
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import com.litapp.data.readingStatusDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Route 20. A Library-level screen: the host supplies the wordmark bar and the
 * bottom navigation, so this composable starts at the page title.
 */
@Composable
fun HistoryScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    var confirming by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var clearError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    val timeFormat = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val today = LocalDate.now(zone)
    val yesterday = today.minusDays(1)
    val totalHistoryCount = state.history.size
    val visibleHistory = remember(state.history) { state.history.filterNot(Work::isDeferredMedia) }
    val matches = remember(visibleHistory, query) { filterHistory(visibleHistory, query) }
    val viewState = historyViewState(totalHistoryCount, visibleHistory.size, matches.size)
    val sections = listOf(
        "Today" to matches.filter { dayOf(it, zone) == today },
        "Yesterday" to matches.filter { dayOf(it, zone) == yesterday },
        "Earlier" to matches.filter {
            val day = dayOf(it, zone)
            day != today && day != yesterday
        },
    )
    val openClearDialog = {
        clearError = null
        confirming = true
    }

    val density = LocalDensityTokens.current
    Column(modifier = modifier.fillMaxSize().padding(horizontal = density.gutter)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Reading history",
                color = palette.ink,
                style = AppType.screenTitle,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() },
            )
            SourceBadge("On this device", SourceKind.Local, palette)
        }

        if (viewState == HistoryViewState.NoMatches || viewState == HistoryViewState.Results) {
            SearchField(
                query = query,
                onQueryChange = { query = it },
                palette = palette,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
            )
        }

        when (viewState) {
            HistoryViewState.NoHistory -> EmptyHistory(
                palette = palette,
                onBrowse = { state.tab = Route.Browse },
                modifier = Modifier.weight(1f),
            )
            HistoryViewState.DeferredOnly -> Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                EmptySupportedHistory(
                    palette = palette,
                    onBrowse = { state.tab = Route.Browse },
                    modifier = Modifier.weight(1f),
                )
                HistorySettingsRow(palette = palette, onClick = openClearDialog)
                Hairline(palette)
            }
            HistoryViewState.NoMatches, HistoryViewState.Results -> {
                val historyInfoKey = StoryDisclosureState.listKey("History", "local", query = query)
                LaunchedEffect(historyInfoKey, matches.map { it.id }) {
                    state.syncStoryInfo(historyInfoKey, matches.map { it.id })
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    if (viewState == HistoryViewState.NoMatches) {
                        item(key = "no-matches") {
                            EmptyStateIllustration(
                                icon = Icons.Filled.Search,
                                title = "No matching history",
                                body = "No stories in your history match this search. Try another search or clear it.",
                                palette = palette,
                                ctaLabel = "Clear search",
                                onCta = { query = "" },
                            )
                        }
                    }
                    if (viewState == HistoryViewState.Results) {
                        sections.forEach { (label, works) ->
                            if (works.isNotEmpty()) {
                                item(key = "heading-$label") {
                                    SectionHeading(
                                        label,
                                        palette,
                                        Modifier.padding(top = 20.dp, bottom = 6.dp),
                                    )
                                }
                                items(works, key = { it.id }) { work ->
                                    Column {
                                        val status = state.readingStatusFor(work.id)
                                        val estimate = state.readingEstimateFor(work.id, work.wordCount)
                                        val partialIncomplete = state.isPartialWork(work.id)
                                        HistoryRow(
                                            work = work,
                                            detail = detailFor(work, zone, timeFormat, status, estimate, partialIncomplete),
                                            palette = palette,
                                            onOpen = { state.openDetails(work) },
                                            synopsis = state.synopsisForWork(work),
                                            primaryLabel = state.storyPrimaryLabel(work.id),
                                            expanded = state.storyInfoOpen(historyInfoKey, work.id),
                                            onToggleInfo = { state.toggleStoryInfo(historyInfoKey, work.id) },
                                            tags = state.tagsForWork(work),
                                        )
                                        Hairline(palette)
                                    }
                                }
                            }
                        }
                    }
                    item(key = "history-settings") {
                        Column {
                            HistorySettingsRow(palette = palette, onClick = openClearDialog)
                            Hairline(palette)
                        }
                    }
                }
            }
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { if (!clearing) confirming = false },
            title = {
                Text(
                    "Clear reading history?",
                    color = palette.ink,
                    style = AppType.storyTitle,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This removes your reading history only. Saved works, bookmarks and reading positions stay on this device.",
                        color = palette.mut,
                        style = AppType.body,
                    )
                    clearError?.let { message ->
                        Text(
                            message,
                            color = palette.acc,
                            style = AppType.supporting,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!clearing) {
                            clearing = true
                            clearError = null
                            scope.launch {
                                try {
                                    state.clearHistory()
                                    confirming = false
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    clearError = "Couldn't clear reading history. Try again."
                                } finally {
                                    clearing = false
                                }
                            }
                        }
                    },
                    enabled = !clearing,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        if (clearing) "Clearing…" else "Clear history",
                        color = if (clearing) palette.mut else palette.acc,
                        fontSize = 14.sp,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirming = false },
                    enabled = !clearing,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel", color = palette.act, fontSize = 14.sp)
                }
            },
            containerColor = palette.panel,
            titleContentColor = palette.ink,
            textContentColor = palette.mut,
        )
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    palette: Palette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(palette.panel, RoundedCornerShape(12.dp))
            .border(1.dp, palette.rule, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = palette.mut)
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(color = palette.ink, fontSize = 15.sp),
            cursorBrush = SolidColor(palette.act),
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp)
                .semantics { contentDescription = "Search history" },
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) {
                        Text("Search history", color = palette.mut, fontSize = 15.sp)
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun HistoryRow(
    work: Work,
    detail: String,
    palette: Palette,
    onOpen: () -> Unit,
    synopsis: String? = null,
    primaryLabel: String = "Read",
    expanded: Boolean = false,
    onToggleInfo: (() -> Unit)? = null,
    tags: List<String> = emptyList(),
) {
    val density = LocalDensityTokens.current
    val showJacket = StoryRowDensityPolicy.usesJacket(density.density)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(
                        min = if (showJacket) density.jacketHeight + density.rowVerticalPad * 2 else 48.dp,
                    )
                    .clickable(role = Role.Button, onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${work.title}. $detail. Open."
                    }
                    .padding(
                        vertical = if (showJacket) density.rowVerticalPad else density.rowVerticalPad * 0.75f,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showJacket) {
                    Jacket(
                        coverKey = work.coverKey,
                        title = work.title,
                        category = work.category,
                        surface = palette.bg,
                        modifier = Modifier.width(density.jacketWidth).height(density.jacketHeight),
                        cornerRadius = 3.dp,
                    )
                } else if (StoryRowDensityPolicy.usesSpine(density.density)) {
                    Box(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .width(3.dp)
                            .heightIn(min = 30.dp)
                            .background(palette.act, RoundedCornerShape(2.dp)),
                    )
                }
                Column(
                    modifier = Modifier
                        .padding(start = if (showJacket) 12.dp else 0.dp)
                        .weight(1f),
                ) {
                    Text(
                        work.title,
                        color = palette.ink,
                        style = AppType.storyTitle.copy(fontSize = 18.sp, lineHeight = 23.sp),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        detail,
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                    )
                }
            }
            if (onToggleInfo != null) {
                StoryInfoButton(expanded = expanded, title = work.title, onClick = onToggleInfo, palette = palette)
            } else {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
            }
        }
        if (expanded && onToggleInfo != null) {
            StoryInfoPanel(
                category = work.category,
                duration = StoryDurationPolicy.label(work.wordCount.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 0),
                synopsis = synopsis.orEmpty(),
                primaryLabel = primaryLabel,
                onPrimary = onOpen,
                onCollapse = onToggleInfo,
                palette = palette,
                tags = tags,
            )
        }
    }
}

@Composable
private fun HistorySettingsRow(palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Clear reading history"
            }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Clear reading history", color = palette.ink, style = AppType.control)
            Text("Remove local history only", color = palette.mut, style = AppType.supporting)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
    }
}

@Composable
private fun EmptyHistory(
    palette: Palette,
    onBrowse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        EmptyStateIllustration(
            icon = LitIcons.Clock,
            title = "No reading history yet",
            body = "Stories you open will appear here, newest first. History stays on this device.",
            palette = palette,
            ctaLabel = "Browse stories",
            onCta = onBrowse,
        )
    }
}

@Composable
private fun EmptySupportedHistory(
    palette: Palette,
    onBrowse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        EmptyStateIllustration(
            icon = LitIcons.Clock,
            title = "No supported history yet",
            body = "History entries for audio and poetry aren't supported in LitApp. Text stories you open appear here.",
            palette = palette,
            ctaLabel = "Browse stories",
            onCta = onBrowse,
        )
    }
}

internal enum class HistoryViewState { NoHistory, DeferredOnly, NoMatches, Results }

internal fun historyViewState(
    totalHistoryCount: Int,
    visibleHistoryCount: Int,
    matchCount: Int,
): HistoryViewState = when {
    totalHistoryCount <= 0 -> HistoryViewState.NoHistory
    visibleHistoryCount <= 0 -> HistoryViewState.DeferredOnly
    matchCount <= 0 -> HistoryViewState.NoMatches
    else -> HistoryViewState.Results
}


/** An empty query shows everything; title and author match case-insensitively. */
private fun filterHistory(works: List<Work>, query: String): List<Work> {
    val term = query.trim()
    if (term.isEmpty()) return works
    return works.filter {
        it.title.contains(term, ignoreCase = true) || it.author.contains(term, ignoreCase = true)
    }
}

private fun dayOf(work: Work, zone: ZoneId): LocalDate? =
    work.lastAccess?.let { Instant.ofEpochSecond(it).atZone(zone).toLocalDate() }

private fun detailFor(
    work: Work,
    zone: ZoneId,
    formatter: DateTimeFormatter,
    status: ReadingStatus = ReadingStatus.Unread,
    estimate: ReadingEstimate? = null,
    partialIncomplete: Boolean = false,
): String {
    val parts = mutableListOf<String>()
    work.lastAccess?.let { access ->
        parts += Instant.ofEpochSecond(access).atZone(zone).toLocalTime().format(formatter)
    }
    work.chapterIndex?.let { parts += "Chapter ${it + 1}" }
    parts += readingStatusDetail(status, estimate, partialIncomplete)
    return parts.joinToString(" · ")
}
