package com.litapp.ui

import android.provider.Settings
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** One app-wide appearance setting supplies every native colour role. */
enum class ThemeMode { System, Light, Dark }

/** User-settable layout density across Browse, Search, Lists, Hubs, and Library. */
enum class LayoutDensity { Compact, Spacious }

/** Spacing and sizing tokens derived from `docs/design/UI-BASELINE.md`. */
data class DensityTokens(
    val density: LayoutDensity,
    val gutter: Dp,
    val sectionGap: Dp,
    val rowVerticalPad: Dp,
    val gridGap: Dp,
    val jacketWidth: Dp,
    val jacketHeight: Dp,
    val minTouchTarget: Dp = 48.dp,
)

val CompactDensityTokens = DensityTokens(
    density = LayoutDensity.Compact,
    gutter = 16.dp,
    sectionGap = 12.dp,
    rowVerticalPad = 8.dp,
    gridGap = 8.dp,
    jacketWidth = 36.dp,
    jacketHeight = 48.dp,
    minTouchTarget = 48.dp,
)

val SpaciousDensityTokens = DensityTokens(
    density = LayoutDensity.Spacious,
    gutter = 20.dp,
    sectionGap = 20.dp,
    rowVerticalPad = 14.dp,
    gridGap = 12.dp,
    jacketWidth = 46.dp,
    jacketHeight = 62.dp,
    minTouchTarget = 48.dp,
)

fun densityTokensFor(density: LayoutDensity): DensityTokens = when (density) {
    LayoutDensity.Compact -> CompactDensityTokens
    LayoutDensity.Spacious -> SpaciousDensityTokens
}

fun parseLayoutDensity(raw: String?): LayoutDensity =
    LayoutDensity.entries.firstOrNull { it.name == raw } ?: LayoutDensity.Compact

val LocalDensityTokens = staticCompositionLocalOf { CompactDensityTokens }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

const val TABULAR_NUMS = "tnum"

/** High-contrast tactile chicklet surface tokens (fill, bottom lip edge, ink). */
data class ChickletTone(val fill: Color, val lip: Color, val ink: Color)

object ChickletPalettes {
    val GoldLight = Color(0xFF6E5312)
    val GoldSoftLight = Color(0x3CD5BD88)
    val GoldDark = Color(0xFFDFC78F)
    val GoldSoftDark = Color(0x28DFC78F)

    fun cardSurface(dark: Boolean): Color = if (dark) Color(0xFF243A32) else Color(0xFFFFFDF7)
    fun cardLip(dark: Boolean): Color = if (dark) Color(0xFF0A1412) else Color(0x2E182E2C)
    fun cardBorder(dark: Boolean): Color = if (dark) Color(0x33C4DDC2) else Color(0x29182E2C)

    fun topStories(dark: Boolean): ChickletTone = if (dark) {
        ChickletTone(Color(0xFF26594D), Color(0xFF122E27), Color(0xFFFFF9E8))
    } else {
        ChickletTone(Color(0xFF183D35), Color(0xFF0D241F), Color(0xFFFFF9E8))
    }

    fun contests(dark: Boolean): ChickletTone = if (dark) {
        ChickletTone(Color(0xFFA8523A), Color(0xFF5C2819), Color(0xFFFFF9E8))
    } else {
        ChickletTone(Color(0xFF97452E), Color(0xFF662A19), Color(0xFFFFF9E8))
    }

    fun topTags(dark: Boolean): ChickletTone = if (dark) {
        ChickletTone(Color(0xFF415F73), Color(0xFF21323D), Color(0xFFFFF9E8))
    } else {
        ChickletTone(Color(0xFF334C5C), Color(0xFF1F303B), Color(0xFFFFF9E8))
    }

    fun authors(dark: Boolean): ChickletTone = if (dark) {
        ChickletTone(Color(0xFF5D663E), Color(0xFF363B23), Color(0xFFFFF9E8))
    } else {
        ChickletTone(Color(0xFF525937), Color(0xFF353A22), Color(0xFFFFF9E8))
    }

    fun hotPrimary(dark: Boolean): ChickletTone = if (dark) {
        ChickletTone(Color(0xFFC4DDC2), Color(0xFF7E9F7C), Color(0xFF122B24))
    } else {
        ChickletTone(Color(0xFF183D35), Color(0xFF0D241F), Color(0xFFFFF9E8))
    }

    fun hotSecondary(dark: Boolean): ChickletTone = if (dark) {
        ChickletTone(Color(0xFFF0A382), Color(0xFFB3694C), Color(0xFF2D160F))
    } else {
        ChickletTone(Color(0xFF97452E), Color(0xFF662A19), Color(0xFFFFF9E8))
    }

    /** Account destination tones from the approved "Tactile shelf, quiet page" direction. */
    fun favorites(dark: Boolean): ChickletTone = contests(dark)
    fun readLater(dark: Boolean): ChickletTone = topStories(dark)
    fun activity(dark: Boolean): ChickletTone = topTags(dark)

    fun lists(dark: Boolean): ChickletTone = if (dark) {
        ChickletTone(Color(0xFF6A4F75), Color(0xFF3C2B44), Color(0xFFFFF9E8))
    } else {
        ChickletTone(Color(0xFF4B3A56), Color(0xFF2D2035), Color(0xFFFFF9E8))
    }

    fun selectedTag(dark: Boolean): ChickletTone = if (dark) {
        ChickletTone(Color(0xFFC4DDC2), Color(0xFF7E9F7C), Color(0xFF122B24))
    } else {
        ChickletTone(Color(0xFF183D35), Color(0xFF0D241F), Color(0xFFFFF9E8))
    }

    fun normalTag(dark: Boolean): ChickletTone = ChickletTone(
        fill = cardSurface(dark),
        lip = cardLip(dark),
        ink = if (dark) Color(0xFFF2EEE0) else Color(0xFF182E2C),
    )

    private val LightSpines = listOf(
        Color(0xFF183D35),
        Color(0xFF97452E),
        Color(0xFF334C5C),
        Color(0xFF525937),
        Color(0xFF4B3A56),
    )
    private val DarkSpines = listOf(
        Color(0xFF568C79),
        Color(0xFFD97B5D),
        Color(0xFF7A98AA),
        Color(0xFFA6AA74),
        Color(0xFF9D88AD),
    )

    fun spineColorForKey(key: String, dark: Boolean): Color {
        val list = if (dark) DarkSpines else LightSpines
        return list[abs(key.lowercase().hashCode()) % list.size]
    }

    fun avatarFillForKey(key: String): Color {
        val fills = listOf(
            Color(0xFF1E4B41),
            Color(0xFF97452E),
            Color(0xFF384B58),
            Color(0xFF564262),
            Color(0xFF5F6242),
        )
        return fills[abs(key.lowercase().hashCode()) % fills.size]
    }

    fun goldText(dark: Boolean): Color = if (dark) GoldDark else GoldLight
    fun goldSoft(dark: Boolean): Color = if (dark) GoldSoftDark else GoldSoftLight
    fun alertWarmSurface(dark: Boolean): Color = if (dark) Color(0xFF31241E) else Color(0xFFF4E9DF)
    fun verifyWarmSurface(dark: Boolean): Color = if (dark) Color(0xFF2E2A1E) else Color(0xFFF7F0DC)
    fun accentBarGold(dark: Boolean): Color = if (dark) Color(0xFFDFC78F) else Color(0xFFB58C35)
}

/** Deterministic 2-character uppercase initials for monogram author avatars. */
fun authorInitials(name: String): String {
    val clean = name.trim()
    if (clean.isEmpty()) return "?"
    val parts = clean.split(Regex("[\\s._-]+")).filter { it.isNotEmpty() }
    return if (parts.size >= 2) {
        "${parts[0][0]}${parts[1][0]}".uppercase()
    } else {
        clean.filter { it.isLetterOrDigit() }.take(2).ifEmpty { clean.take(2) }.uppercase()
    }
}

/** The nine native roles from `exports/design-tokens.json`. */
data class Palette(
    val bg: Color,
    val ink: Color,
    val mut: Color,
    val act: Color,
    val on: Color,
    val soft: Color,
    val rule: Color,
    val acc: Color,
    val panel: Color,
)

val LightPalette = Palette(
    bg = Color(0xFFFAF7EF),
    ink = Color(0xFF182E2C),
    mut = Color(0xFF52635E),
    act = Color(0xFF204A40),
    on = Color(0xFFFFF9E8),
    soft = Color(0xFFE2E9DC),
    rule = Color(0xFFCCD0C2),
    acc = Color(0xFF913E2C),
    panel = Color(0xFFEFEEE4),
)

val DarkPalette = Palette(
    bg = Color(0xFF152521),
    ink = Color(0xFFF0ECDE),
    mut = Color(0xFFBAC7BA),
    act = Color(0xFFC4DDC2),
    on = Color(0xFF17382F),
    soft = Color(0xFF2B4135),
    rule = Color(0xFF42554A),
    acc = Color(0xFFF4AF91),
    panel = Color(0xFF20322A),
)

/**
 * Material 3 color roles mapped from the LitApp palette so Material controls,
 * dialogs, ripples and sheets use the approved theme instead of default purple.
 */
fun materialColorScheme(palette: Palette, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = palette.act,
        onPrimary = palette.on,
        primaryContainer = palette.soft,
        onPrimaryContainer = palette.ink,
        inversePrimary = palette.act,
        secondary = palette.act,
        onSecondary = palette.on,
        secondaryContainer = palette.soft,
        onSecondaryContainer = palette.ink,
        tertiary = palette.acc,
        onTertiary = palette.on,
        tertiaryContainer = palette.panel,
        onTertiaryContainer = palette.ink,
        background = palette.bg,
        onBackground = palette.ink,
        surface = palette.bg,
        onSurface = palette.ink,
        surfaceVariant = palette.panel,
        onSurfaceVariant = palette.mut,
        surfaceTint = palette.act,
        surfaceContainer = palette.panel,
        surfaceContainerLow = palette.bg,
        surfaceContainerLowest = palette.bg,
        surfaceContainerHigh = palette.panel,
        surfaceContainerHighest = palette.panel,
        surfaceDim = palette.bg,
        surfaceBright = palette.panel,
        inverseSurface = palette.ink,
        inverseOnSurface = palette.bg,
        error = palette.acc,
        onError = palette.on,
        errorContainer = palette.panel,
        onErrorContainer = palette.ink,
        outline = palette.rule,
        outlineVariant = palette.rule,
        scrim = Color.Black,
    )
}

/** Shared editorial type roles (starting values from the approved 0.4.1 direction). */
object AppType {
    val screenTitle = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
    )
    val sectionTitle = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    )
    val storyTitle = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    )
    val body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )
    val supporting = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )
    val control = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    )
}

/** Respects the system animator duration scale (including 0 = remove animations). */
@Composable
fun rememberMotionEnabled(): Boolean {
    val context = LocalContext.current
    val scale = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    return scale > 0f
}

/** Duration helper: zero means instant cut when the system removes animations. */
@Composable
fun rememberMotionDuration(millis: Int): Int = if (rememberMotionEnabled()) millis else 0

/** A cover palette: paper, title ink and motif ink, in the handoff's order. */
data class CoverPalette(val paper: Color, val titleInk: Color, val motifInk: Color)

val CoverPalettes = listOf(
    CoverPalette(Color(0xFF183D35), Color(0xFFF9EBD3), Color(0xFF95B99E)),
    CoverPalette(Color(0xFF97452E), Color(0xFFFFF1D6), Color(0xFFF2AE80)),
    CoverPalette(Color(0xFF384B58), Color(0xFFFFF0D8), Color(0xFFBDCCD1)),
    CoverPalette(Color(0xFF403348), Color(0xFFF2E6CF), Color(0xFFCCA9C0)),
    CoverPalette(Color(0xFFD5BD88), Color(0xFF26392C), Color(0xFF786237)),
    CoverPalette(Color(0xFF5F6242), Color(0xFFF9EDD4), Color(0xFFCECC96)),
)

val MotifNames = listOf("slowWave", "foldedContours", "closeWave")

/** Relative luminance of an sRGB colour, per WCAG. */
fun luminance(color: Color): Double {
    fun channel(value: Float): Double {
        val v = value.toDouble()
        return if (v <= 0.04045) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
}

/** WCAG contrast ratio between two sRGB colours. */
fun contrast(a: Color, b: Color): Double {
    val first = luminance(a)
    val second = luminance(b)
    return (max(first, second) + 0.05) / (min(first, second) + 0.05)
}
