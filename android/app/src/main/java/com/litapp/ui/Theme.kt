package com.litapp.ui

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min

/** One app-wide appearance setting supplies every native colour role. */
enum class ThemeMode { System, Light, Dark }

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

/**
 * The jacket outline, derived per palette rather than taken from a fixed role.
 * A fixed divider role fails on exactly the papers that sit closest to the
 * surface, so the outline is only drawn when the paper blends into the surface,
 * and then it must clear both thresholds.
 */
fun outlineFor(paper: Color, surface: Color): Color? {
    if (contrast(paper, surface) >= 3.0) return null
    return if (luminance(paper) > 0.4) Color.Black else Color.White
}
