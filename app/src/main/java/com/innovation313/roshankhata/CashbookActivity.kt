package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.audit
import com.innovation313.roshankhata.data.auditAmount
import com.innovation313.roshankhata.data.AuditAction as AuditActs

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.ui.ChoiceSheet
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.DateTimeField

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.CashEntry
import com.innovation313.roshankhata.data.ReminderLog
import com.innovation313.roshankhata.data.LineMath
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.PaymentRef
import com.innovation313.roshankhata.data.labelOf
import com.innovation313.roshankhata.data.DayCloseMath
import com.innovation313.roshankhata.data.DayClose
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.ui.CashAdapter
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.customerBalanceColour
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.setKept
import com.innovation313.roshankhata.ui.signedTotalColourOnDark
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The cashbook: business money with no customer attached.
 *
 * Kept firmly apart from the party ledger. Rent paid, wages paid, a walk-in
 * cash sale — none of it changes what any customer owes, and none of it should
 * ever touch a balance. Mixing the two would either invent a phantom party or
 * quietly corrupt a real one's account.
 */
class CashbookActivity : BaseActivity() {

    private lateinit var adapter: CashAdapter
    private lateinit var tvIn: TextView
    /** The period on show (23 Dec 2026, BC-2950): its chip, the three figures and the list. The drawer's line is not its. */
    private val period = kotlinx.coroutines.flow.MutableStateFlow(com.innovation313.roshankhata.data.PartyWhen.ALL)
    /** The period's money in and out, as last read; drawn by [paintTotals]. */
    private var totals: Pair<Double, Double>? = null
    /** The last count of the drawer, as last read; drawn by [paintLastClose]. */
    private var shownClose: DayClose? = null
    private var closeRead = false
    private var removeLock: (() -> Unit)? = null
    private lateinit var tvOut: TextView
    private lateinit var tvNet: TextView
    private lateinit var tvEmpty: TextView

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    // ---------- A receipt's picture (schema 43, 4 Nov 2026) ----------
    //
    // A bill photo's rules: the scanner, the camera or the gallery (BillScanFlow), the picture kept in the app's
    // own bills folder (BillPhoto) and pointed at by the row. On the money form it waits ([pendingPhoto]) until
    // Save, and goes if the form is left; on a row already written it is set at once ([photoForRow]), the old
    // picture going once no row points at it.

    /** The form's picture, taken but not yet written; also kept across a rebuild while the camera was in front. */
    private var pendingPhoto: String? = null
    private var photoButton: com.google.android.material.button.MaterialButton? = null
    /** The row whose picture is being set or changed, while the camera or the gallery is open; null: the form's. */
    private var photoForRow: Long? = null

    private val photoFlow = com.innovation313.roshankhata.ui.BillScanFlow(
        activity = this,
        onPhoto = { uri, temp -> keepPhoto(uri, temp) },
        onNothing = { photoForRow = null }
    )

    /**
     * The money in/out form while it is open: which way and what is typed in it (8 Nov 2026 review, M90 — a rotation, dark
     * mode or a process killed behind the camera lost "Money out 4,500 Bijli"). Chips, the day and the picture are not kept.
     */
    /** The day-close form's typed boxes (M90, 8 Nov 2026). */
    private val closeDraft = com.innovation313.roshankhata.ui.FormDraft("close_form")
    private var closeRestore: List<String>? = null

    private var cashFormIncome: Boolean? = null
    private var cashFormTexts: (() -> List<String>)? = null
    /** The money form's Save is being written (17 Nov 2026, L003): a screen turned now does not reopen it. */
    private var cashFormWriting = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        closeDraft.save(outState)
        // A form whose row is being written is not kept: the row lands with its picture (17 Nov 2026, L003).
        if (!cashFormWriting) cashFormIncome?.let { inc ->
            outState.putBoolean(STATE_FORM_INCOME, inc)
            cashFormTexts?.let { outState.putStringArrayList(STATE_FORM_TEXTS, ArrayList(it())) }
        }
        photoFlow.saveState(outState, STATE_PHOTO_CAMERA)
        if (!cashFormWriting) pendingPhoto?.let { outState.putString(STATE_PHOTO_PENDING, it) }
        photoForRow?.let { outState.putLong(STATE_PHOTO_ROW, it) }
        outState.putString(STATE_PERIOD, period.value.name)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        photoFlow.restoreState(savedInstanceState, STATE_PHOTO_CAMERA)
        pendingPhoto = savedInstanceState?.getString(STATE_PHOTO_PENDING)
        photoForRow = savedInstanceState?.getLong(STATE_PHOTO_ROW, -1L)?.takeIf { it > 0 }
        setContentView(R.layout.activity_cashbook)
        closeDraft.saved(savedInstanceState)?.let { sv ->
            closeRestore = sv.texts
            window.decorView.post { if (!isFinishing && !isDestroyed) showDayClose() }
        }
        if (savedInstanceState?.containsKey(STATE_FORM_INCOME) == true) {
            val inc = savedInstanceState.getBoolean(STATE_FORM_INCOME)
            val texts = savedInstanceState.getStringArrayList(STATE_FORM_TEXTS)
            window.decorView.post { if (!isFinishing && !isDestroyed) showAddDialog(inc, texts) }
        }
        // How this works, the first time (1 Nov 2026) - not when a notification brought the owner here to act.
        if (!intent.getBooleanExtra(EXTRA_CLOSE_DAY, false)) com.innovation313.roshankhata.ui.FeatureIntro.showOnce(this, com.innovation313.roshankhata.ui.FeatureIntro.Topic.CASHBOOK)
        // Owner only, like the screen itself: a helper's phone shows no staff list.
        findViewById<android.view.View>(R.id.btnStaff).apply {
            visibility = if (com.innovation313.roshankhata.data.ViewerMode.isOn(this@CashbookActivity))
                android.view.View.GONE else android.view.View.VISIBLE
            setOnClickListener { startActivity(android.content.Intent(this@CashbookActivity, StaffActivity::class.java)) }
        }

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.FabDock.on(this, R.id.fabAddCash, R.id.rvCash)
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        tvIn = findViewById(R.id.tvCashIn)
        tvOut = findViewById(R.id.tvCashOut)
        tvNet = findViewById(R.id.tvCashNet)
        tvEmpty = findViewById(R.id.tvNoCash)

        adapter = CashAdapter(onLongClick = { entry -> confirmDelete(entry) }, onClick = { entry -> showCashActions(entry) })
        val rv: RecyclerView = findViewById(R.id.rvCash)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
        // The newest page first, more as the owner scrolls (23 Oct 2026, the review: every row was read).
        com.innovation313.roshankhata.ui.GrowingList.attach(rv, listLimit, ahead = { listAhead }) { listShown }

        com.innovation313.roshankhata.ui.FabRest.on(this, R.id.fabAddCash, R.id.rvCash)
        findViewById<ExtendedFloatingActionButton>(R.id.fabAddCash).setOnClickListener {
            showDirectionChoice()
        }

        findViewById<View>(R.id.btnCloseDay).setOnClickListener { showDayClose() }
        // The day's figures (POS Phase 4): a long press on Close the day shows the Z report.
        findViewById<View>(R.id.btnCloseDay).setOnLongClickListener { showDayReport(); true }
        findViewById<View>(R.id.btnDayReport).setOnClickListener { showDayReport() }
        // The closing automation's tap (31 Oct 2026): Close the day at once, on a fresh screen only.
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_CLOSE_DAY, false)) {
            findViewById<View>(R.id.btnCloseDay).post { if (!isFinishing && !isDestroyed) showDayClose() }
        }
        val tvLastClose = findViewById<TextView>(R.id.tvLastClose)
        // The last count is shown as what was COUNTED (8 Nov 2026, the owner's test: it showed "+ Rs 4,554,670", the
        // count's difference from the books, beside Who did what's "Day closed 4,555,225.00", the counted figure).
        // A tap opens its sheet: when, the figures, by whom, and the way to correct it.
        // A cashier's tap asks a manager's or the owner's PIN first (H4-13).
        tvLastClose.setOnClickListener {
            shownClose?.let { c -> com.innovation313.roshankhata.ui.FiguresGate.look(this, dao) { paintFigures(); showCountSheet(c) } }
        }
        for (t in listOf(tvIn, tvOut, tvNet)) (t.parent as View).setOnClickListener {
            if (!com.innovation313.roshankhata.data.BalancePrivacy.figuresOpen())
                com.innovation313.roshankhata.ui.FiguresGate.look(this, dao) { paintFigures() }
        }
        removeLock = com.innovation313.roshankhata.ui.AccessUi.onLock {
            com.innovation313.roshankhata.data.BalancePrivacy.takeBack(); paintFigures()
        }
        lifecycleScope.launch {
            dao.observeLastDayClose().collectLatest { c ->
                shownClose = c
                closeRead = true
                paintLastClose()
            }
        }

        com.innovation313.roshankhata.data.CashTotals.PERIODS.firstOrNull { it.name == savedInstanceState?.getString(STATE_PERIOD) }?.let { period.value = it }
        // Set from [period], never by the rebuilt screen on its own (as the customer's report does).
        PERIOD_CHIPS.keys.forEach { findViewById<View>(it).isSaveEnabled = false }
        val chips = findViewById<com.google.android.material.chip.ChipGroup>(R.id.chipsCashPeriod)
        chips.check(PERIOD_CHIPS.entries.first { it.value == period.value }.key)
        chips.setOnCheckedStateChangeListener { _, ids ->
            val p = ids.firstOrNull()?.let { PERIOD_CHIPS[it] } ?: return@setOnCheckedStateChangeListener
            if (p == period.value) return@setOnCheckedStateChangeListener
            listLimit.value = com.innovation313.roshankhata.data.ListWindow.PAGE
            period.value = p
            rv.scrollToPosition(0)
        }

        observe()
    }

    /**
     * The last count in full (8 Nov 2026, the owner's test): a count is a record of what was physically counted, so it
     * is never deleted with the cashbook rows; a wrong one is corrected here, and the correction is written in Who did
     * what with the figure it replaced ([KhataDao.saveDayClose]).
     */
    private fun showCountSheet(c: DayClose) {
        lifecycleScope.launch {
            val by = dao.dayCloseUser(c.id)
            if (isFinishing || isDestroyed) return@launch
            val who = if (by == null || by == com.innovation313.roshankhata.data.Access.OWNER) getString(R.string.access_owner) else Format.name(by)
            val body = getString(
                R.string.dayclose_count_body, Format.dateTime(c.closedAt),
                Format.inText(Format.signedIfNegative(c.counted)), Format.inText(Format.signedIfNegative(c.expected)),
                Format.inText(Format.signedTotal(c.difference)), who
            ) + (c.note?.takeIf { it.isNotBlank() }?.let { "\n" + it } ?: "")
            MaterialAlertDialogBuilder(this@CashbookActivity)
                .setTitle(R.string.dayclose_count_title)
                .setMessage(body)
                .setPositiveButton(R.string.dayclose_count_correct) { _, _ -> correctCount(c) }
                .setNegativeButton(R.string.close, null)
                .show()
        }
    }

    /** Correct a count: the right figure and why. The same working day's row is replaced, its old figure kept in the log. */
    private fun correctCount(c: DayClose) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao, com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { correctCount(c) }) return
        val etCount = com.innovation313.roshankhata.ui.FormBox.style(EditText(this)).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
            id = View.generateViewId()
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_NEXT
            setText(Format.plain(c.counted))
        }
        val etWhy = com.innovation313.roshankhata.ui.FormBox.style(EditText(this)).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            id = View.generateViewId()
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
            filters = arrayOf(android.text.InputFilter.LengthFilter(300))
        }
        // The question stays above each box once it is filled (RK-117): a hint is gone with the first figure.
        fun label(words: Int, box: EditText) = TextView(this).apply {
            setText(words)
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@CashbookActivity, R.color.ink_soft))
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            labelFor = box.id
        }
        val form = com.innovation313.roshankhata.ui.FormBox.column(this,
            label(R.string.dayclose_correct_amount_hint, etCount), etCount, label(R.string.dayclose_correct_reason_hint, etWhy), etWhy)
        com.innovation313.roshankhata.ui.TextFit.relax(form)
        val opened = etCount.text.toString()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dayclose_count_correct)
            .setView(form)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save, null)
            .show().also { dialog ->
                com.innovation313.roshankhata.ui.KeyboardFollow.dialog(dialog)
                // "Corrected" is said once the figure is in the book, not before (17 Nov 2026, L003).
                com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(dialog) { commit ->
                    // A count typed below nought is refused and said, as the close form refuses it (21 Dec 2026 review,
                    // L2, BC-1575; the close form's BC-1411): a correction to "-500" showed a shortfall of 500 plus the expected.
                    if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(etCount.text.toString())) {
                        Toast.makeText(this, R.string.amount_no_minus, Toast.LENGTH_LONG).show()
                        etCount.requestFocus()
                        return@onSaveWrite
                    }
                    val figure = com.innovation313.roshankhata.data.Digits.parse(etCount.text)
                    if (figure == null || figure < 0.0) {
                        Toast.makeText(this, R.string.dayclose_need_count, Toast.LENGTH_SHORT).show()
                        etCount.requestFocus()
                        return@onSaveWrite
                    }
                    val why = etWhy.text.toString().trim()
                    if (why.isEmpty()) {
                        Toast.makeText(this, R.string.dayclose_correct_need_reason, Toast.LENGTH_LONG).show()
                        etWhy.requestFocus()
                        return@onSaveWrite
                    }
                    val note = listOfNotNull(why, c.note?.takeIf { it.isNotBlank() }).joinToString(" \u00b7 ")
                    // The correction keeps who closed the day; who corrected it goes in Who did what (L2, BC-1575).
                    commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ check(dao.correctDayClose(c.id, LineMath.round(figure), note)) { "the count is gone" } }) {
                        if (!isFinishing && !isDestroyed) Toast.makeText(this, R.string.dayclose_correct_saved, Toast.LENGTH_LONG).show()
                    })
                }
                com.innovation313.roshankhata.ui.FormGuard.guard(
                    activity = this,
                    dialog = dialog,
                    typed = { etCount.text.toString() != opened || etWhy.text.isNotBlank() }
                )
            }
    }

    /**
     * Galla milan (2 Oct): what the drawer should hold since the last count —
     * the last counted cash, plus cash in (cashbook income and khata receipts
     * marked Cash), minus cash out (expenses and khata payments marked Cash) —
     * against what the owner counts now. Entries with no payment method are
     * not guessed at; the help line says so.
     */
    private fun showDayClose() {
        // Reached without the button too (the closing notice's tap): a read-only phone closes no day (RK-138).
        if (com.innovation313.roshankhata.data.ViewerMode.refuse(this)) return
        lifecycleScope.launch {
            // The figures by the one shared rule (DayCloseMath.drawerByTheBooks, 29 Oct 2026): the computer's Home,
            // Cashbook and Close the day read the same, so no two screens can disagree on the drawer.
            val figures = DayCloseMath.drawerByTheBooks(dao)
            val last = figures.last
            val now = figures.now
            val cbIn = figures.cbIn
            val cbOut = figures.cbOut
            val kIn = figures.kIn
            val kOut = figures.kOut
            val cashIn = figures.cashIn
            val cashOut = figures.cashOut
            if (isFinishing || isDestroyed) return@launch

            val view = layoutInflater.inflate(R.layout.dialog_day_close, null)
            val etOpening = view.findViewById<EditText>(R.id.etOpening)
            val etCounted = view.findViewById<EditText>(R.id.etCounted)
            val etNote = view.findViewById<EditText>(R.id.etCloseNote)
            val noteLabel = view.findViewById<TextView>(R.id.tvCloseNoteLabel)
            val rows = view.findViewById<android.widget.LinearLayout>(R.id.breakdownRows)
            val tvDiff = view.findViewById<TextView>(R.id.tvDifference)
            val resultPanel = view.findViewById<View>(R.id.dayCloseResult)
            val resultMark = view.findViewById<com.innovation313.roshankhata.ui.ResultMark>(R.id.dayCloseMark)
            // Which answer is on show (match / short / over): the panel moves only when that changes, not at
            // every figure typed (3 Nov 2026, the owner's mockup "Close the day — the difference").
            var shownKind: com.innovation313.roshankhata.ui.ResultMark.Glyph? = null
            // Which stretch the figures cover, and what the first box is (2 Nov 2026, the owner's first close:
            // a blank "at the last count" box over figures that ran from the book's first entry).
            view.findViewById<TextView>(R.id.tvSince).text = if (last == null) getString(R.string.dayclose_since_first)
            else getString(R.string.dayclose_since_last, Format.dateTime(last.closedAt))
            if (last == null) view.findViewById<TextView>(R.id.tvOpeningLabel).setText(R.string.dayclose_opening_first)
            com.innovation313.roshankhata.ui.TextFit.relax(view)
            last?.let { etOpening.setText(Format.plain(it.counted)) }
            // A cashier counts blind (H4-13): what the books say, the opening and the difference are not shown to him. A drawer
            // that does not match still asks for its reason on Save, without saying by how much.
            val blind = !com.innovation313.roshankhata.data.BalancePrivacy.figuresOpen()
            if (blind) {
                rows.visibility = View.GONE
                if (last != null) listOf(R.id.tvOpeningLabel, R.id.etOpening, R.id.tvOpeningResult).forEach { view.findViewById<View>(it).visibility = View.GONE }
            }
            // The opening as the form itself puts it, read before anything typed comes back (22 Dec 2026, RK-125): a
            // rebuilt form took the restored typing as untouched, and Back threw it away unasked.
            val openedOpening = etOpening.text.toString()
            // A form rebuilt after a rotation or a killed process gets back what was typed in it (M90).
            closeRestore?.let { com.innovation313.roshankhata.ui.FormDraft.fill(listOf(etOpening, etCounted, etNote), it) }
            closeRestore = null
            closeDraft.open(0) { listOf(etOpening, etCounted, etNote) }

            // Both figures on the app's calculator pad (21 Oct): it types
            // into whichever of the two has the focus, so a drawer can be
            // counted note by note — "50×12+100×7" — and the note box keeps
            // the phone's keyboard. Read back with CalcPad.figure, which keeps
            // a counted zero (an empty drawer is a real count).
            com.innovation313.roshankhata.ui.CalcPad.bindAll(
                root = view,
                pad = view.findViewById(R.id.closeKeypad),
                fields = listOf(etOpening, etCounted),
                results = mapOf(
                    etOpening to view.findViewById<TextView>(R.id.tvOpeningResult),
                    etCounted to view.findViewById<TextView>(R.id.tvCountedResult)
                )
            )

            fun refresh() {
                val opening = com.innovation313.roshankhata.ui.CalcPad.figure(etOpening.text) ?: 0.0
                val expected = DayCloseMath.expected(opening, cashIn, cashOut)
                // The total keeps its sign (4 Nov 2026, the owner's photo: 9,000 − 5,000 − 20,000 read "Rs 16,000"; Format.money
                // drops the minus by design). Below zero it is a minus in red: the books say more went out than came in.
                if (!blind) breakdownRows(rows, listOf(Format.money(cbIn), Format.money(kIn), Format.money(cbOut), Format.money(kOut), Format.signedIfNegative(expected), Format.money(figures.otherOut)),
                    totalInk = if (Money.isNegative(expected)) R.color.red_gave_text else R.color.ink)
                val counted = com.innovation313.roshankhata.ui.CalcPad.figure(etCounted.text)
                if (blind) return
                if (counted == null) {
                    resultPanel.visibility = View.GONE
                    shownKind = null
                    noteLabel.setText(R.string.dayclose_note_hint)
                } else {
                    val d = DayCloseMath.difference(counted, expected)
                    // A difference needs its reason: the note box says so before Save is pressed (R155).
                    noteLabel.text = getString(if (kotlin.math.abs(d) >= com.innovation313.roshankhata.data.Money.halfCoin) R.string.z_variance_reason else R.string.dayclose_note_hint)
                    // Matches in green, short in red, more than the books in gold: the line the owner acts on,
                    // each on its own wash with its mark (a check, a minus, a plus).
                    val glyph = when {
                        Money.isPositive(d) -> com.innovation313.roshankhata.ui.ResultMark.Glyph.PLUS
                        Money.isPositive(-d) -> com.innovation313.roshankhata.ui.ResultMark.Glyph.MINUS
                        else -> com.innovation313.roshankhata.ui.ResultMark.Glyph.CHECK
                    }
                    val (words, colour, wash) = when (glyph) {
                        com.innovation313.roshankhata.ui.ResultMark.Glyph.PLUS ->
                            Triple(getString(R.string.dayclose_over, Format.moneyLtr(d)), R.color.gold_ink, R.color.wash_gold)
                        com.innovation313.roshankhata.ui.ResultMark.Glyph.MINUS ->
                            Triple(getString(R.string.dayclose_short, Format.moneyLtr(-d)), R.color.red_gave_text, R.color.wash_gave)
                        else -> Triple(getString(R.string.dayclose_match), R.color.green_got_text, R.color.wash_got)
                    }
                    val ink = androidx.core.content.ContextCompat.getColor(this@CashbookActivity, colour)
                    val washColour = androidx.core.content.ContextCompat.getColor(this@CashbookActivity, wash)
                    tvDiff.text = words
                    tvDiff.setTextColor(ink)
                    resultMark.show(glyph, ink, androidx.core.content.ContextCompat.getColor(this@CashbookActivity, R.color.surface))
                    if (glyph != shownKind) {
                        val first = resultPanel.visibility != View.VISIBLE
                        val from = resultPanel.backgroundTintList?.defaultColor ?: washColour
                        resultPanel.visibility = View.VISIBLE
                        if (first) {
                            // Through tintTo, which first stops a change of wash still running (the count cleared and
                            // typed again within it would have left the old wash under the new words).
                            com.innovation313.roshankhata.ui.MotionKit.tintTo(resultPanel, washColour, washColour)
                            com.innovation313.roshankhata.ui.MotionKit.fadeIn(resultPanel, duration = 160)
                        } else {
                            com.innovation313.roshankhata.ui.MotionKit.tintTo(resultPanel, from, washColour)
                            com.innovation313.roshankhata.ui.MotionKit.fadeIn(tvDiff, duration = 160)
                        }
                        shownKind = glyph
                    }
                }
            }
            val watcher = object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) = refresh()
            }
            etOpening.addTextChangedListener(watcher)
            etCounted.addTextChangedListener(watcher)
            refresh()

            MaterialAlertDialogBuilder(this@CashbookActivity)
                .setTitle(R.string.dayclose_title)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                // Save is wired after show() (23 Oct 2026, review R155): a builder's button closes the
                // dialog whatever its listener returns, so a refused save threw away both counted figures.
                .setPositiveButton(R.string.save, null)
                .show().also { dialog ->
                    com.innovation313.roshankhata.ui.CalcPad.dock(dialog, view, view.findViewById(R.id.closeKeypad))
                    com.innovation313.roshankhata.ui.KeyboardFollow.dialog(dialog)
                    // The pad types into the box with the focus: the count, once the opening is the last count's
                    // figure; the opening first only when there was no count to start from.
                    if (last != null) etCounted.requestFocus() else etOpening.requestFocus()
                    // Closed once the count is in the book (17 Nov 2026, L003): a failed write keeps both figures.
                    com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(dialog, closeDraft) { commit ->
                        // A count or an opening typed below nought is refused and said, never made positive or nought (BC-1411).
                        val minusBox = listOf(etOpening, etCounted).firstOrNull { com.innovation313.roshankhata.ui.Calc.typedBelowZero(it.text.toString()) }
                        if (minusBox != null) {
                            Toast.makeText(this@CashbookActivity, R.string.amount_no_minus, Toast.LENGTH_LONG).show()
                            minusBox.requestFocus()
                            return@onSaveWrite
                        }
                        val counted = com.innovation313.roshankhata.ui.CalcPad.figure(etCounted.text)
                        if (counted == null) {
                            Toast.makeText(this@CashbookActivity, R.string.dayclose_need_count, Toast.LENGTH_SHORT).show()
                            etCounted.requestFocus()
                            return@onSaveWrite
                        }
                        // A drawer that does not match the books needs its reason written down (POS Phase 4):
                        // a figure with no story is one nobody can answer for next week.
                        val openingNow = com.innovation313.roshankhata.ui.CalcPad.figure(etOpening.text) ?: 0.0
                        val expectedNow = DayCloseMath.expected(openingNow, cashIn, cashOut)
                        if (kotlin.math.abs(DayCloseMath.difference(counted, expectedNow)) >= com.innovation313.roshankhata.data.Money.halfCoin && etNote.text.toString().isBlank()) {
                            Toast.makeText(this@CashbookActivity, R.string.z_variance_reason, Toast.LENGTH_LONG).show()
                            // The box it wants sits below the whole pad: brought on screen and given the focus.
                            etNote.requestFocus()
                            (view as? android.widget.ScrollView)?.let { sv -> sv.post { sv.smoothScrollTo(0, noteLabel.top) } }
                            return@onSaveWrite
                        }
                        val close = DayClose(
                            // The working day: a drawer counted after midnight is the evening before's (23 Oct 2026).
                            day = DayCloseMath.businessDayOf(now),
                            opening = com.innovation313.roshankhata.ui.CalcPad.figure(etOpening.text) ?: 0.0,
                            cashIn = LineMath.round(cashIn),
                            cashOut = LineMath.round(cashOut),
                            counted = counted,
                            note = etNote.text.toString().trim().ifEmpty { null },
                            closedAt = now
                        )
                        commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ dao.saveDayClose(close) }))
                    }
                    // Back, a tap beside it or Cancel threw a counted drawer away in silence (5 Nov 2026, the supplier
                    // bill's flaw): a count, a note or a changed opening asks first; an untouched form closes at once.
                    // Save above is not touched: a refused save still keeps the form open.
                    com.innovation313.roshankhata.ui.FormGuard.guard(
                        activity = this@CashbookActivity,
                        dialog = dialog,
                        typed = {
                            etOpening.text.toString() != openedOpening || etCounted.text.isNotBlank() || etNote.text.isNotBlank()
                        }
                    )
                    dialog.setOnDismissListener { closeDraft.closed(this@CashbookActivity) }
                }
        }
    }

    /**
     * The books' sum as rows (2 Nov 2026, the owner's screenshot: five lines of words and figures run together).
     * Each line of `dayclose_breakdown` in the owner's language is one row — its words at the start, its figure
     * (the line's own %n$s) at the end, left to right — and the last line, the total, under a rule in bold. The
     * placeholders are found in the words, so a language that puts the figure first still reads right.
     */
    private fun breakdownRows(container: android.widget.LinearLayout, figures: List<String>, totalInk: Int = R.color.ink) {
        container.removeAllViews()
        val lines = getString(R.string.dayclose_breakdown).split("\n").filter { it.isNotBlank() }
        val ink = ContextCompat.getColor(this, R.color.ink)
        val dp = resources.displayMetrics.density
        lines.forEachIndexed { i, line ->
            val total = i == lines.lastIndex
            // "%1$s" in the words: "\$" keeps Kotlin from reading "$s" as a template.
            val mark = Regex("%(\\d)\\\$s").find(line)
            val figure = mark?.groupValues?.get(1)?.toIntOrNull()?.let { figures.getOrNull(it - 1) }.orEmpty()
            val words = (if (mark != null) line.removeRange(mark.range) else line).trim().replace(Regex("\\s{2,}"), " ")
            if (total) container.addView(View(this).apply {
                setBackgroundColor(ContextCompat.getColor(this@CashbookActivity, R.color.page_line))
            }, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.MATCH_PARENT, (1 * dp).toInt().coerceAtLeast(1)).apply {
                topMargin = (6 * dp).toInt(); bottomMargin = (6 * dp).toInt()
            })
            val row = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, (3 * dp).toInt(), 0, (3 * dp).toInt())
            }
            row.addView(TextView(this).apply {
                text = words
                textSize = if (total) 15f else 14f
                setTextColor(ink)
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                if (total) setTypeface(typeface, android.graphics.Typeface.BOLD)
            }, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(TextView(this).apply {
                text = figure
                textSize = if (total) 15f else 14f
                setTextColor(if (total) ContextCompat.getColor(this@CashbookActivity, totalInk) else ink)
                textDirection = View.TEXT_DIRECTION_LTR
                if (total) setTypeface(typeface, android.graphics.Typeface.BOLD)
            }, android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = (12 * dp).toInt()
            })
            container.addView(row)
        }
        com.innovation313.roshankhata.ui.TextFit.relax(container)
    }

    /**
     * The day report: since 3 Nov 2026 the day book (DayBookActivity), the same figures with the day's every entry
     * under them and any day stepped back to; it was a dialog of today's totals.
     */
    private fun showDayReport() {
        // The day's profit, expected cash and the till's difference are the shop's figures (23 Oct 2026, the review): the page
        // asks for the PIN by itself now (AccessUi.SCREENS, 22 Dec 2026), and asking here too asked a cashier twice.
        startActivity(android.content.Intent(this, DayBookActivity::class.java))
    }

    private val listLimit = kotlinx.coroutines.flow.MutableStateFlow(com.innovation313.roshankhata.data.ListWindow.PAGE)
    private var listShown = 0
    private var listAhead = 0

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observe() {
        lifecycleScope.launch {
            combine(listLimit, period) { n, p -> n to p }.flatMapLatest { (n, p) ->
                com.innovation313.roshankhata.data.CashTotals.observePage(dao, n, p)
            }.collectLatest { page ->
                listShown = page.read
                listAhead = page.ahead
                adapter.submit(page.rows)
                tvEmpty.setText(if (page.read == 0) R.string.no_cash_entries else R.string.no_entries_in_range)
                tvEmpty.visibility = if (page.rows.isEmpty()) View.VISIBLE else View.GONE
                paintPeriod()
            }
        }

        lifecycleScope.launch {
            // Every live row up to now, re-read on a change and each minute (CashTotals, D15-25, BC-1414): a row dated ahead counts
            // once its time comes.
            period.flatMapLatest { com.innovation313.roshankhata.data.CashTotals.observe(dao, period = it) }
                .collectLatest { totals = it; paintTotals() }
        }
    }

    /** Under the title: the days the figures and the list are of, always in sight; for the whole book, what the page is for. */
    private fun paintPeriod() {
        val now = System.currentTimeMillis()
        val from = com.innovation313.roshankhata.data.CashTotals.start(period.value, now)
        val (first, today) = Format.dateOnly(from ?: now) to Format.dateOnly(now)
        findViewById<TextView>(R.id.tvCashPeriod).text = when {
            from == null -> getString(R.string.cashbook_subtitle)
            first == today -> today
            else -> getString(R.string.range_label, first, today)
        }
    }

    /** The cashbook's three sums: dots for a cashier (H4-13, the owner's yes 22 Dec 2026); a tap asks a PIN for one look. */
    private fun paintTotals() {
        val (income, expense) = totals ?: return
        // Only a cashier's dots answer a tap; the owner's figures are plain text to a screen reader.
        for (t in listOf(tvIn, tvOut, tvNet)) (t.parent as View).isClickable = !com.innovation313.roshankhata.data.BalancePrivacy.figuresOpen()
        if (!com.innovation313.roshankhata.data.BalancePrivacy.figuresOpen()) {
            for (t in listOf(tvIn, tvOut, tvNet)) t.text = com.innovation313.roshankhata.data.BalancePrivacy.MASK_SHORT
            tvNet.setTextColor(ContextCompat.getColor(this, R.color.white))
            return
        }
        tvIn.text = Format.money(income)
        tvOut.text = Format.money(expense)

        // Net carried no sign at all: Format.money() takes abs()
        // on purpose, because everywhere else the direction is
        // already said by a label or a + / − beside it. Here it
        // was the whole meaning, so Rs 50,000 short read as
        // Rs 50,000 in hand. Sign and colour both now say which
        // way the book went. These are the period's sums, every way of paying and
        // every category (a walk-in's refund is money out): not the
        // profit's expenses (cashbookExpensesBetween leaves refunds out). D9, by design,
        // as the computer's Cashbook (CashbookPane) says them.
        val net = income - expense
        tvNet.text = Format.signedTotal(net)
        tvNet.setTextColor(ContextCompat.getColor(this, Format.signedTotalColourOnDark(net)))
    }

    /** The last count's line: its day, and the figure for who may read the shop's totals. */
    private fun paintLastClose() {
        if (!closeRead) return
        val c = shownClose
        val line = findViewById<TextView>(R.id.tvLastClose)
        line.isClickable = c != null
        line.text = if (c == null) getString(R.string.dayclose_never) else getString(
            R.string.dayclose_last, Format.dateOnly(c.closedAt),
            if (com.innovation313.roshankhata.data.BalancePrivacy.figuresOpen()) Format.inText(Format.signedIfNegative(c.counted))
            else com.innovation313.roshankhata.data.BalancePrivacy.MASK_SHORT
        )
    }

    private fun paintFigures() { paintTotals(); paintLastClose() }

    override fun onResume() {
        super.onResume()
        paintFigures()
        paintPeriod()
    }

    /** A cashier's look at the totals ends as the screen is left. */
    override fun onPause() {
        com.innovation313.roshankhata.data.BalancePrivacy.takeBack()
        super.onPause()
    }

    override fun onDestroy() {
        removeLock?.invoke()
        super.onDestroy()
    }

    /** In or out — asked first, because it changes what the entry means. */
    private fun showDirectionChoice() {
        if (com.innovation313.roshankhata.data.ViewerMode.refuse(this)) return
        // In on the "got" green, out on the "gave" red, with the same arrows
        // as the khata (10 Oct).
        val options = listOf(
            ChoiceSheet.Option(getString(R.string.cash_income), icon = R.drawable.ic_arrow_got,
                iconTint = R.color.bal_i_owe, tile = R.color.summary_give_bg),
            ChoiceSheet.Option(getString(R.string.cash_expense), icon = R.drawable.ic_arrow_gave,
                iconTint = R.color.bal_owed_to_me, tile = R.color.summary_get_bg)
        )
        ChoiceSheet.show(this, getString(R.string.add_cash_entry), options) { which ->
            showAddDialog(isIncome = which == 0)
        }
    }

    /**
     * Money in or out; with [editing], that line corrected (17 Nov 2026, audit L023: no form could change a written
     * line, not even its day) — its amount, category, note, day and time, way and reference, never which way it went
     * nor its picture (the row's own menu). [allowedBy] is the manager whose PIN let a cashier do it; the DAO checks it.
     */
    private fun showAddDialog(isIncome: Boolean, restore: List<String>? = null, editing: CashEntry? = null, allowedBy: String? = null) {
        val view = layoutInflater.inflate(R.layout.dialog_add_cash, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        val etAmount: EditText = view.findViewById(R.id.etCashAmount)
        val etCategory: AutoCompleteTextView = view.findViewById(R.id.etCashCategory)
        val etNote: EditText = view.findViewById(R.id.etCashNote)

        // How the money moved and its reference (29 Oct 2026): the add-entry form's chips, one per
        // PaymentMethod.ALL, Cash checked first; the reference box only beside a way that has one.
        val cgMethod: com.google.android.material.chip.ChipGroup = view.findViewById(R.id.cgCashMethod)
        val etRef: EditText = view.findViewById(R.id.etCashRef)
        val chipKeys = HashMap<Int, String>()
        PaymentMethod.ALL.forEach { key ->
            val chip = layoutInflater.inflate(R.layout.item_rate_list_chip, cgMethod, false) as com.google.android.material.chip.Chip
            chip.id = View.generateViewId()
            chip.text = PaymentMethod.labelOf(this, key)
            chipKeys[chip.id] = key
            cgMethod.addView(chip)
            if (key == (editing?.paymentMethod ?: if (editing == null) PaymentMethod.CASH else null)) cgMethod.check(chip.id)
        }
        fun chosenMethod(): String? = chipKeys[cgMethod.checkedChipId]
        restore?.let { t ->
            listOf(etAmount, etCategory, etNote, etRef).forEachIndexed { i, box -> t.getOrNull(i)?.let { box.setText(it) } }
            // The way it was paid, kept with the boxes (23 Nov 2026, audit L160: a turned screen put Cash back).
            keptMethod(t)?.let { key ->
                chipKeys.entries.firstOrNull { it.value == key }?.let { cgMethod.check(it.key) }
            }
        }
        editing?.let { e ->
            etAmount.setText(Format.plain(e.amount))
            etCategory.setKept(cashCategoryWord(e.category))
            etNote.setKept(e.note.orEmpty())
            etRef.setKept(e.paymentRef.orEmpty())
        }
        // A new line is kept for a rebuilt screen; a correction is not (reopened as new it would write a second line).
        if (editing == null) {
            cashFormIncome = isIncome
            cashFormTexts = { listOf(etAmount, etCategory, etNote, etRef).map { it.text.toString() } }
        }
        fun showRefBox() {
            etRef.visibility = if (PaymentRef.applies(chosenMethod())) View.VISIBLE else View.GONE
            view.findViewById<View>(R.id.tvCashRefLabel).visibility = etRef.visibility
        }
        // After the first check (lesson 4): the listener only follows the chip.
        cgMethod.setOnCheckedStateChangeListener { _, _ -> showRefBox() }
        showRefBox()

        // The app's own calculator pad for the amount (21 Oct), as on the
        // add-entry form; the category and note keep the phone's keyboard.
        com.innovation313.roshankhata.ui.CalcPad.bindAll(
            root = view,
            pad = view.findViewById(R.id.cashKeypad),
            fields = listOf(etAmount),
            results = mapOf(etAmount to view.findViewById<TextView>(R.id.tvCashAmountResult))
        )

        // The owner's own categories first, then our starting suggestions.
        // Their words for their business beat ours.
        lifecycleScope.launch {
            val used = dao.cashCategories()
            val defaults = resources.getStringArray(R.array.cash_categories).toList()
            val merged = (used.map { cashCategoryWord(it) } + defaults).distinct() // the counter's own in the owner's words (R6b-32)

            etCategory.setAdapter(
                ArrayAdapter(
                    this@CashbookActivity,
                    R.layout.item_dropdown_row,
                    merged
                )
            )
        }

        // When the cash actually moved. Defaults to now, which is right most of
        // the time, but the day's takings are often written up at closing.
        // The day and time picked, kept with the boxes (23 Nov 2026, audit L160: a turned screen put now back).
        var chosenTime = editing?.timestamp ?: keptTime(restore) ?: System.currentTimeMillis()
        var timePicked = keptPicked(restore)
        if (editing == null) {
            cashFormTexts = { keptForm(listOf(etAmount, etCategory, etNote, etRef).map { it.text.toString() }, chosenMethod(), chosenTime, timePicked) }
        }
        DateTimeField.attach(
            activity = this,
            button = view.findViewById(R.id.btnCashDate),
            initial = chosenTime
        ) { if (it != chosenTime) timePicked = true; chosenTime = it }

        // The receipt's picture (schema 43): one taken while the screen was rebuilt waits here for this form.
        val btnPhoto: com.google.android.material.button.MaterialButton = view.findViewById(R.id.btnCashPhoto)
        // A written line's picture is changed from its own menu, never from its correction.
        if (editing != null) btnPhoto.visibility = View.GONE
        photoButton = btnPhoto
        btnPhoto.setText(if (pendingPhoto != null) R.string.photo_attached else R.string.attach_photo)
        btnPhoto.setOnClickListener {
            if (pendingPhoto == null) { photoForRow = null; photoFlow.chooseSource(R.string.cash_photo); return@setOnClickListener }
            ChoiceSheet.show(this, getString(R.string.cash_photo), listOf(
                ChoiceSheet.photo(getString(R.string.view_photo)),
                ChoiceSheet.camera(getString(R.string.change_photo)),
                ChoiceSheet.delete(getString(R.string.remove_photo))
            )) { which ->
                when (which) {
                    0 -> pendingPhoto?.let { com.innovation313.roshankhata.ui.KeptPhoto.show(this, it, getString(R.string.cash_photo)) }
                    1 -> { photoForRow = null; photoFlow.chooseSource(R.string.cash_photo) }
                    else -> { com.innovation313.roshankhata.data.BillPhoto.delete(pendingPhoto); pendingPhoto = null; btnPhoto.setText(R.string.attach_photo) }
                }
            }
        }
        // Written with the row, or gone with the form: a picture no row points at is nothing but bytes.
        var written = false
        // The form as it opened (a correction opens on the line's own), to tell a change from a look. A form a rebuilt
        // screen filled again is held against the BLANK one (22 Dec 2026, RK-125): taking the restored typing as
        // untouched, Back closed it without asking.
        val openedTexts = openedBoxes(restore, listOf(etAmount, etCategory, etNote, etRef).map { it.text.toString() })
        val openedMethod = if (restore != null) PaymentMethod.CASH else chosenMethod()

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(if (isIncome) R.string.cash_income else R.string.cash_expense).let { t ->
                if (editing != null) getString(R.string.edit) dot t else t
            })
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .setOnDismissListener {
                if (!isChangingConfigurations && editing == null) { cashFormIncome = null; cashFormTexts = null }
                photoButton = null
                // A dismiss for the camera's sake never happens (the form stays behind it); a closed form's picture goes.
                if (!written && !isChangingConfigurations) { com.innovation313.roshankhata.data.BillPhoto.delete(pendingPhoto); pendingPhoto = null }
            }
            // Save is wired after show() (5 Nov 2026), as Close the day's: a builder's button closes the dialog
            // whatever its listener decides, so an amount or a category the form refused threw the rest away.
            .setPositiveButton(R.string.save, null)
            .show().also { form ->
                com.innovation313.roshankhata.ui.CalcPad.dock(form, view, view.findViewById(R.id.cashKeypad))
                com.innovation313.roshankhata.ui.KeyboardFollow.dialog(form)
                // Cursor in the first empty box; the amount keeps the app's pad (8 Nov 2026, focus rule).
                com.innovation313.roshankhata.ui.FormFocus.focusFirstEmpty(listOf(etAmount, etCategory, etNote), true, form.window)
                // The form closes once the row is in the book (17 Nov 2026, L003): a write that fails keeps it open.
                com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form, busy = { cashFormWriting = it }) { commit ->
                    val amount = Calc.evalMoney(etAmount.text.toString())
                    if (amount == null) {
                        Toast.makeText(this@CashbookActivity, if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(etAmount.text.toString())) R.string.amount_no_minus else R.string.enter_valid_amount, Toast.LENGTH_SHORT).show()
                        etAmount.requestFocus()
                        return@onSaveWrite
                    }

                    val category = etCategory.text.toString().trim()
                    if (category.isEmpty()) {
                        Toast.makeText(this@CashbookActivity, R.string.enter_category, Toast.LENGTH_SHORT).show()
                        etCategory.requestFocus()
                        return@onSaveWrite
                    }

                    // AppScope, not lifecycleScope — see AppScope's own comment.
                    // This dialog closes the instant Save is tapped and shows no
                    // progress, so a quick Back press right after could cancel the
                    // write before it landed, taking the typed amount, category,
                    // note and date with it.
                    // A correction (L023): its own write, checked again in the DAO with the gate and its row in Who did what.
                    if (editing != null) {
                        val corrected = editing.copy(
                            amount = amount,
                            // The counter's own words are kept as stored, never as the language's word for them.
                            category = if (category == cashCategoryWord(editing.category)) editing.category else category,
                            note = etNote.text.toString().trim().ifEmpty { null },
                            timestamp = chosenTime,
                            paymentMethod = chosenMethod(),
                            paymentRef = PaymentRef.clean(chosenMethod(), etRef.text.toString())
                        )
                        var refused: com.innovation313.roshankhata.data.CashEdit? = null
                        commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ refused = dao.editCashEntryAudited(corrected, allowedBy) }) {
                            if (!isFinishing && !isDestroyed) Toast.makeText(this@CashbookActivity, when (refused) {
                                null -> R.string.saved
                                com.innovation313.roshankhata.data.CashEdit.LINKED -> R.string.entry_linked_sale
                                com.innovation313.roshankhata.data.CashEdit.GONE -> R.string.save_failed_not_saved
                            }, Toast.LENGTH_SHORT).show()
                        })
                        return@onSaveWrite
                    }
                    // The picture goes with the row; the form lets go of it once the row is written, before the
                    // dialog's dismiss runs (a failed write keeps it with the form).
                    val photo = pendingPhoto
                    // What the form says at Save, read here on the main thread rather than inside the write.
                    val entry = CashEntry(
                        amount = amount,
                        isIncome = isIncome,
                        category = category,
                        note = etNote.text.toString().trim().ifEmpty { null },
                        timestamp = chosenTime,
                        paymentMethod = chosenMethod(),
                        paymentRef = PaymentRef.clean(chosenMethod(), etRef.text.toString()),
                        photoPath = photo
                    )
                    commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ dao.insertCashEntryAudited(entry) }) {
                        written = true
                        if (pendingPhoto == photo) pendingPhoto = null
                    })
                }
                // Back, a tap beside it or Cancel threw a typed amount (and the receipt's picture) away in silence
                // (5 Nov 2026, the supplier bill's flaw): the form opens blank, on Cash and now, and anything changed
                // from that — a picture waiting for Save included — asks first; an untouched form closes at once.
                com.innovation313.roshankhata.ui.FormGuard.guard(
                    activity = this@CashbookActivity,
                    dialog = form,
                    typed = {
                        listOf(etAmount, etCategory, etNote, etRef).map { it.text.toString() } != openedTexts ||
                            chosenMethod() != openedMethod || timePicked || (editing == null && pendingPhoto != null)
                    },
                    onDiscard = {
                        // The picture taken for this form goes with it, as the bill form's kept photo does.
                        com.innovation313.roshankhata.data.BillPhoto.delete(pendingPhoto)
                        pendingPhoto = null
                    }
                )
            }
    }

    /**
     * A picture that came back from the scanner, the camera or the gallery (schema 43): copied into the bills folder,
     * then the form's, or the row's it was taken for. [temp] is the camera's own working file, deleted once read.
     */
    private fun keepPhoto(uri: android.net.Uri, temp: java.io.File?) {
        val row = photoForRow
        photoForRow = null
        lifecycleScope.launch {
            val path = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.BillPhoto.save(this@CashbookActivity, uri) }
            temp?.delete()
            if (path == null) {
                Toast.makeText(this@CashbookActivity, R.string.bill_photo_failed, Toast.LENGTH_LONG).show()
                return@launch
            }
            if (row == null) {
                // Replacing the form's earlier pick: that one is nothing but bytes now.
                com.innovation313.roshankhata.data.BillPhoto.delete(pendingPhoto)
                pendingPhoto = path
                photoButton?.setText(R.string.photo_attached)
                return@launch
            }
            // A row already written: its new picture at once, the old one gone once nothing points at it.
            val app = applicationContext
            val done = AppScope.async {
                runCatching { com.innovation313.roshankhata.data.BillPhoto.purgingOrphans(app, dao) { dao.setCashPhotoPath(row, path) } }.isSuccess
            }.await()
            if (!done) com.innovation313.roshankhata.data.BillPhoto.delete(path)
            if (!isFinishing && !isDestroyed) Toast.makeText(this@CashbookActivity, if (done) R.string.photo_saved else R.string.photo_save_failed, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * A tap on a row (schema 43): its receipt's picture — seen, taken, changed or taken away — and the delete a long
     * press has always offered. A helper's read-only phone sees the picture and nothing that would change the row.
     */
    private fun showCashActions(entry: CashEntry) {
        val photo = entry.photoPath?.takeIf { it.isNotBlank() }
        val readOnly = com.innovation313.roshankhata.data.ViewerMode.isOn(this)
        val actions = ArrayList<Pair<ChoiceSheet.Option, () -> Unit>>()
        if (photo != null) actions += ChoiceSheet.photo(getString(R.string.view_photo)) to {
            com.innovation313.roshankhata.ui.KeptPhoto.show(this, photo, getString(R.string.cash_photo))
        }
        if (!readOnly) {
            actions += ChoiceSheet.camera(getString(if (photo == null) R.string.attach_photo else R.string.change_photo)) to {
                com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) { photoForRow = entry.id; photoFlow.chooseSource(R.string.cash_photo) }
            }
            if (photo != null) actions += ChoiceSheet.stop(getString(R.string.remove_photo)) to {
                com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) { removeRowPhoto(entry.id) }
            }
            actions += ChoiceSheet.edit(getString(R.string.edit)) to { editLine(entry) }
            actions += ChoiceSheet.delete(getString(R.string.delete)) to { confirmDelete(entry) }
        }
        if (actions.isEmpty()) return
        val title = listOf(cashCategoryWord(entry.category), Format.moneyLtr(entry.amount)).dotted()
        ChoiceSheet.show(this, title, actions.map { it.first }) { which -> actions.getOrNull(which)?.second?.invoke() }
    }

    /** The row's picture taken away; the file goes once no row of any shop on this phone points at it. */
    private fun removeRowPhoto(id: Long) {
        val app = applicationContext
        lifecycleScope.launch {
            val done = AppScope.async {
                runCatching { com.innovation313.roshankhata.data.BillPhoto.purgingOrphans(app, dao) { dao.setCashPhotoPath(id, null) } }.isSuccess
            }.await()
            if (done && !isFinishing && !isDestroyed) Toast.makeText(this@CashbookActivity, R.string.photo_removed, Toast.LENGTH_SHORT).show()
        }
    }

    /** The counter's own categories in the owner's language, the owner's as he typed them (the rows' rule). */
    private fun cashCategoryWord(category: String): String = when (category) {
        com.innovation313.roshankhata.data.CashCategory.SALE -> getString(R.string.cash_category_sale)
        com.innovation313.roshankhata.data.CashCategory.RETURN -> getString(R.string.cash_category_return)
        else -> category
    }

    /**
     * A written line corrected (17 Nov 2026, audit L023): a line a counter ticket or a return wrote is changed from
     * there, as its delete says; anyone else asks whoever may change the book (EDIT_BOOK, a manager's PIN for a cashier).
     */
    private fun editLine(entry: CashEntry) {
        lifecycleScope.launch {
            val owner = withContext(Dispatchers.IO) { runCatching { dao.cashOwner(entry.id) }.getOrNull() }
            if (isFinishing || isDestroyed) return@launch
            if (owner != null) {
                MaterialAlertDialogBuilder(this@CashbookActivity)
                    .setTitle(R.string.entry_linked_title)
                    .setMessage(if (owner == "return") R.string.entry_linked_return else R.string.entry_linked_sale)
                    .setPositiveButton(R.string.ok, null)
                    .show()
                return@launch
            }
            val p = com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK
            com.innovation313.roshankhata.ui.AccessUi.allowed(this@CashbookActivity, dao, p, com.innovation313.roshankhata.ui.AccessUi.what(this@CashbookActivity, p)) { by ->
                showAddDialog(entry.isIncome, editing = entry, allowedBy = by)
            }
        }
    }

    private fun confirmDelete(entry: CashEntry) {
        // A long press reaches this past the row's menu, which a read-only phone does not offer (RK-138).
        if (com.innovation313.roshankhata.data.ViewerMode.refuse(this)) return
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { confirmDelete(entry) }) return
        lifecycleScope.launch {
            // A line a counter ticket or a return wrote is changed from there (22 Oct 2026, the review: deleting
            // it here left the drawer expecting less while the ticket still read as paid).
            val owner = withContext(Dispatchers.IO) { runCatching { dao.cashOwner(entry.id) }.getOrNull() }
            if (isFinishing || isDestroyed) return@launch
            if (owner != null) {
                MaterialAlertDialogBuilder(this@CashbookActivity)
                    .setTitle(R.string.entry_linked_title)
                    .setMessage(if (owner == "return") R.string.entry_linked_return else R.string.entry_linked_sale)
                    .setPositiveButton(R.string.ok, null)
                    .show()
                return@launch
            }
            MaterialAlertDialogBuilder(this@CashbookActivity)
                .setTitle(R.string.delete_cash_entry)
                .setMessage(R.string.delete_cash_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete) { _, _ ->
                    lifecycleScope.launch {
                        // Checked again inside the delete's own transaction, with its audit row.
                        val done = AppScope.async { runCatching { dao.softDeleteOwnCashEntry(entry.id, auditAmount(entry.amount)) }.getOrNull() }.await()
                        Toast.makeText(
                            this@CashbookActivity,
                            // A failure is not a refusal (BC-3059): a full phone said "a counter sale wrote this entry".
                            when (done) { true -> R.string.moved_to_bin; false -> R.string.entry_linked_sale; null -> R.string.cash_delete_failed },
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                .show()
        }
    }

    companion object {
        /** Open Close the day at once (the closing automation's notification, 31 Oct 2026). */
        const val EXTRA_CLOSE_DAY = "close_day"
        private const val STATE_PHOTO_CAMERA = "photo_camera_path"
        private const val STATE_PHOTO_PENDING = "photo_pending"
        private const val STATE_PHOTO_ROW = "photo_row"
        private const val STATE_PERIOD = "cash_period"
        private val PERIOD_CHIPS = listOf(R.id.chipCashToday, R.id.chipCashWeek, R.id.chipCashMonth, R.id.chipCashAll)
            .zip(com.innovation313.roshankhata.data.CashTotals.PERIODS).toMap()
        private const val STATE_FORM_INCOME = "form_income"
        private const val STATE_FORM_TEXTS = "form_texts"

        /**
         * The money form as a rebuilt screen keeps it (23 Nov 2026, audit L160, BC-241): its four boxes (amount, category,
         * note, reference), then the way it was paid and the day and time picked — a turned screen put Cash and now back —
         * and whether the owner [picked] that day ("1") or it is only the moment the form opened ("").
         */
        internal fun keptForm(boxes: List<String>, method: String?, time: Long, picked: Boolean = false): List<String> =
            boxes + listOf(method.orEmpty(), time.toString(), if (picked) "1" else "")

        /** The way paid a kept form says, or null (none, or a form kept by an older build: four boxes only). */
        internal fun keptMethod(texts: List<String>?): String? = texts?.getOrNull(4)?.takeIf { it.isNotEmpty() }

        /** Whether the owner had picked that day himself; a form kept by an older build cannot say, and asks. */
        internal fun keptPicked(texts: List<String>?): Boolean = texts != null && texts.getOrNull(6) != ""

        /** The four boxes an open form is held against: blank for one a rebuilt screen filled again, else as they opened. */
        internal fun openedBoxes(restored: List<String>?, shown: List<String>): List<String> =
            if (restored != null) shown.map { "" } else shown

        /** The day and time a kept form says, or null. */
        internal fun keptTime(texts: List<String>?): Long? = texts?.getOrNull(5)?.toLongOrNull()
    }
}
