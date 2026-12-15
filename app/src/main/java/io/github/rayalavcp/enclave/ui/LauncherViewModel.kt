package io.github.rayalavcp.enclave.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.AppRepository
import io.github.rayalavcp.enclave.data.LauncherPrefs
import io.github.rayalavcp.enclave.data.Profile
import io.github.rayalavcp.enclave.data.Settings
import io.github.rayalavcp.enclave.icons.IconLoader
import io.github.rayalavcp.enclave.data.BuiltInWidget
import io.github.rayalavcp.enclave.data.Effect
import io.github.rayalavcp.enclave.weather.WeatherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LauncherState(
    val apps: List<AppEntry> = emptyList(),
    val profiles: List<Profile> = emptyList(),
) {
    private val byKey by lazy { apps.associateBy { it.key } }
    /** Resolves saved app keys to installed apps, dropping ones that are gone or paused. */
    fun resolve(keys: List<String>): List<AppEntry> = keys.mapNotNull { byKey[it] }
}

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = AppRepository(app)
    val prefs = LauncherPrefs(app)
    val settings: StateFlow<Settings> = prefs.settings
    val icons = IconLoader(app)
    val weather = WeatherRepository(app, prefs)

    private val _weatherMessage = MutableStateFlow<String?>(null)
    /** Why there's no weather to show (no place chosen, no network...), or null. */
    val weatherMessage: StateFlow<String?> = _weatherMessage.asStateFlow()

    /** Gets fresh weather when it's older than 30 minutes, or now if [force]. Only if something uses it. */
    fun refreshWeather(force: Boolean = false) {
        val s = settings.value
        if (BuiltInWidget.WEATHER !in s.builtInWidgets && s.effect != Effect.WEATHER) return
        viewModelScope.launch { _weatherMessage.value = weather.refresh(if (force) 0 else 30 * 60_000L) }
    }

    private val _state = MutableStateFlow(LauncherState())
    val state: StateFlow<LauncherState> = _state.asStateFlow()

    private val launcherApps = app.getSystemService(LauncherApps::class.java)

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(p: String, u: UserHandle) = changed()
        override fun onPackageAdded(p: String, u: UserHandle) = changed()
        override fun onPackageChanged(p: String, u: UserHandle) = changed()
        override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, r: Boolean) = changed()
        override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, r: Boolean) = changed()
    }

    private val profileReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = refresh()
    }

    init {
        launcherApps.registerCallback(packageCallback, Handler(Looper.getMainLooper()))
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
        }
        ContextCompat.registerReceiver(app, profileReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refresh()
    }

    /** An app was installed, removed or updated: its icon may have changed too. */
    private fun changed() {
        icons.clear()
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = withContext(Dispatchers.IO) { LauncherState(repo.apps(), repo.profiles()) }
        }
    }

    fun launch(app: AppEntry) {
        val (bounds, options) = LaunchOrigin.take(settings.value.openAnimation)
        repo.launch(app, bounds, options)
        prefs.addRecent(app.key)
    }

    fun describeProfiles(): List<String> = runCatching { repo.describeProfiles() }.getOrDefault(emptyList())
    fun appInfo(app: AppEntry) = repo.openAppInfo(app)
    /** False if Android refused (for example, the work profile's own lock must be confirmed first). */
    fun setPaused(profile: Profile, paused: Boolean): Boolean = repo.setPaused(profile.user, paused).also { refresh() }

    override fun onCleared() {
        launcherApps.unregisterCallback(packageCallback)
        getApplication<Application>().unregisterReceiver(profileReceiver)
    }
}
