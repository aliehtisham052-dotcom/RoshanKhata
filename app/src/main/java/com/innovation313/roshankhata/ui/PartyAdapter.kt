package com.innovation313.roshankhata.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.CreditLimit
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.WordIds
import com.innovation313.roshankhata.screens.balanceSideWord
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.innovation313.roshankhata.data.PartyPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.innovation313.roshankhata.data.PartyWithBalance

class PartyAdapter(
    private val onClick: (PartyWithBalance) -> Unit,
    private val onLongClick: (PartyWithBalance) -> Unit,
    /**
     * Which rows are picked, asked fresh on every bind.
     *
     * A function rather than a copy of the set, so the adapter never holds a
     * second version of what is selected. One list, one answer — a row cannot
     * show itself ticked while the bar above counts it as untouched.
     */
    private val isSelected: (Long) -> Boolean = { false }
) : ListAdapter<PartyWithBalance, PartyAdapter.VH>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<PartyWithBalance>() {
            override fun areItemsTheSame(a: PartyWithBalance, b: PartyWithBalance) = a.id == b.id
            override fun areContentsTheSame(a: PartyWithBalance, b: PartyWithBalance) = a == b
        }
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val ivAvatar: ImageView = view.findViewById(R.id.ivAvatar)
        val ivPicked: View = view.findViewById(R.id.ivPicked)
        val tvInitials: TextView = view.findViewById(R.id.tvInitials)
        val tvName: TextView = view.findViewById(R.id.tvName)
        val tvPhone: TextView = view.findViewById(R.id.tvPhone)
        val tvLastActivity: TextView = view.findViewById(R.id.tvLastActivity)
        val tvBalance: TextView = view.findViewById(R.id.tvBalance)
        val tvBalanceLabel: TextView = view.findViewById(R.id.tvBalanceLabel)
        val tvLimitWarning: TextView = view.findViewById(R.id.tvLimitWarning)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_party, parent, false)
        TextFit.stackWhenLarge(v.findViewById(R.id.colName), v.findViewById(R.id.colBalance))
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context

        // Picked rows are tinted rather than given a tick box. A tick box would
        // have to sit somewhere on a row that already carries a photo, a name,
        // a number, a date and a balance, and would be there in the ninety-nine
        // per cent of the time when nothing is being selected at all.
        // The row is a card now (bg_party_card). Setting a background COLOUR
        // would replace that drawable and the card would vanish, so the
        // selection tints the card instead, and clearing the tint gives it back.
        // The tint alone is a colour (22 Dec 2026): a picked row also wears a tick over its face, and says "Selected".
        val picked = isSelected(item.id)
        holder.itemView.backgroundTintList =
            if (picked)
                android.content.res.ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.row_selected))
            else null
        holder.itemView.isSelected = picked
        holder.ivPicked.visibility = if (picked) View.VISIBLE else View.GONE
        ViewCompat.setStateDescription(holder.itemView, if (picked) ctx.getString(R.string.state_selected) else null)

        // A recycled row may carry the hidden state and transition name of the row that grew into
        // a ledger (RowToScreen.plain): it starts plain, or the card is a blank gap.
        RowToScreen.plain(holder.itemView)

        holder.tvName.text = Format.name(item.name)

        // Photo if we have one, initials if not. A list of blank grey circles
        // helps nobody; initials at least tell the eye who is who.
        //
        // The decode order matters more than it looks: a photo already in
        // memory is shown at once, but a photo still on disk is decoded OFF
        // the main thread — decoding during bind was costing the home list a
        // visible stutter on the first scroll past every photo row. Until
        // the decode lands, the row shows initials, exactly as a photo-less
        // customer does. The tag guard is what makes the async safe on a
        // recycling list: by the time a decode finishes, this holder may be
        // showing a different customer, and a late bitmap must be dropped,
        // not painted onto whoever lives here now.
        fun showPhoto(bmp: android.graphics.Bitmap) {
            holder.ivAvatar.setImageBitmap(bmp)
            holder.ivAvatar.clipToOutline = true
            holder.ivAvatar.background = ContextCompat.getDrawable(ctx, R.drawable.bg_avatar_circle)
            holder.ivAvatar.visibility = View.VISIBLE
            holder.tvInitials.visibility = View.GONE
        }
        holder.ivAvatar.tag = item.id
        holder.ivAvatar.visibility = View.GONE
        holder.tvInitials.visibility = View.VISIBLE
        holder.tvInitials.text = initialsOf(item.name)
        AvatarHue.paint(holder.tvInitials, item.name)
        val inMemory = PartyPhoto.cached(item.id)
        if (inMemory != null) {
            showPhoto(inMemory)
        } else if (!PartyPhoto.knownAbsent(item.id)) {
            // Read off the main thread; a list with no lifecycle of its own (none in the app) keeps the initials rather
            // than decoding on the scroll's thread (2 Dec 2026, BC-627).
            (ctx as? LifecycleOwner)?.lifecycleScope?.launch {
                val bmp = withContext(Dispatchers.IO) { PartyPhoto.load(ctx, item.id) }
                if (bmp != null && holder.ivAvatar.tag == item.id) showPhoto(bmp)
            }
        }

        holder.tvPhone.text = item.phone.orEmpty()
        holder.tvPhone.visibility = if (item.phone.isNullOrBlank()) View.GONE else View.VISIBLE

        // "last transacted on ..." — only when there is activity to date.
        if (item.lastActivity > 0) {
            holder.tvLastActivity.text =
                holder.itemView.context.getString(R.string.last_transacted, Format.dateOnly(item.lastActivity))
            holder.tvLastActivity.visibility = View.VISIBLE
        } else {
            holder.tvLastActivity.visibility = View.GONE
        }

        // Amount and colour come from one place so every screen agrees: money to collect is red, money owed out
        // is green. The figure carries no sign (8 Nov 2026): the side's words under it say who owes, and a minus
        // beside "You will get" read as a contradiction.
        holder.tvBalance.text = Format.customerBalanceBare(item.balance)
        holder.tvBalance.setTextColor(
            ContextCompat.getColor(ctx, Format.customerBalanceColour(item.balance))
        )
        // Which way the balance runs, in the one shared rule's words (balanceSideWord, 29 Oct 2026).
        // A customer added and never written to is not "Settled" - nothing was ever dealt.
        if (item.lastActivity <= 0L && !Money.isPositive(item.balance) && !Money.isPositive(-item.balance))
            holder.tvBalanceLabel.setText(R.string.party_no_entries)
        else holder.tvBalanceLabel.setText(WordIds.string(balanceSideWord(item.balance)))

        // The badge only speaks when a limit was actually set and the party
        // is near it, at it or beyond it. Below the line it stays quiet — a
        // warning that fires all the time stops being a warning. One rule with
        // the assistant's cards and the counter (D28, 16 Dec 2026, batch F3):
        // at exactly the limit is "at the limit", not over; over is more than
        // half a coin beyond it (CreditLimit.state).
        val badge = if (Money.isPositive(item.balance)) when (CreditLimit.state(item.balance, item.creditLimit)) {
            CreditLimit.State.OVER -> R.string.over_limit_badge to R.color.red_gave_text
            CreditLimit.State.AT -> R.string.at_limit_badge to R.color.gold_accent
            CreditLimit.State.NEAR -> R.string.near_limit_badge to R.color.gold_accent
            else -> null
        } else null
        if (badge != null) {
            holder.tvLimitWarning.visibility = View.VISIBLE
            holder.tvLimitWarning.setText(badge.first)
            holder.tvLimitWarning.setTextColor(ContextCompat.getColor(ctx, badge.second))
        } else {
            holder.tvLimitWarning.visibility = View.GONE
        }

        holder.itemView.setOnClickListener { onClick(item) }
        holder.itemView.setOnLongClickListener {
            onLongClick(item)
            true
        }
    }

    /** "Nawab Batta Wala" -> "NB". One letter if there is only one word. */
    private fun initialsOf(name: String): String = Format.initials(name)
}
