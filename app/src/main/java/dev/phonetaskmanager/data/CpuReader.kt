package dev.phonetaskmanager.data

import android.os.Build
import android.os.Process
import android.os.SystemClock
import dev.phonetaskmanager.core.CoreFreq
import dev.phonetaskmanager.core.CpuInfoSummary
import dev.phonetaskmanager.core.CpuTimes
import dev.phonetaskmanager.core.ProcParsers
import java.io.File

/** Reads a small kernel file, or null if Android does not let this app read it. */
internal fun readSys(path: String): String? = try {
    File(path).readText()
} catch (_: Throwable) {
    null
}

data class ThermalZone(val name: String, val celsius: Double)

/** Static facts about the processor, read once. */
data class CpuStatic(
    val socName: String,
    val coreNames: List<String?>,
    val info: CpuInfoSummary?,
    val abis: List<String>,
    val procStatReadable: Boolean,
)

class CpuReader {
    private val cores: List<Int> =
        readSys("/sys/devices/system/cpu/possible")
            ?.let(ProcParsers::parseCpuRange)
            ?.takeIf { it.isNotEmpty() }
            ?: (0 until Runtime.getRuntime().availableProcessors()).toList()

    private val minKhz = HashMap<Int, Long?>()
    private val maxKhz = HashMap<Int, Long?>()

    private var lastStat: List<CpuTimes>? = null
    private var lastAppCpuMs: Long = Process.getElapsedCpuTime()
    private var lastAppWallMs: Long = SystemClock.elapsedRealtime()

    val coreCount: Int get() = cores.size

    val static: CpuStatic by lazy {
        val cpuinfo = readSys("/proc/cpuinfo")?.let(ProcParsers::parseCpuInfo)
        val names = cores.mapIndexed { pos, _ ->
            cpuinfo?.coreParts?.getOrNull(pos)?.let { (impl, part) -> ProcParsers.armCoreName(impl, part) }
        }
        CpuStatic(
            socName = socName(cpuinfo),
            coreNames = names,
            info = cpuinfo,
            abis = Build.SUPPORTED_ABIS.toList(),
            procStatReadable = readSys("/proc/stat") != null,
        )
    }

    private fun socName(info: CpuInfoSummary?): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val maker = Build.SOC_MANUFACTURER
            val model = Build.SOC_MODEL
            if (model.isNotBlank() && model != Build.UNKNOWN) {
                return if (maker.isNotBlank() && maker != Build.UNKNOWN) "$maker $model" else model
            }
        }
        return info?.hardware ?: info?.modelName ?: Build.HARDWARE
    }

    private fun limit(map: HashMap<Int, Long?>, core: Int, file: String, fallback: String): Long? =
        map.getOrPut(core) {
            val base = "/sys/devices/system/cpu/cpu$core/cpufreq/"
            ProcParsers.parseLongOrNull(readSys(base + file))
                ?: ProcParsers.parseLongOrNull(readSys(base + fallback))
        }

    fun readCores(): List<CoreFreq> = cores.map { i ->
        val base = "/sys/devices/system/cpu/cpu$i"
        // cpu0 has no "online" file on most phones; it is always online.
        val online = readSys("$base/online")?.trim()?.let { it == "1" } ?: true
        val cur = if (online) ProcParsers.parseLongOrNull(readSys("$base/cpufreq/scaling_cur_freq")) else null
        CoreFreq(
            index = i,
            curKhz = cur,
            minKhz = limit(minKhz, i, "cpuinfo_min_freq", "scaling_min_freq"),
            maxKhz = limit(maxKhz, i, "cpuinfo_max_freq", "scaling_max_freq"),
            online = online,
        )
    }

    fun governor(core: Int = 0): String? =
        readSys("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_governor")?.trim()

    /** Real overall CPU use from /proc/stat. Null on almost every phone since Android 8, which hides that file. */
    fun procStatUsage(): Double? {
        val now = readSys("/proc/stat")?.let(ProcParsers::parseProcStat)?.takeIf { it.isNotEmpty() } ?: return null
        val prev = lastStat
        lastStat = now
        if (prev == null) return null
        return ProcParsers.usageBetween(prev[0], now[0])
    }

    /** This app's own share of the whole CPU since the last call, 0..1. */
    fun appCpuShare(): Double {
        val cpu = Process.getElapsedCpuTime()
        val wall = SystemClock.elapsedRealtime()
        val dCpu = cpu - lastAppCpuMs
        val dWall = wall - lastAppWallMs
        lastAppCpuMs = cpu
        lastAppWallMs = wall
        if (dWall <= 0) return 0.0
        return (dCpu.toDouble() / dWall / cores.size.coerceAtLeast(1)).coerceIn(0.0, 1.0)
    }

    /** Temperature sensors exposed under /sys/class/thermal. Many newer phones block these; then the list is empty. */
    fun thermalZones(): List<ThermalZone> {
        val dir = File("/sys/class/thermal")
        val zones = try {
            dir.listFiles()?.filter { it.name.startsWith("thermal_zone") }.orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }
        return zones.mapNotNull { z ->
            val type = readSys("${z.path}/type")?.trim() ?: return@mapNotNull null
            val raw = ProcParsers.parseLongOrNull(readSys("${z.path}/temp")) ?: return@mapNotNull null
            val c = ProcParsers.thermalToCelsius(raw) ?: return@mapNotNull null
            ThermalZone(type, c)
        }.sortedBy { it.name }
    }
}
