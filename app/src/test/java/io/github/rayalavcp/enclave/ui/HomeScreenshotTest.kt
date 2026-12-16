package io.github.rayalavcp.enclave.ui

import android.content.ComponentName
import android.os.Process
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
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
open class HomeScreenshotTest {
    @get:Rule
    open val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, showSystemUi = false)

    private val user = Process.myUserHandle()

    private fun app(label: String, kind: ProfileKind = ProfileKind.PERSONAL) =
        AppEntry(label, ComponentName("sample.${label.lowercase().replace(" ", "")}", "Main"), user, kind,
            userSerial = if (kind == ProfileKind.WORK) 10 else 0)

    // Generic names: these images also go on the Play Store listing.
    private val personal = listOf("Browser", "Calculator", "Camera", "Clock", "Contacts", "Gallery", "Mail", "Maps",
        "Messages", "Music", "Notes", "Phone", "Podcasts", "Settings", "Video").map { app(it) }
    private val work = listOf("Calendar", "Chat", "Docs", "Files", "Mail", "Meetings", "Tasks").map { app(it, ProfileKind.WORK) }
    private fun keys(vararg names: String) = names.map { n -> personal.first { it.label == n }.key }

    private val state = LauncherState(
        apps = personal + work,
        profiles = listOf(Profile(user, ProfileKind.PERSONAL, false), Profile(user, ProfileKind.WORK, false)),
    )

    private fun settings(theme: String, mode: Mode, scene: String, effect: Effect = Effect.NONE, icons: IconPosition = IconPosition.LEFT) = Settings(
        mode = mode, themeId = theme, scene = scene, effect = effect, iconPosition = icons,
        homeApps = keys("Messages", "Maps", "Music", "Camera", "Notes"),
        quickBar = keys("Phone", "Browser", "Gallery", "Settings"),
    )

    @Composable
    private fun Themed(s: Settings, content: @Composable () -> Unit) {
        val dark = s.mode == Mode.DARK
        EnclaveTheme(Themes.resolve(s, dark), s.font, s.textSize) {
            Frame {
                Box(Modifier.fillMaxSize()) {
                    Wallpaper(CalmWallpapers.byId(s.scene), dark, s.effect)
                    content()
                }
            }
        }
    }

    /** Wraps every themed screen; [StoreScreenshotTest] uses it to render one quarter at a time. */
    @Composable
    protected open fun Frame(content: @Composable () -> Unit) = content()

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
            onOpenDrawer = {}, onOpenWork = {}, onLongPress = {},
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
            DriveScreen(personal.filter { it.label in listOf("Maps", "Music", "Phone", "Messages") },
                customised = false, onLaunch = {}, onExit = {})
        }
    }

    private val fakeActions get() = object : SettingsActions {
        override val prefs = LauncherPrefs(paparazzi.context)
        override fun addAppWidget() {}
        override fun removeAppWidget(id: Int) {}
        override fun openPhoneSetting(action: String) {}
        override fun openDrive() {}
        override fun findIconPacks() {}
        override fun close() {}
    }

    @Composable
    private fun SettingsAt(s: Settings, page: SettingsPage, dark: Boolean, isDefault: Boolean = true,
        update: io.github.rayalavcp.enclave.update.UpdateState = io.github.rayalavcp.enclave.update.UpdateState.Idle) = Themed(s) {
        SettingsScreen(s, dark = dark, hostedWidgets = emptyList(), isDefaultHome = isDefault, initialPage = page,
            iconPacks = emptyList(),
            phoneSettings = listOf(PhoneSetting("All settings", ""), PhoneSetting("Wi-Fi", ""), PhoneSetting("Bluetooth", ""),
                PhoneSetting("Display", ""), PhoneSetting("Default home app", "")),
            workReport = listOf("Personal · on · 64 apps · FULL_SECONDARY", "Work · on · 9 apps · MANAGED"),
            updateState = update, actions = fakeActions)
    }

    private val newRelease = io.github.rayalavcp.enclave.update.Release(999, "0.2.999", "abc1234", "0".repeat(64), 25_000_000, "Adds in-app updates.")
    @Test fun settings_updates_available() = paparazzi.snapshot {
        SettingsAt(settings("slate", Mode.DARK, "sea").copy(lastUpdateCheck = 1_765_800_000_000), SettingsPage.UPDATES, dark = true,
            update = io.github.rayalavcp.enclave.update.UpdateState.Available(newRelease))
    }
    @Test fun settings_main_update_banner() = paparazzi.snapshot {
        SettingsAt(settings("slate", Mode.LIGHT, "sea"), SettingsPage.MAIN, dark = false,
            update = io.github.rayalavcp.enclave.update.UpdateState.Available(newRelease))
    }

    @Test fun settings_main_light() = paparazzi.snapshot {
        SettingsAt(settings("slate", Mode.LIGHT, "sea").copy(builtInWidgets = setOf("weather", "battery")), SettingsPage.MAIN, dark = false, isDefault = false)
    }
    @Test fun settings_main_dark() = paparazzi.snapshot {
        SettingsAt(settings("slate", Mode.DARK, "sea").copy(builtInWidgets = setOf("weather", "battery")), SettingsPage.MAIN, dark = true)
    }
    @Test fun settings_appearance_dark() = paparazzi.snapshot { SettingsAt(settings("lavender", Mode.DARK, "dusk"), SettingsPage.APPEARANCE, dark = true) }

    @Test fun home_menu_dark() = paparazzi.snapshot {
        val s = settings("slate", Mode.DARK, "sea", Effect.RAIN)
        Themed(s) {
            Home(s)
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f))) {
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(LocalPalette.current.panel, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(top = 22.dp)) {
                HomeMenuContent {}
            }
            }
        }
    }

    @Composable
    private fun Setup(step: SetupStep, s: Settings, isDefault: Boolean = false) = Themed(s) {
        SetupScreen(s, dark = s.mode == Mode.DARK, apps = personal, isDefaultHome = isDefault, locationAllowed = false,
            calendarAllowed = false, actions = fakeActions, onFinish = {}, startAt = step)
    }

    @Test fun setup_welcome() = paparazzi.snapshot { Setup(SetupStep.WELCOME, settings("slate", Mode.DARK, "sea")) }
    @Test fun setup_default() = paparazzi.snapshot { Setup(SetupStep.DEFAULT, settings("slate", Mode.DARK, "sea")) }
    @Test fun setup_look_light() = paparazzi.snapshot { Setup(SetupStep.LOOK, settings("sage", Mode.LIGHT, "forest")) }
    @Test fun setup_apps() = paparazzi.snapshot { Setup(SetupStep.APPS, settings("slate", Mode.DARK, "sea")) }
    @Test fun setup_done() = paparazzi.snapshot { Setup(SetupStep.DONE, settings("slate", Mode.DARK, "sea")) }

    private fun manyHome(s: Settings) = s.copy(homeApps = keys("Calculator", "Camera", "Browser", "Clock", "Gallery", "Mail", "Maps", "Messages", "Music", "Video"))

    @Test fun home_wheel_dark() = paparazzi.snapshot { Home(manyHome(settings("slate", Mode.DARK, "dusk", Effect.STARS)).copy(homeStyle = HomeStyle.WHEEL)) }
    @Test fun home_grid_light() = paparazzi.snapshot { Home(manyHome(settings("sage", Mode.LIGHT, "forest")).copy(homeStyle = HomeStyle.GRID, iconSize = IconSize.MEDIUM)) }

    @Test fun drawer_grid_light() = paparazzi.snapshot {
        val s = settings("sage", Mode.LIGHT, "forest").copy(drawerLayout = DrawerLayout.GRID)
        Themed(s) {
            DrawerContent(state.withRecents(keys("Music", "Maps", "Browser", "Mail"), emptyList()), s, Tab.PERSONAL, workUnlocked = false, query = "", onQueryChange = {},
                onSelectTab = {}, onSetWorkPaused = { _, _ -> }, actions = AppActions(), onClose = {})
        }
    }

    @Test fun settings_wallpaper_dark() = paparazzi.snapshot { SettingsAt(settings("slate", Mode.DARK, "sea", Effect.RAIN).copy(wallpaperDim = 0.2f), SettingsPage.WALLPAPER, dark = true) }
    @Test fun settings_home_light() = paparazzi.snapshot { SettingsAt(settings("slate", Mode.LIGHT, "sea").copy(homeStyle = HomeStyle.WHEEL), SettingsPage.HOME, dark = false) }
    @Test fun settings_work_dark() = paparazzi.snapshot { SettingsAt(settings("slate", Mode.DARK, "sea"), SettingsPage.WORK, dark = true) }

    @Test fun drawer_search_calc_dark() = paparazzi.snapshot {
        val s = settings("slate", Mode.DARK, "sea")
        Themed(s) {
            DrawerContent(state, s, Tab.PERSONAL, workUnlocked = false, query = "12*8", onQueryChange = {},
                onSelectTab = {}, onSetWorkPaused = { _, _ -> }, actions = AppActions(), onClose = {})
        }
    }
    @Test fun drawer_search_apps_light() = paparazzi.snapshot {
        val s = settings("sage", Mode.LIGHT, "forest")
        Themed(s) {
            DrawerContent(state, s, Tab.PERSONAL, workUnlocked = false, query = "ma", onQueryChange = {},
                onSelectTab = {}, onSetWorkPaused = { _, _ -> }, actions = AppActions(), onClose = {})
        }
    }
    @Test fun settings_gestures_dark() = paparazzi.snapshot {
        SettingsAt(settings("slate", Mode.DARK, "sea").copy(doubleTap = DoubleTap.LOCK, swipeRight = SwipeRight.APP), SettingsPage.GESTURES, dark = true)
    }
}
