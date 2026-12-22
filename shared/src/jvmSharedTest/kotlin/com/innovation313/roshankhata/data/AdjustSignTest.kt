package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The reason decides which way stock goes (P3-01, 22 Dec 2026). Stock 20 in every case. */
class AdjustSignTest {

    private fun after(reason: String, typed: Double) = 20.0 + StockAdjust.signed(reason, typed)

    @Test
    fun `a loss goes out however it is typed, other goes as typed`() {
        for (loss in listOf(AdjustReason.DAMAGE, AdjustReason.EXPIRED, AdjustReason.THEFT)) {
            assertEquals(15.0, after(loss, 5.0), 0.0)
            assertEquals(15.0, after(loss, -5.0), 0.0)
        }
        assertEquals(25.0, after(AdjustReason.OTHER, 5.0), 0.0)
        assertEquals(15.0, after(AdjustReason.OTHER, -5.0), 0.0)
        assertEquals("nothing is nothing, never a minus nought", "0.0", StockAdjust.signed(AdjustReason.DAMAGE, 0.0).toString())
    }
}
