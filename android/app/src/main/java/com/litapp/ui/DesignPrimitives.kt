package com.litapp.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.contentDescription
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
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shiftPx = with(LocalDensity.current) { 2.dp.toPx() }
    val pressOffset by animateFloatAsState(
        targetValue = if (pressed) shiftPx else 0f,
        animationSpec = tween(durationMillis = 80),
        label = "chickletPress",
    )
    val shape = RoundedCornerShape(12.dp)
    val lipHeight = 3.dp

    Box(
        modifier = modifier
            .heightIn(min = if (compact) 60.dp else 82.dp)
            .padding(bottom = lipHeight)
            .semantics(mergeDescendants = true) {
                contentDescription = if (subtitle.isNotBlank()) "$title. $subtitle" else title
            },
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
                .heightIn(min = if (compact) 60.dp else 82.dp)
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
                Text(
                    title,
                    color = tone.ink,
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        color = tone.ink.copy(alpha = 0.86f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp),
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
) {
    val dark = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shiftPx = with(LocalDensity.current) { 1.5.dp.toPx() }
    val pressOffset by animateFloatAsState(
        targetValue = if (pressed) shiftPx else 0f,
        animationSpec = tween(durationMillis = 70),
        label = "tagChickletPress",
    )
    val shape = RoundedCornerShape(9.dp)
    val borderColor = if (bordered) ChickletPalettes.cardBorder(dark) else Color.Transparent

    // Outer tap container guarantees >= 48dp touch height without inflating keycap visually
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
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
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (count != null && count > 0) {
                    val isInverted = tone.ink != (if (dark) Color(0xFFF2EEE0) else Color(0xFF182E2C))
                    val badgeBg = when {
                        isInverted -> Color(0x33FFF9E8)
                        countHot -> if (dark) Color(0x28F0A382) else Color(0x2297452E)
                        else -> if (dark) Color(0x26C4DDC2) else Color(0x18183D35)
                    }
                    val badgeFg = when {
                        isInverted -> tone.ink
                        countHot -> if (dark) Color(0xFFF0A382) else Color(0xFF97452E)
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
                        .selectable(selected = selected, role = Role.Tab) { onSelect(idx) }
                        .semantics { contentDescription = label },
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
                    .semantics { contentDescription = label }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (selected) palette.act else palette.mut,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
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
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation =
        androidx.compose.ui.text.input.VisualTransformation.None,
    a11yLabel: String = placeholder,
    minHeight: Dp = 44.dp,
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
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = a11yLabel },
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
) {
    val dark = LocalIsDarkTheme.current
    val bg = when {
        selected -> palette.act
        accent -> if (dark) Color(0x28F0A382) else Color(0x1C97452E)
        else -> palette.panel
    }
    val fg = when {
        selected -> palette.on
        accent -> palette.acc
        else -> palette.ink
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = a11yLabel
                if (selected) this.selected = true
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .background(bg, RoundedCornerShape(10.dp))
                .padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                label,
                color = fg,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (removable) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = null,
                    tint = fg.copy(alpha = 0.8f),
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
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
            fontSize = (size.value * 0.36f).sp,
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
                        maxLines = 1,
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
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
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
        Text(body, color = palette.mut, fontSize = 13.5.sp)
        if (ctaLabel != null && onCta != null) {
            TagChicklet(
                label = ctaLabel,
                tone = ChickletPalettes.hotPrimary(LocalIsDarkTheme.current),
                bordered = false,
                onClick = onCta,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
internal fun SectionKicker(text: String, palette: Palette, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        color = palette.acc,
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.1.sp,
        modifier = modifier,
    )
}
