package com.innovation313.roshankhata.ui

import android.view.View
import android.view.ViewTreeObserver
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Room for a search's results (22 Dec 2026): with the keyboard up on a small phone the screen's own header left less than
 * one row of the list in sight. While [box] has the cursor AND the keyboard is up, the rows named by [rows] step aside;
 * they come back when either ends. The keyboard is asked for as well as the cursor, because a box can keep the cursor
 * long after the typing is over (and older Androids give it to the first box of a new screen), and a header that stayed
 * away then would read as lost. [back] runs once they are back, for a row the screen itself put away meanwhile.
 */
object SearchRoom {

    /** The keyboard's Search key puts the keyboard away: the results are already listed as the letters are typed. */
    fun searchKey(box: EditText) {
        box.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_SEARCH) return@setOnEditorActionListener false
            ViewCompat.getWindowInsetsController(box)?.hide(WindowInsetsCompat.Type.ime())
            true
        }
    }

    fun watch(box: EditText, rows: List<View>, back: () -> Unit = {}) {
        searchKey(box)
        val before = HashMap<View, Int>()
        fun apply() {
            val typing = box.hasFocus() &&
                ViewCompat.getRootWindowInsets(box)?.isVisible(WindowInsetsCompat.Type.ime()) == true
            if (typing && before.isEmpty()) {
                for (row in rows) {
                    before[row] = row.visibility
                    row.visibility = View.GONE
                }
            } else if (!typing && before.isNotEmpty()) {
                for ((row, was) in before) row.visibility = was
                before.clear()
                back()
            }
        }
        // Posted: a row's visibility is not changed in the middle of the layout pass that reported the keyboard.
        val look = ViewTreeObserver.OnGlobalLayoutListener { box.post { apply() } }
        box.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = box.viewTreeObserver.addOnGlobalLayoutListener(look)
            override fun onViewDetachedFromWindow(v: View) = box.viewTreeObserver.removeOnGlobalLayoutListener(look)
        })
        if (box.isAttachedToWindow) box.viewTreeObserver.addOnGlobalLayoutListener(look)
    }
}
