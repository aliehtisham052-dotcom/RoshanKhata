package com.innovation313.roshankhata.data

import android.content.Context
import java.io.File

/**
 * The files this phone wrote to be shared — statements, invoices, receipts, cards — are not kept in the app's cache for
 * good (22 Dec 2026, audit C-08): they name customers and what they owe, and nothing but Erase all ever removed them.
 */
object CacheSweep {
    /** The folders the FileProvider shares from (res/xml/file_paths.xml; SharedFilesSweepTest holds the two alike). */
    internal val FOLDERS = listOf(
        "statements", "invoices", "backups", "receipts", "cards", "posters", "ratelists", "camera", "proofs", "hudhud"
    )
    private const val DAY_MS = 24L * 60 * 60 * 1000 // 24 h on purpose

    /** A backup being uploaded or sent this minute is read from "backups": one this young is left for its own writer. */
    private const val IN_USE_MS = 10L * 60 * 1000

    /** At the app's start: what is older than a day goes, on a thread of its own. Never throws. */
    fun atStart(context: Context) {
        val cache = (context.applicationContext ?: context).cacheDir
        Thread { sweep(cache, System.currentTimeMillis() - DAY_MS) }.start()
    }

    /** Everything, when a shop is deleted. For a worker thread. Never throws. */
    fun all(context: Context) = sweep((context.applicationContext ?: context).cacheDir, Long.MAX_VALUE)

    /** Files of [FOLDERS] under [cache] last written before [before]; a file dated in the future is swept like an old one. */
    internal fun sweep(cache: File, before: Long, now: Long = System.currentTimeMillis()) {
        for (name in FOLDERS) {
            val limit = if (name == "backups") minOf(before, now - IN_USE_MS) else before
            runCatching {
                File(cache, name).walkBottomUp().filter { it != File(cache, name) && (it.lastModified() < limit || it.lastModified() > now + DAY_MS) }
                    // A share's own folder (ShareFiles) goes once it is empty: delete() leaves one that is not.
                    .forEach { it.delete() }
            }
        }
    }
}
