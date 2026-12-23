package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryPagePositionResolverTest {

    private fun resolve(
        meta: Map<String, StoryMetaValue>,
        requestedPage: Int = 2,
        pagesCount: Int = 3,
    ): StoryPagePositionResult = resolveStoryPagePosition(meta, requestedPage, pagesCount)

    @Test
    fun bothAliasesEqualResolvesPosition() {
        val result = resolve(
            mapOf(
                "current_page" to StoryMetaValue.Integer(2L),
                "content_page" to StoryMetaValue.Integer(2L),
            ),
        )
        assertEquals(StoryPagePositionResult.Resolved(2), result)
        assertEquals(StoryPagePositionCategory.Resolved, result.category)
    }

    @Test
    fun singleAliasResolvesPosition() {
        assertEquals(
            StoryPagePositionResult.Resolved(2),
            resolve(mapOf("current_page" to StoryMetaValue.Integer(2L))),
        )
        assertEquals(
            StoryPagePositionResult.Resolved(2),
            resolve(mapOf("content_page" to StoryMetaValue.Text(" 2 "))),
        )
    }

    @Test
    fun acceptsIntegerAndIntegerStringTypes() {
        assertEquals(
            StoryPagePositionResult.Resolved(2),
            resolve(
                mapOf(
                    "current_page" to StoryMetaValue.Integer(2L),
                    "content_page" to StoryMetaValue.Text("+2"),
                ),
            ),
        )
    }

    @Test
    fun missingWhenNoAuthoritativeAliasPresent() {
        val result = resolve(emptyMap())
        assertEquals(StoryPagePositionResult.Missing, result)
        assertEquals(StoryPagePositionCategory.Missing, result.category)
    }

    @Test
    fun nullAliasIsTreatedAsAbsent() {
        assertEquals(
            StoryPagePositionResult.Resolved(2),
            resolve(
                mapOf(
                    "current_page" to StoryMetaValue.Null,
                    "content_page" to StoryMetaValue.Integer(2L),
                ),
            ),
        )
        assertEquals(
            StoryPagePositionResult.Missing,
            resolve(
                mapOf(
                    "current_page" to StoryMetaValue.Null,
                    "content_page" to StoryMetaValue.Null,
                ),
            ),
        )
    }

    @Test
    fun malformedValueIsRejectedWithoutFallback() {
        assertEquals(
            StoryPagePositionResult.Malformed,
            resolve(mapOf("current_page" to StoryMetaValue.Text("abc"))),
        )
        assertEquals(
            StoryPagePositionResult.Malformed,
            resolve(
                mapOf(
                    "current_page" to StoryMetaValue.Flag(true),
                    "content_page" to StoryMetaValue.Null,
                ),
            ),
        )
        assertEquals(
            StoryPagePositionResult.Malformed,
            resolve(mapOf("current_page" to StoryMetaValue.Other)),
        )
    }

    @Test
    fun conflictingGoodAndBadAliasIsRejected() {
        assertEquals(
            StoryPagePositionResult.Conflicting,
            resolve(
                mapOf(
                    "current_page" to StoryMetaValue.Integer(2L),
                    "content_page" to StoryMetaValue.Text("abc"),
                ),
            ),
        )
        assertEquals(
            StoryPagePositionResult.Conflicting,
            resolve(
                mapOf(
                    "current_page" to StoryMetaValue.Integer(2L),
                    "content_page" to StoryMetaValue.Integer(0L),
                ),
            ),
        )
    }

    @Test
    fun conflictingBadAndBadAliasesAreRejected() {
        assertEquals(
            StoryPagePositionResult.Conflicting,
            resolve(
                mapOf(
                    "current_page" to StoryMetaValue.Text("abc"),
                    "content_page" to StoryMetaValue.Decimal(2.5),
                ),
            ),
        )
        assertEquals(
            StoryPagePositionResult.Conflicting,
            resolve(
                mapOf(
                    "current_page" to StoryMetaValue.Integer(0L),
                    "content_page" to StoryMetaValue.Text("abc"),
                ),
            ),
        )
    }

    @Test
    fun outOfRangeAbovePagesCountIsRejected() {
        val result = resolve(
            mapOf("current_page" to StoryMetaValue.Integer(3L)),
            requestedPage = 1,
            pagesCount = 2,
        )
        assertEquals(StoryPagePositionResult.OutOfRange, result)
        assertEquals(StoryPagePositionCategory.OutOfRange, result.category)
    }

    @Test
    fun zeroAndNegativePositionsAreOutOfRange() {
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(
                mapOf("current_page" to StoryMetaValue.Integer(0L)),
                requestedPage = 1,
            ),
        )
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(
                mapOf("content_page" to StoryMetaValue.Text("-1")),
                requestedPage = 1,
            ),
        )
    }

    @Test
    fun wrongForRequestWhenPositionValidButDiffers() {
        val result = resolve(
            mapOf("current_page" to StoryMetaValue.Integer(3L)),
            requestedPage = 2,
            pagesCount = 3,
        )
        assertEquals(StoryPagePositionResult.WrongForRequest, result)
        assertEquals(StoryPagePositionCategory.WrongForRequest, result.category)
    }

    @Test
    fun requestedPageGreaterThanPagesCountIsRejected() {
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(
                mapOf("current_page" to StoryMetaValue.Integer(3L)),
                requestedPage = 3,
                pagesCount = 2,
            ),
        )
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(emptyMap(), requestedPage = 3, pagesCount = 2),
        )
    }

    @Test
    fun decimalAcceptsOnlyExactIntegersAndRejectsNonIntegral() {
        assertEquals(
            StoryPagePositionResult.Resolved(2),
            resolve(mapOf("current_page" to StoryMetaValue.Decimal(2.0))),
        )
        assertEquals(
            StoryPagePositionResult.Malformed,
            resolve(mapOf("current_page" to StoryMetaValue.Decimal(2.5))),
        )
        assertEquals(
            StoryPagePositionResult.Malformed,
            resolve(mapOf("current_page" to StoryMetaValue.Decimal(Double.NaN))),
        )
    }

    @Test
    fun unsupportedCandidateFieldsAreIgnored() {
        assertEquals(
            StoryPagePositionResult.Missing,
            resolve(
                mapOf(
                    "page" to StoryMetaValue.Integer(2L),
                    "page_number" to StoryMetaValue.Integer(2L),
                ),
            ),
        )
        assertEquals(
            StoryPagePositionResult.Resolved(2),
            resolve(
                mapOf(
                    "current_page" to StoryMetaValue.Integer(2L),
                    "page" to StoryMetaValue.Integer(1L),
                    "total_pages" to StoryMetaValue.Integer(999L),
                ),
            ),
        )
    }

    @Test
    fun messagesNeverEchoRawValues() {
        val raw = "SECRET_RAW_PAGE_999"
        val result = resolve(mapOf("current_page" to StoryMetaValue.Text(raw)))
        assertEquals(StoryPagePositionResult.Malformed, result)
        val message = result.message()
        assertFalse(message.contains(raw))
        assertFalse(message.contains("999"))
        assertTrue(message.length <= 64)
    }

    @Test
    fun maxBoundsAreAcceptedAndBeyondAreRejected() {
        val max = LiteroticaApiClient.MAX_STORY_PAGES
        assertEquals(
            StoryPagePositionResult.Resolved(max),
            resolve(
                mapOf("current_page" to StoryMetaValue.Integer(max.toLong())),
                requestedPage = max,
                pagesCount = max,
            ),
        )
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(
                mapOf("current_page" to StoryMetaValue.Integer((max + 1).toLong())),
                requestedPage = 1,
                pagesCount = max,
            ),
        )
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(
                mapOf("current_page" to StoryMetaValue.Text("9".repeat(10))),
                requestedPage = 1,
                pagesCount = max,
            ),
        )
        assertEquals(
            StoryPagePositionResult.Malformed,
            resolve(
                mapOf("current_page" to StoryMetaValue.Text("1".repeat(17))),
                requestedPage = 1,
                pagesCount = max,
            ),
        )
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(emptyMap(), requestedPage = 1, pagesCount = max + 1),
        )
        assertEquals(
            StoryPagePositionResult.OutOfRange,
            resolve(emptyMap(), requestedPage = 1, pagesCount = 0),
        )
    }
}
