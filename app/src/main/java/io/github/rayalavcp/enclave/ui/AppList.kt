package io.github.rayalavcp.enclave.ui

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.Align
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.IconPosition

/** Everything an app's long-press menu can do. Shared by the home screen, drawer and quick bar. */
data class AppActions(
    val launch: (AppEntry) -> Unit = {},
    val info: (AppEntry) -> Unit = {},
    val toggleHome: (AppEntry) -> Unit = {},
    val moveHome: (AppEntry, Int) -> Unit = { _, _ -> },
    val toggleQuickBar: (AppEntry) -> Unit = {},
    val toggleDrive: (AppEntry) -> Unit = {},
    val pickIcon: (AppEntry) -> Unit = {},
    val resetIcon: (AppEntry) -> Unit = {},
    val isHome: (AppEntry) -> Boolean = { false },
    val isQuick: (AppEntry) -> Boolean = { false },
    val isDrive: (AppEntry) -> Boolean = { false },
    val hasCustomIcon: (AppEntry) -> Boolean = { false },
    val toggleHidden: (AppEntry) -> Unit = {},
    val isHidden: (AppEntry) -> Boolean = { false },
    val rename: (AppEntry) -> Unit = {},
    /** The app's own shortcuts ("New message"...); only available to the default home app. */
    val shortcuts: (AppEntry) -> List<ShortcutInfo> = { emptyList() },
    val openShortcut: (AppEntry, ShortcutInfo) -> Unit = { _, _ -> },
)

/** One app as a text row, with an optional icon on the left or right. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRow(
    app: AppEntry,
    actions: AppActions,
    iconPosition: IconPosition,
    alignment: Align,
    onHome: Boolean,
    modifier: Modifier = Modifier,
    fontSize: Int = 22,
) {
    var menu by remember { mutableStateOf(false) }
    val feel = LocalFeel.current
    val arrangement = when (alignment) {
        Align.START -> Arrangement.Start
        Align.CENTER -> Arrangement.Center
        Align.END -> Arrangement.End
    }
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth()
                .appPress(onClick = { actions.launch(app) }, onLongClick = { menu = true })
                .padding(vertical = feel.rowPadding),
            horizontalArrangement = arrangement,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (iconPosition == IconPosition.LEFT) { AppIcon(app, feel.iconSize); Spacer(Modifier.width(14.dp)) }
            Text(
                app.label, fontSize = fontSize.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = when (alignment) { Align.START -> TextAlign.Start; Align.CENTER -> TextAlign.Center; Align.END -> TextAlign.End },
                modifier = Modifier.weight(1f, fill = false),
            )
            if (iconPosition == IconPosition.RIGHT) { Spacer(Modifier.width(14.dp)); AppIcon(app, feel.iconSize) }
        }
        AppMenu(app, actions, onHome, expanded = menu, onDismiss = { menu = false })
    }
}

@Composable
fun AppMenu(app: AppEntry, actions: AppActions, onHome: Boolean, expanded: Boolean, onDismiss: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val shortcuts = remember(expanded, app.key) { if (expanded) actions.shortcuts(app) else emptyList() }
        if (shortcuts.isNotEmpty()) {
            shortcuts.forEach { sc ->
                val label = (sc.shortLabel ?: sc.longLabel)?.toString().orEmpty()
                if (label.isNotBlank()) MenuItem(label, onDismiss) { actions.openShortcut(app, sc) }
            }
            HorizontalDivider()
        }
        val home = actions.isHome(app)
        MenuItem(if (home) "Remove from home" else "Add to home", onDismiss) { actions.toggleHome(app) }
        if (onHome && home) {
            MenuItem("Move up", onDismiss) { actions.moveHome(app, -1) }
            MenuItem("Move down", onDismiss) { actions.moveHome(app, +1) }
        }
        MenuItem(if (actions.isQuick(app)) "Remove from quick bar" else "Add to quick bar", onDismiss) { actions.toggleQuickBar(app) }
        MenuItem(if (actions.isDrive(app)) "Remove from drive mode" else "Add to drive mode", onDismiss) { actions.toggleDrive(app) }
        HorizontalDivider()
        MenuItem("Rename…", onDismiss) { actions.rename(app) }
        MenuItem("Change icon…", onDismiss) { actions.pickIcon(app) }
        if (actions.hasCustomIcon(app)) MenuItem("Reset icon", onDismiss) { actions.resetIcon(app) }
        if (!onHome) MenuItem(if (actions.isHidden(app)) "Show in All apps" else "Hide from All apps", onDismiss) { actions.toggleHidden(app) }
        MenuItem("App info", onDismiss) { actions.info(app) }
    }
}

@Composable
private fun MenuItem(label: String, onDismiss: () -> Unit, action: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, onClick = { onDismiss(); action() })
}

/** One app as an icon with a small label under it (grid layouts). */
@Composable
fun AppTile(app: AppEntry, actions: AppActions, onHome: Boolean, modifier: Modifier = Modifier, showLabel: Boolean = true) {
    var menu by remember { mutableStateOf(false) }
    val feel = LocalFeel.current
    Box(modifier) {
        Column(
            Modifier.fillMaxWidth().appPress(onClick = { actions.launch(app) }, onLongClick = { menu = true })
                .padding(vertical = feel.rowPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIcon(app, feel.iconSize * 1.5f)
            if (showLabel) Text(app.label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp))
        }
        AppMenu(app, actions, onHome, expanded = menu, onDismiss = { menu = false })
    }
}
