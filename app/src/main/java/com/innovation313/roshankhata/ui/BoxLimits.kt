package com.innovation313.roshankhata.ui

import android.text.InputFilter
import android.widget.AutoCompleteTextView
import android.widget.EditText

/**
 * The layouts' maxLength keeps a slip of the thumb from filling a box, but Android applies it to text put in by code and
 * picked from a list too: a longer name already in the book would be cut and then saved cut. What the book holds always fits.
 */
object BoxLimits {

    /** [text] into [box], whole: the limit gives way to a stored text longer than it. */
    fun put(box: EditText, text: String?) {
        roomFor(box, text?.length ?: 0)
        // On a suggestion box, without opening its list over the form.
        if (box is AutoCompleteTextView) box.setText(text.orEmpty(), false) else box.setText(text.orEmpty())
    }

    /** Lifts [box]'s limit when something [longest] letters long may be put in it (the longest name its list offers). */
    fun roomFor(box: EditText, longest: Int) {
        // The one rule of all four helpers (23 Dec 2026, R5a-41): the limit grows to what is put in, and typing on is still limited.
        if (box.filters.any { it is InputFilter.LengthFilter && it.max < longest })
            box.filters = box.filters.map { if (it is InputFilter.LengthFilter && it.max < longest) InputFilter.LengthFilter(longest) else it }.toTypedArray()
    }
}
