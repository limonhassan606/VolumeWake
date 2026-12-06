package com.volumewake.app.setup

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import com.volumewake.app.core.AppSettings

/** The six setup checks. [autoStart] and [recents] cannot be read from Android: they mirror the user's confirmation. */
data class SetupStatus(
    val accessibility: Boolean = false,
    val battery: Boolean = false,
    val autoStart: Boolean = false,
    val notifications: Boolean = false,
    val overlay: Boolean = false,
    val recents: Boolean = false,
) {
    /** Checks that must pass for reliable operation. The overlay is optional. */
    val requiredTotal: Int get() = 5
    val requiredPassed: Int
        get() = listOf(accessibility, battery, autoStart, notifications, recents).count { it }
    val missingRequired: Int get() = requiredTotal - requiredPassed
    val allRequiredOk: Boolean get() = missingRequired == 0

    fun isOk(step: SetupStep): Boolean = when (step) {
        SetupStep.ACCESSIBILITY -> accessibility
        SetupStep.BATTERY -> battery
        SetupStep.AUTOSTART -> autoStart
        SetupStep.NOTIFICATIONS -> notifications
        SetupStep.OVERLAY -> overlay
        SetupStep.RECENTS -> recents
        SetupStep.TEST -> allRequiredOk
    }
}

enum class SetupStep { ACCESSIBILITY, BATTERY, AUTOSTART, NOTIFICATIONS, OVERLAY, RECENTS, TEST }

/** Reads the live state of every system setting VolumeWake depends on. */
class SetupChecker(private val context: Context) {

    fun check(s: AppSettings): SetupStatus = SetupStatus(
        accessibility = isAccessibilityEnabled(),
        battery = isBatteryOptimizationDisabled(),
        autoStart = s.autoStartConfirmed,
        notifications = areNotificationsEnabled(),
        overlay = Settings.canDrawOverlays(context),
        recents = s.recentsLockConfirmed,
    )

    fun isAccessibilityEnabled(): Boolean = try {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == context.packageName }
    } catch (t: Throwable) {
        false
    }

    fun isBatteryOptimizationDisabled(): Boolean = try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    } catch (t: Throwable) {
        false
    }

    fun areNotificationsEnabled(): Boolean = try {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    } catch (t: Throwable) {
        false
    }
}
