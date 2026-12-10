package com.litapp.data

import java.net.URI

/** Source metadata only. The media itself is never fetched by this model. */
data class AttachmentCandidate(
    val workId: String,
    val mediaId: String,
    val sourceOrder: Int,
    val originalUrl: String,
    val finalUrl: String,
    val mimeType: String,
    val declaredWidth: Int,
    val declaredHeight: Int,
    val encodedBytes: Long,
    val role: AttachmentRole,
    val attribution: String,
)

enum class AttachmentRole { WORK_ATTACHMENT, BANNER, AVATAR, RELATED_WORK, AD, TRACKER }

data class EligibleAttachment(
    val workId: String,
    val mediaId: String,
    val sourceOrder: Int,
    val thumbnailPath: String,
    val fullSizePath: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val attribution: String,
    val sourceOrigin: String,
)

data class AttachmentEligibility(
    val categoryVerifiedIllustrated: Boolean,
    val imagePreferenceEnabled: Boolean,
    val targetWorkId: String,
    val approvedHosts: Set<String>,
    val maxEncodedBytes: Long = 8L * 1024 * 1024,
    val maxDecodedPixels: Long = 16L * 1024 * 1024,
) {
    fun firstEligible(candidates: List<AttachmentCandidate>): AttachmentCandidate? {
        if (!categoryVerifiedIllustrated || !imagePreferenceEnabled) return null
        return candidates.sortedBy { it.sourceOrder }.firstOrNull(::isEligible)
    }

    fun isEligible(candidate: AttachmentCandidate): Boolean {
        if (!categoryVerifiedIllustrated || !imagePreferenceEnabled) return false
        if (candidate.workId != targetWorkId || candidate.role != AttachmentRole.WORK_ATTACHMENT) return false
        if (candidate.mediaId.isBlank() || candidate.attribution.isBlank()) return false
        if (candidate.sourceOrder < 0 || candidate.encodedBytes !in 1..maxEncodedBytes) return false
        if (candidate.mimeType.lowercase() !in ALLOWED_MIME_TYPES) return false
        if (candidate.declaredWidth <= 0 || candidate.declaredHeight <= 0) return false
        if (candidate.declaredWidth.toLong() * candidate.declaredHeight.toLong() > maxDecodedPixels) return false
        return approvedOrigin(candidate.originalUrl) != null && approvedOrigin(candidate.finalUrl) != null
    }

    /** Network preference gates acquisition only, not reuse of an already cached attachment. */
    fun canAcquire(candidate: AttachmentCandidate, networkAllowed: Boolean): Boolean =
        networkAllowed && isEligible(candidate)

    private fun approvedOrigin(url: String): String? = runCatching {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()?.trimEnd('.')
        if (scheme != "https" || host == null || uri.rawUserInfo != null || uri.rawFragment != null ||
            uri.port !in listOf(-1, 443) || approvedHosts.none { it.trimEnd('.').equals(host, ignoreCase = true) }) null
        else host
    }.getOrNull()

    private companion object {
        val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp")
    }
}

/** Deterministic positive fixture; fictional work/artist and wholly synthetic artwork. */
object FixtureAttachment {
    const val WORK_ID = "work:55"
    const val MEDIA_ID = "fixture-quiet-map"
    const val THUMBNAIL_PATH = "attachments/quiet-map-thumb.png"
    const val FULL_SIZE_PATH = "attachments/quiet-map-full.png"
    const val MIME_TYPE = "image/png"
    const val ATTRIBUTION = "Illustration by Nora Field · Sample work attachment"
    const val SOURCE_URL = "https://media.example.test/works/fixture-illustrated-map/quiet-map.png"
    const val WIDTH = 960
    const val HEIGHT = 640

    fun candidate(sourceOrder: Int = 0) = AttachmentCandidate(
        workId = WORK_ID,
        mediaId = MEDIA_ID,
        sourceOrder = sourceOrder,
        originalUrl = SOURCE_URL,
        finalUrl = SOURCE_URL,
        mimeType = MIME_TYPE,
        declaredWidth = WIDTH,
        declaredHeight = HEIGHT,
        encodedBytes = 128 * 1024,
        role = AttachmentRole.WORK_ATTACHMENT,
        attribution = ATTRIBUTION,
    )

    fun eligible(): EligibleAttachment = EligibleAttachment(
        workId = WORK_ID,
        mediaId = MEDIA_ID,
        sourceOrder = 0,
        thumbnailPath = THUMBNAIL_PATH,
        fullSizePath = FULL_SIZE_PATH,
        mimeType = MIME_TYPE,
        width = WIDTH,
        height = HEIGHT,
        attribution = ATTRIBUTION,
        sourceOrigin = "https://media.example.test",
    )
}
