package com.innovation313.roshankhata.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Two copies of one book brought together (21 Oct 2026): the computer and
 * the phone each worked after a whole copy; the merge adds only what the
 * computer lacks — the phone's customer, entries and ticket, renumbered
 * where a number was taken, its lines and payments with it — and changes
 * nothing the computer already has. A second merge adds nothing; another
 * book's copy is refused.
 */
@RunWith(AndroidJUnit4::class)
class BookMergeTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private lateinit var pcDb: KhataDatabase
    private lateinit var phoneDb: KhataDatabase
    private lateinit var pc: KhataDao
    private lateinit var phone: KhataDao

    @Before
    fun open(): Unit = runBlocking {
        pcDb = Room.inMemoryDatabaseBuilder(context, KhataDatabase::class.java).build()
        phoneDb = Room.inMemoryDatabaseBuilder(context, KhataDatabase::class.java).build()
        pc = pcDb.khataDao()
        phone = phoneDb.khataDao()
    }

    @After
    fun close() {
        pcDb.close(); phoneDb.close()
        Access.resetForTest()
    }

    private suspend fun copyOf(dao: KhataDao, shop: String = "Al-Noor"): BackupCodec.ParsedBackup {
        val out = java.io.StringWriter()
        BackupCodec.exportTo(dao, shop, org.json.JSONObject(), out)
        return BackupCodec.parseText(out.toString()).second!!
    }

    private suspend fun balanceOf(dao: KhataDao, name: String) = dao.partiesWithBalanceOnce().single { it.name == name }.balance

    @Test
    fun whatTheOtherCopyAddedComesInAndNothingHereChanges() = runBlocking {
        // The morning: one book, copied whole to the phone.
        val ali = pc.insertParty(Party(name = "Ali", phone = "03000000001"))
        pc.insertEntryNumbered(LedgerEntry(partyId = ali, amount = 500.0, isGiven = true, entryNumber = "", timestamp = 1_000L))
        pc.insertCashEntry(CashEntry(amount = 50.0, isIncome = false, category = "Tea", timestamp = 2_000L))
        BackupCodec.restoreLedger(phone, copyOf(pc))

        // The day on the computer: an entry for Ali and a walk-in ticket.
        pc.insertEntryNumbered(LedgerEntry(partyId = ali, amount = 300.0, isGiven = true, entryNumber = "", timestamp = 3_000L))
        pc.postSale(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, timestamp = 3_500L),
            listOf(SaleItem(saleId = 0, itemName = "Bread", quantity = 2.0, rate = 60.0)),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 120.0)))

        // The day on the phone: Ali paid 200, a new customer, and Ali's ticket on account with goods.
        val aliThere = phone.partiesWithBalanceOnce().single { it.name == "Ali" }.id
        phone.insertEntryNumbered(LedgerEntry(partyId = aliThere, amount = 200.0, isGiven = false, entryNumber = "", timestamp = 4_000L))
        val bilal = phone.insertParty(Party(name = "Bilal", phone = "03000000002"))
        phone.insertEntryNumbered(LedgerEntry(partyId = bilal, amount = 900.0, isGiven = true, entryNumber = "", timestamp = 5_000L))
        val dap = phone.insertProduct(Product(name = "DAP", nameKey = "dap", normalisedName = "dap", defaultUnit = "bag", salePrice = 1_000.0))
        phone.postSale(Sale(partyId = aliThere, customerName = "Ali", subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, timestamp = 6_000L),
            listOf(SaleItem(saleId = 0, productId = dap, itemName = "DAP", quantity = 1.0, unit = "bag", rate = 1_000.0)),
            emptyList())

        val there = copyOf(phone)
        val plan = BookMerge.plan(pc, there, "Al-Noor")
        assertEquals(1, plan.sales)
        assertEquals(1, plan.parties)
        assertEquals(1, plan.products)
        assertEquals(0, plan.changed)

        val done = pc.mergeBook(there, "Al-Noor")
        assertTrue(done.renumbered >= 2)  // RK-000003.. and S-000001 were the computer's already

        // Ali: 500 + 300 (computer) − 200 (phone) + 1,000 (phone's ticket on account).
        assertEquals(1_600.0, balanceOf(pc, "Ali"), 0.0)
        assertEquals(900.0, balanceOf(pc, "Bilal"), 0.0)
        // Both tickets, the phone's with the next number and its own in the note; its goods line and its khata row with it.
        val sales = pc.allSalesForBackup().sortedBy { it.id }
        assertEquals(listOf("S-000001", "S-000002"), sales.map { it.saleNumber })
        assertTrue(sales[1].note.orEmpty().contains("S-000001"))
        val line = pc.saleItems(sales[1].id).single()
        assertEquals(pc.productByKey("dap")!!.id, line.productId)
        assertEquals(sales[1].id, pc.getEntry(sales[1].ledgerEntryId!!)!!.saleId)
        // Every entry number is used once.
        val numbers = pc.entriesPageForBackup(0, 100).map { it.entryNumber }
        assertEquals(numbers.size, numbers.toSet().size)
        // The cashbook row both had is there once.
        assertEquals(1, pc.allCashForBackup().count { it.category == "Tea" })
        assertTrue(pc.auditInOrder().any { it.action == AuditAction.BOOK_MERGED })
        assertTrue("the log still holds", AuditChain.verify(pc.auditInOrder()).intact)

        // A second merge of the same copy adds nothing.
        assertTrue(BookMerge.plan(pc, copyOf(phone), "Al-Noor").none)
    }

    @Test
    fun anEditMadeOnlyThereIsCountedNotApplied() = runBlocking {
        val ali = pc.insertParty(Party(name = "Ali"))
        pc.insertEntryNumbered(LedgerEntry(partyId = ali, amount = 500.0, isGiven = true, entryNumber = "", timestamp = 1_000L))
        BackupCodec.restoreLedger(phone, copyOf(pc))
        val e = phone.entriesPageForBackup(0, 10).single()
        phone.updateEntry(e.copy(amount = 550.0))
        val plan = BookMerge.plan(pc, copyOf(phone), "Al-Noor")
        assertEquals(1, plan.changed)
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(500.0, pc.entriesPageForBackup(0, 10).single().amount, 0.0)
    }

    @Test
    fun anotherBooksCopyAndAnOldCopyAreRefused() = runBlocking {
        val ali = pc.insertParty(Party(name = "Ali"))
        pc.insertEntryNumbered(LedgerEntry(partyId = ali, amount = 500.0, isGiven = true, entryNumber = "", timestamp = 1_000L))
        val other = phone.insertParty(Party(name = "Zahid"))
        phone.insertEntryNumbered(LedgerEntry(partyId = other, amount = 70.0, isGiven = true, entryNumber = "", timestamp = 1_000L))
        try { BookMerge.plan(pc, copyOf(phone), "Al-Noor"); fail("merged another book") } catch (e: BookMerge.Refused) { assertEquals(BookMerge.Why.UNRELATED, e.why) }
        val out = java.io.StringWriter()
        BackupCodec.exportTo(pc, "Al-Noor", org.json.JSONObject(), out)
        val old = BackupCodec.parseText(org.json.JSONObject(out.toString()).put("version", 11).apply { remove(BackupSum.FLAG); remove(BackupSum.KEY) }.toString()).second!!
        try { BookMerge.plan(pc, old, "Al-Noor"); fail("merged a copy without uids") } catch (e: BookMerge.Refused) { assertEquals(BookMerge.Why.TOO_OLD, e.why) }
        // A renamed shop is said, not refused.
        BackupCodec.restoreLedger(phone, copyOf(pc))
        assertEquals("Al-Noor Agri", BookMerge.plan(pc, copyOf(phone, "Al-Noor Agri"), "Al-Noor").otherShop)
    }

    private suspend fun ticket(dao: KhataDao, who: Long, at: Long, rate: Double, discount: Double = 0.0, points: Double = 0.0): Long = dao.postSale(
        Sale(partyId = who, customerName = "Bilal Khan", timestamp = at, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, discountAmount = discount),
        listOf(SaleItem(saleId = 0, itemName = "Soap", quantity = 1.0, rate = rate)), emptyList(), pointsUsed = points
    )

    private suspend fun returnWhole(dao: KhataDao, who: Long, sale: Long, at: Long, rate: Double): Long {
        val line = dao.saleItems(sale).first()
        return dao.postReturn(
            SaleReturn(saleId = sale, partyId = who, total = 0.0, reason = "Torn", timestamp = at),
            listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, itemName = "Soap", quantity = 1.0, rate = rate))
        )
    }

    /**
     * BC-1331 (fixed 16 Dec 2026, batch F3): a merge that renumbers a clashing ticket or return wrote that book's points rows with the OLD number
     * in their note, and the rows' kinds are read from the note. Two invented books of one shop, rule 2 points a 100 and a point worth 0.50, both
     * selling to Bilal Khan after the morning's copy:
     *  - here: S-000001 500.00 (+10.00), S-000002 300.00 (+6.00), return R-000001 of S-000001 whole (-10.00): 6.00 left;
     *  - there: S-000001 1,000.00 (+20.00), S-000002 800.00 less 5.00 paid with 10 points (-10.00, +15.90), S-000003 400.00 (+8.00), return
     *    R-000001 of S-000003 whole (-8.00), S-000004 100.00 less 12.50 paid with 25 points (-25.00, +1.75), then S-000001 voided after its
     *    points were spent (its +20.00 binned, a floor row of +17.35 keeps him at nought).
     * Merged here the copy's tickets become S-000003 to S-000006 (a chain: its S-000003 is now S-000005) and its return R-000002. Python (the
     * rows replayed in sqlite with the kind queries, sums in decimals): with the notes rewritten, earned 41.65, spent 35.00, taken back by
     * returns 18.00, kept by a void 17.35, left 6.00; S-000006 spent 25.00; S-000005's receipt used 0.00, earned 8.00; voiding R-000001 here
     * gives back 10.00 only (16.00), voiding the merged R-000002 gives back 8.00 (24.00). Before: earned 59.00, spent 43.00, taken back 10.00,
     * kept 0.00; S-000006 spent 0.00; the receipt said 8.00 used; voiding R-000001 gave back 18.00 (24.00) and voiding R-000002 nothing.
     */
    @Test
    fun aRenumberedTicketsAndReturnsPointsRowsBearTheirNewNumbers() = runBlocking {
        val bilal = pc.insertParty(Party(name = "Bilal Khan", phone = "03000000002"))
        // One row both copies hold, so the merge sees the same book (BookMerge.plan refuses two unrelated books; BC-1394).
        pc.insertCashEntry(CashEntry(amount = 50.0, isIncome = false, category = "Tea", timestamp = 1_000L))
        BackupCodec.restoreLedger(phone, copyOf(pc))
        for (dao in listOf(pc, phone)) {
            dao.setSetting(BookSettings.LOYALTY_POINTS_PER_100, "2")
            dao.setSetting(BookSettings.LOYALTY_POINT_VALUE, "0.5")
        }
        val bilalThere = phone.partiesWithBalanceOnce().single { it.name == "Bilal Khan" }.id

        val a1 = ticket(pc, bilal, 10_000L, 500.0)
        ticket(pc, bilal, 11_000L, 300.0)
        val ra = returnWhole(pc, bilal, a1, 12_000L, 500.0)

        val b1 = ticket(phone, bilalThere, 20_000L, 1_000.0)
        ticket(phone, bilalThere, 21_000L, 800.0, discount = 5.0, points = 10.0)
        val b3 = ticket(phone, bilalThere, 22_000L, 400.0)
        returnWhole(phone, bilalThere, b3, 23_000L, 400.0)
        ticket(phone, bilalThere, 24_000L, 100.0, discount = 12.5, points = 25.0)
        assertTrue(phone.voidSale(b1, "Wrong customer"))
        assertEquals(0.0, LineMath.round(phone.loyaltyBalance(bilalThere)), 0.0)

        pc.mergeBook(copyOf(phone), "Al-Noor")
        val sales = pc.allSalesForBackup().sortedBy { it.id }
        assertEquals(listOf("S-000001", "S-000002", "S-000003", "S-000004", "S-000005", "S-000006"), sales.map { it.saleNumber })
        val merged = sales.drop(2)
        val mergedReturn = pc.allReturnsForBackup().single { it.id != ra }
        assertEquals("R-000002", mergedReturn.returnNumber)
        assertEquals(merged[2].id, mergedReturn.saleId)

        // The rows' notes bear the numbers here: the return's, each ticket's, the void's floor row the voided ticket's.
        val rows = pc.allLoyaltyForBackup().filter { !it.isDeleted && it.saleId !in listOf<Long?>(a1, sales[1].id) && it.note != "R-000001" }
        assertEquals(listOf("S-000004", "S-000004", "S-000005", "R-000002", "S-000006", "S-000006", "S-000003"), rows.sortedBy { it.timestamp }.map { it.note })

        val tally = LoyaltyTally.ofOne(bilal, pc.pointMovesOfPartyBetween(bilal, 0L, Long.MAX_VALUE))
        assertEquals(41.65, tally.earned, 0.0)
        assertEquals(35.00, tally.spent, 0.0)
        assertEquals(18.00, tally.takenBack, 0.0)
        assertEquals(0.00, tally.givenBack, 0.0)
        assertEquals(17.35, tally.keptByVoid, 0.0)
        assertEquals(6.00, tally.net, 0.0)
        assertEquals(6.00, LineMath.round(pc.loyaltyBalance(bilal)), 0.0)
        assertEquals("what the merged S-000006 spent", 25.00, pc.pointsSpentOn(merged[3].id, "S-000006"), 0.0)
        val receipt = Loyalty.onReceipt(pc, merged[2])!!
        assertEquals("the merged S-000005's reprint: its return's row is no point used", 0.0, receipt.used, 0.0)
        assertEquals(8.00, receipt.earned, 0.0)

        // Voiding this book's own R-000001 gives back its own 10.00 only; voiding the merged R-000002 gives back its 8.00.
        assertTrue(pc.voidReturn(ra, "Counted twice"))
        assertEquals(16.00, LineMath.round(pc.loyaltyBalance(bilal)), 0.0)
        assertTrue(pc.voidReturn(mergedReturn.id, "Counted twice"))
        assertEquals(24.00, LineMath.round(pc.loyaltyBalance(bilal)), 0.0)
    }
}
