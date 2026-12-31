package com.litapp.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared Phase 3 editorial UI primitives (`docs/design/UI-BASELINE.md`).
 * Zero new dependencies; respects `LocalDensityTokens`, `LocalIsDarkTheme`,
 * `48 x 48 dp` minimum touch targets, and `tnum` tabular digits.
 */

@Composable
internal fun HubChickletCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tone: ChickletTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = tone.ink,
    compact: Boolean = false,
    count: Int? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shiftPx = with(LocalDensity.current) { 2.dp.toPx() }
    val pressMillis = rememberMotionDuration(90)
    val pressOffset by animateFloatAsState(
        targetValue = if (pressed) shiftPx else 0f,
        animationSpec = tween(durationMillis = pressMillis),
        label = "chickletPress",
    )
    val shape = RoundedCornerShape(12.dp)
    val lipHeight = 3.dp
    val a11ySubtitle = subtitle.trim().trimEnd('.')
    val a11y = buildString {
        append(title)
        if (count != null && count > 0 && !a11ySubtitle.contains(count.toString())) append(", $count")
        if (a11ySubtitle.isNotBlank()) append(". $a11ySubtitle")
        append(". Opens.")
    }

    Box(
        modifier = modifier
            .heightIn(min = if (compact) 68.dp else 86.dp)
            .padding(bottom = lipHeight)
            .semantics(mergeDescendants = true) { contentDescription = a11y },
    ) {
        // Tactile bottom lip
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { translationY = shiftPx * 1.5f }
                .background(tone.lip, shape),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 68.dp else 86.dp)
                .graphicsLayer { translationY = pressOffset }
                .clip(shape)
                .background(tone.fill, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 12.dp, vertical = if (compact) 10.dp else 11.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(Color(0x2EFFF9E8), RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = tone.ink.copy(alpha = 0.78f),
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(modifier = Modifier.padding(top = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        color = tone.ink,
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (count != null && count > 0) {
                        Text(
                            count.toString(),
                            color = tone.ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .background(Color(0x2EFFF9E8), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        color = tone.ink,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun TagChicklet(
    label: String,
    tone: ChickletTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingHash: Boolean = false,
    count: Int? = null,
    countHot: Boolean = false,
    bordered: Boolean = true,
    fillWidth: Boolean = false,
    a11yLabel: String = label,
    role: Role = Role.Button,
    selected: Boolean? = null,
) {
    val dark = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shiftPx = with(LocalDensity.current) { 1.5.dp.toPx() }
    val pressMillis = rememberMotionDuration(70)
    val pressOffset by animateFloatAsState(
        targetValue = if (pressed) shiftPx else 0f,
        animationSpec = tween(durationMillis = pressMillis),
        label = "tagChickletPress",
    )
    val shape = RoundedCornerShape(9.dp)
    val borderColor = if (bordered) ChickletPalettes.cardBorder(dark) else Color.Transparent
    val interactionModifier = if (selected != null) {
        Modifier.selectable(
            selected = selected,
            interactionSource = interactionSource,
            indication = null,
            role = role,
            onClick = onClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = role,
            onClick = onClick,
        )
    }

    // Outer tap container guarantees >= 48dp touch height without inflating keycap visually
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(interactionModifier)
            .semantics(mergeDescendants = true) { contentDescription = a11yLabel },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .padding(bottom = 2.dp),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { translationY = shiftPx * 1.2f }
                    .background(tone.lip, shape),
            )
            Row(
                modifier = Modifier
                    .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                    .graphicsLayer { translationY = pressOffset }
                    .clip(shape)
                    .background(tone.fill, shape)
                    .then(if (bordered) Modifier.border(1.dp, borderColor, shape) else Modifier)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (fillWidth && count != null) Arrangement.SpaceBetween else Arrangement.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = if (fillWidth && count != null) Modifier.weight(1f) else Modifier,
                ) {
                    if (leadingHash) {
                        Text(
                            "#",
                            color = tone.ink.copy(alpha = 0.62f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(end = 3.dp),
                        )
                    }
                    Text(
                        label,
                        color = tone.ink,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (count != null && count > 0) {
                    val isInverted = tone.ink != (if (dark) Color(0xFFF2EEE0) else Color(0xFF182E2C))
                    val hotAccent = if (dark) DarkPalette.acc else LightPalette.acc
                    val badgeBg = when {
                        isInverted -> Color(0x33FFF9E8)
                        countHot -> hotAccent.copy(alpha = if (dark) 0.16f else 0.13f)
                        else -> if (dark) Color(0x26C4DDC2) else Color(0x18183D35)
                    }
                    val badgeFg = when {
                        isInverted -> tone.ink
                        countHot -> hotAccent
                        else -> if (dark) Color(0xFFBAC7BA) else Color(0xFF52635E)
                    }
                    Text(
                        count.toString(),
                        color = badgeFg,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .background(badgeBg, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

/** Semantic tag variants shared by discovery, filters, details and the Reader info sheet. */
enum class TagChipVariant { Navigation, Selectable, Removable, Static }

enum class SourceKind { Website, Local }

/** Complete accessible description for a chip; selection/role state is left to Compose semantics. */
internal fun tagChipDescription(
    label: String,
    count: Int?,
    variant: TagChipVariant,
    a11yLabel: String? = null,
): String = a11yLabel ?: buildString {
    append(label)
    if (count != null && count > 0) append(", $count")
    if (variant == TagChipVariant.Navigation) append(", opens story search")
    if (variant == TagChipVariant.Removable) append(", remove filter")
}

/** Nearest step index; a stored value may sit between steps or be non-finite. */
internal fun nearestStepIndex(steps: List<Float>, value: Float): Int {
    if (steps.isEmpty() || !value.isFinite()) return 0
    return steps.indices.minByOrNull { kotlin.math.abs(steps[it] - value) } ?: 0
}

/** One step away from [value], clamped to [steps]; empty lists return [value] unchanged. */
internal fun steppedValue(steps: List<Float>, value: Float, delta: Int): Float {
    if (steps.isEmpty()) return value
    val index = (nearestStepIndex(steps, value) + delta).coerceIn(0, steps.lastIndex)
    return steps[index]
}

internal data class StepperAvailability(
    val index: Int,
    val canDecrease: Boolean,
    val canIncrease: Boolean,
)

internal fun stepperAvailability(steps: List<Float>, value: Float): StepperAvailability {
    if (steps.isEmpty()) return StepperAvailability(index = 0, canDecrease = false, canIncrease = false)
    val index = nearestStepIndex(steps, value)
    return StepperAvailability(
        index = index,
        canDecrease = index > 0,
        canIncrease = index < steps.lastIndex,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoiceFlowRow(
    modifier: Modifier = Modifier,
    selectableGroup: Boolean = false,
    content: @Composable FlowRowScope.() -> Unit,
) {
    val gap = LocalDensityTokens.current.gridGap
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .then(if (selectableGroup) Modifier.selectableGroup() else Modifier),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

/** Shared labelled minus/plus row; buttons expose action names and disabled endpoints. */
@Composable
internal fun ChoiceStepperRow(
    label: String,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    palette: Palette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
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
        ChoiceStepButton("Decrease $label", "-", canDecrease, onDecrease, palette)
        ChoiceStepButton("Increase $label", "+", canIncrease, onIncrease, palette)
    }
}

@Composable
private fun ChoiceStepButton(
    label: String,
    glyph: String,
    enabled: Boolean,
    onClick: () -> Unit,
    palette: Palette,
) {
    val shape = RoundedCornerShape(10.dp)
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

@Composable
internal fun TagChip(
    label: String,
    variant: TagChipVariant,
    palette: Palette,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    leadingHash: Boolean = false,
    count: Int? = null,
    role: Role = Role.Checkbox,
    a11yLabel: String? = null,
    fillWidth: Boolean = false,
    emphasize: Boolean = false,
) {
    val dark = LocalIsDarkTheme.current
    val interactive = variant != TagChipVariant.Static
    val shape = RoundedCornerShape(9.dp)
    val selectedFill = selected || (emphasize && variant == TagChipVariant.Selectable)
    val fill = when (variant) {
        TagChipVariant.Selectable -> if (selectedFill) palette.act else ChickletPalettes.cardSurface(dark)
        TagChipVariant.Removable -> palette.soft
        TagChipVariant.Navigation -> ChickletPalettes.cardSurface(dark)
        TagChipVariant.Static -> palette.panel
    }
    val border = when (variant) {
        TagChipVariant.Selectable -> if (selectedFill) palette.act else palette.rule
        TagChipVariant.Removable -> palette.act
        TagChipVariant.Navigation -> palette.rule
        TagChipVariant.Static -> palette.rule
    }
    val fg = when (variant) {
        TagChipVariant.Selectable -> if (selectedFill) palette.on else palette.ink
        TagChipVariant.Removable -> palette.act
        TagChipVariant.Navigation -> palette.ink
        TagChipVariant.Static -> palette.mut
    }
    val description = tagChipDescription(label, count, variant, a11yLabel)
    val outer = modifier
        .heightIn(min = if (interactive) 48.dp else 34.dp)
        .widthIn(min = if (interactive) 48.dp else 0.dp)
        .then(
            when {
                variant == TagChipVariant.Static -> Modifier
                variant == TagChipVariant.Selectable && onClick != null && role == Role.Button ->
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                variant == TagChipVariant.Selectable && onClick != null ->
                    Modifier.selectable(selected = selected, role = role, onClick = onClick)
                interactive && (onRemove ?: onClick) != null ->
                    Modifier.clickable(role = Role.Button) { (onRemove ?: onClick)?.invoke() }
                else -> Modifier
            },
        )
        .then(
            if (variant == TagChipVariant.Static) {
                Modifier
            } else {
                Modifier.semantics(mergeDescendants = true) {
                    contentDescription = description
                }
            },
        )
    Box(modifier = outer, contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(shape)
                .background(fill, shape)
                .border(1.dp, border, shape)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (fillWidth && count != null) Arrangement.SpaceBetween else Arrangement.Start,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
                if (variant == TagChipVariant.Selectable && selected) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(14.dp).padding(end = 2.dp),
                    )
                } else if (leadingHash) {
                    Text(
                        "#",
                        color = fg.copy(alpha = 0.66f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                }
                Text(
                    label,
                    color = fg,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    fontWeight = if (variant == TagChipVariant.Static) FontWeight.Medium else FontWeight.SemiBold,
                    softWrap = true,
                )
                if (count != null && count > 0) {
                    Text(
                        count.toString(),
                        color = fg.copy(alpha = 0.78f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.padding(start = 5.dp),
                    )
                }
            }
            if (variant == TagChipVariant.Removable) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = null,
                    tint = fg.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp).padding(start = 2.dp),
                )
            }
        }
    }
}

@Composable
internal fun SourceBadge(
    text: String,
    kind: SourceKind,
    palette: Palette,
    modifier: Modifier = Modifier,
) {
    val dark = LocalIsDarkTheme.current
    val fill = if (kind == SourceKind.Website) ChickletPalettes.alertWarmSurface(dark) else palette.soft
    val fg = if (kind == SourceKind.Website) palette.acc else palette.act
    Row(
        modifier = modifier
            .background(fill, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            if (kind == SourceKind.Website) LitIcons.Globe else LitIcons.BookOpen,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(12.dp),
        )
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2)
    }
}

@Composable
internal fun SectionHeading(text: String, palette: Palette, modifier: Modifier = Modifier) {
    Text(
        text,
        color = palette.ink,
        style = AppType.sectionTitle,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
internal fun FieldLabel(text: String, palette: Palette, modifier: Modifier = Modifier) {
    Text(
        text,
        color = palette.ink,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier,
    )
}

enum class AppButtonStyle { Primary, Secondary, Text, Destructive }

@Composable
internal fun AppButton(
    label: String,
    onClick: () -> Unit,
    palette: Palette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: AppButtonStyle = AppButtonStyle.Primary,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(11.dp)
    val content: @Composable () -> Unit = {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
    when (style) {
        AppButtonStyle.Primary -> Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.heightIn(min = 48.dp),
            shape = shape,
            colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
        ) { content() }
        AppButtonStyle.Secondary -> OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.heightIn(min = 48.dp),
            shape = shape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.act),
        ) { content() }
        AppButtonStyle.Destructive -> OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.heightIn(min = 48.dp),
            shape = shape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.acc),
        ) { content() }
        AppButtonStyle.Text -> TextButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.heightIn(min = 48.dp),
        ) { content() }
    }
}

@Composable
internal fun EditorialTabRow(
    labels: List<String>,
    selectedIndex: Int,
    palette: Palette,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            labels.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                Column(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .selectable(selected = selected, role = Role.Tab) { onSelect(idx) },
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label,
                        color = if (selected) palette.act else palette.mut,
                        fontSize = 13.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(top = 10.dp, bottom = 9.dp),
                    )
                    Box(
                        modifier = Modifier
                            .height(2.5.dp)
                            .width(if (selected) 36.dp else 0.dp)
                            .background(
                                if (selected) palette.act else Color.Transparent,
                                RoundedCornerShape(2.dp),
                            ),
                    )
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
internal fun SegmentedPeriodBar(
    labels: List<String>,
    selectedIndex: Int,
    palette: Palette,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalIsDarkTheme.current
    val activeBg = ChickletPalettes.cardSurface(dark)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.panel, RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) activeBg else Color.Transparent, RoundedCornerShape(7.dp))
                    .selectable(selected = selected, role = Role.Tab) { onSelect(idx) }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (selected) palette.act else palette.mut,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun TonalField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    palette: Palette,
    modifier: Modifier = Modifier,
    inputModifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation =
        androidx.compose.ui.text.input.VisualTransformation.None,
    a11yLabel: String = placeholder,
    minHeight: Dp = 48.dp,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .background(palette.panel, RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = if (trailing != null) 4.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                leadingIcon,
                contentDescription = null,
                tint = palette.act,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Box(modifier = Modifier.weight(1f).padding(vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    placeholder,
                    color = palette.mut,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = palette.ink, fontSize = 14.5.sp),
                cursorBrush = SolidColor(palette.act),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                visualTransformation = visualTransformation,
                modifier = Modifier.fillMaxWidth().then(inputModifier).semantics { contentDescription = a11yLabel },
            )
        }
        if (trailing != null) trailing()
    }
}

@Composable
internal fun FlowChip(
    label: String,
    selected: Boolean,
    palette: Palette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    removable: Boolean = false,
    a11yLabel: String = label,
    role: Role = Role.Checkbox,
) {
    TagChip(
        label = label,
        variant = if (removable) TagChipVariant.Removable else TagChipVariant.Selectable,
        palette = palette,
        modifier = modifier,
        selected = selected,
        onClick = onClick,
        onRemove = if (removable) onClick else null,
        role = role,
        a11yLabel = a11yLabel,
        emphasize = accent && !removable,
    )
}

@Composable
internal fun Hairline(palette: Palette) {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
}

@Composable
internal fun MonogramAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val fill = ChickletPalettes.avatarFillForKey(name)
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(fill, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            authorInitials(name),
            color = Color(0xFFFFF1D6),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.36f / fontScale).sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
internal fun StickyActionBar(
    palette: Palette,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    primaryLabel: String,
    primaryEnabled: Boolean = true,
    onPrimary: () -> Unit,
) {
    val dark = LocalIsDarkTheme.current
    val lip = if (dark) Color(0xFF7E9F7C) else Color(0xFF0D241F)
    Column(modifier = modifier.fillMaxWidth().background(palette.bg)) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (secondaryLabel != null && onSecondary != null) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(palette.panel, RoundedCornerShape(11.dp))
                        .clickable(role = Role.Button, onClick = onSecondary)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        secondaryLabel,
                        color = palette.act,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .padding(bottom = 2.dp),
            ) {
                if (primaryEnabled) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { translationY = 4f }
                            .background(lip, RoundedCornerShape(11.dp)),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (primaryEnabled) palette.act else palette.rule, RoundedCornerShape(11.dp))
                        .clickable(enabled = primaryEnabled, role = Role.Button, onClick = onPrimary)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        primaryLabel,
                        color = if (primaryEnabled) palette.on else palette.mut,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GroupedCard(
    palette: Palette,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ChickletPalettes.cardSurface(dark), shape)
            .border(1.dp, palette.rule, shape)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        content = content,
    )
}

@Composable
internal fun GroupedRow(
    title: String,
    subtitle: String = "",
    icon: ImageVector,
    palette: Palette,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(vertical = 8.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(palette.panel, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = palette.act, modifier = Modifier.size(16.dp))
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, color = palette.ink, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, color = palette.mut, fontSize = 12.sp)
                }
            }
            if (onClick != null) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.act,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (showDivider) {
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
        }
    }
}

@Composable
internal fun AccentStatusBanner(
    isChallenge: Boolean,
    title: String,
    body: String?,
    palette: Palette,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val dark = LocalIsDarkTheme.current
    val surface = if (isChallenge) ChickletPalettes.verifyWarmSurface(dark) else ChickletPalettes.alertWarmSurface(dark)
    val barColor = if (isChallenge) ChickletPalettes.accentBarGold(dark) else palette.acc
    val icon = if (isChallenge) Icons.Filled.Info else Icons.Filled.Warning
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surface, shape),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .defaultMinSize(minHeight = 48.dp)
                .background(barColor),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = barColor, modifier = Modifier.size(16.dp))
                Text(title, color = palette.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            if (!body.isNullOrBlank()) {
                Text(body, color = palette.mut, fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
    }
}

@Composable
internal fun EmptyStateIllustration(
    icon: ImageVector,
    title: String,
    body: String,
    palette: Palette,
    modifier: Modifier = Modifier,
    ctaLabel: String? = null,
    onCta: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(palette.panel, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = palette.act, modifier = Modifier.size(26.dp))
        }
        Text(title, color = palette.ink, fontSize = 20.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
        if (body.isNotBlank()) {
            Text(body, color = palette.mut, fontSize = 13.5.sp)
        }
        if (ctaLabel != null && onCta != null) {
            AppButton(
                label = ctaLabel,
                onClick = onCta,
                palette = palette,
                style = AppButtonStyle.Primary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
internal fun SectionKicker(text: String, palette: Palette, modifier: Modifier = Modifier) {
    // Clean label role; decorative uppercase kickers were retired in the 0.4.1 design pass.
    Text(
        text,
        color = palette.act,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier,
    )
}
