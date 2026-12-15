package io.github.rayalavcp.enclave.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * A launcher theme: text and accent colours drawn over the wallpaper.
 * [lightText] themes suit dark wallpapers; the others suit light ones.
 */
data class Palette(
    val id: String,
    val name: String,
    val text: Color,
    val accent: Color,
    val lightText: Boolean,
) {
    val dim: Color get() = text.copy(alpha = 0.68f)
    val faint: Color get() = text.copy(alpha = 0.38f)
    /** Background for full-screen panels such as Settings. */
    val panel: Color get() = if (lightText) Color(0xF2101418) else Color(0xF2F7F4EF)
}

object Palettes {
    val all = listOf(
        Palette("moon", "Moon", Color(0xFFF2F5F8), Color(0xFFA9C1D9), lightText = true),
        Palette("sage", "Sage", Color(0xFFE4EEE1), Color(0xFF9DBB97), lightText = true),
        Palette("lavender", "Lavender", Color(0xFFEDE7F8), Color(0xFFB9A7E3), lightText = true),
        Palette("ember", "Ember", Color(0xFFF6E8DC), Color(0xFFE0A47A), lightText = true),
        Palette("paper", "Paper", Color(0xFF22262A), Color(0xFF5E7A8C), lightText = false),
    )

    fun byId(id: String): Palette = all.firstOrNull { it.id == id } ?: all.first()
}

val LocalPalette = staticCompositionLocalOf { Palettes.all.first() }

@Composable
fun EnclaveTheme(palette: Palette, content: @Composable () -> Unit) {
    val scheme = if (palette.lightText) {
        darkColorScheme(
            primary = palette.accent, onPrimary = Color(0xFF101418),
            onSurface = palette.text, onSurfaceVariant = palette.dim, outline = palette.faint,
            surface = Color(0xFF1A1F24), surfaceContainerHigh = Color(0xFF242A30),
        )
    } else {
        lightColorScheme(
            primary = palette.accent, onPrimary = Color.White,
            onSurface = palette.text, onSurfaceVariant = palette.dim, outline = palette.faint,
            surface = Color(0xFFF7F4EF), surfaceContainerHigh = Color(0xFFEDE8E1),
        )
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalPalette provides palette, LocalContentColor provides palette.text) {
            content()
        }
    }
}
