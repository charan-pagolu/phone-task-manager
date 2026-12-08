package dev.phonetaskmanager.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Formatting helpers. Pure Kotlin so they can be unit-tested on a normal JVM. */
object Fmt {
    private val byteUnits = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

    /** 1536 -> "1.5 KB". Uses 1024 steps, like Windows Task Manager. Negative -> "—". */
    fun bytes(value: Long, decimals: Int = 1): String {
        if (value < 0) return "—"
        if (value < 1024) return "$value B"
        var v = value.toDouble()
        var i = 0
        while (v >= 1024 && i < byteUnits.size - 1) {
            v /= 1024
            i++
        }
        return String.format(Locale.US, "%.${decimals}f %s", v, byteUnits[i])
    }

    /** Bytes per second as "1.2 MB/s". */
    fun rate(bytesPerSec: Double): String {
        if (bytesPerSec.isNaN() || bytesPerSec < 0) return "—"
        return bytes(bytesPerSec.roundToLong()) + "/s"
    }

    /** Bytes per second as bits: "12.4 Mbps" (decimal, like Task Manager's network graph). */
    fun bits(bytesPerSec: Double): String {
        if (bytesPerSec.isNaN() || bytesPerSec < 0) return "—"
        val b = bytesPerSec * 8
        return when {
            b >= 1e9 -> String.format(Locale.US, "%.1f Gbps", b / 1e9)
            b >= 1e6 -> String.format(Locale.US, "%.1f Mbps", b / 1e6)
            b >= 1e3 -> String.format(Locale.US, "%.0f Kbps", b / 1e3)
            else -> String.format(Locale.US, "%.0f bps", b)
        }
    }

    /** Short human duration: "2 d 3 h", "3 h 12 m", "4 m 2 s", "12 s". */
    fun duration(ms: Long): String {
        if (ms < 0) return "—"
        val s = ms / 1000
        val d = s / 86_400
        val h = (s % 86_400) / 3_600
        val m = (s % 3_600) / 60
        val sec = s % 60
        return when {
            d > 0 -> "$d d $h h"
            h > 0 -> "$h h $m m"
            m > 0 -> "$m m $sec s"
            else -> "$sec s"
        }
    }

    /** Task Manager style uptime "d:hh:mm:ss". */
    fun uptime(ms: Long): String {
        if (ms < 0) return "—"
        val s = ms / 1000
        val d = s / 86_400
        val h = (s % 86_400) / 3_600
        val m = (s % 3_600) / 60
        val sec = s % 60
        return String.format(Locale.US, "%d:%02d:%02d:%02d", d, h, m, sec)
    }

    /** CPU frequency in kHz -> "1.80 GHz" or "300 MHz". */
    fun freqKhz(khz: Long?): String {
        if (khz == null || khz <= 0) return "—"
        return if (khz >= 1_000_000) {
            String.format(Locale.US, "%.2f GHz", khz / 1_000_000.0)
        } else {
            String.format(Locale.US, "%d MHz", khz / 1000)
        }
    }

    /** 0..1 fraction -> "42%". */
    fun percent(fraction: Double?, decimals: Int = 0): String {
        if (fraction == null || fraction.isNaN()) return "—"
        return String.format(Locale.US, "%.${decimals}f%%", fraction * 100)
    }

    fun celsius(c: Double?): String {
        if (c == null || c.isNaN()) return "—"
        return String.format(Locale.US, "%.1f °C", c)
    }

    /** Milliamps with sign, "+850 mA" (charging) or "−420 mA". */
    fun milliamps(ma: Long?): String {
        if (ma == null) return "—"
        val sign = if (ma > 0) "+" else if (ma < 0) "−" else ""
        return "$sign${abs(ma)} mA"
    }

    fun watts(w: Double?): String {
        if (w == null || w.isNaN()) return "—"
        return String.format(Locale.US, "%.2f W", w)
    }

    fun number(v: Double, decimals: Int = 2): String = String.format(Locale.US, "%.${decimals}f", v)
}
