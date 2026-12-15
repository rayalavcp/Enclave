package io.github.rayalavcp.enclave.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
    fontSize: Int = 22,
) {
    var menu by remember { mutableStateOf(false) }
    val arrangement = when (alignment) {
        Align.START -> Arrangement.Start
        Align.CENTER -> Arrangement.Center
        Align.END -> Arrangement.End
    }
    Box {
        Row(
            Modifier.fillMaxWidth()
                .combinedClickable(onClick = { actions.launch(app) }, onLongClick = { menu = true })
                .padding(vertical = 9.dp),
            horizontalArrangement = arrangement,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (iconPosition == IconPosition.LEFT) { AppIcon(app, 32.dp); Spacer(Modifier.width(14.dp)) }
            Text(
                app.label, fontSize = fontSize.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = when (alignment) { Align.START -> TextAlign.Start; Align.CENTER -> TextAlign.Center; Align.END -> TextAlign.End },
                modifier = Modifier.weight(1f, fill = false),
            )
            if (iconPosition == IconPosition.RIGHT) { Spacer(Modifier.width(14.dp)); AppIcon(app, 32.dp) }
        }
        AppMenu(app, actions, onHome, expanded = menu, onDismiss = { menu = false })
    }
}

@Composable
fun AppMenu(app: AppEntry, actions: AppActions, onHome: Boolean, expanded: Boolean, onDismiss: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val home = actions.isHome(app)
        MenuItem(if (home) "Remove from home" else "Add to home", onDismiss) { actions.toggleHome(app) }
        if (onHome && home) {
            MenuItem("Move up", onDismiss) { actions.moveHome(app, -1) }
            MenuItem("Move down", onDismiss) { actions.moveHome(app, +1) }
        }
        MenuItem(if (actions.isQuick(app)) "Remove from quick bar" else "Add to quick bar", onDismiss) { actions.toggleQuickBar(app) }
        MenuItem(if (actions.isDrive(app)) "Remove from drive mode" else "Add to drive mode", onDismiss) { actions.toggleDrive(app) }
        HorizontalDivider()
        MenuItem("Change icon…", onDismiss) { actions.pickIcon(app) }
        if (actions.hasCustomIcon(app)) MenuItem("Reset icon", onDismiss) { actions.resetIcon(app) }
        MenuItem("App info", onDismiss) { actions.info(app) }
    }
}

@Composable
private fun MenuItem(label: String, onDismiss: () -> Unit, action: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, onClick = { onDismiss(); action() })
}
