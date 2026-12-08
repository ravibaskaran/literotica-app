package com.litapp.ui

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPalettesTest {

    private val named = listOf(
        ReaderPaletteName.Paper,
        ReaderPaletteName.Sepia,
        ReaderPaletteName.Night,
    )

    @Test
    fun every_named_reader_palette_clears_its_contrast_thresholds() {
        for (name in named) {
            val palette = readerPalette(name, LightPalette)
            assertEquals("$name returns its own palette", name, palette.name)
            assertTrue(
                "$name text must reach 7:1 against its background",
                contrast(palette.text, palette.background) >= 7.0,
            )
            assertTrue(
                "$name muted text must reach 4.5:1 against its background",
                contrast(palette.muted, palette.background) >= 4.5,
            )
            assertTrue(
                "$name accent must reach 3:1 against its background",
                contrast(palette.accent, palette.background) >= 3.0,
            )
            assertTrue(
                "$name rule must reach 1.5:1 against its background",
                contrast(palette.rule, palette.background) >= 1.5,
            )
        }
    }

    @Test
    fun app_theme_returns_the_app_palette_itself() {
        for (app in listOf(LightPalette, DarkPalette)) {
            val palette = readerPalette(ReaderPaletteName.AppTheme, app)
            assertEquals(ReaderPaletteName.AppTheme, palette.name)
            assertEquals(app.bg, palette.background)
            assertEquals(app.ink, palette.text)
            assertEquals(app.mut, palette.muted)
            assertEquals(app.acc, palette.accent)
            assertEquals(app.rule, palette.rule)
        }
    }

    @Test
    fun the_three_backgrounds_are_visibly_distinct() {
        val backgrounds = named.map { readerPalette(it, LightPalette).background }
        for (first in backgrounds.indices) {
            for (second in first + 1 until backgrounds.size) {
                assertTrue(
                    "${named[first]} and ${named[second]} share a background",
                    backgrounds[first] != backgrounds[second],
                )
                assertTrue(
                    "${named[first]} and ${named[second]} differ by less than a tenth of relative luminance",
                    abs(luminance(backgrounds[first]) - luminance(backgrounds[second])) >= 0.1,
                )
            }
        }
    }
}
