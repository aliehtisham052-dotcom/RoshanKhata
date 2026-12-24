package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.ui.ChoiceSheet
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.innovation313.roshankhata.data.totals
import com.innovation313.roshankhata.data.DocActions
import com.innovation313.roshankhata.data.DocKind
import com.innovation313.roshankhata.data.DocRefused
import com.innovation313.roshankhata.data.DocStatus
import com.innovation313.roshankhata.data.WordIds
import com.innovation313.roshankhata.data.InvoicePdfExport
import com.innovation313.roshankhata.data.InvoiceSummary
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.written
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.lineTotal
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.InvoiceAdapter
import com.innovation313.roshankhata.ui.NumberWords
import com.innovation313.roshankhata.ui.amountInWords
import com.innovation313.roshankhata.ui.Reminder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.innovation313.roshankhata.ui.dot

/**
 * The Documents screen (29 Oct 2026, schema 40; "Invoices" before): every
 * customer-facing document — quotation, proforma, sales order, delivery
 * challan, invoice — in one list under kind pills, each row its number, its
 * status tag and its total. Printable documents, deliberately NOT the khata
 * ledger: see the class doc on [com.innovation313.roshankhata.data.Invoice].
 * In one line: this screen never reads or writes a balance, a customer name
 * typed or picked here is a plain snapshot, and nothing here can put money on
 * anyone's account.
 *
 * The list only — adding one happens on its own screen,
 * [InvoiceEditorActivity]: the big button opens an invoice straight away, the
 * smaller one above it asks which of the other four first (4 Nov 2026). The
 * three-dot actions follow the document's status ([DocActions], the same rule
 * as the computer's): Accept, Convert to the next kind, Mark as Cancelled,
 * Edit and Delete while it is live; a converted or cancelled document is read,
 * printed and sent, never changed.
 */
class InvoicesActivity : BaseActivity() {

    private lateinit var adapter: InvoiceAdapter
    private lateinit var tvEmpty: TextView

    /** The kind pill: null is every kind. */
    private val kindShown = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    /** A document's PDF is being made or opened: a second tap made and opened it a second time (22 Dec 2026). */
    private var busyDoc = false

    /**
     * [make] prepares a document (its PDF, its caption) off the screen and returns what to do with it, or null when it
     * was refused and said why. One at a time, and a slow one shows it is being made.
     */
    private fun withDoc(make: suspend () -> (() -> Unit)?) {
        if (busyDoc) return
        busyDoc = true
        val making = com.innovation313.roshankhata.ui.PdfMaking.start(this, R.string.pc_pdf_making)
        lifecycleScope.launch {
            var then: (() -> Unit)? = null
            try {
                then = make()
            } finally {
                val open = then
                if (open == null) {
                    busyDoc = false
                    making.failed()
                } else making.done {
                    // Held a moment longer: the next screen takes that long to cover the list.
                    window.decorView.postDelayed({ busyDoc = false }, 600L)
                    open()
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_KIND, kindShown.value)
    }

    private companion object {
        const val STATE_KIND = "kind_shown"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The kind pill as it stood before a turn; it went back to All (22 Dec 2026).
        kindShown.value = savedInstanceState?.getString(STATE_KIND)?.takeIf { DocKind.isSaved(it) }
        setContentView(R.layout.activity_invoices)
        // How this works, the first time it opens on this phone (1 Nov 2026).
        com.innovation313.roshankhata.ui.FeatureIntro.showOnce(this, com.innovation313.roshankhata.ui.FeatureIntro.Topic.DOCUMENTS)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        tvEmpty = findViewById(R.id.tvNoInvoices)

        // Row tap opens the invoice itself; the actions live behind the
        // three-dot button. The owner's point: opening a bill should show
        // the bill, not a menu about it.
        adapter = InvoiceAdapter(
            onOpen = { invoice -> previewPdf(invoice) },
            onMore = { invoice -> showInvoiceActions(invoice) }
        )
        val rv: RecyclerView = findViewById(R.id.rvInvoices)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
        // The newest page first, more as the owner scrolls (23 Oct 2026, the review: every row was read).
        com.innovation313.roshankhata.ui.GrowingList.attach(rv, listLimit) { listShown }

        // The big button is the invoice itself (4 Nov 2026): no picker between a shop and its daily bill.
        com.innovation313.roshankhata.ui.FabRest.on(this, R.id.fabAddInvoice, R.id.rvInvoices)
        findViewById<ExtendedFloatingActionButton>(R.id.fabAddInvoice).setOnClickListener {
            startActivity(Intent(this, InvoiceEditorActivity::class.java).putExtra(InvoiceEditorActivity.EXTRA_KIND, DocKind.INVOICE))
        }
        findViewById<ExtendedFloatingActionButton>(R.id.fabOtherDocs).setOnClickListener { askKindThenAdd() }
        buildKindPills()
        findViewById<android.widget.ImageButton>(R.id.btnInvoiceSettings).setOnClickListener {
            startActivity(Intent(this, InvoiceSettingsActivity::class.java))
        }

        observe()
    }

    private val listLimit = kotlinx.coroutines.flow.MutableStateFlow(com.innovation313.roshankhata.data.ListWindow.PAGE)
    private var listShown = 0

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observe() {
        lifecycleScope.launch {
            kotlinx.coroutines.flow.combine(listLimit, kindShown) { limit, kind -> limit to kind }
                .flatMapLatest { (limit, kind) -> dao.observeDocPage(kind, limit) }
                .collectLatest { list ->
                    listShown = list.size
                    adapter.submit(list)
                    // The long "no invoices yet" invitation only when the book has none at all; a kind pill
                    // with nothing under it says so in one line.
                    tvEmpty.setText(if (kindShown.value == null) R.string.no_invoices else R.string.no_entries_yet)
                    tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                }
        }
    }

    /** The kinds the pill row offers, in the chain's order (the proforma is under All and in the Add picker). */
    private val pillKinds: List<String?> = listOf(null, DocKind.QUOTATION, DocKind.SALES_ORDER, DocKind.CHALLAN, DocKind.INVOICE)

    private fun kindWord(kind: String): String = getString(WordIds.string(DocKind.wordKey(kind)))

    /** All · Quotation · Sales order · Challan · Invoice, the same words as the computer's pills. */
    private fun buildKindPills() {
        val group = findViewById<com.google.android.material.chip.ChipGroup>(R.id.chipKinds)
        pillKinds.forEach { k ->
            val chip = layoutInflater.inflate(R.layout.item_rate_list_chip, group, false) as com.google.android.material.chip.Chip
            chip.id = View.generateViewId()
            chip.text = if (k == null) getString(R.string.range_all) else kindWord(k)
            chip.tag = k ?: ""
            chip.isChecked = k == kindShown.value
            group.addView(chip)
        }
        group.setOnCheckedStateChangeListener { g, ids ->
            val c = ids.firstOrNull()?.let { g.findViewById<com.google.android.material.chip.Chip>(it) } ?: return@setOnCheckedStateChangeListener
            kindShown.value = (c.tag as String).ifEmpty { null }
        }
    }

    /**
     * "Other documents" asks which one first — the four before the invoice, the quotation marked — then opens
     * the form with it. The invoice has its own button, so it is not offered twice (4 Nov 2026).
     */
    private fun askKindThenAdd() {
        // One card per kind with a line on what it is for, one tap opens it (6 Nov 2026, the owner: the plain
        // list of four names with OK and Cancel said nothing about which to choose). The pasted WhatsApp order is
        // the last card, not a third dialog button.
        val kinds = DocKind.saved.filter { it != DocKind.INVOICE }
        val looks = mapOf(
            DocKind.QUOTATION to Triple(R.drawable.ic_feature_invoice, R.color.tile_invoice_fg, R.color.tile_invoice_bg),
            DocKind.PROFORMA to Triple(R.drawable.ic_pdf_doc, R.color.tile_calc_fg, R.color.tile_calc_bg),
            DocKind.SALES_ORDER to Triple(R.drawable.ic_feature_bills, R.color.tile_backup_fg, R.color.tile_backup_bg),
            DocKind.CHALLAN to Triple(R.drawable.ic_truck, R.color.tile_stock_fg, R.color.tile_stock_bg),
        )
        val descs = mapOf(
            DocKind.QUOTATION to R.string.doc_desc_quotation,
            DocKind.PROFORMA to R.string.doc_desc_proforma,
            DocKind.SALES_ORDER to R.string.doc_desc_sales_order,
            DocKind.CHALLAN to R.string.doc_desc_challan,
        )
        val options = kinds.map { k ->
            val (icon, tint, tile) = looks[k] ?: Triple(R.drawable.ic_feature_invoice, R.color.tile_invoice_fg, R.color.tile_invoice_bg)
            com.innovation313.roshankhata.ui.ChoiceSheet.Option(
                kindWord(k), descs[k]?.let { getString(it) }, icon = icon, iconTint = tint, tile = tile
            )
        } + com.innovation313.roshankhata.ui.ChoiceSheet.Option(
            getString(R.string.order_paste), getString(R.string.doc_desc_paste),
            icon = R.drawable.ic_action_whatsapp, iconTint = R.color.tile_followup_fg, tile = R.color.tile_followup_bg
        )
        com.innovation313.roshankhata.ui.ChoiceSheet.show(this, getString(R.string.doc_pick_kind), options) { which ->
            if (which >= kinds.size) pasteOrder()
            else startActivity(Intent(this, InvoiceEditorActivity::class.java).putExtra(InvoiceEditorActivity.EXTRA_KIND, kinds[which]))
        }
    }

    /**
     * The order the owner copied from the customer's WhatsApp chat opens as a new sales order, its lines read from
     * the message against the shop's products ([com.innovation313.roshankhata.data.OrderPaste]); nothing is saved
     * until he checks it and presses Save. Read from the clipboard only now, when he asks.
     */
    private fun pasteOrder() {
        val clip = getSystemService(android.content.ClipboardManager::class.java)
        val text = runCatching { clip?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()?.trim().orEmpty()
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.order_paste_empty, Toast.LENGTH_LONG).show()
            return
        }
        startActivity(
            Intent(this, InvoiceEditorActivity::class.java)
                .putExtra(InvoiceEditorActivity.EXTRA_KIND, DocKind.SALES_ORDER)
                .putExtra(InvoiceEditorActivity.EXTRA_PASTED_ORDER, text.take(com.innovation313.roshankhata.data.OrderPaste.MAX_CHARS))
        )
    }

    // ---------- Viewing / deleting a saved invoice ----------

    private fun showInvoiceActions(invoice: InvoiceSummary) {
        // No "Preview" here: tapping the row itself already opens the printed
        // design (previewPdf), so the same action in this list was a second
        // door to the same room. View stays — it is the plain itemised
        // readout for checking figures, which the printed design is not.
        // What the status allows comes from DocActions, the computer's rule too: a converted or
        // cancelled document offers no Edit, Convert, Cancel or Delete.
        val live = DocActions.canEdit(invoice.status)
        val target = DocActions.convertTarget(invoice.kind, invoice.status)
        val options = ArrayList<Pair<ChoiceSheet.Option, () -> Unit>>()
        options += ChoiceSheet.view(getString(R.string.view)) to { viewInvoice(invoice) }
        if (live) options += ChoiceSheet.edit(getString(R.string.edit)) to { editInvoice(invoice) }
        options += ChoiceSheet.whatsapp(getString(R.string.invoice_send_whatsapp)) to { sendPdfToCustomer(invoice.id, invoice.invoiceNumber) }
        options += ChoiceSheet.pdf(getString(R.string.invoice_share_pdf)) to { sharePdf(invoice.id, invoice.invoiceNumber) }
        if (DocActions.canAccept(invoice.kind, invoice.status)) options += ChoiceSheet.done(getString(R.string.doc_accept)) to { acceptDocument(invoice) }
        if (target != null) options += ChoiceSheet.Option(getString(R.string.doc_convert_to, kindWord(target)), icon = R.drawable.ic_arrow_forward, iconTint = R.color.tile_invoice_fg, tile = R.color.tile_invoice_bg) to { convertDocument(invoice, target) }
        if (DocActions.canCancel(invoice.status)) options += ChoiceSheet.stop(getString(R.string.mark_cancelled)) to { confirmCancelDocument(invoice) }
        if (live) options += ChoiceSheet.delete(getString(R.string.delete)) to { confirmDeleteInvoice(invoice) }
        ChoiceSheet.show(this, invoice.customerName, options.map { it.first }) { which -> options.getOrNull(which)?.second?.invoke() }
    }

    // ---------- Where a document goes next: accept, convert, cancel ----------

    /**
     * Why a document cannot be changed any more: "was converted" only when it was; one cancelled or deleted meanwhile
     * is said to be that (22 Dec 2026).
     */
    private suspend fun notLiveText(id: Long): String {
        val now = withContext(Dispatchers.IO) { runCatching { dao.getInvoice(id) }.getOrNull() }
        val converted = now != null && !now.isDeleted && now.status == DocStatus.CONVERTED
        return getString(if (converted) R.string.doc_locked else R.string.doc_already_gone)
    }

    /** A refused document write in the owner's words: [notLiveText] for one no longer live, else the app's "not saved". */
    private suspend fun docFailText(id: Long, e: Throwable): String {
        val why = (e as? DocRefused)?.why
        if (why == DocRefused.Why.NOT_LIVE || why == DocRefused.Why.NOT_FOUND) return notLiveText(id)
        val key = why?.let { DocActions.refusalWordKey(it) }
        return if (key != null) getString(WordIds.string(key)) else getString(R.string.action_failed_detail, e.message ?: e.javaClass.simpleName)
    }

    private fun tell(text: String) {
        MaterialAlertDialogBuilder(this).setTitle(R.string.documents_title).setMessage(text).setPositiveButton(R.string.ok, null).show()
    }

    /** OPEN → ACCEPTED (a quotation, a proforma, a sales order): changing the book, so the book's own gate. */
    private fun acceptDocument(invoice: InvoiceSummary) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { acceptDocument(invoice) }) return
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { runCatching { dao.acceptDocument(invoice.id) } }
                .onFailure { tell(docFailText(invoice.id, it)) }
        }
    }

    /** The step on: the DAO copies the document into [to] and marks this one converted; the new one opens. */
    private fun convertDocument(invoice: InvoiceSummary, to: String) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { convertDocument(invoice, to) }) return
        lifecycleScope.launch {
            val made = withContext(Dispatchers.IO) { runCatching { dao.convertDocument(invoice.id, to) } }
            val id = made.getOrElse { tell(docFailText(invoice.id, it)); return@launch }
            // The new document is of another kind: show every kind so it is in the list, then open it.
            val group = findViewById<com.google.android.material.chip.ChipGroup>(R.id.chipKinds)
            for (i in 0 until group.childCount) {
                val ch = group.getChildAt(i) as com.google.android.material.chip.Chip
                if (ch.tag == "") group.check(ch.id)
            }
            kindShown.value = null
            // The step shown in its chain first (3 Nov 2026, the owner's mockup "Documents — the chain"); Preview
            // opens the new document as the convert used to at once.
            val open: () -> Unit = { openPdf(id) }
            val chain = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.DocChain.of(dao, id) }.getOrDefault(emptyList()) }
            if (chain.size < 2 || isFinishing || isDestroyed) { if (!isFinishing && !isDestroyed) open(); return@launch }
            val what = com.innovation313.roshankhata.ui.DocConvertedSheet.line(resources, invoice.customerName, invoice.itemCount, invoice.grandTotal, to)
            // The new document to the customer's chat from the same sheet (3 Nov 2026): a sales order made into a challan
            // is when "your order is ready" is said, and the document itself says it.
            val madeNumber = chain.lastOrNull { it.number != null }?.number ?: invoice.invoiceNumber
            com.innovation313.roshankhata.ui.DocConvertedSheet.show(this@InvoicesActivity, chain, { kindWord(it) }, what, open,
                onSend = { sendPdfToCustomer(id, madeNumber) })
        }
    }

    /** Cancel keeps the document on record under its number (delete nothing, reverse it); asked first, in red. */
    private fun confirmCancelDocument(invoice: InvoiceSummary) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { confirmCancelDocument(invoice) }) return
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.mark_cancelled) dot invoice.invoiceNumber)
            .setMessage(getString(R.string.doc_cancel_confirm, invoice.invoiceNumber))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.mark_cancelled) { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { runCatching { dao.cancelDocument(invoice.id) } }
                        .onFailure { tell(docFailText(invoice.id, it)) }
                }
            }
            .show()
            .also { d -> d.getButton(android.app.AlertDialog.BUTTON_POSITIVE)?.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.bal_owed_to_me)) }
    }

    /**
     * The invoice, to the customer it was written for, without a contact hunt.
     *
     * The generic share sheet asks the owner to pick an app and then pick the
     * person — for an invoice that already carries that person's number, both
     * questions are already answered, and picking the wrong name from a
     * contact list sends someone else's bill to them.
     *
     * WhatsApp exposes no documented way to attach a file to a named chat.
     * The undocumented "jid" extra usually opens the right one; when it does
     * not, WhatsApp falls back to its own picker with the PDF already
     * attached, which is still one step fewer than the share sheet. If
     * WhatsApp is not installed at all the plain chooser opens instead, so
     * the invoice can still go out by email or Bluetooth.
     */
    private fun sendPdfToCustomer(invoiceId: Long, docNumber: String) {
        withDoc {
            val full = dao.getInvoice(invoiceId) ?: return@withDoc null

            val number = full.customerPhone?.let { Reminder.toWhatsAppNumber(it) }
            if (number.isNullOrBlank()) {
                // No number on this document: say so, and offer the place it is written. The words used to be the
                // khata's ("none saved for this party"), and a number added there changed nothing here (22 Dec 2026).
                sayNoPhone(full)
                return@withDoc null
            }

            val uri = buildPdfUri(full.id) ?: return@withDoc null

            val caption = captionFor(invoiceId)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, docNumber)
                caption?.let { putExtra(Intent.EXTRA_TEXT, it) }
                putExtra("jid", "$number@s.whatsapp.net")
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val open: () -> Unit = {
                // L103 (8 Nov 2026 review): a phone with only WhatsApp Business was told WhatsApp was not installed.
                val sent = try { startActivity(send); true } catch (_: android.content.ActivityNotFoundException) {
                    try { startActivity(Intent(send).setPackage("com.whatsapp.w4b")); true } catch (_: android.content.ActivityNotFoundException) { false }
                }
                if (sent) {
                    // The send log (J2): WhatsApp was opened on the customer's chat with the PDF ("shared", never "delivered") — logged for
                    // the document's customer only when this chat is his number (BC-796: a document edited to another customer after it was
                    // made from his sale went to that other number).
                    lifecycleScope.launch { logSent(sentPartyTo(invoiceId, full.customerPhone)) }
                } else {
                    Toast.makeText(this@InvoicesActivity, R.string.whatsapp_not_installed, Toast.LENGTH_LONG).show()
                    busyDoc = false
                    sharePdf(invoiceId, docNumber)
                }
            }
            open
        }
    }

    /** The document carries no number: said, with Edit, where the number is written. */
    private fun sayNoPhone(doc: com.innovation313.roshankhata.data.Invoice) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.documents_title)
            .setMessage(R.string.doc_no_phone)
            .setNegativeButton(R.string.close, null)
            .apply {
                // A converted or cancelled one cannot be edited: said, with no way offered that would refuse.
                if (DocActions.canEdit(doc.status)) setPositiveButton(R.string.edit) { _, _ -> openEditor(doc.id) }
            }
            .show()
    }

    /**
     * The few lines that go with the file (6 Nov 2026, the owner: a bare "INV-000001_Tgg.pdf" told the customer
     * nothing until opened): the shop and the document, its total, the day it is due, thanks — in the app's
     * language, in the shop's voice, no advertisement for the app (the sheet itself carries its "Made with").
     * A challan has no prices, so no total. WhatsApp shows it as the file's caption on most phones; where it
     * does not, the file still goes.
     */
    private suspend fun captionFor(invoiceId: Long): String? {
        val full = dao.getInvoice(invoiceId) ?: return null
        val items = dao.invoiceItems(invoiceId)
        val shop = com.innovation313.roshankhata.data.BusinessProfile.businessName(this)?.takeIf { it.isNotBlank() }
        val head = listOfNotNull(shop, kindWord(full.kind) + " " + full.invoiceNumber).joinToString(" — ")
        return buildString {
            append(head)
            if (com.innovation313.roshankhata.data.DocKind.showsPrices(full.kind)) {
                append("\n").append(getString(R.string.invoice_caption_total, Format.ltr(Format.money(full.totals(items).grandTotal))))
            }
            full.dueDate?.let { append("\n").append(getString(R.string.due_date_set, Format.dateOnly(it))) }
            append("\n\n").append(getString(R.string.pdf_label_thank_you))
        }
    }

    /** Builds the PDF file itself, or null after reporting why. */
    private suspend fun buildPdfFile(invoiceId: Long): java.io.File? {
        val full = dao.getInvoice(invoiceId) ?: return null
        val items = dao.invoiceItems(invoiceId)

        val file = withContext(Dispatchers.IO) {
            // A page that cannot be drawn is "could not be made", as the credit and debit notes' doors say, never a closed app (R7a-23).
            try { InvoicePdfExport.build(this@InvoicesActivity, full, items) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { android.util.Log.w("InvoicePdf", "A document's PDF could not be drawn", e); null }
        }
        if (file == null) {
            Toast.makeText(this@InvoicesActivity, R.string.invoice_pdf_failed, Toast.LENGTH_LONG).show()
        }
        return file
    }

    /** Builds the PDF and returns a shareable uri, or null after reporting why. */
    private suspend fun buildPdfUri(invoiceId: Long): android.net.Uri? {
        val file = buildPdfFile(invoiceId) ?: return null
        return androidx.core.content.FileProvider.getUriForFile(
            this@InvoicesActivity, "$packageName.fileprovider", file
        )
    }

    /**
     * The invoice in its printed design, opened to read — not sent anywhere.
     *
     * Built from the design already saved on the invoice, exactly as sharing
     * does, so what is previewed is what the customer receives. Nothing here
     * writes: the file lands in the share cache and the invoice row is not
     * touched.
     */
    private fun previewPdf(invoice: InvoiceSummary) = openPdf(invoice.id)

    private fun openPdf(id: Long) = withDoc {
        val file = buildPdfFile(id) ?: return@withDoc null
        val party = sentPartyOf(id)
        val open: () -> Unit = {
            com.innovation313.roshankhata.ui.PdfShare.open(this@InvoicesActivity, file, sentParty = party, sentKind = com.innovation313.roshankhata.data.SentKind.PDF)
        }
        open
    }

    private fun editInvoice(invoice: InvoiceSummary) {
        // A converted or cancelled document is never edited (the editor and the DAO refuse it too).
        if (!DocActions.canEdit(invoice.status)) { lifecycleScope.launch { tell(notLiveText(invoice.id)) }; return }
        openEditor(invoice.id)
    }

    private fun openEditor(id: Long) {
        startActivity(Intent(this, InvoiceEditorActivity::class.java).putExtra(InvoiceEditorActivity.EXTRA_INVOICE_ID, id))
    }

    /**
     * Shares the invoice in the design it was already saved with.
     *
     * This used to open a template picker first, which the owner rightly
     * called pointless: the design is chosen on step 3 while the invoice is
     * being written, so asking again at share time is asking a question
     * already answered — and worse, it made picking a different one here
     * quietly rewrite the saved invoice's design as a side effect of
     * sharing it. Changing the design now belongs where it always belonged,
     * in Edit, which reopens that same step 3 carousel.
     */
    private fun sharePdf(invoiceId: Long, docNumber: String) {
        withDoc {
            val uri = buildPdfUri(invoiceId) ?: return@withDoc null
            val caption = captionFor(invoiceId)
            val party = sentPartyOf(invoiceId)

            val share = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, docNumber)
                caption?.let { putExtra(Intent.EXTRA_TEXT, it) }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val open: () -> Unit = {
                startActivity(Intent.createChooser(share, getString(R.string.invoice_share_pdf)))
                logSent(party)
            }
            open
        }
    }

    /**
     * The customer a document's PDF is for in the send log (J2, 7 Dec 2026: invoice PDFs were never logged): the khata entry it
     * was made from, followed back through the documents it was converted from ([com.innovation313.roshankhata.data.HudhudSendLog.partyOfDocument]);
     * 0 for a document typed from scratch, whose customer name is only a snapshot and is never matched to a customer by its letters.
     */
    private suspend fun sentPartyOf(invoiceId: Long): Long = withContext(Dispatchers.IO) {
        runCatching {
            com.innovation313.roshankhata.data.HudhudSendLog.partyOfDocument(
                invoiceId,
                { id -> dao.getInvoice(id)?.let { com.innovation313.roshankhata.data.HudhudSendLog.DocLink(it.sourceEntryId, it.sourceDocId) } },
                { entryId -> dao.getEntry(entryId)?.partyId }
            )
        }.getOrDefault(0L)
    }

    /**
     * [sentPartyOf], only when the number the PDF went to ([sentTo], the document's own) is that customer's saved number
     * ([com.innovation313.roshankhata.data.HudhudSendLog.partyIfSentTo], BC-796); else 0 — never the wrong man.
     */
    private suspend fun sentPartyTo(invoiceId: Long, sentTo: String?): Long {
        val party = sentPartyOf(invoiceId)
        if (party <= 0L) return 0L
        val saved = withContext(Dispatchers.IO) { runCatching { dao.getParty(party)?.phone }.getOrNull() }
        return com.innovation313.roshankhata.data.HudhudSendLog.partyIfSentTo(party, saved, sentTo)
    }

    /** A document's PDF handed on for a customer: the send log's mark ("shared", never "delivered"); nothing for no customer. */
    private fun logSent(party: Long) {
        if (party > 0L) com.innovation313.roshankhata.data.SendLog.record(this, party, com.innovation313.roshankhata.data.SentKind.PDF)
    }

    /**
     * A plain itemised readout, not yet the printed design — good enough to
     * check an invoice's numbers without generating a file for it.
     */
    private fun viewInvoice(invoice: InvoiceSummary) {
        lifecycleScope.launch {
            val full = dao.getInvoice(invoice.id) ?: return@launch
            val items = dao.invoiceItems(invoice.id)
            val totals = full.totals(items)

            val source = full.sourceDocId?.let { dao.getInvoice(it) }
            // A challan's paper has no prices, so its View says none either: the goods and how many (BC-3058).
            val prices = com.innovation313.roshankhata.data.DocKind.showsPrices(full.kind)
            val body = buildString {
                // The kind and where it stands, then the number and the day.
                append(kindWord(full.kind) dot if (full.status != DocStatus.OPEN) getString(WordIds.string(DocStatus.wordKey(full.status))) else null)
                append("\n")
                append(invoice.invoiceNumber dot Format.dateOnly(invoice.invoiceDate))
                source?.let {
                    append("\n")
                    append(getString(R.string.doc_converted_from, it.invoiceNumber))
                }
                full.dueDate?.let {
                    append("\n")
                    append(getString(R.string.due_date_set, Format.dateOnly(it)))
                }
                append("\n\n")
                items.forEach { item ->
                    append(item.itemName)
                    append("  —  ")
                    append(Format.qty(item.quantity, item.unit))
                    if (prices) {
                        append(" × ")
                        append(Format.moneyLtr(item.rate))
                        append("  =  ")
                        append(Format.moneyLtr(item.lineTotal))
                    }
                    append("\n")
                }
                if (!prices) return@buildString
                append("\n")
                append(getString(R.string.invoice_subtotal, Format.ltr(Format.money(totals.subtotal))))
                if (totals.discountAmount > 0) {
                    append("\n")
                    append(
                        if (full.discountAmount != null) getString(R.string.invoice_discount_amount_line, Format.ltr(Format.money(totals.discountAmount)))
                        else getString(R.string.invoice_discount_line, Format.plain(full.discountPercent ?: 0.0), Format.ltr(Format.money(totals.discountAmount)))
                    )
                }
                if (totals.taxAmount > 0) {
                    append("\n")
                    append(getString(R.string.invoice_tax_line, Format.plain(full.taxPercent ?: 0.0), Format.ltr(Format.money(totals.taxAmount))))
                }
                // A minus round-off is a charge too; it was left out of this box and of nothing else (22 Dec 2026).
                if (totals.additionalCharge != 0.0) {
                    append("\n")
                    append(full.additionalChargeLabel.orEmpty())
                    append(": ")
                    append(Format.ltr(Format.signedIfNegative(totals.additionalCharge)))
                }
                append("\n")
                append(getString(R.string.invoice_total, Format.ltr(Format.money(totals.grandTotal))))
                if (full.receivedAmount != null) {
                    append("\n")
                    append(getString(R.string.invoice_received_line, Format.ltr(Format.money(totals.received))))
                    append("\n")
                    append(getString(R.string.invoice_balance_due_line, Format.ltr(Format.signedIfNegative(totals.balanceDue))))
                }
                append("\n")
                append(NumberWords.amountInWords(this@InvoicesActivity, totals.grandTotal))
            }

            val dialog = MaterialAlertDialogBuilder(this@InvoicesActivity)
                .setTitle(invoice.customerName)
                .setMessage(body)
                .setPositiveButton(R.string.ok, null)
            // The document this one was made from opens from here (the "From Q-…" link).
            source?.let { from ->
                dialog.setNeutralButton(getString(R.string.doc_converted_from, from.invoiceNumber)) { _, _ -> openPdf(from.id) }
            }
            dialog.show()
        }
    }

    private fun confirmDeleteInvoice(invoice: InvoiceSummary) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { confirmDeleteInvoice(invoice) }) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete)
            .setMessage(getString(R.string.delete_invoice_confirm, Format.ltr(invoice.invoiceNumber)))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    var done = false
                    // A failed write was said already ("not saved"); no "deleted" after it (23 Oct 2026).
                    if (!AppScope.written { done = dao.deleteDocument(invoice.id) }) return@launch
                    // Refused in the DAO: converted or cancelled meanwhile (another device, a stale menu).
                    val said = if (done) getString(R.string.invoice_deleted) else notLiveText(invoice.id)
                    Toast.makeText(this@InvoicesActivity, said, Toast.LENGTH_LONG).show()
                }
            }
            .show()
            // Red, as Cancel's is.
            .also { d -> d.getButton(android.app.AlertDialog.BUTTON_POSITIVE)?.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.bal_owed_to_me)) }
    }
}
