package com.innovation313.roshankhata.ui

import android.content.Context
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Businesses

/** The question before a shop is deleted, or all are erased, while a shared copy is still out there. */
object SharingWords {
    /** What is left out there, and what has ended already: Cancel keeps the books, not the sharing (24 Dec 2026, R3a-04). */
    fun left(context: Context, end: Businesses.SharingEnd): String = listOfNotNull(
        context.getString(R.string.erase_sharing_left, end.left.joinToString(", ")),
        if (end.ended.isEmpty()) null else context.getString(R.string.erase_sharing_ended, end.ended.joinToString(", "))
    ).joinToString("\n\n")
}
