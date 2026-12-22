package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** An edit form writes what it changed and nothing else (D-11, BC-227's sibling, 22 Dec 2026): the limit set on the computer while
 * the phone's form was open was put back by the form's old copy. */
class EditFormKeepsSyncedFieldsTest {

    @Test
    fun `a limit that arrived meanwhile stays, and the new number is written`() = moneyBook { dao, _ ->
        val id = dao.party("Kamran Test")
        val opened = dao.getParty(id)!!
        dao.updateParty(opened.copy(creditLimit = 50_000.0, village = "Test Village"))
        assertTrue(dao.editParty(opened, opened.copy(phone = "0300 1234567"), user = "Sana"))
        val now = dao.getParty(id)!!
        assertEquals(listOf("0300 1234567", "Test Village", 50_000.0), listOf(now.phone, now.village, now.creditLimit))
        assertEquals(listOf(AuditAction.PARTY_EDITED to "Sana"), dao.auditInOrder().map { it.action to it.user })
        dao.editParty(now, now.copy(creditLimit = 9_000.0))
        assertEquals("9,000.00", dao.auditInOrder().last { it.action == AuditAction.CREDIT_LIMIT }.detail)
        assertEquals(2, dao.auditInOrder().size)
        dao.editParty(now, now)
        assertEquals("nothing changed, nothing written", 2, dao.auditInOrder().size)
        dao.softDeleteParty(id)
        assertFalse("gone to the bin meanwhile", dao.editParty(now, now.copy(name = "Other")))
    }

    // Figures of H6: goods "I got" of 20,000 and 10,000 stored as Cash by the old default; 4,000 really paid by another man.
    @Test
    fun `a supplier made a customer in the form leaves closed days' cash alone`() = moneyBook { dao, _ ->
        val s = dao.party("Nayab Seeds", customer = false)
        val c = dao.party("Farzana Test")
        for (a in listOf(20_000.0, 10_000.0)) dao.insertEntryNumbered(LedgerEntry(partyId = s, amount = a, isGiven = false, entryNumber = "", timestamp = MONEY_DAY, paymentMethod = PaymentMethod.CASH))
        dao.got(c, 4_000.0, method = PaymentMethod.CASH)
        suspend fun cashIn() = dao.khataCashBetween(false, MONEY_DAY - 1, MONEY_DAY + 1)
        assertEquals(4_000.0, cashIn(), 0.0)
        val row = dao.getParty(s)!!
        dao.editParty(row, row.copy(isCustomer = true, name = "Nayab Seeds Test"))
        assertTrue(dao.getParty(s)!!.let { it.isCustomer && it.name == "Nayab Seeds Test" })
        assertEquals("the day's cash is as it was", 4_000.0, cashIn(), 0.0)
        assertEquals(1, dao.auditInOrder().count { it.action == AuditAction.PARTY_TYPE_CHANGED })
    }

    @Test
    fun `a price that arrived meanwhile stays on the product`() = moneyBook { dao, _ ->
        val id = dao.product("Demo Oil", 80.0)
        val opened = dao.productById(id)!!
        dao.updateProduct(opened.copy(salePrice = 120.0))
        assertTrue(dao.editProduct(opened, opened.copy(name = "Demo Oil 1L", lowStockLevel = 5.0)))
        val now = dao.productById(id)!!
        assertEquals(listOf("Demo Oil 1L", 5.0, 120.0, ProductName.key("Demo Oil 1L")), listOf(now.name, now.lowStockLevel, now.salePrice, now.nameKey))
    }

    @Test
    fun `a PIN that arrived meanwhile stays on the staff member`() = moneyBook { dao, _ ->
        val id = dao.saveStaffIfNameFree(Staff(name = "Test Worker", monthlySalary = 20_000.0))!!
        assertEquals("the name is taken", null, dao.saveStaffIfNameFree(Staff(name = " test worker ", monthlySalary = 1.0)))
        val opened = dao.staffById(id)!!
        dao.updateStaff(opened.copy(role = "CASHIER", pinHash = "made-up-hash", pinSalt = "made-up-salt"))
        assertTrue(dao.editStaff(opened, opened.copy(monthlySalary = 25_000.0)))
        val now = dao.staffById(id)!!
        assertEquals(listOf(25_000.0, "CASHIER", "made-up-hash"), listOf(now.monthlySalary, now.role, now.pinHash))
        dao.editStaff(now, now.copy(isActive = false))
        assertEquals(listOf(AuditAction.STAFF_ADDED, AuditAction.STAFF_EDITED, AuditAction.STAFF_REMOVED), dao.auditInOrder().map { it.action })
    }
}
