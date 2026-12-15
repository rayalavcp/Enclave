package io.github.rayalavcp.enclave.update

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/** Hears back from Android's package installer (not exported: only our own PendingIntent reaches it). */
class InstallResultReceiver : BroadcastReceiver() {
    @SuppressLint("UnsafeIntentLaunch") // the confirm screen comes from the system installer, via our own explicit PendingIntent
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                              else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                if (confirm == null) {
                    Updater.report(UpdateState.Failed("Android didn't show the install screen", canRetryWithInstaller = true)); return
                }
                // Opened by the activity: Android blocks screens started from a receiver in the background.
                Updater.report(UpdateState.Confirm(confirm))
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.report(UpdateState.Idle) // Android restarts Enclave on the new version
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.report(UpdateState.Failed("Update cancelled", canRetryWithInstaller = true))
            else -> {
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)?.take(200)
                Updater.report(UpdateState.Failed("Install failed ($status)" + (detail?.let { ": $it" } ?: ""), canRetryWithInstaller = true))
            }
        }
    }
}
