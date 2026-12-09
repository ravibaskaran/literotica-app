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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
            fontSize = 36.sp,
            lineHeight = 42.sp,
            fontFamily = FontFamily.Serif,
        )

        Preview(settings = settings, reader = reader, palette = palette)

        Text(
            "Applies to every paragraph. Your stored position is restored after the text reflows.",
            color = palette.mut,
            fontSize = 13.sp,
        )

        SectionTitle("Reader palette", palette)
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

        SectionTitle("Typography", palette)
        TypefaceRow(palette)
        Divider(palette)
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
        Divider(palette)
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
        Divider(palette)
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
        Divider(palette)

        Button(
            onClick = { state.backToTab() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = palette.on,
                modifier = Modifier.size(18.dp),
            )
            Text(
                "Done",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(reader.background)
            .border(1.dp, palette.rule, shape)
            .height(IntrinsicSize.Min),
    ) {
        Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(palette.acc))
        Text(
            PREVIEW_TEXT,
            modifier = Modifier.padding(horizontal = settings.margin.dp, vertical = 16.dp),
            style = TextStyle(
                color = reader.text,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontSize = (ReaderSettings.BASE_TEXT_SP * settings.fontScale).sp,
                lineHeight = (ReaderSettings.BASE_TEXT_SP * settings.fontScale * settings.lineSpacing).sp,
            ),
        )
    }
}

@Composable
private fun SectionTitle(text: String, palette: Palette) {
    Text(text, color = palette.ink, fontSize = 26.sp, lineHeight = 32.sp, fontFamily = FontFamily.Serif)
}

/**
 * The baseline shows a Typeface row with a fixed value and no picker, so this
 * echoes it as text; there is no font family control anywhere in the baseline.
 */
@Composable
private fun TypefaceRow(palette: Palette) {
    Column(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text("Typeface", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text("Book serif", color = palette.mut, fontSize = 14.sp)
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
            Text(label, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(value, color = palette.mut, fontSize = 14.sp)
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
    name: ReaderPaletteName,
    selected: Boolean,
    palette: Palette,
    onSelect: () -> Unit,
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
            chipLabel(name),
            color = palette.ink,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun Divider(palette: Palette) {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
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
