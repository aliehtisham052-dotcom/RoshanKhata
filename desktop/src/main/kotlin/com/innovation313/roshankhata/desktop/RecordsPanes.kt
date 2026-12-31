package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.SupplierBill
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.Words
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.BillSummary
import com.innovation313.roshankhata.data.DayMath
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.PaymentRef
import com.innovation313.roshankhata.data.PlanRefused
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word

/** The first moment of today, kept right past midnight: a window left open overnight still says today's "overdue" and "60 days". */
@Composable
internal fun rememberToday(): Long {
    var day by remember { mutableStateOf(DayMath.startOfDay(System.currentTimeMillis())) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            day = DayMath.startOfDay(System.currentTimeMillis())
        }
    }
    return day
}

/** [then] when the day turns while the page is open: "this month" chosen on the 31st went on as the old month (R6b-46, BC-3431). */
@Composable
internal fun OnNewDay(then: () -> Unit) {
    val day = rememberToday()
    val opened = remember { day }
    LaunchedEffect(day) { if (day != opened) then() }
}

/**
 * What a page just did, on a line of its own above its list (W2-54: it took the page's subtitle's place until the page
 * was left). Good news goes by itself after a while; a refusal stays until the next thing is said.
 */
@Composable
internal fun SaidLine(text: String?, bad: Boolean = false, onGone: () -> Unit) {
    if (text == null) return
    if (!bad) LaunchedEffect(text) { kotlinx.coroutines.delay(SAID_MS); onGone() }
    StatusText(text, bad)
}

private const val SAID_MS = 8_000L

/** Lines behind a "more" button, for a page whose row of buttons does not fit a laptop's window; nothing when there are none. */
@Composable
internal fun MoreMenu(lines: List<Pair<String, () -> Unit>>) {
    if (lines.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box {
        IconAction("ic_more_vert", word(W.more_options), { open = true })
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Look.layer) {
            lines.forEach { (label, go) ->
                DropdownMenuItem(text = { Text(label, color = LocalRoshanColors.current.ink, fontSize = 14.sp) }, onClick = { open = false; go() })
            }
        }
    }
}

/**
 * The supplier's bills (KMP Phase 7g; new ones since 7m): what each delivery held, what is still owed on it by the one
 * rule, its picture, and its corrections.
 */
@Composable
fun BillsPane(
    dao: KhataDao, parties: List<PartyWithBalance>, words: Words, home: java.io.File,
    /** Open with a new bill's form (Home's Add bill); [onStarted] says it was opened, so it opens once. */
    startAdding: Boolean = false, onStarted: () -> Unit = {},
    /** The expiring figure's click: Stock & expiry's Expiry tab. */
    onExpiry: () -> Unit = {},
    /** The pictures the other businesses' books point at; null (not known): a replaced picture is left on the disk. */
    otherBooks: suspend () -> Set<String>? = { null },
    onLedgerChanged: () -> Unit
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val today = rememberToday()
    // Null until read: "no bills yet" is said of a list that was read (R6a-38, BC-256).
    val billsRead by remember { dao.observeBills() }.collectAsState(null)
    val bills = billsRead.orEmpty()
    // The phone's figures above the list (Marhala 4): how many bills, what is owed to the suppliers — each
    // supplier's live balance counted once, as the phone counts it — and the batches expiring in the window.
    val expiring by remember(today) { com.innovation313.roshankhata.data.Fefo.observeExpiringCount(dao, com.innovation313.roshankhata.data.ExpiryWindow.cutoff(System.currentTimeMillis())) }.collectAsState(0)
    var open by rememberSaveable { mutableStateOf<Long?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(startAdding) { if (startAdding) { adding = true; onStarted() } }
    var deletingBill by remember { mutableStateOf<BillSummary?>(null) }
    var editingBill by rememberSaveable { mutableStateOf<BillSummary?>(null) }
    // "This bill was not paid in cash" (the phone's correction, RK-088): asked first.
    var toCredit by remember { mutableStateOf<BillSummary?>(null) }
    // A bill line being added (id 0 on a bill) or corrected, and a line whose buyers are asked for.
    var lineFor by rememberSaveable { mutableStateOf<Pair<Long, com.innovation313.roshankhata.data.BillItem?>?>(null) }
    var deletingLine by remember { mutableStateOf<com.innovation313.roshankhata.data.BillItem?>(null) }
    var buyersOf by remember { mutableStateOf<Long?>(null) }
    // A line going back to its supplier (the phone's BatchReturnDialog), and what was said after.
    var returningLine by rememberSaveable { mutableStateOf<Long?>(null) }
    var said by remember { mutableStateOf<String?>(null) }
    returningLine?.let { id -> BatchReturnDialog(dao, id, onClose = { returningLine = null }) { msg -> returningLine = null; said = msg; onLedgerChanged() } }
    said?.let { TellDialog(word(W.return_title), it, onClose = { said = null }) }
    // A bill's photo: on a credit bill it rides on its ledger entry (billPhotoPath), on a cash bill on the bill.
    var photoOf by remember { mutableStateOf<Pair<BillSummary, String?>?>(null) }
    var photoVersion by remember { mutableStateOf(0) }
    var photoProblem by remember { mutableStateOf<String?>(null) }
    suspend fun billPhoto(id: Long): String? = withContext(Dispatchers.IO) {
        dao.getBill(id)?.let { bill -> bill.photoPath ?: bill.ledgerEntryId?.let { dao.getEntry(it)?.billPhotoPath } }
    }
    val attachTitle = word(W.add_bill_photo)
    val billLabel = word(W.bill_photo_label)
    /** [path] (or none) on the bill, the old picture deleted once no row of any business points at it (the cashbook's way). */
    fun setPhoto(id: Long, path: String?) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { setBillPhoto(dao, home, otherBooks, id, path) }.getOrDefault(false) }
            if (!ok) photoProblem = words.text(W.photo_save_failed)
            photoVersion++
        }
    }
    fun attach(b: BillSummary) {
        val src = Photos.pick(attachTitle) ?: return
        scope.launch {
            val path = withContext(Dispatchers.IO) { Photos.keep(home, src) }
            if (path == null) photoProblem = words.text(W.photo_save_failed) else setPhoto(b.id, path)
        }
    }
    photoOf?.let { (b, path) ->
        PhotoDialog(billLabel, path, onChange = { photoOf = null; Gates.edit { attach(b) } }, onRemove = { photoOf = null; Gates.edit { setPhoto(b.id, null) } }) { photoOf = null }
    }
    photoProblem?.let { TellDialog(billLabel, it, onClose = { photoProblem = null }) }
    editingBill?.let { b -> BillEditDialog(dao, words, b.id, b.partyName) { editingBill = null; onLedgerChanged() } }
    lineFor?.let { (billId, line) -> BillLineDialog(dao, billId, line) { lineFor = null } }
    buyersOf?.let { BatchBuyersDialog(dao, it) { buyersOf = null } }
    deletingLine?.let { l ->
        // Soft, like everywhere: the batch record stays the answer to "which batch was this sale from".
        AskDialog(
            title = word(W.delete_item), text = word(W.delete_item_confirm, l.productName), confirm = word(W.delete), danger = true,
            onConfirm = {
                deletingLine = null
                scope.launch { withContext(Dispatchers.IO) { dao.removeBillItemAudited(l.id) } }
            },
            onDismiss = { deletingLine = null }
        )
    }
    deletingBill?.let { b ->
        // A credit bill's own "I owe them" entry goes to the Recycle Bin with it (the phone's rule), and the question says
        // so (RK-167: it named the bill and not what goes with it).
        AskDialog(
            title = word(W.delete_bill), text = word(W.delete_bill_confirm), height = 320,
            subtitle = Format.name(b.partyName) wideDot Format.money(b.totalAmount) wideDot b.billNumber?.let { Format.ltr("#$it") },
            confirm = word(W.delete), danger = true,
            onConfirm = {
                deletingBill = null; open = null
                scope.launch { withContext(Dispatchers.IO) { dao.deleteSupplierBill(b.id) }; onLedgerChanged() }
            },
            onDismiss = { deletingBill = null }
        )
    }
    toCredit?.let { b ->
        AskDialog(
            title = word(W.bill_to_credit), text = word(W.bill_to_credit_msg, Format.moneyLtr(b.totalAmount), Format.isolate(b.partyName)),
            confirm = word(W.bill_paid_credit), height = 320,
            onConfirm = {
                toCredit = null
                scope.launch {
                    withContext(Dispatchers.IO) {
                        dao.billCashToCredit(b.id, b.billNumber?.takeIf { it.isNotBlank() }?.let { words.text(W.bill_entry_note, it) } ?: dao.getBill(b.id)?.note)
                    }
                    onLedgerChanged()
                }
            },
            onDismiss = { toCredit = null }
        )
    }
    if (adding) {
        val billTyped = remember { mutableStateOf(false) }
        val savingBill = rememberSaving()
        val closeBill = { if (!savingBill.busy) adding = false }
        AppDialog(onCloseRequest = closeBill, dirty = { billTyped.value }, title = word(W.add_bill), state = rememberDialogState(width = fitW(700.dp), height = fitH(820.dp))) {
            Box(Modifier.fillMaxSize()) {
                BillForm(
                    parties = parties,
                    typed = billTyped,
                    products = rememberProductShelf(dao),
                    busy = savingBill.busy,
                    // Closed once it is in the book (RK-250): a failed write keeps the fourteen lines typed.
                    onSave = { b ->
                        savingBill.run(scope) {
                            withContext(Dispatchers.IO) { saveBill(dao, b, words) }
                            adding = false
                            onLedgerChanged()
                        }
                    },
                    onCancel = closeBill
                )
            }
        }
    }
    // Which bill the supplier's debt sits on, newest first: the one rule of the phone's list, the assistant's card and the bell
    // (BillOwed, D15-03). Arithmetic over the list in hand, no database read.
    val onBill = remember(bills) { com.innovation313.roshankhata.data.BillOwed.onList(bills) }
    RecordList(word(W.supplier_bills), word(W.bill_ledger_note), bills.isEmpty(), word(W.no_bills), action = word(W.add_bill) to { adding = true }, emptyIcon = "ic_tile_bills", state = readOnce(billsRead), guest = true,
        head = {
            val owed = bills.distinctBy { it.partyId }.sumOf { (-it.supplierBalance).coerceAtLeast(0.0) }
            if (bills.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FigureCard(word(W.stat_bills), "%,d".format(com.innovation313.roshankhata.data.Digits.FIGURES, bills.size), c.ink, Modifier.weight(1f), icon = "ic_tile_bills", tint = Look.subtle)
                FigureCard(word(W.stat_you_owe), Format.money(owed), if (owed > com.innovation313.roshankhata.data.Money.halfCoin) c.iOwe else c.ink, Modifier.weight(1f), icon = "ic_arrow_gave", tint = Look.chosen,
                    // Said, because Home and the khata count every supplier (H5-19).
                    under = word(W.bills_with_bill_only))
                FigureCard(word(W.stat_expiring), expiring?.let { "%,d".format(com.innovation313.roshankhata.data.Digits.FIGURES, it) } ?: "—", if ((expiring ?: 0) > 0) Look.warn else c.ink,
                    Modifier.weight(1f).clip(Look.card).press(Look.card, onClick = onExpiry), icon = "ic_calendar", tint = Look.warnTint)
            }
        }) {
        items(bills, key = { it.id }) { b ->
            Column(Modifier.fillMaxWidth().press(selected = open == b.id) { open = if (open == b.id) null else b.id }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                // What is owed on it is a long line: beside the name while both fit, else under it (BC-2582).
                ButtonBand(gap = 0.dp, start = {
                    Column {
                        Text(Format.name(b.partyName), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOfNotNull(b.billNumber?.takeIf { it.isNotBlank() }?.let { Format.ltr("#$it") }, Format.dateOnly(b.billDate)).dotted("  ·  "),
                            color = c.textMuted, fontSize = 13.sp
                        )
                    }
                }) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Format.money(b.totalAmount), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        BillState(b, onBill[b.id], today)
                    }
                }
                if (open == b.id) {
                    PillRow {
                        FluentButton(word(W.edit_bill), { Gates.edit { editingBill = b } }, kind = ButtonKind.SUBTLE)
                        // A bill's lines and the bill itself change the book: a cashier waits for a manager's PIN,
                        // as on the phone (22 Oct 2026, the review: these asked nobody).
                        FluentButton(word(W.add_item), { Gates.edit { lineFor = b.id to null } }, kind = ButtonKind.SUBTLE)
                        // Written as paid in cash by mistake: put on credit, and the drawer stops counting it.
                        if (b.isPaidInFull && b.ledgerEntryId == null) FluentButton(word(W.bill_to_credit), { Gates.edit { toCredit = b } }, kind = ButtonKind.SUBTLE)
                        FluentButton(word(W.delete_bill), { Gates.edit { deletingBill = b } }, kind = ButtonKind.DANGER)
                    }
                    var path by remember(b.id, photoVersion) { mutableStateOf<String?>(null) }
                    androidx.compose.runtime.LaunchedEffect(b.id, photoVersion) { path = runCatching { billPhoto(b.id) }.getOrNull() }
                    // The picture is a change to the book too: a cashier waits for a manager's PIN, as on the cashbook (RK-253).
                    WrapRow(gap = 0.dp) {
                        if (path != null) FluentButton(word(W.view_bill_photo), { photoOf = b to path }, kind = ButtonKind.SUBTLE)
                        FluentButton(word(if (path == null) W.add_bill_photo else W.change_photo), { Gates.edit { attach(b) } }, kind = ButtonKind.SUBTLE)
                    }
                    val lines by remember(b.id) { dao.observeBillItems(b.id) }.collectAsState(emptyList())
                    Column(Modifier.padding(top = 8.dp).fillMaxWidth().background(Look.subtle, Look.ctl).padding(10.dp)) {
                        lines.forEach { l ->
                            val detail = listOfNotNull(
                                Format.qty(l.quantity, l.unit),
                                l.rate?.let { "@ " + Format.money(it) },
                                l.batchNumber?.takeIf { it.isNotBlank() }?.let { word(W.batch_label, it) },
                                l.expiryDate?.let { word(W.expiry_date) + ": " + Format.dateOnly(it) }
                            ).dotted("  ·  ")
                            // At large text the four actions go under the product, whose name keeps the width (D04).
                            ButtonBand(gap = 0.dp, start = {
                                Column {
                                    Text(l.productName, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text(detail, color = c.inkSoft, fontSize = 12.sp)
                                }
                            }) {
                                FluentButton(word(W.batch_buyers_action), { buyersOf = l.id }, kind = ButtonKind.SUBTLE)
                                FluentButton(word(W.return_action), { Gates.edit { returningLine = l.id } }, kind = ButtonKind.SUBTLE)
                                FluentButton(word(W.edit), { Gates.edit { lineFor = b.id to l } }, kind = ButtonKind.SUBTLE)
                                FluentButton(word(W.delete), { Gates.edit { deletingLine = l } }, kind = ButtonKind.DANGER)
                            }
                        }
                    }
                }
            }
            Rule()
        }
    }
}

/**
 * The supplier's live balance, not a stored flag: a payment in the khata shows here at once. [onBill] is what is still owed on
 * this bill by the one rule (BillOwed.onList, D15-03: the debt laid on his credit bills newest first); null when none of it is.
 */
@Composable
private fun BillState(b: BillSummary, onBill: Double?, today: Long) {
    val c = LocalRoshanColors.current
    // Paid at once, and how (4 Nov 2026, the phone's list): a cash bill came from the drawer, another way did not.
    if (b.isPaidInFull) {
        val how = if (b.ledgerEntryId == null) com.innovation313.roshankhata.data.PaymentMethod.CASH else b.paidBy
        Text(
            how?.let { word(W.bill_state_paid_by, com.innovation313.roshankhata.data.PaymentMethod.label(com.innovation313.roshankhata.words.LocalWords.current, it)) } ?: word(W.bill_state_paid),
            color = c.iOwe, fontSize = 13.sp
        )
        return
    }
    if (onBill != null && com.innovation313.roshankhata.data.BillOwed.stillOwed(onBill)) {
        // Overdue from the day after (RK-145: it read overdue on its own due day); on the day itself it says today.
        val overdue = com.innovation313.roshankhata.data.BillOwed.isOverdue(b.dueDate)
        val dueToday = b.dueDate?.let { DayMath.startOfDay(it) == today } == true
        Text(
            word(if (overdue) W.bill_owe_overdue else W.bill_owe_amount, Format.moneyLtr(onBill)) wideDot if (dueToday) word(W.due_today) else null,
            // Red once it is overdue, else plain, as the phone's list (RK-182's class: what the shop owes is never the red of a debt to it).
            color = if (overdue) c.owedToMe else c.ink, fontSize = 13.sp
        )
    } else {
        Text(word(W.bill_account_settled), color = c.iOwe, fontSize = 13.sp)
    }
}

@Composable
fun ProductsPane(
    dao: KhataDao, words: Words,
    /** Open who bought this product (Hudhud's "Urea kis ne khareedi" card, the phone's Product customers screen). */
    startBuyers: Long? = null,
    /** Told once [startBuyers] is taken, so a later visit opens as usual. */
    onStartedBuyers: () -> Unit = {},
    /** A product asked for by name (Ctrl+K): the page opens with it in the search box. */
    startQuery: String? = null,
    onStartedQuery: () -> Unit = {},
    /** A list of products dropped on the page: read as the import's own chosen file. */
    startFile: java.io.File? = null,
    onStartedFile: () -> Unit = {}
) {
    val c = LocalRoshanColors.current
    val productsRead by remember { dao.observeProducts() }.collectAsState(null)
    val products = productsRead.orEmpty()
    var query by remember { mutableStateOf("") }
    LaunchedEffect(startQuery) { if (startQuery != null) { query = startQuery; onStartedQuery() } }
    // By name, company, barcode (a USB scanner types it here), note or other names (schema 45): one rule with the phone's page.
    // Off the window's thread, as the phone's page (23 Dec 2026, BC-3157); the whole list while nothing is typed.
    val found by produceState<List<com.innovation313.roshankhata.data.Product>?>(null, products, query) {
        value = if (query.isBlank()) null else withContext(Dispatchers.Default) {
            products.filter { com.innovation313.roshankhata.data.ProductFind.matches(it.name, it.company, it.barcode, it.note, query, it.otherNames) }
        }
    }
    val shown = if (query.isBlank()) products else found ?: products
    var buyersOf by remember { mutableStateOf<com.innovation313.roshankhata.data.Product?>(null) }
    buyersOf?.let { ProductBuyers(dao, words, it) { buyersOf = null } }
    LaunchedEffect(startBuyers) {
        val id = startBuyers ?: return@LaunchedEffect
        // A product binned since the card was made opens nothing: the page as usual.
        buyersOf = withContext(Dispatchers.IO) { runCatching { dao.productById(id) }.getOrNull() }?.takeIf { !it.isDeleted }
        onStartedBuyers()
    }
    var editing by rememberSaveable { mutableStateOf<com.innovation313.roshankhata.data.Product?>(null) }
    var editingBy by rememberSaveable { mutableStateOf<String?>(null) }
    editing?.let { ProductEditDialog(dao, it, editingBy) { editing = null } }
    // The list as a spreadsheet and back, and the labels (POS Phase 2).
    val scope = rememberSaveScope()
    val importing = rememberSaving()
    // What was just done, and whether it went wrong.
    var told by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    // What a file would do, with how it was read (which column gave the name and the price, what was left out).
    var importPlan by remember { mutableStateOf<Pair<com.innovation313.roshankhata.data.ProductCsv.Plan, com.innovation313.roshankhata.data.ProductCsv.Read>?>(null) }
    // The products whose labels are about to be printed: on what, and how many of each, is asked first (22 Dec 2026).
    var labelling by remember { mutableStateOf<List<com.innovation313.roshankhata.data.Product>?>(null) }
    labelling?.let { list -> LabelDialog(list, onFail = { told = words.text(W.print_failed) to true }) { labelling = null } }
    var assignCodes by remember { mutableStateOf<List<com.innovation313.roshankhata.data.Product>?>(null) }
    // A cashier is asked for a manager's PIN, as every other gated action asks (Marhala 4, part 9 — the audit:
    // these three said "access denied" and stopped).
    fun showLabels(list: List<com.innovation313.roshankhata.data.Product>) {
        if (list.isEmpty()) { told = words.text(W.products_labels_none) to true; return }
        labelling = list
    }
    fun printLabels(list: List<com.innovation313.roshankhata.data.Product>) = Gates.need(com.innovation313.roshankhata.data.Access.Permission.EXPORT) { showLabels(list) }
    fun exportCsv() = Gates.need(com.innovation313.roshankhata.data.Access.Permission.EXPORT) export@{
        // The one save dialog (RK-271): the ending added, a file already there asked about, written whole or not at all.
        val file = saveAs(
            words.text(W.products_export),
            "RoshanKhata_Products_" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ENGLISH).format(java.util.Date()), "csv"
        ) ?: return@export
        scope.launch {
            told = runCatching {
                withContext(Dispatchers.IO) {
                    val text = com.innovation313.roshankhata.data.ProductCsv.text(products, com.innovation313.roshankhata.data.ProductCsv.headers(words))
                    writeWhole(file) { it.writeText(text, Charsets.UTF_8) }
                    runCatching { dao.log(com.innovation313.roshankhata.data.AuditAction.EXPORT, com.innovation313.roshankhata.data.Access.userName, detail = file.name) }
                }
            }.map { words.text(W.report_saved_to, file.absolutePath) to false }.getOrElse { failText(words, it) to true }
        }
    }
    fun readProducts(file: java.io.File) {
        scope.launch {
            // An Excel file or a page of text is said as that (H2-09): its bytes were read as names.
            val read = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.ProductCsv.read(file.readBytes()) } }
                .getOrElse { told = failText(words, it) to true; return@launch }
            val why = read.why
            when {
                why == com.innovation313.roshankhata.data.CsvImport.Why.EXCEL -> told = words.text(W.import_is_excel) to true
                why != null -> told = words.text(W.import_not_a_list) to true
                read.rows.isEmpty() -> told = words.text(W.products_import_none) to true
                else -> importPlan = com.innovation313.roshankhata.data.ProductCsv.plan(read.rows, products) to read
            }
        }
    }
    LaunchedEffect(startFile) {
        val f = startFile ?: return@LaunchedEffect
        onStartedFile()
        Gates.need(com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT) { readProducts(f) }
    }
    fun importCsv() = Gates.need(com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT) pick@{
        val dialog = java.awt.FileDialog(null as java.awt.Frame?, words.text(W.products_import), java.awt.FileDialog.LOAD)
        startIn(dialog, "Downloads")
        dialog.isVisible = true
        val name = dialog.file ?: return@pick
        readProducts(java.io.File(dialog.directory, name))
    }
    importPlan?.let { (plan, read) ->
        // In the app's frame (Marhala 4, the audit: Material's dialogs remained on this page).
        val closeImport = { if (!importing.busy) importPlan = null }
        AppDialog(onCloseRequest = closeImport, title = word(W.products_import), state = rememberDialogState(width = fitW(560.dp), height = fitH(520.dp))) {
            DialogFrame(word(W.products_import), onClose = closeImport, footer = {
                CancelButton(closeImport, kind = ButtonKind.STANDARD, enabled = !importing.busy)
                FluentButton(word(W.save), {
                    importing.run(scope) {
                        // Written down as the import it was by the DAO itself, in the reader's language when shown (17 Nov
                        // 2026, BC-224: this screen wrote it in the language of the day, and the phone wrote nothing).
                        val (added, updated) = withContext(Dispatchers.IO) { dao.importProducts(plan) }
                        importPlan = null
                        told = words.text(W.products_imported, added, updated) to false
                    }
                }, kind = ButtonKind.ACCENT, enabled = !importing.busy)
            }) {
                Text(words.text(W.products_import_plan, plan.toAdd.size, plan.toUpdate.size), color = c.ink, fontSize = 14.sp)
                if (plan.barcodeClashes > 0) Text(words.text(W.products_import_clash, plan.barcodeClashes), color = c.owedToMe, fontSize = 13.sp)
                // How the file was read, before anything is written (H2-13): a code read as the name, or a price out of the
                // wrong column, is seen here in the first rows.
                Text(words.text(W.products_import_from, Format.name(read.nameFrom ?: "–"), Format.name(read.priceFrom ?: "–")), color = c.inkSoft, fontSize = 13.sp)
                if (read.unreadable > 0) Text(words.text(W.products_import_unreadable, read.unreadable), color = c.owedToMe, fontSize = 13.sp)
                if (plan.repeats > 0) Text(words.text(W.products_import_repeats, plan.repeats), color = c.owedToMe, fontSize = 13.sp)
                Column(Modifier.fillMaxWidth().background(Look.subtle, Look.ctl).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    importSample(plan).forEach { (name, old, new) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(Format.name(name), Modifier.weight(1f), color = c.ink, fontSize = 13.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            val to = new?.let { Format.moneyLtr(it) } ?: "–"
                            Text(if (old == null || new == null || Money.same(old, new)) to else word(W.adjust_preview, Format.moneyLtr(old), to), color = c.inkSoft, fontSize = 13.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
    assignCodes?.let { missing ->
        AskDialog(
            title = word(W.products_labels), text = words.text(W.products_labels_assign, missing.size), confirm = word(W.products_labels),
            onConfirm = {
                assignCodes = null
                // Codes are written on the products: a cashier needs a PIN, and Who did what gets a row (22 Dec 2026, the owner's decision).
                Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { by ->
                    scope.launch {
                        val coded = withContext(Dispatchers.IO) { runCatching { dao.assignInternalBarcodesAudited(missing.map { it.id }, by) } }
                            .getOrElse { told = failText(words, it) to true; return@launch }
                        // Whoever may give the codes may print them: one PIN, not two.
                        showLabels(shown.map { p -> coded.firstOrNull { it.id == p.id } ?: p })
                    }
                }
            },
            onDismiss = { assignCodes = null }
        )
    }
    Column(Modifier.fillMaxSize()) {
        // An empty book says how products come; a search with nothing found says so (25 Oct 2026, the audit: the
        // two were the other way round, and the phone's words pointed "below" at nothing on the computer).
        RecordList(word(W.tile_products), word(W.products_subtitle), products.isEmpty(), word(W.no_products_pc), emptyIcon = "ic_tile_products", state = readOnce(productsRead), guest = true,
            head = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FluentField(query, { query = it }, Modifier.weight(1f), placeholder = word(W.tile_products), leadingIcon = "ic_search")
                    FluentButton(word(W.product_add), {
                        // Whose PIN it was goes with it, as on the phone: he may then price it, and the row names him (R6a-40).
                        Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { by ->
                            editing = com.innovation313.roshankhata.data.Product(name = query.trim(), nameKey = "", normalisedName = ""); editingBy = by
                        }
                    }, kind = ButtonKind.ACCENT, icon = "ic_add_plain")
                    // Labels and the spreadsheet behind the more button (RK-258: on a laptop they left the search box 60 dp).
                    MoreMenu(listOfNotNull(
                        if (shown.isEmpty()) null else word(W.products_labels) to {
                            val missing = shown.filter { it.barcode.isNullOrBlank() }
                            if (missing.isEmpty()) printLabels(shown) else assignCodes = missing
                        },
                        if (products.isEmpty()) null else word(W.products_export) to { exportCsv() },
                        word(W.products_import) to { importCsv() }
                    ))
                }
                SaidLine(told?.first, bad = told?.second == true) { told = null }
            }) {
            if (shown.isEmpty()) item(key = "none") { Text(word(W.no_matching_products), Modifier.padding(16.dp), color = c.textMuted, fontSize = 14.sp) }
            items(shown, key = { it.id }) { p ->
                Column(Modifier.fillMaxWidth().press { buyersOf = p }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    // At large text, or in a small window, the code, the price and Edit go under the name (BC-2582).
                    ButtonBand(gap = 0.dp, start = {
                        Column {
                            Text(Format.name(p.name), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            val sub = listOfNotNull(p.company, p.category, p.defaultUnit?.let { com.innovation313.roshankhata.data.UnitWords.label(it) }).filter { it.isNotBlank() }
                            if (sub.isNotEmpty()) Text(sub.dotted("  ·  "), color = c.textMuted, fontSize = 13.sp)
                            // Where it is kept (its note), under the facts.
                            p.note?.trim()?.takeIf { it.isNotEmpty() }?.let { Text(it, color = c.inkSoft, fontSize = 13.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                        }
                    }) {
                        p.barcode?.let { Text(Format.ltr(it), color = c.textMuted, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                        Spacer(Modifier.width(12.dp))
                        p.salePrice?.let { Text(Format.money(it), color = c.ink, fontSize = 14.sp) }
                        // A change to the book: a cashier is asked for a PIN, as Add asks (RK-266).
                        FluentButton(word(W.edit), { Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { by -> editingBy = by; editing = p } }, kind = ButtonKind.SUBTLE)
                    }
                }
                Rule()
            }
        }
    }
}

/**
 * The Documents page (29 Oct 2026, schema 40; the Invoices page before): every
 * customer-facing document — quotation, proforma, sales order, delivery challan,
 * invoice — in one list with kind pills, each row its number, its status tag and
 * its total; the open document beside it in its own design with the actions its
 * status allows (DocActions): Accept, Convert to the next kind, Mark as
 * Cancelled, Edit, Delete, and Print and WhatsApp always. A converted or
 * cancelled document is read, printed and sent, never changed (W.doc_locked).
 * Add asks the kind first (Invoice by default) and opens the one form with it.
 */
@Composable
fun InvoicesPane(
    dao: KhataDao,
    parties: List<PartyWithBalance>,
    words: Words,
    rtl: Boolean,
    shopName: String?,
    shopLine: String?,
    /** What the phone's ten designs draw with: the words, the shop and its pictures (Phase 10). */
    designs: () -> com.innovation313.roshankhata.desktop.invoice.Context,
    /** The optional invoice fields the shop uses, and the switches to change them (Invoice settings). */
    fields: InvoiceFields = InvoiceFields(),
    onFields: (InvoiceFields) -> Unit = {},
    /** A document to open first (one just made from a counter sale, or the one a conversion made). */
    openId: Long? = null
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val savingDoc = rememberSaving()
    // Raised by every save here: an edit that leaves the total alone (a phone number, a note) redraws the sheet too (RK-253).
    var version by remember { mutableStateOf(0) }
    // The kind pill: null is every kind. A document opened from elsewhere (a counter sale, a conversion, a
    // "From …" link) may be of another kind than the pill shows, so those openings put the pill back on All.
    var kind by remember { mutableStateOf<String?>(null) }
    // The newest page of documents, more as the owner scrolls (23 Oct 2026, the review: every invoice was
    // read, three subqueries each, after any change); the count and this month's figure have their own reads.
    var invoiceLimit by remember { mutableStateOf(com.innovation313.roshankhata.data.ListWindow.PAGE) }
    var invoices by remember { mutableStateOf(emptyList<com.innovation313.roshankhata.data.InvoiceSummary>()) }
    var docsRead by remember { mutableStateOf(false) }
    LaunchedEffect(invoiceLimit, kind) { dao.observeDocPage(kind, invoiceLimit).collect { invoices = it; docsRead = true } }
    val invoiceCount by remember { dao.observeDocCount(null) }.collectAsState(0)
    var settingFields by remember { mutableStateOf(false) }
    if (settingFields) {
        AppDialog(onCloseRequest = { settingFields = false },onPreviewKeyEvent = escCloses { settingFields = false }, title = word(W.invoice_settings_title), state = rememberDialogState(width = fitW(520.dp), height = fitH(640.dp))) {
            InvoiceFieldsSettings(fields, onFields)
        }
    }
    // Add: the kind is asked first (Invoice by default), then the form opens with it.
    var pickingKind by remember { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf<String?>(null) }
    // A customer's WhatsApp order, copied and pasted (3 Nov 2026): the new sales order's lines, read from it.
    var pasted by rememberSaveable { mutableStateOf<List<com.innovation313.roshankhata.data.InvoiceItem>>(emptyList()) }
    if (pickingKind) {
        PickDialog(
            word(W.doc_pick_kind),
            com.innovation313.roshankhata.data.DocKind.saved.map { docKindWord(it) },
            chosen = com.innovation313.roshankhata.data.DocKind.saved.indexOf(com.innovation313.roshankhata.data.DocKind.INVOICE),
            onPick = { i -> pickingKind = false; adding = com.innovation313.roshankhata.data.DocKind.saved[i] },
            onDismiss = { pickingKind = false }
        )
    }
    // A saved document opened to correct it: the row and its live lines.
    var editingInvoice by rememberSaveable { mutableStateOf<Pair<com.innovation313.roshankhata.data.Invoice, List<com.innovation313.roshankhata.data.InvoiceItem>>?>(null) }
    var deletingInvoice by remember { mutableStateOf<com.innovation313.roshankhata.data.InvoiceSummary?>(null) }
    var cancelling by remember { mutableStateOf<com.innovation313.roshankhata.data.InvoiceSummary?>(null) }
    // What a refused or failed write said, in the owner's words (doc_locked for a document no longer live).
    var refused by remember { mutableStateOf<String?>(null) }
    var chosen by rememberSaveable(openId) { mutableStateOf(openId) }
    // The document a convert just made: its chain plays the step once when it opens.
    var justMade by remember { mutableStateOf<Long?>(null) }
    deletingInvoice?.let { inv ->
        // The app's question, titled (Marhala 4, the audit: it was Material's, with no title).
        AskDialog(
            title = word(W.delete) wideDot inv.invoiceNumber,
            subtitle = Format.name(inv.customerName),
            text = word(W.delete_invoice_confirm, Format.ltr(inv.invoiceNumber)),
            confirm = word(W.delete),
            danger = true,
            onConfirm = {
                deletingInvoice = null
                scope.launch {
                    // Refused in the DAO when the document was converted or cancelled meanwhile; a write that failed is
                    // said as that, not as a refusal (W2-40).
                    withContext(Dispatchers.IO) { runCatching { dao.deleteDocument(inv.id) } }
                        .onSuccess { done -> if (done) { if (chosen == inv.id) chosen = null } else refused = words.text(W.doc_already_gone) }
                        .onFailure { refused = words.text(W.cash_delete_failed) }
                }
            },
            onDismiss = { deletingInvoice = null }
        )
    }
    cancelling?.let { inv ->
        // Cancel keeps the document on record under its number (delete nothing, reverse it), red: it ends it.
        AskDialog(
            title = word(W.mark_cancelled) wideDot inv.invoiceNumber,
            subtitle = Format.name(inv.customerName),
            text = word(W.doc_cancel_confirm, Format.ltr(inv.invoiceNumber)),
            confirm = word(W.mark_cancelled),
            danger = true,
            onConfirm = {
                cancelling = null
                scope.launch {
                    withContext(Dispatchers.IO) { runCatching { dao.cancelDocument(inv.id) } }
                        .onFailure { refused = docFailText(words, it) }
                    // One older than the page in sight is read by itself, and only when this moves (R6a-35).
                    version++
                }
            },
            onDismiss = { cancelling = null }
        )
    }
    refused?.let { TellDialog(word(W.documents_title), it, { refused = null }) }
    var told by remember { mutableStateOf<String?>(null) }
    told?.let { TellDialog(word(W.invoice_send_whatsapp), it, { told = null }, height = 400) }
    // The document as the customer will hold it: the phone's design it was made with — the plain layout only
    // if a design could not be drawn.
    fun sheetOf(inv: com.innovation313.roshankhata.data.Invoice, lines: List<com.innovation313.roshankhata.data.InvoiceItem>): java.awt.print.Printable =
        com.innovation313.roshankhata.desktop.invoice.InvoiceDesigns.pages(designs(), inv, lines)?.let { com.innovation313.roshankhata.desktop.invoice.DocumentPrint(it) }
            ?: InvoicePrint(words, rtl, shopName ?: words.text(W.app_name), shopLine, inv, lines)
    // Print a document by id: the saved row and its lines, as the customer will hold them.
    fun print(id: Long) {
        scope.launch {
            val pair = withContext(Dispatchers.IO) { dao.getInvoice(id)?.let { it to dao.invoiceItems(id) } } ?: return@launch
            val sheet = withContext(Dispatchers.IO) { sheetOf(pair.first, pair.second) }
            // Said, not left to be found on the customer's paper.
            if (sheet is InvoicePrint) refused = words.text(W.plain_layout_used)
            StatementPrint.show(sheet, pair.first.invoiceNumber)
        }
    }
    // The phone's "Send on WhatsApp" (InvoicesActivity.sendPdfToCustomer) as far as a computer goes: nothing
    // here can attach a file to a chat, so the PDF is saved and shown chosen in its folder, to be dragged into
    // the customer's chat — opened by his number alone, so no name or amount goes through the browser.
    var sending by remember { mutableStateOf(false) }
    fun sendOnWhatsApp(id: Long) {
        if (sending) return
        scope.launch {
            val pair = withContext(Dispatchers.IO) { dao.getInvoice(id)?.let { it to dao.invoiceItems(id) } } ?: return@launch
            val number = pair.first.customerPhone?.let { com.innovation313.roshankhata.data.WhatsAppNumber.of(it) }
            if (number == null) {
                told = words.text(W.no_phone_number)
                return@launch
            }
            sending = true
            val saved = runCatching {
                withContext(Preview.drawing) {
                    val file = PdfFiles.next(pair.first.invoiceNumber)
                    PdfFiles.write(Sheets.of(sheetOf(pair.first, pair.second)), file)
                    file
                }
            }
            sending = false
            saved.onSuccess { file ->
                showInFolder(file)
                // On the clipboard too (22 Dec 2026): Ctrl+V in the chat in place of dragging; dragging stays the sure way.
                val copied = withContext(Dispatchers.IO) { copyFile(file) }
                val chat = withContext(Dispatchers.IO) { runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI("https://wa.me/$number")) } }
                told = words.text(W.invoice_whatsapp_pc, file.absolutePath) + (if (copied) "\n\n" + words.text(W.pdf_copied_hint) else "") + (chat.exceptionOrNull()?.let { "\n\n" + failText(words, it) } ?: "")
            }.onFailure { DeskKit.note("Save PDF", it); told = pdfNotSaved(words.text(W.pc_pdf_failed, "")) }
        }
    }
    // The step on: the DAO copies the row and its lines into the next kind and marks this one converted
    // (one transaction, an audit row); the new document opens, whatever pill was on.
    fun convert(id: Long, to: String) {
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { dao.convertDocument(id, to) } }
                // The new one opens with its chain playing the step just taken (3 Nov 2026, the owner's mockup).
                .onSuccess { made -> kind = null; justMade = made; chosen = made }
                .onFailure { refused = docFailText(words, it) }
        }
    }
    fun accept(id: Long) {
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { dao.acceptDocument(id) } }
                .onFailure { refused = docFailText(words, it) }
            version++
        }
    }
    /** Edit: a live document opens in the form; one converted or cancelled is told so (the DAO refuses it too). */
    fun edit(id: Long) {
        scope.launch {
            val pair = withContext(Dispatchers.IO) { dao.getInvoice(id)?.let { it to dao.invoiceItems(id) } } ?: return@launch
            if (!com.innovation313.roshankhata.data.DocActions.canEdit(pair.first.status)) refused = words.text(W.doc_locked)
            else editingInvoice = pair
        }
    }
    adding?.let { newKind ->
        val title = if (newKind == com.innovation313.roshankhata.data.DocKind.INVOICE) word(W.add_invoice) else docKindWord(newKind)
        val closeNew = { if (!savingDoc.busy) { adding = null; pasted = emptyList() } }
        AppDialog(onCloseRequest = closeNew, onPreviewKeyEvent = escCloses(closeNew), title = title, state = rememberDialogState(width = fitW(1100.dp), height = fitH(900.dp))) {
            Box(Modifier.fillMaxSize()) {
                InvoiceForm(
                    parties = parties,
                    preview = { inv, lines -> com.innovation313.roshankhata.desktop.invoice.InvoiceDesigns.pages(designs(), inv, lines)?.picture(0, SHARP) },
                    fields = fields,
                    products = rememberProductShelf(dao),
                    kind = newKind,
                    nextNumber = { dao.nextDocNumber(newKind) },
                    startLines = pasted,
                    busy = savingDoc.busy,
                    // The form goes once the document is in the book (RK-250); a failure is said over it, everything typed kept.
                    onSave = { inv, lines ->
                        savingDoc.run(scope) {
                            withContext(Dispatchers.IO) { runCatching { dao.saveInvoiceWithItems(inv, lines) } }
                                .onSuccess { id -> adding = null; pasted = emptyList(); kind = null; justMade = null; chosen = id; print(id) }
                                .onFailure { refused = docFailText(words, it) }
                        }
                    },
                    onCancel = closeNew
                )
            }
        }
    }
    editingInvoice?.let { (inv, lines) ->
        val closeEdit = { if (!savingDoc.busy) editingInvoice = null }
        AppDialog(onCloseRequest = closeEdit, onPreviewKeyEvent = escCloses(closeEdit), title = word(W.edit) wideDot inv.invoiceNumber, state = rememberDialogState(width = fitW(1100.dp), height = fitH(900.dp))) {
            Box(Modifier.fillMaxSize()) {
                InvoiceForm(
                    parties = parties,
                    preview = { i, l -> com.innovation313.roshankhata.desktop.invoice.InvoiceDesigns.pages(designs(), i, l)?.picture(0, SHARP) },
                    existing = inv,
                    existingLines = lines,
                    fields = fields,
                    products = rememberProductShelf(dao),
                    busy = savingDoc.busy,
                    onSave = { updated, newLines ->
                        savingDoc.run(scope) {
                            // The phone's edit: the document and its whole line list, in one transaction; the DAO
                            // keeps its kind, status, source, uid and refuses one no longer live.
                            withContext(Dispatchers.IO) { runCatching { dao.updateInvoiceWithItems(updated.copy(id = inv.id), newLines) } }
                                .onSuccess { editingInvoice = null; version++; print(inv.id) }
                                .onFailure { refused = docFailText(words, it) }
                        }
                    },
                    onCancel = closeEdit
                )
            }
        }
    }
    // List and page side by side (20 Oct redesign): a click opens the document in
    // its own design beside the list, with its actions; it no longer prints at once.
    // The day is watched: left open over the month's end, "this month" went on from the old month's first (R6a-39).
    val monthStart = remember(rememberToday()) { com.innovation313.roshankhata.data.MonthWindow.thisMonth().first }
    // This month's money is the invoices' alone — a quotation, an order or a challan is not a sale, and a
    // cancelled invoice was never one: the one rule (InvoiceSummary.isInvoiceMade, BC-1311) the assistant's cards read too.
    // Each total is the paper's (InvoiceMath through observeInvoicesFrom, BC-1310). The month is the one month rule, the month start
    // up to now (InvoiceSummary.monthMoney, MonthWindow, D15-19, BC-1302): an invoice dated after now is in no month's figure yet.
    val thisMonth by remember(monthStart) { dao.observeInvoicesFrom(monthStart) }.collectAsState(emptyList())
    val monthMoney = com.innovation313.roshankhata.data.InvoiceSummary.monthMoney(thisMonth)
    val shown = invoices
    val invoiceListState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(invoiceListState, invoices.size, kind) {
        androidx.compose.runtime.snapshotFlow { invoiceListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last -> invoiceLimit = com.innovation313.roshankhata.data.ListWindow.grown(invoiceLimit, invoices.size, last) }
    }
    // A document older than the page read so far (a "From Q-…" link, one opened from elsewhere) is read by itself: the
    // newest one stood in its place, with Delete beside it (RK-253). One that is gone gives the choice up.
    var outside by remember { mutableStateOf<com.innovation313.roshankhata.data.InvoiceSummary?>(null) }
    LaunchedEffect(chosen, invoices, version) {
        val id = chosen
        if (id == null || invoices.any { it.id == id }) { outside = null; return@LaunchedEffect }
        val read = loadOrFail("Document") { withContext(Dispatchers.IO) { documentSummary(dao, id) } }
        if (read is LoadState.Ready) { outside = read.value; if (read.value == null) chosen = null }
    }
    val open = openDocument(shown, chosen, outside)
    // A customer's face wears his khata's colours when the book has one party of that name (a document keeps
    // only the name), else colours of its own from the name — never by the row's place (Marhala 4, the audit).
    val faceIds = remember(parties) { parties.groupBy { it.name.trim().lowercase() }.mapValues { (_, same) -> same.singleOrNull()?.id } }
    fun faceId(name: String): Long = faceIds[name.trim().lowercase()] ?: name.trim().lowercase().hashCode().toLong()
    FluentPage(
        word(W.documents_title),
        // This month's invoice money; the count is on the All pill (Marhala 4, the audit: they were said twice).
        word(W.range_this_month) + " " + Format.moneyLtr(monthMoney),
        scroll = false,
        actions = {
            // Invoice settings as an icon with its words as the hover tip (30 Oct 2026, the proof picture): as a
            // worded button it took the title's room and "Documents" read "Docume…" on the laptop.
            IconAction("ic_tile_settings", word(W.invoice_settings_title), { Gates.need(com.innovation313.roshankhata.data.Access.Permission.SETTINGS) { settingFields = true } })
            // The order the owner copied from WhatsApp opens as a new sales order, read against the shop's products
            // (OrderPaste); nothing is saved until he checks it. The clipboard is read only now, when he asks.
            FluentButton(word(W.order_paste), {
                scope.launch {
                    val text = runCatching {
                        java.awt.Toolkit.getDefaultToolkit().systemClipboard.getData(java.awt.datatransfer.DataFlavor.stringFlavor) as? String
                    }.getOrNull()?.trim().orEmpty()
                    if (text.isEmpty()) { refused = words.text(W.order_paste_empty); return@launch }
                    val products = withContext(Dispatchers.IO) { runCatching { dao.productsOnce() }.getOrDefault(emptyList()) }
                    val read = com.innovation313.roshankhata.data.OrderPaste.read(text, products)
                    val lines = read.lines
                    if (lines.isEmpty()) { refused = words.text(W.order_paste_none); return@launch }
                    pasted = lines.map { com.innovation313.roshankhata.data.InvoiceItem(invoiceId = 0, itemName = it.name, quantity = it.quantity, unit = it.unit, rate = it.rate) }
                    adding = com.innovation313.roshankhata.data.DocKind.SALES_ORDER
                    // What made no line is shown to be read (BC-3166), as on the phone.
                    if (read.leftOut.isNotEmpty()) refused = words.text(W.order_paste_check) + "\n\n" + words.text(W.order_paste_left_out) + "\n" + read.leftOut.joinToString("\n") { Format.isolate(it) }
                }
            }, kind = ButtonKind.STANDARD)
            FluentButton(word(W.doc_add), { pickingKind = true }, kind = ButtonKind.ACCENT, icon = "ic_add_plain")
        }
    ) {
        if (!docsRead) LoadBox(LoadState.Reading, onRetry = {}) { }
        else if (invoices.isEmpty() && kind == null && open == null) {
            // The head's Add is the one way in (it was offered twice).
            EmptyState("ic_tile_invoice", word(W.no_invoices), null, Modifier.weight(1f), guest = true)
            return@FluentPage
        }
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // The list as narrow as its rows allow; the document gets the rest (Marhala 4, the audit: small and low).
            val listWidth = (maxWidth * 0.36f).coerceIn(280.dp, 380.dp)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ListCard(Modifier.width(listWidth).fillMaxHeight()) {
                    // The kind pills: All with its count, then the chain's kinds (the row scrolls on a narrow list).
                    PillRow(Modifier.padding(12.dp)) {
                        for (k in DOC_PILLS) {
                            val label = if (k == null) word(W.range_all) dot invoiceCount else docKindWord(k)
                            Chip(label, kind == k) { kind = k }
                        }
                    }
                    Rule()
                    // A kind pill with nothing under it (the book has documents of other kinds).
                    if (shown.isEmpty()) Text(word(W.no_entries_yet), Modifier.padding(16.dp), color = c.textMuted, fontSize = 13.sp)
                    LazyColumn(Modifier.fillMaxSize(), state = invoiceListState) {
                        itemsIndexed(shown, key = { _, it -> it.id }) { _, i ->
                            val on = i.id == open?.id
                            val cancelled = i.status == com.innovation313.roshankhata.data.DocStatus.CANCELLED
                            Row(
                                Modifier.fillMaxWidth().background(eased(if (on) Look.accentTint else androidx.compose.ui.graphics.Color.Transparent))
                                    .press(selected = on) { chosen = i.id; if (i.id != justMade) justMade = null }.padding(end = 12.dp, top = 9.dp, bottom = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.width(3.dp).height(22.dp).background(eased(if (on) Look.accent else androidx.compose.ui.graphics.Color.Transparent), Look.ctl))
                                androidx.compose.foundation.layout.Spacer(Modifier.width(9.dp))
                                Avatar(i.customerName, 34, id = faceId(i.customerName))
                                androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    // A cancelled document is read as a record, not a bill: soft ink, not bold, struck — never faded
                                    // under what can be read (RK-136).
                                    Text(Format.name(i.customerName), color = if (cancelled) c.inkSoft else c.ink, fontSize = 14.sp, fontWeight = if (cancelled) FontWeight.Normal else FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    // The number alone says the kind (Q-, SO-, DC-, INV-).
                                    Text(Format.ltr(i.invoiceNumber) wideDot Format.dateOnly(i.invoiceDate), color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                                androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                                // The amount, and under it the tag that says where the document stands (30 Oct 2026, the
                                // proof picture: beside the number the tag ran under the amount and read "Con").
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    // A challan's paper has no prices: no total here either (BC-3058).
                                    if (com.innovation313.roshankhata.data.DocKind.showsPrices(i.kind)) Text(
                                        Format.money(i.grandTotal), color = if (cancelled) c.inkSoft else c.ink, fontSize = 14.sp, fontWeight = if (cancelled) FontWeight.Normal else FontWeight.SemiBold, maxLines = 1, softWrap = false,
                                        textDecoration = if (cancelled) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                                    )
                                    DocStatusTag(i.status)
                                }
                            }
                            Rule()
                        }
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (open != null) {
                        // The saved row (what was received, if the owner recorded it; the document it came from)
                        // and its pages in its own design.
                        var full by remember(open.id) { mutableStateOf<com.innovation313.roshankhata.data.Invoice?>(null) }
                        var source by remember(open.id) { mutableStateOf<com.innovation313.roshankhata.data.Invoice?>(null) }
                        // Its chain: what it came through, itself, what may follow (DocChain, 3 Nov 2026).
                        var chain by remember(open.id) { mutableStateOf<List<com.innovation313.roshankhata.data.DocChain.Node>>(emptyList()) }
                        var sheets by remember(open.id) { mutableStateOf<Sheets?>(null) }
                        // Could not be read or drawn: said, with Try again; the bar moved for ever (R6a-37).
                        var sheetsFailed by remember(open.id) { mutableStateOf(false) }
                        // The design on show: the saved one until the owner steps through the
                        // phone's ten (only one could be seen before, 20 Oct); Apply keeps it.
                        var look by remember(open.id) { mutableStateOf<Int?>(null) }
                        LaunchedEffect(open, look, version) {
                            sheets = null; sheetsFailed = false
                            val row = withContext(Dispatchers.IO) { runCatching { dao.getInvoice(open.id)?.let { it to dao.invoiceItems(open.id) } }.getOrNull() }
                            full = row?.first
                            source = row?.first?.sourceDocId?.let { withContext(Dispatchers.IO) { runCatching { dao.getInvoice(it) }.getOrNull() } }
                            chain = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.DocChain.of(dao, open.id) }.getOrDefault(emptyList()) }
                            // What Print and WhatsApp send: the design, else the plain layout (sheetOf).
                            sheets = row?.let { (inv, lines) ->
                                withContext(Preview.drawing) { runCatching { Sheets.of(sheetOf(inv.copy(templateId = look ?: inv.templateId), lines)) }.getOrNull() }
                            }
                            sheetsFailed = sheets == null
                        }
                        val status = full?.status ?: open.status
                        val kindNow = full?.kind ?: open.kind
                        // The head and every action stay in sight; the pages take the height left (Marhala 4: the
                        // picture began under a head, a row of buttons and the stepper, its top third in view).
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Avatar(open.customerName, 40, id = faceId(open.customerName))
                            Column(Modifier.weight(1f)) {
                                Text(Format.name(open.customerName), color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        listOfNotNull(docKindWord(kindNow), Format.ltr(open.invoiceNumber), Format.dateOnly(open.invoiceDate), full?.dueDate?.let { word(W.due_date_set, Format.dateOnly(it)) }).dotted("  ·  "),
                                        color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                    DocStatusTag(status)
                                }
                                // The document this one was made from: a click opens it (whatever pill is on).
                                source?.let { from ->
                                    Text(
                                        word(W.doc_converted_from, Format.ltr(from.invoiceNumber)),
                                        Modifier.press { kind = null; justMade = null; chosen = from.id },
                                        color = Look.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                val priced = com.innovation313.roshankhata.data.DocKind.showsPrices(kindNow)
                                if (priced) Text(Format.money(open.grandTotal), color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                // Received is shown only when the owner recorded it on the invoice: nothing
                                // recorded is not the same as nothing paid (Invoice.receivedAmount).
                                full?.receivedAmount?.takeIf { priced }?.let { got ->
                                    Text(word(W.invoice_received_line, Format.moneyLtr(got)), color = c.iOwe, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    // The paper's balance (InvoiceMath: total less received, rounded once; BC-1310).
                                    val due = com.innovation313.roshankhata.data.LineMath.round(open.grandTotal - got)
                                    if (Money.isPositive(due)) Text(word(W.invoice_balance_due_line, Format.moneyLtr(due)), color = c.owedToMe, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                        val live = com.innovation313.roshankhata.data.DocActions.canEdit(status)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            FluentButton(word(W.ledger_pdf_button), { print(open.id) }, kind = ButtonKind.ACCENT, icon = "ic_print")
                            IconAction("ic_action_whatsapp", word(W.invoice_send_whatsapp), { sendOnWhatsApp(open.id) })
                            if (live) {
                                IconAction("ic_edit", word(W.edit), { Gates.edit { edit(open.id) } })
                                IconAction("ic_delete", word(W.delete), { Gates.edit { deletingInvoice = open } }, tint = c.owedToMe)
                            }
                            full?.let { saved ->
                                DesignStepper(
                                    shown = look ?: saved.templateId,
                                    saved = saved.templateId,
                                    onShow = { look = it },
                                    onApply = { t ->
                                        // A manager's PIN and a row in Who did what (22 Dec 2026, the owner's decision).
                                        Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { by ->
                                            scope.launch {
                                                val answer = withContext(Dispatchers.IO) { runCatching { dao.setInvoiceTemplateAudited(saved.id, t, by) } }
                                                val done = answer.getOrDefault(false)
                                                // The picture jumped back and nothing said why (R6a-36).
                                                if (!done) refused = answer.exceptionOrNull()?.let { failText(words, it) } ?: words.text(W.edit_refused_changed)
                                                // Not written (settled meanwhile): what the book holds is shown, not what was asked for.
                                                if (done && full?.id == saved.id) full = saved.copy(templateId = t) else if (!done) look = null
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        // Its chain, the step just taken played once (DocChainStrip draws nothing for a lone document).
                        // Only the owner opening another document ends that (3 Nov 2026, the review: an effect on the open
                        // row cleared it while the list had not yet brought the new document in, so it never played).
                        DocChainStrip(chain, play = justMade == open.id)
                        // Played once, it is an ordinary chain: a later change to it (accepted, cancelled) never plays
                        // the step again.
                        if (justMade == open.id && chain.size >= 2) LaunchedEffect(open.id) {
                            kotlinx.coroutines.delay(DOC_CHAIN_PLAYED_MS)
                            justMade = null
                        }
                        // Where the document goes next, by its status (DocActions): the same three words on the phone.
                        val target = com.innovation313.roshankhata.data.DocActions.convertTarget(kindNow, status)
                        val mayAccept = com.innovation313.roshankhata.data.DocActions.canAccept(kindNow, status)
                        if (target != null || mayAccept || com.innovation313.roshankhata.data.DocActions.canCancel(status)) {
                            PillRow(Modifier.fillMaxWidth()) {
                                if (mayAccept) FluentButton(word(W.doc_accept), { Gates.edit { accept(open.id) } }, icon = "ic_check_plain")
                                if (target != null) FluentButton(word(W.doc_convert_to, docKindWord(target)), { Gates.edit { convert(open.id, target) } }, icon = "ic_chevron_right")
                                if (com.innovation313.roshankhata.data.DocActions.canCancel(status)) FluentButton(word(W.mark_cancelled), { Gates.edit { cancelling = open } }, kind = ButtonKind.DANGER, icon = "ic_close")
                            }
                        }
                        if (sending) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Box(Modifier.weight(1f).fillMaxWidth().clip(Look.ctl).background(Look.subtle).border(1.dp, Look.strokeCard, Look.ctl)) {
                            val pages = sheets
                            if (pages != null) InvoicePages(pages, open.invoiceNumber)
                            else if (sheetsFailed) Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatusText(word(W.sheet_failed), bad = true)
                                FluentButton(word(W.try_again), { version++ })
                            }
                            else LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
                        }
                    }
                }
            }
        }
    }
}

/**
 * An invoice's pages, as many as its design drew (a long invoice's totals are on its second; only the first
 * was shown), one under another, each drawn as sharp as the pane is wide when it scrolls into sight — 1.5 to
 * 3 pixels a point (it was 3 whatever the pane, 18 MB a page). [sheets] is what Print and WhatsApp send.
 */
@Composable
private fun InvoicePages(sheets: Sheets, title: String) {
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val across = constraints.maxWidth - 16 * density
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(sheets.count) { i ->
                val w = sheets.width(i)
                val h = sheets.height(i)
                val scale = (across / w).coerceIn(1.5f, 3f)
                var picture by remember(sheets, i, scale) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
                LaunchedEffect(sheets, i, scale) {
                    picture = withContext(Preview.drawing) { runCatching { sheets.picture(i, scale).toComposeImageBitmap() }.getOrNull() }
                }
                val shape = Modifier.fillMaxWidth().aspectRatio(w / h)
                val pic = picture
                if (pic == null) Box(shape.background(androidx.compose.ui.graphics.Color.White))
                else androidx.compose.foundation.Image(
                    pic, contentDescription = title, modifier = shape,
                    contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.High
                )
            }
        }
    }
}

/**
 * The phone's ten invoice designs, one at a time beside an invoice: ‹ and ›
 * step through them (wrapping round), the name and "3 of 10" between, and
 * Apply when the one on show is not the saved one.
 */
@Composable
fun DesignStepper(shown: Int, saved: Int?, onShow: (Int) -> Unit, onApply: ((Int) -> Unit)? = null, modifier: Modifier = Modifier.fillMaxWidth()) {
    val c = LocalRoshanColors.current
    val names = com.innovation313.roshankhata.desktop.invoice.InvoiceDesigns.NAMES
    val at = names.indexOfFirst { it.first == shown }.coerceAtLeast(0)
    fun step(by: Int) = onShow(names[(at + by + names.size) % names.size].first)
    Row(
        modifier.clip(Look.ctl).background(Look.subtle).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.material3.TextButton({ step(-1) }) { Text("‹", color = c.brandGreenText, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(word(names[at].second), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(word(W.invoice_design_position, at + 1, names.size), color = c.textMuted, fontSize = 12.sp, maxLines = 1)
        }
        if (onApply != null && shown != saved) {
            androidx.compose.material3.TextButton({ onApply(shown) }) { Text(word(W.invoice_more_apply), color = c.brandGreenText, fontWeight = FontWeight.Bold, maxLines = 1) }
        }
        androidx.compose.material3.TextButton({ step(1) }) { Text("›", color = c.brandGreenText, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
    }
}

/** A titled list on a Fluent card (the Figma rhythm), or the empty state with its one action when there is nothing yet. */
/** A list the book hands over by itself, as [RecordList]'s state: [read] is null only before its first answer. */
internal fun readOnce(read: List<*>?): LoadState<*> = if (read == null) LoadState.Reading else LoadState.Ready(Unit)

@Composable
private fun RecordList(
    title: String,
    subtitle: String?,
    empty: Boolean,
    emptyText: String,
    action: Pair<String, () -> Unit>? = null,
    emptyIcon: String = "ic_tile_bills",
    /** Not read yet, or not readable (RK-259); null for a list the book hands over by itself. The empty words are for a list that was read. */
    state: LoadState<*>? = null,
    onRetry: () -> Unit = {},
    /** Hudhud welcomes the owner to it while it is empty ([EmptyState]). */
    guest: Boolean = false,
    /** Under the list, while it has rows. */
    foot: (@Composable () -> Unit)? = null,
    head: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = null,
    rows: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    FluentPage(title, subtitle, scroll = false, actions = {
        action?.let { (label, go) -> FluentButton(label, go, kind = ButtonKind.ACCENT, icon = "ic_add_plain") }
    }) {
        head?.invoke(this)
        if (state != null && state !is LoadState.Ready) LoadBox(state, onRetry) { }
        else if (empty) {
            EmptyState(emptyIcon, emptyText, null, Modifier.weight(1f), guest = guest) {
                action?.let { (label, go) -> FluentButton(label, go, kind = ButtonKind.ACCENT, icon = "ic_add_plain") }
            }
        } else {
            ListCard(Modifier.weight(1f)) {
                ListBox(modifier = Modifier.weight(1f).fillMaxWidth(), content = rows)
            }
            foot?.invoke()
        }
    }
}

/**
 * Stock expiring within the phone's warning window (ExpiryWindow), soonest first; expired in red. Each batch
 * with what is left of it by the one rule (Fefo.expiring, Marhala 3: sold over the counter and the khata,
 * back, written off, never more than the shelf) — the list, its figure and the write-off say the same, and a
 * batch with nothing left is not on it.
 */
@Composable
fun ExpiryPane(dao: KhataDao, onLedgerChanged: () -> Unit = {}) {
    val c = LocalRoshanColors.current
    val words = com.innovation313.roshankhata.words.LocalWords.current
    val today = rememberToday()
    val cutoff = remember(today) { com.innovation313.roshankhata.data.ExpiryWindow.cutoff(System.currentTimeMillis()) }
    var buyersOf by remember { mutableStateOf<Long?>(null) }
    buyersOf?.let { BatchBuyersDialog(dao, it) { buyersOf = null } }
    val scope = rememberSaveScope()
    // Read again whenever stock moves anywhere (a sale here or on the phone, a return, a count) and after a write-off.
    var moved by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { dao.observeBatchMoves().collect { moved++ } }
    var tick by remember { mutableStateOf(0) }
    // "Nothing expires" is said of a list that was read, never of one still being read or not readable (RK-259).
    var state by remember { mutableStateOf<LoadState<List<com.innovation313.roshankhata.data.ExpiringBatch>>>(LoadState.Reading) }
    LaunchedEffect(moved, tick, cutoff) {
        val read = loadOrFail("Expiry") { withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.Fefo.expiring(dao, cutoff) } }
        // A re-read that fails leaves the list last read in sight.
        if (read is LoadState.Ready || state !is LoadState.Ready) state = read
    }
    val batches = (state as? LoadState.Ready)?.value.orEmpty()
    var writingOff by remember { mutableStateOf<com.innovation313.roshankhata.data.ExpiringBatch?>(null) }
    // Who gave their PIN for the write-off (null: the user's own right); the DAO refuses one nobody allowed.
    var writingOffBy by remember { mutableStateOf<String?>(null) }
    // A lot going back to its supplier (the phone's chooser: who bought it, send it back, write it off), and what
    // was said after.
    var returning by rememberSaveable { mutableStateOf<Long?>(null) }
    var told by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    returning?.let { id -> BatchReturnDialog(dao, id, onClose = { returning = null }) { said -> returning = null; told = said to false; tick++; onLedgerChanged() } }
    fun leftWords(b: com.innovation313.roshankhata.data.ExpiringBatch): String =
        com.innovation313.roshankhata.ui.Calc.trim(b.quantity) + com.innovation313.roshankhata.data.UnitWords.label(b.unit).let { u -> if (u.isEmpty()) "" else " $u" }
    writingOff?.let { b ->
        AskDialog(
            word(W.expiry_write_off), word(W.expiry_write_off_confirm, leftWords(b), b.batchNumber?.takeIf { it.isNotBlank() } ?: b.productName),
            word(W.expiry_write_off), danger = true, subtitle = b.productName,
            onConfirm = {
                writingOff = null
                val by = writingOffBy
                // Fefo.writeOff reads the batch again as it writes: what is left at that moment goes, nothing more.
                scope.launch {
                    withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.Fefo.writeOff(dao, b.itemId, b.batchNumber, allowedBy = by) } }
                        .onFailure { told = failText(words, it) to true }
                    tick++
                }
            },
            onDismiss = { writingOff = null }
        )
    }
    // The trace above the list, never a card inside it, and the page's own empty state when nothing expires
    // (25 Oct 2026, the audit: the empty state never showed, and the trace sat in the list as a card in a card).
    RecordList(word(W.expiring_stock), word(W.expiring_subtitle), batches.isEmpty(), word(W.no_expiring), emptyIcon = "ic_tile_expiring",
        state = state, onRetry = { state = LoadState.Reading; tick++ },
        foot = { HudhudGuest(com.innovation313.roshankhata.data.HudhudMoments.Place.DUE, line = word(W.hud_desk_due)) },
        head = { BatchTraceCard(dao) { buyersOf = it }; SaidLine(told?.first, bad = told?.second == true) { told = null } }) {
        items(batches, key = { it.itemId }) { b ->
            ButtonBand(Modifier.fillMaxWidth().press { buyersOf = b.itemId }.padding(horizontal = 16.dp, vertical = 12.dp), gap = 0.dp, start = {
                Column {
                    Text(b.productName, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        (b.batchNumber?.takeIf { it.isNotBlank() }?.let { word(W.batch_label, it) } ?: word(W.batch_none)) wideDot
                            word(W.expiry_left, leftWords(b)),
                        color = c.inkSoft, fontSize = 13.sp
                    )
                    Text(
                        b.billNumber?.takeIf { it.isNotBlank() }?.let { word(W.from_supplier_bill, Format.isolate(b.partyName), it) }
                            ?: word(W.from_supplier, Format.isolate(b.partyName)),
                        color = c.textMuted, fontSize = 12.sp
                    )
                }
            }) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        when {
                            b.hasExpired -> plural(WP.expired_days, -b.daysLeft, -b.daysLeft)
                            b.daysLeft == 0 -> word(W.expires_today)
                            else -> plural(WP.expires_days, b.daysLeft, b.daysLeft)
                        },
                        color = if (b.daysLeft <= 0) c.owedToMe else c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                    Text(Format.dateOnly(b.expiryDate), color = c.textMuted, fontSize = 12.sp)
                    // Every lot can go back to its supplier or be written off, as the phone offers it; expired ones
                    // say so in red above.
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentButton(word(W.return_action), { Gates.edit { returning = b.itemId } }, kind = ButtonKind.SUBTLE)
                        FluentButton(word(W.expiry_write_off), {
                            Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.STOCK_ADJUST) { by -> writingOffBy = by; writingOff = b }
                        }, kind = ButtonKind.DANGER)
                    }
                }
            }
            Rule()
        }
    }
}

/** Who a plan may be made for (RK-002): a customer unless the shop owes him, a supplier only when he owes the shop. */
internal fun mayHavePlan(p: PartyWithBalance): Boolean = if (p.isCustomer) !Money.isNegative(p.balance) else Money.isPositive(p.balance)

/** A refused plan or instalment in the shop's words (RK-002); any other failure is "not saved". */
internal fun planFailText(words: Words, e: Throwable, balance: Double): String =
    if (e is PlanRefused) when (e.why) {
        PlanRefused.Why.YOU_OWE -> words.text(W.plan_you_owe_them, Format.moneyLtr(balance))
        PlanRefused.Why.OWES_NOTHING -> words.text(W.plan_owes_nothing)
        PlanRefused.Why.GONE -> words.text(W.plan_changed_meanwhile)
    } else words.text(W.save_failed_not_saved)

/** Payment plans: paid of total, what is left, the next date (overdue in red); a complete one quiet. */
@Composable
fun PlansPane(dao: KhataDao, parties: List<PartyWithBalance>, words: Words, onLedgerChanged: () -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val savingPlan = rememberSaving()
    val startOfToday = rememberToday()
    fun balanceOf(partyId: Long): Double = parties.firstOrNull { it.id == partyId }?.balance ?: 0.0
    val plansRead by remember { dao.observePlans() }.collectAsState(null)
    val plans = plansRead.orEmpty()
    var adding by rememberSaveable { mutableStateOf(false) }
    var acting by remember { mutableStateOf<com.innovation313.roshankhata.data.PlanProgress?>(null) }
    var paying by rememberSaveable { mutableStateOf<com.innovation313.roshankhata.data.PlanProgress?>(null) }
    var deleting by remember { mutableStateOf<com.innovation313.roshankhata.data.PlanProgress?>(null) }
    // The next payment day being picked (21 Oct 2026): from the plan's actions, or after a payment
    // with the suggested day already chosen. The plan and the day the picker opens on.
    var dating by remember { mutableStateOf<Pair<com.innovation313.roshankhata.data.PlanProgress, Long>?>(null) }
    dating?.let { (p, start) ->
        DayPicker(start, onPick = { day ->
            dating = null
            // Written in Who did what, as the phone's is (RK-036).
            scope.launch { withContext(Dispatchers.IO) { dao.setPlanNextDueAudited(p.id, day) } }
        }, onDismiss = { dating = null }, title = word(W.plan_next_ask, Format.isolate(p.partyName)))
    }
    // The form closes once the plan is in the book; a write that fails keeps it, saying so (17 Nov 2026, L003).
    if (adding) PlanAddDialog(parties, saving = savingPlan.busy, onSave = { plan, failed ->
        savingPlan.run(scope) {
            withContext(Dispatchers.IO) { runCatching { dao.insertPlanAudited(plan) } }
                .onSuccess { adding = false }
                .onFailure { failed(planFailText(words, it, balanceOf(plan.partyId))) }
        }
    }, onCancel = { if (!savingPlan.busy) adding = false })
    // Marking a plan complete changes what is written, so it asks the owner's rule and then the owner (Marhala
    // 4, the audit: neither was asked).
    var closing by remember { mutableStateOf<com.innovation313.roshankhata.data.PlanProgress?>(null) }
    acting?.let { p ->
        // In the app's frame (Marhala 4, the audit: these were Material's dialogs).
        val actions = buildList<Triple<String, Boolean, () -> Unit>> {
            if (!p.isClosed) {
                add(Triple(word(W.record_payment), false) { paying = p })
                add(Triple(word(W.plan_next_change), false) { dating = p to (p.nextDueDate ?: com.innovation313.roshankhata.data.PlanSchedule.suggestNext(null)) })
                if (p.nextDueDate != null) add(Triple(word(W.plan_next_clear), false) {
                    scope.launch { withContext(Dispatchers.IO) { dao.setPlanNextDueAudited(p.id, null) } }
                })
                add(Triple(word(W.close_plan), false) { Gates.edit { closing = p } })
            } else if (Money.isPositive(p.remaining)) {
                // Closed by a wrong click with money still left (RK-129): there was no way back.
                add(Triple(word(W.plan_reopen), false) { Gates.edit { scope.launch { withContext(Dispatchers.IO) { dao.reopenPlanAudited(p.id) } } } })
            }
            add(Triple(word(W.delete_plan), true) { Gates.edit { deleting = p } })
        }
        AppDialog(onCloseRequest = { acting = null }, title = word(W.plan_actions), state = rememberDialogState(width = fitW(440.dp), height = fitH((190 + 49 * actions.size).dp))) {
            DialogFrame(word(W.plan_actions), subtitle = Format.name(p.partyName), onClose = { acting = null }, footer = {
                CancelButton({ acting = null }, kind = ButtonKind.STANDARD)
            }) {
                Column {
                    actions.forEachIndexed { i, (label, removes, go) ->
                        Text(
                            label,
                            Modifier.fillMaxWidth().press(Look.ctl) { acting = null; go() }.padding(horizontal = 8.dp, vertical = 13.dp),
                            color = if (removes) c.owedToMe else c.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium
                        )
                        if (i < actions.lastIndex) Rule()
                    }
                }
            }
        }
    }
    closing?.let { p ->
        AskDialog(
            title = word(W.close_plan),
            subtitle = Format.name(p.partyName),
            // What is being closed, said in figures: a plan with money left can still be marked complete.
            text = word(W.plan_close_confirm, Format.moneyLtr(p.paidSoFar), Format.moneyLtr(p.remaining)),
            confirm = word(W.close_plan),
            onConfirm = {
                closing = null
                scope.launch { withContext(Dispatchers.IO) { dao.closePlanAudited(p.id) } }
            },
            onDismiss = { closing = null }
        )
    }
    paying?.let { p ->
        var amountText by rememberSaveable(p.id) { mutableStateOf(p.installmentAmount?.let { com.innovation313.roshankhata.ui.Calc.trim(it) }.orEmpty()) }
        var note by rememberSaveable(p.id) { mutableStateOf("") }
        // How it came (RK-015): every instalment was booked as drawer cash, so a bank transfer left the drawer "short".
        var method by rememberSaveable(p.id) { mutableStateOf<String?>(PaymentMethod.CASH) }
        var reference by rememberSaveable(p.id) { mutableStateOf("") }
        var problem by remember(p.id) { mutableStateOf<String?>(null) }
        val amount = com.innovation313.roshankhata.ui.Calc.evalMoney(amountText)
        val over = amount != null && Money.isPositive(amount - p.remaining)
        val close = { if (!savingPlan.busy) paying = null }
        fun pay() {
            val a = amount ?: return
            val entryNote = note.trim().ifEmpty { words.text(W.plan_note_prefix) }
            // Closed once it is written (RK-250): it closed first, and a failed write lost the figure.
            savingPlan.run(scope) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        dao.recordPlanPayment(
                            p.id, p.partyId, a, p.paidSoFar, entryNote, note.trim().ifEmpty { null },
                            method = method, reference = PaymentRef.clean(method, reference)
                        )
                    }
                }.onSuccess {
                    paying = null
                    onLedgerChanged()
                    // Still open: the next payment day, the suggestion already chosen (the phone's way).
                    if (Money.isPositive(p.remaining - a)) dating = p to com.innovation313.roshankhata.data.PlanSchedule.suggestNext(p.nextDueDate)
                }.onFailure { problem = planFailText(words, it, balanceOf(p.partyId)) }
            }
        }
        // Esc and the ✕ ask first once the amount or the note differs from how the form opened (L005): it opens on the
        // plan's instalment, which is the app's, not typing.
        val openedAmount = rememberSaveable(p.id) { amountText }
        AppDialog(onCloseRequest = close, dirty = { amountText != openedAmount || note.isNotEmpty() || reference.isNotEmpty() || method != PaymentMethod.CASH }, title = word(W.record_payment_title), state = rememberDialogState(width = fitW(480.dp), height = fitH(560.dp))) {
            DialogFrame(word(W.record_payment_title), subtitle = Format.name(p.partyName), onClose = close, footerStart = { problem?.let { StatusText(it, bad = true) } }, footer = {
                CancelButton(close, kind = ButtonKind.STANDARD, enabled = !savingPlan.busy)
                FluentButton(word(if (over) W.proceed_anyway else W.save), { pay() }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = amount != null && !savingPlan.busy)
            }) {
                Text(word(W.record_payment_help, Format.isolate(p.partyName)), color = c.textMuted, fontSize = 13.sp)
                FluentField(amountText, { amountText = it; problem = null }, Modifier.fillMaxWidth(), label = word(W.amount), prefix = com.innovation313.roshankhata.data.Currency.symbol, big = true,
                    help = amount?.let { Format.money(it) } ?: (if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(amountText)) word(W.amount_no_minus) else " "), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                Text(word(W.payment_method_label), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                PillRow(Modifier.fillMaxWidth()) {
                    PaymentMethod.ALL.forEach { m -> FluentPill(PaymentMethod.label(words, m), m == method) { method = m } }
                }
                if (PaymentRef.applies(method)) FluentField(reference, { reference = it }, Modifier.fillMaxWidth(), label = word(W.pos_reference_hint), ltr = true)
                FluentField(note, { note = it }, Modifier.fillMaxWidth(), label = word(W.note_optional))
                // More than is left: said before Save, still posted in full if the owner goes ahead.
                if (over) Text(word(W.plan_overpay_warning, Format.moneyLtr(p.remaining)), color = c.owedToMe, fontSize = 13.sp)
            }
        }
    }
    deleting?.let { p ->
        AskDialog(
            title = word(W.delete_plan), subtitle = Format.name(p.partyName), text = word(W.delete_plan_confirm), confirm = word(W.delete), danger = true, height = 320,
            onConfirm = {
                deleting = null
                scope.launch { withContext(Dispatchers.IO) { dao.deletePlanAudited(p.id) } }
            },
            onDismiss = { deleting = null }
        )
    }
    // "After the harvest" is an agri shop's instalment; others read the help without it, as on the phone (PlansActivity).
    RecordList(word(W.payment_plans), word(W.plans_subtitle), plans.isEmpty(), state = readOnce(plansRead), emptyText = word(if (LocalTrade.current.seasons) W.no_plans else W.no_plans_general), action = word(W.add_plan) to { adding = true }, emptyIcon = "ic_tile_plans") {
        items(plans, key = { it.id }) { p ->
            Column(
                Modifier.fillMaxWidth().press { acting = p }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // A closed plan is quiet, not faded: its words stay readable and its green "Complete" says it (RK-136).
                    Text(Format.name(p.partyName), Modifier.weight(1f), color = if (p.isClosed) c.inkSoft else c.ink, fontSize = 14.sp, fontWeight = if (p.isClosed) FontWeight.Normal else FontWeight.SemiBold)
                    Text(word(if (p.isClosed) W.plan_closed else W.plan_open), color = if (p.isClosed) c.iOwe else c.ink, fontSize = 13.sp)
                }
                LinearProgressIndicator(
                    progress = { p.percentPaid / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = c.brandGreenText, // brandGreenText: brandGreen stays dark at night (2.08:1 on the night card, 31 Oct 2026)
                    trackColor = c.pageBg
                )
                Text(
                    word(W.plan_paid, Format.moneyLtr(p.paidSoFar), Format.moneyLtr(p.totalAmount)) wideDot
                        word(W.plan_remaining, Format.moneyLtr(p.remaining)),
                    color = c.inkSoft, fontSize = 13.sp
                )
                if (!p.isClosed) {
                    val due = p.nextDueDate
                    // Overdue only with something left to pay (BC-1160): one rule with the bell and the phone's row — and
                    // from the day after its own (RK-145); on the day itself it says today.
                    val overdue = due != null && p.isDueBefore(startOfToday)
                    Text(
                        when {
                            due == null -> word(W.plan_next_due_none)
                            DayMath.startOfDay(due) == startOfToday -> word(W.due_today)
                            overdue -> word(W.plan_overdue, Format.dateOnly(due))
                            else -> word(W.plan_next_due, Format.dateOnly(due))
                        },
                        color = if (overdue) c.owedToMe else c.textMuted, fontSize = 12.sp
                    )
                }
            }
            Rule()
        }
    }
}

/**
 * The phone's bill save (BillsActivity.dispatchSaveBill) on the computer: a
 * new supplier is added first (or one of the same name reused), then the
 * debt, the bill and its lines go in as ONE transaction
 * (KhataDao.insertSupplierBill). On credit the khata gets one "I got" entry
 * (isGiven = false: the shop owes the supplier); paid in cash, nothing; paid
 * another way, the debt and its payment together ([NewBill.paidBy]).
 */
suspend fun saveBill(dao: KhataDao, b: NewBill, words: Words) {
    val partyId = b.supplierId
        ?: dao.findSupplierByName(b.newSupplierName.orEmpty())?.id
        ?: dao.insertPartyAudited(Party(name = b.newSupplierName.orEmpty().trim(), phone = null, isCustomer = false))
    dao.insertSupplierBill(
        entry = if (b.paidCash) null else LedgerEntry(
            partyId = partyId,
            amount = b.total,
            isGiven = false,
            note = b.billNumber?.let { words.text(W.bill_entry_note, it) } ?: b.note,
            entryNumber = ""
        ),
        bill = SupplierBill(
            partyId = partyId,
            billNumber = b.billNumber,
            totalAmount = b.total,
            billDate = b.billDate,
            dueDate = b.dueDate,
            ledgerEntryId = null,
            isPaidInFull = b.paidCash || b.paidBy != null,
            note = b.note
        ),
        items = b.items,
        paidBy = b.paidBy
    )
}

/** [path] (or none) on bill [id], where its kind keeps it; the picture it replaces goes once no book points at it. False: no such bill. */
internal suspend fun setBillPhoto(dao: KhataDao, home: java.io.File, others: suspend () -> Set<String>?, id: Long, path: String?): Boolean =
    Photos.purgingOrphans(dao, home, others) {
        val bill = dao.getBill(id) ?: return@purgingOrphans false
        val entryId = bill.ledgerEntryId
        if (entryId != null) dao.getEntry(entryId)?.let { if (it.billPhotoPath != path) dao.updateEntry(it.copy(billPhotoPath = path)) }
        // A cash bill's own picture; one kept there before the bill went on credit is read first, so it goes with the change.
        val own = if (entryId == null) path else null
        if (bill.photoPath != own) dao.updateBill(bill.copy(photoPath = own))
        true
    }

/** The first six products a file would touch: name, the price now (null: a new one) and the price in the file (null: none). */
internal fun importSample(plan: com.innovation313.roshankhata.data.ProductCsv.Plan): List<Triple<String, Double?, Double?>> =
    (plan.toUpdate.map { (p, r) -> Triple(p.name, p.salePrice, r.salePrice) } + plan.toAdd.map { Triple(it.name, null, it.salePrice) }).take(6)

/** The document to show: the one chosen — in the list, else read by itself ([outside]) — or the newest when none is chosen. Never another in its place. */
internal fun openDocument(
    shown: List<com.innovation313.roshankhata.data.InvoiceSummary>, chosen: Long?, outside: com.innovation313.roshankhata.data.InvoiceSummary?
): com.innovation313.roshankhata.data.InvoiceSummary? =
    if (chosen == null) shown.firstOrNull() else shown.firstOrNull { it.id == chosen } ?: outside?.takeIf { it.id == chosen }

/** One live document as the list's row says it, or null when it is gone. */
internal suspend fun documentSummary(dao: KhataDao, id: Long): com.innovation313.roshankhata.data.InvoiceSummary? {
    val doc = dao.getInvoice(id)?.takeIf { !it.isDeleted } ?: return null
    return com.innovation313.roshankhata.data.InvoiceWithLines(doc, dao.invoiceItems(id)).summary()
}

/**
 * Purchase rates (KMP Phase 7s), the phone's SupplierRatesActivity on the
 * shared SupplierRates: what each supplier charged, product by product, the
 * change on the bill before, and a cheaper supplier lately. "Needs a look"
 * first; All shows everything.
 */
@Composable
fun SupplierRatesPane(dao: KhataDao, reload: Int) {
    val c = LocalRoshanColors.current
    var state by remember { mutableStateOf<LoadState<List<com.innovation313.roshankhata.data.SupplierRates.Row>>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    var watchOnly by remember { mutableStateOf(true) }
    LaunchedEffect(reload, again) {
        state = loadOrFail("Purchase rates") {
            withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.SupplierRates.rows(dao.supplierRateLinesOnce(), System.currentTimeMillis()) }
        }
    }
    val rows = (state as? LoadState.Ready)?.value.orEmpty()
    val shown = if (watchOnly) rows.filter { it.needsLook } else rows
    Column(Modifier.fillMaxSize()) {
        RecordList(word(W.sr_title), word(W.sr_subtitle), shown.isEmpty(), word(if (rows.isEmpty()) W.sr_none else W.sr_nothing_to_watch), emptyIcon = "ic_tile_supplier_rates",
            state = state, onRetry = { state = LoadState.Reading; again++ },
            head = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to W.sr_watch, false to W.filter_type_all).forEach { (watch, label) -> FluentPill(word(label), watch == watchOnly) { watchOnly = watch } }
                }
            }) {
            items(shown) { r ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val unit = com.innovation313.roshankhata.data.UnitWords.label(r.unit).takeIf { it.isNotEmpty() }
                    Text(listOfNotNull(r.name, unit).dotted(), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(word(W.sr_last, Format.moneyLtr(r.last.rate), Format.isolate(r.last.supplierName), com.innovation313.roshankhata.data.DateWords.format("d MMM yyyy", r.last.date)),
                        color = c.inkSoft, fontSize = 13.sp)
                    val pct = Format.percent(kotlin.math.round(kotlin.math.abs(r.percent) * 10.0) / 10.0) + "%" // in the reader's own marks (W2-54)
                    if (r.previous != null && r.change > com.innovation313.roshankhata.data.Money.halfCoin) Text(word(W.sr_up, Format.moneyLtr(r.change), pct), color = c.owedToMe, fontSize = 13.sp)
                    if (r.previous != null && r.change < -com.innovation313.roshankhata.data.Money.halfCoin) Text(word(W.sr_down, Format.moneyLtr(-r.change), pct), color = c.iOwe, fontSize = 13.sp)
                    r.cheaperElsewhere?.let { q ->
                        Text(word(W.sr_cheaper, Format.isolate(q.supplierName), Format.moneyLtr(q.rate), com.innovation313.roshankhata.data.DateWords.format("d MMM yyyy", q.date)),
                            color = c.brandGreenText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Rule()
            }
        }
    }
}

/**
 * Who bought a product (KMP Phase 7w), the phone's ProductCustomersActivity:
 * the same season last year, the last twelve months, or ever (shared
 * SeasonWindow), and Message opens WhatsApp with the phone's "available
 * again" note for that customer, sent only when the owner sends it.
 */
@Composable
private fun ProductBuyers(dao: KhataDao, words: Words, product: com.innovation313.roshankhata.data.Product, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    var choice by remember(product.id) { mutableStateOf(0) }
    var noBrowser by remember(product.id) { mutableStateOf<String?>(null) }
    var state by remember(product.id) { mutableStateOf<LoadState<List<PartyWithBalance>>>(LoadState.Reading) }
    var again by remember(product.id) { mutableStateOf(0) }
    LaunchedEffect(product.id, choice, again) {
        // The names under a window are that window's: the last one's go before the new ones are read.
        state = LoadState.Reading
        val now = System.currentTimeMillis()
        val w = when (choice) {
            0 -> com.innovation313.roshankhata.data.SeasonWindow.sameSeasonLastYear(now)
            1 -> com.innovation313.roshankhata.data.SeasonWindow.lastTwelveMonths(now)
            else -> com.innovation313.roshankhata.data.SeasonWindow.everything(now)
        }
        state = loadOrFail("Product buyers") { withContext(Dispatchers.IO) { dao.customersWhoBought(product.id, w.from, w.to) } }
    }
    // In the app's frame (Marhala 4, the audit): the list takes the dialog's height, faces in the party's colours.
    val title = product.name wideDot word(W.promo_subtitle)
    AppDialog(onCloseRequest = onClose, title = title, state = rememberDialogState(width = fitW(560.dp), height = fitH(620.dp))) {
        DialogFrame(title, onClose = onClose, scroll = false, footer = { FluentButton(word(W.ok), onClose, kind = ButtonKind.STANDARD) }) {
            PillRow {
                listOf(W.window_same_season, W.window_last_year, W.window_ever).forEachIndexed { i, label ->
                    FluentPill(word(label), i == choice) { choice = i }
                }
            }
            val read = state
            val buyers = (read as? LoadState.Ready)?.value.orEmpty()
            noBrowser?.let { StatusText(it, bad = true) }
            if (read !is LoadState.Ready) LoadBox(read, onRetry = { again++ }) { }
            else if (buyers.isEmpty()) Text(word(W.no_promo_customers), color = c.textMuted)
            else ListBox(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(buyers, key = { it.id }) { b ->
                    val number = b.phone?.let { com.innovation313.roshankhata.data.WhatsAppNumber.of(it) }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Avatar(b.name, 32, id = b.id)
                        Column(Modifier.weight(1f)) {
                            Text(Format.name(b.name), color = c.ink, fontWeight = FontWeight.Bold)
                            b.phone?.let { Text(Format.ltr(it), color = c.textMuted, fontSize = 12.sp) }
                        }
                        FluentButton(word(W.promo_send), {
                            val text = words.text(if (DeskFaith.customerWords) W.promo_message else W.promo_message_plain, Format.isolate(b.name), Format.isolate(product.name))
                            noBrowser = runCatching {
                                java.awt.Desktop.getDesktop().browse(java.net.URI("https://wa.me/$number?text=" +
                                    java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")))
                            }.exceptionOrNull()?.let { failText(words, it) }
                        }, kind = ButtonKind.SUBTLE, icon = "ic_action_whatsapp", enabled = number != null)
                    }
                    Rule()
                }
            }
        }
    }
}

/** A new plan: who (from the book), the total to clear, each instalment, the next date, a note. Adds nothing to the balance. */
@Composable
private fun PlanAddDialog(
    parties: List<PartyWithBalance>, saving: Boolean,
    onSave: (com.innovation313.roshankhata.data.PaymentPlan, failed: (String) -> Unit) -> Unit, onCancel: () -> Unit
) {
    val c = LocalRoshanColors.current
    var partyId by rememberSaveable { mutableStateOf<Long?>(null) }
    var total by rememberSaveable { mutableStateOf("") }
    var each by rememberSaveable { mutableStateOf("") }
    var due by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val needParty = word(W.select_party_first)
    val needAmount = word(com.innovation313.roshankhata.ui.Calc.amountWord(total))
    val noMinus = word(W.amount_no_minus)
    // A plan is for money owed to the shop (RK-002: a supplier's instalment was written as money received, and the debt grew).
    val offered = remember(parties) { parties.filter { mayHavePlan(it) } }
    fun save() {
        if (saving) return
        val pid = partyId
        val t = com.innovation313.roshankhata.ui.Calc.evalMoney(total)
        when {
            pid == null -> problem = needParty
            t == null -> problem = needAmount
            // An instalment typed below nought is refused, never saved as no instalment (BC-1392).
            com.innovation313.roshankhata.ui.Calc.typedBelowZero(each) -> problem = noMinus
            else -> {
                onSave(
                    com.innovation313.roshankhata.data.PaymentPlan(
                        partyId = pid, totalAmount = t,
                        installmentAmount = com.innovation313.roshankhata.ui.Calc.evalMoney(each),
                        nextDueDate = due, note = note.trim().ifEmpty { null }
                    )
                ) { why -> problem = why }
            }
        }
    }
    // In the app's frame with Save in its foot (Marhala 4, the audit); the party is picked as on every form,
    // his balance with its side's words (it was a bare figure, which way it ran unsaid).
    // Esc and the ✕ ask first once anything is chosen or typed (L005): the form opens empty.
    AppDialog(onCloseRequest = onCancel, dirty = { partyId != null || total.isNotEmpty() || each.isNotEmpty() || due != null || note.isNotEmpty() },
        title = word(W.add_plan), state = rememberDialogState(width = fitW(560.dp), height = fitH(700.dp))) {
        DialogFrame(word(W.add_plan), onClose = onCancel, footerStart = { problem?.let { StatusText(it, bad = true) } }, footer = {
            CancelButton(onCancel, kind = ButtonKind.STANDARD, enabled = !saving)
            FluentButton(word(W.save), { save() }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !saving)
        }) {
            Text(word(W.plan_dialog_help), color = c.textMuted, fontSize = 12.sp)
            PartyPicker(offered, partyId, { partyId = it; problem = null }, word(W.cheque_party_hint), word(W.cheque_party_hint), Modifier.fillMaxWidth())
            // A plan agreed before the sale is written is allowed, and said (the addendum of 22 Dec 2026).
            if (offered.any { it.id == partyId && Money.isZero(it.balance) }) Text(word(W.plan_owes_nothing), color = c.inkSoft, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FluentField(total, { total = it; problem = null }, Modifier.weight(1f), label = word(W.plan_total_hint), prefix = com.innovation313.roshankhata.data.Currency.symbol,
                    help = com.innovation313.roshankhata.ui.Calc.evalAmount(total)?.let { Format.money(it) } ?: (if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(total)) word(W.amount_no_minus) else " "), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                FluentField(each, { each = it }, Modifier.weight(1f), label = word(W.plan_installment_hint), prefix = com.innovation313.roshankhata.data.Currency.symbol,
                    help = com.innovation313.roshankhata.ui.Calc.evalAmount(each)?.let { Format.money(it) } ?: (if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(each)) word(W.amount_no_minus) else " "), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DateBox(word(W.plan_pick_next_due), due?.let { Format.dateOnly(it) }, word(W.pick_date), { picking = true }, Modifier.weight(1f))
                if (due != null) IconAction("ic_close", word(W.no_due_date), { due = null })
            }
            FluentField(note, { note = it }, Modifier.fillMaxWidth(), label = word(W.note_optional), singleLine = false)
        }
    }
    if (picking) DayPicker(due, onPick = { due = it; picking = false }, onDismiss = { picking = false })
}

/** A filter pill, filled when on. */
@Composable
private fun Chip(text: String, on: Boolean, onClick: () -> Unit) = FluentPill(text, on, onClick = onClick)

/**
 * Pixels per point an invoice is drawn at for the screen: 3, about 1,800 px
 * across an A4 page, so it stays sharp on a 125-150% laptop screen and a wide
 * pane, and is only ever scaled down (the phone draws its preview at 2).
 */
private const val SHARP = 3f

/** How long a convert's chain is the one just made: its step has played (DocChainStrip takes 440 ms) and it is ordinary again. */
private const val DOC_CHAIN_PLAYED_MS = 600L
