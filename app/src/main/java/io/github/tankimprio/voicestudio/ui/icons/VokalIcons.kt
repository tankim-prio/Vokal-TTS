package io.github.tankimprio.voicestudio.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The app's own line icons (24 × 24 grid, 2 px stroke).
 * Drawn in code so the app needs no icon library — keeps the APK small.
 * Icons are tinted by the `Icon` composable, so the stroke colour here is irrelevant.
 */
object VokalIcons {
    val Home by lazy { icon("home") { moveTo(3f, 10.5f); lineTo(12f, 3f); lineTo(21f, 10.5f); moveTo(5f, 9f); verticalLineTo(20f); horizontalLineTo(19f); verticalLineTo(9f); moveTo(10f, 20f); verticalLineTo(14f); horizontalLineTo(14f); verticalLineTo(20f) } }
    val Waveform by lazy { icon("waveform") { line(4f, 10f, 4f, 14f); line(8f, 7f, 8f, 17f); line(12f, 4f, 12f, 20f); line(16f, 7f, 16f, 17f); line(20f, 10f, 20f, 14f) } }
    val Mic by lazy {
        icon("mic") {
            moveTo(9f, 6f); arcToRelative(3f, 3f, 0f, false, true, 6f, 0f); verticalLineTo(11f)
            arcToRelative(3f, 3f, 0f, false, true, -6f, 0f); close()
            moveTo(5.5f, 11f); arcToRelative(6.5f, 6.5f, 0f, false, false, 13f, 0f)
            line(12f, 17.5f, 12f, 21f)
        }
    }
    val Folder by lazy { icon("folder") { moveTo(3f, 6f); horizontalLineTo(9f); lineTo(11f, 8f); horizontalLineTo(21f); verticalLineTo(19f); horizontalLineTo(3f); close() } }
    val Settings by lazy {
        icon("settings") {
            circle(12f, 12f, 3f); circle(12f, 12f, 7f)
            line(12f, 2.5f, 12f, 5f); line(12f, 19f, 12f, 21.5f); line(2.5f, 12f, 5f, 12f); line(19f, 12f, 21.5f, 12f)
            line(5.3f, 5.3f, 7.05f, 7.05f); line(16.95f, 16.95f, 18.7f, 18.7f); line(5.3f, 18.7f, 7.05f, 16.95f); line(16.95f, 7.05f, 18.7f, 5.3f)
        }
    }
    val Moon by lazy { icon("moon") { moveTo(20f, 14.5f); arcTo(8.5f, 8.5f, 0f, true, true, 9.5f, 4f); arcTo(6.5f, 6.5f, 0f, false, false, 20f, 14.5f); close() } }
    val Sun by lazy {
        icon("sun") {
            circle(12f, 12f, 4f)
            line(12f, 2f, 12f, 4f); line(12f, 20f, 12f, 22f); line(2f, 12f, 4f, 12f); line(20f, 12f, 22f, 12f)
            line(4.9f, 4.9f, 6.3f, 6.3f); line(17.7f, 17.7f, 19.1f, 19.1f); line(4.9f, 19.1f, 6.3f, 17.7f); line(17.7f, 6.3f, 19.1f, 4.9f)
        }
    }
    val Menu by lazy { icon("menu") { line(4f, 6f, 20f, 6f); line(4f, 12f, 20f, 12f); line(4f, 18f, 20f, 18f) } }
    val Back by lazy { icon("back") { line(19f, 12f, 5f, 12f); moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f) } }
    val ArrowRight by lazy { icon("arrow_right") { line(5f, 12f, 19f, 12f); moveTo(13f, 6f); lineTo(19f, 12f); lineTo(13f, 18f) } }
    val ChevronRight by lazy { icon("chevron_right") { moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f) } }
    val ChevronDown by lazy { icon("chevron_down") { moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f) } }
    val Check by lazy { icon("check") { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) } }
    val Warning by lazy { icon("warning") { moveTo(12f, 3.5f); lineTo(21.5f, 20f); horizontalLineTo(2.5f); close(); line(12f, 10f, 12f, 14f); line(12f, 17f, 12f, 17.01f) } }
    val Info by lazy { icon("info") { circle(12f, 12f, 9f); line(12f, 11f, 12f, 16f); line(12f, 8f, 12f, 8.01f) } }
    val Sparkle by lazy { icon("sparkle") { moveTo(12f, 3f); lineTo(13.8f, 10.2f); lineTo(21f, 12f); lineTo(13.8f, 13.8f); lineTo(12f, 21f); lineTo(10.2f, 13.8f); lineTo(3f, 12f); lineTo(10.2f, 10.2f); close() } }
    val Clock by lazy { icon("clock") { circle(12f, 12f, 9f); moveTo(12f, 7f); verticalLineTo(12f); lineTo(15.5f, 14f) } }
    val Chip by lazy {
        icon("chip") {
            moveTo(7f, 7f); horizontalLineTo(17f); verticalLineTo(17f); horizontalLineTo(7f); close()
            moveTo(10f, 10f); horizontalLineTo(14f); verticalLineTo(14f); horizontalLineTo(10f); close()
            line(9.5f, 3f, 9.5f, 7f); line(14.5f, 3f, 14.5f, 7f); line(9.5f, 17f, 9.5f, 21f); line(14.5f, 17f, 14.5f, 21f)
            line(3f, 9.5f, 7f, 9.5f); line(3f, 14.5f, 7f, 14.5f); line(17f, 9.5f, 21f, 9.5f); line(17f, 14.5f, 21f, 14.5f)
        }
    }
    val Storage by lazy {
        icon("storage") {
            moveTo(4f, 6f); arcToRelative(8f, 3f, 0f, true, false, 16f, 0f); arcToRelative(8f, 3f, 0f, true, false, -16f, 0f)
            moveTo(4f, 6f); verticalLineTo(18f); arcToRelative(8f, 3f, 0f, false, false, 16f, 0f); verticalLineTo(6f)
            moveTo(4f, 12f); arcToRelative(8f, 3f, 0f, false, false, 16f, 0f)
        }
    }
    val Shield by lazy {
        icon("shield") {
            moveTo(12f, 3f); lineTo(20f, 6f); verticalLineTo(11f)
            curveTo(20f, 16f, 16.5f, 19.5f, 12f, 21f); curveTo(7.5f, 19.5f, 4f, 16f, 4f, 11f); verticalLineTo(6f); close()
            moveTo(9f, 12f); lineTo(11f, 14f); lineTo(15f, 10f)
        }
    }
    val Edit by lazy { icon("edit") { moveTo(4f, 20f); lineTo(8.5f, 19f); lineTo(19f, 8.5f); lineTo(15.5f, 5f); lineTo(5f, 15.5f); close(); line(13.5f, 7f, 17f, 10.5f) } }
    val Trash by lazy { icon("trash") { line(4f, 7f, 20f, 7f); moveTo(9f, 7f); verticalLineTo(4f); horizontalLineTo(15f); verticalLineTo(7f); moveTo(6f, 7f); lineTo(7f, 20f); horizontalLineTo(17f); lineTo(18f, 7f); line(10f, 11f, 10f, 16f); line(14f, 11f, 14f, 16f) } }
    val Flag by lazy { icon("flag") { line(5f, 21f, 5f, 4f); moveTo(5f, 4f); horizontalLineTo(17f); lineTo(15f, 8f); lineTo(17f, 12f); horizontalLineTo(5f) } }
    val Help by lazy {
        icon("help") {
            circle(12f, 12f, 9f)
            moveTo(9.5f, 9.5f); arcToRelative(2.5f, 2.5f, 0f, true, true, 3.5f, 2.3f); curveToRelative(-0.6f, 0.3f, -1f, 0.8f, -1f, 1.5f); verticalLineTo(14f)
            line(12f, 17f, 12f, 17.01f)
        }
    }
    val Download by lazy { icon("download") { line(12f, 4f, 12f, 15f); moveTo(7f, 10f); lineTo(12f, 15f); lineTo(17f, 10f); line(4f, 20f, 20f, 20f) } }
    val File by lazy { icon("file") { moveTo(6f, 3f); horizontalLineTo(14f); lineTo(19f, 8f); verticalLineTo(21f); horizontalLineTo(6f); close(); moveTo(14f, 3f); verticalLineTo(8f); horizontalLineTo(19f) } }
    val Plus by lazy { icon("plus") { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) } }
    val Play by lazy { icon("play") { moveTo(8f, 5f); lineTo(19f, 12f); lineTo(8f, 19f); close() } }
    val Book by lazy {
        icon("book") {
            moveTo(4f, 5f); horizontalLineTo(9f); arcToRelative(3f, 3f, 0f, false, true, 3f, 3f); verticalLineTo(20f); arcToRelative(2f, 2f, 0f, false, false, -2f, -2f); horizontalLineTo(4f); close()
            moveTo(20f, 5f); horizontalLineTo(15f); arcToRelative(3f, 3f, 0f, false, false, -3f, 3f); verticalLineTo(20f); arcToRelative(2f, 2f, 0f, false, true, 2f, -2f); horizontalLineTo(20f); close()
        }
    }
    val Sliders by lazy {
        icon("sliders") {
            line(4f, 6f, 20f, 6f); line(4f, 12f, 20f, 12f); line(4f, 18f, 20f, 18f)
            line(9f, 4f, 9f, 8f); line(15f, 10f, 15f, 14f); line(7f, 16f, 7f, 20f)
        }
    }
    val Stop by lazy { icon("stop") { moveTo(7f, 7f); horizontalLineTo(17f); verticalLineTo(17f); horizontalLineTo(7f); close() } }
    val Retake by lazy { icon("retake") { moveTo(4f, 12f); arcTo(8f, 8f, 0f, true, false, 6.5f, 6.2f); moveTo(4f, 4.5f); verticalLineTo(9f); horizontalLineTo(8.5f) } }
    val Close by lazy { icon("close") { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) } }
    val Share by lazy {
        icon("share") {
            circle(18f, 5f, 2.5f); circle(6f, 12f, 2.5f); circle(18f, 19f, 2.5f)
            line(8.2f, 10.8f, 15.8f, 6.2f); line(8.2f, 13.2f, 15.8f, 17.8f)
        }
    }

    private fun icon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = "vokal.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    private fun PathBuilder.line(x1: Float, y1: Float, x2: Float, y2: Float) {
        moveTo(x1, y1); lineTo(x2, y2)
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcToRelative(r, r, 0f, true, true, 2 * r, 0f)
        arcToRelative(r, r, 0f, true, true, -2 * r, 0f)
        close()
    }
}
