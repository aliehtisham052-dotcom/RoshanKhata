package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.quantity

import com.innovation313.roshankhata.data.Digits

import android.app.Activity
import android.content.Intent
import androidx.lifecycle.LifecycleCoroutineScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.PartyDetailActivity
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.KhataDao
import kotlinx.coroutines.launch

/**
 * "Who bought this batch?" (2 Oct) — opened from a bill's item or an
 * expiring batch. Lists each customer with how much and when, biggest first;
 * a tap opens their khata. When some sales of the product were saved with no
 * batch, the title says so: a recall list that looks complete but is not is
 * worse than none.
 */
object BatchBuyersDialog {

    fun show(activity: Activity, scope: LifecycleCoroutineScope, dao: KhataDao, billItemId: Long) {
        scope.launch {
            // A read that fails is said, with Try again (23 Dec 2026, BC-3150). A line gone meanwhile shows nothing, as before.
            val read = ReadFailed.read(activity, retry = { show(activity, scope, dao, billItemId) }) {
                val item = dao.getBillItem(billItemId)
                Triple(item, if (item == null) emptyList() else dao.buyersOfBatch(billItemId), item?.productId?.let { dao.untaggedSalesOfProduct(it) } ?: 0)
            } ?: return@launch
            val (found, buyers, untagged) = read
            val item = found ?: return@launch
            if (activity.isFinishing || activity.isDestroyed) return@launch

            val batch = item.batchNumber?.takeIf { it.isNotBlank() } ?: "—"
            val title = activity.getString(R.string.batch_buyers_title, item.productName, batch)
            val note = if (untagged > 0)
                Digits.quantity(activity.resources, R.plurals.batch_buyers_untagged, untagged, untagged)
            else null

            if (buyers.isEmpty()) {
                MaterialAlertDialogBuilder(activity)
                    .setTitle(title)
                    .setMessage(listOfNotNull(activity.getString(R.string.batch_buyers_none), note).joinToString("\n\n"))
                    .setNegativeButton(R.string.close, null)
                    .show()
            } else {
                // A card per buyer (10 Oct): the name, then quantity and the
                // last date beneath. The sheet has room for the missing-batch
                // note as its own line, which the old dialog's title carried.
                val cards = buyers.map { b ->
                    val qty = b.quantity?.let { Format.qty(it, b.unit) } ?: "\u2014"
                    ChoiceSheet.person(b.partyName, qty wideDot Format.dateOnly(b.lastAt))
                }
                ChoiceSheet.show(activity, title, cards, message = note) { i ->
                    activity.startActivity(
                        Intent(activity, PartyDetailActivity::class.java)
                            .putExtra(PartyDetailActivity.EXTRA_PARTY_ID, buyers[i].partyId)
                    )
                }
            }
        }
    }
}
