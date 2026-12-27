package com.litapp.ui

import java.util.Locale

private const val SEP = "\u00b7"

/**
 * Truthful reader progress labels (NX-09), pure and deterministic.
 *
 * A whole-work word percent is shown only for a complete text whose caller
 * supplies reliable cumulative word information. Partial or windowed text
 * shows page/loaded coverage only: never a whole-work percent, never an ETA,
 * never a scroll based guess. Unknown information yields an empty label so
 * the caller can show nothing rather than fabricate a number.
 */
fun readerProgressLabel(
    complete: Boolean,
    wordCount: Long?,
    wordsReadSoFar: Long?,
    currentPage: Int?,
    loadedPages: Int?,
    pagesTotal: Int?,
    hasReliableWordProgress: Boolean,
): String {
    val reliableWords = wordCount?.takeIf { it > 0L }
    val reliableRead = wordsReadSoFar?.takeIf { it >= 0L }
    if (complete && hasReliableWordProgress && reliableWords != null && reliableRead != null) {
        // Never display more words read than the work has.
        val clamped = reliableRead.coerceAtMost(reliableWords)
        val percent = readerProgressPercent(clamped, reliableWords)
        return "$percent% $SEP ${formatFooterWords(clamped)} of ${formatFooterWords(reliableWords)} words"
    }
    return pageCoverageLabel(
        complete = complete,
        currentPage = currentPage,
        loadedPages = loadedPages,
        pagesTotal = pagesTotal,
    )
}

/** Word based percent, clamped to 0..100, with no rounding up past the total. */
internal fun readerProgressPercent(wordsReadSoFar: Long, wordCount: Long): Int {
    if (wordCount <= 0L || wordsReadSoFar <= 0L) return 0
    if (wordsReadSoFar >= wordCount) return 100
    return ((wordsReadSoFar.toDouble() / wordCount.toDouble()) * 100.0).toInt().coerceIn(0, 100)
}

private fun pageCoverageLabel(
    complete: Boolean,
    currentPage: Int?,
    loadedPages: Int?,
    pagesTotal: Int?,
): String {
    val total = pagesTotal?.takeIf { it > 0 }
    val current = currentPage?.takeIf { it > 0 }
    val loaded = loadedPages?.takeIf { it >= 0 }
    return when {
        total != null && current != null -> {
            val safeCurrent = current.coerceAtMost(total)
            if (complete || loaded == null) {
                "Page $safeCurrent of $total"
            } else {
                "Page $safeCurrent of $total · ${loaded.coerceAtMost(total)} loaded"
            }
        }
        total != null && loaded != null && !complete -> "${loaded.coerceAtMost(total)} of $total loaded"
        current != null -> "Page $current"
        else -> ""
    }
}

private fun formatFooterWords(value: Long): String = String.format(Locale.US, "%,d", value)

private val FOOTER_WHITESPACE = Regex("\\s+")

/** Words in one block, counting non blank whitespace separated tokens. */
fun countBlockWords(text: String): Long {
    if (text.isBlank()) return 0L
    return text.split(FOOTER_WHITESPACE).count { it.isNotEmpty() }.toLong()
}

/**
 * Words read through [currentBlockIndex] inclusive, summing measured block
 * counts only up to that block. Negative counts count as zero, an out of
 * range index clamps to the measured blocks, and no block past the current
 * one is touched, so the work stays bounded by the current position.
 */
fun cumulativeWordsRead(blockWordCounts: List<Long>, currentBlockIndex: Int): Long {
    if (blockWordCounts.isEmpty() || currentBlockIndex < 0) return 0L
    val end = currentBlockIndex.coerceAtMost(blockWordCounts.lastIndex)
    var sum = 0L
    for (index in 0..end) {
        sum += blockWordCounts[index].coerceAtLeast(0L)
    }
    return sum
}

/**
 * Prefix sums of measured block word counts, computed once per content
 * revision by the caller. Lookups through [wordsReadThroughBlock] are then
 * bounded per frame instead of rescanning the whole text on every scroll.
 */
fun cumulativeWordCounts(blockWordCounts: List<Long>): List<Long> {
    val prefix = ArrayList<Long>(blockWordCounts.size)
    var sum = 0L
    for (count in blockWordCounts) {
        sum += count.coerceAtLeast(0L)
        prefix += sum
    }
    return prefix
}

/** Words read through [currentBlockIndex] inclusive from a prefix sum list. */
fun wordsReadThroughBlock(cumulativeWordCounts: List<Long>, currentBlockIndex: Int): Long {
    if (cumulativeWordCounts.isEmpty() || currentBlockIndex < 0) return 0L
    return cumulativeWordCounts[currentBlockIndex.coerceAtMost(cumulativeWordCounts.lastIndex)]
}
