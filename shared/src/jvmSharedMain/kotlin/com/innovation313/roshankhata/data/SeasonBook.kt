package com.innovation313.roshankhata.data

import java.util.Calendar
import java.util.TimeZone

/**
 * Fasal ka Hisaab (2 Oct): credit read the way an agri dealer thinks of it —
 * by crop season, not as one running balance.
 *
 * A season is where the credit was GIVEN, by date unless the owner set it on
 * the entry (LedgerEntry.season):
 *   Oct–Dec → Rabi of that year (wheat sown now, cut in Apr–May next year)
 *   Jan–Mar → Rabi of the year before
 *   Apr–Sep → Kharif of that year (cotton/rice, cut in Oct–Nov)
 *
 * Payments are not tagged to a season — the farmer just pays. They settle the
 * OLDEST credit first (first in, first out), the way every dealer counts it:
 * the money that came in after the wheat paid for the wheat's inputs. So a
 * season's credit is "cleared" on the day the payment reaching its last rupee
 * arrived. Money counted in paisa (Long), so sums never drift.
 */
object SeasonBook {

    enum class Crop { RABI, KHARIF }

    /** Rabi [year] = sown in [year], cut in [year]+1 ("Rabi 2026-27"). */
    data class Season(val crop: Crop, val year: Int) : Comparable<Season> {
        /** Stored on an entry: "R2026" / "K2026". */
        val key: String get() = (if (crop == Crop.RABI) "R" else "K") + year

        /** Chronological: Kharif 2026 (Apr) comes before Rabi 2026-27 (Oct). */
        override fun compareTo(other: Season): Int =
            compareValuesBy(this, other, { it.year }, { if (it.crop == Crop.KHARIF) 0 else 1 })

        fun previous(): Season = if (crop == Crop.RABI) Season(Crop.KHARIF, year) else Season(Crop.RABI, year - 1)
        fun next(): Season = if (crop == Crop.KHARIF) Season(Crop.RABI, year) else Season(Crop.KHARIF, year + 1)

        companion object {
            fun fromKey(key: String?): Season? {
                if (key == null || key.length != 5) return null
                val year = key.substring(1).toIntOrNull() ?: return null
                return when (key[0]) {
                    'R' -> Season(Crop.RABI, year)
                    'K' -> Season(Crop.KHARIF, year)
                    else -> null
                }
            }
        }
    }

    fun seasonOf(millis: Long, tz: TimeZone = TimeZone.getDefault()): Season {
        val c = Calendar.getInstance(tz).apply { timeInMillis = millis }
        val y = c.get(Calendar.YEAR)
        return when (c.get(Calendar.MONTH) + 1) {
            in 10..12 -> Season(Crop.RABI, y)
            in 1..3 -> Season(Crop.RABI, y - 1)
            else -> Season(Crop.KHARIF, y)
        }
    }

    /** First moment of a season: 1 October (Rabi) / 1 April (Kharif). */
    fun seasonStart(s: Season, tz: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(tz).apply {
            clear()
            if (s.crop == Crop.RABI) set(s.year, Calendar.OCTOBER, 1, 0, 0, 0)
            else set(s.year, Calendar.APRIL, 1, 0, 0, 0)
        }.timeInMillis

    /**
     * The seasons the Seasons screen shows (9 Oct, the owner's decision):
     * the one running now and the one before it. [windowStart] is where the
     * screen starts reading; everything earlier reaches it only as each
     * customer's balance on that day ([book]'s carriedIn).
     */
    const val SHOWN_SEASONS = 2

    fun window(now: Long, tz: TimeZone = TimeZone.getDefault()): Season {
        var s = seasonOf(now, tz)
        repeat(SHOWN_SEASONS - 1) { s = s.previous() }
        return s
    }

    /** A customer's net balance before a date: what they owed (+) or had paid ahead (-). */
    data class Carried(val partyId: Long, val net: Double)

    /** A season some credit was tagged to, and the first moment such a credit was written ([KhataDao.seasonTagStarts]). */
    data class TagStart(val season: String?, val firstAt: Long)

    /**
     * Where the Seasons screen starts reading (25 Nov 2026, E1): the window's first day, or the first day a credit was
     * written that the owner TAGGED to a season the screen shows ([first] or later). Read from there with the balance
     * carried in, the figures are the whole book's for every shown season: a credit written in March and tagged to this
     * Kharif is this Kharif's, not "owed from before".
     */
    fun readFrom(first: Season, tags: List<TagStart>, tz: TimeZone = TimeZone.getDefault()): Long {
        val since = seasonStart(first, tz)
        val earliest = tags.filter { t -> Season.fromKey(t.season)?.let { it >= first } == true }.minOfOrNull { it.firstAt }
        return if (earliest != null && earliest < since) earliest else since
    }

    /** Stands in front of the queue for everything owed from before the window. */
    private val BEFORE = Season(Crop.RABI, Int.MIN_VALUE)

    /** End of the harvest window: 31 May (Rabi) / 30 Nov (Kharif), end of day. */
    fun harvestEnd(s: Season, tz: TimeZone = TimeZone.getDefault()): Long {
        val c = Calendar.getInstance(tz).apply {
            clear()
            if (s.crop == Crop.RABI) set(s.year + 1, Calendar.MAY, 31, 23, 59, 59)
            else set(s.year, Calendar.NOVEMBER, 30, 23, 59, 59)
        }
        return c.timeInMillis
    }

    /** One live ledger line of a customer. */
    data class Line(
        val partyId: Long,
        val timestamp: Long,
        val amount: Double,
        val isGiven: Boolean,
        /** The owner's own season for this entry, or null = by date. */
        val seasonKey: String? = null,
        /** The entry and the other half of its cash sale (8 Nov 2026 review, M11): netted before the queue is run. */
        val id: Long = 0,
        val pairedEntryId: Long? = null,
        /**
         * Crop credit (25 Nov 2026, E1): false for a Qarz-e-Hasna loan and an imported OPENING balance. Still owed, and paid
         * in the queue's order, but never reported as any season's credit (it goes in with what is owed from before).
         */
        val seasonal: Boolean = true
    )

    /** One customer in one season. Amounts in the shop's money, to its smallest coin. */
    data class PartySeason(
        val partyId: Long,
        val season: Season,
        val given: Double,
        val cleared: Double,
        /** When the last rupee of this season was paid; null while any is left. */
        val clearedAt: Long?
    ) {
        val outstanding: Double get() = given - cleared
    }

    /**
     * [carriedIn] lets the book start part-way through a customer's history
     * without changing a single figure. Payments settle the oldest credit
     * first, so at any moment a customer has either open credit (and no
     * advance) or an advance (and no open credit), never both - the whole
     * past is therefore exactly their net balance on that day. A positive
     * balance goes to the front of the queue as one chunk from "before",
     * a negative one becomes the advance; "before" is never reported.
     */
    fun book(
        lines: List<Line>,
        tz: TimeZone = TimeZone.getDefault(),
        carriedIn: Map<Long, Double> = emptyMap()
    ): List<PartySeason> {
        val out = mutableListOf<PartySeason>()
        // Counted in the shop's smallest coin (RK-020): a fixed 100 wrote a dinar's 0.125 as 0.13.
        val d = LineMath.scale()
        for ((partyId, own) in lines.groupBy { it.partyId }) {
            // Same moment: the credit is on the books before the payment.
            // A paid-now sale is two lines that cancel; run through the queue it would pay the OLDEST season's
            // credit with today's cash and leave the new season unpaid (M11).
            val byId = own.filter { it.id != 0L }.associateBy { it.id }
            val netted = own.filter { it.id == 0L } + PaymentRadar.netPairs(
                byId.values.map { LedgerPoint(it.partyId, it.timestamp, it.amount, it.isGiven, it.id, it.pairedEntryId) }
            ).map { n -> byId.getValue(n.id).copy(amount = n.amount) }
            val sorted = netted.sortedWith(compareBy({ it.timestamp }, { if (it.isGiven) 0 else 1 }))
            class Chunk(val season: Season, var left: Long)
            val open = ArrayDeque<Chunk>()
            val given = LinkedHashMap<Season, Long>()
            val cleared = HashMap<Season, Long>()
            val lastPaid = HashMap<Season, Long>()
            var advance = 0L // paid before there was anything to pay
            val carried = Money.minor(carriedIn[partyId] ?: 0.0, d)
            if (carried > 0) open.addLast(Chunk(BEFORE, carried)) else advance = -carried

            fun settle(season: Season, paisa: Long, at: Long) {
                cleared[season] = (cleared[season] ?: 0L) + paisa
                lastPaid[season] = at
            }

            for (l in sorted) {
                val paisa = Money.minor(l.amount, d)
                if (paisa <= 0) continue
                if (l.isGiven) {
                    val s = if (!l.seasonal) BEFORE else Season.fromKey(l.seasonKey) ?: seasonOf(l.timestamp, tz)
                    given[s] = (given[s] ?: 0L) + paisa
                    val fromAdvance = minOf(advance, paisa)
                    if (fromAdvance > 0) { advance -= fromAdvance; settle(s, fromAdvance, l.timestamp) }
                    if (paisa - fromAdvance > 0) open.addLast(Chunk(s, paisa - fromAdvance))
                } else {
                    var pay = paisa
                    while (pay > 0 && open.isNotEmpty()) {
                        val head = open.first()
                        val take = minOf(pay, head.left)
                        head.left -= take
                        pay -= take
                        settle(head.season, take, l.timestamp)
                        if (head.left == 0L) open.removeFirst()
                    }
                    advance += pay
                }
            }
            val stillOpen = open.map { it.season }.toSet()
            for ((s, g) in given) {
                if (s == BEFORE) continue
                val c = cleared[s] ?: 0L
                out += PartySeason(
                    partyId = partyId,
                    season = s,
                    given = TicketSpread.figure(g, d),
                    cleared = TicketSpread.figure(c, d),
                    clearedAt = if (s !in stillOpen && c >= g) lastPaid[s] else null
                )
            }
        }
        return out
    }

    /** A season across all customers. */
    data class Summary(
        val season: Season,
        val customers: Int,
        val given: Double,
        val cleared: Double,
        val clearedCustomers: Int,
        /** Median days after the harvest window that a cleared customer finished; null with none. */
        val medianDaysAfterHarvest: Int?
    ) {
        val outstanding: Double get() = given - cleared
    }

    fun summaries(rows: List<PartySeason>, tz: TimeZone = TimeZone.getDefault()): List<Summary> =
        rows.groupBy { it.season }.map { (s, list) ->
            val end = harvestEnd(s, tz)
            val days = list.mapNotNull { r -> r.clearedAt?.let { daysBetween(end, it, tz) } }.sorted()
            Summary(
                season = s,
                customers = list.size,
                given = LineMath.round(list.sumOf { it.given }),
                cleared = LineMath.round(list.sumOf { it.cleared }),
                clearedCustomers = days.size,
                // The one median of whole days ([Median.of], D5, BC-295): an even count's middle two meet half up, as the Radar and
                // Follow-up read a customer's days; the integer mean here cut 3 and 4 (3.5) down to 3.
                medianDaysAfterHarvest = if (days.isEmpty()) null else Median.of(days)
            )
        }.newestFirst()

    private fun List<Summary>.newestFirst() = sortedWith(compareByDescending { it.season })

    /** Calendar days from [from]'s date to [to]'s, in [tz]; negative when [to] is earlier. */
    fun daysBetween(from: Long, to: Long, tz: TimeZone = TimeZone.getDefault()): Int {
        val day = 24L * 60 * 60 * 1000
        fun d(m: Long) = Math.floorDiv(m + tz.getOffset(m), day)
        return (d(to) - d(from)).toInt()
    }
}
