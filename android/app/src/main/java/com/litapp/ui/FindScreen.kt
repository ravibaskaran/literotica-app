package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.findCoverageMessage
import com.litapp.core.findCoverageMode
import com.litapp.core.findHighlightNeedle
import com.litapp.data.SearchHit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// shortcut: mirrors the 50-hit cap in Repo.searchLocal, raise both together if the core limit changes.
private const val FIND_CAP = 50

/** Failure copy is only valid for the unchanged query whose local search failed. */
internal fun findFailureVisible(query: String, searchedQuery: String, searchFailed: Boolean): Boolean =
    query.isNotBlank() && query == searchedQuery && searchFailed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FindScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val query = state.findQuery
    // The query that has actually produced findHits, so a half-typed word never
    // flashes the no-results state during the debounce.
    val searched = state.findSearchedQuery
    val reader = state.reader?.takeIf {
        it.work.id == state.findWork?.id && it.manifest.revisionId == state.findRevisionId
    }
    val coverageLabel = reader?.manifest?.let { manifest ->
        val partialIncomplete = manifest.partial &&
            (manifest.pagesTotal <= 0 || manifest.pagesDone < manifest.pagesTotal)
        val mode = findCoverageMode(
            loadedPages = manifest.pagesDone,
            totalPages = manifest.pagesTotal,
            offlineComplete = !partialIncomplete &&
                manifest.pagesTotal > 0 &&
                manifest.pagesDone >= manifest.pagesTotal &&
                state.findWork?.id?.let { it in state.downloadedIds } == true,
        )
        findCoverageMessage(mode, manifest.pagesDone, manifest.pagesTotal)
    }
    val listState = key(state.findWork?.id, state.findRevisionId) {
        rememberLazyListState(
            initialFirstVisibleItemIndex = state.findListIndex,
            initialFirstVisibleItemScrollOffset = state.findListOffset,
        )
    }
    val chapterTitles: Map<Long, String> = remember(reader?.manifest, state.findHits) {
        val manifest = reader?.manifest
        if (manifest == null) {
            emptyMap()
        } else {
            state.findHits.associate { hit ->
                val chapter = manifest.chapters.firstOrNull { c ->
                    hit.ordinal >= c.firstOrdinal && hit.ordinal < c.firstOrdinal + c.blockCount
                }
                hit.ordinal to (chapter?.title ?: "Paragraph ${hit.ordinal + 1}")
            }
        }
    }
    val passages: Map<Long, String> = remember(reader?.blocks, state.findHits) {
        val blocks = reader?.blocks
        if (blocks == null) {
            emptyMap()
        } else {
            val wanted = state.findHits.map { it.ordinal }.toSet()
            blocks.asSequence()
                .filter { it.ordinal in wanted }
                .associate { it.ordinal to it.text }
        }
    }

    LaunchedEffect(query, state.findWork?.id, state.findRevisionId, state.findCoverageKey) {
        // Reentry for the same work revision and loaded coverage keeps its committed
        // query, matches, selected match and list position instead of searching again.
        if (state.findSearchedQuery == query && state.findStateCoverageKey == state.findCoverageKey) {
            return@LaunchedEffect
        }
        delay(250)
        state.searchInWork(query)
    }

    LaunchedEffect(listState, state.findWork?.id, state.findRevisionId) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) -> state.saveFindListPosition(index, offset) }
    }

    LaunchedEffect(listState, state.findSearchedQuery) {
        if (state.findListIndex == 0 && state.findListOffset == 0) listState.scrollToItem(0)
    }

    fun openHit(index: Int) {
        val hit = state.findHits.getOrNull(index) ?: return
        scope.launch { state.openSearchHit(hit) }
    }

    fun openRelative(previous: Boolean) {
        val index = if (previous) state.previousFindMatchIndex() else state.nextFindMatchIndex()
        if (index >= 0) openHit(index)
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = LocalDensityTokens.current.gutter)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Find in story",
                color = palette.ink,
                style = AppType.screenTitle,
            )
            if (state.canReturnReaderJump) {
                TextButton(
                    onClick = { scope.launch { state.returnReaderJump() } },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Return", color = palette.act, fontSize = 15.sp) }
            }
        }

        StorySearchField(
            query = query,
            onQueryChange = state::updateFindQuery,
            palette = palette,
        )

        if (coverageLabel != null) {
            Text(
                coverageLabel,
                color = palette.mut,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        when {
            query.isBlank() -> Text(
                "Search a downloaded revision without network access. " +
                    "Return restores the original anchor.",
                color = palette.mut,
                style = AppType.body,
                modifier = Modifier.padding(top = 24.dp),
            )

            searched != query -> Unit

            findFailureVisible(query, searched, state.findSearchFailed) -> Column(modifier = Modifier.padding(top = 24.dp)) {
                Text(
                    "Couldn't search this story. Try again when the stored copy is readable.",
                    color = palette.acc,
                    style = AppType.body,
                )
                // Retries the unchanged query that failed; AppState allows this
                // because a failed query is not a settled empty result.
                TextButton(
                    onClick = { scope.launch { state.searchInWork(query) } },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Retry", color = palette.act, fontSize = 15.sp)
                }
            }

            state.findHits.isEmpty() -> Text(
                "No matches for \"$query\". Try a different word or a shorter phrase.",
                color = palette.mut,
                style = AppType.body,
                modifier = Modifier.padding(top = 24.dp),
            )

            else -> {
                val hits = state.findHits
                Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
                    SectionHeading(
                        if (hits.size == 1) "1 match" else "${hits.size} matches",
                        palette,
                    )
                    if (state.findSelectedIndex in hits.indices) {
                        Text(
                            "Selected: match ${state.findSelectedIndex + 1} of ${hits.size}",
                            color = palette.mut,
                            style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                            modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        TextButton(
                            onClick = { openRelative(previous = true) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Previous", color = palette.act, fontSize = 15.sp)
                        }
                        TextButton(
                            onClick = { openRelative(previous = false) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Next match", color = palette.act, fontSize = 15.sp)
                        }
                    }
                }
                if (hits.size >= FIND_CAP) {
                    Text(
                        "Showing the first $FIND_CAP matches. There may be more.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                    itemsIndexed(hits, key = { _, hit -> hit.ordinal }) { index, hit ->
                        HitItem(
                            hit = hit,
                            query = searched,
                            chapter = chapterTitles[hit.ordinal],
                            passage = passages[hit.ordinal] ?: hit.snippet,
                            isSelected = index == state.findSelectedIndex,
                            palette = palette,
                            onOpen = { openHit(index) },
                        )
                        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
                    }
                    item {
                        NextMatchButton(
                            palette = palette,
                            onClick = { openRelative(previous = false) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    palette: Palette,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panel, shape)
            .border(1.dp, palette.rule, shape)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = palette.mut,
            modifier = Modifier.size(22.dp),
        )
        Box(
            modifier = Modifier.weight(1f).padding(start = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text("Search this story", color = palette.mut, fontSize = 16.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = palette.ink, fontSize = 16.sp),
                cursorBrush = SolidColor(palette.act),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Search this story" },
            )
        }
    }
}

@Composable
private fun HitItem(
    hit: SearchHit,
    query: String,
    chapter: String?,
    passage: String,
    isSelected: Boolean,
    palette: Palette,
    onOpen: () -> Unit,
) {
    val spoken = if (chapter == null) hit.snippet else "$chapter. ${hit.snippet}"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) palette.panel else Color.Transparent)
            .clickable(role = Role.Button, onClickLabel = "Open match", onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
                selected = isSelected
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    chapter ?: "Paragraph ${hit.ordinal + 1}",
                    color = palette.ink,
                    style = AppType.control,
                )
                Text(
                    hit.snippet,
                    color = palette.mut,
                    style = AppType.supporting,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.act,
                modifier = Modifier.size(22.dp),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panel),
        ) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(palette.acc))
            Text(
                text = emphasised(passage, query, palette),
                color = palette.ink,
                fontSize = 17.sp,
                lineHeight = 26.sp,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun NextMatchButton(palette: Palette, onClick: () -> Unit) {
    AppButton(
        label = "Next match",
        onClick = onClick,
        palette = palette,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp),
        style = AppButtonStyle.Primary,
        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
    )
}

/** Marks every case-insensitive occurrence of the query with weight and the soft role. */
private fun emphasised(text: String, query: String, palette: Palette): AnnotatedString {
    val needle = findHighlightNeedle(query)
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
