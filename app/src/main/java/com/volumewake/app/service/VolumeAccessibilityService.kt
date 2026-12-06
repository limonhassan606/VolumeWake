package com.volumewake.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.volumewake.app.container
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The heart of VolumeWake. Declared with `canRequestFilterKeyEvents`, it receives hardware
 * volume-key events - also while the screen is off - and may swallow them. It also performs the
 * GLOBAL_ACTION_LOCK_SCREEN / POWER_DIALOG actions.
 *
 * It subscribes to no accessibility events and cannot read window content, so it costs almost
 * nothing while idle. Android keeps accessibility services alive more reliably than ordinary
 * background services, which is why it also revives the foreground service.
 */
class VolumeAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        try {
            // Make sure key filtering is requested even if the XML flags were ignored by the OEM.
            val info = serviceInfo ?: AccessibilityServiceInfo()
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            serviceInfo = info
        } catch (t: Throwable) {
            Log.w(TAG, "could not update service info", t)
        }

        val c = container
        c.runtime.accessibilityConnected.value = true
        c.runtime.lastError.value = null
        c.input.reset()

        // Revive the foreground service if it is not running (after a reboot or a task-killer).
        c.scope.launch {
            val s = c.settingsRepo.settings.first()
            if (s.serviceEnabled && !c.runtime.serviceRunning.value) {
                ServiceController.start(applicationContext)
            }
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = container.input.onAccessibilityKey(event)

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally empty: we do not listen to accessibility events.
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        markDisconnected()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        markDisconnected()
        super.onDestroy()
    }

    private fun markDisconnected() {
        if (instance === this) instance = null
        container.runtime.accessibilityConnected.value = false
    }

    companion object {
        private const val TAG = "VolumeWake"

        /** The connected instance, or null if the user has not enabled the service. */
        @Volatile
        var instance: VolumeAccessibilityService? = null
            private set
    }
}
