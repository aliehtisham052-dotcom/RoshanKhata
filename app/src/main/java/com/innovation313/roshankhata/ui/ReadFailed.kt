package com.innovation313.roshankhata.ui

import android.app.Activity
import android.util.Log
import android.view.View
import com.google.android.material.snackbar.Snackbar
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.LogText
import kotlinx.coroutines.CancellationException

/**
 * A list or report the book could not give (22 Dec 2026, BC-1870): expiry, products, supplier rates, seasons, schemes and a
 * product's customers stayed blank, or said nothing at all, when their read failed, and a blank page reads as "none".
 * One line at the foot of the screen says it could not be read, nothing is lost, and tries again on a tap.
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
}
