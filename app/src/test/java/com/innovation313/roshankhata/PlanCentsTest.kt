package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.DayMath
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.PlanProgress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A plan's sums are compared to half the shop's coin, and its day by the day (22 Dec 2026, RK-135, RK-145). */
class PlanCentsTest {
    private val plans = PhoneSource.kotlin("PlansActivity.kt")

    @Test fun `the last instalment in paisas finishes the plan`() {
        val total = 3_750.30
        val paid = 1_250.10
        val last = 2_500.20
        assertTrue("the trap: the raw sum falls short", paid + last < total)
        assertFalse("nothing is left", Money.isPositive(total - paid - last))
        assertFalse("nor is it overpaid", Money.isPositive(last - (total - paid)))
        assertTrue("one rupee over still asks", Money.isPositive(last + 1 - (total - paid)))
    }

    @Test fun `the form compares by that rule`() {
        assertTrue(plans.contains("Money.isPositive(amount - plan.remaining)"))
        assertTrue(plans.contains("Money.isPositive(plan.totalAmount - plan.paidSoFar - amount)"))
        assertFalse(Regex("amount\\s*[<>]\\s*plan\\.").containsMatchIn(plans))
    }

    @Test fun `a plan is overdue from the day after its day`() {
        val today = DayMath.startOfDay(1_766_400_000_000L)
        fun plan(due: Long) = PlanProgress(1, 1, "Kamran Ali", 1_000.0, null, 0.0, due, null, false)
        assertFalse("its own day", plan(today).isDueBefore(today))
        assertTrue("the day before", plan(today - 1).isDueBefore(today))
        val row = PhoneSource.kotlin("ui/PlanAdapter.kt")
        assertTrue(row.contains("DayMath.startOfDay(System.currentTimeMillis())") && row.contains("p.isDueBefore(today)"))
        assertTrue("its own day is said", row.contains("R.string.due_today"))
    }
}
