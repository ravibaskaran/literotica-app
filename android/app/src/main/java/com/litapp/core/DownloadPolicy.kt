package com.litapp.core

import com.litapp.data.DownloadJob

enum class DownloadConnection { Wifi, Metered, Offline }

internal fun downloadNetworkBlockReason(connection: DownloadConnection, wifiOnly: Boolean): String? = when {
    connection == DownloadConnection.Offline -> "Waiting for connection"
    wifiOnly && connection == DownloadConnection.Metered -> "Waiting for Wi-Fi"
    else -> null
}

internal fun isDownloadStateActive(state: String): Boolean = when (state) {
    "queued", "running", "waiting", "paused", "failed" -> true
    else -> false
}

internal fun downloadJobStateLabel(state: String): String = when (state) {
    "queued" -> "Queued"
    "running" -> "Downloading"
    "waiting" -> "Waiting"
    "paused" -> "Paused"
    "failed" -> "Failed"
    "completed" -> "Saved"
    "cancelled" -> "Cancelled"
    "removed" -> "Removed"
    else -> state
}

internal fun downloadJobStatusText(job: DownloadJob): String = when (job.state) {
    "running" -> if (job.pagesTotal > 0) {
        "Downloading ${job.pagesDone} of ${job.pagesTotal} pages"
    } else {
        "Downloading"
    }
    "queued" -> "Queued"
    "waiting" -> job.lastError?.takeIf { it.isNotBlank() } ?: "Waiting"
    "paused" -> "Paused"
    "failed" -> "Failed: ${job.lastError?.takeIf { it.isNotBlank() } ?: "Download failed"}"
    "completed" -> "Saved"
    "cancelled" -> "Cancelled"
    "removed" -> "Removed"
    else -> job.state
}
