package com.litapp.litxdb

import com.litapp.core.LITXDB_MAX_PAGE
import com.litapp.data.LitXdbLookupSuggestion
import com.litapp.data.LitXdbSearchItem
import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.LitXdbSort
import com.litapp.data.LitXdbTagGroup
import com.litapp.data.LitXdbTagLogic
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeTransport(
    private val handler: (LitxdbHttpRequest) -> LitxdbHttpResponse = { error("unexpected request") },
) : LitxdbHttpTransport {
    val requests = mutableListOf<LitxdbHttpRequest>()
    var cancelCalls = 0

    override fun execute(request: LitxdbHttpRequest): LitxdbHttpResponse {
        requests.add(request)
        return handler(request)
    }

    override fun cancelActive() {
        cancelCalls += 1
    }
}

private fun validItemJson(index: Int, extra: String = ""): String =
    """{"slug":"story-$index","url":"https://www.literotica.com/s/story-$index","site":"literotica","title":"Story $index","description":"Description $index","author":"Author $index","category":"Romance","tags":["ocean","travel"],"rating":4.5,"rating_count":10,"views":100,"favorites":5,"word_count":3500,"series_words":12000,"published":"2026-01-01","chapter":2,"hosted":false,"gone":false$extra}"""

private fun searchResponse(total: Int, items: List<String>, extraRoot: String = ""): String =
    """{"total":$total,"results":[${items.joinToString(",")}]$extraRoot}"""

class LitXdbClientTest {
    @Test
    fun buildsExactDeterministicSearchRequest() {
        val options = LitXdbSearchOptions(
            minRating = 4,
            minWords = 12250,
            maxWords = 33249,
            includeSeries = true,
            sort = LitXdbSort.Views,
            categories = setOf("Romance", "Adventure"),
            tagGroups = listOf(
                LitXdbTagGroup(setOf("travel", "ocean"), LitXdbTagLogic.All),
                LitXdbTagGroup(setOf("sunset", "forest"), LitXdbTagLogic.Any),
            ),
            excludedTags = setOf("winter", "rain"),
        )
        val expected =
            """{"v":1,"q":"lighthouse","tags":{"include":[{"tags":["ocean","travel"],"logic":"and"},{"tags":["forest","sunset"],"logic":"or"}],"exclude":["rain","winter"]},"authors":{"include":[],"exclude":[]},"categories":{"include":["Adventure","Romance"],"exclude":[]},"min_rating":4,"words":{"min":12250,"max":33249,"series":true},"sort":["views"],"page":2,"page_size":25}"""

        val built = buildLitxdbSearchRequest("  lighthouse  ", options, 2) as LitxdbBuildResult.Built
        assertEquals(LitxdbHttpMethod.POST, built.request.method)
        assertEquals("https://litxdb.com/api/search", built.request.url)
        assertEquals(expected, built.request.body)

        val reordered = options.copy(
            categories = setOf("Adventure", "Romance"),
            tagGroups = listOf(
                LitXdbTagGroup(setOf("ocean", "travel"), LitXdbTagLogic.All),
                LitXdbTagGroup(setOf("forest", "sunset"), LitXdbTagLogic.Any),
            ),
            excludedTags = setOf("rain", "winter"),
        )
        val again = buildLitxdbSearchRequest("lighthouse", reordered, 2) as LitxdbBuildResult.Built
        assertEquals(expected, again.request.body)
    }

    @Test
    fun buildsMinimalDefaultRequest() {
        val minimal = buildLitxdbSearchRequest("   ", LitXdbSearchOptions(), 0) as LitxdbBuildResult.Built
        assertEquals(
            """{"v":1,"tags":{"include":[],"exclude":[]},"authors":{"include":[],"exclude":[]},"categories":{"include":[],"exclude":[]},"sort":["rating"],"page":0,"page_size":25}""",
            minimal.request.body,
        )

        val partial = buildLitxdbSearchRequest(
            "",
            LitXdbSearchOptions(minWords = 100, includeSeries = true),
            0,
            10,
        ) as LitxdbBuildResult.Built
        assertEquals(
            """{"v":1,"tags":{"include":[],"exclude":[]},"authors":{"include":[],"exclude":[]},"categories":{"include":[],"exclude":[]},"words":{"min":100,"series":true},"sort":["rating"],"page":0,"page_size":10}""",
            partial.request.body,
        )

        val maxOnly = buildLitxdbSearchRequest("", LitXdbSearchOptions(maxWords = 500), 1) as LitxdbBuildResult.Built
        assertTrue(
            maxOnly.request.body!!.contains(
                "\"words\":{\"max\":500},\"sort\":[\"rating\"],\"page\":1,\"page_size\":25"
            )
        )
    }

    @Test
    fun requestBuilderAndClientRejectInvalidBoundsBeforeTransport() {
        assertTrue(buildLitxdbSearchRequest("a".repeat(501), LitXdbSearchOptions(), 0) is LitxdbBuildResult.Invalid)
        assertTrue(buildLitxdbSearchRequest("a".repeat(500), LitXdbSearchOptions(), 0) is LitxdbBuildResult.Built)
        assertTrue(buildLitxdbSearchRequest("", LitXdbSearchOptions(), -1) is LitxdbBuildResult.Invalid)
        assertTrue(buildLitxdbSearchRequest("", LitXdbSearchOptions(), LITXDB_MAX_PAGE + 1) is LitxdbBuildResult.Invalid)
        assertTrue(buildLitxdbSearchRequest("", LitXdbSearchOptions(), LITXDB_MAX_PAGE) is LitxdbBuildResult.Built)
        assertTrue(buildLitxdbSearchRequest("", LitXdbSearchOptions(), 0, 0) is LitxdbBuildResult.Invalid)
        assertTrue(buildLitxdbSearchRequest("", LitXdbSearchOptions(), 0, 26) is LitxdbBuildResult.Invalid)
        assertTrue(buildLitxdbSearchRequest("", LitXdbSearchOptions(), 0, 1) is LitxdbBuildResult.Built)
        assertTrue(buildLitxdbSearchRequest("", LitXdbSearchOptions(), 0, 25) is LitxdbBuildResult.Built)

        val fiftyCategories = (1..50).map { "Cat $it" }.toSet()
        val fiftyOneCategories = (1..51).map { "Cat $it" }.toSet()
        assertTrue(
            buildLitxdbSearchRequest("", LitXdbSearchOptions(categories = fiftyCategories), 0) is LitxdbBuildResult.Built
        )
        assertTrue(
            buildLitxdbSearchRequest("", LitXdbSearchOptions(categories = fiftyOneCategories), 0) is LitxdbBuildResult.Invalid
        )

        val fiveGroups = (1..5).map { LitXdbTagGroup(setOf("tag$it")) }
        val sixGroups = (1..6).map { LitXdbTagGroup(setOf("tag$it")) }
        assertTrue(
            buildLitxdbSearchRequest("", LitXdbSearchOptions(tagGroups = fiveGroups), 0) is LitxdbBuildResult.Built
        )
        assertTrue(
            buildLitxdbSearchRequest("", LitXdbSearchOptions(tagGroups = sixGroups), 0) is LitxdbBuildResult.Invalid
        )

        val fiftyTags = listOf(
            LitXdbTagGroup((1..25).map { "a$it" }.toSet()),
            LitXdbTagGroup((1..25).map { "b$it" }.toSet()),
        )
        val fiftyOneTags = listOf(
            LitXdbTagGroup((1..26).map { "a$it" }.toSet()),
            LitXdbTagGroup((1..25).map { "b$it" }.toSet()),
        )
        assertTrue(
            buildLitxdbSearchRequest("", LitXdbSearchOptions(tagGroups = fiftyTags), 0) is LitxdbBuildResult.Built
        )
        assertTrue(
            buildLitxdbSearchRequest("", LitXdbSearchOptions(tagGroups = fiftyOneTags), 0) is LitxdbBuildResult.Invalid
        )

        val twentyExcluded = (1..20).map { "ex$it" }.toSet()
        val twentyOneExcluded = (1..21).map { "ex$it" }.toSet()
        assertTrue(
            buildLitxdbSearchRequest("", LitXdbSearchOptions(excludedTags = twentyExcluded), 0) is LitxdbBuildResult.Built
        )
        assertTrue(
            buildLitxdbSearchRequest("", LitXdbSearchOptions(excludedTags = twentyOneExcluded), 0) is LitxdbBuildResult.Invalid
        )

        val invalidOptions = listOf(
            LitXdbSearchOptions(minRating = 0),
            LitXdbSearchOptions(minRating = 6),
            LitXdbSearchOptions(minWords = 0),
            LitXdbSearchOptions(maxWords = 10_000_001),
            LitXdbSearchOptions(minWords = 200, maxWords = 100),
            LitXdbSearchOptions(tagGroups = listOf(LitXdbTagGroup(emptySet<String>()))),
            LitXdbSearchOptions(
                tagGroups = listOf(LitXdbTagGroup(setOf("ocean"))),
                excludedTags = setOf("ocean"),
            ),
        )
        for (options in invalidOptions) {
            assertTrue(
                "options=$options",
                buildLitxdbSearchRequest("", options, 0) is LitxdbBuildResult.Invalid,
            )
        }

        val transport = FakeTransport()
        val client = LitxdbSearchClient(transport)
        assertTrue(client.search("a".repeat(501), LitXdbSearchOptions(), 0) is LitxdbClientOutcome.Rejected)
        assertTrue(client.search("", LitXdbSearchOptions(minRating = 6), 0) is LitxdbClientOutcome.Rejected)
        assertTrue(client.search("", LitXdbSearchOptions(), -1) is LitxdbClientOutcome.Rejected)
        assertTrue(client.search("", LitXdbSearchOptions(), 0, 26) is LitxdbClientOutcome.Rejected)
        assertEquals(0, transport.requests.size)
    }

    @Test
    fun parsesPageWith23ValidAnd2MalformedItems() {
        val results = (1..23).map { validItemJson(it) } + listOf(
            """{"slug":"bad-1","url":"https://www.literotica.com/s/bad-1","title":123,"author":"A"}""",
            """{"slug":"bad-2","url":"https://www.literotica.com/s/bad-2","title":"Bad","author":"A","rating":"high"}""",
        )
        val transport = FakeTransport { LitxdbHttpResponse(200, body = searchResponse(113, results)) }
        val outcome = LitxdbSearchClient(transport).search("", LitXdbSearchOptions(), page = 1)

        assertEquals(1, transport.requests.size)
        assertEquals(LitxdbHttpMethod.POST, transport.requests[0].method)
        assertEquals("https://litxdb.com/api/search", transport.requests[0].url)
        val success = outcome as LitxdbClientOutcome.Success
        assertEquals(2, success.parsed.rejectedCount)

        val page = success.parsed.page
        assertEquals(113, page.total)
        assertEquals(23, page.items.size)
        assertEquals(1, page.page)
        assertEquals(25, page.pageSize)
        assertEquals(5, page.totalPages)
        assertTrue(page.hasPrevious)
        assertTrue(page.hasNext)

        val first = page.items.first()
        assertEquals("story-1", first.slug)
        assertEquals("https://www.literotica.com/s/story-1", first.url)
        assertEquals("literotica", first.site)
        assertEquals("Story 1", first.title)
        assertEquals("Description 1", first.description)
        assertEquals("Author 1", first.author)
        assertEquals("Romance", first.category)
        assertEquals(listOf("ocean", "travel"), first.tags)
        assertEquals(4.5, first.rating ?: 0.0, 0.0)
        assertEquals(10, first.ratingCount)
        assertEquals(100, first.views)
        assertEquals(5, first.favorites)
        assertEquals(3500, first.wordCount)
        assertEquals(12000, first.seriesWords)
        assertEquals("2026-01-01", first.published)
        assertEquals(2, first.chapter)
        assertFalse(first.hosted)
        assertFalse(first.gone)
    }

    @Test
    fun parsesDefaultsHostedGoneAndIgnoresUnknownFields() {
        val minimal = """{"slug":"min","url":"https://www.literotica.com/s/min","title":"Min","author":"Min Author","provider_rank":7}"""
        val full =
            """{"slug":"full","url":"https://www.literotica.com/s/full","site":"literotica","title":"Full","description":"Desc","author":"Auth","category":"Cat","tags":["a","b"],"rating":4,"rating_count":0,"views":0,"favorites":0,"word_count":0,"series_words":0,"published":"2026-02-03","chapter":0,"hosted":true,"gone":true,"tracking_id":"abc","_meta":{"sid":"x"}}"""
        val body = searchResponse(
            2,
            listOf(minimal, full),
            ""","tracking_id":"root-ignore","search_meta":{"id":"xyz"},"story_text":true""",
        )
        val transport = FakeTransport { LitxdbHttpResponse(200, body = body) }
        val outcome = LitxdbSearchClient(transport).search("", LitXdbSearchOptions(), 0) as LitxdbClientOutcome.Success

        assertEquals(0, outcome.parsed.rejectedCount)
        assertEquals(
            LitXdbSearchItem(
                slug = "min",
                url = "https://www.literotica.com/s/min",
                title = "Min",
                author = "Min Author",
            ),
            outcome.parsed.page.items[0],
        )
        assertEquals(
            LitXdbSearchItem(
                slug = "full",
                url = "https://www.literotica.com/s/full",
                site = "literotica",
                title = "Full",
                description = "Desc",
                author = "Auth",
                category = "Cat",
                tags = listOf("a", "b"),
                rating = 4.0,
                ratingCount = 0,
                views = 0,
                favorites = 0,
                wordCount = 0,
                seriesWords = 0,
                published = "2026-02-03",
                chapter = 0,
                hosted = true,
                gone = true,
            ),
            outcome.parsed.page.items[1],
        )
    }

    @Test
    fun rejectsMalformedItemsWithoutDroppingValidOnes() {
        val malformed = listOf(
            "\"just a string\"",
            "null",
            """{"url":"https://www.literotica.com/s/x","title":"T","author":"A"}""",
            """{"slug":"s","title":"T","author":"A"}""",
            """{"slug":"s","url":"u","title":"","author":"A"}""",
            """{"slug":"s","url":"u","title":"T"}""",
            """{"slug":"s","url":"u","title":"T","author":"A","description":5}""",
            """{"slug":"s","url":"u","title":"T","author":"A","category":[]}""",
            """{"slug":"s","url":"u","title":"T","author":"A","tags":"ocean"}""",
            """{"slug":"s","url":"u","title":"T","author":"A","tags":[1]}""",
            """{"slug":"s","url":"u","title":"T","author":"A","tags":[""]}""",
            """{"slug":"s","url":"u","title":"T","author":"A","rating":"4"}""",
            """{"slug":"s","url":"u","title":"T","author":"A","rating":1e999}""",
            """{"slug":"s","url":"u","title":"T","author":"A","rating_count":-1}""",
            """{"slug":"s","url":"u","title":"T","author":"A","rating_count":1.5}""",
            """{"slug":"s","url":"u","title":"T","author":"A","views":"10"}""",
            """{"slug":"s","url":"u","title":"T","author":"A","word_count":3.0}""",
            """{"slug":"s","url":"u","title":"T","author":"A","series_words":1e2}""",
            """{"slug":"s","url":"u","title":"T","author":"A","hosted":"true"}""",
            """{"slug":"s","url":"u","title":"T","author":"A","gone":1}""",
            """{"slug":"s","url":"u","title":"T","author":"A","chapter":-1}""",
            """{"slug":"s","url":"u","title":"T","author":"A","published":12}""",
            """{"slug":"s","url":"u","title":"T","author":"A","site":{}}""",
        )
        val results = malformed + validItemJson(1) + validItemJson(2)
        val transport = FakeTransport { LitxdbHttpResponse(200, body = searchResponse(25, results)) }
        val outcome = LitxdbSearchClient(transport).search("", LitXdbSearchOptions(), 0) as LitxdbClientOutcome.Success

        assertEquals(malformed.size, outcome.parsed.rejectedCount)
        assertEquals(2, outcome.parsed.page.items.size)
        assertEquals(25, outcome.parsed.page.total)
    }

    @Test
    fun reportsSchemaErrorsAndBoundsResultsArrayWithoutRetry() {
        val tooMany = (1..101).joinToString(",") { "{}" }
        val badBodies = listOf(
            "{",
            "[]",
            "",
            "null",
            """{"results":[]}""",
            """{"total":-1,"results":[]}""",
            """{"total":1.5,"results":[]}""",
            """{"total":"5","results":[]}""",
            """{"total":5}""",
            """{"total":5,"results":{}}""",
            """{"total":5,"items":[]}""",
            """{"total":5,"results":[$tooMany]}""",
            """{"total":5,"results":[],"total":6}""",
        )
        for (body in badBodies) {
            val transport = FakeTransport { LitxdbHttpResponse(200, body = body) }
            val outcome = LitxdbSearchClient(transport).search("", LitXdbSearchOptions(), 0)
            assertTrue("body=$body outcome=$outcome", outcome is LitxdbClientOutcome.Schema)
            assertEquals(1, transport.requests.size)
        }
    }

    @Test
    fun parsesHonestEmptyResult() {
        val transport = FakeTransport { LitxdbHttpResponse(200, body = """{"total":0,"results":[]}""") }
        val outcome = LitxdbSearchClient(transport).search("", LitXdbSearchOptions(), 0) as LitxdbClientOutcome.Success
        assertEquals(0, outcome.parsed.rejectedCount)
        val page = outcome.parsed.page
        assertEquals(0, page.total)
        assertTrue(page.items.isEmpty())
        assertEquals(0, page.totalPages)
        assertFalse(page.hasPrevious)
        assertFalse(page.hasNext)
    }

    @Test
    fun mapsHttpChallengesThrottlingUnavailableRejectedAndTransportErrors() {
        fun searchWith(response: LitxdbHttpResponse): Pair<LitxdbClientOutcome, Int> {
            val transport = FakeTransport { response }
            val outcome = LitxdbSearchClient(transport).search("", LitXdbSearchOptions(), 0)
            return outcome to transport.requests.size
        }

        val challenge = searchWith(LitxdbHttpResponse(403, body = "<html>challenge</html>"))
        assertTrue(challenge.first is LitxdbClientOutcome.Challenge)
        assertEquals(1, challenge.second)

        val mitigated = searchWith(LitxdbHttpResponse(503, headers = mapOf("Cf-Mitigated" to "challenge")))
        assertTrue(mitigated.first is LitxdbClientOutcome.Challenge)
        assertEquals(1, mitigated.second)

        val limited = searchWith(LitxdbHttpResponse(429, headers = mapOf("Retry-After" to "30")))
        val rateLimited = limited.first as LitxdbClientOutcome.RateLimited
        assertEquals(30, rateLimited.retryAfterSeconds)
        assertTrue(rateLimited.message.isNotBlank())
        assertEquals(1, limited.second)

        val limitedNoHeader = searchWith(LitxdbHttpResponse(429))
        assertNull((limitedNoHeader.first as LitxdbClientOutcome.RateLimited).retryAfterSeconds)

        val limitedDate = searchWith(
            LitxdbHttpResponse(429, headers = mapOf("retry-after" to "Wed, 21 Oct 2026 07:28:00 GMT"))
        )
        assertNull((limitedDate.first as LitxdbClientOutcome.RateLimited).retryAfterSeconds)

        val serverError = searchWith(LitxdbHttpResponse(500))
        val unavailable = serverError.first as LitxdbClientOutcome.Unavailable
        assertTrue(unavailable.retryable)
        assertEquals(1, serverError.second)

        val badRequest = searchWith(LitxdbHttpResponse(400))
        assertTrue(badRequest.first is LitxdbClientOutcome.Rejected)
        assertEquals(1, badRequest.second)
        assertTrue(searchWith(LitxdbHttpResponse(404)).first is LitxdbClientOutcome.Rejected)

        val redirect = searchWith(LitxdbHttpResponse(302, headers = mapOf("Location" to "https://evil.example/")))
        assertTrue(redirect.first is LitxdbClientOutcome.Rejected)
        assertEquals(1, redirect.second)

        val throwing = FakeTransport { throw IOException("boom") }
        val thrown = LitxdbSearchClient(throwing).search("", LitXdbSearchOptions(), 0)
        val thrownUnavailable = thrown as LitxdbClientOutcome.Unavailable
        assertTrue(thrownUnavailable.retryable)
        assertEquals(1, throwing.requests.size)

        val errorResponse = searchWith(LitxdbHttpResponse(status = 0, error = "timeout"))
        val errorUnavailable = errorResponse.first as LitxdbClientOutcome.Unavailable
        assertTrue(errorUnavailable.retryable)
        assertEquals(1, errorResponse.second)

        val tooLargeFromTransport = searchWith(LitxdbHttpResponse(status = 200, error = "response_too_large"))
        val tooLargeFailure = tooLargeFromTransport.first as LitxdbClientOutcome.Unavailable
        assertFalse(tooLargeFailure.retryable)
        assertEquals(1, tooLargeFromTransport.second)
    }

    @Test
    fun classifiesTransportPolicyAndOversizeErrorsWithoutRetry() {
        fun searchWith(response: LitxdbHttpResponse): LitxdbClientOutcome =
            LitxdbSearchClient(FakeTransport { response }).search("", LitXdbSearchOptions(), 0)

        val disallowed = searchWith(LitxdbHttpResponse(status = 0, error = "disallowed_request"))
        val disallowedRejected = disallowed as LitxdbClientOutcome.Rejected
        assertEquals("LitXDB request was not allowed.", disallowedRejected.message)

        val tooLarge = searchWith(LitxdbHttpResponse(status = 200, error = "response_too_large"))
        val tooLargeUnavailable = tooLarge as LitxdbClientOutcome.Unavailable
        assertFalse(tooLargeUnavailable.retryable)
        assertEquals("LitXDB response is too large.", tooLargeUnavailable.message)

        val lookupDisallowed = LitxdbSearchClient(
            FakeTransport { LitxdbHttpResponse(status = 0, error = "disallowed_request") },
        ).lookupTags("a")
        assertEquals(
            "LitXDB request was not allowed.",
            (lookupDisallowed as LitxdbLookupOutcome.Rejected).message,
        )

        // A zero status would otherwise read as retryable; the size error must override it.
        val lookupTooLarge = LitxdbSearchClient(
            FakeTransport { LitxdbHttpResponse(status = 0, error = "response_too_large") },
        ).lookupCategories() as LitxdbLookupOutcome.Unavailable
        assertFalse(lookupTooLarge.retryable)
        assertEquals("LitXDB response is too large.", lookupTooLarge.message)

        // Any other transport error keeps the existing retryable mapping.
        val otherError = searchWith(LitxdbHttpResponse(status = 0, error = "timeout"))
        assertTrue((otherError as LitxdbClientOutcome.Unavailable).retryable)
    }

    @Test
    fun rejectsOversizedResponsesAndDeclaredContentLength() {
        val oversizedBody = "{" + " ".repeat(LITXDB_MAX_RESPONSE_BYTES) + "}"
        val byBody = FakeTransport { LitxdbHttpResponse(200, body = oversizedBody) }
        val bodyOutcome = LitxdbSearchClient(byBody).search("", LitXdbSearchOptions(), 0)
        val bodyFailure = bodyOutcome as LitxdbClientOutcome.Unavailable
        assertFalse(bodyFailure.retryable)
        assertEquals(1, byBody.requests.size)

        val declared = FakeTransport {
            LitxdbHttpResponse(
                status = 200,
                headers = mapOf("Content-Length" to (LITXDB_MAX_RESPONSE_BYTES + 1).toString()),
                body = """{"total":0,"results":[]}""",
            )
        }
        val declaredOutcome = LitxdbSearchClient(declared).search("", LitXdbSearchOptions(), 0)
        val declaredFailure = declaredOutcome as LitxdbClientOutcome.Unavailable
        assertFalse(declaredFailure.retryable)
        assertEquals(1, declared.requests.size)

        val multiByteBody = "é".repeat(300_000)
        assertTrue(multiByteBody.length <= LITXDB_MAX_RESPONSE_BYTES)
        val byBytes = FakeTransport { LitxdbHttpResponse(200, body = multiByteBody) }
        val bytesOutcome = LitxdbSearchClient(byBytes).search("", LitXdbSearchOptions(), 0)
        val bytesFailure = bytesOutcome as LitxdbClientOutcome.Unavailable
        assertFalse(bytesFailure.retryable)
        assertEquals(1, byBytes.requests.size)
    }

    @Test
    fun lookupsAreExplicitAndParseSupportedShapes() {
        val transport = FakeTransport { request ->
            when (request.url) {
                "https://litxdb.com/api/categories" -> LitxdbHttpResponse(
                    200,
                    body = """[{"name":"Romance","count":120,"id":"opaque"},{"name":"Sci-Fi","count":0},{"name":"No Count"}]""",
                )
                "https://litxdb.com/api/tags?q=sci%20fi" -> LitxdbHttpResponse(
                    200,
                    body = """{"results":[{"name":"science fiction","count":7,"extra":true}]}""",
                )
                "https://litxdb.com/api/authors?q=%C3%A9%26x" -> LitxdbHttpResponse(
                    200,
                    body = """{"data":[{"name":"Émile","count":2}]}""",
                )
                "https://litxdb.com/api/tags?q=items" -> LitxdbHttpResponse(
                    200,
                    body = """{"items":[{"name":"item tag"}]}""",
                )
                else -> error("unexpected url ${request.url}")
            }
        }
        val client = LitxdbSearchClient(transport)
        assertEquals(0, transport.requests.size)

        val categories = client.lookupCategories() as LitxdbLookupOutcome.Success
        assertEquals(
            listOf(
                LitXdbLookupSuggestion("Romance", 120),
                LitXdbLookupSuggestion("Sci-Fi", 0),
                LitXdbLookupSuggestion("No Count", null),
            ),
            categories.suggestions,
        )
        assertEquals(1, transport.requests.size)
        assertEquals(LitxdbHttpMethod.GET, transport.requests[0].method)
        assertEquals("https://litxdb.com/api/categories", transport.requests[0].url)
        assertNull(transport.requests[0].body)

        val tags = client.lookupTags("  sci fi  ") as LitxdbLookupOutcome.Success
        assertEquals(listOf(LitXdbLookupSuggestion("science fiction", 7)), tags.suggestions)
        assertEquals(LitxdbHttpMethod.GET, transport.requests[1].method)
        assertEquals("https://litxdb.com/api/tags?q=sci%20fi", transport.requests[1].url)
        assertNull(transport.requests[1].body)

        val authors = client.lookupAuthors("é&x") as LitxdbLookupOutcome.Success
        assertEquals(listOf(LitXdbLookupSuggestion("Émile", 2)), authors.suggestions)
        assertEquals("https://litxdb.com/api/authors?q=%C3%A9%26x", transport.requests[2].url)

        val items = client.lookupTags("items") as LitxdbLookupOutcome.Success
        assertEquals(listOf(LitXdbLookupSuggestion("item tag")), items.suggestions)
        assertEquals(4, transport.requests.size)
    }

    @Test
    fun lookupPrefixBoundsRejectBeforeTransport() {
        val transport = FakeTransport { LitxdbHttpResponse(200, body = "[]") }
        val client = LitxdbSearchClient(transport)

        assertTrue(client.lookupTags("") is LitxdbLookupOutcome.Rejected)
        assertTrue(client.lookupTags("   ") is LitxdbLookupOutcome.Rejected)
        assertTrue(client.lookupTags("x".repeat(81)) is LitxdbLookupOutcome.Rejected)
        assertTrue(client.lookupAuthors("") is LitxdbLookupOutcome.Rejected)
        assertTrue(client.lookupAuthors("   ") is LitxdbLookupOutcome.Rejected)
        assertTrue(client.lookupAuthors("y".repeat(81)) is LitxdbLookupOutcome.Rejected)
        assertEquals(0, transport.requests.size)

        val accepted = client.lookupTags("x".repeat(80))
        assertTrue(accepted is LitxdbLookupOutcome.Success)
        assertEquals("https://litxdb.com/api/tags?q=${"x".repeat(80)}", transport.requests.single().url)
    }

    @Test
    fun lookupSchemaAndStatusFailures() {
        val tooMany = (1..51).joinToString(",") { "{\"name\":\"n$it\"}" }
        val badBodies = listOf(
            "{",
            "5",
            "{}",
            """{"results":{}}""",
            """[{"count":1}]""",
            """[{"name":""}]""",
            """[{"name":"${"n".repeat(121)}"}]""",
            """[{"name":"ok","count":-1}]""",
            """[{"name":"ok","count":1.5}]""",
            """[{"name":"ok","count":"1"}]""",
            """["not an object"]""",
            """[$tooMany]""",
        )
        for (body in badBodies) {
            val transport = FakeTransport { LitxdbHttpResponse(200, body = body) }
            val outcome = LitxdbSearchClient(transport).lookupCategories()
            assertTrue("body=$body outcome=$outcome", outcome is LitxdbLookupOutcome.Schema)
            assertEquals(1, transport.requests.size)
        }

        fun lookup(response: LitxdbHttpResponse): LitxdbLookupOutcome {
            val transport = FakeTransport { response }
            val outcome = LitxdbSearchClient(transport).lookupTags("a")
            assertEquals(1, transport.requests.size)
            return outcome
        }

        assertTrue(lookup(LitxdbHttpResponse(403)) is LitxdbLookupOutcome.Challenge)
        val limited = lookup(LitxdbHttpResponse(429, headers = mapOf("Retry-After" to "5"))) as LitxdbLookupOutcome.RateLimited
        assertEquals(5, limited.retryAfterSeconds)
        val unavailable = lookup(LitxdbHttpResponse(503)) as LitxdbLookupOutcome.Unavailable
        assertTrue(unavailable.retryable)
        assertTrue(lookup(LitxdbHttpResponse(400)) is LitxdbLookupOutcome.Rejected)

        val throwing = FakeTransport { throw IOException("boom") }
        val thrown = LitxdbSearchClient(throwing).lookupAuthors("a") as LitxdbLookupOutcome.Unavailable
        assertTrue(thrown.retryable)
        assertEquals(1, throwing.requests.size)
    }

    @Test
    fun queryEncodingIsDeterministic() {
        assertEquals("sci%20fi", encodeLitxdbQueryComponent("sci fi"))
        assertEquals("%C3%A9%26x", encodeLitxdbQueryComponent("é&x"))
        assertEquals("a%2Fb%3Fc%23d", encodeLitxdbQueryComponent("a/b?c#d"))
        assertEquals("A-z_0.9~", encodeLitxdbQueryComponent("A-z_0.9~"))
    }

    @Test
    fun urlAllowlistAcceptsOnlyLitxdbPathsAndEncodedLookupPrefixes() {
        assertTrue(isAllowedLitxdbUrl("https://litxdb.com/api/search"))
        assertTrue(isAllowedLitxdbUrl("https://litxdb.com/api/categories"))
        assertTrue(isAllowedLitxdbUrl("https://litxdb.com/api/tags?q=ocean"))
        assertTrue(isAllowedLitxdbUrl("https://litxdb.com/api/tags?q=sci%20fi"))
        assertTrue(isAllowedLitxdbUrl("https://litxdb.com/api/authors?q=%C3%A9%26x"))

        val rejected = listOf(
            "http://litxdb.com/api/search",
            "https://evil.example/api/search",
            "https://litxdb.com.evil.example/api/search",
            "https://litxdb.com@evil.example/api/search",
            "https://user@litxdb.com/api/search",
            "https://litxdb.com:443/api/search",
            "https://litxdb.com/api/other",
            "https://litxdb.com/api/search?q=x",
            "https://litxdb.com/api/categories?q=x",
            "https://litxdb.com/api/tags",
            "https://litxdb.com/api/tags?q=",
            "https://litxdb.com/api/tags?q=a&x=1",
            "https://litxdb.com/api/tags?q=a#frag",
            "https://litxdb.com/api/authors?q=a+b",
            "https://litxdb.com/api/tags?q=bad%ZZ",
            "https://litxdb.com/api/tags?q=bad%2",
            "https://litxdb.com/api/tags/?q=a",
            "https://litxdb.com/api/search/",
            "https://litxdb.com//api/search",
            "",
        )
        for (url in rejected) assertFalse("url=$url", isAllowedLitxdbUrl(url))

        assertTrue(
            isAllowedLitxdbRequest(
                LitxdbHttpRequest(LitxdbHttpMethod.POST, "https://litxdb.com/api/search", "{}")
            )
        )
        assertFalse(
            isAllowedLitxdbRequest(
                LitxdbHttpRequest(LitxdbHttpMethod.POST, "https://litxdb.com/api/search", null)
            )
        )
        assertFalse(
            isAllowedLitxdbRequest(
                LitxdbHttpRequest(LitxdbHttpMethod.POST, "https://litxdb.com/api/search", "   ")
            )
        )
        assertFalse(isAllowedLitxdbRequest(LitxdbHttpRequest(LitxdbHttpMethod.GET, "https://litxdb.com/api/search")))
        assertFalse(
            isAllowedLitxdbRequest(
                LitxdbHttpRequest(LitxdbHttpMethod.POST, "https://litxdb.com/api/tags?q=a", "{}")
            )
        )
        assertFalse(
            isAllowedLitxdbRequest(
                LitxdbHttpRequest(LitxdbHttpMethod.GET, "https://litxdb.com/api/tags?q=a", "{}")
            )
        )
        assertTrue(isAllowedLitxdbRequest(LitxdbHttpRequest(LitxdbHttpMethod.GET, "https://litxdb.com/api/categories")))
        assertTrue(
            isAllowedLitxdbRequest(LitxdbHttpRequest(LitxdbHttpMethod.GET, "https://litxdb.com/api/tags?q=ocean"))
        )

        val transport = LitxdbOkHttpTransport()
        val badHost = transport.execute(LitxdbHttpRequest(LitxdbHttpMethod.GET, "https://evil.example/api/search"))
        assertEquals(0, badHost.status)
        assertNotNull(badHost.error)
        val badPath = transport.execute(LitxdbHttpRequest(LitxdbHttpMethod.GET, "https://litxdb.com/api/other"))
        assertEquals(0, badPath.status)
        assertNotNull(badPath.error)
    }

    @Test
    fun cancelActiveIsDelegatedToTransport() {
        val transport = FakeTransport()
        val client = LitxdbSearchClient(transport)
        client.cancelActive()
        assertEquals(1, transport.cancelCalls)
    }
}
