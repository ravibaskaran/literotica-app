package com.litapp.ui

import com.litapp.data.BackupExportResult
import com.litapp.data.BackupPreview
import com.litapp.data.MAX_LOCAL_BACKUP_BYTES
import com.litapp.data.MAX_LOCAL_BACKUP_DOWNLOADED_WORKS
import org.junit.Assert.assertEquals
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
    fun legacyTotalWithoutBreakdownStillShowsExcluded() {
        val detail = backupExportExclusionDetail(
            export(included = 1, excluded = 2),
        )
        assertTrue(detail.contains("Downloaded stories: 1 included, 2 excluded"))
        assertTrue(detail.contains("permission unknown or denied: 0"))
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
}
