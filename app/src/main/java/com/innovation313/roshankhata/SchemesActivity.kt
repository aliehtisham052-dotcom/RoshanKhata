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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Calendar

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

        lifecycleScope.launch {
            dao.observeSchemes().combine(tick) { schemes, _ -> schemes }.collectLatest { schemes ->
                val suppliers = dao.suppliersOnce().associate { it.id to it.name }
                val rows = schemes.map { s ->
                    val byValue = s.measure == SchemeMath.BY_VALUE
                    val bought = dao.schemePurchased(byValue, s.startDate, s.endDate, s.partyId, s.company, s.unit)
                    val unpriced = if (byValue) dao.schemeUnpricedLines(s.startDate, s.endDate, s.partyId, s.company) else 0
                    Row(s, SchemeMath.progress(s, bought), unpriced, s.partyId?.let { suppliers[it] })
                }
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

    private fun amountText(s: Scheme, value: Double): String =
        if (s.measure == SchemeMath.BY_VALUE) Format.money(value) else Format.qty(value, s.unit)

    private fun rewardText(s: Scheme, slab: SchemeMath.Slab): String = when (s.rewardKind) {
        SchemeMath.PERCENT -> getString(R.string.scheme_reward_pct_value, Format.plain(slab.reward))
        SchemeMath.AMOUNT -> Format.money(slab.reward)
        else -> getString(R.string.scheme_reward_units_value, Format.plain(slab.reward))
    }

    private fun card(parent: LinearLayout, r: Row, now: Long): View {
        val s = r.scheme
        val p = r.progress
        val v = layoutInflater.inflate(R.layout.item_scheme, parent, false)
        v.findViewById<TextView>(R.id.tvSchemeName).text = s.name
        v.findViewById<TextView>(R.id.tvSchemeScope).text = listOfNotNull(
            r.supplier, s.company,
            getString(R.string.scheme_period, Format.dateOnly(s.startDate), Format.dateOnly(s.endDate))
        ).joinToString("  ·  ")
        v.findViewById<TextView>(R.id.tvSchemeBought).text = buildString {
            append(getString(R.string.scheme_bought, amountText(s, p.purchased)))
            // A bill line with no rate adds nothing to a value scheme: say so.
            if (r.unpriced > 0) append("\n").append(Digits.quantity(resources, R.plurals.scheme_unpriced, r.unpriced, r.unpriced))
        }
        v.findViewById<TextView>(R.id.tvSchemeNext).text = p.next?.let {
            getString(R.string.scheme_next, amountText(s, it.target), rewardText(s, it), amountText(s, p.toNext ?: 0.0))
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
                    if (s.claimedAmount == null) askClaim(s) else AppScope.launch { dao.setSchemeClaim(s.id, null, null) }
                }
                2 -> MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.scheme_delete)
                    .setMessage(getString(R.string.scheme_delete_confirm, s.name))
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
            setPadding(48, 16, 48, 0)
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
                    commit(com.innovation313.roshankhata.ui.FormGuard.Pending({ dao.setSchemeClaim(s.id, amount, System.currentTimeMillis()) }))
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

    private fun showForm(existing: Scheme?) {
        lifecycleScope.launch {
            val suppliers: List<Party> = dao.suppliersOnce()
            val view = layoutInflater.inflate(R.layout.dialog_scheme, null)
            com.innovation313.roshankhata.ui.TextFit.relax(view)
            val etName = view.findViewById<EditText>(R.id.etSchemeName)
            // A company's crop-season scheme is an agri shop's example; any
            // other trade is shown a festival offer instead (9 Oct).
            // "Syngenta Rabi 2026" only where the shop has Rabi/Kharif (31 Oct 2026: an Egyptian agri shop has none).
            if (!com.innovation313.roshankhata.data.TradeFeatures.seasons(this@SchemesActivity)) {
                etName.setHint(R.string.scheme_name_hint_general)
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
                etName.setText(s.name)
                etCompany.setText(s.company)
                rgMeasure.check(if (s.measure == SchemeMath.BY_QTY) R.id.rbQty else R.id.rbValue)
                etUnit.setText(UnitWords.label(s.unit))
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
                etNote.setText(s.note)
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
                    com.innovation313.roshankhata.ui.FormGuard.onSaveWrite(form) { commit ->
                        val name = etName.text.toString().trim()
                        val slabs = targets.indices.mapNotNull { i ->
                            val t = Digits.parse(targets[i].text.toString())
                            val r = Digits.parse(rewards[i].text.toString())
                            if (t != null && t > 0 && r != null && r > 0) t to r else null
                        }.sortedBy { it.first }
                        when {
                            name.isEmpty() -> {
                                Toast.makeText(this@SchemesActivity, R.string.scheme_need_name, Toast.LENGTH_SHORT).show()
                                etName.requestFocus()
                            }
                            slabs.isEmpty() -> {
                                Toast.makeText(this@SchemesActivity, R.string.scheme_need_slab, Toast.LENGTH_SHORT).show()
                                // The first slab's box that is missing: its target, else its reward.
                                val firstTarget = Digits.parse(targets[0].text.toString())
                                (if (firstTarget == null || firstTarget <= 0) targets[0] else rewards[0]).requestFocus()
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
                                    measure = if (byQty) SchemeMath.BY_QTY else SchemeMath.BY_VALUE,
                                    unit = if (byQty) UnitWords.canonical(etUnit.text.toString()) else null,
                                    rewardKind = when (rgReward.checkedRadioButtonId) {
                                        R.id.rbAmount -> SchemeMath.AMOUNT
                                        R.id.rbUnits -> SchemeMath.UNITS
                                        else -> SchemeMath.PERCENT
                                    },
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
