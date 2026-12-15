package io.github.rayalavcp.enclave.drive

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayalavcp.enclave.data.AppEntry
import io.github.rayalavcp.enclave.data.ProfileKind
import io.github.rayalavcp.enclave.ui.AppIcon
import io.github.rayalavcp.enclave.ui.TimeText
import io.github.rayalavcp.enclave.ui.LauncherState
import kotlinx.coroutines.delay
import java.util.Date

private val DriveBg = Color(0xFF0B0F13)
private val Tile = Color(0xFF1A2129)
private val DriveText = Color(0xFFF4F7FA)
private val DriveDim = Color(0xFF9AA8B5)
private val ExitColor = Color(0xFF3A4652)

/** Picks maps, music, phone and messages when the user hasn't chosen drive apps. */
object DriveDefaults {
    fun pick(context: Context, state: LauncherState): List<AppEntry> {
        val pm = context.packageManager
        val personal = state.apps.filter { it.profileKind == ProfileKind.PERSONAL }
        fun byCategory(category: String) =
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category)
        val intents = listOf(
            byCategory(Intent.CATEGORY_APP_MAPS),
            byCategory(Intent.CATEGORY_APP_MUSIC),
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
            byCategory(Intent.CATEGORY_APP_MESSAGING),
        )
        return intents.mapNotNull { intent ->
            val pkg = pm.resolveActivity(intent, 0)?.activityInfo?.packageName
                ?: pm.queryIntentActivities(intent, 0).firstOrNull()?.activityInfo?.packageName
            personal.firstOrNull { it.component.packageName == pkg }
        }.distinctBy { it.key }
    }
}

/** Big-button screen for driving: large clock, up to six large tiles, keeps the screen on. */
@Composable
fun DriveScreen(apps: List<AppEntry>, customised: Boolean, onLaunch: (AppEntry) -> Unit, onExit: () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Column(Modifier.fillMaxSize().background(DriveBg).systemBarsPadding().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                DriveClock()
                Text("Drive mode", color = DriveDim, fontSize = 18.sp)
            }
            Button(
                onClick = onExit,
                colors = ButtonDefaults.buttonColors(containerColor = ExitColor, contentColor = DriveText),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 18.dp),
                shape = RoundedCornerShape(28.dp),
            ) { Text("Exit", fontSize = 22.sp, fontWeight = FontWeight.Medium) }
        }
        Spacer(Modifier.height(24.dp))

        if (apps.isEmpty()) {
            Text("No apps yet. In All apps, long-press an app and choose Add to drive mode.",
                color = DriveDim, fontSize = 20.sp, lineHeight = 28.sp)
        }
        // Two big tiles per row.
        apps.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f, fill = false).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { app -> DriveTile(app, onLaunch, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.weight(1f))
        if (!customised && apps.isNotEmpty()) {
            Text("Chosen automatically. Long-press an app in All apps → Add to drive mode to pick your own.",
                color = DriveDim, fontSize = 14.sp)
        }
    }
}

@Composable
private fun DriveTile(app: AppEntry, onLaunch: (AppEntry) -> Unit, modifier: Modifier) {
    Column(
        modifier.height(150.dp).clip(RoundedCornerShape(28.dp)).background(Tile)
            .clickable { onLaunch(app) }.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIcon(app, 60.dp, letterSize = 26.sp)
        Spacer(Modifier.height(12.dp))
        Text(app.label, color = DriveText, fontSize = 22.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DriveClock() {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { now = System.currentTimeMillis(); delay(60_000 - now % 60_000) }
    }
    TimeText(now, DriveText, 64.sp)
}
