package io.github.rayalavcp.enclave.ui

import android.graphics.drawable.LayerDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import io.github.rayalavcp.enclave.R
import io.github.rayalavcp.enclave.data.Effect
import io.github.rayalavcp.enclave.wallpaper.CalmWallpapers
import io.github.rayalavcp.enclave.wallpaper.WeatherEffects
import org.junit.Rule
import org.junit.Test

/**
 * Play Store graphics: the 512 × 512 icon and the 1024 × 500 feature graphic.
 * Run with the store screenshots; images land in app/src/test/snapshots/images.
 */
class StoreGraphicsScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 512, screenHeight = 512, density = Density.MEDIUM),
        showSystemUi = false,
    )

    private fun icon(px: Int) = LayerDrawable(arrayOf(
        paparazzi.context.getDrawable(R.drawable.ic_launcher_background)!!,
        paparazzi.context.getDrawable(R.drawable.ic_launcher_foreground)!!,
    )).toBitmap(px, px)

    /** Full square: Play rounds the corners itself. The adaptive icon's outer sixth is cropped, as launchers do. */
    @Test fun playIcon() = paparazzi.snapshot {
        Image(icon(768).asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }

    @Test fun featureGraphic() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_5.copy(screenWidth = 1024, screenHeight = 500, density = Density.MEDIUM,
            orientation = com.android.resources.ScreenOrientation.LANDSCAPE))
        paparazzi.snapshot {
            val scene = CalmWallpapers.render(CalmWallpapers.byId("sea"), true, 1024, 500).also {
                WeatherEffects.still(android.graphics.Canvas(it), Effect.NONE, 1024, 500, true)
            }
            Box(Modifier.fillMaxSize()) {
                Image(scene.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Row(Modifier.fillMaxSize().padding(horizontal = 72.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                    Image(icon(240).asImageBitmap(), null, contentScale = ContentScale.Crop,
                        modifier = Modifier.size(160.dp).clip(RoundedCornerShape(40.dp)))
                    Column {
                        Text("Enclave", color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Light)
                        Text("A calm home screen.\nWork apps behind your fingerprint.", color = Color.White.copy(alpha = 0.8f),
                            fontSize = 26.sp, lineHeight = 36.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
}
