package com.innovation313.roshankhata.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import androidx.annotation.WorkerThread
import java.io.File
import java.io.FileOutputStream

/**
 * A picture written to a file or read back from one, off the main thread (2 Dec 2026, the ANR audit's L4). A PNG
 * compress of a signature or a card (Bitmap.compress, a zlib pass over every pixel) and a decode of a file are CPU and
 * disk work of tens to hundreds of milliseconds on a low-end phone; the screens that did them inline held the main
 * thread for that long at each stroke of a signature, each share of a card.
 *
 * Two ways, both off main:
 *  - [LINE], for what must happen in the order it was asked (a signature's waiting copy: drawn, redrawn, removed, then
 *    read back by a rebuilt screen): one thread, first come first served, answers handed back on the main thread
 *    ([SpeechLine] is the house's one-thread line; its name is from its first user, speech);
 *  - [writePng] / [readPng], called inside the caller's own `withContext(Dispatchers.IO)` or on [LINE].
 *
 * A write by [writePng] that ends false or throws leaves what it wrote; a file the app keeps is replaced through
 * [replace] / [replacePng] instead, which leave the old picture whole on a failure. Nothing here deletes a file of the caller's
 * but [delete].
 */
object ImageFiles {

    private val main = Handler(Looper.getMainLooper())

    /** One thread of its own, in order, answers on main. */
    val LINE = SpeechLine("image-files") { r -> main.post(r) }

    /** [bitmap] as a lossless PNG at [file] (its folder made). False when the file could not be written whole. */
    @WorkerThread
    fun writePng(bitmap: Bitmap, file: File): Boolean = try {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    } catch (e: Exception) {
        false
    }

    /**
     * [bitmap] as a PNG that takes the place of [file] only once it is whole (2 Dec 2026, the ANR images round): for a
     * file the app keeps and prints (the shop's QR, signature, stamp, logo; a customer's signature on an entry). See
     * [replace].
     */
    @WorkerThread
    fun replacePng(bitmap: Bitmap, file: File): Boolean = replace(bitmap, file, Bitmap.CompressFormat.PNG, 100)

    /**
     * [bitmap] in [format] at [quality] (a customer's photo is a JPEG at 85), taking the place of [file] only once it
     * is whole (2 Dec 2026, BC-616 and BC-625). Opening the file itself (FileOutputStream(file)) emptied the good
     * picture first, so a write that failed half way (a full phone, a compress that gave up) left half a picture where
     * the good one was. Here the picture is written to a new file beside it (same folder, a name of its own per call,
     * so two saves of one picture at once never write one file; it starts with a dot and ends in .tmp, which the
     * image backup leaves out), made durable (fd.sync), renamed over [file] in one step (rename in one folder
     * replaces it whole), and the folder itself is synced ([syncFolder]) so the rename survives a power cut. False,
     * and [file] as it was, when any step failed; the new file is then removed.
     */
    @WorkerThread
    fun replace(bitmap: Bitmap, file: File, format: Bitmap.CompressFormat, quality: Int): Boolean {
        val dir = file.absoluteFile.parentFile ?: return false
        var fresh: File? = null
        return try {
            dir.mkdirs()
            val tmp = File.createTempFile(".${file.name}.", ".tmp", dir)
            fresh = tmp
            val whole = FileOutputStream(tmp).use { out ->
                bitmap.compress(format, quality, out).also { if (it) out.fd.sync() }
            }
            val done = whole && tmp.renameTo(file)
            if (done) {
                fresh = null
                syncFolder(dir)
            }
            done
        } catch (e: Exception) {
            false
        } finally {
            fresh?.let { runCatching { it.delete() } }
        }
    }

    /**
     * The folder's own entry list made durable after a rename (fsync on the folder: without it a power cut may come
     * back with the old name). Java's ways do not open a folder on Android (FileInputStream and FileChannel refuse a
     * directory), so it is opened read-only through android.system.Os (open(2), fsync(2), close(2), API 21). Best
     * effort: the rename has already happened and the picture is whole either way; a phone or file system that
     * refuses the folder's sync changes nothing but that last guarantee, so a failure here is not a failed save.
     */
    @WorkerThread
    private fun syncFolder(dir: File) {
        try {
            val fd = android.system.Os.open(dir.path, android.system.OsConstants.O_RDONLY, 0)
            try {
                android.system.Os.fsync(fd)
            } finally {
                android.system.Os.close(fd)
            }
        } catch (e: Exception) {
            // ErrnoException (EINVAL, EACCES, EISDIR on an unusual file system): the rename stands.
        }
    }

    /** The picture in [file], or null when there is none or it cannot be read. */
    @WorkerThread
    fun readPng(file: File): Bitmap? = try {
        if (file.isFile) BitmapFactory.decodeFile(file.path) else null
    } catch (e: Exception) {
        null
    }

    /** Removes [file] if there. */
    @WorkerThread
    fun delete(file: File) {
        runCatching { file.delete() }
    }
}
