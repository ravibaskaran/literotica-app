package com.litapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect

/** Original Reading Desk lead artwork viewBox (360 x 144); no text or sample content. */
internal const val BROWSE_LEAD_ART_ASPECT = 360f / 144f

private val WARM_INFO = Color(0xFFFFCC8E)
private val WARM_INFO_EXPANDED = Color(0xFFFFF4DA)
private val DEEP_INFO_INK = Color(0xFF123E3C)

/**
 * Lead caption, badge and info-control colours derived from the active 0.4.19 palette.
 * Warm pill/button tones stay warm in both themes with a dark ink for reliable contrast.
 */
internal data class BrowseLeadChrome(
    val caption: Color,
    val title: Color,
    val meta: Color,
    val badgeBackground: Color,
    val badgeInk: Color,
    val infoBackground: Color,
    val infoExpandedBackground: Color,
    val infoInk: Color,
) {
    companion object {
        fun forTheme(palette: Palette, dark: Boolean): BrowseLeadChrome = if (dark) {
            val caption = blendLeadColor(palette.soft, palette.bg, 0.25f)
            BrowseLeadChrome(
                caption = caption,
                title = palette.ink,
                meta = blendLeadColor(palette.ink, caption, 0.20f),
                badgeBackground = blendLeadColor(palette.ink, palette.acc, 0.16f),
                badgeInk = palette.bg,
                infoBackground = WARM_INFO,
                infoExpandedBackground = WARM_INFO_EXPANDED,
                infoInk = DEEP_INFO_INK,
            )
        } else {
            val caption = palette.act
            BrowseLeadChrome(
                caption = caption,
                title = palette.on,
                meta = blendLeadColor(palette.on, caption, 0.22f),
                badgeBackground = blendLeadColor(palette.on, palette.acc, 0.08f),
                badgeInk = palette.ink,
                infoBackground = WARM_INFO,
                infoExpandedBackground = WARM_INFO_EXPANDED,
                infoInk = DEEP_INFO_INK,
            )
        }
    }
}

/** Local vector palette for the lead landscape, derived from the active palette. */
internal data class BrowseLeadArtColors(
    val skyTop: Color,
    val skyBottom: Color,
    val sun: Color,
    val farHill: Color,
    val nearHill: Color,
    val water: Color,
    val reflection: Color,
    val hatch: Color,
    val shore: Color,
    val tower: Color,
    val towerBand: Color,
    val towerShadow: Color,
    val house: Color,
    val lamp: Color,
    val birds: Color,
)

internal fun browseLeadArtColors(palette: Palette, dark: Boolean): BrowseLeadArtColors = if (dark) {
    BrowseLeadArtColors(
        skyTop = blendLeadColor(palette.acc, palette.bg, 0.55f),
        skyBottom = blendLeadColor(palette.acc, palette.bg, 0.18f),
        sun = palette.ink,
        farHill = blendLeadColor(palette.acc, palette.bg, 0.66f),
        nearHill = blendLeadColor(palette.act, palette.bg, 0.58f),
        water = blendLeadColor(palette.act, palette.bg, 0.80f),
        reflection = blendLeadColor(palette.acc, palette.ink, 0.25f),
        hatch = blendLeadColor(palette.acc, palette.ink, 0.45f),
        shore = palette.bg,
        tower = palette.ink,
        towerBand = blendLeadColor(palette.acc, palette.bg, 0.36f),
        towerShadow = palette.bg,
        house = palette.bg,
        lamp = palette.ink,
        birds = palette.bg,
    )
} else {
    BrowseLeadArtColors(
        skyTop = blendLeadColor(palette.acc, palette.on, 0.20f),
        skyBottom = blendLeadColor(palette.acc, palette.on, 0.62f),
        sun = palette.bg,
        farHill = palette.acc,
        nearHill = palette.mut,
        water = palette.act,
        reflection = blendLeadColor(palette.on, palette.acc, 0.28f),
        hatch = blendLeadColor(palette.on, palette.acc, 0.35f),
        shore = palette.ink,
        tower = palette.on,
        towerBand = blendLeadColor(palette.acc, palette.ink, 0.15f),
        towerShadow = palette.ink,
        house = palette.ink,
        lamp = palette.on,
        birds = palette.ink,
    )
}

private fun blendLeadColor(from: Color, to: Color, fraction: Float): Color = Color(
    red = from.red + (to.red - from.red) * fraction,
    green = from.green + (to.green - from.green) * fraction,
    blue = from.blue + (to.blue - from.blue) * fraction,
    alpha = 1f,
)

/**
 * Locally drawn Reading Desk lead art: warm sky, sun, hills, water reflection and shore
 * silhouettes with a small lighthouse and house. Mirrors the reference 360 x 144 SVG with
 * Compose Canvas primitives; no network, bitmap or embedded text.
 */
@Composable
internal fun BrowseLeadArtwork(
    palette: Palette,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = remember(palette, dark) { browseLeadArtColors(palette, dark) }
    Canvas(modifier) {
        val sx = size.width / 360f
        val sy = size.height / 144f

        fun polygon(vararg points: Float): Path {
            val path = Path()
            var index = 0
            while (index + 1 < points.size) {
                val px = points[index] * sx
                val py = points[index + 1] * sy
                if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
                index += 2
            }
            path.close()
            return path
        }

        fun polyline(vararg points: Float): Path {
            val path = Path()
            var index = 0
            while (index + 1 < points.size) {
                val px = points[index] * sx
                val py = points[index + 1] * sy
                if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
                index += 2
            }
            return path
        }

        val thin = 2f * sx

        // Warm dusk sky and sun.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(colors.skyTop, colors.skyBottom),
                startY = 0f,
                endY = size.height,
            ),
            size = size,
        )
        drawCircle(
            color = colors.sun,
            radius = 40f * sx,
            center = Offset(231f * sx, 68f * sy),
        )

        // Far and near hills.
        drawPath(
            path = polygon(
                0f, 54f, 42f, 62f, 63f, 76f, 91f, 74f, 126f, 89f, 164f, 81f,
                198f, 95f, 269f, 86f, 327f, 59f, 360f, 66f, 360f, 134f, 0f, 134f,
            ),
            color = colors.farHill,
        )
        drawPath(
            path = polygon(
                0f, 64f, 58f, 74f, 95f, 95f, 118f, 89f, 144f, 102f, 232f, 101f,
                260f, 97f, 312f, 75f, 360f, 73f, 360f, 119f, 0f, 119f,
            ),
            color = colors.nearHill,
        )

        // Water, sun path and clipped horizontal hatch.
        drawRect(
            color = colors.water,
            topLeft = Offset(0f, 99f * sy),
            size = Size(size.width, size.height - 99f * sy),
        )
        drawPath(
            path = polygon(
                174f, 101f, 287f, 101f, 197f, 104f, 275f, 106f, 201f, 108f,
                244f, 111f, 174f, 112f, 240f, 115f, 195f, 116f, 228f, 118f,
                176f, 119f, 214f, 122f, 192f, 123f, 201f, 127f, 172f, 121f,
                190f, 115f, 167f, 114f, 200f, 107f,
            ),
            color = colors.reflection,
        )
        clipRect(top = 99f * sy, bottom = 141f * sy) {
            val hatchColor = colors.hatch.copy(alpha = 0.55f)
            var hatchY = 2f
            while (hatchY <= 144f) {
                drawLine(
                    color = hatchColor,
                    start = Offset(0f, hatchY * sy),
                    end = Offset(size.width, hatchY * sy),
                    strokeWidth = 0.5f * sy,
                )
                hatchY += 5f
            }
        }

        // Dark shore foreground.
        drawPath(
            path = polygon(
                0f, 78f, 40f, 87f, 60f, 96f, 75f, 105f, 117f, 111f, 92f, 119f,
                167f, 131f, 216f, 136f, 275f, 126f, 289f, 109f, 318f, 103f,
                360f, 75f, 360f, 144f, 0f, 144f,
            ),
            color = colors.shore,
        )

        // Lighthouse: tower, bands, cap, roof and base.
        drawPath(path = polygon(300f, 96f, 305f, 50f, 315f, 50f, 319f, 98f), color = colors.tower)
        drawPath(path = polygon(305f, 53f, 303f, 65f, 317f, 71f, 315f, 59f), color = colors.towerBand)
        drawPath(path = polygon(302f, 75f, 301f, 86f, 318f, 92f, 317f, 81f), color = colors.towerBand)
        drawPath(path = polygon(301f, 48f, 319f, 48f, 319f, 53f, 301f, 53f), color = colors.towerShadow)
        drawPath(path = polygon(302f, 39f, 310f, 31f, 318f, 39f), color = colors.towerShadow)
        drawPath(path = polygon(297f, 97f, 327f, 97f, 327f, 104f, 297f, 104f), color = colors.towerShadow)
        drawLine(colors.birds, Offset(305f * sx, 39f * sy), Offset(305f * sx, 48f * sy), strokeWidth = thin)
        drawLine(colors.birds, Offset(310f * sx, 39f * sy), Offset(310f * sx, 48f * sy), strokeWidth = thin)
        drawLine(colors.birds, Offset(315f * sx, 39f * sy), Offset(315f * sx, 48f * sy), strokeWidth = thin)

        // Two small birds over the water.
        drawPath(
            path = polyline(116f, 53f, 120f, 52f, 124f, 54f, 127f, 57f, 130f, 53f, 134f, 50f, 138f, 50f),
            color = colors.birds,
            style = Stroke(width = thin),
        )
        drawPath(
            path = polyline(155f, 62f, 159f, 61f, 162f, 63f, 164f, 65f, 167f, 61f, 170f, 59f, 173f, 59f),
            color = colors.birds,
            style = Stroke(width = thin),
        )

        // House silhouette and lit window line on the shore.
        drawPath(path = polygon(121f, 98f, 176f, 98f, 169f, 104f, 129f, 104f), color = colors.house)
        drawPath(path = polygon(138f, 89f, 162f, 89f, 168f, 99f, 133f, 99f), color = colors.house)
        drawPath(path = polygon(142f, 82f, 146f, 82f, 146f, 90f, 142f, 90f), color = colors.house)
        drawLine(colors.lamp, Offset(140f * sx, 93f * sy), Offset(160f * sx, 93f * sy), strokeWidth = thin)
    }
}
