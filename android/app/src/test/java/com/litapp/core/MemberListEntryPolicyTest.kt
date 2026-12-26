package com.litapp.core

import com.litapp.account.BrowserDestination
import com.litapp.account.CollectionShortcutOpenMode
import com.litapp.account.ListPrivacy
import com.litapp.account.MemberCollectionKind
import com.litapp.account.RawMemberList
import com.litapp.account.classifyMemberList
import com.litapp.account.collectionShortcutOpenMode
import com.litapp.account.collectionShortcutPresentation
import com.litapp.account.normalizeMemberListSlug
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberListEntryPolicyTest {

    @Test
    fun unresolvedAndRenamedCustomListsOpenNativelyForDetailResolution() {
        val renamedPublic = classifyMemberList(
            id = 11,
            urlName = "renamed-custom-slug",
            submissionType = null,
            privacyRaw = 0,
            title = "Some Owner List",
        )
        assertEquals(MemberCollectionKind.CustomStoryList, renamedPublic.kind)
        assertFalse(renamedPublic.supportedForNativeRead)
        assertTrue(renamedPublic.requiresDetailResolution)
        assertTrue(renamedPublic.canOpenNativeList)
        assertEquals(ListPrivacy.Public, renamedPublic.privacy)
        assertEquals(BrowserDestination.Lists, renamedPublic.browserFallback)
        assertFalse(renamedPublic.explanation.contains("website", ignoreCase = true))

        val explicitStory = classifyMemberList(12, "custom-two", "stories", "private")
        assertEquals(MemberCollectionKind.CustomStoryList, explicitStory.kind)
        assertTrue(explicitStory.supportedForNativeRead)
        assertFalse(explicitStory.requiresDetailResolution)
        assertTrue(explicitStory.canOpenNativeList)

        val unknownType = classifyMemberList(13, "custom-three", "mystery", null)
        assertEquals(MemberCollectionKind.CustomStoryList, unknownType.kind)
        assertFalse(unknownType.supportedForNativeRead)
        assertTrue(unknownType.requiresDetailResolution)
        assertTrue(unknownType.canOpenNativeList)
    }

    @Test
    fun unresolvedCustomListShortcutOpensNativelyAndNeverAutoLaunchesBrowser() {
        val info = classifyMemberList(21, "custom-slug", null, 0)
        val presentation = collectionShortcutPresentation(
            title = "Custom",
            info = info,
            listsLoaded = true,
            listsLoading = false,
            listsFailed = false,
        )
        assertTrue(presentation.useNativeRead)
        assertEquals("", presentation.sourceLabel)
        assertEquals(
            CollectionShortcutOpenMode.NativeList,
            collectionShortcutOpenMode(presentation, info, listsLoading = false, listsLoaded = true, listsFailed = false),
        )
    }

    @Test
    fun listEntryEvidenceRequiresExplicitStoryTypeAndSafeIdentity() {
        assertEquals(LiveListEntryKind.Story, classifyListItem("story", 5, "https://www.literotica.com/s/good-story", "Good"))
        assertEquals(LiveListEntryKind.Story, classifyListItem("stories", 5, "good-story", "Good"))
        assertEquals(LiveListEntryKind.UnsupportedMedia, classifyListItem("poem", 5, "good-story", "Good"))
        assertEquals(LiveListEntryKind.UnsupportedMedia, classifyListItem("audio", 5, "good-story", "Good"))
        assertEquals(LiveListEntryKind.Invalid, classifyListItem(null, 5, "good-story", "Good"))
        assertEquals(LiveListEntryKind.Invalid, classifyListItem("", 5, "good-story", "Good"))
        assertEquals(LiveListEntryKind.Invalid, classifyListItem("unknown-kind", 5, "good-story", "Good"))
        assertEquals(LiveListEntryKind.Invalid, classifyListItem("story", 0, "good-story", "Good"))
        assertEquals(LiveListEntryKind.Invalid, classifyListItem("story", 5, "../other", "Good"))
        assertEquals(LiveListEntryKind.Invalid, classifyListItem("story", 5, "bad slug?x=1", "Good"))
        assertEquals(LiveListEntryKind.Invalid, classifyListItem("story", 5, "good-story", "  "))
        assertEquals("", normalizeMemberListSlug("../other"))
        assertEquals("", safeListItemSlug("bad slug?x=1"))
        assertEquals("good-story", safeListItemSlug("good-story"))
    }

    @Test
    fun returnedListIdentityMustMatchRequestedListAndRejectConflicts() {
        assertTrue(listIdentityMatches(4, "custom-slug", 4, "custom-slug"))
        assertTrue(listIdentityMatches(4, "custom-slug", 0, "custom-slug"))
        assertTrue(listIdentityMatches(4, "custom-slug", 4, null))
        assertFalse(listIdentityMatches(4, "custom-slug", 0, null))
        assertFalse(listIdentityMatches(4, "custom-slug", 9, "custom-slug"))
        assertFalse(listIdentityMatches(4, "custom-slug", 4, "other-slug"))
        assertFalse(listIdentityMatches(0, "custom-slug", 4, "custom-slug"))
        assertFalse(listIdentityMatches(4, "custom-slug", 4, "../other"))
    }

    @Test
    fun availabilityOutcomeDoesNotOfferMultiPageSaveAndKeepsDeniedDistinct() {
        val allowedSingle = availabilityOutcomeForPage(DownloadPermission.Allowed, 1)
        assertTrue(allowedSingle.canDownload)
        assertEquals("Downloads are available.", allowedSingle.message)

        val allowedMulti = availabilityOutcomeForPage(DownloadPermission.Allowed, 3)
        assertFalse(allowedMulti.canDownload)
        assertTrue(allowedMulti.message.contains("Multi-page"))
        assertTrue(allowedMulti.message.contains("online"))

        val denied = availabilityOutcomeForPage(DownloadPermission.Denied, 1)
        assertFalse(denied.canDownload)
        assertEquals("Downloads are off for this story.", denied.message)

        val unknown = availabilityOutcomeForPage(DownloadPermission.Unknown, 1)
        assertFalse(unknown.canDownload)
        assertTrue(unknown.message.contains("unknown", ignoreCase = true))
    }

    @Test
    fun rawListMappingPreservesMissingTypeAndUnknownPrivacy() {
        val raw = RawMemberList(id = 7, urlName = "custom", submissionType = "", privacyRaw = null, title = "Custom")
        val info = classifyMemberList(raw)
        assertEquals(MemberCollectionKind.CustomStoryList, info.kind)
        assertTrue(info.requiresDetailResolution)
        assertEquals(ListPrivacy.Unknown, info.privacy)
        assertEquals("", normalizeMemberListSlug(null))
    }
}
