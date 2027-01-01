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
import androidx.core.net.toUri
import com.litapp.data.BackupExportResult
import com.litapp.data.MAX_LOCAL_BACKUP_BYTES
import com.litapp.data.RestorePreview
import com.litapp.data.RestoreSummary
import com.litapp.data.StorageStats
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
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
internal const val BACKUP_WRITE_INTERRUPTED_MESSAGE =
    "Export was interrupted. The destination file may be incomplete."
// Only a read-back proves the copy; a written file the provider will not return is not verified.
internal const val BACKUP_WRITE_UNVERIFIED_MESSAGE =
    "Backup written, but the file could not be read back to verify it."
internal const val BACKUP_PREVIEW_CHANGED_MESSAGE =
    "Local data changed since the preview. Review it again before saving."
internal const val BACKUP_RETRY_NOTE =
    "Retry save writes to the same destination using your current local data."
internal const val RESTORE_REFRESH_FAILED_MESSAGE =
    "Restore finished, but this screen could not reload your data. Your restored data is saved; retry the refresh to show it."
internal const val LITXDB_WITHDRAWAL_NOT_SAVED_LABEL = "withdrawal not saved"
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
    // Reading the chosen file is short and harmless to repeat, so it stays here. The write
    // itself runs on AppState, where rotation and navigation cannot cancel or duplicate it.
    var readingRestoreFile by remember { mutableStateOf(false) }
    var litxdbWithdrawOpen by remember { mutableStateOf(false) }
    val busy = state.backupOperationBusy || readingRestoreFile
    val statusMessage = state.backupStatusMessage
    val errorMessage = state.backupErrorMessage
    val appContext = context.applicationContext
    val backupSink = remember(appContext) { SafBackupByteSink(appContext) }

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
        if (state.backupOperationBusy) return@rememberLauncherForActivityResult
        if (uri == null) {
            state.cancelBackupExport()
            return@rememberLauncherForActivityResult
        }
        // AppState re-exports and compares with the staged preview before it opens the
        // destination, so a permission, revision or metadata change cannot export stale text.
        state.startBackupExportWrite(uri.toString(), backupSink)
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) {
            state.backupStatusMessage = backupCancelledMessage(isExport = false)
            return@rememberLauncherForActivityResult
        }
        readingRestoreFile = true
        state.backupErrorMessage = null
        state.backupStatusMessage = null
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
                state.backupErrorMessage = backupPreviewErrorMessage(error)
            } finally {
                readingRestoreFile = false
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
                state.requestBackupExportPreview()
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
                state.backupErrorMessage = null
                state.backupStatusMessage = null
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
        if (state.backupWriteRetry != null) {
            AppButton(
                label = "Retry save",
                onClick = {
                    if (busy) return@AppButton
                    state.retryBackupWrite(backupSink)
                },
                palette = palette,
                style = AppButtonStyle.Secondary,
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
            Note(BACKUP_RETRY_NOTE, palette)
        }
        if (state.backupRestoreRefreshFailed) {
            Note(
                RESTORE_REFRESH_FAILED_MESSAGE,
                palette,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            AppButton(
                label = "Retry refresh",
                onClick = { state.launchUiLoad { retryBackupRestoreRefresh() } },
                palette = palette,
                style = AppButtonStyle.Secondary,
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }

        SectionHeading("Privacy", palette, Modifier.padding(top = 24.dp, bottom = 2.dp))
        Note("Your library, reading positions and history stay on this device.", palette)
        Note(
            "Choose Keep me signed in on this device while your session is valid. If it expires, you can use your password manager or sign in again. Signing out keeps your library.",
            palette,
        )

        SectionHeading("LitXDB search", palette, Modifier.padding(top = 24.dp, bottom = 2.dp))
        val litxdbStatusText = if (state.litxdbWithdrawalFailed) {
            LITXDB_WITHDRAWAL_NOT_SAVED_LABEL
        } else {
            litxdbTermsStatusLabel(state.litxdbTermsStatus)
        }
        Note(
            "LitXDB 18+ confirmation: $litxdbStatusText. " +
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
            label = when {
                state.litxdbWithdrawalFailed -> "Retry withdrawal"
                state.litxdbTermsStatus == com.litapp.litxdb.LitXdbTermsStatus.CONFIRMED -> "Withdraw 18+ confirmation"
                else -> "Review 18+ confirmation"
            },
            onClick = {
                when {
                    state.litxdbWithdrawalFailed -> state.withdrawLitxdbTerms()
                    state.litxdbTermsStatus == com.litapp.litxdb.LitXdbTermsStatus.CONFIRMED -> litxdbWithdrawOpen = true
                    else -> state.requestLitxdbTermsPrompt()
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
            onDismissRequest = { state.cancelBackupExport() },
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
                TextButton(onClick = {
                    if (state.backupOperationBusy) return@TextButton
                    exportDocumentLauncher.launch("litapp-backup.json")
                }) {
                    Text("Choose file", color = palette.act)
                }
            },
            dismissButton = {
                TextButton(onClick = { state.cancelBackupExport() }) {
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
                    if (state.backupOperationBusy) return@TextButton
                    // Runs on AppState: the busy flag and the messages survive rotation while
                    // the core restore commits under NonCancellable.
                    state.startBackupRestore(restoreJson)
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

/**
 * Android side of the export write, created from the application context so it outlives the
 * screen; AppState runs the call, which is what keeps a rotation from cancelling it.
 *
 * shortcut: SAF has no atomic replace. The provider truncates when the output stream opens,
 * so a write that dies midway leaves a partial file, which the outcome reports as such.
 * Upgrade path: a sibling temp document plus provider replace, if SAF ever offers one.
 */
private class SafBackupByteSink(context: Context) : BackupByteSink {
    private val resolver = context.contentResolver

    override suspend fun write(payload: ByteArray, destinationUri: String): BackupWriteOutcome =
        withContext(Dispatchers.IO) {
            val uri = destinationUri.toUri()
            writeBackupPayload(
                payload = payload,
                openOutput = {
                    resolver.openOutputStream(uri, "wt")
                        ?: throw IOException("could not open destination file")
                },
                openVerifyInput = {
                    resolver.openInputStream(uri)
                        ?: throw IOException("could not read destination file")
                },
                isCancelled = { !isActive },
            )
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

/**
 * Says exactly what the device can prove: a read-back comparison is "verified", a written
 * file the provider will not return is not, and neither claims an atomic replacement.
 */
internal fun buildExportDoneMessage(export: BackupExportResult, verified: Boolean): String {
    val p = export.preview
    val counts = "(${p.historyCount} history, ${p.positionCount} positions, ${p.bookmarkCount} bookmarks, ${p.listCount} lists)."
    val base = if (verified) {
        "Backup saved and verified $counts"
    } else {
        "$BACKUP_WRITE_UNVERIFIED_MESSAGE $counts"
    }
    return "$base ${backupExportExclusionDetail(export)}"
}

/** What the Privacy screen should say after one write attempt, and whether it can be retried. */
internal data class BackupWriteFeedback(
    val statusMessage: String?,
    val errorMessage: String?,
    val keepRetry: Boolean,
)

/** One honest line per outcome; a failed, interrupted or unverified write never reads as saved. */
internal fun backupWriteFeedback(
    outcome: BackupWriteOutcome,
    export: BackupExportResult,
): BackupWriteFeedback = when (outcome) {
    is BackupWriteOutcome.Verified -> BackupWriteFeedback(
        statusMessage = buildExportDoneMessage(export, verified = true),
        errorMessage = null,
        keepRetry = false,
    )
    is BackupWriteOutcome.WrittenUnverified -> BackupWriteFeedback(
        statusMessage = buildExportDoneMessage(export, verified = false),
        errorMessage = null,
        keepRetry = false,
    )
    is BackupWriteOutcome.Failed -> BackupWriteFeedback(
        statusMessage = null,
        errorMessage = BACKUP_WRITE_FAILED_MESSAGE,
        keepRetry = true,
    )
    is BackupWriteOutcome.Cancelled -> if (outcome.destinationOpened) {
        BackupWriteFeedback(
            statusMessage = null,
            errorMessage = BACKUP_WRITE_INTERRUPTED_MESSAGE,
            keepRetry = true,
        )
    } else {
        BackupWriteFeedback(
            statusMessage = backupCancelledMessage(isExport = true),
            errorMessage = null,
            keepRetry = false,
        )
    }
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
