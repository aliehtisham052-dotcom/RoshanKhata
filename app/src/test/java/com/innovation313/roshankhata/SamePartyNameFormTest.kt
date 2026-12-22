package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.PartyPick
import com.innovation313.roshankhata.data.PartyWithBalance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two accounts with one name (22 Dec 2026, RK-003): the cheque and plan forms took the first match, so a cheque for the
 * second Kamran Ali was posted to the first, and opening it only to correct the bank moved it.
 */
class SamePartyNameFormTest {
    private fun party(id: Long, name: String, phone: String?) =
        PartyWithBalance(id = id, name = name, phone = phone, isCustomer = true, photoPath = null, balance = 100.0)

    private val first = party(1, "Kamran Ali", "0300 1234567")
    private val second = party(2, "Kamran Ali", "0300 7654321")
    private val hina = party(3, "Hina Seeds", null)
    private val all = listOf(first, second, hina)

    @Test fun `the picked account is the one saved, not the first of its name`() {
        assertEquals(PartyPick.Found.One(second), PartyPick.resolve(all, "Kamran Ali", 2))
        assertEquals(PartyPick.Found.One(first), PartyPick.resolve(all, " kamran ali ", 1))
    }

    @Test fun `a shared name with none picked is refused`() {
        assertEquals(PartyPick.Found.Many("Kamran Ali"), PartyPick.resolve(all, "Kamran Ali", null))
        // Another account's pick does not decide it.
        assertEquals(PartyPick.Found.Many("Kamran Ali"), PartyPick.resolve(all, "Kamran Ali", 3))
    }

    @Test fun `a name of one account is that account, whatever was picked before`() {
        assertEquals(PartyPick.Found.One(hina), PartyPick.resolve(all, "Hina Seeds", null))
        assertEquals(PartyPick.Found.One(hina), PartyPick.resolve(all, "Hina Seeds", 2))
    }

    @Test fun `nothing typed and an unknown name are no account`() {
        assertEquals(PartyPick.Found.None, PartyPick.resolve(all, "  ", 1))
        assertEquals(PartyPick.Found.None, PartyPick.resolve(all, "Kamran", 1))
    }

    @Test fun `both forms save the box's account and an edit starts on the cheque's own`() {
        for (name in listOf("ChequesActivity.kt", "PlansActivity.kt")) {
            val s = PhoneSource.kotlin(name)
            assertFalse(name, Regex("firstOrNull\\s*\\{\\s*it\\.name\\.equals").containsMatchIn(s))
            assertTrue(name, s.contains("partyBox.found()"))
            assertTrue("$name keeps the pick over a rotation", s.contains("partyBox.keep(keptParty)"))
        }
        assertTrue(PhoneSource.kotlin("ChequesActivity.kt").contains("partyBox.keep(existing.partyId)"))
    }
}
