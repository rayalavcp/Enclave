package io.github.rayalavcp.enclave.widgets

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.github.rayalavcp.enclave.data.BuiltInWidget
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
import java.util.Date

/** Enclave's own one-line widgets, shown under the clock. */
@Composable
fun BuiltInWidgets(enabled: Set<String>, note: String) {
    Column {
        if (BuiltInWidget.BATTERY in enabled) BatteryWidget()
        if (BuiltInWidget.ALARM in enabled) AlarmWidget()
        if (BuiltInWidget.NOTE in enabled && note.isNotBlank()) WidgetLine(note)
    }
}

@Composable
fun WidgetLine(text: String) {
    Text(text, color = LocalPalette.current.dim, fontSize = 15.sp, modifier = Modifier.padding(vertical = 2.dp))
}

@Composable
private fun BatteryWidget() {
    var text by remember { mutableStateOf<String?>(null) }
    BroadcastEffect(IntentFilter(Intent.ACTION_BATTERY_CHANGED)) { intent ->
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        if (level >= 0 && scale > 0) {
            text = "Battery ${level * 100 / scale}%" + if (charging) " · charging" else ""
        }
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
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            ?.let { current(it) }
        onDispose { context.unregisterReceiver(receiver) }
    }
}
