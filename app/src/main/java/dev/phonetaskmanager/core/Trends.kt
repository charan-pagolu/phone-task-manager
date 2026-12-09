package dev.phonetaskmanager.core

import java.util.Locale

/**
 * One background reading, saved every few minutes so the History page can draw the whole day.
 * Network counters are totals since the phone started (-1 when the phone doesn't report them).
 */
data class HistPoint(
    val t: Long,
    val battery: Int,
    val charging: Boolean,
    val tempC: Float?,
    val memUsed: Float,
    val rx: Long,
    val tx: Long,
    val mobileRx: Long,
    val mobileTx: Long,
) {
    fun encode(): String = listOf(
        t, battery, if (charging) 1 else 0,
        tempC?.let { (it * 10).toInt() } ?: "",
        (memUsed * 1000).toInt(), rx, tx, mobileRx, mobileTx,
    ).joinToString(",")

    companion object {
        fun decode(line: String): HistPoint? {
            val f = line.split(',')
            if (f.size < 9) return null
            return runCatching {
                HistPoint(
                    t = f[0].toLong(),
                    battery = f[1].toInt(),
                    charging = f[2] == "1",
                    tempC = f[3].takeIf { it.isNotEmpty() }?.toInt()?.div(10f),
                    memUsed = f[4].toInt() / 1000f,
                    rx = f[5].toLong(),
                    tx = f[6].toLong(),
                    mobileRx = f[7].toLong(),
                    mobileTx = f[8].toLong(),
                )
            }.getOrNull()
        }
    }
}

/** Data used in one time slot, split into mobile and everything else (Wi-Fi, Ethernet …). */
data class DataBucket(val startMs: Long, val wifiBytes: Long, val mobileBytes: Long) {
    val total: Long get() = wifiBytes + mobileBytes
}

data class BatteryDay(
    /** Percentage points lost while unplugged. */
    val usedPct: Int,
    /** Percentage points gained while charging. */
    val chargedPct: Int,
    /** Average drain in % per hour while unplugged, null with too little unplugged time. */
    val drainPerHour: Double?,
    val peakTempC: Float?,
    val avgTempC: Float?,
)

object Trends {
    /** Two readings further apart than this get a break in the line instead of a straight join. */
    const val GAP_MS = 50 * 60 * 1000L

    /**
     * Bytes moved between two counter readings. Counters restart at 0 when the phone reboots,
     * so a drop means everything in the new reading arrived since the restart.
     */
    fun counterDelta(prev: Long, now: Long): Long {
        if (prev < 0 || now < 0) return 0
        return if (now >= prev) now - prev else now
    }

    /**
     * Sums the data used between consecutive readings into [count] slots of [bucketMs] starting at [startMs].
     * Each step's data goes to the slot of the later reading.
     */
    fun dataBuckets(points: List<HistPoint>, startMs: Long, bucketMs: Long, count: Int): List<DataBucket> {
        val wifi = LongArray(count)
        val mobile = LongArray(count)
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            val idx = ((b.t - startMs) / bucketMs).toInt()
            if (idx !in 0 until count || b.t < startMs) continue
            val total = counterDelta(a.rx, b.rx) + counterDelta(a.tx, b.tx)
            val mob = counterDelta(a.mobileRx, b.mobileRx) + counterDelta(a.mobileTx, b.mobileTx)
            mobile[idx] += mob
            wifi[idx] += (total - mob).coerceAtLeast(0)
        }
        return List(count) { DataBucket(startMs + it * bucketMs, wifi[it], mobile[it]) }
    }

    fun batteryDay(points: List<HistPoint>): BatteryDay {
        var used = 0
        var charged = 0
        var unpluggedMs = 0L
        var unpluggedDrop = 0
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            if (a.battery < 0 || b.battery < 0) continue
            val d = b.battery - a.battery
            if (d < 0) used += -d else charged += d
            val gap = b.t - a.t
            if (!a.charging && !b.charging && gap in 1..GAP_MS) {
                unpluggedMs += gap
                unpluggedDrop += (-d).coerceAtLeast(0)
            }
        }
        val temps = points.mapNotNull { it.tempC }
        return BatteryDay(
            usedPct = used,
            chargedPct = charged,
            drainPerHour = if (unpluggedMs >= 45 * 60 * 1000L) unpluggedDrop / (unpluggedMs / 3_600_000.0) else null,
            peakTempC = temps.maxOrNull(),
            avgTempC = if (temps.isEmpty()) null else temps.average().toFloat(),
        )
    }

    /** Splits readings into runs with no gap longer than [gapMs], so the chart doesn't draw across missing time. */
    fun <T> runs(items: List<T>, time: (T) -> Long, gapMs: Long = GAP_MS): List<List<T>> {
        val out = ArrayList<List<T>>()
        var cur = ArrayList<T>()
        for (x in items) {
            if (cur.isNotEmpty() && time(x) - time(cur.last()) > gapMs) {
                out.add(cur)
                cur = ArrayList()
            }
            cur.add(x)
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }

    fun pct(v: Double): String = String.format(Locale.US, "%.1f", v)
}
