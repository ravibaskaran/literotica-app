package com.litapp.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.LocalList
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import kotlinx.coroutines.launch

/**
 * Route 18. The host supplies the wordmark bar and the bottom navigation, so
 * this composable starts at the page title. Every list here is local to the
 * device: nothing on this screen reads or writes a site list or the account.
 */
@Composable
fun DeviceListsScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<LocalList?>(null) }
    var deleting by remember { mutableStateOf<LocalList?>(null) }
    var addingTo by remember { mutableStateOf<LocalList?>(null) }
    // Set by a tap so its works are brought into view once the list loads.
    var reveal by remember { mutableStateOf<Long?>(null) }
    var listError by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    val selected = state.selectedList
    val visibleListItems = remember(state.listItems) { state.listItems.filterNot(Work::isDeferredMedia) }

    LaunchedEffect(retry) {
        listError = null
        try {
            state.refreshLists()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            listError = "Couldn't load reading lists on this device."
        }
    }

    LaunchedEffect(reveal, selected?.id) {
        val id = reveal ?: return@LaunchedEffect
        if (selected?.id != id) return@LaunchedEffect
        if (state.lists.any { it.id == id }) {
            listState.animateScrollToItem(3 + state.lists.size)
            reveal = null
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().padding(horizontal = LocalDensityTokens.current.gutter),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "head") {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    "ON THIS DEVICE",
                    color = palette.acc,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                )
                Text(
                    "Reading lists",
                    color = palette.ink,
                    fontSize = 36.sp,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        item(key = "create") {
            CreateListButton(palette) { creating = true }
        }

        listError?.let { message ->
            item(key = "list-error") {
                AccentStatusBanner(
                    isChallenge = false,
                    title = "Reading lists",
                    body = message,
                    palette = palette,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    TextButton(onClick = { retry++ }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Retry", color = palette.act, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item(key = "lists-heading") { SectionHeading("Your lists", palette) }

        if (state.lists.isEmpty()) {
            item(key = "no-lists") {
                Text(
                    "No lists on this device yet. Create one to group works for your own reading. Local lists never change your account.",
                    color = palette.mut,
                    fontSize = 15.sp,
                )
            }
        }

        items(state.lists, key = { it.id }) { list ->
            val index = state.lists.indexOfFirst { it.id == list.id }
            ListRow(
                list = list,
                selected = selected?.id == list.id,
                canMoveUp = index > 0,
                canMoveDown = index >= 0 && index < state.lists.lastIndex,
                palette = palette,
                onOpen = {
                    reveal = list.id
                    scope.launch { state.openList(list) }
                },
                onRename = { renaming = list },
                onMoveUp = {
                    state.lists.getOrNull(index - 1)?.let { above ->
                        scope.launch { state.moveList(list.id, above.position) }
                    }
                },
                onMoveDown = {
                    state.lists.getOrNull(index + 1)?.let { below ->
                        scope.launch { state.moveList(list.id, below.position) }
                    }
                },
                onDelete = { deleting = list },
            )
        }

        if (selected != null) {
            item(key = "selected-heading") {
                SectionHeading(selected.name, palette, top = 12)
            }

            if (visibleListItems.isEmpty()) {
                item(key = "empty-list") {
                    Text(
                        if (state.listItems.isEmpty()) {
                            "This list has no works yet. Add one below to keep it here on this device."
                        } else {
                            "This list has no story entries in this release view. Its other saved works remain on this device."
                        },
                        color = palette.mut,
                        fontSize = 15.sp,
                    )
                }
            }

            items(visibleListItems, key = { it.id }) { work ->
                ListWorkRow(
                    work = work,
                    listName = selected.name,
                    palette = palette,
                    onOpen = { state.openDetails(work) },
                    onRemove = {
                    scope.launch {
                        try {
                            state.removeFromList(selected.id, work.id)
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            listError = "Couldn't remove the work from this list."
                        }
                    }
                },
                )
            }

            item(key = "add-work") {
                AddWorkRow(palette, selected.name) { addingTo = selected }
            }
        }
    }

    if (creating) {
        NameDialog(
            title = "Create local list",
            confirmLabel = "Create",
            initial = "",
            body = "Lists stay on this device. Your account and the website are unchanged.",
            palette = palette,
            onSubmit = { name ->
                try {
                    state.createList(name)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    listError = "Couldn't create the list."
                    false
                }
            },
            onDismiss = { creating = false },
        )
    }

    renaming?.let { list ->
        NameDialog(
            title = "Rename list",
            confirmLabel = "Save",
            initial = list.name,
            body = "The list and its works stay on this device.",
            palette = palette,
            onSubmit = { name ->
                try {
                    state.renameList(list.id, name)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    listError = "Couldn't rename the list."
                    false
                }
            },
            onDismiss = { renaming = null },
        )
    }

    deleting?.let { list ->
        DeleteListDialog(
            list = list,
            palette = palette,
            onConfirm = {
                scope.launch {
                    try {
                        state.deleteList(list.id)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        listError = "Couldn't delete the list."
                    }
                }
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }

    addingTo?.let { list ->
        AddWorkDialog(
            list = list,
            works = state.works.filterNot(Work::isDeferredMedia),
            memberIds = state.listItems.map { it.id }.toSet(),
            palette = palette,
            onAdd = { workId ->
                try {
                    state.addToList(list.id, workId)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    listError = "Couldn't add the work to this list."
                    false
                }
            },
            onDismiss = { addingTo = null },
        )
    }
}

@Composable
private fun SectionHeading(text: String, palette: Palette, top: Int = 8) {
    Text(
        text,
        color = palette.ink,
        fontSize = 26.sp,
        fontFamily = FontFamily.Serif,
        modifier = Modifier.padding(top = top.dp),
    )
}

@Composable
private fun CreateListButton(palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(palette.act, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Create local list" }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Filled.Add,
            contentDescription = null,
            tint = palette.on,
            modifier = Modifier.size(20.dp),
        )
        Text(
            "Create local list",
            color = palette.on,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

@Composable
private fun ListRow(
    list: LocalList,
    selected: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    palette: Palette,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val count = workCount(list.itemCount)

    Column {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 60.dp)
                    .clickable(onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${list.name}. $count. ${if (selected) "Selected" else "Open"}"
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .height(30.dp)
                        .background(
                            ChickletPalettes.spineColorForKey(list.name, LocalIsDarkTheme.current),
                            RoundedCornerShape(3.dp),
                        ),
                )
                Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(
                        list.name,
                        color = palette.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(count, color = palette.mut, fontSize = 13.5.sp)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "List actions for ${list.name}",
                        tint = palette.mut,
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    MenuAction("Rename", true, palette.ink, palette) {
                        menu = false
                        onRename()
                    }
                    MenuAction("Move up", canMoveUp, palette.ink, palette) {
                        menu = false
                        onMoveUp()
                    }
                    MenuAction("Move down", canMoveDown, palette.ink, palette) {
                        menu = false
                        onMoveDown()
                    }
                    MenuAction("Delete", true, palette.acc, palette) {
                        menu = false
                        onDelete()
                    }
                }
            }
        }
        Hairline(palette)
    }
}

@Composable
private fun MenuAction(
    label: String,
    enabled: Boolean,
    color: Color,
    palette: Palette,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(label, color = if (enabled) color else palette.mut, fontSize = 15.sp)
        },
        onClick = onClick,
        enabled = enabled,
    )
}

@Composable
private fun ListWorkRow(
    work: Work,
    listName: String,
    palette: Palette,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .clickable(onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${work.title} by ${work.author}. Open"
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Jacket(
                    coverKey = work.coverKey,
                    title = work.title,
                    category = work.category,
                    surface = palette.bg,
                    modifier = Modifier.width(44.dp).height(56.dp),
                )
                Column(modifier = Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(
                        work.title,
                        color = palette.ink,
                        fontSize = 21.sp,
                        fontFamily = FontFamily.Serif,
                    )
                    Text(work.author, color = palette.mut, fontSize = 15.sp)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Remove ${work.title} from $listName",
                    tint = palette.mut,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Hairline(palette)
    }
}

@Composable
private fun AddWorkRow(palette: Palette, listName: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(palette.soft, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Add a work to $listName" }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Add,
            contentDescription = null,
            tint = palette.act,
            modifier = Modifier.size(20.dp),
        )
        Text(
            "Add a work",
            color = palette.act,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}


@Composable
private fun NameDialog(
    title: String,
    confirmLabel: String,
    initial: String,
    body: String,
    palette: Palette,
    onSubmit: suspend (String) -> Boolean,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val refuse = "Enter a name for the list."

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(title, color = palette.ink, fontSize = 20.sp, fontFamily = FontFamily.Serif)
        },
        text = {
            Column {
                Text(body, color = palette.mut, fontSize = 14.sp)
                OutlinedTextField(
                    value = draft,
                    onValueChange = {
                        draft = it
                        error = null
                    },
                    label = { Text("List name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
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
                error?.let {
                    Text(
                        it,
                        color = palette.acc,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val name = draft.trim()
                if (name.isEmpty()) {
                    error = refuse
                } else {
                    scope.launch {
                        if (onSubmit(name)) onDismiss() else error = refuse
                    }
                }
            }) {
                Text(confirmLabel, color = palette.act, fontSize = 15.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.mut, fontSize = 15.sp)
            }
        },
        containerColor = palette.panel,
    )
}

@Composable
private fun DeleteListDialog(
    list: LocalList,
    palette: Palette,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Delete ${list.name}?", color = palette.ink, fontSize = 20.sp, fontFamily = FontFamily.Serif)
        },
        text = {
            Text(
                "Removes the list and its membership from this device. The works themselves stay in your library, and nothing on the website changes.",
                color = palette.mut,
                fontSize = 14.sp,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = palette.acc, fontSize = 15.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.mut, fontSize = 15.sp)
            }
        },
        containerColor = palette.panel,
    )
}

@Composable
private fun AddWorkDialog(
    list: LocalList,
    works: List<Work>,
    memberIds: Set<String>,
    palette: Palette,
    onAdd: suspend (String) -> Boolean,
    onDismiss: () -> Unit,
) {
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add a work", color = palette.ink, fontSize = 20.sp, fontFamily = FontFamily.Serif)
        },
        text = {
            Column {
                Text(
                    "Choose a work for this list. The work itself is unchanged.",
                    color = palette.mut,
                    fontSize = 14.sp,
                )
                message?.let {
                    Text(
                        it,
                        color = palette.acc,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (works.isEmpty()) {
                    Text(
                        "No works are stored on this device.",
                        color = palette.mut,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp),
                ) {
                    works.forEach { work ->
                        val added = work.id in memberIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable {
                                    scope.launch {
                                        message = if (onAdd(work.id)) null else "Already in this list"
                                    }
                                }
                                .semantics(mergeDescendants = true) {
                                    contentDescription = if (added) {
                                        "${work.title} by ${work.author}. Already in this list."
                                    } else {
                                        "${work.title} by ${work.author}. Add to ${list.name}."
                                    }
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    work.title,
                                    color = palette.ink,
                                    fontSize = 16.sp,
                                    fontFamily = FontFamily.Serif,
                                )
                                Text(work.author, color = palette.mut, fontSize = 13.sp)
                            }
                            if (added) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = palette.act,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = palette.act, fontSize = 15.sp)
            }
        },
        containerColor = palette.panel,
    )
}

private fun workCount(count: Long): String =
    if (count == 1L) "1 work" else "$count works"
