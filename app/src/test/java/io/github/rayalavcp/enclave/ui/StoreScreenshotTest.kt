package io.github.rayalavcp.enclave.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File
import java.lang.reflect.Proxy

/**
 * The same screens as [HomeScreenshotTest], at full 1080 × 1920 for the Play Store listing.
 * Paparazzi scales any image over 1000 px down, so each screen is rendered as four
 * 540 × 960 quarters; scripts/store-screenshots.py joins them.
 * Run: ./gradlew -Ppreviews testPlayDebugUnitTest --tests "*StoreScreenshotTest*"
 */
@RunWith(Parameterized::class)
class StoreScreenshotTest(private val quarter: Int) : HomeScreenshotTest() {
    companion object {
        const val W = 1080
        const val H = 1920

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun quarters() = listOf(0, 1, 2, 3)
    }

    override val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(screenWidth = W / 2, screenHeight = H / 2),
        showSystemUi = false,
        snapshotHandler = fullSize(File("build/store-screenshots/quarters")),
    )

    @Composable
    override fun Frame(content: @Composable () -> Unit) {
        val (w, h) = with(LocalDensity.current) { W.toDp() to H.toDp() }
        Box(Modifier.fillMaxSize().clipToBounds()) {
            Box(
                Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                    .offset { IntOffset(-(quarter % 2) * W / 2, -(quarter / 2) * H / 2) }
                    .requiredSize(w, h),
            ) { content() }
        }
    }
}

/** Saves each image as rendered. Proxies, because java.awt is only on the run-time classpath. */
private fun fullSize(dir: File): SnapshotHandler {
    dir.mkdirs()
    val loader = SnapshotHandler::class.java.classLoader
    fun save(image: Any, name: String) {
        val rendered = Class.forName("java.awt.image.RenderedImage")
        Class.forName("javax.imageio.ImageIO").getMethod("write", rendered, String::class.java, File::class.java)
            .invoke(null, image, "png", File(dir, "$name.png"))
    }
    fun basics(proxy: Any, name: String, args: Array<Any?>?): Any? = when (name) {
        "equals" -> proxy === args?.get(0)
        "hashCode" -> System.identityHashCode(proxy)
        "toString" -> "FullSizeSnapshots"
        else -> null
    }
    return Proxy.newProxyInstance(loader, arrayOf(SnapshotHandler::class.java)) { proxy, m, args ->
        if (m.name == "newFrameHandler") {
            val name = (args[0] as Snapshot).testName.methodName
            Proxy.newProxyInstance(loader, arrayOf(SnapshotHandler.FrameHandler::class.java)) { p2, m2, a2 ->
                if (m2.name == "handle") { save(a2[0], name); null } else basics(p2, m2.name, a2)
            }
        } else basics(proxy, m.name, args)
    } as SnapshotHandler
}
