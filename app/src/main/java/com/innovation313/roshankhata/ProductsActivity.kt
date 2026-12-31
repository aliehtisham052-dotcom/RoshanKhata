package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.string
import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.data.quantity

import com.innovation313.roshankhata.ui.ChoiceSheet
import com.innovation313.roshankhata.data.Digits

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Stock
import com.innovation313.roshankhata.ui.ProductAdapter
import com.innovation313.roshankhata.ui.ProductDetailsDialog
import com.innovation313.roshankhata.ui.ScreenInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.innovation313.roshankhata.ui.dot

/**
 * What the shop deals in, and what is left of it.
 *
 * The figures here are only as good as the links behind them. Every entry
 * written before products existed carries a name and no product, and until
 * those are tied nothing has moved as far as this screen can tell. So the
 * tying is offered on the screen whose numbers depend on it, rather than
 * buried in a settings list where it would be found months later.
 *
 * The screen states its own blind spot in the note at the top, the same way
 * the expiry screen does. A stock figure that silently omits half the shop is
 * worse than no figure, because it will be believed.
 */
class ProductsActivity : BaseActivity() {

    private lateinit var adapter: ProductAdapter
    private lateinit var tvEmpty: View
    private lateinit var tvEmptyText: TextView

    /** Every product with its stock, before the search box narrows it. */
    private var allStock: List<Stock.ProductStock> = emptyList()
    /** Each product's technical / generic name, so the search finds a medicine by its salt (31 Oct 2026). */
    private var technicalById: Map<Long, String> = emptyMap()
    /** Each product's barcode and note (its place), so the search finds a scanned code or "Rack 3" (3 Nov 2026). */
    private var barcodeById: Map<Long, String> = emptyMap()
    private var noteById: Map<Long, String> = emptyMap()
    /** Each product's other names (schema 45): the search finds "Urea" by "یوریا" when the shop wrote it. */
    private var otherNamesById: Map<Long, String> = emptyMap()
    /** Each product's own warning level, for the colour of what is left. */
    private var lowById: Map<Long, Double> = emptyMap()
    /** The products themselves, for the price check a scanned code opens. */
    private var allProducts: List<com.innovation313.roshankhata.data.Product> = emptyList()
    private lateinit var btnLink: MaterialButton

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    /** The file name offered to the save sheet, for the log's line. */
    private var exportName = "products"

    /** Export: the system's save sheet names the file, the list is written to it. */
    private val saveCsv = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")) { uri: android.net.Uri? ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val name = exportName
            val ok = withContext(Dispatchers.IO) {
                val written = runCatching {
                    val text = com.innovation313.roshankhata.data.ProductCsv.text(dao.productsOnce(),
                        com.innovation313.roshankhata.data.ProductCsv.headers(com.innovation313.roshankhata.data.AndroidWords(this@ProductsActivity)))
                    // Emptied first ("wt"): a shorter list over an older file could keep that file's last rows (H2-19).
                    contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }.isSuccess
                // The list left the app: said in Who did what, as the computer does (H2-14). A half-written file is not left behind.
                if (written) runCatching { dao.log(com.innovation313.roshankhata.data.AuditAction.EXPORT, com.innovation313.roshankhata.data.Access.userName, detail = name) }
                else runCatching { android.provider.DocumentsContract.deleteDocument(contentResolver, uri) }
                written
            }
            Toast.makeText(this@ProductsActivity, if (ok) R.string.products_exported else R.string.products_export_failed, Toast.LENGTH_SHORT).show()
        }
    }

    /** Import: the rows are read and counted, the owner confirms, then one transaction writes them. */
    private val pickCsv = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri: android.net.Uri? ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val (read, plan) = withContext(Dispatchers.IO) {
                runCatching {
                    // The bytes, not text: the reader tells an Excel file and one that is no list from a list (H2-09), and
                    // reads the encodings as the computer does (8 Nov review L18, 17 Nov 2026 BC-225).
                    val r = com.innovation313.roshankhata.data.ProductCsv.read(contentResolver.openInputStream(uri)!!.use { it.readBytes() })
                    r to (if (r.why != null || r.rows.isEmpty()) null else com.innovation313.roshankhata.data.ProductCsv.plan(r.rows, dao.productsOnce()))
                }.getOrNull()
            } ?: (null to null)
            if (isFinishing || isDestroyed) return@launch
            if (read == null || plan == null) {
                val why = when (read?.why) {
                    com.innovation313.roshankhata.data.CsvImport.Why.EXCEL -> R.string.import_is_excel
                    com.innovation313.roshankhata.data.CsvImport.Why.NOT_A_LIST -> R.string.import_not_a_list
                    else -> R.string.products_import_none
                }
                Toast.makeText(this@ProductsActivity, why, Toast.LENGTH_LONG).show()
                return@launch
            }
            val lines = importQuestion(read, plan)
            MaterialAlertDialogBuilder(this@ProductsActivity)
                .setTitle(R.string.products_import)
                .setMessage(lines)
                .setPositiveButton(R.string.save) { _, _ ->
                    // AppScope, and a refusal is said (22 Dec 2026, BC-1875): on the screen's scope Back cancelled the
                    // import, and a phone with no room left closed the app. One transaction: all of the file, or none.
                    AppScope.launch {
                        // Written in Who did what as an import by the DAO itself (17 Nov 2026, BC-224), as on the computer.
                        val r = runCatching { dao.importProducts(plan) }
                        withContext(Dispatchers.Main) {
                            val words = r.getOrNull()?.let { (added, updated) -> com.innovation313.roshankhata.data.Digits.string(resources, R.string.products_imported, added, updated) }
                                ?: getString(R.string.save_failed_not_saved)
                            Toast.makeText(applicationContext, words, Toast.LENGTH_LONG).show()
                            if (!isFinishing && !isDestroyed) refresh()
                        }
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    /**
     * What the file would do, before it does it (22 Dec 2026, H2-13): which columns the name and the price came from, the
     * first rows with the old price and the new one, and what was left out. Two counts alone hid a code read as the name.
     */
    private fun importQuestion(read: com.innovation313.roshankhata.data.ProductCsv.Read, plan: com.innovation313.roshankhata.data.ProductCsv.Plan): String {
        val digits = com.innovation313.roshankhata.data.Digits
        fun price(v: Double?) = v?.let { com.innovation313.roshankhata.ui.Format.money(it) }
        val rows = plan.toUpdate.map { (p, row) -> Triple(row.name, price(p.salePrice ?: p.creditPrice), price(row.salePrice ?: row.creditPrice)) } +
            plan.toAdd.map { row -> Triple(row.name, null, price(row.salePrice ?: row.creditPrice)) }
        val shown = rows.take(IMPORT_ROWS_SHOWN).map { (name, old, new) ->
            // A file with no price for a product leaves the book's own as it is.
            val figures = listOfNotNull(old, new.takeIf { it != old }).joinToString(" \u2192 ")
            com.innovation313.roshankhata.ui.Format.isolate(name) + if (figures.isEmpty()) "" else ": " + com.innovation313.roshankhata.ui.Format.ltr(figures)
        }
        return buildList {
            add(digits.string(resources, R.string.products_import_plan, plan.toAdd.size, plan.toUpdate.size))
            read.nameFrom?.let { add(getString(R.string.products_import_from, com.innovation313.roshankhata.ui.Format.isolate(it), com.innovation313.roshankhata.ui.Format.isolate(read.priceFrom ?: "\u2014"))) }
            if (shown.isNotEmpty()) add(shown.joinToString("\n"))
            if (read.unreadable > 0) add(digits.string(resources, R.string.products_import_unreadable, read.unreadable))
            if (plan.repeats > 0) add(digits.string(resources, R.string.products_import_repeats, plan.repeats))
            if (plan.barcodeClashes > 0) add(digits.string(resources, R.string.products_import_clash, plan.barcodeClashes))
        }.joinToString("\n\n")
    }

    /** An open stock count's typed figures (M88, 8 Nov 2026): [by] first, then CountDraft's snapshot. */
    private val countKeep by lazy { com.innovation313.roshankhata.ui.PrefsDraftKeep(this, "count_draft") }

    /** The product form's text while it is open (22 Dec 2026, BC-1861): its product, or 0 for a new one. */
    private val formKeep = com.innovation313.roshankhata.ui.FormDraft("product_form")

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        formKeep.save(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_products)
        com.innovation313.roshankhata.ui.FabDock.on(this, R.id.fabAddProduct, R.id.rvProducts)
        ScreenInsets.on(this)
        countKeep.clearOnFreshStart(savedInstanceState)
        if (savedInstanceState != null) countKeep.read()?.let { k ->
            window.decorView.post { if (!isFinishing && !isDestroyed) countStock(k.firstOrNull()?.ifEmpty { null }, k.drop(1)) }
        }

        formKeep.saved(savedInstanceState)?.let { sv ->
            window.decorView.post {
                if (isFinishing || isDestroyed) return@post
                if (sv.arg == 0L) addProduct(typed = sv) else openEditForm(sv.arg, sv)
            }
        }

        tvEmpty = findViewById(R.id.emptyProducts)
        tvEmptyText = findViewById(R.id.tvNoProducts)
        findViewById<android.widget.EditText>(R.id.etProductSearch).addTextChangedListener(
            object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) = show(SEARCH_PAUSE_MS)
            })
        // The price check (3 Nov 2026): a code typed by a Bluetooth scanner, then its Enter, shows that product's
        // prices and stock; anything else typed only narrows the list, as before.
        findViewById<android.widget.EditText>(R.id.etProductSearch).setOnEditorActionListener { v, actionId, event ->
            val enter = actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH ||
                actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == android.view.KeyEvent.KEYCODE_ENTER && event.action == android.view.KeyEvent.ACTION_DOWN)
            val found = if (enter) com.innovation313.roshankhata.data.ProductFind.byCode(allProducts, v.text.toString()) else null
            if (found != null) showPriceCheck(found)
            found != null
        }
        findViewById<View>(R.id.btnProductScan).apply {
            androidx.appcompat.widget.TooltipCompat.setTooltipText(this, getString(R.string.pos_scan))
            setOnClickListener { scanForPrice() }
        }
        btnLink = findViewById(R.id.btnLinkGoods)

        adapter = ProductAdapter { stock -> openCustomers(stock) }
        val rv: RecyclerView = findViewById(R.id.rvProducts)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        btnLink.setOnClickListener { confirmLink() }

        // Add product (30 Oct 2026): the one form that edits a product, opened on a blank one.
        // A helper's read-only phone cannot write, so the button is not offered there.
        val fab = findViewById<com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton>(R.id.fabAddProduct)
        fab.apply {
            if (com.innovation313.roshankhata.data.ViewerMode.isOn(this@ProductsActivity)) visibility = View.GONE
            else setOnClickListener { addProduct() }
        }
        com.innovation313.roshankhata.ui.FabRest.on(this, R.id.fabAddProduct, R.id.rvProducts)

        // The stock register an inspection asks for. It opens from here, on the
        // screen whose figures it prints, rather than from a settings list
        // where it would be looked for only after the inspector had left.
        findViewById<View>(R.id.btnInspectorReport).setOnClickListener {
            startActivity(Intent(this, InspectorReportActivity::class.java))
        }

        // The other half of what an inspection asks for: what came in and went
        // out over a period, not just what is on the shelf today.
        findViewById<View>(R.id.btnRegisterReport).setOnClickListener {
            startActivity(Intent(this, RegisterReportActivity::class.java))
        }
        // The shop's selling prices as pictures for WhatsApp. Read-only, so it
        // opens on the helper's phone as well; every trade has prices to send.
        findViewById<View>(R.id.btnRateList).setOnClickListener {
            startActivity(Intent(this, RateListActivity::class.java))
        }
        // The list as a spreadsheet and back (POS Phase 2).
        findViewById<View>(R.id.btnProductsMore).setOnClickListener { v ->
            android.widget.PopupMenu(this, v).apply {
                menu.add(0, 1, 0, R.string.products_export)
                menu.add(0, 2, 1, R.string.products_import)
                menu.add(0, 3, 2, R.string.stock_count_title)
                menu.add(0, 4, 3, R.string.stock_valuation)
                menu.add(0, 5, 4, R.string.stock_adjust)
                menu.add(0, 6, 5, R.string.po_title)
                setOnMenuItemClickListener { item ->
                    val perm = when (item.itemId) {
                        1 -> com.innovation313.roshankhata.data.Access.Permission.EXPORT
                        3, 5 -> com.innovation313.roshankhata.data.Access.Permission.STOCK_ADJUST
                        // What the shelf cost the shop is a report (22 Dec 2026, BC-1872): a cashier needs a PIN, as for the
                        // purchase rates.
                        4 -> com.innovation313.roshankhata.data.Access.Permission.REPORTS
                        6 -> null
                        else -> com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT
                    }
                    // What a cashier may not do alone waits for a manager's PIN, as the counter's other
                    // actions do (23 Oct 2026, the review: it was refused with a toast).
                    if (perm == null || com.innovation313.roshankhata.data.Access.can(perm)) productsAction(item.itemId, null)
                    else com.innovation313.roshankhata.ui.AccessUi.allowed(this@ProductsActivity, dao, perm, com.innovation313.roshankhata.ui.AccessUi.what(this@ProductsActivity, perm)) { by ->
                        productsAction(item.itemId, by)
                    }
                    true
                }
            }.show()
        }
        // The stock register and the sales & purchase register are every shop's (31 Oct 2026, the owner: the
        // app is for all shops). They were hidden outside agri and medical since 4 Oct; what an inspector
        // reads (label columns, checklist, his signature) now prints only on those trades' sheets (RegisterStyle).
        // The list itself is read by onResume, which follows (22 Dec 2026: it was read twice at every opening).
    }

    /**
     * Recomputed on every return to this screen.
     *
     * A sale entered in the ledger changes what is on the shelf, and coming
     * back to a figure that has not noticed is how an owner stops trusting the
     * screen. Not a Flow: three separate sums married in Kotlin is a snapshot,
     * and the cost of taking it again is a few queries.
     */
    override fun onResume() {
        super.onResume()
        refresh()
    }

    /** One of the more menu's actions; [by] is who gave their PIN for it (null: the user's own right). */
    private fun productsAction(id: Int, by: String?) {
        when (id) {
            1 -> {
                exportName = "RoshanKhata_Products_" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ENGLISH).format(java.util.Date()) + ".csv"
                saveCsv.launch(exportName)
            }
            2 -> pickCsv.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values", "application/octet-stream", "*/*"))
            3 -> countStock(by)
            4 -> showValuation()
            5 -> adjustStock(by)
            6 -> startActivity(Intent(this, OrdersActivity::class.java))
        }
    }

    /** A stock count (POS Phase 6): the shared form in a dialog; only the differences are written. */
    private fun countStock(allowedBy: String?, resume: List<String>? = null) {
        lifecycleScope.launch {
            // A book that cannot be read is said, with Try again (23 Dec 2026, BC-3150).
            val draft = com.innovation313.roshankhata.ui.ReadFailed.read(this@ProductsActivity, retry = { countStock(allowedBy, resume) }) {
                withContext(Dispatchers.Default) { com.innovation313.roshankhata.screens.CountDraft.open(dao) }
            } ?: return@launch
            resume?.let { draft.restore(it) }
            val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val words = com.innovation313.roshankhata.data.AndroidWords(this@ProductsActivity)
            val view = androidx.compose.ui.platform.ComposeView(this@ProductsActivity)
            val dialog = MaterialAlertDialogBuilder(this@ProductsActivity).setTitle(R.string.stock_count_title).setView(view).create()
            // Asked before the shelves counted so far are thrown away (23 Dec 2026, BC-3423): Cancel, Back or a tap beside it.
            var leave: () -> Unit = { dialog.dismiss() }
            // Kept as it is typed; a rotation is not the end of the count, Save or a Discard is.
            dialog.setOnDismissListener { if (!isChangingConfigurations) countKeep.write(null) }
            view.setContent {
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    androidx.compose.runtime.snapshotFlow { draft.snapshot() }.collect { countKeep.write(listOf(allowedBy.orEmpty()) + it) }
                }
                // What the till sells while the shelves are counted (BC-3422).
                androidx.compose.runtime.LaunchedEffect(Unit) { draft.follow(dao) }
                com.innovation313.roshankhata.screens.RoshanTheme(dark = dark, phone = true) {
                    com.innovation313.roshankhata.words.ProvideWords(words) {
                        com.innovation313.roshankhata.screens.StockCountForm(draft, onCancel = { leave() }, onSave = save@{
                            // One count a tap (22 Dec 2026, RK-213): the form's Save is shut until this one is through.
                            if (draft.saving) return@save
                            draft.saving = true
                            // AppScope, and a failed count says so and keeps the form (8 Nov 2026 review, L148/L149: it said "0 saved").
                            val counts = draft.counts()
                            val movedThen = draft.movedThen()
                            val countNote = draft.note.trim().ifBlank { null }
                            com.innovation313.roshankhata.data.AppScope.launch {
                                val r = withContext(Dispatchers.IO) { runCatching { dao.recordCount(counts, countNote, allowedBy = allowedBy, movedThen = movedThen) } }
                                withContext(Dispatchers.Main) {
                                    draft.saving = false
                                    r.fold({ n ->
                                        Toast.makeText(applicationContext, com.innovation313.roshankhata.data.Digits.quantity(resources, R.plurals.stock_count_saved, n, n), Toast.LENGTH_LONG).show()
                                        // The window may have gone with a turned phone: a count that is saved is never then called "not saved" (BC-3363).
                                        runCatching { dialog.dismiss() }; if (!isFinishing && !isDestroyed) refresh()
                                    }, { Toast.makeText(applicationContext, R.string.save_failed_not_saved, Toast.LENGTH_LONG).show() })
                                }
                            }
                        })
                    }
                }
            }
            dialog.show()
            val opened = com.innovation313.roshankhata.screens.CountDraft(emptyList()).snapshot()
            leave = com.innovation313.roshankhata.ui.FormGuard.guard(this@ProductsActivity, dialog, typed = { !draft.saving && draft.snapshot() != opened })
            // Root cause of "the keyboard never opens" (8 Nov 2026): AlertController sets FLAG_ALT_FOCUSABLE_IM unless the
            // view already holds a text box, and a ComposeView holds none until it has composed. Cleared here.
            com.innovation313.roshankhata.ui.FormFocus.allowKeyboard(dialog)
            // And no Autofill bubble over the search, counted and note boxes.
            com.innovation313.roshankhata.ui.FormFocus.noAutofill(view)
        }
    }

    /** One correction to the shelf (POS Phase 6): the product first, found by typing part of it (22 Dec 2026: a plain list of every product). */
    private fun adjustStock(allowedBy: String?) {
        lifecycleScope.launch {
            val products = com.innovation313.roshankhata.ui.ReadFailed.read(this@ProductsActivity, retry = { adjustStock(allowedBy) }) {
                withContext(Dispatchers.Default) { com.innovation313.roshankhata.data.NameOrder.sortedBy(dao.productsOnce()) { it.name } }
            } ?: return@launch
            if (products.isEmpty()) { Toast.makeText(this@ProductsActivity, R.string.no_products, Toast.LENGTH_LONG).show(); return@launch }
            if (isFinishing || isDestroyed) return@launch
            val box = com.innovation313.roshankhata.ui.FormBox.style(android.widget.EditText(this@ProductsActivity)).apply {
                hint = getString(R.string.products_search_hint)
                isSingleLine = true
                imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            }
            var shown = products
            val names = android.widget.ArrayAdapter(this@ProductsActivity, android.R.layout.simple_list_item_1, products.map { it.name }.toMutableList())
            val list = android.widget.ListView(this@ProductsActivity).apply { adapter = names }
            val render = com.innovation313.roshankhata.ui.LatestRender(lifecycleScope)
            box.addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(s: android.text.Editable?) {
                    val q = s?.toString().orEmpty()
                    render.show(SEARCH_PAUSE_MS, compute = {
                        products.filter { com.innovation313.roshankhata.data.ProductFind.matches(it.name, it.technicalName, it.barcode, it.note, q, it.otherNames) }
                    }) { found ->
                        shown = found
                        names.clear()
                        names.addAll(found.map { it.name })
                    }
                }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
            val column = com.innovation313.roshankhata.ui.FormBox.column(this@ProductsActivity, box)
            column.addView(list, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, (resources.displayMetrics.heightPixels * 0.5).toInt()))
            val dialog = MaterialAlertDialogBuilder(this@ProductsActivity)
                .setTitle(R.string.stock_adjust)
                .setView(column)
                .setNegativeButton(R.string.cancel, null)
                .setOnDismissListener { render.cancel() }
                .show()
            list.setOnItemClickListener { _, _, i, _ ->
                val p = shown.getOrNull(i) ?: return@setOnItemClickListener
                dialog.dismiss()
                adjustForm(p, allowedBy)
            }
        }
    }

    /**
     * How much, why, and a note. Damaged, expired and stolen goods always leave the shelf, whatever sign is typed (22 Dec
     * 2026, BC-1876: 5 broken bottles typed as "5" were ADDED); only Other keeps the sign. The line under the box says
     * what the shelf goes from and to before Save, and the form closes only once it is written.
     */
    private fun adjustForm(p: com.innovation313.roshankhata.data.Product, allowedBy: String?) {
        val qty = com.innovation313.roshankhata.ui.FormBox.style(android.widget.EditText(this)).apply { hint = getString(R.string.adjust_qty_hint); inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED }
        val reasons = listOf(com.innovation313.roshankhata.data.AdjustReason.DAMAGE, com.innovation313.roshankhata.data.AdjustReason.EXPIRED, com.innovation313.roshankhata.data.AdjustReason.THEFT, com.innovation313.roshankhata.data.AdjustReason.OTHER)
        val labels = listOf(R.string.adjust_reason_damage, R.string.adjust_reason_expired, R.string.adjust_reason_theft, R.string.adjust_reason_other).map { getString(it) }
        val reason = android.widget.Spinner(this).apply {
            adapter = android.widget.ArrayAdapter(this@ProductsActivity, android.R.layout.simple_spinner_dropdown_item, labels)
            contentDescription = getString(R.string.adjust_reason)
            minimumHeight = (48 * resources.displayMetrics.density).toInt()
        }
        val note = com.innovation313.roshankhata.ui.FormBox.style(android.widget.EditText(this)).apply {
            hint = getString(R.string.note_optional)
            filters = arrayOf(android.text.InputFilter.LengthFilter(300))
        }
        val preview = TextView(this).apply {
            textSize = 14f
            setTextColor(getColor(R.color.ink))
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        // These three only take goods off, so a slip in one is put right with Other (22 Dec 2026).
        val undo = TextView(this).apply {
            setText(R.string.adjust_undo_hint)
            textSize = 12f
            setTextColor(getColor(R.color.text_muted))
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        val before = allStock.firstOrNull { it.productId == p.id }
        /** What the shelf changes by, signed by the reason; 0 when nothing readable is typed. */
        fun change(): Double = com.innovation313.roshankhata.data.StockAdjust.signed(
            reasons[reason.selectedItemPosition.coerceIn(reasons.indices)],
            com.innovation313.roshankhata.ui.Calc.evalPad(qty.text.toString()) ?: 0.0
        )
        fun showPreview() {
            undo.visibility = if (reasons[reason.selectedItemPosition.coerceIn(reasons.indices)] == com.innovation313.roshankhata.data.AdjustReason.OTHER) View.GONE else View.VISIBLE
            val held = before?.onHand
            val by = change()
            // No figure on hand (two units that cannot be subtracted): nothing to go from.
            preview.visibility = if (held == null || by == 0.0) View.GONE else View.VISIBLE
            if (held != null) preview.text = getString(
                R.string.adjust_preview,
                com.innovation313.roshankhata.ui.Format.ltr(com.innovation313.roshankhata.ui.Format.qty(held, before?.unit)),
                com.innovation313.roshankhata.ui.Format.ltr(com.innovation313.roshankhata.ui.Format.qty(held + by, before?.unit))
            )
        }
        qty.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) = showPreview()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        reason.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) = showPreview()
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        showPreview()
        val form = MaterialAlertDialogBuilder(this)
            .setTitle(p.name)
            .setView(com.innovation313.roshankhata.ui.FormBox.column(this, qty, preview, reason, undo, note))
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .show()
        com.innovation313.roshankhata.ui.KeyboardFollow.dialog(form)
        com.innovation313.roshankhata.ui.FormFocus.focusFirstEmpty(listOf(qty), true, form.window)
        com.innovation313.roshankhata.ui.FormGuard.guard(this, form, typed = { qty.text.isNotBlank() || note.text.isNotBlank() })
        // On AppScope, so a rotation right after Save cannot cancel the write, and a refusal is said, not
        // swallowed (8 Nov 2026 review, L148/L149); the form stays with what was typed when it is not written.
        com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form) { commit ->
            val by = change()
            if (by == 0.0) {
                qty.error = getString(R.string.qty_not_zero)
                qty.requestFocus()
                return@onSaveWrite
            }
            val reasonPicked = reasons[reason.selectedItemPosition.coerceIn(reasons.indices)]
            val noteText = note.text.toString().trim().ifBlank { null }
            commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ dao.adjustStock(p.id, by, reasonPicked, noteText, allowedBy = allowedBy) }) {
                if (!isFinishing && !isDestroyed) refresh()
            })
        }
    }

    /** What the shelf is worth: cost price, else the last purchase rate; nothing guessed. */
    private fun showValuation() {
        lifecycleScope.launch {
            val v = com.innovation313.roshankhata.ui.ReadFailed.read(this@ProductsActivity, retry = { showValuation() }) {
                withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.Valuation.compute(dao) }
            } ?: return@launch
            if (isFinishing || isDestroyed) return@launch
            val priced = v.rows.filter { it.value != null }.sortedByDescending { it.value }
            val head = com.innovation313.roshankhata.data.Digits.string(resources, R.string.stock_valuation_known, v.known, v.rows.size)
            // The total is all of them, so a list cut short says so and gives the rest (22 Dec 2026, H5-14).
            fun text(n: Int): String = head + "\n\n" + priced.take(n).joinToString("\n") {
                it.name + ": " + com.innovation313.roshankhata.ui.Calc.trim(it.onHand ?: 0.0) + (com.innovation313.roshankhata.data.UnitWords.label(it.unit).let { u -> if (u.isEmpty()) "" else " $u" }) + " × " + com.innovation313.roshankhata.ui.Format.money(it.cost ?: 0.0) + " = " + com.innovation313.roshankhata.ui.Format.money(it.value ?: 0.0)
            } + if (n < priced.size) "\n\n" + com.innovation313.roshankhata.data.Digits.string(resources, R.string.showing_some, n, priced.size) else ""
            var showing = VALUE_ROWS_SHOWN
            val dialog = MaterialAlertDialogBuilder(this@ProductsActivity)
                .setTitle(getString(R.string.stock_valuation) dot com.innovation313.roshankhata.ui.Format.money(v.total))
                .setMessage(text(showing))
                .setPositiveButton(R.string.close, null)
                .apply { if (priced.size > showing) setNeutralButton(R.string.show_more, null) }
                .show()
            // Wired after show(), so the list grows where it stands instead of closing.
            dialog.getButton(android.content.DialogInterface.BUTTON_NEUTRAL)?.setOnClickListener { more ->
                showing += VALUE_ROWS_MORE
                dialog.setMessage(text(showing))
                if (showing >= priced.size) more.visibility = View.GONE
            }
        }
    }

    /** The one reading of the list: a newer one takes the older one's place, so its answer cannot land last. */
    private var reading: kotlinx.coroutines.Job? = null

    private fun refresh() {
        reading?.cancel()
        reading = lifecycleScope.launch {
            // Read and put in order off the main thread (23 Dec 2026, BC-3157).
            val (stock, products) = com.innovation313.roshankhata.ui.ReadFailed.read(this@ProductsActivity, retry = { refresh() }) {
                withContext(Dispatchers.Default) { com.innovation313.roshankhata.data.NameOrder.sortedBy(Stock.listed(dao)) { it.name } to dao.productsOnce() }
            } ?: return@launch
            technicalById = products.mapNotNull { p -> p.technicalName?.takeIf { it.isNotBlank() }?.let { p.id to it } }.toMap()
            barcodeById = products.mapNotNull { p -> p.barcode?.trim()?.takeIf { it.isNotEmpty() }?.let { p.id to it } }.toMap()
            noteById = products.mapNotNull { p -> p.note?.trim()?.takeIf { it.isNotEmpty() }?.let { p.id to it } }.toMap()
            otherNamesById = products.mapNotNull { p -> p.otherNames?.takeIf { it.isNotBlank() }?.let { p.id to it } }.toMap()
            lowById = products.mapNotNull { p -> p.lowStockLevel?.let { p.id to it } }.toMap()
            allProducts = products

            allStock = stock
            show()
        }
    }

    /**
     * The list as the search box narrows it, and the figures above it. The
     * figures always count the whole shop, not the search (13 Oct). "Out of
     * stock" counts only products whose bought and sold sides count in the
     * same unit: one that cannot be subtracted is not called empty.
     */
    private val searching by lazy { com.innovation313.roshankhata.ui.LatestRender(lifecycleScope) }

    private fun show(pause: Long = 0L) {
        val q = findViewById<android.widget.EditText>(R.id.etProductSearch).text.toString().trim()
        // Every product is folded for the search: off the main thread, the newest typing only (23 Dec 2026, BC-3157).
        val stock = allStock
        val technical = technicalById
        val codes = barcodeById
        val notes = noteById
        val others = otherNamesById
        searching.show(pause, compute = {
            // By name, technical name, barcode (whole, or four of its digits) or note: one rule with the computer's page.
            if (q.isEmpty()) stock
            else stock.filter {
                com.innovation313.roshankhata.data.ProductFind.matches(it.name, technical[it.productId], codes[it.productId], notes[it.productId], q, others[it.productId])
            }
        }) { draw(it) }
    }

    private fun draw(shown: List<Stock.ProductStock>) {
        adapter.submitList(shown.map { ProductAdapter.Row(it, noteById[it.productId], lowById[it.productId]) })
        tvEmptyText.setText(if (allStock.isEmpty()) R.string.no_products else R.string.products_no_match)
        tvEmpty.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        com.innovation313.roshankhata.ui.HudhudGuest.empty(this, findViewById(R.id.emptyProducts), findViewById(R.id.emptyProductsIcon), allStock.isEmpty())
        val figures = com.innovation313.roshankhata.data.Digits.FIGURES
        findViewById<TextView>(R.id.tvStatProducts).text = "%,d".format(figures, allStock.size)
        findViewById<TextView>(R.id.tvStatOut).text =
            "%,d".format(figures, allStock.count { !it.isUntouched && (it.onHand ?: 1.0) <= 0.0 })
    }

    private fun openCustomers(stock: Stock.ProductStock) {
        // Two things an owner wants from a product, so ask which rather than
        // guessing: who bought it, or what it actually is. Same shape as the
        // invoice list's own tap.
        ChoiceSheet.show(
            this, stock.name,
            listOf(
                ChoiceSheet.buyers(getString(R.string.product_who_bought)),
                ChoiceSheet.edit(getString(R.string.product_edit_details))
            )
        ) { which ->
            when (which) {
                0 -> openProductCustomers(stock)
                1 -> openEditForm(stock.productId)
            }
        }
    }

    /** The camera as a scanner for the price check (3 Nov 2026): a known code shows its product; an unknown one says so. */
    private fun scanForPrice() {
        val options = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_ALL_FORMATS)
            .enableAutoZoom()
            .build()
        com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(this, options).startScan()
            .addOnSuccessListener { barcode ->
                val code = barcode.rawValue?.trim().orEmpty()
                if (code.isEmpty() || isFinishing || isDestroyed) return@addOnSuccessListener
                val found = com.innovation313.roshankhata.data.ProductFind.byCode(allProducts, code)
                if (found != null) { showPriceCheck(found); return@addOnSuccessListener }
                // Nobody carries it: said with the code, and on a phone that may add products, a new one can start from it.
                val ask = MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.pos_barcode_unknown)
                    .setMessage(com.innovation313.roshankhata.ui.Format.ltr(code))
                    .setNegativeButton(R.string.close, null)
                if (!com.innovation313.roshankhata.data.ViewerMode.isOn(this)) ask.setPositiveButton(R.string.product_add) { _, _ -> addProduct(barcode = code) }
                ask.show()
            }
            .addOnFailureListener { if (!isFinishing && !isDestroyed) Toast.makeText(this, R.string.qr_scan_failed, Toast.LENGTH_SHORT).show() }
    }

    /** A product's prices, stock and place with nothing put on a ticket ([com.innovation313.roshankhata.ui.PriceCheckSheet]). */
    private fun showPriceCheck(product: com.innovation313.roshankhata.data.Product) {
        if (isFinishing || isDestroyed) return
        val stock = allStock.firstOrNull { it.productId == product.id }
        // Every product has its line in the stock figures (an untouched one too); this only stands in should one be missing.
        val fallback = stock ?: Stock.ProductStock(product.id, product.name, 0.0, 0.0, 0.0, null, null)
        com.innovation313.roshankhata.ui.PriceCheckSheet.show(
            this, product, stock,
            onBuyers = { openProductCustomers(fallback) },
            onEdit = if (com.innovation313.roshankhata.data.ViewerMode.isOn(this)) null else ({ openEditForm(product.id) })
        )
    }

    private fun openProductCustomers(stock: Stock.ProductStock) {
        startActivity(
            Intent(this, ProductCustomersActivity::class.java)
                .putExtra(ProductCustomersActivity.EXTRA_PRODUCT_ID, stock.productId)
                .putExtra(ProductCustomersActivity.EXTRA_PRODUCT_NAME, stock.name)
        )
    }

    /**
     * The first way to correct a product since the app shipped.
     *
     * The form itself lives in [ProductDetailsDialog] because the bill screen
     * opens the same one — an owner holding the label while writing a bill is
     * the best moment to answer these questions, and two forms asking them
     * would eventually ask them differently.
     */
    private fun openEditForm(id: Long, typed: com.innovation313.roshankhata.ui.FormDraft.Saved? = null) = ProductDetailsDialog.edit(this, dao, typed) { by ->
        lifecycleScope.launch {
            val product = dao.productById(id) ?: return@launch
            if (isFinishing || isDestroyed) return@launch
            ProductDetailsDialog.show(
                activity = this@ProductsActivity,
                product = product,
                dao = dao,
                // The row shows the name and the stock figure, both of which a
                // save can change.
                onSaved = { refresh() },
                keep = formKeep,
                typedBefore = typed,
                allowedBy = by
            )
        }
    }

    /**
     * A product the owner makes himself: the same form as an edit, on an empty product, so
     * both ask the same questions. The search box's words start the name, since "no match"
     * is the moment an owner reaches for Add. The list is read again once it is saved.
     */
    private fun addProduct(barcode: String? = null, typed: com.innovation313.roshankhata.ui.FormDraft.Saved? = null) = ProductDetailsDialog.edit(this, dao, typed) { by ->
        // A cashier needs a manager's or the owner's PIN, as on the computer (H4-26, the owner's yes 22 Dec 2026), and it
        // opens the new product's prices too (BC-2560); a form put back after a rotation keeps the name it was let in with.
        // A code scanned for a price that no product carries starts a new product with it, its name left to type.
        val named = if (barcode != null) "" else findViewById<android.widget.EditText>(R.id.etProductSearch).text.toString().trim()
        val blank = com.innovation313.roshankhata.data.Product(
            name = named,
            nameKey = com.innovation313.roshankhata.data.ProductName.key(named),
            normalisedName = com.innovation313.roshankhata.data.ProductName.normalised(named),
            barcode = barcode
        )
        ProductDetailsDialog.show(activity = this, product = blank, dao = dao, onSaved = {
            findViewById<android.widget.EditText>(R.id.etProductSearch).text.clear()
            refresh()
        }, keep = formKeep, typedBefore = typed, allowedBy = by)
    }

    /**
     * The tying, and an honest account of it before it runs.
     *
     * The dialog says what will be changed and, more importantly, what will
     * not: the names the owner typed are read and never written. This is the
     * one action on this screen that touches existing rows, so it asks first
     * and describes itself in full rather than in a word.
     */
    private fun confirmLink() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.link_goods)
            .setMessage(R.string.link_goods_explain)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.link_goods_go) { _, _ ->
                // EDIT_BOOK (D8, 25 Nov 2026): a cashier needs a manager's or the owner's PIN; the DAO checks it again.
                val perm = com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK
                com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, perm, com.innovation313.roshankhata.ui.AccessUi.what(this, perm)) { by -> runLink(by) }
            }
            .show()
    }

    /**
     * Runs on [AppScope] — see AppScope's own comment.
     *
     * This one is a sweep across the entire book rather than a single row,
     * and the owner is told a count when it finishes. Tied to this screen it
     * could be cut off halfway by leaving, and because it is one @Transaction
     * the result would be that NOTHING was tied while the owner had every
     * reason to believe it had run — the worst of both, since they would not
     * think to try again.
     *
     * All three UI outcomes hop back to the main thread and check the screen
     * is still there. The tying happens regardless; only the telling depends
     * on someone being present to be told.
     */
    private fun runLink(allowedBy: String?) {
        btnLink.isEnabled = false
        AppScope.launch {
            val linked = try {
                dao.linkGoodsToProducts(allowedBy)
            } catch (e: Exception) {
                // Nothing partial can have happened — the whole thing is one
                // transaction. Say it plainly rather than leaving the owner
                // wondering what state their book is in.
                withContext(Dispatchers.Main) {
                    if (!isFinishing && !isDestroyed) {
                        btnLink.isEnabled = true
                        Toast.makeText(
                            this@ProductsActivity,
                            R.string.link_goods_failed,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                return@launch
            }

            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) {
                    btnLink.isEnabled = true
                    Toast.makeText(
                        this@ProductsActivity,
                        if (linked == 0) getString(R.string.link_goods_none)
                        else Digits.quantity(resources, R.plurals.link_goods_done, linked, linked),
                        Toast.LENGTH_LONG
                    ).show()
                    refresh()
                }
            }
        }
    }

    private companion object {
        /** How long typing rests before the product list of Adjust stock is searched again: the counter's own pause. */
        const val SEARCH_PAUSE_MS = 180L
        /** Rows of a product file shown in the question before it is imported. */
        const val IMPORT_ROWS_SHOWN = 6
        /** Stock value: products listed at first, and how many more a tap adds. */
        const val VALUE_ROWS_SHOWN = 40
        const val VALUE_ROWS_MORE = 200
    }
}
