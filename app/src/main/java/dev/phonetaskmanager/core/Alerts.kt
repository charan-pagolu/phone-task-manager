package dev.phonetaskmanager.core

/** What the user chose on the Alerts sheet. Levels are battery %, [heatC] is battery temperature in °C. */
data class AlertSettings(
    val chargeOn: Boolean = false,
    val chargeLevel: Int = 80,
    val lowOn: Boolean = false,
    val lowLevel: Int = 20,
    val heatOn: Boolean = false,
    val heatC: Int = 42,
) {
    val anyOn: Boolean get() = chargeOn || lowOn || heatOn
}

/**
 * What the checker remembers between runs so each alert fires once per crossing, not on every check.
 * "Armed" means the condition was last seen on the safe side, so crossing it should alert.
 */
data class AlertMemory(
    val chargeArmed: Boolean = false,
    val lowArmed: Boolean = false,
    val heatArmed: Boolean = true,
    val heatFiredAtMs: Long = 0L,
)

enum class AlertKind { Charged, Low, Hot }

object AlertLogic {
    /** The shortest gap between two heat alerts, even if the battery cools and heats again. */
    const val HEAT_COOLDOWN_MS = 30 * 60 * 1000L

    /**
     * Decides which alerts to post for this reading and what to remember for the next one.
     * - Charged: fires when a charging battery climbs from below the target to the target or above.
     *   Plugging in when the battery is already past the target stays quiet.
     * - Low: fires when an unplugged battery falls from above the level to the level or below.
     * - Hot: fires when the battery reaches the limit, then waits until it is 3 °C cooler (and 30 minutes have passed).
     */
    fun evaluate(
        s: AlertSettings,
        m: AlertMemory,
        level: Int,
        charging: Boolean,
        tempC: Double?,
        nowMs: Long,
    ): Pair<List<AlertKind>, AlertMemory> {
        if (level < 0) return emptyList<AlertKind>() to m
        val out = ArrayList<AlertKind>(2)
        var mem = m

        // Charged
        mem = when {
            !charging -> mem.copy(chargeArmed = false)
            level < s.chargeLevel -> mem.copy(chargeArmed = true)
            mem.chargeArmed -> {
                if (s.chargeOn) out += AlertKind.Charged
                mem.copy(chargeArmed = false)
            }
            else -> mem
        }

        // Low
        mem = when {
            charging || level > s.lowLevel -> mem.copy(lowArmed = true)
            mem.lowArmed -> {
                if (s.lowOn) out += AlertKind.Low
                mem.copy(lowArmed = false)
            }
            else -> mem
        }

        // Hot
        if (tempC != null) {
            mem = when {
                tempC <= s.heatC - 3 -> mem.copy(heatArmed = true)
                tempC >= s.heatC && mem.heatArmed && nowMs - mem.heatFiredAtMs >= HEAT_COOLDOWN_MS -> {
                    if (s.heatOn) out += AlertKind.Hot
                    mem.copy(heatArmed = false, heatFiredAtMs = if (s.heatOn) nowMs else mem.heatFiredAtMs)
                }
                else -> mem
            }
        }
        return out to mem
    }

    /**
     * How soon to check again when an alert is close, so it arrives on time instead of up to 15 minutes late.
     * Null means the regular 15-minute check is soon enough.
     */
    fun nextCheckDelayMs(s: AlertSettings, level: Int, charging: Boolean, tempC: Double?): Long? {
        if (level < 0) return null
        val delays = ArrayList<Long>(3)
        if (s.chargeOn && charging && level < s.chargeLevel) {
            val gap = s.chargeLevel - level
            delays += when {
                gap <= 2 -> 60_000L
                gap <= 6 -> 2 * 60_000L
                gap <= 15 -> 5 * 60_000L
                else -> 10 * 60_000L
            }
        }
        if (s.lowOn && !charging && level > s.lowLevel && level <= s.lowLevel + 5) delays += 5 * 60_000L
        if (s.heatOn && tempC != null && tempC >= s.heatC - 4) delays += 3 * 60_000L
        return delays.minOrNull()
    }
}
