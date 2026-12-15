package io.github.rayalavcp.enclave

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.rayalavcp.enclave.security.WorkLock
import io.github.rayalavcp.enclave.ui.HomeScreen
import io.github.rayalavcp.enclave.ui.HostedWidget
import io.github.rayalavcp.enclave.ui.LauncherViewModel
import io.github.rayalavcp.enclave.ui.SettingsScreen
import io.github.rayalavcp.enclave.ui.WidgetPicker
import io.github.rayalavcp.enclave.ui.theme.EnclaveTheme
import io.github.rayalavcp.enclave.ui.theme.Palettes
import io.github.rayalavcp.enclave.wallpaper.CalmWallpapers
import io.github.rayalavcp.enclave.widgets.AppWidgetController
import kotlinx.coroutines.launch

private enum class Screen { HOME, SETTINGS, WIDGET_PICKER }

// FragmentActivity (not ComponentActivity) because BiometricPrompt needs it.
class MainActivity : FragmentActivity() {
    private val vm: LauncherViewModel by viewModels()
    private lateinit var workLock: WorkLock
    private lateinit var widgets: AppWidgetController
    private var screen by mutableStateOf(Screen.HOME)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        workLock = WorkLock(this)
        widgets = AppWidgetController(this, vm.prefs)

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val palette = Palettes.byId(settings.themeId)

            // Dark status-bar icons on light themes.
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !palette.lightText
                    isAppearanceLightNavigationBars = !palette.lightText
                }
            }

            EnclaveTheme(palette) {
                BackHandler { screen = if (screen == Screen.WIDGET_PICKER) Screen.SETTINGS else Screen.HOME }

                when (screen) {
                    Screen.HOME -> HomeScreen(vm, workLock, widgets, onOpenSettings = { screen = Screen.SETTINGS })
                    Screen.SETTINGS -> SettingsScreen(
                        settings = settings,
                        hostedWidgets = settings.appWidgetIds.map { HostedWidget(it, widgets.label(it)) },
                        onTheme = vm.prefs::setTheme,
                        onWallpaper = { w, lockToo ->
                            lifecycleScope.launch {
                                val ok = runCatching { CalmWallpapers.apply(this@MainActivity, w, lockToo) }.isSuccess
                                if (ok) vm.prefs.setTheme(w.themeId)
                                Toast.makeText(this@MainActivity,
                                    if (ok) "Wallpaper set" else "Couldn't set the wallpaper", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onBuiltInWidget = vm.prefs::setBuiltInWidget,
                        onNote = vm.prefs::setNote,
                        onAddAppWidget = { screen = Screen.WIDGET_PICKER },
                        onRemoveAppWidget = widgets::remove,
                        onClose = { screen = Screen.HOME },
                    )
                    Screen.WIDGET_PICKER -> {
                        val choices = remember { widgets.choices() }
                        WidgetPicker(
                            choices = choices,
                            onPick = { screen = Screen.HOME; widgets.add(it.info) },
                            onClose = { screen = Screen.SETTINGS },
                        )
                    }
                }
            }
        }
    }

    // Pressing Home while Settings is open goes back to the home screen.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        screen = Screen.HOME
    }

    override fun onStart() {
        super.onStart()
        workLock.onLauncherStarted()
        widgets.startListening()
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    override fun onStop() {
        super.onStop()
        workLock.onLauncherStopped()
        widgets.stopListening()
    }

    @Deprecated("Widget setup screens still report back through onActivityResult.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (!widgets.onActivityResult(requestCode, resultCode)) {
            @Suppress("DEPRECATION")
            super.onActivityResult(requestCode, resultCode, data)
        }
    }
}
