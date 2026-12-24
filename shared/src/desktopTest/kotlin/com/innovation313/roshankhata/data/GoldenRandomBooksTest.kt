package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Random

/**
 * Books nobody would think of telling (BC-2300, 22 Dec 2026): a fixed seed picks a hundred things a shop does, in any order,
 * and a second bookkeeper that knows nothing of the app - a list of rows in whole coins ([Shadow]) - writes each one down
 * beside it. Every tenth step the app's figures are read by every road ([GoldenLedger]) and must be the bookkeeper's; at the
 * end the book is backed up, restored and read once more. A failure names its seed and step: run it again and it is the same.
 */
class GoldenRandomBooksTest {

    /** What one act wrote: its own rows, live or not, in whole coins (paisa). */
    private class Fact(val party: Long?, val balance: Long = 0, val sale: Long = 0, val received: Long = 0, val cash: Long = 0, val goods: Map<Long, Double> = emptyMap(), var live: Boolean = true)

    private class Shadow {
        val facts = ArrayList<Fact>()
        fun add(f: Fact) = f.also { facts += it }
        val live get() = facts.filter { it.live }
    }

    private fun coins(v: Double) = Money.minor(v)
    private fun money(c: Long) = BigDecimal.valueOf(c, 2).toDouble()

    @Test
    fun `twelve random books agree with a second bookkeeper`() { for (seed in 1L..12L) book(seed, 100) }

    private fun book(seed: Long, steps: Int) = moneyBook { dao, _ ->
        val r = Random(seed)
        var clock = MONEY_DAY
        fun at(): Long { clock += 20_000; return clock }
        val s = Shadow()
        val customers = (1..4).map { dao.party("Customer $it") }.toMutableList()
        val suppliers = (1..2).map { dao.party("Supplier $it", customer = false) }
        val products = (1..3).map { dao.product("Item $it", 10.0 * it + 0.35) }
        // What is still open to a later act.
        class Ticket(val id: Long, val fact: Fact, val party: Long?, val left: HashMap<Long, Double>, var returns: Int = 0)
        class Back(val id: Long, val ticket: Ticket, val fact: Fact, val quantities: Map<Long, Double>)
        val tickets = ArrayList<Ticket>(); val backs = ArrayList<Back>()
        val entries = ArrayList<Pair<Long, Fact>>(); val bills = ArrayList<Pair<Long, Fact>>(); val cheques = ArrayList<Pair<Long, Cheque>>(); val plans = ArrayList<Pair<Long, Long>>()
        fun <T> any(l: List<T>): T = l[r.nextInt(l.size)]
        fun amount() = money(1L + r.nextInt(500_000))
        fun way() = any(PaymentMethod.ALL)
        fun cashOf(m: String?, c: Long) = if (m == PaymentMethod.CASH) c else 0L
        val merged = HashMap<Long, Long>()
        fun home(id: Long?): Long? = id?.let { var x: Long = it; while (x in merged) x = merged.getValue(x); x }

        suspend fun act(): String {
            when (r.nextInt(16)) {
                0 -> { // goods on the khata, paid now or not
                    val p = any(customers); val i = any(products); val q = (1 + r.nextInt(5)).toDouble(); val a = amount(); val now = r.nextInt(3) == 0
                    val id = dao.insertEntryWithItemsAudited(LedgerEntry(partyId = p, amount = a, isGiven = true, entryNumber = "", timestamp = at(), rateType = RateType.CASH), listOf(goods("Item", q, a / q, i)), now).first
                    at()
                    val f = s.add(Fact(p, if (now) 0 else coins(a), coins(a), if (now) coins(a) else 0, if (now) coins(a) else 0, mapOf(i to -q)))
                    if (!now) entries += id to f
                    return "goods $a"
                }
                1 -> { // a customer pays
                    val p = any(customers); val a = amount(); val m = way()
                    val id = dao.insertEntryWithItems(LedgerEntry(partyId = p, amount = a, isGiven = false, entryNumber = "", timestamp = at(), paymentMethod = m), emptyList())
                    entries += id to s.add(Fact(p, -coins(a), received = coins(a), cash = cashOf(m, coins(a)))); return "payment $a $m"
                }
                2 -> { // a loan in cash
                    val p = any(customers); val a = amount()
                    val id = dao.insertEntryWithItems(LedgerEntry(partyId = p, amount = a, isGiven = true, entryNumber = "", timestamp = at(), isQarzeHasna = true, paymentMethod = PaymentMethod.CASH), emptyList())
                    entries += id to s.add(Fact(p, coins(a), cash = -coins(a))); return "loan $a"
                }
                3, 4, 5 -> { // a counter ticket
                    val party = if (r.nextInt(3) == 0) null else any(customers)
                    val lines = List(1 + r.nextInt(3)) { SaleItem(saleId = 0, productId = any(products), itemName = "Item", quantity = (1 + r.nextInt(4)).toDouble(), unit = "bag", rate = money(1L + r.nextInt(90_000)), costRate = 10.35) }
                    val sub = lines.sumOf { coins(it.rate) * it.quantity.toLong() }
                    val off = if (r.nextInt(2) == 0) 0L else sub * r.nextInt(30) / 100
                    val tax = if (r.nextInt(3) == 0) 17.0 else null
                    val total = sub - off + (tax?.let { BigDecimal(sub - off).multiply(BigDecimal(17)).divide(BigDecimal(100), 0, RoundingMode.HALF_UP).toLong() } ?: 0L)
                    val paid = if (party == null) total else total * r.nextInt(101) / 100
                    val m = way(); val inCash = if (m == PaymentMethod.CASH) paid else paid / 3
                    val pays = listOf(PaymentMethod.CASH to inCash, (if (m == PaymentMethod.CASH) PaymentMethod.BANK else m) to paid - inCash).filter { it.second > 0 }
                    val id = dao.postSale(Sale(partyId = party, customerName = party?.let { "C" }, timestamp = at(), subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, discountAmount = money(off), taxPercent = tax),
                        lines, pays.map { SalePayment(saleId = 0, method = it.first, amount = money(it.second)) })
                    at()
                    val out = HashMap<Long, Double>(); lines.forEach { l -> out.merge(l.productId!!, -l.quantity, Double::plus) }
                    val f = s.add(Fact(party, if (party == null) 0 else total - paid, total, paid, inCash, out))
                    tickets += Ticket(id, f, party, HashMap(dao.saleItems(id).associate { it.id to it.quantity }))
                    return "ticket $total paid $paid"
                }
                6, 7 -> { // some of a ticket back
                    val t = tickets.filter { it.fact.live && it.left.values.any { q -> q > 0 } }.ifEmpty { return "-" }.let(::any)
                    val sold = dao.saleItems(t.id)
                    val take = sold.filter { (t.left[it.id] ?: 0.0) > 0 && r.nextBoolean() }.ifEmpty { return "-" }.associate { it.id to 1.0 + r.nextInt(t.left.getValue(it.id).toInt()) }
                    val rows = sold.filter { it.id in take }.map { SaleReturnItem(returnId = 0, saleItemId = it.id, productId = it.productId, itemName = it.itemName, quantity = take.getValue(it.id), rate = it.rate) }
                    // The worth is the form's own figure: a walk-in is paid it in full.
                    val ticket = dao.getSale(t.id)!!
                    val worth = ReturnMath.totalFor(rows.map { l -> l.copy(rate = ReturnMath.paidRate(ticket, sold.first { it.id == l.saleItemId })) }, ticket, t.left, dao.returnedTotalOfSale(t.id))
                    val m = way(); val hand = if (t.party == null) worth else money(coins(worth) * r.nextInt(101) / 100)
                    if (t.party == null && coins(worth) == 0L) return "-"
                    val id = dao.postReturn(SaleReturn(saleId = t.id, partyId = home(t.party), timestamp = at(), total = 0.0, refundMethod = m, refundAmount = hand, reason = "torn"), rows)
                    at()
                    assertEquals("the return is worth what the form said", coins(worth), coins(dao.getReturn(id)!!.total))
                    val back = HashMap<Long, Double>(); rows.forEach { back.merge(it.productId!!, it.quantity, Double::plus) }
                    val f = s.add(Fact(t.party, if (t.party == null) 0 else coins(hand) - coins(worth), cash = -cashOf(m, coins(hand)), goods = back))
                    take.forEach { (k, q) -> t.left[k] = t.left.getValue(k) - q }
                    t.returns++
                    if (t.left.values.all { it == 0.0 }) assertEquals("a ticket all brought back gives back what it cost, no more", coins(ticket.grandTotal), coins(dao.returnedTotalOfSale(t.id)))
                    backs += Back(id, t, f, take); return "back $worth, $hand by $m"
                }
                8 -> { // a void of either
                    if (r.nextBoolean() && backs.any { it.fact.live }) {
                        val b = any(backs.filter { it.fact.live }); assertTrue(dao.voidReturn(b.id, "typed wrong")); b.fact.live = false
                        b.quantities.forEach { (k, q) -> b.ticket.left[k] = b.ticket.left.getValue(k) + q }; b.ticket.returns--; return "return voided"
                    }
                    val t = tickets.filter { it.fact.live }.ifEmpty { return "-" }.let(::any)
                    assertEquals("only a ticket with nothing back is voided", t.returns == 0, dao.voidSale(t.id, "typed wrong"))
                    if (t.returns == 0) t.fact.live = false
                    return "ticket voided: ${t.returns == 0}"
                }
                9 -> { // a bill: credit, cash or another way
                    val p = any(suppliers); val a = amount(); val how = r.nextInt(3); val i = any(products); val q = (1 + r.nextInt(9)).toDouble(); val t = at(); at()
                    dao.insertSupplierBill(if (how == 1) null else LedgerEntry(partyId = p, amount = a, isGiven = false, entryNumber = "", timestamp = t),
                        SupplierBill(partyId = p, billNumber = "B$t", totalAmount = a, billDate = t, createdAt = t, isPaidInFull = how == 1),
                        listOf(BillItem(billId = 0, productName = "Item", quantity = q, unit = "bag", rate = a / q, productId = i)), if (how == 2) PaymentMethod.BANK else null)
                    bills += dao.latestBillId() to s.add(Fact(p, if (how == 0) -coins(a) else 0, cash = if (how == 1) -coins(a) else 0, goods = mapOf(i to q))); return "bill $a, $how"
                }
                10 -> { // a supplier is paid, or hands money back
                    val p = any(suppliers); val a = amount(); val m = way(); val back = r.nextInt(4) == 0
                    val id = dao.insertEntryWithItems(LedgerEntry(partyId = p, amount = a, isGiven = !back, entryNumber = "", timestamp = at(), paymentMethod = m, entryKind = if (back) EntryKind.MONEY else EntryKind.NORMAL), emptyList())
                    entries += id to s.add(Fact(p, if (back) -coins(a) else coins(a), cash = cashOf(m, if (back) coins(a) else -coins(a)))); return "supplier $a $m back=$back"
                }
                11 -> { // a bill to the bin or out of it
                    val (id, f) = bills.ifEmpty { return "-" }.let(::any)
                    if (f.live) dao.deleteSupplierBill(id, clock) else assertTrue(dao.restoreSupplierBill(id))
                    f.live = !f.live; return "bill live=${f.live}"
                }
                12 -> { // an entry to the bin or out of it
                    val (id, f) = entries.ifEmpty { return "-" }.let(::any)
                    if (f.live) dao.deleteEntryAudited(id, null) else dao.restoreEntryWithPair(id)
                    f.live = !f.live; return "entry live=${f.live}"
                }
                13 -> { // a cheque written, cleared, bounced or put in again
                    if (cheques.isEmpty() || r.nextBoolean()) {
                        val received = r.nextBoolean(); val p = any(if (received) customers else suppliers); val a = amount()
                        val c = Cheque(partyId = p, amount = a, isReceived = received, chequeNumber = "${cheques.size}", dueDate = clock, createdAt = at())
                        cheques += dao.insertChequeAudited(c) to c; return "cheque $a"
                    }
                    val (id, c) = any(cheques); val status = dao.getCheque(id)!!.status
                    if (r.nextInt(3) > 0) {
                        val done = dao.clearCheque(id, "cleared", at())
                        assertEquals("only a pending one clears", status == ChequeStatus.PENDING, done != null)
                        if (done != null) s.add(Fact(c.partyId, if (c.isReceived) -coins(c.amount) else coins(c.amount), received = if (c.isReceived) coins(c.amount) else 0))
                    } else dao.settleCheque(id, if (status == ChequeStatus.PENDING) ChequeStatus.BOUNCED else null, at())
                    return "cheque moved from $status"
                }
                14 -> { // a plan, or an instalment on one
                    if (plans.isEmpty() || r.nextInt(3) == 0) {
                        val p = any(customers)
                        if (!Money.isPositive(dao.liveBalance(p))) return "-"
                        plans += dao.insertPlanAudited(PaymentPlan(partyId = p, totalAmount = amount(), createdAt = at())) to p; return "plan"
                    }
                    val (id, p) = any(plans); val a = amount(); val m = way(); val who = home(p)!!
                    if (dao.getParty(who)!!.isDeleted || dao.getPlan(id)!!.isClosed) return "-" // a closed plan takes no money (BC-3105)
                    dao.recordPlanPayment(id, who, a, 0.0, "plan", null, at(), m)
                    s.add(Fact(p, -coins(a), received = coins(a), cash = cashOf(m, coins(a)))); return "instalment $a $m"
                }
                else -> { // the cashbook, or (rarely) two customers who are one
                    if (r.nextInt(5) == 0 && customers.size > 2) {
                        val gone = any(customers); val kept = any(customers - gone)
                        dao.mergeParties(listOf(gone), kept); merged[gone] = kept; customers -= gone; return "merge"
                    }
                    val a = amount(); val income = r.nextBoolean(); val m = way()
                    dao.insertCashEntryAudited(CashEntry(amount = a, isIncome = income, category = "Other", timestamp = at(), paymentMethod = m))
                    s.add(Fact(null, cash = cashOf(m, if (income) coins(a) else -coins(a)))); return "cashbook $a $m"
                }
            }
        }

        suspend fun compare(label: String): GoldenLedger.Figures {
            clock += 60_000
            val balances = HashMap<Long, Long>()
            s.live.forEach { f -> home(f.party)?.let { balances.merge(it, f.balance, Long::plus) } }
            val stock = HashMap<Long, Double>()
            s.live.forEach { f -> f.goods.forEach { (k, q) -> stock.merge(k, q, Double::plus) } }
            return GoldenLedger.agree(dao, clock, label, GoldenLedger.Want(
                balances = (customers + suppliers).associateWith { money(balances[it] ?: 0L) },
                get = money(balances.values.filter { it > 0 }.sum()), give = money(-balances.values.filter { it < 0 }.sum()),
                sales = money(s.live.sumOf { it.sale }), received = money(s.live.sumOf { it.received }), drawer = money(s.live.sumOf { it.cash }), stock = stock
            ))
        }

        val told = ArrayList<String>()
        for (n in 1..steps) {
            told += act()
            if (n % 10 == 0) try { compare("book $seed, step $n") } catch (e: AssertionError) {
                throw AssertionError("${e.message}\nthe last ten: ${told.takeLast(10)}", e)
            }
        }
        GoldenLedger.reopened(dao, clock, "book $seed", compare("book $seed, the end"))
    }
}
