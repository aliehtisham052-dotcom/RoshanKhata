package com.innovation313.roshankhata.ui

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
import androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
import com.innovation313.roshankhata.R

/**
 * The page's add button at larger text, and on a phone on its side (23 Dec 2026, BC-2565): floating, it had grown over the
 * name and the figure of the last row in sight. There it stands at the foot, across the list's width, and the list ends
 * above it. At the normal size it floats as designed.
 */
object FabDock {

    fun docks(fontScale: Float, split: Boolean): Boolean = split || fontScale >= TextFit.STACK_SCALE

    fun on(activity: Activity, fabId: Int, listId: Int) {
        val fab = activity.findViewById<View>(fabId) ?: return
        val list = activity.findViewById<View>(listId) ?: return
        val split = activity.findViewById<View>(R.id.side_pane) != null
        if (!docks(activity.resources.configuration.fontScale, split)) return
        val dp = activity.resources.displayMetrics.density
        fun ViewGroup.MarginLayoutParams.edges() = setMargins((16 * dp).toInt(), (8 * dp).toInt(), (16 * dp).toInt(), (8 * dp).toInt())
        val parent = fab.parent
        if (parent is ConstraintLayout && list.parent === parent) {
            fab.layoutParams = (fab.layoutParams as ConstraintLayout.LayoutParams).apply {
                width = 0
                if (split) startToEnd = R.id.side_pane else startToStart = PARENT_ID
                edges()
            }
            // With the button away (choosing rows, an empty book) the list runs to the foot again, and keeps its own room there.
            list.layoutParams = (list.layoutParams as ConstraintLayout.LayoutParams).apply { bottomToBottom = UNSET; bottomToTop = fabId }
        } else {
            val page = (parent as? View)?.parent as? LinearLayout ?: return
            (parent as ViewGroup).removeView(fab)
            page.addView(fab, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { edges() })
            list.setPaddingRelative(list.paddingStart, list.paddingTop, list.paddingEnd, (8 * dp).toInt())
        }
    }
}
