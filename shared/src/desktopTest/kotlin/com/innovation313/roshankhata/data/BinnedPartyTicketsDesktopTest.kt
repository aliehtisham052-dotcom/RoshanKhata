// BC-1041 (14 Dec 2026). NOT COMPILED OR RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first
// run. The setup is BinnedPartyFiguresDesktopTest's; the tickets are posted as PosReviewTest posts them; every DAO call was
// read in KhataDao first. Invented names and figures.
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
 * A customer in the recycle bin whose counter ticket and return are still live (live sync, as BinnedPartyLiveSyncTest
 * shows for his khata rows; [KhataDao.softDeleteParties] itself refuses a customer with posted tickets) is counted by no
 * figure over the counter's tables: the Z report, the sales report's lines, the cashiers' figures and the shift's drawer
 * read exactly what they read before his ticket was rung up, the Z report agrees with itself (its tickets add up to its
 * "Sales" and its cash payments to the drawer's cash in), and every walk-in ticket still counts. The counter's list still
 * shows his ticket, to open or void it.
 */
class BinnedPartyTicketsDesktopTest {

    private lateinit var dir: File
    private lateinit var keptZone: TimeZone
    private lateinit var keptLocale: Locale
    private lateinit var db: KhataDatabase
    private val dao get() = db.khataDao()
    private val at = System.currentTimeMillis()
    private val from get() = at - 10_000
    private val to get() = at + 10_000
    private val cashier = "Test Cashier"

    @Before
    fun open() {
        keptZone = TimeZone.getDefault()
        keptLocale = Locale.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-bc1041-tickets").toFile()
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

    private fun line(productId: Long, qty: Double, rate: Double) =
        SaleItem(saleId = 0, productId = productId, itemName = "Test Urea", quantity = qty, unit = "bag", rate = rate, costRate = rate / 2)

    /** A posted ticket: [party] null is a walk-in; [cash] paid in cash, the rest on his account. */
    private suspend fun ticket(party: Long?, product: Long, qty: Double, rate: Double, cash: Double, offset: Long): Long =
        dao.postSale(
            Sale(partyId = party, timestamp = at + offset, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, createdBy = cashier),
            listOf(line(product, qty, rate)),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = cash))
        )

    /** Every figure over the counter's tables BC-1041 changed, read once. */
    private suspend fun figures(): List<Any?> {
        val z = ZReport.compute(dao, from, to)
        return listOf(
            z.saleCount, z.counterSales, z.byMethod, z.onAccount, z.returnCount, z.returnsTotal, z.refundsByMethod, z.profit,
            dao.countedSalesBetween(from, to).map { it.id }, dao.countedReturnsBetween(from, to).map { it.id },
            dao.biggestSalesBetween(from, to, 10).map { it.id }, dao.salesByCashierBetween(from, to), dao.doneSaleCount(from, to),
            dao.roundOffBetween(from, to), dao.voidedSalesBetween(from, to, 10), dao.voidedReturnsBetween(from, to, 10),
            dao.returnsWhyBetween(from, to, 10), dao.returnedGoodsBetween(from, to, 10),
            dao.soldLinesBetween(from, to).map { it.saleId to it.quantity }, dao.returnedLinesBetween(from, to).map { it.saleId to it.quantity },
            dao.cashTakenBy(cashier, from, to), dao.cashRefundedBy(cashier, from, to),
            dao.salesTotalByUser(cashier, from, to), dao.salesCountByUser(cashier, from, to)
        )
    }

    @Test
    fun `a binned customer's live ticket and return count in no counter figure, walk-ins always do`() = runBlocking {
        val ahmad = dao.insertParty(Party(name = "Test Ahmad"))
        val bilal = dao.insertParty(Party(name = "Test Bilal"))
        val urea = dao.insertProduct(Product(name = "Test Urea", nameKey = ProductName.key("Test Urea"),
            normalisedName = ProductName.normalised("Test Urea"), defaultUnit = "bag"))
        ticket(null, urea, 1.0, 1_000.0, cash = 1_000.0, offset = 0)      // a walk-in, all cash
        ticket(ahmad, urea, 2.0, 1_000.0, cash = 1_500.0, offset = 10)    // Ahmad: 1,500 cash, 500 on account
        val without = figures()

        // Bilal's ticket (1,000 cash, 2,000 on account) and a return of one bag with 500 cash back.
        val sale = ticket(bilal, urea, 2.0, 1_500.0, cash = 1_000.0, offset = 20)
        val bag = dao.saleItems(sale).single()
        dao.postReturn(
            SaleReturn(saleId = sale, partyId = bilal, total = 0.0, refundMethod = PaymentMethod.CASH, refundAmount = 500.0, reason = "damaged",
                timestamp = at + 30, createdBy = cashier),
            listOf(SaleReturnItem(returnId = 0, saleItemId = bag.id, productId = urea, itemName = "Test Urea", quantity = 1.0, unit = "bag", rate = 1_500.0))
        )
        assertEquals(3, dao.doneSaleCount(from, to))

        // The state live sync leaves: Bilal in the bin, his ticket, return and khata rows live. The app's own bin refuses him.
        dao.softDeleteParty(bilal)
        assertTrue(dao.getParty(bilal)!!.isDeleted)
        assertTrue(dao.postedTicketsOf(bilal) > 0)

        assertEquals("every counter figure as before Bilal's ticket", without, figures())
        val z = ZReport.compute(dao, from, to)
        assertEquals("the walk-in and Ahmad", 2, z.saleCount)
        assertEquals("the Z report's tickets add up to its Sales (no plain khata sale in this book)", z.salesTotal, z.counterSales, 0.0)
        assertEquals(3_000.0, z.salesTotal, 0.0)
        assertEquals("the counter's cash is the drawer's cash in", z.khataCashIn + z.cashbookIn, z.byMethod.getValue(PaymentMethod.CASH), 0.0)
        assertEquals(500.0, z.onAccount, 0.0)
        assertEquals(0, z.returnCount)
        assertEquals("the shift's cash: the walk-in's and Ahmad's", 2_500.0, dao.cashTakenBy(cashier, from, to), 0.0)
        assertEquals(0.0, dao.cashRefundedBy(cashier, from, to), 0.0)
        // The counter's list still shows his ticket and return (to open, reprint or void).
        assertTrue(dao.salesBetween(from, to).any { it.id == sale })
        assertEquals(1, dao.returnsBetween(from, to).size)

        // Back from the bin: his ticket and return count again, and the Z report still agrees with itself.
        dao.restoreParty(bilal)
        val back = ZReport.compute(dao, from, to)
        assertEquals(3, back.saleCount)
        assertEquals(back.salesTotal, back.counterSales, 0.0)
        assertEquals(1, back.returnCount)
        assertEquals(3_500.0, dao.cashTakenBy(cashier, from, to), 0.0)
        assertEquals(500.0, dao.cashRefundedBy(cashier, from, to), 0.0)
    }
}
