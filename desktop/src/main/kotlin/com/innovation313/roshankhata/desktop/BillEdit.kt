package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.BatchBuyer
import com.innovation313.roshankhata.data.BillItem
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.DayMath
import com.innovation313.roshankhata.data.SupplierBill
import com.innovation313.roshankhata.data.TraceRow
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Correcting a bill (the phone's Edit Bill): its number, total, dates and
 * note. The supplier and cash/credit are shown locked, with the phone's
 * reason — moving a debt or erasing one is not a typo fix. A credit bill's
 * ledger entry follows in the same transaction (KhataDao.editSupplierBill).
 */
@Composable
fun BillEditDialog(dao: KhataDao, words: Words, billId: Long, supplierName: String, onDone: () -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    var bill by rememberSaveable { mutableStateOf<SupplierBill?>(null) }
    var unread by remember { mutableStateOf(false) }
    var again by remember { mutableStateOf(0) }
    LaunchedEffect(billId, again) {
        // A form brought back after a lock is measured against the bill it opened with (BC-3310, EditMerge).
        if (bill != null) return@LaunchedEffect
        // A bill that is gone or cannot be read opens nothing, and is not asked for again on the next click.
        when (val read = loadOrFail("Bill") { withContext(Dispatchers.IO) { dao.getBill(billId) } }) {
            is LoadState.Ready -> if (read.value == null) onDone() else bill = read.value
            else -> unread = true
        }
    }
    // Not readable just now: said, with Try again; the click did nothing (R6a-47).
    if (unread && bill == null) AppDialog(onCloseRequest = onDone, title = word(W.edit_bill), state = rememberDialogState(width = fitW(460.dp), height = fitH(280.dp))) {
        LoadBox(LoadState.Failed, onRetry = { unread = false; again++ }) { }
    }
    val b = bill ?: return
    var number by rememberSaveable(b.id) { mutableStateOf(b.billNumber.orEmpty()) }
    var total by rememberSaveable(b.id) { mutableStateOf(Calc.trim(b.totalAmount)) }
    var note by rememberSaveable(b.id) { mutableStateOf(b.note.orEmpty()) }
    var billDate by rememberSaveable(b.id) { mutableStateOf(b.billDate) }
    var dueDate by rememberSaveable(b.id) { mutableStateOf(b.dueDate) }
    var picking by remember { mutableStateOf<Int?>(null) }
    val amount = Calc.evalAmount(total)
    // Deleted or changed on the other device meanwhile: said here, and what was typed stays (BC-3303).
    var problem by remember(b.id) { mutableStateOf<String?>(null) }
    // Due before the bill was made is a slip of the picker: said, and not saved (RK-158).
    val dueTooEarly = dueBeforeBill(billDate, dueDate)
    val close = { if (!saving.busy) onDone() }
    AppDialog(onCloseRequest = close, dirty = { number != b.billNumber.orEmpty() || total != Calc.trim(b.totalAmount) || note != b.note.orEmpty() || billDate != b.billDate || dueDate != b.dueDate }, title = word(W.edit_bill), state = rememberDialogState(width = fitW(520.dp), height = fitH(640.dp))) {
        Column(
            Modifier.fillMaxSize().background(c.surface).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(Format.name(supplierName), color = c.ink, fontSize = 15.sp)
            Outlined(number, { number = it }, label = { Text(word(W.bill_number_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Outlined(total, { total = it }, label = { Text(word(W.bill_total_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
            Text(amount?.let { Format.money(it) } ?: word(Calc.amountWord(total)), color = if (amount == null) c.owedToMe else c.textMuted, fontSize = 13.sp)
            TextButton({ picking = 0 }) { Text(word(W.bill_date_set, Format.dateOnly(billDate)), color = c.brandGreenText) }
            // The bill's own words (25 Oct 2026, the audit: the button read "Pick the date on the cheque").
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ picking = 1 }) { Text(dueDate?.let { word(W.due_date_set, Format.dateOnly(it)) } ?: word(W.bill_due_date), color = c.brandGreenText) }
                if (dueDate != null) IconAction("ic_close", word(W.no_due_date), { dueDate = null })
            }
            if (dueTooEarly) StatusText(word(W.due_before_bill), bad = true)
            problem?.let { StatusText(it, bad = true) }
            Outlined(note, { note = it }, label = { Text(word(W.note_optional)) }, modifier = Modifier.fillMaxWidth())
            Text(word(W.edit_bill_cash_locked), color = c.textMuted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Spacer(Modifier.weight(1f))
                CancelButton(close, kind = ButtonKind.STANDARD, enabled = !saving.busy)
                FillButton(word(W.save), Look.accent, enabled = amount != null && amount > 0 && !dueTooEarly && !saving.busy) {
                    val a = amount ?: return@FillButton
                    val num = number.trim().ifEmpty { null }
                    val n = note.trim().ifEmpty { null }
                    // Closed only once it is written: a write that fails keeps what was typed (the scope says "not saved").
                    saving.run(scope) {
                        problem = null
                        val refused = withContext(Dispatchers.IO) {
                            try {
                                dao.editBill(b, b.copy(billNumber = num, totalAmount = a, billDate = billDate, dueDate = dueDate, note = n)) { no, said ->
                                    no?.let { words.text(W.bill_entry_note, it) } ?: said
                                }
                                null
                            } catch (e: com.innovation313.roshankhata.data.EditRefused) { e }
                        }
                        if (refused == null) onDone() else problem = failText(words, refused)
                    }
                }
            }
        }
        picking?.let { which ->
            DayPicker(if (which == 0) billDate else dueDate, onPick = { if (which == 0) billDate = it else dueDate = it; picking = null }, onDismiss = { picking = null })
        }
    }
}

/** Whether [due] falls on a day before the bill's own: a bill cannot be due before it was made. */
internal fun dueBeforeBill(billDate: Long, due: Long?): Boolean = due != null && due < DayMath.startOfDay(billDate)

/** A bill line added or corrected (KhataDao.saveBillLine); the bill's total and ledger entry are not touched. */
@Composable
fun BillLineDialog(dao: KhataDao, billId: Long, existing: BillItem?, onDone: () -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    val close = { if (!saving.busy) onDone() }
    AppDialog(
        onCloseRequest = close, onPreviewKeyEvent = escCloses(close),
        title = word(if (existing == null) W.add_item else W.edit_item),
        state = rememberDialogState(width = fitW(560.dp), height = fitH(560.dp))
    ) {
        Column(Modifier.fillMaxSize().background(c.surface).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp)) {
            // The boxes keep what was typed until the line is in the book (keepTyped): a failed write loses nothing.
            ItemForm(existing, products = rememberProductShelf(dao), enabled = !saving.busy, keepTyped = true) { line ->
                saving.run(scope) {
                    withContext(Dispatchers.IO) { dao.saveBillLine(billId, line) }
                    onDone()
                }
            }
            CancelButton(close, kind = ButtonKind.STANDARD, enabled = !saving.busy)
        }
    }
}

/**
 * "Who bought this batch?" (the phone's BatchBuyersDialog): each customer
 * with how much and when, biggest first. When some sales of the product were
 * saved with no batch, it says so — a recall list that looks complete but is
 * not is worse than none.
 */
@Composable
fun BatchBuyersDialog(dao: KhataDao, billItemId: Long, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    var state by remember { mutableStateOf<LoadState<Triple<BillItem, List<BatchBuyer>, Int>?>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    LaunchedEffect(billItemId, again) {
        state = LoadState.Reading
        state = loadOrFail("Batch buyers") {
            withContext(Dispatchers.IO) {
                dao.getBillItem(billItemId)?.let { item ->
                    Triple(item, dao.buyersOfBatch(billItemId), item.productId?.let { dao.untaggedSalesOfProduct(it) } ?: 0)
                }
            }
        }
    }
    val read = state
    if (read !is LoadState.Ready) {
        // A recall answer that could not be read is said, never left as a click that did nothing (RK-259).
        if (read is LoadState.Failed) AppDialog(onCloseRequest = onClose, title = word(W.batch_buyers_action), state = rememberDialogState(width = fitW(460.dp), height = fitH(280.dp))) {
            DialogFrame(word(W.batch_buyers_action), onClose = onClose, footer = { FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD) }) {
                LoadBox(read, onRetry = { again++ }) { }
            }
        }
        return
    }
    val (item, buyers, untagged) = read.value ?: run {
        // The line is gone: said, and closed by him, so another click on it asks again (R6a-48).
        TellDialog(word(W.batch_buyers_action), word(W.trace_no_results), onClose)
        return
    }
    // In the app's frame (Marhala 4, the audit: Material's dialog, its list in a fixed 380 dp).
    val title = word(W.batch_buyers_title, item.productName, item.batchNumber?.takeIf { it.isNotBlank() } ?: "—")
    AppDialog(onCloseRequest = onClose, title = title, state = rememberDialogState(width = fitW(560.dp), height = fitH(560.dp))) {
        DialogFrame(title, onClose = onClose, scroll = false, footer = { FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD) }) {
            if (buyers.isEmpty()) Text(word(W.batch_buyers_none), color = c.textMuted)
            if (untagged > 0) Text(plural(WP.batch_buyers_untagged, untagged, untagged), color = c.owedToMe, fontSize = 13.sp)
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(buyers, key = { it.partyId }) { b ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Avatar(b.partyName, 32, id = b.partyId)
                        Column(Modifier.weight(1f)) {
                            Text(Format.name(b.partyName), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            b.phone?.takeIf { it.isNotBlank() }?.let { Text(Format.ltr(it), color = c.textMuted, fontSize = 12.sp) }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(b.quantity?.let { Format.qty(it, b.unit) } ?: "—", color = c.ink, fontSize = 14.sp)
                            Text(Format.dateOnly(b.lastAt), color = c.textMuted, fontSize = 12.sp)
                        }
                    }
                    Rule()
                }
            }
        }
    }
}

/**
 * Trace a batch (the phone's Expiring screen search): which supplier, which
 * bill, how much came in — the ORIGINAL quantity, as an inspector asks it —
 * said as what came, beside what is left by the one rule (Marhala 4, the
 * audit: one bare figure here and another in the list below read as two
 * answers to one question). A row opens who bought from that batch.
 */
@Composable
fun BatchTraceCard(dao: KhataDao, onBuyers: (Long) -> Unit) {
    val c = LocalRoshanColors.current
    var query by remember { mutableStateOf("") }
    // Null: nothing asked. A search that failed is said as that, never as "no stock with that number" (RK-259).
    var found by remember { mutableStateOf<LoadState<List<TraceRow>>?>(null) }
    var again by remember { mutableStateOf(0) }
    var most by remember(query) { mutableStateOf(TRACE_ROWS) }
    var left by remember { mutableStateOf<Map<Long, com.innovation313.roshankhata.data.Fefo.Lot>>(emptyMap()) }
    LaunchedEffect(query, again) {
        val q = query.trim()
        if (q.length < 2) { found = null; return@LaunchedEffect }
        found = LoadState.Reading
        kotlinx.coroutines.delay(300)
        val read = loadOrFail("Batch trace") { withContext(Dispatchers.IO) { dao.traceBatch(q) } }
        left = if (read is LoadState.Ready && read.value.isNotEmpty()) {
            withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.Fefo.allLots(dao) }.getOrDefault(emptyMap()) }
        } else emptyMap()
        found = read
    }
    Column(Modifier.fillMaxWidth().card().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(word(W.trace_batch), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(word(W.trace_batch_help), color = c.textMuted, fontSize = 12.sp)
        Outlined(query, { query = it }, placeholder = { Text(word(W.trace_batch_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        found?.let { state -> LoadBox(state, onRetry = { again++ }) { list -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (list.isEmpty()) Text(word(W.trace_no_results), color = c.textMuted, fontSize = 13.sp)
            else Text(plural(WP.trace_results, list.size, list.size), color = c.textMuted, fontSize = 13.sp)
            list.take(most).forEach { b ->
                Row(Modifier.fillMaxWidth().press { onBuyers(b.itemId) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(b.productName wideDot word(W.batch_label, b.batchNumber.orEmpty()), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(
                            (b.billNumber?.takeIf { it.isNotBlank() }?.let { word(W.from_supplier_bill, Format.isolate(b.partyName), it) } ?: word(W.from_supplier, Format.isolate(b.partyName))) wideDot
                                word(W.trace_bought_on, Format.dateOnly(b.billDate)) wideDot
                                word(W.trace_came, Format.qty(b.quantity, b.unit)) wideDot
                                left[b.itemId]?.let { lot -> word(W.expiry_left, Format.qty(lot.left, lot.unit ?: b.unit)) },
                            color = c.textMuted, fontSize = 12.sp
                        )
                        // No expiry on the bill is said as that (RK-151: read as a date it was 1 Jan 1970).
                        Text(
                            b.expiryDate?.let { word(W.expiry_date) + ": " + Format.dateOnly(it) } ?: word(W.inspector_no_expiry),
                            color = c.textMuted, fontSize = 12.sp
                        )
                    }
                    Text(word(W.batch_buyers_action), color = c.brandGreenText, fontSize = 13.sp)
                }
            }
            ShowMore(most, list.size) { most += TRACE_ROWS }
        } } }
    }
}

/** How many trace results are drawn at once; the rest by "Show more". */
private const val TRACE_ROWS = 20

/** The foot of a list cut short: how many of how many are shown, and the way to the rest. Nothing when all are shown. */
@Composable
internal fun ShowMore(shown: Int, all: Int, onMore: () -> Unit) {
    if (shown >= all) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(word(W.showing_some, shown, all), color = LocalRoshanColors.current.textMuted, fontSize = 12.sp)
        FluentButton(word(W.show_more), onMore, kind = ButtonKind.SUBTLE)
    }
}

/**
 * Send part of a batch back to its supplier (the phone's BatchReturnDialog, Marhala 4): written as what it is in
 * the books — goods given on the supplier's own khata, the line tagged to this batch — so the batch's stock drops
 * and what the shop owes him drops by the credit, with no second stock rule. Up to what is left of the batch by
 * the one rule, in the bill line's own unit, at the bill's rate unless the owner changes it.
 */
@Composable
fun BatchReturnDialog(dao: KhataDao, billItemId: Long, onClose: () -> Unit, onDone: (String) -> Unit) {
    val c = LocalRoshanColors.current
    val words = com.innovation313.roshankhata.words.LocalWords.current
    val scope = rememberSaveScope()
    var facts by remember(billItemId) { mutableStateOf<ReturnFacts?>(null) }
    // "Nothing is left on the shelf" is said of a batch that was read, never of a book that could not be (R6a-46, BC-256).
    var read by remember(billItemId) { mutableStateOf<LoadState<Unit>>(LoadState.Reading) }
    var again by remember(billItemId) { mutableStateOf(0) }
    var qty by rememberSaveable(billItemId) { mutableStateOf("") }
    var rate by rememberSaveable(billItemId) { mutableStateOf("") }
    var problem by remember(billItemId) { mutableStateOf<String?>(null) }
    val saving = rememberSaving()
    LaunchedEffect(billItemId, again) {
        val got = loadOrFail("Batch return") {
            withContext(Dispatchers.IO) {
                val item = dao.getBillItem(billItemId) ?: return@withContext null
                val bill = dao.getBill(item.billId) ?: return@withContext null
                ReturnFacts(item, bill, dao.getParty(bill.partyId)?.name,
                    com.innovation313.roshankhata.data.Fefo.leftInBillUnit(dao, item.id) ?: item.quantity)
            }
        }
        val f = (got as? LoadState.Ready)?.value
        facts = f
        read = if (got is LoadState.Failed) got else LoadState.Ready(Unit)
        if (f != null && qty.isEmpty() && rate.isEmpty()) { qty = Calc.trim(f.left); rate = f.item.rate?.let { Calc.trim(it) }.orEmpty() }
    }
    val q = Calc.evalAmount(qty)
    val r = Calc.evalAmount(rate)
    val total = com.innovation313.roshankhata.data.LineMath.lineTotal(q, r)
    val title = word(W.return_title)
    val close = { if (!saving.busy) onClose() }
    AppDialog(onCloseRequest = close, title = title, state = rememberDialogState(width = fitW(500.dp), height = fitH(520.dp))) {
        val f = facts
        // It opens on what is left at the bill's rate, which is the app's; anything else is typing (RK-256).
        FormTyped { f != null && !saving.busy && (qty != Calc.trim(f.left) || rate != f.item.rate?.let { Calc.trim(it) }.orEmpty()) }
        DialogFrame(
            title,
            subtitle = f?.let { it.item.productName wideDot it.item.batchNumber?.takeIf { b -> b.isNotBlank() } },
            onClose = close,
            footerStart = { problem?.let { StatusText(it, bad = true) } },
            footer = {
                CancelButton(close, kind = ButtonKind.STANDARD, enabled = !saving.busy)
                if (f != null && f.left > 0.0) FluentButton(word(W.save), {
                    when {
                        q == null || q <= 0.0 || q > f.left + 1e-9 -> problem = words.text(W.return_bad_qty)
                        r == null || r <= 0.0 || total == null || total <= 0.0 -> problem = words.text(W.return_bad_rate)
                        else -> {
                            saving.run(scope) {
                                val line = com.innovation313.roshankhata.data.EntryItem.ofGoods(f.item.productName, q, f.item.unit, f.item.productId, f.item.id, r)
                                val done = withContext(Dispatchers.IO) {
                                    runCatching {
                                        // The logged write (RK-083): it lowers what the shop owes and takes stock off the shelf.
                                        dao.insertEntryWithItemsAudited(
                                            com.innovation313.roshankhata.data.LedgerEntry(
                                                partyId = f.bill.partyId, amount = total, isGiven = true,
                                                note = words.text(W.return_note, f.item.productName, f.item.batchNumber ?: "—"), entryNumber = ""
                                            ),
                                            listOfNotNull(line), paidNow = false
                                        )
                                    }
                                }
                                done.onSuccess { onDone(words.text(W.return_saved)) }.onFailure { problem = failText(words, it) }
                            }
                        }
                    }
                }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !saving.busy)
            }
        ) {
            when {
                read !is LoadState.Ready -> LoadBox(read, onRetry = { read = LoadState.Reading; again++ }) { }
                f == null || f.left <= 0.0 -> Text(word(W.return_nothing_left), color = c.ink, fontSize = 14.sp)
                else -> {
                    Text(word(W.return_info, f.item.productName, f.item.batchNumber ?: "—", Format.qty(f.left, f.item.unit), f.supplier ?: "—"), color = c.inkSoft, fontSize = 13.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FluentField(qty, { qty = it; problem = null }, Modifier.weight(1f), label = word(W.return_qty_hint), calc = com.innovation313.roshankhata.screens.CalcKind.QUANTITY)
                        FluentField(rate, { rate = it; problem = null }, Modifier.weight(1f), label = word(W.return_rate_hint),
                            prefix = com.innovation313.roshankhata.data.Currency.symbol, calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                    }
                    total?.let { Text(word(W.return_total, Format.moneyLtr(it)), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                    Text(word(W.return_help), color = c.textMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

/** What the return dialog read: the bill line, its bill, the supplier's name and what is left of it. */
private class ReturnFacts(val item: BillItem, val bill: SupplierBill, val supplier: String?, val left: Double)
