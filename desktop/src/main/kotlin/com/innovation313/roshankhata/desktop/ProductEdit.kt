package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.ProductName
import com.innovation313.roshankhata.data.UnitWords
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A product's details on the computer (KMP Phase 7aa), the phone's
 * ProductDetailsDialog: name, company, unit, cash and credit price (a
 * cleared box is "no rate", never zero), and the inspection details (type,
 * active ingredient, formulation, registration number). A rename onto
 * another product's name is refused, as the phone refuses it: names are
 * unique. The category the form no longer shows is carried through.
 * [allowedBy]: whose PIN opened it for a cashier (EDIT_BOOK). That one PIN opens the price boxes too ([mayPriceProduct],
 * BC-2580); what the product cost the shop stays hidden.
 */
@Composable
fun ProductEditDialog(dao: KhataDao, product: Product, allowedBy: String? = null, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    // What it cost the shop is not a cashier's to see (RK-035: the box was greyed, the figure in it plain).
    val seesCost = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.REPORTS)
    var name by rememberSaveable { mutableStateOf(product.name) }
    var company by rememberSaveable { mutableStateOf(product.company.orEmpty()) }
    var unit by rememberSaveable { mutableStateOf(UnitWords.label(product.defaultUnit)) }
    var cash by rememberSaveable { mutableStateOf(product.salePrice?.let { Calc.trim(it) }.orEmpty()) }
    var credit by rememberSaveable { mutableStateOf(product.creditPrice?.let { Calc.trim(it) }.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(product.productType.orEmpty()) }
    var technical by rememberSaveable { mutableStateOf(product.technicalName.orEmpty()) }
    var formulation by rememberSaveable { mutableStateOf(product.formulation.orEmpty()) }
    var registration by rememberSaveable { mutableStateOf(product.registrationNumber.orEmpty()) }
    var barcode by rememberSaveable { mutableStateOf(product.barcode.orEmpty()) }
    // Where it is kept, or a word about it (3 Nov 2026): the product's note, on a form for the first time.
    var note by rememberSaveable { mutableStateOf(product.note.orEmpty()) }
    // The names the shop also knows it by (schema 45, the audit's T34): "یوریا, यूरिया" for "Urea", found by the search and Hudhud.
    var otherNames by rememberSaveable { mutableStateOf(product.otherNames.orEmpty()) }
    var cost by rememberSaveable { mutableStateOf(product.costPrice?.takeIf { seesCost }?.let { Calc.trim(it) }.orEmpty()) }
    var lowStock by rememberSaveable { mutableStateOf(product.lowStockLevel?.let { Calc.trim(it) }.orEmpty()) }
    var packUnit by rememberSaveable { mutableStateOf(UnitWords.label(product.packUnit)) }
    var packSize by rememberSaveable { mutableStateOf(product.packSize?.let { Calc.trim(it) }.orEmpty()) }
    var packPrice by rememberSaveable { mutableStateOf(product.packPrice?.let { Calc.trim(it) }.orEmpty()) }
    var taxRate by rememberSaveable { mutableStateOf(product.taxRate?.let { Calc.trim(it) }.orEmpty()) }
    // The trades' tools (schema 47): a part shows where the shop uses it, or the product has it already.
    val tools = LocalTrade.current.tools
    var wholesale by rememberSaveable { mutableStateOf(product.wholesalePrice?.let { Calc.trim(it) }.orEmpty()) }
    var dealer by rememberSaveable { mutableStateOf(product.dealerPrice?.let { Calc.trim(it) }.orEmpty()) }
    var warranty by rememberSaveable { mutableStateOf(product.warrantyMonths?.toString().orEmpty()) }
    var service by rememberSaveable { mutableStateOf(product.isService) }
    var makingVariants by remember { mutableStateOf(false) }
    // Variants (21 Oct 2026): this product as one size, colour or flavour of a main product.
    var parentId by rememberSaveable { mutableStateOf(product.parentId) }
    var variant by rememberSaveable { mutableStateOf(product.variant.orEmpty()) }
    var parentQuery by remember { mutableStateOf("") }
    var others by remember { mutableStateOf<List<Product>>(emptyList()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        others = withContext(Dispatchers.IO) { runCatching {
            val all = dao.productsOnce()
            val byId = all.associateBy { it.id }
            // Never itself, nor one of its own variants: a loop has no main product.
            all.filter { it.id != product.id && !it.isDeleted && com.innovation313.roshankhata.data.ItemGroups.rootOf(it, byId).id != product.id }
        }.getOrDefault(emptyList()) }
    }
    var problem by remember { mutableStateOf<String?>(null) }
    val needName = word(W.enter_name)
    val words = com.innovation313.roshankhata.words.LocalWords.current
    // Prices are the owner's and a manager's to change (POS Phase 5); a cashier sees them, and sets them once a PIN opened this product.
    val mayPrice = mayPriceProduct(allowedBy)

    // A price, count or rate typed but not readable is said and not saved (25 Oct 2026, the audit: it was saved as
    // "no price" in silence); a cleared box is still "no rate".
    val unreadableWords = mapOf(
        W.sale_price_hint to cash, W.credit_price_hint to credit, W.product_cost_hint to cost,
        W.product_low_stock_hint to lowStock, W.product_pack_size to packSize, W.product_pack_price to packPrice,
        W.price_wholesale to wholesale, W.price_dealer to dealer, W.warranty_months to warranty
    )
    fun save() {
        // A price, a cost, a level or a pack typed below nought is refused with its reason, never saved as a minus (BC-1412).
        val minus = unreadableWords.entries.firstOrNull { (_, v) -> Calc.typedBelowZero(v.trim()) }?.key
        if (minus != null) { problem = words.text(W.amount_no_minus) + " — " + words.text(minus); return }
        val bad = unreadableWords.entries.firstOrNull { (_, v) -> v.isNotBlank() && Calc.evalPad(v.trim()) == null }?.key
            ?: W.product_tax_rate.takeIf { taxRate.isNotBlank() && Calc.evalPercent(taxRate.trim()) == null }
        if (bad != null) { problem = words.text(W.enter_valid_amount) + " — " + words.text(bad); return }
        // Half a pack, or a pack's price with no pack, was dropped in silence (RK-152).
        if (packHalf(packUnit, packSize, packPrice)) { problem = words.text(W.fill_both_or_clear) + " — " + words.text(W.product_pack_unit) + " / " + words.text(W.product_pack_size); return }
        val newName = name.trim()
        if (newName.isEmpty()) { problem = needName; return }
        fun typed(v: String) = v.trim().ifEmpty { null }
        val updated = product.copy(
            name = newName,
            nameKey = ProductName.key(newName),
            normalisedName = ProductName.normalised(newName),
            company = typed(company),
            defaultUnit = UnitWords.canonical(unit),
            productType = typed(type),
            technicalName = typed(technical),
            formulation = typed(formulation),
            registrationNumber = typed(registration),
            // A cleared box is "no rate for this": null, not zero. Zero is a price.
            salePrice = typed(cash)?.let { Calc.evalPad(it) },
            creditPrice = typed(credit)?.let { Calc.evalPad(it) },
            barcode = typed(barcode),
            note = typed(note),
            otherNames = com.innovation313.roshankhata.data.ProductFind.cleanOtherNames(otherNames),
            // A hidden cost stays as it is: an empty box is never written back as "no cost".
            costPrice = if (seesCost) typed(cost)?.let { Calc.evalPad(it) } else product.costPrice,
            lowStockLevel = typed(lowStock)?.let { Calc.evalPad(it) },
            // A pack needs both its name and how many are in it; half of one is no pack.
            // By its key, as the other unit: "carton" stood in an Urdu window, and one typed in Urdu was kept as typed (R6a-52).
            packUnit = UnitWords.canonical(packUnit)?.takeIf { (typed(packSize)?.let { Calc.evalPad(it) } ?: 0.0) > 0.0 },
            packSize = typed(packSize)?.let { Calc.evalPad(it) }?.takeIf { it > 0.0 && typed(packUnit) != null },
            packPrice = typed(packPrice)?.let { Calc.evalPad(it) }?.takeIf { typed(packUnit) != null },
            taxRate = typed(taxRate)?.let { Calc.evalPercent(it) }?.takeIf { it > 0.0 },
            parentId = parentId,
            variant = if (parentId != null) typed(variant) else null,
            isService = service,
            wholesalePrice = typed(wholesale)?.let { Calc.evalPad(it) }?.takeIf { it > 0.0 },
            dealerPrice = typed(dealer)?.let { Calc.evalPad(it) }?.takeIf { it > 0.0 },
            warrantyMonths = typed(warranty)?.let { Calc.evalPad(it) }?.toInt()?.takeIf { it in 1..600 }
        )
        saving.run(scope) {
            val clash = withContext(Dispatchers.IO) { dao.productByKey(updated.nameKey) }
            val codeClash = withContext(Dispatchers.IO) { updated.barcode?.let { dao.productByBarcode(it) } }
            if (clash != null && clash.id != product.id && !(product.id == 0L && clash.isDeleted)) {
                problem = words.text(W.product_name_taken, clash.name)
            } else if (codeClash != null && codeClash.id != product.id) {
                problem = words.text(W.product_barcode_taken, codeClash.name)
            } else if (product.id == 0L) {
                // A new product (L91, 8 Nov 2026 review): the phone's Add product, on the computer — the DAO checks the name
                // and the code again and brings a deleted product of that name back with its id and uid.
                val added = withContext(Dispatchers.IO) { dao.addProduct(updated, allowedBy) }
                when (added) {
                    is com.innovation313.roshankhata.data.ProductAdd.Added -> {
                        // The prices it came with, and whose PIN let them be set (R6a-40), as the phone writes it.
                        val set = priceChanges(product, updated, words)
                        if (set.isNotEmpty()) withContext(Dispatchers.IO) { runCatching {
                            dao.log(com.innovation313.roshankhata.data.AuditAction.PRICE_CHANGED, com.innovation313.roshankhata.data.Access.userName, "products", added.id,
                                updated.name + ": " + set.joinToString(", ") + com.innovation313.roshankhata.data.Access.allowedNote(allowedBy))
                        } }
                        onClose()
                    }
                    is com.innovation313.roshankhata.data.ProductAdd.NameTaken -> problem = words.text(W.product_name_taken, added.name)
                    is com.innovation313.roshankhata.data.ProductAdd.BarcodeTaken -> problem = words.text(W.product_barcode_taken, added.name)
                }
            } else {
                // Only what this form changed is written, onto the row as it is now (RK-053): a price that came from the phone
                // while the form stood open is not undone by it.
                val there = withContext(Dispatchers.IO) {
                    // The prices' row in Who did what is the write's own: failing after it, the saved product was "not saved" (R6a-51).
                    dao.editProduct(product, updated, allowedBy = allowedBy, prices = priceChanges(product, updated, words).joinToString(", "))
                }
                if (there) onClose() else problem = words.text(W.save_failed_not_saved)
            }
        }
    }
    // Typing is not thrown away by Esc or the cross (8 Nov 2026, L83): asked first when any box differs from how it opened.
    val opened = remember {
        listOf(product.name, product.company.orEmpty(), UnitWords.label(product.defaultUnit), product.salePrice?.let { Calc.trim(it) }.orEmpty(),
            product.creditPrice?.let { Calc.trim(it) }.orEmpty(), product.productType.orEmpty(), product.technicalName.orEmpty(), product.formulation.orEmpty(),
            product.registrationNumber.orEmpty(), product.barcode.orEmpty(), product.note.orEmpty(), product.costPrice?.takeIf { seesCost }?.let { Calc.trim(it) }.orEmpty(),
            product.lowStockLevel?.let { Calc.trim(it) }.orEmpty(), UnitWords.label(product.packUnit), product.packSize?.let { Calc.trim(it) }.orEmpty(),
            product.packPrice?.let { Calc.trim(it) }.orEmpty(), product.taxRate?.let { Calc.trim(it) }.orEmpty(), product.variant.orEmpty(),
            product.otherNames.orEmpty())
    }
    val close = { if (!saving.busy) onClose() }
    if (makingVariants) AppDialog(onCloseRequest = { makingVariants = false }, onPreviewKeyEvent = escCloses { makingVariants = false }, title = word(W.tool_variants),
        state = rememberDialogState(width = fitW(520.dp), height = fitH(560.dp))) {
        DialogFrame(word(W.tool_variants), onClose = { makingVariants = false }, scroll = false, footer = { FluentButton(word(W.close), { makingVariants = false }, kind = ButtonKind.STANDARD) }) {
            com.innovation313.roshankhata.screens.VariantForm(product, onMake = { labels -> withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) { dao.addVariants(product.id, labels, allowedBy) } }, onMade = {},
                modifier = Modifier.fillMaxWidth())
        }
    }
    AppDialog(onCloseRequest = close, dirty = {
        !saving.busy && (parentId != product.parentId || service != product.isService || wholesale != product.wholesalePrice?.let { Calc.trim(it) }.orEmpty() ||
            dealer != product.dealerPrice?.let { Calc.trim(it) }.orEmpty() || warranty != product.warrantyMonths?.toString().orEmpty() || listOf(name, company, unit, cash, credit, type, technical, formulation, registration, barcode, note, cost, lowStock, packUnit, packSize, packPrice, taxRate, variant, otherNames) != opened)
    }, title = product.name.ifBlank { word(W.product_add) }, state = rememberDialogState(width = fitW(560.dp), height = fitH(920.dp))) {
        // The app's own frame (Marhala 4): one title and ✕, the fields, Cancel and Save always in sight at its foot.
        DialogFrame(
            product.name.ifBlank { word(W.product_add) }, subtitle = word(if (product.id == 0L) W.product_add else W.edit), onClose = close,
            footerStart = { problem?.let { StatusText(it, bad = true) } },
            footer = {
                CancelButton(close, kind = ButtonKind.STANDARD, enabled = !saving.busy)
                FluentButton(word(W.save), { save() }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !saving.busy)
            }
        ) {
            val focus = rememberFocusFirstEmpty(name.isNotBlank(), company.isNotBlank(), unit.isNotBlank())
            Field(word(W.product_name), name, focus[0]) { name = it; problem = null }
            Field(word(W.company_optional), company, focus[1]) { company = it }
            Field(word(W.unit_optional), unit, focus[2]) { unit = it }
            val trade = LocalTrade.current
            SuggestionRow(trade.units(), unit) { unit = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Outlined(cash, { cash = it }, label = { Text(word(W.sale_price_hint)) }, singleLine = true, modifier = Modifier.weight(1f), enabled = mayPrice, calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                Outlined(credit, { credit = it }, label = { Text(word(W.credit_price_hint)) }, singleLine = true, modifier = Modifier.weight(1f), enabled = mayPrice, calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
            }
            Text(word(W.product_price_help), color = c.textMuted, fontSize = 12.sp)
            // The counter (POS Phase 2): the pack's barcode (a USB scanner types it here), the
            // unit's cost to the shop, and the stock level that warns in the bell.
            Field(word(W.product_barcode_hint), barcode) { barcode = it; problem = null }
            Outlined(note, { note = it }, label = { Text(word(W.product_note_label)) }, placeholder = { Text(word(W.product_note_hint)) },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Outlined(otherNames, { otherNames = it }, label = { Text(word(W.product_other_names)) }, placeholder = { Text(word(W.product_other_names_hint)) },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!seesCost) Outlined(word(W.cost_owner_only), {}, label = { Text(word(W.product_cost_hint)) }, singleLine = true, modifier = Modifier.weight(1f), enabled = false)
                else Outlined(cost, { cost = it }, label = { Text(word(W.product_cost_hint)) }, singleLine = true, modifier = Modifier.weight(1f), enabled = mayPrice, calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                Outlined(lowStock, { lowStock = it }, label = { Text(word(W.product_low_stock_hint)) }, singleLine = true, modifier = Modifier.weight(1f), calc = com.innovation313.roshankhata.screens.CalcKind.QUANTITY)
            }
            // Packs and tax (schema 36): a bigger unit stock may come or go in, and this product's tax.
            Text(word(W.product_pack_help), Modifier.padding(top = 4.dp), color = c.textMuted, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Outlined(packUnit, { packUnit = it }, label = { Text(word(W.product_pack_unit)) }, singleLine = true, modifier = Modifier.weight(1f))
                Outlined(packSize, { packSize = it }, label = { Text(word(W.product_pack_size)) }, singleLine = true, modifier = Modifier.weight(1f), calc = com.innovation313.roshankhata.screens.CalcKind.QUANTITY)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Outlined(packPrice, { packPrice = it }, label = { Text(word(W.product_pack_price)) }, singleLine = true, modifier = Modifier.weight(1f), enabled = mayPrice, calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                Outlined(taxRate, { taxRate = it }, label = { Text(word(W.product_tax_rate)) }, singleLine = true, modifier = Modifier.weight(1f), enabled = mayPrice, calc = com.innovation313.roshankhata.screens.CalcKind.PERCENT)
            }
            if (com.innovation313.roshankhata.data.ShopTool.TIERS in tools || product.wholesalePrice != null || product.dealerPrice != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Outlined(wholesale, { wholesale = it }, label = { Text(word(W.price_wholesale)) }, singleLine = true, modifier = Modifier.weight(1f), enabled = mayPrice, calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                    Outlined(dealer, { dealer = it }, label = { Text(word(W.price_dealer)) }, singleLine = true, modifier = Modifier.weight(1f), enabled = mayPrice, calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                }
                Text(word(W.price_tiers_help), color = c.textMuted, fontSize = 12.sp)
            }
            if (com.innovation313.roshankhata.data.ShopTool.SERIALS in tools || product.warrantyMonths != null) Field(word(W.warranty_months), warranty) { warranty = it }
            if (com.innovation313.roshankhata.data.ShopTool.SERVICES in tools || product.isService) Row(verticalAlignment = Alignment.CenterVertically) {
                FluentPill(word(W.product_is_service), service) { service = !service }
            }
            if (com.innovation313.roshankhata.data.ShopTool.VARIANTS in tools && product.id != 0L && product.parentId == null)
                FluentButton(word(W.variants_make), { makingVariants = true }, kind = ButtonKind.STANDARD, enabled = !saving.busy)
            Text(word(W.product_variant_help), Modifier.padding(top = 4.dp), color = c.textMuted, fontSize = 12.sp)
            val main = others.firstOrNull { it.id == parentId }
            if (main != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(word(W.product_variant_of) + ": " + main.name, Modifier.weight(1f), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    IconAction("ic_close", word(W.delete), { parentId = null })
                }
                Field(word(W.product_variant), variant) { variant = it }
            } else {
                Field(word(W.product_variant_of), parentQuery) { parentQuery = it }
                if (parentQuery.isNotBlank()) com.innovation313.roshankhata.data.CounterDraft.search(others, parentQuery, 5).forEach { p ->
                    Row(Modifier.fillMaxWidth().press { parentId = p.id; parentQuery = "" }.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Text(Format.name(p.name), color = c.ink, fontSize = 14.sp)
                    }
                }
            }
            // The trade's own types in the label, as the phone's (TradeVocab.typeHint; 31 Oct 2026: it said
            // "pesticide, fertilizer, seed" to every shop).
            Field(trade.types().take(3).takeIf { it.isNotEmpty() }?.let { word(W.vocab_type_hint, it.joinToString(", ")) } ?: word(W.product_type_hint), type) { type = it }
            SuggestionRow(trade.types(), type) { type = it }
            // The inspector's details (technical name, formulation, registration) belong to the
            // trades an inspector visits (TradeFeatures.inspectorReports); a value already
            // written stays and is saved as it was.
            if (trade.inspector || technical.isNotBlank() || formulation.isNotBlank() || registration.isNotBlank()) {
                Text(word(W.compliance_section), Modifier.padding(top = 8.dp), color = c.ink, fontWeight = FontWeight.Bold)
                // A pharmacy's inspector asks for the drug's words, as on the phone (ProductDetailsDialog).
                val medical = trade.key == "MEDICAL"
                Text(word(if (medical) W.compliance_explain_medical else W.compliance_explain), color = c.textMuted, fontSize = 12.sp)
                Field(word(if (medical) W.technical_name_hint_medical else W.technical_name_hint), technical) { technical = it }
                Field(word(if (medical) W.formulation_hint_medical else W.formulation_hint), formulation) { formulation = it }
                Field(word(if (medical) W.registration_number_hint_medical else W.registration_number_hint), registration) { registration = it }
            }
        }
    }
}

/**
 * May the price boxes of a product's form be typed in: by the signed-in user's own right, or because a manager's or the
 * owner's PIN opened this product for a cashier (23 Dec 2026, the recommended answer, BC-2580; the phone keeps the same rule). A
 * manager may do both, so the PIN that changes a product is never less than the one that changes a price.
 */
internal fun mayPriceProduct(allowedBy: String?): Boolean =
    com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT) || !allowedBy.isNullOrBlank()

/** A pack named without its size, sized without its name, or priced with neither: half of one is no pack. */
internal fun packHalf(unit: String, size: String, price: String): Boolean =
    unit.isBlank() != ((Calc.evalPad(size.trim()) ?: 0.0) <= 0.0) || (price.isNotBlank() && unit.isBlank())

/** Every price, cost, pack price and tax that changed, each by its name, old to new (RK-257: "100/120 → 100/120" said neither). */
internal fun priceChanges(before: Product, after: Product, words: Words): List<String> {
    fun line(key: String, old: Double?, new: Double?, say: (Double) -> String): String? =
        if (old == new) null else words.text(key) + " " + (old?.let(say) ?: "–") + " → " + (new?.let(say) ?: "–")
    val money = { v: Double -> Format.money(v) }
    return listOfNotNull(
        line(W.sale_price_hint, before.salePrice, after.salePrice, money),
        line(W.credit_price_hint, before.creditPrice, after.creditPrice, money),
        line(W.product_cost_hint, before.costPrice, after.costPrice, money),
        line(W.product_pack_price, before.packPrice, after.packPrice, money),
        line(W.price_wholesale, before.wholesalePrice, after.wholesalePrice, money),
        line(W.price_dealer, before.dealerPrice, after.dealerPrice, money),
        line(W.product_tax_rate, before.taxRate, after.taxRate) { Format.percent(it) }
    )
}

@Composable
private fun Field(label: String, value: String, focus: androidx.compose.ui.focus.FocusRequester? = null, set: (String) -> Unit) =
    Outlined(value, set, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth().then(if (focus != null) Modifier.focusRequester(focus) else Modifier))
