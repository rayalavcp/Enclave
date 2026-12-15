package io.github.rayalavcp.enclave.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.LauncherPrefs
import io.github.rayalavcp.enclave.data.Profile
import io.github.rayalavcp.enclave.data.ProfileKind
import io.github.rayalavcp.enclave.security.WorkLock
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
import io.github.rayalavcp.enclave.widgets.AppWidgetController
import io.github.rayalavcp.enclave.widgets.AppWidgetSlot
import io.github.rayalavcp.enclave.widgets.BuiltInWidgets

internal enum class Tab(val label: String) { PERSONAL("Personal"), WORK("Work") }

@Composable
fun HomeScreen(
    vm: LauncherViewModel,
    workLock: WorkLock,
    widgets: AppWidgetController,
    onOpenSettings: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(Tab.PERSONAL) }

    // Coming back after the relock timeout: leave the Work tab.
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (tab == Tab.WORK && !workLock.isUnlocked) tab = Tab.PERSONAL
    }

    /** Runs [action] once the fingerprint check passes (at once if already unlocked). */
    fun withWorkUnlocked(action: () -> Unit) {
        workLock.authenticate { result ->
            when (result) {
                WorkLock.Result.Success -> action()
                WorkLock.Result.Cancelled -> Unit
                is WorkLock.Result.Unavailable -> Toast.makeText(context, result.reason, Toast.LENGTH_LONG).show()
                is WorkLock.Result.Error -> Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun selectTab(t: Tab) {
        if (t == Tab.WORK) withWorkUnlocked { tab = Tab.WORK } else tab = t
    }

    // Work apps in the quick bar also need the fingerprint while Work is locked.
    fun launch(app: AppEntry) {
        if (app.profileKind == ProfileKind.WORK) withWorkUnlocked { vm.launch(app) } else vm.launch(app)
    }

    fun toggleQuickBar(app: AppEntry) {
        if (!vm.toggleQuickBar(app)) {
            Toast.makeText(context, "Quick bar is full (${LauncherPrefs.QUICK_BAR_MAX} apps)", Toast.LENGTH_SHORT).show()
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
        onLaunch = ::launch,
        onAppInfo = vm::appInfo,
        onToggleQuickBar = ::toggleQuickBar,
        onOpenSettings = onOpenSettings,
        widgetArea = {
            BuiltInWidgets(settings.builtInWidgets, settings.note)
            settings.appWidgetIds.forEach { id -> AppWidgetSlot(widgets, id) }
        },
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
    onToggleQuickBar: (AppEntry) -> Unit,
    onOpenSettings: () -> Unit,
    widgetArea: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalPalette.current
    val workProfile = state.profiles.firstOrNull { it.kind == ProfileKind.WORK }
    val quickKeys = state.quickBar.map { it.app.key }.toSet()
    val visible = state.apps
        .filter { if (tab == Tab.WORK) it.profileKind == ProfileKind.WORK else it.profileKind != ProfileKind.WORK }
        .filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }

    // Swipe left → Work (asks for the fingerprint), swipe right → Personal.
    val swipeThreshold = with(LocalDensity.current) { 80.dp.toPx() }
    val swipe = if (workProfile == null) Modifier else Modifier.pointerInput(tab) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                when {
                    total < -swipeThreshold && tab == Tab.PERSONAL -> onSelectTab(Tab.WORK)
                    total > swipeThreshold && tab == Tab.WORK -> onSelectTab(Tab.PERSONAL)
                }
            },
        ) { _, dx -> total += dx }
    }

    Column(
        Modifier.fillMaxSize().then(swipe).systemBarsPadding().imePadding().padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.Top) {
            Clock(Modifier.weight(1f), onLongClick = onOpenSettings)
            TextButton(onClick = onOpenSettings) { Text("⋯", color = palette.dim, fontSize = 24.sp) }
        }
        Spacer(Modifier.height(8.dp))
        Column(content = widgetArea)
        Spacer(Modifier.height(16.dp))

        // Profile tabs: only shown when a work profile exists.
        if (workProfile != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tab.entries.forEach { t ->
                    TextButton(onClick = { onSelectTab(t) }) {
                        Text(
                            if (t == Tab.WORK && !workUnlocked) "🔒 ${t.label}" else t.label,
                            color = if (tab == t) palette.text else palette.faint,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (tab == Tab.WORK) {
                    Text("Work apps", color = palette.dim, fontSize = 13.sp)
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
                fontSize = 22.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                    .clickable { onOpenSecureFolder() },
            )
        }

        if (tab == Tab.WORK && workProfile?.paused == true) {
            Text("Work profile is paused.", color = palette.dim, modifier = Modifier.padding(vertical = 16.dp))
        }

        LazyColumn(Modifier.weight(1f)) {
            items(visible, key = { it.key }) { app ->
                AppRow(app, inQuickBar = app.key in quickKeys, onLaunch, onAppInfo, onToggleQuickBar)
            }
        }

        QuickBar(state.quickBar, onLaunch = onLaunch, onRemove = onToggleQuickBar)

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { visible.firstOrNull()?.let(onLaunch); onQueryChange("") }),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    app: AppEntry,
    inQuickBar: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onToggleQuickBar: (AppEntry) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Text(
            text = app.label,
            fontSize = 22.sp,
            modifier = Modifier.fillMaxWidth()
                .combinedClickable(onClick = { onLaunch(app) }, onLongClick = { menu = true })
                .padding(vertical = 10.dp),
        )
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(if (inQuickBar) "Remove from quick bar" else "Add to quick bar") },
                onClick = { menu = false; onToggleQuickBar(app) },
            )
            DropdownMenuItem(text = { Text("App info") }, onClick = { menu = false; onAppInfo(app) })
        }
    }
}
