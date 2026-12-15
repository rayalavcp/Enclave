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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    onOpenSettings: (SettingsPage) -> Unit,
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
    var menuOpen by remember { mutableStateOf(false) }

    // Home button: close the drawer and the menu.
    LaunchedEffect(homeSignal) { drawerOpen = false; menuOpen = false; query = "" }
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
        onLongPress = { menuOpen = true },
        widgetArea = {
            BuiltInWidgets(settings, weatherMessage, onWeatherTap = { vm.refreshWeather(force = true) }, onAllowCalendar = onAllowCalendar)
            settings.appWidgetIds.forEach { id -> AppWidgetSlot(widgets, id) }
        },
    )

    if (menuOpen) HomeMenu(onDismiss = { menuOpen = false }) { item ->
        menuOpen = false
        when (item) {
            HomeMenuItem.DRIVE -> onOpenDrive()
            HomeMenuItem.PHONE -> context.startActivity(Intent(AndroidSettings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            else -> onOpenSettings(item.page)
        }
    }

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
    onLongPress: () -> Unit,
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
    // Long-press anywhere empty → the menu with settings, wallpaper, widgets, drive mode.
    val longPress = Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { onLongPress() }) }

    Column(
        Modifier.fillMaxSize().then(gestures).then(longPress).systemBarsPadding().padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        if (settings.showClock) Clock(Modifier.fillMaxWidth(), onLongClick = onLongPress)
        Spacer(Modifier.height(8.dp))
        Column(content = widgetArea)

        if (settings.quickBarPosition == QuickBarPosition.TOP) QuickBar(quickApps, actions, Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(16.dp))

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.Bottom) {
            if (homeApps.isEmpty()) item {
                Text(
                    "Swipe up for all apps.\nLong-press an app there → Add to home.",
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

        Spacer(Modifier.height(12.dp))
    }
}

enum class HomeMenuItem(val label: String, val page: SettingsPage) {
    WALLPAPER("Wallpaper", SettingsPage.WALLPAPER), WIDGETS("Widgets", SettingsPage.WIDGETS),
    HOME("Home screen", SettingsPage.HOME), DRIVE("Drive mode", SettingsPage.MAIN),
    PHONE("Phone settings", SettingsPage.MAIN), SETTINGS("Settings", SettingsPage.MAIN),
}

/** The sheet that slides up when you long-press the home screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeMenu(onDismiss: () -> Unit, onPick: (HomeMenuItem) -> Unit) {
    val palette = LocalPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panel, contentColor = palette.text) {
        HomeMenuContent(onPick)
    }
}

/** The menu's tiles, kept stateless so previews can render them. */
@Composable
internal fun HomeMenuContent(onPick: (HomeMenuItem) -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
        HomeMenuItem.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { item ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable { onPick(item) }.padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(palette.text.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                            Icon(item.icon(), contentDescription = null, tint = palette.text, modifier = Modifier.size(24.dp))
                        }
                        Text(item.label, fontSize = 13.sp, color = palette.dim, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
}

private fun HomeMenuItem.icon(): ImageVector = when (this) {
    HomeMenuItem.WALLPAPER -> EnclaveIcons.PartlyCloudy
    HomeMenuItem.WIDGETS -> Icons.Outlined.DateRange
    HomeMenuItem.HOME -> Icons.Outlined.Home
    HomeMenuItem.DRIVE -> EnclaveIcons.Car
    HomeMenuItem.PHONE -> Icons.Outlined.Settings
    HomeMenuItem.SETTINGS -> EnclaveIcons.Tune
}
