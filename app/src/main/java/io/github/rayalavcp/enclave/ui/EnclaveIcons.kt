package io.github.rayalavcp.enclave.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Small line icons not in the standard icon set. Tinted by Icon(). */
object EnclaveIcons {
    private fun icon(name: String, block: ImageVector.Builder.() -> Unit) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    private fun ImageVector.Builder.stroke(d: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) =
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round, pathBuilder = d)

    private fun ImageVector.Builder.dot(cx: Float, cy: Float, r: Float) =
        path(fill = SolidColor(Color.Black)) {
            moveTo(cx - r, cy); arcToRelative(r, r, 0f, true, true, 2 * r, 0f); arcToRelative(r, r, 0f, true, true, -2 * r, 0f); close()
        }

    /** Drive mode. */
    val Car: ImageVector by lazy {
        icon("Car") {
            stroke { moveTo(4f, 16.5f); lineTo(4f, 12f); lineTo(6.5f, 6.5f); lineTo(17.5f, 6.5f); lineTo(20f, 12f); lineTo(20f, 16.5f); close() }
            stroke { moveTo(4f, 12f); lineTo(20f, 12f) }
            dot(8f, 16.5f, 1.8f); dot(16f, 16.5f, 1.8f)
        }
    }

    /** Launcher settings (sliders). */
    val Tune: ImageVector by lazy {
        icon("Tune") {
            stroke { moveTo(4f, 7f); lineTo(20f, 7f); moveTo(4f, 12f); lineTo(20f, 12f); moveTo(4f, 17f); lineTo(20f, 17f) }
            dot(9f, 7f, 2.2f); dot(15f, 12f, 2.2f); dot(7f, 17f, 2.2f)
        }
    }

    /** All apps. */
    val Apps: ImageVector by lazy {
        icon("Apps") { for (x in listOf(6f, 12f, 18f)) for (y in listOf(6f, 12f, 18f)) dot(x, y, 1.7f) }
    }
}
