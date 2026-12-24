package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.Words
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.flow.first

/**
 * The shop's daily work, said at its own time (31 Oct 2026, the owner: "koi automation rakh ke hum behtar
 * tareeqe se manage karein"). The bell and the daily sweep only said THAT something was due; these six
 * say what to do next and open the place to do it (the cheque reminders since 14 Nov 2026):
 *
 *  - [Kind.COLLECT] in the morning: who to remind today, by Follow-up's own rule ([FollowUpRank]), with the
 *    total; a tap opens Follow-up and starts its one-by-one WhatsApp queue.
 *  - [Kind.CHEQUES] in the morning: the cheques to bank and to pay whose day is today, and any past it
 *    ([ChequesDue], the bell's own rule), with each direction's sum; a tap opens Cheques.
 *  - [Kind.DAY_END] at closing: today's sales and payments and what the drawer should hold
 *    ([DayCloseMath.drawerByTheBooks]); a tap opens the cashbook's Close the day.
 *  - [Kind.REORDER]: products at or under their low level that no open order already carries, each with a
 *    quantity for the next 30 days and the supplier it came from last ([reorder]); a tap opens a ready draft.
 *  - [Kind.MONTH] on the 1st: last month's Khata Report figures; a tap opens that month's report to share.
 *  - [Kind.EXPIRY]: the batch closest to expiring, by name, with what is left and its day ([Fefo.expiring]).
 *
 * The rule the owner was given, and the one these keep: they TELL. None sends a message or writes a row on its
 * own — a background write on two synced devices would make every draft twice, and a WhatsApp message needs
 * the paid Cloud API, which was decided against (29 Oct 2026). Each is a switch with an hour, per device
 * ([Settings]); each says itself at most once a day (the month's once a month), at or after its hour.
 */
object Automations {

    enum class Kind(val key: String, val defaultHour: Int, val word: String) {
        COLLECT("collect", 9, W.auto_collect_name),
        // Second, so the list reads in the order of a morning's work. Said-marks are keyed by [key], so putting a
        // kind in the middle moves nothing that was stored; only the runtime notification id (6001 + ordinal) shifts.
        CHEQUES("cheques", 9, W.auto_cheques_name),
        REORDER("reorder", 10, W.auto_reorder_name),
        EXPIRY("expiry", 10, W.auto_expiry_name),
        MONTH("month", 9, W.auto_month_name),
        DAY_END("dayend", 21, W.auto_dayend_name);

        /** Monthly, not daily: said on the first day it may be, once in a calendar month. */
        val monthly: Boolean get() = this == MONTH
    }

    /** Where each platform keeps the switches, the hours and when each was last said (per device). */
    interface Settings {
        fun isOn(kind: Kind): Boolean
        fun hour(kind: Kind): Int
        /** [stamp] of the last time [kind] was said, or null. */
        fun lastSaid(kind: Kind): Long?
        fun setSaid(kind: Kind, stamp: Long)
        /** App Lock is on (H3-07, the owner's yes 22 Dec 2026): a notice gives counts, never a name or an amount. */
        val countsOnly: Boolean get() = false
    }

    /** The day (or, for [Kind.MONTH], the month) a saying belongs to: what "once" is counted by. */
    fun stamp(kind: Kind, now: Long, tz: TimeZone = TimeZone.getDefault()): Long {
        if (!kind.monthly) return DayMath.dayNumber(now, tz)
        val c = Calendar.getInstance(tz).apply { timeInMillis = now }
        return c.get(Calendar.YEAR) * 12L + c.get(Calendar.MONTH)
    }

    /**
     * Whether [kind] should be said now: switched on, its hour reached today, not past its last hour
     * ([lastHour]), and not said yet in this day (month). A phone asleep through the hour says it when it wakes —
     * late, never twice — but not into the night (3 Nov 2026 audit, M23: a phone that first ran the check at
     * 23:30 said the morning's collection, orders and expiry together, with sound). A day missed is missed; the
     * month's report is asked again the next day, as its once is the month.
     */
    fun due(kind: Kind, settings: Settings, now: Long, tz: TimeZone = TimeZone.getDefault()): Boolean {
        if (!settings.isOn(kind)) return false
        val c = Calendar.getInstance(tz).apply { timeInMillis = now }
        val hour = settings.hour(kind).coerceIn(0, 23)
        val nowHour = c.get(Calendar.HOUR_OF_DAY)
        if (nowHour < hour || nowHour >= lastHour(hour)) return false
        return settings.lastSaid(kind) != stamp(kind, now, tz)
    }

    /**
     * The hour a notice set for [hour] is said no later than (exclusive): 22:00, the start of the quiet night —
     * or three hours after its own hour when the owner set it late (21:00's closing summary until midnight).
     */
    fun lastHour(hour: Int): Int = maxOf(QUIET_FROM, hour + 3).coerceAtMost(24)

    /** Nothing is said from this hour to midnight unless the owner set a notice that late. */
    const val QUIET_FROM = 22

    /** One thing to say: [title] and [body] in the owner's language, and where a tap goes. */
    data class Notice(
        val kind: Kind, val title: String, val body: String, val extra: Long? = null,
        /** The same in one line, for the morning's one notice ([together]). */
        val short: String = body,
        /** The automations this one notice stands for ([together]); empty for a notice of its own. Its tap opens the day's list. */
        val parts: List<Kind> = emptyList()
    )

    /** The morning's work: what the day's list ([Routine]) holds before the evening. */
    val MORNING = listOf(Kind.COLLECT, Kind.CHEQUES, Kind.REORDER, Kind.EXPIRY)

    /**
     * What is looked at now (24 Dec 2026, the owner: one morning notice in place of the ones it repeats): every kind that is
     * [due], and with the first of [MORNING] also those of it set for a later hour before noon. One the owner set for the
     * afternoon or the evening keeps its own hour.
     */
    internal fun lookedAt(settings: Settings, now: Long, tz: TimeZone): List<Kind> {
        val due = Kind.values().filter { due(it, settings, now, tz) }
        if (due.none { it in MORNING }) return due
        val nowHour = Calendar.getInstance(tz).apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return Kind.values().filter { k ->
            k in due || (k in MORNING && settings.isOn(k) && settings.hour(k) in (nowHour + 1) until 12 && settings.lastSaid(k) != stamp(k, now, tz))
        }
    }

    /** Two or more of the morning's notices as one, each a line of it; one alone stays itself and opens its own place. */
    internal fun together(all: List<Notice>, words: Words): List<Notice> {
        val morning = all.filter { it.kind in MORNING }
        if (morning.size < 2) return all
        val one = Notice(morning.first().kind, words.text(W.routine_title), morning.joinToString("\n") { it.short }, parts = morning.map { it.kind })
        return listOf(one) + all.filter { it.kind !in MORNING }
    }

    // ---------------------------------------------------------------- the six

    data class Collect(
        val count: Int,
        val total: Double,
        val names: List<String>,
        val likely: Int = 0,
        /** The first three to remind, as Follow-up orders them (12 Nov 2026: Hudhud's morning card lists them). */
        val top: List<PartyWithBalance> = emptyList(),
        /** Of those to remind, who is in his usual paying days ([PaymentRadar.likelyNow]). */
        val likelyIds: Set<Long> = emptySet(),
        /** Due by the same rule but already reminded today, so no longer in [count]: what the day's list ticks ([Routine]). */
        val reminded: Int = 0
    )

    /**
     * Follow-up's "remind today" (a promise come due, or late by his own habit), less those already
     * reminded today ([remindedToday]: the phone's ReminderLog, the computer's ReminderStore), with a phone.
     */
    suspend fun collect(
        dao: KhataDao,
        remindedToday: Set<Long>,
        now: Long,
        tz: TimeZone = TimeZone.getDefault(),
        /** The Payment Radar's switch on this device: those in their usual paying days join the list and lead it. */
        radar: Boolean = false
    ): Collect {
        val parties = dao.partiesWithBalanceOnce()
        val debtors = parties.filter { Money.isPositive(it.balance) }
        if (debtors.isEmpty()) return Collect(0, 0.0, emptyList())
        val points = LedgerLines.owingOf(dao, parties)
        val habits = PaymentHabit.forAll(points)
        val promises = dao.observePromises().first().associate { it.partyId to it.due }
        // A Radar read that fails is no "nobody is due": it goes up, and [noticesDue] leaves the morning notice unsaid (24 Nov 2026, BC-256).
        val likely = if (!radar) emptySet() else
            PaymentRadar.likelyNow(points, PaymentRadar.shopTypicalDays(LedgerLines.customers(dao)), promises, now, tz)
        val due = FollowUpRank.order(debtors, habits, promises, now, tz, remindedToday, likely).filter {
            !it.phone.isNullOrBlank() && FollowUpRank.remindToday(it.id, habits, promises, now, tz, remindedToday, likely)
        }
        val reminded = debtors.count {
            it.id in remindedToday && !it.phone.isNullOrBlank() && FollowUpRank.remindToday(it.id, habits, promises, now, tz, emptySet(), likely)
        }
        return Collect(due.size, due.sumOf { it.balance }, due.take(3).map { it.name }, due.count { it.id in likely },
            top = due.take(3), likelyIds = likely, reminded = reminded)
    }

    data class DayEnd(val sales: Double, val received: Double, val drawer: Double, val counted: Boolean, val moved: Boolean)

    /** Today, from midnight: sales (khata and counter), payments in, and the drawer by the books. */
    suspend fun dayEnd(dao: KhataDao, now: Long, tz: TimeZone = TimeZone.getDefault()): DayEnd {
        val from = DayMath.startOfDay(now, tz)
        // The whole day, not up to [now]: an entry dated later today (a clock set back, a synced device) is today's.
        val to = DayMath.startOfDay(from + 36L * 60 * 60 * 1000, tz)
        val sales = dao.salesTotalBetween(from, to)
        // From customers and walk-ins, not a supplier's credit bill (3 Nov 2026 audit, M15).
        val received = dao.customerReceivedBetween(from, to)
        val drawer = DayCloseMath.drawerByTheBooks(dao, now)
        // By working day, as the close is filed (M15: a close at 00:20 is the evening before's).
        val counted = drawer.last?.let { it.day == DayCloseMath.businessDayOf(now, tz) } == true
        // Cash that moved TODAY (8 Nov 2026, L81): the drawer's own cash-in/out run since the last count, so a drawer
        // left uncounted for days made every evening's notice say "moved".
        // [from, to) through the window wrappers (16 Nov 2026, T40 / BC-096): "from - 1" also took a row at tomorrow's midnight.
        val cashToday = dao.cashbookCashOver(true, from, to) + dao.cashbookCashOver(false, from, to) +
            dao.khataCashOver(true, from, to) + dao.khataCashOver(false, from, to)
        val moved = Money.isPositive(sales) || Money.isPositive(received) || Money.isPositive(cashToday)
        return DayEnd(sales, received, drawer.expected, counted, moved)
    }

    /** One product to order: how much (in its own unit) and from whom it came last. */
    data class ReorderLine(val productId: Long, val name: String, val qty: Double, val unit: String?, val supplierId: Long?)

    /**
     * The low shelf ([Valuation.low]: at or under the level the owner set, where the shelf is known), less what
     * an order not yet received already carries. The quantity covers the next 30 days by the last 30 days' sales
     * of that product (same name, same unit) and refills to twice the low level, whichever is more, less what is
     * on the shelf, at least 1 — the "Order the low stock" button's old figure was only the second half. The
     * supplier is the one on the newest bill that carried the product (by product, else by name).
     */
    suspend fun reorder(dao: KhataDao, now: Long): List<ReorderLine> = shelf(dao, now).lines

    /** The low shelf in its two parts: [lines] still to order ([reorder]) and how many low products an order on its way already carries. */
    data class LowShelf(val lines: List<ReorderLine>, val onOrder: Int)

    /** [reorder]'s own reading, with what it left out counted ([Routine] ticks the order when everything low is on one). */
    suspend fun shelf(dao: KhataDao, now: Long): LowShelf {
        // A valuation that failed is no "nothing is low" (24 Nov 2026, BC-256): it goes up to the caller's own catch.
        val low = Valuation.compute(dao).low
        if (low.isEmpty()) return LowShelf(emptyList(), 0)
        val onOrder = mutableSetOf<Long>()
        // Only an order still on its way (3 Nov 2026 audit, M30): a CLOSED one carried its lines for ever and the
        // product was never offered again.
        dao.observeOrders().first().filter { it.status == OrderStatus.DRAFT || it.status == OrderStatus.SENT }.forEach { o ->
            dao.orderItems(o.id).filter { !it.isDeleted }.forEach { i -> i.productId?.let(onOrder::add) }
        }
        val sold = dao.topProductsBetween(now - StockCover.WINDOW_MS, now + 24L * 60 * 60 * 1000, 10_000)
            .groupBy { key(it.name) }
        val products = dao.productsOnce().associateBy { it.id }
        val bills = dao.allBillsForBackup().filter { !it.isDeleted }.associateBy { it.id }
        val lastSupplier = mutableMapOf<String, Pair<Long, Long>>() // product key -> (billDate, partyId)
        for (item in dao.allBillItemsForBackup()) {
            if (item.isDeleted) continue
            val bill = bills[item.billId] ?: continue
            val k = item.productId?.let { "#$it" } ?: key(item.productName)
            val seen = lastSupplier[k]
            if (seen == null || bill.billDate > seen.first) lastSupplier[k] = bill.billDate to bill.partyId
        }
        val lines = low.filter { it.productId !in onOrder }.map { r ->
            val p = products[r.productId]
            val unit = r.unit ?: p?.defaultUnit
            // Packs counted in the product's own unit (3 Nov 2026 audit, M31): 8 cartons of 12 and 10 bottles are
            // 106 bottles, not 10.
            val month = StockCover.soldBase(sold[key(r.name)].orEmpty(), p, unit) ?: 0.0
            val onHand = r.onHand ?: 0.0
            val want = maxOf(month, (r.lowStockLevel ?: 0.0) * 2) - onHand
            val supplier = (lastSupplier["#${r.productId}"] ?: lastSupplier[key(r.name)])?.second
            ReorderLine(r.productId, r.name, kotlin.math.ceil(want).coerceAtLeast(1.0), unit, supplier)
        }
        return LowShelf(lines, low.size - lines.size)
    }

    /**
     * One order goes to one supplier: the supplier who carries the most of [lines] (ties: the first met), and
     * those lines. Lines with no known supplier come only when no supplier is known for any; the rest stay low
     * and are offered again by the next "Order the low stock" (they are on no open order yet).
     */
    fun firstOrder(lines: List<ReorderLine>): Pair<Long?, List<ReorderLine>> {
        val known = lines.filter { it.supplierId != null }.groupBy { it.supplierId }
        if (known.isEmpty()) return null to lines
        val best = known.maxByOrNull { it.value.size }!!
        return best.key to best.value
    }

    /** Last calendar month, [from, to] with [to] its last millisecond (the Khata Report's custom window). */
    fun lastMonth(now: Long, tz: TimeZone = TimeZone.getDefault()): Pair<Long, Long> {
        val c = Calendar.getInstance(tz).apply {
            timeInMillis = now; set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val to = c.timeInMillis - 1
        c.add(Calendar.MONTH, -1)
        return c.timeInMillis to to
    }

    data class Month(val from: Long, val to: Long, val gave: Double, val got: Double, val entries: Int)

    /** Last month's Khata Report figures (every entry in the window, as the report counts them). */
    suspend fun month(dao: KhataDao, now: Long, tz: TimeZone = TimeZone.getDefault()): Month {
        val (from, to) = lastMonth(now, tz)
        val rows = dao.entriesInRange(from, to)
        return Month(from, to, rows.filter { it.isGiven }.sumOf { it.amount }, rows.filter { !it.isGiven }.sumOf { it.amount }, rows.size)
    }

    /** The batches still holding something inside the warning window, soonest first. */
    suspend fun expiring(dao: KhataDao, now: Long): List<ExpiringBatch> =
        // No catch: a shelf that could not be read is no "nothing expiring", and the notice must not mark itself said (BC-256).
        Fefo.expiring(dao, ExpiryWindow.cutoff(now)).sortedBy { it.expiryDate }

    /**
     * The cheques due today or past their day and still pending, by [ChequesDue] — the very rule the bell rows
     * and the daily count use. Only the first few party names are looked up (the notice names three), not the
     * whole customer list, so a big book pays for three small reads.
     */
    suspend fun cheques(dao: KhataDao, now: Long, tz: TimeZone = TimeZone.getDefault()): ChequesDue.Summary {
        val end = ChequesDue.endOfToday(now, tz)
        val due = dao.pendingChequesOnce().filter { ChequesDue.isDue(it, end) }
        if (due.isEmpty()) return ChequesDue.Summary.NONE
        // Six ids, oldest cheque first: enough for three names even when a few of the parties have gone.
        val names = due.sortedBy { it.dueDate }.map { it.partyId }.distinct().take(6)
            .mapNotNull { id -> dao.getPartyName(id)?.let { id to it } }.toMap()
        return ChequesDue.summarise(due, names, now, tz)
    }

    // ---------------------------------------------------------------- one rule for the bell, the sweep and these

    /**
     * The bell row an automation already says in more detail and with a way to act. A daily sweep that lists the
     * bell's rows (the phone's ReminderWorker, the computer's tray note) says it only while that automation is
     * switched OFF: said by both, the owner had the same cheques twice in a morning — and the computer's note
     * still said the expiry twice after the phone's was mended (14 Nov 2026). One mapping, used by both.
     */
    fun coveredBy(kind: LedgerAlerts.Kind): Kind? = when (kind) {
        LedgerAlerts.Kind.CHEQUE -> Kind.CHEQUES
        LedgerAlerts.Kind.EXPIRING -> Kind.EXPIRY
        else -> null
    }

    /** [alerts] without the rows an automation that is on already says ([coveredBy]). */
    fun leftToAutomations(alerts: List<LedgerAlerts.Alert>, settings: Settings): List<LedgerAlerts.Alert> =
        alerts.filter { a -> coveredBy(a.kind)?.let { !settings.isOn(it) } ?: true }

    // ---------------------------------------------------------------- what is said

    /**
     * Every notice due now, in the owner's words, for the open book; nothing when there is nothing to do (a
     * morning with no one to remind is not a notice). Marks each kind said for this day, so a second run (a
     * second opening of the app, a worker run an hour later) says nothing again — including the quiet ones,
     * so an empty morning is not looked at again all day.
     */
    suspend fun noticesDue(
        dao: KhataDao,
        settings: Settings,
        words: Words,
        money: (Double) -> String,
        date: (Long) -> String,
        monthName: (Long) -> String,
        remindedToday: Set<Long>,
        now: Long = System.currentTimeMillis(),
        tz: TimeZone = TimeZone.getDefault(),
        /** The Payment Radar's switch on this device (the morning list's likely names, [collect]). */
        radar: Boolean = false,
        /** Told of each kind whose read failed (the phone's log, the computer's errors.log); the kind is left unsaid. Default: nobody. */
        onFailed: (Kind, Throwable) -> Unit = { _, _ -> }
    ): List<Notice> {
        val out = mutableListOf<Notice>()
        for (kind in lookedAt(settings, now, tz)) {
            val notice = try {
                noticeOf(kind, dao, words, money, date, monthName, remindedToday, now, tz, radar, settings.countsOnly)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // A computation that failed (a busy book) is not "said today" and is no empty morning: the next run tries
                // again (8 Nov 2026 review, L151). Every read below [noticeOf] goes up to here, none turns a failure into
                // an empty list (24 Nov 2026, BC-256), and a cancelled run is not a failed read.
                onFailed(kind, e)
                continue
            }
            settings.setSaid(kind, stamp(kind, now, tz))
            notice?.let { out += it }
        }
        return together(out, words)
    }

    private suspend fun noticeOf(
        kind: Kind, dao: KhataDao, words: Words, money: (Double) -> String, date: (Long) -> String,
        monthName: (Long) -> String, remindedToday: Set<Long>, now: Long, tz: TimeZone, radar: Boolean, countsOnly: Boolean
    ): Notice? = when (kind) {
        Kind.COLLECT -> collect(dao, remindedToday, now, tz, radar).takeIf { it.count > 0 }?.let { c ->
            val names = c.names.joinToString(", ") { Format.isolate(it) }
            // How many of them usually pay around now (the Payment Radar) — they lead the names.
            val likely = if (c.likely > 0) "\n" + words.text(W.auto_collect_likely, c.likely.toString()) else ""
            // Sums of the shop are for who may open its reports (a counter's screen or shade is seen by whoever stands there).
            if (countsOnly || !Access.can(Access.Permission.REPORTS)) Notice(kind, words.text(W.auto_collect_title), words.plural(WP.auto_collect_count, c.count, c.count))
            else words.plural(WP.auto_collect_body, c.count, c.count, money(c.total)).let { head ->
                Notice(kind, words.text(W.auto_collect_title), head + "\n" + names + likely, short = head)
            }
        }
        Kind.CHEQUES -> cheques(dao, now, tz).takeIf { it.count > 0 }?.let { c ->
            // Each direction with its sum, how many of them are past their day, then who — the oldest cheque's first.
            val lines = mutableListOf<String>()
            if (c.received > 0) lines += words.plural(WP.auto_cheques_in_body, c.received, c.received, money(c.receivedTotal))
            if (c.issued > 0) lines += words.plural(WP.auto_cheques_out_body, c.issued, c.issued, money(c.issuedTotal))
            if (c.late > 0) lines += words.plural(WP.auto_cheques_late, c.late, c.late)
            val short = lines.joinToString("\n")
            if (c.names.isNotEmpty()) lines += c.names.joinToString(", ") { Format.isolate(it) }
            if (countsOnly || !Access.can(Access.Permission.REPORTS)) Notice(kind, words.text(W.auto_cheques_title), words.plural(WP.notif_cheques_body, c.count, c.count))
            else Notice(kind, words.text(W.auto_cheques_title), lines.joinToString("\n"), short = short)
        }
        Kind.DAY_END -> dayEnd(dao, now, tz).takeIf { it.moved }?.let { d ->
            val body = words.text(W.auto_dayend_body, money(d.sales), money(d.received), (if (Money.isNegative(d.drawer)) "\u2212\u00A0" else "").let { if (it.isEmpty()) money(d.drawer) else Format.ltr(it + money(d.drawer)) })
            Notice(kind, words.text(W.auto_dayend_title),
                if (countsOnly) words.text(W.notif_open_to_see) else if (d.counted) body else body + "\n" + words.text(W.auto_dayend_uncounted))
        }
        Kind.REORDER -> reorder(dao, now).takeIf { it.isNotEmpty() }?.let { lines ->
            val names = lines.take(3).joinToString(", ") { Format.isolate(it.name) }
            Notice(kind, words.text(W.auto_reorder_title), 
                if (countsOnly) words.plural(WP.auto_reorder_count, lines.size, lines.size) else words.plural(WP.auto_reorder_body, lines.size, lines.size, names),
                short = words.text(W.routine_low, lines.size.toString()))
        }
        Kind.MONTH -> month(dao, now, tz).takeIf { it.entries > 0 }?.let { m ->
            Notice(kind, words.text(W.auto_month_title, monthName(m.from)),
                if (countsOnly) words.text(W.notif_open_to_see) else words.text(W.auto_month_body, money(m.gave), money(m.got)), extra = m.from)
        }
        Kind.EXPIRY -> expiring(dao, now).takeIf { it.isNotEmpty() }?.let { list ->
            val b = list.first()
            val left = Format.qty(b.quantity, b.unit)
            // Already past its day (3 Nov 2026 audit, M32): never "sell it, give a discount" — for medicine and
            // sprays that is unsafe advice. Written off or sent back.
            val expired = b.expiryDate < DayMath.startOfDay(now)
            val head = words.text(if (expired) W.auto_expiry_expired_body else W.auto_expiry_body, Format.isolate(b.productName),
                b.batchNumber?.takeIf { it.isNotBlank() }?.let { Format.isolate(it) } ?: "-", Format.isolate(left), date(b.expiryDate))
            val more = if (list.size > 1) "\n" + words.plural(WP.auto_expiry_more, list.size - 1, list.size - 1) else ""
            Notice(kind, words.text(if (expired) W.auto_expiry_expired_title else W.auto_expiry_title),
                if (countsOnly) words.text(W.na_expiring, list.size.toString()) else head + more, extra = b.itemId,
                short = if (expired) words.text(W.auto_expiry_expired_title) + ": " + list.count { it.expiryDate < DayMath.startOfDay(now, tz) }
                    else words.text(W.na_expiring, list.size.toString()))
        }
    }

    private fun key(name: String?): String = name.orEmpty().trim().lowercase().replace(Regex("\\s+"), " ")
}
