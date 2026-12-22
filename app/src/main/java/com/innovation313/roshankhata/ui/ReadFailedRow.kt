package com.innovation313.roshankhata.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.innovation313.roshankhata.R

/**
 * The row a list shows when the book could not be read (22 Dec 2026): what happened, and Try again. A failed read drawn as
 * an empty list tells the owner that nothing is due, or that nothing was ever written.
 */
object ReadFailedRow {

    fun add(list: ViewGroup, retry: () -> Unit) {
        val row = LayoutInflater.from(list.context).inflate(R.layout.view_read_failed_row, list, false)
        TextFit.relax(row)
        row.findViewById<View>(R.id.btnReadRetry).setOnClickListener { retry() }
        list.addView(row)
    }
}
