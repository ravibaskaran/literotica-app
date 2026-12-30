package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.ReaderFontFamily
import com.litapp.core.ReaderTextAlignment

internal fun readerPreviewFontFamily(family: ReaderFontFamily): FontFamily = when (family) {
    ReaderFontFamily.Serif -> FontFamily.Serif
    ReaderFontFamily.Sans -> FontFamily.SansSerif
    ReaderFontFamily.Monospace -> FontFamily.Monospace
}

internal fun readerPreviewTextAlign(alignment: ReaderTextAlignment): TextAlign = when (alignment) {
    ReaderTextAlignment.Start -> TextAlign.Start
    ReaderTextAlignment.Center -> TextAlign.Center
    ReaderTextAlignment.End -> TextAlign.End
    ReaderTextAlignment.Justified -> TextAlign.Justify
}

/** The real prose text style (never italic) shared by both previews. */
internal fun readerPreviewTextStyle(settings: ReaderSettings, textColor: Color): TextStyle {
    val preview = readerPreviewStyle(settings)
    return TextStyle(
        color = textColor,
        fontSize = preview.fontSizeSp.sp,
        lineHeight = preview.lineHeightSp.sp,
        fontFamily = readerPreviewFontFamily(preview.fontFamily),
        fontWeight = FontWeight(preview.fontWeight),
        letterSpacing = preview.characterSpacingSp.sp,
        textAlign = readerPreviewTextAlign(preview.alignment),
    )
}

/** Word spacing follows Screens.kt prose: only the space characters gain letter spacing. */
internal fun readerPreviewAnnotatedText(text: String, wordSpacing: Float): AnnotatedString {
    if (wordSpacing <= 0f) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        text.forEachIndexed { index, ch ->
            if (ch == ' ') addStyle(SpanStyle(letterSpacing = wordSpacing.sp), index, index + 1)
        }
    }
}

/** Shared neutral two-paragraph preview with real prose typography, margins and colours. */
@Composable
internal fun ReaderSettingsPreview(
    settings: ReaderSettings,
    reader: ReaderPalette,
    palette: Palette,
    modifier: Modifier = Modifier,
) {
    val effective = readerEffectivePalette(settings, reader)
    val shape = RoundedCornerShape(12.dp)
    val textStyle = readerPreviewTextStyle(settings, effective.text)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(effective.background)
            .border(1.dp, palette.rule, shape)
            .height(IntrinsicSize.Min),
    ) {
        Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(palette.acc))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = settings.margin.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacing.dp),
        ) {
            READER_PREVIEW_PARAGRAPHS.forEach { paragraph ->
                Text(
                    text = readerPreviewAnnotatedText(paragraph, settings.wordSpacing),
                    style = textStyle,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Shared labelled minus/plus control wired to the exact Reader settings step lists. */
@Composable
internal fun ReaderStepperRow(
    field: ReaderStepField,
    settings: ReaderSettings,
    palette: Palette,
    onSettingsChange: (ReaderSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val step = readerStepper(settings, field)
    ChoiceStepperRow(
        label = step.label,
        value = step.value,
        canDecrease = step.canDecrease,
        canIncrease = step.canIncrease,
        onDecrease = { onSettingsChange(stepReaderSetting(settings, field, -1)) },
        onIncrease = { onSettingsChange(stepReaderSetting(settings, field, 1)) },
        palette = palette,
        modifier = modifier,
    )
}

/** The shared Page theme block, including the custom-colour override explanation. */
@Composable
internal fun ReaderPageThemeSection(
    settings: ReaderSettings,
    palette: Palette,
    onSettingsChange: (ReaderSettings) -> Unit,
    fullSettings: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FieldLabel("Page theme", palette)
        ChoiceFlowRow(selectableGroup = true) {
            readerThemeChoices(settings, fullSettings).forEach { name ->
                val label = readerThemeLabel(name)
                TagChip(
                    label = label,
                    variant = TagChipVariant.Selectable,
                    palette = palette,
                    selected = settings.palette == name,
                    role = Role.RadioButton,
                    a11yLabel = "$label page theme",
                    onClick = { onSettingsChange(settings.copy(palette = name)) },
                )
            }
        }
        readerThemeOverrideNotice(settings, fullSettings)?.let { notice ->
            Text(
                notice,
                color = palette.mut,
                style = AppType.supporting,
            )
        }
    }
}
