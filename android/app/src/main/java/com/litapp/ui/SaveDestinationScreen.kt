package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.litapp.data.Work
import kotlinx.coroutines.launch

/**
 * Route 19, device half. A full screen, so the host owns navigation. The
 * destination and its ownership are named before the tap, and no site action is
 * offered without a site identity.
 */
@Composable
fun SaveDestinationScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val work = state.saveSheetWork ?: return
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val saved = state.isSaved(work)
    var memberListIds by remember(work.id) { mutableStateOf<Set<Long>>(emptySet()) }
    var browserNotice by remember(work.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(work.id, state.lists) {
        memberListIds = state.listIdsContaining(work.id)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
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
        SavedWorksRow(palette = palette, saved = saved, onToggle = {
            scope.launch { state.toggleSaved(work) }
        })
        Hairline(palette)
        if (state.lists.isEmpty()) {
            LocalListsEmptyRow(palette = palette, onOpenLists = { state.tab = Route.DeviceLists })
            Hairline(palette)
        } else {
            state.lists.forEach { list ->
                val inList = list.id in memberListIds
                LocalListRow(
                    list = list,
                    inList = inList,
                    palette = palette,
                    onToggle = {
                        scope.launch {
                            if (inList) state.removeFromList(list.id, work.id)
                            else state.addToList(list.id, work.id)
                            memberListIds = state.listIdsContaining(work.id)
                        }
                    },
                )
                Hairline(palette)
            }
        }

        Text(
            "On Literotica",
            color = palette.ink,
            fontSize = 26.sp,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.padding(top = 28.dp, bottom = 12.dp),
        )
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

        if (state.hasSiteIdentity(work)) {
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
            Text(
                "Opens the named page on literotica.com in your default browser. LitApp never writes to site lists.",
                color = palette.mut,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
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
private fun SavedWorksRow(palette: Palette, saved: Boolean, onToggle: () -> Unit) {
    val detail = if (saved) {
        "Saved on this device. This flag is private and never written to the website."
    } else {
        "Save a local flag. This does not download story text."
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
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
    onToggle: () -> Unit,
) {
    val detail = if (inList) "In this device list · tap to remove" else "Private on this device · tap to add"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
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
            .clickable(onClick = onOpenLists)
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
            .clickable(onClick = onClick)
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
