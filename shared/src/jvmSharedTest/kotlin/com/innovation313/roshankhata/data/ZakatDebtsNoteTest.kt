package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-1390 (MITIGATED 16 Dec 2026, not fixed): the Zakat page subtracts everything the shop owes, while the Hanafi fatwa the knowledge
 * card rests on subtracts only debts that are due. No ruling is made by the app: until a qualified Hanafi scholar rules, the page on
 * both platforms says so in one line under the "debts subtracted" figure, and the formula is unchanged. Invented: stock 500,000, cash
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
        assertTrue("it names the scholar and what the figure does", en.contains("qualified Hanafi scholar; the figure here subtracts everything you owe"))
    }
}
