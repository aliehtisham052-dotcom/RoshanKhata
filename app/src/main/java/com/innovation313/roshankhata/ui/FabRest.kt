package com.innovation313.roshankhata.ui

import android.app.Activity
import android.view.ViewGroup
import androidx.annotation.IdRes
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton

/**
 * A list's add button keeps out of the way while the owner reads down the list (23 Dec 2026, one rule for every such
 * screen; on Products since 2 Nov, his photo): its "+" alone while scrolling down, the words again on the way back up or
 * at the top. A button docked across the foot (larger text, a phone on its side) covers nothing and keeps its words.
 */
object FabRest {
    fun on(activity: Activity, @IdRes fabId: Int, @IdRes listId: Int) {
        val fab = activity.findViewById<ExtendedFloatingActionButton>(fabId) ?: return
        val list = activity.findViewById<RecyclerView>(listId) ?: return
        // "+" alone says nothing to TalkBack.
        fab.contentDescription = fab.text
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val floats = fab.isExtended.not() || fab.layoutParams.width == ViewGroup.LayoutParams.WRAP_CONTENT
                if (!floats) return
                val atTop = !recyclerView.canScrollVertically(-1)
                if (dy > 6 && fab.isExtended && !atTop) fab.shrink()
                else if ((dy < -6 || atTop) && !fab.isExtended) fab.extend()
            }
        })
    }
}
