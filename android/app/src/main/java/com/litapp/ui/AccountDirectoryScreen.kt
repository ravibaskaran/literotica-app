package com.litapp.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.R
import com.litapp.account.DestinationKey
import com.litapp.account.DestinationRegistry

private val entries = DestinationRegistry.destinations.associateBy { it.key }

@Composable
internal fun AccountDirectoryScreen(palette: Palette) {
    var selection by rememberSaveable { mutableStateOf<String?>(null) }
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    fun select(key: DestinationKey) {
        selection = key.name.takeUnless { it == selection }
    }

    @Composable
    fun Entry(key: DestinationKey, explanation: String, label: String = entries.getValue(key).label) {
        AccountRow(label, explanation, palette) { select(key) }
        if (selection == key.name) {
            val destination = entries.getValue(key)
            FixtureNotice(destination.previewDetail, palette)
        }
    }

    @Composable
    fun Group(name: String, explanation: String, keys: List<DestinationKey>) {
        val expanded = group == name
        AccountRow(name, explanation, palette, external = false, expanded = expanded) {
            group = name.takeUnless { it == group }
            selection = null
        }
        if (expanded) {
            Column(Modifier.padding(start = 16.dp)) {
                keys.forEach { Entry(it, entries.getValue(it).breadcrumb.orEmpty()) }
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp)) {
        item {
            Text("LITEROTICA", color = palette.acc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            AccountHeading(stringResource(R.string.account_title), palette, 36)
            Spacer(Modifier.height(16.dp))
            val panel = entries.getValue(DestinationKey.CONTROL_PANEL)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                    .background(palette.act).clickable(role = Role.Button) { select(panel.key) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, null, Modifier.size(20.dp), palette.on)
                Text(panel.label, color = palette.on, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            }
            if (selection == panel.key.name) FixtureNotice(panel.previewDetail, palette)
            Entry(DestinationKey.SIGN_IN, stringResource(R.string.account_site_handling))
        }
        item {
            AccountHeading("Reader tools", palette)
            Entry(DestinationKey.MY_HOME, "Activity and new works")
            Entry(DestinationKey.LISTS, "Public favorites, Read Later and custom lists", "My Favorites and Lists")
            Entry(DestinationKey.FOLLOWING, "Following and followers")
        }
        item {
            AccountHeading("Manage", palette)
            Group("Author workspace", "Works, series, editors and contests", listOf(
                DestinationKey.WORKS, DestinationKey.MY_SERIES, DestinationKey.EDITORS, DestinationKey.CONTESTS,
            ))
            Group("Profile and options", "Member settings and sign-out", listOf(
                DestinationKey.MY_PROFILE, DestinationKey.OPTIONS, DestinationKey.TOY_STORE,
                DestinationKey.HELP, DestinationKey.LOGOUT,
            ))
            Text(stringResource(R.string.account_fixture_mode), color = palette.mut, fontSize = 13.sp,
                modifier = Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun AccountHeading(label: String, palette: Palette, size: Int = 24) {
    Text(label, color = palette.ink, fontSize = size.sp, fontFamily = FontFamily.Serif,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp).semantics { heading() })
}

@Composable
private fun AccountRow(
    label: String,
    explanation: String,
    palette: Palette,
    external: Boolean = true,
    expanded: Boolean? = null,
    onClick: () -> Unit,
) {
    val groupState = if (expanded == null) Modifier else Modifier.semantics {
        stateDescription = if (expanded) "Expanded" else "Collapsed"
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick)
            .then(groupState).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(explanation, color = palette.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp))
        }
        val icon = when {
            external -> Icons.AutoMirrored.Filled.ExitToApp
            expanded == true -> Icons.Filled.KeyboardArrowDown
            else -> Icons.AutoMirrored.Filled.KeyboardArrowRight
        }
        Icon(icon, null, Modifier.size(18.dp), palette.act)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
}

@Composable
private fun FixtureNotice(detail: String, palette: Palette) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)
        .background(palette.soft, RoundedCornerShape(10.dp)).padding(12.dp)
        .semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(stringResource(R.string.account_fixture_mode), color = palette.ink, fontSize = 14.sp)
        Text(detail, color = palette.ink, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
