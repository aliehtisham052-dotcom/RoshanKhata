package com.innovation313.roshankhata.ui

import android.view.View
import android.view.ViewTreeObserver
import android.widget.HorizontalScrollView

/**
 * A sideways row put back at its reading start (23 Dec 2026, BC-2743): `scrollTo(0, 0)` is its left edge, which in Urdu, Sindhi, Arabic
 * and Farsi is its far END, so the first chips of a new set (Stop, an answer's own questions) stood out of sight and the row looked the
 * same after every answer. Measured once the new set is laid out, just before it is drawn.
 */
object RowStart {

    /** Where the reading start of a row [content] wide stands in a window [window] wide. Public for the test. */
    fun at(rtl: Boolean, content: Int, window: Int): Int = if (rtl) (content - window).coerceAtLeast(0) else 0

    fun show(row: HorizontalScrollView) {
        val content = row.getChildAt(0) ?: return
        row.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                row.viewTreeObserver.removeOnPreDrawListener(this)
                row.scrollTo(at(row.layoutDirection == View.LAYOUT_DIRECTION_RTL, content.width, row.width - row.paddingLeft - row.paddingRight), 0)
                return true
            }
        })
    }
}
