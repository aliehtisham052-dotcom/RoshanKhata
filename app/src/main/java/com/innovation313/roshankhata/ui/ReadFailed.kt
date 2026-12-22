package com.innovation313.roshankhata.ui

import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.innovation313.roshankhata.R

/**
 * A read that failed, said as that (22 Dec 2026, RK-195): "could not read your book, nothing is lost" and Try again,
 * never the empty words ("no seal yet") or the off ones, which tell a shop with sixty seals that it has none.
 */
object ReadFailed {

    /** Fills [box] with the words and the button; [clear] empties it once a read came through. */
    fun show(box: ViewGroup, retry: () -> Unit) {
        val context = box.context
        val d = context.resources.displayMetrics.density
        box.removeAllViews()
        box.addView(TextView(context).apply {
            setText(R.string.read_failed)
            textSize = 14f
            textAlignment = TextView.TEXT_ALIGNMENT_VIEW_START
            setTextColor(ContextCompat.getColor(context, R.color.red_gave_text))
        }, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        box.addView(MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            setText(R.string.try_again)
            isAllCaps = false
            letterSpacing = 0f
            minHeight = (48 * d).toInt()
            setTextColor(ContextCompat.getColor(context, R.color.brand_green_text))
            setOnClickListener { retry() }
        }, LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        box.visibility = ViewGroup.VISIBLE
    }

    fun clear(box: ViewGroup) {
        box.removeAllViews()
        box.visibility = ViewGroup.GONE
    }
}
