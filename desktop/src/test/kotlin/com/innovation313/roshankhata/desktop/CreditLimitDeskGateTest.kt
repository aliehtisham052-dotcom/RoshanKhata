package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.Access
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-080: credit past the limit needs a manager on the computer too. */
class CreditLimitDeskGateTest {

    @Test
    fun `only the limit asks for the PIN, never the same-day question alone`() {
        assertEquals(Access.Permission.CREDIT_OVER, entryGate(overLimit = true))
        assertNull(entryGate(overLimit = false))
    }

    @Test
    fun `Add anyway asks the gate, and the balance rule is the shared one`() {
        val main = DeskSource.of("Main.kt")
        assertTrue("entryGate(q.overLimit)?.let { p -> Gates.need(p) { saveNew(q.draft) } }" in main)
        assertTrue("EntryEffect.onBalance(e.amount, e.isGiven, d.paidNow, e.rateType)" in main)
    }
}
