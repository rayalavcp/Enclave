package io.github.rayalavcp.enclave.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager

/**
 * Reads apps for every profile the system exposes to the launcher
 * (personal, work profile, and anything else LauncherApps returns).
 */
class AppRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val me: UserHandle = Process.myUserHandle()

    fun profiles(): List<Profile> = launcherApps.profiles.map { user ->
        Profile(user = user, kind = kindOf(user), paused = userManager.isQuietModeEnabled(user))
    }

    fun apps(): List<AppEntry> = (listedApps() + listOfNotNull(secureFolderIfHidden()))
        .sortedBy { it.label.lowercase() }

    /**
     * Samsung Secure Folder is usually in the app list. If the phone hides it there but it can
     * still be opened, add it, so it behaves like any other app (home screen, icon, search).
     */
    private fun secureFolderIfHidden(): AppEntry? {
        val component = SecureFolder.launchIntent(context)?.component ?: return null
        if (launcherApps.getActivityList(SecureFolder.PACKAGE, me).isNotEmpty()) return null
        return AppEntry("Secure Folder", component, me, ProfileKind.PERSONAL, userManager.getSerialNumberForUser(me))
    }

    private fun listedApps(): List<AppEntry> = profiles()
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

    fun launch(app: AppEntry, sourceBounds: android.graphics.Rect? = null, options: android.os.Bundle? = null) {
        try {
            launcherApps.startMainActivity(app.component, app.user, sourceBounds, options)
        } catch (e: RuntimeException) {
            // Apps missing from the launcher list (e.g. a hidden Secure Folder) can still
            // be opened by package, in the personal profile only.
            if (app.user != me) throw e
            context.packageManager.getLaunchIntentForPackage(app.component.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ?.let { context.startActivity(it, options) }
        }
    }

    /**
     * The app's shortcuts (like "New message" or "Navigate home"), as shown in its
     * long-press menu. Android only gives these to the default home app.
     */
    fun shortcuts(app: AppEntry): List<ShortcutInfo> = runCatching {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val q = LauncherApps.ShortcutQuery()
            .setPackage(app.component.packageName)
            .setActivity(app.component)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
        launcherApps.getShortcuts(q, app.user).orEmpty()
            .filter { it.isEnabled }
            .sortedWith(compareBy<ShortcutInfo>({ !it.isDeclaredInManifest }, { it.rank }))
            .take(4)
    }.getOrDefault(emptyList())

    fun startShortcut(s: ShortcutInfo) {
        launcherApps.startShortcut(s, null, null)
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

    /** What Enclave can see, for the Work profile settings page. */
    fun describeProfiles(): List<String> = launcherApps.profiles.map { user ->
        val kind = kindOf(user)
        val type = if (Build.VERSION.SDK_INT >= 35) runCatching { launcherApps.getLauncherUserInfo(user)?.userType }.getOrNull() else null
        val apps = runCatching { launcherApps.getActivityList(null, user).size }.getOrDefault(0)
        val paused = userManager.isQuietModeEnabled(user)
        buildString {
            append(kind.name.lowercase().replaceFirstChar { it.uppercase() })
            append(" · ").append(if (paused) "paused" else "on")
            append(" · ").append(apps).append(" apps")
            if (type != null) append(" · ").append(type.substringAfterLast('.'))
        }
    }

    private fun kindOf(user: UserHandle): ProfileKind {
        if (user == me) return ProfileKind.PERSONAL
        if (Build.VERSION.SDK_INT >= 35) {
            val type = runCatching { launcherApps.getLauncherUserInfo(user)?.userType }.getOrNull()
            return when (type) {
                UserManager.USER_TYPE_PROFILE_MANAGED -> ProfileKind.WORK
                // Private space and clone profiles aren't work profiles.
                UserManager.USER_TYPE_PROFILE_PRIVATE, UserManager.USER_TYPE_PROFILE_CLONE -> ProfileKind.OTHER
                // Unknown or not reported: treat like before Android 15.
                else -> ProfileKind.WORK
            }
        }
        // Before Android 15 the only extra profile a launcher normally sees is the work profile.
        return ProfileKind.WORK
    }
}
