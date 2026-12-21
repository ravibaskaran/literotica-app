package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthorProfileExtrasTest {

    @Test
    fun sanitizeExternalHomepageRejectsUnsafeOrIncompleteValues() {
        assertNull(sanitizeExternalHomepage(null))
        assertNull(sanitizeExternalHomepage(""))
        assertNull(sanitizeExternalHomepage("   "))
        assertNull(sanitizeExternalHomepage("null"))
        assertNull(sanitizeExternalHomepage("NULL"))
        assertNull(sanitizeExternalHomepage("http://example.com"))
        assertNull(sanitizeExternalHomepage("http://"))
        assertNull(sanitizeExternalHomepage("https://"))
        assertNull(sanitizeExternalHomepage("https:///path"))
        assertNull(sanitizeExternalHomepage("javascript:alert(1)"))
        assertNull(sanitizeExternalHomepage("https://exa mple.com"))
    }

    @Test
    fun sanitizeExternalHomepageAcceptsCleanHttpsUrls() {
        assertEquals("https://example.com", sanitizeExternalHomepage("https://example.com"))
        assertEquals("https://example.com", sanitizeExternalHomepage("  https://example.com  "))
        assertEquals(
            "https://example.com/path?q=1",
            sanitizeExternalHomepage("https://example.com/path?q=1"),
        )
        assertEquals("HTTPS://example.com", sanitizeExternalHomepage("HTTPS://example.com"))
    }

    @Test
    fun authorBrowserUrlsRejectBlankUsernames() {
        assertNull(authorContactUrl(""))
        assertNull(authorContactUrl("   "))
        assertNull(authorFavoritesUrl(""))
        assertNull(authorFavoritesUrl("   "))
    }

    @Test
    fun authorBrowserUrlsBuildPinnedLiteroticaLinks() {
        assertEquals("https://www.literotica.com/authors/JaneDoe", authorContactUrl("JaneDoe"))
        assertEquals("https://www.literotica.com/authors/JaneDoe/favorites", authorFavoritesUrl("JaneDoe"))
        assertEquals("https://www.literotica.com/authors/JaneDoe", authorContactUrl("  JaneDoe  "))
        assertEquals("https://www.literotica.com/authors/JaneDoe/favorites", authorFavoritesUrl("  JaneDoe  "))
    }

    @Test
    fun authorBrowserUrlsEncodeSpacesAndSpecialCharacters() {
        val contact = authorContactUrl("Jane Doe")
        val favorites = authorFavoritesUrl("Jane Doe")
        assertEquals("https://www.literotica.com/authors/Jane%20Doe", contact)
        assertEquals("https://www.literotica.com/authors/Jane%20Doe/favorites", favorites)
        assertFalse(contact.orEmpty().contains(" "))
        assertFalse(favorites.orEmpty().contains(" "))

        val special = authorContactUrl("Jane/Doe ?")
        assertEquals("https://www.literotica.com/authors/Jane%2FDoe%20%3F", special)
        assertFalse(special.orEmpty().contains(" "))
    }

    @Test
    fun authorProfileStatsOmitsZeroCounts() {
        val zeroProfile = LiveAuthorProfile(
            userId = 1,
            username = "nobody",
            bio = "",
            storiesCount = 0,
            seriesCount = 0,
        )
        assertTrue(authorProfileStats(zeroProfile).isEmpty())

        val mixed = zeroProfile.copy(
            storiesCount = 5,
            followersCount = 0,
            submissionsCount = 0,
            followingsCount = 2,
            commentsCount = 0,
            favoriteStoriesCount = 1,
        )
        assertEquals(
            listOf("Submissions" to 5, "Following" to 2, "Fav stories" to 1),
            authorProfileStats(mixed),
        )
    }

    @Test
    fun authorProfileStatsKeepOrderAndPreferSubmissionsCount() {
        val profile = LiveAuthorProfile(
            userId = 7,
            username = "writer",
            bio = "",
            storiesCount = 5,
            seriesCount = 3,
            followersCount = 100,
            submissionsCount = 12,
            followingsCount = 3,
            commentsCount = 7,
            favoriteStoriesCount = 9,
        )
        assertEquals(
            listOf(
                "Submissions" to 12,
                "Followers" to 100,
                "Following" to 3,
                "Comments" to 7,
                "Fav stories" to 9,
            ),
            authorProfileStats(profile),
        )
    }

    @Test
    fun buildLiveAuthorProfileCleansStringsAndStripsHtml() {
        val profile = buildLiveAuthorProfile(
            userId = 42,
            username = "  Jane Doe  ",
            bio = " <p>Hello <b>world</b> &amp; friends</p> ",
            storiesCount = -3,
            seriesCount = -1,
            submissionsCount = 7,
            followersCount = -2,
            followingsCount = 4,
            commentsCount = -9,
            favoriteStoriesCount = 6,
            joinDate = " null ",
            location = "  In the void  ",
            homepage = " http://thewifegames.com ",
            userTitle = "  Author  ",
        )
        assertEquals(42, profile.userId)
        assertEquals("Jane Doe", profile.username)
        assertEquals("Hello world & friends", profile.bio)
        assertEquals(7, profile.storiesCount)
        assertEquals(0, profile.seriesCount)
        assertEquals(7, profile.submissionsCount)
        assertEquals(0, profile.followersCount)
        assertEquals(4, profile.followingsCount)
        assertEquals(0, profile.commentsCount)
        assertEquals(6, profile.favoriteStoriesCount)
        assertEquals("", profile.joinDate)
        assertEquals("In the void", profile.location)
        assertEquals("http://thewifegames.com", profile.homepage)
        assertEquals("Author", profile.userTitle)
    }

    @Test
    fun buildLiveAuthorProfileMapsNullStringsAndKeepsExistingStoryCount() {
        val profile = buildLiveAuthorProfile(
            userId = 3,
            username = "null",
            bio = "null",
            storiesCount = 10,
            seriesCount = 2,
            submissionsCount = 4,
            followersCount = 3,
            followingsCount = 1,
            commentsCount = 2,
            favoriteStoriesCount = 5,
            joinDate = null,
            location = null,
            homepage = "null",
            userTitle = "NULL",
        )
        assertEquals("", profile.username)
        assertEquals("", profile.bio)
        assertEquals(10, profile.storiesCount)
        assertEquals(4, profile.submissionsCount)
        assertEquals(2, profile.seriesCount)
        assertEquals("", profile.joinDate)
        assertEquals("", profile.location)
        assertEquals("", profile.homepage)
        assertEquals("", profile.userTitle)
    }
}
