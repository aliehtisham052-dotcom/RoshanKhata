package com.innovation313.roshankhata.data

import java.util.Calendar

/**
 * One engine for every question over the book (1 Jan 2027, the owner: one whole mechanism, never a class per sentence). A question is
 * a [Plan]: what it is over, what is wanted, grouped by what, the most or the least, and the filters. The book's rows come as plain
 * [Fact]s ([BookFacts] reads them by the screens' own money rules), so this file only filters, groups, adds and picks; it reads and
 * writes nothing, and it never guesses: units are never added to one another, goods with no quantity are told apart ([Answer.Rows.untold]),
 * a sale with no name is told apart, and what the book does not hold is [Answer.NotWritten].
 */
object BookEngine {

    /** [PAYMENT] is money customers paid; [PAID_OUT] what the shop paid its suppliers, [PAID_BACK] money a supplier gave back; [PROMISE] a day named for paying; [JOINED] a party on the day he was added. */
    enum class About { BALANCE, PAYMENT, PAID_OUT, PAID_BACK, SALE, PURCHASE, EXPENSE, CHEQUE, INSTALMENT, RETURN, ATTENDANCE, STAFF_PAY, STOCK, PEOPLE, JOINED, PROMISE, EXPIRY, ORDER, REASON }

    enum class Want { AMOUNT, QUANTITY, COUNT, RATE, DATE }

    /** [RECORD]: each entry, bill or cheque on its own, with its day: the biggest payment, the last sale, a list. */
    enum class By { WHO, ITEM, COMPANY, CATEGORY, VILLAGE, DAY, MONTH, RECORD }

    enum class Pick { NONE, MOST, LEAST, FIRST, LAST }

    /** Money towards the shop ([IN]: customers owe, a cheque received) or from it. */
    enum class Side { ANY, IN, OUT }

    /** [from, to). */
    data class Span(val from: Long, val to: Long) {
        operator fun contains(at: Long) = at >= from && at < to

        companion object {
            val ALL = Span(Long.MIN_VALUE, Long.MAX_VALUE)
        }
    }

    /**
     * One row of the book as a question reads it. [record] is the entry, bill, cheque… it belongs to: several goods lines of one sale are
     * several facts of one record, and their amounts add up to what the sale was written for. Balances and stock are as of now: no [at].
     */
    data class Fact(
        val about: About, val record: String, val at: Long? = null, val amount: Double = 0.0,
        val quantity: Double? = null, val unit: String? = null, val rate: Double? = null,
        val whoId: Long? = null, val who: String? = null, val customer: Boolean = true, val village: String? = null,
        val itemId: Long? = null, val item: String? = null, val company: String? = null, val category: String? = null,
        val side: Side = Side.ANY, val status: Int? = null
    )

    data class Plan(
        val about: About, val want: Want = Want.AMOUNT, val by: By? = null, val pick: Pick = Pick.NONE,
        val span: Span = Span.ALL,
        /** The same question over another span, told beside it. */
        val against: Span? = null,
        val who: Set<Long> = emptySet(), val items: Set<Long> = emptySet(),
        val company: String? = null, val category: String? = null, val village: String? = null,
        val side: Side = Side.ANY, val status: Int? = null, val customers: Boolean? = null,
        /** Only groups (or, ungrouped, rows) worth more than this, less than this. */
        val over: Double? = null, val under: Double? = null,
        /** Leave out whoever this other question finds: "took urea but did not pay", "bought nothing last month". */
        val butNot: Plan? = null
    )

    /** One row told: [value] in [unit] (null for money or a count), the day it stands for where it is a day's, and the [record] it is ([By.RECORD]). */
    data class Line(val id: Long?, val name: String?, val value: Double, val unit: String? = null, val at: Long? = null, val record: String? = null)

    sealed class Answer {
        /** One figure ([value] in [unit]; [records] rows of the book stand behind it). */
        data class Figure(val value: Double, val unit: String?, val records: Int) : Answer()
        /** Groups, the largest first unless the least was asked. [noName]: what carries no name; [untold]: records with no quantity or rate. */
        data class Rows(val lines: List<Line>, val noName: List<Line> = emptyList(), val untold: Int = 0) : Answer()
        /** When, with what that record was worth. */
        data class Day(val at: Long, val amount: Double, val who: String?) : Answer()
        data class Change(val now: Double, val before: Double) : Answer() {
            val by: Double get() = Money.round(now - before)
        }
        /** The book was read and holds no such row. */
        object None : Answer()
        /** The book keeps no such thing: said so, never worked out. */
        object NotWritten : Answer()
        /** Whoever is signed in may not see it. */
        object Refused : Answer()
    }

    fun answer(plan: Plan, facts: List<Fact>): Answer {
        if (plan.about == About.REASON) return Answer.NotWritten
        if (timeless(plan.about) && (plan.span != Span.ALL || plan.against != null || plan.want == Want.DATE)) return Answer.NotWritten
        plan.against?.let { other ->
            val was = worth(plan.want, rows(plan.copy(span = other), facts)) ?: return Answer.NotWritten
            val isNow = worth(plan.want, rows(plan, facts)) ?: return Answer.NotWritten
            return Answer.Change(isNow, was)
        }
        val found = rows(plan, facts)
        if (plan.want == Want.DATE) return day(plan, found)
        if (plan.by == null) return figure(plan, found)
        return groups(plan, found, facts)
    }

    /** The subjects kept as they stand now, with no day of their own. */
    private fun timeless(about: About) = about == About.BALANCE || about == About.STOCK || about == About.PEOPLE

    private fun rows(plan: Plan, facts: List<Fact>): List<Fact> = facts.filter { f ->
        f.about == plan.about &&
            (plan.span == Span.ALL || (f.at != null && f.at in plan.span)) &&
            (plan.who.isEmpty() || f.whoId in plan.who) &&
            (plan.items.isEmpty() || f.itemId in plan.items) &&
            (plan.company == null || same(f.company, plan.company)) &&
            (plan.category == null || same(f.category, plan.category)) &&
            (plan.village == null || same(f.village, plan.village)) &&
            (plan.side == Side.ANY || f.side == plan.side) &&
            (plan.status == null || f.status == plan.status) &&
            (plan.customers == null || f.customer == plan.customers)
    }

    private fun same(a: String?, b: String) = a != null && a.trim().equals(b.trim(), ignoreCase = true)

    private fun sum(facts: List<Fact>) = Money.round(facts.sumOf { it.amount })

    private fun count(facts: List<Fact>) = facts.distinctBy { it.record }.size

    /** Money or a count; null for what cannot be one figure. */
    private fun worth(want: Want, facts: List<Fact>): Double? = when (want) {
        Want.AMOUNT -> sum(facts)
        Want.COUNT -> count(facts).toDouble()
        else -> null
    }

    private fun figure(plan: Plan, found: List<Fact>): Answer {
        val kept = found.filter { f -> (plan.over == null || f.amount > plan.over) && (plan.under == null || f.amount < plan.under) }
        if (kept.isEmpty()) return if (plan.want == Want.COUNT) Answer.Figure(0.0, null, 0) else Answer.None
        return when (plan.want) {
            Want.QUANTITY -> {
                val units = byUnit(kept)
                if (units.size == 1) Answer.Figure(units[0].value, units[0].unit, count(kept))
                else if (units.isEmpty()) Answer.None
                else Answer.Rows(units, untold = count(kept.filter { it.quantity == null }))
            }
            Want.RATE -> rate(plan.pick, kept)?.let { Answer.Rows(listOf(it), untold = count(kept.filter { f -> f.rate == null })) } ?: Answer.None
            else -> Answer.Figure(worth(plan.want, kept)!!, null, count(kept))
        }
    }

    /** What was counted, unit by unit, the largest first; rows with no quantity are not in it. */
    private fun byUnit(facts: List<Fact>): List<Line> = facts.filter { it.quantity != null }.groupBy { Units.norm(it.unit) }
        .map { (_, l) -> Line(null, null, qty(l.sumOf { it.quantity!! }), l.first().unit) }.sortedByDescending { it.value }

    private fun qty(v: Double) = Math.round(v * 1_000_000.0) / 1_000_000.0

    /** One rate: the lowest, the highest, the first, or the last written. */
    private fun rate(pick: Pick, facts: List<Fact>): Line? {
        val priced = facts.filter { (it.rate ?: 0.0) > 0.0 }
        val f = when (pick) {
            Pick.LEAST -> priced.minWithOrNull(compareBy<Fact> { it.rate!! }.thenByDescending { it.at ?: 0L })
            Pick.MOST -> priced.maxWithOrNull(compareBy<Fact> { it.rate!! }.thenBy { it.at ?: 0L })
            Pick.FIRST -> priced.minByOrNull { it.at ?: 0L }
            else -> priced.maxByOrNull { it.at ?: 0L }
        } ?: return null
        return Line(f.whoId, f.who, f.rate!!, f.unit, f.at)
    }

    private fun day(plan: Plan, found: List<Fact>): Answer {
        val dated = found.filter { it.at != null }
        val f = (if (plan.pick == Pick.FIRST) dated.minByOrNull { it.at!! } else dated.maxByOrNull { it.at!! }) ?: return Answer.None
        return Answer.Day(f.at!!, sum(dated.filter { it.record == f.record }), f.who)
    }

    private fun keyOf(by: By, f: Fact): Any? = when (by) {
        By.WHO -> f.whoId
        By.ITEM -> f.itemId ?: f.item?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        By.COMPANY -> f.company?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        By.CATEGORY -> f.category?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        By.VILLAGE -> f.village?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        By.DAY -> f.at?.let { DayMath.startOfDay(it) }
        By.MONTH -> f.at?.let { monthOf(it) }
        By.RECORD -> f.record
    }

    private fun nameOf(by: By, f: Fact): String? = when (by) {
        By.WHO -> f.who
        By.ITEM -> f.item
        By.COMPANY -> f.company
        By.CATEGORY -> f.category
        By.VILLAGE -> f.village
        By.RECORD -> f.who ?: f.item ?: f.category
        else -> null
    }

    private fun monthOf(at: Long): Long = Calendar.getInstance().apply {
        timeInMillis = DayMath.startOfDay(at)
        set(Calendar.DAY_OF_MONTH, 1)
    }.timeInMillis

    private fun groups(plan: Plan, found: List<Fact>, facts: List<Fact>): Answer {
        val by = plan.by!!
        val out: Set<Any?> = plan.butNot?.let { n -> rows(n, facts).map { keyOf(by, it) }.toSet() } ?: emptySet()
        val lines = ArrayList<Line>()
        val noName = ArrayList<Line>()
        for ((key, rows) in found.groupBy { keyOf(by, it) }) {
            if (key != null && key in out) continue
            val first = rows.maxByOrNull { it.at ?: 0L }!!
            val id = when (by) { By.WHO, By.RECORD -> first.whoId; By.ITEM -> first.itemId; else -> null }
            val at = when {
                by == By.DAY || by == By.MONTH -> key as Long?
                // The first or the last of them goes by its own day; without one every group stood at no day and any was taken.
                plan.pick == Pick.FIRST -> rows.mapNotNull { it.at }.minOrNull()
                plan.pick == Pick.LAST || by == By.RECORD -> first.at
                else -> null
            }
            val values = when (plan.want) {
                Want.QUANTITY -> byUnit(rows)
                Want.RATE -> listOfNotNull(rate(plan.pick, rows))
                else -> listOf(Line(null, null, worth(plan.want, rows)!!))
            }
            (if (key == null) noName else lines) += values.map { it.copy(id = id, name = nameOf(by, first), at = at ?: it.at.takeIf { plan.want == Want.RATE }, record = first.record.takeIf { by == By.RECORD }) }
        }
        val kept = lines.filter { l -> (plan.over == null || l.value > plan.over) && (plan.under == null || l.value < plan.under) }
        val untold = when (plan.want) {
            Want.QUANTITY -> count(found.filter { it.quantity == null })
            Want.RATE -> count(found.filter { it.rate == null })
            else -> 0
        }
        if (kept.isEmpty()) return Answer.None
        val picked = when (plan.pick) {
            // The most of each unit, and every one that stands level with it.
            Pick.MOST, Pick.LEAST -> kept.groupBy { if (plan.want == Want.QUANTITY || plan.want == Want.RATE) Units.norm(it.unit) else null }.values.flatMap { l ->
                val edge = if (plan.pick == Pick.MOST) l.maxOf { it.value } else l.minOf { it.value }
                l.filter { Math.abs(it.value - edge) < 1e-6 }
            }
            Pick.FIRST -> listOf(kept.minByOrNull { it.at ?: Long.MAX_VALUE }!!)
            Pick.LAST -> listOf(kept.maxByOrNull { it.at ?: Long.MIN_VALUE }!!)
            Pick.NONE -> kept
        }
        val order = when {
            plan.pick == Pick.LEAST -> compareBy<Line> { it.value }
            by == By.RECORD && plan.pick == Pick.NONE -> compareByDescending { it.at ?: Long.MIN_VALUE }
            else -> compareByDescending { it.value }
        }
        return Answer.Rows(picked.sortedWith(order.thenBy { it.name.orEmpty() }), noName, untold)
    }
}
