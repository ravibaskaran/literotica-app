package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import com.litapp.core.findCoverageLabel
import com.litapp.data.SearchHit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// shortcut: mirrors the 50-hit cap in Repo.searchLocal, raise both together if the core limit changes.
private const val FIND_CAP = 50

@Composable
fun FindScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val query = state.findQuery
    // The query that has actually produced findHits, so a half-typed word never
    // flashes the no-results state during the debounce.
    var searched by remember { mutableStateOf(state.findQuery) }
    var lastOpened by remember { mutableStateOf(-1) }
    val reader = state.reader?.takeIf { it.work.id == state.findWork?.id }
    val coverageLabel = reader?.manifest?.let {
        findCoverageLabel(it.partial, it.pagesDone, it.pagesTotal)
    }
    val chapterTitles: Map<Long, String> = remember(reader?.manifest, reader?.blocks, state.findHits) {
        val manifest = reader?.manifest
        val blocks = reader?.blocks
        if (manifest == null || blocks == null) {
            emptyMap()
        } else {
            val titles = manifest.chapters.associate { it.index to it.title }
            val wanted = state.findHits.map { it.ordinal }.toSet()
            blocks.asSequence()
                .filter { it.ordinal in wanted }
                .associate {
                    it.ordinal to (titles[it.chapterIndex] ?: "Chapter ${it.chapterIndex + 1}")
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

    LaunchedEffect(query) {
        lastOpened = -1
        delay(250)
        state.searchInWork(query)
        searched = state.findQuery
    }

    fun openHit(index: Int) {
        val hits = state.findHits
        if (index !in hits.indices) return
        lastOpened = index
        scope.launch { state.openSearchHit(hits[index]) }
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            "Find in story",
            color = palette.ink,
            fontSize = 36.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
        )

        StorySearchField(
            query = query,
            onQueryChange = { state.findQuery = it },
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
                fontSize = 15.sp,
                lineHeight = 22.sp,
                modifier = Modifier.padding(top = 24.dp),
            )

            searched != query -> Unit

            state.findHits.isEmpty() -> Text(
                "No matches for \"$query\". Try a different word or a shorter phrase.",
                color = palette.mut,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                modifier = Modifier.padding(top = 24.dp),
            )

            else -> {
                val hits = state.findHits
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        if (hits.size == 1) "1 match" else "${hits.size} matches",
                        color = palette.ink,
                        fontSize = 26.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Medium,
                    )
                    TextButton(onClick = { openHit((lastOpened + 1) % hits.size) }) {
                        Text("Next match", color = palette.act, fontSize = 15.sp)
                    }
                }
                if (hits.size >= FIND_CAP) {
                    Text(
                        "Showing the first $FIND_CAP matches. There may be more.",
                        color = palette.mut,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    itemsIndexed(hits, key = { _, hit -> hit.ordinal }) { index, hit ->
                        HitItem(
                            hit = hit,
                            query = query,
                            chapter = chapterTitles[hit.ordinal],
                            passage = passages[hit.ordinal] ?: hit.snippet,
                            palette = palette,
                            onOpen = { openHit(index) },
                        )
                        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
                    }
                    item {
                        NextMatchButton(
                            palette = palette,
                            onClick = { openHit((lastOpened + 1) % hits.size) },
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
    palette: Palette,
    onOpen: () -> Unit,
) {
    val spoken = if (chapter == null) hit.snippet else "$chapter. ${hit.snippet}"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open match", onClick = onOpen)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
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
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    hit.snippet,
                    color = palette.mut,
                    fontSize = 15.sp,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 24.dp)
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.act)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.on,
            modifier = Modifier.size(20.dp),
        )
        Text(
            "Next match",
            color = palette.on,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

/** Marks every case-insensitive occurrence of the query with weight and the soft role. */
private fun emphasised(text: String, query: String, palette: Palette): AnnotatedString {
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
