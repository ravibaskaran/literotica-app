package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.R
import com.litapp.account.BrowserDestination
import com.litapp.data.LocalList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Route 19, device half. A full screen, so the host owns navigation. The
 * destination and its ownership are named before the tap, and no site action is
 * offered without a site identity.
 */
@Composable
fun SaveDestinationScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val work = state.saveSheetWork ?: return
    val density = LocalDensityTokens.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val saved = state.isSaved(work)
    val revision = state.listsRevision
    var membership by remember(work.id) {
        mutableStateOf(
            SaveDestinationMembershipState(
                key = SaveDestinationMembershipPolicy.key(work.id, revision),
                loading = true,
            ),
        )
    }
    var membershipRetry by remember(work.id) { mutableStateOf(0) }
    var busyKey by remember(work.id) { mutableStateOf<String?>(null) }
    var feedback by remember(work.id) { mutableStateOf<SaveDestinationFeedback?>(null) }
    var browserNotice by remember(work.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(work.id, revision, membershipRetry) {
        val (loading, request) = SaveDestinationMembershipPolicy.beginLoad(membership, work.id, revision)
        membership = loading
        try {
            val ids = state.listIdsContaining(work.id, revision)
            membership = SaveDestinationMembershipPolicy.completeLoad(
                state = membership,
                request = request,
                liveWorkId = state.saveSheetWork?.id,
                liveRevision = state.listsRevision,
                result = ids,
            )
            if (ids == null) {
                // A stale read (revision moved) is rejected above; a null at the live
                // revision becomes a retryable error instead of an endless spinner.
                membership = SaveDestinationMembershipPolicy.failLoad(
                    state = membership,
                    request = request,
                    liveWorkId = state.saveSheetWork?.id,
                    liveRevision = state.listsRevision,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            membership = SaveDestinationMembershipPolicy.failLoad(
                state = membership,
                request = request,
                liveWorkId = state.saveSheetWork?.id,
                liveRevision = state.listsRevision,
            )
        }
    }
    val membershipError = SaveDestinationMembershipPolicy.errorFor(membership, work.id, revision)
    val memberListIds = SaveDestinationMembershipPolicy.memberListIdsFor(membership, work.id, revision)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = density.gutter, vertical = 16.dp),
    ) {
        Text(
            work.title.uppercase(),
            color = palette.acc,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
        )
        Text(
            "Save this work",
            color = palette.ink,
            fontSize = 36.sp,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.padding(top = 8.dp),
        )

        Text(
            "On this device",
            color = palette.ink,
            fontSize = 26.sp,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.padding(top = 28.dp, bottom = 4.dp),
        )
        SavedWorksRow(
            palette = palette,
            saved = saved,
            enabled = busyKey == null,
            onToggle = {
                if (busyKey == null) {
                    val target = SaveDestinationMembershipPolicy.savedTarget(saved)
                    busyKey = "saved"
                    feedback = null
                    scope.launch {
                        try {
                            val result = state.setSavedExplicit(work, target)
                            feedback = SaveDestinationMembershipPolicy.savedFeedback(result, target)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            feedback = SaveDestinationMembershipPolicy.savedFeedback(
                                SaveDestinationMutationResult.Failed(),
                                target,
                            )
                        } finally {
                            busyKey = null
                        }
                    }
                }
            },
        )
        Hairline(palette)
        when {
            membershipError != null -> {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        membershipError,
                        color = palette.acc,
                        style = AppType.supporting,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    AppButton(
                        label = "Retry",
                        onClick = {
                            membership = SaveDestinationMembershipPolicy.invalidate(
                                membership,
                                work.id,
                                state.listsRevision,
                            )
                            membershipRetry++
                        },
                        palette = palette,
                        style = AppButtonStyle.Secondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Hairline(palette)
            }
            memberListIds == null -> {
                Text(
                    "Checking device lists…",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                Hairline(palette)
            }
            state.lists.isEmpty() -> {
                LocalListsEmptyRow(palette = palette, onOpenLists = { state.tab = Route.DeviceLists })
                Hairline(palette)
            }
            else -> {
                state.lists.forEach { list ->
                    val inList = list.id in memberListIds
                    LocalListRow(
                        list = list,
                        inList = inList,
                        enabled = busyKey == null,
                        palette = palette,
                        onToggle = {
                            val target = SaveDestinationMembershipPolicy.listToggleTarget(
                                membership,
                                work.id,
                                state.listsRevision,
                                list.id,
                            )
                            if (busyKey == null && target != null) {
                                val listName = list.name
                                busyKey = "list:${list.id}"
                                feedback = null
                                scope.launch {
                                    try {
                                        val result = when (target) {
                                            SaveDestinationListTarget.Add ->
                                                state.addToListExplicit(list.id, work.id)
                                            SaveDestinationListTarget.Remove ->
                                                state.removeFromListExplicit(list.id, work.id)
                                        }
                                        feedback = SaveDestinationMembershipPolicy.listFeedback(result, listName, target)
                                        if (SaveDestinationMembershipPolicy.mutationCommitted(result)) {
                                            membership = SaveDestinationMembershipPolicy.invalidate(
                                                membership,
                                                work.id,
                                                state.listsRevision,
                                            )
                                            membershipRetry++
                                        }
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        feedback = SaveDestinationMembershipPolicy.listFeedback(
                                            SaveDestinationMutationResult.Failed(),
                                            listName,
                                            target,
                                        )
                                    } finally {
                                        busyKey = null
                                    }
                                }
                            }
                        },
                    )
                    Hairline(palette)
                }
            }
        }
        feedback?.let { message ->
            Column(modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    message.message,
                    color = palette.acc,
                    style = AppType.supporting,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                val retry = message.retry
                if (retry != null) {
                    AppButton(
                        label = "Retry",
                        onClick = {
                            if (busyKey == null) {
                                busyKey = if (retry == SaveDestinationRetry.SavedWorks) "retry:saved" else "retry:lists"
                                scope.launch {
                                    try {
                                        val refreshed = when (retry) {
                                            SaveDestinationRetry.SavedWorks -> state.refreshSavedWorks()
                                            SaveDestinationRetry.Lists -> {
                                                state.refreshLists()
                                                true
                                            }
                                        }
                                        if (refreshed) {
                                            feedback = null
                                            if (retry == SaveDestinationRetry.Lists) membershipRetry++
                                        }
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        // Keep the refresh failure visible so Retry can run again.
                                    } finally {
                                        busyKey = null
                                    }
                                }
                            }
                        },
                        palette = palette,
                        style = AppButtonStyle.Secondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        Text(
            "On Literotica",
            color = palette.ink,
            fontSize = 26.sp,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.padding(top = 28.dp, bottom = 12.dp),
        )
        if (state.hasSiteIdentity(work)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.soft, RoundedCornerShape(12.dp))
                    .padding(16.dp),
            ) {
                Text(
                    stringResource(R.string.account_favorites_public),
                    color = palette.act,
                    fontSize = 15.sp,
                )
            }
            val openFavoritesInBrowser = {
                browserNotice = if (openPinnedSiteBrowser(context, BrowserDestination.FavoriteStories.url)) {
                    null
                } else {
                    "Could not open a browser for literotica.com."
                }
            }
            val openListsInBrowser = {
                browserNotice = if (openPinnedSiteBrowser(context, BrowserDestination.Lists.url)) {
                    null
                } else {
                    "Could not open a browser for literotica.com."
                }
            }
            PublicRow("My Favorites", "Website page", palette, openFavoritesInBrowser)
            Hairline(palette)
            PublicRow("Read Later or custom list", "Website reading lists", palette, openListsInBrowser)
            Hairline(palette)
            browserNotice?.let {
                Text(
                    it,
                    color = palette.acc,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else {
            Text(
                "This work is not on Literotica, so there is no site list to add it to. My Favorites is managed in the browser.",
                color = palette.mut,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun SavedWorksRow(palette: Palette, saved: Boolean, enabled: Boolean = true, onToggle: () -> Unit) {
    val detail = if (saved) {
        "Saved on this device."
    } else {
        "Save a local flag. This does not download story text."
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onToggle)
            .semantics(mergeDescendants = true) {
                contentDescription = "Saved works. $detail ${if (saved) "Remove." else "Save."}"
            }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Saved works", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = palette.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(Icons.Filled.FavoriteBorder, contentDescription = null, tint = palette.act)
    }
}

@Composable
private fun LocalListRow(
    list: LocalList,
    inList: Boolean,
    palette: Palette,
    enabled: Boolean = true,
    onToggle: () -> Unit,
) {
    val detail = if (inList) "In this device list · tap to remove" else "Private on this device · tap to add"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onToggle)
            .semantics(mergeDescendants = true) {
                contentDescription = "${list.name}. $detail"
            }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(list.name, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = palette.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(
            if (inList) Icons.Filled.Check else Icons.AutoMirrored.Filled.List,
            contentDescription = null,
            tint = if (inList) palette.act else palette.mut,
        )
    }
}

@Composable
private fun LocalListsEmptyRow(palette: Palette, onOpenLists: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onOpenLists)
            .semantics(mergeDescendants = true) {
                contentDescription = "Choose a local list. No device lists yet. Open Device lists."
            }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Choose a local list", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("No device lists yet · tap to create one", color = palette.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = palette.mut)
    }
}

@Composable
private fun PublicRow(title: String, detail: String, palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "$title. $detail."
            }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = palette.mut, fontSize = 13.sp)
        }
        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = palette.act)
    }
}
