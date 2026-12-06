package com.volumewake.app.setup

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log

/** Every deep link into Android's settings, each with a safe fallback. */
object SystemIntents {
    private const val TAG = "VolumeWake"

    /** Starts [intent]; @return false if no activity could handle it. */
    fun launch(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    } catch (e: Throwable) {
        Log.w(TAG, "could not launch $intent", e)
        false
    }

    /** Tries each intent in order until one opens. */
    fun launchFirst(context: Context, intents: List<Intent>): Boolean =
        intents.any { launch(context, it) }

    fun accessibilitySettings(context: Context): Boolean =
        launch(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun appInfo(context: Context): Boolean = launch(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    )

    fun ignoreBatteryOptimization(context: Context): Boolean = launchFirst(
        context,
        listOf(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", context.packageName, null)),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
        ),
    )

    fun notificationSettings(context: Context): Boolean = launchFirst(
        context,
        listOf(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
        ),
    )

    fun overlaySettings(context: Context): Boolean = launchFirst(
        context,
        listOf(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", context.packageName, null)),
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
        ),
    )

    fun displaySettings(context: Context): Boolean = launch(context, Intent(Settings.ACTION_DISPLAY_SETTINGS))

    /** True on Android 13+, where notifications need a runtime permission. */
    val needsNotificationPermission: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}
