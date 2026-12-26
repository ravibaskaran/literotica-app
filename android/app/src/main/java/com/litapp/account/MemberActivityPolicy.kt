package com.litapp.account

import com.litapp.core.LiveActivityRow
import com.litapp.core.LiveSeriesInfo
import com.litapp.core.LiveSubmission
import com.litapp.core.confirmedSeriesPartNumber
import com.litapp.core.effectiveSeriesInfo
import com.litapp.core.hasConfirmedSeriesOrder
import com.litapp.core.seriesProgress
import com.litapp.core.seriesWorkId
import com.litapp.data.ReadingStatus
import java.util.Locale

// P6-05.1: honest activity pagination over published-story events.

data class FeedEvent(
    val id: String,
    val timestampSec: Long,
    val actorName: String,
    val workId: String,
    val submissionId: Int,
    val title: String,
    val authorName: String,
    val seriesId: Int? = null,
)

data class ActivityFeedPage(
    val events: List<FeedEvent>,
    val nextCursor: String?,
    val rawCount: Int,
    val hasSupportedEvents: Boolean = events.isNotEmpty(),
)

data class ActivityFeedState(
    val events: List<FeedEvent> = emptyList(),
    val cursor: String? = null,
    val seenCursors: Set<String> = emptySet(),
    val exhausted: Boolean = false,
    val lastPageHadSupportedEvents: Boolean = false,
    val exhaustedLoop: Boolean = false,
)

internal fun feedEventFrom(row: LiveActivityRow): FeedEvent = FeedEvent(
    id = row.id,
    timestampSec = row.timestampSec,
    actorName = row.actorName,
    workId = row.submission.workId,
    submissionId = row.submission.id,
    title = row.submission.title,
    authorName = row.submission.authorName,
    seriesId = row.submission.series?.id,
)

/**
 * Merge one page without dropping prior events. The cursor advances only through
 * [ActivityFeedPage.nextCursor]; a page with raw events but no supported ones keeps
 * the cursor so the user may continue explicitly. A repeated cursor stops the loop.
 */
internal fun mergeActivityPage(
    state: ActivityFeedState,
    page: ActivityFeedPage,
    dedupeKey: (FeedEvent) -> Any = { it.id },
): ActivityFeedState {
    val seenKeys = mutableSetOf<Any>()
    val merged = ArrayList<FeedEvent>(state.events.size + page.events.size)
    state.events.forEach { event ->
        if (seenKeys.add(dedupeKey(event))) merged += event
    }
    page.events.forEach { event ->
        if (seenKeys.add(dedupeKey(event))) merged += event
    }
    val currentCursor = state.cursor
    val priorSeen = if (currentCursor != null && currentCursor !in state.seenCursors) {
        state.seenCursors + currentCursor
    } else {
        state.seenCursors
    }
    val requestedNext = page.nextCursor?.trim()?.takeIf { it.isNotEmpty() }
    val cursorLoop = requestedNext != null && requestedNext in priorSeen
    val rawCount = page.rawCount.coerceAtLeast(0)
    val endOfFeed = rawCount == 0 || requestedNext == null
    val exhausted = state.exhausted || endOfFeed || cursorLoop
    val cursor = if (exhausted) null else requestedNext
    val seenCursors = if (cursor != null && cursor !in priorSeen) priorSeen + cursor else priorSeen
    return state.copy(
        events = merged,
        cursor = cursor,
        seenCursors = seenCursors,
        exhausted = exhausted,
        lastPageHadSupportedEvents = page.hasSupportedEvents,
        exhaustedLoop = state.exhaustedLoop || cursorLoop,
    )
}

internal fun shouldOfferLoadMore(state: ActivityFeedState): Boolean =
    !state.exhausted && state.cursor?.isNotBlank() == true

internal fun activityEmptyMessage(state: ActivityFeedState, filteredOut: Boolean = false): String? = when {
    filteredOut -> "No published stories match this filter"
    state.events.isEmpty() && state.exhausted -> "No published stories activity"
    state.events.isEmpty() -> "No published stories on this page"
    !state.lastPageHadSupportedEvents -> "No published stories on this page"
    else -> null
}

// P6-05.3: bounded, device-only, per-account seen markers. Never serialize these
// values or include them in backups (SEEN_MARKERS_INCLUDED_IN_BACKUP is false).

const val SEEN_MARKER_MAX_BOUND = 200
const val SEEN_MARKERS_INCLUDED_IN_BACKUP = false
const val SEEN_MARKERS_DEVICE_ONLY_EXPLANATION =
    "New indicators are stored only on this device for this account. They are not saved to your " +
        "Literotica account, synced to other devices or included in backups."

data class SeenMarkerSnapshot(
    val accountUserId: Long,
    val seenIds: Set<String>,
    val hasBaseline: Boolean = seenIds.isNotEmpty(),
)

/** Keep distinct, trimmed ids in input order (newest last), bounded to the latest [maxBound]. */
internal fun sanitizeSeenIds(ids: Iterable<String>, maxBound: Int = SEEN_MARKER_MAX_BOUND): Set<String> {
    if (maxBound <= 0) return emptySet()
    val ordered = LinkedHashSet<String>()
    ids.forEach { raw ->
        val id = raw.trim()
        if (id.isNotEmpty()) {
            ordered.remove(id)
            ordered.add(id)
        }
    }
    if (ordered.size <= maxBound) return ordered
    return ordered.drop(ordered.size - maxBound).toCollection(LinkedHashSet<String>())
}

/** Seeds the first-load baseline without producing historical alerts. */
internal fun initializeSeenBaseline(
    accountUserId: Long,
    events: List<FeedEvent>,
    maxBound: Int = SEEN_MARKER_MAX_BOUND,
): SeenMarkerSnapshot = SeenMarkerSnapshot(
    accountUserId = accountUserId,
    seenIds = sanitizeSeenIds(events.map { it.id }, maxBound),
    hasBaseline = true,
)

internal fun newEventIds(
    events: List<FeedEvent>,
    seenIds: Set<String>,
    hasBaseline: Boolean = seenIds.isNotEmpty(),
): Set<String> {
    if (!hasBaseline) return emptySet()
    val seen = sanitizeSeenIds(seenIds)
    val out = LinkedHashSet<String>()
    events.forEach { event ->
        val id = event.id.trim()
        if (id.isNotEmpty() && id !in seen) out.add(id)
    }
    return out
}

internal fun newEventIds(events: List<FeedEvent>, markers: SeenMarkerSnapshot?): Set<String> =
    if (markers == null) emptySet() else newEventIds(events, markers.seenIds, markers.hasBaseline)

internal fun applyDeliberateOpen(
    markers: SeenMarkerSnapshot,
    eventId: String,
    maxBound: Int = SEEN_MARKER_MAX_BOUND,
): SeenMarkerSnapshot {
    val id = eventId.trim()
    if (id.isEmpty()) return markers
    val updated = LinkedHashSet<String>(markers.seenIds)
    updated.remove(id)
    updated.add(id)
    return markers.copy(
        seenIds = sanitizeSeenIds(updated, maxBound),
        hasBaseline = markers.hasBaseline,
    )
}

/** Logout clears markers, including the baseline, so a later sign-in starts silent. */
/** Archive pages never compute New badges; Current pages do when a baseline exists. */
internal fun memberActivityNewIdsForPage(
    archived: Boolean,
    currentHasBaseline: Boolean,
    mergedEvents: List<FeedEvent>,
    current: SeenMarkerSnapshot,
): Set<String> = if (archived || !currentHasBaseline) emptySet() else newEventIds(mergedEvents, current)

internal fun resetForLogout(markers: SeenMarkerSnapshot): SeenMarkerSnapshot =
    markers.copy(seenIds = emptySet(), hasBaseline = false)

internal fun isolateOnSwitch(markers: SeenMarkerSnapshot, newUserId: Long): SeenMarkerSnapshot =
    if (markers.accountUserId == newUserId) {
        markers
    } else {
        SeenMarkerSnapshot(accountUserId = newUserId, seenIds = emptySet(), hasBaseline = false)
    }

interface SeenMarkerStore {
    fun load(accountUserId: Long): SeenMarkerSnapshot?
    fun save(snapshot: SeenMarkerSnapshot)
    fun clear()
}

class InMemorySeenMarkerStore : SeenMarkerStore {
    private var current: SeenMarkerSnapshot? = null

    override fun load(accountUserId: Long): SeenMarkerSnapshot? =
        current?.takeIf { it.accountUserId == accountUserId }

    override fun save(snapshot: SeenMarkerSnapshot) {
        current = snapshot
    }

    override fun clear() {
        current = null
    }
}

// P6-05.5: activity publication updates linked to the existing series views.

data class SeriesUpdateLink(
    val workId: String,
    val seriesId: Int,
    val partNumber: Int?,
    val partCount: Int,
    val confirmedOrder: Boolean,
    val nextUnreadWorkId: String?,
    val nextUnreadPartNumber: Int?,
    val label: String,
)

internal const val SERIES_ORDER_UNAVAILABLE_LABEL = "Series order unavailable"

private fun isSupportedSeriesSubmission(submission: LiveSubmission): Boolean {
    val type = submission.type.trim().lowercase(Locale.US)
    return type.isEmpty() || type == "story"
}

private fun normalizedSeries(series: LiveSeriesInfo): LiveSeriesInfo {
    val order = series.order.filter { it > 0 }.distinct()
    val items = series.items
        .filter { it.id > 0 && it.slug.trim().isNotEmpty() }
        .distinctBy { it.id }
        .distinctBy { "lit:${it.slug.trim().trim('/')}" }
    return series.copy(order = order, items = items)
}

internal fun activitySeriesLink(
    submission: LiveSubmission,
    readingStatusForWork: (String) -> ReadingStatus,
    seriesInfo: LiveSeriesInfo? = null,
): SeriesUpdateLink? {
    val submissionSeries = submission.series ?: return null
    if (submissionSeries.id <= 0) return null
    if (!isSupportedSeriesSubmission(submission)) return null
    val slug = submission.slug.trim().trim('/')
    if (slug.isEmpty() || submission.id <= 0) return null
    val workId = "lit:$slug"
    val cached = seriesInfo?.takeIf { it.id == submissionSeries.id }
    val merged = if (cached != null) effectiveSeriesInfo(submissionSeries, cached) else submissionSeries
    val series = normalizedSeries(merged)
    val partNumber = confirmedSeriesPartNumber(series, submission.id)
    if (partNumber == null || !hasConfirmedSeriesOrder(series)) {
        return SeriesUpdateLink(
            workId = workId,
            seriesId = series.id,
            partNumber = null,
            partCount = 0,
            confirmedOrder = false,
            nextUnreadWorkId = null,
            nextUnreadPartNumber = null,
            label = SERIES_ORDER_UNAVAILABLE_LABEL,
        )
    }
    val progress = seriesProgress(series, readingStatusForWork, currentId = submission.id)
    val nextItem = progress.nextUnread
    val nextWorkId = nextItem?.let { seriesWorkId(it) }?.takeIf { it != workId }
    val nextPartNumber = if (nextWorkId != null) progress.nextUnreadPartNumber else null
    return SeriesUpdateLink(
        workId = workId,
        seriesId = series.id,
        partNumber = partNumber,
        partCount = series.order.size,
        confirmedOrder = true,
        nextUnreadWorkId = nextWorkId,
        nextUnreadPartNumber = nextPartNumber,
        label = "Part $partNumber of ${series.order.size}",
    )
}

// P6-06.4: shared work identity and deduplicated queue ids.

internal fun canonicalWorkId(raw: String): String? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("lit:")) return null
    val slug = trimmed.removePrefix("lit:").trim().trim('/')
    return if (slug.isEmpty()) null else "lit:$slug"
}

internal fun matchedReadingStatus(
    workId: String,
    readingStatusForWork: (String) -> ReadingStatus,
    localStatusFallback: ReadingStatus = ReadingStatus.Unread,
): ReadingStatus {
    val canonical = canonicalWorkId(workId) ?: return localStatusFallback
    return readingStatusForWork(canonical)
}

// MX-02: bounded, session-only scroll anchors for Current/Archive and parent lists.

internal data class MemberScrollAnchor(
    val index: Int = 0,
    val offset: Int = 0,
) {
    val normalized: MemberScrollAnchor
        get() = MemberScrollAnchor(index.coerceAtLeast(0), offset.coerceAtLeast(0))
}

internal data class MemberActivityScrollAnchors(
    val current: MemberScrollAnchor = MemberScrollAnchor(),
    val archive: MemberScrollAnchor = MemberScrollAnchor(),
) {
    fun forArchive(archived: Boolean): MemberScrollAnchor =
        (if (archived) archive else current).normalized

    fun saved(archived: Boolean, index: Int, offset: Int): MemberActivityScrollAnchors {
        val anchor = MemberScrollAnchor(index, offset).normalized
        return if (archived) copy(archive = anchor) else copy(current = anchor)
    }

    fun reset(): MemberActivityScrollAnchors = MemberActivityScrollAnchors()
}

/**
 * Restores an anchor only after matching content is loaded. A far-out index means the
 * feed no longer has that content, so the safe reset is to the top; null means wait or
 * no restore is needed.
 */
internal fun memberActivityAnchorToRestore(
    anchor: MemberScrollAnchor,
    rowCount: Int,
    loaded: Boolean,
    loading: Boolean,
): MemberScrollAnchor? {
    if (!loaded || loading || rowCount <= 0) return null
    val safe = anchor.normalized
    if (safe.index == 0 && safe.offset == 0) return null
    return if (safe.index > rowCount + 6) MemberScrollAnchor() else safe
}
