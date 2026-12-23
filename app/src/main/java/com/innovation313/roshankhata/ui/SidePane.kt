package com.innovation313.roshankhata.ui

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.MATCH_CONSTRAINT_PERCENT
import androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
import androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.innovation313.roshankhata.R

/**
 * A phone on its side (23 Dec 2026, BC-2564): Home, Khata and a customer's page each stood their whole header above the
 * list, about 330 dp of it, so no row was left to see. In a short, wide window the header goes to the reading start with a
 * scroll of its own, as wide as a small phone, and the list has the other side from top to bottom. An upright phone is
 * untouched.
 */
object SidePane {

    private const val SHORT_DP = 480
    private const val WIDE_DP = 560
    /** The header's share of the width: 320 dp and more on every phone wide enough. */
    private const val SHARE = 0.47f

    fun splits(widthDp: Int, heightDp: Int): Boolean = heightDp in 1 until SHORT_DP && widthDp >= WIDE_DP

    /**
     * Call after setContentView and before ScreenInsets. [beside]: what stood under the header and now stands beside it.
     * [under]: what stays at the foot, and now of the header's side only, from the highest to the lowest.
     */
    fun on(activity: Activity, beside: List<Int>, under: List<Int> = emptyList()) {
        val config = activity.resources.configuration
        if (!splits(config.screenWidthDp, config.screenHeightDp)) return
        val header = activity.findViewById<View>(R.id.header) ?: return
        val root = header.parent as? ConstraintLayout ?: return
        val at = root.indexOfChild(header)
        root.removeView(header)
        val pane = NestedScrollView(activity).apply {
            id = R.id.side_pane
            // Home's page lets its children draw past their edges; what scrolls here must not.
            outlineProvider = android.view.ViewOutlineProvider.BOUNDS
            clipToOutline = true
            addView(header, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        root.addView(pane, at, ConstraintLayout.LayoutParams(0, 0).apply {
            startToStart = PARENT_ID
            endToEnd = PARENT_ID
            horizontalBias = 0f
            matchConstraintDefaultWidth = MATCH_CONSTRAINT_PERCENT
            matchConstraintPercentWidth = SHARE
            topToTop = PARENT_ID
            if (under.isEmpty()) bottomToBottom = PARENT_ID else bottomToTop = under.first()
        })
        // The header's own colour behind the clock over the other half too.
        val band = View(activity).apply {
            id = R.id.side_band
            setBackgroundColor(ContextCompat.getColor(activity, R.color.header_light_top))
        }
        root.addView(band, at, ConstraintLayout.LayoutParams(0, 1).apply {
            startToEnd = R.id.side_pane
            endToEnd = PARENT_ID
            topToTop = PARENT_ID
        })
        ViewCompat.setOnApplyWindowInsetsListener(band) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()).top
            // Never 0: in this layout 0 means "as tall as the constraints say".
            v.layoutParams = v.layoutParams.apply { height = maxOf(1, top) }
            insets
        }
        for (id in beside) place(root, id) {
            if (startToStart == PARENT_ID) startToStart = UNSET
            startToEnd = R.id.side_pane
            if (topToBottom == R.id.header) topToBottom = R.id.side_band
            if (bottomToTop in under) { bottomToTop = UNSET; bottomToBottom = PARENT_ID }
        }
        for (id in under) place(root, id) { endToEnd = R.id.side_pane }
    }

    private fun place(root: ConstraintLayout, id: Int, change: ConstraintLayout.LayoutParams.() -> Unit) {
        val v = root.findViewById<View>(id)?.takeIf { it.parent === root } ?: return
        v.layoutParams = (v.layoutParams as ConstraintLayout.LayoutParams).apply(change)
    }
}
