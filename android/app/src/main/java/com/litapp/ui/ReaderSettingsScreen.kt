package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.ReaderFontFamily
import com.litapp.core.ReaderProfileMode
import com.litapp.core.ReaderTextAlignment
import kotlin.math.abs
import kotlin.math.roundToInt

/** The sample line shown in the route 13 renders. */
private const val PREVIEW_TEXT = "Only the lighthouse kept its little square of gold."

/**
 * Reader appearance. Every change goes through [AppState.applyReaderSettings],
 * so the reader reflows at once and the stored anchor still restores the place.
 * The host draws the top bar, so this starts with the page title.
 */
@Composable
fun ReaderSettingsScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val settings = state.readerSettings
    val reader = readerPalette(settings.palette, palette)
    val textIndex = stepIndex(ReaderSettings.TEXT_SIZES, ReaderSettings.BASE_TEXT_SP * settings.fontScale)
    val spacingIndex = stepIndex(ReaderSettings.LINE_SPACINGS, settings.lineSpacing)
    val marginIndex = stepIndex(ReaderSettings.MARGINS, settings.margin)
    val paragraphIndex = stepIndex(ReaderSettings.PARAGRAPH_SPACINGS, settings.paragraphSpacing)
    val wordIndex = stepIndex(ReaderSettings.WORD_SPACINGS, settings.wordSpacing)
    val characterIndex = stepIndex(ReaderSettings.CHARACTER_SPACINGS, settings.characterSpacing)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Reading appearance",
            color = palette.ink,
            style = AppType.screenTitle,
        )

        Preview(settings = settings, reader = reader, palette = palette)

        Text(
            "Applies to every paragraph. Your stored position is restored after the text reflows.",
            color = palette.mut,
            style = AppType.supporting,
        )

        SectionHeading("Listening", palette)
        Text(
            "Choose speech voices, consent, speed, pitch, follow, headphones-only and timer.",
            color = palette.mut,
            style = AppType.supporting,
        )
        AppButton(
            label = "Listening settings",
            onClick = { state.tab = Route.ListeningSettings },
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
            style = AppButtonStyle.Secondary,
        )

        SectionHeading("Reading profile", palette)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ReaderProfileMode.entries.forEach { mode ->
                PaletteChip(
                    name = null,
                    label = if (mode == ReaderProfileMode.Day) "Day" else "Night",
                    selected = settings.profileMode == mode,
                    palette = palette,
                    onSelect = { state.chooseReaderProfile(mode) },
                )
            }
            PaletteChip(
                name = null,
                label = "Reset profile",
                selected = false,
                palette = palette,
                onSelect = state::resetReaderProfile,
            )
        }

        SectionHeading("Reading mode", palette)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                ReaderPageMode.Vertical to "Scroll",
                ReaderPageMode.Paginated to "Pages",
            ).forEach { (mode, label) ->
                PaletteChip(
                    name = null,
                    label = label,
                    selected = settings.pageMode == mode,
                    palette = palette,
                    onSelect = { state.applyReaderSettings(settings.copy(pageMode = mode)) },
                )
            }
        }

        SectionHeading("Reader palette", palette)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ReaderPaletteName.entries.forEach { name ->
                PaletteChip(
                    name = name,
                    selected = settings.palette == name,
                    palette = palette,
                    onSelect = { state.applyReaderSettings(settings.copy(palette = name)) },
                )
            }
        }

        SectionHeading("Safe custom colours", palette)
        Text(
            "Optional opaque background and body text pairs, checked for at least 4.5:1 contrast. " +
                "Applies over the palette above.",
            color = palette.mut,
            style = AppType.supporting,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PaletteChip(
                name = null,
                label = "Use palette",
                selected = settings.customBackgroundArgb == null,
                palette = palette,
                onSelect = { state.applyReaderSettings(settings.withCustomColors(null, null)) },
            )
            ReaderSettings.CUSTOM_COLOR_PRESETS.forEach { (name, colors) ->
                PaletteChip(
                    name = null,
                    label = name,
                    selected = settings.customBackgroundArgb == colors.first && settings.customTextArgb == colors.second,
                    palette = palette,
                    onSelect = { state.applyReaderSettings(settings.withCustomColors(colors.first, colors.second)) },
                )
            }
        }
        settings.customContrastRatio?.let { ratio ->
            Text(
                "Custom pair contrast: ${(ratio * 10).roundToInt() / 10.0}:1",
                color = if (settings.customColorsValid) palette.mut else palette.acc,
                style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
            )
        }

        SectionHeading("Typography", palette)
        Text("Typeface", color = palette.ink, style = AppType.control)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                ReaderFontFamily.Serif to "Serif",
                ReaderFontFamily.Sans to "Sans",
                ReaderFontFamily.Monospace to "Mono",
            ).forEach { (family, label) ->
                PaletteChip(
                    name = null,
                    label = label,
                    selected = settings.fontFamily == family,
                    palette = palette,
                    onSelect = { state.applyReaderSettings(settings.copy(fontFamily = family)) },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ReaderSettings.FONT_WEIGHTS.forEach { weight ->
                PaletteChip(
                    name = null,
                    label = when (weight) { 500 -> "Medium"; 600 -> "Semibold"; else -> "Regular" },
                    selected = settings.fontWeight == weight,
                    palette = palette,
                    onSelect = { state.applyReaderSettings(settings.copy(fontWeight = weight)) },
                )
            }
        }
        Text("Alignment", color = palette.ink, style = AppType.control)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                ReaderTextAlignment.Start to "Start",
                ReaderTextAlignment.Center to "Centre",
                ReaderTextAlignment.End to "End",
                ReaderTextAlignment.Justified to "Justified",
            ).forEach { (alignment, label) ->
                PaletteChip(
                    name = null,
                    label = label,
                    selected = settings.alignment == alignment,
                    palette = palette,
                    onSelect = { state.applyReaderSettings(settings.copy(alignment = alignment)) },
                )
            }
        }
        Hairline(palette)
        StepperRow(
            label = "Text size",
            value = "${(ReaderSettings.BASE_TEXT_SP * settings.fontScale).roundToInt()} sp",
            canDecrease = textIndex > 0,
            canIncrease = textIndex < ReaderSettings.TEXT_SIZES.lastIndex,
            onDecrease = {
                state.applyReaderSettings(
                    settings.copy(fontScale = ReaderSettings.TEXT_SIZES[textIndex - 1] / ReaderSettings.BASE_TEXT_SP),
                )
            },
            onIncrease = {
                state.applyReaderSettings(
                    settings.copy(fontScale = ReaderSettings.TEXT_SIZES[textIndex + 1] / ReaderSettings.BASE_TEXT_SP),
                )
            },
            palette = palette,
        )
        Hairline(palette)
        StepperRow(
            label = "Line spacing",
            value = spacingText(settings.lineSpacing),
            canDecrease = spacingIndex > 0,
            canIncrease = spacingIndex < ReaderSettings.LINE_SPACINGS.lastIndex,
            onDecrease = {
                state.applyReaderSettings(
                    settings.copy(lineSpacing = ReaderSettings.LINE_SPACINGS[spacingIndex - 1]),
                )
            },
            onIncrease = {
                state.applyReaderSettings(
                    settings.copy(lineSpacing = ReaderSettings.LINE_SPACINGS[spacingIndex + 1]),
                )
            },
            palette = palette,
        )
        Hairline(palette)
        StepperRow(
            label = "Side margins",
            value = marginWord(settings.margin),
            canDecrease = marginIndex > 0,
            canIncrease = marginIndex < ReaderSettings.MARGINS.lastIndex,
            onDecrease = {
                state.applyReaderSettings(
                    settings.copy(margin = ReaderSettings.MARGINS[marginIndex - 1]),
                )
            },
            onIncrease = {
                state.applyReaderSettings(
                    settings.copy(margin = ReaderSettings.MARGINS[marginIndex + 1]),
                )
            },
            palette = palette,
        )
        Hairline(palette)
        StepperRow(
            label = "Paragraph spacing",
            value = "${settings.paragraphSpacing.roundToInt()} dp",
            canDecrease = paragraphIndex > 0,
            canIncrease = paragraphIndex < ReaderSettings.PARAGRAPH_SPACINGS.lastIndex,
            onDecrease = {
                state.applyReaderSettings(settings.copy(paragraphSpacing = ReaderSettings.PARAGRAPH_SPACINGS[paragraphIndex - 1]))
            },
            onIncrease = {
                state.applyReaderSettings(settings.copy(paragraphSpacing = ReaderSettings.PARAGRAPH_SPACINGS[paragraphIndex + 1]))
            },
            palette = palette,
        )
        Hairline(palette)
        StepperRow(
            label = "Word spacing",
            value = "${settings.wordSpacing.roundToInt()} sp",
            canDecrease = wordIndex > 0,
            canIncrease = wordIndex < ReaderSettings.WORD_SPACINGS.lastIndex,
            onDecrease = {
                state.applyReaderSettings(settings.copy(wordSpacing = ReaderSettings.WORD_SPACINGS[wordIndex - 1]))
            },
            onIncrease = {
                state.applyReaderSettings(settings.copy(wordSpacing = ReaderSettings.WORD_SPACINGS[wordIndex + 1]))
            },
            palette = palette,
        )
        Hairline(palette)
        StepperRow(
            label = "Character spacing",
            value = "${settings.characterSpacing} sp",
            canDecrease = characterIndex > 0,
            canIncrease = characterIndex < ReaderSettings.CHARACTER_SPACINGS.lastIndex,
            onDecrease = {
                state.applyReaderSettings(settings.copy(characterSpacing = ReaderSettings.CHARACTER_SPACINGS[characterIndex - 1]))
            },
            onIncrease = {
                state.applyReaderSettings(settings.copy(characterSpacing = ReaderSettings.CHARACTER_SPACINGS[characterIndex + 1]))
            },
            palette = palette,
        )
        Hairline(palette)

        AppButton(
            label = "Done",
            onClick = { state.backToTab() },
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
            style = AppButtonStyle.Primary,
            icon = Icons.Filled.Check,
        )
    }
}

/**
 * The quote block from the render: the reader palette's own surface, the app
 * accent rule and a hairline border so the block still reads when the palette
 * matches the app surface.
 */
@Composable
private fun Preview(settings: ReaderSettings, reader: ReaderPalette, palette: Palette) {
    val shape = RoundedCornerShape(12.dp)
    val background = settings.customBackgroundArgb?.let { Color(it) } ?: reader.background
    val textColor = settings.customTextArgb?.let { Color(it) } ?: reader.text
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.dp, palette.rule, shape)
            .height(IntrinsicSize.Min),
    ) {
        Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(palette.acc))
        Text(
            PREVIEW_TEXT,
            modifier = Modifier.padding(horizontal = settings.margin.dp, vertical = 16.dp),
            style = TextStyle(
                color = textColor,
                fontFamily = when (settings.fontFamily) {
                    ReaderFontFamily.Serif -> FontFamily.Serif
                    ReaderFontFamily.Sans -> FontFamily.SansSerif
                    ReaderFontFamily.Monospace -> FontFamily.Monospace
                },
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight(settings.fontWeight),
                fontSize = (ReaderSettings.BASE_TEXT_SP * settings.fontScale).sp,
                lineHeight = (ReaderSettings.BASE_TEXT_SP * settings.fontScale * settings.lineSpacing).sp,
                letterSpacing = settings.characterSpacing.sp,
            ),
        )
    }
}

/** Label and value read as one announcement; the two buttons name their action. */
@Composable
private fun StepperRow(
    label: String,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    palette: Palette,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics { contentDescription = "$label, $value" },
        ) {
            Text(label, color = palette.ink, style = AppType.control)
            Text(
                value,
                color = palette.mut,
                style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
            )
        }
        StepButton("Decrease $label", "-", canDecrease, onDecrease, palette)
        StepButton("Increase $label", "+", canIncrease, onIncrease, palette)
    }
}

@Composable
private fun StepButton(
    label: String,
    glyph: String,
    enabled: Boolean,
    onClick: () -> Unit,
    palette: Palette,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .semantics { contentDescription = label },
    ) {
        Text(glyph, color = if (enabled) palette.act else palette.mut, fontSize = 20.sp)
    }
}

@Composable
private fun PaletteChip(
    name: ReaderPaletteName?,
    selected: Boolean,
    palette: Palette,
    onSelect: () -> Unit,
    label: String? = null,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) palette.soft else Color.Transparent)
            .border(if (selected) 2.dp else 1.dp, if (selected) palette.ink else palette.rule, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label ?: name?.let(::chipLabel).orEmpty(),
            color = palette.ink,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

private fun chipLabel(name: ReaderPaletteName): String = when (name) {
    ReaderPaletteName.AppTheme -> "Use app theme"
    ReaderPaletteName.Paper -> "Paper"
    ReaderPaletteName.Sepia -> "Sepia"
    ReaderPaletteName.Night -> "Night"
}

/**
 * The words the baseline uses. Its stops are 12, 16, 20, 24 and 32 dp, so a
 * value between 16 and 20 or between 20 and 24 stays at Standard.
 */
private fun marginWord(margin: Float): String = when {
    margin <= 16f -> "Narrow"
    margin >= 24f -> "Wide"
    else -> "Standard"
}

/**
 * The entry nearest [value] in a fixed step list. A stored value from an older
 * build may sit between entries, so stepping starts from its closest match.
 */
private fun stepIndex(steps: List<Float>, value: Float): Int =
    steps.indices.minByOrNull { abs(steps[it] - value) } ?: 0

/** The multiplier as the render shows it, with a second decimal when needed. */
private fun spacingText(value: Float): String = "${(value * 100f).roundToInt() / 100f}×"
