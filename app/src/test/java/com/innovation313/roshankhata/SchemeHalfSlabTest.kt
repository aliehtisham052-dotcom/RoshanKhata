package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.SchemeSlabs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A scheme level with one of its two boxes empty is said, not dropped (22 Dec 2026, P3-13). */
class SchemeHalfSlabTest {
    @Test fun `a missing reward and a missing target are named`() {
        val r = SchemeSlabs.read(listOf("100000", "200000", ""), listOf("2", "", ""), percent = true).fault!!
        assertEquals(1, r.level); assertEquals(SchemeSlabs.Why.REWARD_MISSING, r.why)
        val t = SchemeSlabs.read(listOf("100000", "", ""), listOf("2", "", "3"), percent = true).fault!!
        assertEquals(2, t.level); assertEquals(SchemeSlabs.Why.TARGET_MISSING, t.why)
    }

    @Test fun `empty levels are no levels and the rest are sorted`() {
        val r = SchemeSlabs.read(listOf("200000", "", "100000"), listOf("3", "", "2"), percent = true)
        assertNull(r.fault)
        assertEquals(listOf(100000.0 to 2.0, 200000.0 to 3.0), r.slabs)
    }

    @Test fun `above a hundred percent is refused, above a hundred rupees is not`() {
        assertEquals(SchemeSlabs.Why.PERCENT_OVER_100, SchemeSlabs.read(listOf("5000"), listOf("150"), percent = true).fault!!.why)
        assertNull(SchemeSlabs.read(listOf("5000"), listOf("150"), percent = false).fault)
    }
}
