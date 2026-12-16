package io.github.rayalavcp.enclave.security

import android.os.Build
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Fingerprint (strong biometric) gate for the Work tab.
 *
 * - Android 11+: fingerprint, with the device PIN/pattern/password as a fallback.
 * - Android 10: fingerprint only (Android 10 can't combine strong biometrics with the
 *   device credential in one prompt).
 * - The tab stays unlocked while the launcher is in use, and locks again once the
 *   launcher has been in the background longer than [RELOCK_AFTER_MS].
 */
class WorkLock(private val activity: FragmentActivity) {

    sealed interface Result {
        data object Success : Result
        data object Cancelled : Result
        data class Unavailable(val reason: String) : Result
        data class Error(val message: String) : Result
    }

    private val authenticators =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        else BIOMETRIC_STRONG

    /** Compose state, so the UI redraws when the lock state changes. */
    var isUnlocked by mutableStateOf(false)
        private set
    private var backgroundedAt = 0L
    /** How long Work stays unlocked after leaving the launcher (from settings). */
    var relockAfterMs = RELOCK_AFTER_MS

    fun onLauncherStopped() {
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    fun onLauncherStarted() {
        if (isUnlocked && SystemClock.elapsedRealtime() - backgroundedAt >= relockAfterMs) {
            isUnlocked = false
        }
    }

    fun lock() { isUnlocked = false }

    fun authenticate(onResult: (Result) -> Unit) {
        if (isUnlocked) { onResult(Result.Success); return }

        when (BiometricManager.from(activity).canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> Unit
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                return onResult(Result.Unavailable("Add a fingerprint in Settings to open the Work tab."))
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                return onResult(Result.Unavailable("Fingerprint hardware isn't available."))
            else ->
                return onResult(Result.Unavailable("Fingerprint unlock isn't available on this device."))
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) {
                    isUnlocked = true
                    onResult(Result.Success)
                }

                override fun onAuthenticationError(code: Int, msg: CharSequence) {
                    val cancelled = code == BiometricPrompt.ERROR_USER_CANCELED ||
                        code == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        code == BiometricPrompt.ERROR_CANCELED
                    onResult(if (cancelled) Result.Cancelled else Result.Error(msg.toString()))
                }
                // onAuthenticationFailed (a wrong finger) is ignored: the prompt stays open.
            },
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock work apps")
            .setSubtitle("Use your fingerprint to open the Work tab")
            .setAllowedAuthenticators(authenticators)
            .apply { if (authenticators == BIOMETRIC_STRONG) setNegativeButtonText("Cancel") }
            .build()

        // Can throw if the screen is closing at that moment.
        runCatching { prompt.authenticate(info) }.onFailure { onResult(Result.Error("Couldn't show the fingerprint prompt")) }
    }

    companion object {
        const val RELOCK_AFTER_MS = 30_000L
    }
}
