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
        )
        rejects.forEach { reason -> assertNotNull("expected a rejection", reason) }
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
}
