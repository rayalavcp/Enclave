package io.github.rayalavcp.enclave.wallpaper

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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

/** Colours for one mode of a scene. */
data class SceneColors(
    val skyTop: Int,
    val skyBottom: Int,
    /** Layer colours, back to front. */
    val layers: List<Int>,
    val orb: Int? = null,
)

/**
 * A calm scene drawn by the app: a soft sky, an optional sun or moon, and layered
 * hills, waves or dunes. Each scene has a light-mode and a dark-mode version.
 */
data class CalmScene(
    val id: String,
    val name: String,
    val shape: Shape,
    val dark: SceneColors,
    val light: SceneColors,
    /** Theme family that reads well on this scene. */
    val themeId: String,
) {
    enum class Shape { HILLS, WAVES, DUNES, MIST }
}

object CalmWallpapers {
    private fun c(hex: Long) = hex.toInt()

    val all = listOf(
        CalmScene("sea", "Sea", CalmScene.Shape.WAVES,
            dark = SceneColors(c(0xFF0F2027), c(0xFF22414C),
                listOf(c(0xFF1F3A47), c(0xFF19313D), c(0xFF142833), c(0xFF0F1F29)), orb = c(0x33E8F1F5)),
            light = SceneColors(c(0xFFCFE3EA), c(0xFFEEF4F2),
                listOf(c(0xFFB5D2D9), c(0xFFA2C4CD), c(0xFF8FB6C1), c(0xFF7DA8B5)), orb = c(0xCCFFFFFF)),
            themeId = "slate"),
        CalmScene("forest", "Forest", CalmScene.Shape.HILLS,
            dark = SceneColors(c(0xFF1B2B22), c(0xFF33503F),
                listOf(c(0xFF2A4434), c(0xFF22392B), c(0xFF1A2E22), c(0xFF13241A))),
            light = SceneColors(c(0xFFE6EFE3), c(0xFFF3F6EF),
                listOf(c(0xFFCADCC5), c(0xFFB6CEAF), c(0xFFA2C09A), c(0xFF8FB286)), orb = c(0xB3FFFFFF)),
            themeId = "sage"),
        CalmScene("dusk", "Dusk & dawn", CalmScene.Shape.HILLS,
            dark = SceneColors(c(0xFF2B2440), c(0xFF5E4C70),
                listOf(c(0xFF45395C), c(0xFF372D4C), c(0xFF2C243D), c(0xFF211B2F)), orb = c(0x55E9B9A8)),
            light = SceneColors(c(0xFFF6DCCF), c(0xFFE7DCF1),
                listOf(c(0xFFDCCBE8), c(0xFFCDB9DE), c(0xFFBEA7D3), c(0xFFAF96C8)), orb = c(0xE6FFF3E6)),
            themeId = "lavender"),
        CalmScene("mist", "Mist", CalmScene.Shape.MIST,
            dark = SceneColors(c(0xFF2E3440), c(0xFF4C566A),
                listOf(c(0x14FFFFFF), c(0x0FFFFFFF), c(0x14000000), c(0x1F000000))),
            light = SceneColors(c(0xFFEEF1F4), c(0xFFDDE3EA),
                listOf(c(0x66FFFFFF), c(0x4DFFFFFF), c(0x0F000000), c(0x14000000))),
            themeId = "slate"),
        CalmScene("dunes", "Dunes", CalmScene.Shape.DUNES,
            dark = SceneColors(c(0xFF2A1E1A), c(0xFF5A3A2E),
                listOf(c(0xFF4A3127), c(0xFF3C2820), c(0xFF2F1F19), c(0xFF231713)), orb = c(0x44F2B58A)),
            light = SceneColors(c(0xFFF4ECE1), c(0xFFEADCC8),
                listOf(c(0xFFE4D3BB), c(0xFFDDC9AE), c(0xFFD5BFA1), c(0xFFCDB594))),
            themeId = "ember"),
    )

    fun byId(id: String): CalmScene = all.firstOrNull { it.id == id } ?: all.first()

    fun render(scene: CalmScene, dark: Boolean, width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(bmp), scene, dark, width, height)
        return bmp
    }

    fun draw(canvas: Canvas, scene: CalmScene, dark: Boolean, width: Int, height: Int) {
        val col = if (dark) scene.dark else scene.light
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), col.skyTop, col.skyBottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        col.orb?.let {
            paint.color = it
            // Top-right, clear of the clock and the app list.
            canvas.drawCircle(width * 0.80f, height * 0.17f, width * 0.07f, paint)
        }

        val (amp, waves) = when (scene.shape) {
            CalmScene.Shape.HILLS -> 0.045f to 1.1f
            CalmScene.Shape.WAVES -> 0.012f to 2.5f
            CalmScene.Shape.DUNES -> 0.035f to 0.7f
            CalmScene.Shape.MIST -> 0.03f to 1.4f
        }
        val step = (width / 120).coerceAtLeast(2)
        col.layers.forEachIndexed { i, color ->
            val baseY = height * (0.58f + 0.11f * i)
            val a = height * amp * (1f + 0.25f * i)
            val k = waves + if (scene.shape == CalmScene.Shape.WAVES) i * 0.8f else 0f
            val phase = i * 1.9f
            val path = Path().apply {
                moveTo(0f, height.toFloat())
                var x = 0
                while (x <= width + step) {
                    val t = 2 * PI * k * x / width + phase
                    val wave = if (scene.shape == CalmScene.Shape.DUNES) 1 - 2 * abs(sin(t / 2)) else sin(t)
                    lineTo(x.toFloat(), baseY + (a * wave).toFloat())
                    x += step
                }
                lineTo(width.toFloat(), height.toFloat())
                close()
            }
            paint.color = color
            canvas.drawPath(path, paint)
        }
    }

    /** Draws [scene] at screen size and sets it as a still wallpaper. */
    suspend fun applyStill(context: Context, scene: CalmScene, dark: Boolean, lockScreenToo: Boolean) =
        withContext(Dispatchers.Default) {
            val (w, h) = screenSize(context)
            val bmp = render(scene, dark, w, h)
            val which = WallpaperManager.FLAG_SYSTEM or if (lockScreenToo) WallpaperManager.FLAG_LOCK else 0
            withContext(Dispatchers.IO) { WallpaperManager.getInstance(context).setBitmap(bmp, null, true, which) }
        }

    /** True if Enclave's live wallpaper is the current wallpaper. */
    fun liveIsActive(context: Context): Boolean =
        WallpaperManager.getInstance(context).wallpaperInfo?.packageName == context.packageName

    /** Opens Android's preview of the live wallpaper; the user confirms with "Set wallpaper". */
    fun liveSetIntent(context: Context): Intent =
        Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(context, EnclaveWallpaperService::class.java))

    fun screenSize(context: Context): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = context.resources.displayMetrics
            m.widthPixels to m.heightPixels
        }
}
