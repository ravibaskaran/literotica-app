package com.litapp.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {

    @Test
    fun every_palette_outline_clears_both_contrast_thresholds() {
        for (cover in CoverPalettes) {
            for (surface in listOf(LightPalette.bg, DarkPalette.bg)) {
                val outline = outlineFor(cover.paper, surface)
                if (outline == null) {
                    assertTrue(
                        "an outline is only skipped when the paper already separates",
                        contrast(cover.paper, surface) >= 3.0,
                    )
                } else {
                    assertTrue(
                        "outline must reach 3:1 against its paper",
                        contrast(outline, cover.paper) >= 3.0,
                    )
                    assertTrue(
                        "outline must reach 1.5:1 against the surface",
                        contrast(outline, surface) >= 1.5,
                    )
                }
            }
        }
    }

    @Test
    fun the_blending_paper_gets_an_outline() {
        // Palette 4 paper is 1.71:1 against the light background.
        val paper = CoverPalettes[4].paper
        assertNotNull(outlineFor(paper, LightPalette.bg))
        // Palette 0 paper separates clearly from the light background.
        assertNull(outlineFor(CoverPalettes[0].paper, LightPalette.bg))
    }

    @Test
    fun contrast_matches_known_values() {
        assertEquals(21.0, contrast(Color.Black, Color.White), 0.01)
        assertEquals(1.0, contrast(Color.White, Color.White), 0.01)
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
}
