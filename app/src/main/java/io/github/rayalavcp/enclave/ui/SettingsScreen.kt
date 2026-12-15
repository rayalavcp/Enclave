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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.BuiltInWidget
import io.github.rayalavcp.enclave.data.Settings
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
import io.github.rayalavcp.enclave.ui.theme.Palettes
import io.github.rayalavcp.enclave.wallpaper.CalmWallpaper
import io.github.rayalavcp.enclave.wallpaper.CalmWallpapers

/** One hosted Android widget, as listed in Settings. */
data class HostedWidget(val id: Int, val label: String)

@Composable
fun SettingsScreen(
    settings: Settings,
    hostedWidgets: List<HostedWidget>,
    onTheme: (String) -> Unit,
    onWallpaper: (CalmWallpaper, lockScreenToo: Boolean) -> Unit,
    onBuiltInWidget: (String, Boolean) -> Unit,
    onNote: (String) -> Unit,
    onAddAppWidget: () -> Unit,
    onRemoveAppWidget: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalPalette.current
    var confirmWallpaper by remember { mutableStateOf<CalmWallpaper?>(null) }

    LazyColumn(
        Modifier.fillMaxSize().background(palette.panel).systemBarsPadding().imePadding()
            .padding(horizontal = 24.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", fontSize = 32.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Done") }
            }
        }

        // Themes
        item { Section("Theme") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(Palettes.all) { p ->
                    val selected = p.id == settings.themeId
                    Column(
                        Modifier.clickable { onTheme(p.id) }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(if (p.lightText) androidx.compose.ui.graphics.Color(0xFF20262C) else androidx.compose.ui.graphics.Color(0xFFEDE8E1))
                                .border(if (selected) 3.dp else 1.dp, if (selected) palette.accent else palette.faint, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Box(Modifier.size(16.dp).clip(CircleShape).background(p.accent)) }
                        Text(p.name, fontSize = 13.sp, color = if (selected) palette.text else palette.dim,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }

        // Wallpapers
        item { Section("Calm wallpapers") }
        item {
            Text("Setting a wallpaper also picks a theme that reads well on it.",
                color = palette.dim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(CalmWallpapers.all) { w ->
                    val thumb = remember(w.id) { CalmWallpapers.render(w, 180, 380).asImageBitmap() }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            thumb, contentDescription = w.name, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(width = 90.dp, height = 190.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(BorderStroke(1.dp, palette.faint), RoundedCornerShape(14.dp))
                                .clickable { confirmWallpaper = w },
                        )
                        Text(w.name, fontSize = 13.sp, color = palette.dim, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }

        // Built-in widgets
        item { Section("Widgets") }
        BuiltInWidget.all.forEach { (id, name) ->
            item(key = "builtin_$id") {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    Switch(checked = id in settings.builtInWidgets, onCheckedChange = { onBuiltInWidget(id, it) })
                }
            }
        }
        if (BuiltInWidget.NOTE in settings.builtInWidgets) {
            item {
                var draft by remember(settings.note) { mutableStateOf(settings.note) }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(80); onNote(draft) },
                    label = { Text("Note text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                )
            }
        }

        // Android app widgets
        item {
            Text("From other apps", color = palette.dim, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        }
        items(hostedWidgets, key = { "app_${it.id}" }) { w ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(w.label, fontSize = 18.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { onRemoveAppWidget(w.id) }) { Text("Remove") }
            }
        }
        item {
            OutlinedButton(onClick = onAddAppWidget, modifier = Modifier.padding(vertical = 8.dp)) { Text("Add widget") }
        }

        item {
            Section("Tips")
            Tip("Long-press an app to add it to the quick bar (up to 5).")
            Tip("Swipe left for Work apps, right for Personal.")
            Tip("Long-press the clock to open these settings.")
            Spacer(Modifier.height(32.dp))
        }
    }

    confirmWallpaper?.let { w ->
        AlertDialog(
            onDismissRequest = { confirmWallpaper = null },
            title = { Text("Set “${w.name}”") },
            text = { Text("Use it on the home screen only, or on the lock screen too?") },
            confirmButton = {
                TextButton(onClick = { confirmWallpaper = null; onWallpaper(w, true) }) { Text("Home and lock") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmWallpaper = null }) { Text("Cancel") }
                    TextButton(onClick = { confirmWallpaper = null; onWallpaper(w, false) }) { Text("Home only") }
                }
            },
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontSize = 13.sp, color = LocalPalette.current.accent, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 24.dp, bottom = 10.dp))
}

@Composable
private fun Tip(text: String) {
    Text("• $text", color = LocalPalette.current.dim, fontSize = 14.sp, modifier = Modifier.padding(vertical = 3.dp))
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
