package io.github.rayalavcp.enclave.gestures

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

/**
 * Lets "double-tap to lock" turn the screen off. Android only allows this through an
 * accessibility service. This one asks for nothing else: it receives no events, can't
 * read the screen, and only ever performs the "lock screen" action when you double-tap
 * Enclave's home screen.
 */
class LockService : AccessibilityService() {
    override fun onServiceConnected() { instance = WeakReference(this) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onUnbind(intent: Intent?): Boolean {
        instance = WeakReference(null)
        return super.onUnbind(intent)
    }

    companion object {
        private var instance = WeakReference<LockService>(null)

        /** True if the user has turned the service on in Accessibility settings. */
        fun isEnabled(context: Context): Boolean {
            val me = ComponentName(context, LockService::class.java)
            val list = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            return list.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        /** Locks the phone. False if the service isn't on. */
        fun lock(): Boolean = instance.get()?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) ?: false
    }
}
