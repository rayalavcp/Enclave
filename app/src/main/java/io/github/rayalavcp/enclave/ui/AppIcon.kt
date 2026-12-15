package io.github.rayalavcp.enclave.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.icons.IconSource
import io.github.rayalavcp.enclave.ui.theme.LocalPalette

/** Where app icons come from; previews provide one that returns nothing (letters are shown). */
val LocalIconSource = staticCompositionLocalOf { IconSource { _, _ -> null } }

/** An app's icon, loaded in the background; shows its first letter until (or unless) it loads. */
@Composable
fun AppIcon(app: AppEntry, size: Dp, modifier: Modifier = Modifier, letterSize: TextUnit = 0.sp) {
    val source = LocalIconSource.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    var icon by remember(app.key, px, source) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(app.key, px, source) { icon = source.icon(app, px) }
    val bmp = icon
    if (bmp != null) {
        Image(bmp, contentDescription = app.label, modifier = modifier.size(size))
    } else {
        val palette = LocalPalette.current
        Box(modifier.size(size).clip(CircleShape).background(palette.faint.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
            Text(app.label.take(1).uppercase(), color = palette.text,
                fontSize = if (letterSize == 0.sp) (size.value * 0.42f).sp else letterSize)
        }
    }
}
