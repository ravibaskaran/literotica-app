package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberCapabilityTest {
    private val completeEvidence = CapabilityEvidence(
        scope = "approved followed-author read scope",
        source = "approved source document",
        responseMeaning = "documented response fields",
        isolation = "account-scoped",
        live = "live evidence recorded",
    )

    private val expectedCapabilityIds = setOf(
        MemberCapabilities.PUBLISHED_ACTIVITY,
        MemberCapabilities.ACTIVITY_ALL,
        MemberCapabilities.ACTIVITY_WORKS,
        MemberCapabilities.ACTIVITY_MY_ACTIVITY,
        MemberCapabilities.ACTIVITY_MY_COMMENTS,
        MemberCapabilities.AUTHORS_ACTIVITY_LATEST_WORKS,
        MemberCapabilities.AUTHORS_ACTIVITY_NEWS_UPDATES,
        MemberCapabilities.WEBSITE_LISTS,
        MemberCapabilities.FAVORITE_STORIES,
        MemberCapabilities.READ_LATER,
        MemberCapabilities.CUSTOM_STORY_LISTS,
        MemberCapabilities.LIST_MEDIA_COLLECTIONS,
        MemberCapabilities.LIST_EDIT,
        MemberCapabilities.FOLLOWING,
        MemberCapabilities.FOLLOWERS,
        MemberCapabilities.WORKS_CREATOR,
        MemberCapabilities.SERIES_MANAGE,
        MemberCapabilities.PROFILE,
        MemberCapabilities.OPTIONS,
        MemberCapabilities.NOTIFICATIONS,
        MemberCapabilities.EDITORS_PROGRAM,
        MemberCapabilities.HELP,
        MemberCapabilities.FAQ,
        MemberCapabilities.FEEDBACK,
        MemberCapabilities.STORY_READ_OPEN,
        MemberCapabilities.STORY_QUEUE,
        MemberCapabilities.STORY_LOCAL_SAVE,
        MemberCapabilities.STORY_DOWNLOAD_POLICY,
        MemberCapabilities.NATIVE_SITE_WRITES,
    )

    @Test
    fun registryCoversEveryWalkthroughRowAndDestination() {
        assertEquals(expectedCapabilityIds, registeredCapabilityIds())
        expectedCapabilityIds.forEach { id ->
            val decision = capabilityFor(id)
            assertEquals(id, decision.capability)
            assertTrue(decision.label.isNotBlank())
            assertTrue(decision.reason.isNotBlank())
            decision.browserDestination?.let { destination ->
                assertTrue(isApprovedBrowserDestination(destination.url))
            }
        }
    }

    @Test
    fun publishedActivityIsNativeAndWebsiteActivityFiltersAreBrowser() {
        val published = capabilityFor(MemberCapabilities.PUBLISHED_ACTIVITY)
        assertEquals(CapabilityDelivery.Native, published.delivery)
        assertTrue(published.enabled)
        assertTrue(isNativeEnabled(published))
        assertTrue(requiresNetwork(published))
        assertTrue(published.label.contains("Published", ignoreCase = true))
        assertNull(published.browserDestination)

        val all = capabilityFor(MemberCapabilities.ACTIVITY_ALL)
        assertEquals(CapabilityDelivery.Browser, all.delivery)
        assertEquals(BrowserDestination.ActivityAll, all.browserDestination)
        assertTrue(all.enabled)
        assertFalse(isNativeEnabled(all))
        assertFalse(requiresNetwork(all))

        listOf(
            MemberCapabilities.ACTIVITY_WORKS,
            MemberCapabilities.ACTIVITY_MY_ACTIVITY,
            MemberCapabilities.ACTIVITY_MY_COMMENTS,
        ).forEach { id ->
            val decision = capabilityFor(id)
            assertEquals(CapabilityDelivery.Unavailable, decision.delivery)
            assertNull(decision.browserDestination)
            assertFalse(decision.enabled)
            assertFalse(isNativeEnabled(decision))
            assertFalse(requiresNetwork(decision))
        }
    }

    @Test
    fun authorsActivityLatestWorksIsConditionalOffAndNewsUpdatesIsBrowser() {
        val latestWorks = capabilityFor(MemberCapabilities.AUTHORS_ACTIVITY_LATEST_WORKS)
        assertEquals(CapabilityDelivery.ConditionalNative, latestWorks.delivery)
        assertEquals(BrowserDestination.AuthorsActivity, latestWorks.browserDestination)
        assertFalse(latestWorks.enabled)
        assertFalse(isNativeEnabled(latestWorks))
        assertFalse(requiresNetwork(latestWorks))

        val newsUpdates = capabilityFor(MemberCapabilities.AUTHORS_ACTIVITY_NEWS_UPDATES)
        assertEquals(CapabilityDelivery.Unavailable, newsUpdates.delivery)
        assertNull(newsUpdates.browserDestination)
        assertFalse(newsUpdates.enabled)
        assertFalse(isNativeEnabled(newsUpdates))
        assertFalse(requiresNetwork(newsUpdates))
    }

    @Test
    fun readingListsAreNativeReadOnlyWithBrowserFallbacksForMediaAndEdits() {
        val lists = capabilityFor(MemberCapabilities.WEBSITE_LISTS)
        assertEquals(CapabilityDelivery.Native, lists.delivery)
        assertEquals(BrowserDestination.Lists, lists.browserDestination)
        assertTrue(isNativeEnabled(lists))
        assertTrue(requiresNetwork(lists))

        val favoriteStories = capabilityFor(MemberCapabilities.FAVORITE_STORIES)
        assertEquals(CapabilityDelivery.Native, favoriteStories.delivery)
        assertEquals(BrowserDestination.FavoriteStories, favoriteStories.browserDestination)
        assertTrue(isNativeEnabled(favoriteStories))
        assertTrue(requiresNetwork(favoriteStories))

        val readLater = capabilityFor(MemberCapabilities.READ_LATER)
        assertEquals(CapabilityDelivery.Native, readLater.delivery)
        assertEquals(BrowserDestination.Lists, readLater.browserDestination)
        assertTrue(isNativeEnabled(readLater))
        assertTrue(requiresNetwork(readLater))

        val custom = capabilityFor(MemberCapabilities.CUSTOM_STORY_LISTS)
        assertEquals(CapabilityDelivery.Native, custom.delivery)
        assertEquals(BrowserDestination.Lists, custom.browserDestination)
        assertTrue(isNativeEnabled(custom))
        assertTrue(requiresNetwork(custom))

        val media = capabilityFor(MemberCapabilities.LIST_MEDIA_COLLECTIONS)
        assertEquals(CapabilityDelivery.Browser, media.delivery)
        assertEquals(BrowserDestination.Lists, media.browserDestination)
        assertFalse(isNativeEnabled(media))
        assertFalse(requiresNetwork(media))

        val edit = capabilityFor(MemberCapabilities.LIST_EDIT)
        assertEquals(CapabilityDelivery.Browser, edit.delivery)
        assertEquals(BrowserDestination.Lists, edit.browserDestination)
        assertFalse(isNativeEnabled(edit))
        assertFalse(requiresNetwork(edit))
    }

    @Test
    fun followingAndFollowersAreBrowserFirstAndConditionalOffByDefault() {
        val following = capabilityFor(MemberCapabilities.FOLLOWING)
        assertEquals(CapabilityDelivery.ConditionalNative, following.delivery)
        assertEquals(BrowserDestination.Following, following.browserDestination)
        assertFalse(following.enabled)
        assertFalse(isNativeEnabled(following))
        assertFalse(requiresNetwork(following))

        val followers = capabilityFor(MemberCapabilities.FOLLOWERS)
        assertEquals(CapabilityDelivery.ConditionalNative, followers.delivery)
        assertNull(followers.browserDestination)
        assertFalse(followers.enabled)
        assertFalse(isNativeEnabled(followers))
        assertFalse(requiresNetwork(followers))
    }

    @Test
    fun creatorSettingsAndSupportRowsMapToVerifiedNamedBrowserDestinations() {
        val expected = mapOf(
            MemberCapabilities.WORKS_CREATOR to BrowserDestination.WorksPublished,
            MemberCapabilities.SERIES_MANAGE to BrowserDestination.SeriesManage,
            MemberCapabilities.PROFILE to BrowserDestination.Profile,
            MemberCapabilities.EDITORS_PROGRAM to BrowserDestination.EditorsProgram,
            MemberCapabilities.HELP to BrowserDestination.Faq,
            MemberCapabilities.FAQ to BrowserDestination.Faq,
        )
        expected.forEach { (id, destination) ->
            val decision = capabilityFor(id)
            assertEquals(CapabilityDelivery.Browser, decision.delivery)
            assertEquals(destination, decision.browserDestination)
            assertTrue(decision.enabled)
            assertFalse(isNativeEnabled(decision))
            assertFalse(requiresNetwork(decision))
        }
        listOf(
            MemberCapabilities.OPTIONS,
            MemberCapabilities.NOTIFICATIONS,
            MemberCapabilities.FEEDBACK,
        ).forEach { id ->
            val decision = capabilityFor(id)
            assertEquals(CapabilityDelivery.Unavailable, decision.delivery)
            assertNull(decision.browserDestination)
            assertFalse(decision.enabled)
            assertFalse(isNativeEnabled(decision))
            assertFalse(requiresNetwork(decision))
        }
    }

    @Test
    fun publishedStoryLocalActionsAreNativeWithoutNetworkOrBrowserHandoff() {
        listOf(
            MemberCapabilities.STORY_READ_OPEN,
            MemberCapabilities.STORY_QUEUE,
            MemberCapabilities.STORY_LOCAL_SAVE,
            MemberCapabilities.STORY_DOWNLOAD_POLICY,
        ).forEach { id ->
            val decision = capabilityFor(id)
            assertEquals(CapabilityDelivery.Native, decision.delivery)
            assertTrue(decision.enabled)
            assertTrue(isNativeEnabled(decision))
            assertFalse(requiresNetwork(decision))
            assertNull(decision.browserDestination)
        }
    }

    @Test
    fun conditionalNativeStaysOffForMissingAndPartialEvidence() {
        val conditionalIds = listOf(
            MemberCapabilities.AUTHORS_ACTIVITY_LATEST_WORKS,
            MemberCapabilities.FOLLOWING,
            MemberCapabilities.FOLLOWERS,
        )
        val partials = listOf(
            CapabilityEvidence(),
            CapabilityEvidence(scope = "approved scope"),
            CapabilityEvidence(scope = "scope", source = "source", responseMeaning = "meaning", isolation = "account"),
            CapabilityEvidence(scope = " ", source = "source", responseMeaning = "meaning", isolation = "account", live = "live"),
        )
        conditionalIds.forEach { id ->
            (listOf<CapabilityEvidence?>(null) + partials).forEach { evidence ->
                val decision = capabilityFor(id, evidence)
                assertEquals(CapabilityDelivery.ConditionalNative, decision.delivery)
                assertFalse(decision.enabled)
                assertFalse(isNativeEnabled(decision))
                assertFalse(requiresNetwork(decision))
                if (id == MemberCapabilities.FOLLOWERS) {
                    assertNull(decision.browserDestination)
                } else {
                    assertNotNull(decision.browserDestination)
                    assertTrue(isApprovedBrowserDestination(decision.browserDestination!!.url))
                }
            }
        }
    }

    @Test
    fun conditionalNativeEnablesOnlyWithCompleteFivePartEvidence() {
        assertTrue(completeEvidence.isComplete)
        listOf(
            MemberCapabilities.AUTHORS_ACTIVITY_LATEST_WORKS,
            MemberCapabilities.FOLLOWING,
            MemberCapabilities.FOLLOWERS,
        ).forEach { id ->
            val decision = capabilityFor(id, completeEvidence)
            assertEquals(CapabilityDelivery.ConditionalNative, decision.delivery)
            assertTrue(decision.enabled)
            assertTrue(isNativeEnabled(decision))
            assertTrue(requiresNetwork(decision))
            assertTrue(isNativeEnabled(id, completeEvidence))
            assertTrue(requiresNetwork(id, completeEvidence))
        }
    }

    @Test
    fun unknownAndMissingCapabilitiesAreUnavailableHiddenWithoutNetwork() {
        listOf(null, "", "  ", "not_a_capability", "site_unknown").forEach { input ->
            val decision = capabilityFor(input)
            assertEquals("unknown", decision.capability)
            assertEquals(CapabilityDelivery.Unavailable, decision.delivery)
            assertNull(decision.browserDestination)
            assertFalse(decision.label.contains("control panel", ignoreCase = true))
            assertFalse(decision.enabled)
            assertFalse(isNativeEnabled(decision))
            assertFalse(requiresNetwork(decision))
            assertFalse(isNativeEnabled(input, completeEvidence))
            assertFalse(requiresNetwork(input, completeEvidence))
        }
    }

    @Test
    fun unknownCapabilityNeverEchoesInputOrInterpolatesUrlsOrSecrets() {
        val hostile = "https://evil.example/my/?token=eyJhbGciOi.secret#/activity/all"
        val decision = capabilityFor(hostile, completeEvidence)
        assertEquals("unknown", decision.capability)
        assertEquals(CapabilityDelivery.Unavailable, decision.delivery)
        assertNull(decision.browserDestination)
        assertFalse(decision.enabled)
        listOf(decision.capability, decision.label, decision.reason).forEach { text ->
            assertFalse(text.contains("evil", ignoreCase = true))
            assertFalse(text.contains("eyJ", ignoreCase = true))
            assertFalse(text.contains("secret", ignoreCase = true))
            assertFalse(text.contains("token", ignoreCase = true))
            assertFalse(text.contains("http", ignoreCase = true))
        }
    }

    @Test
    fun siteMutationsAreUnavailableNatively() {
        val decision = capabilityFor(MemberCapabilities.NATIVE_SITE_WRITES, completeEvidence)
        assertEquals(CapabilityDelivery.Unavailable, decision.delivery)
        assertFalse(decision.enabled)
        assertFalse(isNativeEnabled(decision))
        assertFalse(requiresNetwork(decision))
        assertNull(decision.browserDestination)
    }

    @Test
    fun allBrowserRowsNeverEnableNativeAndUseNamedApprovedDestinationsOnly() {
        expectedCapabilityIds
            .map { capabilityFor(it) }
            .filter { it.delivery == CapabilityDelivery.Browser }
            .forEach { decision ->
                assertTrue(decision.enabled)
                assertFalse(isNativeEnabled(decision))
                assertFalse(requiresNetwork(decision))
                val destination = decision.browserDestination
                assertNotNull(destination)
                assertTrue(destination != BrowserDestination.Account)
                assertTrue(isApprovedBrowserDestination(destination!!.url))
            }
    }

    @Test
    fun noCapabilityDecisionUsesTheGenericAccountRootDestination() {
        expectedCapabilityIds
            .map { capabilityFor(it, completeEvidence) }
            .forEach { decision ->
                assertTrue(
                    "Unexpected generic account destination for ${decision.capability}",
                    decision.browserDestination != BrowserDestination.Account,
                )
            }
    }

    @Test
    fun capabilityLookupIsCaseInsensitiveAndTrimmed() {
        assertEquals(
            capabilityFor(MemberCapabilities.PUBLISHED_ACTIVITY),
            capabilityFor("  PUBLISHED_ACTIVITY  "),
        )
    }

    @Test
    fun noDecisionContainsUrlsOrSecretLikeValues() {
        expectedCapabilityIds.map { capabilityFor(it, completeEvidence) }.forEach { decision ->
            listOf(decision.capability, decision.label, decision.reason).forEach { text ->
                assertFalse(text.contains("https://", ignoreCase = true))
                assertFalse(text.contains("http://", ignoreCase = true))
                assertFalse(text.contains("Bearer", ignoreCase = true))
                assertFalse(text.contains("eyJ", ignoreCase = true))
                assertFalse(text.contains("password", ignoreCase = true))
            }
        }
    }
}
