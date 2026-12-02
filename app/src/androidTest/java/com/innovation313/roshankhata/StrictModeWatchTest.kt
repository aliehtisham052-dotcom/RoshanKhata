package com.innovation313.roshankhata

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.innovation313.roshankhata.data.BillPhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The StrictMode watch itself (the ANR audit of 2 Dec 2026, "Tests to add" 2): it must see the app's own disk read
 * on the main thread, name the app's line, leave out reads that have no app frame, and put the main thread's policy
 * back. On the CI emulator (API 30).
 */
@RunWith(AndroidJUnit4::class)
class StrictModeWatchTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun theAppsOwnDiskReadOnTheMainThreadIsSeenWithItsLine() {
        val watch = StrictModeWatch(failOnApp = false)
        assumeTrue("StrictMode's listener needs Android 9", watch.supported)
        val probe = File(context.cacheDir, "strict-probe.bin").apply { writeBytes(ByteArray(64)) }
        watch.start()
        // BillPhoto.load opens the file on the calling thread: app code reading the disk on the main thread.
        InstrumentationRegistry.getInstrumentation().runOnMainSync { BillPhoto.load(probe.path) }
        val seen = watch.stop()
        probe.delete()
        assertTrue("no violation seen for BillPhoto.load on the main thread", seen.isNotEmpty())
        assertTrue("the app's line is named: ${seen.keys}", seen.keys.any { it.where.startsWith("BillPhoto.load(") })
    }

    @Test
    fun aReadWithNoAppFrameIsNotCountedAndThePolicyIsPutBack() {
        val watch = StrictModeWatch(failOnApp = false)
        assumeTrue("StrictMode's listener needs Android 9", watch.supported)
        val probe = File(context.cacheDir, "strict-probe-2.bin").apply { writeBytes(ByteArray(64)) }
        var before: android.os.StrictMode.ThreadPolicy? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync { before = android.os.StrictMode.getThreadPolicy() }
        watch.start()
        // Read by this test's own frame only: the test's, not the app's.
        InstrumentationRegistry.getInstrumentation().runOnMainSync { probe.readBytes() }
        val seen = watch.stop()
        probe.delete()
        assertEquals("a read made only by the test counted as the app's: ${seen.keys}", emptyMap<StrictModeWatch.Seen, Int>(), seen)
        var after: android.os.StrictMode.ThreadPolicy? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync { after = android.os.StrictMode.getThreadPolicy() }
        assertEquals("the main thread's policy is put back", before.toString(), after.toString())
    }

    @Test
    fun inFailModeAnAppViolationFailsTheCase() {
        val watch = StrictModeWatch(failOnApp = true)
        assumeTrue("StrictMode's listener needs Android 9", watch.supported)
        val probe = File(context.cacheDir, "strict-probe-3.bin").apply { writeBytes(ByteArray(64)) }
        watch.start()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { BillPhoto.load(probe.path) }
        val failed = runCatching { watch.stopAndReport("fail-mode probe") }.exceptionOrNull()
        probe.delete()
        assertTrue("fail mode let an app violation pass", failed is AssertionError)
    }

    @Test
    fun onlyTheAppsFramesCount() {
        val stack = arrayOf(
            StackTraceElement("java.io.FileInputStream", "<init>", "FileInputStream.java", 1),
            StackTraceElement("com.innovation313.roshankhata.StrictModeWatchTest", "probe", "StrictModeWatchTest.kt", 2),
            StackTraceElement("com.innovation313.roshankhata.ui.QrImage", "of", "QrImage.kt", 3),
            StackTraceElement("android.app.ActivityThread", "main", "ActivityThread.java", 4)
        )
        assertEquals(listOf("QrImage.of(QrImage.kt:3)"), StrictModeWatch.appFrames(stack))
        assertEquals(emptyList<String>(), StrictModeWatch.appFrames(stack.filter { !it.className.contains("QrImage") }.toTypedArray()))
    }
}
