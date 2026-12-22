package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two chips count the last 7 and 30 days, and say so (22 Dec 2026, RK-119): they said last week and last month. */
class ReportRangeLabelTest {
    private fun chip(id: String): String =
        PhoneSource.layout("activity_report").substringAfter("@+id/$id\"").substringBefore("/>")

    @Test fun `each chip names the days it counts`() {
        assertTrue(chip("chipWeek").contains("@string/range_7_days\""))
        assertTrue(chip("chipMonth").contains("@string/range_30_days\""))
        assertFalse(PhoneSource.layout("activity_report").contains("@string/range_week\""))
        val window = PhoneSource.body(PhoneSource.kotlin("ReportActivity.kt"), "window")
        assertTrue("today and 6 days back", window.contains("Period.WEEK -> startOfDay(now - 6 * DAY_MS)"))
        assertTrue("today and 29 days back", window.contains("Period.MONTH -> startOfDay(now - 29 * DAY_MS)"))
    }
}
