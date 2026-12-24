package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.lastDigit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.AdjustReason
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.StockAdjust
import com.innovation313.roshankhata.data.Valuation
import com.innovation313.roshankhata.screens.CountDraft
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.screens.StockCountForm
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Stock on hand (POS Phase 6): every product with what the shelf holds and
 * what it is worth (Valuation — cost price, else the last purchase rate;
 * nothing guessed), the low ones first; Count stock (the shared form, only
 * the differences written) and Adjust stock (one correction with its
 * reason); the corrections under it. The batch-level register for
 * inspectors stays on its own page.
 */
@Composable
fun InventoryPane(
    dao: KhataDao, words: Words, reload: Int,
    /** The owner's other shops (21 Oct 2026): stock can be sent to one of them. */
    businesses: Businesses? = null, activeBusiness: Long = 1L,
    onChanged: () -> Unit
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    var sending by rememberSaveable { mutableStateOf(false) }
    var state by remember { mutableStateOf<LoadState<Valuation>>(LoadState.Reading) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(reload, tick) {
        val read = loadOrFail("Stock value") { withContext(Dispatchers.IO) { Valuation.compute(dao) } }
        if (read is LoadState.Ready || state !is LoadState.Ready) state = read
    }
    val valuation = (state as? LoadState.Ready)?.value
    // What the stock cost and is worth: the owner's and a manager's to see, as Purchase rates are (RK-033).
    val seesCost = Access.can(Access.Permission.REPORTS)
    // One more than is shown is read, so a list cut short knows it (W2-39: 50 of them read as all of them).
    var most by remember { mutableStateOf(CORRECTION_ROWS) }
    val correctionRows by remember(tick, most) { dao.observeAdjustments(most + 1) }.collectAsState(emptyList())
    val corrections = correctionRows.take(most)
    val moreCorrections = correctionRows.size > most
    var counting by rememberSaveable { mutableStateOf<CountDraft?>(null) }
    var adjusting by rememberSaveable { mutableStateOf(false) }
    var told by remember { mutableStateOf<String?>(null) }
    var toldBad by remember { mutableStateOf(false) }
    fun say(what: String, bad: Boolean = false) { told = what; toldBad = bad }
    var lowOnly by remember { mutableStateOf(false) }
    // The corrections are a view of their own, not a card under the table (25 Oct 2026, the audit: on a laptop it
    // pressed the stock table down to one row).
    var showCorrections by remember { mutableStateOf(false) }
    // A cashier's count, correction or transfer waits for a manager's PIN, as the rest of the counter does
    // (23 Oct 2026, the review: they were refused flatly); who gave it goes to the DAO as allowedBy.
    var stockBy by rememberSaveable { mutableStateOf<String?>(null) }

    counting?.let { draft ->
        // Closed only once the count is in the book (RK-085: a locked file closed it with "0 saved", and 180 shelves were
        // counted for nothing); Esc asks first, and nothing closes it while it writes.
        var problem by remember(draft) { mutableStateOf<String?>(null) }
        val opened = rememberSaveable(draft) { draft.snapshot() }
        val close = { if (!draft.saving) counting = null }
        // What the till sells while the shelves are counted (BC-3422).
        LaunchedEffect(draft) { draft.follow(dao) }
        AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), dirty = { !draft.saving && draft.snapshot() != opened },
            title = word(W.stock_count_title), state = rememberDialogState(width = fitW(640.dp), height = fitH(760.dp))) {
            DialogFrame(word(W.stock_count_title), onClose = close, scroll = false, footerStart = { problem?.let { StatusText(it, bad = true) } }, footer = {}) {
                StockCountForm(draft, onCancel = guardedClose(close), onSave = {
                    if (!draft.saving) {
                        draft.saving = true
                        problem = null
                        scope.launch {
                            withContext(Dispatchers.IO) { runCatching { dao.recordCount(draft.counts(), draft.note.trim().ifBlank { null }, allowedBy = stockBy, movedThen = draft.movedThen()) } }
                                .onSuccess { n ->
                                    say(words.plural(com.innovation313.roshankhata.words.WP.stock_count_saved, n, n))
                                    counting = null; tick++; onChanged()
                                }
                                .onFailure { problem = words.text(W.save_failed_not_saved) }
                        }.invokeOnCompletion { draft.saving = false }
                    }
                }, modifier = Modifier.fillMaxSize())
            }
        }
    }
    if (adjusting) AdjustDialog(dao, words, stockBy, onClose = { adjusting = false }) { say(it); tick++; onChanged() }
    if (sending && businesses != null) TransferDialog(dao, words, businesses, activeBusiness, stockBy, onClose = { sending = false }) { say(it); tick++; onChanged() }

    FluentPage(word(W.inventory_title), word(W.inventory_subtitle), scroll = false, actions = {
        FluentButton(word(W.stock_count_title), {
            Gates.needBy(Access.Permission.STOCK_ADJUST) { by ->
                stockBy = by
                scope.launch {
                    val read = loadOrFail("Stock count") { withContext(Dispatchers.IO) { CountDraft.open(dao) } }
                    if (read is LoadState.Ready) counting = read.value else say(words.text(W.read_failed), bad = true)
                }
            }
        }, kind = ButtonKind.ACCENT, icon = "ic_check_plain")
        FluentButton(word(W.stock_adjust), { Gates.needBy(Access.Permission.STOCK_ADJUST) { by -> stockBy = by; adjusting = true } }, kind = ButtonKind.STANDARD, icon = "ic_edit")
        if (businesses != null) FluentButton(word(W.transfer_title), {
            if (businesses.list().none { it.id != activeBusiness }) say(words.text(W.transfer_none), bad = true)
            else Gates.needBy(Access.Permission.STOCK_ADJUST) { by -> stockBy = by; sending = true }
        }, kind = ButtonKind.STANDARD)
    }) {
        val v = valuation
        SaidLine(told, toldBad) { told = null }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FigureCard(word(W.stock_valuation), if (!seesCost) word(W.cost_owner_only) else v?.let { Format.money(it.total) } ?: "…", c.ink, Modifier.weight(1f),
                under = v?.takeIf { seesCost }?.let { words.text(W.stock_valuation_known, it.known.toString(), it.rows.size.toString()) })
            FigureCard(word(W.stock_low_title), v?.low?.size?.toString() ?: "…", if ((v?.low?.size ?: 0) > 0) c.owedToMe else c.ink, Modifier.weight(1f))
            FigureCard(word(W.tile_products), v?.rows?.size?.toString() ?: "…", c.inkSoft, Modifier.weight(1f))
        }
        WrapRow {
            FluentPill(word(W.filter_type_all), !lowOnly && !showCorrections) { lowOnly = false; showCorrections = false }
            FluentPill(word(W.stock_low_title), lowOnly && !showCorrections) { lowOnly = true; showCorrections = false }
            if (corrections.isNotEmpty()) FluentPill(word(W.stock_adjustments) + " (" + corrections.size + (if (moreCorrections) "+" else "") + ")", showCorrections) { showCorrections = true }
        }
        if (showCorrections) ListCard(Modifier.weight(1f)) {
            // A product deleted since has its name still in its row (23 Dec 2026, R6b-08: "57" stood for it).
            val live = (v?.rows ?: emptyList()).associate { it.productId to it.name }
            val unnamed = if (v == null) emptyList() else corrections.map { it.productId }.distinct().filter { it !in live }
            val gone by androidx.compose.runtime.produceState(emptyMap<Long, String>(), unnamed) {
                value = withContext(Dispatchers.IO) { runCatching { unnamed.mapNotNull { id -> dao.productById(id)?.let { id to it.name } }.toMap() }.getOrDefault(emptyMap()) }
            }
            val names = live + gone
            ListBox(modifier = Modifier.fillMaxWidth().weight(1f)) {
                items(corrections, key = { it.id }) { a ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(Format.dateTime(a.timestamp), Modifier.width(textWide(130, 2f).dp), color = c.textMuted, fontSize = 12.sp, maxLines = 1, softWrap = false)
                        Text(names[a.productId] ?: "–", Modifier.weight(1f), color = c.ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(reasonWord(a.reason) dot a.note, Modifier.weight(1f), color = c.inkSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text((if (a.quantity > 0) "+" else "") + Calc.trim(a.quantity) + (com.innovation313.roshankhata.data.UnitWords.label(a.unit).let { u -> if (u.isEmpty()) "" else " $u" }), color = if (a.quantity < 0) c.owedToMe else c.iOwe, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                    Rule()
                }
                if (moreCorrections) item(key = "more") { FluentButton(word(W.show_more), { most += CORRECTION_ROWS }, Modifier.padding(8.dp), kind = ButtonKind.SUBTLE) }
            }
        }
        // Being read, or not readable: never "no products" (RK-259).
        else if (state !is LoadState.Ready) LoadBox(state, onRetry = { state = LoadState.Reading; tick++ }) { }
        else ListCard(Modifier.weight(1f)) {
            WeightedHead(
                listOf(word(W.pos_col_item) to 5f, word(W.inspector_col_left) to 2f) +
                    (if (seesCost) listOf(word(W.csv_col_cost) to 2f, word(W.stock_valuation) to 2f) else emptyList()),
                endAligned = setOf(1, 2, 3)
            )
            val rows = (v?.rows ?: emptyList()).let { r -> if (lowOnly) r.filter { it.isLow } else r }.sortedWith(compareBy<Valuation.Row> { !it.isLow }.thenBy(com.innovation313.roshankhata.data.NameOrder.byName) { it.name })
            if (rows.isEmpty()) Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text(word(if (lowOnly && !v?.rows.isNullOrEmpty()) W.stock_nothing_low else W.no_products_pc), color = c.textMuted) }
            else ListBox(modifier = Modifier.fillMaxWidth().weight(1f)) {
                items(rows, key = { it.productId }) { r ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.weight(5f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(Format.name(r.name), Modifier.weight(1f, fill = false), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (r.isLow) Tag(word(W.stock_low_title), c.owedToMe, Look.getTint)
                        }
                        Text(r.onHand?.let { Calc.trim(it) + (com.innovation313.roshankhata.data.UnitWords.label(r.unit).let { u -> if (u.isEmpty()) "" else " $u" }) } ?: "?", Modifier.weight(2f).lastDigit(0), color = if (r.isLow) c.owedToMe else c.ink, fontSize = 14.sp, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        // A cost or a value never cut at its end: that reads as a smaller one (RK-226, BC-2583).
                        if (seesCost) MoneyText(r.cost?.let { Format.money(it) } ?: "–", c.inkSoft, Modifier.weight(2f).lastDigit(1), sizes = COST_SIZES, weight = FontWeight.Normal, align = TextAlign.End)
                        if (seesCost) MoneyText(r.value?.let { Format.money(it) } ?: "–", c.ink, Modifier.weight(2f).lastDigit(2), sizes = VALUE_SIZES, align = TextAlign.End)
                    }
                    Rule()
                }
            }
        }
    }
}

/** Whether [asked] is more than the shelf's [there]; a shelf not known says nothing. */
internal fun overShelf(asked: Double?, there: Double?): Boolean = asked != null && there != null && asked - there > 1e-6

/** How many corrections are drawn at once. */
private const val CORRECTION_ROWS = 50

@Composable
fun reasonWord(r: String): String = word(
    when (r) {
        AdjustReason.COUNT -> W.adjust_reason_count
        AdjustReason.DAMAGE -> W.adjust_reason_damage
        AdjustReason.EXPIRED -> W.adjust_reason_expired
        AdjustReason.THEFT -> W.adjust_reason_theft
        AdjustReason.TRANSFER -> W.adjust_reason_transfer
        else -> W.adjust_reason_other
    }
)

/**
 * One correction: the product, how many, the reason, a note. Damaged, expired and stolen goods leave the shelf however the
 * figure is typed (StockAdjust, RK-144: "5, Damaged" put five on it); only Other keeps the sign. What the shelf will then
 * hold is said before Save.
 */
@Composable
private fun AdjustDialog(dao: KhataDao, words: Words, allowedBy: String?, onClose: () -> Unit, done: (String) -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var onHand by remember { mutableStateOf<Map<Long, Double?>>(emptyMap()) }
    var again by remember { mutableStateOf(0) }
    var read by remember { mutableStateOf<LoadState<Unit>>(LoadState.Reading) }
    LaunchedEffect(again) {
        read = loadOrFail("Adjust stock") {
            withContext(Dispatchers.IO) {
                products = dao.productsOnce()
                onHand = com.innovation313.roshankhata.data.Counter.onHand(dao) // not caught here: with no figure nothing said why (R6b-09, BC-256)
            }
        }
    }
    var query by remember { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf<Product?>(null) }
    var qty by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf(AdjustReason.DAMAGE) }
    var note by rememberSaveable { mutableStateOf("") }
    val title = word(W.stock_adjust)
    val typed = Calc.evalPad(qty)
    val amount = typed?.takeIf { it != 0.0 }?.let { StockAdjust.signed(reason, it) }
    // A refused or failed write is said, and the dialog stays (25 Oct 2026, the audit: it closed and
    // reported the change as made either way).
    var problem by remember { mutableStateOf<String?>(null) }
    val close = { if (!saving.busy) onClose() }
    AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title, state = rememberDialogState(width = fitW(520.dp), height = fitH(600.dp))) {
        FormTyped { !saving.busy && (chosen != null || qty.isNotBlank() || note.isNotBlank()) }
        DialogFrame(title, onClose = close, footerStart = { problem?.let { StatusText(it, bad = true) } }, footer = {
            CancelButton(close, kind = ButtonKind.STANDARD, enabled = !saving.busy)
            FluentButton(word(W.save), {
                val p = chosen ?: return@FluentButton
                val a = amount ?: run { problem = words.text(if (typed == 0.0) W.qty_not_zero else W.enter_valid_amount); return@FluentButton }
                saving.run(scope) {
                    val result = withContext(Dispatchers.IO) { runCatching { dao.adjustStock(p.id, a, reason, note.trim().ifBlank { null }, allowedBy = allowedBy) } }
                    result.onSuccess { onClose(); done(p.name + " " + (if (a > 0) "+" else "") + Calc.trim(a)) }
                        .onFailure { problem = failText(words, it) }
                }
            }, kind = ButtonKind.ACCENT, enabled = chosen != null && qty.isNotBlank() && !saving.busy)
        }) {
            val p = chosen
            if (p == null) {
                FluentField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = word(W.pos_search_hint), leadingIcon = "ic_search")
                if (read !is LoadState.Ready) LoadBox(read, onRetry = { read = LoadState.Reading; again++ }) { }
                Column(Modifier.fillMaxWidth()) {
                    com.innovation313.roshankhata.data.CounterDraft.search(products, query, 8).forEachIndexed { i, pr ->
                        Row(Modifier.fillMaxWidth().press { chosen = pr }.padding(8.dp)) { Text(Format.name(pr.name), color = c.ink, fontSize = 14.sp) }
                        Rule()
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(Format.name(p.name), Modifier.weight(1f), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    FluentButton(word(W.edit), { chosen = null }, kind = ButtonKind.SUBTLE)
                }
                val unit = com.innovation313.roshankhata.data.UnitWords.label(p.defaultUnit)
                FluentField(qty, { qty = it; problem = null }, Modifier.fillMaxWidth().padding(top = 8.dp), label = word(W.adjust_qty_hint) + (if (unit.isEmpty()) "" else " ($unit)"), big = true, calc = com.innovation313.roshankhata.screens.CalcKind.SIGNED)
                // Before and after, where the book can say what the shelf holds: a wrong direction is seen before Save.
                val before = onHand[p.id]
                if (before != null && amount != null) Text(
                    word(W.adjust_preview, Format.isolate(Format.qty(before, p.defaultUnit)), Format.isolate(Format.qty(com.innovation313.roshankhata.data.Units.roundQty(before + amount), p.defaultUnit))),
                    color = if (amount < 0) c.owedToMe else c.iOwe, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                )
                Text(word(W.adjust_reason), Modifier.padding(top = 8.dp), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                PillRow(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    listOf(AdjustReason.DAMAGE, AdjustReason.EXPIRED, AdjustReason.THEFT, AdjustReason.OTHER).forEach { r ->
                        FluentPill(reasonWord(r), reason == r) { reason = r }
                    }
                }
                if (reason != AdjustReason.OTHER) Text(word(W.adjust_undo_hint), color = c.textMuted, fontSize = 12.sp)
                FluentField(note, { note = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = word(W.note_optional))
            }
        }
    }
}

/**
 * Goods to another of the owner's shops (21 Oct 2026): the shop, then the
 * products and how many of each; Send writes both books ([StockTransfer]),
 * the other one opened for the moment and closed again.
 */
@Composable
private fun TransferDialog(dao: KhataDao, words: Words, businesses: Businesses, activeBusiness: Long, allowedBy: String?, onClose: () -> Unit, done: (String) -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val others = remember { businesses.list().filter { it.id != activeBusiness } }
    fun nameOf(b: Businesses.Business) = b.name?.takeIf { it.isNotBlank() } ?: words.text(W.app_name) + " " + b.id
    var to by rememberSaveable { mutableStateOf(others.firstOrNull()) }
    var blocks by remember { mutableStateOf(false) }
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var onHand by remember { mutableStateOf<Map<Long, Double?>>(emptyMap()) }
    var again by remember { mutableStateOf(0) }
    var read by remember { mutableStateOf<LoadState<Unit>>(LoadState.Reading) }
    LaunchedEffect(again) {
        read = loadOrFail("Send stock") {
            withContext(Dispatchers.IO) {
                products = dao.productsOnce()
                blocks = com.innovation313.roshankhata.data.BookSettings.isOn(dao.settingValue(com.innovation313.roshankhata.data.BookSettings.BLOCK_NEGATIVE_STOCK))
                onHand = com.innovation313.roshankhata.data.Counter.onHand(dao) // not caught here: with no figure nothing said why (R6b-09, BC-256)
            }
        }
    }
    var query by remember { mutableStateOf("") }
    val lines = rememberSaveable { androidx.compose.runtime.mutableStateListOf<Pair<Product, androidx.compose.runtime.MutableState<String>>>() }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val ready = to != null && lines.isNotEmpty() && lines.all { (Calc.evalAmount(it.second.value) ?: 0.0) > 0.0 } && !busy
    // More than this shop has (R6b-07, BC-3433): 50 bags went where 20 stood, unsaid. Asked; refused where the shop sells none it lacks.
    var asking by remember { mutableStateOf(false) }
    val short = lines.filter { overShelf(Calc.evalAmount(it.second.value), onHand[it.first.id]) }.map { it.first }
    val here = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { here.set(false) } }
    fun send() {
        val target = to ?: return
        if (busy) return
        busy = true
        val goods = lines.map { com.innovation313.roshankhata.data.StockTransfer.Line(it.first, Calc.evalAmount(it.second.value) ?: 0.0) }
        // On the app's own scope: the lock or a page change cannot stop it with one book written and not the other
        // (RK-249: 20 bags reached the second shop and never left the first).
        val work = com.innovation313.roshankhata.data.AppScope.async(Dispatchers.IO) {
            val shopHere = businesses.list().firstOrNull { it.id == activeBusiness }?.let { nameOf(it) } ?: words.text(W.app_name)
                runCatching {
                    val other = com.innovation313.roshankhata.data.DesktopDatabase.open(businesses.dbFile(target.id))
                    try {
                        val now = System.currentTimeMillis()
                        // Marked on the disk first: a power cut between the two books is put right at the next start (RK-031).
                        businesses.transferMarks.during(com.innovation313.roshankhata.data.StockTransfer.number(now), activeBusiness, target.id, now) {
                            com.innovation313.roshankhata.data.StockTransfer.send(
                                dao, other.khataDao(),
                                goods,
                                fromShop = shopHere, toShop = nameOf(target), now = now, allowedBy = allowedBy
                            )
                        }
                    } finally { other.close() }
                }
        }
        // Its answer is not the page's either: left meanwhile, neither "sent" nor "failed" was said (R6b-11, BC-3301).
        com.innovation313.roshankhata.data.AppScope.launch(Dispatchers.Main) {
            val result = try { work.await() } finally { busy = false }
            result.onSuccess { number -> onClose(); done(words.text(W.transfer_done, Format.isolate(number), Format.isolate(nameOf(target)))) }
                .onFailure { val why = failText(words, it); if (here.get()) problem = why else DeskKit.tellFailed(why) }
        }
    }
    if (asking) AskDialog(title = word(W.transfer_title), text = word(W.pos_stock_negative) + ": " + short.joinToString(", ") { Format.isolate(it.name) },
        confirm = word(W.proceed_anyway), onConfirm = { asking = false; send() }, onDismiss = { asking = false })
    val title = word(W.transfer_title)
    // Two books are written: it is never closed halfway (RK-249).
    val close = { if (!busy) onClose() }
    AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title, state = rememberDialogState(width = fitW(620.dp), height = fitH(680.dp))) {
        FormTyped { !busy && lines.isNotEmpty() }
        DialogFrame(title, onClose = close, footerStart = { problem?.let { StatusText(it, bad = true) } }, footer = {
            CancelButton(close, kind = ButtonKind.STANDARD, enabled = !busy)
            FluentButton(word(W.transfer_title), {
                when {
                    short.isEmpty() -> send()
                    blocks -> problem = words.text(W.pos_stock_negative) + ": " + short.joinToString(", ") { Format.isolate(it.name) }
                    else -> asking = true
                }
            }, kind = ButtonKind.ACCENT, enabled = ready)
        }) {
            Text(word(W.transfer_help), color = c.textMuted, fontSize = 12.sp)
            Text(word(W.transfer_to), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (read is LoadState.Failed) LoadBox(read, onRetry = { read = LoadState.Reading; again++ }) { }
            PillRow(Modifier.fillMaxWidth()) {
                others.forEach { b -> FluentPill(nameOf(b), to?.id == b.id) { to = b } }
            }
            FluentField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = word(W.pos_search_hint), leadingIcon = "ic_search")
            if (query.isNotBlank()) Column(Modifier.fillMaxWidth()) {
                com.innovation313.roshankhata.data.CounterDraft.search(products, query, 6).forEach { pr ->
                    Row(Modifier.fillMaxWidth().press {
                        if (lines.none { it.first.id == pr.id }) lines += pr to mutableStateOf("1")
                        query = ""
                    }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(Format.name(pr.name), Modifier.weight(1f), color = c.ink, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        onHand[pr.id]?.let { Text(Calc.trim(it) + (com.innovation313.roshankhata.data.UnitWords.label(pr.defaultUnit).let { u -> if (u.isEmpty()) "" else " $u" }), color = c.textMuted, fontSize = 12.sp) }
                    }
                    Rule()
                }
            }
            lines.toList().forEach { (p, qty) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(Format.name(p.name), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        onHand[p.id]?.let { Text(word(W.inspector_col_left) + ": " + Calc.trim(it) + (com.innovation313.roshankhata.data.UnitWords.label(p.defaultUnit).let { u -> if (u.isEmpty()) "" else " $u" }), color = if (p in short) c.owedToMe else c.textMuted, fontSize = 12.sp) }
                        if (p in short) StatusText(word(W.pos_stock_negative), bad = true)
                    }
                    FluentField(qty.value, { qty.value = it }, Modifier.width(110.dp), placeholder = word(W.pos_col_qty), calc = com.innovation313.roshankhata.screens.CalcKind.QUANTITY)
                    IconAction("ic_close", word(W.delete), { lines.removeAll { it.first.id == p.id } })
                }
            }
        }
    }
}

/** A cost's and a stock value's sizes in their columns, stepped down when the figure is long or the text large. */
private val COST_SIZES = listOf(13, 12, 11, 10)
private val VALUE_SIZES = listOf(14, 12, 11, 10)
