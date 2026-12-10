package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FixtureAwardsFeedbackTest {
    @Test
    fun awardsProjectOnlyBundledWorksAndKeepsPeriodAndSource() {
        val projected = FixtureAwardsFeedback.awardedWorks(listOf(
            work("work:3", "The Glass Garden"),
            work("work:6", "The Inland Line"),
            work("work:55", "A Map of Quiet Places"),
            work("work:999", "Unseeded private work"),
        ))

        assertEquals(listOf("work:3", "work:6", "work:55"), projected.map { it.second.id })
        assertEquals(listOf("First place", "Second place", "Third place"), projected.map { it.first.placement })
        assertTrue(projected.all { it.first.period == "October 2024" && it.first.source.isNotBlank() })
    }

    @Test
    fun feedbackFixtureIsSpecificToLastLightAndHasNoWriteBehavior() {
        val feedback = FixtureAwardsFeedback.feedbackFor(work("work:21", "The Last Light"))!!
        assertEquals("4.8 / 5", feedback.averageRating)
        assertEquals(126, feedback.ratingCount)
        assertEquals(18, feedback.commentCount)
        assertEquals(1, feedback.comments.size)
        assertNull(FixtureAwardsFeedback.feedbackFor(work("work:6", "The Inland Line")))
    }

    private fun work(id: String, title: String) = Work(
        id = id, coverKey = id, title = title, author = "Fixture author", category = "FICTION",
        contentType = "story", wordCount = 100, blockCount = 1, chapterCount = 1, revisionId = 1,
    )
}
