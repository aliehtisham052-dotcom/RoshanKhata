package com.innovation313.roshankhata.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Stock

/**
 * The product list, with what is left of each on the shelf.
 *
 * A ListAdapter rather than notifyDataSetChanged, for the same reason the
 * customer list is one: this grows with the shop, and a full rebind of every
 * row on every change is a stutter the owner feels while scrolling.
 *
 * The row has to show three different situations without letting any of them
 * be mistaken for another:
 *
 *  - a number, when it can be trusted
 *  - the two sides apart, when the units cannot be subtracted
 *  - nothing has moved, which is not the same as none left
 */
class ProductAdapter(
    private val onClick: (Stock.ProductStock) -> Unit
) : ListAdapter<ProductAdapter.Row, ProductAdapter.VH>(DIFF) {

    /** A product's stock, and where it is kept or a word about it (its note, 3 Nov 2026) when the owner wrote one. */
    data class Row(val stock: Stock.ProductStock, val place: String? = null, /** The product's own warning level. */ val low: Double? = null)

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tvProdName)
        val tvStock: TextView = view.findViewById(R.id.tvProdStock)
        val tvMoved: TextView = view.findViewById(R.id.tvProdMoved)
        val tvPlace: TextView = view.findViewById(R.id.tvProdPlace)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product, parent, false)
        return VH(v).also { TextFit.stackLineWhenLarge(it.tvName) }
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val row = getItem(position)
        val s = row.stock
        val ctx = holder.itemView.context

        holder.tvName.text = s.name

        val onHand = s.onHand
        when {
            s.isService -> {
                // Work is on no shelf: said as what it is, not as goods nobody has traded.
                holder.tvStock.text = ctx.getString(R.string.tool_services)
                holder.tvStock.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
            }

            s.isUntouched -> {
                // Never bought, never sold. "0" would be a claim about stock;
                // this is a product nobody has traded yet.
                holder.tvStock.text = ctx.getString(R.string.stock_no_movement)
                holder.tvStock.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
            }

            onHand == null -> {
                // The units do not agree, so there is no figure to give. Say so
                // plainly rather than showing a number that cannot be right.
                holder.tvStock.text = ctx.getString(R.string.stock_units_differ)
                holder.tvStock.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
            }

            else -> {
                // None left says so, as the "Out of stock" tile above counts it (22 Dec 2026, BC-1874: a 0 stood in green).
                holder.tvStock.text = if (onHand == 0.0) ctx.getString(R.string.stat_out_of_stock) else Format.qty(onHand, s.unit)
                // Below zero means stock left that never arrived — a bill never
                // entered, or a quantity typed wrong. Worth catching the eye.
                holder.tvStock.setTextColor(
                    ContextCompat.getColor(
                        ctx,
                        when {
                            onHand <= 0 -> R.color.red_gave_text
                            row.low != null && onHand <= row.low -> R.color.gold_accent
                            else -> R.color.green_got_text
                        }
                    )
                )
            }
        }

        // Both sides always, whatever happened above — they are the evidence
        // for the figure, and the only thing on offer when there is no figure.
        holder.tvMoved.text = ctx.getString(
            R.string.stock_in_out,
            Format.qty(s.boughtQty + s.returnedQty, s.boughtUnit),
            Format.qty(s.soldQty, s.soldUnit)
        )

        holder.tvMoved.visibility = if (s.isService) View.GONE else View.VISIBLE

        // Where it is kept ("Rack 3, store room"), under the figures; nothing when no note was written.
        holder.tvPlace.text = row.place
        holder.tvPlace.visibility = if (row.place.isNullOrBlank()) View.GONE else View.VISIBLE

        holder.itemView.setOnClickListener { onClick(s) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Row>() {
            override fun areItemsTheSame(a: Row, b: Row) =
                a.stock.productId == b.stock.productId

            override fun areContentsTheSame(a: Row, b: Row) =
                a == b
        }
    }
}
