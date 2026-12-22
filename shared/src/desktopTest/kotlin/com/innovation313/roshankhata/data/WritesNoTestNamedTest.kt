package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * The book writes a screen reaches but no test named (coverage audit of 22 Dec 2026, H1-10). Each is run on a real SQLite
 * book with a neighbour row beside the one it writes, so a WHERE clause that is lost or widened fails here. Made-up names.
 */
class WritesNoTestNamedTest {

    private fun withBook(block: suspend (KhataDao) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("rk-writes-no-test").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try {
            block(db.khataDao())
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }

    private suspend fun KhataDao.customer(name: String) = insertParty(Party(name = name))

    private suspend fun KhataDao.entry(party: Long, amount: Double, photo: String? = null) = insertEntryNumbered(
        LedgerEntry(partyId = party, amount = amount, isGiven = true, entryNumber = "", billPhotoPath = photo)
    )

    @Test
    fun `an entry's season is written on that entry only and can be cleared`() = withBook { dao ->
        val party = dao.customer("Season Test Customer")
        val one = dao.entry(party, 700.0)
        val other = dao.entry(party, 900.0)
        dao.setEntrySeason(one, "RABI-2026")
        assertEquals("RABI-2026", dao.getEntry(one)!!.season)
        assertNull(dao.getEntry(other)!!.season)
        // Nothing but the season moved.
        assertEquals(700.0, dao.getEntry(one)!!.amount, 0.0)
        dao.setEntrySeason(one, null)
        assertNull(dao.getEntry(one)!!.season)
    }

    @Test
    fun `an entry's bill picture is pointed at one entry only`() = withBook { dao ->
        val party = dao.customer("Photo Test Customer")
        val one = dao.entry(party, 100.0, photo = "old/one.jpg")
        val other = dao.entry(party, 200.0, photo = "old/two.jpg")
        dao.setBillPhotoPath(one, "new/one.jpg")
        assertEquals(
            mapOf(one to "new/one.jpg", other to "old/two.jpg"),
            dao.entriesWithBillPhoto().associate { it.id to it.billPhotoPath }
        )
    }

    @Test
    fun `removing one line of a supplier bill keeps its record and the other line`() = withBook { dao ->
        val supplier = dao.insertParty(Party(name = "Line Test Supplier", isCustomer = false))
        dao.insertSupplierBill(
            entry = null,
            bill = SupplierBill(partyId = supplier, billNumber = "B-11", totalAmount = 500.0),
            items = listOf(
                BillItem(billId = 0, productName = "Test Seed", batchNumber = "T-1", quantity = 2.0, rate = 100.0),
                BillItem(billId = 0, productName = "Test Spray", batchNumber = "T-2", quantity = 3.0, rate = 100.0)
            )
        )
        val lines = dao.allBillItemsForBackup()
        val seed = lines.single { it.batchNumber == "T-1" }
        dao.softDeleteBillItem(seed.id)
        // The batch record stays for "which batch did this sale come from".
        val kept = dao.getBillItem(seed.id)
        assertNotNull(kept)
        assertTrue(kept!!.isDeleted)
        assertEquals("T-1", kept.batchNumber)
        assertFalse(dao.getBillItem(lines.single { it.batchNumber == "T-2" }.id)!!.isDeleted)
    }

    @Test
    fun `clearing a bill's picture leaves the other bill's`() = withBook { dao ->
        val supplier = dao.insertParty(Party(name = "Bill Photo Supplier", isCustomer = false))
        for (n in 1..2) {
            dao.insertSupplierBill(
                entry = null,
                bill = SupplierBill(partyId = supplier, billNumber = "P-$n", totalAmount = 100.0 * n, photoPath = "bills/$n.jpg"),
                items = emptyList()
            )
        }
        val first = dao.supplierBillsWithPhoto().single { it.photoPath == "bills/1.jpg" }
        dao.clearSupplierBillPhoto(first.id)
        assertEquals(listOf("bills/2.jpg"), dao.supplierBillsWithPhoto().map { it.photoPath })
    }

    @Test
    fun `a claim is written on its own scheme and can be taken back`() = withBook { dao ->
        fun scheme(name: String) = Scheme(
            name = name, startDate = 1_000L, endDate = 2_000L, measure = SchemeMath.BY_VALUE,
            rewardKind = SchemeMath.PERCENT, target1 = 100_000.0, reward1 = 2.0
        )
        val one = dao.saveScheme(scheme("Test Scheme One"))
        val other = dao.saveScheme(scheme("Test Scheme Two"))
        dao.setSchemeClaim(one, 1_950.5, 1_500L)
        val rows = dao.allSchemesForBackup().associateBy { it.id }
        assertEquals(1_950.5, rows.getValue(one).claimedAmount!!, 0.0)
        assertEquals(1_500L, rows.getValue(one).claimedAt)
        assertNull(rows.getValue(other).claimedAmount)
        dao.setSchemeClaim(one, null, null)
        val back = dao.allSchemesForBackup().single { it.id == one }
        assertNull(back.claimedAmount)
        assertNull(back.claimedAt)
    }

    @Test
    fun `clearing a day's mark takes that person's that day and nothing else`() = withBook { dao ->
        val hina = dao.insertStaff(Staff(name = "Test Worker One", monthlySalary = 30_000.0))
        val kamran = dao.insertStaff(Staff(name = "Test Worker Two", monthlySalary = 31_000.0))
        val day = 1_796_000_000_000L
        val next = day + 86_400_000L
        for (who in listOf(hina, kamran)) for (d in listOf(day, next)) {
            dao.markAttendance(StaffAttendance(staffId = who, day = d, status = Payroll.ABSENT))
        }
        dao.clearAttendance(hina, day)
        assertNull(dao.attendanceOn(hina, day))
        assertNotNull(dao.attendanceOn(hina, next))
        assertNotNull(dao.attendanceOn(kamran, day))
        assertEquals(3, dao.observeAttendanceBetween(day, next + 1).first().size)
    }

    @Test
    fun `a pair ruled out twice is kept once, with the newer day`() = withBook { dao ->
        dao.dismissDuplicate(DismissedDuplicate(partyIdsKey = "3-8", dismissedAt = 100L))
        dao.dismissDuplicate(DismissedDuplicate(partyIdsKey = "4-9", dismissedAt = 100L))
        dao.dismissDuplicate(DismissedDuplicate(partyIdsKey = "3-8", dismissedAt = 200L))
        assertEquals(setOf("3-8", "4-9"), dao.getDismissedDuplicateKeys().toSet())
        assertEquals(2, dao.getDismissedDuplicateKeys().size)
        assertEquals(200L, dao.allDismissedDuplicatesForBackup().single { it.partyIdsKey == "3-8" }.dismissedAt)
    }

    @Test
    fun `a document's design changes while it is live and never after it is cancelled`() = withBook { dao ->
        val id = dao.saveInvoiceWithItems(
            Invoice(customerName = "Design Test Customer", templateId = 1),
            listOf(InvoiceItem(invoiceId = 0, itemName = "Test Seed", quantity = 1.0, rate = 250.0))
        )
        assertEquals(1, dao.setInvoiceTemplate(id, 7))
        assertEquals(7, dao.getInvoice(id)!!.templateId)
        dao.cancelDocument(id)
        assertEquals(0, dao.setInvoiceTemplate(id, 3))
        assertEquals(7, dao.getInvoice(id)!!.templateId)
    }

    @Test
    fun `the shop's own barcode is given once and never over a maker's`() = withBook { dao ->
        fun product(name: String, code: String? = null) =
            Product(name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name), barcode = code)
        val bare = dao.insertProduct(product("Test Loose Sugar"))
        val coded = dao.insertProduct(product("Test Packed Tea", "5901234123457"))
        val out = dao.assignInternalBarcodes(listOf(bare, coded, 9_999L))
        // An id that is not in the book is passed over, not made.
        assertEquals(listOf(bare, coded), out.map { it.id })
        val given = dao.productById(bare)!!.barcode!!
        assertEquals(Barcodes.internalEan13(bare), given)
        assertTrue(Barcodes.isValidEan(given))
        assertEquals("5901234123457", dao.productById(coded)!!.barcode)
        // Asked again: the same code.
        dao.assignInternalBarcodes(listOf(bare))
        assertEquals(given, dao.productById(bare)!!.barcode)
    }

    @Test
    fun `the counter's PIN is taken once and never replaces the book's own`() = withBook { dao ->
        assertTrue(dao.adoptOwnerPin("hash-a", "salt-a", "code-a", "code-salt-a"))
        assertFalse(dao.adoptOwnerPin("hash-b", "salt-b", "code-b", "code-salt-b"))
        assertEquals("hash-a", dao.settingValue(BookSettings.OWNER_PIN_HASH))
        assertEquals("salt-a", dao.settingValue(BookSettings.OWNER_PIN_SALT))
        assertEquals("code-a", dao.settingValue(BookSettings.OWNER_RECOVERY_HASH))
        assertEquals("code-salt-a", dao.settingValue(BookSettings.OWNER_RECOVERY_SALT))
        assertEquals(1, dao.auditInOrder().count { it.action == AuditAction.OWNER_PIN_ADOPTED })
    }
}
