package io.github.rayalavcp.enclave.ui

import android.app.ActivityOptions
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import java.lang.ref.WeakReference

/**
 * Where on screen an app was tapped, so it can open with a zoom out of its icon
 * (the way the phone's own launcher does it).
 */
object LaunchOrigin {
    private var view = WeakReference<View>(null)
    private var pending: Rect? = null

    fun attach(v: View) { view = WeakReference(v) }

    /** Remembers [bounds] for the next launch. */
    fun set(bounds: Rect) { pending = bounds }

    /** The bounds and animation for the launch about to happen (and forgets them). */
    fun take(animate: Boolean): Pair<Rect?, Bundle?> {
        val r = pending.also { pending = null } ?: return null to null
        val v = view.get()
        if (!animate || v == null) return r to null
        return r to ActivityOptions.makeScaleUpAnimation(v, r.left, r.top, r.width(), r.height()).toBundle()
    }
}

/** Records this element's on-screen bounds; call [LaunchOrigin.set] from its click with them. */
fun Modifier.trackBounds(onBounds: (Rect) -> Unit) = onGloballyPositioned { c ->
    val b = c.boundsInWindow()
    onBounds(Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt()))
}
