package com.litapp.core

import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryCommentsTest {

    private fun comment(
        id: Int,
        dateEpochSec: Long = 1_000L,
        authorName: String = "Author",
        authorId: Int = 1,
    ) = LiveComment(
        id = id,
        dateEpochSec = dateEpochSec,
        rate = 0,
        text = "Body $id",
        title = "Title $id",
        authorName = authorName,
        authorId = authorId,
    )

    @Test
    fun buildLiveCommentFallsBackToAnonymousForMissingOrBlankAuthor() {
        val rawNames = listOf(null, "", "   ", "null", " NULL ")
        rawNames.forEach { rawName ->
            val result = buildLiveComment(
                id = 1,
                dateEpochSec = 100L,
                rate = 0,
                text = "Hello",
                title = "",
                rawAuthorName = rawName,
                rawAuthorId = null,
            )
            assertEquals("Anonymous", result.authorName)
            assertEquals("Anonymous", result.displayAuthor)
            assertEquals(0, result.authorId)
            assertFalse(result.hasProfile)
        }
    }

    @Test
    fun buildLiveCommentPreservesRealAuthorAndCoercesNegativeId() {
        val result = buildLiveComment(
            id = 21473026,
            dateEpochSec = 1797838274L,
            rate = 5,
            text = "Comment text",
            title = "Nice",
            rawAuthorName = "  snorn  ",
            rawAuthorId = 1439745,
        )
        assertEquals(21473026, result.id)
        assertEquals(1797838274L, result.dateEpochSec)
        assertEquals(5, result.rate)
        assertEquals("Comment text", result.text)
        assertEquals("Nice", result.title)
        assertEquals("snorn", result.authorName)
        assertEquals("snorn", result.displayAuthor)
        assertEquals(1439745, result.authorId)
        assertTrue(result.hasProfile)

        val stringId = buildLiveComment(
            id = 2,
            dateEpochSec = 1L,
            rate = 0,
            text = "",
            title = "",
            rawAuthorName = "someone",
            rawAuthorId = "42",
        )
        assertEquals(42, stringId.authorId)

        val negative = buildLiveComment(
            id = 3,
            dateEpochSec = 1L,
            rate = 0,
            text = "",
            title = "",
            rawAuthorName = "ghost",
            rawAuthorId = -7,
        )
        assertEquals(0, negative.authorId)
        assertFalse(negative.hasProfile)
    }

    @Test
    fun sortCommentsOrdersByDateWithDeterministicIdTieBreakers() {
        val original = listOf(
            comment(id = 2, dateEpochSec = 100L),
            comment(id = 1, dateEpochSec = 100L),
            comment(id = 3, dateEpochSec = 50L),
            comment(id = 4, dateEpochSec = 300L),
        )
        val snapshot = original.toList()

        val oldest = sortComments(original, CommentSort.OldestFirst)
        assertEquals(listOf(3, 1, 2, 4), oldest.map { it.id })

        val newest = sortComments(original, CommentSort.NewestFirst)
        assertEquals(listOf(4, 2, 1, 3), newest.map { it.id })

        assertEquals(snapshot, original)
        assertEquals("Oldest First", CommentSort.OldestFirst.label)
        assertEquals("Newest First", CommentSort.NewestFirst.label)
    }

    @Test
    fun formatCommentDateHandlesNonPositiveAndKnownEpoch() {
        assertEquals("", formatCommentDate(0L, ZoneOffset.UTC))
        assertEquals("", formatCommentDate(-5L, ZoneOffset.UTC))
        assertEquals("Nov 14, 2023", formatCommentDate(1_700_000_000L, ZoneOffset.UTC))
        assertEquals("Jan 1, 1970", formatCommentDate(1L, ZoneOffset.UTC))
    }

    @Test
    fun parseFlexibleLongReadsNumbersAndNumericStrings() {
        assertEquals(1797838274L, parseFlexibleLong(1797838274L))
        assertEquals(1797838274L, parseFlexibleLong(" 1797838274 "))
        assertEquals(0L, parseFlexibleLong("not-a-number"))
        assertEquals(0L, parseFlexibleLong(null))
    }
}
