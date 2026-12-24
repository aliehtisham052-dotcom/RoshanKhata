package com.innovation313.roshankhata


import com.innovation313.roshankhata.data.choices

import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.saidOn

import com.innovation313.roshankhata.ui.ChoiceSheet
import com.innovation313.roshankhata.data.UnitWords
import com.innovation313.roshankhata.data.TradeVocab
import android.content.Intent
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.ui.SeasonText
import com.innovation313.roshankhata.data.SeasonBook
import com.innovation313.roshankhata.data.TradeFeatures
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.written
import com.innovation313.roshankhata.data.BatchOption
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.BillPhoto
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.EntryItem
import com.innovation313.roshankhata.data.InvoicePdfExport
import com.innovation313.roshankhata.data.ProductName
import com.innovation313.roshankhata.ui.SmartSuggest
import com.innovation313.roshankhata.ui.attach
import com.innovation313.roshankhata.ui.asSuggestions
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.withStarters
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.DateTimeField
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.putWhole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.innovation313.roshankhata.data.Digits

/**
 * Shows a single ledger entry as a shareable payment receipt, and lets the
 * owner edit the amount/note, share the receipt as an image, or delete it.
 *
 * Everything stays on the device: the shared image is written to the app's
 * cache and handed to the chooser via FileProvider — nothing is uploaded.
 */
class EntryDetailActivity : BaseActivity() {

    companion object {
        const val EXTRA_ENTRY_ID = "entry_id"
        const val EXTRA_PARTY_NAME = "party_name"

        private const val STATE_EDIT_EXTRAS = "edit_entry_extras"
        private const val X_TIME = "time"
        private const val X_BATCH_PICKED = "batch_picked"
        private const val X_BATCH = "batch"
        private const val X_METHOD = "method"
        private const val X_SIG_CHANGED = "sig_changed"
        private const val X_SIG_FILE = "sig_file"
    }

    private var entryId: Long = 0
    private var partyName: String = ""
    private var entry: LedgerEntry? = null
    /** This entry's goods lines, in order. Empty for a money-only entry. */
    private var items: List<EntryItem> = emptyList()

    /** The Edit entry form while open (M90, 8 Nov 2026): its text boxes survive a rotation, dark mode or a killed process. */
    private val editDraft = com.innovation313.roshankhata.ui.FormDraft("edit_entry_form")
    private var editReopen: com.innovation313.roshankhata.ui.FormDraft.Saved? = null

    /**
     * What the open Edit form holds besides its boxes (22 Dec 2026): the day, the batch, the way of paying and the
     * signature. Turned with a corrected date, the form came back with the old one and Save wrote it.
     */
    private var editExtras: (() -> Bundle)? = null
    private var editExtrasReopen: Bundle? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        editDraft.save(outState)
        // As the draft itself: not while the form is being written, or it would open again over its own row.
        if (!editDraft.writing) editExtras?.let { outState.putBundle(STATE_EDIT_EXTRAS, it()) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        editReopen = editDraft.saved(savedInstanceState)
        editExtrasReopen = savedInstanceState?.getBundle(STATE_EDIT_EXTRAS)
        setContentView(R.layout.activity_entry_detail)
        // With large text "Change" goes under the season and the kind, not beside them (lesson 58).
        for (id in listOf(R.id.tvSeason, R.id.tvKind)) com.innovation313.roshankhata.ui.TextFit.stackLineWhenLarge(findViewById(id))

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        entryId = intent.getLongExtra(EXTRA_ENTRY_ID, 0)
        partyName = intent.getStringExtra(EXTRA_PARTY_NAME).orEmpty()

        // The receipt is the shop's paper, so it carries the shop's name
        // (13 Oct); the app's name only until the owner has entered one.
        findViewById<TextView>(R.id.tvBusinessName).text = receiptShop()

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }
        // An entry a bill, plan, cheque or ticket wrote is changed there, not here (21 Oct 2026).
        findViewById<ImageButton>(R.id.btnDelete).setOnClickListener { com.innovation313.roshankhata.ui.LinkedEntry.check(this, com.innovation313.roshankhata.data.KhataDatabase.get(this).khataDao(), entryId) { confirmDelete() } }
        findViewById<MaterialButton>(R.id.btnEdit).setOnClickListener { com.innovation313.roshankhata.ui.LinkedEntry.check(this, com.innovation313.roshankhata.data.KhataDatabase.get(this).khataDao(), entryId) { showEditDialog() } }
        receiptReady(false)
        findViewById<MaterialButton>(R.id.btnShare).setOnClickListener { shareReceipt() }
        findViewById<MaterialButton>(R.id.btnPrint).setOnClickListener { printReceipt() }
        // The customer's signature (6 Oct). A helper's phone shows it but cannot take one.
        findViewById<MaterialButton>(R.id.btnSignature).apply {
            visibility = if (com.innovation313.roshankhata.data.ViewerMode.isOn(this@EntryDetailActivity)) View.GONE else View.VISIBLE
            setOnClickListener { takeSignature() }
        }
        showSignature()

        load()
    }

    /**
     * Back from the invoice editor: if an invoice was saved for this sale,
     * the button must now open it rather than start a second one.
     */
    private var seenOnce = false
    override fun onResume() {
        super.onResume()
        if (seenOnce) load() else seenOnce = true
    }

    /**
     * "Season: Rabi 2026-27 (from date) · Change" on a sale (2 Oct). The
     * choice is the season by date, the one before or after it; picking the
     * date's own clears the override so a later date change still follows.
     */
    private fun renderSeason(e: LedgerEntry) {
        val row = findViewById<View>(R.id.rowSeason)
        if (!e.isGiven || e.isDeleted || !TradeFeatures.seasons(this)) { row.visibility = View.GONE; return }
        row.visibility = View.VISIBLE
        // A helper's read-only phone reads it and is offered no change (R2a-42, BC-3113).
        findViewById<View>(R.id.btnSeason).visibility = if (com.innovation313.roshankhata.data.ViewerMode.isOn(this)) View.GONE else View.VISIBLE
        val byDate = SeasonBook.seasonOf(e.timestamp)
        val own = SeasonBook.Season.fromKey(e.season)
        val shown = own ?: byDate
        findViewById<TextView>(R.id.tvSeason).text = getString(
            R.string.season_entry,
            if (own == null) getString(R.string.season_from_date, SeasonText.name(this, shown))
            else SeasonText.name(this, shown)
        )
        findViewById<MaterialButton>(R.id.btnSeason).setOnClickListener {
            val options = listOf(byDate.previous(), byDate, byDate.next())
            val labels = options.map {
                if (it == byDate) getString(R.string.season_from_date, SeasonText.name(this, it))
                else SeasonText.name(this, it)
            }.toTypedArray()
            val choices = labels.map {
                ChoiceSheet.Option(it, icon = R.drawable.ic_tile_season, iconTint = 0, tile = R.color.tile_plans_bg)
            }
            ChoiceSheet.show(this, getString(R.string.season_pick), choices, options.indexOf(shown)) { i ->
                val pick = options[i]
                if (pick == shown) return@show
                val dao = KhataDatabase.get(this).khataDao()
                // It changes a written sale: whoever may change the book, or a PIN, as its kind and its advice and as on the computer.
                com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) {
                    // On AppScope (22 Dec 2026): Back cannot cancel it, and a write that fails is said, never a crash.
                    AppScope.launch {
                        dao.setEntrySeasonAudited(e.id, if (pick == byDate) null else pick.key)
                        withContext(Dispatchers.Main) { if (!isFinishing && !isDestroyed) load() }
                    }
                }
            }
        }
    }

    /**
     * "Counted as: Opening balance · Change" (schema 45, 16 Nov 2026, the audit's D-02). Shown on an opening balance, and on
     * an entry that could be one (a plain amount: no goods, no loan, nothing another record wrote, not half of a paid-now
     * sale — [EntryKind.refusal]); not on a helper's read-only phone. The change asks EDIT_BOOK (a cashier: a manager's or
     * the owner's PIN) and the DAO writes it in Who did what; an opening balance stays in the balance and is never a sale.
     */
    private fun renderKind(e: LedgerEntry) {
        val row = findViewById<View>(R.id.rowKind)
        row.visibility = View.GONE
        if (e.isDeleted || com.innovation313.roshankhata.data.ViewerMode.isOn(this)) return
        val dao = KhataDatabase.get(this).khataDao()
        val opening = com.innovation313.roshankhata.data.EntryKind.of(e.entryKind) == com.innovation313.roshankhata.data.EntryKind.OPENING
        lifecycleScope.launch {
            val owner = runCatching { dao.entryOwner(e.id) }.getOrNull()
            val could = com.innovation313.roshankhata.data.EntryKind.refusal(e, items.isNotEmpty(), owner) == null
            if (isFinishing || isDestroyed || (!opening && !could)) return@launch
            row.visibility = View.VISIBLE
            findViewById<TextView>(R.id.tvKind).text =
                getString(R.string.entry_kind_line, getString(if (opening) R.string.pdf_stmt_opening else R.string.entry_kind_normal))
            findViewById<MaterialButton>(R.id.btnKind).setOnClickListener {
                val kinds = listOf(com.innovation313.roshankhata.data.EntryKind.NORMAL, com.innovation313.roshankhata.data.EntryKind.OPENING)
                val options = listOf(
                    ChoiceSheet.Option(getString(R.string.entry_kind_normal)),
                    ChoiceSheet.Option(getString(R.string.pdf_stmt_opening))
                )
                ChoiceSheet.show(this@EntryDetailActivity, getString(R.string.entry_kind_title), options, if (opening) 1 else 0,
                    message = getString(R.string.entry_kind_help)) { i ->
                    val to = kinds[i]
                    if (to == com.innovation313.roshankhata.data.EntryKind.shown(e.entryKind)) return@show
                    com.innovation313.roshankhata.ui.AccessUi.allowed(
                        this@EntryDetailActivity, dao, com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK,
                        com.innovation313.roshankhata.ui.AccessUi.what(this@EntryDetailActivity, com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK)
                    ) { by ->
                        lifecycleScope.launch {
                            val refused = runCatching { dao.setEntryKind(e.id, to, allowedBy = by) }.getOrElse { com.innovation313.roshankhata.data.EntryKind.Refusal.LINKED }
                            if (refused != null && !isFinishing && !isDestroyed) {
                                Toast.makeText(this@EntryDetailActivity, R.string.entry_kind_refused, Toast.LENGTH_LONG).show()
                            }
                            load()
                        }
                    }
                }
            }
        }
    }

    /** "Write spray advice" on a sale with goods lines (v25). */
    private fun renderAdvice(e: LedgerEntry) {
        val btn = findViewById<MaterialButton>(R.id.btnAdvice)
        val goods = items.filter { !it.itemName.isNullOrBlank() }
        if (!e.isGiven || e.isDeleted || goods.isEmpty() || !TradeFeatures.sprayAdvice(this)) {
            btn.visibility = View.GONE; return
        }
        btn.visibility = View.VISIBLE
        btn.setOnClickListener {
            if (goods.size == 1) { editAdvice(goods[0]); return@setOnClickListener }
            ChoiceSheet.show(this, getString(R.string.advice_pick_line),
                goods.map { ChoiceSheet.batch(it.itemName.orEmpty()) }) { i -> editAdvice(goods[i]) }
        }
    }

    private fun editAdvice(item: EntryItem) {
        // Advice changes what a written sale says: whoever may change the book, and a row in Who did what, as the
        // computer's receipt asks (8 Nov 2026, L34; the phone wrote it with neither — 17 Nov 2026).
        val dao = KhataDatabase.get(this).khataDao()
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { editAdvice(item) }) return
        val view = layoutInflater.inflate(R.layout.dialog_line_advice, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view) // the three boxes' hints wrap at large text (31 Oct 2026)
        val etCrop = view.findViewById<EditText>(R.id.etAdviceCrop).apply { setText(item.crop) }
        val etPest = view.findViewById<EditText>(R.id.etAdvicePest).apply { setText(item.pest) }
        val etDose = view.findViewById<EditText>(R.id.etAdviceDose).apply { setText(item.dose) }
        fun typed(et: EditText) = et.text.toString().trim().ifEmpty { null }
        // The advice as the line has it, to tell what the owner changed from what he only looked at.
        val opened = listOf(etCrop, etPest, etDose).map { it.text.toString() }
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.advice_title, item.itemName.orEmpty()))
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            // Closed once the advice is in the book (17 Nov 2026, L003): a failed write keeps the three boxes.
            .setPositiveButton(R.string.save, null)
            .show().also { form ->
                com.innovation313.roshankhata.ui.KeyboardFollow.dialog(form)
                com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form) { commit ->
                    val crop = typed(etCrop); val pest = typed(etPest); val dose = typed(etDose)
                    commit(com.innovation313.roshankhata.ui.FormGuard.Pending({
                        // One transaction with its row in Who did what (21 Dec 2026 review, L3, BC-1576).
                        dao.setLineAdviceAudited(item.id, item.entryId, crop, pest, dose)
                    }) {
                        if (!isFinishing && !isDestroyed) load()
                    })
                }
                // Back, a tap beside it or Cancel threw typed advice away in silence (5 Nov 2026, the supplier bill's
                // flaw): a change in any of the three boxes asks first; advice only looked at closes at once.
                com.innovation313.roshankhata.ui.FormGuard.guard(
                    activity = this@EntryDetailActivity,
                    dialog = form,
                    typed = { listOf(etCrop, etPest, etDose).map { it.text.toString() } != opened }
                )
            }
    }

    private fun load() {
        lifecycleScope.launch {
            val dao = KhataDatabase.get(this@EntryDetailActivity).khataDao()
            val e = dao.getEntry(entryId)
            if (e == null) {
                Toast.makeText(this@EntryDetailActivity, R.string.entry_not_found, Toast.LENGTH_SHORT).show()
                finish(); return@launch
            }
            entry = e
            items = dao.itemsOfEntry(entryId)
            render(e)
            editReopen?.let { r -> editReopen = null; if (!isFinishing && !isDestroyed) showEditDialog(r, editExtrasReopen); editExtrasReopen = null }
        }
    }

    /**
     * The entry as a debit note: the supplier, the goods sent back and their value, in the shop's invoice
     * design (InvoicePdfExport draws it from the in-memory document; nothing is written), opened to read,
     * print or share as any document is.
     */
    private fun openDebitNote(e: LedgerEntry, party: com.innovation313.roshankhata.data.Party) {
        lifecycleScope.launch {
            val (doc, lines) = com.innovation313.roshankhata.data.NoteDocument.debitNote(e, items, party, getString(R.string.invoice_rounding_note))
            val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    // The shop's own design, as the credit note and the computer's debit note (R7a-36).
                    val design = KhataDatabase.get(this@EntryDetailActivity).khataDao().newestDocumentTemplate() ?: 1
                    InvoicePdfExport.build(this@EntryDetailActivity, doc.copy(templateId = design), lines)
                }.getOrNull()
            }
            if (file == null) {
                Toast.makeText(this@EntryDetailActivity, R.string.invoice_pdf_failed, Toast.LENGTH_LONG).show()
                return@launch
            }
            // The supplier's paper: the preview's Share marks it in the send log (J2, 7 Dec 2026).
            com.innovation313.roshankhata.ui.PdfShare.open(this@EntryDetailActivity, file, sentParty = party.id, sentKind = com.innovation313.roshankhata.data.SentKind.PDF)
        }
    }

    private fun render(e: LedgerEntry) {
        // A sale can become an invoice; a payment received cannot.
        renderSeason(e)
        renderKind(e)
        renderAdvice(e)
        renderSealProof()

        // Once invoiced, the same button opens that invoice instead of a twin.
        val btnInvoice = findViewById<MaterialButton>(R.id.btnMakeInvoice)
        btnInvoice.visibility = if (e.isGiven && !e.isDeleted) View.VISIBLE else View.GONE
        if (e.isGiven && !e.isDeleted) lifecycleScope.launch {
            val dao = KhataDatabase.get(this@EntryDetailActivity).khataDao()
            // Goods given to a SUPPLIER are a return to him (BatchReturnDialog, Expiry's send-back): the paper
            // for that is a debit note, drawn from this entry and never saved (NoteDocument, 29 Oct 2026).
            val party = dao.getParty(e.partyId)
            // By what he was when it was written ([EntryKind.asCustomer], R2a-39, BC-3112): goods sold to a man since made a
            // supplier are no goods sent back to him.
            val sold = party == null || com.innovation313.roshankhata.data.EntryKind.asCustomer(e.entryKind, party.isCustomer)
            if (party != null && !sold && items.isNotEmpty()) {
                btnInvoice.setText(R.string.doc_kind_debit_note)
                btnInvoice.setOnClickListener { openDebitNote(e, party) }
                return@launch
            }
            // Money given to a supplier is a payment made: no sales invoice is offered for it (BC-3260).
            if (party != null && !party.isCustomer && dao.invoiceForEntry(e.id) == null) {
                btnInvoice.visibility = View.GONE
                return@launch
            }
            val existing = dao.invoiceForEntry(e.id)
            // Money paid to a supplier is no sale, and there is nothing to invoice.
            if (!sold && existing == null) { btnInvoice.visibility = View.GONE; return@launch }
            btnInvoice.setText(if (existing != null) R.string.entry_open_invoice else R.string.entry_make_invoice)
            btnInvoice.setOnClickListener {
                val intent = Intent(this@EntryDetailActivity, InvoiceEditorActivity::class.java)
                if (existing != null) intent.putExtra(InvoiceEditorActivity.EXTRA_INVOICE_ID, existing)
                else intent.putExtra(InvoiceEditorActivity.EXTRA_FROM_ENTRY_ID, e.id)
                startActivity(intent)
            }
        }
        val tvDirection = findViewById<TextView>(R.id.tvDirection)
        val tvAmount = findViewById<TextView>(R.id.tvAmount)
        val banner = findViewById<View>(R.id.amountBanner)

        // "I gave" is money/goods out (a receivable) — red banner; "I got" is a
        // payment in — green banner. Same convention as the ledger colours.
        // The card is the customer's paper too (shared, printed): names, never "you" (4 Nov 2026, ReceiptBalance).
        val words = com.innovation313.roshankhata.data.AndroidWords(this)
        val shop = receiptShop()
        // An opening balance (schema 45) is titled as one: it was owed before the book, not given or paid that day.
        findViewById<TextView>(R.id.tvReceiptSub).text =
            if (e.entryKind == com.innovation313.roshankhata.data.EntryKind.OPENING) getString(R.string.pdf_stmt_opening)
            else com.innovation313.roshankhata.data.ReceiptBalance.title(words, e.isGiven)
        tvDirection.text = com.innovation313.roshankhata.data.ReceiptBalance.way(words, e.isGiven, shop, partyName)
        banner.setBackgroundResource(if (e.isGiven) R.drawable.bg_receipt_red else R.drawable.bg_receipt_green)
        tvAmount.text = Format.money(e.amount)

        findViewById<TextView>(R.id.tvParty).text = partyName
        findViewById<TextView>(R.id.tvEntryNumber).text = e.entryNumber
        findViewById<TextView>(R.id.tvDateTime).text = Format.dateTime(e.timestamp)

        // The bill, if one was attached. Loaded off the main thread — it is a
        // file read, and a receipt should not stutter on the way in.
        val block = findViewById<View>(R.id.blockBillPhoto)
        val image = findViewById<android.widget.ImageView>(R.id.ivBillPhoto)
        if (e.billPhotoPath.isNullOrBlank()) {
            block.visibility = View.GONE
        } else {
            lifecycleScope.launch {
                val bitmap = withContext(Dispatchers.IO) { BillPhoto.load(e.billPhotoPath) }
                if (bitmap == null) {
                    // The file has gone — cleared by the system, or restored
                    // from a backup that carried the ledger but not the photos.
                    block.visibility = View.GONE
                } else {
                    image.setImageBitmap(bitmap)
                    block.visibility = View.VISIBLE
                }
            }
        }

        val rowNote = findViewById<TableRow>(R.id.rowNote)
        if (e.note.isNullOrBlank()) {
            rowNote.visibility = View.GONE
        } else {
            rowNote.visibility = View.VISIBLE
            findViewById<TextView>(R.id.tvNote).text = e.note
        }

        // Each item with its rate and total, then the items' total, the rate
        // type and any difference from the amount — this card IS the receipt
        // the customer is sent.
        val goods = com.innovation313.roshankhata.ui.GoodsText.receipt(this, items, e.rateType, e.amount)
        val rowGoods = findViewById<TableRow>(R.id.rowGoods)
        if (goods == null) {
            rowGoods.visibility = View.GONE
        } else {
            rowGoods.visibility = View.VISIBLE
            findViewById<TextView>(R.id.tvGoods).text = goods
        }

        // How the money arrived, when it was recorded. Hidden entirely when it
        // was not: a blank row would suggest the question was asked and left
        // unanswered, and an entry that predates the column never had it to
        // answer. Never guessed — an unrecorded method is not cash. With the
        // payment's reference after it (schema 39): "Bank transfer · Ref: TID 778…".
        val rowPaymentMethod = findViewById<TableRow>(R.id.rowPaymentMethod)
        val method = PaymentMethod.saidOn(this, e.paymentMethod, e.paymentRef)
        if (method == null) {
            rowPaymentMethod.visibility = View.GONE
        } else {
            rowPaymentMethod.visibility = View.VISIBLE
            findViewById<TextView>(R.id.tvPaymentMethod).text = method
        }

        // The balance this entry left (25 Oct 2026, the audit): the row said "Balance after" and printed
        // the entry's own amount, so a customer who paid 5,000 of 50,000 was sent "Balance after: Rs 5,000".
        // In the statement's words, his side, since this card is what the customer is sent (ReceiptBalance).
        val tvBalance = findViewById<TextView>(R.id.tvBalance)
        tvBalance.text = "…"
        receiptReady(false)
        lifecycleScope.launch {
            val after = runCatching { KhataDatabase.get(this@EntryDetailActivity).khataDao().balanceAfterEntry(e) }.getOrNull()
            if (isFinishing || isDestroyed) return@launch
            tvBalance.text = after?.let {
                com.innovation313.roshankhata.data.ReceiptBalance.named(words, it, shop, partyName)
            } ?: "—"
            receiptReady(true)
        }
    }

    /** Share and Print wait for the balance (22 Dec 2026): a quick tap sent the customer a receipt whose balance read "…". */
    private fun receiptReady(ready: Boolean) {
        for (id in intArrayOf(R.id.btnShare, R.id.btnPrint)) findViewById<MaterialButton>(id).apply {
            isEnabled = ready
            alpha = if (ready) 1f else 0.5f
        }
    }

    /**
     * The one thing changed here from the version this replaced: goods,
     * quantity, unit and — for a sale — which batch can now be corrected
     * too, not only the amount, note and date. Direction (I gave / I got) is
     * NOT offered, the same reasoning as a supplier bill's own edit screen:
     * that is not a typo an owner makes, and flipping it is a different and
     * far riskier operation than fixing what this entry actually says.
     */
    private fun showEditDialog(restore: com.innovation313.roshankhata.ui.FormDraft.Saved? = null, extras: Bundle? = null) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, KhataDatabase.get(this).khataDao()) { showEditDialog(restore, extras) }) return
        val openedWith = entry?.let { com.innovation313.roshankhata.ui.EditOpened.entry(it, items, again = restore != null) } ?: return
        val e = openedWith.entry
        // An entry made with the item list — several items, a rate, or a free
        // item — is edited on the full form it was made on; this small dialog
        // cannot show a list or a rate honestly. Plain and older entries keep
        // this dialog, unchanged.
        if (items.size > 1 || items.any { it.rate != null || it.isBonus }) {
            startActivity(
                Intent(this, PartyDetailActivity::class.java)
                    .putExtra(PartyDetailActivity.EXTRA_PARTY_ID, e.partyId)
                    .putExtra(PartyDetailActivity.EXTRA_EDIT_ENTRY_ID, e.id)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            finish()
            return
        }
        val view = layoutInflater.inflate(R.layout.dialog_edit_entry, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        val etAmount = view.findViewById<EditText>(R.id.etEditAmount)
        val etNote = view.findViewById<EditText>(R.id.etEditNote)
        val etItemName = view.findViewById<AutoCompleteTextView>(R.id.etEditItemName)
        // The fields sit in outlined boxes (18 Oct): the box carries the
        // label, so the trade's own words go there, not into the field too.
        fun boxHint(field: View, text: CharSequence) {
            val box = generateSequence(field.parent) { it.parent }
                .filterIsInstance<com.google.android.material.textfield.TextInputLayout>().firstOrNull()
            if (box != null) box.hint = text else (field as? EditText)?.hint = text
        }
        boxHint(etItemName, TradeVocab.itemHint(this))
        val etQuantity = view.findViewById<EditText>(R.id.etEditQuantity)
        val etUnit = view.findViewById<AutoCompleteTextView>(R.id.etEditUnit)
        // "Unit" alone (30 Oct 2026): the half-width box cut the trade's examples; a tap lists the
        // units, the shop's own first.
        boxHint(etUnit, getString(R.string.unit_short))
        etUnit.setOnClickListener { if (etUnit.text.isNullOrBlank()) etUnit.showDropDown() }
        val btnBatch = view.findViewById<MaterialButton>(R.id.btnEditBatch)

        // Header (18 Oct): whose entry, which number, and which way.
        val color = { id: Int -> androidx.core.content.ContextCompat.getColor(this, id) }
        view.findViewById<TextView>(R.id.tvEditWhose).text =
            listOf(partyName, e.entryNumber).filter { it.isNotBlank() }.dotted("  ·  ")
        view.findViewById<TextView>(R.id.tvEditDirection).apply {
            setText(if (e.isGiven) R.string.you_gave else R.string.you_got)
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                color(if (e.isGiven) R.color.red_gave else R.color.brand_green)
            )
        }
        view.findViewById<android.widget.ImageView>(R.id.ivEditDirection).apply {
            setImageResource(if (e.isGiven) R.drawable.ic_arrow_gave else R.drawable.ic_arrow_got)
            imageTintList = android.content.res.ColorStateList.valueOf(
                color(if (e.isGiven) R.color.red_gave_text else R.color.brand_green_text)
            )
        }
        view.findViewById<View>(R.id.editIconTile).backgroundTintList =
            android.content.res.ColorStateList.valueOf(
                color(if (e.isGiven) R.color.tile_stock_bg else R.color.brand_green_soft)
            )
        etAmount.setTextColor(color(if (e.isGiven) R.color.red_gave_text else R.color.brand_green_text))

        // The signature, editable here too; filed only when Save is tapped.
        var editTime = e.timestamp
        val sigRow = com.innovation313.roshankhata.ui.SignatureRow(
            this, view.findViewById(R.id.sigRow),
            about = {
                com.innovation313.roshankhata.ui.SignatureSheet.About(
                    party = partyName.ifBlank { null },
                    isGiven = e.isGiven,
                    amount = Calc.evalAmount(etAmount.text.toString()) ?: e.amount,
                    time = editTime
                )
            }
        )
        // The waiting copy of a signature drawn on this form, for a screen rebuilt under it (as the add-entry form keeps one).
        val sigFile = java.io.File(cacheDir, "edit_entry_sig_${e.id}.png")
        sigRow.onChanged = { bmp ->
            com.innovation313.roshankhata.ui.ImageFiles.LINE.run {
                if (bmp == null) com.innovation313.roshankhata.ui.ImageFiles.delete(sigFile)
                else com.innovation313.roshankhata.ui.ImageFiles.writePng(bmp, sigFile)
            }
        }
        if (extras?.getBoolean(X_SIG_CHANGED) == true) {
            val kept = extras.getString(X_SIG_FILE)
            com.innovation313.roshankhata.ui.ImageFiles.LINE.ask<Bitmap?>(
                null, { kept?.let { com.innovation313.roshankhata.ui.ImageFiles.readPng(java.io.File(it)) } }
            ) { bmp -> if (!isFinishing && !isDestroyed && !sigRow.changed) sigRow.restoreChanged(bmp) }
        }
        lifecycleScope.launch {
            val old = withContext(Dispatchers.IO) {
                com.innovation313.roshankhata.data.EntrySignature.load(this@EntryDetailActivity, e.id)
            }
            sigRow.showExisting(old)
        }

        etAmount.setText(Format.plain(e.amount))

        // The amount is written on the app's own calculator pad, the one the
        // add-entry form has (21 Oct): a user found Edit brought up only the
        // phone's number keyboard — no + − × ÷ %, no =. The pad shows while
        // the amount is being written; the note and goods boxes get the
        // phone's keyboard, and the room the pad took. A tap on the amount
        // brings the pad back and puts the keyboard away.
        etAmount.showSoftInputOnFocus = false
        val pad = view.findViewById<View>(R.id.editKeypad)
        val tvAmountResult = view.findViewById<TextView>(R.id.tvEditAmountResult)
        com.innovation313.roshankhata.ui.CalcPad.bind(view, etAmount)
        etAmount.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {
                com.innovation313.roshankhata.ui.CalcPad.showTotal(etAmount, tvAmountResult)
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        val keyboard = getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
            as android.view.inputmethod.InputMethodManager
        fun showPad() {
            pad.visibility = View.VISIBLE
            keyboard.hideSoftInputFromWindow(etAmount.windowToken, 0)
        }
        view.viewTreeObserver.addOnGlobalFocusChangeListener { _, now ->
            if (now === etAmount) showPad() else if (now is EditText) pad.visibility = View.GONE
        }
        etAmount.setOnClickListener { showPad() }

        etNote.putWhole(e.note)
        // Pre-fill without asking the adapter to match — see the same call in
        // BillsActivity. Harmless today because the products load after this,
        // and not left resting on that ordering.
        // Goods live on the entry's lines (v20). This dialog edits a single
        // line — which every entry has at most, until multi-item entry
        // arrives. If an entry ever carries SEVERAL lines, this simple form
        // cannot show them honestly, so the goods fields are hidden and the
        // lines are left exactly as they are; only amount, note and date can
        // be changed here. Collapsing three lines into one would lose goods.
        val line = openedWith.items.firstOrNull()
        val canEditGoods = items.size <= 1
        com.innovation313.roshankhata.ui.BoxLimits.put(etItemName, line?.itemName)
        etQuantity.setText(line?.quantity?.let { Format.plain(it) } ?: "")
        etUnit.setAdapter(
            ArrayAdapter(this, R.layout.item_dropdown_row, TradeVocab.unitChoices(this))
        )
        com.innovation313.roshankhata.ui.BoxLimits.put(etUnit, UnitWords.label(line?.unit))
        if (!canEditGoods) {
            // The whole goods group, by id: inside outlined boxes a field's
            // parent is the box's frame, not the row it used to be.
            view.findViewById<View>(R.id.blockEditGoods).visibility = View.GONE
        }

        val dao = KhataDatabase.get(this).khataDao()

        // What this entry ends up tagged with. Both start at whatever it
        // already carries, so opening Edit and changing only the amount
        // leaves the product/batch link exactly as it was.
        var selectedBatch: BatchOption? = null
        var matchedProductId: Long? = line?.productId
        // The name [matchedProductId] and [selectedBatch] were looked up for; another name in the box, and they are not its (BC-3109).
        val lineKey = line?.itemName?.trim()?.takeIf { it.isNotEmpty() }?.let { ProductName.key(it) }
        var matchedFor: String? = lineKey
        var batchOptions: List<BatchOption> = emptyList()
        // A batch the owner picked himself. The button is primed with the entry's own batch after the form opens,
        // so what it shows is not compared; the owner's pick is what counts as a change when he leaves.
        var batchPicked = extras?.getBoolean(X_BATCH_PICKED) ?: false
        // The batch picked before the screen was rebuilt, until the lookup below offers it again.
        var pendingBatch: Long? = extras?.getLong(X_BATCH, 0L)?.takeIf { it > 0L }

        fun labelFor(batch: BatchOption?) = if (batch == null) {
            getString(R.string.pick_batch)
        } else {
            getString(R.string.batch_chosen, batch.batchNumber ?: getString(R.string.batch_none))
        }

        fun wireBatchClick() {
            btnBatch.setOnClickListener {
                showBatchPickerDialog(batchOptions) { chosen ->
                    selectedBatch = chosen
                    pendingBatch = null
                    batchPicked = true
                    btnBatch.text = labelFor(chosen)
                }
            }
        }

        /**
         * Only for a sale. Runs on this screen's own lifecycleScope — a read
         * for the UI, not a write that must survive the screen closing, so it
         * is correct for it to be cancelled if the owner navigates away
         * mid-lookup, same as the add-entry screen's own version of this.
         */
        fun refreshBatchButton(typed: String) {
            // Goods that came back are drawn from no batch; what they are is settled as they are saved (R2a-34, BC-3110:
            // the product was dropped here, so correcting a return's note took its bags off the shelf).
            if (!e.isGiven || typed.isEmpty()) {
                btnBatch.visibility = View.GONE
                return
            }
            lifecycleScope.launch {
                val key = ProductName.key(typed)
                val product = (if (key == lineKey) line?.productId?.let { dao.productById(it) } else null) ?: dao.liveProductByName(typed)
                if (etItemName.text.toString().trim() != typed) return@launch

                // Another item: a batch picked for the one before is not its.
                if (key != matchedFor && pendingBatch == null) { batchPicked = false; selectedBatch = null }
                matchedFor = key
                matchedProductId = product?.id
                // What is left of each batch as the counter would say it (Fefo.options, Marhala 3).
                batchOptions = product?.let { com.innovation313.roshankhata.data.Fefo.options(dao, it) } ?: emptyList()

                if (batchOptions.isEmpty()) {
                    btnBatch.visibility = View.GONE
                    selectedBatch = null
                } else {
                    btnBatch.visibility = View.VISIBLE
                    // A batch already chosen survives a lookup that still
                    // offers it; the item name did not really change.
                    selectedBatch = (pendingBatch ?: line?.billItemId.takeIf { key == lineKey && !batchPicked })?.let { id -> batchOptions.find { it.id == id } }
                        ?: selectedBatch?.takeIf { sel -> batchOptions.any { it.id == sel.id } }
                    if (selectedBatch != null) pendingBatch = null
                    btnBatch.text = labelFor(selectedBatch)
                    wireBatchClick()
                }
            }
        }

        // Prime the button with what this entry already has, before the
        // owner touches anything, so opening Edit never looks like a choice
        // was forgotten.
        val entryProductId = line?.productId
        if (!canEditGoods) {
            // Nothing to prime: the goods fields are hidden (see above).
        } else if (e.isGiven && entryProductId != null) {
            lifecycleScope.launch {
                val options = dao.productById(entryProductId)?.let { com.innovation313.roshankhata.data.Fefo.options(dao, it) } ?: emptyList()
                // Another item is in the box by now (a restored form's): its own lookup answers.
                if (etItemName.text.toString().trim() != line?.itemName.orEmpty().trim()) return@launch
                batchOptions = options
                if (options.isNotEmpty()) {
                    btnBatch.visibility = View.VISIBLE
                    // Picked while the list was still being read: that pick stands.
                    if (!batchPicked || pendingBatch != null) selectedBatch = (if (batchPicked) pendingBatch else line?.billItemId)?.let { id -> options.find { it.id == id } }
                    if (selectedBatch != null) pendingBatch = null
                    btnBatch.text = labelFor(selectedBatch)
                    wireBatchClick()
                } else {
                    btnBatch.visibility = View.GONE
                }
            }
        } else if (e.isGiven && !line?.itemName.isNullOrBlank()) {
            // Not yet tagged to a product — an older entry, or one the
            // backfill has not reached — so fall back to the same
            // name lookup the add-entry screen uses.
            refreshBatchButton(line?.itemName.orEmpty())
        } else {
            btnBatch.visibility = View.GONE
        }

        etItemName.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) refreshBatchButton(etItemName.text.toString().trim())
        }

        // The same product list Add Entry offers, so correcting a name reaches
        // the same products as writing it did. Read once as the dialog opens.
        lifecycleScope.launch {
            SmartSuggest.attach(etItemName, dao.productsOnce().withStarters(this@EntryDetailActivity))
        }

        // Tapping a suggestion finishes the name, so the batch lookup runs
        // now rather than waiting for the focus to leave the box.
        etItemName.setOnItemClickListener { _, _, _, _ ->
            refreshBatchButton(etItemName.text.toString().trim())
        }

        // Starts at whatever the entry already carries, so leaving it alone
        // leaves it alone.
        var chosenTime = extras?.getLong(X_TIME, e.timestamp) ?: e.timestamp
        editTime = chosenTime
        DateTimeField.attach(
            activity = this,
            button = view.findViewById(R.id.btnEditDate),
            initial = chosenTime
        ) { chosenTime = it; editTime = it }

        // The boxes as the entry filled them, to tell a correction from a look.
        // How the money came or went, correctable here too (22 Dec 2026): a bank transfer saved as the usual Cash made the
        // drawer's count wrong, and the only cure was to delete the entry and write it again. Shown only where the full
        // form asks it (KhataMoney.carriesMethod), and never on an opening balance; hidden, what was saved stays.
        val etRef = view.findViewById<EditText>(R.id.etEditPaymentRef)
        val cgMethod = view.findViewById<com.google.android.material.chip.ChipGroup>(R.id.cgEditMethod)
        val methods = mapOf(
            R.id.chipEditCash to PaymentMethod.CASH, R.id.chipEditBank to PaymentMethod.BANK,
            R.id.chipEditCheque to PaymentMethod.CHEQUE, R.id.chipEditOnline to PaymentMethod.ONLINE,
            R.id.chipEditWallet to PaymentMethod.WALLET
        )
        fun chosenMethod(): String? = methods[cgMethod.checkedChipId]
        fun showRef() {
            val on = com.innovation313.roshankhata.data.PaymentRef.applies(chosenMethod())
            etRef.visibility = if (on) View.VISIBLE else View.GONE
            view.findViewById<View>(R.id.tvEditPaymentRefLabel).visibility = etRef.visibility
        }
        etRef.putWhole(e.paymentRef)
        val firstMethod = if (extras?.containsKey(X_TIME) == true) extras.getString(X_METHOD) else e.paymentMethod
        methods.entries.firstOrNull { it.value == firstMethod }?.let { cgMethod.check(it.key) }
        cgMethod.setOnCheckedStateChangeListener { _, _ -> showRef() }
        showRef()
        val kind = com.innovation313.roshankhata.data.EntryKind.shown(e.entryKind)
        // Whose account it is, once read; null until then, and the row stays hidden.
        var isCustomer: Boolean? = null
        fun carries(hasGoods: Boolean): Boolean = isCustomer?.let {
            com.innovation313.roshankhata.data.KhataMoney.carriesMethod(e.isGiven, it, hasGoods, kind == com.innovation313.roshankhata.data.EntryKind.MONEY)
        } ?: false
        if (kind != com.innovation313.roshankhata.data.EntryKind.OPENING) lifecycleScope.launch {
            isCustomer = runCatching { dao.getParty(e.partyId)?.isCustomer }.getOrNull()
            if (carries(items.isNotEmpty())) view.findViewById<View>(R.id.blockEditMethod).visibility = View.VISIBLE
        }

        val boxes = listOf(etAmount, etNote, etItemName, etQuantity, etUnit, etRef)
        val opened = boxes.map { it.text.toString() }
        com.innovation313.roshankhata.ui.FormDraft.fill(boxes, restore?.texts)
        editDraft.open(0) { boxes }
        editExtras = {
            Bundle().apply {
                putLong(X_TIME, chosenTime)
                putBoolean(X_BATCH_PICKED, batchPicked)
                (selectedBatch?.id ?: pendingBatch)?.let { putLong(X_BATCH, it) }
                putString(X_METHOD, chosenMethod())
                putBoolean(X_SIG_CHANGED, sigRow.changed)
                if (sigRow.changed && sigRow.current != null) putString(X_SIG_FILE, sigFile.path)
            }
        }
        // An item changed before the rebuild: its product and batches are looked up again.
        val restoredItem = etItemName.text.toString().trim()
        if (restore != null && restoredItem != line?.itemName.orEmpty().trim()) refreshBatchButton(restoredItem)

        MaterialAlertDialogBuilder(this)
            .setView(view)
            // Save is wired after show() (5 Nov 2026), as Close the day's: a builder's button closes the dialog
            // whatever its listener decides, so an amount the form could not read threw the whole correction away.
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .show().also { form ->
                com.innovation313.roshankhata.ui.CalcPad.dock(form, view, pad)
                com.innovation313.roshankhata.ui.KeyboardFollow.dialog(form)
                // Closed once the correction is in the book (17 Nov 2026, L003): a failed write keeps it typed.
                com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form, editDraft) { commit ->
                    val amount = Calc.evalMoney(etAmount.text.toString())
                    if (amount == null) {
                        // "-500" is told to go without its minus, as in every other form (R2a-41, BC-1392).
                        Toast.makeText(this@EntryDetailActivity, if (Calc.typedBelowZero(etAmount.text.toString())) R.string.amount_no_minus else R.string.invalid_amount, Toast.LENGTH_SHORT).show()
                        etAmount.requestFocus()
                        return@onSaveWrite
                    }
                    // The goods, as the entry's complete new set of lines. A
                    // several-line entry keeps its lines untouched (see above).
                    // A single line keeps its rate and bonus flag, which this
                    // dialog does not show; everything else is what was typed.
                    // Its product and batch are the item's own while its name stays, whatever the lookup has or has not answered yet (R2a-34,
                    // 35, 36, BC-3110): a sold-out batch, a removed bill line, a renamed product and a Save before the list was read lost them.
                    val nameKey = etItemName.text.toString().trim().takeIf { it.isNotEmpty() }?.let { ProductName.key(it) }
                    val sameItem = line != null && nameKey == lineKey
                    val answered = nameKey != null && nameKey == matchedFor
                    val newItems: List<EntryItem> = if (!canEditGoods) {
                        openedWith.items
                    } else {
                        listOfNotNull(
                            EntryItem.ofGoods(
                                itemName = etItemName.text.toString().trim().ifEmpty { null },
                                quantity = Digits.parse(etQuantity.text),
                                unit = UnitWords.canonical(etUnit.text.toString()),
                                productId = (if (sameItem) line?.productId else null) ?: matchedProductId.takeIf { answered },
                                billItemId = when {
                                    batchPicked && answered -> selectedBatch?.id ?: pendingBatch
                                    sameItem -> line?.billItemId
                                    else -> null
                                },
                                rate = line?.rate
                            )?.copy(
                                isBonus = line?.isBonus ?: false,
                                // The line's spray advice (v25) is not on this
                                // small form; it must survive the edit.
                                crop = line?.crop, pest = line?.pest, dose = line?.dose
                            )
                        )
                    }
                    // Money, note, date and the way of paying live on the entry. The legacy goods
                    // columns are carried through untouched (copy keeps them) —
                    // nothing writes them any more. Goods written in here carry no way of paying.
                    val asked = view.findViewById<View>(R.id.blockEditMethod).visibility == View.VISIBLE
                    val method = if (!asked) e.paymentMethod else if (carries(newItems.isNotEmpty())) chosenMethod() else null
                    val updated = e.copy(
                        amount = amount,
                        note = etNote.text.toString().trim().ifBlank { null },
                        timestamp = chosenTime,
                        paymentMethod = method,
                        paymentRef = if (asked) com.innovation313.roshankhata.data.PaymentRef.clean(method, etRef.text.toString()) else e.paymentRef
                    )
                    // On AppScope through the form's Save (17 Nov 2026, L003): a quick Back press right after cannot
                    // cancel a correction, and the form closes only once it is written.
                    val sigChanged = sigRow.changed
                    val sig = sigRow.current
                    var savedItems: List<EntryItem> = newItems
                    var written = updated
                    var pictureLost = false
                    var pair: com.innovation313.roshankhata.data.LedgerEntry? = null
                    // A name changed and saved at once was looked up by nobody (R2a-36). On a sale, or goods a customer brought back.
                    val tie = !sameItem && (e.isGiven || isCustomer == true)
                    commit(com.innovation313.roshankhata.ui.FormGuard.Pending({
                        @Suppress("NAME_SHADOWING")
                        val newItems = if (!tie || !canEditGoods) newItems else newItems.map { item ->
                            if (item.productId != null || item.itemName.isNullOrBlank()) item
                            else item.copy(productId = dao.liveProductByName(item.itemName.orEmpty())?.id)
                        }
                        // The edit and its row in Who did what are one transaction (21 Dec 2026 review, L3, BC-1576).
                        // Onto the entry as it is now, only what this form changed (BC-3302); refused, the form stays and it is said.
                        written = dao.editEntryAudited(e, openedWith.items, updated, newItems)
                        if (sigChanged) pictureLost = runCatching {
                            if (sig != null) com.innovation313.roshankhata.data.EntrySignature.save(applicationContext, updated.id, sig)
                            else com.innovation313.roshankhata.data.EntrySignature.delete(applicationContext, updated.id)
                        }.isFailure
                        savedItems = dao.itemsOfEntry(updated.id)
                        // Half of a cash sale whose amount changed: its other half is asked about (3 Nov 2026 audit, M13).
                        pair = if (e.pairedEntryId == null || !com.innovation313.roshankhata.data.Money.isNotZero(amount - e.amount)) null
                            else runCatching { dao.pairToFollow(e, e.amount) }.getOrNull()
                    }) {
                        if (!isFinishing && !isDestroyed) {
                            entry = written
                            items = savedItems
                            render(written)
                            if (sigChanged) showSignature()
                            Toast.makeText(this@EntryDetailActivity, if (pictureLost) R.string.picture_not_saved else R.string.saved,
                                if (pictureLost) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
                            pair?.let { other ->
                                AlertDialog.Builder(this@EntryDetailActivity)
                                    .setTitle(R.string.edit_pair_title)
                                    .setMessage(getString(R.string.edit_pair_message, other.entryNumber,
                                        com.innovation313.roshankhata.ui.Format.moneyLtr(e.amount),
                                        com.innovation313.roshankhata.ui.Format.moneyLtr(amount)))
                                    .setPositiveButton(R.string.edit_pair_both) { _, _ ->
                                        AppScope.launch { dao.setPairAmount(other.id, e.id, amount) }
                                    }
                                    .setNegativeButton(R.string.delete_pair_one, null)
                                    .show()
                            }
                        }
                    })
                }
                // Back, a tap beside it or Cancel threw a correction away in silence (5 Nov 2026, the supplier bill's
                // flaw): a changed box, day, batch or signature asks first; an edit only looked at closes at once.
                form.setOnDismissListener {
                    editDraft.closed(this@EntryDetailActivity)
                    if (!isChangingConfigurations) {
                        editExtras = null
                        com.innovation313.roshankhata.ui.ImageFiles.LINE.run { com.innovation313.roshankhata.ui.ImageFiles.delete(sigFile) }
                    }
                }
                com.innovation313.roshankhata.ui.FormGuard.guard(
                    activity = this@EntryDetailActivity,
                    dialog = form,
                    typed = {
                        boxes.map { it.text.toString() } != opened || chosenTime != e.timestamp ||
                            batchPicked || sigRow.changed || chosenMethod() != e.paymentMethod
                    }
                )
            }
    }

    /**
     * Which batch this sale came out of, or none. The same picker the
     * add-entry screen uses, kept here as its own copy rather than shared,
     * since the two screens are different classes and a shared helper would
     * need to live somewhere neither naturally owns.
     */
    private fun showBatchPickerDialog(options: List<BatchOption>, onPicked: (BatchOption?) -> Unit) {
        val labels = arrayOf(getString(R.string.pick_batch_clear)) + options.map { o ->
            buildString {
                append(
                    o.batchNumber?.let { getString(R.string.batch_label, it) }
                        ?: getString(R.string.batch_none)
                )
                append(" — ")
                append(getString(R.string.batch_remaining, Format.qty(o.remaining, o.unit)) dot o.expiryDate?.let { Format.dateOnly(it) })
            }
        }

        ChoiceSheet.show(this, getString(R.string.pick_batch), labels.map { ChoiceSheet.batch(it) }) { which ->
            onPicked(if (which == 0) null else options[which - 1])
        }
    }

    private fun confirmDelete() {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, KhataDatabase.get(this).khataDao()) { confirmDelete() }) return
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_entry_title)
            .setMessage(R.string.delete_entry_message)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    val dao = KhataDatabase.get(this@EntryDetailActivity).khataDao()
                    // Half of a cash sale: offer to bin the other half with it —
                    // one half alone leaves the balance wrong.
                    val pair = entry?.pairedEntryId?.let { dao.getEntry(it) }?.takeIf { !it.isDeleted }
                    if (pair != null) {
                        AlertDialog.Builder(this@EntryDetailActivity)
                            .setTitle(R.string.delete_pair_title)
                            .setMessage(getString(R.string.delete_pair_message, pair.entryNumber))
                            .setPositiveButton(R.string.delete_pair_both) { _, _ ->
                                lifecycleScope.launch {
                                    // AppScope and one transaction (3 Nov 2026 audit, M13): on lifecycleScope a
                                    // rotation between the writes binned one half of the pair.
                                    if (!AppScope.written { dao.deleteEntryAudited(entryId, entry?.amount, pair.id) }) return@launch
                                    entry?.let { com.innovation313.roshankhata.ui.UndoDelete.pending =
                                        com.innovation313.roshankhata.ui.UndoDelete.Pending(it.partyId, listOf(entryId, pair.id)) }
                                    finish()
                                }
                            }
                            .setNegativeButton(R.string.delete_pair_one) { _, _ ->
                                lifecycleScope.launch {
                                    if (!AppScope.written { dao.deleteEntryAudited(entryId, entry?.amount) }) return@launch
                                    entry?.let { com.innovation313.roshankhata.ui.UndoDelete.pending =
                                        com.innovation313.roshankhata.ui.UndoDelete.Pending(it.partyId, listOf(entryId)) }
                                    finish()
                                }
                            }
                            .show()
                        return@launch
                    }
                    // Not in the bin (told already): the entry stays on its screen, with no "moved to bin" on the next one (BC-3100).
                    if (!AppScope.written { dao.deleteEntryAudited(entryId, entry?.amount) }) return@launch
                    entry?.let { com.innovation313.roshankhata.ui.UndoDelete.pending =
                        com.innovation313.roshankhata.ui.UndoDelete.Pending(it.partyId, listOf(entryId)) }
                    finish()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---------- Signature (6 Oct) ----------

    private fun showSignature() {
        lifecycleScope.launch {
            val (sig, at) = withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.innovation313.roshankhata.data.EntrySignature.load(this@EntryDetailActivity, entryId) to
                    com.innovation313.roshankhata.data.EntrySignature.signedAt(this@EntryDetailActivity, entryId)
            }
            findViewById<View>(R.id.blockSignature).visibility = if (sig != null) View.VISIBLE else View.GONE
            findViewById<android.widget.ImageView>(R.id.ivSignature).setImageBitmap(sig)
            findViewById<TextView>(R.id.tvSignedAt).text =
                at?.let { getString(R.string.sig_signed_at, Format.dateTime(it)) }.orEmpty()
            findViewById<MaterialButton>(R.id.btnSignature).setText(if (sig != null) R.string.sig_retake else R.string.sig_take)
        }
    }

    /** What the signature screen shows at the top: this entry. */
    private fun signatureAbout(): com.innovation313.roshankhata.ui.SignatureSheet.About {
        val e = entry
        return com.innovation313.roshankhata.ui.SignatureSheet.About(
            party = partyName.ifBlank { null },
            isGiven = e?.isGiven ?: true,
            amount = e?.amount,
            time = e?.timestamp
        )
    }

    /**
     * The first signature is anyone's to take at the counter. One already there is the customer's word on this entry
     * (H4-12, 22 Dec 2026): replacing it asks what changing the entry asks, and is written in Who did what.
     */
    private fun takeSignature() {
        val dao = KhataDatabase.get(this).khataDao()
        lifecycleScope.launch {
            val signed = withContext(Dispatchers.IO) {
                com.innovation313.roshankhata.data.EntrySignature.load(this@EntryDetailActivity, entryId) != null
            }
            if (isFinishing || isDestroyed) return@launch
            if (signed) com.innovation313.roshankhata.ui.AccessUi.edit(this@EntryDetailActivity, dao) { drawSignature(replaces = true) }
            else drawSignature(replaces = false)
        }
    }

    /** The redesigned signature screen (18 Oct); saved the moment it comes back. */
    private fun drawSignature(replaces: Boolean) {
        val dao = KhataDatabase.get(this).khataDao()
        com.innovation313.roshankhata.ui.SignatureSheet.show(this, signatureAbout()) { bmp ->
            lifecycleScope.launch {
                val ok = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val saved = runCatching { com.innovation313.roshankhata.data.EntrySignature.save(this@EntryDetailActivity, entryId, bmp) }.isSuccess
                    if (saved && replaces) runCatching {
                        dao.log(com.innovation313.roshankhata.data.AuditAction.SIGNATURE_REPLACED, com.innovation313.roshankhata.data.Access.userName, "transactions", entryId)
                    }
                    saved
                }
                if (ok) {
                    com.innovation313.roshankhata.ui.SavedCard.show(this@EntryDetailActivity, getString(R.string.saved))
                    showSignature()
                } else {
                    Toast.makeText(this@EntryDetailActivity, R.string.picture_not_saved, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ---------- Print (5 Oct): the receipt card on a paired Bluetooth printer ----------

    private fun printReceipt() {
        com.innovation313.roshankhata.ui.PermissionAsk.ask(this, android.Manifest.permission.BLUETOOTH_CONNECT) { granted ->
            if (granted) choosePrinter()
            else Toast.makeText(this, R.string.print_permission, Toast.LENGTH_LONG).show()
        }
    }

    /** Pick from the printers the phone has paired; the last one used is ticked. */
    private fun choosePrinter() {
        val adapter = com.innovation313.roshankhata.ui.ReceiptPrinter.adapter(this)
        if (adapter == null) {
            Toast.makeText(this, R.string.print_no_bluetooth, Toast.LENGTH_LONG).show(); return
        }
        if (!adapter.isEnabled) {
            Toast.makeText(this, R.string.print_bluetooth_off, Toast.LENGTH_LONG).show(); return
        }
        val devices = com.innovation313.roshankhata.ui.ReceiptPrinter.paired(this)
        if (devices.isEmpty()) {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setMessage(R.string.print_no_printer)
                .setPositiveButton(R.string.ok, null)
                .show()
            return
        }
        val prefs = applicationContext.getSharedPreferences("printer", MODE_PRIVATE)
        val last = devices.indexOfFirst { it.address == prefs.getString("address", null) }
        val choices = devices.map {
            ChoiceSheet.Option(com.innovation313.roshankhata.ui.ReceiptPrinter.label(it), icon = R.drawable.ic_print,
                iconTint = R.color.tile_calc_fg, tile = R.color.tile_calc_bg)
        }
        ChoiceSheet.show(this, getString(R.string.print_choose), choices, last) { which ->
            prefs.edit().putString("address", devices[which].address).apply()
            sendToPrinter(devices[which])
        }
    }

    private fun sendToPrinter(device: android.bluetooth.BluetoothDevice) {
        val picture = try {
            receiptPicture()
        } catch (e: Exception) {
            Toast.makeText(this, R.string.print_failed, Toast.LENGTH_LONG).show(); return
        }
        val button = findViewById<MaterialButton>(R.id.btnPrint)
        button.isEnabled = false
        Toast.makeText(this, R.string.print_sending, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val ok = withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    // The roll's width from the counter's printer settings (58 or 80 mm).
                    com.innovation313.roshankhata.ui.ReceiptPrinter.send(
                        device, com.innovation313.roshankhata.ui.ReceiptPrinter.bytes(picture, com.innovation313.roshankhata.ui.TextReceipt.settings(this@EntryDetailActivity).width))
                    true
                } catch (e: Exception) {
                    false
                } finally {
                    picture.recycle()
                }
            }
            button.isEnabled = true
            Toast.makeText(this@EntryDetailActivity,
                if (ok) R.string.print_done else R.string.print_failed, Toast.LENGTH_LONG).show()
        }
    }

    /**
     * The receipt card as a picture in the day's colours, whatever the phone's theme (31 Oct 2026, the review): at
     * night the share sent the customer the dark card, and the printer — which inverts a mostly dark picture —
     * printed the white signature box and the bill photo as a black block. A copy of the card is inflated in a day
     * configuration (same language, direction and text size) and given the live card's words, visibility and
     * photos view by view: both are the same layout, and render() sets no colour in code but the banner's.
     *
     * The bill's photo is on the screen for the owner and never in the picture (R2a-38, BC-3114, decided 23 Dec 2026):
     * it often shows another buyer's name or the supplier's rate ([LedgerEntry.billPhotoPath]).
     */
    private fun receiptPicture(): Bitmap {
        val card = findViewById<View>(R.id.receiptCard)
        val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val billPhoto = findViewById<View>(R.id.blockBillPhoto).visibility == View.VISIBLE
        if (!night && !billPhoto) return Bitmap.createBitmap(card.width, card.height, Bitmap.Config.ARGB_8888).also { card.draw(Canvas(it)) }
        val dayConfig = android.content.res.Configuration(resources.configuration).apply {
            uiMode = (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
                android.content.res.Configuration.UI_MODE_NIGHT_NO
        }
        val day = android.view.ContextThemeWrapper(createConfigurationContext(dayConfig), R.style.Theme_RoshanKhata)
        // A clone of the screen's inflater keeps AppCompat's view factory (app:tint, compat drawables) in the day context.
        val page = layoutInflater.cloneInContext(day).inflate(R.layout.activity_entry_detail, null)
        val copy = page.findViewById<View>(R.id.receiptCard)
        (copy.parent as? android.view.ViewGroup)?.removeView(copy)
        mirrorReceipt(card, copy)
        copy.findViewById<View>(R.id.blockBillPhoto).visibility = View.GONE
        entry?.let { e ->
            copy.findViewById<View>(R.id.amountBanner)?.setBackgroundResource(if (e.isGiven) R.drawable.bg_receipt_red else R.drawable.bg_receipt_green)
        }
        copy.measure(
            View.MeasureSpec.makeMeasureSpec(card.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        copy.layout(0, 0, copy.measuredWidth, copy.measuredHeight)
        return Bitmap.createBitmap(copy.measuredWidth, copy.measuredHeight, Bitmap.Config.ARGB_8888).also { copy.draw(Canvas(it)) }
    }

    /**
     * The shared slip with the Roshan Khata seal under it, at the end side on a white band of its own (10 Nov 2026):
     * the entry's own day and number in the middle, never over the slip's words.
     */
    private fun withSeal(slip: Bitmap): Bitmap {
        val e = entry ?: return slip
        if (com.innovation313.roshankhata.data.InvoiceTemplateKit.sealToPrint(this) ==
            com.innovation313.roshankhata.data.SealChoice.NONE) return slip
        val size = slip.width * 0.24f
        val pad = size * 0.16f
        val out = Bitmap.createBitmap(slip.width, slip.height + (size + 2 * pad).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(android.graphics.Color.WHITE)
        c.drawBitmap(slip, 0f, 0f, null)
        com.innovation313.roshankhata.data.InvoiceTemplateKit.drawDocumentSeal(
            c, this, slip.width - pad - size / 2f, slip.height + pad + size / 2f, size,
            com.innovation313.roshankhata.ui.Format.dateOnly(e.timestamp).uppercase(), e.entryNumber
        )
        // The slip is a picture, not a PDF: its seal is not one to play when some PDF opens next.
        com.innovation313.roshankhata.data.SealMark.clear()
        return out
    }

    /** What the screen's card shows, into the day copy: visibility, words and photos (never an icon's night tint). */
    private fun mirrorReceipt(from: View, to: View) {
        to.visibility = from.visibility
        if (from is TextView && to is TextView) to.text = from.text
        if (from is android.widget.ImageView && to is android.widget.ImageView) {
            (from.drawable as? android.graphics.drawable.BitmapDrawable)?.let { to.setImageDrawable(it) }
        }
        if (from is android.view.ViewGroup && to is android.view.ViewGroup && from.childCount == to.childCount) {
            for (i in 0 until from.childCount) mirrorReceipt(from.getChildAt(i), to.getChildAt(i))
        }
    }

    /** The shop's name as the receipt says it; the app's until the owner has entered one. */
    private fun receiptShop(): String =
        com.innovation313.roshankhata.data.BusinessProfile.businessName(this)?.trim()?.ifEmpty { null } ?: getString(R.string.app_name)

    /** Render the receipt card to an image and offer it to the share sheet. */
    private fun shareReceipt() {
        if (sharingReceipt) return
        // The card is drawn into its picture here, on the main thread (a view draws only there); the seal's
        // stamp decode, the PNG compress and the file write run off it (24 Nov 2026, ANR audit BC-246).
        // A screen that is gone cancels the scope.
        val slip = try {
            receiptPicture()
        } catch (ex: Exception) {
            Toast.makeText(this, R.string.share_failed, Toast.LENGTH_SHORT).show()
            return
        }
        sharingReceipt = true
        lifecycleScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val bitmap = withSeal(slip)
                    val dir = File(cacheDir, "receipts").apply { mkdirs() }
                    val f = File(dir, "receipt_${entryId}.png")
                    com.innovation313.roshankhata.ui.ShareFiles.png(bitmap, f)
                    f
                }
                val uri = FileProvider.getUriForFile(this@EntryDetailActivity, "$packageName.fileprovider", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(share, getString(R.string.share)))
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (ex: Exception) {
                Toast.makeText(this@EntryDetailActivity, R.string.share_failed, Toast.LENGTH_SHORT).show()
            } finally {
                sharingReceipt = false
            }
        }
    }

    /** True while the receipt picture is being written for sharing: a second tap on Share does nothing. */
    private var sharingReceipt = false

    // ---------- Kitab ki Muhar: this entry's seal proof (4 Nov 2026) ----------

    /** "Seal proof" shows once the book has any seal (the owner turned the seal on at some point). */
    private fun renderSealProof() {
        val btn = findViewById<MaterialButton>(R.id.btnSealProof)
        val badge = findViewById<android.widget.TextView>(R.id.tvSealBadge)
        lifecycleScope.launch {
            // The badge: the seal that covers this entry (its date), else "tonight" when the switch is on and the
            // entry is newer than the newest seal, else nothing. Three cheap reads, none of them a seal's leaves.
            class Seen(val any: Boolean, val sealedAt: Long?, val tonight: Boolean)
            val seen = withContext(Dispatchers.IO) {
                runCatching {
                    val dao = KhataDatabase.get(this@EntryDetailActivity).khataDao()
                    val any = dao.hasSeals()
                    val cover = com.innovation313.roshankhata.data.SealCover.read(dao)
                    val at = if (cover?.covers(entryId) == true) dao.sealHeadCovering(entryId)?.sealedAt else null
                    val tonight = at == null && (cover == null || cover.waiting(entryId)) &&
                        com.innovation313.roshankhata.data.BookSeals.isOn(dao)
                    Seen(any, at, tonight)
                }.getOrDefault(Seen(false, null, false))
            }
            if (isFinishing || isDestroyed) return@launch
            btn.visibility = if (seen.any) View.VISIBLE else View.GONE
            btn.setOnClickListener { showSealProof() }
            val sealedAt = seen.sealedAt
            when {
                sealedAt != null -> {
                    badge.text = getString(R.string.muhar_badge_sealed, androidx.core.text.BidiFormatter.getInstance().unicodeWrap(Digits.toLatin(Format.dateOnly(sealedAt))))
                    badge.visibility = View.VISIBLE
                }
                seen.tonight -> {
                    badge.setText(R.string.muhar_badge_tonight)
                    badge.visibility = View.VISIBLE
                }
                else -> badge.visibility = View.GONE
            }
        }
    }

    /**
     * Where this entry stands, worked out again from the book (7 Nov 2026, the security review's M1, M2): the seal's
     * digest recomputed, each witness's time read from its own signed answer, the chain before it followed back. The
     * seal's own date is said as the phone's clock; an answer is said as received, never as verified.
     */
    private fun showSealProof() {
        lifecycleScope.launch {
            val proof = withContext(Dispatchers.IO) {
                runCatching {
                    com.innovation313.roshankhata.data.BookSeals.proofOf(KhataDatabase.get(this@EntryDetailActivity).khataDao(), entryId)
                }.getOrNull()
            } ?: return@launch
            if (isFinishing || isDestroyed) return@launch
            val bidi = androidx.core.text.BidiFormatter.getInstance()
            fun day(at: Long) = bidi.unicodeWrap(Digits.toLatin(Format.dateTime(at)))
            val message = when (proof) {
                is com.innovation313.roshankhata.data.BookSeals.Proof.Sealed -> {
                    val by = proof.answers.map { a -> bidi.unicodeWrap(a.name) + " " + day(a.genTime) }
                    (if (proof.mergedSince) getString(R.string.muhar_proof_merged) + "\n\n" else "") +
                        (if (by.isEmpty()) getString(R.string.muhar_proof_in_waiting, day(proof.seal.sealedAt))
                    else getString(R.string.muhar_proof_in, day(proof.seal.sealedAt), by.joinToString(", "))) +
                        (if (proof.chain.intact) "" else "\n\n" + getString(R.string.muhar_proof_chain_broken)) +
                        "\n\n" + getString(R.string.muhar_proof_checks)
                }
                is com.innovation313.roshankhata.data.BookSeals.Proof.Changed -> getString(R.string.muhar_proof_changed, day(proof.seal.sealedAt))
                is com.innovation313.roshankhata.data.BookSeals.Proof.Broken -> getString(R.string.muhar_proof_broken)
                com.innovation313.roshankhata.data.BookSeals.Proof.NotYet -> getString(R.string.muhar_proof_not_yet)
                com.innovation313.roshankhata.data.BookSeals.Proof.Before -> getString(R.string.muhar_proof_before)
                com.innovation313.roshankhata.data.BookSeals.Proof.Unknown -> getString(R.string.entry_not_found)
            }
            val dialog = MaterialAlertDialogBuilder(this@EntryDetailActivity)
                .setTitle(R.string.muhar_proof)
                .setMessage(message)
                .setNegativeButton(R.string.close, null)
            if (proof is com.innovation313.roshankhata.data.BookSeals.Proof.Sealed) {
                dialog.setPositiveButton(R.string.muhar_proof_share) { _, _ -> shareSealProof(proof) }
            }
            dialog.show()
        }
    }

    /** The proof as a JSON file in cache/proofs (file_paths.xml), shared as text: muhar-RK-000123.json. */
    private fun shareSealProof(proof: com.innovation313.roshankhata.data.BookSeals.Proof.Sealed) {
        val number = entry?.entryNumber.orEmpty()
        lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(cacheDir, "proofs").apply { mkdirs() }
                    val safe = number.replace(Regex("[^A-Za-z0-9-]"), "").ifEmpty { "entry-$entryId" }
                    File(dir, "muhar-$safe.json").apply {
                        writeText(com.innovation313.roshankhata.data.BookSeals.proofFile(proof, number), Charsets.UTF_8)
                    }
                }.getOrNull()
            }
            if (isFinishing || isDestroyed) return@launch
            if (file == null) { Toast.makeText(this@EntryDetailActivity, R.string.share_failed, Toast.LENGTH_SHORT).show(); return@launch }
            try {
                val uri = FileProvider.getUriForFile(this@EntryDetailActivity, "$packageName.fileprovider", file)
                // text/plain, as the backup is: WhatsApp refuses application/json.
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, file.name)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(share, getString(R.string.muhar_proof_share)))
            } catch (_: Exception) {
                Toast.makeText(this@EntryDetailActivity, R.string.share_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
