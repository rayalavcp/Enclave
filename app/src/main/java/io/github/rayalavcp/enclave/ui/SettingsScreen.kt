package io.github.rayalavcp.enclave.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.roundToInt
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.*
import io.github.rayalavcp.enclave.icons.IconPackInfo
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
import io.github.rayalavcp.enclave.ui.theme.Themes
import io.github.rayalavcp.enclave.wallpaper.CalmWallpapers
import io.github.rayalavcp.enclave.wallpaper.WeatherEffects
import io.github.rayalavcp.enclave.widgets.zoneCity
import io.github.rayalavcp.enclave.update.Release
import io.github.rayalavcp.enclave.update.UpdateState
import io.github.rayalavcp.enclave.update.Updater
import androidx.compose.material.icons.outlined.KeyboardArrowDown

/** One hosted Android widget, as listed in Settings. */
data class HostedWidget(val id: Int, val label: String)

/** A shortcut into the phone's own Settings app. */
data class PhoneSetting(val label: String, val action: String)

/** Everything the settings screen can change. Implemented by MainActivity. */
interface SettingsActions {
    val prefs: LauncherPrefs
    /** Sets the current wallpaper as the phone's own wallpaper too (home and lock screen). */
    fun setPhoneWallpaper() {}
    fun pickWallpaperPhoto() {}
    fun setWorkPaused(paused: Boolean) {}
    fun openAccessibilitySettings() {}
    fun openUsageAccess() {}
    fun checkForUpdates() {}
    fun installUpdate(release: Release) {}
    /** Opens Android's "Install unknown apps" switch for Enclave. */
    fun allowInstalls() {}
    fun confirmInstall(intent: android.content.Intent) {}
    fun installWithInstallerApp() {}
    fun openOnGitHub() {}
    fun addAppWidget()
    fun removeAppWidget(id: Int)
    fun openPhoneSetting(action: String)
    fun openDrive()
    fun findIconPacks()
    fun close()
    /** Asks for approximate location (weather). */
    fun requestLocation() {}
    /** Asks for calendar access (next-event widget). */
    fun requestCalendar() {}
    suspend fun searchCities(query: String): List<WeatherPlace> = emptyList()
    fun pickCountdownDate() {}
    /** Asks Android to make Enclave the default home app. */
    fun requestDefaultHome() {}
    fun runSetup() {}
}

/** The pages of Settings. MAIN is the category list; the rest are its sub-pages. */
enum class SettingsPage(val title: String) {
    MAIN("Settings"), APPEARANCE("Appearance"), WALLPAPER("Wallpaper"), HOME("Home screen"), DRAWER("App drawer"),
    ICONS("Icons"), WIDGETS("Widgets"), GESTURES("Gestures & feel"), WORK("Work profile"), DRIVE("Drive mode"),
    PHONE("Phone settings"), UPDATES("About"),
}

/**
 * Settings, laid out like a phone's own settings app: a short list of categories,
 * each opening its own page. [initialPage] opens a category directly (from the
 * home long-press menu); Back then returns home instead of to the list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    dark: Boolean,
    hostedWidgets: List<HostedWidget>,
    locationAllowed: Boolean = false,
    calendarAllowed: Boolean = false,
    isDefaultHome: Boolean = true,
    initialPage: SettingsPage = SettingsPage.MAIN,
    workReport: List<String> = emptyList(),
    iconPacks: List<IconPackInfo>,
    appLabels: Map<String, String> = emptyMap(),
    lockServiceOn: Boolean = false,
    usageAccess: Boolean = false,
    updateState: UpdateState = UpdateState.Idle,
    phoneSettings: List<PhoneSetting>,
    actions: SettingsActions,
) {
    val palette = LocalPalette.current
    var page by rememberSaveable(initialPage) { mutableStateOf(initialPage) }
    val openedDirectly = initialPage != SettingsPage.MAIN
    val back = { if (page == SettingsPage.MAIN || openedDirectly) actions.close() else page = SettingsPage.MAIN }
    BackHandler(onBack = back)

    LazyColumn(
        Modifier.fillMaxSize().background(palette.panel).systemBarsPadding().imePadding().padding(horizontal = 20.dp),
    ) {
        item(key = "header_${page.name}") {
            if (page == SettingsPage.MAIN) {
                Row(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Settings", fontSize = 34.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f).padding(start = 4.dp))
                    TextButton(onClick = actions::close) { Text("Done") }
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                    Text(page.title, fontSize = 26.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
        when (page) {
            SettingsPage.MAIN -> item { MainPage(settings, iconPacks, isDefaultHome, workReport, updateState, actions) { page = it } }
            SettingsPage.APPEARANCE -> item { AppearancePage(settings, dark, actions.prefs) }
            SettingsPage.WALLPAPER -> item { WallpaperPage(settings, dark, actions) }
            SettingsPage.HOME -> item { HomePage(settings, actions.prefs) }
            SettingsPage.DRAWER -> item { DrawerPage(settings, appLabels, usageAccess, actions.prefs, actions::openUsageAccess) }
            SettingsPage.GESTURES -> item { GesturesPage(settings, appLabels, lockServiceOn, actions) }
            SettingsPage.WORK -> item { WorkPage(settings, workReport, actions) }
            SettingsPage.ICONS -> item { IconsPage(settings, iconPacks, actions) }
            SettingsPage.WIDGETS -> item { WidgetsPage(settings, hostedWidgets, locationAllowed, calendarAllowed, actions) }
            SettingsPage.DRIVE -> item { DrivePage(settings, actions) }
            SettingsPage.PHONE -> item { PhonePage(phoneSettings, actions) }
            SettingsPage.UPDATES -> item { UpdatesPage(settings, updateState, actions) }
        }
        item { Spacer(Modifier.height(40.dp)) }
    }
}

// ── Main list ─────────────────────────────────────────────────

@Composable
private fun MainPage(settings: Settings, iconPacks: List<IconPackInfo>, isDefaultHome: Boolean, workReport: List<String>, updateState: UpdateState, actions: SettingsActions, open: (SettingsPage) -> Unit) {
    val palette = LocalPalette.current
    if (!isDefaultHome) {
        Group {
            Text("Not your default home app", fontSize = 17.sp, modifier = Modifier.padding(top = 6.dp))
            Button(onClick = actions::requestDefaultHome, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)) { Text("Set as default") }
        }
    }
    val newer = if (!io.github.rayalavcp.enclave.BuildConfig.SELF_UPDATE) null else when (updateState) { is UpdateState.Available -> updateState.release; is UpdateState.NeedsPermission -> updateState.release; else -> null }
    if (newer != null) {
        Group {
            Text("Update available: ${newer.versionName}", fontSize = 17.sp, modifier = Modifier.padding(top = 6.dp))
            Button(onClick = { open(SettingsPage.UPDATES) }, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)) { Text("View") }
        }
    }
    val iconLabel = IconPackId.builtIn.firstOrNull { it.first == settings.iconPack }?.second
        ?: iconPacks.firstOrNull { it.packageName == settings.iconPack }?.label ?: "Icon pack"
    Group {
        NavRow(Icons.Outlined.Create, Color(0xFF7C8CF0), "Appearance",
            "${settings.mode.label} · ${Themes.byId(settings.themeId).name} · ${settings.font.label}") { open(SettingsPage.APPEARANCE) }
        RowDivider()
        NavRow(EnclaveIcons.PartlyCloudy, Color(0xFF4FA3C7), "Wallpaper",
            "${CalmWallpapers.byId(settings.scene).name} · ${settings.effect.label}") { open(SettingsPage.WALLPAPER) }
        RowDivider()
        NavRow(Icons.Outlined.Home, Color(0xFF5BB08A), "Home screen",
            "${settings.homeApps.size} apps · ${settings.homeStyle.label.lowercase()} · quick bar ${settings.quickBarPosition.label.lowercase()}") { open(SettingsPage.HOME) }
        RowDivider()
        NavRow(Icons.AutoMirrored.Outlined.List, Color(0xFF3E9C9C), "App drawer",
            "${settings.drawerLayout.label} · ${settings.hiddenApps.size} hidden") { open(SettingsPage.DRAWER) }
        RowDivider()
        NavRow(EnclaveIcons.Apps, Color(0xFFE0A04A), "Icons", iconLabel) { open(SettingsPage.ICONS) }
    }
    Group {
        val n = settings.builtInWidgets.size + settings.appWidgetIds.size
        NavRow(Icons.Outlined.DateRange, Color(0xFFD97A8C), "Widgets", if (n == 0) "None" else "$n on") { open(SettingsPage.WIDGETS) }
        RowDivider()
        NavRow(EnclaveIcons.Tune, Color(0xFF9C7CD6), "Gestures & feel",
            "Swipe down: ${settings.swipeDown.label.lowercase()} · haptics ${if (settings.haptics) "on" else "off"}") { open(SettingsPage.GESTURES) }
        RowDivider()
        NavRow(Icons.Outlined.Lock, Color(0xFF5A7FB5), "Work profile",
            workReport.firstOrNull { it.startsWith("Work") }?.substringAfter(" · ")?.substringBefore(" · ")?.let { "Found · $it" } ?: "Not found") { open(SettingsPage.WORK) }
        RowDivider()
        NavRow(EnclaveIcons.Car, Color(0xFF8A8F98), "Drive mode", null) { open(SettingsPage.DRIVE) }
    }
    Group {
        NavRow(Icons.Outlined.Settings, Color(0xFF6E7A88), "Phone settings", null) { open(SettingsPage.PHONE) }
        RowDivider()
        NavRow(Icons.Outlined.CheckCircle, Color(0xFF5BB08A), "Default home app",
            if (isDefaultHome) "Enclave" else "Not set") { actions.requestDefaultHome() }
    }
    Group {
        NavRow(Icons.Outlined.Refresh, Color(0xFF4FA3C7), "Run setup again", null) { actions.runSetup() }
        RowDivider()
        NavRow(Icons.Outlined.Info, Color(0xFF7C8CF0), "About",
            Updater.CURRENT_VERSION + if (newer != null) " · update available" else "") { open(SettingsPage.UPDATES) }
    }
}

/** A grouped, rounded block, like the cards in Samsung / iPhone settings. */
@Composable
internal fun Group(content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalPalette.current
    Column(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(22.dp))
            .background(if (palette.dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.8f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        content = content,
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(Modifier.padding(start = 52.dp), thickness = 0.5.dp, color = LocalPalette.current.faint)
}

@Composable
private fun NavRow(icon: ImageVector, tint: Color, title: String, summary: String?, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(title, fontSize = 17.sp)
            if (summary != null) Text(summary, fontSize = 13.sp, color = palette.dim, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = palette.faint)
    }
}

// ── Sub-pages ─────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearancePage(settings: Settings, dark: Boolean, prefs: LauncherPrefs) {
    Group { Label("Mode"); Chips(Mode.entries, settings.mode, { it.label }, prefs::setMode); Spacer(Modifier.height(8.dp)) }
    Group { Label("Theme"); ThemePicker(settings.themeId, dark, prefs::setTheme); Spacer(Modifier.height(8.dp)) }
    Group {
        Label("Text colour"); Swatches(settings.textColor, prefs::setTextColor)
        Label("Accent colour"); Swatches(settings.accentColor, prefs::setAccentColor)
        Spacer(Modifier.height(8.dp))
    }
    Group {
        Label("Font")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FontChoice.entries.forEach { f ->
                FilterChip(selected = settings.font == f, onClick = { prefs.setFont(f) },
                    label = { Text(f.label, fontFamily = Themes.fontFamily(f)) })
            }
        }
        Label("Text size")
        val sizes = listOf(0.9f to "Small", 1f to "Normal", 1.15f to "Large", 1.3f to "Extra large")
        Chips(sizes.map { it.first }, sizes.minBy { kotlin.math.abs(it.first - settings.textSize) }.first,
            { v -> sizes.first { it.first == v }.second }, prefs::setTextSize)
        Spacer(Modifier.height(8.dp))
    }
}

/** Theme circles, shown in Settings and in setup. */
@Composable
internal fun ThemePicker(selectedId: String, dark: Boolean, onSelect: (String) -> Unit) {
    val palette = LocalPalette.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(Themes.all) { t ->
            val selected = t.id == selectedId
            val p = if (dark) t.darkMode else t.lightMode
            Column(Modifier.clickable { onSelect(t.id) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .background(if (dark) Color(0xFF20262C) else Color(0xFFEDE8E1))
                        .border(if (selected) 3.dp else 1.dp, if (selected) palette.accent else palette.faint, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text("Aa", color = p.text, fontSize = 15.sp) }
                Text(t.name, fontSize = 13.sp, color = if (selected) palette.text else palette.dim, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

/** Wallpaper scene thumbnails, shown in Settings and in setup. Picking one also picks its theme. */
@Composable
internal fun ScenePicker(settings: Settings, dark: Boolean, prefs: LauncherPrefs) {
    val palette = LocalPalette.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(CalmWallpapers.all) { scene ->
            val selected = scene.id == settings.scene
            val thumb = remember(scene.id, dark, settings.effect) {
                CalmWallpapers.render(scene, dark, 180, 380).also {
                    WeatherEffects.still(android.graphics.Canvas(it), settings.effect, 180, 380, dark)
                }.asImageBitmap()
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(thumb, contentDescription = scene.name, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 84.dp, height = 176.dp).clip(RoundedCornerShape(14.dp))
                        .border(BorderStroke(if (selected) 3.dp else 1.dp, if (selected) palette.accent else palette.faint), RoundedCornerShape(14.dp))
                        .clickable { prefs.setScene(scene.id); prefs.setTheme(scene.themeId); prefs.setWallpaperSource(WallpaperSource.ENCLAVE) })
                Text(scene.name, fontSize = 13.sp, color = if (selected) palette.text else palette.dim, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun WallpaperPage(settings: Settings, dark: Boolean, actions: SettingsActions) {
    val prefs = actions.prefs
    Group {
        Label("Wallpaper")
        Chips(WallpaperSource.entries, settings.wallpaperSource, { it.label }) {
            if (it == WallpaperSource.PHOTO && settings.photoVersion == 0L) actions.pickWallpaperPhoto() else prefs.setWallpaperSource(it)
        }
        Spacer(Modifier.height(8.dp))
        if (settings.wallpaperSource == WallpaperSource.PHOTO) {
            OutlinedButton(onClick = actions::pickWallpaperPhoto, modifier = Modifier.padding(bottom = 6.dp)) { Text("Choose another picture") }
        }
    }
    if (settings.wallpaperSource == WallpaperSource.ENCLAVE) {
        Group {
            Label("Scene")
            ScenePicker(settings, dark, prefs)
            Spacer(Modifier.height(8.dp))
        }
        Group {
            Label("Weather effect"); Chips(Effect.entries, settings.effect, { it.label }, prefs::setEffect)
            SwitchRow("Animate", settings.animateWallpaper, prefs::setAnimateWallpaper)
        }
    }
    Group {
        Label("Dim: ${(settings.wallpaperDim * 100).roundToInt()}%")
        Slider(value = settings.wallpaperDim, onValueChange = prefs::setWallpaperDim, valueRange = 0f..0.6f)
    }
    if (settings.wallpaperSource != WallpaperSource.PHONE) Group {
        Spacer(Modifier.height(6.dp))
        OutlinedButton(onClick = actions::setPhoneWallpaper) { Text("Set as phone and lock screen wallpaper") }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun HomePage(settings: Settings, prefs: LauncherPrefs) {
    Group {
        Label("App list style")
        Chips(HomeStyle.entries, settings.homeStyle, { it.label }, prefs::setHomeStyle)
        Spacer(Modifier.height(8.dp))
    }
    Group {
        Label("Icon size"); Chips(IconSize.entries, settings.iconSize, { it.label }, prefs::setIconSize)
        Label("Spacing"); Chips(Spacing.entries, settings.spacing, { it.label }, prefs::setSpacing)
        Label("App icons"); Chips(IconPosition.entries, settings.iconPosition, { it.label }, prefs::setIconPosition)
        Label("Align apps"); Chips(Align.entries, settings.alignment, { it.label }, prefs::setAlignment)
        Spacer(Modifier.height(8.dp))
    }
    Group {
        Label("Quick bar"); Chips(QuickBarPosition.entries, settings.quickBarPosition, { it.label }, prefs::setQuickBarPosition)
        Spacer(Modifier.height(8.dp))
    }
    Group {
        SwitchRow("Show clock", settings.showClock, prefs::setShowClock)
        SwitchRow("Show date", settings.showDate, prefs::setShowDate)
        SwitchRow("Hide status bar", settings.hideStatusBar, prefs::setHideStatusBar)
    }
}

@Composable
private fun DrawerPage(settings: Settings, appLabels: Map<String, String>, usageAccess: Boolean, prefs: LauncherPrefs, onUsageAccess: () -> Unit) {
    Group {
        Label("Layout"); Chips(DrawerLayout.entries, settings.drawerLayout, { it.label }, prefs::setDrawerLayout)
        Spacer(Modifier.height(8.dp))
    }
    Group {
        SwitchRow("A–Z scrubber", settings.drawerScrubber, prefs::setDrawerScrubber)
        SwitchRow("Recent apps", settings.showRecents, prefs::setShowRecents)
        if (settings.showRecents && !usageAccess) {
            var disclose by remember { mutableStateOf(false) }
            OutlinedButton(onClick = { disclose = true }, modifier = Modifier.padding(vertical = 4.dp)) { Text("Include apps opened elsewhere") }
            if (disclose) UsageAccessDisclosure(onAgree = { disclose = false; onUsageAccess() }, onDismiss = { disclose = false })
        }
        if (settings.showRecents) TextButton(onClick = prefs::clearRecents) { Text("Clear recent apps") }
        SwitchRow("Open keyboard", settings.drawerKeyboard, prefs::setDrawerKeyboard)
    }
    Group {
        Label("Search")
        SwitchRow("Open when only one app matches", settings.searchAutoOpen, prefs::setSearchAutoOpen)
        SwitchRow("Web and Play Store search", settings.searchWeb, prefs::setSearchWeb)
    }
    Group {
        Label("Hidden apps")
        if (settings.hiddenApps.isEmpty()) Hint("None")
        else {
            settings.hiddenApps.sortedBy { appLabels[it]?.lowercase() ?: it }.forEach { key ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(appLabels[key] ?: key.substringBefore('/'), fontSize = 16.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { prefs.setHidden(key, false) }) { Text("Show") }
                }
            }
        }
    }
}

@Composable
private fun GesturesPage(settings: Settings, appLabels: Map<String, String>, lockServiceOn: Boolean, actions: SettingsActions) {
    val prefs = actions.prefs
    Group {
        Label("Double-tap on home"); Chips(DoubleTap.entries, settings.doubleTap, { it.label }, prefs::setDoubleTap)
        if (settings.doubleTap == DoubleTap.LOCK) {
            if (!lockServiceOn) {
                var disclose by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { disclose = true }, modifier = Modifier.padding(vertical = 4.dp)) { Text("Allow in Accessibility") }
                if (disclose) Disclosure(
                    title = "Accessibility",
                    text = "Enclave uses Android's Accessibility service only to turn the screen off when you double-tap the home screen. " +
                        "It doesn't read your screen, see what you type, or collect or share any data.",
                    onAgree = { disclose = false; actions.openAccessibilitySettings() },
                    onDismiss = { disclose = false },
                )
                Hint("Greyed out? App info → ⋮ → Allow restricted settings.")
            }
        }
    }
    Group {
        Label("Swipe right on home"); Chips(SwipeRight.entries, settings.swipeRight, { it.label }) { prefs.setSwipeRight(it) }
        if (settings.swipeRight == SwipeRight.APP) {
            var picking by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(settings.swipeRightApp?.let { appLabels[it] } ?: "Choose app")
                }
                DropdownMenu(expanded = picking, onDismissRequest = { picking = false }, modifier = Modifier.heightIn(max = 420.dp)) {
                    appLabels.entries.sortedBy { it.value.lowercase() }.forEach { (key, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { picking = false; prefs.setSwipeRight(SwipeRight.APP, key) })
                    }
                }
            }
        }
    }
    Group {
        Label("Swipe down on home"); Chips(SwipeDown.entries, settings.swipeDown, { it.label }, prefs::setSwipeDown)
        Spacer(Modifier.height(8.dp))
    }
    Group {
        SwitchRow("Vibrate on long-press", settings.haptics, prefs::setHaptics)
        SwitchRow("Open apps from their icon", settings.openAnimation, prefs::setOpenAnimation)
    }
}

@Composable
private fun WorkPage(settings: Settings, workReport: List<String>, actions: SettingsActions) {
    val work = workReport.firstOrNull { it.startsWith("Work") }
    Group {
        Label(if (work != null) "Work profile" else "No work profile")
        if (work != null) {
            Hint(work)
            Row(Modifier.padding(vertical = 4.dp)) {
                OutlinedButton(onClick = { actions.setWorkPaused(false) }) { Text("Turn on") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { actions.setWorkPaused(true) }) { Text("Pause") }
            }
        }
    }
    Group {
        Label("Lock again after leaving"); Chips(Relock.entries, settings.relock, { it.label }, actions.prefs::setRelock)
        Spacer(Modifier.height(8.dp))
    }
    Group {
        Label("Profiles")
        if (workReport.isEmpty()) Hint("None")
        workReport.forEach { Hint(it) }
    }
}

@Composable
private fun IconsPage(settings: Settings, iconPacks: List<IconPackInfo>, actions: SettingsActions) {
    val palette = LocalPalette.current
    val prefs = actions.prefs
    Group {
        Label("Style")
        Chips(IconPackId.builtIn.map { it.first }, settings.iconPack.takeIf { s -> IconPackId.builtIn.any { it.first == s } },
            { id -> IconPackId.builtIn.first { it.first == id }.second }, prefs::setIconPack)
        Spacer(Modifier.height(8.dp))
    }
    Group {
        Label("Installed icon packs")
        if (iconPacks.isEmpty()) Hint("None")
        iconPacks.forEach { pack ->
            Row(Modifier.fillMaxWidth().clickable { prefs.setIconPack(pack.packageName) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(pack.label, fontSize = 17.sp, modifier = Modifier.weight(1f))
                if (settings.iconPack == pack.packageName) Icon(Icons.Outlined.Check, null, tint = palette.accent)
            }
        }
        OutlinedButton(onClick = actions::findIconPacks, modifier = Modifier.padding(vertical = 4.dp)) { Text("Find icon packs") }
    }
}

@Composable
private fun WidgetsPage(settings: Settings, hostedWidgets: List<HostedWidget>, locationAllowed: Boolean, calendarAllowed: Boolean, actions: SettingsActions) {
    Group { WidgetToggles(settings, locationAllowed, calendarAllowed, actions) }
    Group {
        Label("From other apps")
        if (hostedWidgets.isEmpty()) Hint("None")
        hostedWidgets.forEach { w ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(w.label, fontSize = 17.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { actions.removeAppWidget(w.id) }) { Text("Remove") }
            }
        }
        OutlinedButton(onClick = actions::addAppWidget, modifier = Modifier.padding(vertical = 4.dp)) { Text("Add widget") }
    }
}

/** On/off switches for the built-in widgets, each with its options underneath. Used in Settings and setup. */
@Composable
internal fun WidgetToggles(settings: Settings, locationAllowed: Boolean, calendarAllowed: Boolean, actions: SettingsActions,
                           only: List<String>? = null) {
    val prefs = actions.prefs
    BuiltInWidget.all.filter { only == null || it.first in only }.forEach { (id, name) ->
        SwitchRow(name, id in settings.builtInWidgets) { prefs.setBuiltInWidget(id, it) }
        if (id in settings.builtInWidgets) {
            Column(Modifier.padding(start = 12.dp, bottom = 6.dp)) {
                when (id) {
                    BuiltInWidget.WEATHER -> WeatherOptions(settings, locationAllowed, actions)
                    BuiltInWidget.EVENT -> if (!calendarAllowed) OutlinedButton(onClick = actions::requestCalendar) { Text("Allow calendar access") }
                    BuiltInWidget.COUNTDOWN -> CountdownOptions(settings, actions)
                    BuiltInWidget.WORLD_CLOCK -> WorldClockOptions(settings.worldZone, prefs::setWorldZone)
                    BuiltInWidget.NOTE -> {
                        var draft by remember(settings.note) { mutableStateOf(settings.note) }
                        OutlinedTextField(value = draft, onValueChange = { draft = it.take(80); prefs.setNote(draft) },
                            label = { Text("Note text") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DrivePage(settings: Settings, actions: SettingsActions) {
    val prefs = actions.prefs
    Group {
        Button(onClick = actions::openDrive, modifier = Modifier.padding(vertical = 8.dp)) { Text("Open drive mode") }
    }
    Group {
        Label("Apps")
        Hint(if (settings.driveApps.isEmpty()) "Automatic" else "${settings.driveApps.size} chosen")
        if (settings.driveApps.isNotEmpty()) TextButton(onClick = prefs::resetDriveApps) { Text("Reset to automatic") }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun PhonePage(phoneSettings: List<PhoneSetting>, actions: SettingsActions) {
    Group {
        phoneSettings.forEachIndexed { i, s ->
            if (i > 0) HorizontalDivider(thickness = 0.5.dp, color = LocalPalette.current.faint)
            Row(Modifier.fillMaxWidth().clickable { actions.openPhoneSetting(s.action) }.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(s.label, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = LocalPalette.current.faint)
            }
        }
    }
}

@Composable
private fun UpdatesPage(settings: Settings, state: UpdateState, actions: SettingsActions) {
    Group {
        Label("Enclave ${Updater.CURRENT_VERSION}")
        Hint("Build ${io.github.rayalavcp.enclave.BuildConfig.GIT_COMMIT}")
        if (settings.lastUpdateCheck > 0) {
            val at = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
                .format(java.util.Date(settings.lastUpdateCheck))
            Hint("Checked $at")
        }
    }
    // The Google Play version is updated by Play: no self-updater, no GitHub link.
    if (!io.github.rayalavcp.enclave.BuildConfig.SELF_UPDATE) return
    Group {
        Spacer(Modifier.height(6.dp))
        when (state) {
            UpdateState.Idle -> Button(onClick = actions::checkForUpdates) { Text("Check for updates") }
            UpdateState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Checking…", modifier = Modifier.padding(start = 12.dp))
            }
            is UpdateState.UpToDate -> {
                Text("Up to date", fontSize = 17.sp)
                OutlinedButton(onClick = actions::checkForUpdates, modifier = Modifier.padding(top = 4.dp)) { Text("Check again") }
            }
            is UpdateState.Available -> {
                Text("${state.release.versionName} is available", fontSize = 17.sp)
                if (state.release.notes.isNotBlank()) Hint(state.release.notes)
                Hint("${state.release.size / (1024 * 1024)} MB")
                Button(onClick = { actions.installUpdate(state.release) }, modifier = Modifier.padding(top = 4.dp)) { Text("Install") }
            }
            is UpdateState.NeedsPermission -> {
                Text("${state.release.versionName} is available", fontSize = 17.sp)
                Button(onClick = actions::allowInstalls, modifier = Modifier.padding(top = 4.dp)) { Text("Allow updates") }
                OutlinedButton(onClick = actions::checkForUpdates, modifier = Modifier.padding(top = 4.dp)) { Text("Check again") }
            }
            is UpdateState.Downloading -> {
                Text("Downloading… ${state.percent}%", fontSize = 17.sp)
                LinearProgressIndicator(progress = { state.percent / 100f }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            }
            UpdateState.Installing -> {
                Text("Installing…", fontSize = 17.sp)
            }
            is UpdateState.Confirm -> {
                Text("Waiting for confirmation", fontSize = 17.sp)
                Button(onClick = { actions.confirmInstall(state.intent) }, modifier = Modifier.padding(top = 4.dp)) { Text("Confirm install") }
            }
            is UpdateState.Failed -> {
                Text(state.message, fontSize = 16.sp)
                if (state.canRetryWithInstaller) {
                    Button(onClick = actions::installWithInstallerApp, modifier = Modifier.padding(top = 4.dp)) { Text("Install with Android installer") }
                }
                OutlinedButton(onClick = actions::checkForUpdates, modifier = Modifier.padding(top = 4.dp)) { Text("Check again") }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
    Group {
        SwitchRow("Check daily", settings.autoCheckUpdates, actions.prefs::setAutoCheckUpdates)
        TextButton(onClick = actions::openOnGitHub) { Text("GitHub") }
    }
}

/** Says what a special permission is used for, before Android's own settings page is opened. */
@Composable
internal fun Disclosure(title: String, text: String, onAgree: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onAgree) { Text("Agree") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}

@Composable
internal fun UsageAccessDisclosure(onAgree: () -> Unit, onDismiss: () -> Unit) = Disclosure(
    title = "Usage access",
    text = "Usage access lets Enclave see which apps you've used and for how long. Enclave uses this only on your phone, " +
        "to show recent apps and screen time. It never leaves your phone.",
    onAgree = onAgree, onDismiss = onDismiss,
)

/** The gestures, listed once at the end of setup. */
internal object Tips {
    val all = listOf(
        "Swipe up" to "All apps",
        "Swipe left" to "Work apps",
        "Long-press" to "Settings and widgets",
        "Long-press an app" to "Options",
        "Tap the clock" to "Alarms",
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeatherOptions(settings: Settings, locationAllowed: Boolean, actions: SettingsActions) {
    val prefs = actions.prefs
    val place = settings.weatherPlace
    if (place != null) Hint(place.name)
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<WeatherPlace>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        if (query.trim().length < 2) { results = emptyList(); failed = false; return@LaunchedEffect }
        kotlinx.coroutines.delay(400) // wait for typing to pause
        searching = true
        val r = runCatching { actions.searchCities(query) }
        results = r.getOrDefault(emptyList()); failed = r.isFailure; searching = false
    }
    OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search city") }, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
    when {
        searching -> Hint("Searching…")
        failed -> Hint("No connection")
        query.trim().length >= 2 && results.isEmpty() -> Hint("No places found")
    }
    results.forEach { r ->
        Text(r.name, fontSize = 16.sp, modifier = Modifier.fillMaxWidth()
            .clickable { prefs.setWeatherPlace(r); query = ""; results = emptyList() }.padding(vertical = 8.dp))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = place == null && locationAllowed,
            onClick = { prefs.setWeatherPlace(null); if (!locationAllowed) actions.requestLocation() },
            label = { Text("Approximate location") })
    }
    Label("Units")
    Chips(TempUnit.entries, settings.tempUnit, { it.label }, prefs::setTempUnit)
    Hint("Open-Meteo.com")
}

@Composable
internal fun CountdownOptions(settings: Settings, actions: SettingsActions) {
    var label by remember(settings.countdownLabel) { mutableStateOf(settings.countdownLabel) }
    OutlinedTextField(value = label, onValueChange = { label = it.take(30); actions.prefs.setCountdown(label, settings.countdownDay) },
        label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
    val day = settings.countdownDay?.let { java.time.LocalDate.ofEpochDay(it) }
    OutlinedButton(onClick = actions::pickCountdownDate) {
        Text(day?.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)) ?: "Pick a date")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorldClockOptions(zone: String?, onPick: (String?) -> Unit) {
    if (zone != null) Hint(zoneCity(zone))
    var query by remember { mutableStateOf("") }
    val all = remember { java.time.ZoneId.getAvailableZoneIds().filter { '/' in it && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }.sorted() }
    val matches = remember(query) {
        val q = query.trim().replace(' ', '_')
        if (q.length < 2) emptyList() else all.filter { it.contains(q, ignoreCase = true) }.take(8)
    }
    OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("City") }, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        matches.forEach { z -> AssistChip(onClick = { onPick(z); query = "" }, label = { Text(zoneCity(z)) }) }
    }
    if (query.trim().length >= 2 && matches.isEmpty()) Hint("No match. Try a nearby major city.")
}

@Composable
internal fun Section(title: String) {
    Text(title, fontSize = 13.sp, color = LocalPalette.current.accent, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 28.dp, bottom = 6.dp))
}

@Composable
internal fun Label(text: String) {
    Text(text, fontSize = 16.sp, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
}

@Composable
internal fun Hint(text: String) {
    Text(text, color = LocalPalette.current.dim, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 3.dp))
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 18.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> Chips(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) }) }
    }
}

/** "Theme" plus colour swatches. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Swatches(selected: Int?, onSelect: (Int?) -> Unit) {
    val palette = LocalPalette.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("Theme") })
        Themes.swatches.forEach { c ->
            val isSel = c == selected
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(c))
                    .border(if (isSel) 3.dp else 1.dp, if (isSel) palette.accent else palette.faint, CircleShape)
                    .clickable { onSelect(c) }
            )
        }
    }
}

/** Picker for Android app widgets. */
@Composable
fun WidgetPicker(
    choices: List<io.github.rayalavcp.enclave.widgets.WidgetChoice>,
    onPick: (io.github.rayalavcp.enclave.widgets.WidgetChoice) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalPalette.current
    LazyColumn(Modifier.fillMaxSize().background(palette.panel).systemBarsPadding().padding(horizontal = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Add widget", fontSize = 32.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Cancel") }
            }
        }
        if (choices.isEmpty()) item { Text("No widgets found.", color = palette.dim) }
        items(choices, key = { it.info.provider.flattenToString() }) { c ->
            Column(Modifier.fillMaxWidth().clickable { onPick(c) }.padding(vertical = 10.dp)) {
                Text(c.widgetName, fontSize = 18.sp)
                Text(c.appName, fontSize = 13.sp, color = palette.dim)
            }
        }
    }
}
