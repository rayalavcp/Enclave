package io.github.rayalavcp.enclave

import android.Manifest
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.LauncherPrefs
import io.github.rayalavcp.enclave.data.ProfileKind
import io.github.rayalavcp.enclave.drive.DriveDefaults
import io.github.rayalavcp.enclave.drive.DriveScreen
import io.github.rayalavcp.enclave.icons.CustomIcons
import io.github.rayalavcp.enclave.icons.IconConfig
import io.github.rayalavcp.enclave.icons.IconPack
import io.github.rayalavcp.enclave.security.WorkLock
import io.github.rayalavcp.enclave.ui.*
import io.github.rayalavcp.enclave.ui.theme.EnclaveTheme
import io.github.rayalavcp.enclave.ui.theme.Themes
import io.github.rayalavcp.enclave.wallpaper.CalmScene
import io.github.rayalavcp.enclave.wallpaper.CalmWallpapers
import io.github.rayalavcp.enclave.widgets.AppWidgetController
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class Screen { HOME, SETTINGS, WIDGET_PICKER, DRIVE }

// FragmentActivity (not ComponentActivity) because BiometricPrompt needs it.
class MainActivity : FragmentActivity() {
    private val vm: LauncherViewModel by viewModels()
    private lateinit var workLock: WorkLock
    private lateinit var widgets: AppWidgetController
    private lateinit var customIcons: CustomIcons
    private var screen by mutableStateOf(Screen.HOME)
    private var homeSignal by mutableIntStateOf(0)
    private var resumeCount by mutableIntStateOf(0)

    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { vm.prefs.setWeatherPlace(null); vm.refreshWeather(force = true) }
        else toast("Choose a city instead")
    }
    private val calendarPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { resumeCount++ }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        workLock = WorkLock(this)
        widgets = AppWidgetController(this, vm.prefs)
        customIcons = CustomIcons(this, vm.prefs) { vm.icons.clear() }
        if (intent?.action == ACTION_DRIVE) screen = Screen.DRIVE

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val state by vm.state.collectAsStateWithLifecycle()
            val dark = Themes.isDark(settings.mode, isSystemInDarkTheme())
            val palette = Themes.resolve(settings, isSystemInDarkTheme())

            // Status-bar icons: dark on light themes; drive mode is always dark.
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    val lightBars = !palette.dark && screen != Screen.DRIVE
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }

            val iconSource = remember(settings.iconPack, settings.customIcons, palette.accent) {
                vm.icons.source(IconConfig(settings.iconPack, settings.customIcons, palette.accent.toArgbInt()))
            }

            EnclaveTheme(palette, settings.font, settings.textSize) {
                CompositionLocalProvider(LocalIconSource provides iconSource) {
                    BackHandler(enabled = screen != Screen.HOME) {
                        screen = if (screen == Screen.WIDGET_PICKER) Screen.SETTINGS else Screen.HOME
                    }
                    when (screen) {
                        Screen.HOME -> HomeRoute(vm, workLock, widgets, customIcons, homeSignal,
                            onOpenSettings = { screen = Screen.SETTINGS }, onOpenDrive = { screen = Screen.DRIVE },
                            onAllowCalendar = { calendarPermission.launch(Manifest.permission.READ_CALENDAR) })

                        Screen.SETTINGS -> {
                            val packs = remember(resumeCount) { IconPack.installed(this@MainActivity) }
                            val live = remember(resumeCount) { CalmWallpapers.liveIsActive(this@MainActivity) }
                            SettingsScreen(
                                settings = settings,
                                dark = dark,
                                hostedWidgets = settings.appWidgetIds.map { HostedWidget(it, widgets.label(it)) },
                                locationAllowed = remember(resumeCount) { granted(Manifest.permission.ACCESS_COARSE_LOCATION) },
                                calendarAllowed = remember(resumeCount) { granted(Manifest.permission.READ_CALENDAR) },
                                iconPacks = packs,
                                liveWallpaperActive = live,
                                phoneSettings = PHONE_SETTINGS,
                                actions = settingsActions(dark),
                            )
                        }

                        Screen.WIDGET_PICKER -> {
                            val choices = remember { widgets.choices() }
                            WidgetPicker(choices, onPick = { screen = Screen.HOME; widgets.add(it.info) },
                                onClose = { screen = Screen.SETTINGS })
                        }

                        Screen.DRIVE -> {
                            val chosen = state.resolve(settings.driveApps)
                            val apps = chosen.ifEmpty { remember(state.apps) { DriveDefaults.pick(this@MainActivity, state) } }
                            DriveScreen(apps, customised = chosen.isNotEmpty(), onLaunch = ::launchGuarded,
                                onExit = { screen = Screen.HOME })
                        }
                    }
                }
            }
        }
    }

    private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int =
        android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())

    /** Work apps ask for the fingerprint while Work is locked. */
    private fun launchGuarded(app: AppEntry) {
        if (app.profileKind != ProfileKind.WORK) return vm.launch(app)
        workLock.authenticate { if (it == WorkLock.Result.Success) vm.launch(app) }
    }

    private fun settingsActions(dark: Boolean) = object : SettingsActions {
        override val prefs: LauncherPrefs get() = vm.prefs
        override fun setStillWallpaper(scene: CalmScene, lockScreenToo: Boolean) {
            lifecycleScope.launch {
                val ok = runCatching { CalmWallpapers.applyStill(this@MainActivity, scene, dark, lockScreenToo) }.isSuccess
                toast(if (ok) "Wallpaper set" else "Couldn't set the wallpaper")
            }
        }
        override fun setLiveWallpaper() {
            runCatching { startActivity(CalmWallpapers.liveSetIntent(this@MainActivity)) }
                .onFailure { toast("This phone can't set live wallpapers from here") }
        }
        override fun addAppWidget() { screen = Screen.WIDGET_PICKER }
        override fun removeAppWidget(id: Int) = widgets.remove(id)
        override fun openPhoneSetting(action: String) {
            runCatching { startActivity(Intent(action)) }
                .onFailure { startActivity(Intent(AndroidSettings.ACTION_SETTINGS)) }
        }
        override fun openDrive() { screen = Screen.DRIVE }
        override fun findIconPacks() {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=icon%20pack&c=apps"))) }
                .onFailure { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=icon%20pack&c=apps"))) }
        }
        override fun close() { screen = Screen.HOME }
        override fun requestLocation() = locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        override fun requestCalendar() = calendarPermission.launch(Manifest.permission.READ_CALENDAR)
        override suspend fun searchCities(query: String) = vm.weather.search(query)
        override fun pickCountdownDate() {
            val s = vm.settings.value
            val start = s.countdownDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now().plusDays(7)
            DatePickerDialog(this@MainActivity, { _, y, m, d ->
                vm.prefs.setCountdown(s.countdownLabel, LocalDate.of(y, m + 1, d).toEpochDay())
            }, start.year, start.monthValue - 1, start.dayOfMonth).show()
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    // Home button: back to the home screen (closes Settings and the drawer). Drive shortcut/tile: drive mode.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_DRIVE) {
            screen = Screen.DRIVE
        } else {
            screen = Screen.HOME
            homeSignal++
        }
    }

    override fun onStart() {
        super.onStart()
        workLock.onLauncherStarted()
        widgets.startListening()
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
        vm.refreshWeather()
        resumeCount++ // re-check icon packs and live wallpaper after visiting other apps
    }

    override fun onStop() {
        super.onStop()
        workLock.onLauncherStopped()
        widgets.stopListening()
    }

    @Deprecated("Widget setup screens still report back through onActivityResult.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (!widgets.onActivityResult(requestCode, resultCode)) {
            @Suppress("DEPRECATION")
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    companion object {
        const val ACTION_DRIVE = "io.github.rayalavcp.enclave.DRIVE"

        private val PHONE_SETTINGS = listOf(
            PhoneSetting("All settings", AndroidSettings.ACTION_SETTINGS),
            PhoneSetting("Wi-Fi", AndroidSettings.ACTION_WIFI_SETTINGS),
            PhoneSetting("Bluetooth", AndroidSettings.ACTION_BLUETOOTH_SETTINGS),
            PhoneSetting("Display", AndroidSettings.ACTION_DISPLAY_SETTINGS),
            PhoneSetting("Sound", AndroidSettings.ACTION_SOUND_SETTINGS),
            PhoneSetting("Battery", Intent.ACTION_POWER_USAGE_SUMMARY),
            PhoneSetting("Apps", AndroidSettings.ACTION_APPLICATION_SETTINGS),
            PhoneSetting("Security", AndroidSettings.ACTION_SECURITY_SETTINGS),
            PhoneSetting("Default home app", AndroidSettings.ACTION_HOME_SETTINGS),
        )
    }
}
