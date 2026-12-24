package com.litapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.litapp.core.helpDirectory

private fun helpLinkIcon(title: String): ImageVector = when (title) {
    "Series Directory", "Print Books" -> LitIcons.BookOpen
    "Story Comments Hub" -> LitIcons.Bookmark
    "Themed Contests & Archives (2001–present)", "Official Monthly Awards Series" -> LitIcons.Trophy
    "FAQ" -> Icons.Filled.Info
    "Writer's Resources" -> Icons.Filled.Edit
    "Report a Problem" -> Icons.Filled.Warning
    else -> LitIcons.Lock
}

@Composable
internal fun HelpAndEditorialScreen(palette: Palette) {
    val context = LocalContext.current
    val density = LocalDensityTokens.current
    var browserError by remember { mutableStateOf(false) }
    val directory = remember { helpDirectory() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)) {
                FieldLabel("Help & archives", palette)
                Text(
                    "Help & Archives",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.padding(top = 4.dp),
                )
                SourceBadge(
                    text = "Literotica website",
                    kind = SourceKind.Website,
                    palette = palette,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "Reference pages that live on Literotica. Each opens in your browser; LitApp does not scrape these pages.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (browserError) {
                    AccentStatusBanner(
                        isChallenge = false,
                        title = "Couldn’t open browser",
                        body = "No browser could open Literotica. Check your default browser and retry.",
                        palette = palette,
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
        directory.forEach { group ->
            item {
                SectionHeading(
                    group.title,
                    palette,
                    modifier = Modifier.padding(top = density.sectionGap, bottom = 8.dp),
                )
            }
            item {
                GroupedCard(palette = palette) {
                    group.links.forEachIndexed { idx, link ->
                        GroupedRow(
                            title = link.title,
                            subtitle = link.subtitle,
                            icon = helpLinkIcon(link.title),
                            palette = palette,
                            showDivider = idx != group.links.lastIndex,
                            onClick = { browserError = !openPinnedSiteBrowser(context, link.url) },
                        )
                    }
                }
            }
        }
        item {
            Text(
                "These sections are browser-only because Literotica does not expose public JSON for them. LitApp never scrapes HTML.",
                color = palette.mut,
                style = AppType.supporting,
                modifier = Modifier.padding(top = density.sectionGap, bottom = 24.dp),
            )
        }
    }
}
