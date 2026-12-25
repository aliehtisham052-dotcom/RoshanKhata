package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/**
 * What a restore would take away (21 Oct 2026, the critical review).
 *
 * A restore replaces the whole book with the copy, so whatever was written
 * here after that copy was made is gone — the phone↔computer whole-copy rule
 * makes this easy to do by accident (a morning's sales on the computer, then
 * the phone's older book sent over it). Before anything is replaced, the
 * screens ask this and say it in figures: entries, sales, cashbook rows …
 * that are here and not in the copy, and entries the copy holds in an older
 * form.
 *
 * Rows are matched by their uid when the copy carries them (format 12, schema
 * 36: the same row has the same uid on every copy of the book). An older copy
 * has none, so its rows are matched by what they say — whose, how much, which
 * way and when to the millisecond for an entry; the number for a sale, a
 * return or an invoice. Only live rows here count: what is already in the bin
 * is not a loss the owner would notice.
 *
 * Every table a restore wipes is answered for here (23 Dec 2026, BC-3484: a salary paid, a cashbook row corrected and a
 * cheque bounced since the copy were lost with "nothing is lost" as the word): the big tables by their marks, each other
 * one in [OTHERS] or under its parent, and the two that are not told stand in [NOT_TOLD] with the reason. A new table
 * that is in none of them fails RestoreTellsEveryTableTest.
 */
object RestoreCheck {

    data class Loss(
        /** Live entries here that the copy does not have. */
        val entries: Int,
        /** Entries both have, that the copy holds differently (an edit or a delete made here since). */
        val changed: Int,
        val cash: Int,
        val sales: Int,
        val returns: Int,
        val cheques: Int,
        val bills: Int,
        val invoices: Int,
        val parties: Int,
        /** The newest entry, sale or cashbook row here, and in the copy; null when there is none. */
        val newestHere: Long?,
        val newestThere: Long?,
        /**
         * The count could not be made (21 Oct 2026). It used to read as "nothing
         * lost" and the replace went ahead unticked; now it is said, and the
         * owner ticks that they accept not knowing.
         */
        val unknown: Boolean = false,
        /**
         * Everything else made here since the copy (22 Oct 2026, the review):
         * stock counts and corrections, day closes, shifts, points, purchase
         * orders, products, plans, staff, schemes, settings.
         */
        val others: Int = 0,
        /** Salary payments and attendance marked here since the copy. */
        val wages: Int = 0,
        /**
         * Records beside the entries that both have and the copy holds differently: corrected, deleted, voided, bounced
         * or closed here since (a cashbook row, a cheque, a bill with its goods, a price, a customer's limit …).
         */
        val edited: Int = 0
    ) {
        val total: Int get() = entries + changed + cash + sales + returns + cheques + bills + invoices + parties + others + wages + edited
        val none: Boolean get() = !unknown && total == 0
    }

    /** One entry of the copy as [of] compares it (17 Nov 2026, L001): what it says, never its goods. */
    data class EntryMark(
        val uid: String?, val partyId: Long, val amount: Double, val isGiven: Boolean, val timestamp: Long,
        val note: String?, val isDeleted: Boolean, val id: Long = 0, val paymentMethod: String? = null
    )

    /** One cashbook row of the copy as [of] compares it. */
    data class CashMark(val uid: String?, val amount: Double, val isIncome: Boolean, val timestamp: Long, val category: String, val isDeleted: Boolean, val note: String? = null, val paymentMethod: String? = null)

    /** One counter ticket of the copy as [of] compares it. */
    data class SaleMark(val uid: String?, val saleNumber: String, val status: String, val isDeleted: Boolean, val timestamp: Long, val id: Long = 0, val total: Double = 0.0, val paid: Double = 0.0)

    /**
     * What [of] reads of the copy's big tables (17 Nov 2026, the audit's L001): a copy read whole has its rows, a big
     * one read a page at a time ([BackupCodec.ParsedBackup.paged]) keeps only these marks of them — the same fields
     * the comparison has always read, so both say the same figures. The small tables are read from the copy as before.
     */
    class CopyMarks(
        val entries: List<EntryMark>, val cash: List<CashMark>, val sales: List<SaleMark>, val seals: Int,
        /** What each entry's goods lines say, and each ticket's lines and payments, by the copy's own id of it ([Goods]). */
        val entryGoods: Map<Long, Int> = emptyMap(), val saleGoods: Map<Long, Int> = emptyMap()
    ) {
        /** Built a row at a time, in the file's order, by the paged read. */
        class Builder {
            private val entries = ArrayList<EntryMark>()
            private val cash = ArrayList<CashMark>()
            private val sales = ArrayList<SaleMark>()
            private var seals = 0
            fun entry(e: LedgerEntry) { entries += CopyMarks.markOf(e) }
            fun cash(c: CashEntry) { cash += CopyMarks.markOf(c) }
            fun sale(s: Sale) { sales += CopyMarks.markOf(s) }
            fun seal() { seals++ }
            private val entryGoods = Goods()
            private val saleGoods = Goods()
            fun line(i: EntryItem) = entryGoods.add(i)
            fun line(i: SaleItem) = saleGoods.add(i)
            fun paid(p: SalePayment) = saleGoods.add(p)
            // Lines made from a sale's own goods, for a file from before goods lines: used only if the file turns out to have none.
            private val legacyGoods = Goods()
            fun legacyLine(i: EntryItem) = legacyGoods.add(i)
            fun build(fromLegacy: Boolean = false) = CopyMarks(entries, cash, sales, seals, (if (fromLegacy) legacyGoods else entryGoods).of, saleGoods.of)
        }

        companion object {
            fun markOf(e: LedgerEntry) = EntryMark(e.uid, e.partyId, e.amount, e.isGiven, e.timestamp, e.note, e.isDeleted, e.id, e.paymentMethod)
            fun markOf(c: CashEntry) = CashMark(c.uid, c.amount, c.isIncome, c.timestamp, c.category, c.isDeleted, c.note, c.paymentMethod)
            fun markOf(s: Sale) = SaleMark(s.uid, s.saleNumber, s.status, s.isDeleted, s.timestamp, s.id, s.grandTotal, s.paidTotal)

            /** The copy's marks: its paged read's, else made from its lists. */
            fun of(there: BackupCodec.ParsedBackup): CopyMarks = there.paged?.marks ?: CopyMarks(
                there.entries.map { markOf(it) }, there.cash.map { markOf(it) }, there.sales.map { markOf(it) }, there.bookSeals.size,
                Goods().apply { there.entryItems.forEach { add(it) } }.of,
                Goods().apply { there.saleItems.forEach { add(it) }; there.salePayments.forEach { add(it) } }.of
            )
        }
    }

    /** What the lines of each parent say, as one number a parent, whatever order they are read in. */
    class Goods {
        val of = HashMap<Long, Int>()
        private fun put(parent: Long, says: String) { of[parent] = (of[parent] ?: 0) + (says.hashCode() or 1) }
        fun add(i: EntryItem) = put(i.entryId, "${i.itemName.orEmpty()}|${i.quantity}|${i.unit.orEmpty()}|${i.rate}|${i.isBonus}")
        fun add(i: SaleItem) { if (!i.isDeleted) put(i.saleId, "${i.itemName}|${i.quantity}|${i.unit.orEmpty()}|${i.rate}|${i.discount}") }
        fun add(p: SalePayment) = put(p.saleId, "paid|${p.method}|${p.amount}")
    }

    /**
     * One table of the book beside the entries, the cashbook and the tickets: its rows here and in the copy, and what a
     * row [says] — its own fields and its lines', never a row id, a pointer or a picture's place, which differ between
     * two devices that hold the same book.
     */
    internal class Other<T>(
        val table: String, val here: suspend (KhataDao) -> List<T>, val there: (BackupCodec.ParsedBackup) -> List<T>,
        val uid: (T) -> String?, val live: (T) -> Boolean,
        /** A copy without uids: what a row is known by. */
        val known: (T) -> String,
        val says: (T) -> String,
        val id: (T) -> Long,
        /** Its lines' tables, and what the lines say by their parent's id, here and in the copy. */
        val lines: List<String> = emptyList(),
        val linesHere: suspend (KhataDao) -> Map<Long, String> = { emptyMap() },
        val linesThere: (BackupCodec.ParsedBackup) -> Map<Long, String> = { emptyMap() }
    )

    private fun <L> byParent(rows: List<L>, parent: (L) -> Long, says: (L) -> String): Map<Long, String> =
        rows.groupBy(parent).mapValues { (_, l) -> l.map { plain(says(it)) }.sorted().joinToString("\n") }

    /** An empty note and none, a figure written 5 and 5.0: the same. */
    private fun plain(says: String): String = says.replace("=null", "=")

    internal val OTHERS: List<Other<*>> = listOf(
        Other("parties", { it.allPartiesForBackup() }, { it.parties }, { it.uid }, { !it.isDeleted }, { nameKey(it.name) },
            { "${it.name}|${it.phone.orEmpty()}|${it.fatherName.orEmpty()}|${it.village.orEmpty()}|${it.isCustomer}|${it.creditLimit}|${it.note.orEmpty()}" }, { it.id }),
        Other("products", { it.allProductsForBackup() }, { it.products }, { it.uid }, { !it.isDeleted }, { it.nameKey },
            // The keys a restore works out again from the name are not the owner's words: a row whose stored key differs was
            // read as corrected though nothing was.
            { it.copy(id = 0, parentId = null, uid = null, deletedAt = null, nameKey = "", normalisedName = "", otherNames = ProductFind.cleanOtherNames(it.otherNames)).toString() }, { it.id }),
        Other("cheques", { it.allChequesForBackup() }, { it.cheques }, { it.uid }, { !it.isDeleted }, { "${money(it.amount)}|${it.dueDate}|${it.chequeNumber.orEmpty()}" },
            { it.copy(id = 0, partyId = 0, ledgerEntryId = null, uid = null, photoPath = null, deletedAt = null).toString() }, { it.id }),
        Other("supplier_bills", { it.allBillsForBackup() }, { it.bills }, { it.uid }, { !it.isDeleted }, { "${money(it.totalAmount)}|${it.billDate}|${it.billNumber.orEmpty()}" },
            { it.copy(id = 0, partyId = 0, ledgerEntryId = null, uid = null, photoPath = null, deletedAt = null).toString() }, { it.id },
            listOf("bill_items"),
            { d -> byParent(d.allBillItemsForBackup().filter { !it.isDeleted }, { it.billId }) { it.copy(id = 0, billId = 0, productId = null, uid = null).toString() } },
            { c -> byParent(c.billItems.filter { !it.isDeleted }, { it.billId }) { it.copy(id = 0, billId = 0, productId = null, uid = null).toString() } }),
        Other("invoices", { it.allInvoicesForBackup() }, { it.invoices }, { it.uid }, { !it.isDeleted }, { it.invoiceNumber },
            { it.copy(id = 0, sourceEntryId = null, sourceDocId = null, uid = null, deletedAt = null).toString() }, { it.id },
            listOf("invoice_items"),
            { d -> byParent(d.allInvoiceItemsForBackup().filter { !it.isDeleted }, { it.invoiceId }) { it.copy(id = 0, invoiceId = 0, uid = null).toString() } },
            { c -> byParent(c.invoiceItems.filter { !it.isDeleted }, { it.invoiceId }) { it.copy(id = 0, invoiceId = 0, uid = null).toString() } }),
        Other("sale_returns", { it.allReturnsForBackup() }, { it.returns }, { it.uid }, { !it.isDeleted }, { it.returnNumber },
            { "${it.returnNumber}|${it.timestamp}|${it.total}|${it.refundMethod}|${it.refundAmount}|${it.reason}|${it.note.orEmpty()}|${it.status}" }, { it.id },
            listOf("sale_return_items"),
            { d -> byParent(d.allReturnItemsForBackup().filter { !it.isDeleted }, { it.returnId }) { "${it.itemName}|${it.quantity}|${it.unit.orEmpty()}|${it.rate}" } },
            { c -> byParent(c.returnItems.filter { !it.isDeleted }, { it.returnId }) { "${it.itemName}|${it.quantity}|${it.unit.orEmpty()}|${it.rate}" } }),
        Other("payment_plans", { it.allPlansForBackup() }, { it.plans }, { it.uid }, { !it.isDeleted }, { "${money(it.totalAmount)}|${it.createdAt}" },
            { it.copy(id = 0, partyId = 0, uid = null, deletedAt = null).toString() }, { it.id },
            listOf("installments"),
            { d -> byParent(d.allInstallmentsForBackup().filter { !it.isDeleted }, { it.planId }) { it.copy(id = 0, planId = 0, ledgerEntryId = 0, uid = null).toString() } },
            { c -> byParent(c.installments.filter { !it.isDeleted }, { it.planId }) { it.copy(id = 0, planId = 0, ledgerEntryId = 0, uid = null).toString() } }),
        Other("purchase_orders", { it.allOrdersForBackup() }, { it.orders }, { it.uid }, { !it.isDeleted }, { it.orderNumber },
            { it.copy(id = 0, partyId = 0, billId = null, uid = null).toString() }, { it.id },
            listOf("purchase_order_items"),
            { d -> byParent(d.allOrderItemsForBackup().filter { !it.isDeleted }, { it.orderId }) { it.copy(id = 0, orderId = 0, productId = null, uid = null).toString() } },
            { c -> byParent(c.orderItems.filter { !it.isDeleted }, { it.orderId }) { it.copy(id = 0, orderId = 0, productId = null, uid = null).toString() } }),
        Other("stock_adjustments", { it.allAdjustmentsForBackup() }, { it.adjustments }, { it.uid }, { !it.isDeleted }, { "${it.timestamp}|${it.quantity}" },
            { it.copy(id = 0, productId = 0, billItemId = null, uid = null).toString() }, { it.id }),
        Other("schemes", { it.allSchemesForBackup() }, { it.schemes }, { it.uid }, { !it.isDeleted }, { "${it.name}|${it.startDate}" },
            { it.copy(id = 0, partyId = null, uid = null).toString() }, { it.id }),
        // The PIN stands apart: a copy may leave it out, and restoring keeps the owner's own (BookSettings.ACCESS_KEYS).
        Other("staff", { it.allStaffForBackup() }, { it.staff }, { it.uid }, { true }, { nameKey(it.name) },
            { "${it.name}|${it.phone.orEmpty()}|${it.monthlySalary}|${it.isActive}|${it.role.orEmpty()}|${it.commissionPercent ?: 0.0}" }, { it.id }),
        Other("staff_attendance", { it.allAttendanceForBackup() }, { it.attendance }, { it.uid }, { true }, { "${it.day}|${it.status}" }, { "${it.day}|${it.status}" }, { it.id }),
        Other("staff_payments", { it.allStaffPaymentsForBackup() }, { it.staffPayments }, { it.uid }, { !it.isDeleted }, { "${money(it.amount)}|${it.kind}|${it.timestamp}" },
            { "${money(it.amount)}|${it.kind}|${it.timestamp}|${it.note.orEmpty()}" }, { it.id }),
        Other("loyalty", { it.allLoyaltyForBackup() }, { it.loyalty }, { it.uid }, { !it.isDeleted }, { "${it.timestamp}|${it.points}" },
            { "${it.timestamp}|${it.points}|${it.note.orEmpty()}" }, { it.id }),
        Other("shifts", { it.allShiftsForBackup() }, { it.shifts }, { it.uid }, { true }, { it.openedAt.toString() },
            { it.copy(id = 0, uid = null).toString() }, { it.id })
    )

    /** Read by their marks, a page at a time, or by their own key: [of] has a comparison of its own for each. */
    internal val OWN = listOf("transactions", "entry_items", "cashbook", "sales", "sale_items", "sale_payments", "day_close", "book_settings", "book_seals")

    /** Wiped by a restore and not told, and why. */
    internal val NOT_TOLD = mapOf(
        "audit_log" to "the trail of the very acts that are counted: each names a row that is told above",
        "dismissed_duplicates" to "the owner's 'these two are not one person': nothing is lost but the question asked again"
    )

    /** How many rows here the copy lacks, and how many it holds differently (corrected, or in the bin on one side only). */
    private suspend fun <T> compare(t: Other<T>, dao: KhataDao, copy: BackupCodec.ParsedBackup, byUid: Boolean): Pair<Int, Int> {
        val rows = t.here(dao)
        if (rows.isEmpty()) return 0 to 0
        val copyRows = t.there(copy)
        val byId = if (byUid) copyRows.filter { t.uid(it) != null }.associateBy { t.uid(it)!! } else emptyMap()
        val byWhat = copyRows.filter { t.live(it) && (!byUid || t.uid(it) == null) }.groupingBy { t.known(it) }.eachCount().toMutableMap()
        val linesHere = if (byUid) t.linesHere(dao) else emptyMap()
        val linesThere = if (byUid) t.linesThere(copy) else emptyMap()
        var missing = 0
        var edited = 0
        for (r in rows) {
            val same = t.uid(r)?.let { byId[it] }
            if (same != null) {
                if (t.live(r) != t.live(same)) edited++
                else if (t.live(r) && (plain(t.says(r)) != plain(t.says(same)) || linesHere[t.id(r)].orEmpty() != linesThere[t.id(same)].orEmpty())) edited++
                continue
            }
            if (!t.live(r)) continue
            // One for one, not "the name is there": a second Ali is a loss though the copy has one (BC-3484, R3b-14).
            val left = byWhat[t.known(r)] ?: 0
            if (left > 0) byWhat[t.known(r)] = left - 1 else missing++
        }
        return missing to edited
    }

    /** What is said when the count could not be made. */
    val UNKNOWN = Loss(0, 0, 0, 0, 0, 0, 0, 0, 0, null, null, unknown = true)

    private const val PAGE = 2_000

    /** Settings that change what is charged: a changed one is told. The others are the app's own notes, changed all day. */
    private val OWNER_SETS = setOf(BookSettings.PRICES_INCLUDE_TAX, BookSettings.LOYALTY_POINTS_PER_100, BookSettings.LOYALTY_POINT_VALUE)

    private fun money(v: Double) = Money.minor(v).toString()
    private fun nameKey(name: String?) = name.orEmpty().trim().lowercase().replace(Regex("\\s+"), " ")

    suspend fun of(dao: KhataDao, there: BackupCodec.ParsedBackup): Loss {
        val byUid = there.version >= 12
        // The copy's big tables as marks (17 Nov 2026, L001): its rows' own fields for a copy read whole, the marks a big
        // copy kept for a copy read a page at a time — the comparisons below read only these.
        val marks = CopyMarks.of(there)

        // Parties here, paged as a backup reads them.
        val partiesHere = ArrayList<Party>()
        var after = 0L
        while (true) {
            val page = dao.partiesPageForBackup(after, PAGE)
            partiesHere += page
            if (page.size < PAGE) break
            after = page.last().id
        }
        val nameHere = partiesHere.associate { it.id to nameKey(it.name) }
        // Whose an entry is, by the customer's own uid: one moved to another account since is a change.
        val whoHere = partiesHere.associate { it.id to it.uid }
        val whoThere = there.parties.associate { it.id to it.uid }
        val nameThere = there.parties.associate { it.id to nameKey(it.name) }

        fun keyOf(uid: String?, partyId: Long, amount: Double, isGiven: Boolean, timestamp: Long, names: Map<Long, String>): String =
            if (byUid && uid != null) uid
            else "${names[partyId]}|${money(amount)}|${isGiven}|${timestamp}"
        fun entryKey(e: LedgerEntry, names: Map<Long, String>): String = keyOf(e.uid, e.partyId, e.amount, e.isGiven, e.timestamp, names)
        fun markKey(e: EntryMark, names: Map<Long, String>): String = keyOf(e.uid, e.partyId, e.amount, e.isGiven, e.timestamp, names)

        val thereEntries = HashMap<String, EntryMark>(marks.entries.size * 2)
        for (e in marks.entries) thereEntries[markKey(e, nameThere)] = e

        // What each entry's goods lines say here, read a page at a time: a price or a quantity corrected, the total the same.
        val goodsHere = Goods()
        val salesGoodsHere = Goods()
        if (byUid) {
            after = 0L
            while (true) { val p = dao.entryItemsPageForBackup(after, PAGE); p.forEach { goodsHere.add(it) }; if (p.size < PAGE) break; after = p.last().id }
            after = 0L
            while (true) { val p = dao.saleItemsPageForBackup(after, PAGE); p.forEach { salesGoodsHere.add(it) }; if (p.size < PAGE) break; after = p.last().id }
            after = 0L
            while (true) { val p = dao.salePaymentsPageForBackup(after, PAGE); p.forEach { salesGoodsHere.add(it) }; if (p.size < PAGE) break; after = p.last().id }
        }

        var lostEntries = 0
        var changed = 0
        var newestHere: Long? = null
        after = 0L
        while (true) {
            val page = dao.entriesPageForBackup(after, PAGE)
            for (e in page) {
                if (e.isDeleted) {
                    // Binned here since the copy, live there: a restore brings it back (22 Oct 2026, the review).
                    if (byUid && e.uid != null && thereEntries[e.uid]?.isDeleted == false) changed++
                    continue
                }
                if (newestHere == null || e.timestamp > newestHere) newestHere = e.timestamp
                val t = thereEntries[entryKey(e, nameHere)]
                when {
                    t == null -> lostEntries++
                    byUid && (t.isDeleted || money(t.amount) != money(e.amount) || t.isGiven != e.isGiven ||
                        t.note.orEmpty() != e.note.orEmpty() || t.timestamp != e.timestamp ||
                        t.paymentMethod.orEmpty() != e.paymentMethod.orEmpty() || whoThere[t.partyId] != whoHere[e.partyId] ||
                        marks.entryGoods[t.id] != goodsHere.of[e.id]) -> changed++
                }
            }
            if (page.size < PAGE) break
            after = page.last().id
        }

        var edited = 0
        val cashThere = if (byUid) marks.cash.filter { it.uid != null }.associateBy { it.uid!! } else emptyMap()
        val cashKeys = marks.cash.map { c -> if (byUid && c.uid != null) c.uid else "${money(c.amount)}|${c.isIncome}|${c.timestamp}|${c.category}" }.toHashSet()
        val allCash = dao.allCashForBackup()
        val cashHere = allCash.filter { !it.isDeleted }
        val lostCash = cashHere.count { c -> (if (byUid && c.uid != null) c.uid else "${money(c.amount)}|${c.isIncome}|${c.timestamp}|${c.category}") !in cashKeys }
        // A row corrected or put in the bin here since: the restore brings the old figure back (BC-3484: it was matched by its uid alone).
        edited += allCash.count { c ->
            val t = c.uid?.let { cashThere[it] } ?: return@count false
            t.isDeleted != c.isDeleted || !c.isDeleted && (money(t.amount) != money(c.amount) || t.isIncome != c.isIncome || t.timestamp != c.timestamp ||
                t.category != c.category || t.note.orEmpty() != c.note.orEmpty() || t.paymentMethod.orEmpty() != c.paymentMethod.orEmpty())
        }
        cashHere.maxOfOrNull { it.timestamp }?.let { if (newestHere == null || it > newestHere!!) newestHere = it }

        val allSales = dao.allSalesForBackup()
        val salesHere = allSales.filter { !it.isDeleted && it.status != SaleStatus.HELD }
        val saleKeys = marks.sales.map { s -> if (byUid && s.uid != null) s.uid else s.saleNumber }.toHashSet()
        val lostSales = salesHere.count { s -> (if (byUid && s.uid != null) s.uid else s.saleNumber) !in saleKeys }
        val salesThere = if (byUid) marks.sales.filter { it.uid != null }.associateBy { it.uid!! } else emptyMap()
        edited += allSales.count { s ->
            val t = s.uid?.let { salesThere[it] } ?: return@count false
            t.isDeleted != s.isDeleted || !s.isDeleted && (t.status != s.status || money(t.total) != money(s.grandTotal) ||
                money(t.paid) != money(s.paidTotal) || marks.saleGoods[t.id] != salesGoodsHere.of[s.id])
        }
        salesHere.maxOfOrNull { it.timestamp }?.let { if (newestHere == null || it > newestHere!!) newestHere = it }

        // Every other table, each in the same way ([OTHERS]).
        val missing = HashMap<String, Int>()
        for (t in OTHERS) {
            val (gone, different) = compare(t, dao, there, byUid)
            missing[t.table] = gone
            edited += different
        }
        fun lost(table: String): Int = missing.remove(table) ?: 0
        val lostReturns = lost("sale_returns")
        val lostCheques = lost("cheques")
        val lostBills = lost("supplier_bills")
        val lostInvoices = lost("invoices")
        val lostParties = lost("parties")
        val wages = lost("staff_payments") + lost("staff_attendance")

        // What is left is told as "other records" (22 Oct 2026, the review: a 10:00 copy said "nothing lost", then
        // silently un-voided an 11:00 void and dropped an 11:00 stock count).
        var others = missing.values.sum()
        // A ticket on hold has moved no money, and is still work that goes.
        others += allSales.count { s -> !s.isDeleted && s.status == SaleStatus.HELD && (if (byUid && s.uid != null) s.uid else s.saleNumber) !in saleKeys }
        if (byUid) {
            // 8 Nov 2026 review (M6): the seals (by count) and the book's own settings (by key). Each was lost in silence.
            others += maxOf(0, dao.allSealsForBackup().size - marks.seals)
            val settingsThere = there.settings.associate { it.key to it.value.orEmpty() }
            for (st in dao.allSettingsForBackup()) {
                if (st.key in BookSettings.ACCESS_KEYS || Waris.isSecret(st.key)) continue
                val t = settingsThere[st.key]
                if (t == null) { if (!st.value.isNullOrEmpty()) others++ }
                else if (st.key in OWNER_SETS && t != st.value.orEmpty()) edited++
            }
        }
        val closesThere = there.dayCloses.associateBy { it.day }
        others += dao.allDayClosesForBackup().count { c -> closesThere[c.day]?.let { t ->
            t.closedAt != c.closedAt || listOf(t.opening to c.opening, t.cashIn to c.cashIn, t.cashOut to c.cashOut, t.counted to c.counted).any { (a, b) -> money(a) != money(b) }
        } ?: true }

        val newestThere = listOfNotNull(
            marks.entries.filter { !it.isDeleted }.maxOfOrNull { it.timestamp },
            marks.cash.filter { !it.isDeleted }.maxOfOrNull { it.timestamp },
            marks.sales.filter { !it.isDeleted }.maxOfOrNull { it.timestamp }
        ).maxOrNull()

        return Loss(
            entries = lostEntries, changed = changed, cash = lostCash, sales = lostSales, returns = lostReturns,
            cheques = lostCheques, bills = lostBills, invoices = lostInvoices, parties = lostParties,
            newestHere = newestHere, newestThere = newestThere, others = others, wages = wages, edited = edited
        )
    }

    /**
     * The loss in the app's words, one line each, for the confirmation — the
     * phone and the computer say it alike. [date] writes a moment as the
     * screen does.
     */
    fun lines(loss: Loss, words: Words, date: (Long) -> String): List<String> = buildList {
        if (loss.unknown) add(words.text(W.restore_loss_unknown))
        if (loss.entries > 0) add(words.text(W.restore_loss_entries, loss.entries))
        if (loss.changed > 0) add(words.text(W.restore_loss_changed, loss.changed))
        if (loss.sales > 0) add(words.text(W.restore_loss_sales, loss.sales))
        if (loss.returns > 0) add(words.text(W.restore_loss_returns, loss.returns))
        if (loss.cash > 0) add(words.text(W.restore_loss_cash, loss.cash))
        if (loss.cheques > 0) add(words.text(W.restore_loss_cheques, loss.cheques))
        if (loss.bills > 0) add(words.text(W.restore_loss_bills, loss.bills))
        if (loss.invoices > 0) add(words.text(W.restore_loss_invoices, loss.invoices))
        if (loss.parties > 0) add(words.text(W.restore_loss_parties, loss.parties))
        if (loss.wages > 0) add(words.text(W.restore_loss_wages, loss.wages))
        if (loss.edited > 0) add(words.text(W.restore_loss_edited, loss.edited))
        if (loss.others > 0) add(words.text(W.restore_loss_other, loss.others))
        loss.newestHere?.let { here ->
            add(words.text(W.restore_loss_newest, date(here), loss.newestThere?.let(date) ?: "—"))
        }
    }
}
