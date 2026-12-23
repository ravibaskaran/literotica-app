package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadIntegrityTest {

    private fun page(
        requestedPage: Int,
        returnedPosition: Int? = null,
        pagesCount: Int? = 1,
        slug: String? = "story-slug",
        paragraphs: List<String> = listOf("Page $requestedPage paragraph."),
    ) = PageIdentity(
        requestedPage = requestedPage,
        returnedPosition = returnedPosition,
        pagesCount = pagesCount,
        slug = slug,
        paragraphs = paragraphs,
    )

    @Test
    fun validatePageIdentityAcceptsMatchingAuthoritativePage() {
        assertNull(
            validatePageIdentity(
                requestedSlug = " /story-slug/ ",
                requestedPage = 2,
                expectedPagesCount = 3,
                returnedSlug = "story-slug",
                returnedPagesCount = 3,
                returnedPosition = 2,
                paragraphs = listOf("A paragraph."),
            ),
        )
        assertNull(
            validatePageIdentity(
                requestedSlug = "story-slug",
                requestedPage = 1,
                expectedPagesCount = 1,
                returnedSlug = "story-slug",
                returnedPagesCount = 1,
                returnedPosition = 1,
                paragraphs = listOf("One.", "Two."),
            ),
        )
    }

    @Test
    fun validatePageIdentityRejectsMissingAndMismatchedSlug() {
        assertEquals(
            PageIntegrityProblem.IdentityMismatch,
            pageIdentityProblem(" ", 1, 2, "story-slug", 2, 1, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.IdentityMismatch,
            pageIdentityProblem("story-slug", 1, 2, "other-story", 2, 1, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.IdentityMismatch,
            pageIdentityProblem("story-slug", 1, 2, null, 2, 1, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.IdentityMismatch,
            pageIdentityProblem("story-slug", 1, 2, "Story-Slug", 2, 1, listOf("ok")),
        )
    }

    @Test
    fun validatePageIdentityRejectsMissingAndOutOfRangeCounts() {
        assertNotNull(validatePageIdentity("story-slug", 1, null, "story-slug", 1, 1, listOf("ok")))
        assertNotNull(validatePageIdentity("story-slug", 1, 1, "story-slug", null, 1, listOf("ok")))
        assertEquals(
            PageIntegrityProblem.OutOfRangePageCount,
            pageIdentityProblem("story-slug", 1, 0, "story-slug", 0, 1, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.OutOfRangePageCount,
            pageIdentityProblem("story-slug", 1, 201, "story-slug", 201, 1, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.OutOfRangePageCount,
            pageIdentityProblem("story-slug", 1, 1, "story-slug", -1, 1, listOf("ok")),
        )
    }

    @Test
    fun validatePageIdentityRejectsCountMismatch() {
        assertEquals(
            PageIntegrityProblem.PageCountMismatch,
            pageIdentityProblem("story-slug", 1, 2, "story-slug", 3, 1, listOf("ok")),
        )
        assertTrue(pageCountMismatch(2, 3))
        assertTrue(pageCountMismatch(null, 1))
        assertTrue(pageCountMismatch(1, null))
        assertFalse(pageCountMismatch(2, 2))
    }

    @Test
    fun validatePageIdentityRejectsWrongRequestedAndReturnedPositions() {
        assertEquals(
            PageIntegrityProblem.WrongPosition,
            pageIdentityProblem("story-slug", 0, 2, "story-slug", 2, 1, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.WrongPosition,
            pageIdentityProblem("story-slug", 201, 2, "story-slug", 2, 1, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.WrongPosition,
            pageIdentityProblem("story-slug", 3, 2, "story-slug", 2, 3, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.WrongPosition,
            pageIdentityProblem("story-slug", 2, 3, "story-slug", 3, 3, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.WrongPosition,
            pageIdentityProblem("story-slug", 2, 3, "story-slug", 3, 1, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.WrongPosition,
            pageIdentityProblem("story-slug", 2, 3, "story-slug", 3, 0, listOf("ok")),
        )
        assertEquals(
            PageIntegrityProblem.WrongPosition,
            pageIdentityProblem("story-slug", 2, 3, "story-slug", 3, 4, listOf("ok")),
        )
    }

    @Test
    fun validatePageIdentityAllowsAbsentPositionAsDocumentedUnsupportedCase() {
        assertNull(
            validatePageIdentity(
                requestedSlug = "story-slug",
                requestedPage = 2,
                expectedPagesCount = 3,
                returnedSlug = "story-slug",
                returnedPagesCount = 3,
                returnedPosition = null,
                paragraphs = listOf("A paragraph."),
            ),
        )
    }

    @Test
    fun validatePageIdentityRejectsEmptyAndBlankParagraphs() {
        assertEquals(
            PageIntegrityProblem.EmptyParagraphs,
            pageIdentityProblem("story-slug", 1, 2, "story-slug", 2, 1, emptyList()),
        )
        assertEquals(
            PageIntegrityProblem.EmptyParagraphs,
            pageIdentityProblem("story-slug", 2, 2, "story-slug", 2, 2, listOf("ok", "   ")),
        )
    }

    @Test
    fun sequenceCompleteForSinglePageWithAndWithoutPosition() {
        val withPosition = validatePageSequence(
            listOf(page(1, returnedPosition = 1, pagesCount = 1)),
            "story-slug",
        )
        assertTrue(withPosition is SequenceIntegrity.Complete)
        withPosition as SequenceIntegrity.Complete
        assertTrue(withPosition.positionVerified)
        assertTrue(withPosition.unsupported.isEmpty())

        val withoutPosition = validatePageSequence(
            listOf(page(1, returnedPosition = null, pagesCount = 1)),
            "story-slug",
        )
        assertTrue(withoutPosition is SequenceIntegrity.Complete)
        withoutPosition as SequenceIntegrity.Complete
        assertFalse(withoutPosition.positionVerified)
        assertTrue(withoutPosition.unsupported.isEmpty())
    }

    @Test
    fun sequenceCompleteForMultiPageWithMatchingPositions() {
        val pages = listOf(
            page(1, returnedPosition = 1, pagesCount = 3),
            page(2, returnedPosition = 2, pagesCount = 3),
            page(3, returnedPosition = 3, pagesCount = 3),
        )
        val result = validatePageSequence(pages, "story-slug")
        assertTrue(result is SequenceIntegrity.Complete)
        result as SequenceIntegrity.Complete
        assertTrue(result.positionVerified)
        assertTrue(result.unsupported.isEmpty())
    }

    @Test
    fun sequenceWithoutPositionsUsesRequestOrderAndMarksUnsupported() {
        val pages = listOf(
            page(1, returnedPosition = null, pagesCount = 2, paragraphs = listOf("One.")),
            page(2, returnedPosition = null, pagesCount = 2, paragraphs = listOf("Two.")),
        )
        val result = validatePageSequence(pages, "story-slug")
        assertTrue(result is SequenceIntegrity.Complete)
        result as SequenceIntegrity.Complete
        assertFalse(result.positionVerified)
        assertEquals(listOf(PageIntegrityProblem.UnsupportedCase), result.unsupported)
    }

    @Test
    fun sequenceAllowsEqualParagraphContentWhenPositionsAreAuthoritative() {
        val sameParagraphs = listOf("Repeated line.", "Repeated line.")
        val pages = listOf(
            page(1, returnedPosition = 1, pagesCount = 2, paragraphs = sameParagraphs),
            page(2, returnedPosition = 2, pagesCount = 2, paragraphs = sameParagraphs),
        )
        val result = validatePageSequence(pages, "story-slug")
        assertTrue(result is SequenceIntegrity.Complete)
        assertTrue((result as SequenceIntegrity.Complete).positionVerified)
        assertNull(
            validatePageIdentity(
                requestedSlug = "story-slug",
                requestedPage = 1,
                expectedPagesCount = 2,
                returnedSlug = "story-slug",
                returnedPagesCount = 2,
                returnedPosition = 1,
                paragraphs = sameParagraphs,
            ),
        )
    }

    @Test
    fun sequenceUnverifiableWhenAbsentPositionsAndWholePageContentRepeats() {
        val sameBody = listOf("Same page body.")
        val result = validatePageSequence(
            listOf(
                page(1, returnedPosition = null, pagesCount = 2, paragraphs = sameBody),
                page(2, returnedPosition = null, pagesCount = 2, paragraphs = sameBody),
            ),
            "story-slug",
        )
        assertTrue(result is SequenceIntegrity.Unverifiable)
        assertEquals(
            PageIntegrityProblem.RepeatedResponse,
            (result as SequenceIntegrity.Unverifiable).reason,
        )
    }

    @Test
    fun sequenceRejectsWrongOrder() {
        val result = validatePageSequence(
            listOf(
                page(2, pagesCount = 2),
                page(1, pagesCount = 2),
            ),
            "story-slug",
        )
        assertTrue(result is SequenceIntegrity.Incomplete)
        assertEquals(
            PageIntegrityProblem.WrongOrder,
            (result as SequenceIntegrity.Incomplete).reason,
        )
    }

    @Test
    fun sequenceRejectsRepeatedRequestIndex() {
        val result = validatePageSequence(
            listOf(
                page(1, pagesCount = 3),
                page(1, pagesCount = 3),
                page(3, pagesCount = 3),
            ),
            "story-slug",
        )
        assertTrue(result is SequenceIntegrity.Incomplete)
        assertEquals(
            PageIntegrityProblem.RepeatedResponse,
            (result as SequenceIntegrity.Incomplete).reason,
        )
    }

    @Test
    fun sequenceRejectsMissingCoverageAndEmptyCollection() {
        val gap = validatePageSequence(
            listOf(
                page(1, pagesCount = 3),
                page(3, pagesCount = 3),
            ),
            "story-slug",
        )
        assertEquals(
            PageIntegrityProblem.MissingCoverage,
            (gap as SequenceIntegrity.Incomplete).reason,
        )

        val short = validatePageSequence(
            listOf(
                page(1, pagesCount = 3),
                page(2, pagesCount = 3),
            ),
            "story-slug",
        )
        assertEquals(
            PageIntegrityProblem.MissingCoverage,
            (short as SequenceIntegrity.Incomplete).reason,
        )

        val empty = validatePageSequence(emptyList(), "story-slug")
        assertEquals(
            PageIntegrityProblem.MissingCoverage,
            (empty as SequenceIntegrity.Incomplete).reason,
        )
    }

    @Test
    fun sequenceRejectsDuplicateReturnedPosition() {
        val result = validatePageSequence(
            listOf(
                page(1, returnedPosition = 1, pagesCount = 2),
                page(2, returnedPosition = 1, pagesCount = 2),
            ),
            "story-slug",
        )
        assertTrue(result is SequenceIntegrity.Incomplete)
        assertEquals(
            PageIntegrityProblem.RepeatedResponse,
            (result as SequenceIntegrity.Incomplete).reason,
        )

        val distinctPositions = validatePageSequence(
            listOf(
                page(1, returnedPosition = 1, pagesCount = 2),
                page(2, returnedPosition = 2, pagesCount = 2),
            ),
            "story-slug",
        )
        assertTrue(distinctPositions is SequenceIntegrity.Complete)
        assertTrue((distinctPositions as SequenceIntegrity.Complete).positionVerified)
    }

    @Test
    fun sequenceRejectsWrongReturnedPositionAndUnverifiablePartialPositions() {
        val wrong = validatePageSequence(
            listOf(
                page(1, returnedPosition = 2, pagesCount = 2),
                page(2, returnedPosition = 1, pagesCount = 2),
            ),
            "story-slug",
        )
        assertEquals(
            PageIntegrityProblem.WrongPosition,
            (wrong as SequenceIntegrity.Incomplete).reason,
        )

        val partial = validatePageSequence(
            listOf(
                page(1, returnedPosition = 1, pagesCount = 2),
                page(2, returnedPosition = null, pagesCount = 2),
            ),
            "story-slug",
        )
        assertTrue(partial is SequenceIntegrity.Unverifiable)
        assertEquals(
            PageIntegrityProblem.UnsupportedCase,
            (partial as SequenceIntegrity.Unverifiable).reason,
        )
    }

    @Test
    fun sequenceRejectsIdentityCountAndParagraphProblems() {
        assertEquals(
            PageIntegrityProblem.IdentityMismatch,
            (
                validatePageSequence(
                    listOf(page(1, pagesCount = 1, slug = "other-story")),
                    "story-slug",
                ) as SequenceIntegrity.Incomplete
                ).reason,
        )
        assertEquals(
            PageIntegrityProblem.MissingPageCount,
            (
                validatePageSequence(
                    listOf(page(1, pagesCount = null)),
                    "story-slug",
                ) as SequenceIntegrity.Incomplete
                ).reason,
        )
        assertEquals(
            PageIntegrityProblem.OutOfRangePageCount,
            (
                validatePageSequence(
                    listOf(page(1, pagesCount = 201)),
                    "story-slug",
                ) as SequenceIntegrity.Incomplete
                ).reason,
        )
        assertEquals(
            PageIntegrityProblem.PageCountMismatch,
            (
                validatePageSequence(
                    listOf(page(1, pagesCount = 2), page(2, pagesCount = 3)),
                    "story-slug",
                ) as SequenceIntegrity.Incomplete
                ).reason,
        )
        assertEquals(
            PageIntegrityProblem.EmptyParagraphs,
            (
                validatePageSequence(
                    listOf(page(1, pagesCount = 1, paragraphs = listOf("ok", " "))),
                    "story-slug",
                ) as SequenceIntegrity.Incomplete
                ).reason,
        )
    }

    @Test
    fun pageCoverageAndFingerprintHelpers() {
        assertEquals(0, pageCoverage(3, 3))
        assertEquals(2, pageCoverage(3, 1))
        assertEquals(3, pageCoverage(3, -2))
        assertEquals(-1, pageCoverage(0, 0))
        assertEquals(-1, pageCoverage(201, 1))
        assertTrue(isPageCoverageComplete(3, 3))
        assertTrue(isPageCoverageComplete(3, 4))
        assertFalse(isPageCoverageComplete(3, 2))
        assertFalse(isPageCoverageComplete(0, 0))

        assertEquals(
            pageResponseFingerprint(listOf("a", "b")),
            pageResponseFingerprint(listOf("a", "b")),
        )
        assertNotNull(
            pageResponseFingerprint(listOf("a", "b")).takeIf {
                it != pageResponseFingerprint(listOf("a", "c"))
            },
        )
    }
}
