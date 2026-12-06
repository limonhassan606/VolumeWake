package com.volumewake.app.core

/**
 * All user settings in one immutable object.
 *
 * Settings are persisted as a flat string map ([toMap] / [fromMap]); this keeps DataStore code tiny,
 * makes backup/restore trivial, and lets us validate every value on the way in (a corrupt or
 * hand-edited file can never produce an out-of-range setting).
 */
data class AppSettings(
    // --- master switch -------------------------------------------------------------------
    val serviceEnabled: Boolean = false,

    // --- gesture rules -------------------------------------------------------------------
    val singleAction: TriggerAction = TriggerAction.NONE,
    val singleKey: KeyScope = KeyScope.EITHER,
    val doubleAction: TriggerAction = TriggerAction.TOGGLE,
    val doubleKey: KeyScope = KeyScope.EITHER,
    val longAction: TriggerAction = TriggerAction.NONE,
    val longKey: KeyScope = KeyScope.EITHER,
    val bothAction: TriggerAction = TriggerAction.POWER_MENU,

    // --- timing & behaviour --------------------------------------------------------------
    val pressSpeedMs: Int = DEFAULT_PRESS_SPEED_MS,
    val longPressMs: Int = DEFAULT_LONG_PRESS_MS,
    val haptic: Boolean = true,
    val blockMode: BlockMode = BlockMode.SCREEN_OFF_ONLY,
    val disableDuringCalls: Boolean = true,
    val disableDuringMedia: Boolean = false,

    // --- schedule (active hours) ---------------------------------------------------------
    val scheduleEnabled: Boolean = false,
    val scheduleStartMin: Int = 7 * 60,
    val scheduleEndMin: Int = 23 * 60,
    /** Bit 0 = Monday ... bit 6 = Sunday. */
    val scheduleDays: Int = ALL_DAYS,

    // --- appearance ----------------------------------------------------------------------
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,

    // --- reliability ---------------------------------------------------------------------
    val keepAliveAudio: Boolean = true,
    val keepCpuAwake: Boolean = false,
    val startOnBoot: Boolean = true,

    // --- backup wake methods -------------------------------------------------------------
    val proximityWave: Boolean = false,
    val shake: Boolean = false,
    val shakeSensitivity: ShakeSensitivity = ShakeSensitivity.MEDIUM,
    val chargerWake: Boolean = false,
    val doubleTapGuideDone: Boolean = false,

    // --- floating button -----------------------------------------------------------------
    val overlayEnabled: Boolean = false,
    val overlaySizeDp: Int = 56,
    val overlayOpacityPct: Int = 70,
    val overlayX: Int = -1,
    val overlayY: Int = -1,
    val overlayTapAction: TriggerAction = TriggerAction.SCREEN_OFF,
    val overlayLongPressAction: TriggerAction = TriggerAction.POWER_MENU,

    // --- setup wizard (things Android cannot tell us) ------------------------------------
    val autoStartConfirmed: Boolean = false,
    val recentsLockConfirmed: Boolean = false,
) {

    /** True if at least one gesture will do something. */
    val hasActiveGesture: Boolean
        get() = singleAction != TriggerAction.NONE || doubleAction != TriggerAction.NONE ||
            longAction != TriggerAction.NONE || bothAction != TriggerAction.NONE

    fun toTriggerConfig(): TriggerConfig = TriggerConfig(
        doubleWindowMs = pressSpeedMs.toLong(),
        longPressMs = longPressMs.toLong(),
        single = if (singleAction != TriggerAction.NONE) singleKey else null,
        double = if (doubleAction != TriggerAction.NONE) doubleKey else null,
        long = if (longAction != TriggerAction.NONE) longKey else null,
        both = bothAction != TriggerAction.NONE,
    )

    fun toMap(): Map<String, String> = linkedMapOf(
        "serviceEnabled" to serviceEnabled.toString(),
        "singleAction" to singleAction.name,
        "singleKey" to singleKey.name,
        "doubleAction" to doubleAction.name,
        "doubleKey" to doubleKey.name,
        "longAction" to longAction.name,
        "longKey" to longKey.name,
        "bothAction" to bothAction.name,
        "pressSpeedMs" to pressSpeedMs.toString(),
        "longPressMs" to longPressMs.toString(),
        "haptic" to haptic.toString(),
        "blockMode" to blockMode.name,
        "disableDuringCalls" to disableDuringCalls.toString(),
        "disableDuringMedia" to disableDuringMedia.toString(),
        "scheduleEnabled" to scheduleEnabled.toString(),
        "scheduleStartMin" to scheduleStartMin.toString(),
        "scheduleEndMin" to scheduleEndMin.toString(),
        "scheduleDays" to scheduleDays.toString(),
        "theme" to theme.name,
        "dynamicColor" to dynamicColor.toString(),
        "keepAliveAudio" to keepAliveAudio.toString(),
        "keepCpuAwake" to keepCpuAwake.toString(),
        "startOnBoot" to startOnBoot.toString(),
        "proximityWave" to proximityWave.toString(),
        "shake" to shake.toString(),
        "shakeSensitivity" to shakeSensitivity.name,
        "chargerWake" to chargerWake.toString(),
        "doubleTapGuideDone" to doubleTapGuideDone.toString(),
        "overlayEnabled" to overlayEnabled.toString(),
        "overlaySizeDp" to overlaySizeDp.toString(),
        "overlayOpacityPct" to overlayOpacityPct.toString(),
        "overlayX" to overlayX.toString(),
        "overlayY" to overlayY.toString(),
        "overlayTapAction" to overlayTapAction.name,
        "overlayLongPressAction" to overlayLongPressAction.name,
        "autoStartConfirmed" to autoStartConfirmed.toString(),
        "recentsLockConfirmed" to recentsLockConfirmed.toString(),
    )

    companion object {
        const val ALL_DAYS = 0b1111111
        const val DEFAULT_PRESS_SPEED_MS = 400
        const val DEFAULT_LONG_PRESS_MS = 600
        val PRESS_SPEED_RANGE = 200..800
        val LONG_PRESS_RANGE = 400..1500
        val OVERLAY_SIZE_RANGE = 40..96
        val OVERLAY_OPACITY_RANGE = 20..100

        /** A pristine instance, used as the source of defaults when parsing. */
        val defaults = AppSettings()

        /** Builds settings from a (possibly partial or corrupt) map; invalid values fall back to defaults. */
        fun fromMap(m: Map<String, String>): AppSettings {
            val d = defaults
            return AppSettings(
                serviceEnabled = m.bool("serviceEnabled", d.serviceEnabled),
                singleAction = m.enum("singleAction", d.singleAction),
                singleKey = m.enum("singleKey", d.singleKey),
                doubleAction = m.enum("doubleAction", d.doubleAction),
                doubleKey = m.enum("doubleKey", d.doubleKey),
                longAction = m.enum("longAction", d.longAction),
                longKey = m.enum("longKey", d.longKey),
                bothAction = m.enum("bothAction", d.bothAction),
                pressSpeedMs = m.int("pressSpeedMs", d.pressSpeedMs, PRESS_SPEED_RANGE),
                longPressMs = m.int("longPressMs", d.longPressMs, LONG_PRESS_RANGE),
                haptic = m.bool("haptic", d.haptic),
                blockMode = m.enum("blockMode", d.blockMode),
                disableDuringCalls = m.bool("disableDuringCalls", d.disableDuringCalls),
                disableDuringMedia = m.bool("disableDuringMedia", d.disableDuringMedia),
                scheduleEnabled = m.bool("scheduleEnabled", d.scheduleEnabled),
                scheduleStartMin = m.int("scheduleStartMin", d.scheduleStartMin, 0..1439),
                scheduleEndMin = m.int("scheduleEndMin", d.scheduleEndMin, 0..1439),
                scheduleDays = m.int("scheduleDays", d.scheduleDays, 0..ALL_DAYS),
                theme = m.enum("theme", d.theme),
                dynamicColor = m.bool("dynamicColor", d.dynamicColor),
                keepAliveAudio = m.bool("keepAliveAudio", d.keepAliveAudio),
                keepCpuAwake = m.bool("keepCpuAwake", d.keepCpuAwake),
                startOnBoot = m.bool("startOnBoot", d.startOnBoot),
                proximityWave = m.bool("proximityWave", d.proximityWave),
                shake = m.bool("shake", d.shake),
                shakeSensitivity = m.enum("shakeSensitivity", d.shakeSensitivity),
                chargerWake = m.bool("chargerWake", d.chargerWake),
                doubleTapGuideDone = m.bool("doubleTapGuideDone", d.doubleTapGuideDone),
                overlayEnabled = m.bool("overlayEnabled", d.overlayEnabled),
                overlaySizeDp = m.int("overlaySizeDp", d.overlaySizeDp, OVERLAY_SIZE_RANGE),
                overlayOpacityPct = m.int("overlayOpacityPct", d.overlayOpacityPct, OVERLAY_OPACITY_RANGE),
                overlayX = m.int("overlayX", d.overlayX, -1..100_000),
                overlayY = m.int("overlayY", d.overlayY, -1..100_000),
                overlayTapAction = m.enum("overlayTapAction", d.overlayTapAction),
                overlayLongPressAction = m.enum("overlayLongPressAction", d.overlayLongPressAction),
                autoStartConfirmed = m.bool("autoStartConfirmed", d.autoStartConfirmed),
                recentsLockConfirmed = m.bool("recentsLockConfirmed", d.recentsLockConfirmed),
            )
        }

        private fun Map<String, String>.bool(key: String, default: Boolean): Boolean =
            when (this[key]) {
                "true" -> true
                "false" -> false
                else -> default
            }

        private fun Map<String, String>.int(key: String, default: Int, range: IntRange): Int {
            val v = this[key]?.toIntOrNull() ?: return default
            return v.coerceIn(range.first, range.last)
        }

        private inline fun <reified E : Enum<E>> Map<String, String>.enum(key: String, default: E): E {
            val raw = this[key] ?: return default
            return enumValues<E>().firstOrNull { it.name == raw } ?: default
        }
    }
}
