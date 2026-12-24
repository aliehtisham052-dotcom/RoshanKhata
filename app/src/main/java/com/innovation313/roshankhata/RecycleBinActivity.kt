package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.BillPhoto
import com.innovation313.roshankhata.data.Businesses
import com.innovation313.roshankhata.data.Cheque
import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.Scheme
import com.innovation313.roshankhata.data.SupplierBill
import com.innovation313.roshankhata.data.totals
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.DriveBackup
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.string
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.RecycleBinRule
import com.innovation313.roshankhata.data.binSweep
import com.innovation313.roshankhata.ui.BinAdapter
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.BinItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted

/**
 * Recycle Bin — nothing is destroyed on delete. Items sit here until the
 * owner restores them, empties the bin, or the retention window lapses —
 * except a deleted account (customer or supplier) and its entries, which
 * stay until the owner deletes that account forever and answers the second
 * question (D54, 3 Dec 2026; RecycleBinRule).
 */
class RecycleBinActivity : BaseActivity() {

    companion object {
        /** Single entries and the other kinds older than this are purged automatically on open; accounts never (D54). */
        const val RETENTION_DAYS = RecycleBinRule.RETENTION_DAYS
        private const val DAY_MS = RecycleBinRule.DAY_MS
    }

    private lateinit var adapter: BinAdapter
    private lateinit var tvEmpty: TextView

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_recycle_bin)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        tvEmpty = findViewById(R.id.tvBinEmpty)

        adapter = BinAdapter(
            onRestore = { item -> confirmRestore(item) },
            onDeleteForever = { item -> confirmDeleteForever(item) }
        )
        val rv: RecyclerView = findViewById(R.id.rvBin)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        findViewById<MaterialButton>(R.id.btnEmptyBin).setOnClickListener { confirmEmptyBin() }
        purgeExpired()
        observeBin()
    }

    private fun purgeExpired() {
        AppScope.launch {
            val clock = System.currentTimeMillis()
            // Counted from the book's own newest entry when the clock reads later than that (22 Dec 2026, H3-03, the
            // computer's rule since 21 Oct): a clock that jumped years ahead emptied the bin as it was opened. A book that
            // cannot be read is not swept.
            val newest = runCatching { dao.lastEntryActivity() }.getOrNull() ?: return@launch
            val now = com.innovation313.roshankhata.data.DeviceClock.binNow(clock, newest)
            val cutoff = RecycleBinRule.cutoff(now)
            // The cashbook lines, cheques, bills and documents the bin lists since 8 Nov 2026 were binned for months
            // before it showed them: their 30 days start the first time the bin is opened with this version, so
            // nothing the owner never saw is swept (binKindsDue).
            val kindsDue = binKindsDue(clock, now)
            // Photos of what is purged go too (BillPhoto.purgingOrphans). A deleted account and its entries are never
            // swept (D54, 3 Dec 2026): binSweep takes single entries and the other kinds only, the computer's rule too.
            BillPhoto.purgingOrphans(applicationContext, dao) {
                dao.binSweep(cutoff, kindsDue)
            }
            // Rows purged for good make the book smaller: the automatic Drive backup compares against it as it is
            // now (21 Dec 2026 review, M2, BC-1572), never skipped without a word for the owner's own purge.
            runCatching { DriveBackup.ownerShrank(applicationContext, dao) }
        }
    }

    /**
     * True once 30 days have passed since this shop's bin first listed the five newer kinds (written the first time
     * it is opened). Per shop; a device-only note, not part of the book. [clock] is what the phone's clock says, [now] the
     * moment the sweep counts from; a first time noted by a clock that ran ahead is noted again.
     */
    private fun binKindsDue(clock: Long, now: Long): Boolean {
        val prefs = applicationContext.getSharedPreferences("bin_kinds" + Businesses.suffix(this), MODE_PRIVATE)
        val since = prefs.getLong("since", 0L)
        if (since == 0L || since > clock) {
            prefs.edit().putLong("since", clock).apply()
            return false
        }
        return now - since >= RETENTION_DAYS * DAY_MS
    }

    /** The newer kinds, read together so one list is built from all seven (combine takes five flows at a time). */
    private class Newer(val cheques: List<Cheque>, val bills: List<SupplierBill>, val docs: List<Invoice>, val schemes: List<Scheme>)

    private fun observeBin() {
        lifecycleScope.launch {
            val older = combine(
                dao.observeDeletedParties(),
                dao.observeDeletedEntries(),
                dao.observeDeletedCash()
            ) { parties, entries, cash -> Triple(parties, entries, cash) }
            val newer = combine(
                dao.observeDeletedCheques(),
                dao.observeDeletedBills(),
                dao.observeDeletedInvoices(),
                dao.observeDeletedSchemes()
            ) { cheques, bills, docs, schemes -> Newer(cheques, bills, docs, schemes) }
            combine(older, newer) { a, b -> a to b }
                .collectLatest { (first, more) ->
                    val (parties, entries, cash) = first
                    // Each name asked for once, not once a row (22 Dec 2026, P5-45: a bin of 800 rows read 800 names).
                    val names = HashMap<Long, String>()
                    suspend fun nameOf(id: Long) = names[id] ?: dao.getPartyName(id).orEmpty().also { names[id] = it }

                    // One read for every account's figures (BC-2504), not two for each.
                    val figures = if (parties.isEmpty()) emptyMap() else dao.binnedPartyFigures().associateBy { it.partyId }
                    val partyItems = parties.map { p ->
                        BinItem.DeletedParty(
                            id = p.id,
                            name = p.name,
                            phone = p.phone,
                            balance = figures[p.id]?.balance ?: 0.0,
                            entryCount = figures[p.id]?.entryCount ?: 0,
                            deletedAt = p.deletedAt ?: 0L
                        )
                    }

                    val entryItems = entries.map { e ->
                        BinItem.DeletedEntry(
                            id = e.id,
                            partyName = nameOf(e.partyId),
                            amount = e.amount,
                            isGiven = e.isGiven,
                            entryNumber = e.entryNumber,
                            deletedAt = e.deletedAt ?: 0L
                        )
                    }

                    val cashItems = cash.map { c ->
                        BinItem.DeletedCash(c.id, c.isIncome, c.amount, c.category, c.note, c.deletedAt ?: 0L)
                    }
                    val chequeItems = more.cheques.map { c ->
                        BinItem.DeletedCheque(
                            c.id, nameOf(c.partyId), c.amount, c.isReceived, c.chequeNumber, c.deletedAt ?: 0L
                        )
                    }
                    val billItems = more.bills.map { b ->
                        BinItem.DeletedBill(b.id, nameOf(b.partyId), b.billNumber, b.totalAmount, b.deletedAt ?: 0L)
                    }
                    val docItems = more.docs.map { d ->
                        BinItem.DeletedDoc(d.id, d.kind, d.invoiceNumber, d.customerName, d.totals(dao.invoiceItems(d.id)).grandTotal, d.deletedAt ?: 0L)
                    }
                    val schemeItems = more.schemes.map { sc -> BinItem.DeletedScheme(sc.id, sc.name, sc.company, 0L) }

                    val all = (partyItems + entryItems + cashItems + chequeItems + billItems + docItems + schemeItems)
                        .sortedByDescending { it.deletedAt }
                    adapter.submit(all)
                    tvEmpty.visibility = if (all.isEmpty()) View.VISIBLE else View.GONE
                    // Nothing to empty, no button for it (22 Dec 2026, P5-39).
                    findViewById<View>(R.id.btnEmptyBin).visibility = if (all.isEmpty()) View.GONE else View.VISIBLE
                }
        }
    }

    private fun confirmRestore(item: BinItem) {
        lifecycleScope.launch {
            // The other half of a cash sale, binned too, comes back with it: said before it does (3 Nov 2026 audit, M13).
            val pair = (item as? BinItem.DeletedEntry)?.let { withContext(Dispatchers.IO) { runCatching { dao.binnedPairOf(it.id) }.getOrNull() } }
            if (isFinishing || isDestroyed) return@launch
            val message = when (item) {
                is BinItem.DeletedParty -> getString(R.string.restore_party_confirm, Format.isolate(item.name))
                is BinItem.DeletedEntry -> getString(R.string.restore_entry_confirm) +
                    (pair?.let { "\n\n" + getString(R.string.restore_pair_too, it.entryNumber) } ?: "")
                is BinItem.DeletedCash -> getString(R.string.bin_restore_cash_confirm)
                is BinItem.DeletedCheque -> getString(R.string.bin_restore_cheque_confirm)
                is BinItem.DeletedBill -> getString(R.string.bin_restore_bill_confirm)
                is BinItem.DeletedDoc -> getString(R.string.bin_restore_doc_confirm)
                is BinItem.DeletedScheme -> getString(R.string.bin_restore_scheme_confirm)
            }

            MaterialAlertDialogBuilder(this@RecycleBinActivity)
                .setTitle(R.string.restore)
                .setMessage(message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.restore) { _, _ -> restore(item) }
                .show()
        }
    }

    /**
     * AppScope: restoring a party is two writes, and the halfway state is the
     * one that would frighten a shopkeeper most — the customer back on the
     * list with an empty ledger, every entry still in the bin, looking
     * exactly like their history had been lost.
     */
    private fun restore(item: BinItem) {
        AppScope.launch {
            // A kind the bin cannot bring back safely says why (blocked) instead of "Restored".
            // Each kind undoes exactly what its own delete did (KhataDao: the bin section): a customer comes back with
            // the entries swept in with him; an entry with the binned other half of its cash sale (3 Nov 2026 audit,
            // M13), never into a ledger whose customer is still in the bin. Who brought it back is written down by the
            // DAO in the same transaction, only when it really came back (L75; one rule with the computer since
            // 17 Nov 2026, BC-222).
            val back = dao.restoreFromBin(tableOf(item), item.id, (item as? BinItem.DeletedParty)?.deletedAt)
            val reason: Int? = when {
                back -> null
                item is BinItem.DeletedCheque -> R.string.bin_restore_cheque_blocked
                item is BinItem.DeletedBill -> R.string.bin_restore_bill_blocked
                // A customer or an entry too (22 Dec 2026, P5-25): gone meanwhile, by live sync or a purge, it was told
                // as "Restored" and was nowhere.
                else -> R.string.bin_restore_gone
            }
            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) {
                    if (reason == null) {
                        Toast.makeText(this@RecycleBinActivity, R.string.restored, Toast.LENGTH_SHORT).show()
                    } else {
                        MaterialAlertDialogBuilder(this@RecycleBinActivity)
                            .setTitle(R.string.restore)
                            .setMessage(reason)
                            .setPositiveButton(R.string.ok, null)
                            .show()
                    }
                }
            }
        }
    }

    /** The table a bin row came from, as the audit log names it. */
    private fun tableOf(item: BinItem): String = when (item) {
        is BinItem.DeletedParty -> com.innovation313.roshankhata.data.BinTable.PARTIES
        is BinItem.DeletedEntry -> com.innovation313.roshankhata.data.BinTable.ENTRIES
        is BinItem.DeletedCash -> com.innovation313.roshankhata.data.BinTable.CASH
        is BinItem.DeletedCheque -> com.innovation313.roshankhata.data.BinTable.CHEQUES
        is BinItem.DeletedBill -> com.innovation313.roshankhata.data.BinTable.BILLS
        is BinItem.DeletedDoc -> com.innovation313.roshankhata.data.BinTable.DOCUMENTS
        is BinItem.DeletedScheme -> com.innovation313.roshankhata.data.BinTable.SCHEMES
    }

    /**
     * Permanently remove one binned row.
     *
     * Named in the question rather than asked generically — "Delete Ali
     * Raza forever?" is a different sentence from "delete this?",
     * and the name is what lets someone catch a wrong tap before it is
     * irreversible. A party warns about its entries too, because they go
     * with it: the transactions table cascades on partyId, so this really
     * is the whole customer's history, not just the name row.
     */
    private fun confirmDeleteForever(item: BinItem) {
        val what = when (item) {
            is BinItem.DeletedParty -> item.name
            is BinItem.DeletedEntry -> item.entryNumber dot item.partyName
            is BinItem.DeletedCash -> listOf(item.category, Format.moneyLtr(item.amount)).filter { it.isNotBlank() }.dotted()
            is BinItem.DeletedCheque -> listOfNotNull(item.chequeNumber?.takeIf { it.isNotBlank() }, item.partyName.takeIf { it.isNotBlank() }, Format.moneyLtr(item.amount))
                .dotted()
            is BinItem.DeletedBill -> listOfNotNull(item.billNumber?.takeIf { it.isNotBlank() }, item.partyName.takeIf { it.isNotBlank() }, Format.moneyLtr(item.amount))
                .dotted()
            is BinItem.DeletedDoc -> item.number dot item.customerName
            is BinItem.DeletedScheme -> item.name
        }
        val message = when (item) {
            is BinItem.DeletedParty -> buildString {
                append(getString(R.string.delete_party_forever_confirm, what))
                // The one moment the figure matters most. Restoring is
                // reversible; this is not, and destroying a book that still
                // has money in it should require seeing the money first.
                if (Money.isNotZero(item.balance)) {
                    append("\n\n")
                    append(
                        getString(
                            if (Money.isPositive(item.balance)) R.string.bin_party_owed_to_me
                            else R.string.bin_party_i_owe,
                            Format.moneyLtr(item.balance)
                        )
                    )
                }
            }
            is BinItem.DeletedEntry, is BinItem.DeletedCash, is BinItem.DeletedCheque, is BinItem.DeletedBill,
            is BinItem.DeletedDoc, is BinItem.DeletedScheme -> getString(R.string.delete_entry_forever_confirm, what)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_forever)
            .setMessage(message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete_forever) { _, _ ->
                // An account is asked a second time, naming it with its balance and entries (D54, 3 Dec 2026): it
                // never leaves the bin by itself, so this is the one way it goes, and a wrong tap must be caught.
                if (item is BinItem.DeletedParty) confirmAccountForeverAgain(item) else deleteForever(item)
            }
            .show()
    }

    /**
     * The second question for an account (D54): its name, its balance in its side's words and how many entries go with
     * it, read again from the book (another device may have changed them since the list was drawn), off the main thread.
     */
    private fun confirmAccountForeverAgain(item: BinItem.DeletedParty) {
        lifecycleScope.launch {
            val figures = withContext(Dispatchers.IO) {
                runCatching { dao.binnedPartyBalance(item.id) to dao.binnedPartyEntryCount(item.id) }.getOrNull()
            } ?: (item.balance to item.entryCount)
            if (isFinishing || isDestroyed) return@launch
            MaterialAlertDialogBuilder(this@RecycleBinActivity)
                .setTitle(R.string.bin_account_forever_title)
                .setMessage(getString(R.string.bin_account_forever_second, Format.isolate(item.name), accountFigures(figures.first, figures.second)))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete_forever) { _, _ -> deleteForever(item) }
                .show()
        }
    }

    /** "owes Rs 500 · 12 entries", "settled · 3 entries": an account's balance in its side's words and its entry count. */
    private fun accountFigures(balance: Double, entries: Int): String {
        val side = when {
            !Money.isNotZero(balance) -> getString(R.string.bin_account_settled)
            Money.isPositive(balance) -> getString(R.string.bin_party_owed_to_me, Format.moneyLtr(balance))
            else -> getString(R.string.bin_party_i_owe, Format.moneyLtr(balance))
        }
        return side dot Digits.quantity(resources, R.plurals.bin_party_entries, entries, entries)
    }

    private fun deleteForever(item: BinItem) {
        // AppScope, like the other permanent deletions here: a hard
        // delete interrupted by the screen closing would leave the
        // row half-gone from the user's point of view.
        AppScope.launch {
            // A customer with supplier bills, cheques, plans or counter tickets is kept, and
            // said so (22 Oct 2026, the review: the screen said "deleted forever" either way).
            // Written down by the DAO in the same transaction, and only when it went (BC-222: a customer the bin
            // keeps was logged "deleted forever" too). L67: a customer's entries' RK numbers are not given out again.
            val gone = BillPhoto.purgingOrphans(applicationContext, dao) {
                dao.purgeFromBin(tableOf(item), item.id)
            }
            runCatching { DriveBackup.ownerShrank(applicationContext, dao) }
            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) {
                    if (gone) {
                        Toast.makeText(
                            this@RecycleBinActivity,
                            R.string.deleted_forever_done,
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        MaterialAlertDialogBuilder(this@RecycleBinActivity)
                            .setTitle(R.string.delete_forever)
                            // An account is kept for what stands on it; anything else had left the bin already (R2a-33, BC-3112).
                            .setMessage(if (item is BinItem.DeletedParty) R.string.bin_party_kept else R.string.bin_purge_gone)
                            .setPositiveButton(R.string.ok, null)
                            .show()
                    }
                }
            }
        }
    }

    private fun confirmEmptyBin() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.empty_bin)
            .setMessage(R.string.empty_bin_confirm)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete_forever) { _, _ -> confirmEmptyBinAccounts() }
            .show()
    }

    /**
     * Emptying the bin also deletes every account in it forever, so when it holds any the owner is asked a second time
     * with each one named, its balance and its entries (D54, 3 Dec 2026); a bin with no account empties at once.
     * Read off the main thread, fresh from the book.
     */
    private fun confirmEmptyBinAccounts() {
        lifecycleScope.launch {
            val accounts = withContext(Dispatchers.IO) {
                runCatching {
                    dao.observeDeletedParties().first().map { p ->
                        Format.name(p.name) dot accountFigures(dao.binnedPartyBalance(p.id), dao.binnedPartyEntryCount(p.id))
                    }
                }.getOrNull()
            }
            if (isFinishing || isDestroyed) return@launch
            // A bin that could not be read is not emptied on a guess.
            if (accounts == null) {
                MaterialAlertDialogBuilder(this@RecycleBinActivity)
                    .setTitle(R.string.empty_bin)
                    .setMessage(R.string.bin_read_failed)
                    .setPositiveButton(R.string.ok, null)
                    .show()
                return@launch
            }
            if (accounts.isEmpty()) { emptyBin(); return@launch }
            MaterialAlertDialogBuilder(this@RecycleBinActivity)
                .setTitle(R.string.bin_account_forever_title)
                .setMessage(getString(R.string.empty_bin_accounts_second) + "\n\n" + accounts.joinToString("\n"))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete_forever) { _, _ -> emptyBin() }
                .show()
        }
    }

    private fun emptyBin() {
        // AppScope: two permanent deletions, finished even if the
        // screen closes. The first takes only entries binned on their
        // own; a binned customer's entries go with him in the second
        // (the cascade), so a customer the bin keeps — his bills,
        // cheques, plans or counter tickets — keeps them too, and
        // comes back whole (22 Oct 2026, the review).
        AppScope.launch {
            // The cashbook lines, cheques, bills, documents and schemes first (a bill takes the entries it owned),
            // then the entries, then the customers, with its BIN_EMPTIED row: one rule with the computer (KhataDao.emptyBin).
            val kept = BillPhoto.purgingOrphans(applicationContext, dao) { dao.emptyBin() }
            runCatching { DriveBackup.ownerShrank(applicationContext, dao) }
            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) {
                    if (kept == 0) {
                        Toast.makeText(
                            this@RecycleBinActivity,
                            R.string.bin_emptied,
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        MaterialAlertDialogBuilder(this@RecycleBinActivity)
                            .setTitle(R.string.empty_bin)
                            .setMessage(Digits.string(resources, R.string.bin_emptied_kept, kept))
                            .setPositiveButton(R.string.ok, null)
                            .show()
                    }
                }
            }
        }
    }
}
