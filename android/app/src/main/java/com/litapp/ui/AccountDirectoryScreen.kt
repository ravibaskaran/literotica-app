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
import com.litapp.account.AccountDirectoryContent
import com.litapp.account.AccountDirectoryRoute
import com.litapp.account.DestinationKey
import com.litapp.account.DestinationRegistry

private val entries = DestinationRegistry.destinations.associateBy { it.key }

/** Shared, fixture-only rendering for the seven native directory routes (29–35). */
@Composable
internal fun AccountDirectoryScreen(
    palette: Palette,
    onSignInPreview: (() -> Unit)? = null,
    onAccessPreview: (() -> Unit)? = null,
    route: AccountDirectoryRoute = AccountDirectoryRoute.ACCOUNT,
    onOpenDirectory: (AccountDirectoryRoute) -> Unit = {},
) {
    val page = AccountDirectoryContent.pages.getValue(route)
    var selection by rememberSaveable(route) { mutableStateOf<String?>(null) }
    val routeFor = when (route) {
        AccountDirectoryRoute.ACCOUNT -> mapOf(
            DestinationKey.MY_HOME to AccountDirectoryRoute.MEMBER_ACTIVITY,
            DestinationKey.MY_FAVORITES to AccountDirectoryRoute.MEMBER_LISTS,
            DestinationKey.WORKS to AccountDirectoryRoute.AUTHOR_WORKSPACE,
            DestinationKey.MY_PROFILE to AccountDirectoryRoute.MEMBER_SETTINGS,
        )
        AccountDirectoryRoute.AUTHOR_WORKSPACE -> mapOf(DestinationKey.WORKS to AccountDirectoryRoute.MANAGE_WORKS)
        else -> emptyMap()
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp),
    ) {
        item {
            if (route == AccountDirectoryRoute.MEMBER_ACTIVITY || route == AccountDirectoryRoute.MEMBER_LISTS) {
                Text("LITEROTICA ACCOUNT", color = palette.acc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            AccountHeading(page.title, palette, if (route == AccountDirectoryRoute.ACCOUNT) 36 else 36)
            if (page.note != null && route != AccountDirectoryRoute.MEMBER_LISTS &&
                route != AccountDirectoryRoute.AUTHOR_WORKSPACE) {
                Text(page.note, color = palette.mut, fontSize = 16.sp,
                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
            }
            if (route == AccountDirectoryRoute.ACCOUNT) {
                val panel = entries.getValue(DestinationKey.CONTROL_PANEL)
                PrimaryDirectoryAction(panel.label, palette) { selection = panel.key.name }
                if (selection == panel.key.name) FixtureNotice(panel.previewDetail, palette)
                DirectoryEntry(
                    DestinationKey.SIGN_IN,
                    stringResource(R.string.account_site_handling),
                    palette,
                    onClick = { onSignInPreview?.invoke() ?: run { selection = DestinationKey.SIGN_IN.name } },
                )
                Spacer(Modifier.height(12.dp))
            }
            if (route == AccountDirectoryRoute.MEMBER_LISTS) {
                Text(stringResource(R.string.account_favorites_public), color = palette.act,
                    fontWeight = FontWeight.Medium, fontSize = 16.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(10.dp)).background(palette.soft).padding(14.dp))
            }
            if (route == AccountDirectoryRoute.AUTHOR_WORKSPACE && page.primary != null) {
                PrimaryDirectoryAction("New work on Literotica", palette) { selection = page.primary.name }
                selection?.takeIf { it == page.primary.name }?.let {
                    FixtureNotice(entries.getValue(page.primary).previewDetail, palette)
                }
                page.note?.let { Text(it, color = palette.mut, fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 8.dp)) }
            }
        }

        page.sections.forEach { section ->
            item(key = "${route.name}-${section.title}") {
                AccountHeading(section.title, palette)
                if (route == AccountDirectoryRoute.MEMBER_LISTS && section.title == "Local library") {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text("On-device reading lists", color = palette.ink, fontSize = 16.sp,
                            fontWeight = FontWeight.Medium)
                        Text("Stored only on this device", color = palette.mut, fontSize = 13.sp,
                            modifier = Modifier.padding(top = 3.dp))
                        page.note?.let { Text(it, color = palette.mut, fontSize = 13.sp,
                            modifier = Modifier.padding(top = 3.dp)) }
                    }
                    Rule(palette)
                }
                section.rows.forEach { row ->
                    val destination = entries.getValue(row.key)
                    val explanation = if (route == AccountDirectoryRoute.MEMBER_LISTS && row.publicWarning) {
                        "Add, remove, sort or search works"
                    } else row.explanation
                    DirectoryEntry(
                        row.key,
                        explanation,
                        palette,
                        onClick = {
                            val destinationRoute = routeFor[row.key]
                            if (destinationRoute != null) onOpenDirectory(destinationRoute)
                            else selection = row.key.name.takeUnless { it == selection }
                        },
                        publicWarning = row.publicWarning && route == AccountDirectoryRoute.MEMBER_LISTS,
                    )
                    if (selection == row.key.name) FixtureNotice(destination.previewDetail, palette)
                }
            }
        }

        if (route == AccountDirectoryRoute.MANAGE_WORKS && page.primary != null) {
            item("${route.name}-primary") {
                PrimaryDirectoryAction("Open Works", palette) { selection = page.primary.name }
                selection?.takeIf { it == page.primary.name }?.let {
                    FixtureNotice(entries.getValue(page.primary).previewDetail, palette)
                }
                page.note?.let { Text(it, color = palette.mut, fontSize = 13.sp,
                    modifier = Modifier.padding(top = 10.dp)) }
            }
        }
        if (route == AccountDirectoryRoute.ACCOUNT) {
            item("fixture-footer") {
                Text(stringResource(R.string.account_fixture_mode), color = palette.mut, fontSize = 13.sp,
                    modifier = Modifier.padding(top = 12.dp))
                if (onAccessPreview != null) DirectoryRow(
                    "Try the browser handoff fixture", "Test verification and return without opening a site",
                    palette, external = false, onClick = onAccessPreview,
                )
            }
        }
        item("directory-bottom-space") { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AccountHeading(label: String, palette: Palette, size: Int = 24) {
    Text(label, color = palette.ink, fontSize = size.sp, fontFamily = FontFamily.Serif,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp).semantics { heading() })
}

@Composable
private fun DirectoryEntry(
    key: DestinationKey,
    explanation: String,
    palette: Palette,
    onClick: () -> Unit,
    publicWarning: Boolean = false,
) {
    val label = entries.getValue(key).label
    val details = if (publicWarning) stringResource(R.string.account_favorites_public) else explanation
    DirectoryRow(label, details, palette, onClick = onClick)
    Rule(palette)
}

@Composable
private fun DirectoryRow(
    label: String,
    explanation: String,
    palette: Palette,
    external: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(explanation, color = palette.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp))
        }
        Icon(if (external) Icons.AutoMirrored.Filled.ExitToApp else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            null, Modifier.size(18.dp), palette.act)
    }
}

@Composable
private fun PrimaryDirectoryAction(label: String, palette: Palette, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 10.dp, bottom = 12.dp)
            .clip(RoundedCornerShape(10.dp)).background(palette.act)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.ExitToApp, null, Modifier.size(20.dp), palette.on)
        Text(label, color = palette.on, fontWeight = FontWeight.Medium, fontSize = 16.sp)
    }
}

@Composable
private fun Rule(palette: Palette) {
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
