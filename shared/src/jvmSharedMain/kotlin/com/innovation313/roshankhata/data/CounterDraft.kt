package com.innovation313.roshankhata.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.NameSearch

/**
 * The ticket being rung up at the counter (POS Phase 1) — the one state
 * both counters draw, the phone's and the computer's. Everything the screen
 * types lands here as text; the figures are read through [Calc] the way
 * the phone's amount pad reads them (sums, Urdu digits), and the totals are
 * [SaleMath]'s, so what is shown is what [KhataDao.postSale] will write.
 *
 * Compose state, so a screen recomposes as the ticket changes; no Android,
 * no Swing — the same class on both.
 */
class CounterDraft {

    class Line(
        val productId: Long?,
        name: String,
        qty: String,
        unit: String?,
        rate: String,
        discount: String = "",
        val billItemId: Long? = null,
        /** What the shelf holds, where the book knows; null = unknown. In the product's own unit. */
        onHand: Double? = null,
        /** The product rung up (schema 36): its pack and its tax. Null for a line typed free. */
        product: Product? = null,
        /** The line's tax rate in percent, from its product; null = none of its own. */
        val taxRate: Double? = null,
        /** Whether the line's price already holds its tax (the book's setting when it was rung up). */
        val taxIncluded: Boolean = false,
        /** A weighed item off the scale's label: its own line, never added to by a scan. */
        val weighed: Boolean = false,
        /** The shelf's rate the label was read at ([ScaleCode.Line.shelf]); for a weighed line only. */
        labelShelf: Double? = null,
        /** The pieces' numbers ([Serials]) and the months of warranty that go with them (schema 47). */
        serials: String = "",
        warranty: String = product?.warrantyMonths?.takeIf { it > 0 }?.toString().orEmpty()
    ) {
        /** This line's own number while the app runs: a list key that never repeats (RK-218; an object's hash can). */
        val key: Long = keys.incrementAndGet()
        /** Set again by [relink] when a kept ticket comes back before the products are read. */
        var onHand: Double? by mutableStateOf(onHand)
            internal set
        var product: Product? by mutableStateOf(product)
            internal set
        /** Moves with the ticket's list price when a customer is chosen (8 Nov 2026, L106). */
        var labelShelf: Double? = labelShelf
            internal set
        var name by mutableStateOf(name)
        var qty by mutableStateOf(qty)
        var unit by mutableStateOf(unit)
        var rate by mutableStateOf(rate)
        var discount by mutableStateOf(discount)
        var serials by mutableStateOf(serials)
        /** Months, as typed; empty = none. */
        var warranty by mutableStateOf(warranty)
        val warrantyMonths: Int? get() = Digits.toLatin(warranty.trim()).toIntOrNull()?.takeIf { it in 1..MAX_WARRANTY }
        val warrantyUnreadable: Boolean get() = warranty.isNotBlank() && warrantyMonths == null && Digits.toLatin(warranty.trim()) != "0"
        /** More numbers than pieces. */
        val serialsOver: Boolean get() = serials.isNotBlank() && Serials.of(serials).size > baseQty + 1e-9

        val qtyValue: Double get() = Calc.evalAmount(qty) ?: 0.0
        /** The rate as typed; a rate of 0 is written "0" (a free item), never left empty. */
        val rateValue: Double get() = Calc.evalPad(rate) ?: 0.0
        /** Before any discount: what the line's quantity comes to at its rate. */
        val grossValue: Double get() = SaleMath.lineTotal(qtyValue, rateValue)
        /** In rupees, or "10%" of the line. */
        val discountValue: Double get() = Calc.evalDiscount(discount, grossValue) ?: 0.0
        val total: Double get() = SaleMath.lineTotal(qtyValue, rateValue, discountValue)

        /**
         * No rate, or a rate that is not a figure (21 Oct 2026): until then it
         * counted as 0 and the ticket posted with the goods given away — a
         * typed "1,250" or a forgotten rate on a typed item. Now the ticket
         * waits; a free item is written as 0.
         */
        val rateMissing: Boolean get() = Calc.evalPad(rate) == null
        val discountUnreadable: Boolean get() = discount.isNotBlank() && Calc.evalDiscount(discount, grossValue) == null

        /** The quantity in the product's own unit (a carton of 12 is 12). */
        val baseQty: Double get() = qtyValue * Units.factor(product, unit)

        /** More than the shelf holds, where the shelf is known (in the product's own unit). */
        val shortBy: Double? get() = onHand?.let { if (baseQty > it + 1e-9) baseQty - it else null }

        /** The product is also sold in a pack: the line can switch between its own unit and the pack. */
        val canSwitchUnit: Boolean get() = Units.hasPack(product)

        /** The other unit, for the switch's label. */
        val otherUnit: String? get() = product?.let { p -> if (Units.isPack(p, unit)) p.defaultUnit else p.packUnit }

        /**
         * Between the product's own unit and its pack (schema 36). The rate
         * follows: the pack's price (or the unit rate × the pack size), or
         * back to one unit's. The quantity stays as typed.
         */
        fun switchUnit(unitRate: Double, tier: String? = null) {
            val p = product ?: return
            if (!Units.hasPack(p)) return
            if (Units.isPack(p, unit)) {
                unit = p.defaultUnit
                rate = Calc.trim(unitRate)
            } else {
                unit = p.packUnit
                rate = Calc.trim(PriceTier.rateFor(p, p.packUnit, unitRate, tier))
            }
        }

        /** [soldAt]: the moment of the sale, which the warranty runs from. */
        fun toItem(soldAt: Long = System.currentTimeMillis()) = SaleItem(
            saleId = 0, productId = productId, itemName = name.trim(), quantity = qtyValue,
            unit = unit, rate = rateValue, discount = discountValue, billItemId = billItemId,
            taxRate = taxRate?.takeIf { it > 0.0 }, taxIncluded = if ((taxRate ?: 0.0) > 0.0) taxIncluded else null,
            serials = Serials.kept(serials), warrantyTill = warrantyMonths?.let { DayNumber.plusMonths(DayNumber.of(soldAt), it) }
        )

        private companion object { const val MAX_WARRANTY = 600 }
    }

    class Payment(method: String, amount: String, reference: String = "") {
        var method by mutableStateOf(method)
        var amount by mutableStateOf(amount)
        var reference by mutableStateOf(reference)
        val amountValue: Double get() = Calc.evalAmount(amount) ?: 0.0
        /** Something typed that is not a figure: it would have gone on the account unseen. */
        val unreadable: Boolean get() = amount.isNotBlank() && Calc.evalAmount(amount) == null
        fun toPayment() = SalePayment(
            saleId = 0, method = method, amount = amountValue, reference = reference.trim().ifBlank { null }
        )
    }

    var partyId by mutableStateOf<Long?>(null)
    var partyName by mutableStateOf<String?>(null)
    /**
     * When the customer will pay what goes to his account (24 Oct 2026, the
     * owner: a sale on account at the counter had no "kab dega?", which a
     * khata entry has). Null leaves his promised day as it is; once the
     * ticket is written it becomes Party.harvestPromise, as the entry's does.
     */
    var due by mutableStateOf<Long?>(null)
    val lines = mutableStateListOf<Line>()
    var discount by mutableStateOf("")
    var taxPercent by mutableStateOf("")
    var note by mutableStateOf("")
    val payments = mutableStateListOf<Payment>()
    var roundToWhole by mutableStateOf(false)
    /** The held ticket this draft came off, to drop once it is rung up. */
    var heldId by mutableStateOf<Long?>(null)

    // ---- Schema 47: the customer's price list, who sold it, and the job card whose bill this is ----

    /** The customer's own price list ([PriceTier]); null = the ordinary one. Set with the customer. */
    var tier by mutableStateOf<String?>(null)
        private set
    /** The worker signed in at this counter, where a commission is worked out: the seller until somebody says otherwise (25 Dec 2026). Set by the screen. */
    var sellerHere by mutableStateOf<Long?>(null)
    private var sellerPicked by mutableStateOf<Long?>(null)
    private var sellerSaid by mutableStateOf(false)
    /** The worker this sale is credited to ([Sale.soldBy]); null = nobody. */
    var soldBy: Long?
        get() = if (sellerSaid) sellerPicked else sellerHere
        set(id) { sellerPicked = id; sellerSaid = true }
    /** The job card this ticket bills ("J-000012"), and the advance already on the customer's account for it. */
    var jobNumber by mutableStateOf<String?>(null)
        private set
    private var advanceHeld by mutableStateOf(0.0)
    private var advanceOf by mutableStateOf<Long?>(null)
    /** Nothing once the bill goes to another customer: the money is on the account of the one who gave it (BC-3841). */
    val jobAdvance: Double get() = if (partyId != null && partyId == advanceOf) advanceHeld else 0.0
    /** The numbers sold before that the owner said yes to ([Serials.AlreadySold]), each asked for by itself (BC-3842). */
    var soldAgain by mutableStateOf<Set<String>>(emptySet())

    /** What the customer still hands over: what is owed on the ticket less the advance his account already holds for this job. */
    val toCollect: Double get() = if (jobAdvance > 0.0) LineMath.round((remaining - jobAdvance).coerceAtLeast(minOf(remaining, 0.0))) else remaining
    /** The book's setting (schema 36): products' prices already hold their tax. Read by the screen when it opens. */
    var pricesIncludeTax by mutableStateOf(false)

    /**
     * Loyalty (21 Oct 2026): the book's rule (null = off, read by the screen
     * when it opens), the chosen customer's points (read when they are
     * chosen), and how many this ticket spends. Spent points are a discount
     * on the ticket, said apart on the screen and the receipt.
     */
    var loyalty by mutableStateOf<LoyaltyRule?>(null)
    var pointsBalance by mutableStateOf(0.0)
    var pointsUsed by mutableStateOf(0.0)
    /**
     * The points this ticket really spends: those ticked, never more than the ticket now allows (8 Nov review L104:
     * 300 points ticked, an item taken off, and the sale was refused as "not saved"). Followed live as lines change.
     */
    val pointsSpent: Double get() = if (!hasParty || pointsUsed <= 0.0) 0.0 else minOf(pointsUsed, pointsMax)
    val pointsValue: Double get() = if (hasParty) loyalty?.value(pointsSpent) ?: 0.0 else 0.0

    val hasParty: Boolean get() = partyId != null
    /** A hold keeps the goods and the customer only: payments typed and a promised day would be dropped (8 Nov 2026, L111). */
    val holdLoses: Boolean get() = payments.any { it.amountValue > 0.0 } || due != null

    val isEmpty: Boolean get() = lines.isEmpty() && payments.isEmpty() && !hasParty

    /** The lines' own totals added up, before the ticket's discount: what "10%" off the ticket is a share of. */
    val linesTotal: Double get() = LineMath.round(lines.sumOf { it.total })

    /** The cashier's discount on the whole ticket, in rupees or "10%" of it (21 Oct 2026). */
    val handTyped: Double get() = Calc.evalDiscount(discount, linesTotal) ?: 0.0

    /** The ticket's tax %: "17" and "17%" alike (until 21 Oct "17%" meant 0.17%). */
    val taxValue: Double? get() = Calc.evalPercent(taxPercent)

    val totals: SaleMath.Totals
        get() = SaleMath.totals(
            lines.map { it.toItem() }, LineMath.round(handTyped + pointsValue),
            taxValue, roundToWhole
        )

    /** The discount the cashier gave, without the points: what the cashier's cap is measured on. */
    val handDiscount: Double get() = LineMath.round(totals.discount - pointsValue)

    /** The most points this ticket may spend: never more than its goods come to after the hand discount. */
    val pointsMax: Double
        get() {
            val rule = loyalty ?: return 0.0
            if (!hasParty) return 0.0
            val before = SaleMath.totals(lines.map { it.toItem() }, handTyped, taxValue, roundToWhole)
            return rule.maxSpend(pointsBalance, LineMath.round(before.subtotal - before.discount))
        }

    /** Spend the customer's points on this ticket (as many as it allows), or none. */
    fun usePoints(on: Boolean) { pointsUsed = if (on) pointsMax else 0.0 }

    /** What the customer handed over, as typed (cash may be more than the ticket: see [change]). */
    val paid: Double get() = SaleMath.paid(payments.map { it.toPayment() })

    /** What is still owed on the ticket after the payments typed so far; below zero, the change. */
    val remaining: Double get() = LineMath.round(totals.grandTotal - paid)

    /**
     * Cash handed back (21 Oct 2026): what was handed over beyond the ticket,
     * when cash covers it — 5,000 in notes for a 4,350 ticket is 650 change.
     * Until then a ticket paid with more than it came to could not be posted
     * at all ("Paid more than the total") while the screen showed the change.
     * Money paid by bank, cheque or online beyond the ticket is still refused:
     * there is no change to give from a transfer.
     */
    val change: Double
        get() {
            val over = LineMath.round(paid - totals.grandTotal)
            if (over <= Money.halfCoin) return 0.0
            val cash = LineMath.round(payments.filter { it.method == PaymentMethod.CASH }.sumOf { it.amountValue })
            return if (cash + Money.halfCoin >= over) over else 0.0
        }

    /** A ticket being posted right now: the buttons and keys wait, so one sale is never written twice. */
    var posting by mutableStateOf(false)

    /**
     * The first reason the ticket cannot be posted as it stands, or null: a
     * figure that is not a figure first (21 Oct 2026 — until then a rate,
     * discount, tax or payment that did not read counted as nothing), then
     * the sale's own checks on what will be written.
     */
    val problem: SaleMath.Problem?
        get() = when {
            lines.any { it.rateMissing } -> SaleMath.Problem.RATE_MISSING
            lines.any { it.discountUnreadable } || (discount.isNotBlank() && Calc.evalDiscount(discount, linesTotal) == null) -> SaleMath.Problem.UNREADABLE_DISCOUNT
            // Below nought too (BC-3063): "-17" was read and then charged as nothing, without a word.
            taxPercent.isNotBlank() && taxValue.let { it == null || it < 0.0 } -> SaleMath.Problem.BAD_TAX
            payments.any { it.unreadable } -> SaleMath.Problem.UNREADABLE_PAYMENT
            Serials.twice(lines.map { it.serials }) != null -> SaleMath.Problem.SERIAL_TWICE
            lines.any { it.serialsOver } -> SaleMath.Problem.SERIALS_OVER
            lines.any { it.warrantyUnreadable } -> SaleMath.Problem.BAD_WARRANTY
            else -> SaleMath.check(lines.map { it.toItem() }, toPayments(), totals.grandTotal, hasParty)
        }

    /**
     * The customer's account after this ticket, where it would pass the
     * credit limit the owner set (POS Phase 9): the limit and the balance it
     * would reach, or null when there is no limit or it is kept.
     */
    fun creditOver(balanceNow: Double?, creditLimit: Double?): Pair<Double, Double>? {
        if (!hasParty || balanceNow == null) return null
        val limit = CreditLimit.of(creditLimit) ?: return null
        val after = LineMath.round(balanceNow + remaining)
        // Past the limit by more than half a coin: CreditLimit's one rule (D28), the party list's and the cards'.
        return if (CreditLimit.isOver(after, limit)) limit to after else null
    }

    /** The ticket's lines that would sell more than the shelf holds. */
    val short: List<Line> get() = lines.filter { it.shortBy != null }

    fun setParty(id: Long?, name: String?, tier: String? = null) {
        if (id != partyId) { pointsUsed = 0.0; pointsBalance = 0.0; due = null }
        val before = lines.map { it to listRate(it) }
        partyId = id
        partyName = name
        this.tier = if (id == null) null else PriceTier.of(tier)
        // Lines still at the old list price follow the ticket to its new one (the cash price for a
        // walk-in, the credit price on an account): a customer chosen after the scanning is the
        // usual order at a counter, and a line left at the walk-in price would read as repriced.
        for ((l, old) in before) {
            if (old != null && kotlin.math.abs(l.rateValue - old) <= Money.halfCoin) listRate(l)?.let { new ->
                l.rate = Calc.trim(new)
                // A weighed line's label shelf follows its list price, or the re-price reads as a manual price change.
                if (l.weighed && l.labelShelf != null) l.labelShelf = new
            }
        }
    }

    /** The price the counter rings [line] up at, in its unit; null for an item typed in by hand. */
    fun listRate(line: Line): Double? = line.product?.let { p -> PriceTier.rateFor(p, line.unit, unitRate(p), tier) }

    /**
     * Lines whose price is not the product's own (21 Oct 2026): changed on the
     * ticket, or an item typed in by hand. Until then anyone at the counter
     * could sell a 3,500 bag for 0 with nothing written down; now these need
     * the price permission (or a manager's PIN), and each is logged. A weighed
     * line's price comes off the scale's label: it is a price change only when
     * its money is not the shelf's for its weight, beyond half a gram's worth
     * (22 Oct 2026, the review: a price label typed by hand sold any item for
     * Rs 0.10, with no permission asked and nothing logged).
     */
    val repriced: List<Line>
        get() = lines.filter { l ->
            if (l.weighed) {
                val shelf = l.labelShelf ?: listRate(l) ?: return@filter true
                kotlin.math.abs(l.qtyValue * (l.rateValue - shelf)) > shelf * 0.0005 + 0.01
            } else {
                listRate(l)?.let { kotlin.math.abs(l.rateValue - it) > Money.halfCoin } ?: true
            }
        }

    /** What the repriced lines were and became, for the audit log. */
    fun repricedDetail(): String = repriced.joinToString("; ") { l ->
        l.name.trim() + ": " + (listRate(l)?.let { Calc.trim(it) } ?: "-") + " > " + Calc.trim(l.rateValue)
    }

    /** The goods at their rates before any discount: what the cashier's discount cap is measured on. */
    val grossTotal: Double get() = LineMath.round(lines.sumOf { it.grossValue })

    /** Every discount the cashier gave on this ticket, the lines' and the ticket's (not the points). */
    val allDiscounts: Double get() = LineMath.round(handDiscount + lines.sumOf { it.discountValue })

    /**
     * A product rung up. The same product again adds one to its line rather
     * than opening a second — a scanner beeps once per pack. The rate is the
     * product's counter price (cash) or its credit price when the ticket is
     * on an account and one is set; the owner may change it on the line.
     */
    fun add(product: Product, onHand: Double? = null, qty: Double = 1.0): Line {
        // Only onto a line in the product's own unit (21 Oct 2026): one more bottle scanned onto a
        // line switched to cartons made it a whole carton more, and a weighed line a kilo more.
        lines.firstOrNull { it.productId == product.id && !it.weighed && it.unit == product.defaultUnit }?.let {
            it.qty = Calc.trim(it.qtyValue + qty)
            return it
        }
        val rate = unitRate(product)
        val line = Line(
            product.id, product.name, Calc.trim(qty), product.defaultUnit, if (rate == 0.0) "" else Calc.trim(rate), onHand = onHand,
            product = product, taxRate = product.taxRate, taxIncluded = pricesIncludeTax
        )
        lines += line
        return line
    }

    /**
     * A weighed item from the scale's label ([ScaleCode]): always a line of
     * its own — two bags of tomatoes are two lines, each its own weight.
     */
    fun addWeighed(w: ScaleCode.Line, onHand: Double? = null): Line {
        val line = Line(
            w.product.id, w.product.name, Calc.trim(w.quantity), w.product.defaultUnit, Calc.trim(w.rate), onHand = onHand,
            product = w.product, taxRate = w.product.taxRate, taxIncluded = pricesIncludeTax, weighed = true, labelShelf = w.shelf
        )
        lines += line
        return line
    }

    /** One of [product]'s own unit at this ticket's price: the counter price, or the credit price on an account. */
    fun unitRate(product: Product): Double = priceOf(product, hasParty, tier) ?: 0.0

    /** A line typed free, for a thing not in the products list. */
    fun addFree(name: String, unit: String? = null): Line {
        val line = Line(null, name.trim(), "1", unit, "")
        lines += line
        return line
    }

    fun remove(line: Line) { lines.remove(line) }

    fun addPayment(method: String = PaymentMethod.CASH, amount: Double? = null): Payment {
        val p = Payment(method, amount?.let { Calc.trim(it) } ?: "")
        payments += p
        return p
    }

    /** One cash payment for whatever is still owed. */
    fun payRestInCash() {
        val rest = toCollect
        if (rest <= 0.0) return
        payments.firstOrNull { it.method == PaymentMethod.CASH && it.amountValue == 0.0 }
            ?.let { it.amount = Calc.trim(rest); return }
        addPayment(PaymentMethod.CASH, rest)
    }

    fun removePayment(p: Payment) { payments.remove(p) }

    fun clear() {
        partyId = null; partyName = null; due = null
        lines.clear(); payments.clear()
        discount = ""; taxPercent = ""; note = ""; heldId = null
        pointsUsed = 0.0; pointsBalance = 0.0
        tier = null; sellerPicked = null; sellerSaid = false; jobNumber = null; advanceHeld = 0.0; advanceOf = null; soldAgain = emptySet()
    }

    /**
     * The ticket as it stands, taken once on the screen's own thread before
     * anything is written (22 Oct 2026, the review: posting read the lines,
     * then the money a moment later, so an item scanned for the next customer
     * in between made the first one's ticket "overpaid", or was paid by him).
     * [notes] are audit rows written with the sale, in its transaction.
     */
    fun snapshot(createdBy: String? = Access.userName, now: Long = System.currentTimeMillis(), notes: List<AuditLog> = emptyList()): Counter.Ticket =
        Counter.Ticket(
            sale = toSale(createdBy, now), items = lines.map { it.toItem(now) }, payments = toPayments(), roundToWhole = roundToWhole,
            pointsUsed = pointsSpent, heldId = heldId, lines = lines.toList(), notes = notes, now = now,
            due = due?.takeIf { hasParty && toCollect > Money.halfCoin }, soldAgain = soldAgain
        )

    /**
     * The ticket as typed, flat, for the phone's [com.innovation313.roshankhata.screens.DraftKeep] (RK-087: a half-rung
     * ticket was gone when Android ended the app behind the scanner). A mark, fifteen fields of the ticket, how many lines,
     * then the lines and the payments. Not the ticket that is posted: that is [snapshot] with its cashier and time.
     */
    fun snapshot(): List<String> = buildList {
        add(KEPT)
        add(partyId?.toString().orEmpty()); add(partyName.orEmpty()); add(due?.toString().orEmpty())
        add(discount); add(taxPercent); add(note); add(roundToWhole.toString())
        add(heldId?.toString().orEmpty()); add(pointsUsed.toString())
        add(tier.orEmpty()); add(if (sellerSaid) sellerPicked?.toString().orEmpty() else UNSAID); add(jobNumber.orEmpty()); add(advanceHeld.toString()); add(advanceOf?.toString().orEmpty()); add(lines.size.toString())
        for (l in lines) {
            add(l.productId?.toString().orEmpty()); add(l.name); add(l.qty); add(l.unit.orEmpty()); add(l.rate); add(l.discount)
            add(l.billItemId?.toString().orEmpty()); add(l.taxRate?.toString().orEmpty()); add(l.taxIncluded.toString())
            add(l.weighed.toString()); add(l.labelShelf?.toString().orEmpty())
            add(l.serials); add(l.warranty)
        }
        for (p in payments) { add(p.method); add(p.amount); add(p.reference) }
    }

    /**
     * Puts [saved] back on the till; false, with the till left as it was, when it is not a kept ticket or holds nothing.
     * The products are found by [relink], here or once the screen has read them.
     */
    fun restore(saved: List<String>): Boolean {
        if (saved.firstOrNull() == KEPT_BEFORE) return keptBefore(saved)?.let { restore(it) } ?: false
        if (saved.size < KEPT_HEAD || saved[0] != KEPT) return false
        val n = saved[KEPT_HEAD - 1].toIntOrNull()?.takeIf { it in 0..(saved.size - KEPT_HEAD) / KEPT_LINE } ?: return false
        val rest = saved.drop(KEPT_HEAD)
        val paid = rest.drop(n * KEPT_LINE)
        if (paid.size % KEPT_PAYMENT != 0) return false
        if (n == 0 && paid.isEmpty() && saved[1].isEmpty()) return false
        clear()
        partyId = saved[1].toLongOrNull()
        partyName = saved[2].ifEmpty { null }
        due = saved[3].toLongOrNull()
        discount = saved[4]; taxPercent = saved[5]; note = saved[6]
        roundToWhole = saved[7].toBoolean()
        heldId = saved[8].toLongOrNull()
        pointsUsed = saved[9].toDoubleOrNull() ?: 0.0
        tier = PriceTier.of(saved[10]); if (saved[11] != UNSAID) soldBy = saved[11].toLongOrNull()
        jobNumber = saved[12].ifEmpty { null }; advanceHeld = saved[13].toDoubleOrNull() ?: 0.0; advanceOf = saved[14].toLongOrNull()
        rest.take(n * KEPT_LINE).chunked(KEPT_LINE).forEach { f ->
            lines += Line(
                f[0].toLongOrNull(), f[1], f[2], f[3].ifEmpty { null }, f[4], f[5], f[6].toLongOrNull(),
                taxRate = f[7].toDoubleOrNull(), taxIncluded = f[8].toBoolean(), weighed = f[9].toBoolean(), labelShelf = f[10].toDoubleOrNull(),
                serials = f[11], warranty = f[12]
            )
        }
        paid.chunked(KEPT_PAYMENT).forEach { f -> payments += Payment(f[0], f[1], f[2]) }
        return true
    }

    /**
     * Gives the lines of a kept ticket their products and shelf again. Without its product a line has no list price, so
     * it would read as priced by hand and ask for the price permission. A line that has its product is left alone.
     */
    fun relink(products: List<Product>, onHand: Map<Long, Double?>) {
        for (l in lines) {
            val id = l.productId ?: continue
            if (l.product != null) continue
            l.product = products.firstOrNull { it.id == id } ?: continue
            if (l.onHand == null) l.onHand = onHand[id]
        }
    }

    /** After a ticket is posted: cleared, but for the lines rung up while it was being written — the next customer's. */
    fun clearAfter(posted: Counter.Ticket) {
        val next = lines.filter { l -> posted.lines.none { it === l } }
        clear()
        lines += next
    }

    /** A held ticket back on the counter. */
    fun load(held: SaleWithLines, onHandOf: (Long) -> Double? = { null }, productOf: (Long) -> Product? = { null }, keepBatch: Boolean = true,
             /** The customer's price list, and a job card's advance as the khata has it (schema 47). */
             tier: String? = null, jobAdvance: Double = 0.0) {
        clear()
        this.tier = if (held.sale.partyId == null) null else PriceTier.of(tier)
        soldBy = held.sale.soldBy
        if (held.sale.jobState != null) { jobNumber = held.sale.saleNumber; advanceHeld = jobAdvance; advanceOf = held.sale.partyId }
        heldId = held.sale.id
        partyId = held.sale.partyId
        partyName = held.sale.customerName
        // A bill made from a job card says which job, in place of the card's own private note.
        note = if (held.sale.jobState != null) listOfNotNull(held.sale.saleNumber, held.sale.jobItem).joinToString(" · ") else held.sale.note.orEmpty()
        if (held.sale.discountAmount > 0.0) discount = Calc.trim(held.sale.discountAmount)
        held.sale.taxPercent?.let { taxPercent = Calc.trim(it) }
        // A finished ticket says whether it was rounded; the switch stood as the last ticket left it (BC-3062). A held one keeps no
        // round-off, so there the shop's switch stays.
        if (held.sale.status != SaleStatus.HELD) {
            if (held.sale.roundOff != 0.0) roundToWhole = true
            else if (held.sale.grandTotal % 1.0 != 0.0) roundToWhole = false
        }
        for (i in held.items) {
            val product = i.productId?.let(productOf)
            lines += Line(
                i.productId, i.itemName, Calc.trim(i.quantity), i.unit,
                // A job card may leave a price open: its bill asks for it, never gives the work away (schema 47).
                if (held.sale.jobState != null && i.rate == 0.0) "" else Calc.trim(i.rate),
                if (i.discount > 0.0) Calc.trim(i.discount) else "", if (keepBatch) i.billItemId else null,
                onHand = i.productId?.let(onHandOf), product = product,
                taxRate = i.taxRate, taxIncluded = i.taxIncluded == true, weighed = fromScale(i, product), serials = i.serials.orEmpty(),
                // The months the line was given, not the product's usual ones (BC-3840): typed for this piece, or taken off it.
                warranty = i.warrantyTill?.let { DayNumber.monthsTo(DayNumber.of(held.sale.timestamp), it) }?.toString().orEmpty()
            )
        }
    }

    /**
     * A voided ticket's goods back on the counter to be corrected and rung up again (3 Nov 2026, "Sale theek
     * karein": a cashier's 3 bags that were 5 meant voiding and typing every line again). The same customer,
     * lines, discount, tax and note as [load] brings a held ticket back, but it is a new ticket: no held id (the
     * voided one is not dropped, it stays in the book as voided with its reason) and no payments — what was paid
     * went back with the void, and the money is taken again on the corrected ticket.
     */
    fun reRing(
        voided: SaleWithLines, onHandOf: (Long) -> Double? = { null }, productOf: (Long) -> Product? = { null },
        pointsSpent: Double = 0.0, tier: String? = null
    ) {
        // No batch kept (8 Nov review L107): the voided lines pointed at the batches they came from, so 3 changed to 5
        // took 5 from a batch with 3 and left it at -2. The soonest-expiring batch is chosen again when it is posted.
        load(voided, onHandOf, productOf, keepBatch = false, tier = tier)
        heldId = null
        // The ticket's discount held the loyalty points' money; the void gave the points back, so only the hand
        // discount returns (else the points were spent twice over, 8 Nov review M62).
        val rule = loyalty
        if (pointsSpent > 0.0 && rule != null) {
            val hand = LineMath.round(voided.sale.discountAmount - rule.value(pointsSpent))
            discount = if (hand > 0.0) Calc.trim(hand) else ""
        }
    }

    /**
     * An exchange begins (3 Nov 2026, the competitor study): goods came back on [ret], and the new goods are rung up
     * on this empty ticket for the same customer. A cash refund is not handed over and taken back: it stays in the
     * drawer as this ticket's first cash payment, its reference the return's number (the receipt says it), so the
     * cashier collects only the difference — or hands back as change what the new goods leave over. A refund kept on
     * the customer's account needs nothing: the khata nets the return and the sale. Two documents still, each written
     * and reversed by its own rules; nothing new is posted until the sale is completed.
     */
    fun startExchange(ret: SaleReturn, tier: String? = null) {
        clear()
        if (ret.partyId != null) setParty(ret.partyId, ret.customerName, tier)
        if (ret.refundMethod == PaymentMethod.CASH && ret.refundAmount > 0.0)
            addPayment(PaymentMethod.CASH, ret.refundAmount).reference = ret.returnNumber
    }

    /** The document [KhataDao.postSale] is given; its figures are recomputed there. */
    fun toSale(createdBy: String? = Access.userName, timestamp: Long = System.currentTimeMillis()) = Sale(
        partyId = partyId, customerName = partyName?.trim()?.ifBlank { null },
        // The points spent are part of the ticket's discount (postSale checks them against the customer's points).
        timestamp = timestamp, subtotal = totals.subtotal, discountAmount = LineMath.round(handTyped + pointsValue),
        taxPercent = taxValue?.takeIf { it > 0.0 }, taxAmount = totals.tax, soldBy = soldBy,
        roundOff = totals.roundOff, grandTotal = totals.grandTotal, paidTotal = SaleMath.paid(toPayments()),
        note = note.trim().ifBlank { null }, createdBy = createdBy
    )

    fun toItems(): List<SaleItem> = lines.map { it.toItem() }
    /**
     * The payments as the sale keeps them: the change comes off the cash,
     * the last cash payment first, so the book holds what stayed in the
     * drawer (5,000 handed over, 650 back: 4,350 cash).
     */
    fun toPayments(): List<SalePayment> {
        val list = payments.map { it.toPayment() }.filter { it.amount > 0.0 }.toMutableList()
        var give = change
        for (i in list.indices.reversed()) {
            if (give <= Money.halfCoin) break
            val p = list[i]
            if (p.method != PaymentMethod.CASH) continue
            val take = minOf(p.amount, give)
            list[i] = p.copy(amount = LineMath.round(p.amount - take))
            give = LineMath.round(give - take)
        }
        return list.filter { it.amount > 0.0 }
    }

    companion object {
        private val keys = java.util.concurrent.atomic.AtomicLong()

        /** The first field of a kept ticket ([snapshot]), and the sizes of its parts. */
        private const val KEPT = "counter2"

        /** A ticket kept by the version before schema 47: eleven fields a line and none of the customer's list, the seller or a job. */
        private const val KEPT_BEFORE = "counter1"
        private fun keptBefore(saved: List<String>): List<String>? {
            if (saved.size < 11) return null
            val n = saved[10].toIntOrNull()?.takeIf { it in 0..(saved.size - 11) / 11 } ?: return null
            val lines = saved.drop(11).take(n * 11).chunked(11).flatMap { it + listOf("", "") }
            return listOf(KEPT) + saved.subList(1, 10) + listOf("", UNSAID, "", "0.0", "", saved[10]) + lines + saved.drop(11 + n * 11)
        }
        private const val KEPT_HEAD = 16
        /** Nobody said who sold it: the worker signed in, whoever that is ([sellerHere]). */
        private const val UNSAID = "?"
        private const val KEPT_LINE = 13
        private const val KEPT_PAYMENT = 3

        /**
         * The one price rule of the counter (RK-218): the counter price, or the credit price on an account, each standing
         * in for the other; null when the product has neither. The search list, the item grid and the ticket all read it.
         */
        fun priceOf(product: Product, onAccount: Boolean, tier: String? = null): Double? =
            // A wholesale or dealer customer's own price, cash or on account; none set for this product, the ordinary rule (schema 47).
            PriceTier.own(product, tier) ?: if (onAccount) product.creditPrice ?: product.salePrice else product.salePrice ?: product.creditPrice

        /**
         * The product whose own barcode [code] is, by the counter's one rule (BC-3062): digits read the same from any keyboard, and a
         * 12-digit code (UPC) is the 13-digit one without its leading nought. The phone's camera compared the text as stored, so a
         * product saved with Persian digits was found by typing and "unknown" by camera. Never a name that happens to hold the digits.
         */
        fun byCode(products: List<Product>, code: String): Product? {
            val want = barcode(code).ifEmpty { return null }
            return products.firstOrNull { p -> p.barcode?.let { barcode(it) } == want }
        }

        private fun barcode(code: String): String =
            Digits.toLatin(code.trim()).let { if (it.length == 12 && it.all { c -> c in '0'..'9' }) "0$it" else it }

        /**
         * Whether [i], a line kept without the scale's own mark, came off its label: [product] is known to the scale (a code of five
         * digits at most) and the weight is no whole number. Read back as an ordinary line, one more tap on the product joined it and
         * sold a kilo more, and a price label's rate asked for the price permission (BC-3062).
         */
        private fun fromScale(i: SaleItem, product: Product?): Boolean =
            i.quantity % 1.0 != 0.0 && product != null && i.unit == product.defaultUnit &&
                product.barcode?.let { Digits.toLatin(it.trim()) }?.let { it.length in 1..5 && it.all { c -> c in '0'..'9' } } == true

        /**
         * The products that answer a counter search: an exact barcode first,
         * then names and companies by the app's one search rule. At most
         * [limit], for a list that fits beside the ticket.
         */
        fun search(products: List<Product>, query: String, limit: Int = 12): List<Product> {
            val q = query.trim()
            if (q.isEmpty()) return products.take(limit)
            // In 0-9 both ways (3 Nov 2026 audit, M46): a scanner typing through a Persian keyboard sends ۶۲۹…, and a
            // barcode saved that way never matched one scanned on another layout.
            val code = Digits.toLatin(q)
            products.firstOrNull { it.barcode != null && Digits.toLatin(it.barcode) == code }?.let { return listOf(it) }
            val typed = q.lowercase()
            return products.filter {
                // The label's technical / generic name too (31 Oct 2026): a pharmacy finds "Panadol" by "paracetamol",
                // an agri shop a spray by its active ingredient.
                NameSearch.matches(it.name, null, typed) || (it.company?.let { c -> NameSearch.matches(c, null, typed) } ?: false) ||
                    (it.technicalName?.let { t -> NameSearch.matches(t, null, typed) } ?: false)
            }.take(limit)
        }
    }
}

/**
 * The counter's database work, shared by both screens: what a ticket needs
 * read before it is rung up, and the one call that rings it up.
 */
object Counter {

    /** Every live product's stock on hand, by id (null where the units disagree). */
    suspend fun onHand(dao: KhataDao): Map<Long, Double?> =
        Stock.of(dao).associate { it.productId to it.onHand }

    /**
     * The cost a line's profit is measured against, per one of the line's
     * [unit]: the product's own cost, else its weighted average purchase
     * cost, else its last purchase rate ([Cost]) — times the pack size for a pack.
     */
    suspend fun costOf(dao: KhataDao, product: Product?, unit: String? = product?.defaultUnit): Double? =
        // One rule (Cost.forUnit, B11): a pack is the rate times its size, a unit that does not convert has no
        // cost (it was read as factor 1: a bag's cost taken as a kilo's).
        Cost.forUnit(product, unit, Cost.perUnit(dao, product))

    /** A line the shelf cannot sell: only expired stock is left of [item] ([fresh] may still go, in its unit). */
    class ExpiredStock(val item: String, val fresh: Double) : IllegalArgumentException("sale refused: expired stock of $item")

    /**
     * A line the shelf cannot cover while the book refuses to go below zero
     * ([BookSettings.BLOCK_NEGATIVE_STOCK], 29 Oct 2026): [onHand] is what the
     * book holds of [item] in the product's own unit, before this ticket.
     * Off (the default), the counter only warns ([CounterDraft.Line.shortBy]).
     */
    class ShortStock(val item: String, val onHand: Double) : IllegalArgumentException("sale refused: only $onHand of $item in stock")

    /**
     * Ring the draft up: cost rates filled in per line, each product line's
     * batches chosen first-expiry-first-out ([Fefo]) and an expired batch
     * never sold, the sale posted in one transaction, the held ticket it came
     * off dropped. Returns the sale's id. Throws [ExpiredStock] for a line
     * only expired stock could fill, and IllegalArgumentException with the
     * problem's name if the ticket fails its checks — the screen should have
     * shown [CounterDraft.problem] before offering the button.
     *
     * The ticket carries who rang it up — the signed-in name, the owner as
     * null — so the sales report's cashier rows, the audit and a cashier's
     * shift ([ShiftMath]) all read the same person (until 21 Oct 2026 this
     * default was null and every ticket read as the owner's).
     */
    suspend fun post(dao: KhataDao, draft: CounterDraft, createdBy: String? = Access.userName, now: Long = System.currentTimeMillis()): Long =
        post(dao, draft.snapshot(createdBy, now))

    /** One ticket as the screen took it ([CounterDraft.snapshot]): everything below reads only this. */
    class Ticket(
        val sale: Sale,
        val items: List<SaleItem>,
        val payments: List<SalePayment>,
        val roundToWhole: Boolean,
        val pointsUsed: Double,
        val heldId: Long?,
        val lines: List<CounterDraft.Line>,
        val notes: List<AuditLog> = emptyList(),
        val now: Long = System.currentTimeMillis(),
        /** The customer's promised day for what went to his account ([CounterDraft.due]); null changes nothing. */
        val due: Long? = null,
        /** The numbers sold before that the owner said yes to ([CounterDraft.soldAgain]). */
        val soldAgain: Set<String> = emptySet()
    )

    /** [post] for a ticket already taken from its draft. */
    suspend fun post(dao: KhataDao, ticket: Ticket): Long {
        val now = ticket.now
        val products = dao.productsOnce().associateBy { it.id }
        val today = Fefo.today(now)
        val items = ArrayList<SaleItem>()
        val takes = ArrayList<List<Fefo.Take>?>()
        // Each product's batches as this ticket leaves them (22 Oct 2026, the review): two lines of one product
        // (a carton and loose bottles, two scale labels) were each given the whole of the same batch, so it
        // went below nothing and an expired batch behind it was never refused.
        val lotsOf = HashMap<Long, MutableList<Fefo.Lot>>()
        // The whole book's stock is read once for the ticket, not once per product (23 Oct 2026, the review:
        // a five-product ticket ran Stock.of five times before it was written). Nothing is written between,
        // so every product's shelf is the figure the per-product read gave; a failed read falls back to it.
        val shelf: Map<Long, Double?>? =
            if (ticket.items.any { it.productId != null }) runCatching { onHand(dao) }.getOrNull() else null
        // The stock rule (29 Oct 2026): with BLOCK_NEGATIVE_STOCK on, a ticket that would take a product below
        // zero is refused here, in the one place every counter posts through — the screen's warning
        // (Line.shortBy) is advice, this is the book's word. The shelf is summed across the ticket's lines of
        // one product (a carton and loose bottles), in the product's own unit; a product whose stock the book
        // cannot state (mixed units, no shelf read) is never refused on a figure nobody has.
        val refuseShort = BookSettings.isOn(dao.settingValue(BookSettings.BLOCK_NEGATIVE_STOCK))
        val taken = HashMap<Long, Double>()
        val untagged = HashMap<Long, Double>()
        for (item in ticket.items) {
            val p = item.productId?.let { products[it] }
            items += item.copy(costRate = p?.let { costOf(dao, it, item.unit) })
            if (p == null) { takes += null; continue }
            if (refuseShort) {
                val have = shelf?.get(p.id)
                val f = Units.factor(p, item.unit)
                if (have != null && !f.isNaN()) {
                    val sold = (taken[p.id] ?: 0.0) + item.quantity * f
                    taken[p.id] = sold
                    if (sold > have + 1e-9) throw ShortStock(item.itemName, have)
                }
            }
            // Work has no shelf and no batch (schema 47).
            if (p.isService) { takes += null; continue }
            val lots = lotsOf.getOrPut(p.id) { Fefo.lots(dao, p, shelf).toMutableList() }
            val factor = Units.factor(p, item.unit)
            if (item.billItemId != null) {
                // A batch chosen already (a held ticket): never an expired one.
                val at = lots.indexOfFirst { it.billItemId == item.billItemId }
                if (at >= 0 && lots[at].expired(today)) throw ExpiredStock(item.itemName, 0.0)
                if (at >= 0 && !factor.isNaN()) lots[at] = lots[at].copy(left = lots[at].left - item.quantity * factor)
                takes += null
                continue
            }
            val untaggedNow = untagged.getOrPut(p.id) {
                val have = shelf?.get(p.id)
                if (have == null) 0.0 else (have - lots.sumOf { it.left.coerceAtLeast(0.0) }).coerceAtLeast(0.0)
            }
            when (val a = Fefo.allocate(lots, item.quantity, factor, today, untaggedNow)) {
                is Fefo.Allocation.ExpiredOnly -> throw ExpiredStock(item.itemName, a.fresh)
                is Fefo.Allocation.Ok -> {
                    takes += a.takes
                    for (t in a.takes) {
                        if (t.billItemId == null && !factor.isNaN()) untagged[p.id] = ((untagged[p.id] ?: 0.0) - t.qty * factor).coerceAtLeast(0.0)
                        val at = lots.indexOfFirst { it.billItemId == t.billItemId }
                        if (t.billItemId != null && at >= 0) lots[at] = lots[at].copy(left = lots[at].left - t.qty * factor)
                    }
                }
            }
        }
        // The held ticket comes off the hook in the sale's own transaction, and its audit notes go with it.
        val id = dao.postSale(ticket.sale, items, ticket.payments, ticket.roundToWhole, takes,
            pointsUsed = ticket.pointsUsed, heldId = ticket.heldId, notes = ticket.notes, soldAgain = ticket.soldAgain)
        // The promised day goes on the customer as a khata entry's does (Party.harvestPromise). It is not money,
        // and the sale is already written: a failure here must never read as "not posted" (the cashier would
        // ring the same goods up again), so it is passed over.
        val partyId = ticket.sale.partyId
        if (ticket.due != null && partyId != null) runCatching { dao.promiseDay(partyId, ticket.due) }
        return id
    }

    /**
     * Park the draft; returns the held row's id. A screen takes the ticket
     * itself on its own thread ([holdTicket]) and clears with
     * [CounterDraft.clearAfter], so a line scanned while it is written stays.
     */
    suspend fun hold(dao: KhataDao, draft: CounterDraft, createdBy: String? = Access.userName): Long =
        hold(dao, holdTicket(draft, createdBy))

    /**
     * The ticket to park, taken from the draft at once (23 Oct 2026, the
     * review: Hold read the live draft on the IO thread and the screen then
     * wiped it, so a line rung up meanwhile was lost). Points are spent when
     * the ticket is paid, not while it waits, so they are switched off first.
     */
    fun holdTicket(draft: CounterDraft, createdBy: String? = Access.userName): Ticket {
        draft.usePoints(false)
        return draft.snapshot(createdBy)
    }

    /** Park a ticket already taken; the held ticket it was resumed from comes off in the same transaction. */
    suspend fun hold(dao: KhataDao, ticket: Ticket): Long = dao.holdSale(ticket.sale, ticket.items, ticket.heldId)
}
