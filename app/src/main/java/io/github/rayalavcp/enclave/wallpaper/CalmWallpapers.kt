package io.github.rayalavcp.enclave.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Build
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Calm wallpapers drawn by the app: a soft sky gradient, an optional sun or moon,
 * and a few layered hills, waves or dunes. Nothing is downloaded.
 */
data class CalmWallpaper(
    val id: String,
    val name: String,
    val skyTop: Int,
    val skyBottom: Int,
    /** Layer colours, back to front. */
    val layers: List<Int>,
    val shape: Shape,
    val orb: Int? = null,
    /** Launcher theme that reads well on this wallpaper. */
    val themeId: String,
) {
    enum class Shape { HILLS, WAVES, DUNES, MIST }
}

object CalmWallpapers {
    private fun c(hex: Long) = hex.toInt()

    val all = listOf(
        CalmWallpaper(
            "night_sea", "Night sea", c(0xFF0F2027), c(0xFF22414C),
            listOf(c(0xFF1F3A47), c(0xFF19313D), c(0xFF142833), c(0xFF0F1F29)),
            CalmWallpaper.Shape.WAVES, orb = c(0x33E8F1F5), themeId = "moon",
        ),
        CalmWallpaper(
            "forest", "Forest", c(0xFF1B2B22), c(0xFF33503F),
            listOf(c(0xFF2A4434), c(0xFF22392B), c(0xFF1A2E22), c(0xFF13241A)),
            CalmWallpaper.Shape.HILLS, themeId = "sage",
        ),
        CalmWallpaper(
            "dusk", "Dusk", c(0xFF2B2440), c(0xFF5E4C70),
            listOf(c(0xFF45395C), c(0xFF372D4C), c(0xFF2C243D), c(0xFF211B2F)),
            CalmWallpaper.Shape.HILLS, orb = c(0x55E9B9A8), themeId = "lavender",
        ),
        CalmWallpaper(
            "mist", "Mist", c(0xFF2E3440), c(0xFF4C566A),
            listOf(c(0x14FFFFFF), c(0x0FFFFFFF), c(0x14000000), c(0x1F000000)),
            CalmWallpaper.Shape.MIST, themeId = "moon",
        ),
        CalmWallpaper(
            "ember", "Ember", c(0xFF2A1E1A), c(0xFF5A3A2E),
            listOf(c(0xFF4A3127), c(0xFF3C2820), c(0xFF2F1F19), c(0xFF231713)),
            CalmWallpaper.Shape.DUNES, orb = c(0x44F2B58A), themeId = "ember",
        ),
        CalmWallpaper(
            "sand", "Sand", c(0xFFF4ECE1), c(0xFFEADCC8),
            listOf(c(0xFFE4D3BB), c(0xFFDDC9AE), c(0xFFD5BFA1), c(0xFFCDB594)),
            CalmWallpaper.Shape.DUNES, themeId = "paper",
        ),
        CalmWallpaper(
            "morning", "Morning", c(0xFFF0F4F4), c(0xFFDFE8E8),
            listOf(c(0xFFD3E0DE), c(0xFFC6D7D4), c(0xFFB9CDC9), c(0xFFACC3BF)),
            CalmWallpaper.Shape.HILLS, orb = c(0xCCFFFFFF), themeId = "paper",
        ),
    )

    fun byId(id: String): CalmWallpaper? = all.firstOrNull { it.id == id }

    fun render(w: CalmWallpaper, width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), w.skyTop, w.skyBottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        w.orb?.let {
            paint.color = it
            // Top-right, clear of the clock and the app list.
            canvas.drawCircle(width * 0.80f, height * 0.17f, width * 0.07f, paint)
        }

        val (amp, waves) = when (w.shape) {
            CalmWallpaper.Shape.HILLS -> 0.045f to 1.1f
            CalmWallpaper.Shape.WAVES -> 0.012f to 2.5f
            CalmWallpaper.Shape.DUNES -> 0.035f to 0.7f
            CalmWallpaper.Shape.MIST -> 0.03f to 1.4f
        }
        val step = (width / 120).coerceAtLeast(2)
        w.layers.forEachIndexed { i, color ->
            val baseY = height * (0.58f + 0.11f * i)
            val a = height * amp * (1f + 0.25f * i)
            val k = waves + if (w.shape == CalmWallpaper.Shape.WAVES) i * 0.8f else 0f
            val phase = i * 1.9f
            val path = Path().apply {
                moveTo(0f, height.toFloat())
                var x = 0
                while (x <= width + step) {
                    val t = 2 * PI * k * x / width + phase
                    val wave = if (w.shape == CalmWallpaper.Shape.DUNES) 1 - 2 * abs(sin(t / 2)) else sin(t)
                    lineTo(x.toFloat(), baseY + (a * wave).toFloat())
                    x += step
                }
                lineTo(width.toFloat(), height.toFloat())
                close()
            }
            paint.color = color
            canvas.drawPath(path, paint)
        }
        return bmp
    }

    /** Draws [w] at screen size and sets it as the wallpaper. */
    suspend fun apply(context: Context, w: CalmWallpaper, lockScreenToo: Boolean) = withContext(Dispatchers.Default) {
        val (width, height) = screenSize(context)
        val bmp = render(w, width, height)
        val which = WallpaperManager.FLAG_SYSTEM or if (lockScreenToo) WallpaperManager.FLAG_LOCK else 0
        withContext(Dispatchers.IO) {
            WallpaperManager.getInstance(context).setBitmap(bmp, null, true, which)
        }
    }

    private fun screenSize(context: Context): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = context.resources.displayMetrics
            m.widthPixels to m.heightPixels
        }
}
