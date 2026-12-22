package com.innovation313.roshankhata.ui

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.TextView
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.PartyPick
import com.innovation313.roshankhata.data.PartyWithBalance

/**
 * A form's "customer or supplier" box (22 Dec 2026, RK-003): the rows show the phone under the name, so two accounts with
 * one name can be told apart, and the picked row's id is kept with the box ([pickedId]) for Save and for a rebuilt screen.
 *
 * [offered] is what the list shows; [all] is what a typed name is looked up in, so a form that offers only some accounts
 * can still say why another one is refused. [onPicked] runs when a row is tapped.
 */
class PartyBox(
    private val box: AutoCompleteTextView,
    offered: List<PartyWithBalance>,
    private val all: List<PartyWithBalance>,
    private val onPicked: (PartyWithBalance) -> Unit = {}
) {
    /** The account chosen from the list, or the one the record already has. Typing the name again lets go of it. */
    var pickedId: Long? = null
        private set

    init {
        box.setAdapter(Rows(box.context, offered.map { Row(it) }))
        box.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { pickedId = null }
        })
        // The box writes the name first (the watcher above lets go of the last pick), then tells which row it was.
        box.setOnItemClickListener { parent, _, position, _ ->
            val party = (parent.getItemAtPosition(position) as? Row)?.party ?: return@setOnItemClickListener
            pickedId = party.id
            onPicked(party)
        }
    }

    /** The account the form opens on: called after the box's text is set, which would let go of it. */
    fun keep(id: Long?) { pickedId = id }

    fun found(): PartyPick.Found = PartyPick.resolve(all, box.text.toString(), pickedId)

    private class Row(val party: PartyWithBalance) {
        // ArrayAdapter searches this and the box shows it: the name alone.
        override fun toString(): String = party.name
    }

    private class Rows(context: Context, rows: List<Row>) : ArrayAdapter<Row>(context, R.layout.item_suggestion, R.id.tvSuggestion, rows) {
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_suggestion, parent, false)
            val party = getItem(position)?.party
            view.findViewById<TextView>(R.id.tvSuggestion).text = party?.name.orEmpty()
            val phone = party?.phone?.trim().orEmpty()
            view.findViewById<TextView>(R.id.tvSuggestionSub).apply {
                visibility = if (phone.isEmpty()) View.GONE else View.VISIBLE
                text = if (phone.isEmpty()) "" else Format.ltr(phone)
            }
            return view
        }
    }
}
