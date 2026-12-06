package com.volumewake.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.volumewake.app.AppContainer
import com.volumewake.app.R
import com.volumewake.app.container
import com.volumewake.app.core.AppSettings
import com.volumewake.app.ui.MainActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Foreground service. It owns everything that needs to live while the screen is off:
 * the MediaSession/silent-audio keep-alive, sensors, the optional CPU wake lock and the overlay.
 *
 * Crash safety: every callback is wrapped, the service is START_STICKY, an alarm-based watchdog
 * re-starts it after the process is killed, and the accessibility service (which Android keeps
 * alive more reliably) revives it too.
 */
class VolumeWakeService : Service() {

    private lateinit var c: AppContainer
    private lateinit var keepAlive: MediaKeepAlive
    private lateinit var backup: BackupWakeManager
    private lateinit var overlay: OverlayController
    private var cpuLock: PowerManager.WakeLock? = null
    private var settingsJob: Job? = null
    private var stateJob: Job? = null
    private var dead = false

    override fun onCreate() {
        super.onCreate()
        c = container
        createChannel()
        if (!enterForeground()) {
            dead = true
            c.runtime.lastError.value = RuntimeError.SERVICE_BLOCKED
            stopSelf()
            return
        }

        keepAlive = MediaKeepAlive(this, c)
        backup = BackupWakeManager(this, c)
        overlay = OverlayController(this, c)
        backup.start()
        c.runtime.serviceRunning.value = true
        c.runtime.lastError.value = null
        ServiceController.scheduleWatchdog(this, WATCHDOG_INTERVAL_MS)

        // Read straight from the repository: the first emission is the real stored value, whereas
        // the shared StateFlow briefly holds defaults at process start.
        settingsJob = c.scope.launch {
            c.settingsRepo.settings.collect { s ->
                try {
                    apply(s)
                } catch (t: Throwable) {
                    Log.e(TAG, "apply settings failed", t)
                }
            }
        }
        // Re-post the notification and re-evaluate the overlay when accessibility connects/disconnects.
        stateJob = c.scope.launch {
            c.runtime.accessibilityConnected.drop(1).collect {
                enterForeground()
                overlay.apply(c.settings.value)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE) {
            // The notification's "Pause" button: switch the master switch off; apply() then stops us.
            c.scope.launch { c.settingsRepo.update { it.copy(serviceEnabled = false) } }
            return START_NOT_STICKY
        }
        if (!dead) enterForeground()
        return START_STICKY
    }

    private fun apply(s: AppSettings) {
        if (!s.serviceEnabled) {
            stopSelf()
            return
        }
        if (s.keepAliveAudio) keepAlive.start() else keepAlive.stop()
        setCpuLock(s.keepCpuAwake)
        backup.apply(s)
        overlay.apply(s)
    }

    private fun setCpuLock(hold: Boolean) {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (hold) {
            if (cpuLock == null) {
                cpuLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "VolumeWake:service").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        } else {
            cpuLock?.let { if (it.isHeld) it.release() }
            cpuLock = null
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiping the app away must not stop VolumeWake: come back shortly.
        if (!dead && c.settings.value.serviceEnabled) {
            ServiceController.scheduleWatchdog(this, RESTART_AFTER_TASK_REMOVED_MS)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        settingsJob?.cancel()
        stateJob?.cancel()
        if (!dead) {
            try {
                keepAlive.stop()
                backup.stop()
                overlay.hide()
                setCpuLock(false)
            } catch (t: Throwable) {
                Log.w(TAG, "cleanup failed", t)
            }
            c.runtime.serviceRunning.value = false
            if (c.settings.value.serviceEnabled) {
                // Stopped by the system / a task killer rather than by the user: come back.
                ServiceController.scheduleWatchdog(this, RESTART_AFTER_KILL_MS)
            } else {
                ServiceController.cancelWatchdog(this)
            }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ------------------------------------------------------------------ notification

    private fun createChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        nm.createNotificationChannel(channel)
    }

    /** Enters (or refreshes) the foreground state. @return false if Android refused. */
    private fun enterForeground(): Boolean = try {
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, n)
        }
        true
    } catch (t: Throwable) {
        Log.e(TAG, "startForeground refused", t)
        false
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val pause = PendingIntent.getService(
            this, 2,
            Intent(this, VolumeWakeService::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val a11y = c.runtime.accessibilityConnected.value
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_power)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(if (a11y) R.string.notif_text else R.string.notif_text_no_a11y))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(R.drawable.ic_stat_power, getString(R.string.notif_action_pause), pause)
            .build()
    }

    companion object {
        private const val TAG = "VolumeWake"
        private const val CHANNEL_ID = "volumewake_service"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_PAUSE = "com.volumewake.app.action.PAUSE"
        private const val WATCHDOG_INTERVAL_MS = 15 * 60 * 1000L
        private const val RESTART_AFTER_KILL_MS = 3_000L
        private const val RESTART_AFTER_TASK_REMOVED_MS = 1_500L
    }
}
