package com.volumewake.app.core

/**
 * "Active hours" logic. Days are a bit mask: bit 0 = Monday ... bit 6 = Sunday.
 */
object ActiveSchedule {

    /**
     * @param minuteOfDay 0..1439
     * @param dayIndex 0 = Monday ... 6 = Sunday
     */
    fun isActive(
        enabled: Boolean,
        startMin: Int,
        endMin: Int,
        daysMask: Int,
        minuteOfDay: Int,
        dayIndex: Int,
    ): Boolean {
        if (!enabled) return true
        if (startMin == endMin) return dayEnabled(daysMask, dayIndex) // whole day on the selected days
        return if (startMin < endMin) {
            dayEnabled(daysMask, dayIndex) && minuteOfDay in startMin until endMin
        } else {
            // Overnight window, e.g. 22:00 -> 07:00. The part after midnight belongs to the
            // day on which the window started.
            when {
                minuteOfDay >= startMin -> dayEnabled(daysMask, dayIndex)
                minuteOfDay < endMin -> dayEnabled(daysMask, (dayIndex + 6) % 7)
                else -> false
            }
        }
    }

    fun isActive(s: AppSettings, minuteOfDay: Int, dayIndex: Int): Boolean =
        isActive(s.scheduleEnabled, s.scheduleStartMin, s.scheduleEndMin, s.scheduleDays, minuteOfDay, dayIndex)

    private fun dayEnabled(mask: Int, dayIndex: Int): Boolean = (mask shr dayIndex) and 1 == 1

    /** Formats minutes since midnight as HH:mm (24 h). Locale-independent on purpose. */
    fun format(minuteOfDay: Int): String {
        val h = (minuteOfDay / 60).coerceIn(0, 23)
        val m = (minuteOfDay % 60).coerceIn(0, 59)
        return String.format(java.util.Locale.ROOT, "%02d:%02d", h, m)
    }
}

/** Decides whether gestures should be handled right now and whether a key press must be swallowed. */
object TriggerGate {

    fun isAllowed(
        s: AppSettings,
        minuteOfDay: Int,
        dayIndex: Int,
        inCall: Boolean,
        otherMediaPlaying: Boolean,
    ): Boolean {
        if (!s.serviceEnabled) return false
        if (s.disableDuringCalls && inCall) return false
        if (s.disableDuringMedia && otherMediaPlaying) return false
        return ActiveSchedule.isActive(s, minuteOfDay, dayIndex)
    }

    /** True if [key] takes part in at least one enabled gesture. */
    fun isKeyBound(s: AppSettings, key: VolumeKey): Boolean =
        (s.singleAction != TriggerAction.NONE && s.singleKey.covers(key)) ||
            (s.doubleAction != TriggerAction.NONE && s.doubleKey.covers(key)) ||
            (s.longAction != TriggerAction.NONE && s.longKey.covers(key)) ||
            s.bothAction != TriggerAction.NONE

    /**
     * Whether the key event should be consumed so Android does not change the volume.
     * The caller must already have checked [isAllowed]; blocking while a call is active
     * would make it impossible to change the call volume.
     */
    fun shouldBlockKey(s: AppSettings, key: VolumeKey, screenInteractive: Boolean): Boolean {
        if (!isKeyBound(s, key)) return false
        return when (s.blockMode) {
            BlockMode.OFF -> false
            BlockMode.SCREEN_OFF_ONLY -> !screenInteractive
            BlockMode.ALWAYS -> true
        }
    }
}
