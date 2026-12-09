package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.GlobalHit
import com.litapp.data.Work
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The baseline's four chips, mapped to the work's stored content type. */
private enum class OfflineFilter(val label: String, val contentType: String?) {
    All("All", null),
    Stories("Stories", "story"),
    Poetry("Poetry", "poetry"),
    Audio("Audio", "audio"),
}

// shortcut: mirrors the 50-hit cap in Repo.searchAll, raise both together if the core limit changes.
private const val OFFLINE_CAP = 50

/**
 * Route 22, Offline library. The host supplies the wordmark bar and the bottom
 * navigation, so this composable starts at the page title.
 *
 * The app has no network permission, so it cannot observe connectivity. The
 * baseline's "You're offline" line is replaced with what this build can know.
 */
@Composable
fun OfflineScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val query = state.globalQuery
    var filter by remember { mutableStateOf(OfflineFilter.All) }
    // The query that has actually produced globalHits, so a half-typed word
    // never flashes the no-results line during the debounce.
    var searched by remember { mutableStateOf(state.globalQuery) }
    val works = remember(state.offline, filter) {
        state.offline.filter {
            filter.contentType == null || it.contentType.equals(filter.contentType, ignoreCase = true)
        }
    }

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

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text(
            "Offline library",
            color = palette.ink,
            fontSize = 36.sp,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.padding(top = 8.dp),
        )

        Text(
            "This build reads from the device only. These works are ready to read.",
            color = palette.act,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
                .background(palette.soft, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )

        OfflineSearchField(
            query = query,
            onQueryChange = { state.globalQuery = it },
            onClear = { state.globalQuery = "" },
            palette = palette,
            modifier = Modifier.padding(top = 12.dp),
        )

        Text(
            "Search covers text stored on this device only.",
            color = palette.mut,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 8.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OfflineFilter.entries.forEach { option ->
                OfflineChip(
                    label = option.label,
                    selected = option == filter,
                    palette = palette,
                    onClick = { filter = option },
                )
            }
        }

        when {
            query.isBlank() -> OfflineWorks(
                works = works,
                empty = if (state.offline.isEmpty()) {
                    "No work is stored on this device yet."
                } else {
                    "No works match this filter."
                },
                palette = palette,
                onOpen = { state.openDetails(it) },
                modifier = Modifier.weight(1f),
            )

            // The debounce window: hold the area rather than answer a query the
            // search has not run yet.
            searched != query -> Unit

            state.globalHits.isEmpty() -> Text(
                "No matches for \"$query\" in stored text.",
                color = palette.mut,
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 24.dp),
            )

            else -> OfflineHits(
                hits = state.globalHits,
                query = query,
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

/** A 48 dp touch target around the baseline's 36 dp pill. */
@Composable
private fun OfflineChip(label: String, selected: Boolean, palette: Palette, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = palette.ink,
            fontSize = 15.sp,
            modifier = Modifier
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) palette.ink else palette.rule,
                    shape = CircleShape,
                )
                .padding(horizontal = 18.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun OfflineWorks(
    works: List<Work>,
    empty: String,
    palette: Palette,
    onOpen: (Work) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (works.isEmpty()) {
        Text(empty, color = palette.mut, fontSize = 15.sp, modifier = Modifier.padding(top = 24.dp))
        return
    }
    LazyColumn(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        items(works, key = { it.id }) { work ->
            Column {
                OfflineRow(
                    work = work,
                    palette = palette,
                    onOpen = { onOpen(work) },
                )
                Hairline(palette)
            }
        }
    }
}

@Composable
private fun OfflineRow(work: Work, palette: Palette, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClickLabel = "Open work", onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = "${work.title}. ${work.author}. Open."
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(
            coverKey = work.coverKey,
            title = work.title,
            category = work.category,
            surface = palette.bg,
            modifier = Modifier.width(48.dp).height(64.dp),
        )
        Column(modifier = Modifier.padding(start = 14.dp).weight(1f)) {
            Text(
                work.title,
                color = palette.ink,
                fontSize = 22.sp,
                fontFamily = FontFamily.Serif,
            )
            Text(work.author, color = palette.mut, fontSize = 15.sp)
        }
        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
    }
}

@Composable
private fun OfflineHits(
    hits: List<GlobalHit>,
    query: String,
    palette: Palette,
    onOpen: (GlobalHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        if (hits.size >= OFFLINE_CAP) {
            item {
                Text(
                    "Showing the first $OFFLINE_CAP matches. There may be more.",
                    color = palette.mut,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
        items(hits, key = { "${it.workId}:${it.ordinal}" }) { hit ->
            Column {
                OfflineHitRow(
                    hit = hit,
                    query = query,
                    palette = palette,
                    onOpen = { onOpen(hit) },
                )
                Hairline(palette)
            }
        }
    }
}

@Composable
private fun OfflineHitRow(hit: GlobalHit, query: String, palette: Palette, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClickLabel = "Open match", onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = "${hit.workTitle}. ${hit.snippet}. Open."
            }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                hit.workTitle,
                color = palette.ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = marked(hit.snippet, query, palette),
                color = palette.mut,
                fontSize = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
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

@Composable
private fun Hairline(palette: Palette) {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
}
