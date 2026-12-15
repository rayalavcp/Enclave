package io.github.rayalavcp.enclave.ui

import android.graphics.Rect
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.rayalavcp.enclave.data.Settings

/** Sizes and feedback shared by every app row and tile. */
data class Feel(val iconSize: Dp = 32.dp, val rowPadding: Dp = 9.dp, val haptics: Boolean = true) {
    companion object {
        fun of(s: Settings) = Feel(s.iconSize.dp.dp, s.spacing.dp.dp, s.haptics)
    }
}

val LocalFeel = staticCompositionLocalOf { Feel() }

/**
 * Tap and long-press for an app: it shrinks a little while pressed and springs back,
 * gives a small buzz on long-press (if haptics are on), and records where it was
 * so the app can zoom open from it.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.appPress(onClick: () -> Unit, onLongClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "press")
    val haptic = LocalHapticFeedback.current
    val feel = LocalFeel.current
    var bounds by remember { mutableStateOf<Rect?>(null) }
    this
        .trackBounds { bounds = it }
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = source, indication = null,
            onClick = { bounds?.let(LaunchOrigin::set); onClick() },
            onLongClick = { if (feel.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress); onLongClick() },
        )
}
