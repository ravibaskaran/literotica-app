package com.litapp.listen

import com.litapp.data.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenSegmenterTest {

    private fun block(ordinal: Long, text: String) = Block(ordinal = ordinal, chapterIndex = 0L, text = text)

    private fun isSpace(c: Char): Boolean = c.isWhitespace() || Character.isSpaceChar(c)

    private fun nonWhitespace(text: String): String = text.filterNot { isSpace(it) }

    private fun assertSegmentsValid(
        block: Block,
        segments: List<SpeechSegment>,
        maxChars: Int? = null,
    ) {
        var lastEnd = 0
        segments.forEachIndexed { index, segment ->
            assertEquals(block.ordinal, segment.ordinal)
            assertEquals(index, segment.indexInBlock)
            assertTrue(segment.startOffset >= lastEnd)
            assertTrue(segment.startOffset < segment.endOffset)
            assertTrue(segment.endOffset <= block.text.length)
            assertEquals(segment.text, block.text.substring(segment.startOffset, segment.endOffset))
            assertFalse(isSpace(segment.text.first()))
            assertFalse(isSpace(segment.text.last()))
            assertEquals(index == 0, segment.isParagraphStart)
            assertEquals(index == segments.lastIndex, segment.isParagraphEnd)
            if (maxChars != null) assertTrue(segment.text.length <= maxChars)
            lastEnd = segment.endOffset
        }
        assertEquals(
            nonWhitespace(block.text),
            nonWhitespace(segments.joinToString("") { it.text }),
        )
    }

    private fun assertNoSplitSurrogate(text: String, segments: List<SpeechSegment>) {
        segments.forEach { segment ->
            if (segment.startOffset > 0) {
                assertFalse(
                    Character.isHighSurrogate(text[segment.startOffset - 1]) &&
                        Character.isLowSurrogate(text[segment.startOffset]),
                )
            }
            if (segment.endOffset < text.length) {
                assertFalse(
                    Character.isHighSurrogate(text[segment.endOffset - 1]) &&
                        Character.isLowSurrogate(text[segment.endOffset]),
                )
            }
        }
    }

    @Test
    fun segmentBlockSplitsBasicSentencesWithExactOffsetsAndFlags() {
        val text = "  First sentence. Second one! Third?  "
        val source = block(3, text)
        val segments = segmentBlock(source)

        assertEquals(3, segments.size)
        assertEquals(listOf("First sentence.", "Second one!", "Third?"), segments.map { it.text })
        assertEquals(text.indexOf("First sentence."), segments[0].startOffset)
        assertEquals(text.indexOf("First sentence.") + "First sentence.".length, segments[0].endOffset)
        assertEquals(text.indexOf("Second one!"), segments[1].startOffset)
        assertEquals(text.indexOf("Third?"), segments[2].startOffset)
        assertEquals(text.indexOf("Third?") + "Third?".length, segments[2].endOffset)
        assertSegmentsValid(source, segments)
    }

    @Test
    fun blankAndEmptyBlocksProduceNoSegments() {
        assertTrue(segmentBlock(block(0, "")).isEmpty())
        assertTrue(segmentBlock(block(0, "   \n\t  ")).isEmpty())
        assertTrue(segmentBlock(block(0, "\u00A0 \n")).isEmpty())
        assertTrue(segmentBlocks(emptyList()).isEmpty())
    }

    @Test
    fun abbreviationsDoNotSplitSentences() {
        val text = "Mr. Smith met Mrs. Jones, Ms. Park and Dr. Brown. " +
            "Prof. Lee spoke with Capt. Reed, Lt. Cole, Col. Grant, Gen. Hale, " +
            "Rev. Young and Hon. Price. " +
            "Sr. Diaz met Jr. Diaz at St. Louis. " +
            "It was Smith vs. Jones, no. 4, fig. 2, approx. 5."
        val segments = segmentBlock(block(0, text))

        assertEquals(
            listOf(
                "Mr. Smith met Mrs. Jones, Ms. Park and Dr. Brown.",
                "Prof. Lee spoke with Capt. Reed, Lt. Cole, Col. Grant, Gen. Hale, " +
                    "Rev. Young and Hon. Price.",
                "Sr. Diaz met Jr. Diaz at St. Louis.",
                "It was Smith vs. Jones, no. 4, fig. 2, approx. 5.",
            ),
            segments.map { it.text },
        )
    }

    @Test
    fun plainNoSentenceSplitsWhileNumberedNoStaysAttached() {
        val segments = segmentBlock(block(0, "He said no. She left. See no. 7."))
        assertEquals(listOf("He said no.", "She left.", "See no. 7."), segments.map { it.text })
    }

    @Test
    fun initialsAndDottedInitialismsStayTogether() {
        val text = "J. R. R. Tolkien wrote The Hobbit. The U.S. Army arrived. They left."
        val segments = segmentBlock(block(0, text))

        assertEquals(
            listOf(
                "J. R. R. Tolkien wrote The Hobbit.",
                "The U.S. Army arrived.",
                "They left.",
            ),
            segments.map { it.text },
        )

        assertEquals(
            listOf("A.", "B.", "C."),
            segmentBlock(block(1, "A. B. C.")).map { it.text },
        )
    }

    @Test
    fun numberedListMarkersStayWithTheirItem() {
        val text = "1. First item. 2. Second item."
        val segments = segmentBlock(block(0, text))

        assertEquals(listOf("1. First item.", "2. Second item."), segments.map { it.text })
    }

    @Test
    fun decimalsAndContextualAbbreviationsRespectSentenceEnds() {
        val text = "It costs 3.14 dollars, e.g. a coffee, at 5 p.m. today. " +
            "Next one, i.e. the second."
        val segments = segmentBlock(block(0, text))
        assertEquals(
            listOf(
                "It costs 3.14 dollars, e.g. a coffee, at 5 p.m. today.",
                "Next one, i.e. the second.",
            ),
            segments.map { it.text },
        )

        val sentenceEnd = "He left at 5 p.m. He returned at 6 a.m. Then he slept."
        assertEquals(
            listOf(
                "He left at 5 p.m.",
                "He returned at 6 a.m.",
                "Then he slept.",
            ),
            segmentBlock(block(1, sentenceEnd)).map { it.text },
        )
    }

    @Test
    fun ellipsisSplitsSentences() {
        val text = "Wait... what happened? Hmm… I wonder. Done."
        val segments = segmentBlock(block(0, text))

        assertEquals(
            listOf("Wait...", "what happened?", "Hmm…", "I wonder.", "Done."),
            segments.map { it.text },
        )
        assertSegmentsValid(block(0, text), segments)
        assertEquals(
            listOf("Wait...", "what?"),
            segmentBlock(block(1, "Wait...what?")).map { it.text },
        )
    }

    @Test
    fun unicodeTerminatorsSplitWithoutWhitespace() {
        val text = "你好。世界！好吗？نعم؟ Done."
        val source = block(0, text)
        val segments = segmentBlock(source)

        assertEquals(
            listOf("你好。", "世界！", "好吗？", "نعم؟", "Done."),
            segments.map { it.text },
        )
        assertSegmentsValid(source, segments)
    }

    @Test
    fun closingQuotesAndBracketsStayWithSentence() {
        val text = "\"Hello.\" She said (quietly.) Then \"Stop!\""
        val source = block(0, text)
        val segments = segmentBlock(source)

        assertEquals(
            listOf("\"Hello.\"", "She said (quietly.)", "Then \"Stop!\""),
            segments.map { it.text },
        )
        assertSegmentsValid(source, segments)
    }

    @Test
    fun newlinesAndMultipleSpacesBreakAndPreserveInterior() {
        val text = "Line one.\nLine two\n\n  Line   three.  Next.\t"
        val source = block(0, text)
        val segments = segmentBlock(source)

        assertEquals(
            listOf("Line one.", "Line two", "Line   three.", "Next."),
            segments.map { it.text },
        )
        assertTrue(segments[2].text.contains("   "))
        assertSegmentsValid(source, segments)
    }

    @Test
    fun oversizedSentenceSplitsAtWhitespaceNearMaxChars() {
        val text = (0 until 24).joinToString(" ") { "word$it" }
        val source = block(7, text)
        val maxChars = 40
        val segments = segmentBlock(source, maxChars)

        assertTrue(segments.size > 1)
        assertSegmentsValid(source, segments, maxChars)
        for (index in 0 until segments.lastIndex) {
            val gap = text.substring(segments[index].endOffset, segments[index + 1].startOffset)
            assertTrue(gap.isNotEmpty())
            assertTrue(gap.all { isSpace(it) })
        }
    }

    @Test
    fun singleTokenOverMaxCharsHardSplitsWithoutDroppingText() {
        val token = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val text = "short $token"
        val source = block(0, text)
        val segments = segmentBlock(source, 32)

        assertEquals(
            listOf("short", token.substring(0, 32), token.substring(32)),
            segments.map { it.text },
        )
        assertSegmentsValid(source, segments, 32)
    }

    @Test
    fun surrogatePairsAndEmojiNeverSplit() {
        val emoji = "\uD83D\uDE00"
        val text = emoji.repeat(20) + " tail"
        val source = block(0, text)
        val segments = segmentBlock(source, 32)

        assertTrue(segments.size >= 2)
        assertSegmentsValid(source, segments, 32)
        assertNoSplitSurrogate(text, segments)
        assertFalse(Character.isLowSurrogate(segments.first().text.first()))
        assertFalse(Character.isHighSurrogate(segments.first().text.last()))

        val oddText = "a" + emoji.repeat(20) + "z"
        val oddSegments = segmentBlock(block(1, oddText), 32)
        assertSegmentsValid(block(1, oddText), oddSegments, 32)
        assertNoSplitSurrogate(oddText, oddSegments)
        assertTrue(oddSegments.size >= 2)

        val short = "ab\uD83D\uDE00cd"
        assertEquals(listOf(short), segmentBlock(block(2, short)).map { it.text })
    }

    @Test
    fun rtlTextOffsetsAndSentencesRemainExact() {
        val text = "مرحبا بالعالم. كيف حالك؟ نعم، بخير."
        val source = block(4, text)
        val segments = segmentBlock(source)

        assertEquals(
            listOf("مرحبا بالعالم.", "كيف حالك؟", "نعم، بخير."),
            segments.map { it.text },
        )
        assertSegmentsValid(source, segments)
    }

    @Test
    fun maxCharsIsCoercedToAtLeast32AndTerminates() {
        val text = "x".repeat(100)
        val source = block(0, text)
        listOf(1, 0, -50).forEach { requested ->
            val segments = segmentBlock(source, requested)
            assertEquals(4, segments.size)
            assertTrue(segments.all { it.text.length <= 32 })
            assertEquals(text, segments.joinToString("") { it.text })
            assertSegmentsValid(source, segments, 32)
        }
    }

    @Test
    fun concatenatedNonWhitespaceMatchesBlockTextAndOffsetsRoundTrip() {
        val text = "\n\t  Hello,   world! \"Quoted?\" (Yes.)  Last line\u00A0end.  \n"
        val source = block(9, text)
        val segments = segmentBlock(source)

        assertEquals(4, segments.size)
        assertSegmentsValid(source, segments)
        assertEquals(text.indexOf("Hello"), segments.first().startOffset)
        assertEquals(text.trimEnd().length, segments.last().endOffset)
        assertTrue(segments[0].text.contains("   "))
        assertTrue(segments.last().text.contains("\u00A0"))
        segments.forEach { segment ->
            assertEquals(segment.text, text.substring(segment.startOffset, segment.endOffset))
        }
    }

    @Test
    fun segmentBlocksFlattensInOrderAndResetsIndexPerBlock() {
        val blocks = listOf(
            block(2, "First part. Second part."),
            block(1, "   "),
            block(0, "Zero part. Another part."),
        )
        val segments = segmentBlocks(blocks, maxChars = 100)

        assertEquals(listOf(2L, 2L, 0L, 0L), segments.map { it.ordinal })
        assertEquals(listOf(0, 1, 0, 1), segments.map { it.indexInBlock })
        assertEquals(
            listOf("First part.", "Second part.", "Zero part.", "Another part."),
            segments.map { it.text },
        )
        assertEquals(listOf(true, false, true, false), segments.map { it.isParagraphStart })
        assertEquals(listOf(false, true, false, true), segments.map { it.isParagraphEnd })
    }

    @Test
    fun speechSegmentKeyCombinesOrdinalAndIndex() {
        val segments = segmentBlock(block(5, "Hello. World."))
        assertEquals(2, segments.size)
        assertEquals(ListenSegmentKey(5L, 0), speechSegmentKey(segments[0]))
        assertEquals(ListenSegmentKey(5L, 1), speechSegmentKey(segments[1]))
    }

    @Test
    fun findSegmentIndexForAnchorHandlesStartMidPastEndAndMissingOrdinal() {
        val segments = segmentBlocks(
            listOf(
                block(0, "First sentence. Second sentence."),
                block(5, "Later paragraph."),
            ),
        )
        assertEquals(3, segments.size)
        val first = segments[0]

        assertEquals(0, findSegmentIndexForAnchor(segments, ListenAnchor(first.ordinal, 0)))
        assertEquals(
            0,
            findSegmentIndexForAnchor(segments, ListenAnchor(first.ordinal, first.startOffset.toLong())),
        )
        assertEquals(
            1,
            findSegmentIndexForAnchor(segments, ListenAnchor(first.ordinal, first.endOffset.toLong())),
        )
        assertEquals(2, findSegmentIndexForAnchor(segments, ListenAnchor(first.ordinal, 9999)))
        assertEquals(2, findSegmentIndexForAnchor(segments, ListenAnchor(3, 0)))
        assertNull(
            findSegmentIndexForAnchor(segments, ListenAnchor(5, segments[2].endOffset.toLong())),
        )
        assertNull(findSegmentIndexForAnchor(segments, ListenAnchor(6, 0)))
        assertEquals(0, findSegmentIndexForAnchor(segments, ListenAnchor(0, -5)))
        assertEquals(0, findSegmentIndexForAnchor(segments, ListenAnchor(-1, -5)))
        assertNull(findSegmentIndexForAnchor(emptyList(), ListenAnchor(0, 0)))
    }

    @Test
    fun segmentStartAndConfirmedAnchorsUseNextStartOrCompletedEnd() {
        val segments = segmentBlocks(
            listOf(
                block(0, "One. Two."),
                block(1, "Three."),
            ),
        )
        assertEquals(3, segments.size)
        val first = segments[0]
        val second = segments[1]
        val third = segments[2]

        assertEquals(ListenAnchor(0L, first.startOffset.toLong()), segmentStartAnchor(first))
        assertEquals(ListenAnchor(0L, second.startOffset.toLong()), confirmedAnchorAfterSegment(first, second))
        assertEquals(ListenAnchor(1L, third.startOffset.toLong()), confirmedAnchorAfterSegment(second, third))
        assertEquals(ListenAnchor(0L, second.endOffset.toLong()), confirmedAnchorAfterSegment(second, null))
        assertEquals(ListenAnchor(1L, third.endOffset.toLong()), confirmedAnchorAfterSegment(third, null))
    }

    @Test
    fun nextAndPreviousSentenceIndexWalkSequentially() {
        val segments = segmentBlocks(
            listOf(
                block(0, "Alpha. Beta."),
                block(1, "Gamma."),
            ),
        )
        assertEquals(3, segments.size)

        assertEquals(0, nextSentenceIndex(segments, -1))
        assertEquals(1, nextSentenceIndex(segments, 0))
        assertEquals(2, nextSentenceIndex(segments, 1))
        assertNull(nextSentenceIndex(segments, 2))
        assertNull(nextSentenceIndex(segments, 99))
        assertNull(nextSentenceIndex(emptyList(), -1))

        assertNull(previousSentenceIndex(segments, 0))
        assertNull(previousSentenceIndex(segments, -1))
        assertEquals(0, previousSentenceIndex(segments, 1))
        assertEquals(1, previousSentenceIndex(segments, 2))
        assertEquals(2, previousSentenceIndex(segments, 3))
        assertNull(previousSentenceIndex(segments, 99))
    }

    @Test
    fun paragraphNavigationFindsNextAndPreviousStarts() {
        val segments = segmentBlocks(
            listOf(
                block(0, "First paragraph has two sentences. It ends here."),
                block(1, "Second paragraph is split " + "word ".repeat(20) + "end."),
                block(2, "Third paragraph."),
            ),
            maxChars = 60,
        )
        val firstOfOrdinal1 = segments.indexOfFirst { it.ordinal == 1L }
        val firstOfOrdinal2 = segments.indexOfFirst { it.ordinal == 2L }

        assertTrue(firstOfOrdinal1 > 1)
        assertTrue(firstOfOrdinal2 > firstOfOrdinal1 + 1)
        assertTrue(segments[firstOfOrdinal1].isParagraphStart)
        assertTrue(segments[firstOfOrdinal1 - 1].isParagraphEnd)

        assertEquals(firstOfOrdinal1, nextParagraphStartIndex(segments, 0))
        assertEquals(firstOfOrdinal1, nextParagraphStartIndex(segments, 1))
        assertEquals(firstOfOrdinal2, nextParagraphStartIndex(segments, firstOfOrdinal1))
        assertNull(nextParagraphStartIndex(segments, firstOfOrdinal2))
        assertNull(nextParagraphStartIndex(segments, -1))
        assertNull(nextParagraphStartIndex(segments, 99))

        assertNull(previousParagraphStartIndex(segments, 0))
        assertEquals(0, previousParagraphStartIndex(segments, 1))
        assertEquals(0, previousParagraphStartIndex(segments, firstOfOrdinal1))
        assertEquals(firstOfOrdinal1, previousParagraphStartIndex(segments, firstOfOrdinal2))
        assertNull(previousParagraphStartIndex(segments, -1))
        assertNull(previousParagraphStartIndex(segments, 99))
    }

    @Test
    fun isLastSegmentOfParagraphIsTrueOnlyAtParagraphEnds() {
        val segments = segmentBlocks(
            listOf(
                block(0, "One. Two."),
                block(1, "Three."),
            ),
        )
        assertEquals(3, segments.size)
        assertFalse(isLastSegmentOfParagraph(segments, 0))
        assertTrue(isLastSegmentOfParagraph(segments, 1))
        assertTrue(isLastSegmentOfParagraph(segments, 2))
        assertFalse(isLastSegmentOfParagraph(segments, -1))
        assertFalse(isLastSegmentOfParagraph(segments, 3))
        assertFalse(isLastSegmentOfParagraph(emptyList(), 0))
    }

    @Test
    fun listenCoverageCompleteCoversWindowedAndFullyLoadedCopies() {
        val windowed = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 4L,
            currentRevisionId = 4L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 12L,
            loadedOrdinals = null,
        )
        assertEquals(ListenCoverageStatus.Complete, windowed.status)
        assertEquals(12L, windowed.blockCount)
        assertEquals(emptySet<Long>(), windowed.loadedOrdinals)
        assertEquals(0, windowed.pagesTotal)
        assertEquals(0, windowed.pagesDone)
        assertNull(windowed.reason)

        val loadedAll = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 4L,
            currentRevisionId = 4L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 3L,
            loadedOrdinals = setOf(0L, 1L, 2L),
        )
        assertEquals(ListenCoverageStatus.Complete, loadedAll.status)
        assertEquals(setOf(0L, 1L, 2L), loadedAll.loadedOrdinals)
        assertNull(loadedAll.reason)
    }

    @Test
    fun listenCoverageUnavailableOnMismatchOrEmptyStory() {
        val revisionMismatch = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 5L,
            currentRevisionId = 4L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 10L,
            loadedOrdinals = setOf(0L),
        )
        assertEquals(ListenCoverageStatus.Unavailable, revisionMismatch.status)
        assertEquals("Story changed.", revisionMismatch.reason)

        val workMismatch = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:2",
            revisionId = 5L,
            currentRevisionId = 5L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 10L,
            loadedOrdinals = null,
        )
        assertEquals(ListenCoverageStatus.Unavailable, workMismatch.status)
        assertEquals("Story changed.", workMismatch.reason)

        val unknownRevision = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 5L,
            currentRevisionId = null,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 10L,
            loadedOrdinals = null,
        )
        assertEquals(ListenCoverageStatus.Unavailable, unknownRevision.status)
        assertEquals("Story changed.", unknownRevision.reason)

        val empty = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 5L,
            currentRevisionId = 5L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 0L,
            loadedOrdinals = null,
        )
        assertEquals(ListenCoverageStatus.Unavailable, empty.status)
        assertNull(empty.reason)

        val negative = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 5L,
            currentRevisionId = 5L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = -3L,
            loadedOrdinals = emptySet(),
        )
        assertEquals(ListenCoverageStatus.Unavailable, negative.status)
        assertEquals(0L, negative.blockCount)
    }

    @Test
    fun listenCoverageReportsPartialAndGapStates() {
        val partial = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = true,
            pagesTotal = 5,
            pagesDone = 2,
            blockCount = 4L,
            loadedOrdinals = setOf(0L, 1L),
        )
        assertEquals(ListenCoverageStatus.Partial, partial.status)
        assertNull(partial.reason)
        assertEquals(5, partial.pagesTotal)
        assertEquals(2, partial.pagesDone)

        val partialPagesMissing = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = true,
            pagesTotal = 5,
            pagesDone = 2,
            blockCount = 4L,
            loadedOrdinals = (0L until 4L).toSet(),
        )
        assertEquals(ListenCoverageStatus.Partial, partialPagesMissing.status)

        val partialPagesDone = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = true,
            pagesTotal = 3,
            pagesDone = 3,
            blockCount = 3L,
            loadedOrdinals = (0L until 3L).toSet(),
        )
        assertEquals(ListenCoverageStatus.Complete, partialPagesDone.status)

        val partialPagesDoneMissing = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = true,
            pagesTotal = 3,
            pagesDone = 3,
            blockCount = 3L,
            loadedOrdinals = setOf(0L, 2L),
        )
        assertEquals(ListenCoverageStatus.Gap, partialPagesDoneMissing.status)

        val gap = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 3L,
            loadedOrdinals = setOf(0L, 2L),
        )
        assertEquals(ListenCoverageStatus.Gap, gap.status)
        assertNull(gap.reason)

        val nothingLoaded = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 2L,
            loadedOrdinals = emptySet(),
        )
        assertEquals(ListenCoverageStatus.Gap, nothingLoaded.status)
    }

    @Test
    fun nextListenableSegmentIndexHonoursCoverageAndStopsAtGaps() {
        val segments = segmentBlocks(
            listOf(
                block(0, "Zero."),
                block(1, "One."),
                block(2, "Two."),
            ),
        )
        assertEquals(3, segments.size)
        val complete = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 3L,
            loadedOrdinals = null,
        )
        val loadedCalls = ArrayList<Long>()
        assertEquals(
            1,
            nextListenableSegmentIndex(segments, 0, complete) { ordinal ->
                loadedCalls += ordinal
                ordinal <= 1L
            },
        )
        assertEquals(listOf(1L), loadedCalls)
        assertNull(nextListenableSegmentIndex(segments, 1, complete) { ordinal -> ordinal <= 1L })
        assertEquals(0, nextListenableSegmentIndex(segments, -1, complete) { true })
        assertNull(nextListenableSegmentIndex(segments, 2, complete) { true })
        assertNull(nextListenableSegmentIndex(emptyList(), -1, complete) { true })

        val partial = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = true,
            pagesTotal = 5,
            pagesDone = 2,
            blockCount = 3L,
            loadedOrdinals = setOf(0L, 1L),
        )
        assertEquals(ListenCoverageStatus.Partial, partial.status)
        assertEquals(1, nextListenableSegmentIndex(segments, 0, partial) { it in setOf(0L, 1L) })
        assertNull(nextListenableSegmentIndex(segments, 1, partial) { it in setOf(0L, 1L) })

        val unavailable = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:2",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 3L,
            loadedOrdinals = null,
        )
        assertEquals(ListenCoverageStatus.Unavailable, unavailable.status)
        assertNull(nextListenableSegmentIndex(segments, 0, unavailable) { true })

        val gappedSegments = segmentBlocks(
            listOf(
                block(0, "Zero."),
                block(2, "Two."),
            ),
        )
        val gapCoverage = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 3L,
            loadedOrdinals = setOf(0L, 2L),
        )
        assertEquals(ListenCoverageStatus.Gap, gapCoverage.status)
        assertNull(nextListenableSegmentIndex(gappedSegments, 0, gapCoverage) { true })

        val longBlock = block(0, "word ".repeat(30).trim() + ".")
        val longSegments = segmentBlock(longBlock, 50)
        assertTrue(longSegments.size > 1)
        val sameBlockCoverage = listenCoverage(
            workId = "work:1",
            currentWorkId = "work:1",
            revisionId = 1L,
            currentRevisionId = 1L,
            partial = false,
            pagesTotal = 0,
            pagesDone = 0,
            blockCount = 1L,
            loadedOrdinals = setOf(0L),
        )
        assertEquals(
            1,
            nextListenableSegmentIndex(longSegments, 0, sameBlockCoverage) { it == 0L },
        )
    }

    @Test
    fun coverageLabelsAreConciseAndHonest() {
        val work = "work:1"
        val complete = listenCoverage(work, work, 1L, 1L, false, 0, 0, 2L, null)
        val partial = listenCoverage(work, work, 1L, 1L, true, 4, 1, 2L, setOf(0L))
        val gap = listenCoverage(work, work, 1L, 1L, false, 0, 0, 2L, setOf(0L))
        val changed = listenCoverage(work, work, 2L, 1L, false, 0, 0, 2L, null)
        val empty = listenCoverage(work, work, 1L, 1L, false, 0, 0, 0L, null)

        assertEquals("Complete copy", coverageLabel(complete))
        assertEquals("Loaded pages only", coverageLabel(partial))
        assertEquals("Passage not loaded", coverageLabel(gap))
        assertEquals("Story changed.", coverageLabel(changed))
        assertEquals("Not available", coverageLabel(empty))
    }
}
