package com.innovation313.roshankhata.ui

import android.widget.EditText

/**
 * A value already in the book, put into its box whole (22 Dec 2026, RK-117). The boxes now stop at a length, and that
 * limit also cuts text set from code: opening an old, longer note only to correct the amount would have shortened the
 * note without a word. The limit gives way to it ([BoxLimits]).
 */
fun EditText.setKept(text: String) {
    BoxLimits.roomFor(this, text.length)
    setText(text)
}
