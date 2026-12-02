package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The book's first open kept off the main thread (2 Dec 2026, the C2 follow-up). Two limits were left by C2: while a
 * daily-copy restore swaps the book under its lock, a KhataDatabase.get() that finds the book closed waits on that lock
 * for the whole swap (Home's onStart called it on the main thread); and a book set aside as damaged is rebuilt from a
 * whole daily copy inside the first get(), on whichever thread asked first. Room's file open is never on the main thread
 * (every query runs on IO), so the wait and the rebuild inside get() were the only first-open work there.
 *
 * Kept, as at C2 (data first): the swap and the rebuild run under the book's lock, before Room is built. Added: the
 * slow work is counted (mayWait); the book is given to a coroutine on the main thread through opened() (IO when it is not
 * open); a book set aside is rebuilt at once on IO (openInBackground from the corruption callback, prepareInBackground
 * at the app's start); Home's own reads await opened(), and while the book may wait Home takes no tap and forwards a
 * notice's screen only once the book is open.
 *
 * A SOURCE check (the lock, the main thread and Room cannot be watched on the JVM); BookFirstOpenOnDeviceTest runs Home
 * during a held restore and over a missing book on the emulator.
 */
class BookFirstOpenOffMainTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }

    private fun source(name: String) = File(root, "com/innovation313/roshankhata/$name").readText().replace("\r\n", "\n")

    private val holder = source("data/KhataDatabaseAndroid.kt")
    private val home = source("MainActivity.kt")
    private val app = source("RoshanKhataApp.kt")

    /** A top-level or member function's text, from its declaration to the closing brace at [indent]. */
    private fun body(text: String, declaration: String, indent: String = ""): String {
        val start = text.indexOf(declaration)
        assertTrue("no $declaration", start >= 0)
        val end = text.indexOf("\n$indent}\n", start)
        assertTrue("$declaration has no end", end > start)
        return text.substring(start, end)
    }

    private fun at(text: String, what: String, from: Int = 0): Int =
        text.indexOf(what, from).also { assertTrue("no $what", it >= 0) }

    /** [text] with string literals and comments blanked to spaces (same length), so braces can be counted. */
    private fun code(text: String): String {
        // Spelt so that a shape check reading this file is not misled by them.
        val blockOpen = "/" + "*"
        val blockClose = "*" + "/"
        val quote = '\u0022'
        val out = StringBuilder(text)
        var i = 0
        fun blank(from: Int, to: Int) { for (k in from until minOf(to, out.length)) if (out[k] != '\n') out[k] = ' ' }
        while (i < text.length) {
            when {
                text.startsWith("//", i) -> { val e = text.indexOf('\n', i).let { if (it < 0) text.length else it }; blank(i, e); i = e }
                text.startsWith(blockOpen, i) -> { val e = text.indexOf(blockClose, i + 2).let { if (it < 0) text.length else it + 2 }; blank(i, e); i = e }
                text.startsWith("\"\"\"", i) -> { val e = text.indexOf("\"\"\"", i + 3).let { if (it < 0) text.length else it + 3 }; blank(i, e); i = e }
                text[i] == quote -> {
                    var e = i + 1
                    while (e < text.length && text[e] != quote && text[e] != '\n') e += if (text[e] == '\\') 2 else 1
                    blank(i, e + 1); i = e + 1
                }
                text[i] == '\'' && i + 2 < text.length && (text[i + 2] == '\'' || text[i + 1] == '\\') -> {
                    val e = text.indexOf('\'', i + 2); blank(i, e + 1); i = e + 1
                }
                else -> i++
            }
        }
        return out.toString()
    }

    /** The openers ("... {" up to the line's start) of every block that encloses [index] in [code], innermost first. */
    private fun enclosing(code: String, index: Int): List<String> {
        val out = ArrayList<String>()
        var depth = 0
        var i = index - 1
        while (i >= 0) {
            when (code[i]) {
                '}' -> depth++
                '{' -> if (depth > 0) depth-- else {
                    val lineStart = code.lastIndexOf('\n', i) + 1
                    out += code.substring(lineStart, i + 1)
                }
            }
            i--
        }
        return out
    }

    // ---- the book for a coroutine on the main thread ----------------------------------------------------------

    @Test fun `opened gives the open book at once, else get on IO, never on the calling thread`() {
        // An expression body: up to the blank line after it.
        val start = at(holder, "suspend fun KhataDatabase.Companion.opened(")
        val opened = holder.substring(start, at(holder, "\n\n", start))
        val now = at(opened, "openNow(context) ?:")
        val io = at(opened, "withContext(kotlinx.coroutines.Dispatchers.IO) { get(context) }")
        assertTrue(now < io)
        assertEquals("get() only inside the IO hop", 1, Regex("""\bget\(""").findAll(opened).count())
    }

    @Test fun `openNow and mayWait never wait, open or build`() {
        val now = body(holder, "fun KhataDatabase.Companion.openNow(")
        val may = body(holder, "fun KhataDatabase.Companion.mayWait(")
        for ((name, text) in listOf("openNow" to now, "mayWait" to may)) {
            for (no in listOf("synchronized", "get(context)", "Room.", "openHelper", "runBlocking", "launch")) {
                assertFalse("$name has $no", text.contains(no))
            }
        }
        assertTrue("the file it answers for is the active shop's", now.contains("instanceFile == Businesses.activeDbFile(context)"))
        val open = at(may, "if (openNow(context) != null) return false")
        val slow = at(may, "if (KhataDatabaseHolder.slow.get() > 0) return true")
        val file = at(may, ".isFile")
        assertTrue("an open book never waits; slow work, then a missing file", open < slow && slow < file)
    }

    // ---- the lock and the slow work under it, as at C2 ---------------------------------------------------------

    @Test fun `get counts a rebuild as slow work and does it before Room is built, under the lock`() {
        val get = body(holder, "fun KhataDatabase.Companion.get(")
        val lock = at(get, "synchronized(KhataDatabaseHolder)")
        val missing = at(get, "val missing = !live.isFile")
        val up = at(get, "if (missing) KhataDatabaseHolder.slow.incrementAndGet()")
        val recover = at(get, "runCatching { SnapshotSwap.recover(live) }")
        val rebuild = at(get, "BookRecovery.recoverIfNeeded(context.applicationContext, file)")
        val fin = at(get, "} finally {", rebuild)
        val down = at(get, "if (missing) KhataDatabaseHolder.slow.decrementAndGet()")
        val seen = at(get, "KhataDatabaseHolder.rebuiltOnMain =")
        val build = at(get, "Room.databaseBuilder(")
        assertTrue(
            "lock -> missing -> counted -> recover -> rebuild -> finally uncounted -> recorded -> Room built",
            lock < missing && missing < up && up < recover && recover < rebuild && rebuild < fin && fin < down &&
                down < seen && seen < build
        )
    }

    @Test fun `whileClosed keeps the whole swap under the book's lock, counted as slow work`() {
        val closed = body(holder, "fun <T> KhataDatabase.Companion.whileClosed(")
        val c = code(closed)
        val lock = at(c, "synchronized(KhataDatabaseHolder) {")
        val swap = at(c, "swap()")
        assertTrue(
            "swap() runs inside synchronized(KhataDatabaseHolder)",
            enclosing(c, swap).any { it.contains("synchronized(KhataDatabaseHolder)") }
        )
        val shut = at(c, "KhataDatabaseHolder.instance = null")
        val up = at(c, "KhataDatabaseHolder.slow.incrementAndGet()")
        val fin = at(c, "} finally {", swap)
        val down = at(c, "KhataDatabaseHolder.slow.decrementAndGet()")
        assertTrue("closed -> counted -> swap -> finally uncounted", lock < shut && shut < up && up < swap && swap < fin && fin < down)
        assertTrue("the uncount is inside the lock too", enclosing(c, down).any { it.contains("synchronized(KhataDatabaseHolder)") })
        assertTrue("signed out after the lock", at(c, "Access.signOut()") > down)
    }

    // ---- a missing book rebuilt off the main thread -----------------------------------------------------------

    @Test fun `a book set aside as damaged is rebuilt at once, on IO`() {
        val get = body(holder, "fun KhataDatabase.Companion.get(")
        val aside = at(get, "onMovedAside = {")
        val forgot = at(get, "KhataDatabaseHolder.instance = null", aside)
        val start = at(get, "KhataDatabase.openInBackground(context.applicationContext)", aside)
        assertTrue("let go first, then the rebuild started", aside < forgot && forgot < start)
        assertTrue("in the callback itself", start < at(get, "}))", aside))
        val bg = body(holder, "fun KhataDatabase.Companion.openInBackground(")
        val io = at(bg, "AppScope.launch(kotlinx.coroutines.Dispatchers.IO)")
        assertTrue("get() only inside the IO launch", at(bg, "get(app)") > io)
        assertFalse("the callback never rebuilds itself (SQLite is mid-error there)", at(get, "}))", aside).let { code(get).substring(aside, it) }.contains("get("))
    }

    @Test fun `the background opens only build the book and never close an open book or open its file`() {
        // A close here would end a write in flight on another thread; an open would make an empty file for a shop that
        // has none yet (a new shop, a helper's copy not received) before its first run or restore says what it holds.
        for (fn in listOf("openInBackground", "prepareInBackground")) {
            val text = code(body(holder, "fun KhataDatabase.Companion.$fn("))
            for (no in listOf("close", "openHelper", "writableDatabase", "readableDatabase", "query(", "whileClosed", "runBlocking")) {
                assertFalse("$fn has $no", text.contains(no))
            }
            assertEquals("$fn calls get() once", 1, Regex("""\bget\(""").findAll(text).count())
        }
    }

    @Test fun `the book's open callback still reads the live-sync letter and the units as it opens`() {
        val get = body(holder, "fun KhataDatabase.Companion.get(")
        val onOpen = at(get, "override fun onOpen(db: SupportSQLiteDatabase) {")
        val units = at(get, "UnitWords.normalizeStored(db)", onOpen)
        val mark = at(get, "NumberMark.mark = liveMarkOf(db, LiveRunner.install(context.applicationContext))", onOpen)
        assertTrue("in onOpen, before the instance is built", units < mark && mark < at(get, ".build()", onOpen))
    }

    @Test fun `the app prepares a book that is not on the disk, on IO, before the first screen`() {
        val onCreate = body(app, "override fun onCreate()", "    ")
        assertTrue(onCreate.contains("KhataDatabase.prepareInBackground(app)"))
        assertTrue(app.contains("import com.innovation313.roshankhata.data.prepareInBackground"))
        val prep = body(holder, "fun KhataDatabase.Companion.prepareInBackground(")
        val io = at(prep, "AppScope.launch(kotlinx.coroutines.Dispatchers.IO)")
        val file = at(prep, ".isFile")
        val get = at(prep, "get(app)")
        assertTrue("the file is looked at on IO, then get()", io < file && file < get)
    }

    // ---- Home ------------------------------------------------------------------------------------------------

    @Test fun `Home never calls get() on the main thread`() {
        val c = code(home)
        val calls = Regex("""KhataDatabase\.get\(""").findAll(c).map { it.range.first }.toList()
        assertTrue("Home still reads the book", calls.isNotEmpty())
        for (i in calls) {
            val line = home.substring(home.lastIndexOf('\n', i) + 1, home.indexOf('\n', i))
            assertTrue(
                "KhataDatabase.get( outside a withContext(Dispatchers.IO) block: ${line.trim()}",
                enclosing(c, i).any { it.contains("withContext(") && it.contains("Dispatchers.IO") }
            )
        }
        for (fn in listOf("private fun observeTotals()", "private fun observeLate()")) {
            assertTrue("$fn awaits the book off the main thread", body(home, fn, "    ").contains("KhataDatabase.opened(this@MainActivity).khataDao()"))
        }
    }

    @Test fun `while the book may wait Home takes no tap and opens a notice's screen only once the book is open`() {
        val onCreate = body(home, "override fun onCreate(savedInstanceState: Bundle?)", "    ")
        // setContentView empties android.R.id.content: a sheet put on before it would be gone at once.
        val page = at(onCreate, "setContentView(R.layout.activity_main)")
        val asked = at(onCreate, "val bookWait = KhataDatabase.mayWait(this)")
        assertTrue("the sheet goes over Home's page, after it is set", page < asked)
        val held = at(onCreate, "if (bookWait) holdTapsUntilTheBookOpens()")
        val notice = at(onCreate, "OPENABLE.firstOrNull")
        assertTrue("asked and held before any screen is opened", asked < held && held < notice)
        val forward = onCreate.substring(at(onCreate, "val open = { startActivity(Intent(this, target)"))
        val direct = at(forward, "if (!bookWait) open()")
        val awaited = at(forward, "KhataDatabase.opened(this@MainActivity)")
        val after = at(forward, "if (!isFinishing && !isDestroyed) open()")
        assertTrue("opened only after the book is", direct < awaited && awaited < after)

        val hold = body(home, "private fun holdTapsUntilTheBookOpens()", "    ")
        val sheet = at(hold, "isClickable = true")
        val added = at(hold, "content.addView(sheet")
        val hidden = at(hold, "IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS")
        val wait = at(hold, "KhataDatabase.opened(this@MainActivity)")
        val fin = at(hold, "} finally {", wait)
        val gone = at(hold, "content.removeView(sheet)", fin)
        val back = at(hold, "page.importantForAccessibility = before", fin)
        val told = at(hold, "tellIfBookWasRebuilt()", gone)
        assertTrue(sheet < added && added < hidden && hidden < wait && wait < fin && fin < gone && gone < back && back < told)
        assertEquals("the sheet is taken away in one place only, the finally after the wait", 1,
            Regex("""removeView\(sheet\)""").findAll(code(hold)).count())
        assertTrue("TalkBack is held off Home's own page", at(hold, "val page = content.getChildAt(0)") < hidden)
        assertFalse("never a wait on the main thread", hold.contains("runBlocking") || hold.contains("KhataDatabase.get("))
    }
}
