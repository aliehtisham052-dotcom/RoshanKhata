package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.quantity

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.text.BidiFormatter
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.innovation313.roshankhata.data.BookSeals
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.SealHead
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.ReadFailed
import com.innovation313.roshankhata.ui.ScreenInsets
import com.innovation313.roshankhata.ui.TextFit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The book's seals (Kitab ki Muhar, 4 Nov 2026), opened from the Backup screen: what the seal proves and what it is
 * not, then each day's seal, newest first — when it was made (the phone's clock), how many entries it holds, and a mark
 * per witness (● an answer received that adds up on the phone, … still asked, ✕ given up after a week). Never
 * "verified": whose signature an answer carries is checked with OpenSSL from the proof file (7 Nov 2026, the security
 * review's M1). The seals are read without their leaves (M5). Read only: nothing here writes the book.
 */
class SealsActivity : BaseActivity() {

    private lateinit var adapter: Adapter

    /** One seal as the list shows it: the seal, and the witnesses whose answer for it adds up on this phone. */
    private class Row(val seal: SealHead, val answered: Set<String>)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_seals)
        ScreenInsets.on(this)
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        adapter = Adapter()
        findViewById<RecyclerView>(R.id.rvSeals).apply {
            layoutManager = LinearLayoutManager(this@SealsActivity)
            adapter = this@SealsActivity.adapter
        }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            // Each answer's signature is checked here, off the main thread: a few milliseconds each.
            val rows = withContext(Dispatchers.IO) {
                runCatching {
                    KhataDatabase.get(this@SealsActivity).khataDao().sealsNewestFirst(SHOWN).map { Row(it, BookSeals.answers(it).keys) }
                }.onFailure { android.util.Log.e("Seals", "read failed", it) }.getOrNull()
            }
            if (isFinishing || isDestroyed) return@launch
            // A read that failed is not "no seal yet" (RK-195): the seals already shown stay, and Try again is offered.
            if (rows == null) adapter.failed() else adapter.submit(rows)
        }
    }

    /** One seal's witnesses as one line: "● FreeTSA   ● Sectigo   … DigiCert"; names kept whole in a right-to-left line. */
    private fun witnessLine(row: Row, now: Long): String {
        val waiting = now - row.seal.sealedAt <= BookSeals.RETRY_MS
        val bidi = BidiFormatter.getInstance()
        return BookSeals.WITNESSES.joinToString("   ") { w ->
            val mark = when {
                w.name in row.answered -> "●"
                waiting -> "…"
                else -> "✕"
            }
            mark + " " + bidi.unicodeWrap(w.name)
        }
    }

    /** The same line in words, for a screen reader: the marks alone read as "black circle" and a name (RK-200). */
    private fun witnessWords(row: Row, now: Long): String {
        val waiting = now - row.seal.sealedAt <= BookSeals.RETRY_MS
        return BookSeals.WITNESSES.joinToString(". ") { w ->
            w.name + ": " + getString(
                when {
                    w.name in row.answered -> R.string.seal_answered
                    waiting -> R.string.seal_waiting
                    else -> R.string.seal_gave_up
                }
            )
        }
    }

    private enum class State { LOADING, LOADED, FAILED }

    private inner class Adapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private var seals: List<Row> = emptyList()

        /** "No seal yet" may be said only once the seals were read. */
        private var state = State.LOADING

        fun failed() {
            state = State.FAILED
            notifyDataSetChanged()
        }

        fun submit(list: List<Row>) {
            state = State.LOADED
            seals = list
            notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int) = if (position == 0) HEAD else ROW

        override fun getItemCount() = seals.size + 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val layout = if (viewType == HEAD) R.layout.item_seal_help else R.layout.item_seal
            val v = LayoutInflater.from(parent.context).inflate(layout, parent, false)
            TextFit.relax(v)
            return object : RecyclerView.ViewHolder(v) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val v = holder.itemView
            if (position == 0) {
                v.findViewById<TextView>(R.id.tvSealsEmpty).visibility =
                    if (state == State.LOADED && seals.isEmpty()) View.VISIBLE else View.GONE
                v.findViewById<ViewGroup>(R.id.sealsReadFailed).let { if (state == State.FAILED) ReadFailed.show(it) { load() } else ReadFailed.clear(it) }
                v.findViewById<TextView>(R.id.tvSealLegend).visibility = if (seals.isEmpty()) View.GONE else View.VISIBLE
                return
            }
            val row = seals[position - 1]
            val s = row.seal
            v.findViewById<TextView>(R.id.tvSealDate).text = Digits.toLatin(Format.dateTime(s.sealedAt))
            // The first seal holds no entry: it marks where sealing starts.
            v.findViewById<TextView>(R.id.tvSealEntries).text = if (s.prevDigest == null) getString(R.string.muhar_first_seal)
                else Digits.quantity(resources, R.plurals.muhar_entries, s.leafCount, s.leafCount)
            v.findViewById<TextView>(R.id.tvSealWitnesses).apply {
                val now = System.currentTimeMillis()
                text = witnessLine(row, now)
                contentDescription = witnessWords(row, now)
            }
        }
    }

    private companion object {
        const val HEAD = 0
        const val ROW = 1
        /** A year and more of daily seals; every one is in the backup whatever is shown. */
        const val SHOWN = 400
    }
}
