package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.data.Digits

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.innovation313.roshankhata.data.CustomerStat
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.ProductStat
import com.innovation313.roshankhata.data.Insights
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.MonthSale
import com.innovation313.roshankhata.data.Profit
import com.innovation313.roshankhata.data.SaleInsights
import com.innovation313.roshankhata.ui.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Sale Insights — what's moving in the shop, worked out from the owner's own
 * ledger, entirely on the device.
 *
 * Nothing here leaves the phone and nothing costs anything: it is the month's
 * sales summed, ranked, and compared to last month. The screen is deliberately
 * read-only — a place to glance at, not another thing to maintain.
 */
class InsightsActivity : BaseActivity() {

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_insights)
        // Asking about the shop is Hudhud's (12 Nov 2026): the microphone here opens him listening, so a question has
        // one place, one set of answers and one rule for saying them aloud.
        findViewById<View>(R.id.btnAskVoice).setOnClickListener {
            com.innovation313.roshankhata.ui.HudhudSheet.open(this, listen = true)
        }
        // Customers who stopped coming (3 Nov 2026): their list, a tap away.
        findViewById<View>(R.id.cardLapsed).setOnClickListener { startActivity(android.content.Intent(this, LapsedActivity::class.java)) }
        // Cash flow has its own tile on Home (13 Oct): the second door to it here is gone.

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)
    }

    /** Read on every return (22 Dec 2026, RK-139): the figures stood as they were when the screen first opened. */
    override fun onResume() {
        super.onResume()
        load()
    }

    /** The month the owner tapped, kept while the figures are read again. */
    private var pickedMonth: String? = null

    /** A read that failed is said in [line], with a tap to try again (RK-128); it looked like a screen still loading. */
    private fun failed(line: TextView) {
        line.setText(R.string.read_failed)
        line.setTextColor(ContextCompat.getColor(this, R.color.red_gave_text))
        line.visibility = View.VISIBLE
        line.minHeight = (48 * resources.displayMetrics.density).toInt()
        line.setOnClickListener { load() }
    }

    /** [line] back to a line of words, once its figures were read. */
    private fun readAgain(line: TextView) {
        line.minHeight = 0
        line.setOnClickListener(null)
        line.isClickable = false
    }

    private fun load() {
        val trend = findViewById<TextView>(R.id.tvTrend)
        val coverage = findViewById<TextView>(R.id.tvProfitCoverage)
        lifecycleScope.launch {
            val data = withContext(Dispatchers.IO) { runCatching { Insights.thisMonth(dao) } }.getOrNull()
            if (data == null) { failed(trend); return@launch }
            readAgain(trend)
            render(data)
            // Profit reads the same tables twice more (sale lines, bill lines);
            // it comes after the sale figures so the first screenful is not
            // held up by it.
            val profit = withContext(Dispatchers.IO) { runCatching { Profit.thisMonth(dao) to Profit.lastMonth(dao) } }.getOrNull()
            if (profit == null) failed(coverage)
            else {
                readAgain(coverage)
                coverage.setTextColor(ContextCompat.getColor(this@InsightsActivity, R.color.text_muted))
                renderProfit(profit.first, profit.second)
            }
            // How many regulars stopped coming, read last (one grouped read of the khata).
            val lapsed = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.Lapsed.list(dao).size }.getOrNull() }
            findViewById<TextView>(R.id.tvLapsedCount).text = when {
                lapsed == null -> "–"
                lapsed == 0 -> getString(R.string.lapsed_none)
                else -> Digits.quantity(resources, R.plurals.customer_count, lapsed, lapsed)
            }
        }
    }

    private fun render(data: SaleInsights) {
        // Today's activity — received (green), given out (red), and entry count.
        findViewById<TextView>(R.id.tvTodayReceived).text = Format.money(data.todayReceived)
        findViewById<TextView>(R.id.tvTodayGiven).text = Format.money(data.todayGiven)
        findViewById<TextView>(R.id.tvTodayCount).text =
            Digits.quantity(resources, R.plurals.entries_today, data.todayCount, data.todayCount)

        findViewById<TextView>(R.id.tvTotalSale).text = Format.money(data.thisMonthTotal)
        // Its two parts by name: the sales with goods, which are the register's own total, and the ones with none (BC-2508, BC-2903).
        findViewById<TextView>(R.id.tvAmountOnly).apply {
            visibility = if (data.amountOnly.any) View.VISIBLE else View.GONE
            if (data.amountOnly.any) text = Digits.string(resources, R.string.insights_two_sales, Format.moneyLtr(data.goodsSales), data.amountOnly.count, Format.moneyLtr(data.amountOnly.total))
        }

        // Trend line: green up / red down / neutral when there's no prior month.
        val trend = findViewById<TextView>(R.id.tvTrend)
        val pct = data.changePercent
        when {
            pct == null -> {
                trend.text = getString(R.string.insights_no_compare)
                trend.setTextColor(ContextCompat.getColor(this, R.color.text_muted))
            }
            pct >= 0 -> {
                // Sealed left-to-right (3 Nov 2026 audit, L34): in Urdu the figure split with its bracket mirrored.
                trend.text = Digits.string(resources, R.string.insights_up, pct, Format.moneyLtr(data.lastMonthSoFar))
                trend.setTextColor(ContextCompat.getColor(this, R.color.bal_i_owe))
            }
            else -> {
                trend.text = Digits.string(resources, R.string.insights_down, -pct, Format.moneyLtr(data.lastMonthSoFar))
                trend.setTextColor(ContextCompat.getColor(this, R.color.bal_owed_to_me))
            }
        }

        renderMonths(data.monthlySales)
        renderProducts(data.topProducts)
        renderCustomers(data.topCustomers)
    }

    /**
     * The last twelve months as twelve bars.
     *
     * Twelve amounts cannot be printed side by side on a phone — each column is
     * about thirty density points wide — so the chart carries shape only, and
     * the figure for one month at a time is written underneath. It opens on the
     * best month, because that is the one the owner came to find; tapping any
     * bar moves the figure to that month.
     */
    private fun renderMonths(months: List<MonthSale>) {
        val chart = findViewById<LinearLayout>(R.id.monthChart)
        val pick = findViewById<TextView>(R.id.tvMonthPick)
        val hint = findViewById<TextView>(R.id.tvMonthHint)
        val empty = findViewById<TextView>(R.id.tvNoMonthly)
        chart.removeAllViews()

        val best = months.maxByOrNull { it.total }
        // A year of zeros is not a chart. Say so in words instead of drawing
        // twelve empty columns that look like a fault in the screen.
        if (best == null || best.total <= 0.0) {
            chart.visibility = View.GONE
            pick.visibility = View.GONE
            hint.visibility = View.GONE
            empty.visibility = View.VISIBLE
            return
        }
        chart.visibility = View.VISIBLE
        pick.visibility = View.VISIBLE
        hint.visibility = View.VISIBLE
        empty.visibility = View.GONE

        val bars = ArrayList<View>(months.size)
        val names = ArrayList<TextView>(months.size)

        fun select(index: Int) {
            val m = months[index]
            // The chosen month in bold ink as well as gold (RK-124), and said as chosen to a screen reader (RK-123).
            names.forEachIndexed { i, name ->
                val on = i == index
                name.setTextColor(ContextCompat.getColor(this, if (on) R.color.ink else R.color.text_muted))
                name.setTypeface(null, if (on) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
                chart.getChildAt(i)?.isSelected = on
            }
            pick.text = getString(R.string.insights_monthly_pick, m.fullLabel, Format.moneyLtr(m.total))
            bars.forEachIndexed { i, bar ->
                bar.setBackgroundResource(
                    if (i == index) R.drawable.bg_month_bar_selected else R.drawable.bg_month_bar
                )
            }
        }

        months.forEachIndexed { i, m ->
            val col = layoutInflater.inflate(R.layout.item_insight_month, chart, false)
            val colLp = col.layoutParams as LinearLayout.LayoutParams
            colLp.weight = 1f
            col.layoutParams = colLp

            // Every second month is named, the newest among them: at a size that can be read (RK-279, 9 sp until now)
            // twelve names do not fit side by side. Each column still says its own month and sum when it is read out.
            val name = col.findViewById<TextView>(R.id.tvMonth)
            name.text = m.shortLabel
            name.visibility = if ((months.lastIndex - i) % 2 == 0) View.VISIBLE else View.INVISIBLE
            names.add(name)
            col.contentDescription = m.fullLabel + ", " + Format.moneyLtr(m.total)

            // A month with no sales still gets a sliver, so the reader can see
            // the month was there and was empty, rather than see nothing at all.
            val share = (m.total / best.total).toFloat().coerceAtLeast(0.015f)

            val bar = col.findViewById<View>(R.id.bar)
            val barLp = bar.layoutParams as LinearLayout.LayoutParams
            barLp.weight = share
            bar.layoutParams = barLp

            val spacer = col.findViewById<View>(R.id.barSpacer)
            val spacerLp = spacer.layoutParams as LinearLayout.LayoutParams
            spacerLp.weight = (1f - share).coerceAtLeast(0f)
            spacer.layoutParams = spacerLp

            col.setOnClickListener { pickedMonth = m.fullLabel; select(i) }
            bars.add(bar)
            chart.addView(col)
        }

        select(months.indexOfFirst { it.fullLabel == pickedMonth }.takeIf { it >= 0 } ?: months.indexOf(best))
    }

    /** A ranked row; at large text its figure goes under the name (RK-130). */
    private fun productRow(list: LinearLayout): View {
        val row = layoutInflater.inflate(R.layout.item_insight_product, list, false)
        com.innovation313.roshankhata.ui.TextFit.relax(row)
        com.innovation313.roshankhata.ui.TextFit.stackWhenLarge(
            row.findViewById<View>(R.id.tvProductName).parent as android.view.ViewGroup, row.findViewById(R.id.tvProductQty)
        )
        return row
    }

    private fun renderProducts(products: List<ProductStat>) {
        val list = findViewById<LinearLayout>(R.id.productList)
        val empty = findViewById<TextView>(R.id.tvNoProducts)
        list.removeAllViews()

        if (products.isEmpty()) {
            empty.visibility = View.VISIBLE
            return
        }
        empty.visibility = View.GONE

        // The tallest bar is the top seller; the rest are drawn relative to it,
        // so the ranking is visible at a glance, not just readable.
        val max = products.first().qty.coerceAtLeast(1.0)

        products.forEachIndexed { i, p ->
            val row = productRow(list)
            row.findViewById<TextView>(R.id.tvRank).text = (i + 1).toString()
            row.findViewById<TextView>(R.id.tvProductName).text = p.name
            row.findViewById<TextView>(R.id.tvProductQty).text = Format.qty(p.qty, p.unit)

            val bar = row.findViewById<View>(R.id.bar)
            val lp = bar.layoutParams as LinearLayout.LayoutParams
            lp.weight = (p.qty / max).toFloat()
            bar.layoutParams = lp

            val spacer = row.findViewById<View>(R.id.barSpacer)
            val slp = spacer.layoutParams as LinearLayout.LayoutParams
            slp.weight = (1f - (p.qty / max).toFloat()).coerceAtLeast(0f)
            spacer.layoutParams = slp

            list.addView(row)
        }
    }

    /**
     * Profit — sale rate minus purchase rate, line by line (see [Profit]).
     *
     * A loss is written with a minus sign in red, not hidden behind [Format.money]'s
     * absolute value. When nothing could be costed the card says why, in words,
     * instead of showing a zero the owner might take for "no profit".
     */
    private fun renderProfit(now: Profit.ProfitReport, last: Profit.ProfitReport) {
        val figure = findViewById<TextView>(R.id.tvProfit)
        val net = findViewById<TextView>(R.id.tvProfitNet)
        val lastMonth = findViewById<TextView>(R.id.tvProfitLastMonth)
        val coverage = findViewById<TextView>(R.id.tvProfitCoverage)

        // The minus inside the left-to-right seal (RK-120): in an Urdu line it was drawn at the figure's far side.
        fun signed(value: Double): String = Format.inText(Format.signedIfNegative(value))

        if (now.isEmpty) {
            figure.text = "\u2014"
            figure.setTextColor(ContextCompat.getColor(this, R.color.text_muted))
            net.visibility = View.GONE
            coverage.text = getString(R.string.insights_profit_none)
        } else {
            figure.text = signed(now.grossProfit)
            figure.setTextColor(ContextCompat.getColor(this,
                if (Money.isNegative(now.grossProfit)) R.color.bal_owed_to_me else R.color.bal_i_owe))
            net.visibility = View.VISIBLE
            net.text = getString(R.string.insights_profit_after_expenses,
                now.netOrNull?.let { signed(it) } ?: "\u2013", Format.moneyLtr(now.expenses))
            val pct = now.coveragePercent
            coverage.text = if (pct == null) getString(R.string.insights_profit_none)
                else Digits.string(resources, R.string.insights_profit_coverage, pct)
            // Goods given free earn nothing and cost what they cost: said, so a lower profit is not a riddle (BC-2901).
            if (now.saysFree) coverage.append("\n" + getString(R.string.insights_free_goods, Format.moneyLtr(now.freeCost)))
        }

        if (last.isEmpty) {
            lastMonth.visibility = View.GONE
        } else {
            lastMonth.visibility = View.VISIBLE
            lastMonth.text = getString(R.string.insights_profit_last_month, signed(last.grossProfit))
        }

        val list = findViewById<LinearLayout>(R.id.profitList)
        val empty = findViewById<TextView>(R.id.tvNoProfitProducts)
        list.removeAllViews()
        val top = now.products.filter { it.profit > 0.0 }.take(5)
        if (top.isEmpty()) {
            empty.visibility = View.VISIBLE
            return
        }
        empty.visibility = View.GONE
        val max = top.first().profit.coerceAtLeast(1.0)
        top.forEachIndexed { i, p ->
            val row = productRow(list)
            row.findViewById<TextView>(R.id.tvRank).text = (i + 1).toString()
            row.findViewById<TextView>(R.id.tvProductName).text = p.name
            row.findViewById<TextView>(R.id.tvProductQty).text = Format.money(p.profit)

            val share = (p.profit / max).toFloat().coerceIn(0f, 1f)
            val bar = row.findViewById<View>(R.id.bar)
            val lp = bar.layoutParams as LinearLayout.LayoutParams
            lp.weight = share
            bar.layoutParams = lp
            val spacer = row.findViewById<View>(R.id.barSpacer)
            val slp = spacer.layoutParams as LinearLayout.LayoutParams
            slp.weight = 1f - share
            spacer.layoutParams = slp
            list.addView(row)
        }
    }

    private fun renderCustomers(customers: List<CustomerStat>) {
        val list = findViewById<LinearLayout>(R.id.customerList)
        val empty = findViewById<TextView>(R.id.tvNoCustomers)
        list.removeAllViews()

        if (customers.isEmpty()) {
            empty.visibility = View.VISIBLE
            return
        }
        empty.visibility = View.GONE

        customers.forEach { c ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                val pad = (14 * resources.displayMetrics.density).toInt() // dp, not raw pixels (m68)
                setPadding(0, pad, 0, pad)
            }
            val name = TextView(this).apply {
                text = c.name
                textSize = 14f
                setTextColor(ContextCompat.getColor(this@InsightsActivity, R.color.ink))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            val amount = TextView(this).apply {
                text = Format.money(c.total)
                textSize = 14f
                gravity = Gravity.END
                setTextColor(ContextCompat.getColor(this@InsightsActivity, R.color.section_insights_text))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            row.addView(name)
            row.addView(amount)
            list.addView(row)
        }
    }
}
