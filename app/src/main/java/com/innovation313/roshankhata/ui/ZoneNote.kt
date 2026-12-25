package com.innovation313.roshankhata.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.DueDays
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.ShopCountry
import com.innovation313.roshankhata.data.ViewerMode
import com.innovation313.roshankhata.data.ZoneWatch
import com.innovation313.roshankhata.data.syncSql
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Home's note when this phone's time zone is not the one the book's days were written in (H3-11, the owner's yes 22 Dec
 * 2026). The rule is [ZoneWatch]; the zone this phone was last used in is kept here, for the phone (its clock is one for
 * all its shops). Nothing of the book is read or changed.
 */
object ZoneNote {

    private const val PREFS = "device_zone"
    private const val KEY = "zone"

    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Shows or hides [note]; called as Home comes forward, so a zone put right in the settings clears it. */
    fun paint(activity: ComponentActivity, note: TextView) {
        activity.lifecycleScope.launch {
            // Off the main thread: the file's first read waits for the disk (BC-600).
            val change = withContext(Dispatchers.IO) { look(activity) }
            note.visibility = if (change == null) View.GONE else View.VISIBLE
            if (change == null) return@launch
            note.text = activity.getString(R.string.zone_note, Format.ltr(change.expected), Format.ltr(change.now))
            note.setOnClickListener { ask(activity, note, change) }
        }
    }

    private suspend fun look(context: Context): ZoneWatch.Change? {
        // A helper's copy is dated by the owner's phone; its reader cannot put anything right.
        if (ViewerMode.isOn(context)) return null
        // The due days of the open shop follow this phone's zone, whatever the owner answers below (24 Dec 2026).
        followDueDays(context)
        val check = ZoneWatch.check(prefs(context).getString(KEY, null), ShopCountry.current)
        check.keep?.let { keep(context, it) }
        return check.change
    }

    /** The due days as this phone's zone has them ([DueDays]); off the main thread, and before a notice counts them. */
    suspend fun followDueDays(context: Context) {
        runCatching { DueDays.follow(KhataDatabase.get(context).syncSql()) }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
    }

    private fun keep(context: Context, zone: String) { prefs(context).edit().putString(KEY, zone).apply() }

    private fun ask(activity: Activity, note: TextView, change: ZoneWatch.Change) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.zone_title)
            .setMessage(activity.getString(R.string.zone_body, Format.ltr(change.expected), Format.ltr(change.now)))
            .setPositiveButton(R.string.zone_settings) { _, _ ->
                runCatching { activity.startActivity(Intent(android.provider.Settings.ACTION_DATE_SETTINGS)) }
                    .onFailure { Toast.makeText(activity, R.string.zone_settings_failed, Toast.LENGTH_SHORT).show() }
            }
            .setNegativeButton(R.string.zone_ok) { _, _ ->
                keep(activity, java.util.TimeZone.getDefault().id)
                note.visibility = View.GONE
            }
            .show()
    }
}
