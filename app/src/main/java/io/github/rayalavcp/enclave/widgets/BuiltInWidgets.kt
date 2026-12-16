package io.github.rayalavcp.enclave.widgets

import io.github.rayalavcp.enclave.data.ScreenTime

import android.Manifest
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.rayalavcp.enclave.data.BuiltInWidget
import io.github.rayalavcp.enclave.data.Settings
import io.github.rayalavcp.enclave.data.WeatherNow
import io.github.rayalavcp.enclave.ui.EnclaveIcons
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
import io.github.rayalavcp.enclave.weather.Sky
import io.github.rayalavcp.enclave.weather.Temps
import io.github.rayalavcp.enclave.weather.WeatherCodes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date

/** Enclave's own one-line widgets, shown under the clock, in a fixed order. */
@Composable
fun BuiltInWidgets(s: Settings, weatherMessage: String?, onWeatherTap: () -> Unit, onAllowCalendar: () -> Unit) {
    val on = s.builtInWidgets
    // Ticks once a minute and on every return to the home screen, so lines stay current.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); tick++ } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }

    Column {
        if (BuiltInWidget.WEATHER in on) WeatherLine(s.weather, Temps.usesFahrenheit(s.tempUnit), weatherMessage, onWeatherTap)
        if (BuiltInWidget.EVENT in on) EventWidget(tick, onAllowCalendar)
        if (BuiltInWidget.ALARM in on) AlarmWidget()
        if (BuiltInWidget.BATTERY in on) BatteryWidget()
        if (BuiltInWidget.COUNTDOWN in on) countdownText(s.countdownLabel, s.countdownDay, tick)?.let { WidgetLine(it) }
        if (BuiltInWidget.WORLD_CLOCK in on) s.worldZone?.let { WorldClockWidget(it, tick) }
        if (BuiltInWidget.NOTE in on && s.note.isNotBlank()) WidgetLine(s.note)
        if (BuiltInWidget.FLASHLIGHT in on) FlashlightWidget()
        if (BuiltInWidget.SCREEN_TIME in on) ScreenTimeWidget(tick)
    }
}

@Composable
fun WidgetLine(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val palette = LocalPalette.current
    Row(modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = palette.dim, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = palette.dim, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ── Weather ────────────────────────────────────────────────

fun skyIcon(code: Int, isDay: Boolean): ImageVector = when (WeatherCodes.sky(code)) {
    Sky.CLEAR -> if (isDay) EnclaveIcons.Sun else EnclaveIcons.Moon
    Sky.PARTLY -> if (isDay) EnclaveIcons.PartlyCloudy else EnclaveIcons.Moon
    Sky.CLOUDY -> EnclaveIcons.Cloud
    Sky.FOG -> EnclaveIcons.Fog
    Sky.DRIZZLE, Sky.RAIN -> EnclaveIcons.Rain
    Sky.SNOW -> EnclaveIcons.Snow
    Sky.STORM -> EnclaveIcons.Storm
}

/** "☁ 12°  Light rain · H 15° L 8° · Berlin". Tap to refresh. */
@Composable
fun WeatherLine(w: WeatherNow?, fahrenheit: Boolean, message: String?, onTap: () -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.clickable(onClick = onTap).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (w == null) {
            Text(message ?: "Loading weather…", color = palette.dim, fontSize = 15.sp)
            return@Row
        }
        Icon(skyIcon(w.code, w.isDay), contentDescription = WeatherCodes.label(w.code), tint = palette.text, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        Text(Temps.format(w.tempC, fahrenheit), color = palette.text, fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        val parts = listOf(WeatherCodes.label(w.code), "H ${Temps.format(w.highC, fahrenheit)} L ${Temps.format(w.lowC, fahrenheit)}") +
            listOfNotNull(w.place.takeIf { it.isNotBlank() })
        Text(parts.joinToString(" · "), color = palette.dim, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ── Calendar ───────────────────────────────────────────────

data class NextEvent(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean)

private fun queryNextEvent(context: Context): NextEvent? {
    val now = System.currentTimeMillis()
    val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
        ContentUris.appendId(it, now - 86_400_000L)
        ContentUris.appendId(it, now + 7 * 86_400_000L)
    }.build()
    val cols = arrayOf(
        CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE,
        CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY,
    )
    val events = mutableListOf<NextEvent>()
    context.contentResolver.query(
        uri, cols, "${CalendarContract.Instances.END} > ? AND ${CalendarContract.Instances.VISIBLE} = 1",
        arrayOf(now.toString()), "${CalendarContract.Instances.BEGIN} ASC",
    )?.use { c ->
        while (c.moveToNext() && events.size < 20) {
            events += NextEvent(c.getLong(0), c.getString(1).orEmpty().ifBlank { "(No title)" }, c.getLong(2), c.getLong(3), c.getInt(4) == 1)
        }
    }
    // Prefer the next timed event; all-day events only when there's nothing else.
    return events.firstOrNull { !it.allDay } ?: events.firstOrNull()
}

/** "Now · Team sync", "Team sync · 2:30 PM", "Dentist · Tomorrow 9:00 AM", "Trip · Wed". */
fun eventText(e: NextEvent, context: Context, now: Long = System.currentTimeMillis()): String {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val day = if (e.allDay) Instant.ofEpochMilli(e.begin).atZone(ZoneId.of("UTC")).toLocalDate()
              else Instant.ofEpochMilli(e.begin).atZone(zone).toLocalDate()
    if (!e.allDay && e.begin <= now) return "Now · ${e.title}"
    val dayLabel = when (day) {
        today -> if (e.allDay) "Today" else ""
        today.plusDays(1) -> "Tomorrow"
        else -> day.format(DateTimeFormatter.ofPattern("EEE"))
    }
    val time = if (e.allDay) "" else DateFormat.getTimeFormat(context).format(Date(e.begin))
    return "${e.title} · ${listOf(dayLabel, time).filter { it.isNotBlank() }.joinToString(" ")}"
}

@Composable
private fun EventWidget(tick: Int, onAllowCalendar: () -> Unit) {
    val context = LocalContext.current
    val allowed = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    if (!allowed) {
        WidgetLine("Tap to show your next calendar event", Modifier.clickable(onClick = onAllowCalendar))
        return
    }
    var event by remember { mutableStateOf<NextEvent?>(null) }
    LaunchedEffect(tick) { event = withContext(Dispatchers.IO) { runCatching { queryNextEvent(context) }.getOrNull() } }
    val e = event
    if (e == null) {
        WidgetLine("No events this week")
        return
    }
    WidgetLine(eventText(e, context), Modifier.clickable {
        val intent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    })
}

// ── Countdown & world clock ────────────────────────────────

/** "12 days until Holiday", "Holiday is tomorrow", "Holiday is today", "3 days since Holiday". */
@Suppress("UNUSED_PARAMETER") // tick only forces a recompute at midnight
fun countdownText(label: String, epochDay: Long?, tick: Int = 0, today: LocalDate = LocalDate.now()): String? {
    epochDay ?: return null
    val name = label.ifBlank { "the day" }
    val days = epochDay - today.toEpochDay()
    return when {
        days > 1 -> "$days days until $name"
        days == 1L -> "${name.replaceFirstChar { it.uppercase() }} is tomorrow"
        days == 0L -> "${name.replaceFirstChar { it.uppercase() }} is today"
        days == -1L -> "1 day since $name"
        else -> "${-days} days since $name"
    }
}

/** "London" from "Europe/London", "New York" from "America/New_York". */
fun zoneCity(zone: String) = zone.substringAfterLast('/').replace('_', ' ')

@Suppress("UNUSED_PARAMETER")
@Composable
private fun WorldClockWidget(zone: String, tick: Int) {
    val context = LocalContext.current
    val id = runCatching { ZoneId.of(zone) }.getOrNull() ?: return
    val there = ZonedDateTime.now(id)
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    val dayDiff = there.toLocalDate().toEpochDay() - LocalDate.now().toEpochDay()
    val suffix = when { dayDiff > 0 -> " · tomorrow"; dayDiff < 0 -> " · yesterday"; else -> "" }
    WidgetLine("${zoneCity(zone)} ${there.format(DateTimeFormatter.ofPattern(pattern))}$suffix",
        Modifier.clickable {
            runCatching { context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        })
}

// ── Alarm, battery, flashlight ─────────────────────────────

@Composable
private fun BatteryWidget() {
    var text by remember { mutableStateOf<String?>(null) }
    BroadcastEffect(IntentFilter(Intent.ACTION_BATTERY_CHANGED)) { intent ->
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        if (level >= 0 && scale > 0) text = "Battery ${level * 100 / scale}%" + if (charging) " · charging" else ""
    }
    text?.let { WidgetLine(it) }
}

@Composable
private fun AlarmWidget() {
    val context = LocalContext.current
    fun read(): String? {
        val next = context.getSystemService(AlarmManager::class.java).nextAlarmClock ?: return null
        val date = Date(next.triggerTime)
        return "Alarm ${DateFormat.format("EEE", date)} ${DateFormat.getTimeFormat(context).format(date)}"
    }
    var text by remember { mutableStateOf(read()) }
    BroadcastEffect(IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)) { text = read() }
    text?.let { WidgetLine(it) }
}

/** Torch on/off. Needs no permission; hidden on phones without a flash. */
@Composable
private fun FlashlightWidget() {
    val context = LocalContext.current
    val cm = remember { context.getSystemService(CameraManager::class.java) }
    val cameraId = remember {
        runCatching {
            cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
    } ?: return
    var on by remember { mutableStateOf(false) }
    DisposableEffect(cameraId) {
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(id: String, enabled: Boolean) { if (id == cameraId) on = enabled }
        }
        cm.registerTorchCallback(cb, Handler(Looper.getMainLooper()))
        onDispose { cm.unregisterTorchCallback(cb) }
    }
    val palette = LocalPalette.current
    Row(
        Modifier.clickable { runCatching { cm.setTorchMode(cameraId, !on) } }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(EnclaveIcons.Torch, contentDescription = null, tint = if (on) palette.accent else palette.dim, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (on) "Flashlight on" else "Flashlight", color = if (on) palette.accent else palette.dim, fontSize = 15.sp)
    }
}

/** Registers a receiver while on screen. Delivers the sticky value at once, if there is one. */
@Composable
private fun BroadcastEffect(filter: IntentFilter, onReceive: (Intent) -> Unit) {
    val context = LocalContext.current
    val current by rememberUpdatedState(onReceive)
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = current(i)
        }
        // System broadcasts still arrive with NOT_EXPORTED.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)?.let { current(it) }
        onDispose { context.unregisterReceiver(receiver) }
    }
}

@Composable
private fun ScreenTimeWidget(tick: Int) {
    val context = LocalContext.current
    var text by remember { mutableStateOf<String?>(null) }
    var allowed by remember { mutableStateOf(true) }
    LaunchedEffect(tick) {
        val ms = withContext(Dispatchers.IO) { runCatching { ScreenTime.today(context) }.getOrNull() }
        allowed = ms != null
        text = ms?.let { "Screen time today · ${ScreenTime.format(it)}" }
    }
    if (!allowed) {
        var disclose by remember { mutableStateOf(false) }
        WidgetLine("Screen time · tap to allow usage access", Modifier.clickable { disclose = true })
        if (disclose) io.github.rayalavcp.enclave.ui.UsageAccessDisclosure(
            onAgree = {
                disclose = false
                runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            },
            onDismiss = { disclose = false },
        )
    } else text?.let { WidgetLine(it) }
}
