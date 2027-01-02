package com.innovation313.roshankhata.data

import android.content.Context

/**
 * Where this phone keeps what the owner's taps on the option card taught ([MeantStore], 2 Jan 2027): a preferences file of its own per
 * business ("hudhud_meant" + Businesses.suffix), deleted with its shop in Businesses.delete. The rules are [MeantLearned]'s; it holds
 * no name, no amount and no sentence. Nothing here is in a backup or leaves the phone.
 */
object MeantPrefs {

    private const val PREFS = "hudhud_meant"
    private const val KEY = "meant"

    private class Prefs(private val open: () -> android.content.SharedPreferences) : AliasStorage {
        override fun read(): String = open().getString(KEY, "").orEmpty()
        override fun write(text: String) { open().edit().putString(KEY, text).apply() }
    }

    private val lock = Any()

    /** The open shop's, and that shop's for as long as it is held: make one for each opening of the sheet, never keep it over a switch. */
    fun store(context: Context): MeantStore {
        val app = context.applicationContext ?: context
        val shop by lazy { Businesses.active(app).id }
        return MeantStore(Prefs { app.getSharedPreferences(PREFS + Businesses.suffixFor(shop), Context.MODE_PRIVATE) }, lock)
    }
}
