package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.nio.file.Files

/** Forms open while their account or scheme went or changed on the other device (R6b-18, 20, 22, 27, 36, 51; BC-3429, BC-3430, BC-3434). Invented names. */
class GoneMeanwhileTest {
    private fun withBook(block: suspend (KhataDao) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("rk-gone").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try { block(db.khataDao()) } finally { db.close(); dir.deleteRecursively() }
    }

    private suspend fun refused(write: suspend () -> Unit) {
        try { write() } catch (e: EditRefused) { assertEquals(EditRefused.Why.GONE, e.why); return }
        fail("written")
    }

    private fun line(qty: Double = 10.0, rate: Double? = 4_500.0) = BillItem(billId = 0, productName = "Demo Khaad", quantity = qty, unit = "bag", rate = rate)

    @Test fun aBillAndAnOrderAreNotWrittenOnAnAccountInTheBin() = withBook { dao ->
        val s = dao.insertParty(Party(name = "Demo Traders", phone = null, isCustomer = false))
        val order = dao.saveOrderAudited(PurchaseOrder(partyId = s, note = null, createdBy = null), listOf(PurchaseOrderItem(orderId = 0, itemName = "Demo Khaad", quantity = 1.0)))
        dao.updateParty(dao.getParty(s)!!.copy(isDeleted = true, deletedAt = 5L))
        val debt = LedgerEntry(partyId = s, amount = 60_000.0, isGiven = false, entryNumber = "")
        refused { dao.insertSupplierBill(debt, SupplierBill(partyId = s, billNumber = null, totalAmount = 60_000.0), listOf(line())) }
        refused { dao.saveOrderAudited(PurchaseOrder(partyId = s, note = null, createdBy = null), emptyList()) }
        refused { dao.receiveOrder(order, SupplierBill(partyId = s, billNumber = null, totalAmount = 60_000.0), listOf(line()), debt) }
        assertTrue(dao.observeBills().first().isEmpty())
        assertEquals("nothing owed", 0.0, dao.liveBalance(s), 0.0)
        assertEquals("the order still waits", OrderStatus.DRAFT, dao.getOrder(order)!!.status)
    }

    @Test fun goodsReceivedOnAManagersPinNameBoth() = withBook { dao ->
        val s = dao.insertParty(Party(name = "Demo Traders", phone = null, isCustomer = false))
        val order = dao.saveOrderAudited(PurchaseOrder(partyId = s, note = null, createdBy = null), listOf(PurchaseOrderItem(orderId = 0, itemName = "Demo Khaad", quantity = 1.0)))
        dao.receiveOrder(order, SupplierBill(partyId = s, billNumber = null, totalAmount = 100.0), listOf(line(1.0, 100.0)), null, allowedBy = "Demo Manager")
        assertTrue("Demo Manager" in dao.auditInOrder().last { it.action == AuditAction.ORDER_RECEIVED }.detail.orEmpty())
    }

    @Test fun aSchemesClaimAndItsBinOutliveAnOldForm() = withBook { dao ->
        val id = dao.saveScheme(Scheme(name = "Demo Scheme", startDate = 1, endDate = 9, measure = SchemeMath.BY_VALUE, rewardKind = SchemeMath.PERCENT, target1 = 100.0, reward1 = 5.0))
        val opened = dao.schemeById(id)!!
        dao.setSchemeClaimAudited(id, opened.name, 25_000.0, at = 7)
        dao.saveScheme(opened.copy(note = "naya note", uid = "x"))
        val now = dao.schemeById(id)!!
        assertEquals(25_000.0, now.claimedAmount!!, 0.0)
        assertEquals(7L, now.claimedAt)
        assertEquals("naya note", now.note)
        assertEquals(opened.uid, now.uid)
        dao.deleteScheme(id)
        refused { dao.saveScheme(opened) }
        assertTrue(dao.schemeById(id)!!.isDeleted)
    }

    @Test fun aBillsLinesAreComparedWithItsTotal() {
        assertEquals(45_000.0, BillCheck.itemsTotalIfOther(listOf(line()), 4_500.0)!!, 0.0)
        assertNull(BillCheck.itemsTotalIfOther(listOf(line()), 45_000.0))
        assertNull("a line with no rate says nothing", BillCheck.itemsTotalIfOther(listOf(line(), line(rate = null)), 1.0))
        assertNull(BillCheck.itemsTotalIfOther(emptyList(), 1.0))
    }

    @Test fun oneFormsSettingsGoTogether() = withBook { dao ->
        dao.setSetting("a", "1")
        dao.setSettings(mapOf("a" to null, "b" to "2"))
        assertNull(dao.settingValue("a"))
        assertEquals("2", dao.settingValue("b"))
    }

    @Test fun spoiledReminderStepsComeFromTheVersionBefore() {
        val dir = Files.createTempDirectory("rk-steps").toFile()
        try {
            val s = FileShopSettings(dir.resolve("shop.properties"))
            fun steps(v: String) = ShopHabits(mapOf(ShopHabits.LADDER to mapOf("7" to v)))
            s.setHabits(steps("s:1,1794000000000,1795000000000,500.0"))
            s.setHabits(steps("s:2,1796000000000,1797000000000,500.0"))
            dir.resolve("reminders_b1.properties").writeBytes(ByteArray(40))
            assertEquals("s:1,1794000000000,1795000000000,500.0", s.habits().files[ShopHabits.LADDER]?.get("7"))
        } finally { dir.deleteRecursively() }
    }
}
