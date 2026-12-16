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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import io.github.rayalavcp.enclave.data.HomeStyle
import io.github.rayalavcp.enclave.data.SwipeDown
import io.github.rayalavcp.enclave.data.SwipeRight
import io.github.rayalavcp.enclave.data.DoubleTap
import io.github.rayalavcp.enclave.gestures.LockService
import io.github.rayalavcp.enclave.search.Search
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
    var searchFocus by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<AppEntry?>(null) }

    // Home button: close the drawer and the menu.
    LaunchedEffect(homeSignal) { drawerOpen = false; menuOpen = false; query = "" }
    // The moment Work locks again (after leaving Enclave), never show the Work list.
    LaunchedEffect(workLock.isUnlocked) { if (!workLock.isUnlocked && tab == Tab.WORK) tab = Tab.PERSONAL }
    val shownTab = if (tab == Tab.WORK && !workLock.isUnlocked) Tab.PERSONAL else tab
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
            val go = {
                if (!vm.launch(app)) toast("Couldn't open ${app.label}")
                drawerOpen = false; query = ""
            }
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
        toggleHidden = { prefs.setHidden(it.key, it.key !in settings.hiddenApps) },
        isHidden = { it.key in settings.hiddenApps },
        rename = { renaming = it },
        shortcuts = vm::shortcuts,
        openShortcut = { app, sc ->
            val go = {
                if (!vm.openShortcut(sc)) toast("Couldn't open that shortcut")
                drawerOpen = false; query = ""
            }
            if (app.profileKind == ProfileKind.WORK) withWorkUnlocked(go) else go()
        },
    )

    HomeContent(
        state = state,
        settings = settings,
        actions = actions,
        onOpenDrawer = { searchFocus = settings.drawerKeyboard; drawerOpen = true },
        onOpenWork = { withWorkUnlocked { tab = Tab.WORK; drawerOpen = true } },
        onLongPress = { menuOpen = true },
        onSwipeDown = {
            when (settings.swipeDown) {
                SwipeDown.NOTIFICATIONS -> if (!SystemShade.expand(context)) toast("This phone doesn't let launchers open notifications")
                SwipeDown.SEARCH -> { searchFocus = true; drawerOpen = true }
                SwipeDown.NONE -> Unit
            }
        },
        onNoWork = { toast("No work profile found. See Settings → Work profile.") },
        onSwipeRight = {
            when (settings.swipeRight) {
                SwipeRight.APP -> settings.swipeRightApp?.let { key -> state.apps.firstOrNull { it.key == key } }
                    ?.let(actions.launch) ?: toast("Choose the app in Settings → Gestures & feel")
                SwipeRight.DRIVE -> onOpenDrive()
                SwipeRight.NONE -> Unit
            }
        },
        onDoubleTap = if (settings.doubleTap == DoubleTap.LOCK) ({
            if (!LockService.lock()) toast("Turn on “Enclave: double-tap to lock” in Settings → Gestures & feel")
        }) else null,
        widgetArea = {
            BuiltInWidgets(settings, weatherMessage, onWeatherTap = { vm.refreshWeather(force = true) }, onAllowCalendar = onAllowCalendar)
            settings.appWidgetIds.forEach { id -> AppWidgetSlot(widgets, id) }
        },
    )

    if (menuOpen) HomeMenu(onDismiss = { menuOpen = false }) { item ->
        menuOpen = false
        when (item) {
            HomeMenuItem.DRIVE -> onOpenDrive()
            HomeMenuItem.PHONE -> runCatching { context.startActivity(Intent(AndroidSettings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            else -> onOpenSettings(item.page)
        }
    }

    AnimatedVisibility(
        visible = drawerOpen,
        enter = slideInVertically { it / 3 } + fadeIn(),
        exit = slideOutVertically { it / 3 } + fadeOut(),
    ) {
        DrawerContent(
            state = state, settings = settings, tab = shownTab, workUnlocked = workLock.isUnlocked,
            query = query, onQueryChange = { query = it }, onSelectTab = ::selectTab,
            onSetWorkPaused = { p, paused -> if (!vm.setPaused(p, paused)) toast("Android didn't allow that just now. Try again in a moment.") },
            actions = actions, focusSearch = searchFocus,
            onClose = { drawerOpen = false; query = "" },
            onWebSearch = { q ->
                drawerOpen = false; query = ""
                if (!Search.web(context, q)) toast("No browser found")
            },
            onStoreSearch = { q ->
                drawerOpen = false; query = ""
                Search.store(context, q)
            },
            onCopy = { text -> Search.copy(context, text); toast("Copied $text") },
        )
    }

    renaming?.let { app ->
        val original = vm.originalLabel(app)
        var name by remember(app.key) { mutableStateOf(app.label) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, singleLine = true,
                    supportingText = { if (original != null && original != name) Text("Original: $original") })
            },
            confirmButton = { TextButton(onClick = { prefs.setCustomLabel(app.key, name.takeIf { it != original }); renaming = null }) { Text("Save") } },
            dismissButton = {
                Row {
                    if (app.key in settings.customLabels) TextButton(onClick = { prefs.setCustomLabel(app.key, null); renaming = null }) { Text("Reset") }
                    TextButton(onClick = { renaming = null }) { Text("Cancel") }
                }
            },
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
    onSwipeDown: () -> Unit = {},
    onNoWork: () -> Unit = {},
    onSwipeRight: () -> Unit = {},
    onDoubleTap: (() -> Unit)? = null,
    widgetArea: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalPalette.current
    val homeApps = state.resolve(settings.homeApps)
    val quickApps = state.resolve(settings.quickBar)
    val hasWork = state.profiles.any { it.kind == ProfileKind.WORK }

    // Swipe up → All apps. Swipe down → notifications / search. Swipe left → Work apps (asks for the fingerprint).
    val threshold = with(LocalDensity.current) { 80.dp.toPx() }
    val openDrawer by rememberUpdatedState(onOpenDrawer)
    val swipeDown by rememberUpdatedState(onSwipeDown)
    val swipeRight by rememberUpdatedState(onSwipeRight)
    val openWork by rememberUpdatedState(onOpenWork)
    val noWork by rememberUpdatedState(onNoWork)
    val gestures = Modifier.pointerInput(hasWork) {
        var dx = 0f
        var dy = 0f
        detectDragGestures(
            onDragStart = { dx = 0f; dy = 0f },
            onDragEnd = {
                when {
                    -dy > threshold && -dy > kotlin.math.abs(dx) -> openDrawer()
                    dy > threshold && dy > kotlin.math.abs(dx) -> swipeDown()
                    -dx > threshold && -dx > kotlin.math.abs(dy) -> if (hasWork) openWork() else noWork()
                    dx > threshold && dx > kotlin.math.abs(dy) -> swipeRight()
                }
            },
        ) { _, drag -> dx += drag.x; dy += drag.y }
    }
    // The same swipes when they start on the app list: whatever the list doesn't scroll itself.
    val overscroll = remember(threshold) {
        object : NestedScrollConnection {
            var total = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) total += available.y
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                val t = total
                total = 0f
                if (t < -threshold) openDrawer() else if (t > threshold) swipeDown()
                return Velocity.Zero
            }
        }
    }
    // Long-press anywhere empty → the menu with settings, wallpaper, widgets, drive mode.
    // Double-tap (if turned on) → lock the screen.
    val longPress = Modifier.pointerInput(onDoubleTap != null) {
        detectTapGestures(onLongPress = { onLongPress() }, onDoubleTap = onDoubleTap?.let { f -> { f() } })
    }

    Column(
        Modifier.fillMaxSize().then(gestures).then(longPress).nestedScroll(overscroll).systemBarsPadding().padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        if (settings.showClock) Clock(Modifier.fillMaxWidth(), showDate = settings.showDate, onLongClick = onLongPress)
        Spacer(Modifier.height(8.dp))
        Column(content = widgetArea)

        if (settings.quickBarPosition == QuickBarPosition.TOP) QuickBar(quickApps, actions, Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(16.dp))

        Box(Modifier.weight(1f)) {
            if (homeApps.isEmpty()) {
                Text(
                    "Swipe up for all apps.\nLong-press an app there → Add to home.",
                    color = palette.dim, fontSize = 15.sp, lineHeight = 22.sp,
                    textAlign = when (settings.alignment) { Align.START -> TextAlign.Start; Align.CENTER -> TextAlign.Center; Align.END -> TextAlign.End },
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomStart).padding(vertical = 12.dp),
                )
            } else when (settings.homeStyle) {
                HomeStyle.LIST -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                    items(homeApps, key = { it.key }) { app -> AppRow(app, actions, settings.iconPosition, settings.alignment, onHome = true) }
                }
                HomeStyle.WHEEL -> WheelList(homeApps, settings, actions)
                HomeStyle.GRID -> LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                    items(homeApps, key = { it.key }) { app -> AppTile(app, actions, onHome = true) }
                }
            }
        }

        if (settings.quickBarPosition == QuickBarPosition.BOTTOM) QuickBar(quickApps, actions)

        Spacer(Modifier.height(12.dp))
    }
}

/**
 * Home apps on a wheel: the app in the middle is large and bright, the ones above
 * and below shrink and fade as they move away. Scrolls and snaps to an app.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelList(apps: List<AppEntry>, settings: Settings, actions: AppActions) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = apps.size / 2)
    val originX = when (settings.alignment) { Align.START -> 0f; Align.CENTER -> 0.5f; Align.END -> 1f }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pad = (maxHeight / 2 - 26.dp).coerceAtLeast(0.dp)
        LazyColumn(
            Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(vertical = pad),
            flingBehavior = rememberSnapFlingBehavior(state),
        ) {
            itemsIndexed(apps, key = { _, a -> a.key }) { i, app ->
                AppRow(app, actions, settings.iconPosition, settings.alignment, onHome = true,
                    modifier = Modifier.graphicsLayer {
                        val info = state.layoutInfo
                        val item = info.visibleItemsInfo.firstOrNull { it.index == i } ?: return@graphicsLayer
                        val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                        val half = ((info.viewportEndOffset - info.viewportStartOffset) / 2f).coerceAtLeast(1f)
                        val d = (kotlin.math.abs(item.offset + item.size / 2f - center) / half).coerceIn(0f, 1f)
                        val sc = 1.25f - 0.55f * d
                        scaleX = sc; scaleY = sc
                        alpha = 1f - 0.75f * d
                        transformOrigin = TransformOrigin(originX, 0.5f)
                    })
            }
        }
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
