package com.innovation313.roshankhata.ui

import android.app.Activity
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.LogText
import kotlinx.coroutines.CancellationException

/**
 * A list or report the book could not give (22 Dec 2026, BC-1870): expiry, products, supplier rates, seasons, schemes and a
 * product's customers stayed blank, or said nothing at all, when their read failed, and a blank page reads as "none".
 * One line at the foot of the screen says it could not be read, nothing is lost, and tries again on a tap ([say]).
 * Where the page keeps a place for it ([show]), the same words and button stand in the page itself (RK-195): never the
 * empty words ("no seal yet") or the off ones, which tell a shop with sixty seals that it has none.
 */
object ReadFailed {

    /** [block]'s answer, or null once the failure is on the screen; a cancelled read (the screen left) says nothing. */
    suspend fun <T : Any> read(activity: Activity, retry: () -> Unit, block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            say(activity, e, retry)
            null
        }

    /** Call on the main thread. */
    fun say(activity: Activity, e: Throwable, retry: () -> Unit) {
        Log.w("RoshanKhata", "a list was not read: " + LogText.trace(e))
        if (activity.isFinishing || activity.isDestroyed) return
        val root = activity.findViewById<View>(android.R.id.content) ?: return
        Snackbar.make(root, R.string.read_failed, Snackbar.LENGTH_INDEFINITE)
            .setTextMaxLines(5)
            .setAction(R.string.try_again) { retry() }
            .show()
    }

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
