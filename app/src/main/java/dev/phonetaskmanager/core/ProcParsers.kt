package dev.phonetaskmanager.core

/** Jiffies counters from one line of /proc/stat. */
data class CpuTimes(val total: Long, val idle: Long)

/** What /proc/cpuinfo tells us that is useful to show. */
data class CpuInfoSummary(
    val processorCount: Int,
    val hardware: String?,
    val modelName: String?,
    val features: List<String>,
    /** Per-core "implementer:part" pairs, in processor order (ARM only). */
    val coreParts: List<Pair<String, String>>,
)

/** Parsers for the Linux files Android still lets normal apps read. Pure Kotlin, unit-tested. */
object ProcParsers {

    /** "/proc/meminfo" -> name to bytes ("MemTotal: 7812345 kB" -> "MemTotal" to 7999841280). */
    fun parseMemInfo(text: String): Map<String, Long> {
        val out = LinkedHashMap<String, Long>()
        for (line in text.lineSequence()) {
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val key = line.substring(0, colon).trim()
            val parts = line.substring(colon + 1).trim().split(Regex("\\s+"))
            val number = parts.firstOrNull()?.toLongOrNull() ?: continue
            val unit = parts.getOrNull(1)?.lowercase()
            out[key] = if (unit == "kb") number * 1024 else number
        }
        return out
    }

    /** "/proc/stat" -> list where index 0 is the "cpu" total line and then cpu0, cpu1, ... */
    fun parseProcStat(text: String): List<CpuTimes> {
        val out = ArrayList<CpuTimes>()
        for (line in text.lineSequence()) {
            if (!line.startsWith("cpu")) continue
            val parts = line.trim().split(Regex("\\s+"))
            val nums = parts.drop(1).mapNotNull { it.toLongOrNull() }
            if (nums.size < 4) continue
            // user nice system idle iowait irq softirq steal (guest values are already in user/nice)
            val used = nums.take(8)
            val idle = nums[3] + (nums.getOrNull(4) ?: 0L)
            out.add(CpuTimes(total = used.sum(), idle = idle))
        }
        return out
    }

    /** Busy fraction 0..1 between two /proc/stat readings, or null if the counters did not move. */
    fun usageBetween(a: CpuTimes, b: CpuTimes): Double? {
        val dTotal = b.total - a.total
        val dIdle = b.idle - a.idle
        if (dTotal <= 0) return null
        return ((dTotal - dIdle).toDouble() / dTotal).coerceIn(0.0, 1.0)
    }

    /** "0-3,5,7-8" -> [0,1,2,3,5,7,8]. */
    fun parseCpuRange(text: String): List<Int> {
        val out = ArrayList<Int>()
        for (part in text.trim().split(',')) {
            val p = part.trim()
            if (p.isEmpty()) continue
            val dash = p.indexOf('-')
            if (dash > 0) {
                val a = p.substring(0, dash).toIntOrNull() ?: continue
                val b = p.substring(dash + 1).toIntOrNull() ?: continue
                for (i in a..b) out.add(i)
            } else {
                p.toIntOrNull()?.let { out.add(it) }
            }
        }
        return out.distinct().sorted()
    }

    fun parseCpuInfo(text: String): CpuInfoSummary {
        var processors = 0
        var hardware: String? = null
        var model: String? = null
        var features: List<String> = emptyList()
        val parts = ArrayList<Pair<String, String>>()
        var implementer: String? = null
        for (line in text.lineSequence()) {
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val key = line.substring(0, colon).trim()
            val value = line.substring(colon + 1).trim()
            when (key.lowercase()) {
                "processor" -> if (value.toIntOrNull() != null) processors++
                "hardware" -> hardware = value
                "model name" -> if (model == null) model = value
                "features", "flags" -> if (features.isEmpty()) features = value.split(Regex("\\s+")).filter { it.isNotBlank() }
                "cpu implementer" -> implementer = value
                "cpu part" -> {
                    parts.add((implementer ?: "?") to value)
                    implementer = null
                }
            }
        }
        return CpuInfoSummary(processors, hardware, model, features, parts)
    }

    /** Best-effort name for an ARM core from /proc/cpuinfo implementer + part, e.g. 0x41/0xd05 -> "Cortex-A55". */
    fun armCoreName(implementer: String, part: String): String? {
        val impl = implementer.lowercase().removePrefix("0x").toIntOrNull(16) ?: return null
        val p = part.lowercase().removePrefix("0x").toIntOrNull(16) ?: return null
        if (impl == 0x41) {
            return when (p) {
                0xd03 -> "Cortex-A53"; 0xd04 -> "Cortex-A35"; 0xd05 -> "Cortex-A55"
                0xd07 -> "Cortex-A57"; 0xd08 -> "Cortex-A72"; 0xd09 -> "Cortex-A73"
                0xd0a -> "Cortex-A75"; 0xd0b -> "Cortex-A76"; 0xd0d -> "Cortex-A77"
                0xd41 -> "Cortex-A78"; 0xd44 -> "Cortex-X1"; 0xd46 -> "Cortex-A510"
                0xd47 -> "Cortex-A710"; 0xd48 -> "Cortex-X2"; 0xd4d -> "Cortex-A715"
                0xd4e -> "Cortex-X3"; 0xd80 -> "Cortex-A520"; 0xd81 -> "Cortex-A720"
                0xd82 -> "Cortex-X4"; 0xd85 -> "Cortex-X925"; 0xd87 -> "Cortex-A725"
                else -> null
            }
        }
        if (impl == 0x51) {
            return when (p) {
                0x800, 0x802, 0x804 -> "Kryo Gold"
                0x801, 0x803, 0x805 -> "Kryo Silver"
                else -> null
            }
        }
        return null
    }

    /** Reads a sysfs value like "1804800\n" as a Long. */
    fun parseLongOrNull(text: String?): Long? = text?.trim()?.toLongOrNull()

    /**
     * Thermal zone "temp" files are usually milli-degrees (45000), sometimes deci-degrees (450) or plain degrees (45).
     * Returns degrees Celsius, or null when the value is implausible.
     */
    fun thermalToCelsius(raw: Long): Double? {
        val c = when {
            raw > 1000 -> raw / 1000.0
            raw > 200 -> raw / 10.0
            else -> raw.toDouble()
        }
        return if (c in -40.0..150.0) c else null
    }
}
