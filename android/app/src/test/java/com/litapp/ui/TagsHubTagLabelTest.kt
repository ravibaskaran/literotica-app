package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TagsHubTagLabelTest {

    @Test
    fun tag_tile_a11y_label_describes_action_or_reports_label_and_count() {
        assertEquals("Search stories tagged office, 42 stories", tagsHubTagA11yLabel("office", 42, multiSelect = false))
        assertEquals("office, 42 stories", tagsHubTagA11yLabel("office", 42, multiSelect = true))
        assertEquals("office", tagsHubTagA11yLabel("office", 0, multiSelect = true))
    }
}
