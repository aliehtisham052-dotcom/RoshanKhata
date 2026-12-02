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
 * A write that ends false or throws leaves what it wrote; nothing here deletes a file but [delete].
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
