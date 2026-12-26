package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPermissionTest {
    @Test
    fun parserRequiresExplicitAffirmativeValues() {
        listOf(true, 1, 1.0, "1", "true", "YES", " yes ").forEach { value ->
            assertEquals("allowed: $value", DownloadPermission.Allowed, parseDownloadPermission(value))
        }
        listOf(false, 0, 0.0, "0", "false", "NO", " no ").forEach { value ->
            assertEquals("denied: $value", DownloadPermission.Denied, parseDownloadPermission(value))
        }
    }

    @Test
    fun missingMalformedAndUnexpectedValuesStayUnknown() {
        listOf(
            null,
            "",
            "   ",
            "maybe",
            -1,
            2,
            1.5,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            " -1 ",
            "2",
            "1.0",
            emptyList<Any>(),
        ).forEach { value ->
            assertEquals("unknown: $value", DownloadPermission.Unknown, parseDownloadPermission(value))
        }
    }

    @Test
    fun onlyAllowedMapsToKnownAllowedAndUnknownNeverAttributesDenial() {
        assertEquals(DownloadEligibility.KnownAllowed, downloadEligibilityFor(DownloadPermission.Allowed))
        assertEquals(DownloadEligibility.KnownDenied, downloadEligibilityFor(DownloadPermission.Denied))
        assertEquals(DownloadEligibility.Unknown, downloadEligibilityFor(DownloadPermission.Unknown))

        assertNull(downloadPermissionRefusalMessage(DownloadPermission.Allowed))
        assertEquals("Downloads are off for this story.", downloadPermissionRefusalMessage(DownloadPermission.Denied))
        val unknown = downloadPermissionRefusalMessage(DownloadPermission.Unknown).orEmpty()
        assertTrue(unknown.contains("unknown", ignoreCase = true))
        assertFalse(unknown.contains("author", ignoreCase = true))
        assertFalse(unknown.contains("disabled", ignoreCase = true))
    }

    @Test
    fun unknownPermissionMessageClassifiesAsUnknownNotAuthorDenied() {
        val unknown = downloadPermissionRefusalMessage(DownloadPermission.Unknown).orEmpty()
        val info = classifyDownloadFailure(
            DownloadFailureInput(
                lastError = unknown,
                allowDownload = null,
                onlineReadingAvailable = true,
            ),
        )
        assertEquals(DownloadFailureCategory.Unknown, info.category)
        assertTrue(info.preserveLastGoodCopy)
        assertFalse(info.message.contains("author", ignoreCase = true))
    }

    @Test
    fun availabilityCheckIsSeparateFromEnqueueAndNeverAutoDownloads() {
        assertEquals("Downloads are available.", availabilityCheckMessage(DownloadPermission.Allowed))
        assertEquals("Downloads are off for this story.", availabilityCheckMessage(DownloadPermission.Denied))
        assertEquals("Download availability is still unknown.", availabilityCheckMessage(DownloadPermission.Unknown))

        assertNull(downloadEnqueueBlockMessage(DownloadPermission.Allowed))
        assertEquals("Downloads are off for this story.", downloadEnqueueBlockMessage(DownloadPermission.Denied))
        assertEquals("Check availability before downloading.", downloadEnqueueBlockMessage(DownloadPermission.Unknown))
    }

    @Test
    fun withdrawnOrMalformedPagePermissionBlocksPublishAfterCatalogAllowed() {
        val catalog = parseDownloadPermission(1)
        assertEquals(DownloadPermission.Allowed, catalog)
        assertNull(downloadPermissionRefusalMessage(catalog))

        listOf(0, "0", false, "maybe", null, -1, 2, 1.5).forEach { pageRaw ->
            val page = parseDownloadPermission(pageRaw)
            assertEquals("page permission must fail closed for $pageRaw", true, downloadPermissionRefusalMessage(page) != null)
        }
    }

    @Test
    fun deniedPermissionUsesNeutralMessageAndPreservesCopy() {
        val denied = downloadPermissionRefusalMessage(DownloadPermission.Denied).orEmpty()
        val info = classifyDownloadFailure(
            DownloadFailureInput(
                lastError = denied,
                allowDownload = false,
                onlineReadingAvailable = true,
            ),
        )
        assertEquals(DownloadFailureCategory.AuthorDenied, info.category)
        assertEquals("Downloads are off for this story.", info.message)
        assertFalse(info.retryable)
        assertTrue(info.preserveLastGoodCopy)
    }
}
