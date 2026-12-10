package com.litapp.data

/** Deterministic, visibly synthetic projections for the Awards and Feedback demos. */
object FixtureAwardsFeedback {
    data class Award(
        val workId: String,
        val category: String,
        val placement: String,
        val period: String,
        val source: String,
    )

    data class Comment(val text: String, val byline: String, val age: String)

    data class Feedback(
        val averageRating: String,
        val ratingCount: Int,
        val commentCount: Int,
        val comments: List<Comment>,
    )

    val awards = listOf(
        Award("work:3", "Autumn short fiction", "First place", "October 2024", "Synthetic fixture ranking"),
        Award("work:6", "Autumn short fiction", "Second place", "October 2024", "Synthetic fixture ranking"),
        Award("work:55", "Autumn short fiction", "Third place", "October 2024", "Synthetic fixture ranking"),
    )

    val feedback = Feedback(
        averageRating = "4.8 / 5",
        ratingCount = 126,
        commentCount = 18,
        comments = listOf(
            Comment("The detail about winding the lamp brought the island to life.", "ElmReader", "2 hours ago"),
        ),
    )

    /** Keeps the demo tied to the bundled seed instead of inventing work identities. */
    fun awardedWorks(works: List<Work>): List<Pair<Award, Work>> {
        val byId = works.associateBy(Work::id)
        return awards.mapNotNull { award -> byId[award.workId]?.let { award to it } }
    }

    /** Only The Last Light has this fixture projection; do not show it for unrelated works. */
    fun feedbackFor(work: Work): Feedback? = feedback.takeIf { work.id == "work:21" }
}
