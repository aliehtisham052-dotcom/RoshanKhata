package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.data.TradeVocab
import com.innovation313.roshankhata.data.UnitWords
import android.app.Activity
import android.widget.EditText
import android.widget.TextView
import android.view.View
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.ProductName
import com.innovation313.roshankhata.data.ProductAdd
import kotlinx.coroutines.launch
import com.innovation313.roshankhata.data.Digits

/**
 * The one form that edits a product.
 *
 * It lived inside ProductsActivity until the bill screen needed it too: an
 * owner writing a supplier bill has the label in their hand at that exact
 * moment, which is the only moment the company and the registration number
 * are easy to answer. Two screens asking the same four questions with two
 * separate forms is how they end up disagreeing — one gaining a field, the
 * other keeping an old hint — so there is one form and both screens open it.
 *
 * The compliance fields are the reason this exists: an inspector reads the
 * registration number and the active ingredient off the bottle, and the
 * ledger had nowhere to keep either. Everything below the name is optional
 * and stays optional. A feed or seed shop must never be made to answer
 * pesticide questions in order to save a product.
 */
object ProductDetailsDialog {

    /**
     * Is this product missing anything an inspection asks for?
     *
     * Deliberately the SAME four fields, in the same order, as
     * InspectorReport's own incomplete-products rule. A second definition of
     * "incomplete" would let this prompt nag about a product the register
     * calls complete, or stay quiet about one it flags — and the owner would
     * rightly stop believing both.
     */
    fun needsLabelDetails(p: Product): Boolean =
        p.company.isNullOrBlank() ||
            p.registrationNumber.isNullOrBlank() ||
            p.technicalName.isNullOrBlank() ||
            p.formulation.isNullOrBlank()

    /**
     * Before a product the book has is opened for a change: [then] at once for the owner and a manager, else after a PIN, with
     * whose it was (the owner's yes 22 Dec 2026; the computer's Edit has asked since RK-266). Every edit on the phone comes
     * through here. A form put back after a rotation ([typedBefore]) keeps the name it was opened with.
     */
    fun edit(activity: Activity, dao: KhataDao, typedBefore: FormDraft.Saved? = null, then: (String?) -> Unit) {
        val p = com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK
        // Nobody signed in: what the last person had open does not come back over the sign-in.
        if (com.innovation313.roshankhata.data.Access.locked) return
        typedBefore?.allowedBy?.let { by -> then(by); return }
        AccessUi.allowed(activity, dao, p, AccessUi.what(activity, p), then = then)
    }

    /**
     * @param onSaved run on the main thread after a successful save, so the
     *   calling screen can refresh its own figures — or open the next product
     *   in a queue, which is what the bill screen does.
     */
    fun show(
        activity: Activity,
        product: Product,
        dao: KhataDao,
        onSaved: () -> Unit = {},
        onDismissed: () -> Unit = {},
        /**
         * What the supplier's bill already says (LabelGuess): put into EMPTY
         * boxes only, never over a value the product already has, and saved
         * only if the owner presses Save.
         */
        guess: com.innovation313.roshankhata.data.LabelGuess.Guess? = null,
        /**
         * Set when this form is one of several in a row (the bill screen's
         * label queue): the title says where the owner is, the buttons read
         * Skip / Save & next, and Back returns to the previous product.
         */
        step: Step? = null,
        /** What is typed, kept for a rebuilt screen (22 Dec 2026, BC-1861), and that text put back when it was. */
        keep: FormDraft? = null,
        typedBefore: FormDraft.Saved? = null,
        /** Whose PIN opened an edit for a cashier ([edit]); null when the signed-in user's own right was enough. */
        allowedBy: String? = null,
        /** False where one PIN opened a run of forms (the bill's label queue): it was given for labels, not for every price in it. */
        pinOpensPrices: Boolean = true
    ) {
        val view = activity.layoutInflater.inflate(R.layout.dialog_edit_product, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        // Larger text on a narrow phone: the paired boxes one under the other, so a price or a barcode is read whole.
        for (id in listOf(R.id.etSalePrice, R.id.etCostPrice, R.id.etPackUnit, R.id.etPackPrice))
            TextFit.stackWhenTight(view.findViewById<View>(id).parent.parent as android.widget.LinearLayout, FORM_SIDES_DP)
        TextFit.stackWhenTight(view.findViewById<View>(R.id.etBarcode).parent as android.widget.LinearLayout, FORM_SIDES_DP, BARCODE_DP)
        fun field(id: Int) = view.findViewById<EditText>(id)

        val etName = field(R.id.etProductName).apply { BoxLimits.put(this, product.name) }
        val etCompany = field(R.id.etProductCompany).apply { BoxLimits.put(this, product.company ?: guess?.company) }
        val etUnit = field(R.id.etProductUnit).apply { BoxLimits.put(this, UnitWords.label(product.defaultUnit ?: guess?.unit)) }
        // The guessed kind in the app's language, like the field's own hint.
        // LabelGuess keeps its three kinds in English for its own reasoning.
        val guessedType = when (guess?.type) {
            "Pesticide" -> activity.getString(R.string.product_type_pesticide)
            "Fertilizer" -> activity.getString(R.string.product_type_fertilizer)
            "Seed" -> activity.getString(R.string.product_type_seed)
            else -> guess?.type
        }
        val etType = view.findViewById<android.widget.AutoCompleteTextView>(R.id.etProductType).apply {
            BoxLimits.put(this, product.productType ?: guessedType)
            // The trade's own types (9 Oct): a dairy is offered Milk, Packaged,
            // Feed; a pharmacy Tablet, Syrup, Injection. Typed words still save.
            setAdapter(android.widget.ArrayAdapter(activity, R.layout.item_dropdown_row, TradeVocab.types(activity)))
            setOnClickListener { if (text.isNullOrBlank()) showDropDown() }
        }
        view.findViewById<android.widget.TextView>(R.id.tvProductTypeLabel).text = TradeVocab.typeHint(activity)
        // The unit is asked above its box (30 Oct 2026), in the shop's own units.
        view.findViewById<android.widget.TextView>(R.id.tvProductUnitLabel).text = TradeVocab.unitOptionalHint(activity)
        // The inspection details belong to the trades an inspector visits
        // (9 Oct): hidden for any other, in the medical trade's own words for
        // a pharmacy. Hidden fields still hold what was saved, so a trade
        // switch never erases them.
        val trade = com.innovation313.roshankhata.data.Trade.current(activity)
        view.findViewById<View>(R.id.complianceGroup).visibility =
            if (com.innovation313.roshankhata.data.TradeFeatures.inspectorReports(activity)) View.VISIBLE else View.GONE
        if (trade == com.innovation313.roshankhata.data.Trade.MEDICAL) {
            view.findViewById<android.widget.TextView>(R.id.tvComplianceExplain).setText(R.string.compliance_explain_medical)
            view.findViewById<android.widget.TextView>(R.id.tvTechnicalLabel).setText(R.string.technical_name_hint_medical)
            view.findViewById<android.widget.TextView>(R.id.tvFormulationLabel).setText(R.string.formulation_hint_medical)
            view.findViewById<android.widget.TextView>(R.id.tvRegistrationLabel).setText(R.string.registration_number_hint_medical)
        }
        val etTechnical = field(R.id.etTechnicalName).apply { BoxLimits.put(this, product.technicalName) }
        val etFormulation = field(R.id.etFormulation).apply { BoxLimits.put(this, product.formulation ?: guess?.formulation) }
        val etRegistration =
            field(R.id.etRegistrationNumber).apply { BoxLimits.put(this, product.registrationNumber) }

        // Shown trimmed rather than as a raw double: a rate of 1850 should
        // read "1850", not "1850.0", and the owner should get back exactly
        // what they typed.
        val etSalePrice = field(R.id.etSalePrice).apply {
            setText(product.salePrice?.let { Format.plain(it) } ?: "")
        }
        val etCreditPrice = field(R.id.etCreditPrice).apply {
            setText(product.creditPrice?.let { Format.plain(it) } ?: "")
        }
        // Prices are the owner's and a manager's to change (POS Phase 5); a cashier sees them. The PIN that opened this
        // form opens them too, for this one product (23 Dec 2026, BC-2560): whoever gave it may change a price.
        val mayPrice = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT) ||
            (pinOpensPrices && !allowedBy.isNullOrBlank())
        etSalePrice.isEnabled = mayPrice; etCreditPrice.isEnabled = mayPrice
        // The counter (POS Phase 2): barcode (typed, or read by the camera), cost, warning level.
        val etBarcode = field(R.id.etBarcode).apply { BoxLimits.put(this, product.barcode) }
        // Where it is kept, or a word about it (3 Nov 2026): the product's note, on a form for the first time.
        val etNote = field(R.id.etProductNote).apply { BoxLimits.put(this, product.note) }
        // The names the shop also knows it by (schema 45, the audit's T34): the same goods in another script, found by the search,
        // the price check and Hudhud.
        val etOtherNames = field(R.id.etProductOtherNames).apply { BoxLimits.put(this, product.otherNames) }
        // What the shop paid is not a cashier's to see (22 Dec 2026, BC-1872): the box says whose it is instead of the
        // figure, and a save leaves the product's cost as it was (fromForm).
        val maySeeCost = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.REPORTS)
        val etCostPrice = field(R.id.etCostPrice).apply {
            if (maySeeCost) setText(product.costPrice?.let { Format.plain(it) } ?: "")
            else { setText(""); setHint(R.string.cost_owner_only) }
            isEnabled = mayPrice && maySeeCost
        }
        val etLowStock = field(R.id.etLowStock).apply { setText(product.lowStockLevel?.let { Format.plain(it) } ?: "") }
        // Packs and tax (schema 36). The pack price and the tax are prices: a cashier sees them, the owner sets them.
        val etPackUnit = field(R.id.etPackUnit).apply { BoxLimits.put(this, UnitWords.label(product.packUnit)) }
        val etPackSize = field(R.id.etPackSize).apply { setText(product.packSize?.let { Format.plain(it) } ?: "") }
        val etPackPrice = field(R.id.etPackPrice).apply { setText(product.packPrice?.let { Format.plain(it) } ?: ""); isEnabled = mayPrice }
        val etTaxRate = field(R.id.etTaxRate).apply { setText(product.taxRate?.let { Format.plain(it) } ?: ""); isEnabled = mayPrice }
        // The trades' tools (schema 47): a part shows where the shop uses it, or the product has it already. Prices stay the owner's.
        val tools = com.innovation313.roshankhata.data.BusinessProfile.tools(activity)
        fun group(id: Int, on: Boolean) { view.findViewById<View>(id).visibility = if (on) View.VISIBLE else View.GONE }
        val etWholesale = field(R.id.etWholesalePrice).apply { setText(product.wholesalePrice?.let { Format.plain(it) } ?: ""); isEnabled = mayPrice }
        val etDealer = field(R.id.etDealerPrice).apply { setText(product.dealerPrice?.let { Format.plain(it) } ?: ""); isEnabled = mayPrice }
        group(R.id.tiersGroup, com.innovation313.roshankhata.data.ShopTool.TIERS in tools || product.wholesalePrice != null || product.dealerPrice != null)
        val etWarranty = field(R.id.etWarranty).apply { setText(product.warrantyMonths?.toString() ?: "") }
        group(R.id.warrantyGroup, com.innovation313.roshankhata.data.ShopTool.SERIALS in tools || product.warrantyMonths != null)
        val etService = field(R.id.etServiceKept).apply { setText(if (product.isService) "1" else "") }
        val cbService = view.findViewById<android.widget.CheckBox>(R.id.cbService)
        cbService.isChecked = product.isService
        cbService.setOnCheckedChangeListener { _, on -> etService.setText(if (on) "1" else "") }
        group(R.id.cbService, com.innovation313.roshankhata.data.ShopTool.SERVICES in tools || product.isService)
        // Its sizes and colours at once, once it is in the book.
        val btnVariants = view.findViewById<View>(R.id.btnVariants)
        group(R.id.btnVariants, product.id != 0L && step == null && product.parentId == null && com.innovation313.roshankhata.data.ShopTool.VARIANTS in tools)
        btnVariants.setOnClickListener { makeVariants(activity, dao, product, allowedBy, onSaved) }
        // Variants (21 Oct 2026): the main product chosen by name from the book's own products —
        // never this one, nor one of its own variants (a loop has no main product).
        var mains: List<com.innovation313.roshankhata.data.Product> = emptyList()
        val etVariantOf = view.findViewById<android.widget.AutoCompleteTextView>(R.id.etVariantOf)
        val etVariant = field(R.id.etVariant).apply { BoxLimits.put(this, product.variant) }
        // The box as the main products filled it: until then, and while it still says that, the link stays (BC-1871).
        var mainsLoaded = false
        var openedMain = ""
        AppScope.launch {
            // Not read: the box stays as it is and the product keeps its link.
            val all = runCatching { dao.productsOnce() }.getOrNull() ?: return@launch
            val byId = all.associateBy { it.id }
            val list = all.filter { it.id != product.id && !it.isDeleted && com.innovation313.roshankhata.data.ItemGroups.rootOf(it, byId).id != product.id }
            activity.runOnUiThread {
                mains = list
                BoxLimits.roomFor(etVariantOf, list.maxOfOrNull { it.name.length } ?: 0)
                etVariantOf.setAdapter(android.widget.ArrayAdapter(activity, R.layout.item_dropdown_row, list.map { it.name }))
                openedMain = product.parentId?.let { pid -> list.firstOrNull { it.id == pid }?.name }.orEmpty()
                // Never over a name typed, or put back, before the list was in.
                if (etVariantOf.text.isNullOrBlank()) etVariantOf.setText(openedMain, false)
                mainsLoaded = true
            }
        }
        view.findViewById<View>(R.id.btnScanBarcode).setOnClickListener {
            val options = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_ALL_FORMATS)
                .enableAutoZoom().build()
            com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(activity, options).startScan()
                .addOnSuccessListener { b -> b.rawValue?.trim()?.takeIf { it.isNotEmpty() }?.let { etBarcode.setText(it) } }
                .addOnFailureListener { Toast.makeText(activity, R.string.qr_scan_failed, Toast.LENGTH_LONG).show() }
        }

        // Said when anything came from the bill, so a guessed box is never
        // mistaken for one the owner filled himself.
        val guessed = guess != null && (
            (product.company == null && guess.company != null) ||
                (product.defaultUnit == null && guess.unit != null) ||
                (product.productType == null && guess.type != null) ||
                (product.formulation == null && guess.formulation != null)
            )

        view.findViewById<TextView>(R.id.tvGuessNote).visibility =
            if (guessed) View.VISIBLE else View.GONE

        val lastStep = step == null || step.position == step.total - 1
        // A product not yet in the book (id 0): the Products screen's Add (30 Oct 2026).
        val isNew = product.id == 0L

        fun typed(e: EditText) = e.text.toString().trim().ifEmpty { null }

        fun mainProduct() = VariantLink.of(mainsLoaded, openedMain, etVariantOf.text.toString(), product.parentId, mains.map { it.id to it.name })

        /**
         * What the form cannot take, said on its own box and the form left as it is (22 Dec 2026, BC-1862, BC-1873): a
         * missing name, half of a pack (it was dropped in silence), a main product that is none of the shop's.
         */
        fun refused(): Boolean {
            fun on(box: EditText, words: Int): Boolean {
                box.error = activity.getString(words)
                box.requestFocus()
                return true
            }
            if (typed(etName) == null) return on(etName, R.string.enter_name)
            val packName = typed(etPackUnit) != null
            val packSize = (Digits.parse(typed(etPackSize)) ?: 0.0) > 0.0
            if (packName && !packSize) return on(etPackSize, R.string.fill_both_or_clear)
            if (!packName && (typed(etPackSize) != null || typed(etPackPrice) != null)) return on(etPackUnit, R.string.fill_both_or_clear)
            // A figure that cannot be read is not "no price" (BC-3167): said on its box, as the computer's form does.
            for (box in listOf(etSalePrice, etCreditPrice, etCostPrice, etLowStock, etPackSize, etPackPrice, etWholesale, etDealer, etWarranty))
                if (typed(box) != null && Digits.parse(typed(box)) == null) return on(box, R.string.enter_valid_amount)
            if (mainProduct().unmatched) return on(etVariantOf, R.string.products_no_match)
            return false
        }

        /** The product as the form now reads; one reading for an edit and an add alike. */
        fun fromForm(newName: String) = product.copy(
            name = newName,
            nameKey = ProductName.key(newName),
            normalisedName = ProductName.normalised(newName),
            company = typed(etCompany),
            // Carried through untouched: the box is gone from the
            // form, the column is not. Writing null here would erase
            // a value the owner typed before today and never asked
            // to lose.
            category = product.category,
            defaultUnit = UnitWords.canonical(etUnit.text.toString()),
            productType = typed(etType),
            technicalName = typed(etTechnical),
            formulation = typed(etFormulation),
            registrationNumber = typed(etRegistration),
            // A cleared box means "I do not quote a rate for this",
            // which is a null and not a zero. Zero is a price.
            salePrice = Digits.parse(typed(etSalePrice)),
            creditPrice = Digits.parse(typed(etCreditPrice)),
            barcode = typed(etBarcode),
            note = typed(etNote),
            otherNames = com.innovation313.roshankhata.data.ProductFind.cleanOtherNames(typed(etOtherNames)),
            costPrice = if (maySeeCost) Digits.parse(typed(etCostPrice)) else product.costPrice,
            lowStockLevel = Digits.parse(typed(etLowStock)),
            // A pack needs both its name and how many are in it; half of one is no pack.
            // By its key, as the other unit (R6a-52).
            packUnit = UnitWords.canonical(etPackUnit.text.toString())?.takeIf { (Digits.parse(typed(etPackSize)) ?: 0.0) > 0.0 },
            packSize = Digits.parse(typed(etPackSize))?.takeIf { it > 0.0 && typed(etPackUnit) != null },
            packPrice = Digits.parse(typed(etPackPrice))?.takeIf { typed(etPackUnit) != null },
            taxRate = typed(etTaxRate)?.let { com.innovation313.roshankhata.ui.Calc.evalPercent(it) }?.takeIf { it > 0.0 },
            // The main product by its exact name; kept as it was until the list is in, or while the box is untouched.
            parentId = mainProduct().parentId,
            variant = typed(etVariant)?.takeIf { mainProduct().parentId != null },
            isService = etService.text.toString() == "1",
            wholesalePrice = Digits.parse(typed(etWholesale))?.takeIf { it > 0.0 },
            dealerPrice = Digits.parse(typed(etDealer))?.takeIf { it > 0.0 },
            warrantyMonths = Digits.parse(typed(etWarranty))?.toInt()?.takeIf { it in 1..600 }
        )

        /** The price line who-did-what keeps when a price was set or changed; [id] is the product's row. */
        suspend fun logPrices(updated: Product, id: Long) {
            val changes = priceChanges(product, updated) { activity.getString(it) }
            if (changes.isEmpty()) return
            dao.log(com.innovation313.roshankhata.data.AuditAction.PRICE_CHANGED, com.innovation313.roshankhata.data.Access.userName, "products", id,
                updated.name + ": " + changes.joinToString(", ") + com.innovation313.roshankhata.data.Access.allowedNote(allowedBy))
        }

        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(
                if (step == null) activity.getString(if (isNew) R.string.product_add else R.string.product_edit_details)
                else Digits.string(activity.resources, R.string.label_step_title, step.position + 1, step.total)
            )
            .setView(view)
            // Skip still advances a queue — an owner who skips one product
            // should reach the next, not be dropped out of the run.
            .setNegativeButton(if (step != null) R.string.label_step_skip else R.string.cancel) { _, _ -> onDismissed() }
            .setOnCancelListener { onDismissed() }
            .apply {
                step?.onBack?.let { back -> setNeutralButton(R.string.back) { _, _ -> back() } }
            }
            // A new product's Save is wired after create(), so a missing or taken name keeps the form open.
            .setPositiveButton(if (lastStep) R.string.save else R.string.label_step_save_next, null)
            .create()

        /**
         * Editing a product the book has. The form stays open until the row is written (22 Dec 2026, BC-1862: it closed
         * first, so a name or barcode another product holds threw away everything typed). In the bill's queue Skip is
         * the way past a product. Only what the form changed is written, onto the row as it is now ([KhataDao.editProduct]).
         */
        fun saveEdit() {
            if (refused()) return
            val updated = fromForm(etName.text.toString().trim())
            val save = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
            save.isEnabled = false
            keep?.writing = true
            // AppScope for the write itself: leaving the screen right
            // after Save must not cancel it. The clash check runs in the
            // same block so the read and the write cannot be separated by
            // the owner walking away.
            AppScope.launch {
                var nameHeldBy: String? = null
                var codeHeldBy: String? = null
                val result = runCatching {
                    // Only a rename can collide; keeping the same name finds
                    // this very product and is no clash at all. nameKey is a
                    // UNIQUE index, so without this check the write would be
                    // refused inside a coroutine with the owner believing it
                    // saved.
                    nameHeldBy = dao.productByKey(updated.nameKey)?.takeIf { it.id != product.id }?.name
                    // A barcode names one product: the same code on two would ring the wrong one up.
                    codeHeldBy = updated.barcode?.let { dao.productByBarcode(it) }?.takeIf { it.id != product.id }?.name
                    nameHeldBy == null && codeHeldBy == null && dao.editProduct(product, updated, allowedBy = allowedBy)
                }
                val written = result.getOrDefault(false)
                // The product is in the book whatever happens to its audit line.
                if (written) runCatching { logPrices(updated, product.id) }
                activity.runOnUiThread {
                    keep?.writing = false
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    // Left (Skip, Back) while it was being written: the queue has already moved on.
                    if (!dialog.isShowing) { if (written && step == null) onSaved(); return@runOnUiThread }
                    save.isEnabled = true
                    val name = nameHeldBy
                    val code = codeHeldBy
                    when {
                        written -> { dialog.dismiss(); onSaved() }
                        name != null -> { etName.error = activity.getString(R.string.product_name_taken, name); etName.requestFocus() }
                        code != null -> { etBarcode.error = activity.getString(R.string.product_barcode_taken, code); etBarcode.requestFocus() }
                        // A read-only phone refuses with its own notice (ViewerMode); anything else is said here.
                        result.exceptionOrNull() !is kotlinx.coroutines.CancellationException ->
                            Toast.makeText(activity, R.string.save_failed_not_saved, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        /**
         * Adding a product: the form stays open until the book has it, so a missing name, or one
         * or a barcode another product already holds, is said over what was typed instead of
         * losing it. The name and barcode are checked and the row written in one transaction
         * ([KhataDao.addProduct]); the write runs on AppScope so leaving the screen cannot cut it.
         */
        fun saveNew() {
            if (refused()) return
            val fresh = fromForm(etName.text.toString().trim())
            val save = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
            save.isEnabled = false
            keep?.writing = true
            AppScope.launch {
                val result = runCatching { dao.addProduct(fresh, allowedBy) }
                // The product is in the book whatever happens to its audit line.
                (result.getOrNull() as? ProductAdd.Added)?.let { added -> runCatching { logPrices(fresh, added.id) } }
                activity.runOnUiThread {
                    keep?.writing = false
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    save.isEnabled = true
                    when (val r = result.getOrNull()) {
                        is ProductAdd.Added -> { dialog.dismiss(); onSaved() }
                        is ProductAdd.NameTaken -> { etName.error = activity.getString(R.string.product_name_taken, Format.isolate(r.name)); etName.requestFocus() }
                        is ProductAdd.BarcodeTaken -> { etBarcode.error = activity.getString(R.string.product_barcode_taken, Format.isolate(r.name)); etBarcode.requestFocus() }
                        // A read-only phone refuses with its own notice (ViewerMode); anything else is said here.
                        null -> if (result.exceptionOrNull() !is kotlinx.coroutines.CancellationException)
                            Toast.makeText(activity, R.string.save_failed_not_saved, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener { if (isNew) saveNew() else saveEdit() }
        }
        // A tap beside the form used to close it — and in the queue that
        // silently skipped the product with everything typed lost. Only the
        // buttons (or Back) close it now.
        dialog.setCanceledOnTouchOutside(false)
        val boxes = FORM_BOXES.mapNotNull { view.findViewById<EditText>(it) }
        // What was typed before the screen was rebuilt, over the product as it stands. A cashier's cost box is never kept.
        typedBefore?.let { FormDraft.fill(boxes, it.texts) }
        if (!maySeeCost) etCostPrice.setText("")
        cbService.isChecked = etService.text.toString() == "1"
        keep?.open(0, arg = { product.id }) { boxes }
        keep?.allowedBy = allowedBy
        dialog.setOnDismissListener { keep?.closed(activity) }
        dialog.show()
        KeyboardFollow.dialog(dialog)
        // Next follows the form as it reads (10 Nov 2026): cash price, then credit price beside it, then the
        // barcode under them - Android's own search went straight down past the credit price.
        FormFocus.chain(boxes)
        // Cursor in the first empty box (a blank new product: the name, keyboard up); an edit with all four
        // filled keeps the keyboard down (8 Nov 2026, the owner's focus rule).
        FormFocus.focusFirstEmpty(listOf(etName, etCompany, etUnit, etType), true, dialog.window)
    }

    /** What the dialog keeps on both sides together: its own 24 dp from the screen's edge and the form's 24 dp. */
    private const val FORM_SIDES_DP = 96

    /** A 13-figure barcode's width beside the Scan button, for [TextFit.stackWhenTight]. */
    private const val BARCODE_DP = 80

    /** The form's boxes in reading order: the keyboard's Next, and the order a kept form's text is written in. */
    private val FORM_BOXES = listOf(
        R.id.etProductName, R.id.etProductCompany, R.id.etProductUnit, R.id.etSalePrice, R.id.etCreditPrice,
        R.id.etBarcode, R.id.etProductNote, R.id.etProductOtherNames, R.id.etCostPrice, R.id.etLowStock, R.id.etPackUnit,
        R.id.etPackSize, R.id.etPackPrice, R.id.etTaxRate, R.id.etVariantOf, R.id.etVariant,
        R.id.etProductType, R.id.etTechnicalName, R.id.etFormulation, R.id.etRegistrationNumber,
        R.id.etWholesalePrice, R.id.etDealerPrice, R.id.etWarranty, R.id.etServiceKept
    )

    /** The shared form of an item's sizes and colours (schema 47); [onSaved] once some are made. */
    private fun makeVariants(activity: Activity, dao: KhataDao, product: Product, allowedBy: String?, onSaved: () -> Unit) {
        val dark = (activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val words = com.innovation313.roshankhata.data.AndroidWords(activity)
        val view = androidx.compose.ui.platform.ComposeView(activity)
        val dialog = MaterialAlertDialogBuilder(activity).setTitle(R.string.tool_variants).setView(view).setPositiveButton(R.string.close, null).show()
        FormFocus.allowKeyboard(dialog)
        KeyboardFollow.dialog(dialog)
        view.setContent {
            com.innovation313.roshankhata.screens.RoshanTheme(dark = dark, phone = true) {
                com.innovation313.roshankhata.words.ProvideWords(words) {
                    com.innovation313.roshankhata.screens.VariantForm(product, onMake = { labels ->
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.NonCancellable) { dao.addVariants(product.id, labels, allowedBy) }
                    }, onMade = onSaved)
                }
            }
        }
    }

    /**
     * Every price, cost, pack price and tax that changed, each by its name, old to new, as the computer writes them
     * (RK-257): "100/120 → 100/120" said neither which, nor a pack's price at all. "–" is no price. Each pair of figures
     * is sealed left-to-right, so "old → new" keeps its order in an RTL language (21 Oct 2026).
     */
    internal fun priceChanges(before: Product, after: Product, word: (Int) -> String): List<String> {
        fun line(label: Int, old: Double?, new: Double?): String? =
            if (old == new) null
            else word(label) + " " + Format.ltr((old?.let { Format.plain(it) } ?: "\u2013") + " \u2192 " + (new?.let { Format.plain(it) } ?: "\u2013"))
        return listOfNotNull(
            line(R.string.sale_price_hint, before.salePrice, after.salePrice),
            line(R.string.credit_price_hint, before.creditPrice, after.creditPrice),
            line(R.string.product_cost_hint, before.costPrice, after.costPrice),
            line(R.string.product_pack_price, before.packPrice, after.packPrice),
            line(R.string.price_wholesale, before.wholesalePrice, after.wholesalePrice),
            line(R.string.price_dealer, before.dealerPrice, after.dealerPrice),
            line(R.string.product_tax_rate, before.taxRate, after.taxRate)
        )
    }

    /** Where this form sits in a run of several; see [show]. */
    class Step(val position: Int, val total: Int, val onBack: (() -> Unit)?)
}
