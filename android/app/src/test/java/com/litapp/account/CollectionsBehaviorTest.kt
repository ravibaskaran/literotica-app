package com.litapp.account

import com.litapp.core.DetailsRecoveryAction
import com.litapp.core.DownloadPermission
import com.litapp.core.LiveSubmission
import com.litapp.core.LiveUserList
import com.litapp.core.LiveUserListContents
import com.litapp.core.MemberSession
import com.litapp.core.StrictIntValue
import com.litapp.core.StrictTextValue
import com.litapp.core.UserListDecodeFailure
import com.litapp.core.UserListDecodeResult
import com.litapp.core.chooseDetailsRecoveryAction
import com.litapp.core.decodeUserListContents
import com.litapp.core.decodeUserListIndexEntry
import com.litapp.core.parseStrictIntValue
import com.litapp.core.parseStrictPositiveInt
import com.litapp.core.parseStrictText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionsBehaviorTest {

    private fun storyFrom(map: Map<String, Any?>): LiveSubmission? {
        val id = (parseStrictPositiveInt(map["id"]) as? StrictIntValue.Valid)?.value ?: return null
        val title = (parseStrictText(map["name"]) as? StrictTextValue.Valid)?.text
            ?: (parseStrictText(map["title"]) as? StrictTextValue.Valid)?.text
            ?: return null
        val slug = (parseStrictText(map["url"]) as? StrictTextValue.Valid)?.text
            ?.substringAfterLast('/') ?: return null
        return LiveSubmission(
            id = id,
            title = title,
            slug = slug,
            description = "",
            authorName = "Author",
            authorId = 1,
            categoryId = 26,
            categoryName = "Category",
            wordsCount = 100,
            rateAll = 0.0,
            downloadPermission = DownloadPermission.Unknown,
            isHot = false,
            isNew = false,
            writersPick = false,
            contestWinner = false,
            tags = emptyList(),
            series = null,
            type = "story",
        )
    }

    private fun payload(list: Map<String, Any?>, data: Any?, meta: Map<String, Any?>? = null): Map<String, Any?> {
        val works = LinkedHashMap<String, Any?>()
        if (data !== ABSENT) works["data"] = data
        if (meta != null) works["meta"] = meta
        return mapOf("list" to list, "works" to works)
    }

    private val ABSENT = Any()

    private fun ok(result: UserListDecodeResult): LiveUserListContents {
        assertTrue("expected Ok, got $result", result is UserListDecodeResult.Ok)
        return (result as UserListDecodeResult.Ok).contents
    }

    @Test
    fun strictIntegerAndTextParsersDistinguishAbsentMalformedAndRange() {
        assertEquals(StrictIntValue.Absent, parseStrictIntValue(null))
        assertEquals(StrictIntValue.Valid(7), parseStrictIntValue(7))
        assertEquals(StrictIntValue.Valid(7), parseStrictIntValue(" 7 "))
        assertEquals(StrictIntValue.Invalid, parseStrictIntValue(1.5))
        assertEquals(StrictIntValue.Invalid, parseStrictIntValue("1.5"))
        assertEquals(StrictIntValue.Invalid, parseStrictIntValue(3_000_000_000L))
        assertEquals(StrictIntValue.Invalid, parseStrictIntValue("2147483648"))
        assertEquals(StrictIntValue.Invalid, parseStrictPositiveInt(0))
        assertEquals(StrictIntValue.Invalid, parseStrictPositiveInt(-1))
        assertTrue(parseStrictText("null", blankIsAbsent = false) is StrictTextValue.Invalid)
        assertTrue(parseStrictText("  ", blankIsAbsent = false) is StrictTextValue.Invalid)
        assertEquals(StrictTextValue.Absent, parseStrictText("null", blankIsAbsent = true))
        assertTrue(parseStrictText(42, blankIsAbsent = true) is StrictTextValue.Invalid)
    }

    @Test
    fun indexDecoderRejectsFractionalOrOverflowIdsAndConflictingTypes() {
        val fractional = decodeUserListIndexEntry(mapOf("id" to 4.9, "urlname" to "custom", "title" to "Custom"))
        assertEquals(0, fractional.id)
        val overflow = decodeUserListIndexEntry(mapOf("id" to 9_999_999_999L, "urlname" to "custom"))
        assertEquals(0, overflow.id)
        val valid = decodeUserListIndexEntry(
            mapOf(
                "id" to 12,
                "urlname" to "custom",
                "title" to "Custom",
                "stories_count" to 0,
                "type" to "stories",
            ),
        )
        assertEquals(12, valid.id)
        assertEquals("custom", valid.urlName)
        assertTrue(valid.storiesCountKnown)
        assertEquals(0, valid.storiesCount)
        val absentCount = decodeUserListIndexEntry(mapOf("id" to 12, "urlname" to "custom"))
        assertFalse(absentCount.storiesCountKnown)
        val conflict = decodeUserListIndexEntry(
            mapOf("id" to 12, "urlname" to "custom", "type" to "story", "submission_type" to "poem"),
        )
        assertEquals("", conflict.submissionType)
        val nullSlug = decodeUserListIndexEntry(mapOf("id" to 12, "urlname" to "null", "title" to "null"))
        assertEquals("", nullSlug.urlName)
        assertEquals("", nullSlug.title)
    }

    @Test
    fun contentsDecoderRequiresMatchingIdentityAndRealWorksData() {
        val list = mapOf("id" to 5, "urlname" to "custom", "title" to "Custom", "stories_count" to 0)
        val data = listOf(mapOf("id" to 9, "type" to "story", "url" to "a-story", "title" to "A"))
        val idOnly = ok(decodeUserListContents(payload(mapOf("id" to 5, "title" to "Custom"), data), 5, "custom", 1, ::storyFrom))
        assertEquals(1, idOnly.items.size)
        assertEquals(5, idOnly.list.id)

        val slugOnly = ok(decodeUserListContents(payload(mapOf("urlname" to "custom"), data), 5, "custom", 1, ::storyFrom))
        assertEquals(5, slugOnly.list.id)
        assertEquals("custom", slugOnly.list.urlName)

        val bothMissing = decodeUserListContents(payload(emptyMap(), data), 5, "custom", 1, ::storyFrom)
        assertEquals(UserListDecodeFailure.IdentityMismatch, (bothMissing as UserListDecodeResult.Failure).reason)
        val mismatch = decodeUserListContents(payload(mapOf("id" to 6, "urlname" to "custom"), data), 5, "custom", 1, ::storyFrom)
        assertEquals(UserListDecodeFailure.IdentityMismatch, (mismatch as UserListDecodeResult.Failure).reason)
        val fractionalId = decodeUserListContents(payload(mapOf("id" to 5.5, "urlname" to "custom"), data), 5, "custom", 1, ::storyFrom)
        assertEquals(UserListDecodeFailure.IdentityMismatch, (fractionalId as UserListDecodeResult.Failure).reason)
        val missingData = decodeUserListContents(payload(list, ABSENT), 5, "custom", 1, ::storyFrom)
        assertEquals(UserListDecodeFailure.MissingWorksData, (missingData as UserListDecodeResult.Failure).reason)
        val nullData = decodeUserListContents(payload(list, null), 5, "custom", 1, ::storyFrom)
        assertEquals(UserListDecodeFailure.MissingWorksData, (nullData as UserListDecodeResult.Failure).reason)
    }

    @Test
    fun contentsDecoderSeparatesEmptySupportedUnsupportedAndMalformed() {
        val list = mapOf("id" to 5, "urlname" to "custom", "title" to "Custom")
        val empty = ok(decodeUserListContents(payload(list, emptyList<Any?>()), 5, "custom", 1, ::storyFrom))
        assertEquals(0, empty.items.size)
        assertEquals("This list has no stories on this page.", memberListEmptyMessage("", 0, 0))
        assertEquals("No matching stories in this list. Try a different filter.", memberListEmptyMessage("query", 0, 0))

        val unsupportedOnly = ok(
            decodeUserListContents(
                payload(
                    list,
                    listOf(
                        mapOf("id" to 1, "type" to "poem", "url" to "poem-one", "title" to "Poem"),
                        mapOf("id" to 2, "type" to "audio", "url" to "audio-one", "title" to "Audio"),
                    ),
                ),
                5,
                "custom",
                1,
                ::storyFrom,
            ),
        )
        assertEquals(0, unsupportedOnly.items.size)
        assertEquals(2, unsupportedOnly.unsupportedEntryCount)
        assertEquals("No supported stories on this page.", memberListEmptyMessage("query", 2, 0))
        assertFalse(memberListEmptyNeedsRetry(0))

        val malformedOnly = ok(
            decodeUserListContents(
                payload(
                    list,
                    listOf(
                        "not-an-object",
                        mapOf("id" to 3, "type" to "", "url" to "missing-type", "title" to "Missing"),
                        mapOf("id" to 4.5, "type" to "story", "url" to "bad-id", "title" to "Bad"),
                        mapOf("id" to 5, "type" to "story", "submission_type" to "poem", "url" to "conflict", "title" to "Conflict"),
                    ),
                ),
                5,
                "custom",
                1,
                ::storyFrom,
            ),
        )
        assertEquals(0, malformedOnly.items.size)
        assertEquals(4, malformedOnly.invalidEntryCount)
        assertEquals("Some entries couldn't be read.", memberListEmptyMessage("", 0, 4))
        assertTrue(memberListEmptyNeedsRetry(4))

        val mixed = ok(
            decodeUserListContents(
                payload(
                    list,
                    listOf(
                        mapOf("id" to 1, "type" to "story", "url" to "good-one", "title" to "Good"),
                        mapOf("id" to 2, "type" to "story", "url" to "good-one", "title" to "Duplicate"),
                        mapOf("id" to 3, "type" to "poem", "url" to "poem-one", "title" to "Poem"),
                        mapOf("id" to 4, "type" to "story", "url" to "bad slug?x=1", "title" to "Bad"),
                    ),
                ),
                5,
                "custom",
                1,
                ::storyFrom,
            ),
        )
        assertEquals(1, mixed.items.size)
        assertEquals("good-one", mixed.items.single().slug)
        assertEquals(1, mixed.unsupportedEntryCount)
        assertEquals(2, mixed.invalidEntryCount)
    }

    @Test
    fun contentsDecoderPreservesPagingAndAbsentCountSemantics() {
        val list = mapOf("id" to 5, "urlname" to "custom", "title" to "Custom")
        val data = (1..3).map { idx -> mapOf("id" to idx, "type" to "story", "url" to "story-$idx", "title" to "Story $idx") }
        val paged = ok(
            decodeUserListContents(
                payload(list, data, mapOf("current_page" to 2, "last_page" to 5, "total" to 50)),
                5,
                "custom",
                2,
                ::storyFrom,
            ),
        )
        assertEquals(2, paged.currentPage)
        assertEquals(5, paged.lastPage)
        assertEquals(50, paged.total)
        assertFalse(paged.list.storiesCountKnown)
        assertEquals(3, paged.items.size)
    }

    @Test
    fun singularPluralMediaSynonymsAreAcceptedButDifferentFamiliesConflict() {
        val list = mapOf("id" to 5, "urlname" to "custom", "title" to "Custom")
        val result = ok(
            decodeUserListContents(
                payload(
                    list,
                    listOf(
                        mapOf("id" to 1, "type" to "story", "submission_type" to "stories", "url" to "story-one", "title" to "One"),
                        mapOf("id" to 2, "type" to "stories", "submission_type" to "story", "url" to "story-two", "title" to "Two"),
                        mapOf("id" to 3, "type" to "poem", "submission_type" to "poems", "url" to "poem-one", "title" to "Poem"),
                        mapOf("id" to 4, "type" to "story", "submission_type" to "poems", "url" to "story-three", "title" to "Conflict"),
                    ),
                ),
                5,
                "custom",
                1,
                ::storyFrom,
            ),
        )
        assertEquals(listOf("story-one", "story-two"), result.items.map { it.slug })
        assertEquals(1, result.unsupportedEntryCount)
        assertEquals(1, result.invalidEntryCount)
        val index = decodeUserListIndexEntry(
            mapOf("id" to 12, "urlname" to "custom", "type" to "story", "submission_type" to "stories"),
        )
        assertEquals("story", index.submissionType)
    }

    @Test
    fun returnedMetadataPreservesFieldsAndCountSemanticsForFilteredQueries() {
        val existing = LiveUserList(
            id = 5,
            title = "Custom",
            urlName = "custom",
            description = "Old description",
            storiesCount = 12,
            isPrivate = true,
            submissionType = "stories",
            privacyRaw = "1",
            storiesCountKnown = true,
        )
        val confirmedZero = LiveUserList(
            id = 5,
            title = "Custom",
            urlName = "custom",
            description = "",
            storiesCount = 0,
            isPrivate = true,
            submissionType = "stories",
            privacyRaw = "1",
            storiesCountKnown = true,
        )
        val mergedZero = mergeMemberListMetadata(existing, confirmedZero, query = "")
        assertEquals(0, mergedZero.storiesCount)
        assertTrue(mergedZero.storiesCountKnown)
        assertEquals("Old description", mergedZero.description)

        val absentCount = confirmedZero.copy(storiesCountKnown = false)
        val mergedAbsent = mergeMemberListMetadata(existing, absentCount, query = "")
        assertEquals(12, mergedAbsent.storiesCount)
        assertTrue(mergedAbsent.storiesCountKnown)

        val mergedFiltered = mergeMemberListMetadata(existing, confirmedZero, query = "sea")
        assertEquals(12, mergedFiltered.storiesCount)
        assertTrue(mergedFiltered.storiesCountKnown)
        assertEquals("stories", mergedFiltered.submissionType)
    }

    @Test
    fun detailsRecoveryPreservesCheckIntentOverFailedJobAndWorkBoundary() {
        assertEquals(
            DetailsRecoveryAction.CheckAvailability,
            chooseDetailsRecoveryAction(
                DetailsRecoveryAction.CheckAvailability,
                "lit:work-a",
                "lit:work-a",
                hasFailedJob = true,
            ),
        )
        assertEquals(
            DetailsRecoveryAction.Download,
            chooseDetailsRecoveryAction(
                DetailsRecoveryAction.CheckAvailability,
                "lit:work-a",
                "lit:work-b",
                hasFailedJob = true,
            ),
        )
        assertEquals(
            DetailsRecoveryAction.Download,
            chooseDetailsRecoveryAction(
                DetailsRecoveryAction.CheckAvailability,
                "lit:work-a",
                "lit:work-b",
                hasFailedJob = false,
            ),
        )
        assertEquals(
            DetailsRecoveryAction.Download,
            chooseDetailsRecoveryAction(
                DetailsRecoveryAction.Download,
                "lit:work-a",
                "lit:work-a",
                hasFailedJob = true,
            ),
        )
    }

    @Test
    fun delayedResultsAfterLogoutSwitchExpiryAndReloginCannotPublish() {
        val coordinator = MemberSessionCoordinator()
        val first = MemberSession("token-a", 101L, "first", 4_000_000_000L)
        val second = MemberSession("token-b", 202L, "second", 4_000_000_000L)
        val g1 = coordinator.beginSignIn()
        assertTrue(coordinator.acceptVerified(first, g1))
        coordinator.markListsLoaded(g1)
        val oldListOp = LatestOperation().also { it.begin() }

        val g2 = coordinator.beginSignIn()
        assertFalse(shouldPublishSectionResult(g1, coordinator.generation, true))
        assertFalse(shouldPublishSectionResult(g1, coordinator.generation, false))
        assertNull(coordinator.sessionForDataRequest(g1))
        assertTrue(coordinator.acceptVerified(second, g2))
        assertTrue(shouldPublishSectionResult(g2, coordinator.generation, true))
        assertNotNull(coordinator.sessionForDataRequest(g2))
        assertEquals(second.userId, coordinator.sessionForDataRequest(g2)?.userId)

        val expired = coordinator.applyCheckOutcome(g2, MemberCheckOutcome.Unauthorized)
        assertEquals(MemberSessionStatus.ExpiredOrRevoked, expired)
        assertNull(coordinator.current)
        assertNull(coordinator.sessionForDataRequest(g2))
        assertFalse(shouldPublishSectionResult(g2, coordinator.generation, true))

        val g3 = coordinator.beginSignIn()
        assertTrue(coordinator.acceptVerified(second, g3))
        assertNotNull(coordinator.sessionForDataRequest(g3))
        coordinator.markListsLoaded(g3)
        assertTrue(coordinator.listsAreLoaded(g3))
        assertFalse(coordinator.listsAreLoaded(g2))
    }

    @Test
    fun readerReturnKeepsFilterQuerySortPageAndAnchorContext() {
        val original = MemberListRequestContext(listId = 8, query = "sea", page = 3)
        val returned = original.copy()
        assertFalse(returned.changedFrom(original))
        assertEquals(3, returned.page)
        assertTrue(original.copy(query = "moon").changedFrom(original))
        assertTrue(original.copy(page = 4).changedFrom(original))
        assertEquals(3, resetPageOnQueryChange("sea", " sea ", 3))
        assertEquals(1, resetPageOnQueryChange("sea", "moon", 3))

        val items = listOf(
            SortableMemberItem("lit:b", "Beta", dateAddedEpochSec = 10L),
            SortableMemberItem("lit:a", "alpha", dateAddedEpochSec = 20L),
            SortableMemberItem("lit:c", "Gamma", dateAddedEpochSec = null),
        )
        assertEquals(listOf("lit:a", "lit:b", "lit:c"), sortMemberListPage(items, MemberListSort.DateAdded).map { it.workId })
        assertEquals(listOf("lit:a", "lit:b", "lit:c"), sortMemberListPage(items, MemberListSort.TitleAZ).map { it.workId })
        assertTrue(memberListSortAvailable(items, MemberListSort.DateAdded))

        val anchors = MemberActivityScrollAnchors()
            .saved(archived = false, index = 4, offset = 22)
            .saved(archived = true, index = 9, offset = 3)
        assertEquals(MemberScrollAnchor(4, 22), anchors.forArchive(false))
        assertEquals(MemberScrollAnchor(9, 3), anchors.forArchive(true))
        assertEquals(MemberScrollAnchor(), anchors.reset().forArchive(false))
    }
}
