package com.innovation313.roshankhata.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.WorkerThread
import com.innovation313.roshankhata.ui.ImageFiles
import java.io.File
import java.io.IOException

/**
 * A customer's signature on one entry (6 Oct 2026): proof for the day
 * someone says "I never took that". Drawn with a finger on the entry's screen.
 *
 * Filed by ENTRY number, one folder per shop (entry ids repeat across shops,
 * as party ids do — see PartyPhoto), so no database column is needed and the
 * image backup carries it like any other picture. Kept on this phone and in
 * the owner's own backup only.
 */
object EntrySignature {

    internal const val DIR = "entry_signatures"

    fun folder(context: Context): File {
        val id = Businesses.active(context).id
        val name = if (id == 1L) DIR else "${DIR}_b$id"
        return File(context.filesDir, name).apply { mkdirs() }
    }

    fun file(context: Context, entryId: Long): File = File(folder(context), "sig_$entryId.png")

    @WorkerThread
    fun load(context: Context, entryId: Long): Bitmap? =
        file(context, entryId).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }

    /** When the signature was taken (its file's time), or null if there is none. */
    @WorkerThread
    fun signedAt(context: Context, entryId: Long): Long? =
        file(context, entryId).takeIf { it.exists() }?.lastModified()?.takeIf { it > 0 }

    /**
     * [block], a permanent delete, then the signatures of the entries it took out of the open shop's book (23 Dec 2026,
     * BC-3425; the computer's EntrySignatures.purging): the bill photos went and the customer's signature stayed.
     */
    suspend fun <T> purging(context: Context, dao: KhataDao, block: suspend () -> T): T {
        val signed = folder(context).listFiles().orEmpty().mapNotNull { f -> NAMED.matchEntire(f.name)?.groupValues?.get(1)?.toLongOrNull()?.let { it to f } }
        if (signed.isEmpty()) return block()
        val had = dao.entryUids().mapTo(HashSet()) { it.id }
        val result = block()
        val left = runCatching { dao.entryUids().mapTo(HashSet()) { it.id } }.getOrNull() ?: return result
        for ((id, f) in signed) if (id in had && id !in left) f.delete()
        return result
    }

    private val NAMED = Regex("sig_(\\d+)\\.png")

    /** Take the signature off an entry (Edit → Remove, 18 Oct). */
    @WorkerThread
    fun delete(context: Context, entryId: Long) {
        file(context, entryId).delete()
    }

    /**
     * Keeps [bitmap] as this entry's signature, whole or not at all (2 Dec 2026, BC-626): through
     * [ImageFiles.replacePng] (a file of its own beside it, synced, renamed over). It used to fall back to copying the
     * new file over the old one when the rename failed, and a copy that stopped half way left half a signature as the
     * proof on an entry. Throws when it could not be written whole, so every caller's runCatching still says "not
     * saved"; the old signature (if any) is then still there.
     */
    @WorkerThread
    fun save(context: Context, entryId: Long, bitmap: Bitmap) {
        if (!ImageFiles.replacePng(bitmap, file(context, entryId))) throw IOException("signature not written")
    }
}
