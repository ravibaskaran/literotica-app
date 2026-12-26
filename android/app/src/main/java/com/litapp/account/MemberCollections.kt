package com.litapp.account

import com.litapp.core.LiveUserList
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
    /** Custom list with valid slug but missing/unknown media type: resolve once through list detail. */
    val requiresDetailResolution: Boolean = false,
) {
    /** A valid custom list may be opened natively to resolve its contents; unsupported media stays external. */
    val canOpenNativeList: Boolean get() = supportedForNativeRead || requiresDetailResolution
}

/** Raw list index entry without any private payload beyond what existing reads already expose. */
internal data class RawMemberList(
    val id: Int,
    val urlName: String? = null,
    val submissionType: String? = null,
    val privacyRaw: Any? = null,
    val title: String? = null,
)

/**
 * LEAN-01: single LiveUserList -> RawMemberList mapping shared by AppState and UI.
 * The raw media type is preserved; an unknown privacy value stays unknown unless the
 * legacy isPrivate flag explicitly confirms private.
 */
internal fun LiveUserList.toRawMemberList(): RawMemberList = RawMemberList(
    id = id,
    urlName = urlName,
    submissionType = submissionType,
    privacyRaw = privacyRaw ?: if (isPrivate) "1" else null,
    title = title,
)

private const val FAVORITE_STORIES_URL_NAME = "favorite-stories"
private const val READ_LATER_URL_NAME = "read-later"

private val NATIVE_READABLE_COLLECTION_KINDS: Set<MemberCollectionKind> = setOf(
    MemberCollectionKind.FavoriteStories,
    MemberCollectionKind.ReadLater,
    MemberCollectionKind.CustomStoryList,
)

private val STORY_SUBMISSION_TYPES: Set<String> = setOf("story", "stories")
private val NON_STORY_SUBMISSION_TYPES: Set<String> = setOf(
    "poem", "poems", "audio", "original_audio", "illustra", "illustration", "illustrations",
    "artwork", "art", "image", "images", "picture", "pictures", "sg", "story_game", "story_games",
    "game", "games", "comic", "comics",
)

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

internal enum class SubmissionMedia { Story, NonStory, Unknown }

internal fun classifySubmissionMedia(submissionType: String?): SubmissionMedia {
    val normalized = submissionType?.trim()?.lowercase(Locale.US).orEmpty()
    if (normalized.isEmpty() || normalized == "null") return SubmissionMedia.Unknown
    return when (normalized) {
        in STORY_SUBMISSION_TYPES -> SubmissionMedia.Story
        in NON_STORY_SUBMISSION_TYPES -> SubmissionMedia.NonStory
        else -> SubmissionMedia.Unknown
    }
}

private val MEMBER_LIST_SLUG = Regex("^[a-z0-9._-]+$")

internal fun normalizeMemberListSlug(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return ""
    val slug = trimmed.trim('/').lowercase(Locale.US)
    if (slug == "." || slug == ".." || slug.contains("..")) return ""
    return if (slug.isNotEmpty() && MEMBER_LIST_SLUG.matches(slug)) slug else ""
}

private fun normalizeUrlName(raw: String?): String = normalizeMemberListSlug(raw)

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

private fun explanationFor(kind: MemberCollectionKind, privacy: ListPrivacy, unresolved: Boolean): String = when (kind) {
    MemberCollectionKind.FavoriteStories -> "Favorite Stories (${privacyWord(privacy)})"
    MemberCollectionKind.ReadLater -> "Read Later (${privacyWord(privacy)})"
    MemberCollectionKind.CustomStoryList ->
        if (unresolved) "Check this list's contents." else "Story list (${privacyWord(privacy)})"
    MemberCollectionKind.UnsupportedMedia -> "Other media · opens on literotica.com"
    MemberCollectionKind.Unknown -> "Can't open in LitApp · open Reading Lists on literotica.com"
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
    val validId = id > 0
    val knownStableCollection = normalizedUrl == FAVORITE_STORIES_URL_NAME ||
        normalizedUrl == READ_LATER_URL_NAME
    val kind = when {
        media == SubmissionMedia.NonStory -> MemberCollectionKind.UnsupportedMedia
        normalizedUrl == FAVORITE_STORIES_URL_NAME && validId -> MemberCollectionKind.FavoriteStories
        normalizedUrl == READ_LATER_URL_NAME && validId -> MemberCollectionKind.ReadLater
        media == SubmissionMedia.Story && normalizedUrl.isNotEmpty() && validId -> MemberCollectionKind.CustomStoryList
        media == SubmissionMedia.Unknown && normalizedUrl.isNotEmpty() && validId -> MemberCollectionKind.CustomStoryList
        else -> MemberCollectionKind.Unknown
    }
    val unresolved = kind == MemberCollectionKind.CustomStoryList && media == SubmissionMedia.Unknown
    val mediaKnownStory = media == SubmissionMedia.Story || knownStableCollection
    val supported = kind in NATIVE_READABLE_COLLECTION_KINDS &&
        normalizedUrl.isNotEmpty() && validId && mediaKnownStory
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
        explanation = explanationFor(kind, privacy, unresolved),
        requiresDetailResolution = unresolved,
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

internal fun memberCollectionKindLabel(kind: MemberCollectionKind): String = displayLabelFor(kind)

/** Keep first occurrence of each stable positive list id; non-positive ids are never collapsed. */
internal fun dedupeMemberListsById(lists: List<RawMemberList>): List<RawMemberList> {
    val seen = mutableSetOf<Int>()
    return lists.filter { list -> list.id <= 0 || seen.add(list.id) }
}

/** Local list-index filter: matches title or type labels, case-insensitively. */
internal fun memberListQueryMatches(
    query: String,
    title: String,
    typeLabels: List<String>,
): Boolean {
    val needle = query.trim().lowercase(Locale.US)
    if (needle.isEmpty()) return true
    if (title.trim().lowercase(Locale.US).contains(needle)) return true
    return typeLabels.any { label -> label.trim().lowercase(Locale.US).contains(needle) }
}

private fun rawMemberListTypeLabels(list: RawMemberList): List<String> {
    val info = classifyMemberList(list)
    return buildList {
        add(info.displayLabel)
        list.submissionType?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
    }
}

internal fun collectionShortcutMatchesQuery(
    query: String,
    title: String,
    kind: MemberCollectionKind,
): Boolean = memberListQueryMatches(
    query = query,
    title = title,
    typeLabels = listOf(memberCollectionKindLabel(kind), "story"),
)

/**
 * Filter the loaded list index locally by title/type. Shortcut lists are excluded by
 * their stable id so they are never rendered twice; duplicate ids are collapsed first.
 */
internal fun filterMemberListIndex(
    lists: List<RawMemberList>,
    query: String,
    excludeIds: Set<Int> = emptySet(),
): List<RawMemberList> = dedupeMemberListsById(lists).filter { list ->
    list.id !in excludeIds && memberListQueryMatches(query, list.title.orEmpty(), rawMemberListTypeLabels(list))
}

internal enum class MemberListIndexState {
    Loading,
    LoadedResults,
    Empty,
    NoMatch,
    Interrupted,
    Restricted,
    ChallengeRequired,
    RetryRequired,
    NotLoaded,
}

/** Distinct list-index states so loading, failure, denial and no-match never look empty. */
internal fun memberListIndexState(
    totalListCount: Int,
    visibleListCount: Int,
    hasMatchingShortcut: Boolean,
    query: String,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    challengeUrl: String?,
    interrupted: Boolean = false,
    restricted: Boolean = false,
): MemberListIndexState = when {
    loading -> MemberListIndexState.Loading
    challengeUrl != null -> MemberListIndexState.ChallengeRequired
    restricted -> MemberListIndexState.Restricted
    interrupted -> MemberListIndexState.Interrupted
    error != null -> MemberListIndexState.RetryRequired
    !loaded -> MemberListIndexState.NotLoaded
    totalListCount == 0 -> MemberListIndexState.Empty
    visibleListCount == 0 && !hasMatchingShortcut ->
        if (query.isNotBlank()) MemberListIndexState.NoMatch else MemberListIndexState.Empty
    else -> MemberListIndexState.LoadedResults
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
    val found = findMemberCollection(kind, dedupeMemberListsById(lists))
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

/**
 * Merges verified detail metadata without blanking existing fields. A detail response for a
 * filtered/paged query may carry a query-scoped count, so the parent index count is updated
 * only for an unfiltered read and only when the server supplied an explicit valid count.
 */
internal fun mergeMemberListMetadata(
    existing: LiveUserList,
    returned: LiveUserList,
    query: String,
): LiveUserList {
    val countFromResponse = query.isBlank()
    val count = if (countFromResponse && returned.storiesCountKnown) {
        returned.storiesCount
    } else {
        existing.storiesCount
    }
    val countKnown = if (countFromResponse) {
        returned.storiesCountKnown || existing.storiesCountKnown
    } else {
        existing.storiesCountKnown
    }
    return existing.copy(
        id = returned.id.takeIf { it > 0 } ?: existing.id,
        title = returned.title.ifBlank { existing.title },
        urlName = returned.urlName.ifBlank { existing.urlName },
        description = returned.description.ifBlank { existing.description },
        storiesCount = count,
        storiesCountKnown = countKnown,
        isPrivate = returned.privacyRaw?.let { returned.isPrivate } ?: existing.isPrivate,
        submissionType = returned.submissionType.ifBlank { existing.submissionType },
        privacyRaw = returned.privacyRaw ?: existing.privacyRaw,
    )
}

internal fun memberListEmptyMessage(
    query: String,
    unsupportedCount: Int,
    invalidCount: Int,
): String = when {
    invalidCount > 0 -> "Some entries couldn't be read."
    unsupportedCount > 0 -> "No supported stories on this page."
    query.isNotBlank() -> "No matching stories in this list. Try a different filter."
    else -> "This list has no stories on this page."
}

internal fun memberListEmptyNeedsRetry(invalidCount: Int): Boolean = invalidCount > 0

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
