package io.github.rayalavcp.enclave.ui

import android.content.ComponentName
import android.os.Process
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.Profile
import io.github.rayalavcp.enclave.data.ProfileKind
import org.junit.Rule
import org.junit.Test

/**
 * Renders the real home screen with sample apps (no phone needed).
 * Run: ./gradlew recordPaparazziDebug  → images in app/src/test/snapshots/images
 * The gradient stands in for the phone's wallpaper.
 */
class HomeScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, showSystemUi = false)

    private val user = Process.myUserHandle()

    private fun app(label: String, kind: ProfileKind) =
        AppEntry(label, ComponentName("sample.${label.lowercase()}", "Main"), user, kind)

    private val personal = listOf("Calculator", "Camera", "Chrome", "Clock", "Contacts", "Gallery",
        "Gmail", "Maps", "Messages", "Phone", "Play Store", "Settings", "Spotify", "YouTube")
        .map { app(it, ProfileKind.PERSONAL) }
    private val work = listOf("Calendar", "Chrome", "Drive", "Gmail", "Outlook", "Slack", "Teams")
        .map { app(it, ProfileKind.WORK) }

    private fun state(workPaused: Boolean = false) = LauncherState(
        apps = personal + if (workPaused) emptyList() else work,
        profiles = listOf(
            Profile(user, ProfileKind.PERSONAL, paused = false),
            Profile(user, ProfileKind.WORK, paused = workPaused),
        ),
        secureFolderAvailable = true,
    )

    @Composable
    private fun Frame(tab: Tab, workUnlocked: Boolean, workPaused: Boolean = false) {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF1B2A3A), Color(0xFF0E1116)))
            )) {
                HomeContent(
                    state = state(workPaused), tab = tab, workUnlocked = workUnlocked, query = "",
                    onQueryChange = {}, onSelectTab = {}, onSetWorkPaused = { _, _ -> },
                    onOpenSecureFolder = {}, onLaunch = {}, onAppInfo = {},
                )
            }
        }
    }

    @Test fun personalTab() = paparazzi.snapshot { Frame(Tab.PERSONAL, workUnlocked = false) }
    @Test fun workTabUnlocked() = paparazzi.snapshot { Frame(Tab.WORK, workUnlocked = true) }
    @Test fun workTabPaused() = paparazzi.snapshot { Frame(Tab.WORK, workUnlocked = true, workPaused = true) }
}
