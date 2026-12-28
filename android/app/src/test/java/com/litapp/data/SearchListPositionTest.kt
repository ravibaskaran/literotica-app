package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchListPositionTest {
    @Test
    fun scroll_snapshot_restores_row_and_offset_and_rejects_negative_platform_values() {
        val searchState = SearchListPosition().save(index = 8, offset = 37)

        assertEquals(8, searchState.index)
        assertEquals(37, searchState.offset)
        assertEquals(SearchListPosition(), SearchListPosition().save(index = -1, offset = -10))
    }
}
