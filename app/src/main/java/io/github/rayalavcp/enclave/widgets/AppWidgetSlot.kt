package io.github.rayalavcp.enclave.widgets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** Shows one hosted Android widget at its minimum height. */
@Composable
fun AppWidgetSlot(controller: AppWidgetController, id: Int) {
    val info = remember(id) { controller.info(id) } ?: return
    val height = with(LocalDensity.current) { info.minHeight.toDp() }.coerceAtLeast(40.dp)
    AndroidView(
        factory = { ctx -> controller.createView(ctx, id) ?: android.view.View(ctx) },
        modifier = Modifier.fillMaxWidth().height(height).padding(vertical = 4.dp),
    )
}
