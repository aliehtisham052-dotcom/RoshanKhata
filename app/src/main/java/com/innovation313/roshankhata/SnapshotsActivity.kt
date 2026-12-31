package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.data.Digits

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.Snapshots
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.RestoreSteps
import com.innovation313.roshankhata.ui.ScreenInsets
import kotlinx.coroutines.launch

/**
 * The way back to yesterday.
 *
 * The app has copied the ledger every day for months, kept seven, checked
 * each one before writing it — and had no screen to reach them from. That is
 * insurance with no claims desk, and it mattered most in the one case nothing
 * else covers: a database that will not open at all leaves the owner locked
 * out of a book that is sitting intact, seven times over, on their own phone.
 *
 * Nothing here goes through Room. The list is file names, and the restore is
 * a file copy, so this screen still works on the day the database is the
 * broken thing.
 */
class SnapshotsActivity : BaseActivity() {

    private lateinit var adapter: Adapter
    private lateinit var empty: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_snapshots)
        ScreenInsets.on(this)

        empty = findViewById(R.id.tvSnapshotsEmpty)
        adapter = Adapter()
        findViewById<RecyclerView>(R.id.rvSnapshots).apply {
            layoutManager = LinearLayoutManager(this@SnapshotsActivity)
            adapter = this@SnapshotsActivity.adapter
        }

        refresh()
        watchRestore()
    }

    /**
     * The daily copies' list, read off the main thread (3 Dec 2026, BC-630): Snapshots.list asks for the open shop
     * (preferences), lists the folder and reads each file's size — the StrictMode watch's DiskRead in 8 cases. It is
     * read on IO through LatestRender (the newest asking only, shown on the main thread, nothing once the screen is
     * gone) and shown exactly as before: the same rows, the empty words only when there is none. Until it comes (a few
     * ms) the screen shows its header and neither rows nor the empty words, which the layout already hides.
     *
     * The restore's order is untouched: the list takes no lock and never did (it reads names only, Snapshots.list), a
     * row takes no tap while a restore runs or its end waits to be read (the adapter's guard, read at the tap), and
     * the list after a restore that did not replace the book ([afterRun]) is asked only once Snapshots.run holds the
     * end, which Snapshots.startRestore sets after restore() has returned, every file renamed.
     */
    private val listing by lazy {
        com.innovation313.roshankhata.ui.LatestRender(lifecycleScope, kotlinx.coroutines.Dispatchers.IO)
    }

    private fun refresh() {
        val app = applicationContext
        listing.show(compute = { Snapshots.list(app) }) { items ->
            adapter.submit(items)
            empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun confirm(snapshot: Snapshots.Snapshot) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.snapshot_restore_title)
            .setMessage(
                getString(R.string.snapshot_restore_warning, if (snapshot.beforeRestore) Format.dateTime(snapshot.takenOn) else Format.dateOnly(snapshot.takenOn))
            )
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.snapshot_restore_action) { _, _ -> restore(snapshot) }
            .show()
    }

    /**
     * The restore with its steps on screen (2 Dec 2026, the ANR audit C2): it was a toast and then nothing until the
     * end, so Back and Home stayed open while the book was being replaced. Now the restore steps' dialog (RestoreSteps,
     * the backup restore's own) stands over the screen until the end, cannot be dismissed while the work runs, and
     * ticks each step when Snapshots.restore says it has finished: the copy checked, this book kept, the book replaced.
     *
     * The work and how far it came live in the process, not in this screen (the review of C2, M2: a turned screen
     * showed the list again and lost the end): Snapshots.startRestore runs it on the app's scope (IO, never the main
     * thread) and keeps the steps reached and the result in Snapshots.run; every screen built meanwhile shows the same
     * steps and the same end ([showRun]), and the end's button clears it. A second restore is not started while one is
     * shown. The book's lock is held while the book is copied and replaced (data first), so the dialog standing over
     * the screen is what keeps the owner from screens that would wait for it.
     */
    private fun restore(snapshot: Snapshots.Snapshot) {
        if (Snapshots.restoring || Snapshots.run.value != null) return
        Snapshots.startRestore(this, snapshot)
    }

    /** The dialog this screen shows for Snapshots.run, how many of its steps it has ticked, and whether its end is shown. */
    private var steps: RestoreSteps? = null
    private var ticked = 0
    private var ended = false

    /** Follows Snapshots.run for as long as this screen lives. */
    private fun watchRestore() {
        lifecycleScope.launch { Snapshots.run.collect { showRun(it) } }
    }

    private fun showRun(run: Snapshots.Run?) {
        if (run == null || isFinishing || isDestroyed) return
        val shown = steps ?: RestoreSteps.show(
            this, getString(R.string.snapshot_restoring),
            if (run.snapshot.beforeRestore) Format.dateTime(run.snapshot.takenOn) else Format.dateOnly(run.snapshot.takenOn),
            listOf(
                RestoreSteps.Step(getString(R.string.restore_step_checked), failed = getString(R.string.restore_step_checked_failed)),
                RestoreSteps.Step(getString(R.string.restore_step_kept), getString(R.string.restore_step_kept_why), failed = getString(R.string.restore_step_kept_failed)),
                RestoreSteps.Step(getString(R.string.restore_step_replaced), failed = getString(R.string.restore_step_replaced_failed))
            )
        ).also { steps = it; it.start(0) }
        while (ticked < run.reached.size) {
            when (run.reached[ticked]) {
                Snapshots.Step.CHECKED -> { shown.done(0); shown.start(1) }
                Snapshots.Step.KEPT -> { shown.done(1); shown.start(2) }
                Snapshots.Step.REPLACED -> shown.done(2)
            }
            ticked++
        }
        val result = run.result ?: return
        if (ended) return
        ended = true
        when (result) {
            is Snapshots.RestoreResult.Ok ->
                // Everything downstream is holding a handle to a database
                // that no longer exists on disk. Nothing is repaired in
                // place; the whole task restarts against the file that is
                // there now.
                shown.finish(getString(R.string.snapshot_restored_title), getString(R.string.snapshot_restored_body), getString(R.string.ok), glad = true) {
                    Snapshots.runSeen()
                    startActivity(
                        Intent(this@SnapshotsActivity, KhataActivity::class.java)
                            .addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TASK
                            )
                    )
                }
            is Snapshots.RestoreResult.SnapshotUnhealthy -> {
                shown.failed(0)
                shown.finish(getString(R.string.snapshot_unhealthy_title), getString(R.string.snapshot_unhealthy_body), getString(R.string.ok)) {
                    Snapshots.runSeen()
                    afterRun()
                }
            }
            // Failed, and anything thrown on the way (an Error included, Snapshots.startRestore): the step that was
            // running is crossed and the book is said to be as it was.
            else -> {
                shown.failRunning()
                shown.finish(getString(R.string.restore_not_done), getString(R.string.snapshot_restore_failed), getString(R.string.ok)) {
                    Snapshots.runSeen()
                    afterRun()
                }
            }
        }
    }

    /** A restore that ended without replacing the book: the dialog is gone, the list read again for the next one. */
    private fun afterRun() {
        steps = null
        ticked = 0
        ended = false
        if (!isFinishing && !isDestroyed) refresh()
    }

    private inner class Adapter : RecyclerView.Adapter<Adapter.VH>() {

        private var items: List<Snapshots.Snapshot> = emptyList()

        fun submit(list: List<Snapshots.Snapshot>) {
            items = list
            notifyDataSetChanged()
        }

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val date: TextView = v.findViewById(R.id.tvSnapshotDate)
            val size: TextView = v.findViewById(R.id.tvSnapshotSize)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_snapshot, parent, false).also { row ->
                // Large text: the action under the date, not beside it in a column a word wide (22 Dec 2026, P5-48).
                com.innovation313.roshankhata.ui.TextFit.stackWhenLarge(row.findViewById(R.id.snapshotWords), row.findViewById(R.id.tvSnapshotAction))
            })

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val s = items[position]
            // A copy kept before a restore says its minute and why it is there.
            holder.date.text = if (s.beforeRestore) getString(R.string.snapshot_before_restore, Format.dateTime(s.takenOn)) else Format.dateOnly(s.takenOn)
            holder.size.text = Digits.string(resources, R.string.snapshot_size_kb, s.bytes / 1024)
            // No second restore while one runs or its end waits to be read (the review of C2: a turned screen showed the
            // list again under a restore still running, and a tap started another beside it).
            holder.itemView.setOnClickListener { if (!Snapshots.restoring && Snapshots.run.value == null) confirm(s) }
        }
    }
}
