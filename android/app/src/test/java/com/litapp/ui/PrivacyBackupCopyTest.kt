package com.litapp.ui

import com.litapp.data.BackupExportResult
import com.litapp.data.BackupPreview
import com.litapp.data.RestorePreview
import com.litapp.data.MAX_LOCAL_BACKUP_BYTES
import com.litapp.data.MAX_LOCAL_BACKUP_DOWNLOADED_WORKS
import com.litapp.data.RestoreSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyBackupCopyTest {
    private fun preview(downloadedWorkCount: Int = 0) = BackupPreview(
        version = 2,
        historyCount = 1,
        positionCount = 1,
        bookmarkCount = 2,
        savedCount = 1,
        listCount = 1,
        listItemCount = 1,
        downloadedWorkCount = downloadedWorkCount,
        storyTextIncluded = downloadedWorkCount > 0,
        accountDataIncluded = false,
        anchorExcerptIncluded = false,
    )

    private fun export(
        included: Int = 0,
        excluded: Int = 0,
        byPermission: Int = 0,
        byCount: Int = 0,
        byValidation: Int = 0,
        bySize: Int = 0,
    ) = BackupExportResult(
        backupJson = "{}",
        preview = preview(included),
        excludedDownloadedWorks = excluded,
        excludedByPermission = byPermission,
        excludedByCount = byCount,
        excludedByValidation = byValidation,
        excludedBySize = bySize,
    )

    @Test
    fun exclusionDetailReportsZeroWhenNothingExcluded() {
        assertEquals(
            "Downloaded stories: 2 included, 0 excluded.",
            backupExportExclusionDetail(export(included = 2)),
        )
    }

    @Test
    fun exclusionDetailSeparatesPermissionCountValidationAndSize() {
        val detail = backupExportExclusionDetail(
            export(
                included = 3,
                excluded = 6,
                byPermission = 2,
                byCount = 1,
                byValidation = 2,
                bySize = 1,
            ),
        )
        assertTrue(detail.contains("Downloaded stories: 3 included, 6 excluded"))
        assertTrue(detail.contains("permission unknown or denied: 2"))
        assertTrue(detail.contains("count limit: 1"))
        assertTrue(detail.contains("validation: 2"))
        assertTrue(detail.contains("size limit: 1"))
    }

    @Test
    fun metadataOnlyExportNeverClaimsDownloadedTextIsIncluded() {
        val metadataOnly = BackupExportResult(
            backupJson = "{}",
            preview = BackupPreview(
                version = 2,
                historyCount = 1,
                positionCount = 1,
                bookmarkCount = 2,
                savedCount = 1,
                listCount = 1,
                listItemCount = 1,
                downloadedWorkCount = 2,
                storyTextIncluded = false,
                accountDataIncluded = false,
                anchorExcerptIncluded = false,
            ),
            excludedDownloadedWorks = 2,
            excludedByPermission = 2,
            excludedByCount = 0,
            excludedByValidation = 0,
            excludedBySize = 0,
        )
        assertEquals(
            "Downloaded story text: none included.",
            backupExportExclusionDetail(metadataOnly.copy(excludedDownloadedWorks = 0, excludedByPermission = 0)),
        )
        val detail = backupExportExclusionDetail(metadataOnly)
        assertFalse(detail.contains("included,"))
        assertTrue(detail.contains("Downloaded story text: none included; 2 downloaded stories excluded"))
    }

    @Test
    fun legacyTotalWithoutBreakdownStillShowsExcluded() {
        val detail = backupExportExclusionDetail(
            export(included = 1, excluded = 2),
        )
        assertTrue(detail.contains("Downloaded stories: 1 included, 2 excluded"))
        assertTrue(detail.contains("permission unknown or denied: 0"))
    }

    @Test
    fun exportPolicyStatesTextIsExcludedWithoutApprovedIndependentPermission() {
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains("no approved independent export-permission mechanism"))
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains("downloaded story text and story prose are excluded"))
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains("download eligibility alone never grants export permission"))
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains("512-story count limit"))
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains("16 MiB size limit"))
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains("Version 1 and version 2 backup files are accepted"))
    }

    @Test
    fun metadataOnlyScopeIsSharedByPolicyNoteAndRestoreCopy() {
        assertTrue(BACKUP_METADATA_ONLY_COPY.contains("library and reading metadata only"))
        assertTrue(BACKUP_METADATA_ONLY_COPY.contains("downloaded story text and story prose are excluded"))
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains(BACKUP_METADATA_ONLY_COPY))
        assertTrue(restoreScopeCopy().contains(BACKUP_METADATA_ONLY_COPY))
        assertTrue(restoreScopeCopy().contains("imported text never grants export permission"))
        assertTrue(restoreScopeCopy().contains("restored for reading on this device only"))
        assertTrue(restoreScopeCopy().contains("Downloaded stories already on this device stay on this device"))
    }

    @Test
    fun backupLimitConstantsRemainPinned() {
        assertEquals(16 * 1024 * 1024, MAX_LOCAL_BACKUP_BYTES)
        assertEquals(512, MAX_LOCAL_BACKUP_DOWNLOADED_WORKS)
    }

    @Test
    fun cancelledPickerReportsCancelledWithoutReplacingData() {
        assertEquals("Export cancelled.", backupCancelledMessage(isExport = true))
        assertEquals("Restore cancelled.", backupCancelledMessage(isExport = false))
    }

    private fun restoreSummary(
        downloaded: Int = 0,
        keptLocal: Int = 0,
        unavailable: Int = 0,
    ) = RestoreSummary(
        version = 2,
        restoredHistoryCount = 1,
        restoredPositionCount = 1,
        restoredBookmarkCount = 2,
        restoredSavedCount = 1,
        restoredListCount = 1,
        restoredListItemCount = 1,
        restoredDownloadedWorkCount = downloaded,
        keptLocalDownloadedWorkCount = keptLocal,
        unavailableWorks = unavailable,
        skippedHistoryCount = 0,
        skippedPositionCount = 0,
        skippedBookmarkCount = 0,
        skippedSavedCount = 0,
        skippedListItemCount = 0,
        storyTextIncluded = downloaded > 0,
        accountDataIncluded = false,
        anchorExcerptIncluded = false,
    )

    @Test
    fun restoreScopeCopySaysMetadataIsReplacedAndLocalDownloadsStay() {
        val copy = restoreScopeCopy()
        assertTrue(copy.contains("replaces current local history"))
        assertTrue(copy.contains("stay on this device"))
        assertTrue(copy.contains("Version 1 and version 2 backup files are accepted"))
    }

    @Test
    fun restoreDoneMessageReportsKeptLocalDownloads() {
        val message = buildRestoreDoneMessage(restoreSummary(keptLocal = 2))
        assertTrue(message.contains("Kept 2 existing downloaded stories"))
    }

    @Test
    fun restoreDoneMessageOmitsKeptSentenceWhenNone() {
        val message = buildRestoreDoneMessage(restoreSummary())
        assertFalse(message.contains("Kept "))
    }

    @Test
    fun restoreSkippedDetailReportsSkippedEntriesBeforeConfirmation() {
        val skipped = RestorePreview(
            preview = preview(),
            availableWorks = 1,
            unavailableWorks = 2,
            skippedHistoryCount = 1,
            skippedPositionCount = 2,
            skippedBookmarkCount = 0,
            skippedSavedCount = 3,
            skippedListItemCount = 4,
        )
        val detail = restoreSkippedDetail(skipped)
        assertTrue(detail != null && detail.contains("1 history"))
        assertTrue(detail != null && detail.contains("2 positions"))
        assertTrue(detail != null && detail.contains("3 saved"))
        assertTrue(detail != null && detail.contains("4 list items"))
        assertFalse(detail!!.contains("bookmarks"))
        assertTrue(
            restoreSkippedDetail(
                skipped.copy(
                    skippedHistoryCount = 0,
                    skippedPositionCount = 0,
                    skippedSavedCount = 0,
                    skippedListItemCount = 0,
                ),
            ) == null,
        )
    }
}
