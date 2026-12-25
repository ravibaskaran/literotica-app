package com.litapp.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight inline Material-style monochrome vector icons so LitApp stays on
 * `material-icons-core` with zero extra dependencies.
 */
internal object LitIcons {
    val Bookmark: ImageVector by lazy {
        strokeIcon("LitBookmark") {
            moveTo(19f, 21f)
            lineTo(12f, 16f)
            lineTo(5f, 21f)
            verticalLineTo(5f)
            curveTo(5f, 3.9f, 5.9f, 3f, 7f, 3f)
            horizontalLineTo(17f)
            curveTo(18.1f, 3f, 19f, 3.9f, 19f, 5f)
            close()
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("LitDownload") {
            moveTo(12f, 3f)
            verticalLineTo(15f)
            moveTo(8f, 11f)
            lineTo(12f, 15f)
            lineTo(16f, 11f)
            moveTo(4f, 19f)
            horizontalLineTo(20f)
        }
    }

    val Trophy: ImageVector by lazy {
        strokeIcon("LitTrophy") {
            moveTo(6f, 4f)
            horizontalLineTo(18f)
            verticalLineTo(9f)
            curveTo(18f, 12.3f, 15.3f, 15f, 12f, 15f)
            curveTo(8.7f, 15f, 6f, 12.3f, 6f, 9f)
            close()
            moveTo(6f, 6f)
            horizontalLineTo(3.5f)
            verticalLineTo(8f)
            curveTo(3.5f, 9.4f, 4.6f, 10.5f, 6f, 10.5f)
            moveTo(18f, 6f)
            horizontalLineTo(20.5f)
            verticalLineTo(8f)
            curveTo(20.5f, 9.4f, 19.4f, 10.5f, 18f, 10.5f)
            moveTo(12f, 15f)
            verticalLineTo(20f)
            moveTo(8f, 20f)
            horizontalLineTo(16f)
        }
    }

    val Hash: ImageVector by lazy {
        strokeIcon("LitHash") {
            moveTo(4f, 9f)
            horizontalLineTo(20f)
            moveTo(4f, 15f)
            horizontalLineTo(20f)
            moveTo(10f, 3f)
            lineTo(8f, 21f)
            moveTo(16f, 3f)
            lineTo(14f, 21f)
        }
    }

    val Clock: ImageVector by lazy {
        strokeIcon("LitClock") {
            moveTo(12f, 3f)
            curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
            curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
            curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
            curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
            close()
            moveTo(12f, 7f)
            verticalLineTo(12f)
            lineTo(15.5f, 14f)
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("LitLock") {
            moveTo(6f, 11f)
            horizontalLineTo(18f)
            curveTo(19.1f, 11f, 20f, 11.9f, 20f, 13f)
            verticalLineTo(19f)
            curveTo(20f, 20.1f, 19.1f, 21f, 18f, 21f)
            horizontalLineTo(6f)
            curveTo(4.9f, 21f, 4f, 20.1f, 4f, 19f)
            verticalLineTo(13f)
            curveTo(4f, 11.9f, 4.9f, 11f, 6f, 11f)
            close()
            moveTo(8f, 11f)
            verticalLineTo(7f)
            curveTo(8f, 4.8f, 9.8f, 3f, 12f, 3f)
            curveTo(14.2f, 3f, 16f, 4.8f, 16f, 7f)
            verticalLineTo(11f)
        }
    }

    val BookOpen: ImageVector by lazy {
        strokeIcon("LitBookOpen") {
            moveTo(4f, 19.5f)
            verticalLineTo(6f)
            curveTo(4f, 4.9f, 4.9f, 4f, 6f, 4f)
            horizontalLineTo(19f)
            verticalLineTo(20f)
            horizontalLineTo(6f)
            curveTo(4.9f, 20f, 4f, 19.1f, 4f, 18f)
            curveTo(4f, 16.9f, 4.9f, 16f, 6f, 16f)
            horizontalLineTo(19f)
        }
    }

    val Visibility: ImageVector by lazy {
        strokeIcon("LitVisibility") {
            moveTo(2f, 12f)
            curveTo(4.5f, 7.2f, 8f, 5f, 12f, 5f)
            curveTo(16f, 5f, 19.5f, 7.2f, 22f, 12f)
            curveTo(19.5f, 16.8f, 16f, 19f, 12f, 19f)
            curveTo(8f, 19f, 4.5f, 16.8f, 2f, 12f)
            close()
            moveTo(12f, 9f)
            curveTo(13.66f, 9f, 15f, 10.34f, 15f, 12f)
            curveTo(15f, 13.66f, 13.66f, 15f, 12f, 15f)
            curveTo(10.34f, 15f, 9f, 13.66f, 9f, 12f)
            curveTo(9f, 10.34f, 10.34f, 9f, 12f, 9f)
            close()
        }
    }

    val VisibilityOff: ImageVector by lazy {
        strokeIcon("LitVisibilityOff") {
            moveTo(3f, 3f)
            lineTo(21f, 21f)
            moveTo(9.9f, 5.2f)
            curveTo(10.6f, 5.07f, 11.3f, 5f, 12f, 5f)
            curveTo(16f, 5f, 19.5f, 7.2f, 22f, 12f)
            curveTo(21.1f, 13.7f, 19.9f, 15.1f, 18.6f, 16.2f)
            moveTo(14.1f, 18.7f)
            curveTo(13.4f, 18.9f, 12.7f, 19f, 12f, 19f)
            curveTo(8f, 19f, 4.5f, 16.8f, 2f, 12f)
            curveTo(3.1f, 9.9f, 4.6f, 8.2f, 6.4f, 7.1f)
        }
    }

    val FilterSliders: ImageVector by lazy {
        strokeIcon("LitFilterSliders") {
            moveTo(4f, 6f)
            horizontalLineTo(20f)
            moveTo(7f, 12f)
            horizontalLineTo(17f)
            moveTo(10f, 18f)
            horizontalLineTo(14f)
        }
    }

    val Globe: ImageVector by lazy {
        strokeIcon("LitGlobe") {
            moveTo(12f, 3f)
            curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
            curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
            curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
            curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
            close()
            moveTo(3f, 12f)
            horizontalLineTo(21f)
            moveTo(12f, 3f)
            curveTo(9.5f, 5.5f, 8.2f, 8.6f, 8.2f, 12f)
            curveTo(8.2f, 15.4f, 9.5f, 18.5f, 12f, 21f)
            moveTo(12f, 3f)
            curveTo(14.5f, 5.5f, 15.8f, 8.6f, 15.8f, 12f)
            curveTo(15.8f, 15.4f, 14.5f, 18.5f, 12f, 21f)
        }
    }

    val Listen: ImageVector by lazy {
        strokeIcon("LitListen") {
            moveTo(4f, 14f)
            curveTo(4f, 10.7f, 6.7f, 8f, 10f, 8f)
            horizontalLineTo(14f)
            curveTo(17.3f, 8f, 20f, 10.7f, 20f, 14f)
            verticalLineTo(18f)
            moveTo(4f, 14f)
            verticalLineTo(18f)
            moveTo(4f, 14f)
            curveTo(2.9f, 14f, 2f, 14.9f, 2f, 16f)
            verticalLineTo(18f)
            curveTo(2f, 19.1f, 2.9f, 20f, 4f, 20f)
            horizontalLineTo(6f)
            verticalLineTo(14f)
            close()
            moveTo(20f, 14f)
            curveTo(21.1f, 14f, 22f, 14.9f, 22f, 16f)
            verticalLineTo(18f)
            curveTo(22f, 19.1f, 21.1f, 20f, 20f, 20f)
            horizontalLineTo(18f)
            verticalLineTo(14f)
            close()
        }
    }

    val Play: ImageVector by lazy {
        strokeIcon("LitPlay") {
            moveTo(7f, 4f)
            lineTo(20f, 12f)
            lineTo(7f, 20f)
            close()
        }
    }

    val Pause: ImageVector by lazy {
        strokeIcon("LitPause") {
            moveTo(7f, 4f)
            verticalLineTo(20f)
            moveTo(17f, 4f)
            verticalLineTo(20f)
        }
    }

    val Stop: ImageVector by lazy {
        strokeIcon("LitStop") {
            moveTo(5f, 5f)
            horizontalLineTo(19f)
            verticalLineTo(19f)
            horizontalLineTo(5f)
            close()
        }
    }

    val Next: ImageVector by lazy {
        strokeIcon("LitNext") {
            moveTo(5f, 5f)
            lineTo(13f, 12f)
            lineTo(5f, 19f)
            close()
            moveTo(16f, 5f)
            verticalLineTo(19f)
        }
    }

    val Previous: ImageVector by lazy {
        strokeIcon("LitPrevious") {
            moveTo(19f, 5f)
            lineTo(11f, 12f)
            lineTo(19f, 19f)
            close()
            moveTo(8f, 5f)
            verticalLineTo(19f)
        }
    }

    private fun strokeIcon(
        name: String,
        build: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = build,
    ).build()
}
