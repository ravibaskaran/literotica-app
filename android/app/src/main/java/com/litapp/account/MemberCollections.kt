package com.litapp.account

import java.util.Locale

/** Website list visibility as reported; unknown values stay unknown. */
internal enum class ListPrivacy {
    Public,
    Private,
    Unknown,
}

/** Stable list kinds; classification never depends on localized titles. */
internal enum class MemberCollectionKind {
    FavoriteStories,
    ReadLater,
    CustomStoryList,
    UnsupportedMedia,
    Unknown,
}

internal data class MemberCollectionInfo(
    val kind: MemberCollectionKind,
    val privacy: ListPrivacy,
    val supportedForNativeRead: Boolean,
    val browserFallback: BrowserDestination,
    val displayLabel: String,
    val explanation: String,
)

/** Raw list index entry without any private payload beyond what existing reads already expose. */
internal data class RawMemberList(
    val id: Int,
    val urlName: String? = null,
    val submissionType: String? = null,
    val privacyRaw: Any? = null,
    val title: String? = null,
)

private const val FAVORITE_STORIES_URL_NAME = "favorite-stories"
private const val READ_LATER_URL_NAME = "read-later"

private val NATIVE_READABLE_COLLECTION_KINDS: Set<MemberCollectionKind> = setOf(
    MemberCollectionKind.FavoriteStories,
    MemberCollectionKind.ReadLater,
    MemberCollectionKind.CustomStoryList,
)

private val STORY_SUBMISSION_TYPES: Set<String> = setOf("story", "stories")

internal fun parseListPrivacy(privacyRaw: Any?): ListPrivacy = when (privacyRaw) {
    null -> ListPrivacy.Unknown
    is Boolean -> if (privacyRaw) ListPrivacy.Private else ListPrivacy.Public
    is Number -> when (privacyRaw.toInt()) {
        1 -> ListPrivacy.Private
        0 -> ListPrivacy.Public
        else -> ListPrivacy.Unknown
    }
    is String -> when (privacyRaw.trim().lowercase(Locale.US)) {
        "1", "true", "private" -> ListPrivacy.Private
        "0", "false", "public" -> ListPrivacy.Public
        else -> ListPrivacy.Unknown
    }
    else -> ListPrivacy.Unknown
}

private enum class SubmissionMedia { Story, NonStory, Unknown }

private fun classifySubmissionMedia(submissionType: String?): SubmissionMedia {
    val normalized = submissionType?.trim()?.lowercase(Locale.US).orEmpty()
    if (normalized.isEmpty() || normalized == "null") return SubmissionMedia.Unknown
    return if (normalized in STORY_SUBMISSION_TYPES) SubmissionMedia.Story else SubmissionMedia.NonStory
}

private fun normalizeUrlName(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return ""
    return trimmed.trim('/').lowercase(Locale.US)
}

private fun displayLabelFor(kind: MemberCollectionKind): String = when (kind) {
    MemberCollectionKind.FavoriteStories -> "Favorite Stories"
    MemberCollectionKind.ReadLater -> "Read Later"
    MemberCollectionKind.CustomStoryList -> "Story list"
    MemberCollectionKind.UnsupportedMedia -> "Other media collection"
    MemberCollectionKind.Unknown -> "Unrecognized list"
}

private fun privacyWord(privacy: ListPrivacy): String = when (privacy) {
    ListPrivacy.Public -> "public"
    ListPrivacy.Private -> "private"
    ListPrivacy.Unknown -> "visibility unknown"
}

private fun explanationFor(kind: MemberCollectionKind, privacy: ListPrivacy): String = when (kind) {
    MemberCollectionKind.FavoriteStories ->
        "Website Favorite Stories (${privacyWord(privacy)}), separate from local Library saves; " +
            "nothing is copied automatically. Add or remove favorites on the website."
    MemberCollectionKind.ReadLater ->
        "Website Read Later (${privacyWord(privacy)}), separate from the local reading queue and downloads; " +
            "nothing is copied or downloaded automatically. Manage Read Later on the website."
    MemberCollectionKind.CustomStoryList ->
        "Website story list (${privacyWord(privacy)}), read-only here; membership and privacy changes " +
            "stay on the website."
    MemberCollectionKind.UnsupportedMedia ->
        "Website collection for non-story media (${privacyWord(privacy)}); not available natively, " +
            "so open it on the website."
    MemberCollectionKind.Unknown ->
        "Website list could not be classified from its stable type (${privacyWord(privacy)}); " +
            "no native read is attempted, so open reading lists on the website."
}

/**
 * Classifies a website reading list by stable urlName and media type only. Titles are
 * accepted for callers but never used to infer kind, so renamed or localized lists keep
 * the same classification.
 */
@Suppress("UNUSED_PARAMETER")
internal fun classifyMemberList(
    id: Int,
    urlName: String?,
    submissionType: String?,
    privacyRaw: Any?,
    title: String? = null,
): MemberCollectionInfo {
    val normalizedUrl = normalizeUrlName(urlName)
    val media = classifySubmissionMedia(submissionType)
    val privacy = parseListPrivacy(privacyRaw)
    val kind = when {
        media == SubmissionMedia.NonStory -> MemberCollectionKind.UnsupportedMedia
        normalizedUrl == FAVORITE_STORIES_URL_NAME -> MemberCollectionKind.FavoriteStories
        normalizedUrl == READ_LATER_URL_NAME -> MemberCollectionKind.ReadLater
        normalizedUrl.isNotEmpty() -> MemberCollectionKind.CustomStoryList
        media == SubmissionMedia.Story -> MemberCollectionKind.CustomStoryList
        else -> MemberCollectionKind.Unknown
    }
    val supported = kind in NATIVE_READABLE_COLLECTION_KINDS && normalizedUrl.isNotEmpty()
    val fallback = when (kind) {
        MemberCollectionKind.FavoriteStories -> BrowserDestination.FavoriteStories
        MemberCollectionKind.CustomStoryList,
        MemberCollectionKind.UnsupportedMedia,
        MemberCollectionKind.ReadLater,
        MemberCollectionKind.Unknown,
        -> BrowserDestination.Lists
    }
    return MemberCollectionInfo(
        kind = kind,
        privacy = privacy,
        supportedForNativeRead = supported,
        browserFallback = fallback,
        displayLabel = displayLabelFor(kind),
        explanation = explanationFor(kind, privacy),
    )
}

internal fun classifyMemberList(list: RawMemberList): MemberCollectionInfo =
    classifyMemberList(list.id, list.urlName, list.submissionType, list.privacyRaw, list.title)

internal fun findFavoriteStories(lists: List<RawMemberList>): RawMemberList? =
    lists.firstOrNull { classifyMemberList(it).kind == MemberCollectionKind.FavoriteStories }

internal fun findReadLater(lists: List<RawMemberList>): RawMemberList? =
    lists.firstOrNull { classifyMemberList(it).kind == MemberCollectionKind.ReadLater }

internal fun findMemberCollection(
    kind: MemberCollectionKind,
    lists: List<RawMemberList>,
): RawMemberList? = when (kind) {
    MemberCollectionKind.FavoriteStories -> findFavoriteStories(lists)
    MemberCollectionKind.ReadLater -> findReadLater(lists)
    else -> lists.firstOrNull { classifyMemberList(it).kind == kind }
}

/** AC-03: resolve a pending Home shortcut only after a successful list index read. */
internal sealed interface MemberCollectionShortcutResolution {
    data object Pending : MemberCollectionShortcutResolution
    data class Found(val list: RawMemberList) : MemberCollectionShortcutResolution
    data object Missing : MemberCollectionShortcutResolution
}

internal fun resolveMemberCollectionShortcut(
    kind: MemberCollectionKind,
    lists: List<RawMemberList>,
    listsLoaded: Boolean,
    listsFailed: Boolean,
): MemberCollectionShortcutResolution {
    val found = findMemberCollection(kind, lists)
    return when {
        found != null -> MemberCollectionShortcutResolution.Found(found)
        listsLoaded && !listsFailed -> MemberCollectionShortcutResolution.Missing
        else -> MemberCollectionShortcutResolution.Pending
    }
}

// P6-04.3 page-local sorting helpers. Sorting never claims global list order.

enum class MemberListSort {
    DateAdded,
    TitleAZ,
    DatePublished,
}

internal data class SortableMemberItem(
    val workId: String,
    val title: String,
    val dateAddedEpochSec: Long? = null,
    val datePublishedEpochSec: Long? = null,
)

internal fun memberListSortLabel(sort: MemberListSort): String = when (sort) {
    MemberListSort.DateAdded -> "Date added (page order)"
    MemberListSort.TitleAZ -> "Title A-Z (this page)"
    MemberListSort.DatePublished -> "Date published (this page)"
}

private fun isUsableEpoch(value: Long?): Boolean = value != null && value > 0L

/** True only when this page has metadata for the sort; date sorts need at least one usable date. */
internal fun memberListSortAvailable(items: List<SortableMemberItem>, sort: MemberListSort): Boolean = when (sort) {
    MemberListSort.DateAdded -> items.any { isUsableEpoch(it.dateAddedEpochSec) }
    MemberListSort.TitleAZ -> true
    MemberListSort.DatePublished -> items.any { isUsableEpoch(it.datePublishedEpochSec) }
}

private fun compareDateDescThenKey(
    a: SortableMemberItem,
    b: SortableMemberItem,
    date: (SortableMemberItem) -> Long?,
    tieBreakKey: (SortableMemberItem) -> String,
): Int {
    val dateA = date(a)?.takeIf { it > 0L }
    val dateB = date(b)?.takeIf { it > 0L }
    when {
        dateA != null && dateB != null -> {
            val cmp = dateB.compareTo(dateA)
            if (cmp != 0) return cmp
        }
        dateA != null -> return -1
        dateB != null -> return 1
    }
    return tieBreakKey(a).compareTo(tieBreakKey(b))
}

internal fun sortMemberListPage(
    items: List<SortableMemberItem>,
    sort: MemberListSort,
    tieBreakKey: (SortableMemberItem) -> String = { it.workId },
): List<SortableMemberItem> = when (sort) {
    MemberListSort.DateAdded -> items.sortedWith { a, b ->
        compareDateDescThenKey(a, b, { it.dateAddedEpochSec }, tieBreakKey)
    }
    MemberListSort.TitleAZ -> items.sortedWith { a, b ->
        val cmp = a.title.trim().lowercase(Locale.US).compareTo(b.title.trim().lowercase(Locale.US))
        if (cmp != 0) cmp else tieBreakKey(a).compareTo(tieBreakKey(b))
    }
    MemberListSort.DatePublished -> items.sortedWith { a, b ->
        compareDateDescThenKey(a, b, { it.datePublishedEpochSec }, tieBreakKey)
    }
}

/** Query changes reset paging to page 1; whitespace-only edits keep the current page. */
internal fun resetPageOnQueryChange(previousQuery: String?, newQuery: String?, currentPage: Int): Int {
    val previous = previousQuery?.trim().orEmpty()
    val next = newQuery?.trim().orEmpty()
    return if (previous == next) currentPage else 1
}
