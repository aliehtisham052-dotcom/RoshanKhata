package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.promiseDay
import com.innovation313.roshankhata.data.promiseKept
import com.innovation313.roshankhata.data.record
import com.innovation313.roshankhata.data.state

import com.innovation313.roshankhata.data.choices

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.ui.ChoiceSheet
import com.innovation313.roshankhata.data.UnitWords
import com.innovation313.roshankhata.data.TradeVocab
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.SmartSuggest
import com.innovation313.roshankhata.ui.attach
import com.innovation313.roshankhata.ui.asSuggestions
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.withStarters
import com.innovation313.roshankhata.ui.DateRangeFilter
import com.innovation313.roshankhata.ui.DateTimeField
import com.innovation313.roshankhata.ui.fillDialogHeight
import com.innovation313.roshankhata.ui.putWhole

import android.app.Dialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.written
import com.innovation313.roshankhata.data.BatchOption
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.ProductName
import com.innovation313.roshankhata.data.BusinessProfile
import com.innovation313.roshankhata.data.QrTag
import com.innovation313.roshankhata.ui.QrImage
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.SeasonBook
import com.innovation313.roshankhata.data.TradeFeatures
import com.innovation313.roshankhata.data.EntryItem
import com.innovation313.roshankhata.data.RateType
import com.innovation313.roshankhata.data.RateOffer
import com.innovation313.roshankhata.data.LineDraft
import com.innovation313.roshankhata.data.EntryEffect
import com.innovation313.roshankhata.data.EntryLines
import com.innovation313.roshankhata.data.LastRate
import com.innovation313.roshankhata.data.EntryWithItems
import com.innovation313.roshankhata.data.CreditLimit
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.WordIds
import com.innovation313.roshankhata.screens.balanceSideWord
import com.innovation313.roshankhata.data.PartyPhoto
import com.innovation313.roshankhata.data.PdfExport
import com.innovation313.roshankhata.data.BillPhoto
import com.innovation313.roshankhata.data.ScannedBill
import com.innovation313.roshankhata.data.ScannedItem
import com.innovation313.roshankhata.data.ScannedPayment
import com.innovation313.roshankhata.ui.BillScanFlow
import com.google.android.material.chip.ChipGroup
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.PaymentRef
import com.innovation313.roshankhata.data.Recovery
import com.innovation313.roshankhata.ui.EntryAdapter
import com.innovation313.roshankhata.ui.EntryRow
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.Reminder
import com.innovation313.roshankhata.ui.SeasonText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import com.innovation313.roshankhata.data.Digits

/**
 * A single party's ledger: full entry history with running balances,
 * plus the two core actions — "I Gave" and "I Got".
 */
class PartyDetailActivity : BaseActivity() {

    companion object {
        /** How many of the newest lines the customer screen draws before the whole ledger has loaded. */
        const val FIRST_PAGE = 150

        const val EXTRA_PARTY_ID = "party_id"

        /** How long the entry just written wears its "New" look. */
        private const val NEW_ENTRY_MS = 4500L

        /**
         * Open this entry on the full add-entry form, to edit it. The only
         * way to change an entry carrying items, rates or free goods; the
         * small dialog on the entry screen cannot show a list honestly.
         */
        const val EXTRA_EDIT_ENTRY_ID = "edit_entry_id"

        /** A camera capture waiting to come back, kept across a rebuild. */
        private const val STATE_CAMERA_PATH = "camera_path"
        // The list as the owner had it: its order, its days, and what he had ticked.
        private const val STATE_SORT = "entries_sort"
        private const val STATE_FROM = "entries_from"
        private const val STATE_TO = "entries_to"
        private const val STATE_RANGE_LABEL = "entries_range_label"
        private const val STATE_SELECTING = "entries_selecting"
        private const val STATE_SELECTED = "entries_selected"
        private const val STATE_SCAN_CAMERA_PATH = "scan_camera_path"
        private const val STATE_CAMERA_TARGET = "camera_target"
        private const val STATE_PENDING_BILL = "pending_bill_photo"

        /**
         * The add-entry form as it stood (23 Oct 2026, the review, R41), a small Bundle of its own:
         * put back by [reopenSavedForm] when the screen is rebuilt with the form open.
         */
        private const val STATE_ENTRY_FORM = "entry_form"
        private const val F_GIVEN = "given"
        private const val F_EDIT = "edit_id"
        private const val F_AMOUNT = "amount"
        private const val F_AMOUNT_OWN = "amount_own"
        private const val F_AMOUNT_BY_ITEMS = "amount_by_items"
        private const val F_NOTE = "note"
        private const val F_TIME = "time"
        private const val F_CASH = "rate_cash"
        private const val F_LINES = "lines"
        private const val F_ITEM = "item"
        private const val F_QTY = "qty"
        private const val F_UNIT = "unit"
        private const val F_RATE = "rate"
        private const val F_AUTO_RATE = "auto_rate"
        private const val F_EDIT_INDEX = "edit_index"
        private const val F_BATCH = "batch"
        private const val F_RECOVERY = "recovery"
        private const val F_METHOD = "method"
        private const val F_REF = "payment_ref"
        /** A supplier's "I got": Money (true) or Goods on credit (false) — T43, 17 Nov 2026. Kept only on a supplier's "I got". */
        private const val F_SUPPLIER_MONEY = "supplier_money"
        private const val F_QARZ = "qarz"
        private const val F_PAID_NOW = "paid_now"
        private const val F_DETAILS = "details_open"
        private const val F_DUE = "due"
        private const val F_DUE_TOUCHED = "due_touched"
        /** The signature drawn on the form (17 Nov 2026, L024): changed, and the file its picture waits in (none: removed). */
        private const val F_SIG_CHANGED = "sig_changed"
        private const val F_SIG_FILE = "sig_file"
        /** The two product offers' ticks for the item in the boxes (17 Nov 2026, L024). */
        private const val F_TICK_RATE = "tick_update_rate"
        private const val F_TICK_ADD = "tick_add_product"
        /** The form as it opened (5 Nov 2026), kept with it so a form put back after a rebuild still knows what was typed. */
        private const val F_BASELINE = "baseline"

        /**
         * A spoken entry, handed over from the ledger for the owner to check.
         *
         * Pre-filled, never saved: it lands in the normal dialog so the credit
         * limit warning and every other check still run, and so a mishearing
         * is caught before it reaches the books rather than after.
         */
        const val EXTRA_VOICE_AMOUNT = "voice_amount"
        const val EXTRA_VOICE_IS_GIVEN = "voice_is_given"

        /**
         * The moment a spoken entry said it happened (16 Nov 2026: "Ali ko kal 500 diye", "12/11 ko …"), as [Hudhud.entryTime] makes
         * it: that day at the time of day it was said. The form opens on it, never later than now; absent: now, as before.
         */
        const val EXTRA_VOICE_TIME = "voice_time"

        /**
         * Goods said with a count and no price (8 Dec 2026, BC-808: "Ali Raza ne 2 bori urea li"): the form opens with its amount
         * EMPTY for the owner to type, the goods in its note ([EXTRA_PREFILL_NOTE]); a count is never put in the amount.
         */
        const val EXTRA_VOICE_ASK_AMOUNT = "voice_ask_amount"

        /**
         * A payment a wallet or bank app announced (PaymentVoice, 5 Nov 2026), beside [EXTRA_VOICE_AMOUNT]: the
         * note, the way it was paid (a PaymentMethod key) and its reference, put in the form for the owner to
         * check. Like the spoken amount, nothing is saved until Save.
         */
        const val EXTRA_PREFILL_NOTE = "prefill_note"
        const val EXTRA_PREFILL_METHOD = "prefill_method"
        const val EXTRA_PREFILL_REF = "prefill_ref"
    }

    /**
     * Set while an entry dialog is open and waiting for a bill photo.
     *
     * The picker takes over the screen, so the dialog is not on top when the
     * result comes back — the callback updates this and the button, and the
     * dialog reads it when Save is pressed.
     */
    private var pendingBillPhoto: String? = null

    /**
     * A bill photo that came back with no form open to take it (23 Oct 2026,
     * the review): the screen was rebuilt while the camera was in front —
     * turned, a scanner connecting, Android reclaiming it — and the form went
     * with it. The photo is kept for the next new entry's form (its chip
     * says it is there) instead of being deleted as a cancelled form's.
     */
    private var billPhotoKept = false

    /** The add-entry form while it is open: dismissed with the screen, so its window is never leaked. */
    private var entryDialog: androidx.appcompat.app.AlertDialog? = null

    /** The open form's state as a Bundle, for [onSaveInstanceState] (R41); null with no form open. */
    private var entryFormState: (() -> Bundle)? = null

    /** The bill photo of the entry being written now: no longer the form's, given back to it if the write fails. */
    private var billPhotoInWrite: String? = null
    private var billButton: com.google.android.material.button.MaterialButton? = null

    private val pickBillPhoto = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri: android.net.Uri? ->
        if (uri != null) saveBillPhoto(uri, null)
    }

    /**
     * Keep a bill, wherever it came from.
     *
     * [temp] is the camera's working file when the photo was just taken, and
     * null when it was picked from the phone — in that case the picture
     * belongs to the owner's gallery and is not ours to delete.
     */
    private fun saveBillPhoto(uri: android.net.Uri, temp: java.io.File?) {
        lifecycleScope.launch {
            val path = withContext(Dispatchers.IO) {
                BillPhoto.save(this@PartyDetailActivity, uri)
            }
            temp?.delete()
            if (path == null) {
                Toast.makeText(
                    this@PartyDetailActivity,
                    R.string.bill_photo_failed,
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            // Replacing an earlier pick: the old file is nothing but bytes now.
            BillPhoto.delete(pendingBillPhoto)
            pendingBillPhoto = path
            // No form to take it (this screen was rebuilt while the camera was up): kept for the next one.
            billPhotoKept = entryDialog?.isShowing != true
            billButton?.setText(R.string.entry_bill_chip_done)
        }
    }

    // ---------- Scan bill (1 Oct) ----------
    //
    // The same flow as a supplier's bill (BillScanFlow): scanner, camera or
    // gallery, read on the phone, checked line by line. On a customer's sale
    // the ticked lines join the entry's item list, the bill's picture becomes
    // the entry's bill photo, and nothing is saved until the owner presses
    // Save. The entry form stays open behind the scanner, so the open form
    // hands in [onScanUsed]; with no form open, a reading is let go.

    private val scanFlow = BillScanFlow(
        activity = this,
        onPhoto = { uri, temp -> readScannedBill(uri, temp) },
        onNothing = {}
    )

    /** Set while a sale form is open: what to do with the lines the owner kept. */
    private var onScanUsed: ((ScannedBill, List<ScannedItem>, String?) -> Unit)? = null

    /**
     * Set while an "I got" form is open: what to do with a payment slip the
     * owner checked (amount, reference, date) and the slip's kept photo.
     */
    private var onPaymentScanUsed: ((ScannedPayment, String?) -> Unit)? = null

    /**
     * Which reading the picture on its way back is for. One BillScanFlow
     * serves both (its launchers must be registered once, up front), and only
     * one form, and so one kind of scan, can be open at a time.
     */
    private var scanForPayment = false

    private fun readScannedBill(photo: android.net.Uri, temp: java.io.File?) {
        if (scanForPayment) {
            readScannedPayment(photo, temp)
            return
        }
        lifecycleScope.launch {
            val known = runCatching { dao.productsOnce().map { it.name } }.getOrDefault(emptyList())
            when (val outcome = BillScanFlow.read(this@PartyDetailActivity, photo, temp, known, emptyList())) {
                is BillScanFlow.Outcome.Found -> BillScanFlow.review(
                    activity = this@PartyDetailActivity,
                    bill = outcome.bill,
                    keptPhoto = outcome.keptPhoto,
                    showSupplier = false,
                    onUse = { kept ->
                        val use = onScanUsed
                        // The form was closed meanwhile (screen restarted):
                        // nothing to put the lines into, so the copy goes too.
                        if (use == null) BillPhoto.delete(outcome.keptPhoto)
                        else use(outcome.bill, kept, outcome.keptPhoto)
                    },
                    onCancel = {}
                )
                else -> BillScanFlow.showProblem(this@PartyDetailActivity, outcome) {}
            }
        }
    }

    private fun readScannedPayment(photo: android.net.Uri, temp: java.io.File?) {
        lifecycleScope.launch {
            when (val outcome = BillScanFlow.readPayment(this@PartyDetailActivity, photo, temp)) {
                is BillScanFlow.Outcome.PaymentFound -> BillScanFlow.reviewPayment(
                    activity = this@PartyDetailActivity,
                    payment = outcome.payment,
                    keptPhoto = outcome.keptPhoto,
                    onUse = { payment ->
                        val use = onPaymentScanUsed
                        // The form was closed meanwhile: the copy goes too.
                        if (use == null) BillPhoto.delete(outcome.keptPhoto)
                        else use(payment, outcome.keptPhoto)
                    },
                    onCancel = {}
                )
                else -> BillScanFlow.showProblem(this@PartyDetailActivity, outcome, forPayment = true) {}
            }
        }
    }

    private var partyId: Long = 0
    private var partyName: String = ""
    private var partyPhone: String? = null
    /** Party.noEntryShare (v23): skip the after-entry WhatsApp offer. */
    private var noEntryShare: Boolean = false
    /**
     * Party.isCustomer. The after-entry offer's words ("written to your
     * account as udhar") are a shop speaking to its customer; a supplier is
     * never offered it (2 Oct).
     */
    private var partyIsCustomerAccount: Boolean = false
    /** Party.harvestPromise (v28): "I'll pay after the harvest" date. */
    private var harvestPromise: Long? = null

    /**
     * The promised day as the screen says it: only while he still owes (4 Nov 2026, the owner's phone). The day is
     * kept on the customer for the balance as a whole, and an entry deleted to the bin left "Promised: 11 Nov" over a
     * settled account. It is not cleared there: a soft delete must lose nothing, and the entry back from the bin
     * brings the day back with the balance. Follow-up, Home, Cash flow and the statement already read it this way.
     */
    private fun livePromise(): Long? = harvestPromise?.takeIf { Money.isPositive(currentBalance) }

    /** The due date chosen in the open entry form, and whether it was touched (13 Oct). */
    private var entryDue: Long? = null
    private var entryDueTouched = false
    private var currentBalance: Double = 0.0
    private var creditLimit: Double? = null

    /** The price list this customer buys at (PriceTier, schema 47); null = the ordinary one. */
    private var priceTier: String? = null
    private var currentRows: List<EntryRow> = emptyList()

    /** The entries' filter and sort, off the main thread, the newest asking only (renderEntries). */
    private val entryRender by lazy { com.innovation313.roshankhata.ui.LatestRender(lifecycleScope) }

    /**
     * Select-and-delete for this party's own history — the bounded
     * replacement for the "Delete all customers" button removed from the
     * Recycle Bin (see KhataDao.softDeleteOwnEntries). Scoped to whichever
     * entries are on screen for THIS party, never the whole ledger.
     */
    private var selectionMode = false
    private val selectedEntryIds = mutableSetOf<Long>()
    private lateinit var bottomBarContainer: View
    private lateinit var buttonBar: View
    private lateinit var selectionBar: View
    private lateinit var btnSelectAllEntries: MaterialButton
    private lateinit var btnDeleteSelected: MaterialButton
    /** The top of the page while entries are being chosen (8 Nov 2026): a close button and "n selected". */
    private lateinit var selectionHeader: View
    private lateinit var tvSelectionCount: TextView
    private lateinit var reminderBar: View

    private lateinit var etSearchEntries: EditText
    private lateinit var ivAvatar: ImageView
    private lateinit var tvInitials: TextView

    private val pickPhoto = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) savePhoto(uri)
    }

    /**
     * Which photo the camera is being opened for.
     *
     * One launcher serves both the customer's photo and a bill, because the
     * camera does not care which, and two launchers would be two places to
     * get the clean-up wrong.
     */
    private enum class PhotoTarget { PARTY, BILL }

    /**
     * The capture in flight, if any.
     *
     * Held as a path rather than a Uri because both are needed afterwards: the
     * Uri to read the picture back, the File to delete it. And kept across
     * [onSaveInstanceState] because the camera is another app — Android is
     * free to destroy this screen while it is in front, and a photo that came
     * back to a screen that had forgotten it asked would be a photo lost after
     * the owner had already taken it.
     */
    private var cameraPath: String? = null
    private var cameraTarget: PhotoTarget? = null

    private val takePhoto = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { written: Boolean ->
        val file = cameraPath?.let { java.io.File(it) }
        val target = cameraTarget
        cameraPath = null
        cameraTarget = null

        // Cancelled, or the camera came back with nothing. Either way there is
        // no photo, and any empty file it left behind is rubbish.
        if (!written || file == null || target == null) {
            file?.delete()
            return@registerForActivityResult
        }

        val uri = try {
            androidx.core.content.FileProvider.getUriForFile(
                this, "$packageName.fileprovider", file
            )
        } catch (e: Exception) {
            file.delete()
            Toast.makeText(this, R.string.photo_save_failed, Toast.LENGTH_LONG).show()
            return@registerForActivityResult
        }

        when (target) {
            PhotoTarget.PARTY -> savePhoto(uri, file)
            PhotoTarget.BILL -> saveBillPhoto(uri, file)
        }
    }

    /** Every row, with running balances already computed. Views derive from this. */
    private var allRows: List<EntryRow> = emptyList()

    /** False while only the newest page is shown (observeEntries). */
    private var ledgerWhole = false
    private var entrySortMode = EntrySort.NEWEST

    /** Which stretch of days the ledger is showing. All of them, until asked. */
    private var entryDateRange = DateRangeFilter.Range.ALL

    private enum class EntrySort { NEWEST, OLDEST, AMOUNT_HIGH, AMOUNT_LOW }
    private lateinit var adapter: EntryAdapter
    private lateinit var tvPartyName: TextView
    private lateinit var tvPartyIdentity: TextView
    private lateinit var tvSeasonRecord: TextView
    private lateinit var tvRadar: TextView
    /** The owner's private note's chip (schema 43); its words are [partyNote], opened on a tap. */
    private lateinit var tvPartyNote: TextView
    private var partyNote: String? = null
    /** The Payment Radar's last reading for this customer (2 Nov 2026); null when off, a supplier, or not read yet. */
    private var radarReading: com.innovation313.roshankhata.data.PaymentRadar.Reading? = null
    private lateinit var tvPartyPhone: TextView
    private lateinit var tvPartyBalance: TextView
    private lateinit var tvBalanceHint: TextView
    private lateinit var tvNoEntries: TextView

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Opened from a customer row, the row grows into this screen (5 Oct,
        // Material container transform). Opened any other way (search, QR,
        // a reminder) the shared element is simply absent and nothing changes.
        com.innovation313.roshankhata.ui.RowToScreen.receive(this)
        super.onCreate(savedInstanceState)

        // A capture that was in flight when this screen was destroyed. The
        // camera is another app and can be in front for minutes; Android may
        // reclaim what is behind it. Without this the photo would come back to
        // a screen that had forgotten it asked, and be thrown away after the
        // owner had already taken it.
        cameraPath = savedInstanceState?.getString(STATE_CAMERA_PATH)
        scanFlow.restoreState(savedInstanceState, STATE_SCAN_CAMERA_PATH)
        cameraTarget = savedInstanceState?.getString(STATE_CAMERA_TARGET)
            ?.let { runCatching { PhotoTarget.valueOf(it) }.getOrNull() }
        // A bill photo the form had before the screen was rebuilt: the form is gone, the photo is kept for the next.
        savedInstanceState?.getString(STATE_PENDING_BILL)?.let { pendingBillPhoto = it; billPhotoKept = true }
        // The form that was open, if one was (R41): reopened as it stood once the customer is read.
        val savedForm = savedInstanceState?.getBundle(STATE_ENTRY_FORM)
        reminderPending = com.innovation313.roshankhata.ui.ReminderConfirm.restore(savedInstanceState)
        setContentView(R.layout.activity_party_detail)
        onBackPressedDispatcher.addCallback(this, selectionBack)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.SidePane.on(this, beside = listOf(R.id.rvEntries, R.id.tvNoEntries, R.id.bottomBarContainer))
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        partyId = intent.getLongExtra(EXTRA_PARTY_ID, 0)

        // Arrived by voice: open the entry already filled in, once the screen
        // has settled and the balance is known.
        // Only on the screen's first creation (R41): a rebuilt screen's form is the one it saved, open
        // or closed, never the intent's again.
        val spokenAmount = intent.getDoubleExtra(EXTRA_VOICE_AMOUNT, 0.0)
        val askAmount = intent.getBooleanExtra(EXTRA_VOICE_ASK_AMOUNT, false)
        if ((spokenAmount > 0.0 || askAmount) && savedInstanceState == null) {
            val spokenGiven = intent.getBooleanExtra(EXTRA_VOICE_IS_GIVEN, true)
            val note = runCatching { intent.getStringExtra(EXTRA_PREFILL_NOTE) }.getOrNull()
            val method = runCatching { intent.getStringExtra(EXTRA_PREFILL_METHOD) }.getOrNull()
                ?.takeIf { it in PaymentMethod.ALL }
            val ref = runCatching { intent.getStringExtra(EXTRA_PREFILL_REF) }.getOrNull()
            // The day the sentence said, never ahead of now (a wrong clock or a stale intent must not date an entry tomorrow).
            val spokenTime = intent.getLongExtra(EXTRA_VOICE_TIME, 0L).takeIf { it > 0L }
            // The customer and his balance first, as a reopened form waits for them (22 Dec 2026): only posted to the next
            // frame, a slower book opened the form with no name and "Now Rs 0" for a man who owed twenty thousand.
            lifecycleScope.launch {
                val ready = try {
                    readPartyForForm()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Toast.makeText(this@PartyDetailActivity, R.string.read_failed, Toast.LENGTH_LONG).show()
                    false
                }
                if (!ready || isFinishing || isDestroyed || entryDialog?.isShowing == true) return@launch
                showAddEntryDialog(spokenGiven, prefillAmount = spokenAmount.takeIf { it > 0.0 },
                    prefillNote = note, prefillMethod = method, prefillRef = ref, prefillTime = spokenTime)
            }
        }
        if (partyId == 0L) {
            finish()
            return
        }
        if (savedInstanceState == null) intent.getLongExtra(EXTRA_EDIT_ENTRY_ID, 0L).takeIf { it > 0L }?.let { openEditor(it) }

        setSupportActionBar(findViewById<Toolbar>(R.id.detailToolbar))
        // The light header (P2, 7 Oct), as on Home and the Khata list: a
        // light status bar by day, dark by night.
        run {
            val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            window.statusBarColor = ContextCompat.getColor(this, R.color.header_light_top)
            androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !night
        }
        supportActionBar?.setDisplayShowTitleEnabled(false)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        tvPartyName = findViewById(R.id.tvPartyName)
        tvPartyIdentity = findViewById(R.id.tvPartyIdentity)
        tvSeasonRecord = findViewById(R.id.tvSeasonRecord)
        tvRadar = findViewById(R.id.tvRadar)
        tvPartyNote = findViewById(R.id.tvPartyNote)
        tvPartyNote.setOnClickListener { showPartyNote() }
        tvRadar.setOnClickListener {
            radarReading?.let { r -> com.innovation313.roshankhata.ui.RadarUi.explain(this, partyId, r, livePromise()) { refreshRadar() } }
        }
        tvPartyPhone = findViewById(R.id.tvPartyPhone)
        tvPartyBalance = findViewById(R.id.tvPartyBalance)
        findViewById<View>(R.id.balanceCard).setOnClickListener { copyBalance() }
        tvBalanceHint = findViewById(R.id.tvBalanceHint)
        tvNoEntries = findViewById(R.id.tvNoEntries)

        adapter = EntryAdapter(
            onClick = { entry ->
                startActivity(
                    Intent(this, EntryDetailActivity::class.java)
                        .putExtra(EntryDetailActivity.EXTRA_ENTRY_ID, entry.id)
                        .putExtra(EntryDetailActivity.EXTRA_PARTY_NAME, partyName)
                )
            },
            onLongClick = { entry -> confirmDeleteEntry(entry) },
            onToggleSelect = { entry -> toggleEntrySelection(entry.id) }
        )
        val rv: RecyclerView = findViewById(R.id.rvEntries)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        bottomBarContainer = findViewById(R.id.bottomBarContainer)
        buttonBar = findViewById(R.id.buttonBar)
        selectionBar = findViewById(R.id.selectionBar)
        btnSelectAllEntries = findViewById(R.id.btnSelectAllEntries)
        btnDeleteSelected = findViewById(R.id.btnDeleteSelected)
        selectionHeader = findViewById(R.id.selectionHeader)
        tvSelectionCount = findViewById(R.id.tvSelectionCount)
        reminderBar = findViewById(R.id.reminderBar)
        findViewById<View>(R.id.btnCloseSelection).setOnClickListener { exitSelectionMode() }
        btnDeleteSelected.setOnClickListener { confirmDeleteSelectedEntries() }
        btnSelectAllEntries.setOnClickListener {
            // Select all is "all that are shown"; once all are chosen the same button clears the choice.
            val shown = currentRows.map { it.entry.id }
            val all = shown.isNotEmpty() && selectedEntryIds.containsAll(shown)
            selectedEntryIds.clear()
            if (!all) selectedEntryIds.addAll(shown)
            refreshSelectionUi()
        }

        findViewById<MaterialButton>(R.id.btnGave).setOnClickListener { showAddEntryDialog(true) }
        findViewById<MaterialButton>(R.id.btnGot).setOnClickListener { showAddEntryDialog(false) }

        findViewById<View>(R.id.btnCall).setOnClickListener {
            if (partyPhone.isNullOrBlank()) {
                Toast.makeText(this, R.string.no_phone_number, Toast.LENGTH_SHORT).show()
            } else {
                // Opens the dialer with the number filled in. We never place the
                // call ourselves — the owner presses the green button. That also
                // means no CALL_PHONE permission is needed.
                try {
                    startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + partyPhone?.let { com.innovation313.roshankhata.data.Digits.toLatin(it) })))
                } catch (e: Exception) {
                    Toast.makeText(this, R.string.no_dialer, Toast.LENGTH_SHORT).show()
                }
            }
        }
        findViewById<View>(R.id.btnWhatsApp).setOnClickListener {
            showReminderPreview(viaWhatsApp = true)
        }
        findViewById<View>(R.id.btnSms).setOnClickListener {
            showReminderPreview(viaWhatsApp = false)
        }
        findViewById<View>(R.id.btnPdf).setOnClickListener {
            exportStatement()
        }

        ivAvatar = findViewById(R.id.ivDetailAvatar)
        tvInitials = findViewById(R.id.tvDetailInitials)
        findViewById<View>(R.id.flAvatar).setOnClickListener {
            if (PartyPhoto.exists(this, partyId)) viewPhotoFullSize() else showPhotoOptions()
        }
        findViewById<View>(R.id.ivAvatarCameraBadge).let { badge ->
            badge.setOnClickListener { showPhotoOptions() }
            // Drawn at 16dp on the corner of the face; its own box is 32dp, and the row gives it the room outside the
            // circle too, 48dp in all. The rest of the face still opens the photo.
            val head = findViewById<android.view.ViewGroup>(R.id.rowPartyHead)
            val more = (16 * resources.displayMetrics.density).toInt()
            badge.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                val r = android.graphics.Rect(0, 0, v.width, v.height)
                head.offsetDescendantRectToMyCoords(v, r)
                if (v.layoutDirection == View.LAYOUT_DIRECTION_RTL) r.left -= more else r.right += more
                r.bottom += more
                head.touchDelegate = android.view.TouchDelegate(r, v)
            }
        }

        etSearchEntries = findViewById(R.id.etSearchEntries)
        // While the search is typed the customer's card, the actions and the foot step aside for the results.
        com.innovation313.roshankhata.ui.SearchRoom.watch(
            etSearchEntries,
            listOf(findViewById(R.id.rowPartyHead), findViewById(R.id.balanceCard), reminderBar, bottomBarContainer)
        ) { if (selectionMode) reminderBar.visibility = View.GONE }
        etSearchEntries.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            // Once typing pauses, not at every letter (21 Oct 2026: a customer with years of entries
            // made each key wait for the whole list to be searched again).
            private val later = Runnable { renderEntries() }
            override fun afterTextChanged(s: Editable?) {
                etSearchEntries.removeCallbacks(later)
                etSearchEntries.postDelayed(later, 180)
            }
        })

        val btnDateFilter = findViewById<MaterialButton>(R.id.btnFilterEntryDate)
        btnDateFilter.setOnClickListener {
            DateRangeFilter.choose(this, entryDateRange) { picked ->
                entryDateRange = picked
                btnDateFilter.text = DateRangeFilter.label(this, picked)
                renderEntries()
            }
        }

        findViewById<MaterialButton>(R.id.btnSortEntries).setOnClickListener {
            showEntrySortDialog()
        }

        savedInstanceState?.let { b ->
            // The order, the days and the ticked entries survive a turned phone (22 Dec 2026), as the Khata list's do.
            b.getString(STATE_SORT)?.let { s -> runCatching { entrySortMode = EntrySort.valueOf(s) } }
            if (b.containsKey(STATE_FROM)) {
                entryDateRange = DateRangeFilter.Range(b.getLong(STATE_FROM), b.getLong(STATE_TO), b.getInt(STATE_RANGE_LABEL))
                btnDateFilter.text = DateRangeFilter.label(this, entryDateRange)
            }
            if (b.getBoolean(STATE_SELECTING)) {
                enterSelectionMode()
                b.getLongArray(STATE_SELECTED)?.let { selectedEntryIds.addAll(it.toList()) }
                refreshSelectionUi()
            }
        }

        loadParty()
        observeEntries()
        savedForm?.let { reopenSavedForm(it) }
    }

    /**
     * The add-entry form the screen was rebuilt under, put back as it stood (23 Oct 2026, the review,
     * R41). The customer and balance are read first, as the form needs them (name, due date, quick
     * shares); an edit goes through [openEditor]'s checks again, as when it was first opened.
     */
    private fun reopenSavedForm(state: Bundle) {
        lifecycleScope.launch {
            if (!readPartyForForm()) return@launch
            if (isFinishing || isDestroyed || entryDialog?.isShowing == true) return@launch
            val editId = state.getLong(F_EDIT, 0L)
            if (editId > 0L) openEditor(editId, state)
            else showAddEntryDialog(state.getBoolean(F_GIVEN, true), restore = state)
        }
    }

    /** What the entry form is built from: whose it is, the promised day, the limit and the balance now. False: no such party. */
    private suspend fun readPartyForForm(): Boolean {
        val p = dao.getParty(partyId) ?: return false
        partyName = p.name
        partyIsCustomerAccount = p.isCustomer
        harvestPromise = p.harvestPromise
        creditLimit = p.creditLimit
        priceTier = p.priceTier
        currentBalance = dao.liveBalance(partyId)
        return true
    }

    private fun loadParty() {
        lifecycleScope.launch {
            dao.getParty(partyId)?.let { p ->
                partyName = p.name
                partyPhone = p.phone
                noEntryShare = p.noEntryShare
                partyIsCustomerAccount = p.isCustomer
                harvestPromise = p.harvestPromise
                creditLimit = p.creditLimit
                priceTier = p.priceTier
                tvPartyName.text = Format.name(p.name)
                tvPartyPhone.text = p.phone.orEmpty()
                tvPartyPhone.visibility = if (p.phone.isNullOrBlank()) View.GONE else View.VISIBLE

                // "s/o Muhammad · Khichi" — whichever parts are known, joined
                // by a dot, and nothing at all when neither is. Built here
                // rather than in the layout so a customer with only a village
                // does not get a stray "s/o" in front of it.
                val identity = listOfNotNull(
                    p.fatherName?.takeIf { it.isNotBlank() }
                        ?.let { getString(R.string.son_of_prefix, it) },
                    p.village?.takeIf { it.isNotBlank() }
                ).dotted("  ·  ")
                tvPartyIdentity.text = identity
                tvPartyIdentity.visibility = if (identity.isEmpty()) View.GONE else View.VISIBLE

                // That there is a private note, never its words, on the face of the page (schema 43).
                partyNote = p.note?.takeIf { it.isNotBlank() }
                tvPartyNote.visibility = if (partyNote == null) View.GONE else View.VISIBLE

                refreshAvatar()
                // The entries may have arrived before the party said it is a customer.
                refreshRadar()
            }
        }
    }

    private fun observeEntries() {
        lifecycleScope.launch {
            // First paint (P4, 7 Oct): the newest FIRST_PAGE lines with the
            // balance they each left, worked out from the top — the total
            // from SQL, each line's amount taken back off it going down — so
            // nothing older has to be read to show them. The full ledger
            // replaces this a moment later, below; until then the search box
            // and the statement see only these rows, which is why the rows
            // are swapped, never merged.
            val total = dao.liveBalance(partyId)
            val first = dao.latestEntriesWithItems(partyId, FIRST_PAGE)
            if (first.isNotEmpty()) {
                var running = total
                allRows = first.map { ew ->
                    val e = ew.entry
                    val row = EntryRow(e, running, ew.orderedItems())
                    running -= if (e.isGiven) e.amount else -e.amount
                    row
                }
                updateBalanceHeader(total)
                renderEntries()
            }
            // Entries arrive newest-first. Running balance must be computed
            // oldest-first, then mapped back so each row shows the balance
            // as it stood right after that entry.
            dao.observeEntriesWithItems(partyId).collectLatest { newestFirst ->
                // Worked out off the main thread (2 Dec 2026, the ANR audit's M3): a customer of years has thousands of
                // lines, each with its goods sorted; collectLatest drops a reading a newer one replaced.
                val (rows, running) = withContext(Dispatchers.Default) { ledgerRows(newestFirst) }
                allRows = rows
                ledgerWhole = true

                updateBalanceHeader(running)
                renderEntries()
            }
        }
    }

    /**
     * Each line with the balance it left, newest first, and the balance after the last: the running balance is
     * computed once, against the ledger's own chronological order. Sorting or searching afterwards only reorders or
     * hides rows — it never recomputes the balance, so each row keeps the balance it genuinely had at that moment.
     * (Recomputing per view would produce a running total of whatever happened to be on screen, which would be a
     * lie.) On Dispatchers.Default: reads only its argument.
     */
    private fun ledgerRows(newestFirst: List<EntryWithItems>): Pair<List<EntryRow>, Double> {
        var running = 0.0
        val rowsOldestFirst = newestFirst.reversed().map { ew ->
            val e = ew.entry
            running += if (e.isGiven) e.amount else -e.amount
            EntryRow(e, running, ew.orderedItems())
        }
        return rowsOldestFirst.reversed() to running
    }

    private fun updateBalanceHeader(balance: Double) {
        currentBalance = balance
        refreshSeasonRecord()
        refreshRadar()
        // No sign: the side's words below say who owes (8 Nov 2026: "- Rs 800" over "You will get" read as a contradiction).
        tvPartyBalance.text = Format.customerBalanceBare(balance)
        // The paper balance card (7 Oct): the figure, the chip's fill and its
        // glyph all follow the direction — the Khata list's "I have to get"
        // and "I have to give" cards; settled is a mint chip with a tick.
        val chip = findViewById<android.widget.ImageView>(R.id.ivBalanceChip)
        val colour: Int
        when {
            Money.isPositive(balance) -> {
                colour = ContextCompat.getColor(this, R.color.bal_owed_to_me)
                chip.setBackgroundResource(R.drawable.bg_home_chip_get)
                chip.setImageResource(R.drawable.ic_arrow_got)
            }
            Money.isNegative(balance) -> {
                colour = ContextCompat.getColor(this, R.color.bal_i_owe)
                chip.setBackgroundResource(R.drawable.bg_home_chip_give)
                chip.setImageResource(R.drawable.ic_arrow_gave)
            }
            else -> {
                colour = ContextCompat.getColor(this, R.color.header_light_ink)
                chip.setBackgroundResource(R.drawable.bg_today_chip)
                chip.setImageResource(R.drawable.ic_check_plain)
            }
        }
        // The side's words come from the one shared rule (balanceSideWord, 29 Oct 2026), as the list's do.
        tvBalanceHint.setText(WordIds.string(balanceSideWord(balance)))
        tvPartyBalance.setTextColor(colour)
        chip.imageTintList = android.content.res.ColorStateList.valueOf(colour)
    }

    // Arriving again with an entry to edit, while this customer's screen is
    // already open underneath (the entry screen asks with CLEAR_TOP|SINGLE_TOP,
    // so the khata is reused rather than stacked twice).
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val editId = intent.getLongExtra(EXTRA_EDIT_ENTRY_ID, 0L)
        if (editId > 0L && intent.getLongExtra(EXTRA_PARTY_ID, 0L) == partyId) openEditor(editId)
    }

    /** Put an existing entry back on the full form. Its own customer only; never a binned one. */
    private fun openEditor(entryId: Long, restore: Bundle? = null) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { openEditor(entryId, restore) }) return
        // An entry a bill, plan, cheque or ticket wrote is changed there (21 Oct 2026).
        com.innovation313.roshankhata.ui.LinkedEntry.check(this, dao, entryId) { openEditorNow(entryId, restore) }
    }

    private fun openEditorNow(entryId: Long, restore: Bundle? = null) {
        lifecycleScope.launch {
            val e = dao.getEntry(entryId) ?: return@launch
            if (e.partyId != partyId || e.isDeleted) return@launch
            if (partyName.isEmpty()) dao.getParty(partyId)?.let { partyName = it.name }
            showAddEntryDialog(e.isGiven, editing = com.innovation313.roshankhata.ui.EditOpened.entry(e, dao.itemsOfEntry(entryId), again = restore != null), restore = restore)
        }
    }

    /**
     * The add-entry form. With [editing] it is the same form holding an
     * existing entry: its amount, note, date, recovery, payment method, rate
     * type and items are put back, and Save rewrites THAT entry (number and
     * all) with its complete new set of items in one transaction. The twin
     * and credit-limit warnings are for new entries and are skipped.
     */
    private fun showAddEntryDialog(
        isGiven: Boolean,
        prefillAmount: Double? = null,
        editing: EntryWithItems? = null,
        // The form as it stood before the screen was rebuilt (R41); null for every form the owner opens.
        restore: Bundle? = null,
        // A payment a wallet app announced (EXTRA_PREFILL_*): the note, the way it came and its reference.
        prefillNote: String? = null,
        prefillMethod: String? = null,
        prefillRef: String? = null,
        // The moment a spoken entry said it happened (EXTRA_VOICE_TIME); clamped to now.
        prefillTime: Long? = null
    ) {
        val view = layoutInflater.inflate(R.layout.dialog_add_entry, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        val etAmount: EditText = view.findViewById(R.id.etAmount)
        // The shop's own sign, as everywhere else: the box said "Rs" to a shop that counts in riyals.
        view.findViewById<TextView>(R.id.tvAmountCurrency).text = com.innovation313.roshankhata.data.Currency.symbol

        // What the microphone heard, sitting in the box for the owner to read
        // back before it becomes an entry.
        prefillAmount?.let {
            etAmount.setText(Calc.trim(it))
            etAmount.setSelection(etAmount.text.length)
        }
        editing?.let {
            etAmount.setText(Calc.trim(it.entry.amount))
            etAmount.setSelection(etAmount.text.length)
        }

        // Suppress the system keyboard — the on-screen pad is the only input.
        // The field's click and focus handling is set once the dialog is
        // showing, next to the step switch it needs; see openDetails().
        etAmount.showSoftInputOnFocus = false

        // Fresh dialog, fresh attachment. Anything picked for a dialog that was
        // then cancelled is a file nobody will ever look at — except a photo that
        // came back to a rebuilt screen (billPhotoKept): that one is this form's.
        // An edit has no bill chip, so a kept photo waits for a new entry.
        val keptPhoto = billPhotoKept && pendingBillPhoto != null
        if (!keptPhoto) {
            BillPhoto.delete(pendingBillPhoto)
            pendingBillPhoto = null
        } else if (editing == null) {
            billPhotoKept = false
        }

        billButton = view.findViewById(R.id.btnAddBill)
        billButton?.setText(if (keptPhoto && editing == null) R.string.entry_bill_chip_done else R.string.entry_bill_chip)
        // Photo only. The chip itself is wired further down, once the two
        // scans it can also offer exist (see "One chip, two ways in").
        fun pickPhotoOnly() {
            // A bill is more often photographed at the counter than found in
            // the gallery afterwards, so the camera is offered first here too.
            // No privacy note: a bill is a receipt, not somebody's face.
            showPhotoChooser(
                titleRes = R.string.bill_photo_label,
                noteRes = null,
                target = PhotoTarget.BILL,
                onPick = {
                    pickBillPhoto.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts
                                .PickVisualMedia.ImageOnly
                        )
                    )
                },
                onRemove = null
            )
        }
        billButton?.setOnClickListener { pickPhotoOnly() }
        // An entry's bill photo is managed on its own screen; editing here
        // keeps whatever it has.
        if (editing != null) billButton?.visibility = View.GONE

        // When it happened. Defaults to now — right most of the time — but an
        // entry written up in the evening for something that changed hands at
        // noon should carry noon, not the evening.
        var chosenTime = editing?.entry?.timestamp
            ?: prefillTime?.coerceAtMost(System.currentTimeMillis())
            ?: System.currentTimeMillis()
        fun attachDate() = DateTimeField.attach(
            activity = this,
            button = view.findViewById(R.id.btnEntryDate),
            initial = chosenTime,
            compact = true
        ) { chosenTime = it }
        attachDate()

        // The running total, shown as the sum is typed rather than waiting on
        // the equals key — the Calculator screen answers as you go, and this
        // pad looked broken beside it. CalcPad, so the Edit dialog's pad
        // shows the same.
        val tvResult = view.findViewById<android.widget.TextView>(R.id.tvAmountResult)
        // Set once the dialog exists (header, SAVE, preview); called on every
        // change to the amount alongside showResult().
        var onAmountChanged: () -> Unit = {}
        fun showResult() = com.innovation313.roshankhata.ui.CalcPad.showTotal(etAmount, tvResult)

        etAmount.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {
                showResult()
                onAmountChanged()
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, cc: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, cc: Int) {}
        })

        // Full calculator pad: digits, 00 and the dot append; operators
        // append; ⌫ — on the pad, where the thumb is, and the small one inside
        // the amount box — deletes the last character; C clears; = works the
        // sum out in place. One binding with the Edit dialog's pad (CalcPad),
        // so the two never become different calculators.
        com.innovation313.roshankhata.ui.CalcPad.bind(view, etAmount)

        // ---- Quick shares of the outstanding balance ----
        //
        // Only for money coming IN, and only when there is something owed to
        // collect against. On an "I Gave" entry, or a settled customer, the
        // row stays hidden: a percentage of nothing is not a shortcut.
        //
        // The figure is put in the box for the owner to see and change, not
        // saved. Nothing here reaches the ledger by itself.
        val quickAmounts: View = view.findViewById(R.id.quickAmounts)
        // Not when editing: the balance already contains this entry.
        if (editing == null && !isGiven && Money.isPositive(currentBalance)) {
            quickAmounts.visibility = View.VISIBLE
            view.findViewById<TextView>(R.id.tvQuickAmountLabel).text =
                getString(R.string.quick_amount_label, Format.moneyLtr(currentBalance))

            fun share(fraction: Double) {
                // Rounded to the rupee: a shopkeeper counts notes, not paisa,
                // and "5,749.99" in the box would be corrected by hand every
                // single time. The full share is left exactly as the balance
                // stands — rounding THAT would leave a few paisa outstanding
                // on a customer the owner was told is now clear.
                val raw = currentBalance * fraction
                val value = if (fraction == 1.0) currentBalance else kotlin.math.round(raw)
                etAmount.setText(Calc.trim(value))
                etAmount.setSelection(etAmount.text.length)
            }

            view.findViewById<MaterialButton>(R.id.btnQuarter).setOnClickListener { share(0.25) }
            view.findViewById<MaterialButton>(R.id.btnHalf).setOnClickListener { share(0.50) }
            view.findViewById<MaterialButton>(R.id.btnThreeQuarter).setOnClickListener { share(0.75) }
            view.findViewById<MaterialButton>(R.id.btnFullAmount).setOnClickListener { share(1.0) }
        }

        val etNote: EditText = view.findViewById(R.id.etNote)

        // The customer's signature, on the form itself (18 Oct): until now it
        // could only be added afterwards, from the receipt. Shows what is being
        // signed for as it stands at that moment on the form.
        val sigRow = com.innovation313.roshankhata.ui.SignatureRow(
            this, view.findViewById(R.id.sigRow),
            about = {
                com.innovation313.roshankhata.ui.SignatureSheet.About(
                    party = partyName.ifBlank { null },
                    isGiven = isGiven,
                    amount = Calc.evalAmount(etAmount.text.toString()),
                    time = chosenTime
                )
            }
        )
        editing?.let { ed ->
            lifecycleScope.launch {
                val old = withContext(Dispatchers.IO) {
                    com.innovation313.roshankhata.data.EntrySignature.load(this@PartyDetailActivity, ed.entry.id)
                }
                sigRow.showExisting(old)
            }
        }
        // The signature drawn on the form waits in a file of the screen's own while the form is open (17 Nov 2026,
        // L024): a picture is too big for the saved state, and a rebuilt screen's form lost it. Gone with the form.
        val sigFile = java.io.File(cacheDir, "entry_form_sig_$partyId.png")
        // Off the main thread, in the order drawn (2 Dec 2026, the ANR audit's L4: a PNG compress at each stroke).
        sigRow.onChanged = { bmp ->
            com.innovation313.roshankhata.ui.ImageFiles.LINE.run {
                if (bmp == null) com.innovation313.roshankhata.ui.ImageFiles.delete(sigFile)
                else com.innovation313.roshankhata.ui.ImageFiles.writePng(bmp, sigFile)
            }
        }

        val etItemName: AutoCompleteTextView = view.findViewById(R.id.etItemName)
        // The trade's own words in the hints (9 Oct): a dairy reads
        // "Item (Milk, Yogurt, Ghee…)", not a pesticide dealer's examples.
        etItemName.hint = TradeVocab.itemHint(this)
        view.findViewById<android.widget.TextView>(R.id.tvGoodsHelp)?.text = TradeVocab.goodsHelp(this)
        val etQuantity: EditText = view.findViewById(R.id.etQuantity)
        val etUnit: AutoCompleteTextView = view.findViewById(R.id.etUnit)
        etUnit.hint = TradeVocab.unitHint(this)

        // The products this shop actually deals in, offered as the name is
        // typed. Read once as the dialog opens rather than on every keystroke
        // — a shop's product list is hundreds of rows, not thousands, and
        // re-reading it per letter would put the database on the typing path
        // for no gain.
        //
        // Nothing is required of the owner here: a product that has never
        // been recorded is still perfectly typeable, and an empty list simply
        // leaves this an ordinary text box.
        lifecycleScope.launch {
            val products = dao.productsOnce()
            // Three rows, not the default eight: this list opens over Quantity,
            // Unit and the rest of the form, and eight two-line rows fill the
            // screen below the field.
            SmartSuggest.attach(etItemName, products.withStarters(this@PartyDetailActivity), maxRows = 3)
        }
        val cbQarzeHasna: MaterialCheckBox = view.findViewById(R.id.cbQarzeHasna)

        // Suggest the units this trade actually uses, its own first (31 Oct 2026: bag, maund and seer led for
        // every shop; the bill and the entry editor already listed the trade's units first).
        etUnit.setAdapter(
            ArrayAdapter(
                this,
                R.layout.item_dropdown_row,
                com.innovation313.roshankhata.data.TradeVocab.unitChoices(this)
            )
        )
        val btnBatch: MaterialButton = view.findViewById(R.id.btnBatch)

        // Which batch this sale is drawn from, once the owner picks one. Both
        // are null until then, and stay null for anything that never matches
        // a known, batched product — a cash sale of something never bought in
        // through a bill has nothing to offer here, and is not asked.
        var selectedBatch: BatchOption? = null
        var matchedProductId: Long? = null
        var matchedProduct: Product? = null

        // ---- Items, their rates, and the total ----
        //
        // A customer rarely takes one thing: urea, sulphur and a pesticide go
        // in one visit. The boxes above (name, quantity, unit, rate) are the
        // item being written; "+ Add item" moves it into the list and clears
        // the boxes for the next. An owner who never adds a second item sees
        // the form work exactly as a single-item entry always has.
        //
        // RATE. Filled from the product's price for the chosen chip — Udhar
        // (credit, pre-chosen) or Naqd (cash) — through RateOffer, which also
        // refuses a price per bori for a line in kg and never passes the cash
        // price off as the credit one. The owner may type over it (a bargain);
        // a typed rate is his and is never overwritten, not even by a chip
        // switch, which re-prices only the lines whose rate came from the
        // product. Shown only for a sale to a CUSTOMER: on a supplier's
        // account these selling prices are the wrong prices, and on money
        // coming in no rate applies.
        //
        // TOTAL. The items added up, to the paisa (LineMath). It is OFFERED —
        // "Items total Rs 19,200. Tap to fill." — and goes into the amount box
        // only on a tap: the ledger is the money, and the owner writes it. If
        // what he writes differs (a discount, a round-off) the difference is
        // shown in words, and the book keeps what he wrote.
        val btnTotalFill: MaterialButton = view.findViewById(R.id.btnRateSuggestion)
        val rateSection: View = view.findViewById(R.id.rateSection)
        val cgRateType: ChipGroup = view.findViewById(R.id.cgRateType)
        val cbPaidNow: MaterialCheckBox = view.findViewById(R.id.cbPaidNow)
        val tvRateNote: TextView = view.findViewById(R.id.tvRateNote)
        val etRate: EditText = view.findViewById(R.id.etRate)
        val linesContainer: LinearLayout = view.findViewById(R.id.linesContainer)
        val btnAddLine: MaterialButton = view.findViewById(R.id.btnAddLine)
        val tvLinesNote: TextView = view.findViewById(R.id.tvLinesNote)
        val paymentSection: View = view.findViewById(R.id.paymentMethodSection)
        // A supplier's "I got": Goods (on credit) or Money (17 Nov 2026, T43, KhataMoney).
        val supplierGotSection: View = view.findViewById(R.id.supplierGotSection)
        val cgSupplierGot: ChipGroup = view.findViewById(R.id.cgSupplierGot)
        val btnRepeatLast: MaterialButton = view.findViewById(R.id.btnRepeatLast)
        val tvLastRate: TextView = view.findViewById(R.id.tvLastRate)
        val cbUpdateRate: MaterialCheckBox = view.findViewById(R.id.cbUpdateRate)
        val cbAddProduct: MaterialCheckBox = view.findViewById(R.id.cbAddProduct)
        // The two offers' ticks a rebuilt screen's form had for the item in the boxes (17 Nov 2026, L024): put back
        // the first time the lookup shows each offer again, and forgotten once the owner changes the item or its rate.
        var pendingRateTick = false
        var pendingAddTick = false
        val btnSupplierBill: MaterialButton = view.findViewById(R.id.btnSupplierBill)
        val btnScanBill: MaterialButton = view.findViewById(R.id.btnScanBill)

        // False until the lookup below confirms a customer, so nothing
        // sale-only ever flashes up on a supplier's account.
        var partyIsCustomer = false
        val lines = mutableListOf<LineDraft>()
        // The amount follows the items' total, as a bill does. Two facts,
        // kept apart so neither is guessed from the other:
        //  - amountOwn: the owner wrote the figure while goods were on the
        //    form (a discount, a round-off). The items leave it alone.
        //    A figure typed BEFORE any goods is not that: it cannot be a
        //    discount on items not yet written, so the items' total replaces
        //    it the moment there is one (30 Sep 2026: 8,787 typed first,
        //    then 2 x 1,300 stayed 8,787 and the receipt read 'Rs 6,187 more').
        //  - amountByItems: the figure in the box is one the items wrote, so
        //    it goes when the items go. Only such a figure is ever cleared:
        //    a plain entry's typed amount never is.
        var amountOwn = false
        var amountByItems = false
        // True only while the items are writing the box, so that write is
        // not mistaken for the owner's.
        var autoWriting = false
        // The value the app itself last put in the Rate box. Anything else
        // there was typed by the owner, and is left alone.
        var autoRate: Double? = null
        // Where an item tapped back out of the list came from, so it goes
        // back into the same place rather than to the end.
        var editingIndex: Int? = null
        // A batch to re-select once the product lookup returns (an item
        // tapped back out of the list keeps the batch it was drawn from).
        var pendingBatchId: Long? = null
        // The name the three above were looked up for (ProductName.key); null: they are nobody's (R2a-11, BC-3109).
        var matchedFor: String? = null
        // An item tapped back out of the list, as it was: while its name stays, it stays tied to its own product and batch,
        // also when that product was renamed or that batch is sold out and no longer offered.
        var pulled: LineDraft? = null
        // Names Save has asked the book about that are no product: not asked again.
        val noProduct = HashSet<String>()
        // For a return: this customer's last price for the product.
        var lastSale: LastRate? = null
        // Set once the owner has seen (or not needed) the over-return
        // warning for exactly what is on the form; any change clears it.
        var returnChecked = false
        // For a sale: this customer's last price for the product, per type.
        var lastCredit: LastRate? = null
        var lastCash: LastRate? = null
        // This customer's last sale with items, for "Last time's items".
        var lastSaleEntry: EntryWithItems? = null

        fun chosenRateType(): String =
            if (cgRateType.checkedChipId == R.id.chipRateCash) RateType.CASH else RateType.CREDIT

        fun isSale(): Boolean = isGiven && partyIsCustomer

        /** "Money received now" — a new sale at the cash rate only; unticked by default. */
        fun syncPaidNow() {
            val show = editing == null && isSale() && chosenRateType() == RateType.CASH
            cbPaidNow.visibility = if (show) View.VISIBLE else View.GONE
            view.findViewById<View>(R.id.tvPaidNowHelp).visibility = cbPaidNow.visibility
            if (!show) cbPaidNow.isChecked = false
        }

        // Goods coming BACK from a customer ("I got" with items): returned at
        // the price they went out at, and put back on the shelf. On a
        // supplier's account goods arrive through a bill, not here.
        fun isReturn(): Boolean = !isGiven && partyIsCustomer
        /** Money paid TO a supplier (M40, 8 Nov 2026): the one "I gave" that carries a way of paying — cash from the drawer. */
        fun paysSupplier(): Boolean = isGiven && !partyIsCustomer
        /**
         * A supplier's "I got" the owner called Money (17 Nov 2026, T43): change or a refund he handed back, not goods on
         * credit. Only then does it ask how it was paid, and only a cash one joins the drawer (KhataMoney).
         */
        fun supplierMoney(): Boolean =
            !isGiven && !partyIsCustomer && supplierGotSection.visibility == View.VISIBLE &&
                cgSupplierGot.checkedChipId == R.id.chipGotMoney

        /** A list of items is offered on a customer's account, both ways. */
        fun goodsListAllowed(): Boolean = partyIsCustomer

        fun rateWasTyped(): Boolean {
            val r = Digits.parse(etRate.text)
            return r != null && r != autoRate
        }

        /** The item being written in the boxes, or null if nothing about goods is there. */
        fun editorDraft(): LineDraft? {
            val name = etItemName.text.toString().trim().ifEmpty { null }
            val qty = Digits.parse(etQuantity.text)
            if (name == null && qty == null && matchedProductId == null && selectedBatch == null) return null
            val product = matchedProduct
            return LineDraft(
                itemName = name,
                quantity = qty,
                unit = UnitWords.canonical(etUnit.text.toString()),
                rate = if (goodsListAllowed()) Digits.parse(etRate.text) else null,
                productId = matchedProductId,
                billItemId = selectedBatch?.id ?: pendingBatchId,
                creditPrice = product?.creditPrice,
                cashPrice = product?.salePrice,
                productUnit = product?.defaultUnit,
                rateEdited = rateWasTyped(),
                updateProductRate = cbUpdateRate.visibility == View.VISIBLE && cbUpdateRate.isChecked,
                addToProducts = cbAddProduct.visibility == View.VISIBLE && cbAddProduct.isChecked,
                // Its spray advice is not in the boxes and stays with it, as on the computer (EntryGoods.boxesLine).
                crop = pulled?.crop, pest = pulled?.pest, dose = pulled?.dose
            )
        }

        fun writeAmount(text: String) {
            autoWriting = true
            try {
                etAmount.setText(text)
                etAmount.setSelection(etAmount.text.length)
                amountByItems = text.isNotEmpty()
            } finally {
                autoWriting = false
            }
        }

        fun refreshTotal() {
            returnChecked = false
            // "Last time's items" only on an empty new sale form.
            btnRepeatLast.visibility =
                if (isSale() && editing == null && lastSaleEntry != null && lines.isEmpty() && editorDraft() == null)
                    View.VISIBLE else View.GONE
            // A printed bill read into a new sale; editing has its own items.
            btnScanBill.visibility = if (isSale() && editing == null) View.VISIBLE else View.GONE
            btnTotalFill.visibility = View.GONE
            tvLinesNote.visibility = View.GONE
            if (!goodsListAllowed()) return
            val all = lines + listOfNotNull(editorDraft())
            // Goods coming back were not "paid" by cash, bank or cheque:
            // "How was it paid?" makes no sense on a return and is hidden.
            if (isReturn() || paysSupplier()) paymentSection.visibility = if (all.isEmpty()) View.VISIBLE else View.GONE
            if (all.isEmpty()) {
                // Every item removed: a figure the items wrote goes with them.
                if (amountByItems && etAmount.text.isNotEmpty()) writeAmount("")
                return
            }

            fun note(text: String) {
                tvLinesNote.text = text
                tvLinesNote.visibility = View.VISIBLE
            }

            val total = EntryLines.total(all)
            if (total == null) {
                // Said once there is a list, or whenever the box is empty and
                // Save therefore off: the owner must learn why (a single item
                // with a rate but no quantity used to leave Save grey, silent).
                // Name what is missing: the quantity first, as the form reads.
                if (lines.isNotEmpty() || etAmount.text.isBlank()) {
                    note(getString(
                        if (all.any { it.quantity == null }) R.string.lines_total_need_qty
                        else R.string.lines_total_unknown
                    ))
                }
                return
            }
            // Following the items: the box is the total, live, item by item.
            // The write re-enters here through the box's watcher and finds
            // the figures equal, so it stops there.
            val written = Calc.evalAmount(etAmount.text.toString())
            // A total of 0 (a rate of 0) is not an amount: the box would read
            // it as empty and be written again, forever. Leave it to the owner.
            if (!amountOwn && total > 0.0 && (written == null ||
                    EntryLines.compare(total, written) !is EntryLines.AmountCheck.Equal)) {
                writeAmount(Calc.trim(total))
            }
            // Nothing to offer from a zero total (the same endless write).
            if (total <= 0.0) return
            val amount = Calc.evalAmount(etAmount.text.toString())
            if (amount != null && EntryLines.compare(total, amount) is EntryLines.AmountCheck.Equal) return
            // The owner's own figure differs: offer the items' total back.
            btnTotalFill.visibility = View.VISIBLE
            btnTotalFill.text = getString(R.string.lines_total_fill, Format.moneyLtr(total))
            btnTotalFill.setOnClickListener {
                amountOwn = false
                writeAmount(Calc.trim(total))
            }
            if (amount == null) return
            when (val check = EntryLines.compare(total, amount)) {
                is EntryLines.AmountCheck.Equal -> Unit
                is EntryLines.AmountCheck.Less -> note(
                    getString(R.string.lines_amount_less, Format.moneyLtr(total), Format.moneyLtr(amount), Format.moneyLtr(check.by))
                )
                is EntryLines.AmountCheck.More -> note(
                    getString(R.string.lines_amount_more, Format.moneyLtr(total), Format.moneyLtr(amount), Format.moneyLtr(check.by))
                )
            }
        }

        // fill = false when the owner is typing in the Rate box himself: the
        // hints and offers follow his figure, but the box is never refilled
        // under his fingers (clearing it must leave it clear).
        fun refreshRateSuggestion(fill: Boolean = true) {
            tvRateNote.visibility = View.GONE
            val product = matchedProduct
            val result = if (product == null || !isSale()) {
                RateOffer.Result.Hidden
            } else {
                RateOffer.price(
                    isCustomer = true,
                    creditPrice = product.creditPrice,
                    cashPrice = product.salePrice,
                    productUnit = product.defaultUnit,
                    rateType = chosenRateType(),
                    typedUnit = UnitWords.canonical(etUnit.text.toString()).orEmpty()
                )
            }
            // The chips stay while any listed item can still be re-priced by them.
            val listPriced = lines.any { it.productId != null && (it.creditPrice != null || it.cashPrice != null) }
            // Any goods on a sale show the choice, priced list item or not. It was
            // hidden for goods not on the products list, yet the entry was still
            // saved as "Credit rate", a choice the owner never saw, and a cash
            // sale of such goods could not be recorded at all (the "money
            // received?" pairing follows Cash). Udhar stays the default.
            val goodsOnSale = goodsListAllowed() &&
                (lines.isNotEmpty() || etItemName.text.isNotBlank())
            rateSection.visibility =
                if (isSale() && (result !is RateOffer.Result.Hidden || listPriced || goodsOnSale)) View.VISIBLE else View.GONE

            // Fill (or clear) the Rate box — never over a rate the owner
            // typed. A sale takes the product's price for the chip; a return
            // takes the price this customer was last charged, when it was
            // per the same unit (else nothing — never a guess).
            if (fill && goodsListAllowed() && !rateWasTyped()) {
                val typedUnit = UnitWords.canonical(etUnit.text.toString()).orEmpty()
                val offered = when {
                    isSale() -> (result as? RateOffer.Result.Offer)?.rate
                    isReturn() -> lastSale?.takeIf {
                        typedUnit.isEmpty() || it.unit == null || it.unit.equals(typedUnit, ignoreCase = true)
                    }?.rate
                    else -> null
                }
                val text = offered?.let { Calc.trim(it) } ?: ""
                if (etRate.text.toString() != text) etRate.setText(text)
                autoRate = offered
            }

            fun note(text: String) {
                tvRateNote.text = text
                tvRateNote.visibility = View.VISIBLE
            }
            when (result) {
                is RateOffer.Result.NotSet -> note(
                    getString(
                        if (chosenRateType() == RateType.CASH) R.string.rate_not_set_cash
                        else R.string.rate_not_set_credit
                    )
                )
                is RateOffer.Result.UnitMismatch ->
                    note(getString(R.string.rate_unit_mismatch, UnitWords.label(result.productUnit), UnitWords.label(result.typedUnit)))
                else -> Unit
            }

            // What this customer paid last time, same product, same rate
            // type and unit — so a bargain is made knowing the history.
            val typedUnit = UnitWords.canonical(etUnit.text.toString()).orEmpty()
            val sameUnit = { r: LastRate -> typedUnit.isEmpty() || r.unit == null || r.unit.equals(typedUnit, ignoreCase = true) }
            val last = if (isSale()) {
                (if (chosenRateType() == RateType.CASH) lastCash else lastCredit)?.takeIf(sameUnit)
            } else null
            tvLastRate.visibility = if (last != null) View.VISIBLE else View.GONE
            if (last != null) tvLastRate.text = getString(R.string.last_rate_hint, Format.moneyLtr(last.rate))

            // A typed rate that differs from the product's price for this chip
            // may be made the product's price too — offered, off by default.
            val typedRate = Digits.parse(etRate.text)
            val offeredRate = (result as? RateOffer.Result.Offer)?.rate
            val showUpdate = isSale() && product != null && rateWasTyped() &&
                typedRate != null && typedRate > 0.0 && typedRate != offeredRate &&
                result !is RateOffer.Result.UnitMismatch
            // Making a typed rate the product's price is a price change (21 Oct 2026): offered only
            // to whoever may change prices, as at the counter.
            // A wholesale or dealer customer's typed rate is not the ordinary price's new figure (schema 47).
            if (showUpdate && product != null && typedRate != null && priceTier == null &&
                com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT)) {
                cbUpdateRate.text = getString(
                    R.string.update_product_rate,
                    product.name,
                    getString(if (chosenRateType() == RateType.CASH) R.string.rate_type_cash else R.string.rate_type_credit),
                    Format.moneyLtr(typedRate)
                )
                cbUpdateRate.visibility = View.VISIBLE
                if (pendingRateTick) { cbUpdateRate.isChecked = true; pendingRateTick = false }
            } else {
                cbUpdateRate.isChecked = false
                cbUpdateRate.visibility = View.GONE
            }

            // A name that is not a product yet may be added to the list.
            val typedName = etItemName.text.toString().trim()
            if (goodsListAllowed() && product == null && typedName.isNotEmpty()) {
                cbAddProduct.text = getString(R.string.add_to_products, typedName)
                cbAddProduct.visibility = View.VISIBLE
                if (pendingAddTick) { cbAddProduct.isChecked = true; pendingAddTick = false }
            } else {
                cbAddProduct.isChecked = false
                cbAddProduct.visibility = View.GONE
            }
            refreshTotal()
        }

        // Set just below renderLines (it needs refreshBatchButton, defined later).
        var pullBack: (Int) -> Unit = {}

        fun renderLines() {
            linesContainer.removeAllViews()
            val density = resources.displayMetrics.density
            lines.forEachIndexed { i, d ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }
                // Built OUTSIDE the TextView's apply block: inside it, a bare
                // append() binds to TextView.append (which returns nothing),
                // not to a StringBuilder — that broke the build once.
                val rateText = if (d.isBonus) " (" + getString(R.string.bonus_tag) + ")"
                    else d.rate?.let { " × " + Format.money(it) }.orEmpty()
                val totalText = if (d.isBonus) "" else d.total()?.let { " = " + Format.moneyLtr(it) }.orEmpty()
                val lineText = "${i + 1}. " +
                    Format.goods(d.itemName, d.quantity, d.unit).orEmpty() + rateText + totalText
                val label = TextView(this).apply {
                    text = lineText
                    setTextColor(ContextCompat.getColor(this@PartyDetailActivity, R.color.ink))
                    textSize = 14f
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    minHeight = (48 * density).toInt()
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    // Tap to correct an item: it goes back into the boxes
                    // (and later back into the same place in the list).
                    setOnClickListener { pullBack(i) }
                }
                val remove = android.widget.ImageButton(this).apply {
                    setImageResource(R.drawable.ic_close)
                    contentDescription = getString(R.string.remove_line)
                    imageTintList = android.content.res.ColorStateList.valueOf(
                        ContextCompat.getColor(this@PartyDetailActivity, R.color.text_muted)
                    )
                    val ripple = android.util.TypedValue()
                    theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)
                    setBackgroundResource(ripple.resourceId)
                    layoutParams = LinearLayout.LayoutParams((48 * density).toInt(), (48 * density).toInt())
                    setOnClickListener {
                        lines.removeAt(i)
                        editingIndex = editingIndex?.let { if (i < it) it - 1 else it }
                        renderLines()
                        refreshRateSuggestion()
                    }
                }
                row.addView(label)
                row.addView(remove)
                linesContainer.addView(row)
            }
            // Qarz-e-Hasna is a loan of money. An entry carrying a list of
            // goods is a sale, and cannot be one.
            if (lines.isNotEmpty()) {
                cbQarzeHasna.isChecked = false
                cbQarzeHasna.isEnabled = false
            } else {
                cbQarzeHasna.isEnabled = true
            }
        }

        syncPaidNow()
        cgRateType.setOnCheckedStateChangeListener { _, _ ->
            syncPaidNow()
            val type = chosenRateType()
            for (i in lines.indices) lines[i] = lines[i].repriced(type, partyIsCustomer)
            renderLines()
            refreshRateSuggestion()
        }

        btnAddLine.setOnClickListener {
            val draft = editorDraft()
            if (draft == null || draft.itemName.isNullOrBlank()) {
                etItemName.error = getString(R.string.line_need_name)
                etItemName.requestFocus()
                return@setOnClickListener
            }
            if ((draft.quantity ?: 0.0) <= 0.0) {
                etQuantity.error = getString(R.string.line_need_qty)
                etQuantity.requestFocus()
                return@setOnClickListener
            }
            val at = editingIndex
            if (at != null && at <= lines.size) lines.add(at, draft) else lines += draft
            editingIndex = null
            // Clear the boxes for the next item.
            etItemName.setText("", false)
            etQuantity.setText("")
            etUnit.setText("", false)
            etRate.setText("")
            autoRate = null
            matchedProduct = null
            matchedProductId = null
            matchedFor = null
            pulled = null
            selectedBatch = null
            pendingBatchId = null
            lastSale = null
            lastCredit = null
            lastCash = null
            cbUpdateRate.isChecked = false
            cbAddProduct.isChecked = false
            btnBatch.visibility = View.GONE
            renderLines()
            refreshRateSuggestion()
            etItemName.requestFocus()
        }

        val simpleWatcher = { action: () -> Unit ->
            object : android.text.TextWatcher {
                override fun afterTextChanged(s: android.text.Editable?) = action()
                override fun beforeTextChanged(c: CharSequence?, a: Int, b: Int, cc: Int) {}
                override fun onTextChanged(c: CharSequence?, a: Int, b: Int, cc: Int) {}
            }
        }
        etRate.addTextChangedListener(simpleWatcher { refreshRateSuggestion(fill = false) })
        etAmount.addTextChangedListener(simpleWatcher {
            // The owner's own change. It is his figure only when goods are
            // already on the form; before that, or cleared, the items rule.
            if (!autoWriting) {
                amountByItems = false
                amountOwn = etAmount.text.isNotBlank() && (lines.isNotEmpty() || editorDraft() != null)
            }
            refreshTotal()
        })

        // Whether this is a customer decides everything sale-only above. A restored form finishes
        // putting itself back once it is known ([onCustomerKnown], R41).
        var customerKnown = false
        var onCustomerKnown: () -> Unit = {}
        lifecycleScope.launch {
            partyIsCustomer = dao.getParty(partyId)?.isCustomer ?: false
            if (isSale() && editing == null) lastSaleEntry = dao.lastSaleWithItems(partyId)
            lastSaleEntry?.let {
                btnRepeatLast.text = getString(R.string.repeat_last_sale, Format.dateOnly(it.entry.timestamp))
            }
            // Goods coming IN from a supplier belong on a supplier bill.
            btnSupplierBill.visibility =
                if (!partyIsCustomer && !isGiven && editing == null) View.VISIBLE else View.GONE
            val list = goodsListAllowed()
            etRate.visibility = if (list) View.VISIBLE else View.GONE
            view.findViewById<View>(R.id.tvRateLabel).visibility = etRate.visibility
            btnAddLine.visibility = if (list) View.VISIBLE else View.GONE
            refreshRateSuggestion()
            customerKnown = true
            onCustomerKnown()
        }

        /**
         * Look up whether the typed name is a product with recorded batches,
         * and show or hide the batch button accordingly.
         *
         * Only for a sale (isGiven) — a batch is something stock LEAVES from,
         * and "I Got" is money or goods coming back, not going out. Runs on
         * this screen's own lifecycleScope: it is a read for the UI, not a
         * write that must survive the screen closing, so it should be
         * cancelled along with everything else if the owner navigates away
         * mid-lookup.
         */
        fun refreshBatchButton() {
            if (!isGiven && !isReturn()) return
            val typed = etItemName.text.toString().trim()
            if (typed.isEmpty()) {
                selectedBatch = null
                lastSale = null
                lastCredit = null
                lastCash = null
                matchedProductId = null
                matchedFor = null
                // The product goes with the name: a cleared name must not
                // leave the last product's rate sitting in the Rate box.
                matchedProduct = null
                btnBatch.visibility = View.GONE
                refreshRateSuggestion()
                return
            }
            lifecycleScope.launch {
                val was = pulled?.takeIf { it.productId != null && ProductName.key(it.itemName.orEmpty()) == ProductName.key(typed) }
                val product = was?.productId?.let { dao.productById(it) } ?: dao.liveProductByName(typed)
                // Batches are what a SALE is drawn from; a return offers none.
                // What is left of each batch as the counter would say it (Fefo.options, Marhala 3).
                val options = if (isGiven) product?.let { com.innovation313.roshankhata.data.Fefo.options(dao, it) } ?: emptyList()
                    else emptyList()
                val last = if (isReturn() && product != null) dao.lastSaleRate(partyId, product.id) else null
                val lastCr = if (isSale() && product != null) dao.lastSaleRate(partyId, product.id, RateType.CREDIT) else null
                val lastCa = if (isSale() && product != null) dao.lastSaleRate(partyId, product.id, RateType.CASH) else null

                // The item name changed since this lookup started (the owner
                // kept typing) — do not act on a stale answer.
                if (etItemName.text.toString().trim() != typed) return@launch

                matchedProductId = product?.id
                matchedProduct = product?.let { com.innovation313.roshankhata.data.PriceTier.forCustomer(it, priceTier) }
                matchedFor = ProductName.key(typed)
                lastSale = last
                lastCredit = lastCr
                lastCash = lastCa
                // The product's own unit, when the owner has not typed one —
                // so the same goods are not counted as "bori" one day and
                // "bag" the next (stock adds only like to like). Never over
                // what he typed; filter=false keeps the dropdown shut.
                val productUnit = product?.defaultUnit?.trim()
                if (!productUnit.isNullOrEmpty() && etUnit.text.toString().isBlank()) {
                    etUnit.setText(UnitWords.label(productUnit), false)
                }
                refreshRateSuggestion()
                if (options.isEmpty()) {
                    selectedBatch = null
                    btnBatch.visibility = View.GONE
                } else {
                    btnBatch.visibility = View.VISIBLE
                    // An item tapped back out of the list keeps its batch.
                    // One no longer offered (sold out, its bill line removed) stays the item's own, unless he picks another.
                    val asked = selectedBatch?.id ?: pendingBatchId
                    selectedBatch = asked?.let { id -> options.find { it.id == id } }
                    pendingBatchId = asked.takeIf { selectedBatch == null }
                    btnBatch.text = selectedBatch?.let {
                        getString(R.string.batch_chosen, it.batchNumber ?: getString(R.string.batch_none))
                    } ?: getString(R.string.pick_batch)
                    btnBatch.setOnClickListener {
                        showBatchPicker(options) { chosen ->
                            selectedBatch = chosen
                            pendingBatchId = null
                            btnBatch.text = if (chosen == null) {
                                getString(R.string.pick_batch)
                            } else {
                                getString(
                                    R.string.batch_chosen,
                                    chosen.batchNumber ?: getString(R.string.batch_none)
                                )
                            }
                        }
                    }
                }
            }
        }

        pullBack = pull@{ i ->
            // One item in the boxes at a time: the owner finishes (adds) or
            // clears what is there before pulling another back.
            if (editorDraft() != null) {
                Toast.makeText(this, R.string.line_editor_busy, Toast.LENGTH_SHORT).show()
                return@pull
            }
            if (i !in lines.indices) return@pull
            val d = lines.removeAt(i)
            editingIndex = i
            etItemName.setText(d.itemName.orEmpty(), false)
            etQuantity.setText(d.quantity?.let { Format.plain(it) } ?: "")
            etUnit.setText(UnitWords.label(d.unit), false)
            // The Free option was retired (30 Sep 2026): an old free line comes
            // back as a plain one with no rate, for the owner to price or remove.
            etRate.setText(if (d.isBonus) "" else d.rate?.let { Calc.trim(it) } ?: "")
            // A rate the owner typed stays his; one that came from the
            // product may be refreshed by the lookup below.
            autoRate = if (d.rateEdited) null else d.rate
            matchedProductId = d.productId
            pendingBatchId = d.billItemId
            matchedFor = ProductName.key(d.itemName.orEmpty())
            pulled = d
            renderLines()
            refreshBatchButton()
            refreshRateSuggestion()
        }

        // "Last time's items": the same goods, at TODAY's prices for the chip
        // (an item with no product keeps its old rate, as the owner's). No
        // batches — last time's batch may be finished. Everything lands in the
        // list, to change or remove before saving.
        // "Scan bill photo": the kept lines join the list at the BILL's rate
        // (what was actually charged — marked as the owner's, so no price
        // chip re-prices it), matched to a product where the name is one.
        // The bill's picture becomes this entry's bill photo, and its number
        // goes into an empty note. All of it stays editable until Save.
        fun startBillScan() {
            scanForPayment = false
            scanFlow.chooseSource()
        }
        btnScanBill.setOnClickListener { startBillScan() }
        onScanUsed = { bill, kept, photo ->
            if (photo != null) {
                BillPhoto.delete(pendingBillPhoto)
                pendingBillPhoto = photo
                billButton?.setText(R.string.entry_bill_chip_done)
            }
            if (etNote.text.isBlank()) {
                bill.billNumber?.let { etNote.setText(getString(R.string.bill_scan_number, it)) }
            }
            lifecycleScope.launch {
                val products = runCatching { dao.productsOnce() }.getOrDefault(emptyList())
                val drafts = kept.map { item ->
                    val product = products.firstOrNull { it.name.trim().equals(item.name.trim(), ignoreCase = true) }
                        ?.let { com.innovation313.roshankhata.data.PriceTier.forCustomer(it, priceTier) }
                    LineDraft(
                        itemName = item.name, quantity = item.quantity, unit = item.unit,
                        rate = item.rate, rateEdited = true,
                        productId = product?.id,
                        creditPrice = product?.creditPrice, cashPrice = product?.salePrice,
                        productUnit = product?.defaultUnit
                    )
                }
                lines.addAll(drafts)
                renderLines()
                refreshRateSuggestion()
                // Started from the card's chip, the lines land in the details
                // step, out of sight — open it so the owner sees what was read.
                if (view.findViewById<View>(R.id.stepTwo).visibility != View.VISIBLE) {
                    view.findViewById<View>(R.id.btnMoreDetails).performClick()
                }
            }
        }

        btnRepeatLast.setOnClickListener {
            val source = lastSaleEntry ?: return@setOnClickListener
            lifecycleScope.launch {
                val type = chosenRateType()
                val drafts = source.orderedItems().map { item ->
                    val product = item.productId?.let { dao.productById(it) }?.let { com.innovation313.roshankhata.data.PriceTier.forCustomer(it, priceTier) }
                    when {
                        // Went free last time. Free is no longer offered, so it
                        // comes as a plain line with NO rate: never priced
                        // silently; the owner prices it or removes it.
                        item.isBonus -> LineDraft(
                            itemName = item.itemName, quantity = item.quantity, unit = item.unit, rate = null,
                            productId = product?.id
                        )
                        product != null -> {
                            val price = RateOffer.price(
                                isCustomer = true,
                                creditPrice = product.creditPrice,
                                cashPrice = product.salePrice,
                                productUnit = product.defaultUnit,
                                rateType = type,
                                typedUnit = item.unit.orEmpty()
                            )
                            LineDraft(
                                itemName = item.itemName, quantity = item.quantity, unit = item.unit,
                                rate = (price as? RateOffer.Result.Offer)?.rate,
                                productId = product.id,
                                creditPrice = product.creditPrice, cashPrice = product.salePrice,
                                productUnit = product.defaultUnit
                            )
                        }
                        else -> LineDraft(
                            itemName = item.itemName, quantity = item.quantity, unit = item.unit,
                            rate = item.rate, rateEdited = true
                        )
                    }
                }
                lines.addAll(drafts)
                renderLines()
                refreshRateSuggestion()
            }
        }

        etItemName.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                // The list opens ABOVE the field, not below: below runs across
                // Quantity, Unit and the rest of the form still to be filled.
                // Supplier Bill's own product field already reads this way.
                // Row height is approximate (a row is 48dp min, taller with
                // its second line) — the constant is the worst case, so the
                // list sits a little clear of the field rather than touching
                // it, never overlapping it.
                val rowHeight = (56 * resources.displayMetrics.density).toInt()
                etItemName.dropDownVerticalOffset = -(etItemName.height + 3 * rowHeight)
            } else {
                refreshBatchButton()
            }
        }

        // Tapping a suggestion is the owner finishing the name, so the
        // product lookup runs there and then. Without this it would wait for
        // the focus to leave the box, and the rate offer and batch button
        // would sit hidden while the name they name is already on screen.
        etItemName.setOnItemClickListener { _, _, _, _ -> refreshBatchButton() }

        // The name moved on: the product and batch of the old one go at once (R2a-11, BC-3109). They waited for the box to lose
        // focus, which a tap on Save or "Add item" does not take: "Urea" corrected to "DAP" was sold from Urea's stock.
        etItemName.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(c: CharSequence?, a: Int, b: Int, cc: Int) {}
            override fun onTextChanged(c: CharSequence?, a: Int, b: Int, cc: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                if (matchedFor == null || ProductName.key(s.toString()) == matchedFor) return
                matchedFor = null
                matchedProductId = null
                matchedProduct = null
                selectedBatch = null
                pendingBatchId = null
                lastSale = null
                lastCredit = null
                lastCash = null
                btnBatch.visibility = View.GONE
                refreshRateSuggestion()
            }
        })

        etQuantity.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) = refreshRateSuggestion()
            override fun beforeTextChanged(c: CharSequence?, a: Int, b: Int, cc: Int) {}
            override fun onTextChanged(c: CharSequence?, a: Int, b: Int, cc: Int) {}
        })
        // The unit decides whether the rate applies at all (see above).
        etUnit.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) = refreshRateSuggestion()
            override fun beforeTextChanged(c: CharSequence?, a: Int, b: Int, cc: Int) {}
            override fun onTextChanged(c: CharSequence?, a: Int, b: Int, cc: Int) {}
        })

        val rgRecovery: RadioGroup = view.findViewById(R.id.rgRecovery)
        val rbDoubtful: RadioButton = view.findViewById(R.id.rbDoubtful)
        val tvRecoveryLabel: TextView = view.findViewById(R.id.tvRecoveryLabel)

        // Recovery confidence only means something for money going *out*
        // (something I expect back). On an "I Got" entry there is nothing to
        // recover, so the choice is hidden rather than left to confuse.
        if (!isGiven) {
            tvRecoveryLabel.visibility = View.GONE
            rgRecovery.visibility = View.GONE
        }

        // ---- How the money arrived ----
        //
        // The mirror image of recovery above: meaningful only on money coming
        // IN. Goods handed over on udhar were not paid by any method, so on an
        // "I Gave" entry the whole section stays hidden and the column stays
        // null.
        val cgPaymentMethod: ChipGroup = view.findViewById(R.id.cgPaymentMethod)
        // The payment's own id (schema 39, 29 Oct 2026): shown only beside a way that has one (PaymentRef).
        val etPaymentRef: EditText = view.findViewById(R.id.etPaymentRef)
        /** The chip for a stored method key; none for null or a key this build does not know. */
        fun checkMethod(key: String?) = when (key) {
            PaymentMethod.CASH -> cgPaymentMethod.check(R.id.chipCash)
            PaymentMethod.BANK -> cgPaymentMethod.check(R.id.chipBank)
            PaymentMethod.CHEQUE -> cgPaymentMethod.check(R.id.chipCheque)
            PaymentMethod.ONLINE -> cgPaymentMethod.check(R.id.chipOnline)
            PaymentMethod.WALLET -> cgPaymentMethod.check(R.id.chipWallet)
            else -> cgPaymentMethod.clearCheck()
        }
        if (!isGiven) {
            view.findViewById<View>(R.id.paymentMethodSection).visibility = View.VISIBLE
            // Money received is marked Cash unless the owner taps another way (21 Oct 2026, the owner:
            // "the professional way"): an unmarked "I got" was left out of the drawer's count, and
            // most money over a counter is cash. An entry being edited keeps what it had.
            // 8 Nov 2026 review (C2): only for a CUSTOMER. Goods taken on credit from a supplier were paid by no
            // method, and a pre-ticked Cash made the drawer count them as money received; the section is hidden
            // for a supplier and nothing is ticked, once the party is known.
            if (editing == null && restore == null) {
                val prevKnown = onCustomerKnown
                // A supplier's "I got" is settled below (T43: "What did you get?", Goods to begin with — nothing ticked).
                val settle: () -> Unit = {
                    if (partyIsCustomer) cgPaymentMethod.check(R.id.chipCash)
                }
                if (customerKnown) settle() else onCustomerKnown = { prevKnown(); settle() }
            }
        }

        // "Scan payment slip" (1 Oct): a JazzCash/Easypaisa screenshot or a
        // bank slip, read on the phone (PaymentScan) and checked by the owner.
        // A new "I got" entry only: an entry being edited keeps what it has.
        // What was read only fills boxes; nothing is saved until Save.
        //  - amount: replaces the box, since the owner chose to use it;
        //  - reference: into the note, added to whatever is written there;
        //  - date: only a day that has already come, kept at the time now
        //    when it is today (a ledger never takes a future date);
        //  - the slip's picture: this entry's bill photo.
        // How it was paid is left to the owner: a screenshot does not say
        // for certain whether it was a bank or a wallet.
        fun startPaymentScan() {
            scanForPayment = true
            scanFlow.chooseSource(R.string.payment_scan)
        }

        // ---- One chip, two ways in (2 Oct) ----
        // "Scan payment slip" used to sit under the payment chips, and with
        // the keypad and Save pinned at the bottom it was pushed out of sight.
        // The card's "Bill photo" chip is always on screen, and a scan keeps
        // its picture as the entry's bill photo anyway — so the chip offers
        // both: scan and fill (a payment slip on "I got", a bill on a sale),
        // or the photo alone. Where no scan applies (a supplier's "I gave",
        // or editing) it goes straight to the photo, as before.
        billButton?.setOnClickListener {
            val scan: (() -> Unit)? = when {
                editing != null -> null
                !isGiven -> ({ startPaymentScan() })
                isSale() -> ({ startBillScan() })
                else -> null
            }
            if (scan == null) {
                pickPhotoOnly()
                return@setOnClickListener
            }
            val scanLabel = getString(if (isGiven) R.string.bill_scan else R.string.payment_scan)
            ChoiceSheet.show(
                this, getString(R.string.entry_bill_chip),
                listOf(ChoiceSheet.camera(scanLabel), ChoiceSheet.photo(getString(R.string.bill_chip_photo_only)))
            ) { which ->
                if (which == 0) scan() else pickPhotoOnly()
            }
        }
        onPaymentScanUsed = { payment, photo ->
            payment.amount?.let {
                etAmount.setText(Calc.trim(it))
                etAmount.setSelection(etAmount.text.length)
            }
            payment.reference?.let { ref ->
                // Into the reference box when the owner has said a way that has one (29 Oct 2026); while the
                // entry still reads as cash the box is not there, so the note keeps it as before.
                if (etPaymentRef.visibility == View.VISIBLE) {
                    if (etPaymentRef.text.isBlank()) etPaymentRef.setText(ref)
                } else {
                    val tag = getString(R.string.payment_scan_reference, ref)
                    val now = etNote.text.toString().trim()
                    if (!now.contains(ref)) etNote.setText(if (now.isEmpty()) tag else "$now\n$tag")
                }
            }
            payment.date?.let { day ->
                val now = System.currentTimeMillis()
                if (!android.text.format.DateUtils.isToday(day) && day <= now) {
                    chosenTime = day
                    attachDate()
                }
            }
            if (photo != null) {
                BillPhoto.delete(pendingBillPhoto)
                pendingBillPhoto = photo
                billButton?.setText(R.string.entry_bill_chip_done)
            }
        }

        /** The key behind whichever chip is checked, or null when none is. */
        fun chosenPaymentMethod(): String? = when (cgPaymentMethod.checkedChipId) {
            R.id.chipCash -> PaymentMethod.CASH
            R.id.chipBank -> PaymentMethod.BANK
            R.id.chipCheque -> PaymentMethod.CHEQUE
            R.id.chipOnline -> PaymentMethod.ONLINE
            R.id.chipWallet -> PaymentMethod.WALLET
            else -> null
        }
        fun showRefBox() {
            etPaymentRef.visibility = if ((!isGiven || paysSupplier()) && PaymentRef.applies(chosenPaymentMethod())) View.VISIBLE else View.GONE
            view.findViewById<View>(R.id.tvPaymentRefLabel).visibility = etPaymentRef.visibility
        }
        // After the first check above (lesson 4): the listener only follows the chip, it decides nothing.
        cgPaymentMethod.setOnCheckedStateChangeListener { _, _ -> showRefBox() }
        showRefBox()

        // M40 (8 Nov 2026 review): cash paid to a supplier never reduced the drawer, because an "I gave" carried no way
        // of paying. Money paid to a supplier now asks "How was it paid?" and starts as Cash (goods sent back carry none).
        if (isGiven) {
            val prevKnown = onCustomerKnown
            val settleGiven: () -> Unit = {
                if (!partyIsCustomer) {
                    paymentSection.visibility = View.VISIBLE
                    if (editing == null && restore == null) cgPaymentMethod.check(R.id.chipCash)
                    showRefBox()
                }
            }
            if (customerKnown) settleGiven() else onCustomerKnown = { prevKnown(); settleGiven() }
        }

        // T43 (17 Nov 2026, the owner: many shops write everything on the khata and never open the Cashbook): a supplier's
        // "I got" asks "What did you get?". Goods (on credit), chosen to begin with, saves no way of paying and nothing
        // joins the drawer (C2 stays fixed); Money shows "How was it paid?" with Cash to begin with, and the entry is
        // written as EntryKind.MONEY, the one mark the drawer counts a supplier's cash by (old rows marked Cash by the
        // pre-8-Nov default carry no such mark). An edit shows what the entry is; an opening balance is not asked.
        // A wallet's or bank's payment notice opened on a supplier is money.
        if (!isGiven) {
            fun showSupplierMoney(money: Boolean) {
                paymentSection.visibility = if (money) View.VISIBLE else View.GONE
                if (!money) cgPaymentMethod.clearCheck()
                else if (cgPaymentMethod.checkedChipId == View.NO_ID) cgPaymentMethod.check(R.id.chipCash)
                showRefBox()
            }
            val prevKnown = onCustomerKnown
            val settleGot: () -> Unit = {
                val kept = com.innovation313.roshankhata.data.EntryKind.shown(editing?.entry?.entryKind)
                if (!partyIsCustomer && kept != com.innovation313.roshankhata.data.EntryKind.OPENING) {
                    val money = restore?.takeIf { it.containsKey(F_SUPPLIER_MONEY) }?.getBoolean(F_SUPPLIER_MONEY)
                        ?: if (editing != null) kept == com.innovation313.roshankhata.data.EntryKind.MONEY
                        else prefillMethod != null
                    supplierGotSection.visibility = View.VISIBLE
                    // The chip first, then the listener (lesson 4): the listener only follows the chip.
                    cgSupplierGot.check(if (money) R.id.chipGotMoney else R.id.chipGotGoods)
                    showSupplierMoney(money)
                    // Money he paid with no way of paying written keeps none: Cash put in here would join a counted day's drawer (BC-2900).
                    // A rebuilt form keeps none when none was ticked on it (BC-3108).
                    if (money && (if (restore != null) restore.getString(F_METHOD) == null else editing != null && editing.entry.paymentMethod == null)) cgPaymentMethod.clearCheck()
                    cgSupplierGot.setOnCheckedStateChangeListener { _, _ -> showSupplierMoney(supplierMoney()) }
                } else if (!partyIsCustomer) {
                    // An opening balance owed to a supplier: goods or money, it was no way of paying.
                    cgPaymentMethod.clearCheck()
                    paymentSection.visibility = View.GONE
                    showRefBox()
                }
            }
            if (customerKnown) settleGot() else onCustomerKnown = { prevKnown(); settleGot() }
        }

        // ---- A payment a wallet or bank app announced (PaymentVoice): put in, never saved ----
        if (editing == null && restore == null) {
            if (!isGiven && prefillMethod != null) {
                checkMethod(prefillMethod)
                prefillRef?.trim()?.takeIf { it.isNotEmpty() }?.let { etPaymentRef.putWhole(it) }
                showRefBox()
            }
            prefillNote?.trim()?.takeIf { it.isNotEmpty() }?.let { etNote.putWhole(it.take(500)) }
        }

        // ---- Editing: put the entry back on the form ----
        if (editing != null) {
            val e = editing.entry
            etNote.putWhole(e.note)
            cbQarzeHasna.isChecked = e.isQarzeHasna
            if (isGiven && e.recovery == Recovery.DOUBTFUL) rbDoubtful.isChecked = true
            if (e.paymentMethod != null) checkMethod(e.paymentMethod)
            etPaymentRef.putWhole(e.paymentRef)
            showRefBox()
            // The chip first, while the list is still empty, so nothing is
            // re-priced by setting it.
            if (e.rateType == RateType.CASH) cgRateType.check(R.id.chipRateCash)
            // Every saved rate counts as the owner's own: it was agreed at the
            // time of the sale, and a chip switch while editing must not move
            // it to today's price.
            lines.addAll(editing.orderedItems().map {
                LineDraft(
                    itemName = it.itemName,
                    quantity = it.quantity,
                    unit = it.unit,
                    rate = it.rate,
                    productId = it.productId,
                    billItemId = it.billItemId,
                    rateEdited = true,
                    isBonus = it.isBonus,
                    // Advice written on the entry screen survives an edit.
                    crop = it.crop,
                    pest = it.pest,
                    dose = it.dose
                )
            })
            // An old line that was never tied stays as it was unless he writes in it: this edit is not about its stock.
            lines.filter { it.productId == null }.forEach { noProduct += ProductName.key(it.itemName.orEmpty()) }
            // Saved at exactly its items' total: keeps following them. Saved
            // at a figure of its own (a discount, or items with no total):
            // keeps that figure.
            val savedAtTotal = EntryLines.total(lines)?.let {
                EntryLines.compare(it, e.amount) is EntryLines.AmountCheck.Equal
            } ?: false
            amountByItems = savedAtTotal
            amountOwn = lines.isNotEmpty() && !savedAtTotal
            renderLines()
            refreshRateSuggestion()
        }

        // ---- A form the screen was rebuilt under (23 Oct 2026, the review, R41): as it stood ----
        // Over whatever the lines above put in (an edit's saved entry). The rate chip first, while the
        // list is replaced right after; the amount's two flags before its figure, so the items do not
        // take it over; the Rate box last, with the figure the app itself had put there, so a rate
        // the owner typed stays his. Not put back: the signature drawn on the form (a picture, not
        // state) and the two product offers' ticks (shown again, unticked, by the lookup). Both are kept since
        // 17 Nov 2026 (L024): the signature from its file, the ticks once the lookup shows their offers.
        if (restore != null) {
            cgRateType.check(if (restore.getBoolean(F_CASH)) R.id.chipRateCash else R.id.chipRateCredit)
            lines.clear()
            lines.addAll(com.innovation313.roshankhata.ui.EntryFormLines.fromJson(restore.getString(F_LINES)))
            etNote.putWhole(restore.getString(F_NOTE))
            cbQarzeHasna.isChecked = restore.getBoolean(F_QARZ)
            restore.getInt(F_RECOVERY, View.NO_ID).takeIf { it != View.NO_ID && isGiven }?.let { rgRecovery.check(it) }
            // Money paid to a supplier says its way and its reference too (R2a-10, BC-3108): only an "I got" had them back.
            checkMethod(restore.getString(F_METHOD))
            etPaymentRef.putWhole(restore.getString(F_REF))
            showRefBox()
            amountOwn = restore.getBoolean(F_AMOUNT_OWN)
            amountByItems = restore.getBoolean(F_AMOUNT_BY_ITEMS)
            autoWriting = true
            try {
                etAmount.setText(restore.getString(F_AMOUNT).orEmpty())
                etAmount.setSelection(etAmount.text.length)
            } finally {
                autoWriting = false
            }
            etItemName.setText(restore.getString(F_ITEM).orEmpty(), false)
            etQuantity.setText(restore.getString(F_QTY).orEmpty())
            etUnit.setText(restore.getString(F_UNIT).orEmpty(), false)
            editingIndex = restore.getInt(F_EDIT_INDEX, -1).takeIf { it >= 0 }
            pendingBatchId = restore.getLong(F_BATCH, 0L).takeIf { it > 0L }
            autoRate = if (restore.containsKey(F_AUTO_RATE)) restore.getDouble(F_AUTO_RATE) else null
            etRate.setText(restore.getString(F_RATE).orEmpty())
            // After the boxes are filled, so only the owner's own typing from here on forgets them.
            pendingRateTick = restore.getBoolean(F_TICK_RATE)
            pendingAddTick = restore.getBoolean(F_TICK_ADD)
            val forgetTicks = object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) { pendingRateTick = false; pendingAddTick = false }
            }
            etItemName.addTextChangedListener(forgetTicks)
            etRate.addTextChangedListener(forgetTicks)
            if (restore.getBoolean(F_SIG_CHANGED)) {
                // Read back on the same line the copy was written on, so a write still waiting comes first; the
                // picture is put in only if the owner has not signed again meanwhile (L4, 2 Dec 2026).
                val keptPath = restore.getString(F_SIG_FILE)
                com.innovation313.roshankhata.ui.ImageFiles.LINE.ask<android.graphics.Bitmap?>(
                    null,
                    { keptPath?.let { com.innovation313.roshankhata.ui.ImageFiles.readPng(java.io.File(it)) } }
                ) { kept -> if (!isFinishing && !isDestroyed && !sigRow.changed) sigRow.restoreChanged(kept) }
            }
            chosenTime = restore.getLong(F_TIME, chosenTime)
            attachDate()
            renderLines()
            refreshRateSuggestion(fill = false)
            // What waits on knowing this is a customer: the paid-now tick and the product in the boxes.
            val afterLookup: () -> Unit = {
                syncPaidNow()
                if (cbPaidNow.visibility == View.VISIBLE) cbPaidNow.isChecked = restore.getBoolean(F_PAID_NOW)
                if (etItemName.text.isNotBlank()) refreshBatchButton()
                refreshRateSuggestion(fill = false)
            }
            // After what the form itself waits to settle, never in place of it (R2a-09, BC-3108): a supplier's "What did you get?"
            // and "How was it paid?" were lost, and his 5,000 back was saved as goods, out of the drawer.
            if (customerKnown) afterLookup() else { val prevKnown = onCustomerKnown; onCustomerKnown = { prevKnown(); afterLookup() } }
        }

        // The Save button's action, set once the dialog exists below; the
        // over-return check calls it again after the owner has answered.
        var requestSave: () -> Unit = {}

        // One Save at a time (22 Dec 2026): true from the tap until the form is written, or stays with its reason said.
        // The product offers, the return check, the twin and the limit are all read or asked in between, and a second
        // tap meanwhile started a second save of the same entry.
        var checking = false
        fun stay() { checking = false }

        /** What the book must say before Save goes on; a read that fails says so and leaves the form as it is. */
        fun readThen(block: suspend () -> Unit) {
            lifecycleScope.launch {
                try {
                    block()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    stay()
                    com.innovation313.roshankhata.data.AppFailures.report(e)
                }
            }
        }

        // Validates, asks what must be asked, and hands the write to [commit] (FormGuard.onSaveWrite: the form closes
        // only once the entry is in the book). False: refused here, the form stays as it was. True: a check or a
        // question has it now, and ends in [commit], in requestSave again, or in stay().
        fun trySave(commit: (com.innovation313.roshankhata.ui.FormGuard.Pending) -> Unit): Boolean {
            // Kept to the shop's coin (3 Nov 2026 audit, M08): a typed 1000/3 was saved as 333.3333333333333.
            val amount = Calc.evalMoney(etAmount.text.toString())
            if (amount == null) {
                Toast.makeText(this, if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(etAmount.text.toString())) R.string.amount_no_minus else R.string.enter_valid_amount, Toast.LENGTH_SHORT).show()
                return false
            }
            val note = etNote.text.toString().trim().ifEmpty { null }

            val recovery = if (isGiven && rbDoubtful.isChecked) {
                Recovery.DOUBTFUL
            } else {
                Recovery.CERTAIN
            }

            // The items: every one in the list, plus whatever is still in the
            // boxes. With a list, the boxes must hold a complete item or
            // nothing — half an item is not saved silently.
            val editor = editorDraft()
            if (lines.isNotEmpty() && editor != null && !editor.isComplete()) {
                if (editor.itemName.isNullOrBlank()) {
                    etItemName.error = getString(R.string.line_need_name)
                    etItemName.requestFocus()
                } else {
                    etQuantity.error = getString(R.string.line_need_qty)
                    etQuantity.requestFocus()
                }
                return false
            }
            val all = lines.toMutableList()
            val at = editingIndex
            if (editor != null) {
                if (at != null && at <= all.size) all.add(at, editor) else all.add(editor)
            }

            // A name typed last and saved at once was asked about by nobody: every named item with no product is looked up here,
            // once, and tied (R2a-11, BC-3109). What the boxes show does not move under the owner's tap.
            fun unasked(d: LineDraft?) = d != null && d.productId == null && !d.addToProducts &&
                !d.itemName.isNullOrBlank() && ProductName.key(d.itemName.orEmpty()) !in noProduct
            if ((isGiven || isReturn()) && all.any { unasked(it) }) {
                readThen {
                    for (name in all.filter { unasked(it) }.mapNotNull { it.itemName }.distinctBy { ProductName.key(it) }) {
                        val key = ProductName.key(name)
                        val p = dao.liveProductByName(name)
                        if (p == null) { noProduct += key; continue }
                        for (i in lines.indices) if (unasked(lines[i]) && ProductName.key(lines[i].itemName.orEmpty()) == key) lines[i] = lines[i].copy(productId = p.id)
                        if (matchedProductId == null && ProductName.key(etItemName.text.toString()) == key) { matchedProduct = com.innovation313.roshankhata.data.PriceTier.forCustomer(p, priceTier); matchedProductId = p.id; matchedFor = key }
                    }
                    stay()
                    requestSave()
                }
                return true
            }
            val items = all.mapNotNull { it.toItem() }

            // The product offers the owner ticked — add a new name to the
            // products list, or make a typed rate the product's price — are
            // applied first, then Save runs again with each item linked.
            if (all.any { it.updateProductRate || it.addToProducts }) {
                // Exactly where the boxes' item was placed above — not a
                // search, which would find an identical listed item first.
                val editorPos = when {
                    editor == null -> -1
                    at != null && at <= lines.size -> at
                    else -> all.size - 1
                }
                val type = chosenRateType()
                val sale = isSale()
                // A product's own price changes only for whoever may change prices (PRICE_EDIT, 17 Nov 2026, the
                // owner's yes): a cashier's rate stays this entry's alone; a change is written in Who did what.
                val mayPrice = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT)
                readThen {
                    // Written on AppScope, waited for here: leaving the screen in that moment cannot cut it in half.
                    AppScope.async { for (idx in all.indices) {
                        val d = all[idx]
                        if (!d.updateProductRate && !d.addToProducts) continue
                        var productId = d.productId
                        if (d.addToProducts && productId == null && !d.itemName.isNullOrBlank()) {
                            productId = dao.findOrCreateProduct(d.itemName.orEmpty(), defaultUnit = d.unit).id
                        }
                        val rate = d.rate
                        if (sale && productId != null && rate != null && rate > 0.0 && !d.isBonus && mayPrice) {
                            dao.productById(productId)?.let { p ->
                                val was = if (type == RateType.CASH) p.salePrice else p.creditPrice
                                if (was != rate) {
                                    dao.updateProduct(
                                        if (type == RateType.CASH) p.copy(salePrice = rate) else p.copy(creditPrice = rate)
                                    )
                                    dao.log(com.innovation313.roshankhata.data.AuditAction.PRICE_CHANGED,
                                        com.innovation313.roshankhata.data.Access.userName, "products", p.id,
                                        "${p.name}: ${was?.let { Format.plain(it) } ?: "-"} > ${Format.plain(rate)}")
                                }
                            }
                        }
                        all[idx] = d.copy(productId = productId, updateProductRate = false, addToProducts = false)
                    } }.await()
                    lines.clear()
                    all.forEachIndexed { i, d -> if (i != editorPos) lines += d }
                    if (editorPos >= 0) matchedProductId = all[editorPos].productId
                    cbUpdateRate.isChecked = false
                    cbAddProduct.isChecked = false
                    renderLines()
                    stay()
                    requestSave()
                }
                return true
            }

            // A return larger than this customer holds on the book is not
            // refused (the goods may predate the app), but the owner is asked
            // FIRST, while the form is still open — "No" loses nothing.
            if (isReturn() && !returnChecked && items.any { it.productId != null && it.quantity != null }) {
                readThen {
                    val over = mutableListOf<String>()
                    items.filter { it.productId != null && it.quantity != null }
                        .groupBy { Pair(it.productId ?: 0L, it.unit) }
                        .forEach { (key, group) ->
                            val returning = group.sumOf { it.quantity ?: 0.0 }
                            val held = dao.netGoodsWithParty(
                                partyId, key.first, key.second,
                                excludeEntryId = editing?.entry?.id ?: 0L
                            )
                            if (returning > held + 1e-9) {
                                over += getString(
                                    R.string.return_more_than_taken,
                                    Format.isolate(partyName),
                                    Format.plain(maxOf(held, 0.0)),
                                    key.second.orEmpty(),
                                    group.first().itemName.orEmpty()
                                )
                            }
                        }
                    if (over.isEmpty()) {
                        returnChecked = true
                        stay()
                        requestSave()
                    } else {
                        MaterialAlertDialogBuilder(this@PartyDetailActivity)
                            .setMessage(over.joinToString("\n\n"))
                            .setPositiveButton(R.string.proceed_anyway) { _, _ ->
                                returnChecked = true
                                stay()
                                requestSave()
                            }
                            .setNegativeButton(R.string.cancel) { _, _ -> stay() }
                            .setOnCancelListener { stay() }
                            .show()
                    }
                }
                return true
            }

            // Which price list the sale was at — recorded when a rate was.
            // Fixed now, never recalculated (see LedgerEntry.rateType).
            // The one rule both platforms keep (3 Nov 2026 audit, C2): a ticked "money received now" makes the sale a
            // CASH one even when no goods line has a rate — the paired "I got" is written only for a CASH sale, and
            // a sale of unpriced goods left the customer owing money he had paid.
            val rateType = RateType.forEntry(
                isSale = isSale(), goodsHaveRate = items.any { it.rate != null },
                cashRate = chosenRateType() == RateType.CASH, paidNow = cbPaidNow.isChecked,
                kept = editing?.entry?.rateType
            )

            // The one rule both forms keep (KhataMoney, T43): goods carry no way of paying; money paid to a supplier,
            // money from a customer, and money a supplier handed back (Money chosen) do.
            val methodApplies = com.innovation313.roshankhata.data.KhataMoney.carriesMethod(
                isGiven, partyIsCustomer, items.isNotEmpty(), supplierMoney())
            val kind = if (com.innovation313.roshankhata.data.KhataMoney.isSupplierMoney(
                    isGiven, partyIsCustomer, items.isNotEmpty(), supplierMoney()))
                com.innovation313.roshankhata.data.EntryKind.MONEY else com.innovation313.roshankhata.data.EntryKind.NORMAL
            val entry = LedgerEntry(
                partyId = partyId,
                amount = amount,
                isGiven = isGiven,
                note = note,
                entryNumber = "",
                isQarzeHasna = cbQarzeHasna.isChecked,
                recovery = recovery,
                timestamp = chosenTime,
                billPhotoPath = pendingBillPhoto,
                // Null unless a chip was actually tapped, and null on
                // every "I Gave" entry, where the section never appeared.
                // A goods return was not "paid" by any method (the section is
                // hidden for it), so nothing is recorded there either.
                createdBy = com.innovation313.roshankhata.data.Access.userName,
                paymentMethod = if (methodApplies) chosenPaymentMethod() else null,
                // The reference rides with its method and only with one that has one (PaymentRef).
                paymentRef = if (methodApplies) PaymentRef.clean(chosenPaymentMethod(), etPaymentRef.text.toString()) else null,
                rateType = rateType,
                entryKind = kind
            )

            // The goods travel as lines, not on the entry (v20 — see
            // EntryItem). A bare money entry has none. Product and batch are
            // tagged per line at the moment the owner confirms, so this sale
            // never needs the "tie existing entries" backfill to count towards
            // stock. entryId and lineNo are set by the DAO from the id the
            // insert returns, inside the same transaction.

            if (editing != null) {
                // The same entry, its number and creation untouched, with its
                // complete new set of items — one transaction (see
                // updateEntryWithItems). Legacy goods columns ride along as
                // they were (copy), written by nothing.
                val updated = editing.entry.copy(
                    amount = amount,
                    note = note,
                    isQarzeHasna = entry.isQarzeHasna,
                    recovery = recovery,
                    timestamp = chosenTime,
                    paymentMethod = entry.paymentMethod,
                    paymentRef = entry.paymentRef,
                    rateType = rateType,
                    // MONEY or NORMAL as the form says; the DAO keeps a stored opening balance (updateEntryWithItems).
                    entryKind = kind
                )
                val sigChanged = sigRow.changed
                val sig = sigRow.current
                val dueTouched = entryDueTouched
                val due = entryDue
                val ctx = applicationContext
                var pictureLost = false
                commit(com.innovation313.roshankhata.ui.FormGuard.Pending(write = {
                    // The edit and its row in Who did what are one transaction (21 Dec 2026 review, L3, BC-1576).
                    // Onto the entry as it is now, only what this form changed (BC-3302); refused, the form stays and it is said.
                    dao.editEntryAudited(editing.entry, editing.orderedItems(), updated, items)
                    if (sigChanged) withContext(Dispatchers.IO) {
                        pictureLost = runCatching {
                            if (sig != null) com.innovation313.roshankhata.data.EntrySignature.save(ctx, updated.id, sig)
                            else com.innovation313.roshankhata.data.EntrySignature.delete(ctx, updated.id)
                        }.isFailure
                    }
                }) {
                    if (pictureLost) Toast.makeText(ctx, R.string.picture_not_saved, Toast.LENGTH_LONG).show()
                    if (dueTouched) saveHarvestPromise(due)
                    // Half of a cash sale whose amount changed: ask about the other half (3 Nov 2026 audit, M13).
                    if (editing.entry.pairedEntryId != null && Money.isNotZero(amount - editing.entry.amount)) {
                        askPairFollows(editing.entry, amount)
                    }
                })
                stay()
                return true
            }

            // Warn BEFORE writing, not after — a warning that arrives once
            // the entry is already in the ledger is just an accusation. And while the form is still open (22 Dec 2026):
            // Cancel on either question comes back to everything that was typed; it used to come back to nothing.
            val paidNow = cbPaidNow.isChecked
            val signature = sigRow.current
            readThen {
                checkTwinThenSave(entry, paidNow, stay = { stay() }) {
                    // The photo now belongs to this entry (23 Oct 2026, the review): left pending, the closing form
                    // deleted the file the saved entry points at. Given back if the write fails.
                    billPhotoInWrite = pendingBillPhoto
                    pendingBillPhoto = null
                    commit(newEntryWrite(entry, items, paidNow, signature))
                    stay()
                }
            }
            return true
        }

        val dialog = MaterialAlertDialogBuilder(this).setView(view).create()
        entryDialog = dialog

        // The form as it opened (5 Nov 2026), set once it is showing: what leaving it is measured against.
        var formBaseline: Bundle? = null

        // What onSaveInstanceState keeps of this form (R41): everything the owner put on it, as text
        // and figures, read back by the restore block above.
        val snapshot: () -> Bundle = {
            val b = Bundle()
            b.putBoolean(F_GIVEN, isGiven)
            b.putLong(F_EDIT, editing?.entry?.id ?: 0L)
            b.putString(F_AMOUNT, etAmount.text.toString())
            b.putBoolean(F_AMOUNT_OWN, amountOwn)
            b.putBoolean(F_AMOUNT_BY_ITEMS, amountByItems)
            b.putString(F_NOTE, etNote.text.toString())
            b.putLong(F_TIME, chosenTime)
            b.putBoolean(F_CASH, chosenRateType() == RateType.CASH)
            b.putString(F_LINES, com.innovation313.roshankhata.ui.EntryFormLines.toJson(lines))
            b.putString(F_ITEM, etItemName.text.toString())
            b.putString(F_QTY, etQuantity.text.toString())
            b.putString(F_UNIT, etUnit.text.toString())
            b.putString(F_RATE, etRate.text.toString())
            autoRate?.let { b.putDouble(F_AUTO_RATE, it) }
            editingIndex?.let { b.putInt(F_EDIT_INDEX, it) }
            (selectedBatch?.id ?: pendingBatchId)?.let { b.putLong(F_BATCH, it) }
            b.putInt(F_RECOVERY, rgRecovery.checkedRadioButtonId)
            chosenPaymentMethod()?.let { b.putString(F_METHOD, it) }
            b.putString(F_REF, etPaymentRef.text.toString())
            if (supplierGotSection.visibility == View.VISIBLE) b.putBoolean(F_SUPPLIER_MONEY, supplierMoney())
            b.putBoolean(F_QARZ, cbQarzeHasna.isChecked)
            b.putBoolean(F_PAID_NOW, cbPaidNow.isChecked)
            b.putBoolean(F_DETAILS, view.findViewById<View>(R.id.stepTwo).visibility == View.VISIBLE)
            b.putBoolean(F_DUE_TOUCHED, entryDueTouched)
            entryDue?.let { b.putLong(F_DUE, it) }
            if (sigRow.changed) {
                b.putBoolean(F_SIG_CHANGED, true)
                // No exists() here: the copy may still be waiting in the image line, and a stat is disk on main.
                if (sigRow.current != null) b.putString(F_SIG_FILE, sigFile.path)
            }
            b.putBoolean(F_TICK_RATE, cbUpdateRate.visibility == View.VISIBLE && cbUpdateRate.isChecked || pendingRateTick)
            b.putBoolean(F_TICK_ADD, cbAddProduct.visibility == View.VISIBLE && cbAddProduct.isChecked || pendingAddTick)
            // The opened form travels with it: put back after a rebuild, it still asks before throwing away
            // what was typed before the rebuild.
            formBaseline?.let { b.putBundle(F_BASELINE, it) }
            b
        }
        entryFormState = snapshot

        // A scan that comes back after the form is gone has nowhere to go.
        dialog.setOnDismissListener {
            if (entryFormState === snapshot) entryFormState = null
            // The signature's waiting copy goes with a closed form; a rebuilt screen reads it first (L024).
            if (!isChangingConfigurations) com.innovation313.roshankhata.ui.ImageFiles.LINE.run { com.innovation313.roshankhata.ui.ImageFiles.delete(sigFile) }
            onScanUsed = null
            onPaymentScanUsed = null
            // Closed by the owner (not with the screen, which lets go of it first in onDestroy): a photo
            // no entry took is a cancelled form's, and goes now rather than onto the next entry.
            if (entryDialog === dialog) {
                entryDialog = null
                BillPhoto.delete(pendingBillPhoto)
                pendingBillPhoto = null
                billPhotoKept = false
            }
        }

        btnSupplierBill.setOnClickListener {
            dialog.dismiss()
            startActivity(
                Intent(this, BillsActivity::class.java)
                    .putExtra(BillsActivity.EXTRA_NEW_BILL_SUPPLIER, partyName)
                    // Which of two suppliers of one name (22 Dec 2026, RK-003).
                    .putExtra(BillsActivity.EXTRA_NEW_BILL_SUPPLIER_ID, partyId)
            )
        }

        // ---- Header, SAVE, preview: who, which way, how much, live ----
        val color = { id: Int -> ContextCompat.getColor(this, id) }
        view.findViewById<View>(R.id.entryHeader).visibility = View.VISIBLE
        view.findViewById<View>(R.id.entryHeaderBand).visibility = View.VISIBLE
        val tvDirection = view.findViewById<TextView>(R.id.tvEntryDirection)
        val tvTitle = view.findViewById<TextView>(R.id.tvEntryTitle)
        val btnSave = view.findViewById<MaterialButton>(R.id.btnEntrySave)
        btnSave.visibility = View.VISIBLE
        tvDirection.setText(if (isGiven) R.string.i_gave else R.string.i_got)
        // I Gave: red pill, white text. I Got: white pill, green text, so it
        // still reads on the green header.
        tvDirection.backgroundTintList = android.content.res.ColorStateList.valueOf(
            color(if (isGiven) R.color.red_gave else R.color.white)
        )
        tvDirection.setTextColor(color(if (isGiven) R.color.white else R.color.brand_green))
        // Payment Radar, where credit is given (2 Nov 2026): the dot only — the reasons open on a tap.
        view.findViewById<TextView>(R.id.tvEntryRadar)?.let { tv ->
            val r = radarReading?.takeIf { isGiven && editing == null && partyIsCustomerAccount && com.innovation313.roshankhata.ui.RadarUi.on(this) }
            val mark = r?.let { com.innovation313.roshankhata.ui.RadarUi.mark(this, it) }
            tv.text = mark
            tv.visibility = if (mark == null) View.GONE else View.VISIBLE
            if (r != null) tv.setOnClickListener { com.innovation313.roshankhata.ui.RadarUi.explain(this, partyId, r, livePromise()) { refreshRadar(); tv.visibility = View.GONE } }
        }
        etAmount.setTextColor(color(if (isGiven) R.color.red_gave_text else R.color.brand_green_text))

        val preview = view.findViewById<View>(R.id.entryBalancePreview)
        // At larger text the balance after the entry stands over SAVE, in sight while the figure is typed (M4, 23 Dec 2026).
        val pinned = resources.configuration.fontScale >= com.innovation313.roshankhata.ui.TextFit.STACK_SCALE && isGiven
        val tvPreviewLine = view.findViewById<TextView>(if (pinned) R.id.tvPreviewPinned else R.id.tvPreviewLine)
        if (pinned) {
            tvPreviewLine.visibility = View.VISIBLE
            view.findViewById<View>(R.id.tvPreviewLine).visibility = View.GONE
        }
        if (isGiven) {
            preview.visibility = View.VISIBLE
            view.findViewById<TextView>(R.id.tvPreviewTitle).text =
                getString(R.string.entry_preview_title, Format.isolate(partyName))
        }

        // Payment due (13 Oct, owner's report): udhar written with no day to
        // pay gave Cash flow nothing to count on. The date is the customer's
        // promise for the balance as a whole — the same one Follow-up and
        // Cash flow already read — set right where the udhar is written.
        entryDue = livePromise()
        entryDueTouched = false
        // A day the owner chose on the form before the rebuild (R41) wins over the customer's saved one.
        if (restore != null && restore.getBoolean(F_DUE_TOUCHED)) {
            entryDueTouched = true
            entryDue = if (restore.containsKey(F_DUE)) restore.getLong(F_DUE) else null
        }
        val btnDue = view.findViewById<MaterialButton>(R.id.btnEntryDueDate)
        if (isGiven && partyIsCustomerAccount) {
            fun paintDue() {
                btnDue.text = entryDue?.let { getString(R.string.entry_due_set, Format.dateOnly(it)) }
                    ?: getString(R.string.entry_due_none)
            }
            paintDue()
            btnDue.visibility = View.VISIBLE
            btnDue.setOnClickListener {
                chooseDueDate(entryDue) { at ->
                    entryDue = at
                    entryDueTouched = true
                    paintDue()
                }
            }
        }

        // At larger text a long name took three lines and the amount's box was squeezed (24 Dec 2026): the name is shortened, never the amount.
        val titleName = if (resources.configuration.fontScale >= com.innovation313.roshankhata.ui.TextFit.STACK_SCALE && partyName.length > 16)
            partyName.take(15).trimEnd() + "…" else partyName
        onAmountChanged = {
            fitAmount(etAmount)
            val value = Calc.evalMoney(etAmount.text.toString())
            val valid = value != null
            val shown = value ?: 0.0
            tvTitle.text = getString(
                if (isGiven) R.string.entry_header_gave else R.string.entry_header_got,
                Format.isolate(titleName), Format.moneyLtr(shown)
            )
            btnSave.isEnabled = valid
            btnSave.alpha = if (valid) 1f else 0.45f
            if (isGiven) {
                // Positive balance = the customer owes the shop; money given
                // on udhar adds to it.
                // When editing, "before" is the balance WITHOUT this entry.
                val before = currentBalance - (editing?.entry?.let { if (it.isGiven) it.amount else -it.amount } ?: 0.0)
                tvPreviewLine.text = getString(
                    R.string.entry_preview_line,
                    com.innovation313.roshankhata.ui.BalanceWords.line(this, before),
                    // The one rule with the limit warning and the computer (EntryEffect): a cash sale paid now adds nothing.
                    com.innovation313.roshankhata.ui.BalanceWords.line(this, before + EntryEffect.onBalance(
                        shown, isGiven = true, paidNow = cbPaidNow.isChecked, rateType = if (cbPaidNow.isChecked) RateType.CASH else null))
                )
            }
        }
        onAmountChanged()

        // "Paid now" adds nothing to what he owes, so the balance after the entry is drawn again with its tick.
        cbPaidNow.setOnCheckedChangeListener { _, _ -> onAmountChanged() }
        btnSave.setOnClickListener { requestSave() }

        dialog.show()
        // The form's own Save stands for the dialog's: an AlertDialog always has the button, and with no words on it it is
        // never shown. FormGuard.onSaveWrite then does here what it does for every money form: one write at a time, the
        // form closed only once the entry is in the book, and left as it was, with "not saved", when it is not.
        requestSave = { dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)?.performClick() }
        com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(
            dialog,
            // A screen turned while the entry is being written does not open the form again over it.
            busy = { on -> entryFormState = if (on || !dialog.isShowing) null else snapshot },
            onFailed = { e ->
                if (dialog.isShowing) pendingBillPhoto = billPhotoInWrite else BillPhoto.delete(billPhotoInWrite)
                billPhotoInWrite = null
                com.innovation313.roshankhata.data.AppFailures.report(e)
            }
        ) { commit ->
            if (checking || !dialog.isShowing) return@onSaveWrite
            checking = true
            if (!trySave(commit)) stay()
        }
        dialog.also { dialog ->
                // Full width and height, not a card floating in the middle.
                // Set after show() because that is when the window exists.
                dialog.window?.apply {
                    setBackgroundDrawable(
                        android.graphics.drawable.ColorDrawable(color(R.color.page_bg))
                    )
                    setLayout(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    // The note field brings up the phone keyboard; SAVE is
                    // pinned at the bottom and must ride above it.
                    setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                }
                view.fillDialogHeight()

                val stepOne = view.findViewById<View>(R.id.stepOne)
                val stepTwo = view.findViewById<View>(R.id.stepTwo)
                val keypad = view.findViewById<View>(R.id.entryKeypad)
                // Sized to the screen, so the balance after the entry has room above it (3 Nov 2026 audit, M35).
                com.innovation313.roshankhata.ui.CalcPad.fitHeight(keypad)
                val more = view.findViewById<MaterialButton>(R.id.btnMoreDetails)

                // The chip shows whether details are open (green outline and
                // fill) and whether any were written (tick instead of plus).
                fun renderDetailsChip(open: Boolean) {
                    val filled = etNote.text.isNotBlank() || etItemName.text.isNotBlank()
                    val base = getString(R.string.entry_details_chip)
                    more.text = if (filled) "\u2713" + base.removePrefix("+") else base
                    more.strokeColor = android.content.res.ColorStateList.valueOf(
                        color(if (open || filled) R.color.brand_green_text else R.color.page_line)
                    )
                    more.backgroundTintList = android.content.res.ColorStateList.valueOf(
                        color(if (open) R.color.brand_green_soft else R.color.navy_surface)
                    )
                }

                fun show(next: View, gone: View, anim: Int) {
                    gone.visibility = View.GONE
                    next.visibility = View.VISIBLE
                    // Animations off on the phone: the step is simply there.
                    if (com.innovation313.roshankhata.ui.Motion.enabled(this@PartyDetailActivity)) next.startAnimation(
                        android.view.animation.AnimationUtils.loadAnimation(
                            this@PartyDetailActivity, anim
                        )
                    )
                }

                // Back on the first step and the header arrow threw the form away in silence, typed or not
                // (5 Nov 2026, the supplier bill's flaw) — a new entry and an entry being edited alike. The form is
                // held against how it opened (a new one's blanks and prefills, an edit's own entry; kept across a
                // rebuild, see F_BASELINE); a signature drawn, or a bill photo waiting for this new entry, counts too.
                // An untouched form still closes at once. Added before detailsBack: callbacks run newest first, so
                // Back with the details open still closes the details, as it always has.
                formBaseline = if (restore == null) snapshot() else restore.getBundle(F_BASELINE)
                val leave = com.innovation313.roshankhata.ui.FormGuard.guard(
                    activity = this@PartyDetailActivity,
                    dialog = dialog,
                    typed = {
                        // No baseline (a form saved by an older build) or a snapshot that cannot be read: ask.
                        val changed = formBaseline?.let { from ->
                            runCatching { entryFormChanged(snapshot(), from) }.getOrDefault(true)
                        } ?: true
                        changed || sigRow.changed || (editing == null && pendingBillPhoto != null)
                    }
                )

                // Back closes the details before it closes the form. A
                // callback, not onBackPressed/KEYCODE_BACK, so it also works
                // on Android 16+ (API 36 target).
                val detailsBack = object : OnBackPressedCallback(false) {
                    override fun handleOnBackPressed() {
                        more.performClick()
                    }
                }
                dialog.onBackPressedDispatcher.addCallback(detailsBack)

                fun openDetails() {
                    show(stepTwo, stepOne, R.anim.slide_in_right)
                    keypad.visibility = View.GONE
                    detailsBack.isEnabled = true
                    renderDetailsChip(open = true)
                }

                fun closeDetails() {
                    show(stepOne, stepTwo, R.anim.slide_in_left)
                    keypad.visibility = View.VISIBLE
                    detailsBack.isEnabled = false
                    renderDetailsChip(open = false)
                    (getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
                        as android.view.inputmethod.InputMethodManager)
                        .hideSoftInputFromWindow(etAmount.windowToken, 0)
                }

                // The same chip both ways.
                more.setOnClickListener {
                    if (stepTwo.visibility == View.VISIBLE) closeDetails() else openDetails()
                }
                // Editing opens on the items — that is what it is for. A restored form opens where it was.
                if (restore?.getBoolean(F_DETAILS) ?: (editing != null)) openDetails()

                // With the details open the keypad is hidden and the system
                // keyboard is suppressed on this field, so a tap on the amount
                // would otherwise do nothing. Focus as well as click: coming
                // from the note field, the first tap only moves focus.
                etAmount.setOnFocusChangeListener { _, hasFocus ->
                    if (hasFocus && stepTwo.visibility == View.VISIBLE) closeDetails()
                    else if (hasFocus) keypad.visibility = View.VISIBLE
                }
                // The payment's reference (a transaction id, a cheque number) is text: the phone's keyboard, with the
                // calculator pad out of the way while it is in use (8 Nov 2026: the pad stayed up beside the keyboard
                // and its keys write into the amount). The pad returns with the amount box.
                etPaymentRef.setOnFocusChangeListener { _, hasFocus ->
                    if (hasFocus) keypad.visibility = View.GONE
                    else if (stepTwo.visibility != View.VISIBLE) keypad.visibility = View.VISIBLE
                }
                etAmount.setOnClickListener {
                    if (stepTwo.visibility == View.VISIBLE) closeDetails()
                    etAmount.requestFocus()
                    (getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
                        as android.view.inputmethod.InputMethodManager)
                        .hideSoftInputFromWindow(etAmount.windowToken, 0)
                }

                // Header arrow: same as the system Back (on the first step, the same question when typed).
                view.findViewById<View>(R.id.btnEntryBack).setOnClickListener {
                    if (stepTwo.visibility == View.VISIBLE) closeDetails() else leave()
                }
            }
    }

    /**
     * "Moved to Recycle Bin · Undo" (2 Oct). The bin was always the way back;
     * this puts it one tap away for the few seconds a slip is noticed in.
     */
    private fun offerUndo(entryIds: List<Long>) {
        if (entryIds.isEmpty() || isFinishing || isDestroyed) return
        com.google.android.material.snackbar.Snackbar
            .make(findViewById(android.R.id.content), R.string.moved_to_bin, 6000)
            .setAction(R.string.undo) {
                // As the bin brings one back, with its row in Who did what (R2a-17, BC-3112): it said deleted, and the entry stood in the book.
                AppScope.launch { dao.undoEntryDelete(entryIds) }
            }
            .show()
    }

    override fun onResume() {
        super.onResume()
        // An entry binned on its own screen: offer the undo here, where we land.
        com.innovation313.roshankhata.ui.UndoDelete.take(partyId)?.let { offerUndo(it.entryIds) }
        askReminderPending()
        // Kitab ki Muhar: which rows a seal covers, two cheap reads, no per-row query.
        lifecycleScope.launch {
            val cover = withContext(Dispatchers.IO) {
                runCatching { com.innovation313.roshankhata.data.SealCover.read(dao) }.getOrNull()
            }
            if (!isFinishing && !isDestroyed && ::adapter.isInitialized) adapter.sealCover = cover
        }
    }

    /** A reminder handed to WhatsApp or the SMS app and not yet confirmed: Android cannot say it was sent (8 Nov 2026). */
    private var reminderPending: com.innovation313.roshankhata.ui.ReminderConfirm.Pending? = null
    private var reminderAsking: android.app.Dialog? = null

    /** On the way back the owner is asked once; only "Sent" counts the reminder (ladder step, day's mark). */
    private fun askReminderPending() {
        val p = reminderPending ?: return
        if (reminderAsking?.isShowing == true || isFinishing || isDestroyed) return
        reminderAsking = com.innovation313.roshankhata.ui.ReminderConfirm.ask(
            this, p,
            onSent = {
                reminderPending = null; reminderAsking = null
                com.innovation313.roshankhata.data.ReminderLog.record(this, p.partyId)
                if (p.step > 0) com.innovation313.roshankhata.data.ReminderLadder.record(this, p.partyId, p.balance, sent = p.step)
                com.innovation313.roshankhata.data.SendLog.record(this, p.partyId, com.innovation313.roshankhata.data.SentKind.REMINDER)
            },
            onNotSent = {
                reminderPending = null; reminderAsking = null
                // WhatsApp's "Not sent": the same words by SMS, asked about on the way back in the same way.
                if (!p.viaSms) {
                    val plain = Reminder.plainText(p.message)
                    Reminder.sendViaSms(this, p.phone, plain, opened = { reminderPending = p.copy(message = plain, viaSms = true) })
                }
            },
            onClosed = { reminderPending = null; reminderAsking = null }
        )
    }

    /** Deleting an entry is reversible — it moves to the Recycle Bin. */
    private fun confirmDeleteEntry(entry: LedgerEntry) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { confirmDeleteEntry(entry) }) return
        com.innovation313.roshankhata.ui.LinkedEntry.check(this, dao, entry.id) { confirmDeleteEntryNow(entry) }
    }

    private fun confirmDeleteEntryNow(entry: LedgerEntry) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_entry_title)
            .setMessage(R.string.delete_entry_confirm)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    // Half of a cash sale: ask about the other half first.
                    val pair = entry.pairedEntryId?.let { dao.getEntry(it) }?.takeIf { !it.isDeleted }
                    // Backed out of: nothing is deleted (R2a-16, BC-3112). It deleted this half, and he owed the 600 he had paid.
                    val alsoPair = if (pair == null) false else askDeletePair(pair.entryNumber) ?: return@launch
                    // One transaction, the pair and the audit rows with it (3 Nov 2026 audit, M13).
                    if (AppScope.written { dao.deleteEntryAudited(entry.id, entry.amount, pair?.id?.takeIf { alsoPair }) })
                        offerUndo(listOfNotNull(entry.id, pair?.id?.takeIf { alsoPair }))
                }
            }
            .show()
    }

    /**
     * [before] (one half of a cash sale) was saved at [now]: when its other half still has the old amount, ask whether
     * it changes too (3 Nov 2026 audit, M13: a sale of 600 edited to 800 kept its "I got" of 600 and the customer owed
     * 200 he may have paid). Asked once the edit is written; "Only this one" leaves the other half as it is.
     */
    private fun askPairFollows(before: LedgerEntry, now: Double) {
        lifecycleScope.launch {
            val pair = runCatching { dao.pairToFollow(before, before.amount) }.getOrNull() ?: return@launch
            if (isFinishing || isDestroyed) return@launch
            MaterialAlertDialogBuilder(this@PartyDetailActivity)
                .setTitle(R.string.edit_pair_title)
                .setMessage(getString(R.string.edit_pair_message, pair.entryNumber, Format.moneyLtr(before.amount), Format.moneyLtr(now)))
                .setPositiveButton(R.string.edit_pair_both) { _, _ ->
                    AppScope.launch { dao.setPairAmount(pair.id, before.id, now) }
                }
                .setNegativeButton(R.string.delete_pair_one, null)
                .show()
        }
    }

    /** Delete the other half of a cash sale too? Suspends until answered; true = both, null = he went back. */
    private suspend fun askDeletePair(pairNumber: String): Boolean? =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_pair_title)
                .setMessage(getString(R.string.delete_pair_message, pairNumber))
                .setPositiveButton(R.string.delete_pair_both) { _, _ -> if (cont.isActive) cont.resume(true) }
                .setNegativeButton(R.string.delete_pair_one) { _, _ -> if (cont.isActive) cont.resume(false) }
                .setOnCancelListener { if (cont.isActive) cont.resume(null) }
                .show()
        }

    // ---------- Select-and-delete, several entries at once ----------

    private fun enterSelectionMode() {
        selectionMode = true
        selectionBack.isEnabled = true
        selectedEntryIds.clear()
        buttonBar.visibility = View.GONE
        selectionBar.visibility = View.VISIBLE
        // The top is the selection bar now: no call, WhatsApp, SMS or statement beside it (8 Nov 2026).
        selectionHeader.visibility = View.VISIBLE
        reminderBar.visibility = View.GONE
        adapter.setSelectionState(true, selectedEntryIds)
        refreshSelectionUi()
    }

    private fun exitSelectionMode() {
        selectionMode = false
        selectionBack.isEnabled = false
        selectedEntryIds.clear()
        buttonBar.visibility = View.VISIBLE
        selectionBar.visibility = View.GONE
        selectionHeader.visibility = View.GONE
        reminderBar.visibility = View.VISIBLE
        adapter.setSelectionState(false, emptySet())
    }

    private fun toggleEntrySelection(entryId: Long) {
        if (!selectedEntryIds.remove(entryId)) selectedEntryIds.add(entryId)
        refreshSelectionUi()
    }

    /** Keeps Select All and the Delete button's count in step with what is actually picked. */
    private fun refreshSelectionUi() {
        // The rows repaint from this very set: the adapter was told of a tick only in toggleEntrySelection, so
        // Select all ticked the set and left every row's box as it was (the owner's photo, 8 Nov 2026).
        adapter.setSelectionState(true, selectedEntryIds)

        val shown = currentRows.map { it.entry.id }
        btnSelectAllEntries.setText(
            if (shown.isNotEmpty() && selectedEntryIds.containsAll(shown)) R.string.clear_all else R.string.select_all
        )

        val n = selectedEntryIds.size
        tvSelectionCount.text = if (n == 0) getString(R.string.select_entries_to_delete)
            else Digits.quantity(resources, R.plurals.n_selected, n, n)
        btnDeleteSelected.isEnabled = n > 0
        btnDeleteSelected.text = if (n == 0) getString(R.string.move_to_bin)
            else Digits.string(resources, R.string.move_selected_to_bin, n)
    }

    /**
     * Named with the count, not asked generically — "Delete 4 selected
     * entries?" is a different sentence from "delete these?", and the
     * number is what lets someone catch a wrong selection before it is
     * gone. Still reversible: the same soft delete a single entry gets, so
     * every one of them lands in the Recycle Bin and can be restored.
     */
    private fun confirmDeleteSelectedEntries() {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { confirmDeleteSelectedEntries() }) return
        val ids = selectedEntryIds.toList()
        if (ids.isEmpty()) return

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.move_to_bin_title)
            .setMessage(Digits.quantity(resources,
                R.plurals.move_selected_confirm, ids.size, ids.size
            ))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.move_to_bin) { _, _ ->
                lifecycleScope.launch {
                    // Entries a bill, plan, cheque, counter sale or return wrote are left, and said (22 Oct 2026, the review).
                    var left = 0
                    // Not written (told already): the choice stays, to try again (BC-3100).
                    if (!AppScope.written { left = dao.softDeleteOwnEntries(ids) }) return@launch
                    exitSelectionMode()
                    if (left > 0) {
                        MaterialAlertDialogBuilder(this@PartyDetailActivity)
                            .setTitle(R.string.entry_linked_title)
                            .setMessage(Digits.string(resources, R.string.entries_linked_kept, left))
                            .setPositiveButton(R.string.ok, null)
                            .show()
                    } else {
                        Toast.makeText(this@PartyDetailActivity, R.string.moved_to_bin, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    /**
     * Shows the message before it goes anywhere. The owner can edit every word,
     * then hands it off to WhatsApp or SMS and presses send themselves.
     * Roshan Khata never sends anything on its own.
     */
    /**
     * Copy a short, ready-to-send line about this balance to the clipboard —
     * the owner can paste it straight into WhatsApp. Tapping the balance is the
     * quick path when they don't want the full reminder dialog.
     */
    private fun copyBalance() {
        val line = when {
            // The half-paisa line (3 Nov 2026 audit, M05): a settled account copied as "Ali owes Rs 0.00".
            Money.isPositive(currentBalance) -> getString(R.string.copy_balance_owed, Format.isolate(partyName), Format.moneyLtr(currentBalance))
            Money.isNegative(currentBalance) -> getString(R.string.copy_balance_i_owe, Format.isolate(partyName), Format.moneyLtr(-currentBalance))
            else -> getString(R.string.copy_balance_settled, Format.isolate(partyName), Format.moneyLtr(0.0))
        }
        val clip = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        // Marked sensitive (21 Oct 2026): Android 13+ then hides the customer's balance from the
        // copy preview and the keyboard's clipboard suggestions.
        clip.setPrimaryClip(android.content.ClipData.newPlainText("balance", line).apply {
            description.extras = android.os.PersistableBundle().apply {
                putBoolean(if (android.os.Build.VERSION.SDK_INT >= 33) android.content.ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE", true)
            }
        })
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    private fun showReminderPreview(viaWhatsApp: Boolean) {
        // Nothing outstanding means nothing a person could hand over. A
        // fraction of a paisa left by the arithmetic is not a debt to remind
        // anyone about.
        if (Money.isZero(currentBalance)) {
            Toast.makeText(this, R.string.nothing_outstanding, Toast.LENGTH_SHORT).show()
            return
        }

        if (partyPhone.isNullOrBlank()) {
            // 8 Nov 2026 review (L65): a toast left the owner nowhere to type the number; now it offers the edit form.
            MaterialAlertDialogBuilder(this)
                .setMessage(R.string.no_phone_number)
                .setPositiveButton(R.string.edit_party) { _, _ -> showEditPartyDialog() }
                .setNegativeButton(R.string.close, null)
                .show()
            return
        }

        // The date they agreed to pay on, if there is one. Read before the
        // dialog is built so the message the owner reads is the message that
        // gets sent — a date arriving late would change the text underneath them.
        lifecycleScope.launch {
            // With the sale being chased (ReminderText.facts, 29 Oct 2026), read before the words are made.
            val facts = withContext(Dispatchers.IO) {
                runCatching { com.innovation313.roshankhata.data.ReminderText.facts(dao, partyId) }
                    .getOrDefault(com.innovation313.roshankhata.data.ReminderText.Facts(null, null))
            }
            showReminderDialog(viaWhatsApp, facts)
        }
    }

    private fun showReminderDialog(viaWhatsApp: Boolean, facts: com.innovation313.roshankhata.data.ReminderText.Facts) {
        val view = layoutInflater.inflate(R.layout.dialog_reminder_preview, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        val etMessage: EditText = view.findViewById(R.id.etMessage)
        // The ladder (6 Oct): the app picks the next step, the owner can change it.
        val ladder = com.innovation313.roshankhata.data.ReminderLadder
        val state = ladder.state(this, partyId)
        // The step on the chip the owner left chosen: the one the ladder remembers as sent (3 Nov 2026 audit, M33).
        var chosenStep = ladder.GENTLE
        fun fill(step: Int) {
            chosenStep = step
            etMessage.setText(
                Reminder.buildMessage(
                    context = this,
                    partyName = partyName,
                    balance = currentBalance,
                    businessName = BusinessProfile.businessName(this),
                    promisedDate = facts.promisedDate,
                    // The preview must be what actually gets sent: SMS shows no
                    // bold, so the owner should not be reading asterisks here
                    // and wondering what the customer will see.
                    forSms = !viaWhatsApp,
                    step = step,
                    firstSentAt = state?.firstAt,
                    reference = facts.reference
                )
            )
            etMessage.setSelection(etMessage.text?.length ?: 0)
        }
        if (com.innovation313.roshankhata.data.Money.isPositive(currentBalance)) {
            val group = com.google.android.material.chip.ChipGroup(this).apply {
                isSingleSelection = true
                isSelectionRequired = true
            }
            val labels = listOf(R.string.reminder_step_gentle, R.string.reminder_step_plain, R.string.reminder_step_serious)
            val suggested = ladder.step(state, currentBalance, System.currentTimeMillis())
            labels.forEachIndexed { i, label ->
                val chip = layoutInflater.inflate(R.layout.item_rate_list_chip, group, false) as com.google.android.material.chip.Chip
                chip.id = View.generateViewId()
                chip.text = getString(label)
                chip.tag = i + 1
                chip.isChecked = i + 1 == suggested
                group.addView(chip)
            }
            group.setOnCheckedStateChangeListener { g, ids ->
                val c = ids.firstOrNull()?.let { g.findViewById<com.google.android.material.chip.Chip>(it) } ?: return@setOnCheckedStateChangeListener
                fill(c.tag as Int)
            }
            (view as android.view.ViewGroup).addView(group, 0)
            fill(suggested)
        } else {
            fill(ladder.GENTLE)
        }

        // Park the cursor past the last character. setText leaves it at
        // position 0 — sitting inside the amount, where one accidental key
        // turns "Rs 200" into a figure the customer was never owed.
        etMessage.setSelection(etMessage.text?.length ?: 0)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.send_reminder)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(
                if (viaWhatsApp) R.string.open_whatsapp else R.string.open_sms
            ) { _, _ ->
                val message = etMessage.text.toString()
                // Handing the words to WhatsApp or the SMS app counts nothing (8 Nov 2026, the owner's phone test):
                // Android cannot say it was sent. The reminder waits as pending and the owner is asked on the way
                // back (onResume); only "Sent" records the ladder's step and the day's mark.
                val step = if (com.innovation313.roshankhata.data.Money.isPositive(currentBalance)) chosenStep else 0
                val waiting = com.innovation313.roshankhata.ui.ReminderConfirm.Pending(
                    partyId, partyName, currentBalance, partyPhone, message, step, !viaWhatsApp
                )
                if (viaWhatsApp) {
                    Reminder.sendViaWhatsApp(this, partyPhone, message, opened = { reminderPending = waiting })
                } else {
                    Reminder.sendViaSms(this, partyPhone, message, opened = { reminderPending = waiting })
                }
            }
            .show().also {
                // Full screen (10 Nov 2026, the owner's photo): a floating card left the message two lines tall
                // once the keyboard came up; now the box takes all the room above the keyboard.
                com.innovation313.roshankhata.ui.CalcPad.fullScreen(it, view)
                com.innovation313.roshankhata.ui.KeyboardFollow.dialog(it)
                // The box is the dialog's only focusable view, so Android gave it the focus at once and drew the
                // cursor's round handle in the middle of the message with nobody having touched it (8 Nov 2026,
                // the owner's photo). The form itself holds the focus until a tap; the cursor is already at the end.
                com.innovation313.roshankhata.ui.QuietFocus.park(view)
            }
    }

    /**
     * Builds the statement and hands it to whichever app the owner picks —
     * WhatsApp, email, the printer. The PDF lives in cache and is shared under
     * a temporary grant, so no other app can reach into our storage.
     */
    private fun exportStatement() {
        if (allRows.isEmpty()) {
            Toast.makeText(this, R.string.no_entries_to_export, Toast.LENGTH_SHORT).show()
            return
        }

        // Its pages as they are made, when making takes longer than a moment (3 Nov 2026, the owner's mockup;
        // a "Preparing statement…" toast said nothing of a long account).
        val making = com.innovation313.roshankhata.ui.PdfMaking.start(this)

        lifecycleScope.launch {
            // Rendering a long ledger is real work — keep it off the main thread.
            val file = withContext(Dispatchers.IO) {
                PdfExport.buildStatement(
                    context = this@PartyDetailActivity,
                    onPage = { done, all -> making.page(done, all) },
                    partyName = partyName,
                    partyPhone = partyPhone,
                    // Always the full ledger, in the ledger's own order —
                    // never the filtered view. A statement that silently drops
                    // rows because a search box was open would be a false
                    // document, and it goes to a customer.
                    rows = allRows.map {
                        PdfExport.StatementRow(it.entry, it.runningBalance, it.items)
                    },
                    // What the account stood at before the earliest row
                    // printed here: that row's own running balance with its entry
                    // undone, so exactly zero on a statement that starts at the
                    // beginning of the ledger. The earliest is the LAST of allRows
                    // (the book's order, newest first), never the smallest time:
                    // two old bills of one day share 00:00, and the later of them
                    // gave an opening balance nobody had (22 Dec 2026).
                    openingBalance = allRows.lastOrNull()?.let { r ->
                        r.runningBalance - if (r.entry.isGiven) r.entry.amount else -r.entry.amount
                    } ?: 0.0,
                    closingBalance = currentBalance,
                    isCustomer = partyIsCustomerAccount,
                    // The promised day, said under what is owed (2 Nov 2026).
                    payBy = harvestPromise,
                    // Father's name and village under his name, as on this screen.
                    partyIdentity = PdfExport.identityOf(this@PartyDetailActivity, dao.getParty(partyId)),
                    businessName = BusinessProfile.businessName(this@PartyDetailActivity),
                    paymentQr = BusinessProfile.loadQr(this@PartyDetailActivity),
                    // Only if the owner has turned it on. Off by default.
                    partyPhoto = if (BusinessProfile.photoOnStatement(this@PartyDetailActivity)) {
                        PartyPhoto.load(this@PartyDetailActivity, partyId)
                    } else {
                        null
                    }
                )
            }

            if (file == null) {
                making.failed()
                Toast.makeText(
                    this@PartyDetailActivity,
                    R.string.statement_failed,
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }

            // The same open-first hand-over every other PDF in the app uses:
            // a viewer first, sharing one deliberate tap later. This used to
            // jump straight to the share sheet, so the owner was choosing
            // where to send a document they had never seen open.
            // With a word on what the profile still lacks (the way to pay, the shop's phone or
            // address), since the sheet prints only what is filled in.
            making.done {
                com.innovation313.roshankhata.ui.PdfShare.presentStatement(
                    this@PartyDetailActivity,
                    file,
                    isCustomer = partyIsCustomerAccount,
                    closingBalance = currentBalance,
                    remake = { exportStatement() },
                    sentParty = partyId
                )
            }
        }
    }

    /**
     * Filter and sort the rows for display. The running balance carried by each
     * row was fixed when it was computed chronologically — it is never
     * recalculated here, so it stays truthful no matter how the list is
     * arranged or narrowed.
     *
     * The filtering and sorting run off the main thread (2 Dec 2026, the ANR
     * audit's M3: 0.1-0.5 s a key on a 5,000-line customer); the main thread
     * takes the search box, the days and the order as they stand now and only
     * shows the answer. A newer search, day range or order cancels the one in
     * flight, and its answer never lands on top of the newer one ([entryRender]).
     */
    private fun renderEntries() {
        val query = etSearchEntries.text.toString().trim().lowercase()
        val rows = allRows
        // "This month" is worked out again at each read (H3-05): kept as chosen, it ended at that very moment and an entry
        // written a minute later was not in it.
        val range = entryDateRange.current()
        val sort = entrySortMode
        entryRender.show(compute = { arrangeEntries(rows, query, range, sort) }) { sorted -> showEntries(rows, sorted) }
    }

    /** [renderEntries]' work, on Dispatchers.Default: reads only its arguments, touches nothing of the screen. */
    private fun arrangeEntries(
        rows: List<EntryRow>,
        query: String,
        range: DateRangeFilter.Range,
        sort: EntrySort
    ): List<EntryRow> {
        // Days first, then the search box. Narrowing to a date and then
        // searching within it is how the question is usually asked: "what did
        // he take on the 21st".
        val inRange = if (range == DateRangeFilter.Range.ALL) {
            rows
        } else {
            rows.filter { range.contains(it.entry.timestamp) }
        }

        val filtered = if (query.isEmpty()) {
            inRange
        } else {
            inRange.filter { row ->
                val e = row.entry
                // Every line's goods are searchable, not just the first —
                // "urea" must find the visit where urea was the third item.
                // One rule with the computer (EntrySearch, H5-06): an amount is found however it is typed.
                val goods = row.items.flatMap { listOfNotNull(it.itemName, it.unit, it.unit?.let { u -> UnitWords.label(u) }) }
                    .joinToString(" ").takeIf { it.isNotBlank() }
                com.innovation313.roshankhata.data.EntrySearch.matches(e, goods, query)
            }
        }

        return when (sort) {
            EntrySort.NEWEST -> filtered.sortedByDescending { it.entry.timestamp }
            // Two of one moment by when they were written, as the balance beside them runs (R2a-20, BC-3112).
            EntrySort.OLDEST -> filtered.asReversed().sortedBy { it.entry.timestamp }
            EntrySort.AMOUNT_HIGH -> filtered.sortedByDescending { it.entry.amount }
            EntrySort.AMOUNT_LOW -> filtered.sortedBy { it.entry.amount }
        }
    }

    /** [renderEntries]' answer on the main thread: [sorted] out of [rows], the book as it was when asked. */
    private fun showEntries(rows: List<EntryRow>, sorted: List<EntryRow>) {
        if (isFinishing || isDestroyed) return
        currentRows = sorted
        adapter.submit(sorted)
        // What is chosen is only what is shown (a narrowed list, or an entry gone meanwhile, drops out), so the
        // count in "Move n to bin" is the number of rows the owner can see ticked.
        // Only once the whole ledger is here: the first page alone would drop a restored tick on an older entry.
        if (selectionMode && ledgerWhole && selectedEntryIds.retainAll(sorted.map { it.entry.id }.toSet())) refreshSelectionUi()

        tvNoEntries.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE
        tvNoEntries.setText(
            if (rows.isEmpty()) R.string.party_entries_hint
            // Nothing was searched for: it is the days that left the list empty.
            else if (etSearchEntries.text.isBlank()) R.string.filter_nothing_found
            else R.string.no_matching_entries
        )
    }

    private fun showEntrySortDialog() {
        val options = arrayOf(
            getString(R.string.sort_newest),
            getString(R.string.sort_oldest),
            getString(R.string.sort_amount_high),
            getString(R.string.sort_amount_low)
        )

        // The chooser sheet (10 Oct); same order as EntrySort.
        val hints = intArrayOf(
            R.string.sort_newest_hint, R.string.sort_oldest_hint,
            R.string.sort_amount_high_hint, R.string.sort_amount_low_hint
        )
        val choices = options.mapIndexed { i, label ->
            if (i < 2) ChoiceSheet.Option(label, getString(hints[i]), icon = R.drawable.ic_calendar,
                iconTint = R.color.tile_insights_fg, tile = R.color.tile_insights_bg)
            else ChoiceSheet.Option(label, getString(hints[i]), icon = R.drawable.ic_sort_arrows,
                iconTint = R.color.brand_green_text, tile = R.color.tile_khata_bg)
        }
        ChoiceSheet.show(this, getString(R.string.sort_by), choices, entrySortMode.ordinal) { which ->
            entrySortMode = EntrySort.values()[which]
            renderEntries()
        }
    }

    /**
     * The avatar tap means "show me this" now, not "change it" — that moved
     * to the small camera badge so a look at the photo can never turn into
     * an accidental removal. A 56dp circle only proves a photo exists; it is
     * not big enough to actually recognise anyone by.
     */
    private fun viewPhotoFullSize() {
        // A photo already in memory (the avatar shows it) opens at once; a cold one is read off the main
        // thread (24 Nov 2026, ANR audit BC-246), and a screen that is gone cancels the scope.
        val warm = PartyPhoto.cached(partyId)
        if (warm != null) { showPhotoViewer(warm); return }
        lifecycleScope.launch {
            val photo = withContext(Dispatchers.IO) { PartyPhoto.load(this@PartyDetailActivity, partyId) }
                ?: return@launch
            if (isFinishing || isDestroyed) return@launch
            showPhotoViewer(photo)
        }
    }

    private fun showPhotoViewer(photo: android.graphics.Bitmap) {
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.setContentView(R.layout.dialog_photo_viewer)
        dialog.findViewById<ImageView>(R.id.ivFullPhoto).setImageBitmap(photo)
        val close = View.OnClickListener { dialog.dismiss() }
        dialog.findViewById<View>(R.id.ivFullPhoto).setOnClickListener(close)
        dialog.findViewById<View>(R.id.btnClosePhotoViewer).setOnClickListener(close)
        dialog.show()
    }

    /**
     * Put the avatar on screen without making the screen wait for it.
     *
     * The decode used to happen right here, on the main thread, while the
     * ledger was still being built — a file read and a JPEG decode standing
     * between the tap and the first frame. (The same mistake was found and
     * fixed on the Profile screen in f18dc78; this call site was missed.)
     *
     * Warm cache or a customer already known to have no photo is answered on
     * this frame, so nothing flickers in the common case. Only a genuinely
     * cold photo costs a read, and that read now happens on the IO thread
     * with the initials showing meanwhile.
     */
    private fun refreshAvatar() {
        PartyPhoto.cached(partyId)?.let { showAvatar(it); return }
        if (PartyPhoto.knownAbsent(partyId)) { showAvatar(null); return }

        showAvatar(null)
        lifecycleScope.launch {
            val photo = withContext(Dispatchers.IO) {
                PartyPhoto.load(this@PartyDetailActivity, partyId)
            }
            // The owner can remove the photo while this is in flight; only
            // paint what is still true.
            if (photo != null && PartyPhoto.cached(partyId) != null) showAvatar(photo)
        }
    }

    private fun showAvatar(photo: android.graphics.Bitmap?) {
        if (photo != null) {
            ivAvatar.setImageBitmap(photo)
            ivAvatar.clipToOutline = true
            ivAvatar.background = ContextCompat.getDrawable(this, R.drawable.bg_avatar_circle)
            ivAvatar.visibility = View.VISIBLE
            tvInitials.visibility = View.GONE
        } else {
            ivAvatar.visibility = View.GONE
            tvInitials.visibility = View.VISIBLE
            tvInitials.text = initialsOf(partyName)
            // The same hue the list gave this name, so the customer is
            // recognisably the same disc on both screens (7 Oct).
            com.innovation313.roshankhata.ui.AvatarHue.paint(tvInitials, partyName)
        }
    }

    private fun initialsOf(name: String): String = Format.initials(name)

    /**
     * The photo is optional in every sense: it can be set, changed, or taken
     * away at any time, and nothing in the app depends on it existing.
     */
    private fun showPhotoOptions() {
        val hasPhoto = PartyPhoto.exists(this, partyId)
        showPhotoChooser(
            titleRes = R.string.party_photo,
            noteRes = R.string.photo_privacy_note,
            target = PhotoTarget.PARTY,
            onPick = {
                pickPhoto.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemove = if (!hasPhoto) null else {
                {
                    // The file's delete on AppScope, off the main thread (2 Dec 2026, BC-627): it finishes if the screen
                    // goes; the face is redrawn and "removed" said after it, only while the screen is there.
                    val app = applicationContext
                    lifecycleScope.launch {
                        AppScope.async { PartyPhoto.remove(app, partyId) }.await()
                        refreshAvatar()
                        Toast.makeText(this@PartyDetailActivity, R.string.photo_removed, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    /**
     * Where a photo comes from — the camera, or one already on the phone.
     *
     * Built from a layout rather than setItems(), because this dialog also
     * carries the privacy note and an AlertDialog will not show both: give it
     * a message and a list and it keeps the message and quietly drops the
     * list. That is what used to happen here. The note appeared, the choices
     * did not, and a photo could not be added at all.
     */
    private fun showPhotoChooser(
        titleRes: Int,
        noteRes: Int?,
        target: PhotoTarget,
        onPick: () -> Unit,
        onRemove: (() -> Unit)?
    ) {
        // The app's own sheet of cards (10 Nov 2026, the owner: the plain dialog with spaced-out words looked
        // unfinished), the same one a bill's scan already uses: camera, phone's pictures, and remove in red.
        val sheet = com.innovation313.roshankhata.ui.ChoiceSheet
        val options = buildList {
            add(sheet.camera(getString(R.string.photo_from_camera)))
            add(sheet.photo(getString(R.string.photo_from_gallery)))
            if (onRemove != null) add(sheet.delete(getString(R.string.remove_photo)))
        }
        sheet.show(
            this,
            title = getString(titleRes),
            options = options,
            message = noteRes?.let { getString(it) }
        ) { which ->
            when (which) {
                0 -> launchCamera(target)
                1 -> onPick()
                else -> onRemove?.invoke()
            }
        }
    }

    /**
     * Open the camera for [target].
     *
     * The camera app writes straight into a file of ours through the
     * FileProvider; it cannot reach into private storage on its own. Nothing
     * is remembered beyond the path and what it was for, and both are given up
     * as soon as the picture comes back.
     */
    private fun launchCamera(target: PhotoTarget) {
        val file = try {
            val dir = java.io.File(cacheDir, "camera").apply { mkdirs() }
            java.io.File(dir, "capture_${System.currentTimeMillis()}.jpg")
        } catch (e: Exception) {
            null
        }

        val uri = file?.let {
            try {
                androidx.core.content.FileProvider.getUriForFile(
                    this, "$packageName.fileprovider", it
                )
            } catch (e: Exception) {
                null
            }
        }

        if (uri == null) {
            Toast.makeText(this, R.string.photo_save_failed, Toast.LENGTH_LONG).show()
            return
        }

        cameraPath = file.absolutePath
        cameraTarget = target
        try {
            takePhoto.launch(uri)
        } catch (e: android.content.ActivityNotFoundException) {
            // No camera app on the phone. Say so, rather than leaving a row
            // that does nothing when tapped.
            cameraPath = null
            cameraTarget = null
            file.delete()
            Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Keep a customer's photo. [temp] is the camera's working file when the
     * photo was just taken, and null when it came from the phone's gallery,
     * which is the owner's and not ours to delete.
     */
    private fun savePhoto(uri: Uri, temp: java.io.File? = null) {
        lifecycleScope.launch {
            val path = withContext(Dispatchers.IO) {
                PartyPhoto.save(this@PartyDetailActivity, partyId, uri)
            }
            temp?.delete()

            if (path == null) {
                Toast.makeText(
                    this@PartyDetailActivity,
                    R.string.photo_save_failed,
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }

            // Keep the DB in step with what is actually on disk, so a future
            // export or backup knows the photo exists.
            //
            // AppScope: the photo file is ALREADY written by this point. If
            // this pointer never lands, the file sits on disk with nothing
            // referring to it and the owner's photo simply does not appear —
            // the one case here where cancelling loses something that cannot
            // be recovered by repeating the action, since the camera moment
            // has passed.
            if (!AppScope.written { dao.setPartyPhotoPath(partyId, path) } || isFinishing || isDestroyed) return@launch

            refreshAvatar()
            Toast.makeText(this@PartyDetailActivity, R.string.photo_saved, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Which batch this sale came out of, or none — offered as a real option
     * every time, not forced. Most sales in a small shop are sold out of
     * whichever carton happens to be open, and the exact batch is simply not
     * always known; asking is right, requiring an answer is not.
     */
    private fun showBatchPicker(options: List<BatchOption>, onPicked: (BatchOption?) -> Unit) {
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

    /**
     * Ask about a repeat before writing it, then run the credit-limit check.
     *
     * The owner found two identical entries a minute apart — the same customer,
     * the same Rs 200, the same direction. That is what a double-tap looks
     * like, or a "did that save?" written twice, and in a ledger it is
     * indistinguishable afterwards from two real sales. Only the person holding
     * the phone can tell, and only in the moment.
     *
     * So it asks rather than blocks, and it shows the TIME of the earlier one,
     * because that is the fact that settles it: a minute ago is a mis-tap, this
     * morning is a second sale. A guard that decided this on its own would
     * eventually delete a real entry.
     *
     * Same DAY, as the owner asked, not the same hour. A shop can sell the same
     * customer the same amount twice in a day; the question is cheap to ask
     * once and the answer is his.
     *
     * Asked over the open form (22 Dec 2026): [stay] when the owner turns back, [go] when the entry is to be written.
     */
    private suspend fun checkTwinThenSave(entry: LedgerEntry, paidNow: Boolean, stay: () -> Unit, go: () -> Unit) {
            val day = java.util.Calendar.getInstance().apply {
                timeInMillis = entry.timestamp
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val start = day.timeInMillis
            // The calendar day, not 24 hours (25 Nov 2026, BC-299): a day the clocks move is 23 or 25 hours long.
            val end = com.innovation313.roshankhata.data.DaySpans.calendarDay(entry.timestamp).second - 1

            val twin = withContext(Dispatchers.IO) {
                dao.sameDayTwin(entry.partyId, entry.amount, entry.isGiven, start, end)
            }

            if (twin == null) {
                afterTwinCheck(entry, paidNow, stay, go)
                return
            }

            MaterialAlertDialogBuilder(this@PartyDetailActivity)
                .setTitle(R.string.twin_entry_title)
                .setMessage(
                    getString(
                        R.string.twin_entry_body,
                        Format.moneyLtr(twin.amount),
                        getString(if (entry.isGiven) R.string.i_gave else R.string.i_got),
                        Format.dateTime(twin.timestamp)
                    )
                )
                .setNegativeButton(R.string.cancel) { _, _ -> stay() }
                .setOnCancelListener { stay() }
                .setPositiveButton(R.string.twin_entry_add) { _, _ -> afterTwinCheck(entry, paidNow, stay, go) }
                .show()
    }

    /** The credit-limit gate, which used to sit inline in the save button. */
    private fun afterTwinCheck(entry: LedgerEntry, paidNow: Boolean, stay: () -> Unit, go: () -> Unit) {
        val limit = creditLimit
        // A cash sale paid on the spot adds nothing to what he owes (EntryEffect, the computer's rule too): it was
        // warned about as if it did, and a cashier was sent for a PIN.
        val projected = currentBalance + EntryEffect.onBalance(entry.amount, entry.isGiven, paidNow, entry.rateType)

        if (limit != null && CreditLimit.asks(projected - currentBalance, projected, limit)) {
            warnOverLimit(entry, limit, projected, stay, go)
        } else {
            go()
        }
    }

    /**
     * The new entry as the form's Save hands it on (FormGuard.Pending): the write, and what the screen does once it is in
     * the book. Built on the main thread at the moment of saving.
     *
     * @param paidNow the form's "money received now" box (a cash-rate sale
     *   only). Ticked, the matching cash "I got" is written right after the
     *   sale, and an Undo bar takes it back.
     */
    private fun newEntryWrite(
        entry: LedgerEntry, items: List<EntryItem>, paidNow: Boolean, signature: android.graphics.Bitmap?
    ): com.innovation313.roshankhata.ui.FormGuard.Pending {
        val appContext = applicationContext
        // The balance before this entry, read here and now (21 Oct 2026): read after the insert,
        // the screen's own balance had sometimes already taken the entry in, and "balance after"
        // counted it twice — a due date or a harvest promise then went by the wrong figure.
        val before = currentBalance
        // The promised day as it stood, so Undo can put it back if this entry moved it.
        val promiseBefore = harvestPromise
        // Whether a day was picked on this form, read here with the rest of the form (it is reset on the main thread).
        val dueTouched = entryDueTouched
        val due = entryDue
        var id = 0L
        var gotId: Long? = null
        var after = before
        var pictureLost = false
        return com.innovation313.roshankhata.ui.FormGuard.Pending(write = {
            // Numbering, the entry and its goods lines all happen inside the
            // DAO's own transaction — see insertEntryNumbered for why the count
            // must not be read out here, and insertEntryWithItems for why the
            // lines are written in the same step.
            // Ticked on the form: the money came with the goods. The sale and its paired cash "I got" are one
            // transaction (3 Nov 2026 audit, M10): written in two, a kill between them left a credit sale with
            // no payment, and a retry after a failed second step wrote the sale twice.
            // Its ENTRY_ADDED row in the same transaction (21 Dec 2026 review, L3, BC-1576): a kill between two calls left
            // the entry with no row in Who did what.
            val (newId, newGot) = dao.insertEntryWithItemsAudited(entry, items, paidNow)
            id = newId
            gotId = newGot
            // The entry is in the book from here on: nothing below may fail this write, or the form would stay open and
            // a second Save would write the entry twice.
            if (signature != null) withContext(Dispatchers.IO) {
                pictureLost = runCatching { com.innovation313.roshankhata.data.EntrySignature.save(appContext, newId, signature) }.isFailure
            }
            // Balance as it stands once this entry counts (positive = owed to me).
            after = if (newGot != null) before
                else before + if (entry.isGiven) entry.amount else -entry.amount
            runCatching {
            // Paid up: the harvest promise has been kept, so it goes (v28).
            if (harvestPromise != null && !Money.isPositive(after)) {
                dao.promiseKept(partyId)
                harvestPromise = null
            } else if (harvestPromise != null && !dueTouched && !Money.isPositive(before) && Money.isPositive(after)) {
                // New udhar on an account that stood settled (its entries deleted to the bin, 4 Nov 2026): the day
                // he promised for that old balance is not a promise for this one. Through the promise history, as
                // a day taken back; Undo puts it back (promiseBefore).
                dao.promiseDay(partyId, null)
                harvestPromise = null
            }
            Unit
            }
        }) {
            billPhotoInWrite = null
            if (pictureLost) Toast.makeText(appContext, R.string.picture_not_saved, Toast.LENGTH_LONG).show()
            // The due date picked on the form, kept only while something is owed. Before the screen is asked for: the day
            // is the entry's, also when the screen was left in that moment.
            if (dueTouched && Money.isPositive(after)) saveHarvestPromise(due)
            entryDueTouched = false
            if (!isFinishing && !isDestroyed) {
                if (harvestPromise != promiseBefore) refreshSeasonRecord()
                // Felt in the hand: the entry is in (2 Oct).
                com.innovation313.roshankhata.ui.Motion.confirm(findViewById(android.R.id.content))
                // Paid down to nothing from owing: celebrate (it includes the
                // card to send), instead of the plain "send this entry" bar.
                val settledNow = !entry.isGiven && Money.isPositive(before) && !Money.isPositive(after)
                when {
                    settledNow -> com.innovation313.roshankhata.ui.SettledCelebration.show(
                        this@PartyDetailActivity, partyName,
                        nought = com.innovation313.roshankhata.data.HudhudMoments.cleared(
                            if (Money.isZero(before)) 0L else Math.round(before * 1000), if (Money.isZero(after)) 0L else Math.round(after * 1000), undone = false
                        )
                    )
                    // Paid on the spot: nothing is owed, so no "udhar written" message
                    // to send; Undo takes back only the cash, if the box was ticked by mistake.
                    gotId != null -> {
                        showNewEntry(id)
                        gotId?.let { offerUndoCash(id, it, entry.amount) }
                    }
                    else -> {
                        showNewEntry(id)
                        showSavedCard(id, entry, after, promiseBefore)
                    }
                }
            }
        }
    }

    /**
     * "Fasal bech kar dunga" (v28): the customer's own day. The next two
     * harvest ends are offered (Kharif 30 Nov, Rabi 31 May), or any date;
     * Follow-up then leaves him alone until that day and puts him first on
     * it. No late fee or markup goes with it, ever.
     */
    /**
     * A long sum stays in sight (13 Oct, owner's report): "12,500+3,400×2+…"
     * ran past the box and its start slid out of view. The figure shrinks to
     * fit, from its full 26sp down to 14sp; only past that does the box
     * scroll, and the green total under it still shows the answer.
     */
    private fun fitAmount(et: EditText) {
        val dm = resources.displayMetrics
        val max = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 26f, dm)
        val min = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 14f, dm)
        val room = et.width - et.totalPaddingLeft - et.totalPaddingRight
        if (room <= 0) { et.post { if (et.width > 0) fitAmount(et) }; return }
        val probe = android.text.TextPaint(et.paint).apply { textSize = max }
        val wide = probe.measureText(et.text.toString())
        val size = if (wide <= room) max else (max * room / wide * 0.96f).coerceAtLeast(min)
        if (kotlin.math.abs(et.textSize - size) > 0.5f) et.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size)
    }

    private fun showHarvestPromiseDialog() = chooseDueDate(harvestPromise) { saveHarvestPromise(it) }

    /** When will this customer pay ([DuePicker]: the counter's sale on account asks the same). */
    private fun chooseDueDate(current: Long?, onPick: (Long?) -> Unit) =
        com.innovation313.roshankhata.ui.DuePicker.choose(this, partyName, current, onPick)

    private fun saveHarvestPromise(at: Long?) {
        harvestPromise = at
        AppScope.launch {
            // A new day also goes into the promise history the Payment Radar counts kept or broken (PromiseLog).
            dao.promiseDay(partyId, at)
            withContext(Dispatchers.Main) { if (!isFinishing && !isDestroyed) { refreshSeasonRecord(); refreshRadar() } }
        }
    }

    /**
     * The Payment Radar's chip under the name (2 Nov 2026): this customer's own entries, already on this
     * screen, read against the shop's normal (RadarUi). Customers only; off on a helper's phone or when the
     * owner turned it off; hidden while there is nothing to say. The first time it shows, its sheet says what
     * it is and that only the owner sees it.
     */
    private var radarJob: kotlinx.coroutines.Job? = null

    private fun refreshRadar() {
        // How a customer pays is the owner's and a manager's to read, not a cashier's at the counter (3 Nov 2026 audit, L31).
        val mayRead = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.REPORTS)
        if (!partyIsCustomerAccount || !mayRead || !com.innovation313.roshankhata.ui.RadarUi.on(this)) {
            radarReading = null
            tvRadar.visibility = View.GONE
            return
        }
        val entries = allRows.map { it.entry }
        val promise = livePromise()
        // One reading at a time (3 Nov 2026 audit, L29): a first reading of the newest rows, finishing late, wrote
        // over the full one.
        radarJob?.cancel()
        radarJob = lifecycleScope.launch {
            val r = runCatching { com.innovation313.roshankhata.ui.RadarUi.read(this@PartyDetailActivity, dao, partyId, entries, promise) }.getOrNull()
            // Replaced by a newer reading meanwhile: it writes nothing (runCatching above kept the cancellation quiet).
            if (coroutineContext[kotlinx.coroutines.Job]?.isCancelled == true) return@launch
            if (isFinishing || isDestroyed) return@launch
            radarReading = r
            val chip = r?.let { com.innovation313.roshankhata.ui.RadarUi.chip(this@PartyDetailActivity, it) }
            tvRadar.text = chip
            tvRadar.contentDescription = r?.let { com.innovation313.roshankhata.ui.RadarUi.spoken(this@PartyDetailActivity, it) }
            tvRadar.visibility = if (chip == null) View.GONE else View.VISIBLE
            if (chip != null) com.innovation313.roshankhata.ui.FeatureIntro.showOnce(this@PartyDetailActivity, com.innovation313.roshankhata.ui.FeatureIntro.Topic.RADAR)
        }
    }

    /** "Rabi 2025-26: cleared 12 days after harvest · Kharif 2026: Rs 4,000 due" — customers only. */
    private fun refreshSeasonRecord() {
        lifecycleScope.launch {
            val party = dao.getParty(partyId)
            val rows = if (party?.isCustomer == true && TradeFeatures.seasons(this@PartyDetailActivity)) {
                withContext(Dispatchers.Default) { SeasonBook.book(dao.seasonLinesOf(partyId)) }
            } else emptyList()
            if (isFinishing || isDestroyed) return@launch
            // The promised day shows for every shop now that any udhar can carry one (13 Oct).
            val promise = party?.harvestPromise?.takeIf { Money.isPositive(currentBalance) }
                ?.let { getString(R.string.harvest_promise_header, Format.dateOnly(it)) }
            val text = listOfNotNull(promise, SeasonText.record(this@PartyDetailActivity, rows).takeIf { it.isNotEmpty() })
                .dotted("  ·  ")
            tvSeasonRecord.text = text
            tvSeasonRecord.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    /**
     * "Send this to Aslam on WhatsApp?" — a bar under the list after an entry
     * is saved (2 Oct). Only an offer: ignored, it goes away by itself. Not
     * shown with no phone, for a customer marked "don't offer", or when the
     * owner turned it off in settings. WhatsApp opens with the text ready;
     * the owner presses Send there.
     */
    /**
     * The entry just written, said once (1 Nov 2026, the owner's design "A"): one card above
     * I gave / I got with the tick, "Saved", what was written (way · amount · number), Undo and,
     * for a customer with a number, Send on WhatsApp. It replaces the green disc in the middle of
     * the screen and the separate "send this?" bar that came after it.
     */
    private fun showSavedCard(id: Long, entry: LedgerEntry, balanceAfter: Double, promiseBefore: Long?) {
        if (isFinishing || isDestroyed) return
        val share: (() -> Unit)? = if (partyIsCustomerAccount && !partyPhone.isNullOrBlank() && !noEntryShare &&
            BusinessProfile.askShareAfterEntry(this)) {
            {
                val message = Reminder.buildEntryMessage(
                    context = this,
                    partyName = partyName,
                    isGiven = entry.isGiven,
                    amount = entry.amount,
                    date = entry.timestamp,
                    balanceAfter = balanceAfter,
                    businessName = BusinessProfile.businessName(this)
                )
                Reminder.sendViaWhatsApp(this, partyPhone, message)
            }
        } else null
        // The entry in hand was built before the DAO numbered it (entryNumber = ""): read the number it got, so the
        // line says "I Gave · Rs 600 · RK-000006" as promised (8 Nov review m38).
        lifecycleScope.launch {
            val number = withContext(Dispatchers.IO) {
                runCatching { dao.getEntry(id)?.entryNumber }.getOrNull()
            } ?: entry.entryNumber
            if (isFinishing || isDestroyed) return@launch
            com.innovation313.roshankhata.ui.AppRating.noteEntrySaved(this@PartyDetailActivity)
            com.innovation313.roshankhata.ui.SavedCard.show(
                this@PartyDetailActivity,
                title = getString(R.string.saved),
                line = savedLine(entry.isGiven, entry.amount, number),
                anchor = bottomBarContainer,
                onUndo = { undoNewEntry(id, entry.amount, promiseBefore) },
                onShare = share,
                // The row it announces stays in sight above it.
                list = findViewById(R.id.rvEntries),
                keepInSight = { if (::adapter.isInitialized) adapter.positionOf(id) else -1 }
            )
        }
    }

    /** "I Gave · Rs 600 · RK-000006": order-free, each part kept whole in either direction. */
    private fun savedLine(isGiven: Boolean, amount: Double, number: String?): String =
        listOfNotNull(
            getString(if (isGiven) R.string.i_gave else R.string.i_got),
            Format.isolate(Format.money(amount)),
            number?.takeIf { it.isNotBlank() }?.let { Format.isolate(it) }
        ).dotted()

    /**
     * Undo straight after Save: the entry goes to the Recycle Bin (30 days, restorable, written in
     * Who did what - the same as deleting it), and the promised day goes back to what it was.
     * Asks for a manager's PIN where deleting would.
     */
    private fun undoNewEntry(id: Long, amount: Double, promiseBefore: Long?) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { undoNewEntry(id, amount, promiseBefore) }) return
        markNewEntry(null)
        AppScope.launch {
            // The bin and its row in Who did what in one transaction (21 Dec 2026 review, L3, BC-1576).
            dao.deleteEntryAudited(id, amount)
            // Through the promise history (3 Nov 2026 audit, M29): the undone day stayed in it and the day put back
            // was later counted as replaced, never kept or broken.
            if (harvestPromise != promiseBefore) dao.promiseDay(partyId, promiseBefore)
            withContext(Dispatchers.Main) {
                if (isFinishing || isDestroyed) return@withContext
                harvestPromise = promiseBefore
                refreshSeasonRecord()
                offerUndo(listOf(id))
            }
        }
    }

    /**
     * After a cash-rate sale saved with "money received now" ticked: says so, and Undo takes the
     * cash "I got" back out, leaving the sale on udhar. Replaces the old "Was it received?" pop-up
     * (3 Oct 2026), whose "Yes" was too easy to hit by accident straight after Save. The saved
     * card's look since 1 Nov 2026.
     */
    private fun offerUndoCash(saleId: Long, gotId: Long, amount: Double) {
        com.innovation313.roshankhata.ui.SavedCard.show(
            this,
            title = getString(R.string.cash_paid_recorded, Format.moneyLtr(amount)),
            anchor = bottomBarContainer,
            list = findViewById(R.id.rvEntries),
            keepInSight = { if (::adapter.isInitialized) adapter.positionOf(saleId) else -1 },
            // Taking a payment back asks the PIN deleting would, and is written in Who did what (8 Nov review M43).
            // Allowed for this undo alone (22 Dec 2026): the PIN used to be kept while the card was shown a second time,
            // and when the card went by itself it was still there for the cashier's next change.
            onUndo = {
                val p = com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK
                com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, p, com.innovation313.roshankhata.ui.AccessUi.what(this, p)) { _ ->
                    AppScope.launch {
                        // One transaction with its ENTRY_DELETED row (21 Dec 2026 review, L3, BC-1576).
                        dao.undoCashForSaleAudited(saleId, gotId, amount)
                    }
                }
            }
        )
    }

    // ---------- The entry just written: "New" for a few seconds (1 Nov 2026) ----------

    private val clearNewEntry = Runnable { markNewEntry(null) }

    /** Marks [id] as new, brings it into sight once it is in the list, and lets it go after a few seconds. */
    internal fun showNewEntry(id: Long) {
        markNewEntry(id)
        val rv = findViewById<RecyclerView>(R.id.rvEntries)
        rv.removeCallbacks(clearNewEntry)
        // The list takes the row in from the database a moment later; then it is scrolled to.
        rv.postDelayed({
            val at = adapter.positionOf(id)
            if (at != -1) rv.smoothScrollToPosition(at)
        }, 350)
        rv.postDelayed(clearNewEntry, NEW_ENTRY_MS)
    }

    private fun markNewEntry(id: Long?) {
        if (::adapter.isInitialized) adapter.markNew(id)
    }

    /**
     * The limit is advice, not a gate. The owner knows their customer and their
     * own risk better than a number in a database does — so we tell them
     * plainly what this entry will do, and let them decide.
     */
    private fun warnOverLimit(
        entry: LedgerEntry,
        limit: Double,
        projected: Double,
        stay: () -> Unit,
        go: () -> Unit
    ) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.limit_warning_title)
            .setMessage(
                getString(
                    // Money he has with the shop is not "he owes" (R2a-21, BC-3112): 500 of his and 2,000 more read as 500 + 2,000 = 1,500.
                    if (Money.isNegative(currentBalance)) R.string.limit_warning_message_credit else R.string.limit_warning_message,
                    Format.isolate(partyName),
                    Format.moneyLtr(kotlin.math.abs(currentBalance)),
                    Format.moneyLtr(entry.amount),
                    Format.moneyLtr(projected),
                    Format.moneyLtr(limit)
                )
            )
            .setNegativeButton(R.string.cancel) { _, _ -> stay() }
            .setOnCancelListener { stay() }
            // A cashier needs a manager's PIN here as at the counter (8 Nov review M50); the owner and managers go on.
            .setPositiveButton(R.string.proceed_anyway) { _, _ ->
                com.innovation313.roshankhata.ui.AccessUi.allowed(
                    this, dao, com.innovation313.roshankhata.data.Access.Permission.CREDIT_OVER,
                    getString(R.string.pos_credit_limit, Format.moneyLtr(limit), Format.moneyLtr(projected)),
                    cancelled = stay
                ) { _ -> runOnUiThread { go() } }
            }
            .show()
    }

    /**
     * Change whether this party is a customer or a supplier.
     *
     * Until now this could only be chosen when the party was first created,
     * and never corrected — a contact imported as a customer stayed one
     * forever, however the shop actually deals with them. That is no longer
     * a cosmetic label: the promotion and batch-recall lists include only
     * customers, and a supplier bill warns when its party is not a supplier.
     * A wrong flag therefore decides, silently, who gets messaged and which
     * bills look suspicious.
     *
     * Nothing about the money changes here. The ledger, its entries, the
     * balance and every bill stay exactly as they are — this only corrects
     * what kind of relationship the shop has with this person. That is worth
     * saying on the dialog, because "supplier" next to a balance could easily
     * be read as an offer to move the debt somewhere.
     *
     * One exception, so that no figure moves (21 Dec 2026 review, L1): a supplier made a customer loses the Cash
     * method that his old goods "I got" rows carried from the form's pre-8-Nov default (KhataDao.changePartyType);
     * otherwise the drawer would count them as cash in on days already closed. And a customer made a supplier: what he
     * paid is marked as money, so closed days keep it (BC-1578, the owner, 22 Dec 2026).
     *
     * And one question, only when something was given to him before that may have been a sale or a payment (BC-2904, the
     * owner, 23 Dec 2026): [askGivenBefore].
     */
    private fun showPartyTypeDialog() {
        lifecycleScope.launch {
            val party = dao.getParty(partyId) ?: return@launch

            val view = layoutInflater.inflate(R.layout.dialog_party_type, null)
            val rbCustomer: RadioButton = view.findViewById(R.id.rbTypeCustomer)
            val rbSupplier: RadioButton = view.findViewById(R.id.rbTypeSupplier)
            if (party.isCustomer) rbCustomer.isChecked = true else rbSupplier.isChecked = true

            MaterialAlertDialogBuilder(this@PartyDetailActivity)
                .setTitle(R.string.change_party_type)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save) { _, _ ->
                    val nowCustomer = rbCustomer.isChecked
                    if (nowCustomer == party.isCustomer) return@setPositiveButton

                    // L79 (8 Nov 2026 review): changing the type is a change to the book — EDIT_BOOK, and written down, as on Windows.
                    com.innovation313.roshankhata.ui.AccessUi.edit(this@PartyDetailActivity, dao) {
                    askGivenBefore(party.id, nowCustomer) { answer ->
                    // AppScope: a deliberate correction the owner made, not a
                    // repeatable command — see AppScope's own comment.
                    AppScope.launch {
                        // One transaction with its row in Who did what; a supplier made a customer also loses the Cash his
                        // old goods "I got" rows carried from the form's old default, so closed days' cash-in does not
                        // rise (21 Dec 2026 review, L1, BC-1577).
                        dao.changePartyType(party.id, nowCustomer, answer = answer)
                        withContext(Dispatchers.Main) {
                            partyIsCustomerAccount = nowCustomer
                            if (!isFinishing && !isDestroyed) {
                                Toast.makeText(
                                    this@PartyDetailActivity,
                                    if (nowCustomer) R.string.now_a_customer
                                    else R.string.now_a_supplier,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                    }
                    }
                }
                .show()
        }
    }

    /**
     * "Rs 5,000 in 2 entries was given to him before today. Was this a sale?" (BC-2904), asked once as the type is changed and
     * only when such entries stand on the khata. [then] gets the answer; closed without one, no figure of the past moves
     * (TypeAnswer.KEEP), and the type is changed all the same, as the text says.
     */
    private fun askGivenBefore(partyId: Long, nowCustomer: Boolean, then: (com.innovation313.roshankhata.data.TypeAnswer) -> Unit) {
        lifecycleScope.launch {
            val (given, back) = withContext(Dispatchers.IO) {
                dao.givenBeforeTypeChange(partyId) to (if (nowCustomer) dao.moneyBackBefore(partyId) else 0.0)
            }
            if (given.count == 0 || isFinishing || isDestroyed) { then(com.innovation313.roshankhata.data.TypeAnswer.KEEP); return@launch }
            var answer = com.innovation313.roshankhata.data.TypeAnswer.KEEP
            val text = listOfNotNull(
                Digits.quantity(resources, R.plurals.party_type_given_before, given.count, Format.moneyLtr(given.total), given.count),
                if (com.innovation313.roshankhata.data.Money.isPositive(back)) getString(R.string.party_type_money_back, Format.moneyLtr(back)) else null,
                getString(R.string.party_type_no_answer)
            ).joinToString("\n\n")
            MaterialAlertDialogBuilder(this@PartyDetailActivity)
                .setTitle(R.string.change_party_type)
                .setMessage(text)
                .setPositiveButton(R.string.party_type_was_sale) { _, _ -> answer = com.innovation313.roshankhata.data.TypeAnswer.SALE }
                .setNegativeButton(R.string.party_type_was_payment) { _, _ -> answer = com.innovation313.roshankhata.data.TypeAnswer.PAYMENT }
                // Last of all, whichever way it closed: a button's own listener runs before it.
                .setOnDismissListener { then(answer) }
                .show()
        }
    }

    /**
     * The first way to correct a customer since the app shipped.
     *
     * A misspelt name or a wrong number could only ever be fixed by starting
     * a second account, which is exactly how a book ends up holding the same
     * man twice. Father name and village are here for a different reason:
     * they arrived after most customers were already entered, and a field
     * that can only be set at creation is a field the existing hundred can
     * never have.
     *
     * Nothing here can collide: parties carry no unique index on name or
     * phone (only on the QR token, which this does not touch), so a rename is
     * a plain write. Type and credit limit are deliberately absent — each
     * already has its own item in this menu.
     */
    private fun showEditPartyDialog() {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { showEditPartyDialog() }) return
        lifecycleScope.launch {
            val party = dao.getParty(partyId) ?: return@launch

            val view = layoutInflater.inflate(R.layout.dialog_edit_party, null)
            com.innovation313.roshankhata.ui.TextFit.relax(view)
            val etName: EditText = view.findViewById(R.id.etEditName)
            val etPhone: EditText = view.findViewById(R.id.etEditPhone)
            val etFather: EditText = view.findViewById(R.id.etEditFatherName)
            val etVillage: EditText = view.findViewById(R.id.etEditVillage)
            val etNote: EditText = view.findViewById(R.id.etEditNote)
            val cbNoShare: com.google.android.material.checkbox.MaterialCheckBox =
                view.findViewById(R.id.cbNoEntryShare)
            cbNoShare.isChecked = party.noEntryShare
            // The offer is never made to a supplier, so neither is the box.
            cbNoShare.visibility = if (party.isCustomer) View.VISIBLE else View.GONE

            etName.putWhole(party.name)
            etPhone.putWhole(party.phone)
            etFather.putWhole(party.fatherName)
            etVillage.putWhole(party.village)
            etNote.putWhole(party.note)
            if (isFinishing || isDestroyed) return@launch

            val form = MaterialAlertDialogBuilder(this@PartyDetailActivity)
                .setTitle(R.string.edit_details)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .show().also { com.innovation313.roshankhata.ui.KeyboardFollow.dialog(it) }
            // A tap beside the form, or an empty name, used to close it with every correction in it (22 Dec 2026).
            val boxes = listOf(etName, etPhone, etFather, etVillage, etNote)
            val opened = boxes.map { it.text.toString() }
            com.innovation313.roshankhata.ui.FormGuard.guard(this@PartyDetailActivity, form, typed = {
                boxes.map { it.text.toString() } != opened || cbNoShare.isChecked != party.noEntryShare
            })
            com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form) { commit ->
                    val newName = etName.text.toString().trim()
                    if (newName.isEmpty()) {
                        etName.error = getString(R.string.enter_name)
                        etName.requestFocus()
                        return@onSaveWrite
                    }

                    fun typed(e: EditText) = e.text.toString().trim().ifEmpty { null }

                    val updated = party.copy(
                        name = newName,
                        phone = typed(etPhone),
                        fatherName = typed(etFather),
                        village = typed(etVillage),
                        noEntryShare = cbNoShare.isChecked,
                        note = com.innovation313.roshankhata.data.PartyNote.clean(etNote.text.toString(), party.note)
                    )

                    // Only what this form changed is written, onto the row as it is now (KhataDao.editParty): the whole
                    // row read as the form opened took a limit or a day set meanwhile back with it. The header is
                    // reloaded afterwards so the screen shows what was actually saved.
                    commit(com.innovation313.roshankhata.ui.FormGuard.Pending(write = { dao.editParty(party, updated) }) {
                        if (!isFinishing && !isDestroyed) loadParty()
                    })
            }
        }
    }

    /**
     * The owner's private note, opened from its chip (schema 43): the words, and Edit details to change them. Never
     * on a statement, a reminder or the customer's card. A helper's read-only copy carries no note at all (BackupCodec,
     * `secrets` false), so this chip never shows there.
     */
    private fun showPartyNote() {
        val note = partyNote ?: return
        val b = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.party_note_label)
            .setMessage(note)
            .setPositiveButton(R.string.close, null)
        if (!com.innovation313.roshankhata.data.ViewerMode.isOn(this)) b.setNeutralButton(R.string.edit_details) { _, _ -> showEditPartyDialog() }
        b.show()
    }

    /** Which price list he buys at: a price's own right (PRICE_EDIT), or a PIN. */
    private fun showPriceListDialog() {
        com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, com.innovation313.roshankhata.data.Access.Permission.PRICE_EDIT, getString(R.string.party_price_list)) {
            val lists = listOf<String?>(null) + com.innovation313.roshankhata.data.PriceTier.ALL
            val names = lists.map { getString(com.innovation313.roshankhata.data.WordIds.string(com.innovation313.roshankhata.screens.tierWord(it))) }.toTypedArray()
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.party_price_list)
                .setSingleChoiceItems(names, lists.indexOf(com.innovation313.roshankhata.data.PriceTier.of(priceTier))) { d, i ->
                    d.dismiss()
                    val chosen = lists[i]
                    val book = dao
                    val work = com.innovation313.roshankhata.data.AppScope.async { runCatching { book.getParty(partyId)?.let { p -> book.editParty(p, p.copy(priceTier = chosen)) } == true } }
                    lifecycleScope.launch {
                        val saved = work.await().getOrDefault(false)
                        if (isFinishing || isDestroyed) return@launch
                        if (saved) { priceTier = chosen; Toast.makeText(this@PartyDetailActivity, names[i], Toast.LENGTH_SHORT).show() }
                        else Toast.makeText(this@PartyDetailActivity, R.string.save_failed_not_saved, Toast.LENGTH_LONG).show()
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private fun showCreditLimitDialog() {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { showCreditLimitDialog() }) return
        val view = layoutInflater.inflate(R.layout.dialog_credit_limit, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        val etLimit: EditText = view.findViewById(R.id.etCreditLimit)
        val tvOwed: TextView = view.findViewById(R.id.tvCurrentOwed)

        tvOwed.text = if (Money.isPositive(currentBalance)) {
            getString(R.string.credit_limit_current, Format.moneyLtr(currentBalance))
        } else {
            getString(R.string.settled)
        }

        creditLimit?.let { etLimit.putWhole(Format.plain(it)) }
        val opened = etLimit.text.toString()

        val form = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.set_credit_limit)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save, null)
            .show().also { com.innovation313.roshankhata.ui.KeyboardFollow.dialog(it) }
        com.innovation313.roshankhata.ui.FormGuard.guard(this, form, typed = { etLimit.text.toString() != opened })
        com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form) { commit ->
                // A blank field means "no limit" — that is a real choice, not
                // an error, and it must be able to undo a limit set earlier.
                // One rule with the computer's party form (BC-1392, Calc.limit):
                // "-500" or words that are no figure are refused and said, never
                // taken as "no limit" (they silently removed the limit).
                val newLimit = when (val read = Calc.limit(etLimit.text.toString())) {
                    is Calc.Limit.Set -> read.value
                    Calc.Limit.None -> null
                    Calc.Limit.BelowZero, Calc.Limit.Unreadable -> {
                        // Said on the box, and the form stays with what was typed.
                        etLimit.error = getString(if (read == Calc.Limit.BelowZero) R.string.amount_no_minus else R.string.enter_valid_amount)
                        etLimit.requestFocus()
                        return@onSaveWrite
                    }
                }

                // The limit alone is written, onto the row as it is now (KhataDao.editParty), and "saved" is said once
                // it is in the book.
                commit(com.innovation313.roshankhata.ui.FormGuard.Pending(write = {
                    dao.getParty(partyId)?.let { p -> dao.editParty(p, p.copy(creditLimit = newLimit)) }
                }) {
                    creditLimit = newLimit
                    Toast.makeText(
                        applicationContext,
                        if (newLimit == null) R.string.credit_limit_removed
                        else R.string.credit_limit_saved,
                        Toast.LENGTH_SHORT
                    ).show()
                })
        }
    }

    /**
     * Whether the owner changed the add-entry form since [from], the form as it opened (5 Nov 2026), both read by
     * the form's own snapshot (the Bundle a rebuild keeps). What the form would write counts: the figures and words,
     * the items, the day, the chips and ticks, a batch, the promised day. Where he is on it (details open or shut)
     * and the flags the form keeps for itself (whose figure the amount is, which rate it filled) do not.
     */
    private fun entryFormChanged(now: Bundle, from: Bundle): Boolean {
        val texts = listOf(F_AMOUNT, F_NOTE, F_LINES, F_ITEM, F_QTY, F_UNIT, F_RATE, F_METHOD, F_REF)
        if (texts.any { now.getString(it) != from.getString(it) }) return true
        val ticks = listOf(F_CASH, F_QARZ, F_PAID_NOW, F_DUE_TOUCHED, F_SUPPLIER_MONEY)
        if (ticks.any { now.getBoolean(it) != from.getBoolean(it) }) return true
        if (now.getLong(F_TIME) != from.getLong(F_TIME)) return true
        if (now.getInt(F_RECOVERY, View.NO_ID) != from.getInt(F_RECOVERY, View.NO_ID)) return true
        // Kept only when set: a batch chosen, a promised day.
        return listOf(F_BATCH, F_DUE).any { now.containsKey(it) != from.containsKey(it) || now.getLong(it) != from.getLong(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SORT, entrySortMode.name)
        outState.putLong(STATE_FROM, entryDateRange.from)
        outState.putLong(STATE_TO, entryDateRange.to)
        outState.putInt(STATE_RANGE_LABEL, entryDateRange.labelRes)
        outState.putBoolean(STATE_SELECTING, selectionMode)
        if (selectionMode) outState.putLongArray(STATE_SELECTED, selectedEntryIds.toLongArray())
        com.innovation313.roshankhata.ui.ReminderConfirm.save(outState, reminderPending)
        cameraPath?.let { outState.putString(STATE_CAMERA_PATH, it) }
        scanFlow.saveState(outState, STATE_SCAN_CAMERA_PATH)
        cameraTarget?.let { outState.putString(STATE_CAMERA_TARGET, it.name) }
        pendingBillPhoto?.let { outState.putString(STATE_PENDING_BILL, it) }
        // The open form itself (R41). Never fatal: a form that cannot be read is simply not put back.
        if (entryDialog?.isShowing == true) {
            entryFormState?.let { state -> runCatching { state() }.getOrNull()?.let { outState.putBundle(STATE_ENTRY_FORM, it) } }
        }
    }

    override fun onDestroy() {
        reminderAsking?.dismiss()
        reminderAsking = null
        // The open form goes with the screen (23 Oct 2026, the review): a dialog left on a destroyed
        // screen leaks its window. Its photo stays (onSaveInstanceState) when the screen is only rebuilt;
        // when the owner leaves, a photo no entry took is nothing but bytes.
        val leaving = isFinishing && !isChangingConfigurations
        entryDialog?.let { d -> entryDialog = null; runCatching { d.dismiss() } }
        if (leaving) {
            BillPhoto.delete(pendingBillPhoto)
            pendingBillPhoto = null
        }
        super.onDestroy()
    }

    /**
     * The customer's QR card: shown big for a counter scan, shareable as a
     * PNG for their phone.
     *
     * Every customer should already have a token — migration 9→10 backfilled
     * the book and new customers are born with one — but a customer restored
     * from an old external backup could arrive without. That case is repaired
     * here, once, and saved: a card issued twice must carry the same code, so
     * the token is never generated without being written back.
     */
    private fun showCustomerQr() {
        lifecycleScope.launch {
            val party = withContext(Dispatchers.IO) { dao.getParty(partyId) } ?: return@launch

            val token = party.qrToken ?: run {
                val fresh = QrTag.newToken()
                // AppScope, and awaited: this token is about to be drawn onto
                // a card the owner may print and hand to a customer. If the
                // write were cancelled the card would exist in the world
                // carrying a token no database has ever heard of, and
                // scanning it would find nobody. Awaited rather than fired
                // and forgotten, so the QR is only ever built from a token
                // that is genuinely saved.
                if (!AppScope.written { dao.setPartyQrToken(party.id, fresh) }) return@launch
                fresh
            }

            val qr = withContext(Dispatchers.IO) { QrImage.of(QrTag.payload(token)) }

            val view = layoutInflater.inflate(R.layout.dialog_customer_qr, null)
            view.findViewById<TextView>(R.id.tvQrPartyName).text = party.name
            view.findViewById<android.widget.ImageView>(R.id.ivQr).setImageBitmap(qr)

            MaterialAlertDialogBuilder(this@PartyDetailActivity)
                .setTitle(R.string.customer_qr)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.share) { _, _ -> shareCustomerQr(qr) }
                .show()
        }
    }

    /**
     * The PNG that goes to the customer is the code alone — no name on it.
     * The name identifies them to anyone the image is forwarded to; the bare
     * code identifies them to nobody, because it only resolves inside this
     * app on this phone.
     */
    private fun shareCustomerQr(qr: android.graphics.Bitmap) {
        // The PNG is written off the main thread (L4, 2 Dec 2026); the chooser opens on it, if the screen is still there.
        lifecycleScope.launch {
            val file = java.io.File(java.io.File(cacheDir, "receipts"), "customer_qr_${partyId}.png")
            val written = withContext(Dispatchers.IO) {
                com.innovation313.roshankhata.ui.ImageFiles.writePng(qr, file)
            }
            if (isFinishing || isDestroyed) return@launch
            try {
                if (!written) throw java.io.IOException("not written")
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    this@PartyDetailActivity, "$packageName.fileprovider", file
                )
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(share, getString(R.string.share)))
            } catch (ex: Exception) {
                Toast.makeText(this@PartyDetailActivity, R.string.share_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---------------------------------------------------------------- the customer's khata link (7 Nov 2026)

    private var linkBusy = false

    /**
     * The customer's own khata link: he sees his total balance on khata.ehtisham.shop or in Roshan Khata (Mera
     * Khata), nothing else of the book. Said first what it does; a link already sent can be sent again or stopped.
     * Sending customer data out is an export (a cashier asks a manager); a helper's read-only phone never sends.
     */
    private fun openKhataLink() {
        if (com.innovation313.roshankhata.data.ViewerMode.refuse(this)) return
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao, com.innovation313.roshankhata.data.Access.Permission.EXPORT) { openKhataLink() }) return
        lifecycleScope.launch {
            val uid = dao.getParty(partyId)?.uid ?: return@launch
            // "Already sent" only when the server really took his page: a link the book names but no send ever
            // reached the server for (a first try that failed) is a first send (8 Nov 2026, the owner's test).
            val has = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.CustomerLinkSync.wasSent(applicationContext, uid) }
            if (isFinishing || isDestroyed) return@launch
            // The background send found another copy of the book writing its pages (7 Nov 2026): said here, with
            // the way to take over, before anything else is sent or stopped — the server takes neither from this copy.
            if (com.innovation313.roshankhata.data.CustomerLinkSync.otherCopy(this@PartyDetailActivity)) {
                askTakeOver(); return@launch
            }
            val b = com.google.android.material.dialog.MaterialAlertDialogBuilder(this@PartyDetailActivity)
                .setTitle(R.string.clink_title)
                .setMessage(if (has) R.string.clink_body_sent else R.string.clink_body)
                .setPositiveButton(if (has) R.string.clink_send_again else R.string.clink_send) { _, _ -> sendKhataLink(uid, claim = false) }
                .setNegativeButton(R.string.cancel, null)
            if (has) b.setNeutralButton(R.string.clink_stop) { _, _ -> confirmStopLink(uid) }
            b.show()
        }
    }

    /** Another copy of the book writes its customers' pages: this phone takes over only on the owner's word. */
    private fun askTakeOver() {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(R.string.clink_title)
            .setMessage(R.string.clink_other_copy)
            .setPositiveButton(R.string.clink_take_over) { _, _ -> takeOver() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun takeOver() {
        if (linkBusy) return
        linkBusy = true
        val app = applicationContext
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.CustomerLinkSync.flushNow(app, claim = true) }
            linkBusy = false
            if (isFinishing || isDestroyed) return@launch
            when (r) {
                // This phone writes the pages now (or will with its next send): on to the customer's link itself.
                is com.innovation313.roshankhata.data.CustomerLink.Result.Done,
                com.innovation313.roshankhata.data.CustomerLink.Result.Idle -> openKhataLink()
                else -> Toast.makeText(this@PartyDetailActivity, linkTrouble(r), Toast.LENGTH_LONG).show()
            }
        }
    }

    /**
     * Why a link could not be sent now, in the owner's words: no internet, the server busy, full or switched off,
     * today's limit, this book's links belonging to another copy, or a refusal named by its code (8 Nov 2026: a
     * refusal used to read "could not be made right now" whatever it was).
     */
    private fun linkTrouble(r: com.innovation313.roshankhata.data.CustomerLink.Result): String = when (r) {
        com.innovation313.roshankhata.data.CustomerLink.Result.Unreachable -> getString(R.string.clink_offline)
        com.innovation313.roshankhata.data.CustomerLink.Result.Off -> getString(R.string.clink_off)
        is com.innovation313.roshankhata.data.CustomerLink.Result.Refused -> when (r.why) {
            "busy" -> getString(R.string.clink_busy)
            "later", "day-limit" -> getString(R.string.clink_limit_today)
            "full", "disk", "closed" -> getString(R.string.clink_full)
            "wrong-pass" -> getString(R.string.clink_wrong_pass)
            "halted" -> getString(R.string.clink_halted)
            else -> getString(R.string.clink_failed_code, r.why)
        }
        is com.innovation313.roshankhata.data.CustomerLink.Result.Done ->
            getString(R.string.clink_failed_code, if (r.lost > 0) "taken" else "waiting")
        else -> getString(R.string.clink_failed_code, "not sent")
    }

    /**
     * Who did what (7 Nov 2026, the review's L7): a customer's page put on the hosting, or taken back, is an export
     * of the book, written with who did it, as the sales report's file is.
     */
    private suspend fun auditLink(d: com.innovation313.roshankhata.data.KhataDao, party: Long, action: String) {
        // Its own actions since 8 Nov 2026 (they read "Exported" before); no detail, Who did what looks the name up.
        runCatching {
            d.log(action, com.innovation313.roshankhata.data.Access.userName, "parties", party)
        }
    }

    private fun sendKhataLink(uid: String, claim: Boolean) {
        if (linkBusy) return
        linkBusy = true
        Toast.makeText(this, R.string.clink_sending, Toast.LENGTH_SHORT).show()
        val app = applicationContext
        val id = partyId
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) {
                com.innovation313.roshankhata.data.CustomerLinkSync.share(app, uid, claim).also {
                    if (it is com.innovation313.roshankhata.data.CustomerLink.Shared.Ready) auditLink(dao, id, com.innovation313.roshankhata.data.AuditAction.KHATA_LINK_SENT)
                }
            }
            linkBusy = false
            if (isFinishing || isDestroyed) return@launch
            when (r) {
                is com.innovation313.roshankhata.data.CustomerLink.Shared.Ready -> {
                    val shop = BusinessProfile.businessName(this@PartyDetailActivity) ?: getString(R.string.app_name)
                    val message = getString(R.string.clink_message, Format.isolate(partyName), shop, r.url)
                    // His page is at the server now. WhatsApp, else any app that shares text: the owner always gets the link.
                    val chooser = {
                        runCatching {
                            startActivity(Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message),
                                getString(R.string.share)))
                        }.onFailure { Toast.makeText(this@PartyDetailActivity, R.string.share_failed, Toast.LENGTH_SHORT).show() }
                        Unit
                    }
                    if (!partyPhone.isNullOrBlank()) Reminder.sendViaWhatsApp(this@PartyDetailActivity, partyPhone, message, failed = chooser)
                    else chooser()
                }
                is com.innovation313.roshankhata.data.CustomerLink.Shared.NotYet -> when (r.why) {
                    com.innovation313.roshankhata.data.CustomerLink.Result.NotHere ->
                        com.google.android.material.dialog.MaterialAlertDialogBuilder(this@PartyDetailActivity)
                            .setTitle(R.string.clink_title)
                            .setMessage(R.string.clink_other_copy)
                            .setPositiveButton(R.string.clink_take_over) { _, _ -> sendKhataLink(uid, claim = true) }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    // Said plainly, with Try again: nothing was marked as sent and nothing was written for the customer.
                    else -> com.google.android.material.dialog.MaterialAlertDialogBuilder(this@PartyDetailActivity)
                        .setTitle(R.string.clink_title)
                        .setMessage(linkTrouble(r.why))
                        .setPositiveButton(R.string.clink_try_again) { _, _ -> sendKhataLink(uid, claim) }
                        .setNegativeButton(R.string.close, null)
                        .show()
                }
            }
        }
    }

    private fun confirmStopLink(uid: String) {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(R.string.clink_stop)
            .setMessage(R.string.clink_stop_body)
            .setPositiveButton(R.string.clink_stop) { _, _ -> stopKhataLink(uid) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /**
     * The link taken back, then taken down at the hosting at once where it can be, and said as it went (7 Nov 2026,
     * the review's L5: "Link stopped" was said before anything was sent, and a refusal passed unsaid). The work runs
     * on, should this screen close; what is said waits for it.
     */
    private fun stopKhataLink(uid: String) {
        val app = applicationContext
        // L98 (8 Nov 2026 review): the toasts in the app's language on Android 7-12 as well.
        val say = com.innovation313.roshankhata.ui.AppLanguage.context(app)
        val id = partyId
        AppScope.launch {
            val d = com.innovation313.roshankhata.data.KhataDatabase.get(app).khataDao()
            val link = com.innovation313.roshankhata.data.CustomerLinkSync.remove(app, uid)
            auditLink(d, id, com.innovation313.roshankhata.data.AuditAction.KHATA_LINK_STOPPED)
            val r = com.innovation313.roshankhata.data.CustomerLinkSync.flushNow(app)
            // Down at the hosting when the book no longer waits to tell it.
            val down = link == null || d.settingValue(com.innovation313.roshankhata.data.CustomerLink.GONE + link.id) == null
            withContext(Dispatchers.Main) {
                val here = !isFinishing && !isDestroyed
                when {
                    down -> Toast.makeText(say, R.string.clink_stopped_now, Toast.LENGTH_LONG).show()
                    r == com.innovation313.roshankhata.data.CustomerLink.Result.NotHere && here -> askTakeOver()
                    r == com.innovation313.roshankhata.data.CustomerLink.Result.Unreachable ->
                        Toast.makeText(say, R.string.clink_stopped, Toast.LENGTH_LONG).show()
                    else -> Toast.makeText(say, R.string.clink_stopped_waiting, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_party_detail, menu)
        // "After the harvest" is an agri customer's promise (4 Oct).
        menu.findItem(R.id.action_harvest_promise)?.isVisible = TradeFeatures.seasons(this)
        // Wholesale and dealer customers, for the shops that sell so (schema 47).
        menu.findItem(R.id.action_price_list)?.isVisible = partyIsCustomerAccount &&
            (priceTier != null || com.innovation313.roshankhata.data.ShopTool.TIERS in com.innovation313.roshankhata.data.BusinessProfile.tools(this))
        // A helper's read-only phone sends no link: the book is the owner's (7 Nov 2026).
        menu.findItem(R.id.action_khata_link)?.isVisible = !com.innovation313.roshankhata.data.ViewerMode.isOn(this)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Choosing entries never stays on behind another screen or dialog (8 Nov 2026, the owner's photo).
        if (selectionMode && item.itemId != R.id.action_select_entries && item.itemId != android.R.id.home) exitSelectionMode()
        return when (item.itemId) {
            R.id.action_customer_qr -> {
                // The first time: what the card is for, then the card (1 Nov 2026).
                com.innovation313.roshankhata.ui.FeatureIntro.showOnce(this, com.innovation313.roshankhata.ui.FeatureIntro.Topic.CUSTOMER_QR) { showCustomerQr() }
                true
            }
            R.id.action_khata_link -> {
                openKhataLink()
                true
            }
            R.id.action_report -> {
                startActivity(
                    Intent(this, ReportActivity::class.java)
                        .putExtra(ReportActivity.EXTRA_PARTY_ID, partyId)
                )
                true
            }
            R.id.action_party_type -> {
                showPartyTypeDialog()
                true
            }
            R.id.action_edit_party -> {
                showEditPartyDialog()
                true
            }
            R.id.action_harvest_promise -> {
                showHarvestPromiseDialog()
                true
            }
            R.id.action_credit_limit -> {
                showCreditLimitDialog()
                true
            }
            R.id.action_price_list -> {
                showPriceListDialog()
                true
            }
            R.id.action_select_entries -> {
                enterSelectionMode()
                true
            }
            android.R.id.home -> {
                if (selectionMode) exitSelectionMode() else finish()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    /**
     * Back handling that works on every Android version. On Android 16+ an app
     * targeting API 36 never receives onBackPressed(), so an override there is
     * silently skipped. This callback goes through the OnBackPressedDispatcher
     * instead, and it is enabled only while there is something for Back to undo,
     * so predictive back (13+) knows when Back will leave the screen.
     */
    private val selectionBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = exitSelectionMode()
    }
}
