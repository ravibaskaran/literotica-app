package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellControlsPolicyTest {

    @Test
    fun appearanceThemeChoicesCoverEveryModeWithSingleSelection() {
        assertEquals(
            listOf("System", "Light", "Dark"),
            appearanceThemeChoices(ThemeMode.System).map { it.label },
        )
        for (mode in ThemeMode.entries) {
            val choices = appearanceThemeChoices(mode)
            assertEquals(ThemeMode.entries.size, choices.size)
            assertEquals(1, choices.count { it.selected })
            assertEquals(mode, choices.single { it.selected }.mode)
            assertEquals(choices.size, choices.map { it.label }.toSet().size)
            assertTrue(choices.all { it.label.isNotBlank() })
        }
    }

    @Test
    fun appearanceDensityChoicesPreserveLabelsBadgesAndSingleSelection() {
        val labels = appearanceDensityChoices(LayoutDensity.Compact)
        assertEquals(listOf("Compact", "Spacious"), labels.map { it.title })
        val compact = labels.single { it.density == LayoutDensity.Compact }
        val spacious = labels.single { it.density == LayoutDensity.Spacious }
        assertEquals("Default", compact.badge)
        assertNull(spacious.badge)
        assertTrue(compact.compactWire)
        assertFalse(spacious.compactWire)
        assertTrue(compact.description.isNotBlank())
        assertTrue(spacious.description.isNotBlank())
        assertTrue(compact.description != spacious.description)

        for (density in LayoutDensity.entries) {
            val choices = appearanceDensityChoices(density)
            assertEquals(LayoutDensity.entries.size, choices.size)
            assertEquals(1, choices.count { it.selected })
            assertEquals(density, choices.single { it.selected }.density)
        }
    }

    @Test
    fun appearanceDensityBadge_stacks_only_at_accessibility_font_scales() {
        assertFalse(appearanceDensityBadgeStacks(1f))
        assertFalse(appearanceDensityBadgeStacks(1.2f))
        assertTrue(appearanceDensityBadgeStacks(1.3f))
        assertTrue(appearanceDensityBadgeStacks(1.5f))
    }
}
