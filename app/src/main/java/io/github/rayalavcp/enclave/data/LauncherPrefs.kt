package io.github.rayalavcp.enclave.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Built-in widget ids. */
object BuiltInWidget {
    const val BATTERY = "battery"
    const val ALARM = "alarm"
    const val NOTE = "note"
    val all = listOf(BATTERY to "Battery", ALARM to "Next alarm", NOTE to "Note")
}

enum class Mode(val label: String) { SYSTEM("Follow phone"), LIGHT("Light"), DARK("Dark") }
enum class FontChoice(val label: String) { SANS("Sans"), LIGHT("Light"), CONDENSED("Condensed"), SERIF("Serif"), MONO("Mono") }
enum class IconPosition(val label: String) { NONE("No icons"), LEFT("Left"), RIGHT("Right") }
enum class Align(val label: String) { START("Left"), CENTER("Centre"), END("Right") }
enum class QuickBarPosition(val label: String) { BOTTOM("Bottom"), TOP("Under clock"), HIDDEN("Hidden") }
enum class Effect(val label: String) { NONE("None"), RAIN("Rain"), SNOW("Snow"), FOG("Fog"), STARS("Stars"), FIREFLIES("Fireflies") }

/** Icon pack choice: [ORIGINAL], one of the built-in styles, or an installed pack's package name. */
object IconPackId {
    const val ORIGINAL = ""
    const val GREYSCALE = "style:grey"
    const val TINTED = "style:tint"
    const val SOFT = "style:soft"
    val builtIn = listOf(ORIGINAL to "Original", GREYSCALE to "Greyscale", TINTED to "Tinted", SOFT to "Soft")
}

data class Settings(
    // Appearance
    val mode: Mode = Mode.SYSTEM,
    val themeId: String = LauncherPrefs.DEFAULT_THEME,
    /** ARGB overrides; null = use the theme's colour. */
    val textColor: Int? = null,
    val accentColor: Int? = null,
    val font: FontChoice = FontChoice.SANS,
    val textSize: Float = 1f,
    // Layout
    val iconPosition: IconPosition = IconPosition.LEFT,
    val alignment: Align = Align.START,
    val quickBarPosition: QuickBarPosition = QuickBarPosition.BOTTOM,
    val showClock: Boolean = true,
    /** App keys ([AppEntry.key]) shown on the home screen, in order. */
    val homeApps: List<String> = emptyList(),
    /** App keys in the quick launch bar, in order. */
    val quickBar: List<String> = emptyList(),
    // Icons
    val iconPack: String = IconPackId.ORIGINAL,
    /** App key → file name (in filesDir/icons) of a custom icon. */
    val customIcons: Map<String, String> = emptyMap(),
    // Widgets
    val builtInWidgets: Set<String> = emptySet(),
    /** Android app-widget ids hosted on the home screen, in order. */
    val appWidgetIds: List<Int> = emptyList(),
    val note: String = "",
    // Drive mode
    /** App keys for drive mode; empty = pick maps/music/phone/messages automatically. */
    val driveApps: List<String> = emptyList(),
    // Live wallpaper
    val scene: String = "sea",
    val effect: Effect = Effect.NONE,
)

/** Settings store on SharedPreferences, exposed as a StateFlow. */
class LauncherPrefs(context: Context) {
    private val sp = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read(sp))
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private fun update(block: SharedPreferences.Editor.() -> Unit) {
        sp.edit().apply(block).apply()
        _settings.value = read(sp)
    }

    private fun SharedPreferences.Editor.putList(key: String, list: List<String>) = putString(key, list.joinToString("\n"))

    // Appearance
    fun setMode(m: Mode) = update { putString(K_MODE, m.name) }
    fun setTheme(id: String) = update { putString(K_THEME, id) }
    fun setTextColor(c: Int?) = update { if (c == null) remove(K_TEXT_COLOR) else putInt(K_TEXT_COLOR, c) }
    fun setAccentColor(c: Int?) = update { if (c == null) remove(K_ACCENT_COLOR) else putInt(K_ACCENT_COLOR, c) }
    fun setFont(f: FontChoice) = update { putString(K_FONT, f.name) }
    fun setTextSize(s: Float) = update { putFloat(K_TEXT_SIZE, s) }

    // Layout
    fun setIconPosition(p: IconPosition) = update { putString(K_ICON_POS, p.name) }
    fun setAlignment(a: Align) = update { putString(K_ALIGN, a.name) }
    fun setQuickBarPosition(p: QuickBarPosition) = update { putString(K_QUICK_POS, p.name) }
    fun setShowClock(on: Boolean) = update { putBoolean(K_CLOCK, on) }

    fun toggleHomeApp(key: String) {
        val cur = settings.value.homeApps
        update { putList(K_HOME_APPS, if (key in cur) cur - key else cur + key) }
    }

    /** Moves a home app up (-1) or down (+1). */
    fun moveHomeApp(key: String, by: Int) {
        val cur = settings.value.homeApps.toMutableList()
        val i = cur.indexOf(key)
        val j = i + by
        if (i < 0 || j !in cur.indices) return
        cur.add(j, cur.removeAt(i))
        update { putList(K_HOME_APPS, cur) }
    }

    /** Adds or removes [key]. Returns false if the bar is already full. */
    fun toggleQuickBar(key: String): Boolean {
        val cur = settings.value.quickBar
        val next = when {
            key in cur -> cur - key
            cur.size >= QUICK_BAR_MAX -> return false
            else -> cur + key
        }
        update { putList(K_QUICK_BAR, next) }
        return true
    }

    // Icons
    fun setIconPack(id: String) = update { putString(K_ICON_PACK, id) }
    fun setCustomIcon(key: String, file: String?) {
        val next = settings.value.customIcons.toMutableMap().apply { if (file == null) remove(key) else put(key, file) }
        update { putString(K_CUSTOM_ICONS, next.entries.joinToString("\n") { "${it.key}\t${it.value}" }) }
    }

    // Widgets
    fun setBuiltInWidget(id: String, on: Boolean) = update {
        putStringSet(K_BUILT_IN, settings.value.builtInWidgets.let { if (on) it + id else it - id })
    }
    fun addAppWidget(id: Int) = update { putString(K_APP_WIDGETS, (settings.value.appWidgetIds + id).joinToString(",")) }
    fun removeAppWidget(id: Int) = update { putString(K_APP_WIDGETS, (settings.value.appWidgetIds - id).joinToString(",")) }
    fun setNote(text: String) = update { putString(K_NOTE, text) }

    // Drive mode
    /** Adds or removes [key]. Returns false if drive mode is already full. */
    fun toggleDriveApp(key: String): Boolean {
        val cur = settings.value.driveApps
        val next = when {
            key in cur -> cur - key
            cur.size >= DRIVE_MAX -> return false
            else -> cur + key
        }
        update { putList(K_DRIVE_APPS, next) }
        return true
    }

    fun resetDriveApps() = update { remove(K_DRIVE_APPS) }

    // Live wallpaper
    fun setScene(id: String) = update { putString(K_SCENE, id) }
    fun setEffect(e: Effect) = update { putString(K_EFFECT, e.name) }

    companion object {
        const val FILE = "enclave"
        const val QUICK_BAR_MAX = 5
        const val DRIVE_MAX = 6
        const val DEFAULT_THEME = "slate"

        private const val K_MODE = "mode"
        private const val K_THEME = "theme"
        private const val K_TEXT_COLOR = "text_color"
        private const val K_ACCENT_COLOR = "accent_color"
        private const val K_FONT = "font"
        private const val K_TEXT_SIZE = "text_size"
        private const val K_ICON_POS = "icon_position"
        private const val K_ALIGN = "alignment"
        private const val K_QUICK_POS = "quick_bar_position"
        private const val K_CLOCK = "show_clock"
        private const val K_HOME_APPS = "home_apps"
        private const val K_QUICK_BAR = "quick_bar"
        private const val K_ICON_PACK = "icon_pack"
        private const val K_CUSTOM_ICONS = "custom_icons"
        private const val K_BUILT_IN = "built_in_widgets"
        private const val K_APP_WIDGETS = "app_widgets"
        private const val K_NOTE = "note"
        private const val K_DRIVE_APPS = "drive_apps"
        private const val K_SCENE = "scene"
        private const val K_EFFECT = "effect"

        /** Settings the live wallpaper depends on. */
        val WALLPAPER_KEYS = setOf(K_SCENE, K_EFFECT, K_MODE, K_THEME)

        private inline fun <reified E : Enum<E>> SharedPreferences.enum(key: String, default: E): E =
            getString(key, null)?.let { s -> enumValues<E>().firstOrNull { it.name == s } } ?: default

        private fun SharedPreferences.list(key: String) =
            getString(key, "").orEmpty().split('\n').filter { it.isNotBlank() }

        /** Reads settings; also used by the live wallpaper, which has no StateFlow. */
        fun read(sp: SharedPreferences): Settings {
            val d = Settings()
            return Settings(
                mode = sp.enum(K_MODE, d.mode),
                themeId = sp.getString(K_THEME, null) ?: d.themeId,
                textColor = if (sp.contains(K_TEXT_COLOR)) sp.getInt(K_TEXT_COLOR, 0) else null,
                accentColor = if (sp.contains(K_ACCENT_COLOR)) sp.getInt(K_ACCENT_COLOR, 0) else null,
                font = sp.enum(K_FONT, d.font),
                textSize = sp.getFloat(K_TEXT_SIZE, d.textSize),
                iconPosition = sp.enum(K_ICON_POS, d.iconPosition),
                alignment = sp.enum(K_ALIGN, d.alignment),
                quickBarPosition = sp.enum(K_QUICK_POS, d.quickBarPosition),
                showClock = sp.getBoolean(K_CLOCK, d.showClock),
                homeApps = sp.list(K_HOME_APPS),
                quickBar = sp.list(K_QUICK_BAR),
                iconPack = sp.getString(K_ICON_PACK, null) ?: d.iconPack,
                customIcons = sp.list(K_CUSTOM_ICONS).mapNotNull { line ->
                    line.split('\t').takeIf { it.size == 2 }?.let { it[0] to it[1] }
                }.toMap(),
                builtInWidgets = sp.getStringSet(K_BUILT_IN, null)?.toSet() ?: d.builtInWidgets,
                appWidgetIds = sp.getString(K_APP_WIDGETS, "").orEmpty().split(',').mapNotNull { it.toIntOrNull() },
                note = sp.getString(K_NOTE, "").orEmpty(),
                driveApps = sp.list(K_DRIVE_APPS),
                scene = sp.getString(K_SCENE, null) ?: d.scene,
                effect = sp.enum(K_EFFECT, d.effect),
            )
        }
    }
}
