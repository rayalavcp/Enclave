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
import io.github.rayalavcp.enclave.data.Settings
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import io.github.rayalavcp.enclave.data.Profile
import io.github.rayalavcp.enclave.data.SecureFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** An app in the quick launch bar, with its icon (null if it couldn't be loaded). */
data class QuickApp(val app: AppEntry, val icon: ImageBitmap?)

data class LauncherState(
    val apps: List<AppEntry> = emptyList(),
    val profiles: List<Profile> = emptyList(),
    val secureFolderAvailable: Boolean = false,
    val quickBar: List<QuickApp> = emptyList(),
)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = AppRepository(app)
    val prefs = LauncherPrefs(app)
    val settings: StateFlow<Settings> = prefs.settings
    private val iconCache = mutableMapOf<String, ImageBitmap?>()
    private val iconPx = (48 * app.resources.displayMetrics.density).toInt()
    private val _state = MutableStateFlow(LauncherState())
    val state: StateFlow<LauncherState> = _state.asStateFlow()

    private val launcherApps = app.getSystemService(LauncherApps::class.java)

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(p: String, u: UserHandle) = forget(p)
        override fun onPackageAdded(p: String, u: UserHandle) = forget(p)
        override fun onPackageChanged(p: String, u: UserHandle) = forget(p)
        override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, r: Boolean) = refresh()
        override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, r: Boolean) = refresh()
    }

    /** Drops cached icons of [pkg] (it may have a new icon), then reloads. */
    private fun forget(pkg: String) {
        synchronized(iconCache) { iconCache.keys.removeAll { it.startsWith("$pkg/") } }
        refresh()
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
        // Rebuild the quick bar whenever its saved list changes.
        viewModelScope.launch {
            settings.map { it.quickBar }.distinctUntilChanged().collect { rebuildQuickBar() }
        }
    }

    private suspend fun quickBarFor(apps: List<AppEntry>): List<QuickApp> = withContext(Dispatchers.IO) {
        val byKey = apps.associateBy { it.key }
        settings.value.quickBar.mapNotNull { byKey[it] }.map { app ->
            val cached = synchronized(iconCache) { iconCache[app.key] }
            val icon = cached ?: repo.icon(app, iconPx).also { synchronized(iconCache) { iconCache[app.key] = it } }
            QuickApp(app, icon)
        }
    }

    private suspend fun rebuildQuickBar() {
        val current = _state.value
        _state.value = current.copy(quickBar = quickBarFor(current.apps))
    }

    /** Adds or removes [app] from the quick bar. Returns false if the bar is full. */
    fun toggleQuickBar(app: AppEntry): Boolean = prefs.toggleQuickBar(app.key)

    fun refresh() {
        viewModelScope.launch {
            val newState = withContext(Dispatchers.IO) {
                val apps = repo.apps()
                LauncherState(
                    apps = apps,
                    profiles = repo.profiles(),
                    secureFolderAvailable = SecureFolder.isAvailable(getApplication()),
                    quickBar = quickBarFor(apps),
                )
            }
            _state.value = newState
        }
    }

    fun launch(app: AppEntry) = repo.launch(app)
    fun appInfo(app: AppEntry) = repo.openAppInfo(app)
    fun openSecureFolder() = SecureFolder.open(getApplication())

    fun setPaused(profile: Profile, paused: Boolean) {
        repo.setPaused(profile.user, paused)
        // The system sends MANAGED_PROFILE_AVAILABLE/UNAVAILABLE when it takes effect.
    }

    override fun onCleared() {
        launcherApps.unregisterCallback(packageCallback)
        getApplication<Application>().unregisterReceiver(profileReceiver)
    }
}
