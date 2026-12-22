package com.innovation313.roshankhata.ui

import android.text.InputFilter
import android.widget.EditText

/**
 * A value already in the book, put into its box whole (22 Dec 2026, RK-117). The boxes now stop at a length, and that
 * limit also cuts text set from code: opening an old, longer note only to correct the amount would have shortened the
 * note without a word. A box given something longer than it takes lets go of its limit for that form.
 */
fun EditText.setKept(text: String) {
    if (filters.any { it is InputFilter.LengthFilter && it.max < text.length }) {
        filters = filters.filterNot { it is InputFilter.LengthFilter }.toTypedArray()
    }
    setText(text)
}
