package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.quantity

import com.innovation313.roshankhata.data.Digits

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.DayMath
import com.innovation313.roshankhata.data.FollowUpRank
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.PaymentHabit
import com.innovation313.roshankhata.data.PaymentRequest

/**
 * Everyone who owes the shop, as an action list rather than a balance view.
 *
 * Each row answers the day's actual question — "kis se lena hai?" — with the
 * amount, how long the account has sat quiet, and a one-tap WhatsApp reminder.
 * The 30-day mark that the home summary already counts as "worth a reminder"
 * is the same mark that turns a row's age line red here: one definition of
 * overdue in the app, not two.
 *
 * Like the promo list, there is deliberately no send-to-all. The owner sends
 * one message at a time, sees who they are writing to, and can skip anyone —
 * a hundred identical messages leaving one number in a minute is what gets
 * that number restricted, and the owner's WhatsApp is their shop.
 */
class FollowUpAdapter(
    private val onOpen: (PartyWithBalance) -> Unit,
    /** The row's party and its Message pill: the plane lifts out of the pill (3 Nov 2026). */
    private val onSend: (PartyWithBalance, com.google.android.material.button.MaterialButton) -> Unit
) : ListAdapter<PartyWithBalance, FollowUpAdapter.VH>(DIFF) {

    /**
     * Each debtor's payment habit, by party id. Set just before each
     * submitList, so a list and the habits beside it always arrive together;
     * a party missing here has too little history and shows no habit line.
     */
    var habits: Map<Long, PaymentHabit.Habit> = emptyMap()

    /** Party id → earliest open promised date; set with [habits], before submitList. */
    var promises: Map<Long, Long> = emptyMap()

    /** Parties whose reminder was already opened today; see ReminderLog. */
    var remindedToday: Set<Long> = emptySet()

    /** Party id → when this phone last reminded him (the ladder); set with [habits], before submitList. */
    var lastReminded: Map<Long, Long> = emptyMap()

    /** Party id → his newest live "I got" (PaymentRequest.lastGotAt); set with [habits], before submitList. */
    var lastGot: Map<Long, Long> = emptyMap()

    /** Those in their usual paying days today (the Payment Radar, PaymentRadar.likelyNow); set with [habits]. */
    var likely: Set<Long> = emptySet()

    /**
     * Opened from this screen just now (3 Nov 2026): the pill says "Opened today" at once, though the list is
     * ranked again only when the owner comes back from WhatsApp — then the row glides to the foot.
     */
    val openedHere = mutableSetOf<Long>()

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tvFollowUpName)
        val tvAge: TextView = view.findViewById(R.id.tvFollowUpAge)
        val tvHabit: TextView = view.findViewById(R.id.tvFollowUpHabit)
        val tvWaiting: TextView = view.findViewById(R.id.tvFollowUpWaiting)
        val tvAmount: TextView = view.findViewById(R.id.tvFollowUpAmount)
        val tvSend: com.google.android.material.button.MaterialButton = view.findViewById(R.id.tvFollowUpSend)
        val tvNoPhone: TextView = view.findViewById(R.id.tvFollowUpNoPhone)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_followup, parent, false)
        val vh = VH(v)
        // Large text: the sum and the Message pill go under the name (RK-130).
        TextFit.stackWhenLarge(vh.tvName.parent as ViewGroup, vh.tvAmount.parent as View)
        return vh
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = getItem(position)
        val ctx = holder.itemView.context

        holder.tvName.text = Format.name(p.name)
        holder.tvAmount.text = Format.money(p.balance)

        // Whole days since the last entry — the age of the silence, which is
        // what the owner is ranking on. Red from 30 days, the same cutoff the
        // home summary counts as "worth a reminder".
        // Calendar days (22 Dec 2026, H3-13): yesterday evening's entry read "today" until 24 hours had passed.
        val days = DayMath.daysBetween(p.lastActivity, System.currentTimeMillis())
        val overdue = days >= 30
        holder.tvAge.text = if (days <= 0) {
            ctx.getString(R.string.followup_today)
        } else {
            Digits.quantity(ctx.resources, R.plurals.followup_last_ago, days, days)
        }
        holder.tvAge.setTextColor(
            ContextCompat.getColor(ctx, if (overdue) R.color.red_gave_text else R.color.text_muted)
        )

        // Their own rhythm: muted when on time, gold when behind it — gold,
        // not red, because red already means "30 days quiet" on the line
        // above and the two are different facts.
        val habit = habits[p.id]
        val promise = promises[p.id]
        val likelyNow = p.id in likely
        if (habit == null && promise == null && !likelyNow) {
            holder.tvHabit.visibility = View.GONE
        } else {
            holder.tvHabit.visibility = View.VISIBLE
            val res = ctx.resources
            val habitText = habit?.let {
                if (it.isLate) Digits.quantity(res, R.plurals.followup_habit_late, it.waitingDays, it.waitingDays, it.typicalDays)
                else Digits.quantity(res, R.plurals.followup_habit, it.typicalDays, it.typicalDays)
            }
            // The customer's own date comes first: it is what the reminder quotes.
            val promiseText = promise?.let { ctx.getString(R.string.followup_promised, Format.dateOnly(it)) }
            // "Usually pays around now" (the Payment Radar): the day to ask is today.
            val likelyText = if (likelyNow) ctx.getString(R.string.radar_likely_now) else null
            holder.tvHabit.text = listOfNotNull(promiseText, likelyText, habitText).joinToString("  ·  ")
            val now = System.currentTimeMillis()
            val tz = java.util.TimeZone.getDefault()
            // A promise still ahead keeps the row calm even if the habit says late.
            val urgent = FollowUpRank.lateByHabit(p.id, habits, promises, now, tz) ||
                FollowUpRank.isDue(promise, now, tz) || likelyNow
            holder.tvHabit.setTextColor(
                ContextCompat.getColor(ctx, if (urgent) R.color.gold_accent else R.color.text_muted)
            )
            holder.tvHabit.setTypeface(null, if (urgent) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }

        // Reminded, and nothing received since (PaymentRequest, 29 Oct 2026):
        // the last reminder from this phone against his newest payment.
        val remindedAt = lastReminded[p.id]
        if (remindedAt != null && PaymentRequest.waitingSince(remindedAt, lastGot[p.id])) {
            holder.tvWaiting.visibility = View.VISIBLE
            holder.tvWaiting.text = ctx.getString(R.string.followup_waiting, Format.dateOnly(remindedAt))
        } else {
            holder.tvWaiting.visibility = View.GONE
        }

        // A customer with no number cannot be messaged, and the row should
        // say so rather than opening WhatsApp to nothing.
        val hasPhone = !p.phone.isNullOrBlank()
        holder.tvSend.setTag(R.id.motion_pill_party, p.id)
        if (hasPhone) {
            holder.tvNoPhone.visibility = View.GONE
            holder.tvSend.visibility = View.VISIBLE
            // The pill (3 Nov 2026): Message with the plane, or Opened today with the check.
            if (p.id in remindedToday || p.id in openedHere) SendPill.opened(holder.tvSend) else SendPill.message(holder.tvSend)
            holder.tvSend.setOnClickListener { onSend(p, holder.tvSend) }
        } else {
            holder.tvSend.visibility = View.GONE
            holder.tvSend.setOnClickListener(null)
            holder.tvNoPhone.visibility = View.VISIBLE
            holder.tvNoPhone.text = ctx.getString(R.string.no_phone_number)
        }

        // The row itself opens the ledger — the reminder is the shortcut on
        // the side, not the only thing a row can do.
        holder.itemView.setOnClickListener { onOpen(p) }
    }

    companion object {
        /**
         * The payload for a change of marks only (reminded today, waiting): the rows are bound again in place,
         * so the move of a reminded row to the foot still glides. notifyDataSetChanged() made it jump.
         */
        const val MARKS = "marks"

        private val DIFF = object : DiffUtil.ItemCallback<PartyWithBalance>() {
            override fun areItemsTheSame(a: PartyWithBalance, b: PartyWithBalance) = a.id == b.id
            override fun areContentsTheSame(a: PartyWithBalance, b: PartyWithBalance) = a == b
        }
    }
}
