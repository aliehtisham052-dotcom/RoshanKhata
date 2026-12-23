package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.assertEquals
import java.io.File

/**
 * One source of truth (22 Dec 2026, BC-2300): [of] reads a book's every main figure by EACH road the screens read it by,
 * stops on the first two that differ, and hands back the one figure; [Want] is what the story comes to by hand (the audit's
 * golden ledgers' shape, invented names and sums only). [reopened] is the same book after a backup and a restore.
 *
 * Roads: a balance (Home's list, the khata's own sum, the statement's running balance, the bills list, dues by age, the raw
 * rows); sales (the sum, the sales report and its groups, Insights, the day report, the day book, the best customers, the
 * raw rows); money received (the sum, Insights, by party, the day book); the drawer (Close the day, the day report, the day
 * book, the raw rows); profit (Insights and the sales report); stock and its value (the stock list and the valuation).
 */
internal object GoldenLedger {

    data class Figures(
        /** By party id: positive, he owes the shop. */
        val balances: Map<Long, Double>,
        val get: Double, val give: Double,
        val sales: Double, val received: Double,
        val drawerIn: Double, val drawerOut: Double, val drawer: Double,
        val gross: Double, val expenses: Double,
        val stock: Map<Long, Double?>, val stockValue: Double,
        /** By bill id: what is still owed on it. */
        val onBills: Map<Long, Double>,
        val chequesIn: Double, val chequesOut: Double,
        /** By plan id, the open ones: left to pay. */
        val plansLeft: Map<Long, Double>
    )

    /** The figures worked out by hand; null: not said in this step (the roads must agree all the same). */
    data class Want(
        val balances: Map<Long, Double>? = null, val get: Double? = null, val give: Double? = null,
        val sales: Double? = null, val received: Double? = null, val drawer: Double? = null, val gross: Double? = null,
        val expenses: Double? = null, val stock: Map<Long, Double>? = null, val stockValue: Double? = null,
        val onBills: Map<Long, Double>? = null, val chequesIn: Double? = null, val chequesOut: Double? = null,
        val plansLeft: Map<Long, Double>? = null
    )

    fun same(what: String, want: Double, got: Double) = assertEquals(what, want, got, Money.halfCoin * 0.99)

    /** Everything between [from] and [now]; the drawer and "today" are [now]'s working day. Every row must be in [now]'s month. */
    suspend fun of(dao: KhataDao, now: Long, label: String, from: Long = MONEY_DAY - 10 * DayMath.DAY): Figures {
        val to = now + 1
        val parties = dao.partiesWithBalanceOnce()
        val live = parties.associateBy { it.id }
        val raw = dao.allEntriesForBackup().filter { !it.isDeleted && it.partyId in live }
        val goodsOn = dao.allEntryItemsForBackup().map { it.entryId }.toSet()
        val bills = dao.observeBills().first()
        fun signed(e: LedgerEntry) = if (e.isGiven) e.amount else -e.amount

        // ---- balances
        val aging = Aging.compute(dao, now)
        val aged = (aging.receivable.map { it.partyId to it.balance } + aging.payable.map { it.partyId to -it.balance }).toMap()
        for (p in parties) {
            val who = "$label: ${p.name}'s balance"
            same("$who, raw rows", p.balance, raw.filter { it.partyId == p.id }.sumOf(::signed))
            same("$who, the khata", p.balance, dao.liveBalance(p.id))
            same("$who, dues by age", p.balance, aged[p.id] ?: 0.0)
            bills.filter { it.partyId == p.id }.forEach { same("$who, the bills list", p.balance, it.supplierBalance) }
            // The statement, oldest first: the balance beside each row is the sum up to it, and the last one is his balance.
            var running = 0.0
            for ((e, _) in dao.observeEntriesWithItems(p.id).first().reversed()) {
                running += signed(e)
                same("$who, beside ${e.entryNumber}", running, dao.balanceThrough(p.id, e.timestamp, e.id))
            }
            same("$who, the statement's end", p.balance, running)
        }
        val sides = PartyTotals.of(parties.map { it.balance })
        same("$label: to get, dues by age", sides.get, aging.receivableTotals.sum())
        same("$label: to give, dues by age", sides.give, aging.payableTotals.sum())

        // ---- sales
        val sales = dao.salesTotalBetween(from, to)
        val report = SalesReport.compute(dao, from, to)
        val month = Insights.thisMonth(dao, now)
        val refunds = dao.allReturnsForBackup().mapNotNull { it.refundEntryId }.toSet()
        val tickets = dao.allSalesForBackup().filter { it.status == SaleStatus.DONE && !it.isDeleted && it.timestamp in from until to }
        val walkIns = tickets.filter { it.partyId == null }.sumOf { it.grandTotal }
        fun isSale(e: LedgerEntry) = e.isGiven && (live.getValue(e.partyId).isCustomer && e.entryKind == EntryKind.NORMAL || e.entryKind == EntryKind.SOLD) && !e.isQarzeHasna && e.id !in refunds
        same("$label: sales, raw rows", sales, raw.filter(::isSale).sumOf { it.amount } + walkIns)
        // The sales report leaves the government's tax and the round-off out (formula book D2): with them its revenue is the sales.
        val z0 = ZReport.compute(dao, from, to)
        same("$label: sales, the sales report, the tax and the round-off", sales, report.revenue + z0.tax + dao.roundOffBetween(from, to))
        same("$label: revenue, by item", report.revenue, report.byItem.sumOf { it.revenue })
        same("$label: revenue, by customer", report.revenue, report.byCustomer.sumOf { it.revenue })
        same("$label: revenue, by day", report.revenue, report.byDay.sumOf { it.revenue })
        same("$label: sales, Insights' month", sales, month.thisMonthTotal)
        same("$label: sales, the day report", sales, z0.salesTotal)
        same("$label: sales, the best customers and the walk-ins", sales, dao.topCustomersBetween(from, to, 1_000).sumOf { it.total } + walkIns)
        // The register lists goods: a sale written with none is not in it (salesRegister's own rule).
        same("$label: sales with goods, the register", raw.filter { isSale(it) && it.id in goodsOn }.sumOf { it.amount } + walkIns, dao.registerSales(from, to - 1, "difference", "walk-in").sumOf { it.amount })
        val book = DayBook.rows(dao, from, to)
        // The day book says what each party is now; what was sold to him before that carries its own mark (BC-2624).
        val soldBefore = raw.filter { it.entryKind == EntryKind.SOLD }.map { it.id }.toSet()
        same("$label: sales, the day book", sales,
            book.filter { it.kind == DayBook.Kind.GAVE && (it.customer || it.ref in soldBefore) && !it.loan && !it.opening && it.ref !in refunds }.sumOf { it.amount } + walkIns)
        // Each ticket on a khata is the khata's row, to the coin.
        for (t in tickets) t.ledgerEntryId?.let { id -> raw.firstOrNull { it.id == id }?.let { same("$label: ${t.saleNumber} on the khata", t.grandTotal, it.amount) } }

        // ---- money received
        val received = dao.customerReceivedBetween(from, to)
        val counterTakings = book.filter { it.kind == DayBook.Kind.CASH_IN && it.who == CashCategory.SALE }.sumOf { it.amount }
        val billRows = dao.allBillsForBackup().mapNotNull { it.ledgerEntryId }.toSet()
        same("$label: received, by customer", received, dao.customerReceivedByPartyBetween(from, to).sumOf { it.total } + counterTakings)
        same("$label: received, the day book", received,
            book.filter { it.kind == DayBook.Kind.GOT && it.customer && !it.opening && it.ref !in goodsOn && it.ref !in billRows }.sumOf { it.amount } + counterTakings)
        val today = DayMath.startOfDay(now)
        same("$label: today's sales, Insights", dao.salesTotalBetween(today, to), month.todayGiven)
        same("$label: today's money in, Insights", dao.customerReceivedBetween(today, to), month.todayReceived)

        // ---- the drawer
        val drawer = DayCloseMath.drawerByTheBooks(dao, now)
        val inHours = DayBook.rows(dao, drawer.from + 1, now + 1)
        val supplierMoney = raw.filter { it.entryKind == EntryKind.MONEY }.map { it.id }.toSet()
        fun cashbook(r: DayBook.Row) = r.method == null || r.method == PaymentMethod.CASH
        val bookIn = inHours.filter {
            it.kind == DayBook.Kind.CASH_IN && cashbook(it) ||
                it.kind == DayBook.Kind.GOT && it.method == PaymentMethod.CASH && (it.customer || it.ref in supplierMoney)
        }.sumOf { it.amount }
        val bookOut = inHours.filter {
            it.kind == DayBook.Kind.CASH_OUT && cashbook(it) || it.kind == DayBook.Kind.GAVE && it.method == PaymentMethod.CASH ||
                it.kind == DayBook.Kind.BILL_PAID || it.kind == DayBook.Kind.STAFF_PAID
        }.sumOf { it.amount }
        same("$label: cash in, the day book", drawer.cashIn, bookIn)
        same("$label: cash out, the day book", drawer.cashOut, bookOut)
        val z = ZReport.compute(dao, drawer.from + 1, now + 1)
        same("$label: cash in, the day report", drawer.cashIn, z.khataCashIn + z.cashbookIn)
        same("$label: cash out, the day report", drawer.cashOut, z.khataCashOut + z.cashbookOut + z.otherCashOut)

        // ---- profit
        val profit = Profit.between(dao, from, to)
        same("$label: gross profit, Insights and the sales report", profit.grossProfit, report.grossProfit)
        same("$label: expenses, Insights and the sales report", profit.expenses, report.expenses)
        same("$label: net profit", profit.netAfterExpenses, report.netProfit)
        same("$label: the profit page's sales", sales, profit.salesTotal)

        // ---- stock
        val stock = Stock.of(dao).associate { it.productId to it.onHand }
        val valuation = Valuation.compute(dao)
        for (r in valuation.rows) assertEquals("$label: ${r.name} on the shelf, the valuation", stock[r.productId] ?: 0.0, r.onHand ?: 0.0, 1e-6)
        same("$label: the stock's value", valuation.rows.sumOf { it.value ?: 0.0 }, valuation.total)

        // ---- bills, cheques, plans
        val onBills = BillOwed.onList(bills)
        for ((party, of) in bills.filter { !it.isPaidInFull }.groupBy { it.partyId }) {
            // The bills hold no more than the shop owes him, and all of it that they can.
            val owed = maxOf(0.0, -live.getValue(party).balance)
            same("$label: ${live.getValue(party).name}'s bills against his balance", minOf(owed, of.sumOf { it.totalAmount }), of.sumOf { onBills[it.id] ?: 0.0 })
        }
        val pending = dao.pendingChequesOnce()
        val listed = dao.observeCheques().first().filter { it.status == ChequeStatus.PENDING }
        same("$label: cheques to come, the cheque list", pending.filter { it.isReceived }.sumOf { it.amount }, listed.filter { it.isReceived }.sumOf { it.amount })
        for (c in dao.allChequesForBackup().filter { !it.isDeleted && it.partyId in live }) {
            // Cleared: one live khata row of its amount and side. Anything else: none.
            val row = c.ledgerEntryId?.let { id -> raw.firstOrNull { it.id == id } }
            if (c.status == ChequeStatus.CLEARED) {
                same("$label: cheque ${c.chequeNumber} on the khata", if (c.isReceived) -c.amount else c.amount, row?.let(::signed) ?: 0.0)
            } else assertEquals("$label: cheque ${c.chequeNumber} is not cleared, so it has no khata row", null, row)
        }
        val plans = dao.openPlansOnce()
        for (p in plans) same("$label: ${p.partyName}'s plan", dao.paidOnPlan(p.id), p.paidSoFar)

        return Figures(
            parties.associate { it.id to Money.round(it.balance) }, Money.round(sides.get), Money.round(sides.give),
            Money.round(sales), Money.round(received), Money.round(drawer.cashIn), Money.round(drawer.cashOut), Money.round(drawer.expected),
            Money.round(profit.grossProfit), Money.round(profit.expenses), stock.mapValues { (_, q) -> q?.let(Units::roundQty) }, Money.round(valuation.total),
            onBills.mapValues { Money.round(it.value) }, Money.round(pending.filter { it.isReceived }.sumOf { it.amount }),
            Money.round(pending.filter { !it.isReceived }.sumOf { it.amount }), plans.associate { it.id to Money.round(it.remaining) }
        )
    }

    /** The roads agree, and on the figure worked out by hand. */
    suspend fun agree(dao: KhataDao, now: Long, label: String, want: Want): Figures {
        val f = of(dao, now, label)
        fun check(what: String, w: Double?, got: Double) { if (w != null) same("$label: $what, by hand", w, got) }
        check("to get", want.get, f.get); check("to give", want.give, f.give)
        check("sales", want.sales, f.sales); check("received", want.received, f.received)
        check("the drawer", want.drawer, f.drawer); check("gross profit", want.gross, f.gross); check("expenses", want.expenses, f.expenses)
        check("the stock's value", want.stockValue, f.stockValue)
        check("cheques to come", want.chequesIn, f.chequesIn); check("cheques to go", want.chequesOut, f.chequesOut)
        want.balances?.forEach { (id, v) -> check("balance of party $id", v, f.balances[id] ?: 0.0) }
        want.stock?.forEach { (id, v) -> assertEquals("$label: product $id on the shelf, by hand", v, f.stock[id] ?: 0.0, 1e-6) }
        want.onBills?.let { assertEquals("$label: owed on the bills, by hand", it, f.onBills) }
        want.plansLeft?.let { assertEquals("$label: left on the plans, by hand", it, f.plansLeft) }
        return f
    }

    /** The book backed up and restored into a new one, read whole and then a page at a time: every figure as before. */
    suspend fun reopened(dao: KhataDao, now: Long, label: String, before: Figures) {
        val dir = java.nio.file.Files.createTempDirectory("rk-golden").toFile()
        try {
            val copy = File(dir, "copy.txt")
            copy.writer().use { BackupCodec.exportTo(dao, "Shop", JSONObject(), it) }
            for (paged in listOf(false, true)) {
                BackupCodec.pagedFromBytes = if (paged) 0L else Long.MAX_VALUE
                val db = DesktopDatabase.open(File(dir, "back-$paged.db"))
                try {
                    BackupCodec.restoreLedger(db.khataDao(), BackupCodec.parseFile(copy).second!!)
                    assertEquals("$label, restored (a page at a time: $paged)", before, of(db.khataDao(), now, "$label, restored"))
                } finally { db.close() }
            }
        } finally {
            BackupCodec.pagedFromBytes = BackupCodec.PAGED_RESTORE_BYTES
            dir.deleteRecursively()
        }
    }
}
