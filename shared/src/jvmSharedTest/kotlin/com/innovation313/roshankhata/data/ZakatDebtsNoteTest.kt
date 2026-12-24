package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-1390: the Zakat page subtracts everything the shop owes. Darul Ifta Ahlesunnat's fatwa Kan-14461 (the owner's own source, 24 Dec 2026) says
 * the same: all instalments still owed come off, interest does not. The app rules nothing itself: the page on
 * both platforms names the fatwa in one line under the "debts subtracted" figure, and the formula is unchanged. Invented: stock 500,000, cash
 * 100,000, a supplier owed 150,000 and a 2-year machine loan of 200,000: the base stays 250,000, with the line beneath it.
 */
class ZakatDebtsNoteTest {

    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "app/src/main/res").isDirectory && File(it, "desktop/src/main/kotlin").isDirectory }

    private fun text(rel: String) = File(root, rel).readText().replace("\r\n", "\n")

    @Test
    fun theScholarLineStandsUnderTheDebtsOnBothPlatformsInEveryLanguage() {
        val layout = text("app/src/main/res/layout/activity_zakat.xml")
        val payables = layout.indexOf("@+id/tvPayables\"")
        val note = layout.indexOf("@string/zakat_debts_scholar_note")
        assertTrue("the phone's line follows the debts figure", payables in 0 until note)
        val pane = text("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/ZakatPane.kt")
        val owe = pane.indexOf("W.you_owe_others")
        assertTrue("the computer's line follows the debts figure", owe >= 0 && pane.indexOf("word(W.zakat_debts_scholar_note)") > owe)
        val dirs = listOf("values", "values-ur", "values-b+ur+Latn", "values-hi", "values-ar", "values-fa", "values-bn", "values-in", "values-sd")
        for (d in dirs) {
            val s = text("app/src/main/res/$d/strings.xml")
            assertTrue("$d has the line", s.contains("<string name=\"zakat_debts_scholar_note\">"))
        }
        val en = text("app/src/main/res/values/strings.xml")
        assertTrue("it says what the figure does and names the scholar", en.contains("Everything you owe is subtracted here") && en.contains("ask a qualified Hanafi scholar"))
        // the fatwas the two notes rest on (Darul Ifta Ahlesunnat, read 24 Dec 2026) stand in each language, so the owner can look them up
        for (d in dirs) { val s = text("app/src/main/res/$d/strings.xml"); assertTrue(d, s.contains("Kan-14461") && s.contains("IEC-0274")) }
    }
}
