package com.innovation313.roshankhata.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * The arithmetic of Hudhud's customer rankings and counts (4 Dec 2026, the owner's D57, D59 and D61, Owner Set cards 33, 35 and 37),
 * kept apart from the book so the plain-Kotlin harness tests it: [AnswerFacts.rank] and [AnswerFacts.tally] read the rows and hand
 * them here. Every function only reads what it is given.
 *
 * - [season]: D51's season — Rabi 1 Oct-31 Mar, Kharif 1 Apr-30 Sep — from its first day to the end of today.
 * - [quickest]: who pays quickest — each customer's average days from a credit to its payment, over his last [RECENT] credits paid
 *   back in full (the Payment Radar's lots, oldest credit paid first); fewer than [MIN_PAID_BACK] is no habit and is left out.
 * - [buyers]: goods bought in a span — sale value (or only its credit part), the distinct items, the entries.
 * - [unpaidLong]: D49's "not paid": a balance to get, owed for over [UNPAID_DAYS] days, with no payment in the last [UNPAID_DAYS].
 * - [best]: D57 — the [buyers] by value with every [unpaidLong] customer left out.
 * - [byItem]: D59's one item — by its own unit, money beside; quantities in another unit are never added to it.
 * - [active]: the most entries in a span (a cash sale's two lines are one dealing).
 */
object HudhudRanks {

    /** How many are shown. */
    const val TOP = 3

    /** D49: "kaafi dinon se" is 30 days. */
    const val UNPAID_DAYS = 30

    /** Credits paid back before a customer's pace is told (the Payment Radar's own MIN_REPAID). */
    const val MIN_PAID_BACK = 3

    /** The newest credits paid back that his pace is taken from (the Payment Radar's own RECENT). */
    const val RECENT = 12

    private const val DAY = 24L * 60 * 60 * 1000

    /** A season: [from, to), and whether it is Rabi. */
    data class Season(val from: Long, val to: Long, val rabi: Boolean)

    /** The season [now] is in, from its first day to the end of today (D51). */
    fun season(now: Long, tz: TimeZone = TimeZone.getDefault()): Season {
        val c = Calendar.getInstance(tz).apply { timeInMillis = now }
        val month = c.get(Calendar.MONTH)
        val rabi = month >= Calendar.OCTOBER || month <= Calendar.MARCH
        val startYear = if (rabi && month <= Calendar.MARCH) c.get(Calendar.YEAR) - 1 else c.get(Calendar.YEAR)
        val start = Calendar.getInstance(tz).apply {
            clear()
            set(startYear, if (rabi) Calendar.OCTOBER else Calendar.APRIL, 1, 0, 0, 0)
        }.timeInMillis
        val endOfToday = Calendar.getInstance(tz).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis
        return Season(start, endOfToday, rabi)
    }

    // ------------------------------------------------------------------------------------------------ the quickest payer

    /** One customer's pace: average days from credit to payment, over [counted] credits paid back. */
    data class Pace(val id: Long, val avgDays: Double, val counted: Int)

    /**
     * Quickest first: [repaid] is each customer's days per credit paid back, oldest first (PaymentRadar.book's repaidDays). Ties: more
     * credits counted first (a longer record), then the id, so the same book always answers the same.
     */
    fun quickest(repaid: Map<Long, List<Int>>, min: Int = MIN_PAID_BACK, recent: Int = RECENT): List<Pace> =
        repaid.mapNotNull { (id, days) ->
            val last = days.takeLast(recent)
            if (last.size < min) null else Pace(id, last.average(), last.size)
        }.sortedWith(compareBy<Pace> { it.avgDays }.thenByDescending { it.counted }.thenBy { it.id })

    /** Days as said: one decimal, the trailing ".0" dropped ("4", "4.5"). */
    fun days(avg: Double): String {
        val r = Math.round(avg * 10) / 10.0
        return if (r == Math.floor(r)) r.toLong().toString() else String.format(Locale.ROOT, "%.1f", r)
    }

    // ------------------------------------------------------------------------------------------------ goods bought

    /**
     * One customer sale line as the book holds it (KhataDao.customerSaleLinesBetween): the entry, what was paid at once against it
     * ([paidNow], a cash sale's own payment), and one of its goods lines (none: [itemName] and [productId] null).
     */
    data class SaleLine(
        val entryId: Long,
        val partyId: Long,
        val timestamp: Long,
        val amount: Double,
        val paidNow: Double,
        val productId: Long?,
        val itemName: String?,
        val quantity: Double?,
        val unit: String?,
        val rate: Double?,
        val isBonus: Boolean?
    )

    /** One customer's buying: [value] of goods, [items] distinct, over [entries]. */
    data class Buyer(val id: Long, val value: Double, val items: Int, val entries: Int)

    /** The money of an entry that counts: all of it, or with [credit] only what was not paid at once. */
    private fun counted(amount: Double, paidNow: Double, credit: Boolean): Double =
        if (credit) (amount - paidNow).coerceAtLeast(0.0) else amount

    /** Customers by the value of goods bought (each entry once, whatever its goods lines), the largest first. */
    fun buyers(lines: List<SaleLine>, credit: Boolean = false): List<Buyer> =
        lines.groupBy { it.partyId }.mapNotNull { (id, rows) ->
            val entries = rows.groupBy { it.entryId }.mapValues { (_, l) -> counted(l.first().amount, l.first().paidNow, credit) }
                .filterValues { Money.isPositive(it) }
            if (entries.isEmpty()) return@mapNotNull null
            val items = rows.filter { it.entryId in entries.keys }.mapNotNull { r -> r.productId?.let { "p$it" } ?: itemKey(r.itemName) }.toSet()
            Buyer(id, entries.values.sum(), items.size, entries.size)
        }.sortedWith(compareByDescending<Buyer> { it.value }.thenBy { it.id })

    private fun itemKey(name: String?): String? = name?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }?.let { "n$it" }

    /** A ledger line, as much as [unpaidLong] and [active] read. */
    data class Move(val id: Long, val partyId: Long, val timestamp: Long, val amount: Double, val isGiven: Boolean,
                    val pairedEntryId: Long? = null, val isOpening: Boolean = false)

    /**
     * D49's not paid: a balance to get today, owed without a break for over [UNPAID_DAYS] days (the balance last rose from nothing
     * before then), and no payment in the last [UNPAID_DAYS] days. An opening balance brought in is debt but no payment.
     */
    fun unpaidLong(moves: List<Move>, now: Long): Set<Long> {
        val cut = now - UNPAID_DAYS * DAY
        val out = HashSet<Long>()
        for ((id, rows) in moves.groupBy { it.partyId }) {
            var balance = 0.0
            var owedSince: Long? = null
            var lastPaid: Long? = null
            for (r in rows.sortedWith(compareBy<Move> { it.timestamp }.thenBy { if (it.isGiven) 0 else 1 })) {
                val before = balance
                balance += if (r.isGiven) r.amount else -r.amount
                if (!r.isGiven && !r.isOpening) lastPaid = r.timestamp
                when {
                    !Money.isPositive(balance) -> owedSince = null
                    !Money.isPositive(before) -> owedSince = r.timestamp
                }
            }
            val since = owedSince ?: continue
            if (since < cut && (lastPaid == null || lastPaid < cut)) out += id
        }
        return out
    }

    /** D57: the buyers by value with those [late] left out ([unpaidLong]); how many were left out is [Best.leftOut]. */
    data class Best(val rows: List<Buyer>, val leftOut: Int)

    fun best(buyers: List<Buyer>, late: Set<Long>): Best =
        Best(buyers.filter { it.id !in late }, buyers.count { it.id in late })

    // ------------------------------------------------------------------------------------------------ one item

    /** One customer's take of the item: [qty] in the ranked unit, [value] of those lines (null: no line had a rate). */
    data class ItemBuyer(val id: Long, val qty: Double, val value: Double?)

    /** The ranking of one item in [unit]; [otherUnits] are the other units it was sold in, never added to it. */
    data class ItemRank(val unit: String?, val rows: List<ItemBuyer>, val otherUnits: List<String>)

    private fun unitKey(u: String?): String = u?.trim()?.lowercase(Locale.ROOT).orEmpty()

    /**
     * The customers who took the item ([goods]: its product ids), most first, in one unit: the product's own unit [ownUnit] when it
     * was sold in it, else the unit most of its lines are in. With [credit], only entries not paid at once in full.
     */
    fun byItem(lines: List<SaleLine>, goods: Set<Long>, ownUnit: String?, credit: Boolean = false): ItemRank {
        val mine = lines.filter { it.productId != null && it.productId in goods && it.quantity != null && it.quantity > 0.0 }
            .filter { !credit || Money.isPositive(it.amount - it.paidNow) }
        if (mine.isEmpty()) return ItemRank(ownUnit, emptyList(), emptyList())
        val byUnit = mine.groupBy { unitKey(it.unit) }
        val key = unitKey(ownUnit).takeIf { it in byUnit.keys }
            ?: byUnit.entries.sortedWith(compareByDescending<Map.Entry<String, List<SaleLine>>> { it.value.size }.thenBy { it.key }).first().key
        val shown = byUnit.getValue(key)
        val rows = shown.groupBy { it.partyId }.map { (id, l) ->
            val priced = l.filter { it.isBonus != true && it.rate != null }
            ItemBuyer(id, l.sumOf { it.quantity ?: 0.0 }, if (priced.isEmpty()) null else priced.sumOf { (it.quantity ?: 0.0) * (it.rate ?: 0.0) })
        }.sortedWith(compareByDescending<ItemBuyer> { it.qty }.thenBy { it.id })
        val others = byUnit.keys.filter { it != key }.map { k -> byUnit.getValue(k).first().unit?.trim().orEmpty().ifEmpty { "-" } }.sorted()
        return ItemRank(shown.first().unit?.trim()?.takeIf { it.isNotEmpty() }, rows, others)
    }

    // ------------------------------------------------------------------------------------------------ the most active

    /**
     * Customers by the number of their dealings in [from, to): every entry, a cash sale's two lines (each pointing at the other)
     * counted once, an opening balance not counted. The most first.
     */
    fun active(moves: List<Move>, from: Long, to: Long): List<Pair<Long, Int>> {
        val inSpan = moves.filter { it.timestamp in from until to && !it.isOpening }
        val ids = inSpan.map { it.id }.toSet()
        val counted = inSpan.filter { m -> val other = m.pairedEntryId; other == null || other !in ids || m.id < other }
        return counted.groupingBy { it.partyId }.eachCount().toList()
            .sortedWith(compareByDescending<Pair<Long, Int>> { it.second }.thenBy { it.first })
    }

    // ------------------------------------------------------------------------------------------------ counts (D61)

    /** Customers by their balance: to get, nothing either way, paid ahead. */
    data class CustomerCounts(val all: Int, val toGet: Int, val zero: Int, val ahead: Int)

    fun customerCounts(balances: List<Double>): CustomerCounts = CustomerCounts(
        balances.size, balances.count { Money.isPositive(it) }, balances.count { !Money.isNotZero(it) }, balances.count { Money.isNegative(it) }
    )

    /** A product as [StockCounts] reads it: in stock when any of its shelves holds more than nothing. */
    data class Shelf(val id: Long, val onHand: Double?)

    /**
     * "180 cheezein stock mein hain (kul 240 darj, 60 khatam)": in stock, listed, out, and [unknown] — a product whose shelf the book
     * cannot state (bought and sold in two units it cannot convert, [Stock.ProductStock.onHand] null) is neither, and is said apart.
     */
    data class StockCounts(val inStock: Int, val listed: Int, val out: Int, val unknown: Int = 0)

    fun stockCounts(listed: Set<Long>, shelves: List<Shelf>): StockCounts {
        val mine = shelves.filter { it.id in listed }
        val held = heldIds(mine)
        val unknown = mine.filter { it.onHand == null && it.id !in held }.map { it.id }.toSet()
        return StockCounts(held.size, listed.size, listed.size - held.size - unknown.size, unknown.size)
    }

    /** The products with something on any of their shelves. */
    fun heldIds(shelves: List<Shelf>): Set<Long> = shelves.filter { (it.onHand ?: 0.0) > QTY_ZERO }.map { it.id }.toSet()

    /** Below this a shelf is empty (a quantity, not money: Units keeps three decimals). */
    private const val QTY_ZERO = 0.0005

    /** "Sulphur kitni companiyon ka hai": distinct companies of the products given, and how many have none written. */
    data class Companies(val names: List<String>, val noCompany: Int)

    fun companies(products: List<Pair<Long, String?>>): Companies {
        val named = products.mapNotNull { it.second?.trim()?.takeIf { s -> s.isNotEmpty() } }
        val distinct = named.groupBy { it.lowercase(Locale.ROOT) }.values.map { it.first() }.sortedBy { it.lowercase(Locale.ROOT) }
        return Companies(distinct, products.count { it.second.isNullOrBlank() })
    }

    /** "Kitni dawaiyan": products whose category or type is a pesticide; [uncategorised] have neither written. */
    data class Pesticides(val count: Int, val uncategorised: Int)

    fun pesticides(products: List<Pair<String?, String?>>): Pesticides = Pesticides(
        products.count { (category, type) -> isPesticide(category) || isPesticide(type) },
        products.count { (category, type) -> category.isNullOrBlank() && type.isNullOrBlank() }
    )

    /** A category or a type that names a pesticide, in the words a dealer writes (the Product form's own free text). */
    fun isPesticide(word: String?): Boolean {
        val w = word?.let { VoiceQuestion.normalise(it) } ?: return false
        if (w.isEmpty()) return false
        return PESTICIDE.any { p -> w == p || w.split(' ').contains(p) || (p.length >= 6 && w.contains(p)) }
    }

    private val PESTICIDE: List<String> by lazy {
        listOf("pesticide", "pesticides", "insecticide", "insecticides", "fungicide", "fungicides", "herbicide", "herbicides", "weedicide",
            "weedicides", "spray", "sprays", "dawai", "dawa", "zehar", "zeher", "keetnashak", "agrochemical", "agro chemical",
            "دوائی", "دوا", "زہر", "سپرے", "کیڑے مار", "दवाई", "दवा", "कीटनाशक", "स्प्रे", "ज़हर").map { VoiceQuestion.normalise(it) }
    }
}
