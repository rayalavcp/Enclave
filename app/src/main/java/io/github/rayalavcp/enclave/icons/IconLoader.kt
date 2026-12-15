package io.github.rayalavcp.enclave.icons

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.IconPackId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** What decides an app's icon right now. */
data class IconConfig(
    val pack: String = IconPackId.ORIGINAL,
    val customIcons: Map<String, String> = emptyMap(),
    /** ARGB accent used by the "Tinted" style. */
    val accent: Int = 0xFFA9C1D9.toInt(),
)

/** Loads app icons: custom icon → icon pack → the app's own icon, then the chosen style. */
fun interface IconSource {
    suspend fun icon(app: AppEntry, sizePx: Int): ImageBitmap?
}

class IconLoader(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val pm = context.packageManager
    private val cache = LruCache<String, ImageBitmap>(300)
    private var pack: Pair<String, IconPack?>? = null

    fun source(config: IconConfig) = IconSource { app, size -> load(app, size, config) }

    fun clear() = cache.evictAll()

    suspend fun load(app: AppEntry, sizePx: Int, cfg: IconConfig): ImageBitmap? = withContext(Dispatchers.IO) {
        val custom = cfg.customIcons[app.key]
        val key = "${app.key}|$sizePx|${cfg.pack}|${cfg.accent}|$custom"
        cache.get(key)?.let { return@withContext it }
        val bmp = runCatching { custom?.let { loadCustom(it, sizePx) } ?: loadDrawableBitmap(app, sizePx, cfg) }.getOrNull()
        bmp?.asImageBitmap()?.also { cache.put(key, it) }
    }

    private fun loadCustom(file: String, size: Int): Bitmap? {
        val f = File(CustomIcons.dir(context), file)
        if (!f.exists()) return null
        return BitmapFactory.decodeFile(f.path)?.let { Bitmap.createScaledBitmap(it, size, size, true) }
    }

    private fun loadDrawableBitmap(app: AppEntry, size: Int, cfg: IconConfig): Bitmap? {
        val fromPack = cfg.pack.takeIf { it.isNotEmpty() && !it.startsWith("style:") }
            ?.let { packFor(it)?.drawable(app.component) }
            ?.let { pm.getUserBadgedIcon(it, app.user) }
        val drawable = fromPack ?: run {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component)
            launcherApps.resolveActivity(intent, app.user)?.getBadgedIcon(0)
        } ?: return null
        val raw = drawable.toBitmap(size, size, Bitmap.Config.ARGB_8888)
        return style(raw, cfg)
    }

    @Synchronized
    private fun packFor(pkg: String): IconPack? {
        pack?.let { (p, loaded) -> if (p == pkg) return loaded }
        return IconPack.load(context, pkg).also { pack = pkg to it }
    }

    /** Built-in styles recolour the app's own icon. */
    private fun style(src: Bitmap, cfg: IconConfig): Bitmap {
        val filters = when (cfg.pack) {
            IconPackId.GREYSCALE -> listOf(ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }))
            IconPackId.SOFT -> listOf(ColorMatrixColorFilter(ColorMatrix().apply {
                setSaturation(0.45f)
                postConcat(ColorMatrix(floatArrayOf(
                    0.9f, 0f, 0f, 0f, 20f,
                    0f, 0.9f, 0f, 0f, 20f,
                    0f, 0f, 0.9f, 0f, 20f,
                    0f, 0f, 0f, 1f, 0f,
                )))
            }))
            IconPackId.TINTED -> listOf(
                ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }),
                PorterDuffColorFilter(cfg.accent, PorterDuff.Mode.MULTIPLY),
            )
            else -> return src
        }
        var out = src
        for (f in filters) {
            val next = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            // A MULTIPLY colour filter keeps each pixel's own alpha, so transparency survives.
            Canvas(next).drawBitmap(out, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = f })
            out = next
        }
        return out
    }
}
