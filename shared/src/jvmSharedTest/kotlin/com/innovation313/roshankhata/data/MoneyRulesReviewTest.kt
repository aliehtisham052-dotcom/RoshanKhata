package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The review of money and reports (23 Dec 2026), rule by rule, BC-3050 to BC-3069. Every figure is worked out by hand; names are invented. */
class MoneyRulesReviewTest {

    @After fun rupees() { Currency.symbol = Currency.DEFAULT }

    private fun product(id: Long, name: String, barcode: String? = null, price: Double? = null, pack: Double? = null) = Product(
        id = id, name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name), defaultUnit = "kg",
        barcode = barcode, salePrice = price, packUnit = pack?.let { "carton" }, packSize = pack
    )

    @Test fun `BC-3051 the pad's equals never turns a minus into a plus`() {
        assertEquals("27628", Calc.equalsText("7926\u221235554"))
        assertNull("a refused figure stays refused", Calc.equalsText("-500"))
        assertNull(Calc.equalsText("\u2212500"))
        assertEquals("-0.4", Calc.equalsText("-0.40", signed = true))
        assertEquals("-0.4", Calc.equalsText("0.60\u22121", signed = true))
        assertEquals("300", Calc.equalsText("-500+800"))
        assertNull(Calc.equalsText("5+"))
    }

    @Test fun `BC-3052 points never come to more than the ticket`() {
        val r = LoyaltyRule(1.0, 3.0)
        assertEquals(66.66, r.maxSpend(1_000.0, 200.0), 0.0)
        assertEquals(199.98, r.value(r.maxSpend(1_000.0, 200.0)), 0.0)
        assertEquals("a whole division is not cut", 3.0, LoyaltyRule(1.0, 0.1).maxSpend(50.0, 0.3), 0.0)
        assertEquals("no more than he has", 5.0, r.maxSpend(5.0, 200.0), 0.0)
        for (value in listOf(0.3, 0.7, 1.0, 1.5, 3.0, 7.0, 9.99)) for (amount in 1..400) {
            val rule = LoyaltyRule(1.0, value)
            assertTrue("$value on $amount", rule.value(rule.maxSpend(1e6, amount.toDouble())) <= amount)
        }
        Currency.symbol = "Rp"
        assertEquals(169.0, LoyaltyRule(1.0, 100.0).maxSpend(1_000.0, 16_950.0), 0.0)
    }

    @Test fun `BC-3052 a ticket paid with points can be posted`() {
        val d = CounterDraft()
        d.loyalty = LoyaltyRule(1.0, 3.0)
        d.setParty(9, "Demo Buyer")
        d.pointsBalance = 5_000.0
        d.add(product(1, "Demo Rice", price = 200.0))
        d.usePoints(true)
        assertTrue("what postSale asks", d.pointsValue <= d.totals.discount + Money.halfCoin)
        assertEquals(0.02, d.totals.grandTotal, 0.0001)
    }

    @Test fun `BC-3053 a price label comes to its price`() {
        val rule = ScaleCode.Rule("21", price = true, decimals = 2)
        val p = listOf(product(1, "Demo Mango", barcode = "00042"))
        fun label(value: Int): String {
            val body = "2100042" + "%05d".format(java.util.Locale.ENGLISH, value)
            val sum = body.mapIndexed { i, ch -> (ch - '0') * if (i % 2 == 0) 1 else 3 }.sum()
            return body + (10 - sum % 10) % 10
        }
        val random = java.util.Random(39)
        repeat(4_000) {
            val value = 1 + random.nextInt(99_999); val shelf = (100 + random.nextInt(200_000)) / 100.0
            val line = ScaleCode.line(label(value), rule, p) { shelf }!!
            assertEquals("$value at $shelf", value / 100.0, SaleMath.lineTotal(line.quantity, line.rate), 0.0)
        }
        // The reader's own figures: 1,250 at 333 a kilo.
        val whole = ScaleCode.line(label(1_250), rule.copy(decimals = 0), p) { 333.0 }!!
        assertEquals(3.754, whole.quantity, 0.0)
        assertEquals(1_250.0, SaleMath.lineTotal(whole.quantity, whole.rate), 0.0)
        Currency.symbol = "KWD"
        val dinar = ScaleCode.line(label(1_257), rule.copy(decimals = 3), p) { 0.7 }!!
        assertEquals(1.257, SaleMath.lineTotal(dinar.quantity, dinar.rate), 0.0)
    }

    // A sale as an older version saved it, goods on the entry itself: copied on, since no code may make a new one so.
    private fun entry(amount: Double, qty: Double? = null, name: String? = "Demo Feed") = LedgerEntry(id = 3, partyId = 1, amount = amount, isGiven = true, entryNumber = "").copy(quantity = qty, unit = "kg", itemName = name)
    private fun item(q: Double, rate: Double?, bonus: Boolean = false) = EntryItem(entryId = 3, itemName = "Demo Feed", quantity = q, unit = "kg", rate = rate, isBonus = bonus)

    @Test fun `BC-3054 an invoice from a khata sale comes to the sale`() {
        val e = entry(10_000.0, 300.0)
        assertEquals(10_000.0, InvoiceMath.subtotalOf(EntryInvoice.rows(e, emptyList())), 0.0)
        fun made(sale: LedgerEntry, items: List<EntryItem>): Pair<Invoice, InvoiceTotals> {
            val rows = EntryInvoice.rows(sale, items)
            val inv = EntryInvoice.agreed(Invoice(customerName = "Demo Buyer"), sale, items, rows, "Rounding")
            return inv to inv.totals(rows)
        }
        val (cut, t) = made(entry(900.0), listOf(item(2.0, 500.0)))
        assertEquals(100.0, cut.discountAmount!!, 0.0); assertEquals(1_000.0, t.subtotal, 0.0); assertEquals(900.0, t.grandTotal, 0.0)
        val (more, m) = made(entry(1_010.0), listOf(item(2.0, 500.0)))
        assertEquals("Rounding", more.additionalChargeLabel); assertEquals(1_010.0, m.grandTotal, 0.0)
        val (same, _) = made(entry(1_000.0), listOf(item(2.0, 500.0), item(1.0, null, bonus = true)))
        assertNull(same.discountAmount); assertNull(same.additionalChargeAmount)
        // Two lines with no rate: the rest is their price, for the owner to write, not a charge beside it.
        val (open, _) = made(entry(1_500.0), listOf(item(2.0, 500.0), item(1.0, null), item(3.0, null)))
        assertNull(open.additionalChargeAmount)
    }

    @Test fun `BC-3055 a quantity keeps its grams`() {
        assertEquals("0.125 kg", Format.qty(0.125, "kg").filter { it.code < 0x2000 })
        assertEquals("2.50", Format.qty(2.5, null))
        assertEquals("2", Format.qty(2.0, null))
        assertEquals("1,234.57", Format.qty(1234.57, null))
        assertEquals("0.333", Format.qty(1.0 / 3.0, null))
        assertEquals("0.0004", Format.qty(0.0004, null))
        assertEquals("a dust is nothing", "0.00", Format.qty(5e-17, null))
        assertTrue(Format.goods("Demo Seed", 0.125, "kg")!!.startsWith("0.125"))
    }

    @Test fun `BC-3056 no net where a cost is not known`() {
        fun sale(rate: Double, cost: Double?) = SoldLine(1, 1_000L, null, null, null, 1L, "Demo Bag", null, 1.0, "bag", rate, 0.0, cost)
        val known = sale(300.0, 200.0); val open = sale(700.0, null)
        val part = Profit.compute(emptyList(), emptyList(), emptyMap(), 1_000.0, 40_000.0, tickets = listOf(known, open))
        assertEquals(100.0, part.grossProfit, 0.0); assertNull(part.netOrNull)
        val all = Profit.compute(emptyList(), emptyList(), emptyMap(), 300.0, 30.0, tickets = listOf(known))
        assertEquals(70.0, all.netOrNull!!, 0.0)
        assertNull("a shared text says a dash, not Cost: 0", SalesReport(0, 1, listOf(open), 0.0, 0.0, emptyList()).costOrNull)
        assertEquals(200.0, SalesReport(0, 1, listOf(known, open), 0.0, 0.0, emptyList()).costOrNull!!, 0.0)
    }

    @Test fun `BC-3057 the printed lines make the printed sum`() {
        fun row(q: Double, r: Double) = InvoiceItem(invoiceId = 0, itemName = "Demo", quantity = q, rate = r)
        assertEquals(25.03, row(2.5, 10.01).lineTotal, 0.0)
        val two = listOf(row(1.5, 33.33), row(1.5, 33.33))
        assertEquals(two.sumOf { it.lineTotal }, InvoiceMath.subtotalOf(two), 0.0001)
        assertEquals(100.0, InvoiceMath.subtotalOf(two), 0.0)
        val t = InvoiceMath.totals(listOf(row(1.0, 1_000.0)), null, null, 10.0 / 3.0, 100.0 / 3.0, 1_000.0 / 3.0)
        assertEquals(333.33, t.discountAmount, 0.0); assertEquals(3.33, t.additionalCharge, 0.0); assertEquals(33.33, t.received, 0.0)
        assertEquals(t.grandTotal, 1_000.0 - t.discountAmount + t.additionalCharge, 0.0001)
        assertEquals(100.0, ReceiveMath.total(listOf(ReceiveMath.Line("A", "1.5", "33.33"), ReceiveMath.Line("B", "1.5", "33.33"))), 0.0)
        assertEquals("the cashbook's nothing", Format.money(0.0), Format.signedTotal(0.10 + 0.20 - 0.30))
        assertEquals(0.0, ReturnedLines.soldLeft(0.3, 0.1 + 0.2), 0.0)
        Currency.symbol = "Rp"
        val s = Scheme(name = "Demo", startDate = 0, endDate = 9, measure = SchemeMath.BY_QTY, unit = "kg", rewardKind = SchemeMath.AMOUNT, target1 = 10.0, reward1 = 1.0)
        assertEquals(2.5, SchemeMath.progress(s, 7.5).toNext!!, 0.0)
    }

    @Test fun `BC-3062 the ticket keeps what it was`() {
        val stored = product(1, "Demo Oil", barcode = "\u06f1\u06f2\u06f3\u06f4\u06f5\u06f6\u06f7\u06f8", price = 90.0)
        assertEquals(1L, CounterDraft.byCode(listOf(stored), "12345678")!!.id)
        assertNull(CounterDraft.byCode(listOf(stored), "Demo"))
        val mango = product(2, "Demo Mango", barcode = "00042", price = 300.0)
        val d = CounterDraft()
        d.addWeighed(ScaleCode.Line(mango, 1.254, 300.0))
        val kept = SaleWithLines(Sale(id = 5, subtotal = 376.2, grandTotal = 376.2, paidTotal = 0.0, status = SaleStatus.HELD), d.toItems(), emptyList())
        val again = CounterDraft()
        again.load(kept, productOf = { mango })
        assertTrue(again.lines.single().weighed)
        again.add(mango)
        assertEquals("a piece is a line of its own", 2, again.lines.size)
        assertTrue("and no price was changed", again.repriced.isEmpty())
        // A corrected ticket comes back rounded or not, as it was.
        fun done(total: Double, off: Double) = SaleWithLines(Sale(id = 6, subtotal = 376.2, grandTotal = total, roundOff = off, paidTotal = total, status = SaleStatus.VOID), d.toItems(), emptyList())
        again.reRing(done(376.0, -0.2)); assertTrue(again.roundToWhole)
        again.reRing(done(376.2, 0.0)); assertFalse(again.roundToWhole)
        // Two cartons of 12 and 3 bottles are 27 on the tile.
        val box = product(3, "Demo Jam", price = 10.0, pack = 12.0)
        val t = CounterDraft(); t.add(box, qty = 2.0).switchUnit(10.0); t.add(box, qty = 3.0)
        assertEquals(27.0, t.lines.sumOf { it.baseQty }, 0.0)
    }

    @Test fun `BC-3063 a tax below nought is refused`() {
        val d = CounterDraft(); d.add(product(1, "Demo Rice", price = 200.0))
        d.taxPercent = "-17"; assertEquals(SaleMath.Problem.BAD_TAX, d.problem)
        d.taxPercent = "17"; assertTrue(d.problem != SaleMath.Problem.BAD_TAX)
    }

    @Test fun `BC-3064 a plan with no next day leaves his promised day`() {
        val harvest = listOf(CashFlow.Harvest(1, "Demo Buyer", 500L, 8_000.0))
        fun items(plan: CashFlow.Plan) = CashFlow.items(listOf(plan), emptyList(), harvest, emptyList(), emptyMap()).first
        assertEquals(CashFlow.Kind.HARVEST, items(CashFlow.Plan(1, "Demo Buyer", 8_000.0, 1_000.0, null)).single().kind)
        assertEquals("the plan's own day still wins", CashFlow.Kind.PLAN, items(CashFlow.Plan(1, "Demo Buyer", 8_000.0, 1_000.0, 400L)).single().kind)
    }

    @Test fun `BC-3065 a debt's age is counted by the calendar`() {
        fun at(month: Int, day: Int, hour: Int) = java.util.Calendar.getInstance().apply { clear(); set(2026, month, day, hour, 0) }.timeInMillis
        val now = at(11, 6, 10)
        assertEquals("31 days", 1, Aging.bucketOf(at(10, 5, 20), now))
        assertEquals("30 days", 0, Aging.bucketOf(at(10, 6, 1), now))
        assertEquals("dated ahead", 0, Aging.bucketOf(at(11, 9, 1), now))
    }

    @Test fun `BC-3066 two levels of one target are one too many`() {
        assertEquals(1, SchemeMath.sameTarget(listOf(200.0, 200.0)))
        assertEquals(2, SchemeMath.sameTarget(listOf(100.0, 200.0, 100.0)))
        assertNull(SchemeMath.sameTarget(listOf(100.0, 200.0, 300.0)))
    }

    // ---- BC-3070: right in the tree, and a fault put there on purpose would have passed the tests of the day. ----

    @Test fun `BC-3070 a line's own discount is taken off a return once`() {
        val line = SaleItem(id = 1, saleId = 7, itemName = "Demo Bag", quantity = 2.0, unit = "bag", rate = 500.0, discount = 100.0)
        assertEquals(450.0, ReturnMath.paidRate(Sale(id = 7, subtotal = 900.0, grandTotal = 900.0, paidTotal = 900.0), line), 0.0001)
    }

    @Test fun `BC-3070 what is due today is ahead, once, and not overdue`() {
        val today = DayMath.startOfDay(1_795_000_000_000L)
        val o = CashFlow.outlook(listOf(CashFlow.Item(today, 1, "Demo Supplier", 20_000.0, CashFlow.Kind.BILL)), 0, today, 30)
        assertEquals(20_000.0, o.weeks.first().going, 0.0); assertEquals(0, o.overdue.size); assertEquals(1, o.items.size)
    }

    @Test fun `BC-3070 the share of a mixed balance is not rounded`() {
        fun owed(a: Double, b: Double) = Zakat.fromParties(listOf(PartyZakatBalance(1, a, b, 0.0))).let { it.certainReceivables + it.doubtfulReceivables }
        assertEquals(200_000.0, owed(300_000.0, -100_000.0), 0.01)
        Currency.symbol = "Rp"
        assertEquals(400_000.0, owed(1_000_000.0, -600_000.0), 0.5)
    }
}
