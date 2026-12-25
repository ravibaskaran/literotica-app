package com.litapp.core

import com.litapp.data.Anchor
import com.litapp.data.Bookmark
import com.litapp.data.Chapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderTimelineTest {
    private fun chapter(index: Long, title: String, firstOrdinal: Long, blockCount: Long) =
        Chapter(index = index, title = title, firstOrdinal = firstOrdinal, blockCount = blockCount)

    private fun bookmark(
        id: Long,
        ordinal: Long,
        offset: Long = 0L,
        revisionId: Long = 7L,
        chapterIndex: Long = 0L,
        chapterTitle: String = "Opening",
        note: String? = null,
        snippet: String = "A saved passage",
    ) = Bookmark(
        id = id,
        workId = "work:a",
        anchor = Anchor(
            revisionId = revisionId,
            ordinal = ordinal,
            textHash = "hash-$id",
            utf16Offset = offset,
            lead = "lead",
        ),
        note = note,
        snippet = snippet,
        chapterIndex = chapterIndex,
        chapterTitle = chapterTitle,
        createdAt = 1_000L + id,
    )

    private val chapters = listOf(
        chapter(0, "Opening", 0, 10),
        chapter(1, "Middle", 10, 20),
        chapter(2, "Ending", 30, 10),
    )

    @Test
    fun chapterBoundariesBuildOrderedAccessibleItemsWithProgress() {
        val timeline = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = chapters.reversed(),
            loadedBlocks = 40L,
            currentOrdinal = 15L,
            currentOffset = 3L,
            totalBlocks = 40L,
            pagesLoaded = 2,
            pagesTotal = 2,
        )

        assertEquals(3, timeline.totalChapters)
        assertEquals(40L, timeline.totalBlocks)
        assertEquals(40L, timeline.loadedBlocks)
        assertEquals(2, timeline.totalPages)
        assertEquals(37, timeline.percent)
        assertFalse(timeline.partialCoverage)
        assertEquals(15L, timeline.currentOrdinal)
        assertEquals(3L, timeline.currentOffset)
        assertEquals(
            listOf("chapter:0", "chapter:1", "progress", "chapter:2"),
            timeline.items.map { it.id },
        )
        assertEquals(
            listOf(
                "Chapter 1, Opening, starts at paragraph 1, finished",
                "Chapter 2, Middle, starts at paragraph 11, current chapter",
                "Current position, paragraph 16, Middle, 37 percent read",
                "Chapter 3, Ending, starts at paragraph 31, unread",
            ),
            timeline.items.map { it.label },
        )
        assertTrue(timeline.items.all { it.loaded })
        assertEquals(ReaderTimelineKind.Progress, timeline.items[2].kind)
        assertEquals(15L, timeline.items[2].anchorOrdinal)
        assertEquals(3L, timeline.items[2].anchorUtf16Offset)
    }

    @Test
    fun bookmarksAreMergedByPositionWithReadableLabels() {
        val timeline = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = listOf(chapter(0, "Opening", 0, 10), chapter(1, "Middle", 10, 20)),
            loadedBlocks = 40L,
            bookmarks = listOf(
                bookmark(
                    id = 2,
                    ordinal = 20,
                    offset = 4,
                    chapterIndex = 1,
                    chapterTitle = "Middle",
                    note = "Remember this",
                ),
                bookmark(
                    id = 1,
                    ordinal = 3,
                    offset = 1,
                    chapterIndex = 0,
                    chapterTitle = "Opening",
                    snippet = "Opening line",
                ),
            ),
            currentOrdinal = 5L,
            totalBlocks = 40L,
        )

        assertEquals(
            listOf("chapter:0", "bookmark:1", "progress", "chapter:1", "bookmark:2"),
            timeline.items.map { it.id },
        )
        val openingBookmark = timeline.items[1]
        assertEquals(ReaderTimelineKind.Bookmark, openingBookmark.kind)
        assertEquals("Bookmark in Opening, paragraph 4", openingBookmark.label)
        assertEquals("Opening line", openingBookmark.title)
        assertEquals(1L, openingBookmark.bookmarkId)
        assertEquals(0L, openingBookmark.chapterIndex)
        assertEquals(3L, openingBookmark.anchorOrdinal)
        assertEquals(1L, openingBookmark.anchorUtf16Offset)
        assertTrue(openingBookmark.loaded)

        val middleBookmark = timeline.items[4]
        assertEquals("Bookmark in Middle, paragraph 21, note: Remember this", middleBookmark.label)
        assertEquals("Remember this", middleBookmark.title)
        assertEquals(20L, middleBookmark.anchorOrdinal)
        assertEquals(4L, middleBookmark.anchorUtf16Offset)
        assertTrue(middleBookmark.loaded)
        assertEquals(
            "Current position, paragraph 6, Opening, 12 percent read",
            timeline.items[2].label,
        )
    }

    @Test
    fun unknownTotalsStayUnknown() {
        val timeline = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = listOf(chapter(0, "Opening", 0, 10)),
            loadedBlocks = 10L,
            currentOrdinal = 4L,
            partial = true,
            pagesLoaded = 2,
            pagesTotal = 6,
        )

        assertNull(timeline.totalBlocks)
        assertNull(timeline.totalChapters)
        assertNull(timeline.percent)
        assertEquals(6, timeline.totalPages)
        assertEquals(2, timeline.pagesLoaded)
        assertTrue(timeline.partialCoverage)
        assertEquals(
            listOf(
                "Chapter 1, Opening, starts at paragraph 1, current chapter",
                "Current position, paragraph 5, Opening",
            ),
            timeline.items.map { it.label },
        )

        val unknownPages = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = listOf(chapter(0, "Opening", 0, 10)),
            loadedBlocks = 10L,
            currentOrdinal = 2L,
            totalBlocks = 10L,
            partial = true,
            pagesLoaded = 1,
            pagesTotal = 0,
        )
        assertNull(unknownPages.totalPages)
        assertNull(unknownPages.totalChapters)
        assertNull(unknownPages.percent)
        assertEquals(10L, unknownPages.totalBlocks)
        assertTrue(unknownPages.partialCoverage)
    }

    @Test
    fun partialCoverageNeverTreatsMissingPagesOrChaptersAsRead() {
        val timeline = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = listOf(
                chapter(0, "Loaded chapter", 0, 10),
                chapter(1, "Missing chapter", 50, 10),
            ),
            loadedBlocks = 20L,
            bookmarks = listOf(
                bookmark(id = 3, ordinal = 12, chapterIndex = 0, chapterTitle = "Loaded chapter"),
                bookmark(id = 4, ordinal = 60, chapterIndex = 1, chapterTitle = "Missing chapter"),
            ),
            currentOrdinal = 5L,
            totalBlocks = 100L,
            totalChapters = 2,
            partial = true,
            pagesLoaded = 1,
            pagesTotal = 4,
        )

        assertEquals(100L, timeline.totalBlocks)
        assertEquals(2, timeline.totalChapters)
        assertEquals(4, timeline.totalPages)
        assertTrue(timeline.partialCoverage)
        assertNull(timeline.percent)
        assertEquals(
            listOf("chapter:0", "progress", "bookmark:3", "chapter:1", "bookmark:4"),
            timeline.items.map { it.id },
        )

        val missingChapter = timeline.items.first { it.id == "chapter:1" }
        assertFalse(missingChapter.loaded)
        assertEquals(
            "Chapter 2, Missing chapter, starts at paragraph 51, not loaded yet",
            missingChapter.label,
        )
        assertFalse(missingChapter.label.contains("finished"))
        assertFalse(missingChapter.label.contains("current chapter"))

        val missingBookmark = timeline.items.first { it.id == "bookmark:4" }
        assertFalse(missingBookmark.loaded)
        assertEquals(
            "Bookmark in Missing chapter, paragraph 61, not loaded yet",
            missingBookmark.label,
        )

        val loadedBookmark = timeline.items.first { it.id == "bookmark:3" }
        assertTrue(loadedBookmark.loaded)
        val progress = timeline.items.first { it.id == "progress" }
        assertTrue(progress.loaded)
        assertEquals("Current position, paragraph 6, Loaded chapter", progress.label)
        assertFalse(progress.label.contains("percent read"))

        val preview = previewTimelineJump("work:a", 7L, timeline.items, "chapter:1")
        assertNull(preview.target)
        assertFalse(preview.canConfirm)
        assertEquals("That passage isn't loaded yet.", preview.message)
        assertNull(confirmTimelineJump(preview))
    }

    @Test
    fun longWorkKeepsFullProgressWhilePartialLongWorkStaysHonest() {
        val longChapters = (0 until 100).map { index ->
            chapter(index.toLong(), "Part ${index + 1}", index * 50L, 50L)
        }
        val complete = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = longChapters,
            loadedBlocks = 5_000L,
            currentOrdinal = 2_500L,
            totalBlocks = 5_000L,
            pagesLoaded = 100,
            pagesTotal = 100,
        )

        assertEquals(100, complete.totalChapters)
        assertEquals(5_000L, complete.totalBlocks)
        assertEquals(50, complete.percent)
        assertFalse(complete.partialCoverage)
        assertEquals(101, complete.items.size)
        assertEquals(
            "Chapter 51, Part 51, starts at paragraph 2501, current chapter",
            complete.items.first { it.id == "chapter:50" }.label,
        )
        assertEquals(
            "Current position, paragraph 2501, Part 51, 50 percent read",
            complete.items.first { it.id == "progress" }.label,
        )

        val partial = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = longChapters,
            loadedBlocks = 1_000L,
            currentOrdinal = 900L,
            totalBlocks = 5_000L,
            partial = true,
            pagesLoaded = 20,
            pagesTotal = 100,
        )

        assertNull(partial.totalChapters)
        assertNull(partial.percent)
        assertTrue(partial.partialCoverage)
        val missing = partial.items.first { it.id == "chapter:30" }
        assertFalse(missing.loaded)
        assertEquals(
            "Chapter 31, Part 31, starts at paragraph 1501, not loaded yet",
            missing.label,
        )
        assertEquals(
            "Current position, paragraph 901, Part 19",
            partial.items.first { it.id == "progress" }.label,
        )
    }

    @Test
    fun oldRevisionBookmarkIsUnavailableAndExplained() {
        val timeline = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = listOf(chapter(0, "Opening", 0, 10)),
            loadedBlocks = 10L,
            bookmarks = listOf(bookmark(id = 9, ordinal = 2, revisionId = 6)),
            currentOrdinal = 0L,
            totalBlocks = 10L,
        )

        val item = timeline.items.first { it.id == "bookmark:9" }
        assertFalse(item.loaded)
        assertEquals(6L, item.revisionId)
        assertEquals(
            "Bookmark in Opening, paragraph 3, from an earlier copy",
            item.label,
        )
        val preview = previewTimelineJump("work:a", 7L, timeline.items, "bookmark:9")
        assertNull(preview.target)
        assertFalse(preview.canConfirm)
        assertEquals("That timeline item is from an earlier copy.", preview.message)
        assertNull(confirmTimelineJump(preview))
    }

    @Test
    fun staleCurrentPositionOnUnloadedPageIsNotTreatedAsRead() {
        val timeline = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = listOf(chapter(0, "Opening", 0, 10)),
            loadedBlocks = 10L,
            currentOrdinal = 20L,
            totalBlocks = 100L,
            partial = true,
            pagesLoaded = 1,
            pagesTotal = 5,
        )

        val progress = timeline.items.first { it.id == "progress" }
        assertFalse(progress.loaded)
        assertEquals("Current position, paragraph 21, not loaded yet", progress.label)
        assertFalse(progress.label.contains("percent read"))
        assertNull(timeline.percent)

        val preview = previewTimelineJump("work:a", 7L, timeline.items, "progress")
        assertNull(preview.target)
        assertEquals("That passage isn't loaded yet.", preview.message)
    }

    @Test
    fun previewThenConfirmJumpsOnlyToValidSelectedItem() {
        val timeline = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = listOf(chapter(0, "Opening", 0, 10)),
            loadedBlocks = 40L,
            bookmarks = listOf(bookmark(id = 2, ordinal = 12, offset = 4)),
            currentOrdinal = 5L,
            totalBlocks = 40L,
        )

        val preview = previewTimelineJump("work:a", 7L, timeline.items, "bookmark:2")
        assertEquals("bookmark:2", preview.selectionId)
        assertTrue(preview.canConfirm)
        assertNull(preview.message)
        val target = confirmTimelineJump(preview)
        assertEquals(
            TimelineJumpTarget(
                workId = "work:a",
                revisionId = 7L,
                ordinal = 12L,
                utf16Offset = 4L,
                itemId = "bookmark:2",
                label = "Bookmark in Opening, paragraph 13",
            ),
            target,
        )
        assertNull(confirmTimelineJump(preview.copy(selectionId = "chapter:0")))

        val missing = previewTimelineJump("work:a", 7L, timeline.items, "bookmark:999")
        assertNull(missing.target)
        assertFalse(missing.canConfirm)
        assertNull(confirmTimelineJump(missing))
        assertEquals("That timeline item is no longer available.", missing.message)

        val wrongRevision = previewTimelineJump("work:a", 8L, timeline.items, "chapter:0")
        assertNull(wrongRevision.target)
        assertFalse(wrongRevision.canConfirm)
        assertEquals("That timeline item is from an earlier copy.", wrongRevision.message)
    }

    @Test
    fun emptyWorkProducesNoItemsAndNoGuessedTotals() {
        val timeline = buildReaderTimeline(
            workId = "work:a",
            revisionId = 7L,
            chapters = emptyList(),
            loadedBlocks = 0L,
        )

        assertTrue(timeline.items.isEmpty())
        assertNull(timeline.totalChapters)
        assertNull(timeline.totalBlocks)
        assertNull(timeline.totalPages)
        assertNull(timeline.percent)
        assertNull(timeline.currentOrdinal)
        assertEquals(0L, timeline.currentOffset)
        assertFalse(timeline.partialCoverage)
    }
}
