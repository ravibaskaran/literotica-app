package com.litapp.core

import com.litapp.data.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressiveReadingTest {

    private fun block(ordinal: Long, text: String, chapter: Long = 0L) =
        Block(ordinal = ordinal, chapterIndex = chapter, text = text)

    @Test
    fun pageSessionIsBoundedByWorkRevisionAndPage() {
        val session = partialPageSession("lit:story", 42L, 1, 9)
        assertEquals("lit:story", session?.workId)
        assertEquals(42L, session?.revisionId)
        assertEquals(1, session?.page)
        assertEquals(9, session?.pagesTotal)
        assertNull(partialPageSession("", 42L, 1, 9))
        assertNull(partialPageSession("lit:story", 0L, 1, 9))
        assertNull(partialPageSession("lit:story", 42L, 0, 9))
        assertNull(partialPageSession("lit:story", 42L, 10, 9))
        assertNull(partialPageSession("lit:story", 42L, 1, 0))
        assertNull(partialPageSession("lit:story", 42L, 1, 201))
    }

    @Test
    fun nextPageAndPartialFlagsFollowLoadedCount() {
        assertEquals(2, nextPageToFetch(1, 3))
        assertEquals(3, nextPageToFetch(2, 3))
        assertNull(nextPageToFetch(3, 3))
        assertNull(nextPageToFetch(4, 3))
        assertNull(nextPageToFetch(-1, 3))
        assertNull(nextPageToFetch(0, 0))
        assertNull(nextPageToFetch(0, 201))

        assertTrue(isPartialPageRevision(true, 1, 3))
        assertTrue(isPartialPageRevision(true, 0, 1))
        assertFalse(isPartialPageRevision(true, 3, 3))
        assertFalse(isPartialPageRevision(false, 1, 3))
        assertFalse(isPartialPageRevision(true, 0, 0))
    }

    @Test
    fun canAppendStoryPageAcceptsValidPageAndRejectsBadStates() {
        val valid = canAppendStoryPage(
            revisionId = 7L,
            currentRevisionId = 7L,
            isPartial = true,
            isDownloaded = false,
            expectedPage = 2,
            pagesTotal = 3,
            responsePage = 2,
            responsePagesCount = 3,
            responseParagraphs = listOf("Second page."),
        )
        assertNull(valid)

        val rejects = listOf(
            canAppendStoryPage(7, 8, true, false, 2, 3, 2, 3, listOf("Text.")),
            canAppendStoryPage(7, 7, false, false, 2, 3, 2, 3, listOf("Text.")),
            canAppendStoryPage(7, 7, true, true, 2, 3, 2, 3, listOf("Text.")),
            canAppendStoryPage(7, 7, true, false, 4, 3, 4, 3, listOf("Text.")),
            canAppendStoryPage(7, 7, true, false, 2, 3, 3, 3, listOf("Text.")),
            canAppendStoryPage(7, 7, true, false, 2, 3, 2, 4, listOf("Text.")),
            canAppendStoryPage(7, 7, true, false, 2, 3, 2, 3, emptyList()),
            canAppendStoryPage(7, 7, true, false, 2, 3, 2, 3, listOf("ok", "   ")),
            canAppendStoryPage(
                7, 7, true, false, 2, 3, 2, 3, listOf("Text."),
                responseReturnedPosition = 3,
            ),
            canAppendStoryPage(0, 0, true, false, 2, 3, 2, 3, listOf("Text.")),
            canAppendStoryPage(7, 7, true, false, 1, 0, 1, 0, listOf("Text.")),
            canAppendStoryPage(7, 7, true, false, 1, 201, 1, 201, listOf("Text.")),
        )
        rejects.forEach { reason -> assertNotNull("expected a rejection", reason) }
    }

    @Test
    fun canAppendStoryPageAcceptsMatchingOrAbsentReturnedPositionForOrdinaryReading() {
        assertNull(
            canAppendStoryPage(
                7, 7, true, false, 2, 3, 2, 3, listOf("Text."),
                responseReturnedPosition = 2,
            ),
        )
        assertNull(
            canAppendStoryPage(
                7, 7, true, false, 2, 3, 2, 3, listOf("Text."),
                responseReturnedPosition = null,
            ),
        )
        assertEquals(
            "Story page position did not match the requested page.",
            canAppendStoryPage(
                7, 7, true, false, 2, 3, 2, 3, listOf("Text."),
                responseReturnedPosition = 1,
            ),
        )
    }

    @Test
    fun mergeAppendedBlocksKeepsExistingOrderAndDropsDuplicates() {
        val existing = listOf(block(0, "First"), block(1, "Second"))
        val appended = listOf(
            block(2, "Third", 1),
            block(1, "Replacement ignored"),
        )
        val merged = mergeAppendedBlocks(existing, appended)
        assertEquals(listOf(0L, 1L, 2L), merged.map { it.ordinal })
        assertEquals("Second", merged[1].text)
        assertEquals("Third", merged[2].text)
        assertEquals(existing, mergeAppendedBlocks(existing, emptyList()))
    }

    @Test
    fun resolveReaderStartKeepsExistingMessagesAndAddsExplicitStaleFallbacks() {
        val exact = resolveReaderStart(
            startOrdinal = null,
            startOffset = 0,
            storedAnchorOrdinal = 4,
            storedAnchorRevisionId = 7,
            locatedResolution = "exact",
            locatedOrdinal = 4,
            locatedOffset = 11,
            currentRevisionId = 7,
            blockCount = 20,
            isPartial = true,
        )
        assertEquals(4L, exact.ordinal)
        assertEquals(11L, exact.offset)
        assertEquals("Resumed at your saved position.", exact.message)

        val clampedOlderRevision = resolveReaderStart(
            startOrdinal = null,
            startOffset = 0,
            storedAnchorOrdinal = 30,
            storedAnchorRevisionId = 3,
            locatedResolution = "clamped",
            locatedOrdinal = 19,
            locatedOffset = 50,
            currentRevisionId = 7,
            blockCount = 20,
            isPartial = true,
        )
        assertEquals(19L, clampedOlderRevision.ordinal)
        assertTrue(clampedOlderRevision.message!!.contains("last loaded paragraph"))

        val clampedOldCopyComplete = resolveReaderStart(
            startOrdinal = null,
            startOffset = 0,
            storedAnchorOrdinal = 30,
            storedAnchorRevisionId = 3,
            locatedResolution = "clamped",
            locatedOrdinal = 5,
            locatedOffset = 12,
            currentRevisionId = 7,
            blockCount = 20,
            isPartial = false,
        )
        assertEquals(5L, clampedOldCopyComplete.ordinal)
        assertTrue(clampedOldCopyComplete.message!!.contains("earlier copy"))

        val notFound = resolveReaderStart(
            startOrdinal = null,
            startOffset = 0,
            storedAnchorOrdinal = 99,
            storedAnchorRevisionId = 3,
            locatedResolution = "not_found",
            locatedOrdinal = 0,
            locatedOffset = 0,
            currentRevisionId = 7,
            blockCount = 20,
            isPartial = true,
        )
        assertEquals(0L, notFound.ordinal)
        assertTrue(notFound.message!!.contains("no longer in this copy"))

        val explicitPastLoaded = resolveReaderStart(
            startOrdinal = 900,
            startOffset = 4,
            storedAnchorOrdinal = null,
            storedAnchorRevisionId = null,
            locatedResolution = null,
            locatedOrdinal = null,
            locatedOffset = null,
            currentRevisionId = 7,
            blockCount = 20,
            isPartial = true,
        )
        assertEquals(0L, explicitPastLoaded.ordinal)
        assertTrue(explicitPastLoaded.message!!.contains("page that isn't loaded yet"))

        val validStart = resolveReaderStart(
            startOrdinal = 3,
            startOffset = 2,
            storedAnchorOrdinal = null,
            storedAnchorRevisionId = null,
            locatedResolution = null,
            locatedOrdinal = null,
            locatedOffset = null,
            currentRevisionId = 7,
            blockCount = 20,
            isPartial = true,
        )
        assertEquals(3L, validStart.ordinal)
        assertEquals(2L, validStart.offset)
        assertNull(validStart.message)

        val none = resolveReaderStart(
            startOrdinal = null,
            startOffset = 0,
            storedAnchorOrdinal = null,
            storedAnchorRevisionId = null,
            locatedResolution = null,
            locatedOrdinal = null,
            locatedOffset = null,
            currentRevisionId = 7,
            blockCount = 20,
            isPartial = false,
        )
        assertNull(none.ordinal)
        assertNull(none.message)
    }

    @Test
    fun pageNumberForOrdinalMapsChaptersToPages() {
        val chapters = listOf(
            com.litapp.data.Chapter(index = 0, title = "Page 1", firstOrdinal = 0, blockCount = 4),
            com.litapp.data.Chapter(index = 1, title = "Page 2", firstOrdinal = 4, blockCount = 5),
        )
        assertEquals(1, pageNumberForOrdinal(chapters, 0))
        assertEquals(1, pageNumberForOrdinal(chapters, 3))
        assertEquals(2, pageNumberForOrdinal(chapters, 4))
        assertEquals(2, pageNumberForOrdinal(chapters, 8))
        assertEquals(1, pageNumberForOrdinal(emptyList(), 0))
    }

    @Test
    fun readerFetchFooterTextNamesLoadingMissingAndOfflinePages() {
        assertNull(readerFetchFooterText(null))
        assertNull(
            readerFetchFooterText(
                ReaderFetchStatus("lit:story", 1, pagesLoaded = 2, pagesTotal = 5),
            ),
        )
        val loading = readerFetchFooterText(
            ReaderFetchStatus(
                "lit:story",
                1,
                pagesLoaded = 2,
                pagesTotal = 5,
                loading = true,
                loadingPage = 3,
            ),
        )
        assertEquals("Loading page 3 of 5…", loading)
        val jumpLoading = readerFetchFooterText(
            ReaderFetchStatus(
                "lit:story",
                1,
                pagesLoaded = 2,
                pagesTotal = 5,
                loading = true,
                loadingPage = 3,
                targetPage = 4,
            ),
        )
        assertTrue(jumpLoading!!.contains("Loading page 4 of 5"))
        assertTrue(jumpLoading.contains("2 loaded"))

        val failed = readerFetchFooterText(
            ReaderFetchStatus(
                "lit:story",
                1,
                pagesLoaded = 2,
                pagesTotal = 5,
                failedPage = 3,
                error = "Story page count changed between pages.",
            ),
        )
        assertEquals(
            "Couldn't load page 3 of 5. Story page count changed between pages.",
            failed,
        )
        val offline = readerFetchFooterText(
            ReaderFetchStatus(
                "lit:story",
                1,
                pagesLoaded = 2,
                pagesTotal = 5,
                failedPage = 3,
                offline = true,
                error = "No connection.",
            ),
        )
        assertTrue(offline!!.startsWith("Offline. Loaded pages are still available."))
        assertTrue(offline.contains("page 3 of 5"))
    }

    @Test
    fun shouldMarkReachedEndRequiresCompleteRevisionAndFinalBlock() {
        assertTrue(shouldMarkReachedEnd(false, 0, 0, 5, 4L))
        assertTrue(shouldMarkReachedEnd(true, 2, 2, 5, 4L))
        assertFalse(shouldMarkReachedEnd(true, 1, 3, 2, 1L))
        assertFalse(shouldMarkReachedEnd(true, 0, 1, 1, 0L))
        assertFalse(shouldMarkReachedEnd(false, 0, 0, 5, 3L))
        assertFalse(shouldMarkReachedEnd(false, 0, 0, 5, null))
        assertFalse(shouldMarkReachedEnd(false, 0, 0, 0, 0L))
    }

    @Test
    fun partialIncompleteHelpersAndStaleResponseChecks() {
        assertTrue(isPartialIncomplete(true, 1, 3))
        assertFalse(isPartialIncomplete(true, 3, 3))
        assertFalse(isPartialIncomplete(false, 1, 3))
        assertTrue(
            isPartialIncomplete(
                com.litapp.data.ReaderManifest(
                    workId = "lit:story",
                    revisionId = 1,
                    blockCount = 2,
                    chapters = emptyList(),
                    partial = true,
                    pagesTotal = 3,
                    pagesDone = 1,
                ),
            ),
        )
        assertTrue(
            isPartialIncomplete(
                com.litapp.data.Work(
                    id = "lit:story",
                    coverKey = "lit:story",
                    title = "Story",
                    author = "A",
                    category = "FICTION",
                    contentType = "story",
                    wordCount = 10,
                    blockCount = 2,
                    chapterCount = 1,
                    revisionId = 1,
                    partial = true,
                    pagesTotal = 3,
                    pagesDone = 1,
                ),
            ),
        )
        assertFalse(isStaleReaderPageResponse(3, 3, "lit:a", "lit:a", 9, 9))
        assertTrue(isStaleReaderPageResponse(2, 3, "lit:a", "lit:a", 9, 9))
        assertTrue(isStaleReaderPageResponse(3, 3, "lit:a", "lit:b", 9, 9))
        assertTrue(isStaleReaderPageResponse(3, 3, "lit:a", "lit:a", 8, 9))
        assertTrue(isStaleReaderPageResponse(3, 3, "lit:a", null, 9, null))
    }

    @Test
    fun partialLabelsUseLoadedAndTotalWordingWithoutWholeWorkClaims() {
        assertEquals(
            "Page 2 of 9 · 3 loaded",
            partialFooterLeft(currentPage = 2, pagesLoaded = 3, pagesTotal = 9),
        )
        assertEquals(
            "Page 2 of 9 · 3 loaded",
            quickSheetPageLabel(currentPage = 2, totalPages = 9, pagesLoaded = 3, partial = true),
        )
        assertEquals(
            "Page 2 of 9",
            quickSheetPageLabel(currentPage = 2, totalPages = 9, pagesLoaded = 9, partial = false),
        )
        val coverage = findCoverageLabel(partial = true, pagesLoaded = 3, pagesTotal = 9)
        assertTrue(coverage!!.startsWith("Searching loaded pages only (3 of 9 loaded)."))
        assertNull(findCoverageLabel(partial = false, pagesLoaded = 9, pagesTotal = 9))
        assertNull(findCoverageLabel(partial = true, pagesLoaded = 9, pagesTotal = 9))
    }
}
