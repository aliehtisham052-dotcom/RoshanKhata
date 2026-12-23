package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.get

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.innovation313.roshankhata.data.CashFlow
import com.innovation313.roshankhata.data.ChequeStatus
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.ScreenInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import com.innovation313.roshankhata.ui.dot

/**
 * Cash flow — money promised in and due out over the next 30, 60 or 90 days,
 * week by week, with the first week that runs short called out (see CashFlow).
 * Reads only, so it opens on the helper's phone too.
 */
class CashFlowActivity : BaseActivity() {

    private val dao by lazy { KhataDatabase.get(this).khataDao() }
    private var days = 30
    private var all: List<CashFlow.Item> = emptyList()
    private var undated = 0

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_DAYS, days)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 60 or 90 days chosen stays chosen on a turned phone (22 Dec 2026, RK-126).
        days = savedInstanceState?.getInt(STATE_DAYS, days) ?: days
        setContentView(R.layout.activity_cash_flow)
        ScreenInsets.on(this)

        val group = findViewById<ChipGroup>(R.id.chipCfDays)
        listOf(30, 60, 90).forEach { d ->
            val chip = layoutInflater.inflate(R.layout.item_rate_list_chip, group, false) as Chip
            chip.id = View.generateViewId()
            chip.text = getString(R.string.cf_days, d.toString())
            chip.tag = d
            chip.isSaveEnabled = false
            chip.isChecked = d == days
            group.addView(chip)
        }
        group.setOnCheckedStateChangeListener { g, ids ->
            val c = ids.firstOrNull()?.let { g.findViewById<Chip>(it) } ?: return@setOnCheckedStateChangeListener
            days = c.tag as Int
            render()
        }
    }

    /** Read on every return (22 Dec 2026, RK-139): a cheque cleared meanwhile was still listed as coming in. */
    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            val read = withContext(Dispatchers.IO) {
                // One loader with the bell and the assistant (CashFlow.load, BC-285).
                runCatching { CashFlow.load(dao, dao.partiesWithBalanceOnce()) }
            }.getOrNull()
            if (read == null) {
                findViewById<TextView>(R.id.tvCfWarning).setText(R.string.read_failed)
                return@launch
            }
            val (items, n) = read
            all = items
            undated = n
            render()
        }
    }

    /** A figure with its way, the sign inside the left-to-right seal (RK-120): outside it an Urdu line drew "Rs 500+". */
    private fun signed(sign: String, value: Double): String = Format.ltr(sign + Format.money(value))

    /** An empty week: every word muted and light, at full strength (RK-136: faded to 45% it measured 1.97:1). */
    private fun quiet(v: View) {
        if (v is TextView) {
            v.setTextColor(ContextCompat.getColor(this, R.color.text_muted))
            v.setTypeface(null, android.graphics.Typeface.NORMAL)
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) quiet(v.getChildAt(i))
    }

    private fun today(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun kind(k: CashFlow.Kind) = getString(when (k) {
        CashFlow.Kind.PLAN -> R.string.cf_kind_plan
        CashFlow.Kind.CHEQUE_IN -> R.string.cf_kind_cheque_in
        // A promised day is "after harvest" only where the shop has crop seasons (31 Oct 2026): any shop can set one.
        CashFlow.Kind.HARVEST -> if (com.innovation313.roshankhata.data.TradeFeatures.seasons(this)) R.string.cf_kind_harvest else R.string.cf_kind_promised
        CashFlow.Kind.BILL -> R.string.cf_kind_bill
        CashFlow.Kind.CHEQUE_OUT -> R.string.cf_kind_cheque_out
    })

    private fun row(parent: LinearLayout, title: String, sub: String?, amount: String?, colour: Int?) {
        val v = layoutInflater.inflate(R.layout.item_cashflow_row, parent, false)
        com.innovation313.roshankhata.ui.TextFit.relax(v)
        // Large text: the amount goes under the name (RK-130).
        com.innovation313.roshankhata.ui.TextFit.stackWhenLarge(v.findViewById<View>(R.id.tvCfTitle).parent as ViewGroup, v.findViewById(R.id.tvCfAmount))
        v.findViewById<TextView>(R.id.tvCfTitle).text = title
        v.findViewById<TextView>(R.id.tvCfSub).apply { text = sub.orEmpty(); visibility = if (sub.isNullOrEmpty()) View.GONE else View.VISIBLE }
        v.findViewById<TextView>(R.id.tvCfAmount).apply {
            text = amount.orEmpty()
            if (colour != null) setTextColor(ContextCompat.getColor(this@CashFlowActivity, colour))
        }
        parent.addView(v)
    }

    private fun heading(parent: LinearLayout, text: String) {
        val v = layoutInflater.inflate(R.layout.item_cashflow_row, parent, false)
        v.findViewById<TextView>(R.id.tvCfTitle).apply { this.text = text; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        v.findViewById<View>(R.id.tvCfSub).visibility = View.GONE
        parent.addView(v)
    }

    private fun render() {
        val o = CashFlow.outlook(all, undated, today(), days)
        findViewById<TextView>(R.id.tvCfIn).text = Format.moneyLtr(o.coming)
        findViewById<TextView>(R.id.tvCfOut).text = Format.moneyLtr(o.going)
        findViewById<TextView>(R.id.tvCfWarning).text = o.gapWeek?.let {
            getString(R.string.cf_gap, Format.dateIn("d MMM", it.from), Format.moneyLtr(o.gap))
        } ?: getString(R.string.cf_no_gap)

        val weeks = findViewById<LinearLayout>(R.id.cfWeeks)
        weeks.removeAllViews()
        o.weeks.forEach { w ->
            val v = layoutInflater.inflate(R.layout.item_cashflow_week, weeks, false)
            com.innovation313.roshankhata.ui.TextFit.relax(v)
            val dayMs = 24L * 60 * 60 * 1000
            val spanDays = ((w.to - w.from) / dayMs).toInt()
            v.findViewById<TextView>(R.id.tvWeekTitle).apply {
                text = getString(R.string.cf_week, Format.dateIn("d MMM", w.from), Format.dateIn("d MMM", w.to - 1))
                if (w == o.gapWeek) setTextColor(ContextCompat.getColor(this@CashFlowActivity, R.color.bal_owed_to_me))
            }
            // The last week is short when the period is not a whole number of weeks (30 days: 2 days left over).
            v.findViewById<TextView>(R.id.tvWeekSub).apply {
                if (spanDays in 1..6) {
                    text = getString(R.string.cf_partial, Digits.quantity(resources, R.plurals.radar_days, spanDays, spanDays))
                    visibility = View.VISIBLE
                }
            }
            v.findViewById<TextView>(R.id.tvWeekIn).text = signed(if (Money.isPositive(w.coming)) "+" else "", w.coming)
            v.findViewById<TextView>(R.id.tvWeekOut).text = signed(if (Money.isPositive(w.going)) "\u2212" else "", w.going)
            val net = w.coming - w.going
            v.findViewById<TextView>(R.id.tvWeekNet).apply {
                text = signed(if (Money.isPositive(net)) "+" else if (Money.isNegative(net)) "\u2212" else "", net)
                setTextColor(ContextCompat.getColor(this@CashFlowActivity,
                    if (Money.isPositive(net)) R.color.bal_i_owe else if (Money.isNegative(net)) R.color.bal_owed_to_me else R.color.ink_soft))
            }
            // A week with nothing in it steps back to one line, so the weeks that matter stand out (BC-2820).
            if (!Money.isPositive(w.coming) && !Money.isPositive(w.going)) {
                quiet(v)
                v.findViewById<View>(R.id.weekFigures).visibility = View.GONE
                v.findViewById<TextView>(R.id.tvWeekNothing).apply { text = signed("", net); visibility = View.VISIBLE }
            }
            weeks.addView(v)
        }

        val list = findViewById<LinearLayout>(R.id.cfItems)
        list.removeAllViews()
        fun item(i: CashFlow.Item) = row(list, i.name, kind(i.kind) dot Format.dateIn("d MMM yyyy", i.date),
            signed(if (i.kind.isIn) "+" else "\u2212", i.amount), if (i.kind.isIn) R.color.bal_i_owe else R.color.bal_owed_to_me)
        if (o.overdue.isNotEmpty()) { heading(list, getString(R.string.cf_overdue)); o.overdue.forEach(::item) }
        if (o.items.isNotEmpty()) { heading(list, getString(R.string.cf_ahead)); o.items.forEach(::item) }
        if (all.isEmpty()) row(list, getString(R.string.cf_empty), null, null, null)

        val note = getString(R.string.cf_note) +
            if (o.undatedBills > 0) "\n" + getString(R.string.cf_undated, o.undatedBills.toString()) else ""
        findViewById<TextView>(R.id.tvCfNote).text = note
    }

    private companion object {
        const val STATE_DAYS = "cf_days"
    }
}
