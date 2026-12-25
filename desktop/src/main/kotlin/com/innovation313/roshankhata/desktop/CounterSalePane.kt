package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.FigureColumns
import com.innovation313.roshankhata.screens.lastDigit
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.Counter
import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.Currency
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.SaleMath
import com.innovation313.roshankhata.data.ShopTool
import com.innovation313.roshankhata.data.SaleStatus
import com.innovation313.roshankhata.data.SaleSummary
import com.innovation313.roshankhata.data.SaleWithLines
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The counter (POS Phase 1, 21 Oct 2026): one page to ring a sale up on the
 * computer. Scan or type an item on the start side, the ticket's lines under
 * it; the customer, the figures, the payments and the one accent button on
 * the end side, as a till is laid out. The ticket is a [CounterDraft] — the
 * same state the phone's counter draws — and ringing it up is
 * [Counter.post], the one transaction that writes it.
 *
 * Keys, while this page is open (the window hands them here first): F2 the
 * item box, F4 the last line's quantity, F6 the discount, F8 the customer,
 * F9 pays the rest in cash, F12 completes, Ctrl+H holds. Esc clears the box.
 */
@Composable
fun CounterSalePane(
    dao: KhataDao,
    parties: List<PartyWithBalance>,
    words: Words,
    rtl: Boolean,
    shopName: String?,
    currency: String,
    reload: Int,
    onChanged: () -> Unit,
    onReceipt: (ThermalReceipt.Job) -> Unit,
    keys: KeyActions,
    /** How many of this page's receipts went to the printer: each new one is said in a line that goes by itself. */
    printed: Int = 0,
    /** A sale's A4 invoice was made (or found): open it on the Invoices page. */
    onInvoice: (Long) -> Unit = {},
    /** A cash sale rung up without a receipt: the drawer still opens (when it is set to). */
    onDrawer: () -> Unit = {},
    /** This computer's receipt printer (80 mm, logo, drawer), changed in the counter's settings. */
    printer: ThermalReceipt.Settings = ThermalReceipt.Settings(),
    hasLogo: Boolean = false,
    onPrinter: (ThermalReceipt.Settings) -> Unit = {},
    /** The shop's payment QR picture (Business Profile), for the customer's screen. */
    paymentQr: java.io.File? = null,
    /** A posted return as a credit note (NoteDocument, print-only): the window draws it in the shop's design; null offers none. */
    onCreditNote: ((com.innovation313.roshankhata.data.ReturnSummary) -> Unit)? = null,
    /**
     * The open ticket, kept by the window (25 Oct 2026, the audit): a click on the rail, a bell
     * row or F1 used to throw away a half-rung ticket with the page. One per open business.
     */
    draft: CounterDraft = remember { CounterDraft() },
    /** The shop's phone, printed under its name on the receipt; null prints none. */
    shopPhone: String? = null,
    /** Told just before the ticket is written to the book, off the window's thread: the sale's own moment and the ticket as typed ([CounterJournal.posting]). */
    onPosting: (Long, List<String>) -> Unit = { _, _ -> },
    /** A job card whose bill is wanted ([JobsPane]): brought up once, as a held ticket is, then let go. */
    jobToBill: Long? = null,
    onJobTaken: () -> Unit = {}
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    // A void being written, of a sale or a return; and a held ticket being brought back: a second click does nothing.
    val voidWork = rememberSaving()
    val resuming = rememberSaving()
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var onHand by remember { mutableStateOf<Map<Long, Double?>>(emptyMap()) }
    var tick by remember { mutableStateOf(0) }
    var settingUp by remember { mutableStateOf(false) }
    // The weighing scale's labels and the item grid (21 Oct 2026).
    var scaleRule by remember { mutableStateOf(com.innovation313.roshankhata.data.ScaleCode.Rule()) }
    var grid by remember { mutableStateOf(false) }
    // The big-shop tools (BookSettings.counterAdvanced, 24 Oct 2026): shifts, the day report, the customer's
    // screen, the tax box. Hidden is only hidden: the gates and figures behind them do not change.
    var advanced by remember { mutableStateOf(false) }
    // The trades' tools (schema 47): the pieces' numbers on a line, who sold it.
    val tools = LocalTrade.current.tools
    var sellers by remember { mutableStateOf<List<KhataDao.StaffName>>(emptyList()) }
    var findingSerial by remember { mutableStateOf(false) }
    if (findingSerial) SerialFinderDialog(dao) { findingSerial = false }
    // "This number was sold before. Sell it again?", and what goes on with a yes.
    var soldBefore by remember { mutableStateOf<Pair<com.innovation313.roshankhata.data.Serials.Sold, () -> Unit>?>(null) }
    soldBefore?.let { (p, yes) ->
        AskDialog(title = word(W.serial_label), text = word(W.serial_sold_before, Format.ltr(p.serial), Format.ltr(p.saleNumber), p.customer?.let { Format.name(it) } ?: word(W.pos_walk_in)),
            confirm = word(W.serial_sell_again), onConfirm = { soldBefore = null; yes() }, onDismiss = { soldBefore = null })
    }
    com.innovation313.roshankhata.screens.SellerHere(draft, ShopTool.COMMISSION in tools, sellers)
    fun tierOf(id: Long?): String? = parties.firstOrNull { it.id == id }?.priceTier
    var readFailed by remember { mutableStateOf(false) }
    // "When will he pay?" for what goes to the chosen customer's account (the entry editor's DueDialog).
    var choosingDue by remember { mutableStateOf(false) }
    LaunchedEffect(reload, tick, settingUp) {
        // A book that cannot be read for a moment (an antivirus holding the file) says so, and the page stays (RK-051).
        val read = loadOrFail("Counter") { withContext(Dispatchers.IO) {
            advanced = com.innovation313.roshankhata.data.BookSettings.counterAdvanced(dao)
            products = dao.productsOnce()
            sellers = dao.sellersOnce()
            // The book's setting (schema 36): prices with their tax inside or not.
            draft.pricesIncludeTax = com.innovation313.roshankhata.data.BookSettings.isOn(
                dao.settingValue(com.innovation313.roshankhata.data.BookSettings.PRICES_INCLUDE_TAX)
            )
            draft.loyalty = com.innovation313.roshankhata.data.Loyalty.rule(dao)
            scaleRule = com.innovation313.roshankhata.data.ScaleCode.rule(dao)
            // Last, and not caught here: with no stock figure and no "short" warning nothing said why (R6a-07, BC-256).
            onHand = Counter.onHand(dao)
        } }
        if (read is LoadState.Failed) readFailed = true else if (readFailed) readFailed = false
    }
    // The chosen customer's loyalty points, read when they are chosen.
    LaunchedEffect(draft.partyId, draft.loyalty, tick) {
        val id = draft.partyId
        draft.pointsBalance = if (id != null && draft.loyalty != null) withContext(Dispatchers.IO) { runCatching { dao.loyaltyBalance(id) }.getOrDefault(0.0) } else 0.0
    }
    // The customer's screen stays open while the cashier looks at another page once the window draws it
    // (CustomerWindow.Host); until then it is this page's.
    val showingCustomer = CustomerWindow.on
    if (showingCustomer && !CustomerWindow.hosted) CustomerDisplay(draft, shopName ?: words.text(W.app_name), paymentQr) { CustomerWindow.on = false }
    if (settingUp) CounterSettingsDialog(dao, printer, hasLogo, onPrinter) { settingUp = false }
    // Shifts (21 Oct 2026): the person at the counter opens theirs with the float and closes it counted.
    var shifting by remember { mutableStateOf(false) }
    val openShifts by remember { dao.observeOpenShifts() }.collectAsState(emptyList())
    val myShift = openShifts.firstOrNull { it.user == com.innovation313.roshankhata.data.Access.userName }
    if (shifting) {
        // A cashier's shift figures are dots; a manager's or the owner's PIN shows them until this window closes.
        val shiftFigures = rememberShopFigures()
        AppDialog(onCloseRequest = { shifting = false }, onPreviewKeyEvent = escCloses { shifting = false }, title = word(W.shift_title), state = rememberDialogState(width = fitW(560.dp), height = fitH(720.dp))) {
            DialogFrame(word(W.shift_title), onClose = { shifting = false }, scroll = false, footer = {
                FluentButton(word(W.close), { shifting = false }, kind = ButtonKind.STANDARD)
            }) {
                com.innovation313.roshankhata.screens.ShiftScreen(dao, Modifier.fillMaxSize(), lent = shiftFigures.open, onLook = { shiftFigures.ask() }, onChanged = { tick++ })
            }
        }
    }
    val held by remember(tick) { dao.observeHeldSales() }.collectAsState(emptyList())
    // Only the tickets and returns shown (23 Oct 2026, the review: every one ever made was read, again after
    // each ticket); Room re-reads them when sales or returns change, so no re-subscribe on tick.
    val recent by remember { dao.observeRecentSales(8) }.collectAsState(emptyList())
    var allTickets by remember { mutableStateOf(false) }

    var query by remember { mutableStateOf("") }
    var told by remember { mutableStateOf<String?>(null) }
    // The words of the last thing refused or failed: said in red while they stand, whatever the ticket holds.
    var toldBad by remember { mutableStateOf<String?>(null) }
    fun fail(what: String) { told = what; toldBad = what }
    // A write outlives the page (BC-3301): what it was refused for is said here, or by the window once this page is left.
    val here = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    DisposableEffect(Unit) { onDispose { here.set(false) } }
    fun sayFailed(what: String) { if (here.get()) fail(what) else DeskKit.tellFailed(what) }
    // The sale just written (3 Nov 2026): its note with the drawn tick and the change to hand back, until the
    // next ticket begins — an item rung up after it (ring, a scale's label, a free line, a held ticket brought
    // back), never a line count changing: an item scanned while the sale was written stays on the next ticket, and
    // the count's change took the note and its change figure away the moment it came (the review). Each sale draws
    // the tick again (seq).
    var saved by remember { mutableStateOf<SavedSale?>(null) }
    var choosingParty by remember { mutableStateOf(false) }
    var voiding by remember { mutableStateOf<SaleSummary?>(null) }
    var returning by rememberSaveable { mutableStateOf<com.innovation313.roshankhata.screens.ReturnDraft?>(null) }
    var voidingReturn by remember { mutableStateOf<com.innovation313.roshankhata.data.ReturnSummary?>(null) }
    // A return just written and its slip's lines, until the owner prints it or says no.
    var slip by remember { mutableStateOf<Pair<com.innovation313.roshankhata.data.SaleReturn, List<com.innovation313.roshankhata.data.ReturnReceiptText.Line>>?>(null) }
    // Who gave their PIN for the void or return now open (null: the user's own right); the DAO refuses one nobody allowed (23 Oct 2026).
    var voidingBy by remember { mutableStateOf<String?>(null) }
    var returningBy by rememberSaveable { mutableStateOf<String?>(null) }
    var voidingReturnBy by remember { mutableStateOf<String?>(null) }
    val returns by remember { dao.observeRecentReturns(6) }.collectAsState(emptyList())
    var showHeld by remember { mutableStateOf(false) }
    // A held ticket about to be dropped: asked first.
    var dropping by remember { mutableStateOf<SaleSummary?>(null) }
    var reporting by remember { mutableStateOf(false) }
    if (reporting) ZReportDialog(dao, onReceipt = { onReceipt(ThermalReceipt.Job(it)) }) { reporting = false }
    // Who is at the counter (POS Phase 5), and the manager's PIN for what a cashier may not do alone.
    var signingIn by remember { mutableStateOf(false) }
    if (signingIn) SignInDialog(dao) { signingIn = false }
    var override by remember { mutableStateOf<Pair<String, (String) -> Unit>?>(null) }
    override?.let { (what, then) -> OverrideDialog(dao, what, onClose = { override = null }) { by -> then(by) } }
    fun allowed(p: com.innovation313.roshankhata.data.Access.Permission, what: String, then: (String?) -> Unit) {
        if (com.innovation313.roshankhata.data.Access.can(p)) then(null) else override = what to { by -> then(by) }
    }
    /** A failed counter write: the counter's own words where it knows the reason, else the general "not saved" with it. */
    fun counterFail(e: Throwable): String {
        val known = com.innovation313.roshankhata.screens.counterFailWord(e, "")
        return if (known.isEmpty()) failText(words, e) else words.text(known)
    }
    val searchFocus = remember { FocusRequester() }
    val discountFocus = remember { FocusRequester() }
    val qtyFocus = remember { FocusRequester() }

    val matches = remember(query, products) { if (query.isBlank()) emptyList() else CounterDraft.search(products, query) }

    fun ring(p: Product) {
        val line = draft.add(p, onHand[p.id])
        saved = null
        query = ""
        told = line.shortBy?.let { words.text(W.pos_stock_low, Calc.trim(onHand[p.id] ?: 0.0)) }
    }

    // Which match Enter takes: the first until Up or Down moves it, and always the one that is lit (RK-260).
    var lit by remember(query) { mutableStateOf(0) }

    /** Enter in the item box: the one exact barcode, the lit match, or a new free line. */
    fun enterQuery() {
        val q = query.trim()
        if (q.isEmpty()) return
        // By the scanner's own rule: a typed 12-digit code is the 13-digit one without its leading nought (R6a-05).
        val exact = ScanBurst.product(products, q)
        // A weighing scale's label: the item and its weight (or price) in one code, a line of its own.
        val weighed = if (exact == null) com.innovation313.roshankhata.data.ScaleCode.line(q, scaleRule, products) { draft.unitRate(it) } else null
        if (weighed != null) {
            val line = draft.addWeighed(weighed, onHand[weighed.product.id])
            saved = null
            query = ""
            told = line.shortBy?.let { words.text(W.pos_stock_low, Calc.trim(onHand[weighed.product.id] ?: 0.0)) }
            return
        }
        when {
            exact != null -> ring(exact)
            matches.size == 1 -> ring(matches[0])
            matches.isEmpty() && q.any { it.isDigit() } && q.all { it.isDigit() || it == '-' } -> fail(words.text(W.pos_barcode_unknown))
            matches.isEmpty() -> { draft.addFree(q); saved = null; query = ""; told = words.text(W.pos_product_new, q) }
            else -> ring(matches[litRow(lit, matches.size)])
        }
    }

    // The USB scanner, told from typing by its speed (BC-2204): what the boxes held before it is given back.
    val scan = remember { ScanBurst() }
    val beforeScan = remember { arrayOfNulls<CounterBoxes>(1) }
    /** A scanned [code] rung up, wherever the cursor was: its own product, or the scale's label; anything else is said, never guessed. */
    fun scanned(code: String) {
        beforeScan[0]?.putBack()
        beforeScan[0] = null
        val exact = ScanBurst.product(products, code)
        val weighed = if (exact == null) com.innovation313.roshankhata.data.ScaleCode.line(code, scaleRule, products) { draft.unitRate(it) } else null
        when {
            exact != null -> ring(exact)
            weighed != null -> {
                val line = draft.addWeighed(weighed, onHand[weighed.product.id])
                saved = null
                query = ""
                told = line.shortBy?.let { words.text(W.pos_stock_low, Calc.trim(onHand[weighed.product.id] ?: 0.0)) }
            }
            // Left in the item box, so a new product can be given the code from there.
            else -> { query = code; fail(words.text(W.pos_barcode_unknown)) }
        }
        if (printer.beep) Beeper.play(exact != null || weighed != null)
        runCatching { searchFocus.requestFocus() }
    }

    fun problemWords(p: SaleMath.Problem): String = words.text(
        when (p) {
            SaleMath.Problem.NO_LINES -> W.pos_err_no_lines
            SaleMath.Problem.BAD_QUANTITY -> W.pos_err_quantity
            SaleMath.Problem.BAD_RATE -> W.pos_err_rate
            SaleMath.Problem.BAD_DISCOUNT -> W.pos_err_discount
            SaleMath.Problem.BAD_PAYMENT -> W.pos_err_payment
            SaleMath.Problem.BAD_METHOD -> W.pos_err_payment
            SaleMath.Problem.OVERPAID -> W.pos_err_overpaid
            SaleMath.Problem.WALK_IN_UNPAID -> W.pos_err_walk_in_unpaid
            SaleMath.Problem.EMPTY_NAME -> W.pos_err_empty_name
            SaleMath.Problem.RATE_MISSING -> W.pos_err_rate_missing
            SaleMath.Problem.UNREADABLE_DISCOUNT -> W.pos_err_discount_unread
            SaleMath.Problem.BAD_TAX -> W.pos_err_tax
            SaleMath.Problem.UNREADABLE_PAYMENT -> W.pos_err_payment_unread
            SaleMath.Problem.SERIALS_OVER -> W.pos_err_serials_over
            SaleMath.Problem.SERIAL_TWICE -> W.pos_err_serial_twice
            SaleMath.Problem.BAD_WARRANTY -> W.pos_err_warranty
        }
    )

    /**
     * Ring the ticket up. Each check that a cashier may not pass alone waits
     * for its own manager's PIN (21 Oct 2026: one PIN given for a discount
     * also let the ticket past the customer's credit limit unseen): a price
     * changed on the ticket or an item typed in by hand, a discount past the
     * cap (measured on the goods before any discount), the credit limit.
     * While a ticket is being written the buttons and F12 wait, so a double
     * click or a held-down key never posts it twice.
     */
    fun complete(print: Boolean, priceBy: String? = null, discountBy: String? = null, creditBy: String? = null) {
        if (draft.posting) return
        val problem = draft.problem
        if (problem != null) { fail(problemWords(problem)); return }
        val access = com.innovation313.roshankhata.data.Access
        val repriced = draft.repriced
        if (priceBy == null && repriced.isNotEmpty() && !access.can(com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT)) {
            told = words.text(W.pos_price_needs_pin)
            override = words.text(W.pos_price_needs_pin) to { by -> complete(print, by, discountBy, creditBy) }
            return
        }
        // A cashier's discount past the cap waits for a manager's PIN (POS Phase 5).
        val discounts = draft.allDiscounts
        if (discountBy == null && access.discountNeedsOverride(discounts, draft.grossTotal)) {
            told = words.text(W.access_discount_cap, Format.moneyLtr(draft.grossTotal * com.innovation313.roshankhata.data.Access.CASHIER_DISCOUNT_CAP))
            override = words.text(W.pos_discount) to { by -> complete(print, priceBy, by, creditBy) }
            return
        }
        // Past the customer's credit limit (POS Phase 9): a manager's PIN, and the log says so.
        val party = parties.firstOrNull { it.id == draft.partyId }
        val over = draft.creditOver(party?.balance, party?.creditLimit)
        if (over != null && creditBy == null && !access.can(com.innovation313.roshankhata.data.Access.Permission.CREDIT_OVER)) {
            told = words.text(W.pos_credit_limit, Format.moneyLtr(over.first), Format.moneyLtr(over.second))
            override = words.text(W.pos_credit_limit, Format.moneyLtr(over.first), Format.moneyLtr(over.second)) to { by -> complete(print, priceBy, discountBy, by) }
            return
        }
        if (over != null && creditBy == null) told = words.text(W.pos_credit_limit, Format.moneyLtr(over.first), Format.moneyLtr(over.second))
        val change = draft.change
        val priceDetail = if (repriced.isNotEmpty()) draft.repricedDetail() else null
        // A manager's discount and every price that is not the product's own are written down with the sale,
        // in its transaction (22 Oct 2026, the review: written before, they named no sale and stayed when the
        // ticket was then refused). The ticket is taken here, once: what is scanned meanwhile is the next one's.
        val notes = listOfNotNull(
            discountBy?.let { com.innovation313.roshankhata.data.AuditLog(user = it, action = com.innovation313.roshankhata.data.AuditAction.DISCOUNT_OVERRIDE, detail = Format.money(discounts)) },
            priceDetail?.let { com.innovation313.roshankhata.data.AuditLog(user = priceBy ?: access.userName, action = com.innovation313.roshankhata.data.AuditAction.PRICE_CHANGED, detail = it) }
        )
        val ticket = draft.snapshot(notes = notes)
        val typed: List<String> = draft.snapshot()
        draft.posting = true
        // The write lives on the app's own scope and clears the till the moment it is written (8 Nov review L110: F12 then
        // F1 at once left the page's scope, the ticket was written but never cleared, and F12 on return posted it again).
        // And what follows it is not the page's either (23 Dec 2026, R6a-03): F12 then F1 printed no receipt, left the drawer
        // shut and Khata's balances old, and a refusal was never said.
        val cashTaken = ticket.payments.any { it.method == PaymentMethod.CASH && it.amount > 0.0 }
        com.innovation313.roshankhata.data.AppScope.launch(Dispatchers.IO) {
            try {
                val result = writtenThenRead(
                    write = { onPosting(ticket.now, typed); Counter.post(dao, ticket) },
                    onWritten = { withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) { draft.clearAfter(ticket) } }
                ) { id ->
                    val sale = dao.saleWithLines(id)!!
                    // The customer's balance alone (23 Oct 2026, the review: the whole book's balances were summed for it).
                    Triple(sale, sale.sale.partyId?.let { pid -> dao.liveBalance(pid) },
                        com.innovation313.roshankhata.data.Loyalty.onReceipt(dao, sale.sale))
                }
                withContext(Dispatchers.Main) {
                    result.onSuccess { receipt ->
                        // The change to hand back, said with the sale (21 Oct 2026) — on its own gold chip beside a
                        // tick that draws itself since 3 Nov 2026 (SavedSaleNote).
                        told = null
                        // Held on the customer's screen until the next item: it went the moment the sale was written.
                        if (draft.lines.isEmpty()) CustomerWindow.thanks = change
                        if (receipt == null) {
                            // In the book, and its receipt could not be read just now: said as that, and nothing is "not saved".
                            saved = null
                            told = words.text(W.pos_saved_no_receipt)
                            if (cashTaken) onDrawer()
                        } else {
                            val (sale, balance, points) = receipt
                            saved = SavedSale(sale.sale.saleNumber, change, (saved?.seq ?: 0) + 1)
                            // Cash in the drawer: the drawer opens with the receipt, or alone when none is printed.
                            if (print) onReceipt(ThermalReceipt.Job(SaleReceipt.lines(words, shopName ?: words.text(W.app_name), sale, currency, balance, points, shopPhone), cashTaken, direct = true))
                            else if (cashTaken) onDrawer()
                        }
                        tick++
                        onChanged()
                    }.onFailure { e ->
                        val why = when (e) {
                            is Counter.ExpiredStock -> words.text(W.pos_expired_stock, e.item, Calc.trim(e.fresh))
                            is Counter.ShortStock -> words.text(W.pos_short_stock, e.item, Calc.trim(e.onHand))
                            else -> counterFail(e)
                        }
                        // A held ticket another counter rang up meanwhile: this one is no longer held (23 Oct 2026).
                        // A job card keeps its name: let go, a second press would bill the same work again.
                        if (e is com.innovation313.roshankhata.data.CounterRefused && e.why == com.innovation313.roshankhata.data.CounterRefused.Why.HELD_GONE && draft.jobNumber == null) draft.heldId = null
                        if (e is com.innovation313.roshankhata.data.Serials.AlreadySold && here.get()) {
                            told = null
                            soldBefore = e.piece to { draft.soldAgain += e.piece.serial; complete(print, priceBy, discountBy, creditBy) }
                        } else sayFailed(why)
                    }
                }
            } finally {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) { draft.posting = false }
            }
        }
    }

    /** The last bill's receipt again (22 Dec 2026: a torn or faint one meant an A4 invoice), marked as a copy; the drawer stays shut. */
    fun reprint() {
        scope.launch {
            val last = withContext(Dispatchers.IO) { runCatching { dao.newestSaleId()?.let { dao.saleWithLines(it) } } }.getOrElse { fail(failText(words, it)); return@launch }
            if (last == null) { fail(words.text(W.receipt_none_yet)); return@launch }
            // No balance and no points: today's are not what they were when it was made.
            onReceipt(ThermalReceipt.Job(listOf(ThermalReceipt.Line(words.text(W.receipt_copy_mark), 22f, bold = true, centre = true)) +
                SaleReceipt.lines(words, shopName ?: words.text(W.app_name), last, currency, null, null, shopPhone), direct = true))
        }
    }

    var askHold by remember { mutableStateOf(false) }
    /** Park the ticket; it is cleared only once it is safely held (21 Oct 2026: a failed hold lost it). */
    fun hold(sure: Boolean = false) {
        if (draft.lines.isEmpty() || draft.posting) return
        if (!sure && draft.holdLoses) { askHold = true; return }
        draft.posting = true
        // Taken here, on the window's thread, before anything is written (23 Oct 2026, the review).
        val ticket = Counter.holdTicket(draft)
        val typed: List<String> = draft.snapshot()
        // As complete(): F1 right after Ctrl+H left the bill held and on the till too (R6a-02, BC-3301).
        com.innovation313.roshankhata.data.AppScope.launch(Dispatchers.Main) {
            try {
                parkTicket(dao, draft, ticket) { onPosting(ticket.now, typed) }
                    .onSuccess { tick++ }
                    .onFailure { e -> sayFailed(counterFail(e)) }
            } finally {
                draft.posting = false
            }
        }
    }

    // The item box takes the keys as soon as the counter opens, and again after each ticket
    // (21 Oct 2026): a barcode scanner types into whatever has focus, and on opening nothing had it.
    LaunchedEffect(tick) {
        kotlinx.coroutines.delay(150)
        runCatching { searchFocus.requestFocus() }
    }

    // The page's keys, handed over by the window while it is open, and taken back when it goes: they outlived the page, so
    // F12 rang a sale up on the PIN screen (RK-222). A newer page's own keys are left alone.
    val pageKeys = rememberUpdatedState<(KeyEvent) -> Boolean> { e: KeyEvent ->
        // While the payment-day question is open the counter's keys wait (F12 would ring the ticket up under it).
        // Each character passes on to the box it was typed in; only the Enter or Tab that ends a scan is kept here.
        val at = java.awt.EventQueue.getMostRecentEventTime()
        val ends = e.key == Key.Enter || e.key == Key.NumPadEnter || e.key == Key.Tab
        val code = if (e.type == KeyEventType.KeyDown && ends) scan.end(at) else null
        if (e.type == KeyEventType.KeyDown && !ends && !e.isCtrlPressed) {
            val ch = e.utf16CodePoint
            if (ch in 0x21..0xFFEF && ch.toChar().isDefined() && !ch.toChar().isISOControl() && scan.key(ch.toChar(), at)) beforeScan[0] = CounterBoxes.of(draft)
        }
        if (e.type != KeyEventType.KeyDown || choosingDue) false else when {
            code != null -> { scanned(code); true }
            e.key == Key.F2 -> { searchFocus.requestFocus(); true }
            e.key == Key.F4 -> { if (draft.lines.isNotEmpty()) qtyFocus.requestFocus(); true }
            e.key == Key.F6 -> { discountFocus.requestFocus(); true }
            e.key == Key.F8 -> { choosingParty = true; true }
            e.key == Key.F9 -> { draft.payRestInCash(); true }
            e.key == Key.F12 -> { complete(false); true }
            e.isCtrlPressed && e.key == Key.H -> { hold(); true }
            e.isCtrlPressed && e.isShiftPressed && e.key == Key.P -> { reprint(); true }
            else -> false
        }
    }
    DisposableEffect(keys) {
        val own: (KeyEvent) -> Boolean = { pageKeys.value(it) }
        keys.page = own
        onDispose { if (keys.page === own) keys.page = null }
    }

    var askClear by remember { mutableStateOf(false) }
    fun clearTicket() { draft.clear(); told = null; saved = null }
    if (askClear) AskDialog(
        title = word(W.pos_clear), text = plural(WP.clear_ticket_ask, draft.lines.size, draft.lines.size), confirm = word(W.pos_clear), danger = true,
        onConfirm = { askClear = false; clearTicket() }, onDismiss = { askClear = false }
    )

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    val narrow = maxWidth < 1000.dp
    // A laptop's short window (1366x768 at 125%, about 590 dp under the header): the recent strip shrinks
    // and the end side keeps its button in sight (25 Oct 2026, the audit: the ticket had one line, Complete sale
    // sat below the fold).
    val short = maxHeight < 700.dp
    // Large text or a small window: a line's name stands over its boxes, whose figures could not be read (D10, BC-2584).
    val stacked = ticketStacks((maxWidth - (if (narrow) 344.dp else 424.dp)).value, androidx.compose.ui.platform.LocalDensity.current.fontScale)
    Row(Modifier.fillMaxSize().padding(horizontal = if (narrow) 16.dp else 24.dp, vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(if (narrow) 12.dp else 16.dp)) {
        // ---- The start side: the item box and the ticket ----
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The counter's settings sit with Hold and Clear in the head (Marhala 4, the laptop: alone on a row of
            // their own they took a line of the ticket).
            PageHeader(word(W.pos_title), word(W.pos_keys_help), actions = {
                FluentButton(word(W.pos_hold), { hold() }, kind = ButtonKind.STANDARD, enabled = draft.lines.isNotEmpty())
                FluentButton(word(W.pos_clear), { if (draft.lines.size >= 2) askClear = true else clearTicket() }, kind = ButtonKind.SUBTLE, enabled = !draft.isEmpty)
                if (recent.isNotEmpty()) IconAction("ic_print", word(W.receipt_reprint) + " (Ctrl+Shift+P)", { reprint() })
                IconAction("ic_tune", word(W.counter_settings), { Gates.need(com.innovation313.roshankhata.data.Access.Permission.SETTINGS) { settingUp = true } })
            })
            val access = com.innovation313.roshankhata.data.Access
            // Who is at the counter: with the big-shop tools, or wherever counter mode is on or someone signed in.
            val showWho = advanced || access.counterMode || access.current != null
            val showShift = advanced || access.counterMode || myShift != null
            // The row of the counter's own tools, only when one of them is there to show.
            if (showWho || held.isNotEmpty() || advanced || showShift || showingCustomer || ShopTool.SERIALS in tools) Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                if (showWho) FluentPill(access.current?.let { Format.name(it.name) } ?: word(W.access_owner), access.current != null) { signingIn = true }
                if (held.isNotEmpty()) FluentButton(words.text(W.pos_held_tickets, held.size), { showHeld = true }, kind = ButtonKind.STANDARD)
                // The day's profit and the till's difference are the shop's figures (23 Oct 2026, the review).
                if (advanced) FluentButton(word(W.z_title), { Gates.need(com.innovation313.roshankhata.data.Access.Permission.REPORTS) { reporting = true } }, kind = ButtonKind.SUBTLE)
                // The shift on this counter: who has it open, or that none is (a counter in counter mode should have one).
                if (showShift) FluentButton(
                    if (myShift != null) word(W.shift_title) else word(W.shift_none), { shifting = true },
                    kind = if (myShift == null && access.counterMode) ButtonKind.STANDARD else ButtonKind.SUBTLE
                )
                if (ShopTool.SERIALS in tools) FluentButton(word(W.serial_find), { findingSerial = true }, kind = ButtonKind.SUBTLE)
                if (advanced || showingCustomer) FluentButton(word(W.cd_title), { CustomerWindow.on = !CustomerWindow.on }, kind = if (showingCustomer) ButtonKind.STANDARD else ButtonKind.SUBTLE)
            }
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FluentField(
                        query, { query = it }, Modifier.weight(1f).focusRequester(searchFocus)
                            .onPreviewKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown) false
                                else if (e.key == Key.Enter || e.key == Key.NumPadEnter) { enterQuery(); true }
                                else if (matches.isNotEmpty() && e.key == Key.DirectionDown) { lit = litRow(lit + 1, matches.size); true }
                                else if (matches.isNotEmpty() && e.key == Key.DirectionUp) { lit = litRow(lit - 1, matches.size); true }
                                else if (e.key == Key.Escape) { query = ""; true } else false
                            },
                        placeholder = word(W.pos_search_hint), leadingIcon = "ic_search",
                        trailing = { KeyCap("F2") }
                    )
                    // The ticket or the item grid, beside the box (Marhala 4: on a row of their own they took a line).
                    if (products.isNotEmpty()) {
                        FluentPill(word(W.pos_ticket) + if (draft.lines.isNotEmpty()) " (" + draft.lines.size + ")" else "", !grid) { grid = false }
                        FluentPill(word(W.pos_items), grid) { grid = true }
                    }
                }
                if (matches.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(max = 260.dp).card().verticalScroll(rememberScrollState())) {
                        matches.forEachIndexed { i, p ->
                            val stock = onHand[p.id]
                            val on = i == litRow(lit, matches.size)
                            Row(
                                Modifier.fillMaxWidth().background(if (on) Look.accentTint else androidx.compose.ui.graphics.Color.Transparent).press(selected = on) { ring(p) }.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(Format.name(p.name), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(p.company, p.barcode?.let { Format.ltr(it) }, stock?.let { "${Calc.trim(it)} ${com.innovation313.roshankhata.data.UnitWords.label(p.defaultUnit)}".trim() }).dotted(),
                                        color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                                // The price the ticket will charge, by its own rule (a credit price alone showed none to a walk-in).
                                CounterDraft.priceOf(p, draft.hasParty, draft.tier)?.let {
                                    Text(Format.money(it), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                }
                            }
                            if (i < matches.lastIndex) Rule()
                        }
                    }
                }
            }
            // The item grid over the ticket: tiles to tap, the lines still in sight under them.
            if (grid) ItemGridPane(products, onHand, draft, onPick = { ring(it) }, modifier = Modifier.fillMaxWidth().weight(0.55f))
            ListCard(Modifier.fillMaxWidth().weight(if (grid) 0.45f else 1f)) {
                // On a laptop the ticket has about 537 dp: the rate and the total need more of it than the quantity (D10).
                val cols = if (narrow) listOf(4.2f, 1.8f, 2.3f, 1.8f, 2.9f) else listOf(5f, 2f, 2f, 2f, 2f)
                WeightedHead(listOf(word(W.pos_col_item) to cols[0], word(W.pos_col_qty) to cols[1], word(W.pos_col_rate) to cols[2], word(W.pos_discount) to cols[3], word(W.pos_col_total) to cols[4], "" to 1f).drop(if (stacked) 1 else 0), endAligned = setOf(if (stacked) 3 else 4))
                if (draft.lines.isEmpty()) {
                    // An empty till says how the counter is used (24 Oct 2026, the phone's three lines).
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        com.innovation313.roshankhata.screens.CounterHowTo(Modifier.padding(24.dp))
                    }
                } else {
                    FigureColumns { LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        itemsIndexed(draft.lines, key = { _, l -> l.key }) { i, line ->
                            val goods: @Composable (Modifier) -> Unit = { m ->
                                Column(m) {
                                    if (line.productId == null) {
                                        FluentField(line.name, { line.name = it }, Modifier.fillMaxWidth(), placeholder = LocalTrade.current.itemHint())
                                    } else {
                                        Text(Format.name(line.name), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val under = listOfNotNull(
                                            com.innovation313.roshankhata.data.UnitWords.label(line.unit).takeIf { it.isNotEmpty() }, line.shortBy?.let { words.text(W.pos_stock_low, Calc.trim(line.onHand ?: 0.0)) },
                                            line.taxRate?.takeIf { it > 0.0 }?.let { word(W.pos_tax) + ": " + Calc.trim(it) }
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (under.isNotEmpty()) Text(under.dotted(), Modifier.weight(1f, fill = false), color = if (line.shortBy != null) c.owedToMe else c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            // A product also sold by the pack (schema 36): the line switches between the two.
                                            if (line.canSwitchUnit) Text(
                                                "⇄ " + words.text(W.pos_sell_by, line.otherUnit.orEmpty()),
                                                Modifier.press { line.product?.let { line.switchUnit(draft.unitRate(it), draft.tier) } }.padding(horizontal = 4.dp),
                                                color = Look.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            val boxes: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                                // Each box named by its column, in sight while it is empty and spoken always (RK-284). Enter goes back
                                // to the item box: a scan after a typed quantity went into the quantity.
                                FluentField(line.qty, { line.qty = it }, Modifier.weight(cols[1]).then(if (i == draft.lines.lastIndex) Modifier.focusRequester(qtyFocus) else Modifier)
                                    .onPreviewKeyEvent { e -> if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) { searchFocus.requestFocus(); true } else false },
                                    placeholder = word(W.pos_col_qty), calc = com.innovation313.roshankhata.screens.CalcKind.QUANTITY)
                                FluentField(line.rate, { line.rate = it }, Modifier.weight(cols[2]), placeholder = word(W.pos_col_rate), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                                FluentField(line.discount, { line.discount = it }, Modifier.weight(cols[3]), placeholder = word(W.pos_discount), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                                MoneyText(Format.money(line.total), c.ink, Modifier.weight(cols[4]).lastDigit(), sizes = listOf(14, 12, 11, 10), align = androidx.compose.ui.text.style.TextAlign.End)
                                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                                    IconAction("ic_close", word(W.delete), { draft.remove(line) })
                                }
                            }
                            val room = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                            if (stacked) Column(room, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                goods(Modifier.fillMaxWidth())
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { boxes() }
                            } else Row(room, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                goods(Modifier.weight(cols[0]))
                                boxes()
                            }
                            // The pieces' numbers and their warranty (schema 47); a line that has one shows it whatever the switch says.
                            if (line.serials.isNotBlank() || (ShopTool.SERIALS in tools && line.product?.isService != true)) Row(
                                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FluentField(line.serials, { line.serials = it }, Modifier.weight(3f), placeholder = word(W.serial_label), singleLine = false,
                                    error = if (line.serialsOver) word(W.pos_err_serials_over) else null)
                                FluentField(line.warranty, { line.warranty = it }, Modifier.weight(1f), placeholder = word(W.warranty_months), error = if (line.warrantyUnreadable) word(W.pos_err_warranty) else null)
                            }
                            Rule()
                        }
                    } }
                }
            }
            // The day's tickets and returns in their own scrolling strip, so on a laptop they never
            // squeeze the ticket being rung up (21 Oct 2026, the critical review).
            val voidSale = { s: SaleSummary -> allowed(com.innovation313.roshankhata.data.Access.Permission.VOID, words.text(W.pos_void) + " " + s.saleNumber) { by -> voidingBy = by; voiding = s } }
            val returnSale = { s: SaleSummary ->
                allowed(com.innovation313.roshankhata.data.Access.Permission.RETURN, words.text(W.pos_return) + " " + s.saleNumber) { by ->
                    returningBy = by
                    scope.launch {
                        val full = withContext(Dispatchers.IO) { dao.saleWithLines(s.id) } ?: return@launch
                        val back = withContext(Dispatchers.IO) { dao.returnedOfSale(s.id) }.associate { it.saleItemId to it.qty }
                        val creditedBefore = withContext(Dispatchers.IO) { dao.returnedTotalOfSale(s.id) }
                        val serialsBack = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.Serials.backOf(dao, full.items) }
                        returning = com.innovation313.roshankhata.screens.ReturnDraft(full, back, creditedBefore, serialsBack, withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.Serials.piecesOf(dao, full.items) })
                    }
                }
            }
            // The ticket as an A4 invoice for the customer's own books (21 Oct 2026).
            val invoiceSale = { s: SaleSummary ->
                scope.launch {
                    val id = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.SaleInvoice.of(dao, s.id, words) }
                    // Voided on the other device meanwhile: said, not a button that does nothing (R6a-08).
                    if (id != null) onInvoice(id) else fail(words.text(W.pos_ticket_not_posted))
                }
                Unit
            }
            // Every ticket of the last 60 days, searchable, as the phone's list reaches (25 Oct 2026, the
            // audit: a return or void could reach only the last 8 tickets here).
            if (allTickets) AllTicketsDialog(dao, words, onClose = { allTickets = false },
                onVoid = { s -> allTickets = false; voidSale(s) }, onReturn = { s -> allTickets = false; returnSale(s) }, onInvoice = { s -> allTickets = false; invoiceSale(s) })
            Column(Modifier.fillMaxWidth().heightIn(max = if (short) 112.dp else if (narrow) 150.dp else 230.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RecentSales(recent, words, onVoid = voidSale, onReturn = returnSale, onInvoice = invoiceSale, onMore = { allTickets = true })
            RecentReturns(returns, words, onVoid = { r -> allowed(com.innovation313.roshankhata.data.Access.Permission.VOID, words.text(W.pos_void_return) + " " + r.returnNumber) { by -> voidingReturnBy = by; voidingReturn = r } }, onCreditNote = onCreditNote)
            }
        }

        // ---- The end side: who, how much, how paid, the button ----
        Column(Modifier.width(if (narrow) 300.dp else 360.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FluentCard { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CardTitle(word(W.customer), end = { KeyCap("F8") })
                // Two lines where both do not fit (S-06: "Choose custo" on the laptop, at the normal size).
                WrapRow(Modifier.fillMaxWidth()) {
                    FluentPill(word(W.pos_walk_in), !draft.hasParty) { draft.setParty(null, null) }
                    FluentPill(draft.partyName?.let { Format.name(it) } ?: word(W.pos_choose_customer), draft.hasParty) { choosingParty = true }
                }
                draft.partyName?.let { name ->
                    parties.firstOrNull { it.id == draft.partyId }?.let { p ->
                        // The figure with the side's words, never a bare minus (RK-009: "- Rs 5,000" read as the shop owing him).
                        Text(
                            Format.customerBalanceBare(p.balance) dot word(com.innovation313.roshankhata.screens.balanceSideWord(p.balance)),
                            color = com.innovation313.roshankhata.screens.balanceColour(p.balance), fontSize = 12.sp
                        )
                    }
                    if (draft.remaining > com.innovation313.roshankhata.data.Money.halfCoin) {
                        Text(words.text(W.pos_customer_pays_later, Format.name(name)), color = c.inkSoft, fontSize = 12.sp)
                        // When the rest will be paid, as a khata entry asks (24 Oct 2026): it becomes his promised day.
                        Text(
                            draft.due?.let { words.text(W.entry_due_set, Format.dateOnly(it)) } ?: word(W.entry_due_none),
                            Modifier.press { choosingDue = true }.padding(vertical = 4.dp),
                            color = Look.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                    draft.tier?.let { t -> Text(word(W.party_price_list) + ": " + word(com.innovation313.roshankhata.screens.tierWord(t)), color = c.inkSoft, fontSize = 12.sp) }
                    // Loyalty (21 Oct 2026): the customer's points, and spending them on this ticket.
                    val rule = draft.loyalty
                    if (rule != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(words.text(W.loyalty_points, Calc.trim(draft.pointsBalance), Format.moneyLtr(rule.value(draft.pointsBalance))), Modifier.weight(1f), color = c.inkSoft, fontSize = 12.sp)
                        if (draft.pointsUsed > 0.0 || draft.pointsMax > 0.0) FluentPill(word(W.loyalty_use), draft.pointsUsed > 0.0) { draft.usePoints(draft.pointsUsed <= 0.0) }
                    }
                }
            } }
            if (draft.jobNumber != null) FluentCard { com.innovation313.roshankhata.screens.JobOnTicket(draft) }
            if (ShopTool.COMMISSION in tools && sellers.isNotEmpty()) FluentCard { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CardTitle(word(W.pos_sold_by))
                WrapRow(Modifier.fillMaxWidth()) {
                    FluentPill(word(W.pos_sold_by_none), draft.soldBy == null) { draft.soldBy = null }
                    sellers.forEach { w -> FluentPill(Format.name(w.name), draft.soldBy == w.id) { draft.soldBy = w.id } }
                }
            } }
            FluentCard { FigureColumns { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FigureRow(word(W.pos_subtotal), Format.money(draft.totals.subtotal))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FluentField(draft.discount, { draft.discount = it }, Modifier.weight(1f).focusRequester(discountFocus), label = word(W.pos_discount), prefix = currency, placeholder = "0", trailing = { KeyCap("F6") }, calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                    // Tax is a big-shop tool; a figure already typed (a held ticket) stays in sight either way.
                    if (advanced || draft.taxPercent.isNotBlank()) FluentField(draft.taxPercent, { draft.taxPercent = it }, Modifier.weight(1f), label = word(W.pos_tax), placeholder = "0", calc = com.innovation313.roshankhata.screens.CalcKind.PERCENT)
                }
                // The ticket's discount in money (25 Oct 2026, the audit: "10%" typed showed no figure anywhere).
                if (draft.handDiscount > com.innovation313.roshankhata.data.Money.halfCoin) FigureRow(word(W.pos_discount), "−" + Format.money(draft.handDiscount), Look.accent)
                if (draft.pointsValue > 0.0) FigureRow(words.text(W.loyalty_used, Calc.trim(draft.pointsSpent), Format.moneyLtr(draft.pointsValue)), "−" + Format.money(draft.pointsValue), Look.accent)
                if (draft.totals.tax > 0.0) FigureRow(word(W.pos_tax_total), Format.money(draft.totals.tax))
                if (draft.totals.taxIncluded > 0.0) FigureRow(word(W.pos_tax_included), Format.money(draft.totals.taxIncluded))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(word(W.pos_round_off), Modifier.weight(1f), color = c.inkSoft, fontSize = 12.sp)
                    FluentPill(if (draft.totals.roundOff != 0.0) Format.ltr(Format.signedIfNegative(draft.totals.roundOff)) else "0", draft.roundToWhole) { draft.roundToWhole = !draft.roundToWhole }
                }
            } } }
            FluentCard { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CardTitle(word(W.pos_paid), end = { KeyCap("F9") })
                draft.payments.forEach { p ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PillRow(Modifier.fillMaxWidth()) {
                            PaymentMethod.ALL.forEach { m ->
                                FluentPill(methodWord(m), p.method == m) { p.method = m }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            FluentField(p.amount, { p.amount = it }, Modifier.weight(1f), prefix = currency, placeholder = word(W.amount), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                            if (p.method != PaymentMethod.CASH) FluentField(p.reference, { p.reference = it }, Modifier.weight(1f), placeholder = word(W.pos_reference_hint))
                            IconAction("ic_close", word(W.delete), { draft.removePayment(p) })
                        }
                    }
                    Rule()
                }
                WrapRow(Modifier.fillMaxWidth()) {
                    FluentButton(word(W.pos_pay_full_cash), { draft.payRestInCash() }, kind = ButtonKind.STANDARD, enabled = draft.toCollect > com.innovation313.roshankhata.data.Money.halfCoin)
                    FluentButton(word(W.pos_add_payment), { draft.addPayment(PaymentMethod.CASH) }, kind = ButtonKind.SUBTLE, icon = "ic_add_plain")
                }
                val rest = draft.remaining
                when {
                    rest > com.innovation313.roshankhata.data.Money.halfCoin && draft.hasParty -> FigureRow(word(W.pos_to_account), Format.money(rest), c.owedToMe)
                    // A walk-in has no account to put it on: it is still to be taken (25 Oct 2026, the audit: "To account").
                    rest > com.innovation313.roshankhata.data.Money.halfCoin -> FigureRow(word(W.pos_still_due), Format.money(rest), c.owedToMe)
                    rest < -com.innovation313.roshankhata.data.Money.halfCoin -> FigureRow(word(W.pos_change), Format.money(-rest), c.iOwe)
                }
            } }
        }
            // The foot, always in sight (Marhala 4, the laptop): the total — said once, here, never twice — then what
            // is wrong, then one row of buttons: Complete sale with its key, and Complete & print beside it (on a
            // laptop the printer alone, its words as the hover tip: the two stacked took 100 dp of the payments).
            // The word over the figure where both do not fit (S-07: "To / ta / l").
            ButtonBand(Modifier.fillMaxWidth(), gap = 0.dp, start = { Text(word(W.pos_grand_total), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }) {
                // Stepped down where large text leaves it no room: a total cut at its end reads as a smaller one (BC-2583).
                val total = Format.money(draft.totals.grandTotal)
                MoneyText(total, c.ink, sizes = remember(total) { totalSizes(total) }, weight = FontWeight.Bold)
            }
            val problem = draft.problem
            SavedSaleNote(saved)
            if (readFailed) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusText(word(W.read_failed), bad = true, modifier = Modifier.weight(1f))
                FluentButton(word(W.try_again), { tick++ }, kind = ButtonKind.SUBTLE)
            }
            var saidPrinted by remember { mutableStateOf(printed) }
            if (printed != saidPrinted) SaidLine(word(W.print_done)) { saidPrinted = printed }
            told?.let { StatusText(it, bad = problem != null || it == toldBad) }
            if (problem != null && draft.lines.isNotEmpty()) Text(problemWords(problem), color = c.textMuted, fontSize = 12.sp)
            val ready = problem == null && !draft.posting
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FluentButton(word(W.pos_post), { complete(false) }, Modifier.weight(1f), kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = ready, tall = true,
                    trailing = { ButtonKey("F12", ready) })
                if (narrow) PrintAndComplete(ready) { complete(true) }
                else FluentButton(word(W.pos_post_and_print), { complete(true) }, kind = ButtonKind.STANDARD, icon = "ic_print", enabled = ready, tall = true)
            }
        }
    }
    }

    /** A held ticket, or a job card whose bill is wanted, back on the till; the ticket open there is parked first. */
    fun resume(heldId: Long) {
        resuming.run(scope) {
            // The ticket already open: read back, what was added to it since was thrown away (BC-3062).
            if (draft.heldId == heldId && draft.lines.isNotEmpty()) { showHeld = false; return@run }
            val full = withContext(Dispatchers.IO) { dao.saleWithLines(heldId) } ?: return@run
            // A ticket being rung up is parked first, never wiped (8 Nov review M65).
            if (draft.lines.isNotEmpty() && draft.heldId != heldId) {
                if (draft.posting) return@run
                val parked = Counter.holdTicket(draft)
                val typed: List<String> = draft.snapshot()
                // Charge waits while the open ticket is parked, as it does for Hold (21 Dec 2026 review, L4, BC-1581).
                draft.posting = true
                // Out of the page's hands while it is written, as hold() (BC-3301).
                val parkedOk = com.innovation313.roshankhata.data.AppScope.async(Dispatchers.Main) {
                    try { parkTicket(dao, draft, parked) { onPosting(parked.now, typed) } } finally { draft.posting = false }
                }.await()
                parkedOk.exceptionOrNull()?.let { e -> fail(counterFail(e)); return@run }
            }
            val goods = products.ifEmpty { withContext(Dispatchers.IO) { dao.productsOnce() } }
            val shelf = onHand.ifEmpty { withContext(Dispatchers.IO) { Counter.onHand(dao) } }
            val advance = if (full.sale.jobState != null) withContext(Dispatchers.IO) { dao.jobAdvance(heldId) } else 0.0
            draft.load(full, onHandOf = { shelf[it] }, productOf = { id -> goods.firstOrNull { it.id == id } }, tier = tierOf(full.sale.partyId), jobAdvance = advance)
            saved = null
            showHeld = false
        }
    }
    LaunchedEffect(jobToBill) { jobToBill?.let { id -> onJobTaken(); resume(id) } }

    if (choosingDue) draft.partyName?.let { name ->
        DueDialog(name, draft.due, onPick = { at -> draft.due = at; choosingDue = false }, onDismiss = { choosingDue = false })
    }
    if (choosingParty) {
        AppDialog(onCloseRequest = { choosingParty = false }, onPreviewKeyEvent = escCloses { choosingParty = false }, title = word(W.pos_choose_customer), state = rememberDialogState(width = fitW(520.dp), height = fitH(480.dp))) {
            DialogFrame(word(W.pos_choose_customer), onClose = { choosingParty = false }, footer = {
                FluentButton(word(W.pos_walk_in), { draft.setParty(null, null); choosingParty = false }, kind = ButtonKind.STANDARD)
            }) {
                PartyPicker(parties.filter { it.isCustomer }, draft.partyId, onPick = { id ->
                    draft.setParty(id, parties.firstOrNull { it.id == id }?.name, tierOf(id))
                    if (id != null) choosingParty = false
                }, label = word(W.customer), hint = word(W.search_parties))
            }
        }
    }
    if (showHeld) {
        AppDialog(onCloseRequest = { showHeld = false }, onPreviewKeyEvent = escCloses { showHeld = false }, title = words.text(W.pos_held_tickets, held.size), state = rememberDialogState(width = fitW(560.dp), height = fitH(480.dp))) {
            DialogFrame(words.text(W.pos_held_tickets, held.size), onClose = { showHeld = false }, footer = {
                CancelButton({ showHeld = false }, kind = ButtonKind.STANDARD)
            }) {
                held.forEachIndexed { i, h ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Avatar(h.customerName ?: word(W.pos_walk_in), 32, i)
                        Column(Modifier.weight(1f)) {
                            Text(h.customerName?.let { Format.name(it) } ?: word(W.pos_walk_in), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Format.dateTime(h.timestamp) dot Format.moneyLtr(h.grandTotal), color = c.textMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        FluentButton(word(W.pos_resume), {
                            resume(h.id)
                        }, kind = ButtonKind.ACCENT, enabled = !resuming.busy)
                        // Asked first (25 Oct 2026, the audit: one click lost the ticket for good).
                        IconAction("ic_close", word(W.pos_drop_held), { dropping = h })
                    }
                    if (i < held.lastIndex) Rule()
                }
            }
        }
    }
    if (askHold) {
        AskDialog(title = word(W.pos_hold), text = word(W.pos_hold_loses), confirm = word(W.pos_hold_anyway),
            onConfirm = { askHold = false; hold(sure = true) }, onDismiss = { askHold = false })
    }
    dropping?.let { h ->
        AppDialog(onCloseRequest = { dropping = null }, onPreviewKeyEvent = escCloses { dropping = null }, title = word(W.pos_drop_held), state = rememberDialogState(width = fitW(460.dp), height = fitH(260.dp))) {
            DialogFrame(word(W.pos_drop_held), subtitle = (h.customerName?.let { Format.name(it) } ?: word(W.pos_walk_in)) dot Format.moneyLtr(h.grandTotal),
                onClose = { dropping = null }, footer = {
                    CancelButton({ dropping = null }, kind = ButtonKind.STANDARD)
                    FluentButton(word(W.pos_drop_held), {
                        dropping = null
                        // A manager's PIN and a row in Who did what (22 Dec 2026, the owner's decision): a held bill vanished with no name.
                        allowed(com.innovation313.roshankhata.data.Access.Permission.VOID, words.text(W.pos_drop_held)) { by ->
                        scope.launch {
                            withContext(Dispatchers.IO) { runCatching { dao.dropHeldSaleAudited(h.id, by) } }.onFailure { fail(counterFail(it)) }
                            tick++
                        }
                        }
                    }, kind = ButtonKind.DANGER)
                }) {
                Text(word(W.pos_drop_held_confirm), color = c.ink, fontSize = 14.sp)
            }
        }
    }
    returning?.let { draft ->
        var problem by remember { mutableStateOf<String?>(null) }
        // What is typed on the return is asked about before Esc throws it away (RK-256), and nothing closes it while it posts.
        val openedReturn = rememberSaveable(draft) { draft.snapshot() }
        val closeReturn = { if (!draft.posting) returning = null }
        AppDialog(onCloseRequest = closeReturn, onPreviewKeyEvent = escCloses(closeReturn), dirty = { !draft.posting && draft.snapshot() != openedReturn }, title = word(W.pos_return_title), state = rememberDialogState(width = fitW(620.dp), height = fitH(720.dp))) {
            DialogFrame(word(W.pos_return_title), subtitle = draft.sale.sale.saleNumber, onClose = closeReturn, scroll = false, footer = {}) {
                com.innovation313.roshankhata.screens.ReturnForm(draft, onCancel = closeReturn, message = problem, onPost = {
                    // The form calls this only while nothing is being posted (ReturnDraft.posting).
                    draft.posting = true
                    scope.launch {
                        try {
                            val r = withContext(Dispatchers.IO) { runCatching { dao.postReturn(draft.toReturn(), draft.toItems(), allowedBy = returningBy) } }
                            r.onSuccess { id ->
                                // The rows just written, read back for the slip the receipt printer may print (3 Nov 2026).
                                val made = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val ret = dao.getReturn(id) ?: return@runCatching null
                                        val saleNumber = ret.saleId?.let { dao.getSale(it)?.saleNumber }
                                        val balance = ret.partyId?.let { dao.liveBalance(it) }
                                        ret to com.innovation313.roshankhata.data.ReturnReceiptText.lines(
                                            words, shopName ?: words.text(W.app_name), ret, dao.returnItems(id), saleNumber, balance
                                        )
                                    }.getOrNull()
                                }
                                val number = made?.first?.returnNumber.orEmpty()
                                told = words.text(W.pos_return_posted, number)
                                returning = null; tick++; onChanged()
                                slip = made
                            }.onFailure { problem = counterFail(it) }
                        } finally { draft.posting = false }
                    }
                })
            }
        }
    }
    // A return just written (3 Nov 2026): what may follow it — its slip on the receipt printer, and on an empty counter
    // the exchange's new goods ([com.innovation313.roshankhata.data.CounterDraft.startExchange]). Its refund line is the body.
    slip?.let { (ret, lines) ->
        val close = { slip = null }
        AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = words.text(W.pos_return_posted, ret.returnNumber),
            state = rememberDialogState(width = fitW(520.dp), height = fitH(260.dp))) {
            DialogFrame(words.text(W.pos_return_posted, ret.returnNumber), onClose = close, footer = {
                FluentButton(word(W.close), close, kind = ButtonKind.SUBTLE)
                FluentButton(word(W.print_receipt), {
                    onReceipt(ThermalReceipt.Job(ReturnReceipt.lines(lines), com.innovation313.roshankhata.data.ReturnReceiptText.cashOut(ret), direct = true))
                }, kind = ButtonKind.STANDARD, icon = "ic_print")
                if (draft.isEmpty) FluentButton(word(W.pos_exchange_start), {
                    draft.startExchange(ret, tierOf(ret.partyId))
                    saved = null
                    told = if (ret.refundMethod == PaymentMethod.CASH && ret.refundAmount > 0.0)
                        words.text(W.pos_exchange_started_cash, ret.returnNumber, Format.moneyLtr(ret.refundAmount))
                    else words.text(W.pos_exchange_started, ret.returnNumber)
                    slip = null
                }, kind = ButtonKind.ACCENT)
            }) {
                Text(lines.firstOrNull { it.kind == com.innovation313.roshankhata.data.ReturnReceiptText.Kind.PLAIN }?.text.orEmpty(),
                    color = LocalRoshanColors.current.ink, fontSize = 14.sp)
            }
        }
    }
    voidingReturn?.let { r ->
        var reason by remember(r.id) { mutableStateOf("") }
        val closeVoid = { if (!voidWork.busy) voidingReturn = null }
        AppDialog(onCloseRequest = closeVoid, onPreviewKeyEvent = escCloses(closeVoid), dirty = { !voidWork.busy && reason.isNotBlank() }, title = word(W.pos_void_return), state = rememberDialogState(width = fitW(480.dp), height = fitH(300.dp))) {
            DialogFrame(word(W.pos_void_return), subtitle = r.returnNumber, onClose = closeVoid, footer = {
                CancelButton(closeVoid, kind = ButtonKind.STANDARD, enabled = !voidWork.busy)
                FluentButton(word(W.pos_void_return), {
                    voidWork.run(scope) {
                        val refusal = withContext(Dispatchers.IO) { runCatching { dao.returnVoidRefusal(r.id) }.getOrNull() }
                        val ok = refusal == null && withContext(Dispatchers.IO) { runCatching { dao.voidReturn(r.id, reason, allowedBy = voidingReturnBy) }.getOrDefault(false) }
                        voidingReturn = null; tick++; onChanged()
                        // Said only when it happened (21 Oct 2026: the screen said "voided" either way), and why not
                        // when it did not (22 Oct 2026: a closed day's return is not voided).
                        told = when {
                            ok -> words.text(W.audit_return_voided) + " " + r.returnNumber
                            refusal == SaleMath.VoidRefusal.DAY_CLOSED -> words.text(W.pos_return_void_day_closed)
                            refusal == SaleMath.VoidRefusal.SHIFT_CLOSED -> words.text(W.pos_return_void_shift_closed)
                            // The return, not "the sale" (W2-40).
                            else -> words.text(W.return_void_failed)
                        }
                        if (!ok) toldBad = told
                    }
                }, kind = ButtonKind.DANGER, enabled = reason.isNotBlank() && !voidWork.busy)
            }) {
                FluentField(reason, { reason = it }, Modifier.fillMaxWidth(), label = word(W.pos_void_reason))
            }
        }
    }
    voiding?.let { s ->
        var reason by remember(s.id) { mutableStateOf("") }
        /**
         * The void; with [correct] (3 Nov 2026, "Sale theek karein") the ticket's goods then come back on the empty
         * counter as a new ticket to fix and complete ([com.innovation313.roshankhata.data.CounterDraft.reRing]); the
         * voided one stays in the book with its reason.
         */
        fun runVoid(correct: Boolean) {
            voidWork.run(scope) {
                // A ticket with goods already back, or from a day that is closed, is not voided:
                // a return is the way (21 Oct 2026), and the screen says which.
                val refusal = withContext(Dispatchers.IO) { runCatching { dao.voidRefusal(s.id) }.getOrNull() }
                val ok = refusal == null && withContext(Dispatchers.IO) { runCatching { dao.voidSale(s.id, reason, allowedBy = voidingBy) }.getOrDefault(false) }
                voiding = null; tick++; onChanged()
                if (ok && correct && draft.isEmpty) {
                    val again = withContext(Dispatchers.IO) { runCatching { dao.saleWithLines(s.id)?.let { it to dao.pointsSpentOn(s.id, it.sale.saleNumber) } to com.innovation313.roshankhata.data.Counter.onHand(dao) }.getOrNull() }
                    val full = again?.first?.first
                    val spentPoints = again?.first?.second ?: 0.0
                    val stock = again?.second
                    if (full != null && stock != null) {
                        draft.reRing(full, onHandOf = { stock[it] }, productOf = { id -> products.firstOrNull { it.id == id } }, pointsSpent = spentPoints, tier = tierOf(full.sale.partyId))
                        saved = null
                        told = words.text(W.pos_void_corrected, s.saleNumber)
                        return@run
                    }
                }
                told = if (ok) words.text(W.pos_voided) + " " + s.saleNumber
                    else words.text(com.innovation313.roshankhata.screens.voidRefusalWord(refusal, W.pos_void_failed))
                if (!ok) toldBad = told
            }
        }
        val closeVoid = { if (!voidWork.busy) voiding = null }
        AppDialog(onCloseRequest = closeVoid, onPreviewKeyEvent = escCloses(closeVoid), dirty = { !voidWork.busy && reason.isNotBlank() }, title = word(W.pos_void), state = rememberDialogState(width = fitW(560.dp), height = fitH(300.dp))) {
            DialogFrame(word(W.pos_void), subtitle = words.text(W.pos_void_confirm, s.saleNumber), onClose = closeVoid, footer = {
                CancelButton(closeVoid, kind = ButtonKind.STANDARD, enabled = !voidWork.busy)
                // Onto an empty counter only: the ticket being rung up is never cleared to make room.
                if (draft.isEmpty) FluentButton(word(W.pos_void_correct), { runVoid(correct = true) }, kind = ButtonKind.STANDARD, enabled = reason.isNotBlank() && !voidWork.busy)
                FluentButton(word(W.pos_void), { runVoid(correct = false) }, kind = ButtonKind.DANGER, enabled = reason.isNotBlank() && !voidWork.busy)
            }) {
                FluentField(reason, { reason = it }, Modifier.fillMaxWidth(), label = word(W.pos_void_reason))
            }
        }
    }
}

/** The match Enter takes: [at] kept inside the list, round from its end to its start. */
internal fun litRow(at: Int, size: Int): Int = if (size <= 0) 0 else ((at % size) + size) % size

/** A sale just written: its number, the change to hand back, and which one it is (the tick draws again for each). */
private class SavedSale(val number: String, val change: Double, val seq: Int)

/**
 * The sale is written (3 Nov 2026, the phone's sale-saved sheet as a counter on a computer wants it): a note in
 * the foot, not a window to close — a gold ring and green check drawing themselves, "Sale S-000013 saved", and
 * the change to hand back on its own gold chip. It rises in, and stays until the next ticket begins.
 */
@Composable
private fun SavedSaleNote(saved: SavedSale?) {
    val c = LocalRoshanColors.current
    val last = remember { androidx.compose.runtime.mutableStateOf<SavedSale?>(null) }
    if (saved != null) last.value = saved
    androidx.compose.animation.AnimatedVisibility(
        visible = saved != null,
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(DeskMotion.ms(180), easing = DeskMotion.Standard)) +
            androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(DeskMotion.ms(240), easing = DeskMotion.EmphasizedDecelerate)) { it / 3 },
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(DeskMotion.ms(120)))
    ) {
        val s = last.value ?: return@AnimatedVisibility
        Row(
            // Said by a screen reader by itself, the sale and the change to hand back together (RK-285).
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .background(Look.accentTint, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DrawnCheck(s.seq, ring = Look.gold, check = Look.accent, size = 26.dp)
            Text(
                word(W.pos_posted, s.number), Modifier.weight(1f), color = c.ink, fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (s.change > com.innovation313.roshankhata.data.Money.halfCoin) {
                val chip = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                Row(
                    Modifier.background(Look.warnTint, chip).border(1.dp, Look.goldEdge, chip).padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(word(W.pos_change), color = Look.warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(Format.money(s.change), color = Look.warn, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private val FIGURE_SIZES = listOf(14, 12)

/** A label on the start side, a figure on the end side. */
@Composable
private fun FigureRow(label: String, figure: String, color: androidx.compose.ui.graphics.Color? = null) {
    val c = LocalRoshanColors.current
    ButtonBand(Modifier.fillMaxWidth(), gap = 0.dp, start = { Text(label, color = c.inkSoft, fontSize = 13.sp) }) {
        MoneyText(figure, color ?: c.ink, Modifier.lastDigit(), sizes = FIGURE_SIZES)
    }
}

@Composable
private fun methodWord(m: String): String = PaymentMethod.label(LocalWords.current, m)

/** The grand total's size: smaller for a long figure, so "Rs 1,234,567" is never cut (25 Oct 2026, the audit). */
internal fun totalSize(figure: String): androidx.compose.ui.unit.TextUnit = when {
    figure.length > 13 -> 18.sp
    figure.length > 10 -> 22.sp
    else -> 26.sp
}

/**
 * Does the counter's ticket, [room] dp wide, put a line's name over its boxes? Under 420 dp of normal text a box is left
 * about four figures. The owner's laptop has 537: one line at the normal and the Large text, two at the Largest.
 */
internal fun ticketStacks(room: Float, fontScale: Float): Boolean = room / fontScale < 420f

/** The grand total's sizes, [totalSize]'s own first. */
internal fun totalSizes(figure: String): List<Int> = totalSize(figure).value.toInt().let { most -> listOf(26, 22, 18, 16, 14, 12).filter { it <= most } }

/** Today's last few tickets under the counter, with the void; [onMore] opens every ticket of 60 days. */
@Composable
private fun RecentSales(
    rows: List<SaleSummary>, words: Words, onVoid: (SaleSummary) -> Unit, onReturn: (SaleSummary) -> Unit, onInvoice: (SaleSummary) -> Unit,
    onMore: (() -> Unit)? = null
) {
    if (rows.isEmpty()) return
    val more: (@Composable () -> Unit)? = onMore?.let { go -> @Composable { FluentButton(word(W.pos_all_tickets), go, kind = ButtonKind.SUBTLE) } }
    ListCard(Modifier.fillMaxWidth()) {
        ListHead(word(W.pos_recent), endContent = more)
        SaleRows(rows, onVoid, onReturn, onInvoice)
    }
}

/**
 * Every ticket of the last [SALE_DAYS] days, newest first, found by its
 * number or the customer's name (25 Oct 2026, the audit: the counter's strip
 * reached only the last 8, the phone's list 20 of 60 days). Read once when
 * opened; a void or return closes it and goes through the counter's own gate.
 */
@Composable
private fun AllTicketsDialog(
    dao: com.innovation313.roshankhata.data.KhataDao, words: Words, onClose: () -> Unit,
    onVoid: (SaleSummary) -> Unit, onReturn: (SaleSummary) -> Unit, onInvoice: (SaleSummary) -> Unit
) {
    val c = LocalRoshanColors.current
    var state by remember { mutableStateOf<LoadState<List<SaleSummary>>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var most by remember(query) { mutableStateOf(SALE_ROWS) }
    LaunchedEffect(again) {
        val now = System.currentTimeMillis()
        state = LoadState.Reading
        state = loadOrFail("Tickets") { withContext(Dispatchers.IO) { dao.salesBetween(now - SALE_DAYS * 24L * 60 * 60 * 1000, now + 60_000) } }
    }
    val title = words.text(W.pos_all_tickets)
    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = title, state = rememberDialogState(width = fitW(760.dp), height = fitH(620.dp))) {
        DialogFrame(title, onClose = onClose, footer = { FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD) }) {
            FluentField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = word(W.pos_ticket_search), leadingIcon = "ic_search")
            LoadBox(state, onRetry = { again++ }) { all ->
                val found = remember(all, query) { ticketsMatching(all, query) }
                if (found.isEmpty()) Text(word(W.pos_tickets_none), color = c.textMuted, fontSize = 13.sp)
                else ListCard(Modifier.fillMaxWidth()) {
                    SaleRows(found.take(most), onVoid, onReturn, onInvoice)
                    // Cut short, it says so (W2-39).
                    ShowMore(most, found.size) { most += SALE_ROWS }
                }
            }
        }
    }
}

/** The tickets whose number or customer holds [query] (any case, any digits); all of them for a blank one. */
internal fun ticketsMatching(rows: List<SaleSummary>, query: String): List<SaleSummary> =
    com.innovation313.roshankhata.data.SaleSearch.matching(rows, query)

/** How far back the counter's ticket list reaches, as the phone's (CounterSaleActivity.showRecent). */
internal const val SALE_DAYS = 60L

/** At most this many rows on screen at once; the search reaches the rest. */
private const val SALE_ROWS = 60

/** Tickets as rows: number, customer, time, total, status, and a done ticket's invoice, return and void. */
@Composable
private fun SaleRows(rows: List<SaleSummary>, onVoid: (SaleSummary) -> Unit, onReturn: (SaleSummary) -> Unit, onInvoice: (SaleSummary) -> Unit) {
    val c = LocalRoshanColors.current
    rows.forEachIndexed { i, s ->
        // The figure and the buttons go under the name where both do not fit; none is ever pushed out of the row (BC-2582).
        ButtonBand(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), gap = 10.dp, start = {
            // Who, over the ticket's number and when (Marhala 4, the audit: on the laptop the name had 7 dp beside
            // a fixed number column and the full date).
            Column {
                Text(s.customerName?.let { Format.name(it) } ?: word(W.pos_walk_in), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Format.ltr(s.saleNumber) wideDot whenWords(s.timestamp), color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }) {
            Text(Format.money(s.grandTotal), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            when (s.status) {
                SaleStatus.VOID -> Tag(word(W.pos_status_void), c.owedToMe, Look.getTint)
                else -> Tag(word(W.pos_status_done), Look.accent, Look.accentTint)
            }
            if (s.status == SaleStatus.DONE) {
                IconAction("ic_tile_invoice", word(W.pos_make_invoice), { onInvoice(s) })
                IconAction("ic_arrow_got", word(W.pos_return), { onReturn(s) })
                IconAction("ic_close", word(W.pos_void), { onVoid(s) })
            } else Spacer(Modifier.width(8.dp))
        }
        if (i < rows.lastIndex) Rule()
    }
}

/** The last few returns, each with its credit note (the return drawn as a document, never saved) and its void. */
@Composable
private fun RecentReturns(
    rows: List<com.innovation313.roshankhata.data.ReturnSummary>, words: Words,
    onVoid: (com.innovation313.roshankhata.data.ReturnSummary) -> Unit,
    onCreditNote: ((com.innovation313.roshankhata.data.ReturnSummary) -> Unit)? = null
) {
    val c = LocalRoshanColors.current
    if (rows.isEmpty()) return
    ListCard(Modifier.fillMaxWidth()) {
        ListHead(word(W.pos_returns))
        rows.forEachIndexed { i, r ->
            ButtonBand(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), gap = 10.dp, start = {
                Column {
                    Text(r.customerName?.let { Format.name(it) } ?: word(W.pos_walk_in), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(Format.ltr(r.returnNumber), r.saleNumber?.let { Format.ltr(it) }, whenWords(r.timestamp)).dotted("  \u00b7  "), color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }) {
                Text(Format.money(r.total), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                if (r.status == SaleStatus.VOID) Tag(word(W.pos_status_void), c.owedToMe, Look.getTint)
                else {
                    if (onCreditNote != null) FluentButton(word(W.doc_kind_credit_note), { onCreditNote(r) }, kind = ButtonKind.SUBTLE, icon = "ic_print")
                    FluentButton(word(W.pos_void), { onVoid(r) }, kind = ButtonKind.SUBTLE)
                }
            }
            if (i < rows.lastIndex) Rule()
        }
    }
}

/** The thermal receipt for a ticket — the lines ThermalReceipt prints or saves as a picture. */
object SaleReceipt {
    fun lines(words: Words, shop: String, s: SaleWithLines, currency: String, balance: Double?,
              points: com.innovation313.roshankhata.data.Loyalty.OnReceipt? = null, phone: String? = null): List<ThermalReceipt.Line> {
        val sale = s.sale
        val out = ArrayList<ThermalReceipt.Line>()
        out += ThermalReceipt.Line(shop, 26f, bold = true, centre = true)
        phone?.takeIf { it.isNotBlank() }?.let { out += ThermalReceipt.Line(Format.ltr(it), 18f, centre = true) }
        out += ThermalReceipt.Line(Format.dateTime(sale.timestamp) + "  " + sale.saleNumber, 18f, centre = true)
        out += ThermalReceipt.Line("")
        out += ThermalReceipt.Line(sale.customerName?.let { Format.name(it) } ?: words.text(W.pos_walk_in), 22f, bold = true)
        for (i in s.items) {
            out += ThermalReceipt.Line(i.itemName, 20f)
            out += ThermalReceipt.Line(
                "  " + Calc.trim(i.quantity) + (com.innovation313.roshankhata.data.UnitWords.label(i.unit).let { u -> if (u.isEmpty()) "" else " $u" }) + " × " + Format.money(i.rate) +
                    (if (i.discount > 0.0) "  −" + Format.money(i.discount) else ""), 18f, amount = Format.money(i.lineTotal)
            )
            // The pieces' numbers and their warranty, as the phone's receipt says them (schema 47).
            for (l in com.innovation313.roshankhata.data.SerialWords.lines(words, i)) out += ThermalReceipt.Line("  $l", 18f)
        }
        // The words at the reading side and the figure at the far side (W2-51: "label: value" ran on as a paragraph).
        fun sum(label: String, figure: String, size: Float = 18f, bold: Boolean = false, rule: Boolean = false) {
            out += ThermalReceipt.Line(label, size, bold = bold, amount = figure, doubleRule = rule)
        }
        out += ThermalReceipt.Line("")
        if (sale.discountAmount > 0.0 || sale.taxAmount > 0.0 || sale.roundOff != 0.0) {
            sum(words.text(W.pos_subtotal), Format.money(sale.subtotal))
            if (sale.discountAmount > 0.0) sum(words.text(W.pos_discount), "−" + Format.money(sale.discountAmount))
            if (sale.taxAmount > 0.0) sum(words.text(W.pos_tax_total), Format.money(sale.taxAmount))
            // A round-off down keeps its minus, as the phone's receipt does (3 Nov 2026: "Rs 0.40" read as forty paisa added).
            if (sale.roundOff != 0.0) sum(words.text(W.pos_round_off), Format.signedIfNegative(sale.roundOff))
        }
        sum(words.text(W.pos_grand_total), Format.money(sale.grandTotal), 30f, bold = true, rule = true)
        // Tax that was inside the prices (schema 36): said, not added.
        val inside = s.items.filter { it.taxIncluded == true }.sumOf { it.taxAmount ?: 0.0 }
        if (inside > com.innovation313.roshankhata.data.Money.halfCoin) sum(words.text(W.pos_tax_included), Format.money(inside))
        for (p in s.payments) sum(PaymentMethod.label(words, p.method) + (p.reference?.let { "  $it" } ?: ""), Format.money(p.amount))
        if (sale.creditAmount > com.innovation313.roshankhata.data.Money.halfCoin) sum(words.text(W.pos_to_account), Format.money(sale.creditAmount), 20f, bold = true)
        // The balance in the customer's words, its side said, as the phone's receipt says it (3 Nov 2026).
        balance?.let { out += ThermalReceipt.Line(words.text(W.net_balance) + ": " + (sale.customerName?.let { n -> com.innovation313.roshankhata.data.ReceiptBalance.named(words, it, shop, n) } ?: com.innovation313.roshankhata.data.ReceiptBalance.text(words, it)), 18f) } // L85: named, as the phone's slip
        // Loyalty (21 Oct 2026): spent, earned, held now.
        points?.let { pt ->
            if (pt.used > 0.0) out += ThermalReceipt.Line(words.text(W.loyalty_used, Calc.trim(pt.used), Format.moneyLtr(pt.usedValue)), 18f)
            out += ThermalReceipt.Line(words.text(W.loyalty_earned, Calc.trim(pt.earned), Calc.trim(pt.balance)), 18f)
        }
        out += ThermalReceipt.Line("")
        out += ThermalReceipt.Line(words.text(W.app_name), 16f, centre = true)
        return out
    }
}

/** A return's slip on the receipt printer (3 Nov 2026): the shared lines ([com.innovation313.roshankhata.data.ReturnReceiptText]) at the ticket's sizes. */
object ReturnReceipt {
    fun lines(lines: List<com.innovation313.roshankhata.data.ReturnReceiptText.Line>): List<ThermalReceipt.Line> = lines.map { l ->
        when (l.kind) {
            com.innovation313.roshankhata.data.ReturnReceiptText.Kind.SHOP -> ThermalReceipt.Line(l.text, 26f, bold = true, centre = true)
            com.innovation313.roshankhata.data.ReturnReceiptText.Kind.HEADING -> ThermalReceipt.Line(l.text, 24f, bold = true, centre = true)
            com.innovation313.roshankhata.data.ReturnReceiptText.Kind.META -> ThermalReceipt.Line(l.text, 18f, centre = true)
            com.innovation313.roshankhata.data.ReturnReceiptText.Kind.NAME -> ThermalReceipt.Line(l.text, 22f, bold = true)
            com.innovation313.roshankhata.data.ReturnReceiptText.Kind.ITEM -> ThermalReceipt.Line(l.text, 20f)
            com.innovation313.roshankhata.data.ReturnReceiptText.Kind.DETAIL -> ThermalReceipt.Line(l.text, 18f)
            com.innovation313.roshankhata.data.ReturnReceiptText.Kind.TOTAL -> ThermalReceipt.Line(l.text, 26f, bold = true, centre = true)
            com.innovation313.roshankhata.data.ReturnReceiptText.Kind.PLAIN -> ThermalReceipt.Line(l.text, 18f)
            com.innovation313.roshankhata.data.ReturnReceiptText.Kind.BLANK -> ThermalReceipt.Line("")
            com.innovation313.roshankhata.data.ReturnReceiptText.Kind.FOOT -> ThermalReceipt.Line(l.text, 16f, centre = true)
        }
    }
}

/** A key's cap on a filled button (the counter's F12): in the button's own colour, muted while it is off. */
@Composable
private fun ButtonKey(text: String, enabled: Boolean) {
    val ink = if (enabled) Look.onAccent else LocalRoshanColors.current.textMuted
    Text(text, Modifier.border(1.dp, ink.copy(alpha = 0.5f), Look.ctl).padding(horizontal = 5.dp, vertical = 1.dp),
        color = ink.copy(alpha = 0.9f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
}

/** Complete & print as the printer alone (a laptop's narrow till): its words are the hover tip. */
@Composable
private fun PrintAndComplete(enabled: Boolean, onClick: () -> Unit) {
    val c = LocalRoshanColors.current
    HoverTip(word(W.pos_post_and_print)) {
        Box(
            Modifier.width(52.dp).height(40.dp).clip(Look.ctl).background(if (enabled) Look.control else Look.subtle)
                .border(1.dp, Look.edge, Look.ctl).press(Look.ctl, enabled = enabled, name = word(W.pos_post_and_print), onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Glyph("ic_print", if (enabled) c.ink else c.textMuted, 18) }
    }
}
