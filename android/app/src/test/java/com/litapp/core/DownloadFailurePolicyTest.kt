package com.litapp.core

import com.litapp.data.DownloadJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFailurePolicyTest {

    private fun info(
        error: String? = null,
        challengeUrl: String? = null,
        connection: DownloadConnection? = null,
        jobState: String? = null,
        pagesDone: Int = 0,
        pagesTotal: Int = 0,
        allowDownload: Boolean? = null,
        onlineReadingAvailable: Boolean = true,
        automaticAttempts: Int = 0,
    ) = classifyDownloadFailure(
        DownloadFailureInput(
            lastError = error,
            challengeUrl = challengeUrl,
            connection = connection,
            jobState = jobState,
            pagesDone = pagesDone,
            pagesTotal = pagesTotal,
            allowDownload = allowDownload,
            onlineReadingAvailable = onlineReadingAvailable,
            automaticAttempts = automaticAttempts,
        ),
    )

    @Test
    fun authorDeniedMessageIsNotRetryableAndPreservesCopy() {
        val result = info(error = "Author disabled offline download for this story.")
        assertEquals(DownloadFailureCategory.AuthorDenied, result.category)
        assertFalse(result.retryable)
        assertFalse(result.shouldAutoRetry)
        assertTrue(result.preserveLastGoodCopy)
        assertTrue(result.canContinueOnlineReading)
        assertFalse(result.message.contains("saved", ignoreCase = true))
    }

    @Test
    fun knownDeniedEligibilityClassifiesAsAuthorDeniedWithoutMessage() {
        val result = info(allowDownload = false, jobState = "failed")
        assertEquals(DownloadFailureCategory.AuthorDenied, result.category)
        assertFalse(result.retryable)
        assertFalse(result.shouldAutoRetry)
        assertNull(downloadFailureUi(result.category).actionLabel)
    }

    @Test
    fun explicitDenialAndAuthorMessageWinOverChallengeSignals() {
        val fromFlag = info(
            error = "Verification is required before downloading (403).",
            challengeUrl = "https://www.literotica.com",
            allowDownload = false,
            jobState = "failed",
        )
        assertEquals(DownloadFailureCategory.AuthorDenied, fromFlag.category)
        assertFalse(fromFlag.retryable)
        assertFalse(fromFlag.shouldAutoRetry)
        assertNull(fromFlag.challengeUrl)
        assertNull(downloadFailureUi(fromFlag.category).actionLabel)

        val fromMessage = info(
            error = "Author disabled offline download for this story.",
            challengeUrl = "https://www.literotica.com",
        )
        assertEquals(DownloadFailureCategory.AuthorDenied, fromMessage.category)
        assertFalse(fromMessage.retryable)
        assertNull(fromMessage.challengeUrl)
    }

    @Test
    fun pausedInterruptedJobSurfacesRecoveryReasonInsteadOfPlainPaused() {
        val interrupted = DownloadJob(
            workId = "lit:work",
            slug = "work",
            title = "Work",
            author = "Author",
            category = "STORY",
            contentType = "story",
            allowDownload = true,
            state = "paused",
            pagesDone = 0,
            pagesTotal = 0,
            lastError = "Interrupted. Resume to restart.",
            generation = 1,
            createdAt = 0,
            updatedAt = 0,
        )
        assertEquals("Interrupted. Resume to restart.", downloadJobStatusText(interrupted))
        assertEquals("Paused", downloadJobStatusText(interrupted.copy(lastError = null)))
    }

    @Test
    fun productionUnverifiablePaginationMessagesStopWithoutAutoRetry() {
        val messages = listOf(
            "Story page position could not be verified.",
            "Story page position did not match the requested page.",
            "Story page count changed between pages.",
        )
        messages.forEach { message ->
            val result = info(error = message, pagesDone = 2, pagesTotal = 5)
            assertEquals(
                "Expected unverifiable pagination for: $message",
                DownloadFailureCategory.UnverifiablePagination,
                result.category,
            )
            assertFalse(result.retryable)
            assertFalse(result.shouldAutoRetry)
            assertTrue(result.preserveLastGoodCopy)
            assertTrue(result.canContinueOnlineReading)
            assertFalse(result.message.contains("saved", ignoreCase = true))
        }
    }

    @Test
    fun otherIntegrityMessagesAreUnverifiablePagination() {
        val messages = listOf(
            "Story page count is missing or unsupported.",
            "Story metadata did not match the requested story.",
            "Story pages are out of order.",
            "Story page response was repeated.",
            "Story pages are missing or incomplete.",
            "Story page 3 is empty.",
            "Story page 3 has no readable text.",
        )
        messages.forEach { message ->
            assertEquals(
                "Expected unverifiable pagination for: $message",
                DownloadFailureCategory.UnverifiablePagination,
                info(error = message).category,
            )
        }
    }

    @Test
    fun unsupportedPaginationHintDoesNotPromptRepeatedFullFetch() {
        val result = info(error = "Story page position could not be verified.")
        val ui = downloadFailureUi(result.category)
        assertNull(ui.actionLabel)
        assertTrue(ui.actionHint.contains("online", ignoreCase = true))
        assertTrue(result.actionHint.contains("online", ignoreCase = true))
        assertFalse(ui.actionHint.contains("download again", ignoreCase = true))
        assertFalse(ui.actionHint.contains("retry the download", ignoreCase = true))
    }

    @Test
    fun connectivityWaitReasonsAreWaitableAndBounded() {
        val messages = listOf(
            "Waiting for connection",
            "Waiting for Wi-Fi",
            "No connection",
            "offline",
            "Request timeout",
            "Could not reach Literotica. Check your connection and retry.",
        )
        messages.forEach { message ->
            val result = info(error = message, jobState = "waiting")
            assertEquals(
                "Expected connectivity for: $message",
                DownloadFailureCategory.Connectivity,
                result.category,
            )
            assertTrue(result.retryable)
            assertTrue(result.shouldAutoRetry)
            assertTrue(result.preserveLastGoodCopy)
        }
    }

    @Test
    fun offlineConnectionStateAndWaitingJobWithoutMessageAreConnectivity() {
        val offline = info(error = " ", connection = DownloadConnection.Offline)
        assertEquals(DownloadFailureCategory.Connectivity, offline.category)
        assertTrue(offline.retryable)
        assertTrue(offline.shouldAutoRetry)
        assertNotNull(downloadFailureUi(offline.category).actionLabel)

        val waiting = info(error = null, jobState = "waiting")
        assertEquals(DownloadFailureCategory.Connectivity, waiting.category)
        assertTrue(waiting.retryable)
    }

    @Test
    fun storageAndQuotaMessagesAreDistinctAndNotAutoRetried() {
        val messages = listOf(
            "StorageFailure",
            "Not enough space on device",
            "Device storage is full",
            "Quota exceeded",
            "Couldn't save download progress. Try again.",
        )
        messages.forEach { message ->
            val result = info(error = message)
            assertEquals(
                "Expected storage/quota for: $message",
                DownloadFailureCategory.StorageOrQuota,
                result.category,
            )
            assertTrue(result.retryable)
            assertFalse(result.shouldAutoRetry)
            assertTrue(result.preserveLastGoodCopy)
        }
    }

    @Test
    fun challengeUrlRequiresManualVerificationAndKeepsUrl() {
        val result = info(
            error = "Cloudflare verification required. Tap Verify in app to complete the security check, then retry.",
            challengeUrl = "https://www.literotica.com",
        )
        assertEquals(DownloadFailureCategory.Challenge, result.category)
        assertEquals("https://www.literotica.com", result.challengeUrl)
        assertFalse(result.retryable)
        assertFalse(result.shouldAutoRetry)
        assertEquals("Verify", downloadFailureUi(result.category).actionLabel)
        assertTrue(result.actionHint.contains("verification", ignoreCase = true))
    }

    @Test
    fun challengeMessageWithoutUrlStillClassifiesChallenge() {
        val result = info(error = "Access denied or Cloudflare verification required (HTTP 403).")
        assertEquals(DownloadFailureCategory.Challenge, result.category)
        assertNull(result.challengeUrl)
        assertFalse(result.retryable)
    }

    @Test
    fun authAndSessionMessagesRequireRecheck() {
        val messages = listOf(
            "Sign in required or session expired.",
            "401",
            "Unauthorized",
            "Could not verify member token.",
        )
        messages.forEach { message ->
            val result = info(error = message)
            assertEquals(
                "Expected auth/permission for: $message",
                DownloadFailureCategory.AuthOrPermission,
                result.category,
            )
            assertFalse(result.retryable)
            assertFalse(result.shouldAutoRetry)
            assertTrue(result.actionHint.contains("sign-in", ignoreCase = true))
            assertTrue(result.preserveLastGoodCopy)
        }
    }

    @Test
    fun genericFailureIsRetryableOnceAndKeepsOnlineReading() {
        val messages = listOf(
            "Download failed.",
            "Too many requests. Please wait a moment and retry.",
            "Literotica returned HTTP 503.",
        )
        messages.forEach { message ->
            val first = info(error = message, onlineReadingAvailable = true)
            assertEquals(DownloadFailureCategory.Retryable, first.category)
            assertTrue(first.retryable)
            assertTrue(first.shouldAutoRetry)
            assertTrue(first.preserveLastGoodCopy)
            assertTrue(first.canContinueOnlineReading)
            assertFalse(first.message.contains("saved", ignoreCase = true))
            assertFalse(downloadFailureUi(first.category).label.contains("saved", ignoreCase = true))

            val afterOne = info(error = message, automaticAttempts = 1)
            assertTrue(afterOne.retryable)
            assertFalse(afterOne.shouldAutoRetry)
        }
    }

    @Test
    fun failureKeepsOnlineReadingOnlyWhenTextIsReadable() {
        val readable = info(error = "Download failed.", onlineReadingAvailable = true)
        assertTrue(readable.canContinueOnlineReading)
        val notReadable = info(error = "Download failed.", onlineReadingAvailable = false)
        assertFalse(notReadable.canContinueOnlineReading)
        val denied = info(error = "Author disabled offline download for this story.", onlineReadingAvailable = false)
        assertFalse(denied.canContinueOnlineReading)
    }

    @Test
    fun blankAndUnknownMessagesAreSafeNonRetryableUnknowns() {
        listOf(null, "", "   ", "Something unexpected happened at row 4").forEach { message ->
            val result = info(error = message)
            assertEquals(DownloadFailureCategory.Unknown, result.category)
            assertFalse(result.retryable)
            assertFalse(result.shouldAutoRetry)
            assertTrue(result.preserveLastGoodCopy)
            assertTrue(result.canContinueOnlineReading)
            assertFalse(result.message.contains("saved", ignoreCase = true))
            assertEquals(result.actionHint, downloadFailureUi(result.category).actionHint)
        }
    }

    @Test
    fun everyCategoryHasUiMetadataAndOnlyTransientCategoriesAutoRetry() {
        DownloadFailureCategory.entries.forEach { category ->
            val ui = downloadFailureUi(category)
            assertTrue("label for $category", ui.label.isNotBlank())
            assertTrue("hint for $category", ui.actionHint.isNotBlank())
        }
        val nonTransient = listOf(
            "Author disabled offline download for this story.",
            "Story page position could not be verified.",
            "Quota exceeded",
            "Cloudflare verification required. Tap Verify in app to complete the security check, then retry.",
            "Sign in required or session expired.",
            "Something unexpected happened.",
        )
        nonTransient.forEach { message ->
            val result = info(error = message, automaticAttempts = 0)
            assertFalse("auto retry for: $message", result.shouldAutoRetry)
        }
        assertEquals(DownloadFailureTone.Error, downloadFailureUi(info(error = "Download failed.").category).tone)
        assertEquals(DownloadFailureTone.Waiting, downloadFailureUi(info(error = "Waiting for connection").category).tone)
        assertEquals(
            DownloadFailureTone.Neutral,
            downloadFailureUi(info(error = "Author disabled offline download for this story.").category).tone,
        )
    }

    @Test
    fun multiPageDownloadWithoutFirstPagePositionAbortsBeforeFurtherPages() {
        assertTrue(shouldAbortMultiPageDownload(totalPages = 3, returnedPosition = null))
        assertFalse(shouldAbortMultiPageDownload(totalPages = 1, returnedPosition = null))
        assertFalse(shouldAbortMultiPageDownload(totalPages = 3, returnedPosition = 1))
    }

    @Test
    fun resolverPositionMessagesAreUnverifiablePaginationNotRetryable() {
        val messages = listOf(
            StoryPagePositionResult.Missing.message(),
            StoryPagePositionResult.Malformed.message(),
            StoryPagePositionResult.Conflicting.message(),
            StoryPagePositionResult.OutOfRange.message(),
            StoryPagePositionResult.WrongForRequest.message(),
        )
        messages.forEach { message ->
            val result = info(error = message, jobState = "failed")
            assertEquals(
                "Expected unverifiable pagination for: $message",
                DownloadFailureCategory.UnverifiablePagination,
                result.category,
            )
            assertFalse(result.retryable)
            assertFalse(result.shouldAutoRetry)
            assertTrue(result.preserveLastGoodCopy)
            assertTrue(result.canContinueOnlineReading)
        }
    }

    @Test
    fun unsupportedOfflineSaveIsNotOfferedAsConnectivityRetry() {
        val message = "This story cannot be saved offline."
        val result = info(error = message)
        assertEquals(DownloadFailureCategory.Unknown, result.category)
        assertFalse(result.retryable)
    }

    @Test
    fun canonicalFailureMessagesClassifyToTheSameCategory() {
        val samples = listOf(
            DownloadFailureCategory.AuthorDenied to DownloadFailureInput(
                lastError = "Author disabled offline download for this story.",
            ),
            DownloadFailureCategory.UnverifiablePagination to DownloadFailureInput(
                lastError = "Story page position could not be verified.",
            ),
            DownloadFailureCategory.Connectivity to DownloadFailureInput(
                lastError = "Waiting for connection",
            ),
            DownloadFailureCategory.StorageOrQuota to DownloadFailureInput(
                lastError = "Not enough space",
            ),
            DownloadFailureCategory.Challenge to DownloadFailureInput(
                challengeUrl = "https://www.literotica.com/",
            ),
            DownloadFailureCategory.AuthOrPermission to DownloadFailureInput(
                lastError = "Sign in required.",
            ),
            DownloadFailureCategory.Retryable to DownloadFailureInput(
                lastError = "Download failed. Try again.",
            ),
            DownloadFailureCategory.Unknown to DownloadFailureInput(
                lastError = "Something unexpected happened.",
            ),
        )
        samples.forEach { (category, input) ->
            val first = classifyDownloadFailure(input)
            assertEquals(category, first.category)
            val second = classifyDownloadFailure(DownloadFailureInput(lastError = first.message, jobState = "failed"))
            assertEquals(category, second.category)
        }
    }
}
