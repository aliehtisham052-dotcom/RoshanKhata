package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.OrderStatus
import com.innovation313.roshankhata.data.OrderSummary
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.PurchaseOrder
import com.innovation313.roshankhata.data.ReceiveDraft
import com.innovation313.roshankhata.data.ReceiveMath
import com.innovation313.roshankhata.data.PurchaseOrderWithLines
import com.innovation313.roshankhata.data.SupplierBill
import com.innovation313.roshankhata.data.OrderDraft
import com.innovation313.roshankhata.data.orderText
import com.innovation313.roshankhata.data.WhatsAppNumber
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.URLEncoder

/**
 * Purchase orders (POS Phase 6): what the shop asked a supplier for, sent as
 * a WhatsApp message or a sheet, marked sent, and turned into a supplier
 * bill when the goods arrive (receiveOrder — the same write a bill typed by
 * hand makes, so stock and the supplier's account follow as they always
 * have). "Order the low stock" starts an order from the products under
 * their warning level.
 */
@Composable
fun OrdersPane(
    dao: KhataDao, parties: List<PartyWithBalance>, words: Words, rtl: Boolean, shopName: String?,
    /** The low-stock automation's click (31 Oct 2026): start the low-stock draft at once, then [onStartedLow]. */
    startLow: Boolean = false, onStartedLow: () -> Unit = {},
    onChanged: () -> Unit
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val ordersRead by remember { dao.observeOrders() }.collectAsState(null)
    val orders = ordersRead.orEmpty()
    var editing by rememberSaveable { mutableStateOf<OrderDraft?>(null) }
    var receiving by rememberSaveable { mutableStateOf<PurchaseOrderWithLines?>(null) }
    var told by remember { mutableStateOf<String?>(null) }
    var toldBad by remember { mutableStateOf(false) }
    fun say(what: String, bad: Boolean = false) { told = what; toldBad = bad }
    val suppliers = parties.filter { !it.isCustomer }
    /** [read], or null once "could not be read" is on the page (23 Dec 2026, BC-3150, as the phone's OrdersScreen). */
    suspend fun <T> readOrSay(read: suspend () -> T): T? = when (val r = loadOrFail("Purchase orders") { withContext(Dispatchers.IO) { read() } }) {
        is LoadState.Ready -> r.value
        else -> { say(words.text(W.read_failed), bad = true); null }
    }

    // A cashier's order waits for a manager's PIN, as the counter's other stock work does (23 Oct 2026,
    // the review: it was refused flatly). The buttons show for everyone; each asks when it is pressed.
    /** Who gave the PIN when the open form was opened (null: the signed-in user's own right): Save writes the name down. */
    var formBy by rememberSaveable { mutableStateOf<String?>(null) }
    fun newOrder(lowOnly: Boolean) = Gates.needBy(Access.Permission.STOCK_ADJUST) { by ->
        formBy = by
        scope.launch {
            val products = readOrSay { dao.productsOnce() } ?: return@launch
            val draft = OrderDraft(null, products)
            if (lowOnly) {
                // The phone's rule (Automations.reorder, 31 Oct 2026): 30 days' sales or twice the low level, less the
                // shelf; nothing already on an open order; one supplier at a time, the one these came from last.
                // Not worked out is not "nothing is low": no empty order is opened.
                val lines = readOrSay { com.innovation313.roshankhata.data.Automations.reorder(dao, System.currentTimeMillis()) } ?: return@launch
                val (supplier, picked) = com.innovation313.roshankhata.data.Automations.firstOrder(lines)
                picked.forEach { r -> products.firstOrNull { it.id == r.productId }?.let { p -> draft.add(p, r.qty) } }
                if (supplier != null && suppliers.any { it.id == supplier }) draft.partyId = supplier
            }
            editing = draft
        }
    }
    LaunchedEffect(startLow) { if (startLow) { onStartedLow(); newOrder(true) } }

    editing?.let { draft ->
        OrderDialog(dao, draft, suppliers, by = formBy, onClose = { editing = null }) { id ->
            editing = null; onChanged()
            say(words.text(W.po_saved, id.toString()))
        }
    }
    receiving?.let { o -> ReceiveDialog(dao, o, words, by = formBy, onClose = { receiving = null }) { say(it); receiving = null; onChanged() } }

    FluentPage(word(W.po_title), word(W.po_subtitle), scroll = false, actions = {
        FluentButton(word(W.po_from_low), { newOrder(true) }, kind = ButtonKind.STANDARD)
        FluentButton(word(W.po_new), { newOrder(false) }, kind = ButtonKind.ACCENT, icon = "ic_add_plain")
    }) {
        SaidLine(told, toldBad) { told = null }
        if (ordersRead == null) LoadBox(LoadState.Reading, onRetry = {}) { }
        else if (orders.isEmpty()) EmptyState("ic_tile_bills", word(W.po_none), null, Modifier.weight(1f)) {
            FluentButton(word(W.po_new), { newOrder(false) }, kind = ButtonKind.ACCENT, icon = "ic_add_plain")
        } else ListCard(Modifier.weight(1f)) {
            ListBox(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(orders, key = { it.id }) { o ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(Format.ltr(o.orderNumber), Modifier.width(textWide(100, 2f).dp), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        Column(Modifier.weight(1f)) {
                            Text(Format.name(o.partyName), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Format.dateTime(o.timestamp) dot plural(WP.items_count, o.itemCount, o.itemCount), color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Tag(statusWord(o.status), if (o.status == OrderStatus.RECEIVED) Look.accent else c.inkSoft, if (o.status == OrderStatus.RECEIVED) Look.accentTint else Look.subtle)
                        OrderActions(dao, o, suppliers, words, rtl, shopName,
                            onEdit = { Gates.needBy(Access.Permission.STOCK_ADJUST) { by -> formBy = by; scope.launch { val full = readOrSay { dao.orderWithLines(o.id) } ?: return@launch; val products = readOrSay { dao.productsOnce() } ?: return@launch; editing = OrderDraft(full, products) } } },
                            onReceive = { Gates.needBy(Access.Permission.STOCK_ADJUST) { by -> formBy = by; scope.launch { receiving = readOrSay { dao.orderWithLines(o.id) } } } },
                            onChanged = { onChanged() }, onTell = { what, bad -> say(what, bad) })
                    }
                    Rule()
                }
            }
        }
    }
}

@Composable
private fun statusWord(s: String): String = word(
    when (s) {
        OrderStatus.SENT -> W.po_status_sent
        OrderStatus.RECEIVED -> W.po_status_received
        OrderStatus.CLOSED -> W.po_status_closed
        else -> W.po_status_draft
    }
)

@Composable
private fun OrderActions(
    dao: KhataDao, o: OrderSummary, suppliers: List<PartyWithBalance>, words: Words, rtl: Boolean, shopName: String?,
    onEdit: () -> Unit, onReceive: () -> Unit, onChanged: () -> Unit,
    /** What happened, said in the page's line (a send that did not open, an order copied for a supplier with no number). */
    onTell: (String, Boolean) -> Unit = { _, _ -> }
) {
    val scope = rememberSaveScope()
    // Sending and closing ask a cashier for a PIN and leave a row (22 Dec 2026, the owner's decision); a status that was
    // not written is said, as the phone's page says it.
    fun setStatus(status: String, by: String?) {
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { dao.setOrderStatusAudited(o.id, status, by) } }
                // Received or closed on the phone meanwhile: nothing was written, and that is said (R6b-24).
                .onSuccess { if (!it) onTell(words.text(W.edit_refused_changed), true) }.onFailure { onTell(failText(words, it), true) }
            onChanged()
        }
    }
    fun gated(then: (String?) -> Unit) = Gates.needBy(Access.Permission.STOCK_ADJUST, then)
    var closeBy by remember(o.id) { mutableStateOf<String?>(null) }
    // Read off the window's thread (8 Nov 2026 review, m91: a runBlocking froze the window on a busy book).
    // The order's lines; null with "could not be read" said (23 Dec 2026, BC-3150).
    suspend fun lines() = withContext(Dispatchers.IO) { runCatching { dao.orderWithLines(o.id) } }.onFailure { onTell(words.text(W.read_failed), true) }.getOrNull()
    suspend fun text(): String? = lines()?.let { orderText(words, shopName, it, o.partyName) }
    fun print() {
        scope.launch {
            val full = lines() ?: return@launch
            StatementPrint.show(
                TablePrint(rtl, shopName ?: words.text(W.app_name), o.orderNumber wideDot o.partyName wideDot Format.dateOnly(o.timestamp),
                    listOf(words.text(W.pos_col_item), words.text(W.pos_col_qty), words.text(W.pos_col_rate)),
                    full.items.map { listOf(it.itemName, Calc.trim(it.quantity) + (com.innovation313.roshankhata.data.UnitWords.label(it.unit).let { u -> if (u.isEmpty()) "" else " $u" }), it.rate?.let { r -> Format.money(r) } ?: "") },
                    made = madeLine(words)
                ) { p, of -> words.text(W.pdf_stmt_page, p, of) }, o.orderNumber)
        }
    }
    // Asked first (RK-216): a closed order offers nothing any more, and the bare cross closed it in one click.
    var closing by remember(o.id) { mutableStateOf(false) }
    if (closing) AskDialog(
        title = word(W.po_close), text = word(W.order_close_ask, Format.ltr(o.orderNumber) dot Format.isolate(o.partyName)), confirm = word(W.po_close), danger = true,
        onConfirm = {
            closing = false
            setStatus(OrderStatus.CLOSED, closeBy)
        },
        onDismiss = { closing = false }
    )
    if (o.status != OrderStatus.DRAFT && o.status != OrderStatus.SENT) return
    // The two everyday steps in the row, the rest behind the more button (RK-258: six controls left the supplier's name no room).
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        val number = suppliers.firstOrNull { it.id == o.partyId }?.phone?.let { WhatsAppNumber.of(it) }
        // Marked sent only once WhatsApp opened with it (25 Oct 2026, the audit: with no number the order was
        // copied and still marked sent). No number: copied, said, and left for Mark sent.
        IconAction("ic_action_whatsapp", word(W.po_send), { gated { by -> scope.launch {
            val t = text() ?: return@launch
            if (number != null) {
                runCatching { java.awt.Desktop.getDesktop().browse(URI("https://wa.me/$number?text=" + URLEncoder.encode(t, "UTF-8").replace("+", "%20"))) }
                    .onSuccess { setStatus(OrderStatus.SENT, by) }.onFailure { onTell(failText(words, it), true) }
            } else {
                // "Copied" only when it was (RK-239): another program can hold the clipboard.
                val copied = withContext(Dispatchers.IO) { copyText(t) }
                onTell(words.text(if (copied) W.po_copied_no_number else W.copy_failed_clip), !copied)
            }
        } } })
        FluentButton(word(W.po_receive), onReceive, kind = ButtonKind.ACCENT)
        MoreMenu(listOfNotNull(
            if (o.status == OrderStatus.DRAFT) word(W.po_mark_sent) to { gated { by -> setStatus(OrderStatus.SENT, by) } } else null,
            word(W.pdf_preview) to { print() },
            if (o.status == OrderStatus.DRAFT) word(W.edit) to onEdit else null,
            word(W.po_close) to { gated { by -> closeBy = by; closing = true } }
        ))
    }
}

@Composable
private fun OrderDialog(dao: KhataDao, draft: OrderDraft, suppliers: List<PartyWithBalance>, by: String?, onClose: () -> Unit, saved: (String) -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    var query by remember { mutableStateOf("") }
    val title = word(if (draft.existing == null) W.po_new else W.edit)
    // Esc and the ✕ ask first once the order differs from how it opened (17 Nov 2026, audit L005): a low-stock draft
    // opens with its lines, which are the app's, not typing. OrderDraft.snapshot is the phone's own record of a draft.
    val opened = rememberSaveable(draft) { draft.snapshot() }
    val words = com.innovation313.roshankhata.words.LocalWords.current
    var problem by remember { mutableStateOf<String?>(null) }
    val close = { if (!draft.saving) onClose() }
    AppDialog(onCloseRequest = close, dirty = { !draft.saving && draft.snapshot() != opened }, title = title, state = rememberDialogState(width = fitW(720.dp), height = fitH(760.dp))) {
        DialogFrame(title, onClose = close, footerStart = { problem?.let { StatusText(it, bad = true) } }, footer = {
            CancelButton(close, kind = ButtonKind.STANDARD, enabled = !draft.saving)
            FluentButton(word(W.save), {
                if (draft.saving) return@FluentButton
                // A line that cannot be read, or has no name, was left out without a word (RK-209): it is named, and Save waits.
                draft.problem()?.let { problem = ReceiveMath.say(words, it); return@FluentButton }
                draft.saving = true
                problem = null
                scope.launch {
                    val order = PurchaseOrder(id = draft.existing?.order?.id ?: 0, partyId = draft.partyId!!, note = draft.note.trim().ifBlank { null }, createdBy = Access.userName)
                    val id = withContext(Dispatchers.IO) { runCatching { dao.saveOrderAudited(order, draft.toItems(), by) } }.getOrElse {
                        // Not written: the form stays with all that was typed (RK-085: it said nothing at all).
                        problem = if (it is com.innovation313.roshankhata.data.EditRefused) failText(words, it) else words.text(W.save_failed_not_saved)
                        return@launch
                    }
                    saved(withContext(Dispatchers.IO) { runCatching { dao.getOrder(id)?.orderNumber }.getOrNull() }.orEmpty())
                }.invokeOnCompletion { draft.saving = false }
            }, kind = ButtonKind.ACCENT, enabled = draft.valid && !draft.saving)
        }) {
            // One deleted or joined to another meanwhile is let go of, as the bill form does (R6b-18, BC-3429).
            LaunchedEffect(suppliers, draft.partyId) { if (draft.partyId != null && suppliers.isNotEmpty() && suppliers.none { it.id == draft.partyId }) draft.partyId = null }
            PartyPicker(suppliers, draft.partyId, onPick = { draft.partyId = it }, label = word(W.po_supplier), hint = word(W.search_parties))
            // Why Save waits (3 Nov 2026, the owner's photo of the phone's form): no supplier chosen, or none in the book.
            if (suppliers.isEmpty()) Text(word(W.po_no_suppliers), Modifier.padding(top = 6.dp), color = c.textMuted, fontSize = 13.sp)
            else if (draft.partyId == null && draft.lines.isNotEmpty()) Text(word(W.po_pick_supplier), Modifier.padding(top = 6.dp), color = c.textMuted, fontSize = 13.sp)
            FluentField(query, { query = it }, Modifier.fillMaxWidth().padding(top = 8.dp), placeholder = word(W.pos_search_hint), leadingIcon = "ic_search")
            if (query.isNotBlank()) Column(Modifier.fillMaxWidth().heightIn(max = 180.dp).card().verticalScroll(rememberScrollState())) {
                CounterDraft.search(draft.products, query, 8).forEach { p ->
                    Row(Modifier.fillMaxWidth().press { draft.add(p); query = "" }.padding(8.dp)) { Text(Format.name(p.name), color = c.ink, fontSize = 14.sp) }
                    Rule()
                }
            }
            if (draft.lines.isEmpty()) Text(word(W.po_lines_empty), Modifier.padding(12.dp), color = c.textMuted)
            draft.lines.forEach { l ->
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (l.productId == null) FluentField(l.name, { l.name = it }, Modifier.weight(3f), placeholder = LocalTrade.current.itemHint())
                    else Text(Format.name(l.name), Modifier.weight(3f), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    FluentField(l.qty, { l.qty = it }, Modifier.weight(1f), label = word(W.pos_col_qty) + (com.innovation313.roshankhata.data.UnitWords.label(l.unit).let { u -> if (u.isEmpty()) "" else " ($u)" }), calc = com.innovation313.roshankhata.screens.CalcKind.QUANTITY)
                    FluentField(l.rate, { l.rate = it }, Modifier.weight(1f), label = word(W.pos_col_rate), placeholder = "–", calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                    IconAction("ic_close", word(W.delete), { draft.lines.remove(l) })
                }
            }
            FluentButton(word(W.add_item), { draft.lines += OrderDraft.Line(null, "", "1", null, "") }, Modifier.padding(top = 6.dp), kind = ButtonKind.SUBTLE, icon = "ic_add_plain")
            FluentField(draft.note, { draft.note = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = word(W.note_optional))
        }
    }
}

/**
 * The goods arrived: each line as received (quantity, rate, batch, expiry), the bill's number and its own total. The
 * figures, what stops Save and what is asked first are the shared rule's ([ReceiveDraft], [ReceiveMath]; RK-209).
 */
@Composable
private fun ReceiveDialog(dao: KhataDao, o: PurchaseOrderWithLines, words: Words, by: String?, onClose: () -> Unit, done: (String) -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val draft = rememberSaveable(o) { ReceiveDraft(o) }
    val got = draft.got
    var pickingFor by remember { mutableStateOf<ReceiveDraft.Got?>(null) }
    // A quantity or rate typed below nought stops Save with its reason (BC-1443): never a line dropped or saved with no rate.
    var problem by remember { mutableStateOf<String?>(null) }
    // The items with no rate, asked about before the bill is written short of them.
    var asking by remember { mutableStateOf<List<String>?>(null) }
    val noMinus = word(W.amount_no_minus)
    val title = word(W.po_receive)
    // What arrived is typed here: Esc and the ✕ ask first once any of it differs from how the form opened (L005).
    val opened = rememberSaveable(draft) { draft.snapshot() }
    val close = { if (!draft.saving) onClose() }
    fun write() {
        if (draft.saving) return
        draft.saving = true
        problem = null
        val total = draft.total
        val bill = SupplierBill(partyId = o.order.partyId, billNumber = draft.billNumber.trim().ifBlank { null }, totalAmount = total, note = o.order.orderNumber)
        val entry = if (total > 0.0) com.innovation313.roshankhata.data.LedgerEntry(partyId = o.order.partyId, amount = total, isGiven = false, note = o.order.orderNumber, entryNumber = "") else null
        val items = draft.toItems()
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { dao.receiveOrder(o.order.id, bill, items, entry, by) } }
                .onSuccess { done(words.text(W.po_status_received) + " " + o.order.orderNumber) }
                // The form stays with every batch and expiry typed (RK-085: it closed on a failure).
                .onFailure { problem = if (it is com.innovation313.roshankhata.data.EditRefused) failText(words, it) else words.text(W.save_failed_not_saved) }
        }.invokeOnCompletion { draft.saving = false }
    }
    asking?.let { names ->
        AskDialog(title = title, text = word(W.rate_missing_ask, names.joinToString(", ")), confirm = word(W.proceed_anyway),
            onConfirm = { asking = null; write() }, onDismiss = { asking = null })
    }
    AppDialog(onCloseRequest = close, dirty = { !draft.saving && draft.snapshot() != opened }, title = title, state = rememberDialogState(width = fitW(760.dp), height = fitH(680.dp))) {
        DialogFrame(title, subtitle = o.order.orderNumber, onClose = close,
            footerStart = { problem?.let { StatusText(it, bad = true) } }, footer = {
            CancelButton(close, kind = ButtonKind.STANDARD, enabled = !draft.saving)
            FluentButton(word(W.save), {
                if (Calc.anyBelowZero(got.flatMap { listOf(it.qty, it.rate) })) { problem = noMinus; return@FluentButton }
                draft.problem()?.let { problem = ReceiveMath.say(words, it); return@FluentButton }
                val unpriced = draft.noRate()
                if (unpriced.isNotEmpty()) asking = unpriced else write()
            }, kind = ButtonKind.ACCENT, enabled = draft.arrived && !draft.totalUnreadable && !draft.saving)
        }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FluentField(draft.billNumber, { draft.billNumber = it }, Modifier.weight(1f), label = word(W.bill_number_hint))
                // The paper bill's own total: it follows the lines until it is typed.
                FluentField(draft.billTotal, { draft.billTotal = it }, Modifier.weight(1f), label = word(W.bill_total_box), placeholder = Format.money(draft.linesTotal),
                    error = if (draft.totalUnreadable) word(W.enter_valid_amount) else null, calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
            }
            // The name on its own line, the boxes under it: beside it the expiry's year was cut (RK-258).
            got.forEach { g ->
                Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(g.item.itemName, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FluentField(g.qty, { g.qty = it; problem = null }, Modifier.weight(1f), label = word(W.pos_col_qty) + (com.innovation313.roshankhata.data.UnitWords.label(g.item.unit).let { u -> if (u.isEmpty()) "" else " ($u)" }), calc = com.innovation313.roshankhata.screens.CalcKind.QUANTITY)
                        FluentField(g.rate, { g.rate = it; problem = null }, Modifier.weight(1f), label = word(W.pos_col_rate), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                        FluentField(g.batch, { g.batch = it }, Modifier.weight(1f), label = word(W.pdf_reg_batch, ""))
                        DateBox(word(W.expiry_date), g.expiry?.let { Format.dateOnly(it) }, word(W.pick_date), { pickingFor = g }, Modifier.weight(1.3f))
                        if (g.expiry != null) IconAction("ic_close", word(W.filter_clear), { g.expiry = null })
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text(word(W.pos_grand_total), Modifier.weight(1f), color = c.inkSoft)
                Text(Format.money(draft.total), color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    pickingFor?.let { g -> DayPicker(g.expiry, onPick = { g.expiry = it; pickingFor = null }, onDismiss = { pickingFor = null }, title = g.item.itemName) }
}
