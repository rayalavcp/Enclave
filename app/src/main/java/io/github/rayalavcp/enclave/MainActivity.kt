package io.github.rayalavcp.enclave

import android.Manifest
import android.app.DatePickerDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.*
import android.app.WallpaperManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.rayalavcp.enclave.data.WallpaperSource
import io.github.rayalavcp.enclave.gestures.LockService
import io.github.rayalavcp.enclave.data.ScreenTime
import io.github.rayalavcp.enclave.update.Release
import io.github.rayalavcp.enclave.update.Updater
import io.github.rayalavcp.enclave.wallpaper.PhotoWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.rayalavcp.enclave.update.UpdateState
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
import io.github.rayalavcp.enclave.wallpaper.CalmWallpapers
import io.github.rayalavcp.enclave.widgets.AppWidgetController
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class Screen { HOME, SETTINGS, WIDGET_PICKER, DRIVE, SETUP }

// FragmentActivity (not ComponentActivity) because BiometricPrompt needs it.
class MainActivity : FragmentActivity() {
    private val vm: LauncherViewModel by viewModels()
    private lateinit var workLock: WorkLock
    private lateinit var widgets: AppWidgetController
    private lateinit var customIcons: CustomIcons
    private var screen by mutableStateOf(Screen.HOME)
    private var homeSignal by mutableIntStateOf(0)
    private var resumeCount by mutableIntStateOf(0)
    private var settingsPage by mutableStateOf(SettingsPage.MAIN)

    // Default home app: Android's own "make default" prompt; if it doesn't take, the Home app settings page.
    private val homeRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        resumeCount++
        if (!isDefaultHome()) openHomeSettings()
    }

    private fun isDefaultHome(): Boolean {
        val rm = getSystemService(RoleManager::class.java) ?: return false
        return rm.isRoleAvailable(RoleManager.ROLE_HOME) && rm.isRoleHeld(RoleManager.ROLE_HOME)
    }

    private fun requestDefaultHome() {
        val rm = getSystemService(RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
            runCatching { homeRole.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME)) }.onFailure { openHomeSettings() }
        } else if (rm == null || !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
            openHomeSettings()
        }
    }

    private fun openHomeSettings() {
        runCatching { startActivity(Intent(AndroidSettings.ACTION_HOME_SETTINGS)) }
            .onFailure { runCatching { startActivity(Intent(AndroidSettings.ACTION_SETTINGS)) } }
    }

    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { vm.prefs.setWeatherPlace(null); vm.refreshWeather(force = true) }
        else toast("Choose a city instead")
    }
    private val calendarPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { resumeCount++ }

    private val photoPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) lifecycleScope.launch {
            runCatching { PhotoWallpaper.save(this@MainActivity, uri) }
                .onSuccess { vm.prefs.photoChosen() }
                .onFailure { toast("Couldn't use that picture") }
        }
    }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Fully see-through status and navigation bars (no grey scrim behind the buttons).
        val clear = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = clear, navigationBarStyle = clear)
        window.isNavigationBarContrastEnforced = false
        LaunchOrigin.attach(window.decorView)
        // Show Android's "update Enclave?" screen from here: a visible activity is allowed to open it.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                Updater.state.collect { st -> if (st is UpdateState.Confirm && !st.opened) openInstallConfirm(st.intent) }
            }
        }
        workLock = WorkLock(this)
        widgets = AppWidgetController(this, vm.prefs)
        customIcons = CustomIcons(this, vm.prefs) { vm.icons.clear() }
        if (intent?.action == ACTION_DRIVE) screen = Screen.DRIVE
        else if (!vm.prefs.settings.value.setupDone) screen = Screen.SETUP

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
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (settings.hideStatusBar && screen == Screen.HOME) hide(WindowInsetsCompat.Type.statusBars())
                    else show(WindowInsetsCompat.Type.statusBars())
                }
                workLock.relockAfterMs = settings.relock.ms
            }

            val iconSource = remember(settings.iconPack, settings.customIcons, palette.accent) {
                vm.icons.source(IconConfig(settings.iconPack, settings.customIcons, palette.accent.toArgbInt()))
            }

            EnclaveTheme(palette, settings.font, settings.textSize) {
                CompositionLocalProvider(LocalIconSource provides iconSource, LocalFeel provides Feel.of(settings)) {
                    BackHandler(enabled = screen != Screen.HOME) {
                        screen = if (screen == Screen.WIDGET_PICKER) Screen.SETTINGS else Screen.HOME
                    }
                    when (screen) {
                        Screen.HOME -> Box(Modifier.fillMaxSize()) {
                            WallpaperLayer(settings, dark)
                            HomeRoute(vm, workLock, widgets, customIcons, homeSignal,
                                onOpenSettings = { page -> settingsPage = page; screen = Screen.SETTINGS }, onOpenDrive = { screen = Screen.DRIVE },
                                onAllowCalendar = { calendarPermission.launch(Manifest.permission.READ_CALENDAR) })
                        }

                        Screen.SETTINGS -> {
                            val packs = remember(resumeCount) { IconPack.installed(this@MainActivity) }
                            SettingsScreen(
                                settings = settings,
                                dark = dark,
                                hostedWidgets = settings.appWidgetIds.map { HostedWidget(it, widgets.label(it)) },
                                locationAllowed = remember(resumeCount) { granted(Manifest.permission.ACCESS_COARSE_LOCATION) },
                                calendarAllowed = remember(resumeCount) { granted(Manifest.permission.READ_CALENDAR) },
                                isDefaultHome = remember(resumeCount) { isDefaultHome() },
                                initialPage = settingsPage,
                                workReport = remember(resumeCount, state.profiles) { vm.describeProfiles() },
                                iconPacks = packs,
                                appLabels = remember(state.apps) { state.apps.associate { it.key to it.label } },
                                lockServiceOn = remember(resumeCount) { LockService.isEnabled(this@MainActivity) },
                                usageAccess = remember(resumeCount) { ScreenTime.hasAccess(this@MainActivity) },
                                updateState = Updater.state.collectAsStateWithLifecycle().value,
                                phoneSettings = PHONE_SETTINGS,
                                actions = settingsActions(dark),
                            )
                        }

                        Screen.WIDGET_PICKER -> {
                            val choices = remember { runCatching { widgets.choices() }.getOrDefault(emptyList()) }
                            WidgetPicker(choices, onPick = { screen = Screen.HOME; if (!widgets.add(it.info)) toast("Couldn't add that widget") },
                                onClose = { screen = Screen.SETTINGS })
                        }

                        Screen.SETUP -> SetupScreen(
                            settings = settings,
                            dark = dark,
                            apps = state.apps.filter { it.profileKind == ProfileKind.PERSONAL },
                            isDefaultHome = remember(resumeCount) { isDefaultHome() },
                            locationAllowed = remember(resumeCount) { granted(Manifest.permission.ACCESS_COARSE_LOCATION) },
                            calendarAllowed = remember(resumeCount) { granted(Manifest.permission.READ_CALENDAR) },
                            actions = settingsActions(dark),
                            onFinish = { vm.prefs.setSetupDone(true); screen = Screen.HOME; vm.refreshWeather() },
                        )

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
        val go = { if (!vm.launch(app)) toast("Couldn't open ${app.label}") }
        if (app.profileKind != ProfileKind.WORK) return go()
        workLock.authenticate { if (it == WorkLock.Result.Success) go() }
    }

    private fun settingsActions(dark: Boolean) = object : SettingsActions {
        override val prefs: LauncherPrefs get() = vm.prefs
        override fun setPhoneWallpaper() {
            lifecycleScope.launch {
                val s = vm.settings.value
                val ok = runCatching {
                    val photo = if (s.wallpaperSource == WallpaperSource.PHOTO) PhotoWallpaper.load(this@MainActivity) else null
                    if (photo != null) withContext(Dispatchers.IO) {
                        WallpaperManager.getInstance(this@MainActivity).setBitmap(photo, null, true,
                            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                    } else CalmWallpapers.applyStill(this@MainActivity, CalmWallpapers.byId(s.scene), dark, lockScreenToo = true)
                }.isSuccess
                toast(if (ok) "Phone wallpaper and lock screen set" else "Couldn't set the phone's wallpaper")
            }
        }
        override fun pickWallpaperPhoto() = photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        override fun checkForUpdates() = vm.checkForUpdates(manual = true)
        override fun installUpdate(release: Release) = vm.installUpdate(release)
        override fun confirmInstall(intent: Intent) = openInstallConfirm(intent)
        override fun installWithInstallerApp() { Updater.installWithInstallerApp(this@MainActivity) }
        override fun allowInstalls() {
            runCatching { startActivity(Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))) }
                .onFailure { toast("Allow Enclave under Settings → Apps → Special access → Install unknown apps") }
        }
        override fun openOnGitHub() {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/rayalavcp/Enclave"))) }
        }
        override fun openUsageAccess() {
            runCatching { startActivity(Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS)) }
                .onFailure { runCatching { startActivity(Intent(AndroidSettings.ACTION_SETTINGS)) } }
        }
        override fun openAccessibilitySettings() {
            runCatching { startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)) }
                .onFailure { runCatching { startActivity(Intent(AndroidSettings.ACTION_SETTINGS)) } }
        }
        override fun setWorkPaused(paused: Boolean) {
            val p = vm.state.value.profiles.firstOrNull { it.kind == ProfileKind.WORK } ?: return toast("No work profile found")
            if (!vm.setPaused(p, paused)) toast("Android didn't allow that just now. Try again in a moment.")
        }
        override fun addAppWidget() { settingsPage = SettingsPage.WIDGETS; screen = Screen.WIDGET_PICKER }
        override fun removeAppWidget(id: Int) = widgets.remove(id)
        override fun openPhoneSetting(action: String) {
            runCatching { startActivity(Intent(action)) }
                .onFailure { runCatching { startActivity(Intent(AndroidSettings.ACTION_SETTINGS)) } }
        }
        override fun openDrive() { screen = Screen.DRIVE }
        override fun findIconPacks() {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=icon%20pack&c=apps"))) }
                .onFailure { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=icon%20pack&c=apps"))) } }
        }
        override fun close() { screen = Screen.HOME }
        override fun requestDefaultHome() = this@MainActivity.requestDefaultHome()
        override fun runSetup() { screen = Screen.SETUP }
        override fun requestLocation() = locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        override fun requestCalendar() = calendarPermission.launch(Manifest.permission.READ_CALENDAR)
        override suspend fun searchCities(query: String) = vm.weather.search(query)
        override fun pickCountdownDate() {
            val s = vm.settings.value
            val start = s.countdownDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now().plusDays(7)
            if (isFinishing) return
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
        } else if (screen == Screen.SETUP && !vm.prefs.settings.value.setupDone) {
            resumeCount++ // e.g. just became the default home app: refresh the setup page
        } else {
            screen = Screen.HOME
            homeSignal++
        }
    }

    override fun onStart() {
        workLock.onLauncherStarted() // before super: the screens must see Work as locked straight away
        super.onStart()
        widgets.startListening()
    }

    private fun openInstallConfirm(intent: Intent) {
        runCatching { startActivity(intent) }
            .onSuccess { Updater.report(UpdateState.Confirm(intent, opened = true)) }
            .onFailure { Updater.report(UpdateState.Failed("Couldn't open the install screen", canRetryWithInstaller = true)) }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
        vm.refreshWeather()
        vm.checkForUpdates()
        vm.refreshRecents()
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
