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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.LocalList
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import kotlinx.coroutines.launch

private data class DeviceListBannerError(
    val message: String,
    val retry: (() -> Unit)? = null,
)

/**
 * Route 18. The host supplies the wordmark bar and the bottom navigation, so
 * this composable starts at the page title. Every list here is local to the
 * device: nothing on this screen reads or writes a site list or the account.
 */
@Composable
fun DeviceListsScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val motionEnabled = rememberMotionEnabled()
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<LocalList?>(null) }
    var deleting by remember { mutableStateOf<LocalList?>(null) }
    var addingTo by remember { mutableStateOf<LocalList?>(null) }
    // Set by a tap so its works are brought into view once the list loads.
    var reveal by remember { mutableStateOf<Long?>(null) }
    var openingListId by remember { mutableStateOf<Long?>(null) }
    var listError by remember { mutableStateOf<DeviceListBannerError?>(null) }
    var loadingLists by remember { mutableStateOf(true) }
    var retry by remember { mutableStateOf(0) }
    val selected = state.selectedList
    val visibleListItems = remember(state.listItems) { state.listItems.filterNot(Work::isDeferredMedia) }
    val loadingFailed = listError != null && state.lists.isEmpty()
    val placeholder = deviceListsPlaceholder(
        listCount = state.lists.size,
        hasSelectedList = selected != null,
        selectedItemsTotal = state.listItems.size,
        selectedItemsVisible = visibleListItems.size,
        loading = loadingLists || openingListId != null,
        loadFailed = loadingFailed,
    )

    LaunchedEffect(retry) {
        loadingLists = true
        listError = null
        try {
            state.refreshLists()
            listError = null
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            listError = DeviceListBannerError(deviceListFailureMessage(DeviceListFailureAction.Load)) { retry++ }
        } finally {
            loadingLists = false
        }
    }

    fun openList(list: LocalList) {
        if (openingListId != null) return
        openingListId = list.id
        scope.launch {
            try {
                state.openList(list)
                listError = null
                reveal = list.id
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                listError = DeviceListBannerError(deviceListFailureMessage(DeviceListFailureAction.Open)) {
                    openList(list)
                }
            } finally {
                openingListId = null
            }
        }
    }

    fun moveList(list: LocalList, position: Long) {
        scope.launch {
            try {
                state.moveList(list.id, position)
                listError = null
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                listError = DeviceListBannerError(deviceListFailureMessage(DeviceListFailureAction.Move)) {
                    moveList(list, position)
                }
            }
        }
    }

    fun removeWork(listId: Long, workId: String) {
        scope.launch {
            try {
                state.removeFromList(listId, workId)
                listError = null
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                listError = DeviceListBannerError(deviceListFailureMessage(DeviceListFailureAction.Remove)) {
                    removeWork(listId, workId)
                }
            }
        }
    }

    fun deleteList(list: LocalList) {
        scope.launch {
            try {
                state.deleteList(list.id)
                listError = null
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                listError = DeviceListBannerError(deviceListFailureMessage(DeviceListFailureAction.Delete)) {
                    deleteList(list)
                }
            }
        }
    }

    LaunchedEffect(reveal, selected?.id, motionEnabled) {
        val id = reveal ?: return@LaunchedEffect
        if (selected?.id != id) return@LaunchedEffect
        if (state.lists.any { it.id == id }) {
            if (motionEnabled) {
                listState.animateScrollToItem(3 + state.lists.size)
            } else {
                listState.scrollToItem(3 + state.lists.size)
            }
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
                SourceBadge("On this device", SourceKind.Local, palette)
                Text(
                    "Reading lists",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.padding(top = 4.dp).semantics { heading() },
                )
            }
        }

        item(key = "create") {
            CreateListButton(palette) { creating = true }
        }

        listError?.let { error ->
            item(key = "list-error") {
                AccentStatusBanner(
                    isChallenge = false,
                    title = "Reading lists",
                    body = error.message,
                    palette = palette,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    error.retry?.let { onRetry ->
                        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Retry", color = palette.act, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (openingListId != null) {
            item(key = "list-opening") {
                Text(
                    "Opening list…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }

        item(key = "lists-heading") {
            SectionHeading("Your lists", palette, Modifier.padding(top = 8.dp))
        }

        if (loadingLists && state.lists.isEmpty()) {
            item(key = "lists-loading") {
                Text(
                    "Loading reading lists…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }

        if (placeholder == DeviceListsPlaceholder.NoLists) {
            item(key = "no-lists") {
                EmptyStateIllustration(
                    icon = LitIcons.Bookmark,
                    title = "No reading lists yet",
                    body = "Create a local list to group works for your own reading. Local lists stay on this device and never change your account.",
                    palette = palette,
                    ctaLabel = "Create local list",
                    onCta = { creating = true },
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
                enabled = openingListId == null,
                palette = palette,
                onOpen = { openList(list) },
                onRename = { renaming = list },
                onMoveUp = {
                    state.lists.getOrNull(index - 1)?.let { above ->
                        moveList(list, above.position)
                    }
                },
                onMoveDown = {
                    state.lists.getOrNull(index + 1)?.let { below ->
                        moveList(list, below.position)
                    }
                },
                onDelete = { deleting = list },
            )
        }

        if (selected != null) {
            item(key = "selected-heading") {
                SectionHeading(selected.name, palette, Modifier.padding(top = 12.dp))
            }

            if (placeholder == DeviceListsPlaceholder.EmptySelectedList ||
                placeholder == DeviceListsPlaceholder.SelectedListNoStories
            ) {
                item(key = "empty-list") {
                    val noStories = placeholder == DeviceListsPlaceholder.SelectedListNoStories
                    EmptyStateIllustration(
                        icon = LitIcons.BookOpen,
                        title = if (noStories) "No stories in this list" else "This list is empty",
                        body = if (noStories) {
                            "This list only has entries that are not supported as stories in LitApp. Add a story from your library on this device."
                        } else {
                            "Add works from your library on this device to group them here. Nothing in this list changes your account."
                        },
                        palette = palette,
                        ctaLabel = "Add a work",
                        onCta = { addingTo = selected },
                    )
                }
            }

            val listInfoKey = StoryDisclosureState.listKey("DeviceList", "list:${selected.id}")
            item(key = "list-info-sync") {
                LaunchedEffect(listInfoKey, visibleListItems.map { it.id }) {
                    state.syncStoryInfo(listInfoKey, visibleListItems.map { it.id })
                }
            }
            items(visibleListItems, key = { it.id }) { work ->
                ListWorkRow(
                    work = work,
                    listName = selected.name,
                    palette = palette,
                    onOpen = { state.openDetails(work) },
                    synopsis = state.synopsisForWork(work),
                    primaryLabel = state.storyPrimaryLabel(work.id),
                    expanded = state.storyInfoOpen(listInfoKey, work.id),
                    onToggleInfo = { state.toggleStoryInfo(listInfoKey, work.id) },
                    onRemove = { removeWork(selected.id, work.id) },
                    tags = state.tagsForWork(work),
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
            palette = palette,
            onSubmit = { name ->
                try {
                    val saved = state.createList(name)
                    if (saved) listError = null
                    deviceListNameDialogMessage(
                        accepted = saved,
                        failed = false,
                        action = DeviceListFailureAction.Create,
                    )
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    deviceListNameDialogMessage(
                        accepted = false,
                        failed = true,
                        action = DeviceListFailureAction.Create,
                    )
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
            palette = palette,
            onSubmit = { name ->
                try {
                    val saved = state.renameList(list.id, name)
                    if (saved) listError = null
                    deviceListNameDialogMessage(
                        accepted = saved,
                        failed = false,
                        action = DeviceListFailureAction.Rename,
                    )
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    deviceListNameDialogMessage(
                        accepted = false,
                        failed = true,
                        action = DeviceListFailureAction.Rename,
                    )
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
                deleteList(list)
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
                    val added = state.addToList(list.id, workId)
                    listError = null
                    deviceListAddDialogMessage(added = added, failed = false)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    deviceListAddDialogMessage(added = false, failed = true)
                }
            },
            onDismiss = { addingTo = null },
        )
    }
}

@Composable
private fun CreateListButton(palette: Palette, onClick: () -> Unit) {
    AppButton(
        label = "Create local list",
        onClick = onClick,
        palette = palette,
        modifier = Modifier.fillMaxWidth(),
        style = AppButtonStyle.Primary,
        icon = Icons.Filled.Add,
    )
}

@Composable
private fun ListRow(
    list: LocalList,
    selected: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    palette: Palette,
    enabled: Boolean = true,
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
                    .clickable(enabled = enabled, role = Role.Button, onClick = onOpen)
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
                    Text(list.name, color = palette.ink, style = AppType.control)
                    Text(
                        count,
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
            }
            Box {
                IconButton(onClick = { menu = true }, enabled = enabled, modifier = Modifier.size(48.dp)) {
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
    synopsis: String? = null,
    primaryLabel: String = "Read",
    expanded: Boolean = false,
    onToggleInfo: (() -> Unit)? = null,
    tags: List<String> = emptyList(),
) {
    val density = LocalDensityTokens.current
    val showJacket = StoryRowDensityPolicy.usesJacket(density.density)
    val duration = StoryDurationPolicy.label(work.wordCount.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 0)
    val meta = StorySelectorPolicy.metaText(author = work.author, duration = duration, extraMetric = null)
    Column {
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
                    .clickable(role = Role.Button, onClick = onOpen)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${work.title} by ${work.author}. Open"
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
                if (onToggleInfo == null) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
                }
            }
            if (onToggleInfo != null) {
                StoryInfoButton(expanded = expanded, title = work.title, onClick = onToggleInfo, palette = palette)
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
        if (expanded && onToggleInfo != null) {
            StoryInfoPanel(
                category = work.category,
                duration = duration,
                synopsis = synopsis.orEmpty(),
                primaryLabel = primaryLabel,
                onPrimary = onOpen,
                onCollapse = onToggleInfo,
                palette = palette,
                tags = tags,
            )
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
    palette: Palette,
    body: String = "",
    onSubmit: suspend (String) -> String?,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val refuse = "Enter a name for the list."

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = {
            Text(title, color = palette.ink, style = AppType.storyTitle)
        },
        text = {
            Column {
                if (body.isNotBlank()) {
                    Text(body, color = palette.mut, style = AppType.body)
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = {
                        if (!submitting) {
                            draft = it
                            error = null
                        }
                    },
                    enabled = !submitting,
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
                onClick = {
                    val name = draft.trim()
                    if (name.isEmpty()) {
                        error = refuse
                    } else if (!submitting) {
                        submitting = true
                        scope.launch {
                            try {
                                val outcome = onSubmit(name)
                                if (outcome == null) onDismiss() else error = outcome
                            } finally {
                                submitting = false
                            }
                        }
                    }
                },
                enabled = !submitting,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(confirmLabel, color = if (submitting) palette.mut else palette.act, fontSize = 15.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting, modifier = Modifier.heightIn(min = 48.dp)) {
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
            Text("Delete ${list.name}?", color = palette.ink, style = AppType.storyTitle)
        },
        text = {
            Text(
                "Removes the list and its membership from this device. The works themselves stay in your library, and nothing on the website changes.",
                color = palette.mut,
                style = AppType.body,
            )
        },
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

@Composable
private fun AddWorkDialog(
    list: LocalList,
    works: List<Work>,
    memberIds: Set<String>,
    palette: Palette,
    onAdd: suspend (String) -> String?,
    onDismiss: () -> Unit,
) {
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add a work", color = palette.ink, style = AppType.storyTitle)
        },
        text = {
            Column {
                Text(
                    "Choose a work for this list.",
                    color = palette.mut,
                    style = AppType.body,
                )
                message?.let {
                    Text(
                        it,
                        color = palette.acc,
                        style = AppType.body,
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
                        style = AppType.body,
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
                                .clickable(role = Role.Button) {
                                    scope.launch {
                                        message = onAdd(work.id)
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
                                Text(work.title, color = palette.ink, style = AppType.storyTitle)
                                Text(work.author, color = palette.mut, style = AppType.supporting)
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
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Done", color = palette.act, fontSize = 15.sp)
            }
        },
        containerColor = palette.panel,
    )
}

private fun workCount(count: Long): String =
    if (count == 1L) "1 work" else "$count works"

internal enum class DeviceListFailureAction { Load, Open, Move, Remove, Create, Rename, Add, Delete }

internal fun deviceListFailureMessage(action: DeviceListFailureAction): String = when (action) {
    DeviceListFailureAction.Load -> "Couldn't load reading lists on this device."
    DeviceListFailureAction.Open -> "Couldn't open this reading list."
    DeviceListFailureAction.Move -> "Couldn't move the list."
    DeviceListFailureAction.Remove -> "Couldn't remove the work from this list."
    DeviceListFailureAction.Create -> "Couldn't create the list."
    DeviceListFailureAction.Rename -> "Couldn't rename the list."
    DeviceListFailureAction.Add -> "Couldn't add the work to this list."
    DeviceListFailureAction.Delete -> "Couldn't delete the list."
}

internal fun deviceListAddDialogMessage(added: Boolean, failed: Boolean): String? = when {
    failed -> deviceListFailureMessage(DeviceListFailureAction.Add)
    added -> null
    else -> "Already in this list."
}

internal fun deviceListNameDialogMessage(
    accepted: Boolean,
    failed: Boolean,
    action: DeviceListFailureAction,
): String? = when {
    failed -> deviceListFailureMessage(action)
    accepted -> null
    else -> deviceListFailureMessage(action)
}

internal enum class DeviceListsPlaceholder { NoLists, EmptySelectedList, SelectedListNoStories }

internal fun deviceListsPlaceholder(
    listCount: Int,
    hasSelectedList: Boolean,
    selectedItemsTotal: Int,
    selectedItemsVisible: Int,
    loading: Boolean,
    loadFailed: Boolean,
): DeviceListsPlaceholder? = when {
    loading || loadFailed -> null
    listCount <= 0 -> DeviceListsPlaceholder.NoLists
    !hasSelectedList || selectedItemsVisible > 0 -> null
    selectedItemsTotal > 0 -> DeviceListsPlaceholder.SelectedListNoStories
    else -> DeviceListsPlaceholder.EmptySelectedList
}
