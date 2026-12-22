package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.Payroll
import com.innovation313.roshankhata.data.StaffPayment
import com.innovation313.roshankhata.ui.StaffDays
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-175: a payment is filed on the day it was handed over (today unless another is picked), and the form names the month it counts in. */
class StaffPayMonthTest {

    private fun at(y: Int, m: Int, d: Int, h: Int = 10): Long = Calendar.getInstance().apply {
        clear(); set(y, m - 1, d, h, 0, 0)
    }.timeInMillis

    @Test fun `nothing picked is now, and a picked day is kept`() {
        val now = at(2026, 12, 1)
        assertEquals(now, StaffDays.paidAt(null, now))
        assertEquals(at(2026, 11, 30), StaffDays.paidAt(at(2026, 11, 30), now))
    }

    @Test fun `a day ahead is never written`() {
        val now = at(2026, 12, 1)
        assertEquals(now, StaffDays.paidAt(at(2026, 12, 1, 18), now))
    }

    @Test fun `picked in November, Kamran's 30,000 leaves November nothing to pay`() {
        val now = at(2026, 12, 1)
        val (from, to, days) = Payroll.monthRange(at(2026, 11, 15))
        val pay = StaffPayment(staffId = 1, amount = 30_000.0, kind = Payroll.SALARY, timestamp = StaffDays.paidAt(at(2026, 11, 30), now))
        assertTrue(pay.timestamp in from until to)
        assertEquals(0.0, Payroll.month(30_000.0, days, emptyList(), listOf(pay)).due, 0.001)
    }

    @Test fun `the form shows the day and the month and writes that day`() {
        val form = BatchSource.body(BatchSource.code("StaffActivity.kt"), "handOver")
        assertTrue(form.contains("R.string.pay_date") && form.contains("R.string.pay_counts_in"))
        assertTrue(form.contains("timestamp = StaffDays.paidAt(payPicked"))
    }

}
