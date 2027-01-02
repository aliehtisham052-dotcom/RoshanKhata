package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.BookEngine.About
import com.innovation313.roshankhata.data.BookEngine.Fact
import com.innovation313.roshankhata.data.BookEngine.Plan
import com.innovation313.roshankhata.data.BookEngine.Side
import kotlinx.coroutines.flow.first

/**
 * The book's rows as [BookEngine] reads them (1 Jan 2027). Reads only. Each subject keeps the rule of the screen that shows the same
 * figure, and BookFactsAgreeTest holds the two together: sales are [KhataDao.salesTotalBetween]'s, payments
 * [KhataDao.customerReceivedBetween]'s, expenses [KhataDao.cashbookExpensesBetween]'s, bills [KhataDao.purchaseBillTotals]'s.
 *
 * A record's goods lines go at their own money, and what the record was written for over or under them (a discount, a round-off) stays
 * as one more fact of it with no goods, so every sum over whole records equals the book.
 */
object BookFacts {

    /** [plan] over this book as of [now]. A figure of money needs the reports' permission, the staff's the owner's. */
    suspend fun answer(dao: KhataDao, plan: Plan, now: Long): BookEngine.Answer {
        if (generateSequence(plan) { it.butNot }.any { it.about == About.REASON }) return BookEngine.Answer.NotWritten
        return BookEngine.answer(plan, forPlan(dao, plan, now) ?: return BookEngine.Answer.Refused)
    }

    /** The rows [plan] is answered from, read once; null where whoever is signed in may not see them. */
    suspend fun forPlan(dao: KhataDao, plan: Plan, now: Long): List<Fact>? {
        val needed = generateSequence(plan) { it.butNot }.map { it.about }.toSet()
        if (!AnswerGate.reports()) return null
        if ((About.ATTENDANCE in needed || About.STAFF_PAY in needed) && !AnswerGate.staff()) return null
        return needed.flatMap { read(dao, it, now) }
    }

    /** One goods line of a sale, a bill or goods back ([KhataDao.factSaleLines] and its sisters); [total] is its whole record's money. */
    data class GoodsLine(
        val record: Long, val walkIn: Boolean, val at: Long, val total: Double,
        val whoId: Long?, val who: String?, val isCustomer: Boolean, val village: String?,
        val itemId: Long?, val item: String?, val company: String?, val category: String?,
        val quantity: Double?, val unit: String?, val rate: Double?, val off: Double
    )

    /** One payment a customer made ([KhataDao.factPayments]). */
    data class Paid(val record: Long, val walkIn: Boolean, val at: Long, val amount: Double, val whoId: Long?, val who: String?, val village: String?)

    /** A live party with what stands between him and the shop ([KhataDao.factParties]). */
    data class Person(val id: Long, val name: String, val village: String?, val isCustomer: Boolean, val balance: Double)

    suspend fun read(dao: KhataDao, about: About, now: Long): List<Fact> = when (about) {
        About.BALANCE -> dao.factParties().filter { Money.isPositive(Math.abs(it.balance)) }.map {
            Fact(about, "p${it.id}", amount = Money.round(Math.abs(it.balance)), whoId = it.id, who = it.name, customer = it.isCustomer,
                village = it.village, side = if (it.balance > 0) Side.IN else Side.OUT)
        }
        About.PEOPLE -> dao.factParties().map {
            Fact(about, "p${it.id}", whoId = it.id, who = it.name, customer = it.isCustomer, village = it.village)
        }
        About.PAYMENT -> dao.factPayments().map {
            Fact(about, (if (it.walkIn) "c" else "t") + it.record, it.at, it.amount, whoId = it.whoId, who = it.who, village = it.village, side = Side.IN)
        }
        About.SALE -> goods(about, dao.factSaleLines())
        About.PURCHASE -> goods(about, dao.factBillLines())
        About.RETURN -> goods(about, dao.factReturnLines())
        About.EXPENSE -> dao.cashbookRowsBetween(Long.MIN_VALUE, Long.MAX_VALUE).filter { !it.isIncome && !(it.category == "Return" && it.saleId != null) }
            .map { Fact(about, "c${it.id}", it.timestamp, it.amount, category = it.category, side = Side.OUT) }
        About.CHEQUE -> {
            val people = dao.factParties().associateBy { it.id }
            dao.observeCheques().first().map {
                Fact(about, "q${it.id}", it.dueDate, it.amount, whoId = it.partyId, who = it.partyName, customer = people[it.partyId]?.isCustomer ?: true,
                    village = people[it.partyId]?.village, side = if (it.isReceived) Side.IN else Side.OUT, status = it.status)
            }
        }
        About.INSTALMENT -> {
            val people = dao.factParties().associateBy { it.id }
            val today = DayMath.startOfDay(now)
            dao.openPlansOnce().filter { Money.isPositive(it.remaining) }.map {
                val due = it.nextDueDate
                Fact(about, "l${it.id}", due, minOf(it.installmentAmount ?: it.remaining, it.remaining), whoId = it.partyId, who = it.partyName,
                    village = people[it.partyId]?.village, side = Side.IN, status = if (due != null && due < today) MISSED else AHEAD)
            }
        }
        About.ATTENDANCE -> {
            val staff = dao.staffCardsOnce().associateBy { it.id }
            PlainDay.marks(dao.allAttendanceForBackup()).mapNotNull { a ->
                staff[a.staffId]?.let { Fact(about, "a${a.id}", a.day, whoId = it.id, who = it.name, customer = false, status = a.status) }
            }
        }
        About.STAFF_PAY -> dao.staffCardsOnce().flatMap { s ->
            dao.staffPaymentsBetween(s.id, Long.MIN_VALUE, Long.MAX_VALUE).first().map {
                Fact(about, "s${it.id}", it.timestamp, it.amount, whoId = s.id, who = s.name, customer = false, side = Side.OUT, status = it.kind)
            }
        }
        About.STOCK -> {
            val products = dao.productsOnce().associateBy { it.id }
            Stock.of(dao).mapNotNull { s ->
                val p = products[s.productId] ?: return@mapNotNull null
                Fact(about, "g${s.productId}", quantity = s.onHand, unit = s.boughtUnit ?: s.soldUnit ?: p.defaultUnit, itemId = p.id, item = p.name,
                    company = p.company, category = p.category)
            }
        }
        // What the shop paid its suppliers: their "I gave" that is money (no goods, no bill, no opening balance, no sale made to them),
        // and a bill paid for on the spot, which writes no khata entry.
        About.PAID_OUT -> {
            val suppliers = dao.factParties().filter { !it.isCustomer }.associateBy { it.id }
            val given = LedgerLines.of(dao, suppliers.keys.toList()).filter { it.isGiven && !it.isOpening && !it.isBill && !it.isQarzeHasna }
            val money = given.map { it.partyId }.distinct().flatMapTo(HashSet()) { dao.moneyEntryIds(it) }
            val sold = if (given.isEmpty()) emptySet() else dao.factSaleLines().filter { !it.walkIn }.mapTo(HashSet()) { it.record }
            given.filter { it.id in money && it.id !in sold }.map {
                Fact(about, "t${it.id}", it.timestamp, it.amount, whoId = it.partyId, who = suppliers[it.partyId]?.name, customer = false,
                    village = suppliers[it.partyId]?.village, side = Side.OUT)
            } + dao.observeBills().first().filter { it.isPaidInFull && it.ledgerEntryId == null }.map {
                Fact(about, "b${it.id}", it.billDate, it.totalAmount, whoId = it.partyId, who = it.partyName, customer = false, side = Side.OUT)
            }
        }
        About.PAID_BACK -> {
            val suppliers = dao.factParties().filter { !it.isCustomer }.associateBy { it.id }
            val got = LedgerLines.of(dao, suppliers.keys.toList()).filter { !it.isGiven && !it.isOpening && !it.isBill }
            got.filter { dao.getEntry(it.id)?.entryKind == EntryKind.MONEY }.map {
                Fact(about, "t${it.id}", it.timestamp, it.amount, whoId = it.partyId, who = suppliers[it.partyId]?.name, customer = false,
                    village = suppliers[it.partyId]?.village, side = Side.IN)
            }
        }
        About.JOINED -> dao.allPartiesForBackup().filter { !it.isDeleted }.map {
            Fact(about, "p${it.id}", it.createdAt, whoId = it.id, who = it.name, customer = it.isCustomer, village = it.village)
        }
        // A day a debtor named, or his plan's next; and the due day of a supplier's bill still owed. The book keeps the day, never a sum.
        About.PROMISE -> {
            val today = DayMath.startOfDay(now)
            val people = dao.factParties().associateBy { it.id }
            val bills = dao.observeBills().first()
            val owed = BillOwed.onList(bills)
            dao.observePromises().first().mapNotNull { p ->
                val who = people[p.partyId]?.takeIf { Money.isPositive(it.balance) } ?: return@mapNotNull null
                Fact(about, "p${p.partyId}", p.due, Money.round(who.balance), whoId = who.id, who = who.name, customer = who.isCustomer, village = who.village,
                    side = Side.IN, status = if (p.due < today) MISSED else AHEAD)
            } + bills.mapNotNull { b ->
                val due = b.dueDate ?: return@mapNotNull null
                val left = owed[b.id]?.takeIf { BillOwed.stillOwed(it) } ?: return@mapNotNull null
                Fact(about, "b${b.id}", due, Money.round(left), whoId = b.partyId, who = b.partyName, customer = false, side = Side.OUT, status = if (due < today) MISSED else AHEAD)
            }
        }
        // A batch by its expiry day, with what is left of it on the shelf.
        About.EXPIRY -> {
            val batches = dao.batchRowsOnce()
            val lots = Fefo.allLots(dao, rows = batches)
            val products = dao.productsOnce().associateBy { it.id }
            // The register names the supplier; his id where one supplier alone has that name.
            val suppliers = dao.factParties().filter { !it.isCustomer }.groupBy { it.name }
            batches.mapNotNull { b ->
                val day = b.expiryDate ?: return@mapNotNull null
                val left = lots[b.itemId]?.left?.takeIf { it > 1e-6 } ?: return@mapNotNull null
                Fact(about, "x${b.itemId}", day, 0.0, left, lots[b.itemId]?.unit ?: b.unit, whoId = suppliers[b.partyName]?.singleOrNull()?.id, who = b.partyName, customer = false, itemId = b.productId, item = b.productName,
                    company = b.company, category = b.productId?.let { products[it]?.category }, status = if (day < DayMath.startOfDay(now)) MISSED else AHEAD)
            }
        }
        About.ORDER -> {
            val products = dao.productsOnce().associateBy { it.id }
            val lines = dao.allOrderItemsForBackup().filter { !it.isDeleted }.groupBy { it.orderId }
            dao.observeOrders().first().flatMap { o ->
                val waits = if (o.status == OrderStatus.RECEIVED || o.status == OrderStatus.CLOSED) CAME else WAITING
                val bare = Fact(about, "o${o.id}", o.timestamp, whoId = o.partyId, who = o.partyName, customer = false, status = waits)
                lines[o.id].orEmpty().map { l ->
                    val p = l.productId?.let { products[it] }
                    bare.copy(amount = Money.round(l.lineTotal ?: 0.0), quantity = l.quantity, unit = l.unit, rate = l.rate, itemId = l.productId, item = p?.name ?: l.itemName,
                        company = p?.company, category = p?.category)
                }.ifEmpty { listOf(bare) }
            }
        }
        About.REASON -> emptyList()
    }

    /** An order still to come, and one that arrived or was closed. */
    const val WAITING = 0
    const val CAME = 1

    /** An instalment whose day has passed unpaid (a promise broken, a batch past its date), and one still to come. */
    const val MISSED = 1
    const val AHEAD = 0

    private fun goods(about: About, lines: List<GoodsLine>): List<Fact> = lines.groupBy { it.walkIn to it.record }.flatMap { (key, rows) ->
        val record = (if (key.first) "w" else "t") + key.second
        val one = rows.first()
        val side = if (about == About.SALE) Side.IN else Side.OUT
        val named = rows.filter { it.item != null || it.itemId != null || it.quantity != null }
        // A single line is worth what its record was written for; of several, each its own quantity at its own rate.
        val out = named.map { l ->
            val worth = if (named.size == 1) l.total else Money.round((l.quantity ?: 0.0) * (l.rate ?: 0.0) - l.off)
            Fact(about, record, l.at, worth, l.quantity, l.unit, l.rate, l.whoId, l.who, l.isCustomer, l.village, l.itemId, l.item, l.company, l.category, side)
        }
        val rest = Money.round(one.total - out.sumOf { it.amount })
        if (out.isNotEmpty() && !Money.isPositive(Math.abs(rest))) out
        else out + Fact(about, record, one.at, rest, whoId = one.whoId, who = one.who, customer = one.isCustomer, village = one.village, side = side)
    }
}
