package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StoryPagePositionResolverTest {

    private fun resolve(
        meta: Map<String, StoryMetaValue>,
        requestedPage: Int = 2,
        pagesCount: Int = 3,
    ): StoryPagePositionResult = resolveStoryPagePosition(meta, requestedPage, pagesCount)

    @Test
    fun unapprovedAliasesNeverCertifyAPosition() {
        val samples = listOf(
            mapOf("current_page" to StoryMetaValue.Integer(2L)),
            mapOf("content_page" to StoryMetaValue.Text(" 2 ")),
            mapOf(
                "current_page" to StoryMetaValue.Integer(2L),
                "content_page" to StoryMetaValue.Integer(2L),
            ),
            mapOf("page" to StoryMetaValue.Integer(2L), "page_number" to StoryMetaValue.Integer(2L)),
            emptyMap(),
        )
        samples.forEach { meta ->
            val result = resolve(meta)
            assertEquals(StoryPagePositionResult.Missing, result)
            assertEquals(StoryPagePositionCategory.Missing, result.category)
        }
    }

    @Test
    fun invalidRequestedPageOrCountIsOutOfRangeBeforeMetadata() {
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(mapOf("current_page" to StoryMetaValue.Integer(2L)), requestedPage = 0),
        )
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(mapOf("current_page" to StoryMetaValue.Integer(2L)), requestedPage = 4, pagesCount = 3),
        )
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(emptyMap(), pagesCount = 0),
        )
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(emptyMap(), requestedPage = LiteroticaApiClient.MAX_STORY_PAGES + 1, pagesCount = LiteroticaApiClient.MAX_STORY_PAGES),
        )
    }
}