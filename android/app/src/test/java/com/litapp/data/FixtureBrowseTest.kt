package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FixtureBrowseTest {
    private val corpus = listOf(
        work("work:21", "The Last Light", "Mara Vale", "NON-EROTIC", 1200),
        work("work:6", "The Inland Line", "Elias Reed", "NON-EROTIC", 2200),
        work("work:55", "A Map of Quiet Places", "Nora Field", "ILLUSTRATED", 1400),
        work("work:60", "Birds of Passage", "Ada North", "NON-EROTIC", 800),
        work("work:73", "Night Crossing", "Ivo Hart", "NON-EROTIC", 1800),
        work("work:3", "The Glass Garden", "R. Linden", "ROMANCE", 500),
    )

    @Test
    fun categoryDirectoryIsOneAlphabetizedList() {
        val labels = FixtureBrowse.categories().map { it.label }
        assertEquals(labels.sortedWith(String.CASE_INSENSITIVE_ORDER), labels)
        assertEquals(1, labels.count { it == "Romance" })
        assertEquals(1, labels.count { it == "Non-Erotic" })
    }

    @Test
    fun directoryUsesThePublicTaxonomyButNoLiveWorks() {
        val categories = FixtureBrowse.categories()
        assertEquals(33, categories.size)
        assertEquals(categories.size, categories.map { it.id }.toSet().size)
        assertTrue(FixtureBrowse.category("sci-fi-fantasy")!!.workIds.isEmpty())
        assertTrue(categories.flatMap { it.workIds }.all { id -> corpus.any { it.id == id } })
    }

    @Test
    fun categoryContinuationIsBoundToItsOwnCategoryAndOrder() {
        val category = FixtureBrowse.category("non-erotic")!!
        val other = FixtureBrowse.category("romance")!!
        val first = FixtureBrowse.categoryPage(corpus, category, pageSize = 2)
        val second = FixtureBrowse.categoryPage(corpus, category, cursor = first.next, pageSize = 2)

        assertEquals(listOf("work:21", "work:6"), first.works.map { it.id })
        assertEquals(2, second.offset)
        assertEquals(listOf("work:55"), second.works.map { it.id })
        assertNull(second.next)
        assertEquals(0, FixtureBrowse.categoryPage(corpus, other, cursor = first.next, pageSize = 2).offset)
        assertEquals(0, FixtureBrowse.categoryPage(corpus, category, CategoryFeedOrder.Popular, first.next, 2).offset)
        assertEquals(0, FixtureBrowse.categoryPage(corpus, category, cursor = first.next, pageSize = 1).offset)
    }

    @Test
    fun unavailableAwardsAreNotPresentedAsFixtureResults() {
        val category = FixtureBrowse.category("non-erotic")!!
        val page = FixtureBrowse.categoryPage(corpus, category, CategoryFeedOrder.AwardWinners)

        assertTrue(page.works.isEmpty())
        assertEquals(0, page.total)
        assertTrue(FixtureBrowse.categoryPage(corpus, category, CategoryFeedOrder.Popular).works.isEmpty())
    }

    @Test
    fun selectedTagsRemainOrderedAndCommitWithAndSemantics() {
        val initial = FixtureBrowse.INITIAL_SELECTED_TAG_IDS
        assertEquals(listOf("coastal", "mystery"), initial)
        val changed = FixtureBrowse.toggleTag(initial, "lighthouse")
        assertEquals(listOf("coastal", "mystery", "lighthouse"), changed)
        assertEquals(initial, FixtureBrowse.toggleTag(changed, "lighthouse"))

        val committed = FixtureBrowse.commitTags(corpus, initial)
        assertEquals(initial, committed.tagIds)
        assertEquals(listOf("work:21"), committed.works.map { it.id })
        assertTrue(FixtureBrowse.commitTags(corpus, emptyList()).works.isEmpty())
        assertEquals(emptyList<Work>(), FixtureBrowse.commitTags(corpus, listOf("coastal", "journey")).works)
    }

    @Test
    fun tagSearchFindsNamesOrGroupsAndUnknownTagsAreRejected() {
        assertEquals(listOf("lighthouse"), FixtureBrowse.tags("Lighthouse").map { it.id })
        assertTrue(FixtureBrowse.tags("Mood").any { it.id == "mystery" })
        assertFalse(FixtureBrowse.tags("unknown").isNotEmpty())
        try {
            FixtureBrowse.toggleTag(emptyList(), "not-a-tag")
            throw AssertionError("expected unknown fixture tag to be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected: UI state may only select a tag in this finite fixture catalog.
        }
    }

    private fun work(id: String, title: String, author: String, category: String, words: Long) = Work(
        id = id,
        coverKey = id,
        title = title,
        author = author,
        category = category,
        contentType = "story",
        wordCount = words,
        blockCount = 0,
        chapterCount = 0,
        revisionId = 1,
    )
}
