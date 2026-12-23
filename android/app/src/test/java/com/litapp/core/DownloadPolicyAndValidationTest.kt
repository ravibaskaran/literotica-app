package com.litapp.core

import com.litapp.data.DownloadJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPolicyAndValidationTest {

    private fun page(
        number: Int,
        count: Int,
        slug: String = "story-slug",
        paragraphs: List<String> = listOf("A paragraph."),
    ) = CollectedStoryPage(number, count, slug, paragraphs)

    @Test
    fun validateStoryPageCountAcceptsOnlySupportedBoundedCounts() {
        assertTrue(LiteroticaApiClient.validateStoryPageCount(1))
        assertTrue(LiteroticaApiClient.validateStoryPageCount(200))
        assertFalse(LiteroticaApiClient.validateStoryPageCount(null))
        assertFalse(LiteroticaApiClient.validateStoryPageCount(0))
        assertFalse(LiteroticaApiClient.validateStoryPageCount(-1))
        assertFalse(LiteroticaApiClient.validateStoryPageCount(201))
        assertEquals(200, LiteroticaApiClient.MAX_STORY_PAGES)
    }

    @Test
    fun validateCollectedStoryPagesAcceptsSequentialCompletePages() {
        val pages = listOf(page(1, 2), page(2, 2))
        assertNull(LiteroticaApiClient.validateCollectedStoryPages("story-slug", pages))
        assertNull(LiteroticaApiClient.validateCollectedStoryPages(" /story-slug/ ", listOf(page(1, 1, slug = "story-slug"))))
    }

    @Test
    fun validateCollectedStoryPagesRejectsMissingRepeatedAndOutOfOrderPages() {
        assertNotNull(LiteroticaApiClient.validateCollectedStoryPages("story-slug", emptyList()))
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 3), page(3, 3)),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 3), page(1, 3), page(3, 3)),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(2, 2), page(1, 2)),
            ),
        )
    }

    @Test
    fun validateCollectedStoryPagesRejectsCountSlugAndParagraphProblems() {
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 3), page(2, 3)),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 2), page(2, 3)),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 2, slug = "other-story"), page(2, 2, slug = "other-story")),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 2, slug = "Story-Slug"), page(2, 2, slug = "Story-Slug")),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 2, paragraphs = emptyList()), page(2, 2)),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 2), page(2, 2, paragraphs = listOf("ok", "   "))),
            ),
        )
        assertNotNull(
            LiteroticaApiClient.validateCollectedStoryPages(
                "story-slug",
                listOf(page(1, 201, paragraphs = listOf("ok"))),
            ),
        )
    }

    @Test
    fun validateCollectedStoryPagesRejectsOverLimitCollections() {
        assertNotNull(LiteroticaApiClient.validateCollectedStoryPages("story-slug", emptyList()))
        val tooMany = (1..201).map { page(it, 201) }
        assertNotNull(LiteroticaApiClient.validateCollectedStoryPages("story-slug", tooMany))
    }

    private fun job(state: String, done: Int = 0, total: Int = 0, error: String? = null) = DownloadJob(
        workId = "lit:work",
        slug = "work",
        title = "Work",
        author = "Author",
        category = "STORY",
        contentType = "story",
        allowDownload = true,
        state = state,
        pagesDone = done,
        pagesTotal = total,
        lastError = error,
        generation = 1,
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun activeDownloadStatesExcludeTerminalStates() {
        assertTrue(isDownloadStateActive("queued"))
        assertTrue(isDownloadStateActive("running"))
        assertTrue(isDownloadStateActive("waiting"))
        assertTrue(isDownloadStateActive("paused"))
        assertTrue(isDownloadStateActive("failed"))
        assertFalse(isDownloadStateActive("completed"))
        assertFalse(isDownloadStateActive("cancelled"))
        assertFalse(isDownloadStateActive("removed"))
        assertFalse(isDownloadStateActive("unknown"))
    }

    @Test
    fun downloadNetworkBlockReasonCoversAllConnectionAndPreferenceCombinations() {
        assertEquals("Waiting for connection", downloadNetworkBlockReason(DownloadConnection.Offline, false))
        assertEquals("Waiting for connection", downloadNetworkBlockReason(DownloadConnection.Offline, true))
        assertEquals("Waiting for Wi-Fi", downloadNetworkBlockReason(DownloadConnection.Metered, true))
        assertNull(downloadNetworkBlockReason(DownloadConnection.Metered, false))
        assertNull(downloadNetworkBlockReason(DownloadConnection.Wifi, false))
        assertNull(downloadNetworkBlockReason(DownloadConnection.Wifi, true))
    }

    @Test
    fun formatByteSizeUsesBinaryUnitsWithOneDecimal() {
        assertEquals("0 B", formatByteSize(0))
        assertEquals("512 B", formatByteSize(512))
        assertEquals("1023 B", formatByteSize(1023))
        assertEquals("1.0 KB", formatByteSize(1024))
        assertEquals("1.5 KB", formatByteSize(1536))
        assertEquals("1.5 MB", formatByteSize(1_572_864))
        assertEquals("3.9 MB", formatByteSize(4_089_446))
        assertEquals("1.0 GB", formatByteSize(1_073_741_824))
        assertEquals("0 B", formatByteSize(-5))
    }

    @Test
    fun downloadJobStatusLabelsShowProgressAndWaitingReasons() {
        assertEquals("Downloading 2 of 7 pages", downloadJobStatusText(job("running", done = 2, total = 7)))
        assertEquals("Downloading", downloadJobStatusText(job("running")))
        assertEquals("Paused", downloadJobStatusText(job("paused")))
        assertEquals("Waiting for Wi-Fi", downloadJobStatusText(job("waiting", error = "Waiting for Wi-Fi")))
        assertEquals("Waiting for connection", downloadJobStatusText(job("waiting", error = "Waiting for connection")))
        assertEquals("Failed: No connection", downloadJobStatusText(job("failed", error = "No connection")))
        assertEquals("Failed: Download failed", downloadJobStatusText(job("failed")))
        assertEquals("Saved", downloadJobStatusText(job("completed")))
        assertEquals("Downloading", downloadJobStateLabel("running"))
        assertEquals("Waiting", downloadJobStateLabel("waiting"))
    }
}
