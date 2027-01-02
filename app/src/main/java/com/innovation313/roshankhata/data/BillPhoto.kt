package com.innovation313.roshankhata.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.WorkerThread
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

/**
 * Photographs of bills and slips, kept beside the ledger entry they belong to.
 *
 * They live in the app's own private files rather than the shared gallery, so
 * a bill does not turn up in the phone's photo roll for anyone flicking
 * through it — and it is deliberately left out of statements and shares, the
 * same way a customer's photo is. A bill often carries another buyer's name or
 * a rate the owner would rather not forward.
 */
object BillPhoto {

    private const val DIR = "bills"

    /**
     * Copy the picked image into private storage, scaled down, and return the
     * path to keep on the entry. Null if it could not be read.
     *
     * Scaled because a modern phone camera produces several megabytes per
     * shot, and a shopkeeper photographing every bill would fill their storage
     * within a season. A bill only has to be legible.
     */
    @WorkerThread
    fun save(context: Context, uri: Uri): String? {
        var written: File? = null
        val path = try {
            saveInto(context, uri) { written = it }
        } catch (e: Exception) {
            null
        }
        if (path == null) written?.let { runCatching { it.delete() } }
        return path
    }

    /**
     * The work of [save]. [started] is told the file before anything is written to it, so a write that fails half way
     * (a full phone) or a compress that gives up is removed instead of being kept as a bill nobody can open; the
     * compress's own answer is read (it was not: a false left an empty file and its path was kept on the entry).
     */
    @WorkerThread
    private fun saveInto(context: Context, uri: Uri, started: (File) -> Unit): String? {
        // Sampled on the way in — a bill photographed at fifty megapixels
        // used to be decoded whole before being shrunk, which is where the
        // memory went. scaleToFit below fits the long side, so that is the
        // side the sampling must not go under.
        val source = PhotoDecode.read(context, uri, MAX_EDGE, keepShortEdge = false) ?: return null
        val scaled = scaleToFit(source, MAX_EDGE)
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        val file = File(dir, "bill_${System.currentTimeMillis()}.jpg")
        started(file)

        val whole = FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
        }
        if (scaled !== source) scaled.recycle()
        source.recycle()

        return if (whole) file.absolutePath else null
    }

    /**
     * The stored photo, or null if it is missing — a file can be cleared. A stat and a decode of up to 1280 px: for
     * worker threads only (every screen calls it inside withContext(IO); StrictModeWatchTest calls it on main on
     * purpose, as its probe).
     */
    @WorkerThread
    fun load(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(path)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * A small copy of a stored photo for a row ([edge] px and no less on its short side), read small from the file and never whole; null if
     * it is missing. The caller's own: it lets it go (Bitmap.recycle) when the row goes.
     */
    @WorkerThread
    fun small(path: String?, edge: Int): Bitmap? {
        if (path.isNullOrBlank() || !File(path).isFile) return null
        return try {
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, size)
            if (size.outWidth <= 0 || size.outHeight <= 0) return null
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
                inSampleSize = PhotoDecode.sampleSize(size.outWidth, size.outHeight, edge, keepShortEdge = true)
            })
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    /**
     * Run a permanent delete, then remove the bill photos it left with no
     * row pointing at them (1 Oct). Compared by the exact paths THIS
     * business's rows referenced before and after, so a cascade (a party
     * taking its entries and bills with it) is covered without listing each
     * case.
     *
     * The bills folder is every shop's on this phone, and since backups carry
     * an entry's photo path (format 15, 22 Oct 2026) a shop restored into
     * another points at the same files: a photo another shop's book still
     * points at stays. Nothing is removed when another shop's book cannot be
     * read — a photo kept too long costs space, one removed too soon is gone.
     */
    suspend fun <T> purgingOrphans(context: Context, dao: KhataDao, block: suspend () -> T): T {
        val before = referenced(dao)
        val result = EntrySignature.purging(context, dao) { block() }
        val gone = before - referenced(dao)
        if (gone.isNotEmpty()) {
            val elsewhere = runCatching { referencedByOtherShops(context, gone) }.getOrNull() ?: return result
            (gone - elsewhere).forEach { deleteNow(it) }
        }
        return result
    }

    // A cashbook row's and a cheque's picture (schema 43) live in the same folder by the same rules.
    private suspend fun referenced(dao: KhataDao): Set<String> =
        (dao.entriesWithBillPhoto().map { it.billPhotoPath } +
            dao.supplierBillsWithPhoto().map { it.photoPath } +
            dao.cashWithPhoto().map { it.photoPath } +
            dao.chequesWithPhoto().map { it.photoPath })
            .filterNotNull().filter { it.isNotBlank() }.toSet()

    /** Which of [paths] another shop's book on this phone still points at. */
    private suspend fun referencedByOtherShops(context: Context, paths: Set<String>): Set<String> {
        val out = HashSet<String>()
        for (b in Businesses.list(context)) {
            // Null for the shop that is open (its rows were read above) and for one never opened.
            val other = KhataDatabase.openOther(context, b) ?: continue
            try {
                referenced(other.khataDao()).filterTo(out) { it in paths }
            } finally {
                other.close()
            }
        }
        return out
    }

    /**
     * A shop being deleted ([Businesses.delete], 23 Oct 2026): its bill photos go, except any that
     * another shop's book on this phone (the open one included) still points at. A book that cannot
     * be read throws before anything is removed.
     */
    internal suspend fun forgetShop(context: Context, gone: KhataDao, goneId: Long) {
        val paths = referenced(gone)
        if (paths.isEmpty()) return
        val kept = HashSet<String>()
        referenced(KhataDatabase.get(context).khataDao()).filterTo(kept) { it in paths }
        for (b in Businesses.list(context)) {
            if (b.id == goneId) continue
            val other = KhataDatabase.openOther(context, b) ?: continue
            try {
                referenced(other.khataDao()).filterTo(kept) { it in paths }
            } finally {
                other.close()
            }
        }
        (paths - kept).forEach { deleteNow(it) }
    }

    /**
     * Remove a photo's file. Safe to call when it has already gone. Only a file in the app's own bills folder
     * (`files/bills`) is ever deleted (30 Oct 2026, the security review): a path restored from a backup may
     * point anywhere — a crafted one at another shop's book — and the bin's purge would have deleted it. The
     * computer has kept the same rule since Marhala 4 (Photos.ours).
     *
     * Off the caller's thread (2 Dec 2026, the ANR images round): the screens call this from the main thread (a form
     * closed, a photo replaced, a save that failed — 20 places), and resolving the path (canonicalFile, a stat per
     * folder) and the unlink are disk work. The removal is handed to [AppScope], so it is done even if the screen
     * closes; it is never waited for: every bill file has a name of its own (its time), nothing writes that name
     * again, and a removal lost to the process ending leaves only a file no row points at (space, never a book).
     */
    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        AppScope.launch { deleteNow(path) }
    }

    /** [delete] on the calling thread, for the purges that already run on IO and finish before they return. */
    @WorkerThread
    internal fun deleteNow(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val f = File(path).canonicalFile
            val dir = f.parentFile ?: return
            if (dir.name != DIR || dir.parentFile?.name != "files") return
            f.delete()
        } catch (e: Exception) {
            // Nothing to do about it, and nothing worth interrupting the owner
            // over: the entry no longer points here either way.
        }
    }

    private fun scaleToFit(source: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= maxEdge) return source

        val ratio = maxEdge.toFloat() / longest
        return Bitmap.createScaledBitmap(
            source,
            (source.width * ratio).toInt().coerceAtLeast(1),
            (source.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    /**
     * Long edge in pixels. Enough to read a handwritten bill, far short of a
     * full frame.
     *
     * Down from 1600. Bills are the one photo that never stops arriving —
     * a customer's face is saved once, but a bill is saved per entry, so this
     * is where a season's storage actually goes. At 1280 a bill's figures and
     * signature are still plainly readable on the screen it is read on, and
     * the file is roughly half what it was.
     */
    private const val MAX_EDGE = 1280

    /**
     * Down from 80. On a photograph of paper — flat, high contrast, no skin
     * tones or gradients for the artefacts to show up in — the difference is
     * not visible, and it takes another slice off every bill kept.
     */
    private const val QUALITY = 75
}
