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

    private class Found(val ask: Pair<Waris.HeirEntry, Waris.HeirView>?, val refusalOwed: Boolean, val takeOver: List<Waris.HeirEntry>? = null)

    fun onHome(activity: AppCompatActivity) {
        if (!WarisAndroid.ownerMay(activity)) return
        val app = activity.applicationContext
        activity.lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) {
                runCatching {
                    val owner = WarisAndroid.owner(app)
                    // A vault that came with a restored copy (the owner, 22 Dec 2026): asked before anything of it runs here.
                    if (owner.askPending()) return@runCatching Found(null, false, owner.waitingHeirs())
                    val read = WarisAndroid.checkIfDue(app)
                    if (owner.state() == null) return@runCatching null
                    val views = read ?: owner.views()
                    val heirs = owner.heirs()
                    Found(
                        views.values.filter { it.pending }.sortedBy { it.openAt ?: Long.MAX_VALUE }
                            .firstNotNullOfOrNull { v -> heirs.firstOrNull { it.hid == v.hid && it.linked }?.let { it to v } },
                        owner.refuseLeft().isNotEmpty()
                    )
                }.getOrNull()
            } ?: return@launch
            if (showing || activity.isFinishing || activity.isDestroyed ||
                !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
            val ask = found.ask
            if (found.takeOver != null) askWho(activity, found.takeOver)
            else if (ask != null) show(activity, ask.first, ask.second)
            else if (found.refusalOwed) {
                // A retry is waiting (one that was cut short, by a phone restarted or cleared, is queued again).
                WarisWorker.retryRefusal(app, restart = false)
                tellOwed(activity)
            }
        }
    }

    /**
     * "This backup names heirs. Does this phone look after them now?" - every time Home opens until it is answered: while it
     * waits, nobody on this phone can refuse an heir. Yes asks which of them stay (one taken off after the copy was made is
     * still in it); no lets the keys go and leaves the other phone in charge.
     */
    fun askWho(activity: AppCompatActivity, heirs: List<Waris.HeirEntry>, done: () -> Unit = {}) {
        val names = heirs.map { Format.isolate(it.name) }
        fun run(work: suspend () -> Waris.Result?) {
            val app = activity.applicationContext
            activity.lifecycleScope.launch {
                val r = runCatching { AppScope.async { work() }.await() }
                if (activity.isFinishing || activity.isDestroyed) return@launch
                if (r.isFailure || r.getOrNull() is Waris.Result.Failed) Toast.makeText(app, R.string.waris_offline, Toast.LENGTH_LONG).show()
                done()
            }
        }
        val app = activity.applicationContext
        showing = true
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.waris_title)
            .setMessage(activity.getString(R.string.waris_restore_ask, names.joinToString(", ").ifEmpty { "\u2014" }))
            .setPositiveButton(R.string.waris_restore_yes) { _, _ ->
                val stay = BooleanArray(heirs.size) { true }
                fun go() = run { WarisAndroid.owner(app).takeOver(heirs.filterIndexed { i, _ -> stay[i] }.map { it.hid }.toSet(), WarisAndroid.book(app)) }
                if (heirs.isEmpty()) go()
                else MaterialAlertDialogBuilder(activity)
                    .setTitle(R.string.waris_restore_pick)
                    .setMultiChoiceItems(names.toTypedArray(), stay) { _, i, on -> stay[i] = on }
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.ok) { _, _ -> go() }
                    .show()
            }
            .setNegativeButton(R.string.waris_restore_no) { _, _ -> run { WarisAndroid.owner(app).leaveToOther(); null } }
            .setNeutralButton(R.string.close, null)
            .setOnDismissListener { showing = false }
            .show()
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
            val words = when {
                r is Waris.Result.Done && refuse && r.partly -> activity.getString(R.string.waris_refusal_partial)
                r is Waris.Result.Done -> activity.getString(if (refuse) R.string.waris_refused else R.string.waris_allowed)
                else -> activity.getString(R.string.waris_offline)
            }
            Toast.makeText(activity, words, Toast.LENGTH_LONG).show()
        }
    }
}
