package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.InvoiceFormRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** RK-163 (22 Dec 2026): 500 of freight typed with no name was dropped from the bill. */
class InvoiceChargeNoLabelTest {
    private fun label(typed: String, amount: Double?) = InvoiceFormRules.chargeLabel(typed, amount, "Extra charge")

    @Test fun `an amount with no name is an extra charge`() {
        assertEquals("Extra charge", label("  ", 500.0))
        assertEquals("a round-off down too", "Extra charge", label("", -4.0))
    }

    @Test fun `a typed name is kept, and nothing typed is no charge`() {
        assertEquals("Freight", label(" Freight ", 500.0))
        assertNull(label("", null))
        assertNull(label("", 0.0))
    }
}
