package com.innovation313.roshankhata.ui

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.BalancePrivacy
import com.innovation313.roshankhata.data.Routine

/** What the bell's page and Home's strip draw alike of the day's work (24 Dec 2026). */
object RoutineUi {

    /** One short bar for each step that counts, the done ones green; nothing to count, no bars. */
    fun bars(box: LinearLayout, day: Routine.Day) {
        box.removeAllViews()
        box.visibility = if (day.total > 0) View.VISIBLE else View.GONE
        val gap = (4 * box.resources.displayMetrics.density).toInt()
        repeat(day.total) { i ->
            box.addView(View(box.context).apply {
                setBackgroundColor(ContextCompat.getColor(context, if (i < day.done) R.color.brand_green_text else R.color.page_line))
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { if (i > 0) marginStart = gap })
        }
    }

    /** Money as this person may see it now: dots while the eye is shut, on the list as on Home. */
    fun money(context: Context): (Double) -> String {
        val shut = BalancePrivacy.totalsHidden(context)
        return { v -> if (shut) BalancePrivacy.MASK_SHORT else Format.moneyLtr(v) }
    }
}
