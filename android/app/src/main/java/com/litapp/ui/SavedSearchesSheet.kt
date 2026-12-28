package com.litapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LitLanguage
import com.litapp.core.describeSearchSummary
import com.litapp.data.SavedSearch
import com.litapp.data.SearchPresetCodec
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SavedSearchesSheet(state: AppState, palette: Palette, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showSaveDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<SavedSearch?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedSearch?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.bg,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Saved searches",
                    color = palette.ink,
                    style = AppType.sectionTitle,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Done", color = palette.act, fontWeight = FontWeight.Bold)
                }
            }
            TextButton(
                onClick = {
                    state.clearSearchPresetMessage()
                    showSaveDialog = true
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save current search", color = palette.act, fontWeight = FontWeight.Bold)
            }
            state.searchPresetMessage?.let { message ->
                Text(
                    message,
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (state.savedSearches.isEmpty()) {
                Text(
                    "No saved searches yet. Save the current keywords, categories, tags and filters to reuse them later.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 440.dp).fillMaxWidth()) {
                    items(state.savedSearches, key = { it.id }) { saved ->
                        val payload = remember(saved.payload) { SearchPresetCodec.decode(saved.payload) }
                        val pinned = state.pinnedSavedSearchId == saved.id
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    saved.name,
                                    color = palette.ink,
                                    style = AppType.control,
                                    modifier = Modifier.weight(1f),
                                )
                                if (pinned) {
                                    Text(
                                        "Default preset",
                                        color = palette.acc,
                                        style = AppType.supporting,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Text(
                                payload?.let { describeSearchSummary(it.spec, it.languageId) }
                                    ?: "Saved search data could not be read.",
                                color = palette.mut,
                                style = AppType.supporting,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            Text(
                                payload?.let { LitLanguage.fromId(it.languageId).englishName } ?: "Unknown language",
                                color = palette.mut,
                                style = AppType.supporting,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                            ) {
                                FlowChip(
                                    label = "Apply",
                                    selected = false,
                                    accent = true,
                                    role = Role.Button,
                                    palette = palette,
                                    onClick = {
                                        scope.launch {
                                            if (state.applySavedSearch(saved.id)) onDismiss()
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    a11yLabel = "Apply ${saved.name}",
                                )
                                FlowChip(
                                    label = if (pinned) "Unpin default" else "Pin as default",
                                    selected = pinned,
                                    palette = palette,
                                    onClick = {
                                        scope.launch {
                                            state.pinSavedSearch(if (pinned) null else saved.id)
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    a11yLabel = if (pinned) "Unpin ${saved.name} as default preset" else "Pin ${saved.name} as default preset",
                                )
                                FlowChip(
                                    label = "Rename",
                                    selected = false,
                                    role = Role.Button,
                                    palette = palette,
                                    onClick = {
                                        state.clearSearchPresetMessage()
                                        renameTarget = saved
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    a11yLabel = "Rename ${saved.name}",
                                )
                                FlowChip(
                                    label = "Delete",
                                    selected = false,
                                    role = Role.Button,
                                    palette = palette,
                                    onClick = { deleteTarget = saved },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    a11yLabel = "Delete ${saved.name}",
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SavedSearchNameDialog(
            title = "Save current search",
            initialName = "",
            confirmLabel = "Save",
            palette = palette,
            error = state.searchPresetMessage,
            onDismiss = { showSaveDialog = false },
            onConfirm = { name ->
                scope.launch {
                    if (state.saveCurrentSearch(name)) showSaveDialog = false
                }
            },
        )
    }
    renameTarget?.let { target ->
        SavedSearchNameDialog(
            title = "Rename saved search",
            initialName = target.name,
            confirmLabel = "Rename",
            palette = palette,
            error = state.searchPresetMessage,
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                scope.launch {
                    if (state.renameSavedSearch(target.id, name)) renameTarget = null
                }
            },
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = {
                Text(
                    "Delete saved search?",
                    color = palette.ink,
                    style = AppType.storyTitle,
                )
            },
            text = {
                Text(
                    "\"${target.name}\" will be removed from this device.",
                    color = palette.mut,
                    style = AppType.body,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            state.deleteSavedSearch(target.id)
                            deleteTarget = null
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Delete", color = palette.acc, fontSize = 14.sp)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteTarget = null },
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
private fun SavedSearchNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    palette: Palette,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(title, color = palette.ink, style = AppType.storyTitle)
        },
        text = {
            Column {
                TonalField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "Search name",
                    palette = palette,
                    a11yLabel = "Saved search name",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onConfirm(name) }),
                    minHeight = 48.dp,
                )
                if (!error.isNullOrBlank()) {
                    Text(
                        error,
                        color = palette.acc,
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
                onClick = { onConfirm(name) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(confirmLabel, color = palette.act, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel", color = palette.mut, fontSize = 14.sp)
            }
        },
        containerColor = palette.panel,
        titleContentColor = palette.ink,
        textContentColor = palette.mut,
    )
}
