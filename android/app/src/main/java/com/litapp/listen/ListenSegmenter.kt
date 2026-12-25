package com.litapp.listen

import com.litapp.data.Block
import java.util.Locale

/**
 * Pure-Kotlin Listen segmentation for LS-05..LS-07. Segments are bounded,
 * non-blank slices of a block's text; offsets stay in the block's UTF-16 indices
 * so speech can always resume from the stored reading anchor.
 */

const val DEFAULT_MAX_SEGMENT_CHARS = 280
private const val MIN_MAX_SEGMENT_CHARS = 32

data class SpeechSegment(
    val ordinal: Long,
    val indexInBlock: Int,
    val startOffset: Int,
    val endOffset: Int,
    val text: String,
    val isParagraphStart: Boolean,
    val isParagraphEnd: Boolean,
)

fun segmentBlock(block: Block, maxChars: Int = DEFAULT_MAX_SEGMENT_CHARS): List<SpeechSegment> {
    val limit = maxChars.coerceAtLeast(MIN_MAX_SEGMENT_CHARS)
    val text = block.text
    val spans = sentenceSpans(text).flatMap { (start, end) ->
        splitBoundedSpan(text, start, end, limit)
    }
    if (spans.isEmpty()) return emptyList()
    return spans.mapIndexed { index, (start, end) ->
        SpeechSegment(
            ordinal = block.ordinal,
            indexInBlock = index,
            startOffset = start,
            endOffset = end,
            text = text.substring(start, end),
            isParagraphStart = index == 0,
            isParagraphEnd = index == spans.lastIndex,
        )
    }
}

fun segmentBlocks(blocks: List<Block>, maxChars: Int = DEFAULT_MAX_SEGMENT_CHARS): List<SpeechSegment> =
    blocks.flatMap { segmentBlock(it, maxChars) }

private val ALWAYS_ABBREVIATIONS = setOf(
    "mr", "mrs", "ms", "dr", "prof", "sr", "jr", "st", "vs", "fig",
    "approx", "capt", "lt", "col", "gen", "rev", "hon",
)
private val CONTEXTUAL_ABBREVIATIONS = setOf("etc", "e.g", "i.e", "a.m", "p.m", "no")

private fun isWhitespaceChar(c: Char): Boolean = c.isWhitespace() || Character.isSpaceChar(c)

private fun isTerminator(c: Char): Boolean = when (c) {
    '.', '!', '?', '。', '！', '？', '؟', '…' -> true
    else -> false
}

private fun isClosingChar(c: Char): Boolean = when (c) {
    '"', '\'', '”', '’', '»', '›', ')', ']', '}', '）', '］', '｝',
    '」', '』', '】', '》', '〉', '〕',
    -> true
    else -> false
}

private fun sentenceSpans(text: String): List<Pair<Int, Int>> {
    val spans = ArrayList<Pair<Int, Int>>()
    var spanStart = 0
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c == '\n' || c == '\r') {
            addTrimmedSpan(spans, text, spanStart, i)
            i++
            spanStart = i
            continue
        }
        if (!isTerminator(c)) {
            i++
            continue
        }
        if (c == '.' && suppressPeriodBoundary(text, spanStart, i)) {
            i++
            continue
        }
        var runEnd = i + 1
        while (runEnd < text.length && isTerminator(text[runEnd])) runEnd++
        var after = runEnd
        while (after < text.length && isClosingChar(text[after])) after++
        val hadClosers = after > runEnd
        val multiDotEllipsis = c == '.' && runEnd > i + 1
        if (isSentenceBoundary(text, after, c, hadClosers, multiDotEllipsis)) {
            addTrimmedSpan(spans, text, spanStart, after)
            i = after
            spanStart = after
        } else {
            i = runEnd
        }
    }
    addTrimmedSpan(spans, text, spanStart, text.length)
    return spans
}

private fun isSentenceBoundary(
    text: String,
    afterIndex: Int,
    terminator: Char,
    hadClosers: Boolean,
    multiDotEllipsis: Boolean,
): Boolean {
    if (afterIndex >= text.length) return true
    if (isWhitespaceChar(text[afterIndex])) return true
    if (hadClosers || multiDotEllipsis) return true
    return terminator != '.' && terminator != '!' && terminator != '?'
}

private fun addTrimmedSpan(
    spans: MutableList<Pair<Int, Int>>,
    text: String,
    rawStart: Int,
    rawEnd: Int,
) {
    var start = rawStart
    var end = rawEnd
    while (start < end && isWhitespaceChar(text[start])) start++
    while (end > start && isWhitespaceChar(text[end - 1])) end--
    if (start < end) spans += start to end
}

private fun suppressPeriodBoundary(text: String, spanStart: Int, dotIndex: Int): Boolean {
    if (isDecimalDot(text, dotIndex)) return true
    if (isNumberedListDot(text, spanStart, dotIndex)) return true
    return isAbbreviationOrInitialDot(text, dotIndex)
}

private fun isDecimalDot(text: String, dotIndex: Int): Boolean =
    dotIndex > 0 &&
        dotIndex + 1 < text.length &&
        text[dotIndex - 1].isDigit() &&
        text[dotIndex + 1].isDigit()

private fun isNumberedListDot(text: String, spanStart: Int, dotIndex: Int): Boolean {
    if (dotIndex <= spanStart) return false
    var sawDigit = false
    for (index in spanStart until dotIndex) {
        val c = text[index]
        when {
            c.isDigit() -> sawDigit = true
            isWhitespaceChar(c) -> Unit
            else -> return false
        }
    }
    if (!sawDigit) return false
    return dotIndex + 1 >= text.length || isWhitespaceChar(text[dotIndex + 1])
}

private fun isAbbreviationOrInitialDot(text: String, dotIndex: Int): Boolean {
    if (dotIndex > 0 && text[dotIndex - 1] == '.') return false
    val token = tokenBeforeDot(text, dotIndex)
    if (token.isEmpty()) return false
    val normalized = token.lowercase(Locale.ROOT)
    if (normalized in ALWAYS_ABBREVIATIONS) return true
    if (normalized in CONTEXTUAL_ABBREVIATIONS) {
        val next = nextSignificantChar(text, dotIndex + 1) ?: return false
        return next.isLowerCase() || next.isDigit() || next == ',' || next == ';' || next == ':'
    }
    if (isInitialsToken(token)) {
        if (token.length == 1) return hasNameContinuationAfterInitial(text, dotIndex)
        val next = nextSignificantChar(text, dotIndex + 1) ?: return false
        return next.isLetter()
    }
    return false
}

private fun hasNameContinuationAfterInitial(text: String, dotIndex: Int): Boolean {
    var index = dotIndex + 1
    while (index < text.length) {
        while (index < text.length && (isWhitespaceChar(text[index]) || isClosingChar(text[index]))) {
            index++
        }
        if (index >= text.length) return false
        if (!text[index].isLetter()) return false
        var tokenEnd = index
        while (tokenEnd < text.length && (text[tokenEnd].isLetter() || text[tokenEnd] == '.')) {
            tokenEnd++
        }
        val token = text.substring(index, tokenEnd)
        val trimmed = token.trimEnd('.')
        if (trimmed.length > 1) return true
        if (trimmed.length == 1 && token.endsWith('.')) {
            index = tokenEnd
            continue
        }
        return false
    }
    return false
}

private fun tokenBeforeDot(text: String, dotIndex: Int): String {
    var start = dotIndex
    while (start > 0) {
        val c = text[start - 1]
        if (c.isLetter() || c == '.') start-- else break
    }
    return text.substring(start, dotIndex)
}

private fun isInitialsToken(token: String): Boolean {
    if (token.isEmpty()) return false
    if (token.length == 1) return token[0].isLetter()
    val parts = token.split('.')
    if (parts.size < 2) return false
    return parts.all { it.length == 1 && it[0].isLetter() }
}

private fun nextSignificantChar(text: String, from: Int): Char? {
    var index = from
    while (index < text.length) {
        val c = text[index]
        if (isWhitespaceChar(c) || isClosingChar(c)) {
            index++
        } else {
            return c
        }
    }
    return null
}

private fun splitBoundedSpan(
    text: String,
    start: Int,
    end: Int,
    maxChars: Int,
): List<Pair<Int, Int>> {
    if (end - start <= maxChars) return listOf(start to end)
    val result = ArrayList<Pair<Int, Int>>()
    var pos = start
    while (pos < end) {
        while (pos < end && isWhitespaceChar(text[pos])) pos++
        if (pos >= end) break
        if (end - pos <= maxChars) {
            result += pos to end
            break
        }
        val windowEnd = pos + maxChars
        var whitespaceIndex = -1
        var probe = windowEnd
        while (probe > pos) {
            if (probe < end && isWhitespaceChar(text[probe])) {
                whitespaceIndex = probe
                break
            }
            probe--
        }
        if (whitespaceIndex > pos) {
            var cut = whitespaceIndex
            while (cut > pos && isWhitespaceChar(text[cut - 1])) cut--
            result += pos to cut
            pos = cut
        } else {
            // A single token exceeds maxChars: hard split at code point boundaries.
            var cut = windowEnd
            if (cut < end &&
                Character.isHighSurrogate(text[cut - 1]) &&
                Character.isLowSurrogate(text[cut])
            ) {
                cut -= 1
            }
            if (cut <= pos) cut = minOf(pos + 1, end)
            result += pos to cut
            pos = cut
        }
    }
    return result
}

data class ListenAnchor(val ordinal: Long, val utf16Offset: Long)

data class ListenSegmentKey(val ordinal: Long, val indexInBlock: Int)

fun speechSegmentKey(segment: SpeechSegment): ListenSegmentKey =
    ListenSegmentKey(segment.ordinal, segment.indexInBlock)

fun findSegmentIndexForAnchor(segments: List<SpeechSegment>, anchor: ListenAnchor): Int? {
    val offset = anchor.utf16Offset.coerceAtLeast(0L)
    for (index in segments.indices) {
        val segment = segments[index]
        if (segment.ordinal > anchor.ordinal ||
            (segment.ordinal == anchor.ordinal && segment.endOffset.toLong() > offset)
        ) {
            return index
        }
    }
    return null
}

fun segmentStartAnchor(segment: SpeechSegment): ListenAnchor =
    ListenAnchor(segment.ordinal, segment.startOffset.toLong().coerceAtLeast(0L))

fun confirmedAnchorAfterSegment(segment: SpeechSegment, next: SpeechSegment?): ListenAnchor =
    if (next != null) {
        segmentStartAnchor(next)
    } else {
        ListenAnchor(segment.ordinal, segment.endOffset.toLong().coerceAtLeast(0L))
    }

fun nextSentenceIndex(segments: List<SpeechSegment>, currentIndex: Int): Int? {
    val next = currentIndex + 1
    return if (next in segments.indices) next else null
}

fun previousSentenceIndex(segments: List<SpeechSegment>, currentIndex: Int): Int? {
    val previous = currentIndex - 1
    return if (previous in segments.indices) previous else null
}

fun nextParagraphStartIndex(segments: List<SpeechSegment>, currentIndex: Int): Int? {
    if (currentIndex !in segments.indices) return null
    val currentOrdinal = segments[currentIndex].ordinal
    for (index in currentIndex + 1 until segments.size) {
        val candidate = segments[index]
        if (candidate.isParagraphStart || candidate.ordinal > currentOrdinal) return index
    }
    return null
}

fun previousParagraphStartIndex(segments: List<SpeechSegment>, currentIndex: Int): Int? {
    if (currentIndex !in segments.indices) return null
    for (index in currentIndex - 1 downTo 0) {
        if (segments[index].isParagraphStart) return index
    }
    return null
}

fun isLastSegmentOfParagraph(segments: List<SpeechSegment>, index: Int): Boolean {
    val segment = segments.getOrNull(index) ?: return false
    if (segment.isParagraphEnd) return true
    val next = segments.getOrNull(index + 1) ?: return true
    return next.ordinal != segment.ordinal || next.isParagraphStart
}

enum class ListenCoverageStatus { Complete, Partial, Gap, Unavailable }

data class ListenCoverage(
    val status: ListenCoverageStatus,
    val blockCount: Long,
    val loadedOrdinals: Set<Long>,
    val pagesTotal: Int,
    val pagesDone: Int,
    val reason: String? = null,
)

fun listenCoverage(
    workId: String?,
    currentWorkId: String?,
    revisionId: Long,
    currentRevisionId: Long?,
    partial: Boolean,
    pagesTotal: Int,
    pagesDone: Int,
    blockCount: Long,
    loadedOrdinals: Set<Long>?,
): ListenCoverage {
    val safeBlockCount = blockCount.coerceAtLeast(0L)
    val safePagesTotal = pagesTotal.coerceAtLeast(0)
    val safePagesDone = pagesDone.coerceAtLeast(0)
    val loaded = loadedOrdinals?.toSet() ?: emptySet()
    val base = ListenCoverage(
        status = ListenCoverageStatus.Unavailable,
        blockCount = safeBlockCount,
        loadedOrdinals = loaded,
        pagesTotal = safePagesTotal,
        pagesDone = safePagesDone,
    )
    if (workId != currentWorkId || currentRevisionId != revisionId) {
        return base.copy(status = ListenCoverageStatus.Unavailable, reason = "Story changed.")
    }
    if (safeBlockCount <= 0L) return base
    if (loadedOrdinals == null) return base.copy(status = ListenCoverageStatus.Complete)
    if (partial && safePagesDone < safePagesTotal) {
        return base.copy(status = ListenCoverageStatus.Partial)
    }
    val allLoaded = loaded.size.toLong() >= safeBlockCount &&
        (0L until safeBlockCount).all { it in loaded }
    return base.copy(
        status = if (allLoaded) ListenCoverageStatus.Complete else ListenCoverageStatus.Gap,
    )
}

fun nextListenableSegmentIndex(
    segments: List<SpeechSegment>,
    currentIndex: Int,
    coverage: ListenCoverage,
    isOrdinalLoaded: (Long) -> Boolean,
): Int? {
    if (coverage.status == ListenCoverageStatus.Unavailable) return null
    if (currentIndex >= segments.size) return null
    val nextIndex = if (currentIndex < 0) 0 else currentIndex + 1
    val next = segments.getOrNull(nextIndex) ?: return null
    val current = segments.getOrNull(currentIndex)
    if (current != null) {
        if (next.ordinal < current.ordinal) return null
        // A missing paragraph ordinal is a gap; never jump over it.
        if (next.ordinal > current.ordinal && next.ordinal != current.ordinal + 1L) return null
    }
    val available = when (coverage.status) {
        ListenCoverageStatus.Unavailable -> false
        ListenCoverageStatus.Complete ->
            next.ordinal in coverage.loadedOrdinals || isOrdinalLoaded(next.ordinal)
        ListenCoverageStatus.Partial, ListenCoverageStatus.Gap ->
            next.ordinal in coverage.loadedOrdinals && isOrdinalLoaded(next.ordinal)
    }
    return if (available) nextIndex else null
}

fun coverageLabel(coverage: ListenCoverage): String? = when (coverage.status) {
    ListenCoverageStatus.Complete -> "Complete copy"
    ListenCoverageStatus.Partial -> "Loaded pages only"
    ListenCoverageStatus.Gap -> "Passage not loaded"
    ListenCoverageStatus.Unavailable -> coverage.reason ?: "Not available"
}
