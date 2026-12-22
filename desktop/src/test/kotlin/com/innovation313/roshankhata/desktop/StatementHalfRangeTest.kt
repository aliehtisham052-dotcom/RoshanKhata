package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-245 (W1-35): one day alone is not a period and not the whole ledger. */
class StatementHalfRangeTest {

    @Test
    fun `the PDF waits for both days or neither`() {
        assertTrue(rangeWhole(null, null))
        assertTrue(rangeWhole(1L, 2L))
        assertFalse(rangeWhole(1L, null))
        assertFalse(rangeWhole(null, 2L))
    }
}
