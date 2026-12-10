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
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.R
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
    val saved = state.isSaved(work)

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
        LocalListRow(palette)
        Hairline(palette)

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
            PublicRow("My Favorites", "Public · open on website", palette)
            Hairline(palette)
            PublicRow("Read Later or custom list", "Review list privacy on website", palette)
            Hairline(palette)
            Text(
                "This build does not open site pages from here.",
                color = palette.mut,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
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
        "Saved on this device · private, never written to the website"
    } else {
        "Private · available offline"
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
private fun LocalListRow(palette: Palette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Choose a local list. Local lists are not part of this build."
            }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Choose a local list", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("Local lists are not part of this build", color = palette.mut, fontSize = 13.sp)
        }
        Icon(Icons.Filled.List, contentDescription = null, tint = palette.mut)
    }
}

@Composable
private fun PublicRow(title: String, detail: String, palette: Palette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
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
        Icon(Icons.Filled.ExitToApp, contentDescription = null, tint = palette.mut)
    }
}

@Composable
private fun Hairline(palette: Palette) {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
}
