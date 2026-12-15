package io.github.rayalavcp.enclave.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.Profile
import io.github.rayalavcp.enclave.data.ProfileKind
import io.github.rayalavcp.enclave.data.Settings
import io.github.rayalavcp.enclave.ui.theme.LocalPalette

internal enum class Tab(val label: String) { PERSONAL("Personal"), WORK("Work") }

/** All apps: search, Personal / Work tabs, and the full list. */
@Composable
internal fun DrawerContent(
    state: LauncherState,
    settings: Settings,
    tab: Tab,
    workUnlocked: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelectTab: (Tab) -> Unit,
    onSetWorkPaused: (Profile, Boolean) -> Unit,
    actions: AppActions,
    onClose: () -> Unit,
) {
    val palette = LocalPalette.current
    val workProfile = state.profiles.firstOrNull { it.kind == ProfileKind.WORK }
    val visible: List<AppEntry> = state.apps
        .filter { if (tab == Tab.WORK) it.profileKind == ProfileKind.WORK else it.profileKind != ProfileKind.WORK }
        .filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }

    // Swipe left → Work (asks for the fingerprint), swipe right → Personal.
    val threshold = with(LocalDensity.current) { 80.dp.toPx() }
    val swipe = if (workProfile == null) Modifier else Modifier.pointerInput(tab) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                if (total < -threshold && tab == Tab.PERSONAL) onSelectTab(Tab.WORK)
                if (total > threshold && tab == Tab.WORK) onSelectTab(Tab.PERSONAL)
            },
        ) { _, dx -> total += dx }
    }

    Column(
        Modifier.fillMaxSize().background(palette.panel).then(swipe)
            .systemBarsPadding().imePadding().padding(horizontal = 24.dp)
    ) {
        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search apps") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { visible.firstOrNull()?.let(actions.launch); onQueryChange("") }),
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "Close", tint = palette.dim) }
        }

        if (workProfile != null) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tab.entries.forEach { t ->
                    TextButton(onClick = { onSelectTab(t) }) {
                        if (t == Tab.WORK && !workUnlocked) {
                            Icon(Icons.Outlined.Lock, contentDescription = "Locked", tint = palette.faint, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(t.label, color = if (tab == t) palette.text else palette.faint)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (tab == Tab.WORK) {
                    Text("Work apps", color = palette.dim, fontSize = 13.sp)
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = !workProfile.paused, onCheckedChange = { on -> onSetWorkPaused(workProfile, !on) })
                }
            }
        }

        if (tab == Tab.WORK && workProfile?.paused == true) {
            Text("Work profile is paused.", color = palette.dim, modifier = Modifier.padding(vertical = 16.dp))
        }

        LazyColumn(Modifier.weight(1f).padding(top = 4.dp)) {
            items(visible, key = { it.key }) { app ->
                AppRow(app, actions, settings.iconPosition, settings.alignment, onHome = false, fontSize = 20)
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
