package com.litapp.ui

import com.litapp.data.BackupExportResult
import com.litapp.data.BackupPreview
import com.litapp.data.RestorePreview
import com.litapp.data.MAX_LOCAL_BACKUP_BYTES
import com.litapp.data.MAX_LOCAL_BACKUP_DOWNLOADED_WORKS
import com.litapp.data.RestoreSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun exportPolicyStatesTextAndSignInDetailsAreExcluded() {
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains(BACKUP_METADATA_ONLY_COPY))
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains("Restoring replaces"))
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains("existing local downloads not in the file stay"))
    }

    @Test
    fun metadataOnlyScopeIsSharedByPolicyNoteAndRestoreCopy() {
        listOf("reading progress", "history", "bookmarks", "notes", "saved items", "local lists").forEach { item ->
            assertTrue("missing $item", BACKUP_METADATA_ONLY_COPY.contains(item))
        }
        assertTrue(BACKUP_METADATA_ONLY_COPY.contains("bookmark notes"))
        assertTrue(BACKUP_METADATA_ONLY_COPY.contains("downloaded stories only when export is allowed"))
        assertTrue(restoreScopeCopy().contains("replaces reading progress"))
        assertTrue(restoreScopeCopy().contains("bookmark notes"))
        assertTrue(restoreScopeCopy().contains("stay on this device"))
        assertTrue(restoreScopeCopy().contains("If restore fails"))
    }

    @Test
    fun backupScopeCopyEnumeratesIncludedAndExcludedLocalData() {
        val included = listOf(
            "reading progress", "history", "bookmarks", "bookmark notes", "saved items", "local lists",
            "downloaded stories",
        )
        val excluded = listOf(
            "reading queue", "saved searches", "default preset", "discovery", "hidden-story settings",
            "reading insights", "timers", "reader settings", "presets", "highlights", "journal notes",
            "credentials", "tokens", "sign-in details", "browser data", "private member feeds", "anchor excerpts",
        )
        for (item in included) {
            assertTrue("missing included item: $item", BACKUP_METADATA_ONLY_COPY.contains(item))
        }
        for (item in excluded) {
            assertTrue("missing excluded item: $item", BACKUP_METADATA_ONLY_COPY.contains(item))
        }
        assertFalse(BACKUP_METADATA_ONLY_COPY.contains("story text is excluded"))
    }

    @Test
    fun exportDoneMessageReportsActualDownloadedTextInclusion() {
        val included = buildExportDoneMessage(export(included = 2), verified = true)
        assertTrue(included.contains("Backup saved and verified"))
        assertTrue(included.contains("Downloaded stories: 2 included, 0 excluded."))
        assertFalse(included.contains("Metadata only"))
        assertFalse(included.contains("story text is excluded"))
    }

    @Test
    fun unverifiedExportSaysWrittenButNotVerifiedAndNeverSaysSaved() {
        val unverified = buildExportDoneMessage(export(included = 2), verified = false)
        assertTrue(unverified.contains("could not be read back"))
        assertFalse(unverified.contains("Backup saved"))
        assertFalse(unverified.contains("verified ("))
        assertEquals(BACKUP_WRITE_UNVERIFIED_MESSAGE, unverified.substringBefore(" ("))
        // The counts and exclusion detail still reach the user either way.
        assertTrue(unverified.contains("Downloaded stories: 2 included, 0 excluded."))
    }

    @Test
    fun verifiedExportIsTheOnlyMessageThatClaimsVerification() {
        val verified = buildExportDoneMessage(export(), verified = true)
        assertTrue(verified.startsWith("Backup saved and verified ("))
        assertFalse(verified.contains("could not be read back"))
    }

    @Test
    fun failedWriteOffersRetryAndNeverReadsAsSaved() {
        val feedback = backupWriteFeedback(BackupWriteOutcome.Failed(destinationOpened = true), export())
        assertNull(feedback.statusMessage)
        assertEquals(BACKUP_WRITE_FAILED_MESSAGE, feedback.errorMessage)
        assertTrue(feedback.keepRetry)
        assertTrue(BACKUP_WRITE_FAILED_MESSAGE.contains("may be incomplete"))
    }

    @Test
    fun interruptedWriteWarnsTheDestinationMayBeIncompleteAndOffersRetry() {
        val feedback = backupWriteFeedback(
            BackupWriteOutcome.Cancelled(destinationOpened = true),
            export(),
        )
        assertNull(feedback.statusMessage)
        assertEquals(BACKUP_WRITE_INTERRUPTED_MESSAGE, feedback.errorMessage)
        assertTrue(feedback.keepRetry)
        assertTrue(BACKUP_WRITE_INTERRUPTED_MESSAGE.contains("may be incomplete"))
    }

    @Test
    fun cancelBeforeTheDestinationIsOpenedIsNotARetry() {
        val feedback = backupWriteFeedback(
            BackupWriteOutcome.Cancelled(destinationOpened = false),
            export(),
        )
        assertEquals("Export cancelled.", feedback.statusMessage)
        assertNull(feedback.errorMessage)
        assertFalse(feedback.keepRetry)
    }

    @Test
    fun verifiedWriteReportsSuccessWithoutARetrySlot() {
        val feedback = backupWriteFeedback(BackupWriteOutcome.Verified(12), export())
        assertTrue(feedback.statusMessage!!.contains("Backup saved and verified"))
        assertNull(feedback.errorMessage)
        assertFalse(feedback.keepRetry)
    }

    @Test
    fun writtenUnverifiedOutcomeKeepsTheUnverifiedWording() {
        val feedback = backupWriteFeedback(BackupWriteOutcome.WrittenUnverified(12), export())
        assertTrue(feedback.statusMessage!!.contains("could not be read back"))
        assertNull(feedback.errorMessage)
        assertFalse(feedback.keepRetry)
    }

    @Test
    fun previewThatChangedUnderneathTheUserAsksForAnotherReview() {
        assertTrue(BACKUP_PREVIEW_CHANGED_MESSAGE.contains("Review it again"))
        assertFalse(BACKUP_PREVIEW_CHANGED_MESSAGE.contains("saved"))
    }

    @Test
    fun restoreRefreshWarningStaysDistinctFromAFailedRestore() {
        assertTrue(RESTORE_REFRESH_FAILED_MESSAGE.contains("Restore finished"))
        assertTrue(RESTORE_REFRESH_FAILED_MESSAGE.contains("could not reload"))
        assertTrue(RESTORE_REFRESH_FAILED_MESSAGE.contains("saved"))
        assertFalse(RESTORE_REFRESH_FAILED_MESSAGE.contains("failed"))
        assertFalse(buildRestoreDoneMessage(restoreSummary()).contains("reload"))
        assertFalse(backupRestoreErrorMessage().contains("reload"))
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
    fun restoreDoneMessageReportsKeptLocalDownloadsAndOmitsSentenceWhenNone() {
        val kept = buildRestoreDoneMessage(restoreSummary(keptLocal = 2))
        assertTrue(kept.contains("Kept 2 existing downloaded stories"))

        val none = buildRestoreDoneMessage(restoreSummary())
        assertFalse(none.contains("Kept "))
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

    @Test
    fun previewErrorNeverEchoesRepoOrProviderText() {
        assertEquals(
            BACKUP_INVALID_FILE_MESSAGE,
            backupPreviewErrorMessage(
                Exception("core error in preview_local_metadata_restore: invalid backup format"),
            ),
        )
        assertEquals(
            BACKUP_READ_FAILED_MESSAGE,
            backupPreviewErrorMessage(
                java.io.IOException("Permission Denial: reading com.android.providers.media uri content://x"),
            ),
        )
    }

    @Test
    fun previewErrorKeepsKnownUserFacingReadFailures() {
        assertEquals(
            BACKUP_TOO_LARGE_MESSAGE,
            backupPreviewErrorMessage(Exception(BACKUP_TOO_LARGE_MESSAGE)),
        )
        assertEquals(
            BACKUP_READ_FAILED_MESSAGE,
            backupPreviewErrorMessage(Exception(BACKUP_READ_FAILED_MESSAGE)),
        )
    }

    @Test
    fun previewErrorFallsBackOnNullBlankOrEmptyMessage() {
        assertEquals(BACKUP_INVALID_FILE_MESSAGE, backupPreviewErrorMessage(null))
        assertEquals(BACKUP_INVALID_FILE_MESSAGE, backupPreviewErrorMessage(Exception("")))
        assertEquals(BACKUP_INVALID_FILE_MESSAGE, backupPreviewErrorMessage(Exception("   ")))
    }

    @Test
    fun writeFailedMessageDoesNotClaimTheDestinationIsUnchanged() {
        assertTrue(BACKUP_WRITE_FAILED_MESSAGE.contains("may be incomplete"))
        assertFalse(BACKUP_WRITE_FAILED_MESSAGE.contains("unchanged"))
    }

    @Test
    fun restoreErrorHidesInternalDetail() {
        assertEquals(BACKUP_RESTORE_FAILED_MESSAGE, backupRestoreErrorMessage())
        assertFalse(backupRestoreErrorMessage().contains("core error"))
    }

    @Test
    fun backupCopyStatesNotAllDownloadsAreExportable() {
        assertTrue(BACKUP_METADATA_ONLY_COPY.contains("Not all downloads are exportable."))
        assertTrue(BACKUP_EXPORT_POLICY_NOTE.contains("Not all downloads are exportable."))
    }

    @Test
    fun previewErrorNamesAConflictWithoutEchoingCoreText() {
        val conflict = Exception(
            "core error in preview_local_metadata_restore: " +
                "backup downloaded work conflicts with an existing local work",
        )
        assertEquals(BACKUP_CONFLICT_MESSAGE, backupPreviewErrorMessage(conflict))
        assertFalse(backupPreviewErrorMessage(conflict).contains("core error"))
    }

    @Test
    fun exportErrorNamesTheMetadataBudgetWithoutEchoingCoreText() {
        assertEquals(
            BACKUP_EXPORT_TOO_LARGE_MESSAGE,
            backupExportErrorMessage(
                Exception("core error in export_local_metadata_backup: local backup metadata exceeds size limit"),
            ),
        )
        assertEquals(
            BACKUP_EXPORT_FAILED_MESSAGE,
            backupExportErrorMessage(
                Exception("core error in export_local_metadata_backup: could not read local backup metadata"),
            ),
        )
        assertEquals(BACKUP_EXPORT_FAILED_MESSAGE, backupExportErrorMessage(null))
    }
}
