package com.litapp.account

import com.litapp.core.LiveActivityRow
import com.litapp.core.LiveSeriesInfo
import com.litapp.core.LiveSeriesItem
import com.litapp.core.LiveSubmission
import com.litapp.data.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberActivityPolicyTest {

    private fun event(
        id: String,
        submissionId: Int = id.hashCode(),
        workId: String = "lit:story-$id",
        seriesId: Int? = null,
    ) = FeedEvent(
        id = id,
        timestampSec = 1_700_000_000L,
        actorName = "Author",
        workId = workId,
        submissionId = submissionId,
        title = "Story $id",
        authorName = "Author",
        seriesId = seriesId,
    )

    private fun page(
        events: List<FeedEvent>,
        nextCursor: String?,
        rawCount: Int = events.size,
        hasSupportedEvents: Boolean = events.isNotEmpty(),
    ) = ActivityFeedPage(events, nextCursor, rawCount, hasSupportedEvents)

    private fun item(id: Int, slug: String = "part-$id") =
        LiveSeriesItem(id = id, title = "Part $id", slug = slug)

    private fun series(order: List<Int>, items: List<LiveSeriesItem>, id: Int = 7) = LiveSeriesInfo(
        id = id,
        title = "Trilogy",
        url = "trilogy",
        order = order,
        items = items,
    )

    private fun sampleSubmission(
        id: Int,
        slug: String = "part-$id",
        series: LiveSeriesInfo? = null,
        type: String = "story",
    ) = LiveSubmission(
        id = id,
        title = "Part $id",
        slug = slug,
        description = "",
        authorName = "Author",
        authorId = 1,
        categoryId = 26,
        categoryName = "Mature",
        wordsCount = 1000,
        rateAll = 0.0,
        downloadPermission = com.litapp.core.DownloadPermission.Denied,
        isHot = false,
        isNew = false,
        writersPick = false,
        contestWinner = false,
        tags = emptyList(),
        series = series,
        type = type,
    )

    private fun statuses(vararg pairs: Pair<Int, ReadingStatus>): (String) -> ReadingStatus {
        val map = pairs.associate { (id, status) -> "lit:part-$id" to status }
        return { workId -> map[workId] ?: ReadingStatus.Unread }
    }

    @Test
    fun currentAndArchivedPagesShareCursorRulesWithoutDroppingEvents() {
        val first = event("cur-1")
        val current = mergeActivityPage(ActivityFeedState(), page(listOf(first), "archive-cursor", rawCount = 1))
        assertEquals(listOf(first), current.events)
        assertEquals("archive-cursor", current.cursor)
        assertFalse(current.exhausted)
        assertTrue(current.lastPageHadSupportedEvents)
        assertTrue(shouldOfferLoadMore(current))

        val archived = mergeActivityPage(current, page(listOf(event("old-1")), null, rawCount = 1))
        assertEquals(listOf("cur-1", "old-1"), archived.events.map { it.id })
        assertTrue(archived.exhausted)
        assertNull(archived.cursor)
        assertFalse(shouldOfferLoadMore(archived))
    }

    @Test
    fun mixedEventsAndDuplicateIdsDedupeByStableIdentity() {
        val first = event("e1", submissionId = 11)
        val duplicateInPage = event("e1", submissionId = 11)
        val second = event("e2", submissionId = 22)
        val state = mergeActivityPage(
            ActivityFeedState(),
            page(listOf(first, duplicateInPage, second), "c1", rawCount = 5),
        )
        assertEquals(listOf("e1", "e2"), state.events.map { it.id })
        assertTrue(state.lastPageHadSupportedEvents)
        assertNull(activityEmptyMessage(state))

        val mergedAgain = mergeActivityPage(
            state,
            page(listOf(first, event("e3", submissionId = 33), event("e3", submissionId = 33)), "c2"),
        )
        assertEquals(listOf("e1", "e2", "e3"), mergedAgain.events.map { it.id })

        val bySubmission = mergeActivityPage(
            ActivityFeedState(),
            page(listOf(event("a", submissionId = 7), event("b", submissionId = 7)), "c1"),
            dedupeKey = { it.submissionId },
        )
        assertEquals(listOf("a"), bySubmission.events.map { it.id })
    }

    @Test
    fun emptySupportedPageWithRawEventsKeepsCursorAndOffersContinuation() {
        val state = mergeActivityPage(
            ActivityFeedState(),
            page(emptyList(), "c1", rawCount = 5, hasSupportedEvents = false),
        )
        assertFalse(state.exhausted)
        assertFalse(state.exhaustedLoop)
        assertEquals("c1", state.cursor)
        assertTrue(shouldOfferLoadMore(state))
        assertFalse(state.lastPageHadSupportedEvents)
        assertEquals("No published stories on this page", activityEmptyMessage(state))
    }

    @Test
    fun emptyRawPageAndMissingNextCursorEndFeedHonestly() {
        val emptyEnd = mergeActivityPage(
            ActivityFeedState(),
            page(emptyList(), null, rawCount = 0, hasSupportedEvents = false),
        )
        assertTrue(emptyEnd.exhausted)
        assertNull(emptyEnd.cursor)
        assertFalse(shouldOfferLoadMore(emptyEnd))
        assertEquals("No published stories activity", activityEmptyMessage(emptyEnd))

        val noCursor = mergeActivityPage(
            ActivityFeedState(),
            page(listOf(event("e1")), null, rawCount = 1),
        )
        assertTrue(noCursor.exhausted)
        assertNull(noCursor.cursor)
        assertFalse(shouldOfferLoadMore(noCursor))
        assertEquals(listOf("e1"), noCursor.events.map { it.id })
    }

    @Test
    fun cursorLoopStopsOnCurrentOrPreviouslySeenCursor() {
        val first = mergeActivityPage(ActivityFeedState(), page(listOf(event("e1")), "c1"))
        val loopCurrent = mergeActivityPage(first, page(listOf(event("e2")), "c1", rawCount = 1))
        assertTrue(loopCurrent.exhausted)
        assertTrue(loopCurrent.exhaustedLoop)
        assertNull(loopCurrent.cursor)
        assertFalse(shouldOfferLoadMore(loopCurrent))
        assertEquals(listOf("e1", "e2"), loopCurrent.events.map { it.id })

        val second = mergeActivityPage(first, page(emptyList(), "c2", rawCount = 2, hasSupportedEvents = false))
        assertFalse(second.exhausted)
        val loopSeen = mergeActivityPage(second, page(emptyList(), "c1", rawCount = 1, hasSupportedEvents = false))
        assertTrue(loopSeen.exhausted)
        assertTrue(loopSeen.exhaustedLoop)
        assertFalse(shouldOfferLoadMore(loopSeen))
        assertEquals(listOf("e1"), loopSeen.events.map { it.id })
    }

    @Test
    fun boundedContinuationKeepsPriorEventsAcrossEmptySupportedPages() {
        var state = mergeActivityPage(ActivityFeedState(), page(listOf(event("e1")), "c1", rawCount = 2))
        state = mergeActivityPage(state, page(emptyList(), "c2", rawCount = 4, hasSupportedEvents = false))
        assertTrue(shouldOfferLoadMore(state))
        assertEquals("No published stories on this page", activityEmptyMessage(state))
        state = mergeActivityPage(state, page(emptyList(), "c3", rawCount = 4, hasSupportedEvents = false))
        assertTrue(shouldOfferLoadMore(state))
        assertEquals("c3", state.cursor)
        assertEquals(listOf("e1"), state.events.map { it.id })

        state = mergeActivityPage(state, page(emptyList(), null, rawCount = 0, hasSupportedEvents = false))
        assertTrue(state.exhausted)
        assertFalse(shouldOfferLoadMore(state))
        assertEquals(listOf("e1"), state.events.map { it.id })
    }

    @Test
    fun localFilteredStateHasDistinctMessage() {
        assertEquals(
            "No published stories match this filter",
            activityEmptyMessage(ActivityFeedState(events = listOf(event("e1"))), filteredOut = true),
        )
        assertEquals(
            "No published stories match this filter",
            activityEmptyMessage(
                ActivityFeedState(exhausted = true),
                filteredOut = true,
            ),
        )
    }

    @Test
    fun feedEventFromRowCarriesStableWorkAndSeriesIdentity() {
        val info = series(listOf(11, 22), listOf(item(11), item(22)))
        val subm = sampleSubmission(22, slug = "part-22", series = info)
        val row = LiveActivityRow(id = "act-9", timestampSec = 123L, actorName = "Writer", submission = subm)
        val mapped = feedEventFrom(row)
        assertEquals("act-9", mapped.id)
        assertEquals(123L, mapped.timestampSec)
        assertEquals("Writer", mapped.actorName)
        assertEquals("lit:part-22", mapped.workId)
        assertEquals(22, mapped.submissionId)
        assertEquals("Part 22", mapped.title)
        assertEquals("Author", mapped.authorName)
        assertEquals(7, mapped.seriesId)
    }

    @Test
    fun firstRunAndUninitializedMarkersCreateNoHistoricalAlerts() {
        val events = listOf(event("e1"), event("e2"), event("e3"))
        assertTrue(newEventIds(events, emptySet()).isEmpty())
        assertTrue(newEventIds(events, null).isEmpty())
        val uninitialized = SeenMarkerSnapshot(42L, emptySet())
        assertFalse(uninitialized.hasBaseline)
        assertTrue(newEventIds(events, uninitialized).isEmpty())

        val baseline = initializeSeenBaseline(42L, events)
        assertTrue(baseline.hasBaseline)
        assertEquals(setOf("e1", "e2", "e3"), baseline.seenIds)
        assertTrue(newEventIds(events, baseline).isEmpty())
        assertEquals(setOf("e4"), newEventIds(events + event("e4"), baseline))
    }

    @Test
    fun deliberateOpenMarksSeenWhilePreloadReadDoesNotMutateMarkers() {
        val baseline = initializeSeenBaseline(42L, listOf(event("e1")))
        val loaded = listOf(event("e1"), event("e2"))
        assertEquals(setOf("e2"), newEventIds(loaded, baseline))
        assertEquals(setOf("e1"), baseline.seenIds)

        val opened = applyDeliberateOpen(baseline, "e2")
        assertEquals(setOf("e1", "e2"), opened.seenIds)
        assertTrue(newEventIds(loaded, opened).isEmpty())
        assertTrue(opened.hasBaseline)
        assertEquals(opened, applyDeliberateOpen(opened, "  "))
    }

    @Test
    fun seenIdsAreBoundedAndDeterministicKeepingMostRecent() {
        val ids = (1..250).map { "e$it" }
        val bounded = sanitizeSeenIds(ids, maxBound = 200)
        assertEquals(200, bounded.size)
        assertEquals("e51", bounded.first())
        assertEquals("e250", bounded.last())
        assertEquals(bounded.toList(), sanitizeSeenIds(ids, 200).toList())
        assertEquals(listOf("a", "c"), sanitizeSeenIds(listOf(" a ", "b", "a", "", "c"), maxBound = 2).toList())
        assertTrue(sanitizeSeenIds(ids, maxBound = 0).isEmpty())

        var markers = SeenMarkerSnapshot(42L, sanitizeSeenIds(ids, 200), hasBaseline = true)
        markers = applyDeliberateOpen(markers, "e251")
        assertEquals(200, markers.seenIds.size)
        assertFalse("e51" in markers.seenIds)
        assertEquals("e251", markers.seenIds.last())
    }

    @Test
    fun archiveNeverProducesNewBadgesFromCurrentBaseline() {
        val current = SeenMarkerSnapshot(accountUserId = 7L, seenIds = setOf("cur-1"), hasBaseline = true)
        val archiveEvents = listOf(event("old-1"), event("old-2"))
        assertEquals(
            emptySet<String>(),
            memberActivityNewIdsForPage(
                archived = true,
                currentHasBaseline = true,
                mergedEvents = archiveEvents,
                current = current,
            ),
        )
        assertEquals(
            setOf("old-1", "old-2"),
            memberActivityNewIdsForPage(
                archived = false,
                currentHasBaseline = true,
                mergedEvents = archiveEvents,
                current = current,
            ),
        )
        assertEquals(
            emptySet<String>(),
            memberActivityNewIdsForPage(
                archived = false,
                currentHasBaseline = false,
                mergedEvents = archiveEvents,
                current = current.copy(hasBaseline = false),
            ),
        )
    }

    @Test
    fun isolateOnSwitchDropsOtherAccountMarkers() {
        val markers = SeenMarkerSnapshot(42L, setOf("e1", "e2"), hasBaseline = true)
        assertSame(markers, isolateOnSwitch(markers, 42L))
        val switched = isolateOnSwitch(markers, 99L)
        assertEquals(99L, switched.accountUserId)
        assertTrue(switched.seenIds.isEmpty())
        assertFalse(switched.hasBaseline)
        assertTrue(newEventIds(listOf(event("e1")), switched).isEmpty())
    }

    @Test
    fun logoutClearsMarkersAndInMemoryStoreIsolatesAccounts() {
        val markers = SeenMarkerSnapshot(42L, setOf("e1"), hasBaseline = true)
        val reset = resetForLogout(markers)
        assertEquals(42L, reset.accountUserId)
        assertTrue(reset.seenIds.isEmpty())
        assertFalse(reset.hasBaseline)
        assertTrue(newEventIds(listOf(event("e1"), event("e2")), reset).isEmpty())

        val store = InMemorySeenMarkerStore()
        assertNull(store.load(42L))
        store.save(markers)
        assertEquals(markers, store.load(42L))
        assertNull(store.load(99L))
        store.save(SeenMarkerSnapshot(99L, setOf("x"), hasBaseline = true))
        assertNull(store.load(42L))
        assertNotNull(store.load(99L))
        store.clear()
        assertNull(store.load(99L))
    }

    @Test
    fun deviceOnlyPolicyAndBackupExclusionAreExplicit() {
        assertFalse(SEEN_MARKERS_INCLUDED_IN_BACKUP)
        assertTrue(SEEN_MARKERS_DEVICE_ONLY_EXPLANATION.contains("device"))
        assertTrue(SEEN_MARKERS_DEVICE_ONLY_EXPLANATION.contains("backups"))
        assertTrue(SEEN_MARKERS_DEVICE_ONLY_EXPLANATION.contains("not"))
    }

    @Test
    fun confirmedOrderProducesPartLabelAndNextUnread() {
        val s = series(listOf(11, 22, 33), listOf(item(11), item(22), item(33)))
        val link = activitySeriesLink(
            sampleSubmission(22, slug = "part-22", series = s),
            statuses(11 to ReadingStatus.Completed, 22 to ReadingStatus.InProgress, 33 to ReadingStatus.Unread),
        )
        assertNotNull(link)
        val l = link!!
        assertEquals("lit:part-22", l.workId)
        assertEquals(7, l.seriesId)
        assertEquals(2, l.partNumber)
        assertEquals(3, l.partCount)
        assertTrue(l.confirmedOrder)
        assertEquals("lit:part-33", l.nextUnreadWorkId)
        assertEquals(3, l.nextUnreadPartNumber)
        assertEquals("Part 2 of 3", l.label)
    }

    @Test
    fun completedPartsAreSkippedForNextUnread() {
        val s = series(listOf(11, 22, 33, 44), listOf(item(11), item(22), item(33), item(44)))
        val sub = sampleSubmission(11, slug = "part-11", series = s)
        val link = activitySeriesLink(
            sub,
            statuses(
                22 to ReadingStatus.Completed,
                33 to ReadingStatus.Completed,
                44 to ReadingStatus.InProgress,
            ),
        )!!
        assertEquals("lit:part-44", link.nextUnreadWorkId)
        assertEquals(4, link.nextUnreadPartNumber)

        val done = activitySeriesLink(
            sub,
            statuses(
                11 to ReadingStatus.Completed,
                22 to ReadingStatus.Completed,
                33 to ReadingStatus.Completed,
                44 to ReadingStatus.Completed,
            ),
        )!!
        assertNull(done.nextUnreadWorkId)
        assertNull(done.nextUnreadPartNumber)
        assertEquals("Part 1 of 4", done.label)
    }

    @Test
    fun unknownOrderReturnsUnavailableWithoutGuessedNext() {
        val noOrder = series(emptyList(), listOf(item(11), item(22)))
        val link = activitySeriesLink(
            sampleSubmission(11, slug = "part-11", series = noOrder),
            statuses(11 to ReadingStatus.InProgress),
        )!!
        assertFalse(link.confirmedOrder)
        assertNull(link.partNumber)
        assertEquals(0, link.partCount)
        assertNull(link.nextUnreadWorkId)
        assertNull(link.nextUnreadPartNumber)
        assertEquals("Series order unavailable", link.label)

        val notInOrder = series(listOf(22, 33), listOf(item(22), item(33)))
        val linkNotInOrder = activitySeriesLink(
            sampleSubmission(11, slug = "part-11", series = notInOrder),
            statuses(),
        )!!
        assertFalse(linkNotInOrder.confirmedOrder)
        assertNull(linkNotInOrder.nextUnreadWorkId)
        assertEquals("Series order unavailable", linkNotInOrder.label)

        val unresolved = series(listOf(11, 22), listOf(item(33)))
        val linkUnresolved = activitySeriesLink(
            sampleSubmission(11, slug = "part-11", series = unresolved),
            statuses(),
        )!!
        assertFalse(linkUnresolved.confirmedOrder)
        assertNull(linkUnresolved.nextUnreadWorkId)
    }

    @Test
    fun missingWorksStopNextUnreadWithoutSkippingAhead() {
        val s = series(listOf(11, 22, 33), listOf(item(11), item(33)))
        val link = activitySeriesLink(
            sampleSubmission(11, slug = "part-11", series = s),
            statuses(11 to ReadingStatus.InProgress),
        )!!
        assertTrue(link.confirmedOrder)
        assertEquals(1, link.partNumber)
        assertEquals(3, link.partCount)
        assertEquals("Part 1 of 3", link.label)
        assertNull(link.nextUnreadWorkId)
        assertNull(link.nextUnreadPartNumber)
    }

    @Test
    fun duplicateOrderAndItemsDedupeBySeriesOrderAndWorkId() {
        val s = series(
            order = listOf(11, 22, 22, 33),
            items = listOf(
                item(11),
                item(22, "part-22"),
                item(22, "part-22"),
                item(33, "part-33"),
                item(33, "other-slug"),
            ),
        )
        val link = activitySeriesLink(
            sampleSubmission(22, slug = "part-22", series = s),
            statuses(),
        )!!
        assertTrue(link.confirmedOrder)
        assertEquals(2, link.partNumber)
        assertEquals(3, link.partCount)
        assertEquals("Part 2 of 3", link.label)
        assertEquals("lit:part-33", link.nextUnreadWorkId)
        assertEquals(3, link.nextUnreadPartNumber)

        val duplicateWork = series(
            order = listOf(11, 22, 33),
            items = listOf(item(11, "same"), item(22, "same"), item(33, "part-33")),
        )
        val linkDupWork = activitySeriesLink(
            sampleSubmission(11, slug = "same", series = duplicateWork),
            statuses(),
        )!!
        assertTrue(linkDupWork.confirmedOrder)
        assertNull(linkDupWork.nextUnreadWorkId)
    }

    @Test
    fun unsupportedMediaAndSerieslessUpdatesReturnNull() {
        val s = series(listOf(11, 22), listOf(item(11), item(22)))
        listOf("audio", "poem", "illustra", "sg", "video").forEach { type ->
            assertNull(
                "unsupported type $type",
                activitySeriesLink(sampleSubmission(11, slug = "part-11", series = s, type = type), statuses()),
            )
        }
        val noSeries = sampleSubmission(11, slug = "part-11", series = null)
        assertNull(activitySeriesLink(noSeries, statuses()))
        assertNull(activitySeriesLink(noSeries, statuses(), s))
    }

    @Test
    fun cachedSeriesInfoMustMatchSeriesIdAndCanSupplyOrder() {
        val embeddedNoOrder = series(emptyList(), listOf(item(11), item(22)))
        val cachedSame = series(listOf(11, 22), listOf(item(11), item(22)))
        val sub = sampleSubmission(11, slug = "part-11", series = embeddedNoOrder)
        assertFalse(activitySeriesLink(sub, statuses())!!.confirmedOrder)

        val withCache = activitySeriesLink(sub, statuses(), cachedSame)!!
        assertTrue(withCache.confirmedOrder)
        assertEquals("Part 1 of 2", withCache.label)
        assertEquals("lit:part-22", withCache.nextUnreadWorkId)

        val cachedOther = series(listOf(11, 22), listOf(item(11), item(22)), id = 99)
        assertFalse(activitySeriesLink(sub, statuses(), cachedOther)!!.confirmedOrder)
    }

    @Test
    fun matchedReadingStatusUsesCanonicalWorkIdWithoutVisibilityLeakage() {
        val local = mapOf(
            "lit:story-1" to ReadingStatus.InProgress,
            "lit:private-other" to ReadingStatus.Completed,
        )
        var calls = 0
        val lookup: (String) -> ReadingStatus = { id ->
            calls += 1
            local[id] ?: ReadingStatus.Unread
        }
        assertEquals(ReadingStatus.InProgress, matchedReadingStatus("lit:story-1", lookup))
        assertEquals(1, calls)
        assertEquals(ReadingStatus.InProgress, matchedReadingStatus("  lit:story-1/  ", lookup))
        assertEquals(ReadingStatus.Unread, matchedReadingStatus("lit:story-2", lookup))
        assertEquals(ReadingStatus.Completed, matchedReadingStatus("lit:private-other", lookup))

        calls = 0
        assertEquals(
            ReadingStatus.InProgress,
            matchedReadingStatus("story-2", lookup, localStatusFallback = ReadingStatus.InProgress),
        )
        assertEquals(
            ReadingStatus.InProgress,
            matchedReadingStatus("", lookup, localStatusFallback = ReadingStatus.InProgress),
        )
        assertEquals(ReadingStatus.Unread, matchedReadingStatus("lit:", lookup))
        assertEquals(0, calls)
        assertNull(canonicalWorkId("story-1"))
        assertEquals("lit:story-1", canonicalWorkId("  lit:story-1/ "))
    }

    @Test
    fun mx02CurrentAndArchiveKeepIndependentScrollAnchors() {
        val anchors = MemberActivityScrollAnchors()
        val withCurrent = anchors.saved(archived = false, index = 12, offset = 40)
        val withBoth = withCurrent.saved(archived = true, index = 5, offset = 8)

        assertEquals(MemberScrollAnchor(12, 40), withBoth.forArchive(archived = false))
        assertEquals(MemberScrollAnchor(5, 8), withBoth.forArchive(archived = true))

        val updatedCurrent = withBoth.saved(archived = false, index = -1, offset = -5)
        assertEquals(MemberScrollAnchor(0, 0), updatedCurrent.forArchive(archived = false))
        assertEquals(MemberScrollAnchor(5, 8), updatedCurrent.forArchive(archived = true))

        val reset = updatedCurrent.reset()
        assertEquals(MemberScrollAnchor(0, 0), reset.forArchive(archived = false))
        assertEquals(MemberScrollAnchor(0, 0), reset.forArchive(archived = true))
    }

    @Test
    fun mx02AnchorRestoreWaitsForContentAndResetsWhenContentShrank() {
        val anchor = MemberScrollAnchor(index = 8, offset = 24)
        assertNull(memberActivityAnchorToRestore(anchor, rowCount = 0, loaded = false, loading = true))
        assertNull(memberActivityAnchorToRestore(anchor, rowCount = 10, loaded = false, loading = false))
        assertNull(memberActivityAnchorToRestore(anchor, rowCount = 10, loaded = true, loading = true))
        assertEquals(anchor, memberActivityAnchorToRestore(anchor, rowCount = 10, loaded = true, loading = false))
        assertNull(memberActivityAnchorToRestore(MemberScrollAnchor(), rowCount = 10, loaded = true, loading = false))
        assertEquals(
            MemberScrollAnchor(0, 0),
            memberActivityAnchorToRestore(anchor, rowCount = 1, loaded = true, loading = false),
        )
        assertEquals(
            MemberScrollAnchor(0, 0),
            memberActivityAnchorToRestore(MemberScrollAnchor(20, 10), rowCount = 5, loaded = true, loading = false),
        )
    }

}
