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
import io.github.rayalavcp.enclave.data.*
import io.github.rayalavcp.enclave.drive.DriveScreen
import io.github.rayalavcp.enclave.ui.theme.EnclaveTheme
import io.github.rayalavcp.enclave.ui.theme.Themes
import io.github.rayalavcp.enclave.wallpaper.CalmScene
import io.github.rayalavcp.enclave.wallpaper.CalmWallpapers
import io.github.rayalavcp.enclave.wallpaper.WeatherEffects
import io.github.rayalavcp.enclave.widgets.WeatherLine
import io.github.rayalavcp.enclave.widgets.WidgetLine
import org.junit.Rule
import org.junit.Test

/**
 * Renders the real screens with sample apps (no phone needed).
 * Run: ./gradlew recordPaparazziDebug  → images in app/src/test/snapshots/images
 * Sample apps have no icons, so their first letter is shown instead.
 */
class HomeScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, showSystemUi = false)

    private val user = Process.myUserHandle()

    private fun app(label: String, kind: ProfileKind = ProfileKind.PERSONAL) =
        AppEntry(label, ComponentName("sample.${label.lowercase().replace(" ", "")}", "Main"), user, kind,
            userSerial = if (kind == ProfileKind.WORK) 10 else 0)

    private val personal = listOf("Calculator", "Camera", "Chrome", "Clock", "Contacts", "Gallery", "Gmail", "Maps",
        "Messages", "Phone", "Play Store", "Secure Folder", "Settings", "Spotify", "YouTube").map { app(it) }
    private val work = listOf("Calendar", "Chrome", "Drive", "Gmail", "Outlook", "Slack", "Teams").map { app(it, ProfileKind.WORK) }
    private fun keys(vararg names: String) = names.map { n -> personal.first { it.label == n }.key }

    private val state = LauncherState(
        apps = personal + work,
        profiles = listOf(Profile(user, ProfileKind.PERSONAL, false), Profile(user, ProfileKind.WORK, false)),
    )

    private fun settings(theme: String, mode: Mode, scene: String, effect: Effect = Effect.NONE, icons: IconPosition = IconPosition.LEFT) = Settings(
        mode = mode, themeId = theme, scene = scene, effect = effect, iconPosition = icons,
        homeApps = keys("Messages", "Maps", "Spotify", "Camera", "Secure Folder"),
        quickBar = keys("Phone", "Chrome", "Gallery", "Settings"),
    )

    @Composable
    private fun Themed(s: Settings, content: @Composable () -> Unit) {
        val dark = s.mode == Mode.DARK
        EnclaveTheme(Themes.resolve(s, dark), s.font, s.textSize) {
            Box(Modifier.fillMaxSize()) {
                Wallpaper(CalmWallpapers.byId(s.scene), dark, s.effect)
                content()
            }
        }
    }

    @Composable
    private fun Wallpaper(scene: CalmScene, dark: Boolean, effect: Effect) {
        val bmp = CalmWallpapers.render(scene, dark, 540, 1170)
        WeatherEffects.still(android.graphics.Canvas(bmp), effect, 540, 1170, dark)
        Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }

    @Composable
    private fun Home(s: Settings) = Themed(s) {
        HomeContent(
            state = state, settings = s, actions = AppActions(),
            onOpenDrawer = {}, onOpenWork = {}, onOpenSettings = {}, onOpenPhoneSettings = {}, onOpenDrive = {},
            widgetArea = {
                WeatherLine(WeatherNow(12.0, 61, true, 15.0, 8.0, "Berlin", 0), false, null) {}
                WidgetLine("Team sync · 3:30 PM")
                WidgetLine("12 days until holiday")
                WidgetLine("Tokyo 11:42 PM")
            },
        )
    }

    @Test fun home_dark_sea_rain() = paparazzi.snapshot { Home(settings("slate", Mode.DARK, "sea", Effect.RAIN)) }
    @Test fun home_light_forest() = paparazzi.snapshot { Home(settings("sage", Mode.LIGHT, "forest")) }
    @Test fun home_dark_dusk_fireflies_centered() = paparazzi.snapshot {
        Home(settings("lavender", Mode.DARK, "dusk", Effect.FIREFLIES, IconPosition.NONE).copy(
            alignment = Align.CENTER, font = FontChoice.SERIF, quickBarPosition = QuickBarPosition.TOP))
    }
    @Test fun home_light_dunes_snow() = paparazzi.snapshot { Home(settings("ember", Mode.LIGHT, "dunes", Effect.SNOW, IconPosition.RIGHT)) }

    @Test fun drawer_dark() = paparazzi.snapshot {
        val s = settings("slate", Mode.DARK, "mist", Effect.FOG)
        Themed(s) {
            DrawerContent(state, s, Tab.PERSONAL, workUnlocked = false, query = "", onQueryChange = {},
                onSelectTab = {}, onSetWorkPaused = { _, _ -> }, actions = AppActions(), onClose = {})
        }
    }

    @Test fun drive() = paparazzi.snapshot {
        EnclaveTheme(Themes.resolve(Settings(mode = Mode.DARK), true)) {
            DriveScreen(personal.filter { it.label in listOf("Maps", "Spotify", "Phone", "Messages") },
                customised = false, onLaunch = {}, onExit = {})
        }
    }

    @Test fun settings_light() = paparazzi.snapshot {
        val s = settings("slate", Mode.LIGHT, "sea")
        Themed(s) {
            SettingsScreen(s, dark = false, hostedWidgets = emptyList(), iconPacks = emptyList(), liveWallpaperActive = false,
                phoneSettings = listOf(PhoneSetting("All settings", ""), PhoneSetting("Wi-Fi", ""), PhoneSetting("Display", "")),
                actions = object : SettingsActions {
                    override val prefs = LauncherPrefs(paparazzi.context)
                    override fun setStillWallpaper(scene: CalmScene, lockScreenToo: Boolean) {}
                    override fun setLiveWallpaper() {}
                    override fun addAppWidget() {}
                    override fun removeAppWidget(id: Int) {}
                    override fun openPhoneSetting(action: String) {}
                    override fun openDrive() {}
                    override fun findIconPacks() {}
                    override fun close() {}
                })
        }
    }
}
