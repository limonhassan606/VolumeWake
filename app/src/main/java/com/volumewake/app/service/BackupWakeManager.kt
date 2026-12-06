package com.volumewake.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.volumewake.app.AppContainer
import com.volumewake.app.core.AppSettings
import com.volumewake.app.core.ShakeDetector
import com.volumewake.app.core.WaveDetector
import kotlinx.coroutines.launch

/**
 * Backup ways to wake the phone: hand wave (proximity), shake (accelerometer) and plugging in a
 * charger.
 *
 * Battery: the two sensors are registered ONLY while the screen is off, and unregistered the
 * moment it turns on. Wake-up sensor variants are preferred so events are delivered even when the
 * CPU is suspended.
 */
class BackupWakeManager(private val context: Context, private val c: AppContainer) {

    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager

    val proximitySensor: Sensor? =
        sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY, true)
            ?: sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    val accelerometer: Sensor? =
        sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
            ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var settings = AppSettings()
    private var screenOff = false
    private var started = false
    private var registeredProximity = false
    private var registeredAccel = false
    private val wave = WaveDetector()
    private var shake = ShakeDetector(settings.shakeSensitivity)
    private var shakeSensitivity = settings.shakeSensitivity

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            try {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        screenOff = true
                        c.input.reset()
                        refreshSensors()
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        screenOff = false
                        c.input.reset()
                        refreshSensors()
                    }
                    Intent.ACTION_POWER_CONNECTED -> onCharger()
                }
            } catch (t: Throwable) {
                Log.e(TAG, "backup receiver failed", t)
            }
        }
    }

    private val proximityListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val near = event.values[0] < minOf(event.sensor.maximumRange, NEAR_CM)
            if (wave.onProximity(near, SystemClock.uptimeMillis())) wake()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val accelListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val v = event.values
            if (shake.onSample(v[0], v[1], v[2], SystemClock.uptimeMillis())) wake()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun start() {
        if (started) return
        started = true
        screenOff = !power.isInteractive
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_POWER_CONNECTED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refreshSensors()
    }

    fun stop() {
        if (!started) return
        started = false
        unregisterSensors()
        try {
            context.unregisterReceiver(receiver)
        } catch (e: IllegalArgumentException) {
        }
    }

    /** Apply new settings (idempotent). */
    fun apply(s: AppSettings) {
        settings = s
        if (s.shakeSensitivity != shakeSensitivity) {
            shakeSensitivity = s.shakeSensitivity
            shake = ShakeDetector(shakeSensitivity)
        }
        if (started) refreshSensors()
    }

    private fun refreshSensors() {
        unregisterSensors()
        if (!screenOff || !settings.serviceEnabled) return
        try {
            if (settings.proximityWave && proximitySensor != null) {
                wave.reset()
                registeredProximity = sensors.registerListener(
                    proximityListener, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL,
                )
            }
            if (settings.shake && accelerometer != null) {
                shake.reset()
                registeredAccel = sensors.registerListener(
                    accelListener, accelerometer, SensorManager.SENSOR_DELAY_UI,
                )
            }
        } catch (t: Throwable) {
            Log.e(TAG, "sensor registration failed", t)
        }
    }

    private fun unregisterSensors() {
        try {
            if (registeredProximity) sensors.unregisterListener(proximityListener)
            if (registeredAccel) sensors.unregisterListener(accelListener)
        } catch (t: Throwable) {
            Log.w(TAG, "sensor unregister failed", t)
        }
        registeredProximity = false
        registeredAccel = false
    }

    private fun onCharger() {
        if (!settings.chargerWake || power.isInteractive) return
        wake()
    }

    private fun wake() {
        if (power.isInteractive) return
        if (!c.input.isAllowedNow(settings)) return
        c.actions.wakeScreen()
        if (settings.haptic) c.actions.vibrate()
        c.scope.launch { c.statsRepo.recordBackupWake() }
    }

    private companion object {
        const val TAG = "VolumeWake"
        const val NEAR_CM = 5f
    }
}
