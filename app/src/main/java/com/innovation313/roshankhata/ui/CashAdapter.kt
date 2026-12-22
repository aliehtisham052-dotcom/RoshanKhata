package com.innovation313.roshankhata.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.CashEntry
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.labelOf

class CashAdapter(
    private val onLongClick: (CashEntry) -> Unit,
    /** A tap: the row's picture and its other actions (schema 43, CashbookActivity.showCashActions). */
    private val onClick: (CashEntry) -> Unit = {}
) : RecyclerView.Adapter<CashAdapter.VH>() {

    private var items: List<CashEntry> = emptyList()

    fun submit(newItems: List<CashEntry>) {
        items = newItems
        notifyDataSetChanged()
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvCategory: TextView = view.findViewById(R.id.tvCashCategory)
        val tvNote: TextView = view.findViewById(R.id.tvCashNote)
        val tvDate: TextView = view.findViewById(R.id.tvCashDate)
        val tvAmount: TextView = view.findViewById(R.id.tvCashAmount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_cash, parent, false)
        val vh = VH(v)
        // Large text: the amount goes under the words, which else broke a letter a line (RK-130).
        TextFit.stackWhenLarge(vh.tvCategory.parent as ViewGroup, vh.tvAmount)
        return vh
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val e = items[position]
        val ctx = holder.itemView.context

        // The counter's own categories in the owner's language (21 Oct 2026: they showed as English
        // "Sale" and "Return" in every language); the owner's typed categories as typed.
        holder.tvCategory.text = when (e.category) {
            com.innovation313.roshankhata.data.CashCategory.SALE -> ctx.getString(R.string.cash_category_sale)
            com.innovation313.roshankhata.data.CashCategory.RETURN -> ctx.getString(R.string.cash_category_return)
            else -> e.category
        }

        holder.tvNote.text = e.note.orEmpty()
        holder.tvNote.visibility = if (e.note.isNullOrBlank()) View.GONE else View.VISIBLE

        // With how it moved (22 Dec 2026, RK-141): the drawer counts cash only, so the list says which lines were by bank.
        holder.tvDate.text = listOfNotNull(Format.dateTime(e.timestamp), PaymentMethod.labelOf(ctx, e.paymentMethod))
            .joinToString(" \u00b7 ")
        // A small camera when the row keeps its receipt's picture (schema 43).
        KeptPhoto.mark(holder.tvDate, !e.photoPath.isNullOrBlank())

        // A leading sign, not just colour — colour alone fails anyone who
        // cannot tell red from green, and this is money.
        val sign = if (e.isIncome) "+" else "−"
        holder.tvAmount.text = "$sign ${Format.money(e.amount)}"
        holder.tvAmount.setTextColor(
            ContextCompat.getColor(
                ctx,
                if (e.isIncome) R.color.green_got_text else R.color.red_gave_text
            )
        )

        holder.itemView.setOnLongClickListener {
            onLongClick(e)
            true
        }
        holder.itemView.setOnClickListener { onClick(e) }
    }
}
