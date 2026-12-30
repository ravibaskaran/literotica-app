package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadUiPolicyTest {

    private fun actions(
        state: String,
        lastError: String? = null,
        allowDownload: Boolean? = true,
        verifyUrl: String? = null,
        verifyCallbackAvailable: Boolean = false,
        challengeHandledExternally: Boolean = false,
    ): List<DownloadUiActionButton> = downloadJobActionButtons(
        state = state,
        lastError = lastError,
        pagesDone = 0,
        pagesTotal = 10,
        allowDownload = allowDownload,
        verifyUrl = verifyUrl,
        verifyCallbackAvailable = verifyCallbackAvailable,
        challengeHandledExternally = challengeHandledExternally,
    )

    private val cancel = DownloadUiActionButton(DownloadUiAction.Cancel, "Cancel", "Cancel download")

    @Test
    fun queuedAndRunningOfferPauseThenCancel() {
        for (state in listOf("queued", "running")) {
            assertEquals(
                listOf(
                    DownloadUiActionButton(DownloadUiAction.Pause, "Pause", "Pause download"),
                    cancel,
                ),
                actions(state),
            )
        }
    }

    @Test
    fun waitingAndPausedOfferResumeThenCancel() {
        for (state in listOf("waiting", "paused")) {
            assertEquals(
                listOf(
                    DownloadUiActionButton(DownloadUiAction.Resume, "Resume", "Resume download"),
                    cancel,
                ),
                actions(state),
            )
        }
    }

    @Test
    fun failedRetryableCategoriesOfferRetryThenCancel() {
        val expected = listOf(
            DownloadUiActionButton(DownloadUiAction.Retry, "Retry", "Retry download"),
            cancel,
        )
        for (error in listOf(
            "Connection timed out",
            "Not enough device storage for this download.",
            "Download failed, try again.",
        )) {
            assertEquals(expected, actions("failed", lastError = error))
        }
    }

    @Test
    fun failedChallengeOffersVerifyOnlyWithUrlAndCallback() {
        val challenge = "Verification required before downloading (403)."
        val expected = listOf(
            DownloadUiActionButton(DownloadUiAction.Verify, "Verify", "Verify download in app"),
            cancel,
        )
        assertEquals(
            expected,
            actions(
                "failed",
                lastError = challenge,
                verifyUrl = "https://www.literotica.com/verify",
                verifyCallbackAvailable = true,
            ),
        )
    }

    @Test
    fun failedChallengeFallsBackToRetryWithoutVerifyTarget() {
        val challenge = "Verification required before downloading (403)."
        val expected = listOf(
            DownloadUiActionButton(
                DownloadUiAction.Retry,
                "Retry",
                "Retry download to refresh verification",
            ),
            cancel,
        )
        val variants = listOf(
            actions("failed", lastError = challenge),
            actions("failed", lastError = challenge, verifyUrl = "https://www.literotica.com/verify"),
            actions(
                "failed",
                lastError = challenge,
                verifyUrl = "https://www.literotica.com/verify",
                verifyCallbackAvailable = false,
            ),
            actions(
                "failed",
                lastError = challenge,
                verifyUrl = " ",
                verifyCallbackAvailable = true,
            ),
        )
        for (result in variants) assertEquals(expected, result)
    }

    @Test
    fun externallyHandledChallengeOffersOnlyCancel() {
        assertEquals(
            listOf(cancel),
            actions(
                "failed",
                lastError = "Verification required before downloading (403).",
                verifyUrl = "https://www.literotica.com/verify",
                verifyCallbackAvailable = true,
                challengeHandledExternally = true,
            ),
        )
    }

    @Test
    fun failedUnavailableCategoriesOfferOnlyCancel() {
        val results = listOf(
            actions("failed", allowDownload = false),
            actions("failed", lastError = "Author disabled offline download for this story."),
            actions("failed", lastError = "Story page position could not be verified."),
            actions("failed", lastError = "Download availability is unknown."),
        )
        for (result in results) assertEquals(listOf(cancel), result)
    }

    @Test
    fun inactiveStatesOfferNoActions() {
        for (state in listOf("completed", "cancelled", "removed", "unknown")) {
            assertTrue(actions(state).isEmpty())
        }
    }

    @Test
    fun actionDispatchRoutesEachCommandToItsHandler() {
        val calls = mutableListOf<String>()
        val onPause = { calls += "pause" }
        val onResume = { calls += "resume" }
        val onRetry = { calls += "retry" }
        val onCancel = { calls += "cancel" }
        val onVerify = { url: String -> calls += "verify:$url" }

        fun click(action: DownloadUiAction, verifyUrl: String? = "https://www.literotica.com/verify") {
            downloadActionHandler(
                action = action,
                verifyUrl = verifyUrl,
                onPause = onPause,
                onResume = onResume,
                onRetry = onRetry,
                onCancel = onCancel,
                onVerify = onVerify,
            ).invoke()
        }

        click(DownloadUiAction.Pause)
        click(DownloadUiAction.Resume)
        click(DownloadUiAction.Retry)
        click(DownloadUiAction.Cancel)
        click(DownloadUiAction.Verify)
        assertEquals(
            listOf(
                "pause",
                "resume",
                "retry",
                "cancel",
                "verify:https://www.literotica.com/verify",
            ),
            calls,
        )

        calls.clear()
        click(DownloadUiAction.Verify, verifyUrl = null)
        assertEquals(listOf("retry"), calls)
    }
}
