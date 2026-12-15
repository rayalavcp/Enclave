package io.github.rayalavcp.enclave.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rayalavcp.enclave.data.Align
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.LauncherPrefs
import io.github.rayalavcp.enclave.data.ProfileKind
import io.github.rayalavcp.enclave.data.QuickBarPosition
import io.github.rayalavcp.enclave.data.Settings
import io.github.rayalavcp.enclave.icons.CustomIcons
import io.github.rayalavcp.enclave.security.WorkLock
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
import io.github.rayalavcp.enclave.widgets.AppWidgetController
import io.github.rayalavcp.enclave.widgets.AppWidgetSlot
import io.github.rayalavcp.enclave.widgets.BuiltInWidgets

/** Home screen plus the All apps drawer, with the fingerprint rules for Work. */
@Composable
fun HomeRoute(
    vm: LauncherViewModel,
    workLock: WorkLock,
    widgets: AppWidgetController,
    customIcons: CustomIcons,
    homeSignal: Int,
    onOpenSettings: () -> Unit,
    onOpenDrive: () -> Unit,
    onAllowCalendar: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val weatherMessage by vm.weatherMessage.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val prefs = vm.prefs
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var tab by remember { mutableStateOf(Tab.PERSONAL) }
    var query by remember { mutableStateOf("") }

    // Home button: close the drawer.
    LaunchedEffect(homeSignal) { drawerOpen = false; query = "" }
    // Back after the relock timeout: leave Work.
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (tab == Tab.WORK && !workLock.isUnlocked) tab = Tab.PERSONAL
    }
    BackHandler(enabled = drawerOpen) { drawerOpen = false; query = "" }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    /** Runs [action] once the fingerprint check passes (at once if already unlocked). */
    fun withWorkUnlocked(action: () -> Unit) = workLock.authenticate { r ->
        when (r) {
            WorkLock.Result.Success -> action()
            WorkLock.Result.Cancelled -> Unit
            is WorkLock.Result.Unavailable -> Toast.makeText(context, r.reason, Toast.LENGTH_LONG).show()
            is WorkLock.Result.Error -> toast(r.message)
        }
    }

    fun selectTab(t: Tab) { if (t == Tab.WORK) withWorkUnlocked { tab = Tab.WORK } else tab = t }

    val actions = AppActions(
        launch = { app ->
            val go = { vm.launch(app); drawerOpen = false; query = "" }
            if (app.profileKind == ProfileKind.WORK) withWorkUnlocked(go) else go()
        },
        info = vm::appInfo,
        toggleHome = { prefs.toggleHomeApp(it.key) },
        moveHome = { app, by -> prefs.moveHomeApp(app.key, by) },
        toggleQuickBar = { if (!prefs.toggleQuickBar(it.key)) toast("Quick bar is full (${LauncherPrefs.QUICK_BAR_MAX} apps)") },
        toggleDrive = { if (!prefs.toggleDriveApp(it.key)) toast("Drive mode is full (${LauncherPrefs.DRIVE_MAX} apps)") },
        pickIcon = { customIcons.pick(it.key) },
        resetIcon = { customIcons.reset(it.key) },
        isHome = { it.key in settings.homeApps },
        isQuick = { it.key in settings.quickBar },
        isDrive = { it.key in settings.driveApps },
        hasCustomIcon = { it.key in settings.customIcons },
    )

    HomeContent(
        state = state,
        settings = settings,
        actions = actions,
        onOpenDrawer = { drawerOpen = true },
        onOpenWork = { withWorkUnlocked { tab = Tab.WORK; drawerOpen = true } },
        onOpenSettings = onOpenSettings,
        onOpenPhoneSettings = {
            context.startActivity(Intent(AndroidSettings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        },
        onOpenDrive = onOpenDrive,
        widgetArea = {
            BuiltInWidgets(settings, weatherMessage, onWeatherTap = { vm.refreshWeather(force = true) }, onAllowCalendar = onAllowCalendar)
            settings.appWidgetIds.forEach { id -> AppWidgetSlot(widgets, id) }
        },
    )

    AnimatedVisibility(
        visible = drawerOpen,
        enter = slideInVertically { it / 3 } + fadeIn(),
        exit = slideOutVertically { it / 3 } + fadeOut(),
    ) {
        DrawerContent(
            state = state, settings = settings, tab = tab, workUnlocked = workLock.isUnlocked,
            query = query, onQueryChange = { query = it }, onSelectTab = ::selectTab,
            onSetWorkPaused = vm::setPaused, actions = actions,
            onClose = { drawerOpen = false; query = "" },
        )
    }
}

/**
 * Stateless home screen: clock, widgets, the apps chosen for home, quick bar, All apps.
 * Kept separate so it can be rendered in screenshot tests.
 */
@Composable
internal fun HomeContent(
    state: LauncherState,
    settings: Settings,
    actions: AppActions,
    onOpenDrawer: () -> Unit,
    onOpenWork: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPhoneSettings: () -> Unit,
    onOpenDrive: () -> Unit,
    widgetArea: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalPalette.current
    val homeApps = state.resolve(settings.homeApps)
    val quickApps = state.resolve(settings.quickBar)
    val hasWork = state.profiles.any { it.kind == ProfileKind.WORK }

    // Swipe up → All apps. Swipe left → Work apps (asks for the fingerprint).
    val threshold = with(LocalDensity.current) { 80.dp.toPx() }
    val gestures = Modifier.pointerInput(hasWork) {
        var dx = 0f
        var dy = 0f
        detectDragGestures(
            onDragStart = { dx = 0f; dy = 0f },
            onDragEnd = {
                when {
                    -dy > threshold && -dy > kotlin.math.abs(dx) -> onOpenDrawer()
                    hasWork && -dx > threshold && -dx > kotlin.math.abs(dy) -> onOpenWork()
                }
            },
        ) { _, drag -> dx += drag.x; dy += drag.y }
    }

    Column(
        Modifier.fillMaxSize().then(gestures).systemBarsPadding().padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.Top) {
            if (settings.showClock) Clock(Modifier.weight(1f), onLongClick = onOpenSettings)
            else Spacer(Modifier.weight(1f))
            TopButton(EnclaveIcons.Car, "Drive mode", onOpenDrive)
            TopButton(Icons.Outlined.Settings, "Phone settings", onOpenPhoneSettings)
            TopButton(EnclaveIcons.Tune, "Enclave settings", onOpenSettings)
        }
        Spacer(Modifier.height(8.dp))
        Column(content = widgetArea)

        if (settings.quickBarPosition == QuickBarPosition.TOP) QuickBar(quickApps, actions, Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(16.dp))

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.Bottom) {
            if (homeApps.isEmpty()) item {
                Text(
                    "Your home screen is empty.\nOpen All apps, long-press an app and choose Add to home.",
                    color = palette.dim, fontSize = 15.sp, lineHeight = 22.sp,
                    textAlign = when (settings.alignment) { Align.START -> TextAlign.Start; Align.CENTER -> TextAlign.Center; Align.END -> TextAlign.End },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                )
            }
            items(homeApps, key = { it.key }) { app ->
                AppRow(app, actions, settings.iconPosition, settings.alignment, onHome = true)
            }
        }

        if (settings.quickBarPosition == QuickBarPosition.BOTTOM) QuickBar(quickApps, actions)

        // All apps handle (also: swipe up).
        Column(
            Modifier.fillMaxWidth().clickable(onClick = onOpenDrawer).padding(top = 4.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = null, tint = palette.dim)
            Text("All apps", color = palette.dim, fontSize = 13.sp)
        }
    }
}

@Composable
private fun TopButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = label, tint = LocalPalette.current.dim) }
}
