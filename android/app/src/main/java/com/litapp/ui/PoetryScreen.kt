package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.Block
import com.litapp.data.Work

/** Route 23. Each stored block is one stanza, and each LF inside it is an authored line break. */
@Composable
fun PoetryScreen(
    work: Work,
    blocks: List<Block>,
    focusOrdinal: Long?,
    focusOffset: Long,
    settings: ReaderSettings,
    appPalette: Palette,
    wrapLines: Boolean,
    onAnchor: (ordinal: Long, utf16Offset: Long) -> Unit,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onWrapLinesChange: (Boolean) -> Unit,
    onSavePoem: () -> Unit,
    onSharePoem: () -> Unit,
) {
    val reading = remember(settings.palette, appPalette) { readerPalette(settings.palette, appPalette) }
    val actionSurface = if (settings.palette == ReaderPaletteName.AppTheme) appPalette.act else reading.accent
    val actionInk = if (settings.palette == ReaderPaletteName.AppTheme) appPalette.on else reading.background
    val stanzas = remember(blocks) { poetryStanzas(blocks) }
    val focusIndex = stanzas.indexOfFirst { it.ordinal == focusOrdinal }.takeIf { it >= 0 }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var menuOpen by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(work.id, focusIndex, settings) {
        if (focusIndex != null) listState.scrollToItem(focusIndex + 1)
    }

    Column(Modifier.fillMaxSize().background(reading.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = reading.text)
            }
            Row {
                    IconButton(
                        onClick = onSettings,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Reading appearance" },
                    ) {
                    Text("Aa", color = reading.text, fontSize = 19.sp, fontFamily = FontFamily.Serif)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Poem options", tint = reading.text)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Wrap lines") },
                            trailingIcon = { Switch(checked = wrapLines, onCheckedChange = onWrapLinesChange) },
                            onClick = { onWrapLinesChange(!wrapLines); menuOpen = false },
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = settings.margin.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "poem-header") {
                Column(Modifier.padding(top = 20.dp, bottom = 6.dp)) {
                    Text(
                        "POETRY  /  ${work.author.uppercase()}",
                        color = reading.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        work.title,
                        color = reading.text,
                        fontSize = 36.sp,
                        lineHeight = 42.sp,
                        fontFamily = FontFamily.Serif,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            items(stanzas, key = { "stanza-${it.ordinal}" }) { stanza ->
                var textLayout by remember(stanza.ordinal) { mutableStateOf<TextLayoutResult?>(null) }
                val selected = focusOrdinal == stanza.ordinal
                val selectedOffset = focusOffset.toInt()
                val content = remember(stanza.text, selected, selectedOffset, reading.accent) {
                    if (!selected || stanza.text.isEmpty()) AnnotatedString(stanza.text)
                    else {
                        val index = selectedOffset.coerceIn(0, stanza.text.length - 1)
                        AnnotatedString.Builder(stanza.text).apply {
                            addStyle(SpanStyle(background = reading.accent.copy(alpha = 0.34f)), index, index + 1)
                        }.toAnnotatedString()
                    }
                }
                Text(
                    text = content,
                    style = TextStyle(
                        color = reading.text,
                        fontSize = (ReaderSettings.BASE_TEXT_SP * settings.fontScale).sp,
                        lineHeight = (ReaderSettings.BASE_TEXT_SP * settings.fontScale * settings.lineSpacing).sp,
                        fontFamily = FontFamily.Serif,
                    ),
                    softWrap = wrapLines,
                    overflow = TextOverflow.Clip,
                    onTextLayout = { textLayout = it },
                    modifier = Modifier
                        .then(if (wrapLines) Modifier.fillMaxWidth() else Modifier.horizontalScroll(rememberScrollState()))
                        .pointerInput(stanza.ordinal) {
                            detectTapGestures { point ->
                                val offset = textLayout?.getOffsetForPosition(point) ?: 0
                                onAnchor(stanza.ordinal, offset.toLong())
                            }
                        }
                        .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 26.dp),
                )
            }

            item(key = "poem-tags") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp, bottom = 16.dp)) {
                    PoetryTag("Nature", reading)
                    PoetryTag("Migration", reading)
                }
            }
            item(key = "poem-actions") {
                Column {
                    Box(
                        Modifier.fillMaxWidth().height(46.dp).background(actionSurface, RoundedCornerShape(10.dp))
                            .clickable(onClick = onSavePoem).semantics { role = Role.Button },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.FavoriteBorder, contentDescription = null, tint = actionInk)
                            Text("Save poem", color = actionInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().height(54.dp).clickable(onClick = onSharePoem)
                            .semantics { role = Role.Button },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Share poem", color = reading.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Share poem", tint = reading.accent)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(reading.rule))
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun PoetryTag(label: String, palette: ReaderPalette) {
    Box(
        Modifier.border(1.5.dp, palette.rule, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(label, color = palette.accent, fontSize = 13.sp)
    }
}
