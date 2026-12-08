package dev.phonetaskmanager.core

import kotlin.math.abs

/** One CPU core's clock speeds, in kHz, as read from /sys/devices/system/cpu/cpuN/cpufreq. */
data class CoreFreq(
    val index: Int,
    val curKhz: Long?,
    val minKhz: Long?,
    val maxKhz: Long?,
    val online: Boolean,
)

/** A group of cores that share the same top speed ("big", "little" ...). */
data class Cluster(val maxKhz: Long, val cores: List<Int>)

object CpuMath {

    /**
     * Android 8+ hides /proc/stat from apps, so real utilization is usually unknown.
     * This estimates how hard a core is working from where its clock sits between its min and max speed.
     * Returns 0..1, 0 for an offline core, or null when the speeds are unreadable.
     */
    fun coreLoadEstimate(c: CoreFreq): Double? {
        if (!c.online) return 0.0
        val cur = c.curKhz ?: return null
        val max = c.maxKhz ?: return null
        val min = c.minKhz ?: 0L
        if (max <= min) return null
        return ((cur - min).toDouble() / (max - min)).coerceIn(0.0, 1.0)
    }

    /** Average estimate across all cores, weighting each core by its top speed so big cores count more. */
    fun overallEstimate(cores: List<CoreFreq>): Double? {
        var weighted = 0.0
        var weights = 0.0
        for (c in cores) {
            val est = coreLoadEstimate(c) ?: continue
            val w = (c.maxKhz ?: 1L).toDouble().coerceAtLeast(1.0)
            weighted += est * w
            weights += w
        }
        return if (weights > 0) weighted / weights else null
    }

    /** Mean current clock of the online cores, in kHz. */
    fun averageSpeedKhz(cores: List<CoreFreq>): Long? {
        val speeds = cores.filter { it.online }.mapNotNull { it.curKhz }
        return if (speeds.isEmpty()) null else speeds.sum() / speeds.size
    }

    fun clusters(cores: List<CoreFreq>): List<Cluster> =
        cores.filter { it.maxKhz != null }
            .groupBy { it.maxKhz!! }
            .map { (max, list) -> Cluster(max, list.map { it.index }.sorted()) }
            .sortedBy { it.maxKhz }
}

object History {
    const val CAPACITY = 60

    /** Appends a value and keeps only the newest [cap] values. */
    fun push(list: List<Float>, value: Float, cap: Int = CAPACITY): List<Float> {
        val out = ArrayList<Float>(minOf(list.size + 1, cap))
        val start = (list.size + 1 - cap).coerceAtLeast(0)
        for (i in start until list.size) out.add(list[i])
        out.add(value)
        return out
    }
}

object Rates {
    /**
     * Bytes per second between two counter readings. Counters reset when an interface goes down,
     * so a negative difference is treated as 0, as is an unsupported (-1) counter.
     */
    fun perSecond(prevBytes: Long, prevMs: Long, nowBytes: Long, nowMs: Long): Double {
        if (prevBytes < 0 || nowBytes < 0) return 0.0
        val dt = nowMs - prevMs
        if (dt <= 0) return 0.0
        val db = nowBytes - prevBytes
        if (db < 0) return 0.0
        return db * 1000.0 / dt
    }
}

object BatteryMath {
    /**
     * BatteryManager.BATTERY_PROPERTY_CURRENT_NOW is documented in microamps, but some phones report milliamps,
     * and some flip the sign. Returns milliamps where positive means charging (current flowing into the battery).
     */
    fun normalizeCurrentMa(raw: Int?, charging: Boolean?): Long? {
        if (raw == null || raw == Int.MIN_VALUE || raw == Int.MAX_VALUE) return null
        if (raw == 0) return 0L
        var ma: Long = if (abs(raw.toLong()) >= 10_000L) raw / 1000L else raw.toLong()
        if (charging == true && ma < 0) ma = -ma
        if (charging == false && ma > 0) ma = -ma
        return ma
    }

    /** Estimated full capacity in mAh from the charge counter (µAh) and the level, or null when unreliable. */
    fun estimatedCapacityMah(chargeCounterUah: Int?, levelPercent: Int): Long? {
        if (chargeCounterUah == null || chargeCounterUah <= 0 || chargeCounterUah == Int.MIN_VALUE) return null
        if (levelPercent < 5 || levelPercent > 100) return null
        return (chargeCounterUah / 1000.0 / (levelPercent / 100.0)).toLong()
    }

    fun powerWatts(voltageMv: Int?, currentMa: Long?): Double? {
        if (voltageMv == null || voltageMv <= 0 || currentMa == null) return null
        return voltageMv / 1000.0 * currentMa / 1000.0
    }
}
