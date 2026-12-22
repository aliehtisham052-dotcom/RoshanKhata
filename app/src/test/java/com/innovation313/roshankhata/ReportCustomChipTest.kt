package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Custom asks its two days on every tap (22 Dec 2026, RK-127): wired to "the choice changed", a second tap did nothing, a
 * cancelled picker left Custom looking chosen over the old period, and a turned phone opened the picker by itself.
 */
class ReportCustomChipTest {
    private val report = PhoneSource.kotlin("ReportActivity.kt")

    @Test fun `the picker opens from the tap, never from the choice`() {
        assertTrue(report.contains("findViewById<View>(R.id.chipCustom).setOnClickListener { pickCustomRange() }"))
        val follows = report.substringAfter("setOnCheckedStateChangeListener").substringBefore("setOnClickListener")
        assertFalse(follows.contains("pickCustomRange"))
    }

    @Test fun `a picker left without a range puts the chip in force back`() {
        val pick = PhoneSource.body(report, "pickCustomRange")
        assertTrue("both pickers", Regex("setOnDismissListener \\{ showChip\\(\\) \\}").findAll(pick).count() == 2)
    }

    @Test fun `the period is kept by the screen, and the chips do not restore themselves`() {
        assertTrue(report.contains("outState.putString(STATE_PERIOD, period.name)"))
        assertTrue(report.contains("findViewById<View>(it.chip).isSaveEnabled = false"))
    }
}
