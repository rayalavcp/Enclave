package io.github.rayalavcp.enclave.ui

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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.*
import io.github.rayalavcp.enclave.icons.IconPackInfo
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
import io.github.rayalavcp.enclave.ui.theme.Themes
import io.github.rayalavcp.enclave.wallpaper.CalmScene
import io.github.rayalavcp.enclave.wallpaper.CalmWallpapers
import io.github.rayalavcp.enclave.wallpaper.WeatherEffects
import io.github.rayalavcp.enclave.widgets.zoneCity

/** One hosted Android widget, as listed in Settings. */
data class HostedWidget(val id: Int, val label: String)

/** A shortcut into the phone's own Settings app. */
data class PhoneSetting(val label: String, val action: String)

/** Everything the settings screen can change. Implemented by MainActivity. */
interface SettingsActions {
    val prefs: LauncherPrefs
    fun setStillWallpaper(scene: CalmScene, lockScreenToo: Boolean)
    fun setLiveWallpaper()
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    dark: Boolean,
    hostedWidgets: List<HostedWidget>,
    locationAllowed: Boolean = false,
    calendarAllowed: Boolean = false,
    iconPacks: List<IconPackInfo>,
    liveWallpaperActive: Boolean,
    phoneSettings: List<PhoneSetting>,
    actions: SettingsActions,
) {
    val palette = LocalPalette.current
    val prefs = actions.prefs
    var confirmStill by remember { mutableStateOf<CalmScene?>(null) }

    LazyColumn(
        Modifier.fillMaxSize().background(palette.panel).systemBarsPadding().imePadding().padding(horizontal = 24.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", fontSize = 32.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f))
                TextButton(onClick = actions::close) { Text("Done") }
            }
        }

        // ── Appearance ─────────────────────────────────────────
        item { Section("Appearance") }
        item {
            Label("Mode")
            Chips(Mode.entries, settings.mode, { it.label }, prefs::setMode)
        }
        item {
            Label("Theme")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(Themes.all) { t ->
                    val selected = t.id == settings.themeId
                    val p = if (dark) t.darkMode else t.lightMode
                    Column(Modifier.clickable { prefs.setTheme(t.id) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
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
        item { Label("Text colour"); Swatches(settings.textColor, prefs::setTextColor) }
        item { Label("Accent colour"); Swatches(settings.accentColor, prefs::setAccentColor) }
        item {
            Label("Font")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FontChoice.entries.forEach { f ->
                    FilterChip(
                        selected = settings.font == f, onClick = { prefs.setFont(f) },
                        label = { Text(f.label, fontFamily = Themes.fontFamily(f)) },
                    )
                }
            }
        }
        item {
            Label("Text size")
            val sizes = listOf(0.9f to "Small", 1f to "Normal", 1.15f to "Large", 1.3f to "Extra large")
            Chips(sizes.map { it.first }, sizes.minBy { kotlin.math.abs(it.first - settings.textSize) }.first,
                { v -> sizes.first { it.first == v }.second }, prefs::setTextSize)
        }

        // ── Home layout ────────────────────────────────────────
        item { Section("Home screen") }
        item { SwitchRow("Show clock", settings.showClock, prefs::setShowClock) }
        item { Label("App icons"); Chips(IconPosition.entries, settings.iconPosition, { it.label }, prefs::setIconPosition) }
        item { Label("Align apps"); Chips(Align.entries, settings.alignment, { it.label }, prefs::setAlignment) }
        item { Label("Quick bar"); Chips(QuickBarPosition.entries, settings.quickBarPosition, { it.label }, prefs::setQuickBarPosition) }
        item { Hint("Choose home apps in All apps: long-press an app → Add to home. Long-press a home app to reorder it.") }

        // ── Icons ──────────────────────────────────────────────
        item { Section("Icons") }
        item {
            Label("Built-in styles")
            Chips(IconPackId.builtIn.map { it.first }, settings.iconPack.takeIf { s -> IconPackId.builtIn.any { it.first == s } },
                { id -> IconPackId.builtIn.first { it.first == id }.second }, prefs::setIconPack)
            Hint("Styles recolour each app's own icon.")
        }
        item {
            Label("Installed icon packs")
            if (iconPacks.isEmpty()) {
                Hint("None installed. Icon packs made for Nova or other launchers work here.")
            }
            iconPacks.forEach { pack ->
                Row(Modifier.fillMaxWidth().clickable { prefs.setIconPack(pack.packageName) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(pack.label, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    if (settings.iconPack == pack.packageName) Icon(Icons.Outlined.Check, null, tint = palette.accent)
                }
            }
            OutlinedButton(onClick = actions::findIconPacks, modifier = Modifier.padding(top = 4.dp)) { Text("Find icon packs") }
            Hint("Custom icon for one app: long-press it → Change icon.")
        }

        // ── Wallpaper ──────────────────────────────────────────
        item { Section("Wallpaper") }
        item {
            Label("Scene (follows light / dark mode)")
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
                                .clickable { prefs.setScene(scene.id); prefs.setTheme(scene.themeId) })
                        Text(scene.name, fontSize = 13.sp, color = if (selected) palette.text else palette.dim, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
            Hint("Picking a scene also picks a matching theme.")
        }
        item { Label("Weather effect"); Chips(Effect.entries, settings.effect, { it.label }, prefs::setEffect) }
        item {
            Spacer(Modifier.height(8.dp))
            if (liveWallpaperActive) {
                Hint("Enclave's live wallpaper is on: changes show right away.")
            } else {
                Button(onClick = actions::setLiveWallpaper) { Text("Use as live wallpaper") }
                Hint("Animated, and switches light / dark with your phone. Android asks you to confirm.")
            }
            OutlinedButton(onClick = { confirmStill = CalmWallpapers.byId(settings.scene) }, modifier = Modifier.padding(top = 4.dp)) {
                Text("Set as still wallpaper")
            }
        }

        // ── Widgets ────────────────────────────────────────────
        item { Section("Widgets") }
        BuiltInWidget.all.forEach { (id, name) ->
            item(key = "builtin_$id") { SwitchRow(name, id in settings.builtInWidgets) { prefs.setBuiltInWidget(id, it) } }
            if (id in settings.builtInWidgets) item(key = "builtin_opts_$id") {
                Column(Modifier.padding(start = 12.dp, bottom = 6.dp)) {
                    when (id) {
                        BuiltInWidget.WEATHER -> WeatherOptions(settings, locationAllowed, actions)
                        BuiltInWidget.EVENT -> if (calendarAllowed) Hint("Shows your next calendar event in the coming week.")
                            else OutlinedButton(onClick = actions::requestCalendar) { Text("Allow calendar access") }
                        BuiltInWidget.COUNTDOWN -> CountdownOptions(settings, actions)
                        BuiltInWidget.WORLD_CLOCK -> WorldClockOptions(settings.worldZone, prefs::setWorldZone)
                    }
                }
            }
        }
        if (BuiltInWidget.NOTE in settings.builtInWidgets) {
            item {
                var draft by remember(settings.note) { mutableStateOf(settings.note) }
                OutlinedTextField(value = draft, onValueChange = { draft = it.take(80); prefs.setNote(draft) },
                    label = { Text("Note text") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
            }
        }
        item { Label("From other apps") }
        items(hostedWidgets, key = { "app_${it.id}" }) { w ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(w.label, fontSize = 18.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { actions.removeAppWidget(w.id) }) { Text("Remove") }
            }
        }
        item { OutlinedButton(onClick = actions::addAppWidget, modifier = Modifier.padding(vertical = 4.dp)) { Text("Add widget") } }

        // ── Drive mode ─────────────────────────────────────────
        item { Section("Drive mode") }
        item {
            Button(onClick = actions::openDrive) { Text("Open drive mode") }
            Hint(if (settings.driveApps.isEmpty()) "Apps: chosen automatically (maps, music, phone, messages)."
                 else "Apps: ${settings.driveApps.size} chosen. Long-press an app → Add to / Remove from drive mode.")
            if (settings.driveApps.isNotEmpty()) TextButton(onClick = prefs::resetDriveApps) { Text("Choose automatically again") }
            Hint("Quick access: add the Drive mode tile to Quick Settings (swipe down twice → edit), or long-press the Enclave icon.")
        }

        // ── Phone settings ─────────────────────────────────────
        item { Section("Phone settings") }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                phoneSettings.forEach { s -> AssistChip(onClick = { actions.openPhoneSetting(s.action) }, label = { Text(s.label) }) }
            }
        }

        item {
            Section("Tips")
            Hint("Swipe up on home for All apps. Swipe left for Work apps.")
            Hint("Long-press the clock to open these settings.")
            Spacer(Modifier.height(40.dp))
        }
    }

    confirmStill?.let { scene ->
        AlertDialog(
            onDismissRequest = { confirmStill = null },
            title = { Text("Set “${scene.name}”") },
            text = { Text("A still picture in the current ${if (dark) "dark" else "light"} look. Home screen only, or the lock screen too?") },
            confirmButton = { TextButton(onClick = { confirmStill = null; actions.setStillWallpaper(scene, true) }) { Text("Home and lock") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmStill = null }) { Text("Cancel") }
                    TextButton(onClick = { confirmStill = null; actions.setStillWallpaper(scene, false) }) { Text("Home only") }
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeatherOptions(settings: Settings, locationAllowed: Boolean, actions: SettingsActions) {
    val prefs = actions.prefs
    val place = settings.weatherPlace
    Hint(when {
        place != null -> "Showing weather for ${place.name}"
        locationAllowed -> "Using your approximate location"
        else -> "Choose a city, or use your approximate location"
    })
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
        failed -> Hint("Couldn't search. Check your connection.")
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
    Hint("Weather data by Open-Meteo.com. Tap the weather on the home screen to refresh it.")
}

@Composable
private fun CountdownOptions(settings: Settings, actions: SettingsActions) {
    var label by remember(settings.countdownLabel) { mutableStateOf(settings.countdownLabel) }
    OutlinedTextField(value = label, onValueChange = { label = it.take(30); actions.prefs.setCountdown(label, settings.countdownDay) },
        label = { Text("What are you counting down to?") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
    val day = settings.countdownDay?.let { java.time.LocalDate.ofEpochDay(it) }
    OutlinedButton(onClick = actions::pickCountdownDate) {
        Text(day?.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)) ?: "Pick a date")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorldClockOptions(zone: String?, onPick: (String?) -> Unit) {
    Hint(if (zone != null) "Showing ${zoneCity(zone)}" else "Search for a city or time zone")
    var query by remember { mutableStateOf("") }
    val all = remember { java.time.ZoneId.getAvailableZoneIds().filter { '/' in it && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }.sorted() }
    val matches = remember(query) {
        val q = query.trim().replace(' ', '_')
        if (q.length < 2) emptyList() else all.filter { it.contains(q, ignoreCase = true) }.take(8)
    }
    OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("City or zone, e.g. Tokyo") }, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        matches.forEach { z -> AssistChip(onClick = { onPick(z); query = "" }, label = { Text(zoneCity(z)) }) }
    }
    if (query.trim().length >= 2 && matches.isEmpty()) Hint("Only cities that name a time zone are listed (e.g. Kolkata, not Mumbai).")
}

@Composable
private fun Section(title: String) {
    Text(title, fontSize = 13.sp, color = LocalPalette.current.accent, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 28.dp, bottom = 6.dp))
}

@Composable
private fun Label(text: String) {
    Text(text, fontSize = 16.sp, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
}

@Composable
private fun Hint(text: String) {
    Text(text, color = LocalPalette.current.dim, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 3.dp))
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 18.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Chips(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) }) }
    }
}

/** "Theme" plus colour swatches. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Swatches(selected: Int?, onSelect: (Int?) -> Unit) {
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
