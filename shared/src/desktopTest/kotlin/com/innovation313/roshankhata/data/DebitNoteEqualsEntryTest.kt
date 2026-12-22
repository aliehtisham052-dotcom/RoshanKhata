package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A debit note comes to what the khata moved (A-09, 22 Dec 2026): goods of 1,000 sent back at an agreed 900 printed 1,000. */
class DebitNoteEqualsEntryTest {

    private fun note(amount: Double, total: Double, discount: Double, charge: Double, label: String? = null) {
        val entry = LedgerEntry(id = 41, partyId = 1, amount = amount, isGiven = true, entryNumber = "RK-000041")
        val (invoice, rows) = NoteDocument.debitNote(entry, listOf(goods("Demo Bag", 10.0, 100.0)), Party(id = 1, name = "Nayab Seeds", isCustomer = false), "Rounding")
        val t = invoice.totals(rows)
        assertEquals(1_000.0, t.subtotal, 0.0)
        assertEquals(listOf(total, discount, charge), listOf(t.grandTotal, t.discountAmount, t.additionalCharge))
        assertEquals(label, invoice.additionalChargeLabel)
    }

    @Test fun `agreed for less`() = note(900.0, 900.0, 100.0, 0.0)
    @Test fun `agreed for more`() = note(1_050.0, 1_050.0, 0.0, 50.0, "Rounding")
    @Test fun `the goods' own worth needs no line`() = note(1_000.0, 1_000.0, 0.0, 0.0)
}
