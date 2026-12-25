package com.litapp.core

import com.litapp.data.Block
import com.litapp.data.ReaderManifest
import kotlin.math.min

/**
 * Pure-Kotlin local paginated display model for TY-02. Display pages are built
 * from loaded block text only; they are never provider pages and never replace
 * the stored text anchor.
 */

/** A text anchor position (ordinal plus UTF-16 offset) matching data.Anchor fields. */
data class ReadingAnchorPosition(
    val ordinal: Long,
    val utf16Offset: Int,
) {
    companion object {
        fun from(ordinal: Long, utf16Offset: Long): ReadingAnchorPosition = ReadingAnchorPosition(
            ordinal = ordinal,
            utf16Offset = utf16Offset.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
        )
    }
}

/** Approximate pagination budget. [charBudget] stands in for page height. */
data class PaginationOptions(
    val charBudget: Int = 1200,
    val paragraphGapChars: Int = 24,
) {
    init {
        require(charBudget > 0) { "charBudget must be positive" }
        require(paragraphGapChars >= 0) { "paragraphGapChars must not be negative" }
    }
}

/** One contiguous slice of a block's text shown on a display page. */
data class DisplaySegment(
    val ordinal: Long,
    val startOffset: Int,
    val endOffset: Int,
    val text: String,
    val continuesFromPrevious: Boolean = false,
    val continuesOnNext: Boolean = false,
)

/** One local display page. [index] is zero-based. */
data class DisplayPage(
    val index: Int,
    val segments: List<DisplaySegment>,
    val startAnchor: ReadingAnchorPosition,
    val charCount: Int,
    val paragraphCount: Int,
)

/** A rebuilt local display layout; provider page fields remain separate and intact. */
data class PaginatedReadingLayout(
    val workId: String = "",
    val revisionId: Long = 0L,
    val pages: List<DisplayPage> = emptyList(),
    val expectedBlockCount: Long = 0L,
    val loadedBlockCount: Int = 0,
    val sourceComplete: Boolean = true,
    val providerPagesTotal: Int = 0,
    val providerPagesLoaded: Int = 0,
    val providerPartial: Boolean = false,
) {
    /** Local display page count, never a provider page count. */
    val displayPageCount: Int get() = pages.size
    val isPartialCoverage: Boolean get() = !sourceComplete

    fun page(pageIndex: Int): DisplayPage? = pages.getOrNull(pageIndex)

    companion object {
        val Empty = PaginatedReadingLayout()
    }
}

/** Builds local display pages from loaded blocks, by approximate character budget. */
fun paginateBlocks(
    blocks: List<Block>,
    options: PaginationOptions = PaginationOptions(),
    workId: String = "",
    revisionId: Long = 0L,
    expectedBlockCount: Long? = null,
    providerPagesTotal: Int = 0,
    providerPagesLoaded: Int = 0,
    providerPartial: Boolean = false,
): PaginatedReadingLayout {
    val distinct = LinkedHashMap<Long, Block>()
    blocks.sortedBy { it.ordinal }.forEach { block ->
        if (!distinct.containsKey(block.ordinal)) distinct[block.ordinal] = block
    }
    val ordered = distinct.values.toList()
    val maxOrdinal = ordered.maxOfOrNull { it.ordinal } ?: -1L
    val expected = expectedBlockCount?.coerceAtLeast(0L) ?: (maxOrdinal + 1L).coerceAtLeast(0L)
    val contiguous = ordered.withIndex().all { (index, block) -> block.ordinal == index.toLong() }
    val sourceComplete = ordered.size.toLong() == expected && contiguous

    val pages = mutableListOf<DisplayPage>()
    var currentSegments = mutableListOf<DisplaySegment>()
    var currentChars = 0
    var currentOrdinals = LinkedHashSet<Long>()

    fun flushPage() {
        if (currentSegments.isEmpty()) return
        val first = currentSegments.first()
        pages += DisplayPage(
            index = pages.size,
            segments = currentSegments.toList(),
            startAnchor = ReadingAnchorPosition(first.ordinal, first.startOffset),
            charCount = currentSegments.sumOf { it.endOffset - it.startOffset },
            paragraphCount = currentOrdinals.size,
        )
        currentSegments = mutableListOf()
        currentChars = 0
        currentOrdinals = LinkedHashSet()
    }

    ordered.forEach { block ->
        val text = block.text
        val length = text.length
        when {
            length == 0 -> {
                val gap = if (currentSegments.isNotEmpty()) options.paragraphGapChars else 0
                if (currentSegments.isNotEmpty() && currentChars + gap > options.charBudget) {
                    flushPage()
                }
                if (currentSegments.isNotEmpty()) currentChars += options.paragraphGapChars
                currentSegments += DisplaySegment(
                    ordinal = block.ordinal,
                    startOffset = 0,
                    endOffset = 0,
                    text = "",
                )
                currentOrdinals += block.ordinal
            }
            length <= options.charBudget -> {
                val gap = if (currentSegments.isNotEmpty()) options.paragraphGapChars else 0
                if (currentSegments.isNotEmpty() &&
                    currentChars + gap + length > options.charBudget
                ) {
                    flushPage()
                }
                if (currentSegments.isNotEmpty()) currentChars += options.paragraphGapChars
                currentSegments += DisplaySegment(
                    ordinal = block.ordinal,
                    startOffset = 0,
                    endOffset = length,
                    text = text,
                )
                currentChars += length
                currentOrdinals += block.ordinal
            }
            else -> {
                // Long paragraphs start on a fresh page and split without overlap.
                if (currentSegments.isNotEmpty()) flushPage()
                var offset = 0
                var continued = false
                while (offset < length) {
                    val available = options.charBudget - currentChars
                    if (available <= 0) {
                        flushPage()
                        continue
                    }
                    val remaining = length - offset
                    var take = min(available, remaining)
                    if (take < remaining &&
                        Character.isHighSurrogate(text[offset + take - 1]) &&
                        Character.isLowSurrogate(text[offset + take])
                    ) {
                        // Never split a surrogate pair; a one-char budget overflows by one unit.
                        take = if (take > 1) take - 1 else take + 1
                    }
                    val end = offset + take
                    currentSegments += DisplaySegment(
                        ordinal = block.ordinal,
                        startOffset = offset,
                        endOffset = end,
                        text = text.substring(offset, end),
                        continuesFromPrevious = continued,
                        continuesOnNext = end < length,
                    )
                    currentChars += take
                    currentOrdinals += block.ordinal
                    offset = end
                    continued = true
                    if (offset < length) flushPage()
                }
            }
        }
    }
    flushPage()

    return PaginatedReadingLayout(
        workId = workId,
        revisionId = revisionId,
        pages = pages,
        expectedBlockCount = expected,
        loadedBlockCount = ordered.size,
        sourceComplete = sourceComplete,
        providerPagesTotal = providerPagesTotal.coerceAtLeast(0),
        providerPagesLoaded = providerPagesLoaded.coerceAtLeast(0),
        providerPartial = providerPartial,
    )
}

/** Convenience overload keeping provider manifest fields separate from display pages. */
fun paginateReading(
    manifest: ReaderManifest,
    blocks: List<Block>,
    options: PaginationOptions = PaginationOptions(),
): PaginatedReadingLayout = paginateBlocks(
    blocks = blocks,
    options = options,
    workId = manifest.workId,
    revisionId = manifest.revisionId,
    expectedBlockCount = manifest.blockCount,
    providerPagesTotal = manifest.pagesTotal,
    providerPagesLoaded = manifest.pagesDone,
    providerPartial = manifest.partial,
)

/**
 * Strict lookup: zero-based display page containing [position], or null when
 * that paragraph is not in the loaded text.
 */
fun displayPageForAnchor(
    layout: PaginatedReadingLayout,
    position: ReadingAnchorPosition,
): Int? {
    var lastMatch: Int? = null
    val offset = position.utf16Offset.coerceAtLeast(0)
    for (pageIndex in layout.pages.indices) {
        val page = layout.pages[pageIndex]
        for (segment in page.segments) {
            if (segment.ordinal != position.ordinal) continue
            lastMatch = pageIndex
            if (segment.startOffset == segment.endOffset) {
                if (offset == 0) return pageIndex
            } else if (offset >= segment.startOffset && offset < segment.endOffset) {
                return pageIndex
            }
        }
    }
    // Offsets at or past the end of a paragraph belong to its last segment.
    return lastMatch
}

fun displayPageForAnchor(
    layout: PaginatedReadingLayout,
    ordinal: Long,
    utf16Offset: Long,
): Int? = displayPageForAnchor(layout, ReadingAnchorPosition.from(ordinal, utf16Offset))

/** Anchor at the start of a display page, or null for an invalid page index. */
fun anchorForDisplayPage(
    layout: PaginatedReadingLayout,
    pageIndex: Int,
): ReadingAnchorPosition? = layout.pages.getOrNull(pageIndex)?.startAnchor

/** Result of resolving a stored anchor for display when coverage may be incomplete. */
data class DisplayPageResolution(
    val pageIndex: Int?,
    val exact: Boolean,
    val message: String?,
)

/** Resolves locally without changing the stored anchor; falls back explicitly if not loaded. */
fun resolveDisplayPage(
    layout: PaginatedReadingLayout,
    position: ReadingAnchorPosition,
): DisplayPageResolution {
    val exact = displayPageForAnchor(layout, position)
    if (exact != null) return DisplayPageResolution(exact, true, null)
    if (layout.pages.isEmpty()) {
        return DisplayPageResolution(null, false, "No loaded text to display yet.")
    }
    val fallback = layout.pages.indexOfLast { it.startAnchor.ordinal <= position.ordinal }
        .let { if (it >= 0) it else 0 }
    val message = if (layout.isPartialCoverage) {
        "That paragraph isn't in the loaded text. Opened the nearest display page."
    } else {
        "That passage isn't in this copy. Opened the nearest display page."
    }
    return DisplayPageResolution(fallback, false, message)
}

fun resolveDisplayPage(
    layout: PaginatedReadingLayout,
    ordinal: Long,
    utf16Offset: Long,
): DisplayPageResolution =
    resolveDisplayPage(layout, ReadingAnchorPosition.from(ordinal, utf16Offset))

/** User-facing local display page label, independent of provider pages. */
fun displayPageLabel(
    layout: PaginatedReadingLayout,
    pageIndex: Int,
): String = displayPageLabel(pageIndex, layout.displayPageCount)

fun displayPageLabel(
    pageIndex: Int,
    displayPageCount: Int,
): String = if (displayPageCount <= 0) {
    "No display pages"
} else {
    "Display page ${pageIndex.coerceIn(0, displayPageCount - 1) + 1} of $displayPageCount"
}

/** Provider/website page label; null when the provider page total is unknown. */
fun providerPageLabel(
    providerPage: Int,
    providerPagesTotal: Int,
    providerPagesLoaded: Int = providerPagesTotal,
    partial: Boolean = false,
): String? {
    if (providerPagesTotal <= 0) return null
    val safePage = providerPage.coerceIn(1, providerPagesTotal)
    return if (partial) {
        "Website page $safePage of $providerPagesTotal · ${providerPagesLoaded.coerceAtLeast(0)} loaded"
    } else {
        "Website page $safePage of $providerPagesTotal"
    }
}

fun providerPageLabel(
    layout: PaginatedReadingLayout,
    providerPage: Int,
): String? = providerPageLabel(
    providerPage = providerPage,
    providerPagesTotal = layout.providerPagesTotal,
    providerPagesLoaded = layout.providerPagesLoaded,
    partial = layout.providerPartial && layout.providerPagesLoaded < layout.providerPagesTotal,
)

/** Honest note when display pages cover only the loaded portion of the source. */
fun displayCoverageLabel(layout: PaginatedReadingLayout): String? = when {
    layout.sourceComplete -> null
    layout.expectedBlockCount > 0L ->
        "Display pages cover loaded text only (${layout.loadedBlockCount} of ${layout.expectedBlockCount} paragraphs loaded)."
    else -> "Display pages cover loaded text only."
}
