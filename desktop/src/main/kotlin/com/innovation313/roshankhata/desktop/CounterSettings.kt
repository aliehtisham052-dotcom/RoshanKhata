package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.BookSettings
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The counter's own settings (21 Oct 2026). Two kinds, said apart on the
 * page: the book's (BookSettings — whether the products' prices already hold
 * their tax, so the phone's counter follows the same rule) and this
 * computer's receipt printer (app.properties — an 80 mm roll, the shop's logo
 * at the top, the cash drawer opened on a cash sale). The owner's to change
 * (the caller asks).
 */
@Composable
fun CounterSettingsDialog(
    dao: KhataDao,
    printer: ThermalReceipt.Settings,
    hasLogo: Boolean,
    onPrinter: (ThermalReceipt.Settings) -> Unit,
    onClose: () -> Unit
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    var taxInside by remember { mutableStateOf(false) }
    var blockShort by remember { mutableStateOf(false) }
    // The big-shop tools (24 Oct 2026): shifts, day report, loyalty, scale, customer's screen, tax.
    var tools by remember { mutableStateOf(false) }
    var perHundred by remember { mutableStateOf("") }
    var pointValue by remember { mutableStateOf("") }
    var prefix by remember { mutableStateOf(com.innovation313.roshankhata.data.ScaleCode.DEFAULT_PREFIX) }
    var pricedLabel by remember { mutableStateOf(false) }
    var decimals by remember { mutableStateOf(com.innovation313.roshankhata.data.ScaleCode.DEFAULT_DECIMALS) }
    var loaded by remember { mutableStateOf(false) }
    var wide by remember { mutableStateOf(printer.wide) }
    var logo by remember { mutableStateOf(printer.logo) }
    var drawer by remember { mutableStateOf(printer.drawer) }
    var otherPin by remember { mutableStateOf(printer.otherPin) }
    var longPulse by remember { mutableStateOf(printer.longPulse) }
    var beep by remember { mutableStateOf(printer.beep) }
    val words = com.innovation313.roshankhata.words.LocalWords.current
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    fun printerNow() = ThermalReceipt.Settings(wide = wide, logo = logo, drawer = drawer, otherPin = otherPin, longPulse = longPulse, beep = beep)
    // The test print (BC-2205): what Windows says of the printer, or that the paper is to be looked at.
    var tested by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    val testing = rememberSaving()
    fun testPrint(name: String) {
        testing.run(scope) {
            tested = withContext(Dispatchers.IO) {
                val state = ThermalReceipt.state(name)
                if (state != null) ThermalReceipt.troubleWords(words, state) to true
                else {
                    // As set in this form, saved or not; the logo is left out, the drawer opens when it is ticked.
                    val now = printerNow()
                    val ok = ThermalReceipt.send(name, ThermalReceipt.bytes(ThermalReceipt.testLines(words, words.text(com.innovation313.roshankhata.words.W.app_name)), rtl, now.copy(logo = false), cash = true))
                    words.text(if (ok) com.innovation313.roshankhata.words.W.printer_test_sent else com.innovation313.roshankhata.words.W.print_failed) to !ok
                }
            }
        }
    }
    // The receipt printer a ticket goes to without asking (23 Oct 2026, the review); Windows' list is read once.
    // Off the window's thread (RK-262): a network printer that is switched off held the whole window.
    var printerNames by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(Unit) { printerNames = withContext(Dispatchers.IO) { runCatching { ThermalReceipt.printers() }.getOrDefault(emptyList()) } }
    var receiptPrinter by remember { mutableStateOf(ThermalReceipt.lastPrinter) }
    var read by remember { mutableStateOf<LoadState<Unit>>(LoadState.Reading) }
    var again by remember { mutableStateOf(0) }
    fun formNow(): List<Any?> = listOf(tools, taxInside, blockShort, perHundred, pointValue, prefix, pricedLabel, decimals, wide, logo, drawer, receiptPrinter, otherPin, longPulse, beep)
    var opened by remember { mutableStateOf<List<Any?>?>(null) }
    LaunchedEffect(again) {
        read = loadOrFail("Counter settings") { withContext(Dispatchers.IO) {
            tools = BookSettings.counterAdvanced(dao)
            taxInside = BookSettings.isOn(dao.settingValue(BookSettings.PRICES_INCLUDE_TAX))
            blockShort = BookSettings.isOn(dao.settingValue(BookSettings.BLOCK_NEGATIVE_STOCK))
            perHundred = dao.settingValue(BookSettings.LOYALTY_POINTS_PER_100).orEmpty()
            pointValue = dao.settingValue(BookSettings.LOYALTY_POINT_VALUE).orEmpty()
            prefix = dao.settingValue(BookSettings.SCALE_PREFIX) ?: com.innovation313.roshankhata.data.ScaleCode.DEFAULT_PREFIX
            pricedLabel = BookSettings.isOn(dao.settingValue(BookSettings.SCALE_PRICE))
            decimals = com.innovation313.roshankhata.data.ScaleCode.decimalsOf(dao.settingValue(BookSettings.SCALE_PRICE_DECIMALS))
        } }
        // Not read: Save stays shut, or it would write these empty boxes over the shop's own settings.
        if (read is LoadState.Ready) { loaded = true; opened = formNow() }
    }
    // What was typed and could not be kept as typed was changed in silence (W2-45): said under its box, and not saved.
    val badPrefix = tools && !prefixOk(prefix)
    val badLoyalty = if (tools) loyaltyFault(perHundred, pointValue) else null
    val close = { if (!saving.busy) onClose() }
    val title = word(W.counter_settings)
    AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title, state = rememberDialogState(width = fitW(600.dp), height = fitH(720.dp))) {
        FormTyped { !saving.busy && opened?.let { it != formNow() } == true }
        DialogFrame(title, onClose = close, footer = {
            CancelButton(close, kind = ButtonKind.STANDARD, enabled = !saving.busy)
            FluentButton(word(W.save), {
                saving.run(scope) {
                    withContext(Dispatchers.IO) {
                        // The owner's word on the big-shop tools, kept either way so the book's own guess no longer decides.
                        val set = LinkedHashMap<String, String?>()
                        set[BookSettings.COUNTER_ADVANCED] = if (tools) "1" else "0"
                        set[BookSettings.PRICES_INCLUDE_TAX] = if (taxInside) "1" else null
                        // The stock rule (29 Oct 2026): the book's word, read by Counter.post on every device.
                        set[BookSettings.BLOCK_NEGATIVE_STOCK] = if (blockShort) "1" else null
                        // An empty or nothing box keeps loyalty off; a prefix outside 20–29 never reaches here (prefixOk).
                        fun positive(t: String) = t.trim().takeIf { (com.innovation313.roshankhata.data.Digits.parse(it) ?: 0.0) > 0.0 }
                        set[BookSettings.LOYALTY_POINTS_PER_100] = positive(perHundred)
                        set[BookSettings.LOYALTY_POINT_VALUE] = positive(pointValue)
                        val p = com.innovation313.roshankhata.data.Digits.toLatin(prefix.trim())
                        // The default is kept as nothing (25 Oct 2026): a stored "21" read as a scale in use.
                        set[BookSettings.SCALE_PREFIX] = p.takeIf { it.length == 2 && it.startsWith("2") && it.all(Char::isDigit) && it != com.innovation313.roshankhata.data.ScaleCode.DEFAULT_PREFIX }
                        set[BookSettings.SCALE_PRICE] = if (pricedLabel) "1" else null
                        set[BookSettings.SCALE_PRICE_DECIMALS] = decimals.takeIf { it != com.innovation313.roshankhata.data.ScaleCode.DEFAULT_DECIMALS }?.toString()
                        dao.setSettings(set)
                    }
                    onPrinter(printerNow())
                    ThermalReceipt.lastPrinter = receiptPrinter
                    onClose()
                }
            }, kind = ButtonKind.ACCENT, enabled = loaded && !saving.busy && !badPrefix && badLoyalty == null)
        }) {
            if (read is LoadState.Failed) LoadBox(read, onRetry = { again++ }) { }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Tick(tools, word(W.counter_advanced)) { tools = it }
                Text(word(W.counter_advanced_help), color = c.textMuted, fontSize = 12.sp)
            }
            Rule()
            if (tools) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Tick(taxInside, word(W.counter_prices_include_tax)) { taxInside = it }
                    Text(word(W.counter_prices_include_tax_help), color = c.textMuted, fontSize = 12.sp)
                }
                Rule()
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Tick(blockShort, word(W.pos_block_negative)) { blockShort = it }
                Text(word(W.pos_block_negative_help), color = c.textMuted, fontSize = 12.sp)
            }
            Rule()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(word(W.printer_section), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Tick(wide, word(W.printer_width_80)) { wide = it }
                Tick(logo, word(if (hasLogo) W.printer_logo else W.biz_card_logo_none), enabled = hasLogo) { logo = it }
                Tick(drawer, word(W.printer_drawer)) { drawer = it }
                Text(word(W.printer_drawer_help), Modifier.padding(start = 12.dp), color = c.textMuted, fontSize = 12.sp)
                if (drawer) Tick(otherPin, word(W.printer_drawer_pin)) { otherPin = it }
                if (drawer) Tick(longPulse, word(W.printer_drawer_long)) { longPulse = it }
                Tick(beep, word(W.printer_beep)) { beep = it }
                val names = printerNames
                if (names == null) Text(word(W.printers_looking), color = c.textMuted, fontSize = 12.sp)
                else if (names.isNotEmpty()) {
                    Text(word(W.print_choose), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    androidx.compose.foundation.layout.Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        names.forEach { n -> FluentPill(n, receiptPrinter == n) { receiptPrinter = n; tested = null } }
                    }
                    receiptPrinter?.takeIf { it in names }?.let { n ->
                        FluentButton(word(W.printer_test), { testPrint(n) }, kind = ButtonKind.STANDARD, icon = "ic_print", enabled = !testing.busy)
                    }
                    tested?.let { (said, bad) -> StatusText(said, bad = bad) }
                }
            }
            // Loyalty and the weighing scale are big-shop tools: shown while the switch is on.
            if (tools) Rule()
            if (tools) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(word(W.loyalty_section), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FluentField(perHundred, { perHundred = it }, Modifier.weight(1f), label = word(W.loyalty_per_100), placeholder = "0")
                    FluentField(pointValue, { pointValue = it }, Modifier.weight(1f), label = word(W.loyalty_value), placeholder = "0", calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                }
                badLoyalty?.let { StatusText(word(it), bad = true) }
                Text(word(W.loyalty_help), color = c.textMuted, fontSize = 12.sp)
            }
            if (tools) Rule()
            if (tools) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(word(W.scale_section), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                FluentField(prefix, { prefix = it.take(2) }, Modifier.width(220.dp), label = word(W.scale_prefix), error = if (badPrefix) word(W.prefix_range) else null)
                Tick(pricedLabel, word(W.scale_price)) { pricedLabel = it }
                // The label's price in the shop's own currency digits (21 Oct 2026), with what 01250 then reads as.
                if (pricedLabel) Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(word(W.scale_price_decimals), color = c.ink, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (0..3).forEach { d -> FluentPill(d.toString(), d == decimals, onClick = { decimals = d }) }
                    }
                    Text(word(W.scale_price_example, com.innovation313.roshankhata.ui.Format.moneyLtr(com.innovation313.roshankhata.data.ScaleCode.example(decimals))), color = c.textMuted, fontSize = 12.sp)
                }
                Text(word(W.scale_help), color = c.textMuted, fontSize = 12.sp)
            }
        }
    }
}

/** A tick box with its words: the one joined row every page uses (TickRow, RK-287). A tick that cannot be set reads as off. */
@Composable
private fun Tick(on: Boolean, label: String, enabled: Boolean = true, onChange: (Boolean) -> Unit) = TickRow(on && enabled, label, enabled, onChange)

/** A scale prefix as it may be kept: 20 to 29 in any language's digits; an empty box is the usual 21. */
internal fun prefixOk(typed: String): Boolean {
    val p = com.innovation313.roshankhata.data.Digits.toLatin(typed.trim())
    return p.isEmpty() || (p.length == 2 && p[0] == '2' && p[1].isDigit())
}

/**
 * What is wrong with the two loyalty figures, in its own words (R6b-52: "1/2" was answered "fill in both boxes", and two below
 * nought were saved as off, unsaid): not readable, below nought, or one without the other. Null: they may be kept.
 */
internal fun loyaltyFault(perHundred: String, value: String): String? {
    val typed = listOf(perHundred, value).map { it.trim() }.filter { it.isNotEmpty() }
    fun figure(t: String) = com.innovation313.roshankhata.data.Digits.parse(t)
    fun on(t: String) = (figure(t.trim()) ?: 0.0) > 0.0
    return when {
        typed.any { com.innovation313.roshankhata.ui.Calc.typedBelowZero(it) || (figure(it) ?: 0.0) < 0.0 } -> W.amount_no_minus
        typed.any { figure(it) == null } -> W.enter_valid_amount
        on(perHundred) != on(value) -> W.loyalty_half
        else -> null
    }
}
