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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import android.content.pm.ShortcutInfo
import io.github.rayalavcp.enclave.update.Release
import io.github.rayalavcp.enclave.update.UpdateState
import io.github.rayalavcp.enclave.update.Updater
import kotlinx.coroutines.launch
import io.github.rayalavcp.enclave.data.ScreenTime
import io.github.rayalavcp.enclave.data.ProfileKind
import kotlinx.coroutines.withContext

data class LauncherState(
    val apps: List<AppEntry> = emptyList(),
    val profiles: List<Profile> = emptyList(),
    /** Recently used apps, newest first. */
    val recentKeys: List<String> = emptyList(),
) {
    private val byKey by lazy { apps.associateBy { it.key } }
    /** Apps renamed by the user, re-sorted by their new names. */
    fun withLabels(labels: Map<String, String>): LauncherState =
        if (labels.isEmpty()) this
        else copy(apps = apps.map { a -> labels[a.key]?.let { a.copy(label = it) } ?: a }.sortedBy { it.label.lowercase() })

    /** Resolves saved app keys to installed apps, dropping ones that are gone or paused. */
    fun resolve(keys: List<String>): List<AppEntry> = keys.mapNotNull { byKey[it] }

    /**
     * Recent apps: [used] packages (personal profile, from Android's usage history) in the
     * order they were last used, then apps opened from Enclave ([opened], which also covers work apps).
     */
    fun withRecents(opened: List<String>, used: List<String>): LauncherState {
        val personal = apps.filter { it.profileKind != ProfileKind.WORK }.groupBy { it.component.packageName }
        val fromUsage = used.mapNotNull { personal[it]?.firstOrNull()?.key }
        return copy(recentKeys = (fromUsage + opened).distinct())
    }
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
    /** Installed apps, with any names the user gave them. */
    private val usedPackages = MutableStateFlow<List<String>>(emptyList())
    val state: StateFlow<LauncherState> = combine(
        _state,
        prefs.settings.map { it.customLabels }.distinctUntilChanged(),
        prefs.settings.map { it.recentApps }.distinctUntilChanged(),
        usedPackages,
    ) { st, labels, opened, used ->
        st.withLabels(labels).withRecents(opened, used)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LauncherState())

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
            // A profile being added or removed can make Android throw mid-read: keep the last list then.
            withContext(Dispatchers.IO) { runCatching { LauncherState(repo.apps(), repo.profiles()) }.getOrNull() }
                ?.let { _state.value = it }
        }
    }

    init {
        // After "Clear recent apps" or turning the row on, read the history again.
        viewModelScope.launch {
            prefs.settings.map { it.recentsClearedAt to it.showRecents }.distinctUntilChanged().collect { refreshRecents() }
        }
    }

    /** Re-reads which apps were used lately, wherever they were opened from. */
    fun refreshRecents() {
        val s = settings.value
        if (!s.showRecents) return
        viewModelScope.launch {
            val since = maxOf(System.currentTimeMillis() - RECENTS_WINDOW_MS, s.recentsClearedAt)
            usedPackages.value = withContext(Dispatchers.IO) {
                runCatching { ScreenTime.recentPackages(getApplication(), since) }.getOrDefault(emptyList())
            }
        }
    }

    /** Opens [app]. False if Android couldn't (uninstalled a moment ago, work apps paused...). */
    fun launch(app: AppEntry): Boolean {
        val (bounds, options) = LaunchOrigin.take(settings.value.openAnimation)
        return runCatching { repo.launch(app, bounds, options) }
            .onSuccess {
                prefs.addRecent(app.key)
                // Move it to the front now; usage history catches up when Enclave is next shown.
                usedPackages.value = usedPackages.value.filter { p -> p != app.component.packageName }.let { rest ->
                    if (app.profileKind == ProfileKind.WORK) rest else listOf(app.component.packageName) + rest
                }
            }
            .isSuccess
    }

    /** The app's own name, before any rename. */
    fun originalLabel(app: AppEntry): String? = _state.value.apps.firstOrNull { it.key == app.key }?.label

    fun shortcuts(app: AppEntry): List<ShortcutInfo> = repo.shortcuts(app)

    fun openShortcut(s: ShortcutInfo): Boolean = runCatching { repo.startShortcut(s) }.isSuccess

    /** Checks GitHub for a newer Enclave: always if [manual], otherwise at most once a day (if turned on). */
    fun checkForUpdates(manual: Boolean = false) {
        if (!io.github.rayalavcp.enclave.BuildConfig.SELF_UPDATE) return
        val s = settings.value
        val due = System.currentTimeMillis() - s.lastUpdateCheck > 24 * 60 * 60_000L
        if (!manual && (!s.autoCheckUpdates || !due)) return
        Updater.state.value.let { if (it is UpdateState.Downloading || it is UpdateState.Installing || it is UpdateState.Confirm) return }
        viewModelScope.launch {
            val r = Updater.check(getApplication())
            if (r !is UpdateState.Failed) prefs.updateChecked()
        }
    }

    fun installUpdate(release: Release) {
        viewModelScope.launch { Updater.install(getApplication(), release) }
    }

    fun describeProfiles(): List<String> = runCatching { repo.describeProfiles() }.getOrDefault(emptyList())
    fun appInfo(app: AppEntry) { runCatching { repo.openAppInfo(app) } }
    /** False if Android refused (for example, the work profile's own lock must be confirmed first). */
    fun setPaused(profile: Profile, paused: Boolean): Boolean = repo.setPaused(profile.user, paused).also { refresh() }

    override fun onCleared() {
        launcherApps.unregisterCallback(packageCallback)
        getApplication<Application>().unregisterReceiver(profileReceiver)
    }
}

private const val RECENTS_WINDOW_MS = 3L * 24 * 60 * 60 * 1000
