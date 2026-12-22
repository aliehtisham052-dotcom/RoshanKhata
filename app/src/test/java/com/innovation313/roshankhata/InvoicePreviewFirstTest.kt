package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.InvoiceFormRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** RK-170, P4-18 (22 Dec 2026): all ten designs were drawn before the first was shown. */
class InvoicePreviewFirstTest {

    @Test fun `the chosen design first, then its neighbours, then the rest once each`() {
        val full = mutableSetOf<Int>()
        val small = mutableSetOf<Int>()
        val order = generateSequence {
            InvoiceFormRules.nextDesign(6, 10, full, small)?.also { small += it; if (InvoiceFormRules.keptFull(it, 6)) full += it }
        }.take(50).toList()
        assertEquals(listOf(6, 7, 5, 0, 1, 2, 3, 4, 8, 9), order)
        assertEquals("three full pictures are kept, not ten", setOf(5, 6, 7), full)
    }

    @Test fun `a page turned to while the rest are drawn comes next`() =
        assertEquals(3, InvoiceFormRules.nextDesign(3, 10, setOf(6, 7, 5), setOf(6, 7, 5, 0)))

    @Test fun `the ends of the row have one neighbour, and a finished row wants nothing`() {
        assertEquals(1, InvoiceFormRules.nextDesign(0, 10, setOf(0), setOf(0)))
        assertNull(InvoiceFormRules.nextDesign(9, 10, setOf(8, 9), (0..9).toSet()))
    }
}
