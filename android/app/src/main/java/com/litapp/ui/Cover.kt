package com.litapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.Native
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import org.json.JSONObject

/** Aspect ratio shared by rendered story jackets. */
internal const val JACKET_ASPECT = 0.69f

/** Cover parameters are deterministic; keep a bounded LRU so long sessions stay bounded. */
private const val COVER_CACHE_MAX = 256
private val coverCache = object : LinkedHashMap<String, Triple<Int, Int, Int>>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Triple<Int, Int, Int>>?): Boolean =
        size > COVER_CACHE_MAX
}

fun coverParams(coverKey: String): Triple<Int, Int, Int> {
    synchronized(coverCache) {
        coverCache[coverKey]?.let { return it }
    }
    val reply = JSONObject(
        Native.call(JSONObject().put("method", "cover_params").put("coverKey", coverKey).toString())
            ?: error("core error in cover_params: reply unavailable"),
    )
    val error = reply.optString("error", "")
    if (error.isNotEmpty()) error("core error in cover_params: $error")
    val params = Triple(reply.getInt("palette"), reply.getInt("motif"), reply.getInt("phase"))
    synchronized(coverCache) { coverCache[coverKey] = params }
    return params
}

/**
 * The typeset jacket. Everything is derived from the cover key, so the same
 * work shows the same jacket on every route and in both themes. The band draws
 * 14 paths before clipping, which is what the baseline renders show.
 *
 * The baseline draws no keyline around a jacket, so none is drawn here either.
 */
@Composable
fun Jacket(
    coverKey: String,
    title: String,
    category: String,
    surface: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
) {
    val (paletteIndex, motifIndex, phase) = remember(coverKey) { coverParams(coverKey) }
    val cover = CoverPalettes[paletteIndex]
    val measurer = rememberTextMeasurer()

    Canvas(modifier.clip(RoundedCornerShape(cornerRadius))) {
        val w = size.width
        val h = size.height
        drawRect(cover.paper)

        val margin = w * 0.08f
        val ruleY = h * 0.09f
        drawLine(
            color = cover.titleInk,
            start = Offset(margin, ruleY),
            end = Offset(w - margin, ruleY),
            strokeWidth = max(1f, h * 0.006f),
        )

        val labelStyle = TextStyle(
            color = cover.titleInk,
            fontSize = (h * 0.045f).toSp(),
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
        )
        val label = category.uppercase()
        if (label.isNotEmpty()) {
            val measured = measurer.measure(label, labelStyle, constraints = Constraints(maxWidth = (w - 2 * margin).toInt()))
            drawText(measured, topLeft = Offset(margin, ruleY + h * 0.03f))
        }

        val bandTop = h * 0.71f
        val titleStyle = TextStyle(
            color = cover.titleInk,
            fontSize = (h * 0.125f).toSp(),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            lineHeight = (h * 0.14f).toSp(),
        )
        val titleLayout = measurer.measure(
            title.ifBlank { "Untitled" },
            titleStyle,
            constraints = Constraints(maxWidth = (w - 2 * margin).toInt()),
            maxLines = 4,
        )
        val titleTop = (bandTop - titleLayout.size.height - h * 0.04f).coerceAtLeast(ruleY + h * 0.12f)
        drawText(titleLayout, topLeft = Offset(margin, titleTop))

        clipRect(left = 0f, top = bandTop, right = w, bottom = h) {
            val stroke = max(1f, h * 0.006f)
            for (j in 0 until 14) {
                val path = Path()
                var first = true
                var u = 0f
                while (u <= 1.0001f) {
                    val y = h * (0.69f + 0.033f * j + motifOffset(motifIndex, j, u, phase))
                    val x = w * u
                    if (first) {
                        path.moveTo(x, y)
                        first = false
                    } else {
                        path.lineTo(x, y)
                    }
                    u += 0.02f
                }
                drawPath(path, color = cover.motifInk, style = Stroke(width = stroke))
            }
        }
    }
}

/**
 * The motif offset. `foldedContours` (motif index 1) pushes the contours down
 * toward the edges; the wave motifs undulate, with `motifIndex` scaling the
 * number of undulations.
 */
private fun motifOffset(motifIndex: Int, j: Int, u: Float, phase: Int): Float =
    if (motifIndex == 1) {
        0.33f * abs(u - 0.45f)
    } else {
        0.085f * sin(PI.toFloat() * ((1.25f + 0.45f * motifIndex) * u + phase / 255f))
    }
