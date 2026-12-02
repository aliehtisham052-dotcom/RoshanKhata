package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The StrictMode watch's last app frames (3 Dec 2026, BC-630..BC-634; CI's emulator, API 30, commit 2a8bb5d). A SOURCE
 * check, as AnrLows2OffMainTest (a Robolectric main looper is the test thread, so "which thread ran it" cannot tell a
 * hop from none):
 *  - BC-630: the daily copies' list (Snapshots.list, 8 cases) is read on IO through LatestRender, and the restore's
 *    order and lock are as they were;
 *  - BC-631: the PDF preview's path check (isFile, canonicalPath, 2 cases) runs on IO before anything of the file;
 *  - BC-632: the poster hero's kept-picture file (shotFile's mkdirs and cacheDir, 2 cases) is found on IO;
 *  - BC-633: the two first-frame preference reads that stay on the main thread say why in the code;
 *  - BC-634: the language store is AppCompat's own (autoStoreLocales), unchanged: its disk work in
 *    super.attachBaseContext is the library's, and the app does not take the storing over.
 */
class StrictModeLowsOffMainTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }.absoluteFile
    private val pkg = File(root, "com/innovation313/roshankhata")
    private val mainDir: File = root.parentFile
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

    /** [source] with comments and strings blanked, so a word in a comment is not code. */
    private fun code(source: String): String {
        val out = StringBuilder(source.length)
        var i = 0
        while (i < source.length) {
            when {
                source.startsWith("/*", i) -> {
                    val j = source.indexOf("*/", i + 2).let { if (it < 0) source.length else it + 2 }
                    for (k in i until j) out.append(if (source[k] == '\n') '\n' else ' ')
                    i = j
                }
                source.startsWith("//", i) -> {
                    val j = source.indexOf('\n', i).let { if (it < 0) source.length else it }
                    repeat(j - i) { out.append(' ') }
                    i = j
                }
                source[i] == '"' -> {
                    var j = i + 1
                    while (j < source.length && source[j] != '"' && source[j] != '\n') j += if (source[j] == '\\') 2 else 1
                    j = minOf(j + 1, source.length)
                    out.append('"'); repeat(j - i - 2) { out.append(' ') }; if (j - i >= 2) out.append('"')
                    i = j
                }
                else -> { out.append(source[i]); i++ }
            }
        }
        return out.toString()
    }

    private fun blocks(source: String, opener: Regex): List<IntRange> =
        opener.findAll(source).map { m -> val open = m.range.last; open..close(source, open) }.toList()

    private val offMain = Regex("""withContext\((kotlinx\.coroutines\.)?Dispatchers\.(IO|Default)\)\s*\{|compute = \{""")

    private fun isOffMain(source: String, index: Int) = blocks(source, offMain).any { index in it }

    private fun markedWorker(source: String, name: String): Boolean =
        Regex("""@(androidx\.annotation\.)?WorkerThread\s+(private |internal )?fun $name\(""").containsMatchIn(source)

    // ---------------------------------------------------------------- BC-630, the daily copies' list

    @Test fun `the daily copies are listed on IO through LatestRender and shown as before`() {
        val screen = read("SnapshotsActivity.kt")
        val c = code(screen)
        assertTrue("LatestRender on IO", c.contains("LatestRender(lifecycleScope, kotlinx.coroutines.Dispatchers.IO)"))
        val refresh = body(c, "refresh")
        assertTrue(refresh.contains("listing.show(compute = { Snapshots.list(app) }) { items ->"))
        assertTrue("the same rows", refresh.contains("adapter.submit(items)"))
        assertTrue("the empty words only when there is none",
            refresh.contains("empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE"))
        val calls = Regex("""Snapshots\.list\(""").findAll(c).map { it.range.first }.toList()
        assertEquals("one call, the IO one", 1, calls.size)
        assertTrue("the call is inside compute = { }", isOffMain(c, calls.single()))
        assertFalse("the application's context is read on main, not the screen inside the lambda",
            refresh.contains("Snapshots.list(this"))
    }

    @Test fun `the list keeps the restore's order and takes no lock`() {
        val screen = code(read("SnapshotsActivity.kt"))
        // The list after a restore that did not replace the book comes only from the end's button.
        assertTrue(body(screen, "afterRun").contains("refresh()"))
        assertTrue(screen.contains("if (!Snapshots.restoring && Snapshots.run.value == null) confirm(s)"))
        assertTrue(screen.contains("if (Snapshots.restoring || Snapshots.run.value != null) return"))
        val snaps = read("data/Snapshots.kt")
        assertTrue("Snapshots.list is for a worker thread", markedWorker(snaps, "list"))
        assertTrue("so is the rebuild that reads it", markedWorker(snaps, "rebuildMissingBook"))
        val list = body(code(snaps), "list")
        for (lock in listOf("restoreLock", "synchronized", "whileClosed", "withLock", "KhataDatabase")) {
            assertFalse("Snapshots.list takes $lock", list.contains(lock))
        }
        val c = code(snaps)
        val restore = c.substring(c.indexOf("fun restore("), c.indexOf("fun restoreAlone("))
        assertTrue("one restore at a time, as before", restore.contains("if (!restoreLock.tryLock()) return RestoreResult.Failed"))
        assertTrue(code(snaps).contains("AppScope.launch(kotlinx.coroutines.Dispatchers.IO)"))
    }

    // ---------------------------------------------------------------- BC-631, the PDF preview's path check

    @Test fun `the PDF's path is checked on IO before anything of the file`() {
        val src = read("PdfPreviewActivity.kt")
        val c = code(src)
        val onCreate = body(c, "onCreate")
        val launch = onCreate.indexOf("lifecycleScope.launch {")
        assertTrue(launch > 0)
        val before = onCreate.substring(0, launch)
        for (disk in listOf(".isFile", "canonicalPath", "cacheDir", ".exists(")) {
            assertFalse("$disk on the main thread in onCreate", before.contains(disk))
        }
        assertTrue(markedWorker(src, "ownCacheFile"))
        assertTrue("the same check", body(c, "ownCacheFile").contains("it.isFile && it.canonicalPath.startsWith(cacheDir.canonicalPath)"))
        val check = onCreate.indexOf("val checked = withContext(Dispatchers.IO) { ownCacheFile(path) }")
        assertTrue("the check is on IO", check > launch)
        val refused = onCreate.indexOf("if (checked == null) {", check)
        val kept = onCreate.indexOf("file = checked", check)
        val share = onCreate.indexOf("btnPreviewShare", check)
        val opened = onCreate.indexOf("ParcelFileDescriptor.open(file", check)
        assertTrue("a path that fails closes the screen before the file is taken", refused in (check + 1) until kept)
        assertTrue(onCreate.substring(refused, kept).contains("finish()"))
        assertTrue("Share is given the file only once it passed", share > kept)
        assertTrue("the renderer opens only a checked file", opened > kept)
        assertEquals("one Share wiring", 1, Regex("btnPreviewShare").findAll(c).count())
        assertTrue("no path: closed at once, as before", onCreate.contains("if (path == null) {"))
    }

    // ---------------------------------------------------------------- BC-632, the poster hero's kept picture

    @Test fun `the hero's kept picture is found and read on IO`() {
        val src = read("PosterActivity.kt")
        val c = code(src)
        assertTrue(markedWorker(src, "shotFile"))
        assertTrue("the folder is still made", body(c, "shotFile").contains("mkdirs()"))
        val calls = Regex("""(?<![\w.])shotFile\(""").findAll(c).map { it.range.first }
            .filter { !c.substring(maxOf(0, it - 12), it).contains("fun ") }.toList()
        assertEquals(1, calls.size)
        assertTrue("shotFile is called on IO", isOffMain(c, calls.single()))
        val hero = body(c, "heroShot")
        val block = hero.indexOf("val (file, kept) = if (clock) null to null else withContext(Dispatchers.IO) {")
        assertTrue(block > 0)
        val io = hero.substring(block, close(hero, hero.indexOf('{', block + 60)))
        assertTrue("found and read in one hop", io.contains("shotFile(key, moving, w, h)") && io.contains("BitmapFactory.decodeFile(f.path)"))
        assertTrue("a clock's picture is never kept", hero.contains("if (clock) null to null"))
        assertTrue("the write still goes to the same file on IO", hero.contains("if (taken != null && file != null) withContext(Dispatchers.IO) {"))
        assertFalse("no folder made on main", Regex("""shotDir\(\)""").containsMatchIn(hero))
        val start = c.indexOf(hero)
        Regex("""BitmapFactory\.decode\w*\(|\.exists\(\)""").findAll(hero).forEach { m ->
            assertTrue("heroShot reads the kept picture on main: ${m.value}", isOffMain(c, start + m.range.first))
        }
    }

    // ---------------------------------------------------------------- BC-633, kept on main with the reason

    @Test fun `the first-frame reads that stay on main say why`() {
        val card = read("BusinessCardActivity.kt")
        val cardRead = card.indexOf("val prefs = applicationContext.getSharedPreferences(PREFS + Businesses.suffix(this), MODE_PRIVATE)")
        assertTrue(cardRead > 0)
        assertTrue("its reason sits just above it", card.substring(maxOf(0, cardRead - 900), cardRead).contains("BC-633"))
        val inv = read("data/InvoiceFeatureSettings.kt")
        val prefs = inv.indexOf("private fun prefs(")
        val open = inv.indexOf("getSharedPreferences(PREFS + Businesses.suffix(context)", prefs)
        assertTrue(prefs > 0 && open > prefs)
        assertTrue(inv.substring(prefs, open).contains("BC-633"))
        assertTrue("on the application's context (BC-610)", inv.substring(prefs, open).contains("(context.applicationContext ?: context)"))
    }

    // ---------------------------------------------------------------- BC-634, AppCompat's own language store

    @Test fun `the language store stays AppCompat's own and the app does not take it over`() {
        val manifest = File(mainDir, "AndroidManifest.xml").readText()
        val holder = manifest.indexOf("androidx.appcompat.app.AppLocalesMetadataHolderService")
        assertTrue("the holder service is declared", holder > 0)
        val service = manifest.substring(holder, manifest.indexOf("</service>", holder))
        assertTrue("never started, as AndroidX asks", service.contains("android:enabled=\"false\""))
        assertTrue(Regex("""android:name="autoStoreLocales"\s+android:value="true"""").containsMatchIn(service))
        val base = code(read("BaseActivity.kt"))
        val attach = body(base, "attachBaseContext")
        assertTrue("the language is applied by AppCompat in super.attachBaseContext",
            attach.contains("super.attachBaseContext(TextSize.wrap(newBase))"))
        for (taken in listOf("setApplicationLocales", "openFileOutput", "openFileInput", "deleteFile", "Locale.setDefault")) {
            assertFalse("attachBaseContext does $taken", attach.contains(taken))
        }
        // Nothing in the app reads or writes AppCompat's record file itself.
        pkg.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
            val t = f.readText()
            assertFalse("${f.name} touches AppCompat's locale record",
                t.contains("application_locales_record_file") || t.contains("AppLocalesStorageHelper"))
        }
        // The owner's language is set where an AppCompat screen lives (its delegate stores it on a worker thread).
        val setters = pkg.walkTopDown().filter { it.isFile && it.extension == "kt" && code(it.readText()).contains("setApplicationLocales(") }
            .map { it.name }.toList()
        assertEquals(listOf("LanguageActivity.kt"), setters)
        assertTrue(body(code(read("LanguageActivity.kt")), "choose").contains("AppCompatDelegate.setApplicationLocales("))
    }
}
