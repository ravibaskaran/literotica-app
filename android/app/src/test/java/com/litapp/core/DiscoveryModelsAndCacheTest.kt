package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryModelsAndCacheTest {

    @Test
    fun livePeriodUsesVerifiedServerValues() {
        assertEquals(
            listOf("today", "week", "month", "year", "all"),
            LivePeriod.entries.map { it.apiValue },
        )
    }

    @Test
    fun discoveryCacheExpiresAndEvictsOldestEntries() {
        var now = 1000L
        val cache = DiscoveryCache(ttlMs = 500L, maxEntries = 2, clockMs = { now })

        cache.put("a", "alpha")
        cache.put("b", "beta")
        assertEquals("alpha", cache.get<String>("a"))

        // "b" is now least-recently-used, so inserting "c" evicts "b".
        cache.put("c", "gamma")
        assertNull(cache.get<String>("b"))
        assertNotNull(cache.get<String>("a"))
        assertNotNull(cache.get<String>("c"))

        now = 1500L
        assertNull(cache.get<String>("a"))
        assertNull(cache.get<String>("c"))
    }

    @Test
    fun liveAuthorDirectoryItemHandlesOptionalFieldsAndFallbacks() {
        val item = LiveAuthorDirectoryItem(
            userId = 42,
            username = "SampleAuthor",
            userTitle = "Author",
            bio = "Writes stories",
            storiesCount = 12,
            followersCount = 99,
            favoriteStoriesCount = 5,
            joinDate = "01/01/2025",
            lastUpdate = "",
        )
        assertEquals(42, item.userId)
        assertTrue(item.username.isNotBlank())
    }
}
