package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class RandomAuthorsAndFormatTest {

    @Test
    fun formatCompactCountHandlesSmallAndThousands() {
        assertEquals("0", formatCompactCount(0))
        assertEquals("0", formatCompactCount(-5))
        assertEquals("7", formatCompactCount(7))
        assertEquals("999", formatCompactCount(999))
        assertEquals("1k", formatCompactCount(1000))
        assertEquals("1.5k", formatCompactCount(1500))
        assertEquals("90.3k", formatCompactCount(90344))
        assertEquals("120k", formatCompactCount(120000))
    }

    @Test
    fun formatCompactCountHandlesMillionsAndRoundingBoundary() {
        assertEquals("1.2m", formatCompactCount(1_200_000))
        assertEquals("2.5m", formatCompactCount(2_500_000))
        assertEquals("1m", formatCompactCount(999_999))
        assertNotEquals("1000k", formatCompactCount(999_999))
    }

    @Test
    fun buildAuthorDirectoryItemTrimsCleansAndClamps() {
        val item = buildAuthorDirectoryItem(
            userId = 42,
            username = "  jane_author  ",
            userTitle = "  null  ",
            bio = "  writes stories  ",
            storiesCount = -3,
            followersCount = 17,
            favoriteStoriesCount = -1,
            joinDate = " null ",
            lastUpdate = " 2026-12-20 ",
        )
        assertEquals(42, item.userId)
        assertEquals("jane_author", item.username)
        assertEquals("", item.userTitle)
        assertEquals("writes stories", item.bio)
        assertEquals(0, item.storiesCount)
        assertEquals(17, item.followersCount)
        assertEquals(0, item.favoriteStoriesCount)
        assertEquals("", item.joinDate)
        assertEquals("2026-12-20", item.lastUpdate)
        val blank = buildAuthorDirectoryItem(1, " ", "", "null", 0, 0, 0, null, null)
        assertEquals("", blank.username)
        assertEquals("", blank.bio)
    }

    @Test
    fun normalizeRandomAuthorsTrimsDropsBlankAndDedupesById() {
        val items = listOf(
            author(userId = 7, username = " Alice "),
            author(userId = 7, username = "alice-duplicate"),
            author(userId = 0, username = "  "),
            author(userId = 9, username = "Bob"),
        )
        val normalized = normalizeRandomAuthors(items)
        assertEquals(listOf("Alice", "Bob"), normalized.map { it.username })
        assertEquals(listOf(7, 9), normalized.map { it.userId })
    }

    @Test
    fun normalizeRandomAuthorsDedupesByLowercaseUsernameWhenIdMissing() {
        val items = listOf(
            author(userId = 0, username = "WriterOne"),
            author(userId = -1, username = "writerone"),
            author(userId = 0, username = "SecondWriter"),
        )
        val normalized = normalizeRandomAuthors(items)
        assertEquals(listOf("WriterOne", "SecondWriter"), normalized.map { it.username })
    }

    private fun author(userId: Int, username: String): LiveAuthorDirectoryItem =
        buildAuthorDirectoryItem(
            userId = userId,
            username = username,
            userTitle = "",
            bio = "",
            storiesCount = 0,
            followersCount = 0,
            favoriteStoriesCount = 0,
            joinDate = "",
            lastUpdate = "",
        )
}
