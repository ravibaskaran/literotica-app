package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.StorageStats

/**
 * Route 28, Privacy and storage. Reports what this device keeps and how much
 * space it uses. Clearing history belongs to the History screen, so this screen
 * carries no destructive control.
 */
@Composable
fun PrivacyScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        failed = runCatching { state.refreshStorageStats() }.isFailure
    }
    val stats = state.storageStats

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        // The route title comes from the app header, so the screen starts with
        // the baseline's explanatory line rather than a second heading.
        Text(
            "Changing a local preference never edits the member profile. Clearing history has a separate confirmation.",
            color = palette.mut,
            fontSize = 14.sp,
        )

        SectionTitle("Appearance", palette)
        InfoRow("App theme", themeName(state.themeMode), palette)
        Hairline(palette)
        InfoRow("Reader preferences", "Typeface, spacing and margins", palette)

        SectionTitle("On this device", palette)
        InfoRow("Reading history", "Enabled", palette)
        Hairline(palette)
        InfoRow("Download on Wi-Fi", "Not part of this build", palette)
        Hairline(palette)
        InfoRow("Storage", "Usage on this device", palette)
        when {
            failed -> Note("The storage figures could not be read.", palette)
            stats == null -> Note("Reading storage figures.", palette)
            else -> StorageFigures(stats, palette)
        }
        Hairline(palette)
        InfoRow("Clear history", "Review before removing history, on the History screen", palette)

        SectionTitle("Privacy", palette)
        Note("Works, reading positions, bookmarks, saved works and history stay in this app's own database on this device.", palette)
        Note("The app stores no credentials, cookies or account data.", palette)
        Note("Sign-in and account management happen on Literotica in your browser.", palette)
    }
}

private fun themeName(mode: ThemeMode): String = when (mode) {
    ThemeMode.System -> "System"
    ThemeMode.Light -> "Light"
    ThemeMode.Dark -> "Dark"
}

/** Kilobytes below one megabyte, one decimal above, in integer arithmetic. */
private fun formatSize(bytes: Long): String {
    if (bytes < 1_048_576L) return "${(bytes + 512L) / 1024L} KB"
    val tenths = (bytes * 10L + 524_288L) / 1_048_576L
    return "${tenths / 10L}.${tenths % 10L} MB"
}

@Composable
private fun StorageFigures(stats: StorageStats, palette: Palette) {
    StatRow("Works", stats.works.toString(), palette)
    StatRow("Paragraphs", stats.blocks.toString(), palette)
    StatRow("Bookmarks", stats.bookmarks.toString(), palette)
    StatRow("Saved works", stats.savedWorks.toString(), palette)
    StatRow("History entries", stats.historyEntries.toString(), palette)
    StatRow("Reading positions", stats.positions.toString(), palette)
    StatRow("Database size", formatSize(stats.dbBytes), palette)
}

/** A title and one detail line, read as a single item. */
@Composable
private fun InfoRow(title: String, detail: String, palette: Palette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(title, color = palette.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(detail, color = palette.mut, fontSize = 15.sp)
    }
}

/** A label with its figure on the right, read as a single item. */
@Composable
private fun StatRow(label: String, value: String, palette: Palette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = palette.mut, fontSize = 15.sp)
        Text(value, color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Note(text: String, palette: Palette) {
    Text(text, color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(vertical = 4.dp))
}

@Composable
private fun SectionTitle(text: String, palette: Palette) {
    Text(
        text,
        color = palette.ink,
        fontSize = 26.sp,
        fontFamily = FontFamily.Serif,
        modifier = Modifier
            .padding(top = 24.dp, bottom = 2.dp)
            .semantics { heading() },
    )
}

@Composable
private fun Hairline(palette: Palette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.rule),
    )
}
