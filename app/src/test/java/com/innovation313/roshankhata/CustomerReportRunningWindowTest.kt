package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.MonthWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Today and the last 7 and 30 days end at the moment they are read (22 Dec 2026, H5-10b): entries dated ahead were in them. */
class CustomerReportRunningWindowTest {
    @Test fun `a running period ends now, worked out at each reading`() {
        assertEquals(1_000L, MonthWindow.doneUpTo(null, 1_000L))
        assertEquals("a later reading takes a later entry", 2_000L, MonthWindow.doneUpTo(null, 2_000L))
        val rows = PhoneSource.body(PhoneSource.kotlin("ReportActivity.kt"), "rowsInRange")
        assertTrue(rows.contains("if (period == Period.ALL || period == Period.CUSTOM) rangeEnd else MonthWindow.doneUpTo(rangeEnd)"))
    }
}
