package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.AnswerCard.Mood
import com.innovation313.roshankhata.data.AnswerCard.Row
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.ui.Format
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Hudhud's wider knowledge (13 Nov 2026, the owner: "Hudhud ko har cheez ka pata ho… kya kab aaya, kya kab gaya…
 * lekin accuracy 100%, fake data nahi"): a customer's number, last payment and limit; a product's price, stock,
 * purchase rate and which supplier is cheaper; the shop's profile; how many of anything were made today; where
 * cheques, plans, bills, stock and salaries stand; what came in and what happened today and who did it; the date.
 *
 * Every figure is read from the open shop's book by the rule of the screen the card opens — the stock by [Valuation]
 * (Products and the bell), money in by [KhataDao.customerReceivedBetween] (Insights), salaries by [Payroll] (Staff), suppliers' rates
 * by the bill lines Purchase rates reads — so Hudhud and the screen never disagree. Nothing is estimated: what the
 * book does not hold he says it does not hold ("No price is set for this item"), and the app's own counts that began
 * with this build say since when they count. Every answer only READS. Money (purchase rates, the day's takings) is
 * behind the REPORTS right like every figure; salaries and the shop's private details are the owner's alone (STAFF and
 * SETTINGS, the owner exactly — a manager is told so); numbers (phones, IBAN, tax, and any long number inside a customer's
 * private note) are shown and never said aloud — a customer may be standing at the counter. A customer's private note is
 * told in full, written and spoken, to whoever holds the phone, as his page shows it (14 Nov 2026, the owner).
 */
object AnswerFacts {

    // Every gate is asked through AnswerGate (the catalog holds each fact to the gate of the screen that shows it).
    internal fun reports() = AnswerGate.reports()

    internal fun staff() = AnswerGate.staff()

    private fun settings() = AnswerGate.settings()

    /** A figure behind the REPORTS right: the owner or a manager. */
    internal fun ownerOnly(c: AnswerEnv, label: String) =
        AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_owner_only)))

    /** A fact that only the owner may see (Staff, Business Profile's private part): a manager is told so too. */
    internal fun ownerExact(c: AnswerEnv, label: String) =
        AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_owner_only_exact)))

    /**
     * What [rows] of one product come to, unit by unit, the shelf's own unit ([own]) first. One unit alone is told as it was
     * sold. Several: a pack in the product's own unit ([Units.toBase]), the same unit under two words or none written added together
     * ([Units.agree]), and any other unit left as its own figure, since two different units are never added up.
     */
    internal fun soldByUnit(rows: List<ProductStat>, product: Product?, own: String?): List<Pair<Double, String?>> {
        val counted = rows.filter { it.qty > 0.0 && it.qty.isFinite() }
        if (counted.size <= 1) return counted.map { it.qty to it.unit }
        return counted.map { Units.toBase(product, it.qty, it.unit) }
            .groupBy { (_, u) -> Units.norm(u) ?: Units.norm(own) }
            .map { (_, same) -> Units.roundQty(same.sumOf { it.first }) to (same.firstNotNullOfOrNull { it.second?.takeIf(String::isNotBlank) } ?: own) }
            .sortedByDescending { (_, u) -> Units.agree(u, own) }
    }

    /** "Label: value", the value isolated so a name or a figure reads right in a right-to-left line. */
    fun line(label: String, value: String) = label + ": " + Format.isolate(value)

    private fun onOff(c: AnswerEnv, on: Boolean): String = c.getString(if (on) W.hudhud_l_on else W.hudhud_l_off)

    private fun sealWord(s: SealChoice): String = when (s) {
        SealChoice.APP -> W.seal_choice_app
        SealChoice.OWN -> W.seal_choice_own
        SealChoice.NONE -> W.seal_choice_none
    }

    internal fun line(c: AnswerEnv, label: String, value: String) = line(c.getString(label), value)

    internal fun whenOf(c: AnswerEnv, t: Long) = WhenWords.whenWords(t, c.now(), c.words)

    internal fun dayOf(c: AnswerEnv, t: Long) = WhenWords.dayWord(t, c.now(), c.words)

    /** A count as a figure. */
    internal fun n(count: Int): String = count.toString()

    /**
     * A party's opening balance ([EntryKind.OPENING], schema 45: owed from before this book, brought in when the book began),
     * netted, with its side, as the statement's "Opening balance" says it; null when none of his lines is one (17 Nov 2026,
     * audit L015). His first entry's day is then the day the book took him in, not the day he began dealing.
     */
    private fun openingLine(c: AnswerEnv, points: List<LedgerPoint>): String? {
        val opening = points.filter { it.isOpening }
        if (opening.isEmpty()) return null
        val net = opening.sumOf { if (it.isGiven) it.amount else -it.amount }
        return line(c.getString(W.pdf_stmt_opening), AnswerBook.money(abs(net)) dot AnswerBook.side(c, net))
    }

    /**
     * Days given outright instead of a window (16 Nov 2026, audit T31: a day or a month named, "15 tareekh", "November"):
     * the card's heading, the days as [from, to), and whether they are one day (the day book then opens on it).
     */
    class Over(val label: String, val span: Pair<Long, Long>, val oneDay: Boolean)

    /** The span asked, or today when none was. */
    private fun spanOf(c: AnswerEnv, window: VoiceQuestion.Window?): Pair<Long, Long> = MonthWindow.done(window ?: VoiceQuestion.Window.TODAY, c.now())   // what was made: so far (BC-1360/1361)

    internal fun heading(c: AnswerEnv, title: String, window: VoiceQuestion.Window?): String =
        if (window == null) c.getString(title) else c.getString(title) dot c.getString(AnswerBook.windowWord(window))

    // ------------------------------------------------------------------------------------------------ people

    /**
     * A named customer's or supplier's fact. A payment is what he paid (a customer's "I got") or what the shop paid
     * him (a supplier's "I gave"), as his page shows it; his private note is asked for by its own words ([Hudhud.Facet.NOTE])
     * and is not in his details, which stay what they were.
     */
    suspend fun person(
        c: AnswerEnv, dao: KhataDao, ids: List<Long>, facet: Hudhud.Facet, parties: List<PartyWithBalance>,
        window: VoiceQuestion.Window? = null
    ): AnswerCard {
        val found = ids.mapNotNull { id -> parties.firstOrNull { it.id == id } }
        if (found.isEmpty()) return AnswerBook.unknown(c)
        if (found.size > 1) return if (window == null) AnswerBook.pick(c, found, facet) else AnswerBook.pick(c, found) { Hudhud.Ask.Person(listOf(it), facet, window) }
        val p = found.first()
        val party = dao.getParty(p.id)
        val name = p.name
        // A supplier's balance only with REPORTS (BC-828, D46): his other facts as before, without that line.
        val balance = if (AnswerBook.balanceShown(p)) {
            line(c.getString(W.hudhud_l_balance), AnswerBook.money(abs(p.balance)) dot AnswerBook.side(c, p.balance))
        } else null
        // A supplier's payments and entries are what the shop paid or owes him (BC-864, the owner's yes of 8 Dec 2026 to D46's
        // gap): their amounts too only with REPORTS, by the same rule as his balance; the date, the way, the goods stay.
        val amounts = AnswerBook.balanceShown(p)
        return when (facet) {
            Hudhud.Facet.PHONE -> {
                val phone = party?.phone?.takeIf { it.isNotBlank() }
                if (phone == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_no_phone, name)), openParty = p.id)
                } else {
                    AnswerCard(Mood.CALM, label = name, figure = Format.ltr(phone), lines = listOf(c.getString(W.hudhud_l_phone)),
                        openParty = p.id, secrets = listOf(phone),
                        spoken = { w -> name + ": " + w.getString(W.hudhud_on_screen) })
                }
            }
            Hudhud.Facet.DETAILS -> {
                val points = LedgerLines.of(dao, listOf(p.id))
                val first = points.minOfOrNull { it.timestamp }
                val lines = listOfNotNull(
                    c.getString(if (p.isCustomer) W.customer else W.supplier),
                    party?.fatherName?.takeIf { it.isNotBlank() }?.let { line(c, W.hudhud_l_father, it) },
                    party?.village?.takeIf { it.isNotBlank() }?.let { line(c, W.hudhud_l_village, it) },
                    party?.phone?.takeIf { it.isNotBlank() }?.let { line(c.getString(W.hudhud_l_phone), Format.ltr(it)) },
                    first?.let { line(c, W.hudhud_l_since, Format.dateOnly(it)) },
                    if (amounts) openingLine(c, points) else null,
                    if (points.isEmpty()) c.getString(W.party_no_entries) else balance
                )
                AnswerCard(Mood.CALM, label = name, lines = lines, openParty = p.id,
                    secrets = listOfNotNull(party?.phone?.takeIf { it.isNotBlank() }))
            }
            Hudhud.Facet.LAST_PAYMENT -> {
                val points = LedgerLines.of(dao, listOf(p.id))
                // A customer pays with an "I got"; the shop pays a supplier with an "I gave".
                val money = dao.moneyEntryIds(p.id).toSet()   // goods brought back, a bill's row or an opening balance is no payment (R8b-05)
                val last = points.filter { it.isGiven != p.isCustomer && it.id in money }.maxByOrNull { it.timestamp }
                if (last == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOfNotNull(c.getString(W.hudhud_no_payment), balance), openParty = p.id)
                } else {
                    val at = whenOf(c, last.timestamp)
                    // How it came and its reference, when the entry holds them (15 Nov 2026); an unrecorded way is not cash.
                    val entry = dao.getEntry(last.id)
                    val paid = entry?.let { PaymentMethod.said(c.words, it.paymentMethod, it.paymentRef) }
                    AnswerCard(Mood.CALM, label = name, figure = if (amounts) AnswerBook.money(last.amount) else null,
                        lines = listOfNotNull(
                            line(c, W.hudhud_l_last_payment, at),
                            entry?.entryNumber?.takeIf { it.isNotBlank() }?.let { line(c, W.hudhud_l_entry_no, it) },
                            paid?.let { line(c, W.hudhud_l_entry_paid, it) },
                            balance
                        ),
                        openParty = p.id, money = amounts,
                        secrets = listOfNotNull(entry?.paymentRef?.takeIf { it.isNotBlank() }))
                }
            }
            Hudhud.Facet.LAST_ENTRY -> {
                val last = LedgerLines.of(dao, listOf(p.id)).maxByOrNull { it.timestamp }
                if (last == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.party_no_entries)), openParty = p.id)
                } else {
                    // An opening balance (schema 45) says so: it is money owed from before the book, not a sale or a payment.
                    val way = c.getString(if (last.isGiven) W.i_gave else W.i_got) dot
                        (if (last.isOpening) c.getString(W.pdf_stmt_opening) else null)
                    // What the entry itself says (15 Nov 2026): its number, how it was paid, the goods, its note and, for who may
                    // see who wrote what, the writer — each only when the entry holds it (an unrecorded way is not cash).
                    val entry = dao.getEntry(last.id)
                    val items = if (entry == null) emptyList() else dao.itemsOfEntry(entry.id)
                    val paid = entry?.let { PaymentMethod.said(c.words, it.paymentMethod, it.paymentRef) }
                    val entryNote = entry?.note?.takeIf { it.isNotBlank() }
                    val writer = if (AnswerGate.reports()) entry?.createdBy?.takeIf { it.isNotBlank() } else null
                    // The entry's own rate list, season and chance of recovery (15 Nov 2026, the catalog's last columns): each only when
                    // the entry holds it. The season is the owner's own pick (never the one worked out from the date) and only where the
                    // shop keeps seasons; a doubtful debt is the owner's private judgement, so it is told with REPORTS only.
                    val rateWord = when (entry?.rateType) {
                        RateType.CASH -> c.getString(W.rate_type_cash)
                        RateType.CREDIT -> c.getString(W.rate_type_credit)
                        else -> null
                    }
                    val seasonWord = if (entry != null && last.isGiven && c.seasons())
                        SeasonBook.Season.fromKey(entry.season)?.let { c.seasonName(it) } else null
                    val doubtWord = if (AnswerGate.reports() && entry?.recovery == Recovery.DOUBTFUL)
                        c.getString(W.recovery_doubtful) else null
                    // Each goods line with what the receipt says of it (15 Nov 2026, records group): its rate, a free item's mark and the
                    // dealer's advice (crop, pest, dose) — ReceiptGoods' own words, so the card and the receipt agree.
                    val goods = if (items.isNotEmpty()) items.joinToString("; ") { ei ->
                        val what = Format.goods(ei.itemName, ei.quantity, ei.unit).orEmpty()
                        val rate: Double? = ei.rate
                        val price = when {
                            ei.isBonus -> " (" + c.getString(W.bonus_tag) + ")"
                            rate != null && amounts -> " \u00D7 " + AnswerBook.money(rate)
                            else -> ""
                        }
                        what + price + (ReceiptGoods.advice(ei)?.let { a -> " \u2014 $a" }.orEmpty())
                    } else entry?.let { Format.goods(it.itemName, it.quantity, it.unit) }
                    AnswerCard(Mood.CALM, label = name, figure = if (amounts) AnswerBook.money(last.amount) else null,
                        lines = listOfNotNull(
                            line(c, W.hudhud_l_last_entry, whenOf(c, last.timestamp) dot way),
                            entry?.entryNumber?.takeIf { it.isNotBlank() }?.let { line(c, W.hudhud_l_entry_no, it) },
                            paid?.let { line(c, W.hudhud_l_entry_paid, it) },
                            goods?.takeIf { it.isNotBlank() }?.let { line(c, W.hudhud_l_entry_goods, it) },
                            entryNote?.let { line(c, W.hudhud_l_entry_note, it) },
                            writer?.let { line(c, W.hudhud_l_entry_by, it) },
                            rateWord?.let { line(c, W.rate_type_label, it) },
                            seasonWord?.let { c.getString(W.season_entry, it) },
                            doubtWord?.let { line(c, W.recovery_label, it) },
                            balance
                        ),
                        openParty = p.id, money = amounts,
                        secrets = entryNote?.let { HudhudNote.secretsIn(it) }.orEmpty() +
                            listOfNotNull(entry?.paymentRef?.takeIf { it.isNotBlank() }))
                }
            }
            Hudhud.Facet.SINCE -> {
                val points = LedgerLines.of(dao, listOf(p.id))
                val first = points.minOfOrNull { it.timestamp }
                if (first == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.party_no_entries)), openParty = p.id)
                } else {
                    AnswerCard(Mood.CALM, label = name, figure = Format.dateOnly(first),
                        lines = listOfNotNull(c.getString(W.hudhud_l_since), line(c, W.hudhud_l_entries, n(points.size)),
                            party?.let { line(c, W.hudhud_l_added, Format.dateOnly(it.createdAt)) }, if (amounts) openingLine(c, points) else null),
                        openParty = p.id)
                }
            }
            Hudhud.Facet.ENTRIES -> {
                val days = window?.let { MonthWindow.done(it, c.now()) }
                val points = LedgerLines.of(dao, listOf(p.id)).filter { days == null || it.timestamp >= days.first && it.timestamp < days.second }
                val gave = points.filter { it.isGiven }
                val got = points.filter { !it.isGiven }
                AnswerCard(Mood.CALM, label = name dot window?.let { c.getString(AnswerBook.windowWord(it)) }, figure = n(points.size),
                    lines = listOf(
                        c.getString(W.hudhud_l_entries),
                        line(c.getString(W.i_gave), n(gave.size) dot if (amounts) AnswerBook.money(gave.sumOf { it.amount }) else null),
                        line(c.getString(W.i_got), n(got.size) dot if (amounts) AnswerBook.money(got.sumOf { it.amount }) else null)
                    ),
                    openParty = p.id)
            }
            Hudhud.Facet.LIMIT -> {
                // One rule for "a limit is set" and "over it" (D28, 16 Dec 2026, batch F3): CreditLimit, as the room card and the party list.
                val limit = CreditLimit.of(party?.creditLimit)
                if (limit == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOfNotNull(c.getString(W.hudhud_limit_none), balance), openParty = p.id)
                } else if (!amounts) {
                    // The limit and how much of it is used would tell the shop's payable (BC-864): only with REPORTS.
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_owner_only)), openParty = p.id)
                } else {
                    // Two decimals, half up, never contradicting at / over (BC-1370: the raw quotient was printed, "36.66833333333333%").
                    val used = Format.percent(CreditLimit.usedPercent(p.balance, limit) ?: 0.0) + "%"
                    val over = CreditLimit.isOver(p.balance, limit)
                    AnswerCard(if (over) Mood.CARE else Mood.CALM, label = name, figure = AnswerBook.money(limit),
                        lines = listOfNotNull(c.getString(W.credit_limit), balance, line(c, W.hudhud_l_limit_used, used)),
                        openParty = p.id, money = true)
                }
            }
            Hudhud.Facet.PROMISE -> {
                val day = party?.harvestPromise
                if (day == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOfNotNull(c.getString(W.hudhud_promise_none), balance), openParty = p.id)
                } else {
                    val passed = DayMath.startOfDay(day) < DayMath.startOfDay(c.now()) && Money.isPositive(p.balance)
                    AnswerCard(if (passed) Mood.CARE else Mood.CALM, label = name, figure = Format.dateOnly(day),
                        lines = listOfNotNull(c.getString(W.hudhud_l_promise), if (passed) c.getString(W.hudhud_promise_passed) else null, balance),
                        openParty = p.id)
                }
            }
            Hudhud.Facet.NOTE -> {
                // The owner's private note (14 Nov 2026, the owner: whoever holds the phone sees everything): told whole, a line of
                // the note to a line of the card, as the customer's page shows it. A long number in it is shown and never said.
                val note = party?.note?.trim().orEmpty()
                when {
                    note.isNotEmpty() -> AnswerCard(Mood.CALM, label = name,
                        lines = listOf(c.getString(W.party_note_label)) + HudhudNote.linesOf(note).map { Format.isolate(it) },
                        openParty = p.id, secrets = HudhudNote.secretsIn(note),
                        // At a counter the note is written, never said: the customer may be standing there (D8, T39).
                        quiet = AnswerGate.atCounter())
                    // A helper's copy of the book carries no private note at all: "none saved" would not be true there.
                    c.viewer() -> AnswerCard(Mood.CALM, label = name,
                        lines = listOf(c.getString(W.hudhud_note_helper)), openParty = p.id)
                    else -> AnswerCard(Mood.CALM, label = name,
                        lines = listOf(c.getString(W.hudhud_note_none, Format.isolate(name))), openParty = p.id)
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ goods

    /**
     * One name that is several products ("Urea" for Urea Sona, Urea Fatima, Urea Engro; 26 Nov 2026, the owner's phone, BC-408).
     * Stock and price are answered for every one of them, a row each with its company, and stock's total when every row is
     * counted in one unit — the question asked is answered, never turned into "which one?". Any other fact is a choice whose
     * rows ask that same fact of the one tapped (they opened the products list before, and the question was lost).
     */
    private suspend fun severalGoods(
        c: AnswerEnv, dao: KhataDao, found: List<Product>, facet: Hudhud.GoodsFacet, window: VoiceQuestion.Window?
    ): AnswerCard {
        fun askOne(p: Product) = Hudhud.Ask.Goods(listOf(p.id), facet, window)
        return when (facet) {
            Hudhud.GoodsFacet.STOCK -> {
                val stock = Valuation.compute(dao).rows.associateBy { it.productId }
                val each = found.map { it to stock[it.id] }
                val rows = each.map { (p, s) ->
                    val have: Double? = s?.onHand
                    Row(0, p.name, if (have == null) c.getString(W.stock_no_movement) else Format.qty(have, s?.unit),
                        listOfNotNull(p.company?.takeIf { it.isNotBlank() }, if (s?.isLow == true) c.getString(W.hudhud_t_low) else null)
                            .dotted().ifBlank { null },
                        open = ScreenId.PRODUCTS, ask = askOne(p))
                }
                val total: String? = HudhudGoodsTotal.of(each.map { (_, s) -> s?.onHand to s?.unit })
                    ?.let { (sum, unit) -> Format.qty(sum, unit) }
                AnswerCard(if (each.any { (_, s) -> s?.isLow == true }) Mood.CARE else Mood.CALM, label = c.getString(W.hudhud_l_stock),
                    figure = total, lines = listOfNotNull(total?.let { c.getString(W.hudhud_l_total) }),
                    rows = rows, open = ScreenId.PRODUCTS)
            }
            Hudhud.GoodsFacet.PRICE -> {
                val rows = found.map { p ->
                    val v = p.salePrice ?: p.creditPrice
                    val unit = p.defaultUnit?.takeIf { it.isNotBlank() }
                    Row(0, p.name, v?.let { AnswerBook.money(it) + (unit?.let { u -> " / " + UnitWords.label(u) } ?: "") }
                        ?: c.getString(W.hudhud_price_none),
                        // Under the heading "Cash price" a product that has only a credit price says so (R8b-18).
                        listOfNotNull(if (p.salePrice == null && p.creditPrice != null) c.getString(W.credit_price_hint) else null, p.company?.takeIf { it.isNotBlank() }).dotted().ifEmpty { null },
                        open = ScreenId.PRODUCTS, ask = askOne(p))
                }
                AnswerCard(Mood.CALM, label = c.getString(W.hudhud_l_cash_price), rows = rows, open = ScreenId.PRODUCTS)
            }
            else -> AnswerCard(Mood.CALM, label = c.getString(W.hudhud_pick_party),
                rows = found.map { Row(0, it.name, "", it.company, open = ScreenId.PRODUCTS, ask = askOne(it)) }, quiet = true, choice = true)
        }
    }

    /**
     * A product's facts: price and stock for everyone at the counter; what it cost, which supplier charged what and how
     * much sold, behind REPORTS. Suppliers' rates are their last rate each, from the bill lines (Purchase rates' own
     * reading), cheapest first, with the day each was charged — an old rate stands beside its date, never as today's.
     */
    suspend fun goods(c: AnswerEnv, dao: KhataDao, ids: List<Long>, facet: Hudhud.GoodsFacet, window: VoiceQuestion.Window?): AnswerCard {
        val products = dao.productsOnce()
        val found = ids.mapNotNull { id -> products.firstOrNull { it.id == id } }
        if (found.isEmpty()) return AnswerBook.unknown(c)
        if (found.size > 1) return severalGoods(c, dao, found, facet, window)
        val p = found.first()
        val name = p.name
        val unit = p.defaultUnit?.takeIf { it.isNotBlank() }
        fun perUnit(v: Double) = AnswerBook.money(v) + (unit?.let { " / " + UnitWords.label(it) } ?: "")
        // A bill line's rate is told in the line's own unit (R8b-06, R8b-19): sugar bought as "a bag at 5,000" was "Rs 5,000 / kg".
        fun rateIn(v: Double, u: String?) = AnswerBook.money(v) + (u?.takeIf { it.isNotBlank() }?.let { " / " + UnitWords.label(it) } ?: "")
        // Not caught (stage 7, F2): a valuation that failed is no product with "no stock line" or one that is not low.
        val stock = Valuation.compute(dao).rows.firstOrNull { it.productId == p.id }
        val lines = dao.supplierRateLinesOnce().filter { l ->
            l.rate > 0.0 && (l.productId == p.id || (l.productId == null && l.productName.trim().equals(name.trim(), ignoreCase = true)))
        }.sortedByDescending { it.billDate }
        fun priceLines(): List<String> = listOfNotNull(
            p.salePrice?.let { line(c, W.hudhud_l_cash_price, perUnit(it)) },
            p.creditPrice?.let { line(c, W.credit_price_hint, perUnit(it)) }
        )
        // Read once into locals: the shared module's properties do not smart-cast here.
        val onHand: Double? = stock?.onHand
        val stockUnit: String? = stock?.unit
        val isLow = stock?.isLow == true
        fun stockLine(): String? = if (stock == null) null else line(c, W.hudhud_l_stock,
            if (onHand == null) c.getString(W.stock_no_movement) else Format.qty(onHand, stockUnit))
        val open = ScreenId.PRODUCTS
        return when (facet) {
            Hudhud.GoodsFacet.PRICE -> {
                val pl = priceLines()
                if (pl.isEmpty()) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_price_none)), open = open)
                } else {
                    val v = p.salePrice ?: p.creditPrice ?: 0.0
                    AnswerCard(Mood.CALM, label = name, figure = perUnit(v), lines = pl, open = open, money = true)
                }
            }
            Hudhud.GoodsFacet.STOCK -> {
                if (onHand == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.stock_no_movement)), open = open)
                } else {
                    val left = Format.qty(onHand, stockUnit)
                    AnswerCard(if (isLow) Mood.CARE else Mood.CALM, label = name, figure = left,
                        lines = listOfNotNull(c.getString(W.hudhud_l_stock), if (isLow) c.getString(W.hudhud_t_low) else null),
                        open = open)
                }
            }
            Hudhud.GoodsFacet.COST -> {
                if (!reports()) return ownerOnly(c, name)
                val cost = p.costPrice ?: stock?.cost
                val last = lines.firstOrNull()
                if (cost == null && last == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_cost_none)), open = ScreenId.SUPPLIER_RATES)
                } else {
                    AnswerCard(Mood.CALM, label = name, figure = cost?.let { perUnit(it) } ?: rateIn(last!!.rate, last.unit),
                        lines = listOfNotNull(c.getString(W.hudhud_l_cost),
                            last?.let { line(c, W.hudhud_l_last_in, it.supplierName dot Format.dateOnly(it.billDate) dot rateIn(it.rate, it.unit)) }),
                        open = ScreenId.SUPPLIER_RATES, money = true)
                }
            }
            Hudhud.GoodsFacet.SUPPLIERS -> {
                if (!reports()) return ownerOnly(c, name)
                // Each supplier's own last rate, cheapest first.
                // Cheapest inside one unit: a kilo at 95 is not cheaper than a bag at 4,500 (R8b-19).
                val each = lines.groupBy { it.supplierId }.values.map { it.first() }.sortedWith(compareBy({ it.unit?.trim()?.lowercase(Locale.ROOT).orEmpty() }, { it.rate }))
                if (each.isEmpty()) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_rates_none)), open = ScreenId.SUPPLIER_RATES)
                } else {
                    // "Cheapest" is D60's one rule (wave 2, BC-703): each supplier's last rate within SupplierRates.FRESH_DAYS, in one
                    // unit only ([HudhudRanks.quotes]) — an old rate or another unit is listed below, never named the cheapest.
                    // The units judged over the fresh lines only (wave 3, L5, BC-723).
                    val fresh = HudhudRanks.freshOneUnit(lines.map {
                        HudhudRanks.RateLine("", it.productName, it.unit, it.supplierId, it.supplierName, it.rate, it.billDate, it.billId)
                    }, c.now(), SupplierRates.FRESH_DAYS)
                    val cheap = fresh.firstOrNull()
                    val dear = fresh.lastOrNull()
                    val inUnit = cheap?.let { q -> lines.firstOrNull { it.supplierName == q.supplierName && it.rate == q.rate }?.unit }
                    AnswerCard(Mood.CALM, label = name,
                        lines = listOfNotNull(
                            cheap?.let { line(c, W.hudhud_l_cheapest, it.supplierName dot rateIn(it.rate, inUnit)) },
                            if (fresh.size > 1 && dear != null) line(c, W.hudhud_l_dearest, dear.supplierName dot rateIn(dear.rate, inUnit)) else null
                        ),
                        rows = each.take(TOP).map { Row(it.supplierId, it.supplierName, rateIn(it.rate, it.unit), Format.dateOnly(it.billDate)) },
                        open = ScreenId.SUPPLIER_RATES, money = true)
                }
            }
            Hudhud.GoodsFacet.LAST_IN -> {
                val last = lines.firstOrNull()
                if (last == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_rates_none)), open = ScreenId.BILLS)
                } else {
                    val rate = if (reports()) rateIn(last.rate, last.unit) else null
                    AnswerCard(Mood.CALM, label = name, figure = Format.dateOnly(last.billDate),
                        lines = listOf(c.getString(W.hudhud_l_last_in), last.supplierName dot rate),
                        rows = listOf(Row(last.supplierId, last.supplierName, if (reports()) rateIn(last.rate, last.unit) else "", Format.dateOnly(last.billDate))),
                        open = ScreenId.BILLS)
                }
            }
            Hudhud.GoodsFacet.BUYERS -> {
                // The days asked, when a span was said ("aaj Urea kis ne li"); else every sale of it.
                val (from, to) = if (window == null) 0L to Long.MAX_VALUE else MonthWindow.done(window, c.now())
                val who = dao.customersWhoBought(p.id, from, to)
                val shown = if (window == null) name else name dot c.getString(AnswerBook.windowWord(window))
                // The screen opens on the same days (17 Nov 2026, audit L020); with no span, or the whole book, on its own windows.
                val extras = if (window == null || window == VoiceQuestion.Window.ALL_TIME) OpenWith.ProductBuyers(p.id, p.name)
                else OpenWith.ProductBuyers(p.id, p.name, from, to)
                // The buyers query carries no balance (it says 0 for everyone): each one's balance is read as Khata adds
                // it up, or a buyer who owes would be said to be settled.
                val balances = if (who.isEmpty()) emptyMap() else dao.partiesWithBalanceOnce().associate { it.id to it.balance }
                // D46 (BC-815): the buyers are several people nobody asked about by name: their balances only with REPORTS.
                val figures = reports()
                if (who.isEmpty()) {
                    AnswerCard(Mood.CALM, label = shown, lines = listOf(c.getString(if (window == null) W.hudhud_buyers_none else W.hudhud_buyers_none_span)))
                } else {
                    AnswerCard(Mood.CALM, label = shown, figure = n(who.size), lines = listOf(c.getString(W.hudhud_t_customers)),
                        rows = who.take(TOP).map { b ->
                            val balance = balances[b.id] ?: 0.0
                            Row(b.id, b.name, if (figures) AnswerBook.money(abs(balance)) else "", if (figures) AnswerBook.side(c, balance) else null)
                        },
                        open = ScreenId.PRODUCT_CUSTOMERS, openWith = extras)
                }
            }
            Hudhud.GoodsFacet.SOLD -> {
                val w = window ?: VoiceQuestion.Window.THIS_MONTH
                val label = name dot c.getString(AnswerBook.windowWord(w))
                if (!reports()) return ownerOnly(c, label)
                val (from, to) = MonthWindow.done(w, c.now())     // this month so far (D15-19), as Insights' best goods
                // BC-1611 (22 Dec 2026): the book gives a row for each unit it was sold in, and only the first was told. Every row counts now:
                // a pack is turned into the shelf's unit, and a unit that cannot be turned (kilos beside bags) keeps its own figure.
                val sold = soldByUnit(dao.topProductsBetween(from, to, ALL_PRODUCTS)
                    .filter { it.name.trim().equals(name.trim(), ignoreCase = true) }, p, stockUnit ?: unit)
                if (sold.isEmpty()) {
                    AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_sold_none)))
                } else {
                    val q = sold.joinToString(" + ") { (qty, u) -> Format.isolate(Format.qty(qty, u)) }
                        .let { if (sold.size == 1) Format.qty(sold[0].first, sold[0].second) else it }
                    AnswerCard(Mood.GOOD, label = label, figure = q, lines = listOf(c.getString(W.hudhud_l_sold)),
                        open = ScreenId.SALES_REPORT)
                }
            }
            Hudhud.GoodsFacet.COVER -> {
                // How long the shelf lasts at the last 30 days' pace (StockCover); a book younger than that is divided by its own age.
                val label = name dot c.getString(W.hudhud_chip_cover)
                if (!reports()) return ownerOnly(c, label)
                val now = c.now()
                val first = dao.firstSaleAt()
                val windowDays = if (first != null && first > now - StockCover.WINDOW_MS)
                    kotlin.math.ceil((now - first) / 86_400_000.0).toInt().coerceIn(1, StockCover.DAYS) else StockCover.DAYS
                val soldRows = dao.topProductsBetween(now - StockCover.WINDOW_MS, now + 86_400_000L, ALL_PRODUCTS)
                    .filter { it.name.trim().equals(name.trim(), ignoreCase = true) }
                val sold = StockCover.soldBase(soldRows, p, stockUnit ?: unit)
                when (val cover = StockCover.of(onHand, sold, windowDays)) {
                    is StockCover.Cover.Days -> {
                        val basis = c.getString(W.hudhud_cover_basis, windowDays, Format.qty(Format.rough(cover.perDay), stockUnit ?: unit))
                        if (cover.days == 0) {
                            AnswerCard(Mood.CARE, label = label, lines = listOf(c.getString(W.hudhud_cover_under_day), basis), open = open)
                        } else {
                            // BC-1483 / S5.1 (19 Dec 2026): a forecast says so in its headline ("Andaza: 12 din"); past a year the pace of
                            // the last 30 days says nothing exact, so no day count is made of it (an "1410 days" was stated flat).
                            val days = if (cover.days > COVER_YEAR_DAYS) c.getString(W.hudhud_cover_over_year)
                                else c.getString(W.hudhud_cover_estimate, c.quantity(WP.radar_days, cover.days, cover.days))
                            AnswerCard(if (isLow || cover.days <= 7) Mood.CARE else Mood.CALM, label = label,
                                figure = days,
                                lines = listOf(line(c, W.hudhud_l_stock, Format.qty(onHand ?: 0.0, stockUnit)), basis), open = open)
                        }
                    }
                    StockCover.Cover.NoStock -> AnswerCard(Mood.CARE, label = label, lines = listOf(c.getString(W.hudhud_cover_out)), open = open)
                    StockCover.Cover.NoSales -> AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_cover_no_sales)), open = open)
                    StockCover.Cover.Unknown -> AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.stock_no_movement)), open = open)
                }
            }
            // ---- The pack and the record (15 Nov 2026, the catalog's records group). What is printed on the pack, where it is kept
            // and when it came into the book is told to everyone who can open the product's screen; what it cost stays behind REPORTS.
            Hudhud.GoodsFacet.LABEL -> {
                val said = listOfNotNull(
                    p.company, p.category, p.productType, p.technicalName, p.formulation, p.registrationNumber
                ).any { it.isNotBlank() }
                if (!said) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_product_fields_none)), open = open)
                } else {
                    fun text(v: String?, label: String) = v?.trim()?.takeIf { it.isNotEmpty() }?.let { line(c, label, it) }
                    AnswerCard(Mood.CALM, label = name,
                        lines = listOfNotNull(
                            text(p.company, W.csv_col_company), text(p.category, W.csv_col_category),
                            text(p.productType, W.csv_col_type), text(p.technicalName, W.hudhud_l_technical),
                            text(p.formulation, W.hudhud_l_formulation), text(p.registrationNumber, W.hudhud_l_reg)
                        ),
                        open = open, secrets = listOfNotNull(p.registrationNumber?.trim()?.takeIf { it.isNotEmpty() }))
                }
            }
            Hudhud.GoodsFacet.BARCODE -> {
                val code = p.barcode?.trim()?.takeIf { it.isNotEmpty() }
                if (code == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_product_fields_none)), open = open)
                } else {
                    AnswerCard(Mood.CALM, label = name, figure = Format.ltr(code), lines = listOf(c.getString(W.csv_col_barcode)),
                        open = open, secrets = listOf(code))
                }
            }
            Hudhud.GoodsFacet.PACK -> {
                val packUnit = p.packUnit?.trim()?.takeIf { it.isNotEmpty() }
                val size = p.packSize
                val tax = p.taxRate
                val variant = p.variant?.trim()?.takeIf { it.isNotEmpty() }
                if (packUnit == null && size == null && p.packPrice == null && variant == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_product_fields_none)), open = open)
                } else {
                    AnswerCard(Mood.CALM, label = name,
                        lines = listOfNotNull(
                            packUnit?.let { line(c, W.hudhud_l_pack, it dot size?.let { s -> Format.qty(s, unit) }) },
                            p.packPrice?.let { line(c, W.product_pack_price, AnswerBook.money(it)) },
                            variant?.let { line(c, W.hudhud_l_variant, it) }
                        ),
                        open = open)
                }
            }
            Hudhud.GoodsFacet.TAX -> {
                val rate = p.taxRate
                if (rate == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_product_fields_none)), open = open)
                } else {
                    AnswerCard(Mood.CALM, label = name, figure = c.getString(W.scheme_reward_pct_value, Format.percent(rate)),
                        lines = listOf(c.getString(W.product_tax_rate)), open = open)
                }
            }
            Hudhud.GoodsFacet.SHELF -> {
                val place = p.note?.trim()?.takeIf { it.isNotEmpty() }
                if (place == null) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_product_fields_none)), open = open)
                } else {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(line(c, W.hudhud_l_shelf, place)), open = open,
                        secrets = HudhudNote.secretsIn(place))
                }
            }
            Hudhud.GoodsFacet.ADDED -> {
                AnswerCard(Mood.CALM, label = name, figure = Format.dateOnly(p.createdAt), lines = listOf(c.getString(W.hudhud_l_added)), open = open)
            }
            Hudhud.GoodsFacet.BATCHES -> {
                // What is left of each batch, soonest expiry first: Fefo's own figure, the one the counter and Expiry read.
                val lots = Fefo.lots(dao, p).filter { it.left > 0.0 }
                    .sortedWith(compareBy({ it.expiryDate ?: Long.MAX_VALUE }, { it.batchNumber.orEmpty() }))
                if (lots.isEmpty()) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_batches_none)), open = open)
                } else {
                    val soonest = lots.firstNotNullOfOrNull { it.expiryDate }
                    val now = c.now()
                    AnswerCard(if (soonest != null && soonest < now) Mood.CARE else Mood.CALM, label = name,
                        figure = soonest?.let { Format.dateOnly(it) } ?: n(lots.size),
                        lines = listOf(c.getString(if (soonest != null) W.expiry_date else W.inspector_count_batches)),
                        rows = lots.take(TOP).map { l ->
                            Row(0, l.batchNumber?.takeIf { it.isNotBlank() } ?: name, Format.qty(l.left, l.unit ?: stockUnit ?: unit),
                                l.expiryDate?.let { d -> Format.dateOnly(d) })
                        },
                        open = open, secrets = lots.mapNotNull { it.batchNumber?.takeIf { b -> b.isNotBlank() } })
                }
            }
            Hudhud.GoodsFacet.SCHEME -> {
                // The company schemes of this product's company (the Schemes screen's own match is by the company's name).
                val company = p.company?.trim()?.takeIf { it.isNotEmpty() }
                val mine = if (company == null) emptyList() else dao.observeSchemes().first()
                    .filter { !it.isDeleted && it.company?.trim().equals(company, ignoreCase = true) }
                if (mine.isEmpty()) {
                    AnswerCard(Mood.CALM, label = name, lines = listOf(c.getString(W.hudhud_scheme_none)), open = ScreenId.SCHEMES)
                } else {
                    schemeAnswer(c, dao, mine, name)
                }
            }
            Hudhud.GoodsFacet.OVERVIEW -> {
                val all = priceLines() + listOfNotNull(stockLine()) +
                    if (reports()) listOfNotNull(lines.firstOrNull()?.let {
                        line(c, W.hudhud_l_last_in, it.supplierName dot Format.dateOnly(it.billDate) dot rateIn(it.rate, it.unit))
                    }) else emptyList()
                val price = p.salePrice ?: p.creditPrice
                AnswerCard(Mood.CALM, label = name, lines = all.ifEmpty { listOf(c.getString(W.hudhud_price_none)) }, open = open, money = true)
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the shop

    /**
     * The shop's profile as Business Profile holds it; a field never filled in is said to be empty, not invented.
     *
     * Who is told what (14 Nov 2026, the owner's choice A: a cashier sees only what his own screens show). Business
     * Profile is the owner's screen (SETTINGS), but the shop's name, address, phone, currency and trade are on what a
     * cashier hands out and reads every day (receipts, cards, rate lists, posters, every amount), so they are told to
     * everyone. The shop's country (no screen of a cashier names it), email, tax number and bank details (account
     * title, IBAN, wallet) are the private part: the owner only, here as there — and they are left out of the
     * whole-profile card too, so a number a cashier may not see is never in a line or in [AnswerCard.secrets].
     * `scripts/gen_hudhud_catalog.py` holds each of these to the screen that shows it.
     */
    fun shop(c: AnswerEnv, facet: Hudhud.ShopFacet): AnswerCard {
        val name = c.profile.businessName()
        val address = c.profile.businessAddress()
        val phone = c.profile.businessPhone()
        val owner = settings()
        val email = if (owner) c.profile.businessEmail() else null
        val tax = if (owner) c.profile.strn() else null
        val country = c.profile.country()
        val countryName = Locale("", country.code).getDisplayCountry(c.locale).ifBlank { country.code }
        val trade = c.profile.trade()?.let { c.tradeLabel(it) }
        val nameUrdu = c.profile.businessNameUrdu()?.takeIf { it.isNotBlank() }
        val terms = if (owner) c.profile.termsAndConditions()?.takeIf { it.isNotBlank() } else null
        val open = ScreenId.BUSINESS_SETTINGS
        /** One field: written on the card; said aloud only when it is words, never a number (a phone, a tax number). */
        fun one(label: (AnswerEnv) -> String, value: String?, sayIt: Boolean): AnswerCard =
            if (value.isNullOrBlank()) {
                AnswerCard(Mood.CALM, label = label(c), lines = listOf(c.getString(W.hudhud_not_set)), open = open)
            } else {
                AnswerCard(Mood.CALM, label = label(c), figure = if (sayIt) value else Format.ltr(value), open = open,
                    secrets = if (sayIt) emptyList() else listOf(value))
            }
        fun res(id: String): (AnswerEnv) -> String = { it.getString(id) }
        return when (facet) {
            Hudhud.ShopFacet.NAME -> one(res(W.business_name), name, true)
            Hudhud.ShopFacet.ADDRESS -> one(res(W.business_address), address, true)
            Hudhud.ShopFacet.PHONE -> one(res(W.hudhud_l_phone), phone, false)
            Hudhud.ShopFacet.EMAIL ->
                if (!owner) ownerExact(c, c.getString(W.hudhud_l_email)) else one(res(W.hudhud_l_email), email, false)
            Hudhud.ShopFacet.TAX ->
                if (!owner) ownerExact(c, c.profile.taxLabel()) else one({ it.profile.taxLabel() }, tax, false)
            Hudhud.ShopFacet.CURRENCY -> one(res(W.hudhud_l_currency), c.profile.currency(), true)
            Hudhud.ShopFacet.COUNTRY ->
                if (!owner) ownerExact(c, c.getString(W.hudhud_l_country)) else one(res(W.hudhud_l_country), countryName, true)
            Hudhud.ShopFacet.TRADE -> one(res(W.hudhud_l_trade), trade, true)
            Hudhud.ShopFacet.BANK -> if (!owner) ownerExact(c, c.getString(W.hudhud_l_bank)) else {
                val bank = listOfNotNull(
                    c.profile.bankName()?.takeIf { it.isNotBlank() },
                    c.profile.bankAccountTitle()?.takeIf { it.isNotBlank() },
                    c.profile.bankIban()?.takeIf { it.isNotBlank() }?.let { Format.ltr(it) },
                    c.profile.bankJazzCash()?.takeIf { it.isNotBlank() }?.let { Format.ltr(it) }
                )
                if (bank.isEmpty()) one(res(W.hudhud_l_bank), null, false)
                else AnswerCard(Mood.CALM, label = c.getString(W.hudhud_l_bank), lines = bank, open = open,
                    secrets = listOfNotNull(c.profile.bankIban(), c.profile.bankJazzCash()).filter { it.isNotBlank() })
            }
            Hudhud.ShopFacet.ALL -> {
                val lines = listOfNotNull(
                    address?.takeIf { it.isNotBlank() }?.let { line(c, W.business_address, it) },
                    phone?.takeIf { it.isNotBlank() }?.let { line(c.getString(W.hudhud_l_phone), Format.ltr(it)) },
                    email?.takeIf { it.isNotBlank() }?.let { line(c.getString(W.hudhud_l_email), Format.ltr(it)) },
                    tax?.takeIf { it.isNotBlank() }?.let { line(c.profile.taxLabel(), Format.ltr(it)) },
                    trade?.let { line(c, W.hudhud_l_trade, it) },
                    if (owner) line(c, W.hudhud_l_country, countryName) else null,
                    line(c, W.hudhud_l_currency, c.profile.currency()),
                    // What the shop prints (15 Nov 2026, the catalog's profile fields): the name it uses in Urdu and the terms on every
                    // invoice. The Urdu name is on posters and cards anyone prints, so it is everyone's; the terms are written on the settings screen, so they are the owner's, cut at 200 letters.
                    nameUrdu?.let { line(c, W.business_name_urdu, it) },
                    terms?.let { line(c, W.invoice_terms, if (it.length > 200) it.take(200).trimEnd() + "\u2026" else it) },
                    // How the papers and the entry flow behave (25 Nov 2026, H6): the settings screen's own words, the owner's alone.
                    if (owner && !c.profile.otherTradeName().isNullOrBlank()) c.profile.otherTradeItems()?.takeIf { it.isNotBlank() }?.let { line(c, W.trade_other_items_label, it) } else null,
                    if (owner) c.profile.photoOnStatement()?.let { line(c, W.bp_photo, onOff(c, it)) } else null,
                    if (owner) c.profile.sealChoice()?.let { line(c, W.seal_choice_title, c.getString(sealWord(it))) } else null,
                    if (owner) c.profile.paymentOnReminder()?.let { line(c, W.bp_pay_reminder, onOff(c, it)) } else null,
                    if (owner) c.profile.askShareAfterEntry()?.let { line(c, W.bp_ask_share, onOff(c, it)) } else null
                )
                AnswerCard(Mood.CALM, label = name?.takeIf { it.isNotBlank() } ?: c.getString(W.hudhud_chip_shop),
                    lines = if (name.isNullOrBlank()) listOf(c.getString(W.hudhud_not_set)) + lines else lines, open = open,
                    secrets = listOfNotNull(phone, email, tax).filter { it.isNotBlank() } + HudhudNote.secretsIn(terms.orEmpty()))
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ about

    /**
     * [parties] are the book's customers, by which the send log's ids are named (D71); a caller that passes none gets the log's
     * answer without names, so AnswerBook passes its own list.
     */
    fun about(c: AnswerEnv, topic: Hudhud.AboutTopic, parties: List<PartyWithBalance> = emptyList()): AnswerCard = when (topic) {
        Hudhud.AboutTopic.APP -> said(c, W.hudhud_about_app, ScreenId.ABOUT)
        // The developer, said by Hudhud himself (14 Nov 2026, the owner), and in the full mode the
        // owner chose with the line that the work is by Allah's grace and tawfiq. Nobody asked for that line, so it is no part of the answer
        // elsewhere (22 Dec 2026, BC-1591).
        Hudhud.AboutTopic.MAKER -> AnswerCard(
            Mood.CALM, lines = listOfNotNull(c.getString(W.hudhud_about_maker), if (c.faithMode().devotional) c.getString(W.hudhud_faith_credit) else null),
            open = ScreenId.ABOUT
        )
        Hudhud.AboutTopic.TAWHEED -> faith(c, HudhudFaith.Topic.TAWHEED)
        Hudhud.AboutTopic.HAMD -> faith(c, HudhudFaith.Topic.HAMD)
        Hudhud.AboutTopic.RISALAT -> faith(c, HudhudFaith.Topic.RISALAT)
        // The app's own history and his own story (14 Nov 2026, [HudhudStory]): asked for by their own words, nothing else.
        Hudhud.AboutTopic.APP_STARTED, Hudhud.AboutTopic.APP_PUBLISHED, Hudhud.AboutTopic.HUDHUD_ADDED,
        Hudhud.AboutTopic.APP_JOURNEY -> history(c, topic)
        Hudhud.AboutTopic.HOOPOE_STORY -> story(c)
        // Who a prophet (peace be upon them) was (16 Dec 2026, BC-1281, D15-21): no religious fact of his own, only where to learn it.
        Hudhud.AboutTopic.PROPHET_ASKED, Hudhud.AboutTopic.PROPHET_SULAIMAN -> AnswerCard(Mood.CALM, lines = listOf(c.getString(W.hudhud_about_prophet)))
        Hudhud.AboutTopic.PRIVACY -> said(c, W.hudhud_about_privacy, ScreenId.ABOUT)
        Hudhud.AboutTopic.LANGUAGES -> said(c, W.hudhud_about_languages, ScreenId.LANGUAGE)
        // D71: where the phone keeps the send log, the owner is told who had a reminder opened or a PDF or statement shared today (never "delivered").
        Hudhud.AboutTopic.SENT_LOG ->
            if (!c.keepsSendLog) said(c, W.hudhud_about_sent_log, ScreenId.FOLLOW_UP)
            else if (!AnswerGate.staff()) ownerExact(c, c.getString(W.followup_title))
            else sentToday(c, parties)
        // The settings door (D67, BC-729): where the setting is, and the screen opens on a tap. Nothing is changed and no PIN is taken.
        Hudhud.AboutTopic.SETTING_LANGUAGE -> said(c, W.hudhud_about_set_language, ScreenId.LANGUAGE)
        Hudhud.AboutTopic.SETTING_PIN ->
            if (AnswerGate.staff()) said(c, W.hudhud_about_set_pin, ScreenId.STAFF) else ownerExact(c, c.getString(W.hudhud_t_staff))
        Hudhud.AboutTopic.SETTING_VOICE -> said(c, W.hudhud_about_set_voice, null)
        Hudhud.AboutTopic.SETTING_ANY -> said(c, W.hudhud_about_set_any, null).copy(options = listOf(Hudhud.Ask.Abilities))
        // A complaint or a cut sentence, and "meri baat suno" (D69, BC-730): he is asked to say it again; nothing is guessed.
        // Turned to the owner by the name he gave, else said plainly (4 Dec 2026, BC-750): "Bhaijaan" was written into all four for
        // every shopkeeper.
        Hudhud.AboutTopic.HEAR_AGAIN -> saidTo(c, W.hudhud_about_hear_again, W.hudhud_about_hear_again_named).copy(options = listOf(Hudhud.Ask.Abilities))
        Hudhud.AboutTopic.EXPLAIN_WHAT -> said(c, W.hudhud_about_explain_what, null)
        Hudhud.AboutTopic.LISTENING -> saidTo(c, W.hudhud_about_listening, W.hudhud_about_listening_named)
        Hudhud.AboutTopic.TEACHING -> saidTo(c, W.hudhud_about_teaching, W.hudhud_about_teaching_named).copy(options = listOf(Hudhud.Ask.Abilities))
        Hudhud.AboutTopic.ENTRY_CHANGE -> saidTo(c, W.hudhud_about_entry_change, W.hudhud_about_entry_change_named)
        // A write Hudhud never makes (7 Dec 2026, BC-800, BC-801, BC-803): what it is and where it is done, the screen on a tap.
        // Nothing is written; the salary's screen is the owner's (Staff, D62), so a cashier is told it is the owner's.
        Hudhud.AboutTopic.STOCK_IN -> said(c, W.hudhud_about_stock_in, ScreenId.BILLS)
        Hudhud.AboutTopic.STOCK_FIX -> said(c, W.hudhud_about_stock_fix, ScreenId.PRODUCTS)
        Hudhud.AboutTopic.STOCK_ALERT -> said(c, W.hudhud_about_stock_alert, ScreenId.PRODUCTS)
        Hudhud.AboutTopic.EXPENSE_ENTRY -> said(c, W.hudhud_about_expense_entry, ScreenId.CASHBOOK)
        Hudhud.AboutTopic.STAFF_PAY_ENTRY ->
            if (AnswerGate.staff()) said(c, W.hudhud_about_staff_pay_entry, ScreenId.STAFF) else ownerExact(c, c.getString(W.hudhud_t_staff))
        Hudhud.AboutTopic.RATE_CHANGE -> said(c, W.hudhud_about_rate_change, ScreenId.PRODUCTS)
        Hudhud.AboutTopic.NAME_STORY -> AnswerCard(Mood.GOOD, lines = listOf(c.getString(W.hudhud_about_name_story)))
        Hudhud.AboutTopic.VERSION -> {
            val version = HudhudReadFailure.bestEffort<String?>(null) { c.appVersion() } ?: "?"
            AnswerCard(Mood.CALM, lines = listOf(c.getString(W.hudhud_about_version, version)), open = ScreenId.ABOUT)
        }
        Hudhud.AboutTopic.OWNER_NAME -> {
            val me = c.callMe()
            if (me == null) {
                AnswerCard(Mood.CALM, lines = listOf(c.getString(W.hudhud_owner_unnamed)), openLabel = W.hudhud_settings,
                    voiceSettings = true)
            } else {
                AnswerCard(Mood.GOOD, label = me, lines = listOf(c.getString(W.hudhud_owner_named, Format.isolate(me))),
                    openLabel = W.hudhud_settings, voiceSettings = true)
            }
        }
    }

    /**
     * Tawheed, hamd and sana, the Prophet's ﷺ risalat — asked for by name and nothing else ([HudhudFaith]): his two spoken
     * paragraphs, then the verses as quotations, which are shown and never said, and the note that the words are a brief
     * meaning and not a translation. Whose words they are is the mode's (22 Dec 2026, BC-1591): "In Islam, …" for everybody who asks,
     * the owner's own devotional wording ("so we say: …") in [FaithMode.FULL].
     */
    private fun faith(c: AnswerEnv, topic: HudhudFaith.Topic): AnswerCard {
        val words = faithWords(topic, c.faithMode())
        return AnswerCard(
            Mood.CALM, lines = words.map { c.getString(it) },
            verses = HudhudFaith.versesOf(topic).map { AnswerCard.Verse(it.surah, it.ref, it.arabic) },
            verseNote = c.getString(W.hudhud_faith_note),
            // A matter of faith is told quietly: no call before it, no glad hop after it, and its Personal tab (HudhudSheet).
            reverent = true,
            spoken = { w -> words.joinToString(" ") { HudhudSpeech.withoutVerseRefs(w.getString(it)) } }
        )
    }

    /** The two paragraphs of [topic] in [mode]'s wording. */
    internal fun faithWords(topic: HudhudFaith.Topic, mode: FaithMode): List<String> = if (mode.devotional) when (topic) {
        HudhudFaith.Topic.TAWHEED -> listOf(W.hudhud_faith_tawheed_1, W.hudhud_faith_tawheed_2)
        HudhudFaith.Topic.HAMD -> listOf(W.hudhud_faith_hamd_1, W.hudhud_faith_hamd_2)
        HudhudFaith.Topic.RISALAT -> listOf(W.hudhud_faith_risalat_1, W.hudhud_faith_risalat_2)
    } else when (topic) {
        HudhudFaith.Topic.TAWHEED -> listOf(W.hudhud_faith_told_tawheed_1, W.hudhud_faith_told_tawheed_2)
        HudhudFaith.Topic.HAMD -> listOf(W.hudhud_faith_told_hamd_1, W.hudhud_faith_told_hamd_2)
        HudhudFaith.Topic.RISALAT -> listOf(W.hudhud_faith_told_risalat_1, W.hudhud_faith_told_risalat_2)
    }

    // ------------------------------------------------------------------------------------------------ his story, the app's history

    /** The ten parts of Hudhud's own story, then the Quran's outcome ([HudhudStory]): one string each, in the app's nine languages. */
    private val STORY = listOf(
        W.hudhud_story_1, W.hudhud_story_2, W.hudhud_story_3, W.hudhud_story_4,
        W.hudhud_story_5, W.hudhud_story_6, W.hudhud_story_7, W.hudhud_story_8,
        W.hudhud_story_9, W.hudhud_story_10, W.hudhud_story_11
    )

    /**
     * The hoopoe of Prophet Sulaiman (peace be upon him), in his own first person as far as the Quran speaks of him
     * (Surah An-Naml, 27:16-44), then the Quran's own telling from where it goes on without him, and the outcome as the
     * Quran says it: the queen's submission to Allah (27:44). The two verses that matter most are shown in Arabic under
     * the words and never said aloud; the words themselves are a brief telling, not a translation, and say so, and send
     * the owner to a qualified scholar. Everything is read out in the voice's own language, a sentence at a time, with
     * the verse addresses left out for the ear.
     */
    private fun story(c: AnswerEnv): AnswerCard = AnswerCard(
        Mood.CALM, label = c.getString(W.hudhud_t_story),
        lines = STORY.map { c.getString(it) },
        verses = HudhudStory.VERSES.map { AnswerCard.Verse(it.surah, it.ref, it.arabic) },
        verseNote = c.getString(W.hudhud_story_note),
        reverent = true,
        spoken = { w -> STORY.joinToString(" ") { HudhudSpeech.withoutVerseRefs(w.getString(it)) } }
    )

    /** A day of the app's history as a moment: midday, so that no time zone moves it to another day. */
    private fun millisOf(d: HistoryDay): Long =
        Calendar.getInstance().apply { clear(); set(d.year, d.month - 1, d.day, 12, 0, 0) }.timeInMillis

    /** [d] written in [c]'s language (the voice's own words when he is asked again for another voice). */
    private fun dayText(c: AnswerEnv, d: HistoryDay): String =
        DateWords.format("d MMMM yyyy", millisOf(d), c.locale)

    /** Whole calendar days from [d] to today, never below nought. */
    private fun daysSince(c: AnswerEnv, d: HistoryDay): Long =
        (DayMath.dayNumber(c.now()) - DayMath.dayNumber(millisOf(d))).coerceAtLeast(0)

    /**
     * When the app began, when it was published and when Hudhud was added — only the days the project's own records hold
     * ([AppHistory]): the first work saved, Google's production access, the day it was confirmed public, the first work on
     * Hudhud. The exact first day everyone could see it on Google Play is not in them, and he says so. The word is always
     * "published", never "launched" (the owner's rule). A test build says that it is one. Read from nothing in the book.
     */
    private fun history(c: AnswerEnv, topic: Hudhud.AboutTopic): AnswerCard {
        val started = Format.isolate(dayText(c, AppHistory.STARTED))
        val hudhud = Format.isolate(dayText(c, AppHistory.HUDHUD))
        val startedLine = c.getString(W.hudhud_hist_started, started)
        val publishedLine = c.getString(
            W.hudhud_hist_published, Format.isolate(dayText(c, AppHistory.PLAY_ACCESS)), Format.isolate(dayText(c, AppHistory.PUBLIC_BY))
        )
        val hudhudLine = c.getString(W.hudhud_hist_hudhud, hudhud)
        val testBuild = c.testBuild()
        val testLine = c.getString(W.hudhud_hist_test_build)
        val sinceFirst = line(c, W.hudhud_l_days_since, n(daysSince(c, AppHistory.STARTED).toInt()))
        val sinceHudhud = line(c, W.hudhud_l_days_hudhud, n(daysSince(c, AppHistory.HUDHUD).toInt()))
        return when (topic) {
            Hudhud.AboutTopic.APP_STARTED -> AnswerCard(Mood.CALM, lines = listOf(startedLine, sinceFirst))
            Hudhud.AboutTopic.APP_PUBLISHED ->
                AnswerCard(Mood.CALM, lines = listOfNotNull(publishedLine, testLine.takeIf { testBuild }))
            Hudhud.AboutTopic.HUDHUD_ADDED -> AnswerCard(Mood.CALM, lines = listOf(hudhudLine, sinceHudhud))
            else -> AnswerCard(
                Mood.CALM, label = c.getString(W.hudhud_t_history),
                lines = listOfNotNull(startedLine, publishedLine, hudhudLine, sinceFirst, sinceHudhud, testLine.takeIf { testBuild })
            )
        }
    }

    /** Today's send log, by kind, the customers' names once each (at most 12, then "+N"). */
    private fun sentToday(c: AnswerEnv, parties: List<PartyWithBalance>): AnswerCard {
        val now = c.now()
        val dayStart = DayMath.startOfDay(now)
        val today = HudhudSendLog.onDay(c.sentMarks(dayStart), dayStart, now + 1)
        val names = parties.associate { it.id to it.name }
        fun lineOf(kind: SentKind, words: String): String? {
            val who = today.filter { it.kind == kind }.map { it.partyId }.distinct().map { names[it]?.takeIf { n -> n.isNotBlank() } ?: "?" }
            if (who.isEmpty()) return null
            val shown = who.take(12).joinToString(", ") { Format.isolate(it) } + if (who.size > 12) " +" + (who.size - 12) else ""
            return c.getString(words, shown)
        }
        val lines = listOfNotNull(
            lineOf(SentKind.REMINDER, W.hudhud_sent_reminders),
            lineOf(SentKind.PDF, W.hudhud_sent_pdfs),
            lineOf(SentKind.STATEMENT, W.hudhud_sent_statements)
        ).ifEmpty { listOf(c.getString(W.hudhud_sent_none)) }
        return AnswerCard(Mood.CALM, lines = lines, open = ScreenId.FOLLOW_UP)
    }

    private fun said(c: AnswerEnv, words: String, open: ScreenId?) =
        AnswerCard(Mood.CALM, lines = listOf(c.getString(words)), open = open)

    /**
     * An account asked to be deleted (7 Dec 2026, BC-805; D53, D54): Hudhud deletes nothing. The one man named is the card's head and
     * his account opens on a tap; two of one name are both rows, none chosen for him. The line says where the app's own delete is
     * and that a deleted account waits in the Recycle Bin — to whoever may delete (EDIT_BOOK, the Khata list's Delete gate); a cashier
     * is told only the owner or a manager can, a helper's read-only phone that it changes nothing (8 Dec 2026, BC-821).
     */
    fun remove(c: AnswerEnv, ids: List<Long>, parties: List<PartyWithBalance>): AnswerCard {
        val found = ids.mapNotNull { id -> parties.firstOrNull { it.id == id } }
        // Who may delete is the Khata list's own gate (EDIT_BOOK, BC-821): the how-to only to the owner or a manager; a cashier is told
        // who may, and a helper's read-only copy that it changes nothing.
        val line = c.getString(when {
            c.viewer() -> W.viewer_refused
            AnswerGate.editBook() -> W.hudhud_remove_party
            else -> W.hudhud_remove_party_limited
        })
        val one = found.singleOrNull()
        if (one != null) return AnswerCard(Mood.CALM, label = one.name, lines = listOf(line), openParty = one.id)
        return AnswerCard(Mood.CALM, lines = listOf(line), rows = found.map { Row(it.id, it.name, "", null) },
            open = ScreenId.KHATA, choice = found.size > 1)
    }

    /**
     * The owner's notebook searched (7 Dec 2026, BC-807, D75): the notes holding any word asked ([HudhudNotebookSearch]), newest
     * first, each line whole as he saved it; with no word, every note. Owner only, as the Notebook screen (SETTINGS): a cashier or a
     * manager is told it is the owner's. At a counter the notes are written, never said (D8). A man named also gets a row that asks
     * his own private note. Read only: nothing is saved here, and a note is never obeyed as a command (D76).
     */
    fun notebook(c: AnswerEnv, ask: Hudhud.Ask.Notebook, parties: List<PartyWithBalance>): AnswerCard {
        val label = c.getString(W.hudhud_t_notebook)
        if (!AnswerGate.settings()) return ownerExact(c, label)
        // A helper's read-only copy (nobody signed in, so SETTINGS reads true there) is never told the owner's notes (BC-813).
        if (c.viewer()) return ownerExact(c, label)
        val men = ask.ids.mapNotNull { id -> parties.firstOrNull { it.id == id } }
            .map { p -> Row(p.id, p.name, "", c.getString(W.party_note_label), ask = Hudhud.Ask.Person(listOf(p.id), Hudhud.Facet.NOTE)) }
        if (!c.keepsNotebook) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_notebook_none_here)), rows = men)
        }
        val all = c.notebook()
        if (all.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_notebook_empty)), rows = men)
        val hits = HudhudNotebookSearch.find(all, ask.words)
        if (hits.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label, rows = men,
                lines = listOf(c.getString(W.hudhud_notebook_no_match, Format.isolate(ask.words.joinToString(" ")))))
        }
        val shown = hits.take(HudhudNotebookSearch.SHOWN)
        val lines = shown.map { Format.isolate(it.text) } +
            (if (hits.size > shown.size) listOf(c.getString(W.hudhud_notebook_more, hits.size - shown.size)) else emptyList())
        return AnswerCard(Mood.CALM, label = label, figure = n(hits.size), lines = lines, rows = men, quiet = AnswerGate.atCounter())
    }

    /** [plain] when the owner gave no name to be called by, else [named] with that name ([AnswerBook]'s addressed rule). */
    private fun saidTo(c: AnswerEnv, plain: String, named: String): AnswerCard {
        val me = c.callMe()
        val line = if (me == null) c.getString(plain) else c.getString(named, Format.isolate(me))
        return AnswerCard(Mood.CALM, lines = listOf(line))
    }

    /**
     * Today's date in the calendar everyone uses, the Islamic date worked out by the Umm al-Qura calendar (said to be
     * worked out: by the moon it may be a day off), the Persian date where the shop keeps that calendar, and the time.
     */
    fun clock(c: AnswerEnv): AnswerCard {
        val t = c.now()
        val date = DateWords.format("EEEE, d MMMM yyyy", t)
        val key = monthKey(c)
        val (hy, hm, hd) = ShopCalendar.ymd(ShopCalendar.Kind.HIJRI, t)
        val hijri = "$hd ${ShopCalendar.monthNames(ShopCalendar.Kind.HIJRI, key).getOrElse(hm - 1) { "" }} $hy"
        val time = DateWords.format("h:mm a", t)
        val jalali = if (c.profile.calendar() == ShopCalendar.Kind.JALALI) {
            val (jy, jm, jd) = ShopCalendar.ymd(ShopCalendar.Kind.JALALI, t)
            "$jd ${ShopCalendar.monthNames(ShopCalendar.Kind.JALALI, key, c.profile.country()).getOrElse(jm - 1) { "" }} $jy"
        } else null
        return AnswerCard(Mood.CALM, label = c.getString(W.range_today), figure = date,
            lines = listOfNotNull(
                line(c, W.hudhud_l_islamic, hijri), jalali, line(c, W.hudhud_l_time, time),
                c.getString(W.hudhud_hijri_note)
            ),
            spoken = { w ->
                val l = w.locale
                val hm2 = ShopCalendar.monthNames(ShopCalendar.Kind.HIJRI, monthKey(w)).getOrElse(hm - 1) { "" }
                w.getString(W.range_today) + ": " + DateWords.format("EEEE, d MMMM yyyy", t, l) + ". " +
                    w.getString(W.hudhud_l_islamic) + ": " + "$hd $hm2 $hy"
            })
    }

    private fun monthKey(c: AnswerEnv): String {
        val l = c.locale
        return when {
            l.language == "ur" && l.script.equals("Latn", ignoreCase = true) -> "en"
            l.language == "in" -> "id"
            else -> l.language
        }
    }

    // ------------------------------------------------------------------------------------------------ counts

    /**
     * How many of something: the people and goods the book holds now; what was made over a span of days (today's
     * when none was said, with the whole book's count beside it); the app's own counts, with the day they began.
     */
    suspend fun count(c: AnswerEnv, dao: KhataDao, thing: Hudhud.Thing, window: VoiceQuestion.Window?, parties: List<PartyWithBalance>): AnswerCard {
        val (from, to) = spanOf(c, window)
        val w = window ?: VoiceQuestion.Window.TODAY
        return when (thing) {
            Hudhud.Thing.CUSTOMERS -> {
                // Customers only, the recycle bin not counted (D61); how many owe, are settled or paid ahead is a shop figure
                // behind REPORTS (D46: a cashier is told only the asked customer's balance).
                val all = parties.filter { it.isCustomer }
                val k = HudhudRanks.customerCounts(all.map { it.balance })
                counted(c, W.hudhud_t_customers, null, all.size,
                    if (!reports()) emptyList()
                    else listOf(line(c.getString(W.hudhud_side_get), n(k.toGet)), line(c, W.settled, n(k.zero)), line(c, W.hudhud_tally_ahead, n(k.ahead))),
                    ScreenId.KHATA)
            }
            Hudhud.Thing.SUPPLIERS -> {
                val all = parties.filter { !it.isCustomer }
                val owed = all.count { Money.isNegative(it.balance) }
                counted(c, W.hudhud_t_suppliers, null, all.size, if (!reports()) emptyList() else listOf(line(c.getString(W.hudhud_side_give), n(owed))), ScreenId.KHATA)
            }
            Hudhud.Thing.PRODUCTS -> {
                // Not caught (stage 7, F2): no low-stock line must never mean "nothing is low" for "the read failed".
                val v = Valuation.compute(dao)
                // In stock first, the catalogue beside (D61: "180 cheezein stock mein hain, kul 240 darj, 60 khatam"); a shelf the
                // book cannot state (two units it cannot convert) is said apart, never counted as in stock or as out.
                val listed = dao.productsOnce().map { it.id }.toSet()
                val k = HudhudRanks.stockCounts(listed, v.rows.map { HudhudRanks.Shelf(it.productId, it.onHand) })
                counted(c, W.hudhud_tally_in_stock, null, k.inStock,
                    listOfNotNull(line(c, W.hudhud_tally_listed, n(k.listed)), line(c, W.hudhud_tally_out, n(k.out)),
                        k.unknown.takeIf { it > 0 }?.let { line(c, W.hudhud_tally_unknown, n(it)) },
                        v.low.size.takeIf { it > 0 }?.let { line(c, W.hudhud_t_low, n(it)) }),
                    ScreenId.PRODUCTS)
            }
            // Staff is the owner's screen (STAFF): who works here is his to know, not a cashier's or a manager's, nor a helper's (nobody
            // is signed in on his read-only phone, so STAFF reads true there).
            Hudhud.Thing.STAFF -> if (!staff() || c.viewer()) ownerExact(c, c.getString(W.hudhud_t_staff))
            else counted(c, W.hudhud_t_staff, null, dao.staffCardsOnce().count { it.isActive }, emptyList(), ScreenId.STAFF)
            Hudhud.Thing.ENTRIES -> {
                val shown = dao.entryCountBetween(from, to)
                val total = if (window == null) dao.entryCountBetween(0L, Long.MAX_VALUE) else null
                // The newest of them as rows, each who, which way and how much (the day book's own entries); the
                // amounts only for those who may see figures, as the other counts.
                val money = reports()
                val rows = if (shown == 0) emptyList() else dao.dayBookEntries(from, to).sortedByDescending { it.timestamp }.take(TOP).map { e ->
                    Row(0, e.partyName, if (money) AnswerBook.money(e.amount) else "",
                        c.getString(if (e.isGiven) W.i_gave else W.i_got) dot whenOf(c, e.timestamp),
                        open = ScreenId.KHATA)
                }
                counted(c, W.hudhud_l_entries, w, shown, listOfNotNull(total?.let { line(c, W.range_all, n(it)) }), ScreenId.KHATA, rows)
            }
            Hudhud.Thing.INVOICES -> {
                // Invoices made: a cancelled invoice is in no count and no total (BC-1311, 15 Dec 2026, batch F2), and each total is the paper's
                // (InvoiceMath, BC-1310); the book's 'all N' (observeDocCount) leaves the cancelled out by the same rule.
                // This month's invoices are the month so far (MonthWindow, D15-19, BC-1302), as the computer's Documents page reads them.
                val (mFrom, mTo) = if (window == null) from to to else MonthWindow.done(window, c.now())
                val made = dao.observeInvoicesFrom(mFrom).first().filter { it.invoiceDate < mTo && it.isInvoiceMade() }
                    .sortedByDescending { it.invoiceDate }
                val total = if (window == null) dao.observeDocCount(DocKind.INVOICE).first() else null
                val money = reports()
                val sum = if (money && made.isNotEmpty()) line(c, W.hudhud_l_total, AnswerBook.money(InvoiceSummary.moneyOf(made))) else null
                val rows = made.take(TOP).map { i ->
                    Row(0, i.customerName, if (money) AnswerBook.money(i.grandTotal) else "", i.invoiceNumber dot dayOf(c, i.invoiceDate),
                        open = ScreenId.INVOICES)
                }
                counted(c, W.invoices, w, made.size, listOfNotNull(sum, total?.let { line(c, W.range_all, n(it)) }), ScreenId.INVOICES, rows)
            }
            Hudhud.Thing.BILLS -> {
                // Bills by their own date, as the Bills page lists them: who sent them, what they came to, the first items.
                val bills = dao.observeBills().first()
                val came = bills.filter { it.billDate >= from && it.billDate < to }.sortedByDescending { it.billDate }
                val money = reports()
                val sum = if (money && came.isNotEmpty()) line(c, W.hudhud_l_total, AnswerBook.money(came.sumOf { it.totalAmount })) else null
                val rows = came.take(TOP).map { b ->
                    val items = dao.billItems(b.id).filter { !it.isDeleted }
                    val what = items.take(2).joinToString(", ") { it.productName } + if (items.size > 2) "\u2026" else ""
                    Row(b.partyId, b.partyName, if (money) AnswerBook.money(b.totalAmount) else "",
                        listOf(dayOf(c, b.billDate), what).filter { it.isNotBlank() }.dotted())
                }
                counted(c, W.supplier_bills, w, came.size,
                    listOfNotNull(sum, if (window == null) line(c, W.range_all, n(bills.size)) else null), ScreenId.BILLS, rows)
            }
            Hudhud.Thing.TICKETS -> {
                val sales = dao.countedSalesBetween(from, to).filter { it.status == "done" }
                val money = reports()
                val sum = if (money && sales.isNotEmpty()) line(c, W.hudhud_l_total, AnswerBook.money(sales.sumOf { it.grandTotal })) else null
                val rows = sales.take(TOP).map { t ->
                    Row(0, t.customerName?.takeIf { it.isNotBlank() } ?: c.getString(W.hudhud_walk_in),
                        if (money) AnswerBook.money(t.grandTotal) else "", t.saleNumber dot whenOf(c, t.timestamp),
                        open = ScreenId.COUNTER_SALE)
                }
                counted(c, W.hudhud_t_tickets, w, sales.size, listOfNotNull(sum), ScreenId.COUNTER_SALE, rows)
            }
            Hudhud.Thing.CALCULATIONS, Hudhud.Thing.APP_OPENS -> {
                val what = thing
                val shown = c.usageCount(what, from, to)
                val since = c.usageSince()
                val title = if (thing == Hudhud.Thing.CALCULATIONS) W.hudhud_t_calculations else W.hudhud_t_app_opens
                // Asked with no day: today's, and every one since this phone began counting.
                val all = if (window == null) c.usageCount(what, 0L, Long.MAX_VALUE) else null
                counted(c, title, w, shown,
                    listOfNotNull(
                        all?.let { line(c, W.hudhud_l_since_counting, n(it)) },
                        since?.let { c.getString(W.hudhud_counted_since, Format.dateOnly(it)) }
                    ),
                    if (thing == Hudhud.Thing.CALCULATIONS) ScreenId.CALCULATOR else null)
            }
        }
    }

    /** A count with its heading; none said plainly ("None in this time"), not as a bare nought. */
    private fun counted(
        c: AnswerEnv, title: String, window: VoiceQuestion.Window?, count: Int, lines: List<String>, open: ScreenId?, rows: List<Row> = emptyList()
    ): AnswerCard = countedAs(c, heading(c, title, window), window, count, lines, open, rows)

    /**
     * [counted] with its heading already said in words: a heading made of a figure ("owe more than Rs 10,000", BC-727) is text, not a
     * string key, so it must never go through [heading]'s key lookup.
     */
    private fun countedAs(
        c: AnswerEnv, label: String, window: VoiceQuestion.Window?, count: Int, lines: List<String>, open: ScreenId?, rows: List<Row> = emptyList()
    ): AnswerCard {
        if (count == 0) {
            val none = c.getString(if (window != null) W.hudhud_count_none else W.hudhud_none_yet)
            return AnswerCard(Mood.CALM, label = label, lines = listOf(none) + lines, open = open)
        }
        return AnswerCard(Mood.CALM, label = label, figure = n(count), lines = lines, rows = rows, open = open)
    }

    // ------------------------------------------------------------------------------------------------ round 4: rankings and counts

    /**
     * The days a ranking reads (4 Dec 2026, D51/D55): the span said, else this season — Rabi 1 Oct-31 Mar, Kharif 1 Apr-30 Sep, from
     * its first day to today ([HudhudRanks.season]) — with the line that names its dates, so no ranking is read without its days.
     */
    private fun rankDays(c: AnswerEnv, window: VoiceQuestion.Window?): Pair<Pair<Long, Long>, String> {
        if (window != null) {
            val (from, to) = MonthWindow.done(window, c.now())
            val last = minOf(to, c.now()) - 1
            // The whole book has no first day of its own: the card said "1 Jan 1970" (R8b-22).
            if (window == VoiceQuestion.Window.ALL_TIME) return (from to to) to c.getString(AnswerBook.windowWord(window))
            return (from to to) to (c.getString(AnswerBook.windowWord(window)) + ": " +
                Format.isolate(Format.dateOnly(from)) + " – " + Format.isolate(Format.dateOnly(maxOf(from, last))))
        }
        val s = HudhudRanks.season(c.now())
        val words = c.getString(if (s.rabi) W.hudhud_rank_rabi else W.hudhud_rank_kharif,
            Format.isolate(Format.dateOnly(s.from)), Format.isolate(Format.dateOnly(minOf(s.to - 1, c.now()))))
        return (s.from to s.to) to words
    }

    /** A party's lines as [HudhudRanks] reads them. */
    private fun movesOf(points: List<LedgerPoint>): List<HudhudRanks.Move> = points.map {
        HudhudRanks.Move(it.id, it.partyId, it.timestamp, it.amount, it.isGiven, it.pairedEntryId, it.isOpening)
    }

    /** Each customer's credits paid back (days each took), as the Payment Radar reads his lines ([PaymentRadar.book]). */
    private fun repaidOf(points: List<LedgerPoint>): Map<Long, List<Int>> =
        points.groupBy { it.partyId }.mapValues { (_, rows) -> PaymentRadar.book(rows).repaidDays }

    /** "4.5 days on average", then "6 paid back", or null when he has too few credits paid back to say. */
    private fun paceLine(c: AnswerEnv, repaid: List<Int>?): String? {
        val p = HudhudRanks.quickest(mapOf(0L to repaid.orEmpty())).firstOrNull() ?: return null
        return c.getString(W.hudhud_rank_quick_row, HudhudRanks.days(p.avgDays), p.counted)
    }

    /** Every product a figure is of, by name (R8b-17): two Ureas' bags together were headed "Urea Engro". */
    private fun namesOf(products: List<Product>): String =
        products.take(TOP).joinToString(", ") { Format.isolate(it.name) } + (if (products.size > TOP) " +" + n(products.size - TOP) else "")

    /**
     * Who ranks first among the customers (4 Dec 2026, the owner's D57 and D59, Owner Set cards 33 and 35; [VoiceQuestion.rankOf]).
     * Shop figures behind REPORTS (D46: a cashier sees only the asked customer's balance). The top [HudhudRanks.TOP], each with his
     * figures, and the days named. Reads only.
     */
    suspend fun rank(
        c: AnswerEnv, dao: KhataDao, q: VoiceQuestion.Rank, goods: List<Long>, parties: List<PartyWithBalance>
    ): AnswerCard {
        val products = if (q.by == VoiceQuestion.RankBy.ONE_ITEM) dao.productsOnce().filter { it.id in goods } else emptyList()
        val label = when (q.by) {
            VoiceQuestion.RankBy.QUICKEST_PAYER -> c.getString(W.hudhud_rank_quick)
            VoiceQuestion.RankBy.BEST -> c.getString(W.hudhud_rank_best)
            VoiceQuestion.RankBy.BIGGEST_BUYER, VoiceQuestion.RankBy.MOST_ITEMS -> c.getString(W.hudhud_rank_biggest)
            VoiceQuestion.RankBy.MOST_ACTIVE -> c.getString(W.hudhud_rank_active)
            VoiceQuestion.RankBy.MOST_CREDIT -> c.getString(W.hudhud_rank_credit)
            VoiceQuestion.RankBy.ONE_ITEM -> c.getString(W.hudhud_rank_item, namesOf(products))
            VoiceQuestion.RankBy.TOP_SUPPLIER -> c.getString(W.hudhud_rank_supplier)
        }
        if (!reports()) return ownerOnly(c, label)
        if (q.by == VoiceQuestion.RankBy.TOP_SUPPLIER) return topSuppliers(c, dao, q, label)
        val names = parties.filter { it.isCustomer }.associateBy { it.id }
        // Who bought is told by the sale: a customer made a supplier since keeps his place, as on Insights (BC-2624).
        val bought = parties.associateBy { it.id }
        fun nameOf(id: Long) = bought[id]?.name
        val now = c.now()
        if (q.by == VoiceQuestion.RankBy.QUICKEST_PAYER) {
            // His habit over his whole book: no span is read (the newest credits paid back are his pace now).
            val points = LedgerLines.of(dao, names.keys.toList())
            val paces = HudhudRanks.quickest(repaidOf(points)).filter { names.containsKey(it.id) }.take(HudhudRanks.TOP)
            val note = c.getString(W.hudhud_rank_quick_note, HudhudRanks.RECENT)
            if (paces.isEmpty()) {
                return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_rank_quick_few, HudhudRanks.MIN_PAID_BACK), note),
                    open = ScreenId.FOLLOW_UP)
            }
            return AnswerCard(Mood.GOOD, label = label, figure = nameOf(paces.first().id),
                rows = paces.map { p -> Row(p.id, nameOf(p.id) ?: "", c.getString(W.hudhud_rank_quick_row, HudhudRanks.days(p.avgDays), p.counted), null) },
                lines = listOf(note), open = ScreenId.FOLLOW_UP)
        }
        val (span, daysLine) = rankDays(c, q.window)
        val (from, to) = span
        if (q.by == VoiceQuestion.RankBy.MOST_ACTIVE) {
            val points = LedgerLines.of(dao, names.keys.toList())
            val top = HudhudRanks.active(movesOf(points), from, minOf(to, now + 1)).filter { names.containsKey(it.first) }.take(HudhudRanks.TOP)
            if (top.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = listOf(daysLine, c.getString(W.hudhud_rank_none)), open = ScreenId.KHATA)
            return AnswerCard(Mood.GOOD, label = label, figure = nameOf(top.first().first),
                rows = top.map { (id, n) -> Row(id, nameOf(id) ?: "", c.getString(W.hudhud_rank_dealings_row, n), null) },
                lines = listOf(daysLine), open = ScreenId.KHATA)
        }
        val lines = dao.customerSaleLinesBetween(from, to).filter { bought.containsKey(it.partyId) }
        val creditOnly = q.credit || q.by == VoiceQuestion.RankBy.MOST_CREDIT
        val notes = listOfNotNull(daysLine, if (creditOnly) c.getString(W.hudhud_rank_credit_only) else null)
        if (q.by == VoiceQuestion.RankBy.ONE_ITEM) {
            val r = HudhudRanks.byItem(lines, goods.toSet(), products.firstOrNull()?.defaultUnit, creditOnly)
            if (r.rows.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = notes + c.getString(W.hudhud_rank_none), open = ScreenId.PRODUCTS)
            val other = if (r.otherUnits.isEmpty()) null
                else c.getString(W.hudhud_rank_other_units, r.otherUnits.joinToString(", ") { UnitWords.label(it) })
            val top = r.rows.take(HudhudRanks.TOP)
            return AnswerCard(Mood.GOOD, label = label, figure = nameOf(top.first().id),
                rows = top.map { b -> Row(b.id, nameOf(b.id) ?: "", Format.qty(b.qty, r.unit), b.value?.let { AnswerBook.money(it) }) },
                lines = notes + listOfNotNull(other), open = ScreenId.PRODUCTS, money = true)
        }
        val buyers = HudhudRanks.buyers(lines, creditOnly)
        if (q.by == VoiceQuestion.RankBy.BEST) {
            // Buying AND paying on time (D57): anyone owing over 30 days with no payment in 30 (D49) is left out of the top; each one's
            // pace is said beside his goods.
            val points = LedgerLines.of(dao, buyers.map { it.id })
            val repaid = repaidOf(points)
            // D65: also anyone paying slower than twice the shop's pace (D65; the Radar's own red is two and a half times); with the Radar off no pace is known.
            val slow = if (c.radarOn()) HudhudRanks.slow(repaid, c.radarShopDays(dao)) else emptySet()
            val best = HudhudRanks.best(buyers, HudhudRanks.unpaidLong(movesOf(points), now), slow)
            val top = best.rows.take(HudhudRanks.TOP)
            val left = c.getString(W.hudhud_rank_best_note, best.leftOut) +
                (if (best.leftSlow > 0) " " + c.getString(W.hudhud_rank_best_slow, best.leftSlow) else "")
            if (top.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = notes + c.getString(W.hudhud_rank_none) + left, open = ScreenId.KHATA)
            return AnswerCard(Mood.GOOD, label = label, figure = nameOf(top.first().id),
                rows = top.map { b -> Row(b.id, nameOf(b.id) ?: "", AnswerBook.money(b.value),
                    listOfNotNull(c.getString(W.hudhud_rank_items_row, b.items), paceLine(c, repaid[b.id])).dotted()) },
                lines = notes + left, open = ScreenId.KHATA, money = true)
        }
        val top = buyers.take(HudhudRanks.TOP)
        if (top.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = notes + c.getString(W.hudhud_rank_none), open = ScreenId.INSIGHTS)
        return AnswerCard(Mood.GOOD, label = label, figure = nameOf(top.first().id),
            rows = top.map { b -> Row(b.id, nameOf(b.id) ?: "", AnswerBook.money(b.value), c.getString(W.hudhud_rank_items_row, b.items)) },
            lines = notes, open = ScreenId.INSIGHTS, money = true)
    }

    /**
     * Whom the shop bought the most from (7 Dec 2026, BC-806): the suppliers' bills over the days (this season when none is said, D51),
     * summed per supplier ([HudhudRanks.suppliers]), the top [HudhudRanks.TOP] with each one's bills; "udhaar" counts only the bills not
     * paid in full. Reads only; REPORTS like every ranking (the caller's gate).
     */
    private suspend fun topSuppliers(c: AnswerEnv, dao: KhataDao, q: VoiceQuestion.Rank, label: String): AnswerCard {
        val (span, daysLine) = rankDays(c, q.window)
        val (from, to) = span
        val bills = dao.observeBills().first()
        val names = bills.associate { it.partyId to it.partyName }
        val top = HudhudRanks.suppliers(bills.map { HudhudRanks.Bought(it.partyId, it.totalAmount, it.billDate, it.isPaidInFull) },
            from, minOf(to, c.now() + 1), q.credit).take(HudhudRanks.TOP)
        val notes = listOfNotNull(daysLine, if (q.credit) c.getString(W.hudhud_rank_supplier_credit) else null)
        if (top.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = notes + c.getString(W.hudhud_rank_supplier_none), open = ScreenId.BILLS)
        return AnswerCard(Mood.GOOD, label = label, figure = names[top.first().id],
            rows = top.map { s -> Row(s.id, names[s.id] ?: "", AnswerBook.money(s.value), c.getString(W.hudhud_rank_bills_row, s.bills)) },
            lines = notes, open = ScreenId.BILLS, money = true)
    }

    /**
     * A count of people or products (4 Dec 2026, the owner's D61; [VoiceQuestion.tallyOf]) — never rupees. Customers only (suppliers
     * apart, the recycle bin not counted: [parties] are the live ones); the balance counts behind REPORTS (D46), the goods' counts
     * open as the Products page is. Reads only.
     */
    suspend fun tally(c: AnswerEnv, dao: KhataDao, q: VoiceQuestion.Tally, goods: List<Long>, parties: List<PartyWithBalance>): AnswerCard =
        when (q.of) {
            VoiceQuestion.TallyOf.CUSTOMERS_TO_GET, VoiceQuestion.TallyOf.CUSTOMERS_ZERO -> {
                val toGet = q.of == VoiceQuestion.TallyOf.CUSTOMERS_TO_GET
                val label = c.getString(if (toGet) W.hudhud_tally_to_get else W.hudhud_tally_zero)
                val over = q.amount
                if (!reports()) ownerOnly(c, if (toGet && over != null) thresholdLabel(c, over, q.above, q.inclusive) else label)
                else if (toGet && over != null) {
                    // A threshold (wave 2, D61, BC-696): how many owe over (or under) the figure — a count of people, never rupees.
                    val balances = parties.filter { it.isCustomer }.map { it.balance }
                    val k = HudhudRanks.customerCounts(balances)
                    countedAs(c, thresholdLabel(c, over, q.above, q.inclusive), null, HudhudRanks.overThreshold(balances, over, q.above, q.inclusive),
                        listOf(line(c, W.hudhud_tally_to_get, n(k.toGet)), c.getString(W.hudhud_tally_of_all, k.all)), ScreenId.KHATA)
                }
                else {
                    val k = HudhudRanks.customerCounts(parties.filter { it.isCustomer }.map { it.balance })
                    val count = if (toGet) k.toGet else k.zero
                    counted(c, if (toGet) W.hudhud_tally_to_get else W.hudhud_tally_zero, null, count,
                        listOf(c.getString(W.hudhud_tally_of_all, k.all),
                            if (toGet) line(c, W.hudhud_tally_zero, n(k.zero)) else line(c, W.hudhud_tally_to_get, n(k.toGet)),
                            line(c, W.hudhud_tally_ahead, n(k.ahead))), ScreenId.KHATA)
                }
            }
            VoiceQuestion.TallyOf.COMPANIES -> {
                val all = dao.productsOnce()
                val asked = if (goods.isEmpty()) all else all.filter { it.id in goods }
                val shelves = Stock.of(dao).map { HudhudRanks.Shelf(it.productId, it.onHand) }
                val held = HudhudRanks.heldIds(shelves)
                val inStock = asked.filter { it.id in held }
                val k = HudhudRanks.companies(inStock.map { it.id to it.company })
                val title = if (goods.isEmpty()) c.getString(W.hudhud_tally_companies)
                    else c.getString(W.hudhud_tally_companies) dot namesOf(asked)
                AnswerCard(Mood.CALM, label = title, figure = n(k.names.size),
                    lines = listOfNotNull(k.names.takeIf { it.isNotEmpty() }?.joinToString(", ") { Format.isolate(it) },
                        k.noCompany.takeIf { it > 0 }?.let { line(c, W.hudhud_tally_no_company, n(it)) },
                        line(c, W.hudhud_tally_in_stock, n(inStock.size))),
                    open = ScreenId.PRODUCTS)
            }
            VoiceQuestion.TallyOf.PESTICIDES -> {
                val all = dao.productsOnce()
                val k = HudhudRanks.pesticides(all.map { it.category to it.productType })
                val ids = all.filter { HudhudRanks.isPesticide(it.category) || HudhudRanks.isPesticide(it.productType) }.map { it.id }.toSet()
                val s = HudhudRanks.stockCounts(ids, Stock.of(dao).map { HudhudRanks.Shelf(it.productId, it.onHand) })
                counted(c, W.hudhud_tally_pesticides, null, k.count,
                    listOfNotNull(line(c, W.hudhud_tally_in_stock, n(s.inStock)), line(c, W.hudhud_tally_out, n(s.out)),
                        k.uncategorised.takeIf { it > 0 }?.let { line(c, W.hudhud_tally_no_category, n(it)) }), ScreenId.PRODUCTS)
            }
        }

    /** "Customers who owe more than Rs 10,000" — the figure said in the heading, so the count is never read as rupees. */
    private fun thresholdLabel(c: AnswerEnv, amount: Double, above: Boolean, inclusive: Boolean = false): String =
        c.getString(when {
            above && inclusive -> W.hudhud_tally_at_least
            above -> W.hudhud_tally_over
            inclusive -> W.hudhud_tally_up_to
            else -> W.hudhud_tally_under
        }, AnswerBook.money(amount))

    // ------------------------------------------------------------------------------------------------ wave 2 (4 Dec 2026)

    /**
     * D62 "kitni chhuttiyan ki" (BC-698): each person's days away over a span (this month when none was said), as Staff marks them —
     * absent (pay cut), paid leave (pay kept), half day — apart, with the total. The owner's alone (Staff is the owner's screen, D46:
     * a manager and a cashier are told so). Reads only.
     */
    suspend fun leaves(c: AnswerEnv, dao: KhataDao, ids: List<Long>, window: VoiceQuestion.Window): AnswerCard {
        val title = heading(c, W.staff_attendance, window)
        if (!staff() || c.viewer()) return ownerExact(c, title)
        val (from, to) = Hudhud.span(window, c.now())
        // D74 (L6): a person he NAMES is read even when removed from the list — his marks are facts (his name stays on old payments) and
        // the card says he was removed; with nobody named, only the people on the list.
        val people = dao.staffCardsOnce().filter { if (ids.isEmpty()) it.isActive else it.id in ids }.sortedBy { it.name }
        if (people.isEmpty()) return AnswerCard(Mood.CALM, label = title, lines = listOf(c.getString(W.staff_none)), open = ScreenId.STAFF)
        val removed = people.any { !it.isActive }
        val removedLine = if (removed) listOf(c.getString(W.hudhud_staff_removed)) else emptyList()
        val marks = dao.observeAttendanceBetween(from, to).first()
        fun split(id: Long) = HudhudRanks.leaves(marks.filter { it.staffId == id }.map { it.status }, Payroll.ABSENT, Payroll.LEAVE, Payroll.HALF)
        fun parts(k: HudhudRanks.Leaves) = listOf(line(c, W.hudhud_leave_absent, n(k.absent)), line(c, W.hudhud_leave_paid, n(k.leave)),
            line(c, W.staff_half, n(k.half)))
        if (people.size == 1) {
            val p = people.first()
            val k = split(p.id)
            if (k.total == 0) return AnswerCard(Mood.GOOD, label = p.name dot title, lines = listOf(c.getString(W.hudhud_attendance_none)) + removedLine, open = ScreenId.STAFF)
            val days = marks.filter { it.staffId == p.id && it.status != Payroll.PRESENT }.sortedByDescending { it.day }
            return AnswerCard(Mood.CALM, label = p.name dot title, figure = n(k.total), lines = parts(k) + removedLine,
                rows = days.take(TOP * 2).map { Row(0, dayOf(c, it.day), "", leaveWord(c, it.status), open = ScreenId.STAFF) },
                open = ScreenId.STAFF)
        }
        // Nobody named (wave 3, C4, BC-712): the figure is the DAYS of all, each person's split a row, and the people past the card
        // said in a line — never the count of people as the figure, never someone dropped in silence.
        val card = HudhudRanks.leaveCard(people.map { it to split(it.id) }, TOP + 1)
        if (card.shown.isEmpty()) return AnswerCard(Mood.GOOD, label = title, lines = listOf(c.getString(W.hudhud_attendance_none)), open = ScreenId.STAFF)
        return AnswerCard(Mood.CALM, label = title, figure = n(card.days),
            lines = parts(card.sum) + listOfNotNull(card.more.takeIf { it > 0 }?.let { c.getString(W.pdf_insp_and_more, it) }) + removedLine,
            rows = card.shown.map { (p, k) -> Row(0, p.name, n(k.total), parts(k).dotted(), open = ScreenId.STAFF) },
            open = ScreenId.STAFF)
    }

    private fun leaveWord(c: AnswerEnv, status: Int): String = c.getString(when (status) {
        Payroll.ABSENT -> W.hudhud_leave_absent
        Payroll.LEAVE -> W.hudhud_leave_paid
        else -> W.staff_half
    })

    /**
     * D62 "pichle mahine ki tankhwah" with nobody named (BC-700): every person on the staff list with that month's pay still due
     * (Staff's own month rule, [Payroll.month]) and his monthly salary beside it — never only those still owed. The owner's alone.
     */
    suspend fun staffMonth(c: AnswerEnv, dao: KhataDao, window: VoiceQuestion.Window?): AnswerCard {
        // A salary is told by the month: any other span is headed with the month that is told (R8c-12).
        val title = heading(c, W.hudhud_t_salary, if (window == VoiceQuestion.Window.LAST_MONTH) window else VoiceQuestion.Window.THIS_MONTH)
        if (!staff() || c.viewer()) return ownerExact(c, title)
        val thisMonth = Payroll.monthRange(c.now())
        val (from, to, days) = if (window == VoiceQuestion.Window.LAST_MONTH) Payroll.monthRange(thisMonth.first - 1) else thisMonth
        val everyone = dao.staffCardsOnce()
        val people = everyone.filter { it.isActive }.sortedBy { it.name }
        if (people.isEmpty()) return AnswerCard(Mood.CALM, label = title, lines = listOf(c.getString(W.staff_none)), open = ScreenId.STAFF)
        val marks = dao.observeAttendanceBetween(from, to).first()
        val pays = dao.observeStaffPaymentsBetween(from, to).first()
        // D74 (L6): the app keeps no leaving date, so a removed person's month cannot be priced; those with marks or payments in the
        // month are counted in one line, never dropped in silence and never given a guessed figure.
        val goneIds = everyone.filter { !it.isActive }.map { it.id }.toSet()
        val gone = (marks.filter { it.staffId in goneIds }.map { it.staffId } + pays.filter { it.staffId in goneIds }.map { it.staffId }).toSet().size
        val goneLine = if (gone > 0) listOf(c.getString(W.hudhud_staff_removed_month, gone)) else emptyList()
        val sold = Commission.between(dao, from, to)
        val due = people.map { p ->
            p to Payroll.month(p.monthlySalary, days, marks.filter { it.staffId == p.id }.map { it.status }, pays.filter { it.staffId == p.id }, sold[p.id] ?: 0.0).due
        }
        return AnswerCard(Mood.CALM, label = title, figure = AnswerBook.money(due.sumOf { maxOf(it.second, 0.0) }), lines = goneLine,
            rows = due.take(TOP * 2).map { (p, d) ->
                Row(0, p.name, AnswerBook.money(d), c.getString(W.staff_salary_line, AnswerBook.money(p.monthlySalary)), open = ScreenId.STAFF)
            }, open = ScreenId.STAFF, money = true)
    }

    /**
     * D63 (BC-701): a cheque asked about, never marked. [Hudhud.ChequeAsk.VALID]: each pending cheque's date and whether it is still
     * good — the date plus six calendar months ([HudhudRanks.validity]) — or, post-dated, the days until it can be deposited.
     * [Hudhud.ChequeAsk.KIND]: only what the Cheques page recorded (received or given, number, bank, date, status). REPORTS like the
     * Cheques page's amounts. Reads only.
     */
    suspend fun cheque(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Cheque, parties: List<PartyWithBalance>): AnswerCard {
        val valid = ask.of == Hudhud.ChequeAsk.VALID
        val title = c.getString(if (valid) W.hudhud_t_cheque_valid else W.hudhud_t_cheque_kind)
        if (!reports()) return ownerOnly(c, title)
        // Two of the book could be meant ("Ahmad" and "Ahmad Ali"): both men's cheques are listed, each row with its name, and the
        // heading names nobody (never the first one taken as him).
        val name = if (ask.ids.size == 1) parties.firstOrNull { it.id == ask.ids.first() }?.name else null
        val all = dao.observeCheques().first().filter { ask.ids.isEmpty() || it.partyId in ask.ids }
        val list = (if (valid) all.filter { it.status == ChequeStatus.PENDING } else all).sortedBy { it.dueDate }
        if (list.isEmpty()) {
            val none = if (name != null) c.getString(W.hudhud_cheques_none_for, name) else c.getString(W.hudhud_cheques_none)
            return AnswerCard(Mood.CALM, label = name?.let { it dot title } ?: title, lines = listOf(none), open = ScreenId.CHEQUES)
        }
        val label = (name ?: list.first().partyName.takeIf { list.all { ch -> ch.partyId == list.first().partyId } })?.let { it dot title } ?: title
        if (!valid) {
            val rows = AnswerRecordFacts.chequeRows(c, dao, list.take(TOP * 2), true).zip(list).map { (r, ch) ->
                r.copy(sub = c.getString(if (ch.isReceived) W.cheque_received else W.cheque_issued) dot (r.sub ?: ""))
            }
            return AnswerCard(Mood.CALM, label = label, figure = n(list.size), lines = listOf(c.getString(W.hudhud_cheque_kind_note)),
                rows = rows, open = ScreenId.CHEQUES)
        }
        val now = c.now()
        fun said(ch: ChequeWithParty): String {
            val dated = Format.isolate(Format.dateOnly(ch.dueDate))
            return when (val v = HudhudRanks.validity(ch.dueDate, now)) {
                is HudhudRanks.Validity.Ahead -> c.getString(W.hudhud_cheque_ahead, dated, c.quantity(WP.radar_days, v.days, v.days))
                is HudhudRanks.Validity.Good -> c.getString(W.hudhud_cheque_good, dated, Format.isolate(Format.dateOnly(v.until)))
                is HudhudRanks.Validity.Stale -> c.getString(W.hudhud_cheque_stale, dated, Format.isolate(Format.dateOnly(v.since)))
            }
        }
        val stale = list.count { HudhudRanks.validity(it.dueDate, now) is HudhudRanks.Validity.Stale }
        if (list.size == 1) {
            val ch = list.first()
            return AnswerCard(if (stale > 0) Mood.CARE else Mood.CALM, label = label, figure = AnswerBook.money(ch.amount),
                lines = listOf(said(ch), c.getString(W.hudhud_cheque_rule)), open = ScreenId.CHEQUES, money = true)
        }
        return AnswerCard(if (stale > 0) Mood.CARE else Mood.CALM, label = label, figure = n(list.size),
            lines = listOf(c.getString(W.hudhud_cheque_rule)),
            rows = list.take(TOP * 2).map { ch -> Row(ch.partyId, ch.partyName, AnswerBook.money(ch.amount), said(ch)) },
            open = ScreenId.CHEQUES)
    }

    /**
     * D58 (BC-702): a customer's limit weighed — his balance, his limit and the room left, his pace and promises (the Payment Radar's
     * own reading), the highest balance he reached — then, for [Hudhud.LimitAsk.ADVICE], ONE light line from those figures only
     * ([HudhudRanks.light]). Hudhud never changes a limit; the card says the change is the owner's, on the customer's page. REPORTS.
     */
    suspend fun limit(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Limit, parties: List<PartyWithBalance>): AnswerCard {
        val title = c.getString(when (ask.of) {
            Hudhud.LimitAsk.ROOM -> W.hudhud_t_limit_room
            Hudhud.LimitAsk.ADVICE -> W.hudhud_t_limit_advice
            Hudhud.LimitAsk.HABIT -> W.hudhud_t_habit
        })
        if (!reports()) return ownerOnly(c, title)
        val found = ask.ids.mapNotNull { id -> parties.firstOrNull { it.id == id } }
        if (found.isEmpty()) return AnswerBook.unknown(c)
        if (found.size > 1) {
            return AnswerCard(Mood.CALM, label = c.getString(W.hudhud_pick_party),
                rows = found.map { Row(it.id, it.name, AnswerBook.money(abs(it.balance)), AnswerBook.side(c, it.balance), ask = Hudhud.Ask.Limit(ask.of, listOf(it.id))) },
                choice = true)
        }
        val p = found.first()
        val label = p.name dot title
        val balance = c.getString(W.hudhud_credit_balance, AnswerBook.money(abs(p.balance)), AnswerBook.side(c, p.balance))
        if (!p.isCustomer) {
            return AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(abs(p.balance)),
                lines = listOf(balance, c.getString(W.hudhud_radar_customers)), openParty = p.id, money = true)
        }
        val limit = CreditLimit.of(dao.getParty(p.id)?.creditLimit)
        val room = HudhudRanks.room(limit, p.balance)
        val limitLines = if (limit == null) listOf(c.getString(W.hudhud_limit_none), c.getString(W.hudhud_limit_set_offer)) else listOf(
            line(c, W.credit_limit, AnswerBook.money(limit)),
            // Over only past the limit (D28): at it the room is nought and nothing is over, by CreditLimit's one rule.
            if (room != null && CreditLimit.isOver(p.balance, limit)) c.getString(W.hudhud_limit_over, AnswerBook.money(-room))
            else c.getString(W.hudhud_limit_room, AnswerBook.money(maxOf(room ?: 0.0, 0.0))))
        if (ask.of == Hudhud.LimitAsk.ROOM) {
            return AnswerCard(if (CreditLimit.isOver(p.balance, limit)) Mood.CARE else Mood.CALM, label = label,
                figure = room?.let { AnswerBook.money(maxOf(it, 0.0)) }, lines = limitLines + balance, openParty = p.id, money = true)
        }
        // His habit: the Radar's own reading (only where the owner has it on), his promises, late now, the highest he owed.
        val now = c.now()
        val points = LedgerLines.of(dao, listOf(p.id))
        val habit = mutableListOf<String>()
        var typical: Int? = null
        var shop: Int? = null
        var kept = 0
        var broken = 0
        if (!c.radarOn()) habit += c.getString(W.radar_state_off) else {
            val r = PaymentRadar.read(points, now, c.radarShopDays(dao), dao.getParty(p.id)?.harvestPromise, PromiseLog.of(dao.promiseLog(p.id)))
            typical = r.typicalDays; shop = r.shopDays; kept = r.promisesKept; broken = r.promisesBroken
            habit += r.typicalDays?.let { t ->
                c.getString(W.radar_typical, c.quantity(WP.radar_days, t, t)) dot
                    r.shopDays?.let { c.getString(W.radar_shop_typical, c.quantity(WP.radar_days, it, it)) }
            } ?: c.getString(W.radar_new)
            habit += c.getString(W.hudhud_limit_promises, n(r.promisesKept), n(r.promisesBroken))
        }
        val promises = dao.observePromises().first().associate { it.partyId to it.due }
        val paceOf = PaymentHabit.forAll(points, now)[p.id]
        val lateNow = Money.isPositive(p.balance) && paceOf != null && FollowUpRank.lateCount(listOf(p), points, promises, now) > 0
        habit += when {
            lateNow && paceOf != null -> c.getString(W.hudhud_credit_late, c.quantity(WP.radar_days, paceOf.waitingDays, paceOf.waitingDays),
                c.quantity(WP.radar_days, paceOf.typicalDays, paceOf.typicalDays))
            else -> c.getString(W.hudhud_credit_not_late)
        }
        HudhudRanks.highestBalance(movesOf(points))?.let { habit += c.getString(W.hudhud_limit_highest, AnswerBook.money(it)) }
        if (ask.of == Hudhud.LimitAsk.HABIT) {
            return AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(abs(p.balance)), lines = listOf(balance) + habit,
                openParty = p.id, money = true)
        }
        val light = c.getString(when (HudhudRanks.light(typical, shop, kept, broken, lateNow)) {
            HudhudRanks.Light.GOOD -> W.hudhud_limit_light_good
            HudhudRanks.Light.SLOWER -> W.hudhud_limit_light_slower
            HudhudRanks.Light.CARE -> W.hudhud_limit_light_care
            HudhudRanks.Light.NEW -> W.hudhud_limit_light_new
        })
        return AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(abs(p.balance)),
            lines = listOf(balance) + limitLines + habit + light + c.getString(W.hudhud_limit_yours), openParty = p.id, money = true)
    }

    /**
     * D60 (BC-703): the cheapest supplier. With an item: each supplier's last rate of it within [SupplierRates.FRESH_DAYS], cheapest
     * first, with the date and the unit (another unit is another line, never compared). With none: how many items each supplier is
     * cheapest on, then "which item?". Purchase rates are REPORTS (the Purchase rates page's gate). Reads only.
     */
    suspend fun cheapest(c: AnswerEnv, dao: KhataDao, ask: Hudhud.Ask.Cheapest): AnswerCard {
        val title = c.getString(W.hudhud_t_cheapest)
        if (!reports()) return ownerOnly(c, title)
        val now = c.now()
        val fresh = SupplierRates.FRESH_DAYS
        val all = dao.supplierRateLinesOnce().map {
            HudhudRanks.RateLine(rateKey(it.productId, it.productName, it.unit), it.productName.trim(), it.unit?.trim()?.takeIf { u -> u.isNotEmpty() },
                it.supplierId, it.supplierName, it.rate, it.billDate, it.billId)
        }
        val rule = c.getString(W.hudhud_cheapest_rule, n(fresh))
        if (ask.goods.isEmpty()) {
            val k = HudhudRanks.cheapestCounts(all, now, fresh)
            if (k.counts.isEmpty()) return AnswerCard(Mood.CALM, label = title, lines = listOf(rule, c.getString(W.hudhud_cheapest_no_compare)), open = ScreenId.SUPPLIER_RATES)
            return AnswerCard(Mood.CALM, label = title, figure = k.counts.first().first,
                rows = k.counts.take(TOP * 2).map { (name, wins) -> Row(0, name, n(wins), c.getString(W.hudhud_cheapest_on)) },
                lines = listOfNotNull(rule, k.single.takeIf { it > 0 }?.let { c.getString(W.hudhud_cheapest_single, n(it)) },
                    c.getString(W.hudhud_cheapest_which)), open = ScreenId.SUPPLIER_RATES)
        }
        // The item's own lines, by its id or, for a line written by name only, by its name (the Goods card's own match).
        val names = dao.productsOnce().filter { it.id in ask.goods }.map { it.name.trim().lowercase(Locale.ROOT) }.toSet()
        val mine = all.filter { l -> productIdOf(l)?.let { it in ask.goods } ?: (l.itemName.lowercase(Locale.ROOT) in names) }
        // By unit alone (wave 3, L4, BC-722): the id-keyed and the name-only lines of the item are one item; a cheapest is named
        // only when one unit has fresh quotes (two units are never compared).
        // Several products under one word ("Urea"): each its own cheapest, never one name over another product's price (R8b-07).
        val items = mine.groupBy { l -> productIdOf(l)?.toString() ?: l.itemName.lowercase(Locale.ROOT) }
        val byName = items.values.groupBy { it.first().itemName.lowercase(Locale.ROOT) }.values.map { it.flatten() }
        if (byName.size > 1) {
            val rows = byName.flatMap { of ->
                HudhudRanks.quotesByUnit(of, now, fresh).mapNotNull { (key, q) ->
                    val unit = of.firstOrNull { it.unit?.trim()?.lowercase(Locale.ROOT).orEmpty() == key }?.unit
                    q.firstOrNull()?.let { Row(0, of.first().itemName, AnswerBook.money(it.rate) + (unit?.let { u -> " / " + UnitWords.label(u) } ?: ""), listOfNotNull(it.supplierName, dayOf(c, it.date)).dotted()) }
                }
            }
            return AnswerCard(Mood.CALM, label = title, rows = rows.take(TOP * 2), lines = listOfNotNull(if (rows.isEmpty()) c.getString(W.hudhud_rates_none) else null, rule), open = ScreenId.SUPPLIER_RATES, money = true)
        }
        val quotes = HudhudRanks.quotesByUnit(mine, now, fresh)
        val itemName = mine.firstOrNull()?.itemName
        val label = itemName?.let { Format.isolate(it) dot title } ?: title
        if (quotes.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_rates_none), rule), open = ScreenId.SUPPLIER_RATES)
        val best = HudhudRanks.cheapestOf(quotes)
        val rows = quotes.flatMap { (key, q) ->
            val unit = mine.firstOrNull { it.unit?.trim()?.lowercase(Locale.ROOT).orEmpty() == key }?.unit
            q.take(TOP * 2).map { Row(0, it.supplierName, AnswerBook.money(it.rate), listOfNotNull(unit, dayOf(c, it.date)).dotted()) }
        }
        return AnswerCard(Mood.CALM, label = label, figure = best?.supplierName, rows = rows, lines = listOf(rule), open = ScreenId.SUPPLIER_RATES, money = true)
    }

    /** A product and its unit as one item, as [SupplierRates] keys them: a bag and a kilo are never compared. */
    private fun rateKey(productId: Long?, name: String, unit: String?): String =
        (productId?.toString() ?: "n:" + name.trim().lowercase(Locale.ROOT)) + "|" + unit?.trim()?.lowercase(Locale.ROOT).orEmpty()

    /** The product a rate line's key names, or null for a line written by name only. */
    private fun productIdOf(l: HudhudRanks.RateLine): Long? = l.item.substringBefore('|').toLongOrNull()

    // ------------------------------------------------------------------------------------------------ the pages

    suspend fun status(
        c: AnswerEnv, dao: KhataDao, of: Hudhud.StatusOf, parties: List<PartyWithBalance>, state: Hudhud.ChequeState? = null
    ): AnswerCard = when (of) {
        Hudhud.StatusOf.CHEQUES -> if (state == null) cheques(c, dao) else chequesIn(c, dao, state)
        Hudhud.StatusOf.PLANS -> plans(c, dao)
        Hudhud.StatusOf.BILLS -> bills(c, dao, parties)
        Hudhud.StatusOf.LOW_STOCK -> lowStock(c, dao)
        Hudhud.StatusOf.BOOK -> book(c, dao, parties)
        Hudhud.StatusOf.STAFF -> salaries(c, dao)
        Hudhud.StatusOf.INVOICES -> invoicesDue(c, dao)
    }

    /** Cheques not yet cleared, bounced or cancelled: those to bank and those to be cashed, and how many are due. */
    private suspend fun cheques(c: AnswerEnv, dao: KhataDao): AnswerCard {
        val label = c.getString(W.cheques)
        val pending = dao.pendingChequesOnce()
        if (pending.isEmpty()) {
            return AnswerCard(Mood.GOOD, label = label, lines = listOf(c.getString(W.hudhud_cheques_none)), open = ScreenId.CHEQUES)
        }
        val endOfToday = Hudhud.span(VoiceQuestion.Window.TODAY, c.now()).second
        val due = pending.count { it.dueDate < endOfToday }
        val got = pending.filter { it.isReceived }
        val gave = pending.filter { !it.isReceived }
        val money = reports()
        fun part(title: String, list: List<Cheque>) =
            line(c, title, n(list.size) dot if (money && list.isNotEmpty()) AnswerBook.money(list.sumOf { it.amount }) else null)
        return AnswerCard(if (due > 0) Mood.CARE else Mood.CALM, label = label, figure = n(pending.size),
            lines = listOfNotNull(part(W.hudhud_l_cheques_in, got), part(W.hudhud_l_cheques_out, gave),
                if (due > 0) line(c, W.hudhud_l_due, n(due)) else null),
            open = ScreenId.CHEQUES)
    }

    /**
     * Cheques that bounced or cleared (16 Nov 2026), newest first, with the number, the bank and the day on each row. A
     * bounced cheque is still owed; a cleared one already posted its payment. Each row carries the day it was written
     * and the day it was settled, read from the cheque's own table ([AnswerRecordFacts.chequeRows]).
     */
    private suspend fun chequesIn(c: AnswerEnv, dao: KhataDao, state: Hudhud.ChequeState): AnswerCard {
        val bounced = state == Hudhud.ChequeState.BOUNCED
        val label = c.getString(W.cheques) dot c.getString(if (bounced) W.cheque_bounced else W.cheque_cleared)
        val want = if (bounced) ChequeStatus.BOUNCED else ChequeStatus.CLEARED
        val list = dao.observeCheques().first().filter { it.status == want }.sortedByDescending { it.dueDate }
        if (list.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label,
                lines = listOf(c.getString(if (bounced) W.hudhud_cheques_bounced_none else W.hudhud_cheques_cleared_none)),
                open = ScreenId.CHEQUES)
        }
        val money = reports()
        fun part(title: String, of: List<ChequeWithParty>) =
            line(c, title, n(of.size) dot if (money && of.isNotEmpty()) AnswerBook.money(of.sumOf { it.amount }) else null)
        return AnswerCard(if (bounced) Mood.CARE else Mood.GOOD, label = label, figure = n(list.size),
            lines = listOf(part(W.hudhud_l_cheques_in, list.filter { it.isReceived }),
                part(W.hudhud_l_cheques_out, list.filter { !it.isReceived })),
            rows = AnswerRecordFacts.chequeRows(c, dao, list.take(TOP), money),
            open = ScreenId.CHEQUES)
    }

    /**
     * Invoices with money still due: the screen's own rule — a balance exists where an amount received is written on the
     * invoice and it is less than the total (`totals.balanceDue`). A document that has a due day and no payment written is
     * counted apart, never called unpaid: the book does not say whether it was.
     */
    private suspend fun invoicesDue(c: AnswerEnv, dao: KhataDao): AnswerCard {
        val label = c.getString(W.hudhud_t_invoices_due)
        val endOfToday = Hudhud.span(VoiceQuestion.Window.TODAY, c.now()).second
        val owing = ArrayList<Pair<Invoice, Double>>()
        var unrecorded = 0
        for (inv in dao.invoicesWithPaymentOnce()) {
            if (inv.receivedAmount == null) { unrecorded++; continue }
            val owed = inv.totals(dao.invoiceItems(inv.id)).balanceDue
            if (Money.isPositive(owed)) owing += inv to owed
        }
        val unrecordedLine = if (unrecorded > 0) line(c, W.hudhud_l_invoices_unrecorded, n(unrecorded)) else null
        if (owing.isEmpty()) {
            return AnswerCard(Mood.GOOD, label = label, lines = listOfNotNull(c.getString(W.hudhud_invoices_none), unrecordedLine),
                open = ScreenId.INVOICES)
        }
        val late = owing.count { (inv, _) -> (inv.dueDate ?: Long.MAX_VALUE) < endOfToday }
        val money = reports()
        return AnswerCard(if (late > 0) Mood.CARE else Mood.CALM, label = label, figure = n(owing.size),
            lines = listOfNotNull(
                if (money) line(c, W.hudhud_l_remaining, AnswerBook.money(owing.sumOf { it.second })) else null,
                if (late > 0) line(c, W.hudhud_l_due, n(late)) else null,
                unrecordedLine
            ),
            rows = owing.take(TOP).map { (inv, owed) ->
                Row(0, inv.customerName, if (money) AnswerBook.money(owed) else "",
                    inv.invoiceNumber dot inv.dueDate?.let { dayOf(c, it) }, open = ScreenId.INVOICES)
            },
            open = ScreenId.INVOICES)
    }

    /** Open payment plans: how many, how many are due today or late (with something left to pay), and the soonest few. */
    private suspend fun plans(c: AnswerEnv, dao: KhataDao): AnswerCard {
        val label = c.getString(W.nav_plans)
        val open = dao.openPlansOnce()
        if (open.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_plans_none)), open = ScreenId.PLANS)
        }
        val endOfToday = Hudhud.span(VoiceQuestion.Window.TODAY, c.now()).second
        // The bell's rule (D15-02, F74): due by today AND something left to pay; an open plan already paid up is not due.
        val due = open.filter { it.isDueBefore(endOfToday) }
        return AnswerCard(if (due.isNotEmpty()) Mood.CARE else Mood.CALM, label = label, figure = n(open.size),
            lines = listOfNotNull(
                if (due.isNotEmpty()) line(c, W.hudhud_l_due, n(due.size)) else null,
                if (reports()) line(c, W.hudhud_l_remaining, AnswerBook.money(open.sumOf { it.remaining })) else null
            ),
            rows = open.take(TOP).map { Row(it.partyId, it.partyName, if (reports()) AnswerBook.money(it.remaining) else "", it.nextDueDate?.let { d -> Format.dateOnly(d) }) },
            open = ScreenId.PLANS)
    }

    /**
     * Supplier bills still owed, what is owed to suppliers (Home's sum over them), and the next due. Which bill is still owed, and
     * how much of the debt sits on it, is the one rule of the Bills screen and the bell ([BillOwed.onList], D15-03): a supplier's
     * debt laid on his credit bills newest first; an older bill it does not reach is covered, neither unpaid nor due. Each row says
     * what is still owed on that bill (the screen row's "You owe"), not the bill's whole total.
     */
    private suspend fun bills(c: AnswerEnv, dao: KhataDao, parties: List<PartyWithBalance>): AnswerCard {
        val label = c.getString(W.supplier_bills)
        val list = dao.observeBills().first()
        val onBill = BillOwed.onList(list)
        val unpaid = list.filter { BillOwed.stillOwed(onBill[it.id]) }.sortedBy { it.dueDate ?: Long.MAX_VALUE }
        if (unpaid.isEmpty()) {
            return AnswerCard(Mood.GOOD, label = label, lines = listOf(c.getString(W.hudhud_bills_none)), open = ScreenId.BILLS)
        }
        val owed = PartyTotals.of(parties.filter { !it.isCustomer }.map { it.balance }).give
        val endOfToday = Hudhud.span(VoiceQuestion.Window.TODAY, c.now()).second
        val due = unpaid.count { BillOwed.isDue(onBill[it.id], it.dueDate, endOfToday) }
        return AnswerCard(if (due > 0) Mood.CARE else Mood.CALM, label = label, figure = n(unpaid.size),
            lines = listOfNotNull(
                if (reports()) line(c, W.hudhud_l_owed_suppliers, AnswerBook.money(owed)) else null,
                if (due > 0) line(c, W.hudhud_l_due, n(due)) else null
            ),
            rows = unpaid.take(TOP).map { Row(it.partyId, it.partyName, if (reports()) AnswerBook.money(onBill.getValue(it.id)) else "", it.dueDate?.let { d -> Format.dateOnly(d) }) },
            open = ScreenId.BILLS)
    }

    /** Goods at or under the level the owner set: the bell's own list ([Valuation.low]). */
    private suspend fun lowStock(c: AnswerEnv, dao: KhataDao): AnswerCard {
        val label = c.getString(W.hudhud_t_low)
        val v = Valuation.compute(dao)
        val low = v.low
        if (low.isEmpty()) {
            return AnswerCard(Mood.GOOD, label = label, lines = listOf(c.getString(W.hudhud_low_none), line(c, W.tile_products, n(v.rows.size))),
                open = ScreenId.PRODUCTS)
        }
        return AnswerCard(Mood.CARE, label = label, figure = n(low.size),
            rows = low.take(TOP + 1).map { Row(0, it.name, it.onHand?.let { h -> Format.qty(h, it.unit) } ?: "", null, open = ScreenId.PRODUCTS) },
            open = ScreenId.PRODUCTS)
    }

    /**
     * The whole book in a few lines ("jitna data hai uski information"): its people, goods, entries and documents, its
     * last entry, for the owner its last backup (D18), and — for the owner and a manager — what is to get and to give.
     */
    private suspend fun book(c: AnswerEnv, dao: KhataDao, parties: List<PartyWithBalance>): AnswerCard {
        val customers = parties.count { it.isCustomer }
        val suppliers = parties.size - customers
        val entries = dao.entryCountBetween(0L, Long.MAX_VALUE)
        val products = dao.productsOnce().size
        val invoices = dao.observeDocCount(DocKind.INVOICE).first()
        val last = parties.maxOfOrNull { it.lastActivity }?.takeIf { it > 0L }
        // The last copy's day is the owner's (D18, 15 Dec 2026): the Backup screen is owner only, so the line is left out for anyone else.
        val backup = if (AnswerGate.backup()) c.lastBackupAt().takeIf { it > 0L } else null
        val totals = PartyTotals.of(parties.map { it.balance })
        val lines = listOfNotNull(
            line(c, W.hudhud_t_customers, n(customers)),
            line(c, W.hudhud_t_suppliers, n(suppliers)),
            line(c, W.hudhud_l_entries, n(entries)),
            line(c, W.tile_products, n(products)),
            line(c, W.invoices, n(invoices)),
            last?.let { line(c, W.hudhud_l_last_entry, whenOf(c, it)) },
            if (AnswerGate.backup()) line(c, W.hudhud_l_last_backup, backup?.let { whenOf(c, it) } ?: c.getString(W.na_backup_never)) else null,
            if (reports()) line(c, W.hudhud_side_get, AnswerBook.money(totals.get)) else null,
            if (reports()) line(c, W.hudhud_side_give, AnswerBook.money(totals.give)) else null
        )
        return AnswerCard(Mood.CALM, label = c.getString(W.hudhud_t_book), lines = lines, open = ScreenId.KHATA)
    }

    /**
     * This month's salaries still to pay, by Staff's own month rule ([Payroll.month]). Staff is the owner's screen
     * (STAFF, not REPORTS), so a manager is not told them either.
     */
    private suspend fun salaries(c: AnswerEnv, dao: KhataDao): AnswerCard {
        val label = c.getString(W.hudhud_t_salary)
        if (!staff() || c.viewer()) return ownerExact(c, label)
        val (from, to, days) = Payroll.monthRange(c.now())
        val staff = dao.staffCardsOnce().filter { it.isActive }.sortedBy { it.name }
        val marks = dao.observeAttendanceBetween(from, to).first()
        val pays = dao.observeStaffPaymentsBetween(from, to).first()
        val sold = Commission.between(dao, from, to)
        val due = staff.map { person ->
            person to Payroll.month(person.monthlySalary, days, marks.filter { it.staffId == person.id }.map { it.status },
                pays.filter { it.staffId == person.id }, sold[person.id] ?: 0.0).due
        }.filter { it.second > Money.halfCoin }
        if (due.isEmpty()) {
            return AnswerCard(Mood.GOOD, label = label, lines = listOf(c.getString(W.hudhud_salary_none)), open = ScreenId.STAFF)
        }
        val total = due.sumOf { it.second }
        // D62 (wave 2): each one's monthly salary beside what is still to pay him ("kitni tankhwah" lists each salary).
        return AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(total),
            rows = due.take(TOP + 1).map { (s, d) -> Row(0, s.name, AnswerBook.money(d), c.getString(W.staff_salary_line, AnswerBook.money(s.monthlySalary)), open = ScreenId.STAFF) },
            open = ScreenId.STAFF, money = true)
    }

    // ------------------------------------------------------------------------------------- what came, what happened

    /**
     * Goods that came in on supplier bills over a span (the last few bills when none was said): who sent them, when,
     * the first items of each, and — for the owner — what each bill came to.
     */
    suspend fun deliveries(c: AnswerEnv, dao: KhataDao, window: VoiceQuestion.Window?): AnswerCard {
        val label = heading(c, W.hudhud_t_deliveries, window)
        val all = dao.observeBills().first().sortedByDescending { it.billDate }
        val bills = if (window == null) all.take(TOP) else MonthWindow.done(window, c.now()).let { (from, to) -> all.filter { it.billDate >= from && it.billDate < to } }
        if (bills.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_deliveries_none)), open = ScreenId.BILLS)
        }
        val rows = bills.take(TOP).map { b ->
            val items = dao.billItems(b.id).filter { !it.isDeleted }
            val what = items.take(2).joinToString(", ") { it.productName } + if (items.size > 2) "…" else ""
            Row(b.partyId, b.partyName, if (reports()) AnswerBook.money(b.totalAmount) else "",
                listOf(dayOf(c, b.billDate), what).filter { it.isNotBlank() }.dotted())
        }
        return AnswerCard(Mood.CALM, label = label, figure = if (window != null) n(bills.size) else null, rows = rows, open = ScreenId.BILLS)
    }

    /**
     * What happened in the book over a span (today when none was said) and who did it — the owner's check and balance:
     * entries written, money in (customers' real payments, Insights' rule) and out (the day book's rows), invoices, bills, counter tickets, what was edited or
     * deleted and by whom (the audit log), the calculator's sums and how often the app came to the front.
     */
    suspend fun activity(c: AnswerEnv, dao: KhataDao, window: VoiceQuestion.Window?, over: Over? = null): AnswerCard {
        val w = window ?: VoiceQuestion.Window.TODAY
        val label = over?.label ?: heading(c, W.hudhud_t_activity, w)
        if (!reports()) return ownerOnly(c, label)
        val (from, to) = over?.span?.let { MonthWindow.soFar(it, c.now()) } ?: MonthWindow.done(w, c.now())
        val oneDay = over?.oneDay ?: (w == VoiceQuestion.Window.TODAY || w == VoiceQuestion.Window.YESTERDAY)
        val entries = dao.entryCountBetween(from, to)
        val rows = DayBook.rows(dao, from, to)
        // Money in by the one rule (16 Nov 2026, audit T3 / D-01): what Insights and [collected] say came in.
        val moneyIn = dao.customerReceivedBetween(from, to)
        val moneyOut = rows.filter { it.kind == DayBook.Kind.CASH_OUT || it.kind == DayBook.Kind.BILL_PAID || it.kind == DayBook.Kind.STAFF_PAID }.sumOf { it.amount } +
            dao.khataMoneyGivenBetween(from, to)   // a supplier paid from his khata went out too (R8b-08)
        val invoices = dao.observeInvoicesFrom(from).first().count { it.invoiceDate < to && it.isInvoiceMade() }
        val bills = dao.observeBills().first().count { it.billDate >= from && it.billDate < to }
        val tickets = dao.doneSaleCount(from, to)
        // The log of the span, counted in SQL over the whole span (BC-1272, 15 Dec 2026, batch F1): the card read the newest 5,000 rows and then
        // kept the span's, so on a busy counter a long span's older edits and deletes went uncounted. The rows listed are read by span too, without
        // their seal (BC-1274).
        val counts = dao.auditActionCountsBetween(from, to)
        fun countOf(actions: Set<String>) = counts.filter { it.action in actions }.sumOf { it.n }
        val logged = counts.sumOf { it.n }
        val edited = countOf(EDITS)
        val deleted = countOf(DELETES)
        val voided = countOf(setOf(AuditAction.SALE_VOIDED, AuditAction.RETURN_VOIDED))
        val by = dao.auditUsersBetween(from, to).filter { it.isNotBlank() }.distinct()
        val audit = dao.auditLinesBetween(from, to, AnswerRecordFacts.QUIET.toList(), TOP)
        val sums = c.usageCount(Hudhud.Thing.CALCULATIONS, from, to)
        val opens = c.usageCount(Hudhud.Thing.APP_OPENS, from, to)
        val lines = listOfNotNull(
            line(c, W.hudhud_l_entries, n(entries)),
            if (moneyIn > Money.halfCoin) line(c, W.hudhud_l_money_in, AnswerBook.money(moneyIn)) else null,
            if (moneyOut > Money.halfCoin) line(c, W.hudhud_l_money_out, AnswerBook.money(moneyOut)) else null,
            if (invoices > 0) line(c, W.invoices, n(invoices)) else null,
            if (bills > 0) line(c, W.supplier_bills, n(bills)) else null,
            if (tickets > 0) line(c, W.hudhud_t_tickets, n(tickets)) else null,
            if (edited > 0 || deleted > 0) line(c.getString(W.hudhud_l_edited), n(edited)) dot line(c.getString(W.hudhud_l_deleted), n(deleted)) else null,
            if (voided > 0) line(c, W.hudhud_l_voided, n(voided)) else null,
            if (by.isNotEmpty()) line(c, W.hudhud_l_by, by.joinToString(", ")) else null,
            if (sums > 0) line(c, W.hudhud_t_calculations, n(sums)) else null,
            if (opens > 0) line(c, W.hudhud_t_app_opens, n(opens)) else null
        )
        val nothing = entries == 0 && rows.isEmpty() && invoices == 0 && bills == 0 && tickets == 0 && logged == 0
        val open = if (oneDay) ScreenId.DAY_BOOK else ScreenId.AUDIT
        val extras = if (open == ScreenId.DAY_BOOK) OpenWith.Day(from) else null
        return AnswerCard(Mood.CALM, label = label,
            lines = if (nothing) listOf(c.getString(W.hudhud_activity_none)) + lines.drop(1).filter { it.isNotEmpty() } else lines,
            rows = AnswerRecordFacts.auditRows(c, dao, audit),
            open = open, openWith = extras)
    }

    /** A day book row's party is a customer: a supplier's "I got" is goods that came, not money. */
    private fun isCustomerRow(r: DayBook.Row): Boolean = r.customer

    /**
     * Money that came in over a span (today when none was said), by the Insights rule (16 Nov 2026, audit T3 / D-01, the
     * owner: "money received" means customers' real payments): the figure is [KhataDao.customerReceivedBetween] — the same
     * call Insights' "Received today" and the 21:00 closing notice make — so Hudhud and the screen can never disagree. It is
     * customers' "I got" that is money (a goods return carries its goods as lines and is not) and the counter's walk-in
     * payments (cashbook income of category Sale); the owner's own money put in the cashbook is not money received. Before,
     * Hudhud summed the day book's rows itself and counted both. The parts and the ways of paying are those same rows.
     */
    suspend fun collected(c: AnswerEnv, dao: KhataDao, window: VoiceQuestion.Window?, over: Over? = null): AnswerCard {
        val w = window ?: VoiceQuestion.Window.TODAY
        val label = over?.label ?: heading(c, W.hudhud_t_collected, w)
        if (!reports()) return ownerOnly(c, label)
        val (from, to) = over?.span?.let { MonthWindow.soFar(it, c.now()) } ?: MonthWindow.done(w, c.now())
        val oneDay = over?.oneDay ?: (w == VoiceQuestion.Window.TODAY || w == VoiceQuestion.Window.YESTERDAY)
        val total = dao.customerReceivedBetween(from, to)
        val all = DayBook.rows(dao, from, to)
        // One read for the days, never one for each payment (R8b-20: a year's money in asked the database ten thousand times).
        val goodsRows = dao.gotEntriesWithGoodsBetween(from, to).toHashSet()
        val khataRows = all.filter { it.kind == DayBook.Kind.GOT && isCustomerRow(it) && !it.opening && it.ref !in goodsRows }
        val counterRows = all.filter { it.kind == DayBook.Kind.CASH_IN && it.who == COUNTER_SALE }
        val rows = khataRows + counterRows
        val khata = khataRows.sumOf { it.amount }
        val counter = counterRows.sumOf { it.amount }
        val words = c.words
        val ways = rows.groupBy { it.method ?: "" }.filterKeys { it.isNotEmpty() }
            .map { (m, list) -> line(PaymentMethod.label(words, m), AnswerBook.money(list.sumOf { it.amount })) }
        val open = if (oneDay) ScreenId.DAY_BOOK else null
        val extras = if (open != null) OpenWith.Day(from) else null
        // No payment at all in these days (Marhala 6, NO_DATA, BC-377): said in words, never "Rs 0" with two more "Rs 0" lines.
        if (rows.isEmpty() && !Money.isPositive(abs(total))) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_collected_none)), open = open, openWith = extras)
        }
        return AnswerCard(if (Money.isPositive(total)) Mood.GOOD else Mood.CALM, label = label, figure = AnswerBook.money(total),
            lines = listOf(line(c, W.hudhud_l_from_customers, AnswerBook.money(khata)), line(c, W.hudhud_walk_in, AnswerBook.money(counter))) + ways,
            open = open, openWith = extras, money = true)
    }

    /** The cashbook category the counter writes a walk-in's payment under ([KhataDao.customerReceivedBetween]'s 'Sale'). */
    private const val COUNTER_SALE = "Sale"

    // ------------------------------------------------------------------------------------------------ told, not asked

    /**
     * A question about somebody that names nobody ("uska number", "limit kitni hai"), told rather than asked back (13 Nov
     * 2026, the owner: "aap ka kaam batana hai, poochhna nahi"): the customers dealt with last, each with that fact —
     * his number, his last payment, his credit limit, his promised day — or else his balance. A name in the question
     * gives the one man.
     */
    suspend fun needName(
        c: AnswerEnv, dao: KhataDao, facet: Hudhud.Facet?, parties: List<PartyWithBalance>, heard: String? = null
    ): AnswerCard {
        if (facet == Hudhud.Facet.NOTE) return notesList(c, dao, parties)
        // BC-2983 (23 Dec 2026): several people's phone numbers are never listed for a sentence that named nobody; the names are, each a tap.
        if (facet == Hudhud.Facet.PHONE) return needName(c, dao, null, parties, heard)
        // A name the book does not hold (BC-868): said so first, then the latest customers, never the shop's total as his.
        val label = heard?.takeIf { it.isNotBlank() }?.let { c.getString(W.hudhud_need_unknown_name, Format.isolate(it)) }
        val title = when (facet) {
            Hudhud.Facet.PHONE -> W.hudhud_need_phone
            Hudhud.Facet.LAST_PAYMENT -> W.hudhud_need_payment
            Hudhud.Facet.LIMIT -> W.hudhud_need_limit
            Hudhud.Facet.PROMISE -> W.hudhud_need_promise
            else -> W.hudhud_need_recent
        }
        val recent = parties.sortedByDescending { it.lastActivity }.take(TOP)
        if (recent.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label ?: c.getString(title), lines = listOf(c.getString(W.voice_no_party)), open = ScreenId.KHATA)
        }
        val secrets = ArrayList<String>()
        // D46 (BC-815): the customers dealt with last are several people nobody named: a balance, a payment or a limit of each only
        // with REPORTS; a cashier's rows name them (and say "no payment", "no limit" or the promised day, which are no amount).
        val figures = reports()
        val rows = recent.map { p ->
            when (facet) {
                Hudhud.Facet.PHONE -> {
                    val phone = p.phone?.takeIf { it.isNotBlank() }
                    phone?.let { secrets += it }
                    Row(p.id, p.name, phone?.let { Format.ltr(it) } ?: c.getString(W.hudhud_no_phone_short), null)
                }
                Hudhud.Facet.LAST_PAYMENT -> {
                    // A customer pays with an "I got"; the shop pays a supplier with an "I gave".
                    val money = dao.moneyEntryIds(p.id).toSet()
                    val last = LedgerLines.of(dao, listOf(p.id)).filter { it.isGiven != p.isCustomer && it.id in money }.maxByOrNull { it.timestamp }
                    if (last == null) Row(p.id, p.name, "", c.getString(W.hudhud_no_payment))
                    else Row(p.id, p.name, if (figures) AnswerBook.money(last.amount) else "", whenOf(c, last.timestamp))
                }
                Hudhud.Facet.LIMIT -> {
                    val limit = CreditLimit.of(dao.getParty(p.id)?.creditLimit)
                    if (limit == null) Row(p.id, p.name, "", c.getString(W.hudhud_limit_none))
                    else Row(p.id, p.name, if (figures) AnswerBook.money(limit) else "",
                        if (figures) AnswerBook.money(abs(p.balance)) dot AnswerBook.side(c, p.balance) else null)
                }
                Hudhud.Facet.PROMISE -> {
                    val day = dao.getParty(p.id)?.harvestPromise
                    if (day == null) Row(p.id, p.name, "", c.getString(W.hudhud_promise_none))
                    else Row(p.id, p.name, Format.dateOnly(day), null)
                }
                else -> Row(p.id, p.name, if (figures) AnswerBook.money(abs(p.balance)) else "", if (figures) AnswerBook.side(c, p.balance) else null)
            }
        }
        return AnswerCard(Mood.CALM, label = label ?: c.getString(title), lines = listOf(c.getString(W.hudhud_need_hint)), rows = rows,
            open = ScreenId.KHATA, secrets = secrets)
    }

    /**
     * "Whose private note?" told (14 Nov 2026): the customers and suppliers who have one — the ones dealt with last first,
     * [TOP] of them — how many in all, each a tap that asks for his note; and where a note is written when nobody has one.
     * A helper's phone holds no private notes (its copy of the book carries none) and says so instead of "none saved".
     */
    private suspend fun notesList(c: AnswerEnv, dao: KhataDao, parties: List<PartyWithBalance>): AnswerCard {
        val label = c.getString(W.hudhud_need_note)
        val open = ScreenId.KHATA
        if (c.viewer()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_note_helper)), open = open)
        }
        val have = dao.partyIdsWithNote().toSet()
        val holders = parties.filter { it.id in have }.sortedByDescending { it.lastActivity }
        if (holders.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label,
                lines = listOf(c.getString(W.hudhud_note_nobody, c.getString(W.edit_details), c.getString(W.party_note_label))),
                open = open)
        }
        return AnswerCard(Mood.CALM, label = label,
            lines = listOf(line(c, W.hudhud_l_note_count, n(holders.size)), c.getString(W.hudhud_need_note_hint)),
            rows = holders.take(TOP).map { p -> Row(p.id, p.name, "", null, ask = Hudhud.Ask.Person(listOf(p.id), Hudhud.Facet.NOTE)) },
            open = open)
    }

    /**
     * What the cashbook took in and paid out over a span (today when none was said): the two sums, the difference, and
     * its own rows, newest first (13 Nov 2026, the owner: "cashbook mein kya aaya, kya gaya"); over six months or more the three
     * figures only (D15-06). Money, behind REPORTS.
     */
    suspend fun cashbook(c: AnswerEnv, dao: KhataDao, window: VoiceQuestion.Window?): AnswerCard {
        val w = window ?: VoiceQuestion.Window.TODAY
        val label = heading(c, W.hudhud_t_cashbook, w)
        if (!reports()) return ownerOnly(c, label)
        val (from, to) = MonthWindow.done(w, c.now())
        val open = ScreenId.CASHBOOK
        // Six months, a year or the whole book (15 Dec 2026, the owner's D15-06): the money in, the money out and the net, added up
        // by the database (F19 for the whole book: the Cashbook screen's own three figures, up to now; F26's [from, to)
        // sums for the others), and no rows: a span that long is never read row by row onto the phone.
        if (w.isLong) {
            // The whole book is [0, now + 1), the Cashbook screen's own figures (CashTotals, D15-25, BC-1414): a row dated ahead is in
            // neither until its time comes.
            val moneyIn = dao.cashbookTotalOver(true, from, to)
            val moneyOut = dao.cashbookTotalOver(false, from, to)
            if (moneyIn == 0.0 && moneyOut == 0.0) {
                return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_cashbook_none)), open = open)
            }
            return AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(moneyIn - moneyOut),
                lines = listOf(
                    c.getString(W.hudhud_l_net),
                    line(c, W.hudhud_l_money_in, AnswerBook.money(moneyIn)),
                    line(c, W.hudhud_l_money_out, AnswerBook.money(moneyOut))
                ),
                open = open, money = true)
        }
        val rows = dao.cashbookRowsBetween(from, to)
        if (rows.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_cashbook_none)), open = open)
        }
        val moneyIn = rows.filter { it.isIncome }.sumOf { it.amount }
        val moneyOut = rows.filter { !it.isIncome }.sumOf { it.amount }
        return AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(moneyIn - moneyOut),
            lines = listOf(
                c.getString(W.hudhud_l_net),
                line(c, W.hudhud_l_money_in, AnswerBook.money(moneyIn)),
                line(c, W.hudhud_l_money_out, AnswerBook.money(moneyOut))
            ),
            rows = rows.sortedByDescending { it.timestamp }.take(TOP).map { r ->
                Row(0, r.category.ifBlank { c.getString(if (r.isIncome) W.hudhud_l_money_in else W.hudhud_l_money_out) },
                    if (r.isIncome) "+" + AnswerBook.money(r.amount) else AnswerBook.money(-r.amount),
                    // Who typed the row (schema 46, the catalog's last cashbook column): only a name the book holds. A row with no
                    // writer is the owner's or older than the column, so it is left unsaid, never guessed (lesson 155).
                    listOfNotNull(whenOf(c, r.timestamp), r.note?.takeIf { it.isNotBlank() },
                        r.createdBy?.takeIf { it.isNotBlank() }?.let { line(c, W.hudhud_l_by, it) },
                        r.paymentRef?.takeIf { it.isNotBlank() }?.let { Format.ltr(it) }).dotted(), open = open)
            },
            open = open, money = true,
            secrets = rows.sortedByDescending { it.timestamp }.take(TOP).mapNotNull { it.paymentRef?.takeIf { ref -> ref.isNotBlank() } })
    }

    /** Goods that came back at the counter over a span (today when none was said): how many returns, and what for. */
    suspend fun returns(c: AnswerEnv, dao: KhataDao, window: VoiceQuestion.Window?): AnswerCard {
        val w = window ?: VoiceQuestion.Window.TODAY
        val label = heading(c, W.hudhud_t_returns, w)
        val (from, to) = MonthWindow.done(w, c.now())
        val all = dao.countedReturnsBetween(from, to).filter { it.status == "done" }
        val open = ScreenId.COUNTER_SALE
        if (all.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_returns_none)), open = open)
        }
        val money = reports()
        return AnswerCard(Mood.CALM, label = label, figure = n(all.size),
            lines = if (money) listOf(
                line(c, W.hudhud_l_returned_worth, AnswerBook.money(all.sumOf { it.total })),
                line(c, W.hudhud_l_refunded, AnswerBook.money(all.sumOf { it.refundAmount }))
            ) else emptyList(),
            rows = all.take(TOP).map { r ->
                Row(0, r.customerName?.takeIf { it.isNotBlank() } ?: c.getString(W.hudhud_walk_in), if (money) AnswerBook.money(r.total) else "",
                    listOf(r.returnNumber, whenOf(c, r.timestamp)).dotted(), open = open)
            },
            open = open)
    }

    private val EDITS = setOf(AuditAction.ENTRY_EDITED, AuditAction.CASH_EDITED, AuditAction.PRICE_CHANGED, AuditAction.STOCK_ADJUSTED)
    private val DELETES = setOf(AuditAction.ENTRY_DELETED, AuditAction.CASH_DELETED, AuditAction.PARTY_DELETED)

    /**
     * What sold most over [window] (this month when none is said; 14 Nov 2026, the owner's list: "sab se zyada kya bik
     * raha hai"): Sale Insights' own count ([KhataDao.topProductsBetween]), quantities as sold, never a guess at money.
     */
    suspend fun topGoods(c: AnswerEnv, dao: KhataDao, window: VoiceQuestion.Window?): AnswerCard {
        val w = window ?: VoiceQuestion.Window.THIS_MONTH
        // this month so far (MonthWindow, D15-19), as the Insights page's best goods
        val (from, to) = MonthWindow.done(w, c.now())
        val top = dao.topProductsBetween(from, to, TOP)
        val label = heading(c, W.hudhud_t_top_goods, w)
        if (!reports()) return ownerOnly(c, label)
        if (top.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_top_goods_none)),
                open = ScreenId.INSIGHTS)
        }
        val rows = top.map { s ->
            Row(0, s.name, Format.qty(s.qty, s.unit), null, open = ScreenId.INSIGHTS)
        }
        return AnswerCard(Mood.GOOD, label = label, figure = top.first().name, rows = rows, open = ScreenId.INSIGHTS)
    }

    /**
     * The Qarz-e-Hasna in the book (14 Nov 2026): lent without profit and still to come back, by Zakat's own split
     * ([KhataDao.observeZakatBalancesByParty]), the five largest by name, and what it is in one plain line.
     */
    suspend fun qarz(c: AnswerEnv, dao: KhataDao, parties: List<PartyWithBalance>): AnswerCard {
        val label = c.getString(W.hudhud_t_qarz)
        val note = c.getString(W.hudhud_qarz_note)
        if (!reports()) return ownerOnly(c, label)
        // Zakat's own rule per customer (audit parity BC-097): a loan paid back as ordinary payments is counted once.
        val owed = dao.observeZakatBalancesByParty().first().map { it.partyId to Zakat.qarzOf(it) }
            .filter { Money.isPositive(it.second) }.sortedByDescending { it.second }
        if (owed.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_qarz_none), note),
                open = ScreenId.KHATA)
        }
        val byId = parties.associateBy { it.id }
        val rows = owed.take(TOP).mapNotNull { (id, q) -> byId[id]?.let { p -> Row(p.id, p.name, AnswerBook.money(q), null) } }
        return AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(owed.sumOf { it.second }), rows = rows,
            lines = listOf(c.quantity(WP.hudhud_qarz_people, owed.size, owed.size), note),
            open = ScreenId.ZAKAT, money = true)
    }

    /**
     * The automations (14 Nov 2026, the owner: "automations ka bhi Hudhud se link"): which are on and at what hour, on
     * this phone. He changes none of them: "Open" shows their own window, where the owner does.
     */
    fun automations(c: AnswerEnv): AnswerCard {
        val settings = c.automationSettings()
        val words = c.words
        val rows = Automations.Kind.values().map { k ->
            val hour = java.util.Calendar.getInstance().apply {
                timeInMillis = c.now()
                set(java.util.Calendar.HOUR_OF_DAY, settings.hour(k)); set(java.util.Calendar.MINUTE, 0)
            }.timeInMillis
            Row(0, words.text(k.word), c.getString(if (settings.isOn(k)) W.hudhud_auto_on else W.hudhud_auto_off),
                if (settings.isOn(k)) c.getString(W.auto_at_time, DateWords.format("h:mm a", hour)) else null)
        }
        return AnswerCard(Mood.CALM, label = c.getString(W.auto_title), rows = rows,
            lines = listOf(c.getString(W.hudhud_auto_line)), automations = true)
    }

    /**
     * A product's fact asked with no product named (14 Nov 2026: "is cheez ka stock kitna hai", "khad kis kis ne li"):
     * he tells which products he can answer for — the month's best sellers first, then the rest — each a tap away.
     */
    suspend fun needGoods(c: AnswerEnv, dao: KhataDao, facet: Hudhud.GoodsFacet, code: String? = null): AnswerCard {
        val products = dao.productsOnce()
        // A code read the other way round (15 Nov 2026): the one product that carries it, as the counter's scan finds it.
        if (facet == Hudhud.GoodsFacet.BARCODE && code != null) {
            val found = ProductFind.byCode(products, code)
            return if (found == null) {
                AnswerCard(Mood.CALM, label = c.getString(W.csv_col_barcode), lines = listOf(c.getString(W.pos_barcode_unknown)),
                    open = ScreenId.PRODUCTS, secrets = listOf(code))
            } else {
                AnswerCard(Mood.CALM, label = found.name, figure = Format.ltr(code), lines = listOf(c.getString(W.csv_col_barcode)),
                    open = ScreenId.PRODUCTS, secrets = listOf(code))
            }
        }
        val label = c.getString(W.hudhud_need_goods)
        if (products.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.no_products)), open = ScreenId.PRODUCTS)
        }
        val (from, to) = MonthWindow.done(VoiceQuestion.Window.THIS_MONTH, c.now())
        val best = dao.topProductsBetween(from, to, TOP).map { it.name.lowercase(Locale.ROOT) }
        val ordered = products.sortedWith(compareBy({ best.indexOf(it.name.lowercase(Locale.ROOT)).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { it.name }))
        val rows = ordered.take(TOP).map { p -> Row(0, p.name, "", null, ask = Hudhud.Ask.Goods(listOf(p.id), facet)) }
        return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_need_goods_line)), rows = rows)
    }

    // ------------------------------------------------------------------------------------------------ the papers and the schemes

    /** The papers that belong to one man ([paper]): the schemes are the shop's, never asked of a choice. */
    private val OF_SOMEONE = setOf(Hudhud.PaperOf.BILL, Hudhud.PaperOf.ORDER, Hudhud.PaperOf.INVOICE)

    /**
     * The papers by what they hold (15 Nov 2026, the catalog's records group): the newest supplier bill, purchase order or
     * invoice — of the person named when one is — with its number, note, state and lines, and a few earlier ones as rows.
     * What a paper's lines say is open to whoever opens its screen; a bill's total and rates and an order's rates and writer
     * are the owner's and a manager's (REPORTS). Numbers are shown and never said aloud.
     */
    suspend fun paper(c: AnswerEnv, dao: KhataDao, of: Hudhud.PaperOf, ids: List<Long>, parties: List<PartyWithBalance>): AnswerCard {
        // A name the book holds twice ("Ali Raza ki last invoice" with two Ali Razas; 9 Dec 2026, BC-876): which one first — the card
        // showed the newest paper of either, with its lines, as if it were the one man's. The picker's rows ask this same paper of
        // the one tapped; no balance in them without REPORTS ([AnswerBook.pick]'s rule, BC-815).
        val several = ids.mapNotNull { id -> parties.firstOrNull { it.id == id } }
        if (several.size > 1 && of in OF_SOMEONE) {
            val pick = AnswerBook.pick(c, several)
            return pick.copy(rows = pick.rows.map { r -> r.copy(ask = Hudhud.Ask.Paper(of, listOf(r.partyId))) })
        }
        return when (of) {
            Hudhud.PaperOf.BILL -> lastBill(c, dao, ids)
            Hudhud.PaperOf.ORDER -> lastOrder(c, dao, ids)
            Hudhud.PaperOf.INVOICE -> lastInvoice(c, dao, ids, parties)
            Hudhud.PaperOf.SCHEMES -> schemeAnswer(c, dao, dao.observeSchemes().first().filter { !it.isDeleted }, c.getString(W.schemes_title))
        }
    }

    private suspend fun lastBill(c: AnswerEnv, dao: KhataDao, ids: List<Long>): AnswerCard {
        val label = c.getString(W.hudhud_t_last_bill)
        val bills = dao.observeBills().first().filter { ids.isEmpty() || it.partyId in ids }
            .sortedWith(compareByDescending<BillSummary> { it.billDate }.thenByDescending { it.id })
        val bill = bills.firstOrNull()
            ?: return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_none_yet)), open = ScreenId.BILLS)
        val full = dao.getBill(bill.id)
        val items = dao.billItems(bill.id).filter { !it.isDeleted }
        val number = bill.billNumber?.trim()?.takeIf { it.isNotEmpty() }
        val note = bill.note?.trim()?.takeIf { it.isNotEmpty() }
        val batches = items.mapNotNull { it.batchNumber?.trim()?.takeIf { b -> b.isNotEmpty() } }
        val itemLines = items.take(ITEM_LINES).map { i ->
            val rate: Double? = i.rate
            val parts = listOfNotNull(
                Format.goods(i.productName, i.quantity, i.unit),
                i.batchNumber?.takeIf { it.isNotBlank() }?.let { c.getString(W.batch_label, it) },
                i.expiryDate?.let { d -> c.getString(W.expiry_date) + ": " + Format.dateOnly(d) },
                if (reports() && rate != null) "\u00D7 " + AnswerBook.money(rate) else null,
                i.note?.trim()?.takeIf { it.isNotEmpty() }
            )
            Format.isolate(parts.dotted())
        }
        return AnswerCard(Mood.CALM, label = label dot bill.partyName,
            figure = number?.let { Format.ltr(it) } ?: Format.dateOnly(bill.billDate),
            lines = listOfNotNull(
                number?.let { line(c, W.bill_number_hint, it) },
                line(c, W.bill_date, Format.dateOnly(bill.billDate)),
                full?.createdAt?.let { line(c, W.hudhud_l_added, Format.dateOnly(it)) },
                if (reports()) line(c, W.bill_total_hint, AnswerBook.money(bill.totalAmount)) else null,
                note?.let { line(c, W.hudhud_l_entry_note, it) },
            ) + (if (itemLines.isEmpty()) emptyList<String>() else listOf(c.getString(W.hudhud_l_entry_goods)) + itemLines),
            rows = bills.drop(1).take(TOP - 1).map { b ->
                Row(b.partyId, b.partyName, if (reports()) AnswerBook.money(b.totalAmount) else "",
                    listOfNotNull(b.billNumber?.takeIf { it.isNotBlank() }, Format.dateOnly(b.billDate)).dotted())
            },
            open = ScreenId.BILLS,
            secrets = listOfNotNull(number) + batches + (note?.let { HudhudNote.secretsIn(it) }.orEmpty()))
    }

    private fun orderStatus(c: AnswerEnv, status: String): String = c.getString(
        when (status) {
            OrderStatus.SENT -> W.po_status_sent
            OrderStatus.RECEIVED -> W.po_status_received
            OrderStatus.CLOSED -> W.po_status_closed
            else -> W.po_status_draft
        }
    )

    private suspend fun lastOrder(c: AnswerEnv, dao: KhataDao, ids: List<Long>): AnswerCard {
        val label = c.getString(W.hudhud_t_last_order)
        val orders = dao.observeOrders().first().filter { ids.isEmpty() || it.partyId in ids }
            .sortedWith(compareByDescending<OrderSummary> { it.timestamp }.thenByDescending { it.id })
        val order = orders.firstOrNull()
            ?: return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.po_none)), open = ScreenId.ORDERS)
        val full = dao.orderWithLines(order.id)
        val lines = full?.items?.filter { !it.isDeleted }.orEmpty()
        val note = full?.order?.note?.trim()?.takeIf { it.isNotEmpty() }
        val writer = if (reports()) full?.order?.createdBy?.takeIf { it.isNotBlank() } else null
        val itemLines = lines.take(ITEM_LINES).map { i ->
            val rate: Double? = i.rate
            Format.isolate(listOfNotNull(
                Format.goods(i.itemName, i.quantity, i.unit),
                if (reports() && rate != null) "\u00D7 " + AnswerBook.money(rate) else null
            ).joinToString(" "))
        }
        return AnswerCard(if (order.status == OrderStatus.DRAFT) Mood.CARE else Mood.CALM, label = label dot order.partyName,
            figure = orderStatus(c, order.status),
            lines = listOfNotNull(
                line(c, W.hudhud_l_order_no, order.orderNumber),
                line(c, W.po_supplier, order.partyName),
                line(c, W.hudhud_l_status, orderStatus(c, order.status)),
                line(c, W.date_label, Format.dateOnly(order.timestamp)),
                note?.let { line(c, W.hudhud_l_entry_note, it) },
                writer?.let { line(c, W.hudhud_l_entry_by, it) },
            ) + (if (itemLines.isEmpty()) emptyList<String>() else listOf(c.getString(W.hudhud_l_entry_goods)) + itemLines),
            rows = orders.drop(1).take(TOP - 1).map { o ->
                Row(o.partyId, o.partyName, orderStatus(c, o.status), listOf(o.orderNumber, Format.dateOnly(o.timestamp)).dotted())
            },
            open = ScreenId.ORDERS,
            secrets = listOf(order.orderNumber) + (note?.let { HudhudNote.secretsIn(it) }.orEmpty()))
    }

    private suspend fun lastInvoice(c: AnswerEnv, dao: KhataDao, ids: List<Long>, parties: List<PartyWithBalance>): AnswerCard {
        val label = c.getString(W.hudhud_t_last_invoice)
        val chosen = parties.filter { it.id in ids }
        val named = chosen.map { HudhudPaperOwner.nameKey(it.name) }.toSet()
        // A cancelled invoice is no invoice made (BC-1311): it is neither the last invoice nor among the earlier totals beside it.
        val byName = dao.observeInvoices().first()
            .filter { it.isInvoiceMade() && (named.isEmpty() || HudhudPaperOwner.nameKey(it.customerName) in named) }
            .sortedWith(compareByDescending<InvoiceSummary> { it.invoiceDate }.thenByDescending { it.id })
        // BC-877: an invoice keeps only the name it was written to. When another customer shares the chosen man's name, the name
        // cannot say whose an invoice is: keep only the invoices whose printed phone is his and nobody else's (HudhudPaperOwner),
        // and say so plainly when none can be told, never showing the other man's invoice, lines or rates as his.
        val twins = if (chosen.size == 1) parties.filter { it.id !in ids && HudhudPaperOwner.nameKey(it.name) in named } else emptyList()
        val invoices = if (twins.isEmpty()) {
            // No same-name man in the book, but the other may be deleted or a walk-in (review M2): drop a paper whose phone is
            // provably another number. Only read when the man keeps a phone, and only as far as the card shows.
            val mine = chosen.singleOrNull()?.phone
            if (HudhudPaperOwner.phoneKey(mine) == null) byName
            else byName.take(SHARED_NAME_SCAN).filter { s -> !HudhudPaperOwner.provablyNotHis(dao.getInvoice(s.id)?.customerPhone, mine) }
        } else byName.take(SHARED_NAME_SCAN).filter { s ->
            HudhudPaperOwner.ownerOf(dao.getInvoice(s.id)?.customerPhone, chosen.single().phone, twins.map { it.phone }) ==
                HudhudPaperOwner.Owner.MINE
        }
        if (invoices.isEmpty() && byName.isNotEmpty() && twins.isNotEmpty())
            return AnswerCard(Mood.CARE, label = label dot chosen.single().name,
                lines = listOf(c.getString(W.hudhud_invoice_name_shared)), open = ScreenId.INVOICES)
        // Every paper on his name prints another phone (the review of 14 Dec, M-2): he may have changed his number or it was mistyped,
        // so the card says it cannot tell, never "none yet" while his invoices may be there.
        if (invoices.isEmpty() && byName.isNotEmpty() && chosen.size == 1)
            return AnswerCard(Mood.CARE, label = label dot chosen.single().name,
                lines = listOf(c.getString(W.hudhud_invoice_phone_other)), open = ScreenId.INVOICES)
        val inv = invoices.firstOrNull()
            ?: return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_none_yet)), open = ScreenId.INVOICES)
        val lines = dao.invoiceItems(inv.id).filter { !it.isDeleted }
        val itemLines = lines.take(ITEM_LINES).map { i ->
            Format.isolate((Format.goods(i.itemName, i.quantity, i.unit).orEmpty() + " \u00D7 " + AnswerBook.money(i.rate)) dot
                i.batchNumber?.takeIf { it.isNotBlank() }?.let { c.getString(W.batch_label, it) })
        }
        // The invoice's own record beside its summary (15 Nov 2026, the catalog's invoice columns): the day it was written, the phone
        // printed for the customer, the extra charge with its own label, and the note. The charge and the note can hold sums, so
        // they are told with REPORTS like a cheque's note; the phone is a number, shown and never said.
        val full = dao.getInvoice(inv.id)
        val phoneText = full?.customerPhone?.takeIf { it.isNotBlank() }
        // Across modules there are no smart casts on public vals (lesson): copy to locals first.
        val chargeAmount: Double? = full?.additionalChargeAmount
        val chargeLabel: String? = full?.additionalChargeLabel
        val chargeLine = if (reports() && chargeAmount != null && chargeAmount != 0.0)
            line(chargeLabel?.takeIf { it.isNotBlank() } ?: c.getString(W.pdf_label_extra_charges),
                AnswerBook.money(chargeAmount)) else null
        val noteText = if (reports()) full?.note?.takeIf { it.isNotBlank() } else null
        return AnswerCard(Mood.CALM, label = label dot inv.customerName, figure = Format.ltr(inv.invoiceNumber),
            lines = listOf(
                line(c, W.hudhud_l_invoice_no, inv.invoiceNumber),
                line(c, W.date_label, Format.dateOnly(inv.invoiceDate)),
            ) + listOfNotNull(
                full?.let { line(c, W.hudhud_l_added, Format.dateOnly(it.createdAt)) },
                phoneText?.let { line(c.getString(W.hudhud_l_phone), Format.ltr(it)) },
                chargeLine,
                noteText?.let { line(c, W.hudhud_l_entry_note, it) }
            ) + (if (itemLines.isEmpty()) emptyList<String>() else listOf(c.getString(W.invoice_items_label)) + itemLines) +
                // What it comes to: the older ones under it had their total, the one asked for had none (R8b-23).
                line(c, W.hudhud_l_total, AnswerBook.money(inv.grandTotal)),
            rows = invoices.drop(1).take(TOP - 1).map { i ->
                Row(0, i.customerName, AnswerBook.money(i.grandTotal), listOf(i.invoiceNumber, Format.dateOnly(i.invoiceDate)).dotted(), open = ScreenId.INVOICES)
            },
            open = ScreenId.INVOICES,
            secrets = listOf(inv.invoiceNumber) + listOfNotNull(phoneText) + noteText?.let { HudhudNote.secretsIn(it) }.orEmpty())
    }

    /** One scheme's reward as the Schemes screen words it: a percent, free units or a fixed amount. */
    private fun rewardText(c: AnswerEnv, s: Scheme, reward: Double): String = when (s.rewardKind) {
        SchemeMath.PERCENT -> c.getString(W.scheme_reward_pct_value, Format.percent(reward))
        SchemeMath.UNITS -> c.getString(W.scheme_reward_units_value, Format.qty(reward, s.unit))
        else -> AnswerBook.money(reward)
    }

    /**
     * The company schemes in [schemes], running first and the soonest to end first: each one's name, its days and whether it
     * runs. How far it has got, its targets and rewards and what was claimed are money of the owner's and a manager's
     * (REPORTS), read by the Schemes screen's own rule ([SchemeMath], [KhataDao.schemePurchased]).
     */
    private suspend fun schemeAnswer(c: AnswerEnv, dao: KhataDao, schemes: List<Scheme>, label: String): AnswerCard {
        if (schemes.isEmpty()) {
            return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.schemes_empty)), open = ScreenId.SCHEMES)
        }
        val now = c.now()
        val ordered = schemes.sortedWith(compareBy({ it.endDate < now }, { it.endDate }))
        val money = reports()
        fun amountText(s: Scheme, v: Double) = if (s.measure == SchemeMath.BY_VALUE) AnswerBook.money(v) else Format.qty(v, s.unit)
        val shown = ordered.take(TOP)
        val progress = if (money) shown.associate { s ->
            s.id to SchemeMath.progress(s, dao.schemePurchased(s.measure == SchemeMath.BY_VALUE, s.startDate, s.endDate, s.partyId, s.company, s.unit))
        } else emptyMap<Long, SchemeMath.Progress>()
        fun statusOf(s: Scheme): String {
            val p = progress[s.id]
            return when {
                p != null -> when (SchemeMath.status(s, p, now)) {
                    SchemeMath.Status.RUNNING -> c.getString(W.scheme_status_running)
                    SchemeMath.Status.CLAIM_DUE -> c.getString(W.scheme_status_claim_due)
                    SchemeMath.Status.CLAIMED -> c.getString(W.scheme_status_claimed, s.claimedAmount?.let { a -> AnswerBook.money(a) } ?: "")
                    SchemeMath.Status.MISSED -> c.getString(W.scheme_status_missed)
                }
                now <= s.endDate -> c.getString(W.scheme_status_running)
                else -> ""
            }
        }
        fun period(s: Scheme) = c.getString(W.scheme_period, Format.dateOnly(s.startDate), Format.dateOnly(s.endDate))
        val first = shown.first()
        val running = ordered.count { now <= it.endDate }
        val detail = if (!money) emptyList<String>() else listOfNotNull(
            c.getString(W.scheme_slabs_title)
        ) + SchemeMath.slabs(first).map { slab -> Format.isolate(amountText(first, slab.target) + " \u2192 " + rewardText(c, first, slab.reward)) } +
            listOfNotNull(
                progress[first.id]?.let { p -> c.getString(W.scheme_bought, amountText(first, p.purchased)) },
                first.claimedAmount?.let { a ->
                    c.getString(W.scheme_status_claimed, AnswerBook.money(a) dot first.claimedAt?.let { d -> Format.dateOnly(d) })
                },
            )
        return AnswerCard(if (running > 0) Mood.CALM else Mood.CARE, label = label, figure = n(running),
            lines = listOfNotNull(
                Format.isolate(first.name),
                first.company?.trim()?.takeIf { it.isNotEmpty() }?.let { line(c, W.csv_col_company, it) },
                period(first),
                first.note?.trim()?.takeIf { it.isNotEmpty() }?.let { line(c, W.hudhud_l_entry_note, it) },
            ) + detail,
            rows = shown.map { s -> Row(0, s.name, statusOf(s), period(s), open = ScreenId.SCHEMES) },
            open = ScreenId.SCHEMES)
    }

    internal const val TOP = 5
    /** The lines of a paper told on its card: more are on its screen. */
    private const val ITEM_LINES = 8
    /** A shelf that lasts longer than this at the last 30 days' pace is told as "more than a year (estimate)", never a day count (S5.1). */
    private const val COVER_YEAR_DAYS = 365
    /** BC-877: how many of a shared name's newest invoices are opened to read their printed phone (each is one row read). */
    private const val SHARED_NAME_SCAN = 50
    /** Every product's sales in the span (the product asked for is found among them by its name). */
    private const val ALL_PRODUCTS = 100_000
    /** The newest audit rows read for a span's edits and deletes: far more than any shop writes in a day. */
}
