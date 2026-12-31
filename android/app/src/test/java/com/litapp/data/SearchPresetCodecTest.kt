package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        val existingValid = """{"version":1,"query":"quiet","scope":"Stories","sort":"Title","filters":{"categories":["Romance"],"author":"Writer","tags":["slow burn"],"popular":true,"winner":false,"editorsChoice":true,"liveSort":"vote desc","excludedTags":["audio"],"excludedCategories":["Poetry"],"hideRead":true,"exactPhrase":false},"languageId":2}"""
        val parsed = requireNotNull(SearchPresetCodec.decode(existingValid))
        assertNull(
            SearchPresetCodec.decode(
                """{"version":1,"query":"quiet","scope":"Stories","sort":"Title","filters":{},"languageId":2,"legacyField":"ignored"}""",
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                """{"version":1,"query":"quiet","scope":"Stories","sort":"Title","filters":{"unknown":true},"languageId":2}""",
            ),
        )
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

    @Test
    fun legacyPayloadsDecodeAsLiteroticaWithDefaultLitxdbOptions() {
        val parsed = requireNotNull(SearchPresetCodec.decode(rawPayload()))
        assertEquals(SearchEngine.Literotica, parsed.spec.engine)
        assertEquals(LitXdbSearchOptions(), parsed.spec.litxdb)
        assertTrue(parsed.spec.litxdb.isDefault)

        val explicit = """{"version":1,"query":"x","scope":"Stories","sort":"Title","filters":{},"languageId":1,"engine":"Literotica"}"""
        val explicitParsed = requireNotNull(SearchPresetCodec.decode(explicit))
        assertEquals(SearchEngine.Literotica, explicitParsed.spec.engine)
        assertTrue(explicitParsed.spec.litxdb.isDefault)

        val encodedDefault = encoded("x", SearchSpec(query = "x"), languageId = 1)
        assertFalse(encodedDefault.contains("\"engine\""))
        assertFalse(encodedDefault.contains("\"litxdb\""))
    }

    @Test
    fun roundTripsLitxdbFullOptions() {
        val options = LitXdbSearchOptions(
            minRating = 4,
            minWords = 1_000,
            maxWords = 50_000,
            includeSeries = true,
            sort = LitXdbSort.Newest,
            categories = setOf("Romance", "Science Fiction"),
            tagGroups = listOf(
                LitXdbTagGroup(tags = setOf("slow burn", "office"), logic = LitXdbTagLogic.Any),
                LitXdbTagGroup(tags = setOf("mystery"), logic = LitXdbTagLogic.All),
            ),
            excludedTags = setOf("audio"),
        )
        for (sort in listOf(LitXdbSort.Newest, LitXdbSort.Views)) {
            val spec = SearchSpec(
                query = "quiet story",
                engine = SearchEngine.LitXdb,
                litxdb = options.copy(sort = sort),
            )
            val payload = encoded("  quiet story  ", spec, languageId = 1)
            assertTrue(payload.contains("\"engine\":\"LitXdb\""))
            assertTrue(payload.contains("\"litxdb\":"))
            val decoded = requireNotNull(SearchPresetCodec.decode(payload))
            assertEquals("quiet story", decoded.query)
            assertEquals(1, decoded.languageId)
            assertEquals(SearchEngine.LitXdb, decoded.spec.engine)
            assertEquals(spec.copy(query = "quiet story"), decoded.spec)
            assertEquals(payload, encoded(decoded.query, decoded.spec, decoded.languageId))
        }
        val nonEnglishSpec = SearchSpec(
            query = "quiet story",
            engine = SearchEngine.LitXdb,
            litxdb = options,
        )
        val nonEnglish = SearchPresetCodec.encodeOrError("quiet story", nonEnglishSpec, languageId = 8)
        assertTrue(nonEnglish is SearchPresetEncodeResult.Rejected)
    }

    @Test
    fun roundTripsLitxdbDefaultOptionsAndLocalHideRead() {
        val defaultSpec = SearchSpec(query = "plain query", engine = SearchEngine.LitXdb)
        val defaultPayload = encoded("plain query", defaultSpec, languageId = 1)
        val decodedDefault = requireNotNull(SearchPresetCodec.decode(defaultPayload))
        assertEquals("plain query", decodedDefault.query)
        assertEquals(defaultSpec, decodedDefault.spec)
        assertTrue(decodedDefault.spec.litxdb.isDefault)

        val hideReadSpec = SearchSpec(
            query = "quiet",
            engine = SearchEngine.LitXdb,
            filters = SearchFilters(hideRead = true),
        )
        val hideReadPayload = encoded("quiet", hideReadSpec, languageId = 1)
        val decodedHideRead = requireNotNull(SearchPresetCodec.decode(hideReadPayload))
        assertEquals("quiet", decodedHideRead.query)
        assertEquals(hideReadSpec, decodedHideRead.spec)
        assertTrue(decodedHideRead.spec.filters.hideRead)
    }

    @Test
    fun litxdbEncodeNormalizesOptionsSoPayloadRoundTrips() {
        val spec = litxdbSearchSpec(
            query = "  quiet story  ",
            options = LitXdbSearchOptions(
                categories = setOf(" Romance "),
                tagGroups = listOf(
                    LitXdbTagGroup(tags = setOf(" slow burn ", "office"), logic = LitXdbTagLogic.Any),
                ),
                excludedTags = setOf(" audio "),
            ),
        )
        val payload = encoded("  quiet story  ", spec, languageId = 1)
        val decoded = requireNotNull(SearchPresetCodec.decode(payload))
        assertEquals("quiet story", decoded.query)
        assertEquals(setOf("Romance"), decoded.spec.litxdb.categories)
        assertEquals(
            listOf(LitXdbTagGroup(tags = setOf("slow burn", "office"), logic = LitXdbTagLogic.Any)),
            decoded.spec.litxdb.tagGroups,
        )
        assertEquals(setOf("audio"), decoded.spec.litxdb.excludedTags)
        assertEquals(payload, encoded(decoded.query, decoded.spec, decoded.languageId))
    }

    @Test
    fun encodeRejectsLitxdbOfficialFiltersAndInvalidOptions() {
        val officialOnlyFilters = listOf(
            SearchFilters(categories = setOf("Romance")),
            SearchFilters(tags = setOf("office")),
            SearchFilters(author = "Writer"),
            SearchFilters(popular = true),
            SearchFilters(winner = true),
            SearchFilters(editorsChoice = true),
            SearchFilters(liveSort = "vote desc"),
            SearchFilters(excludedTags = setOf("audio")),
            SearchFilters(excludedCategories = setOf("Poetry")),
            SearchFilters(exactPhrase = true),
        )
        for (filters in officialOnlyFilters) {
            assertEquals(
                "Literotica-only filters cannot be used with LitXDB.",
                rejection("", litxdbSearchSpec(filters = filters)),
            )
        }
        assertEquals(
            "That sort choice is not available for LitXDB.",
            rejection("", litxdbSearchSpec(sort = SearchSort.WordCount)),
        )
        assertEquals(
            "Choose a rating between 1 and 5.",
            rejection("", litxdbSearchSpec(options = LitXdbSearchOptions(minRating = 6))),
        )
        assertEquals(
            "Minimum words must be between 1 and 10000000.",
            rejection("", litxdbSearchSpec(options = LitXdbSearchOptions(minWords = 0))),
        )
        assertEquals(
            "Maximum words must be between 1 and 10000000.",
            rejection("", litxdbSearchSpec(options = LitXdbSearchOptions(maxWords = 10_000_001))),
        )
        assertEquals(
            "Minimum words cannot be greater than maximum words.",
            rejection(
                "",
                litxdbSearchSpec(options = LitXdbSearchOptions(minWords = 500, maxWords = 100)),
            ),
        )
        assertEquals(
            "Each tag group needs at least one tag.",
            rejection(
                "",
                litxdbSearchSpec(
                    options = LitXdbSearchOptions(tagGroups = listOf(LitXdbTagGroup())),
                ),
            ),
        )
        assertEquals(
            "A tag can appear in only one group.",
            rejection(
                "",
                litxdbSearchSpec(
                    options = LitXdbSearchOptions(
                        tagGroups = listOf(
                            LitXdbTagGroup(tags = setOf("Office")),
                            LitXdbTagGroup(tags = setOf("office")),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(
            "A tag cannot be both included and excluded.",
            rejection(
                "",
                litxdbSearchSpec(
                    options = LitXdbSearchOptions(
                        tagGroups = listOf(LitXdbTagGroup(tags = setOf("office"))),
                        excludedTags = setOf("Office"),
                    ),
                ),
            ),
        )
        val tooManyCategories = (1..SearchPresetCodec.MAX_FILTER_ITEMS + 1)
            .map { "category$it" }
            .toSet()
        assertEquals(
            "Use at most 50 categories.",
            rejection("", litxdbSearchSpec(options = LitXdbSearchOptions(categories = tooManyCategories))),
        )
        val sixGroups = (1..6).map { index ->
            LitXdbTagGroup(tags = setOf("tag$index"), logic = LitXdbTagLogic.Any)
        }
        assertEquals(
            "Use at most 5 tag groups.",
            rejection("", litxdbSearchSpec(options = LitXdbSearchOptions(tagGroups = sixGroups))),
        )
        val fiftyOneTags = (1..SearchPresetCodec.MAX_FILTER_ITEMS + 1).map { "tag$it" }.toSet()
        val tooManyGroupedTags = listOf(
            LitXdbTagGroup(tags = fiftyOneTags.take(30).toSet()),
            LitXdbTagGroup(tags = fiftyOneTags.drop(30).toSet()),
        )
        assertEquals(
            "Use at most 50 tags.",
            rejection(
                "",
                litxdbSearchSpec(options = LitXdbSearchOptions(tagGroups = tooManyGroupedTags)),
            ),
        )
        val twentyOneExcluded = (1..21).map { "tag$it" }.toSet()
        assertEquals(
            "Exclude at most 20 tags.",
            rejection(
                "",
                litxdbSearchSpec(options = LitXdbSearchOptions(excludedTags = twentyOneExcluded)),
            ),
        )
    }

    @Test
    fun encodeRejectsOversizedLitxdbPayload() {
        val wide = "\u20AC".repeat(SearchPresetCodec.MAX_FILTER_ITEM_CHARS - 2)
        val categories = (1..SearchPresetCodec.MAX_FILTER_ITEMS)
            .map { index -> wide + index.toString().padStart(2, '0') }
            .toSet()
        assertEquals(
            "This search is too large to save (maximum 16 KB).",
            rejection("", litxdbSearchSpec(options = LitXdbSearchOptions(categories = categories))),
        )
    }

    @Test
    fun encodeRejectsLitxdbOptionsOnLiteroticaSearch() {
        assertEquals(
            "Literotica searches cannot include LitXDB options.",
            rejection(
                "quiet",
                SearchSpec(
                    query = "quiet",
                    engine = SearchEngine.Literotica,
                    litxdb = LitXdbSearchOptions(minRating = 4),
                ),
            ),
        )
        assertEquals(
            "Literotica searches cannot include LitXDB options.",
            rejection(
                "quiet",
                SearchSpec(
                    query = "quiet",
                    engine = SearchEngine.Literotica,
                    litxdb = LitXdbSearchOptions(categories = setOf("   ")),
                ),
            ),
        )
        val encodedDefault = encoded(
            "quiet",
            SearchSpec(query = "quiet", engine = SearchEngine.Literotica),
            languageId = 1,
        )
        assertEquals(SearchEngine.Literotica, SearchPresetCodec.decode(encodedDefault)?.spec?.engine)
    }

    @Test
    fun decodesLitxdbPayloadsAndRejectsMalformedFields() {
        val manual = rawEnginePayload(
            engine = "\"LitXdb\"",
            litxdb = """{"minRating":4,"minWords":1000,"maxWords":5000,"includeSeries":true,"sort":"Newest","categories":["Romance","Office"],"tagGroups":[{"tags":["slow burn"],"logic":"All"},{"tags":["mystery"],"logic":"Any"}],"excludedTags":["audio"]}""",
        )
        val parsed = requireNotNull(SearchPresetCodec.decode(manual))
        assertEquals(SearchEngine.LitXdb, parsed.spec.engine)
        assertEquals(
            LitXdbSearchOptions(
                minRating = 4,
                minWords = 1000,
                maxWords = 5000,
                includeSeries = true,
                sort = LitXdbSort.Newest,
                categories = setOf("Romance", "Office"),
                tagGroups = listOf(
                    LitXdbTagGroup(tags = setOf("slow burn"), logic = LitXdbTagLogic.All),
                    LitXdbTagGroup(tags = setOf("mystery"), logic = LitXdbTagLogic.Any),
                ),
                excludedTags = setOf("audio"),
            ),
            parsed.spec.litxdb,
        )
        val hideRead = rawEnginePayload(
            engine = "\"LitXdb\"",
            litxdb = """{"sort":"Rating"}""",
            filters = """{"hideRead":true}""",
        )
        val hideReadParsed = requireNotNull(SearchPresetCodec.decode(hideRead))
        assertTrue(hideReadParsed.spec.filters.hideRead)
        assertEquals(SearchEngine.LitXdb, hideReadParsed.spec.engine)

        assertNull(SearchPresetCodec.decode(rawEnginePayload(engine = "\"Other\"")))
        assertNull(SearchPresetCodec.decode(rawEnginePayload(engine = "\"litxdb\"")))
        assertNull(SearchPresetCodec.decode(rawEnginePayload(engine = "1")))
        assertNull(SearchPresetCodec.decode(rawEnginePayload(engine = "null")))
        assertNull(SearchPresetCodec.decode(rawEnginePayload(engine = "\"LitXdb\"")))
        assertNull(SearchPresetCodec.decode(rawEnginePayload(engine = "\"LitXdb\"", litxdb = "[]")))
        assertNull(SearchPresetCodec.decode(rawEnginePayload(engine = "\"LitXdb\"", litxdb = "null")))
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"sort":"Rating","extra":1}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"minRating":"4"}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"minRating":4.0}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"minWords":"1000"}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"includeSeries":"true"}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"includeSeries":null}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"sort":"rating"}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"sort":1}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"categories":"Romance"}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"categories":[1]}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"tagGroups":[1]}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"tagGroups":{"tags":["a"],"logic":"Any"}}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"tagGroups":[{"tags":"a","logic":"Any"}]}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"tagGroups":[{"tags":["a"],"logic":"Both"}]}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"tagGroups":[{"tags":["a"]}]}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"tagGroups":[{"tags":[],"logic":"Any"}]}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"tagGroups":[{"tags":["a"],"logic":"Any","extra":true}]}""",
                ),
            ),
        )
    }

    @Test
    fun decodeRejectsInvalidLitxdbPresetsAndMixingWithLiterotica() {
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"sort":"Rating"}""",
                    filters = """{"tags":["office"]}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"sort":"Rating"}""",
                    filters = """{"author":"Writer"}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"sort":"Rating"}""",
                    filters = """{"excludedTags":["audio"]}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"sort":"Rating"}""",
                    sort = "\"WordCount\"",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"tagGroups":[{"tags":["a"],"logic":"Any"},{"tags":["A"],"logic":"Any"}]}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"tagGroups":[{"tags":["a"],"logic":"Any"}],"excludedTags":["A"]}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(
                    engine = "\"LitXdb\"",
                    litxdb = """{"minWords":500,"maxWords":100}""",
                ),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"LitXdb\"", litxdb = """{"minRating":6}"""),
            ),
        )

        val defaultLitxdbOnLiterotica = rawEnginePayload(
            engine = "\"Literotica\"",
            litxdb = """{"sort":"Rating"}""",
        )
        val parsedLegacy = requireNotNull(SearchPresetCodec.decode(defaultLitxdbOnLiterotica))
        assertEquals(SearchEngine.Literotica, parsedLegacy.spec.engine)
        assertTrue(parsedLegacy.spec.litxdb.isDefault)
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(engine = "\"Literotica\"", litxdb = """{"minRating":4}"""),
            ),
        )
        assertNull(
            SearchPresetCodec.decode(
                rawEnginePayload(litxdb = """{"categories":["Romance"]}"""),
            ),
        )
    }

    private fun rawEnginePayload(
        engine: String? = null,
        litxdb: String? = null,
        filters: String = """{"categories":[],"tags":[],"excludedTags":[],"excludedCategories":[]}""",
        sort: String = "\"Title\"",
    ): String {
        val engineField = if (engine == null) "" else ",\"engine\":$engine"
        val litxdbField = if (litxdb == null) "" else ",\"litxdb\":$litxdb"
        return """{"version":1,"query":"x","scope":"Stories","sort":$sort,"filters":$filters,"languageId":1$engineField$litxdbField}"""
    }

    private fun litxdbSearchSpec(
        query: String = "",
        filters: SearchFilters = SearchFilters(),
        options: LitXdbSearchOptions = LitXdbSearchOptions(),
        sort: SearchSort = SearchSort.Title,
    ): SearchSpec = SearchSpec(
        query = query,
        sort = sort,
        filters = filters,
        engine = SearchEngine.LitXdb,
        litxdb = options,
    )
}
