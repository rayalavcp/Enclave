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

data class Settings(
    val themeId: String,
    /** App keys ([AppEntry.key]) in the quick launch bar, in order. */
    val quickBar: List<String>,
    val builtInWidgets: Set<String>,
    /** Android app-widget ids hosted on the home screen, in order. */
    val appWidgetIds: List<Int>,
    val note: String,
)

/** Small settings store on SharedPreferences, exposed as a StateFlow. */
class LauncherPrefs(context: Context) {
    private val sp = context.getSharedPreferences("enclave", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private fun read() = Settings(
        themeId = sp.getString(K_THEME, null) ?: DEFAULT_THEME,
        quickBar = sp.getString(K_QUICK_BAR, "").orEmpty().split('\n').filter { it.isNotBlank() },
        builtInWidgets = sp.getStringSet(K_BUILT_IN, null)?.toSet() ?: emptySet(),
        appWidgetIds = sp.getString(K_APP_WIDGETS, "").orEmpty().split(',').mapNotNull { it.toIntOrNull() },
        note = sp.getString(K_NOTE, "").orEmpty(),
    )

    private fun update(block: SharedPreferences.Editor.() -> Unit) {
        sp.edit().apply(block).apply()
        _settings.value = read()
    }

    fun setTheme(id: String) = update { putString(K_THEME, id) }

    /** Adds or removes [key]. Returns false if the bar is already full. */
    fun toggleQuickBar(key: String): Boolean {
        val current = settings.value.quickBar
        val next = when {
            key in current -> current - key
            current.size >= QUICK_BAR_MAX -> return false
            else -> current + key
        }
        update { putString(K_QUICK_BAR, next.joinToString("\n")) }
        return true
    }

    fun setBuiltInWidget(id: String, on: Boolean) = update {
        val next = settings.value.builtInWidgets.let { if (on) it + id else it - id }
        putStringSet(K_BUILT_IN, next)
    }

    fun addAppWidget(id: Int) = update {
        putString(K_APP_WIDGETS, (settings.value.appWidgetIds + id).joinToString(","))
    }

    fun removeAppWidget(id: Int) = update {
        putString(K_APP_WIDGETS, (settings.value.appWidgetIds - id).joinToString(","))
    }

    fun setNote(text: String) = update { putString(K_NOTE, text) }

    companion object {
        const val QUICK_BAR_MAX = 5
        const val DEFAULT_THEME = "moon"
        private const val K_THEME = "theme"
        private const val K_QUICK_BAR = "quick_bar"
        private const val K_BUILT_IN = "built_in_widgets"
        private const val K_APP_WIDGETS = "app_widgets"
        private const val K_NOTE = "note"
    }
}
