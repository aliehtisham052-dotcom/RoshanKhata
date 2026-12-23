package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * One cheque, one order, one ticket worked on in both copies before a merge (22 Dec 2026, H7-03, H7-04; the owner: one
 * payment stays, the other goes to the Recycle Bin). Every name and figure is made up.
 */
class BookMergeTwiceTest {
    private lateinit var dir: File
    private lateinit var pcDb: KhataDatabase
    private lateinit var phoneDb: KhataDatabase
    private val pc get() = pcDb.khataDao()
    private val phone get() = phoneDb.khataDao()

    @Before fun open() {
        dir = Files.createTempDirectory("rk-merge").toFile()
        pcDb = DesktopDatabase.open(dir.resolve("pc.db")); phoneDb = DesktopDatabase.open(dir.resolve("phone.db"))
    }

    @After fun close() { runCatching { pcDb.close() }; runCatching { phoneDb.close() }; dir.deleteRecursively() }

    private suspend fun copyOf(dao: KhataDao): BackupCodec.ParsedBackup {
        val out = java.io.StringWriter()
        BackupCodec.exportTo(dao, "Al-Noor", org.json.JSONObject(), out)
        val (r, data) = BackupCodec.parseText(out.toString())
        return data ?: error("$r")
    }

    private suspend fun morning() = BackupCodec.restoreLedger(phone, copyOf(pc))
    private suspend fun balance(dao: KhataDao, name: String) = dao.partiesWithBalanceOnce().single { it.name == name }.balance

    @Test fun aChequeClearedOnBothIsPaidOnce() = runBlocking {
        val hina = pc.party("Hina")
        pc.gave(hina, 30_000.0)
        pc.insertCheque(Cheque(partyId = hina, amount = 20_000.0, isReceived = true, chequeNumber = "000001", dueDate = MONEY_DAY))
        morning()
        for (dao in listOf(pc, phone)) dao.clearCheque(dao.allChequesForBackup().single().id, "Cheque")
        val mine = pc.allChequesForBackup().single().ledgerEntryId
        phone.got(phone.partiesWithBalanceOnce().single().id, 500.0)

        val plan = BookMerge.plan(pc, copyOf(phone), "Al-Noor")
        assertEquals("the 500 alone", listOf(1, 1), listOf(plan.entries, plan.twice))
        assertTrue(BookMerge.lines(plan, LedgerCsvWordsHere).contains("merge_written_twice"))
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals("30,000 - 20,000 - 500", 9_500.0, balance(pc, "Hina"), 0.0)
        assertEquals(mine, pc.allChequesForBackup().single().ledgerEntryId)
        val binned = pc.allEntriesForBackup().single { it.isDeleted }
        assertEquals("the copy's payment waits in the bin", 20_000.0, binned.amount, 0.0)
        assertTrue(pc.auditInOrder().any { it.action == AuditAction.BOOK_MERGED && it.detail!!.contains("twice 1") })
        assertTrue("a second merge adds nothing", BookMerge.plan(pc, copyOf(phone), "Al-Noor").none)
        assertTrue(BackupCodec.parseText(java.io.StringWriter().also { BackupCodec.exportTo(pc, "Al-Noor", org.json.JSONObject(), it) }.toString()).second != null)
    }

    @Test fun aChequeClearedInTheCopyAloneComesInWhole() = runBlocking {
        val hina = pc.party("Hina")
        pc.gave(hina, 30_000.0)
        pc.insertCheque(Cheque(partyId = hina, amount = 20_000.0, isReceived = true, chequeNumber = "000001", dueDate = MONEY_DAY))
        morning()
        phone.clearCheque(phone.allChequesForBackup().single().id, "Cheque")
        assertEquals(0, BookMerge.plan(pc, copyOf(phone), "Al-Noor").twice)
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(10_000.0, balance(pc, "Hina"), 0.0)
        assertEquals(ChequeStatus.CLEARED, pc.allChequesForBackup().single().status)
    }

    /** H8-07: two men of one name. The copy's pay goes to its own man, never to one removed here where nobody would see it. */
    @Test fun aWorkersPayNeverLandsOnARemovedWorkerOfHisName() = runBlocking {
        pc.gave(pc.party("Hina"), 1.0)
        val gone = pc.insertStaff(Staff(name = "Imran", monthlySalary = 20_000.0, isActive = false))
        val ali = pc.insertStaff(Staff(name = "Ali", monthlySalary = 25_000.0))
        morning()
        val new = phone.insertStaff(Staff(name = "Imran", monthlySalary = 30_000.0))
        phone.insertStaffPayment(StaffPayment(staffId = new, amount = 3_000.0, kind = Payroll.ADVANCE, timestamp = MONEY_DAY))
        phone.insertStaffPayment(StaffPayment(staffId = phone.allStaffForBackup().single { it.name == "Ali" }.id, amount = 400.0, kind = Payroll.ADVANCE, timestamp = MONEY_DAY))
        phone.insertStaffPayment(StaffPayment(staffId = phone.allStaffForBackup().single { it.monthlySalary == 20_000.0 }.id, amount = 50.0, kind = Payroll.ADVANCE, timestamp = MONEY_DAY))

        pc.mergeBook(copyOf(phone), "Al-Noor")
        val here = pc.allStaffForBackup()
        val imran = here.single { it.name == "Imran" && it.isActive }
        assertEquals(30_000.0, imran.monthlySalary, 0.0)
        val pay = pc.allStaffPaymentsForBackup().associate { it.amount to it.staffId }
        assertEquals("the removed man's own old pay is still his", mapOf(3_000.0 to imran.id, 400.0 to ali, 50.0 to gone), pay)
        assertEquals("nobody twice", 3, here.size)
    }

    @Test fun anOrderReceivedOnBothIsOneBill() = runBlocking {
        val s = pc.party("Nayab Seeds", customer = false)
        pc.gave(pc.party("Kamran"), 1.0)
        pc.insertOrder(PurchaseOrder(partyId = s, orderNumber = "PO-000001"))
        pc.insertOrderItems(listOf(PurchaseOrderItem(orderId = pc.allOrdersForBackup().single().id, itemName = "Demo Bag", quantity = 10.0, unit = "bag", rate = 100.0)))
        morning()
        for (dao in listOf(pc, phone)) {
            val o = dao.allOrdersForBackup().single()
            dao.receiveOrder(o.id, SupplierBill(partyId = o.partyId, billNumber = "B-1", totalAmount = 1_000.0, billDate = MONEY_DAY),
                listOf(BillItem(billId = 0, productName = "Demo Bag", batchNumber = "A1", quantity = 10.0, unit = "bag", rate = 100.0)),
                LedgerEntry(partyId = o.partyId, amount = 1_000.0, isGiven = false, entryNumber = "", timestamp = MONEY_DAY))
        }
        // The phone sold two out of ITS bill's batch.
        val batch = phone.billItems(phone.allOrdersForBackup().single().billId!!).single()
        val kamran = phone.partiesWithBalanceOnce().single { it.name == "Kamran" }.id
        phone.gave(kamran, 240.0, items = listOf(goods("Demo Bag", 2.0, 120.0, productId = batch.productId).copy(billItemId = batch.id)))
        val bill = pc.allOrdersForBackup().single().billId!!

        val plan = BookMerge.plan(pc, copyOf(phone), "Al-Noor")
        assertEquals(listOf(0, 1, 1), listOf(plan.bills, plan.twice, plan.entries))
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals("one debt", -1_000.0, balance(pc, "Nayab Seeds"), 0.0)
        assertEquals(bill, pc.allOrdersForBackup().single().billId)
        val bills = pc.allBillsForBackup()
        assertEquals(listOf(false, true), bills.map { it.isDeleted }.sorted())
        val sold = pc.allEntryItemsForBackup().single { it.quantity == 2.0 }
        assertEquals("sold out of the bill that is kept", pc.billItems(bill).single().id, sold.billItemId)
        // The bin gives it back whole, with its debt: the owner's own choice.
        assertTrue(pc.restoreSupplierBill(bills.single { it.isDeleted }.id))
        assertEquals(-2_000.0, balance(pc, "Nayab Seeds"), 0.0)
    }

    @Test fun aReturnOnBothIsTold() = runBlocking {
        pc.postSale(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, timestamp = MONEY_DAY),
            listOf(SaleItem(saleId = 0, itemName = "Demo Soap", quantity = 2.0, rate = 60.0)),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 120.0)))
        morning()
        suspend fun back(dao: KhataDao, n: Double) {
            val sale = dao.allSalesForBackup().single()
            val line = dao.saleItems(sale.id).single()
            dao.postReturn(SaleReturn(saleId = sale.id, total = 0.0, reason = "Torn", refundMethod = PaymentMethod.CASH, refundAmount = 60.0 * n, timestamp = MONEY_DAY + 1),
                listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, itemName = "Demo Soap", quantity = n, rate = 60.0)))
        }
        back(pc, 1.0)
        back(phone, 1.0)
        assertEquals("one each is what was sold", 0, BookMerge.plan(pc, copyOf(phone), "Al-Noor").overReturned)
        back(phone, 1.0)
        val plan = BookMerge.plan(pc, copyOf(phone), "Al-Noor")
        assertEquals(1, plan.overReturned)
        assertTrue(BookMerge.lines(plan, LedgerCsvWordsHere).contains("merge_returned_twice"))
    }

    @Test fun twoNewAslamsWithTheSameNumberStayTwo() = runBlocking {
        pc.gave(pc.party("Kamran"), 10.0)
        morning()
        pc.insertParty(Party(name = "Aslam", phone = "0300 1234567")).let { pc.gave(it, 2_000.0) }
        phone.insertParty(Party(name = "Aslam", phone = "0300 7654321")).let { phone.gave(it, 5_000.0) }
        phone.insertParty(Party(name = "Kamran", isCustomer = false)).let { phone.got(it, 70.0) }
        assertEquals(2, BookMerge.plan(pc, copyOf(phone), "Al-Noor").parties)
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(listOf(-70.0, 10.0, 2_000.0, 5_000.0), pc.partiesWithBalanceOnce().map { it.balance }.sorted())
    }
}

private object LedgerCsvWordsHere : com.innovation313.roshankhata.words.Words {
    override fun text(name: String, vararg args: Any): String = name
    override fun plural(name: String, count: Int, vararg args: Any): String = name
    override fun list(name: String): List<String> = emptyList()
}
