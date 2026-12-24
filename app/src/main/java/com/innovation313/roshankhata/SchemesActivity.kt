package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.data.quantity

import com.innovation313.roshankhata.ui.BrandDatePickerDialog
import com.innovation313.roshankhata.ui.ChoiceSheet
import com.innovation313.roshankhata.data.UnitWords
import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.Scheme
import com.innovation313.roshankhata.data.SchemeMath
import com.innovation313.roshankhata.data.DayMath
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.ScreenInsets
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.SchemeSlabs

/**
 * C1 (2 Oct): company schemes. Each card reads its purchases from the
 * supplier bills already in the app and shows how far along it is, what the
 * next slab needs, what has been earned, and — once the scheme has ended —
 * whether the claim is still due. A claim stays "due" until the owner records
 * what actually arrived. All arithmetic lives in [SchemeMath].
 */
class SchemesActivity : BaseActivity() {

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    /** Bumped on return: a bill added meanwhile must count at once. */
    private val tick = kotlinx.coroutines.flow.MutableStateFlow(0)

    override fun onResume() {
        super.onResume()
        tick.value = tick.value + 1
    }

    private class Row(val scheme: Scheme, val progress: SchemeMath.Progress, val unpriced: Int, val supplier: String?)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_schemes)
        ScreenInsets.on(this)

        val list = findViewById<LinearLayout>(R.id.schemeList)
        val empty = findViewById<TextView>(R.id.tvSchemesEmpty)
        val summary = findViewById<TextView>(R.id.tvSchemesSummary)
        findViewById<MaterialButton>(R.id.btnAddScheme).setOnClickListener { showForm(null) }
        savedInstanceState?.getStringArrayList(STATE_FORM)?.let { kept ->
            val id = savedInstanceState.getLong(STATE_FORM_ID)
            window.decorView.post { if (!isFinishing && !isDestroyed) reopenForm(id, kept) }
        }
        watch(list, empty, summary)
    }

    private var reading: kotlinx.coroutines.Job? = null

    private fun watch(list: LinearLayout, empty: TextView, summary: TextView) {
        // A read that failed is said, with a way to try again; a blank page read as "no schemes" (22 Dec 2026, BC-1870).
        val again = { watch(list, empty, summary) }
        reading?.cancel()
        reading = lifecycleScope.launch {
            dao.observeSchemes().combine(tick) { schemes, _ -> schemes }
                .catch { com.innovation313.roshankhata.ui.ReadFailed.say(this@SchemesActivity, it, again) }
                .collectLatest { schemes ->
                val rows = com.innovation313.roshankhata.ui.ReadFailed.read(this@SchemesActivity, again) {
                    val suppliers = dao.suppliersOnce().associate { it.id to it.name }
                    schemes.map { s ->
                        val byValue = s.measure == SchemeMath.BY_VALUE
                        val bought = dao.schemePurchased(byValue, s.startDate, s.endDate, s.partyId, s.company, s.unit)
                        val unpriced = if (byValue) dao.schemeUnpricedLines(s.startDate, s.endDate, s.partyId, s.company) else 0
                        Row(s, SchemeMath.progress(s, bought), unpriced, s.partyId?.let { suppliers[it] })
                    }
                } ?: return@collectLatest
                while (list.childCount > 1) list.removeViewAt(1)
                empty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
                val now = System.currentTimeMillis()
                val due = rows.count { SchemeMath.status(it.scheme, it.progress, now) == SchemeMath.Status.CLAIM_DUE }
                summary.text = if (due > 0) Digits.quantity(resources, R.plurals.schemes_claims_due, due, due)
                else getString(R.string.schemes_subtitle)
                rows.forEach { list.addView(card(list, it, now)) }
            }
        }
    }

    // ---------- The form kept when the screen is rebuilt (22 Dec 2026, BC-1861) ----------
    //
    // Every choice with the boxes, not the boxes alone: a form that came back with its supplier, dates or reward kind
    // set back to the defaults would be saved wrong. The choices first, in this order, then the boxes in reading order.

    /** The open form as it reads now, its choices then its boxes; null when none is open. */
    private var openForm: (() -> ArrayList<String>)? = null
    private var openFormId = 0L

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        openForm?.invoke()?.let {
            outState.putStringArrayList(STATE_FORM, it)
            outState.putLong(STATE_FORM_ID, openFormId)
        }
    }

    private fun reopenForm(id: Long, kept: List<String>) {
        if (id == 0L) { showForm(null, kept); return }
        // A correction asks its permission again, then comes back as it was typed.
        com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) {
            lifecycleScope.launch {
                dao.observeSchemes().first().firstOrNull { it.id == id }?.let { showForm(it, kept) }
            }
        }
    }

    private companion object {
        const val STATE_FORM = "scheme_form"
        const val STATE_FORM_ID = "scheme_form_id"
        /** Supplier, first day, last day, what is counted, the reward's kind. */
        const val KEPT_CHOICES = 5
    }

    private fun amountText(s: Scheme, value: Double): String =
        if (s.measure == SchemeMath.BY_VALUE) Format.moneyLtr(value) else Format.qty(value, s.unit)

    private fun rewardText(s: Scheme, slab: SchemeMath.Slab): String = when (s.rewardKind) {
        SchemeMath.PERCENT -> getString(R.string.scheme_reward_pct_value, Format.plain(slab.reward))
        SchemeMath.AMOUNT -> Format.moneyLtr(slab.reward)
        else -> getString(R.string.scheme_reward_units_value, Format.plain(slab.reward))
    }

    private fun card(parent: LinearLayout, r: Row, now: Long): View {
        val s = r.scheme
        val p = r.progress
        val v = layoutInflater.inflate(R.layout.item_scheme, parent, false)
        v.findViewById<TextView>(R.id.tvSchemeName).text = s.name
        v.findViewById<TextView>(R.id.tvSchemeScope).text = listOfNotNull(
            // Each part by its own direction: after a Latin supplier the Urdu dates came apart, the day far from its month.
            r.supplier?.let { Format.isolate(it) }, s.company?.let { Format.isolate(it) },
            Format.isolate(getString(R.string.scheme_period, Format.isolate(Format.dateOnly(s.startDate)), Format.isolate(Format.dateOnly(s.endDate))))
        ).dotted("  ·  ")
        v.findViewById<TextView>(R.id.tvSchemeBought).text = buildString {
            append(getString(R.string.scheme_bought, amountText(s, p.purchased)))
            // A bill line with no rate adds nothing to a value scheme: say so.
            if (r.unpriced > 0) append("\n").append(Digits.quantity(resources, R.plurals.scheme_unpriced, r.unpriced, r.unpriced))
        }
        v.findViewById<TextView>(R.id.tvSchemeNext).text = p.next?.let {
            getString(R.string.scheme_next, Format.isolate(amountText(s, it.target)), Format.isolate(rewardText(s, it)), Format.isolate(amountText(s, p.toNext ?: 0.0)))
        } ?: getString(R.string.scheme_top_reached)
        val achieved = p.achieved   // a local, for the smart cast (shared module)
        v.findViewById<TextView>(R.id.tvSchemeEarned).text = when {
            achieved == null -> getString(R.string.scheme_nothing_yet)
            s.rewardKind == SchemeMath.UNITS -> getString(R.string.scheme_earned, rewardText(s, achieved))
            else -> getString(R.string.scheme_earned, p.earned?.let { Format.moneyLtr(it) } ?: rewardText(s, achieved))
        }
        val status = SchemeMath.status(s, p, now)
        v.findViewById<TextView>(R.id.tvSchemeStatus).apply {
            text = when (status) {
                SchemeMath.Status.RUNNING -> getString(R.string.scheme_status_running)
                SchemeMath.Status.CLAIM_DUE -> getString(R.string.scheme_status_claim_due)
                SchemeMath.Status.CLAIMED -> getString(R.string.scheme_status_claimed, Format.moneyLtr(s.claimedAmount ?: 0.0))
                SchemeMath.Status.MISSED -> getString(R.string.scheme_status_missed)
            }
            setTextColor(ContextCompat.getColor(this@SchemesActivity,
                if (status == SchemeMath.Status.CLAIM_DUE) R.color.red_gave_text else R.color.text_muted))
        }
        v.setOnClickListener { showActions(s) }
        return v
    }

    private fun showActions(s: Scheme) {
        val options = listOf(
            ChoiceSheet.edit(getString(R.string.scheme_edit)),
            if (s.claimedAmount == null) ChoiceSheet.done(getString(R.string.scheme_mark_claimed))
            else ChoiceSheet.stop(getString(R.string.scheme_unmark_claimed)),
            ChoiceSheet.delete(getString(R.string.scheme_delete))
        )
        ChoiceSheet.show(this, s.name, options) { i ->
            when (i) {
                // A change to what is written asks a cashier for a manager's PIN, as the computer does (17 Nov 2026,
                // BC-223: here only the delete asked, so anyone at the till could edit, claim or unclaim a scheme).
                0 -> com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) { showForm(s) }
                1 -> com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) {
                    if (s.claimedAmount == null) askClaim(s) else askUnclaim(s)
                }
                2 -> MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.scheme_delete)
                    .setMessage(getString(R.string.scheme_delete_confirm, Format.isolate(s.name)))
                    .setNegativeButton(R.string.cancel, null)
                    // A scheme's delete is for whoever may change the book (21 Oct 2026, the critical review).
                    .setPositiveButton(R.string.scheme_delete) { _, _ ->
                        // edit(), not may(): may's retry must call may again, and gone() did not, so the
                        // manager's one approval stayed for the next change anywhere (22 Oct 2026, the review).
                        com.innovation313.roshankhata.ui.AccessUi.edit(this, dao) { AppScope.launch { dao.deleteScheme(s.id) } }
                    }
                    .show()
            }
        }
    }

    /** The amount that came is erased with the mark, so it is asked first, naming it (22 Dec 2026: one tap lost it). */
    private fun askUnclaim(s: Scheme) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.scheme_unmark_claimed)
            .setMessage(getString(R.string.scheme_unclaim_ask, Format.moneyLtr(s.claimedAmount ?: 0.0)))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.scheme_unmark_claimed) { _, _ -> AppScope.launch { dao.setSchemeClaimAudited(s.id, s.name, null) } }
            .show()
    }

    /** "Claim received" — what actually came (credit note, rebate, free bags' value). */
    private fun askClaim(s: Scheme) {
        val et = com.innovation313.roshankhata.ui.FormBox.style(EditText(this)).apply {
            hint = getString(R.string.scheme_claim_hint)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        // The claim on the app's calculator pad (21 Oct): a credit note and
        // the value of free bags are often added up on the spot. The running
        // total and the pad sit under the box; the body scrolls, as with the
        // pad it is taller than a short phone's dialog. Read with
        // CalcPad.figure: a claim that brought nothing (0) is still allowed.
        com.innovation313.roshankhata.ui.CalcPad.moneyBox(et)
        val result = com.innovation313.roshankhata.ui.CalcPad.resultLine(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val d = resources.displayMetrics.density
            setPadding((24 * d).toInt(), (8 * d).toInt(), (24 * d).toInt(), 0)
            addView(et)
            addView(result)
        }
        val pad = com.innovation313.roshankhata.ui.CalcPad.inflatePad(box)
        box.addView(pad)
        val body = android.widget.ScrollView(this).apply { addView(box) }
        com.innovation313.roshankhata.ui.CalcPad.bindAll(
            root = body, pad = pad, fields = listOf(et), results = mapOf(et to result)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.scheme_mark_claimed)
            .setView(body)
            .setNegativeButton(R.string.cancel, null)
            // Save is wired after show() (5 Nov 2026), as Close the day's: a builder's button closes the dialog
            // whatever its listener decides, so a figure the form could not read closed it with nothing saved.
            .setPositiveButton(R.string.save, null)
            .show().also { form ->
                com.innovation313.roshankhata.ui.CalcPad.dock(form, body, pad)
                com.innovation313.roshankhata.ui.KeyboardFollow.dialog(form)
                // Closed once the claim is in the book (17 Nov 2026, L003): a failed write keeps the figure.
                com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form) { commit ->
                    val amount = com.innovation313.roshankhata.ui.CalcPad.figure(et.text)
                    if (amount == null || amount < 0) {
                        Toast.makeText(this@SchemesActivity, if (com.innovation313.roshankhata.ui.Calc.typedBelowZero(et.text.toString())) R.string.amount_no_minus else R.string.scheme_claim_hint, Toast.LENGTH_SHORT).show()
                        et.requestFocus()
                        return@onSaveWrite
                    }
                    commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ dao.setSchemeClaimAudited(s.id, s.name, amount) }))
                }
                // Back, a tap beside it or Cancel threw a typed claim away in silence (5 Nov 2026, the supplier
                // bill's flaw). The box opens blank: a figure in it asks first.
                com.innovation313.roshankhata.ui.FormGuard.guard(
                    activity = this@SchemesActivity,
                    dialog = form,
                    typed = { et.text.isNotBlank() }
                )
            }
    }

    private fun showForm(existing: Scheme?, kept: List<String>? = null) {
        lifecycleScope.launch {
            val suppliers: List<Party> = dao.suppliersOnce()
            val view = layoutInflater.inflate(R.layout.dialog_scheme, null)
            com.innovation313.roshankhata.ui.TextFit.relax(view)
            val etName = view.findViewById<EditText>(R.id.etSchemeName)
            // A company's crop-season scheme is an agri shop's example; any
            // other trade is shown a festival offer instead (9 Oct).
            // "Syngenta Rabi 2026" only where the shop has Rabi/Kharif (31 Oct 2026: an Egyptian agri shop has none).
            if (!com.innovation313.roshankhata.data.TradeFeatures.seasons(this@SchemesActivity)) {
                view.findViewById<TextView>(R.id.tvSchemeNameLabel).setText(R.string.scheme_name_hint_general)
            }
            val btnSupplier = view.findViewById<MaterialButton>(R.id.btnSchemeSupplier)
            val etCompany = view.findViewById<EditText>(R.id.etSchemeCompany)
            val btnStart = view.findViewById<MaterialButton>(R.id.btnSchemeStart)
            val btnEnd = view.findViewById<MaterialButton>(R.id.btnSchemeEnd)
            val rgMeasure = view.findViewById<RadioGroup>(R.id.rgMeasure)
            val etUnit = view.findViewById<EditText>(R.id.etSchemeUnit)
            val rbPercent = view.findViewById<RadioButton>(R.id.rbPercent)
            val rgReward = view.findViewById<RadioGroup>(R.id.rgReward)
            val targets = listOf(R.id.etT1, R.id.etT2, R.id.etT3).map { view.findViewById<EditText>(it) }
            val rewards = listOf(R.id.etR1, R.id.etR2, R.id.etR3).map { view.findViewById<EditText>(it) }
            val etNote = view.findViewById<EditText>(R.id.etSchemeNote)

            var partyId: Long? = existing?.partyId
            var start = existing?.startDate ?: startOfDay(System.currentTimeMillis())
            var end = existing?.endDate ?: endOfDay(System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000)

            fun showSupplier() {
                btnSupplier.text = suppliers.firstOrNull { it.id == partyId }?.name ?: getString(R.string.scheme_any_supplier)
            }
            fun showDates() {
                // The words "From" and "To" are labels above the boxes now; the box holds only the day, on one line.
                btnStart.text = Format.dateOnly(start)
                btnEnd.text = Format.dateOnly(end)
            }
            // A percentage needs a rupee base: only offered on a value scheme.
            fun syncMeasure() {
                val byQty = rgMeasure.checkedRadioButtonId == R.id.rbQty
                etUnit.visibility = if (byQty) View.VISIBLE else View.GONE
                view.findViewById<View>(R.id.tvSchemeUnitLabel).visibility = etUnit.visibility
                rbPercent.isEnabled = !byQty
                if (byQty && rbPercent.isChecked) rgReward.check(R.id.rbAmount)
                // The boxes say what they hold: the target by value or quantity, the reward as % / amount / free units.
                val targetWord = getString(if (byQty) R.string.scheme_hint_target_qty else R.string.scheme_hint_target_value)
                val rewardWord = getString(when (rgReward.checkedRadioButtonId) {
                    R.id.rbAmount -> R.string.scheme_hint_reward_amount
                    R.id.rbUnits -> R.string.scheme_hint_reward_units
                    else -> R.string.scheme_hint_reward_pct
                })
                view.findViewById<TextView>(R.id.tvTargetCol).text = targetWord
                view.findViewById<TextView>(R.id.tvRewardCol).text = rewardWord
                targets.forEach { it.hint = targetWord }
                rewards.forEach { it.hint = rewardWord }
            }

            existing?.let { s ->
                com.innovation313.roshankhata.ui.BoxLimits.put(etName, s.name)
                com.innovation313.roshankhata.ui.BoxLimits.put(etCompany, s.company)
                rgMeasure.check(if (s.measure == SchemeMath.BY_QTY) R.id.rbQty else R.id.rbValue)
                com.innovation313.roshankhata.ui.BoxLimits.put(etUnit, UnitWords.label(s.unit))
                rgReward.check(when (s.rewardKind) {
                    SchemeMath.AMOUNT -> R.id.rbAmount
                    SchemeMath.UNITS -> R.id.rbUnits
                    else -> R.id.rbPercent
                })
                val slabs = listOf(s.target1 to s.reward1, s.target2 to s.reward2, s.target3 to s.reward3)
                slabs.forEachIndexed { i, (t, r) ->
                    t?.let { targets[i].setText(Format.plain(it)) }
                    r?.let { rewards[i].setText(Format.plain(it)) }
                }
                com.innovation313.roshankhata.ui.BoxLimits.put(etNote, s.note)
            }
            showSupplier(); showDates(); syncMeasure()
            rgMeasure.setOnCheckedChangeListener { _, _ -> syncMeasure() }
            rgReward.setOnCheckedChangeListener { _, _ -> syncMeasure() }
            btnSupplier.setOnClickListener {
                val choices = listOf(ChoiceSheet.buyers(getString(R.string.scheme_any_supplier))) +
                    suppliers.map { ChoiceSheet.Option(it.name, icon = R.drawable.ic_truck,
                        iconTint = R.color.tile_stock_fg, tile = R.color.tile_stock_bg) }
                val now = if (partyId == null) 0 else suppliers.indexOfFirst { it.id == partyId } + 1
                ChoiceSheet.show(this@SchemesActivity, getString(R.string.supplier), choices, now) { i ->
                    partyId = if (i == 0) null else suppliers[i - 1].id
                    showSupplier()
                }
            }
            btnStart.setOnClickListener { pickDate(start) { start = startOfDay(it); showDates() } }
            btnEnd.setOnClickListener { pickDate(end) { end = endOfDay(it); showDates() } }

            // The form as it opened (a new scheme's blanks and its 90 days, or the scheme as saved), to tell what
            // the owner changed from what he only looked at.
            val boxes = listOf(etName, etCompany, etUnit, etNote) + targets + rewards
            val openedTexts = boxes.map { it.text.toString() }
            val openedParty = partyId
            val openedStart = start
            val openedEnd = end
            val openedMeasure = rgMeasure.checkedRadioButtonId
            val openedReward = rgReward.checkedRadioButtonId

            // The reading order, for the keyboard's Next; the unit's box is passed over while it is hidden.
            com.innovation313.roshankhata.ui.FormFocus.chain(
                listOf(etName, etCompany, etUnit) + targets.indices.flatMap { listOf(targets[it], rewards[it]) } + etNote
            )
            etNote.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE

            fun measureKey() = if (rgMeasure.checkedRadioButtonId == R.id.rbQty) SchemeMath.BY_QTY else SchemeMath.BY_VALUE
            fun rewardKey() = when (rgReward.checkedRadioButtonId) {
                R.id.rbAmount -> SchemeMath.AMOUNT
                R.id.rbUnits -> SchemeMath.UNITS
                else -> SchemeMath.PERCENT
            }
            // What was typed before the screen was rebuilt, over the form as it opened: leaving still asks.
            if (kept != null && kept.size == KEPT_CHOICES + boxes.size) {
                partyId = kept[0].toLongOrNull()
                start = kept[1].toLongOrNull() ?: start
                end = kept[2].toLongOrNull() ?: end
                rgMeasure.check(if (kept[3] == SchemeMath.BY_QTY) R.id.rbQty else R.id.rbValue)
                rgReward.check(when (kept[4]) {
                    SchemeMath.AMOUNT -> R.id.rbAmount
                    SchemeMath.UNITS -> R.id.rbUnits
                    else -> R.id.rbPercent
                })
                boxes.forEachIndexed { i, box -> com.innovation313.roshankhata.ui.BoxLimits.put(box, kept[KEPT_CHOICES + i]) }
                showSupplier(); showDates(); syncMeasure()
            }
            val reading: () -> ArrayList<String> = {
                ArrayList(listOf(partyId?.toString().orEmpty(), start.toString(), end.toString(), measureKey(), rewardKey()) + boxes.map { it.text.toString() })
            }
            openForm = reading
            openFormId = existing?.id ?: 0L

            MaterialAlertDialogBuilder(this@SchemesActivity)
                .setTitle(if (existing == null) R.string.schemes_add else R.string.scheme_edit)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                // Save is wired after show() (5 Nov 2026), as Close the day's: a builder's button closes the dialog
                // whatever its listener decides, so a missing name, an empty slab or crossed dates threw the scheme away.
                .setPositiveButton(R.string.save, null)
                .show().also { form ->
                    com.innovation313.roshankhata.ui.KeyboardFollow.dialog(form)
                    // Closed once the scheme is in the book (17 Nov 2026, L003): a failed write keeps every box.
                    form.setOnDismissListener { if (openForm === reading) openForm = null }
                    com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form, busy = { on ->
                        // Being written: a screen rebuilt in this moment does not offer the same scheme again.
                        if (on) { if (openForm === reading) openForm = null } else if (form.isShowing) openForm = reading
                    }) { commit ->
                        val name = etName.text.toString().trim()
                        val levels = com.innovation313.roshankhata.ui.SchemeSlabs.read(
                            targets.map { it.text.toString() }, rewards.map { it.text.toString() }, percent = rewardKey() == SchemeMath.PERCENT
                        )
                        val slabs = levels.slabs
                        val fault = levels.fault
                        when {
                            name.isEmpty() -> {
                                Toast.makeText(this@SchemesActivity, R.string.scheme_need_name, Toast.LENGTH_SHORT).show()
                                etName.requestFocus()
                            }
                            // Half a level, or a percentage above 100: said on its own box (BC-1873).
                            fault != null -> {
                                val box = if (fault.why == SchemeSlabs.Why.TARGET_MISSING || fault.why == SchemeSlabs.Why.SAME_TARGET) targets[fault.level] else rewards[fault.level]
                                box.error = getString(
                                    when (fault.why) { SchemeSlabs.Why.PERCENT_OVER_100 -> R.string.percent_over_100; SchemeSlabs.Why.SAME_TARGET -> R.string.scheme_same_target; else -> R.string.fill_both_or_clear }
                                )
                                box.requestFocus()
                            }
                            slabs.isEmpty() -> {
                                Toast.makeText(this@SchemesActivity, R.string.scheme_need_slab, Toast.LENGTH_SHORT).show()
                                targets[0].requestFocus()
                            }
                            end < start -> {
                                Toast.makeText(this@SchemesActivity, R.string.scheme_bad_dates, Toast.LENGTH_SHORT).show()
                            }
                            else -> {
                                val byQty = rgMeasure.checkedRadioButtonId == R.id.rbQty
                                val scheme = Scheme(
                                    id = existing?.id ?: 0,
                                    name = name,
                                    partyId = partyId,
                                    company = etCompany.text.toString().trim().ifEmpty { null },
                                    startDate = start,
                                    endDate = end,
                                    measure = measureKey(),
                                    unit = if (byQty) UnitWords.canonical(etUnit.text.toString()) else null,
                                    rewardKind = rewardKey(),
                                    target1 = slabs[0].first, reward1 = slabs[0].second,
                                    target2 = slabs.getOrNull(1)?.first, reward2 = slabs.getOrNull(1)?.second,
                                    target3 = slabs.getOrNull(2)?.first, reward3 = slabs.getOrNull(2)?.second,
                                    claimedAmount = existing?.claimedAmount,
                                    claimedAt = existing?.claimedAt,
                                    note = etNote.text.toString().trim().ifEmpty { null },
                                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                                )
                                commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ dao.saveScheme(scheme) }))
                            }
                        }
                    }
                    // Back, a tap beside it or Cancel threw a typed scheme (or a correction) away in silence (5 Nov
                    // 2026, the supplier bill's flaw): any box, the supplier, the dates or a choice changed asks first.
                    com.innovation313.roshankhata.ui.FormGuard.guard(
                        activity = this@SchemesActivity,
                        dialog = form,
                        typed = {
                            boxes.map { it.text.toString() } != openedTexts || partyId != openedParty ||
                                start != openedStart || end != openedEnd ||
                                rgMeasure.checkedRadioButtonId != openedMeasure || rgReward.checkedRadioButtonId != openedReward
                        }
                    )
                }
        }
    }

    private fun pickDate(startAt: Long, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = startAt }
        BrandDatePickerDialog(this, { _, y, m, d ->
            onPicked(Calendar.getInstance().apply { clear(); set(y, m, d) }.timeInMillis)
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun startOfDay(t: Long): Long = DayMath.startOfDay(t)

    // The calendar day's last moment, not start + 24 hours (25 Nov 2026, BC-299): a day the clocks move is 23 or 25 hours.
    private fun endOfDay(t: Long): Long = com.innovation313.roshankhata.data.DaySpans.calendarDay(t).second - 1
}
