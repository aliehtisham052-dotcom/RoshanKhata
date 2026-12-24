package com.innovation313.roshankhata.data

import android.content.Context
import java.io.File

/**
 * Removes EVERYTHING the app holds on this phone: every business's database,
 * every photo and image, every preference, every cached document and daily
 * copy. The answer to Play's Data Safety question about data deletion — and,
 * more importantly, to the owner who sells the phone, hands the shop over,
 * or simply wants to be certain.
 *
 * The whole promise of Roshan Khata is that the data lives on the phone and
 * nowhere else (Drive backups excepted, and those are the OWNER'S Drive) —
 * so a complete erase is genuinely complete: after this runs, the app holds
 * what a fresh install holds. Nothing is kept back, no flag survives to say
 * the app was ever used.
 *
 * Deliberately NOT touched: backups on the owner's Google Drive. Those are
 * theirs, in their account, and may be the only copy of a book they still
 * need — deleting them here would turn "erase this phone" into "destroy my
 * records", which is a different and far more dangerous instruction. The
 * confirmation dialog says so in plain words.
 */
object EraseAll {

    /**
     * Has the owner typed the word that confirms the erase?
     *
     * [keyword] is the word the dialog shows, in the app's language (erase_all_keyword): capitals in the
     * Latin-script languages, the language's own word elsewhere. It must match EXACTLY, letter case
     * included (8 Nov 2026, the owner's phone test). Only spaces around it and the invisible joiners some
     * keyboards insert are ignored.
     */
    fun confirms(typed: String?, keyword: String): Boolean {
        val entered = clean(typed.orEmpty())
        return entered.isNotEmpty() && entered == clean(keyword)
    }

    private fun clean(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC)
            .filter { it != '\u200C' && it != '\u200D' && it != '\u200E' && it != '\u200F' }
            .trim()

    /**
     * Must be called off the main thread. The caller restarts the app
     * immediately afterwards — every screen above this one was showing data
     * that no longer exists.
     */
    fun wipe(context: Context) {
        // Customer names in the shade outlived the erase (3 Nov 2026 audit, M21).
        runCatching { androidx.core.app.NotificationManagerCompat.from(context).cancelAll() }
        // Work already asked for carries shop numbers and would run after the erase (24 Dec 2026, R3b-32): its own store is
        // emptied by its owner, and the rest of that folder goes with the files below.
        runCatching {
            val work = androidx.work.WorkManager.getInstance(context)
            work.cancelAllWork().result.get(5, java.util.concurrent.TimeUnit.SECONDS)
            work.pruneWork().result.get(5, java.util.concurrent.TimeUnit.SECONDS)
        }
        // Close the open ledger first: deleting a database out from under a
        // live connection is the one order of operations that can corrupt
        // instead of remove.
        // Kept closed while the files go (22 Oct 2026, the review): the live sync loop must not
        // open a book in the middle of this and keep a deleted file alive.
        LiveRunner.stop()
        // The relays forget this phone and its wake-up address goes (best effort, 23 Oct 2026): a computer must not
        // keep leaving parcels, and ringing, for a phone that was erased.
        // Every shop's book, not only the open one (23 Oct 2026, the review).
        Businesses.leaveRelaysAll(context)
        runCatching { PushWake.off(context, erasing = true) }
        KhataDatabase.whileClosed {
            PartyPhoto.dropCaches()

            // Every database file, through the framework's own remover so the
            // -wal/-shm companions go with each one. This catches every
            // business's ledger and every daily-copy snapshot in one sweep,
            // including businesses the registry may have forgotten.
            context.databaseList()?.forEach { context.deleteDatabase(it) }
        }

        // Files: photos, stamps, QRs, signatures, snapshots — everything.
        context.filesDir?.listFiles()?.forEach { it.deleteRecursively() }

        // Cached documents: generated statements, invoices, reports.
        context.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }

        runCatching { context.noBackupFilesDir?.listFiles()?.filterNot { it.name.startsWith("androidx.work") }?.forEach { it.deleteRecursively() } }
        runCatching { context.codeCacheDir?.listFiles()?.forEach { it.deleteRecursively() } }
        runCatching { (context.externalCacheDirs + context.getExternalFilesDirs(null)).filterNotNull().forEach { d -> d.listFiles()?.forEach { it.deleteRecursively() } } }

        // Preferences, through deleteSharedPreferences rather than deleting
        // the files by hand: the framework clears its own in-memory copy at
        // the same time, so a cached instance cannot quietly write the old
        // values back after the wipe.
        File(context.dataDir, "shared_prefs").listFiles()?.forEach { f ->
            context.deleteSharedPreferences(f.name.removeSuffix(".xml"))
        }
    }
}
