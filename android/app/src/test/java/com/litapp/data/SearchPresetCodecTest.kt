package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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

    private fun rawPayload(
        version: String = "1",
        languageId: String = "1",
        query: String = "\"x\"",
        filters: String = """{"categories":[],"tags":[],"excludedTags":[],"excludedCategories":[]}""",
    ): String =
        """{"version":$version,"query":$query,"scope":"Stories","sort":"Title","filters":$filters,"languageId":$languageId}"""

    @Test
    fun rejectsFractionalVersionAndLanguageId() {
        assertEquals(1, SearchPresetCodec.decode(rawPayload())?.languageId)
        assertNull(SearchPresetCodec.decode(rawPayload(version = "1.5")))
        assertNull(SearchPresetCodec.decode(rawPayload(version = "1.0")))
        assertNull(SearchPresetCodec.decode(rawPayload(version = "0.9")))
        assertNull(SearchPresetCodec.decode(rawPayload(languageId = "2.5")))
        assertNull(SearchPresetCodec.decode(rawPayload(languageId = "2.0")))
        assertNull(SearchPresetCodec.decode(rawPayload(languageId = "1e0")))
    }

    @Test
    fun rejectsMalformedNonFiniteOverflowAndOutOfRangeNumbers() {
        assertNull(SearchPresetCodec.decode(rawPayload(version = "NaN")))
        assertNull(SearchPresetCodec.decode(rawPayload(version = "Infinity")))
        assertNull(SearchPresetCodec.decode(rawPayload(version = "1e999")))
        assertNull(SearchPresetCodec.decode(rawPayload(version = "1.")))
        assertNull(SearchPresetCodec.decode(rawPayload(version = "01")))
        assertNull(SearchPresetCodec.decode(rawPayload(version = "999999999999999999999999")))
        assertNull(SearchPresetCodec.decode(rawPayload(version = "2")))
        assertNull(SearchPresetCodec.decode(rawPayload(languageId = "NaN")))
        assertNull(SearchPresetCodec.decode(rawPayload(languageId = "999999999999999999999999")))
        assertNull(SearchPresetCodec.decode(rawPayload(languageId = "99")))
        assertNull(SearchPresetCodec.decode(rawPayload(languageId = "0")))
        assertNull(SearchPresetCodec.decode(rawPayload(version = "\"1\"")))
    }

    @Test
    fun rejectsOversizedFilterArraysAndOverlongQuery() {
        val fiftyTags = (1..SearchPresetCodec.MAX_FILTER_ITEMS).joinToString(",") { "\"tag$it\"" }
        val tooManyTags = (1..SearchPresetCodec.MAX_FILTER_ITEMS + 1).joinToString(",") { "\"tag$it\"" }
        val maxQuery = "q".repeat(SearchPresetCodec.MAX_QUERY_CHARS)
        val tooLongQuery = "q".repeat(SearchPresetCodec.MAX_QUERY_CHARS + 1)
        val tooLongItem = "t".repeat(SearchPresetCodec.MAX_FILTER_ITEM_CHARS + 1)

        assertEquals(
            SearchPresetCodec.MAX_FILTER_ITEMS,
            SearchPresetCodec.decode(rawPayload(filters = """{"tags":[$fiftyTags]}"""))?.spec?.filters?.tags?.size,
        )
        assertEquals(maxQuery, SearchPresetCodec.decode(rawPayload(query = "\"$maxQuery\""))?.query)
        assertNull(SearchPresetCodec.decode(rawPayload(filters = """{"tags":[$tooManyTags]}""")))
        assertNull(SearchPresetCodec.decode(rawPayload(filters = """{"categories":[$tooManyTags]}""")))
        assertNull(SearchPresetCodec.decode(rawPayload(query = "\"$tooLongQuery\"")))
        assertNull(SearchPresetCodec.decode(rawPayload(filters = """{"tags":["$tooLongItem"]}""")))
        assertNull(SearchPresetCodec.decode(rawPayload(filters = """{"author":"$tooLongItem"}""")))
        assertNull(SearchPresetCodec.decode(rawPayload(filters = """{"tags":[1]}""")))
        assertNull(SearchPresetCodec.decode(rawPayload(filters = """{"popular":"true"}""")))
    }

    @Test
    fun rejectsOversizedAndDeeplyNestedPayloads() {
        val valid = SearchPresetCodec.encode("x", SearchSpec(query = "x"), languageId = 1)
        assertNull(
            SearchPresetCodec.decode(valid + " ".repeat(SearchPresetCodec.MAX_PAYLOAD_BYTES)),
        )
        assertNull(SearchPresetCodec.decode("[".repeat(40) + "]".repeat(40)))
    }

    private fun encoded(query: String, spec: SearchSpec, languageId: Int = 1): String {
        val result = SearchPresetCodec.encodeOrError(query, spec, languageId)
        assertTrue("Expected encoded payload, got $result", result is SearchPresetEncodeResult.Encoded)
        return (result as SearchPresetEncodeResult.Encoded).payload
    }

    private fun rejection(query: String, spec: SearchSpec, languageId: Int = 1): String {
        val result = SearchPresetCodec.encodeOrError(query, spec, languageId)
        assertTrue("Expected rejection, got $result", result is SearchPresetEncodeResult.Rejected)
        return (result as SearchPresetEncodeResult.Rejected).message
    }

    @Test
    fun encodeEnforcesTheSameQueryAndFilterLimitsAsDecode() {
        val maxQuery = "q".repeat(SearchPresetCodec.MAX_QUERY_CHARS)
        val maxQueryPayload = encoded(maxQuery, SearchSpec(query = maxQuery))
        assertEquals(maxQuery, SearchPresetCodec.decode(maxQueryPayload)?.query)
        assertEquals(
            "Search query must be 500 characters or fewer.",
            rejection("q".repeat(SearchPresetCodec.MAX_QUERY_CHARS + 1), SearchSpec()),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawPayload(query = "\"${"q".repeat(SearchPresetCodec.MAX_QUERY_CHARS + 1)}\""),
            ),
        )

        val fiftyTags = (1..SearchPresetCodec.MAX_FILTER_ITEMS).map { "tag$it" }.toSet()
        val fiftyOneTags = (1..SearchPresetCodec.MAX_FILTER_ITEMS + 1).map { "tag$it" }.toSet()
        assertEquals(
            fiftyTags,
            SearchPresetCodec.decode(encoded("", SearchSpec(filters = SearchFilters(tags = fiftyTags))))?.spec?.filters?.tags,
        )
        assertEquals("Use at most 50 tags.", rejection("", SearchSpec(filters = SearchFilters(tags = fiftyOneTags))))
        assertEquals("Use at most 50 categories.", rejection("", SearchSpec(filters = SearchFilters(categories = fiftyOneTags))))
        assertEquals("Use at most 50 excluded tags.", rejection("", SearchSpec(filters = SearchFilters(excludedTags = fiftyOneTags))))
        assertEquals("Use at most 50 excluded categories.", rejection("", SearchSpec(filters = SearchFilters(excludedCategories = fiftyOneTags))))

        val maxItem = "t".repeat(SearchPresetCodec.MAX_FILTER_ITEM_CHARS)
        val maxItemPayload = encoded("", SearchSpec(filters = SearchFilters(tags = setOf(maxItem))))
        assertEquals(setOf(maxItem), SearchPresetCodec.decode(maxItemPayload)?.spec?.filters?.tags)
        assertEquals(
            "Filter values must be 120 characters or fewer.",
            rejection("", SearchSpec(filters = SearchFilters(tags = setOf("${maxItem}t")))),
        )
        assertNull(SearchPresetCodec.decode(rawPayload(filters = """{"tags":["${maxItem}t"]}""")))

        val maxAuthor = "a".repeat(SearchPresetCodec.MAX_FILTER_ITEM_CHARS)
        assertEquals(
            maxAuthor,
            SearchPresetCodec.decode(encoded("", SearchSpec(filters = SearchFilters(author = maxAuthor))))?.spec?.filters?.author,
        )
        assertEquals(
            "Author must be 120 characters or fewer.",
            rejection("", SearchSpec(filters = SearchFilters(author = "${maxAuthor}a"))),
        )
        assertEquals(
            "Sort must be 120 characters or fewer.",
            rejection("", SearchSpec(filters = SearchFilters(liveSort = "${maxAuthor}a"))),
        )
        assertEquals(
            "Filter values cannot be blank.",
            rejection("", SearchSpec(filters = SearchFilters(tags = setOf("  ")))),
        )
    }

    @Test
    fun encodeRejectsUnsupportedLanguageAndInvalidExclusions() {
        assertEquals("Choose a supported language.", rejection("x", SearchSpec(), languageId = 0))
        assertEquals("Choose a supported language.", rejection("x", SearchSpec(), languageId = 99))
        assertNotNull(SearchPresetCodec.decode(encoded("x", SearchSpec(), languageId = 8)))

        assertEquals(
            "A category cannot be both included and excluded.",
            rejection(
                "",
                SearchSpec(
                    filters = SearchFilters(
                        categories = setOf("Romance"),
                        excludedCategories = setOf("romance"),
                    ),
                ),
            ),
        )
        assertEquals(
            "A tag cannot be both included and excluded.",
            rejection(
                "",
                SearchSpec(
                    filters = SearchFilters(tags = setOf("Office"), excludedTags = setOf("office")),
                ),
            ),
        )
        val twentyOne = (1..21).map { "tag$it" }.toSet()
        assertEquals(
            "Exclude at most 20 tags.",
            rejection("", SearchSpec(filters = SearchFilters(excludedTags = twentyOne))),
        )
        assertEquals(
            "Exclude at most 20 categories.",
            rejection("", SearchSpec(filters = SearchFilters(excludedCategories = twentyOne))),
        )

        val thrown = assertThrows(IllegalArgumentException::class.java) {
            SearchPresetCodec.encode("q".repeat(SearchPresetCodec.MAX_QUERY_CHARS + 1), SearchSpec(), 1)
        }
        assertEquals("Search query must be 500 characters or fewer.", thrown.message)
    }

    @Test
    fun enforcesUtf8PayloadByteCapAtExactBoundary() {
        val maxBytes = SearchPresetCodec.MAX_PAYLOAD_BYTES
        val fullTags = (0 until 44).map { index ->
            "\u20AC".repeat(SearchPresetCodec.MAX_FILTER_ITEM_CHARS - 1) + ('A' + index)
        }
        val probePayload = encoded("", SearchSpec(filters = SearchFilters(tags = (fullTags + "a").toSet())))
        val probeBytes = probePayload.toByteArray(Charsets.UTF_8).size
        assertTrue(probeBytes < maxBytes)

        val targetLastBytes = maxBytes - (probeBytes - 1)
        val lastTag = "\u20AC".repeat(targetLastBytes / 3) + "a".repeat(targetLastBytes % 3)
        val atLimitTags = (fullTags + lastTag).toSet()
        val atLimitPayload = encoded("", SearchSpec(filters = SearchFilters(tags = atLimitTags)))
        assertEquals(maxBytes, atLimitPayload.toByteArray(Charsets.UTF_8).size)
        assertTrue(atLimitPayload.length < maxBytes)
        assertEquals(atLimitTags, SearchPresetCodec.decode(atLimitPayload)?.spec?.filters?.tags)

        val overLimitLastTag = lastTag + "a"
        assertEquals(
            "This search is too large to save (maximum 16 KB).",
            rejection("", SearchSpec(filters = SearchFilters(tags = (fullTags + overLimitLastTag).toSet()))),
        )
        val oversizedRaw = atLimitPayload.replace("\"query\":\"\"", "\"query\":\"a\"")
        assertEquals(maxBytes + 1, oversizedRaw.toByteArray(Charsets.UTF_8).size)
        assertNull(SearchPresetCodec.decode(oversizedRaw))
    }

    @Test
    fun encodeNormalizesWhitespaceAndBlankOptionalsSoPayloadRoundTrips() {
        val spec = SearchSpec(
            query = "  quiet story  ",
            scope = SearchScope.Poetry,
            sort = SearchSort.WordCount,
            filters = SearchFilters(
                categories = setOf(" Romance "),
                author = "  writer  ",
                tags = setOf(" office "),
                liveSort = "  date desc  ",
                excludedTags = setOf(" audio "),
                excludedCategories = setOf(" Poetry "),
            ),
        )
        val payload = encoded("  quiet story  ", spec, languageId = 3)
        val decoded = SearchPresetCodec.decode(payload)
        assertNotNull(decoded)
        val parsed = requireNotNull(decoded)
        assertEquals("quiet story", parsed.query)
        assertEquals("writer", parsed.spec.filters.author)
        assertEquals(setOf("Romance"), parsed.spec.filters.categories)
        assertEquals(setOf("office"), parsed.spec.filters.tags)
        assertEquals("date desc", parsed.spec.filters.liveSort)
        assertEquals(setOf("audio"), parsed.spec.filters.excludedTags)
        assertEquals(setOf("Poetry"), parsed.spec.filters.excludedCategories)
        assertEquals(3, parsed.languageId)
        assertEquals(payload, encoded(parsed.query, parsed.spec, parsed.languageId))

        val blankOptionalPayload = encoded(
            "",
            SearchSpec(filters = SearchFilters(author = "   ", liveSort = "")),
        )
        assertNull(SearchPresetCodec.decode(blankOptionalPayload)?.spec?.filters?.author)
        assertNull(SearchPresetCodec.decode(blankOptionalPayload)?.spec?.filters?.liveSort)
    }

    @Test
    fun decodesExistingValidPresetsAndRejectsMalformedOnes() {
        val existingValid = """{"version":1,"query":"quiet","scope":"Stories","sort":"Title","filters":{"categories":["Romance"],"author":"Writer","tags":["slow burn"],"popular":true,"winner":false,"editorsChoice":true,"liveSort":"vote desc","excludedTags":["audio"],"excludedCategories":["Poetry"],"hideRead":true,"exactPhrase":false},"languageId":2,"legacyField":"ignored"}"""
        val parsed = requireNotNull(SearchPresetCodec.decode(existingValid))
        assertEquals("quiet", parsed.query)
        assertEquals(2, parsed.languageId)
        assertEquals(SearchScope.Stories, parsed.spec.scope)
        assertEquals("Writer", parsed.spec.filters.author)
        assertEquals(setOf("Romance"), parsed.spec.filters.categories)
        assertEquals(setOf("slow burn"), parsed.spec.filters.tags)
        assertEquals("vote desc", parsed.spec.filters.liveSort)
        assertEquals(setOf("audio"), parsed.spec.filters.excludedTags)
        assertEquals(setOf("Poetry"), parsed.spec.filters.excludedCategories)
        assertTrue(parsed.spec.filters.hideRead)
        assertEquals(parsed, SearchPresetCodec.decode(encoded(parsed.query, parsed.spec, parsed.languageId)))

        assertNull(SearchPresetCodec.decode("""{"query":"x","scope":"Stories","sort":"Title","filters":{},"languageId":1}"""))
        val legacyWithoutQuery = requireNotNull(
            SearchPresetCodec.decode("""{"version":1,"scope":"Stories","sort":"Title","filters":{},"languageId":1}"""),
        )
        assertEquals("", legacyWithoutQuery.query)
        assertTrue(legacyWithoutQuery.spec.filters == SearchFilters())
        assertNull(SearchPresetCodec.decode("""{"version":1,"query":"x","scope":"Stories","sort":"Title","filters":{}}"""))
        assertNull(SearchPresetCodec.decode("""{"version":1,"query":"x","scope":"Stories","sort":"Title","languageId":1}"""))
        assertNull(SearchPresetCodec.decode("""{"version":1,"query":"x","scope":"Unknown","sort":"Title","filters":{},"languageId":1}"""))
        assertNull(SearchPresetCodec.decode("""{"version":1,"query":"x","scope":"Stories","sort":"Unknown","filters":{},"languageId":1}"""))
        assertNull(SearchPresetCodec.decode("""{"version":1,"query":"x","scope":"Stories","sort":"Title","filters":null,"languageId":1}"""))
        assertNull(SearchPresetCodec.decode("""{"version":1,"query":1,"scope":"Stories","sort":"Title","filters":{},"languageId":1}"""))
        val excessiveExclusions = (1..21).joinToString(",") { "\"tag$it\"" }
        assertNull(SearchPresetCodec.decode(rawPayload(filters = """{"excludedTags":[$excessiveExclusions]}""")))
    }
}
