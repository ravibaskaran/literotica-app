package com.litapp.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {

    @Test
    fun contrast_matches_known_values() {
        assertEquals(21.0, contrast(Color.Black, Color.White), 0.01)
        assertEquals(1.0, contrast(Color.White, Color.White), 0.01)
        // Palette 4 paper against the light background: the baseline draws no
        // keyline here, and this is the measured separation the owner is asked about.
        assertEquals(1.71, contrast(Color(0xFFD5BD88), LightPalette.bg), 0.02)
    }

    @Test
    fun text_roles_pass_their_thresholds_in_both_palettes() {
        for (palette in listOf(LightPalette, DarkPalette)) {
            assertTrue(contrast(palette.ink, palette.bg) >= 4.5)
            assertTrue(contrast(palette.mut, palette.bg) >= 4.5)
            assertTrue(contrast(palette.on, palette.act) >= 4.5)
        }
    }

    @Test
    fun palette_hash_selection_handles_int_min_value_without_crashing() {
        val key = "polygenelubricants"
        assertEquals(Int.MIN_VALUE, key.lowercase().hashCode())
        // floorMod(Int.MIN_VALUE, 5) = 2: light spine, dark spine and avatar fill index 2.
        assertEquals(Color(0xFF334C5C), ChickletPalettes.spineColorForKey(key, dark = false))
        assertEquals(Color(0xFF7A98AA), ChickletPalettes.spineColorForKey(key, dark = true))
        assertEquals(Color(0xFF384B58), ChickletPalettes.avatarFillForKey(key))
        for (sample in listOf("", "a", "zz", "Category", "Ångström", "polygenelubricants")) {
            val light = ChickletPalettes.spineColorForKey(sample, dark = false)
            val dark = ChickletPalettes.spineColorForKey(sample, dark = true)
            val avatar = ChickletPalettes.avatarFillForKey(sample)
            assertEquals(light, ChickletPalettes.spineColorForKey(sample.uppercase(), dark = false))
            assertEquals(dark, ChickletPalettes.spineColorForKey(sample.uppercase(), dark = true))
            assertEquals(avatar, ChickletPalettes.avatarFillForKey(sample.uppercase()))
        }
    }

    @Test
    fun materialColorSchemeMapsLitAppRolesInBothThemes() {
        for ((palette, dark) in listOf(LightPalette to false, DarkPalette to true)) {
            val scheme = materialColorScheme(palette, dark)
            assertEquals(palette.act, scheme.primary)
            assertEquals(palette.on, scheme.onPrimary)
            assertEquals(palette.bg, scheme.background)
            assertEquals(palette.bg, scheme.surface)
            assertEquals(palette.ink, scheme.onSurface)
            assertEquals(palette.panel, scheme.surfaceVariant)
            assertEquals(palette.panel, scheme.surfaceContainer)
            assertEquals(palette.bg, scheme.surfaceContainerLow)
            assertEquals(palette.rule, scheme.outline)
            assertEquals(palette.acc, scheme.error)
        }
    }
}
