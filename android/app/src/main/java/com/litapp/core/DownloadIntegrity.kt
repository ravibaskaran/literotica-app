package com.litapp.core

/**
 * One story page response as observed for download/progressive collection.
 * [returnedPosition] is the authoritative page-position field from the
 * response when one exists; null means the response carried no position.
 */
internal data class PageIdentity(
    val requestedPage: Int,
    val returnedPosition: Int?,
    val pagesCount: Int?,
    val slug: String?,
    val paragraphs: List<String>,
)

internal enum class PageIntegrityProblem {
    MissingPageCount,
    OutOfRangePageCount,
    PageCountMismatch,
    IdentityMismatch,
    WrongPosition,
    WrongOrder,
    RepeatedResponse,
    MissingCoverage,
    EmptyParagraphs,
    UnsupportedCase,
}

internal sealed interface SequenceIntegrity {
    /**
     * Integrity established. [positionVerified] is true only when authoritative
     * returned positions were present and matched every requested page.
     * [unsupported] records documented cases, such as a multi-page response
     * without authoritative positions, that were accepted via request order,
     * consistent slug/count and non-empty pages.
     */
    data class Complete(
        val pages: List<PageIdentity>,
        val positionVerified: Boolean,
        val unsupported: List<PageIntegrityProblem> = emptyList(),
    ) : SequenceIntegrity

    /** Integrity failed; the caller must not mark the download complete. */
    data class Incomplete(
        val reason: PageIntegrityProblem,
    ) : SequenceIntegrity

    /**
     * Integrity could not be established (for example, identical page bodies
     * with no authoritative position metadata). The caller must not mark the
     * download complete, and should preserve any last good copy.
     */
    data class Unverifiable(
        val reason: PageIntegrityProblem,
    ) : SequenceIntegrity
}

internal fun PageIntegrityProblem.message(requestedPage: Int? = null): String = when (this) {
    PageIntegrityProblem.MissingPageCount -> "Story page count is missing or unsupported."
    PageIntegrityProblem.OutOfRangePageCount -> "Story page count is missing or unsupported."
    PageIntegrityProblem.PageCountMismatch -> "Story page count changed between pages."
    PageIntegrityProblem.IdentityMismatch -> "Story metadata did not match the requested story."
    PageIntegrityProblem.WrongPosition -> "Story page position did not match the requested page."
    PageIntegrityProblem.WrongOrder -> "Story pages are out of order."
    PageIntegrityProblem.RepeatedResponse -> "Story page response was repeated."
    PageIntegrityProblem.MissingCoverage -> "Story pages are missing or incomplete."
    PageIntegrityProblem.EmptyParagraphs ->
        if (requestedPage != null) "Story page $requestedPage is empty." else "Story page is empty."
    PageIntegrityProblem.UnsupportedCase -> "Story page position could not be verified."
}

internal fun pageResponseFingerprint(paragraphs: List<String>): String =
    paragraphs.joinToString("\u001e")

/** True when a returned page count is missing or does not match the expected count. */
internal fun pageCountMismatch(expectedPagesCount: Int?, returnedPagesCount: Int?): Boolean =
    expectedPagesCount == null ||
        returnedPagesCount == null ||
        expectedPagesCount != returnedPagesCount

/**
 * Remaining pages that still need coverage, or -1 when the totals are invalid.
 */
/**
 * A multi-page download needs a returned position on the first page to proceed;
 * without one the acquisition is unsupported and should stop before fetching more pages.
 */
internal fun shouldAbortMultiPageDownload(totalPages: Int, firstReturnedPosition: Int?): Boolean =
    totalPages > 1 && firstReturnedPosition == null

internal fun pageCoverage(pagesTotal: Int, pagesDone: Int): Int {
    if (pagesTotal !in 1..LiteroticaApiClient.MAX_STORY_PAGES) return -1
    return pagesTotal - pagesDone.coerceIn(0, pagesTotal)
}

internal fun isPageCoverageComplete(pagesTotal: Int, pagesDone: Int): Boolean =
    pagesTotal in 1..LiteroticaApiClient.MAX_STORY_PAGES && pagesDone >= pagesTotal

/**
 * Validates one page response without org.json. Returns null when acceptable,
 * otherwise a user-safe reason. A null [returnedPosition] is accepted when the
 * rest of the identity holds, because the documented response has no verified
 * position field; sequence validation records that as unverified.
 */
internal fun validatePageIdentity(
    requestedSlug: String,
    requestedPage: Int,
    expectedPagesCount: Int?,
    returnedSlug: String?,
    returnedPagesCount: Int?,
    returnedPosition: Int?,
    paragraphs: List<String>,
): String? =
    pageIdentityProblem(
        requestedSlug = requestedSlug,
        requestedPage = requestedPage,
        expectedPagesCount = expectedPagesCount,
        returnedSlug = returnedSlug,
        returnedPagesCount = returnedPagesCount,
        returnedPosition = returnedPosition,
        paragraphs = paragraphs,
    )?.message(requestedPage)

internal fun pageIdentityProblem(
    requestedSlug: String,
    requestedPage: Int,
    expectedPagesCount: Int?,
    returnedSlug: String?,
    returnedPagesCount: Int?,
    returnedPosition: Int?,
    paragraphs: List<String>,
): PageIntegrityProblem? {
    val cleanRequested = LiteroticaApiClient.normalizeStorySlug(requestedSlug)
    if (cleanRequested.isEmpty()) return PageIntegrityProblem.IdentityMismatch
    if (requestedPage !in 1..LiteroticaApiClient.MAX_STORY_PAGES) {
        return PageIntegrityProblem.WrongPosition
    }
    if (expectedPagesCount == null || returnedPagesCount == null) {
        return PageIntegrityProblem.MissingPageCount
    }
    if (expectedPagesCount !in 1..LiteroticaApiClient.MAX_STORY_PAGES ||
        returnedPagesCount !in 1..LiteroticaApiClient.MAX_STORY_PAGES
    ) {
        return PageIntegrityProblem.OutOfRangePageCount
    }
    if (expectedPagesCount != returnedPagesCount) return PageIntegrityProblem.PageCountMismatch
    if (requestedPage > returnedPagesCount) return PageIntegrityProblem.WrongPosition
    val cleanReturned = returnedSlug?.let { LiteroticaApiClient.normalizeStorySlug(it) }.orEmpty()
    if (cleanReturned.isEmpty() || cleanReturned != cleanRequested) {
        return PageIntegrityProblem.IdentityMismatch
    }
    if (returnedPosition != null) {
        if (returnedPosition !in 1..LiteroticaApiClient.MAX_STORY_PAGES) {
            return PageIntegrityProblem.WrongPosition
        }
        if (returnedPosition > returnedPagesCount) return PageIntegrityProblem.WrongPosition
        if (returnedPosition != requestedPage) return PageIntegrityProblem.WrongPosition
    }
    if (paragraphs.isEmpty() || paragraphs.any { it.isBlank() }) {
        return PageIntegrityProblem.EmptyParagraphs
    }
    return null
}

/**
 * Validates a collected page sequence in requested order.
 *
 * Checks: identity, bounded consistent page count, requested page coverage,
 * no repeated request index, no out-of-order pages, per-page identity and
 * position, and non-empty paragraphs. When authoritative positions are
 * present they must match each requested page and must not repeat. When every
 * position is absent (documented unsupported response shape), request order
 * plus consistent count/slug and distinct non-empty page bodies establish
 * [SequenceIntegrity.Complete] with positionVerified=false. If absent-position
 * multi-page bodies repeat whole-page content, integrity cannot be established
 * and the result is [SequenceIntegrity.Unverifiable], never [Incomplete] based
 * solely on equal paragraphs. Equal paragraph content is never invalid.
 */
internal fun validatePageSequence(
    pages: List<PageIdentity>,
    requestedSlug: String,
): SequenceIntegrity {
    val cleanRequested = LiteroticaApiClient.normalizeStorySlug(requestedSlug)
    if (cleanRequested.isEmpty()) {
        return SequenceIntegrity.Incomplete(PageIntegrityProblem.IdentityMismatch)
    }
    if (pages.isEmpty()) {
        return SequenceIntegrity.Incomplete(PageIntegrityProblem.MissingCoverage)
    }
    if (pages.size > LiteroticaApiClient.MAX_STORY_PAGES) {
        return SequenceIntegrity.Incomplete(PageIntegrityProblem.OutOfRangePageCount)
    }
    pages.forEach { page ->
        val cleanSlug = page.slug?.let { LiteroticaApiClient.normalizeStorySlug(it) }.orEmpty()
        if (cleanSlug.isEmpty() || cleanSlug != cleanRequested) {
            return SequenceIntegrity.Incomplete(PageIntegrityProblem.IdentityMismatch)
        }
        if (page.requestedPage !in 1..LiteroticaApiClient.MAX_STORY_PAGES) {
            return SequenceIntegrity.Incomplete(PageIntegrityProblem.WrongPosition)
        }
    }
    val requestedPages = pages.map { it.requestedPage }
    if (requestedPages.distinct().size != requestedPages.size) {
        return SequenceIntegrity.Incomplete(PageIntegrityProblem.RepeatedResponse)
    }
    if (requestedPages.withIndex().any { (index, page) -> page != index + 1 }) {
        val isPermutationOfRange = requestedPages.sorted() == (1..pages.size).toList()
        return SequenceIntegrity.Incomplete(
            if (isPermutationOfRange) PageIntegrityProblem.WrongOrder
            else PageIntegrityProblem.MissingCoverage,
        )
    }

    val firstCount = pages.first().pagesCount
        ?: return SequenceIntegrity.Incomplete(PageIntegrityProblem.MissingPageCount)
    if (firstCount !in 1..LiteroticaApiClient.MAX_STORY_PAGES) {
        return SequenceIntegrity.Incomplete(PageIntegrityProblem.OutOfRangePageCount)
    }
    pages.forEach { page ->
        val count = page.pagesCount
            ?: return SequenceIntegrity.Incomplete(PageIntegrityProblem.MissingPageCount)
        if (count !in 1..LiteroticaApiClient.MAX_STORY_PAGES) {
            return SequenceIntegrity.Incomplete(PageIntegrityProblem.OutOfRangePageCount)
        }
        if (count != firstCount) {
            return SequenceIntegrity.Incomplete(PageIntegrityProblem.PageCountMismatch)
        }
        if (page.requestedPage > firstCount) {
            return SequenceIntegrity.Incomplete(PageIntegrityProblem.WrongPosition)
        }
        if (page.paragraphs.isEmpty() || page.paragraphs.any { it.isBlank() }) {
            return SequenceIntegrity.Incomplete(PageIntegrityProblem.EmptyParagraphs)
        }
        val position = page.returnedPosition
        if (position != null &&
            (position !in 1..LiteroticaApiClient.MAX_STORY_PAGES || position > firstCount)
        ) {
            return SequenceIntegrity.Incomplete(PageIntegrityProblem.WrongPosition)
        }
    }
    if (pages.size != firstCount) {
        return SequenceIntegrity.Incomplete(PageIntegrityProblem.MissingCoverage)
    }

    val returnedPositions = pages.mapNotNull { it.returnedPosition }
    if (returnedPositions.isNotEmpty()) {
        if (returnedPositions.distinct().size != returnedPositions.size) {
            return SequenceIntegrity.Incomplete(PageIntegrityProblem.RepeatedResponse)
        }
        pages.forEach { page ->
            val position = page.returnedPosition
            if (position != null && position != page.requestedPage) {
                return SequenceIntegrity.Incomplete(PageIntegrityProblem.WrongPosition)
            }
        }
        if (returnedPositions.size != pages.size) {
            // Authoritative position metadata is only partly present; do not claim verified.
            return SequenceIntegrity.Unverifiable(PageIntegrityProblem.UnsupportedCase)
        }
        return SequenceIntegrity.Complete(pages = pages, positionVerified = true)
    }

    // No authoritative position metadata anywhere in the response sequence.
    if (pages.size <= 1) {
        return SequenceIntegrity.Complete(pages = pages, positionVerified = false)
    }
    val fingerprints = pages.map { pageResponseFingerprint(it.paragraphs) }
    if (fingerprints.distinct().size != fingerprints.size) {
        // Could be a repeated response or genuinely identical pages; content alone
        // cannot establish identity, so preserve the copy without marking complete.
        return SequenceIntegrity.Unverifiable(PageIntegrityProblem.RepeatedResponse)
    }
    return SequenceIntegrity.Complete(
        pages = pages,
        positionVerified = false,
        unsupported = listOf(PageIntegrityProblem.UnsupportedCase),
    )
}

/**
 * Incremental validation seam for a queued story download. Each page response is
 * accepted only when it matches the requested slug, expected page count, next
 * requested page, returned position, and non-empty paragraphs, then [finish]
 * delegates final coverage and sequence verification to [validatePageSequence].
 *
 * Authorization checks (for example `allowDownload`) are caller-level and are not
 * evaluated here. [finish] is terminal: [accept] after it returns
 * [PageIntegrityProblem.WrongOrder].
 */
internal class StoryDownloadSequence(requestedSlug: String) {
    private val requestedSlug = LiteroticaApiClient.normalizeStorySlug(requestedSlug)
    private val accepted = mutableListOf<PageIdentity>()
    private var expectedTotal: Int? = null
    private var finished = false

    val totalPages: Int? get() = expectedTotal

    val pages: List<PageIdentity> get() = accepted.toList()

    /**
     * True only when every page in `1..totalPages` was accepted and the sequence
     * verifies as [SequenceIntegrity.Complete]. Multi-page sequences without an
     * authoritative returned position fail closed (UnsupportedCase) rather than
     * trusting request order; a single page needs no position to be unambiguous.
     */
    fun isComplete(): Boolean = evaluate() is SequenceIntegrity.Complete

    fun accept(page: PageIdentity): PageIntegrityProblem? {
        if (finished) return PageIntegrityProblem.WrongOrder
        if (accepted.any { it.requestedPage == page.requestedPage }) {
            return PageIntegrityProblem.RepeatedResponse
        }
        val problem = pageIdentityProblem(
            requestedSlug = requestedSlug,
            requestedPage = page.requestedPage,
            expectedPagesCount = expectedTotal ?: page.pagesCount,
            returnedSlug = page.slug,
            returnedPagesCount = page.pagesCount,
            returnedPosition = page.returnedPosition,
            paragraphs = page.paragraphs,
        )
        if (problem != null) return problem
        val expectedNext = accepted.size + 1
        if (page.requestedPage != expectedNext) return PageIntegrityProblem.WrongOrder
        if (expectedTotal == null) {
            expectedTotal = page.pagesCount ?: return PageIntegrityProblem.MissingPageCount
        }
        accepted.add(page)
        return null
    }

    fun finish(): SequenceIntegrity {
        finished = true
        return evaluate()
    }

    /** Null only for an accepted [SequenceIntegrity.Complete]; otherwise a user-safe message. */
    fun finishError(): String? = when (val result = finish()) {
        is SequenceIntegrity.Complete -> null
        is SequenceIntegrity.Incomplete -> result.reason.message()
        is SequenceIntegrity.Unverifiable -> result.reason.message()
    }

    private fun evaluate(): SequenceIntegrity {
        val total = expectedTotal ?: return validatePageSequence(accepted, requestedSlug)
        if (!isPageCoverageComplete(total, accepted.size) ||
            accepted.withIndex().any { (index, page) -> page.requestedPage != index + 1 }
        ) {
            return SequenceIntegrity.Incomplete(PageIntegrityProblem.MissingCoverage)
        }
        val result = validatePageSequence(accepted, requestedSlug)
        if (total > 1 && result is SequenceIntegrity.Complete && !result.positionVerified) {
            return SequenceIntegrity.Unverifiable(PageIntegrityProblem.UnsupportedCase)
        }
        return result
    }
}
