package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A customer's report says which way its figures lean (22 Dec 2026, RK-010): an advance of Rs 5,000 closed exactly as a debt
 * of Rs 5,000, and the net change told the two apart by colour alone. And its opening is the oldest row's (RK-013).
 */
class ReportClosingSideTest {
    private val report = PhoneSource.kotlin("ReportActivity.kt")
    private val render = PhoneSource.body(report, "render")

    @Test fun `the closing balance and the net change carry their side in words`() {
        assertTrue(render.contains("Format.moneyLtr(closingBalance) + \" \\u00b7 \" + sideWord(closingBalance)"))
        assertTrue(render.contains("R.id.tvNetChangeSide") && render.contains("sideWord(net)"))
        assertTrue(PhoneSource.body(report, "sideWord").contains("balanceSideWord(balance)"))
        assertTrue(PhoneSource.layout("activity_report").contains("@+id/tvNetChangeSide"))
    }

    @Test fun `a residue has no colour of its own`() {
        assertFalse(Regex("net\\s*[<>]\\s*0").containsMatchIn(render))
        assertTrue(render.contains("Money.isPositive(net)") && render.contains("Money.isNegative(net)"))
    }

    @Test fun `the opening is read from the oldest row of the list, not the first of a shared moment`() {
        assertTrue(report.contains("openingBalance = rows.lastOrNull()"))
        assertFalse(report.contains("minByOrNull"))
        // Two bills stamped the same midnight, newest first as the book gives them (time, then id): 2,000 then 1,000 on credit.
        class Row(val id: Long, val time: Long, val amount: Double, val running: Double)
        val rows = listOf(Row(3, 20, 500.0, -2_500.0), Row(2, 10, -1_000.0, -3_000.0), Row(1, 10, -2_000.0, -2_000.0))
        val oldest = rows.last()
        assertEquals("nothing before the first bill", 0.0, oldest.running - oldest.amount, 1e-9)
        val byTime = rows.minByOrNull { it.time }!!
        assertEquals("the trap: the earliest time alone picks the later bill", -2_000.0, byTime.running - byTime.amount, 1e-9)
    }
}
