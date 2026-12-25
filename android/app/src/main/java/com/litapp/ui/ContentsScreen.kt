package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.Bookmark
import com.litapp.data.ChapterProgress
import com.litapp.data.ContentsState
import kotlinx.coroutines.launch

/**
 * Route 14 Contents and route 15 Bookmarks: a Chapters tab and a Bookmarks tab
 * over one work, with the work title as a label above a serif page title. The
 * reference also shows a Series section; this build has no series data, so it
 * is omitted rather than invented.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentsScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val contents = state.contents ?: return
    val scope = rememberCoroutineScope()
    val tab = state.contentsTab
    var actionsFor by remember { mutableStateOf<Long?>(null) }
    var noteTarget by remember { mutableStateOf<Bookmark?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Bookmark?>(null) }
    var showTimeline by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        FieldLabel(
            contents.work.title,
            palette,
            Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
        )
        Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp)) {
            Text(
                text = if (tab == 1) "Bookmarks" else "Contents",
                color = palette.ink,
                style = AppType.screenTitle,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                if (state.readerTimeline != null) {
                    TextButton(
                        onClick = { showTimeline = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Timeline", color = palette.act, fontSize = 14.sp) }
                }
                if (state.canReturnReaderJump) {
                    TextButton(
                        onClick = { scope.launch { state.returnReaderJump() } },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Return", color = palette.act, fontSize = 14.sp) }
                }
                TextButton(
                    onClick = { state.openDetails(contents.work) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Story details", color = palette.act, fontSize = 14.sp)
                }
            }
        }
        EditorialTabRow(
            labels = listOf("Chapters", "Bookmarks"),
            selectedIndex = tab,
            palette = palette,
            onSelect = { state.contentsTab = it },
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        if (tab == 1) {
            Text(
                "Bookmarks and notes stay on this device.",
                color = palette.mut,
                style = AppType.supporting,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
            )
            if (state.currentHighlights.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                ) {
                    SectionHeading("Highlights", palette)
                    state.currentHighlights.forEach { highlight ->
                        val sourceChanged = state.reader?.manifest?.revisionId?.let { it != highlight.revisionId } == true
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                (highlight.note ?: "Paragraph ${highlight.startOrdinal + 1}") +
                                    if (sourceChanged) " · Unresolved: source changed" else "",
                                color = if (sourceChanged) palette.mut else palette.ink,
                                style = AppType.body,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { scope.launch { state.deleteHighlight(highlight) } },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Delete", color = palette.mut, fontSize = 14.sp) }
                        }
                        Hairline(palette)
                    }
                }
            }
            state.bookmarkFeedback?.takeIf { it.workId == contents.work.id }?.let { feedback ->
                Text(
                    feedback.message,
                    color = palette.ink,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            BookmarkList(
                modifier = Modifier.weight(1f),
                contents = contents,
                palette = palette,
                canBookmark = state.canBookmarkCurrentPosition,
                actionsFor = actionsFor,
                onOpen = { bookmark -> scope.launch { state.openBookmark(bookmark) } },
                onToggleActions = { bookmark ->
                    actionsFor = if (actionsFor == bookmark.id) null else bookmark.id
                },
                onEditNote = { bookmark ->
                    actionsFor = null
                    noteDraft = bookmark.note.orEmpty()
                    noteTarget = bookmark
                },
                onDelete = { bookmark ->
                    actionsFor = null
                    deleteTarget = bookmark
                },
                onBookmarkPosition = {
                    scope.launch {
                        state.bookmark()
                        // Re-reads stored bookmarks so the new one appears here.
                        state.openContents(contents.work, 1)
                    }
                },
            )
        } else {
            Column(modifier = Modifier.weight(1f)) {
                if (contents.partial && contents.pagesTotal > 0 && contents.pagesLoaded < contents.pagesTotal) {
                    Text(
                        "Loading remaining pages (${contents.pagesLoaded} of ${contents.pagesTotal} loaded).",
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    )
                }
                ChapterList(
                    modifier = Modifier.weight(1f),
                    contents = contents,
                    palette = palette,
                    onOpen = { chapter -> scope.launch { state.openChapter(contents.work, chapter.index) } },
                )
            }
        }
    }

    noteTarget?.let { target ->
        EditNoteDialog(
            bookmark = target,
            draft = noteDraft,
            palette = palette,
            onDraft = { noteDraft = it },
            onSave = { note ->
                noteTarget = null
                scope.launch { state.setBookmarkNote(target, note) }
            },
            onDismiss = { noteTarget = null },
        )
    }

    deleteTarget?.let { target ->
        DeleteBookmarkDialog(
            bookmark = target,
            palette = palette,
            onConfirm = {
                deleteTarget = null
                scope.launch { state.deleteBookmark(target) }
            },
            onDismiss = { deleteTarget = null },
        )
    }

    if (showTimeline) {
        state.readerTimeline?.let { timeline ->
            ReaderTimelineDialog(
                timeline = timeline,
                palette = palette,
                onDismiss = { showTimeline = false },
                onConfirm = { target ->
                    showTimeline = false
                    scope.launch {
                        state.openTimelineTarget(
                            workId = target.workId,
                            revisionId = target.revisionId,
                            ordinal = target.ordinal,
                            utf16Offset = target.utf16Offset,
                            label = target.label,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun ChapterList(
    modifier: Modifier,
    contents: ContentsState,
    palette: Palette,
    onOpen: (ChapterProgress) -> Unit,
) {
    if (contents.chapters.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().padding(16.dp)) {
            Text("No chapters are bundled for this work.", color = palette.mut, style = AppType.body)
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        itemsIndexed(contents.chapters, key = { _, chapter -> chapter.index }) { position, chapter ->
            if (position > 0) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
            }
            ChapterRow(chapter = chapter, palette = palette, onOpen = { onOpen(chapter) })
        }
    }
}

@Composable
private fun ChapterRow(chapter: ChapterProgress, palette: Palette, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open chapter", onClick = onOpen)
            .semantics(mergeDescendants = true) { contentDescription = chapterSpoken(chapter) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = chapterNumber(chapter.index),
            color = palette.ink,
            style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
            modifier = Modifier.widthIn(min = 34.dp).padding(end = 8.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = chapter.title, color = palette.ink, style = AppType.control)
            Text(
                text = chapterStatus(chapter),
                color = palette.mut,
                style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(
            imageVector = when (chapter.state) {
                "finished" -> Icons.Filled.Check
                "current" -> Icons.Filled.PlayArrow
                else -> Icons.AutoMirrored.Filled.KeyboardArrowRight
            },
            contentDescription = null,
            tint = palette.act,
            modifier = Modifier.align(Alignment.CenterVertically).size(24.dp),
        )
    }
}

@Composable
private fun BookmarkList(
    modifier: Modifier,
    contents: ContentsState,
    palette: Palette,
    canBookmark: Boolean,
    actionsFor: Long?,
    onOpen: (Bookmark) -> Unit,
    onToggleActions: (Bookmark) -> Unit,
    onEditNote: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
    onBookmarkPosition: () -> Unit,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
    ) {
        if (contents.bookmarks.isEmpty()) {
            item {
                Text(
                    "No bookmarks yet. Save a passage in the reader and it will appear here.",
                    color = palette.mut,
                    style = AppType.body,
                )
            }
        }

        items(contents.bookmarks, key = { it.id }) { bookmark ->
            BookmarkCard(
                bookmark = bookmark,
                palette = palette,
                actionsOpen = actionsFor == bookmark.id,
                onOpen = { onOpen(bookmark) },
                onToggleActions = { onToggleActions(bookmark) },
                onEditNote = { onEditNote(bookmark) },
                onDelete = { onDelete(bookmark) },
            )
        }

        item {
            Column {
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
                Spacer(Modifier.height(8.dp))
                BookmarkPositionButton(
                    enabled = canBookmark,
                    palette = palette,
                    onClick = onBookmarkPosition,
                )
            }
        }
    }
}

/**
 * The whole card except the actions button is one merged accessibility node, so
 * TalkBack reads the passage, its title and the chapter once.
 */
@Composable
private fun BookmarkCard(
    bookmark: Bookmark,
    palette: Palette,
    actionsOpen: Boolean,
    onOpen: () -> Unit,
    onToggleActions: () -> Unit,
    onEditNote: () -> Unit,
    onDelete: () -> Unit,
) {
    val note = bookmark.note?.takeIf { it.isNotBlank() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Open saved passage", onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        contentDescription = bookmarkSpoken(bookmark)
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.panel),
                ) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(palette.acc))
                    Text(
                        text = bookmark.snippet,
                        color = palette.ink,
                        fontSize = 16.sp,
                        lineHeight = 23.sp,
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
                Text(
                    text = note ?: "Saved passage",
                    color = palette.ink,
                    style = AppType.storyTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, end = 44.dp),
                )
                Text(
                    text = if (note == null) {
                        "Chapter ${bookmark.chapterIndex + 1}"
                    } else {
                        "My note · chapter ${bookmark.chapterIndex + 1}"
                    },
                    color = palette.mut,
                    style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                    modifier = Modifier.padding(top = 2.dp, end = 44.dp),
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(48.dp)
                    .clickable(role = Role.Button, onClick = onToggleActions)
                    .semantics {
                        contentDescription = if (actionsOpen) "Hide bookmark actions" else "Bookmark actions"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = null,
                    tint = palette.ink,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        if (actionsOpen) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onEditNote, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Edit note", color = palette.act, fontSize = 14.sp)
                }
                TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Delete", color = palette.acc, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun BookmarkPositionButton(enabled: Boolean, palette: Palette, onClick: () -> Unit) {
    AppButton(
        label = "Bookmark current position",
        onClick = onClick,
        palette = palette,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        style = AppButtonStyle.Primary,
        icon = Icons.Filled.Add,
    )
}

@Composable
private fun EditNoteDialog(
    bookmark: Bookmark,
    draft: String,
    palette: Palette,
    onDraft: (String) -> Unit,
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Edit note", color = palette.ink, style = AppType.storyTitle)
        },
        text = {
            Column {
                Text(
                    "Saved passage in chapter ${bookmark.chapterIndex + 1}.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraft,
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
                    )
                )
                Text(
                    "Leave it empty to remove the note.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(draft.trim().ifEmpty { null }) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save", color = palette.act, fontSize = 15.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = palette.mut, fontSize = 15.sp)
            }
        },
        containerColor = palette.panel,
    )
}

@Composable
private fun DeleteBookmarkDialog(
    bookmark: Bookmark,
    palette: Palette,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val chapter = "chapter ${bookmark.chapterIndex + 1}"
    val copy = if (bookmark.note.isNullOrBlank()) {
        "Removes the saved passage in $chapter from this device. The story and the website are unchanged."
    } else {
        "Removes the saved passage in $chapter and its note from this device. The story and the website are unchanged."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Delete this bookmark?", color = palette.ink, style = AppType.storyTitle)
        },
        text = { Text(copy, color = palette.mut, style = AppType.body) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Delete", color = palette.acc, fontSize = 15.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = palette.mut, fontSize = 15.sp)
            }
        },
        containerColor = palette.panel,
    )
}

private fun chapterNumber(index: Long): String = (index + 1).toString().padStart(2, '0')

private fun chapterStatus(chapter: ChapterProgress): String = when (chapter.state) {
    "finished" -> "Finished"
    "current" -> "Current chapter · ${chapter.percent}%"
    else -> "Unread"
}

/** The same facts as the row, written for speech rather than for the eye. */
private fun chapterSpoken(chapter: ChapterProgress): String = when (chapter.state) {
    "finished" -> "Chapter ${chapter.index + 1}, ${chapter.title}, finished"
    "current" -> "Chapter ${chapter.index + 1}, ${chapter.title}, current chapter, ${chapter.percent} percent read"
    else -> "Chapter ${chapter.index + 1}, ${chapter.title}, unread"
}

private fun bookmarkSpoken(bookmark: Bookmark): String {
    val chapter = "chapter ${bookmark.chapterIndex + 1}"
    val note = bookmark.note?.takeIf { it.isNotBlank() }
    return if (note == null) {
        "${bookmark.snippet} Saved passage, $chapter"
    } else {
        "${bookmark.snippet} Note: $note. $chapter"
    }
}
