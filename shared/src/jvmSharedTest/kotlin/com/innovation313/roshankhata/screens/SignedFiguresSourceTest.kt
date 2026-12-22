package com.innovation313.roshankhata.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-210 and RK-009: a figure that can fall below nought keeps its minus, and a balance says whose it is. */
class SignedFiguresSourceTest {
    private val counter = SharedScreenSource.all.getValue("CounterSaleScreen.kt")
    private val shift = SharedScreenSource.all.getValue("ShiftScreen.kt")

    @Test
    fun roundOffAndTheDrawerAreSigned() {
        assertTrue(counter.contains("Format.signedIfNegative(draft.totals.roundOff)"))
        assertTrue(shift.contains("Format.signedIfNegative(expected)") && shift.contains("Format.signedIfNegative(s.expected ?: 0.0)"))
        SharedScreenSource.all.forEach { (name, text) ->
            assertFalse(name, Regex("""Format\.money\([^)]*(roundOff|expected)""").containsMatchIn(text))
        }
    }

    @Test
    fun aBalanceHasItsSide() {
        assertTrue(counter.contains("Format.customerBalanceBare(p.balance) + \" · \" + word(balanceSideWord(p.balance))"))
        SharedScreenSource.all.forEach { (name, text) -> assertFalse(name, text.contains("Format.customerBalance(")) }
    }
}
