package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.screens.FigureColumns
import com.innovation313.roshankhata.screens.lastDigit
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceItem
import com.innovation313.roshankhata.data.InvoiceMath
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.lineTotal
import com.innovation313.roshankhata.data.totals
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import java.awt.Color
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.print.PageFormat
import java.awt.print.Printable

/**
 * A new invoice on the computer (KMP Phase 7n): customer (picked from the
 * book or typed), phone, date, the priced lines, discount, tax, an extra
 * charge, what was received, a note — totals worked live by the phone's
 * shared InvoiceMath. An invoice never touches the ledger, as on the phone.
 * Numbered INV- on save (KhataDao.saveInvoiceWithItems).
 *
 * Marhala 4 (25 Oct 2026, the audit): in the app's frame — Save, Cancel and the total in its foot, always
 * in sight (they were at the end of a long scroll) — with the design and its live picture beside the form
 * when the dialog is wide, and the line's name box suggesting the shop's products as the phone's does.
 */
@Composable
fun InvoiceForm(
    parties: List<PartyWithBalance>,
    onSave: (Invoice, List<InvoiceItem>) -> Unit,
    onCancel: () -> Unit,
    /** A saved invoice to correct: its number, design and source stay; everything typed can change. */
    existing: Invoice? = null,
    existingLines: List<InvoiceItem> = emptyList(),
    /** The chosen design drawn with what is typed so far (its first page), or null. */
    preview: (suspend (Invoice, List<InvoiceItem>) -> java.awt.image.BufferedImage?)? = null,
    /** The optional fields the shop uses (Invoice settings); one already filled on this invoice always shows. */
    fields: InvoiceFields = InvoiceFields(),
    /** The shop's products, offered in the line's name box (the phone's SmartSuggest); null offers none. */
    products: ProductShelf? = null,
    /**
     * A NEW invoice started from something (a khata sale, the phone's EntryInvoice): its customer, phone, day and
     * the sale it came from, and its lines — everything still the owner's to change until Save.
     */
    start: Invoice? = null,
    startLines: List<InvoiceItem> = emptyList(),
    /**
     * Which document a NEW one is (schema 40): a quotation, a proforma, a sales order, a challan or the
     * invoice — the form's title, its number series and whether prices are typed at all (a delivery challan
     * carries none, DocKind.showsPrices). An [existing] document keeps its own kind.
     */
    kind: String = existing?.kind ?: start?.kind ?: com.innovation313.roshankhata.data.DocKind.INVOICE,
    /** The number the save will give (KhataDao.nextDocNumber), shown as a hint and on the picture; null shows the series alone. */
    nextNumber: (suspend () -> String)? = null,
    /** The document is being written: Save and Cancel wait (RK-004). */
    busy: Boolean = false
) {
    val c = LocalRoshanColors.current
    fun pad(v: Double?) = v?.takeIf { it != 0.0 }?.let { Calc.trim(it) }.orEmpty()
    val from = existing ?: start
    val docKind = existing?.kind ?: kind
    // A challan says what went out, never what it costs: no rate, discount, tax, charge or received box.
    val prices = com.innovation313.roshankhata.data.DocKind.showsPrices(docKind)
    var comingNumber by remember { mutableStateOf<String?>(null) }
    if (existing == null && nextNumber != null) {
        androidx.compose.runtime.LaunchedEffect(docKind) { comingNumber = runCatching { nextNumber() }.getOrNull() }
    }
    var customer by rememberSaveable { mutableStateOf(from?.customerName.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(from?.customerPhone.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(from?.invoiceDate ?: System.currentTimeMillis()) }
    var lines by rememberSaveable { mutableStateOf(if (existing != null) existingLines else startLines) }
    // The discount as a % or in money, as on the phone (25 Oct 2026, the audit): a phone invoice's
    // Rs discount was left out of this form's total while the list and the print took it off.
    var discountInMoney by rememberSaveable { mutableStateOf(from?.discountAmount != null) }
    var discount by rememberSaveable { mutableStateOf(pad(from?.discountAmount ?: from?.discountPercent)) }
    var tax by rememberSaveable { mutableStateOf(pad(existing?.taxPercent)) }
    var chargeLabel by rememberSaveable { mutableStateOf(from?.additionalChargeLabel.orEmpty()) }
    var charge by rememberSaveable { mutableStateOf(pad(from?.additionalChargeAmount)) }
    var received by rememberSaveable { mutableStateOf(pad(existing?.receivedAmount)) }
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    var due by rememberSaveable { mutableStateOf(existing?.dueDate) }
    var pickingDue by remember { mutableStateOf(false) }
    val showDiscount = prices && (fields.discount || from?.discountPercent != null || from?.discountAmount != null)
    val showTax = prices && (fields.tax || existing?.taxPercent != null)
    val showCharge = prices && (fields.charge || from?.additionalChargeAmount != null)
    val showReceived = prices && (fields.received || existing?.receivedAmount != null)
    val showNote = fields.note || !existing?.note.isNullOrBlank()
    val showDue = fields.dueDate || existing?.dueDate != null
    var templateId by rememberSaveable { mutableStateOf(existing?.templateId ?: 1) }
    var pictureFailed by remember { mutableStateOf(false) }
    var picture by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var picking by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val needCustomer = word(W.invoice_customer_required)
    val needItem = word(W.invoice_needs_item)
    val noMinus = word(W.amount_no_minus)
    val needLine = word(W.line_editor_busy)
    var lineBusy by remember { mutableStateOf(false) }
    // A written line brought back into the boxes to correct (W2-44): its place in the list.
    var correcting by rememberSaveable { mutableStateOf<Int?>(null) }
    val words = com.innovation313.roshankhata.words.LocalWords.current
    val (discPercent, discMoney) = invoiceDiscount(discount, discountInMoney, lines.sumOf { it.lineTotal })
    val t = InvoiceMath.totals(lines, discPercent, Calc.evalPercent(tax), Calc.evalPad(charge), Calc.evalPad(received), discMoney)

    // The invoice as typed: what Save keeps, and (with a stand-in name and number) what the picture shows.
    fun built(forPicture: Boolean): Invoice {
        val inv = (existing ?: start ?: Invoice(customerName = "")).copy(
            kind = docKind,
            templateId = templateId,
            customerName = customer.trim().let { if (forPicture) it.ifEmpty { "\u2014" } else it },
            customerPhone = phone.trim().ifEmpty { null },
            invoiceDate = date,
            taxPercent = Calc.evalPercent(tax)?.takeIf { it != 0.0 },
            // One kind of discount is kept: the other is cleared (the phone's save rule).
            discountPercent = discPercent,
            discountAmount = discMoney,
            additionalChargeLabel = chargeLabel.trim().ifEmpty { null },
            additionalChargeAmount = Calc.evalPad(charge)?.takeIf { it != 0.0 },
            receivedAmount = Calc.evalPad(received)?.takeIf { it != 0.0 },
            note = note.trim().ifEmpty { null },
            dueDate = due
        )
        return if (forPicture) inv.copy(invoiceNumber = existing?.invoiceNumber ?: comingNumber ?: (com.innovation313.roshankhata.data.DocKind.prefix(docKind) + "\u2026")) else inv
    }
    /** The first box holding something that is no figure, by its word's key; null when all can be read. Boxes not shown are not asked. */
    fun unreadable(): String? = unreadableInvoiceBox(
        discount.takeIf { showDiscount }.orEmpty(), discountInMoney, tax.takeIf { showTax }.orEmpty(),
        charge.takeIf { showCharge }.orEmpty(), received.takeIf { showReceived }.orEmpty(), lines.sumOf { it.lineTotal }
    )
    fun save() {
        when {
            customer.isBlank() -> problem = needCustomer
            lineBusy || correcting != null -> problem = needLine
            lines.isEmpty() -> problem = needItem
            // A money discount or a received amount typed below nought is refused and said, never made positive (BC-1411).
            (discountInMoney && Calc.typedBelowZero(discount)) || Calc.typedBelowZero(received) -> problem = noMinus
            // A figure typed and not readable ("5o") went out as no discount at all (RK-257): named, and not saved.
            unreadable() != null -> problem = words.text(W.enter_valid_amount) + " — " + words.text(unreadable()!!)
            else -> onSave(built(forPicture = false), lines)
        }
    }
    if (preview != null) {
        androidx.compose.runtime.LaunchedEffect(templateId, customer, phone, date, due, lines, discount, discountInMoney, tax, chargeLabel, charge, received, note, comingNumber) {
            kotlinx.coroutines.delay(400)
            val draft = built(forPicture = true)
            val drawn = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching { preview(draft, lines) }.getOrNull()?.toComposeImageBitmap()
            }
            picture = drawn; pictureFailed = drawn == null
        }
    }

    // Everything typed, top to bottom; the frame's foot keeps Save and the total in sight.
    val form: @Composable ColumnScope.() -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Outlined(customer, { customer = it; problem = null }, label = { Text(word(W.invoice_customer_hint)) }, singleLine = true, modifier = Modifier.weight(1.4f))
            Outlined(phone, { phone = it }, label = { Text(word(W.invoice_phone_hint)) }, singleLine = true, modifier = Modifier.weight(1f),
                textStyle = androidx.compose.material3.LocalTextStyle.current.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr))
        }
        val q = customer.trim().lowercase()
        if (q.isNotEmpty()) {
            val hits = remember(parties, q, customer) { parties.filter { NameSearch.matches(it.name, it.phone, q) && it.name != customer }.take(30) }
            if (hits.isNotEmpty()) {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 130.dp).background(Look.subtle, Look.ctl)) {
                    items(hits, key = { it.id }) { p ->
                        Text(
                            Format.name(p.name) wideDot p.phone?.takeIf { !samePhone(it, p.name) }?.let { Format.ltr(it) },
                            Modifier.fillMaxWidth().press { customer = p.name; phone = p.phone.orEmpty() }.padding(horizontal = 12.dp, vertical = 8.dp),
                            color = c.ink, fontSize = 14.sp
                        )
                    }
                }
            }
        }
        // The number the save will give, as the phone's hint ("Q-000007 (auto)"): a new document only.
        if (existing == null) comingNumber?.let { Text(word(W.invoice_number_auto_hint, Format.ltr(it)), color = c.textMuted, fontSize = 12.sp, maxLines = 1, softWrap = false) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            DateBox(word(W.date_label), Format.dateOnly(date), word(W.pick_date), { picking = true }, Modifier.weight(1f))
            // The phone's optional due date: printed on the designs that carry one.
            if (showDue) {
                DateBox(word(W.invoice_due_date_hint), due?.let { Format.dateOnly(it) }, word(W.pick_date), { pickingDue = true }, Modifier.weight(1f))
                if (due != null) IconAction("ic_close", word(W.filter_clear), { due = null })
            }
        }

        Text(word(W.invoice_items_label), Modifier.padding(top = 6.dp), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        lines.forEachIndexed { i, l ->
            Row(Modifier.fillMaxWidth().background(Look.subtle, Look.ctl).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(l.itemName, color = c.ink, fontWeight = FontWeight.Bold)
                    Text(if (prices) word(W.bill_item_figures, Format.isolate(Format.qty(l.quantity, l.unit)), Format.moneyLtr(l.rate), Format.moneyLtr(l.lineTotal)) else Format.qty(l.quantity, l.unit), color = c.inkSoft, fontSize = 12.sp)
                    l.batchNumber?.takeIf { it.isNotBlank() }?.let { Text(word(W.batch_label, Format.isolate(it)), color = c.inkSoft, fontSize = 12.sp) }
                }
                FluentButton(word(W.edit), { if (lineBusy) problem = needLine else correcting = i }, kind = ButtonKind.SUBTLE, enabled = correcting == null)
                FluentButton(word(W.delete), { lines = lines.filterIndexed { j, _ -> j != i } }, kind = ButtonKind.DANGER, enabled = correcting == null)
            }
        }
        androidx.compose.runtime.key(correcting) {
            val at = correcting
            InvoiceLineForm(
                products, prices = prices, existing = at?.let { lines.getOrNull(it) },
                onBusy = { lineBusy = it; if (!it && problem == needLine) problem = null },
                onCancel = if (at == null) null else ({ correcting = null; if (problem == needLine) problem = null })
            ) { line ->
                lines = if (at == null) lines + line else lines.mapIndexed { j, old -> if (j == at) line else old }
                correcting = null
                problem = null
            }
        }

        if (showDiscount) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(word(W.invoice_discount_label), color = c.inkSoft, fontSize = 13.sp)
            FluentPill("%", !discountInMoney) { discountInMoney = false }
            FluentPill(com.innovation313.roshankhata.data.Currency.symbol, discountInMoney) { discountInMoney = true }
        }
        if (showDiscount || showTax) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showDiscount) Outlined(
                discount, { discount = it },
                label = { Text(word(W.invoice_discount_label) + if (discountInMoney) " (" + com.innovation313.roshankhata.data.Currency.symbol + ")" else " %") },
                singleLine = true, modifier = Modifier.weight(1f),
                calc = if (discountInMoney) com.innovation313.roshankhata.screens.CalcKind.MONEY else com.innovation313.roshankhata.screens.CalcKind.PERCENT
            )
            if (showTax) Outlined(tax, { tax = it }, label = { Text(word(W.invoice_tax_label) + " %") }, singleLine = true, modifier = Modifier.weight(1f), calc = com.innovation313.roshankhata.screens.CalcKind.PERCENT)
        }
        if (showCharge) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Outlined(chargeLabel, { chargeLabel = it }, label = { Text(word(W.invoice_feature_extra_charge)) }, singleLine = true, modifier = Modifier.weight(1f))
            Outlined(charge, { charge = it }, label = { Text(word(W.invoice_charge_amount_hint)) }, singleLine = true, modifier = Modifier.weight(1f), calc = com.innovation313.roshankhata.screens.CalcKind.SIGNED)
        }
        if (showReceived) Outlined(received, { received = it }, label = { Text(word(W.invoice_received_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
        // An invoice is a paper of its own: a payment written later in the khata does not reach it (RK-091).
        if (docKind == com.innovation313.roshankhata.data.DocKind.INVOICE) Note(word(W.invoice_khata_note))
        if (showNote) Outlined(note, { note = it }, label = { Text(word(W.invoice_note_label)) }, modifier = Modifier.fillMaxWidth())

        if (prices) FigureColumns { Column(Modifier.fillMaxWidth().background(Look.subtle, Look.ctl).padding(12.dp)) {
            SumLine(word(W.invoice_sum_items), Format.money(t.subtotal))
            if (t.discountAmount > 0) SumLine(word(W.invoice_discount_label), "− " + Format.money(t.discountAmount))
            if (t.taxAmount > 0) SumLine(word(W.invoice_tax_label), Format.money(t.taxAmount))
            if (t.additionalCharge != 0.0) SumLine(chargeLabel.ifBlank { word(W.invoice_feature_extra_charge) }, Format.money(t.additionalCharge))
            SumLine(word(W.invoice_sum_total), Format.money(t.grandTotal), bold = true)
            if (t.received > 0) {
                SumLine(word(W.invoice_sum_received), Format.money(t.received))
                SumLine(word(W.invoice_sum_balance), Format.ltr(Format.signedIfNegative(t.balanceDue)), bold = true)
            }
        } }
    }
    // The design (the phone's ten, stepped through with ‹ ›) and its first page as it will print. [fill]: the
    // page beside the form, scrolling in the height left; else under the form, its top shown.
    val design: @Composable ColumnScope.(Boolean) -> Unit = { fill ->
        Text(word(W.invoice_preview_label), color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        DesignStepper(shown = templateId, saved = null, onShow = { templateId = it })
        if (preview != null) {
            val pic = picture
            Box((if (fill) Modifier.weight(1f).fillMaxWidth() else Modifier.fillMaxWidth().heightIn(max = 520.dp)).clip(Look.ctl).background(Look.subtle).border(1.dp, Look.strokeCard, Look.ctl)) {
                if (pic == null && pictureFailed) StatusText(word(W.sheet_failed), bad = true, modifier = Modifier.align(Alignment.Center).padding(24.dp))
                else if (pic == null) {
                    androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
                } else {
                    Column(if (fill) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier.fillMaxWidth()) {
                        androidx.compose.foundation.Image(
                            pic, contentDescription = null,
                            modifier = Modifier.fillMaxWidth().padding(6.dp),
                            contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
                            filterQuality = androidx.compose.ui.graphics.FilterQuality.High
                        )
                    }
                }
            }
        }
    }

    // Esc and the ✕ ask first once anything differs from how the form opened, a line typed but not added too (17 Nov 2026,
    // audit L005). A form started from a sale opens with its lines: only a change of them counts.
    fun formNow(): List<Any?> = listOf(
        customer, phone, date, lines, discountInMoney, discount, tax, chargeLabel, charge, received, note, due, templateId
    )
    val opened = rememberOpened(formNow())
    FormTyped { !busy && (typedSince(opened, formNow()) || lineBusy || correcting != null) }
    DialogFrame(
        title = existing?.let { word(W.edit) wideDot it.invoiceNumber }
            ?: if (docKind == com.innovation313.roshankhata.data.DocKind.INVOICE) word(W.add_invoice) else docKindWord(docKind),
        onClose = onCancel,
        scroll = false,
        footerStart = {
            val said = problem
            if (said != null) StatusText(said, bad = true)
            else if (prices) Text(word(W.invoice_sum_total) + "  " + Format.money(t.grandTotal), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            else Text(word(W.invoice_items_label) + "  " + lines.size, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        },
        footer = {
            CancelButton(onCancel, enabled = !busy)
            FluentButton(word(W.save), { save() }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !busy)
        }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Beside the form once the dialog has room for both (the laptop's 1093 dp window has), else below it.
            val wide = maxWidth >= 860.dp
            val sideWidth = maxWidth * 0.42f
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = form)
                    Column(Modifier.width(sideWidth).fillMaxHeight().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { design(true) }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    form()
                    design(false)
                }
            }
        }
    }
    if (picking) DayPicker(date, onPick = { date = it; picking = false }, onDismiss = { picking = false })
    if (pickingDue) DayPicker(due ?: date, onPick = { due = it; pickingDue = false }, onDismiss = { pickingDue = false })
}

/**
 * The form's discount as the invoice keeps it, (percent, money), never both
 * (25 Oct 2026, the audit; the phone's InvoiceEditor rule). A money discount
 * may be written as a share of the items ("10%" off 2,500 is 250). Empty or
 * zero is no discount.
 */
fun invoiceDiscount(typed: String, inMoney: Boolean, subtotal: Double): Pair<Double?, Double?> =
    if (inMoney) null to Calc.evalDiscount(typed, subtotal)?.takeIf { it != 0.0 }
    else Calc.evalPercent(typed)?.takeIf { it != 0.0 } to null

/** The first of the form's figures that is typed and cannot be read, as its word's key; null when every one can (RK-257). */
internal fun unreadableInvoiceBox(discount: String, inMoney: Boolean, tax: String, charge: String, received: String, subtotal: Double): String? = when {
    discount.isNotBlank() && (if (inMoney) Calc.evalDiscount(discount, subtotal) else Calc.evalPercent(discount)) == null -> W.invoice_discount_label
    tax.isNotBlank() && Calc.evalPercent(tax) == null -> W.invoice_tax_label
    charge.isNotBlank() && Calc.evalPad(charge) == null -> W.invoice_charge_amount_hint
    received.isNotBlank() && Calc.evalPad(received) == null -> W.invoice_received_label
    else -> null
}

/** The phone's Invoice settings: which optional fields the invoice form shows. Applies at once, no Save. */
@Composable
fun InvoiceFieldsSettings(fields: InvoiceFields, onChange: (InvoiceFields) -> Unit) {
    val c = LocalRoshanColors.current
    Column(Modifier.fillMaxSize().background(c.surface).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(word(W.invoice_settings_subtitle), color = c.textMuted, fontSize = 13.sp)
        listOf(
            Triple(W.invoice_feature_discount, W.invoice_feature_discount_desc, fields.discount) to { on: Boolean -> fields.copy(discount = on) },
            Triple(W.invoice_feature_tax, W.invoice_feature_tax_desc, fields.tax) to { on: Boolean -> fields.copy(tax = on) },
            Triple(W.invoice_feature_extra_charge, W.invoice_feature_extra_charge_desc, fields.charge) to { on: Boolean -> fields.copy(charge = on) },
            Triple(W.invoice_feature_received, W.invoice_feature_received_desc, fields.received) to { on: Boolean -> fields.copy(received = on) },
            Triple(W.invoice_feature_note, W.invoice_feature_note_desc, fields.note) to { on: Boolean -> fields.copy(note = on) },
            Triple(W.invoice_feature_due_date, W.invoice_feature_due_date_desc, fields.dueDate) to { on: Boolean -> fields.copy(dueDate = on) }
        ).forEach { (row, change) ->
            val (title, desc, on) = row
            // The whole row is the switch, its words and its state one thing (RK-287).
            Row(
                Modifier.fillMaxWidth().clip(Look.ctl).toggleable(on, role = Role.Switch, onValueChange = { onChange(change(it)) }).padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(word(title), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(word(desc), color = c.textMuted, fontSize = 13.sp)
                }
                androidx.compose.material3.Switch(checked = on, onCheckedChange = null)
            }
        }
    }
}

@Composable
private fun SumLine(label: String, value: String, bold: Boolean = false) {
    val c = LocalRoshanColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, Modifier.weight(1f), color = c.inkSoft, fontSize = 14.sp)
        Text(figureLtr(value), Modifier.lastDigit(), color = c.ink, fontSize = if (bold) 16.sp else 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun InvoiceLineForm(
    products: ProductShelf?, prices: Boolean = true,
    /** A written line brought back to correct; its place, spray advice and identity stay. */
    existing: InvoiceItem? = null, onBusy: (Boolean) -> Unit = {}, onCancel: (() -> Unit)? = null, onAdd: (InvoiceItem) -> Unit
) {
    val c = LocalRoshanColors.current
    var name by rememberSaveable { mutableStateOf(existing?.itemName.orEmpty()) }
    var qty by rememberSaveable { mutableStateOf(existing?.quantity?.let { Calc.trim(it) } ?: "1") }
    var unit by rememberSaveable { mutableStateOf(com.innovation313.roshankhata.data.UnitWords.label(existing?.unit)) }
    var rate by rememberSaveable { mutableStateOf(existing?.rate?.let { Calc.trim(it) }.orEmpty()) }
    // Optional: printed under the name only when written. The batches in stock of the product named are offered, never forced.
    var batch by rememberSaveable { mutableStateOf(existing?.batchNumber.orEmpty()) }
    val inStock by androidx.compose.runtime.produceState(emptyList<String>(), name, products) {
        value = emptyList()
        val p = products?.product(name) ?: return@produceState
        kotlinx.coroutines.delay(300)
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { products.batchesOf(p) }.getOrDefault(emptyList()) }
    }
    // Why a line is not added (W2-21: the button was grey with no reason).
    var problem by remember { mutableStateOf<String?>(null) }
    // A line typed but not added yet: the invoice's Save waits for it (25 Oct 2026, the audit).
    val busy = existing == null && (name.isNotBlank() || rate.isNotBlank() || batch.isNotBlank())
    androidx.compose.runtime.LaunchedEffect(busy) { onBusy(busy) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        // The shop's products as the name is typed (the phone's SmartSuggest). A pick fills the name, and the
        // product's own unit when none is typed; its two prices (cash, udhaar) stay the owner's to choose.
        SuggestBox(name, { name = it; problem = null }, products, word(W.invoice_item_name_hint), Modifier.weight(2f), onPick = { item ->
            name = item.value
            if (unit.isBlank()) products?.product(item.value)?.defaultUnit?.takeIf { it.isNotBlank() }?.let { unit = com.innovation313.roshankhata.data.UnitWords.label(it) }
        })
        Outlined(qty, { qty = it; problem = null }, label = { Text(word(W.qty_hint)) }, singleLine = true, modifier = Modifier.weight(1f), calc = com.innovation313.roshankhata.screens.CalcKind.QUANTITY)
        Outlined(unit, { unit = it }, label = { Text(LocalTrade.current.unitHint()) }, singleLine = true, modifier = Modifier.weight(1f))
        // A challan's line has no rate box (prices are not printed); its rate is kept as 0.
        if (prices) Outlined(rate, { rate = it; problem = null }, label = { Text(word(W.invoice_item_rate_hint)) }, singleLine = true, modifier = Modifier.weight(1f), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Outlined(batch, { batch = it.take(40) }, label = { Text(word(W.batch_number_hint)) }, singleLine = true, modifier = Modifier.weight(2f))
        Row(Modifier.weight(3f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (b in inStock) FluentPill(b, b == batch.trim()) { batch = b }
        }
    }
    val q = Calc.evalAmount(qty)
    val r = if (prices) Calc.evalPad(rate) else 0.0
    val needName = word(W.enter_product)
    val badQty = word(W.enter_valid_amount) + " — " + word(W.qty_hint)
    val badRate = word(W.enter_valid_amount) + " — " + word(W.invoice_item_rate_hint)
    problem?.let { StatusText(it, bad = true) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Puts the line back as it was; it closes no form, so nothing is asked.
        if (onCancel != null) IconAction("ic_close", word(W.cancel), onCancel)
        FillButton(word(if (existing == null) W.add_item else W.save), Look.accent) {
            when {
                name.isBlank() -> problem = needName
                q == null -> problem = badQty
                r == null || r < 0 -> problem = badRate
                else -> {
                    val itsUnit = com.innovation313.roshankhata.data.UnitWords.canonical(unit)
                    // A challan's line keeps the rate it was saved with: the form has no box for it.
                    onAdd(existing?.copy(itemName = name.trim(), quantity = q, unit = itsUnit, rate = if (prices) r else existing.rate, batchNumber = batch.trim().ifEmpty { null })
                        ?: InvoiceItem(invoiceId = 0, itemName = name.trim(), quantity = q, unit = itsUnit, rate = r, batchNumber = batch.trim().ifEmpty { null }))
                    name = ""; qty = "1"; unit = ""; rate = ""; batch = ""
                }
            }
        }
    }
}

/**
 * An invoice on A4: the shop and the invoice's number and date in the band,
 * who it is for, the lines, then the totals (shared InvoiceMath). One plain
 * design; the phone's ten templates are its own drawing code.
 */
class InvoicePrint(
    private val words: Words,
    private val rtl: Boolean,
    private val shopName: String,
    private val shopLine: String?,
    private val invoice: Invoice,
    private val items: List<InvoiceItem>
) : Printable {
    private val pageW = 595.0
    private val margin = 36.0
    private val NOTE_LAST = 806.0
    private val NOTE_ROW = 14.0

    private fun Graphics2D.text(raw: String, x: Double, y: Double, end: Boolean = false) {
        // The language's own digits when the owner chose them for printed sheets (21 Oct 2026).
        val s = com.innovation313.roshankhata.data.Digits.forPrint(raw)
        val w = PrintFonts.width(this, s)
        val left = when {
            !rtl && !end -> x
            !rtl && end -> x - w
            rtl && !end -> pageW - x - w
            else -> pageW - x
        }
        PrintFonts.draw(this, s, left.toFloat(), y.toFloat())
    }

    /** A delivery challan says what went out, never what it costs (RK-261: this sheet printed its rates and totals). */
    private val prices = com.innovation313.roshankhata.data.DocKind.showsPrices(invoice.kind)

    /** 28 lines to a page, the totals on the last one (8 Nov 2026 review L38: the rest used to be left off). */
    private val chunks = items.chunked(28).ifEmpty { listOf(emptyList()) }

    /** What the sheet is: a quotation is not read as an invoice. */
    internal fun heading(): String = words.text(com.innovation313.roshankhata.data.DocKind.wordKey(invoice.kind))

    /** Every figure or word this sheet may print of its lines and sums, by page: what a test reads without a printer. */
    internal fun showsMoney(): Boolean = prices

    override fun print(graphics: Graphics, format: PageFormat, pageIndex: Int): Int {
        if (pageIndex >= pageCount) return Printable.NO_SUCH_PAGE
        val g = graphics as Graphics2D
        // The whole A4 sheet inside what the printer reaches, as every other sheet: on Letter its last rows were lost (R6a-54).
        PaperScale.apply(g, format)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        var y = if (pageIndex == 0) drawHead(g) else {
            g.color = Color.BLACK
            g.font = Font(PrintFonts.family, Font.PLAIN, 9)
            g.text(heading() wideDot Format.ltr(invoice.invoiceNumber), margin, 30.0)
            56.0
        }
        if (pageIndex < chunks.size) {
            y = drawColumns(g, y)
            for (it in chunks[pageIndex]) y = drawLine(g, it, y)
            if (pageIndex == chunks.lastIndex) drawFoot(g, y)
        } else drawNote(g, noteOver[pageIndex - chunks.size], y)
        if (pageCount > 1) {
            g.color = Color.DARK_GRAY
            g.font = Font(PrintFonts.family, Font.PLAIN, 9)
            g.text(words.text(W.pdf_stmt_page, pageIndex + 1, pageCount), pageW - margin, 822.0, end = true)
        }
        return Printable.PAGE_EXISTS
    }

    /** The band and who it is for; returns where the lines begin. */
    private fun drawHead(g: Graphics2D): Double {
        // The phone's documents' green (Marhala 4, part 7: it was navy here).
        g.color = PhoneSheet.BAND
        g.fillRect(0, 0, pageW.toInt(), 84)
        g.color = Color.WHITE
        g.font = Font(PrintFonts.family, Font.BOLD, 18)
        g.text(fitted(g, shopName, 320.0), margin, 32.0)
        g.font = Font(PrintFonts.family, Font.PLAIN, 10)
        shopLine?.let { g.text(fitted(g, it, 320.0), margin, 50.0) }
        g.font = Font(PrintFonts.family, Font.BOLD, 14)
        g.text(heading(), pageW - margin, 28.0, end = true)
        g.font = Font(PrintFonts.family, Font.BOLD, 11)
        g.text(Format.ltr(invoice.invoiceNumber), pageW - margin, 46.0, end = true)
        g.font = Font(PrintFonts.family, Font.PLAIN, 10)
        g.text(Format.dateOnly(invoice.invoiceDate), pageW - margin, 62.0, end = true)
        g.color = Color.BLACK
        g.font = Font(PrintFonts.family, Font.BOLD, 13)
        g.text(fitted(g, invoice.customerName, pageW - 2 * margin), margin, 110.0)
        invoice.customerPhone?.let { g.font = Font(PrintFonts.family, Font.PLAIN, 10); g.text(Format.ltr(it), margin, 125.0) }
        return 150.0
    }

    private val xQty get() = if (prices) pageW - margin - 190 else pageW - margin
    private val xRate = pageW - margin - 95
    private val xAmt = pageW - margin

    /** The columns' names, on every page. */
    private fun drawColumns(g: Graphics2D, top: Double): Double {
        g.color = Color.BLACK
        g.font = Font(PrintFonts.family, Font.BOLD, 10)
        g.text(words.text(W.invoice_item_name_hint), margin, top)
        g.text(words.text(W.qty_hint), xQty, top, end = true)
        if (prices) {
            g.text(words.text(W.invoice_item_rate_hint), xRate, top, end = true)
            g.text(words.text(W.amount), xAmt, top, end = true)
        }
        g.color = Color(0xE4, 0xE2, 0xDC)
        g.drawLine(margin.toInt(), (top + 6).toInt(), (pageW - margin).toInt(), (top + 6).toInt())
        return top + 22
    }

    private fun drawLine(g: Graphics2D, it: InvoiceItem, y: Double): Double {
        g.color = Color.BLACK
        g.font = Font(PrintFonts.family, Font.PLAIN, 10)
        val qty = Format.qty(it.quantity, it.unit)
        // The name in the room its quantity leaves: a long one ran into the figures.
        val room = xQty - PrintFonts.width(g, com.innovation313.roshankhata.data.Digits.forPrint(qty)) - 12 - margin
        // Its batch, when one was written, after the name; the name is what gives way.
        val batch = it.batchNumber?.takeIf { b -> b.isNotBlank() }?.let { b -> words.text(W.batch_label, Format.isolate(b)) }
        val taken = if (batch == null) 0.0 else PrintFonts.width(g, "x" dot batch)
        g.text(fitted(g, it.itemName, room - taken) dot batch, margin, y)
        g.text(qty, xQty, y, end = true)
        if (prices) {
            g.text(Format.money(it.rate), xRate, y, end = true)
            g.font = Font(PrintFonts.family, Font.BOLD, 10)
            g.text(Format.money(it.lineTotal), xAmt, y, end = true)
        }
        return y + 18
    }

    /** The sums (never on a challan) and the note, wrapped to the page. */
    private fun drawFoot(g: Graphics2D, yStart: Double) {
        var y = yStart + 10
        fun sum(label: String, value: String, bold: Boolean = false) {
            g.color = Color.BLACK
            g.font = Font(PrintFonts.family, if (bold) Font.BOLD else Font.PLAIN, if (bold) 12 else 10)
            g.text(label, xRate - 60, y, end = true)
            g.text(value, xAmt, y, end = true)
            y += if (bold) 20 else 16
        }
        if (prices) {
            val t = invoice.totals(items)
            sum(words.text(W.invoice_sum_items), Format.money(t.subtotal))
            if (t.discountAmount > 0) sum(words.text(W.invoice_discount_label), "− " + Format.money(t.discountAmount))
            if (t.taxAmount > 0) sum(words.text(W.invoice_tax_label), Format.money(t.taxAmount))
            if (t.additionalCharge != 0.0) sum(invoice.additionalChargeLabel ?: words.text(W.invoice_feature_extra_charge), Format.money(t.additionalCharge))
            sum(words.text(W.invoice_sum_total), Format.money(t.grandTotal), bold = true)
            if (t.received > 0) {
                sum(words.text(W.invoice_sum_received), Format.money(t.received))
                sum(words.text(W.invoice_sum_balance), Format.signedIfNegative(t.balanceDue), bold = true)
            }
        }
        drawNote(g, noteHere, y + 12)
    }

    private fun drawNote(g: Graphics2D, rows: List<String>, top: Double) {
        g.color = Color.DARK_GRAY
        g.font = Font(PrintFonts.family, Font.PLAIN, 10)
        rows.forEachIndexed { i, row -> g.text(row, margin, top + i * NOTE_ROW) }
    }

    /** Where [drawFoot] leaves the note's first row: the head or a later page's title, the columns, the lines, the sums. */
    private val noteTop: Double by lazy {
        val sums = if (!prices) 0.0 else invoice.totals(items).let { t ->
            16.0 * listOf(true, t.discountAmount > 0, t.taxAmount > 0, t.additionalCharge != 0.0, t.received > 0).count { it } + 20.0 * (if (t.received > 0) 2 else 1)
        }
        (if (chunks.size == 1) 150.0 else 56.0) + 22 + 18 * chunks.last().size + 10 + sums + 12
    }

    private val noteRows: List<String> by lazy {
        val note = invoice.note?.trim()?.takeIf { it.isNotEmpty() } ?: return@lazy emptyList()
        val g = java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB).createGraphics()
        try { g.font = Font(PrintFonts.family, Font.PLAIN, 10); wrapped(g, note, pageW - 2 * margin) } finally { g.dispose() }
    }

    /** The note's rows that fit under the sums, and the rest on pages of their own: the end of it was dropped, unsaid (R6a-53, BC-3313). */
    private val noteHere: List<String> get() = noteRows.take(noteRoom(noteTop))
    private val noteOver: List<List<String>> get() = noteRows.drop(noteRoom(noteTop)).chunked(noteRoom(56.0))

    /** How many sheets this document takes. */
    internal val pageCount: Int get() = chunks.size + noteOver.size

    /** The note as it is printed, page by page from the sums' own: what a test reads without a printer. */
    internal fun notePages(): List<List<String>> = listOf(noteHere) + noteOver

    /** [s] cut to [room] points with "…", whole characters at a time (the labels' own rule). */
    private fun fitted(g: Graphics2D, s: String, room: Double): String = LabelSheet(emptyList()).fitted(g, s, room)

    /** Rows of the note from [top] down to the paper's edge: the foot holds the page's number. */
    private fun noteRoom(top: Double): Int = if (top > NOTE_LAST) 0 else ((NOTE_LAST - top) / NOTE_ROW).toInt() + 1

    private fun wrapped(g: Graphics2D, s: String, room: Double): List<String> = s.lines().flatMap { line ->
        val rows = ArrayList<String>()
        var row = ""
        for (w in line.split(' ')) {
            val next = if (row.isEmpty()) w else "$row $w"
            if (row.isNotEmpty() && PrintFonts.width(g, next) > room) { rows += row; row = w } else row = next
        }
        Format.carried(rows + row)
    }
}
