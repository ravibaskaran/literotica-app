package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutDensityAndChickletTest {

    @Test
    fun layout_density_defaults_to_compact_and_parses_safely() {
        assertEquals(LayoutDensity.Compact, parseLayoutDensity(null))
        assertEquals(LayoutDensity.Compact, parseLayoutDensity("Unknown"))
        assertEquals(LayoutDensity.Compact, parseLayoutDensity("Compact"))
        assertEquals(LayoutDensity.Spacious, parseLayoutDensity("Spacious"))
    }

    @Test
    fun density_tokens_match_baseline_contract() {
        val compact = densityTokensFor(LayoutDensity.Compact)
        val spacious = densityTokensFor(LayoutDensity.Spacious)

        assertEquals(16f, compact.gutter.value, 0.01f)
        assertEquals(20f, spacious.gutter.value, 0.01f)
        assertEquals(12f, compact.sectionGap.value, 0.01f)
        assertEquals(20f, spacious.sectionGap.value, 0.01f)
        assertEquals(8f, compact.rowVerticalPad.value, 0.01f)
        assertEquals(14f, spacious.rowVerticalPad.value, 0.01f)
        assertEquals(8f, compact.gridGap.value, 0.01f)
        assertEquals(12f, spacious.gridGap.value, 0.01f)
        assertEquals(36f, compact.jacketWidth.value, 0.01f)
        assertEquals(48f, compact.jacketHeight.value, 0.01f)
        assertEquals(46f, spacious.jacketWidth.value, 0.01f)
        assertEquals(62f, spacious.jacketHeight.value, 0.01f)
        assertEquals(48f, compact.minTouchTarget.value, 0.01f)
        assertEquals(48f, spacious.minTouchTarget.value, 0.01f)
    }

    @Test
    fun author_initials_handles_names_and_blanks() {
        assertEquals("?", authorInitials("   "))
        assertEquals("MC", authorInitials("M. Caldwell"))
        assertEquals("TB", authorInitials("tbonestales"))
        assertEquals("NH", authorInitials("N_Holloway"))
    }

    @Test
    fun all_chicklet_tones_pass_wcag_aa_contrast_in_light_and_dark() {
        for (dark in listOf(false, true)) {
            val tones = listOf(
                ChickletPalettes.topStories(dark),
                ChickletPalettes.contests(dark),
                ChickletPalettes.topTags(dark),
                ChickletPalettes.authors(dark),
                ChickletPalettes.hotPrimary(dark),
                ChickletPalettes.hotSecondary(dark),
                ChickletPalettes.selectedTag(dark),
                ChickletPalettes.normalTag(dark),
                ChickletPalettes.favorites(dark),
                ChickletPalettes.readLater(dark),
                ChickletPalettes.activity(dark),
                ChickletPalettes.lists(dark),
            )
            for (tone in tones) {
                val ratio = contrast(tone.ink, tone.fill)
                assertTrue(
                    "Expected WCAG AA >= 4.5 for dark=$dark fill=${tone.fill} ink=${tone.ink}, got $ratio",
                    ratio >= 4.5,
                )
            }
        }
    }
}
