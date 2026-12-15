package io.github.rayalavcp.enclave.ui

import android.content.Intent
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import kotlinx.coroutines.delay
import java.util.Date

/** Time and date. Tap the time to open the alarm clock app. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun Clock(modifier: Modifier = Modifier, showDate: Boolean = true, onLongClick: () -> Unit = {}) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000 - now % 60_000) // wake at the start of each minute
        }
    }

    val date = Date(now)
    val day = DateFormat.format("EEEE, d MMMM", date).toString()

    Column(modifier) {
        TimeText(
            now, LocalPalette.current.text, 56.sp,
            Modifier.combinedClickable(
                onClick = {
                    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                },
                onLongClick = onLongClick,
            ),
        )
        if (showDate) Text(day, color = LocalPalette.current.dim, fontSize = 16.sp)
    }
}

/**
 * The time on one line: big hours and minutes, with a small AM/PM beside them on
 * 12-hour phones (follows the phone's 12/24-hour setting).
 */
@Composable
fun TimeText(now: Long, color: Color, size: TextUnit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val date = Date(now)
    val is24 = DateFormat.is24HourFormat(context)
    val hm = DateFormat.format(if (is24) "HH:mm" else "h:mm", date).toString()
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(hm, color = color, fontSize = size, fontWeight = FontWeight.Light, maxLines = 1, softWrap = false)
        if (!is24) {
            Text(
                DateFormat.format("a", date).toString().uppercase(), color = color.copy(alpha = 0.7f),
                fontSize = size * 0.3f, maxLines = 1, softWrap = false,
                modifier = Modifier.padding(start = 6.dp, bottom = (size.value * 0.16f).dp),
            )
        }
    }
}
