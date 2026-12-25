package com.litapp.core

import com.litapp.data.Block
import com.litapp.data.Chapter
import com.litapp.data.ReaderManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaginatedReadingModelTest {

    private fun block(ordinal: Long, text: String) = Block(ordinal = ordinal, chapterIndex = 0L, text = text)

    private fun assertCoversExactly(
        layout: PaginatedReadingLayout,
        blocks: List<Block>,
    ) {
        val expected = blocks.associateBy { it.ordinal }
        val segmentsByOrdinal = LinkedHashMap<Long, MutableList<DisplaySegment>>()
        layout.pages.forEachIndexed { pageIndex, page ->
            assertEquals(pageIndex, page.index)
            assertTrue("display page must not be empty", page.segments.isNotEmpty())
            assertEquals(
                ReadingAnchorPosition(page.segments.first().ordinal, page.segments.first().startOffset),
                page.startAnchor,
            )
            assertEquals(page.segments.sumOf { it.endOffset - it.startOffset }, page.charCount)
            assertEquals(page.segments.sumOf { it.text.length }, page.charCount)
            assertEquals(page.segments.map { it.ordinal }.distinct().size, page.paragraphCount)
            page.segments.forEach { segment ->
                val list = segmentsByOrdinal.getOrPut(segment.ordinal) { mutableListOf() }
                list += segment
            }
        }
        assertEquals(expected.keys.sorted(), segmentsByOrdinal.keys.sorted())
        assertEquals(
            expected.keys.sorted(),
            layout.pages.flatMap { page -> page.segments.map { it.ordinal } }.distinct(),
        )
        expected.forEach { (ordinal, source) ->
            val segments = segmentsByOrdinal.getValue(ordinal)
            var cursor = 0
            segments.forEachIndexed { index, segment ->
                assertEquals(ordinal, segment.ordinal)
                assertEquals(cursor, segment.startOffset)
                assertEquals(segment.text, source.text.substring(segment.startOffset, segment.endOffset))
                assertEquals(index > 0, segment.continuesFromPrevious)
                assertEquals(index < segments.lastIndex, segment.continuesOnNext)
                if (source.text.isNotEmpty()) assertTrue(segment.text.isNotEmpty())
                cursor = segment.endOffset
            }
            assertEquals(source.text.length, cursor)
        }
    }

    @Test
    fun paginationCoversEveryParagraphExactlyOnceAndMapsEverySegmentStart() {
        val blocks = listOf(
            block(0, "A short opening paragraph."),
            block(1, "This second paragraph is deliberately long so it must be split across display pages without losing any characters."),
            block(2, "Next short paragraph."),
            block(3, "Another paragraph that is a little longer than the previous one."),
            block(4, "Ending."),
        )
        val layout = paginateBlocks(
            blocks = blocks,
            options = PaginationOptions(charBudget = 50, paragraphGapChars = 6),
        )

        assertCoversExactly(layout, blocks)
        assertTrue(layout.sourceComplete)
        assertEquals(5, layout.loadedBlockCount)
        assertEquals(5L, layout.expectedBlockCount)
        assertEquals(0, layout.providerPagesTotal)
        assertTrue(layout.displayPageCount > 1)
        layout.pages.forEach { page ->
            assertTrue("page exceeds budget: ${page.charCount}", page.charCount <= 50)
        }

        layout.pages.forEachIndexed { pageIndex, page ->
            page.segments.forEach { segment ->
                val mapped = displayPageForAnchor(
                    layout,
                    ReadingAnchorPosition(segment.ordinal, segment.startOffset),
                )
                assertEquals(pageIndex, mapped)
            }
        }
        assertEquals("Display page 1 of ${layout.displayPageCount}", displayPageLabel(layout, 0))
    }

    @Test
    fun longParagraphSplitsAcrossPagesWithoutSkippingOrRepeatingText() {
        val text = "abcdefghijklmnopqrstuvwxyz0123456789"
        val blocks = listOf(block(0, text))
        val layout = paginateBlocks(
            blocks = blocks,
            options = PaginationOptions(charBudget = 10, paragraphGapChars = 0),
        )

        assertCoversExactly(layout, blocks)
        assertEquals(4, layout.displayPageCount)
        assertEquals(listOf(10, 10, 10, 6), layout.pages.map { it.charCount })
        assertEquals(listOf(0, 10, 20, 30), layout.pages.map { it.startAnchor.utf16Offset })
        layout.pages.forEach { page ->
            assertEquals(0L, page.startAnchor.ordinal)
            assertEquals(1, page.segments.size)
        }
        assertFalse(layout.pages.first().segments.first().continuesFromPrevious)
        assertTrue(layout.pages.first().segments.first().continuesOnNext)
        assertTrue(layout.pages.last().segments.first().continuesFromPrevious)
        assertFalse(layout.pages.last().segments.first().continuesOnNext)

        assertEquals(0, displayPageForAnchor(layout, ReadingAnchorPosition(0, 0)))
        assertEquals(1, displayPageForAnchor(layout, ReadingAnchorPosition(0, 10)))
        assertEquals(1, displayPageForAnchor(layout, ReadingAnchorPosition(0, 15)))
        assertEquals(3, displayPageForAnchor(layout, ReadingAnchorPosition(0, 35)))
        assertEquals(3, displayPageForAnchor(layout, ReadingAnchorPosition(0, 36)))
        assertEquals(3, displayPageForAnchor(layout, ReadingAnchorPosition(0, 999)))
        assertNull(displayPageForAnchor(layout, ReadingAnchorPosition(9, 0)))
        assertEquals(ReadingAnchorPosition(0, 10), anchorForDisplayPage(layout, 1))
        assertNull(anchorForDisplayPage(layout, -1))
        assertNull(anchorForDisplayPage(layout, 4))

        layout.pages.indices.forEach { pageIndex ->
            val start = anchorForDisplayPage(layout, pageIndex)!!
            assertEquals(pageIndex, displayPageForAnchor(layout, start))
        }
        assertEquals(2, displayPageForAnchor(layout, 0L, 25L))
    }

    @Test
    fun longParagraphSplittingNeverCutsASurrogatePair() {
        val emojiText = "ab\uD83D\uDE00cd"
        val blocks = listOf(block(0, emojiText))
        val layout = paginateBlocks(
            blocks = blocks,
            options = PaginationOptions(charBudget = 3, paragraphGapChars = 0),
        )

        assertCoversExactly(layout, blocks)
        assertEquals(3, layout.displayPageCount)
        assertEquals(listOf("ab", "\uD83D\uDE00c", "d"), layout.pages.map { it.segments.first().text })
        layout.pages.flatMap { it.segments }.forEach { segment ->
            if (segment.startOffset > 0) {
                assertFalse(
                    Character.isHighSurrogate(emojiText[segment.startOffset - 1]) &&
                        Character.isLowSurrogate(emojiText[segment.startOffset]),
                )
            }
            if (segment.endOffset < emojiText.length) {
                assertFalse(
                    Character.isHighSurrogate(emojiText[segment.endOffset - 1]) &&
                        Character.isLowSurrogate(emojiText[segment.endOffset]),
                )
            }
        }
    }

    @Test
    fun shortParagraphsStayIntactAndParagraphGapCountsTowardTheBudget() {
        val pair = listOf(block(0, "aaaa"), block(1, "bbbb"))
        val tight = paginateBlocks(pair, PaginationOptions(charBudget = 10, paragraphGapChars = 3))
        val loose = paginateBlocks(pair, PaginationOptions(charBudget = 10, paragraphGapChars = 2))

        assertCoversExactly(tight, pair)
        assertCoversExactly(loose, pair)
        assertEquals(2, tight.displayPageCount)
        assertEquals(1, loose.displayPageCount)
        assertEquals(8, loose.pages.first().charCount)
        assertEquals(2, loose.pages.first().paragraphCount)
        assertTrue(
            loose.pages.flatMap { it.segments }.all { !it.continuesFromPrevious && !it.continuesOnNext },
        )

        val blocks = listOf(block(0, "aaaaa"), block(1, "bbbbbb"))
        val notSplit = paginateBlocks(blocks, PaginationOptions(charBudget = 10, paragraphGapChars = 0))
        assertCoversExactly(notSplit, blocks)
        assertEquals(2, notSplit.displayPageCount)
        assertTrue(notSplit.pages.flatMap { it.segments }.all { !it.continuesOnNext && !it.continuesFromPrevious })
        assertEquals(listOf(5, 6), notSplit.pages.map { it.charCount })
    }

    @Test
    fun anchorMapsAcrossProfileBudgetsAndStableRestart() {
        val blocks = (0 until 8).map { index ->
            block(index.toLong(), "Paragraph $index " + "word ".repeat((index % 3) + 4))
        }
        val anchor = ReadingAnchorPosition(4, 5)
        val largeBudget = paginateBlocks(
            blocks,
            PaginationOptions(charBudget = 400, paragraphGapChars = 10),
        )
        val smallBudgetOptions = PaginationOptions(charBudget = 60, paragraphGapChars = 8)
        val smallBudget = paginateBlocks(blocks, smallBudgetOptions)
        val mediumBudget = paginateBlocks(
            blocks,
            PaginationOptions(charBudget = 120, paragraphGapChars = 12),
        )

        assertCoversExactly(largeBudget, blocks)
        assertCoversExactly(smallBudget, blocks)
        assertCoversExactly(mediumBudget, blocks)
        assertTrue(smallBudget.displayPageCount > largeBudget.displayPageCount)

        listOf(largeBudget, smallBudget, mediumBudget).forEach { layout ->
            val pageIndex = displayPageForAnchor(layout, anchor)
            assertNotNull(pageIndex)
            val page = layout.page(pageIndex!!)!!
            assertTrue(
                page.segments.any { segment ->
                    segment.ordinal == anchor.ordinal &&
                        anchor.utf16Offset >= segment.startOffset &&
                        anchor.utf16Offset < segment.endOffset
                },
            )
            val pageStart = anchorForDisplayPage(layout, pageIndex)!!
            assertEquals(pageIndex, displayPageForAnchor(layout, pageStart))
            assertEquals(pageIndex, displayPageForAnchor(layout, anchor.ordinal, anchor.utf16Offset.toLong()))
            val resolution = resolveDisplayPage(layout, anchor)
            assertTrue(resolution.exact)
            assertEquals(pageIndex, resolution.pageIndex)
            assertNull(resolution.message)
        }

        // Stored anchor is read-only input; rebuild (restart) produces the same mapping.
        assertEquals(4L, anchor.ordinal)
        assertEquals(5, anchor.utf16Offset)
        val restarted = paginateBlocks(blocks, smallBudgetOptions)
        assertEquals(smallBudget, restarted)
        assertEquals(displayPageForAnchor(smallBudget, anchor), displayPageForAnchor(restarted, anchor))
    }

    @Test
    fun incompleteSourceCoverageRemainsNavigableAndReportsItsLimit() {
        val blocks = listOf(
            block(0, "zero"),
            block(2, "two"),
            block(5, "five"),
        )
        val layout = paginateBlocks(
            blocks = blocks,
            options = PaginationOptions(charBudget = 6, paragraphGapChars = 1),
            workId = "lit:gap",
            revisionId = 9L,
            expectedBlockCount = 8L,
            providerPagesTotal = 12,
            providerPagesLoaded = 3,
            providerPartial = true,
        )

        assertCoversExactly(layout, blocks)
        assertFalse(layout.sourceComplete)
        assertTrue(layout.isPartialCoverage)
        assertEquals(3, layout.loadedBlockCount)
        assertEquals(8L, layout.expectedBlockCount)
        assertEquals(3, layout.displayPageCount)
        assertEquals(listOf(0L, 2L, 5L), layout.pages.flatMap { it.segments }.map { it.ordinal })
        assertEquals("lit:gap", layout.workId)
        assertEquals(9L, layout.revisionId)

        val coverage = displayCoverageLabel(layout)
        assertNotNull(coverage)
        assertTrue(coverage!!.contains("3 of 8"))

        val exact = resolveDisplayPage(layout, ReadingAnchorPosition(2, 1))
        assertTrue(exact.exact)
        assertEquals(1, exact.pageIndex)
        assertNull(exact.message)

        assertNull(displayPageForAnchor(layout, ReadingAnchorPosition(1, 0)))
        val missing = resolveDisplayPage(layout, ReadingAnchorPosition(1, 0))
        assertFalse(missing.exact)
        assertEquals(0, missing.pageIndex)
        assertNotNull(missing.message)
        assertTrue(missing.message!!.contains("nearest display page"))

        val beyond = resolveDisplayPage(layout, ReadingAnchorPosition(6, 0))
        assertFalse(beyond.exact)
        assertEquals(2, beyond.pageIndex)

        val beforeFirst = resolveDisplayPage(
            paginateBlocks(
                blocks = listOf(block(4, "four")),
                expectedBlockCount = 6L,
            ),
            ReadingAnchorPosition(0, 0),
        )
        assertFalse(beforeFirst.exact)
        assertEquals(0, beforeFirst.pageIndex)

        val empty = paginateBlocks(emptyList(), expectedBlockCount = 0L)
        assertEquals(0, empty.displayPageCount)
        assertTrue(empty.sourceComplete)
        assertNull(displayCoverageLabel(empty))
        assertNull(displayPageForAnchor(empty, ReadingAnchorPosition(0, 0)))
        val emptyResolution = resolveDisplayPage(empty, ReadingAnchorPosition(0, 0))
        assertNull(emptyResolution.pageIndex)
        assertFalse(emptyResolution.exact)
        assertNotNull(emptyResolution.message)

        val emptyPartial = paginateBlocks(emptyList(), expectedBlockCount = 5L)
        assertFalse(emptyPartial.sourceComplete)
        assertTrue(displayCoverageLabel(emptyPartial)!!.contains("0 of 5"))
    }

    @Test
    fun displayPageLabelsRemainSeparateFromProviderPages() {
        val manifest = ReaderManifest(
            workId = "lit:work",
            revisionId = 42L,
            blockCount = 6L,
            chapters = listOf(Chapter(index = 0L, title = "One", firstOrdinal = 0L, blockCount = 6L)),
            partial = true,
            pagesTotal = 7,
            pagesDone = 3,
        )
        val blocks = (0 until 6).map { index ->
            block(index.toLong(), "Paragraph number $index with several words.")
        }
        val layout = paginateReading(
            manifest = manifest,
            blocks = blocks,
            options = PaginationOptions(charBudget = 40, paragraphGapChars = 5),
        )

        assertEquals("lit:work", layout.workId)
        assertEquals(42L, layout.revisionId)
        assertTrue(layout.sourceComplete)
        assertEquals(6, layout.loadedBlockCount)
        assertEquals(7, layout.providerPagesTotal)
        assertEquals(3, layout.providerPagesLoaded)
        assertTrue(layout.providerPartial)
        assertTrue(layout.displayPageCount > 1)
        assertTrue(layout.displayPageCount != layout.providerPagesTotal)

        assertEquals(
            "Display page 1 of ${layout.displayPageCount}",
            displayPageLabel(layout, 0),
        )
        assertEquals(
            "Display page ${layout.displayPageCount} of ${layout.displayPageCount}",
            displayPageLabel(layout, 99),
        )
        assertEquals("Website page 4 of 7 · 3 loaded", providerPageLabel(layout, 4))
        assertEquals(
            "Website page 4 of 7 · 3 loaded",
            providerPageLabel(
                providerPage = 4,
                providerPagesTotal = 7,
                providerPagesLoaded = 3,
                partial = true,
            ),
        )
        assertEquals(
            "Website page 4 of 7",
            providerPageLabel(
                providerPage = 4,
                providerPagesTotal = 7,
                providerPagesLoaded = 7,
                partial = false,
            ),
        )
        assertNull(providerPageLabel(providerPage = 1, providerPagesTotal = 0))
        assertEquals("No display pages", displayPageLabel(0, 0))

        val smallerPages = paginateReading(
            manifest = manifest,
            blocks = blocks,
            options = PaginationOptions(charBudget = 10, paragraphGapChars = 0),
        )
        assertTrue(smallerPages.displayPageCount > layout.displayPageCount)
        assertEquals(layout.providerPagesTotal, smallerPages.providerPagesTotal)
        assertEquals(layout.providerPagesLoaded, smallerPages.providerPagesLoaded)
        assertEquals(providerPageLabel(layout, 4), providerPageLabel(smallerPages, 4))
        assertTrue(displayPageLabel(smallerPages, 0) != displayPageLabel(layout, 0))
    }

    @Test
    fun unsortedDuplicateAndEmptyBlocksStayDeterministic() {
        val blocks = listOf(
            block(2, "third"),
            block(0, "first"),
            block(2, "duplicate ignored"),
            block(1, "second"),
            block(3, ""),
            block(4, "fourth"),
        )
        val layout = paginateBlocks(
            blocks = blocks,
            options = PaginationOptions(charBudget = 100, paragraphGapChars = 0),
        )
        val expected = listOf(
            block(0, "first"),
            block(1, "second"),
            block(2, "third"),
            block(3, ""),
            block(4, "fourth"),
        )

        assertCoversExactly(layout, expected)
        val segments = layout.pages.flatMap { it.segments }
        assertEquals(listOf(0L, 1L, 2L, 3L, 4L), segments.map { it.ordinal })
        assertEquals("firstsecondthirdfourth", segments.joinToString("") { it.text })
        assertEquals(0, displayPageForAnchor(layout, ReadingAnchorPosition(3, 0)))
    }
}
