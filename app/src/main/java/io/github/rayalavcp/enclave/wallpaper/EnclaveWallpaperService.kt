package io.github.rayalavcp.enclave.wallpaper

import android.app.WallpaperColors
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import io.github.rayalavcp.enclave.data.Effect
import io.github.rayalavcp.enclave.data.LauncherPrefs
import io.github.rayalavcp.enclave.weather.WeatherCodes
import io.github.rayalavcp.enclave.ui.theme.Themes

/**
 * Live wallpaper: the chosen calm scene, in light or dark following the phone (or Enclave's
 * mode setting), with an optional weather effect. Animates at ~30 fps only while visible.
 */
class EnclaveWallpaperService : WallpaperService() {
    private val engines = mutableSetOf<CalmEngine>()

    override fun onCreateEngine(): Engine = CalmEngine()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        engines.forEach { it.rebuild() } // light/dark may have changed
    }

    inner class CalmEngine : Engine(), SharedPreferences.OnSharedPreferenceChangeListener {
        private val handler = Handler(Looper.getMainLooper())
        private val sp = getSharedPreferences(LauncherPrefs.FILE, MODE_PRIVATE)
        private var width = 0
        private var height = 0
        private var visible = false
        private var background: Bitmap? = null
        private var effects: WeatherEffects? = null
        private var dark = true
        private var lastFrame = 0L
        private val frame = Runnable { drawFrame() }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            engines += this
            sp.registerOnSharedPreferenceChangeListener(this)
        }

        override fun onDestroy() {
            engines -= this
            sp.unregisterOnSharedPreferenceChangeListener(this)
            handler.removeCallbacks(frame)
            super.onDestroy()
        }

        override fun onSharedPreferenceChanged(p: SharedPreferences?, key: String?) {
            if (key == null || key in LauncherPrefs.WALLPAPER_KEYS) rebuild()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
            super.onSurfaceChanged(holder, format, w, h)
            width = w; height = h
            rebuild()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) { lastFrame = SystemClock.uptimeMillis(); drawFrame() } else handler.removeCallbacks(frame)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            handler.removeCallbacks(frame)
            super.onSurfaceDestroyed(holder)
        }

        override fun onComputeColors(): WallpaperColors? =
            background?.let { WallpaperColors.fromBitmap(it) }

        fun rebuild() {
            if (width == 0 || height == 0) return
            val s = LauncherPrefs.read(sp)
            val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            dark = Themes.isDark(s.mode, systemDark)
            background = CalmWallpapers.render(CalmWallpapers.byId(s.scene), dark, width, height)
            // "Match weather" follows the last weather the launcher fetched.
            val effect = if (s.effect == Effect.WEATHER) {
                if (sp.contains(LauncherPrefs.K_WEATHER_CODE))
                    WeatherCodes.effect(sp.getInt(LauncherPrefs.K_WEATHER_CODE, 0), sp.getBoolean(LauncherPrefs.K_WEATHER_DAY, true))
                else Effect.NONE
            } else s.effect
            effects = WeatherEffects(effect, width, height, dark)
            notifyColorsChanged()
            handler.removeCallbacks(frame)
            if (visible) drawFrame()
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            val bg = background ?: return
            val now = SystemClock.uptimeMillis()
            val dt = ((now - lastFrame).coerceIn(0, 100)) / 1000f
            lastFrame = now
            effects?.step(dt)
            var canvas: Canvas? = null
            try {
                canvas = holder.lockHardwareCanvas()
                canvas?.drawBitmap(bg, 0f, 0f, null)
                canvas?.let { c -> effects?.draw(c) }
            } catch (e: IllegalStateException) {
                // Surface went away between frames.
            } finally {
                canvas?.let { runCatching { holder.unlockCanvasAndPost(it) } }
            }
            handler.removeCallbacks(frame)
            if (visible && effects?.animated == true) handler.postDelayed(frame, FRAME_MS)
        }
    }

    companion object { private const val FRAME_MS = 33L }
}
