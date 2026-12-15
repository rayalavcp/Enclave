package io.github.rayalavcp.enclave.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import io.github.rayalavcp.enclave.data.FontChoice
import io.github.rayalavcp.enclave.data.Mode
import io.github.rayalavcp.enclave.data.Settings

/** The colours actually used on screen. [dark] = dark mode (light text on a dark wallpaper). */
data class Palette(
    val text: Color,
    val accent: Color,
    val dark: Boolean,
) {
    val dim: Color get() = text.copy(alpha = 0.68f)
    val faint: Color get() = text.copy(alpha = 0.38f)
    /** Background for full-screen panels such as Settings and the app drawer. */
    val panel: Color get() = if (dark) Color(0xF2101418) else Color(0xF2F7F4EF)
}

/** A colour theme with a light-mode and a dark-mode version. */
data class ThemeFamily(val id: String, val name: String, val darkMode: Palette, val lightMode: Palette)

object Themes {
    val all = listOf(
        ThemeFamily("slate", "Slate",
            Palette(Color(0xFFF2F5F8), Color(0xFFA9C1D9), dark = true),
            Palette(Color(0xFF1F2A33), Color(0xFF4F6E88), dark = false)),
        ThemeFamily("sage", "Sage",
            Palette(Color(0xFFE4EEE1), Color(0xFF9DBB97), dark = true),
            Palette(Color(0xFF22311F), Color(0xFF557A4E), dark = false)),
        ThemeFamily("lavender", "Lavender",
            Palette(Color(0xFFEDE7F8), Color(0xFFB9A7E3), dark = true),
            Palette(Color(0xFF2C2440), Color(0xFF6E5AA8), dark = false)),
        ThemeFamily("ember", "Ember",
            Palette(Color(0xFFF6E8DC), Color(0xFFE0A47A), dark = true),
            Palette(Color(0xFF3A2418), Color(0xFFB0653A), dark = false)),
    )

    fun byId(id: String): ThemeFamily = all.firstOrNull { it.id == id } ?: all.first()

    /** Swatches offered for custom text and accent colours. */
    val swatches = listOf(
        0xFFFFFFFF, 0xFFF6EBDD, 0xFFD8E8F5, 0xFFDDEFD8, 0xFFE9DFF7, 0xFFF7D9CF,
        0xFFA9C1D9, 0xFF9DBB97, 0xFFB9A7E3, 0xFFE0A47A, 0xFFE8C46A, 0xFF7FC8C0,
        0xFF1F2A33, 0xFF22311F, 0xFF2C2440, 0xFF3A2418, 0xFF000000, 0xFF4F6E88,
    ).map { it.toInt() }

    fun isDark(mode: Mode, systemDark: Boolean) = when (mode) {
        Mode.SYSTEM -> systemDark
        Mode.LIGHT -> false
        Mode.DARK -> true
    }

    /** The palette for [s], given whether the phone is in dark mode. */
    fun resolve(s: Settings, systemDark: Boolean): Palette {
        val family = byId(s.themeId)
        val base = if (isDark(s.mode, systemDark)) family.darkMode else family.lightMode
        return base.copy(
            text = s.textColor?.let { Color(it) } ?: base.text,
            accent = s.accentColor?.let { Color(it) } ?: base.accent,
        )
    }

    fun fontFamily(f: FontChoice): FontFamily = when (f) {
        FontChoice.SANS -> FontFamily.SansSerif
        FontChoice.LIGHT -> FontFamily(Typeface.create("sans-serif-light", Typeface.NORMAL))
        FontChoice.CONDENSED -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))
        FontChoice.SERIF -> FontFamily.Serif
        FontChoice.MONO -> FontFamily.Monospace
    }
}

val LocalPalette = staticCompositionLocalOf { Themes.all.first().darkMode }

private fun Typography.withFont(f: FontFamily): Typography {
    fun TextStyle.f() = copy(fontFamily = f)
    return copy(
        displayLarge.f(), displayMedium.f(), displaySmall.f(),
        headlineLarge.f(), headlineMedium.f(), headlineSmall.f(),
        titleLarge.f(), titleMedium.f(), titleSmall.f(),
        bodyLarge.f(), bodyMedium.f(), bodySmall.f(),
        labelLarge.f(), labelMedium.f(), labelSmall.f(),
    )
}

@Composable
fun EnclaveTheme(
    palette: Palette,
    font: FontChoice = FontChoice.SANS,
    textSize: Float = 1f,
    content: @Composable () -> Unit,
) {
    val scheme = if (palette.dark) {
        darkColorScheme(
            primary = palette.accent, onPrimary = Color(0xFF101418),
            onSurface = palette.text, onSurfaceVariant = palette.dim, outline = palette.faint,
            surface = Color(0xFF1A1F24), surfaceContainer = Color(0xFF20262C), surfaceContainerHigh = Color(0xFF242A30),
        )
    } else {
        lightColorScheme(
            primary = palette.accent, onPrimary = Color.White,
            onSurface = palette.text, onSurfaceVariant = palette.dim, outline = palette.faint,
            surface = Color(0xFFF7F4EF), surfaceContainer = Color(0xFFF1ECE5), surfaceContainerHigh = Color(0xFFEDE8E1),
        )
    }
    val density = LocalDensity.current
    MaterialTheme(colorScheme = scheme, typography = Typography().withFont(Themes.fontFamily(font))) {
        CompositionLocalProvider(
            LocalPalette provides palette,
            LocalContentColor provides palette.text,
            LocalDensity provides Density(density.density, density.fontScale * textSize),
            androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyLarge,
        ) { content() }
    }
}
