package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.AnswerCard.Mood
import com.innovation313.roshankhata.data.AnswerCard.Row
import com.innovation313.roshankhata.data.BookEngine.About
import com.innovation313.roshankhata.data.BookEngine.By
import com.innovation313.roshankhata.data.BookEngine.Pick
import com.innovation313.roshankhata.data.BookEngine.Plan
import com.innovation313.roshankhata.data.BookEngine.Side
import com.innovation313.roshankhata.data.BookEngine.Want
import com.innovation313.roshankhata.data.MeantRoute.Route
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.W
import kotlin.math.abs

/**
 * The card of a [Hudhud.Ask.Meant] (2 Jan 2027): [MeantRoute] says what answers it, this reads the book and lays it out. Every figure is
 * [BookEngine]'s over [BookFacts], or the very card of an existing question; units are never added to one another, what carries no name or
 * no quantity is told apart, and "not written in the book" is said plainly. Reads only.
 *
 * Who may see: [AnswerGate]. A figure and a list of the shop need the reports' permission, the staff's the owner's; an existing question keeps
 * its own gate (a cashier is still told a named customer's balance, as his screens show it).
 */
object MeantAnswer {

    private const val TOP = 10

    suspend fun answer(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Meant, parties: List<PartyWithBalance>): AnswerCard {
        val s = ask.slots
        val label = MeantWords.line(c, ask, names(c, dao, ask, parties))
        // One name that several men could be: which of them, before anything of anybody is told. An entry asks it by its own form's question.
        if (s.oneOf && s.people.size > 1 && ask.meaning.door != "do") {
            val found = s.people.mapNotNull { id -> parties.firstOrNull { it.id == id } }
            if (found.size > 1) return AnswerBook.pick(c, found) { Hudhud.Ask.Meant(ask.meaning, s.copy(people = listOf(it), oneOf = false)) }
        }
        val route = MeantRoute.of(ask.meaning, s, c.now()) { id -> parties.firstOrNull { it.id == id }?.isCustomer }
        val card = lay(c, dao, ask, route, parties, label)
        val other = otherWay(c, dao, ask, parties)
        // A card with money on it is a card of money, whatever its own figure was: a hidden balance hides the line too.
        return card.copy(ask = ask, lines = card.lines + listOfNotNull(other), money = card.money || other != null)
    }

    /**
     * The same money going the other way, named and with its own figure, under a sum of one way: a sentence read the wrong way round then shows both,
     * each with its name, and is never a wrong figure with nothing beside it (the owner, 3 Jan 2027). One man's account says its own side already.
     */
    private suspend fun otherWay(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Meant, parties: List<PartyWithBalance>): String? {
        val m = MeantRoute.settled(ask.meaning, ask.slots)
        if (m.door != "book" || m.about !in TWO_WAYS || m.want != "amount" || m.pick != "none" || m.not || m.side != "in" && m.side != "out") return null
        if (m.about == "balance" && ask.slots.people.isNotEmpty() || ask.slots.by != null) return null
        val turned = ask.copy(meaning = ask.meaning.copy(side = if (m.side == "in") "out" else "in"))
        val label = MeantWords.line(c, turned, names(c, dao, turned, parties)) ?: return null
        val route = MeantRoute.of(turned.meaning, turned.slots, c.now()) { id -> parties.firstOrNull { it.id == id }?.isCustomer }
        if (route !is Route.Same && route !is Route.Book) return null
        val card = lay(c, dao, turned, route, parties, label).takeIf { it.money } ?: return null
        val figure = card.figure?.takeIf { it != AnswerBook.money(0.0) } ?: return null
        // That card's own heading, so both ways are named alike.
        val said = card.label ?: label
        return said + (if (said.any { it == '?' || it == '\u061F' }) " " else ": ") + Format.isolate(figure)
    }

    private val TWO_WAYS = setOf("balance", "payment", "cheque")

    /** The companies, villages and kinds of goods the book holds: read once when the assistant opens. */
    suspend fun places(dao: KhataDao): MeantPlaces {
        val goods = dao.productsOnce()
        fun tidy(l: List<String?>) = l.mapNotNull { it?.trim()?.takeIf { w -> w.length >= 2 } }.distinct()
        return MeantPlaces(tidy(goods.map { it.company }), tidy(dao.factParties().map { it.village }), tidy(goods.map { it.category } + dao.cashCategories()))
    }

    /** The names a meaning's line says, read once. A staff name is the owner's to see. */
    suspend fun names(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Meant, parties: List<PartyWithBalance>): MeantWords.Names {
        val goods = if (ask.slots.goods.isEmpty()) emptyMap() else dao.productsOnce().associate { it.id to it.name }
        val staff = if (ask.slots.staff.isEmpty() || !AnswerGate.staff() || c.viewer()) emptyMap() else dao.staffCardsOnce().associate { it.id to it.name }
        return MeantWords.Names({ id -> parties.firstOrNull { it.id == id }?.name }, goods::get, staff::get)
    }

    /** A question whose answer is a figure or a list of the shop's own ([AnswerBook]'s chips leave it out for the rest). */
    fun needsReports(a: Hudhud.Ask.Meant): Boolean = when (val r = MeantRoute.of(a.meaning, a.slots, System.currentTimeMillis())) {
        is Route.Same, is Route.Warranty, is Route.Repairs, is Route.Qr, is Route.WhichTime -> false
        is Route.Unkept -> r.beside != null && r.beside !is Route.Same
        is Route.NoReason -> r.beside != null && r.beside !is Route.Same
        else -> true
    }

    /** The owner's alone: the staff, and who changed what. */
    fun needsOwner(a: Hudhud.Ask.Meant): Boolean = a.meaning.about == "staff" || a.meaning.card == "r_commission" || a.meaning.card == "r_history"

    private suspend fun lay(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Meant, route: Route, parties: List<PartyWithBalance>, label: String?): AnswerCard {
        fun say(key: String, mood: Mood = Mood.CALM, open: ScreenId? = null) = AnswerCard(mood, label = label, lines = listOf(c.getString(key)), open = open)
        val s = ask.slots
        // The staff's own, and a helper's read-only copy is told none of it (BC-1610); [Route.Same] asks its own gate.
        val ownerOnly = route is Route.DaysAway || route is Route.Workers || route is Route.Commissions || route is Route.History ||
            route is Route.Book && route.plan.about in setOf(About.ATTENDANCE, About.STAFF_PAY)
        if (ownerOnly && (!AnswerGate.staff() || c.viewer())) return say(W.hudhud_owner_only_exact)
        val open = route is Route.Same || route is Route.Unkept || route is Route.NoReason || route is Route.Warranty || route is Route.Repairs || route is Route.Qr || route is Route.WhichTime
        if (!open && !AnswerGate.reports()) return say(W.hudhud_owner_only)
        return when (route) {
            is Route.Same -> AnswerBook.read(c, dao, route.ask, parties)
            is Route.Unkept -> beside(c, dao, ask, route.beside, parties, label, W.meant_beside, W.meant_not_kept)
            is Route.NoReason -> beside(c, dao, ask, route.beside, parties, label, W.meant_reason, W.meant_not_kept)
            is Route.WhichTime -> times(c, dao, ask, parties)
            is Route.Book -> plan(c, dao, route, label, parties)
            is Route.Balances -> {
                val rows = route.who.mapNotNull { id -> parties.firstOrNull { it.id == id } }.map { Row(it.id, it.name, AnswerBook.money(abs(it.balance)), AnswerBook.side(c, it.balance)) }
                if (rows.isEmpty()) say(W.meant_none) else AnswerCard(Mood.CALM, label = label, rows = rows, open = ScreenId.KHATA, money = true)
            }
            is Route.Oldest -> oldest(c, dao, route, parties, label)
            is Route.Gain -> gain(c, dao, route, s, label)
            is Route.PriceList -> prices(c, dao, route, s, label)
            is Route.OwnPrices -> {
                val rows = parties.filter { PriceTier.of(it.priceTier) != null }.sortedBy { it.name }
                listed(c, label, rows.map { Row(it.id, it.name, "", c.getString(if (it.priceTier == PriceTier.DEALER) W.tier_dealer else W.tier_wholesale)) }, ScreenId.KHATA, money = false)
            }
            is Route.ShelfWorth -> {
                val v = Valuation.compute(dao)
                val worth = v.rows.filter { (it.value ?: 0.0) > 0.0 }.sortedByDescending { it.value }
                if (worth.isEmpty()) say(W.meant_none, open = ScreenId.PRODUCTS)
                else AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(v.total), lines = listOfNotNull((v.rows.size - v.known).takeIf { it > 0 }?.let { c.getString(W.meant_untold, it.toString()) }),
                    rows = worth.take(TOP).map { Row(0, it.name, AnswerBook.money(it.value!!), it.onHand?.let { q -> Format.qty(q, it.unit) }, open = ScreenId.PRODUCTS) }, open = ScreenId.PRODUCTS, money = true)
            }
            is Route.NotCounted -> skipped(c, dao, route, label)
            is Route.DaysAway -> daysAway(c, dao, route, label)
            is Route.Workers -> workers(c, dao, route, s, label)
            is Route.NoPhone -> {
                val none = parties.filter { it.isCustomer && it.phone.isNullOrBlank() }.sortedBy { it.name }
                AnswerCard(Mood.CALM, label = label, figure = none.size.toString(), lines = rest(c, none.size), rows = none.take(TOP).map { Row(it.id, it.name, "", null) }, open = ScreenId.KHATA)
            }
            is Route.Pictures -> pictures(c, dao, ask, route, label, parties)
            is Route.Warranty -> {
                val rows = (BookRecords.warranties(dao, s.people.toSet()) as? BookRecords.Found.Rows)?.rows.orEmpty()
                val now = c.now()
                val (good, over) = rows.partition { it.holdsOn(now) }
                if (rows.isEmpty()) say(W.meant_no_warranty)
                else listed(c, label, (good + over.reversed()).map { w ->
                    val day = DayNumber.millis(w.till)?.let { Format.dateOnly(it) }.orEmpty()
                    Row(w.whoId ?: 0L, w.item, "", listOfNotNull(w.who, w.serials?.let { Format.ltr(it) }, c.getString(if (w.holdsOn(now)) W.warranty_till else W.warranty_over, day)).dotted())
                }, null, money = false)
            }
            is Route.Repairs -> {
                val rows = (BookRecords.jobs(dao, s.people.toSet()) as? BookRecords.Found.Rows)?.rows.orEmpty()
                if (rows.isEmpty()) say(W.meant_no_jobs)
                else listed(c, label, rows.map { j ->
                    val state = c.getString(when (j.state) { JobCard.WORKING -> W.job_state_working; JobCard.READY -> W.job_state_ready; JobCard.CLOSED -> W.job_state_closed; else -> W.job_state_received })
                    Row(j.partyId ?: 0L, j.item ?: j.number, state, listOfNotNull(j.customer, j.fault, j.due?.let { DayNumber.millis(it) }?.let { Format.dateOnly(it) }).dotted().ifBlank { null })
                }, null, money = false)
            }
            is Route.History -> history(c, dao, s, label, parties)
            is Route.BuyerPrices -> buyerPrices(c, dao, s, label)
            is Route.Commissions -> {
                val found = (BookRecords.commission(dao, route.span) as? BookRecords.Found.Rows)?.rows.orEmpty().filter { Money.isNotZero(it.second) && (s.staff.isEmpty() || it.first in s.staff) }
                val who = dao.staffCardsOnce().associate { it.id to it.name }
                if (found.isEmpty()) say(W.meant_none, open = ScreenId.STAFF)
                else AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(Money.round(found.sumOf { it.second })), rows = found.take(TOP).map { Row(0, who[it.first].orEmpty(), AnswerBook.money(it.second), null, open = ScreenId.STAFF) },
                    lines = rest(c, found.size), open = ScreenId.STAFF, money = true)
            }
            // The statement is made on the customer's own page, and shared from there by the owner's tap alone.
            is Route.Statement -> s.people.singleOrNull()?.let { id -> parties.firstOrNull { it.id == id } }?.let { p ->
                AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(abs(p.balance)), lines = listOf(AnswerBook.side(c, p.balance)), openParty = p.id, openLabel = W.hudhud_card_khata, money = true)
            } ?: AnswerBook.read(c, dao, Hudhud.Ask.NeedName(), parties)
            is Route.Qr -> AnswerBook.read(c, dao, Hudhud.Ask.Help("intro_customer_qr"), parties).let { card -> s.people.singleOrNull()?.let { card.copy(openParty = it, openLabel = W.hudhud_card_khata) } ?: card }
        }
    }

    /** What the book does not keep, said first, and the nearest true thing under it. */
    private suspend fun beside(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Meant, near: Route?, parties: List<PartyWithBalance>, label: String?, first: String, alone: String): AnswerCard {
        near ?: return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(alone)))
        if (near is Route.Unkept) return beside(c, dao, ask, near.beside, parties, label, first, alone)
        val card = lay(c, dao, ask, near, parties, null)
        // Refused or asked back: that alone is the answer, never "here it is" over nothing.
        if (card.choice || card.options.isNotEmpty() && card.figure == null && card.rows.isEmpty()) return card.copy(lines = listOf(c.getString(alone)) + card.lines)
        val refused = card.figure == null && card.rows.isEmpty() && card.lines.any { it == c.getString(W.hudhud_owner_only) || it == c.getString(W.hudhud_owner_only_exact) }
        if (refused) return card.copy(label = label)
        val holds = card.figure != null || card.rows.isNotEmpty() || card.lines.size > 1
        return card.copy(label = label, lines = listOf(c.getString(if (holds) first else alone)) + listOfNotNull(card.label.takeIf { holds && near is Route.Same }) + card.lines, spoken = null)
    }

    /** A time that was said and is none he can read: the same question over the times he can, each a row to tap. */
    private suspend fun times(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Meant, parties: List<PartyWithBalance>): AnswerCard {
        val names = names(c, dao, ask, parties)
        val options: List<Hudhud.Ask> = listOf("today", "this_month", "last_month").map { ask.copy(meaning = ask.meaning.copy(`when` = it)) }
        return AnswerCard(Mood.CALM, label = c.getString(W.hudhud_span_title), lines = listOf(c.getString(W.hudhud_span_rows)), options = options,
            optionLabels = options.associateWith { MeantWords.line(c, it as Hudhud.Ask.Meant, names).orEmpty() }, optionCard = true)
    }

    private fun rest(c: AnswerEnv, size: Int): List<String> = if (size > TOP) listOf(c.getString(W.meant_rest, (size - TOP).toString())) else emptyList()

    private fun listed(c: AnswerEnv, label: String?, rows: List<Row>, open: ScreenId?, money: Boolean): AnswerCard =
        if (rows.isEmpty()) AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.meant_none)), open = open)
        else AnswerCard(Mood.CALM, label = label, rows = rows.take(TOP), lines = rest(c, rows.size), open = open, money = money)

    // ------------------------------------------------------------------------------------------------ a plan over the book

    private fun pageOf(about: About): ScreenId? = when (about) {
        About.BALANCE, About.PAYMENT, About.PAID_OUT, About.PAID_BACK, About.PEOPLE, About.JOINED -> ScreenId.KHATA
        About.SALE -> ScreenId.SALES_REPORT
        About.PURCHASE -> ScreenId.BILLS
        About.EXPENSE -> ScreenId.CASHBOOK
        About.CHEQUE -> ScreenId.CHEQUES
        About.INSTALMENT -> ScreenId.PLANS
        About.ATTENDANCE, About.STAFF_PAY -> ScreenId.STAFF
        About.STOCK -> ScreenId.PRODUCTS
        About.PROMISE -> ScreenId.FOLLOW_UP
        About.EXPIRY -> ScreenId.EXPIRING
        About.ORDER -> ScreenId.ORDERS
        About.RETURN, About.REASON -> null
    }

    private fun figureOf(plan: Plan, value: Double, unit: String?): String = when (plan.want) {
        Want.AMOUNT, Want.DATE -> AnswerBook.money(value)
        Want.COUNT -> value.toLong().toString()
        Want.QUANTITY -> Format.qty(value, unit)
        Want.RATE -> AnswerBook.money(value) + (unit?.takeIf { it.isNotBlank() }?.let { " / " + UnitWords.label(it) } ?: "")
    }

    private fun monthWord(at: Long) = DateWords.format("MMMM yyyy", at)

    private suspend fun plan(c: AnswerEnv, dao: KhataDao, r: Route.Book, label: String?, parties: List<PartyWithBalance>): AnswerCard {
        val plan = r.plan
        val open = pageOf(plan.about)
        val money = plan.want == Want.AMOUNT || plan.want == Want.RATE || plan.want == Want.DATE
        fun none() = AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.meant_none)), open = open)
        val read = BookFacts.forPlan(dao, plan, c.now()) ?: return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_owner_only)))
        // A cheque that bounced or was cancelled is no money: it is in no sum of cheques, and is told on its own line.
        val sum = plan.about == About.CHEQUE && plan.status == null && plan.want == Want.AMOUNT && plan.by != By.RECORD
        val facts = if (sum) read.filter { it.status != ChequeStatus.BOUNCED && it.status != ChequeStatus.CANCELLED } else read
        return when (val a = BookEngine.answer(plan, facts)) {
            BookEngine.Answer.None -> if (sum) none().let { n -> n.copy(lines = chequeLines(c, plan, read).ifEmpty { n.lines }) } else if (r.count) none().copy(figure = "0") else none()
            BookEngine.Answer.NotWritten -> AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.meant_not_kept)), open = open)
            BookEngine.Answer.Refused -> AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_owner_only)))
            is BookEngine.Answer.Day -> AnswerCard(Mood.CALM, label = label, figure = Format.dateOnly(a.at),
                lines = listOfNotNull(listOfNotNull(a.who?.let { Format.isolate(it) }, a.amount.takeIf { Money.isPositive(abs(it)) }?.let { AnswerBook.money(it) }).dotted().ifBlank { null }), open = open, money = false)
            is BookEngine.Answer.Change -> AnswerCard(Mood.CALM, label = label, figure = (if (a.by > 0) "+" else "") + figureOf(plan, a.by, null),
                lines = listOf(figureOf(plan, a.now, null), figureOf(plan, a.before, null)).zip(listOfNotNull(plan.span, plan.against)) { f, d -> spanWords(d, c) + ": " + f }, open = open, money = money)
            is BookEngine.Answer.Figure -> {
                val lines = ArrayList<String>()
                if (plan.want != Want.COUNT && a.records > 1 && plan.about !in NOW) lines += c.getString(W.meant_times, a.records.toString())
                if (r.people && plan.want == Want.COUNT) BookEngine.answer(plan.copy(want = Want.COUNT, by = By.WHO), facts).let { it as? BookEngine.Answer.Rows }?.let { lines += c.getString(W.meant_persons, it.lines.size.toString()) }
                if (plan.about == About.CHEQUE) lines += chequeLines(c, plan, read)
                if (plan.about == About.PROMISE && plan.want == Want.AMOUNT) lines += c.getString(W.meant_day_only)
                if (plan.want == Want.COUNT && a.value == 0.0) lines += c.getString(W.meant_none)
                AnswerCard(Mood.CALM, label = label, figure = figureOf(plan, a.value, a.unit), lines = lines, open = open, money = money)
            }
            is BookEngine.Answer.Rows -> {
                val by = plan.by
                // A count of each alone is only a name; what was sold, came back or was ordered of each goods is told in its own unit.
                val named = plan.about == About.PEOPLE || plan.about == About.JOINED || plan.about == About.ATTENDANCE || r.count && plan.want == Want.COUNT
                val status = if (by == By.RECORD) facts.filter { it.about == plan.about }.groupBy { it.record } else emptyMap()
                val extra = ArrayList<String>()
                if (a.noName.isNotEmpty() && by != null) extra += a.noName.filter { plan.want != Want.AMOUNT || Money.isNotZero(it.value) }.map { c.getString(W.meant_noname, figureOf(plan, it.value, it.unit)) }
                if (a.untold > 0) extra += c.getString(W.meant_untold, a.untold.toString())
                if (plan.about == About.PROMISE && (plan.pick == Pick.MOST || plan.pick == Pick.LEAST)) extra += c.getString(W.meant_day_only)
                if (plan.about == About.ORDER && plan.want == Want.AMOUNT) a.lines.count { Money.isZero(it.value) }.takeIf { it > 0 }?.let { extra += c.getString(W.meant_untold, it.toString()) }
                if (a.lines.isEmpty()) return none().let { it.copy(lines = it.lines + extra) }
                // What is still to come or to pass is read soonest first; what was done, newest first.
                val ahead = plan.about in setOf(About.EXPIRY, About.PROMISE, About.INSTALMENT) || plan.status == ChequeStatus.PENDING && plan.about == About.CHEQUE
                val lines = if (by == By.RECORD && plan.pick == Pick.NONE && ahead) a.lines.sortedBy { it.at ?: Long.MAX_VALUE } else a.lines
                val rows = lines.take(TOP).map { l ->
                    val day = l.at?.let { if (by == By.MONTH) monthWord(it) else Format.dateOnly(it) }
                    val fact = l.record?.let { status[it] }?.firstOrNull()
                    val name = when {
                        by == By.DAY || by == By.MONTH -> day.orEmpty()
                        by == By.CATEGORY -> l.name?.let { if (plan.about == About.EXPENSE) AnswerWhy.categoryOf(c, it) else it }.orEmpty()
                        by == null -> ""
                        by == By.RECORD && plan.about == About.EXPIRY -> fact?.item.orEmpty()
                        by == By.RECORD && l.name == null && (plan.about == About.PAYMENT || plan.about == About.SALE) -> c.getString(W.hudhud_walk_in)
                        else -> l.name.orEmpty()
                    }
                    val goods = if (by == By.RECORD && plan.about == About.EXPIRY) fact?.who else if (by == By.RECORD && l.record != null) status[l.record].orEmpty().mapNotNull { it.item }.distinct().filter { it != name }.take(3).joinToString(", ").ifBlank { null } else null
                    val sub = listOfNotNull(goods, day.takeIf { by != By.DAY && by != By.MONTH }, fact?.let { stateWord(c, it) }).dotted().ifBlank { null }
                    // Nothing known of it but that it is there (an order with no rate written): no "Rs 0" in place of a figure.
                    val figure = if (named && by != By.VILLAGE) "" else if (plan.want == Want.AMOUNT && Money.isZero(l.value) && plan.about == About.ORDER) "" else figureOf(plan, l.value, l.unit)
                    Row(l.id?.takeIf { id -> by in PERSONS && parties.any { it.id == id } } ?: 0L, name.ifBlank { day ?: figure }, figure, sub, open = open.takeIf { by !in PERSONS })
                }
                // How many there are, where the list itself is the answer and is longer than a card.
                val total = a.lines.takeIf { r.count || it.size > 1 && plan.pick == Pick.NONE && by != null && (named || plan.butNot != null || it.size > TOP) }?.size?.toString()
                AnswerCard(Mood.CALM, label = label, figure = total, lines = extra + rest(c, a.lines.size), rows = rows, open = open, money = money)
            }
        }
    }

    private val NOW = setOf(About.BALANCE, About.STOCK, About.PEOPLE)
    private val PERSONS = setOf(By.WHO, By.RECORD)

    private fun spanWords(s: BookEngine.Span, c: AnswerEnv): String {
        val last = DayMath.startOfDay(minOf(s.to, c.now() + 1) - 1)
        val first = maxOf(s.from, 0L)
        return if (DayMath.startOfDay(first) >= last) Format.dateOnly(first) else Format.dateOnly(first) + " – " + Format.dateOnly(last)
    }

    /** Where a cheque stands, a day that has passed: the word a screen gives it. */
    private fun stateWord(c: AnswerEnv, f: BookEngine.Fact): String? = when (f.about) {
        About.CHEQUE -> c.getString(when (f.status) { ChequeStatus.CLEARED -> W.cheque_cleared; ChequeStatus.BOUNCED -> W.cheque_bounced; ChequeStatus.CANCELLED -> W.cheque_cancelled; else -> W.cheque_pending })
        About.PROMISE, About.INSTALMENT, About.EXPIRY -> if (f.status == BookFacts.MISSED) c.getString(W.hudhud_promise_passed) else null
        About.ATTENDANCE -> c.getString(when (f.status) { Payroll.HALF -> W.staff_half; Payroll.LEAVE -> W.staff_leave; Payroll.ABSENT -> W.staff_absent; else -> W.staff_present })
        About.STAFF_PAY -> c.getString(if (f.status == Payroll.ADVANCE) W.staff_advance else W.hudhud_l_salary_paid)
        else -> null
    }

    /** Of several cheques in one sum, how much waits, cleared and bounced: a bounced one is no money. */
    private fun chequeLines(c: AnswerEnv, plan: Plan, facts: List<BookEngine.Fact>): List<String> = if (plan.status != null) emptyList() else
        listOf(ChequeStatus.PENDING to W.cheque_pending, ChequeStatus.CLEARED to W.cheque_cleared, ChequeStatus.BOUNCED to W.cheque_bounced, ChequeStatus.CANCELLED to W.cheque_cancelled).mapNotNull { (st, w) ->
            (BookEngine.answer(plan.copy(status = st, by = null), facts) as? BookEngine.Answer.Figure)?.takeIf { it.records > 0 }?.let { c.getString(w) + ": " + figureOf(plan, it.value, null) }
        }

    // ------------------------------------------------------------------------------------------------ what needs more than a plan

    private suspend fun oldest(c: AnswerEnv, dao: KhataDao, r: Route.Oldest, parties: List<PartyWithBalance>, label: String?): AnswerCard {
        val moves = LedgerLines.agingMoves(dao, parties)
        val report = Aging.compute(parties, moves, c.now())
        val side = (if (r.side == Side.OUT) report.payable else report.receivable).filter { r.who.isEmpty() || it.partyId in r.who }
        // The newest: the last goods or money given (or taken) on credit, among those who still stand on that side.
        val last = moves.filter { it.isGiven == (r.side != Side.OUT) }.groupBy { it.partyId }.mapValues { (_, l) -> l.maxOf { it.timestamp } }
        val dated = side.mapNotNull { row -> (if (r.pick == Pick.LAST) last[row.partyId] else row.oldest)?.let { row to it } }
            .let { l -> if (r.pick == Pick.LAST) l.sortedByDescending { it.second } else l.sortedBy { it.second } }
        return listed(c, label, dated.map { (row, at) -> Row(row.partyId, row.name, AnswerBook.money(abs(row.balance)), Format.dateOnly(at) dot WhenWords.dayWord(at, c.now(), c.words).takeIf { it != Format.dateOnly(at) }) }, ScreenId.AGING, money = true)
    }

    private suspend fun gain(c: AnswerEnv, dao: KhataDao, r: Route.Gain, s: MeantSlots, label: String?): AnswerCard {
        val (from, to) = maxOf(r.span.from, 0L) to minOf(r.span.to, c.now() + 1)
        val goods = if (s.goods.isEmpty()) emptySet() else dao.productsOnce().filter { it.id in s.goods }.map { it.name.trim().lowercase() }.toSet()
        val people = if (s.people.isEmpty()) emptySet() else dao.factParties().filter { it.id in s.people }.map { it.name.trim().lowercase() }.toSet()
        val report = SalesReport.compute(dao, from, to)
        // Narrowed to what was named; the lines are the sales report's own.
        val kept = report.lines.filter { l -> (goods.isEmpty() || l.itemName.trim().lowercase() in goods) && (people.isEmpty() || l.customerName?.trim()?.lowercase() in people) &&
            (s.category == null || l.category.equals(s.category, true)) }
        val known = kept.filter { it.cost != null }
        if (known.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.insights_profit_none)), open = ScreenId.INSIGHTS)
        val key: (SoldLine) -> Any = { l ->
            when (r.by) {
                By.WHO -> l.customerName?.trim().orEmpty()
                By.DAY -> DayMath.startOfDay(l.timestamp)
                By.MONTH -> MonthWindow.startOf(l.timestamp)
                By.CATEGORY -> l.category?.trim().orEmpty()
                else -> l.itemName.trim()
            }
        }
        val each = known.groupBy { l -> key(l).let { if (it is String) it.lowercase() else it } }.values.map { ls -> key(ls.first()) to LineMath.round(ls.sumOf { it.revenue + it.rounding - it.cost!! }) }
        val note = listOfNotNull(if (known.size < kept.size) c.getString(W.meant_known_cost) else null)
        val want = if (r.none) each.filter { !Money.isPositive(it.second) } else each
        fun at(k: Any) = k as? Long ?: 0L
        val picked = when (r.pick) {
            Pick.MOST -> want.sortedByDescending { it.second }.take(1)
            Pick.LEAST -> want.sortedBy { it.second }.take(1)
            Pick.FIRST -> want.sortedBy { at(it.first) }.take(1)
            Pick.LAST -> want.sortedByDescending { at(it.first) }.take(1)
            else -> if (r.by == By.DAY || r.by == By.MONTH) want.sortedByDescending { at(it.first) } else want.sortedByDescending { it.second }
        }
        fun name(k: Any): String = when (k) { is Long -> if (r.by == By.MONTH) monthWord(k) else Format.dateOnly(k); else -> k as String }
        // "How many days at a loss": the days of each sort, counted.
        if (r.count) {
            val loss = each.count { Money.isPositive(-it.second) }
            return AnswerCard(Mood.CALM, label = label, figure = (if (r.none) want.size else loss).toString(), lines = note,
                rows = (if (r.none) want else each.filter { Money.isPositive(-it.second) }).sortedByDescending { at(it.first) }.take(TOP).map { Row(0, name(it.first), AnswerBook.money(it.second), null) }, open = ScreenId.SALES_REPORT, money = false)
        }
        if (picked.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.meant_none)) + note, open = ScreenId.SALES_REPORT)
        return AnswerCard(Mood.CALM, label = label, lines = note + rest(c, picked.size), rows = picked.take(TOP).map { (k, v) -> Row(0, name(k).ifBlank { c.getString(W.pos_walk_in) }, AnswerBook.money(v), null) },
            open = ScreenId.SALES_REPORT, money = true)
    }

    private suspend fun prices(c: AnswerEnv, dao: KhataDao, r: Route.PriceList, s: MeantSlots, label: String?): AnswerCard {
        val goods = dao.productsOnce().filter { p -> (s.goods.isEmpty() || p.id in s.goods) && (s.company == null || p.company?.trim().equals(s.company.trim(), true)) && (s.category == null || p.category?.trim().equals(s.category.trim(), true)) }
        val bought = if (r.out) dao.allPurchaseRates().groupBy({ it.productId }) { Cost.Purchase(it.qty, it.unit, it.rate) } else emptyMap()
        fun rate(p: Product): Double? = (if (r.out) Cost.rule(p, { bought[p.id].orEmpty() }, { bought[p.id].orEmpty() }) else p.salePrice ?: p.creditPrice)?.takeIf { it > 0.0 }
        val rated = goods.map { it to rate(it) }
        if (r.missing) return rated.filter { it.second == null }.sortedBy { it.first.name }.let { l ->
            listed(c, label, l.map { Row(0, it.first.name, "", null, open = ScreenId.PRODUCTS) }, ScreenId.PRODUCTS, money = false).let { if (l.isEmpty()) it else it.copy(figure = l.size.toString()) }
        }
        val known = rated.mapNotNull { (p, v) -> v?.let { p to it } }.filter { (s.over == null || it.second > s.over) && (s.under == null || it.second < s.under) }
        val shown = when (r.pick) {
            Pick.MOST -> known.maxOfOrNull { it.second }?.let { top -> known.filter { it.second == top } }.orEmpty()
            Pick.LEAST -> known.minOfOrNull { it.second }?.let { low -> known.filter { it.second == low } }.orEmpty()
            else -> known.sortedBy { it.first.name }
        }
        return listed(c, label, shown.map { (p, v) -> Row(0, p.name, AnswerBook.money(v) + (p.defaultUnit?.let { " / " + UnitWords.label(it) } ?: ""), null, open = ScreenId.PRODUCTS) }, ScreenId.PRODUCTS, money = true)
    }

    private suspend fun skipped(c: AnswerEnv, dao: KhataDao, r: Route.NotCounted, label: String?): AnswerCard {
        val today = DayCloseMath.dayOf(c.now())
        val from = DayCloseMath.dayOf(maxOf(r.span.from, 0L))
        // Today is still open; a day before the first count ever made is no day skipped.
        val until = minOf(DayCloseMath.dayOf(minOf(r.span.to, c.now() + 1) - 1), today - 1)
        val closed = dao.allDayClosesForBackup().map { it.day }.toSet()
        val first = closed.minOrNull() ?: return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_counter_none)), open = ScreenId.CASHBOOK)
        val missed = (maxOf(from, first)..until).filter { it !in closed }.reversed()
        return AnswerCard(Mood.CALM, label = label, figure = missed.size.toString(), lines = rest(c, missed.size), rows = if (r.count) emptyList() else missed.take(TOP).map { Row(0, Format.dateOnly(DayCloseMath.startOf(it)), "", null, open = ScreenId.CASHBOOK) }, open = ScreenId.CASHBOOK)
    }

    private suspend fun daysAway(c: AnswerEnv, dao: KhataDao, r: Route.DaysAway, label: String?): AnswerCard {
        val people = dao.staffCardsOnce().filter { it.isActive && (r.who.isEmpty() || it.id in r.who) }
        if (people.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.staff_none)), open = ScreenId.STAFF)
        val marks = BookFacts.read(dao, About.ATTENDANCE, c.now()).filter { it.at != null && it.at in r.span }.groupBy { it.whoId }
        // Every worker stands in it, with nought days where none is marked: "the least" is one of those.
        val each = people.map { p -> p to marks[p.id].orEmpty().let { l -> Triple(l.count { it.status == Payroll.ABSENT }, l.count { it.status == Payroll.HALF }, l.count { it.status == Payroll.LEAVE }) } }
        fun days(t: Triple<Int, Int, Int>) = t.first + t.third + t.second * 0.5
        val shown = when (r.pick) {
            Pick.MOST -> each.maxOf { days(it.second) }.let { top -> each.filter { days(it.second) == top } }
            Pick.LEAST -> each.minOf { days(it.second) }.let { low -> each.filter { days(it.second) == low } }
            else -> each.sortedByDescending { days(it.second) }
        }
        return listed(c, label, shown.map { (p, t) -> Row(0, p.name, Format.plain(days(t)), c.getString(W.staff_counts, t.first.toString(), t.second.toString(), t.third.toString()), open = ScreenId.STAFF) }, ScreenId.STAFF, money = false)
    }

    private suspend fun workers(c: AnswerEnv, dao: KhataDao, r: Route.Workers, s: MeantSlots, label: String?): AnswerCard {
        val all = dao.staffCardsOnce().filter { it.isActive && (s.staff.isEmpty() || it.id in s.staff) }
        if (all.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.staff_none)), open = ScreenId.STAFF)
        val shown = if (r.wages) when (r.pick) {
            Pick.MOST -> all.maxOf { it.monthlySalary }.let { v -> all.filter { it.monthlySalary == v } }
            Pick.LEAST -> all.minOf { it.monthlySalary }.let { v -> all.filter { it.monthlySalary == v } }
            else -> all.sortedByDescending { it.monthlySalary }
        } else all.sortedBy { it.createdAt }.let { l -> if (r.pick == Pick.LAST) listOf(l.last()) else listOf(l.first()) }
        return listed(c, label, shown.map { Row(0, it.name, if (r.wages) AnswerBook.money(it.monthlySalary) else "", if (r.wages) null else AnswerFacts.line(c, W.hudhud_l_joined, Format.dateOnly(it.createdAt)), open = ScreenId.STAFF) }, ScreenId.STAFF, money = r.wages)
    }

    // ------------------------------------------------------------------------------------------------ the records

    private suspend fun pictures(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Meant, r: Route.Pictures, label: String?, parties: List<PartyWithBalance>): AnswerCard {
        val s = ask.slots
        val span = MeantRoute.spanOf(ask.meaning, s, c.now()) ?: BookEngine.Span.ALL
        val found = (BookRecords.pictures(dao, r.kinds, s.people.toSet(), if (BookRecords.PictureOf.PERSON in r.kinds) BookEngine.Span.ALL else span) as? BookRecords.Found.Rows)
            ?: return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_owner_only)))
        val rows = found.rows.filter { p -> s.amount == null || p.amount != null && abs(p.amount - s.amount) < 0.5 }
        if (rows.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.meant_no_pictures)), openParty = s.people.singleOrNull())
        // One man's own picture: his name large, where he lives, and how his account stands. The reports' gate has been passed above.
        val face = com.innovation313.roshankhata.ui.HudhudCardLook.person(rows)
        parties.firstOrNull { face != null && it.id == face.whoId }?.let { p ->
            val place = dao.getParty(p.id)?.village?.trim()?.takeIf { it.isNotEmpty() }?.let(Format::isolate)
            return AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(abs(p.balance)), lines = listOfNotNull(place, AnswerBook.side(c, p.balance)), pictures = rows,
                owed = if (Money.isZero(p.balance)) null else p.balance > 0, openParty = p.id, money = true, spoken = { w -> w.getString(W.hudhud_on_screen) })
        }
        return AnswerCard(Mood.CALM, label = label, lines = rest(c, rows.size), pictures = rows.take(TOP), openParty = s.people.singleOrNull(), spoken = { w -> w.getString(W.hudhud_on_screen) })
    }

    private suspend fun history(c: AnswerEnv, dao: KhataDao, s: MeantSlots, label: String?, parties: List<PartyWithBalance>): AnswerCard {
        val of = s.people.map { "parties" to it } + s.goods.map { "products" to it }
        // Nobody and nothing named: the page that holds every line of it.
        if (of.isEmpty()) return AnswerBook.read(c, dao, Hudhud.Ask.Help("screen_audit"), parties)
        val rows = of.flatMap { (table, id) -> (BookRecords.history(dao, table, id) as? BookRecords.Found.Rows)?.rows.orEmpty() }.sortedByDescending { it.timestamp }
        return listed(c, label, AnswerRecordFacts.auditRows(c, dao, rows), ScreenId.AUDIT, money = false)
    }

    private suspend fun buyerPrices(c: AnswerEnv, dao: KhataDao, s: MeantSlots, label: String?): AnswerCard {
        val found = (BookRecords.prices(dao, s.goods.toSet()) as? BookRecords.Found.Rows)?.rows.orEmpty()
        val rows = found.flatMap { p ->
            listOf(W.hudhud_l_price to p.sale, W.credit_price_hint to p.credit, W.tier_wholesale to p.wholesale, W.tier_dealer to p.dealer).mapNotNull { (w, v) ->
                v?.takeIf { it > 0.0 }?.let { Row(0, c.getString(w), AnswerBook.money(it) + (p.unit?.let { u -> " / " + UnitWords.label(u) } ?: ""), p.name.takeIf { found.size > 1 }, open = ScreenId.PRODUCTS) }
            }
        }
        return if (rows.isEmpty()) AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_price_none)), open = ScreenId.PRODUCTS)
            else AnswerCard(Mood.CALM, label = label, rows = rows, open = ScreenId.PRODUCTS, money = true)
    }

    /**
     * Two or three questions the sentence could be ([MeantRead]), each a row in its own words and nothing answered. A row that reads like another, or
     * that the one asking may not open, is left out; one left alone is answered, and with none the first says itself why it is closed. After a
     * "no" ([Hudhud.Unsure.MEANT_NEXT]) the card says a short sorry, and one row alone is still only offered.
     */
    suspend fun choice(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.DidYouMean, parties: List<PartyWithBalance>): AnswerCard {
        val again = ask.unsure == Hudhud.Unsure.MEANT_NEXT
        val labels = LinkedHashMap<Hudhud.Ask, String>()
        for (o in ask.options) {
            val line = rowWords(c, dao, o, parties) ?: continue
            if (labels.values.none { MeantWords.same(it, line) } && AnswerBook.allowed(c, o)) labels[o] = line
        }
        if (again && labels.isEmpty()) return AnswerCard(Mood.CALM, lines = listOf(c.getString(W.meant_sorry_ask)), spoken = { w -> w.getString(W.meant_sorry_ask) })
        if (!again && labels.size < 2) return AnswerBook.read(c, dao, labels.keys.firstOrNull() ?: ask.options.firstOrNull() ?: Hudhud.Ask.Unknown, parties)
        val title = if (again) W.meant_sorry_next else W.hudhud_card_pick
        return AnswerCard(Mood.CALM, label = c.getString(title), options = labels.keys.toList(), optionLabels = labels, optionCard = true, quiet = true)
    }

    /** One row: a reading of the rules in the same words as the model's where they can be put so, else by its own chip and whom it is about. */
    private suspend fun rowWords(c: AnswerEnv, dao: KhataDao, o: Hudhud.Ask, parties: List<PartyWithBalance>): String? {
        MeantRead.asMeant(o)?.let { m -> MeantWords.line(c, m, names(c, dao, m, parties)) }?.let { return it }
        if (o is Hudhud.Ask.Meant) return null
        val chip = AnswerBook.chipLabel(c, o) ?: return null
        val who = HudhudDialogue.peopleOf(o)?.singleOrNull()?.let { id -> parties.firstOrNull { it.id == id }?.name }
            ?: HudhudDialogue.goodsOf(o)?.singleOrNull()?.let { id -> dao.productsOnce().firstOrNull { it.id == id }?.name }
        return listOfNotNull(chip, who?.let(Format::isolate)).dotted()
    }

    /** "Forget what you learnt", once [MeantStore.forget] has cleared it: said only after it is done. */
    fun forgotten(c: AnswerEnv) = AnswerCard(Mood.CALM, lines = listOf(c.getString(W.meant_forgot)), spoken = { w -> w.getString(W.meant_forgot) })
}
