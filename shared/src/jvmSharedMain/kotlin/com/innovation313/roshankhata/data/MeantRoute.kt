package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.BookEngine.About
import com.innovation313.roshankhata.data.BookEngine.By
import com.innovation313.roshankhata.data.BookEngine.Pick
import com.innovation313.roshankhata.data.BookEngine.Plan
import com.innovation313.roshankhata.data.BookEngine.Side
import com.innovation313.roshankhata.data.BookEngine.Span
import com.innovation313.roshankhata.data.BookEngine.Want
import com.innovation313.roshankhata.data.VoiceQuestion.Window

/**
 * What of the book a sentence named, found by the name search beside the model's [Meaning] (2 Jan 2027). Nothing here is guessed: a
 * name the book does not hold is not in it. [people] and [goods] are ids of the book, [staff] the staff's own ids.
 */
data class MeantSlots(
    val people: List<Long> = emptyList(), val goods: List<Long> = emptyList(),
    val company: String? = null, val village: String? = null, val category: String? = null,
    val staff: List<Long> = emptyList(),
    /** A figure of money said. With an entry it is the entry's; with a question it is the payment, cheque or bill of that amount. */
    val amount: Double? = null,
    /** "over 5,000", "under 100": only who or what is worth more, or less. */
    val over: Double? = null, val under: Double? = null,
    /** The days said, [from, to), where they are none of the model's own spans ("the last ten days", "in March"). */
    val from: Long? = null, val to: Long? = null,
    /** Any other spans said beside it ("this month against last March"). */
    val spans: List<Pair<Long, Long>> = emptyList(),
    /** [people] are several men ONE name could be: which of them is asked first. False: each was named. */
    val oneOf: Boolean = false,
    /** What a "which" asks for where the sentence says it: which village, which company, which day ([MeantBy.said]). */
    val by: By? = null
) {
    /** Nothing narrows the question. */
    val bare: Boolean get() = people.isEmpty() && goods.isEmpty() && company == null && village == null && category == null && staff.isEmpty() &&
        amount == null && over == null && under == null
}

/** The thing a "which" asks for, by its own word in the nine languages ("kis gaon", "which month"): the model says only "which". */
object MeantBy {
    private val WORDS: List<Pair<By, List<String>>> = listOf(
        By.VILLAGE to "gaon gaaon gaun village villages area pind chak desa kampung گاؤں گاوں پنڈ ڳوٺ गांव गाँव ইলাকা গ্রাম গ্রামের قرية قریه روستا منطقة محله".split(" "),
        By.COMPANY to "company companies kampni kampani brand perusahaan merek کمپنی برانڈ ڪمپني कंपनी ब्रांड কোম্পানি কোম্পানির شركة شرکت برند".split(" "),
        By.MONTH to "month months mahina mahine maheena maheene bulan مہینہ مہینے مهينو مهيني महीना महीने মাস মাসে شهر ماه".split(" "),
        By.DAY to "day days din dino dinon hari دن ڏينهن दिन দিন দিনে يوم روز".split(" "),
        By.CATEGORY to "category kind type qisam kism jenis قسم زمرہ किस्म ধরনের نوع".split(" "),
        By.WHO to "customer customers gahak grahak supplier pelanggan گاہک گراهڪ सप्लायर ग्राहक গ্রাহক زبون عميل مشتری".split(" ")
    )
    private val ASKS = "which what kis kaunsa kaunse kaunsi konsa konse konsi kon kaun mana apa کس کون کونسا کونسے کونسی ڪهڙي ڪهڙو किस कौन कौनसा कौनसे কোন أي أى کدوم کدام چه".split(" ").toSet()

    /** The word beside the question word ("kis GAON mein"), never one said elsewhere ("this MONTH which item"). */
    fun said(sentence: String): By? {
        val w = VoiceQuestion.normalise(sentence).split(' ').filter { it.isNotEmpty() }
        for (i in w.indices) if (w[i] in asks) for (j in i + 1..minOf(i + 2, w.lastIndex)) words.firstOrNull { w[j] in it.second }?.let { return it.first }
        // Indonesian and Persian put it before: "desa mana", "bulan apa".
        for (i in 1 until w.size) if (w[i] in setOf("mana", "apa")) words.firstOrNull { w[i - 1] in it.second }?.let { return it.first }
        return null
    }

    private val asks by lazy { ASKS.mapTo(HashSet()) { VoiceQuestion.normalise(it) } }
    private val words by lazy { WORDS.map { (b, l) -> b to l.mapTo(HashSet()) { VoiceQuestion.normalise(it) } } }
}

/**
 * A [Meaning] with its names, turned into what answers it (2 Jan 2027): an existing question of the assistant where that gives the very
 * fact with its tested words ([Route.Same]), else a [Plan] over the book ([Route.Book]), a record, or a plain line. Pure: no book, no
 * words. Every pair the model can say has a route; what the book does not keep is [Route.Unkept], with the nearest true thing beside it.
 */
object MeantRoute {

    sealed class Route {
        data class Same(val ask: Hudhud.Ask) : Route()
        /** [plan] over the book; [people]: how many different people stand behind a count is told too; [count]: how many rows there are is the answer. */
        data class Book(val plan: Plan, val people: Boolean = false, val count: Boolean = false) : Route()
        /** What was lent or owed the longest, or the newest: by the ageing of dues. */
        data class Oldest(val side: Side, val who: Set<Long>, val pick: Pick) : Route()
        /** These people's balances side by side, each with its own side. */
        data class Balances(val who: List<Long>) : Route()
        /** What each item, customer, day or month left ([SalesReport]); [none]: those that left nothing. */
        data class Gain(val by: By, val pick: Pick, val none: Boolean, val count: Boolean, val span: Span) : Route()
        /** The goods' written prices ([out]: what they cost the shop); [missing]: those with none. */
        data class PriceList(val out: Boolean, val pick: Pick, val missing: Boolean) : Route()
        /** Buyers on a price list of their own. */
        object OwnPrices : Route()
        /** What the shelf is worth; the dearest lines first. */
        object ShelfWorth : Route()
        /** The days the drawer was not counted. */
        data class NotCounted(val span: Span, val count: Boolean) : Route()
        /** Days away of each worker, the most or the least first. */
        data class DaysAway(val who: Set<Long>, val pick: Pick, val span: Span) : Route()
        /** The workers' wages, or who came first or last to the shop. */
        data class Workers(val wages: Boolean, val pick: Pick) : Route()
        /** Customers with no phone written. */
        object NoPhone : Route()
        data class Pictures(val kinds: Set<BookRecords.PictureOf>) : Route()
        object Warranty : Route()
        object Repairs : Route()
        object History : Route()
        object BuyerPrices : Route()
        data class Commissions(val span: Span) : Route()
        object Statement : Route()
        object Qr : Route()
        /** The book keeps no such thing; [beside] is the nearest it does keep. */
        data class Unkept(val beside: Route?) : Route()
        /** "Why": the book writes no reasons; its own figures stand beside. */
        data class NoReason(val beside: Route?) : Route()
        /** A time was said that could not be read: the times he can answer for are offered. */
        object WhichTime : Route()
    }

    private val FLOWS = setOf("sale", "payment", "purchase", "expense", "return", "profit")

    /**
     * [m] with the time it is answered over: a question of what comes and goes, asked of the whole shop with no time said, is this month's
     * ([FLOWS]); the heading says so. A date, the first and the last of anything, and a question about somebody or some goods are over the whole book.
     */
    fun settled(m: Meaning, s: MeantSlots): Meaning {
        if (m.door != "book" || m.`when` != "none" || s.from != null) return m
        val whole = m.want == "date" || m.pick == "first" || m.pick == "last" || m.want == "compare" && s.bare
        if (m.not && m.about in setOf("payment", "sale", "purchase") && m.want != "date") return m.copy(`when` = "this_month")
        if (m.about == "staff" && m.side != "out" && m.want !in setOf("date") && m.pick in setOf("most", "least", "none") && m.want in setOf("who", "which", "count", "compare", "list", "yesno"))
            return m.copy(`when` = if (m.want == "compare" || m.pick != "none" || m.want == "count") "this_month" else "today")
        return if (m.about in FLOWS && s.bare && !whole) m.copy(`when` = "this_month") else m
    }

    fun windowOf(w: String): Window? = when (w) {
        "today" -> Window.TODAY; "yesterday" -> Window.YESTERDAY; "this_week" -> Window.THIS_WEEK; "last_week" -> Window.LAST_WEEK
        "this_month" -> Window.THIS_MONTH; "last_month" -> Window.LAST_MONTH; "this_year" -> Window.THIS_YEAR; "last_year" -> Window.LAST_YEAR
        else -> null
    }

    /** What falls due is asked over whole days to come ("this week" to its end); what was done only up to now ([MonthWindow]). */
    private val DUE = setOf("cheque", "instalment", "promise", "expiry", "order")

    /** The days of [m], or null for a time that was said and could not be read. */
    fun spanOf(m: Meaning, s: MeantSlots, now: Long): Span? {
        if (s.from != null) return Span(s.from, s.to ?: Long.MAX_VALUE)
        if (m.`when` == "none") return Span.ALL
        if (m.`when` == "season") return SeasonBook.seasonOf(now).let { Span(SeasonBook.seasonStart(it), SeasonBook.seasonStart(it.next())) }
        val w = windowOf(m.`when`) ?: return null
        if (m.about !in DUE) return MonthWindow.done(w, now).let { Span(it.first, it.second) }
        val (from, to) = Hudhud.span(w, now)
        return if (w == Window.THIS_WEEK) Span(from, Hudhud.span(Window.LAST_WEEK, now).let { (a, b) -> DayMath.startOfDay(from + (b - a) + 12 * 3_600_000L) }) else Span(from, to)
    }

    private val PICK = mapOf("none" to Pick.NONE, "most" to Pick.MOST, "least" to Pick.LEAST, "first" to Pick.FIRST, "last" to Pick.LAST)
    private val SIDE = mapOf("none" to Side.ANY, "in" to Side.IN, "out" to Side.OUT)
    private fun Hudhud.Ask.same() = Route.Same(this)

    private val WITH_GOODS = setOf("sale", "purchase", "return", "stock", "expiry", "order", "price", "profit")
    private val WITH_VILLAGE = setOf("balance", "payment", "sale", "return", "cheque", "instalment", "promise", "customer", "profit")
    private val WITH_PEOPLE = setOf("balance", "payment", "sale", "purchase", "return", "cheque", "instalment", "promise", "order", "expiry", "price", "profit", "scheme", "customer")

    /** [s] without what the book never writes beside [about]: a payment says no goods, the drawer no man. */
    fun fitting(about: String, s: MeantSlots): MeantSlots = s.copy(
        people = s.people.takeIf { about in WITH_PEOPLE }.orEmpty(), goods = s.goods.takeIf { about in WITH_GOODS }.orEmpty(),
        company = s.company.takeIf { about in WITH_GOODS }, category = s.category.takeIf { about in WITH_GOODS || about == "expense" },
        village = s.village.takeIf { about in WITH_VILLAGE }, staff = s.staff.takeIf { about == "staff" }.orEmpty(),
        over = s.over.takeIf { about != "customer" && about != "staff" }, under = s.under.takeIf { about != "customer" && about != "staff" })

    /** [asked] is [Ask.Meant]'s own meaning; [customer] says of a party's id whether he is a customer (null: not in the book). */
    fun of(asked: Meaning, s: MeantSlots, now: Long, customer: (Long) -> Boolean? = { true }): Route {
        val m = settled(asked, s)
        when (m.door) {
            "book" -> Unit
            "do" -> return write(m, s)
            else -> return card(m, s, now)
        }
        val span = spanOf(m, s, now) ?: return Route.WhichTime
        // What was named and is not written beside such a thing: said so, with the answer that does not depend on it.
        val fit = fitting(m.about, s)
        if (fit != s) return Route.Unkept(when {
            // The goods of one supplier: what came from him, for the shelf does not say whose it is.
            m.about == "stock" && s.people.isNotEmpty() -> Route.Book(Plan(About.PURCHASE, Want.QUANTITY, By.ITEM, who = s.people.toSet(), items = s.goods.toSet()))
            else -> of(if (fit.bare) asked else m, fit, now, customer).let { if (it is Route.Unkept) it.beside else it }
        })
        if (m.want == "reason") return Route.NoReason(beside(m, s, now, customer).let { if (it is Route.Unkept) it.beside else it })
        val r = Asked(m, s, span, now, customer)
        return when (m.about) {
            "balance" -> r.balance()
            "payment" -> r.payment()
            "sale" -> r.flow(About.SALE, By.ITEM)
            "purchase" -> r.flow(About.PURCHASE, By.ITEM)
            "return" -> r.returned()
            "expense" -> r.expense()
            "cheque" -> r.flow(About.CHEQUE, By.RECORD)
            "instalment" -> r.instalment()
            "promise" -> r.flow(About.PROMISE, By.WHO)
            "expiry" -> r.expiry()
            "order" -> r.flow(About.ORDER, By.ITEM)
            "stock" -> r.stock()
            "price" -> r.price()
            "cash" -> r.cash()
            "profit" -> r.profit()
            "scheme" -> Hudhud.Ask.Paper(Hudhud.PaperOf.SCHEMES, s.people).same()
            "staff" -> r.staff()
            "customer" -> r.customer()
            else -> Route.Unkept(null)
        }
    }

    /** The figures that stand beside "the book writes no reason": the assistant's own why-card where it has one, else the plain fact. */
    private fun beside(m: Meaning, s: MeantSlots, now: Long, customer: (Long) -> Boolean?): Route? {
        val w = windowOf(m.`when`) ?: Window.THIS_MONTH
        if (s.bare && s.from == null && !m.not) when {
            m.about == "sale" -> return Hudhud.Ask.Why(Hudhud.WhyOf.SALES, w).same()
            m.about == "profit" -> return Hudhud.Ask.Why(Hudhud.WhyOf.PROFIT, w).same()
            m.about == "expense" -> return Hudhud.Ask.Why(Hudhud.WhyOf.EXPENSES, w).same()
            m.about == "payment" && m.side != "out" -> return Hudhud.Ask.Why(Hudhud.WhyOf.COLLECTED, w).same()
            m.about == "balance" && m.side != "out" -> return Hudhud.Ask.Why(Hudhud.WhyOf.DUES, w).same()
        }
        // "Why did X not pay": what he did last is the fact; of the whole shop, who did not.
        val want = when {
            m.about == "price" -> "rate"
            m.about == "expiry" -> return of(m.copy(want = "list", pick = "none", not = false), s, now, customer)
            m.not && s.people.isEmpty() && s.goods.isEmpty() -> if (m.about == "sale" || m.about == "stock") "which" else "who"
            m.not -> "date"
            m.about == "stock" -> "quantity"
            else -> "amount"
        }
        return of(m.copy(want = want, pick = if (want == "date") "last" else "none"), s, now, customer).takeIf { it !is Route.WhichTime }
    }

    /** An entry said: the app's own form, filled in, never saved here. */
    private fun write(m: Meaning, s: MeantSlots): Route {
        if (s.staff.isNotEmpty() && s.people.isEmpty()) return Hudhud.Ask.About(Hudhud.AboutTopic.STAFF_PAY_ENTRY).same()
        fun entry(given: Boolean) = Hudhud.Ask.Entry(s.amount ?: 0.0, given, s.people, emptyList())
        return when (m.side) {
            "out" -> entry(true).same()
            "in" -> entry(false).same()
            // A bill, a reminder, a note: with a man and an amount the way is asked first; else what can be done here is told.
            else -> if (s.amount != null && s.people.isNotEmpty()) Hudhud.Ask.DidYouMean(listOf(entry(true), entry(false)), Hudhud.Unsure.SIDE).same()
                else Hudhud.Ask.Abilities.same()
        }
    }

    /** One question of the book, its subject chosen: each subject's own ways of being asked. */
    private class Asked(val m: Meaning, val s: MeantSlots, val span: Span, val now: Long, val customer: (Long) -> Boolean?) {
        val pick = PICK.getValue(m.pick)
        val side = SIDE.getValue(m.side)
        val who = s.people.toSet()
        val items = s.goods.toSet()
        val one: Long? = s.people.singleOrNull()
        val window: Window? = if (s.from == null) windowOf(m.`when`) else null
        /** "Which company" of money, a cheque or a bill is the supplier; of goods sold it is their maker. */
        val by: By? = if (s.by == By.COMPANY && m.about in setOf("payment", "balance", "cheque", "promise", "order", "purchase", "expiry", "instalment")) By.WHO else s.by

        /** [about]'s rows as narrowed by every name said. */
        fun base(about: About, want: Want = Want.AMOUNT, by: By? = null, pick: Pick = Pick.NONE, span: Span = this.span, side: Side = this.side) = Plan(
            about, want, by, pick, span, who = if (about == About.ATTENDANCE || about == About.STAFF_PAY) s.staff.toSet() else who, items = items,
            company = s.company, category = s.category, village = s.village, side = side, over = s.over, under = s.under)

        /** The whole book's answer by who, or by item, or the single records where one sum was said. */
        fun exact(p: Plan): Plan = s.amount?.takeIf { s.over == null && s.under == null }?.let { p.copy(over = it - 0.5, under = it + 0.5, by = By.RECORD) } ?: p

        fun balance(): Route {
            if (m.want == "date" || pick == Pick.FIRST || pick == Pick.LAST)
                return Route.Oldest(if (side == Side.OUT) Side.OUT else Side.IN, who, if (pick == Pick.LAST) Pick.LAST else Pick.FIRST)
            // A man named is told with the side his account really stands on, whichever was asked.
            if (who.isNotEmpty()) return if (who.size > 1 && !s.oneOf) Route.Balances(s.people) else Hudhud.Ask.Parties(s.people).same()
            if (m.not) {
                val none = base(About.PEOPLE, Want.COUNT, By.WHO, span = Span.ALL, side = Side.ANY).copy(customers = side != Side.OUT, over = null, under = null,
                    butNot = Plan(About.BALANCE, side = if (side == Side.OUT) Side.OUT else Side.IN))
                return Route.Book(none, count = true)
            }
            if (m.want == "compare" || side == Side.ANY)
                return Hudhud.Ask.Both(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET), Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GIVE)).same()
            if (m.want == "count") return Route.Book(base(About.BALANCE, Want.COUNT, span = Span.ALL))
            if (s.bare && m.want in setOf("amount", "yesno") && pick == Pick.NONE) return Hudhud.Ask.Figure(if (side == Side.OUT) VoiceQuestion.Kind.TO_GIVE else VoiceQuestion.Kind.TO_GET).same()
            if (s.bare && by == null && side == Side.IN && m.want == "who" && pick == Pick.MOST) return Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST).same()
            if (s.bare && by == null && side == Side.IN && m.want == "who" && pick == Pick.LEAST) return Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_LEAST).same()
            if (m.want == "amount" && pick == Pick.NONE) return Route.Book(base(About.BALANCE, span = Span.ALL))
            return Route.Book(base(About.BALANCE, by = if (by == By.VILLAGE) By.VILLAGE else By.WHO, pick = pick, span = Span.ALL))
        }

        fun payment(): Route {
            val out = side == Side.OUT
            val about = if (out) About.PAID_OUT else About.PAYMENT
            // His own rows by the khata's own rule where the side asked is the usual one of his kind of account or the other.
            val kind = one?.let(customer)
            val odd = kind != null && kind == out
            // A supplier's money back: his "I got" is goods on credit unless the owner called it money, so only that is counted.
            if (odd && !out) return Route.Book(base(About.PAID_BACK, if (m.want == "count") Want.COUNT else if (m.want == "date" || m.not) Want.DATE else Want.AMOUNT, by = if (m.want in setOf("list", "which") || pick != Pick.NONE && m.want != "date") By.RECORD else null, pick = if (m.want == "date" && pick == Pick.NONE) Pick.LAST else pick, side = Side.IN))
            if (m.not) {
                if (who.isNotEmpty() || m.want == "date") return if (odd) Hudhud.Ask.Moved(s.people, window ?: Window.ALL_TIME, !out).same() else Route.Book(base(about, if (m.want == "count") Want.COUNT else Want.DATE, pick = Pick.LAST, span = if (m.want == "count") span else Span.ALL, side = Side.ANY))
                // Whoever owes and paid nothing in these days: one who owes nothing had nothing to pay.
                val owes = base(About.BALANCE, if (m.want == "count") Want.COUNT else Want.AMOUNT, By.WHO, span = Span.ALL, side = if (out) Side.OUT else Side.IN)
                if (by == By.DAY || by == By.MONTH) return Route.Book(base(about, by = by, pick = Pick.LEAST, side = Side.ANY))
                return Route.Book(owes.copy(butNot = Plan(about, span = span)), count = m.want == "count")
            }
            if (m.want == "which" && pick != Pick.MOST && pick != Pick.LEAST && !out && s.bare) return Hudhud.Ask.Counter(Hudhud.CounterFacet.PAY_WAYS, window ?: Window.THIS_MONTH).same()
            if (one != null && odd && s.goods.isEmpty()) return Hudhud.Ask.Moved(s.people, window ?: Window.ALL_TIME, !out).same()
            if (one != null && span == Span.ALL && (pick == Pick.LAST && m.want in setOf("amount", "date", "which", "yesno") || pick == Pick.NONE && m.want == "which")) return Hudhud.Ask.Person(s.people, Hudhud.Facet.LAST_PAYMENT).same()
            return flow(about, if (by == null && m.want == "which" && pick != Pick.NONE) By.MONTH else By.RECORD)
        }

        /** What moved, for any subject with a day: one figure, a count, the biggest, the last, who, which, a list, two side by side. */
        fun flow(about: About, which: By): Route {
            if (m.not) return notFlow(about)
            val due = about == About.CHEQUE || about == About.PROMISE
            // Only a cheque and a promise run either way; of a sale, a bill, an expense the subject itself says the way.
            val side = if (due) side else Side.ANY
            val p = base(about, side = side)
            // A day still to come, asked with no time: from today on.
            val ahead = Span(DayMath.startOfDay(now), Long.MAX_VALUE)
            // An order's rate is often not written, its goods always are.
            val byRecord = p.copy(by = By.RECORD, pick = pick, want = if (about == About.ORDER && m.want != "amount") Want.QUANTITY else Want.AMOUNT)
            val next = due && pick == Pick.FIRST && span == Span.ALL && who.isEmpty()
            val goods = about == About.SALE || about == About.PURCHASE || about == About.RETURN || about == About.ORDER
            return when (m.want) {
                "count" -> Route.Book(if (goods) p.copy(want = Want.COUNT, over = null, under = null) else p.copy(want = Want.COUNT), people = about != About.EXPENSE)
                "quantity" -> Route.Book(if (pick == Pick.NONE) p.copy(want = Want.QUANTITY) else byRecord.copy(want = Want.QUANTITY))
                "date" -> Route.Book(exact(if (next || due && pick == Pick.NONE && span == Span.ALL) byRecord.copy(pick = Pick.FIRST, span = ahead) else byRecord.copy(pick = when (pick) { Pick.NONE -> if (span == Span.ALL) Pick.LAST else Pick.NONE; else -> pick })))
                "who" -> Route.Book(exact(when {
                    pick == Pick.FIRST || pick == Pick.LAST -> byRecord.copy(span = if (next) ahead else span)
                    // Each cheque and promise on its own, with its day and where it stands: the biggest is one cheque, not one man's sum of them.
                    due -> byRecord
                    items.isNotEmpty() && goods && about != About.ORDER -> p.copy(want = Want.QUANTITY, by = By.WHO, pick = pick)
                    about == About.ORDER -> p.copy(want = Want.COUNT, by = By.WHO, pick = pick)
                    else -> p.copy(by = By.WHO, pick = pick)
                }))
                "which" -> Route.Book(exact(when {
                    pick == Pick.FIRST || pick == Pick.LAST -> byRecord.copy(span = if (next) ahead else span)
                    due && by == null -> byRecord
                    by == By.WHO -> p.copy(by = By.WHO, pick = pick)
                    by != null -> p.copy(want = if (about == About.ORDER) Want.COUNT else Want.AMOUNT, by = by, pick = pick)
                    which == By.RECORD -> byRecord
                    which == By.ITEM -> p.copy(want = Want.QUANTITY, by = By.ITEM, pick = pick)
                    else -> p.copy(by = which, pick = pick)
                }))
                "list" -> Route.Book(exact(byRecord))
                "compare" -> compare(p)
                // How much, whether, and anything else of money.
                else -> Route.Book(if (pick == Pick.NONE) exact(if (about == About.ORDER) byRecord else p) else exact(byRecord.copy(span = if (next) ahead else span)))
            }
        }

        /** Two named, set side by side; two times; or the time said against the one before it. */
        fun compare(p: Plan): Route = when {
            who.size > 1 && (p.about == About.CHEQUE || p.about == About.PROMISE) && pick != Pick.NONE -> Route.Book(p.copy(by = By.RECORD, pick = Pick.NONE))
            who.size > 1 -> Route.Book(p.copy(by = By.WHO))
            items.size > 1 -> Route.Book(p.copy(by = By.ITEM, want = if (p.about == About.ORDER || p.about == About.EXPIRY) Want.QUANTITY else Want.AMOUNT))
            p.about == About.EXPENSE && s.category == null && m.`when` == "none" -> Route.Book(p.copy(by = By.CATEGORY))
            p.about == About.ORDER || p.about == About.PROMISE || p.about == About.EXPIRY -> Route.Book(p.copy(by = By.RECORD, want = if (p.about == About.PROMISE) Want.AMOUNT else Want.QUANTITY))
            else -> {
                val here = if (span == Span.ALL) MonthWindow.thisMonth(now).let { Span(it.first, it.second) } else span
                val there = s.spans.firstOrNull()?.let { Span(it.first, it.second) } ?: before(here)
                Route.Book(p.copy(span = here, against = there))
            }
        }

        /** The same length of time just before: of a month still running, last month so far ([MonthWindow.lastMonthSoFar]). */
        private fun before(a: Span): Span {
            val w = window ?: if (span == Span.ALL) Window.THIS_MONTH else null
            if (w == Window.THIS_MONTH) return MonthWindow.lastMonthSoFar(now).let { Span(it.first, it.second) }
            w?.let { HudhudWhyAsk.spans(it, now) }?.let { return Span(it.before.first, it.before.second) }
            val long = if (a.to == Long.MAX_VALUE) now + 1 - a.from else a.to - a.from
            return Span(a.from - long, a.from)
        }

        private fun notFlow(about: About): Route {
            val people = setOf("who", "count", "list", "yesno", "amount", "compare", "quantity")
            val last = Route.Book(base(about, Want.DATE, pick = Pick.LAST, span = Span.ALL, side = if (about == About.CHEQUE || about == About.PROMISE) side else Side.ANY))
            val ofGoods = m.want == "which" && by != By.WHO || m.want == "quantity" || m.want == "list"
            return when (about) {
                // "Since when has he bought nothing": the day he last did.
                About.SALE, About.PURCHASE -> when {
                    // What a man named has not bought, or a supplier not sent, of the goods here.
                    who.isNotEmpty() && ofGoods && items.isEmpty() -> Route.Book(base(About.STOCK, Want.QUANTITY, By.ITEM, span = Span.ALL, side = Side.ANY).copy(who = emptySet(), village = null, over = 1e-6, butNot = Plan(about, span = span, who = who)))
                    who.isNotEmpty() || m.want == "date" || m.want == "yesno" && items.isNotEmpty() -> if (m.want in setOf("yesno", "count") && span != Span.ALL) Route.Book(base(about, if (m.want == "count") Want.COUNT else Want.AMOUNT, side = Side.ANY)) else last
                    by == By.DAY || by == By.MONTH -> Route.Book(base(about, by = by, pick = Pick.LEAST, side = Side.ANY))
                    m.want == "yesno" -> Route.Book(base(about, side = Side.ANY))
                    ofGoods -> Route.Book(base(About.STOCK, Want.QUANTITY, By.ITEM, span = Span.ALL, side = Side.ANY).copy(village = null, over = 1e-6, under = null, butNot = Plan(about, span = span, village = s.village)))
                    m.want in people || m.want == "which" -> Route.Book(base(About.PEOPLE, Want.COUNT, By.WHO, span = Span.ALL, side = Side.ANY)
                        .copy(items = emptySet(), company = null, category = null, over = null, under = null, customers = about == About.SALE, butNot = Plan(about, span = span, items = items, company = s.company, category = s.category)), count = true)
                    else -> last
                }
                About.CHEQUE -> Route.Book(base(about, if (m.want == "count") Want.COUNT else Want.AMOUNT, if (m.want == "count" || m.want == "amount") null else By.RECORD).copy(status = ChequeStatus.PENDING))
                About.PROMISE -> Route.Book(base(about, if (m.want == "count") Want.COUNT else Want.AMOUNT, if (m.want == "count") null else if (by == By.VILLAGE) By.VILLAGE else By.RECORD, if (by == By.VILLAGE) pick else Pick.NONE).copy(status = BookFacts.MISSED))
                About.INSTALMENT -> Route.Book(base(about, if (m.want == "count") Want.COUNT else Want.AMOUNT, if (m.want == "count") null else By.RECORD, if (pick == Pick.MOST) Pick.MOST else Pick.NONE, side = Side.IN).copy(status = BookFacts.MISSED))
                About.ORDER -> Route.Book(base(about, if (m.want == "count") Want.COUNT else Want.QUANTITY, if (m.want == "count") null else if (m.want == "quantity") By.ITEM else By.RECORD,
                    if (pick == Pick.FIRST) Pick.FIRST else Pick.NONE, side = Side.ANY).copy(status = BookFacts.WAITING))
                else -> last
            }
        }

        fun returned(): Route = if (m.not) Route.Unkept(Route.Book(base(About.RETURN, by = By.RECORD, side = Side.ANY))) else flow(About.RETURN, By.ITEM)

        fun expense(): Route {
            // The book holds what was spent, never what should have been: an unpaid bill of the shop's is not in it.
            if (m.not) return Route.Unkept(Route.Book(base(About.EXPENSE, by = By.CATEGORY)))
            if (m.want == "who") return Route.Unkept(Route.Book(base(About.EXPENSE, by = By.RECORD)))
            return flow(About.EXPENSE, By.CATEGORY)
        }

        fun instalment(): Route {
            // Plans are the customers' alone: what the shop pays in parts is a supplier's account, or an expense.
            if (side == Side.OUT) return Route.Unkept(if (who.isNotEmpty()) Hudhud.Ask.Parties(s.people).same() else null)
            if (m.not) return if (one != null) Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN, s.people).same() else notFlow(About.INSTALMENT)
            if (who.isNotEmpty() && !(who.size > 1 && !s.oneOf)) return Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN, s.people).same()
            if (s.bare && span == Span.ALL && pick == Pick.NONE && m.want in setOf("amount", "count", "list", "which", "yesno", "date")) return Hudhud.Ask.Status(Hudhud.StatusOf.PLANS).same()
            val p = base(About.INSTALMENT)
            return Route.Book(when (m.want) {
                "count" -> p.copy(want = Want.COUNT)
                "amount", "yesno" -> if (pick == Pick.NONE) p else p.copy(by = By.RECORD, pick = pick)
                "compare" -> p.copy(by = By.WHO)
                else -> p.copy(by = By.RECORD, pick = pick)
            })
        }

        fun expiry(): Route {
            if (m.not && m.want == "which") return Route.Unkept(expiring())
            return if (m.want == "amount") Route.Unkept(expiring()) else expiring()
        }

        private fun expiring(): Route {
            // With no time and no name: what is past its date and what ends in the next 60 days, the page's own reach.
            val soon = if (span == Span.ALL && items.isEmpty() && (m.want == "who" || pick != Pick.MOST && pick != Pick.LAST)) Span(Long.MIN_VALUE, ExpiryWindow.cutoff(now) + 1) else span
            val p = base(About.EXPIRY, Want.QUANTITY, span = soon, side = Side.ANY)
            return Route.Book(when {
                m.want == "count" -> p.copy(want = Want.COUNT)
                m.want == "quantity" -> p
                m.want == "who" -> p.copy(want = Want.COUNT, by = By.WHO, pick = pick)
                // The longest date is the latest day, never the most of it.
                pick == Pick.LAST || pick == Pick.MOST -> p.copy(by = By.RECORD, pick = Pick.LAST)
                pick == Pick.FIRST || pick == Pick.LEAST -> p.copy(by = By.RECORD, pick = Pick.FIRST)
                else -> p.copy(by = By.RECORD)
            })
        }

        fun stock(): Route {
            fun goods(f: Hudhud.GoodsFacet) = Hudhud.Ask.Goods(s.goods, f).same()
            val p = base(About.STOCK, Want.QUANTITY, By.ITEM, span = Span.ALL, side = Side.ANY)
            if (items.isNotEmpty()) return when (m.want) {
                "date" -> goods(if (m.not || pick != Pick.NONE) Hudhud.GoodsFacet.LAST_IN else Hudhud.GoodsFacet.COVER)
                else -> if (items.size > 1) Route.Book(p) else goods(Hudhud.GoodsFacet.STOCK)
            }
            if (m.not) return if (m.want == "date") Route.Unkept(Route.Book(p.copy(under = 1e-6))) else Route.Book(p.copy(under = 1e-6), count = m.want == "count")
            return when {
                m.want == "amount" || m.want == "which" && pick == Pick.MOST -> Route.ShelfWorth
                m.want == "date" -> if (pick == Pick.LAST) Hudhud.Ask.Counter(Hudhud.CounterFacet.LAST_COUNT).same() else Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK).same()
                pick == Pick.LEAST -> Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK).same()
                pick == Pick.FIRST || pick == Pick.LAST -> Route.Book(base(About.PURCHASE, by = By.RECORD, pick = pick, side = Side.ANY))
                m.want == "count" -> Route.Book(p.copy(over = 1e-6), count = true)
                else -> Route.Book(p.copy(over = s.over ?: 1e-6))
            }
        }

        fun price(): Route {
            val out = side == Side.OUT
            val about = if (out) About.PURCHASE else About.SALE
            val rate = base(about, Want.RATE, pick = pick, side = Side.ANY)
            if (m.not) return Route.PriceList(out, Pick.NONE, missing = true)
            if (!out && m.want == "who" && pick != Pick.LAST) return if (items.isEmpty()) Route.OwnPrices else Route.Book(rate.copy(by = By.WHO, pick = if (pick == Pick.NONE) Pick.LAST else pick))
            if (out && m.want in setOf("who", "compare")) return if (who.size > 1) Route.Book(rate.copy(by = By.WHO, pick = Pick.LAST))
                else if (who.isEmpty() && span == Span.ALL && pick != Pick.LAST) Hudhud.Ask.Cheapest(s.goods).same() else Route.Book(rate.copy(by = By.WHO, pick = if (pick == Pick.NONE) Pick.LAST else pick))
            // Who changed a price, when and how often is in "Who did what", the owner's own page.
            if (m.want in setOf("date", "count") || !out && m.want == "who") return Route.Unkept(if (items.isEmpty()) null else Hudhud.Ask.Goods(s.goods, if (out) Hudhud.GoodsFacet.COST else Hudhud.GoodsFacet.PRICE).same())
            // What he is charged, or charges: the last written rate of each item.
            if (items.isEmpty() && who.isNotEmpty()) return Route.Book(rate.copy(by = By.ITEM, pick = if (pick == Pick.NONE) Pick.LAST else pick))
            if (items.isNotEmpty()) return when {
                m.want == "amount" && !out -> Route.BuyerPrices
                pick != Pick.NONE || who.isNotEmpty() || span != Span.ALL -> Route.Book(if (items.size > 1) rate.copy(by = By.ITEM, pick = if (pick == Pick.NONE) Pick.LAST else pick) else rate)
                else -> Hudhud.Ask.Goods(s.goods, if (out) Hudhud.GoodsFacet.COST else Hudhud.GoodsFacet.PRICE).same()
            }
            if (s.company == null && s.category == null && m.want in setOf("rate", "yesno", "amount") && pick == Pick.NONE) return Hudhud.Ask.NeedGoods(if (out) Hudhud.GoodsFacet.COST else Hudhud.GoodsFacet.PRICE).same()
            return Route.PriceList(out, if (pick == Pick.MOST || pick == Pick.LEAST) pick else Pick.NONE, missing = false)
        }

        fun cash(): Route {
            if (m.not) return if (m.want == "date") Hudhud.Ask.Counter(Hudhud.CounterFacet.DAY_COUNT).same() else Route.NotCounted(if (span == Span.ALL) MonthWindow.thisMonth(now).let { Span(it.first, it.second) } else span, m.want == "count")
            if (m.want in setOf("amount", "yesno", "list", "compare") && pick == Pick.NONE && (window == null || window == Window.TODAY)) return Hudhud.Ask.Drawer.same()
            val count = Hudhud.Ask.Counter(Hudhud.CounterFacet.DAY_COUNT, if (pick == Pick.LAST && window == null) null else window ?: Window.THIS_MONTH).same()
            // Who counted is not kept with the count.
            return if (m.want == "who") Route.Unkept(count) else count
        }

        fun profit(): Route {
            val by = when {
                m.want == "who" || by == By.WHO || m.want == "list" -> By.WHO
                m.want == "date" || m.want == "count" || by == By.DAY -> By.DAY
                by == By.MONTH -> By.MONTH
                by == By.CATEGORY || by == By.COMPANY -> By.CATEGORY
                m.want == "which" || items.isNotEmpty() || s.category != null -> By.ITEM
                else -> null
            }
            if (by == null && who.isEmpty()) {
                if (m.want == "compare") {
                    val w = window ?: Window.THIS_MONTH
                    val b = when (w) { Window.TODAY -> Window.YESTERDAY; Window.THIS_WEEK -> Window.LAST_WEEK; Window.THIS_MONTH -> Window.LAST_MONTH; Window.THIS_YEAR -> Window.LAST_YEAR; else -> null }
                    if (b != null) return Hudhud.Ask.Compare(Hudhud.Ask.Period(Hudhud.Measure.PROFIT, w), Hudhud.Ask.Period(Hudhud.Measure.PROFIT, b)).same()
                }
                if (pick == Pick.NONE || pick == Pick.LAST) window.let { if (it != null || span == Span.ALL) return Hudhud.Ask.Period(Hudhud.Measure.PROFIT, it ?: Window.THIS_MONTH).same() }
            }
            val days = if (span == Span.ALL) Span(MonthWindow.startOf(now, monthsBack = if (pick == Pick.FIRST || pick == Pick.LAST) 11 else 0), now + 1) else span
            return Route.Gain(by ?: if (who.isNotEmpty()) By.WHO else By.DAY, pick, m.not, m.want == "count", days)
        }

        fun staff(): Route {
            val ids = s.staff
            if (side == Side.OUT) return when {
                m.not -> Hudhud.Ask.Status(Hudhud.StatusOf.STAFF).same()
                m.want == "who" && pick != Pick.NONE || m.want == "compare" -> Route.Workers(wages = true, pick = pick)
                m.want in setOf("amount", "rate") && ids.isNotEmpty() && span == Span.ALL -> Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY, ids).same()
                m.want in setOf("amount", "rate") && ids.isEmpty() && span == Span.ALL -> Hudhud.Ask.Status(Hudhud.StatusOf.STAFF).same()
                m.want == "count" -> Route.Book(base(About.STAFF_PAY, Want.COUNT))
                m.want == "date" -> Route.Book(base(About.STAFF_PAY, by = By.RECORD, pick = if (pick == Pick.NONE) Pick.LAST else pick))
                else -> Route.Book(base(About.STAFF_PAY, by = By.RECORD, pick = pick))
            }
            if (pick == Pick.FIRST || pick == Pick.LAST && !m.not) return if (m.want == "date" && pick == Pick.LAST) Hudhud.Ask.Record(Hudhud.RecordFacet.ATTENDANCE, ids, Window.THIS_MONTH).same()
                else if (ids.isNotEmpty()) Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PERSON, ids).same() else Route.Workers(wages = false, pick = pick)
            if (m.want == "date" && ids.isNotEmpty() || m.not && pick == Pick.LAST) return Route.Book(base(About.ATTENDANCE, by = By.RECORD, pick = if (pick == Pick.LAST) Pick.LAST else Pick.NONE, side = Side.ANY).copy(status = Payroll.ABSENT))
            if (pick != Pick.NONE || m.want == "compare" || m.want == "count" && ids.isNotEmpty()) {
                // "Who came the most" and "who took the most leave" both come as most and not "not": every worker with his days away answers either.
                return Route.DaysAway(ids.toSet(), if (m.not) pick else Pick.NONE, if (span == Span.ALL) MonthWindow.thisMonth(now).let { Span(it.first, it.second) } else span)
            }
            if (window != null) return Hudhud.Ask.Record(Hudhud.RecordFacet.ATTENDANCE, ids, window).same()
            return if (span == Span.ALL) Hudhud.Ask.Record(Hudhud.RecordFacet.ATTENDANCE, ids, Window.TODAY).same() else Route.DaysAway(ids.toSet(), Pick.NONE, span)
        }

        fun customer(): Route {
            if (who.isNotEmpty()) return Hudhud.Ask.Person(s.people, if (m.want == "date") Hudhud.Facet.SINCE else if (m.not) Hudhud.Facet.PHONE else Hudhud.Facet.DETAILS).same()
            if (m.not) return when {
                s.village != null || m.want == "which" -> Route.Book(base(About.PEOPLE, Want.COUNT, if (m.want == "which") By.VILLAGE else null, span = Span.ALL, side = Side.ANY).copy(customers = true))
                else -> Route.NoPhone
            }
            val p = base(About.JOINED, Want.COUNT, side = Side.ANY).copy(customers = true)
            return when {
                pick == Pick.FIRST || pick == Pick.LAST || m.want == "date" -> Route.Book(p.copy(by = By.RECORD, pick = if (pick == Pick.FIRST) Pick.FIRST else Pick.LAST))
                m.want == "which" || pick != Pick.NONE -> Route.Book(p.copy(by = By.VILLAGE, pick = pick))
                m.want == "compare" -> compare(p)
                m.want in setOf("list", "who") -> Route.Book(p.copy(by = By.RECORD))
                s.bare && span == Span.ALL -> Hudhud.Ask.Count(Hudhud.Thing.CUSTOMERS).same()
                else -> Route.Book(p)
            }
        }
    }

    // ------------------------------------------------------------------------------------------ pages, ideas, talk, records

    private fun card(m: Meaning, s: MeantSlots, now: Long): Route {
        val id = m.card ?: return if (m.door == "outside") Hudhud.Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL).same() else Hudhud.Ask.Abilities.same()
        fun chat(t: Hudhud.Talk) = Hudhud.Ask.Chat(t).same()
        fun about(t: Hudhud.AboutTopic) = Hudhud.Ask.About(t).same()
        return when (id) {
            "r_photo" -> Route.Pictures(setOf(BookRecords.PictureOf.PERSON))
            "r_bill_photo" -> Route.Pictures(setOf(BookRecords.PictureOf.ENTRY, BookRecords.PictureOf.CASH, BookRecords.PictureOf.BILL))
            "r_cheque_photo" -> Route.Pictures(setOf(BookRecords.PictureOf.CHEQUE))
            "r_warranty" -> Route.Warranty
            "r_repair" -> Route.Repairs
            "r_history" -> Route.History
            "r_prices" -> if (s.goods.isEmpty()) Hudhud.Ask.NeedGoods(Hudhud.GoodsFacet.PRICE).same() else Route.BuyerPrices
            "r_commission" -> spanOf(if (m.`when` == "none" && s.from == null) m.copy(`when` = "this_month") else m, s, now)?.let { Route.Commissions(it) } ?: Route.WhichTime
            "r_statement" -> Route.Statement
            "r_qr" -> Route.Qr
            "t_salaam" -> Hudhud.Ask.Salaam.same()
            "t_morning" -> chat(Hudhud.Talk.MORNING)
            "t_how_are_you" -> chat(Hudhud.Talk.HOW_ARE_YOU)
            "t_who_are_you", "t_are_you_human", "t_about_you" -> chat(Hudhud.Talk.WHO_ARE_YOU)
            "t_what_can_you_do", "t_wish_feature" -> Hudhud.Ask.Abilities.same()
            "t_who_made_you" -> about(Hudhud.AboutTopic.MAKER)
            "t_doing_now" -> chat(Hudhud.Talk.DOING)
            "t_thanks" -> chat(Hudhud.Talk.THANKS)
            "t_praise" -> chat(Hudhud.Talk.PRAISE)
            "t_bye" -> chat(Hudhud.Talk.BYE)
            "t_sorry" -> chat(Hudhud.Talk.SORRY)
            "t_scold", "t_abuse" -> chat(Hudhud.Talk.SCOLD)
            "t_wrong_answer", "t_not_understood" -> about(Hudhud.AboutTopic.HEAR_AGAIN)
            "t_sad", "t_tired", "t_bad_news", "t_trade_worry" -> chat(Hudhud.Talk.LOW)
            "t_wish" -> chat(Hudhud.Talk.WISH)
            "t_good_news", "t_joke", "t_laugh", "t_bored", "t_poem", "t_about_me" -> chat(Hudhud.Talk.CHAT)
            "t_ok" -> chat(Hudhud.Talk.FINE)
            "t_call", "t_wait" -> chat(Hudhud.Talk.ADDRESS)
            "t_advice_sales" -> Hudhud.Ask.Trend(Window.THIS_MONTH).same()
            "t_advice_credit" -> Hudhud.Ask.Advise(if (s.people.size == 1) Hudhud.AdviseOf.MORE_CREDIT else Hudhud.AdviseOf.CHASE, if (s.people.size == 1) s.people else emptyList()).same()
            "t_remember_me" -> about(Hudhud.AboutTopic.OWNER_NAME)
            "t_teach_word", "t_forget_it" -> about(Hudhud.AboutTopic.TEACHING)
            "t_voice" -> about(Hudhud.AboutTopic.SETTING_VOICE)
            "t_language" -> about(Hudhud.AboutTopic.LANGUAGES)
            "t_privacy" -> about(Hudhud.AboutTopic.PRIVACY)
            "t_app_price", "t_compare_apps" -> about(Hudhud.AboutTopic.APP)
            else -> when {
                id.startsWith("K") -> Hudhud.Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = id).same()
                id.startsWith("faq_") || id.startsWith("screen_") || id.startsWith("intro_") -> Hudhud.Ask.Help(id).same()
                // A matter of religion, of life, a puzzle, and everything outside: said plainly that he helps with the book and the app.
                else -> Hudhud.Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL).same()
            }
        }
    }
}
