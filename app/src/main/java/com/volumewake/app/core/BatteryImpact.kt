package com.volumewake.app.core

enum class ImpactLevel { LOW, MEDIUM, HIGH }

enum class ImpactFeature { CORE, KEEP_ALIVE_AUDIO, CPU_AWAKE, PROXIMITY, SHAKE, OVERLAY }

data class ImpactItem(val feature: ImpactFeature, val percentPerDay: Double)

data class BatteryImpact(
    val level: ImpactLevel,
    val percentPerDay: Double,
    val items: List<ImpactItem>,
)

/**
 * A transparent *estimate* of what VolumeWake costs, shown in the app.
 *
 * Android does not expose per-feature battery numbers to apps, so these are rough figures from
 * typical devices (4500 mAh class): each enabled feature adds a fixed amount per day. They are
 * deliberately simple so the user can see which switch costs what.
 */
object BatteryImpactEstimator {
    private const val CORE = 0.3          // accessibility + idle foreground service
    private const val KEEP_ALIVE = 1.2    // silent audio track keeps the audio path open
    private const val CPU_AWAKE = 6.0     // continuous partial wake lock
    private const val PROXIMITY = 0.8     // wake-up proximity sensor while screen is off
    private const val SHAKE = 1.5         // accelerometer while screen is off
    private const val OVERLAY = 0.2       // one tiny window

    fun estimate(s: AppSettings): BatteryImpact {
        if (!s.serviceEnabled) return BatteryImpact(ImpactLevel.LOW, 0.0, emptyList())

        val items = buildList {
            add(ImpactItem(ImpactFeature.CORE, CORE))
            if (s.keepAliveAudio) add(ImpactItem(ImpactFeature.KEEP_ALIVE_AUDIO, KEEP_ALIVE))
            if (s.keepCpuAwake) add(ImpactItem(ImpactFeature.CPU_AWAKE, CPU_AWAKE))
            if (s.proximityWave) add(ImpactItem(ImpactFeature.PROXIMITY, PROXIMITY))
            if (s.shake) add(ImpactItem(ImpactFeature.SHAKE, SHAKE))
            if (s.overlayEnabled) add(ImpactItem(ImpactFeature.OVERLAY, OVERLAY))
        }
        val total = items.sumOf { it.percentPerDay }
        val level = when {
            total <= 2.0 -> ImpactLevel.LOW
            total <= 5.0 -> ImpactLevel.MEDIUM
            else -> ImpactLevel.HIGH
        }
        return BatteryImpact(level, total, items)
    }
}

/** Reads and writes the human-editable settings backup (a small key=value text file). */
object BackupCodec {
    const val HEADER = "# VolumeWake settings backup v1"

    fun encode(values: Map<String, String>): String = buildString {
        appendLine(HEADER)
        for ((k, v) in values) {
            // Values are plain tokens/numbers; strip line breaks defensively.
            appendLine("$k=${v.replace('\n', ' ').replace('\r', ' ')}")
        }
    }

    /** @return the parsed map, or null if [text] is not a VolumeWake backup. */
    fun decode(text: String): Map<String, String>? {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.firstOrNull() != HEADER) return null
        val out = linkedMapOf<String, String>()
        for (line in lines.drop(1)) {
            if (line.startsWith("#")) continue
            val idx = line.indexOf('=')
            if (idx <= 0) continue
            out[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
        }
        return out
    }
}
