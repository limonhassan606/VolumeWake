package com.volumewake.app.setup

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.annotation.StringRes
import com.volumewake.app.R
import java.util.Locale

/** Phone makers whose battery managers need special treatment. */
enum class Oem(@StringRes val labelRes: Int) {
    REALME(R.string.oem_realme),
    OPPO(R.string.oem_oppo),
    XIAOMI(R.string.oem_xiaomi),
    SAMSUNG(R.string.oem_samsung),
    VIVO(R.string.oem_vivo),
    OTHER(R.string.oem_other),
}

/** The three OEM-specific instruction texts shown in the Setup guide. */
data class OemInstructions(
    @StringRes val autoStart: Int,
    @StringRes val battery: Int,
    @StringRes val recents: Int,
)

object OemGuide {

    /** Detects the maker from Build.MANUFACTURER / BRAND. */
    fun detect(): Oem {
        val id = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase(Locale.ROOT)
        return when {
            "realme" in id -> Oem.REALME
            "oppo" in id || "oneplus" in id -> Oem.OPPO
            "xiaomi" in id || "redmi" in id || "poco" in id -> Oem.XIAOMI
            "samsung" in id -> Oem.SAMSUNG
            "vivo" in id || "iqoo" in id -> Oem.VIVO
            else -> Oem.OTHER
        }
    }

    fun instructions(oem: Oem): OemInstructions = when (oem) {
        Oem.REALME -> OemInstructions(R.string.oem_realme_autostart, R.string.oem_realme_battery, R.string.oem_realme_recents)
        Oem.OPPO -> OemInstructions(R.string.oem_oppo_autostart, R.string.oem_oppo_battery, R.string.oem_oppo_recents)
        Oem.XIAOMI -> OemInstructions(R.string.oem_xiaomi_autostart, R.string.oem_xiaomi_battery, R.string.oem_xiaomi_recents)
        Oem.SAMSUNG -> OemInstructions(R.string.oem_samsung_autostart, R.string.oem_samsung_battery, R.string.oem_samsung_recents)
        Oem.VIVO -> OemInstructions(R.string.oem_vivo_autostart, R.string.oem_vivo_battery, R.string.oem_vivo_recents)
        Oem.OTHER -> OemInstructions(R.string.oem_other_autostart, R.string.oem_other_battery, R.string.oem_other_recents)
    }

    private fun component(pkg: String, cls: String): Intent =
        Intent().setComponent(ComponentName(pkg, cls))

    /**
     * Known "auto-start / startup manager" screens, best effort. Component names change between
     * versions and are not part of any public API, so every entry may fail; callers try them in
     * order ([SystemIntents.launchFirst]) and fall back to the app-info screen.
     */
    fun autoStartIntents(oem: Oem): List<Intent> = when (oem) {
        Oem.REALME, Oem.OPPO -> listOf(
            component("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            component("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
            component("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            component("com.oplus.battery", "com.oplus.startupapp.view.StartupAppListActivity"),
            component("com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"),
        )
        Oem.XIAOMI -> listOf(
            component("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        )
        Oem.VIVO -> listOf(
            component("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            component("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            component("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
        )
        Oem.SAMSUNG -> listOf(
            component("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
            component("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
        )
        Oem.OTHER -> emptyList()
    }

    /** Known OEM battery-management screens (in addition to the standard Android ones). */
    fun batteryIntents(oem: Oem): List<Intent> = when (oem) {
        Oem.REALME, Oem.OPPO -> listOf(
            component("com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"),
            component("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            component("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"),
        )
        Oem.XIAOMI -> listOf(
            component("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"),
        )
        Oem.VIVO -> listOf(
            component("com.vivo.abe", "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity"),
            component("com.iqoo.powersaving", "com.iqoo.powersaving.PowerSavingManagerActivity"),
        )
        Oem.SAMSUNG -> listOf(
            component("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.usage.CheckableAppListActivity"),
            component("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
        )
        Oem.OTHER -> emptyList()
    }
}
