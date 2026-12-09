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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.Work
import kotlinx.coroutines.launch

/**
 * Route 21. The host supplies the wordmark bar and the bottom navigation, so
 * this composable starts at the page title. There is no download queue in this
 * build: "ready offline" means the work's text ships with the app.
 */
@Composable
fun DownloadsScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val stored = state.offline.filter { it.blockCount > 0 }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Downloads",
                color = palette.ink,
                fontSize = 36.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        item {
            Text(
                "This build has no download queue. Everything here is bundled with the app.",
                color = palette.acc,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.soft, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }

        item {
            Text(
                "In progress",
                color = palette.ink,
                fontSize = 26.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        item {
            Text(
                "Nothing is downloading. There is no network in this build.",
                color = palette.mut,
                fontSize = 15.sp,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        item {
            Text(
                "Ready offline",
                color = palette.ink,
                fontSize = 26.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        if (stored.isEmpty()) {
            item {
                Text("No work has stored text yet.", color = palette.mut, fontSize = 15.sp)
            }
        } else {
            items(stored, key = { it.id }) { work ->
                Column {
                    StoredRow(
                        work = work,
                        palette = palette,
                        onOpen = { scope.launch { state.openReader(work) } },
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
                }
            }
        }
    }
}

@Composable
private fun StoredRow(work: Work, palette: Palette, onOpen: () -> Unit) {
    val detail = storedDetail(work)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = "${work.title}. ${work.author}. $detail. Open."
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(
            coverKey = work.coverKey,
            title = work.title,
            category = work.category,
            surface = palette.bg,
            modifier = Modifier.width(48.dp).height(64.dp),
        )
        Column(modifier = Modifier.padding(start = 14.dp).weight(1f)) {
            Text(
                work.title,
                color = palette.ink,
                fontSize = 19.sp,
                fontFamily = FontFamily.Serif,
            )
            Text(work.author, color = palette.mut, fontSize = 14.sp)
            Text(
                detail,
                color = palette.mut,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
    }
}

/** The size of what is stored, plus the reading position when there is one. */
private fun storedDetail(work: Work): String {
    val chapters = if (work.chapterCount == 1L) "1 chapter" else "${work.chapterCount} chapters"
    val words = String.format(java.util.Locale.US, "%,d", work.wordCount)
    val size = "$chapters · $words words"
    return work.progressPercent?.let { "$size · $it% read" } ?: size
}
