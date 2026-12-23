package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import java.util.Locale

/**
 * What must hold in ANY book, whatever was done to it (BC-2620, 23 Dec 2026). [GoldenLedger] reads one figure by every road;
 * this asks the rules that stand between figures: a cheque is money once, a bill is paid or due and nothing else, a day's
 * figures add up to the days', a counted day stays as it was counted, a product is one row whatever it was called.
 */
internal object GoldenRules {

    private fun same(what: String, want: Double, got: Double) = GoldenLedger.same(what, want, got)

    /** Every row of the book must be in [from, now]. */
    suspend fun check(dao: KhataDao, now: Long, label: String, from: Long) {
        val to = now + 1
        val parties = dao.partiesWithBalanceOnce()
        val balance = parties.associate { it.id to it.balance }

        // ---- what everyone owes is what was given less what was got
        same("$label: given less got, and the balances", parties.sumOf { it.balance }, dao.givenBetween(from, to) - dao.receivedBetween(from, to))

        // ---- a cheque is money once: to come while it is pending, on the khata once it is cleared, nowhere when it bounced
        val cheques = dao.allChequesForBackup().filter { !it.isDeleted && it.partyId in balance }
        val pending = cheques.filter { it.status == ChequeStatus.PENDING }
        val (ahead, _) = CashFlow.load(dao, parties)
        fun coming(k: CashFlow.Kind) = ahead.filter { it.kind == k }
        same("$label: cheques to come, the cash flow", pending.filter { it.isReceived }.sumOf { it.amount }, coming(CashFlow.Kind.CHEQUE_IN).sumOf { it.amount })
        same("$label: cheques to go, the cash flow", pending.filter { !it.isReceived }.sumOf { it.amount }, coming(CashFlow.Kind.CHEQUE_OUT).sumOf { it.amount })
        val byCheque = dao.allEntriesForBackup().filter { !it.isDeleted && it.partyId in balance && it.paymentMethod == PaymentMethod.CHEQUE }.associateBy { it.id }
        val cleared = cheques.filter { it.status == ChequeStatus.CLEARED }.map { it.ledgerEntryId }
        assertEquals("$label: each cleared cheque has a khata row of its own", cleared.size, cleared.filter { it in byCheque }.toSet().size)

        // ---- a supplier's bills: paid, or due, or promised by a cheque
        val bills = dao.observeBills().first()
        val due = BillOwed.onList(bills)
        for (b in bills) if (b.isPaidInFull) assertEquals("$label: bill ${b.billNumber} was paid at once, nothing is due on it", null, due[b.id])
        for ((party, credit) in bills.filter { !it.isPaidInFull }.groupBy { it.partyId }) {
            val who = "$label: ${credit.first().partyName}'s"
            val total = credit.sumOf { it.totalAmount }
            val owed = maxOf(0.0, -balance.getValue(party))
            val dueNow = credit.sumOf { due[it.id] ?: 0.0 }
            same("$who bills, paid and due", total, dueNow + maxOf(0.0, total - owed))
            for (b in credit) same("$who bill ${b.billNumber} is never due for more than it is", maxOf(0.0, (due[b.id] ?: 0.0) - b.totalAmount), 0.0)
            // The same debt is not said as a bill and as a cheque (the undated bills are only counted, so this asks dated ones).
            val written = pending.filter { !it.isReceived && it.partyId == party }.sumOf { it.amount }
            if (credit.all { it.dueDate != null })
                same("$who debt on the cash flow, bills beside cheques", minOf(total, maxOf(0.0, owed - written)), coming(CashFlow.Kind.BILL).filter { it.partyId == party }.sumOf { it.amount })
        }

        // ---- the purchase register is the bills less what went back
        val listed = dao.registerPurchases(from, now, "difference", "no items", "sent back")
            .sumOf { (LineMath.lineTotal(kotlin.math.abs(it.quantity), it.rate) ?: 0.0) * if (it.quantity < 0) -1 else 1 }
        same("$label: the purchase register", bills.sumOf { it.totalAmount } - dao.sentBackTotals(from, now).sumOf { it.total }, listed)

        // ---- the cashbook's two totals are its rows
        val cash = dao.cashbookRowsBetween(from, to)
        val (cashIn, cashOut) = CashTotals.soFar(dao, now)
        same("$label: the cashbook's money in", cash.filter { it.isIncome }.sumOf { it.amount }, cashIn)
        same("$label: the cashbook's money out", cash.filter { !it.isIncome }.sumOf { it.amount }, cashOut)

        // ---- a product is one row whatever it was called (the owner's rule), a unit apart
        fun once(where: String, names: List<String>) = assertEquals("$label: $where, one row a product", names.map { it.trim().lowercase(Locale.ROOT) }.distinct().sorted(), names.map { it.trim().lowercase(Locale.ROOT) }.sorted())
        val best = dao.topProductsBetween(from, to, 1_000)
        once("the best sellers", best.map { it.name + " / " + it.unit })
        val present = dao.productsOnce().associate { it.id to it.name }
        val report = SalesReport.compute(dao, from, to)
        val named = report.lines.filter { it.productId != null }.groupBy { it.productId!! }
        for ((id, ls) in named) assertEquals("$label: ${present[id]} in the sales report goes by one name", listOf(present[id]), ls.map { it.itemName }.distinct())
        for (p in best) {
            val id = present.entries.firstOrNull { it.value.equals(p.name, ignoreCase = true) }?.key ?: continue
            assertEquals("$label: ${p.name} sold, the best sellers and the sales report", p.qty, named[id].orEmpty().filter { it.unit == p.unit }.sumOf { it.quantity }, 1e-6)
        }

        // ---- the products' profits add up to the gross
        val profit = Profit.between(dao, from, to)
        same("$label: the products' profit", profit.grossProfit, profit.products.sumOf { it.profit })
    }

    /** The whole of [from, now] day by day: each day's own report, added, is the one report over all of them. */
    suspend fun dayByDay(dao: KhataDao, now: Long, label: String, from: Long) {
        var a = DayMath.startOfDay(from)
        val whole = ZReport.compute(dao, a, now + 1)
        val profit = Profit.between(dao, a, now + 1)
        val received = dao.customerReceivedBetween(a, now + 1)
        val days = ArrayList<ZReport>(); var gross = 0.0; var got = 0.0
        while (a <= now) {
            val b = minOf(DaySpans.dayStartAfter(a, 1), now + 1)
            days += ZReport.compute(dao, a, b); gross += Profit.between(dao, a, b).grossProfit; got += dao.customerReceivedBetween(a, b)
            a = b
        }
        fun all(what: String, of: (ZReport) -> Double) = same("$label: $what, day by day", of(whole), days.sumOf(of))
        all("sales") { it.salesTotal }; all("tax") { it.tax }; all("returns") { it.returnsTotal }; all("on account") { it.onAccount }
        all("cash in") { it.khataCashIn + it.cashbookIn }; all("cash out") { it.khataCashOut + it.cashbookOut + it.otherCashOut }
        same("$label: gross profit, day by day", profit.grossProfit, gross)
        same("$label: received, day by day", received, got)
        // The day report's profit is the counter's: the same tickets' profit on the sales report's own lines.
        whole.profit?.let { z ->
            val sold = SoldLines.spread(dao.soldLinesBetween(whole.from, whole.to)); val back = ReturnedLines.spread(dao, dao.returnedLinesBetween(whole.from, whole.to))
            same("$label: the counter's profit, the day report and the sales report", sold.sumOf { it.revenue - it.cost!! } - back.sumOf { it.revenue - it.cost!! }, z)
        }
    }
}
