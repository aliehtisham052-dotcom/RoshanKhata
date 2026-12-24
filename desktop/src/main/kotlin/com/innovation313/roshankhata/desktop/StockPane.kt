package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.lastDigit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.InspectorBatch
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The stock register on the computer (KMP Phase 7y), the batch part of the
 * phone's InspectorReport: every batch still on the shelf (arrived minus
 * what was sold from that batch — "not more than", the safe direction),
 * its expiry, expired ones in red and those inside the chosen 30/60/90-day
 * window marked. A fact about today, so no date range. Its PDF is the phone's
 * full inspector document ([designs]); the short table only where there are no
 * designs to draw it with.
 */
@Composable
fun StockPane(
    dao: KhataDao, words: Words, rtl: Boolean, shopName: String?, reload: Int,
    /** The words, shop and pictures the phone's inspector document draws with; the short table when null. */
    designs: (() -> com.innovation313.roshankhata.desktop.invoice.Context)? = null
) {
    val scope = rememberSaveScope()
    var told by remember { mutableStateOf<String?>(null) }
    val c = LocalRoshanColors.current
    var state by remember { mutableStateOf<LoadState<List<InspectorBatch>>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    var window by remember { mutableStateOf(60) }
    // Read again whenever stock moves anywhere (a sale here or on the phone, a return, a write-off), as Expiry is.
    var moved by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { runCatching { dao.observeBatchMoves().collect { moved++ } }.onFailure { DeskKit.note("Stock moves", it) } }
    LaunchedEffect(reload, moved, again) {
        // What is left of each batch by the one rule (Fefo.register, Marhala 3): written off, returned and
        // sold in packs taken off too, never more than the shelf; a batch with nothing left is not listed.
        val read = loadOrFail("Stock register") { withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.Fefo.register(dao) } }
        if (read is LoadState.Ready || state !is LoadState.Ready) state = read
    }
    val batches = (state as? LoadState.Ready)?.value.orEmpty()
    // The last moment of the window's last day, by the calendar (H3-15: now + N x 24 hours ended it at this hour of the day).
    val today = rememberToday()
    val cutoff = remember(window, today) { com.innovation313.roshankhata.data.DaySpans.dayStartAfter(today, window + 1) - 1 }
    // The phone's order (Marhala 4, the audit): expired first, then what expires within the window, soonest
    // first, then the rest by name in the reader's alphabet. The printed sheet keeps the same order.
    val shown = remember(batches, cutoff) {
        val (late, rest) = batches.partition { it.hasExpired }
        val (soon, later) = rest.partition { b -> b.expiryDate?.let { it <= cutoff } == true }
        late.sortedBy { it.expiryDate ?: Long.MAX_VALUE } + soon.sortedBy { it.expiryDate ?: Long.MAX_VALUE } +
            com.innovation313.roshankhata.data.NameOrder.sortedBy(later) { it.productName }
    }
    val expired = batches.count { it.hasExpired }
    val expiring = batches.count { b -> val e = b.expiryDate; e != null && !b.hasExpired && e <= cutoff }

    // Every shop's register; only an agri or medical shop's carries the inspector's label columns (RegisterStyle).
    val style = com.innovation313.roshankhata.data.RegisterStyle.of(LocalTrade.current.chosen)
    FluentPage(word(W.inspector_title), word(W.inspector_subtitle), scroll = false, actions = {
        FluentButton(word(W.ledger_pdf_button), kind = ButtonKind.ACCENT, icon = "ic_pdf_doc", enabled = shown.isNotEmpty(), onClick = {
            // The phone's full inspector document (InspectorReport, copied by gen_desktop_inspector.py): the
            // masthead, six summary cards, current stock, batch and expiry, company-wise stock, the label checklist.
            if (designs != null) {
                scope.launch {
                    told = null
                    // The whole shelf leaves the book: a manager's PIN and a row in Who did what, as on the phone (R6b-12, BC-3428).
                    exportSheet(dao, words.text(W.inspector_title)) {
                        val doc = withContext(Dispatchers.IO) {
                            runCatching { com.innovation313.roshankhata.desktop.invoice.InspectorReport.build(designs(), dao, window, style) }
                                .onFailure { DeskKit.note("Stock register paper", it) }.getOrNull()
                        }
                        if (doc == null) told = words.text(W.sheet_failed)
                        else StatementPrint.show(com.innovation313.roshankhata.desktop.invoice.DocumentPrint(doc), words.text(W.inspector_title))
                    }
                }
                return@FluentButton
            }
            val rows = shown.map { b ->
                listOf(
                    b.productName wideDot b.batchNumber?.let { words.text(W.pdf_reg_batch, it) },
                    b.expiryDate?.let { Format.dateOnly(it) } ?: "–",
                    Format.qty(b.remaining, b.unit)
                )
            }
            scope.launch { exportSheet(dao, words.text(W.inspector_title)) { StatementPrint.show(
                TablePrint(rtl, shopName ?: words.text(W.app_name), words.text(W.inspector_title) wideDot Format.dateOnly(System.currentTimeMillis()),
                    listOf(words.text(W.inspector_col_product), words.text(W.inspector_col_expiry), words.text(W.inspector_col_left)), rows, made = madeLine(words)
                ) { p, of -> words.text(W.pdf_stmt_page, p, of) },
                words.text(W.inspector_title)
            ) } }
        })
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(word(W.inspector_window_title), color = c.textMuted, fontSize = 12.sp)
            listOf(30 to W.inspector_window_30, 60 to W.inspector_window_60, 90 to W.inspector_window_90).forEach { (d, label) ->
                FluentPill(word(label), d == window) { window = d }
            }
        }
        // The page's figures as every page now shows them (FigureCard: the audit's two kinds of card).
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FigureCard(word(W.inspector_count_batches), batches.size.toString(), c.ink, Modifier.weight(1f), icon = "ic_register_stock", tint = Look.subtle)
            FigureCard(word(W.inspector_count_expired), expired.toString(), if (expired > 0) c.owedToMe else c.ink, Modifier.weight(1f), icon = "ic_calendar", tint = Look.getTint)
            FigureCard(word(W.inspector_count_expiring), expiring.toString(), if (expiring > 0) Look.warn else c.ink, Modifier.weight(1f), icon = "ic_calendar", tint = Look.warnTint)
        }
        if (state !is LoadState.Ready) LoadBox(state, onRetry = { state = LoadState.Reading; again++ }) { }
        else if (shown.isEmpty()) {
            EmptyState("ic_register_stock", word(W.inspector_empty), null, Modifier.weight(1f))
        } else ListCard(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(word(W.inspector_col_product), Modifier.weight(1f), color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(word(W.inspector_col_expiry), Modifier.width(textWide(120, 1.6f).dp), color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(word(W.inspector_col_left), Modifier.width(textWide(110, 1.6f).dp), color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            }
            Rule()
            ListBox(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(shown, key = { it.itemId }) { b ->
                    val e = b.expiryDate
                    val soon = e != null && !b.hasExpired && e <= cutoff
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(b.productName, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(listOfNotNull(b.batchNumber?.let { word(W.pdf_reg_batch, it) }, b.company, b.partyName).dotted("  ·  "),
                                color = c.textMuted, fontSize = 12.sp)
                        }
                        Text(e?.let { Format.dateOnly(it) } ?: "–", Modifier.width(textWide(120, 1.6f).dp),
                            color = when { b.hasExpired -> c.owedToMe; soon -> Look.warn; else -> c.ink },
                            fontSize = 14.sp, fontWeight = if (b.hasExpired || soon) FontWeight.Bold else FontWeight.Normal)
                        Text(Format.qty(b.remaining, b.unit), Modifier.width(textWide(110, 1.6f).dp).lastDigit(), color = c.ink, fontSize = 14.sp, textAlign = TextAlign.End)
                    }
                    Rule()
                }
            }
        }
    }
    told?.let { TellDialog(word(W.inspector_title), it, { told = null }) }
}
