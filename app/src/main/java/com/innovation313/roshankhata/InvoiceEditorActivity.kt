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
import com.innovation313.roshankhata.data.DocStatus
import com.innovation313.roshankhata.data.WordIds
import com.innovation313.roshankhata.data.EntryInvoice
import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceFeatureSettings
import com.innovation313.roshankhata.data.InvoiceItem
import com.innovation313.roshankhata.data.discountLabel
import com.innovation313.roshankhata.data.totals
import com.innovation313.roshankhata.data.InvoiceFormRules
import com.innovation313.roshankhata.data.lineTotal
import com.innovation313.roshankhata.data.InvoicePdfExport
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.PartyPick
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.ui.SmartSuggest
import com.innovation313.roshankhata.ui.attach
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.letIn
import com.innovation313.roshankhata.ui.asSuggestions
import com.innovation313.roshankhata.ui.withStarters
import com.innovation313.roshankhata.ui.TemplatePagerAdapter
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.BillScanFlow
import com.innovation313.roshankhata.data.BillPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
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
        // For TextFit.stackWhenTight, in dp: what the page and its card keep on both sides, the same of the sheet, a date with its icon.
        private const val CARD_SIDES_DP = 48
        private const val SHEET_SIDES_DP = 40
        private const val DATE_DP = 88
        /** Less than a box with its label is no room to type in. */
        private const val TYPING_ROOM_DP = 72
        /** A phone on its side. */
        private const val SHORT_DP = 480
        private const val STATE_OPENED = "invoice_opened"
        private const val STATE_WRITING = "invoice_writing"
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
            listOf(r.name, r.qty, r.unit, r.rate, r.batch).all { it.text.isNullOrBlank() }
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
        // Before the document has loaded there is nothing typed to keep, and an empty draft would be put over it.
        openedWith?.let {
            outState.putString(STATE_OPENED, it)
            runCatching { outState.putString(STATE_DRAFT, draftJson()) }
        }
        outState.putBoolean(STATE_WRITING, writing)
    }

    /**
     * The screen as typed, text for text (so "12." or "1+2" in a box comes back as typed). [place] adds where the
     * owner stands (the step, and whether the phone was typed by hand), which is kept but is not something he typed.
     */
    private fun draftJson(place: Boolean = true): String {
        val o = org.json.JSONObject()
        o.put("customer", etCustomer.text.toString()).put("phone", etPhone.text.toString())
            .put("number", etInvoiceNumber.text.toString()).put("date", invoiceDate)
        if (place) {
            o.put("step", step)
            o.put("hand", phoneByHand)
        }
        dueDate?.let { o.put("due", it) }
        discountPercent?.let { o.put("dp", it) }
        discountAmount?.let { o.put("da", it) }
        taxPercent?.let { o.put("tax", it) }
        note?.let { o.put("note", it) }
        chargeLabel?.let { o.put("cl", it) }
        chargeAmount?.let { o.put("ca", it) }
        receivedAmount?.let { o.put("rec", it) }
        sourceEntryId?.let { o.put("src", it) }
        o.put("tpl", templateId())
        val arr = org.json.JSONArray()
        rows.forEach { r ->
            arr.put(org.json.JSONArray().put(r.name.text.toString()).put(r.qty.text.toString()).put(r.unit.text.toString()).put(r.rate.text.toString()).put(r.batch.text.toString()))
        }
        return o.put("rows", arr).toString()
    }

    /** Puts a saved draft over whatever the screen loaded (a new blank row, or the saved invoice being edited). */
    private fun restoreDraft(json: String) {
        val o = runCatching { org.json.JSONObject(json) }.getOrNull() ?: return
        etCustomer.letIn(o.optString("customer"))
        etCustomer.setText(o.optString("customer"))
        fillPhone(o.optString("phone"))
        phoneByHand = o.optBoolean("hand")
        etInvoiceNumber.letIn(o.optString("number"))
        etInvoiceNumber.setText(o.optString("number"))
        invoiceDate = o.optLong("date", invoiceDate)
        btnDate.text = getString(R.string.invoice_date_set, Format.dateOnly(invoiceDate))
        dueDate = if (o.has("due")) o.getLong("due") else null
        showDue()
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
                    r.name.letIn(t.optString(0)); r.unit.letIn(t.optString(2))
                    r.name.setText(t.optString(0), false); r.qty.setText(t.optString(1))
                    r.unit.setText(t.optString(2)); r.rate.setText(t.optString(3))
                    r.batch.letIn(t.optString(4)); r.batch.setText(t.optString(4), false)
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

    /** The document as it opened ([draftJson] without its place), so leaving asks only when something was typed. */
    private var openedWith: String? = null

    /** A save is being written: a second tap wrote the same document twice (22 Dec 2026). */
    private var saving = false
    /** The write itself has begun: a screen turned now must not come back with a Save for the same document. */
    private var writing = false

    /** When the step on screen was shown: the second half of a double tap on Next must not land on Save. 0: none has changed. */
    private var stepShownAt = 0L

    /**
     * The phone in the box was typed by the owner, not filled in with a picked customer
     * ([InvoiceFormRules.phoneAfterPick]). [fillingPhone] is true while the app itself writes the box.
     */
    private var phoneByHand = false
    private var fillingPhone = false

    /** The app's own writing of the phone box: not something the owner typed. */
    private fun fillPhone(phone: String) {
        fillingPhone = true
        etPhone.letIn(phone)
        etPhone.setText(phone)
        fillingPhone = false
        phoneByHand = false
    }

    /** The due date's button as [dueDate] stands: the date, or the invitation when there is none. */
    private fun showDue() {
        val due = dueDate
        btnDue.text = if (due != null) getString(R.string.due_date_set, Format.dateOnly(due)) else getString(R.string.invoice_due_date_hint)
        btnDue.setTextColor(ContextCompat.getColor(this, if (due != null) R.color.ink else R.color.text_muted))
    }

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
    private lateinit var pbLoading: ProgressBar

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
    private val templatePagerAdapter = TemplatePagerAdapter(templateIds.size)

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
        val batch: AutoCompleteTextView,
        /** The rate with its label: hidden together where no price is printed. */
        val rateBox: View,
        val remove: View,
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

    /** One account in the customer box's list. ArrayAdapter searches its text and the box shows it: the name alone. */
    private class PartyRow(val party: PartyWithBalance) {
        override fun toString(): String = party.name
    }

    /** The accounts with the phone under the name, so two with one name can be told apart. */
    private inner class PartyRows(parties: List<PartyWithBalance>) :
        ArrayAdapter<PartyRow>(this@InvoiceEditorActivity, R.layout.item_suggestion, R.id.tvSuggestion, parties.map { PartyRow(it) }) {
        override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
            val view = convertView ?: layoutInflater.inflate(R.layout.item_suggestion, parent, false)
            val party = getItem(position)?.party
            view.findViewById<TextView>(R.id.tvSuggestion).text = party?.name.orEmpty()
            val phone = party?.phone?.trim().orEmpty()
            view.findViewById<TextView>(R.id.tvSuggestionSub).apply {
                visibility = if (phone.isEmpty()) View.GONE else View.VISIBLE
                text = if (phone.isEmpty()) "" else Format.ltr(phone)
            }
            return view
        }
    }

    /** Offer the loaded products on one row's name box. */
    private fun offerProducts(row: Row) {
        if (productSuggestions.isNotEmpty()) SmartSuggest.attach(row.name, productSuggestions)
    }

    /** The batches in stock of the product this line names, offered as its batch box is entered; anything may be typed. */
    private fun offerBatches(row: Row) {
        row.batch.setOnFocusChangeListener { _, here ->
            val name = row.name.text.toString().trim()
            if (!here || name.isEmpty()) return@setOnFocusChangeListener
            lifecycleScope.launch {
                val known = withContext(Dispatchers.IO) {
                    runCatching { dao.liveProductByName(name)?.let { com.innovation313.roshankhata.data.Fefo.options(dao, it) } }.getOrNull().orEmpty()
                }.filter { it.remaining > 0 }.mapNotNull { it.batchNumber?.trim()?.takeIf { b -> b.isNotEmpty() } }.distinct()
                row.batch.setAdapter(ArrayAdapter(this@InvoiceEditorActivity, R.layout.item_suggestion, R.id.tvSuggestion, known))
                if (known.isNotEmpty() && row.batch.isFocused && row.batch.text.isNullOrBlank()) row.batch.showDropDown()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_invoice_editor)
        // Turned while its document was being written: the write goes on by itself (a failure is said by AppScope).
        if (savedInstanceState?.getBoolean(STATE_WRITING) == true) { finish(); return }
        onBackPressedDispatcher.addCallback(this, stepBack)
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        setSupportActionBar(findViewById<Toolbar>(R.id.toolbar))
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
        pbLoading = findViewById(R.id.pbPreviewLoading)
        templatePagerAdapter.names = templateIds.indices.map { designName(it).first }
        vpTemplates.adapter = templatePagerAdapter
        // A page whose picture arrives is shown at once, not cross-faded over its own blank.
        (vpTemplates.getChildAt(0) as? androidx.recyclerview.widget.RecyclerView)?.itemAnimator = null
        vpTemplates.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                showTemplatePosition(position)
                refreshBack()
                // After the scroll that brought the page: its picture and its neighbours', and the far ones let go.
                vpTemplates.post { if (step == 3 && !isDestroyed) drawDesigns() }
            }
        })
        buildDesignStrip()
        showTemplatePosition(0)

        btnDate.text = getString(R.string.invoice_date_set, Format.dateOnly(invoiceDate))
        btnDate.setOnClickListener {
            pickDate(invoiceDate) {
                invoiceDate = it
                btnDate.text = getString(R.string.invoice_date_set, Format.dateOnly(it))
                refreshBack()
            }
        }
        btnDue.setOnClickListener {
            // A due date once picked could never be taken off again (22 Dec 2026): the picker's third button does it.
            val clear: (() -> Unit)? = if (dueDate == null) null else ({ dueDate = null; showDue(); refreshBack() })
            pickDate(dueDate ?: invoiceDate, onClear = clear) {
                if (InvoiceFormRules.dueBeforeBill(it, invoiceDate)) {
                    Toast.makeText(this, R.string.due_before_bill, Toast.LENGTH_LONG).show()
                } else {
                    dueDate = it
                    showDue()
                    refreshBack()
                }
            }
        }
        // The draft holds these as well, so Android's own copy is not kept: put back after onCreate, it would read as
        // a phone the owner had just typed by hand.
        listOf(etCustomer, etPhone, etInvoiceNumber).forEach { it.isSaveEnabled = false }
        etPhone.doAfterTextChanged {
            if (!fillingPhone) phoneByHand = true
            refreshBack()
        }
        etCustomer.doAfterTextChanged { refreshBack() }
        etInvoiceNumber.doAfterTextChanged { refreshBack() }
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
        // Larger text (BC-2561): the two dates one under the other, the count over the total, the words over the designs.
        val fit = com.innovation313.roshankhata.ui.TextFit
        fit.stackWhenTight(btnDate.parent as LinearLayout, CARD_SIDES_DP, DATE_DP)
        fit.stackLineWhenLarge(tvItemsCount)
        fit.stackLineWhenLarge(findViewById(R.id.tvDesignsTap))
        roomWhileTyping()

        lifecycleScope.launch {
            // Customers first, as an invoice is nearly always for one; suppliers stay in the list below them.
            val parties = dao.partiesWithBalanceOnce().sortedWith(compareByDescending<PartyWithBalance> { it.isCustomer }.thenBy { it.name.lowercase() })
            etCustomer.setAdapter(PartyRows(parties))
            etCustomer.setOnItemClickListener { list, _, position, _ ->
                val picked = (list.getItemAtPosition(position) as? PartyRow)?.party ?: return@setOnItemClickListener
                if (etCustomer.text.toString() != picked.name) { etCustomer.letIn(picked.name); etCustomer.setText(picked.name, false) }
                // The picked customer's own phone, found by his id, or none: the last customer's stayed, and his bill
                // went to that number (22 Dec 2026). A number typed by hand stays.
                val now = etPhone.text.toString()
                val phone = InvoiceFormRules.phoneAfterPick(now, phoneByHand, PartyPick.resolve(parties, picked.name, picked.id))
                if (phone != now) fillPhone(phone)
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
            lifecycleScope.launch {
                loadForEditing(editId)
                opened(savedInstanceState)
                savedInstanceState?.getString(STATE_DRAFT)?.let { restoreDraft(it) }
                refreshBack()
            }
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
                opened(savedInstanceState)
                restoreDraft(draft)
                refreshBack()
            } else if (fromEntry != null) {
                lifecycleScope.launch { loadFromEntry(fromEntry); opened(savedInstanceState) }
            } else if (pasted != null) {
                lifecycleScope.launch { loadFromPaste(pasted, announce = savedInstanceState == null); opened(savedInstanceState) }
            } else {
                addRow()
                showStep(1)
                opened(savedInstanceState)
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
            editing -> getString(R.string.edit) dot kindWord(kind)
            else -> kindWord(kind)
        }
        findViewById<MaterialButton>(R.id.btnMoreOptions).visibility =
            if ((prices && InvoiceFeatureSettings.anyOptionalFieldEnabled(this)) || InvoiceFeatureSettings.noteEnabled(this)) View.VISIBLE else View.GONE
        findViewById<View>(R.id.tvInvoiceKhataNote).visibility = if (kind == DocKind.INVOICE) View.VISIBLE else View.GONE
        rows.forEach { applyKind(it) }
        refreshTotals()
    }

    /** What this document opened with: a rebuilt screen's own record of it, else the screen as it now stands. */
    private fun opened(state: Bundle?) {
        openedWith = state?.getString(STATE_OPENED) ?: draftJson(place = false)
        refreshBack()
    }

    /** Whether anything differs from the document as it opened (false until it has opened). */
    private fun typed(): Boolean = openedWith?.let { it != draftJson(place = false) } ?: false

    /** A row's rate box only where prices are printed. */
    private fun applyKind(row: Row) {
        row.rateBox.visibility = if (prices) View.VISIBLE else View.GONE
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
            etCustomer.letIn(party.name)
            etCustomer.setText(party.name)
            party.phone?.takeIf { it.isNotBlank() }?.let { fillPhone(it) }
        }
        sourceEntryId = entry.id
        invoiceDate = entry.timestamp
        btnDate.text = getString(R.string.invoice_date_set, Format.dateOnly(invoiceDate))
        val sold = dao.itemsOfEntry(entryId)
        val goods = EntryInvoice.rows(entry, sold, EntryInvoice.batches(dao, entry, sold))
        goods.forEach { addRow(it) }
        // What was agreed for the whole sale, where it is not the goods' own sum: a discount or an added line (BC-3054).
        val agreed = EntryInvoice.agreed(Invoice(customerName = ""), entry, sold, goods, getString(R.string.invoice_rounding_note))
        discountAmount = agreed.discountAmount
        chargeLabel = agreed.additionalChargeLabel
        chargeAmount = agreed.additionalChargeAmount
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
        val read = com.innovation313.roshankhata.data.OrderPaste.read(text, products)
        val lines = read.lines
        if (lines.isEmpty()) addRow()
        else lines.forEach { l -> addRow(InvoiceItem(invoiceId = 0, itemName = l.name, quantity = l.quantity, unit = l.unit, rate = l.rate)) }
        showStep(1)
        if (!announce || isFinishing || isDestroyed) return
        // What made no line is shown to be read, not lost with a passing word (BC-3166).
        if (lines.isNotEmpty() && read.leftOut.isNotEmpty()) MaterialAlertDialogBuilder(this)
            .setMessage(getString(R.string.order_paste_check) + "\n\n" + getString(R.string.order_paste_left_out) + "\n" + read.leftOut.joinToString("\n") { Format.isolate(it) })
            .setPositiveButton(R.string.ok, null)
            .show()
        else Toast.makeText(this, if (lines.isEmpty()) R.string.order_paste_none else R.string.order_paste_check, Toast.LENGTH_LONG).show()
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
            Toast.makeText(this, if (invoice.status == DocStatus.CONVERTED) R.string.doc_locked else R.string.doc_already_gone, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val items = dao.invoiceItems(id)
        editingInvoiceId = id
        loaded = invoice
        kind = invoice.kind
        applyKind()

        etCustomer.letIn(invoice.customerName)
        etCustomer.setText(invoice.customerName)
        fillPhone(invoice.customerPhone.orEmpty())
        etInvoiceNumber.letIn(invoice.invoiceNumber)
        etInvoiceNumber.setText(invoice.invoiceNumber)
        invoiceDate = invoice.invoiceDate
        btnDate.text = getString(R.string.invoice_date_set, Format.dateOnly(invoiceDate))
        dueDate = invoice.dueDate
        showDue()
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

    /** The arrow is the same way out as Back: a step back first, and typing is asked about before it is thrown away. */
    override fun onSupportNavigateUp(): Boolean {
        goBack()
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
     * instead, and it is enabled only while there is an earlier step to return to or
     * something typed to ask about, so predictive back (13+) knows when Back will leave the screen.
     */
    private val stepBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = goBack()
    }

    private fun refreshBack() {
        stepBack.isEnabled = step > 1 || saving || typed()
    }

    // ---------- Steps ----------

    private fun showStep(which: Int) {
        val turned = which != step
        if (turned) stepShownAt = android.os.SystemClock.elapsedRealtime()
        step = which
        refreshBack()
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

        if (turned) {
            // A step opens at its own top (BC-2840, 23 Dec 2026): the three share one page, and after a long list of goods
            // the designs opened part way down. Nothing is typed on the design step, so the keyboard leaves its room.
            findViewById<View>(R.id.editorScroll).scrollTo(0, 0)
            if (which == 3) (getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
                ?.hideSoftInputFromWindow(stepDesign.windowToken, 0)
        }
        if (which == 3) renderAllPreviews()
    }

    private fun goBack() {
        // While it is being written the screen waits: it closes by itself once the document is in the book.
        if (saving) return
        if (step > 1) { showStep(step - 1); return }
        if (!typed()) { finish(); return }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.form_discard_title)
            .setMessage(R.string.form_discard_msg)
            .setNegativeButton(R.string.bp_leave_keep, null)
            .setPositiveButton(R.string.bp_leave_discard) { _, _ -> finish() }
            .show()
    }

    /** Next refuses to move on until the step it is leaving actually has what it needs. */
    private fun goNext() {
        // Next and Save are one button: a double tap on step 2 saved the document with its design never seen.
        if (saving || InvoiceFormRules.tapTooSoon(android.os.SystemClock.elapsedRealtime(), stepShownAt)) return
        when (step) {
            1 -> {
                if (etCustomer.text.toString().trim().isEmpty()) {
                    customerMissing()
                    return
                }
                if (refusedDueDate()) return
                showStep(2)
            }
            2 -> {
                if (refusedHalfLine()) return
                if (validItems().isEmpty()) {
                    Toast.makeText(this, R.string.invoice_needs_item, Toast.LENGTH_SHORT).show()
                    return
                }
                showStep(3)
            }
            else -> save()
        }
    }

    /** The empty box itself says what it needs, as a half-written line's does; the message at the foot alone was soon gone. */
    private fun customerMissing() {
        etCustomer.error = getString(R.string.invoice_customer_required)
        etCustomer.requestFocus()
        Toast.makeText(this, R.string.invoice_customer_required, Toast.LENGTH_SHORT).show()
    }

    /** A bill date moved past the due date is said on the step that holds both. */
    private fun refusedDueDate(): Boolean {
        if (btnDue.visibility != View.VISIBLE || !InvoiceFormRules.dueBeforeBill(dueDate, invoiceDate)) return false
        Toast.makeText(this, R.string.due_before_bill, Toast.LENGTH_LONG).show()
        return true
    }

    /**
     * A line with something typed but not all of it was left out of the document without a word (22 Dec 2026: "DAP,
     * 3 bags" and no rate). It is said, and its empty box takes the cursor; a wholly blank line is still ignored.
     */
    private fun refusedHalfLine(): Boolean {
        rows.forEachIndexed { i, r ->
            val box = when (missingIn(r)) {
                null -> return@forEachIndexed
                InvoiceFormRules.Missing.NAME -> r.name
                InvoiceFormRules.Missing.QUANTITY -> r.qty
                InvoiceFormRules.Missing.RATE -> r.rate
            }
            val text = Digits.string(resources, R.string.invoice_line_incomplete, i + 1)
            box.error = text
            box.requestFocus()
            Toast.makeText(this, text, Toast.LENGTH_LONG).show()
            return true
        }
        return false
    }

    private fun missingIn(r: Row): InvoiceFormRules.Missing? = InvoiceFormRules.missing(
        r.name.text.toString(), r.qty.text.toString(), Digits.parse(r.qty.text),
        // A batch written on a line with no name is something typed, never dropped in silence.
        r.unit.text.toString() + r.batch.text, r.rate.text.toString(), Digits.parse(r.rate.text), prices
    )

    // ---------- Items ----------

    private fun addRow(existing: InvoiceItem? = null) {
        val v = layoutInflater.inflate(R.layout.item_invoice_editor_row, itemRows, false)
        val fit = com.innovation313.roshankhata.ui.TextFit
        fit.relax(v)
        // Larger text: the three boxes one under the other, and the line's total under its sum (BC-2561).
        fit.stackWhenTight(v.findViewById<View>(R.id.rowRateBox).parent as LinearLayout, CARD_SIDES_DP)
        fit.stackLineWhenLarge(v.findViewById(R.id.tvRowCalc))
        val row = Row(
            v,
            v.findViewById(R.id.etRowName),
            v.findViewById(R.id.etRowQty),
            v.findViewById(R.id.etRowUnit),
            v.findViewById(R.id.etRowRate),
            v.findViewById(R.id.etRowBatch),
            v.findViewById(R.id.rowRateBox),
            v.findViewById(R.id.btnRemoveRow),
            v.findViewById(R.id.tvRowNumber),
            v.findViewById(R.id.rowTotalLine),
            v.findViewById(R.id.tvRowCalc),
            v.findViewById(R.id.tvRowTotal)
        )
        // Every row is the same layout, so every row's boxes have the same ids, and Android's own saved state is kept
        // by id: after a turn the last row's text was written over every row and the total changed without a word
        // (22 Dec 2026, P0). The draft above keeps each row by its place; Android must keep none of them. Every box
        // of a row belongs in this list.
        listOf(row.name, row.qty, row.unit, row.rate, row.batch).forEach { it.isSaveEnabled = false }
        if (existing != null) {
            row.name.letIn(existing.itemName)
            row.name.setText(existing.itemName, false)
            row.qty.setText(Format.plain(existing.quantity))
            UnitWords.label(existing.unit).let { row.unit.letIn(it); row.unit.setText(it) }
            row.rate.setText(Format.plain(existing.rate))
            row.batch.letIn(existing.batchNumber.orEmpty()); row.batch.setText(existing.batchNumber.orEmpty(), false)
        }
        row.remove.setOnClickListener {
            // The last row stays, emptied: with none at all there is nothing to type into.
            if (rows.size == 1) {
                listOf(row.name, row.qty, row.unit, row.rate, row.batch).forEach { box -> box.setText(""); box.error = null }
            } else {
                itemRows.removeView(v)
                rows.remove(row)
                renumberRows()
                refreshTotals()
            }
        }
        offerBatches(row)
        // Every keystroke in these three changes the line and the total.
        listOf(row.name, row.qty, row.unit, row.rate, row.batch).forEach { field ->
            field.doAfterTextChanged {
                refreshRow(row)
                refreshTotals()
            }
        }
        // Next on a line's last box goes on to the line below, and from the last line makes a new one.
        val last = row.batch
        last.setOnEditorActionListener { _, action, _ ->
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_NEXT) return@setOnEditorActionListener false
            if (missingIn(row) != null || row.name.text.isNullOrBlank()) return@setOnEditorActionListener false
            if (rows.lastOrNull() === row) addRow()
            rows.getOrNull(rows.indexOf(row) + 1)?.name?.requestFocus() ?: false
        }
        offerProducts(row)
        applyKind(row)
        rows.add(row)
        itemRows.addView(v)
        renumberRows()
        refreshRow(row)
        refreshTotals()
    }

    /**
     * While the keyboard is up on a small phone, or at the largest text, the header and the bars below left less than one
     * box to type in (BC-2561): the bars below go until the keyboard does. Not on a screen with room for a box.
     */
    private fun roomWhileTyping() {
        val bars = findViewById<View>(R.id.bottomBar)
        val form = findViewById<View>(R.id.editorScroll)
        val least = (TYPING_ROOM_DP * resources.displayMetrics.density).toInt()
        val root = form.parent as View
        form.viewTreeObserver.addOnGlobalLayoutListener {
            val insets = androidx.core.view.ViewCompat.getRootWindowInsets(form) ?: return@addOnGlobalLayoutListener
            val typing = insets.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())
            if (typing && bars.visibility == View.VISIBLE && form.height < least) {
                bars.visibility = View.GONE
                form.post { com.innovation313.roshankhata.ui.KeyboardFollow.reveal(root) }
            } else if (!typing && bars.visibility != View.VISIBLE) bars.visibility = View.VISIBLE
        }
    }

    private fun renumberRows() {
        rows.forEachIndexed { i, r -> r.number.text = (i + 1).toString(); nameRemove(r) }
    }

    /** The bin says which line it takes away. */
    private fun nameRemove(r: Row) {
        r.remove.contentDescription = getString(R.string.cd_remove_item, r.name.text.toString().trim().ifEmpty { r.number.text.toString() })
    }

    /**
     * The line's own sum under its fields — "55 gg × 33" and "Rs 1,815" —
     * shown as soon as there is a quantity and a rate to multiply. Uses
     * InvoiceItem.lineTotal, the same figure the PDF prints for the line.
     */
    private fun refreshRow(r: Row) {
        nameRemove(r)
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
        refreshBack()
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
            rate = rate,
            batchNumber = r.batch.text.toString().trim().ifEmpty { null }
        )
    }

    // ---------- The draft, and its preview on step 3 ----------

    /** The saved design until the pager has been turned to it, then the page showing. */
    private fun templateId(): Int =
        pendingTemplateId ?: templateIds.getOrElse(vpTemplates.currentItem) { templateIds.first() }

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
        val fit = com.innovation313.roshankhata.ui.TextFit
        fit.relax(view)
        // Larger text (BC-2561): the charge's name over its amount, "received" over its two buttons, each sum over its words.
        fit.stackWhenTight(view.findViewById<View>(R.id.etChargeAmount).parent as LinearLayout, SHEET_SIDES_DP)
        fit.stackWhenTight(view.findViewById<View>(R.id.btnReceivedFull).parent as LinearLayout, SHEET_SIDES_DP)
        for (sum in listOf(R.id.tvSumItems, R.id.tvSumDiscount, R.id.tvSumTax, R.id.tvSumCharge, R.id.tvSumTotal, R.id.tvSumReceived, R.id.tvSumBalance))
            fit.stackLineWhenLarge((view.findViewById<View>(sum).parent as LinearLayout).getChildAt(0))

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
        etChargeLabel.letIn(chargeLabel)
        etChargeLabel.setText(chargeLabel.orEmpty())
        etChargeAmount.setText(chargeAmount?.let { Format.plain(it) } ?: "")
        etReceived.setText(receivedAmount?.let { Format.plain(it) } ?: "")
        etNote.letIn(note)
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
            // Not on a phone on its side: the pad and Apply took the whole height and no box was left in sight.
            usesPad = { resources.configuration.screenHeightDp >= SHORT_DP && (it !== etDiscount || inMoney()) },
            // The round-off charge may be a minus (M71): shown as typed, never refused (BC-1412).
            signed = setOf(etChargeAmount)
        )
        // In % the phone's keyboard comes back for the discount: its number
        // pad with the decimal point, as before. setRawInputType keeps the box's
        // own characters (DecimalBoxes: the pad's, and the comma where it marks the fraction); inputType = would not.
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
            // "17%" beside the % switch is seventeen, as in every per cent box (Calc.evalPercent); it was read as no discount.
            else com.innovation313.roshankhata.ui.Calc.evalPercent(etDiscount.text.toString())

        /** What the invoice would be with the sheet as it stands, before Apply. */
        fun trial(): Invoice {
            val base = draft()
            val disc = if (useDiscount) discountValue() else null
            val charge = if (useCharge) com.innovation313.roshankhata.ui.CalcPad.signedFigure(etChargeAmount.text) else base.additionalChargeAmount
            val label = if (useCharge) InvoiceFormRules.chargeLabel(etChargeLabel.text.toString(), charge, getString(R.string.invoice_feature_extra_charge)) else base.additionalChargeLabel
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

        // The cross, Back and a swipe threw the typed discount, tax and received away in silence (22 Dec 2026).
        // Not cancelable, so Material's own Back does not close it either; the callback below is the way out.
        fun held(): List<String> = listOf(etDiscount, etTax, etChargeLabel, etChargeAmount, etReceived, etNote)
            .map { it.text.toString() } + kind.checkedButtonId.toString()
        val heldAtOpen = held()
        fun leaveSheet() {
            if (held() == heldAtOpen) { sheet.dismiss(); return }
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.form_discard_title)
                .setMessage(R.string.form_discard_msg)
                .setNegativeButton(R.string.bp_leave_keep, null)
                .setPositiveButton(R.string.bp_leave_discard) { _, _ -> sheet.dismiss() }
                .show()
        }
        sheet.setCancelable(false)
        sheet.behavior.isDraggable = false
        sheet.onBackPressedDispatcher.addCallback(object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = leaveSheet()
        })
        com.innovation313.roshankhata.ui.DialogLife.bind(this, sheet)
        view.findViewById<View>(R.id.btnMoreClose).setOnClickListener { leaveSheet() }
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
                chargeAmount = com.innovation313.roshankhata.ui.CalcPad.signedFigure(etChargeAmount.text)
                // An amount with no name used to be dropped: 500 of freight lost from the bill (22 Dec 2026).
                chargeLabel = InvoiceFormRules.chargeLabel(etChargeLabel.text.toString(), chargeAmount, getString(R.string.invoice_feature_extra_charge))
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
            // The names grow with the text; the pictures do not.
            val large = resources.configuration.fontScale.coerceIn(1f, 1.8f)
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER_HORIZONTAL
                isClickable = true
                isFocusable = true
                contentDescription = title
                sayButton(this)
                layoutParams = LinearLayout.LayoutParams((78 * dp * large).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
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
                maxLines = if (large > 1f) 3 else 2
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
                setTextColor(androidx.core.content.ContextCompat.getColorStateList(context, R.color.type_tab_text))
                // Drawn 40dp high as before, touched over 48.
                background = android.graphics.drawable.InsetDrawable(
                    androidx.core.content.ContextCompat.getDrawable(context, R.drawable.bg_filter_chip), 0, (4 * dp).toInt(), 0, (4 * dp).toInt())
                gravity = android.view.Gravity.CENTER
                minHeight = (48 * dp).toInt()
                setPadding((14 * dp).toInt(), 0, (14 * dp).toInt(), 0)
                isClickable = true
                isFocusable = true
                isSelected = i == 0
                sayButton(this)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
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

    /** A drawn cell read as the button it is; TalkBack says "selected" from isSelected by itself. */
    private fun sayButton(v: View) = androidx.core.view.ViewCompat.setAccessibilityDelegate(v, object : androidx.core.view.AccessibilityDelegateCompat() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: androidx.core.view.accessibility.AccessibilityNodeInfoCompat) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.className = android.widget.Button::class.java.name
        }
    })

    /** [picture] shrunk to the size of the row of small pictures. */
    private fun small(picture: android.graphics.Bitmap): android.graphics.Bitmap? {
        if (picture.width <= 0) return null
        val w = (72 * resources.displayMetrics.density).toInt()
        val h = (picture.height.toLong() * w / picture.width).toInt().coerceAtLeast(1)
        return android.graphics.Bitmap.createScaledBitmap(picture, w, h, true)
    }

    /** One design's small picture in the row above the preview. */
    private fun fillThumb(index: Int, picture: android.graphics.Bitmap?) {
        val frame = (designStrip.getChildAt(index) as? LinearLayout)?.getChildAt(0) as? android.widget.FrameLayout ?: return
        (frame.getChildAt(0) as? ImageView)?.setImageBitmap(picture)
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
    }

    /** The preview's scale: the screen's width over A4's 595 points, never more than 2, never below 1. */
    private fun previewScale(): Float = (resources.displayMetrics.widthPixels / 595f).coerceIn(1f, 2f)

    /** What the previews are drawn from, taken when the design step is shown. */
    private var drawing: Pair<Invoice, List<InvoiceItem>>? = null
    /** The pages drawn full-size, and the designs whose small picture is drawn, for [drawing]. */
    private val drawnFull = mutableSetOf<Int>()
    private val drawnSmall = mutableSetOf<Int>()
    /** One design at a time: they are all written to the same file on their way to a picture. */
    private val drawLock = kotlinx.coroutines.sync.Mutex()

    /**
     * The design step's pictures, drawn again from the document as it now stands (it may have been edited, or the
     * shop's details changed, since they were last drawn). The old ones stay on screen until each new one is ready.
     */
    private fun renderAllPreviews() {
        // The saved design's page first, so it is the one drawn first (the pager holds every page from the start).
        pendingTemplateId?.let { id ->
            vpTemplates.setCurrentItem(templateIds.indexOf(id).coerceAtLeast(0), false)
            pendingTemplateId = null
        }
        renderJob?.cancel()
        renderJob = null
        drawnFull.clear()
        drawnSmall.clear()
        drawing = draft() to validItems()
        pbLoading.visibility = View.VISIBLE
        drawDesigns()
    }

    /**
     * Draws what is wanted, one design at a time (22 Dec 2026: all ten were drawn before the first was shown, and ten
     * full pictures, about 8 MB each, were kept): the page showing, then its neighbours, then only a small picture of
     * each other design ([InvoiceFormRules.nextDesign]). A page further away lets its full picture go and shows its
     * small one. Asked again when the page turns; a round still at work picks the new page up by itself.
     */
    private fun drawDesigns() {
        val (base, items) = drawing ?: return
        for (i in templateIds.indices) if (!InvoiceFormRules.keptFull(i, vpTemplates.currentItem)) {
            // Not yet drawn small: its old picture stays until it is.
            if (i in drawnSmall) templatePagerAdapter.setPage(i, null)
            drawnFull.remove(i)
        }
        if (renderJob?.isActive == true) return
        renderJob = lifecycleScope.launch {
            while (true) {
                val index = InvoiceFormRules.nextDesign(vpTemplates.currentItem, templateIds.size, drawnFull, drawnSmall) ?: break
                val (page, thumb) = drawLock.withLock {
                    withContext(Dispatchers.IO) {
                        val page = InvoicePdfExport.renderPreviewBitmap(
                            this@InvoiceEditorActivity, base.copy(templateId = templateIds[index]), items, scale = previewScale()
                        )
                        page to page?.let { small(it) }
                    }
                }
                if (isFinishing || isDestroyed) return@launch
                // A design that could not be drawn counts as done, else it would be tried for ever.
                drawnSmall += index
                templatePagerAdapter.setSmall(index, thumb)
                fillThumb(index, thumb)
                val near = InvoiceFormRules.keptFull(index, vpTemplates.currentItem)
                if (near) drawnFull += index
                templatePagerAdapter.setPage(index, if (near) page else null)
                if (index == vpTemplates.currentItem) pbLoading.visibility = View.GONE
            }
            pbLoading.visibility = View.GONE
        }
    }

    // ---------- Save ----------

    private fun save() {
        if (saving) return
        // Changing an invoice already written is changing the book (21 Oct 2026, the critical review).
        if (intent.getLongExtra(EXTRA_INVOICE_ID, -1L) > 0 &&
            !com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { save() }) return
        val items = validItems()
        val invoice = draft()

        if (invoice.customerName.isEmpty()) {
            showStep(1)
            customerMissing()
            return
        }
        if (rows.any { missingIn(it) != null }) {
            showStep(2)
            refusedHalfLine()
            return
        }
        if (items.isEmpty()) {
            showStep(2)
            Toast.makeText(this, R.string.invoice_needs_item, Toast.LENGTH_SHORT).show()
            return
        }

        // From here until it is written or refused, a second tap does nothing (a flag, not a disabled button: a
        // disabled Material button turns grey, lesson 10).
        saving = true
        refreshBack()
        val number = invoice.invoiceNumber
        // A number the owner typed that another document already has is asked about; a blank one is given by the save,
        // and an edited document's own number is its own.
        if (number.isEmpty() || number == loaded?.invoiceNumber) { write(invoice, items); return }
        lifecycleScope.launch {
            // Not read is not "not used" (BC-3059): the save waits and says so, or two documents carry one number unasked.
            val used = withContext(Dispatchers.IO) { runCatching { dao.invoiceNumberUsed(number) > 0 }.getOrNull() }
            if (used == null) {
                Toast.makeText(this@InvoiceEditorActivity, R.string.read_failed, Toast.LENGTH_LONG).show()
                saveOver()
                return@launch
            }
            if (!used) { write(invoice, items); return@launch }
            MaterialAlertDialogBuilder(this@InvoiceEditorActivity)
                .setMessage(getString(R.string.doc_number_used, Format.ltr(number)))
                .setNegativeButton(R.string.cancel) { _, _ -> saveOver() }
                .setPositiveButton(R.string.save) { _, _ -> write(invoice, items) }
                .setOnCancelListener { saveOver() }
                .show()
        }
    }

    /** Refused, failed or taken back: Save may be tapped again. */
    private fun saveOver() {
        saving = false
        writing = false
        refreshBack()
    }

    private fun write(invoice: Invoice, items: List<InvoiceItem>) {
        val editId = editingInvoiceId
        writing = true
        AppScope.launch {
            var number = invoice.invoiceNumber
            // A document no longer live is refused by the DAO (DocRefused): said in the owner's words, the
            // screen left open; any other failure is AppScope's "not saved", and Save can be tapped again.
            val refused = try {
                if (editId != null) dao.updateInvoiceWithItems(invoice.copy(id = editId), items)
                else {
                    val id = dao.saveInvoiceWithItems(invoice, items)
                    // The number a blank one was given, for the word "Saved"; not reading it is not a failed save.
                    if (number.isEmpty()) number = runCatching { dao.getInvoice(id)?.invoiceNumber }.getOrNull().orEmpty()
                }
                null
            } catch (e: DocRefused) {
                e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { saveOver() }
                throw e
            }
            withContext(Dispatchers.Main) {
                if (isFinishing || isDestroyed) return@withContext
                if (refused != null) {
                    saveOver()
                    val key = DocActions.refusalWordKey(refused.why)
                    val text = if (key != null) getString(WordIds.string(key)) else getString(R.string.action_failed_detail, refused.message ?: refused.why.name)
                    Toast.makeText(this@InvoiceEditorActivity, text, Toast.LENGTH_LONG).show()
                    MaterialAlertDialogBuilder(this@InvoiceEditorActivity).setTitle(R.string.documents_title).setMessage(text).setPositiveButton(R.string.ok, null).show()
                    return@withContext
                }
                val said = getString(R.string.doc_saved, (kindWord(invoice.kind) + " " + Format.ltr(number)).trim())
                Toast.makeText(this@InvoiceEditorActivity, said, Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    /** [onClear] given, the picker's third button (Today otherwise) takes the date off. */
    private fun pickDate(current: Long, onClear: (() -> Unit)? = null, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = current }
        val picker = BrandDatePickerDialog(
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
        )
        picker.show()
        if (onClear != null) picker.getButton(android.content.DialogInterface.BUTTON_NEUTRAL)?.apply {
            setText(R.string.no_due_date)
            visibility = View.VISIBLE
            setOnClickListener { onClear(); picker.dismiss() }
        }
    }
}
