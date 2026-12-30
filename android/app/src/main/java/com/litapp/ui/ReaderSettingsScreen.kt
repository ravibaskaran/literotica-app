package com.litapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.ReaderFontFamily
import com.litapp.core.ReaderProfileMode
import com.litapp.core.ReaderTextAlignment
import kotlin.math.roundToInt

/**
 * Reader appearance. Every change goes through [AppState.applyReaderSettings],
 * so the reader reflows at once and the stored anchor still restores the place.
 * The host draws the top bar, so this starts with the page title.
 */
@Composable
fun ReaderSettingsScreen(state: AppState, palette: Palette, modifier: Modifier = Modifier) {
    val settings = state.readerSettings
    val reader = readerPalette(settings.palette, palette)
    val density = LocalDensityTokens.current
    val applySettings: (ReaderSettings) -> Unit = { state.applyReaderSettings(it) }
    var spacingExpanded by rememberSaveable { mutableStateOf(false) }
    var colorsExpanded by rememberSaveable { mutableStateOf(false) }
    var modeExpanded by rememberSaveable { mutableStateOf(false) }
    var profileExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = density.gutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Reading settings",
            color = palette.ink,
            style = AppType.screenTitle,
            modifier = Modifier.semantics { heading() },
        )

        ReaderSettingsPreview(settings = settings, reader = reader, palette = palette)

        ReaderStepperRow(
            field = ReaderStepField.TextSize,
            settings = settings,
            palette = palette,
            onSettingsChange = applySettings,
        )
        ReaderStepperRow(
            field = ReaderStepField.LineSpacing,
            settings = settings,
            palette = palette,
            onSettingsChange = applySettings,
        )
        ReaderPageThemeSection(
            settings = settings,
            palette = palette,
            onSettingsChange = applySettings,
            fullSettings = true,
        )

        Text(
            "Your reading position is preserved.",
            color = palette.mut,
            style = AppType.supporting,
        )

        Hairline(palette)
        SectionHeading("Typography", palette)

        ReaderChoiceGroup(label = "Typeface", palette = palette) {
            listOf(
                ReaderFontFamily.Serif,
                ReaderFontFamily.Sans,
                ReaderFontFamily.Monospace,
            ).forEach { family ->
                val label = readerTypefaceLabel(family)
                TagChip(
                    label = label,
                    variant = TagChipVariant.Selectable,
                    palette = palette,
                    selected = settings.fontFamily == family,
                    role = Role.RadioButton,
                    a11yLabel = "$label typeface",
                    onClick = { applySettings(settings.copy(fontFamily = family)) },
                )
            }
        }

        ReaderChoiceGroup(label = "Weight", palette = palette) {
            ReaderSettings.FONT_WEIGHTS.forEach { weight ->
                val label = readerWeightLabel(weight)
                TagChip(
                    label = label,
                    variant = TagChipVariant.Selectable,
                    palette = palette,
                    selected = settings.fontWeight == weight,
                    role = Role.RadioButton,
                    a11yLabel = "$label weight",
                    onClick = { applySettings(settings.copy(fontWeight = weight)) },
                )
            }
        }

        ReaderChoiceGroup(label = "Alignment", palette = palette) {
            listOf(
                ReaderTextAlignment.Start,
                ReaderTextAlignment.Center,
                ReaderTextAlignment.End,
                ReaderTextAlignment.Justified,
            ).forEach { alignment ->
                val label = readerAlignmentLabel(alignment)
                TagChip(
                    label = label,
                    variant = TagChipVariant.Selectable,
                    palette = palette,
                    selected = settings.alignment == alignment,
                    role = Role.RadioButton,
                    a11yLabel = "$label alignment",
                    onClick = { applySettings(settings.copy(alignment = alignment)) },
                )
            }
        }

        ReaderExpandableSection(
            title = "Spacing & margins",
            summary = readerSpacingSummary(settings),
            expanded = spacingExpanded,
            onToggle = { spacingExpanded = !spacingExpanded },
            palette = palette,
        ) {
            ReaderStepperRow(
                field = ReaderStepField.Margin,
                settings = settings,
                palette = palette,
                onSettingsChange = applySettings,
            )
            ReaderStepperRow(
                field = ReaderStepField.ParagraphSpacing,
                settings = settings,
                palette = palette,
                onSettingsChange = applySettings,
            )
            ReaderStepperRow(
                field = ReaderStepField.WordSpacing,
                settings = settings,
                palette = palette,
                onSettingsChange = applySettings,
            )
            ReaderStepperRow(
                field = ReaderStepField.CharacterSpacing,
                settings = settings,
                palette = palette,
                onSettingsChange = applySettings,
            )
        }

        ReaderExpandableSection(
            title = "Page colours",
            summary = readerPageColorsSummary(settings),
            expanded = colorsExpanded,
            onToggle = { colorsExpanded = !colorsExpanded },
            palette = palette,
        ) {
            ReaderChoiceGroup(label = "Colour override", palette = palette) {
                val useThemeLabel = READER_USE_THEME_LABEL
                TagChip(
                    label = useThemeLabel,
                    variant = TagChipVariant.Selectable,
                    palette = palette,
                    selected = settings.customBackgroundArgb == null && settings.customTextArgb == null,
                    role = Role.RadioButton,
                    a11yLabel = "$useThemeLabel page colours",
                    onClick = { applySettings(settings.withCustomColors(null, null)) },
                )
                ReaderSettings.CUSTOM_COLOR_PRESETS.forEach { (name, colors) ->
                    TagChip(
                        label = name,
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = settings.customBackgroundArgb == colors.first &&
                            settings.customTextArgb == colors.second,
                        role = Role.RadioButton,
                        a11yLabel = "$name page colours",
                        onClick = { applySettings(settings.withCustomColors(colors.first, colors.second)) },
                    )
                }
            }
            Text(
                "Optional opaque background and body text pairs, checked for at least 4.5:1 contrast. " +
                    "Applies over the page theme.",
                color = palette.mut,
                style = AppType.supporting,
            )
            settings.customContrastRatio?.let { ratio ->
                Text(
                    "Custom pair contrast: ${(ratio * 10).roundToInt() / 10.0}:1",
                    color = if (settings.customColorsValid) palette.mut else palette.acc,
                    style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                )
            }
        }

        ReaderExpandableSection(
            title = "Reading mode",
            summary = readerModeSummary(settings),
            expanded = modeExpanded,
            onToggle = { modeExpanded = !modeExpanded },
            palette = palette,
        ) {
            ReaderChoiceGroup(label = "Turn pages", palette = palette) {
                listOf(ReaderPageMode.Vertical, ReaderPageMode.Paginated).forEach { mode ->
                    val label = readerPageModeLabel(mode)
                    TagChip(
                        label = label,
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = settings.pageMode == mode,
                        role = Role.RadioButton,
                        a11yLabel = "$label reading mode",
                        onClick = { applySettings(settings.copy(pageMode = mode)) },
                    )
                }
            }
        }

        ReaderExpandableSection(
            title = "Reading profile",
            summary = readerProfileSummary(settings),
            expanded = profileExpanded,
            onToggle = { profileExpanded = !profileExpanded },
            palette = palette,
        ) {
            ReaderChoiceGroup(label = "Use settings for", palette = palette) {
                ReaderProfileMode.entries.forEach { mode ->
                    val label = readerProfileModeLabel(mode)
                    TagChip(
                        label = label,
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = settings.profileMode == mode,
                        role = Role.RadioButton,
                        a11yLabel = "$label reading profile",
                        onClick = { state.chooseReaderProfile(mode) },
                    )
                }
            }
            AppButton(
                label = READER_RESET_PROFILE_LABEL,
                onClick = state::resetReaderProfile,
                palette = palette,
                style = AppButtonStyle.Text,
            )
        }

        Hairline(palette)
        SectionHeading("Listening", palette)
        AppButton(
            label = "Listening settings",
            onClick = { state.openListeningSettings(from = Route.ReaderSettings) },
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
            style = AppButtonStyle.Secondary,
        )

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

@Composable
private fun ReaderChoiceGroup(
    label: String,
    palette: Palette,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FieldLabel(label, palette)
        ChoiceFlowRow(selectableGroup = true) { content() }
    }
}

@Composable
private fun ReaderExpandableSection(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    palette: Palette,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Hairline(palette)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics(mergeDescendants = true) {
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = palette.ink, style = AppType.control)
                Text(summary, color = palette.mut, style = AppType.supporting)
            }
            Text(
                if (expanded) "▴" else "▾",
                color = palette.act,
                fontSize = 14.sp,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
            }
        }
    }
}
