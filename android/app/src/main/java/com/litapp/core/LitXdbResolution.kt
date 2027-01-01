package com.litapp.core

import com.litapp.data.LitXdbSearchItem
import com.litapp.data.Work

private const val LITXDB_MAX_TITLE_CHARS = 500
private const val LITXDB_MAX_AUTHOR_CHARS = 200

internal enum class LitxdbRejectReason {
    HostedOnly,
    Gone,
    MalformedOrLookalikeUrl,
    SlugMismatch,
    MissingFields,
    InvalidMetadata,
}

internal sealed interface LitxdbItemResolution {
    data class Resolved(
        val work: Work,
        val slug: String,
        val description: String,
        val item: LitXdbSearchItem,
    ) : LitxdbItemResolution

    data class Rejected(val reason: LitxdbRejectReason) : LitxdbItemResolution
}

internal data class LitxdbResolvedPage(
    val works: List<Work>,
    val resolved: List<LitxdbItemResolution.Resolved>,
    val rejectedCount: Int,
    val duplicateCount: Int,
    val rejectedReasons: Map<LitxdbRejectReason, Int> = emptyMap(),
)

/**
 * Validates one LitXDB row against its canonical official HTTPS `/s/` link and
 * exact slug. Never builds a link from a slug or title, and never grants hosted,
 * archive, Reader, Listen or download eligibility on its own.
 */
internal fun resolveLitxdbItem(item: LitXdbSearchItem): LitxdbItemResolution {
    if (item.hosted) return LitxdbItemResolution.Rejected(LitxdbRejectReason.HostedOnly)
    if (item.gone) return LitxdbItemResolution.Rejected(LitxdbRejectReason.Gone)

    val title = item.title.trim()
    val author = item.author.trim()
    if (title.isEmpty() || author.isEmpty() || item.slug.isBlank() || item.url.isBlank()) {
        return LitxdbItemResolution.Rejected(LitxdbRejectReason.MissingFields)
    }
    if (item.slug.any { it.isWhitespace() || it.isISOControl() }) {
        return LitxdbItemResolution.Rejected(LitxdbRejectReason.InvalidMetadata)
    }
    if (title.length > LITXDB_MAX_TITLE_CHARS ||
        author.length > LITXDB_MAX_AUTHOR_CHARS ||
        title.any { it.isISOControl() } ||
        author.any { it.isISOControl() }
    ) {
        return LitxdbItemResolution.Rejected(LitxdbRejectReason.InvalidMetadata)
    }
    if (item.url.any { it.isWhitespace() || it.isISOControl() }) {
        return LitxdbItemResolution.Rejected(LitxdbRejectReason.MalformedOrLookalikeUrl)
    }
    val parsedSlug = parseSharedStorySlug(item.url)
        ?: return LitxdbItemResolution.Rejected(LitxdbRejectReason.MalformedOrLookalikeUrl)
    if (item.slug != parsedSlug) {
        return LitxdbItemResolution.Rejected(LitxdbRejectReason.SlugMismatch)
    }

    val work = Work(
        id = "lit:$parsedSlug",
        coverKey = "lit:$parsedSlug",
        title = title,
        author = author,
        category = item.category.trim().uppercase().ifEmpty { "Story" },
        contentType = "story",
        wordCount = item.wordCount?.takeIf { it > 0 }?.toLong() ?: 0L,
        blockCount = 0L,
        chapterCount = 1L,
        revisionId = 0L,
        tags = item.tags,
    )
    return LitxdbItemResolution.Resolved(
        work = work,
        slug = parsedSlug,
        description = item.description,
        item = item,
    )
}

/**
 * Resolves one result page in provider order. Rows are validated individually,
 * then deduplicated by canonical slug (first valid row wins). Rejected rows are
 * counted by reason and never enter [LitxdbResolvedPage.works].
 */
internal fun resolveLitxdbPage(items: List<LitXdbSearchItem>): LitxdbResolvedPage {
    val works = ArrayList<Work>()
    val resolved = ArrayList<LitxdbItemResolution.Resolved>()
    val seenSlugs = HashSet<String>()
    val reasons = LinkedHashMap<LitxdbRejectReason, Int>()
    var rejectedCount = 0
    var duplicateCount = 0
    for (item in items) {
        when (val result = resolveLitxdbItem(item)) {
            is LitxdbItemResolution.Rejected -> {
                rejectedCount++
                reasons[result.reason] = (reasons[result.reason] ?: 0) + 1
            }
            is LitxdbItemResolution.Resolved -> {
                if (seenSlugs.add(result.slug)) {
                    resolved.add(result)
                    works.add(result.work)
                } else {
                    duplicateCount++
                }
            }
        }
    }
    return LitxdbResolvedPage(
        works = works,
        resolved = resolved,
        rejectedCount = rejectedCount,
        duplicateCount = duplicateCount,
        rejectedReasons = reasons,
    )
}

/**
 * Explicit single-row selection policy: returns the official slug only for a
 * resolved row, otherwise null. Pure and single-item only; it never fetches and
 * must not be used to bulk-resolve or prefetch result pages.
 */
internal fun litxdbOfficialOpenSlug(item: LitXdbSearchItem): String? =
    (resolveLitxdbItem(item) as? LitxdbItemResolution.Resolved)?.slug
