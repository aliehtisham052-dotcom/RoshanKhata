package com.innovation313.roshankhata.ui

import android.text.InputFilter
import android.widget.EditText

/**
 * Puts text the book already holds into a box that has a length limit (22 Dec 2026). A limit is a filter, and a filter
 * works on setText too: a note longer than the limit would be cut as its edit form opened, and saved cut. Here the limit
 * grows to the text it is given, so nothing already written is lost; typing on is still limited.
 */
fun EditText.putWhole(text: String?) {
    val whole = text.orEmpty()
    filters = filters.map { f ->
        if (f is InputFilter.LengthFilter && f.max < whole.length) InputFilter.LengthFilter(whole.length) else f
    }.toTypedArray()
    setText(whole)
}
