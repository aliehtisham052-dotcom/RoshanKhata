package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Test

/** A box the page refuses is not counted: the wealth and the Zakat are a dash until it is put right (22 Dec 2026, the audit). */
class ZakatMinusTest {

    @Test
    fun `a minus and a sum that cannot be read are told apart from nought`() {
        assertEquals(ZakatBox.MINUS, zakatBox("-50000"))
        assertEquals(ZakatBox.UNREADABLE, zakatBox("5000++200"))
        assertEquals(ZakatBox.OK, zakatBox(""))
        assertEquals(ZakatBox.OK, zakatBox("  "))
        assertEquals(ZakatBox.OK, zakatBox("0"))
        assertEquals(ZakatBox.OK, zakatBox("900000+1200*3"))
    }

    @Test
    fun `a difference typed backwards is a difference, as every amount box says it`() {
        assertEquals(ZakatBox.OK, zakatBox("7926-35554"))
    }
}
