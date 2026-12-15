package io.github.rayalavcp.enclave.data

import android.content.Context
import android.content.Intent

/**
 * Samsung Secure Folder shortcut.
 *
 * Secure Folder runs in a separate Knox user, and Samsung publishes no API that lets a
 * third-party launcher list or launch the apps inside it. What a launcher *can* do is
 * open the Secure Folder app itself, which then asks for its own PIN/biometric.
 * Used only when the phone hides Secure Folder from the normal app list.
 */
object SecureFolder {
    const val PACKAGE = "com.samsung.knox.securefolder"

    fun launchIntent(context: Context): Intent? =
        context.packageManager.getLaunchIntentForPackage(PACKAGE)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
