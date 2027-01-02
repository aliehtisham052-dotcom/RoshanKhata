package com.innovation313.roshankhata.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.AppFailures
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.Automations
import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.OrderDraft
import com.innovation313.roshankhata.data.OrderStatus
import com.innovation313.roshankhata.data.OrderSummary
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.PurchaseOrder
import com.innovation313.roshankhata.data.ReceiveDraft
import com.innovation313.roshankhata.data.ReceiveMath
import com.innovation313.roshankhata.data.SupplierBill
import com.innovation313.roshankhata.data.orderText
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Purchase orders on the phone (POS Phase 6, the phone's half): the list,
 * a new order (from the low stock or empty), the order sent as a message
 * ([onSend] — the phone opens WhatsApp or the share sheet), and the goods
 * received as a supplier bill (receiveOrder). The same OrderDraft and
 * orderText as the computer. [onNeed] asks for the PIN of someone who may
 * (the phone's AccessUi.allowed) and runs the action after; without it a
 * cashier is told no, as before (23 Oct 2026, the review).
 */
@Composable
fun OrdersScreen(
    dao: KhataDao, shopName: String?, onSend: (phone: String?, text: String) -> Unit, modifier: Modifier = Modifier,
    onNeed: ((Access.Permission, () -> Unit) -> Unit)? = null,
    /**
     * The platform's day picker, for a received batch's expiry (Marhala 4: the phone's receive form had none, so a
     * lot that came in through an order never reached Expiry). Null hides the box.
     */
    pickDay: ((startAt: Long, onPicked: (Long) -> Unit) -> Unit)? = null,
    /** The shop trade's own example items for a typed line; null: a plain "Item name" (31 Oct 2026: it said Urea to every shop). */
    itemHint: String? = null,
    /** Opened from the low-stock automation's notification: start the low-stock draft at once (31 Oct 2026). */
    startLow: Boolean = false,
    /** Keeps a new order's typed lines through a rebuilt screen (8 Nov 2026 review, M88); null: not kept. */
    keep: DraftKeep? = null
) {
    val c = LocalRoshanColors.current
    val scope = rememberCoroutineScope()
    val words = LocalWords.current
    // Loading and "could not be read" are their own states (RK-128): the page said "No orders yet" before it had looked.
    var again by remember { mutableStateOf(0) }
    val read by remember(again) { dao.observeOrders().asRead() }.collectAsState(Read.Loading)
    val orders = (read as? Read.Ready)?.value.orEmpty()
    var suppliers by remember { mutableStateOf<List<PartyWithBalance>>(emptyList()) }
    var editing by remember { mutableStateOf<OrderDraft?>(null) }
    var receiving by remember { mutableStateOf<ReceiveDraft?>(null) }
    var told by remember { mutableStateOf<String?>(null) }
    // Why the open form is still open: its save failed (RK-085). Said in red above Save, the typing untouched.
    var failed by remember { mutableStateOf<String?>(null) }
    var closing by remember { mutableStateOf<OrderSummary?>(null) }
    // The order handed to WhatsApp or the share sheet: whether it went is the owner's to say (RK-216).
    var handedOver by rememberSaveable { mutableStateOf<Long?>(null) }
    val here = remember { booleanArrayOf(true) }
    DisposableEffect(Unit) { onDispose { here[0] = false } }
    // A new order, or goods being received, that a rotation, dark mode or a killed process interrupted comes back as it was
    // typed (M88; the batches and expiries of received goods since RK-126).
    val kept = remember { keep?.read() }
    var restoring by remember { mutableStateOf(kept != null) }
    LaunchedEffect(Unit) {
        kept?.let { k ->
            val receivedOf = ReceiveDraft.orderIdOf(k)
            if (receivedOf != null) {
                val o = withContext(Dispatchers.IO) { runCatching { dao.orderWithLines(receivedOf) }.getOrNull() }
                val waiting = o != null && (o.order.status == OrderStatus.DRAFT || o.order.status == OrderStatus.SENT)
                if (o != null && waiting && editing == null && receiving == null) ReceiveDraft(o).let { d -> if (d.restore(k)) receiving = d }
            } else {
                val d = OrderDraft(null, withContext(Dispatchers.IO) { runCatching { dao.productsOnce() }.getOrDefault(emptyList()) })
                if (editing == null && receiving == null && d.restore(k)) editing = d
            }
        }
        restoring = false
    }
    LaunchedEffect(editing, receiving, restoring) {
        if (keep == null || restoring) return@LaunchedEffect
        val order = editing
        val goods = receiving
        when {
            // Nothing is kept while it is being written: a screen rebuilt in that moment would offer the same order again.
            goods != null -> snapshotFlow { if (goods.saving) null else goods.snapshot() }.collect { keep.write(it) }
            order != null && order.existing == null -> snapshotFlow { if (order.saving) null else order.snapshot() }.collect { keep.write(it) }
            else -> keep.write(null)
        }
    }
    LaunchedEffect(orders) {
        withContext(Dispatchers.IO) { runCatching { dao.partiesWithBalanceOnce().filter { !it.isCustomer } } }.onSuccess { suppliers = it }
    }
    val may = Access.can(Access.Permission.STOCK_ADJUST)
    // The actions show when the user may, or when a manager's PIN can be asked for.
    val offered = may || onNeed != null
    fun gated(then: () -> Unit) {
        val ask = onNeed
        when {
            Access.can(Access.Permission.STOCK_ADJUST) -> then()
            ask != null -> ask(Access.Permission.STOCK_ADJUST, then)
            else -> told = words.text(W.access_denied)
        }
    }

    // A read that fails is said in the page's own line (23 Dec 2026, BC-3150): uncaught, it closed the app.
    suspend fun <T> readOrSay(block: suspend () -> T): T? = when (val r = readOf(block)) {
        is Read.Ready -> { if (told == words.text(W.read_failed)) told = null; r.value }
        else -> { told = words.text(W.read_failed); null }
    }

    fun newOrder(lowOnly: Boolean) = gated {
        scope.launch {
            val products = readOrSay { dao.productsOnce() } ?: return@launch
            val draft = OrderDraft(null, products)
            if (lowOnly) {
                // The automation's rule (31 Oct 2026): 30 days' sales or twice the low level, whichever is more, less the
                // shelf; nothing already on an open order; one supplier at a time, the one these came from last.
                // Not worked out is not "nothing is low" (R2b-25): no empty order is opened.
                val lines = readOrSay { Automations.reorder(dao, System.currentTimeMillis()) } ?: return@launch
                val (supplier, picked) = Automations.firstOrder(lines)
                picked.forEach { r -> products.firstOrNull { it.id == r.productId }?.let { p -> draft.add(p, r.qty) } }
                val known = readOrSay { dao.partiesWithBalanceOnce().filter { !it.isCustomer }.map { it.id }.toSet() } ?: return@launch
                if (supplier != null && supplier in known) draft.partyId = supplier
            }
            failed = null
            editing = draft
        }
    }

    /**
     * One write of a form: Save waits from the tap (RK-004, RK-213), the write is not the screen's to cancel, and the form
     * closes only once it is written (RK-085). A failure on a screen that is gone is told by the app itself.
     */
    fun write(setSaving: (Boolean) -> Unit, block: suspend () -> String?) {
        setSaving(true)
        failed = null
        keep?.write(null)
        AppScope.launch {
            val r = runCatching { block() }
            withContext(Dispatchers.Main) {
                setSaving(false)
                r.onSuccess { told = it; editing = null; receiving = null }
                    .onFailure { e -> if (here[0]) failed = words.text(W.save_failed_not_saved) else AppFailures.report(e) }
            }
        }
    }

    // The notification's tap: the draft at once, once (the phone passes it only on a fresh screen).
    var startedLow by remember { mutableStateOf(false) }
    LaunchedEffect(startLow) { if (startLow && !startedLow) { startedLow = true; newOrder(true) } }

    editing?.let { draft ->
        OrderEditor(draft, suppliers, itemHint, failed, onCancel = { editing = null; failed = null }) {
            val supplier = draft.partyId
            if (supplier != null && !draft.saving && draft.problem() == null) {
                val order = PurchaseOrder(id = draft.existing?.order?.id ?: 0, partyId = supplier, note = draft.note.trim().ifBlank { null }, createdBy = Access.userName)
                val items = draft.toItems()
                write({ draft.saving = it }) {
                    val id = dao.saveOrderAudited(order, items)
                    // Written: a number that cannot be read back is no failure, or the same order would be saved twice.
                    runCatching { dao.getOrder(id)?.orderNumber }.getOrNull()?.let { words.text(W.po_saved, it) }
                }
            }
        }
        return
    }
    receiving?.let { goods ->
        ReceiveEditor(goods, pickDay, failed, onCancel = { receiving = null; failed = null }) {
            if (!goods.saving && goods.problem() == null && !goods.totalUnreadable) {
                val o = goods.order.order
                val total = goods.total
                val items = goods.toItems()
                val bill = SupplierBill(partyId = o.partyId, billNumber = goods.billNumber.trim().ifBlank { null }, totalAmount = total, note = o.orderNumber)
                val entry = if (total > 0.0) LedgerEntry(partyId = o.partyId, amount = total, isGiven = false, note = o.orderNumber, entryNumber = "") else null
                write({ goods.saving = it }) {
                    dao.receiveOrder(o.id, bill, items, entry)
                    words.text(W.po_status_received) + " " + o.orderNumber
                }
            }
        }
        return
    }
    closing?.let { o ->
        // Closing an order cannot be taken back (RK-216): it asks, naming the order and its supplier.
        AlertDialog(
            onDismissRequest = { closing = null },
            text = { Text(word(W.order_close_ask, o.orderNumber dot Format.isolate(o.partyName))) },
            confirmButton = {
                TextButton(onClick = {
                    closing = null
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { runCatching { dao.setOrderStatusAudited(o.id, OrderStatus.CLOSED) } }.isSuccess
                        told = if (ok) null else words.text(W.save_failed_not_saved)
                    }
                }) { Text(word(W.po_close), color = c.owedToMe, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { closing = null }) { Text(word(W.cancel), color = c.ink) } }
        )
    }

    Column(modifier.fillMaxSize().background(c.pageBg)) {
        Row(Modifier.fillMaxWidth().padding(12.dp).evenLine(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Half the row each, two lines allowed (30 Oct 2026, the phone audit: in Indonesian, or English at 130%,
            // the two free-sized buttons ran past a 360 dp screen).
            Button(onClick = { newOrder(false) }, modifier = Modifier.weight(1f).evenButton(), colors = actionColors(), border = actionEdge()) { Text(word(W.po_new), color = c.onAction, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center) }
            OutlinedButton(onClick = { newOrder(true) }, modifier = Modifier.weight(1f).evenButton()) { Text(word(W.po_from_low), color = c.ink, maxLines = 2, textAlign = TextAlign.Center) }
        }
        told?.let { Text(it, Modifier.padding(horizontal = 16.dp), color = c.inkSoft, fontSize = 13.sp) }
        ReadBox(read, onRetry = { again++ }) { list ->
            if (list.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(word(W.po_none), color = c.textMuted) }
            else LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.id }) { o ->
                    Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(o.orderNumber dot Format.name(o.partyName), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(Format.dateTime(o.timestamp) dot plural(WP.items_count, o.itemCount, o.itemCount), color = c.textMuted, fontSize = 12.sp)
                            }
                            Text(orderStatusWord(o.status), color = if (o.status == OrderStatus.RECEIVED) c.brandGreenText else c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        // Two rows: Send and Goods arrived share the first, Edit and Close the second (30 Oct 2026, the phone
                        // audit: four text buttons in one row needed ~434 dp of ~312 and "Close order" had no room). Two lines
                        // of words each (RK-218: one line was cut from about 130% text).
                        if (o.status == OrderStatus.DRAFT || o.status == OrderStatus.SENT) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(modifier = Modifier.weight(1f), onClick = {
                                scope.launch {
                                    val full = readOrSay { dao.orderWithLines(o.id) } ?: return@launch
                                    onSend(suppliers.firstOrNull { it.id == o.partyId }?.phone, orderText(words, shopName, full, o.partyName))
                                    handedOver = o.id
                                }
                            }) { Text(word(W.po_send), color = c.brandGreenText, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
                            if (offered) TextButton(modifier = Modifier.weight(1f), onClick = { gated { scope.launch {
                                val full = readOrSay { dao.orderWithLines(o.id) } ?: return@launch
                                failed = null
                                receiving = ReceiveDraft(full)
                            } } }) { Text(word(W.po_receive), color = c.brandGreenText, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
                        }
                        // "Sent" was written the moment WhatsApp opened, even when the owner came back without sending (RK-216).
                        if (o.status == OrderStatus.DRAFT && handedOver == o.id) OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) { runCatching { dao.setOrderStatusAudited(o.id, OrderStatus.SENT) } }.isSuccess
                                if (ok) handedOver = null
                                told = if (ok) null else words.text(W.save_failed_not_saved)
                            }
                        }) { Text(word(W.order_mark_sent), color = c.brandGreenText) }
                        if ((o.status == OrderStatus.DRAFT || o.status == OrderStatus.SENT) && offered) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (o.status == OrderStatus.DRAFT) TextButton(onClick = { gated {
                                scope.launch {
                                    val full = readOrSay { dao.orderWithLines(o.id) } ?: return@launch
                                    val products = readOrSay { dao.productsOnce() } ?: return@launch
                                    failed = null
                                    editing = OrderDraft(full, products)
                                }
                            } }) { Text(word(W.edit), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { gated { closing = o } }) { Text(word(W.po_close), color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun orderStatusWord(s: String): String = word(
    when (s) {
        OrderStatus.SENT -> W.po_status_sent
        OrderStatus.RECEIVED -> W.po_status_received
        OrderStatus.CLOSED -> W.po_status_closed
        else -> W.po_status_draft
    }
)

@Composable
private fun OrderEditor(draft: OrderDraft, suppliers: List<PartyWithBalance>, itemHint: String?, failed: String?, onCancel: () -> Unit, onSave: () -> Unit) {
    val c = LocalRoshanColors.current
    var query by remember { mutableStateOf("") }
    var partyQuery by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(c.pageBg).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(draft.existing?.let { word(W.edit) dot it.order.orderNumber } ?: word(W.po_new), color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        val chosen = suppliers.firstOrNull { it.id == draft.partyId }
        if (chosen != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(word(W.po_supplier) + ": " + Format.name(chosen.name), Modifier.weight(1f), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { draft.partyId = null }) { Text(word(W.season_change), color = c.brandGreenText) }
        } else {
            OutlinedTextField(partyQuery, { partyQuery = it }, Modifier.fillMaxWidth(), label = { Text(word(W.po_supplier)) }, singleLine = true)
            // The book's suppliers to tap, under their own heading (3 Nov 2026, the owner's photo: a bare card with one
            // name read as text, not as a list to choose from); none at all says where one is made.
            if (suppliers.isEmpty()) Text(word(W.po_no_suppliers), color = c.textMuted, fontSize = 14.sp)
            else Text(word(W.filter_type_suppliers), color = c.textMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (suppliers.isNotEmpty()) Column(Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()).background(c.surface, RoundedCornerShape(12.dp))) {
                val found = remember(suppliers, partyQuery) { suppliers.filter { NameSearch.matches(it.name, it.phone, partyQuery.trim().lowercase()) }.take(20) }
                if (found.isEmpty()) Text(word(W.no_matching_parties), Modifier.padding(12.dp), color = c.textMuted, fontSize = 14.sp)
                found.forEach { p ->
                    Text(Format.name(p.name), Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { draft.partyId = p.id }.padding(12.dp), color = c.ink, textAlign = TextAlign.Start, fontSize = 15.sp)
                    HorizontalDivider(color = c.line)
                }
            }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(word(W.pos_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true)
        if (query.isNotBlank()) Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp))) {
            val found = remember(draft, query) { CounterDraft.search(draft.products, query, 8) }
            if (found.isEmpty()) Text(word(W.products_no_match), Modifier.padding(12.dp), color = c.textMuted, fontSize = 14.sp)
            found.forEach { p ->
                Text(Format.name(p.name), Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { draft.add(p); query = "" }.padding(12.dp), color = c.ink, fontSize = 15.sp)
                HorizontalDivider(color = c.line)
            }
        }
        if (draft.lines.isEmpty()) Text(word(W.po_lines_empty), color = c.textMuted)
        draft.lines.forEach { l ->
            Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (l.productId == null) OutlinedTextField(l.name, { l.name = it }, Modifier.weight(1f), label = { Text(itemHint ?: word(W.item_name_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true)
                    else Text(Format.name(l.name), Modifier.weight(1f), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    RemoveButton(l.name.ifBlank { word(W.item_name_hint) }) { draft.lines.remove(l) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalcField(l.qty, { l.qty = it }, Modifier.weight(1f), kind = CalcKind.QUANTITY, label = word(W.pos_col_qty) + (com.innovation313.roshankhata.data.UnitWords.label(l.unit).let { u -> if (u.isEmpty()) "" else " ($u)" }))
                    CalcField(l.rate, { l.rate = it }, Modifier.weight(1f), label = word(W.pos_col_rate))
                }
            }
        }
        OutlinedButton(onClick = { draft.lines += OrderDraft.Line(null, "", "1", null, "") }) { Text(word(W.add_item), color = c.ink) }
        OutlinedTextField(draft.note, { draft.note = it }, Modifier.fillMaxWidth(), label = { Text(word(W.note_optional)) }, singleLine = true)
        // Why Save waits: a greyed button with no word (the owner's photo). Lines missing are said above already.
        if (draft.partyId == null && draft.lines.isNotEmpty() && suppliers.isNotEmpty())
            Text(word(W.po_pick_supplier), color = c.textMuted, fontSize = 13.sp)
        // A line that cannot be read stops the Save and is named (RK-209): it was dropped from the order unseen.
        val problem = draft.problem()
        problem?.let { Text(ReceiveMath.say(LocalWords.current, it), color = c.owedToMe, fontSize = 13.sp) }
        failed?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = c.owedToMe, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCancel) { Text(word(W.cancel), color = c.ink) }
            Spacer(Modifier.weight(1f))
            Button(onClick = onSave, enabled = draft.valid && problem == null && !draft.saving, colors = actionColors(), border = actionEdge(draft.valid && problem == null && !draft.saving)) { Text(word(W.save), fontWeight = FontWeight.Bold) }
        }
    }
}

/** The ✕ that takes one line away, with a spoken name ("Remove Urea"): a screen reader read the sign, or nothing (RK-137). */
@Composable
internal fun RemoveButton(what: String, onClick: () -> Unit) {
    val spoken = word(W.cd_remove_item, what)
    TextButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = spoken }) { Text("✕", color = LocalRoshanColors.current.textMuted) }
}

@Composable
private fun ReceiveEditor(
    draft: ReceiveDraft, pickDay: ((Long, (Long) -> Unit) -> Unit)?, failed: String?, onCancel: () -> Unit, onSave: () -> Unit
) {
    val c = LocalRoshanColors.current
    // The items with no rate, once Save is pressed: asked, not left out of the debt unseen (RK-209).
    var asking by remember { mutableStateOf<List<String>>(emptyList()) }
    Column(Modifier.fillMaxSize().background(c.pageBg).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(word(W.po_receive) dot draft.order.order.orderNumber, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(draft.billNumber, { draft.billNumber = it }, Modifier.fillMaxWidth(), label = { Text(word(W.bill_number_hint)) }, singleLine = true)
        draft.got.forEach { g ->
            Column(Modifier.fillMaxWidth().background(c.surface, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(g.item.itemName, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalcField(g.qty, { g.qty = it }, Modifier.weight(1f), kind = CalcKind.QUANTITY, label = word(W.pos_col_qty))
                    CalcField(g.rate, { g.rate = it }, Modifier.weight(1f), label = word(W.pos_col_rate))
                }
                // The batch on its own line (30 Oct 2026, the phone audit: third in the row it kept ~64 dp).
                OutlinedTextField(g.batch, { g.batch = it }, Modifier.fillMaxWidth(), label = { Text(word(W.pdf_reg_batch, ""), maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true)
                if (pickDay != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // The expiry opens on today (the phone's bill line rule: the urgent lot is the one two months out,
                    // not a year away); a chosen day can be taken back.
                    OutlinedButton(onClick = { pickDay(g.expiry ?: System.currentTimeMillis()) { g.expiry = it } }, modifier = Modifier.weight(1f)) {
                        Text(g.expiry?.let { word(W.bill_scan_expiry, Format.dateOnly(it)) } ?: word(W.expiry_date), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (g.expiry != null) TextButton(onClick = { g.expiry = null }) { Text(word(W.filter_clear), color = c.inkSoft) }
                }
            }
        }
        // The paper bill's own total; blank, it follows the lines, whose sum is its hint (RK-209).
        CalcField(
            draft.billTotal, { draft.billTotal = it }, Modifier.fillMaxWidth(), label = word(W.bill_total_box), placeholder = Format.money(draft.linesTotal),
            error = if (draft.totalUnreadable) word(W.enter_valid_amount) else null
        )
        Row(Modifier.fillMaxWidth()) {
            Text(word(W.pos_grand_total), Modifier.weight(1f), color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            FitFigure(Format.money(draft.total), c.ink, listOf(18, 16, 14, 12))
        }
        val problem = draft.problem()
        problem?.let { Text(ReceiveMath.say(LocalWords.current, it), color = c.owedToMe, fontSize = 13.sp) }
        failed?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = c.owedToMe, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCancel) { Text(word(W.cancel), color = c.ink) }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { val missing = draft.noRate(); if (missing.isEmpty()) onSave() else asking = missing },
                enabled = draft.arrived && problem == null && !draft.totalUnreadable && !draft.saving,
                colors = actionColors(), border = actionEdge(draft.arrived && problem == null && !draft.totalUnreadable && !draft.saving)
            ) { Text(word(W.save), fontWeight = FontWeight.Bold) }
        }
    }
    if (asking.isNotEmpty()) AlertDialog(
        onDismissRequest = { asking = emptyList() },
        text = { Text(word(W.rate_missing_ask, asking.joinToString(", "))) },
        confirmButton = { TextButton(onClick = { asking = emptyList(); onSave() }) { Text(word(W.save), color = c.brandGreenText, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { asking = emptyList() }) { Text(word(W.cancel), color = c.ink) } }
    )
}
