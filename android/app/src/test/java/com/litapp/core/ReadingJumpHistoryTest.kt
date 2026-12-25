package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingJumpHistoryTest {
    private fun entry(
        ordinal: Long,
        offset: Long = 0L,
        workId: String = "work:a",
        revisionId: Long = 7L,
        kind: JumpKind = JumpKind.Contents,
        label: String? = null,
        createdAt: Long = ordinal,
    ) = ReadingJumpEntry(
        workId = workId,
        revisionId = revisionId,
        anchorOrdinal = ordinal,
        anchorUtf16Offset = offset,
        kind = kind,
        label = label,
        createdAt = createdAt,
    )

    @Test
    fun pushKeepsNewestFirstAndPreservesJumpFields() {
        val first = entry(3, offset = 4, kind = JumpKind.Contents, label = "Contents", createdAt = 100)
        val second = entry(9, offset = 1, kind = JumpKind.Find, label = "Find match", createdAt = 200)
        val history = ReadingJumpHistory().push(first).push(second)

        assertEquals(listOf(second, first), history.entries)
        assertEquals(second, history.peek())
        assertEquals(second, history.peek("work:a"))
        assertNull(history.peek("work:b"))
        assertEquals(JumpKind.Find, history.peek()?.kind)
        assertEquals("Find match", history.peek()?.label)
        assertEquals(200L, history.peek()?.createdAt)
    }

    @Test
    fun consecutiveIdenticalAnchorIsDeduplicated() {
        val first = entry(4, offset = 2)
        val history = ReadingJumpHistory().push(first)
        val repeated = history.push(entry(4, offset = 2, kind = JumpKind.Find, label = "same anchor"))

        assertSame(history, repeated)
        assertEquals(1, repeated.entries.size)
        assertSame(history, history.push(entry(4, offset = 2)))

        val moved = history.push(entry(4, offset = 3))
        assertEquals(2, moved.entries.size)
        assertEquals(3L, moved.peek()?.anchorUtf16Offset)

        val otherRevision = moved.push(entry(4, offset = 3, revisionId = 8))
        assertEquals(3, otherRevision.entries.size)

        // Non-consecutive return to an old anchor is a new jump and is kept.
        val cycle = ReadingJumpHistory().push(entry(1)).push(entry(2)).push(entry(1))
        assertEquals(listOf(1L, 2L, 1L), cycle.entries.map { it.anchorOrdinal })
    }

    @Test
    fun ordinaryScrollIsNotAJumpAndRepeatedPositionsDoNotFlood() {
        assertEquals(listOf("Contents", "Find", "Bookmark"), JumpKind.entries.map { it.name })

        var history = ReadingJumpHistory()
        repeat(100) { history = history.push(entry(12, offset = 5, kind = JumpKind.Find)) }
        assertEquals(1, history.entries.size)
        assertTrue(history.peek()?.anchorOrdinal == 12L)
    }

    @Test
    fun historyIsBoundedToTwentyEntriesPerWork() {
        var history = ReadingJumpHistory()
        repeat(25) { history = history.push(entry(it.toLong(), workId = "work:a")) }

        assertEquals(20, history.entries.size)
        assertEquals(20, history.entriesForWork("work:a").size)
        assertEquals(24L, history.entries.first().anchorOrdinal)
        assertEquals(5L, history.entries.last().anchorOrdinal)

        repeat(3) { history = history.push(entry(it.toLong(), workId = "work:b")) }
        assertEquals(23, history.entries.size)
        assertEquals(20, history.entriesForWork("work:a").size)
        assertEquals(listOf(2L, 1L, 0L), history.entriesForWork("work:b").map { it.anchorOrdinal })
        assertEquals(20, history.entriesForWork("work:a").size)
    }

    @Test
    fun unwindReturnsPreviousEntryUntilEmpty() {
        val history = ReadingJumpHistory()
            .push(entry(1))
            .push(entry(2))
            .push(entry(3))

        val first = history.unwind()
        assertEquals(3L, first.entry?.anchorOrdinal)
        assertEquals(listOf(2L, 1L), first.history.entries.map { it.anchorOrdinal })

        val second = first.history.unwind("work:a")
        assertEquals(2L, second.entry?.anchorOrdinal)
        assertEquals(listOf(1L), second.history.entries.map { it.anchorOrdinal })

        val third = second.history.unwind()
        assertEquals(1L, third.entry?.anchorOrdinal)
        assertTrue(third.history.isEmpty)

        val empty = third.history.unwind()
        assertNull(empty.entry)
        assertSame(third.history, empty.history)
    }

    @Test
    fun unwindSkipsOtherWorksWhenWorkIsSpecified() {
        val history = ReadingJumpHistory()
            .push(entry(2, workId = "work:a", createdAt = 10))
            .push(entry(1, workId = "work:b", createdAt = 20))
            .push(entry(3, workId = "work:a", createdAt = 30))

        val result = history.unwind("work:a")
        assertEquals(3L, result.entry?.anchorOrdinal)
        assertEquals(2, result.history.entries.size)
        assertEquals(listOf("work:b", "work:a"), result.history.entries.map { it.workId })
        assertEquals(1L, result.history.peek("work:b")?.anchorOrdinal)
        assertEquals(2L, result.history.peek("work:a")?.anchorOrdinal)
    }

    @Test
    fun clearInvalidDropsStaleRevisionOutOfRangeAndInvalidOffsets() {
        val valid = entry(4, offset = 2, workId = "work:a", revisionId = 7)
        val oldRevision = entry(5, offset = 2, workId = "work:a", revisionId = 6)
        val outOfRange = entry(20, offset = 0, workId = "work:a", revisionId = 7)
        val negativeOffset = entry(1, offset = -1, workId = "work:a", revisionId = 7)
        val otherWork = entry(9, offset = 0, workId = "work:b", revisionId = 6)
        val history = ReadingJumpHistory(listOf(valid, oldRevision, outOfRange, negativeOffset, otherWork))

        val cleaned = history.clearInvalid(workId = "work:a", revisionId = 7, blockCount = 10)
        assertEquals(listOf(valid, otherWork), cleaned.entries)
        assertSame(cleaned, cleaned.clearInvalid(workId = "work:a", revisionId = 7, blockCount = 10))

        val zeroBlocks = history.clearInvalid(workId = "work:a", revisionId = 7, blockCount = 0)
        assertEquals(listOf(otherWork), zeroBlocks.entries)
    }

    @Test
    fun clearWorkRemovesOnlyThatWork() {
        val history = ReadingJumpHistory()
            .push(entry(2, workId = "work:a"))
            .push(entry(1, workId = "work:b"))
            .push(entry(3, workId = "work:a"))

        val cleared = history.clearWork("work:a")
        assertEquals(listOf("work:b"), cleared.entries.map { it.workId })
        assertSame(cleared, cleared.clearWork("work:a"))
    }

    @Test
    fun invalidEntriesAreIgnoredOnPush() {
        val empty = ReadingJumpHistory()
        assertSame(empty, empty.push(entry(1, workId = "   ")))
        assertSame(empty, empty.push(entry(-1)))
        assertSame(empty, empty.push(entry(1, offset = -1)))
        assertSame(empty, empty.push(entry(1, revisionId = -1)))
    }
}
