package com.litapp.core

import java.net.URI

private val SHARED_STORY_PATH = Regex("^/s/([A-Za-z0-9][A-Za-z0-9_-]{0,199})$")

/**
 * Accepts exactly one official HTTPS Literotica story URL and returns its slug.
 * Rejects credentials, ports, queries, fragments, percent-encoding, extra path
 * segments, non-story paths, internal whitespace and lookalike hosts.
 */
internal fun parseSharedStorySlug(raw: String?): String? {
    if (raw == null) return null
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.any { it.isWhitespace() || it.isISOControl() }) return null
    if (trimmed.any { it == '%' || it == '?' || it == '#' }) return null
    val uri = try {
        URI(trimmed)
    } catch (_: Exception) {
        return null
    }
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    if (uri.rawUserInfo != null) return null
    if (uri.port != -1) return null
    val host = uri.host?.lowercase() ?: return null
    if (host != "www.literotica.com" && host != "literotica.com") return null
    if (uri.rawQuery != null || uri.rawFragment != null) return null
    val path = uri.rawPath ?: return null
    return SHARED_STORY_PATH.matchEntire(path)?.groupValues?.get(1)
}

internal fun shouldIgnoreSharedOpen(
    slug: String,
    activeSlug: String?,
    readerWorkId: String?,
    selectedWorkId: String?,
): Boolean {
    val workId = "lit:$slug"
    return activeSlug == slug || readerWorkId == workId || selectedWorkId == workId
}
