package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.lastDigit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.SalesReport
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.screens.ReportPeriod
import com.innovation313.roshankhata.screens.ReportView
import com.innovation313.roshankhata.screens.periodWindow
import com.innovation313.roshankhata.screens.reportCells
import com.innovation313.roshankhata.screens.reportRows
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The sales report's window: the period's chip and the owner's own days behind it. */
internal data class SalesAsk(val period: ReportPeriod, val custom: Pair<Long, Long>?)

/**
 * The sales report (POS Phase 7): a period, a view (by day / item / category /
 * customer / cashier / hour, tax, profit and loss, not selling), the rows
 * (the same rows the phone shows — reportRows), to Excel or a sheet.
 */
@Composable
fun SalesReportPane(
    dao: KhataDao, words: Words, rtl: Boolean, shopName: String?, reload: Int,
    /** Opened on one of its own periods (Hudhud's "is hafte ki sale" card, the phone's EXTRA_PERIOD). */
    startPeriod: ReportPeriod? = null,
    /** Opened on the owner's own days, the first and the last day's first moment (the phone's EXTRA_FIRST_DAY/LAST_DAY). */
    startDays: Pair<Long, Long>? = null,
    /** Told once the start above is taken, so a later visit opens as usual. */
    onStarted: () -> Unit = {}
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    var period by remember { mutableStateOf(ReportPeriod.TODAY) }
    // The owner's own days (21 Oct 2026): the first and the last, whole days.
    var first by remember { mutableStateOf<Long?>(null) }
    var last by remember { mutableStateOf<Long?>(null) }
    var picking by remember { mutableStateOf<Boolean?>(null) } // true: the first day, false: the last
    val custom = first?.let { a -> a to (last ?: a) }
    var view by remember { mutableStateOf(ReportView.ITEM) }
    // The report with the period it was worked out for ([Windowed]): the chips turn at once, the figures when they are read.
    var load by remember { mutableStateOf<LoadState<Windowed<SalesAsk, SalesReport>>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    var told by remember { mutableStateOf<String?>(null) }
    // What a Hudhud card asked the page to open on (17 Nov 2026): the same days the card's figure was summed over.
    LaunchedEffect(startPeriod, startDays) {
        if (startPeriod == null && startDays == null) return@LaunchedEffect
        if (startDays != null) {
            first = startDays.first
            last = startDays.second
            period = ReportPeriod.CUSTOM
        } else if (startPeriod != null) {
            period = startPeriod
        }
        onStarted()
    }
    val asked = SalesAsk(period, custom)
    val day = rememberToday()
    LaunchedEffect(asked, reload, again, day) {
        if (load !is LoadState.Ready) load = LoadState.Reading
        val (from, to) = periodWindow(asked.period, custom = asked.custom)
        load = loadOrFail("Sales report") { Windowed(asked, withContext(Dispatchers.IO) { SalesReport.compute(dao, from, to) }) }
    }
    picking?.let { start ->
        DayPicker(if (start) first else last ?: first, onPick = { day ->
            if (start) first = day else last = day
            if (first == null) first = day
            period = ReportPeriod.CUSTOM
            picking = null
        }, onDismiss = { picking = null })
    }
    val shown = (load as? LoadState.Ready)?.value
    val r = shown?.rows
    // Only the asked period's own figures leave the page.
    val current = load.answers(asked) != null
    var chartShown by remember { mutableStateOf(true) }
    var chartTouched by remember { mutableStateOf(false) }
    val table = r?.let { reportRows(it, view) }
    // The file's rows are plain figures under named columns, so Excel adds them up; the page and the sheet keep theirs.
    val cells = r?.let { reportCells(it, view) }
    // The page's line follows the chips; the sheet is headed by the period its own rows were read for.
    val heading = word(view.wordKey) wideDot com.innovation313.roshankhata.screens.periodLabel(period, custom)
    val sheetPeriod = (shown?.window ?: asked).let { com.innovation313.roshankhata.screens.periodLabel(it.period, it.custom) }
    val sheetHeading = word(view.wordKey) wideDot sheetPeriod
    // A refused export asks a manager's PIN as every other export does, and the file is written down in who did
    // what (25 Oct 2026, the audit: it said "access denied" and nothing else); what it says comes as a note, not
    // in place of the page's line for good.
    fun exportCsv(t: Pair<List<String>, List<List<String>>>) = Gates.need(Access.Permission.EXPORT) export@{
        val file = saveAs(words.text(W.export_excel), "RoshanKhata_Sales_" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ENGLISH).format(java.util.Date()), "csv") ?: return@export
        val csv = StringBuilder("\ufeff")
        (listOf(t.first) + t.second).forEach { row -> com.innovation313.roshankhata.data.CsvCell.appendRow(csv, row) }
        scope.launch {
            told = runCatching {
                withContext(Dispatchers.IO) {
                    writeWhole(file) { it.writeText(csv.toString(), Charsets.UTF_8) }
                    runCatching { dao.log(com.innovation313.roshankhata.data.AuditAction.EXPORT, Access.userName, detail = file.name) }
                }
            }.map { words.text(W.report_saved_to, file.absolutePath) }.getOrElse { failText(words, it) }
        }
    }
    FluentPage(word(W.sales_report_title), heading, scroll = false, actions = {
        FluentButton(word(W.export_excel), { if (current) cells?.let { exportCsv(it) } }, kind = ButtonKind.STANDARD, icon = "ic_download", enabled = current)
        FluentButton(word(W.ledger_pdf_button), {
            val t = table?.takeIf { current } ?: return@FluentButton
            // The sheet carries the file's figures, so it asks what the file asks and is written in Who did what (22 Dec 2026).
            scope.launch {
                exportSheet(dao, words.text(W.sales_report_title) + " · " + words.text(view.wordKey) + "  ·  " + sheetPeriod) {
                    StatementPrint.show(
                        TablePrint(rtl, shopName ?: words.text(W.app_name), words.text(W.sales_report_title) wideDot sheetHeading, t.first, t.second, made = madeLine(words)) { p, of -> words.text(W.pdf_stmt_page, p, of) },
                        words.text(W.sales_report_title)
                    )
                }
            }
        }, kind = ButtonKind.ACCENT, icon = "ic_pdf_doc", enabled = current)
    }) {
        // A row that shows its bar when the two date boxes stand past the edge (it scrolled with no sign of it).
        PillRow(Modifier.fillMaxWidth()) {
            ReportPeriod.values().forEach { p ->
                FluentPill(word(p.wordKey), period == p) { if (p == ReportPeriod.CUSTOM && first == null) picking = true else period = p }
            }
            if (period == ReportPeriod.CUSTOM) {
                DateBox(null, first?.let { Format.dateOnly(it) }, word(W.report_start_date), { picking = true }, Modifier.width(170.dp))
                DateBox(null, (last ?: first)?.let { Format.dateOnly(it) }, word(W.report_end_date), { picking = false }, Modifier.width(170.dp))
            }
        }
        PillRow(Modifier.fillMaxWidth()) {
            ReportView.values().forEach { v -> FluentPill(word(v.wordKey), view == v) { view = v } }
            // The chart is the owner's to show or hide; it steps aside by itself only until he chooses (25 Oct 2026,
            // the audit: once aside on a laptop it never came back).
            if (r != null && r.revenue > 0.0) FluentPill(word(W.srep_chart), chartShown) { chartTouched = true; chartShown = !chartShown }
        }
        if (r == null) {
            LoadBox(load, { again++ }) { }
            return@FluentPage
        }
        val fade = Modifier.alpha(if (current) 1f else 0.45f)
        Row(fade.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FigureCard(word(W.srep_revenue), Format.money(r.revenue), c.ink, Modifier.weight(1f))
            FigureCard(word(W.srep_col_count), r.saleCount.toString(), c.inkSoft, Modifier.weight(1f))
            // A loss carries its minus (21 Oct 2026: it printed as a red positive figure).
            // A net only when every item sold has its cost (25 Oct 2026, the audit: with none known it was the
            // expenses alone, shown as a loss); else a dash and what it needs.
            val net = r.netOrNull
            FigureCard(word(W.srep_net), net?.let { Format.ltr(Format.signedIfNegative(it)) } ?: "–", if ((net ?: 0.0) < 0) c.owedToMe else Look.accent, Modifier.weight(1f),
                under = if (r.costComplete) words.text(W.srep_cost_known, Format.moneyLtr(r.costKnownRevenue)) else null)
        }
        // Why there is no net profit, and what to do about it, whole: under the card its end was cut (22 Dec 2026).
        if (!r.costComplete) Note(word(W.srep_net_unknown))
        // The chart (21 Oct 2026): a bar per hour, day or month of the window, from the same lines.
        // On a laptop's short window the chart steps aside once the table would get too little room
        // (21 Oct 2026: at 1366x768 the table was squeezed to nothing). Once aside, it stays aside.
        if (r.revenue > 0.0 && chartShown) {
            com.innovation313.roshankhata.screens.SalesChart(r.bars(), fade.fillMaxWidth().card().padding(14.dp), height = 96.dp)
        }
        val density = androidx.compose.ui.platform.LocalDensity.current
        ListCard(fade.weight(1f).onSizeChanged { if (!chartTouched && chartShown && with(density) { it.height.toDp() } < 220.dp) chartShown = false }) {
            if (table == null || table.second.isEmpty()) Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text(word(W.srep_none), color = c.textMuted) }
            else {
                val (head, all) = table
                // The sentence stands above, in full; the sheet keeps it as its last line.
                val why = word(W.srep_net_unknown)
                val rows = all.filter { it.firstOrNull() != why }
                val widths = head.mapIndexed { i, _ -> if (i == 0) 4 else 2 }
                if (head.any { it.isNotEmpty() }) WeightedHead(head.zip(widths.map { it.toFloat() }), endAligned = head.indices.filter { it > 0 }.toSet())
                ListBox(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(rows) { cells ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            cells.forEachIndexed { i, v ->
                                Text(if (i == 0) v else com.innovation313.roshankhata.ui.Format.figure(v), Modifier.weight(widths.getOrElse(i) { 2 }.toFloat()).let { m -> if (i > 0) m.lastDigit(i) else m }, color = c.ink, fontSize = if (i == 0) 14.sp else 13.sp,
                                    fontWeight = if (i == 0) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    textAlign = if (i == 0) TextAlign.Start else TextAlign.End)
                            }
                        }
                        Rule()
                    }
                }
            }
        }
    }
    told?.let { text -> TellDialog(word(W.export_excel), text, { told = null }) }
}
