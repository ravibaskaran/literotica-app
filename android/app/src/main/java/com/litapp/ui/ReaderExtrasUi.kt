package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.ReaderTimeline
import com.litapp.core.ReaderTimelineKind
import com.litapp.core.SeriesEndContinuationResult
import com.litapp.core.TimelineJumpPreview
import com.litapp.core.TimelineJumpTarget
import com.litapp.data.ReadingNote
import kotlinx.coroutines.launch

/** JR-01: a highlight can carry a short user note; saving with no note keeps the highlight. */
@Composable
internal fun HighlightNoteDialog(
    palette: Palette,
    draft: String,
    onDraft: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
    onListenFromHere: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Highlight passage", color = palette.ink, style = AppType.storyTitle) },
        text = {
            Column {
                Text(
                    "The highlight stays on this device. Add an optional note (up to 4000 characters).",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { onDraft(it.take(4000)) },
                    label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.ink,
                        unfocusedTextColor = palette.ink,
                        focusedBorderColor = palette.act,
                        unfocusedBorderColor = palette.rule,
                        cursorColor = palette.act,
                        focusedLabelColor = palette.act,
                        unfocusedLabelColor = palette.mut,
                    ),
                )
                if (onListenFromHere != null) {
                    TextButton(
                        onClick = onListenFromHere,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Listen from here", color = palette.act, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(draft.trim().ifEmpty { null }) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save highlight", color = palette.act, fontSize = 15.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = palette.mut, fontSize = 15.sp)
            }
        },
    )
}

/** RC-03: shown only at the verified end of a complete work, and only offers an opt-in action. */
@Composable
internal fun SeriesEndOfferCard(
    offer: SeriesEndContinuationResult,
    readerPalette: ReaderPalette,
    palette: Palette,
    onOpen: () -> Unit,
) {
    val target = offer.target ?: return
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .background(readerPalette.background, shape)
            .border(1.dp, readerPalette.rule, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("End of Part ${offer.currentPartNumber ?: target.partNumber} of ${offer.totalParts ?: target.totalParts}", color = readerPalette.muted, style = AppType.supporting)
        SectionHeading("Continue reading", palette)
        Text(
            "Part ${target.partNumber}: ${target.title}",
            color = readerPalette.text,
            style = AppType.storyTitle,
        )
        Text(
            if (target.savedOffline) "Saved for offline reading." else "Not saved offline yet.",
            color = readerPalette.muted,
            style = AppType.supporting,
        )
        AppButton(
            label = if (target.manuallyUnread) "Open Part ${target.partNumber} (marked unread)" else "Next Part: Part ${target.partNumber}",
            onClick = onOpen,
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "This is an offer only. Nothing opens or downloads until you tap it.",
            color = readerPalette.muted,
            style = AppType.supporting,
        )
    }
}

/** FN-02/RC-02: an accessible preview-and-confirm dialog for chapters, bookmarks and progress. */
@Composable
internal fun ReaderTimelineDialog(
    timeline: ReaderTimeline,
    palette: Palette,
    onDismiss: () -> Unit,
    onConfirm: (TimelineJumpTarget) -> Unit,
) {
    var preview by remember { mutableStateOf(TimelineJumpPreview()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reading timeline", color = palette.ink, style = AppType.storyTitle) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(
                    timelineSummaryLine(timeline),
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                timeline.items.forEach { item ->
                    val selectionId = item.id
                    val isSelected = preview.selectionId == selectionId
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics {
                                selected = isSelected
                                contentDescription = item.label
                            }
                            .clickable(role = Role.Button) {
                                preview = if (!item.loaded || item.revisionId != timeline.revisionId) {
                                    TimelineJumpPreview(selectionId = selectionId, message = timelineUnavailableMessage(item.loaded, item.revisionId != timeline.revisionId))
                                } else {
                                    TimelineJumpPreview(
                                        selectionId = selectionId,
                                        target = TimelineJumpTarget(
                                            workId = timeline.workId,
                                            revisionId = timeline.revisionId,
                                            ordinal = item.anchorOrdinal,
                                            utf16Offset = item.anchorUtf16Offset,
                                            itemId = selectionId,
                                            label = item.label,
                                        ),
                                        message = "Preview: ${item.label}",
                                    )
                                }
                            }
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(item.label, color = if (isSelected) palette.act else palette.ink, style = AppType.control)
                        Text(
                            when (item.kind) {
                                ReaderTimelineKind.Chapter -> item.title ?: "Chapter start"
                                ReaderTimelineKind.Bookmark -> item.title ?: "Bookmark"
                                ReaderTimelineKind.Progress -> "Current progress"
                            },
                            color = palette.mut,
                            style = AppType.supporting,
                        )
                    }
                    Hairline(palette)
                }
                preview.message?.let { message ->
                    Text(
                        message,
                        color = palette.ink,
                        style = AppType.supporting,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { preview.target?.let(onConfirm) },
                enabled = preview.canConfirm,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Jump", color = if (preview.canConfirm) palette.act else palette.mut, fontSize = 15.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close", color = palette.mut, fontSize = 15.sp)
            }
        },
    )
}

private fun timelineSummaryLine(timeline: ReaderTimeline): String {
    val parts = mutableListOf<String>()
    parts += "${timeline.loadedBlocks} paragraphs loaded"
    timeline.percent?.let { parts += "$it% read" }
    if (timeline.partialCoverage) {
        val total = timeline.totalPages
        parts += if (total != null) "${timeline.pagesLoaded} of $total website pages loaded" else "partial copy"
    }
    return parts.joinToString(" · ")
}

private fun timelineUnavailableMessage(loaded: Boolean, wrongRevision: Boolean): String =
    if (wrongRevision) "This item belongs to another revision." else if (!loaded) "This position is not in the loaded copy." else "Available"

/** JR-01: local journal of user-authored notes and highlights; no provider text or exports. */
@Composable
internal fun JournalScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var shareFailed by remember { mutableStateOf(false) }
    val query = state.journalQuery
    val notes = state.journalNotes.filter { note ->
        query.isBlank() ||
            note.note.contains(query.trim(), ignoreCase = true) ||
            note.workTitle.contains(query.trim(), ignoreCase = true) ||
            note.author.contains(query.trim(), ignoreCase = true) ||
            note.category.contains(query.trim(), ignoreCase = true)
    }
    var editTarget by remember { mutableStateOf<ReadingNote?>(null) }
    var editDraft by remember { mutableStateOf("") }
    Column(modifier = modifier.fillMaxSize().background(palette.bg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { state.backToTab() },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Back", color = palette.act, fontWeight = FontWeight.SemiBold)
            }
            Text("Reading journal", color = palette.ink, style = AppType.screenTitle, modifier = Modifier.padding(start = 4.dp))
        }
        Column(modifier = Modifier.padding(horizontal = LocalDensityTokens.current.gutter)) {
            Text(
                "Your notes and highlights stay on this device. Only notes and work metadata are included in a journal preview.",
                color = palette.mut,
                style = AppType.supporting,
            )
            OutlinedTextField(
                value = query,
                onValueChange = state::updateJournalQuery,
                label = { Text("Search notes") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.ink,
                    unfocusedTextColor = palette.ink,
                    focusedBorderColor = palette.act,
                    unfocusedBorderColor = palette.rule,
                    cursorColor = palette.act,
                    focusedLabelColor = palette.act,
                    unfocusedLabelColor = palette.mut,
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppButton(
                    label = "Preview export",
                    onClick = state::prepareJournalExport,
                    palette = palette,
                    enabled = notes.isNotEmpty(),
                    style = AppButtonStyle.Secondary,
                )
                state.journalNotice?.let { notice ->
                    Text(
                        notice,
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            state.journalExportPreview?.let { preview ->
                Text(
                    preview,
                    color = palette.ink,
                    style = AppType.body,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .border(1.dp, palette.rule, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            shareFailed = false
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, preview)
                            }
                            runCatching {
                                context.startActivity(android.content.Intent.createChooser(send, "Share reading notes"))
                            }.onFailure { shareFailed = true }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Share notes", color = palette.act) }
                    TextButton(
                        onClick = state::clearJournalNotice,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Hide preview", color = palette.mut) }
                    if (shareFailed) {
                        Text(
                            "No app accepted the notes.",
                            color = palette.acc,
                            style = AppType.supporting,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        }
        if (notes.isEmpty()) {
            Text(
                if (query.isBlank()) "No notes yet. Add a note to a bookmark or long-press a paragraph to highlight it."
                else "No notes match \"$query\".",
                color = palette.mut,
                style = AppType.body,
                modifier = Modifier.padding(horizontal = LocalDensityTokens.current.gutter, vertical = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(
                    start = LocalDensityTokens.current.gutter,
                    end = LocalDensityTokens.current.gutter,
                    top = 8.dp,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(notes, key = { "${it.source}:${it.id}" }) { note ->
                    val shape = RoundedCornerShape(12.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.rule, shape)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(note.workTitle, color = palette.ink, style = AppType.storyTitle)
                        Text(
                            "${note.author} · ${note.category} · ${note.source} · paragraph ${note.ordinal + 1}",
                            color = palette.mut,
                            style = AppType.supporting,
                        )
                        Text(note.note, color = palette.ink, style = AppType.body)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (note.source == "highlight") {
                                TextButton(
                                    onClick = {
                                        editTarget = note
                                        editDraft = note.note
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("Edit note", color = palette.act) }
                                TextButton(
                                    onClick = { scope.launch { state.deleteJournalHighlight(note.id) } },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("Delete highlight", color = palette.mut) }
                            }
                        }
                    }
                }
            }
        }
    }
    editTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text("Edit note", color = palette.ink, style = AppType.storyTitle) },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it.take(4000) },
                    label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.ink,
                        unfocusedTextColor = palette.ink,
                        focusedBorderColor = palette.act,
                        unfocusedBorderColor = palette.rule,
                        cursorColor = palette.act,
                        focusedLabelColor = palette.act,
                        unfocusedLabelColor = palette.mut,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val noteId = target.id
                        val nextNote = editDraft.trim().ifEmpty { null }
                        editTarget = null
                        scope.launch { state.updateJournalHighlightNote(noteId, nextNote) }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Save", color = palette.act) }
            },
            dismissButton = {
                TextButton(onClick = { editTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel", color = palette.mut)
                }
            },
        )
    }
}

/** IN-01/02: opt-in local reading insights with summary, calibration and deletion controls. */
@Composable
internal fun ReadingInsightsScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val summary = remember(
        state.readingInsightsEnabled,
        state.readingInsightsState.sessions,
        state.readingStates,
        state.works,
    ) { state.readingInsightsSummary() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LocalDensityTokens.current.gutter, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { state.backToTab() }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Back", color = palette.act, fontWeight = FontWeight.SemiBold)
            }
            Text("Reading insights", color = palette.ink, style = AppType.screenTitle)
        }
        Text(
            "Off by default. Insights are computed and stored on this device only, with no network, upload or streak features.",
            color = palette.mut,
            style = AppType.supporting,
        )
        AppButton(
            label = if (state.readingInsightsEnabled) "Turn insights off" else "Turn insights on",
            onClick = { scope.launch { state.setReadingInsightsEnabled(!state.readingInsightsEnabled) } },
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.readingInsightsEnabled) {
            Text(
                "Reading pace: ${state.readingInsightsPaceLabel()}",
                color = palette.ink,
                style = AppType.control,
            )
            GroupedCard(palette, modifier = Modifier.fillMaxWidth()) {
                KeyValueRow("Active reading time", formatInsightDuration(summary.activeMs), palette)
                KeyValueRow("Estimated words", "${summary.estimatedWords}", palette)
                KeyValueRow("Sessions", "${summary.sessionCount}", palette)
                KeyValueRow("Completed works", "${summary.completedWorks.size}", palette)
            }
            if (summary.sessionCount > 0) {
                SectionHeading("Weekly activity", palette)
                summary.weekly.takeLast(4).reversed().forEach { period ->
                    Column {
                        Text(period.key, color = palette.ink, style = AppType.control)
                        Text(
                            "${formatInsightDuration(period.activeMs)} · ${period.estimatedWords} words · ${period.sessionCount} sessions · ${period.workCount} works",
                            color = palette.mut,
                            style = AppType.supporting,
                        )
                    }
                    Hairline(palette)
                }
                SectionHeading("Monthly activity", palette)
                summary.monthly.takeLast(6).reversed().forEach { period ->
                    Column {
                        Text(period.key, color = palette.ink, style = AppType.control)
                        Text(
                            "${formatInsightDuration(period.activeMs)} · ${period.estimatedWords} words · ${period.sessionCount} sessions · ${period.workCount} works",
                            color = palette.mut,
                            style = AppType.supporting,
                        )
                    }
                    Hairline(palette)
                }
                if (summary.authors.isNotEmpty()) {
                    SectionHeading("By author", palette)
                    summary.authors.take(5).forEach { author ->
                        Text(
                            "${author.author}: ${formatInsightDuration(author.activeMs)} · ${author.estimatedWords} words · ${author.sessionCount} sessions · ${author.completedWorks} completed",
                            color = palette.ink,
                            style = AppType.supporting,
                        )
                    }
                }
                if (summary.categories.isNotEmpty()) {
                    SectionHeading("By category", palette)
                    summary.categories.take(5).forEach { category ->
                        Text(
                            "${category.category}: ${formatInsightDuration(category.activeMs)} · ${category.estimatedWords} words · ${category.sessionCount} sessions · ${category.completedWorks} completed",
                            color = palette.ink,
                            style = AppType.supporting,
                        )
                    }
                }
                if (summary.completedWorks.isNotEmpty()) {
                    SectionHeading("Completed works", palette)
                    summary.completedWorks.take(8).forEach { work ->
                        Text("${work.title} — ${work.author}", color = palette.ink, style = AppType.supporting)
                    }
                }
            } else {
                Text("No completed reading sessions yet.", color = palette.mut, style = AppType.body)
            }
            AppButton(
                label = "Delete all insights",
                onClick = { scope.launch { state.resetReadingInsights() } },
                palette = palette,
                style = AppButtonStyle.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun formatInsightDuration(activeMs: Long): String {
    val totalMinutes = activeMs / 60_000L
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}

@Composable
private fun KeyValueRow(label: String, value: String, palette: Palette) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = palette.mut, style = AppType.supporting)
        Text(value, color = palette.ink, style = AppType.control)
    }
}
