package com.volumewake.app.ui

import androidx.annotation.StringRes
import com.volumewake.app.R
import com.volumewake.app.core.BlockMode
import com.volumewake.app.core.GestureType
import com.volumewake.app.core.ImpactFeature
import com.volumewake.app.core.ImpactLevel
import com.volumewake.app.core.InputSource
import com.volumewake.app.core.KeyScope
import com.volumewake.app.core.ShakeSensitivity
import com.volumewake.app.core.ThemeMode
import com.volumewake.app.core.TriggerAction
import com.volumewake.app.core.VolumeKey
import com.volumewake.app.service.RuntimeError
import com.volumewake.app.setup.SetupStep

/** Maps domain enums to translatable strings. Keeping this in one file means screens never hard-code text. */

@get:StringRes
val TriggerAction.labelRes: Int
    get() = when (this) {
        TriggerAction.NONE -> R.string.action_none
        TriggerAction.SCREEN_ON -> R.string.action_screen_on
        TriggerAction.SCREEN_OFF -> R.string.action_screen_off
        TriggerAction.TOGGLE -> R.string.action_toggle
        TriggerAction.POWER_MENU -> R.string.action_power_menu
        TriggerAction.SCREENSHOT -> R.string.action_screenshot
    }

@get:StringRes
val KeyScope.labelRes: Int
    get() = when (this) {
        KeyScope.UP -> R.string.key_up
        KeyScope.DOWN -> R.string.key_down
        KeyScope.EITHER -> R.string.key_either
    }

@get:StringRes
val VolumeKey.labelRes: Int
    get() = when (this) {
        VolumeKey.UP -> R.string.key_up
        VolumeKey.DOWN -> R.string.key_down
    }

@get:StringRes
val GestureType.labelRes: Int
    get() = when (this) {
        GestureType.SINGLE -> R.string.trig_single
        GestureType.DOUBLE -> R.string.trig_double
        GestureType.LONG -> R.string.trig_long
        GestureType.BOTH -> R.string.trig_both
    }

@get:StringRes
val BlockMode.labelRes: Int
    get() = when (this) {
        BlockMode.OFF -> R.string.block_off
        BlockMode.SCREEN_OFF_ONLY -> R.string.block_screen_off
        BlockMode.ALWAYS -> R.string.block_always
    }

@get:StringRes
val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
        ThemeMode.AMOLED -> R.string.theme_amoled
    }

@get:StringRes
val ShakeSensitivity.labelRes: Int
    get() = when (this) {
        ShakeSensitivity.LOW -> R.string.sens_low
        ShakeSensitivity.MEDIUM -> R.string.sens_medium
        ShakeSensitivity.HIGH -> R.string.sens_high
    }

@get:StringRes
val InputSource.labelRes: Int
    get() = when (this) {
        InputSource.ACCESSIBILITY -> R.string.source_accessibility
        InputSource.MEDIA_SESSION -> R.string.source_media
        InputSource.TEST -> R.string.source_test
    }

@get:StringRes
val ImpactLevel.labelRes: Int
    get() = when (this) {
        ImpactLevel.LOW -> R.string.impact_low
        ImpactLevel.MEDIUM -> R.string.impact_medium
        ImpactLevel.HIGH -> R.string.impact_high
    }

@get:StringRes
val ImpactFeature.labelRes: Int
    get() = when (this) {
        ImpactFeature.CORE -> R.string.impact_core
        ImpactFeature.KEEP_ALIVE_AUDIO -> R.string.impact_audio
        ImpactFeature.CPU_AWAKE -> R.string.impact_cpu
        ImpactFeature.PROXIMITY -> R.string.impact_proximity
        ImpactFeature.SHAKE -> R.string.impact_shake
        ImpactFeature.OVERLAY -> R.string.impact_overlay
    }

@get:StringRes
val RuntimeError.messageRes: Int
    get() = when (this) {
        RuntimeError.ACCESSIBILITY_NOT_CONNECTED -> R.string.err_accessibility
        RuntimeError.AUDIO_FAILED -> R.string.err_audio
        RuntimeError.MEDIA_SESSION_FAILED -> R.string.err_media_session
        RuntimeError.ACTION_FAILED -> R.string.err_action
        RuntimeError.SERVICE_BLOCKED -> R.string.err_service_blocked
        RuntimeError.OVERLAY_FAILED -> R.string.err_overlay
    }

@get:StringRes
val SetupStep.titleRes: Int
    get() = when (this) {
        SetupStep.ACCESSIBILITY -> R.string.step_accessibility
        SetupStep.BATTERY -> R.string.step_battery
        SetupStep.AUTOSTART -> R.string.step_autostart
        SetupStep.NOTIFICATIONS -> R.string.step_notifications
        SetupStep.OVERLAY -> R.string.step_overlay
        SetupStep.RECENTS -> R.string.step_recents
        SetupStep.TEST -> R.string.step_test
    }

/** Actions offered in dropdowns, in display order. */
val ALL_ACTIONS: List<TriggerAction> = listOf(
    TriggerAction.NONE,
    TriggerAction.TOGGLE,
    TriggerAction.SCREEN_ON,
    TriggerAction.SCREEN_OFF,
    TriggerAction.POWER_MENU,
    TriggerAction.SCREENSHOT,
)
