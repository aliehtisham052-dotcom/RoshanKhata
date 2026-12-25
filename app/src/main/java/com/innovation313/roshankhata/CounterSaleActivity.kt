package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.string
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.innovation313.roshankhata.data.AndroidWords
import com.innovation313.roshankhata.data.Counter
import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.SaleReceiptText
import com.innovation313.roshankhata.screens.CounterSaleScreen
import com.innovation313.roshankhata.screens.RoshanTheme
import com.innovation313.roshankhata.screens.problemWord
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.words.ProvideWords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The counter on the phone (POS Phase 1, 21 Oct 2026): the shared
 * [CounterSaleScreen] over the phone's database, with the phone's own two
 * things — the camera as the barcode scanner (Google's code scanner, every
 * format, so a pack's EAN rings its product up) and the receipt as text to
 * share on WhatsApp. Ringing up is [Counter.post], the one transaction.
 */
class CounterSaleActivity : BaseActivity() {

    private val dao by lazy { KhataDatabase.get(this).khataDao() }
    // The ticket outlives the screen being rebuilt (21 Oct 2026, the critical review: turning the phone
    // or switching dark mode emptied a half-rung ticket). Held by the screen's ViewModel.
    class TicketHolder : androidx.lifecycle.ViewModel() { val draft = CounterDraft() }
    private val draft by lazy { androidx.lifecycle.ViewModelProvider(this)[TicketHolder::class.java].draft }
    private var products by mutableStateOf<List<Product>>(emptyList())
    private var parties by mutableStateOf<List<PartyWithBalance>>(emptyList())
    private var onHand by mutableStateOf<Map<Long, Double?>>(emptyMap())
    private var heldCount by mutableStateOf(0)
    /** The counter's second step, how it is paid: Back leaves it for the ticket before it leaves the counter (22 Dec 2026, RK-218). */
    private val payStep = mutableStateOf(false)
    /** Raised once a ticket is written: the payment step closes then (23 Oct 2026, the review). */
    private var postedTick by mutableStateOf(0)
    private var message by mutableStateOf<String?>(null)
    private var scaleRule by mutableStateOf(com.innovation313.roshankhata.data.ScaleCode.Rule())
    /** The big-shop tools (BookSettings.counterAdvanced, 24 Oct 2026): shifts, who is at the counter, the tax box. */
    private var advanced by mutableStateOf(false)
    private var shiftItem: android.view.MenuItem? = null
    /** The trades' tools this shop shows (ShopTools, schema 47), and who may be chosen as the seller. */
    private var tools by mutableStateOf<Set<com.innovation313.roshankhata.data.ShopTool>>(emptySet())
    private var sellers by mutableStateOf<List<com.innovation313.roshankhata.data.KhataDao.StaffName>>(emptyList())
    private var serialItem: android.view.MenuItem? = null
    private var whoItem: android.view.MenuItem? = null

    /** An open return form's typed lines (M88, 8 Nov 2026): the ticket, who allowed it, then ReturnDraft's snapshot. */
    private val returnKeep by lazy { com.innovation313.roshankhata.ui.PrefsDraftKeep(this, "return_draft") }

    /**
     * The ticket being rung up (22 Dec 2026, BC-1877): the ViewModel keeps it through a rotation, but not when Android ends
     * the app behind the scanner. Kept per shop and per person at the counter: the next one to sign in may be somebody
     * else. Let go once it is posted, held or discarded.
     */
    private fun ticketKeep(who: String) = com.innovation313.roshankhata.ui.PrefsDraftKeep(this, "counter_ticket_$who")

    /** Who is at the counter, as the kept ticket is named; null while nobody has signed in yet. */
    private fun atCounter(): String? =
        if (com.innovation313.roshankhata.data.Access.locked) null
        else com.innovation313.roshankhata.data.Access.current?.id?.toString() ?: "owner"

    private fun forgetTicket() { atCounter()?.let { ticketKeep(it).write(null) } }

    /** Keeps the ticket as it is typed; [mayRestore] when the screen was rebuilt, so the first person's own comes back. */
    private suspend fun keepTicket(mayRestore: Boolean) {
        var first = mayRestore
        var keptFor: String? = null
        // While it is being posted nothing is kept: ended in that moment, the app must never offer a written sale again.
        androidx.compose.runtime.snapshotFlow { atCounter() to (if (draft.isEmpty || draft.posting) null else draft.snapshot()) }
            .collect { (who, ticket) ->
                if (who == null) return@collect
                if (who != keptFor) {
                    // The till's ticket goes on under the one who took the counter over.
                    keptFor?.let { ticketKeep(it).write(null) }
                    keptFor = who
                    val restoring = first
                    first = false
                    // Only onto an empty till: after a rotation the ViewModel still holds the ticket itself.
                    if (restoring && draft.isEmpty && !draft.posting && ticketKeep(who).read()?.let { draft.restore(it) } == true) {
                        draft.relink(products, onHand)
                        return@collect
                    }
                }
                ticketKeep(who).write(ticket)
            }
    }

    /** The sale-saved sheet that is open: its title, the change to hand back and the receipt, shown again after a rebuild. */
    private class SavedSale(val title: String, val change: Double, val receipt: String)
    private var savedSale: SavedSale? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_PAY_STEP, payStep.value)
        savedSale?.let {
            outState.putString(STATE_SALE_TITLE, it.title)
            outState.putDouble(STATE_SALE_CHANGE, it.change)
            outState.putString(STATE_SALE_RECEIPT, it.receipt)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_counter_sale)
        payStep.value = savedInstanceState?.getBoolean(STATE_PAY_STEP) == true
        savedInstanceState?.getString(STATE_SALE_TITLE)?.let { title ->
            val sale = SavedSale(title, savedInstanceState.getDouble(STATE_SALE_CHANGE), savedInstanceState.getString(STATE_SALE_RECEIPT).orEmpty())
            window.decorView.post { if (!isFinishing && !isDestroyed) showSaved(sale, arriving = false) }
        }
        returnKeep.clearOnFreshStart(savedInstanceState)
        if (savedInstanceState != null) returnKeep.read()?.let { k ->
            val id = k.getOrNull(0)?.toLongOrNull()
            if (id != null) window.decorView.post { if (!isFinishing && !isDestroyed) startReturn(id, k.getOrNull(1)?.ifEmpty { null }, k.drop(2)) }
        }
        // How this works, the first time it opens on this phone (1 Nov 2026).
        com.innovation313.roshankhata.ui.FeatureIntro.showOnce(this, com.innovation313.roshankhata.ui.FeatureIntro.Topic.COUNTER)
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = leaveCounter()
        })
        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            setNavigationOnClickListener { leaveCounter() }
            // Recent tickets: a return against one, or its void (POS Phase 3).
            menu.add(R.string.pos_recent_sales).setOnMenuItemClickListener { showRecent(); true }
            // The counter's own settings (schema 36): prices with tax. The owner's to change.
            menu.add(R.string.counter_settings).setOnMenuItemClickListener {
                com.innovation313.roshankhata.ui.AccessUi.allowed(this@CounterSaleActivity, dao, com.innovation313.roshankhata.data.Access.Permission.SETTINGS,
                    getString(R.string.counter_settings)) { counterSettings() }
                true
            }
            // Whose piece is this, and is it under warranty (schema 47): where pieces are sold by their number.
            serialItem = menu.add(R.string.serial_find).setOnMenuItemClickListener { findSerial(); true }
            serialItem?.isVisible = false
            // Shifts (21 Oct 2026): the float in, the cash counted out, per person. A big-shop tool (24 Oct 2026).
            shiftItem = menu.add(R.string.shift_title).setOnMenuItemClickListener { startActivity(Intent(this@CounterSaleActivity, ShiftActivity::class.java)); true }
            // Who is at the counter (POS Phase 5): with the big-shop tools, or wherever counter mode is on.
            whoItem = menu.add(R.string.access_who).setOnMenuItemClickListener {
                com.innovation313.roshankhata.ui.AccessUi.signIn(this@CounterSaleActivity, dao) { message = com.innovation313.roshankhata.data.Access.userName ?: getString(R.string.access_owner) }
                true
            }
        }
        showTools()

        val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val words = AndroidWords(this)
        val viewer = KhataDatabase.get(this).viewerCopy
        findViewById<ComposeView>(R.id.counterCompose).setContent {
            androidx.compose.runtime.LaunchedEffect(Unit) { keepTicket(mayRestore = savedInstanceState != null) }
            RoshanTheme(dark = dark, phone = true) {
                ProvideWords(words) {
                    CounterSaleScreen(
                        draft = draft, products = products, parties = parties, onHand = onHand,
                        heldCount = heldCount, message = message,
                        onScan = { scan() },
                        onHold = { hold() },
                        onShowHeld = { showHeld() },
                        onComplete = { if (viewer) toast(R.string.viewer_on_note) else complete() },
                        postedTick = postedTick,
                        scaleRule = scaleRule,
                        loyaltyBalanceOf = { id -> withContext(Dispatchers.IO) { dao.loyaltyBalance(id) } },
                        advanced = advanced,
                        // The promised day for what goes to the account: the khata entry's own question (DuePicker).
                        onChooseDue = { draft.partyName?.let { name -> com.innovation313.roshankhata.ui.DuePicker.choose(this@CounterSaleActivity, com.innovation313.roshankhata.ui.Format.name(name), draft.due) { at -> draft.due = at } } },
                        onShowRecent = { showRecent() },
                        itemHint = com.innovation313.roshankhata.data.TradeVocab.itemHint(this@CounterSaleActivity),
                        payStep = payStep, tools = tools, sellers = sellers,
                        onScanSerial = { line -> scanCode { code -> line.serials = listOf(line.serials.trim(), code).filter { it.isNotEmpty() }.joinToString("\n") } }
                    )
                }
            }
        }
        reload()
        // A job card's "Make the bill": its lines come up on the till, once, on a fresh screen.
        if (savedInstanceState == null) intent.getLongExtra(JobsActivity.EXTRA_JOB, 0L).takeIf { it > 0L }?.let { resumeHeld(it) }
    }

    /**
     * After a ticket (23 Oct 2026, the review): the shelf, the held count and
     * the one customer's balance, read alone — not every customer's balance
     * again. Products and the book's settings do not change with a sale.
     */
    private fun refreshAfterSale(partyId: Long?, balance: Double?) {
        lifecycleScope.launch {
            val stock = withContext(Dispatchers.IO) { runCatching { Counter.onHand(dao) }.getOrDefault(emptyMap()) }
            val heldNow = withContext(Dispatchers.IO) { dao.heldSalesOnce().size }
            onHand = stock; heldCount = heldNow
            if (partyId != null && balance != null) parties = parties.map { if (it.id == partyId) it.copy(balance = balance) else it }
        }
    }

    private fun reload() {
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                Loaded(
                    dao.productsOnce(), dao.partiesWithBalanceOnce(),
                    runCatching { Counter.onHand(dao) }.getOrDefault(emptyMap()),
                    dao.heldSalesOnce().size,
                    com.innovation313.roshankhata.data.BookSettings.isOn(dao.settingValue(com.innovation313.roshankhata.data.BookSettings.PRICES_INCLUDE_TAX)),
                    com.innovation313.roshankhata.data.Loyalty.rule(dao),
                    com.innovation313.roshankhata.data.ScaleCode.rule(dao),
                    com.innovation313.roshankhata.data.BookSettings.counterAdvanced(dao),
                    runCatching { com.innovation313.roshankhata.data.ShopTools.of(dao, com.innovation313.roshankhata.data.BusinessProfile.trade(this@CounterSaleActivity)) }.getOrDefault(emptySet()),
                    runCatching { dao.sellersOnce() }.getOrDefault(emptyList())
                )
            }
            products = loaded.products; parties = loaded.parties; onHand = loaded.onHand; heldCount = loaded.held
            // A kept ticket's lines get their products and shelf back; lines that have them are left alone.
            draft.relink(loaded.products, loaded.onHand)
            draft.pricesIncludeTax = loaded.taxInside
            draft.loyalty = loaded.loyalty
            scaleRule = loaded.scale
            advanced = loaded.advanced
            tools = loaded.tools; sellers = loaded.sellers
            showTools()
        }
    }

    /** The top bar's big-shop items follow the switch; who is at the counter also shows wherever counter mode is on. */
    private fun showTools() {
        shiftItem?.isVisible = advanced
        serialItem?.isVisible = com.innovation313.roshankhata.data.ShopTool.SERIALS in tools
        whoItem?.isVisible = advanced || com.innovation313.roshankhata.data.Access.counterMode || com.innovation313.roshankhata.data.Access.current != null
    }

    /**
     * The counter's settings, two kinds said apart: the book's (prices with
     * their tax inside or not — the computer's counter follows it too) and
     * this phone's receipt printer (an 80 mm roll, the shop's logo at the top,
     * the cash drawer opened on a cash sale; TextReceipt reads them).
     */
    private fun counterSettings() {
        lifecycleScope.launch {
            val on = withContext(Dispatchers.IO) {
                com.innovation313.roshankhata.data.BookSettings.isOn(dao.settingValue(com.innovation313.roshankhata.data.BookSettings.PRICES_INCLUDE_TAX))
            }
            val book = withContext(Dispatchers.IO) {
                listOf(
                    com.innovation313.roshankhata.data.BookSettings.LOYALTY_POINTS_PER_100, com.innovation313.roshankhata.data.BookSettings.LOYALTY_POINT_VALUE,
                    com.innovation313.roshankhata.data.BookSettings.SCALE_PREFIX, com.innovation313.roshankhata.data.BookSettings.SCALE_PRICE,
                    com.innovation313.roshankhata.data.BookSettings.SCALE_PRICE_DECIMALS
                ).associateWith { dao.settingValue(it) }
            }
            val wasAdvanced = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.BookSettings.counterAdvanced(dao) }
            val wasBlockShort = withContext(Dispatchers.IO) {
                com.innovation313.roshankhata.data.BookSettings.isOn(dao.settingValue(com.innovation313.roshankhata.data.BookSettings.BLOCK_NEGATIVE_STOCK))
            }
            val printer = com.innovation313.roshankhata.ui.TextReceipt.settings(this@CounterSaleActivity)
            val hasLogo = com.innovation313.roshankhata.data.BusinessProfile.hasLogo(this@CounterSaleActivity)
            val box = android.widget.CheckBox(this@CounterSaleActivity).apply { setText(R.string.counter_prices_include_tax); isChecked = on }
            val help = android.widget.TextView(this@CounterSaleActivity).apply { setText(R.string.counter_prices_include_tax_help); textSize = 13f }
            // The stock rule (29 Oct 2026): refuse a ticket that takes a product below zero, or only warn (the default).
            val blockShort = android.widget.CheckBox(this@CounterSaleActivity).apply { setText(R.string.pos_block_negative); isChecked = wasBlockShort }
            val blockShortHelp = android.widget.TextView(this@CounterSaleActivity).apply { setText(R.string.pos_block_negative_help); textSize = 13f }
            val head = android.widget.TextView(this@CounterSaleActivity).apply {
                setText(R.string.printer_section); textSize = 15f; setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding(0, (16 * resources.displayMetrics.density).toInt(), 0, 0)
            }
            val wide = android.widget.CheckBox(this@CounterSaleActivity).apply { setText(R.string.printer_width_80); isChecked = printer.wide }
            val logo = android.widget.CheckBox(this@CounterSaleActivity).apply {
                setText(if (hasLogo) R.string.printer_logo else R.string.biz_card_logo_none); isChecked = printer.logo && hasLogo; isEnabled = hasLogo
            }
            val drawer = android.widget.CheckBox(this@CounterSaleActivity).apply { setText(R.string.printer_drawer); isChecked = printer.drawer }
            val drawerHelp = android.widget.TextView(this@CounterSaleActivity).apply { setText(R.string.printer_drawer_help); textSize = 13f }
            // The two for a drawer that stays shut, shown while the drawer is on, as on the computer.
            val otherPin = android.widget.CheckBox(this@CounterSaleActivity).apply { setText(R.string.printer_drawer_pin); isChecked = printer.otherPin }
            val longPulse = android.widget.CheckBox(this@CounterSaleActivity).apply { setText(R.string.printer_drawer_long); isChecked = printer.longPulse }
            fun showDrawer() = listOf(otherPin, longPulse).forEach { it.visibility = if (drawer.isChecked) android.view.View.VISIBLE else android.view.View.GONE }
            showDrawer()
            drawer.setOnCheckedChangeListener { _, _ -> showDrawer() }
            // Tickets print on the printer chosen last without asking (23 Oct 2026, the review); it is changed here.
            val choosePrinter = com.google.android.material.button.MaterialButton(this@CounterSaleActivity).apply {
                setText(R.string.print_choose)
                setOnClickListener { com.innovation313.roshankhata.ui.TextReceipt.choosePrinter(this@CounterSaleActivity, lifecycleScope) }
            }
            fun heading(res: Int) = android.widget.TextView(this@CounterSaleActivity).apply {
                setText(res); textSize = 15f; setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding(0, (16 * resources.displayMetrics.density).toInt(), 0, 0)
            }
            fun number(hint: Int, value: String?) = com.innovation313.roshankhata.ui.FormBox.style(android.widget.EditText(this@CounterSaleActivity)).apply {
                setHint(hint); setText(value.orEmpty()); inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                textDirection = android.view.View.TEXT_DIRECTION_LTR
                // Boxed, they need room between them (a bare line did not).
                layoutParams = android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { topMargin = (8 * resources.displayMetrics.density).toInt() }
            }
            // Loyalty (the book's): points per 100 spent and a point's worth; an empty box keeps it off.
            val perHundred = number(R.string.loyalty_per_100, book[com.innovation313.roshankhata.data.BookSettings.LOYALTY_POINTS_PER_100])
            val pointValue = number(R.string.loyalty_value, book[com.innovation313.roshankhata.data.BookSettings.LOYALTY_POINT_VALUE])
            val loyaltyHelp = android.widget.TextView(this@CounterSaleActivity).apply { setText(R.string.loyalty_help); textSize = 13f }
            // The weighing scale's labels (the book's): their prefix, and whether they carry the price.
            val prefix = number(R.string.scale_prefix, book[com.innovation313.roshankhata.data.BookSettings.SCALE_PREFIX] ?: com.innovation313.roshankhata.data.ScaleCode.DEFAULT_PREFIX).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER; filters = arrayOf(android.text.InputFilter.LengthFilter(2))
            }
            val pricedLabel = android.widget.CheckBox(this@CounterSaleActivity).apply {
                setText(R.string.scale_price); isChecked = com.innovation313.roshankhata.data.BookSettings.isOn(book[com.innovation313.roshankhata.data.BookSettings.SCALE_PRICE])
            }
            // The label's price in the shop's own currency digits (21 Oct 2026): 0 to 3 after the point.
            var decimals = com.innovation313.roshankhata.data.ScaleCode.decimalsOf(book[com.innovation313.roshankhata.data.BookSettings.SCALE_PRICE_DECIMALS])
            val decimalsLabel = android.widget.TextView(this@CounterSaleActivity).apply { setText(R.string.scale_price_decimals); textSize = 14f }
            val example = android.widget.TextView(this@CounterSaleActivity).apply { textSize = 13f }
            fun showExample() { example.text = getString(R.string.scale_price_example, com.innovation313.roshankhata.ui.Format.moneyLtr(com.innovation313.roshankhata.data.ScaleCode.example(decimals))) }
            val decimalsGroup = android.widget.RadioGroup(this@CounterSaleActivity).apply {
                orientation = android.widget.RadioGroup.HORIZONTAL
                (0..3).forEach { d ->
                    addView(android.widget.RadioButton(this@CounterSaleActivity).apply {
                        id = android.view.View.generateViewId(); text = d.toString(); tag = d; isChecked = d == decimals
                    })
                }
                setOnCheckedChangeListener { g, checked -> decimals = g.findViewById<android.view.View>(checked)?.tag as? Int ?: decimals; showExample() }
            }
            showExample()
            val scaleHelp = android.widget.TextView(this@CounterSaleActivity).apply { setText(R.string.scale_help); textSize = 13f }
            val pad = (20 * resources.displayMetrics.density).toInt()
            // The big-shop tools' switch first (24 Oct 2026); tax, loyalty and the scale are shown only while it is on.
            val tools = android.widget.CheckBox(this@CounterSaleActivity).apply { setText(R.string.counter_advanced); isChecked = wasAdvanced }
            val toolsHelp = android.widget.TextView(this@CounterSaleActivity).apply { setText(R.string.counter_advanced_help); textSize = 13f }
            val loyaltyHead = heading(R.string.loyalty_section)
            val scaleHead = heading(R.string.scale_section)
            val bigShop = listOf(box, help, loyaltyHead, perHundred, pointValue, loyaltyHelp, scaleHead, prefix, pricedLabel, scaleHelp)
            fun showBigShop() {
                bigShop.forEach { it.visibility = if (tools.isChecked) android.view.View.VISIBLE else android.view.View.GONE }
                listOf(decimalsLabel, decimalsGroup, example).forEach {
                    it.visibility = if (tools.isChecked && pricedLabel.isChecked) android.view.View.VISIBLE else android.view.View.GONE
                }
            }
            val view = android.widget.LinearLayout(this@CounterSaleActivity).apply {
                orientation = android.widget.LinearLayout.VERTICAL; setPadding(pad, pad / 2, pad, pad / 2)
                listOf(tools, toolsHelp, box, help, blockShort, blockShortHelp, head, wide, logo, drawer, drawerHelp, otherPin, longPulse, choosePrinter,
                    loyaltyHead, perHundred, pointValue, loyaltyHelp,
                    scaleHead, prefix, pricedLabel, decimalsLabel, decimalsGroup, example, scaleHelp).forEach { addView(it) }
            }
            showBigShop()
            tools.setOnCheckedChangeListener { _, _ -> showBigShop() }
            pricedLabel.setOnCheckedChangeListener { _, _ -> showBigShop() }
            val scroll = android.widget.ScrollView(this@CounterSaleActivity).apply { addView(view) }
            MaterialAlertDialogBuilder(this@CounterSaleActivity)
                .setTitle(R.string.counter_settings)
                .setView(scroll)
                .setPositiveButton(R.string.save) { _, _ ->
                    com.innovation313.roshankhata.ui.TextReceipt.setSettings(this@CounterSaleActivity,
                        com.innovation313.roshankhata.ui.TextReceipt.Settings(wide.isChecked, logo.isChecked, drawer.isChecked, otherPin.isChecked, longPulse.isChecked))
                    fun typed(e: android.widget.EditText) = e.text.toString().trim().takeIf { t -> (com.innovation313.roshankhata.data.Digits.parse(t) ?: 0.0) > 0.0 }
                    val p = com.innovation313.roshankhata.data.Digits.toLatin(prefix.text.toString().trim())
                    // Read from the form here, on the main thread; written below.
                    val chosen = listOf(
                        // The owner's word on the big-shop tools, kept either way so the book's own guess no longer decides.
                        com.innovation313.roshankhata.data.BookSettings.COUNTER_ADVANCED to (if (tools.isChecked) "1" else "0"),
                        com.innovation313.roshankhata.data.BookSettings.PRICES_INCLUDE_TAX to (if (box.isChecked) "1" else null),
                        com.innovation313.roshankhata.data.BookSettings.BLOCK_NEGATIVE_STOCK to (if (blockShort.isChecked) "1" else null),
                        com.innovation313.roshankhata.data.BookSettings.LOYALTY_POINTS_PER_100 to typed(perHundred),
                        com.innovation313.roshankhata.data.BookSettings.LOYALTY_POINT_VALUE to typed(pointValue),
                        // The default is kept as nothing (25 Oct 2026): a stored "21" read as a scale in use.
                        com.innovation313.roshankhata.data.BookSettings.SCALE_PREFIX to
                            p.takeIf { it.length == 2 && it.startsWith("2") && it.all(Char::isDigit) && it != com.innovation313.roshankhata.data.ScaleCode.DEFAULT_PREFIX },
                        com.innovation313.roshankhata.data.BookSettings.SCALE_PRICE to (if (pricedLabel.isChecked) "1" else null),
                        com.innovation313.roshankhata.data.BookSettings.SCALE_PRICE_DECIMALS to
                            decimals.takeIf { it != com.innovation313.roshankhata.data.ScaleCode.DEFAULT_DECIMALS }?.toString()
                    )
                    // AppScope, and a refusal is said (22 Dec 2026, BC-1875): on the screen's scope Back left them half
                    // written, and a phone with no room left closed the app.
                    val book = dao
                    val app = applicationContext
                    com.innovation313.roshankhata.data.AppScope.launch {
                        val written = runCatching { chosen.forEach { (key, value) -> book.setSetting(key, value) } }
                        withContext(Dispatchers.Main) {
                            if (written.isFailure) Toast.makeText(app, R.string.save_failed_not_saved, Toast.LENGTH_LONG).show()
                            if (!isFinishing && !isDestroyed) reload()
                        }
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private class Loaded(
        val products: List<Product>, val parties: List<PartyWithBalance>, val onHand: Map<Long, Double?>, val held: Int, val taxInside: Boolean,
        val loyalty: com.innovation313.roshankhata.data.LoyaltyRule?, val scale: com.innovation313.roshankhata.data.ScaleCode.Rule,
        val advanced: Boolean, val tools: Set<com.innovation313.roshankhata.data.ShopTool>, val sellers: List<com.innovation313.roshankhata.data.KhataDao.StaffName>
    )

    /** The camera as a scanner: a pack's barcode rings its product up; an unknown code says so. */
    private fun scan() = scanCode { code ->
        val product = CounterDraft.byCode(products, code)
        // A weighing scale's label (21 Oct 2026): the item and its weight in one code.
        val weighed = if (product == null) com.innovation313.roshankhata.data.ScaleCode.line(code, scaleRule, products) { draft.unitRate(it) } else null
        if (weighed != null) {
            val line = draft.addWeighed(weighed, onHand[weighed.product.id])
            message = line.shortBy?.let { getString(R.string.pos_stock_low, com.innovation313.roshankhata.ui.Calc.trim(onHand[weighed.product.id] ?: 0.0)) }
        } else if (product == null) {
            message = getString(R.string.pos_barcode_unknown) + " (" + code + ")"
        } else {
            val line = draft.add(product, onHand[product.id])
            message = line.shortBy?.let { getString(R.string.pos_stock_low, com.innovation313.roshankhata.ui.Calc.trim(onHand[product.id] ?: 0.0)) }
        }
    }

    /** The camera read once: a pack's barcode, or a piece's own number. */
    private fun scanCode(then: (String) -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(this, options).startScan()
            .addOnSuccessListener { barcode ->
                val code = barcode.rawValue?.trim().orEmpty()
                if (code.isEmpty()) return@addOnSuccessListener
                then(code)
            }
            .addOnFailureListener { toast(R.string.qr_scan_failed) }
    }

    /**
     * Ring the ticket up. Each check a cashier may not pass alone waits for its
     * own manager's PIN (21 Oct 2026: one PIN given for a discount also let the
     * ticket past the credit limit): a price changed on the ticket or an item
     * typed in by hand, a discount past the cap (on the goods before any
     * discount), the credit limit. A second tap while the ticket is being
     * written does nothing.
     */
    private fun complete(priceBy: String? = null, discountBy: String? = null, creditBy: String? = null) {
        if (draft.posting) return
        draft.problem?.let { message = getString(com.innovation313.roshankhata.data.WordIds.string(problemWord(it))); return }
        val access = com.innovation313.roshankhata.data.Access
        val repriced = draft.repriced
        if (priceBy == null && repriced.isNotEmpty() && !access.can(com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT)) {
            message = getString(R.string.pos_price_needs_pin)
            com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT, getString(R.string.pos_price_needs_pin)) { by -> complete(by ?: com.innovation313.roshankhata.data.Access.OWNER, discountBy, creditBy) }
            return
        }
        // A cashier's discount past the cap waits for a manager's PIN (POS Phase 5).
        val discounts = draft.allDiscounts
        if (discountBy == null && access.discountNeedsOverride(discounts, draft.grossTotal)) {
            message = getString(R.string.access_discount_cap, com.innovation313.roshankhata.ui.Format.moneyLtr(draft.grossTotal * com.innovation313.roshankhata.data.Access.CASHIER_DISCOUNT_CAP))
            com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, com.innovation313.roshankhata.data.Access.Permission.DISCOUNT_ANY, getString(R.string.pos_discount)) { by -> complete(priceBy, by ?: com.innovation313.roshankhata.data.Access.OWNER, creditBy) }
            return
        }
        // Past the customer's credit limit (POS Phase 9): a manager's PIN.
        val party = parties.firstOrNull { it.id == draft.partyId }
        val over = draft.creditOver(party?.balance, party?.creditLimit)
        if (over != null && creditBy == null && !access.can(com.innovation313.roshankhata.data.Access.Permission.CREDIT_OVER)) {
            val what = getString(R.string.pos_credit_limit, com.innovation313.roshankhata.ui.Format.moneyLtr(over.first), com.innovation313.roshankhata.ui.Format.moneyLtr(over.second))
            message = what
            com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, com.innovation313.roshankhata.data.Access.Permission.CREDIT_OVER, what) { by -> complete(priceBy, discountBy, by ?: com.innovation313.roshankhata.data.Access.OWNER) }
            return
        }
        if (over != null && creditBy == null) message = getString(R.string.pos_credit_limit, com.innovation313.roshankhata.ui.Format.moneyLtr(over.first), com.innovation313.roshankhata.ui.Format.moneyLtr(over.second))
        val change = draft.change
        val priceDetail = if (repriced.isNotEmpty()) draft.repricedDetail() else null
        // A manager's discount and every price that is not the product's own are written down with the sale,
        // in its transaction (22 Oct 2026, the review: written before, they named no sale and stayed when the
        // ticket was then refused). The ticket is taken here, once: what is scanned meanwhile is the next one's.
        val notes = listOfNotNull(
            discountBy?.let { com.innovation313.roshankhata.data.AuditLog(user = it, action = com.innovation313.roshankhata.data.AuditAction.DISCOUNT_OVERRIDE, detail = com.innovation313.roshankhata.ui.Format.money(discounts)) },
            priceDetail?.let { com.innovation313.roshankhata.data.AuditLog(user = priceBy ?: access.userName, action = com.innovation313.roshankhata.data.AuditAction.PRICE_CHANGED, detail = it) }
        )
        val ticket = draft.snapshot(notes = notes)
        draft.posting = true
        // Before the sale is written, not after: a ticket already posted is never put back on the till (BC-1877). Refused,
        // the till keeps its lines and they are kept again.
        forgetTicket()
        // The post runs where a rebuilt screen cannot cancel it, and the ticket comes off the till the moment
        // the sale is written (23 Oct 2026, the review: turned, or a Bluetooth scanner connecting, between the
        // commit and the clearing, the screen came back with the same lines and Complete posted them again).
        // The draft is the screen's ViewModel's: the rebuilt screen sees it posting, then cleared.
        val held = draft
        val book = dao
        val app = applicationContext
        val work = com.innovation313.roshankhata.data.AppScope.async {
            try {
                val posted = runCatching { Counter.post(book, ticket) }
                posted.onSuccess {
                    withContext(Dispatchers.Main) { held.clearAfter(ticket) }
                    // Today's copy of the book follows the sales (a minute after the last one).
                    com.innovation313.roshankhata.data.Snapshots.afterSale(app)
                }
                // The receipt's figures: a sale posted whose receipt cannot be read is still posted.
                posted.map { id ->
                    runCatching {
                        val sale = book.saleWithLines(id)!!
                        // The customer's balance alone (23 Oct 2026, the review: the whole book's balances were summed for it).
                        Triple(sale, sale.sale.partyId?.let { pid -> book.liveBalance(pid) },
                            com.innovation313.roshankhata.data.Loyalty.onReceipt(book, sale.sale))
                    }.getOrNull()
                }
            } finally {
                withContext(NonCancellable + Dispatchers.Main) { held.posting = false }
            }
        }
        lifecycleScope.launch {
            val result = work.await()
            // A screen rebuilt meanwhile shows nothing of it: the sale is in Recent sales.
            if (isFinishing || isDestroyed) return@launch
            result.onSuccess { receipt ->
                    message = null
                    postedTick++
                    if (receipt == null) { reload(); return@onSuccess }
                    val (sale, balance, points) = receipt
                    refreshAfterSale(sale.sale.partyId, balance)
                    val words = AndroidWords(this@CounterSaleActivity)
                    val shop = com.innovation313.roshankhata.data.BusinessProfile.receiptHeader(this@CounterSaleActivity)
                    val text = SaleReceiptText.build(words, shop, sale, balance, points)
                    // A sale paid at least partly in cash opens the drawer now, printed or not (8 Nov 2026, L112).
                    val cash = sale.payments.any { it.method == com.innovation313.roshankhata.data.PaymentMethod.CASH && it.amount > 0.0 }
                    if (cash) com.innovation313.roshankhata.ui.TextReceipt.kickDrawer(this@CounterSaleActivity, lifecycleScope)
                    // The sale-saved sheet (3 Nov 2026, the owner's mockup): the tick, the number, and the change
                    // to hand back on its own gold chip — it was a few words at the end of a dialog's title.
                    showSaved(SavedSale(getString(R.string.pos_posted, sale.sale.saleNumber), change, text))
                }.onFailure { e ->
                    android.util.Log.w("RoshanKhata", "sale not posted: " + com.innovation313.roshankhata.data.LogText.trace(e))
                    message = when (e) {
                        is Counter.ExpiredStock -> getString(R.string.pos_expired_stock, e.item, com.innovation313.roshankhata.ui.Calc.trim(e.fresh))
                        is Counter.ShortStock -> getString(R.string.pos_short_stock, e.item, com.innovation313.roshankhata.ui.Calc.trim(e.onHand))
                        else -> failWord(e, R.string.pos_post_failed)
                    }
                    // A number the book says a customer has: a slip of the scanner, or a piece bought back. Asked, never guessed.
                    if (e is com.innovation313.roshankhata.data.Serials.AlreadySold) { message = null; askSoldAgain(e.piece) { draft.soldAgain += e.piece.serial; complete(priceBy, discountBy, creditBy) } }
                    // A held ticket another counter rang up meanwhile: this one is no longer held.
                    // A job card keeps its name: let go, a second press would bill the same work again.
                    if (e is com.innovation313.roshankhata.data.CounterRefused && e.why == com.innovation313.roshankhata.data.CounterRefused.Why.HELD_GONE && draft.jobNumber == null) draft.heldId = null
                }
        }
    }

    /** "This number was sold on S-000012 to Bilal. Sell it again?" */
    private fun askSoldAgain(p: com.innovation313.roshankhata.data.Serials.Sold, yes: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.serial_label)
            .setMessage(getString(R.string.serial_sold_before, com.innovation313.roshankhata.ui.Format.ltr(p.serial), com.innovation313.roshankhata.ui.Format.ltr(p.saleNumber),
                p.customer?.let { com.innovation313.roshankhata.ui.Format.name(it) } ?: getString(R.string.pos_walk_in)))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.serial_sell_again) { _, _ -> yes() }
            .show()
    }

    /** Whose piece is this: the shared finder in a dialog, with the camera to read the number. */
    private fun findSerial() {
        val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val words = AndroidWords(this)
        val book = dao
        val view = ComposeView(this)
        val dialog = MaterialAlertDialogBuilder(this).setTitle(R.string.serial_find).setView(view).setPositiveButton(R.string.close, null).create()
        dialog.show()
        com.innovation313.roshankhata.ui.FormFocus.allowKeyboard(dialog)
        com.innovation313.roshankhata.ui.KeyboardFollow.dialog(dialog)
        view.setContent {
            RoshanTheme(dark = dark, phone = true) {
                ProvideWords(words) { com.innovation313.roshankhata.screens.SerialFinder(book, onScan = { put -> scanCode(put) }) }
            }
        }
    }

    /** The price list of the customer [id] ([com.innovation313.roshankhata.data.PriceTier]). */
    private fun tierOf(id: Long?): String? = parties.firstOrNull { it.id == id }?.priceTier

    /** The sale-saved sheet; [arriving] false puts it back as it was after the screen was rebuilt (22 Dec 2026: the change was gone). */
    private fun showSaved(sale: SavedSale, arriving: Boolean = true) {
        savedSale = sale
        com.innovation313.roshankhata.ui.SaleSavedSheet.show(
            this,
            title = sale.title,
            change = sale.change,
            receipt = sale.receipt,
            // The paired Bluetooth receipt printer (POS Phase 8), the ticket as a picture the roll's width.
            onPrint = {
                // The drawer already opened when the sale was saved: the print does not kick it again.
                com.innovation313.roshankhata.ui.TextReceipt.print(this, lifecycleScope, sale.receipt, cash = false, direct = true)
            },
            onShare = {
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, sale.receipt), getString(R.string.pos_receipt)))
            },
            arriving = arriving,
            onClosed = { if (savedSale === sale) savedSale = null }
        )
    }

    /**
     * A failed counter write in the till's own words ([counterFailWord]), else [fallback]; the English
     * reason only in the log. The fallback is the phone's own resource: WordIds holds only the words
     * the shared sources name.
     */
    private fun failWord(e: Throwable, fallback: Int): String {
        val name = com.innovation313.roshankhata.screens.counterFailWord(e, "")
        return if (name.isEmpty()) getString(fallback) else getString(com.innovation313.roshankhata.data.WordIds.string(name))
    }

    /**
     * Back, on a ticket being rung up, asks first (8 Nov review M66: eight lines vanished on one Back, even from the
     * payment step). An empty counter leaves at once.
     */
    private fun leaveCounter() {
        if (payStep.value && !draft.isEmpty && !draft.posting) { payStep.value = false; return }
        if (draft.isEmpty || draft.posting) { finish(); return }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.form_discard_title)
            .setMessage(R.string.pos_leave_msg)
            .setNegativeButton(R.string.bp_leave_keep, null)
            .setPositiveButton(R.string.bp_leave_discard) { _, _ -> forgetTicket(); finish() }
            .show()
    }

    /** Park the ticket; cleared only once it is safely held (21 Oct 2026: a failed hold lost it). */
    private fun hold(sure: Boolean = false) {
        if (draft.posting || draft.lines.isEmpty()) return
        if (!sure && draft.holdLoses) {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.pos_hold)
                .setMessage(R.string.pos_hold_loses)
                .setPositiveButton(R.string.pos_hold_anyway) { _, _ -> hold(sure = true) }
                .setNegativeButton(R.string.cancel, null)
                .show()
            return
        }
        draft.posting = true
        // As complete(): written where a rebuilt screen cannot cancel it, the till cleared once it is held.
        val till = draft
        // The ticket is taken here, on the main thread, before anything is written (23 Oct 2026, the review:
        // the draft was read on the IO thread and then wiped, so a line scanned meanwhile was lost).
        val ticket = Counter.holdTicket(till)
        val book = dao
        val work = com.innovation313.roshankhata.data.AppScope.async {
            try {
                runCatching { Counter.hold(book, ticket) }.also { r ->
                    if (r.isSuccess) withContext(Dispatchers.Main) { till.clearAfter(ticket) }
                }
            } finally {
                withContext(NonCancellable + Dispatchers.Main) { till.posting = false }
            }
        }
        lifecycleScope.launch {
            val held = work.await()
            if (isFinishing || isDestroyed) return@launch
            held.onSuccess { reload() }
                .onFailure { e ->
                    android.util.Log.w("RoshanKhata", "ticket not held: " + com.innovation313.roshankhata.data.LogText.trace(e))
                    message = failWord(e, R.string.pos_hold_failed)
                }
        }
    }

    /** A held ticket, or a job card whose bill is wanted, back on the till; the ticket open there is parked first. */
    private fun resumeHeld(heldId: Long) {
        lifecycleScope.launch {
            // The ticket already open: read back, what was added to it since was thrown away (BC-3062).
            if (draft.heldId == heldId && draft.lines.isNotEmpty()) return@launch
            val full = withContext(Dispatchers.IO) { dao.saleWithLines(heldId) } ?: return@launch
            // A ticket being rung up is parked first, never wiped (8 Nov review M65).
            if (draft.lines.isNotEmpty() && draft.heldId != heldId) {
                if (draft.posting) return@launch
                val parked = Counter.holdTicket(draft)
                // Charge waits while the open ticket is parked, as it does for Hold (21 Dec 2026 review, L4,
                // BC-1581): a ticket charged meanwhile was also kept as held, and charging that later sold it twice.
                draft.posting = true
                // As hold(): on the app's scope and cleared with it, or the screen turned in between kept the
                // ticket on the till as well as held (23 Dec 2026, R6a-02's sibling, BC-3301).
                val till = draft
                val ok = com.innovation313.roshankhata.data.AppScope.async {
                    try {
                        runCatching { Counter.hold(dao, parked) }.isSuccess.also { held ->
                            if (held) withContext(NonCancellable + Dispatchers.Main) { till.clearAfter(parked) }
                        }
                    } finally {
                        withContext(NonCancellable + Dispatchers.Main) { till.posting = false }
                    }
                }.await()
                if (!ok) { message = getString(R.string.pos_hold_failed); return@launch }
            }
            val goods = products.ifEmpty { withContext(Dispatchers.IO) { dao.productsOnce() } }
            val shelf = onHand.ifEmpty { withContext(Dispatchers.IO) { runCatching { Counter.onHand(dao) }.getOrDefault(emptyMap()) } }
            val list = tierOf(full.sale.partyId) ?: full.sale.partyId?.let { pid -> withContext(Dispatchers.IO) { dao.getParty(pid)?.priceTier } }
            val advance = if (full.sale.jobState != null) withContext(Dispatchers.IO) { dao.jobAdvance(heldId) } else 0.0
            draft.load(full, onHandOf = { shelf[it] }, productOf = { id -> goods.firstOrNull { it.id == id } }, tier = list, jobAdvance = advance)
        }
    }

    private fun showHeld() {
        lifecycleScope.launch {
            val held = withContext(Dispatchers.IO) { dao.heldSalesOnce() }
            if (held.isEmpty()) return@launch
            val labels = held.map { (it.customerName ?: getString(R.string.pos_walk_in)) dot com.innovation313.roshankhata.ui.Format.moneyLtr(it.grandTotal) }.toTypedArray()
            MaterialAlertDialogBuilder(this@CounterSaleActivity)
                .setTitle(com.innovation313.roshankhata.data.Digits.string(resources, R.string.pos_held_tickets, held.size))
                .setItems(labels) { _, i -> resumeHeld(held[i].id) }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    /**
     * What a ticket or return list shows for a search: the rows found, in their order, and each one's line. Worked out
     * off the main thread (2 Dec 2026, the ANR audit's M3: 60 days of tickets found and written out at each key took
     * 0.2-1 s of the main thread on a busy counter).
     */
    private class Found<T>(val rows: List<T>, val lines: List<String>)

    /**
     * The tickets of [rows] that [query] finds (SaleSearch's rule) and their lines; [walkIn] and [voidWord] are the
     * screen's words, read on the main thread. On Dispatchers.Default: reads only its arguments.
     */
    private fun ticketLines(
        rows: List<com.innovation313.roshankhata.data.SaleSummary>, query: String, walkIn: String, voidWord: String
    ): Found<com.innovation313.roshankhata.data.SaleSummary> {
        val found = com.innovation313.roshankhata.data.SaleSearch.matching(rows, query)
        return Found(found, found.map { s ->
            s.saleNumber dot (s.customerName ?: walkIn) dot com.innovation313.roshankhata.ui.Format.money(s.grandTotal) dot
                (if (s.status == com.innovation313.roshankhata.data.SaleStatus.VOID) voidWord else null)
        })
    }

    /** The same for the returns list (SaleSearch.matchingReturns). On Dispatchers.Default: reads only its arguments. */
    private fun returnLines(
        rows: List<com.innovation313.roshankhata.data.ReturnSummary>, query: String, walkIn: String, voidWord: String
    ): Found<com.innovation313.roshankhata.data.ReturnSummary> {
        val found = com.innovation313.roshankhata.data.SaleSearch.matchingReturns(rows, query)
        return Found(found, found.map { r ->
            r.returnNumber dot (r.customerName ?: walkIn) dot com.innovation313.roshankhata.ui.Format.money(r.total) dot
                (if (r.status != "done") voidWord else null)
        })
    }

    /**
     * A list's search box: each change (after [SEARCH_PAUSE_MS] of quiet) is worked out by [find] off the main thread
     * through [render], the newest asking only, and [show]n on the main thread.
     */
    private fun <T> searchAsTyped(box: android.widget.EditText, render: com.innovation313.roshankhata.ui.LatestRender, find: (String) -> Found<T>, show: (Found<T>) -> Unit) {
        box.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) {
                val query = box.text.toString()
                render.show(SEARCH_PAUSE_MS, compute = { find(query) }, shown = show)
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
    }

    /** The last 60 days' tickets, searchable by number or customer (M69); one tapped offers a return (goods back) or a void. */
    private fun showRecent() {
        lifecycleScope.launch {
            val now = System.currentTimeMillis()
            val rows = withContext(Dispatchers.IO) { dao.salesBetween(now - 60L * 24 * 60 * 60 * 1000, now + 60_000) }
            if (rows.isEmpty()) { toast(R.string.pos_tickets_none); return@launch }
            val walkIn = getString(R.string.pos_walk_in)
            val voidWord = getString(R.string.pos_status_void)
            val first = withContext(Dispatchers.Default) { ticketLines(rows, "", walkIn, voidWord) }
            if (isFinishing || isDestroyed) return@launch
            val box = com.innovation313.roshankhata.ui.FormBox.style(android.widget.EditText(this@CounterSaleActivity)).apply { hint = getString(R.string.pos_ticket_search) }
            val adapter = android.widget.ArrayAdapter<String>(this@CounterSaleActivity, android.R.layout.simple_list_item_1, ArrayList())
            val list = android.widget.ListView(this@CounterSaleActivity).apply { this.adapter = adapter }
            var shown = first.rows
            adapter.addAll(first.lines)
            val render = com.innovation313.roshankhata.ui.LatestRender(lifecycleScope)
            searchAsTyped(box, render, find = { q -> ticketLines(rows, q, walkIn, voidWord) }) { found ->
                shown = found.rows
                adapter.clear()
                adapter.addAll(found.lines)
            }
            val column = com.innovation313.roshankhata.ui.FormBox.column(this@CounterSaleActivity, box)
            column.addView(list, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, (resources.displayMetrics.heightPixels * 0.5).toInt()))
            var dlg: androidx.appcompat.app.AlertDialog? = null
            list.setOnItemClickListener { _, _, i, _ ->
                    val s = shown[i]
                    dlg?.dismiss()
                    // A voided ticket has nothing left to do but be read: its receipt, with Void on it (22 Dec 2026: the
                    // tap only closed the list).
                    if (s.status != com.innovation313.roshankhata.data.SaleStatus.DONE) { reprintReceipt(s.id); return@setOnItemClickListener }
                    lifecycleScope.launch {
                        // The ticket's posted returns: each can be printed as a credit note (29 Oct 2026).
                        val back = withContext(Dispatchers.IO) { runCatching { dao.returnsOfSale(s.id) }.getOrDefault(emptyList()) }
                        // Void and correct (3 Nov 2026): the void, then the ticket's goods back on the counter to fix.
                        val actions = arrayListOf(getString(R.string.pos_make_invoice), getString(R.string.pos_return), getString(R.string.pos_void), getString(R.string.pos_void_correct), getString(R.string.pos_receipt)) +
                            back.map { getString(R.string.doc_kind_credit_note) dot it.returnNumber }
                        MaterialAlertDialogBuilder(this@CounterSaleActivity)
                            .setTitle(s.saleNumber)
                            .setItems(actions.toTypedArray()) { _, which ->
                                when (which) {
                                    // The ticket as an A4 invoice (21 Oct 2026): made once, then opened to print or share.
                                    0 -> openInvoice(s.id)
                                    // Who allowed it goes to the DAO, which refuses a void or return nobody allowed (23 Oct 2026).
                                    1 -> com.innovation313.roshankhata.ui.AccessUi.allowed(this@CounterSaleActivity, dao, com.innovation313.roshankhata.data.Access.Permission.RETURN, getString(R.string.pos_return) + " " + s.saleNumber) { by -> startReturn(s.id, by) }
                                    2 -> com.innovation313.roshankhata.ui.AccessUi.allowed(this@CounterSaleActivity, dao, com.innovation313.roshankhata.data.Access.Permission.VOID, getString(R.string.pos_void) + " " + s.saleNumber) { by -> askVoid(s.id, s.saleNumber, by) }
                                    // Only onto an empty counter: the ticket being rung up is never cleared to make room.
                                    3 -> if (!draft.isEmpty) { message = getString(R.string.pos_void_till_busy); toast(R.string.pos_void_till_busy) }
                                        else com.innovation313.roshankhata.ui.AccessUi.allowed(this@CounterSaleActivity, dao, com.innovation313.roshankhata.data.Access.Permission.VOID, getString(R.string.pos_void) + " " + s.saleNumber) { by -> askVoid(s.id, s.saleNumber, by, correct = true) }
                                    // The receipt again (8 Nov review M68): out of paper once left no way back to it.
                                    4 -> reprintReceipt(s.id)
                                    else -> back.getOrNull(which - 5)?.let { openCreditNote(it.id) }
                                }
                            }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    }
            }
            dlg = MaterialAlertDialogBuilder(this@CounterSaleActivity)
                .setTitle(R.string.pos_recent_sales)
                .setView(column)
                .setNeutralButton(R.string.doc_kind_credit_note) { _, _ -> showReturns() }
                .setNegativeButton(R.string.close, null)
                .setOnDismissListener { render.cancel() }
                .show()
        }
    }

    /** The last 60 days' returns, searchable: a credit note to print, or the return voided (M69, 8 Nov 2026). */
    private fun showReturns() {
        lifecycleScope.launch {
            val now = System.currentTimeMillis()
            val all = withContext(Dispatchers.IO) { runCatching { dao.returnsBetween(now - 60L * 24 * 60 * 60 * 1000, now + 60_000) }.getOrNull() }
            // A list that could not be read is not an empty one, and an empty one is not an empty ticket (BC-3059).
            if (all == null) { toast(R.string.read_failed); return@launch }
            if (all.isEmpty()) { toast(R.string.pos_returns_none); return@launch }
            val walkIn = getString(R.string.pos_walk_in)
            val voidWord = getString(R.string.pos_status_void)
            val first = withContext(Dispatchers.Default) { returnLines(all, "", walkIn, voidWord) }
            if (isFinishing || isDestroyed) return@launch
            val box = com.innovation313.roshankhata.ui.FormBox.style(android.widget.EditText(this@CounterSaleActivity)).apply { hint = getString(R.string.pos_ticket_search) }
            val adapter = android.widget.ArrayAdapter<String>(this@CounterSaleActivity, android.R.layout.simple_list_item_1, ArrayList())
            val list = android.widget.ListView(this@CounterSaleActivity).apply { this.adapter = adapter }
            var shown = first.rows
            adapter.addAll(first.lines)
            val render = com.innovation313.roshankhata.ui.LatestRender(lifecycleScope)
            searchAsTyped(box, render, find = { q -> returnLines(all, q, walkIn, voidWord) }) { found ->
                shown = found.rows
                adapter.clear()
                adapter.addAll(found.lines)
            }
            val column = com.innovation313.roshankhata.ui.FormBox.column(this@CounterSaleActivity, box)
            column.addView(list, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, (resources.displayMetrics.heightPixels * 0.5).toInt()))
            var dlg: androidx.appcompat.app.AlertDialog? = null
            list.setOnItemClickListener { _, _, i, _ ->
                val r = shown[i]
                dlg?.dismiss()
                val actions = if (r.status == "done") arrayOf(getString(R.string.doc_kind_credit_note), getString(R.string.pos_void_return)) else arrayOf(getString(R.string.doc_kind_credit_note))
                MaterialAlertDialogBuilder(this@CounterSaleActivity)
                    .setTitle(r.returnNumber)
                    .setItems(actions) { _, which ->
                        if (which == 0) openCreditNote(r.id)
                        else com.innovation313.roshankhata.ui.AccessUi.allowed(this@CounterSaleActivity, dao, com.innovation313.roshankhata.data.Access.Permission.VOID, getString(R.string.pos_void_return) + " " + r.returnNumber) { by -> askVoidReturn(r.id, r.returnNumber, by) }
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
            dlg = MaterialAlertDialogBuilder(this@CounterSaleActivity)
                .setTitle(R.string.doc_kind_credit_note)
                .setView(column)
                .setNegativeButton(R.string.close, null)
                .setOnDismissListener { render.cancel() }
                .show()
        }
    }

    private fun askVoidReturn(returnId: Long, number: String, allowedBy: String?) {
        val input = com.innovation313.roshankhata.ui.FormBox.style(android.widget.EditText(this)).apply { hint = getString(R.string.pos_void_reason) }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.pos_void_return)
            .setMessage(number)
            .setView(com.innovation313.roshankhata.ui.FormBox.column(this, input))
            .setPositiveButton(R.string.pos_void_return) { _, _ ->
                val reason = input.text.toString().trim()
                if (reason.isEmpty()) { toast(R.string.pos_err_reason); return@setPositiveButton }
                val book = dao
                val app = applicationContext
                // Written where leaving or turning the screen cannot cut it off, as a sale is (22 Dec 2026, BC-1878).
                val work = com.innovation313.roshankhata.data.AppScope.async {
                    val refusal = runCatching { book.returnVoidRefusal(returnId) }.getOrNull()
                    val ok = refusal == null && runCatching { book.voidReturn(returnId, reason, allowedBy = allowedBy) }.getOrDefault(false)
                    if (ok) com.innovation313.roshankhata.data.Snapshots.afterSale(app)
                    refusal to ok
                }
                lifecycleScope.launch {
                    val (refusal, ok) = work.await()
                    if (ok) reload()
                    message = when {
                        ok -> getString(R.string.audit_return_voided) + " " + number
                        refusal == com.innovation313.roshankhata.data.SaleMath.VoidRefusal.DAY_CLOSED -> getString(R.string.pos_return_void_day_closed)
                        refusal == com.innovation313.roshankhata.data.SaleMath.VoidRefusal.SHIFT_CLOSED -> getString(R.string.pos_return_void_shift_closed)
                        else -> getString(R.string.pos_void_failed)
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** A posted ticket's receipt, printed or shared again from Recent sales. */
    private fun reprintReceipt(saleId: Long) {
        lifecycleScope.launch {
            val built = withContext(Dispatchers.IO) {
                runCatching {
                    val full = dao.saleWithLines(saleId) ?: return@runCatching null
                    Triple(full, full.sale.partyId?.let { dao.liveBalance(it) }, com.innovation313.roshankhata.data.Loyalty.onReceipt(dao, full.sale))
                }.getOrNull()
            }
            if (isFinishing || isDestroyed) return@launch
            if (built == null) { toast(R.string.ledger_report_failed); return@launch }
            val (sale, balance, points) = built
            val shop = com.innovation313.roshankhata.data.BusinessProfile.receiptHeader(this@CounterSaleActivity)
            val voided = sale.sale.status == com.innovation313.roshankhata.data.SaleStatus.VOID
            val receipt = SaleReceiptText.build(AndroidWords(this@CounterSaleActivity), shop, sale, balance, points)
            // Said on the paper itself, not only in the title: a voided ticket's print must not pass for a sale's.
            val text = if (voided) "*** " + getString(R.string.pos_status_void) + " ***\n" + receipt else receipt
            MaterialAlertDialogBuilder(this@CounterSaleActivity)
                .setTitle(sale.sale.saleNumber dot if (voided) getString(R.string.pos_status_void) else null)
                .setMessage(text)
                .setPositiveButton(R.string.print_short) { _, _ ->
                    com.innovation313.roshankhata.ui.TextReceipt.print(this@CounterSaleActivity, lifecycleScope, text, cash = false, direct = true)
                }
                .setNeutralButton(R.string.share) { _, _ ->
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), getString(R.string.pos_receipt)))
                }
                .setNegativeButton(R.string.close, null)
                .show()
        }
    }

    /**
     * The exchange's second half (3 Nov 2026, [CounterDraft.startExchange]): the empty counter takes the same
     * customer and, for a cash refund, that refund as its first cash payment, so only the difference is collected.
     */
    private fun startExchange(returnId: Long) {
        lifecycleScope.launch {
            val ret = withContext(Dispatchers.IO) { runCatching { dao.getReturn(returnId) }.getOrNull() }?.takeIf { !it.isDeleted } ?: return@launch
            if (isFinishing || isDestroyed) return@launch
            if (!draft.isEmpty) { message = getString(R.string.pos_void_till_busy); return@launch }
            draft.startExchange(ret, tierOf(ret.partyId))
            message = if (ret.refundMethod == com.innovation313.roshankhata.data.PaymentMethod.CASH && ret.refundAmount > 0.0)
                getString(R.string.pos_exchange_started_cash, ret.returnNumber, com.innovation313.roshankhata.ui.Format.moneyLtr(ret.refundAmount))
            else getString(R.string.pos_exchange_started, ret.returnNumber)
        }
    }

    /**
     * A return's slip on the paired receipt printer (3 Nov 2026): the lines the computer prints too
     * ([com.innovation313.roshankhata.data.ReturnReceiptText]), read back from the rows just written. A cash refund
     * opens the drawer as the slip prints, when the drawer is set to (the money goes back out of it).
     */
    private fun printReturnSlip(returnId: Long) {
        lifecycleScope.launch {
            val words = AndroidWords(this@CounterSaleActivity)
            val shop = com.innovation313.roshankhata.data.BusinessProfile.businessName(this@CounterSaleActivity) ?: getString(R.string.app_name)
            val slip = withContext(Dispatchers.IO) {
                runCatching {
                    val ret = dao.getReturn(returnId)?.takeIf { !it.isDeleted } ?: return@runCatching null
                    val saleNumber = ret.saleId?.let { dao.getSale(it)?.saleNumber }
                    val balance = ret.partyId?.let { dao.liveBalance(it) }
                    ret to com.innovation313.roshankhata.data.ReturnReceiptText.lines(words, shop, ret, dao.returnItems(returnId), saleNumber, balance)
                }.getOrNull()
            }
            // The return is written either way; only its slip could not be read back to print.
            if (slip == null) { toast(R.string.ledger_report_failed); return@launch }
            if (isFinishing || isDestroyed) return@launch
            com.innovation313.roshankhata.ui.TextReceipt.print(
                this@CounterSaleActivity, lifecycleScope,
                com.innovation313.roshankhata.data.ReturnReceiptText.text(slip.second),
                cash = com.innovation313.roshankhata.data.ReturnReceiptText.cashOut(slip.first), direct = true
            )
        }
    }

    /**
     * A return as a credit note ([com.innovation313.roshankhata.data.NoteDocument.creditNote]): what came back
     * and what the customer is credited, in the shop's invoice design, opened to read, print or share. Drawn
     * from the return itself and never saved — the return already holds the money.
     */
    private fun openCreditNote(returnId: Long) {
        lifecycleScope.launch {
            // The customer the return was his (none for a walk-in): the preview's Share marks it in the send log (J2, 7 Dec 2026).
            var sentParty = 0L
            val file = withContext(Dispatchers.IO) {
                val ret = dao.getReturn(returnId)?.takeIf { !it.isDeleted } ?: return@withContext null
                val items = dao.returnItems(returnId)
                val party = ret.partyId?.let { dao.getParty(it) }
                sentParty = party?.id ?: 0L
                val (doc, lines) = com.innovation313.roshankhata.data.NoteDocument.creditNote(ret, items, party, getString(R.string.pos_walk_in))
                val design = dao.newestDocumentTemplate() ?: 1
                runCatching { com.innovation313.roshankhata.data.InvoicePdfExport.build(this@CounterSaleActivity, doc.copy(templateId = design), lines) }.getOrNull()
            }
            if (file == null) { toast(R.string.invoice_pdf_failed); return@launch }
            com.innovation313.roshankhata.ui.PdfShare.open(
                this@CounterSaleActivity, file, sentParty = sentParty, sentKind = com.innovation313.roshankhata.data.SentKind.PDF.takeIf { sentParty > 0L }
            )
        }
    }

    /** The sale's A4 invoice ([com.innovation313.roshankhata.data.SaleInvoice]), opened in the invoice editor to print or share. */
    private fun openInvoice(saleId: Long) {
        lifecycleScope.launch {
            val id = withContext(Dispatchers.IO) {
                runCatching { com.innovation313.roshankhata.data.SaleInvoice.of(dao, saleId, AndroidWords(this@CounterSaleActivity)) }.getOrNull()
            }
            if (id == null) { toast(R.string.invoice_pdf_failed); return@launch }
            startActivity(Intent(this@CounterSaleActivity, InvoiceEditorActivity::class.java).putExtra(InvoiceEditorActivity.EXTRA_INVOICE_ID, id))
        }
    }

    /**
     * Voids a ticket with its reason. With [correct] (3 Nov 2026, "Sale theek karein"), its goods then come back on
     * the empty counter as a new ticket to fix and complete ([CounterDraft.reRing]): the voided one stays in the
     * book with its reason and its audit row, and the money is taken again on the corrected ticket.
     */
    private fun askVoid(saleId: Long, number: String, allowedBy: String?, correct: Boolean = false) {
        val input = com.innovation313.roshankhata.ui.FormBox.style(android.widget.EditText(this)).apply { hint = getString(R.string.pos_void_reason) }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.pos_void)
            .setMessage(getString(R.string.pos_void_confirm, number))
            .setView(com.innovation313.roshankhata.ui.FormBox.column(this, input))
            .setPositiveButton(R.string.pos_void) { _, _ ->
                val reason = input.text.toString().trim()
                if (reason.isEmpty()) { toast(R.string.pos_err_reason); return@setPositiveButton }
                val book = dao
                val app = applicationContext
                val till = draft
                val goods = products
                // The void, and with it the ticket put back to correct, run where a rebuilt screen cannot cut them off (22
                // Dec 2026, BC-1878: turned after the void was written, the goods never came back on the counter). The
                // till is the ViewModel's, so the rebuilt screen has the lines.
                val work = com.innovation313.roshankhata.data.AppScope.async {
                    // A ticket with goods already back, or from a day that is closed, is not voided:
                    // a return is the way (21 Oct 2026), and the screen says which.
                    val refusal = runCatching { book.voidRefusal(saleId) }.getOrNull()
                    val done = if (refusal != null) null else runCatching { book.voidSale(saleId, reason, allowedBy = allowedBy) }
                    val ok = done?.getOrNull() == true
                    if (ok) com.innovation313.roshankhata.data.Snapshots.afterSale(app)
                    done?.exceptionOrNull()?.let { android.util.Log.w("RoshanKhata", "sale not voided: " + com.innovation313.roshankhata.data.LogText.trace(it)) }
                    val again = if (!ok || !correct) null else runCatching {
                        book.saleWithLines(saleId)?.let { full -> Triple(full, book.pointsSpentOn(saleId, full.sale.saleNumber), Counter.onHand(book)) }
                    }.getOrNull()
                    val rung = again != null && withContext(Dispatchers.Main) {
                        val (full, spentPoints, stock) = again
                        // Only onto an empty counter, asked again here: the ticket being rung up is never cleared.
                        if (till.isEmpty) {
                            till.reRing(full, onHandOf = { stock[it] }, productOf = { id -> goods.firstOrNull { it.id == id } }, pointsSpent = spentPoints, tier = tierOf(full.sale.partyId))
                            true
                        } else false
                    }
                    Voided(refusal, done?.exceptionOrNull(), ok, rung)
                }
                lifecycleScope.launch {
                    val v = work.await()
                    val ok = v.ok
                    val refusal = v.refusal
                    if (v.rung) {
                        message = getString(R.string.pos_void_corrected, number)
                        reload()
                        return@launch
                    }
                    message = when {
                        ok -> getString(R.string.pos_voided) + " " + number
                        refusal != null -> com.innovation313.roshankhata.screens.voidRefusalWord(refusal, "")
                            .let { w -> if (w.isEmpty()) getString(R.string.pos_void_failed) else getString(com.innovation313.roshankhata.data.WordIds.string(w)) }
                        else -> v.failure?.let { failWord(it, R.string.pos_void_failed) }
                            ?: getString(R.string.pos_void_failed)
                    }
                    reload()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** What came of a void: why it was refused, or what went wrong; [rung]: its goods are back on the counter to correct. */
    private class Voided(val refusal: com.innovation313.roshankhata.data.SaleMath.VoidRefusal?, val failure: Throwable?, val ok: Boolean, val rung: Boolean)

    /** Goods back against a ticket: the shared ReturnForm in a dialog, posted in one transaction. */
    private fun startReturn(saleId: Long, allowedBy: String?, resume: List<String>? = null) {
        lifecycleScope.launch {
            val full = withContext(Dispatchers.IO) { dao.saleWithLines(saleId) } ?: return@launch
            val back = withContext(Dispatchers.IO) { dao.returnedOfSale(saleId) }.associate { it.saleItemId to it.qty }
            val creditedBefore = withContext(Dispatchers.IO) { dao.returnedTotalOfSale(saleId) }
            val draft = com.innovation313.roshankhata.screens.ReturnDraft(full, back, creditedBefore,
                withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.Serials.backOf(dao, full.items) }, withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.Serials.piecesOf(dao, full.items) })
            resume?.let { draft.restore(it) }
            val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            val words = AndroidWords(this@CounterSaleActivity)
            var problem by mutableStateOf<String?>(null)
            val view = ComposeView(this@CounterSaleActivity)
            val dialog = MaterialAlertDialogBuilder(this@CounterSaleActivity).setTitle(R.string.pos_return_title).setView(view).create()
            dialog.setOnDismissListener { if (!isChangingConfigurations) returnKeep.write(null) }
            view.setContent {
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    androidx.compose.runtime.snapshotFlow { draft.snapshot() }.collect { returnKeep.write(listOf(saleId.toString(), allowedBy.orEmpty()) + it) }
                }
                RoshanTheme(dark = dark, phone = true) {
                    ProvideWords(words) {
                        com.innovation313.roshankhata.screens.ReturnForm(draft, onCancel = { dialog.dismiss() }, message = problem, onPost = {
                            // The form calls this only while nothing is being posted (ReturnDraft.posting).
                            draft.posting = true
                            // Taken here, once, with the return's own identity: posted again from a rebuilt screen, the
                            // book gives back the return already written instead of a second refund.
                            val ret = draft.toReturn()
                            val items = draft.toItems()
                            val book = dao
                            val app = applicationContext
                            // As a sale (22 Dec 2026, BC-1878): written where a rebuilt screen cannot cut it off, and the
                            // kept form let go in the same job, so it is not offered again.
                            val work = com.innovation313.roshankhata.data.AppScope.async {
                                runCatching { book.postReturn(ret, items, allowedBy = allowedBy) }.also { r ->
                                    if (r.isSuccess) {
                                        returnKeep.write(null)
                                        com.innovation313.roshankhata.data.Snapshots.afterSale(app)
                                    }
                                }
                            }
                            lifecycleScope.launch {
                                try {
                                    val r = work.await()
                                    r.onSuccess { id ->
                                        val number = withContext(Dispatchers.IO) { dao.getReturn(id)?.returnNumber }.orEmpty()
                                        message = getString(R.string.pos_return_posted, number)
                                        dialog.dismiss(); reload()
                                        // What may follow a return (3 Nov 2026): the new goods of an exchange rung up on the
                                        // empty counter, the slip on the receipt printer (the customer handing goods back had no
                                        // paper for them unless the A4 note was made), or that credit note.
                                        if (!isFinishing && !isDestroyed) {
                                            val next = ArrayList<Pair<String, () -> Unit>>()
                                            // The counter's ticket, not this return's form (the local draft above is the ReturnDraft).
                                            if (this@CounterSaleActivity.draft.isEmpty) next += getString(R.string.pos_exchange_start) to { startExchange(id) }
                                            next += getString(R.string.print_receipt) to { printReturnSlip(id) }
                                            next += getString(R.string.doc_kind_credit_note) to { openCreditNote(id) }
                                            MaterialAlertDialogBuilder(this@CounterSaleActivity)
                                                .setTitle(getString(R.string.pos_return_posted, number))
                                                .setItems(next.map { it.first }.toTypedArray()) { _, w -> next.getOrNull(w)?.second?.invoke() }
                                                .setNegativeButton(R.string.close, null)
                                                .show()
                                        }
                                    }.onFailure {
                                        android.util.Log.w("RoshanKhata", "return not posted: " + com.innovation313.roshankhata.data.LogText.trace(it))
                                        problem = failWord(it, R.string.pos_return_failed)
                                    }
                                } finally { draft.posting = false }
                            }
                        })
                    }
                }
            }
            dialog.show()
            // A ComposeView holds no text box when the dialog is built, so the window refused the keyboard and the reason,
            // which a return must have, could not be typed (22 Dec 2026, BC-1879; the stock count's fault of 8 Nov).
            com.innovation313.roshankhata.ui.FormFocus.allowKeyboard(dialog)
            com.innovation313.roshankhata.ui.FormFocus.noAutofill(view)
        }
    }

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_LONG).show()

    private companion object {
        /** How long typing rests before a ticket or return list is searched again: the customer screen's own pause. */
        const val SEARCH_PAUSE_MS = 180L
        const val STATE_PAY_STEP = "pay_step"
        const val STATE_SALE_TITLE = "sale_saved_title"
        const val STATE_SALE_CHANGE = "sale_saved_change"
        const val STATE_SALE_RECEIPT = "sale_saved_receipt"
    }
}
