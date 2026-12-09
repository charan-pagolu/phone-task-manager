package dev.phonetaskmanager.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertLogicTest {
    private val on = AlertSettings(chargeOn = true, chargeLevel = 80, lowOn = true, lowLevel = 20, heatOn = true, heatC = 42)

    private fun run(readings: List<Triple<Int, Boolean, Double?>>, s: AlertSettings = on): List<List<AlertKind>> {
        var m = AlertMemory()
        var t = 0L
        return readings.map { (lvl, chg, temp) ->
            t += 60 * 60 * 1000L
            val (fire, next) = AlertLogic.evaluate(s, m, lvl, chg, temp, t)
            m = next
            fire
        }
    }

    @Test fun chargeAlertFiresOnceWhenCrossingTarget() {
        val r = run(listOf(Triple(70, true, 30.0), Triple(79, true, 30.0), Triple(81, true, 30.0), Triple(90, true, 30.0)))
        assertEquals(listOf(emptyList(), emptyList(), listOf(AlertKind.Charged), emptyList<AlertKind>()), r)
    }

    @Test fun pluggingInAbovetargetStaysQuiet() {
        val r = run(listOf(Triple(85, true, 30.0), Triple(95, true, 30.0)))
        assertTrue(r.all { it.isEmpty() })
    }

    @Test fun chargeAlertRearmsAfterUnplugging() {
        val r = run(listOf(Triple(78, true, 30.0), Triple(80, true, 30.0), Triple(70, false, 30.0), Triple(75, true, 30.0), Triple(80, true, 30.0)))
        assertEquals(2, r.count { AlertKind.Charged in it })
    }

    @Test fun lowAlertFiresOnceOnTheWayDown() {
        val r = run(listOf(Triple(30, false, 30.0), Triple(20, false, 30.0), Triple(15, false, 30.0), Triple(10, false, 30.0)))
        assertEquals(listOf(emptyList(), listOf(AlertKind.Low), emptyList(), emptyList<AlertKind>()), r)
    }

    @Test fun heatAlertWaitsToCoolDown() {
        val r = run(listOf(Triple(50, false, 43.0), Triple(50, false, 44.0), Triple(50, false, 38.0), Triple(50, false, 42.5)))
        assertEquals(listOf(listOf(AlertKind.Hot), emptyList(), emptyList(), listOf(AlertKind.Hot)), r)
    }

    @Test fun switchedOffAlertsStayQuiet() {
        val r = run(listOf(Triple(70, true, 45.0), Triple(85, true, 45.0)), AlertSettings())
        assertTrue(r.all { it.isEmpty() })
    }

    @Test fun checksSoonerNearTheTarget() {
        assertEquals(60_000L, AlertLogic.nextCheckDelayMs(on, 79, true, 30.0))
        assertEquals(10 * 60_000L, AlertLogic.nextCheckDelayMs(on, 40, true, 30.0))
        assertNull(AlertLogic.nextCheckDelayMs(on, 60, false, 30.0))
        assertEquals(3 * 60_000L, AlertLogic.nextCheckDelayMs(on, 60, false, 39.0))
    }
}

class TrendsTest {
    private fun pt(t: Long, bat: Int, chg: Boolean = false, rx: Long = 0, tx: Long = 0, mrx: Long = 0, mtx: Long = 0) =
        HistPoint(t, bat, chg, 30.5f, 0.5f, rx, tx, mrx, mtx)

    @Test fun encodeRoundTrip() {
        val p = HistPoint(1_700_000_000_000, 64, true, 31.4f, 0.612f, 123, 456, 7, 8)
        val back = HistPoint.decode(p.encode())!!
        assertEquals(p.t, back.t)
        assertEquals(64, back.battery)
        assertTrue(back.charging)
        assertEquals(31.4f, back.tempC!!, 0.05f)
        assertEquals(0.612f, back.memUsed, 0.001f)
        assertEquals(456L, back.tx)
        assertNull(HistPoint.decode("garbage"))
    }

    @Test fun counterResetCountsFromZero() {
        assertEquals(50, Trends.counterDelta(100, 150))
        assertEquals(30, Trends.counterDelta(500, 30))
        assertEquals(0, Trends.counterDelta(-1, 30))
    }

    @Test fun dataBucketsSplitMobile() {
        val h = 3_600_000L
        val pts = listOf(
            pt(0, 50, rx = 0, tx = 0),
            pt(h / 2, 50, rx = 1000, tx = 200, mrx = 300),
            pt(h + 10, 50, rx = 3000, tx = 200, mrx = 300),
        )
        val b = Trends.dataBuckets(pts, 0, h, 2)
        assertEquals(900L, b[0].wifiBytes)
        assertEquals(300L, b[0].mobileBytes)
        assertEquals(2000L, b[1].wifiBytes)
        assertEquals(0L, b[1].mobileBytes)
    }

    @Test fun batteryDaySumsUseAndCharge() {
        val m = 15 * 60_000L
        val pts = listOf(pt(0, 80), pt(m, 78), pt(2 * m, 76), pt(3 * m, 74), pt(4 * m, 72), pt(5 * m, 80, chg = true))
        val d = Trends.batteryDay(pts)
        assertEquals(8, d.usedPct)
        assertEquals(8, d.chargedPct)
        assertEquals(8.0, d.drainPerHour!!, 0.01)
    }

    @Test fun runsBreakAtGaps() {
        val r = Trends.runs(listOf(0L, 10L, 20L, 1000L, 1010L), { it }, gapMs = 100)
        assertEquals(listOf(listOf(0L, 10L, 20L), listOf(1000L, 1010L)), r)
    }
}
