package com.volumewake.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TriggerEngineTest {

    private val fired = mutableListOf<Gesture>()
    private lateinit var engine: TriggerEngine

    private fun engineWith(config: TriggerConfig) {
        fired.clear()
        engine = TriggerEngine(config) { fired += it }
    }

    @Before
    fun setUp() = engineWith(TriggerConfig())

    private fun tap(key: VolumeKey, at: Long, heldMs: Long = 60) {
        engine.onKeyDown(key, at)
        engine.onKeyUp(key, at + heldMs)
    }

    // ---------------------------------------------------------------- single press

    @Test
    fun single_fires_immediately_when_double_is_not_bound() {
        engineWith(TriggerConfig(single = KeyScope.EITHER))
        tap(VolumeKey.UP, 1000)
        assertEquals(listOf(Gesture(GestureType.SINGLE, VolumeKey.UP)), fired)
        assertNull("no timer needed", engine.nextDeadline())
    }

    @Test
    fun single_waits_for_double_window_when_double_is_bound() {
        engineWith(TriggerConfig(single = KeyScope.EITHER, double = KeyScope.EITHER, doubleWindowMs = 400))
        tap(VolumeKey.DOWN, 1000)               // up at 1060
        assertTrue(fired.isEmpty())
        assertEquals(1460L, engine.nextDeadline())

        engine.tick(1459)
        assertTrue(fired.isEmpty())
        engine.tick(1460)
        assertEquals(listOf(Gesture(GestureType.SINGLE, VolumeKey.DOWN)), fired)
        assertNull(engine.nextDeadline())
    }

    @Test
    fun single_respects_key_scope() {
        engineWith(TriggerConfig(single = KeyScope.UP))
        tap(VolumeKey.DOWN, 1000)
        assertTrue(fired.isEmpty())
        tap(VolumeKey.UP, 2000)
        assertEquals(1, fired.size)
    }

    // ---------------------------------------------------------------- double press

    @Test
    fun double_fires_on_second_tap_and_cancels_single() {
        engineWith(TriggerConfig(single = KeyScope.EITHER, double = KeyScope.EITHER, doubleWindowMs = 400))
        tap(VolumeKey.UP, 1000)
        tap(VolumeKey.UP, 1250)
        assertEquals(listOf(Gesture(GestureType.DOUBLE, VolumeKey.UP)), fired)

        engine.tick(5000) // the pending single must be gone
        assertEquals(1, fired.size)
    }

    @Test
    fun double_does_not_fire_when_second_tap_is_too_late() {
        engineWith(TriggerConfig(single = KeyScope.EITHER, double = KeyScope.EITHER, doubleWindowMs = 300))
        tap(VolumeKey.UP, 1000)       // up at 1060, window ends 1360
        engine.tick(1400)             // single fires
        tap(VolumeKey.UP, 1500)       // starts a fresh sequence
        engine.tick(2000)
        assertEquals(
            listOf(Gesture(GestureType.SINGLE, VolumeKey.UP), Gesture(GestureType.SINGLE, VolumeKey.UP)),
            fired,
        )
    }

    @Test
    fun double_needs_the_same_key() {
        engineWith(TriggerConfig(double = KeyScope.EITHER, doubleWindowMs = 400))
        tap(VolumeKey.UP, 1000)
        tap(VolumeKey.DOWN, 1200)
        engine.tick(3000)
        assertTrue("different keys must not form a double press", fired.isEmpty())
    }

    @Test
    fun triple_press_gives_double_then_a_fresh_tap() {
        engineWith(TriggerConfig(single = KeyScope.EITHER, double = KeyScope.EITHER, doubleWindowMs = 400))
        tap(VolumeKey.UP, 1000)
        tap(VolumeKey.UP, 1200)
        tap(VolumeKey.UP, 1400)
        engine.tick(2000)
        assertEquals(
            listOf(Gesture(GestureType.DOUBLE, VolumeKey.UP), Gesture(GestureType.SINGLE, VolumeKey.UP)),
            fired,
        )
    }

    @Test
    fun a_slow_press_speed_accepts_slower_double_taps() {
        engineWith(TriggerConfig(double = KeyScope.EITHER, doubleWindowMs = 800))
        tap(VolumeKey.UP, 1000)
        tap(VolumeKey.UP, 1700)
        assertEquals(listOf(Gesture(GestureType.DOUBLE, VolumeKey.UP)), fired)
    }

    // ---------------------------------------------------------------- long press

    @Test
    fun long_fires_while_held_and_not_again_on_release() {
        engineWith(TriggerConfig(long = KeyScope.EITHER, longPressMs = 600))
        engine.onKeyDown(VolumeKey.DOWN, 1000)
        assertEquals(1600L, engine.nextDeadline())
        engine.tick(1599)
        assertTrue(fired.isEmpty())
        engine.tick(1600)
        assertEquals(listOf(Gesture(GestureType.LONG, VolumeKey.DOWN)), fired)
        engine.onKeyUp(VolumeKey.DOWN, 1900)
        assertEquals("release after a long press is not a tap", 1, fired.size)
    }

    @Test
    fun long_is_detected_even_if_the_host_timer_is_late() {
        engineWith(TriggerConfig(long = KeyScope.EITHER, longPressMs = 600))
        engine.onKeyDown(VolumeKey.UP, 1000)
        engine.onKeyUp(VolumeKey.UP, 1800) // no tick in between
        assertEquals(listOf(Gesture(GestureType.LONG, VolumeKey.UP)), fired)
    }

    @Test
    fun key_repeat_events_do_not_restart_the_hold() {
        engineWith(TriggerConfig(long = KeyScope.EITHER, longPressMs = 600))
        engine.onKeyDown(VolumeKey.UP, 1000)
        engine.onKeyDown(VolumeKey.UP, 1300, isRepeat = true)
        engine.onKeyDown(VolumeKey.UP, 1500, isRepeat = true)
        engine.tick(1600)
        assertEquals(1, fired.size)
    }

    @Test
    fun a_hold_without_a_bound_long_press_is_ignored() {
        engineWith(TriggerConfig(single = KeyScope.EITHER, longPressMs = 600))
        engine.onKeyDown(VolumeKey.UP, 1000)
        engine.onKeyUp(VolumeKey.UP, 2500)
        assertTrue("a 1.5 s hold must not count as a tap", fired.isEmpty())
    }

    @Test
    fun a_repeat_for_an_unknown_key_starts_a_hold() {
        // Used by the media-session fallback path, which only sees "repeat" bursts.
        engineWith(TriggerConfig(long = KeyScope.EITHER, longPressMs = 600))
        engine.onKeyDown(VolumeKey.UP, 1000, isRepeat = true)
        engine.tick(1600)
        assertEquals(listOf(Gesture(GestureType.LONG, VolumeKey.UP)), fired)
    }

    @Test
    fun releasing_before_the_long_press_time_is_a_tap() {
        engineWith(TriggerConfig(single = KeyScope.EITHER, long = KeyScope.EITHER, longPressMs = 600))
        engine.onKeyDown(VolumeKey.UP, 1000)
        engine.onKeyUp(VolumeKey.UP, 1500)
        assertEquals(listOf(Gesture(GestureType.SINGLE, VolumeKey.UP)), fired)
    }

    // ---------------------------------------------------------------- both keys

    @Test
    fun both_keys_pressed_together_fire_once() {
        engineWith(TriggerConfig(both = true, bothWindowMs = 150))
        engine.onKeyDown(VolumeKey.UP, 1000)
        engine.onKeyDown(VolumeKey.DOWN, 1080)
        assertEquals(listOf(Gesture(GestureType.BOTH, null)), fired)

        engine.onKeyUp(VolumeKey.UP, 1300)
        engine.onKeyUp(VolumeKey.DOWN, 1320)
        engine.tick(5000)
        assertEquals("release must not add gestures", 1, fired.size)
    }

    @Test
    fun both_keys_far_apart_are_two_separate_presses() {
        engineWith(TriggerConfig(both = true, single = KeyScope.EITHER, bothWindowMs = 150))
        engine.onKeyDown(VolumeKey.UP, 1000)
        engine.onKeyDown(VolumeKey.DOWN, 1400)
        engine.onKeyUp(VolumeKey.UP, 1450)
        engine.onKeyUp(VolumeKey.DOWN, 1500)
        assertEquals(
            listOf(Gesture(GestureType.SINGLE, VolumeKey.UP), Gesture(GestureType.SINGLE, VolumeKey.DOWN)),
            fired,
        )
    }

    @Test
    fun both_cancels_a_pending_long_press() {
        engineWith(TriggerConfig(both = true, long = KeyScope.EITHER, longPressMs = 600, bothWindowMs = 150))
        engine.onKeyDown(VolumeKey.UP, 1000)
        engine.onKeyDown(VolumeKey.DOWN, 1050)
        engine.tick(3000)
        assertEquals(listOf(Gesture(GestureType.BOTH, null)), fired)
    }

    @Test
    fun both_is_not_retriggered_by_pressing_a_key_again_while_the_other_is_held() {
        engineWith(TriggerConfig(both = true, bothWindowMs = 150))
        engine.onKeyDown(VolumeKey.UP, 1000)
        engine.onKeyDown(VolumeKey.DOWN, 1050)
        engine.onKeyUp(VolumeKey.DOWN, 1200)
        engine.onKeyDown(VolumeKey.DOWN, 1250) // UP is still held but already consumed
        assertEquals(1, fired.size)
    }

    @Test
    fun both_can_be_used_again_after_everything_is_released() {
        engineWith(TriggerConfig(both = true, bothWindowMs = 150))
        engine.onKeyDown(VolumeKey.UP, 1000)
        engine.onKeyDown(VolumeKey.DOWN, 1050)
        engine.onKeyUp(VolumeKey.UP, 1200)
        engine.onKeyUp(VolumeKey.DOWN, 1210)
        engine.onKeyDown(VolumeKey.DOWN, 3000)
        engine.onKeyDown(VolumeKey.UP, 3040)
        assertEquals(2, fired.size)
    }

    // ---------------------------------------------------------------- robustness

    @Test
    fun a_lost_key_up_is_recovered_from() {
        engineWith(TriggerConfig(single = KeyScope.EITHER))
        engine.onKeyDown(VolumeKey.UP, 1000)
        // key-up never arrives
        engine.onKeyDown(VolumeKey.UP, 1000 + TriggerEngine.STALE_DOWN_MS + 1)
        engine.onKeyUp(VolumeKey.UP, 1000 + TriggerEngine.STALE_DOWN_MS + 50)
        assertEquals(1, fired.size)
    }

    @Test
    fun a_key_up_without_a_down_is_ignored() {
        engineWith(TriggerConfig(single = KeyScope.EITHER))
        engine.onKeyUp(VolumeKey.UP, 1000)
        assertTrue(fired.isEmpty())
    }

    @Test
    fun changing_the_config_discards_pending_taps() {
        engineWith(TriggerConfig(single = KeyScope.EITHER, double = KeyScope.EITHER, doubleWindowMs = 400))
        tap(VolumeKey.UP, 1000)
        engine.updateConfig(TriggerConfig(single = KeyScope.EITHER))
        engine.tick(5000)
        assertTrue(fired.isEmpty())
        assertNull(engine.nextDeadline())
    }

    @Test
    fun reset_clears_held_keys() {
        engineWith(TriggerConfig(long = KeyScope.EITHER))
        engine.onKeyDown(VolumeKey.UP, 1000)
        assertTrue(engine.isDown(VolumeKey.UP))
        engine.reset()
        assertFalse(engine.isDown(VolumeKey.UP))
        engine.tick(9000)
        assertTrue(fired.isEmpty())
    }

    @Test
    fun nothing_bound_means_nothing_fires() {
        engineWith(TriggerConfig())
        tap(VolumeKey.UP, 1000)
        tap(VolumeKey.UP, 1200)
        engine.onKeyDown(VolumeKey.DOWN, 2000)
        engine.tick(9000)
        engine.onKeyUp(VolumeKey.DOWN, 9100)
        assertTrue(fired.isEmpty())
    }
}
