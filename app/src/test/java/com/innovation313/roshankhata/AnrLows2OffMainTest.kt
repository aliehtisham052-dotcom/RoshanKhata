package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The ANR audit of 2 Dec 2026, the second round of lows (L2, L3, L4, L6). A SOURCE check, as AnrLowsOffMainTest (a
 * Robolectric main looper is the test thread, so "which thread ran it" cannot tell a hop from none):
 *  - L2: the sheet waits for the chatbot's reading only by suspending; the one 1.5 s wait that blocks a thread (the
 *    phone test pack's drill) runs only on the pack's own thread; the limit for the model to come is [EngineDeadline],
 *    which suspends;
 *  - L4: no PNG compress or file decode of a picture on the main thread at the four sites the audit named (the
 *    signature's waiting copy and its read-back, the customer's QR share, the settled-card share);
 *  - L6: the check log's counts, clear and share copy are read and written off the main thread, the clear on the
 *    process's own scope so it completes;
 *  - L3: the shop logo tile is painted through OffMainPaint, so `ShopSheet.paintLogo` (what Home and the Khata
 *    list call, unchanged) never decodes on its caller's thread.
 */
class AnrLows2OffMainTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }.absoluteFile
    private val pkg = File(root, "com/innovation313/roshankhata")
    private val appDir: File = root.parentFile.parentFile.parentFile
    private fun read(path: String) = File(pkg, path).readText()

    private fun body(source: String, name: String): String {
        val start = Regex("""(private |internal |)(suspend )?fun (<[^>]*> )?$name\(""").find(source)?.range?.first ?: -1
        assertTrue("no function $name", start >= 0)
        val open = source.indexOf('{', source.indexOf(')', start))
        return source.substring(start, close(source, open) + 1)
    }

    private fun close(source: String, open: Int): Int {
        var depth = 0
        for (i in open until source.length) {
            when (source[i]) {
                '{' -> depth++
                '}' -> { depth--; if (depth == 0) return i }
            }
        }
        error("unclosed brace at $open")
    }

    private fun blocks(source: String, opener: Regex): List<IntRange> =
        opener.findAll(source).map { m -> val open = m.range.last; open..close(source, open) }.toList()

    private val offMain = Regex(
        """withContext\((kotlinx\.coroutines\.)?Dispatchers\.(IO|Default)\)\s*\{|AppScope\.launch(\(Dispatchers\.IO\))?\s*\{|compute = \{|load = \{"""
    )

    private fun isOffMain(source: String, index: Int) = blocks(source, offMain).any { index in it }

    // ---------------------------------------------------------------- L2

    @Test fun `the sheet waits for the chatbot's reading only by suspending`() {
        val src = read("ui/HudhudSheet.kt")
        val answer = body(src, "answer")
        assertTrue(answer.contains("withContext(Dispatchers.Default) { understand(names, products, staff) }"))
        assertTrue("a coroutine of the screen, not a wait on its thread", answer.contains("host.lifecycleScope.launch {"))
        for (blocker in listOf("runBlocking", "Future<", "Deadline", "awaitTermination", "CountDownLatch", "Thread.sleep")) {
            assertFalse("HudhudSheet waits with $blocker", src.contains(blocker))
        }
        assertFalse("a timed wait on a thread", Regex("""\.(get|await|join)\([^()]*TimeUnit""").containsMatchIn(src))
    }

    @Test fun `the pack's blocking 1,5 s drill runs only on the pack's own thread`() {
        val activity = File(appDir, "src/devtools/java/com/innovation313/roshankhata/devtools/PhoneBudgetActivity.kt").readText()
        val thread = activity.indexOf("Thread({")
        assertTrue(thread > 0)
        val end = activity.indexOf("}, \"phone-pack\").start()", thread)
        assertTrue("the pack's thread is named and started", end > thread)
        val runs = Regex("""PhoneBudgetRun\(CurrentEngine""").findAll(activity).map { it.range.first }.toList()
        assertEquals("the run is made once", 1, runs.size)
        assertTrue("the run (and so its f.get(1500 ms) wait) is inside the pack's own thread", runs.single() in thread..end)
        // Nothing else in the app reaches the blocking deadline: it is internal to PhoneBudgetRun.
        val shared = File(appDir.parentFile, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/PhoneBudgetRun.kt").readText()
        assertTrue(shared.contains("internal class Deadline"))
        root.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.forEach { f ->
            val code = f.readText().replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
            assertFalse("${f.name} reaches the blocking Deadline", code.contains("PhoneBudgetRun.Deadline"))
        }
    }

    @Test fun `EngineDeadline suspends and never blocks its caller`() {
        val src = read("ui/EngineDeadline.kt")
        val ask = body(src, "ask")
        assertTrue(ask.contains("withTimeout(timeoutMs) { done.await() }"))
        assertTrue(src.contains("suspend fun <T> ask("))
        for (blocker in listOf("runBlocking", "awaitTermination", "CountDownLatch", "Thread.sleep", ".join(")) {
            assertFalse("EngineDeadline waits with $blocker", src.contains(blocker))
        }
        assertFalse("a timed wait on a thread", Regex("""\.(get|await)\([^()]*TimeUnit""").containsMatchIn(src))
        assertTrue("a late reading is interrupted and its worker replaced", body(src, "letGo").let {
            it.contains("reading.cancel(true)") && it.contains("pool.shutdownNow()") && it.contains("worker = newWorker()")
        })
        assertTrue("a cancelled caller cancels the reading and goes on cancelling",
            ask.indexOf("catch (e: CancellationException)") in 0 until ask.indexOf("throw e"))
    }

    // ---------------------------------------------------------------- L4

    @Test fun `no PNG is compressed or decoded on the main thread at the four sites`() {
        val party = read("PartyDetailActivity.kt")
        val settled = read("ui/SettledCelebration.kt")
        // The customer's screen compresses or decodes nowhere itself: ImageFiles does, on its line or inside IO.
        assertFalse(party.contains(".compress("))
        assertFalse(party.contains("decodeFile("))
        assertFalse(settled.contains(".compress("))
        assertFalse(settled.contains("FileOutputStream"))
        // Signature: written in the order drawn, read back on the same line, the waiting copy removed on it too.
        assertTrue(party.contains("""sigRow.onChanged = { bmp ->
            com.innovation313.roshankhata.ui.ImageFiles.LINE.run {
                if (bmp == null) com.innovation313.roshankhata.ui.ImageFiles.delete(sigFile)
                else com.innovation313.roshankhata.ui.ImageFiles.writePng(bmp, sigFile)
            }
        }"""))
        assertTrue(party.contains("com.innovation313.roshankhata.ui.ImageFiles.LINE.ask<android.graphics.Bitmap?>("))
        assertTrue("the read-back is put in only if the owner has not signed again", party.contains("!sigRow.changed) sigRow.restoreChanged(kept)"))
        assertTrue(party.contains("if (!isChangingConfigurations) com.innovation313.roshankhata.ui.ImageFiles.LINE.run { com.innovation313.roshankhata.ui.ImageFiles.delete(sigFile) }"))
        assertFalse("a stat of the copy on main (it may still be waiting in the line)", party.contains("sigFile.exists()"))
        assertFalse("sigFile.delete() on main", party.contains("sigFile.delete()"))
        // The QR share and the settled card: the file is written inside IO, the chooser opens after, on the screen.
        for ((name, src, fn) in listOf(Triple("customer QR", party, "shareCustomerQr"), Triple("settled card", settled, "shareCard"))) {
            val share = body(src, fn)
            val write = share.indexOf("ImageFiles.writePng(")
            assertTrue("$name writes through ImageFiles", write > 0)
            assertTrue("$name: the write is inside withContext(Dispatchers.IO)", isOffMain(share, write))
            assertTrue("$name: the chooser opens after the write", share.indexOf("createChooser") > write)
            assertTrue("$name: only while the screen is there", share.contains("isFinishing || ") && share.contains("isDestroyed"))
        }
    }

    @Test fun `ImageFiles is for worker threads and its line is the house's one-thread line`() {
        val src = read("ui/ImageFiles.kt")
        assertTrue(src.contains("val LINE = SpeechLine(\"image-files\")"))
        for (fn in listOf("writePng", "readPng", "delete")) {
            assertTrue("$fn is marked @WorkerThread", Regex("""@WorkerThread\s+fun $fn\(""").containsMatchIn(src))
        }
    }

    // ---------------------------------------------------------------- L6

    @Test fun `the check log is read and written off the main thread`() {
        val sheet = read("ui/HudhudVoiceSheet.kt")
        val check = body(sheet, "startCheck")
        val count = body(sheet, "showCheckCount")
        val log = read("ui/HudhudCheck.kt")
        assertFalse("share is split: no function reads, writes and opens the chooser", Regex("""fun share\(""").containsMatchIn(log))
        // Every call into the log's file in the sheet is inside IO / AppScope / a LatestRender's compute.
        for ((where, src) in listOf("startCheck" to check, "showCheckCount" to count)) {
            Regex("""HudhudCheck\.(counts|clear|copyForShare)\(""").findAll(src).forEach { m ->
                assertTrue("$where calls ${m.value} on the main thread", isOffMain(src, m.range.first))
            }
        }
        assertTrue(check.contains("withContext(Dispatchers.IO) { HudhudCheck.copyForShare(ctx) }"))
        assertTrue("the clear is on the process's own scope, so it completes", check.contains("AppScope.launch {\n                    HudhudCheck.clear(ctx)"))
        assertTrue("the count is shown after the clear, not before", check.indexOf("HudhudCheck.clear(ctx)") < check.indexOf("showCheckCount()", check.indexOf("HudhudCheck.clear(ctx)")))
        assertTrue("the newest reading of the counts is the one shown", count.contains("checkCount.show(compute = { HudhudCheck.counts(ctx) })"))
        // The file work of the share is in the worker half; the main half only opens the chooser.
        val worker = body(log, "copyForShare")
        assertTrue(Regex("""@WorkerThread\s+fun copyForShare\(""").containsMatchIn(log))
        assertTrue(worker.contains("read(context)") && worker.contains("writeText("))
        val offer = body(log, "offer")
        assertFalse("the main half reads and writes no file", Regex("""\bread\(|readLines|writeText\(|listFiles""").containsMatchIn(offer))
    }

    // ---------------------------------------------------------------- L3

    @Test fun `the shop logo tile is painted through OffMainPaint and callers keep their call`() {
        val sheet = read("ui/ShopSheet.kt")
        // The contract that leaves MainActivity.kt and KhataActivity.kt unedited.
        assertTrue(sheet.contains("fun paintLogo(activity: Activity, image: ImageView, glyphPaddingDp: Float)"))
        val paint = body(sheet, "paintLogo")
        assertTrue(paint.contains("OffMainPaint<Bitmap>(owner.lifecycleScope)"))
        // The only decode on this function's own thread is the branch for a screen with no lifecycle (none in the app).
        val calls = Regex("""BusinessProfile\.headerLogo\(""").findAll(paint).map { it.range.first }.toList()
        assertEquals(2, calls.size)
        val withoutOwner = paint.indexOf("if (owner == null) {")
        assertTrue("the unowned branch is only for a screen with no lifecycle", withoutOwner >= 0)
        val unowned = paint.indexOf("return", withoutOwner)
        assertTrue("the first call is the unowned branch", calls[0] in withoutOwner..unowned)
        assertTrue("the second is the painter's load, off the main thread", isOffMain(paint, calls[1]))
        assertFalse("paintLogoNow only paints", body(sheet, "paintLogoNow").contains("headerLogo("))
        val profile = read("data/BusinessProfile.kt")
        for (fn in listOf("headerLogo", "loadLogo")) {
            assertTrue("$fn is marked @WorkerThread", Regex("""@WorkerThread\s+fun $fn\(""").containsMatchIn(profile))
        }
        // The screens that called it still do, with the same arguments (no edit to the locked MainActivity.kt is needed).
        assertTrue(read("MainActivity.kt").contains("ShopSheet.paintLogo(this@MainActivity, it, 9f)"))
        assertTrue(read("KhataActivity.kt").contains("ShopSheet.paintLogo(this, it, 8f)"))
    }
}
