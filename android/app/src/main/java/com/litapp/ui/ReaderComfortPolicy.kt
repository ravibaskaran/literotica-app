package com.litapp.ui

import androidx.compose.ui.graphics.Color
import com.litapp.core.ReaderFontFamily
import com.litapp.core.ReaderProfileMode
import com.litapp.core.ReaderTextAlignment
import kotlin.math.roundToInt

/** Approved page-theme order, shared by Aa and full settings. */
internal val READER_PAGE_THEME_ORDER = listOf(
    ReaderPaletteName.AppTheme,
    ReaderPaletteName.Paper,
    ReaderPaletteName.Night,
    ReaderPaletteName.Sepia,
)

internal const val READER_USE_THEME_LABEL = "Use theme"
internal const val READER_CUSTOM_COLORS_LABEL = "Custom colours"
internal const val READER_RESET_PROFILE_LABEL = "Reset this profile"

/** Two neutral passages used only to preview typography; no reading content. */
internal val READER_PREVIEW_PARAGRAPHS = listOf(
    "Only the lighthouse kept its little square of gold.",
    "The last boat crossed the bay. A gull followed in its wake.",
)

internal fun readerThemeLabel(name: ReaderPaletteName): String = when (name) {
    ReaderPaletteName.AppTheme -> "Match app"
    ReaderPaletteName.Paper -> "Paper"
    ReaderPaletteName.Sepia -> "Sepia"
    ReaderPaletteName.Night -> "Night"
}

/** Aa keeps Sepia hidden until active; full settings always shows all four themes. */
internal fun readerThemeChoices(settings: ReaderSettings, fullSettings: Boolean): List<ReaderPaletteName> =
    if (fullSettings || settings.palette == ReaderPaletteName.Sepia) {
        READER_PAGE_THEME_ORDER
    } else {
        READER_PAGE_THEME_ORDER.filterNot { it == ReaderPaletteName.Sepia }
    }

internal fun readerTypefaceLabel(family: ReaderFontFamily): String = when (family) {
    ReaderFontFamily.Serif -> "Serif"
    ReaderFontFamily.Sans -> "Sans"
    ReaderFontFamily.Monospace -> "Mono"
}

internal fun readerWeightLabel(weight: Int): String = when (weight) {
    500 -> "Medium"
    600 -> "Semibold"
    else -> "Regular"
}

internal fun readerAlignmentLabel(alignment: ReaderTextAlignment): String = when (alignment) {
    ReaderTextAlignment.Start -> "Start"
    ReaderTextAlignment.Center -> "Centre"
    ReaderTextAlignment.End -> "End"
    ReaderTextAlignment.Justified -> "Justified"
}

internal fun readerPageModeLabel(mode: ReaderPageMode): String = when (mode) {
    ReaderPageMode.Vertical -> "Scroll"
    ReaderPageMode.Paginated -> "Pages"
}

internal fun readerProfileModeLabel(mode: ReaderProfileMode): String = when (mode) {
    ReaderProfileMode.Day -> "Day"
    ReaderProfileMode.Night -> "Night"
}

private fun hasCustomColors(settings: ReaderSettings): Boolean =
    settings.customBackgroundArgb != null || settings.customTextArgb != null

internal fun readerCustomColorLabel(settings: ReaderSettings): String {
    val background = settings.customBackgroundArgb ?: return READER_CUSTOM_COLORS_LABEL
    val text = settings.customTextArgb ?: return READER_CUSTOM_COLORS_LABEL
    return ReaderSettings.CUSTOM_COLOR_PRESETS
        .firstOrNull { (_, colors) -> colors.first == background && colors.second == text }
        ?.first
        ?: READER_CUSTOM_COLORS_LABEL
}

internal fun readerPageColorsSummary(settings: ReaderSettings): String =
    if (hasCustomColors(settings)) readerCustomColorLabel(settings) else READER_USE_THEME_LABEL

internal fun readerPageAppearanceLabel(settings: ReaderSettings): String =
    if (hasCustomColors(settings)) readerCustomColorLabel(settings) else readerThemeLabel(settings.palette)

/** Explains that a custom colour pair still wins over the selected page theme. */
internal fun readerThemeOverrideNotice(settings: ReaderSettings, fullSettings: Boolean): String? {
    if (!hasCustomColors(settings)) return null
    val label = readerCustomColorLabel(settings)
    val sentence = if (label == READER_CUSTOM_COLORS_LABEL) {
        "$READER_CUSTOM_COLORS_LABEL override the page theme."
    } else {
        "$label overrides the page theme."
    }
    return if (fullSettings) {
        "$sentence Choose $READER_USE_THEME_LABEL to remove it."
    } else {
        "$sentence Change it in Page colours in full settings."
    }
}

internal data class ReaderPreviewStyle(
    val fontFamily: ReaderFontFamily,
    val fontWeight: Int,
    val fontSizeSp: Float,
    val lineHeightSp: Float,
    val alignment: ReaderTextAlignment,
    val characterSpacingSp: Float,
    val wordSpacingSp: Float,
    val marginDp: Float,
    val paragraphSpacingDp: Float,
)

internal fun readerPreviewStyle(settings: ReaderSettings): ReaderPreviewStyle {
    val size = ReaderSettings.BASE_TEXT_SP * settings.fontScale
    return ReaderPreviewStyle(
        fontFamily = settings.fontFamily,
        fontWeight = settings.fontWeight,
        fontSizeSp = size,
        lineHeightSp = size * settings.lineSpacing,
        alignment = settings.alignment,
        characterSpacingSp = settings.characterSpacing,
        wordSpacingSp = settings.wordSpacing,
        marginDp = settings.margin,
        paragraphSpacingDp = settings.paragraphSpacing,
    )
}

/** Applies the same custom background/text override the Reader prose column uses. */
internal fun readerEffectivePalette(settings: ReaderSettings, base: ReaderPalette): ReaderPalette =
    base.copy(
        background = settings.customBackgroundArgb?.let { Color(it) } ?: base.background,
        text = settings.customTextArgb?.let { Color(it) } ?: base.text,
    )

internal fun readerTextSizeValue(settings: ReaderSettings): String =
    "${(ReaderSettings.BASE_TEXT_SP * settings.fontScale).roundToInt()} sp"

internal fun readerLineSpacingValue(value: Float): String =
    "${(value * 100f).roundToInt() / 100f}×"

internal fun readerMarginValue(value: Float): String = "${value.roundToInt()} dp"

internal fun readerParagraphSpacingValue(value: Float): String = "${value.roundToInt()} dp"

internal fun readerWordSpacingValue(value: Float): String = "${value.roundToInt()} sp"

internal fun readerCharacterSpacingValue(value: Float): String = "$value sp"

internal enum class ReaderStepField(val label: String) {
    TextSize("Text size"),
    LineSpacing("Line spacing"),
    Margin("Side margins"),
    ParagraphSpacing("Paragraph spacing"),
    WordSpacing("Word spacing"),
    CharacterSpacing("Character spacing"),
}

internal data class ReaderStepperModel(
    val label: String,
    val value: String,
    val canDecrease: Boolean,
    val canIncrease: Boolean,
)

private fun stepsFor(field: ReaderStepField): List<Float> = when (field) {
    ReaderStepField.TextSize -> ReaderSettings.TEXT_SIZES
    ReaderStepField.LineSpacing -> ReaderSettings.LINE_SPACINGS
    ReaderStepField.Margin -> ReaderSettings.MARGINS
    ReaderStepField.ParagraphSpacing -> ReaderSettings.PARAGRAPH_SPACINGS
    ReaderStepField.WordSpacing -> ReaderSettings.WORD_SPACINGS
    ReaderStepField.CharacterSpacing -> ReaderSettings.CHARACTER_SPACINGS
}

private fun rawValue(settings: ReaderSettings, field: ReaderStepField): Float = when (field) {
    ReaderStepField.TextSize -> ReaderSettings.BASE_TEXT_SP * settings.fontScale
    ReaderStepField.LineSpacing -> settings.lineSpacing
    ReaderStepField.Margin -> settings.margin
    ReaderStepField.ParagraphSpacing -> settings.paragraphSpacing
    ReaderStepField.WordSpacing -> settings.wordSpacing
    ReaderStepField.CharacterSpacing -> settings.characterSpacing
}

internal fun readerStepper(settings: ReaderSettings, field: ReaderStepField): ReaderStepperModel {
    val availability = stepperAvailability(stepsFor(field), rawValue(settings, field))
    val value = when (field) {
        ReaderStepField.TextSize -> readerTextSizeValue(settings)
        ReaderStepField.LineSpacing -> readerLineSpacingValue(settings.lineSpacing)
        ReaderStepField.Margin -> readerMarginValue(settings.margin)
        ReaderStepField.ParagraphSpacing -> readerParagraphSpacingValue(settings.paragraphSpacing)
        ReaderStepField.WordSpacing -> readerWordSpacingValue(settings.wordSpacing)
        ReaderStepField.CharacterSpacing -> readerCharacterSpacingValue(settings.characterSpacing)
    }
    return ReaderStepperModel(
        label = field.label,
        value = value,
        canDecrease = availability.canDecrease,
        canIncrease = availability.canIncrease,
    )
}

internal fun stepReaderSetting(settings: ReaderSettings, field: ReaderStepField, delta: Int): ReaderSettings {
    val raw = rawValue(settings, field)
    val next = steppedValue(stepsFor(field), raw, delta)
    return when (field) {
        ReaderStepField.TextSize ->
            settings.copy(fontScale = next / ReaderSettings.BASE_TEXT_SP)
        ReaderStepField.LineSpacing -> settings.copy(lineSpacing = next)
        ReaderStepField.Margin -> settings.copy(margin = next)
        ReaderStepField.ParagraphSpacing -> settings.copy(paragraphSpacing = next)
        ReaderStepField.WordSpacing -> settings.copy(wordSpacing = next)
        ReaderStepField.CharacterSpacing -> settings.copy(characterSpacing = next)
    }
}

internal fun readerSpacingSummary(settings: ReaderSettings): String = listOf(
    "Margins ${readerMarginValue(settings.margin)}",
    "Paragraph ${readerParagraphSpacingValue(settings.paragraphSpacing)}",
    "Word ${readerWordSpacingValue(settings.wordSpacing)}",
    "Character ${readerCharacterSpacingValue(settings.characterSpacing)}",
).joinToString(" · ")

internal fun readerModeSummary(settings: ReaderSettings): String = readerPageModeLabel(settings.pageMode)

internal fun readerProfileSummary(settings: ReaderSettings): String = listOf(
    readerProfileModeLabel(settings.profileMode),
    readerTextSizeValue(settings),
    readerTypefaceLabel(settings.fontFamily),
    readerPageAppearanceLabel(settings),
).joinToString(" · ")
