package com.litapp.core

/**
 * Pure classification of failed or waiting download jobs. It performs no I/O,
 * stores nothing and never mutates a job or downloaded copy. Callers decide
 * whether to persist, retry or display the result.
 */
internal enum class DownloadFailureCategory {
    AuthorDenied,
    UnverifiablePagination,
    Connectivity,
    StorageOrQuota,
    Challenge,
    AuthOrPermission,
    Retryable,
    Unknown,
}

internal enum class DownloadFailureTone { Neutral, Waiting, Warning, Error }

internal data class DownloadFailureUi(
    val label: String,
    val tone: DownloadFailureTone,
    /** Null when no retry/verify action should be offered for this category. */
    val actionLabel: String?,
    val actionHint: String,
)

internal data class DownloadFailureInput(
    /** The last error or wait reason, for example `DownloadJob.lastError`. */
    val lastError: String? = null,
    val challengeUrl: String? = null,
    val connection: DownloadConnection? = null,
    val jobState: String? = null,
    val pagesDone: Int = 0,
    val pagesTotal: Int = 0,
    /** Null means eligibility is not known; only `false` is a denial. */
    val allowDownload: Boolean? = null,
    /** True when the story text is currently readable online (identity present, not deferred). */
    val onlineReadingAvailable: Boolean = true,
    /** Automatic retries already attempted by the coordinator; bounds auto retry. */
    val automaticAttempts: Int = 0,
)

internal data class DownloadFailureInfo(
    val category: DownloadFailureCategory,
    /** Canonical user-safe text; never echoes untrusted native/exception text. */
    val message: String,
    val retryable: Boolean,
    val canContinueOnlineReading: Boolean,
    val preserveLastGoodCopy: Boolean,
    val shouldAutoRetry: Boolean,
    val actionHint: String,
    val challengeUrl: String? = null,
)

internal const val DOWNLOAD_FAILURE_AUTO_RETRY_LIMIT = 1

internal fun downloadFailureUi(category: DownloadFailureCategory): DownloadFailureUi = when (category) {
    DownloadFailureCategory.AuthorDenied -> DownloadFailureUi(
        label = "Downloads disabled",
        tone = DownloadFailureTone.Neutral,
        actionLabel = null,
        actionHint = "Read this story online instead.",
    )
    DownloadFailureCategory.UnverifiablePagination -> DownloadFailureUi(
        label = "Pages not verified",
        tone = DownloadFailureTone.Warning,
        actionLabel = null,
        actionHint = "Read online. Repeating the full download will not help while page positions are unsupported.",
    )
    DownloadFailureCategory.Connectivity -> DownloadFailureUi(
        label = "Waiting for connection",
        tone = DownloadFailureTone.Waiting,
        actionLabel = "Retry",
        actionHint = "Reconnect, then retry.",
    )
    DownloadFailureCategory.StorageOrQuota -> DownloadFailureUi(
        label = "Storage needed",
        tone = DownloadFailureTone.Warning,
        actionLabel = "Retry",
        actionHint = "Free up storage, then retry.",
    )
    DownloadFailureCategory.Challenge -> DownloadFailureUi(
        label = "Verification required",
        tone = DownloadFailureTone.Warning,
        actionLabel = "Verify",
        actionHint = "Complete the verification, then retry.",
    )
    DownloadFailureCategory.AuthOrPermission -> DownloadFailureUi(
        label = "Sign-in needed",
        tone = DownloadFailureTone.Warning,
        actionLabel = "Sign in",
        actionHint = "Recheck your sign-in, then retry.",
    )
    DownloadFailureCategory.Retryable -> DownloadFailureUi(
        label = "Download failed",
        tone = DownloadFailureTone.Error,
        actionLabel = "Retry",
        actionHint = "Retry once. If it fails again, wait before trying again.",
    )
    DownloadFailureCategory.Unknown -> DownloadFailureUi(
        label = "Download failed",
        tone = DownloadFailureTone.Error,
        actionLabel = null,
        actionHint = "Check the story again later.",
    )
}

internal fun classifyDownloadFailure(input: DownloadFailureInput): DownloadFailureInfo {
    val raw = input.lastError?.trim().orEmpty()
    val message = raw.lowercase()
    val category = classifyCategory(input, message)
    val ui = downloadFailureUi(category)
    val transient = category == DownloadFailureCategory.Connectivity ||
        category == DownloadFailureCategory.Retryable
    val autoRetry = transient && input.automaticAttempts.coerceAtLeast(0) < DOWNLOAD_FAILURE_AUTO_RETRY_LIMIT
    return DownloadFailureInfo(
        category = category,
        message = failureMessage(category, message),
        retryable = category == DownloadFailureCategory.Connectivity ||
            category == DownloadFailureCategory.StorageOrQuota ||
            category == DownloadFailureCategory.Retryable,
        canContinueOnlineReading = input.onlineReadingAvailable,
        // A failure never authorizes deleting an earlier complete copy.
        preserveLastGoodCopy = true,
        shouldAutoRetry = autoRetry,
        actionHint = ui.actionHint,
        challengeUrl = if (category == DownloadFailureCategory.Challenge) {
            input.challengeUrl?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        },
    )
}

private fun classifyCategory(input: DownloadFailureInput, message: String): DownloadFailureCategory {
    if (message.contains("download availability is unknown")) {
        return DownloadFailureCategory.Unknown
    }
    if (input.allowDownload == false ||
        message.containsAny(
            "downloads are off for this story",
            "author disabled offline download",
            "disabled offline download",
            "author has disabled offline downloads",
        )
    ) {
        return DownloadFailureCategory.AuthorDenied
    }
    val challengeUrl = input.challengeUrl?.trim().orEmpty()
    if (challengeUrl.isNotEmpty() ||
        message.containsAny(
            "cloudflare",
            "challenge",
            "verification required",
            "verification is required before downloading",
            "verify in app",
            "403",
        )
    ) {
        return DownloadFailureCategory.Challenge
    }
    if (message.containsAny(
            "story page position",
            "page positions could not be verified",
            "offline download was stopped",
            "story page count",
            "story pages are",
            "story metadata did not match",
            "story page response was repeated",
            "contains an empty paragraph",
            "has no readable text",
            " is empty.",
        )
    ) {
        return DownloadFailureCategory.UnverifiablePagination
    }
    if (message.contains("cannot be saved offline")) {
        return DownloadFailureCategory.Unknown
    }
    val mentionsOffline = message.contains("offline") && !message.contains("offline copy")
    if ((input.connection == DownloadConnection.Offline && (message.isEmpty() || input.jobState == "waiting")) ||
        mentionsOffline ||
        message.containsAny(
            "waiting for connection",
            "waiting for wi-fi",
            "waiting for wifi",
            "connection unavailable",
            "no connection",
            "timeout",
            "timed out",
            "could not reach",
            "check your connection",
            "network unavailable",
            "unreachable",
        ) ||
        (input.jobState == "waiting" && message.isEmpty())
    ) {
        return DownloadFailureCategory.Connectivity
    }
    if (message.containsAny(
            "storage",
            "quota",
            "disk",
            "no space",
            "not enough space",
            "out of space",
            "space left",
            "storagefailure",
            "device is full",
            "storage full",
            "download progress",
            "not enough device storage",
        )
    ) {
        return DownloadFailureCategory.StorageOrQuota
    }
    if (message.containsAny(
            "sign in",
            "sign-in",
            "sign in again to continue downloading",
            "session",
            "401",
            "unauthorized",
            "authentication",
            "auth required",
            "not authenticated",
            "permission",
            "access denied",
            "password",
            "token",
        )
    ) {
        return DownloadFailureCategory.AuthOrPermission
    }
    if (message.containsAny(
            "try again",
            "retry",
            "temporarily",
            "temporary",
            "too many requests",
            "rate limit",
            "rate-limit",
            "download failed",
            "download did not finish",
            "http 5",
            "server error",
            "service unavailable",
            "could not read story page",
        )
    ) {
        return DownloadFailureCategory.Retryable
    }
    return DownloadFailureCategory.Unknown
}

private fun failureMessage(category: DownloadFailureCategory, message: String): String = when (category) {
    DownloadFailureCategory.AuthorDenied ->
        "Downloads are off for this story."
    DownloadFailureCategory.UnverifiablePagination ->
        "Page positions could not be verified, so the offline download was stopped. You can still read this story online."
    DownloadFailureCategory.Connectivity ->
        if (message.contains("wi-fi") || message.contains("wifi")) {
            "Waiting for Wi-Fi. Download resumes when Wi-Fi is available."
        } else {
            "Connection unavailable. Download resumes when the connection returns."
        }
    DownloadFailureCategory.StorageOrQuota ->
        "Not enough device storage to finish this download. Free some space, then retry."
    DownloadFailureCategory.Challenge ->
        "Verification is required before downloading. Complete the check, then retry."
    DownloadFailureCategory.AuthOrPermission ->
        "Sign in again to continue downloading."
    DownloadFailureCategory.Retryable ->
        "The download did not finish. Retry once, then wait before trying again."
    DownloadFailureCategory.Unknown ->
        "The download could not be completed. Your existing offline copy, if any, is unchanged."
}

private fun String.containsAny(vararg needles: String): Boolean = needles.any { contains(it) }
