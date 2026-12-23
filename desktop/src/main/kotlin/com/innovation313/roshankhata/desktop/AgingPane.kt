package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.lastDigit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.Aging
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.LedgerCsv
import com.innovation313.roshankhata.screens.AGING_WORDS
import com.innovation313.roshankhata.screens.AgingBar
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.screens.agingColor
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A table figure's sizes, the largest that fits its column (sp). */
private val AGING_SIZES = listOf(14, 13, 12, 11, 10)

/**
 * Dues by age on the computer (21 Oct 2026): who owes me — or whom I owe —
 * split into 0–30, 31–60, 61–90 and over 90 days ([Aging], the phone's same
 * figures), a figure card per bucket, then a table with the oldest money
 * first. A row opens the party in Khata; the table goes to Excel or a sheet.
 */
@Composable
fun AgingPane(dao: KhataDao, words: Words, rtl: Boolean, shopName: String?, reload: Int, onParty: (Long) -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    var load by remember { mutableStateOf<LoadState<Aging.Report>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    var owedToMe by remember { mutableStateOf(true) }
    var told by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reload, again) {
        if (load !is LoadState.Ready) load = LoadState.Reading
        load = loadOrFail("Dues by age") { withContext(Dispatchers.IO) { Aging.compute(dao) } }
    }
    val r = (load as? LoadState.Ready)?.value
    val rows = r?.let { if (owedToMe) it.receivable else it.payable }.orEmpty()
    val totals = r?.let { if (owedToMe) it.receivableTotals else it.payableTotals } ?: List(Aging.BUCKETS) { 0.0 }
    val bucketWords = AGING_WORDS.map { word(it) }
    val head = listOf(word(W.name)) + bucketWords + word(W.aging_total)
    val cells = rows.map { row -> listOf(Format.name(row.name)) + row.buckets.map { if (it > 0.0) Format.money(it) else "–" } + Format.money(row.balance) }
    val side = word(if (owedToMe) W.i_have_to_get else W.i_have_to_give)

    // A refused export asks a manager's PIN, and the file is written down in who did what (25 Oct 2026, the
    // audit: "access denied" and nothing else); its note comes as a dialog, not in place of the page's line.
    fun exportCsv() = Gates.need(Access.Permission.EXPORT) export@{
        val file = saveAs(words.text(W.export_excel), "RoshanKhata_Dues_" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ENGLISH).format(java.util.Date()), "csv") ?: return@export
        // Figures plain in the file (no currency sign), so Excel adds them up.
        val plain = rows.map { row -> listOf(row.name) + row.buckets.map { LedgerCsv.plain(it) } + LedgerCsv.plain(row.balance) }
        val csv = StringBuilder("\ufeff")
        (listOf(head) + plain).forEach { line -> com.innovation313.roshankhata.data.CsvCell.appendRow(csv, line) }
        scope.launch {
            told = runCatching {
                withContext(Dispatchers.IO) {
                    writeWhole(file) { it.writeText(csv.toString(), Charsets.UTF_8) }
                    runCatching { dao.log(com.innovation313.roshankhata.data.AuditAction.EXPORT, Access.userName, detail = file.name) }
                }
            }.map { words.text(W.report_saved_to, file.absolutePath) }.getOrElse { failText(words, it) }
        }
    }
    FluentPage(word(W.aging_title), side, scroll = false, actions = {
        FluentButton(word(W.export_excel), { exportCsv() }, kind = ButtonKind.STANDARD, icon = "ic_download", enabled = rows.isNotEmpty())
        FluentButton(word(W.ledger_pdf_button), {
            // Every customer's dues leave the book: what the Excel file asks, the sheet asks (22 Dec 2026).
            scope.launch {
                exportSheet(dao, words.text(W.aging_title) + " · " + side) {
                    StatementPrint.show(
                        // With the totals under the names, as the page's cards show them (25 Oct 2026, the audit).
                        TablePrint(rtl, shopName ?: words.text(W.app_name), words.text(W.aging_title) wideDot side, head, cells,
                            totals = listOf(words.text(W.aging_total)) + totals.map { if (it > 0.0) Format.money(it) else "–" } + Format.money(totals.sum()),
                            made = madeLine(words)
                        ) { p, of -> words.text(W.pdf_stmt_page, p, of) },
                        words.text(W.aging_title)
                    )
                }
            }
        }, kind = ButtonKind.ACCENT, icon = "ic_pdf_doc", enabled = rows.isNotEmpty())
    }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FluentPill(word(W.i_have_to_get), owedToMe) { owedToMe = true }
            FluentPill(word(W.i_have_to_give), !owedToMe) { owedToMe = false }
            Spacer(Modifier.weight(1f))
            // The whole of it, which the four cards share out (25 Oct 2026, the audit: no total on the page).
            if (r != null) Text(word(W.aging_total) + "  " + Format.money(totals.sum()), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
        Text(word(W.aging_help), color = c.textMuted, fontSize = 12.sp)
        // Nought owed is said only once the book was read (a busy book said "Rs 0").
        if (r == null) {
            LoadBox(load, { again++ }) { }
            return@FluentPage
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Two by two on a narrow window or with large text: four across cut a long figure.
            val across = if (maxWidth < 900.dp || LocalDensity.current.fontScale >= 1.15f) 2 else 4
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                totals.withIndex().chunked(across).forEach { part ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        part.forEach { (i, t) ->
                            // Each card wears its bar's colour: the key to the bars below (the audit: none was given).
                            FigureCard(bucketWords[i], Format.money(t), if (i == Aging.BUCKETS - 1 && t > 0.0) c.owedToMe else c.ink, Modifier.weight(1f), swatch = agingColor(i))
                        }
                    }
                }
            }
        }
        if (totals.sum() > 0.0) AgingBar(totals, Modifier.fillMaxWidth())
        ListCard(Modifier.weight(1f)) {
            if (rows.isEmpty()) Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text(word(W.aging_none), color = c.textMuted) }
            else {
                val widths = listOf(4f, 2f, 2f, 2f, 2f, 2f)
                WeightedHead(head.zip(widths), endAligned = (1 until head.size).toSet())
                ListBox(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(rows, key = { it.partyId }) { row ->
                        Column(Modifier.fillMaxWidth().press { onParty(row.partyId) }.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(widths[0])) {
                                    Text(Format.name(row.name), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    row.oldest?.let { Text(word(W.aging_oldest, Format.dateOnly(it)), color = c.textMuted, fontSize = 12.sp, maxLines = 1) }
                                }
                                row.buckets.forEachIndexed { i, b ->
                                    MoneyText(if (b > 0.0) Format.money(b) else "–",
                                        if (i == Aging.BUCKETS - 1 && b > 0.0) c.owedToMe else if (b > 0.0) c.ink else c.textMuted,
                                        Modifier.weight(widths[i + 1]).lastDigit(i), sizes = AGING_SIZES, weight = FontWeight.Normal, align = TextAlign.End)
                                }
                                MoneyText(Format.money(row.balance), c.ink, Modifier.weight(widths.last()).lastDigit(Aging.BUCKETS), sizes = AGING_SIZES, align = TextAlign.End)
                            }
                            AgingBar(row.buckets, Modifier.fillMaxWidth())
                        }
                        Rule()
                    }
                }
            }
        }
    }
    told?.let { text -> TellDialog(word(W.export_excel), text, { told = null }) }
}
