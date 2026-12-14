// BC-981 (14 Dec 2026). NOT COMPILED OR RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first
// run. The setup is HudhudPaperTwinTest's (UTC, Locale.US, Access.resetForTest, a temporary book); every DAO call was read in
// KhataDao first. Invented names and figures.
package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale
import java.util.TimeZone

/**
 * A customer in the recycle bin whose entries are still live (what live sync leaves: BinnedPartyLiveSyncTest) is read by
 * every money figure exactly as if the bin had taken his entries with it: the figures before and after
 * [KhataDao.softDeleteEntriesOfParty] are the same, and they agree with the day book, which always left him out.
 */
class BinnedPartyFiguresDesktopTest {

    private lateinit var dir: File
    private lateinit var keptZone: TimeZone
    private lateinit var keptLocale: Locale
    private lateinit var db: KhataDatabase
    private val dao get() = db.khataDao()
    private val at = System.currentTimeMillis()
    private val from get() = at - 10_000
    private val to get() = at + 10_000

    @Before
    fun open() {
        keptZone = TimeZone.getDefault()
        keptLocale = Locale.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-bc981-figures").toFile()
        db = DesktopDatabase.open(dir.resolve("khata.db"))
    }

    @After
    fun close() {
        Access.resetForTest()
        db.close()
        dir.deleteRecursively()
        TimeZone.setDefault(keptZone)
        Locale.setDefault(keptLocale)
    }

    private val cashier = "Test Cashier"

    /** A customer's sale of goods and his cash payment, both written by [cashier]. */
    private suspend fun saleAndPayment(party: Long, sale: Double, paid: Double, offset: Long) {
        dao.insertEntryWithItems(
            LedgerEntry(partyId = party, amount = sale, isGiven = true, entryNumber = "", timestamp = at + offset, createdBy = cashier),
            listOf(EntryItem(entryId = 0, itemName = "Test Urea", quantity = 2.0, unit = "bori", rate = sale / 2))
        )
        dao.insertEntryWithItems(
            LedgerEntry(partyId = party, amount = paid, isGiven = false, entryNumber = "", timestamp = at + offset + 1,
                paymentMethod = PaymentMethod.CASH, createdBy = cashier),
            emptyList()
        )
    }

    /** Every money figure BC-981 changed, read once. */
    private suspend fun figures(): List<Any?> = listOf(
        dao.salesTotalBetween(from, to),
        dao.salesCountBetween(from, to),
        dao.firstSaleAt(),
        dao.topProductsBetween(from, to, 10),
        dao.topCustomersBetween(from, to, 10),
        dao.profitSaleLinesBetween(from, to),
        dao.customerReceivedBetween(from, to),
        dao.customerReceivedByPartyBetween(from, to),
        dao.khataSaleRowsBetween(from, to),
        dao.salesRegister(from, to, LineMath.scale()),
        dao.salesAdjustments(from, to, LineMath.scale()),
        dao.givenBetween(from, to),
        dao.receivedBetween(from, to),
        dao.entryCountBetween(from, to),
        dao.khataCashBetween(false, from, to),
        dao.khataCashBetween(true, from, to),
        dao.khataCashBy(cashier, false, from, to)
    )

    @Test
    fun `a binned customer's live entries count in no money figure, as if the bin had taken them`() = runBlocking {
        val ahmad = dao.insertParty(Party(name = "Test Ahmad"))
        val bilal = dao.insertParty(Party(name = "Test Bilal"))
        saleAndPayment(ahmad, sale = 1_000.0, paid = 300.0, offset = 0)
        saleAndPayment(bilal, sale = 700.0, paid = 200.0, offset = 10)

        // The state live sync leaves: the customer in the bin, his entries live.
        dao.softDeleteParty(bilal)
        assertTrue(dao.getParty(bilal)!!.isDeleted)
        assertEquals(2, dao.entriesPageForBackup(0, 100).count { it.partyId == bilal && !it.isDeleted })

        assertEquals("sales: Ahmad's only", 1_000.0, dao.salesTotalBetween(from, to), 0.0)
        assertEquals(1, dao.salesCountBetween(from, to))
        assertEquals(listOf("Test Ahmad"), dao.topCustomersBetween(from, to, 10).map { it.name })
        assertEquals("money in: Ahmad's only", 300.0, dao.customerReceivedBetween(from, to), 0.0)
        assertEquals("the drawer: Ahmad's cash only", 300.0, dao.khataCashBetween(false, from, to), 0.0)
        assertEquals(300.0, dao.khataCashBy(cashier, false, from, to), 0.0)
        assertEquals(2, dao.entryCountBetween(from, to))

        // The day book always left him out; the sales and the money in now agree with it.
        val rows = DayBook.rows(dao, from, to)
        assertEquals(dao.salesTotalBetween(from, to), rows.filter { it.kind == DayBook.Kind.GAVE && it.customer && !it.loan && !it.opening }.sumOf { it.amount }, 0.0)
        assertEquals(dao.customerReceivedBetween(from, to), rows.filter { it.kind == DayBook.Kind.GOT && it.customer && !it.opening }.sumOf { it.amount }, 0.0)

        // The same figures as on the book where the bin took his entries with him.
        val partyFlagOnly = figures()
        dao.softDeleteEntriesOfParty(bilal)
        assertEquals(figures(), partyFlagOnly)
    }

    @Test
    fun `a customer back from the bin brings his live entries back into every figure`() = runBlocking {
        val bilal = dao.insertParty(Party(name = "Test Bilal"))
        saleAndPayment(bilal, sale = 700.0, paid = 200.0, offset = 0)
        val live = figures()
        dao.softDeleteParty(bilal)
        assertEquals(0.0, dao.salesTotalBetween(from, to), 0.0)
        assertEquals(0.0, dao.customerReceivedBetween(from, to), 0.0)
        dao.restoreParty(bilal)
        assertEquals(live, figures())
        assertEquals(700.0, dao.salesTotalBetween(from, to), 0.0)
    }
}
