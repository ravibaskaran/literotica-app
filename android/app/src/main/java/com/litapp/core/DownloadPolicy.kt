package com.litapp.core

import com.litapp.data.DownloadJob
import java.util.Locale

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

internal fun downloadJobProgress(pagesDone: Int, pagesTotal: Int): Float? =
    if (pagesTotal > 0) (pagesDone.toFloat() / pagesTotal.toFloat()).coerceIn(0f, 1f) else null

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

internal fun formatByteSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    if (safe < 1024L) return "$safe B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = safe.toDouble()
    var index = -1
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return String.format(Locale.US, "%.1f %s", value, units[index])
}

internal fun downloadJobStatusText(job: DownloadJob): String = when (job.state) {
    "running" -> if (job.pagesTotal > 0) {
        "Downloading ${job.pagesDone} of ${job.pagesTotal} pages"
    } else {
        "Downloading"
    }
    "queued" -> "Queued"
    "waiting" -> job.lastError?.takeIf { it.isNotBlank() } ?: "Waiting"
    "paused" -> job.lastError?.takeIf { it.isNotBlank() } ?: "Paused"
    "failed" -> "Failed: ${job.lastError?.takeIf { it.isNotBlank() } ?: "Download failed"}"
    "completed" -> "Saved"
    "cancelled" -> "Cancelled"
    "removed" -> "Removed"
    else -> job.state
}
