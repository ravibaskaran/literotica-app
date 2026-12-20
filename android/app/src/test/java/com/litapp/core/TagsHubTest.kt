package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TagsHubTest {

    @Test
    fun filterAndSortTagsExcludesBannedAndSupportsBothSorts() {
        val tags = listOf(
            LiveTag(1, "romance", 120, 0),
            LiveTag(2, "banned-tag", 999, 1),
            LiveTag(3, "romcom", 120, 0),
            LiveTag(4, "adventure", 300, 0),
        )

        assertEquals(
            listOf("adventure", "romance", "romcom"),
            filterAndSortTags(tags, "", TagSort.MostUsed).map { it.tag },
        )
        assertEquals(
            listOf("adventure", "romance", "romcom"),
            filterAndSortTags(tags, "", TagSort.Alphabetical).map { it.tag },
        )
        assertEquals(
            listOf("romance", "romcom"),
            filterAndSortTags(tags, "ROM", TagSort.Alphabetical).map { it.tag },
        )
    }
}
