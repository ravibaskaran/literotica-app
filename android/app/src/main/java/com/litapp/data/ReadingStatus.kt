package com.litapp.data

import kotlin.math.ceil

enum class ReadingStatus { Unread, InProgress, Completed }

data class StoredReadingMark(val status: String, val source: String, val updatedAt: Long)

data class ReadingEstimate(val totalMinutes: Int, val remainingMinutes: Int?)

/** Shared completion rule: an explicit/auto completion mark wins; newer position reopens. */
internal fun deriveReadingStatus(mark: StoredReadingMark?, positionUpdatedAt: Long?): ReadingStatus {
    if (mark?.status == "completed") return ReadingStatus.Completed
    if (mark?.status == "unread" && (positionUpdatedAt == null || positionUpdatedAt <= mark.updatedAt)) {
        return ReadingStatus.Unread
    }
    if (positionUpdatedAt != null) return ReadingStatus.InProgress
    return ReadingStatus.Unread
}

internal fun estimateReadingMinutes(wordCount: Long, progressFraction: Double?): ReadingEstimate? {
    if (wordCount <= 0) return null
    val total = ceil(wordCount / 220.0)
        .coerceAtLeast(1.0)
        .coerceAtMost(Int.MAX_VALUE.toDouble())
        .toInt()
    val remaining = if (progressFraction != null && progressFraction in 0.0..1.0) {
        ceil(total * (1.0 - progressFraction)).toInt().coerceAtLeast(0)
    } else null
    return ReadingEstimate(totalMinutes = total, remainingMinutes = remaining)
}

internal fun progressFraction(row: ReadingStateRow): Double? {
    val ordinal = row.positionOrdinal ?: return null
    val blockCount = row.positionBlockCount ?: return null
    if (blockCount <= 0L || row.positionUpdatedAt == null) return null
    return ((ordinal + 1).toDouble() / blockCount.toDouble()).coerceIn(0.0, 1.0)
}

internal fun readingStatusFromRow(row: ReadingStateRow): ReadingStatus {
    val mark = if (row.status != null && row.source != null && row.markUpdatedAt != null) {
        StoredReadingMark(row.status, row.source, row.markUpdatedAt)
    } else null
    return deriveReadingStatus(mark, row.positionUpdatedAt)
}

internal fun readingStatusLabel(status: ReadingStatus): String = when (status) {
    ReadingStatus.Unread -> "Unread"
    ReadingStatus.InProgress -> "In progress"
    ReadingStatus.Completed -> "Completed"
}

internal fun readingStatusDetail(status: ReadingStatus, estimate: ReadingEstimate?): String = when (status) {
    ReadingStatus.Completed -> "Completed"
    ReadingStatus.InProgress ->
        estimate?.remainingMinutes?.let { "In progress · $it min left" } ?: "In progress"
    ReadingStatus.Unread ->
        estimate?.takeIf { it.totalMinutes > 0 }?.let { "Unread · about ${it.totalMinutes} min" } ?: "Unread"
}

internal fun searchRowReadingText(status: ReadingStatus, estimate: ReadingEstimate?): String? = when (status) {
    ReadingStatus.Completed -> "Completed"
    ReadingStatus.InProgress -> readingStatusDetail(status, estimate)
    ReadingStatus.Unread -> estimate?.takeIf { it.totalMinutes > 0 }?.let { "about ${it.totalMinutes} min" }
}
