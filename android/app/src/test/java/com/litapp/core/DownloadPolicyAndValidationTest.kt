package com.litapp.core

import com.litapp.data.DownloadJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPolicyAndValidationTest {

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

    @Test
    fun downloadJobProgressIsClampedAndUnknownWithoutTotal() {
        assertEquals(0.5f, downloadJobProgress(2, 4) ?: -1f, 0.0001f)
        assertEquals(0f, downloadJobProgress(0, 4) ?: -1f, 0.0001f)
        assertEquals(1f, downloadJobProgress(9, 4) ?: -1f, 0.0001f)
        assertNull(downloadJobProgress(1, 0))
        assertNull(downloadJobProgress(1, -3))
    }
}
