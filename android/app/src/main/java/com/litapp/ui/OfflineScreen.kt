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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.GlobalHit
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// shortcut: mirrors the 50-hit cap in Repo.searchAll, raise both together if the core limit changes.
private const val OFFLINE_CAP = 50

/**
 * Route 22, Offline library. The host supplies the wordmark bar and the bottom
 * navigation, so this composable starts at the page title.
 *
 * Uses only on-device material, regardless of connectivity.
 */
@Composable
fun OfflineScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val query = state.globalQuery
    // The query that has actually produced globalHits, so a half-typed word
    // never flashes the no-results line during the debounce.
    var searched by remember { mutableStateOf(state.globalQuery) }
    val works = remember(state.offline) { state.offline.filterNot(Work::isDeferredMedia) }
    val visibleIds = remember(state.works) {
        state.works.filterNot(Work::isDeferredMedia).mapTo(mutableSetOf()) { it.id }
    }
    val visibleHits = remember(state.globalHits, visibleIds) {
        state.globalHits.filter { it.workId in visibleIds }
    }
    val hitsInfoKey = StoryDisclosureState.listKey("Offline", "hits", query = query)

    LaunchedEffect(query) {
        if (query.isBlank()) {
            state.searchEverywhere("")
            searched = ""
            return@LaunchedEffect
        }
        delay(250)
        state.searchEverywhere(query)
        searched = state.globalQuery
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = LocalDensityTokens.current.gutter)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Offline library",
                color = palette.ink,
                style = AppType.screenTitle,
                modifier = Modifier.weight(1f, fill = false),
            )
            SourceBadge("On this device", SourceKind.Local, palette)
        }

        OfflineSearchField(
            query = query,
            onQueryChange = { state.globalQuery = it },
            onClear = { state.globalQuery = "" },
            palette = palette,
            modifier = Modifier.padding(top = 16.dp),
        )

        when {
            query.isBlank() -> OfflineWorks(
                works = works,
                empty = if (state.offline.isEmpty()) {
                    "No story work is stored on this device yet."
                } else {
                    "No matching stories are stored on this device."
                },
                palette = palette,
                onOpen = { state.openDetails(it) },
                state = state,
                infoKey = StoryDisclosureState.listKey("Offline", "works"),
                modifier = Modifier.weight(1f),
            )

            // The debounce window or an in-flight search: announce progress rather than an empty result.
            state.offlineSearchLoading || searched != query -> Text(
                "Searching stored text…",
                color = palette.mut,
                style = AppType.body,
                modifier = Modifier
                    .padding(top = 24.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )

            state.offlineSearchError != null -> Column(modifier = Modifier.padding(top = 16.dp)) {
                Text(
                    state.offlineSearchError ?: "",
                    color = palette.acc,
                    style = AppType.body,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                TextButton(
                    onClick = { scope.launch { state.searchEverywhere(query) } },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Retry", color = palette.act, fontWeight = FontWeight.Bold)
                }
            }

            visibleHits.isEmpty() -> Text(
                "No matches for \"$query\" in stored text.",
                color = palette.mut,
                style = AppType.body,
                modifier = Modifier.padding(top = 24.dp),
            )

            else -> OfflineHits(
                hits = visibleHits,
                query = query,
                state = state,
                infoKey = hitsInfoKey,
                palette = palette,
                onOpen = { hit -> scope.launch { state.openGlobalHit(hit) } },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun OfflineSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    palette: Palette,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(palette.panel, shape)
            .border(1.dp, palette.rule, shape)
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = palette.mut,
            modifier = Modifier.size(22.dp),
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(color = palette.ink, fontSize = 16.sp),
            cursorBrush = SolidColor(palette.act),
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
                .semantics { contentDescription = "Search downloaded works" },
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) {
                        Text("Search downloaded works", color = palette.mut, fontSize = 16.sp)
                    }
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            IconButton(onClick = onClear, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = palette.mut)
            }
        }
    }
}

@Composable
private fun OfflineWorks(
    works: List<Work>,
    empty: String,
    palette: Palette,
    onOpen: (Work) -> Unit,
    state: AppState,
    infoKey: String,
    modifier: Modifier = Modifier,
) {
    if (works.isEmpty()) {
        Text(empty, color = palette.mut, style = AppType.body, modifier = Modifier.padding(top = 24.dp))
        return
    }
    LaunchedEffect(infoKey, works.map { it.id }) {
        state.syncStoryInfo(infoKey, works.map { it.id })
    }
    LazyColumn(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        items(works, key = { it.id }) { work ->
            Column {
                OfflineRow(
                    work = work,
                    palette = palette,
                    onOpen = { onOpen(work) },
                    synopsis = state.synopsisForWork(work),
                    primaryLabel = state.storyPrimaryLabel(work.id),
                    expanded = state.storyInfoOpen(infoKey, work.id),
                    onToggleInfo = { state.toggleStoryInfo(infoKey, work.id) },
                )
                Hairline(palette)
            }
        }
    }
}

@Composable
private fun OfflineRow(
    work: Work,
    palette: Palette,
    onOpen: () -> Unit,
    synopsis: String? = null,
    primaryLabel: String = "Read",
    expanded: Boolean = false,
    onToggleInfo: (() -> Unit)? = null,
) {
    val density = LocalDensityTokens.current
    val showJacket = StoryRowDensityPolicy.usesJacket(density.density)
    val duration = StoryDurationPolicy.label(work.wordCount.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 0)
    val meta = StorySelectorPolicy.metaText(author = work.author, duration = duration, extraMetric = null)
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
                    .clickable(role = Role.Button, onClickLabel = "Open work", onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${work.title}. ${work.author}. Open."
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
                    if (meta.isNotEmpty()) {
                        Text(meta, color = palette.mut, style = AppType.supporting)
                    }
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
                duration = duration,
                synopsis = synopsis.orEmpty(),
                primaryLabel = primaryLabel,
                onPrimary = onOpen,
                onCollapse = onToggleInfo,
                palette = palette,
            )
        }
    }
}

@Composable
private fun OfflineHits(
    hits: List<GlobalHit>,
    query: String,
    state: AppState,
    infoKey: String,
    palette: Palette,
    onOpen: (GlobalHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    // NX-07/NX-12: each stored-text hit is an instance of its story; keys include the hit ordinal.
    val hitKeys = hits.map { "${it.workId}:${it.ordinal}" }
    LaunchedEffect(infoKey, hitKeys) {
        state.syncStoryInfo(infoKey, hitKeys)
    }
    LazyColumn(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        if (hits.size >= OFFLINE_CAP) {
            item {
                Text(
                    "Showing the first $OFFLINE_CAP matches. There may be more.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
        items(hits, key = { "${it.workId}:${it.ordinal}" }) { hit ->
            val hitKey = "${hit.workId}:${hit.ordinal}"
            Column {
                OfflineHitRow(
                    hit = hit,
                    query = query,
                    state = state,
                    palette = palette,
                    expanded = state.storyInfoOpen(infoKey, hitKey),
                    onToggleInfo = { state.toggleStoryInfo(infoKey, hitKey) },
                    onOpen = { onOpen(hit) },
                )
                Hairline(palette)
            }
        }
    }
}

@Composable
private fun OfflineHitRow(
    hit: GlobalHit,
    query: String,
    state: AppState,
    palette: Palette,
    expanded: Boolean,
    onToggleInfo: () -> Unit,
    onOpen: () -> Unit,
) {
    val work = state.offline.firstOrNull { it.id == hit.workId }
        ?: state.works.firstOrNull { it.id == hit.workId }
    val duration = work?.wordCount
        ?.takeIf { it in 1..Int.MAX_VALUE.toLong() }
        ?.toInt()
        ?.let(StoryDurationPolicy::label)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .clickable(role = Role.Button, onClickLabel = "Open match", onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${hit.workTitle}. ${hit.snippet}. Open."
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(hit.workTitle, color = palette.ink, style = AppType.storyTitle)
                    Text(
                        text = marked(hit.snippet, query, palette),
                        color = palette.mut,
                        style = AppType.supporting,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            StoryInfoButton(
                expanded = expanded,
                title = hit.workTitle,
                onClick = onToggleInfo,
                palette = palette,
            )
        }
        if (expanded) {
            StoryInfoPanel(
                category = work?.category.orEmpty(),
                duration = duration,
                synopsis = work?.let { state.synopsisForWork(it) }.orEmpty(),
                // Opening a stored-text hit jumps to the hit passage, not the saved reading position.
                primaryLabel = "Read",
                onPrimary = onOpen,
                onCollapse = onToggleInfo,
                palette = palette,
            )
        }
    }
}

/** Marks every case-insensitive occurrence of the query with weight and the soft role. */
private fun marked(text: String, query: String, palette: Palette): AnnotatedString {
    val needle = query.trim()
    if (needle.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        var start = 0
        while (true) {
            val index = text.indexOf(needle, start, ignoreCase = true)
            if (index < 0) {
                append(text.substring(start))
                break
            }
            append(text.substring(start, index))
            withStyle(
                SpanStyle(
                    background = palette.soft,
                    color = palette.ink,
                    fontWeight = FontWeight.SemiBold,
                ),
            ) {
                append(text.substring(index, index + needle.length))
            }
            start = index + needle.length
        }
    }
}
