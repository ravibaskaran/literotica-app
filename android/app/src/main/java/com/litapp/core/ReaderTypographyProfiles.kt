package com.litapp.core

import java.util.Locale

/**
 * Pure-Kotlin reader typography/colour contract for TY-01. Every field is a
 * primitive or enum so it stays serialization-friendly and independent of
 * Android or Compose types; equality is provided by the data classes.
 */

enum class ReaderFontFamily { Serif, Sans, Monospace }

enum class ReaderTextAlignment { Start, Center, End, Justified }

enum class ReaderProfileMode { Day, Night }

/** Packed sRGB colour, written as 0xAARRGGBB. */
data class ReaderColor(val argb: Long) {
    init {
        require(argb in 0x00000000L..0xFFFFFFFFL) { "ARGB colour out of range: $argb" }
    }

    val alpha: Int get() = ((argb ushr 24) and 0xFFL).toInt()
    val red: Int get() = ((argb ushr 16) and 0xFFL).toInt()
    val green: Int get() = ((argb ushr 8) and 0xFFL).toInt()
    val blue: Int get() = (argb and 0xFFL).toInt()
}

/**
 * Reader colour roles for one profile. Defaults for the optional roles keep
 * callers that only customise background and body text concise.
 */
data class ReaderProfileColors(
    val background: ReaderColor,
    val text: ReaderColor,
    val muted: ReaderColor = text,
    val accent: ReaderColor = text,
    val rule: ReaderColor = muted,
)

/** Default colour roles from the current LitApp palettes and ReaderPalettes. */
object ReaderProfileColorsDefaults {
    val Day = ReaderProfileColors(
        background = ReaderColor(0xFFFAF7EF),
        text = ReaderColor(0xFF182E2C),
        muted = ReaderColor(0xFF52635E),
        accent = ReaderColor(0xFF913E2C),
        rule = ReaderColor(0xFFCCD0C2),
    )

    val Night = ReaderProfileColors(
        background = ReaderColor(0xFF14161A),
        text = ReaderColor(0xFFEAE6DC),
        muted = ReaderColor(0xFFADAAA1),
        accent = ReaderColor(0xFFE7A87A),
        rule = ReaderColor(0xFF3D434B),
    )

    val Paper = ReaderProfileColors(
        background = ReaderColor(0xFFF7F2E6),
        text = ReaderColor(0xFF23201A),
        muted = ReaderColor(0xFF54503F),
        accent = ReaderColor(0xFF98462B),
        rule = ReaderColor(0xFFC4BBA4),
    )

    val Sepia = ReaderProfileColors(
        background = ReaderColor(0xFFE9D9BE),
        text = ReaderColor(0xFF2F2318),
        muted = ReaderColor(0xFF5F4C34),
        accent = ReaderColor(0xFF85431F),
        rule = ReaderColor(0xFFB79C74),
    )
}

/** Pure WCAG contrast validation for reader body text. */
object ReaderContrast {
    const val MIN_BODY_TEXT_CONTRAST = 4.5

    fun relativeLuminance(color: ReaderColor): Double {
        fun channel(component: Int): Double {
            val value = component / 255.0
            return if (value <= 0.04045) value / 12.92
            else Math.pow((value + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    fun ratio(first: ReaderColor, second: ReaderColor): Double {
        val a = relativeLuminance(first)
        val b = relativeLuminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    fun bodyTextRatio(colors: ReaderProfileColors): Double = ratio(colors.text, colors.background)

    fun meetsBodyTextMinimum(colors: ReaderProfileColors): Boolean =
        bodyTextRatio(colors) >= MIN_BODY_TEXT_CONTRAST

    fun meetsBodyTextMinimum(text: ReaderColor, background: ReaderColor): Boolean =
        ratio(text, background) >= MIN_BODY_TEXT_CONTRAST

    /** Null when the colours are usable for body text, otherwise a user-safe reason. */
    fun validateBodyText(colors: ReaderProfileColors): String? =
        validateBodyText(colors.text, colors.background)

    fun validateBodyText(text: ReaderColor, background: ReaderColor): String? {
        if (text.alpha != 255 || background.alpha != 255) {
            return "Body text and background colours must be opaque."
        }
        val measured = ratio(text, background)
        if (measured >= MIN_BODY_TEXT_CONTRAST) return null
        val shown = String.format(Locale.US, "%.2f", measured)
        return "Body text contrast is ${shown}:1; choose at least 4.5:1 against the background."
    }
}

/** One day or night reading profile, with defaults matching the current reader. */
data class ReaderTypographyProfile(
    val fontFamily: ReaderFontFamily = ReaderFontFamily.Serif,
    val fontWeight: Int = DEFAULT_FONT_WEIGHT,
    val fontScale: Float = DEFAULT_FONT_SCALE,
    val lineSpacing: Float = DEFAULT_LINE_SPACING,
    val margin: Float = DEFAULT_MARGIN,
    val paragraphSpacing: Float = DEFAULT_PARAGRAPH_SPACING,
    val wordSpacing: Float = DEFAULT_WORD_SPACING,
    val characterSpacing: Float = DEFAULT_CHARACTER_SPACING,
    val alignment: ReaderTextAlignment = ReaderTextAlignment.Start,
    val colors: ReaderProfileColors = ReaderProfileColorsDefaults.Day,
) {
    fun validationError(): String? {
        if (!fontScale.isFinite() || fontScale !in FONT_SCALE_RANGE) {
            return "Text size must be between 15 sp and 28 sp."
        }
        if (!lineSpacing.isFinite() || lineSpacing !in LINE_SPACING_RANGE) {
            return "Line spacing must be between 1.2 and 1.9."
        }
        if (!margin.isFinite() || margin !in MARGIN_RANGE) {
            return "Side margins must be between 12 dp and 32 dp."
        }
        if (!paragraphSpacing.isFinite() || paragraphSpacing !in PARAGRAPH_SPACING_RANGE) {
            return "Paragraph spacing must be between 0 dp and 48 dp."
        }
        if (!wordSpacing.isFinite() || wordSpacing !in WORD_SPACING_RANGE) {
            return "Word spacing must be between 0 and 8 sp."
        }
        if (!characterSpacing.isFinite() || characterSpacing !in CHARACTER_SPACING_RANGE) {
            return "Character spacing must be between -0.5 sp and 4 sp."
        }
        if (fontWeight !in FONT_WEIGHT_RANGE) {
            return "Font weight must be between 100 and 900."
        }
        return ReaderContrast.validateBodyText(colors)
    }

    fun isValid(): Boolean = validationError() == null

    /** Clamps numeric values back into the supported ranges for legacy/preview use. */
    fun sanitized(): ReaderTypographyProfile = copy(
        fontWeight = if (fontWeight in FONT_WEIGHT_RANGE) fontWeight else DEFAULT_FONT_WEIGHT,
        fontScale = fontScale.finiteOrDefault(DEFAULT_FONT_SCALE).coerceIn(FONT_SCALE_RANGE),
        lineSpacing = lineSpacing.finiteOrDefault(DEFAULT_LINE_SPACING).coerceIn(LINE_SPACING_RANGE),
        margin = margin.finiteOrDefault(DEFAULT_MARGIN).coerceIn(MARGIN_RANGE),
        paragraphSpacing = paragraphSpacing.finiteOrDefault(DEFAULT_PARAGRAPH_SPACING)
            .coerceIn(PARAGRAPH_SPACING_RANGE),
        wordSpacing = wordSpacing.finiteOrDefault(DEFAULT_WORD_SPACING).coerceIn(WORD_SPACING_RANGE),
        characterSpacing = characterSpacing.finiteOrDefault(DEFAULT_CHARACTER_SPACING)
            .coerceIn(CHARACTER_SPACING_RANGE),
    )

    companion object {
        // Same defaults and ranges as ui.ReaderSettings and the current reader.
        const val DEFAULT_FONT_SCALE = 1.0f
        const val DEFAULT_LINE_SPACING = 1.5f
        const val DEFAULT_MARGIN = 20f
        const val DEFAULT_PARAGRAPH_SPACING = 18f // current 12 dp gap * default 1.5 line spacing
        const val DEFAULT_WORD_SPACING = 0f
        const val DEFAULT_CHARACTER_SPACING = 0f
        const val DEFAULT_FONT_WEIGHT = 400

        val FONT_SCALE_RANGE = 0.7f..1.35f
        val LINE_SPACING_RANGE = 1.2f..1.9f
        val MARGIN_RANGE = 12f..32f
        val PARAGRAPH_SPACING_RANGE = 0f..48f
        val WORD_SPACING_RANGE = 0f..8f
        val CHARACTER_SPACING_RANGE = -0.5f..4f
        val FONT_WEIGHT_RANGE = 100..900

        val Day = ReaderTypographyProfile(colors = ReaderProfileColorsDefaults.Day)
        val Night = ReaderTypographyProfile(colors = ReaderProfileColorsDefaults.Night)
    }
}

/** Non-destructive preview candidate for one day/night slot. */
data class ReaderTypographyPreview(
    val mode: ReaderProfileMode,
    val profile: ReaderTypographyProfile,
) {
    val validationError: String? get() = profile.validationError()
    val contrastError: String? get() = ReaderContrast.validateBodyText(profile.colors)
    val isValid: Boolean get() = validationError == null

    fun commit(profiles: ReaderTypographyProfiles): ReaderTypographyProfiles? =
        profiles.save(mode, profile)
}

/** Saved day/night profiles plus the active reading mode. */
data class ReaderTypographyProfiles(
    val day: ReaderTypographyProfile = ReaderTypographyProfile.Day,
    val night: ReaderTypographyProfile = ReaderTypographyProfile.Night,
    val active: ReaderProfileMode = ReaderProfileMode.Day,
) {
    fun profile(mode: ReaderProfileMode): ReaderTypographyProfile = when (mode) {
        ReaderProfileMode.Day -> day
        ReaderProfileMode.Night -> night
    }

    fun activeProfile(): ReaderTypographyProfile = profile(active)

    fun select(mode: ReaderProfileMode): ReaderTypographyProfiles = copy(active = mode)

    /** Shows a candidate without changing saved profiles. */
    fun preview(mode: ReaderProfileMode, candidate: ReaderTypographyProfile): ReaderTypographyPreview =
        ReaderTypographyPreview(mode = mode, profile = candidate)

    fun reset(mode: ReaderProfileMode): ReaderTypographyProfiles = when (mode) {
        ReaderProfileMode.Day -> copy(day = ReaderTypographyProfile.Day)
        ReaderProfileMode.Night -> copy(night = ReaderTypographyProfile.Night)
    }

    fun resetAll(): ReaderTypographyProfiles = Default

    /** Saves a valid candidate for [mode]; keeps [active] unchanged. Null if invalid. */
    fun save(mode: ReaderProfileMode, candidate: ReaderTypographyProfile): ReaderTypographyProfiles? {
        if (!candidate.isValid()) return null
        return when (mode) {
            ReaderProfileMode.Day -> copy(day = candidate)
            ReaderProfileMode.Night -> copy(night = candidate)
        }
    }

    fun saveAll(
        day: ReaderTypographyProfile,
        night: ReaderTypographyProfile,
    ): ReaderTypographyProfiles? =
        if (day.isValid() && night.isValid()) copy(day = day, night = night) else null

    companion object {
        val Default = ReaderTypographyProfiles()
    }
}

/** Snapshot of the legacy ui.ReaderSettings shape, without Android dependencies. */
data class LegacyReaderSettings(
    val palette: String? = null,
    val fontScale: Float? = null,
    val lineSpacing: Float? = null,
    val margin: Float? = null,
)

private const val LEGACY_PARAGRAPH_GAP_DP = 12f

/**
 * Migrates the existing single ReaderSettings into day/night profiles:
 * - missing/invalid legacy values keep the current defaults;
 * - out-of-range values clamp exactly like ReaderSettingsStore;
 * - legacy typography applies to both profiles, with paragraph spacing set to
 *   the old 12 dp * line spacing gap so existing layout does not change;
 * - palette maps to the day or night profile without dropping the other.
 */
fun migrateLegacyReaderSettings(
    palette: String? = null,
    fontScale: Float? = null,
    lineSpacing: Float? = null,
    margin: Float? = null,
    base: ReaderTypographyProfiles = ReaderTypographyProfiles.Default,
): ReaderTypographyProfiles {
    val legacyFontScale = fontScale?.takeIf { it.isFinite() }
        ?.coerceIn(ReaderTypographyProfile.FONT_SCALE_RANGE)
    val legacyLineSpacing = lineSpacing?.takeIf { it.isFinite() }
        ?.coerceIn(ReaderTypographyProfile.LINE_SPACING_RANGE)
    val legacyMargin = margin?.takeIf { it.isFinite() }
        ?.coerceIn(ReaderTypographyProfile.MARGIN_RANGE)

    fun ReaderTypographyProfile.migrated(): ReaderTypographyProfile {
        val resolvedLineSpacing = legacyLineSpacing ?: this.lineSpacing
        return copy(
            fontScale = legacyFontScale ?: this.fontScale,
            lineSpacing = resolvedLineSpacing,
            margin = legacyMargin ?: this.margin,
            paragraphSpacing = (LEGACY_PARAGRAPH_GAP_DP * resolvedLineSpacing)
                .coerceIn(ReaderTypographyProfile.PARAGRAPH_SPACING_RANGE),
        )
    }

    val day = base.day.migrated()
    val night = base.night.migrated()
    return when (palette?.trim()?.uppercase(Locale.US)) {
        "PAPER" -> base.copy(
            day = day.copy(colors = ReaderProfileColorsDefaults.Paper),
            night = night,
            active = ReaderProfileMode.Day,
        )
        "SEPIA" -> base.copy(
            day = day.copy(colors = ReaderProfileColorsDefaults.Sepia),
            night = night,
            active = ReaderProfileMode.Day,
        )
        "NIGHT" -> base.copy(
            day = day,
            night = night.copy(colors = ReaderProfileColorsDefaults.Night),
            active = ReaderProfileMode.Night,
        )
        else -> base.copy(
            day = day,
            night = night,
            active = ReaderProfileMode.Day,
        )
    }
}

fun migrateLegacyReaderSettings(
    legacy: LegacyReaderSettings,
    base: ReaderTypographyProfiles = ReaderTypographyProfiles.Default,
): ReaderTypographyProfiles = migrateLegacyReaderSettings(
    palette = legacy.palette,
    fontScale = legacy.fontScale,
    lineSpacing = legacy.lineSpacing,
    margin = legacy.margin,
    base = base,
)

private fun Float.finiteOrDefault(fallback: Float): Float =
    if (isFinite()) this else fallback
