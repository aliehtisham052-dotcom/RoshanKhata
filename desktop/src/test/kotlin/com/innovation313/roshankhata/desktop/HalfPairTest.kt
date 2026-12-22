package com.innovation313.roshankhata.desktop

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
        assertTrue(loyaltyHalf("1", ""))
        assertTrue(loyaltyHalf("", "2"))
        assertTrue(loyaltyHalf("1x", "2"))
        assertFalse(loyaltyHalf("", ""))
        assertFalse(loyaltyHalf("1", "2"))
        assertTrue(prefixOk("21") && prefixOk("29") && prefixOk("") && prefixOk("۲۵"))
        assertFalse(prefixOk("31") || prefixOk("2") || prefixOk("2a"))
    }
}
