package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The first read of the startup preference files kept off the main thread (2 Dec 2026, BC-600..BC-608; the CI StrictMode
 * watch at a8852e1: all 449 cases did the app's own disk work on the main thread, 6366 reads and 898 writes, the first
 * app frame a preference file's getSharedPreferences line in 394 (Businesses.prefs) + 29 (TextSize.level) + 11
 * (ScreenSecurity.isBlocked) + 8 (LanguageActivity.isChosen) of them).
 *
 * Why those lines: a screen's own context keeps its own table of preference paths, so the first time each screen asks
 * for a file Android checks the shared_prefs folder on the disk (the exists() in getPreferencesDir), on the caller's
 * thread; and the first read of a file whose load has not finished waits for the disk. Fixed by opening the files on the
 * application's context (one lookup per process) and starting their loads on a thread of their own at the app's start.
 * The same file, the same values: Android keeps one in-memory copy per file for the whole process.
 *
 * A SOURCE check (the main thread, StrictMode and the shared_prefs folder cannot be watched on the JVM); the CI
 * StrictMode watch (StrictModeWatch, EveryScreenOpensTest) is the real proof. scripts/check_main_thread.py's
 * prefs_on_app_context holds the same rule for the files in its APP_PREFS list.
 */
class PrefsFirstReadOffMainTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }

    private fun source(name: String) = File(root, "com/innovation313/roshankhata/$name").readText().replace("\r\n", "\n")

    /** [text] without its comment lines and the text after a `//`, so only code is read. */
    private fun code(text: String): String = text.lines()
        .filterNot { val t = it.trim(); t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n") { it.substringBefore(" // ") }

    /** A function's text, from its declaration to the closing brace at [indent]. */
    private fun body(text: String, declaration: String, indent: String = "    "): String {
        val start = text.indexOf(declaration)
        assertTrue("no $declaration", start >= 0)
        val end = text.indexOf("\n$indent}\n", start)
        assertTrue("$declaration has no end", end > start)
        return text.substring(start, end)
    }

    private val appContextOpen = "(context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)"

    private fun opensOnlyOnTheAppContext(file: String) {
        val c = code(source(file))
        assertTrue("$file opens its file on the application's context", c.contains(appContextOpen))
        val opens = Regex("""getSharedPreferences\(PREFS""").findAll(c).count()
        assertEquals("$file opens its file in exactly one place, the app-context helper", 1, opens)
    }

    @Test fun `the shops' registry is opened on the application's context`() {
        opensOnlyOnTheAppContext("data/Businesses.kt")
    }

    @Test fun `the text size, the screen-privacy switch and the language mark are opened on the application's context`() {
        opensOnlyOnTheAppContext("data/TextSize.kt")
        opensOnlyOnTheAppContext("data/ScreenSecurity.kt")
        val lang = code(source("LanguageActivity.kt"))
        assertTrue(lang.contains(appContextOpen.replace("(context.", "(context.")))
        assertEquals("the language page opens its file only through the helper", 1,
            Regex("""getSharedPreferences\(PREFS""").findAll(lang).count())
        assertTrue("Continue's mark goes through the same helper", lang.contains("prefs(this)\n            .edit().putBoolean(KEY_CHOSEN, true).apply()"))
    }

    @Test fun `the app starts every startup preference file loading on a thread of its own, first`() {
        val app = source("RoshanKhataApp.kt")
        val onCreate = body(app, "override fun onCreate()")
        val warm = onCreate.indexOf("warmPrefs()")
        assertTrue("onCreate warms the files", warm >= 0)
        assertTrue("before the first preference read (the viewer role)", warm < onCreate.indexOf("ViewerMode.init(this)"))
        val w = body(app, "private fun warmPrefs()")
        val thread = w.indexOf("Thread({")
        assertTrue("on a thread of its own", thread >= 0 && w.contains("\"prefs-warm\").start()"))
        for (name in listOf("businesses", "viewer_mode", "text_size", "screen_security", "language", "setup", "app_language",
            "theme", "print_digits", "access_device", "roshan_khata_prefs", "usage_log", "hudhud_check", "hudhud")) {
            val at = w.indexOf("app.getSharedPreferences(\"$name\", MODE_PRIVATE)")
            assertTrue("\"$name\" is warmed", at > thread)
        }
        assertTrue("the open shop's own profile too", w.contains("getSharedPreferences(\"business_profile_b\$shop\""))
        assertTrue("a failure never stops the app starting", w.indexOf("runCatching {") in 0 until thread)
    }

    @Test fun `the warm-up reads nothing into the app and writes nothing`() {
        val w = code(body(source("RoshanKhataApp.kt"), "private fun warmPrefs()"))
        for (write in listOf(".edit(", ".commit(", ".apply(", ".put", ".remove(", ".clear(", "deleteSharedPreferences")) {
            assertFalse("the warm-up writes ($write)", w.contains(write))
        }
        // contains() only waits for the load; the key is one no file holds.
        assertTrue(w.contains("it.contains(WARM_KEY)"))
        assertTrue(source("RoshanKhataApp.kt").contains("const val WARM_KEY = \"__warm__\""))
    }

    @Test fun `every screen's own preference reads go through the application's context`() {
        val base = code(source("BaseActivity.kt"))
        assertTrue(base.contains("PrintDigits.load(applicationContext)"))
        assertTrue(base.contains("Currency.refresh(applicationContext)"))
        assertTrue(base.contains("ShopCalendar.refresh(applicationContext)"))
        assertTrue(base.contains("AppLock.required(app)"))
        for (old in listOf("PrintDigits.load(this)", "Currency.refresh(this)", "ShopCalendar.refresh(this)", "AppLock.required(this)")) {
            assertFalse("BaseActivity reads on the screen's own context: $old", base.contains(old))
        }
        // The text size is read before the first frame on purpose (no jump of size): still in attachBaseContext, first.
        val attach = body(base, "override fun attachBaseContext(newBase: Context)")
        assertTrue(attach.indexOf("TextSize.level(newBase)") in 0 until attach.indexOf("super.attachBaseContext(TextSize.wrap(newBase))"))
    }

    @Test fun `the counter's sign-in sheet reaches the book off the main thread when it is not open`() {
        val base = code(source("BaseActivity.kt"))
        val resume = body(base, "override fun onResume()")
        assertTrue("onResume goes through the gate", resume.contains("counterGate()"))
        assertFalse("onResume no longer reaches the book itself", resume.contains("AccessUi.lockGate("))
        val gate = body(base, "internal fun counterGate()")
        val locked = gate.indexOf("if (!com.innovation313.roshankhata.data.Access.locked) return")
        val openNow = gate.indexOf("KhataDatabase.openNow(this) != null")
        val hide = gate.indexOf("content?.visibility = android.view.View.INVISIBLE")
        val launch = gate.indexOf("lifecycleScope.launch {")
        val opened = gate.indexOf("KhataDatabase.opened(app)")
        val gone = gate.indexOf("if (isFinishing || isDestroyed) return@launch")
        val sheet = gate.lastIndexOf("AccessUi.lockGate(this@BaseActivity)")
        assertTrue("nothing for an unlocked phone", locked >= 0 && locked < openNow)
        assertTrue("the open book: the sheet at once, as before", openNow >= 0 && gate.indexOf("AccessUi.lockGate(this)") in openNow until hide)
        assertTrue("the screen is hidden before anything waits", hide in openNow until launch)
        assertTrue("the book is opened in the coroutine (IO when it is not open)", opened in launch until gone)
        assertTrue("a screen gone meanwhile shows nothing", gone in opened until sheet)
        assertTrue("the sheet comes only while still locked", gate.contains("if (com.innovation313.roshankhata.data.Access.locked) com.innovation313.roshankhata.ui.AccessUi.lockGate(this@BaseActivity)"))
        assertFalse("no KhataDatabase.get() on the screen's thread here", gate.contains("KhataDatabase.get("))
    }

    @Test fun `the chatbot's check switch is read on IO and a mark outlives the sheet`() {
        val sheet = code(source("ui/HudhudSheet.kt"))
        val offer = body(sheet, "private fun offerCheck(", "        ")
        val io = offer.indexOf("withContext(Dispatchers.IO) {")
        val isOn = offer.indexOf("HudhudCheck.isOn(ctx)")
        assertTrue("the switch is read inside the IO block", io >= 0 && isOn > io)
        assertEquals("and only there", 1, Regex("""HudhudCheck\.isOn\(""").findAll(offer).count())
        assertTrue("off: nothing written, nothing shown", offer.contains("if (!HudhudCheck.isOn(ctx)) return@withContext null"))
        val mark = body(sheet, "private fun markCheck(", "        ")
        assertTrue("on the app's own scope", Regex("""AppScope\.launch\(Dispatchers\.IO\) \{\s+val done = runCatching \{ HudhudCheck\.mark\(app, row, right\) \}""").containsMatchIn(mark))
        assertFalse("not the screen's scope, cancelled with it", mark.contains("lifecycleScope"))
        assertTrue("the sheet's switches on the application's context",
            sheet.contains("val prefs = host.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)"))
    }

    /** Every getSharedPreferences( in [text]'s code, with what stands before it on its line. */
    private fun opens(text: String): List<String> = code(text).lines().flatMap { line ->
        Regex("""getSharedPreferences\(""").findAll(line).map { line.substring(0, it.range.last + 1) }.toList()
    }

    @Test fun `every preference file in the app is opened on the application's context`() {
        // BC-610 (2 Dec 2026): the same cause as BC-600 in 34 more files, from App Lock and the theme to the printer's choice.
        val onApp = Regex("""(?:\bapplicationContext|\.applicationContext\s*\?:\s*\w+\s*\))\s*\.getSharedPreferences\($""")
        val appVal = Regex("""\bapp\s*\.getSharedPreferences\($""")
        val bound = Regex("""\bval\s+app\s*=\s*(?:\w+\.)?applicationContext\b""")
        val files = root.walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue("the app's sources were found", files.size > 100)
        var seen = 0
        val bad = mutableListOf<String>()
        for (f in files) {
            val text = f.readText()
            val appOk = f.name == "RoshanKhataApp.kt" || bound.containsMatchIn(code(text))
            for (before in opens(text)) {
                seen++
                if (!onApp.containsMatchIn(before) && !(appOk && appVal.containsMatchIn(before))) bad += "${f.name}: ${before.trim()}"
            }
        }
        assertTrue("the opens were found ($seen)", seen > 60)
        assertTrue("opened on a caller's own context:\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun `the front door's and Home's own files are warmed too`() {
        val w = body(source("RoshanKhataApp.kt"), "private fun warmPrefs()")
        val thread = w.indexOf("Thread({")
        for (name in listOf("balance_privacy", "coach_marks", "home_offers", "seal_offer", "backup_reminder", "book_recovery",
            "feature_intro")) {
            assertTrue("\"$name\" is warmed", w.indexOf("app.getSharedPreferences(\"$name\", MODE_PRIVATE)") > thread)
        }
    }

    @Test fun `the check switch in Hudhud's settings is read on IO and takes no tap until then`() {
        val s = code(source("ui/HudhudVoiceSheet.kt"))
        val start = body(s, "private fun startCheck()", "        ")
        val off = start.indexOf("swCheck.isEnabled = false")
        val launch = start.indexOf("host.lifecycleScope.launch {")
        val read = start.indexOf("withContext(Dispatchers.IO) { HudhudCheck.isOn(ctx) }")
        val shown = start.indexOf("swCheck.isChecked = on")
        val listens = start.indexOf("swCheck.setOnCheckedChangeListener")
        val on = start.indexOf("swCheck.isEnabled = true")
        assertTrue("no tap before the switch is read", off in 0 until launch)
        assertTrue("read on IO, in the coroutine", read > launch)
        assertTrue("shown, then listening, then enabled", shown in read until listens && listens < on)
        assertFalse("not read on the main thread", start.contains("swCheck.isChecked = HudhudCheck.isOn(ctx)"))
    }

    @Test fun `the setup's marks still wait for the disk`() {
        val s = code(source("data/SetupProgress.kt"))
        assertTrue(s.contains("prefs(context).edit().putBoolean(KEY_STARTED, true).commit()"))
        assertTrue(s.contains("prefs(context).edit().putBoolean(KEY_DONE, true).commit()"))
        assertTrue(s.contains("(context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)"))
    }

    @Test fun `durable writes stay durable - the shop switch and the registry still wait for the disk, off the main thread`() {
        val b = code(source("data/Businesses.kt"))
        assertTrue(body(b, "fun switchTo(").contains("keep(context, \"open shop\") { putLong(KEY_ACTIVE, id) }"))
        assertTrue(body(b, "private fun save(").contains("putString(KEY_LIST, ShopRegister.write("))
        assertTrue(body(b, "fun create(").contains("keep(context, \"highest id\") { putLong(KEY_HIGHEST, id) }"))
        assertTrue("every one of them is waited for and its answer read (BC-3361)", body(b, "private fun keep(").contains("if (edit.commit()) return"))
        assertEquals("no registry write became apply()", 0,
            Regex("""putLong\(KEY_(ACTIVE|HIGHEST)[^\n]*\.apply\(\)|putString\(KEY_LIST[^\n]*\.apply\(\)""").findAll(b).count())
        val off = body(b, "suspend fun switchOffMain(")
        assertTrue("the switch runs on IO", off.contains("withContext(Dispatchers.IO) { switchTo(context.applicationContext, id) }"))
    }
}
