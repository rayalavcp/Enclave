package io.github.rayalavcp.enclave.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Built-in widget ids. */
object BuiltInWidget {
    const val WEATHER = "weather"
    const val EVENT = "event"
    const val ALARM = "alarm"
    const val BATTERY = "battery"
    const val COUNTDOWN = "countdown"
    const val WORLD_CLOCK = "world_clock"
    const val NOTE = "note"
    const val FLASHLIGHT = "flashlight"
    const val SCREEN_TIME = "screen_time"
    /** In the order they appear under the clock. */
    val all = listOf(
        WEATHER to "Weather", EVENT to "Next calendar event", ALARM to "Next alarm", BATTERY to "Battery",
        COUNTDOWN to "Countdown", WORLD_CLOCK to "World clock", NOTE to "Note", FLASHLIGHT to "Flashlight",
        SCREEN_TIME to "Screen time today",
    )
}

enum class WallpaperSource(val label: String) { ENCLAVE("Enclave scene"), PHOTO("My photo"), PHONE("Phone's wallpaper") }
enum class HomeStyle(val label: String) { LIST("List"), WHEEL("Wheel"), GRID("Grid") }
enum class IconSize(val label: String, val dp: Int) { SMALL("Small", 26), MEDIUM("Medium", 32), LARGE("Large", 40) }
enum class Spacing(val label: String, val dp: Int) { COMPACT("Compact", 5), NORMAL("Normal", 9), ROOMY("Roomy", 14) }
enum class DrawerLayout(val label: String) { LIST("List"), GRID("Grid") }
enum class SwipeDown(val label: String) { NOTIFICATIONS("Notifications"), SEARCH("App search"), NONE("Nothing") }
enum class DoubleTap(val label: String) { NONE("Nothing"), LOCK("Lock screen") }
enum class SwipeRight(val label: String) { NONE("Nothing"), APP("Open an app"), DRIVE("Drive mode") }
enum class Relock(val label: String, val ms: Long) { NOW("Right away", 0), SHORT("After 30 s", 30_000), LONG("After 5 min", 300_000) }

enum class TempUnit(val label: String) { AUTO("Auto"), CELSIUS("°C"), FAHRENHEIT("°F") }

/** A place for the weather widget (from city search). */
data class WeatherPlace(val name: String, val lat: Double, val lon: Double)

/** Latest weather, always stored in °C. */
data class WeatherNow(
    val tempC: Double,
    val code: Int,
    val isDay: Boolean,
    val highC: Double,
    val lowC: Double,
    val place: String,
    val fetchedAt: Long,
)

enum class Mode(val label: String) { SYSTEM("Follow phone"), LIGHT("Light"), DARK("Dark") }
enum class FontChoice(val label: String) { SANS("Sans"), LIGHT("Light"), CONDENSED("Condensed"), SERIF("Serif"), MONO("Mono") }
enum class IconPosition(val label: String) { NONE("No icons"), LEFT("Left"), RIGHT("Right") }
enum class Align(val label: String) { START("Left"), CENTER("Centre"), END("Right") }
enum class QuickBarPosition(val label: String) { BOTTOM("Bottom"), TOP("Under clock"), HIDDEN("Hidden") }
enum class Effect(val label: String) {
    NONE("None"), WEATHER("Match weather"), RAIN("Rain"), SNOW("Snow"), FOG("Fog"), STARS("Stars"), FIREFLIES("Fireflies")
}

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
    val showDate: Boolean = true,
    val homeStyle: HomeStyle = HomeStyle.LIST,
    val iconSize: IconSize = IconSize.MEDIUM,
    val spacing: Spacing = Spacing.NORMAL,
    val hideStatusBar: Boolean = false,
    // App drawer
    val drawerLayout: DrawerLayout = DrawerLayout.LIST,
    val drawerKeyboard: Boolean = false,
    val drawerScrubber: Boolean = true,
    val showRecents: Boolean = true,
    /** App keys opened from Enclave, newest first. */
    val recentApps: List<String> = emptyList(),
    /** App keys hidden from All apps. */
    val hiddenApps: Set<String> = emptySet(),
    // Gestures & feel
    val swipeDown: SwipeDown = SwipeDown.NOTIFICATIONS,
    val doubleTap: DoubleTap = DoubleTap.NONE,
    val swipeRight: SwipeRight = SwipeRight.NONE,
    /** App key opened by swipe right, when [swipeRight] is APP. */
    val swipeRightApp: String? = null,
    /** App key → the name the user gave it. */
    val customLabels: Map<String, String> = emptyMap(),
    // Search
    val searchAutoOpen: Boolean = false,
    val searchWeb: Boolean = true,
    // Updates
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheck: Long = 0,
    /** Recent apps used before this time are not shown. */
    val recentsClearedAt: Long = 0,
    val haptics: Boolean = true,
    val openAnimation: Boolean = true,
    // Work
    val relock: Relock = Relock.SHORT,
    /** False until the first-run setup has been finished. */
    val setupDone: Boolean = false,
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
    /** null = use the phone's approximate location. */
    val weatherPlace: WeatherPlace? = null,
    val tempUnit: TempUnit = TempUnit.AUTO,
    val weather: WeatherNow? = null,
    val countdownLabel: String = "",
    /** Days since 1970-01-01 (java.time epoch day); null = not set. */
    val countdownDay: Long? = null,
    /** java.time zone id, e.g. "Europe/London"; null = not set. */
    val worldZone: String? = null,
    // Drive mode
    /** App keys for drive mode; empty = pick maps/music/phone/messages automatically. */
    val driveApps: List<String> = emptyList(),
    // Live wallpaper
    val scene: String = "sea",
    val effect: Effect = Effect.NONE,
    val wallpaperSource: WallpaperSource = WallpaperSource.ENCLAVE,
    /** 0 (none) to 0.6: darkens the wallpaper so text stays readable. */
    val wallpaperDim: Float = 0f,
    val animateWallpaper: Boolean = true,
    /** Changes whenever a new photo is chosen (so it's reloaded). */
    val photoVersion: Long = 0,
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
    fun setSetupDone(done: Boolean) = update { putBoolean(K_SETUP_DONE, done) }
    fun setShowDate(on: Boolean) = update { putBoolean(K_DATE, on) }
    fun setHomeStyle(v: HomeStyle) = update { putString(K_HOME_STYLE, v.name) }
    fun setIconSize(v: IconSize) = update { putString(K_ICON_SIZE, v.name) }
    fun setSpacing(v: Spacing) = update { putString(K_SPACING, v.name) }
    fun setHideStatusBar(on: Boolean) = update { putBoolean(K_HIDE_STATUS, on) }

    // App drawer
    fun setDrawerLayout(v: DrawerLayout) = update { putString(K_DRAWER_LAYOUT, v.name) }
    fun setDrawerKeyboard(on: Boolean) = update { putBoolean(K_DRAWER_KEYBOARD, on) }
    fun setDrawerScrubber(on: Boolean) = update { putBoolean(K_DRAWER_SCRUBBER, on) }
    fun setShowRecents(on: Boolean) = update { putBoolean(K_SHOW_RECENTS, on) }
    fun addRecent(key: String) = update { putList(K_RECENTS, (listOf(key) + settings.value.recentApps.filter { it != key }).take(RECENTS_MAX)) }
    fun clearRecents() = update { remove(K_RECENTS); putLong(K_RECENTS_CLEARED, System.currentTimeMillis()) }
    fun setHidden(key: String, hidden: Boolean) = update {
        putStringSet(K_HIDDEN, settings.value.hiddenApps.let { if (hidden) it + key else it - key })
    }

    // Gestures & feel
    fun setSwipeDown(v: SwipeDown) = update { putString(K_SWIPE_DOWN, v.name) }
    fun setDoubleTap(v: DoubleTap) = update { putString(K_DOUBLE_TAP, v.name) }
    fun setSwipeRight(v: SwipeRight, appKey: String? = settings.value.swipeRightApp) = update {
        putString(K_SWIPE_RIGHT, v.name)
        if (appKey == null) remove(K_SWIPE_RIGHT_APP) else putString(K_SWIPE_RIGHT_APP, appKey)
    }
    /** A blank [label] goes back to the app's own name. */
    fun setCustomLabel(key: String, label: String?) {
        val clean = label?.trim()?.replace(Regex("[\\t\\n\\r]"), " ")?.take(40)
        val map = settings.value.customLabels.toMutableMap()
        if (clean.isNullOrBlank()) map.remove(key) else map[key] = clean
        update { putList(K_LABELS, map.map { (k, v) -> "$k\t$v" }) }
    }
    fun setSearchAutoOpen(on: Boolean) = update { putBoolean(K_SEARCH_AUTO, on) }
    fun setSearchWeb(on: Boolean) = update { putBoolean(K_SEARCH_WEB, on) }
    fun setAutoCheckUpdates(on: Boolean) = update { putBoolean(K_AUTO_UPDATES, on) }
    fun updateChecked(at: Long = System.currentTimeMillis()) = update { putLong(K_LAST_UPDATE_CHECK, at) }
    fun setHaptics(on: Boolean) = update { putBoolean(K_HAPTICS, on) }
    fun setOpenAnimation(on: Boolean) = update { putBoolean(K_OPEN_ANIM, on) }
    fun setRelock(v: Relock) = update { putString(K_RELOCK, v.name) }

    // Wallpaper source
    fun setWallpaperSource(v: WallpaperSource) = update { putString(K_WP_SOURCE, v.name) }
    fun setWallpaperDim(v: Float) = update { putFloat(K_WP_DIM, v) }
    fun setAnimateWallpaper(on: Boolean) = update { putBoolean(K_WP_ANIMATE, on) }
    fun photoChosen() = update { putLong(K_PHOTO_VERSION, System.currentTimeMillis()); putString(K_WP_SOURCE, WallpaperSource.PHOTO.name) }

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

    fun setWeatherPlace(p: WeatherPlace?) = update {
        if (p == null) { remove(K_W_PLACE); remove(K_W_LAT); remove(K_W_LON) }
        else { putString(K_W_PLACE, p.name); putString(K_W_LAT, p.lat.toString()); putString(K_W_LON, p.lon.toString()) }
        remove(K_WEATHER) // fetch again for the new place
    }
    fun setTempUnit(u: TempUnit) = update { putString(K_TEMP_UNIT, u.name) }
    fun setWeather(w: WeatherNow) = update {
        putString(K_WEATHER, listOf(w.tempC, w.code, w.isDay, w.highC, w.lowC, w.fetchedAt, w.place).joinToString("\t"))
    }
    fun setCountdown(label: String, day: Long?) = update {
        putString(K_COUNTDOWN_LABEL, label)
        if (day == null) remove(K_COUNTDOWN_DAY) else putLong(K_COUNTDOWN_DAY, day)
    }
    fun setWorldZone(zone: String?) = update { if (zone == null) remove(K_WORLD_ZONE) else putString(K_WORLD_ZONE, zone) }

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
        private const val K_SETUP_DONE = "setup_done"
        private const val K_DATE = "show_date"
        private const val K_HOME_STYLE = "home_style"
        private const val K_ICON_SIZE = "icon_size"
        private const val K_SPACING = "spacing"
        private const val K_HIDE_STATUS = "hide_status_bar"
        private const val K_DRAWER_LAYOUT = "drawer_layout"
        private const val K_DRAWER_KEYBOARD = "drawer_keyboard"
        private const val K_DRAWER_SCRUBBER = "drawer_scrubber"
        private const val K_SHOW_RECENTS = "show_recents"
        private const val K_RECENTS = "recent_apps"
        private const val K_HIDDEN = "hidden_apps"
        private const val K_SWIPE_DOWN = "swipe_down"
        private const val K_HAPTICS = "haptics"
        private const val K_DOUBLE_TAP = "double_tap"
        private const val K_SWIPE_RIGHT = "swipe_right"
        private const val K_SWIPE_RIGHT_APP = "swipe_right_app"
        private const val K_LABELS = "custom_labels"
        private const val K_SEARCH_AUTO = "search_auto_open"
        private const val K_SEARCH_WEB = "search_web"
        private const val K_AUTO_UPDATES = "auto_check_updates"
        private const val K_LAST_UPDATE_CHECK = "last_update_check"
        private const val K_RECENTS_CLEARED = "recents_cleared_at"
        private const val K_OPEN_ANIM = "open_animation"
        private const val K_RELOCK = "relock"
        private const val K_WP_SOURCE = "wallpaper_source"
        private const val K_WP_DIM = "wallpaper_dim"
        private const val K_WP_ANIMATE = "wallpaper_animate"
        private const val K_PHOTO_VERSION = "photo_version"
        const val RECENTS_MAX = 8
        private const val K_HOME_APPS = "home_apps"
        private const val K_QUICK_BAR = "quick_bar"
        private const val K_ICON_PACK = "icon_pack"
        private const val K_CUSTOM_ICONS = "custom_icons"
        private const val K_BUILT_IN = "built_in_widgets"
        private const val K_APP_WIDGETS = "app_widgets"
        private const val K_NOTE = "note"
        private const val K_W_PLACE = "weather_place"
        private const val K_W_LAT = "weather_lat"
        private const val K_W_LON = "weather_lon"
        private const val K_TEMP_UNIT = "temp_unit"
        private const val K_WEATHER = "weather"
        private const val K_COUNTDOWN_LABEL = "countdown_label"
        private const val K_COUNTDOWN_DAY = "countdown_day"
        private const val K_WORLD_ZONE = "world_zone"
        private const val K_DRIVE_APPS = "drive_apps"
        private const val K_SCENE = "scene"
        private const val K_EFFECT = "effect"


        private inline fun <reified E : Enum<E>> SharedPreferences.enum(key: String, default: E): E =
            getString(key, null)?.let { s -> enumValues<E>().firstOrNull { it.name == s } } ?: default

        private fun SharedPreferences.list(key: String) =
            getString(key, "").orEmpty().split('\n').filter { it.isNotBlank() }

        /** Reads every setting from storage. */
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
                setupDone = sp.getBoolean(K_SETUP_DONE, d.setupDone),
                showDate = sp.getBoolean(K_DATE, d.showDate),
                homeStyle = sp.enum(K_HOME_STYLE, d.homeStyle),
                iconSize = sp.enum(K_ICON_SIZE, d.iconSize),
                spacing = sp.enum(K_SPACING, d.spacing),
                hideStatusBar = sp.getBoolean(K_HIDE_STATUS, d.hideStatusBar),
                drawerLayout = sp.enum(K_DRAWER_LAYOUT, d.drawerLayout),
                drawerKeyboard = sp.getBoolean(K_DRAWER_KEYBOARD, d.drawerKeyboard),
                drawerScrubber = sp.getBoolean(K_DRAWER_SCRUBBER, d.drawerScrubber),
                showRecents = sp.getBoolean(K_SHOW_RECENTS, d.showRecents),
                recentApps = sp.list(K_RECENTS),
                hiddenApps = sp.getStringSet(K_HIDDEN, null)?.toSet() ?: d.hiddenApps,
                swipeDown = sp.enum(K_SWIPE_DOWN, d.swipeDown),
                doubleTap = sp.enum(K_DOUBLE_TAP, d.doubleTap),
                swipeRight = sp.enum(K_SWIPE_RIGHT, d.swipeRight),
                swipeRightApp = sp.getString(K_SWIPE_RIGHT_APP, null),
                customLabels = sp.list(K_LABELS).mapNotNull { line ->
                    line.split('\t').takeIf { it.size == 2 }?.let { it[0] to it[1] }
                }.toMap(),
                searchAutoOpen = sp.getBoolean(K_SEARCH_AUTO, d.searchAutoOpen),
                searchWeb = sp.getBoolean(K_SEARCH_WEB, d.searchWeb),
                autoCheckUpdates = sp.getBoolean(K_AUTO_UPDATES, d.autoCheckUpdates),
                lastUpdateCheck = sp.getLong(K_LAST_UPDATE_CHECK, d.lastUpdateCheck),
                recentsClearedAt = sp.getLong(K_RECENTS_CLEARED, 0),
                haptics = sp.getBoolean(K_HAPTICS, d.haptics),
                openAnimation = sp.getBoolean(K_OPEN_ANIM, d.openAnimation),
                relock = sp.enum(K_RELOCK, d.relock),
                wallpaperSource = sp.enum(K_WP_SOURCE, d.wallpaperSource),
                wallpaperDim = sp.getFloat(K_WP_DIM, d.wallpaperDim),
                animateWallpaper = sp.getBoolean(K_WP_ANIMATE, d.animateWallpaper),
                photoVersion = sp.getLong(K_PHOTO_VERSION, d.photoVersion),
                homeApps = sp.list(K_HOME_APPS),
                quickBar = sp.list(K_QUICK_BAR),
                iconPack = sp.getString(K_ICON_PACK, null) ?: d.iconPack,
                customIcons = sp.list(K_CUSTOM_ICONS).mapNotNull { line ->
                    line.split('\t').takeIf { it.size == 2 }?.let { it[0] to it[1] }
                }.toMap(),
                builtInWidgets = sp.getStringSet(K_BUILT_IN, null)?.toSet() ?: d.builtInWidgets,
                appWidgetIds = sp.getString(K_APP_WIDGETS, "").orEmpty().split(',').mapNotNull { it.toIntOrNull() },
                note = sp.getString(K_NOTE, "").orEmpty(),
                weatherPlace = sp.getString(K_W_PLACE, null)?.let { name ->
                    val lat = sp.getString(K_W_LAT, null)?.toDoubleOrNull()
                    val lon = sp.getString(K_W_LON, null)?.toDoubleOrNull()
                    if (lat != null && lon != null) WeatherPlace(name, lat, lon) else null
                },
                tempUnit = sp.enum(K_TEMP_UNIT, d.tempUnit),
                weather = sp.getString(K_WEATHER, null)?.split('\t')?.takeIf { it.size == 7 }?.let { f ->
                    runCatching {
                        WeatherNow(f[0].toDouble(), f[1].toInt(), f[2].toBoolean(), f[3].toDouble(), f[4].toDouble(), f[6], f[5].toLong())
                    }.getOrNull()
                },
                countdownLabel = sp.getString(K_COUNTDOWN_LABEL, "").orEmpty(),
                countdownDay = if (sp.contains(K_COUNTDOWN_DAY)) sp.getLong(K_COUNTDOWN_DAY, 0) else null,
                worldZone = sp.getString(K_WORLD_ZONE, null),
                driveApps = sp.list(K_DRIVE_APPS),
                scene = sp.getString(K_SCENE, null) ?: d.scene,
                effect = sp.enum(K_EFFECT, d.effect),
            )
        }
    }
}
