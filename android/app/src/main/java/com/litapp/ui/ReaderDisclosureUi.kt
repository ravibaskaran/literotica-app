package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * RD67 inline reader disclosures. The caller keeps this group inside the existing header item so
 * paragraph offsets, anchors, Find, Listen and pagination never count it as prose.
 *
 * RD68: in paged mode every expanded body shares one bounded, internally scrolling region of at
 * most [maxBodyHeight], never below [ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP] so an expanded
 * body cannot collapse to a zero-height viewport. Three independent budgets could take 660 dp plus
 * titles and push the prose and the Previous/Next row off screen; one aggregate cap cannot. The
 * headers stay outside the region, always visible and independently toggleable. Scrolling mode and
 * the extreme paged scroll fallback pass `bounded = false` and keep unbounded inline bodies.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderDisclosureGroup(
    disclosure: ReaderDisclosureState,
    tags: ReaderTagsPanel,
    details: ReaderDetailsPanel,
    chapters: ReaderChaptersPanel,
    bounded: Boolean,
    maxBodyHeight: Dp = ReaderPagedLayoutPolicy.MAX_DISCLOSURE_BODY_DP.dp,
    onHeaderHeightPx: (Int) -> Unit = {},
    readerPalette: ReaderPalette,
    palette: Palette,
    allTags: List<String>,
    onToggle: (ReaderDisclosureSection) -> Unit,
    onOpenAllChapters: () -> Unit,
    onLoadNextPage: () -> Unit,
    onOpenChapter: (ReaderChapterEntry) -> Unit,
) {
    // Hoisted so toggling one panel never resets the other bodies' scroll position.
    val bodyScroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { onHeaderHeightPx(it.height) },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ReaderDisclosureSection.entries.forEach { section ->
                val expanded = disclosure.isExpanded(section)
                ReaderDisclosureHeader(
                    section = section,
                    expanded = expanded,
                    readerPalette = readerPalette,
                    onClick = { onToggle(section) },
                )
            }
        }
        val expandedSections = ReaderDisclosureSection.entries.filter { disclosure.isExpanded(it) }
        if (expandedSections.isNotEmpty()) {
            // Keep a bounded body's viewport usable even if a caller passes zero or a bad value.
            val safeMaxBodyHeight = maxBodyHeight.value
                .takeIf { it.isFinite() }
                ?.coerceAtLeast(ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP)
                ?.dp
                ?: ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP.dp
            val bodyModifier = if (bounded) {
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = safeMaxBodyHeight)
                    .verticalScroll(bodyScroll)
            } else {
                Modifier.fillMaxWidth()
            }
            Column(modifier = bodyModifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                expandedSections.forEach { section ->
                    when (section) {
                        ReaderDisclosureSection.Tags -> ReaderTagsBody(tags, allTags, palette, readerPalette)
                        ReaderDisclosureSection.StoryDetails -> ReaderDetailsBody(details, readerPalette)
                        ReaderDisclosureSection.Chapters -> ReaderChaptersBody(
                            chapters = chapters,
                            readerPalette = readerPalette,
                            onOpenAllChapters = onOpenAllChapters,
                            onLoadNextPage = onLoadNextPage,
                            onOpenChapter = onOpenChapter,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderDisclosureHeader(
    section: ReaderDisclosureSection,
    expanded: Boolean,
    readerPalette: ReaderPalette,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(9.dp)
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(readerPalette.background, shape)
            .border(1.dp, readerPalette.rule, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = section.title
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            section.title,
            color = readerPalette.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            if (expanded) "−" else "+",
            color = readerPalette.accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderTagsBody(
    tags: ReaderTagsPanel,
    allTags: List<String>,
    palette: Palette,
    readerPalette: ReaderPalette,
) {
    val unavailable = tags.unavailableMessage
    if (unavailable != null) {
        Text(unavailable, color = readerPalette.muted, fontSize = 13.sp)
        return
    }
    var showAll by remember(tags) { mutableStateOf(false) }
    val visible = if (showAll) {
        com.litapp.core.storyTagPreview(allTags, Int.MAX_VALUE)?.visible.orEmpty()
    } else {
        tags.visible
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        visible.forEach { tag ->
            TagChip(tag, TagChipVariant.Static, palette)
        }
    }
    when {
        showAll -> TextButton(
            onClick = { showAll = false },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Show fewer", color = readerPalette.accent, fontWeight = FontWeight.SemiBold) }
        tags.moreLabel != null -> TextButton(
            onClick = { showAll = true },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(tags.moreLabel, color = readerPalette.accent, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun ReaderDetailsBody(details: ReaderDetailsPanel, readerPalette: ReaderPalette) {
    val unavailable = details.unavailableMessage
    if (unavailable != null) {
        Text(unavailable, color = readerPalette.muted, fontSize = 13.sp)
        return
    }
    details.facts.forEach { fact ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                fact.label,
                color = readerPalette.muted,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(0.38f),
            )
            Text(
                fact.value,
                color = readerPalette.text,
                fontSize = 12.5.sp,
                modifier = Modifier.weight(0.62f),
            )
        }
    }
    if (details.synopsis.isNotBlank()) {
        Text(details.synopsis, color = readerPalette.text, fontSize = 13.sp)
    }
}

@Composable
private fun ReaderChaptersBody(
    chapters: ReaderChaptersPanel,
    readerPalette: ReaderPalette,
    onOpenAllChapters: () -> Unit,
    onLoadNextPage: () -> Unit,
    onOpenChapter: (ReaderChapterEntry) -> Unit,
) {
    chapters.seriesLabel?.let { label ->
        Text(label, color = readerPalette.muted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
    val unavailable = chapters.unavailableMessage
    if (unavailable != null) {
        Text(unavailable, color = readerPalette.muted, fontSize = 13.sp)
        return
    }
    chapters.entries.forEach { entry ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { onOpenChapter(entry) }
                .semantics(mergeDescendants = true) { contentDescription = entry.spoken }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                entry.label,
                color = if (entry.isCurrent) readerPalette.accent else readerPalette.muted,
                fontSize = 12.sp,
                fontWeight = if (entry.isCurrent) FontWeight.Bold else FontWeight.SemiBold,
            )
            Text(
                entry.title,
                color = if (entry.isCurrent) readerPalette.accent else readerPalette.text,
                fontSize = 13.sp,
                fontWeight = if (entry.isCurrent) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.weight(1f),
            )
        }
    }
    chapters.note?.let { note ->
        Text(note, color = readerPalette.muted, fontSize = 12.5.sp)
    }
    chapters.allChaptersLabel?.let { label ->
        TextButton(
            onClick = onOpenAllChapters,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(label, color = readerPalette.accent, fontWeight = FontWeight.SemiBold) }
    }
    chapters.loadLabel?.let { label ->
        TextButton(
            onClick = onLoadNextPage,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(label, color = readerPalette.accent, fontWeight = FontWeight.SemiBold) }
    }
}
