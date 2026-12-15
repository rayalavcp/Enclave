package io.github.rayalavcp.enclave.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.ui.theme.LocalPalette

/** Up to five favourite apps as icons. */
@Composable
fun QuickBar(apps: List<AppEntry>, actions: AppActions, modifier: Modifier = Modifier) {
    if (apps.isEmpty()) {
        Text("Long-press an app → Add to quick bar", color = LocalPalette.current.faint, fontSize = 13.sp,
            modifier = modifier.fillMaxWidth().padding(vertical = 8.dp))
        return
    }
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        apps.forEach { QuickIcon(it, actions) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickIcon(app: AppEntry, actions: AppActions) {
    var menu by remember { mutableStateOf(false) }
    Box {
        AppIcon(app, 50.dp, Modifier.clip(CircleShape)
            .combinedClickable(onClick = { actions.launch(app) }, onLongClick = { menu = true }))
        AppMenu(app, actions, onHome = false, expanded = menu, onDismiss = { menu = false })
    }
}
