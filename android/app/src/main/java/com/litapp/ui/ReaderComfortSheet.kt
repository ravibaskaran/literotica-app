package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

/** Page themes offered in place; Sepia appears only when it is already selected. */
private val COMFORT_PAGE_THEMES = listOf(
    ReaderPaletteName.AppTheme,
    ReaderPaletteName.Paper,
    ReaderPaletteName.Night,
)

/** Index of the step nearest [value]; a stored value may sit between steps. */
internal fun nearestComfortStepIndex(steps: List<Float>, value: Float): Int {
    if (steps.isEmpty() || !value.isFinite()) return 0
    return steps.indices.minByOrNull { abs(steps[it] - value) } ?: 0
}

/** The step [delta] away from [value], clamped to the step list. */
internal fun comfortSteppedValue(steps: List<Float>, value: Float, delta: Int): Float {
    if (steps.isEmpty()) return value
    val index = (nearestComfortStepIndex(steps, value) + delta).coerceIn(0, steps.lastIndex)
    return steps[index]
}

/**
 * In-place reading comfort sheet (NX-05). Every control applies immediately
 * through [onSettingsChange], so dismissing the sheet keeps the previewed
 * changes: there is no cancel or revert. Only page appearance changes here;
 * the app theme and density are untouched, and nothing is stored to disk by
 * this sheet (persistence stays with the caller's settings owner).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ReaderComfortSheet(
    settings: ReaderSettings,
    palette: Palette,
    onSettingsChange: (ReaderSettings) -> Unit,
    onDismiss: () -> Unit,
    onOpenFullSettings: () -> Unit,
) {
    val density = LocalDensityTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val reader = readerPalette(settings.palette, palette)
    val textSp = ReaderSettings.BASE_TEXT_SP * settings.fontScale
    val themes = if (settings.palette == ReaderPaletteName.Sepia) {
        COMFORT_PAGE_THEMES + ReaderPaletteName.Sepia
    } else {
        COMFORT_PAGE_THEMES
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.bg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = density.gutter)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Reading comfort",
                color = palette.ink,
                style = AppType.sectionTitle,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "Changes apply at once and stay when you close this sheet. " +
                    "Only this page changes, not the app theme.",
                color = palette.mut,
                style = AppType.supporting,
            )

            ComfortPreview(settings = settings, reader = reader, palette = palette)

            ComfortStepperRow(
                label = "Text size",
                value = "${textSp.roundToInt()} sp",
                canDecrease = nearestComfortStepIndex(ReaderSettings.TEXT_SIZES, textSp) > 0,
                canIncrease = nearestComfortStepIndex(ReaderSettings.TEXT_SIZES, textSp) <
                    ReaderSettings.TEXT_SIZES.lastIndex,
                onDecrease = {
                    onSettingsChange(
                        settings.copy(
                            fontScale = comfortSteppedValue(ReaderSettings.TEXT_SIZES, textSp, -1) /
                                ReaderSettings.BASE_TEXT_SP,
                        ),
                    )
                },
                onIncrease = {
                    onSettingsChange(
                        settings.copy(
                            fontScale = comfortSteppedValue(ReaderSettings.TEXT_SIZES, textSp, 1) /
                                ReaderSettings.BASE_TEXT_SP,
                        ),
                    )
                },
                palette = palette,
            )

            ComfortStepperRow(
                label = "Line spacing",
                value = "${(settings.lineSpacing * 100f).roundToInt() / 100f}×",
                canDecrease = nearestComfortStepIndex(ReaderSettings.LINE_SPACINGS, settings.lineSpacing) > 0,
                canIncrease = nearestComfortStepIndex(ReaderSettings.LINE_SPACINGS, settings.lineSpacing) <
                    ReaderSettings.LINE_SPACINGS.lastIndex,
                onDecrease = {
                    onSettingsChange(
                        settings.copy(
                            lineSpacing = comfortSteppedValue(ReaderSettings.LINE_SPACINGS, settings.lineSpacing, -1),
                        ),
                    )
                },
                onIncrease = {
                    onSettingsChange(
                        settings.copy(
                            lineSpacing = comfortSteppedValue(ReaderSettings.LINE_SPACINGS, settings.lineSpacing, 1),
                        ),
                    )
                },
                palette = palette,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel("Page theme", palette)
                Text(
                    "Page only. The app theme stays as it is.",
                    color = palette.mut,
                    style = AppType.supporting,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    themes.forEach { name ->
                        val label = comfortThemeLabel(name)
                        TagChip(
                            label = label,
                            variant = TagChipVariant.Selectable,
                            selected = settings.palette == name,
                            palette = palette,
                            role = Role.RadioButton,
                            a11yLabel = "$label page theme",
                            onClick = { onSettingsChange(settings.copy(palette = name)) },
                        )
                    }
                }
                if (settings.customBackgroundArgb != null && settings.customTextArgb != null) {
                    Text(
                        "A custom colour pair from full settings still applies over this theme.",
                        color = palette.mut,
                        style = AppType.supporting,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            AppButton(
                label = "Done",
                onClick = onDismiss,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                style = AppButtonStyle.Primary,
            )
            AppButton(
                label = "Full settings",
                onClick = onOpenFullSettings,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                style = AppButtonStyle.Secondary,
            )
        }
    }
}

private fun comfortThemeLabel(name: ReaderPaletteName): String = when (name) {
    ReaderPaletteName.AppTheme -> "Match app"
    ReaderPaletteName.Paper -> "Paper"
    ReaderPaletteName.Sepia -> "Sepia"
    ReaderPaletteName.Night -> "Night"
}

/** A short passage on the current page surface, so changes preview in place. */
@Composable
private fun ComfortPreview(settings: ReaderSettings, reader: ReaderPalette, palette: Palette) {
    val shape = RoundedCornerShape(12.dp)
    val background = settings.customBackgroundArgb?.let { Color(it) } ?: reader.background
    val textColor = settings.customTextArgb?.let { Color(it) } ?: reader.text
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background, shape)
            .border(1.dp, palette.rule, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            "Only the lighthouse kept its little square of gold.",
            color = textColor,
            style = TextStyle(
                fontStyle = FontStyle.Italic,
                fontSize = (ReaderSettings.BASE_TEXT_SP * settings.fontScale).sp,
                lineHeight = (ReaderSettings.BASE_TEXT_SP * settings.fontScale * settings.lineSpacing).sp,
            ),
        )
    }
}

/** Label, value and two named 48 dp step targets; the pair reads as one announcement. */
@Composable
private fun ComfortStepperRow(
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
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
        ComfortStepButton("Decrease $label", canDecrease, onDecrease, palette)
        ComfortStepButton("Increase $label", canIncrease, onIncrease, palette)
    }
}

@Composable
private fun ComfortStepButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    palette: Palette,
) {
    val glyph = if (label.startsWith("Decrease")) "−" else "+"
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .clip(shape)
            .background(palette.panel, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            color = if (enabled) palette.act else palette.mut,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
