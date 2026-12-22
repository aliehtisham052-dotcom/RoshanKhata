package com.innovation313.roshankhata.ui

import android.text.InputFilter
import android.widget.EditText

/**
 * Makes room in a box with a length limit for a value the book already holds (22 Dec 2026): a limit is for typing.
 * Without this a name saved before the box had one would be cut as it is shown, and saved cut. Call it just before
 * the value is put in; a shorter value leaves the limit as it is.
 */
fun EditText.letIn(value: CharSequence?) {
    val length = value?.length ?: return
    if (filters.any { it is InputFilter.LengthFilter && it.max < length }) {
        filters = filters.map { if (it is InputFilter.LengthFilter && it.max < length) InputFilter.LengthFilter(length) else it }.toTypedArray()
    }
}
