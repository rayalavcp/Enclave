package io.github.rayalavcp.enclave.ui

import android.annotation.SuppressLint
import android.content.Context

/** Pulls down the notification shade, the way many launchers do on swipe-down. */
object SystemShade {
    /**
     * Uses StatusBarManager.expandNotificationsPanel, which Android doesn't publish for
     * apps, so it's called by reflection. Returns false if the phone doesn't allow it.
     */
    @SuppressLint("WrongConstant", "PrivateApi")
    fun expand(context: Context): Boolean = runCatching {
        val service = context.getSystemService("statusbar") ?: return false
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(service)
        true
    }.getOrDefault(false)
}
