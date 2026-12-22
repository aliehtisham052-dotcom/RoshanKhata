package com.innovation313.roshankhata.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.ShopCountry
import com.innovation313.roshankhata.data.ViewerMode
import com.innovation313.roshankhata.data.ZoneWatch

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
    fun paint(activity: Activity, note: TextView) {
        // A helper's copy is dated by the owner's phone; its reader cannot put anything right.
        val check = if (ViewerMode.isOn(activity)) null else ZoneWatch.check(prefs(activity).getString(KEY, null), ShopCountry.current)
        check?.keep?.let { keep(activity, it) }
        val change = check?.change
        note.visibility = if (change == null) View.GONE else View.VISIBLE
        if (change == null) return
        note.text = activity.getString(R.string.zone_note, Format.ltr(change.expected), Format.ltr(change.now))
        note.setOnClickListener { ask(activity, note, change) }
    }

    private fun keep(context: Context, zone: String) { prefs(context).edit().putString(KEY, zone).apply() }

    private fun ask(activity: Activity, note: TextView, change: ZoneWatch.Change) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.zone_title)
            .setMessage(activity.getString(R.string.zone_body, Format.ltr(change.expected), Format.ltr(change.now)))
            .setPositiveButton(R.string.zone_settings) { _, _ ->
                runCatching { activity.startActivity(Intent(android.provider.Settings.ACTION_DATE_SETTINGS)) }
                    .onFailure { Toast.makeText(activity, R.string.zone_title, Toast.LENGTH_SHORT).show() }
            }
            .setNegativeButton(R.string.zone_ok) { _, _ ->
                keep(activity, java.util.TimeZone.getDefault().id)
                note.visibility = View.GONE
            }
            .show()
    }
}
