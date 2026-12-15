package io.github.rayalavcp.enclave.ui

import android.content.ComponentName
import android.os.Process
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.BuiltInWidget
import io.github.rayalavcp.enclave.data.Profile
import io.github.rayalavcp.enclave.data.ProfileKind
import io.github.rayalavcp.enclave.data.Settings
import io.github.rayalavcp.enclave.ui.theme.EnclaveTheme
import io.github.rayalavcp.enclave.ui.theme.Palettes
import io.github.rayalavcp.enclave.wallpaper.CalmWallpapers
import io.github.rayalavcp.enclave.widgets.WidgetLine
import org.junit.Rule
import org.junit.Test

/**
 * Renders the real screens with sample apps (no phone needed).
 * Run: ./gradlew recordPaparazziDebug  → images in app/src/test/snapshots/images
 * Backgrounds are Enclave's own calm wallpapers; widget lines use sample text.
 */
class HomeScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, showSystemUi = false)

    private val user = Process.myUserHandle()

    private fun app(label: String, kind: ProfileKind) =
        AppEntry(label, ComponentName("sample.${label.lowercase()}", "Main"), user, kind,
            userSerial = if (kind == ProfileKind.WORK) 10 else 0)

    private val personal = listOf("Calculator", "Camera", "Chrome", "Clock", "Contacts", "Gallery",
        "Gmail", "Maps", "Messages", "Phone", "Play Store", "Settings", "Spotify", "YouTube")
        .map { app(it, ProfileKind.PERSONAL) }
    private val work = listOf("Calendar", "Chrome", "Drive", "Gmail", "Outlook", "Slack", "Teams")
        .map { app(it, ProfileKind.WORK) }

    private fun state(workPaused: Boolean = false) = LauncherState(
        apps = personal + if (workPaused) emptyList() else work,
        profiles = listOf(
            Profile(user, ProfileKind.PERSONAL, paused = false),
            Profile(user, ProfileKind.WORK, paused = workPaused),
        ),
        secureFolderAvailable = true,
        quickBar = listOf("Phone", "Messages", "Camera", "Chrome").map { n ->
            QuickApp(personal.first { it.label == n }, icon = null)
        },
    )

    @Composable
    private fun Frame(wallpaperId: String, themeId: String, tab: Tab, workPaused: Boolean = false) {
        EnclaveTheme(Palettes.byId(themeId)) {
            Box(Modifier.fillMaxSize()) {
                Wallpaper(wallpaperId)
                HomeContent(
                    state = state(workPaused), tab = tab, workUnlocked = tab == Tab.WORK, query = "",
                    onQueryChange = {}, onSelectTab = {}, onSetWorkPaused = { _, _ -> },
                    onOpenSecureFolder = {}, onLaunch = {}, onAppInfo = {},
                    onToggleQuickBar = {}, onOpenSettings = {},
                    widgetArea = {
                        WidgetLine("Battery 82%")
                        WidgetLine("Alarm Tue 7:00 AM")
                        WidgetLine("Breathe. One thing at a time.")
                    },
                )
            }
        }
    }

    @Composable
    private fun Wallpaper(id: String) {
        val w = CalmWallpapers.byId(id)!!
        Image(CalmWallpapers.render(w, 540, 1170).asImageBitmap(), null,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }

    @Test fun home_nightSea_moon() = paparazzi.snapshot { Frame("night_sea", "moon", Tab.PERSONAL) }
    @Test fun home_forest_sage() = paparazzi.snapshot { Frame("forest", "sage", Tab.PERSONAL) }
    @Test fun home_sand_paper() = paparazzi.snapshot { Frame("sand", "paper", Tab.PERSONAL) }
    @Test fun work_dusk_lavender() = paparazzi.snapshot { Frame("dusk", "lavender", Tab.WORK) }
    @Test fun work_paused_mist() = paparazzi.snapshot { Frame("mist", "moon", Tab.WORK, workPaused = true) }

    @Test fun settings() = paparazzi.snapshot {
        EnclaveTheme(Palettes.byId("moon")) {
            Box(Modifier.fillMaxSize()) {
                Wallpaper("night_sea")
                SettingsScreen(
                    settings = Settings("moon", emptyList(), setOf(BuiltInWidget.BATTERY, BuiltInWidget.ALARM), emptyList(), ""),
                    hostedWidgets = listOf(HostedWidget(1, "Weather")),
                    onTheme = {}, onWallpaper = { _, _ -> }, onBuiltInWidget = { _, _ -> }, onNote = {},
                    onAddAppWidget = {}, onRemoveAppWidget = {}, onClose = {},
                )
            }
        }
    }
}
