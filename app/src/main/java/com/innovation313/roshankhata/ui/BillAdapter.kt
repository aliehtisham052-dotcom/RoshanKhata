package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.quantity

import com.innovation313.roshankhata.data.Digits

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.BillSummary
import com.innovation313.roshankhata.data.labelOf

class BillAdapter(
    private val onClick: (BillSummary) -> Unit
) : RecyclerView.Adapter<BillAdapter.VH>() {

    private var items: List<BillSummary> = emptyList()

    /** Bill id to what is still owed on it: the one rule of the screen, the assistant's card and the bell (BillOwed, D15-03). */
    private var onBill: Map<Long, Double> = emptyMap()

    fun submit(newItems: List<BillSummary>) {
        items = newItems
        // Arithmetic over the list already in hand (no database read): which bill the supplier's debt sits on, newest first.
        onBill = com.innovation313.roshankhata.data.BillOwed.onList(newItems)
        notifyDataSetChanged()
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvSupplier: TextView = view.findViewById(R.id.tvBillSupplier)
        val tvAmount: TextView = view.findViewById(R.id.tvBillAmount)
        val tvNumber: TextView = view.findViewById(R.id.tvBillNumber)
        val tvMeta: TextView = view.findViewById(R.id.tvBillMeta)
        val tvStatus: TextView = view.findViewById(R.id.tvBillStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_bill, parent, false)
        return VH(v).also { TextFit.stackLineWhenLarge(it.tvSupplier) }
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val b = items[position]
        val ctx = holder.itemView.context

        holder.tvSupplier.text = b.partyName
        holder.tvAmount.text = Format.money(b.totalAmount)

        holder.tvNumber.text = b.billNumber.orEmpty()
        holder.tvNumber.visibility = if (b.billNumber.isNullOrBlank()) View.GONE else View.VISIBLE

        holder.tvMeta.text = buildString {
            append(Format.dateOnly(b.billDate))
            if (b.itemCount > 0) {
                append(" · ")
                append(Digits.quantity(ctx.resources, R.plurals.items_count, b.itemCount, b.itemCount))
            }
        }

        // Status, truest first, in plain words (4 Nov 2026: "Complete" did not say the bill was paid, or how).
        // Paid at once: how (cash came from the drawer; bank, wallet… did not). Otherwise the LEDGER decides, by the
        // one rule (BillOwed, D15-03): the supplier's debt is laid on his credit bills newest first, so a payment
        // entered in the khata settles the oldest bills first, with nothing more to do. A bill the debt does not
        // reach is settled; one it reaches says what is still owed on it, and its due-date reminder.
        if (b.isPaidInFull) {
            // A bill paid in cash on delivery has no khata entry; one paid another way has its payment's method.
            val how = if (b.ledgerEntryId == null) com.innovation313.roshankhata.data.PaymentMethod.CASH else b.paidBy
            holder.tvStatus.text = how?.let {
                ctx.getString(R.string.bill_state_paid_by, com.innovation313.roshankhata.data.PaymentMethod.labelOf(ctx, it) ?: it)
            } ?: ctx.getString(R.string.bill_state_paid)
            holder.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.green_got_text))
            holder.tvStatus.visibility = View.VISIBLE
        } else if (!com.innovation313.roshankhata.data.BillOwed.stillOwed(onBill[b.id])) {
            // Nothing of the supplier's debt sits on this bill: paid off (an older bill, or the account is clear).
            holder.tvStatus.setText(R.string.bill_account_settled)
            holder.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.green_got_text))
            holder.tvStatus.visibility = View.VISIBLE
        } else {
            // Still owed. Show how much is outstanding on this bill, and the
            // due date if the bill carried one.
            holder.tvStatus.visibility = View.VISIBLE
            val owed = Format.money(onBill.getValue(b.id))
            val due = b.dueDate
            // By the day, not the moment (22 Dec 2026, BC-1868): the day is kept as its first moment, so a bill due
            // today read "overdue" from midnight on. On the day itself it says so.
            if (com.innovation313.roshankhata.data.BillOwed.isOverdue(due)) {
                holder.tvStatus.text = ctx.getString(R.string.bill_owe_overdue, owed)
                holder.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.red_gave_text))
            } else {
                val today = due != null && com.innovation313.roshankhata.data.DayMath.dayNumber(due) ==
                    com.innovation313.roshankhata.data.DayMath.dayNumber(System.currentTimeMillis())
                holder.tvStatus.text = ctx.getString(R.string.bill_owe_amount, owed) +
                    if (today) " \u00b7 " + ctx.getString(R.string.due_today) else ""
                holder.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.ink))
            }
        }

        holder.itemView.setOnClickListener { onClick(b) }
    }
}
