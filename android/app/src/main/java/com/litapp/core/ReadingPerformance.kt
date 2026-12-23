package com.litapp.core

import kotlin.math.roundToLong

/**
 * Debug-free open timing captured from the user's open request to the first
 * readable block actually laid out in ReaderScreen. Never includes prose.
 */
data class ReaderOpenMetrics(
    val strategy: String,
    val pagesTotal: Int,
    val pagesFetched: Int,
    val requestToFirstParagraphMs: Long?,
    val requestToLoadedMs: Long?,
)

/** One measured open: tap to first readable paragraph, and optionally full ready time. */
data class ReadingTimingSample(
    val firstParagraphMs: Long,
    val totalReadyMs: Long? = null,
)

data class ReadingTimingSummary(
    val count: Int,
    val medianFirstParagraphMs: Long?,
    val medianTotalReadyMs: Long?,
)

/** Median of non-empty millisecond values; empty returns null, even count averages the middle two. */
internal fun medianMillis(values: List<Long>): Long? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) {
        sorted[mid]
    } else {
        ((sorted[mid - 1].toDouble() + sorted[mid].toDouble()) / 2.0).roundToLong()
    }
}

internal fun summarizeReadingTimings(samples: List<ReadingTimingSample>): ReadingTimingSummary =
    ReadingTimingSummary(
        count = samples.size,
        medianFirstParagraphMs = medianMillis(samples.map { it.firstParagraphMs }),
        medianTotalReadyMs = medianMillis(samples.mapNotNull { it.totalReadyMs }),
    )
