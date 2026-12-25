package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/** A row's own id and its uid, for matching rows across copies of the book. */
data class IdUid(val id: Long, val uid: String?)

/** A row and a moment ([KhataDao.chequesReopened]). */
data class IdAt(val id: Long, val at: Long)

/**
 * Another copy of this book merged in (21 Oct 2026, the critical review):
 * the phone used at the market, the computer at the counter, and both
 * brought together without either losing its day — where a restore would
 * replace one with the other.
 *
 * Only what this book does not have yet is added, matched by each row's uid
 * (schema 36: the same row has the same uid on every copy) — never by what
 * it says. Rows both have stay exactly as they are here, even when the copy
 * holds them differently (counted as [Plan.changed], so the owner knows);
 * nothing here is changed or removed. A new row comes with what it points
 * at: its customer (matched by name and phone, else added), its products (by
 * name, else added), its goods lines, its payments and the khata and
 * cashbook rows a counter ticket wrote. A number already used here (RK-,
 * S-, R-, PO-, INV-) takes the next free one and keeps the old in its note.
 * Rows in the copy's bin are left out (a book's purged bin must not come
 * back); held tickets too. Payment plans, seasons, schemes, attendance and
 * day closes carry no uid and are not merged. A cheque cleared, or an order
 * received, on both copies is one payment, one bill: this book's stays and
 * the copy's goes to the Recycle Bin (the owner, 22 Dec 2026, H7-04). A cheque
 * bounced in one book and cleared in the other stands bounced and its payment
 * goes to the bin (H8-06, [ChequeStatus.weight]).
 *
 * All of it is one transaction ([KhataDao.mergeBook]): it lands whole or
 * not at all. The screens keep a copy of the book first, as before a restore.
 */
object BookMerge {

    enum class Why { TOO_OLD, UNRELATED }

    /** A copy that cannot be merged: too old to carry uids, or sharing no row with this book (another book). */
    class Refused(val why: Why) : IllegalArgumentException("merge refused: $why")

    data class Plan(
        val entries: Int = 0, val cash: Int = 0, val sales: Int = 0, val returns: Int = 0,
        val cheques: Int = 0, val bills: Int = 0, val invoices: Int = 0, val adjustments: Int = 0,
        val orders: Int = 0, val staffPayments: Int = 0, val loyalty: Int = 0, val shifts: Int = 0,
        val parties: Int = 0, val products: Int = 0,
        /** Rows both copies have that the copy holds differently: this book keeps its own. */
        val changed: Int = 0,
        /** New rows whose number was already used here, given the next free one. */
        val renumbered: Int = 0,
        /** Cheques cleared, or orders received, on both copies: this book's payment or bill stays, the copy's goes to the Recycle Bin (H7-04). */
        val twice: Int = 0,
        /** Tickets whose goods both copies took back, more than was sold: both returns come in, and the owner is told (H7-04). */
        val overReturned: Int = 0,
        /** Shared cheques that end as bounced here by this merge: marked so, or the copy's payment for one put in the Recycle Bin (H8-06). */
        val bounced: Int = 0,
        /** Cheques cleared here whose clearing the copy took back: pending here too, their payment in the Recycle Bin (B-10). */
        val takenBack: Int = 0,
        /** The copy's shop name, when it is not this book's (said, not refused: a shop may be renamed). */
        val otherShop: String? = null
    ) {
        val others: Int get() = returns + cheques + bills + invoices + adjustments + orders + staffPayments + loyalty + shifts
        val rows: Int get() = entries + cash + sales + others
        val none: Boolean get() = rows == 0 && parties == 0 && products == 0 && twice == 0 && bounced == 0 && takenBack == 0
    }

    /** What a merge would add, in the app's words, one line each — the phone and the computer say it alike. */
    fun lines(plan: Plan, words: Words): List<String> = buildList {
        add(words.text(W.merge_preview, plan.entries, plan.cash, plan.sales, plan.others, plan.parties, plan.products))
        if (plan.changed > 0) add(words.text(W.merge_changed, plan.changed))
        if (plan.twice > 0) add(words.text(W.merge_written_twice, plan.twice))
        if (plan.bounced > 0) add(words.text(W.merge_cheque_bounced, plan.bounced))
        if (plan.takenBack > 0) add(words.text(W.merge_cheque_taken_back, plan.takenBack))
        if (plan.overReturned > 0) add(words.text(W.merge_returned_twice, plan.overReturned))
        plan.otherShop?.let { add(words.text(W.merge_other_shop, it)) }
        add(words.text(W.merge_not_carried))
    }

    /** Why a copy cannot be merged, as a word name. */
    fun refusalWord(e: Refused): String = if (e.why == Why.TOO_OLD) W.merge_too_old else W.merge_unrelated

    private fun norm(s: String?) = s.orEmpty().trim().lowercase().replace(Regex("[\\s\\p{Z}]+"), " ")
    private fun phone(s: String?) = Digits.phoneTail(s)
    // The shop's own smallest coin (24 Nov 2026, A5): a fixed 100 called two KWD amounts a fils apart the same.
    private fun money(v: Double) = Money.minor(v)
    private fun List<IdUid>.byUid(): Map<String, Long> = mapNotNull { r -> r.uid?.let { it to r.id } }.toMap()

    /**
     * A customer of the copy, found here: by uid, else (only when a row carries none) the same id and name, else the same
     * name and phone, else the one of that name when a phone is missing. Beyond the uid, a customer is never taken for a
     * supplier of the same name nor the other way round (the owner, 22 Dec 2026: they stay two accounts).
     */
    // Only customers still in the book are matched, and two blank phones are not "the same phone"
    // (21 Oct 2026, the critical review: two Aslams with no number became one, and a binned
    // customer took the copy's entries and was then purged with them). A name that is not one
    // person here is not guessed: the copy's customer comes in as their own.
    fun matchParty(p: Party, hereAll: List<Party>): Party? {
        val here = hereAll.filter { !it.isDeleted }
        val named = here.filter { norm(it.name) == norm(p.name) && it.isCustomer == p.isCustomer }
        // The same row by its uid first (8 Nov 2026 review, M8): a customer renamed on one device is still that
        // customer, not a new one with the old name's entries.
        return p.uid?.let { u -> here.firstOrNull { it.uid == u } }
            // Row numbers meet by chance: the next new customer gets the same one on each copy, so two Aslams with two
            // numbers became one man owing both debts (22 Dec 2026, H7-03).
            ?: named.firstOrNull {
                it.id == p.id && (it.uid == null || p.uid == null) &&
                    (phone(it.phone).isEmpty() || phone(p.phone).isEmpty() || phone(it.phone) == phone(p.phone))
            }
            ?: named.firstOrNull { phone(p.phone).isNotEmpty() && phone(it.phone) == phone(p.phone) }
            ?: named.singleOrNull()?.takeIf { phone(it.phone).isEmpty() || phone(p.phone).isEmpty() }
    }

    private suspend fun partiesHere(dao: KhataDao): List<Party> {
        val out = ArrayList<Party>()
        var after = 0L
        while (true) {
            val page = dao.partiesPageForBackup(after, 2_000)
            out += page
            if (page.size < 2_000) break
            after = page.last().id
        }
        return out
    }

    private class News(there: BackupCodec.ParsedBackup, val here: Here) {
        fun <T> fresh(rows: List<T>, uid: (T) -> String?, live: (T) -> Boolean, known: Map<String, Long>) =
            rows.filter { r -> val u = uid(r); u != null && u !in known && live(r) }
        /** The copy's second bill of an order both received (its id there, to the bill kept here), H7-04. */
        val secondBills: Map<Long, Long> = there.orders.filter { !it.isDeleted }
            .mapNotNull { o -> val kept = here.receivedOrders[o.uid] ?: return@mapNotNull null; o.billId?.let { it to kept } }.toMap()
            .filterKeys { id -> there.bills.any { it.id == id && it.uid != null && it.uid !in here.bills && !it.isDeleted } }
        /** The copy's clearing payment of a cheque that has its payment here, and the khata rows of [secondBills]. */
        private val reopenedThere: Map<Long, Long> by lazy {
            there.audit.filter { it.action == AuditAction.CHEQUE_REOPENED && it.refTable == "cheques" && it.refId != null }
                .groupBy({ it.refId!! }, { it.timestamp }).mapValues { (_, at) -> at.max() }
        }
        private val entriesThere by lazy { there.entries.associateBy { it.id } }
        /** Cheques cleared here whose own payment is in the copy's bin. */
        private val takenBackThere: Set<Long> by lazy {
            val binned = there.entries.filter { it.isDeleted }.mapNotNull { it.uid }.toHashSet()
            here.paidBy.filterValues { it in binned }.keys
        }
        /** Shared cheques whose word the merge takes from the copy (the copy's cheque, to the one here). */
        val chequesTaken: List<Pair<Cheque, Cheque>> = there.cheques.mapNotNull { c ->
            val mine = here.chequeRows[c.uid ?: return@mapNotNull null] ?: return@mapNotNull null
            if (!c.isDeleted && !mine.isDeleted && takesTheirs(c, mine, there)) c to mine else null
        }
        /** The copy's payments of cheques that stay bounced here (one in the bin here is still a bounced one). */
        private val bouncedEntries: Set<Long> = there.cheques.mapNotNull { c ->
            val mine = here.chequeRows[c.uid ?: return@mapNotNull null] ?: return@mapNotNull null
            c.ledgerEntryId?.takeIf { !c.isDeleted && c.status == ChequeStatus.CLEARED && mine.status == ChequeStatus.BOUNCED && !takesTheirs(c, mine, there) }
        }.toSet()
        private fun pays(entry: Long?): Boolean = entry?.let { entriesThere[it] }?.let { it.uid != null && (!it.isDeleted || it.uid in here.entries) } == true
        /**
         * Whether [theirs] stands and not [mine]: the heavier status ([ChequeStatus.weight]), unless one of the two books had
         * already answered the other's word. A cheque bounced, opened again and cleared is cleared: a copy made in between
         * still says bounced, and only repeats what this book moved on from. Who did what tells when it was opened again.
         */
        private fun takesTheirs(theirs: Cheque, mine: Cheque, there: BackupCodec.ParsedBackup): Boolean {
            if (theirs.status == mine.status) return false
            // A clearing taken back (B-10): its payment lies in the bin of the copy that took it back. That word stands over the other copy's
            // "cleared", whichever of the two is this book.
            if (theirs.status == ChequeStatus.PENDING) return mine.status == ChequeStatus.CLEARED && mine.id in takenBackThere
            if (theirs.status == ChequeStatus.CLEARED && mine.status == ChequeStatus.PENDING &&
                theirs.ledgerEntryId?.let { entriesThere[it] }?.uid in here.binnedEntries) return false
            if (mine.status == ChequeStatus.PENDING && mine.ledgerEntryId != null) return false
            // Cleared there with its payment gone: nothing to point at.
            if (theirs.status == ChequeStatus.CLEARED && !pays(theirs.ledgerEntryId)) return false
            fun answered(old: Cheque, reopened: Long?) = ChequeStatus.reopens(old.status) && reopened != null && reopened >= (old.settledAt ?: Long.MAX_VALUE)
            if (answered(theirs, here.reopened[mine.id])) return false
            if (answered(mine, reopenedThere[theirs.id])) return true
            return ChequeStatus.weight(theirs.status) > ChequeStatus.weight(mine.status)
        }
        private val secondEntries: Set<Long> = buildSet {
            addAll(bouncedEntries)
            there.cheques.forEach { c -> if (!c.isDeleted && c.uid in here.clearedCheques) c.ledgerEntryId?.let(::add) }
            val own = there.bills.filter { it.id in secondBills }.mapNotNull { it.ledgerEntryId }.toSet()
            addAll(own)
            there.entries.forEach { e -> if (e.id in own) e.pairedEntryId?.let(::add) }
        }
        val entries = fresh(there.entries.filter { it.id !in secondEntries }, { it.uid }, { !it.isDeleted }, here.entries)
        /** Written into the Recycle Bin here: one cheque is paid once, and the owner can still see and restore the other. */
        val binnedEntries = fresh(there.entries.filter { it.id in secondEntries }, { it.uid }, { !it.isDeleted }, here.entries)
        /** Cheques and orders, not rows: what the owner is told. */
        val twice: Int = there.cheques.count { c -> !c.isDeleted && c.uid in here.clearedCheques && binnedEntries.any { it.id == c.ledgerEntryId } } + secondBills.size
        val bounced: Int = chequesTaken.count { (c, _) -> c.status == ChequeStatus.BOUNCED } + binnedEntries.count { it.id in bouncedEntries }
        val takenBack: Int = chequesTaken.count { (c, _) -> c.status == ChequeStatus.PENDING }
        val cash = fresh(there.cash, { it.uid }, { !it.isDeleted }, here.cash)
        val cheques = fresh(there.cheques, { it.uid }, { !it.isDeleted }, here.cheques)
        val bills = fresh(there.bills.filter { it.id !in secondBills }, { it.uid }, { !it.isDeleted }, here.bills)
        val binnedBills = there.bills.filter { it.id in secondBills }
        val invoices = fresh(there.invoices, { it.uid }, { !it.isDeleted }, here.invoices)
        // A posted customer ticket comes only with its khata row (22 Oct 2026, the review: one whose row was in the
        // copy's bin arrived with none, was counted as a walk-in's — its goods out of stock — and its credit nowhere).
        private val liveEntries = there.entries.filter { !it.isDeleted }.map { it.id }.toHashSet()
        val sales = fresh(there.sales, { it.uid }, { s ->
            !s.isDeleted && (s.status != SaleStatus.HELD || s.jobState != null) &&
                (s.status != SaleStatus.DONE || s.partyId == null || s.ledgerEntryId == null || s.ledgerEntryId in liveEntries)
        }, here.sales)
        val returns = fresh(there.returns, { it.uid }, { !it.isDeleted }, here.returns)
        val adjustments = fresh(there.adjustments, { it.uid }, { !it.isDeleted }, here.adjustments)
        val orders = fresh(there.orders, { it.uid }, { !it.isDeleted }, here.orders)
        val staffPayments = fresh(there.staffPayments, { it.uid }, { !it.isDeleted }, here.staffPayments)
        val loyalty = fresh(there.loyalty, { it.uid }, { !it.isDeleted }, here.loyalty)
        val shifts = fresh(there.shifts, { it.uid }, { true }, here.shifts)
    }

    private class Here(
        val entries: Map<String, Long>, val cash: Map<String, Long>, val cheques: Map<String, Long>, val bills: Map<String, Long>,
        val invoices: Map<String, Long>, val sales: Map<String, Long>, val returns: Map<String, Long>, val adjustments: Map<String, Long>,
        val orders: Map<String, Long>, val staffPayments: Map<String, Long>, val loyalty: Map<String, Long>, val shifts: Map<String, Long>,
        /** Cheques here whose payment stands in the khata, and orders whose bill does (to that bill). */
        val clearedCheques: Set<String?>, val receivedOrders: Map<String?, Long>,
        /** Every cheque here, by uid; and when each was last opened again after a bounce or a cancel. */
        val chequeRows: Map<String, Cheque>, val reopened: Map<Long, Long>,
        /** The uids of the entries in the bin here, and of each cleared cheque's payment (by the cheque's id here). */
        val binnedEntries: Set<String?>, val paidBy: Map<Long, String>
    )

    private suspend fun here(dao: KhataDao) = Here(
        dao.entryUids().byUid(), dao.cashUids().byUid(), dao.chequeUids().byUid(), dao.billUids().byUid(),
        dao.invoiceUids().byUid(), dao.saleUids().byUid(), dao.returnUids().byUid(), dao.adjustmentUids().byUid(),
        dao.orderUids().byUid(), dao.staffPaymentUids().byUid(), dao.loyaltyUids().byUid(), dao.shiftUids().byUid(),
        dao.allChequesForBackup().filter { c -> !c.isDeleted && c.uid != null && c.ledgerEntryId?.let { dao.getEntry(it) }?.isDeleted == false }.map { it.uid }.toSet(),
        dao.allOrdersForBackup().filter { o -> !o.isDeleted && o.uid != null && o.billId?.let { dao.getBill(it) }?.isDeleted == false }.associate { it.uid to it.billId!! },
        dao.allChequesForBackup().mapNotNull { c -> c.uid?.let { it to c } }.toMap(), dao.chequesReopened().associate { it.id to it.at },
        dao.binnedEntryUids().toHashSet(),
        dao.allChequesForBackup().filter { !it.isDeleted && it.status == ChequeStatus.CLEARED }
            .mapNotNull { c -> c.ledgerEntryId?.let { dao.getEntry(it) }?.uid?.let { c.id to it } }.toMap()
    )

    /**
     * The customers the new rows point at, and the copy's live ones this book lacks. One in this book's own bin is not
     * lacking: deleted here since the copy was made, he came back as a second, empty account of the same name (BC-3016).
     */
    private fun partiesWanted(n: News, there: BackupCodec.ParsedBackup, binnedHere: Set<String>): Set<Long> =
        ((n.entries + n.binnedEntries).map { it.partyId } + n.cheques.map { it.partyId } + (n.bills + n.binnedBills).map { it.partyId } + n.sales.mapNotNull { it.partyId } +
            n.returns.mapNotNull { it.partyId } + n.orders.map { it.partyId } + n.loyalty.map { it.partyId } +
            there.parties.filter { !it.isDeleted && it.uid !in binnedHere }.map { it.id }).toSet()

    private fun binned(here: List<Party>): Set<String> = here.filter { it.isDeleted }.mapNotNullTo(HashSet()) { it.uid }

    /**
     * A product of the copy, found here: the same row by its uid first, as a customer is, then by its name. By the name
     * alone (until 23 Dec 2026, BC-3016) one renamed on either device since the copy was made came in as a second product,
     * and the copy's sales of it were taken from a stock nobody had bought.
     */
    private class Shelf(here: List<Product>) {
        private val byUid = here.filter { it.uid != null }.associateBy { it.uid }
        private val byKey = here.associateBy { it.nameKey }
        fun find(p: Product): Product? = p.uid?.let { byUid[it] } ?: byKey[p.nameKey]
    }

    /** The products the new rows point at, and the copy's live ones this book lacks (one in the bin here is not lacking). */
    private fun productsWanted(n: News, there: BackupCodec.ParsedBackup, shelf: Shelf): Set<Long> {
        val newEntryIds = (n.entries + n.binnedEntries).map { it.id }.toSet()
        val newBillIds = (n.bills + n.binnedBills).map { it.id }.toSet()
        val newSaleIds = n.sales.map { it.id }.toSet()
        val newReturnIds = n.returns.map { it.id }.toSet()
        val newOrderIds = n.orders.map { it.id }.toSet()
        return ((n.entries + n.binnedEntries).mapNotNull { it.productId } +
            there.entryItems.filter { it.entryId in newEntryIds }.mapNotNull { it.productId } +
            there.billItems.filter { it.billId in newBillIds }.mapNotNull { it.productId } +
            there.saleItems.filter { it.saleId in newSaleIds }.mapNotNull { it.productId } +
            there.returnItems.filter { it.returnId in newReturnIds }.mapNotNull { it.productId } +
            there.orderItems.filter { it.orderId in newOrderIds }.mapNotNull { it.productId } +
            n.adjustments.map { it.productId } +
            there.products.filter { !it.isDeleted && shelf.find(it)?.isDeleted != true }.map { it.id }).toSet()
    }

    /** What a merge would add, said before anything is written; refuses a copy it cannot merge. */
    suspend fun plan(dao: KhataDao, copy: BackupCodec.ParsedBackup, shopHere: String?): Plan {
        // A merge reads every row of the copy: a big copy read a page at a time is read whole for it (17 Nov 2026, L001).
        val there = BackupCodec.listed(copy)
        if (there.version < 12) throw Refused(Why.TOO_OLD)
        val h = here(dao)
        val sharedRows = there.entries.count { it.uid in h.entries } + there.cash.count { it.uid in h.cash } + there.sales.count { it.uid in h.sales }
        val bookHasRows = h.entries.isNotEmpty() || h.cash.isNotEmpty() || h.sales.isNotEmpty()
        val copyHasRows = there.entries.isNotEmpty() || there.cash.isNotEmpty() || there.sales.isNotEmpty()
        if (sharedRows == 0 && bookHasRows && copyHasRows) throw Refused(Why.UNRELATED)
        val n = News(there, h)
        val partiesHere = partiesHere(dao)
        val wantedParties = partiesWanted(n, there, binned(partiesHere))
        val newParties = there.parties.count { it.id in wantedParties && matchParty(it, partiesHere) == null }
        val shelf = Shelf(dao.allProductsForBackup())
        val wantedProducts = productsWanted(n, there, shelf)
        val newProducts = there.products.count { it.id in wantedProducts && shelf.find(it) == null }
        // Rows both have that the copy holds differently: counted, never applied.
        val entriesHere = HashMap<Long, LedgerEntry>()
        var after = 0L
        while (true) {
            val page = dao.entriesPageForBackup(after, 2_000)
            page.forEach { entriesHere[it.id] = it }
            if (page.size < 2_000) break
            after = page.last().id
        }
        val changedEntries = there.entries.count { t ->
            val id = t.uid?.let { h.entries[it] } ?: return@count false
            val e = entriesHere[id] ?: return@count false
            // Not the note: a merge writes the old number into a renumbered row's note.
            e.isDeleted != t.isDeleted || money(e.amount) != money(t.amount) || e.isGiven != t.isGiven || e.timestamp != t.timestamp
        }
        val cashById = dao.allCashForBackup().associateBy { it.id }
        val changedCash = there.cash.count { t ->
            val c = t.uid?.let { h.cash[it] }?.let { cashById[it] } ?: return@count false
            c.isDeleted != t.isDeleted || money(c.amount) != money(t.amount) || c.isIncome != t.isIncome
        }
        val salesById = dao.allSalesForBackup().associateBy { it.id }
        val changedSales = there.sales.count { t ->
            val s = t.uid?.let { h.sales[it] }?.let { salesById[it] } ?: return@count false
            s.status != t.status || s.isDeleted != t.isDeleted
        }
        return Plan(
            entries = n.entries.size, cash = n.cash.size, sales = n.sales.size, returns = n.returns.size,
            cheques = n.cheques.size, bills = n.bills.size, invoices = n.invoices.size, adjustments = n.adjustments.size,
            orders = n.orders.size, staffPayments = n.staffPayments.size, loyalty = n.loyalty.size, shifts = n.shifts.size,
            parties = newParties, products = newProducts, changed = changedEntries + changedCash + changedSales,
            twice = n.twice, bounced = n.bounced, takenBack = n.takenBack, overReturned = overReturned(dao, n, there),
            otherShop = there.businessName?.takeIf { !shopHere.isNullOrBlank() && it.isNotBlank() && norm(it) != norm(shopHere) }
        )
    }

    /** Shared tickets of which more would have come back than was sold once the copy's new returns are in (LiveSync.counterChecks' rule). */
    private suspend fun overReturned(dao: KhataDao, n: News, there: BackupCodec.ParsedBackup): Int {
        val coming = n.returns.filter { it.status == SaleStatus.DONE && it.saleId != null }
        if (coming.isEmpty()) return 0
        val sales = there.sales.associateBy { it.id }
        val lines = there.saleItems.associateBy { it.id }
        val itemsOf = there.returnItems.filter { !it.isDeleted }.groupBy { it.returnId }
        return coming.groupBy { it.saleId!! }.count { (saleId, returns) ->
            val hereId = sales[saleId]?.uid?.let { n.here.sales[it] } ?: return@count false
            val back = dao.returnedOfSale(hereId).associate { it.saleItemId to it.qty }
            val mine = dao.saleItems(hereId).associateBy { it.lineNo }
            returns.flatMap { itemsOf[it.id].orEmpty() }.filter { it.saleItemId != null }.groupBy { lines[it.saleItemId]?.lineNo }.any { (lineNo, items) ->
                val line = mine[lineNo] ?: return@any false
                (back[line.id] ?: 0.0) + items.sumOf { it.quantity } > line.quantity + 0.000001
            }
        }
    }

    /**
     * The merge itself — call it inside one transaction ([KhataDao.mergeBook]).
     * Returns what was added.
     */
    suspend fun apply(dao: KhataDao, copy: BackupCodec.ParsedBackup, shopHere: String?): Plan {
        val there = BackupCodec.listed(copy)
        val plan = plan(dao, there, shopHere)
        if (plan.none) return plan
        val h = here(dao)
        val work = Work(dao, there, h, News(there, h))
        work.who()
        work.what()
        work.bills()
        work.tickets()
        work.entries()
        work.cashbook()
        work.pointedForward()
        work.cheques()
        work.invoices()
        work.returns()
        work.theRest()
        return plan.copy(renumbered = work.renumbered)
    }

    /**
     * One merge at work: the copy's row ids mapped to this book's, filled step by step in [apply]'s order (each step needs those before it).
     * In steps since 23 Dec 2026: as one function it had outgrown what a compiled method may hold (64 KB), and no build could be made.
     */
    private class Work(private val dao: KhataDao, private val there: BackupCodec.ParsedBackup, private val h: Here, private val n: News) {
        var renumbered = 0
        private val now = System.currentTimeMillis()
        private val partyMap = HashMap<Long, Long>()
        private val productMap = HashMap<Long, Long>()
        private val staffMap = HashMap<Long, Long>()
        private val billMap = HashMap<Long, Long>()
        private val billItemMap = HashMap<Long, Long>()
        private val newBills = ArrayList<Pair<SupplierBill, Long>>()
        private val saleMap = HashMap<Long, Long>()
        private val saleItemMap = HashMap<Long, Long>()
        // Each of the copy's tickets by the number it bears HERE (BC-1331): a new one's, renumbered or not, and one both books have, as it is here.
        private val saleNumberHere = HashMap<Long, String>()
        private val newSales = ArrayList<Pair<Sale, Long>>()
        private val entryMap = HashMap<Long, Long>()
        private val cashMap = HashMap<Long, Long>()
        private val invoiceMap = HashMap<Long, Long>()
        // Each of the copy's returns by the number it bears HERE (BC-1331), as the tickets above.
        private val returnNumberHere = HashMap<Long, String>()

        // ---- Who: customers and suppliers ----
        suspend fun who() {
            val partiesHere = partiesHere(dao)
            val wantedParties = partiesWanted(n, there, binned(partiesHere))
            // A copy's card QR is kept unless this book already uses it (the same customer renamed here): then a new
            // one, as the token is unique in the book and a clash would stop the whole merge (22 Oct 2026).
            val tokensHere = partiesHere.mapNotNull { it.qrToken }.toMutableSet()
            // The same for the uid (22 Oct 2026, the review): a customer renamed here is not matched by name, and
            // came in a second time under the uid he already has here — two customers, one uid, which the
            // customer page and live sync both read as one.
            val partyUidsHere = partiesHere.mapNotNull { it.uid }.toMutableSet()
            for (p in there.parties) {
                val found = matchParty(p, partiesHere)
                when {
                    found != null -> partyMap[p.id] = found.id
                    p.id in wantedParties -> {
                        val token = p.qrToken?.takeIf { it !in tokensHere } ?: QrTag.newToken()
                        tokensHere += token
                        val uid = p.uid?.takeIf { it !in partyUidsHere } ?: Uid.next()
                        partyUidsHere += uid
                        partyMap[p.id] = dao.insertParty(p.copy(id = 0, photoPath = null, qrToken = token, uid = uid))
                    }
                }
            }
        }

        // ---- What: products (their main product set once all are in), staff ----
        suspend fun what() {
            val productsHere = dao.allProductsForBackup()
            val shelf = Shelf(productsHere)
            val wantedProducts = productsWanted(n, there, shelf)
            val addedProducts = ArrayList<Pair<Product, Long>>()
            val productUidsHere = productsHere.mapNotNull { it.uid }.toMutableSet()
            for (p in there.products) {
                if (p.id !in wantedProducts) continue
                val found = shelf.find(p)
                if (found != null) {
                    if (found.isDeleted) dao.restoreProduct(found.id)
                    productMap[p.id] = found.id
                } else {
                    val uid = p.uid?.takeIf { it !in productUidsHere } ?: Uid.next()
                    productUidsHere += uid
                    val id = dao.insertProduct(p.copy(id = 0, parentId = null, barcode = p.barcode?.takeIf { dao.productByBarcode(it) == null }, uid = uid))
                    productMap[p.id] = id
                    addedProducts += p to id
                }
            }
            for ((p, id) in addedProducts) {
                val parent = p.parentId?.let { productMap[it] } ?: continue
                dao.productById(id)?.let { dao.updateProduct(it.copy(parentId = parent)) }
            }
            val staffHere = dao.allStaffForBackup()
            val wantedStaff = n.staffPayments.map { it.staffId }.toSet() + n.sales.mapNotNull { it.soldBy }
            val staffUidsHere = staffHere.mapNotNull { it.uid }.toMutableSet()
            for (s in there.staff) {
                // The same person by his own identity first, still working here or not; by the name alone only one who still works
                // here (23 Dec 2026, H8-07: the pay of a new Imran went to the Imran removed last year, where nobody saw it).
                val found = s.uid?.let { u -> staffHere.firstOrNull { it.uid == u } }
                    ?: staffHere.firstOrNull { it.isActive && norm(it.name) == norm(s.name) }
                when {
                    found != null -> staffMap[s.id] = found.id
                    s.id in wantedStaff -> {
                        val uid = s.uid?.takeIf { it !in staffUidsHere } ?: Uid.next()
                        staffUidsHere += uid
                        // On the payroll only: a login comes from this book's owner, never with another book's PIN.
                        staffMap[s.id] = dao.insertStaff(s.copy(id = 0, uid = uid, role = null, pinHash = null, pinSalt = null))
                    }
                }
            }
        }

        // ---- Supplier bills and their lines (a batch is a bill line) ----
        suspend fun bills() {
            val itemsByBill = there.billItems.groupBy { it.billId }
            for (b in there.bills) {
                val sharedId = b.uid?.let { h.bills[it] } ?: continue
                billMap[b.id] = sharedId
                val mine = dao.billItems(sharedId).sortedBy { it.id }
                val theirs = itemsByBill[b.id].orEmpty().sortedBy { it.id }
                if (mine.size == theirs.size) theirs.zip(mine).forEach { (t, m) -> billItemMap[t.id] = m.id }
                else theirs.forEach { t -> mine.firstOrNull { m -> m.productName == t.productName && m.batchNumber == t.batchNumber }?.let { billItemMap[t.id] = it.id } }
            }
            for (b in n.bills + n.binnedBills) {
                val partyId = partyMap[b.partyId] ?: continue
                val kept = n.secondBills[b.id]
                val id = dao.insertBill(if (kept == null) b.copy(id = 0, partyId = partyId, ledgerEntryId = null)
                    else b.copy(id = 0, partyId = partyId, ledgerEntryId = null, isDeleted = true, deletedAt = now))
                billMap[b.id] = kept ?: id
                newBills += b to id
                // What the copy sold out of its own bill of a shared order was sold out of the one kept here (H7-04).
                val free = kept?.let { dao.billItems(it) }.orEmpty().toMutableList()
                for (i in itemsByBill[b.id].orEmpty().sortedBy { it.id }) {
                    val written = dao.insertBillItem(i.copy(id = 0, billId = id, productId = i.productId?.let { productMap[it] }))
                    val twin = free.firstOrNull { norm(it.productName) == norm(i.productName) && it.batchNumber == i.batchNumber }
                        ?: free.firstOrNull { norm(it.productName) == norm(i.productName) }
                    if (twin != null) free -= twin
                    billItemMap[i.id] = twin?.id ?: written
                }
            }
        }

        // ---- Counter tickets (before the khata and cashbook rows that point at them) ----
        suspend fun tickets() {
            val itemsBySale = there.saleItems.groupBy { it.saleId }
            for (s in there.sales) {
                val sharedId = s.uid?.let { h.sales[it] } ?: continue
                saleMap[s.id] = sharedId
                dao.getSale(sharedId)?.let { saleNumberHere[s.id] = it.saleNumber }
                val mine = dao.saleItems(sharedId).associateBy { it.lineNo }
                itemsBySale[s.id].orEmpty().forEach { t -> mine[t.lineNo]?.let { saleItemMap[t.id] = it.id } }
            }
            for (s in n.sales.sortedBy { it.id }) {
                var number = s.saleNumber
                var note = s.note
                // A job card's number stands on the slip in the customer's hand: one this book has already becomes the next, the old one in its note (BC-3851).
                if (s.jobState != null) {
                    if (number.isBlank() || dao.saleNumberUsed(number) > 0) {
                        note = listOfNotNull(note?.takeIf { it.isNotBlank() }, "↺ ${s.saleNumber}").joinToString(" · ")
                        number = JobCard.number(dao.highestJobNumber()); renumbered++
                    }
                } else if (s.status != SaleStatus.HELD && (number.isBlank() || dao.saleNumberUsed(number) > 0)) {
                    note = listOfNotNull(note?.takeIf { it.isNotBlank() }, "↺ ${s.saleNumber}").joinToString(" · ")
                    number = SaleNumber.next(dao.highestSaleNumber()); renumbered++
                }
                val id = dao.insertSale(s.copy(id = 0, saleNumber = number, note = note, partyId = s.partyId?.let { partyMap[it] }, ledgerEntryId = null, invoiceId = null,
                    soldBy = s.soldBy?.let { staffMap[it] }, jobAdvanceId = null))
                saleMap[s.id] = id
                saleNumberHere[s.id] = number
                newSales += s to id
                for (i in itemsBySale[s.id].orEmpty().sortedBy { it.lineNo }) {
                    saleItemMap[i.id] = dao.insertSaleItem(i.copy(id = 0, saleId = id, productId = i.productId?.let { productMap[it] }, billItemId = i.billItemId?.let { billItemMap[it] }))
                }
            }
        }

        // ---- Khata entries, with their goods lines; then the pairs between them ----
        suspend fun entries() {
            for (e in there.entries) e.uid?.let { h.entries[it] }?.let { entryMap[e.id] = it }
            val newEntries = ArrayList<Pair<LedgerEntry, Long>>()
            // An account that is a customer in one book and was made a supplier in the other: his cash is read by what he is
            // here, so a row of the copy takes the mark a type change gives it (KhataDao.changePartyType: BC-1578, BC-1577, BC-2904),
            // by the owner's answer here when it was asked.
            val customerHere = partiesHere(dao).associate { it.id to it.isCustomer }
            val customerThere = there.parties.associate { it.id to it.isCustomer }
            val carries = there.entryItems.mapTo(HashSet()) { it.entryId }
            val onBill = there.bills.mapNotNullTo(HashSet()) { it.ledgerEntryId }
            val onTicket = there.sales.mapNotNullTo(HashSet()) { it.ledgerEntryId }.apply { there.salePayments.mapNotNullTo(this) { it.ledgerEntryId } }
            val refunds = there.returns.mapNotNullTo(HashSet()) { it.refundEntryId }
            val onReturn = there.returns.mapNotNullTo(HashSet()) { it.ledgerEntryId }
            val onPaper = onBill + there.cheques.mapNotNull { it.ledgerEntryId } + there.installments.mapNotNull { it.ledgerEntryId }
            val answers = HashMap<Long, TypeAnswer>()
            suspend fun asHere(e: LedgerEntry, partyId: Long): LedgerEntry {
                val was = customerThere[e.partyId] ?: return e
                val now = customerHere[partyId] ?: return e
                if (was == now) return e
                val answer = answers.getOrPut(partyId) { TypeAnswer.of(dao.lastTypeChange(partyId)) }
                if (now && answer == TypeAnswer.SALE && !e.isGiven && EntryKind.of(e.entryKind) == EntryKind.MONEY) return e.copy(entryKind = EntryKind.PAID)
                if (EntryKind.of(e.entryKind) != EntryKind.NORMAL) return e
                // A ticket, its money, a cash sale with its cash and a return are a customer's by their own record.
                val counter = e.saleId != null || e.pairedEntryId != null && e.pairedEntryId !in onBill || e.id in onTicket || e.id in refunds
                // What only the owner's word makes a sale or a payment (KhataDao.markGivenBefore).
                val asked = e.isGiven && !e.isQarzeHasna && !counter && e.pairedEntryId == null && e.id !in onPaper
                val goodsBack = !e.isGiven && !e.isQarzeHasna && e.id in carries
                return when {
                    was && answer == TypeAnswer.PAYMENT && (asked || goodsBack && e.id !in onReturn) -> e.copy(entryKind = EntryKind.SUPPLIER)
                    // Sold to him, or brought back by him, while he was a customer there (BC-2624).
                    was && !e.isQarzeHasna && e.id !in refunds && (e.isGiven && e.pairedEntryId !in onBill || goodsBack && e.id !in onBill) -> e.copy(entryKind = EntryKind.SOLD)
                    was && !e.isGiven && e.id !in carries && e.id !in onBill -> e.copy(entryKind = EntryKind.PAID)
                    !was && answer == TypeAnswer.SALE && asked -> e.copy(entryKind = EntryKind.SOLD)
                    !was && !counter && e.id !in onReturn -> e.copy(entryKind = EntryKind.SUPPLIER,
                        paymentMethod = e.paymentMethod.takeUnless { !e.isGiven && it == PaymentMethod.CASH })
                    else -> e
                }
            }
            for (e in (n.entries + n.binnedEntries.map { it.copy(isDeleted = true, deletedAt = now) }).sortedBy { it.id }) {
                val partyId = partyMap[e.partyId] ?: continue
                var number = e.entryNumber
                var note = e.note
                if (number.isBlank() || dao.entryNumberUsed(number) > 0) {
                    if (number.isNotBlank()) note = listOfNotNull(note?.takeIf { it.isNotBlank() }, "↺ $number").joinToString(" · ")
                    number = EntryNumber.next(maxOf(dao.totalEntryCount(), dao.highestEntryNumber())); renumbered++
                }
                val id = dao.insertEntry(asHere(e, partyId).copy(
                    id = 0, partyId = partyId, entryNumber = number, note = note, pairedEntryId = null,
                    productId = e.productId?.let { productMap[it] }, billItemId = e.billItemId?.let { billItemMap[it] },
                    saleId = e.saleId?.let { saleMap[it] }
                ))
                entryMap[e.id] = id
                newEntries += e to id
            }
            for ((e, id) in newEntries) {
                val paired = e.pairedEntryId?.let { entryMap[it] } ?: continue
                dao.getEntry(id)?.let { dao.updateEntry(it.copy(pairedEntryId = paired)) }
            }
            val newEntryIds = newEntries.associate { (e, id) -> e.id to id }
            val lines = there.entryItems.filter { it.entryId in newEntryIds }.map { i ->
                i.copy(id = 0, entryId = newEntryIds.getValue(i.entryId), productId = i.productId?.let { productMap[it] }, billItemId = i.billItemId?.let { billItemMap[it] })
            }
            if (lines.isNotEmpty()) dao.insertEntryItems(lines)
        }

        // ---- Cashbook ----
        suspend fun cashbook() {
            for (c in there.cash) c.uid?.let { h.cash[it] }?.let { cashMap[c.id] = it }
            for (c in n.cash.sortedBy { it.id }) cashMap[c.id] = dao.insertCashEntry(c.copy(id = 0, saleId = c.saleId?.let { saleMap[it] }))
        }

        // ---- What pointed forward: a bill's and a ticket's khata row; a ticket's payments ----
        suspend fun pointedForward() {
            for ((b, id) in newBills) {
                val entry = b.ledgerEntryId?.let { entryMap[it] } ?: continue
                dao.getBill(id)?.let { dao.updateBill(it.copy(ledgerEntryId = entry)) }
            }
            val paymentsBySale = there.salePayments.groupBy { it.saleId }
            for ((s, id) in newSales) {
                val entry = s.ledgerEntryId?.let { entryMap[it] }
                val advance = s.jobAdvanceId?.let { entryMap[it] }
                if (entry != null || advance != null) dao.getSale(id)?.let { dao.updateSale(it.copy(ledgerEntryId = entry, jobAdvanceId = advance)) }
                for (p in paymentsBySale[s.id].orEmpty().sortedBy { it.id }) {
                    dao.insertSalePayment(p.copy(id = 0, saleId = id, ledgerEntryId = p.ledgerEntryId?.let { entryMap[it] }, cashEntryId = p.cashEntryId?.let { cashMap[it] }))
                }
            }
        }

        // ---- Cheques ----
        suspend fun cheques() {
            for (c in n.cheques) {
                val partyId = partyMap[c.partyId] ?: continue
                dao.insertCheque(c.copy(id = 0, partyId = partyId, ledgerEntryId = c.ledgerEntryId?.let { entryMap[it] }))
            }
            // A cheque both books have, that the copy settled (8 Nov review M41): its clearing payment came in as a new entry
            // above, so the cheque must say it is cleared and point at that entry — else clearing it here posts the same money
            // twice. One the copy says bounced takes this book's payment for it to the bin (the owner, 22 Dec 2026, H8-06).
            for ((c, mine) in n.chequesTaken) {
                val entry = if (c.status == ChequeStatus.CLEARED) c.ledgerEntryId?.let { entryMap[it] } ?: continue else null
                dao.updateCheque(mine.copy(status = c.status, settledAt = c.settledAt, ledgerEntryId = entry))
                if (c.status != ChequeStatus.BOUNCED && c.status != ChequeStatus.PENDING) continue
                mine.ledgerEntryId?.let { dao.getEntry(it) }?.takeIf { !it.isDeleted }?.let {
                    dao.softDeleteEntry(it.id, now)
                    dao.log(AuditAction.ENTRY_DELETED, Access.userName, "transactions", it.id)
                }
                dao.log(if (c.status == ChequeStatus.BOUNCED) AuditAction.CHEQUE_BOUNCED else AuditAction.CHEQUE_UNCLEARED, Access.userName, "cheques", mine.id, auditAmount(mine.amount))
            }
        }

        // ---- Invoices, then the tickets they were made from ----
        suspend fun invoices() {
            for (i in there.invoices) i.uid?.let { h.invoices[it] }?.let { invoiceMap[i.id] = it }
            val invoiceLines = there.invoiceItems.groupBy { it.invoiceId }
            // In id order, so a converted document's source (always the older row) is already in invoiceMap —
            // either shared (by uid) or just written; a source this book will never have (the copy's bin) is let go.
            for (inv in n.invoices.sortedBy { it.id }) {
                var number = inv.invoiceNumber
                if (number.isBlank() || dao.invoiceNumberUsed(number) > 0) {
                    number = dao.nextDocNumber(inv.kind); renumbered++
                }
                val source = inv.sourceDocId?.let { invoiceMap[it] }
                val id = dao.insertInvoice(inv.copy(
                    id = 0, invoiceNumber = number, sourceEntryId = inv.sourceEntryId?.let { entryMap[it] },
                    sourceDocId = source
                ))
                invoiceMap[inv.id] = id
                // The copy stepped this book's document on: here it is converted too (30 Oct 2026, the review — "stay as
                // here" left the quotation OPEN with a live sales order under it, and it could be converted a second
                // time into a second invoice for one deal). From a live state only (lesson 52).
                if (source != null) {
                    dao.getInvoice(source)?.takeIf { !it.isDeleted && DocStatus.isLive(it.status) }?.let {
                        dao.setDocStatus(source, DocStatus.CONVERTED, it.status)
                    }
                }
                for (l in invoiceLines[inv.id].orEmpty().sortedBy { it.id }) dao.insertInvoiceItem(l.copy(id = 0, invoiceId = id))
            }
            for ((s, id) in newSales) {
                val invoice = s.invoiceId?.let { invoiceMap[it] } ?: continue
                dao.getSale(id)?.let { dao.updateSale(it.copy(invoiceId = invoice)) }
            }
        }

        // ---- Returns and their lines ----
        suspend fun returns() {
            val returnLines = there.returnItems.groupBy { it.returnId }
            for (r in there.returns) {
                val sharedId = r.uid?.let { h.returns[it] } ?: continue
                dao.getReturn(sharedId)?.let { returnNumberHere[r.id] = it.returnNumber }
            }
            for (r in n.returns.sortedBy { it.id }) {
                var number = r.returnNumber
                var note = r.note
                if (number.isBlank() || dao.returnNumberUsed(number) > 0) {
                    note = listOfNotNull(note?.takeIf { it.isNotBlank() }, "↺ ${r.returnNumber}").joinToString(" · ")
                    number = ReturnNumber.next(dao.highestReturnNumber()); renumbered++
                }
                val id = dao.insertReturn(r.copy(
                    id = 0, returnNumber = number, note = note, saleId = r.saleId?.let { saleMap[it] }, partyId = r.partyId?.let { partyMap[it] },
                    ledgerEntryId = r.ledgerEntryId?.let { entryMap[it] }, refundEntryId = r.refundEntryId?.let { entryMap[it] },
                    refundCashId = r.refundCashId?.let { cashMap[it] }
                ))
                returnNumberHere[r.id] = number
                val items = returnLines[r.id].orEmpty().map { i ->
                    i.copy(id = 0, returnId = id, saleItemId = i.saleItemId?.let { saleItemMap[it] }, productId = i.productId?.let { productMap[it] },
                        billItemId = i.billItemId?.let { billItemMap[it] })
                }
                if (items.isNotEmpty()) dao.insertReturnItems(items)
            }
        }

        // ---- Stock corrections, purchase orders, staff pay, points, shifts ----
        suspend fun theRest() {
            for (a in n.adjustments) {
                val productId = productMap[a.productId] ?: continue
                dao.insertAdjustment(a.copy(id = 0, productId = productId, billItemId = a.billItemId?.let { billItemMap[it] }))
            }
            val orderLines = there.orderItems.groupBy { it.orderId }
            for (o in n.orders.sortedBy { it.id }) {
                val partyId = partyMap[o.partyId] ?: continue
                var number = o.orderNumber
                var note = o.note
                if (number.isBlank() || dao.orderNumberUsed(number) > 0) {
                    note = listOfNotNull(note?.takeIf { it.isNotBlank() }, "↺ ${o.orderNumber}").joinToString(" · ")
                    number = OrderNumber.next(dao.highestOrderNumber()); renumbered++
                }
                val id = dao.insertOrder(o.copy(id = 0, orderNumber = number, note = note, partyId = partyId, billId = o.billId?.let { billMap[it] }))
                val items = orderLines[o.id].orEmpty().map { it.copy(id = 0, orderId = id, productId = it.productId?.let { p -> productMap[p] }) }
                if (items.isNotEmpty()) dao.insertOrderItems(items)
            }
            for (p in n.staffPayments) {
                val staffId = staffMap[p.staffId] ?: continue
                dao.insertStaffPayment(p.copy(id = 0, staffId = staffId))
            }
            // A points row's kind is read from its note, which bears its ticket's or its return's number (BC-1271, BC-1321): written with the number
            // that ticket or return bears HERE (BC-1331, 16 Dec 2026, batch F3), or a renumbered one's rows kept the old number, the points cards
            // misread them, voiding the merged return gave nothing back and the ticket's spent points were not found. In this same transaction.
            val notes = LoyaltyNotes(there, saleNumberHere, returnNumberHere)
            for (l in n.loyalty) {
                val partyId = partyMap[l.partyId] ?: continue
                dao.insertLoyalty(l.copy(id = 0, partyId = partyId, saleId = l.saleId?.let { saleMap[it] }, note = notes.here(l)))
            }
            for (s in n.shifts) dao.insertShift(s.copy(id = 0))
        }
    }

    /**
     * The note a copy's points row bears here (BC-1331). The rows' kinds live in their notes (no schema change): a ticket's own rows bear its
     * number and its id; a return's rows its return number and its ticket's id ([KhataDao.postReturn]); a void's floor row the voided ticket's
     * number and no id ([KhataDao.voidSale]). When the merge gave that ticket or return another number here, the row takes it; any other note
     * (the owner's own words) is kept as it is. Each row is matched to its own ticket or return by the copy's ids, never by the text alone, so a
     * chain of renumbers (the copy's S-000001 became S-000003 while its own S-000003 became S-000005) cannot map a row twice.
     */
    internal class LoyaltyNotes(there: BackupCodec.ParsedBackup, private val saleNumberHere: Map<Long, String>, private val returnNumberHere: Map<Long, String>) {
        private val sales = there.sales.associateBy { it.id }
        private val returnsByTicket = there.returns.filter { it.saleId != null }.associateBy { it.saleId!! to it.returnNumber }
        private val salesByPartyNumber = there.sales.filter { it.partyId != null }.associateBy { it.partyId!! to it.saleNumber }

        fun here(l: LoyaltyEntry): String? {
            val note = l.note ?: return null
            if (note.isBlank()) return note
            val saleId = l.saleId
            if (saleId != null) {
                returnsByTicket[saleId to note]?.let { r -> return returnNumberHere[r.id] ?: note }
                val s = sales[saleId] ?: return note
                return if (s.saleNumber == note) saleNumberHere[s.id] ?: note else note
            }
            val voided = salesByPartyNumber[l.partyId to note] ?: return note
            return saleNumberHere[voided.id] ?: note
        }
    }

    /** The audit row's detail: what came in. */
    fun detail(done: Plan): String =
        "entries ${done.entries} · cash ${done.cash} · sales ${done.sales} · other ${done.others} · parties ${done.parties} · products ${done.products} · renumbered ${done.renumbered}" +
            (if (done.twice > 0) " · twice ${done.twice}" else "") + (if (done.bounced > 0) " · bounced ${done.bounced}" else "")
}
