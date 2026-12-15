package io.github.rayalavcp.enclave.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.rayalavcp.enclave.data.Effect
import io.github.rayalavcp.enclave.data.Settings
import io.github.rayalavcp.enclave.data.WallpaperSource
import io.github.rayalavcp.enclave.wallpaper.CalmWallpapers
import io.github.rayalavcp.enclave.wallpaper.PhotoWallpaper
import io.github.rayalavcp.enclave.wallpaper.WeatherEffects
import io.github.rayalavcp.enclave.weather.WeatherCodes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The home-screen wallpaper, drawn by Enclave itself, so it works without
 * changing the phone's wallpaper. "Phone's wallpaper" shows the system one through.
 */
@Composable
fun WallpaperLayer(settings: Settings, dark: Boolean, animate: Boolean = true) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize()) {
        when (settings.wallpaperSource) {
            WallpaperSource.PHONE -> Unit // the window shows the phone's wallpaper
            WallpaperSource.PHOTO -> {
                var photo by remember { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(settings.photoVersion) { photo = PhotoWallpaper.load(context) }
                val bmp = photo
                if (bmp != null) Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Scene(settings, dark, animate)
            }
            WallpaperSource.ENCLAVE -> Scene(settings, dark, animate)
        }
        if (settings.wallpaperDim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = settings.wallpaperDim)))
    }
}

/** A calm scene plus its moving weather effect. */
@Composable
private fun Scene(settings: Settings, dark: Boolean, animate: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = with(LocalDensity.current) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val h = with(LocalDensity.current) { maxHeight.roundToPx() }.coerceAtLeast(1)
        val scene = CalmWallpapers.byId(settings.scene)
        var background by remember { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(scene.id, dark, w, h) {
            background = withContext(Dispatchers.Default) { CalmWallpapers.render(scene, dark, w, h) }
        }
        val effect = if (settings.effect == Effect.WEATHER) settings.weather?.let { WeatherCodes.effect(it.code, it.isDay) } ?: Effect.NONE
                     else settings.effect
        val fx = remember(effect, w, h, dark) { WeatherEffects(effect, w, h, dark) }

        // Move the effect ~30 times a second, only while the launcher is on screen.
        val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
        val running = animate && settings.animateWallpaper && fx.animated && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
        var tick by remember { mutableIntStateOf(0) }
        LaunchedEffect(fx, running) {
            if (!running) return@LaunchedEffect
            var last = 0L
            while (true) {
                withFrameMillis { now ->
                    if (last == 0L) last = now
                    if (now - last >= 33) {
                        fx.step(((now - last).coerceAtMost(100)) / 1000f)
                        last = now
                        tick++
                    }
                }
            }
        }

        background?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            ?: Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF121820) else Color(0xFFE6ECF1)))
        if (fx.animated || effect != Effect.NONE) {
            Canvas(Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION") tick // redraw on each step
                drawIntoCanvas { fx.draw(it.nativeCanvas) }
            }
        }
    }
}
