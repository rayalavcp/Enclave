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
import io.github.rayalavcp.enclave.data.Profile
import io.github.rayalavcp.enclave.data.SecureFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LauncherState(
    val apps: List<AppEntry> = emptyList(),
    val profiles: List<Profile> = emptyList(),
    val secureFolderAvailable: Boolean = false,
)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = AppRepository(app)
    private val _state = MutableStateFlow(LauncherState())
    val state: StateFlow<LauncherState> = _state.asStateFlow()

    private val launcherApps = app.getSystemService(LauncherApps::class.java)

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(p: String, u: UserHandle) = refresh()
        override fun onPackageAdded(p: String, u: UserHandle) = refresh()
        override fun onPackageChanged(p: String, u: UserHandle) = refresh()
        override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, r: Boolean) = refresh()
        override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, r: Boolean) = refresh()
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

    fun refresh() {
        viewModelScope.launch {
            val newState = withContext(Dispatchers.IO) {
                LauncherState(
                    apps = repo.apps(),
                    profiles = repo.profiles(),
                    secureFolderAvailable = SecureFolder.isAvailable(getApplication()),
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
