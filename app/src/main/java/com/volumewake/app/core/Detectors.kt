package com.volumewake.app.core

import kotlin.math.sqrt

/**
 * Recognises a "hand wave" over the proximity sensor: the sensor goes NEAR and then FAR again
 * quickly. A phone being pulled out of a pocket stays NEAR for much longer, so it is ignored.
 */
class WaveDetector(
    private val minNearMs: Long = 40,
    private val maxNearMs: Long = 1500,
    private val cooldownMs: Long = 2000,
) {
    private var nearSince = -1L
    private var lastFire = Long.MIN_VALUE / 4

    /** @return true when a wave was just completed. */
    fun onProximity(isNear: Boolean, nowMs: Long): Boolean {
        if (isNear) {
            if (nearSince < 0) nearSince = nowMs
            return false
        }
        val since = nearSince
        nearSince = -1
        if (since < 0) return false
        val nearFor = nowMs - since
        if (nearFor in minNearMs..maxNearMs && nowMs - lastFire >= cooldownMs) {
            lastFire = nowMs
            return true
        }
        return false
    }

    fun reset() {
        nearSince = -1
    }
}

/**
 * Counts hard accelerometer peaks. Three peaks inside [windowMs] make a shake.
 * Peaks closer together than [debounceMs] belong to the same swing and count once.
 */
class ShakeDetector(
    private val thresholdG: Float,
    private val requiredPeaks: Int = 3,
    private val windowMs: Long = 1500,
    private val debounceMs: Long = 120,
    private val cooldownMs: Long = 3000,
) {
    constructor(sensitivity: ShakeSensitivity) : this(thresholdFor(sensitivity))

    private var peaks = 0
    private var firstPeakAt = 0L
    private var lastPeakAt = Long.MIN_VALUE / 4
    private var lastFire = Long.MIN_VALUE / 4

    /** @param x,y,z raw accelerometer values in m/s² (gravity included). */
    fun onSample(x: Float, y: Float, z: Float, nowMs: Long): Boolean {
        val g = sqrt(x * x + y * y + z * z) / GRAVITY
        if (g < thresholdG) return false
        if (nowMs - lastPeakAt < debounceMs) return false
        lastPeakAt = nowMs

        if (peaks == 0 || nowMs - firstPeakAt > windowMs) {
            peaks = 0
            firstPeakAt = nowMs
        }
        peaks++
        if (peaks >= requiredPeaks) {
            peaks = 0
            if (nowMs - lastFire >= cooldownMs) {
                lastFire = nowMs
                return true
            }
        }
        return false
    }

    fun reset() {
        peaks = 0
    }

    companion object {
        const val GRAVITY = 9.80665f

        fun thresholdFor(s: ShakeSensitivity): Float = when (s) {
            ShakeSensitivity.LOW -> 3.2f
            ShakeSensitivity.MEDIUM -> 2.7f
            ShakeSensitivity.HIGH -> 2.2f
        }
    }
}
