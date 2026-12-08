package com.litapp.ui

import android.content.Context

/**
 * The reader palette options from the baseline: the app theme, then Paper,
 * Sepia and Night. The values for the three named palettes live in
 * ReaderPalettes.kt; AppTheme follows the app palette.
 */
enum class ReaderPaletteName { AppTheme, Paper, Sepia, Night }

/**
 * Reader typography and palette. One object, applied to every paragraph, so a
 * change reflows the whole work and the stored anchor is what restores the
 * reading position afterwards.
 */
data class ReaderSettings(
    val palette: ReaderPaletteName = ReaderPaletteName.AppTheme,
    /** Multiplier on the 21 sp base body size, from 15 sp to 28 sp. */
    val fontScale: Float = 1.0f,
    /** Multiplier on the body line height, from 1.2 to 1.9. */
    val lineSpacing: Float = 1.5f,
    /** Horizontal margin in dp, from 12 to 32. */
    val margin: Float = 20f,
) {
    companion object {
        /** The baseline's default body size, shown as "21 sp" in the reader settings render. */
        const val BASE_TEXT_SP = 21f

        val FONT_RANGE = 0.7f..1.35f
        val SPACING_RANGE = 1.2f..1.9f
        val MARGIN_RANGE = 12f..32f

        /** The baseline's text size steps, in sp. */
        val TEXT_SIZES = listOf(15f, 17f, 19f, 21f, 24f, 28f)
        val LINE_SPACINGS = listOf(1.2f, 1.35f, 1.5f, 1.7f, 1.9f)
        val MARGINS = listOf(12f, 16f, 20f, 24f, 32f)
    }
}

/** The app palette expressed as a reader palette, for the "Use app theme" option. */
fun appPaletteAsReader(app: Palette): ReaderPalette = ReaderPalette(
    name = ReaderPaletteName.AppTheme,
    background = app.bg,
    text = app.ink,
    muted = app.mut,
    accent = app.acc,
    rule = app.rule,
)

/**
 * Synchronous storage, for the same reason as the theme store: a cold start must
 * not flash the wrong typography.
 */
class ReaderSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("litapp", Context.MODE_PRIVATE)

    fun load(): ReaderSettings = ReaderSettings(
        palette = runCatching {
            ReaderPaletteName.valueOf(prefs.getString(KEY_PALETTE, ReaderPaletteName.AppTheme.name)!!)
        }.getOrDefault(ReaderPaletteName.AppTheme),
        fontScale = prefs.getFloat(KEY_FONT, 1.0f).coerceIn(ReaderSettings.FONT_RANGE),
        lineSpacing = prefs.getFloat(KEY_SPACING, 1.5f).coerceIn(ReaderSettings.SPACING_RANGE),
        margin = prefs.getFloat(KEY_MARGIN, 20f).coerceIn(ReaderSettings.MARGIN_RANGE),
    )

    fun save(settings: ReaderSettings) {
        prefs.edit()
            .putString(KEY_PALETTE, settings.palette.name)
            .putFloat(KEY_FONT, settings.fontScale.coerceIn(ReaderSettings.FONT_RANGE))
            .putFloat(KEY_SPACING, settings.lineSpacing.coerceIn(ReaderSettings.SPACING_RANGE))
            .putFloat(KEY_MARGIN, settings.margin.coerceIn(ReaderSettings.MARGIN_RANGE))
            .apply()
    }

    private companion object {
        const val KEY_PALETTE = "reader_palette"
        const val KEY_FONT = "reader_font_scale"
        const val KEY_SPACING = "reader_line_spacing"
        const val KEY_MARGIN = "reader_margin"
    }
}
