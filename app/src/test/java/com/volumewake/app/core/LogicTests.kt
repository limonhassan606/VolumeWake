package com.volumewake.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveScheduleTest {
    private val allDays = AppSettings.ALL_DAYS
    private fun hm(h: Int, m: Int = 0) = h * 60 + m

    @Test
    fun disabled_schedule_is_always_active() {
        assertTrue(ActiveSchedule.isActive(false, hm(9), hm(10), allDays, hm(3), 0))
    }

    @Test
    fun daytime_window_includes_start_and_excludes_end() {
        assertTrue(ActiveSchedule.isActive(true, hm(8), hm(18), allDays, hm(8), 2))
        assertTrue(ActiveSchedule.isActive(true, hm(8), hm(18), allDays, hm(17, 59), 2))
        assertFalse(ActiveSchedule.isActive(true, hm(8), hm(18), allDays, hm(18), 2))
        assertFalse(ActiveSchedule.isActive(true, hm(8), hm(18), allDays, hm(7, 59), 2))
    }

    @Test
    fun overnight_window_wraps_past_midnight() {
        assertTrue(ActiveSchedule.isActive(true, hm(22), hm(7), allDays, hm(23), 0))
        assertTrue(ActiveSchedule.isActive(true, hm(22), hm(7), allDays, hm(2), 1))
        assertFalse(ActiveSchedule.isActive(true, hm(22), hm(7), allDays, hm(12), 1))
    }

    @Test
    fun day_mask_is_respected() {
        val weekdaysOnly = 0b0011111 // Mon..Fri
        assertTrue(ActiveSchedule.isActive(true, hm(8), hm(18), weekdaysOnly, hm(12), 4))  // Friday
        assertFalse(ActiveSchedule.isActive(true, hm(8), hm(18), weekdaysOnly, hm(12), 5)) // Saturday
    }

    @Test
    fun overnight_window_after_midnight_uses_the_day_it_started_on() {
        val fridayOnly = 0b0010000
        // Saturday 02:00 belongs to the window that started on Friday 22:00.
        assertTrue(ActiveSchedule.isActive(true, hm(22), hm(7), fridayOnly, hm(2), 5))
        // Friday 02:00 belongs to Thursday's window, which is not enabled.
        assertFalse(ActiveSchedule.isActive(true, hm(22), hm(7), fridayOnly, hm(2), 4))
        // Sunday -> Monday wrap uses (day + 6) % 7.
        val sundayOnly = 0b1000000
        assertTrue(ActiveSchedule.isActive(true, hm(22), hm(7), sundayOnly, hm(3), 0))
    }

    @Test
    fun equal_start_and_end_means_the_whole_day() {
        assertTrue(ActiveSchedule.isActive(true, hm(8), hm(8), allDays, hm(3), 0))
    }

    @Test
    fun formats_time() {
        assertEquals("07:05", ActiveSchedule.format(hm(7, 5)))
        assertEquals("23:59", ActiveSchedule.format(hm(23, 59)))
    }
}

class TriggerGateTest {
    private val on = AppSettings(serviceEnabled = true)

    @Test
    fun disabled_service_never_handles_anything() {
        assertFalse(TriggerGate.isAllowed(AppSettings(serviceEnabled = false), 600, 0, false, false))
    }

    @Test
    fun calls_pause_triggers_by_default() {
        assertFalse(TriggerGate.isAllowed(on, 600, 0, inCall = true, otherMediaPlaying = false))
        assertTrue(TriggerGate.isAllowed(on.copy(disableDuringCalls = false), 600, 0, true, false))
    }

    @Test
    fun media_playback_only_pauses_when_enabled() {
        assertTrue(TriggerGate.isAllowed(on, 600, 0, false, otherMediaPlaying = true))
        assertFalse(TriggerGate.isAllowed(on.copy(disableDuringMedia = true), 600, 0, false, true))
    }

    @Test
    fun schedule_is_part_of_the_gate() {
        val s = on.copy(scheduleEnabled = true, scheduleStartMin = 8 * 60, scheduleEndMin = 9 * 60)
        assertTrue(TriggerGate.isAllowed(s, 8 * 60 + 30, 0, false, false))
        assertFalse(TriggerGate.isAllowed(s, 12 * 60, 0, false, false))
    }

    @Test
    fun blocking_only_applies_to_bound_keys() {
        val s = on.copy(
            doubleAction = TriggerAction.TOGGLE, doubleKey = KeyScope.UP,
            singleAction = TriggerAction.NONE, longAction = TriggerAction.NONE,
            bothAction = TriggerAction.NONE, blockMode = BlockMode.ALWAYS,
        )
        assertTrue(TriggerGate.shouldBlockKey(s, VolumeKey.UP, screenInteractive = true))
        assertFalse("volume down is not part of any gesture", TriggerGate.shouldBlockKey(s, VolumeKey.DOWN, true))
    }

    @Test
    fun both_keys_gesture_binds_both_keys() {
        val s = on.copy(
            singleAction = TriggerAction.NONE, doubleAction = TriggerAction.NONE,
            longAction = TriggerAction.NONE, bothAction = TriggerAction.POWER_MENU,
            blockMode = BlockMode.ALWAYS,
        )
        assertTrue(TriggerGate.shouldBlockKey(s, VolumeKey.UP, true))
        assertTrue(TriggerGate.shouldBlockKey(s, VolumeKey.DOWN, true))
    }

    @Test
    fun block_modes() {
        val base = on.copy(doubleAction = TriggerAction.TOGGLE, doubleKey = KeyScope.EITHER)
        assertFalse(TriggerGate.shouldBlockKey(base.copy(blockMode = BlockMode.OFF), VolumeKey.UP, false))
        assertTrue(TriggerGate.shouldBlockKey(base.copy(blockMode = BlockMode.SCREEN_OFF_ONLY), VolumeKey.UP, false))
        assertFalse(TriggerGate.shouldBlockKey(base.copy(blockMode = BlockMode.SCREEN_OFF_ONLY), VolumeKey.UP, true))
        assertTrue(TriggerGate.shouldBlockKey(base.copy(blockMode = BlockMode.ALWAYS), VolumeKey.UP, true))
    }
}

class DetectorsTest {
    @Test
    fun quick_near_far_is_a_wave() {
        val d = WaveDetector()
        assertFalse(d.onProximity(true, 1000))
        assertTrue(d.onProximity(false, 1300))
    }

    @Test
    fun long_cover_like_a_pocket_is_not_a_wave() {
        val d = WaveDetector()
        d.onProximity(true, 1000)
        assertFalse(d.onProximity(false, 6000))
    }

    @Test
    fun sensor_noise_is_ignored() {
        val d = WaveDetector(minNearMs = 40)
        d.onProximity(true, 1000)
        assertFalse(d.onProximity(false, 1010))
    }

    @Test
    fun waves_have_a_cooldown() {
        val d = WaveDetector(cooldownMs = 2000)
        d.onProximity(true, 1000); assertTrue(d.onProximity(false, 1200))
        d.onProximity(true, 1400); assertFalse(d.onProximity(false, 1600))
        d.onProximity(true, 4000); assertTrue(d.onProximity(false, 4200))
    }

    @Test
    fun far_without_near_does_nothing() {
        assertFalse(WaveDetector().onProximity(false, 1000))
    }

    private val hard = floatArrayOf(0f, 0f, 9.80665f * 3.5f)
    private val calm = floatArrayOf(0f, 0f, 9.80665f)

    @Test
    fun three_hard_shakes_trigger() {
        val d = ShakeDetector(ShakeSensitivity.MEDIUM)
        assertFalse(d.onSample(hard[0], hard[1], hard[2], 1000))
        assertFalse(d.onSample(hard[0], hard[1], hard[2], 1300))
        assertTrue(d.onSample(hard[0], hard[1], hard[2], 1600))
    }

    @Test
    fun resting_phone_never_triggers() {
        val d = ShakeDetector(ShakeSensitivity.HIGH)
        for (t in 0..10_000 step 50) assertFalse(d.onSample(calm[0], calm[1], calm[2], t.toLong()))
    }

    @Test
    fun one_swing_counts_once_thanks_to_debounce() {
        val d = ShakeDetector(ShakeSensitivity.MEDIUM)
        for (t in 1000L..1100L step 20L) assertFalse(d.onSample(hard[0], hard[1], hard[2], t))
    }

    @Test
    fun slow_shakes_outside_the_window_do_not_add_up() {
        val d = ShakeDetector(ShakeSensitivity.MEDIUM)
        assertFalse(d.onSample(hard[0], hard[1], hard[2], 1000))
        assertFalse(d.onSample(hard[0], hard[1], hard[2], 2000))
        assertFalse(d.onSample(hard[0], hard[1], hard[2], 3000))
    }

    @Test
    fun sensitivity_changes_the_threshold() {
        val medium = floatArrayOf(0f, 0f, 9.80665f * 2.5f) // 2.5 g
        val high = ShakeDetector(ShakeSensitivity.HIGH)
        val low = ShakeDetector(ShakeSensitivity.LOW)
        high.onSample(medium[0], medium[1], medium[2], 1000)
        high.onSample(medium[0], medium[1], medium[2], 1300)
        assertTrue(high.onSample(medium[0], medium[1], medium[2], 1600))
        low.onSample(medium[0], medium[1], medium[2], 1000)
        low.onSample(medium[0], medium[1], medium[2], 1300)
        assertFalse(low.onSample(medium[0], medium[1], medium[2], 1600))
    }
}

class BatteryImpactTest {
    @Test
    fun stopped_service_costs_nothing() {
        val r = BatteryImpactEstimator.estimate(AppSettings(serviceEnabled = false))
        assertEquals(0.0, r.percentPerDay, 0.0001)
        assertEquals(ImpactLevel.LOW, r.level)
    }

    @Test
    fun defaults_are_low_impact() {
        val r = BatteryImpactEstimator.estimate(AppSettings(serviceEnabled = true))
        assertEquals(ImpactLevel.LOW, r.level)
        assertTrue(r.items.any { it.feature == ImpactFeature.KEEP_ALIVE_AUDIO })
    }

    @Test
    fun cpu_awake_is_high_impact() {
        val r = BatteryImpactEstimator.estimate(AppSettings(serviceEnabled = true, keepCpuAwake = true))
        assertEquals(ImpactLevel.HIGH, r.level)
    }

    @Test
    fun sensors_move_it_to_medium() {
        val r = BatteryImpactEstimator.estimate(
            AppSettings(serviceEnabled = true, proximityWave = true, shake = true),
        )
        assertEquals(ImpactLevel.MEDIUM, r.level)
    }

    @Test
    fun total_is_the_sum_of_items() {
        val r = BatteryImpactEstimator.estimate(AppSettings(serviceEnabled = true, shake = true, overlayEnabled = true))
        assertEquals(r.items.sumOf { it.percentPerDay }, r.percentPerDay, 0.0001)
    }
}

class SettingsAndBackupTest {
    @Test
    fun settings_survive_a_map_round_trip() {
        val s = AppSettings(
            serviceEnabled = true,
            singleAction = TriggerAction.SCREEN_ON, singleKey = KeyScope.UP,
            doubleAction = TriggerAction.SCREEN_OFF, longAction = TriggerAction.POWER_MENU,
            bothAction = TriggerAction.SCREENSHOT,
            pressSpeedMs = 555, longPressMs = 900, blockMode = BlockMode.ALWAYS,
            scheduleEnabled = true, scheduleStartMin = 61, scheduleEndMin = 1000, scheduleDays = 0b0101010,
            theme = ThemeMode.AMOLED, dynamicColor = true,
            shake = true, shakeSensitivity = ShakeSensitivity.HIGH,
            overlayEnabled = true, overlaySizeDp = 70, overlayOpacityPct = 40, overlayX = 12, overlayY = 345,
        )
        assertEquals(s, AppSettings.fromMap(s.toMap()))
    }

    @Test
    fun invalid_values_fall_back_to_defaults_or_are_clamped() {
        val parsed = AppSettings.fromMap(
            mapOf(
                "singleAction" to "EXPLODE",
                "pressSpeedMs" to "99999",
                "longPressMs" to "banana",
                "overlayOpacityPct" to "-5",
                "haptic" to "maybe",
            ),
        )
        val d = AppSettings()
        assertEquals(d.singleAction, parsed.singleAction)
        assertEquals(AppSettings.PRESS_SPEED_RANGE.last, parsed.pressSpeedMs)
        assertEquals(d.longPressMs, parsed.longPressMs)
        assertEquals(AppSettings.OVERLAY_OPACITY_RANGE.first, parsed.overlayOpacityPct)
        assertEquals(d.haptic, parsed.haptic)
    }

    @Test
    fun empty_map_gives_defaults() {
        assertEquals(AppSettings(), AppSettings.fromMap(emptyMap()))
    }

    @Test
    fun trigger_config_only_contains_bound_gestures() {
        val cfg = AppSettings(
            singleAction = TriggerAction.NONE, doubleAction = TriggerAction.TOGGLE, doubleKey = KeyScope.DOWN,
            longAction = TriggerAction.NONE, bothAction = TriggerAction.NONE, pressSpeedMs = 300,
        ).toTriggerConfig()
        assertNull(cfg.single)
        assertEquals(KeyScope.DOWN, cfg.double)
        assertNull(cfg.long)
        assertFalse(cfg.both)
        assertEquals(300L, cfg.doubleWindowMs)
    }

    @Test
    fun has_active_gesture() {
        assertFalse(
            AppSettings(
                singleAction = TriggerAction.NONE, doubleAction = TriggerAction.NONE,
                longAction = TriggerAction.NONE, bothAction = TriggerAction.NONE,
            ).hasActiveGesture,
        )
        assertTrue(AppSettings().hasActiveGesture)
    }

    @Test
    fun backup_text_round_trip() {
        val s = AppSettings(theme = ThemeMode.DARK, pressSpeedMs = 640)
        val text = BackupCodec.encode(s.toMap())
        val decoded = BackupCodec.decode(text)
        assertNotNull(decoded)
        assertEquals(s, AppSettings.fromMap(decoded!!))
    }

    @Test
    fun foreign_files_are_rejected() {
        assertNull(BackupCodec.decode("hello=world"))
        assertNull(BackupCodec.decode(""))
    }

    @Test
    fun comments_blank_lines_and_garbage_are_skipped() {
        val text = BackupCodec.HEADER + "\n\n# note\nnot a pair\ntheme=LIGHT\n=novalue\n"
        val m = BackupCodec.decode(text)!!
        assertEquals(mapOf("theme" to "LIGHT"), m)
    }
}
