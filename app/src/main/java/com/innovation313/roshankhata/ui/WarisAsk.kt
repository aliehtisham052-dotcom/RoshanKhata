package com.innovation313.roshankhata.ui

import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.WarisWorker
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.Waris
import com.innovation313.roshankhata.data.WarisAndroid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Home's question for the owner (Waris ki Chaabi, 4 Nov 2026): while an heir's request waits — neither refused nor
 * allowed — every time Home opens, "<name> asked to open your book. It opens on <date> unless you refuse." with
 * Refuse and Allow now; once that day has come, that the book is open to them now (7 Nov 2026, W9). The relays are
 * read at most every six hours ([WarisAndroid.checkIfDue]); between, the last word read is used. Never on a helper's
 * read-only phone, never to a cashier on a counter.
 *
 * With no request waiting, a refusal some relay has not taken yet is said instead (W6), and asked of the relays again
 * in the background.
 */
object WarisAsk {

    @Volatile private var showing = false

    /** [takeOver]: this phone only watches the heirs, and why (22 Dec 2026, H7-05); null when it looks after them. */
    private class Found(val ask: Pair<Waris.HeirEntry, Waris.HeirView>?, val refusalOwed: Boolean, val takeOver: Waris.Owner.Ask?)

    /** The take-over question is put once a start of the app until it is answered; the Waris page keeps it. */
    @Volatile private var askedTakeOver = false

    fun onHome(activity: AppCompatActivity) {
        if (!WarisAndroid.ownerMay(activity)) return
        val app = activity.applicationContext
        activity.lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) {
                runCatching {
                    val owner = WarisAndroid.owner(app)
                    val read = WarisAndroid.checkIfDue(app)
                    // "No, my other phone": nothing of the heirs is said here any more (the owner, 22 Dec 2026).
                    if (owner.state() == null || owner.asking()?.left == true) return@runCatching null
                    val views = read ?: owner.views()
                    val heirs = owner.heirs()
                    Found(
                        views.values.filter { it.pending }.sortedBy { it.openAt ?: Long.MAX_VALUE }
                            .firstNotNullOfOrNull { v -> heirs.firstOrNull { it.hid == v.hid && it.linked }?.let { it to v } },
                        owner.refuseLeft().isNotEmpty(), owner.asking()
                    )
                }.getOrNull()
            } ?: return@launch
            if (showing || activity.isFinishing || activity.isDestroyed ||
                !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
            val ask = found.ask
            val watching = found.takeOver
            if (ask != null) show(activity, ask.first, ask.second)
            // A book restored on a new phone: it asks before it looks after the heirs (the owner, 22 Dec 2026).
            else if (watching != null && watching.restored && !askedTakeOver) {
                askedTakeOver = true
                askTakeOver(activity)
            }
            // Another phone took over: said once, so a take-over that was not the owner's own does not pass in silence (23 Dec 2026).
            else if (watching != null && !watching.restored && !watching.told) tellMoved(activity)
            else if (found.refusalOwed) {
                // A retry is waiting (one that was cut short, by a phone restarted or cleared, is queued again).
                WarisWorker.retryRefusal(app, restart = false)
                tellOwed(activity)
            }
        }
    }

    private fun show(activity: AppCompatActivity, heir: Waris.HeirEntry, v: Waris.HeirView) {
        val name = Format.isolate(heir.name)
        val body = v.openAt?.let { WarisAndroid.askedWords(activity, heir.name, it) }
            ?: activity.getString(R.string.waris_ask_body, name)
        showing = true
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.waris_asked_title)
            .setMessage(body)
            .setPositiveButton(R.string.waris_refuse) { _, _ -> decide(activity, heir, refuse = true) }
            .setNeutralButton(R.string.waris_allow_now) { _, _ ->
                MaterialAlertDialogBuilder(activity)
                    .setTitle(R.string.waris_allow_now)
                    .setMessage(activity.getString(R.string.waris_allow_body, name))
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.waris_allow_now) { _, _ -> decide(activity, heir, refuse = false) }
                    .show()
            }
            .setNegativeButton(R.string.close, null)
            .setOnDismissListener { showing = false }
            .show()
    }

    private fun askTakeOver(activity: AppCompatActivity) {
        showing = true
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.waris_title)
            .setMessage(R.string.waris_ask_restored)
            .setNeutralButton(R.string.close, null)
            .setNegativeButton(R.string.waris_not_this_phone) { _, _ -> leave(activity) }
            .setPositiveButton(R.string.waris_take_over) { _, _ ->
                activity.startActivity(android.content.Intent(activity, com.innovation313.roshankhata.WarisActivity::class.java))
            }
            .setOnDismissListener { showing = false }
            .show()
    }

    /** Another phone looks after the heirs now ([Waris.Owner.movedTold]): said once, with the way to take them back. */
    private fun tellMoved(activity: AppCompatActivity) {
        val app = activity.applicationContext
        showing = true
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.waris_title)
            .setMessage(R.string.waris_ask_moved)
            .setPositiveButton(R.string.ok, null)
            .setNegativeButton(R.string.waris_take_over) { _, _ ->
                activity.startActivity(android.content.Intent(activity, com.innovation313.roshankhata.WarisActivity::class.java))
            }
            .setOnDismissListener {
                showing = false
                // Not while the screen is only being turned or closed: then it was not read, and is said again.
                if (!activity.isChangingConfigurations && !activity.isFinishing)
                    AppScope.launch(Dispatchers.IO) { runCatching { WarisAndroid.owner(app).movedTold() } }
            }
            .show()
    }

    /** "No, my other phone": answered for good, and what that means said once. */
    private fun leave(activity: AppCompatActivity) {
        val app = activity.applicationContext
        activity.lifecycleScope.launch {
            val done = runCatching { AppScope.async(Dispatchers.IO) { WarisAndroid.owner(app).leaveToOther() }.await() }.isSuccess
            if (activity.isFinishing || activity.isDestroyed) return@launch
            MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.waris_title)
                .setMessage(if (done) R.string.waris_left else R.string.waris_action_failed)
                .setPositiveButton(R.string.ok, null)
                .show()
        }
    }

    /** A refusal not on every relay yet: said every time Home opens until each has it, as a request is. */
    private fun tellOwed(activity: AppCompatActivity) {
        showing = true
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.waris_title)
            .setMessage(R.string.waris_refusal_partial)
            .setPositiveButton(R.string.ok, null)
            .setOnDismissListener { showing = false }
            .show()
    }

    private fun decide(activity: AppCompatActivity, heir: Waris.HeirEntry, refuse: Boolean) {
        val app = activity.applicationContext
        activity.lifecycleScope.launch {
            // On the app's scope: leaving Home never cuts a refusal half way (a relay that missed it is asked again
            // in the background, and at every status run in any case).
            val r = runCatching {
                AppScope.async {
                    if (refuse) WarisAndroid.refuse(app, heir.hid) else WarisAndroid.owner(app).allow(heir.hid)
                }.await()
            }.getOrNull()
            if (activity.isFinishing || activity.isDestroyed) return@launch
            // A refusal that did not go through is not "no internet" in a toast (24 Dec 2026, BC-3497): the request is still
            // open and the heir's days run on, whatever the reason was.
            if (r !is Waris.Result.Done) {
                val failed = activity.getString(if (refuse) R.string.waris_refuse_failed else R.string.waris_action_failed)
                val reason = (r as? Waris.Result.Failed)?.let { WarisWords.why(it.why) }?.let { activity.getString(it) }
                MaterialAlertDialogBuilder(activity).setTitle(R.string.waris_title)
                    .setMessage(listOfNotNull(failed, reason).joinToString("\n\n"))
                    .setPositiveButton(R.string.ok, null).show()
                return@launch
            }
            val words = when {
                refuse && r.partly -> activity.getString(R.string.waris_refusal_partial)
                else -> activity.getString(if (refuse) R.string.waris_refused else R.string.waris_allowed)
            }
            Toast.makeText(activity, words, Toast.LENGTH_LONG).show()
        }
    }
}
