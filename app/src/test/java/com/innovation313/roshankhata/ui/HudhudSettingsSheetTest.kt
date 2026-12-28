package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Hudhud's settings page, its layout and its code read as they stand (23 Dec 2026, BC-2720 on; the owner's three pictures of it). */
class HudhudSettingsSheetTest {

    private val main = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
    private val code = File(main, "java/com/innovation313/roshankhata/ui/HudhudVoiceSheet.kt").readText()
    private val layout = File(main, "res/layout/sheet_hudhud_voice.xml").readText()

    /** Every element with an id, in the order it stands on the page. */
    private val page: List<Element> = run {
        val out = ArrayList<Element>()
        fun walk(e: Element) {
            out += e
            for (i in 0 until e.childNodes.length) (e.childNodes.item(i) as? Element)?.let { walk(it) }
        }
        walk(DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(layout.byteInputStream()).documentElement)
        out
    }
    private fun Element.id() = getAttribute("android:id").substringAfter('/')
    private fun body(name: String) = code.substringAfter("fun $name(").substringBefore("\n        }\n")

    @Test fun `every control the page had is still on it`() {
        val ids = page.map { it.id() }.filter { it.isNotEmpty() }
        assertEquals("no id twice", ids.size, ids.toSet().size)
        for (id in listOf("btnHudVoiceClose", "etHudCallMe", "cgHudStyle", "slHudPace", "tvHudPaceValue", "cgHudVoices", "tvHudNoVoice", "btnHudMoreVoices",
            "llHudName", "cgHudNameWay", "llHudPron", "cgHudPronWay", "cgHudFaith", "swHudChirps", "cgHudCalls", "btnHudSample", "tvHudListen", "btnHudListen",
            "swHudLocalEars", "rowHudTools", "llHudTools", "llHudCheck", "swHudCheck", "tvHudCheckCount", "btnHudCheckShare", "btnHudCheckClear", "btnHudMicReport", "rowHudSay", "llHudSay",
            "tvHudFaithLine", "btnHudReset", "rowHudVoice", "llHudVoice", "rowHudMore", "llHudMore")) {
            assertTrue(id, id in ids)
            assertTrue("$id is used", code.contains("R.id.$id)"))
        }
    }

    @Test fun `the page is looked at again on the way back, goes quiet when left, and keeps the name at once`() {
        val life = code.substringAfter("private val lifeWatch").substringBefore("private fun comeBack")
        assertTrue(life.contains("Lifecycle.Event.ON_PAUSE -> saveName()"))
        assertTrue(life.contains("ON_STOP -> { left = true; voice.stop() }"))
        assertTrue(body("comeBack").let { it.contains("loadVoices()") && it.contains("refreshListening()") })
        val close = body("close")
        for (k in listOf("removeObserver(lifeWatch)", "removeLock?.invoke()", "saveName()", "voice.shutdown()", "ears.destroy()")) assertTrue(k, close.contains(k))
        assertTrue("the counter locking closes it", body("start").contains("AccessUi.onLock { if (!closed) sheet.dismiss() }"))
    }

    @Test fun `a voice that did not play is told, a bird never sings over him, and Clear asks first`() {
        assertFalse("no sample whose failure nobody hears", code.contains("object : HudhudVoice.Listener {},"))
        assertEquals(2, Regex("\\n +sampleHeard,").findAll(code).count())
        assertTrue(body("playCall").let { it.indexOf("voice.stop()") in 0 until it.indexOf("playAlways(kind)") && it.contains("if (now < callUntil) return") })
        assertTrue(code.contains("ask(R.string.hudhud_check_clear, R.string.hudhud_check_clear_ask) { if (stillOwner()) clearNow() }"))
    }

    @Test fun `a screen reader hears the headings, whose box it is, and whether a fold is open`() {
        assertEquals("etHudCallMe", page.single { it.getAttribute("android:labelFor").isNotEmpty() }.getAttribute("android:labelFor").substringAfter('/'))
        assertTrue(page.count { it.getAttribute("android:accessibilityHeading") == "true" } >= 8)
        assertTrue(code.contains("FoldState.show(rowTools, open = false)") && code.contains("FoldState.show(rowSay, open = false)") && body("fold").contains("FoldState.show(row, open)"))
        for (e in page.filter { it.tagName.endsWith("SwitchMaterial") || it.id().startsWith("rowHud") }) assertEquals(e.id(), "48dp", e.getAttribute("android:minHeight"))
    }

    // ------------------------------------------------------------------------------------------ the order (BC-2728 on)

    @Test fun `each control stands with its subject, and the sample stands with the voices it lets be heard`() {
        val order = listOf("tvHudVoiceTitle", "btnHudVoiceClose", "svHudSettings", "etHudCallMe",
            "rowHudVoice", "llHudVoice", "cgHudVoices", "tvHudNoVoice", "btnHudMoreVoices", "btnHudSample", "cgHudStyle", "slHudPace",
            "swHudLocalEars", "tvHudListen", "btnHudListen", "cgHudFaith", "tvHudFaithLine",
            "rowHudMore", "llHudMore", "rowHudSay", "llHudSay", "cgHudNameWay", "cgHudPronWay", "swHudChirps", "cgHudCalls", "btnHudReset", "rowHudTools", "llHudTools")
        val ids = page.map { it.id() }
        assertEquals(order, ids.filter { it in order })
        // The title and the way out do not scroll away.
        assertTrue(layout.indexOf("btnHudVoiceClose") < layout.indexOf("<androidx.core.widget.NestedScrollView"))
        // Folds are closed when the page opens.
        for (id in listOf("llHudVoice", "llHudMore", "llHudSay", "llHudTools")) assertEquals("gone", page.single { it.id() == id }.getAttribute("android:visibility"))
    }

    @Test fun `a section's heading is plainly larger than the headings in it`() {
        fun sp(e: Element) = e.getAttribute("android:textSize").removeSuffix("sp").toInt()
        val heads = page.filter { it.tagName == "TextView" && it.getAttribute("android:accessibilityHeading") == "true" && it.id() != "tvHudVoiceTitle" }
        val (bold, plain) = heads.partition { it.getAttribute("android:textStyle") == "bold" }
        assertEquals(setOf(17), (bold + page.single { it.id() == "swHudChirps" }).map { sp(it) }.toSet())
        assertEquals(setOf(14), plain.map { sp(it) }.toSet())
    }

    @Test fun `a way of saying a word is a number, never the spelling made for the engine`() {
        assertTrue(code.contains("choiceChip(cgNameWay, wayWords(i))") && code.contains("choiceChip(cgPronWay, wayWords(i))"))
        assertFalse(Regex("choiceChip\\(\\w+, way\\)").containsMatchIn(code))
        assertTrue("the kept number is the way's own", Regex("chip\\.tag = i\\n").findAll(code).count() == 2)
    }

    @Test fun `the original voice comes back only after a question that names what stays`() {
        assertTrue(code.contains("ask(R.string.hudhud_reset, R.string.hudhud_reset_ask) { resetVoice() }"))
        val words = File(main, "res/values/strings.xml").readText().substringAfter("name=\"hudhud_reset_ask\">").substringBefore("</string>")
        for (w in listOf("Your name", "faith", "listens", "do not change")) assertTrue(w, words.contains(w))
    }

    @Test fun `outside Pakistan the page says customers' messages and posters follow the faith choice`() {
        assertTrue(body("showFaithLine").contains("R.string.hudhud_faith_abroad.takeIf { ShopCountry.current != ShopCountry.PAKISTAN }"))
        assertEquals("at the start and at every choice", 3, Regex("showFaithLine\\(").findAll(code).count())
    }

    @Test fun `the app from Google Play shows no testing tools, only the mic report by its name`() {
        val tools = body("startTools")
        val play = tools.substringAfter("if (!HudhudCheck.available(ctx)) {").substringBefore("return")
        assertTrue(play.contains("tvToolsTitle.setText(R.string.hudhud_mic_report)") && play.contains("rowTools.setOnClickListener { showMicReport() }"))
    }
}
