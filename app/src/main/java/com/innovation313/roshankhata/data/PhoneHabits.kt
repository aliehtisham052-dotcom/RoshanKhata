package com.innovation313.roshankhata.data

import android.content.Context
import android.content.SharedPreferences

/** The phone's side of [ShopHabits] (22 Dec 2026, RK-030): read from and written to shop [shop]'s own preference files. */
object PhoneHabits {

    // Each file by its own literal name: scripts/check_pref_names.py reads them, and no other file can be asked for.
    private fun own(context: Context, name: String, shop: Long): SharedPreferences {
        val app = context.applicationContext ?: context
        return when (name) {
            ShopHabits.LADDER -> app.getSharedPreferences("reminder_ladder" + Businesses.suffixFor(shop), Context.MODE_PRIVATE)
            ShopHabits.REMINDED -> app.getSharedPreferences("reminder_log" + Businesses.suffixFor(shop), Context.MODE_PRIVATE)
            ShopHabits.SENT -> app.getSharedPreferences("send_log" + Businesses.suffixFor(shop), Context.MODE_PRIVATE)
            "invoice_feature_settings" -> app.getSharedPreferences("invoice_feature_settings" + Businesses.suffixFor(shop), Context.MODE_PRIVATE)
            "biz_card" -> app.getSharedPreferences("biz_card" + Businesses.suffixFor(shop), Context.MODE_PRIVATE)
            else -> error("no such file: $name")
        }
    }

    private fun shared(context: Context, name: String): SharedPreferences {
        val app = context.applicationContext ?: context
        return when (name) {
            "poster" -> app.getSharedPreferences("poster", Context.MODE_PRIVATE)
            "rate_list" -> app.getSharedPreferences("rate_list", Context.MODE_PRIVATE)
            else -> error("no such file: $name")
        }
    }

    fun of(context: Context, shop: Long): ShopHabits {
        fun read(p: SharedPreferences, name: (String) -> String?): Map<String, String> =
            p.all.mapNotNull { (k, v) -> name(k)?.let { n -> ShopHabits.encode(v)?.let { n to it } } }.toMap()
        return ShopHabits(
            ShopHabits.OWN_FILES.associateWith { read(own(context, it, shop)) { k -> k } } +
                ShopHabits.SHARED_FILES.associateWith { read(shared(context, it)) { k -> ShopHabits.carried(k, shop) } }
        )
    }

    /**
     * After a restore, whose own step has emptied the history when another book came ([Backup]): the copy's history, the
     * later reminder of each customer kept, and its choices over this phone's. A computer's copy has the reminder steps alone: who was reminded today is read
     * from them, and the choices stay as they are here.
     */
    fun put(context: Context, shop: Long, habits: ShopHabits, now: Long = System.currentTimeMillis()) {
        fun write(p: SharedPreferences, keys: Map<String, String>, name: (String) -> String) {
            if (keys.isEmpty()) return
            val e = p.edit()
            keys.forEach { (k, v) ->
                when (val x = ShopHabits.decode(v)) {
                    is Boolean -> e.putBoolean(name(k), x)
                    is Int -> e.putInt(name(k), x)
                    is Long -> e.putLong(name(k), x)
                    is String -> e.putString(name(k), x)
                }
            }
            e.apply()
        }
        val before = of(context, shop).files
        for (f in ShopHabits.OWN_FILES) {
            val copy = habits.files[f].orEmpty()
            // The same book put back over itself keeps what was sent since the copy.
            write(own(context, f, shop), if (f in ShopHabits.HISTORY) ShopHabits.laid(before[f].orEmpty(), copy) else copy) { it }
        }
        for (f in ShopHabits.SHARED_FILES) write(shared(context, f), habits.files[f].orEmpty()) { ShopHabits.back(it, shop) }
        if (habits.files[ShopHabits.REMINDED].isNullOrEmpty()) {
            val today = ReminderLog.dayOf(now)
            val e = own(context, ShopHabits.REMINDED, shop).edit()
            habits.files[ShopHabits.LADDER].orEmpty().forEach { (k, v) ->
                val at = ReminderLadder.decode(ShopHabits.decode(v) as? String)?.lastAt
                if (k.toLongOrNull() != null && at != null && ReminderLog.dayOf(at) == today) e.putLong(k, today)
            }
            e.apply()
        }
    }
}
