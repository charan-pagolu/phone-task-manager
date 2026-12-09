package dev.phonetaskmanager.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportTest {
    private fun p(min: Long, bat: Int, chg: Boolean, rx: Long, mob: Long, temp: Float? = 30f, mem: Float = 0.5f) =
        HistPoint(t = min * 60_000L, battery = bat, charging = chg, tempC = temp, memUsed = mem, rx = rx, tx = 0, mobileRx = mob, mobileTx = 0)

    private val pts = listOf(
        p(0, 80, false, rx = 0, mob = 0),
        p(15, 78, false, rx = 3_000_000, mob = 1_000_000, temp = 31.5f),
        p(30, 79, true, rx = 5_000_000, mob = 1_000_000, temp = null, mem = 0f),
    )

    @Test fun csvHasHeaderAndOneRowPerReading() {
        val lines = Report.csv(pts) { "t$it" }.trimEnd().split("\r\n")
        assertEquals(Report.CSV_HEADER, lines[0])
        assertEquals(4, lines.size)
        assertEquals("t0,80,no,30.0,50,,", lines[1])
        assertEquals("t900000,78,no,31.5,50,2.00,1.00", lines[2])
        // Missing temperature and memory stay empty instead of showing a wrong 0.
        assertEquals("t1800000,79,yes,,,2.00,0.00", lines[3])
    }

    @Test fun csvDataSurvivesARebootReset() {
        val reset = listOf(p(0, 50, false, rx = 9_000_000, mob = 0), p(15, 49, false, rx = 1_000_000, mob = 0))
        val row = Report.csv(reset) { "x" }.trimEnd().split("\r\n")[2]
        assertTrue(row.endsWith(",1.00,0.00"))
    }

    @Test fun cellsWithCommasAreQuoted() {
        assertEquals("\"Dec 9, 2026\"", Report.cell("Dec 9, 2026"))
        assertEquals("\"say \"\"hi\"\"\"", Report.cell("say \"hi\""))
        assertEquals("plain", Report.cell("plain"))
    }

    @Test fun summaryTotalsBatteryAndData() {
        val s = Report.summary(pts, "Phone history, today", "2026-12-09")
        assertTrue(s.startsWith("Phone history, today: 2026-12-09"))
        assertTrue(s.contains("Battery: used 2%, charged 1%"))
        assertTrue(s.contains("Readings: 3"))
    }

    @Test fun summaryWithTooFewReadingsSaysSo() {
        assertTrue(Report.summary(pts.take(1), "T", "P").contains("Not enough readings"))
    }

    @Test fun fileNameIsSafe() {
        assertEquals("phone-history-2026-12-09-7-days.csv", Report.fileName("2026-12-09", "7 days"))
    }
}
