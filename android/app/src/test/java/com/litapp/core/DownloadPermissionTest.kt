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
