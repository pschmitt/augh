package dev.pschmitt.augh

import android.content.Context
import android.provider.Settings
import android.view.OrientationEventListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long the phone has to be held a new way before it counts. */
private const val TURN_SETTLE_MILLIS = 180L

/** Whether a phone at [degrees] is held sideways, or null when that is not clear. */
internal fun heldSideways(degrees: Int): Boolean? =
    when (degrees) {
        in 0..30,
        in 330..359 -> false
        in 60..120,
        in 240..300 -> true
        else -> null
    }

/**
 * Tells turns of the phone from how it happens to be held: only a phone that was seen upright
 * before is being turned sideways.
 */
internal class TurnTracker {
    private var sideways: Boolean? = null

    /** True when [now] is a turn. */
    fun turned(now: Boolean): Boolean {
        val before = sideways
        sideways = now
        return before != null && before != now
    }
}

internal fun autoRotates(context: Context): Boolean =
    Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1

/**
 * Watches how the phone is held while [active] and Android may rotate the screen. The screen itself
 * keeps its orientation, so neither closing a sign nor opening the editor sideways shows one.
 */
@Composable
internal fun TurnEffect(active: Boolean, onHeld: (sideways: Boolean, turned: Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report by rememberUpdatedState(onHeld)
    val tracker = remember { TurnTracker() }
    DisposableEffect(active) {
        var candidate: Boolean? = null
        var settling: Job? = null
        val listener =
            object : OrientationEventListener(context) {
                override fun onOrientationChanged(orientation: Int) {
                    val now = heldSideways(orientation)
                    if (now == candidate) return
                    candidate = now
                    settling?.cancel()
                    if (now == null) return
                    settling = scope.launch {
                        delay(TURN_SETTLE_MILLIS)
                        if (autoRotates(context)) report(now, tracker.turned(now))
                    }
                }
            }
        if (active && listener.canDetectOrientation()) listener.enable()
        onDispose {
            settling?.cancel()
            listener.disable()
        }
    }
}
