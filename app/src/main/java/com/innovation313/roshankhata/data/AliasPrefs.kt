package com.innovation313.roshankhata.data

import android.content.Context

/**
 * The shop's confirmed words for the assistant on this phone (plan section 15.5, 14 Dec 2026): "Pappu" is the customer with this id. The
 * rules (confirmed by the owner only, exact words, 200 at most, asked again after six months unused, never a figure or a secret,
 * the golden set's yes) are [AliasBook]'s and [AliasStore]'s; this file only says where the text is kept.
 *
 * Kept per business (prefs "hudhud_aliases" + Businesses.suffix, deleted with its shop in Businesses.delete) and carried by the
 * owner's own backup (Backup.exportTo / restore, root key BackupCodec.ALIASES_KEY), as the notebook is (NotebookStore). Nothing
 * here leaves the phone, and nothing here adds an alias on its own.
 */
object AliasPrefs {

    private const val PREFS = "hudhud_aliases"
    private const val KEY = "aliases"

    private class Prefs(private val open: () -> android.content.SharedPreferences) : AliasStorage {
        override fun read(): String = open().getString(KEY, "").orEmpty()
        override fun write(text: String) { open().edit().putString(KEY, text).apply() }
    }

    /** One lock for every store of this phone: two screens changing the same shop's list never interleave. */
    private val lock = Any()

    private fun prefsOf(context: Context, businessId: Long) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS + Businesses.suffixFor(businessId), Context.MODE_PRIVATE)

    /**
     * The list of the shop that is open NOW, and of that shop for as long as the store is held (22 Dec 2026, audit F-09): a yes is checked for
     * seconds between its first read and its write, and a shop switched meanwhile got the other shop's word and customer's name.
     * Which shop is looked up at its first use, so making one touches no disk. [AliasStore.confirm] reads the golden set: call it off the main
     * thread. Make a new one for each use, never keep one over a switch.
     */
    fun store(context: Context): AliasStore {
        val shop by lazy { Businesses.active(context.applicationContext ?: context).id }
        return AliasStore(Prefs { prefsOf(context, shop) }, lock)
    }

    private fun storeFor(context: Context, businessId: Long): AliasStore = AliasStore(Prefs { prefsOf(context, businessId) }, lock)

    /** The open shop's list as a backup carries it; null when it cannot be read (the backup then carries none). */
    fun backupText(context: Context): String? = store(context).backupText()

    /** Business [businessId]'s list as a backup carries it, open or not (Backup.exportToCacheFor). */
    fun backupTextFor(context: Context, businessId: Long): String? = storeFor(context, businessId).backupText()

    /** The open shop's list replaced by a backup's (checked again by [AliasBook.decode]); called by Backup.restore only. */
    fun restoreFrom(context: Context, text: String): Boolean = store(context).restoreFrom(text)

    /** The open shop's words all marked to be asked again (BC-1062): the book was replaced by a copy that carried no list. Never throws. */
    fun unconfirmAll(context: Context): Boolean = store(context).unconfirmAll()
}
