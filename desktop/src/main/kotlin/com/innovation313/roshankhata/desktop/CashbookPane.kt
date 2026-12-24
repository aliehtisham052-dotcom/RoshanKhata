package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.lastDigit
import com.innovation313.roshankhata.data.audit
import com.innovation313.roshankhata.data.auditAmount
import com.innovation313.roshankhata.data.AuditAction as AuditActs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.CashEntry
import com.innovation313.roshankhata.data.DayCloseMath
import com.innovation313.roshankhata.data.DrawerFigures
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.PaymentRef
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Cashbook on the computer (KMP Phase 7b): money in and out of the
 * business with no customer attached — rent, wages, a walk-in sale. A
 * separate table from the ledger, as on the phone, so it never changes what
 * anyone owes.
 */
@Composable
fun CashbookPane(
    dao: KhataDao,
    /** The app's folder on this computer, where the receipts' pictures are kept (schema 43). */
    home: java.io.File,
    /** The pictures the other businesses' books point at, so a changed picture is never deleted from under them. */
    otherBooks: suspend () -> Set<String>? = { emptySet() },
    /**
     * Open the day report on this day (a DayCloseMath day number): a Hudhud card for one day's money (17 Nov 2026, the
     * phone opens its day book on that day). Asked as the page's own button asks: REPORTS, a manager's PIN for a cashier.
     */
    startDay: Long? = null,
    /** Told once [startDay] is taken, so a later visit opens as usual. */
    onStartedDay: () -> Unit = {},
    /** Open Close the day at once: the day's list or its notice asked for it. [onStartedClose] is told once it is taken. */
    startClose: Boolean = false,
    onStartedClose: () -> Unit = {}
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val words = com.innovation313.roshankhata.words.LocalWords.current
    // A row's receipt picture (schema 43): shown large with Change and Remove, or chosen for a row that has none.
    var viewingPhoto by remember { mutableStateOf<CashEntry?>(null) }
    var photoProblem by remember { mutableStateOf<String?>(null) }
    val pickTitle = word(W.cash_photo)
    /** [path] (or none) on the row, the old picture deleted once no row of any business points at it. */
    fun setPhoto(id: Long, path: String?) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { Photos.purgingOrphans(dao, home, otherBooks) { dao.setCashPhotoPath(id, path) } }.isSuccess
            }
            if (!ok) photoProblem = words.text(W.photo_save_failed)
        }
    }
    /** The owner picks a picture for row [id]; copied in at once, as the row is already written. */
    fun pickFor(id: Long) {
        val src = Photos.pick(pickTitle) ?: return
        scope.launch {
            val path = withContext(Dispatchers.IO) { Photos.keep(home, src) }
            if (path == null) photoProblem = words.text(W.photo_save_failed) else setPhoto(id, path)
        }
    }
    // The newest page of lines, more as the owner scrolls (23 Oct 2026, the review: every line ever
    // written was read after each write); the count and the figures are the whole table's.
    var limit by remember { mutableStateOf(com.innovation313.roshankhata.data.ListWindow.PAGE) }
    // Today, this week, this month or the whole book (23 Dec 2026, BC-2950, as the phone's chips): the three sums and the list
    // are the period's; the drawer's figure stays the day's own.
    var period by remember { mutableStateOf(com.innovation313.roshankhata.data.PartyWhen.ALL) }
    var page by remember { mutableStateOf(com.innovation313.roshankhata.data.CashPage(emptyList(), 0, 0, true)) }
    var pageRead by remember { mutableStateOf(false) }
    LaunchedEffect(limit, period) { com.innovation313.roshankhata.data.CashTotals.observePage(dao, limit, period).collect { page = it; pageRead = true } }
    val entries = page.rows
    val lineCount by remember { dao.observeCashCount() }.collectAsState(0)
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(listState, page) {
        androidx.compose.runtime.snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last -> limit = com.innovation313.roshankhata.data.ListWindow.grown(limit, page.read, last + page.ahead) }
    }
    // Every live row up to now, re-read on a change and each minute (CashTotals, D15-25, BC-1414), as the phone's screen.
    val totals by remember(period) { com.innovation313.roshankhata.data.CashTotals.observe(dao, period = period) }.collectAsState(0.0 to 0.0)
    val income = totals.first
    val expense = totals.second
    var adding by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val savingLine = rememberSaving()
    // A delete that failed is said as that; only a line a ticket or a return wrote is refused (W2-40).
    var deleteFailed by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CashEntry?>(null) }
    // A line a counter ticket or a return wrote: said where to change it (22 Oct 2026, the review).
    var ownedBy by remember { mutableStateOf<String?>(null) }
    // A written line being corrected (the phone's Edit on a cashbook row): the line and who let a cashier through (L023).
    var editing by rememberSaveable { mutableStateOf<CashEditing?>(null) }
    // The line was binned meanwhile: its correction is not written, and the owner is told.
    var editGone by remember { mutableStateOf(false) }
    var closing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startClose) { if (startClose) { closing = true; onStartedClose() } }
    // The cashbook's sums, the last count and what the drawer should hold: dots for a cashier (H4-13), a PIN for one look.
    val totalsGate = rememberShopFigures()
    if (closing) DayCloseDialog(dao, figuresOpen = totalsGate.open) { closing = false }
    var reporting by remember { mutableStateOf(false) }
    var reportDay by remember { mutableStateOf<Long?>(null) }
    if (reporting) ZReportDialog(dao, startDay = reportDay) { reporting = false; reportDay = null }
    LaunchedEffect(startDay) {
        val day = startDay ?: return@LaunchedEffect
        // Not held to the big-shop tools switch: the owner asked for that day's figures by name, as on the phone.
        Gates.need(com.innovation313.roshankhata.data.Access.Permission.REPORTS) { reportDay = day; reporting = true }
        onStartedDay()
    }
    // The day report is a big-shop tool, as on the counter (25 Oct 2026, the audit: it showed with the tools off).
    var advanced by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        advanced = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.BookSettings.counterAdvanced(dao) }.getOrDefault(false) }
    }

    val last by remember { dao.observeLastDayClose() }.collectAsState(null)
    var viewingCount by rememberSaveable { mutableStateOf(false) }
    last?.let { l -> if (viewingCount) LastCountDialog(dao, l) { viewingCount = false } }
    // What should be in the drawer, by Close the day's rule — Home's "Cash in hand" and the day close's own
    // figure (25 Oct 2026, the audit: the cashbook's net, in every method, was a third "cash" that agreed with
    // neither). Read again when the cashbook or the last count changes.
    var drawer by remember { mutableStateOf<Double?>(null) }
    // A line's way of paying put right, or a cash "I got" from the phone, moves the drawer and none of those sums (R6a-43,
    // BC-3311): any of the book's own tables written reads it again, settled so one sale is one reading.
    var drawerTick by remember { mutableStateOf(0) }
    LaunchedEffect(dao) { dao.observeBellSources().collectLatest { kotlinx.coroutines.delay(300); drawerTick++ } }
    LaunchedEffect(income, expense, last, lineCount, drawerTick) {
        drawer = withContext(Dispatchers.IO) { runCatching { DayCloseMath.drawerByTheBooks(dao).expected }.getOrNull() }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    // At twice the text size on a laptop the figures and the buttons left the list one line of its head: then the whole
    // page scrolls, and the list keeps a height of its own (BC-2586).
    val tight = maxHeight / androidx.compose.ui.platform.LocalDensity.current.fontScale < 340.dp
    FluentPage(
        word(W.cashbook),
        // The COUNTED figure, as the phone says it (8 Nov 2026, the owner's test: it showed the difference, with a "+").
        last?.let { word(W.dayclose_last, Format.dateOnly(it.closedAt), totalsGate.shown(Format.inText(Format.signedIfNegative(it.counted)))) } ?: word(W.cashbook_subtitle),
        scroll = tight,
        actions = {
            // The day's profit and the till's difference are the shop's figures (23 Oct 2026, the review).
            if (advanced) FluentButton(word(W.z_title), { Gates.need(com.innovation313.roshankhata.data.Access.Permission.REPORTS) { reporting = true } }, kind = ButtonKind.STANDARD, icon = "ic_print")
            // A count is a record: it is never binned with the cashbook rows; a wrong one is corrected from here.
            if (last != null) FluentButton(word(W.dayclose_count_title), { totalsGate.ask { viewingCount = true } }, kind = ButtonKind.STANDARD)
            FluentButton(word(W.dayclose_button), { closing = true }, icon = "ic_check_plain")
        }
    ) {
        // The days the chosen period covers stand at the row's end, so a figure is never read as another period's.
        val now = System.currentTimeMillis()
        val from = com.innovation313.roshankhata.data.CashTotals.start(period, now)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillRow(Modifier.weight(1f)) {
                com.innovation313.roshankhata.data.CashTotals.PERIODS.forEach { p ->
                    FluentPill(word(p.word), p == period) {
                        if (p != period) { limit = com.innovation313.roshankhata.data.ListWindow.PAGE; period = p; scope.launch { listState.scrollToItem(0) } }
                    }
                }
            }
            if (from != null) {
                val (first, today) = Format.dateOnly(from) to Format.dateOnly(now)
                Text(if (first == today) today else word(W.range_label, first, today), color = c.inkSoft, fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }
        val net = income - expense
        // The cashbook's own sums say "money" (every method); the drawer's figure is the one that says cash.
        // Every category: a walk-in's refund is money out here, while profit's expenses
        // (cashbookExpensesBetween) leave it out as a return (D9, by design; the phone's Cashbook reads the same two sums).
        // A cashier's click on one of them asks the PIN, as a tap does on the phone.
        val look = if (totalsGate.open) Modifier else Modifier.press { totalsGate.ask() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FigureCard(word(W.cash_in), totalsGate.shown(Format.money(income)), Look.accent, look.weight(1f), icon = "ic_arrow_got", tint = Look.accentTint)
            FigureCard(word(W.cash_out), totalsGate.shown(Format.money(expense)), c.owedToMe, look.weight(1f), icon = "ic_arrow_gave", tint = Look.getTint)
            // With its sign (21 Oct 2026): more out than in printed as a plain, positive figure.
            FigureCard(word(W.cash_net), totalsGate.shown(Format.ltr(Format.signedTotal(net))), if (totalsGate.open && net < 0) c.owedToMe else c.ink, look.weight(1f), icon = "ic_tile_cashbook", tint = Look.subtle)
            FigureCard(
                word(W.z_expected), totalsGate.shown(drawer?.let { Format.ltr(Format.signedIfNegative(it)) } ?: "…"), c.ink, look.weight(1f),
                under = if (last == null) word(W.dayclose_never) else null, icon = "ic_check_plain", tint = Look.warnTint
            )
        }
        // Money in and out as the phone's two coloured buttons (Marhala 4: in the head they pushed its title off).
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WayButton(word(W.cash_income), null, "ic_arrow_got", Look.gotFill, Modifier.weight(1f)) { adding = true }
            WayButton(word(W.cash_expense), null, "ic_arrow_gave", Look.gaveFill, Modifier.weight(1f)) { adding = false }
        }
        val rest = if (tight) Modifier.height(400.dp) else Modifier.weight(1f)
        if (entries.isEmpty()) {
            if (!pageRead) LoadBox(LoadState.Reading, onRetry = {}) { }
            else if (page.read == 0) EmptyState("ic_tile_cashbook", word(W.no_cash_entries), word(W.cashbook_separate_note), rest)
            else EmptyState("ic_tile_cashbook", word(W.no_entries_in_range), null, rest)
        } else ListCard(rest) {
            ListHead(word(W.cashbook), if (period == com.innovation313.roshankhata.data.PartyWhen.ALL) lineCount.toString() else entries.size.toString() + if (page.whole) "" else "+")
            TableHead(listOf(word(W.date_label) to textWide(150), word(W.cash_category_hint) to 0, word(W.amount) to textWide(120), "" to 32, "" to 32, "" to 32), endAligned = setOf(2))
            ListBox(listState, Modifier.weight(1f).fillMaxWidth()) {
                items(entries, key = { it.id }) { e ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(Format.dateTime(e.timestamp), Modifier.width(textWide(150).dp), color = c.textMuted, fontSize = 12.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Column(Modifier.weight(1f)) {
                            // The counter's own categories in the owner's language, as the phone says them (3 Nov 2026 audit, L42).
                            Text(cashCategoryWord(e.category), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            e.note?.takeIf { it.isNotBlank() }?.let { Text(it, color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                        }
                        // A sign as well as a colour: colour alone fails anyone who cannot tell red from green.
                        // Stepped down to fit its column: a figure cut at its end reads as a smaller one (RK-226).
                        MoneyText(
                            (if (e.isIncome) "+ " else "− ") + Format.money(e.amount), if (e.isIncome) Look.accent else c.owedToMe,
                            Modifier.width(textWide(120).dp).lastDigit(), sizes = listOf(14, 12, 11, 10), align = androidx.compose.ui.text.style.TextAlign.End
                        )
                        // Edit (17 Nov 2026, L023 — the phone has had it since): EDIT_BOOK, asked of a manager for a cashier, and
                        // a line a counter ticket or a return wrote says where to change it, before any PIN is typed for nothing.
                        IconAction("ic_edit", word(W.edit), {
                            Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { by ->
                                scope.launch {
                                    val owner = withContext(Dispatchers.IO) { runCatching { dao.cashOwner(e.id) }.getOrNull() }
                                    if (owner != null) ownedBy = owner else editing = CashEditing(e, by)
                                }
                            }
                        }, Modifier.width(32.dp))
                        // The receipt's picture (schema 43): the camera filled when one is kept; a click shows it, or
                        // chooses one for a row that has none (a change to the book: a cashier waits for a manager's PIN).
                        val kept = !e.photoPath.isNullOrBlank()
                        IconAction("ic_camera", word(if (kept) W.view_photo else W.attach_photo), {
                            if (kept) viewingPhoto = e else Gates.edit { pickFor(e.id) }
                        }, Modifier.width(32.dp), filled = kept)
                        IconAction("ic_close", word(W.delete), {
                            Gates.edit {
                                scope.launch {
                                    val owner = withContext(Dispatchers.IO) { runCatching { dao.cashOwner(e.id) }.getOrNull() }
                                    if (owner != null) ownedBy = owner else deleting = e
                                }
                            }
                        }, Modifier.width(32.dp))
                    }
                    Rule()
                }
            }
        }
    }
    }

    adding?.let { way ->
        val cashTyped = remember { mutableStateOf(false) }
        val closeForm = { if (!savingLine.busy) adding = null }
        AppDialog(
            onCloseRequest = closeForm,
            dirty = { cashTyped.value },
            title = word(if (way) W.cash_income else W.cash_expense),
            state = rememberDialogState(width = fitW(480.dp), height = fitH(620.dp))
        ) {
            Box(Modifier.fillMaxSize()) {
                CashForm(
                    dao = dao,
                    income = way,
                    typed = cashTyped,
                    saving = savingLine.busy,
                    onSave = { entry, photo ->
                        savingLine.run(scope) {
                            // The receipt's picture is copied in only now, with the row (a form left leaves nothing).
                            val kept = withContext(Dispatchers.IO) {
                                val path = photo?.let { Photos.keep(home, it) }
                                withPicture(path) { dao.insertCashEntryAudited(entry.copy(photoPath = path)) }
                                photo == null || path != null
                            }
                            adding = null
                            // The money is written; the picture that could not be copied is said, not left to be missed.
                            if (!kept) photoProblem = words.text(W.photo_save_failed)
                        }
                    },
                    onCancel = closeForm
                )
            }
        }
    }
    editing?.let { f ->
        CashEditDialog(
            dao, f.entry, f.by,
            onClose = { editing = null },
            onRefused = { why ->
                editing = null
                if (why == com.innovation313.roshankhata.data.CashEdit.LINKED) {
                    // A ticket or a return wrote it meanwhile: said in the words of whichever it was.
                    scope.launch { ownedBy = withContext(Dispatchers.IO) { runCatching { dao.cashOwner(f.entry.id) }.getOrNull() } ?: "sale" }
                } else editGone = true
            }
        )
    }
    if (editGone) TellDialog(word(W.edit), word(W.save_failed_not_saved), onClose = { editGone = false })
    deleting?.let { e ->
        AskDialog(
            word(W.delete_cash_entry), word(W.delete_cash_confirm), word(W.delete),
            subtitle = cashCategoryWord(e.category) dot Format.ltr(Format.unbroken((if (e.isIncome) "+ " else "− ") + Format.money(e.amount))),
            danger = true,
            onConfirm = {
                deleting = null
                scope.launch {
                    // Checked again inside the delete's own transaction, with its audit row.
                    withContext(Dispatchers.IO) { runCatching { dao.softDeleteOwnCashEntry(e.id, auditAmount(e.amount)) } }
                        .onSuccess { done -> if (!done) ownedBy = withContext(Dispatchers.IO) { runCatching { dao.cashOwner(e.id) }.getOrNull() } ?: "sale" }
                        .onFailure { deleteFailed = true }
                }
            },
            onDismiss = { deleting = null }
        )
    }
    if (deleteFailed) TellDialog(word(W.delete_cash_entry), word(W.cash_delete_failed), onClose = { deleteFailed = false })
    ownedBy?.let { owner ->
        TellDialog(word(W.entry_linked_title), word(if (owner == "return") W.entry_linked_return else W.entry_linked_sale), onClose = { ownedBy = null })
    }
    viewingPhoto?.let { e ->
        PhotoDialog(
            word(W.cash_photo), e.photoPath, onClose = { viewingPhoto = null },
            onChange = { viewingPhoto = null; Gates.edit { pickFor(e.id) } },
            onRemove = { viewingPhoto = null; Gates.edit { setPhoto(e.id, null) } }
        )
    }
    photoProblem?.let { TellDialog(word(W.cash_photo), it, onClose = { photoProblem = null }) }
}

/** A cashbook line being corrected, and [by]: who let a cashier correct it (a manager's PIN), checked again by the DAO. */
private class CashEditing(val entry: CashEntry, val by: String?)

/** Money in or out: an amount (sums allowed, as on the phone's pad), a category, the day and time, how it was paid, a note. */
@Composable
private fun CashForm(dao: KhataDao, income: Boolean, typed: androidx.compose.runtime.MutableState<Boolean>, saving: Boolean, onSave: (CashEntry, java.io.File?) -> Unit, onCancel: () -> Unit) {
    val c = LocalRoshanColors.current
    val words = com.innovation313.roshankhata.words.LocalWords.current
    var isIncome by rememberSaveable { mutableStateOf(income) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    // How the money moved (29 Oct 2026): Cash unless the owner says otherwise, as the khata's "I got" starts —
    // the day's count looks in the drawer only for cash (drawerByTheBooks); a bank or wallet payment carries
    // its reference (CashEntry.paymentRef).
    var method by rememberSaveable { mutableStateOf<String?>(PaymentMethod.CASH) }
    var paymentRef by rememberSaveable { mutableStateOf("") }
    // The receipt's picture (schema 43): the file chosen, copied in when the row is written.
    var photo by rememberSaveable { mutableStateOf<java.io.File?>(null) }
    // When it moved (RK-255: yesterday's rent had to be saved as today's and then edited): null is the moment of Save.
    var at by rememberSaveable { mutableStateOf<Long?>(null) }
    var pickingDay by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    // Everything chosen counts as typing, the picture and the way of paying too (RK-256).
    typed.value = amountText.isNotEmpty() || category.isNotEmpty() || note.isNotEmpty() || paymentRef.isNotEmpty() ||
        method != PaymentMethod.CASH || photo != null || at != null || isIncome != income
    val focus = rememberFocusFirstEmpty(amountText.isNotBlank(), category.isNotBlank())
    var used by remember { mutableStateOf<List<String>>(emptyList()) }
    var problem by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { used = withContext(Dispatchers.IO) { runCatching { dao.cashCategories() }.getOrDefault(emptyList()) } }
    val amount = Calc.evalMoney(amountText)
    val needAmount = word(Calc.amountWord(amountText))     // a figure typed below nought says so (BC-1392)
    val needCategory = word(W.enter_category)

    DialogFrame(
        word(if (isIncome) W.cash_income else W.cash_expense), word(W.cashbook),
        onClose = onCancel,
        footerStart = { problem?.let { StatusText(it, bad = true) } },
        footer = {
            CancelButton(onCancel, enabled = !saving)
            FluentButton(word(W.save), kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !saving, onClick = {
                when {
                    amount == null -> problem = needAmount
                    category.isBlank() -> problem = needCategory
                    else -> onSave(
                        CashEntry(
                            amount = amount,
                            isIncome = isIncome,
                            category = category.trim(),
                            note = note.trim().ifEmpty { null },
                            timestamp = at ?: System.currentTimeMillis(),
                            paymentMethod = method,
                            paymentRef = PaymentRef.clean(method, paymentRef)
                        ),
                        photo
                    )
                }
            })
        }
    ) {
        TwoWay(word(W.cash_income), word(W.cash_expense), isIncome) { isIncome = it }
        FluentField(amountText, { amountText = it; problem = null }, Modifier.fillMaxWidth(), label = word(W.amount), prefix = com.innovation313.roshankhata.data.Currency.symbol, big = true, help = amount?.let { Format.money(it) } ?: (if (Calc.typedBelowZero(amountText)) word(W.amount_no_minus) else " "), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY, focusRequester = focus[0])
        FluentField(category, { category = it; problem = null }, Modifier.fillMaxWidth(), label = word(W.cash_category_hint), focusRequester = focus[1])
        // The owner's own earlier categories, one click each, so they need not retype them.
        if (used.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(used) { u -> val said = cashCategoryWord(u); FluentPill(said, said == category) { category = said; problem = null } } // the counter's own in the owner's words (R6b-32)
            }
        }
        // The day and the time of day, each its own box, as the edit form's.
        val shownAt = at ?: remember { System.currentTimeMillis() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DateBox(word(W.date_label), Format.dateOnly(shownAt), word(W.pick_date), { pickingDay = true }, Modifier.weight(1f))
            DateBox(
                word(W.home_col_time), remember(shownAt) { com.innovation313.roshankhata.data.DateWords.formatter("h:mm a").format(java.util.Date(shownAt)) },
                word(W.pick_time), { pickingTime = true }, Modifier.weight(0.75f)
            )
        }
        Text(word(W.payment_method_label), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        PillRow(Modifier.fillMaxWidth()) {
            PaymentMethod.ALL.forEach { m ->
                FluentPill(PaymentMethod.label(words, m), m == method) { method = if (m == method) null else m }
            }
        }
        if (PaymentRef.applies(method)) {
            FluentField(paymentRef, { paymentRef = it }, Modifier.fillMaxWidth(), label = word(W.pos_reference_hint), ltr = true)
        }
        FluentField(note, { note = it }, Modifier.fillMaxWidth(), label = word(W.note_optional), singleLine = false)
        FormPhoto(word(W.cash_photo), photo) { photo = it }
    }
    if (pickingDay) {
        // The clock time stays when the day changes, and nothing is written ahead of now (dayKeepingTime).
        DayPicker(at ?: System.currentTimeMillis(), onPick = { day -> at = dayKeepingTime(day, at ?: System.currentTimeMillis(), System.currentTimeMillis()); pickingDay = false },
            onDismiss = { pickingDay = false }, latest = System.currentTimeMillis())
    }
    if (pickingTime) TimeOfDayDialog(at ?: System.currentTimeMillis(), onPick = { picked -> at = picked; pickingTime = false }, onDismiss = { pickingTime = false })
}

/**
 * Close the day (galla), the phone's day close: since the last count, the
 * cashbook's money in and out plus khata money marked Cash, what should be
 * in the drawer, and what was counted — over, short or matching. The last
 * count's figure is the next opening.
 *
 * [figuresOpen]: whoever is signed in may read the shop's totals, or a PIN shows them for this look ([ShopFigures.open]),
 * the phone's rule (BalancePrivacy.figuresOpen). Without it the drawer is counted blind.
 */
@Composable
fun DayCloseDialog(dao: KhataDao, figuresOpen: Boolean, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    var figures by remember { mutableStateOf<DrawerFigures?>(null) }
    var opening by rememberSaveable { mutableStateOf("") }
    var counted by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val needCount = word(W.dayclose_need_count)
    val noMinus = word(W.amount_no_minus)
    val needReason = word(W.z_variance_reason)
    val badOpening = word(W.enter_valid_amount) + " — " + word(W.dayclose_opening)
    var problem by remember { mutableStateOf<String?>(null) }
    var opened by rememberSaveable { mutableStateOf("") }
    var read by remember { mutableStateOf<LoadState<Unit>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    LaunchedEffect(again) {
        // The phone's figures, by the one shared rule (DayCloseMath.drawerByTheBooks).
        when (val fig = loadOrFail("Close the day") { withContext(Dispatchers.IO) { DayCloseMath.drawerByTheBooks(dao) } }) {
            is LoadState.Ready -> {
                // The last count is this stretch's opening, as on the phone.
                // Not over an opening he typed himself, brought back with the form after a lock (BC-3310).
                if (opening == opened) { fig.value.last?.let { opening = Calc.trim(it.counted) }; opened = opening }
                figures = fig.value
            }
            else -> read = LoadState.Failed
        }
    }
    // The app's own dialog (Marhala 4): one title and ✕, the figures, and Save waited for — the save ran in the
    // dialog's own scope and was cancelled as the dialog closed, so a count could be lost (25 Oct 2026, the audit).
    val words = com.innovation313.roshankhata.words.LocalWords.current
    val saving = rememberSaving()
    val close = { if (!saving.busy) onClose() }
    AppDialog(onCloseRequest = close, title = word(W.dayclose_title), state = rememberDialogState(width = fitW(520.dp), height = fitH(640.dp))) {
        // A count typed is not lost to a stray Esc (RK-256); the opening it was filled with is not typing.
        FormTyped { !saving.busy && (opening != opened || counted.isNotBlank() || note.isNotBlank()) }
        val f = figures
        if (f == null) {
            DialogFrame(word(W.dayclose_title), onClose = close, footer = { CancelButton(close, kind = ButtonKind.STANDARD) }) {
                LoadBox(read, onRetry = { read = LoadState.Reading; again++ }) { }
            }
        } else {
            // A count or an opening typed below nought is refused and said (BC-1411/1412), as on the phone (Calc.figure).
            // A cashier counts blind (H4-13), as on the phone: not the opening, the books' sums or by how much it differs. A
            // drawer that does not match still asks for its reason on Save.
            val blind = !figuresOpen
            val open = Calc.figure(opening) ?: 0.0
            val expected = f.expectedFrom(open)
            val count = Calc.figure(counted)
            DialogFrame(
                word(W.dayclose_title),
                onClose = close,
                footerStart = { problem?.let { StatusText(it, bad = true) } },
                footer = {
                    CancelButton(close, kind = ButtonKind.STANDARD, enabled = !saving.busy)
                    FluentButton(word(W.save), {
                        if (Calc.typedBelowZero(opening) || Calc.typedBelowZero(counted)) { problem = noMinus; return@FluentButton }
                        // "5o00" was saved as an opening of nothing, and the count then showed a surplus (R6a-44).
                        if (opening.isNotBlank() && Calc.figure(opening) == null) { problem = badOpening; return@FluentButton }
                        val n = count ?: run { problem = needCount; return@FluentButton }
                        // A drawer that does not match the books needs its reason written down (POS Phase 4).
                        if (kotlin.math.abs(com.innovation313.roshankhata.data.DayCloseMath.difference(n, expected)) >= com.innovation313.roshankhata.data.Money.halfCoin && note.isBlank()) {
                            problem = needReason; return@FluentButton
                        }
                        val row = com.innovation313.roshankhata.data.DayClose(
                            // The working day: a drawer counted after midnight is the evening before's (23 Oct 2026).
                            day = com.innovation313.roshankhata.data.DayCloseMath.businessDayOf(f.now),
                            opening = open,
                            cashIn = com.innovation313.roshankhata.data.LineMath.round(f.cbIn + f.kIn),
                            cashOut = com.innovation313.roshankhata.data.LineMath.round(f.cashOut),
                            counted = n,
                            note = note.trim().ifEmpty { null },
                            closedAt = f.now
                        )
                        saving.run(scope) {
                            val saved = withContext(Dispatchers.IO) { runCatching { dao.saveDayClose(row) } }
                            saved.onSuccess { onClose() }.onFailure { problem = failText(words, it) }
                        }
                    }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !saving.busy)
                }
            ) {
                // Which stretch the figures cover, and the first box's question when there was no count before
                // (2 Nov 2026, the phone's dialog; the never-counted drawer now runs from today's start).
                val since = f.last
                Text(if (since == null) word(W.dayclose_since_first) else word(W.dayclose_since_last, Format.dateTime(since.closedAt)),
                    color = c.textMuted, fontSize = 12.sp)
                if (!blind || since == null) FluentField(opening, { opening = it }, Modifier.fillMaxWidth(),
                    label = word(if (since == null) W.dayclose_opening_first else W.dayclose_opening),
                    calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                if (!blind) Text(word(W.dayclose_breakdown, Format.moneyLtr(f.cbIn), Format.moneyLtr(f.kIn), Format.moneyLtr(f.cbOut), Format.moneyLtr(f.kOut), Format.inText(Format.signedIfNegative(expected)), Format.moneyLtr(f.otherOut)),
                    color = c.inkSoft, fontSize = 13.sp)
                Text(word(W.dayclose_help), color = c.textMuted, fontSize = 12.sp)
                FluentField(counted, { counted = it; problem = null }, Modifier.fillMaxWidth(), label = word(W.dayclose_counted), big = true, calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                if (count != null && !blind) {
                    val d = com.innovation313.roshankhata.data.DayCloseMath.difference(count, expected)
                    // Matches, short, more than the books: each on its own wash with a mark that draws itself when
                    // the answer changes (3 Nov 2026, the owner's mockup "Close the day — the difference").
                    val kind = when {
                        com.innovation313.roshankhata.data.Money.isPositive(d) -> DrawerKind.OVER
                        com.innovation313.roshankhata.data.Money.isPositive(-d) -> DrawerKind.SHORT
                        else -> DrawerKind.MATCH
                    }
                    DrawerResult(
                        kind,
                        when (kind) {
                            DrawerKind.OVER -> word(W.dayclose_over, Format.moneyLtr(d))
                            DrawerKind.SHORT -> word(W.dayclose_short, Format.moneyLtr(-d))
                            DrawerKind.MATCH -> word(W.dayclose_match)
                        }
                    )
                }
                FluentField(note, { note = it; problem = null }, Modifier.fillMaxWidth(), placeholder = word(W.dayclose_note_hint))
            }
        }
    }
}

/**
 * The last count in full (8 Nov 2026, the owner's test; the phone's showCountSheet): when, the figure counted, what
 * the books said, the difference, who counted and the note, and the way to correct it. A count is a record of what
 * was physically counted, so it is never deleted; a wrong one is corrected ([CorrectCountDialog]).
 */
@Composable
fun LastCountDialog(dao: KhataDao, close: com.innovation313.roshankhata.data.DayClose, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    var countedBy by remember(close.id) { mutableStateOf<String?>(null) }
    var correcting by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(close.id) { countedBy = withContext(Dispatchers.IO) { runCatching { dao.dayCloseUser(close.id) }.getOrNull() } }
    if (correcting) {
        CorrectCountDialog(dao, close) { correcting = false; onClose() }
        return
    }
    val by = countedBy
    val who = if (by == null || by == com.innovation313.roshankhata.data.Access.OWNER) word(W.access_owner) else Format.name(by)
    AppDialog(onCloseRequest = onClose, title = word(W.dayclose_count_title), state = rememberDialogState(width = fitW(480.dp), height = fitH(340.dp))) {
        DialogFrame(word(W.dayclose_count_title), onClose = onClose, footer = {
            FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD)
            FluentButton(word(W.dayclose_count_correct), { Gates.edit { correcting = true } }, kind = ButtonKind.ACCENT)
        }) {
            Text(
                word(
                    W.dayclose_count_body, Format.dateTime(close.closedAt), Format.inText(Format.signedIfNegative(close.counted)),
                    Format.inText(Format.signedIfNegative(close.expected)), Format.inText(Format.signedTotal(close.difference)), who
                ),
                color = c.ink, fontSize = 14.sp
            )
            close.note?.takeIf { it.isNotBlank() }?.let { Text(it, color = c.inkSoft, fontSize = 13.sp) }
        }
    }
}

/**
 * Correct a count: the right figure and why (the phone's correctCount). The same row is corrected by
 * [KhataDao.correctDayClose], which writes the old figure in Who did what and keeps who closed the day.
 */
@Composable
fun CorrectCountDialog(dao: KhataDao, close: com.innovation313.roshankhata.data.DayClose, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val words = com.innovation313.roshankhata.words.LocalWords.current
    var figure by rememberSaveable { mutableStateOf(Calc.trim(close.counted)) }
    var why by rememberSaveable { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val needCount = word(W.dayclose_need_count)
    val needReason = word(W.dayclose_correct_need_reason)
    val typed = figure != Calc.trim(close.counted) || why.isNotBlank()
    AppDialog(
        onCloseRequest = { if (!saving) onClose() }, title = word(W.dayclose_count_correct), dirty = { typed },
        state = rememberDialogState(width = fitW(480.dp), height = fitH(380.dp))
    ) {
        DialogFrame(
            word(W.dayclose_count_correct), onClose = { if (!saving) onClose() },
            footerStart = { problem?.let { StatusText(it, bad = true) } },
            footer = {
                CancelButton({ if (!saving) onClose() }, kind = ButtonKind.STANDARD, enabled = !saving)
                FluentButton(word(W.save), {
                    val n = Calc.figure(figure) ?: run { problem = words.text(if (Calc.typedBelowZero(figure)) W.amount_no_minus else W.dayclose_need_count); return@FluentButton }
                    if (why.isBlank()) { problem = needReason; return@FluentButton }
                    val note = listOfNotNull(why.trim(), close.note?.takeIf { it.isNotBlank() }).joinToString(" \u00b7 ")
                    saving = true
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) {
                            // The correction keeps who closed the day; who corrected it goes in Who did what (21 Dec 2026 review, L2, BC-1575).
                            runCatching { check(dao.correctDayClose(close.id, com.innovation313.roshankhata.data.LineMath.round(n), note)) { "the count is gone" } }
                        }
                        saving = false
                        saved.onSuccess { onClose() }.onFailure { problem = failText(words, it) }
                    }
                }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !saving)
            }
        ) {
            FluentField(figure, { figure = it; problem = null }, Modifier.fillMaxWidth(), label = word(W.dayclose_correct_amount_hint), big = true,
                calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
            FluentField(why, { why = it; problem = null }, Modifier.fillMaxWidth(), label = word(W.dayclose_correct_reason_hint))
            Text(word(W.dayclose_correct_saved), color = c.textMuted, fontSize = 12.sp)
        }
    }
}

/**
 * The day's figures (POS Phase 4, the Z report): a day picked with ‹ ›,
 * every line summed from the rows (ZReport), printed as an A4 sheet through
 * the app's preview or as a thermal receipt.
 */
@Composable
fun ZReportDialog(
    dao: KhataDao,
    onReceipt: ((List<ThermalReceipt.Line>) -> Unit)? = null,
    /** The day it opens on (a DayCloseMath day number); null: today. */
    startDay: Long? = null,
    onClose: () -> Unit
) {
    val c = LocalRoshanColors.current
    val words = com.innovation313.roshankhata.words.LocalWords.current
    var day by remember { mutableStateOf(startDay ?: com.innovation313.roshankhata.data.DayCloseMath.dayOf(System.currentTimeMillis())) }
    // The figures and the day's every entry (the phone's DayBookScreen draws the same rows) with the day they are of, as one
    // object (RK-211): stepped back a day and printed at once, the sheet wore the new date over the old day's sales.
    var state by remember { mutableStateOf<LoadState<DayFigures>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    LaunchedEffect(day, again) {
        state = LoadState.Reading
        state = loadOrFail("Day report") { withContext(Dispatchers.IO) { DayFigures.of(dao, day) } }
    }
    val loaded = shownDay(state, day)
    val report = loaded?.report
    val rows = loaded?.rows
    /** The entries as the sheet's lines: time, who and what, and the amount. */
    fun entryLines(list: List<com.innovation313.roshankhata.data.DayBook.Row>): List<Pair<String, String>> = list.map { r ->
        (com.innovation313.roshankhata.data.DateWords.formatter("h:mm a").format(java.util.Date(r.at)) + "  " +
            com.innovation313.roshankhata.data.DayBook.whoText(words, r) wideDot com.innovation313.roshankhata.data.DayBook.kindText(words, r)) to Format.money(r.amount)
    }
    // The report in its three blocks, the drawer's figure naming the count it is at (8 Nov 2026, the owner's chat photo:
    // "Sales: 0" over "Sales total", cash of the whole day beside a drawer as of the count). The sheet and the
    // receipt print the blocks too, each under its heading.
    val clock = { t: Long -> com.innovation313.roshankhata.data.DateWords.formatter("h:mm a").format(java.util.Date(t)) }
    fun blocks(r: com.innovation313.roshankhata.data.ZReport) = r.sections(words, { Format.money(it) }, clock)
    fun flat(r: com.innovation313.roshankhata.data.ZReport): List<Pair<String, String>> =
        blocks(r).flatMapIndexed { i, sec -> (if (i == 0) emptyList() else listOf("" to "")) + listOf(sec.title to "") + sec.rows }
    val title = word(W.z_title)
    val dateLine = Format.dateOnly(com.innovation313.roshankhata.data.DayCloseMath.startOf(day) + 12L * 60 * 60 * 1000)
    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = title, state = rememberDialogState(width = fitW(560.dp), height = fitH(700.dp))) {
        DialogFrame(title, subtitle = dateLine, onClose = onClose, footerStart = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // The earlier day: the chevron turned to point back (and mirrored again in RTL, as the next one is).
                IconAction("ic_chevron_right", word(W.previous_day), { day -= 1 }, modifier = Modifier.scale(-1f, 1f))
                // No arrow to a day that has not come (it was there and did nothing).
                if (day < com.innovation313.roshankhata.data.DayCloseMath.dayOf(System.currentTimeMillis())) IconAction("ic_chevron_right", word(W.next_day), { day += 1 })
            }
        }, footer = {
            val r = report
            if (onReceipt != null && r != null) {
                FluentButton(word(W.print_receipt), {
                    onReceipt(listOf(ThermalReceipt.Line(title, 24f, bold = true, centre = true), ThermalReceipt.Line(dateLine, 18f, centre = true), ThermalReceipt.Line("")) +
                        flat(r).map { (k, v) -> if (v.isEmpty()) ThermalReceipt.Line(k, 18f, bold = k.isNotEmpty()) else ThermalReceipt.Line("$k: $v", 18f) })
                }, kind = ButtonKind.STANDARD)
            }
            FluentButton(word(W.pdf_preview), {
                val r2 = report ?: return@FluentButton
                // The day's entries print under its figures, as the page shows them.
                val list = rows.orEmpty()
                StatementPrint.show(LinesPrint(title, dateLine, flat(r2) +
                    listOf(("" to ""), (words.plural(WP.bin_party_entries, list.size, list.size) to "")) + entryLines(list)), title)
            }, kind = ButtonKind.ACCENT, icon = "ic_print", enabled = report != null)
        }) {
            val r = report
            if (r == null) LoadBox(if (state is LoadState.Failed) state else LoadState.Reading, onRetry = { again++ }) { }
            else com.innovation313.roshankhata.screens.FigureColumns(day) { Column {
                blocks(r).forEachIndexed { i, sec ->
                    Text(sec.title, Modifier.padding(top = if (i == 0) 0.dp else 14.dp, bottom = 2.dp), color = c.brandGreenText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    sec.rows.forEach { (k, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(k, Modifier.weight(1f), color = if (k.startsWith("  ")) c.inkSoft else c.ink, fontSize = 14.sp)
                            Text(figureLtr(v), Modifier.lastDigit(1), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                        Rule()
                    }
                }
                if (r.counted == null) Text(word(W.z_no_close), Modifier.padding(top = 8.dp), color = c.textMuted, fontSize = 12.sp)
            } }
            val list = rows
            if (list != null) com.innovation313.roshankhata.screens.FigureColumns(day) { Column {
                Text(plural(WP.bin_party_entries, list.size, list.size), Modifier.padding(top = 14.dp, bottom = 2.dp),
                    color = c.inkSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (list.isEmpty()) Text(word(W.party_no_entries), Modifier.padding(vertical = 8.dp), color = c.textMuted, fontSize = 13.sp)
                list.forEach { e ->
                    com.innovation313.roshankhata.screens.DayBookRow(e)
                    Rule()
                }
            } }
        }
    }
}

/** A day's report with the day it is of: a sheet is headed by [day], never by what the arrows say now (RK-211). */
internal class DayFigures(val day: Long, val report: com.innovation313.roshankhata.data.ZReport, val rows: List<com.innovation313.roshankhata.data.DayBook.Row>) {
    companion object {
        suspend fun of(dao: KhataDao, day: Long): DayFigures {
            val from = DayCloseMath.startOf(day)
            val to = DayCloseMath.startOf(day + 1)
            return DayFigures(day, com.innovation313.roshankhata.data.ZReport.compute(dao, from, to), com.innovation313.roshankhata.data.DayBook.rows(dao, from, to))
        }
    }
}

/** What may be shown and printed while the arrows stand on [asked]: only that day's own figures. */
internal fun shownDay(state: LoadState<DayFigures>, asked: Long): DayFigures? = (state as? LoadState.Ready)?.value?.takeIf { it.day == asked }

/**
 * A sheet of label: figure lines, A4, for a report with no design of its own (the day report).
 *
 * In the app's print face (21 Oct 2026, the nine-language review: it was Java's SANS_SERIF, which
 * stock Windows draws as boxes for Hindi and Bengali), mirrored for a right-to-left language (the
 * label on the reading side, the figure at the far end), and on as many pages as the lines need
 * (it stopped at the foot of the first page and dropped the rest).
 */
class LinesPrint(
    private val title: String,
    private val subtitle: String,
    private val lines: List<Pair<String, String>>,
    private val rtl: Boolean = com.innovation313.roshankhata.ui.BidiPort.isRtlLocale(java.util.Locale.getDefault())
) : java.awt.print.Printable {
    private val pageW = 595.0
    private val left = 60.0
    private val right = 535.0
    private val firstTop = 134.0
    private val step = 20.0
    private val bottom = 790.0
    private val perFirst = ((bottom - firstTop) / step).toInt() + 1
    private val perNext = ((bottom - 80.0) / step).toInt() + 1

    private fun pages(): Int = if (lines.size <= perFirst) 1 else 1 + (lines.size - perFirst + perNext - 1) / perNext

    /** [s] starting at [x] from the reading side, or ending there when [end]. */
    private fun java.awt.Graphics2D.text(raw: String, x: Double, y: Double, end: Boolean = false, widest: Double = 0.0) {
        val s = com.innovation313.roshankhata.data.Digits.forPrint(raw)
        val w = PrintFonts.width(this, s)
        val at = when {
            !rtl && !end -> x
            !rtl && end -> x - w
            rtl && !end -> pageW - x - w
            // The figures end under each other's last digit (BC-2884, BC-2852's rule; the day's report was left out).
            else -> pageW - x + maxOf(0.0, widest - w)
        }
        PrintFonts.draw(this, s, at.toFloat(), y.toFloat())
    }

    override fun print(g: java.awt.Graphics, pf: java.awt.print.PageFormat, pageIndex: Int): Int {
        if (pageIndex >= pages()) return java.awt.print.Printable.NO_SUCH_PAGE
        val g2 = g as java.awt.Graphics2D
        // Like every other sheet (PaperScale): on Letter paper its last rows fell below what a printer reaches.
        PaperScale.apply(g2, pf)
        g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g2.color = java.awt.Color.BLACK
        val face = PrintFonts.family
        var y: Double
        val from: Int
        val count: Int
        if (pageIndex == 0) {
            y = 80.0
            g2.font = java.awt.Font(face, java.awt.Font.BOLD, 20); g2.text(title, left, y); y += 24
            g2.font = java.awt.Font(face, java.awt.Font.PLAIN, 12); g2.text(subtitle, left, y)
            y = firstTop
            from = 0
            count = perFirst
        } else {
            y = 80.0
            from = perFirst + (pageIndex - 1) * perNext
            count = perNext
        }
        g2.font = java.awt.Font(face, java.awt.Font.PLAIN, 12)
        val widest = lines.maxOfOrNull { PrintFonts.width(g2, com.innovation313.roshankhata.data.Digits.forPrint(it.second)) } ?: 0.0
        for ((k, v) in lines.subList(minOf(from, lines.size), minOf(lines.size, from + count))) {
            // The words stop short of their figure: an entry's name and note ran on under its amount.
            val room = right - left - (if (v.isEmpty()) 0.0 else PrintFonts.width(g2, com.innovation313.roshankhata.data.Digits.forPrint(v)).coerceAtLeast(if (rtl) widest else 0.0) + 12.0)
            g2.text(PrintFonts.fit(g2, k, room), left, y)
            g2.text(v, right, y, end = true, widest = widest)
            y += step
        }
        return java.awt.print.Printable.PAGE_EXISTS
    }
}

/** The counter's own cashbook categories in the owner's language; a typed category as typed (the phone's CashAdapter). */
@Composable
internal fun cashCategoryWord(category: String): String = when (category) {
    com.innovation313.roshankhata.data.CashCategory.SALE -> word(W.cash_category_sale)
    com.innovation313.roshankhata.data.CashCategory.RETURN -> word(W.cash_category_return)
    else -> category
}

/** What the counted drawer says against the books. */
enum class DrawerKind { MATCH, SHORT, OVER }

/**
 * The drawer's answer (3 Nov 2026, the phone's ResultMark): the words on the answer's own wash, after a disc with
 * a check, a minus or a plus. The wash eases and the mark is drawn again only when the answer changes kind, so a
 * figure typed digit by digit does not flicker it.
 */
@Composable
fun DrawerResult(kind: DrawerKind, words: String) {
    val c = LocalRoshanColors.current
    val (ink, wash) = when (kind) {
        DrawerKind.MATCH -> Look.accent to Look.accentTint
        DrawerKind.SHORT -> c.owedToMe to Look.getTint
        DrawerKind.OVER -> Look.warn to Look.warnTint
    }
    val shownWash = eased(wash)
    val shownInk = eased(ink)
    val onInk = Look.onAccent
    val p = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(kind) {
        // The first answer arrives too; each later one only when it is a different answer.
        p.snapTo(0f)
        p.animateTo(1f, androidx.compose.animation.core.tween(DeskMotion.ms(380), easing = androidx.compose.animation.core.LinearEasing))
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).background(shownWash, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(28.dp)) {
            val ms = p.value * 380f
            val pop = DeskMotion.EmphasizedDecelerate.transform(motionSeg(ms, 0f, 180f))
            val trace = DeskMotion.Standard.transform(motionSeg(ms, 80f, 320f))
            val r = size.minDimension / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawCircle(ink, radius = r * (0.8f + 0.2f * pop), alpha = pop)
            val s = r * 0.38f
            val sw = 2.6.dp.toPx()
            fun line(a: androidx.compose.ui.geometry.Offset, b: androidx.compose.ui.geometry.Offset) =
                drawLine(onInk, a, b, strokeWidth = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            if (trace > 0f) when (kind) {
                DrawerKind.MATCH -> {
                    val a = androidx.compose.ui.geometry.Offset(cx - s, cy + 0.05f * r)
                    val b = androidx.compose.ui.geometry.Offset(cx - 0.3f * s, cy + 0.65f * s)
                    val t = androidx.compose.ui.geometry.Offset(cx + s, cy - 0.55f * s)
                    val ab = (b - a).getDistance()
                    val bt = (t - b).getDistance()
                    val dist = (ab + bt) * trace
                    if (dist <= ab) line(a, a + (b - a) * (dist / ab))
                    else { line(a, b); line(b, b + (t - b) * ((dist - ab) / bt)) }
                }
                DrawerKind.SHORT -> line(androidx.compose.ui.geometry.Offset(cx - s, cy), androidx.compose.ui.geometry.Offset(cx - s + 2 * s * trace, cy))
                DrawerKind.OVER -> {
                    val k1 = (trace * 2f).coerceAtMost(1f)
                    line(androidx.compose.ui.geometry.Offset(cx - s, cy), androidx.compose.ui.geometry.Offset(cx - s + 2 * s * k1, cy))
                    if (trace > 0.5f) {
                        val k2 = (trace - 0.5f) * 2f
                        line(androidx.compose.ui.geometry.Offset(cx, cy - s), androidx.compose.ui.geometry.Offset(cx, cy - s + 2 * s * k2))
                    }
                }
            }
        }
        Text(words, Modifier.weight(1f), color = shownInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
