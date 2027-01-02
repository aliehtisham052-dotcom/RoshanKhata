package com.innovation313.roshankhata.data

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import java.io.FileInputStream
import java.nio.channels.FileChannel
import kotlinx.coroutines.launch

/**
 * The understanding model on this phone (2 Jan 2027): hudhud/meaning.bin, read when the assistant opens and let go when Android asks for
 * memory. A small phone ([LEAST_MEMORY], or one Android itself calls low) never loads it: the rules answer alone there, as they do in a build
 * without the file.
 */
object MeantPhone {

    private const val FILE = "hudhud/meaning.bin"

    /** A phone sold with 3 GB tells Android of some 2.7 to 2.9: what the phone itself keeps is not counted. */
    private const val LEAST_MEMORY = 2_500_000_000L

    /** Starts the loading on a thread of its own and comes back at once. */
    fun prepare(context: Context) {
        if (MeantModel.ready) return
        val app = context.applicationContext ?: context
        AppScope.launch { MeantModel.prepare(timed = true) { if (roomy(app)) load(app) else null } }
    }

    private fun roomy(app: Context): Boolean {
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        if (am.isLowRamDevice) return false
        return ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.totalMem >= LEAST_MEMORY
    }

    /** Mapped where the build left it unpacked (noCompress in app/build.gradle.kts), so it is not held in memory twice; else read through. */
    private fun load(app: Context): MeaningModel {
        val mapped = try {
            app.assets.openFd(FILE).use { fd ->
                // The descriptor is the asset's own to close, so the stream over it is not closed beside it.
                FileInputStream(fd.fileDescriptor).channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            }
        } catch (e: java.io.IOException) {
            null
        }
        return if (mapped != null) MeaningModel.load(mapped) else MeaningModel.load(app.assets.open(FILE))
    }

    /** Android asks for memory ([level], Application.onTrimMemory): given back on a thread of its own, for a reading may be running. */
    fun trim(level: Int) {
        val low = level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL || level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        if (low && MeantModel.ready) AppScope.launch { MeantModel.release() }
    }
}
