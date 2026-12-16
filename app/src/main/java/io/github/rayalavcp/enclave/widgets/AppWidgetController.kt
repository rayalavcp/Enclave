package io.github.rayalavcp.enclave.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import io.github.rayalavcp.enclave.data.LauncherPrefs

/** One widget the user can pick. */
data class WidgetChoice(val info: AppWidgetProviderInfo, val appName: String, val widgetName: String)

/**
 * Hosts standard Android app widgets (weather, calendar, music...).
 *
 * Adding one: allocate an id → ask the user to allow binding (first time per app) →
 * run the widget's own setup screen if it has one → save the id.
 * Create this in Activity.onCreate (it registers an activity-result callback).
 */
class AppWidgetController(private val activity: FragmentActivity, private val prefs: LauncherPrefs) {
    private val manager = AppWidgetManager.getInstance(activity)
    private val host = AppWidgetHost(activity, HOST_ID)
    private var pendingId = NO_ID

    private val bindLauncher = activity.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) configureOrSave(pendingId) else cancelPending()
    }

    fun startListening() = runCatching { host.startListening() }
    fun stopListening() = runCatching { host.stopListening() }

    /** Personal-profile widgets, sorted by app then widget name. */
    fun choices(): List<WidgetChoice> {
        val pm = activity.packageManager
        return manager.getInstalledProvidersForProfile(Process.myUserHandle()).map { info ->
            val appName = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
            }.getOrDefault(info.provider.packageName)
            WidgetChoice(info, appName, info.loadLabel(pm))
        }.sortedWith(compareBy({ it.appName.lowercase() }, { it.widgetName.lowercase() }))
    }

    /** Starts adding a widget. False if Android refused (the widget's app was just removed, for example). */
    fun add(info: AppWidgetProviderInfo): Boolean = runCatching { addOrThrow(info) }.onFailure { cancelPending() }.isSuccess

    private fun addOrThrow(info: AppWidgetProviderInfo) {
        cancelPending()
        val id = host.allocateAppWidgetId()
        pendingId = id
        if (manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) {
            configureOrSave(id)
        } else {
            bindLauncher.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            )
        }
    }

    /** Call from Activity.onActivityResult. Returns true if the result was ours. */
    fun onActivityResult(requestCode: Int, resultCode: Int): Boolean {
        if (requestCode != REQUEST_CONFIGURE) return false
        if (resultCode == Activity.RESULT_OK) save(pendingId) else cancelPending()
        return true
    }

    fun remove(id: Int) {
        runCatching { host.deleteAppWidgetId(id) }
        prefs.removeAppWidget(id)
    }

    fun info(id: Int): AppWidgetProviderInfo? = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()

    fun label(id: Int): String = info(id)?.loadLabel(activity.packageManager) ?: "Widget"

    fun createView(context: Context, id: Int): AppWidgetHostView? {
        val info = info(id) ?: return null
        return runCatching { host.createView(context, id, info) }.getOrNull()
    }

    private fun configureOrSave(id: Int) {
        val info = info(id) ?: return cancelPending()
        val optional = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (info.configure == null || optional) return save(id)
        try {
            host.startAppWidgetConfigureActivityForResult(activity, id, 0, REQUEST_CONFIGURE, null)
        } catch (e: ActivityNotFoundException) {
            save(id)
        } catch (e: SecurityException) {
            save(id)
        } catch (e: IllegalStateException) {
            save(id)
        }
    }

    private fun save(id: Int) {
        if (id == NO_ID) return
        prefs.addAppWidget(id)
        pendingId = NO_ID
    }

    private fun cancelPending() {
        if (pendingId != NO_ID) runCatching { host.deleteAppWidgetId(pendingId) }
        pendingId = NO_ID
    }

    companion object {
        private const val HOST_ID = 0x0E1C
        private const val REQUEST_CONFIGURE = 0x0E1D
        private const val NO_ID = -1
    }
}
