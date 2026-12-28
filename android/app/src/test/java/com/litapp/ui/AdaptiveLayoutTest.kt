package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdaptiveLayoutTest {

    @Test
    fun navigation_layout_boundaries_choose_bars_and_content_caps() {
        assertEquals(NavigationLayout.BottomBar, navigationLayoutForWidth(599f))
        assertEquals(NavigationLayout.NavigationRail, navigationLayoutForWidth(600f))
        assertEquals(NavigationLayout.NavigationRail, navigationLayoutForWidth(840f))
        assertEquals(NavigationLayout.BottomBar, navigationLayoutForWidth(0f))
        assertEquals(NavigationLayout.BottomBar, navigationLayoutForWidth(-1f))
        assertEquals(NavigationLayout.BottomBar, navigationLayoutForWidth(-600f))

        assertNull(contentMaxWidthDp(NavigationLayout.BottomBar))
        assertNull(readerProseMaxWidthDp(NavigationLayout.BottomBar))
        assertEquals(640, contentMaxWidthDp(NavigationLayout.NavigationRail))
        assertEquals(560, readerProseMaxWidthDp(NavigationLayout.NavigationRail))
    }
}
