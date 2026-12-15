// Plan item 5B, batch B8, domain K (invoices and the other documents): F43 a document's totals, F51 an invoice made from a ticket, F115 a document's total on
// the list against its total on paper, F116 the invoices made over a span (the card), F117 the invoices with money still due, F118 the last invoice, F119 the
// Documents page's counts and this month's invoice money, F120 what was received on a document stepped on to an invoice. NOT RUN where it was written
// (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the figure, so read AnswerFacts.count (INVOICES), invoicesDue, lastInvoice,
// InvoiceMath and observeDocPage first. The two repros of batch B8 (BC-1310 the list's total, BC-1311 the cancelled invoice) run since batch F2 (15 Dec 2026),
// which made InvoiceMath the one rule for a document's total on every list and left a cancelled invoice out of every count and total of invoices.
package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The papers are invented. Today, by hand (invoices, kind INVOICE; the quotation is a document but no invoice):
 *   I1 Ali Traders, 2 bags at 2,500.25 = 5,000.50, 10% off = 500.05, 4,500.45, tax 5% = 225.02 (225.0225 to the paisa), total 4,725.47; 2,000.00 received,
 *      due yesterday: 2,725.47 still due, late;
 *   I2 Bilal Cloth, 3 x 1,000.50 = 3,001.50 and 150.00 freight, total 3,151.50, all of it received, due later: nothing due;
 *   I3 Shazia Stores, 5,000.50, no payment written, a due day: "due, nothing written", never called unpaid;
 *   I4 Hamid Traders, a cash sale of 1,250.75, no due day, nothing written: in no due list;
 * so today there are 4 invoices worth 4,725.47 + 3,151.50 + 5,000.50 + 1,250.75 = 14,128.22. Beside them and in no figure of today: a quotation, an invoice in the
 * bin, one dated a millisecond before today, one dated the first moment of tomorrow, and an old cancelled one (the book holds 7 live invoices in all).
 */
class AnswerFiguresInvoiceTest : AnswerFigureBase() {

    private class Rec(val at: Long, val total: Double, val kind: String, val cancelled: Boolean)

    private class Papers(val dao: KhataDao, val i1: Long, val i2: Long, val i3: Long, val i4: Long, val recs: List<Rec>)

    private data class L(val name: String, val qty: Double, val rate: Double)

    private suspend fun doc(
        dao: KhataDao, name: String, at: Long, lines: List<L>, kind: String = DocKind.INVOICE, phone: String? = null, due: Long? = null, tax: Double? = null,
        discountPercent: Double? = null, discountAmount: Double? = null, chargeLabel: String? = null, charge: Double? = null, received: Double? = null, note: String? = null
    ): Long = dao.saveInvoiceWithItems(
        Invoice(customerName = name, customerPhone = phone, invoiceDate = at, dueDate = due, taxPercent = tax, discountPercent = discountPercent,
            discountAmount = discountAmount, additionalChargeLabel = chargeLabel, additionalChargeAmount = charge, receivedAmount = received, note = note,
            createdAt = at, kind = kind),
        lines.map { InvoiceItem(invoiceId = 0, itemName = it.name, quantity = it.qty, unit = "bag", rate = it.rate) }
    )

    private fun sum(values: List<Double>): Double =
        values.fold(BigDecimal.ZERO) { s, v -> s.add(BigDecimal.valueOf(v)) }.setScale(2, RoundingMode.HALF_UP).toDouble()

    private fun plain(text: String?): String = text.orEmpty().filter { Character.getType(it) != Character.FORMAT.toInt() }

    private fun everything(card: AnswerCard): String = plain(
        (listOfNotNull(card.label, card.figure) + card.lines + card.rows.flatMap { listOf(it.name, it.figure, it.sub) } + card.secrets).joinToString(" | ")
    )

    /** The total on paper: the editor's and the PDF's own arithmetic ([InvoiceMath]). */
    private suspend fun paper(dao: KhataDao, id: Long): InvoiceTotals = dao.getInvoice(id)!!.totals(dao.invoiceItems(id))

    private suspend fun papers(name: String): Papers {
        val dao = book(name)
        val recs = ArrayList<Rec>()
        val i1 = doc(dao, "Ali Traders", now - 5 * hour, listOf(L("Urea", 2.0, 2_500.25)), phone = "0300 0000001", due = dayStart - 12 * hour, tax = 5.0, discountPercent = 10.0, received = 2_000.0)
        recs += Rec(now - 5 * hour, 4_725.47, DocKind.INVOICE, false)
        val i2 = doc(dao, "Bilal Cloth", now - 4 * hour, listOf(L("Seed", 3.0, 1_000.50)), phone = "0300 0000002", due = dayEnd + day, chargeLabel = "Freight", charge = 150.0, received = 3_151.50)
        recs += Rec(now - 4 * hour, 3_151.50, DocKind.INVOICE, false)
        val i3 = doc(dao, "Shazia Stores", now - 3 * hour, listOf(L("Urea", 1.0, 5_000.50)), phone = "0300 0000003", due = dayEnd + day)
        recs += Rec(now - 3 * hour, 5_000.50, DocKind.INVOICE, false)
        val i4 = doc(dao, "Hamid Traders", now - 2 * hour, listOf(L("Pesticide", 1.0, 1_250.75)))
        recs += Rec(now - 2 * hour, 1_250.75, DocKind.INVOICE, false)
        doc(dao, "Ali Traders", now - hour, listOf(L("Urea", 1.0, 9_999.99)), kind = DocKind.QUOTATION)
        recs += Rec(now - hour, 9_999.99, DocKind.QUOTATION, false)
        val binned = doc(dao, "Old Co", now - hour, listOf(L("Urea", 1.0, 7_777.0)))
        assertEquals("an open document is binned", 1, dao.softDeleteInvoice(binned, now))
        doc(dao, "Edge Yesterday", dayStart - 1, listOf(L("Seed", 1.0, 1_234.50)))
        recs += Rec(dayStart - 1, 1_234.50, DocKind.INVOICE, false)
        doc(dao, "Edge Tomorrow", dayEnd, listOf(L("Seed", 1.0, 8_888.0)))
        recs += Rec(dayEnd, 8_888.0, DocKind.INVOICE, false)
        val old = doc(dao, "Noor Seeds", now - 40 * day, listOf(L("Seed", 1.0, 2_000.0)))
        recs += Rec(now - 40 * day, 2_000.0, DocKind.INVOICE, true)
        dao.cancelDocument(old)
        return Papers(dao, i1, i2, i3, i4, recs)
    }

    /** F43: the totals on paper, step by step, by hand. */
    @Test
    fun aDocumentsTotalsAreWorkedOutStepByStepToThePaisa() = blocking {
        val p = papers("invoice-paper")
        val a = paper(p.dao, p.i1)
        assertEquals(5_000.50, a.subtotal, 0.0)
        assertEquals("10% of 5,000.50", 500.05, a.discountAmount, 0.0)
        assertEquals("5% of 4,500.45 is 225.0225", 225.02, a.taxAmount, 0.0)
        assertEquals(4_725.47, a.grandTotal, 0.0)
        assertEquals(2_000.0, a.received, 0.0)
        assertEquals(2_725.47, a.balanceDue, 0.0)
        assertEquals("by hand", 4_725.47, dec("5000.50", "-500.05", "225.02"), 0.0)
        val b = paper(p.dao, p.i2)
        assertEquals("freight is added after tax", 3_151.50, b.grandTotal, 0.0)
        assertEquals("all received: nothing due", 0.0, b.balanceDue, 0.0)
        assertEquals("nothing written: nothing received, the whole total is the balance", 5_000.50, paper(p.dao, p.i3).balanceDue, 0.0)
        // A discount in money beats a percent, never past the subtotal; a percent past 100 cannot make a negative total.
        val over = doc(p.dao, "Over Co", now, listOf(L("Seed", 1.0, 100.0)), discountPercent = 150.0)
        assertEquals(0.0, paper(p.dao, over).grandTotal, 0.0)
        val money = doc(p.dao, "Money Co", now, listOf(L("Seed", 1.0, 100.0)), discountAmount = 30.0, discountPercent = 50.0)
        assertEquals("the money discount is the discount and the percent is ignored", 70.0, paper(p.dao, money).grandTotal, 0.0)
        val big = doc(p.dao, "Big Co", now, listOf(L("Seed", 1.0, 100.0)), discountAmount = 500.0)
        assertEquals(0.0, paper(p.dao, big).grandTotal, 0.0)
    }

    /** F115: the list's total is the paper's, for every document of the book that is not in the repro below (the list and the card read one SQL). */
    @Test
    fun theListShowsTheTotalThePaperHas() = blocking {
        val p = papers("invoice-list")
        val page = p.dao.observeDocPage(null, 50).first()
        assertEquals("the live documents: 4 invoices, the quotation, the two edges and the old cancelled one", 8, page.size)
        for (row in page) {
            assertTrue("${row.invoiceNumber}: the list says ${row.grandTotal}, the paper says ${paper(p.dao, row.id).grandTotal}",
                Money.same(row.grandTotal, paper(p.dao, row.id).grandTotal))
        }
        assertEquals("the same rows, as the page of one kind", 7, p.dao.observeDocPage(DocKind.INVOICE, 50).first().size)
        assertEquals(1, p.dao.observeDocPage(DocKind.QUOTATION, 50).first().size)
        assertEquals("a small window is the newest rows", 3, p.dao.observeDocPage(null, 3).first().size)
    }

    /** F116: the invoices made over a span: how many, what they came to, and the rows; a quotation, a binned one and the two edges are not in today. */
    @Test
    fun theInvoicesCardCountsTheSpansInvoicesAndAddsTheirTotals() = blocking {
        val p = papers("invoice-card")
        val card = ask(p.dao, Hudhud.Ask.Count(Hudhud.Thing.INVOICES))
        assertEquals("I1 to I4", 4.0, num(card.figure), 0.0)
        assertEquals("by hand: 4,725.47 + 3,151.50 + 5,000.50 + 1,250.75", 14_128.22, dec("4725.47", "3151.50", "5000.50", "1250.75"), 0.0)
        assertEquals("the total line", 14_128.22, lineNum(card, 0), 0.0001)
        assertEquals("all the invoices made: the two edges count here, the old cancelled one does not (BC-1311)", 6.0, lineNum(card, 1), 0.0)
        assertEquals(listOf("Hamid Traders", "Shazia Stores", "Bilal Cloth", "Ali Traders"), card.rows.map { it.name })
        assertEquals(listOf(1_250.75, 5_000.50, 3_151.50, 4_725.47), card.rows.map { num(it.figure) })
        // Each row is the document's row on the page and its total on paper.
        val page = p.dao.observeDocPage(DocKind.INVOICE, 50).first()
        for (row in card.rows) {
            val number = row.sub!!.substringBefore(" · ")
            val listed = page.first { it.invoiceNumber == number }
            assertEquals(listed.grandTotal, num(row.figure), 0.0051)
            assertEquals(paper(p.dao, listed.id).grandTotal, num(row.figure), 0.0)
        }
        // Yesterday: the invoice a millisecond before today, and no "all" line (a span was said).
        val yesterday = ask(p.dao, Hudhud.Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.YESTERDAY))
        assertEquals(1.0, num(yesterday.figure), 0.0)
        assertEquals(1_234.50, lineNum(yesterday, 0), 0.0001)
        assertEquals("only the total line", 1, yesterday.lines.size)
        // The month: what the book holds by hand from the same rows, by the one month rule (MonthWindow, D15-19, BC-1302): the month start up
        // to now, so the invoice dated tomorrow is not in it yet (a month-edge invoice falls in when today is the first of the month).
        val inMonth = p.recs.filter { it.kind == DocKind.INVOICE && it.at >= monthEdge(0) && it.at < now + 1 }
        val month = ask(p.dao, Hudhud.Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.THIS_MONTH))
        assertEquals(inMonth.size.toDouble(), num(month.figure), 0.0)
        assertEquals(sum(inMonth.map { it.total }), lineNum(month, 0), 0.0001)
        assertEquals("no invoice at all in a span: said in words, no figure", null, ask(book("invoice-empty"), Hudhud.Ask.Count(Hudhud.Thing.INVOICES)).figure)
    }

    /** F117: an invoice has money due where an amount received is written and is less than the total; a due day with nothing written is counted apart. */
    @Test
    fun theDueCardCountsTheInvoicesWithAnAmountReceivedLessThanTheTotal() = blocking {
        val p = papers("invoice-due")
        val card = ask(p.dao, Hudhud.Ask.Status(Hudhud.StatusOf.INVOICES))
        assertEquals("only I1: I2 is paid in full, I3 has nothing written, I4 has no due day, the quotation and the cancelled one are no invoice to chase", 1.0, num(card.figure), 0.0)
        assertEquals("4,725.47 - 2,000.00", 2_725.47, dec("4725.47", "-2000.00"), 0.0)
        assertEquals("the remaining line is the paper's balance", paper(p.dao, p.i1).balanceDue, lineNum(card, 0), 0.0)
        assertEquals(2_725.47, lineNum(card, 0), 0.0001)
        assertEquals("one is late: due yesterday", 1.0, lineNum(card, 1), 0.0)
        assertEquals("I3: a due day and no payment written", 1.0, lineNum(card, 2), 0.0)
        assertEquals("Ali Traders", card.rows.single().name)
        assertEquals(2_725.47, num(card.rows.single().figure), 0.0001)

        // A second paper for Shazia, with 1,000.00 received of 5,000.50 and a due day not yet come: 4,000.50 more is due, and it is not late.
        doc(p.dao, "Shazia Stores", now - hour, listOf(L("Urea", 1.0, 5_000.50)), due = dayEnd + day, received = 1_000.0)
        val again = ask(p.dao, Hudhud.Ask.Status(Hudhud.StatusOf.INVOICES))
        assertEquals(2.0, num(again.figure), 0.0)
        assertEquals("2,725.47 + 4,000.50", dec("2725.47", "4000.50"), lineNum(again, 0), 0.0001)
        assertEquals("still one late", 1.0, lineNum(again, 1), 0.0)
    }

    /** F118: the last invoice of a customer: its number, its lines and the earlier ones' totals as rows; the charge and the note for the owner and a manager only. */
    @Test
    fun theLastInvoiceCardIsTheNewestWithTheEarlierTotalsBeside() = blocking {
        val dao = book("invoice-last")
        val ali = dao.insertParty(party("Ali Traders", "0300 0000001"))
        val a1 = doc(dao, "Ali Traders", now - 3 * day, listOf(L("Urea", 1.0, 100.0)), phone = "0300 0000001")
        val a2 = doc(dao, "Ali Traders", now - 2 * day, listOf(L("Urea", 2.0, 50.25)), phone = "0300 0000001")
        val a3 = doc(dao, "Ali Traders", now - day, listOf(L("Seed", 4.0, 125.50), L("Urea", 1.0, 1_000.0)), phone = "0300 0000001",
            chargeLabel = "Loading", charge = 25.0, note = "Deliver by noon")
        val card = ask(dao, Hudhud.Ask.Paper(Hudhud.PaperOf.INVOICE, listOf(ali)))
        val newest = dao.getInvoice(a3)!!
        assertEquals("the number is the figure", newest.invoiceNumber, plain(card.figure))
        assertTrue(plain(card.label).endsWith("Ali Traders"))
        assertEquals("the earlier two, newest first, with their totals on paper", listOf(100.50, 100.0), card.rows.map { num(it.figure) })
        assertEquals(paper(dao, a2).grandTotal, num(card.rows[0].figure), 0.0)
        assertEquals(paper(dao, a1).grandTotal, num(card.rows[1].figure), 0.0)
        assertEquals("by hand: 4 x 125.50 + 1,000.00 + 25.00 loading", 1_527.0, dec("502.00", "1000.00", "25.00"), 0.0)
        assertEquals(1_527.0, paper(dao, a3).grandTotal, 0.0)
        val text = everything(card)
        assertTrue("the charge, for the owner", text.contains("Loading"))
        assertTrue("the note, for the owner", text.contains("Deliver by noon"))
        assertTrue("the lines with their rates", text.contains("125.50") && text.contains("1,000"))

        Access.signIn(Staff(id = 83, name = "Guest manager", monthlySalary = 1.0, role = Role.MANAGER))
        assertTrue(everything(ask(dao, Hudhud.Ask.Paper(Hudhud.PaperOf.INVOICE, listOf(ali)))).contains("Deliver by noon"))
        Access.signOut()
        Access.signIn(Staff(id = 84, name = "Guest cashier", monthlySalary = 1.0, role = Role.CASHIER))
        val cashier = everything(ask(dao, Hudhud.Ask.Paper(Hudhud.PaperOf.INVOICE, listOf(ali))))
        assertFalse("a cashier is not told the extra charge", cashier.contains("Loading"))
        assertFalse("nor the note, which often holds a sum", cashier.contains("Deliver by noon"))
        assertTrue("the Documents screen shows every invoice's total to every role, and the card says what the screen says", cashier.contains("100.50"))
        Access.signOut()
    }

    /** F119: the Documents page's counts per kind (the pills) and this month's invoice money, by the page's own rule: invoices only, a cancelled one out. */
    @Test
    fun theDocumentsPageCountsEveryKindAndTotalsThisMonthsInvoices() = blocking {
        val p = papers("invoice-page")
        assertEquals("all kinds, the bin and the cancelled out (BC-1311): 4 invoices, the quotation, the two edges", 7, p.dao.observeDocCount(null).first())
        assertEquals(6, p.dao.observeDocCount(DocKind.INVOICE).first())
        assertEquals("the list itself still shows the cancelled one, marked so", 1,
            p.dao.observeDocPage(null, 50).first().count { it.status == DocStatus.CANCELLED })
        assertEquals(1, p.dao.observeDocCount(DocKind.QUOTATION).first())
        assertEquals(0, p.dao.observeDocCount(DocKind.CHALLAN).first())
        // The page's "this month" money, as the computer's page reads it (InvoiceSummary.monthMoney): the month start up to now (D15-19,
        // BC-1302), so the invoice dated the first moment of tomorrow is in no figure of today's month yet.
        val fromMonth = p.dao.observeInvoicesFrom(monthEdge(0)).first()
        val shown = InvoiceSummary.monthMoney(fromMonth, now)
        val byHand = sum(p.recs.filter { it.kind == DocKind.INVOICE && !it.cancelled && it.at >= monthEdge(0) && it.at < now + 1 }.map { it.total })
        assertEquals(byHand, BigDecimal.valueOf(shown).setScale(2, RoundingMode.HALF_UP).toDouble(), 0.0001)
        assertTrue("the money is at least today's 14,128.22", byHand >= 14_128.22 - 0.0001)
    }

    /** F51: an invoice made from a ticket adds up to what the ticket did: its lines, its discounts, its tax or its round-off, and what was paid as received. */
    @Test
    fun anInvoiceMadeFromATicketAddsUpToTheTicket() = blocking {
        val dao = book("invoice-ticket")
        val seed = dao.insertProduct(product("Seed", "kg"))
        // One: 3 x 100.00 with 20.00 off and 5% on the ticket: 300 - 20 = 280, tax 14.00, 294.00, paid 100.00 in cash by a customer.
        val ali = dao.insertParty(party("Ali Traders", "0300 0000001"))
        val t1 = dao.postSale(
            Sale(partyId = ali, customerName = "Ali Traders", timestamp = now - 3 * hour, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, discountAmount = 20.0, taxPercent = 5.0),
            listOf(soldLine(seed, "Seed", 3.0, "kg", 100.0)), listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 100.0))
        )
        assertEquals(294.0, dao.getSale(t1)!!.grandTotal, 0.0)
        val id1 = SaleInvoice.of(dao, t1, env().words)!!
        val inv1 = paper(dao, id1)
        assertEquals("the ticket's own total", 294.0, inv1.grandTotal, 0.0)
        assertEquals(20.0, inv1.discountAmount, 0.0)
        assertEquals(14.0, inv1.taxAmount, 0.0)
        assertEquals("what was paid", 100.0, inv1.received, 0.0)
        assertEquals("what is left on the account is the invoice's balance", dao.getSale(t1)!!.creditAmount, inv1.balanceDue, 0.0)
        assertEquals("asking again opens the same invoice", id1, SaleInvoice.of(dao, t1, env().words))
        // Two: the whole rupee: 2 x 100.25 = 200.50 rung up to 201.00, the round-off 0.50 is one extra line.
        val t2 = walkIn(dao, now - 2 * hour, listOf(soldLine(seed, "Seed", 2.0, "kg", 100.25)), paid = 201.0, roundToWhole = true)
        val inv2 = paper(dao, SaleInvoice.of(dao, t2, env().words)!!)
        assertEquals(dao.getSale(t2)!!.grandTotal, inv2.grandTotal, 0.0)
        assertEquals(201.0, inv2.grandTotal, 0.0)
        assertEquals("the round-off", 0.50, inv2.additionalCharge, 0.0)
        // Three: a line with its own tax on top (17%) and one whose price holds its tax (18% of 118.00 is 18.00).
        val glue = SaleItem(saleId = 0, itemName = "Glue", quantity = 1.0, unit = "pc", rate = 100.0, taxRate = 17.0, taxIncluded = false)
        val t3 = walkIn(dao, now - hour, listOf(glue), paid = 117.0)
        val inv3 = paper(dao, SaleInvoice.of(dao, t3, env().words)!!)
        assertEquals(117.0, dao.getSale(t3)!!.grandTotal, 0.0)
        assertEquals("100.00 and its 17.00 as one line", 117.0, inv3.grandTotal, 0.0)
        val paint = SaleItem(saleId = 0, itemName = "Paint", quantity = 1.0, unit = "pc", rate = 118.0, taxRate = 18.0, taxIncluded = true)
        val t4 = walkIn(dao, now - 30 * 60_000L, listOf(paint), paid = 118.0)
        val inv4 = paper(dao, SaleInvoice.of(dao, t4, env().words)!!)
        assertEquals("the tax is inside the price: 118.00 is 118.00", 118.0, inv4.grandTotal, 0.0)
        assertEquals(dao.getSale(t4)!!.grandTotal, inv4.grandTotal, 0.0)
        // A voided ticket makes no invoice.
        assertTrue(dao.voidSale(t4, "Wrong ticket"))
        assertEquals("a voided ticket makes no invoice", null, SaleInvoice.of(dao, t4, env().words))
    }

    /** F120: an advance written on a sales order is carried through the challan to the invoice, and the invoice's balance is the total less it. */
    @Test
    fun anAdvanceOnASalesOrderReachesTheInvoiceThroughTheChallan() = blocking {
        val dao = book("invoice-chain")
        val order = doc(dao, "Ali Traders", now - 2 * hour, listOf(L("Urea", 2.0, 2_500.25)), kind = DocKind.SALES_ORDER, tax = 10.0, received = 1_000.0, due = dayEnd + 2 * day)
        val challan = dao.convertDocument(order, DocKind.CHALLAN, now = now - hour)
        assertEquals("a challan prints no money and carries no payment", null, dao.getInvoice(challan)!!.receivedAmount)
        assertEquals(DocStatus.CONVERTED, dao.getInvoice(order)!!.status)
        val invoice = dao.convertDocument(challan, DocKind.INVOICE, now = now)
        val made = dao.getInvoice(invoice)!!
        assertTrue(made.invoiceNumber.startsWith("INV-"))
        assertEquals(order, dao.getInvoice(challan)!!.sourceDocId)
        assertEquals("the advance came up the chain", 1_000.0, made.receivedAmount!!, 0.0)
        val totals = paper(dao, invoice)
        assertEquals("5,000.50 and 10%: 500.05", 5_500.55, totals.grandTotal, 0.0)
        assertEquals("by hand", 5_500.55, dec("5000.50", "500.05"), 0.0)
        assertEquals(4_500.55, totals.balanceDue, 0.0)
        // The due card now tells it (the order and the challan are no invoice).
        val card = ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.INVOICES))
        assertEquals(1.0, num(card.figure), 0.0)
        assertEquals(4_500.55, lineNum(card, 0), 0.0001)
        // Straight from the order to an invoice keeps the advance too.
        val order2 = doc(dao, "Bilal Cloth", now - hour, listOf(L("Seed", 1.0, 800.0)), kind = DocKind.SALES_ORDER, received = 300.0)
        assertEquals(300.0, dao.getInvoice(dao.convertDocument(order2, DocKind.INVOICE, now = now))!!.receivedAmount!!, 0.0)
    }

    /** Role limits: the count to every role, the totals and the sum owed to the owner and a manager. */
    @Test
    fun aCashierIsToldHowManyInvoicesAndHowManyAreDueButNoSum() = blocking {
        val p = papers("invoice-roles")
        Access.signIn(Staff(id = 85, name = "Guest manager", monthlySalary = 1.0, role = Role.MANAGER))
        assertEquals(14_128.22, lineNum(ask(p.dao, Hudhud.Ask.Count(Hudhud.Thing.INVOICES)), 0), 0.0001)
        assertEquals(2_725.47, lineNum(ask(p.dao, Hudhud.Ask.Status(Hudhud.StatusOf.INVOICES)), 0), 0.0001)
        Access.signOut()
        Access.signIn(Staff(id = 86, name = "Guest cashier", monthlySalary = 1.0, role = Role.CASHIER))
        val count = ask(p.dao, Hudhud.Ask.Count(Hudhud.Thing.INVOICES))
        assertEquals("how many: told", 4.0, num(count.figure), 0.0)
        assertTrue("no total line, only the book's count", count.lines.none { plain(it).contains("14,128") })
        assertTrue("no row carries a sum", count.rows.all { it.figure.isEmpty() })
        val due = ask(p.dao, Hudhud.Ask.Status(Hudhud.StatusOf.INVOICES))
        assertEquals("how many are due: told", 1.0, num(due.figure), 0.0)
        assertTrue("no remaining sum", due.lines.none { plain(it).contains("2,725") })
        assertTrue(due.rows.all { it.figure.isEmpty() })
        for (text in listOf(everything(count), everything(due))) {
            assertFalse(text.contains("4,725.47") || text.contains("2,725.47") || text.contains("5,000.50") || text.contains("3,151.50") || text.contains("1,250.75"))
        }
        Access.signOut()
    }

    /**
     * BC-1310 (fixed 15 Dec 2026, batch F2). The list, the card's rows and its total added the SQL's own arithmetic, unrounded; the editor, the PDF and the due
     * card use [InvoiceMath], which rounds each step. Ali's invoice: 1 x 84.25 with 18% tax. On paper the tax is 15.17 (15.165 to the paisa) and the total
     * 99.42; the list's 84.25 x 1.18 was 99.41499999999999, which read 99.41. Received 99.41: the due card said 0.01 was left and the page said nothing.
     * Now every list reads the document with its lines and asks [InvoiceMath]. Two more, worked by hand and checked in python's decimal: Bilal's 3 x 100.00
     * less 7.5% (22.50) is 277.50, 17% tax 47.175 to 47.18, paper 324.68 (the SQL gave 324.67499999999995, read 324.67); Shazia's 3 x 19.99 = 59.97 less 5%
     * (2.9985 to 3.00) is 56.97, 18% tax 10.2546 to 10.25, and 150.00 freight: paper 217.22 (the SQL gave 217.22636999999997, read 217.23).
     */
    @Test
    fun theListsTotalIsTheTotalOnPaper() = blocking {
        val dao = book("invoice-bc1310")
        val id = doc(dao, "Ali Traders", now - hour, listOf(L("Pesticide", 1.0, 84.25)), tax = 18.0, received = 99.41, due = dayStart - hour)
        assertEquals(99.42, paper(dao, id).grandTotal, 0.0)
        assertEquals("the page's row", paper(dao, id).grandTotal, dao.observeDocPage(DocKind.INVOICE, 10).first().single().grandTotal, 0.0)
        assertEquals("the card's total", paper(dao, id).grandTotal, lineNum(ask(dao, Hudhud.Ask.Count(Hudhud.Thing.INVOICES)), 0), 0.0001)
        assertEquals("the due card's 0.01 and the page's grand total less received agree", 0.01,
            dao.observeDocPage(DocKind.INVOICE, 10).first().single().grandTotal - 99.41, 0.0001)
        assertEquals("the due card", 0.01, lineNum(ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.INVOICES)), 0), 0.0001)

        val bilal = doc(dao, "Bilal Cloth", now - 2 * hour, listOf(L("Seed", 3.0, 100.0)), tax = 17.0, discountPercent = 7.5)
        val shazia = doc(dao, "Shazia Stores", now - 3 * hour, listOf(L("Seed", 3.0, 19.99)), tax = 18.0, discountPercent = 5.0,
            chargeLabel = "Freight", charge = 150.0)
        assertEquals("by hand: 300.00 - 22.50 + 47.18", 324.68, dec("300.00", "-22.50", "47.18"), 0.0)
        assertEquals("by hand: 59.97 - 3.00 + 10.25 + 150.00", 217.22, dec("59.97", "-3.00", "10.25", "150.00"), 0.0)
        assertEquals(324.68, paper(dao, bilal).grandTotal, 0.0)
        assertEquals(217.22, paper(dao, shazia).grandTotal, 0.0)
        // Every list reads the one rule: the page, the page of one kind, the whole list and this month's.
        val lists = listOf(dao.observeDocPage(null, 10).first(), dao.observeDocPage(DocKind.INVOICE, 10).first(), dao.observeInvoicePage(10).first(),
            dao.observeInvoices().first(), dao.observeInvoicesFrom(dayStart).first())
        for (list in lists) {
            assertEquals(3, list.size)
            assertEquals(listOf(99.42, 324.68, 217.22), list.map { it.grandTotal })
            assertEquals("each counts its live line", listOf(1, 1, 1), list.map { it.itemCount })
        }
        assertEquals("the card adds the papers: 99.42 + 324.68 + 217.22", dec("99.42", "324.68", "217.22"),
            lineNum(ask(dao, Hudhud.Ask.Count(Hudhud.Thing.INVOICES)), 0), 0.0001)
        assertEquals(641.32, dec("99.42", "324.68", "217.22"), 0.0)
        // An edit bins the old lines and writes new ones: the list counts and prices only the live ones, as the paper does.
        val edited = dao.getInvoice(bilal)!!
        dao.updateInvoiceWithItems(edited, listOf(InvoiceItem(invoiceId = bilal, itemName = "Seed", quantity = 2.0, unit = "bag", rate = 100.0)))
        val row = dao.observeDocPage(null, 10).first().first { it.id == bilal }
        assertEquals("2 x 100.00 less 15.00, 17% of 185.00 is 31.45: 216.45", dec("200.00", "-15.00", "31.45"), row.grandTotal, 0.0)
        assertEquals(paper(dao, bilal).grandTotal, row.grandTotal, 0.0)
        assertEquals(1, row.itemCount)
    }

    /**
     * BC-1311 (fixed 15 Dec 2026, batch F2). The card counted a cancelled invoice and added its total; the computer's page says "this month" is the invoices'
     * alone and "a cancelled invoice was never one", and the due card leaves it out. Today: Ali's invoice of 2,000.00 and Noor's of 5,000.50, which was
     * cancelled. The card said 2 and 7,000.50. Now one rule ([InvoiceSummary.isInvoiceMade]) everywhere a count or total of invoices is shown: the card,
     * its 'all N', the Documents page's 'All N', the activity card, the month's money, and the last-invoice card (a cancelled one is not the last
     * invoice, nor among the earlier totals). The list itself still shows it, marked cancelled.
     */
    @Test
    fun aCancelledInvoiceIsInNoCountOrTotal() = blocking {
        val dao = book("invoice-bc1311")
        val ali = dao.insertParty(party("Ali Traders"))
        val first = doc(dao, "Ali Traders", now - 3 * hour, listOf(L("Urea", 1.0, 2_000.0)))
        val noor = doc(dao, "Noor Seeds", now - 2 * hour, listOf(L("Seed", 1.0, 5_000.50)))
        dao.cancelDocument(noor)
        val later = doc(dao, "Ali Traders", now - hour, listOf(L("Urea", 1.0, 3_000.30)))
        dao.cancelDocument(later)
        val card = ask(dao, Hudhud.Ask.Count(Hudhud.Thing.INVOICES))
        assertEquals(1.0, num(card.figure), 0.0)
        assertEquals(2_000.0, lineNum(card, 0), 0.0001)
        assertEquals("all the invoices made in the book", 1.0, lineNum(card, 1), 0.0)
        assertEquals(listOf("Ali Traders"), card.rows.map { it.name })
        assertEquals("the page's All", 1, dao.observeDocCount(null).first())
        assertEquals(1, dao.observeDocCount(DocKind.INVOICE).first())
        val month = dao.observeInvoicesFrom(monthEdge(0)).first()
        assertEquals("the month's money, the computer's own sum", 2_000.0, InvoiceSummary.monthMoney(month, now), 0.0)
        val listed = dao.observeDocPage(DocKind.INVOICE, 10).first()
        assertEquals("the list still shows all three", 3, listed.size)
        assertEquals(setOf(noor, later), listed.filter { it.status == DocStatus.CANCELLED }.map { it.id }.toSet())
        // The last invoice of Ali is the one made, not the newer cancelled one, and no earlier total is told beside it.
        val last = ask(dao, Hudhud.Ask.Paper(Hudhud.PaperOf.INVOICE, listOf(ali)))
        assertEquals(dao.getInvoice(first)!!.invoiceNumber, plain(last.figure))
        assertTrue("no cancelled invoice among the earlier ones", last.rows.isEmpty())
        assertFalse(everything(last).contains("3,000.30"))
    }
}
