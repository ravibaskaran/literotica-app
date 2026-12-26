package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberCollectionsTest {
    @Test
    fun favoriteStoriesIsClassifiedByStableUrlNameAndSeparateFromLocalSaves() {
        val info = classifyMemberList(
            id = 1,
            urlName = "favorite-stories",
            submissionType = "story",
            privacyRaw = 0,
            title = "Renamed localized title",
        )

        assertEquals(MemberCollectionKind.FavoriteStories, info.kind)
        assertEquals(ListPrivacy.Public, info.privacy)
        assertTrue(info.supportedForNativeRead)
        assertEquals(BrowserDestination.FavoriteStories, info.browserFallback)
        assertEquals("Favorite Stories", info.displayLabel)
        assertTrue(info.explanation.contains("Favorite Stories"))
        assertTrue(info.explanation.contains("public"))
        assertFalse(info.explanation.contains("local saves"))

        val privateInfo = classifyMemberList(2, "favorite-stories", "story", 1)
        assertEquals(ListPrivacy.Private, privateInfo.privacy)
        assertTrue(privateInfo.explanation.contains("private"))
    }

    @Test
    fun readLaterIsClassifiedByStableUrlNameAndSeparateFromLocalQueueOrDownloads() {
        val info = classifyMemberList(
            id = 2,
            urlName = "read-later",
            submissionType = null,
            privacyRaw = 1,
            title = "Read later renamed",
        )

        assertEquals(MemberCollectionKind.ReadLater, info.kind)
        assertEquals(ListPrivacy.Private, info.privacy)
        assertTrue(info.supportedForNativeRead)
        assertEquals(BrowserDestination.Lists, info.browserFallback)
        assertEquals("Read Later", info.displayLabel)
        assertTrue(info.explanation.contains("Read Later"))
        assertTrue(info.explanation.contains("private"))
        assertFalse(info.explanation.contains("local queue and downloads"))
    }

    @Test
    fun customStoryListUsesUsableUrlNameAndListsBrowserFallback() {
        val info = classifyMemberList(
            id = 3,
            urlName = "  My-Cool-List/ ",
            submissionType = "story",
            privacyRaw = "private",
            title = "Some Custom List",
        )

        assertEquals(MemberCollectionKind.CustomStoryList, info.kind)
        assertEquals(ListPrivacy.Private, info.privacy)
        assertTrue(info.supportedForNativeRead)
        assertEquals(BrowserDestination.Lists, info.browserFallback)
        assertEquals("Story list", info.displayLabel)
        assertTrue(info.explanation.contains("Story list"))
        assertFalse(info.explanation.contains("website", ignoreCase = true))

        val unknownType = classifyMemberList(4, "another-custom-slug", null, 0)
        assertEquals(MemberCollectionKind.CustomStoryList, unknownType.kind)
        assertFalse(unknownType.supportedForNativeRead)
        assertTrue(unknownType.requiresDetailResolution)
        assertTrue(unknownType.canOpenNativeList)
        assertFalse(unknownType.explanation.contains("website", ignoreCase = true))
        assertEquals(BrowserDestination.Lists, unknownType.browserFallback)

        val malformedSlug = classifyMemberList(5, "bad slug?x=1", "story", 0)
        assertFalse(malformedSlug.supportedForNativeRead)
        assertEquals("", normalizeMemberListSlug("bad slug?x=1"))
        assertEquals("", normalizeMemberListSlug("a..b"))
        assertEquals("my-cool-list", normalizeMemberListSlug("  My-Cool-List/ "))
    }

    @Test
    fun renamedListsKeepKindAndTitlesNeverInferType() {
        val renamedFavorite = classifyMemberList(
            id = 1,
            urlName = "favorite-stories",
            submissionType = "story",
            privacyRaw = 0,
            title = "Favoritos",
        )
        val originalFavorite = classifyMemberList(
            id = 1,
            urlName = "favorite-stories",
            submissionType = "story",
            privacyRaw = 0,
            title = "Favorite Stories",
        )
        assertEquals(MemberCollectionKind.FavoriteStories, renamedFavorite.kind)
        assertEquals(originalFavorite.kind, renamedFavorite.kind)
        assertEquals(originalFavorite.displayLabel, renamedFavorite.displayLabel)

        val customNamedFavorite = classifyMemberList(
            id = 5,
            urlName = "custom-slug",
            submissionType = "story",
            privacyRaw = 0,
            title = "Favorite Stories",
        )
        assertEquals(MemberCollectionKind.CustomStoryList, customNamedFavorite.kind)

        val customNamedReadLater = classifyMemberList(
            id = 6,
            urlName = "other-slug",
            submissionType = "story",
            privacyRaw = 0,
            title = "Read Later",
        )
        assertEquals(MemberCollectionKind.CustomStoryList, customNamedReadLater.kind)
    }

    @Test
    fun privacyParsingCoversNumbersBooleansStringsAndUnknowns() {
        listOf<Any>(1, 1L, "1", " private ", "PRIVATE", true).forEach { raw ->
            assertEquals("raw=$raw", ListPrivacy.Private, parseListPrivacy(raw))
        }
        listOf<Any>(0, 0L, "0", " public ", "PUBLIC", false).forEach { raw ->
            assertEquals("raw=$raw", ListPrivacy.Public, parseListPrivacy(raw))
        }
        listOf<Any?>(null, "", "   ", "maybe", "unknown", 2, -1, Any()).forEach { raw ->
            assertEquals("raw=$raw", ListPrivacy.Unknown, parseListPrivacy(raw))
        }
        val info = classifyMemberList(1, "custom-slug", "story", "maybe")
        assertEquals(ListPrivacy.Unknown, info.privacy)
        assertTrue(info.explanation.contains("visibility unknown"))
    }

    @Test
    fun unsupportedMediaCollectionsAreNotNativelyReadableAndUseBrowserLists() {
        listOf("poem", "audio", "illustra", "sg", "artwork", "AUDIO", "poems").forEach { media ->
            val info = classifyMemberList(
                id = 7,
                urlName = "media-collection",
                submissionType = media,
                privacyRaw = 0,
                title = "Favorite Stories",
            )
            assertEquals("media=$media", MemberCollectionKind.UnsupportedMedia, info.kind)
            assertFalse("media=$media", info.supportedForNativeRead)
            assertEquals(BrowserDestination.Lists, info.browserFallback)
            assertEquals("Other media collection", info.displayLabel)
        }

        val collidingUrlName = classifyMemberList(8, "favorite-stories", "audio", 0)
        assertEquals(MemberCollectionKind.UnsupportedMedia, collidingUrlName.kind)
        assertFalse(collidingUrlName.supportedForNativeRead)
        listOf("video", "story game", "unexpected-media").forEach { media ->
            val unresolved = classifyMemberList(9, "custom-slug", media, 0)
            assertEquals("media=$media", MemberCollectionKind.CustomStoryList, unresolved.kind)
            assertFalse("media=$media", unresolved.supportedForNativeRead)
            assertTrue("media=$media", unresolved.requiresDetailResolution)
            assertTrue("media=$media", unresolved.canOpenNativeList)
        }
    }

    @Test
    fun unknownOrBlankUrlNameWithUnknownTypeStaysUnknownAndNeverUsesTitle() {
        val blankUrl = classifyMemberList(
            id = 9,
            urlName = null,
            submissionType = null,
            privacyRaw = 0,
            title = "Favorite Stories",
        )
        assertEquals(MemberCollectionKind.Unknown, blankUrl.kind)
        assertFalse(blankUrl.supportedForNativeRead)
        assertEquals(BrowserDestination.Lists, blankUrl.browserFallback)
        assertEquals("Unrecognized list", blankUrl.displayLabel)

        val whitespaceUrl = classifyMemberList(
            id = 10,
            urlName = "   ",
            submissionType = "",
            privacyRaw = null,
            title = "Read Later",
        )
        assertEquals(MemberCollectionKind.Unknown, whitespaceUrl.kind)
        assertEquals(ListPrivacy.Unknown, whitespaceUrl.privacy)
        assertEquals(BrowserDestination.Lists, whitespaceUrl.browserFallback)
    }

    @Test
    fun blankUrlNameWithKnownStoryTypeIsUnsupportedCustomStoryList() {
        val info = classifyMemberList(
            id = 11,
            urlName = null,
            submissionType = "story",
            privacyRaw = 0,
        )

        assertEquals(MemberCollectionKind.Unknown, info.kind)
        assertFalse(info.supportedForNativeRead)
        assertFalse(info.requiresDetailResolution)
        assertEquals(BrowserDestination.Lists, info.browserFallback)
    }

    @Test
    fun classifyMemberListPreservesOrderAndSupportedFlagsAcrossLists() {
        val lists = listOf(
            RawMemberList(id = 1, urlName = "custom-a", submissionType = "story", privacyRaw = 0, title = "A"),
            RawMemberList(id = 2, urlName = "favorite-stories", submissionType = "story", privacyRaw = 1, title = "Renamed"),
            RawMemberList(id = 3, urlName = "media", submissionType = "poem", privacyRaw = 0, title = "Poems"),
            RawMemberList(id = 4, urlName = "read-later", submissionType = "story", privacyRaw = 0, title = "Later"),
            RawMemberList(id = 5, urlName = null, submissionType = null, privacyRaw = null, title = "Mystery"),
        )
        val classified = lists.map { classifyMemberList(it) }

        assertEquals(5, classified.size)
        assertEquals(
            listOf(
                MemberCollectionKind.CustomStoryList,
                MemberCollectionKind.FavoriteStories,
                MemberCollectionKind.UnsupportedMedia,
                MemberCollectionKind.ReadLater,
                MemberCollectionKind.Unknown,
            ),
            classified.map { it.kind },
        )
        assertEquals(
            listOf(true, true, false, true, false),
            classified.map { it.supportedForNativeRead },
        )
    }

    @Test
    fun collectionLookupHelpersFindStableTypesAndSplitSupportedFromUnsupported() {
        val favorite = RawMemberList(1, "favorite-stories", "story", 1, "Favoritos")
        val readLater = RawMemberList(2, "read-later", "story", 0, "Read Later")
        val custom = RawMemberList(3, "custom-slug", "story", "private", "Custom")
        val media = RawMemberList(4, "custom-slug", "audio", 0, "Favorite Stories")
        val unknown = RawMemberList(5, null, null, null, "Read Later")
        val lists = listOf(custom, favorite, media, readLater, unknown)

        assertEquals(favorite, findFavoriteStories(lists))
        assertEquals(readLater, findReadLater(lists))
        assertNull(findFavoriteStories(listOf(custom, media, unknown)))
        assertNull(findReadLater(listOf(custom, media, unknown)))

        val supported = lists.filter { classifyMemberList(it).supportedForNativeRead }
        val unsupported = lists.filterNot { classifyMemberList(it).supportedForNativeRead }
        assertEquals(listOf(custom, favorite, readLater), supported)
        assertEquals(listOf(media, unknown), unsupported)
        assertEquals(lists.size, supported.size + unsupported.size)
    }

    @Test
    fun unsupportedAndUnknownExplanationsStayWebsiteOnly() {
        val media = classifyMemberList(1, "media", "poem", 0)
        val unknown = classifyMemberList(2, null, null, null)
        listOf(media, unknown).forEach { info ->
            assertFalse(info.supportedForNativeRead)
            assertTrue(info.explanation.contains("literotica.com", ignoreCase = true))
            assertFalse(info.explanation.contains("local saves"))
        }
    }

    @Test
    fun dateAddedSortPutsMissingDatesLastAndBreaksTiesByWorkId() {
        val items = listOf(
            SortableMemberItem("lit:a", "A", dateAddedEpochSec = 100L),
            SortableMemberItem("lit:z", "Z", dateAddedEpochSec = null),
            SortableMemberItem("lit:c", "C", dateAddedEpochSec = 300L),
            SortableMemberItem("lit:d", "D", dateAddedEpochSec = 200L),
            SortableMemberItem("lit:e", "E", dateAddedEpochSec = 200L),
            SortableMemberItem("lit:b", "B", dateAddedEpochSec = null),
        )

        val sorted = sortMemberListPage(items, MemberListSort.DateAdded)

        assertEquals(
            listOf("lit:c", "lit:d", "lit:e", "lit:a", "lit:b", "lit:z"),
            sorted.map { it.workId },
        )
    }

    @Test
    fun titleSortIsCaseInsensitiveAndBreaksTiesByWorkId() {
        val items = listOf(
            SortableMemberItem("lit:b", "beta"),
            SortableMemberItem("lit:w", "Alpha"),
            SortableMemberItem("lit:a", " alpha "),
            SortableMemberItem("lit:g", "Gamma"),
        )

        val sorted = sortMemberListPage(items, MemberListSort.TitleAZ)

        assertEquals(
            listOf("lit:a", "lit:w", "lit:b", "lit:g"),
            sorted.map { it.workId },
        )
        assertEquals(listOf(" alpha ", "Alpha", "beta", "Gamma"), sorted.map { it.title })
    }

    @Test
    fun datePublishedSortUsesPublishedDateAndMissingDatesLast() {
        val items = listOf(
            SortableMemberItem("lit:a", "A", dateAddedEpochSec = 900L, datePublishedEpochSec = 50L),
            SortableMemberItem("lit:b", "B", dateAddedEpochSec = 800L, datePublishedEpochSec = null),
            SortableMemberItem("lit:c", "C", dateAddedEpochSec = 700L, datePublishedEpochSec = 500L),
            SortableMemberItem("lit:d", "D", dateAddedEpochSec = 600L, datePublishedEpochSec = 500L),
            SortableMemberItem("lit:e", "E", dateAddedEpochSec = 500L, datePublishedEpochSec = null),
        )

        val sorted = sortMemberListPage(items, MemberListSort.DatePublished)

        assertEquals(
            listOf("lit:c", "lit:d", "lit:a", "lit:b", "lit:e"),
            sorted.map { it.workId },
        )
    }

    @Test
    fun sortLabelsStatePageLocalScope() {
        assertEquals("Date added (page order)", memberListSortLabel(MemberListSort.DateAdded))
        assertEquals("Title A-Z (this page)", memberListSortLabel(MemberListSort.TitleAZ))
        assertEquals("Date published (this page)", memberListSortLabel(MemberListSort.DatePublished))
        MemberListSort.entries.forEach { sort ->
            val label = memberListSortLabel(sort)
            assertTrue(label.isNotBlank())
            assertTrue(label.contains("page", ignoreCase = true))
        }
    }

    @Test
    fun sortAvailabilityRequiresPresentDatesButTitleIsAlwaysAvailable() {
        val noDates = listOf(
            SortableMemberItem("lit:a", "A", null, null),
            SortableMemberItem("lit:b", "B", 0L, 0L),
        )
        assertFalse(memberListSortAvailable(noDates, MemberListSort.DateAdded))
        assertFalse(memberListSortAvailable(noDates, MemberListSort.DatePublished))
        assertTrue(memberListSortAvailable(noDates, MemberListSort.TitleAZ))

        val addedOnly = listOf(SortableMemberItem("lit:a", "A", 100L, null))
        assertTrue(memberListSortAvailable(addedOnly, MemberListSort.DateAdded))
        assertFalse(memberListSortAvailable(addedOnly, MemberListSort.DatePublished))

        val published = listOf(SortableMemberItem("lit:a", "A", null, 200L))
        assertFalse(memberListSortAvailable(published, MemberListSort.DateAdded))
        assertTrue(memberListSortAvailable(published, MemberListSort.DatePublished))

        assertFalse(memberListSortAvailable(emptyList(), MemberListSort.DateAdded))
        assertFalse(memberListSortAvailable(emptyList(), MemberListSort.DatePublished))
        assertTrue(memberListSortAvailable(emptyList(), MemberListSort.TitleAZ))
    }

    @Test
    fun queryChangeResetsPageOnlyWhenTrimmedQueryDiffers() {
        assertEquals(4, resetPageOnQueryChange("abc", "abc", 4))
        assertEquals(3, resetPageOnQueryChange("  abc ", "abc", 3))
        assertEquals(2, resetPageOnQueryChange("", "   ", 2))
        assertEquals(3, resetPageOnQueryChange(null, "", 3))
        assertEquals(1, resetPageOnQueryChange("abc", "abcd", 5))
        assertEquals(1, resetPageOnQueryChange("abc", "", 2))
        assertEquals(1, resetPageOnQueryChange(null, "new", 7))
    }

    @Test
    fun sortingEmptyPageReturnsEmptyWithoutMutatingInput() {
        MemberListSort.entries.forEach { sort ->
            assertTrue(sortMemberListPage(emptyList(), sort).isEmpty())
        }
        val original = listOf(
            SortableMemberItem("lit:b", "Beta", dateAddedEpochSec = 100L),
            SortableMemberItem("lit:a", "Alpha", dateAddedEpochSec = 100L),
        )
        val sortedByTitleKey = sortMemberListPage(original, MemberListSort.DateAdded) { it.title }
        assertEquals(listOf("lit:a", "lit:b"), sortedByTitleKey.map { it.workId })
        assertEquals(listOf("lit:b", "lit:a"), original.map { it.workId })
        assertNotNull(sortedByTitleKey.first())
    }

    @Test
    fun ac03ShortcutIntentStaysPendingUntilListIndexArrivesThenResolvesOrReportsMissing() {
        val favorites = RawMemberList(11, "favorite-stories", "story", "0", "Favorite Stories")
        val readLater = RawMemberList(12, "read-later", "story", "0", "Read Later")

        assertEquals(
            MemberCollectionShortcutResolution.Pending,
            resolveMemberCollectionShortcut(MemberCollectionKind.FavoriteStories, emptyList(), listsLoaded = false, listsFailed = false),
        )
        assertEquals(
            MemberCollectionShortcutResolution.Pending,
            resolveMemberCollectionShortcut(MemberCollectionKind.FavoriteStories, emptyList(), listsLoaded = true, listsFailed = true),
        )
        assertEquals(
            MemberCollectionShortcutResolution.Found(favorites),
            resolveMemberCollectionShortcut(MemberCollectionKind.FavoriteStories, listOf(readLater, favorites), listsLoaded = true, listsFailed = false),
        )
        assertEquals(
            MemberCollectionShortcutResolution.Found(readLater),
            resolveMemberCollectionShortcut(MemberCollectionKind.ReadLater, listOf(readLater), listsLoaded = false, listsFailed = false),
        )
        assertEquals(
            MemberCollectionShortcutResolution.Missing,
            resolveMemberCollectionShortcut(MemberCollectionKind.FavoriteStories, listOf(readLater), listsLoaded = true, listsFailed = false),
        )
    }

    @Test
    fun ac03ShortcutResolutionDedupesIdsSoItMatchesDisplayedRows() {
        val firstCustom = RawMemberList(5, "custom-slug", "story", 0, "Custom")
        val duplicateFavorite = RawMemberList(5, "favorite-stories", "story", 0, "Favorite Stories")
        assertEquals(
            MemberCollectionShortcutResolution.Missing,
            resolveMemberCollectionShortcut(
                MemberCollectionKind.FavoriteStories,
                listOf(firstCustom, duplicateFavorite),
                listsLoaded = true,
                listsFailed = false,
            ),
        )

        val firstFavorite = RawMemberList(6, "favorite-stories", "story", 0, "Favorite Stories")
        val duplicateCustom = RawMemberList(6, "custom-slug", "story", 0, "Custom")
        assertEquals(
            MemberCollectionShortcutResolution.Found(firstFavorite),
            resolveMemberCollectionShortcut(
                MemberCollectionKind.FavoriteStories,
                listOf(firstFavorite, duplicateCustom),
                listsLoaded = true,
                listsFailed = false,
            ),
        )
    }

    @Test
    fun lean01LiveUserListMappingPreservesUnknownPrivacyAndRawMedia() {
        val unknownPrivacy = com.litapp.core.LiveUserList(
            id = 1,
            title = "Lists",
            urlName = "custom-slug",
            description = "",
            storiesCount = 0,
            isPrivate = false,
            submissionType = "story",
            privacyRaw = null,
        ).toRawMemberList()
        assertNull(unknownPrivacy.privacyRaw)
        assertEquals(ListPrivacy.Unknown, classifyMemberList(unknownPrivacy).privacy)
        assertEquals("story", unknownPrivacy.submissionType)

        val rawUnknown = com.litapp.core.LiveUserList(
            id = 2,
            title = "Unknown privacy",
            urlName = "custom-slug",
            description = "",
            storiesCount = 0,
            isPrivate = false,
            submissionType = "story",
            privacyRaw = "maybe",
        ).toRawMemberList()
        assertEquals("maybe", rawUnknown.privacyRaw)
        assertEquals(ListPrivacy.Unknown, classifyMemberList(rawUnknown).privacy)

        val legacyPrivate = com.litapp.core.LiveUserList(
            id = 3,
            title = "Private",
            urlName = "custom-slug",
            description = "",
            storiesCount = 0,
            isPrivate = true,
            submissionType = "story",
            privacyRaw = null,
        ).toRawMemberList()
        assertEquals("1", legacyPrivate.privacyRaw)
        assertEquals(ListPrivacy.Private, classifyMemberList(legacyPrivate).privacy)

        val explicitRawWins = com.litapp.core.LiveUserList(
            id = 4,
            title = "Public raw",
            urlName = "custom-slug",
            description = "",
            storiesCount = 0,
            isPrivate = true,
            submissionType = "story",
            privacyRaw = "0",
        ).toRawMemberList()
        assertEquals("0", explicitRawWins.privacyRaw)
        assertEquals(ListPrivacy.Public, classifyMemberList(explicitRawWins).privacy)

        val poem = com.litapp.core.LiveUserList(
            id = 5,
            title = "Poems",
            urlName = "favorite-stories",
            description = "",
            storiesCount = 0,
            isPrivate = false,
            submissionType = "poem",
            privacyRaw = "0",
        ).toRawMemberList()
        assertEquals("poem", poem.submissionType)
        val info = classifyMemberList(poem)
        assertEquals(MemberCollectionKind.UnsupportedMedia, info.kind)
        assertFalse(info.supportedForNativeRead)
    }

    @Test
    fun mx04DedupeAndLocalFilterMatchTitleOrTypeByStableId() {
        val lists = listOf(
            RawMemberList(1, "favorite-stories", "story", 0, "Favorite Stories"),
            RawMemberList(2, "read-later", "story", 0, "Read Later"),
            RawMemberList(3, "sci-fi", "story", 0, "Sci-fi shelf"),
            RawMemberList(3, "sci-fi", "story", 0, "Duplicate id entry"),
            RawMemberList(4, "poems", "poem", 0, "Poems"),
            RawMemberList(5, null, null, null, "Mystery"),
            RawMemberList(0, null, null, null, "No stable id A"),
            RawMemberList(0, null, null, null, "No stable id B"),
        )
        assertEquals(
            listOf(1, 2, 3, 4, 5, 0, 0),
            dedupeMemberListsById(lists).map { it.id },
        )

        val shortcutIds = setOf(1, 2)
        assertEquals(
            listOf(3),
            filterMemberListIndex(lists, "sci", excludeIds = shortcutIds).map { it.id },
        )
        assertEquals(
            listOf(4),
            filterMemberListIndex(lists, "media", excludeIds = shortcutIds).map { it.id },
        )
        assertEquals(
            listOf(4),
            filterMemberListIndex(lists, "POEM", excludeIds = shortcutIds).map { it.id },
        )
        assertEquals(
            listOf(2),
            filterMemberListIndex(lists, "read later", excludeIds = emptySet()).map { it.id },
        )
        assertEquals(
            listOf(3, 4, 5, 0, 0),
            filterMemberListIndex(lists, "  ", excludeIds = shortcutIds).map { it.id },
        )
        assertEquals(
            emptyList<Int>(),
            filterMemberListIndex(lists, "no-such-list", excludeIds = shortcutIds).map { it.id },
        )
    }

    @Test
    fun mx04ListIndexStatesStayDistinct() {
        fun state(
            total: Int = 2,
            visible: Int = 2,
            shortcut: Boolean = true,
            query: String = "",
            loading: Boolean = false,
            loaded: Boolean = true,
            error: String? = null,
            challengeUrl: String? = null,
            interrupted: Boolean = false,
            restricted: Boolean = false,
        ) = memberListIndexState(
            totalListCount = total,
            visibleListCount = visible,
            hasMatchingShortcut = shortcut,
            query = query,
            loading = loading,
            loaded = loaded,
            error = error,
            challengeUrl = challengeUrl,
            interrupted = interrupted,
            restricted = restricted,
        )

        assertEquals(MemberListIndexState.Loading, state(loading = true, loaded = false))
        assertEquals(MemberListIndexState.ChallengeRequired, state(challengeUrl = "https://www.literotica.com/verify", error = "verify"))
        assertEquals(MemberListIndexState.Restricted, state(restricted = true, error = "denied"))
        assertEquals(MemberListIndexState.Interrupted, state(interrupted = true, loaded = false))
        assertEquals(MemberListIndexState.RetryRequired, state(error = "Couldn't load website lists."))
        assertEquals(MemberListIndexState.NotLoaded, state(loaded = false, total = 0, visible = 0, shortcut = false))
        assertEquals(MemberListIndexState.Empty, state(total = 0, visible = 0, shortcut = false))
        assertEquals(
            MemberListIndexState.NoMatch,
            state(visible = 0, shortcut = false, query = "missing"),
        )
        assertEquals(
            MemberListIndexState.LoadedResults,
            state(visible = 0, shortcut = true, query = "favorite"),
        )
        assertEquals(MemberListIndexState.LoadedResults, state())

        assertTrue(collectionShortcutMatchesQuery("favorite", "Favorite Stories", MemberCollectionKind.FavoriteStories))
        assertTrue(collectionShortcutMatchesQuery("story", "Read Later", MemberCollectionKind.ReadLater))
        assertFalse(collectionShortcutMatchesQuery("poem", "Favorite Stories", MemberCollectionKind.FavoriteStories))
        assertTrue(collectionShortcutMatchesQuery("  ", "Anything", MemberCollectionKind.CustomStoryList))
    }
}
