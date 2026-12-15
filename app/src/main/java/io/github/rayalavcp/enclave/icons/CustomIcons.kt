package io.github.rayalavcp.enclave.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import io.github.rayalavcp.enclave.data.LauncherPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.min

/**
 * Per-app custom icons picked from the photo picker (no storage permission needed).
 * The picture is cropped to a square, scaled to 256 px and kept in the app's private files.
 * Create in Activity.onCreate (registers an activity-result callback).
 */
class CustomIcons(private val activity: FragmentActivity, private val prefs: LauncherPrefs, private val onChanged: () -> Unit) {
    private var pendingKey: String? = null

    private val picker = activity.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val key = pendingKey ?: return@registerForActivityResult
        pendingKey = null
        if (uri != null) activity.lifecycleScope.launch { save(key, uri) }
    }

    fun pick(appKey: String) {
        pendingKey = appKey
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun reset(appKey: String) {
        prefs.settings.value.customIcons[appKey]?.let { File(dir(activity), it).delete() }
        prefs.setCustomIcon(appKey, null)
        onChanged()
    }

    private suspend fun save(key: String, uri: Uri) {
        val name = withContext(Dispatchers.IO) {
            runCatching {
                val src = ImageDecoder.decodeBitmap(ImageDecoder.createSource(activity.contentResolver, uri)) { d, info, _ ->
                    val scale = SIZE.toFloat() / min(info.size.width, info.size.height)
                    if (scale < 1f) d.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                val side = min(src.width, src.height)
                val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
                val out = Bitmap.createScaledBitmap(square, SIZE, SIZE, true)
                val file = "${UUID.randomUUID()}.png"
                File(dir(activity), file).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
                file
            }.getOrNull()
        } ?: return
        prefs.settings.value.customIcons[key]?.let { File(dir(activity), it).delete() }
        prefs.setCustomIcon(key, name)
        onChanged()
    }

    companion object {
        private const val SIZE = 256
        fun dir(context: Context) = File(context.filesDir, "icons").apply { mkdirs() }
    }
}
