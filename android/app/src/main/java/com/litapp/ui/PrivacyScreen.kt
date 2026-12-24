package com.litapp.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.BackupExportResult
import com.litapp.data.MAX_LOCAL_BACKUP_BYTES
import com.litapp.data.MAX_LOCAL_BACKUP_DOWNLOADED_WORKS
import com.litapp.data.RestorePreview
import com.litapp.data.RestoreSummary
import com.litapp.data.StorageStats
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val BACKUP_EXPORT_POLICY_NOTE =
    "Export or restore reading history, positions, bookmarks, notes, saved items, and local lists. " +
        "This build has no approved independent export-permission mechanism, so downloaded story text is excluded from backups; " +
        "download eligibility alone never grants export permission. Missing or denied permission, the " +
        "$MAX_LOCAL_BACKUP_DOWNLOADED_WORKS-story count limit, failed validation, and the 16 MiB size limit exclude story text " +
        "while keeping reading metadata. Restoring replaces reading metadata and adds downloaded stories from the file, while " +
        "downloaded stories already on this device that are not in the file stay on this device. Account passwords, tokens, " +
        "private feeds, and anchor excerpts are never exported."

/**
 * Route 28, Privacy and storage. Reports what this device keeps and how much
 * space it uses, and provides explicit file-picker Backup & restore (RR-06).
 */
@Composable
fun PrivacyScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<BackupExportResult?>(null) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var pendingRestorePreview by remember { mutableStateOf<RestorePreview?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        failed = runCatching { state.refreshStorageStats() }.isFailure
    }
    val stats = state.storageStats

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        val export = pendingExport
        pendingExport = null
        if (uri == null || export == null) {
            statusMessage = backupCancelledMessage(isExport = true)
            return@rememberLauncherForActivityResult
        }
        busy = true
        errorMessage = null
        statusMessage = null
        scope.launch {
            try {
                writeTextToUri(context, uri, export.backupJson)
                statusMessage = buildExportDoneMessage(export)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                errorMessage = "Could not write the backup file. Existing data is unchanged."
            } finally {
                busy = false
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) {
            statusMessage = backupCancelledMessage(isExport = false)
            return@rememberLauncherForActivityResult
        }
        busy = true
        errorMessage = null
        statusMessage = null
        scope.launch {
            try {
                val json = readBoundedBackupText(context, uri)
                val preview = state.previewLocalMetadataRestore(json)
                pendingRestoreJson = json
                pendingRestorePreview = preview
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                pendingRestoreJson = null
                pendingRestorePreview = null
                errorMessage = error.message?.takeIf { it.isNotBlank() }
                    ?: "Invalid or unsupported backup file. Current data is unchanged."
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Text(
            "Changing a local preference never edits your site profile. Backup files stay where you save them.",
            color = palette.mut,
            fontSize = 14.sp,
        )

        SectionTitle("Appearance", palette)
        InfoRow("App theme", themeName(state.themeMode), palette)
        Hairline(palette)
        InfoRow("Reader preferences", "Typeface, spacing and margins", palette)

        SectionTitle("On this device", palette)
        InfoRow("Reading history", "Clear from the History screen", palette)
        Hairline(palette)
        InfoRow("Storage", "Usage on this device", palette)
        when {
            failed -> Note("The storage figures could not be read.", palette)
            stats == null -> Note(
                "Reading storage figures…",
                palette,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            else -> StorageFigures(stats, palette)
        }
        Hairline(palette)
        InfoRow("Clear history", "Review before removing history, on the History screen", palette)
        Note(
            "Backup includes history, reading positions, bookmarks, notes, saved items and local lists. " +
                "The reading queue, saved-search presets and exclusions, derived suggestions, cache and app preferences are not included.",
            palette,
        )

        SectionTitle("Backup & restore", palette)
        Note(
            BACKUP_EXPORT_POLICY_NOTE,
            palette,
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                if (busy) return@Button
                busy = true
                errorMessage = null
                statusMessage = null
                scope.launch {
                    try {
                        pendingExport = state.exportLocalMetadataBackup()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        errorMessage = "Could not prepare backup preview."
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
        ) {
            Text(if (busy) "Working…" else "Export backup", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                if (busy) return@OutlinedButton
                errorMessage = null
                statusMessage = null
                openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Restore from file", color = palette.act, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        statusMessage?.let { msg ->
            Text(
                msg,
                color = palette.act,
                fontSize = 14.sp,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        errorMessage?.let { msg ->
            Text(
                msg,
                color = palette.acc,
                fontSize = 14.sp,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        SectionTitle("Privacy", palette)
        Note("Works, reading positions, bookmarks, saved works and history stay in this app's own database on this device.", palette)
        Note("Passwords are never written to disk. Session tokens use OS-encrypted storage when signed in.", palette)
        Note("Signing out never erases your local Library, history, bookmarks, or backups.", palette)
    }

    pendingExport?.let { export ->
        val preview = export.preview
        AlertDialog(
            onDismissRequest = { pendingExport = null },
            title = { Text("Export backup preview", color = palette.ink) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Included: ${preview.historyCount} history, ${preview.positionCount} positions, ${preview.bookmarkCount} bookmarks, ${preview.savedCount} saved, ${preview.listCount} lists (${preview.listItemCount} items). Downloaded story text: " +
                            if (preview.storyTextIncluded) {
                                "${preview.downloadedWorkCount} downloaded stories included."
                            } else {
                                "excluded in this build."
                            },
                        color = palette.ink,
                        fontSize = 14.sp,
                    )
                    Text(
                        "Excluded: account credentials, tokens, private member feeds, and anchor excerpts. Download text is included only with explicit export permission for that saved copy; download eligibility alone, missing or denied permission, failed validation, the $MAX_LOCAL_BACKUP_DOWNLOADED_WORKS-story count limit, or the 16 MiB size limit exclude story text. Reading metadata stays included, and downloaded stories already on this device that are not in this file stay on the device after restore.",
                        color = palette.mut,
                        fontSize = 13.sp,
                    )
                    Text(
                        backupExportExclusionDetail(export),
                        color = palette.mut,
                        fontSize = 13.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { exportDocumentLauncher.launch("litapp-backup.json") }) {
                    Text("Choose file", color = palette.act)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExport = null }) {
                    Text("Cancel", color = palette.mut)
                }
            },
            containerColor = palette.panel,
        )
    }

    val restorePreview = pendingRestorePreview
    val restoreJson = pendingRestoreJson
    if (restorePreview != null && restoreJson != null) {
        val p = restorePreview.preview
        AlertDialog(
            onDismissRequest = {
                pendingRestorePreview = null
                pendingRestoreJson = null
            },
            title = { Text("Confirm restore", color = palette.ink) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        restoreScopeCopy(),
                        color = palette.ink,
                        fontSize = 14.sp,
                    )
                    Text(
                        "Backup contains: ${p.historyCount} history, ${p.positionCount} positions, ${p.bookmarkCount} bookmarks, ${p.savedCount} saved, ${p.listCount} lists. Downloaded story text: " +
                            if (p.storyTextIncluded) "${p.downloadedWorkCount} downloaded stories included." else "not included (metadata only).",
                        color = palette.mut,
                        fontSize = 13.sp,
                    )
                    if (restorePreview.unavailableWorks > 0) {
                        Text(
                            "${restorePreview.unavailableWorks} referenced stories are not stored locally and their metadata entries will be skipped.",
                            color = palette.acc,
                            fontSize = 13.sp,
                        )
                    }
                    restoreSkippedDetail(restorePreview)?.let { skippedDetail ->
                        Text(
                            skippedDetail,
                            color = palette.acc,
                            fontSize = 13.sp,
                        )
                    }
                    if (!p.storyTextIncluded) {
                        Text(
                            "This backup contains metadata only (no downloaded story text).",
                            color = palette.mut,
                            fontSize = 13.sp,
                        )
                    } else {
                        Text(
                            "Restored downloaded stories stay readable on this device, but their text is not exported again until this device records its own explicit export permission.",
                            color = palette.mut,
                            fontSize = 13.sp,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestorePreview = null
                    pendingRestoreJson = null
                    busy = true
                    errorMessage = null
                    statusMessage = null
                    scope.launch {
                        try {
                            val summary = state.restoreLocalMetadataBackup(restoreJson)
                            statusMessage = buildRestoreDoneMessage(summary)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            errorMessage = error.message?.takeIf { it.isNotBlank() }
                                ?: "Restore failed. Existing local data was preserved."
                        } finally {
                            busy = false
                        }
                    }
                }) {
                    Text("Replace metadata & restore", color = palette.acc)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingRestorePreview = null
                    pendingRestoreJson = null
                }) {
                    Text("Cancel", color = palette.mut)
                }
            },
            containerColor = palette.panel,
        )
    }
}

private suspend fun writeTextToUri(context: Context, uri: Uri, text: String) = withContext(Dispatchers.IO) {
    val stream = context.contentResolver.openOutputStream(uri, "wt")
        ?: error("could not open destination file")
    stream.use { out ->
        out.write(text.toByteArray(Charsets.UTF_8))
        out.flush()
    }
}

private suspend fun readBoundedBackupText(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    val stream = context.contentResolver.openInputStream(uri)
        ?: error("Could not read selected file.")
    stream.use { input ->
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            if (out.size() + read > MAX_LOCAL_BACKUP_BYTES) {
                error("Backup file exceeds maximum size.")
            }
            out.write(buffer, 0, read)
        }
        out.toString(Charsets.UTF_8.name())
    }
}

internal fun backupCancelledMessage(isExport: Boolean): String =
    if (isExport) "Export cancelled." else "Restore cancelled."

internal fun backupExportExclusionDetail(export: BackupExportResult): String {
    val p = export.preview
    val breakdown = export.excludedByPermission + export.excludedByCount +
        export.excludedByValidation + export.excludedBySize
    val excluded = maxOf(export.excludedDownloadedWorks, breakdown)
    if (excluded == 0) {
        return "Downloaded stories: ${p.downloadedWorkCount} included, 0 excluded."
    }
    return "Downloaded stories: ${p.downloadedWorkCount} included, $excluded excluded " +
        "(permission unknown or denied: ${export.excludedByPermission}, " +
        "count limit: ${export.excludedByCount}, " +
        "validation: ${export.excludedByValidation}, " +
        "size limit: ${export.excludedBySize})."
}

private fun buildExportDoneMessage(export: BackupExportResult): String {
    val p = export.preview
    val base = "Backup saved (${p.historyCount} history, ${p.positionCount} positions, ${p.bookmarkCount} bookmarks, ${p.listCount} lists, ${p.downloadedWorkCount} downloaded stories)."
    return "$base ${backupExportExclusionDetail(export)}"
}

internal fun restoreScopeCopy(): String =
    "Restoring replaces current local history, positions, bookmarks, saved flags, and local lists with the backup. Downloaded story text is not included in this build; downloaded stories already on this device stay on this device. If restore fails, existing data stays intact."

internal fun restoreSkippedDetail(preview: RestorePreview): String? {
    val parts = buildList {
        if (preview.skippedHistoryCount > 0) add("${preview.skippedHistoryCount} history")
        if (preview.skippedPositionCount > 0) add("${preview.skippedPositionCount} positions")
        if (preview.skippedBookmarkCount > 0) add("${preview.skippedBookmarkCount} bookmarks")
        if (preview.skippedSavedCount > 0) add("${preview.skippedSavedCount} saved")
        if (preview.skippedListItemCount > 0) add("${preview.skippedListItemCount} list items")
    }
    return if (parts.isEmpty()) null else "Skipped entries that refer to unavailable works: ${parts.joinToString(", ")}."
}

internal fun buildRestoreDoneMessage(summary: RestoreSummary): String {
    val base = "Restored ${summary.restoredHistoryCount} history, ${summary.restoredPositionCount} positions, ${summary.restoredBookmarkCount} bookmarks, ${summary.restoredListCount} lists, ${summary.restoredDownloadedWorkCount} downloaded stories."
    val withKept = if (summary.keptLocalDownloadedWorkCount > 0) {
        "$base Kept ${summary.keptLocalDownloadedWorkCount} existing downloaded stories on this device that were not in the backup."
    } else base
    return if (summary.unavailableWorks > 0) {
        "$withKept Skipped entries for ${summary.unavailableWorks} unavailable stories."
    } else withKept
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
private fun Note(text: String, palette: Palette, modifier: Modifier = Modifier) {
    Text(text, color = palette.mut, fontSize = 14.sp, modifier = modifier.padding(vertical = 4.dp))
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
