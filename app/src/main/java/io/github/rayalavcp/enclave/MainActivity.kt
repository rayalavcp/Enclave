package io.github.rayalavcp.enclave

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.fragment.app.FragmentActivity
import io.github.rayalavcp.enclave.security.WorkLock
import io.github.rayalavcp.enclave.ui.HomeScreen
import io.github.rayalavcp.enclave.ui.LauncherViewModel

// FragmentActivity (not ComponentActivity) because BiometricPrompt needs it.
class MainActivity : FragmentActivity() {
    private val vm: LauncherViewModel by viewModels()
    private lateinit var workLock: WorkLock

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        workLock = WorkLock(this)
        setContent {
            BackHandler { /* Home screen: ignore back. */ }
            MaterialTheme(colorScheme = darkColorScheme()) { HomeScreen(vm, workLock) }
        }
    }

    override fun onStart() {
        super.onStart()
        workLock.onLauncherStarted()
    }

    override fun onResume() {
        super.onResume()
        vm.refresh()
    }

    override fun onStop() {
        super.onStop()
        workLock.onLauncherStopped()
    }
}
