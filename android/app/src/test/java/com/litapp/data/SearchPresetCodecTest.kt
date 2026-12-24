package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchPresetCodecTest {
    @Test
    fun roundTripPreservesQueryAndFilters() {
        val spec = SearchSpec(
            query = "quiet story",
            scope = SearchScope.Stories,
            sort = SearchSort.Title,
            filters = SearchFilters(
                categories = setOf("Romance", "Office"),
                author = "curious1723",
                tags = setOf("slow burn", "office"),
                popular = true,
                winner = false,
                editorsChoice = true,
                liveSort = "vote desc",
                excludedTags = setOf("audio"),
                excludedCategories = setOf("Poetry"),
                hideRead = true,
                exactPhrase = true,
            ),
        )
        val encoded = SearchPresetCodec.encode(spec.query, spec, languageId = 2)
        val decoded = SearchPresetCodec.decode(encoded)
        assertEquals(spec, decoded?.spec)
        assertEquals(2, decoded?.languageId)
        assertEquals("quiet story", decoded?.query)
    }

    @Test
    fun rejectsMalformedOrInvalidPayloads() {
        assertNull(SearchPresetCodec.decode("not json"))
        assertNull(SearchPresetCodec.decode("{}"))
        val invalid = """{"version":1,"query":"x","scope":"Stories","sort":"Title","filters":{"categories":["A"],"excludedCategories":["A"]},"languageId":1}"""
        assertNull(SearchPresetCodec.decode(invalid))
    }

    @Test
    fun roundTripsEscapedTextAndRejectsTrailingGarbage() {
        val query = "say \"hi\" \\ path"
        val spec = SearchSpec(
            query = query,
            scope = SearchScope.Stories,
            sort = SearchSort.WordCount,
            filters = SearchFilters(tags = setOf("café")),
        )
        val encoded = SearchPresetCodec.encode(query, spec, languageId = 8)
        val decoded = SearchPresetCodec.decode(encoded)
        assertEquals(spec, decoded?.spec)
        assertEquals(query, decoded?.query)
        assertNull(SearchPresetCodec.decode(encoded + " trailing"))
    }
}
