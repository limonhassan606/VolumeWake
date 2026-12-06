package com.volumewake.app.core

/*
 * Plain-Kotlin domain model. Nothing in this package may import android.* so that the
 * whole trigger logic can be unit-tested on the JVM.
 */

/** The two hardware volume keys. */
enum class VolumeKey {
    UP, DOWN;

    val other: VolumeKey get() = if (this == UP) DOWN else UP
}

/** A recognised gesture made with the volume keys. */
enum class GestureType { SINGLE, DOUBLE, LONG, BOTH }

/** Which key(s) a gesture rule listens to. */
enum class KeyScope {
    UP, DOWN, EITHER;

    fun covers(key: VolumeKey): Boolean = when (this) {
        UP -> key == VolumeKey.UP
        DOWN -> key == VolumeKey.DOWN
        EITHER -> true
    }
}

/** What a gesture does. */
enum class TriggerAction { NONE, SCREEN_ON, SCREEN_OFF, TOGGLE, POWER_MENU, SCREENSHOT }

/** When normal volume changes are suppressed for keys that are bound to a gesture. */
enum class BlockMode { OFF, SCREEN_OFF_ONLY, ALWAYS }

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }

enum class ShakeSensitivity { LOW, MEDIUM, HIGH }

/** One recognised gesture. [key] is null for [GestureType.BOTH]. */
data class Gesture(val type: GestureType, val key: VolumeKey?)

/** Where a key event came from. */
enum class InputSource { ACCESSIBILITY, MEDIA_SESSION, TEST }
