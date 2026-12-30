package com.zerodb.audio.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Ultra-lightweight custom geometric vector icons for 0dB (zero `material-icons-extended` bloat).
 * Keeps debug APK lean (< 25 MB) while matching Spotify / Apple Music / Lucide crisp 24dp geometry.
 */
object ZeroDbIcons {

    private fun strokeIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()
    }

    val Library: ImageVector by lazy {
        strokeIcon("Library") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 18f); verticalLineTo(5f); lineTo(21f, 3f); verticalLineTo(16f)
                moveTo(9f, 9f); lineTo(21f, 7f)
            }
            path(fill = SolidColor(Color.White)) {
                // Two clean note heads
                moveTo(6f, 18f); curveTo(6f, 16.34f, 7.34f, 15f, 9f, 15f)
                curveTo(10.66f, 15f, 12f, 16.34f, 12f, 18f)
                curveTo(12f, 19.66f, 10.66f, 21f, 9f, 21f)
                curveTo(7.34f, 21f, 6f, 19.66f, 6f, 18f); close()
                moveTo(15f, 16f); curveTo(15f, 14.34f, 16.34f, 13f, 18f, 13f)
                curveTo(19.66f, 13f, 21f, 14.34f, 21f, 16f)
                curveTo(21f, 17.66f, 19.66f, 19f, 18f, 19f)
                curveTo(16.34f, 19f, 15f, 17.66f, 15f, 16f); close()
            }
        }
    }

    val Tune: ImageVector by lazy {
        strokeIcon("Tune") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                moveTo(4f, 21f); verticalLineTo(14f); moveTo(4f, 10f); verticalLineTo(3f)
                moveTo(12f, 21f); verticalLineTo(12f); moveTo(12f, 8f); verticalLineTo(3f)
                moveTo(20f, 21f); verticalLineTo(16f); moveTo(20f, 12f); verticalLineTo(3f)
                moveTo(2f, 14f); horizontalLineTo(6f)
                moveTo(10f, 8f); horizontalLineTo(14f)
                moveTo(18f, 16f); horizontalLineTo(22f)
            }
        }
    }

    val UsbDac: ImageVector by lazy {
        strokeIcon("UsbDac") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f); verticalLineTo(19f)
                moveTo(9f, 6f); lineTo(12f, 3f); lineTo(15f, 6f)
                moveTo(12f, 15f); lineTo(7f, 11f); verticalLineTo(9f)
                moveTo(12f, 13f); lineTo(17f, 9f); verticalLineTo(7f)
                moveTo(10f, 19f); horizontalLineTo(14f); verticalLineTo(21f); horizontalLineTo(10f); close()
            }
        }
    }

    val Play: ImageVector by lazy {
        strokeIcon("Play") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 5.2f); lineTo(19.5f, 12f); lineTo(7f, 18.8f); close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        strokeIcon("Pause") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6.5f, 5f); horizontalLineTo(10f); verticalLineTo(19f); horizontalLineTo(6.5f); close()
                moveTo(14f, 5f); horizontalLineTo(17.5f); verticalLineTo(19f); horizontalLineTo(14f); close()
            }
        }
    }

    val SkipNext: ImageVector by lazy {
        strokeIcon("SkipNext") {
            path(fill = SolidColor(Color.White)) {
                moveTo(5.5f, 6f); lineTo(14.5f, 12f); lineTo(5.5f, 18f); close()
                moveTo(16.5f, 6f); horizontalLineTo(18.5f); verticalLineTo(18f); horizontalLineTo(16.5f); close()
            }
        }
    }

    val SkipPrevious: ImageVector by lazy {
        strokeIcon("SkipPrevious") {
            path(fill = SolidColor(Color.White)) {
                moveTo(18.5f, 6f); lineTo(9.5f, 12f); lineTo(18.5f, 18f); close()
                moveTo(5.5f, 6f); horizontalLineTo(7.5f); verticalLineTo(18f); horizontalLineTo(5.5f); close()
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("ChevronDown") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
            }
        }
    }

    val Queue: ImageVector by lazy {
        strokeIcon("Queue") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                moveTo(4f, 6f); horizontalLineTo(16f)
                moveTo(4f, 11f); horizontalLineTo(16f)
                moveTo(4f, 16f); horizontalLineTo(11f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(15f, 14f); lineTo(20f, 17f); lineTo(15f, 20f); close()
            }
        }
    }

    val EqWave: ImageVector by lazy {
        strokeIcon("EqWave") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                moveTo(4f, 10f); verticalLineTo(14f)
                moveTo(8f, 6f); verticalLineTo(18f)
                moveTo(12f, 3f); verticalLineTo(21f)
                moveTo(16f, 7f); verticalLineTo(17f)
                moveTo(20f, 10f); verticalLineTo(14f)
            }
        }
    }

    val Folder: ImageVector by lazy {
        strokeIcon("Folder") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 7f); verticalLineTo(18f); horizontalLineTo(21f); verticalLineTo(9f)
                horizontalLineTo(11f); lineTo(9f, 7f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                moveTo(11f, 4f); curveTo(14.87f, 4f, 18f, 7.13f, 18f, 11f)
                curveTo(18f, 14.87f, 14.87f, 18f, 11f, 18f)
                curveTo(7.13f, 18f, 4f, 14.87f, 4f, 11f)
                curveTo(4f, 7.13f, 7.13f, 4f, 11f, 4f)
                moveTo(20f, 20f); lineTo(16.2f, 16.2f)
            }
        }
    }

    val Add: ImageVector by lazy {
        strokeIcon("Add") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 5f); verticalLineTo(19f); moveTo(5f, 12f); horizontalLineTo(19f)
            }
        }
    }

    val Remove: ImageVector by lazy {
        strokeIcon("Remove") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 2.0f, strokeLineCap = StrokeCap.Round) {
                moveTo(5f, 12f); horizontalLineTo(19f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6f); horizontalLineTo(20f)
                moveTo(9f, 6f); verticalLineTo(4f); horizontalLineTo(15f); verticalLineTo(6f)
                moveTo(6f, 6f); lineTo(7f, 20f); horizontalLineTo(17f); lineTo(18f, 6f)
            }
        }
    }

    val Upload: ImageVector by lazy {
        strokeIcon("Upload") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 16f); verticalLineTo(4f)
                moveTo(7f, 9f); lineTo(12f, 4f); lineTo(17f, 9f)
                moveTo(4f, 20f); horizontalLineTo(20f)
            }
        }
    }

    val Save: ImageVector by lazy {
        strokeIcon("Save") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 4f); horizontalLineTo(16f); lineTo(20f, 8f); verticalLineTo(20f); horizontalLineTo(5f); close()
                moveTo(8f, 4f); verticalLineTo(9f); horizontalLineTo(14f); verticalLineTo(4f)
                moveTo(8f, 20f); verticalLineTo(14f); horizontalLineTo(16f); verticalLineTo(20f)
            }
        }
    }

    val Bolt: ImageVector by lazy {
        strokeIcon("Bolt") {
            path(fill = SolidColor(Color.White)) {
                moveTo(13f, 2f); lineTo(4f, 14f); horizontalLineTo(11f); lineTo(10f, 22f)
                lineTo(20f, 10f); horizontalLineTo(13f); close()
            }
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("Shield") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f); lineTo(19f, 6f); verticalLineTo(11.5f)
                curveTo(19f, 16.2f, 15.9f, 19.6f, 12f, 21f)
                curveTo(8.1f, 19.6f, 5f, 16.2f, 5f, 11.5f)
                verticalLineTo(6f); close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20f, 12f); curveTo(20f, 16.42f, 16.42f, 20f, 12f, 20f)
                curveTo(7.58f, 20f, 4f, 16.42f, 4f, 12f)
                curveTo(4f, 7.58f, 7.58f, 4f, 12f, 4f)
                curveTo(15.2f, 4f, 17.95f, 5.88f, 19.22f, 8.6f)
                moveTo(20f, 4f); verticalLineTo(9f); horizontalLineTo(15f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Inner circle
                moveTo(12f, 9f); curveTo(13.66f, 9f, 15f, 10.34f, 15f, 12f)
                curveTo(15f, 13.66f, 13.66f, 15f, 12f, 15f)
                curveTo(10.34f, 15f, 9f, 13.66f, 9f, 12f)
                curveTo(9f, 10.34f, 10.34f, 9f, 12f, 9f)
                // Clean outer gear ticks
                moveTo(12f, 3f); verticalLineTo(5.2f)
                moveTo(12f, 18.8f); verticalLineTo(21f)
                moveTo(3f, 12f); horizontalLineTo(5.2f)
                moveTo(18.8f, 12f); horizontalLineTo(21f)
                moveTo(5.64f, 5.64f); lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f); lineTo(18.36f, 18.36f)
                moveTo(18.36f, 5.64f); lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f); lineTo(5.64f, 18.36f)
            }
        }
    }

    val Headphones: ImageVector by lazy {
        strokeIcon("Headphones") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 18f); verticalLineTo(12f)
                curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
                curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
                verticalLineTo(18f)
                moveTo(21f, 19f); curveTo(21f, 20.1f, 20.1f, 21f, 19f, 21f)
                horizontalLineTo(18f); curveTo(16.9f, 21f, 16f, 20.1f, 16f, 19f)
                verticalLineTo(16f); curveTo(16f, 14.9f, 16.9f, 14f, 18f, 14f)
                horizontalLineTo(21f); verticalLineTo(19f)
                moveTo(3f, 19f); curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f)
                horizontalLineTo(6f); curveTo(7.1f, 21f, 8f, 20.1f, 8f, 19f)
                verticalLineTo(16f); curveTo(8f, 14.9f, 7.1f, 14f, 6f, 14f)
                horizontalLineTo(3f); verticalLineTo(19f)
            }
        }
    }

    val Bluetooth: ImageVector by lazy {
        strokeIcon("Bluetooth") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7f, 7f); lineTo(17f, 17f); lineTo(12f, 22f); verticalLineTo(2f)
                lineTo(17f, 7f); lineTo(7f, 17f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
            }
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }
}
