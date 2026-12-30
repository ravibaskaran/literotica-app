package com.litapp.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.litapp.core.ReaderFontFamily
import com.litapp.core.ReaderProfileMode
import com.litapp.core.ReaderTextAlignment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderSettingsPolicyTest {

    @Test
    fun stepper_models_preserve_labels_units_and_default_endpoints() {
        val settings = ReaderSettings()

        val size = readerStepper(settings, ReaderStepField.TextSize)
        assertEquals("Text size", size.label)
        assertEquals("21 sp", size.value)
        assertTrue(size.canDecrease)
        assertTrue(size.canIncrease)

        val line = readerStepper(settings, ReaderStepField.LineSpacing)
        assertEquals("Line spacing", line.label)
        assertEquals("1.5×", line.value)
        assertTrue(line.canDecrease)
        assertTrue(line.canIncrease)

        val margin = readerStepper(settings, ReaderStepField.Margin)
        assertEquals("Side margins", margin.label)
        assertEquals("20 dp", margin.value)
        assertTrue(margin.canDecrease)
        assertTrue(margin.canIncrease)

        val paragraph = readerStepper(settings, ReaderStepField.ParagraphSpacing)
        assertEquals("Paragraph spacing", paragraph.label)
        assertEquals("18 dp", paragraph.value)
        assertTrue(paragraph.canDecrease)
        assertTrue(paragraph.canIncrease)

        val word = readerStepper(settings, ReaderStepField.WordSpacing)
        assertEquals("Word spacing", word.label)
        assertEquals("0 sp", word.value)
        assertFalse(word.canDecrease)
        assertTrue(word.canIncrease)

        val character = readerStepper(settings, ReaderStepField.CharacterSpacing)
        assertEquals("Character spacing", character.label)
        assertEquals("0.0 sp", character.value)
        assertFalse(character.canDecrease)
        assertTrue(character.canIncrease)
    }

    @Test
    fun stepper_boundaries_disable_endpoints_and_clamp() {
        val low = ReaderSettings(
            fontScale = 15f / ReaderSettings.BASE_TEXT_SP,
            lineSpacing = 1.2f,
            margin = 12f,
            paragraphSpacing = 8f,
            wordSpacing = 0f,
            characterSpacing = 0f,
        )
        val lowSize = readerStepper(low, ReaderStepField.TextSize)
        assertEquals("15 sp", lowSize.value)
        assertFalse(lowSize.canDecrease)
        assertTrue(lowSize.canIncrease)
        assertFalse(readerStepper(low, ReaderStepField.LineSpacing).canDecrease)
        assertFalse(readerStepper(low, ReaderStepField.Margin).canDecrease)
        assertFalse(readerStepper(low, ReaderStepField.ParagraphSpacing).canDecrease)
        assertFalse(readerStepper(low, ReaderStepField.WordSpacing).canDecrease)
        assertFalse(readerStepper(low, ReaderStepField.CharacterSpacing).canDecrease)
        ReaderStepField.entries.forEach { field ->
            assertEquals(low, stepReaderSetting(low, field, -1))
        }

        val high = ReaderSettings(
            fontScale = 28f / ReaderSettings.BASE_TEXT_SP,
            lineSpacing = 1.9f,
            margin = 32f,
            paragraphSpacing = 30f,
            wordSpacing = 6f,
            characterSpacing = 1.5f,
        )
        val highSize = readerStepper(high, ReaderStepField.TextSize)
        assertEquals("28 sp", highSize.value)
        assertTrue(highSize.canDecrease)
        assertFalse(highSize.canIncrease)
        assertFalse(readerStepper(high, ReaderStepField.LineSpacing).canIncrease)
        assertFalse(readerStepper(high, ReaderStepField.Margin).canIncrease)
        assertFalse(readerStepper(high, ReaderStepField.ParagraphSpacing).canIncrease)
        assertFalse(readerStepper(high, ReaderStepField.WordSpacing).canIncrease)
        assertFalse(readerStepper(high, ReaderStepField.CharacterSpacing).canIncrease)
        assertEquals("1.9×", readerStepper(high, ReaderStepField.LineSpacing).value)
        assertEquals("32 dp", readerStepper(high, ReaderStepField.Margin).value)
        assertEquals("30 dp", readerStepper(high, ReaderStepField.ParagraphSpacing).value)
        assertEquals("6 sp", readerStepper(high, ReaderStepField.WordSpacing).value)
        assertEquals("1.5 sp", readerStepper(high, ReaderStepField.CharacterSpacing).value)
        ReaderStepField.entries.forEach { field ->
            assertEquals(high, stepReaderSetting(high, field, 1))
        }
    }

    @Test
    fun stepper_walks_through_exact_numeric_steps() {
        val start = ReaderSettings(
            fontScale = 15f / ReaderSettings.BASE_TEXT_SP,
            lineSpacing = 1.2f,
            margin = 12f,
            paragraphSpacing = 8f,
            wordSpacing = 0f,
            characterSpacing = 0f,
        )
        val sizeNext = stepReaderSetting(start, ReaderStepField.TextSize, 1)
        assertEquals(17f, ReaderSettings.BASE_TEXT_SP * sizeNext.fontScale, 0.0001f)
        val sizeAgain = stepReaderSetting(sizeNext, ReaderStepField.TextSize, 1)
        assertEquals(19f, ReaderSettings.BASE_TEXT_SP * sizeAgain.fontScale, 0.0001f)
        assertEquals(1.35f, stepReaderSetting(start, ReaderStepField.LineSpacing, 1).lineSpacing, 0.0001f)
        assertEquals(16f, stepReaderSetting(start, ReaderStepField.Margin, 1).margin, 0.0001f)
        assertEquals(12f, stepReaderSetting(start, ReaderStepField.ParagraphSpacing, 1).paragraphSpacing, 0.0001f)
        assertEquals(2f, stepReaderSetting(start, ReaderStepField.WordSpacing, 1).wordSpacing, 0.0001f)
        assertEquals(0.5f, stepReaderSetting(start, ReaderStepField.CharacterSpacing, 1).characterSpacing, 0.0001f)
    }

    @Test
    fun stepper_handles_older_values_between_steps_from_nearest_step() {
        val old = ReaderSettings(
            fontScale = 18f / ReaderSettings.BASE_TEXT_SP,
            lineSpacing = 1.6f,
            margin = 18f,
            paragraphSpacing = 20f,
            wordSpacing = 3f,
            characterSpacing = 0.75f,
        )
        assertEquals("18 sp", readerStepper(old, ReaderStepField.TextSize).value)
        assertEquals("1.6×", readerStepper(old, ReaderStepField.LineSpacing).value)
        assertEquals("18 dp", readerStepper(old, ReaderStepField.Margin).value)
        assertEquals("20 dp", readerStepper(old, ReaderStepField.ParagraphSpacing).value)
        assertEquals("3 sp", readerStepper(old, ReaderStepField.WordSpacing).value)
        assertEquals("0.75 sp", readerStepper(old, ReaderStepField.CharacterSpacing).value)

        // Nearest step index ties keep the lower step, matching the shared helper.
        assertEquals(
            19f,
            ReaderSettings.BASE_TEXT_SP * stepReaderSetting(old, ReaderStepField.TextSize, 1).fontScale,
            0.0001f,
        )
        assertEquals(
            15f,
            ReaderSettings.BASE_TEXT_SP * stepReaderSetting(old, ReaderStepField.TextSize, -1).fontScale,
            0.0001f,
        )
        assertEquals(1.7f, stepReaderSetting(old, ReaderStepField.LineSpacing, 1).lineSpacing, 0.0001f)
        assertEquals(1.35f, stepReaderSetting(old, ReaderStepField.LineSpacing, -1).lineSpacing, 0.0001f)
        assertEquals(20f, stepReaderSetting(old, ReaderStepField.Margin, 1).margin, 0.0001f)
        assertEquals(12f, stepReaderSetting(old, ReaderStepField.Margin, -1).margin, 0.0001f)
        assertEquals(24f, stepReaderSetting(old, ReaderStepField.ParagraphSpacing, 1).paragraphSpacing, 0.0001f)
        assertEquals(12f, stepReaderSetting(old, ReaderStepField.ParagraphSpacing, -1).paragraphSpacing, 0.0001f)
        assertEquals(4f, stepReaderSetting(old, ReaderStepField.WordSpacing, 1).wordSpacing, 0.0001f)
        assertEquals(0f, stepReaderSetting(old, ReaderStepField.WordSpacing, -1).wordSpacing, 0.0001f)
        assertEquals(1f, stepReaderSetting(old, ReaderStepField.CharacterSpacing, 1).characterSpacing, 0.0001f)
        assertEquals(0f, stepReaderSetting(old, ReaderStepField.CharacterSpacing, -1).characterSpacing, 0.0001f)
    }

    @Test
    fun stepping_one_field_preserves_every_other_setting() {
        val base = ReaderSettings(
            palette = ReaderPaletteName.Paper,
            fontScale = 24f / ReaderSettings.BASE_TEXT_SP,
            lineSpacing = 1.7f,
            margin = 24f,
            pageMode = ReaderPageMode.Paginated,
            profileMode = ReaderProfileMode.Night,
            fontFamily = ReaderFontFamily.Sans,
            fontWeight = 600,
            paragraphSpacing = 24f,
            wordSpacing = 4f,
            characterSpacing = 1f,
            alignment = ReaderTextAlignment.Justified,
            customBackgroundArgb = 0xFFF7F2E6L,
            customTextArgb = 0xFF23201AL,
        )
        assertEquals(
            base.copy(fontScale = 28f / ReaderSettings.BASE_TEXT_SP),
            stepReaderSetting(base, ReaderStepField.TextSize, 1),
        )
        assertEquals(base.copy(lineSpacing = 1.9f), stepReaderSetting(base, ReaderStepField.LineSpacing, 1))
        assertEquals(base.copy(margin = 32f), stepReaderSetting(base, ReaderStepField.Margin, 1))
        assertEquals(base.copy(paragraphSpacing = 30f), stepReaderSetting(base, ReaderStepField.ParagraphSpacing, 1))
        assertEquals(base.copy(wordSpacing = 6f), stepReaderSetting(base, ReaderStepField.WordSpacing, 1))
        assertEquals(base.copy(characterSpacing = 1.5f), stepReaderSetting(base, ReaderStepField.CharacterSpacing, 1))
    }

    @Test
    fun preview_style_matches_real_prose_rules_without_italic() {
        val settings = ReaderSettings(
            fontFamily = ReaderFontFamily.Sans,
            fontWeight = 600,
            fontScale = 1.2f,
            lineSpacing = 1.7f,
            alignment = ReaderTextAlignment.Justified,
            characterSpacing = 0.5f,
            wordSpacing = 4f,
            margin = 28f,
            paragraphSpacing = 24f,
        )
        val preview = readerPreviewStyle(settings)
        assertEquals(ReaderFontFamily.Sans, preview.fontFamily)
        assertEquals(600, preview.fontWeight)
        assertEquals(25.2f, preview.fontSizeSp, 0.001f)
        assertEquals(42.84f, preview.lineHeightSp, 0.001f)
        assertEquals(ReaderTextAlignment.Justified, preview.alignment)
        assertEquals(0.5f, preview.characterSpacingSp, 0.001f)
        assertEquals(4f, preview.wordSpacingSp, 0.001f)
        assertEquals(28f, preview.marginDp, 0.001f)
        assertEquals(24f, preview.paragraphSpacingDp, 0.001f)

        val textColor = Color(0xFF23201A)
        val style = readerPreviewTextStyle(settings, textColor)
        assertEquals(textColor, style.color)
        assertEquals(25.2f, style.fontSize.value, 0.001f)
        assertEquals(42.84f, style.lineHeight.value, 0.001f)
        assertEquals(FontFamily.SansSerif, style.fontFamily)
        assertEquals(FontWeight(600), style.fontWeight)
        assertEquals(0.5f, style.letterSpacing.value, 0.001f)
        assertEquals(TextAlign.Justify, style.textAlign)
        assertNull(style.fontStyle)

        val defaults = readerPreviewTextStyle(ReaderSettings(), Color(0xFF182E2C))
        assertEquals(21f, defaults.fontSize.value, 0.001f)
        assertEquals(31.5f, defaults.lineHeight.value, 0.001f)
        assertEquals(FontFamily.Serif, defaults.fontFamily)
        assertEquals(FontWeight(400), defaults.fontWeight)
        assertEquals(TextAlign.Start, defaults.textAlign)
        assertNull(defaults.fontStyle)
    }

    @Test
    fun preview_style_maps_all_family_and_alignment_choices() {
        assertEquals(FontFamily.Serif, readerPreviewFontFamily(ReaderFontFamily.Serif))
        assertEquals(FontFamily.SansSerif, readerPreviewFontFamily(ReaderFontFamily.Sans))
        assertEquals(FontFamily.Monospace, readerPreviewFontFamily(ReaderFontFamily.Monospace))
        assertEquals(TextAlign.Start, readerPreviewTextAlign(ReaderTextAlignment.Start))
        assertEquals(TextAlign.Center, readerPreviewTextAlign(ReaderTextAlignment.Center))
        assertEquals(TextAlign.End, readerPreviewTextAlign(ReaderTextAlignment.End))
        assertEquals(TextAlign.Justify, readerPreviewTextAlign(ReaderTextAlignment.Justified))
    }

    @Test
    fun preview_uses_two_neutral_paragraphs_and_space_only_word_spacing() {
        assertEquals(2, READER_PREVIEW_PARAGRAPHS.size)
        assertEquals("Only the lighthouse kept its little square of gold.", READER_PREVIEW_PARAGRAPHS[0])
        assertEquals("The last boat crossed the bay. A gull followed in its wake.", READER_PREVIEW_PARAGRAPHS[1])

        val plain = readerPreviewAnnotatedText("one two", 0f)
        assertTrue(plain.spanStyles.isEmpty())
        val spaced = readerPreviewAnnotatedText("one two", 4f)
        assertEquals(1, spaced.spanStyles.size)
        val range = spaced.spanStyles.single()
        assertEquals(3, range.start)
        assertEquals(4, range.end)
        assertEquals(4f, range.item.letterSpacing.value, 0.001f)
    }

    @Test
    fun preview_colours_follow_palette_and_custom_override() {
        val paper = readerPalette(ReaderPaletteName.Paper, LightPalette)
        val effectivePaper = readerEffectivePalette(ReaderSettings(palette = ReaderPaletteName.Paper), paper)
        assertEquals(paper.background, effectivePaper.background)
        assertEquals(paper.text, effectivePaper.text)
        assertEquals(paper.muted, effectivePaper.muted)

        val customSettings = ReaderSettings(
            palette = ReaderPaletteName.Night,
            customBackgroundArgb = 0xFFF7F2E6L,
            customTextArgb = 0xFF23201AL,
        )
        val night = readerPalette(ReaderPaletteName.Night, LightPalette)
        val effectiveCustom = readerEffectivePalette(customSettings, night)
        assertEquals(Color(0xFFF7F2E6), effectiveCustom.background)
        assertEquals(Color(0xFF23201A), effectiveCustom.text)
        assertEquals(night.muted, effectiveCustom.muted)
        assertEquals(night.accent, effectiveCustom.accent)
        assertEquals(night.rule, effectiveCustom.rule)

        val app = readerPalette(ReaderPaletteName.AppTheme, DarkPalette)
        val effectiveApp = readerEffectivePalette(ReaderSettings(), app)
        assertEquals(DarkPalette.bg, effectiveApp.background)
        assertEquals(DarkPalette.ink, effectiveApp.text)
    }

    @Test
    fun theme_and_choice_labels_are_shared_consistently() {
        assertEquals("Match app", readerThemeLabel(ReaderPaletteName.AppTheme))
        assertEquals("Paper", readerThemeLabel(ReaderPaletteName.Paper))
        assertEquals("Night", readerThemeLabel(ReaderPaletteName.Night))
        assertEquals("Sepia", readerThemeLabel(ReaderPaletteName.Sepia))

        val defaultSettings = ReaderSettings()
        assertEquals(
            listOf(ReaderPaletteName.AppTheme, ReaderPaletteName.Paper, ReaderPaletteName.Night),
            readerThemeChoices(defaultSettings, fullSettings = false),
        )
        assertEquals(
            listOf(
                ReaderPaletteName.AppTheme,
                ReaderPaletteName.Paper,
                ReaderPaletteName.Night,
                ReaderPaletteName.Sepia,
            ),
            readerThemeChoices(defaultSettings, fullSettings = true),
        )
        val sepia = defaultSettings.copy(palette = ReaderPaletteName.Sepia)
        assertEquals(
            listOf(
                ReaderPaletteName.AppTheme,
                ReaderPaletteName.Paper,
                ReaderPaletteName.Night,
                ReaderPaletteName.Sepia,
            ),
            readerThemeChoices(sepia, fullSettings = false),
        )
        assertEquals(
            listOf("Match app", "Paper", "Night", "Sepia"),
            READER_PAGE_THEME_ORDER.map(::readerThemeLabel),
        )

        assertEquals("Serif", readerTypefaceLabel(ReaderFontFamily.Serif))
        assertEquals("Sans", readerTypefaceLabel(ReaderFontFamily.Sans))
        assertEquals("Mono", readerTypefaceLabel(ReaderFontFamily.Monospace))
        assertEquals("Regular", readerWeightLabel(400))
        assertEquals("Medium", readerWeightLabel(500))
        assertEquals("Semibold", readerWeightLabel(600))
        assertEquals("Regular", readerWeightLabel(700))
        assertEquals("Start", readerAlignmentLabel(ReaderTextAlignment.Start))
        assertEquals("Centre", readerAlignmentLabel(ReaderTextAlignment.Center))
        assertEquals("End", readerAlignmentLabel(ReaderTextAlignment.End))
        assertEquals("Justified", readerAlignmentLabel(ReaderTextAlignment.Justified))
        assertEquals("Scroll", readerPageModeLabel(ReaderPageMode.Vertical))
        assertEquals("Pages", readerPageModeLabel(ReaderPageMode.Paginated))
        assertEquals("Day", readerProfileModeLabel(ReaderProfileMode.Day))
        assertEquals("Night", readerProfileModeLabel(ReaderProfileMode.Night))
        assertEquals("Reset this profile", READER_RESET_PROFILE_LABEL)
    }

    @Test
    fun custom_colour_labels_and_override_notice_explain_the_override() {
        val plain = ReaderSettings(palette = ReaderPaletteName.Paper)
        assertEquals("Use theme", readerPageColorsSummary(plain))
        assertNull(readerThemeOverrideNotice(plain, fullSettings = false))
        assertNull(readerThemeOverrideNotice(plain, fullSettings = true))

        val warmPaper = plain.withCustomColors(0xFFF7F2E6L, 0xFF23201AL)
        assertEquals("Warm paper", readerCustomColorLabel(warmPaper))
        assertEquals("Warm paper", readerPageColorsSummary(warmPaper))
        assertEquals("Warm paper", readerPageAppearanceLabel(warmPaper))
        val sheetNotice = readerThemeOverrideNotice(warmPaper, fullSettings = false)
        assertNotNull(sheetNotice)
        assertTrue(sheetNotice!!.startsWith("Warm paper overrides the page theme."))
        assertTrue(sheetNotice.contains("Page colours"))
        val fullNotice = readerThemeOverrideNotice(warmPaper, fullSettings = true)
        assertNotNull(fullNotice)
        assertTrue(fullNotice!!.startsWith("Warm paper overrides the page theme."))
        assertTrue(fullNotice.contains("Use theme"))

        val custom = plain.withCustomColors(0xFFF0F0F0L, 0xFF101010L)
        assertEquals(READER_CUSTOM_COLORS_LABEL, readerCustomColorLabel(custom))
        assertEquals(READER_CUSTOM_COLORS_LABEL, readerPageColorsSummary(custom))
        val customNotice = readerThemeOverrideNotice(custom, fullSettings = true)
        assertNotNull(customNotice)
        assertTrue(customNotice!!.startsWith("Custom colours override the page theme."))

        val cleared = warmPaper.withCustomColors(null, null)
        assertNull(cleared.customBackgroundArgb)
        assertNull(cleared.customTextArgb)
        assertEquals(ReaderPaletteName.Paper, cleared.palette)
        assertEquals("Use theme", readerPageColorsSummary(cleared))
        assertNull(readerThemeOverrideNotice(cleared, fullSettings = true))
    }

    @Test
    fun collapsed_summaries_report_current_values_including_non_defaults() {
        val defaults = ReaderSettings()
        assertTrue(readerSpacingSummary(defaults).contains("Margins 20 dp"))
        assertTrue(readerSpacingSummary(defaults).contains("Paragraph 18 dp"))
        assertTrue(readerSpacingSummary(defaults).contains("Word 0 sp"))
        assertTrue(readerSpacingSummary(defaults).contains("Character 0.0 sp"))
        assertEquals("Use theme", readerPageColorsSummary(defaults))
        assertEquals("Scroll", readerModeSummary(defaults))
        assertEquals("Day · 21 sp · Serif · Match app", readerProfileSummary(defaults))

        val custom = ReaderSettings(
            palette = ReaderPaletteName.Night,
            profileMode = ReaderProfileMode.Night,
            fontScale = 28f / ReaderSettings.BASE_TEXT_SP,
            margin = 32f,
            paragraphSpacing = 30f,
            wordSpacing = 6f,
            characterSpacing = 1.5f,
            pageMode = ReaderPageMode.Paginated,
            fontFamily = ReaderFontFamily.Monospace,
            customBackgroundArgb = 0xFF14161AL,
            customTextArgb = 0xFFEAE6DCL,
        )
        val spacing = readerSpacingSummary(custom)
        assertTrue(spacing.contains("Margins 32 dp"))
        assertTrue(spacing.contains("Paragraph 30 dp"))
        assertTrue(spacing.contains("Word 6 sp"))
        assertTrue(spacing.contains("Character 1.5 sp"))
        assertEquals("Night slate", readerPageColorsSummary(custom))
        assertEquals("Pages", readerModeSummary(custom))
        assertEquals("Night · 28 sp · Mono · Night slate", readerProfileSummary(custom))
    }
}
