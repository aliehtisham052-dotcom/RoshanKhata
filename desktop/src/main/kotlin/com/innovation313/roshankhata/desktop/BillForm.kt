package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.innovation313.roshankhata.data.BillItem
import com.innovation313.roshankhata.data.PartyPick
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word

/** What the bill form hands back: who, the bill's own details, and its lines. */
class NewBill(
    val supplierId: Long?,
    val newSupplierName: String?,
    val billNumber: String?,
    val total: Double,
    val billDate: Long,
    val dueDate: Long?,
    /** Paid from the drawer at once: no khata entry. */
    val paidCash: Boolean,
    val note: String?,
    val items: List<BillItem>,
    /** Paid at once another way (bank, cheque, online, wallet; RK-088): the debt and its payment, the drawer untouched. */
    val paidBy: String? = null
)

/**
 * A new supplier bill (KMP Phase 7m), the phone's dialog_add_bill and
 * dialog_add_bill_item on one page: the supplier picked from the book (or a
 * new name, added as a supplier), bill number, total, bill and due dates,
 * on credit or how it was paid (and what that does to the khata, said before
 * Save), a note, and the delivery's lines with batch and expiry.
 */
@Composable
fun BillForm(
    parties: List<PartyWithBalance>,
    onSave: (NewBill) -> Unit,
    onCancel: () -> Unit,
    /** The shop's products, offered in the line's name box (the phone's SmartSuggest); null offers none. */
    products: ProductShelf? = null,
    /** Told whether anything is typed, so the dialog around the form can ask before Esc throws it away (L83). */
    typed: androidx.compose.runtime.MutableState<Boolean>? = null,
    /** The bill is being written: Save and Cancel wait. */
    busy: Boolean = false
) {
    val c = LocalRoshanColors.current
    var supplierId by rememberSaveable { mutableStateOf<Long?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var number by rememberSaveable { mutableStateOf("") }
    var totalText by rememberSaveable { mutableStateOf("") }
    val focus = rememberFocusFirstEmpty(search.isNotBlank(), totalText.isNotBlank())
    var billDate by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var dueDate by rememberSaveable { mutableStateOf<Long?>(null) }
    // Null: on credit, as most supplier bills are; else how it was paid now (the phone's choices, RK-088).
    var paidWith by rememberSaveable { mutableStateOf<String?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var items by rememberSaveable { mutableStateOf<List<BillItem>>(emptyList()) }
    var picking by remember { mutableStateOf<Int?>(null) } // 0 bill date, 1 due date
    var problem by remember { mutableStateOf<String?>(null) }
    // A line typed in the item form but not added yet (25 Oct 2026, the audit: Save dropped it, with its
    // stock, batch and expiry, in silence). The phone's rule: add it or clear it first.
    var lineBusy by remember { mutableStateOf(false) }
    // A written line brought back into the boxes to correct (W2-44): its place in the list.
    var correcting by rememberSaveable { mutableStateOf<Int?>(null) }
    val total = Calc.evalMoney(totalText)
    androidx.compose.runtime.SideEffect {
        typed?.value = supplierId != null || search.isNotBlank() || number.isNotBlank() || totalText.isNotBlank() ||
            note.isNotBlank() || items.isNotEmpty() || dueDate != null || paidWith != null || lineBusy
    }
    val needSupplier = word(W.enter_supplier)
    val needAmount = word(Calc.amountWord(totalText))     // a figure typed below nought says so (BC-1392)
    val needLine = word(W.line_editor_busy)
    val words = LocalWords.current
    val dueTooEarly = paidWith == null && dueBeforeBill(billDate, dueDate)
    val needDue = word(W.due_before_bill)

    val chosen = parties.firstOrNull { it.id == supplierId }
    // Deleted or joined to another on the phone while this form is open: let go of, and asked again. It was still held behind
    // an empty box, won over the name typed there, and the bill was written on the account in the bin (R6b-18, BC-3429).
    androidx.compose.runtime.LaunchedEffect(parties, supplierId) {
        if (supplierId != null && parties.isNotEmpty() && chosen == null) { supplierId = null; problem = needSupplier }
    }
    /** [apart]: the chosen name is a customer's, and the bill goes to a supplier's own account of that name (the owner, 22 Dec 2026). */
    fun saveNow(apart: Boolean = false) {
        val typed = if (apart) chosen?.name.orEmpty().trim() else search.trim()
        when {
            supplierId == null && typed.isEmpty() -> problem = needSupplier
            total == null -> problem = needAmount
            lineBusy || correcting != null -> problem = needLine
            dueTooEarly -> problem = needDue
            else -> {
                // A typed name that is already in the book is that party, not a twin — by the one rule of every form
                // (PartyPick). A customer's name is shown chosen with its warning first, and saved on the next click
                // (RK-252: what the shop owed was written on a customer's khata with nothing said); a name two accounts
                // share is picked from the list.
                if (supplierId == null) when (val who = PartyPick.resolve(parties, typed, null)) {
                    is PartyPick.Found.One -> { supplierId = who.party.id; if (who.party.isCustomer) return }
                    is PartyPick.Found.Many -> { problem = words.text(W.pick_which_party, Format.isolate(who.name)); return }
                    PartyPick.Found.None -> {}
                }
                val existing = if (apart) null else supplierId
                onSave(
                    NewBill(
                        supplierId = existing,
                        newSupplierName = if (existing == null) typed else null,
                        billNumber = number.trim().ifEmpty { null },
                        total = total,
                        billDate = billDate,
                        // Paid now is due no more (the phone's rule).
                        dueDate = if (paidWith == null) dueDate else null,
                        paidCash = paidWith == PaymentMethod.CASH,
                        note = note.trim().ifEmpty { null },
                        items = items,
                        paidBy = paidWith?.takeIf { it != PaymentMethod.CASH }
                    )
                )
            }
        }
    }
    DialogFrame(
        // The ledger note in full in the body, not cut mid-word as a subtitle (25 Oct 2026, the audit).
        word(W.add_bill),
        onClose = onCancel,
        footerStart = { problem?.let { StatusText(it, bad = true) } },
        footer = {
            CancelButton(onCancel, enabled = !busy)
            FluentButton(word(W.save), { saveNow() }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !busy)
        }
    ) {
        Text(word(W.bill_ledger_note), color = c.textMuted, fontSize = 12.sp)
        if (chosen != null) {
            PartyPicker(parties, supplierId, { supplierId = it; problem = null }, word(W.supplier), word(W.bill_supplier_hint), Modifier.fillMaxWidth())
            if (chosen.isCustomer) {
                Text(word(W.bill_to_customer_warn, Format.isolate(chosen.name)), color = c.owedToMe, fontSize = 12.sp)
                FluentButton(word(W.bill_new_supplier_yes), { saveNow(apart = true) }, kind = ButtonKind.STANDARD, enabled = !busy)
            }
        } else {
            // Typed, not only picked: a supplier not yet in the book is made on save (NewBill.newSupplierName).
            FluentField(search, { search = it; problem = null }, Modifier.fillMaxWidth(), label = word(W.supplier), placeholder = word(W.bill_supplier_hint), leadingIcon = "ic_search", focusRequester = focus[0])
            val q = search.trim().lowercase()
            // Suppliers first: a bill is almost always from one.
            val shown = parties.filter { NameSearch.matches(it.name, it.phone, q) }.sortedBy { it.isCustomer }.take(50)
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 160.dp).card()) {
                items(shown, key = { it.id }) { p ->
                    Text(
                        // The number once: a party named by its own number does not show it twice (25 Oct 2026).
                        Format.name(p.name) wideDot p.phone?.takeIf { !samePhone(it, p.name) }?.let { Format.ltr(it) },
                        Modifier.fillMaxWidth().press { supplierId = p.id; problem = null }.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = c.ink, fontSize = 14.sp
                    )
                    Rule()
                }
            }
            val typed = search.trim()
            if (typed.isNotEmpty() && parties.none { it.name.trim().equals(typed, ignoreCase = true) }) {
                Text(word(W.bill_new_supplier_msg, typed), color = c.textMuted, fontSize = 12.sp)
                // A letter typed wrong ("Sincrop" for "Suncrop") must not quietly start a second khata for the same
                // company: the closest supplier in the book is offered, never chosen for him (the phone's question).
                val similar = remember(typed, parties) {
                    com.innovation313.roshankhata.data.BillScan.similarKnown(typed, parties.filter { !it.isCustomer }.map { it.name })
                        ?.let { name -> parties.firstOrNull { it.name == name } }
                }
                if (similar != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(word(W.bill_similar_supplier, Format.isolate(similar.name)), Modifier.weight(1f), color = c.owedToMe, fontSize = 12.5.sp)
                    FluentButton(word(W.bill_use_existing, Format.isolate(similar.name)), { supplierId = similar.id; problem = null }, kind = ButtonKind.STANDARD)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            FluentField(totalText, { totalText = it; problem = null }, Modifier.weight(1.3f), label = word(W.bill_total_hint), prefix = com.innovation313.roshankhata.data.Currency.symbol, big = true, help = total?.let { Format.money(it) } ?: " ", calc = com.innovation313.roshankhata.screens.CalcKind.MONEY, focusRequester = focus[1])
            FluentField(number, { number = it }, Modifier.weight(1f), label = word(W.bill_number_hint))
        }
        // The lines and the paper's total do not agree: both may be right (a discount), so it is said, not refused (R6b-20).
        com.innovation313.roshankhata.data.BillCheck.itemsTotalIfOther(items, total)?.let { Text(word(W.receipt_items_total, Format.moneyLtr(it)), color = c.owedToMe, fontSize = 12.5.sp) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // A label and a hint that are not the same words (25 Oct 2026, the audit).
            DateBox(word(W.bill_date), Format.dateOnly(billDate), word(W.pick_date), { picking = 0 }, Modifier.weight(1f))
            if (paidWith == null) Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DateBox(word(W.bill_due_date), dueDate?.let { Format.dateOnly(it) }, word(W.pick_date), { picking = 1 }, Modifier.weight(1f))
                if (dueDate != null) IconAction("ic_close", word(W.no_due_date), { dueDate = null; if (problem == needDue) problem = null })
            }
        }
        if (dueTooEarly) StatusText(needDue, bad = true)
        // How it was settled: on credit first and chosen, then every way of paying (it was one "paid in cash" tick, so a
        // bank payment was taken out of the drawer).
        Text(word(W.bill_paid_how), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        PillRow(Modifier.fillMaxWidth()) {
            FluentPill(word(W.bill_paid_credit), paidWith == null) { paidWith = null }
            PaymentMethod.ALL.forEach { m -> FluentPill(PaymentMethod.label(words, m), paidWith == m) { paidWith = m } }
        }
        // What Save will do to the khata or the drawer, said before it is done.
        val who = chosen?.name ?: search.trim()
        if (total != null) when (paidWith) {
            null -> if (who.isNotEmpty()) Text(word(W.bill_credit_note, Format.moneyLtr(total), who), color = c.owedToMe, fontSize = 13.sp)
            PaymentMethod.CASH -> Text(word(W.bill_cash_note, Format.moneyLtr(total)), color = c.inkSoft, fontSize = 13.sp)
            else -> {}
        }
        FluentField(note, { note = it }, Modifier.fillMaxWidth(), label = word(W.note_optional), singleLine = false)

        Text(word(W.bill_items_title), Modifier.padding(top = 6.dp), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        items.forEachIndexed { i, it ->
            Row(Modifier.fillMaxWidth().background(Look.subtle, Look.ctl).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(it.productName, color = c.ink, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(
                            Format.qty(it.quantity, it.unit),
                            it.rate?.let { r -> "@ " + Format.moneyLtr(r) },
                            it.batchNumber?.let { b -> word(W.batch_label, b) },
                            it.expiryDate?.let { e -> word(W.expiry_date) + ": " + Format.dateOnly(e) }
                        ).dotted("  ·  "),
                        color = c.inkSoft, fontSize = 12.sp
                    )
                }
                // A line brought back into the boxes to correct (it could only be deleted and typed again). While one is
                // there, or a new one is typed, the others wait: their places must not move under it.
                FluentButton(word(W.edit), { if (lineBusy) problem = needLine else correcting = i }, kind = ButtonKind.SUBTLE, enabled = correcting == null)
                FluentButton(word(W.delete), { items = items.filterIndexed { j, _ -> j != i } }, kind = ButtonKind.DANGER, enabled = correcting == null)
            }
        }
        androidx.compose.runtime.key(correcting) {
            val at = correcting
            ItemForm(
                at?.let { items.getOrNull(it) }, onBusy = { lineBusy = it; if (!it && problem == needLine) problem = null }, products = products,
                onCancel = if (at == null) null else ({ correcting = null; if (problem == needLine) problem = null })
            ) { line ->
                items = if (at == null) items + line else items.mapIndexed { j, old -> if (j == at) line else old }
                correcting = null
                if (problem == needLine) problem = null
            }
        }
    }
    picking?.let { which ->
        DayPicker(
            if (which == 0) billDate else dueDate,
            onPick = { if (which == 0) billDate = it else dueDate = it; picking = null },
            onDismiss = { picking = null }
        )
    }
}

/**
 * A phone number that only repeats the name (a party saved under its own
 * number, e.g. "+92 348 0000000" named "+92 348 0000000"): shown once.
 */
internal fun samePhone(phone: String, name: String): Boolean {
    if (name.any { it.isLetter() }) return false
    fun digits(s: String) = com.innovation313.roshankhata.data.Digits.toLatin(s).filter { it.isDigit() }
    val p = digits(phone)
    val n = digits(name)
    if (p.isEmpty() || n.length < 7) return false
    return p == n || (p.length >= 10 && n.length >= 10 && p.takeLast(10) == n.takeLast(10))
}

/** One line of the delivery: product, quantity, unit, rate, batch and expiry, with why the last two matter. */
@Composable
internal fun ItemForm(
    existing: BillItem? = null, onBusy: (Boolean) -> Unit = {}, products: ProductShelf? = null,
    /** False while the host writes the line. */
    enabled: Boolean = true,
    /** The host writes the line itself and closes the form: the boxes keep what was typed, so a failed write loses nothing. */
    keepTyped: Boolean = false,
    /** A Cancel beside the button (a line being corrected inside a bill): the line stays as it was. */
    onCancel: (() -> Unit)? = null,
    onAdd: (BillItem) -> Unit
) {
    val c = LocalRoshanColors.current
    var name by rememberSaveable { mutableStateOf(existing?.productName.orEmpty()) }
    var qty by rememberSaveable { mutableStateOf(existing?.quantity?.let { Calc.trim(it) }.orEmpty()) }
    var unit by rememberSaveable { mutableStateOf(com.innovation313.roshankhata.data.UnitWords.label(existing?.unit)) }
    var rate by rememberSaveable { mutableStateOf(existing?.rate?.let { Calc.trim(it) }.orEmpty()) }
    var batch by rememberSaveable { mutableStateOf(existing?.batchNumber.orEmpty()) }
    var expiry by rememberSaveable { mutableStateOf(existing?.expiryDate) }
    // A new line typed but not added yet: the bill's Save waits for it (25 Oct 2026, the audit).
    val busy = existing == null && (name.isNotBlank() || qty.isNotBlank() || unit.isNotBlank() || rate.isNotBlank() || batch.isNotBlank() || expiry != null)
    androidx.compose.runtime.LaunchedEffect(busy) { onBusy(busy) }
    // The dialog around this line asks before Esc throws it away (RK-256).
    fun formNow(): List<Any?> = listOf(name, qty, unit, rate, batch, expiry)
    val opened = rememberOpened(formNow())
    FormTyped { enabled && typedSince(opened, formNow()) }
    var picking by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val needProduct = word(W.enter_product)
    val needQty = word(W.enter_valid_amount)
    val badRate = needQty + " — " + word(W.rate_hint)
    val noMinus = word(W.amount_no_minus)
    Column(Modifier.fillMaxWidth().background(Look.subtle, Look.ctl).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // The shop's products as the name is typed (the phone's bill form suggests them): a pick fills the name,
        // and the product's own unit when none is typed.
        SuggestBox(name, { name = it; problem = null }, products, word(W.product_name_hint), Modifier.fillMaxWidth(), onPick = { item ->
            name = item.value; problem = null
            if (unit.isBlank()) products?.product(item.value)?.defaultUnit?.takeIf { it.isNotBlank() }?.let { unit = com.innovation313.roshankhata.data.UnitWords.label(it) }
        })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Outlined(qty, { qty = it; problem = null }, label = { Text(word(W.qty_hint)) }, singleLine = true, modifier = Modifier.weight(1f), calc = com.innovation313.roshankhata.screens.CalcKind.QUANTITY)
            Outlined(unit, { unit = it }, label = { Text(LocalTrade.current.unitHint()) }, singleLine = true, modifier = Modifier.weight(1f))
            Outlined(rate, { rate = it; problem = null }, label = { Text(word(W.rate_hint)) }, singleLine = true, modifier = Modifier.weight(1f), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
        }
        Outlined(batch, { batch = it }, label = { Text(word(W.batch_number_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text(word(W.batch_why), color = c.textMuted, fontSize = 11.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            FluentButton(word(W.pick_expiry), { picking = true }, kind = ButtonKind.SUBTLE)
            Text(expiry?.let { Format.dateOnly(it) } ?: "", color = c.ink, fontWeight = FontWeight.Bold)
            if (expiry != null) IconAction("ic_close", word(W.filter_clear), { expiry = null })
        }
        // Goods that came in already out of date: said, and still the owner's to write (he may be sending them back).
        expiry?.let { daysPast(it) }?.takeIf { it > 0 }?.let { StatusText(plural(WP.expired_days, it, it), bad = true) }
        Text(word(W.expiry_why), color = c.textMuted, fontSize = 11.sp)
        problem?.let { StatusText(it, bad = true) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Puts the line back as it was; it closes no form, so nothing is asked.
        if (onCancel != null) IconAction("ic_close", word(W.cancel), onCancel)
        FillButton(word(if (existing == null) W.add_item else W.save), Look.accent, enabled = enabled) {
            val q = Calc.evalAmount(qty)
            when {
                name.isBlank() -> problem = needProduct
                // A quantity or rate typed below nought stops the line with its reason (BC-1443): never added with no rate.
                Calc.anyBelowZero(qty, rate) -> problem = noMinus
                q == null -> problem = needQty
                // "32o0" went in with no rate, unsaid (R6b-19, RK-257's rule).
                rate.isNotBlank() && Calc.evalAmount(rate) == null -> problem = badRate
                else -> {
                    val line = BillItem(
                        billId = 0, productName = name.trim(), batchNumber = batch.trim().ifEmpty { null },
                        expiryDate = expiry, quantity = q, unit = com.innovation313.roshankhata.data.UnitWords.canonical(unit),
                        rate = Calc.evalAmount(rate)
                    )
                    onAdd(existing?.let { line.copy(id = it.id, billId = it.billId, note = it.note) } ?: line)
                    if (!keepTyped) { name = ""; qty = ""; unit = ""; rate = ""; batch = ""; expiry = null }
                }
            }
        }
        }
    }
    if (picking) DayPicker(expiry, onPick = { expiry = it; picking = false }, onDismiss = { picking = false })
}

/** Whole days since [day] by the calendar; nought or less when it is today or still to come. */
internal fun daysPast(day: Long, now: Long = System.currentTimeMillis()): Int =
    (com.innovation313.roshankhata.data.DayMath.dayNumber(now) - com.innovation313.roshankhata.data.DayMath.dayNumber(day)).toInt()
