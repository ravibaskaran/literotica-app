package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdaptiveLayoutTest {

    @Test
    fun navigation_layout_switches_at_600dp() {
        assertEquals(NavigationLayout.BottomBar, navigationLayoutForWidth(599f))
        assertEquals(NavigationLayout.NavigationRail, navigationLayoutForWidth(600f))
        assertEquals(NavigationLayout.NavigationRail, navigationLayoutForWidth(840f))
    }

    @Test
    fun navigation_layout_treats_negative_and_zero_width_as_bottom_bar() {
        assertEquals(NavigationLayout.BottomBar, navigationLayoutForWidth(0f))
        assertEquals(NavigationLayout.BottomBar, navigationLayoutForWidth(-1f))
        assertEquals(NavigationLayout.BottomBar, navigationLayoutForWidth(-600f))
    }

    @Test
    fun bottom_bar_layout_has_no_width_caps() {
        assertNull(contentMaxWidthDp(NavigationLayout.BottomBar))
        assertNull(readerProseMaxWidthDp(NavigationLayout.BottomBar))
    }

    @Test
    fun navigation_rail_layout_caps_content_and_reader_prose() {
        assertEquals(640, contentMaxWidthDp(NavigationLayout.NavigationRail))
        assertEquals(560, readerProseMaxWidthDp(NavigationLayout.NavigationRail))
    }
}
