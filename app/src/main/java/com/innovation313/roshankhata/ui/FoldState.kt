package com.innovation313.roshankhata.ui

import android.view.View
import androidx.core.view.ViewCompat
import com.innovation313.roshankhata.R

/**
 * One way a fold says whether it is open (22 Dec 2026, RK-200): [spoken] tells a screen reader "Open" or "Closed", and
 * the [chevron], when there is one, turns over. The chevron must point down when closed (ic_chevron_down), which reads
 * the same from the right and from the left.
 */
object FoldState {
    fun show(spoken: View, open: Boolean, chevron: View? = null) {
        ViewCompat.setStateDescription(spoken, spoken.context.getString(if (open) R.string.state_open else R.string.state_closed))
        chevron?.rotation = if (open) 180f else 0f
    }
}
