package com.volumewake.app.service

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.volumewake.app.AppContainer
import com.volumewake.app.core.TriggerAction

/**
 * Performs the things a gesture can do. Every public method is crash-safe: a failure is logged and
 * reported through [RuntimeState.lastError] instead of being thrown into the service.
 *
 *  - screen ON  : a short SCREEN_BRIGHT wake lock with ACQUIRE_CAUSES_WAKEUP
 *  - screen OFF : AccessibilityService GLOBAL_ACTION_LOCK_SCREEN
 *  - power menu : AccessibilityService GLOBAL_ACTION_POWER_DIALOG
 */
class ActionExecutor(private val app: Application, private val c: AppContainer) {

    private val power: PowerManager = app.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val audio: AudioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val handler = Handler(Looper.getMainLooper())

    /** Short-lived CPU lock so double-press timers still fire when the phone is dozing. */
    private val cpuLock: PowerManager.WakeLock =
        power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "VolumeWake:gesture").apply {
            setReferenceCounted(false)
        }

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    fun isScreenOn(): Boolean = power.isInteractive

    /** Keep the CPU awake for [ms] so pending gesture timers are not delayed by Doze. */
    fun holdCpu(ms: Long) {
        try {
            cpuLock.acquire(ms)
        } catch (t: Throwable) {
            Log.w(TAG, "holdCpu failed", t)
        }
    }

    /** @return true if the action was carried out. */
    fun run(action: TriggerAction, haptic: Boolean): Boolean {
        val ok = try {
            when (action) {
                TriggerAction.NONE -> true
                TriggerAction.SCREEN_ON -> {
                    wakeScreen()
                    true
                }
                TriggerAction.SCREEN_OFF -> if (isScreenOn()) lockScreen() else true
                TriggerAction.TOGGLE -> if (isScreenOn()) {
                    lockScreen()
                } else {
                    wakeScreen()
                    true
                }
                TriggerAction.POWER_MENU -> openPowerMenu()
                TriggerAction.SCREENSHOT -> if (isScreenOn()) global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT) else false
            }
        } catch (t: Throwable) {
            Log.e(TAG, "action $action failed", t)
            false
        }
        if (!ok && c.runtime.lastError.value == null) c.runtime.lastError.value = RuntimeError.ACTION_FAILED
        if (ok && haptic && action != TriggerAction.NONE) vibrate()
        return ok
    }

    @Suppress("DEPRECATION")
    fun wakeScreen() {
        // SCREEN_BRIGHT_WAKE_LOCK is deprecated for apps with a window, but it is the supported way
        // for a background service to turn the display on. It releases itself after the timeout.
        val lock = power.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                PowerManager.ACQUIRE_CAUSES_WAKEUP or
                PowerManager.ON_AFTER_RELEASE,
            "VolumeWake:screenOn",
        )
        lock.acquire(SCREEN_ON_HOLD_MS)
    }

    fun lockScreen(): Boolean = global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)

    fun openRecents(): Boolean = global(AccessibilityService.GLOBAL_ACTION_RECENTS)

    private fun openPowerMenu(): Boolean {
        if (isScreenOn()) return global(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
        // The dialog is only useful on a lit screen: wake first, then open it.
        wakeScreen()
        handler.postDelayed({ global(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG) }, POWER_MENU_DELAY_MS)
        return VolumeAccessibilityService.instance != null
    }

    /** Lock the screen now and turn it back on after [delayMs]; proves both directions work. */
    fun testLockAndWake(delayMs: Long): Boolean {
        holdCpu(delayMs + 4_000)
        if (!lockScreen()) return false
        handler.postDelayed({ wakeScreen() }, delayMs)
        return true
    }

    private fun global(action: Int): Boolean {
        val svc = VolumeAccessibilityService.instance
        if (svc == null) {
            c.runtime.lastError.value = RuntimeError.ACCESSIBILITY_NOT_CONNECTED
            return false
        }
        return try {
            svc.performGlobalAction(action)
        } catch (t: Throwable) {
            Log.e(TAG, "global action $action failed", t)
            false
        }
    }

    fun vibrate() {
        try {
            vibrator?.vibrate(VibrationEffect.createOneShot(VIBRATE_MS, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (t: Throwable) {
            Log.w(TAG, "vibrate failed", t)
        }
    }

    /** True during a ringing or active phone / VoIP call (no phone permission required). */
    fun isInCall(): Boolean {
        val mode = audio.mode
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
    }

    /**
     * True if an app other than VolumeWake is playing media. Our own silent keep-alive track is
     * one active "media" player, so it is subtracted from the count.
     */
    fun isOtherMediaPlaying(): Boolean = try {
        val media = audio.activePlaybackConfigurations.count {
            val usage = it.audioAttributes.usage
            usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_GAME
        }
        val own = if (c.runtime.keepAliveActive.value) 1 else 0
        media - own > 0
    } catch (t: Throwable) {
        false
    }

    private companion object {
        const val TAG = "VolumeWake"
        const val SCREEN_ON_HOLD_MS = 3_000L
        const val POWER_MENU_DELAY_MS = 500L
        const val VIBRATE_MS = 35L
    }
}
