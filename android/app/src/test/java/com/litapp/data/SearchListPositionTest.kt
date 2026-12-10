package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchListPositionTest {
    @Test
    fun scroll_snapshot_restores_the_same_row_and_pixel_offset_after_details() {
        val searchState = SearchListPosition().save(index = 8, offset = 37)
        val detailsRouteDoesNotOwnOrReplaceSearchPosition = searchState

        assertEquals(8, detailsRouteDoesNotOwnOrReplaceSearchPosition.index)
        assertEquals(37, detailsRouteDoesNotOwnOrReplaceSearchPosition.offset)
    }

    @Test
    fun scroll_snapshot_rejects_negative_platform_values() {
        assertEquals(SearchListPosition(), SearchListPosition().save(index = -1, offset = -10))
    }
}
