package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.nio.file.Files

/**
 * A form open here while the other device changes the same entry or bill (R6a-12, R6a-13, R6a-45, R6a-41; BC-3302, BC-3303):
 * only what the form changed is written, two different figures are refused, and what was deleted stays deleted. Invented names.
 */
class EditOverOtherDeviceTest {
    private fun withBook(block: suspend (KhataDao) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("rk-edit-over").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try { block(db.khataDao()) } finally { db.close(); dir.deleteRecursively() }
    }

    private suspend fun refused(why: EditRefused.Why, edit: suspend () -> Unit) {
        try { edit(); fail("written") } catch (e: EditRefused) { assertEquals(why, e.why) }
    }

    private suspend fun entry(dao: KhataDao, amount: Double, items: List<EntryItem> = emptyList()): LedgerEntry {
        val p = dao.insertParty(Party(name = "Demo Gahak", phone = null, isCustomer = true))
        return dao.getEntry(dao.insertEntryWithItems(LedgerEntry(partyId = p, amount = amount, isGiven = true, entryNumber = "", rateType = if (items.isEmpty()) null else RateType.CREDIT), items))!!
    }

    private fun bags(n: Double, rate: Double = 100.0) = EntryItem(entryId = 0, itemName = "Demo Khaad", quantity = n, unit = "bag", rate = rate)

    @Test fun aNoteAddedHereKeepsTheAmountPutRightThere() = withBook { dao ->
        val opened = entry(dao, 500.0)
        dao.updateEntryWithItemsAudited(opened.copy(amount = 5_000.0), emptyList())
        val written = dao.editEntryAudited(opened, emptyList(), opened.copy(note = "do bori"), emptyList())
        assertEquals(5_000.0, written.amount, 0.0)
        assertEquals("do bori", written.note)
        assertEquals(5_000.0, dao.liveBalance(opened.partyId), 0.0)
    }

    @Test fun twoDifferentAmountsAreRefusedAndTheSameOneIsNot() = withBook { dao ->
        val opened = entry(dao, 500.0)
        dao.updateEntryWithItemsAudited(opened.copy(amount = 5_000.0), emptyList())
        val rows = dao.auditInOrder().size
        refused(EditRefused.Why.CHANGED) { dao.editEntryAudited(opened, emptyList(), opened.copy(amount = 600.0, note = "x"), emptyList()) }
        assertEquals("nothing written", null, dao.getEntry(opened.id)!!.note)
        assertEquals("no row in Who did what", rows, dao.auditInOrder().size)
        dao.editEntryAudited(opened, emptyList(), opened.copy(amount = 5_000.0), emptyList())
        assertEquals(5_000.0, dao.getEntry(opened.id)!!.amount, 0.0)
    }

    @Test fun aCorrectionOfABinnedEntryIsRefused() = withBook { dao ->
        val opened = entry(dao, 700.0)
        dao.softDeleteEntry(opened.id)
        refused(EditRefused.Why.GONE) { dao.editEntryAudited(opened, emptyList(), opened.copy(amount = 900.0), emptyList()) }
        assertTrue(dao.getEntry(opened.id)!!.isDeleted)
    }

    @Test fun goodsChangedThereStayAndGoodsChangedInBothAreRefused() = withBook { dao ->
        val opened = entry(dao, 200.0, listOf(bags(2.0)))
        val lines = dao.itemsOfEntry(opened.id)
        dao.updateEntryWithItemsAudited(opened.copy(amount = 500.0), listOf(bags(5.0)))
        // Only the day changed here: his five bags and 500 stay.
        dao.editEntryAudited(opened, lines, opened.copy(timestamp = opened.timestamp - 60_000), lines.map { it.copy(id = 0) })
        assertEquals(5.0, dao.itemsOfEntry(opened.id).single().quantity!!, 0.0)
        assertEquals(500.0, dao.getEntry(opened.id)!!.amount, 0.0)
        refused(EditRefused.Why.CHANGED) { dao.editEntryAudited(opened, lines, opened.copy(amount = 300.0), listOf(bags(3.0))) }
        assertEquals(5.0, dao.itemsOfEntry(opened.id).single().quantity!!, 0.0)
    }

    @Test fun anOrdinaryEditIsWrittenWhole() = withBook { dao ->
        val opened = entry(dao, 200.0, listOf(bags(2.0)))
        dao.editEntryAudited(opened, dao.itemsOfEntry(opened.id), opened.copy(amount = 350.0, note = "teen"), listOf(bags(3.0), bags(1.0, 50.0)))
        assertEquals(350.0, dao.getEntry(opened.id)!!.amount, 0.0)
        assertEquals(listOf(3.0, 1.0), dao.itemsOfEntry(opened.id).map { it.quantity })
        assertEquals(1, dao.auditInOrder().count { it.action == AuditAction.ENTRY_EDITED })
    }

    private suspend fun bill(dao: KhataDao, paid: Boolean = false): SupplierBill {
        val s = dao.insertParty(Party(name = "Demo Supplier", phone = null, isCustomer = false))
        dao.insertSupplierBill(
            if (paid) null else LedgerEntry(partyId = s, amount = 60_000.0, isGiven = false, note = "Bill 7", entryNumber = ""),
            SupplierBill(partyId = s, billNumber = "7", totalAmount = 60_000.0, isPaidInFull = paid), listOf(BillItem(billId = 0, productName = "Demo Beej", quantity = 10.0, unit = "bag"))
        )
        return dao.getBill(dao.observeBills().first().single().id)!!
    }

    @Test fun aBillDeletedThereStaysDeleted() = withBook { dao ->
        val opened = bill(dao)
        dao.updateBill(opened.copy(isDeleted = true, deletedAt = 5L))
        refused(EditRefused.Why.GONE) { dao.editBill(opened, opened.copy(note = "x")) { n, _ -> n } }
        assertTrue(dao.getBill(opened.id)!!.isDeleted)
    }

    @Test fun aBillsOwnLinkAndNewTotalOutliveAnOldCopy() = withBook { dao ->
        val opened = bill(dao)
        // The form opened before the bill had its khata entry and its new total.
        val old = opened.copy(ledgerEntryId = null, totalAmount = 50_000.0)
        dao.editBill(old, old.copy(note = "aadha maal")) { n, _ -> n?.let { "Bill $it" } }
        val now = dao.getBill(opened.id)!!
        assertEquals(opened.ledgerEntryId, now.ledgerEntryId)
        assertEquals(60_000.0, now.totalAmount, 0.0)
        assertEquals("aadha maal", now.note)
        assertEquals("Bill 7", dao.getEntry(now.ledgerEntryId!!)!!.note)
        refused(EditRefused.Why.CHANGED) { dao.editBill(old, old.copy(totalAmount = 55_000.0)) { n, _ -> n } }
        assertEquals(-60_000.0, dao.liveBalance(opened.partyId), 0.0)
    }

    @Test fun anImportKeepsWhatChangedAfterThePreview() = withBook { dao ->
        val id = dao.insertProduct(ProductCsv.newProduct(ProductCsv.Row(name = "Demo Urea", salePrice = 100.0)))
        val seen = dao.productById(id)!!
        val plan = ProductCsv.Plan(emptyList(), listOf(seen to ProductCsv.Row(name = "Demo Urea", company = "Demo Co")), 0)
        dao.updateProduct(seen.copy(salePrice = 140.0))
        dao.importProducts(plan)
        assertEquals(140.0, dao.productById(id)!!.salePrice!!, 0.0)
        assertEquals("Demo Co", dao.productById(id)!!.company)
    }
}
