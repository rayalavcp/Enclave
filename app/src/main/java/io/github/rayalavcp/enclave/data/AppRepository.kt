package io.github.rayalavcp.enclave.data

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager

/**
 * Reads apps for every profile the system exposes to the launcher
 * (personal, work profile, and anything else LauncherApps returns).
 */
class AppRepository(context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val me: UserHandle = Process.myUserHandle()

    fun profiles(): List<Profile> = launcherApps.profiles.map { user ->
        Profile(user = user, kind = kindOf(user), paused = userManager.isQuietModeEnabled(user))
    }

    fun apps(): List<AppEntry> = profiles()
        .filterNot { it.paused }
        .flatMap { profile ->
            launcherApps.getActivityList(null, profile.user).map { info ->
                AppEntry(
                    label = info.label.toString(),
                    component = info.componentName,
                    user = profile.user,
                    profileKind = profile.kind,
                    userSerial = userManager.getSerialNumberForUser(profile.user),
                )
            }
        }
        .sortedBy { it.label.lowercase() }

    /** The app's icon, with the work badge for work apps. */
    fun icon(app: AppEntry, sizePx: Int): ImageBitmap? = runCatching {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app.component)
        launcherApps.resolveActivity(intent, app.user)
            ?.getBadgedIcon(0)
            ?.toBitmap(sizePx, sizePx)
            ?.asImageBitmap()
    }.getOrNull()

    fun launch(app: AppEntry) {
        launcherApps.startMainActivity(app.component, app.user, null, null)
    }

    fun openAppInfo(app: AppEntry) {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }

    /**
     * Pause / resume a work profile. Allowed for the default launcher on
     * Android 10+. Returns false if the system refused (for example, the
     * user must confirm the work challenge first).
     */
    fun setPaused(user: UserHandle, paused: Boolean): Boolean =
        runCatching { userManager.requestQuietModeEnabled(paused, user) }.getOrDefault(false)

    private fun kindOf(user: UserHandle): ProfileKind {
        if (user == me) return ProfileKind.PERSONAL
        if (Build.VERSION.SDK_INT >= 35) {
            val type = launcherApps.getLauncherUserInfo(user)?.userType
            return if (type == UserManager.USER_TYPE_PROFILE_MANAGED) ProfileKind.WORK else ProfileKind.OTHER
        }
        // Before Android 15 the only extra profile a launcher normally sees is the work profile.
        return ProfileKind.WORK
    }
}
