package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Random

/**
 * Two hundred invented shops, each some days long (BC-2620, 23 Dec 2026). A fixed seed picks what the shop does next, and
 * after EVERY act the book is read by every road ([GoldenLedger]), held to the rules between figures ([GoldenRules]) and set
 * beside a second bookkeeper who knows nothing of the app ([Shop.Fact], in whole coins). [GoldenRandomBooksTest] tells
 * longer books; these add what it leaves out: parts of a bag, tax inside a price and line by line, a rounded ticket, goods
 * brought back on the khata, goods sent back to a supplier, corrections, counted days, a product renamed, a customer made a
 * supplier and a supplier a customer (with each of the owner's three answers), and the gross profit by hand. A failure names its seed and act: run that seed again and it is the same.
 */
class GoldenStoriesTest {

    @Test fun `shops 1 to 50`() = shops(1L..50L)
    @Test fun `shops 51 to 100`() = shops(51L..100L)
    @Test fun `shops 101 to 150`() = shops(101L..150L)
    @Test fun `shops 151 to 200`() = shops(151L..200L)

    private fun shops(seeds: LongRange) {
        val wrong = ArrayList<String>()
        for (seed in seeds) try { moneyBook { dao, _ -> Shop(dao, seed).live(ACTS) } } catch (e: Throwable) {
            // Every seed is run, so one fault does not hide the next.
            wrong += "shop $seed: ${e.message ?: e.toString()}"
        }
        if (wrong.isNotEmpty()) throw AssertionError("${wrong.size} shops\n" + wrong.take(12).joinToString("\n\n"))
    }

    private class Shop(val dao: KhataDao, val seed: Long) {
        /** What one act wrote, in whole coins; [margin] null: worked out from its ticket when asked. */
        class Fact(val at: Long, val party: Long?, var balance: Long = 0, var sale: Long = 0, var received: Long = 0, var cash: Long = 0,
                   val goods: Map<Long, Double> = emptyMap(), var sold: Map<Long, Double> = emptyMap(), var margin: Long = 0, var expense: Long = 0,
                   var live: Boolean = true, val how: How = How.OTHER) {
            /** His type was changed since, so what it was is settled: it is not asked again and nothing changes it. */
            var settled = false
        }
        /** What only the owner's word can call a sale or a payment, and what goes with it. */
        enum class How { SOLD_ON_KHATA, BROUGHT_BACK, PAID_TO_HIM, SENT_BACK, HANDED_BACK, OTHER }
        class Line(val product: Long, val quantity: Double, var left: Double, val revenue: BigDecimal, val cost: Long)
        class Ticket(val id: Long, val party: Long?, val fact: Fact, val lines: LinkedHashMap<Long, Line>, val revenue: Long, var returns: Int = 0)
        class Back(val id: Long, val ticket: Ticket, val fact: Fact, val took: Map<Long, Double>)

        val r = Random(seed)
        var clock = MONEY_DAY
        val from = MONEY_DAY - 1
        val facts = ArrayList<Fact>()
        val customers = ArrayList<Long>(); val suppliers = ArrayList<Long>()
        val products = ArrayList<Long>(); val cost = HashMap<Long, Long>()
        val tickets = ArrayList<Ticket>(); val backs = ArrayList<Back>()
        val entries = ArrayList<Pair<Long, Fact>>(); val bills = ArrayList<Pair<Long, Fact>>(); val cheques = ArrayList<Long>()
        val cashRows = ArrayList<Pair<Long, Fact>>()
        val counts = ArrayList<DayClose>()

        fun at(): Long { clock += 600_000; return clock }
        fun <T> any(l: List<T>): T = l[r.nextInt(l.size)]
        fun chance(n: Int) = r.nextInt(n) == 0
        fun coins(v: Double) = Money.minor(v)
        fun money(c: Long) = BigDecimal.valueOf(c, 2).toDouble()
        fun some(most: Int = 500_000) = 1L + r.nextInt(most)
        fun way() = any(PaymentMethod.ALL)
        fun cashOf(m: String?, c: Long) = if (m == PaymentMethod.CASH) c else 0L
        /** Whole bags, and now and then a part of one. */
        fun quantity() = if (chance(3)) (1 + r.nextInt(12)) * 0.25 else (1 + r.nextInt(5)).toDouble()
        fun worth(q: Double, rate: Long): Long = BigDecimal.valueOf(q).multiply(BigDecimal(rate)).setScale(0, RoundingMode.HALF_UP).toLong()
        fun sum(m: List<Pair<Long, Double>>) = HashMap<Long, Double>().also { out -> m.forEach { (k, q) -> out.merge(k, q, Double::plus) } }
        fun tell(f: Fact) = f.also { facts += it }

        suspend fun live(acts: Int) {
            repeat(3) { customers += dao.party("Test Customer ${it + 1}") }
            repeat(2) { suppliers += dao.party("Test Supplier ${it + 1}", customer = false) }
            repeat(3) { val c = 1_000L * (it + 1) + r.nextInt(100); val p = dao.product("Test Item ${it + 1}", money(c)); products += p; cost[p] = c }
            val told = ArrayList<String>()
            for (n in 1..acts) {
                try { told += act(); compare("act $n") } catch (e: Throwable) {
                    throw AssertionError("act $n: ${e.message ?: e}\n    told: ${told.takeLast(6)}", e)
                }
            }
            try {
                GoldenRules.dayByDay(dao, clock, "the end", from)
                if (seed % 10 == 0L) GoldenLedger.reopened(dao, clock, "the end", GoldenLedger.of(dao, clock, "the end", from))
            } catch (e: Throwable) { throw AssertionError("${e.message ?: e}\n    told: $told", e) }
        }

        suspend fun act(): String = when (r.nextInt(24)) {
            0, 1 -> khataSale()
            2 -> { // a customer pays
                val p = any(customers); val a = some(); val m = way()
                val id = dao.insertEntryWithItemsAudited(LedgerEntry(partyId = p, amount = money(a), isGiven = false, entryNumber = "", timestamp = at(), paymentMethod = m), emptyList(), false).first
                entries += id to tell(Fact(clock, p, -a, received = a, cash = cashOf(m, a))); "payment $a $m"
            }
            3 -> { // goods brought back on the khata
                val p = any(customers); val i = any(products); val q = quantity(); val rate = some(90_000); val a = worth(q, rate)
                if (a == 0L) "-" else {
                    val id = dao.insertEntryWithItemsAudited(LedgerEntry(partyId = p, amount = money(a), isGiven = false, entryNumber = "", timestamp = at()), listOf(goods("x", q, money(rate), i)), false).first
                    entries += id to tell(Fact(clock, p, -a, goods = mapOf(i to q), margin = worth(q, cost.getValue(i)) - a, how = How.BROUGHT_BACK)); "khata return $a"
                }
            }
            4 -> { // a loan, or what he owed before the book
                val p = any(customers); val a = some(); val loan = r.nextBoolean()
                val id = dao.insertEntryWithItems(LedgerEntry(partyId = p, amount = money(a), isGiven = true, entryNumber = "", timestamp = at(), isQarzeHasna = loan,
                    paymentMethod = if (loan) PaymentMethod.CASH else null, entryKind = if (loan) EntryKind.NORMAL else EntryKind.OPENING), emptyList())
                entries += id to tell(Fact(clock, p, a, cash = if (loan) -a else 0)); "loan=$loan $a"
            }
            5, 6, 7 -> ticket()
            8, 9 -> comesBack()
            10 -> void()
            11, 12 -> bill()
            13 -> { // a supplier is paid, or hands money back
                val p = any(suppliers); val a = some(); val m = way(); val hands = chance(4)
                val id = dao.insertEntryWithItems(LedgerEntry(partyId = p, amount = money(a), isGiven = !hands, entryNumber = "", timestamp = at(), paymentMethod = m,
                    entryKind = if (hands) EntryKind.MONEY else EntryKind.NORMAL), emptyList())
                entries += id to tell(Fact(clock, p, if (hands) -a else a, cash = cashOf(m, if (hands) a else -a), how = if (hands) How.HANDED_BACK else How.PAID_TO_HIM)); "supplier $a $m back=$hands"
            }
            14 -> { // goods sent back to a supplier
                val p = any(suppliers); val i = any(products); val q = quantity(); val rate = some(5_000); val a = worth(q, rate)
                if (a == 0L) "-" else {
                    val id = dao.insertEntryWithItemsAudited(LedgerEntry(partyId = p, amount = money(a), isGiven = true, entryNumber = "", timestamp = at()), listOf(goods("x", q, money(rate), i)), false).first
                    entries += id to tell(Fact(clock, p, a, goods = mapOf(i to -q), how = How.SENT_BACK)); "sent back $a"
                }
            }
            15 -> changedBill()
            16 -> changedEntry()
            17, 18 -> cheque()
            19 -> cashbook()
            20, 21 -> count()
            22 -> { // a product goes by another name
                val i = any(products); val was = dao.productById(i)!!; val name = "Test Item ${i} new ${facts.size}"
                assertTrue(dao.editProduct(was, was.copy(name = name))); "renamed"
            }
            else -> if (customers.size > 2 && chance(2)) { // a customer is made a supplier, whatever he bought and wherever (BC-2624)
                val p = any(customers); val said = asked(p, false)
                customers -= p; suppliers += p; "$p made a supplier, $said"
            } else if (suppliers.size > 1) { // and a supplier a customer (BC-2904)
                val p = any(suppliers); val said = asked(p, true)
                suppliers -= p; customers += p; "$p made a customer, $said"
            } else "-"
        }

        /** His type changed with one of the three answers, and what that makes of the old entries, by hand. */
        suspend fun asked(p: Long, toCustomer: Boolean): TypeAnswer {
            val his = facts.filter { it.party == p }; val open = his.filter { !it.settled }
            val given = open.filter { it.how == How.SOLD_ON_KHATA || it.how == How.PAID_TO_HIM || it.how == How.SENT_BACK }
            assertEquals("what the question says", given.filter { it.live }.let { l -> l.size to l.sumOf { kotlin.math.abs(it.balance) } }, dao.givenBeforeTypeChange(p).let { it.count to coins(it.total) })
            val said = any(TypeAnswer.entries); val was = dao.getParty(p)!!
            assertTrue(dao.editParty(was, was.copy(isCustomer = toCustomer), answer = said))
            if (said == TypeAnswer.SALE && toCustomer) {
                for (f in given) { f.sale = f.balance; if (f.how == How.SENT_BACK) { f.sold = f.goods.mapValues { -it.value }; f.margin = f.balance - f.goods.entries.sumOf { (i, q) -> worth(-q, cost.getValue(i)) } } }
                for (f in his) if (f.how == How.HANDED_BACK) f.received = -f.balance
            }
            if (said == TypeAnswer.PAYMENT && !toCustomer) for (f in open) if (f.how == How.SOLD_ON_KHATA || f.how == How.BROUGHT_BACK) { f.sale = 0; f.margin = 0; f.sold = emptyMap() }
            open.forEach { it.settled = true }
            return said
        }

        suspend fun khataSale(): String {
            val p = any(customers)
            val lines = List(1 + r.nextInt(3)) { Triple(any(products), quantity(), some(90_000)) }
            val value = lines.sumOf { worth(it.second, it.third) }
            if (value < 10) return "-"
            // Now and then goods with no rate written beside them: they left the shelf, and what they earned nobody can say.
            val bare = if (chance(5)) List(1 + r.nextInt(2)) { any(products) to quantity() } else emptyList()
            // As its goods, for less (a discount), or for more (the freight on top, which has no cost known).
            val a = when (r.nextInt(4)) { 0 -> value - value * r.nextInt(20) / 100; 1 -> value + some(5_000); else -> value }
            val now = chance(3)
            val (id, got) = dao.insertEntryWithItemsAudited(LedgerEntry(partyId = p, amount = money(a), isGiven = true, entryNumber = "", timestamp = at(), rateType = if (now) RateType.CASH else RateType.CREDIT),
                lines.map { (i, q, rate) -> goods("x", q, money(rate), i) } + bare.map { (i, q) -> goods("x", q, null, i) }, now)
            assertEquals(now, got != null)
            val f = tell(Fact(clock, p, if (now) 0 else a, a, if (now) a else 0, if (now) a else 0, sum(lines.map { it.first to -it.second } + bare.map { (i, q) -> i to -q }), sum(lines.map { it.first to it.second } + bare),
                // The priced goods make the whole of it: what stands beside them with no rate went free, at its cost (BC-2901).
                minOf(a, value) - (lines.map { it.first to it.second } + if (a <= value) bare else emptyList()).sumOf { (i, q) -> worth(q, cost.getValue(i)) }, how = if (now) How.OTHER else How.SOLD_ON_KHATA))
            if (!now) entries += id to f
            return "khata sale $a of $value now=$now $lines bare=$bare"
        }

        suspend fun ticket(): String {
            val party = if (chance(3)) null else any(customers)
            val how = r.nextInt(4)   // no tax, a tax on the ticket, on the lines, inside the prices
            val rate = any(listOf(5.0, 17.0, 18.0))
            val lines = List(1 + r.nextInt(3)) {
                val i = any(products); val q = quantity(); val price = 100L + r.nextInt(90_000)
                SaleItem(saleId = 0, productId = i, itemName = dao.productById(i)!!.name, quantity = q, unit = "bag", rate = money(price), costRate = money(cost.getValue(i)),
                    discount = if (chance(4)) money(worth(q, price) * r.nextInt(20) / 100) else 0.0,
                    taxRate = if (how == 2 || how == 3 && r.nextBoolean()) rate else null, taxIncluded = if (how == 3) true else null)
            }
            val worths = lines.map { worth(it.quantity, coins(it.rate)) - coins(it.discount) }
            val sub = worths.sum(); val off = if (r.nextBoolean()) 0L else sub * r.nextInt(25) / 100
            fun share(w: Long) = BigDecimal(w).multiply(BigDecimal(sub - off)).divide(BigDecimal(sub), 20, RoundingMode.HALF_UP)
            val percent = BigDecimal.valueOf(rate); val hundred = BigDecimal(100)
            val inside = lines.zip(worths).map { (l, w) -> if (l.taxIncluded == true && l.taxRate != null) share(w).multiply(percent).divide(percent + hundred, 0, RoundingMode.HALF_UP).toLong() else 0L }
            val top = when (how) {
                1 -> BigDecimal(sub - off).multiply(percent).divide(hundred, 0, RoundingMode.HALF_UP).toLong()
                2 -> worths.sumOf { share(it).multiply(percent).divide(hundred, 0, RoundingMode.HALF_UP).toLong() }
                else -> 0L
            }
            val whole = chance(3); val exact = sub - off + top
            val total = if (whole) (exact + 50) / 100 * 100 else exact
            if (total == 0L) return "-"
            val paid = if (party == null) total else total * r.nextInt(101) / 100
            val m = way(); val inCash = if (m == PaymentMethod.CASH) paid else paid / 3
            val pays = listOf(PaymentMethod.CASH to inCash, (if (m == PaymentMethod.CASH) PaymentMethod.BANK else m) to paid - inCash).filter { it.second > 0 }
            val id = dao.postSale(Sale(partyId = party, customerName = party?.let { dao.getParty(it)!!.name }, timestamp = at(), subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, discountAmount = money(off),
                taxPercent = if (how == 1) rate else null), lines, pays.map { SalePayment(saleId = 0, method = it.first, amount = money(it.second)) }, roundToWhole = whole)
            assertEquals("the ticket's total", total, coins(dao.getSale(id)!!.grandTotal))
            val kept = LinkedHashMap<Long, Line>()
            dao.saleItems(id).forEachIndexed { n, l -> kept[l.id] = Line(l.productId!!, l.quantity, l.quantity, share(worths[n]) - BigDecimal(inside[n]) + BigDecimal(total - exact).multiply(BigDecimal(worths[n])).divide(BigDecimal(sub), 20, RoundingMode.HALF_UP), worth(l.quantity, cost.getValue(l.productId!!))) }
            val f = tell(Fact(clock, party, if (party == null) 0 else total - paid, total, paid, inCash, sum(lines.map { it.productId!! to -it.quantity }), sum(lines.map { it.productId!! to it.quantity })))
            tickets += Ticket(id, party, f, kept, sub - off - inside.sum() + (total - exact))   // rounded to a whole figure, the ticket earned that much more or less (BC-2902)
            return "ticket $total paid $paid tax=$how whole=$whole off=$off ${lines.map { "${it.quantity} x ${it.rate} - ${it.discount}" }}"
        }

        suspend fun comesBack(): String {
            // A return is given to the ticket's customer as he is now; a man made a supplier since still brings goods back.
            val t = tickets.filter { it.fact.live && it.lines.values.any { l -> l.left > 0 } }.ifEmpty { return "-" }.let(::any)
            val all = chance(3)
            val took = t.lines.filter { it.value.left > 0 && (all || r.nextBoolean()) }.mapValues { (_, l) -> if (all || l.left <= 0.25) l.left else (1 + r.nextInt((l.left * 4).toInt())) * 0.25 }
            if (took.isEmpty()) return "-"
            val sold = dao.saleItems(t.id); val ticket = dao.getSale(t.id)!!
            val rows = sold.filter { it.id in took }.map { SaleReturnItem(returnId = 0, saleItemId = it.id, productId = it.productId, itemName = it.itemName, quantity = took.getValue(it.id), rate = it.rate) }
            val value = coins(ReturnMath.totalFor(rows.map { l -> l.copy(rate = ReturnMath.paidRate(ticket, sold.first { it.id == l.saleItemId })) }, ticket, t.lines.mapValues { it.value.left }, dao.returnedTotalOfSale(t.id)))
            if (value == 0L) return "-"
            val m = way(); val hand = if (t.party == null) value else value * r.nextInt(101) / 100
            val id = dao.postReturn(SaleReturn(saleId = t.id, partyId = t.party, customerName = ticket.customerName, timestamp = at(), total = 0.0, refundMethod = m, refundAmount = money(hand), reason = "torn"), rows)
            assertEquals("the return's worth, the form's and the book's", value, coins(dao.getReturn(id)!!.total))
            took.forEach { (k, q) -> t.lines.getValue(k).left -= q }; t.returns++
            if (t.lines.values.all { it.left == 0.0 }) assertEquals("a ticket all brought back gives back what it cost him, no more", coins(ticket.grandTotal), coins(dao.returnedTotalOfSale(t.id)))
            val f = tell(Fact(clock, t.party, if (t.party == null) 0 else hand - value, cash = -cashOf(m, hand), goods = sum(rows.map { it.productId!! to it.quantity })))
            backs += Back(id, t, f, took)
            return "back $value, $hand by $m $took"
        }

        suspend fun void(): String {
            val counted = counts.maxOfOrNull { it.closedAt } ?: 0L
            if (r.nextBoolean() && backs.any { it.fact.live }) {
                val b = any(backs.filter { it.fact.live }); val open = b.fact.at > counted
                assertEquals("a counted day's return is not voided", open, dao.voidReturn(b.id, "typed wrong"))
                if (open) { b.fact.live = false; b.took.forEach { (k, q) -> b.ticket.lines.getValue(k).left += q }; b.ticket.returns-- }
                return "return voided=$open"
            }
            val t = tickets.filter { it.fact.live }.ifEmpty { return "-" }.let(::any); val may = t.returns == 0 && t.fact.at > counted
            assertEquals("a ticket of a counted day, or with goods back, is not voided", may, dao.voidSale(t.id, "typed wrong"))
            if (may) t.fact.live = false
            return "ticket voided=$may"
        }

        suspend fun bill(): String {
            val p = any(suppliers); val how = r.nextInt(4)   // credit (twice as often), cash, another way
            val lines = List(1 + r.nextInt(2)) { Triple(any(products), quantity(), some(90_000)) }
            val value = lines.sumOf { worth(it.second, it.third) }; val a = if (chance(4)) value + some(900) else value
            if (a == 0L) return "-"
            val t = at(); val cash = how == 2; val other = if (how == 3) PaymentMethod.BANK else null
            dao.insertSupplierBill(if (cash) null else LedgerEntry(partyId = p, amount = money(a), isGiven = false, entryNumber = "", timestamp = t),
                SupplierBill(partyId = p, billNumber = "B-$t", totalAmount = money(a), billDate = t, dueDate = t + 9 * DayMath.DAY, createdAt = t, isPaidInFull = how > 1),
                lines.map { (i, q, rate) -> BillItem(billId = 0, productName = "x", quantity = q, unit = "bag", rate = money(rate), productId = i) }, other)
            bills += dao.latestBillId() to tell(Fact(t, p, if (how < 2) -a else 0, cash = if (cash) -a else 0, goods = sum(lines.map { it.first to it.second })))
            return "bill $a how=$how"
        }

        suspend fun changedBill(): String {
            val (id, f) = bills.ifEmpty { return "-" }.let(::any)
            if (!f.live) { assertTrue(dao.restoreSupplierBill(id)); f.live = true; return "bill out of the bin" }
            val b = dao.getBill(id)!!
            when (r.nextInt(3)) {
                0 -> { dao.deleteSupplierBill(id, clock); f.live = false; return "bill binned" }
                1 -> { val a = some(); dao.editSupplierBill(b.copy(totalAmount = money(a)), b.billNumber); if (f.balance != 0L) f.balance = -a; if (f.cash != 0L) f.cash = -a; return "bill's total now $a" }
                else -> { val done = dao.billCashToCredit(id, b.billNumber); assertEquals("only a cash bill", f.cash != 0L, done); if (done) { f.balance = f.cash; f.cash = 0 }; return "cash bill to credit=$done" }
            }
        }

        suspend fun changedEntry(): String {
            val (id, f) = entries.ifEmpty { return "-" }.let(::any)
            if (!f.live) { dao.restoreEntryWithPair(id); f.live = true; return "entry out of the bin" }
            if (f.goods.isEmpty() && r.nextBoolean()) {
                val a = some(); val e = dao.getEntry(id)!!
                assertTrue(dao.updateEntryWithItemsAudited(e.copy(amount = money(a)), emptyList()))
                fun like(v: Long) = if (v > 0) a else if (v < 0) -a else 0
                f.balance = like(f.balance); f.received = like(f.received); f.cash = like(f.cash); f.sale = like(f.sale); return "entry now $a"
            }
            dao.deleteEntryAudited(id, null); f.live = false; return "entry binned"
        }

        suspend fun cheque(): String {
            if (cheques.isEmpty() || chance(2)) {
                val received = r.nextBoolean(); val p = any(if (received) customers else suppliers); val a = some()
                cheques += dao.insertChequeAudited(Cheque(partyId = p, amount = money(a), isReceived = received, chequeNumber = "%06d".format(cheques.size + 1), dueDate = clock + r.nextInt(5) * DayMath.DAY, createdAt = at()))
                return "cheque $a received=$received"
            }
            val id = any(cheques); val c = dao.getCheque(id)!!; val a = coins(c.amount)
            if (r.nextBoolean()) {
                val done = dao.clearCheque(id, "cleared", at())
                assertEquals("only a pending one clears", c.status == ChequeStatus.PENDING, done != null)
                if (done != null) tell(Fact(clock, c.partyId, if (c.isReceived) -a else a, received = if (c.isReceived && c.partyId in customers) a else 0))   // on the day it clears: a supplier's is his own money back
                return "cheque $a cleared=${done != null}"
            }
            if (c.status == ChequeStatus.PENDING && chance(3)) { assertTrue(dao.editPendingCheque(c.copy(amount = money(some())))); return "cheque put right" }
            val to = if (c.status == ChequeStatus.PENDING) any(listOf(ChequeStatus.BOUNCED, ChequeStatus.CANCELLED)) else null
            assertEquals("a cleared one is not moved by hand", c.status != ChequeStatus.CLEARED, dao.settleCheque(id, to, at())); return "cheque ${c.status} to $to"
        }

        suspend fun cashbook(): String {
            if (cashRows.isNotEmpty() && chance(3)) {
                val (id, f) = any(cashRows)
                if (!f.live) { assertTrue(dao.restoreFromBin("cashbook", id)); f.live = true; return "cash row out of the bin" }
                if (r.nextBoolean()) { assertTrue(dao.softDeleteOwnCashEntry(id)); f.live = false; return "cash row binned" }
                val a = some(); assertEquals(null, dao.editCashEntryAudited(dao.cashEntryById(id)!!.copy(amount = money(a))))
                if (f.cash != 0L) f.cash = if (f.cash > 0) a else -a; if (f.expense != 0L) f.expense = a; return "cash row now $a"
            }
            val a = some(); val m = way()
            if (chance(4)) {
                val who = dao.allStaffForBackup().firstOrNull()?.id ?: dao.insertStaff(Staff(name = "Test Helper", monthlySalary = 20_000.0))
                dao.insertStaffPaymentAudited(StaffPayment(staffId = who, amount = money(a), kind = Payroll.ADVANCE, timestamp = at()))
                tell(Fact(clock, null, cash = -a, expense = a)); return "staff $a"
            }
            val income = r.nextBoolean()
            val id = dao.insertCashEntryAudited(CashEntry(amount = money(a), isIncome = income, category = "Other", timestamp = at(), paymentMethod = m))
            cashRows += id to tell(Fact(clock, null, cash = cashOf(m, if (income) a else -a), expense = if (income) 0 else a)); return "cashbook $a $m in=$income"
        }

        /** The evening: the drawer is counted, a little out now and then, and (mostly) the next day begins. */
        suspend fun count(): String {
            if (counts.size == 8) return "-"
            val now = at(); val d = DayCloseMath.drawerByTheBooks(dao, now)
            assertEquals("what the drawer should hold", drawer(), coins(d.expected))
            val counted = maxOf(0L, drawer() + if (chance(3)) r.nextInt(2_000) - 1_000 else 0)
            val close = DayClose(day = DayCloseMath.businessDayOf(now), opening = d.last?.counted ?: 0.0, cashIn = d.cashIn, cashOut = d.cashOut, counted = money(counted), closedAt = now)
            dao.saveDayClose(close)
            counts.removeAll { it.day == close.day }; counts += close
            // A drawer counted before four in the morning is the evening before's (DayCloseMath.DAY_ENDS_HOUR): that day's report shows it.
            val z = ZReport.compute(dao, DayCloseMath.startOf(close.day), now + 1)
            assertEquals("the day report's drawer", coins(close.expected), coins(z.expectedCash!!)); assertEquals("short or over", counted - coins(close.expected), coins(z.variance!!))
            clock += if (chance(4)) 60_000 else 20 * 3_600_000L
            return "counted $counted"
        }

        fun drawer(): Long { val last = counts.maxByOrNull { it.closedAt }; return (last?.let { coins(it.counted) } ?: 0L) + facts.filter { it.live && it.at > (last?.closedAt ?: DayCloseMath.firstCountFrom(clock)) }.sumOf { it.cash } }

        suspend fun compare(label: String) {
            clock += 60_000
            val live = facts.filter { it.live }
            val balances = HashMap<Long, Long>(); live.forEach { f -> f.party?.let { balances.merge(it, f.balance, Long::plus) } }
            // What was sold stays sold (BC-2624), what he paid stays received (BC-2900) and what a supplier was given is no sale
            // (BC-2904, all the owner's, 23 Dec 2026), unless he says otherwise as the type is changed.
            val figures = GoldenLedger.agree(dao, clock, label, GoldenLedger.Want(
                balances = (customers + suppliers).associateWith { money(balances[it] ?: 0L) },
                get = money(balances.values.filter { it > 0 }.sum()), give = money(-balances.values.filter { it < 0 }.sum()),
                sales = money(live.sumOf { it.sale }), received = money(live.sumOf { it.received }),
                drawer = money(drawer()), expenses = money(live.sumOf { it.expense }), stock = sum(live.flatMap { it.goods.toList() })
            ))
            // The gross by hand: exact, but for the coin a line returned in parts may round to.
            var gross = BigDecimal(live.sumOf { it.margin }); var slack = 0
            for (t in tickets) if (t.fact.live) {
                if (t.returns == 0) gross += BigDecimal(t.revenue - t.lines.values.sumOf { it.cost })
                else for (l in t.lines.values) if (l.left > 0) {
                    gross += (l.revenue - BigDecimal(l.cost)).multiply(BigDecimal.valueOf(l.left)).divide(BigDecimal.valueOf(l.quantity), 20, RoundingMode.HALF_UP); slack += 2
                }
            }
            val out = kotlin.math.abs(gross.toDouble() - coins(figures.gross)); assertTrue("$label: gross profit by hand ${gross.toDouble() / 100}, the book ${figures.gross}", out <= slack + 0.01)
            GoldenRules.check(dao, clock, label, from)
            // Best sellers, by hand.
            val sold = sum(live.flatMap { it.sold.toList() })
            val names = dao.productsOnce().associate { it.name to it.id }
            assertEquals("$label: the best sellers by hand", sold.toSortedMap().toString(), dao.topProductsBetween(from, clock + 1, 100).associate { names.getValue(it.name) to it.qty }.toSortedMap().toString())
            // A counted day stays as it was counted.
            for (c in counts) { val kept = dao.dayCloseFor(c.day); assertNotNull(kept); assertEquals("$label: a counted day", listOf(c.expected, c.counted, c.difference), listOf(kept!!.expected, kept.counted, kept.difference)) }
        }
    }

    private companion object { const val ACTS = 30 }
}
