package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.ui.ReadFailed
import com.innovation313.roshankhata.ui.ChoiceSheet
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.written
import com.innovation313.roshankhata.data.string
import com.innovation313.roshankhata.data.DismissedDuplicate
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.PartyPhoto
import com.innovation313.roshankhata.ui.DuplicateDetector
import com.innovation313.roshankhata.ui.DuplicateGroupAdapter
import com.innovation313.roshankhata.ui.BalanceWords
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.ScreenInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.innovation313.roshankhata.ui.wideDot

/**
 * Records that may be the same customer, entered twice.
 *
 * This screen never merges anything by itself — it only groups and shows.
 * [DuplicateDetector] finds candidates by name and by phone; the owner picks
 * which record survives, reads a plain account of what moving everything
 * onto it means, and confirms before a single row changes.
 *
 * A merge is not the same shape of undo as a normal delete. The merged-away
 * party lands in the recycle bin like any other, but its entries do not go
 * with it — they already belong to the survivor by then — so restoring it
 * back out of the bin brings back an empty name, not a second ledger. That
 * is stated plainly in the confirm dialog rather than left for the owner to
 * discover later.
 */
class DuplicateCustomersActivity : BaseActivity() {

    private lateinit var adapter: DuplicateGroupAdapter
    private lateinit var tvEmpty: TextView

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_duplicate_customers)
        ScreenInsets.on(this)

        tvEmpty = findViewById(R.id.tvNoDuplicates)

        adapter = DuplicateGroupAdapter(onReview = { group -> reviewGroup(group) }, onNotSame = { group -> dismissGroup(group) })
        val rv: RecyclerView = findViewById(R.id.rvDuplicates)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
        // The first look is onResume's, which always follows: asked here too, the book was read and grouped twice.
    }

    /** A merge just run, or an entry added elsewhere, changes what is left to find. */
    override fun onResume() {
        super.onResume()
        refresh()
    }

    /** The look under way: a newer one (after a merge or a dismissal) takes its place, and never lands after it. */
    private var looking: Job? = null

    /**
     * Reads the book and groups it, all of it off the main thread (24-25 Nov 2026, the ANR audit, item 6): the
     * candidates, the dismissed keys and [DuplicateDetector.find] run on Dispatchers.Default; only the list is set
     * on the main thread. In [lifecycleScope], so a screen that is gone stops it; one at a time, so an older look
     * that finishes late cannot show a group a merge just removed.
     */
    private fun refresh() {
        looking?.cancel()
        looking = lifecycleScope.launch {
            // A read that fails is said, with Try again (23 Dec 2026, BC-3150).
            val (parties, dismissedKeys) = ReadFailed.read(this@DuplicateCustomersActivity, retry = { refresh() }) {
                dao.observePartiesWithBalance().first() to dao.getDismissedDuplicateKeys().toSet()
            } ?: return@launch
            val groups = withContext(Dispatchers.Default) {
                val candidates = parties.map {
                    DuplicateDetector.Candidate(
                        partyId = it.id,
                        name = it.name,
                        phone = it.phone,
                        isCustomer = it.isCustomer,
                        balance = it.balance
                    )
                }
                DuplicateDetector.find(candidates, dismissedKeys)
            }
            adapter.submitList(groups)
            tvEmpty.visibility = if (groups.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    /** Step 1: which record survives. Nothing is written yet. */
    private fun reviewGroup(group: DuplicateDetector.Group) {
        // Name on the card, phone and balance on the line beneath it (10 Oct).
        // This one changes the book, so a tap only marks a card and Next decides.
        // One a customer, one a supplier (H4-07): only the customer's account can be the one kept. His "I got" is money in
        // the drawer and a supplier's is not, so kept the other way round the cash of days already closed would change.
        val mixed = group.members.any { it.isCustomer } && group.members.any { !it.isCustomer }
        val mayStay = if (mixed) group.members.filter { it.isCustomer } else group.members
        val options = mayStay.map { m ->
            val phone = m.phone?.takeIf { it.isNotBlank() } ?: "—"
            ChoiceSheet.Option(
                Format.isolate(m.name),
                Format.ltr(phone) wideDot getString(if (m.isCustomer) R.string.customer else R.string.supplier) wideDot BalanceWords.line(this, m.balance),
                icon = R.drawable.ic_person, iconTint = R.color.tile_card_fg, tile = R.color.tile_card_bg
            )
        }
        ChoiceSheet.show(
            this, getString(R.string.duplicate_pick_primary_title), options, 0,
            message = getString(R.string.duplicate_pick_primary_message) +
                if (mixed) "\n\n" + getString(R.string.merge_different_kinds) else "",
            confirm = getString(R.string.duplicate_next),
            secondary = ChoiceSheet.Action(getString(R.string.duplicate_not_duplicate)) { dismissGroup(group) }
        ) { chosen -> confirmMerge(group, group.members.indexOf(mayStay[chosen])) }
    }

    /**
     * The owner has looked and these are different people. Recorded by the
     * group's current member-id set (see [DuplicateDetector.groupKey]) so it
     * stops being suggested — but only until something about the group
     * itself actually changes, which naturally produces a different key and
     * surfaces it again on its own.
     */
    private fun dismissGroup(group: DuplicateDetector.Group) {
        val key = DuplicateDetector.groupKey(group.members)
        lifecycleScope.launch {
            val kept = AppScope.written { dao.dismissDuplicate(DismissedDuplicate(key, System.currentTimeMillis())) }
            if (kept && !isFinishing && !isDestroyed) {
                Toast.makeText(this@DuplicateCustomersActivity, R.string.duplicate_dismissed, Toast.LENGTH_SHORT).show()
                refresh()
            }
        }
    }

    /** Step 2: a full account of what merging does, before it does it. */
    private fun confirmMerge(group: DuplicateDetector.Group, survivorIndex: Int) {
        val survivor = group.members[survivorIndex]
        val losers = group.members.filterIndexed { i, _ -> i != survivorIndex }

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.duplicate_merge_confirm_title, Format.isolate(survivor.name)))
            .setMessage(R.string.duplicate_merge_confirm_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.duplicate_merge_go) { _, _ ->
                runMerge(losers.map { it.partyId }, survivor.partyId, survivor.name)
            }
            .show()
    }

    /**
     * Runs on [AppScope] — the same reason [ProductsActivity.runLink] does.
     * A sweep across several rows, one @Transaction; leaving this screen the
     * instant after tapping Merge must not cut it off halfway.
     */
    private fun runMerge(loserIds: List<Long>, survivorId: Long, survivorName: String) {
        AppScope.launch {
            var merged = 0
            try {
                merged = dao.mergeParties(loserIds, survivorId)
                check(merged > 0) { "none merged" }
                // File IO, not part of the DB transaction — deliberately
                // after it succeeds, and harmless to repeat if this activity
                // were ever re-entered mid-way, since it is a no-op once the
                // survivor already has a photo or the loser's file is gone.
                // One left out (a customer made a supplier meanwhile) keeps his account and so his own photo.
                for (loserId in loserIds.filter { merged == loserIds.size || dao.getParty(it)?.isDeleted == true }) {
                    PartyPhoto.transferOnMerge(this@DuplicateCustomersActivity, loserId, survivorId)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(
                            this@DuplicateCustomersActivity,
                            R.string.duplicate_merge_failed,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                return@launch
            }

            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) {
                    Toast.makeText(
                        this@DuplicateCustomersActivity,
                        // Some folded in is not "failed" (23 Dec 2026, BC-3153): how many is said, and the list is read again.
                        if (merged == loserIds.size) getString(R.string.duplicate_merge_done, survivorName)
                        else Digits.string(resources, R.string.duplicate_merge_some, merged, loserIds.size, Format.isolate(survivorName)),
                        Toast.LENGTH_LONG
                    ).show()
                    refresh()
                }
            }
        }
    }
}
