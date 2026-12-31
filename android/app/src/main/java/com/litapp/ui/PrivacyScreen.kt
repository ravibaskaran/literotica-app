package com.litapp.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import com.litapp.data.BackupExportResult
import com.litapp.data.MAX_LOCAL_BACKUP_BYTES
import com.litapp.data.RestorePreview
import com.litapp.data.RestoreSummary
import com.litapp.data.StorageStats
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val BACKUP_METADATA_ONLY_COPY =
    "Backups include reading progress, history, bookmarks with bookmark notes, saved items, local lists, " +
        "and downloaded stories only when export is allowed for them. They don't include the reading queue, " +
        "saved searches or the default preset, discovery or hidden-story settings, reading insights, listening " +
        "timers, reader settings or presets, highlights or journal notes, credentials, tokens or sign-in details, " +
        "browser data, private member feeds, or anchor excerpts. Not all downloads are exportable."

internal const val BACKUP_EXPORT_POLICY_NOTE =
    BACKUP_METADATA_ONLY_COPY + " Restoring replaces these on this device; existing local downloads not in the file stay."

// The only failure texts readBoundedBackupText throws; anything else is provider or repo detail.
internal const val BACKUP_READ_FAILED_MESSAGE = "Could not read selected file."
internal const val BACKUP_TOO_LARGE_MESSAGE = "Backup file exceeds maximum size."
internal const val BACKUP_INVALID_FILE_MESSAGE = "Invalid or unsupported backup file. Current data is unchanged."
internal const val BACKUP_WRITE_FAILED_MESSAGE = "Could not write the backup file. The destination file may be incomplete."
internal const val BACKUP_RESTORE_FAILED_MESSAGE = "Restore failed. Existing local data was preserved."
internal const val BACKUP_CONFLICT_MESSAGE =
    "This backup conflicts with an existing local work. Current data is unchanged."
internal const val BACKUP_EXPORT_TOO_LARGE_MESSAGE =
    "Too much local metadata to export. Reduce bookmark notes or lists and try again."
internal const val BACKUP_EXPORT_FAILED_MESSAGE = "Could not prepare backup preview."

// Exact substrings the core error carries; matched so the raw text itself never reaches the screen.
private const val CORE_CONFLICT_TEXT = "conflicts with an existing local work"
private const val CORE_EXPORT_SIZE_LIMIT_TEXT = "local backup metadata exceeds size limit"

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
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var litxdbWithdrawOpen by remember { mutableStateOf(false) }

    // One load path for the first read and for Retry, so both report failure the same way.
    val loadStats: suspend () -> Boolean = {
        try {
            state.refreshStorageStats()
            false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            true
        }
    }
    LaunchedEffect(Unit) {
        failed = loadStats()
    }
    val stats = state.storageStats

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        val export = state.pendingBackupExport
        state.pendingBackupExport = null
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
                errorMessage = BACKUP_WRITE_FAILED_MESSAGE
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
                state.pendingBackupRestoreJson = json
                state.pendingBackupRestorePreview = preview
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                state.clearBackupRestore()
                errorMessage = backupPreviewErrorMessage(error)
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
            "Privacy & storage",
            color = palette.ink,
            style = AppType.screenTitle,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "Backup files stay where you save them.",
            color = palette.mut,
            style = AppType.body,
            modifier = Modifier.padding(top = 8.dp),
        )

        SectionHeading("Appearance", palette, Modifier.padding(top = 24.dp, bottom = 2.dp))
        InfoRow("App theme", themeName(state.themeMode), palette)
        Hairline(palette)
        InfoRow("Reader preferences", "Typeface, spacing and margins", palette)

        SectionHeading("On this device", palette, Modifier.padding(top = 24.dp, bottom = 2.dp))
        InfoRow("Storage", "Usage on this device", palette)
        when {
            failed -> Column(modifier = Modifier.padding(bottom = 4.dp)) {
                Note(
                    "The storage figures could not be read.",
                    palette,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                AppButton(
                    label = "Retry",
                    onClick = {
                        failed = false
                        scope.launch { failed = loadStats() }
                    },
                    palette = palette,
                    style = AppButtonStyle.Secondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            stats == null -> Note(
                "Reading storage figures…",
                palette,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            else -> StorageFigures(stats, palette)
        }

        SectionHeading("Backup & restore", palette, Modifier.padding(top = 24.dp, bottom = 2.dp))
        Note(
            BACKUP_EXPORT_POLICY_NOTE,
            palette,
        )
        Spacer(Modifier.height(10.dp))
        AppButton(
            label = if (busy) "Working…" else "Export backup",
            onClick = {
                if (busy) return@AppButton
                busy = true
                errorMessage = null
                statusMessage = null
                scope.launch {
                    try {
                        state.pendingBackupExport = state.exportLocalMetadataBackup()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        errorMessage = backupExportErrorMessage(error)
                    } finally {
                        busy = false
                    }
                }
            },
            palette = palette,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        AppButton(
            label = "Restore from file",
            onClick = {
                if (busy) return@AppButton
                errorMessage = null
                statusMessage = null
                openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            palette = palette,
            enabled = !busy,
            style = AppButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
        statusMessage?.let { msg ->
            Text(
                msg,
                color = palette.act,
                style = AppType.supporting,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        errorMessage?.let { msg ->
            Text(
                msg,
                color = palette.acc,
                style = AppType.supporting,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        SectionHeading("Privacy", palette, Modifier.padding(top = 24.dp, bottom = 2.dp))
        Note("Your library, reading positions and history stay on this device.", palette)
        Note("Choose Save my login on this device to stay signed in after a restart. Signing out keeps your library.", palette)

        SectionHeading("LitXDB search", palette, Modifier.padding(top = 24.dp, bottom = 2.dp))
        Note(
            "LitXDB 18+ confirmation: ${litxdbTermsStatusLabel(state.litxdbTermsStatus)}. " +
                "The confirmation stays on this device; LitXDB search uses it only after you choose that engine.",
            palette,
        )
        state.litxdbTermsMessage?.let { message ->
            Note(
                message,
                palette,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Spacer(Modifier.height(6.dp))
        AppButton(
            label = if (state.litxdbTermsStatus == com.litapp.litxdb.LitXdbTermsStatus.CONFIRMED) {
                "Withdraw 18+ confirmation"
            } else {
                "Review 18+ confirmation"
            },
            onClick = {
                if (state.litxdbTermsStatus == com.litapp.litxdb.LitXdbTermsStatus.CONFIRMED) {
                    litxdbWithdrawOpen = true
                } else {
                    state.requestLitxdbTermsPrompt()
                }
            },
            palette = palette,
            style = AppButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (litxdbWithdrawOpen) {
        LitxdbWithdrawConfirmDialog(
            palette = palette,
            onDismiss = { litxdbWithdrawOpen = false },
            onConfirm = {
                litxdbWithdrawOpen = false
                state.withdrawLitxdbTerms()
            },
        )
    }

    state.pendingBackupExport?.let { export ->
        val preview = export.preview
        AlertDialog(
            onDismissRequest = { state.pendingBackupExport = null },
            title = { Text("Export backup preview", color = palette.ink, style = AppType.storyTitle) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Included: ${preview.historyCount} history, ${preview.positionCount} positions, ${preview.bookmarkCount} bookmarks, ${preview.savedCount} saved, ${preview.listCount} lists (${preview.listItemCount} items).",
                        color = palette.ink,
                        style = AppType.body,
                    )
                    Text(
                        BACKUP_METADATA_ONLY_COPY,
                        color = palette.mut,
                        style = AppType.supporting,
                    )
                    Text(
                        backupExportExclusionDetail(export),
                        color = palette.mut,
                        style = AppType.supporting,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { exportDocumentLauncher.launch("litapp-backup.json") }) {
                    Text("Choose file", color = palette.act)
                }
            },
            dismissButton = {
                TextButton(onClick = { state.pendingBackupExport = null }) {
                    Text("Cancel", color = palette.mut)
                }
            },
            containerColor = palette.panel,
        )
    }

    val restorePreview = state.pendingBackupRestorePreview
    val restoreJson = state.pendingBackupRestoreJson
    if (restorePreview != null && restoreJson != null) {
        val p = restorePreview.preview
        AlertDialog(
            onDismissRequest = state::clearBackupRestore,
            title = { Text("Confirm restore", color = palette.ink, style = AppType.storyTitle) },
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
                        style = AppType.body,
                    )
                    Text(
                        "Backup contains: ${p.historyCount} history, ${p.positionCount} positions, ${p.bookmarkCount} bookmarks, ${p.savedCount} saved, ${p.listCount} lists. Downloaded story text: " +
                            if (p.storyTextIncluded) "${p.downloadedWorkCount} downloaded stories included from this file." else "none.",
                        color = palette.mut,
                        style = AppType.supporting,
                    )
                    if (restorePreview.unavailableWorks > 0) {
                        Text(
                            "${restorePreview.unavailableWorks} referenced stories are not stored locally and their metadata entries will be skipped.",
                            color = palette.acc,
                            style = AppType.supporting,
                        )
                    }
                    restoreSkippedDetail(restorePreview)?.let { skippedDetail ->
                        Text(
                            skippedDetail,
                            color = palette.acc,
                            style = AppType.supporting,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    state.clearBackupRestore()
                    busy = true
                    errorMessage = null
                    statusMessage = null
                    state.launchUiLoad {
                        try {
                            val summary = state.restoreLocalMetadataBackup(restoreJson)
                            statusMessage = buildRestoreDoneMessage(summary)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            errorMessage = backupRestoreErrorMessage()
                        } finally {
                            busy = false
                        }
                    }
                }) {
                    Text("Replace metadata & restore", color = palette.acc)
                }
            },
            dismissButton = {
                TextButton(onClick = state::clearBackupRestore) {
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
        ?: error(BACKUP_READ_FAILED_MESSAGE)
    stream.use { input ->
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            if (out.size() + read > MAX_LOCAL_BACKUP_BYTES) {
                error(BACKUP_TOO_LARGE_MESSAGE)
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
    val details = "(permission unknown or denied: ${export.excludedByPermission}, " +
        "count limit: ${export.excludedByCount}, " +
        "validation: ${export.excludedByValidation}, " +
        "size limit: ${export.excludedBySize})."
    if (!p.storyTextIncluded) {
        return if (excluded == 0) {
            "Downloaded story text: none included."
        } else {
            "Downloaded story text: none included; $excluded downloaded stories excluded $details"
        }
    }
    if (excluded == 0) {
        return "Downloaded stories: ${p.downloadedWorkCount} included, 0 excluded."
    }
    return "Downloaded stories: ${p.downloadedWorkCount} included, $excluded excluded $details"
}

internal fun buildExportDoneMessage(export: BackupExportResult): String {
    val p = export.preview
    val base = "Backup saved (${p.historyCount} history, ${p.positionCount} positions, ${p.bookmarkCount} bookmarks, ${p.listCount} lists)."
    return "$base ${backupExportExclusionDetail(export)}"
}

internal fun restoreScopeCopy(): String =
    "Restoring replaces reading progress, history, bookmarks and bookmark notes, saved items and local lists with the backup. " +
        "Existing local downloads not in the file stay on this device. If restore fails, existing data stays intact."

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

/**
 * Read failures keep their own copy, a core conflict gets its own, and everything else
 * (including provider and repo text) falls back, so raw internal messages never reach the screen.
 */
internal fun backupPreviewErrorMessage(error: Exception?): String {
    val message = error?.message
    return when {
        message == BACKUP_READ_FAILED_MESSAGE -> BACKUP_READ_FAILED_MESSAGE
        message == BACKUP_TOO_LARGE_MESSAGE -> BACKUP_TOO_LARGE_MESSAGE
        error is IOException -> BACKUP_READ_FAILED_MESSAGE
        message?.contains(CORE_CONFLICT_TEXT) == true -> BACKUP_CONFLICT_MESSAGE
        else -> BACKUP_INVALID_FILE_MESSAGE
    }
}

/** Native export refuses over-budget metadata; name that cause instead of a generic failure. */
internal fun backupExportErrorMessage(error: Exception?): String =
    if (error?.message?.contains(CORE_EXPORT_SIZE_LIMIT_TEXT) == true) {
        BACKUP_EXPORT_TOO_LARGE_MESSAGE
    } else {
        BACKUP_EXPORT_FAILED_MESSAGE
    }

internal fun backupRestoreErrorMessage(): String = BACKUP_RESTORE_FAILED_MESSAGE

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
        Text(title, color = palette.ink, style = AppType.control)
        Text(detail, color = palette.mut, style = AppType.supporting)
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
        Text(label, color = palette.mut, style = AppType.supporting)
        Text(
            value,
            color = palette.ink,
            style = AppType.control.copy(fontFeatureSettings = TABULAR_NUMS),
        )
    }
}

@Composable
private fun Note(text: String, palette: Palette, modifier: Modifier = Modifier) {
    Text(text, color = palette.mut, style = AppType.body, modifier = modifier.padding(vertical = 4.dp))
}
