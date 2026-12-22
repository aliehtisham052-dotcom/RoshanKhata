package com.innovation313.roshankhata.ui

import android.app.Activity
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.LifecycleCoroutineScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.AppFailures
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.EntryItem
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.LineMath
import kotlinx.coroutines.launch

/**
 * C2 (2 Oct): send part of a batch back to the supplier before it expires.
 *
 * Recorded as what it is in the books: goods GIVEN to the supplier, on the
 * supplier's own khata, with the line tagged to this exact batch. That one
 * entry does both jobs the existing arithmetic already understands — the
 * batch's stock drops (sales and returns both leave the shelf as "given"
 * lines), and what the shop owes the supplier drops by the credit value. No
 * second stock rule was added; Sales Insights count customers only, so a
 * return is never mistaken for a sale.
 */
object BatchReturnDialog {

    /** More typed than the batch still holds, found as the return is written (another till or device sold some meanwhile). */
    private class MoreThanLeft : IllegalStateException("more than is left of the batch")

    /**
     * It lowers what the shop owes and takes goods off the shelf, so a cashier needs a manager's PIN here as on the
     * computer (22 Dec 2026, BC-1867: the phone asked nothing). [keep] holds what is typed for a rebuilt screen;
     * [typed] is that text put back.
     */
    fun show(
        activity: Activity, scope: LifecycleCoroutineScope, dao: KhataDao, billItemId: Long,
        keep: FormDraft? = null, typed: FormDraft.Saved? = null
    ) = AccessUi.edit(activity, dao) { form(activity, scope, dao, billItemId, keep, typed) }

    private fun form(
        activity: Activity, scope: LifecycleCoroutineScope, dao: KhataDao, billItemId: Long,
        keep: FormDraft?, typed: FormDraft.Saved?
    ) {
        scope.launch {
            val item = dao.getBillItem(billItemId) ?: return@launch
            val bill = dao.getBill(item.billId) ?: return@launch
            val supplier = dao.getParty(bill.partyId)
            // What is left by the one rule (Marhala 3), in the bill line's own unit: the return is written in it,
            // at the bill's rate. A line no product is linked to counts its own tagged movements too.
            val remaining = com.innovation313.roshankhata.data.Fefo.leftInBillUnit(dao, item.id) ?: item.quantity
            if (activity.isFinishing || activity.isDestroyed) return@launch
            if (remaining <= 0.0) {
                Toast.makeText(activity, R.string.return_nothing_left, Toast.LENGTH_SHORT).show()
                return@launch
            }

            val view = activity.layoutInflater.inflate(R.layout.dialog_batch_return, null)
            com.innovation313.roshankhata.ui.TextFit.relax(view)
            val etQty = view.findViewById<EditText>(R.id.etReturnQty)
            val etRate = view.findViewById<EditText>(R.id.etReturnRate)
            val tvTotal = view.findViewById<TextView>(R.id.tvReturnTotal)
            view.findViewById<TextView>(R.id.tvReturnInfo).text = activity.getString(
                R.string.return_info, item.productName, item.batchNumber ?: "—",
                Format.qty(remaining, item.unit), supplier?.name ?: "—"
            )
            etQty.setText(Format.plain(remaining))
            item.rate?.let { etRate.setText(Format.plain(it)) }
            val boxes = listOf(etQty, etRate)
            val opened = boxes.map { it.text.toString() }
            typed?.let { FormDraft.fill(boxes, it.texts) }

            fun total(): Double? {
                val q = Digits.parse(etQty.text.toString()) ?: return null
                val r = Digits.parse(etRate.text.toString()) ?: return null
                return LineMath.lineTotal(q, r)
            }
            fun refresh() {
                tvTotal.text = total()?.let { activity.getString(R.string.return_total, Format.moneyLtr(it)) }.orEmpty()
            }
            val watcher = object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) = refresh()
            }
            etQty.addTextChangedListener(watcher)
            etRate.addTextChangedListener(watcher)
            refresh()

            MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.return_title)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .show().also { dlg ->
                    KeyboardFollow.dialog(dlg)
                    keep?.open(0, arg = { billItemId }) { boxes }
                    dlg.setOnDismissListener { keep?.closed(activity) }
                    FormFocus.chain(boxes)
                    etRate.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    FormGuard.guard(activity, dlg, typed = { boxes.map { it.text.toString() } != opened })
                    // A refused value keeps the form open with what was typed (8 Nov 2026 review, m93), and so does a
                    // write that fails (22 Dec 2026, BC-1862): it closes once the return is in the book.
                    FormGuard.onSaveWrite(dlg, keep, onFailed = { e ->
                        if (e is MoreThanLeft) Toast.makeText(activity, R.string.return_bad_qty, Toast.LENGTH_LONG).show()
                        else AppFailures.report(e)
                    }) { commit ->
                        val q = Digits.parse(etQty.text.toString())
                        val r = Digits.parse(etRate.text.toString())
                        val amount = total()
                        when {
                            q == null || q <= 0.0 || q > remaining + 1e-9 ->
                                Toast.makeText(activity, R.string.return_bad_qty, Toast.LENGTH_SHORT).show()
                            r == null || r <= 0.0 || amount == null || amount <= 0.0 ->
                                Toast.makeText(activity, R.string.return_bad_rate, Toast.LENGTH_SHORT).show()
                            else -> commit(FormGuard.Pending({
                                // Counted again at the moment of writing: the form may have stood open for a while.
                                val left = com.innovation313.roshankhata.data.Fefo.leftInBillUnit(dao, item.id) ?: item.quantity
                                if (q > left + 1e-9) throw MoreThanLeft()
                                val line = EntryItem.ofGoods(
                                    item.productName, q, item.unit, item.productId, item.id, r
                                )
                                // With its row in Who did what (BC-1867): the owner's log had no line for goods sent back.
                                dao.insertEntryWithItemsAudited(
                                    LedgerEntry(
                                        partyId = bill.partyId,
                                        amount = amount,
                                        isGiven = true,
                                        note = activity.getString(R.string.return_note, item.productName, item.batchNumber ?: "—"),
                                        entryNumber = ""
                                    ),
                                    listOfNotNull(line), paidNow = false
                                )
                            }) {
                                Toast.makeText(activity.applicationContext, R.string.return_saved, Toast.LENGTH_LONG).show()
                            })
                        }
                    }
                }
        }
    }

    /** Expiring batch tapped: who bought it, or send the rest back. */
    fun chooser(activity: Activity, scope: LifecycleCoroutineScope, dao: KhataDao, billItemId: Long, keep: FormDraft? = null) {
        ChoiceSheet.show(
            activity, "",
            listOf(
                ChoiceSheet.buyers(activity.getString(R.string.batch_buyers_action)),
                ChoiceSheet.sendBack(activity.getString(R.string.return_action)),
                ChoiceSheet.delete(activity.getString(R.string.expiry_write_off))
            )
        ) { i ->
            when (i) {
                0 -> BatchBuyersDialog.show(activity, scope, dao, billItemId)
                1 -> show(activity, scope, dao, billItemId, keep)
                else -> AccessUi.allowed(activity, dao, com.innovation313.roshankhata.data.Access.Permission.STOCK_ADJUST,
                    activity.getString(R.string.expiry_write_off)) { by -> writeOff(activity, scope, dao, billItemId, by) }
            }
        }
    }

    /**
     * What is left of this batch thrown out (21 Oct 2026): the counter never
     * sells an expired lot, so the lot is written off here and the shelf and
     * the batch's own count follow. Asks first, saying how much.
     */
    private fun writeOff(activity: Activity, scope: LifecycleCoroutineScope, dao: KhataDao, billItemId: Long, allowedBy: String?) {
        scope.launch {
            val found = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.innovation313.roshankhata.data.Fefo.lotOf(dao, billItemId) }
            if (found == null || found.second.left <= 0.0) {
                android.widget.Toast.makeText(activity, R.string.expiry_nothing_left, android.widget.Toast.LENGTH_LONG).show()
                return@launch
            }
            val (product, lot) = found
            val what = com.innovation313.roshankhata.ui.Calc.trim(lot.left) + (com.innovation313.roshankhata.data.UnitWords.label(product.defaultUnit).let { u -> if (u.isEmpty()) "" else " $u" })
            com.google.android.material.dialog.MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.expiry_write_off)
                .setMessage(activity.getString(R.string.expiry_write_off_confirm, what, lot.batchNumber ?: product.name))
                .setPositiveButton(R.string.expiry_write_off) { _, _ ->
                    scope.launch {
                        // Who allowed it goes to the DAO, which refuses a write-off nobody allowed (23 Oct 2026).
                        val done = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { com.innovation313.roshankhata.data.Fefo.writeOff(dao, billItemId, lot.batchNumber, allowedBy = allowedBy) }
                        }
                        android.widget.Toast.makeText(activity, when {
                            done.isSuccess -> R.string.expiry_written_off
                            done.exceptionOrNull() is com.innovation313.roshankhata.data.CounterRefused -> R.string.access_denied
                            else -> R.string.save_failed_not_saved
                        }, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }
}
