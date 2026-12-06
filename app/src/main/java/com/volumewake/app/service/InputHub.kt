package com.volumewake.app.service

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import com.volumewake.app.AppContainer
import com.volumewake.app.core.AppSettings
import com.volumewake.app.core.Gesture
import com.volumewake.app.core.GestureType
import com.volumewake.app.core.InputSource
import com.volumewake.app.core.TriggerAction
import com.volumewake.app.core.TriggerEngine
import com.volumewake.app.core.TriggerGate
import com.volumewake.app.core.VolumeKey
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Receives raw volume-key input from two independent sources and turns it into gestures.
 *
 *  1. PRIMARY - the accessibility key filter. It reports real key-down / key-up events (also with
 *     the screen off), so every gesture is supported and keys can be swallowed.
 *  2. FALLBACK - a MediaSession remote-volume provider ([MediaKeepAlive]). Some phones do not
 *     deliver key events to accessibility services while the screen is off, but Android still routes
 *     volume keys to the active media session. It only reports "volume adjusted" (no key-up), so
 *     it is converted to approximate taps/holds. Single and double presses work well; long
 *     press is best-effort.
 *
 * When both sources fire for the same physical press the accessibility one wins ([A11Y_PRIORITY_MS]).
 * Everything runs on the main thread.
 */
class InputHub(private val c: AppContainer) {

    private val handler = Handler(Looper.getMainLooper())
    private var source = InputSource.ACCESSIBILITY

    private val engine = TriggerEngine(onGesture = { onGesture(it) })

    private var lastA11yKeyAt = Long.MIN_VALUE / 4
    private val consumedDown = BooleanArray(2)

    // fallback (media session) bookkeeping, indexed by VolumeKey.ordinal
    private val lastMediaAt = LongArray(2) { Long.MIN_VALUE / 4 }
    private val mediaDown = BooleanArray(2)
    private val releaseRunnables = arrayOf(
        Runnable { releaseMediaKey(VolumeKey.UP) },
        Runnable { releaseMediaKey(VolumeKey.DOWN) },
    )

    private val tickRunnable = Runnable {
        safely { engine.tick(SystemClock.uptimeMillis()) }
        reschedule()
    }

    init {
        c.scope.launch {
            c.settings.collect { s ->
                engine.updateConfig(s.toTriggerConfig())
                reschedule()
            }
        }
    }

    // ---------------------------------------------------------------- accessibility path

    /** @return true if the event was consumed (Android must not change the volume). */
    fun onAccessibilityKey(event: KeyEvent): Boolean {
        val key = keyOf(event.keyCode) ?: return false
        return try {
            handleAccessibilityKey(key, event)
        } catch (t: Throwable) {
            Log.e(TAG, "key handling failed", t)
            false
        }
    }

    private fun handleAccessibilityKey(key: VolumeKey, event: KeyEvent): Boolean {
        val s = c.settings.value
        val now = SystemClock.uptimeMillis()
        val idx = key.ordinal
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (!s.serviceEnabled) return false
                lastA11yKeyAt = now
                c.actions.holdCpu(HOLD_CPU_MS)
                // Auto-repeat of a held key: keep the original down/consume decision.
                if (event.repeatCount > 0) return consumedDown[idx]
                if (!isAllowedNow(s)) {
                    consumedDown[idx] = false
                    return false
                }
                source = InputSource.ACCESSIBILITY
                engine.onKeyDown(key, now, isRepeat = false)
                reschedule()
                val block = TriggerGate.shouldBlockKey(s, key, c.actions.isScreenOn())
                consumedDown[idx] = block
                return block
            }
            KeyEvent.ACTION_UP -> {
                lastA11yKeyAt = now
                source = InputSource.ACCESSIBILITY
                engine.onKeyUp(key, now)
                reschedule()
                val consumed = consumedDown[idx]
                consumedDown[idx] = false
                return consumed
            }
        }
        return false
    }

    // ---------------------------------------------------------------- media-session path

    /** Called (on the main thread) when the media session reports a volume adjustment. */
    fun onMediaAdjust(key: VolumeKey) {
        safely {
            val now = SystemClock.uptimeMillis()
            // The accessibility filter sees the key first; ignore the duplicate.
            if (now - lastA11yKeyAt < A11Y_PRIORITY_MS) return@safely
            val s = c.settings.value
            if (!s.serviceEnabled) return@safely
            c.actions.holdCpu(HOLD_CPU_MS)

            val idx = key.ordinal
            val gap = now - lastMediaAt[idx]
            lastMediaAt[idx] = now
            if (!isAllowedNow(s)) return@safely
            source = InputSource.MEDIA_SESSION

            if (mediaDown[idx] && gap < REPEAT_GAP_MS) {
                // Rapid events while held = key auto-repeat.
                engine.onKeyDown(key, now, isRepeat = true)
            } else {
                if (mediaDown[idx]) engine.onKeyUp(key, now) // previous press ended
                engine.onKeyDown(key, now, isRepeat = false)
                mediaDown[idx] = true
            }
            handler.removeCallbacks(releaseRunnables[idx])
            handler.postDelayed(releaseRunnables[idx], RELEASE_AFTER_MS)
            reschedule()
        }
    }

    private fun releaseMediaKey(key: VolumeKey) {
        safely {
            val idx = key.ordinal
            if (!mediaDown[idx]) return@safely
            mediaDown[idx] = false
            source = InputSource.MEDIA_SESSION
            engine.onKeyUp(key, SystemClock.uptimeMillis())
            reschedule()
        }
    }

    // ---------------------------------------------------------------- shared

    /** Forget any half-finished gesture (screen state changed, service restarted). */
    fun reset() {
        engine.reset()
        consumedDown.fill(false)
        mediaDown.fill(false)
        handler.removeCallbacks(tickRunnable)
    }

    /** Active hours, calls and media playback. */
    fun isAllowedNow(s: AppSettings = c.settings.value): Boolean {
        val cal = Calendar.getInstance()
        val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val day = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Monday = 0 ... Sunday = 6
        return TriggerGate.isAllowed(
            s = s,
            minuteOfDay = minute,
            dayIndex = day,
            inCall = s.disableDuringCalls && c.actions.isInCall(),
            otherMediaPlaying = s.disableDuringMedia && c.actions.isOtherMediaPlaying(),
        )
    }

    private fun onGesture(g: Gesture) {
        val s = c.settings.value
        val action = when (g.type) {
            GestureType.SINGLE -> s.singleAction
            GestureType.DOUBLE -> s.doubleAction
            GestureType.LONG -> s.longAction
            GestureType.BOTH -> s.bothAction
        }
        if (action == TriggerAction.NONE) return

        if (c.runtime.testMode.value) {
            c.runtime.lastGesture.value = GestureEvent(g, source, System.currentTimeMillis(), executed = false)
            return
        }
        val allowed = isAllowedNow(s)
        val ok = allowed && c.actions.run(action, s.haptic)
        c.runtime.lastGesture.value = GestureEvent(g, source, System.currentTimeMillis(), executed = ok)
        if (allowed) {
            c.scope.launch { c.statsRepo.record(g.type, ok) }
        }
    }

    private fun reschedule() {
        handler.removeCallbacks(tickRunnable)
        val deadline = engine.nextDeadline() ?: return
        val delay = (deadline - SystemClock.uptimeMillis()).coerceAtLeast(1L)
        handler.postDelayed(tickRunnable, delay)
    }

    private fun keyOf(keyCode: Int): VolumeKey? = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> VolumeKey.UP
        KeyEvent.KEYCODE_VOLUME_DOWN -> VolumeKey.DOWN
        else -> null
    }

    private inline fun safely(block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            Log.e(TAG, "input handling failed", t)
        }
    }

    private companion object {
        const val TAG = "VolumeWake"
        const val HOLD_CPU_MS = 2_500L
        const val A11Y_PRIORITY_MS = 1_500L
        const val REPEAT_GAP_MS = 130L
        const val RELEASE_AFTER_MS = 250L
    }
}
