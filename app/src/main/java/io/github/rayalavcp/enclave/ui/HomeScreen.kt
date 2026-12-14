package io.github.rayalavcp.enclave.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rayalavcp.enclave.security.WorkLock
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.Profile
import io.github.rayalavcp.enclave.data.ProfileKind

internal enum class Tab(val label: String) { PERSONAL("Personal"), WORK("Work") }

@Composable
fun HomeScreen(vm: LauncherViewModel, workLock: WorkLock) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(Tab.PERSONAL) }

    // Coming back after the relock timeout: leave the Work tab.
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (tab == Tab.WORK && !workLock.isUnlocked) tab = Tab.PERSONAL
    }

    fun selectTab(t: Tab) {
        if (t != Tab.WORK) { tab = t; return }
        workLock.authenticate { result ->
            when (result) {
                WorkLock.Result.Success -> tab = Tab.WORK
                WorkLock.Result.Cancelled -> Unit
                is WorkLock.Result.Unavailable ->
                    Toast.makeText(context, result.reason, Toast.LENGTH_LONG).show()
                is WorkLock.Result.Error ->
                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    HomeContent(
        state = state,
        tab = tab,
        workUnlocked = workLock.isUnlocked,
        query = query,
        onQueryChange = { query = it },
        onSelectTab = ::selectTab,
        onSetWorkPaused = vm::setPaused,
        onOpenSecureFolder = { vm.openSecureFolder() },
        onLaunch = vm::launch,
        onAppInfo = vm::appInfo,
    )
}

/**
 * Stateless home screen: draws [state] and reports taps through callbacks.
 * Kept separate from [HomeScreen] so it can be rendered in screenshot tests.
 */
@Composable
internal fun HomeContent(
    state: LauncherState,
    tab: Tab,
    workUnlocked: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelectTab: (Tab) -> Unit,
    onSetWorkPaused: (Profile, Boolean) -> Unit,
    onOpenSecureFolder: () -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
) {
    val workProfile = state.profiles.firstOrNull { it.kind == ProfileKind.WORK }
    val visible = state.apps
        .filter { if (tab == Tab.WORK) it.profileKind == ProfileKind.WORK else it.profileKind != ProfileKind.WORK }
        .filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Clock()
        Spacer(Modifier.height(24.dp))

        // Profile tabs: only shown when a work profile exists.
        if (workProfile != null) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Tab.entries.forEach { t ->
                    TextButton(onClick = { onSelectTab(t) }) {
                        Text(
                            if (t == Tab.WORK && !workUnlocked) "🔒 ${t.label}" else t.label,
                            color = if (tab == t) Color.White else Color.White.copy(alpha = 0.5f),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (tab == Tab.WORK) {
                    Text("Work apps", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = !workProfile.paused,
                        onCheckedChange = { on -> onSetWorkPaused(workProfile, !on) },
                    )
                }
            }
        }

        // Samsung Secure Folder entry (only on devices that have it).
        if (state.secureFolderAvailable && tab == Tab.PERSONAL) {
            Text(
                "🔒 Secure Folder",
                color = Color.White,
                fontSize = 22.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                    .clickable { onOpenSecureFolder() },
            )
        }

        if (tab == Tab.WORK && workProfile?.paused == true) {
            Text("Work profile is paused.", color = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 16.dp))
        }

        LazyColumn(Modifier.weight(1f)) {
            items(visible, key = { it.key }) { app -> AppRow(app, onLaunch, onAppInfo) }
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { visible.firstOrNull()?.let(onLaunch); onQueryChange("") }),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(app: AppEntry, onLaunch: (AppEntry) -> Unit, onAppInfo: (AppEntry) -> Unit) {
    Text(
        text = app.label + if (app.profileKind == ProfileKind.WORK) "  ·work" else "",
        color = Color.White,
        fontSize = 22.sp,
        modifier = Modifier.fillMaxWidth()
            .combinedClickable(onClick = { onLaunch(app) }, onLongClick = { onAppInfo(app) })
            .padding(vertical = 10.dp),
    )
}
