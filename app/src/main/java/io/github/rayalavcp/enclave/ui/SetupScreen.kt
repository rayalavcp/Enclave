package io.github.rayalavcp.enclave.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.BuiltInWidget
import io.github.rayalavcp.enclave.data.Mode
import io.github.rayalavcp.enclave.data.Settings
import io.github.rayalavcp.enclave.data.WallpaperSource
import io.github.rayalavcp.enclave.ui.theme.LocalPalette

enum class SetupStep { WELCOME, DEFAULT, LOOK, APPS, WIDGETS, DONE }

/**
 * First-run setup: make Enclave the default home app, pick a look, choose the
 * home-screen apps and widgets, then a short list of gestures.
 */
@Composable
fun SetupScreen(
    settings: Settings,
    dark: Boolean,
    apps: List<AppEntry>,
    isDefaultHome: Boolean,
    locationAllowed: Boolean,
    calendarAllowed: Boolean,
    actions: SettingsActions,
    onFinish: () -> Unit,
    startAt: SetupStep = SetupStep.WELCOME,
) {
    val palette = LocalPalette.current
    var step by rememberSaveable { mutableStateOf(startAt) }
    val steps = SetupStep.entries
    BackHandler { if (step.ordinal > 0) step = steps[step.ordinal - 1] }

    Column(Modifier.fillMaxSize().background(palette.panel).systemBarsPadding().imePadding().padding(horizontal = 24.dp)) {
        // Progress dots
        Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp), horizontalArrangement = Arrangement.Center) {
            steps.forEach { s ->
                Box(Modifier.padding(horizontal = 4.dp).size(if (s == step) 8.dp else 6.dp).clip(CircleShape)
                    .background(if (s.ordinal <= step.ordinal) palette.accent else palette.faint))
            }
        }

        AnimatedContent(step, Modifier.weight(1f), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "setup") { s ->
            when (s) {
                SetupStep.WELCOME -> Page("Welcome to Enclave", "A calm, minimal home screen — with your work apps behind your fingerprint.") {}
                SetupStep.DEFAULT -> Page("Make it your home",
                    "So the Home button and gestures bring you to Enclave. You can switch back any time in your phone's settings.") {
                    if (isDefaultHome) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = palette.accent)
                            Text("Enclave is your home app", fontSize = 17.sp, modifier = Modifier.padding(start = 10.dp))
                        }
                    } else {
                        Button(onClick = actions::requestDefaultHome) { Text("Set Enclave as default") }
                    }
                }
                SetupStep.LOOK -> Page("Pick a look", "Change any of this later: long-press the home screen.") {
                    Label("Mode"); Chips(Mode.entries, settings.mode, { it.label }, actions.prefs::setMode)
                    Label("Wallpaper")
                    ScenePicker(settings.copy(scene = if (settings.wallpaperSource == WallpaperSource.ENCLAVE) settings.scene else ""), dark, actions.prefs)
                    Row(Modifier.padding(top = 8.dp)) {
                        OutlinedButton(onClick = actions::pickWallpaperPhoto) {
                            Text(if (settings.wallpaperSource == WallpaperSource.PHOTO) "Photo chosen ✓" else "Use my photo")
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { actions.prefs.setWallpaperSource(WallpaperSource.PHONE) }) {
                            Text(if (settings.wallpaperSource == WallpaperSource.PHONE) "Phone's wallpaper ✓" else "Keep phone's")
                        }
                    }
                    Hint("Enclave draws the wallpaper itself, so there's nothing to set up.")
                    Label("Theme"); ThemePicker(settings.themeId, dark, actions.prefs::setTheme)
                }
                SetupStep.APPS -> AppsStep(settings, apps) { actions.prefs.toggleHomeApp(it.key) }
                SetupStep.WIDGETS -> Page("Widgets", "A few quiet lines under the clock. All optional.") {
                    WidgetToggles(settings, locationAllowed, calendarAllowed, actions,
                        only = listOf(BuiltInWidget.WEATHER, BuiltInWidget.EVENT, BuiltInWidget.ALARM, BuiltInWidget.BATTERY))
                    Hint("More widgets, including ones from other apps, are in Settings → Widgets.")
                }
                SetupStep.DONE -> Page("You're set", "Your home screen stays clean. Everything else is a gesture away:") {
                    Tips.all.forEach { (title, text) ->
                        Text(title, fontSize = 17.sp, modifier = Modifier.padding(top = 10.dp))
                        Hint(text)
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step.ordinal > 0) TextButton(onClick = { step = steps[step.ordinal - 1] }) { Text("Back") }
            Spacer(Modifier.weight(1f))
            val last = step == SetupStep.DONE
            val label = when {
                last -> "Start"
                step == SetupStep.DEFAULT && !isDefaultHome -> "Not now"
                step == SetupStep.WELCOME -> "Get started"
                else -> "Next"
            }
            Button(onClick = { if (last) onFinish() else step = steps[step.ordinal + 1] }) { Text(label) }
        }
    }
}

@Composable
private fun Page(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(36.dp))
        Text(title, fontSize = 32.sp, fontWeight = FontWeight.Light, lineHeight = 38.sp)
        Text(subtitle, fontSize = 16.sp, lineHeight = 22.sp, color = LocalPalette.current.dim, modifier = Modifier.padding(top = 10.dp, bottom = 20.dp))
        content()
    }
}

@Composable
private fun AppsStep(settings: Settings, apps: List<AppEntry>, onToggle: (AppEntry) -> Unit) {
    val palette = LocalPalette.current
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) { apps.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) } }
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(36.dp))
        Text("Home screen apps", fontSize = 32.sp, fontWeight = FontWeight.Light)
        Text(
            if (settings.homeApps.isEmpty()) "Pick the few you use most. The rest are a swipe up away."
            else "${settings.homeApps.size} chosen. The rest are a swipe up away.",
            fontSize = 16.sp, color = palette.dim, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
        )
        OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.key }) { app ->
                val on = app.key in settings.homeApps
                Row(Modifier.fillMaxWidth().clickable { onToggle(app) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, 36.dp)
                    Text(app.label, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 14.dp))
                    Checkbox(checked = on, onCheckedChange = { onToggle(app) })
                }
            }
        }
    }
}
