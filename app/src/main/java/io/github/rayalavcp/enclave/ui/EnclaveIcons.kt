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

    private fun ImageVector.Builder.cloud(dy: Float = 0f, dx: Float = 0f) = stroke {
        moveTo(7f + dx, 18f + dy); lineTo(17f + dx, 18f + dy)
        arcToRelative(4f, 4f, 0f, false, false, 0f, -8f)
        arcToRelative(5.5f, 5.5f, 0f, false, false, -10.4f, 1.6f)
        arcToRelative(3.2f, 3.2f, 0f, false, false, 0.4f, 6.4f)
        close()
    }

    private fun ImageVector.Builder.sunRays(cx: Float, cy: Float, r: Float, ray: Float) = stroke {
        moveTo(cx + r, cy); arcToRelative(r, r, 0f, true, true, -2 * r, 0f); arcToRelative(r, r, 0f, true, true, 2 * r, 0f)
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val c = kotlin.math.cos(a).toFloat(); val sn = kotlin.math.sin(a).toFloat()
            moveTo(cx + c * (r + 2f), cy + sn * (r + 2f)); lineTo(cx + c * (r + 2f + ray), cy + sn * (r + 2f + ray))
        }
    }

    val Sun: ImageVector by lazy { icon("Sun") { sunRays(12f, 12f, 4f, 2.5f) } }

    val Moon: ImageVector by lazy {
        icon("Moon") { stroke {
            moveTo(15.5f, 4.5f)
            arcToRelative(8f, 8f, 0f, true, false, 4f, 11.5f)
            arcToRelative(6.5f, 6.5f, 0f, false, true, -4f, -11.5f)
            close()
        } }
    }

    val Cloud: ImageVector by lazy { icon("Cloud") { cloud() } }

    val PartlyCloudy: ImageVector by lazy {
        icon("PartlyCloudy") { sunRays(8f, 8f, 2.8f, 1.6f); cloud(dy = 2f, dx = 2f) }
    }

    val Rain: ImageVector by lazy {
        icon("Rain") {
            cloud(dy = -3f)
            stroke { moveTo(8f, 18f); lineTo(7f, 21f); moveTo(12f, 18f); lineTo(11f, 21f); moveTo(16f, 18f); lineTo(15f, 21f) }
        }
    }

    val Snow: ImageVector by lazy {
        icon("Snow") { cloud(dy = -3f); dot(8f, 19.5f, 1f); dot(12f, 21f, 1f); dot(16f, 19.5f, 1f) }
    }

    val Fog: ImageVector by lazy {
        icon("Fog") { stroke { moveTo(4f, 9f); lineTo(20f, 9f); moveTo(6f, 13f); lineTo(18f, 13f); moveTo(4f, 17f); lineTo(20f, 17f) } }
    }

    val Storm: ImageVector by lazy {
        icon("Storm") { cloud(dy = -3f); stroke { moveTo(12.5f, 16f); lineTo(10.5f, 19f); lineTo(13f, 19f); lineTo(11f, 22f) } }
    }

    /** Flashlight. */
    val Torch: ImageVector by lazy {
        icon("Torch") { stroke {
            moveTo(8f, 3f); lineTo(16f, 3f); lineTo(16f, 7f); lineTo(14f, 10f); lineTo(14f, 21f); lineTo(10f, 21f); lineTo(10f, 10f); lineTo(8f, 7f); close()
            moveTo(12f, 13f); lineTo(12f, 15f)
        } }
    }
}
