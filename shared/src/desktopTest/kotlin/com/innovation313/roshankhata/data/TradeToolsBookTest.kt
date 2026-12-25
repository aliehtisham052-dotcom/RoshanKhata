package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.StringWriter
import java.nio.file.Files
import java.util.Calendar

/** The trades' tools in the book itself (schema 47): services, job cards, serial numbers, price lists, sizes, commission. Made-up names and figures. */
class TradeToolsBookTest {

    private fun book(body: suspend (KhataDatabase) -> Unit) {
        val d = Files.createTempDirectory("rk-tools").toFile()
        val db = DesktopDatabase.open(File(d, "khata.db"))
        try { runBlocking { body(db) } } finally { db.close(); d.deleteRecursively() }
    }

    private suspend fun KhataDao.make(name: String, price: Double, unit: String = "piece", more: (Product) -> Product = { it }): Product =
        productById((addProduct(more(Product(name = name, nameKey = "", normalisedName = "", salePrice = price, defaultUnit = unit))) as ProductAdd.Added).id)!!

    private suspend fun KhataDao.stock(p: Product, qty: Double, rate: Double, batch: String? = null, expiry: Long? = null) {
        val maker = findSupplierByName("Beta Supplies")?.id ?: insertParty(Party(name = "Beta Supplies", isCustomer = false))
        insertSupplierBill(null, SupplierBill(partyId = maker, totalAmount = qty * rate),
            listOf(BillItem(billId = 0, productName = p.name, productId = p.id, quantity = qty, unit = p.defaultUnit, rate = rate, batchNumber = batch, expiryDate = expiry)))
    }

    private suspend fun onHand(d: KhataDao, p: Product) = Counter.onHand(d)[p.id]
    private suspend fun balance(d: KhataDao, id: Long) = d.liveBalance(id)

    private suspend fun sell(d: KhataDao, now: Long = System.currentTimeMillis(), fill: CounterDraft.() -> Unit): Long {
        val t = CounterDraft().apply(fill)
        assertNull("${t.problem}", t.problem)
        return Counter.post(d, t, now = now)
    }

    // ---- 1 services

    @Test
    fun `a service is sold for its price and never touches a shelf, a stock value or a warning`() = book { db ->
        val d = db.khataDao()
        val cut = d.make("Hair cut", 300.0, more = { it.copy(isService = true, lowStockLevel = 5.0) })
        val oil = d.make("Hair oil", 200.0); d.stock(oil, 10.0, 120.0)
        // Refused below nought for goods: work has no shelf to run out of.
        d.setSetting(BookSettings.BLOCK_NEGATIVE_STOCK, "1")
        val id = sell(d) { add(cut, qty = 3.0); add(oil, qty = 2.0); payRestInCash() }
        assertEquals(1_300.0, d.getSale(id)!!.grandTotal, 0.0)
        assertEquals(8.0, onHand(d, oil)!!, 0.0)
        assertFalse("not in any stock list", cut.id in Counter.onHand(d))
        // The list of products still shows it, or nobody could open it again.
        assertEquals(listOf(true, false), Stock.listed(d).sortedBy { it.name }.map { it.isService })
        assertTrue(Valuation.compute(d).rows.none { it.productId == cut.id })
        assertEquals(960.0, Valuation.compute(d).rows.sumOf { it.value ?: 0.0 }, 0.0)
        // It costs the shop nothing unless the owner says so, so its whole price is profit and the report is complete.
        assertEquals(0.0, d.saleItems(id).first { it.productId == cut.id }.costRate!!, 0.0)
        val profit = Profit.between(d, 0L, System.currentTimeMillis() + 1)
        assertTrue(profit.costComplete)
        assertEquals(900.0 + 160.0, profit.products.sumOf { it.profit }, 0.001)
        // Back and voided: still no shelf, and the oil is as it was.
        assertTrue(d.voidSale(id, "wrong bill"))
        assertEquals(10.0, onHand(d, oil)!!, 0.0)
        assertFalse(cut.id in Counter.onHand(d))
    }

    // ---- 2 job cards

    private suspend fun job(d: KhataDao, screen: Product, advance: Double = 500.0, name: String = "Bilal", phone: String = "0300 0000001"): Long =
        JobDraft().apply {
            item = "Samsung A15"; fault = "Broken glass"; this.name = name; this.phone = phone; due = 20270115
            ticket.add(screen); ticket.addFree("Labour").rate = "400"
            if (advance > 0.0) this.advance = advance.toString()
            assertNull("$problem", problem)
        }.save(d)

    @Test
    fun `a job card moves no stock and no money but its advance, and its bill moves both once`() = book { db ->
        val d = db.khataDao()
        val screen = d.make("Screen A15", 1_600.0); d.stock(screen, 4.0, 1_000.0)
        val id = job(d, screen)
        val card = d.observeJobs().first().single()
        assertEquals("J-000001", card.number); assertEquals(2_000.0, card.total, 0.0); assertEquals(500.0, card.advance, 0.0); assertFalse(card.isBilled)
        assertEquals("nothing left the shelf", 4.0, onHand(d, screen)!!, 0.0)
        val him = d.getSale(id)!!.partyId!!
        assertEquals("the advance alone is on his account", -500.0, balance(d, him), 0.0)
        assertTrue("no bill, no held ticket, no sale figure", d.heldSalesOnce().isEmpty() && d.countedSalesBetween(0, Long.MAX_VALUE).isEmpty())
        assertEquals(0, d.observeHeldCount().first())

        // Its bill, at the counter, asks only for what the advance does not cover.
        val till = CounterDraft()
        till.load(d.saleWithLines(id)!!, productOf = { screen.takeIf { p -> p.id == it } }, jobAdvance = d.jobAdvance(id))
        assertEquals("J-000001", till.jobNumber)
        assertEquals(1_500.0, till.toCollect, 0.0)
        till.payRestInCash()
        val sale = Counter.post(d, till)
        assertEquals(3.0, onHand(d, screen)!!, 0.0)
        assertEquals("2,000 charged, 500 and 1,500 paid", 0.0, balance(d, him), 0.0)
        val billed = d.observeJobs().first().single()
        assertEquals(sale, billed.saleId); assertTrue(billed.isDone)
        val s = d.getSale(sale)!!
        assertTrue("the bill is a ticket like any other", s.jobState == null && s.jobItem == null && s.saleNumber.startsWith("S-"))

        // Not twice, not changed, not moved, not removed.
        val again = CounterDraft().apply { load(d.saleWithLines(id)!!, productOf = { screen }); payRestInCash() }
        try { Counter.post(d, again); fail("billed twice") } catch (e: CounterRefused) { assertEquals(CounterRefused.Why.HELD_GONE, e.why) }
        for (w in listOf<suspend () -> Unit>({ d.saveJob(d.getSale(id)!!.copy(jobState = JobCard.READY), d.saleItems(id)) }, { d.deleteJob(id) }, { d.saveJob(d.getSale(id)!!, emptyList()) }))
            try { w(); fail("a billed card was changed") } catch (e: JobCard.Refused) { assertEquals(JobCard.Problem.BILLED, e.problem) }
        assertEquals(3.0, onHand(d, screen)!!, 0.0)

        // The bill voided: the card is open again, the part back, the advance still his.
        assertTrue(d.voidSale(sale, "wrong part"))
        assertFalse(d.observeJobs().first().single().isBilled)
        assertEquals(4.0, onHand(d, screen)!!, 0.0)
        assertEquals(-500.0, balance(d, him), 0.0)
        val second = CounterDraft().apply { load(d.saleWithLines(id)!!, productOf = { screen }, jobAdvance = d.jobAdvance(id)); payRestInCash() }
        Counter.post(d, second)
        assertEquals(0.0, balance(d, him), 0.0)
    }

    @Test
    fun `a card is corrected in place, keeps its customer while his advance stands, and takes one advance`() = book { db ->
        val d = db.khataDao()
        val screen = d.make("Screen A15", 1_600.0)
        val id = job(d, screen)
        val was = d.saleItems(id)
        val open = JobDraft.of(d, id, listOf(screen), emptyMap())!!
        assertTrue(open.customerFixed)
        open.ticket.lines.first { it.name == "Labour" }.rate = "600"
        open.ticket.addFree("Glue")          // its price is not known yet
        assertNull(open.problem)
        open.save(d)
        val now = d.saleItems(id)
        assertEquals("the same rows, one added", was.map { it.uid }, now.take(2).map { it.uid })
        assertEquals(listOf(1_600.0, 600.0, 0.0), now.map { it.rate })
        assertEquals("one advance, once", 500.0, d.jobAdvance(id), 0.0)
        assertEquals(1, d.allEntriesForBackup().size)
        val more = JobDraft.of(d, id, listOf(screen), emptyMap())!!.apply { advance = "100" }
        try { more.save(d); fail("a second advance") } catch (e: JobCard.Refused) { assertEquals(JobCard.Problem.BAD_ADVANCE, e.problem) }
        // Another man's name cannot be put over the one whose money it is.
        val other = d.insertParty(Party(name = "Hamid"))
        d.saveJob(d.getSale(id)!!.copy(partyId = other, customerName = "Hamid"), d.saleItems(id))
        assertEquals("Bilal", d.getSale(id)!!.customerName)
        // At the counter the open price is asked for, never given away.
        val till = CounterDraft().apply { load(d.saleWithLines(id)!!, productOf = { screen }) }
        assertEquals(SaleMath.Problem.RATE_MISSING, till.problem)
    }

    @Test
    fun `parked again from the counter a job stays a job, and removed it leaves the money where it was`() = book { db ->
        val d = db.khataDao()
        val screen = d.make("Screen A15", 1_600.0)
        val id = job(d, screen)
        val till = CounterDraft().apply { load(d.saleWithLines(id)!!, productOf = { screen }) }
        till.lines.first { it.name == "Labour" }.rate = "900"
        assertEquals(id, Counter.hold(d, till))
        assertTrue(d.heldSalesOnce().isEmpty())
        assertEquals(2_500.0, d.observeJobs().first().single().total, 0.0)
        assertFalse("a held ticket's Remove does not take a card", d.dropHeldSaleAudited(id))
        d.saveJob(d.getSale(id)!!.copy(jobState = JobCard.READY), d.saleItems(id))
        assertEquals("the step is in Who did what", "J-000001 ready", d.latestAudit(1).single { it.action == AuditAction.JOB_STATE }.detail)
        d.deleteJob(id)
        assertTrue(d.observeJobs().first().isEmpty())
        assertEquals(-500.0, balance(d, d.getSale(id)!!.partyId!!), 0.0)
        assertEquals("the next card has the next number", "J-000002", d.getSale(job(d, screen, name = "Bilal"))!!.saleNumber)
        assertEquals("the same man, by his phone", 1, d.allPartiesForBackup().size)
    }

    @Test
    fun `a card with no advance makes nobody a customer, and one with nothing written is refused`() = book { db ->
        val d = db.khataDao()
        val screen = d.make("Screen A15", 1_600.0)
        val id = job(d, screen, advance = 0.0, name = "Waqas")
        assertNull(d.getSale(id)!!.partyId); assertTrue(d.allPartiesForBackup().isEmpty())
        fun why(j: JobDraft) = j.problem
        assertEquals(JobCard.Problem.NO_ITEM, why(JobDraft()))
        assertEquals(JobCard.Problem.NO_CUSTOMER, why(JobDraft().apply { item = "Fan" }))
        try { d.saveJob(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, jobItem = " "), emptyList()); fail() } catch (e: JobCard.Refused) { assertEquals(JobCard.Problem.NO_ITEM, e.problem) }
        try { d.saveJob(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, jobItem = "Fan", customerName = "Waqas"), emptyList(), advance = -5.0); fail() } catch (e: JobCard.Refused) { assertEquals(JobCard.Problem.BAD_ADVANCE, e.problem) }
    }

    // ---- 3 serial numbers

    @Test
    fun `a piece is found by its number, is not sold twice, and comes back by its number`() = book { db ->
        val d = db.khataDao()
        val phone = d.make("Phone X", 30_000.0, more = { it.copy(warrantyMonths = 12) })
        val him = d.insertParty(Party(name = "Bilal", phone = "0300 0000001"))
        val soldAt = Calendar.getInstance().apply { clear(); set(2026, 11, 24, 15, 0) }.timeInMillis
        val id = sell(d, soldAt) { setParty(him, "Bilal"); add(phone, qty = 2.0).serials = "35-1111 000001\n۳۵۱۱۱۱۰۰۰۰۰۲" }
        assertEquals("351111000001\n351111000002", d.saleItems(id).single().serials)
        val found = Serials.find(d, "0002").single()
        assertEquals("Bilal", found.customer); assertEquals(20271224, found.warrantyTill)
        assertEquals(true, found.covered(20271224)); assertEquals(false, found.covered(20271225))
        assertTrue("three characters find nobody", Serials.find(d, "002").isEmpty())

        val twice = CounterDraft().apply { add(phone).serials = "351111000002"; payRestInCash() }
        try { Counter.post(d, twice); fail("one piece sold twice") } catch (e: Serials.AlreadySold) { assertEquals(id, e.piece.saleId) }
        assertEquals("nothing was written", 1, d.countedSalesBetween(0, Long.MAX_VALUE).size)

        // One of the two came back: which one must be said, and it must be his.
        val line = d.saleItems(id).single()
        suspend fun back(serials: String?, qty: Double = 1.0) = d.postReturn(SaleReturn(saleId = id, partyId = him, total = 0.0, reason = "fault"),
            listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, itemName = "", quantity = qty, rate = 0.0, serials = serials)))
        try { back("351111000009"); fail("not his") } catch (e: ReturnMath.Refused) { assertEquals(ReturnMath.Problem.BAD_SERIAL, e.problem) }
        val r = back("351111000002")
        assertTrue(Serials.find(d, "351111000002").single().isBack); assertFalse(Serials.find(d, "351111000001").single().isBack)
        // Back on the shelf it is sold again without a question; the one still out is not.
        val again = sell(d) { add(phone).serials = "351111000002"; payRestInCash() }
        assertEquals(listOf(again, id), Serials.find(d, "351111000002").map { it.saleId })
        // The rest of the line, with no number said, is the one number left.
        back(null)
        assertTrue(Serials.find(d, "351111000001").single().isBack)
        // A voided return and a voided sale undo what they said.
        assertTrue(d.voidSale(again, "wrong"))
        assertTrue(d.voidReturn(r, "wrong"))
        assertFalse(Serials.find(d, "351111000002").single().isBack)
    }

    @Test
    fun `numbers beyond the pieces and one number twice are refused in the book, and split batches keep each its own`() = book { db ->
        val d = db.khataDao()
        val battery = d.make("Battery", 9_000.0)
        val soon = System.currentTimeMillis() + 40L * 86_400_000
        d.stock(battery, 1.0, 7_000.0, "B-1", soon); d.stock(battery, 5.0, 7_000.0, "B-2", soon + 86_400_000)
        val t = CounterDraft().apply { add(battery, qty = 1.0).serials = "AA11\nAA22"; payRestInCash() }
        assertEquals(SaleMath.Problem.SERIALS_OVER, t.problem)
        try { Counter.post(d, t); fail() } catch (e: SaleMath.Refused) { assertEquals(SaleMath.Problem.SERIALS_OVER, e.problem) }
        val u = CounterDraft().apply { add(battery).serials = "AA11"; addFree("Other").apply { rate = "5"; serials = "aa-11" }; payRestInCash() }
        assertEquals(SaleMath.Problem.SERIAL_TWICE, u.problem)
        try { Counter.post(d, u); fail() } catch (e: SaleMath.Refused) { assertEquals(SaleMath.Problem.SERIAL_TWICE, e.problem) }
        val id = sell(d) { add(battery, qty = 3.0).serials = "AA11, AA22, AA33"; payRestInCash() }
        assertEquals(listOf("AA11", "AA22\nAA33"), d.saleItems(id).map { it.serials })
        assertEquals(listOf(1.0, 2.0), d.saleItems(id).map { it.quantity })
        // The owner's word that a piece was bought back lets it go again.
        val bought = CounterDraft().apply { add(battery).serials = "AA22"; soldAgain = setOf("AA22"); payRestInCash() }
        Counter.post(d, bought)
        assertEquals(2, Serials.find(d, "AA22").size)
    }

    // ---- 4 price lists

    @Test
    fun `each customer is charged his own list, a price not set is the ordinary one, and a carton is never dearer`() = book { db ->
        val d = db.khataDao()
        val soap = d.make("Soap", 100.0, more = { it.copy(creditPrice = 110.0, wholesalePrice = 90.0, dealerPrice = 80.0, packUnit = "carton", packSize = 12.0, packPrice = 1_050.0) })
        val rope = d.make("Rope", 50.0, more = { it.copy(creditPrice = 55.0) })
        val dealer = d.insertParty(Party(name = "Hamid", priceTier = PriceTier.DEALER))
        assertEquals(PriceTier.DEALER, d.partiesWithBalanceOnce().single().priceTier)
        val t = CounterDraft()
        val a = t.add(soap); val b = t.add(rope)
        assertEquals(listOf("100", "50"), listOf(a.rate, b.rate))
        t.setParty(dealer, "Hamid", PriceTier.DEALER)
        assertEquals(listOf("80", "55"), listOf(a.rate, b.rate))
        assertTrue("his own price is no price change", t.repriced.isEmpty())
        a.switchUnit(t.unitRate(soap), t.tier)
        assertEquals("12 x 80, under the carton's 1,050", "960", a.rate)
        assertTrue(t.repriced.isEmpty())
        t.setParty(dealer, "Hamid", PriceTier.WHOLESALE)
        assertEquals("12 x 90 = 1,080 is over the carton's own 1,050", "1050", a.rate)
        t.setParty(null, null)
        assertEquals(listOf("1050", "50"), listOf(a.rate, b.rate))
        // Kept through a rebuilt screen.
        t.setParty(dealer, "Hamid", PriceTier.DEALER)
        val back = CounterDraft().apply { assertTrue(restore(t.snapshot())); relink(listOf(soap, rope), emptyMap()) }
        assertEquals(PriceTier.DEALER, back.tier); assertTrue(back.repriced.isEmpty())
    }

    @Test
    fun `a ticket kept by the released version still comes back, and a part on a card is taxed as on its bill`() = book { db ->
        val t = CounterDraft()
        val old = listOf("counter1", "7", "Bilal", "", "10", "", "note", "false", "", "0.0", "1", "3", "Soap", "2", "piece", "100", "", "", "", "false", "false", "", "cash", "50", "")
        assertTrue(t.restore(old))
        assertEquals(listOf("Soap", "2", "100"), t.lines.single().let { listOf(it.name, it.qty, it.rate) })
        assertEquals(50.0, t.paid, 0.0); assertEquals("10", t.discount); assertNull(t.tier); assertNull(t.jobNumber)
        // A price that holds its tax: 118 stays 118 on the card and on the bill.
        val d = db.khataDao()
        val glass = d.make("Glass", 118.0, more = { it.copy(taxRate = 18.0) })
        val id = JobDraft().apply { pricesIncludeTax = true; item = "Phone"; name = "Bilal"; ticket.add(glass) }.save(d)
        assertEquals(118.0, d.observeJobs().first().single().total, 0.0)
        val bill = Counter.post(d, CounterDraft().apply { load(d.saleWithLines(id)!!, productOf = { glass }); payRestInCash() })
        assertEquals(118.0, d.getSale(bill)!!.grandTotal, 0.0)
    }

    // ---- 5 sizes and colours

    @Test
    fun `sizes and colours are made at once, each with its own stock`() = book { db ->
        val d = db.khataDao()
        val shirt = d.make("Shirt", 900.0, more = { it.copy(barcode = "123456", wholesalePrice = 800.0) })
        val labels = VariantMaker.labels(VariantMaker.words("S, M,  s"), VariantMaker.words("Red، Blue"))
        assertEquals(listOf("S Red", "S Blue", "M Red", "M Blue"), labels)
        assertEquals(4 to emptyList<String>(), d.addVariants(shirt.id, labels))
        assertEquals("again, only the new one", 1 to labels.map { "Shirt $it" }, d.addVariants(shirt.id, labels + "L Red"))
        val all = d.productsOnce().associateBy { it.name }
        val red = all.getValue("Shirt M Red"); val blue = all.getValue("Shirt M Blue")
        assertEquals(shirt.id, red.parentId); assertEquals(900.0, red.salePrice!!, 0.0); assertEquals(800.0, red.wholesalePrice!!, 0.0); assertNull(red.barcode)
        d.stock(red, 5.0, 500.0); d.stock(blue, 7.0, 500.0)
        val id = sell(d) { add(red, qty = 2.0); payRestInCash() }
        assertEquals(3.0, onHand(d, red)!!, 0.0); assertEquals(7.0, onHand(d, blue)!!, 0.0)
        assertTrue(d.voidSale(id, "size")); assertEquals(5.0, onHand(d, red)!!, 0.0)
        // A size of a size hangs under the main item.
        d.addVariants(red.id, listOf("XL Red"))
        assertEquals(shirt.id, d.productsOnce().single { it.name == "Shirt XL Red" }.parentId)
    }

    // ---- 6 commission

    @Test
    fun `commission follows the bill - a return takes its share, a void all of it, a new percent moves no old sale`() = book { db ->
        val d = db.khataDao()
        val soap = d.make("Soap", 100.0)
        val ali = d.saveStaffIfNameFree(Staff(name = "Imran", monthlySalary = 30_000.0, commissionPercent = 2.0))!!
        val idle = d.saveStaffIfNameFree(Staff(name = "Saleem", monthlySalary = 20_000.0))!!
        val month = Payroll.monthRange(System.currentTimeMillis())
        suspend fun earned() = Commission.between(d, month.first, month.second)
        val a = sell(d) { add(soap, qty = 12.0); discount = "100"; taxPercent = "18"; soldBy = ali; payRestInCash() }
        assertEquals("2% of 1,100, not of the tax", 22.0, earned().getValue(ali), 0.0)
        sell(d) { add(soap); soldBy = idle; payRestInCash() }; sell(d) { add(soap); payRestInCash() }
        assertEquals("no percent, no commission", setOf(ali), earned().keys)
        val row = d.staffById(ali)!!
        assertTrue(d.editStaff(row, row.copy(commissionPercent = 5.0)))
        assertEquals(22.0, earned().getValue(ali), 0.0)
        // Brought back in three parts: nothing is left of it, not a stray coin.
        val line = d.saleItems(a).single()
        for (q in listOf(5.0, 4.0, 3.0)) {
            val part = d.postReturn(SaleReturn(saleId = a, total = 0.0, refundMethod = PaymentMethod.CASH,
                refundAmount = ReturnMath.totalFor(listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, itemName = "Soap", quantity = q, rate = ReturnMath.paidRate(d.getSale(a)!!, line))), d.getSale(a),
                    mapOf(line.id to ReturnedLines.soldLeft(12.0, d.returnedOfSale(a).sumOf { it.qty })), d.returnedTotalOfSale(a)), reason = "extra"),
                listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, itemName = "Soap", quantity = q, rate = 0.0)))
            assertTrue(part > 0)
        }
        assertEquals(0.0, earned().getValue(ali), 0.0)
        val b = sell(d) { add(soap, qty = 10.0); soldBy = ali; payRestInCash() }
        assertEquals("5% of 1,000 now", 50.0, earned().getValue(ali), 0.0)
        val m = Payroll.month(30_000.0, 30, emptyList(), emptyList(), earned()[ali] ?: 0.0)
        assertEquals(30_050.0, m.due, 0.0)
        assertTrue(d.voidSale(b, "wrong"))
        assertEquals(0.0, earned().getValue(ali), 0.0)
        assertNotNull(StaffTrail.read(StaffTrail.edited(row, row.copy(commissionPercent = 5.0))!!)!!.commission)
    }

    // ---- which shop sees what

    @Test
    fun `a tool shows to the trades it suits, to a book that uses it, and the owner's switch wins`() = book { db ->
        val d = db.khataDao()
        assertTrue("a kiryana's screens stay as they are", ShopTools.of(d, "KIRYANA").isEmpty() && ShopTools.of(d, null).isEmpty() && ShopTools.of(d, "AGRI").isEmpty())
        assertEquals(setOf(ShopTool.SERVICES, ShopTool.JOBS, ShopTool.SERIALS, ShopTool.TIERS), ShopTools.of(d, "MOBILE"))
        d.make("Hair cut", 300.0, more = { it.copy(isService = true) })
        assertEquals(setOf(ShopTool.SERVICES), ShopTools.of(d, "KIRYANA"))
        ShopTools.set(d, ShopTool.SERVICES, false); ShopTools.set(d, ShopTool.COMMISSION, true)
        assertEquals(setOf(ShopTool.COMMISSION), ShopTools.of(d, "KIRYANA"))
        assertEquals(setOf(ShopTool.COMMISSION), ShopTools.of(d, "SALON"))
    }

    // ---- everything travels

    private suspend fun fill(d: KhataDao) {
        val piece = d.make("Phone X", 30_000.0, more = { it.copy(warrantyMonths = 12, wholesalePrice = 29_000.0, dealerPrice = 28_000.0) })
        d.make("Software", 500.0, more = { it.copy(isService = true) })
        val worker = d.saveStaffIfNameFree(Staff(name = "Imran", monthlySalary = 30_000.0, commissionPercent = 2.5))!!
        d.insertParty(Party(name = "Hamid", priceTier = PriceTier.WHOLESALE))
        val sale = sell(d) { add(piece).serials = "351111000001"; soldBy = worker; payRestInCash() }
        val line = d.saleItems(sale).single()
        d.postReturn(SaleReturn(saleId = sale, total = 0.0, refundMethod = PaymentMethod.CASH, refundAmount = 30_000.0, reason = "fault"),
            listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, itemName = "", quantity = 1.0, rate = 0.0)))
        JobDraft().apply { item = "Samsung A15"; fault = "Glass"; name = "Bilal"; phone = "0300 0000001"; due = 20270115; advance = "500"; ticket.addFree("Labour").rate = "900"; ticket.soldBy = worker }.save(d)
    }

    private suspend fun seen(d: KhataDao): String = listOf(
        d.allProductsForBackup().map { listOf(it.name, it.isService, it.wholesalePrice, it.dealerPrice, it.warrantyMonths) },
        d.allPartiesForBackup().map { it.name to it.priceTier }.sortedBy { it.first }, d.allStaffForBackup().map { it.name to it.commissionPercent },
        d.allSalesForBackup().map { s -> listOf(s.saleNumber, s.soldBy?.let { d.staffById(it)?.name }, s.commissionPercent, s.jobState, s.jobItem, s.jobFault, s.jobPhone, s.jobDue, s.jobAdvanceId?.let { d.getEntry(it)?.amount }) to
            d.saleItems(s.id).map { listOf(it.itemName, it.serials, it.warrantyTill) } }.sortedBy { it.toString() },
        d.allReturnItemsForBackup().map { it.serials }, d.observeJobs().first().map { listOf(it.number, it.advance, it.total) }
    ).joinToString("\n")

    @Test
    fun `a backup carries every new field, and an older file and an older app are no worse for them`() {
        lateinit var text: String; lateinit var was: String
        book { db -> fill(db.khataDao()); was = seen(db.khataDao()); text = StringWriter().also { BackupCodec.exportTo(db.khataDao(), "Shop", JSONObject(), it) }.toString() }
        assertEquals("an older app must still take the file", 21, JSONObject(text).getInt("version"))
        book { db ->
            val (r, data) = BackupCodec.parseText(text)
            assertTrue("$r", r is BackupCodec.ImportResult.Ok)
            BackupCodec.restoreLedger(db.khataDao(), data!!)
            assertEquals(was, seen(db.khataDao()))
        }
        // The same file as a version that never heard of them wrote it.
        val old = JSONObject(text).apply {
            for ((table, cols) in mapOf("products" to listOf("isService", "wholesalePrice", "dealerPrice", "warrantyMonths"), "parties" to listOf("priceTier"), "staff" to listOf("commissionPercent"),
                "sales" to listOf("soldBy", "commissionPercent", "jobState", "jobItem", "jobFault", "jobPhone", "jobDue", "jobAdvanceId"), "saleItems" to listOf("serials", "warrantyTill"), "saleReturnItems" to listOf("serials")))
                optJSONArray(table)?.let { a -> for (i in 0 until a.length()) for (c in cols) a.getJSONObject(i).remove(c) }
            remove(BackupSum.FLAG); remove(BackupSum.KEY)
        }.toString()
        book { db ->
            val (r, data) = BackupCodec.parseText(old)
            assertTrue("$r", r is BackupCodec.ImportResult.Ok)
            BackupCodec.restoreLedger(db.khataDao(), data!!)
            val d = db.khataDao()
            assertTrue(d.allProductsForBackup().none { it.isService || it.warrantyMonths != null } && d.observeJobs().first().isEmpty())
            assertEquals("the card is an ordinary held ticket to it", 1, d.heldSalesOnce().size)
        }
    }

    @Test
    fun `a helper's copy says nothing of what a worker earns`() = book { db ->
        fill(db.khataDao())
        val text = StringWriter().also { BackupCodec.exportTo(db.khataDao(), "Shop", JSONObject(), it, secrets = false) }.toString()
        assertFalse("\"commissionPercent\":2.5" in text.replace(" ", ""))
    }

    @Test
    fun `live sync carries them, and one job billed on two devices is the owner's to settle`() = book { a -> book { b ->
        val me = LiveSync.enable(a.syncSql(), install = "i1", name = "Phone")
        val pc = LiveSync.enable(b.syncSql(), install = "i2", name = "PC", adopt = me.book to me.key)
        LiveSync.putPeer(b.syncSql(), me.device, name = "Phone", sent = 0, recv = 0); LiveSync.putPeer(a.syncSql(), pc.device, name = "PC", sent = 0, recv = 0)
        fill(a.khataDao())
        assertTrue(LiveSync.applyFrom(b.syncSql(), LiveSync.export(a.syncSql(), 0), theirAck = 0) is LiveSync.Applied.Done)
        assertEquals(seen(a.khataDao()), seen(b.khataDao()))
        assertEquals(LiveSync.fingerprint(a.syncSql()), LiveSync.fingerprint(b.syncSql()))
        for (db in listOf(a, b)) {
            val d = db.khataDao(); val id = d.observeJobs().first().single().id
            Counter.post(d, CounterDraft().apply { load(d.saleWithLines(id)!!); payRestInCash() })
        }
        val seenThere = LiveSync.lastSeq(b.syncSql())
        LiveSync.applyFrom(b.syncSql(), LiveSync.export(a.syncSql(), 0), theirAck = 0)
        assertTrue("$seenThere: both bills stand and the owner is told", LiveSync.conflicts(b.syncSql()).isNotEmpty())
    } }
}
