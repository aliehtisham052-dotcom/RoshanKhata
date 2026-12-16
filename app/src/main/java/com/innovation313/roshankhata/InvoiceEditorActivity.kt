package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.ui.BrandDatePickerDialog
import com.innovation313.roshankhata.data.UnitWords
import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.DocActions
import com.innovation313.roshankhata.data.DocKind
import com.innovation313.roshankhata.data.DocRefused
import com.innovation313.roshankhata.data.WordIds
import com.innovation313.roshankhata.data.EntryInvoice
import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceFeatureSettings
import com.innovation313.roshankhata.data.InvoiceItem
import com.innovation313.roshankhata.data.discountLabel
import com.innovation313.roshankhata.data.totals
import com.innovation313.roshankhata.data.InvoiceNumber
import com.innovation313.roshankhata.data.lineTotal
import com.innovation313.roshankhata.data.InvoicePdfExport
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.ui.SmartSuggest
import com.innovation313.roshankhata.ui.attach
import com.innovation313.roshankhata.ui.asSuggestions
import com.innovation313.roshankhata.ui.withStarters
import com.innovation313.roshankhata.ui.TemplatePagerAdapter
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.BillScanFlow
import com.innovation313.roshankhata.data.BillPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.quantity

/**
 * Making an invoice as a three-step walkthrough, in the owner's own order:
 * customer, then items, then the design.
 *
 * Asked for repeatedly and explicitly — the earlier single long form put the
 * design choice at the top, which is the opposite of how the owner works and
 * of how the app's own onboarding walkthrough already behaves. Each step
 * shows only what belongs to it, and Next will not move on until that step
 * actually has what it needs.
 *
 * The preview appears on the design step, where it is the thing being
 * decided — not above a form it merely duplicates.
 *
 * See the class doc on [Invoice]: nothing here reads or writes a balance.
 */
class InvoiceEditorActivity : BaseActivity() {

    companion object {
        /** Present only when editing a saved invoice; absent means creating a new one. */
        const val EXTRA_INVOICE_ID = "invoice_id"
        /** A khata sale ("I gave") to start a NEW invoice from; see [EntryInvoice]. */
        const val EXTRA_FROM_ENTRY_ID = "from_entry_id"
        /** Which document a NEW one is (schema 40, one of [DocKind.saved]); absent means the invoice. */
        const val EXTRA_KIND = "doc_kind"
        /** A customer's order message pasted from WhatsApp (3 Nov 2026): the new document's lines are read from it. */
        const val EXTRA_PASTED_ORDER = "pasted_order"
        private const val STATE_SCAN_CAMERA_PATH = "scan_camera_path"
        private const val STATE_DRAFT = "invoice_draft"
    }

    // ---------- Scan bill (1 Oct) ----------
    //
    // A printed bill's lines (BillScanFlow — the same reader as a supplier's
    // bill), checked by the owner, become rows here at the bill's rates, all
    // still editable. An invoice keeps no photo, so the picture's private
    // copy is deleted as soon as its lines are taken.
    private val scanFlow = BillScanFlow(
        activity = this,
        onPhoto = { uri, temp -> readScannedRows(uri, temp) },
        onNothing = {}
    )

    private fun readScannedRows(photo: android.net.Uri, temp: java.io.File?) {
        lifecycleScope.launch {
            val known = runCatching { dao.productsOnce().map { it.name } }.getOrDefault(emptyList())
            when (val outcome = BillScanFlow.read(this@InvoiceEditorActivity, photo, temp, known, emptyList())) {
                is BillScanFlow.Outcome.Found -> BillScanFlow.review(
                    activity = this@InvoiceEditorActivity,
                    bill = outcome.bill,
                    keptPhoto = outcome.keptPhoto,
                    showSupplier = false,
                    onUse = { kept ->
                        BillPhoto.delete(outcome.keptPhoto)
                        addScannedRows(kept)
                    },
                    onCancel = {}
                )
                else -> BillScanFlow.showProblem(this@InvoiceEditorActivity, outcome) {}
            }
        }
    }

    /** The kept lines as rows; a row left completely blank makes way for them. */
    private fun addScannedRows(kept: List<com.innovation313.roshankhata.data.ScannedItem>) {
        if (kept.isEmpty()) return
        val blank = rows.filter { r ->
            listOf(r.name, r.qty, r.unit, r.rate).all { it.text.isNullOrBlank() }
        }
        kept.forEach { item ->
            addRow(InvoiceItem(invoiceId = 0, itemName = item.name, quantity = item.quantity, unit = item.unit, rate = item.rate))
        }
        blank.forEach { r ->
            itemRows.removeView(r.view)
            rows.remove(r)
        }
        renumberRows()
        refreshTotals()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        scanFlow.saveState(outState, STATE_SCAN_CAMERA_PATH)
        // The draft itself (M87, 8 Nov 2026): a rotation, dark mode or a killed process restarted a new invoice blank
        // and an edited one from its saved row. Everything typed and chosen goes in as one small JSON text.
        runCatching { if (::itemRows.isInitialized) outState.putString(STATE_DRAFT, draftJson()) }
    }

    /** The screen as typed, text for text (so "12." or "1+2" in a box comes back as typed). */
    private fun draftJson(): String {
        val o = org.json.JSONObject()
        o.put("customer", etCustomer.text.toString()).put("phone", etPhone.text.toString())
            .put("number", etInvoiceNumber.text.toString()).put("date", invoiceDate).put("step", step)
        dueDate?.let { o.put("due", it) }
        discountPercent?.let { o.put("dp", it) }
        discountAmount?.let { o.put("da", it) }
        taxPercent?.let { o.put("tax", it) }
        note?.let { o.put("note", it) }
        chargeLabel?.let { o.put("cl", it) }
        chargeAmount?.let { o.put("ca", it) }
        receivedAmount?.let { o.put("rec", it) }
        sourceEntryId?.let { o.put("src", it) }
        if (::vpTemplates.isInitialized && templatePagerAdapter.itemCount > 0) o.put("tpl", templateIds.getOrNull(vpTemplates.currentItem) ?: 1)
        else pendingTemplateId?.let { o.put("tpl", it) }
        val arr = org.json.JSONArray()
        rows.forEach { r ->
            arr.put(org.json.JSONArray().put(r.name.text.toString()).put(r.qty.text.toString()).put(r.unit.text.toString()).put(r.rate.text.toString()))
        }
        return o.put("rows", arr).toString()
    }

    /** Puts a saved draft over whatever the screen loaded (a new blank row, or the saved invoice being edited). */
    private fun restoreDraft(json: String) {
        val o = runCatching { org.json.JSONObject(json) }.getOrNull() ?: return
        etCustomer.setText(o.optString("customer"))
        etPhone.setText(o.optString("phone"))
        etInvoiceNumber.setText(o.optString("number"))
        invoiceDate = o.optLong("date", invoiceDate)
        btnDate.text = getString(R.string.invoice_date_set, Format.dateOnly(invoiceDate))
        dueDate = if (o.has("due")) o.getLong("due") else null
        dueDate?.let {
            btnDue.text = getString(R.string.due_date_set, Format.dateOnly(it))
            btnDue.setTextColor(ContextCompat.getColor(this, R.color.ink))
        }
        discountPercent = if (o.has("dp")) o.getDouble("dp") else null
        discountAmount = if (o.has("da")) o.getDouble("da") else null
        taxPercent = if (o.has("tax")) o.getDouble("tax") else null
        note = if (o.has("note")) o.getString("note") else null
        chargeLabel = if (o.has("cl")) o.getString("cl") else null
        chargeAmount = if (o.has("ca")) o.getDouble("ca") else null
        receivedAmount = if (o.has("rec")) o.getDouble("rec") else null
        if (o.has("src")) sourceEntryId = o.getLong("src")
        if (o.has("tpl")) pendingTemplateId = o.getInt("tpl")
        val saved = o.optJSONArray("rows")
        if (saved != null && saved.length() > 0) {
            itemRows.removeAllViews()
            rows.clear()
            for (i in 0 until saved.length()) {
                val t = saved.getJSONArray(i)
                addRow()
                rows.last().let { r ->
                    r.name.setText(t.optString(0), false); r.qty.setText(t.optString(1))
                    r.unit.setText(t.optString(2)); r.rate.setText(t.optString(3))
                }
            }
            renumberRows()
        }
        refreshTotals()
        showStep(o.optInt("step", 1).coerceIn(1, 3))
    }

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    /** Null while creating a new invoice; set once an existing one has been loaded for editing. */
    private var editingInvoiceId: Long? = null

    /**
     * The saved row being edited, whole: the draft is a copy of it, so its kind, status, source, uid and
     * createdAt pass through untouched (the DAO keeps them too — lesson 35: a fresh Invoice renamed the uid).
     */
    private var loaded: Invoice? = null

    /**
     * Which document this is (schema 40): the loaded row's kind, else the one Add asked for, else the
     * invoice. Decides the title, the number series shown as the hint, and — for a delivery challan —
     * that no rate, discount, tax or received box is shown at all (DocKind.showsPrices: prices are the
     * invoice's, a challan says only what went out).
     */
    private var kind: String = DocKind.INVOICE
    private val prices: Boolean get() = DocKind.showsPrices(kind)

    /**
     * Set only when editing a saved invoice, and only until the first
     * render — the ViewPager2 has no slides at all until renderAllPreviews()
     * populates the adapter, so setCurrentItem() called any earlier has
     * nothing to select. Applied once real slides exist, then cleared, so
     * a later re-render (returning from Business Settings) does not keep
     * resetting a page the owner has since swiped away from.
     */
    private var pendingTemplateId: Int? = null

    private lateinit var tvStep: TextView
    private lateinit var stepBars: List<View>
    private lateinit var itemsTotalBar: View
    private lateinit var tvItemsCount: TextView
    private lateinit var tvItemsTotal: TextView
    private lateinit var stepCustomer: View
    private lateinit var stepItems: View
    private lateinit var stepDesign: View
    private lateinit var btnBack: MaterialButton
    private lateinit var btnNext: MaterialButton

    private lateinit var etCustomer: AutoCompleteTextView
    private lateinit var etPhone: EditText
    private lateinit var btnDate: MaterialButton
    private lateinit var btnDue: MaterialButton
    private lateinit var etInvoiceNumber: EditText
    private lateinit var itemRows: LinearLayout
    // Everything below lives in the "More options" dialog rather than a
    // permanent view, so these are plain state — set when the dialog is
    // saved, read back in to pre-fill it next time it opens.
    private var discountPercent: Double? = null
    /** A discount in money; when set it is the discount and the percent is not used (v31). */
    private var discountAmount: Double? = null
    private var taxPercent: Double? = null
    private var note: String? = null

    /** The khata sale this invoice came from (v22); kept through edits. */
    private var sourceEntryId: Long? = null
    private var chargeLabel: String? = null
    private var chargeAmount: Double? = null
    private var receivedAmount: Double? = null
    private lateinit var vpTemplates: ViewPager2
    private lateinit var tvTemplateCaption: TextView
    private lateinit var templateDots: LinearLayout
    private lateinit var tvSwipeHint: TextView
    private lateinit var pbLoading: ProgressBar
    private val templatePagerAdapter = TemplatePagerAdapter()

    /**
     * Every template offered, in the order slides appear — the one list a
     * new template gets added to. Names are the exact strings already used
     * elsewhere for these two designs, so the caption under the carousel
     * says the same thing the share-time picker always has.
     */
    private val templateIds = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)
    private val templateNameRes = listOf(
        R.string.invoice_template_teal,
        R.string.invoice_template_black_gold,
        R.string.invoice_template_gradient,
        R.string.invoice_template_green_retail,
        R.string.invoice_template_minimal_slate,
        R.string.invoice_template_indigo_tech,
        R.string.invoice_template_warm_orange,
        R.string.invoice_template_classic_cream,
        R.string.invoice_template_crimson_bold,
        R.string.invoice_template_thermal
    )

    private var step = 1
    private var invoiceDate = System.currentTimeMillis()
    private var dueDate: Long? = null
    private var renderJob: Job? = null

    /** One inflated item row and the fields inside it. */
    private class Row(
        val view: View,
        val name: AutoCompleteTextView,
        val qty: EditText,
        val unit: EditText,
        val rate: EditText,
        val number: TextView,
        val totalLine: View,
        val calc: TextView,
        val total: TextView
    )

    private val rows = mutableListOf<Row>()

    /**
     * The shop's products, for the item-name box on every row.
     *
     * Held here rather than fetched per row because rows are added as the
     * invoice is written — an invoice of twelve lines would otherwise ask the
     * database twelve times for the same answer. Empty until the read
     * finishes, and a row built before then is caught up by [offerProducts]
     * when it does, so the first row is never the one row without
     * suggestions.
     */
    private var productSuggestions: List<SmartSuggest.Item> = emptyList()

    /** Offer the loaded products on one row's name box. */
    private fun offerProducts(row: Row) {
        if (productSuggestions.isNotEmpty()) SmartSuggest.attach(row.name, productSuggestions)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_invoice_editor)
        onBackPressedDispatcher.addCallback(this, stepBack)
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        setSupportActionBar(findViewById<Toolbar>(R.id.editorToolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        tvStep = findViewById(R.id.tvStep)
        stepBars = listOf(findViewById(R.id.stepBar1), findViewById(R.id.stepBar2), findViewById(R.id.stepBar3))
        itemsTotalBar = findViewById(R.id.itemsTotalBar)
        tvItemsCount = findViewById(R.id.tvItemsCount)
        tvItemsTotal = findViewById(R.id.tvItemsTotal)
        stepCustomer = findViewById(R.id.stepCustomer)
        stepItems = findViewById(R.id.stepItems)
        stepDesign = findViewById(R.id.stepDesign)
        btnBack = findViewById(R.id.btnBack)
        btnNext = findViewById(R.id.btnNext)

        etCustomer = findViewById(R.id.etInvoiceCustomer)
        etPhone = findViewById(R.id.etInvoicePhone)
        btnDate = findViewById(R.id.btnInvoiceDate)
        btnDue = findViewById(R.id.btnInvoiceDueDate)
        etInvoiceNumber = findViewById(R.id.etInvoiceNumber)
        itemRows = findViewById(R.id.itemRowsContainer)
        vpTemplates = findViewById(R.id.vpTemplates)
        tvTemplateCaption = findViewById(R.id.tvTemplateCaption)
        templateDots = findViewById(R.id.templateDots)
        tvSwipeHint = findViewById(R.id.tvSwipeHint)
        pbLoading = findViewById(R.id.pbPreviewLoading)
        vpTemplates.adapter = templatePagerAdapter
        vpTemplates.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                showTemplatePosition(position)
            }
        })
        buildTemplateDots()
        buildDesignStrip()
        showTemplatePosition(0)

        btnDate.text = getString(R.string.invoice_date_set, Format.dateOnly(invoiceDate))
        btnDate.setOnClickListener {
            pickDate(invoiceDate) {
                invoiceDate = it
                btnDate.text = getString(R.string.invoice_date_set, Format.dateOnly(it))
            }
        }
        btnDue.setOnClickListener {
            pickDate(dueDate ?: invoiceDate) {
                dueDate = it
                btnDue.text = getString(R.string.due_date_set, Format.dateOnly(it))
                btnDue.setTextColor(ContextCompat.getColor(this, R.color.ink))
            }
        }
        // The owner can turn either off entirely in Invoice Settings —
        // checked fresh every time this screen opens, since a switch
        // flipped there while an invoice was being written should still
        // take effect on the next one.
        btnDue.visibility = if (InvoiceFeatureSettings.dueDateEnabled(this)) View.VISIBLE else View.GONE

        findViewById<MaterialButton>(R.id.btnAddRow).setOnClickListener { addRow() }
        findViewById<MaterialButton>(R.id.btnScanRows).setOnClickListener { scanFlow.chooseSource() }
        scanFlow.restoreState(savedInstanceState, STATE_SCAN_CAMERA_PATH)
        val btnMore = findViewById<MaterialButton>(R.id.btnMoreOptions)
        btnMore.setOnClickListener { showMoreOptions() }
        btnMore.visibility = if (InvoiceFeatureSettings.anyOptionalFieldEnabled(this)) View.VISIBLE else View.GONE
        btnBack.setOnClickListener { goBack() }
        btnNext.setOnClickListener { goNext() }

        lifecycleScope.launch {
            val parties = dao.allPartiesForInvoice()
            // Keyed by name for the click lookup below. Where the same name
            // appears on more than one party, the first one wins — this was
            // always a plain convenience lookup, never a link to a party
            // row, so there is no "correct" one to prefer beyond that.
            val phoneByName = parties.associateBy({ it.name }, { it.phone })

            etCustomer.setAdapter(
                ArrayAdapter(
                    this@InvoiceEditorActivity,
                    R.layout.item_dropdown_row,
                    parties.map { it.name }.distinct()
                )
            )
            etCustomer.setOnItemClickListener { _, _, position, _ ->
                val picked = etCustomer.adapter.getItem(position) as? String ?: return@setOnItemClickListener
                phoneByName[picked]?.takeIf { it.isNotBlank() }?.let { etPhone.setText(it) }
            }
        }

        // The products, once, for every row's name box — including the rows
        // that were on screen before this read came back.
        lifecycleScope.launch {
            productSuggestions = dao.productsOnce().withStarters(this@InvoiceEditorActivity)
            rows.forEach { offerProducts(it) }
        }

        val editId = intent.getLongExtra(EXTRA_INVOICE_ID, -1L).takeIf { it > 0 }
        if (editId != null) {
            supportActionBar?.setTitle(R.string.edit_invoice)
            lifecycleScope.launch { loadForEditing(editId); savedInstanceState?.getString(STATE_DRAFT)?.let { restoreDraft(it) } }
        } else {
            kind = intent.getStringExtra(EXTRA_KIND)?.takeIf { DocKind.isSaved(it) } ?: DocKind.INVOICE
            applyKind()
            val fromEntry = intent.getLongExtra(EXTRA_FROM_ENTRY_ID, -1L).takeIf { it > 0 }
            // Read again after a rotation too, the same way an edited invoice is.
            val pasted = intent.getStringExtra(EXTRA_PASTED_ORDER)?.takeIf { it.isNotBlank() }
            val draft = savedInstanceState?.getString(STATE_DRAFT)
            if (draft != null) {
                // The draft as it was typed wins over the entry or the paste it started from (M87).
                addRow()
                restoreDraft(draft)
            } else if (fromEntry != null) {
                lifecycleScope.launch { loadFromEntry(fromEntry) }
            } else if (pasted != null) {
                lifecycleScope.launch { loadFromPaste(pasted, announce = savedInstanceState == null) }
            } else {
                addRow()
                showStep(1)
            }
            showNextNumberHint()
        }
    }

    /**
     * The screen as its kind wants it: the title (the kind's own word; the invoice keeps Add/Edit invoice),
     * and for a challan no More options (discount, tax, received are prices) and no rate on any row.
     */
    private fun applyKind() {
        val editing = editingInvoiceId != null
        supportActionBar?.title = when {
            kind == DocKind.INVOICE -> getString(if (editing) R.string.edit_invoice else R.string.add_invoice)
            editing -> getString(R.string.edit) + " · " + kindWord(kind)
            else -> kindWord(kind)
        }
        findViewById<MaterialButton>(R.id.btnMoreOptions).visibility =
            if ((prices && InvoiceFeatureSettings.anyOptionalFieldEnabled(this)) || InvoiceFeatureSettings.noteEnabled(this)) View.VISIBLE else View.GONE
        rows.forEach { applyKind(it) }
        refreshTotals()
    }

    /** A row's rate box only where prices are printed. */
    private fun applyKind(row: Row) {
        row.rate.visibility = if (prices) View.VISIBLE else View.GONE
        if (!prices) row.totalLine.visibility = View.GONE
    }

    private fun kindWord(kind: String): String = getString(WordIds.string(DocKind.wordKey(kind)))

    /**
     * A new invoice pre-filled from a khata sale: the customer, the day and
     * the goods lines (rules in [EntryInvoice]). Still a NEW invoice — nothing
     * is written until Save, and every field stays editable.
     */
    private suspend fun loadFromEntry(entryId: Long) {
        val entry = dao.getEntry(entryId)?.takeIf { it.isGiven && !it.isDeleted }
        if (entry == null) {
            addRow()
            showStep(1)
            return
        }
        dao.getParty(entry.partyId)?.let { party ->
            etCustomer.setText(party.name)
            party.phone?.takeIf { it.isNotBlank() }?.let { etPhone.setText(it) }
        }
        sourceEntryId = entry.id
        invoiceDate = entry.timestamp
        btnDate.text = getString(R.string.invoice_date_set, Format.dateOnly(invoiceDate))
        EntryInvoice.rows(entry, dao.itemsOfEntry(entryId)).forEach { addRow(it) }
        showStep(1)
    }

    /**
     * A new sales order from a pasted WhatsApp order (3 Nov 2026, [com.innovation313.roshankhata.data.OrderPaste]):
     * a row per item the message names, the shop's product where its words name one (its price as the rate), the
     * customer's own words where none does. Still a NEW document: nothing is written until Save. Read again after a
     * rotation, as an entry's lines are; said once.
     */
    private suspend fun loadFromPaste(text: String, announce: Boolean) {
        val products = withContext(Dispatchers.IO) { runCatching { dao.productsOnce() }.getOrDefault(emptyList()) }
        val lines = com.innovation313.roshankhata.data.OrderPaste.parse(text, products)
        if (lines.isEmpty()) addRow()
        else lines.forEach { l -> addRow(InvoiceItem(invoiceId = 0, itemName = l.name, quantity = l.quantity, unit = l.unit, rate = l.rate)) }
        showStep(1)
        if (announce) Toast.makeText(this, if (lines.isEmpty()) R.string.order_paste_none else R.string.order_paste_check, Toast.LENGTH_LONG).show()
    }

    /**
     * A blank invoice number is filled in automatically on save — but the
     * screen never said which number that would be. The hint now shows it
     * ("INV-000013 (auto)"), read the same way the save does
     * (InvoiceNumber.next of the current count). Only a hint: saving still
     * takes the count inside its own transaction, so two invoices saved
     * close together still cannot collide.
     */
    private fun showNextNumberHint() {
        lifecycleScope.launch {
            // The same reading the save makes (the kind's own count, else its highest number — schema 40).
            val next = dao.nextDocNumber(kind)
            etInvoiceNumber.hint = getString(R.string.invoice_number_auto_hint, next)
        }
    }

    /**
     * Fills every field from a saved invoice instead of starting blank —
     * the same three steps, the same validation, just pre-filled. Nothing
     * here is written until Save is pressed, same as creating a new one.
     */
    private suspend fun loadForEditing(id: Long) {
        val invoice = dao.getInvoice(id)
        if (invoice == null) {
            finish()
            return
        }
        // A converted or cancelled document is never edited: said, and the screen closes (the DAO refuses it too).
        if (!DocActions.canEdit(invoice.status)) {
            Toast.makeText(this, R.string.doc_locked, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val items = dao.invoiceItems(id)
        editingInvoiceId = id
        loaded = invoice
        kind = invoice.kind
        applyKind()

        etCustomer.setText(invoice.customerName)
        etPhone.setText(invoice.customerPhone.orEmpty())
        etInvoiceNumber.setText(invoice.invoiceNumber)
        invoiceDate = invoice.invoiceDate
        btnDate.text = getString(R.string.invoice_date_set, Format.dateOnly(invoiceDate))
        invoice.dueDate?.let {
            dueDate = it
            btnDue.text = getString(R.string.due_date_set, Format.dateOnly(it))
            btnDue.setTextColor(ContextCompat.getColor(this, R.color.ink))
        }
        discountPercent = invoice.discountPercent
        discountAmount = invoice.discountAmount
        taxPercent = invoice.taxPercent
        chargeLabel = invoice.additionalChargeLabel
        chargeAmount = invoice.additionalChargeAmount
        receivedAmount = invoice.receivedAmount
        note = invoice.note
        pendingTemplateId = invoice.templateId
        sourceEntryId = invoice.sourceEntryId

        if (items.isEmpty()) addRow() else items.forEach { addRow(it) }

        showStep(1)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    /** Picks up any shop-detail change (stamp, QR, name, terms) made while away on step 3. */
    override fun onResume() {
        super.onResume()
        if (step == 3) renderAllPreviews()
    }

    /**
     * Back handling that works on every Android version. On Android 16+ an app
     * targeting API 36 never receives onBackPressed(), so an override there is
     * silently skipped. This callback goes through the OnBackPressedDispatcher
     * instead, and it is enabled only while there is an earlier step to return to,
     * so predictive back (13+) knows when Back will leave the screen.
     */
    private val stepBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = goBack()
    }

    // ---------- Steps ----------

    private fun showStep(which: Int) {
        step = which
        stepBack.isEnabled = which > 1
        stepCustomer.visibility = if (which == 1) View.VISIBLE else View.GONE
        stepItems.visibility = if (which == 2) View.VISIBLE else View.GONE
        stepDesign.visibility = if (which == 3) View.VISIBLE else View.GONE

        tvStep.text = getString(
            when (which) {
                1 -> R.string.invoice_step_customer
                2 -> R.string.invoice_step_items
                else -> R.string.invoice_step_design
            }
        )

        // GONE, not just invisible — an invisible view still reserves its
        // weighted share of the row, which is exactly why Next looked small
        // and pushed to one side on Step 1 instead of filling the width.
        btnBack.visibility = if (which == 1) View.GONE else View.VISIBLE
        btnNext.setText(if (which == 3) R.string.save else R.string.invoice_next)
        btnNext.setIconResource(if (which == 3) R.drawable.ic_check_plain else R.drawable.ic_arrow_forward)

        // Gold for every step reached, faint white for the ones still ahead.
        val reached = ContextCompat.getColor(this, R.color.gold_on_dark)
        val ahead = ContextCompat.getColor(this, R.color.step_bar_idle)
        stepBars.forEachIndexed { i, bar ->
            bar.background.mutate().setTint(if (i < which) reached else ahead)
        }

        // The running total belongs to the items step only.
        itemsTotalBar.visibility = if (which == 2) View.VISIBLE else View.GONE
        if (which == 2) refreshTotals()

        if (which == 3) renderAllPreviews()
    }

    private fun goBack() {
        if (step > 1) showStep(step - 1)
    }

    /** Next refuses to move on until the step it is leaving actually has what it needs. */
    private fun goNext() {
        when (step) {
            1 -> {
                if (etCustomer.text.toString().trim().isEmpty()) {
                    Toast.makeText(this, R.string.invoice_customer_required, Toast.LENGTH_SHORT).show()
                    return
                }
                showStep(2)
            }
            2 -> {
                if (validItems().isEmpty()) {
                    Toast.makeText(this, R.string.invoice_needs_item, Toast.LENGTH_SHORT).show()
                    return
                }
                showStep(3)
            }
            else -> save()
        }
    }

    // ---------- Items ----------

    private fun addRow(existing: InvoiceItem? = null) {
        val v = layoutInflater.inflate(R.layout.item_invoice_editor_row, itemRows, false)
        com.innovation313.roshankhata.ui.TextFit.relax(v)
        val row = Row(
            v,
            v.findViewById(R.id.etRowName),
            v.findViewById(R.id.etRowQty),
            v.findViewById(R.id.etRowUnit),
            v.findViewById(R.id.etRowRate),
            v.findViewById(R.id.tvRowNumber),
            v.findViewById(R.id.rowTotalLine),
            v.findViewById(R.id.tvRowCalc),
            v.findViewById(R.id.tvRowTotal)
        )
        if (existing != null) {
            row.name.setText(existing.itemName, false)
            row.qty.setText(Format.plain(existing.quantity))
            row.unit.setText(UnitWords.label(existing.unit))
            row.rate.setText(Format.plain(existing.rate))
        }
        v.findViewById<ImageView>(R.id.btnRemoveRow).setOnClickListener {
            // The last row stays: with none at all there is nothing to type into.
            if (rows.size > 1) {
                itemRows.removeView(v)
                rows.remove(row)
                renumberRows()
                refreshTotals()
            }
        }
        // Every keystroke in these three changes the line and the total.
        listOf(row.name, row.qty, row.unit, row.rate).forEach { field ->
            field.doAfterTextChanged {
                refreshRow(row)
                refreshTotals()
            }
        }
        offerProducts(row)
        applyKind(row)
        rows.add(row)
        itemRows.addView(v)
        renumberRows()
        refreshRow(row)
        refreshTotals()
    }

    private fun renumberRows() {
        rows.forEachIndexed { i, r -> r.number.text = (i + 1).toString() }
    }

    /**
     * The line's own sum under its fields — "55 gg × 33" and "Rs 1,815" —
     * shown as soon as there is a quantity and a rate to multiply. Uses
     * InvoiceItem.lineTotal, the same figure the PDF prints for the line.
     */
    private fun refreshRow(r: Row) {
        val qty = Digits.parse(r.qty.text)
        val rate = Digits.parse(r.rate.text)
        // A challan's line has no money: nothing to multiply, no line total.
        if (!prices || qty == null || qty <= 0 || rate == null || rate < 0) {
            r.totalLine.visibility = View.GONE
            return
        }
        val unit = UnitWords.canonical(r.unit.text.toString())
        val line = InvoiceItem(invoiceId = 0, itemName = "", quantity = qty, unit = unit, rate = rate)
        r.calc.text = "${Format.qty(qty, unit)} \u00D7 ${Format.plain(rate)}"
        r.total.text = Format.money(line.lineTotal)
        r.totalLine.visibility = View.VISIBLE
    }

    /**
     * The bar above Back/Next on step 2: how many complete lines there are
     * and the invoice's grand total, including any discount, tax or extra
     * charge set under More options. Worked out by InvoiceMath.totals from
     * draft() — exactly what the PDF will print.
     */
    private fun refreshTotals() {
        if (!::tvItemsTotal.isInitialized) return
        val items = validItems()
        val d = draft()
        val totals = d.totals(items)
        tvItemsCount.text = Digits.string(resources, R.string.invoice_editor_item_count, items.size)
        tvItemsTotal.text = getString(R.string.invoice_editor_total, Format.moneyLtr(totals.grandTotal))
        // A challan carries no total: the count alone.
        tvItemsTotal.visibility = if (prices) View.VISIBLE else View.GONE
    }

    private fun validItems(): List<InvoiceItem> = rows.mapNotNull { r ->
        val name = r.name.text.toString().trim()
        val qty = Digits.parse(r.qty.text)
        // A challan prints no rate, but a line it carries from its sales order keeps that order's rate in the
        // hidden box (addRow fills it), so the invoice the challan becomes is priced. Only a line added on the
        // challan itself (an empty box) is 0. (30 Oct 2026, the review: this was `0.0` for every row, so saving
        // an edited challan priced every line at 0 and its invoice came out at Rs 0. Windows kept the rates.)
        val rate = if (prices) Digits.parse(r.rate.text) else (Digits.parse(r.rate.text)?.takeIf { it >= 0 } ?: 0.0)
        if (name.isEmpty() || qty == null || qty <= 0 || rate == null || rate < 0) return@mapNotNull null
        InvoiceItem(
            invoiceId = 0,
            itemName = name,
            quantity = qty,
            unit = UnitWords.canonical(r.unit.text.toString()),
            rate = rate
        )
    }

    // ---------- The draft, and its preview on step 3 ----------

    private fun templateId(): Int =
        templateIds.getOrElse(vpTemplates.currentItem) { templateIds.first() }

    /**
     * Every optional field in one dialog, pre-filled from whatever was set
     * last time it was opened. Fields are plain text/number inputs, not
     * bound to any live preview — nothing here needs to redraw the page
     * until Save (step 3), so a simple read-on-save is enough.
     */
    private fun showMoreOptions() {
        val view = layoutInflater.inflate(R.layout.dialog_invoice_more_options, null)
        val sheet = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        sheet.setContentView(view)
        sheet.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        com.innovation313.roshankhata.ui.TextFit.relax(view)

        val etDiscount: EditText = view.findViewById(R.id.etInvoiceDiscount)
        val etTax: EditText = view.findViewById(R.id.etInvoiceTax)
        val etChargeLabel: EditText = view.findViewById(R.id.etChargeLabel)
        val etChargeAmount: EditText = view.findViewById(R.id.etChargeAmount)
        val etReceived: EditText = view.findViewById(R.id.etReceived)
        val etNote: EditText = view.findViewById(R.id.etInvoiceNote)
        val kind = view.findViewById<com.google.android.material.button.MaterialButtonToggleGroup>(R.id.toggleDiscountKind)

        // Each field follows its own switch in Invoice settings; extra charge
        // is a pair (a name with no amount means nothing), so it hides as one.
        // A challan prints no prices, so its sheet has no money boxes — only the note (DocKind.showsPrices).
        val useDiscount = prices && InvoiceFeatureSettings.discountEnabled(this)
        val useTax = prices && InvoiceFeatureSettings.taxEnabled(this)
        val useCharge = prices && InvoiceFeatureSettings.extraChargeEnabled(this)
        val useReceived = prices && InvoiceFeatureSettings.receivedEnabled(this)
        val useNote = InvoiceFeatureSettings.noteEnabled(this)
        view.findViewById<View>(R.id.blockDiscount).visibility = if (useDiscount) View.VISIBLE else View.GONE
        view.findViewById<View>(R.id.blockTax).visibility = if (useTax) View.VISIBLE else View.GONE
        view.findViewById<View>(R.id.rowExtraChargeFields).visibility = if (useCharge) View.VISIBLE else View.GONE
        view.findViewById<View>(R.id.blockReceived).visibility = if (useReceived) View.VISIBLE else View.GONE
        view.findViewById<View>(R.id.blockNote).visibility = if (useNote) View.VISIBLE else View.GONE

        // The money side wears the shop's own sign (Profile → Currency).
        view.findViewById<TextView>(R.id.btnDiscountAmount).text =
            com.innovation313.roshankhata.data.Currency.symbol.ifBlank { getString(R.string.invoice_discount_kind_amount) }
        kind.check(if (discountAmount != null) R.id.btnDiscountAmount else R.id.btnDiscountPercent)
        etDiscount.setText((discountAmount ?: discountPercent)?.let { Format.plain(it) } ?: "")
        etTax.setText(taxPercent?.let { Format.plain(it) } ?: "")
        etChargeLabel.setText(chargeLabel.orEmpty())
        etChargeAmount.setText(chargeAmount?.let { Format.plain(it) } ?: "")
        etReceived.setText(receivedAmount?.let { Format.plain(it) } ?: "")
        etNote.setText(note.orEmpty())

        fun inMoney() = kind.checkedButtonId == R.id.btnDiscountAmount

        // The money boxes on the app's own calculator pad (21 Oct), one pad
        // pinned above Apply, typing into whichever has the focus. The
        // discount takes it only while it is in money: "10" against the %
        // switch is a rate, not a sum, and the phone's keyboard stays for it.
        // Money boxes are read with CalcPad.figure, which works a sum out and
        // keeps a zero ("None" received writes 0).
        val padBinding = com.innovation313.roshankhata.ui.CalcPad.bindAll(
            root = view,
            pad = view.findViewById(R.id.moreKeypad),
            fields = listOf(etDiscount, etChargeAmount, etReceived),
            results = mapOf(
                etDiscount to view.findViewById<TextView>(R.id.tvDiscountResult),
                etChargeAmount to view.findViewById<TextView>(R.id.tvChargeResult),
                etReceived to view.findViewById<TextView>(R.id.tvReceivedResult)
            ),
            usesPad = { it !== etDiscount || inMoney() },
            // The round-off charge may be a minus (M71): shown as typed, never refused (BC-1412).
            signed = setOf(etChargeAmount)
        )
        // In % the phone's keyboard comes back for the discount: its number
        // pad with the decimal point, as before. setRawInputType keeps the
        // pad's characters in the box's digits filter (inputType = would not).
        fun discountKeyboard() {
            etDiscount.setRawInputType(
                if (inMoney()) android.text.InputType.TYPE_CLASS_PHONE
                else android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            )
            if (etDiscount.isFocused) {
                (getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
                    ?.restartInput(etDiscount)
            }
        }
        discountKeyboard()
        fun discountValue(): Double? =
            if (inMoney()) com.innovation313.roshankhata.ui.CalcPad.figure(etDiscount.text)
            else Digits.parse(etDiscount.text)

        /** What the invoice would be with the sheet as it stands, before Apply. */
        fun trial(): Invoice {
            val base = draft()
            val disc = if (useDiscount) discountValue() else null
            val label = if (useCharge) etChargeLabel.text.toString().trim().ifEmpty { null } else base.additionalChargeLabel
            val charge = if (useCharge) com.innovation313.roshankhata.ui.CalcPad.signedFigure(etChargeAmount.text) else base.additionalChargeAmount
            val hasCharge = label != null && charge != null
            return base.copy(
                discountPercent = if (!useDiscount) base.discountPercent else if (inMoney()) null else disc,
                discountAmount = if (!useDiscount) base.discountAmount else if (inMoney()) disc else null,
                taxPercent = if (useTax) Digits.parse(etTax.text) else base.taxPercent,
                additionalChargeLabel = if (hasCharge) label else null,
                additionalChargeAmount = if (hasCharge) charge else null,
                receivedAmount = if (useReceived) com.innovation313.roshankhata.ui.CalcPad.figure(etReceived.text) else base.receivedAmount,
            )
        }

        fun row(id: Int, show: Boolean) { view.findViewById<View>(id).visibility = if (show) View.VISIBLE else View.GONE }
        fun text(id: Int, value: String) { view.findViewById<TextView>(id).text = value }

        fun renderSum() {
            val inv = trial()
            val t = inv.totals(validItems())
            text(R.id.tvSumItems, Format.money(t.subtotal))
            row(R.id.rowSumDiscount, t.discountAmount > 0)
            text(R.id.tvSumDiscountLabel, inv.discountLabel(getString(R.string.invoice_discount_label)))
            text(R.id.tvSumDiscount, "− " + Format.money(t.discountAmount))
            row(R.id.rowSumTax, t.taxAmount > 0)
            text(R.id.tvSumTaxLabel, getString(R.string.invoice_tax_label) + " (" + Format.percent(inv.taxPercent ?: 0.0) + "%)")
            text(R.id.tvSumTax, "+ " + Format.money(t.taxAmount))
            row(R.id.rowSumCharge, t.additionalCharge != 0.0)
            text(R.id.tvSumChargeLabel, inv.additionalChargeLabel.orEmpty())
            text(R.id.tvSumCharge, if (t.additionalCharge < 0) Format.signedIfNegative(t.additionalCharge) else "+ " + Format.money(t.additionalCharge))
            text(R.id.tvSumTotal, Format.money(t.grandTotal))
            row(R.id.rowSumReceived, inv.receivedAmount != null)
            row(R.id.rowSumBalance, inv.receivedAmount != null)
            text(R.id.tvSumReceived, Format.money(t.received))
            text(R.id.tvSumBalance, Format.signedIfNegative(t.balanceDue))
        }

        fun applyDiscountHint() {
            etDiscount.setHint(if (inMoney()) R.string.invoice_discount_example_amount else R.string.invoice_discount_example)
        }
        applyDiscountHint()
        kind.addOnButtonCheckedListener { _, _, checked ->
            if (checked) { applyDiscountHint(); discountKeyboard(); padBinding.refresh(); renderSum() }
        }
        val watcher = object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) = renderSum()
        }
        listOf(etDiscount, etTax, etChargeLabel, etChargeAmount, etReceived).forEach { it.addTextChangedListener(watcher) }

        // Full: the whole total, worked out with everything above it; None: zero.
        view.findViewById<View>(R.id.btnReceivedFull).setOnClickListener {
            val t = trial().copy(receivedAmount = null).totals(validItems())
            etReceived.setText(Format.plain(t.grandTotal))
        }
        view.findViewById<View>(R.id.btnReceivedNone).setOnClickListener { etReceived.setText("0") }
        renderSum()

        view.findViewById<View>(R.id.btnMoreClose).setOnClickListener { sheet.dismiss() }
        view.findViewById<View>(R.id.btnMoreApply).setOnClickListener {
            // A discount or a received amount typed below nought is refused and said, never made positive (BC-1411).
            val minusBox = listOfNotNull(etDiscount.takeIf { useDiscount && inMoney() }, etReceived.takeIf { useReceived })
                .firstOrNull { com.innovation313.roshankhata.ui.Calc.typedBelowZero(it.text.toString()) }
            if (minusBox != null) {
                Toast.makeText(this@InvoiceEditorActivity, R.string.amount_no_minus, Toast.LENGTH_LONG).show()
                minusBox.requestFocus()
                return@setOnClickListener
            }
            // A field hidden by a switch keeps whatever it already held rather
            // than being read (and possibly cleared) from a view that was never
            // shown: turning Tax off should not erase a tax figure already set.
            if (useDiscount) {
                val value = discountValue()
                if (inMoney()) { discountAmount = value; discountPercent = null }
                else { discountPercent = value; discountAmount = null }
            }
            if (useTax) taxPercent = Digits.parse(etTax.text)
            if (useCharge) {
                chargeLabel = etChargeLabel.text.toString().trim().ifEmpty { null }
                chargeAmount = com.innovation313.roshankhata.ui.CalcPad.signedFigure(etChargeAmount.text)
            }
            if (useReceived) receivedAmount = com.innovation313.roshankhata.ui.CalcPad.figure(etReceived.text)
            if (useNote) note = etNote.text.toString().trim().ifEmpty { null }
            refreshTotals()
            sheet.dismiss()
        }
        sheet.show()
        // The note and amounts sit low in the sheet; keep the one being typed
        // above the keyboard (18 Oct, KeyboardFollow).
        com.innovation313.roshankhata.ui.KeyboardFollow.dialog(sheet)
    }

    private fun draft(): Invoice {
        // A label with no amount, or an amount with no label, is not a
        // usable extra charge — treated the same as neither being set.
        val hasCharge = chargeLabel != null && chargeAmount != null

        // An edit is the saved row with what was typed over it: kind, status, source, uid and createdAt
        // pass through; a new document starts fresh with the kind Add asked for.
        return (loaded ?: Invoice(customerName = "", kind = kind)).copy(
            invoiceNumber = etInvoiceNumber.text.toString().trim(),
            customerName = etCustomer.text.toString().trim(),
            customerPhone = etPhone.text.toString().trim().ifEmpty { null },
            invoiceDate = invoiceDate,
            dueDate = dueDate,
            discountPercent = if (discountAmount != null) null else discountPercent,
            discountAmount = discountAmount,
            taxPercent = taxPercent,
            additionalChargeLabel = if (hasCharge) chargeLabel else null,
            additionalChargeAmount = if (hasCharge) chargeAmount else null,
            receivedAmount = receivedAmount,
            templateId = templateId(),
            note = note,
            sourceEntryId = sourceEntryId
        )
    }

    /**
     * One dot per template, built once — the carousel gave no sign at all
     * that more than one design existed, so nothing on screen invited a
     * swipe. Dots plus a counted hint make both the count and the gesture
     * obvious without needing to discover them.
     */
    private fun buildTemplateDots() {
        templateDots.removeAllViews()
        val size = (8 * resources.displayMetrics.density).toInt()
        val gap = (5 * resources.displayMetrics.density).toInt()
        repeat(templateIds.size) { index ->
            val dot = View(this)
            val lp = LinearLayout.LayoutParams(size, size)
            if (index > 0) lp.marginStart = gap
            dot.layoutParams = lp
            dot.setBackgroundResource(R.drawable.dot_page_indicator)
            templateDots.addView(dot)
        }
    }

    /** A design's name split into its title and what it is for: "Teal Corporate" / "full business invoice". */
    private fun designName(position: Int): Pair<String, String> {
        val full = getString(templateNameRes.getOrElse(position) { templateNameRes.first() })
        val cut = full.indexOf(" — ")
        return if (cut < 0) full to "" else full.substring(0, cut).trim() to full.substring(cut + 3).trim()
    }

    private lateinit var designStrip: LinearLayout
    private lateinit var designStripScroll: android.widget.HorizontalScrollView

    /**
     * Which designs a filter keeps. The thermal receipt (10) is the one
     * narrow roll; Minimal Slate (5) and the thermal one use least ink;
     * every other design is an A4 page.
     */
    private val designFilters = listOf(
        R.string.invoice_filter_all to { _: Int -> true },
        R.string.invoice_filter_a4 to { id: Int -> id != 10 },
        R.string.invoice_filter_roll to { id: Int -> id == 10 },
        R.string.invoice_filter_ink to { id: Int -> id == 5 || id == 10 },
    )

    /**
     * The row of all ten designs (13 Oct), each its small picture over its
     * name; the pictures arrive with the previews in [renderAllPreviews].
     * And the filters above it, which narrow the row to one kind of paper.
     */
    private fun buildDesignStrip() {
        designStrip = findViewById(R.id.designStrip)
        designStripScroll = findViewById(R.id.designStripScroll)
        findViewById<TextView>(R.id.tvDesignsCount).text =
            Digits.quantity(resources, R.plurals.n_designs, templateIds.size, templateIds.size)
        val dp = resources.displayMetrics.density
        designStrip.removeAllViews()
        templateIds.forEachIndexed { index, _ ->
            val (title, _) = designName(index)
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER_HORIZONTAL
                isClickable = true
                isFocusable = true
                contentDescription = title
                layoutParams = LinearLayout.LayoutParams((78 * dp).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
                    .also { if (index > 0) it.marginStart = (10 * dp).toInt() }
                setOnClickListener { vpTemplates.setCurrentItem(index, true) }
            }
            val frame = android.widget.FrameLayout(this).apply {
                background = androidx.core.content.ContextCompat.getDrawable(context, R.drawable.bg_design_thumb)
                isDuplicateParentStateEnabled = true
                setPadding((3 * dp).toInt(), (3 * dp).toInt(), (3 * dp).toInt(), (3 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams((78 * dp).toInt(), (100 * dp).toInt())
            }
            frame.addView(ImageView(this).apply {
                scaleType = ImageView.ScaleType.FIT_START
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT)
            })
            cell.addView(frame)
            cell.addView(TextView(this).apply {
                text = title
                gravity = android.view.Gravity.CENTER
                maxLines = 2
                textSize = 11f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(androidx.core.content.ContextCompat.getColorStateList(context, R.color.design_thumb_text))
                isDuplicateParentStateEnabled = true
                setPadding(0, (5 * dp).toInt(), 0, 0)
            })
            designStrip.addView(cell)
        }

        val filters = findViewById<LinearLayout>(R.id.designFilters)
        filters.removeAllViews()
        designFilters.forEachIndexed { i, (label, keeps) ->
            filters.addView(TextView(this).apply {
                setText(label)
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(androidx.core.content.ContextCompat.getColorStateList(context, R.color.design_thumb_text))
                background = androidx.core.content.ContextCompat.getDrawable(context, R.drawable.bg_filter_chip)
                gravity = android.view.Gravity.CENTER
                minHeight = (40 * dp).toInt()
                setPadding((14 * dp).toInt(), 0, (14 * dp).toInt(), 0)
                isClickable = true
                isFocusable = true
                isSelected = i == 0
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (40 * dp).toInt())
                    .also { if (i > 0) it.marginStart = (8 * dp).toInt() }
                setOnClickListener {
                    for (k in 0 until filters.childCount) filters.getChildAt(k).isSelected = k == i
                    templateIds.forEachIndexed { index, id ->
                        designStrip.getChildAt(index)?.visibility = if (keeps(id)) View.VISIBLE else View.GONE
                    }
                    // The big preview follows: to the first design the filter keeps,
                    // unless the one showing is already among them.
                    if (!keeps(templateIds[vpTemplates.currentItem])) {
                        templateIds.indexOfFirst(keeps).takeIf { it >= 0 }?.let { vpTemplates.setCurrentItem(it, true) }
                    }
                }
            })
        }
    }

    /** The rendered previews, shrunk once for the row of small pictures. */
    private fun fillDesignStrip(bitmaps: List<android.graphics.Bitmap?>) {
        val w = (72 * resources.displayMetrics.density).toInt()
        bitmaps.forEachIndexed { index, bmp ->
            val frame = (designStrip.getChildAt(index) as? LinearLayout)?.getChildAt(0) as? android.widget.FrameLayout ?: return@forEachIndexed
            val image = frame.getChildAt(0) as? ImageView ?: return@forEachIndexed
            if (bmp == null || bmp.width <= 0) { image.setImageDrawable(null); return@forEachIndexed }
            val h = (bmp.height.toLong() * w / bmp.width).toInt().coerceAtLeast(1)
            image.setImageBitmap(android.graphics.Bitmap.createScaledBitmap(bmp, w, h, true))
        }
    }

    private fun showTemplatePosition(position: Int) {
        val (title, use) = designName(position)
        tvTemplateCaption.text = title
        findViewById<TextView>(R.id.tvTemplateUse).apply {
            text = use
            visibility = if (use.isEmpty()) View.GONE else View.VISIBLE
        }
        findViewById<TextView>(R.id.tvTemplatePosition).text =
            Digits.string(resources, R.string.invoice_design_position, position + 1, templateIds.size)
        if (::designStrip.isInitialized) {
            for (i in 0 until designStrip.childCount) designStrip.getChildAt(i).isSelected = i == position
            designStrip.getChildAt(position)?.let { thumb ->
                designStripScroll.post {
                    val target = thumb.left - (designStripScroll.width - thumb.width) / 2
                    designStripScroll.smoothScrollTo(target.coerceAtLeast(0), 0)
                }
            }
        }
        tvSwipeHint.text = Digits.string(resources, R.string.invoice_swipe_designs, position + 1, templateIds.size)
        val active = androidx.core.content.ContextCompat.getColor(this, R.color.brand_green_text) // brand_green stays dark at night (31 Oct 2026)
        val inactive = androidx.core.content.ContextCompat.getColor(this, R.color.text_muted)
        for (i in 0 until templateDots.childCount) {
            templateDots.getChildAt(i).backgroundTintList =
                android.content.res.ColorStateList.valueOf(if (i == position) active else inactive)
        }
    }

    /**
     * Renders every template's own slide, not just the one currently
     * shown — the whole point of a swipeable carousel is that flicking to
     * the next design is instant, not another PDF-and-rasterise wait per
     * swipe. Cheap enough at today's two templates; if that stops being
     * true once more of the ten exist, this is the one place to revisit.
     */
    /** The preview's scale: the screen's width over A4's 595 points, never more than 2, never below 1. */
    private fun previewScale(): Float = (resources.displayMetrics.widthPixels / 595f).coerceIn(1f, 2f)

    private fun renderAllPreviews() {
        renderJob?.cancel()
        renderJob = lifecycleScope.launch {
            pbLoading.visibility = View.VISIBLE
            val baseInvoice = draft()
            val items = validItems()
            val bitmaps = withContext(Dispatchers.IO) {
                templateIds.map { id ->
                    // Ten designs at once: drawn at the size a phone shows them, not twice A4's points
                    // (21 Oct 2026, the critical review: ~80 MB of pictures closed the app on older phones).
                    InvoicePdfExport.renderPreviewBitmap(
                        this@InvoiceEditorActivity, baseInvoice.copy(templateId = id), items,
                        scale = previewScale()
                    )
                }
            }
            if (isFinishing || isDestroyed) return@launch
            pbLoading.visibility = View.GONE
            templatePagerAdapter.submit(bitmaps)
            fillDesignStrip(bitmaps)

            pendingTemplateId?.let { id ->
                vpTemplates.setCurrentItem(templateIds.indexOf(id).coerceAtLeast(0), false)
                pendingTemplateId = null
            }
        }
    }

    // ---------- Save ----------

    private fun save() {
        // Changing an invoice already written is changing the book (21 Oct 2026, the critical review).
        if (intent.getLongExtra(EXTRA_INVOICE_ID, -1L) > 0 &&
            !com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { save() }) return
        val items = validItems()
        val invoice = draft()

        if (invoice.customerName.isEmpty()) {
            showStep(1)
            Toast.makeText(this, R.string.invoice_customer_required, Toast.LENGTH_SHORT).show()
            return
        }
        if (items.isEmpty()) {
            showStep(2)
            Toast.makeText(this, R.string.invoice_needs_item, Toast.LENGTH_SHORT).show()
            return
        }

        AppScope.launch {
            val editId = editingInvoiceId
            // A document no longer live is refused by the DAO (DocRefused): said in the owner's words, the
            // screen left open; any other failure is AppScope's "not saved".
            val refused = try {
                if (editId != null) dao.updateInvoiceWithItems(invoice.copy(id = editId), items)
                else dao.saveInvoiceWithItems(invoice, items)
                null
            } catch (e: DocRefused) { e }
            withContext(Dispatchers.Main) {
                if (isFinishing || isDestroyed) return@withContext
                if (refused != null) {
                    val key = DocActions.refusalWordKey(refused.why)
                    val text = if (key != null) getString(WordIds.string(key)) else getString(R.string.action_failed_detail, refused.message ?: refused.why.name)
                    Toast.makeText(this@InvoiceEditorActivity, text, Toast.LENGTH_LONG).show()
                    MaterialAlertDialogBuilder(this@InvoiceEditorActivity).setTitle(R.string.documents_title).setMessage(text).setPositiveButton(R.string.ok, null).show()
                    return@withContext
                }
                Toast.makeText(this@InvoiceEditorActivity, R.string.invoice_saved, Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun pickDate(current: Long, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = current }
        BrandDatePickerDialog(
            this,
            { _, year, month, day ->
                val picked = Calendar.getInstance().apply {
                    set(year, month, day, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                onPicked(picked.timeInMillis)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }
}
