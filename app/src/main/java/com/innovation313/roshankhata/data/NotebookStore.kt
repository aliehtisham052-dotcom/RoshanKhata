package com.innovation313.roshankhata.data

import android.content.Context

/**
 * The shop's notebook for Hudhud on this phone (D75, 4 Dec 2026): short notes the owner saved himself (a word he means, how he is
 * addressed, a manner, a shop fact). The rules (300 characters, 100 notes, never a PIN, password, OTP or card number) are
 * [HudhudNotebook]'s; this file only keeps them. Nothing here adds a note on its own: [add] runs only from the owner's save.
 *
 * Kept per business (prefs "notebook" + Businesses.suffix, deleted with its shop in Businesses.delete) and carried by the backup
 * (Backup.exportTo / restore, root key BackupCodec.NOTEBOOK_KEY). Every failure is caught: the notebook must never crash the app.
 */
object NotebookStore {

    private const val PREFS = "notebook"
    private const val KEY = "notes"

    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS + Businesses.suffix(context), Context.MODE_PRIVATE)

    private fun prefsOf(context: Context, businessId: Long) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS + Businesses.suffixFor(businessId), Context.MODE_PRIVATE)

    private fun read(context: Context): List<Note> = HudhudNotebook.decode(prefs(context).getString(KEY, "").orEmpty())

    /** Every note of the open shop, in the order saved; empty when nothing can be read (the assistant's reading). */
    fun all(context: Context): List<Note> = allOrNull(context) ?: emptyList()

    /** [all], but null when the notes cannot be read: the screen says that, never "no notes yet" (23 Dec 2026, BC-3151). */
    fun allOrNull(context: Context): List<Note>? = try {
        read(context)
    } catch (e: Exception) {
        null
    }

    /** Saves a new note of the open shop (the owner tapped save); [HudhudNotebook.Result.Failed] when the phone could not write it. */
    fun add(context: Context, kind: NoteKind, text: String, now: Long = System.currentTimeMillis()): HudhudNotebook.Result =
        change(context) { HudhudNotebook.add(it, kind, text, now) }

    /** Changes note [id]'s text (and [kind], when given). */
    fun edit(context: Context, id: Long, text: String, kind: NoteKind? = null, now: Long = System.currentTimeMillis()): HudhudNotebook.Result =
        change(context) { HudhudNotebook.edit(it, id, text, now, kind) }

    /** Removes note [id]; true when it was there and is gone. */
    fun delete(context: Context, id: Long): Boolean = synchronized(this) {
        try {
            val notes = read(context)
            if (notes.none { it.id == id }) return@synchronized false
            // commit, not apply: "deleted" is said only once the disk has it (BC-3152). Callers are on Dispatchers.IO.
            prefs(context).edit().putString(KEY, HudhudNotebook.encode(HudhudNotebook.delete(notes, id))).commit()
        } catch (e: Exception) {
            false
        }
    }

    private fun change(context: Context, step: (List<Note>) -> Pair<List<Note>, HudhudNotebook.Result>): HudhudNotebook.Result =
        synchronized(this) {
            try {
                val (notes, result) = step(read(context))
                if (result !is HudhudNotebook.Result.Added && result !is HudhudNotebook.Result.Edited) return@synchronized result
                val kept = prefs(context).edit().putString(KEY, HudhudNotebook.encode(notes)).commit()
                if (kept) result else HudhudNotebook.Result.Failed
            } catch (e: Exception) {
                HudhudNotebook.Result.Failed
            }
        }

    /** The open shop's notebook as a backup carries it; null when it cannot be read (the backup then carries none). */
    fun backupText(context: Context): String? = try {
        HudhudNotebook.encode(read(context))
    } catch (e: Exception) {
        null
    }

    /** Business [businessId]'s notebook as a backup carries it, open or not (Backup.exportToCacheFor); null when it cannot be read. */
    fun backupTextFor(context: Context, businessId: Long): String? = try {
        HudhudNotebook.encode(HudhudNotebook.decode(prefsOf(context, businessId).getString(KEY, "").orEmpty()))
    } catch (e: Exception) {
        null
    }

    /**
     * The open shop's notebook replaced by a backup's ([text], checked again by [HudhudNotebook.decode]: a refused or damaged line
     * never comes in). Called by Backup.restore only when the copy carried a notebook; a copy without one leaves the notes alone.
     */
    fun restoreFrom(context: Context, text: String): Boolean = synchronized(this) {
        try {
            prefs(context).edit().putString(KEY, HudhudNotebook.encode(HudhudNotebook.decode(text))).commit()
        } catch (e: Exception) {
            false
        }
    }
}
