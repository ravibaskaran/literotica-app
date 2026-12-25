package com.litapp.ui

import android.content.Context
import com.litapp.core.ReaderContrast
import com.litapp.core.ReaderFontFamily
import com.litapp.core.ReaderProfileColors
import com.litapp.core.ReaderProfileMode
import com.litapp.core.ReaderColor
import com.litapp.core.ReaderTextAlignment

/**
 * The reader palette options from the baseline: the app theme, then Paper,
 * Sepia and Night. The values for the three named palettes live in
 * ReaderPalettes.kt; AppTheme follows the app palette.
 */
enum class ReaderPaletteName { AppTheme, Paper, Sepia, Night }

enum class ReaderPageMode { Vertical, Paginated }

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
    val pageMode: ReaderPageMode = ReaderPageMode.Vertical,
    val profileMode: ReaderProfileMode = ReaderProfileMode.Day,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.Serif,
    val fontWeight: Int = 400,
    val paragraphSpacing: Float = 18f,
    val wordSpacing: Float = 0f,
    val characterSpacing: Float = 0f,
    val alignment: ReaderTextAlignment = ReaderTextAlignment.Start,
    /** Null keeps the selected palette colours; both custom colours are opaque ARGB. */
    val customBackgroundArgb: Long? = null,
    val customTextArgb: Long? = null,
) {
    val customContrastRatio: Double?
        get() {
            val background = customBackgroundArgb ?: return null
            val text = customTextArgb ?: return null
            return ReaderContrast.ratio(ReaderColor(text), ReaderColor(background))
        }

    val customColorsValid: Boolean
        get() {
            val background = customBackgroundArgb ?: return true
            val text = customTextArgb ?: return false
            return ReaderContrast.validateBodyText(ReaderColor(text), ReaderColor(background)) == null
        }

    fun withCustomColors(backgroundArgb: Long?, textArgb: Long?): ReaderSettings =
        if (backgroundArgb == null || textArgb == null) {
            copy(customBackgroundArgb = null, customTextArgb = null)
        } else {
            val colors = ReaderProfileColors(
                background = ReaderColor(backgroundArgb),
                text = ReaderColor(textArgb),
            )
            if (ReaderContrast.validateBodyText(colors) != null) this
            else copy(customBackgroundArgb = backgroundArgb, customTextArgb = textArgb)
        }

    companion object {
        /** The baseline's default body size, shown as "21 sp" in the reader settings render. */
        const val BASE_TEXT_SP = 21f

        val FONT_RANGE = 0.7f..1.35f
        val SPACING_RANGE = 1.2f..1.9f
        val MARGIN_RANGE = 12f..32f
        val PARAGRAPH_SPACING_RANGE = 6f..32f
        val WORD_SPACING_RANGE = 0f..8f
        val CHARACTER_SPACING_RANGE = 0f..2f

        /** The baseline's text size steps, in sp. */
        val TEXT_SIZES = listOf(15f, 17f, 19f, 21f, 24f, 28f)
        val LINE_SPACINGS = listOf(1.2f, 1.35f, 1.5f, 1.7f, 1.9f)
        val MARGINS = listOf(12f, 16f, 20f, 24f, 32f)
        val FONT_WEIGHTS = listOf(400, 500, 600)
        val PARAGRAPH_SPACINGS = listOf(8f, 12f, 18f, 24f, 30f)
        val WORD_SPACINGS = listOf(0f, 2f, 4f, 6f)
        val CHARACTER_SPACINGS = listOf(0f, 0.5f, 1f, 1.5f)

        /** Contrast-safe custom pairs: Warm Paper, Sepia Ink, Night Slate, High Contrast. */
        val CUSTOM_COLOR_PRESETS: List<Pair<String, Pair<Long, Long>>> = listOf(
            "Warm paper" to (0xFFF7F2E6L to 0xFF23201AL),
            "Sepia ink" to (0xFFE9D9BEL to 0xFF2F2318L),
            "Night slate" to (0xFF14161AL to 0xFFEAE6DCL),
            "High contrast" to (0xFF000000L to 0xFFFFFFFFL),
        )

        fun sanitized(settings: ReaderSettings): ReaderSettings {
            val scale = if (settings.fontScale.isFinite()) settings.fontScale.coerceIn(FONT_RANGE) else 1f
            val spacing = if (settings.lineSpacing.isFinite()) settings.lineSpacing.coerceIn(SPACING_RANGE) else 1.5f
            val margin = if (settings.margin.isFinite()) settings.margin.coerceIn(MARGIN_RANGE) else 20f
            val paragraph = if (settings.paragraphSpacing.isFinite()) settings.paragraphSpacing.coerceIn(PARAGRAPH_SPACING_RANGE) else 18f
            val word = if (settings.wordSpacing.isFinite()) settings.wordSpacing.coerceIn(WORD_SPACING_RANGE) else 0f
            val character = if (settings.characterSpacing.isFinite()) settings.characterSpacing.coerceIn(CHARACTER_SPACING_RANGE) else 0f
            val weight = settings.fontWeight.takeIf { it in FONT_WEIGHTS } ?: 400
            return settings.copy(
                fontScale = scale,
                lineSpacing = spacing,
                margin = margin,
                paragraphSpacing = paragraph,
                wordSpacing = word,
                characterSpacing = character,
                fontWeight = weight,
            ).let { if (it.customColorsValid) it else it.copy(customBackgroundArgb = null, customTextArgb = null) }
        }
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

    fun load(): ReaderSettings {
        val mode = runCatching {
            ReaderProfileMode.valueOf(prefs.getString(KEY_PROFILE_MODE, ReaderProfileMode.Day.name)!!)
        }.getOrDefault(ReaderProfileMode.Day)
        val legacy = loadLegacy(mode)
        val snapshot = loadProfile(mode)
        return ReaderSettings.sanitized(snapshot ?: legacy)
    }

    fun loadProfile(mode: ReaderProfileMode): ReaderSettings? {
        val prefix = profilePrefix(mode)
        if (!prefs.contains(prefix + KEY_FONT)) return null
        val palette = runCatching {
            ReaderPaletteName.valueOf(prefs.getString(prefix + KEY_PALETTE, ReaderPaletteName.AppTheme.name)!!)
        }.getOrDefault(ReaderPaletteName.AppTheme)
        return ReaderSettings.sanitized(
            ReaderSettings(
                palette = palette,
                fontScale = prefs.getFloat(prefix + KEY_FONT, 1.0f),
                lineSpacing = prefs.getFloat(prefix + KEY_SPACING, 1.5f),
                margin = prefs.getFloat(prefix + KEY_MARGIN, 20f),
                pageMode = runCatching {
                    ReaderPageMode.valueOf(prefs.getString(prefix + KEY_PAGE_MODE, ReaderPageMode.Vertical.name)!!)
                }.getOrDefault(ReaderPageMode.Vertical),
                profileMode = mode,
                fontFamily = runCatching {
                    ReaderFontFamily.valueOf(prefs.getString(prefix + KEY_FAMILY, ReaderFontFamily.Serif.name)!!)
                }.getOrDefault(ReaderFontFamily.Serif),
                fontWeight = prefs.getInt(prefix + KEY_WEIGHT, 400),
                paragraphSpacing = prefs.getFloat(prefix + KEY_PARAGRAPH, 18f),
                wordSpacing = prefs.getFloat(prefix + KEY_WORD, 0f),
                characterSpacing = prefs.getFloat(prefix + KEY_CHARACTER, 0f),
                alignment = runCatching {
                    ReaderTextAlignment.valueOf(prefs.getString(prefix + KEY_ALIGNMENT, ReaderTextAlignment.Start.name)!!)
                }.getOrDefault(ReaderTextAlignment.Start),
                customBackgroundArgb = optionalLong(prefix + KEY_BG),
                customTextArgb = optionalLong(prefix + KEY_TEXT),
            ),
        )
    }

    private fun loadLegacy(mode: ReaderProfileMode): ReaderSettings = ReaderSettings(
        palette = runCatching {
            ReaderPaletteName.valueOf(prefs.getString(KEY_PALETTE, ReaderPaletteName.AppTheme.name)!!)
        }.getOrDefault(ReaderPaletteName.AppTheme).let { palette ->
            if (mode == ReaderProfileMode.Night && palette == ReaderPaletteName.AppTheme && !prefs.contains(KEY_PALETTE)) {
                ReaderPaletteName.Night
            } else palette
        },
        fontScale = prefs.getFloat(KEY_FONT, 1.0f),
        lineSpacing = prefs.getFloat(KEY_SPACING, 1.5f),
        margin = prefs.getFloat(KEY_MARGIN, 20f),
        profileMode = mode,
    )

    fun save(settings: ReaderSettings) {
        val clean = ReaderSettings.sanitized(settings)
        val prefix = profilePrefix(clean.profileMode)
        val editor = prefs.edit()
            .putString(KEY_PROFILE_MODE, clean.profileMode.name)
            .putString(KEY_PALETTE, clean.palette.name)
            .putFloat(KEY_FONT, clean.fontScale)
            .putFloat(KEY_SPACING, clean.lineSpacing)
            .putFloat(KEY_MARGIN, clean.margin)
            .putString(prefix + KEY_PALETTE, clean.palette.name)
            .putFloat(prefix + KEY_FONT, clean.fontScale)
            .putFloat(prefix + KEY_SPACING, clean.lineSpacing)
            .putFloat(prefix + KEY_MARGIN, clean.margin)
            .putString(prefix + KEY_PAGE_MODE, clean.pageMode.name)
            .putString(prefix + KEY_FAMILY, clean.fontFamily.name)
            .putInt(prefix + KEY_WEIGHT, clean.fontWeight)
            .putFloat(prefix + KEY_PARAGRAPH, clean.paragraphSpacing)
            .putFloat(prefix + KEY_WORD, clean.wordSpacing)
            .putFloat(prefix + KEY_CHARACTER, clean.characterSpacing)
            .putString(prefix + KEY_ALIGNMENT, clean.alignment.name)
        if (clean.customBackgroundArgb != null && clean.customTextArgb != null) {
            editor.putLong(prefix + KEY_BG, clean.customBackgroundArgb)
            editor.putLong(prefix + KEY_TEXT, clean.customTextArgb)
        } else {
            editor.remove(prefix + KEY_BG)
            editor.remove(prefix + KEY_TEXT)
        }
        editor.apply()
    }

    private fun optionalLong(key: String): Long? =
        if (prefs.contains(key)) prefs.getLong(key, 0L) else null

    private fun profilePrefix(mode: ReaderProfileMode): String =
        if (mode == ReaderProfileMode.Day) "reader_day_" else "reader_night_"

    private companion object {
        const val KEY_PALETTE = "reader_palette"
        const val KEY_FONT = "reader_font_scale"
        const val KEY_SPACING = "reader_line_spacing"
        const val KEY_MARGIN = "reader_margin"
        const val KEY_PROFILE_MODE = "reader_profile_mode"
        const val KEY_PAGE_MODE = "page_mode"
        const val KEY_FAMILY = "family"
        const val KEY_WEIGHT = "weight"
        const val KEY_PARAGRAPH = "paragraph"
        const val KEY_WORD = "word"
        const val KEY_CHARACTER = "character"
        const val KEY_ALIGNMENT = "alignment"
        const val KEY_BG = "custom_bg"
        const val KEY_TEXT = "custom_text"
    }
}
