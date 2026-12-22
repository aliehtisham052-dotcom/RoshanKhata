package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** The owner's four on the computer: a manager's PIN for a cashier, and a row in Who did what (22 Dec 2026). */
class OwnersFourDeskTest {

    private fun two(block: suspend (KhataDao, KhataDao) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("rk-kinds").toFile()
        val a = DesktopDatabase.open(dir.resolve("a.db")); val b = DesktopDatabase.open(dir.resolve("b.db"))
        try { block(a.khataDao(), b.khataDao()) } finally { a.close(); b.close(); dir.deleteRecursively() }
    }

    private suspend fun copyOf(dao: KhataDao): BackupCodec.ParsedBackup {
        val out = java.io.StringWriter()
        BackupCodec.exportTo(dao, "Al-Noor", org.json.JSONObject(), out)
        return BackupCodec.parseText(out.toString()).second!!
    }

    private suspend fun gave(dao: KhataDao, party: Long, amount: Double) =
        dao.insertEntryNumbered(LedgerEntry(partyId = party, amount = amount, isGiven = true, entryNumber = "", timestamp = 1_000L))

    private suspend fun start(pc: KhataDao, phone: KhataDao) {
        gave(pc, pc.insertParty(Party(name = "Hina")), 1.0)
        BackupCodec.restoreLedger(phone, copyOf(pc))
    }

    @Test fun `the owner's four on the computer ask a PIN and leave a row`() = two { pc, _ ->
        try {
            val urea = pc.insertProduct(Product(name = "Urea", nameKey = "urea", normalisedName = "urea"))
            val held = pc.holdSale(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, timestamp = 1L), listOf(SaleItem(saleId = 0, itemName = "Bread", quantity = 2.0, rate = 60.0)))
            val inv = pc.insertInvoice(Invoice(invoiceNumber = "INV-000001", customerName = "Hina", invoiceDate = 1L, templateId = 1))
            val s = pc.insertParty(Party(name = "Nayab", isCustomer = false))
            Access.signIn(Staff(id = 7, name = "Danish", monthlySalary = 0.0, role = Role.CASHIER))
            for (write in listOf<suspend () -> Any?>({ pc.assignInternalBarcodes(listOf(urea)) }, { pc.dropHeldByHand(held) }, { pc.changeInvoiceDesign(inv, 2) }))
                assertEquals(CounterRefused.Why.NOT_ALLOWED, (runCatching { write() }.exceptionOrNull() as CounterRefused).why)
            assertTrue(pc.auditInOrder().none { it.action in setOf(AuditAction.HELD_DROPPED, AuditAction.BARCODES_GIVEN, AuditAction.DOC_EDITED) })
            pc.assignInternalBarcodes(listOf(urea), allowedBy = "Sara")
            assertTrue(pc.dropHeldByHand(held, allowedBy = "Sara"))
            assertEquals(1, pc.changeInvoiceDesign(inv, 2, allowedBy = "Sara"))
            pc.saveOrder(PurchaseOrder(partyId = s), listOf(PurchaseOrderItem(orderId = 0, itemName = "DAP", quantity = 3.0)), allowedBy = "Sara")
            val rows = pc.auditInOrder().filter { it.action in setOf(AuditAction.HELD_DROPPED, AuditAction.BARCODES_GIVEN, AuditAction.DOC_EDITED, AuditAction.ORDER_SAVED) }
            assertEquals(4, rows.size)
            assertTrue(rows.toString(), rows.all { it.user == "Danish" && it.detail!!.endsWith(". Sara") })
        } finally { Access.resetForTest() }
    }
}
