package com.innovation313.roshankhata.ui

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.io.IOException

/**
 * A file made to be sent (BC-3268). Each has a folder of its own inside the shared cache folder ([CacheSweep] empties them
 * after a day): under one fixed name the second poster replaced the first while WhatsApp was still reading it, and two
 * customers named alike shared one "Statement_<name>.pdf", so a share still open could hand over the other man's.
 */
object ShareFiles {
    fun fresh(context: Context, folder: String, name: String): File = fresh(context.cacheDir, folder, name)

    internal fun fresh(cache: File, folder: String, name: String): File =
        File(File(File(cache, folder), java.util.UUID.randomUUID().toString().take(8)).apply { mkdirs() }, name)

    /** [picture] as a PNG in [file]. A phone with no room left answers false and leaves half a picture: that is a failure (R7b-03). */
    @androidx.annotation.WorkerThread
    fun png(picture: Bitmap, file: File) {
        val whole = file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (!whole) { file.delete(); throw IOException("The picture could not be written") }
    }
}
