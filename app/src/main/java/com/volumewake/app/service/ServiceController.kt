package com.volumewake.app.service

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.volumewake.app.container
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Starting, stopping and watching over [VolumeWakeService]. All functions are exception-safe. */
object ServiceController {
    private const val TAG = "VolumeWake"

    /** @return false if Android did not allow the start (background restrictions). */
    fun start(context: Context): Boolean = try {
        ContextCompat.startForegroundService(context, Intent(context, VolumeWakeService::class.java))
        true
    } catch (t: Throwable) {
        Log.w(TAG, "could not start service", t)
        context.container.runtime.lastError.value = RuntimeError.SERVICE_BLOCKED
        false
    }

    fun stop(context: Context) {
        try {
            context.stopService(Intent(context, VolumeWakeService::class.java))
        } catch (t: Throwable) {
            Log.w(TAG, "could not stop service", t)
        }
    }

    /**
     * An inexact alarm that is still allowed to fire in Doze. It needs no special permission, and
     * is only a safety net: it restarts the service if it died and re-arms itself.
     */
    fun scheduleWatchdog(context: Context, delayMs: Long) {
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + delayMs,
                watchdogIntent(context),
            )
        } catch (t: Throwable) {
            Log.w(TAG, "could not schedule watchdog", t)
        }
    }

    fun cancelWatchdog(context: Context) {
        try {
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(watchdogIntent(context))
        } catch (t: Throwable) {
            Log.w(TAG, "could not cancel watchdog", t)
        }
    }

    private fun watchdogIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 1, Intent(context, WatchdogReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

/** Starts VolumeWake after boot / app update. Also runs before the first unlock (direct boot). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val c = app.container
        val pending = goAsync()
        c.scope.launch {
            try {
                val s = c.settingsRepo.settings.first()
                val updated = intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
                if (s.serviceEnabled && (s.startOnBoot || updated)) {
                    ServiceController.start(app)
                }
            } catch (t: Throwable) {
                Log.e("VolumeWake", "boot start failed", t)
            } finally {
                pending.finish()
            }
        }
    }
}

/** Fired by the watchdog alarm: make sure the service is running, then re-arm. */
class WatchdogReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val c = app.container
        val pending = goAsync()
        c.scope.launch {
            try {
                val s = c.settingsRepo.settings.first()
                if (s.serviceEnabled) {
                    if (!c.runtime.serviceRunning.value) ServiceController.start(app)
                    ServiceController.scheduleWatchdog(app, 15 * 60 * 1000L)
                }
            } catch (t: Throwable) {
                Log.e("VolumeWake", "watchdog failed", t)
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * If the process dies from an uncaught exception, schedule a restart before letting the system
 * handle the crash as usual.
 */
object CrashGuard {
    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                Log.e("VolumeWake", "uncaught exception", error)
                ServiceController.scheduleWatchdog(app, 2_000L)
            } catch (e: Throwable) {
                // never let the guard itself throw
            }
            previous?.uncaughtException(thread, error)
        }
    }
}
