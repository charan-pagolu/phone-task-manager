package dev.phonetaskmanager.core

import java.util.Locale

/**
 * Turns saved History readings into a report you can share or save:
 * a spreadsheet (CSV) with one row per reading, and a short plain-text summary.
 * Pure Kotlin, so it's unit-tested; time formatting is passed in by the caller.
 */
object Report {

    const val CSV_HEADER =
        "Time,Battery %,Charging,Battery temp (°C),Memory in use %,Wi-Fi and other data (MB),Mobile data (MB)"

    /**
     * One row per reading. The data columns are what was used since the row before,
     * so they add up to the period's total. The first row's data is empty.
     */
    fun csv(points: List<HistPoint>, time: (Long) -> String): String {
        val sb = StringBuilder(CSV_HEADER).append("\r\n")
        for (i in points.indices) {
            val p = points[i]
            val cells = ArrayList<String>(7)
            cells += cell(time(p.t))
            cells += if (p.battery >= 0) p.battery.toString() else ""
            cells += if (p.battery >= 0) (if (p.charging) "yes" else "no") else ""
            cells += p.tempC?.let { String.format(Locale.US, "%.1f", it) } ?: ""
            cells += if (p.memUsed > 0f) String.format(Locale.US, "%.0f", p.memUsed * 100) else ""
            if (i == 0) {
                cells += ""
                cells += ""
            } else {
                val (wifi, mobile) = dataBetween(points[i - 1], p)
                cells += mb(wifi)
                cells += mb(mobile)
            }
            sb.append(cells.joinToString(",")).append("\r\n")
        }
        return sb.toString()
    }

    /** Data used between two readings, split into (Wi-Fi and other, mobile), in bytes. */
    fun dataBetween(a: HistPoint, b: HistPoint): Pair<Long, Long> {
        val total = Trends.counterDelta(a.rx, b.rx) + Trends.counterDelta(a.tx, b.tx)
        val mob = Trends.counterDelta(a.mobileRx, b.mobileRx) + Trends.counterDelta(a.mobileTx, b.mobileTx)
        return (total - mob).coerceAtLeast(0) to mob
    }

    /** A short summary of the period, for the body of a share or the top of a note. */
    fun summary(points: List<HistPoint>, title: String, period: String): String {
        val lines = ArrayList<String>()
        lines += "$title: $period"
        if (points.size < 2) {
            lines += "Not enough readings yet."
            return lines.joinToString("\n")
        }
        val day = Trends.batteryDay(points)
        var wifi = 0L
        var mobile = 0L
        for (i in 1 until points.size) {
            val (w, m) = dataBetween(points[i - 1], points[i])
            wifi += w
            mobile += m
        }
        val mem = points.map { it.memUsed }.filter { it > 0f }
        lines += "Battery: used ${day.usedPct}%, charged ${day.chargedPct}%" +
            (day.drainPerHour?.let { ", about ${Trends.pct(it)}% an hour unplugged" } ?: "")
        if (day.peakTempC != null && day.avgTempC != null) {
            lines += String.format(Locale.US, "Battery temperature: peak %.1f°C, average %.1f°C", day.peakTempC, day.avgTempC)
        }
        lines += "Data: ${Fmt.bytes(wifi + mobile)} (Wi-Fi and other ${Fmt.bytes(wifi)}, mobile ${Fmt.bytes(mobile)})"
        if (mem.isNotEmpty()) {
            lines += String.format(Locale.US, "Memory in use: average %.0f%%, peak %.0f%%", mem.average() * 100, mem.max() * 100.0)
        }
        lines += "Readings: ${points.size}"
        return lines.joinToString("\n")
    }

    /** A file name that's safe on every phone and computer, like phone-history-2026-12-09-today.csv. */
    fun fileName(dateText: String, rangeText: String): String {
        val safe = "phone-history-$dateText-$rangeText".lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return "$safe.csv"
    }

    private fun mb(bytes: Long): String = String.format(Locale.US, "%.2f", bytes / 1_000_000.0)

    /** Quotes a cell if it holds a comma, quote or line break. */
    fun cell(text: String): String =
        if (text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + text.replace("\"", "\"\"") + "\"" else text
}
