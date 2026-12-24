package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-152: one box of a pair filled and the other not was dropped in silence. */
class HalfPairTest {

    @Test
    fun `a target with no reward is half a level, an empty row is none`() {
        assertTrue(halfSlab("200,000", ""))
        assertTrue(halfSlab("", "2"))
        assertTrue("not readable is not empty", halfSlab("200,000", "2o"))
        assertFalse(halfSlab("", " "))
        assertFalse(halfSlab("100,000", "2"))
    }

    @Test
    fun `a pack needs its name and its size, and a price needs the pack`() {
        assertTrue(packHalf("carton", "", ""))
        assertTrue(packHalf("", "12", ""))
        assertTrue(packHalf("carton", "0", ""))
        assertTrue(packHalf("", "", "5,000"))
        assertFalse(packHalf("", "", ""))
        assertFalse(packHalf("carton", "12", "5,000"))
    }

    @Test
    fun `half a loyalty rule and a prefix no scale prints are refused`() {
        assertEquals(W.loyalty_half, loyaltyFault("1", ""))
        assertEquals(W.loyalty_half, loyaltyFault("", "2"))
        // Each with its own reason (24 Dec 2026, R6b-52): both boxes were filled, and "fill in both boxes" was the answer.
        assertEquals(W.enter_valid_amount, loyaltyFault("1x", "2"))
        assertEquals(W.enter_valid_amount, loyaltyFault("1/2", "2"))
        assertEquals(W.amount_no_minus, loyaltyFault("-1", "-2"))
        assertNull(loyaltyFault("", ""))
        assertNull(loyaltyFault("1", "2"))
        assertTrue(prefixOk("21") && prefixOk("29") && prefixOk("") && prefixOk("۲۵"))
        assertFalse(prefixOk("31") || prefixOk("2") || prefixOk("2a"))
    }
}
