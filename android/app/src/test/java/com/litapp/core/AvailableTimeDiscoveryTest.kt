package com.litapp.core

import com.litapp.data.ReadingStateRow
import com.litapp.data.SearchFilters
import com.litapp.data.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AvailableTimeDiscoveryTest {

    private fun work(
        id: String,
        title: String = "Title $id",
        author: String = "Author",
        category: String = "Romance",
        contentType: String = "story",
        wordCount: Long = 2200,
        partial: Boolean = false,
        pagesDone: Int = 0,
        pagesTotal: Int = 0,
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
        partial = partial,
        pagesTotal = pagesTotal,
        pagesDone = pagesDone,
    )

    private fun completed(id: String, at: Long = 100) = ReadingStateRow(
        workId = id,
        status = "completed",
        source = "explicit",
        markUpdatedAt = at,
    )

    private fun position(id: String, ordinal: Long, blocks: Long, at: Long = 100) = ReadingStateRow(
        workId = id,
        positionUpdatedAt = at,
        positionOrdinal = ordinal,
        positionBlockCount = blocks,
    )

    private fun unreadMark(id: String, at: Long, positionAt: Long) = ReadingStateRow(
        workId = id,
        status = "unread",
        source = "explicit",
        markUpdatedAt = at,
        positionUpdatedAt = positionAt,
        positionOrdinal = 0,
        positionBlockCount = 4,
    )

    @Test
    fun optionsCoverTenTwentyThirtySixtyAndLongReads() {
        val options = availableTimeOptions()
        assertEquals(listOf("10", "20", "30", "60", "long"), options.map { it.id })
        assertEquals(
            listOf<Int?>(10, 20, 30, 60),
            options.filterNot { it.isLongReads }.map { it.maxMinutes },
        )
        assertTrue(options.last().isLongReads)
        assertTrue(options.all { it.label.isNotBlank() })
    }

    @Test
    fun fitsBoundariesAndUnknownDurationsNeverMatch() {
        assertFalse(availableTimeFits(AvailableTimeOption.TenMinutes, null))
        assertTrue(availableTimeFits(AvailableTimeOption.TenMinutes, 10))
        assertFalse(availableTimeFits(AvailableTimeOption.TenMinutes, 11))
        assertTrue(availableTimeFits(AvailableTimeOption.TwentyMinutes, 10))
        assertTrue(availableTimeFits(AvailableTimeOption.TwentyMinutes, 20))
        assertFalse(availableTimeFits(AvailableTimeOption.TwentyMinutes, 21))
        assertTrue(availableTimeFits(AvailableTimeOption.ThirtyMinutes, 30))
        assertFalse(availableTimeFits(AvailableTimeOption.ThirtyMinutes, 31))
        assertTrue(availableTimeFits(AvailableTimeOption.SixtyMinutes, 60))
        assertFalse(availableTimeFits(AvailableTimeOption.SixtyMinutes, 61))
        assertFalse(availableTimeFits(AvailableTimeOption.LongReads, 60))
        assertTrue(availableTimeFits(AvailableTimeOption.LongReads, 61))
        assertFalse(availableTimeFits(AvailableTimeOption.LongReads, null))
        assertFalse(availableTimeFits(AvailableTimeOption.TenMinutes, -1))
    }

    @Test
    fun estimateMinutesUsesExistingEstimatesAndReportsUnknownHonestly() {
        val ten = work("lit:ten", wordCount = 2200)
        val sixty = work("lit:sixty", wordCount = 13200)
        val long = work("lit:long", wordCount = 13201)
        val unknown = work("lit:unknown", wordCount = 0)
        val partial = work("lit:partial", wordCount = 2200, partial = true, pagesDone = 1, pagesTotal = 3)
        val completedWork = work("lit:completed", wordCount = 2200)
        val noProgress = work("lit:noProgress", wordCount = 4400)
        val states = mapOf(
            "lit:ten" to unreadMark("lit:ten", at = 200, positionAt = 100),
            "lit:completed" to completed("lit:completed"),
            "lit:noProgress" to ReadingStateRow(workId = "lit:noProgress", positionUpdatedAt = 100),
        )
        assertEquals(10, availableTimeEstimateMinutes(ten, states))
        assertEquals(60, availableTimeEstimateMinutes(sixty, states))
        assertEquals(61, availableTimeEstimateMinutes(long, states))
        assertNull(availableTimeEstimateMinutes(unknown, states))
        assertNull(availableTimeEstimateMinutes(partial, states))
        assertNull(availableTimeEstimateMinutes(completedWork, states))
        assertNull(availableTimeEstimateMinutes(noProgress, states))

        val half = work("lit:half", wordCount = 4400)
        val quarter = work("lit:quarter", wordCount = 2200)
        val progressStates = mapOf(
            "lit:half" to position("lit:half", ordinal = 1, blocks = 4),
            "lit:quarter" to position("lit:quarter", ordinal = 0, blocks = 4),
        )
        assertEquals(10, availableTimeEstimateMinutes(half, progressStates))
        assertEquals(8, availableTimeEstimateMinutes(quarter, progressStates))
        assertNull(
            availableTimeEstimateMinutes(
                work("lit:override", wordCount = 2200),
                emptyMap(),
                partialIncompleteIds = setOf("lit:override"),
            ),
        )
    }

    @Test
    fun findMatchesEachDurationBucketFromKnownEstimates() {
        val works = listOf(
            work("lit:ten", title = "Ten", wordCount = 2200),
            work("lit:twenty", title = "Twenty", wordCount = 4400),
            work("lit:thirty", title = "Thirty", wordCount = 6600),
            work("lit:sixty", title = "Sixty", wordCount = 13200),
            work("lit:long", title = "Long", wordCount = 13201),
            work("lit:unknown", title = "Unknown", wordCount = 0),
        )
        fun ids(option: AvailableTimeOption): List<String> = findAvailableTimeWorks(
            state = AvailableTimeState(option = option),
            works = works,
        ).matches.map { it.workId }

        assertEquals(listOf("lit:ten"), ids(AvailableTimeOption.TenMinutes))
        assertEquals(listOf("lit:ten", "lit:twenty"), ids(AvailableTimeOption.TwentyMinutes))
        assertEquals(listOf("lit:ten", "lit:twenty", "lit:thirty"), ids(AvailableTimeOption.ThirtyMinutes))
        assertEquals(
            listOf("lit:ten", "lit:twenty", "lit:thirty", "lit:sixty"),
            ids(AvailableTimeOption.SixtyMinutes),
        )
        assertEquals(listOf("lit:long"), ids(AvailableTimeOption.LongReads))

        val result = findAvailableTimeWorks(
            state = AvailableTimeState(option = AvailableTimeOption.TenMinutes),
            works = works,
        )
        assertEquals(listOf("lit:unknown"), result.unknownDurationWorkIds)
        assertEquals(1, result.unknownDurationCount)
        assertFalse(result.empty)
        assertFalse(result.truncated)
        assertFalse(result.partial)
        assertTrue(result.partialResultNote?.contains("1 work has unknown duration.") == true)
    }

    @Test
    fun statePreservesFiltersAndBackContextAndAppliesExclusions() {
        val state = AvailableTimeState(
            option = AvailableTimeOption.TenMinutes,
            filters = SearchFilters(
                excludedCategories = setOf("Horror"),
                excludedTags = setOf("Slow"),
                hideRead = true,
            ),
            backContext = "search:results",
        )
        val works = listOf(
            work("lit:ok", title = "Ok", wordCount = 2200),
            work("lit:category", title = "Category", category = "Horror", wordCount = 2200),
            work("lit:tag", title = "Tag", wordCount = 2200),
            work("lit:progress", title = "Progress", wordCount = 2200),
            work("lit:completed", title = "Completed", wordCount = 2200),
            work("lit:audio", title = "Audio", contentType = "audio", wordCount = 2200),
            work("lit:tooLong", title = "Too Long", wordCount = 4400),
        )
        val result = findAvailableTimeWorks(
            state = state,
            works = works,
            readingStates = mapOf(
                "lit:progress" to position("lit:progress", 0, 4),
                "lit:completed" to completed("lit:completed"),
            ),
            tagsByWorkId = mapOf("lit:tag" to listOf("slow")),
        )
        assertEquals(listOf("lit:ok"), result.matches.map { it.workId })
        assertEquals(state.filters, result.filters)
        assertEquals("search:results", result.backContext)
        assertEquals(AvailableTimeOption.TenMinutes, result.option)
        assertTrue(result.unknownDurationWorkIds.isEmpty())

        val selected = state.select(AvailableTimeOption.ThirtyMinutes)
        assertEquals(state.filters, selected.filters)
        assertEquals(state.backContext, selected.backContext)
        assertEquals(AvailableTimeOption.ThirtyMinutes, selected.option)
        val cleared = selected.clearSelection()
        assertEquals(state.filters, cleared.filters)
        assertEquals(state.backContext, cleared.backContext)
        assertNull(cleared.option)

        val noSelection = findAvailableTimeWorks(state = cleared, works = works)
        assertTrue(noSelection.empty)
        assertNull(noSelection.option)
        assertEquals(state.filters, noSelection.filters)
        assertEquals("search:results", noSelection.backContext)
        assertNull(noSelection.partialResultNote)
    }

    @Test
    fun loadLimitPartialResultsAndUnknownDurationNotesAreHonest() {
        val state = AvailableTimeState(option = AvailableTimeOption.TenMinutes)
        val works = listOf(
            work("lit:a", title = "Alpha", wordCount = 2200),
            work("lit:b", title = "Beta", wordCount = 2200),
            work("lit:c", title = "Gamma", wordCount = 2200),
        )
        val limited = findAvailableTimeWorks(state, works, limit = 2)
        assertEquals(listOf("lit:a", "lit:b"), limited.matches.map { it.workId })
        assertTrue(limited.truncated)
        assertFalse(limited.partial)
        assertTrue(limited.partialResultNote?.contains("Showing the first 2 of 3 matching loaded works.") == true)

        val incomplete = findAvailableTimeWorks(state, works, limit = 5, loadedResultsIncomplete = true)
        assertEquals(3, incomplete.matches.size)
        assertFalse(incomplete.truncated)
        assertTrue(incomplete.partial)
        assertTrue(
            incomplete.partialResultNote?.contains("Based on the loaded results only; more results may exist.") == true,
        )

        val sourceMore = findAvailableTimeWorks(state, works, limit = 5, sourceTotal = 10)
        assertTrue(sourceMore.partial)
        assertTrue(sourceMore.partialResultNote?.contains("loaded results only") == true)

        val complete = findAvailableTimeWorks(state, works, limit = 5, sourceTotal = 3)
        assertFalse(complete.truncated)
        assertFalse(complete.partial)
        assertNull(complete.partialResultNote)

        val withUnknown = findAvailableTimeWorks(
            state = state,
            works = works + work("lit:unknown", title = "Unknown", wordCount = 0),
            limit = 5,
        )
        assertEquals(listOf("lit:unknown"), withUnknown.unknownDurationWorkIds)
        assertTrue(withUnknown.partialResultNote?.contains("1 work has unknown duration.") == true)
    }

    @Test
    fun unknownOnlyResultsStayEmptyAndAreMarkedUnknown() {
        val result = findAvailableTimeWorks(
            state = AvailableTimeState(option = AvailableTimeOption.TenMinutes),
            works = listOf(
                work("lit:unknown", wordCount = 0),
                work("lit:partial", wordCount = 2200, partial = true, pagesDone = 1, pagesTotal = 3),
            ),
        )
        assertTrue(result.empty)
        assertEquals(listOf("lit:partial", "lit:unknown"), result.unknownDurationWorkIds)
        assertEquals(2, result.unknownDurationCount)
        assertTrue(result.partialResultNote?.contains("2 works have unknown duration.") == true)
        assertTrue(result.matches.isEmpty())
    }
}
