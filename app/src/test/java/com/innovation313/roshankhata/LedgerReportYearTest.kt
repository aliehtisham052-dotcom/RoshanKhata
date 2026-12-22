package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.LedgerReport
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

/** The khata report's lines carry their year when it holds more than one (22 Dec 2026, RK-267). */
class LedgerReportYearTest {
    private fun day(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply { clear(); set(year, month - 1, day, 14, 10) }.timeInMillis

    @Test fun `one year keeps the short date, two years say which`() {
        assertEquals("dd MMM, HH:mm", LedgerReport.entryPattern(listOf(day(2026, 3, 5), day(2026, 12, 22))))
        assertEquals("dd MMM yy, HH:mm", LedgerReport.entryPattern(listOf(day(2026, 3, 5), day(2025, 12, 31))))
        assertEquals("dd MMM, HH:mm", LedgerReport.entryPattern(emptyList()))
    }
}
