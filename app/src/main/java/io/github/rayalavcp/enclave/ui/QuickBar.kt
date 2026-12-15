package io.github.rayalavcp.enclave.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.ui.theme.LocalPalette

/** Up to five favourite apps as icons above the search box. */
@Composable
fun QuickBar(
    items: List<QuickApp>,
    onLaunch: (AppEntry) -> Unit,
    onRemove: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    if (items.isEmpty()) {
        Text(
            "Long-press an app to add it to the quick bar",
            color = palette.faint, fontSize = 13.sp,
            modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        return
    }
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEach { QuickIcon(it, onLaunch, onRemove) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickIcon(item: QuickApp, onLaunch: (AppEntry) -> Unit, onRemove: (AppEntry) -> Unit) {
    val palette = LocalPalette.current
    var menu by remember { mutableStateOf(false) }
    Box {
        val mod = Modifier.size(48.dp).clip(CircleShape)
            .combinedClickable(onClick = { onLaunch(item.app) }, onLongClick = { menu = true })
        if (item.icon != null) {
            Image(item.icon, contentDescription = item.app.label, modifier = mod)
        } else {
            // Fallback: first letter in a soft circle.
            Box(mod.background(palette.faint), contentAlignment = Alignment.Center) {
                Text(item.app.label.take(1).uppercase(), color = palette.text, fontSize = 20.sp)
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Remove from quick bar") }, onClick = { menu = false; onRemove(item.app) })
        }
    }
}
