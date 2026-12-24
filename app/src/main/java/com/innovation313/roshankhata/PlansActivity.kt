package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.ui.BrandDatePickerDialog
import com.innovation313.roshankhata.ui.ChoiceSheet
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.ui.Calc

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.AutoCompleteTextView
import android.widget.EditText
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
import com.innovation313.roshankhata.data.Installment
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.PlanSchedule
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.PartyPick
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.PaymentPlan
import com.innovation313.roshankhata.data.PaymentRef
import com.innovation313.roshankhata.data.PlanRefused
import com.innovation313.roshankhata.data.PlanProgress
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.PlanAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Payment plans: an arrangement for clearing a debt in instalments.
 *
 * The rule this feature turns on: a plan is a PROMISE, not a debt. What the
 * party owes is already in the ledger, put there when the goods went out.
 * Creating a plan adds nothing to their balance, and recording a payment posts
 * exactly ONE ledger entry — never two. Double-counting here would have the
 * customer chased for money they never owed.
 */
class PlansActivity : BaseActivity() {

    private lateinit var adapter: PlanAdapter
    private lateinit var tvEmpty: TextView

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    private var parties: List<PartyWithBalance> = emptyList()

    /** The plan forms while open (M90, 8 Nov 2026): a new plan (which 0, arg = its next due day) and a payment (1, arg = the plan). */
    private val planDraft = com.innovation313.roshankhata.ui.FormDraft("plan_form")
    private var planReopen: com.innovation313.roshankhata.ui.FormDraft.Saved? = null
    private var planList: List<PlanProgress> = emptyList()

    /** What the open form holds besides its boxes: the account picked (a new plan), how the instalment came (a payment). */
    private var formParty: () -> Long? = { null }
    private var formMethod: () -> String? = { null }
    private var keptParty: Long? = null
    private var keptMethod: String? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        planDraft.save(outState)
        // A form not reopened yet (its customers are still being read) hands on what it was given.
        (formParty() ?: keptParty)?.let { outState.putLong(STATE_FORM_PARTY, it) }
        (formMethod() ?: keptMethod)?.let { outState.putString(STATE_FORM_METHOD, it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        planReopen = planDraft.saved(savedInstanceState)
        if (planReopen != null) {
            keptParty = savedInstanceState?.getLong(STATE_FORM_PARTY, -1L)?.takeIf { it > 0 }
            keptMethod = savedInstanceState?.getString(STATE_FORM_METHOD)
        }
        setContentView(R.layout.activity_plans)
        // How this works, the first time it opens on this phone (1 Nov 2026).
        com.innovation313.roshankhata.ui.FeatureIntro.showOnce(this, com.innovation313.roshankhata.ui.FeatureIntro.Topic.PLANS)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.FabDock.on(this, R.id.fabAddPlan, R.id.rvPlans)
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        tvEmpty = findViewById(R.id.tvNoPlans)
        // "After the harvest" is an agri shop's instalment; others read the
        // same help without it (9 Oct).
        if (!com.innovation313.roshankhata.data.TradeFeatures.seasons(this)) tvEmpty.setText(R.string.no_plans_general)

        adapter = PlanAdapter { plan -> showPlanActions(plan) }
        val rv: RecyclerView = findViewById(R.id.rvPlans)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        com.innovation313.roshankhata.ui.FabRest.on(this, R.id.fabAddPlan, R.id.rvPlans)
        findViewById<ExtendedFloatingActionButton>(R.id.fabAddPlan).setOnClickListener {
            showAddPlanDialog()
        }

        observe()
    }

    private fun observe() {
        lifecycleScope.launch {
            dao.observePlans().collectLatest { list ->
                adapter.submit(list)
                planList = list
                tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                reopenPlanForm()
            }
        }
        lifecycleScope.launch {
            dao.observePartiesWithBalance().collectLatest { parties = it; reopenPlanForm() }
        }
    }

    /** The form a rotation or a killed process closed comes back once what it needs is read. */
    private fun reopenPlanForm() {
        val r = planReopen ?: return
        if (isFinishing || isDestroyed) return
        if (r.which == 0 && parties.isNotEmpty()) { planReopen = null; showAddPlanDialog(r) }
        else if (r.which == 1) planList.firstOrNull { it.id == r.arg }?.let { planReopen = null; showRecordPaymentDialog(it, r) }
    }

    private fun showAddPlanDialog(restore: com.innovation313.roshankhata.ui.FormDraft.Saved? = null) {
        if (parties.isEmpty()) {
            Toast.makeText(this, R.string.select_party_first, Toast.LENGTH_LONG).show()
            return
        }

        val view = layoutInflater.inflate(R.layout.dialog_add_plan, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        val etParty: AutoCompleteTextView = view.findViewById(R.id.etPlanParty)
        val tvOwes: TextView = view.findViewById(R.id.tvPlanOwes)
        val etTotal: EditText = view.findViewById(R.id.etPlanTotal)
        val etInstallment: EditText = view.findViewById(R.id.etPlanInstallment)
        val btnDue: MaterialButton = view.findViewById(R.id.btnPlanDueDate)
        val etNote: EditText = view.findViewById(R.id.etPlanNote)

        // Total and instalment on the app's own calculator pad (21 Oct): one
        // pad, typing into whichever of the two has the focus.
        com.innovation313.roshankhata.ui.CalcPad.bindAll(
            root = view,
            pad = view.findViewById(R.id.planKeypad),
            fields = listOf(etTotal, etInstallment),
            results = mapOf(
                etTotal to view.findViewById<TextView>(R.id.tvPlanTotalResult),
                etInstallment to view.findViewById<TextView>(R.id.tvPlanInstallmentResult)
            )
        )

        // A plan clears a debt owed TO the shop, and its payments are written as money received (22 Dec 2026, RK-002): so
        // nobody the shop owes is offered. A customer who owes nothing yet is (a plan may be agreed before the sale is
        // written); a supplier only when he owes. The rows show the phone, and the picked row's id is what Save uses (RK-003).
        //
        // Show what they already owe, and offer it as the total — that is
        // almost always the figure being arranged, and retyping it invites a
        // typo that would make the plan disagree with the ledger.
        val partyBox = com.innovation313.roshankhata.ui.PartyBox(etParty, parties.filter { if (it.isCustomer) !Money.isNegative(it.balance) else Money.isPositive(it.balance) }, parties) { party ->
            if (Money.isPositive(party.balance)) {
                tvOwes.text = getString(R.string.plan_owes_now, Format.moneyLtr(party.balance))
                if (etTotal.text.isNullOrBlank()) etTotal.setText(Format.plain(party.balance))
            } else tvOwes.setText(R.string.plan_owes_nothing)
        }

        var nextDue: Long? = restore?.arg?.takeIf { it > 0 }
        if (restore != null) {
            com.innovation313.roshankhata.ui.FormDraft.fill(listOf(etParty, etTotal, etInstallment, etNote), restore.texts)
            nextDue?.let { btnDue.text = getString(R.string.due_date_set, Format.dateOnly(it)) }
            partyBox.keep(keptParty)
        }
        keptParty = null
        formParty = { partyBox.pickedId }
        planDraft.open(0, { nextDue ?: 0L }) { listOf(etParty, etTotal, etInstallment, etNote) }

        btnDue.setOnClickListener {
            val cal = Calendar.getInstance()
            BrandDatePickerDialog(
                this,
                { _, y, m, d ->
                    val picked = Calendar.getInstance().apply {
                        set(y, m, d, 0, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    nextDue = picked.timeInMillis
                    btnDue.text = getString(R.string.due_date_set, Format.dateOnly(picked.timeInMillis))
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_plan)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            // Save is wired after show() (5 Nov 2026), as Close the day's: a builder's button closes the dialog
            // whatever its listener decides, so a customer or total the form refused threw the rest away.
            .setPositiveButton(R.string.save, null)
            .show().also { form ->
                com.innovation313.roshankhata.ui.CalcPad.dock(form, view, view.findViewById(R.id.planKeypad))
                com.innovation313.roshankhata.ui.KeyboardFollow.dialog(form)
                com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form, planDraft, onFailed = { sayFailed(it) { (partyBox.found() as? PartyPick.Found.One)?.party?.balance ?: 0.0 } }) { commit ->
                    val party = when (val found = partyBox.found()) {
                        is PartyPick.Found.One -> found.party
                        is PartyPick.Found.Many -> {
                            refuseParty(etParty, getString(R.string.pick_which_party, Format.isolate(found.name)))
                            return@onSaveWrite
                        }
                        PartyPick.Found.None -> {
                            refuseParty(etParty, getString(R.string.select_party_first))
                            return@onSaveWrite
                        }
                    }
                    // Its payments lower what the party owes; one the shop owes would be pushed further from nought.
                    if (Money.isNegative(party.balance)) {
                        refuseParty(etParty, noDebtWords(party.balance))
                        return@onSaveWrite
                    }

                    val total = Calc.evalMoney(etTotal.text.toString())
                    if (total == null || total <= 0.0) {
                        Toast.makeText(this@PlansActivity, if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(etTotal.text.toString())) R.string.amount_no_minus else R.string.enter_valid_amount, Toast.LENGTH_SHORT).show()
                        etTotal.requestFocus()
                        return@onSaveWrite
                    }
                    // An instalment typed below nought is refused and said, never saved as no instalment (BC-1442; the computer's form, BC-1392).
                    if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(etInstallment.text.toString())) {
                        Toast.makeText(this@PlansActivity, R.string.amount_no_minus, Toast.LENGTH_LONG).show()
                        etInstallment.requestFocus()
                        return@onSaveWrite
                    }

                    // AppScope, not lifecycleScope — a quick Back press right
                    // after Save must not be able to cancel this plan before it
                    // reaches the disk. See AppScope's own comment.
                    // Note what is NOT happening here: no ledger entry. The
                    // debt is already recorded. This only writes the promise.
                    val plan = PaymentPlan(
                        partyId = party.id,
                        totalAmount = total,
                        installmentAmount = Calc.evalMoney(etInstallment.text.toString()),
                        nextDueDate = nextDue,
                        note = etNote.text.toString().trim().ifEmpty { null }
                    )
                    // A new plan asks whoever may change the book, as Windows' does (17 Nov 2026, the owner's yes); a
                    // cashier is asked a manager's PIN and the plan is written once it is given.
                    // Closed once the plan is in the book (17 Nov 2026, L003): a failed write keeps the form as typed.
                    com.innovation313.roshankhata.ui.AccessUi.edit(this@PlansActivity, dao) {
                        commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ dao.insertPlanAudited(plan) }))
                    }
                }
                // Back, a tap beside it or Cancel threw a typed plan away in silence (5 Nov 2026, the supplier
                // bill's flaw). The form opens blank: a customer, a figure, a day or a note asks first.
                form.setOnDismissListener {
                    planDraft.closed(this@PlansActivity)
                    if (!isChangingConfigurations) formParty = { null }
                }
                com.innovation313.roshankhata.ui.FormGuard.guard(
                    activity = this@PlansActivity,
                    dialog = form,
                    typed = {
                        etParty.text.isNotBlank() || etTotal.text.isNotBlank() || etInstallment.text.isNotBlank() ||
                            etNote.text.isNotBlank() || nextDue != null
                    }
                )
            }
    }

    /** The party box is refused: said, and the box given back. */
    private fun refuseParty(box: AutoCompleteTextView, words: String) {
        Toast.makeText(this, words, Toast.LENGTH_LONG).show()
        box.requestFocus()
    }

    /** Why no plan (or no payment on one) is written for a party with this [balance]. */
    private fun noDebtWords(balance: Double): String =
        if (Money.isNegative(balance)) getString(R.string.plan_you_owe_them, Format.moneyLtr(balance))
        else getString(R.string.plan_owes_nothing)

    /**
     * The book's own refusal in words (RK-002): the balance may have turned while the form was open (a payment by live
     * sync). [balance] is what the screen knows now. Any other failure is the app's "not saved".
     */
    private fun sayFailed(e: Throwable, balance: () -> Double) {
        if (e is PlanRefused && e.why == PlanRefused.Why.GONE) Toast.makeText(this, R.string.plan_changed_meanwhile, Toast.LENGTH_LONG).show()
        else if (e is PlanRefused) Toast.makeText(this, noDebtWords(if (e.why == PlanRefused.Why.OWES_NOTHING) 0.0 else balance()), Toast.LENGTH_LONG).show()
        else com.innovation313.roshankhata.data.AppFailures.report(e)
    }

    private fun showPlanActions(plan: PlanProgress) {
        // A read-only phone is offered nothing it cannot do (RK-138), as the cheques' menu.
        if (com.innovation313.roshankhata.data.ViewerMode.isOn(this)) return
        if (plan.isClosed) {
            val closed = buildList<Pair<ChoiceSheet.Option, () -> Unit>> {
                // Closed by a mis-tap or early, with money still to come: it can be opened again (RK-129).
                if (plan.leftToPay) add(ChoiceSheet.Option(getString(R.string.plan_reopen), icon = R.drawable.ic_swap,
                    iconTint = R.color.tile_insights_fg, tile = R.color.tile_insights_bg) to { reopenPlan(plan) })
                add(ChoiceSheet.delete(getString(R.string.delete_plan)) to { confirmDeletePlan(plan) })
            }
            ChoiceSheet.show(this, plan.partyName, closed.map { it.first }) { which -> closed[which].second() }
            return
        }

        // The next payment day can be changed or removed at any time (21 Oct 2026, the owner).
        val actions = buildList<Pair<ChoiceSheet.Option, () -> Unit>> {
            add(ChoiceSheet.Option(getString(R.string.record_payment), icon = R.drawable.ic_arrow_got,
                iconTint = R.color.bal_i_owe, tile = R.color.summary_give_bg) to { showRecordPaymentDialog(plan) })
            add(ChoiceSheet.Option(getString(R.string.plan_next_change), icon = R.drawable.ic_calendar,
                iconTint = R.color.tile_settings_fg, tile = R.color.tile_settings_bg) to {
                askNextDue(plan.id, plan.partyName, plan.nextDueDate ?: PlanSchedule.suggestNext(null))
            })
            if (plan.nextDueDate != null) add(ChoiceSheet.Option(getString(R.string.plan_next_clear)) to {
                AppScope.launch { dao.setPlanNextDueAudited(plan.id, null) }
                Unit
            })
            add(ChoiceSheet.done(getString(R.string.close_plan)) to { closePlan(plan) })
            add(ChoiceSheet.delete(getString(R.string.delete_plan)) to { confirmDeletePlan(plan) })
        }

        ChoiceSheet.show(this, getString(R.string.plan_actions), actions.map { it.first }) { which ->
            actions[which].second()
        }
    }

    /**
     * The plan's next payment day, picked by the owner: from the plan's actions, and
     * after each payment with the suggested day already chosen (PlanSchedule). Cancel
     * leaves the day as it was.
     */
    private fun askNextDue(planId: Long, partyName: String, start: Long) {
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        BrandDatePickerDialog(
            this,
            { _, y, m, d ->
                val picked = Calendar.getInstance().apply {
                    set(y, m, d, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                AppScope.launch {
                    dao.setPlanNextDueAudited(planId, picked)
                    withContext(Dispatchers.Main) {
                        if (!isFinishing && !isDestroyed) Toast.makeText(
                            this@PlansActivity, getString(R.string.plan_next_saved, Format.dateOnly(picked)), Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
        ).apply { setTitle(getString(R.string.plan_next_ask, Format.isolate(partyName))) }.show()
    }

    private fun showRecordPaymentDialog(plan: PlanProgress, restore: com.innovation313.roshankhata.ui.FormDraft.Saved? = null) {
        val view = layoutInflater.inflate(R.layout.dialog_add_entry, null)
        com.innovation313.roshankhata.ui.TextFit.relax(view)
        val etAmount: EditText = view.findViewById(R.id.etAmount)
        view.findViewById<android.widget.TextView>(R.id.tvAmountCurrency).text = com.innovation313.roshankhata.data.Currency.symbol
        val etNote: EditText = view.findViewById(R.id.etNote)
        // An instalment has no receipt of its own to sign (18 Oct).
        view.findViewById<android.view.View>(R.id.sigRow)?.visibility = android.view.View.GONE

        // This dialog is reused from the ledger; the fields that make no sense
        // for an instalment are hidden rather than left to confuse.
        view.findViewById<View>(R.id.cbQarzeHasna).visibility = View.GONE
        view.findViewById<View>(R.id.tvCashLentHelp).visibility = View.GONE
        view.findViewById<View>(R.id.rgRecovery).visibility = View.GONE
        view.findViewById<View>(R.id.tvRecoveryLabel).visibility = View.GONE
        view.findViewById<View>(R.id.etItemName).visibility = View.GONE
        view.findViewById<View>(R.id.etQuantity).visibility = View.GONE
        view.findViewById<View>(R.id.etUnit).visibility = View.GONE
        // Nothing here opens the details, so the row that offers to would be
        // a button that does nothing. It was already inert on this screen;
        // now that it sits outside step one it would also be the last thing
        // above Save, which is worse.
        view.findViewById<View>(R.id.btnMoreDetails).visibility = View.GONE
        // Bill photo and date are wired only by the ledger's entry screen; here
        // they would be chips that do nothing.
        view.findViewById<View>(R.id.btnAddBill).visibility = View.GONE
        view.findViewById<View>(R.id.btnEntryDate).visibility = View.GONE

        plan.installmentAmount?.let { etAmount.setText(Format.plain(it)) }

        // The note sits in step two, which nothing on this dialog opens, so
        // there was no way to write one (21 Oct). Step two is shown with the
        // note alone: everything else in it is the ledger's (goods, rate,
        // signature, qarz-e-hasna, recovery) and stays hidden here.
        val stepTwo = view.findViewById<android.view.ViewGroup>(R.id.stepTwo)
        for (i in 0 until stepTwo.childCount) {
            val child = stepTwo.getChildAt(i)
            child.visibility = if (child === etNote) View.VISIBLE else View.GONE
        }
        stepTwo.visibility = View.VISIBLE

        // How the instalment came (22 Dec 2026, RK-015): the entry form's own chips and reference box, Cash ticked
        // first. Every instalment was booked as drawer cash, so one sent by bank left Close the day short by it.
        view.findViewById<View>(R.id.paymentMethodSection).visibility = View.VISIBLE
        val cgMethod: com.google.android.material.chip.ChipGroup = view.findViewById(R.id.cgPaymentMethod)
        val etRef: EditText = view.findViewById(R.id.etPaymentRef)
        // One way is always ticked: an instalment with none would leave the drawer's count guessing.
        cgMethod.isSelectionRequired = true
        cgMethod.check(METHOD_CHIPS.entries.firstOrNull { it.value == keptMethod }?.key ?: R.id.chipCash)
        keptMethod = null
        fun chosenMethod(): String = METHOD_CHIPS[cgMethod.checkedChipId] ?: PaymentMethod.CASH
        formMethod = { chosenMethod() }
        fun showRefBox() {
            etRef.visibility = if (PaymentRef.applies(chosenMethod())) View.VISIBLE else View.GONE
            view.findViewById<View>(R.id.tvPaymentRefLabel).visibility = etRef.visibility
        }
        cgMethod.setOnCheckedStateChangeListener { _, _ -> showRefBox() }
        showRefBox()

        // The layout has always carried the calculator pad (entryKeypad) and
        // the backspace in the box, but nothing here bound them: the keys
        // were dead and the phone's keyboard came up instead (21 Oct). Bound
        // now as on the add-entry form; the note gets the phone's keyboard
        // and the pad steps aside for it.
        com.innovation313.roshankhata.ui.CalcPad.fitHeight(view.findViewById(R.id.entryKeypad))
        com.innovation313.roshankhata.ui.CalcPad.bindAll(
            root = view,
            pad = view.findViewById(R.id.entryKeypad),
            fields = listOf(etAmount),
            results = mapOf(etAmount to view.findViewById<TextView>(R.id.tvAmountResult))
        )
        // The amount as the form put it (the plan's instalment, or blank), to tell it from one the owner changed.
        val openedAmount = etAmount.text.toString()
        com.innovation313.roshankhata.ui.FormDraft.fill(listOf(etAmount, etNote, etRef), restore?.texts)
        planDraft.open(1, { plan.id }) { listOf(etAmount, etNote, etRef) }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.record_payment_title)
            .setMessage(getString(R.string.record_payment_help, Format.isolate(plan.partyName)))
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            // Save is wired after show() (5 Nov 2026), as Close the day's: a builder's button closes the dialog
            // whatever its listener decides, so a refused amount — or Cancel on the overpaying question — threw the
            // typed payment away.
            .setPositiveButton(R.string.save, null)
            .show().also { form ->
                com.innovation313.roshankhata.ui.CalcPad.fullScreen(form, view)
                com.innovation313.roshankhata.ui.KeyboardFollow.dialog(form)
                com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form, planDraft,
                    onFailed = { sayFailed(it) { parties.firstOrNull { p -> p.id == plan.partyId }?.balance ?: 0.0 } }) { commit ->
                    val amount = Calc.evalMoney(etAmount.text.toString())
                    if (amount == null) {
                        Toast.makeText(this@PlansActivity, if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(etAmount.text.toString())) R.string.amount_no_minus else R.string.enter_valid_amount, Toast.LENGTH_SHORT).show()
                        etAmount.requestFocus()
                        return@onSaveWrite
                    }

                    // Overpaying is allowed — people do hand over a round figure —
                    // but say so, because it may equally be a typo. Asked over the form:
                    // Cancel goes back to it as it was, "Proceed anyway" records and closes it.
                    if (Money.isPositive(amount - plan.remaining)) {
                        MaterialAlertDialogBuilder(this@PlansActivity)
                            .setTitle(R.string.record_payment_title)
                            .setMessage(
                                getString(
                                    R.string.plan_overpay_warning,
                                    Format.moneyLtr(plan.remaining)
                                )
                            )
                            .setNegativeButton(R.string.cancel, null)
                            .setPositiveButton(R.string.proceed_anyway) { _, _ ->
                                commit(paymentWrite(plan, amount, etNote.text.toString().trim(), chosenMethod(), etRef.text.toString()))
                            }
                            .show()
                        return@onSaveWrite
                    }
                    // Closed once the payment is in the book (17 Nov 2026, L003): a failed write keeps it typed.
                    commit(paymentWrite(plan, amount, etNote.text.toString().trim(), chosenMethod(), etRef.text.toString()))
                }
                // Back, a tap beside it or Cancel threw a typed payment away in silence (5 Nov 2026, the supplier
                // bill's flaw): a changed amount or a note asks first; the form as it opened closes at once.
                form.setOnDismissListener {
                    planDraft.closed(this@PlansActivity)
                    if (!isChangingConfigurations) formMethod = { null }
                }
                com.innovation313.roshankhata.ui.FormGuard.guard(
                    activity = this@PlansActivity,
                    dialog = form,
                    typed = { etAmount.text.toString() != openedAmount || etNote.text.isNotBlank() || etRef.text.isNotBlank() || chosenMethod() != PaymentMethod.CASH }
                )
            }
    }

    /**
     * ONE ledger entry, and one only. The instalment row exists to track the
     * arrangement; the ledger entry is the money. Writing the amount twice —
     * once as a payment, once as a ledger entry of its own — would halve the
     * customer's balance for money they paid once.
     */
    /**
     * The writes run on [AppScope] so a quick Back press right after Save
     * cannot cancel the payment before it reaches the disk — see AppScope's
     * own comment. The toast is different: it touches a screen the owner may
     * already have left, so it hops back to the main thread and is shown only
     * if this Activity is still the one on screen. The payment is recorded
     * either way; the toast is a courtesy, not a condition of saving.
     */
    /**
     * The payment's write, handed to the form's Save ([FormGuard.onSaveWrite], 17 Nov 2026): the form closes once it is
     * in the book. The entry, the instalment and the plan's closing are ONE transaction (21 Oct 2026, the critical
     * review): written one after another, a failure half way left a payment in the khata with no instalment, or an
     * instalment that closed nothing. Money coming IN from the customer: it reduces what they owe; once the agreed
     * total is met the plan closes rather than staying open with a full progress bar.
     */
    private fun paymentWrite(plan: PlanProgress, amount: Double, note: String, method: String, reference: String): com.innovation313.roshankhata.ui.FormGuard.Pending {
        val noteText = note.ifEmpty { getString(R.string.plan_note_prefix) }
        return com.innovation313.roshankhata.ui.FormGuard.Pending({
            dao.recordPlanPayment(
                planId = plan.id,
                partyId = plan.partyId,
                amount = amount,
                paidBefore = plan.paidSoFar,
                entryNote = noteText,
                note = note.ifEmpty { null },
                method = method,
                reference = PaymentRef.clean(method, reference)
            )
        }) {
            if (!isFinishing && !isDestroyed) {
                // Still open: the next payment day is asked, the suggestion already chosen (21 Oct 2026: the day
                // never moved on, and a plan paid on time read as late for ever).
                if (Money.isPositive(plan.totalAmount - plan.paidSoFar - amount)) askNextDue(plan.id, plan.partyName, PlanSchedule.suggestNext(plan.nextDueDate))
                Toast.makeText(this, R.string.payment_recorded, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Asked first with what is paid and left (22 Dec 2026, RK-129), as the computer asks: one mis-tap closed a plan at once. */
    private fun closePlan(plan: PlanProgress) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { closePlan(plan) }) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.close_plan)
            .setMessage(getString(R.string.plan_close_confirm, Format.moneyLtr(plan.paidSoFar), Format.moneyLtr(plan.remaining)))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.close_plan) { _, _ ->
                writeThen(R.string.plan_closed_msg) { dao.closePlanAudited(plan.id) }
            }
            .show()
    }

    /** A closed plan with money left, open again (RK-129): no money moves, the row says so itself. */
    private fun reopenPlan(plan: PlanProgress) {
        com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) { writeThen(null) { dao.reopenPlanAudited(plan.id) } }
    }

    /**
     * [write] on AppScope (a quick Back cannot cancel it), then [done] in words; a failed write was said already. False from the
     * book: the plan was closed, opened or deleted meanwhile, on the other device, and nothing was written (R2a-46, BC-3100).
     */
    private fun writeThen(done: Int?, write: suspend () -> Boolean) {
        lifecycleScope.launch {
            var changed = false
            if (!AppScope.written { changed = write() }) return@launch
            val said = if (changed) done else R.string.plan_changed_meanwhile
            if (said != null) Toast.makeText(this@PlansActivity, said, Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Deleting the arrangement does NOT unwind the payments. That money really
     * was received and really is in the ledger — removing it because a plan was
     * tidied away would be inventing a debt the customer already settled.
     */
    private fun confirmDeletePlan(plan: PlanProgress) {
        if (!com.innovation313.roshankhata.ui.AccessUi.may(this, dao) { confirmDeletePlan(plan) }) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_plan)
            .setMessage(R.string.delete_plan_confirm)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                writeThen(R.string.plan_deleted) { dao.deletePlanAudited(plan.id) }
            }
            .show()
    }

    private companion object {
        const val STATE_FORM_PARTY = "plan_form_party"
        const val STATE_FORM_METHOD = "plan_form_method"

        /** The entry form's chips (dialog_add_entry), one per PaymentMethod.ALL. */
        val METHOD_CHIPS = mapOf(
            R.id.chipCash to PaymentMethod.CASH,
            R.id.chipBank to PaymentMethod.BANK,
            R.id.chipCheque to PaymentMethod.CHEQUE,
            R.id.chipOnline to PaymentMethod.ONLINE,
            R.id.chipWallet to PaymentMethod.WALLET
        )
    }
}
