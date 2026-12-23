package com.litapp.core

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
