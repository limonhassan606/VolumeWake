package com.volumewake.app.core

/**
 * Which gestures are currently bound, plus the timing parameters.
 * A null scope means "this gesture is not bound" - the engine then never waits for it,
 * so unbound gestures add zero latency to other gestures.
 */
data class TriggerConfig(
    val doubleWindowMs: Long = 400,
    val longPressMs: Long = 600,
    val bothWindowMs: Long = 150,
    val single: KeyScope? = null,
    val double: KeyScope? = null,
    val long: KeyScope? = null,
    val both: Boolean = false,
)

/**
 * Deterministic volume-key gesture recogniser.
 *
 * The engine owns no threads and no clock: the host passes the current time (any monotonic
 * millisecond clock) with every call and is responsible for calling [tick] at (or after)
 * [nextDeadline]. This makes it trivially unit-testable and safe to drive from a Handler.
 *
 * Gesture rules
 *  - A *tap* is a key down followed by an up that arrives before the long-press time.
 *  - SINGLE: one tap. If DOUBLE is bound for that key the engine waits [TriggerConfig.doubleWindowMs]
 *    for a second tap; otherwise SINGLE fires immediately on key-up.
 *  - DOUBLE: two taps of the same key inside the window.
 *  - LONG: a key held for [TriggerConfig.longPressMs]; fires while still held.
 *  - BOTH: the second key goes down within [TriggerConfig.bothWindowMs] of the first.
 *    Once BOTH fires, neither key can produce another gesture until both are released.
 *
 * All methods must be called from a single thread.
 */
class TriggerEngine(
    config: TriggerConfig = TriggerConfig(),
    private val onGesture: (Gesture) -> Unit,
) {
    var config: TriggerConfig = config
        private set

    private class KeyState {
        var down = false
        var downAt = 0L
        var longAt = NONE
        var longFired = false
        var bothConsumed = false
        var taps = 0
        var windowEnd = NONE
    }

    private val states = mapOf(VolumeKey.UP to KeyState(), VolumeKey.DOWN to KeyState())

    private fun state(key: VolumeKey): KeyState = states.getValue(key)

    /** Replace the configuration. Pending taps are discarded because their meaning may have changed. */
    fun updateConfig(newConfig: TriggerConfig) {
        if (newConfig == config) return
        config = newConfig
        for (s in states.values) {
            s.taps = 0
            s.windowEnd = NONE
            s.longAt = NONE
        }
    }

    /** Forget everything (e.g. when the screen state changes or the service restarts). */
    fun reset() {
        for (s in states.values) {
            s.down = false
            s.longFired = false
            s.bothConsumed = false
            s.taps = 0
            s.windowEnd = NONE
            s.longAt = NONE
        }
    }

    fun isDown(key: VolumeKey): Boolean = state(key).down

    /**
     * @param isRepeat true for auto-repeat events produced while the key is held.
     *        A repeat for a key the engine does not know to be down starts a hold.
     */
    fun onKeyDown(key: VolumeKey, now: Long, isRepeat: Boolean = false) {
        tick(now)
        val s = state(key)
        val o = state(key.other)

        if (s.down) {
            // Auto-repeat, or a duplicate down: nothing new. Only a very old "down" is treated as a
            // lost key-up and recovered from.
            if (isRepeat || now - s.downAt < STALE_DOWN_MS) return
            s.down = false
        }

        if (config.both && o.down && !o.bothConsumed && now - o.downAt <= config.bothWindowMs) {
            s.down = true
            s.downAt = now
            s.longFired = false
            s.bothConsumed = true
            s.longAt = NONE
            s.taps = 0
            s.windowEnd = NONE
            o.bothConsumed = true
            o.longAt = NONE
            o.taps = 0
            o.windowEnd = NONE
            onGesture(Gesture(GestureType.BOTH, null))
            return
        }

        s.down = true
        s.downAt = now
        s.longFired = false
        s.bothConsumed = false
        s.longAt = if (config.long?.covers(key) == true) now + config.longPressMs else NONE
    }

    fun onKeyUp(key: VolumeKey, now: Long) {
        tick(now)
        val s = state(key)
        if (!s.down) return

        val heldFor = now - s.downAt
        val wasBoth = s.bothConsumed
        val wasLong = s.longFired
        s.down = false
        s.longAt = NONE
        s.bothConsumed = false
        s.longFired = false

        if (wasBoth || wasLong) return
        // A key held at least as long as a long press is never a tap, even if LONG is unbound.
        if (heldFor >= config.longPressMs) return
        registerTap(key, s, now)
    }

    /** Process any deadline that has passed. Call from the host's timer. */
    fun tick(now: Long) {
        for ((key, s) in states) {
            if (s.windowEnd != NONE && now >= s.windowEnd) {
                val taps = s.taps
                s.taps = 0
                s.windowEnd = NONE
                if (taps == 1 && config.single?.covers(key) == true) {
                    onGesture(Gesture(GestureType.SINGLE, key))
                }
            }
            if (s.longAt != NONE && s.down && !s.longFired && !s.bothConsumed && now >= s.longAt) {
                s.longFired = true
                s.longAt = NONE
                onGesture(Gesture(GestureType.LONG, key))
            }
        }
    }

    /** The earliest time at which [tick] needs to be called, or null if nothing is pending. */
    fun nextDeadline(): Long? {
        var best = NONE
        for (s in states.values) {
            best = earliest(best, s.windowEnd)
            if (s.down && !s.longFired && !s.bothConsumed) best = earliest(best, s.longAt)
        }
        return if (best == NONE) null else best
    }

    private fun earliest(a: Long, b: Long): Long = when {
        a == NONE -> b
        b == NONE -> a
        else -> minOf(a, b)
    }

    private fun registerTap(key: VolumeKey, s: KeyState, now: Long) {
        if (config.double?.covers(key) == true) {
            s.taps++
            if (s.taps >= 2) {
                s.taps = 0
                s.windowEnd = NONE
                onGesture(Gesture(GestureType.DOUBLE, key))
            } else {
                s.windowEnd = now + config.doubleWindowMs
            }
        } else if (config.single?.covers(key) == true) {
            onGesture(Gesture(GestureType.SINGLE, key))
        }
    }

    companion object {
        private const val NONE = -1L

        /** A key reported "down" for this long without an up is considered stuck. */
        const val STALE_DOWN_MS = 10_000L
    }
}
