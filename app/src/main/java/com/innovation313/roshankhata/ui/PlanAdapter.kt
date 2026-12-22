package com.innovation313.roshankhata.ui

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.DayMath
import com.innovation313.roshankhata.data.PlanProgress

class PlanAdapter(
    private val onClick: (PlanProgress) -> Unit
) : RecyclerView.Adapter<PlanAdapter.VH>() {

    private var items: List<PlanProgress> = emptyList()

    fun submit(newItems: List<PlanProgress>) {
        items = newItems
        notifyDataSetChanged()
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvParty: TextView = view.findViewById(R.id.tvPlanParty)
        val tvStatus: TextView = view.findViewById(R.id.tvPlanStatus)
        val tvNote: TextView = view.findViewById(R.id.tvPlanNoteRow)
        val pb: ProgressBar = view.findViewById(R.id.pbPlan)
        val tvPaid: TextView = view.findViewById(R.id.tvPlanPaid)
        val tvRemaining: TextView = view.findViewById(R.id.tvPlanRemaining)
        val tvDue: TextView = view.findViewById(R.id.tvPlanDue)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_plan, parent, false)
        val vh = VH(v)
        // At 120% text and more the word and the sum on the right left the name a few letters wide (RK-130).
        if (v.resources.configuration.fontScale >= TextFit.STACK_SCALE) {
            stack(vh.tvParty)
            stack(vh.tvPaid)
        }
        return vh
    }

    /** The two texts of [first]'s line, one under the other, each with the whole width. */
    private fun stack(first: TextView) {
        val line = first.parent as? LinearLayout ?: return
        line.orientation = LinearLayout.VERTICAL
        first.layoutParams = (first.layoutParams as LinearLayout.LayoutParams).apply {
            width = ViewGroup.LayoutParams.MATCH_PARENT
            weight = 0f
        }
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = items[position]
        val ctx = holder.itemView.context

        holder.tvParty.text = p.partyName

        holder.tvNote.text = p.note.orEmpty()
        holder.tvNote.visibility = if (p.note.isNullOrBlank()) View.GONE else View.VISIBLE

        holder.pb.progress = p.percentPaid

        holder.tvPaid.text = ctx.getString(
            R.string.plan_paid,
            Format.ltr(Format.money(p.paidSoFar)),
            Format.ltr(Format.money(p.totalAmount))
        )
        holder.tvRemaining.text = ctx.getString(
            R.string.plan_remaining,
            Format.ltr(Format.money(p.remaining))
        )

        // A finished plan is quiet by its colour and weight, never by fading the row (22 Dec 2026, RK-136): at 60% its words
        // measured 2.35:1 by day. Set on every bind, as a row is given to another plan.
        holder.tvParty.setTextColor(ContextCompat.getColor(ctx, if (p.isClosed) R.color.text_muted else R.color.black))
        holder.tvParty.setTypeface(null, if (p.isClosed) Typeface.NORMAL else Typeface.BOLD)
        holder.tvPaid.setTextColor(ContextCompat.getColor(ctx, if (p.isClosed) R.color.text_muted else R.color.green_got_text))
        holder.tvRemaining.setTextColor(ContextCompat.getColor(ctx, if (p.isClosed) R.color.text_muted else R.color.red_gave_text))
        holder.tvRemaining.setTypeface(null, if (p.isClosed) Typeface.NORMAL else Typeface.BOLD)

        if (p.isClosed) {
            holder.tvStatus.setText(R.string.plan_closed)
            holder.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.green_got_text))
            holder.tvDue.visibility = View.GONE
        } else {
            holder.tvStatus.setText(R.string.plan_open)
            holder.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.ink))

            holder.tvDue.visibility = View.VISIBLE
            val due = p.nextDueDate

            if (due == null) {
                holder.tvDue.setText(R.string.plan_next_due_none)
                holder.tvDue.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
            } else {
                // Overdue only with something left to pay (BC-1160): a paid-up open plan is never red. One rule with the bell and the
                // computer's row ([PlanProgress.isDueBefore]).
                // Its own day is "due today", not overdue (22 Dec 2026, RK-145): the day is stored as its first moment.
                val today = DayMath.startOfDay(System.currentTimeMillis())
                val overdue = p.isDueBefore(today)
                val dueToday = !overdue && p.leftToPay && DayMath.startOfDay(due) == today
                holder.tvDue.text = when {
                    overdue -> ctx.getString(R.string.plan_overdue, Format.dateOnly(due))
                    dueToday -> ctx.getString(R.string.due_today)
                    else -> ctx.getString(R.string.plan_next_due, Format.dateOnly(due))
                }
                holder.tvDue.setTextColor(
                    ContextCompat.getColor(
                        ctx,
                        if (overdue || dueToday) R.color.red_gave_text else R.color.ink
                    )
                )
            }
        }

        holder.itemView.setOnClickListener { onClick(p) }
    }
}
