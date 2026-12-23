package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPolicyAndValidationTest {

    private fun page(
        number: Int,
        count: Int,
        slug: String = "story-slug",
        paragraphs: List<String> = listOf("A paragraph."),
    ) = CollectedStoryPage(number, count, slug, paragraphs)

    @Test
    fun validateStoryPageCountAcceptsOnlySupportedBoundedCounts() {
        assertTrue(LiteroticaApiClient.validateStoryPageCount(1))
        assertTrue(LiteroticaApiClient.validateStoryPageCount(200))
        assertFalse(LiteroticaApiClient.validateStoryPageCount(null))
        assertFalse(LiteroticaApiClient.validateStoryPageCount(0))
        assertFalse(LiteroticaApiClient.validateStoryPageCount(-1))
        assertFalse(LiteroticaApiClient.validateStoryPageCount(201))
        assertEquals(200, LiteroticaApiClient.MAX_STORY_PAGES)
    }

    @Test
    fun validateCollectedStoryPagesAcceptsSequentialCompletePages() {
        val pages = listOf(page(1, 2), page(2, 2))
        assertNull(LiteroticaApiClient.validateCollectedStoryPages("story-slug", pages))
        assertNull(LiteroticaApiClient.validateCollectedStoryPages(" /story-slug/ ", listOf(page(1, 1, slug = "story-slug"))))
    }

    @Test
    fun validateCollectedStoryPagesRejectsMissingRepeatedAndOutOfOrderPages() {
        assertNotNull(LiteroticaApiClient.validateCollectedStoryPages("story-slug", emptyList()))
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 3), page(3, 3)),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 3), page(1, 3), page(3, 3)),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(2, 2), page(1, 2)),
            ),
        )
    }

    @Test
    fun validateCollectedStoryPagesRejectsCountSlugAndParagraphProblems() {
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 3), page(2, 3)),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 2), page(2, 3)),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 2, slug = "other-story"), page(2, 2, slug = "other-story")),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 2, slug = "Story-Slug"), page(2, 2, slug = "Story-Slug")),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 2, paragraphs = emptyList()), page(2, 2)),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 2), page(2, 2, paragraphs = listOf("ok", "   "))),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 201, paragraphs = listOf("ok"))),
            ),
        )
    }

    @Test
    fun validateCollectedStoryPagesRejectsOverLimitCollections() {
        assertNotNull(LiteroticaApiClient.validateCollectedStoryPages("story-slug", emptyList()))
        val tooMany = (1..201).map { page(it, 201) }
        assertNotNull(LiteroticaApiClient.validateCollectedStoryPages("story-slug", tooMany))
    }
}
