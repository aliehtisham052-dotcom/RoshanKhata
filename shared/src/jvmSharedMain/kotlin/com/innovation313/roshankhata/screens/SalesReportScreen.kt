package com.innovation313.roshankhata.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.DayCloseMath
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.LineMath
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.PartyWhen
import com.innovation313.roshankhata.data.SalesReport
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/** The report's views, in the order the chips show them. */
enum class ReportView(val wordKey: String) {
    DAY(W.srep_by_day), ITEM(W.srep_by_item), CATEGORY(W.srep_by_category), CUSTOMER(W.srep_by_customer),
    CASHIER(W.srep_by_cashier), HOUR(W.srep_by_hour), TAX(W.srep_tax), PROFIT(W.srep_profit), DEAD(W.srep_dead)
}

enum class ReportPeriod(val wordKey: String) {
    TODAY(W.srep_period_today), WEEK(W.srep_period_week), MONTH(W.srep_period_month),
    /** The owner's own first and last day (21 Oct 2026). */
    CUSTOM(W.srep_period_custom)
}

/**
 * [from, to) for a period, ending now; for [ReportPeriod.CUSTOM] the chosen
 * days ([custom]: the first day's start and the last day's start, both
 * whole days), or today while none is chosen.
 */
fun periodWindow(p: ReportPeriod, now: Long = System.currentTimeMillis(), custom: Pair<Long, Long>? = null): Pair<Long, Long> {
    val day = DayCloseMath.dayOf(now)
    if (p == ReportPeriod.CUSTOM && custom != null) {
        val first = DayCloseMath.dayOf(minOf(custom.first, custom.second))
        val last = DayCloseMath.dayOf(maxOf(custom.first, custom.second))
        return DayCloseMath.startOf(first) to DayCloseMath.startOf(last + 1)
    }
    val start = when (p) {
        ReportPeriod.TODAY, ReportPeriod.CUSTOM -> DayCloseMath.startOf(day)
        // The week of the shop's country, as every other report counts it (8 Nov review M53: this was the last 7 days).
        ReportPeriod.WEEK -> PartyWhen.THIS_WEEK.window(now)?.first ?: DayCloseMath.startOf(day - 6)
        // The one month rule (D15-19, BC-1300): this month so far, the window Insights and the assistant's cards read.
        ReportPeriod.MONTH -> com.innovation313.roshankhata.data.MonthWindow.thisMonth(now).first
    }
    return start to now + 1
}

/** The rows a view shows, as (label, columns) — the same on both platforms and in the CSV. */
@Composable
fun reportRows(r: SalesReport, view: ReportView): Pair<List<String>, List<List<String>>> {
    fun rows(list: List<SalesReport.Row>, blank: String) = list.map { row ->
        // An item sold at a loss shows its minus (25 Oct 2026, the audit), as the P&L view's totals do.
        listOf(row.key.ifEmpty { blank }, row.count.toString(), Calc.trim(row.quantity), Format.money(row.revenue), row.profit?.let { Format.signedIfNegative(it) } ?: "–")
    }
    val head = listOf("", word(W.srep_col_count), word(W.pos_col_qty), word(W.srep_col_revenue), word(W.srep_col_profit))
    return when (view) {
        ReportView.DAY -> head to rows(r.byDay, "")
        // A khata sale written without its goods (Marhala 3: the khata counts now) says so.
        ReportView.ITEM -> head to rows(r.byItem, word(W.srep_no_goods))
        ReportView.CATEGORY -> head to rows(r.byCategory, word(W.srep_no_category))
        ReportView.CUSTOMER -> head to rows(r.byCustomer, word(W.pos_walk_in))
        ReportView.CASHIER -> head to rows(r.byCashier, word(W.access_owner))
        ReportView.HOUR -> head to rows(r.byHour, "")
        ReportView.TAX -> listOf(word(W.srep_tax_rate), word(W.srep_tax_base), word(W.srep_tax_amount)) to
            r.tax.map { (rate, base, tax) -> listOf(Calc.trim(rate) + "%", Format.money(base), Format.money(tax)) }
        // A profit is shown only where the costs behind it are known (25 Oct 2026, the audit: with no cost
        // known, "Net profit" was the expenses alone, shown as a loss).
        ReportView.PROFIT -> listOf("", "") to listOfNotNull(
            listOf(word(W.srep_revenue), Format.money(r.revenue)),
            listOf(word(W.srep_returns), "−" + Format.money(r.returnsTotal)),
            listOf(word(W.srep_cost) + " (" + word(W.srep_cost_known, Format.moneyLtr(r.costKnownRevenue)) + ")", r.costOrNull?.let { "−" + Format.money(it) } ?: "–"),
            // What rounding the tickets took or gave: without this line the three above do not make the gross (BC-2902).
            if (Money.isZero(r.rounding)) null else listOf(word(W.pos_round_off), Format.signedIfNegative(r.rounding)),
            listOf(word(W.srep_gross), r.grossOrNull?.let { Format.signedIfNegative(it) } ?: "–"),
            listOf(word(W.srep_expenses), "−" + Format.money(r.expenses)),
            listOf(word(W.srep_net), r.netOrNull?.let { Format.signedIfNegative(it) } ?: "–"),
            if (r.costComplete) null else listOf(word(W.srep_net_unknown), "")
        )
        ReportView.DEAD -> listOf(word(W.srep_dead_help, SalesReport.DEAD_DAYS.toString())) to r.deadStock.map { listOf(it) }
    }
}

/**
 * [reportRows] for a spreadsheet (RK-270): plain figures with no currency sign or grouping, so Excel adds them up ("Rs 1,250"
 * arrived as text and SUM gave 0), what is taken off with its minus, and the first column named. A profit that is not known
 * is an empty cell. The screen and the PDF keep [reportRows]; both platforms' Excel writes this.
 */
@Composable
fun reportCells(r: SalesReport, view: ReportView): Pair<List<String>, List<List<String>>> {
    fun plain(v: Double) = Calc.trim(LineMath.round(v))
    fun rows(list: List<SalesReport.Row>, blank: String) = list.map { row ->
        // The file holds the words alone, without the unseen marks an item and its unit wear on the page (BC-2850).
        listOf(Format.unsealed(row.key).ifEmpty { blank }, row.count.toString(), Calc.trim(row.quantity), plain(row.revenue), row.profit?.let { plain(it) }.orEmpty())
    }
    @Composable
    fun head(first: String) = listOf(word(first), word(W.srep_col_count), word(W.pos_col_qty), word(W.srep_col_revenue), word(W.srep_col_profit))
    return when (view) {
        ReportView.DAY -> head(W.date_label) to rows(r.byDay, "")
        ReportView.ITEM -> head(W.pos_col_item) to rows(r.byItem, word(W.srep_no_goods))
        ReportView.CATEGORY -> head(W.csv_col_category) to rows(r.byCategory, word(W.srep_no_category))
        ReportView.CUSTOMER -> head(W.customer) to rows(r.byCustomer, word(W.pos_walk_in))
        ReportView.CASHIER -> head(W.staff_role_cashier) to rows(r.byCashier, word(W.access_owner))
        ReportView.HOUR -> head(W.home_col_time) to rows(r.byHour, "")
        ReportView.TAX -> listOf(word(W.srep_tax_rate) + " %", word(W.srep_tax_base), word(W.srep_tax_amount)) to
            r.tax.map { (rate, base, tax) -> listOf(Calc.trim(rate), plain(base), plain(tax)) }
        ReportView.PROFIT -> listOf(word(W.srep_profit), word(W.amount)) to listOfNotNull(
            listOf(word(W.srep_revenue), plain(r.revenue)),
            listOf(word(W.srep_returns), plain(-r.returnsTotal)),
            // The file holds the figure without the screen's direction marks.
            listOf(word(W.srep_cost) + " (" + Format.money(r.costKnownRevenue).let { word(W.srep_cost_known, it) } + ")", r.costOrNull?.let { plain(-it) }.orEmpty()),
            if (Money.isZero(r.rounding)) null else listOf(word(W.pos_round_off), plain(r.rounding)),
            listOf(word(W.srep_gross), r.grossOrNull?.let { plain(it) }.orEmpty()),
            listOf(word(W.srep_expenses), plain(-r.expenses)),
            listOf(word(W.srep_net), r.netOrNull?.let { plain(it) }.orEmpty()),
            if (r.costComplete) null else listOf(word(W.srep_net_unknown), "")
        )
        ReportView.DEAD -> listOf(word(W.srep_dead_help, SalesReport.DEAD_DAYS.toString())) to r.deadStock.map { listOf(it) }
    }
}

/** The words on a period's chip: the custom one wears its dates once they are chosen. */
@Composable
fun periodLabel(p: ReportPeriod, custom: Pair<Long, Long>?): String =
    if (p == ReportPeriod.CUSTOM && custom != null) Format.dateOnly(minOf(custom.first, custom.second)) + " – " + Format.dateOnly(maxOf(custom.first, custom.second))
    else word(p.wordKey)

/**
 * The report on the phone: period chips, view chips, the chart, the rows.
 * [pickRange] asks the platform for the custom period's two days (the
 * phone's date range picker), handing back the current choice to start from.
 */
@Composable
fun SalesReportScreen(
    dao: KhataDao, reload: Int = 0, modifier: Modifier = Modifier,
    /** The report on screen; null while a period is being read or could not be, so nothing old is shared (RK-211). */
    onReport: ((SalesReport?) -> Unit)? = null,
    pickRange: ((current: Pair<Long, Long>?, onPicked: (Pair<Long, Long>) -> Unit) -> Unit)? = null,
    /**
     * The rows on screen as plain cells and their heading ("By item · This month"), each time they change: what the
     * phone's Excel writes (3 Nov 2026), the same the computer's page exports ([reportCells]). The heading is always
     * the one the rows were read for.
     */
    onRows: ((heading: String, head: List<String>, rows: List<List<String>>) -> Unit)? = null,
    /**
     * The period it opens on (12 Nov 2026, Hudhud: "is hafte ki sale" opens This week), or [startCustom]'s first and
     * last day (the start of each, as the range picker gives them: yesterday, last week, last month).
     */
    startPeriod: ReportPeriod = ReportPeriod.TODAY,
    startCustom: Pair<Long, Long>? = null
) {
    val c = LocalRoshanColors.current
    // The period and the view outlive a rotation (RK-126).
    var period by rememberSaveable { mutableStateOf(if (startCustom != null) ReportPeriod.CUSTOM else startPeriod) }
    var custom by rememberSaveable { mutableStateOf(startCustom) }
    var view by rememberSaveable { mutableStateOf(ReportView.ITEM) }
    var read by remember { mutableStateOf<Read<LoadedReport>>(Read.Loading) }
    var again by remember { mutableStateOf(0) }
    LaunchedEffect(period, custom, reload, again) {
        read = Read.Loading
        onReport?.invoke(null)
        val asked = period
        val own = custom
        val got = readOf { periodWindow(asked, custom = own).let { (from, to) -> LoadedReport(asked, own, SalesReport.compute(dao, from, to)) } }
        read = got
        if (got is Read.Ready) onReport?.invoke(got.value.report)
    }
    Column(modifier.fillMaxSize().background(c.pageBg)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ReportPeriod.values().filter { it != ReportPeriod.CUSTOM || pickRange != null }.forEach { p ->
                FilterChip(selected = period == p, onClick = {
                    if (p == ReportPeriod.CUSTOM) {
                        pickRange?.invoke(custom) { range -> custom = range; period = ReportPeriod.CUSTOM }
                    } else {
                        period = p
                    }
                }, label = { Text(periodLabel(p, custom), fontSize = 12.sp, maxLines = 1) })
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ReportView.values().forEach { v -> FilterChip(selected = view == v, onClick = { view = v }, label = { Text(word(v.wordKey), fontSize = 12.sp, maxLines = 1) }) }
        }
        // Never last period's rows under this period's chip (RK-211), not even for the frame before the read begins.
        val shown = (read as? Read.Ready)?.value
        val current = if (shown != null && (shown.period != period || shown.custom != custom)) Read.Loading else read
        ReadBox(current, onRetry = { again++ }) { loaded ->
            val r = loaded.report
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).background(c.surface, RoundedCornerShape(12.dp)).padding(12.dp)) {
                    Text(word(W.srep_revenue), color = c.textMuted, fontSize = 12.sp)
                    FitFigure(Format.money(r.revenue), c.ink, listOf(20, 18, 16, 14, 12, 10))
                }
                Column(Modifier.weight(1f).background(c.surface, RoundedCornerShape(12.dp)).padding(12.dp)) {
                    Text(word(W.srep_col_count), color = c.textMuted, fontSize = 12.sp)
                    Text(r.saleCount.toString(), color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            val (head, rows) = reportRows(r, view)
            val heading = word(view.wordKey) wideDot periodLabel(loaded.period, loaded.custom)
            val (cellHead, cellRows) = reportCells(r, view)
            SideEffect { onRows?.invoke(heading, cellHead, cellRows) }
            if (rows.isEmpty()) Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text(word(W.srep_none), color = c.textMuted) }
            else FigureColumns(view) { LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                item(key = "chart") {
                    SalesChart(r.bars(), Modifier.fillMaxWidth().padding(bottom = 8.dp).background(c.surface, RoundedCornerShape(12.dp)).padding(12.dp))
                }
                // The five-column views (count, quantity, revenue, profit) are a card per row on the phone (30 Oct 2026,
                // the phone audit: five weighted columns left each figure ~56 dp, "Rs 1,250,000" read "Rs / 1,250,0…").
                // The short views (tax, P&L, dead stock) keep their table: two or three columns fit.
                val cards = head.size == 5
                if (!cards && head.any { it.isNotEmpty() }) item {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        head.forEachIndexed { i, h -> Text(h, Modifier.weight(if (i == 0) 2f else 1f), color = c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            // A heading that is a whole sentence (the dead stock's) is read to its end (RK-131).
                            maxLines = if (head.size == 1) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
                if (cards) items(rows) { cells ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(cells[0], Modifier.weight(1f), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(Format.figure(cells[3]), Modifier.wholeFigure(), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                        Text(
                            listOf(1, 2, 4).map { i -> head[i] + " " + cells[i] }.dotted("  ·  "),
                            color = c.textMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(color = c.line)
                }
                if (!cards) items(rows) { cells ->
                    // One text and nothing beside it (why there is no net profit, a dead-stock name) takes the whole width and
                    // every line it needs: in two thirds of it "Add it in Products" was cut off (RK-131).
                    if (cells.drop(1).all { it.isEmpty() }) Text(cells[0], Modifier.fillMaxWidth().padding(vertical = 8.dp), color = c.ink, fontSize = 14.sp)
                    else Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Two columns (profit and loss): the label wraps in what the whole figure leaves.
                        val pair = cells.size == 2
                        cells.forEachIndexed { i, v ->
                            Text(if (i == 0) v else Format.figure(v), if (pair && i == 1) Modifier.lastDigit() else Modifier.weight(if (i == 0 && !pair) 2f else 1f), color = c.ink, fontSize = if (i == 0) 14.sp else 13.sp,
                                fontWeight = if (i == 0) FontWeight.SemiBold else FontWeight.Normal, softWrap = !(pair && i == 1))
                        }
                    }
                    HorizontalDivider(color = c.line)
                }
            } }
        }
    }
}

/** One reading of the report with the period it was read for, so the two can never be told apart (RK-211). */
private class LoadedReport(val period: ReportPeriod, val custom: Pair<Long, Long>?, val report: SalesReport)

/**
 * The report's chart (21 Oct 2026): a bar per hour, day or month of the
 * window ([SalesReport.bars]), the tallest the highest sale, the first,
 * middle and last slices named under it. Time runs from the reading side:
 * in Urdu or Arabic the first bar stands on the right, under its label.
 */
@Composable
fun SalesChart(bars: List<SalesReport.Bar>, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 120.dp) {
    val c = LocalRoshanColors.current
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val top = bars.maxOfOrNull { it.revenue } ?: 0.0
    val fill = c.brandGreenText // brandGreenText: brandGreen stays dark at night (2.08:1 on the night card, 31 Oct 2026); the bars looked empty
    val empty = c.textMuted.copy(alpha = 0.35f)
    // Said as one sentence (RK-123): the bars are a drawing, and a screen reader found three hours under it and no figure.
    val best = bars.maxByOrNull { it.revenue }
    val spoken = listOfNotNull(
        word(W.srep_chart),
        if (best != null && top > 0.0) word(W.srep_chart_top, Format.moneyLtr(top)) + " (" + best.label + ")" else null,
        if (bars.size > 1) bars.first().label + " – " + bars.last().label else null
    ).joinToString(". ")
    Column(modifier.clearAndSetSemantics { contentDescription = spoken }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(word(W.srep_chart), Modifier.weight(1f), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (top > 0.0) Text(word(W.srep_chart_top, Format.moneyLtr(top)), color = c.textMuted, fontSize = 12.sp)
        }
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(height)) {
            val n = bars.size
            if (n == 0) return@Canvas
            val slot = size.width / n
            val w = (slot * 0.72f).coerceAtLeast(1f)
            bars.forEachIndexed { i, b ->
                val h = if (top > 0.0) (b.revenue / top * size.height).toFloat().coerceAtLeast(if (b.revenue > 0.0) 2f else 0f) else 0f
                val bar = if (h > 0f) h else 2f
                val x = if (rtl) size.width - (i + 1) * slot + (slot - w) / 2 else i * slot + (slot - w) / 2
                drawRect(if (h > 0f) fill else empty, topLeft = androidx.compose.ui.geometry.Offset(x, size.height - bar), size = androidx.compose.ui.geometry.Size(w, bar))
            }
        }
        if (bars.isNotEmpty()) Row(Modifier.fillMaxWidth()) {
            Text(bars.first().label, color = c.textMuted, fontSize = 11.sp, maxLines = 1)
            Spacer(Modifier.weight(1f))
            if (bars.size > 2) Text(bars[bars.size / 2].label, color = c.textMuted, fontSize = 11.sp, maxLines = 1)
            Spacer(Modifier.weight(1f))
            if (bars.size > 1) Text(bars.last().label, color = c.textMuted, fontSize = 11.sp, maxLines = 1)
        }
    }
}
