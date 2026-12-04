package com.innovation313.roshankhata.data

import android.content.Context

/**
 * Which customer had a reminder opened, a PDF shared or a statement shared, and when, for 30 days (D71, 4 Dec 2026), so Hudhud can answer
 * "who did we send something to today". Only the customer's id, the kind and the time are kept, never any message text. The app hands the
 * text or file to WhatsApp (or another app) and cannot see Send, so a mark means "opened" or "shared", never "delivered".
 *
 * Kept per business (party ids repeat across shops), on this phone only. The rules (30 days, 500 marks, one mark for the same customer and
 * kind within a minute) are [HudhudSendLog]'s. Every failure is swallowed: a log must never crash the app.
 */
object SendLog {

    private const val PREFS = "send_log"
    private const val KEY = "marks"

    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS + Businesses.suffix(context), Context.MODE_PRIVATE)

    fun record(context: Context, partyId: Long, kind: SentKind, now: Long = System.currentTimeMillis()) {
        try {
            val p = prefs(context)
            val all = HudhudSendLog.decode(p.getString(KEY, "").orEmpty())
            p.edit().putString(KEY, HudhudSendLog.encode(HudhudSendLog.add(all, SentMark(partyId, kind, now), now))).apply()
        } catch (e: Exception) {
            // A log must never crash the app.
        }
    }

    /** The marks made at [from] or later, oldest first; empty when nothing can be read. */
    fun marks(context: Context, from: Long): List<SentMark> = try {
        HudhudSendLog.decode(prefs(context).getString(KEY, "").orEmpty()).filter { it.at >= from }.sortedBy { it.at }
    } catch (e: Exception) {
        emptyList()
    }
}
