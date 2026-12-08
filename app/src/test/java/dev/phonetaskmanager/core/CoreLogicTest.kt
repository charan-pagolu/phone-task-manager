package dev.phonetaskmanager.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FmtTest {
    @Test fun bytes() {
        assertEquals("512 B", Fmt.bytes(512))
        assertEquals("1.5 KB", Fmt.bytes(1536))
        assertEquals("1.0 GB", Fmt.bytes(1L shl 30))
        assertEquals("—", Fmt.bytes(-1))
    }

    @Test fun bitsAndRate() {
        assertEquals("8.0 Mbps", Fmt.bits(1_000_000.0))
        assertEquals("80 Kbps", Fmt.bits(10_000.0))
        assertEquals("1.0 MB/s", Fmt.rate(1024.0 * 1024))
    }

    @Test fun durations() {
        assertEquals("12 s", Fmt.duration(12_000))
        assertEquals("4 m 2 s", Fmt.duration(242_000))
        assertEquals("3 h 12 m", Fmt.duration((3 * 3600 + 12 * 60) * 1000L))
        assertEquals("2 d 3 h", Fmt.duration((2 * 86400 + 3 * 3600) * 1000L))
        assertEquals("1:02:03:04", Fmt.uptime((86400 + 2 * 3600 + 3 * 60 + 4) * 1000L))
    }

    @Test fun freq() {
        assertEquals("1.80 GHz", Fmt.freqKhz(1_804_800))
        assertEquals("300 MHz", Fmt.freqKhz(300_000))
        assertEquals("—", Fmt.freqKhz(null))
    }

    @Test fun milliamps() {
        assertEquals("+850 mA", Fmt.milliamps(850))
        assertEquals("−420 mA", Fmt.milliamps(-420))
    }
}

class ProcParsersTest {
    private val meminfo = """
        MemTotal:        7812344 kB
        MemFree:          201220 kB
        MemAvailable:    3120044 kB
        Buffers:            1024 kB
        Cached:          2654320 kB
        SwapTotal:       4194300 kB
        SwapFree:        2097152 kB
        HugePages_Total:       0
    """.trimIndent()

    @Test fun memInfo() {
        val m = ProcParsers.parseMemInfo(meminfo)
        assertEquals(7812344L * 1024, m["MemTotal"])
        assertEquals(2654320L * 1024, m["Cached"])
        assertEquals(0L, m["HugePages_Total"])
    }

    @Test fun procStat() {
        val a = ProcParsers.parseProcStat("cpu  100 0 100 700 100 0 0 0 0 0\ncpu0 50 0 50 350 50 0 0 0 0 0\nintr 1 2 3")
        val b = ProcParsers.parseProcStat("cpu  200 0 200 800 100 0 0 0 0 0\ncpu0 100 0 100 400 50 0 0 0 0 0")
        assertEquals(2, a.size)
        // total moved 300, idle (idle+iowait) moved 100 -> 2/3 busy
        assertEquals(2.0 / 3.0, ProcParsers.usageBetween(a[0], b[0])!!, 1e-9)
        assertNull(ProcParsers.usageBetween(a[0], a[0]))
    }

    @Test fun cpuRange() {
        assertEquals(listOf(0, 1, 2, 3, 5, 7, 8), ProcParsers.parseCpuRange("0-3,5,7-8\n"))
        assertEquals(listOf(0), ProcParsers.parseCpuRange("0"))
        assertEquals(emptyList<Int>(), ProcParsers.parseCpuRange(""))
    }

    @Test fun cpuInfoArm() {
        val text = """
            processor	: 0
            BogoMIPS	: 38.40
            Features	: fp asimd evtstrm aes pmull sha1 sha2 crc32
            CPU implementer	: 0x41
            CPU part	: 0xd05

            processor	: 1
            CPU implementer	: 0x41
            CPU part	: 0xd41

            Hardware	: Qualcomm Technologies, Inc SM8250
        """.trimIndent()
        val info = ProcParsers.parseCpuInfo(text)
        assertEquals(2, info.processorCount)
        assertEquals("Qualcomm Technologies, Inc SM8250", info.hardware)
        assertTrue(info.features.contains("aes"))
        assertEquals("Cortex-A55", ProcParsers.armCoreName(info.coreParts[0].first, info.coreParts[0].second))
        assertEquals("Cortex-A78", ProcParsers.armCoreName(info.coreParts[1].first, info.coreParts[1].second))
        assertNull(ProcParsers.armCoreName("0x48", "0xd40"))
    }

    @Test fun thermal() {
        assertEquals(45.0, ProcParsers.thermalToCelsius(45000)!!, 1e-9)
        assertEquals(45.0, ProcParsers.thermalToCelsius(450)!!, 1e-9)
        assertEquals(45.0, ProcParsers.thermalToCelsius(45)!!, 1e-9)
        assertNull(ProcParsers.thermalToCelsius(-273000))
    }
}

class MetricsTest {
    @Test fun coreEstimate() {
        val c = CoreFreq(0, curKhz = 1_000_000, minKhz = 0, maxKhz = 2_000_000, online = true)
        assertEquals(0.5, CpuMath.coreLoadEstimate(c)!!, 1e-9)
        assertEquals(0.0, CpuMath.coreLoadEstimate(c.copy(online = false))!!, 1e-9)
        assertNull(CpuMath.coreLoadEstimate(c.copy(curKhz = null)))
        assertEquals(1.0, CpuMath.coreLoadEstimate(c.copy(curKhz = 3_000_000))!!, 1e-9)
    }

    @Test fun overallWeightsBigCores() {
        val little = CoreFreq(0, 300_000, 300_000, 1_800_000, true) // idle
        val big = CoreFreq(1, 3_000_000, 300_000, 3_000_000, true) // flat out
        val est = CpuMath.overallEstimate(listOf(little, big))!!
        assertEquals(3.0 / 4.8, est, 1e-9)
        assertNull(CpuMath.overallEstimate(listOf(little.copy(curKhz = null))))
    }

    @Test fun clustersAndSpeed() {
        val cores = listOf(
            CoreFreq(0, 1_000_000, 300_000, 1_800_000, true),
            CoreFreq(1, 1_200_000, 300_000, 1_800_000, true),
            CoreFreq(2, null, 300_000, 2_800_000, false),
        )
        val cl = CpuMath.clusters(cores)
        assertEquals(2, cl.size)
        assertEquals(listOf(0, 1), cl[0].cores)
        assertEquals(1_100_000L, CpuMath.averageSpeedKhz(cores))
    }

    @Test fun historyCapsAtCapacity() {
        var h = emptyList<Float>()
        repeat(100) { h = History.push(h, it.toFloat()) }
        assertEquals(History.CAPACITY, h.size)
        assertEquals(99f, h.last())
        assertEquals(40f, h.first())
    }

    @Test fun rates() {
        assertEquals(1000.0, Rates.perSecond(0, 0, 500, 500), 1e-9)
        assertEquals(0.0, Rates.perSecond(1000, 0, 10, 1000), 1e-9) // counter reset
        assertEquals(0.0, Rates.perSecond(-1, 0, -1, 1000), 1e-9) // unsupported
        assertEquals(0.0, Rates.perSecond(0, 1000, 100, 1000), 1e-9) // no time passed
    }

    @Test fun batteryCurrent() {
        // microamps, discharging, reported negative: stays negative
        assertEquals(-420L, BatteryMath.normalizeCurrentMa(-420_000, false))
        // microamps, charging but reported negative by an OEM: flipped to positive
        assertEquals(1500L, BatteryMath.normalizeCurrentMa(-1_500_000, true))
        // milliamps reported directly
        assertEquals(-350L, BatteryMath.normalizeCurrentMa(350, false))
        assertNull(BatteryMath.normalizeCurrentMa(Int.MIN_VALUE, false))
        assertNull(BatteryMath.normalizeCurrentMa(null, true))
    }

    @Test fun batteryCapacityAndPower() {
        assertEquals(4000L, BatteryMath.estimatedCapacityMah(2_000_000, 50))
        assertNull(BatteryMath.estimatedCapacityMah(2_000_000, 2))
        assertEquals(-1.6, BatteryMath.powerWatts(4000, -400)!!, 1e-9)
    }
}

class UsageMathTest {
    private fun e(pkg: String, type: Int, t: Long, cls: String? = "$pkg.Main") = UsageEvt(pkg, type, t, cls)

    @Test fun simpleVisits() {
        val s = UsageMath.summarize(
            listOf(
                e("a", EvtType.ACTIVITY_RESUMED, 1_000),
                e("a", EvtType.ACTIVITY_PAUSED, 61_000),
                e("b", EvtType.ACTIVITY_RESUMED, 62_000),
                e("b", EvtType.ACTIVITY_PAUSED, 92_000),
                e("a", EvtType.ACTIVITY_RESUMED, 200_000),
            ),
            windowStart = 0,
            windowEnd = 260_000,
        )
        assertEquals(60_000L + 60_000L, s.foregroundMs["a"])
        assertEquals(30_000L, s.foregroundMs["b"])
        assertEquals(2, s.opens["a"])
        assertEquals(setOf("a"), s.inForegroundNow)
    }

    @Test fun switchingActivitiesInsideOneAppIsOneVisit() {
        val s = UsageMath.summarize(
            listOf(
                e("a", EvtType.ACTIVITY_RESUMED, 0, "a.One"),
                e("a", EvtType.ACTIVITY_PAUSED, 10_000, "a.One"),
                e("a", EvtType.ACTIVITY_RESUMED, 10_100, "a.Two"),
                e("a", EvtType.ACTIVITY_STOPPED, 10_500, "a.One"), // late stop of the first screen must not end the visit
                e("a", EvtType.ACTIVITY_PAUSED, 30_000, "a.Two"),
            ),
            windowStart = 0,
            windowEnd = 40_000,
        )
        assertEquals(10_000L + 19_900L, s.foregroundMs["a"])
        assertEquals(1, s.opens["a"])
        assertTrue(s.inForegroundNow.isEmpty())
    }

    @Test fun appOpenBeforeWindowAndScreenOff() {
        val s = UsageMath.summarize(
            listOf(
                e("a", EvtType.ACTIVITY_PAUSED, 5_000), // was open since before the window
                e("b", EvtType.ACTIVITY_RESUMED, 6_000),
                e("android", EvtType.SCREEN_NON_INTERACTIVE, 16_000, null),
                e("android", EvtType.KEYGUARD_HIDDEN, 20_000, null),
            ),
            windowStart = 1_000,
            windowEnd = 30_000,
        )
        assertEquals(4_000L, s.foregroundMs["a"])
        assertEquals(10_000L, s.foregroundMs["b"])
        assertEquals(1, s.unlocks)
        assertTrue(s.inForegroundNow.isEmpty())
    }

    @Test fun foregroundServices() {
        val s = UsageMath.summarize(
            listOf(
                e("music", EvtType.FOREGROUND_SERVICE_START, 1, "music.Player"),
                e("nav", EvtType.FOREGROUND_SERVICE_START, 2, "nav.Gps"),
                e("nav", EvtType.FOREGROUND_SERVICE_STOP, 3, "nav.Gps"),
            ),
            windowStart = 0,
            windowEnd = 10,
        )
        assertEquals(setOf("music"), s.runningServices.keys)
    }
}
