package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.CsvImport
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word

/**
 * Customers from another ledger app (Phase 9d), shown before anything is
 * written: how many the file holds, how many are already in the book (left
 * alone, never doubled), the first few as they will come in, and which way
 * the file's sign runs — apps disagree, and a wrong guess would turn every
 * debt into a credit, so the owner sees the result and chooses.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ImportPreviewDialog(
    fresh: List<CsvImport.Row>,
    skipped: Int,
    onCancel: () -> Unit,
    onImport: (List<CsvImport.Row>) -> Unit,
    /** How the file was read (which column the balance came from, total rows left out), or null when not known. */
    read: CsvImport.Read? = null,
    /** What was left out and why, beside [fresh] and [skipped]. */
    incoming: CsvImport.Incoming? = null
) {
    val c = LocalRoshanColors.current
    var owesMe by remember { mutableStateOf(true) }
    // Customers or suppliers, asked when the file does not say (the owner, 22 Dec 2026): null until answered.
    val asks = read != null && incoming != null && CsvImport.asksKind(read.rows)
    var customers by remember { mutableStateOf<Boolean?>(null) }
    val chosen = customers
    @Suppress("NAME_SHADOWING")
    val incoming = if (asks && chosen != null) remember(chosen, incoming) { incoming!!.asKind(chosen) } else incoming
    @Suppress("NAME_SHADOWING")
    val fresh = if (asks) incoming!!.fresh else fresh
    @Suppress("NAME_SHADOWING")
    val skipped = if (asks) incoming!!.skipped else skipped
    val rows = CsvImport.signed(fresh, owesMe)
    val title = word(W.import_csv)
    // In the app's frame (Marhala 4): the figures and the sign's choice first, Import the one accent button.
    AppDialog(onCloseRequest = onCancel, title = title, state = rememberDialogState(width = fitW(560.dp), height = fitH(600.dp))) {
        DialogFrame(title, onClose = onCancel, footer = {
            CancelButton(onCancel, kind = ButtonKind.STANDARD)
            FluentButton(word(W.import_csv_go), { onImport(rows) }, kind = ButtonKind.ACCENT, enabled = rows.isNotEmpty() && (!asks || chosen != null))
        }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (asks) {
                    Text(word(W.import_ask_kind), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (one in listOf(true, false)) FluentButton(
                            word(if (one) W.filter_type_customers else W.filter_type_suppliers), { customers = one },
                            kind = if (chosen == one) ButtonKind.ACCENT else ButtonKind.STANDARD
                        )
                    }
                }
                // Two figures, never one net (25 Oct 2026, the audit): what comes in to collect and what
                // comes in owed out, each with its side, so flipping the file's sign shows on screen.
                Text(plural(if (rows.isNotEmpty() && rows.all { it.isCustomer == false }) WP.supplier_count else WP.customer_count, rows.size, rows.size), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                // Two lines where one does not hold them (RK-277).
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(word(W.you_will_get) + "  " + Format.moneyLtr(rows.filter { it.balance > 0 }.sumOf { it.balance }), color = c.owedToMe, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(word(W.you_will_give) + "  " + Format.moneyLtr(rows.filter { it.balance < 0 }.sumOf { -it.balance }), color = c.iOwe, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                // Which column was taken as the balance (H2-01, H2-02): said first, so a wrong one is seen before anything is written.
                read?.let { r ->
                    val sides = r.sides
                    val from = r.balanceFrom
                    when {
                        sides != null -> Text(word(W.import_balance_sides, Format.isolate(sides.first), Format.isolate(sides.second)), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        from != null -> Text(word(W.import_balance_from, Format.isolate(from)), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (r.totalsLeftOut > 0) Text(word(W.import_total_rows, r.totalsLeftOut), color = c.textMuted, fontSize = 13.sp)
                }
                rows.count { it.isCustomer == false }.takeIf { it > 0 }?.let { n -> Text(word(W.import_suppliers, n), color = c.ink, fontSize = 13.sp) }
                incoming?.let { left ->
                    val twice = left.twice
                    if (twice.isNotEmpty()) {
                        Text(word(W.import_twice, twice.take(5).joinToString(", ") { Format.isolate(it.name) + " " + Format.moneyLtr(kotlin.math.abs(it.balance)) }), color = c.owedToMe, fontSize = 13.sp)
                        if (twice.size > 5) Text(word(W.showing_some, 5, twice.size), color = c.textMuted, fontSize = 12.sp)
                    }
                    if (left.sameName > 0) Text(word(W.import_same_name, left.sameName), color = c.ink, fontSize = 13.sp)
                    if (left.inBin.isNotEmpty()) Text(word(W.import_in_bin, left.inBin.size), color = c.textMuted, fontSize = 13.sp)
                }
                if (skipped > 0) Text(word(W.import_csv_skipped, skipped), color = c.textMuted, fontSize = 13.sp)
                // Balances not read as figures, said before anything is written (3 Nov 2026 audit, M40).
                fresh.count { it.unreadable }.takeIf { it > 0 }?.let { n ->
                    Text(word(W.import_csv_unreadable, n), color = c.iOwe, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(word(W.import_csv_sign), color = c.ink, fontSize = 13.sp)
                TwoWay(word(W.import_csv_owes_me), word(W.import_csv_i_owe), owesMe) { owesMe = it }
                Rule()
                val (first, last) = previewEnds(rows)
                first.forEach { ImportRow(it) }
                if (last.isNotEmpty()) {
                    if (first.size + last.size < rows.size) Text("…", color = c.textMuted)
                    // A totals line or a wrong column shows at the file's end, which was never seen.
                    Text(word(W.import_last_rows), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    last.forEach { ImportRow(it) }
                }
            }
        }
    }
}

/** An import that went in: how many, OK, and the way back for a wrong file ([UndoImportDialog] asks before it does anything). */
@Composable
internal fun ImportDoneDialog(added: Int, onUndo: () -> Unit, onClose: () -> Unit) {
    val title = word(W.import_csv)
    AppDialog(onCloseRequest = onClose, title = title, state = rememberDialogState(width = fitW(480.dp), height = fitH(260.dp))) {
        // Nothing to type here: Enter is OK, never the undo.
        LocalDialogChrome.current?.answer?.plainEnter = true
        DialogFrame(title, onClose = onClose, footer = {
            FluentButton(word(W.import_undo), onUndo, kind = ButtonKind.STANDARD)
            FluentButton(word(W.ok), onClose, kind = ButtonKind.ACCENT)
        }) {
            Text(word(W.import_csv_done, added), color = LocalRoshanColors.current.ink, fontSize = 14.sp)
        }
    }
}

/** The phone's question before the last import is taken back: how many people it is about, and who stays. */
@Composable
internal fun UndoImportDialog(people: Int, onUndo: () -> Unit, onDismiss: () -> Unit) =
    AskDialog(word(W.import_undo), word(W.import_undo_body, people), word(W.import_undo), onConfirm = onUndo, onDismiss = onDismiss, danger = true)

/** What an undone import says, as the phone: how many went to the bin, and how many stayed for their newer entries. */
internal fun importUndoneText(words: Words, taken: Int, left: Int): String =
    listOfNotNull(words.text(W.import_undone, taken), if (left > 0) words.text(W.import_undone_left, left) else null).joinToString("\n\n")

/** The rows shown before an import: the first [head], and the last [tail] of the rest, none of them twice. */
internal fun <T> previewEnds(rows: List<T>, head: Int = 6, tail: Int = 3): Pair<List<T>, List<T>> =
    rows.take(head) to rows.drop(head).takeLast(tail)

/** One customer as he will come in: his name and number, his balance and its side in words. */
@Composable
private fun ImportRow(r: CsvImport.Row) {
    val c = LocalRoshanColors.current
    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(Format.name(r.name), color = c.ink, fontSize = 14.sp)
            r.phone?.let { Text(Format.ltr(it), color = c.textMuted, fontSize = 12.sp) }
        }
        Column(Modifier.padding(start = 12.dp), horizontalAlignment = Alignment.End) {
            Text(
                Format.money(kotlin.math.abs(r.balance)),
                color = when { com.innovation313.roshankhata.data.Money.isZero(r.balance) -> c.ink; r.balance > 0 -> c.owedToMe; else -> c.iOwe }, fontSize = 14.sp, fontWeight = FontWeight.Bold
            )
            // Its side in words too, not by colour alone.
            Text(word(com.innovation313.roshankhata.screens.balanceSideWord(r.balance)), color = c.textMuted, fontSize = 11.sp)
        }
    }
}
