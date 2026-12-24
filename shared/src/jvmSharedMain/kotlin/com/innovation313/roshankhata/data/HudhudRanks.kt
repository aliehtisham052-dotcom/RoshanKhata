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
                // The paired half of a cash sale pays that sale only, not what he owes (R8a-12).
                if (!r.isGiven && !r.isOpening && r.pairedEntryId == null) lastPaid = r.timestamp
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

    /**
     * D57 + D65: the buyers by value with those [late] left out ([unpaidLong]) and those [slow] left out ([slow]: paying slower than
     * twice the shop's pace). [Best.leftOut] counts the first, [Best.leftSlow] the others only (nobody is counted twice).
     */
    data class Best(val rows: List<Buyer>, val leftOut: Int, val leftSlow: Int = 0)

    fun best(buyers: List<Buyer>, late: Set<Long>, slow: Set<Long> = emptySet()): Best =
        Best(buyers.filter { it.id !in late && it.id !in slow }, buyers.count { it.id in late },
            buyers.count { it.id in slow && it.id !in late })

    /**
     * D65 (the owner's Q2, 4 Dec 2026): customers whose usual days to pay (the median of their last [RECENT] credits
     * paid back, needing [MIN_PAID_BACK]) is over twice the shop's [shopDays] (the owner's own line, a little
     * before the Payment Radar's red, which is two and a half times: the two are not one rule). With no shop pace known (null) nobody is called slow: the pace is not guessed.
     */
    fun slow(repaid: Map<Long, List<Int>>, shopDays: Int?): Set<Long> {
        if (shopDays == null) return emptySet()
        return repaid.mapNotNull { (id, days) ->
            val last = days.takeLast(RECENT)
            if (last.size >= MIN_PAID_BACK && Median.of(last) > 2 * shopDays) id else null
        }.toSet()
    }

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

    // ------------------------------------------------------------------------------------------------ wave 2 (4 Dec 2026)

    /**
     * D61's threshold count ("kitne customers ka baqaya 10,000 se zyada hai", BC-696): the customers whose balance to get is over
     * [amount] ([above]), or under it and above nothing — a count of people, never rupees. A balance exactly at the figure counts only
     * when [inclusive] ("10,000 ya zyada", "5000 tak", wave 3, BC-710); "se zyada" / "se kam" leave it out.
     */
    fun overThreshold(balances: List<Double>, amount: Double, above: Boolean, inclusive: Boolean = false): Int =
        balances.count { b ->
            Money.isPositive(b) && when {
                above && inclusive -> b > amount - Money.halfCoin
                above -> b > amount + Money.halfCoin
                inclusive -> b < amount + Money.halfCoin
                else -> b < amount - Money.halfCoin
            }
        }

    /**
     * D62's leave split ("kitni chhuttiyan ki", BC-698): the Staff screen's marks over a span — absent (pay cut), paid leave (pay kept),
     * half day — each apart, and the total of days not fully present. An unmarked day is present and is not counted.
     */
    data class Leaves(val absent: Int, val leave: Int, val half: Int) {
        val total: Int get() = absent + leave + half
    }

    fun leaves(statuses: List<Int>, absentCode: Int, leaveCode: Int, halfCode: Int): Leaves =
        Leaves(statuses.count { it == absentCode }, statuses.count { it == leaveCode }, statuses.count { it == halfCode })

    /**
     * D62's leave card with nobody named (wave 3, the C1 review's C4, BC-712): the big figure is the DAYS ("kitni chhuttiyan hui":
     * "kul 4 din"), the sum over every person ([sum], split as one person's is), never the number of people; [shown] people with any day away, most days first, at most
     * [top]; [more] the people left off the card (said on it, never dropped in silence).
     */
    data class LeaveCard<T>(val sum: Leaves, val shown: List<Pair<T, Leaves>>, val more: Int) {
        val days: Int get() = sum.total
    }

    fun <T : Any> leaveCard(people: List<Pair<T, Leaves>>, top: Int): LeaveCard<T> {
        val away = people.filter { it.second.total > 0 }.sortedByDescending { it.second.total }
        val sum = Leaves(away.sumOf { it.second.absent }, away.sumOf { it.second.leave }, away.sumOf { it.second.half })
        return LeaveCard(sum, away.take(top), maxOf(away.size - top, 0))
    }

    /**
     * D63's stale rule (BC-701): a cheque can be deposited from the date written on it until six calendar months after it (State Bank
     * of Pakistan, Guidelines for Clearing Operations, "Stale Instrument"). Six months are counted on the calendar, never as 180 days:
     * The day six months on is the first STALE day (so the last good day is the day before it): dated 1 Jan, last good 30 Jun, stale from
     * 1 Jul. A month that lacks the day is clamped to its last day by the calendar, so a cheque dated 29-31 Aug is stale from 28 Feb
     * (29 in a leap year) and its last good day is 27 Feb: up to three days inside the six months, always the safe side (L8: the
     * earlier wording said "31 Aug runs to 28 Feb", which the code did not do). Whether a bank counts the sixth month's own day as good
     * is for the bank to confirm; the card says the dates it uses.
     */
    sealed class Validity {
        /** Post-dated: it can be deposited from [from], [days] calendar days from today. */
        data class Ahead(val from: Long, val days: Int) : Validity()
        /** Good to deposit until [until] (the last day; after it the bank may return it). */
        data class Good(val until: Long) : Validity()
        /** Six months passed: stale since [since] (the day after the last good day). */
        data class Stale(val since: Long) : Validity()
    }

    fun validity(dated: Long, now: Long, tz: TimeZone = TimeZone.getDefault()): Validity {
        val day = startOfDay(dated, tz)
        val today = startOfDay(now, tz)
        if (day > today) return Validity.Ahead(day, daysBetween(today, day, tz))
        val staleFrom = Calendar.getInstance(tz).apply { timeInMillis = day; add(Calendar.MONTH, 6) }.timeInMillis
        val lastGood = Calendar.getInstance(tz).apply { timeInMillis = staleFrom; add(Calendar.DAY_OF_MONTH, -1) }.timeInMillis
        return if (today >= staleFrom) Validity.Stale(staleFrom) else Validity.Good(lastGood)
    }

    private fun startOfDay(t: Long, tz: TimeZone): Long = Calendar.getInstance(tz).apply {
        timeInMillis = t
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Whole calendar days from [from] to [to] (both a day's start), a clock change no matter. */
    private fun daysBetween(from: Long, to: Long, tz: TimeZone): Int {
        var n = 0
        val c = Calendar.getInstance(tz).apply { timeInMillis = from }
        while (c.timeInMillis < to && n < 100_000) { c.add(Calendar.DAY_OF_MONTH, 1); n++ }
        return n
    }

    /**
     * D58's highest balance (BC-702): the most he ever owed, the running balance over his own lines in time order (given adds, got
     * takes off). A cash sale's two halves ([Move.pairedEntryId]) are left out: they meet at once and never were credit. Null with no line.
     */
    fun highestBalance(moves: List<Move>): Double? {
        val rows = moves.filter { it.pairedEntryId == null }.sortedWith(compareBy<Move> { it.timestamp }.thenBy { it.id })
        if (rows.isEmpty()) return null
        var run = 0.0
        var high = 0.0
        for (m in rows) {
            run += if (m.isGiven) m.amount else -m.amount
            if (run > high) high = run
        }
        return high
    }

    /** D58's room left: the limit less what he owes now (what the shop owes him adds to it); null when no limit is set. */
    fun room(limit: Double?, balance: Double): Double? = limit?.takeIf { it > Money.halfCoin }?.let { it - balance }

    /**
     * D58's light line, from his figures only, never a yes or a no (BC-702): [Light.GOOD] when his pace is known and no slower than
     * the shop's, no promise broken more than kept and nothing late now; [Light.CARE] when he is late now, slower than twice the
     * shop's pace, or broke more promises than he kept; [Light.SLOWER] when his pace is known and between the shop's and twice it
     * (wave 3, the C1 review's M7, BC-711: "too little history" was said of a man whose pace IS known); [Light.NEW] only when there
     * is too little history to say.
     */
    enum class Light { GOOD, SLOWER, CARE, NEW }

    fun light(typicalDays: Int?, shopDays: Int?, kept: Int, broken: Int, lateNow: Boolean): Light = when {
        lateNow || broken > kept || (typicalDays != null && shopDays != null && typicalDays > 2 * shopDays) -> Light.CARE
        typicalDays == null -> Light.NEW
        shopDays == null || typicalDays <= shopDays -> Light.GOOD
        else -> Light.SLOWER
    }

    /**
     * D60's rates (BC-703): one supplier's bill line of one item. [item] is the item's key in one unit (a bag and a kilo are two
     * items: the caller makes the key of the product and its unit, as [SupplierRates] does).
     */
    data class RateLine(val item: String, val itemName: String, val unit: String?, val supplierId: Long, val supplierName: String,
                        val rate: Double, val date: Long, val billId: Long = 0)

    /** One supplier's last rate of an item. */
    data class Quote(val supplierId: Long, val supplierName: String, val rate: Double, val date: Long)

    /** Each supplier's last rate of one item within [freshDays] of [now], cheapest first (ties by the newer date). */
    fun quotes(lines: List<RateLine>, now: Long, freshDays: Int): List<Quote> {
        val cut = now - freshDays * DAY
        return lines.filter { it.rate > 0.0 }
            .groupBy { it.supplierId }.values
            .map { g -> g.maxWith(compareBy<RateLine> { it.date }.thenBy { it.billId }) }
            .filter { it.date >= cut }
            .map { Quote(it.supplierId, it.supplierName, it.rate, it.date) }
            .sortedWith(compareBy<Quote> { it.rate }.thenByDescending { it.date })
    }

    /**
     * One item's quotes per unit (wave 3, the C1 review's L4, BC-722): the item's lines grouped by their unit alone — a line keyed by the
     * product's id and one written by its name only are one item — each unit's [quotes]. [cheapestOf] names a cheapest only when one
     * unit has fresh quotes: a bag and a kilo are never compared, so with two units no single cheapest is named.
     */
    fun quotesByUnit(lines: List<RateLine>, now: Long, freshDays: Int): Map<String, List<Quote>> =
        lines.groupBy { it.unit?.trim()?.lowercase(Locale.ROOT).orEmpty() }
            .mapValues { (_, g) -> quotes(g, now, freshDays) }.filterValues { it.isNotEmpty() }

    fun cheapestOf(byUnit: Map<String, List<Quote>>): Quote? = byUnit.values.singleOrNull()?.firstOrNull()

    /**
     * The Goods card's cheapest and dearest (wave 3, the C1 review's L5, BC-723): the units are judged over the FRESH lines only (within
     * [freshDays]); a stale line in another unit no longer hides the cheapest of fresh lines that share one unit. Empty when the fresh
     * lines are in two units or more.
     */
    fun freshOneUnit(lines: List<RateLine>, now: Long, freshDays: Int): List<Quote> {
        val cut = now - freshDays * DAY
        val fresh = lines.filter { it.date >= cut && it.rate > 0.0 }
        if (fresh.map { it.unit?.trim()?.lowercase(Locale.ROOT).orEmpty() }.distinct().size > 1) return emptyList()
        return quotes(fresh, now, freshDays)
    }

    /**
     * D60 with no item: per supplier, how many items it is cheapest on, comparing each supplier's last fresh rate of the same item in
     * the same unit. Only items two or more suppliers quote are compared ([single] counts the others); a tie counts for each tied.
     */
    data class Cheapest(val counts: List<Pair<String, Int>>, val compared: Int, val single: Int)

    fun cheapestCounts(lines: List<RateLine>, now: Long, freshDays: Int): Cheapest {
        val wins = HashMap<Long, Int>()
        val names = HashMap<Long, String>()
        var compared = 0
        var single = 0
        for ((_, group) in lines.groupBy { it.item }) {
            val q = quotes(group, now, freshDays)
            if (q.size < 2) { if (q.size == 1) single++; continue }
            compared++
            val low = q.first().rate
            q.filter { it.rate <= low + Money.halfCoin }.forEach { w ->
                wins[w.supplierId] = (wins[w.supplierId] ?: 0) + 1
                names[w.supplierId] = w.supplierName
            }
        }
        val counts = wins.entries.sortedWith(compareByDescending<Map.Entry<Long, Int>> { it.value }.thenBy { names[it.key]?.lowercase(Locale.ROOT) })
            .map { (names[it.key] ?: "") to it.value }
        return Cheapest(counts, compared, single)
    }

    /** One supplier's bill as the ranking reads it ([suppliers]): who, its total, its day, whether it was paid in full. */
    data class Bought(val id: Long, val amount: Double, val day: Long, val paidInFull: Boolean)

    /** A supplier ranked: the sum of his bills in the days and how many bills. */
    data class Supplier(val id: Long, val value: Double, val bills: Int)

    /**
     * Whom the shop bought the most from (7 Dec 2026, BC-806): the bills dated in [from, [to]) summed per supplier, the biggest first
     * (equal sums by fewer bills, then by id, so the order never shuffles); [credit]: only the bills not paid in full ("jis se maine
     * zyada udhaar liya"). A supplier with nothing in the days is not listed; a bill of no amount counts for nothing.
     */
    fun suppliers(bills: List<Bought>, from: Long, to: Long, credit: Boolean = false): List<Supplier> =
        bills.filter { it.day >= from && it.day < to && (!credit || !it.paidInFull) && it.amount > 0.0 }
            .groupBy { it.id }
            .map { (id, b) -> Supplier(id, b.sumOf { it.amount }, b.size) }
            .sortedWith(compareByDescending<Supplier> { it.value }.thenBy { it.bills }.thenBy { it.id })
}
