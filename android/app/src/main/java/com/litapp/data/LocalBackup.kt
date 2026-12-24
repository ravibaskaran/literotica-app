package com.litapp.data

import org.json.JSONObject

const val MAX_LOCAL_BACKUP_BYTES = 16 * 1024 * 1024
const val MAX_LOCAL_BACKUP_DOWNLOADED_WORKS = 512

data class BackupPreview(
    val version: Int,
    val historyCount: Int,
    val positionCount: Int,
    val bookmarkCount: Int,
    val savedCount: Int,
    val listCount: Int,
    val listItemCount: Int,
    val downloadedWorkCount: Int,
    val storyTextIncluded: Boolean,
    val accountDataIncluded: Boolean,
    val anchorExcerptIncluded: Boolean,
) {
    companion object {
        fun from(json: JSONObject) = BackupPreview(
            version = json.getInt("version"),
            historyCount = json.getInt("historyCount"),
            positionCount = json.getInt("positionCount"),
            bookmarkCount = json.getInt("bookmarkCount"),
            savedCount = json.getInt("savedCount"),
            listCount = json.getInt("listCount"),
            listItemCount = json.getInt("listItemCount"),
            downloadedWorkCount = json.optInt("downloadedWorkCount", 0),
            storyTextIncluded = json.getBoolean("storyTextIncluded"),
            accountDataIncluded = json.getBoolean("accountDataIncluded"),
            anchorExcerptIncluded = json.getBoolean("anchorExcerptIncluded"),
        )
    }
}

data class BackupExportResult(
    val backupJson: String,
    val preview: BackupPreview,
    val excludedDownloadedWorks: Int,
    val excludedByPermission: Int,
    val excludedByCount: Int,
    val excludedByValidation: Int,
    val excludedBySize: Int,
) {
    companion object {
        fun from(json: JSONObject) = BackupExportResult(
            backupJson = json.getString("backupJson"),
            preview = BackupPreview.from(json.getJSONObject("preview")),
            excludedDownloadedWorks = json.getInt("excludedDownloadedWorks"),
            excludedByPermission = json.optInt("excludedDownloadedWorksByPermission", 0),
            excludedByCount = json.optInt("excludedDownloadedWorksByCount", 0),
            excludedByValidation = json.optInt("excludedDownloadedWorksByValidation", 0),
            excludedBySize = json.optInt("excludedDownloadedWorksBySize", 0),
        )
    }
}

data class RestorePreview(
    val preview: BackupPreview,
    val availableWorks: Int,
    val unavailableWorks: Int,
    val skippedHistoryCount: Int,
    val skippedPositionCount: Int,
    val skippedBookmarkCount: Int,
    val skippedSavedCount: Int,
    val skippedListItemCount: Int,
) {
    companion object {
        fun from(json: JSONObject) = RestorePreview(
            preview = BackupPreview.from(json.getJSONObject("preview")),
            availableWorks = json.getInt("availableWorks"),
            unavailableWorks = json.getInt("unavailableWorks"),
            skippedHistoryCount = json.getInt("skippedHistoryCount"),
            skippedPositionCount = json.getInt("skippedPositionCount"),
            skippedBookmarkCount = json.getInt("skippedBookmarkCount"),
            skippedSavedCount = json.getInt("skippedSavedCount"),
            skippedListItemCount = json.getInt("skippedListItemCount"),
        )
    }
}

data class RestoreSummary(
    val version: Int,
    val restoredHistoryCount: Int,
    val restoredPositionCount: Int,
    val restoredBookmarkCount: Int,
    val restoredSavedCount: Int,
    val restoredListCount: Int,
    val restoredListItemCount: Int,
    val restoredDownloadedWorkCount: Int,
    val keptLocalDownloadedWorkCount: Int,
    val unavailableWorks: Int,
    val skippedHistoryCount: Int,
    val skippedPositionCount: Int,
    val skippedBookmarkCount: Int,
    val skippedSavedCount: Int,
    val skippedListItemCount: Int,
    val storyTextIncluded: Boolean,
    val accountDataIncluded: Boolean,
    val anchorExcerptIncluded: Boolean,
) {
    companion object {
        fun from(json: JSONObject) = RestoreSummary(
            version = json.getInt("version"),
            restoredHistoryCount = json.getInt("restoredHistoryCount"),
            restoredPositionCount = json.getInt("restoredPositionCount"),
            restoredBookmarkCount = json.getInt("restoredBookmarkCount"),
            restoredSavedCount = json.getInt("restoredSavedCount"),
            restoredListCount = json.getInt("restoredListCount"),
            restoredListItemCount = json.getInt("restoredListItemCount"),
            restoredDownloadedWorkCount = json.optInt("restoredDownloadedWorkCount", 0),
            keptLocalDownloadedWorkCount = json.optInt("keptLocalDownloadedWorkCount", 0),
            unavailableWorks = json.getInt("unavailableWorks"),
            skippedHistoryCount = json.getInt("skippedHistoryCount"),
            skippedPositionCount = json.getInt("skippedPositionCount"),
            skippedBookmarkCount = json.getInt("skippedBookmarkCount"),
            skippedSavedCount = json.getInt("skippedSavedCount"),
            skippedListItemCount = json.getInt("skippedListItemCount"),
            storyTextIncluded = json.getBoolean("storyTextIncluded"),
            accountDataIncluded = json.getBoolean("accountDataIncluded"),
            anchorExcerptIncluded = json.getBoolean("anchorExcerptIncluded"),
        )
    }
}
