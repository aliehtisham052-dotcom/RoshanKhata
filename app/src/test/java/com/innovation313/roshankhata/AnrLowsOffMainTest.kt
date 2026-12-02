package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The ANR audit of 2 Dec 2026, the lows fixed (L5, L7, L8, L9). A SOURCE check, as KhataVoiceOffMainTest
 * (Robolectric's main looper is the test thread, so "which thread ran it" cannot tell a hop from none):
 *  - L5: a QR picture (QrImage.of: zxing's encode and up to 810,000 pixels set one by one) is made only off the main
 *    thread, anywhere in the app; the two screens that showed one on main (Waris, Backup's receive window) ask
 *    through QrImage.make and show only the newest, only while the screen is there;
 *  - L8: the receive window's interface list and port bind (LiveReceive.open) run on IO, and a window never shown
 *    leaves nothing listening;
 *  - L7: Play's install referrer (a blocking call into Play's process) is read on a thread of its own; the two-second
 *    fallback on the main thread stays and the flag is written before the route reads it;
 *  - L9: the cheque list's diff is worked out on a thread of its own and only the newest list's is used; the stamp's
 *    hold / stamp / releaseNow are exactly as they were.
 */
class AnrLowsOffMainTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private val pkg = File(root, "com/innovation313/roshankhata")
    private fun read(path: String) = File(pkg, path).readText()

    /** The text of the member function [name] in [source]: from its declaration to the brace that closes it. */
    private fun body(source: String, name: String): String {
        val start = Regex("""(private |internal |)(suspend )?fun $name\(""").find(source)?.range?.first ?: -1
        assertTrue("no function $name", start >= 0)
        val open = source.indexOf('{', source.indexOf(')', start))
        return source.substring(start, close(source, open) + 1)
    }

    /** The index of the brace closing the one at [open] (strings are not special: these files hold none unbalanced). */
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

    /** The ranges of [source] inside a block opened by [opener] (the regex ends at the block's `{`). */
    private fun blocks(source: String, opener: Regex): List<IntRange> =
        opener.findAll(source).map { m -> val open = m.range.last; open..close(source, open) }.toList()

    private val offMainOpeners = Regex("""withContext\((kotlinx\.coroutines\.)?Dispatchers\.(IO|Default)\)\s*\{""")

    private fun offMain(source: String, index: Int) = blocks(source, offMainOpeners).any { index in it }

    // ---------------------------------------------------------------- L5

    @Test fun `every QR picture in the app is made off the main thread`() {
        val calls = mutableListOf<String>()
        root.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") && it.name != "QrImage.kt" }.forEach { f ->
            val src = f.readText()
            Regex("""QrImage\.of\(""").findAll(src).forEach { m ->
                calls += f.name
                assertTrue("${f.name} makes a QR picture outside withContext(IO/Default)", offMain(src, m.range.first))
            }
        }
        assertTrue("the two background makers are still found (Waris card, customer QR): $calls", calls.size >= 2)
    }

    @Test fun `QrImage make is the screen's way and runs on Default`() {
        val src = read("ui/QrImage.kt")
        assertTrue(body(src, "make").contains("withContext(Dispatchers.Default) { of(payload, sizePx) }"))
        assertTrue("of is marked for worker threads", src.contains("@WorkerThread\n    fun of("))
    }

    @Test fun `the Waris code is drawn off the main thread and only the newest is shown`() {
        val src = read("WarisActivity.kt")
        val show = body(src, "showCode")
        assertTrue("a newer code cancels the older one", show.indexOf("codeJob?.cancel()") in 0 until show.indexOf("codeJob = lifecycleScope.launch"))
        assertTrue(show.contains("QrImage.make(payload, 900)"))
        val guard = show.indexOf("if (isFinishing || isDestroyed) return@launch")
        assertTrue("shown only while the screen is there", guard > show.indexOf("QrImage.make(") && guard < show.indexOf("showCodeDialog("))
        assertFalse(body(src, "showCodeDialog").contains("QrImage."))
        // The heir's own code needs the book (KhataDatabase.get): read on IO too.
        val heir = body(src, "showHeirCode")
        val at = src.indexOf(heir) + heir.indexOf(".heirCode(l)")
        assertTrue("the heir's code is read off the main thread", offMain(src, at))
    }

    // ---------------------------------------------------------------- L8 (+ L5 in the same window)

    @Test fun `the receive window lists the WiFi and binds its port on IO and never leaves a port open for nothing`() {
        val src = read("BackupActivity.kt")
        val show = body(src, "showReceive")
        val at = src.indexOf(show)
        val open = show.indexOf("receive.open(")
        assertTrue(open > 0)
        assertTrue("LiveReceive.open runs on IO", offMain(src, at + open))
        assertTrue("the code's picture is made off the main thread", show.contains("QrImage.make(it, 720)"))
        assertFalse(show.contains("QrImage.of("))
        val cancelled = show.substringAfter("catch (e: kotlinx.coroutines.CancellationException) {").substringBefore("}")
        assertTrue("a window never shown closes its port", cancelled.contains("receive.close()") && cancelled.contains("throw e"))
        assertTrue("a screen gone closes it too", show.contains("if (isFinishing || isDestroyed) { receive.close(); return@launch }"))
        assertTrue("one window at a time", show.trimStart().contains("if (receiveOpening?.isActive == true) return"))
        // Nothing else makes a LiveReceive and opens it on the main thread.
        root.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") && it.name != "LiveReceive.kt" }.forEach { f ->
            val text = f.readText()
            if (!text.contains("LiveReceive(")) return@forEach
            Regex("""receive\.open\(""").findAll(text).forEach { m -> assertTrue("${f.name} opens a receive on main", offMain(text, m.range.first)) }
        }
        val live = File(pkg, "data/LiveReceive.kt").readText()
        assertTrue(live.contains("@WorkerThread\n    fun open(") && live.contains("@WorkerThread\n    fun lanAddresses("))
    }

    // ---------------------------------------------------------------- L7

    @Test fun `Play's referrer is read on a thread of its own and the splash fallback stays`() {
        val src = File(pkg, "data/InstallSource.kt").readText()
        val check = body(src, "checkOnce")
        val fallback = check.indexOf("main.postDelayed({ finish() }, WAIT_MS)")
        assertTrue("the two-second fallback on the main thread", fallback > 0 && fallback < check.indexOf("startConnection("))
        val threads = blocks(check, Regex("""thread\(isDaemon = true, name = "install-referrer"\)\s*\{"""))
        assertEquals(1, threads.size)
        val referrer = check.indexOf("client.installReferrer")
        assertTrue("the blocking referrer call is inside the thread", referrer in threads[0])
        assertTrue("endConnection there too", check.indexOf("client.endConnection()") in threads[0])
        val written = check.indexOf("putBoolean(KHATA, flag)")
        val told = check.indexOf("main.post { finish() }", written)
        assertTrue("the flag is in the preferences before the route is told", written in threads[0] && told in threads[0])
    }

    // ---------------------------------------------------------------- L9

    private val cheques by lazy { File(pkg, "ui/ChequeAdapter.kt").readText() }

    @Test fun `the cheque diff is worked out off the main thread and only the newest is used`() {
        val src = cheques
        val calc = src.indexOf("DiffUtil.calculateDiff(")
        assertTrue("calculateDiff inside DIFFS.execute", blocks(src, Regex("""DIFFS\.execute\s*\{""")).any { calc in it })
        assertEquals("one diff only", 1, Regex("""DiffUtil\.calculateDiff\(""").findAll(src).count())
        val show = body(src, "show")
        assertTrue(show.contains("val mine = ++shown"))
        assertTrue("the answer comes back on the main thread", show.contains("main.post { landed(mine, newItems, diff) }"))
        assertFalse("the list on screen changes only with its diff", show.substringAfter("DIFFS.execute").contains("items = "))
        val landed = body(src, "landed")
        assertTrue("an older list's diff is dropped", landed.contains("if (mine != shown) return"))
        assertTrue("nothing moves under a stamp", landed.contains("if (holding) { if (waiting == null) waiting = newItems; return }"))
        assertTrue(landed.indexOf("items = newItems") < landed.indexOf("diff.dispatchUpdatesTo(this)"))
        assertEquals("dispatched only where items change with it", 1, Regex("""dispatchUpdatesTo\(""").findAll(src).count())
    }

    @Test fun `the stamp's hold, stamp and release are exactly as they were`() {
        fun flat(s: String) = s.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") }.joinToString(" ")
        val src = cheques
        assertEquals(
            "fun submit(newItems: List<ChequeWithParty>) { if (holding) { waiting = newItems; return } show(newItems) }",
            flat(body(src, "submit"))
        )
        assertEquals(
            "fun hold() { holding = true main.removeCallbacks(release) main.postDelayed(release, MAX_HOLD_MS) }",
            flat(body(src, "hold"))
        )
        assertEquals(
            "fun stamp(id: Long, status: Int) { val holder = recycler?.findViewHolderForItemId(id) as? VH " +
                "val wait = if (holder != null && Motion.enabled(holder.itemView.context)) playStamp(holder, status) else 0L " +
                "main.removeCallbacks(release) if (wait <= 0L) endHold() else main.postDelayed(release, wait) }",
            flat(body(src, "stamp"))
        )
        assertEquals("fun releaseNow() { main.removeCallbacks(release) endHold() }", flat(body(src, "releaseNow")))
        assertEquals(
            "private fun endHold() { holding = false waiting?.let { waiting = null; show(it) } }",
            flat(body(src, "endHold"))
        )
    }
}
