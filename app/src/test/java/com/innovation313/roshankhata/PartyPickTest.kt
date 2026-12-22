package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.PartyPick
import com.innovation313.roshankhata.data.PartyWithBalance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A bill goes to the supplier picked, never to the first of two with one name (22 Dec 2026, P2-02). */
class PartyPickTest {
    private fun party(id: Long, name: String) =
        PartyWithBalance(id = id, name = name, phone = null, isCustomer = false, photoPath = null, balance = 0.0)

    @Test fun `the bill form asks the one shared rule with the picked row`() {
        val save = PhoneSources.body(PhoneSources.kt("BillsActivity.kt"), "saveBill")
        assertTrue(save.contains("PartyPick.resolve(parties, supplierName, draft.supplierId)"))
        assertTrue(save.contains("is PartyPick.Found.Many") && save.contains("R.string.pick_which_party"))
        assertFalse(save.contains("parties.firstOrNull { it.name.equals("))
    }

    @Test fun `two of one name need a pick, one does not`() {
        val two = listOf(party(1, "Kamran Ali"), party(2, "Kamran Ali"), party(3, "Hina"))
        assertEquals(PartyPick.Found.Many("Kamran Ali"), PartyPick.resolve(two, "kamran ali", null))
        assertEquals(2L, (PartyPick.resolve(two, "Kamran Ali", 2L) as PartyPick.Found.One).party.id)
        assertEquals(3L, (PartyPick.resolve(two, " Hina ", null) as PartyPick.Found.One).party.id)
        assertEquals("a pick whose name was typed over does not count", 3L, (PartyPick.resolve(two, "Hina", 2L) as PartyPick.Found.One).party.id)
        assertEquals(PartyPick.Found.None, PartyPick.resolve(two, "Bilal", null))
    }
}
