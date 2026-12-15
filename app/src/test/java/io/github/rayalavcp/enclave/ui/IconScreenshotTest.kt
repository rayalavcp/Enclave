package io.github.rayalavcp.enclave.ui

import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.widget.ImageView
import android.widget.LinearLayout
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import io.github.rayalavcp.enclave.R
import org.junit.Rule
import org.junit.Test

/** Renders the real adaptive app icon from resources. */
class IconScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = 400, screenHeight = 900),
        showSystemUi = false,
    )

    @Test fun appIconLight() = render(night = false)
    @Test fun appIconDark() = render(night = true)

    private fun render(night: Boolean) {
        paparazzi.unsafeUpdateConfig(
            DeviceConfig.PIXEL_5.copy(screenWidth = 400, screenHeight = 900,
                nightMode = if (night) com.android.resources.NightMode.NIGHT else com.android.resources.NightMode.NOTNIGHT)
        )
        val ctx = paparazzi.context
        val px = (96 * ctx.resources.displayMetrics.density).toInt()
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFCFCFCF.toInt())
            // The adaptive icon's two layers, stacked (layoutlib can't load <adaptive-icon> itself).
            val full = LayerDrawable(arrayOf(
                ctx.getDrawable(R.drawable.ic_launcher_background)!!,
                ctx.getDrawable(R.drawable.ic_launcher_foreground)!!,
            ))
            val mono = LayerDrawable(arrayOf(
                ColorDrawable(0xFFE9EEF2.toInt()),
                ctx.getDrawable(R.drawable.ic_launcher_monochrome)!!.mutate().apply { setTint(0xFF2A3440.toInt()) },
            ))
            listOf(full, mono).forEach { d ->
                addView(ImageView(ctx).apply { setImageDrawable(d) }, LinearLayout.LayoutParams(px, px).apply { setMargins(24, 24, 24, 24) })
            }
        }
        paparazzi.snapshot(row)
    }
}
