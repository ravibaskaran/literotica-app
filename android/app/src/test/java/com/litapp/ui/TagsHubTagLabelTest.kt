package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TagsHubTagLabelTest {

    @Test
    fun single_tap_tile_describes_the_navigation_action() {
        assertEquals("Search stories tagged office", tagsHubTagA11yLabel("office", 42, multiSelect = false))
    }

    @Test
    fun multi_select_tile_reports_label_and_count_without_duplicating_selected_state() {
        assertEquals("office, 42 stories", tagsHubTagA11yLabel("office", 42, multiSelect = true))
        assertEquals("office", tagsHubTagA11yLabel("office", 0, multiSelect = true))
    }
}
