package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FixtureSearchTest {
    private val corpus = listOf(
        work("work:21", "The Last Light", "Mara Vale", "NON-EROTIC", "story", 1200),
        work("work:6", "The Inland Line", "Elias Reed", "ADVENTURE", "story", 3200),
        work("work:60", "Birds of Passage", "Mara Vale", "DRAMA", "story", 2100),
        work("work:3", "Small Weather", "Nora Field", "POETRY", "poetry", 320),
        work("work:73", "A Map of Quiet Places", "Nora Field", "ROMANCE", "story", 800),
        work("work:55", "Night Crossing", "Ivo Hart", "MYSTERY", "story", 1800),
    )

    @Test
    fun queryScopeSortAndFiltersStayBoundToEachDeterministicPage() {
        val spec = SearchSpec(query = "a", scope = SearchScope.Stories, sort = SearchSort.Title)
        val first = FixtureSearch.page(corpus, spec, pageSize = 2)
        val second = FixtureSearch.page(corpus, spec, first.next, pageSize = 2)

        assertEquals(spec, first.spec)
        assertEquals(spec, second.spec)
        assertEquals(listOf("A Map of Quiet Places", "Birds of Passage"), first.works.map { it.title })
        assertEquals(2, second.offset)
        assertEquals(listOf("Night Crossing", "The Inland Line"), second.works.map { it.title })
        val third = FixtureSearch.page(corpus, spec, second.next, pageSize = 2)
        assertEquals(listOf("The Last Light"), third.works.map { it.title })
        assertNull(third.next)
        assertEquals(0, first.works.map { it.id }.toSet().intersect(second.works.map { it.id }.toSet()).size)
    }

    @Test
    fun appliedDraftPreservesQueryAndScopeAndResetsContinuation() {
        val spec = SearchSpec(query = "a", scope = SearchScope.Stories)
        val first = FixtureSearch.page(corpus, spec, pageSize = 2)
        val second = FixtureSearch.page(corpus, spec, first.next, pageSize = 2)
        assertEquals(2, second.offset)

        val applied = FixtureSearch.applyFilters(
            corpus = corpus,
            current = second,
            filters = SearchFilters(categories = setOf("NON-EROTIC")),
            sort = SearchSort.WordCount,
        )

        assertEquals("a", applied.spec.query)
        assertEquals(SearchScope.Stories, applied.spec.scope)
        assertEquals(SearchSort.WordCount, applied.spec.sort)
        assertEquals(setOf("NON-EROTIC"), applied.spec.filters.categories)
        assertEquals(0, applied.offset)
        assertNull(applied.previous)
        assertNull(applied.next)
        assertEquals(listOf("work:21"), applied.works.map { it.id })
    }

    @Test
    fun selectedCategoriesAreCombinedBeforeAuthorFilterAndGlobalSort() {
        val spec = SearchSpec(
            query = "a",
            sort = SearchSort.WordCount,
            filters = SearchFilters(setOf("drama", "ROMANCE", "non-erotic"), "Mara Vale"),
        )
        val first = FixtureSearch.page(corpus, spec, pageSize = 1)
        assertEquals(listOf("work:21"), first.works.map { it.id })
        assertEquals(2, first.total)
        assertEquals(listOf("work:60"), FixtureSearch.page(corpus, spec, first.next, pageSize = 1).works.map { it.id })
    }

    @Test
    fun mismatchedContinuationStartsAtFirstPageAndMembersOnlySearchesFictionalAuthors() {
        val cursor = FixtureSearch.page(corpus, SearchSpec(), pageSize = 2).next!!
        val memberSpec = SearchSpec(query = "Mara", scope = SearchScope.Members)
        val members = FixtureSearch.page(corpus, memberSpec, cursor, pageSize = 2)

        assertEquals(0, members.offset)
        assertEquals(listOf("work:60", "work:21"), members.works.map { it.id })
        assertTrue(FixtureSearch.page(corpus, memberSpec.copy(query = "missing")).works.isEmpty())
    }

    @Test
    fun fixtureIdentitiesAndCoverKeysRemainStableAcrossSearchScopes() {
        val story = FixtureSearch.page(corpus, SearchSpec(query = "Mara", scope = SearchScope.Stories)).works.first { it.id == "work:21" }
        val member = FixtureSearch.page(corpus, SearchSpec(query = "Mara", scope = SearchScope.Members)).works.first { it.id == "work:21" }

        assertEquals("work:21", story.id)
        assertEquals(story.id, member.id)
        assertEquals("work:21", story.coverKey)
        assertEquals(story.coverKey, member.coverKey)
        assertNotNull(story.title)
    }

    @Test
    fun searchCorpusExcludesWorksNotDeclaredByBundledSeed() {
        val downloaded = work("work:900", "Local saved work", "Private reader", "STORY", "story", 100)
        val corpus = FixtureSearch.bundledWorks(corpus + downloaded, setOf("work:21", "work:6"))

        assertEquals(listOf("work:21", "work:6"), corpus.map { it.id })
        assertTrue(corpus.none { it.id == downloaded.id })
    }

    @Test
    fun storyPickerExcludesMetadataOnlyAndDeferredMediaRows() {
        val prose = corpus.first().copy(blockCount = 3)
        val poetry = corpus.first { it.contentType == "poetry" }.copy(blockCount = 4)
        val audio = prose.copy(id = "audio", contentType = "audio")
        assertEquals(listOf(prose), FixtureSearch.readableStories(listOf(prose, corpus[1], poetry, audio)))
    }

    private fun work(id: String, title: String, author: String, category: String, type: String, words: Long) = Work(
        id = id,
        coverKey = id,
        title = title,
        author = author,
        category = category,
        contentType = type,
        wordCount = words,
        blockCount = 0,
        chapterCount = 0,
        revisionId = 1,
    )
}
