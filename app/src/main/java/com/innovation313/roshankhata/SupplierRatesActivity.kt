package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.SupplierRates
import com.innovation313.roshankhata.data.UnitWords
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.ScreenInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import com.innovation313.roshankhata.ui.dotted

/**
 * "Where is it cheaper?" — the purchase rates each supplier charged, product by
 * product, with rises and cheaper offers called out (see SupplierRates).
 * Reads supplier bills only; opens on the helper's phone too.
 */
class SupplierRatesActivity : BaseActivity() {

    private val dao by lazy { KhataDatabase.get(this).khataDao() }
    private var rows: List<SupplierRates.Row> = emptyList()
    private var watchOnly = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_supplier_rates)
        ScreenInsets.on(this)

        val group = findViewById<ChipGroup>(R.id.chipSrFilter)
        listOf(true to R.string.sr_watch, false to R.string.filter_type_all).forEach { (watch, label) ->
            val chip = layoutInflater.inflate(R.layout.item_rate_list_chip, group, false) as Chip
            chip.id = View.generateViewId()
            chip.text = getString(label)
            chip.tag = watch
            chip.isChecked = watch == watchOnly
            group.addView(chip)
        }
        group.setOnCheckedStateChangeListener { g, ids ->
            val c = ids.firstOrNull()?.let { g.findViewById<Chip>(it) } ?: return@setOnCheckedStateChangeListener
            watchOnly = c.tag as Boolean
            render()
        }

        findViewById<RecyclerView>(R.id.srList).apply {
            layoutManager = LinearLayoutManager(this@SupplierRatesActivity)
            adapter = cards
        }
        load()
    }

    private val cards = Cards()
    private var loaded = false
    private var reading: kotlinx.coroutines.Job? = null

    private fun load() {
        reading?.cancel()
        reading = lifecycleScope.launch {
            // A read that failed is said, with a way to try again (22 Dec 2026, BC-1870); the page used to stay blank.
            rows = com.innovation313.roshankhata.ui.ReadFailed.read(this@SupplierRatesActivity, retry = { load() }) {
                withContext(Dispatchers.IO) { SupplierRates.rows(dao.supplierRateLinesOnce(), System.currentTimeMillis()) }
            } ?: return@launch
            loaded = true
            render()
        }
    }

    private fun render() {
        // Nothing is said about the rates before they are read.
        if (loaded) cards.show(if (watchOnly) rows.filter { it.needsLook } else rows)
    }

    private class Holder(v: View) : RecyclerView.ViewHolder(v)

    /** A card per product, then the page's note; with none, one line saying so in the cards' place. */
    private inner class Cards : RecyclerView.Adapter<Holder>() {
        private var shown: List<SupplierRates.Row> = emptyList()
        private var ready = false

        fun show(list: List<SupplierRates.Row>) {
            shown = list
            ready = true
            notifyDataSetChanged()
        }

        override fun getItemCount() = if (!ready) 0 else maxOf(shown.size, 1) + 1

        override fun getItemViewType(position: Int) = when {
            position == itemCount - 1 -> NOTE
            shown.isEmpty() -> EMPTY
            else -> CARD
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder = when (viewType) {
            NOTE -> Holder(TextView(parent.context).apply {
                layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { topMargin = (12 * resources.displayMetrics.density).toInt() }
                setText(R.string.sr_note)
                textSize = 12f
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                setTextColor(ContextCompat.getColor(context, R.color.text_muted))
            })
            EMPTY -> Holder(layoutInflater.inflate(R.layout.item_cashflow_row, parent, false))
            else -> Holder(layoutInflater.inflate(R.layout.item_supplier_rate, parent, false).also { com.innovation313.roshankhata.ui.TextFit.relax(it) })
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            when (getItemViewType(position)) {
                NOTE -> Unit
                EMPTY -> {
                    holder.itemView.findViewById<TextView>(R.id.tvCfTitle).text =
                        getString(if (rows.isEmpty()) R.string.sr_none else R.string.sr_nothing_to_watch)
                    holder.itemView.findViewById<View>(R.id.tvCfSub).visibility = View.GONE
                }
                else -> fill(holder.itemView, shown[position])
            }
        }
    }

    private fun fill(card: View, r: SupplierRates.Row) {
        val unit = UnitWords.label(r.unit).takeIf { it.isNotEmpty() }
        card.findViewById<TextView>(R.id.tvSrName).text = listOfNotNull(r.name, unit).dotted()
        card.findViewById<TextView>(R.id.tvSrLast).text =
            getString(R.string.sr_last, Format.moneyLtr(r.last.rate), Format.isolate(r.last.supplierName), Format.dateIn("d MMM yyyy", r.last.date))
        val change = card.findViewById<TextView>(R.id.tvSrChange)
        val pct = String.format(Locale.US, "%.1f%%", kotlin.math.abs(r.percent))
        change.visibility = View.VISIBLE
        when {
            r.previous == null -> change.visibility = View.GONE
            r.change > com.innovation313.roshankhata.data.Money.halfCoin -> {
                change.text = getString(R.string.sr_up, Format.moneyLtr(r.change), pct)
                change.setTextColor(ContextCompat.getColor(this, R.color.bal_owed_to_me))
            }
            r.change < -com.innovation313.roshankhata.data.Money.halfCoin -> {
                change.text = getString(R.string.sr_down, Format.moneyLtr(-r.change), pct)
                change.setTextColor(ContextCompat.getColor(this, R.color.bal_i_owe))
            }
            else -> change.visibility = View.GONE
        }
        val cheaper = card.findViewById<TextView>(R.id.tvSrCheaper)
        val c = r.cheaperElsewhere
        cheaper.visibility = View.VISIBLE
        if (c == null) cheaper.visibility = View.GONE
        else cheaper.text = getString(R.string.sr_cheaper, Format.isolate(c.supplierName), Format.moneyLtr(c.rate), Format.dateIn("d MMM yyyy", c.date))
    }

    private companion object {
        const val NOTE = 0
        const val EMPTY = 1
        const val CARD = 2
    }
}
