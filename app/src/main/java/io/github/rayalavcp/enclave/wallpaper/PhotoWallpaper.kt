package io.github.rayalavcp.enclave.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/** The user's own photo as the home-screen wallpaper, kept in Enclave's private files. */
object PhotoWallpaper {
    private fun file(context: Context) = File(context.filesDir, "wallpaper.jpg")

    fun exists(context: Context) = file(context).exists()

    /** Copies the picked image, scaled down to about the screen size. */
    suspend fun save(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val (sw, sh) = CalmWallpapers.screenSize(context)
        val src = ImageDecoder.createSource(context.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            val scale = max(sw.toFloat() / info.size.width, sh.toFloat() / info.size.height).coerceAtMost(1f)
            decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        file(context).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    }

    suspend fun load(context: Context): Bitmap? = withContext(Dispatchers.IO) {
        runCatching { file(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } }.getOrNull()
    }
}
