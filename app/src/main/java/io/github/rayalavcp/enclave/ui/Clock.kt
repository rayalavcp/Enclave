package io.github.rayalavcp.enclave.ui

import android.content.Intent
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import io.github.rayalavcp.enclave.ui.theme.LocalPalette
import androidx.compose.foundation.layout.Column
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
fun Clock(modifier: Modifier = Modifier, onLongClick: () -> Unit = {}) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000 - now % 60_000) // wake at the start of each minute
        }
    }

    val date = Date(now)
    val time = DateFormat.getTimeFormat(context).format(date) // follows the 12/24-hour setting
    val day = DateFormat.format("EEEE, d MMMM", date).toString()

    Column(modifier) {
        Text(
            time,
            color = LocalPalette.current.text,
            fontSize = 56.sp,
            fontWeight = FontWeight.Light,
            modifier = Modifier.combinedClickable(
                onClick = {
                    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                },
                onLongClick = onLongClick,
            ),
        )
        Text(day, color = LocalPalette.current.dim, fontSize = 16.sp)
    }
}
