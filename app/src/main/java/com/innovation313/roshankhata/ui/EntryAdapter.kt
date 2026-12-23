package com.innovation313.roshankhata.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.EntryItem

/** Pairs an entry with the balance as it stood immediately after that entry. */
data class EntryRow(
    val entry: LedgerEntry,
    val runningBalance: Double,
    /** The entry's goods lines, in order. Empty for a money-only entry. */
    val items: List<EntryItem> = emptyList()
)

class EntryAdapter(
    private val onClick: (LedgerEntry) -> Unit,
    private val onLongClick: (LedgerEntry) -> Unit,
    /** Fires instead of [onClick] once selection mode is on — a tap toggles rather than opens. */
    private val onToggleSelect: (LedgerEntry) -> Unit = {}
) : ListAdapter<EntryRow, EntryAdapter.VH>(DIFF) {

    companion object {
        /**
         * One party's history is the longest list in the app — a customer of
         * several years runs to hundreds of entries — and it was rebuilt whole
         * on every change: add one entry and all of them were re-bound, which
         * on an older phone shows as a stutter and can throw away where the
         * owner had scrolled to.
         *
         * areContentsTheSame compares the WHOLE row, running balance included,
         * on purpose: inserting an entry in the middle changes the balance
         * printed beside every entry after it, and those rows must repaint
         * even though their own amounts did not change.
         */
        private val DIFF = object : DiffUtil.ItemCallback<EntryRow>() {
            override fun areItemsTheSame(a: EntryRow, b: EntryRow) = a.entry.id == b.entry.id
            override fun areContentsTheSame(a: EntryRow, b: EntryRow) = a == b
        }
    }

    /**
     * Select-and-delete for this one party's history — the bounded
     * replacement for the "Delete all customers" button removed from the
     * Recycle Bin. [selectionMode] swaps every row's tap from "open it" to
     * "toggle it", and shows the checkbox; [selectedIds] decides which
     * checkboxes are ticked. Both are read fresh on every bind rather than
     * tracked per-holder, since selecting one entry has to repaint only
     * that row without a full rebind of the whole list.
     */
    var selectionMode: Boolean = false
        private set
    private var selectedIds: Set<Long> = emptySet()

    fun submit(newRows: List<EntryRow>) {
        submitList(newRows)
    }

    /**
     * The entry just written (1 Nov 2026): its card is pale green with a green edge and says
     * "New" for a few seconds, so the owner sees where it went. Like selection, not part of
     * [EntryRow] (DiffUtil cannot see it), so the rows that change are named here. The row
     * may not be in the list yet when this is called; it is drawn new when it arrives.
     */
    var newEntryId: Long? = null
        private set

    fun markNew(id: Long?) {
        val old = newEntryId
        newEntryId = id
        for (x in listOfNotNull(old, id)) {
            val at = currentList.indexOfFirst { it.entry.id == x }
            if (at != -1) notifyItemChanged(at)
        }
    }

    /**
     * Which entries a seal covers (Kitab ki Muhar, 8 Nov 2026): one figure pair read once per screen resume, decided per
     * row in the binder. Like selection it is not part of [EntryRow]; a change repaints the rows' mark only.
     */
    var sealCover: com.innovation313.roshankhata.data.SealCover? = null
        set(v) {
            val same = field?.firstTo == v?.firstTo && field?.lastTo == v?.lastTo
            field = v
            if (!same && itemCount > 0) notifyItemRangeChanged(0, itemCount)
        }

    fun positionOf(id: Long): Int = currentList.indexOfFirst { it.entry.id == id }

    /**
     * Selection is NOT part of [EntryRow], so DiffUtil cannot see it and the
     * rows that changed have to be named here.
     *
     * Turning the mode on or off shows or hides the checkbox on every row, so
     * that repaints all of them. Ticking one entry, which is what happens over
     * and over, repaints only the rows whose tick actually changed — the thing
     * the comment above has claimed since this was written, and now true.
     */
    fun setSelectionState(active: Boolean, selected: Set<Long>) {
        val modeChanged = selectionMode != active
        val changedIds = (selectedIds - selected) + (selected - selectedIds)
        selectionMode = active
        // A copy, never the caller's own set: kept by reference, it changed under us and the difference above was
        // always empty, so a tick (or Select all) never repainted its row (8 Nov 2026, the owner's photo).
        selectedIds = selected.toSet()

        if (modeChanged) {
            notifyItemRangeChanged(0, itemCount)
            return
        }
        for (id in changedIds) {
            val at = currentList.indexOfFirst { it.entry.id == id }
            if (at != -1) notifyItemChanged(at)
        }
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvDateTime: TextView = view.findViewById(R.id.tvDateTime)
        val tvNote: TextView = view.findViewById(R.id.tvNote)
        val tvGoods: TextView = view.findViewById(R.id.tvGoods)
        val tvEntryNumber: TextView = view.findViewById(R.id.tvEntryNumber)
        val tvEntrySide: TextView = view.findViewById(R.id.tvEntrySide)
        val tvAmount: TextView = view.findViewById(R.id.tvAmount)
        val tvRunningBalance: TextView = view.findViewById(R.id.tvRunningBalance)
        val cbSelect: CheckBox = view.findViewById(R.id.cbSelect)
        val tvNewTag: TextView = view.findViewById(R.id.tvNewTag)
        val ivSealed: View = view.findViewById(R.id.ivSealed)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_entry, parent, false)
        // At large text the amount and balance go under the date and note, as the Khata list's do (BC-065's class).
        val figures = v.findViewById<View>(R.id.colEntryAmount)
        val beside = figures.parent
        TextFit.stackWhenLarge(v.findViewById(R.id.colEntryText), figures)
        if (figures.parent !== beside) {
            // Under the note the figures have the row's whole width and read from its start.
            val balance = v.findViewById<TextView>(R.id.tvRunningBalance)
            balance.maxWidth = Int.MAX_VALUE
            balance.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val row = getItem(position)
        val e = row.entry
        val ctx = holder.itemView.context

        holder.tvDateTime.text = Format.dateTime(e.timestamp)

        holder.tvNote.text = e.note.orEmpty()
        holder.tvNote.visibility = if (e.note.isNullOrBlank()) View.GONE else View.VISIBLE

        // Show the goods only when something actually moved. Several items
        // read as their names plus "Items: 3 · Credit rate"; the receipt
        // carries each item's rate and total.
        val goods = GoodsText.row(ctx, row.items, e.rateType)
        holder.tvGoods.text = goods.orEmpty()
        holder.tvGoods.visibility = if (goods == null) View.GONE else View.VISIBLE

        holder.tvEntryNumber.text = e.entryNumber

        // Coloured to match the balance they build: goods given out (a
        // receivable) in red, payments received in green — the same convention
        // as the party's total, so a column of red entries clearly sums to a
        // red "to collect" balance.
        holder.tvAmount.text = Format.money(e.amount)
        val colour = if (e.isGiven) R.color.bal_owed_to_me else R.color.bal_i_owe
        holder.tvAmount.setTextColor(ContextCompat.getColor(ctx, colour))
        // The side in words, not by colour alone (22 Dec 2026): a red and a green "Rs 500" look the same to many eyes.
        holder.tvEntrySide.setText(if (e.isGiven) R.string.you_gave else R.string.you_got)
        holder.tvEntrySide.setTextColor(ContextCompat.getColor(ctx, colour))

        // The balance after this entry says who owes whom: money() drops the sign, so "Bal: Rs 500" was the same line
        // for a debt and for an advance.
        val side = BalanceWords.side(ctx, row.runningBalance)
        val balanceLine = ctx.getString(R.string.running_balance_side, Format.ltr(Format.customerBalanceBare(row.runningBalance)), side)
        holder.tvRunningBalance.text = BalanceWords.atDot(balanceLine, side, holder.tvRunningBalance.let { it.paint.measureText(balanceLine) <= it.maxWidth })
        holder.tvRunningBalance.setTextColor(
            ContextCompat.getColor(ctx, Format.customerBalanceColour(row.runningBalance))
        )

        val isNew = e.id == newEntryId && !selectionMode
        holder.tvNewTag.visibility = if (isNew) View.VISIBLE else View.GONE
        holder.ivSealed.visibility = if (sealCover?.covers(e.id) == true) View.VISIBLE else View.GONE
        val chosen = selectionMode && e.id in selectedIds
        // A chosen row wears its own fill and a heavier green edge (night-aware colours), not just a tick.
        holder.itemView.setBackgroundResource(
            when {
                chosen -> R.drawable.bg_entry_selected
                isNew -> R.drawable.bg_entry_new
                else -> R.drawable.bg_party_card
            }
        )
        holder.itemView.isSelected = chosen
        // Read as one line by TalkBack: the day, the side and its amount, then what else the row shows, then the balance.
        holder.itemView.contentDescription = listOfNotNull(
            holder.tvDateTime.text,
            "${holder.tvEntrySide.text} ${holder.tvAmount.text}",
            holder.tvGoods.text.takeIf { goods != null },
            e.note?.takeIf { it.isNotBlank() },
            holder.tvEntryNumber.text.takeIf { it.isNotBlank() },
            ctx.getString(R.string.entry_new_tag).takeIf { isNew },
            ctx.getString(R.string.muhar_row_sealed).takeIf { holder.ivSealed.visibility == View.VISIBLE },
            holder.tvRunningBalance.text.toString().replace("\n", ", ")
        ).joinToString(", ")
        ViewCompat.setStateDescription(holder.itemView, if (chosen) ctx.getString(R.string.state_selected) else null)

        holder.cbSelect.visibility = if (selectionMode) View.VISIBLE else View.GONE
        holder.cbSelect.isChecked = chosen

        holder.itemView.setOnClickListener {
            if (selectionMode) onToggleSelect(e) else onClick(e)
        }
        holder.itemView.setOnLongClickListener {
            if (!selectionMode) onLongClick(e)
            true
        }
    }
}
