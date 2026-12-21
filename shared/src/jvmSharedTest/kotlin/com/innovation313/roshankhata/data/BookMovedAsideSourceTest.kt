package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 21 Dec 2026 review, M3 (BC-1573): after a corruption move-aside the old Room instance stayed open on the renamed
 * `.corrupt-<time>` file, and a screen's lazy dao could save there while the rebuilt book never saw the row. Now the
 * helper refuses every use once the book was moved (BookRecovery.MovedAside), and the old instance is closed on IO
 * after the callback returned. A SOURCE check: Room, SQLite and the file system cannot be driven here; what SQLite does
 * with the stale handle on a real phone is NOT TESTED (only provable on a phone, BookCorruptionOnDeviceTest's kind).
 */
class BookMovedAsideSourceTest {
    private val app: File? = generateSequence(File(".").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/java/com/innovation313/roshankhata/data") }.firstOrNull { it.isDirectory }

    private fun text(name: String): String {
        assumeTrue("the phone's sources are not beside this module", app != null)
        return File(app, name).readText().replace("\r\n", "\n")
    }

    @Test fun theHelperRefusesOnceTheBookWasMoved() {
        val s = text("BookRecovery.kt")
        val create = s.substring(s.indexOf("override fun create("), s.indexOf("class MovedAside"))
        assertTrue("the helper Room gets is the refusing one", create.contains("return RefusingAfterMove(inner.create("))
        assertTrue("with the same flag the callback sets", create.contains("), movedAside)"))
        val wrap = s.substring(s.indexOf("private class RefusingAfterMove("))
        assertEquals("both ways in are refused", 2, Regex("""if \(movedAside\.get\(\)\) throw MovedAside\(\)""").findAll(wrap).count())
        assertTrue(wrap.contains("override val writableDatabase") && wrap.contains("override val readableDatabase"))
        // The refusal is checked BEFORE the inner helper is asked, so a closed inner helper is never reopened by path.
        val w = wrap.substring(wrap.indexOf("override val writableDatabase"))
        assertTrue(w.indexOf("throw MovedAside()") < w.indexOf("return inner.writableDatabase"))
    }

    @Test fun theOldInstanceIsClosedOffTheCallback() {
        val s = text("KhataDatabaseAndroid.kt")
        val moved = s.substring(s.indexOf("onMovedAside = {"), s.indexOf("}))", s.indexOf("onMovedAside = {")))
        // Closed on IO through AppScope, never inline in SQLite's error callback.
        assertTrue(moved.contains("AppScope.launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { old.close() } }"))
        assertTrue("no inline close", !Regex("""^\s*old\??\.close\(\)""", RegexOption.MULTILINE).containsMatchIn(moved))
        assertTrue("the holder lets it go first", moved.indexOf("KhataDatabaseHolder.instance = null") < moved.indexOf("old.close()"))
        // The instance closed is the one this build made.
        assertTrue(s.contains("val built = java.util.concurrent.atomic.AtomicReference<KhataDatabase?>(null)"))
        assertTrue(s.contains(".also {\n                built.set(it)"))
    }
}
