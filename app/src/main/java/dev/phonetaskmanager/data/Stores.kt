package dev.phonetaskmanager.data

import android.content.Context
import dev.phonetaskmanager.core.AlertMemory
import dev.phonetaskmanager.core.AlertSettings
import dev.phonetaskmanager.core.HistPoint
import java.io.File

/**
 * Keeps about a week of readings in a small text file in the app's private storage, one line each.
 * Both the background check and the open app write here, at most one reading every few minutes.
 */
object HistoryStore {
    const val MIN_GAP_MS = 4 * 60 * 1000L + 30_000L
    private const val KEEP_MS = 8L * 24 * 60 * 60 * 1000
    private const val MAX_LINES = 5000

    private val lock = Any()
    @Volatile private var lastT: Long? = null

    private fun file(context: Context) = File(context.applicationContext.filesDir, "history.csv")

    /** Saves [p] unless the last reading is less than a few minutes old. Returns true when it saved. */
    fun record(context: Context, p: HistPoint): Boolean = synchronized(lock) {
        val f = file(context)
        val last = lastT ?: readLastTime(f).also { lastT = it }
        if (last != null && p.t - last in 0 until MIN_GAP_MS) return false
        runCatching { f.appendText(p.encode() + "\n") }.onFailure { return false }
        lastT = p.t
        if (f.length() > MAX_LINES * 60L) prune(f, p.t)
        true
    }

    fun read(context: Context, sinceMs: Long): List<HistPoint> = synchronized(lock) {
        val f = file(context)
        if (!f.exists()) return emptyList()
        runCatching {
            f.readLines().mapNotNull(HistPoint::decode).filter { it.t >= sinceMs }.sortedBy { it.t }
        }.getOrDefault(emptyList())
    }

    private fun readLastTime(f: File): Long? {
        if (!f.exists()) return null
        return runCatching { f.readLines().lastOrNull { it.isNotBlank() }?.let(HistPoint::decode)?.t }.getOrNull()
    }

    private fun prune(f: File, now: Long) {
        runCatching {
            val keep = f.readLines().filter { line -> HistPoint.decode(line)?.let { now - it.t <= KEEP_MS } == true }
            f.writeText(keep.joinToString("\n", postfix = "\n"))
        }
    }
}

object AlertStore {
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("alerts", Context.MODE_PRIVATE)

    fun settings(context: Context): AlertSettings {
        val p = prefs(context)
        val d = AlertSettings()
        return AlertSettings(
            chargeOn = p.getBoolean("chargeOn", d.chargeOn),
            chargeLevel = p.getInt("chargeLevel", d.chargeLevel),
            lowOn = p.getBoolean("lowOn", d.lowOn),
            lowLevel = p.getInt("lowLevel", d.lowLevel),
            heatOn = p.getBoolean("heatOn", d.heatOn),
            heatC = p.getInt("heatC", d.heatC),
        )
    }

    fun save(context: Context, s: AlertSettings) {
        prefs(context).edit()
            .putBoolean("chargeOn", s.chargeOn)
            .putInt("chargeLevel", s.chargeLevel)
            .putBoolean("lowOn", s.lowOn)
            .putInt("lowLevel", s.lowLevel)
            .putBoolean("heatOn", s.heatOn)
            .putInt("heatC", s.heatC)
            .apply()
    }

    fun memory(context: Context): AlertMemory {
        val p = prefs(context)
        val d = AlertMemory()
        return AlertMemory(
            chargeArmed = p.getBoolean("m.chargeArmed", d.chargeArmed),
            lowArmed = p.getBoolean("m.lowArmed", d.lowArmed),
            heatArmed = p.getBoolean("m.heatArmed", d.heatArmed),
            heatFiredAtMs = p.getLong("m.heatFiredAt", d.heatFiredAtMs),
        )
    }

    fun saveMemory(context: Context, m: AlertMemory) {
        prefs(context).edit()
            .putBoolean("m.chargeArmed", m.chargeArmed)
            .putBoolean("m.lowArmed", m.lowArmed)
            .putBoolean("m.heatArmed", m.heatArmed)
            .putLong("m.heatFiredAt", m.heatFiredAtMs)
            .apply()
    }
}
