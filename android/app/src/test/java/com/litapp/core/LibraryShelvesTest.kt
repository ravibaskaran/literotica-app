package com.litapp.core

import com.litapp.data.ReadingStateRow
import com.litapp.data.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryShelvesTest {

    private fun work(
        id: String,
        title: String = "Title $id",
        author: String = "Author",
        category: String = "Romance",
        contentType: String = "story",
        wordCount: Long = 2200,
    ) = Work(
        id = id,
        coverKey = id,
        title = title,
        author = author,
        category = category,
        contentType = contentType,
        wordCount = wordCount,
        blockCount = 10,
        chapterCount = 1,
        revisionId = 1,
    )

    private fun item(id: Int, slug: String = "part-$id") =
        LiveSeriesItem(id = id, title = "Part $id", slug = slug)

    private fun series(id: Int, order: List<Int>, items: List<LiveSeriesItem>) =
        LiveSeriesInfo(id = id, title = "Series $id", url = "series-$id", order = order, items = items)

    private fun shelf(shelves: List<LibraryShelf>, id: String): LibraryShelf =
        shelves.first { it.id == id }

    private fun completed(id: String, at: Long) = ReadingStateRow(
        workId = id,
        status = "completed",
        source = "explicit",
        markUpdatedAt = at,
    )

    private fun unreadMark(id: String, at: Long, positionAt: Long = at) = ReadingStateRow(
        workId = id,
        status = "unread",
        source = "explicit",
        markUpdatedAt = at,
        positionUpdatedAt = positionAt,
        positionOrdinal = 0,
        positionBlockCount = 4,
    )

    private fun openedOnly(id: String, at: Long) = ReadingStateRow(
        workId = id,
        positionUpdatedAt = at,
        positionOrdinal = 0,
        positionBlockCount = 4,
    )

    @Test
    fun emptyLibraryReturnsAllShelvesWithHonestEmptyFlags() {
        val shelves = buildLibraryShelves(emptyList())
        assertEquals(
            listOf("short_reads", "long_reads", "unfinished_series", "recently_completed", "frequent_authors"),
            shelves.map { it.id },
        )
        assertTrue(shelves.all { it.empty })
        assertTrue(shelves.all { it.workIds.isEmpty() })
        assertTrue(shelves.all { it.title.isNotBlank() && it.reason.isNotBlank() })
    }

    @Test
    fun shortAndLongReadsUseKnownEstimatesAndLeaveUnknownLengthsOut() {
        val works = listOf(
            work("lit:ten", title = "Ten", wordCount = 2200),
            work("lit:thirty", title = "Thirty", wordCount = 6600),
            work("lit:mid", title = "Mid", wordCount = 6820),
            work("lit:sixty", title = "Sixty", wordCount = 13200),
            work("lit:long", title = "Long", wordCount = 13201),
            work("lit:longer", title = "Longer", wordCount = 14300),
            work("lit:unknown", title = "Unknown", wordCount = 0),
            work("lit:audio", title = "Audio", contentType = "audio", wordCount = 2200),
            work("lit:poetry", title = "Poetry", contentType = "poetry", wordCount = 2200),
        )
        val shelves = buildLibraryShelves(works)
        val shortReads = shelf(shelves, "short_reads")
        val longReads = shelf(shelves, "long_reads")
        assertEquals(listOf("lit:ten", "lit:thirty"), shortReads.workIds)
        assertEquals(listOf("lit:longer", "lit:long"), longReads.workIds)
        assertFalse(shortReads.empty)
        assertFalse(longReads.empty)
        assertFalse("lit:unknown" in shortReads.workIds || "lit:unknown" in longReads.workIds)
        assertFalse("lit:audio" in shortReads.workIds)
        assertFalse("lit:poetry" in shortReads.workIds)
    }

    @Test
    fun onlyUnknownLengthsLeaveLengthShelvesHonestlyEmpty() {
        val shelves = buildLibraryShelves(listOf(work("lit:unknown", wordCount = 0)))
        assertTrue(shelf(shelves, "short_reads").empty)
        assertTrue(shelf(shelves, "long_reads").empty)
    }

    @Test
    fun deduplicatesWorksByWorkIdUsingFirstOccurrence() {
        val works = listOf(
            work("lit:a", title = "Alpha", wordCount = 2200),
            work("lit:a", title = "Duplicate", wordCount = 99999),
            work("lit:b", title = "Beta", wordCount = 2200),
        )
        val shelves = buildLibraryShelves(works)
        assertEquals(listOf("lit:a", "lit:b"), shelf(shelves, "short_reads").workIds)
        assertTrue(shelf(shelves, "long_reads").empty)
    }

    @Test
    fun recentlyCompletedUsesCompletionMarksOnlyAndExplicitUnreadWins() {
        val works = listOf(
            work("lit:doneOld", title = "Done Old"),
            work("lit:doneNew", title = "Done New"),
            work("lit:opened", title = "Opened"),
            work("lit:unreadMark", title = "Unread Mark"),
            work("lit:completedNewerPosition", title = "Completed Newer Position"),
        )
        val states = mapOf(
            "lit:doneOld" to completed("lit:doneOld", 100),
            "lit:doneNew" to completed("lit:doneNew", 200),
            "lit:opened" to openedOnly("lit:opened", 300),
            "lit:unreadMark" to unreadMark("lit:unreadMark", at = 400, positionAt = 300),
            "lit:completedNewerPosition" to ReadingStateRow(
                workId = "lit:completedNewerPosition",
                status = "completed",
                source = "explicit",
                markUpdatedAt = 150,
                positionUpdatedAt = 500,
                positionOrdinal = 0,
                positionBlockCount = 2,
            ),
        )
        val shelves = buildLibraryShelves(works, states)
        assertEquals(
            listOf("lit:doneNew", "lit:completedNewerPosition", "lit:doneOld"),
            shelf(shelves, "recently_completed").workIds,
        )
        val limited = buildLibraryShelves(works, states, recentlyCompletedLimit = 1)
        assertEquals(listOf("lit:doneNew"), shelf(limited, "recently_completed").workIds)
    }

    @Test
    fun unfinishedSeriesShowsNextUnreadAndRespectsExplicitUnread() {
        val seriesList = listOf(
            series(
                id = 1,
                order = listOf(1, 2, 3),
                items = listOf(item(1), item(2), item(3)),
            ),
            series(
                id = 2,
                order = listOf(4, 5),
                items = listOf(item(4), item(5)),
            ),
            series(
                id = 3,
                order = listOf(6, 7),
                items = listOf(item(6), item(7)),
            ),
            series(
                id = 4,
                order = emptyList(),
                items = listOf(item(8)),
            ),
            series(
                id = 5,
                order = listOf(9, 10),
                items = listOf(item(9), item(10)),
            ),
        )
        val states = mapOf(
            "lit:part-1" to completed("lit:part-1", 100),
            // Explicit unread keeps part 4 unstarted even though an older position exists.
            "lit:part-4" to unreadMark("lit:part-4", at = 200, positionAt = 100),
            "lit:part-6" to completed("lit:part-6", 100),
            "lit:part-7" to completed("lit:part-7", 150),
            "lit:part-9" to completed("lit:part-9", 100),
        )
        val shelves = buildLibraryShelves(emptyList(), states, seriesList)
        assertEquals(
            listOf("lit:part-2", "lit:part-10"),
            shelf(shelves, "unfinished_series").workIds,
        )
    }

    @Test
    fun frequentAuthorsGroupsCaseInsensitivelyAndSkipsCompletedWorks() {
        val works = listOf(
            work("lit:a1", title = "Alpha One", author = "Prolific"),
            work("lit:a2", title = "Alpha Two", author = "prolific"),
            work("lit:a3", title = "Alpha Three", author = "Prolific"),
            work("lit:b1", title = "Beta One", author = "Second"),
            work("lit:b2", title = "Beta Two", author = "Second"),
            work("lit:c1", title = "Gamma", author = "Solo"),
        )
        val states = mapOf("lit:a3" to completed("lit:a3", 100))
        val shelves = buildLibraryShelves(works, states)
        assertEquals(
            listOf("lit:a1", "lit:a2", "lit:b1", "lit:b2"),
            shelf(shelves, "frequent_authors").workIds,
        )
    }

    @Test
    fun recomputesDeterministicallyAfterEditsAndRemoval() {
        val w1 = work("lit:w1", title = "First", author = "A", wordCount = 2200)
        val w2 = work("lit:w2", title = "Second", author = "A", wordCount = 13201)
        val w3 = work("lit:w3", title = "Third", author = "B", wordCount = 2200)
        val initial = buildLibraryShelves(listOf(w1, w2, w3))
        assertEquals(listOf("lit:w1", "lit:w3"), shelf(initial, "short_reads").workIds)
        assertEquals(listOf("lit:w2"), shelf(initial, "long_reads").workIds)
        assertEquals(listOf("lit:w1", "lit:w2"), shelf(initial, "frequent_authors").workIds)

        val editedWorks = listOf(
            w1.copy(title = "First edited", wordCount = 13201),
            w3,
        )
        val forward = buildLibraryShelves(editedWorks)
        val reversed = buildLibraryShelves(editedWorks.reversed())
        assertEquals(forward, reversed)
        assertEquals(listOf("lit:w3"), shelf(forward, "short_reads").workIds)
        assertEquals(listOf("lit:w1"), shelf(forward, "long_reads").workIds)
        assertTrue(shelf(forward, "frequent_authors").empty)
    }
}
