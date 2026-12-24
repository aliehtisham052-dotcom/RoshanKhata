package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.ui.BrandDatePickerDialog
import com.innovation313.roshankhata.ui.ChoiceSheet
import com.innovation313.roshankhata.data.Digits

import com.innovation313.roshankhata.ui.Calc

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.AutoCompleteTextView
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.written
import com.innovation313.roshankhata.data.Cheque
import com.innovation313.roshankhata.data.ChequeStatus
import com.innovation313.roshankhata.data.ChequeWithParty
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.PartyPick
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.ui.ChequeAdapter
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.setKept
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Cheque register.
 *
 * The central rule: a cheque is NOT money until it clears. It is held here,
 * outside the ledger, and only posted to the balance the moment the owner
 * confirms the funds actually arrived. Booking a cheque as payment on the day
 * it is handed over is how a bounced cheque quietly corrupts a ledger — the
 * balance says paid, the money never came, and it surfaces weeks later.
 */
class ChequesActivity : BaseActivity() {

    private lateinit var adapter: ChequeAdapter
    private lateinit var tvNoCheques: TextView
    private lateinit var tvDueSummary: TextView

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    private var parties: List<PartyWithBalance> = emptyList()

    /** The moment "due" is asked as of: again at each return (BC-3160), or a page left open overnight went by yesterday. */
    private val dueAsOf = kotlinx.coroutines.flow.MutableStateFlow(System.currentTimeMillis())

    override fun onStart() {
        super.onStart()
        dueAsOf.value = System.currentTimeMillis()
    }

    // ---------- The cheque's picture (schema 43, 4 Nov 2026) ----------
    //
    // A bill photo's rules, as the cashbook's receipts: the scanner, the camera or the gallery (BillScanFlow), the
    // picture kept in the bills folder (BillPhoto). On a new cheque's form it waits ([pendingPhoto]) until Save; a
    // cheque already written — pending, cleared, bounced (the bank's memo) or cancelled — changes it from its menu
    // ([photoForCheque]), the old picture going once nothing points at it.

    private var pendingPhoto: String? = null
    private var photoButton: MaterialButton? = null
    private var photoForCheque: Long? = null
    /** New-cheque forms closed so far: a picture still being saved when its form closed is not the next cheque's (BC-3155). */
    private var formsClosed = 0

    private val photoFlow = com.innovation313.roshankhata.ui.BillScanFlow(
        activity = this,
        onPhoto = { uri, temp -> keepPhoto(uri, temp) },
        onNothing = { photoForCheque = null }
    )

    /** A new cheque's form while it is open (M90, 8 Nov 2026): the boxes, the direction and the due day survive a rotation or a kill. */
    private val chequeDraft = com.innovation313.roshankhata.ui.FormDraft("cheque_form")
    private var chequeReopen: com.innovation313.roshankhata.ui.FormDraft.Saved? = null
    /** The account picked in the open form (22 Dec 2026, RK-003), kept beside its boxes for a rebuilt screen. */
    private var formParty: () -> Long? = { null }
    private var keptParty: Long? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        chequeDraft.save(outState)
        (formParty() ?: keptParty)?.let { outState.putLong(STATE_FORM_PARTY, it) }
        photoFlow.saveState(outState, STATE_PHOTO_CAMERA)
        // A new cheque being written keeps no picture for a rebuilt screen: it lands with its row (17 Nov 2026, L003).
        if (!chequeDraft.writing) pendingPhoto?.let { outState.putString(STATE_PHOTO_PENDING, it) }
        photoForCheque?.let { outState.putLong(STATE_PHOTO_CHEQUE, it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        photoFlow.restoreState(savedInstanceState, STATE_PHOTO_CAMERA)
        pendingPhoto = savedInstanceState?.getString(STATE_PHOTO_PENDING)
        photoForCheque = savedInstanceState?.getLong(STATE_PHOTO_CHEQUE, -1L)?.takeIf { it > 0 }
        chequeReopen = chequeDraft.saved(savedInstanceState)
        if (chequeReopen != null) keptParty = savedInstanceState?.getLong(STATE_FORM_PARTY, -1L)?.takeIf { it > 0 }
        setContentView(R.layout.activity_cheques)
        // How this works, the first time it opens on this phone (1 Nov 2026) — not when the cheque reminder
        // brought the owner here to see what is due: the sheet would stand between him and the list.
        if (!intent.getBooleanExtra(EXTRA_FROM_NOTICE, false))
            com.innovation313.roshankhata.ui.FeatureIntro.showOnce(this, com.innovation313.roshankhata.ui.FeatureIntro.Topic.CHEQUES)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.FabDock.on(this, R.id.fabAddCheque, R.id.rvCheques)
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        tvNoCheques = findViewById(R.id.tvNoCheques)
        tvDueSummary = findViewById(R.id.tvDueSummary)

        adapter = ChequeAdapter { cheque -> showChequeActions(cheque) }
        val rv: RecyclerView = findViewById(R.id.rvCheques)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        com.innovation313.roshankhata.ui.FabRest.on(this, R.id.fabAddCheque, R.id.rvCheques)
        findViewById<ExtendedFloatingActionButton>(R.id.fabAddCheque).setOnClickListener {
            showChequeDialog()
        }

        observe()
    }

    /** The three readings of this page; Try again takes their place, so no list is followed twice. */
    private var watching: kotlinx.coroutines.Job? = null

    private fun observe() {
        watching?.cancel()
        // A read that fails is said, with Try again (23 Dec 2026, BC-3150): uncaught, it closed the app.
        val failed: (Throwable) -> Unit = { com.innovation313.roshankhata.ui.ReadFailed.say(this@ChequesActivity, it) { observe() } }
        watching = lifecycleScope.launch {
        launch {
            dao.observeCheques().catch { failed(it) }.collectLatest { list ->
                adapter.submit(list)
                tvNoCheques.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
        }

        // The subtitle should describe what is actually on the screen.
        //
        // It used to count only cheques falling due and say "Nothing due yet"
        // otherwise — which read as nonsense once a cheque had been cleared.
        // There was nothing "yet" about it: the cheque was settled, and the
        // header was still talking as though something were pending.
        launch {
            combine(
                dao.observeCheques(),
                dueAsOf.flatMapLatest { dao.observeDueCheques(it) }
            ) { all, due -> all to due }
                .catch { failed(it) }
                .collectLatest { (all, due) ->
                    val pending = all.count { it.status == ChequeStatus.PENDING }

                    tvDueSummary.text = when {
                        all.isEmpty() -> getString(R.string.due_summary_empty)
                        // Received ones go to the bank; for one the shop gave, the money must be IN the bank
                        // (22 Dec 2026, RK-132: both were counted as "ready to bank").
                        due.issued > 0 -> Digits.string(resources, R.string.due_cheques_split, due.received, due.issued)
                        due.received > 0 -> Digits.quantity(resources,
                            R.plurals.due_summary, due.received, due.received
                        )
                        pending > 0 -> Digits.string(resources, R.string.due_summary_pending, pending)
                        else -> getString(R.string.due_summary_all_settled)
                    }
                }
        }

        launch {
            dao.observePartiesWithBalance().catch { failed(it) }.collectLatest {
                parties = it
                // The form that a rotation or a killed process closed comes back once the customers are known.
                chequeReopen?.takeIf { parties.isNotEmpty() && !isFinishing && !isDestroyed }?.let { r -> chequeReopen = null; showChequeDialog(null, r) }
            }
        }
        }
    }

    /**
     * One dialog for writing a cheque down and for correcting it.
     *
     * There was no way to correct one before: a wrong digit in the amount, a
     * mistyped cheque number, the wrong due date, and the only way out was to
     * delete the cheque and write it again. The fields are identical either
     * way, so the same dialog does both — [existing] null means a new cheque.
     */
    /** [allowedBy]: the manager whose PIN let a cashier correct [existing] (the DAO checks it, L023). */
    private fun showChequeDialog(existing: ChequeWithParty? = null, restore: com.innovation313.roshankhata.ui.FormDraft.Saved? = null, allowedBy: String? = null) {
        if (parties.isEmpty()) {
            Toast.makeText(this, R.string.select_party_first, Toast.LENGTH_LONG).show()
            return
        }

        val view = layoutInflater.inflate(R.layout.dialog_add_cheque, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        val etParty: AutoCompleteTextView = view.findViewById(R.id.etChequeParty)
        val rbReceived: RadioButton = view.findViewById(R.id.rbReceived)
        val rbIssued: RadioButton = view.findViewById(R.id.rbIssued)
        val etAmount: EditText = view.findViewById(R.id.etChequeAmount)
        val btnDate: MaterialButton = view.findViewById(R.id.btnPickDueDate)
        val etNumber: EditText = view.findViewById(R.id.etChequeNumber)
        val etBank: EditText = view.findViewById(R.id.etBankName)
        val etNote: EditText = view.findViewById(R.id.etChequeNote)

        // A new cheque's picture (schema 43); one written changes its picture from its menu.
        val btnPhoto: MaterialButton = view.findViewById(R.id.btnChequePhoto)
        var written = false
        if (existing == null) {
            btnPhoto.visibility = View.VISIBLE
            photoButton = btnPhoto
            btnPhoto.setText(if (pendingPhoto != null) R.string.photo_attached else R.string.attach_photo)
            btnPhoto.setOnClickListener {
                if (pendingPhoto == null) { photoForCheque = null; photoFlow.chooseSource(R.string.cheque_photo); return@setOnClickListener }
                ChoiceSheet.show(this, getString(R.string.cheque_photo), listOf(
                    ChoiceSheet.photo(getString(R.string.view_photo)),
                    ChoiceSheet.camera(getString(R.string.change_photo)),
                    ChoiceSheet.delete(getString(R.string.remove_photo))
                )) { which ->
                    when (which) {
                        0 -> pendingPhoto?.let { com.innovation313.roshankhata.ui.KeptPhoto.show(this, it, getString(R.string.cheque_photo)) }
                        1 -> { photoForCheque = null; photoFlow.chooseSource(R.string.cheque_photo) }
                        else -> { com.innovation313.roshankhata.data.BillPhoto.delete(pendingPhoto); pendingPhoto = null; btnPhoto.setText(R.string.attach_photo) }
                    }
                }
            }
        }

        // The app's own calculator pad for the amount (21 Oct), shown while
        // the amount has the focus; party, number, bank and note keep the
        // phone's keyboard.
        com.innovation313.roshankhata.ui.CalcPad.bindAll(
            root = view,
            pad = view.findViewById(R.id.chequeKeypad),
            fields = listOf(etAmount),
            results = mapOf(etAmount to view.findViewById<TextView>(R.id.tvChequeAmountResult))
        )

        // The rows show the phone, and the picked account's id is what Save uses, never the first of two men with one
        // name (22 Dec 2026, RK-003).
        val partyBox = com.innovation313.roshankhata.ui.PartyBox(etParty, parties, parties)

        // arg = the due day * 2 (0: none) + 1 when "received" (M90): the two choices a text box does not hold.
        var dueDate: Long? = existing?.dueDate ?: restore?.let { r -> (r.arg / 2).takeIf { it > 0 } }
        if (existing == null && restore != null) {
            com.innovation313.roshankhata.ui.FormDraft.fill(listOf(etParty, etAmount, etNumber, etBank, etNote), restore.texts)
            if (restore.arg % 2L == 0L) rbIssued.isChecked = true else rbReceived.isChecked = true
            dueDate?.let { btnDate.text = getString(R.string.due_date_set, Format.dateOnly(it)) }
            partyBox.keep(keptParty)
        }
        keptParty = null

        if (existing != null) {
            // setText(_, false) — filtering the dropdown to the name already
            // in the box would leave the owner one silent tap from an empty
            // list.
            etParty.setText(existing.partyName, false)
            // The cheque's own account, not the first of that name: a corrected bank name moves no cheque.
            partyBox.keep(existing.partyId)
            etAmount.setText(Format.plain(existing.amount))
            if (existing.isReceived) rbReceived.isChecked = true else rbIssued.isChecked = true
            etNumber.setKept(existing.chequeNumber.orEmpty())
            etBank.setKept(existing.bankName.orEmpty())
            etNote.setKept(existing.note.orEmpty())
            btnDate.text = getString(R.string.due_date_set, Format.dateOnly(existing.dueDate))
        }

        btnDate.setOnClickListener {
            // Open the picker on the date the cheque already carries, not on
            // today — correcting a date should start from the one being
            // corrected.
            val cal = Calendar.getInstance().apply { dueDate?.let { timeInMillis = it } }
            BrandDatePickerDialog(
                this,
                { _, year, month, day ->
                    val picked = Calendar.getInstance().apply {
                        set(year, month, day, 0, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    dueDate = picked.timeInMillis
                    btnDate.text = getString(
                        R.string.due_date_set,
                        Format.dateOnly(picked.timeInMillis)
                    )
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        // The form as it opened — blank and "received" for a new cheque, the cheque's own values for an edit — to
        // tell what the owner changed from what he only looked at.
        val opened = if (existing == null && restore != null) List(5) { "" } else listOf(etParty, etAmount, etNumber, etBank, etNote).map { it.text.toString() }
        val openedReceived = if (existing == null && restore != null) true else rbReceived.isChecked
        if (existing == null) formParty = { partyBox.pickedId }
        if (existing == null) chequeDraft.open(0, { (dueDate ?: 0L) * 2 + (if (rbReceived.isChecked) 1L else 0L) }) { listOf(etParty, etAmount, etNumber, etBank, etNote) }
        val openedDue = if (existing == null && restore != null) null else dueDate

        MaterialAlertDialogBuilder(this)
            .setTitle(if (existing == null) R.string.add_cheque else R.string.edit_cheque)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .setOnDismissListener {
                if (existing == null) {
                    chequeDraft.closed(this)
                    if (!isChangingConfigurations) formParty = { null }
                    photoButton = null
                    if (!isChangingConfigurations) formsClosed++
                    // A closed form's picture goes; one written went with its cheque.
                    if (!written && !isChangingConfigurations) { com.innovation313.roshankhata.data.BillPhoto.delete(pendingPhoto); pendingPhoto = null }
                }
            }
            // Save is wired after show() (5 Nov 2026), as Close the day's: a builder's button closes the dialog
            // whatever its listener decides, so a party, amount or day the form refused threw the rest away.
            .setPositiveButton(R.string.save, null)
            .show().also { form ->
                com.innovation313.roshankhata.ui.CalcPad.dock(form, view, view.findViewById(R.id.chequeKeypad))
                com.innovation313.roshankhata.ui.KeyboardFollow.dialog(form)
                // Cursor in the first empty box (8 Nov 2026, focus rule); the amount keeps the pad.
                com.innovation313.roshankhata.ui.FormFocus.focusFirstEmpty(listOf(etParty, etAmount, etNumber, etBank, etNote), true, form.window)
                // Closed once the cheque is in the book (17 Nov 2026, L003): a failed write keeps it typed, picture and all.
                com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form, chequeDraft) { commit ->
                    val found = partyBox.found()
                    if (found !is PartyPick.Found.One) {
                        Toast.makeText(
                            this@ChequesActivity,
                            if (found is PartyPick.Found.Many) getString(R.string.pick_which_party, Format.isolate(found.name))
                            else getString(R.string.select_party_first),
                            Toast.LENGTH_LONG
                        ).show()
                        etParty.requestFocus()
                        return@onSaveWrite
                    }
                    val party = found.party

                    val amount = Calc.evalMoney(etAmount.text.toString())
                    if (amount == null) {
                        Toast.makeText(this@ChequesActivity, if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(etAmount.text.toString())) R.string.amount_no_minus else R.string.enter_valid_amount, Toast.LENGTH_SHORT).show()
                        etAmount.requestFocus()
                        return@onSaveWrite
                    }

                    val due = dueDate
                    if (due == null) {
                        Toast.makeText(this@ChequesActivity, R.string.pick_date_first, Toast.LENGTH_LONG).show()
                        // Brought on screen: the button may sit under the pad or above the boxes being typed.
                        btnDate.requestRectangleOnScreen(android.graphics.Rect(0, 0, btnDate.width, btnDate.height), false)
                        return@onSaveWrite
                    }

                    val number = etNumber.text.toString().trim().ifEmpty { null }
                    val bank = etBank.text.toString().trim().ifEmpty { null }
                    val note = etNote.text.toString().trim().ifEmpty { null }
                    // Read here on the main thread, as the form stands at Save, not inside the write.
                    val received = rbReceived.isChecked
                    // A new cheque's picture goes with it; the form lets go of it once written, before the dismiss runs.
                    val photo = if (existing == null) pendingPhoto else null

                    // On AppScope through the form's Save: a quick Back press right after Save cannot cancel it.
                    var editRefused = false
                    commit(com.innovation313.roshankhata.ui.FormGuard.Pending({
                        if (existing == null) {
                            dao.insertChequeAudited(
                                Cheque(
                                    partyId = party.id,
                                    amount = amount,
                                    isReceived = received,
                                    chequeNumber = number,
                                    bankName = bank,
                                    dueDate = due,
                                    note = note,
                                    photoPath = photo
                                )
                            )
                        } else {
                            // Only while it is still pending, decided in the DAO with the gate and its row in Who did
                            // what (17 Nov 2026, L023, lesson 52); status, settledAt, its entry and createdAt stay.
                            editRefused = !dao.editPendingCheque(
                                Cheque(id = existing.id, partyId = party.id, amount = amount, isReceived = received,
                                    chequeNumber = number, bankName = bank, dueDate = due, note = note),
                                allowedBy
                            )
                        }
                    }) {
                        if (existing == null) { written = true; if (pendingPhoto == photo) pendingPhoto = null }
                        if (editRefused && !isFinishing && !isDestroyed) {
                            Toast.makeText(this@ChequesActivity, R.string.cheque_edit_not_pending, Toast.LENGTH_LONG).show()
                        }
                    })
                }
                // Back, a tap beside it or Cancel threw a typed cheque (or a correction) away in silence (5 Nov 2026,
                // the supplier bill's flaw): any box, the way, the day or a new cheque's waiting picture asks first.
                com.innovation313.roshankhata.ui.FormGuard.guard(
                    activity = this@ChequesActivity,
                    dialog = form,
                    typed = {
                        listOf(etParty, etAmount, etNumber, etBank, etNote).map { it.text.toString() } != opened ||
                            rbReceived.isChecked != openedReceived || dueDate != openedDue ||
                            (existing == null && pendingPhoto != null)
                    },
                    onDiscard = {
                        // A new cheque's picture goes with its form, as the bill form's kept photo does.
                        if (existing == null) {
                            com.innovation313.roshankhata.data.BillPhoto.delete(pendingPhoto)
                            pendingPhoto = null
                        }
                    }
                )
            }
    }

    private fun showChequeActions(cheque: ChequeWithParty) {
        // Its picture first (schema 43, 4 Nov 2026): seen, taken, changed or taken away, whatever the cheque's
        // state — a bounced cheque's picture, with the bank's memo, is the one most worth keeping. A helper's
        // read-only phone sees it and changes nothing.
        val readOnly = com.innovation313.roshankhata.data.ViewerMode.isOn(this)
        val photo = cheque.photoPath?.takeIf { it.isNotBlank() }
        val photoActions = ArrayList<Pair<ChoiceSheet.Option, () -> Unit>>()
        if (photo != null) photoActions += ChoiceSheet.photo(getString(R.string.view_photo)) to {
            com.innovation313.roshankhata.ui.KeptPhoto.show(this, photo, getString(R.string.cheque_photo))
        }
        if (!readOnly) {
            photoActions += ChoiceSheet.camera(getString(if (photo == null) R.string.attach_photo else R.string.change_photo)) to {
                com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) { photoForCheque = cheque.id; photoFlow.chooseSource(R.string.cheque_photo) }
            }
            if (photo != null) photoActions += ChoiceSheet.stop(getString(R.string.remove_photo)) to {
                com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) { removeChequePhoto(cheque.id) }
            }
        }
        val delete = ChoiceSheet.delete(getString(R.string.delete_cheque)) to {
            com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) { confirmDelete(cheque) }
        }

        if (cheque.status != ChequeStatus.PENDING) {
            // Bounced and cancelled never created a ledger entry — the cheque
            // simply stopped being expected — so putting one back to pending
            // moves no money and undoes a mis-tap cleanly. Cleared posted an
            // entry: taking that back is asked for by itself (B-10), with a PIN.
            val canReopen =
                cheque.status == ChequeStatus.BOUNCED || cheque.status == ChequeStatus.CANCELLED
            val settled = ArrayList<Pair<ChoiceSheet.Option, () -> Unit>>()
            if (canReopen && !readOnly) settled += ChoiceSheet.Option(getString(R.string.cheque_reopen), icon = R.drawable.ic_swap,
                iconTint = R.color.tile_insights_fg, tile = R.color.tile_insights_bg) to { reopen(cheque) }
            if (cheque.status == ChequeStatus.CLEARED && !readOnly) settled += ChoiceSheet.Option(getString(R.string.cheque_take_back), icon = R.drawable.ic_swap,
                iconTint = R.color.tile_insights_fg, tile = R.color.tile_insights_bg) to { askTakeBack(cheque) }
            settled += photoActions
            if (!readOnly) settled += delete
            if (settled.isEmpty()) return
            ChoiceSheet.show(this, cheque.partyName, settled.map { it.first }) { which -> settled.getOrNull(which)?.second?.invoke() }
            return
        }

        // Edit sits first, and only here. A pending cheque has posted nothing
        // to the ledger, so its details are still only a record of what was
        // written on paper and can be corrected freely. Once cleared, the
        // amount is also an entry in the books, and letting the two drift
        // apart would leave the cheque saying one thing and the khata another.
        val options = ArrayList<Pair<ChoiceSheet.Option, () -> Unit>>()
        if (!readOnly) {
            options += ChoiceSheet.edit(getString(R.string.edit_cheque)) to {
                com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK,
                    com.innovation313.roshankhata.ui.AccessUi.what(this, com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK)) { by ->
                    showChequeDialog(cheque, allowedBy = by)
                }
            }
            options += ChoiceSheet.done(getString(R.string.mark_cleared)) to { confirmCleared(cheque) }
            options += ChoiceSheet.Option(getString(R.string.mark_bounced), icon = R.drawable.ic_close,
                iconTint = R.color.bal_owed_to_me, tile = R.color.summary_get_bg) to { confirmBounced(cheque) }
            options += ChoiceSheet.stop(getString(R.string.mark_cancelled)) to { settle(cheque, ChequeStatus.CANCELLED, R.string.cheque_marked_cancelled) }
        }
        options += photoActions
        if (!readOnly) options += delete
        if (options.isEmpty()) return
        ChoiceSheet.show(this, getString(R.string.cheque_actions), options.map { it.first }) { which -> options.getOrNull(which)?.second?.invoke() }
    }

    /**
     * A picture back from the scanner, the camera or the gallery (schema 43): copied into the bills folder, then the
     * new cheque's form's, or the written cheque's it was taken for. [temp] is the camera's own file, deleted once read.
     */
    private fun keepPhoto(uri: android.net.Uri, temp: java.io.File?) {
        val chequeId = photoForCheque
        photoForCheque = null
        val closedBefore = formsClosed
        lifecycleScope.launch {
            val path = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.BillPhoto.save(this@ChequesActivity, uri) }
            temp?.delete()
            if (path == null) {
                Toast.makeText(this@ChequesActivity, R.string.bill_photo_failed, Toast.LENGTH_LONG).show()
                return@launch
            }
            if (chequeId == null) {
                // Its form is gone (none open, none about to be rebuilt): the picture goes with it.
                if (formsClosed != closedBefore || (photoButton == null && chequeReopen == null)) {
                    com.innovation313.roshankhata.data.BillPhoto.delete(path)
                    return@launch
                }
                com.innovation313.roshankhata.data.BillPhoto.delete(pendingPhoto)
                pendingPhoto = path
                photoButton?.setText(R.string.photo_attached)
                return@launch
            }
            val app = applicationContext
            val done = AppScope.async {
                runCatching { com.innovation313.roshankhata.data.BillPhoto.purgingOrphans(app, dao) { dao.setChequePhotoPath(chequeId, path) } }.isSuccess
            }.await()
            if (!done) com.innovation313.roshankhata.data.BillPhoto.delete(path)
            if (!isFinishing && !isDestroyed) Toast.makeText(this@ChequesActivity, if (done) R.string.photo_saved else R.string.photo_save_failed, Toast.LENGTH_SHORT).show()
        }
    }

    /** The cheque's picture taken away; the file goes once no row of any shop on this phone points at it. */
    private fun removeChequePhoto(id: Long) {
        val app = applicationContext
        lifecycleScope.launch {
            val done = AppScope.async {
                runCatching { com.innovation313.roshankhata.data.BillPhoto.purgingOrphans(app, dao) { dao.setChequePhotoPath(id, null) } }.isSuccess
            }.await()
            if (!isFinishing && !isDestroyed) Toast.makeText(this@ChequesActivity, if (done) R.string.photo_removed else R.string.save_failed_not_saved, Toast.LENGTH_SHORT).show()
        }
    }

    /** Asked first, as the computer asks (22 Dec 2026, RK-129): a tap on the last line of the menu removed the cheque unsaid. */
    private fun confirmDelete(cheque: ChequeWithParty) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_cheque)
            .setMessage(R.string.cheque_delete_confirm)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    val binned = AppScope.written {
                        dao.deleteChequeAudited(cheque.id)
                    }
                    // A failed write was said already ("not saved").
                    if (binned) Toast.makeText(this@ChequesActivity, R.string.moved_to_bin, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    /** Back to waiting. settledAt clears with the status — a pending cheque was never settled. */
    /** A clearing taken back (B-10): whoever may change the book, or a PIN; then which of the two it is, and what happens to the payment. */
    private fun askTakeBack(cheque: ChequeWithParty) {
        val p = com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK
        com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, p, com.innovation313.roshankhata.ui.AccessUi.what(this, p)) { by ->
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cheque_take_back)
                .setMessage(getString(R.string.cheque_take_back_message, Format.isolate(cheque.partyName), Format.moneyLtr(cheque.amount)))
                .setNeutralButton(R.string.cancel, null)
                .setNegativeButton(R.string.cheque_reopen) { _, _ -> takeBack(cheque, false, by) }
                .setPositiveButton(R.string.mark_bounced) { _, _ -> takeBack(cheque, true, by) }
                .show()
        }
    }

    private fun takeBack(cheque: ChequeWithParty, bounced: Boolean, by: String?) {
        // On AppScope, as the clearing is: Back cannot stop it half way. Nothing is written when the cheque moved on meanwhile.
        AppScope.launch {
            val done = dao.takeBackClearing(cheque.id, bounced, allowedBy = by)
            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) Toast.makeText(this@ChequesActivity,
                    if (done) R.string.cheque_taken_back else R.string.save_failed_not_saved, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun reopen(cheque: ChequeWithParty) {
        lifecycleScope.launch {
            // Only a bounced or cancelled cheque that never posted money goes back (25 Oct 2026, the audit).
            var done = false
            val written = AppScope.written { done = dao.settleCheque(cheque.id, null) }
            // Refused (it moved on meanwhile) is said (23 Dec 2026, BC-3153); a failed write was said already.
            if (written && !isFinishing && !isDestroyed) {
                Toast.makeText(this@ChequesActivity, if (done) R.string.cheque_reopened else R.string.save_failed_not_saved, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * The only path by which a cheque becomes money. Guarded by a confirmation
     * that says plainly what it will do, because it moves a real balance.
     */
    private fun confirmCleared(cheque: ChequeWithParty) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.mark_cleared)
            .setMessage(getString(R.string.cleared_confirm, Format.isolate(cheque.partyName)))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.mark_cleared) { _, _ ->
                // Its row stays where it is until the stamp has landed (3 Nov 2026, the owner's mockup).
                adapter.hold()
                postCleared(cheque)
            }
            .show()
    }

    /**
     * Runs on [AppScope] — this is the one cheque action that creates NEW
     * money (a ledger entry), unlike mark-bounced or mark-cancelled below,
     * which only change the cheque's own status and lose nothing if
     * interrupted. A quick Back press right after "Mark cleared" must not be
     * able to cancel the entry partway through. See AppScope's own comment.
     * The toast hops back to the main thread and is shown only if this
     * Activity is still the one on screen.
     */
    private fun postCleared(cheque: ChequeWithParty) {
        AppScope.launch {
            // A cheque received from a customer is money coming IN — it reduces
            // what they owe, so it is an "I Got". A cheque we issued is money
            // going OUT. Getting this backwards would invert the balance.
            val note = buildString {
                append(
                    getString(
                        R.string.cheque_note_prefix,
                        cheque.chequeNumber?.let { "#$it" }.orEmpty()
                    ).trim()
                )
                cheque.bankName?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
            }
            // The entry and the cheque's new status in ONE transaction, and only while it is still
            // pending (21 Oct 2026): two quick taps, or a tap after the computer's copy cleared it,
            // posted the money twice. Null: nothing was posted.
            var posted: Long? = null
            try {
                posted = dao.clearCheque(cheque.id, note)
            } finally {
                // Written: the CLEARED stamp lands on its row, then the list moves on. Not written (or a
                // failure, which AppScope's handler still reports): the list moves on at once.
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) {
                    if (!isFinishing && !isDestroyed) {
                        if (posted == null) adapter.releaseNow()
                        else {
                            adapter.stamp(cheque.id, ChequeStatus.CLEARED)
                            Toast.makeText(
                                this@ChequesActivity,
                                R.string.cheque_cleared_posted,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }
    }

    /**
     * A bounced cheque posts nothing. The debt was never paid — it simply
     * stayed owed, and the ledger already says so.
     */
    private fun confirmBounced(cheque: ChequeWithParty) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.mark_bounced)
            .setMessage(R.string.bounced_confirm)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.mark_bounced) { _, _ ->
                settle(cheque, ChequeStatus.BOUNCED, R.string.cheque_marked_bounced)
            }
            .show()
    }

    private fun settle(cheque: ChequeWithParty, status: Int, messageRes: Int) {
        // Its row stays where it is until the stamp has landed (3 Nov 2026, the owner's mockup).
        adapter.hold()
        lifecycleScope.launch {
            // Only while it is still pending (25 Oct 2026, the audit): a cheque the computer cleared
            // meanwhile is never marked bounced here, so its payment cannot be posted twice.
            var done = false
            try {
                AppScope.written { done = dao.settleCheque(cheque.id, status) }
            } finally {
                if (!isDestroyed) {
                    if (done) {
                        adapter.stamp(cheque.id, status)
                        Toast.makeText(this@ChequesActivity, messageRes, Toast.LENGTH_SHORT).show()
                    } else adapter.releaseNow()
                }
            }
        }
    }

    companion object {
        /** Set by the Cheque reminders automation's notice (AutomationWorker): the screen opens straight on the list. */
        const val EXTRA_FROM_NOTICE = "from_notice"
        private const val STATE_FORM_PARTY = "cheque_form_party"
        private const val STATE_PHOTO_CAMERA = "photo_camera_path"
        private const val STATE_PHOTO_PENDING = "photo_pending"
        private const val STATE_PHOTO_CHEQUE = "photo_cheque"
    }
}
