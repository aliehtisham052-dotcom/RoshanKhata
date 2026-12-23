package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The check log (22 Dec 2026, BC-1609, F-10): a row keeps no secret and runs nothing in a spreadsheet; only a test build has the log, and only the
 * owner fills, shares or clears it. The Android halves are read as source.
 */
class CheckLogOwnerOnlyTest {

    private val main = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private fun read(path: String) = File(main, "com/innovation313/roshankhata/$path").readText().replace("\r\n", "\n")

    @Test
    fun aRowKeepsNoSecretAndNoFormula() {
        val (lines, row) = CheckLog.add(emptyList(), "2026-12-22 10:00", "ur-Latn", "mera pin 1234 hai", "Chat", "Theek hai")
        assertEquals(1, row)
        assertFalse(lines.last(), lines.last().contains("1234"))
        assertTrue(lines.last().contains(CheckLog.HIDDEN))
        val plain = CheckLog.add(emptyList(), "2026-12-22 10:00", "ur-Latn", "Kamran ka hisaab", "Parties", "Rs 500").first
        assertTrue(plain.last().contains("Kamran ka hisaab"))
        val sheet = CheckLog.forSheet(listOf("1\t=1+1\tKamran"))
        assertFalse("a formula is written as words", sheet.single().split('\t')[1].startsWith("="))
    }

    @Test
    fun aPlayBuildHasNoCheckAndATestBuildsIsTheOwners() {
        val log = read("ui/HudhudCheck.kt")
        assertTrue(log.contains("context.packageName.endsWith(\".dev\")") && log.contains("FLAG_DEBUGGABLE"))
        assertTrue(log.contains("fun isOn(context: Context): Boolean = available(context) && "))
        val sheet = read("ui/HudhudSheet.kt")
        val offer = sheet.substring(sheet.indexOf("private fun offerCheck("), sheet.indexOf("private fun markCheck("))
        assertTrue(offer.indexOf("HudhudCheck.mayUse(ctx)") in 0 until offer.indexOf("HudhudCheck.record("))
        val settings = read("ui/HudhudVoiceSheet.kt")
        val check = settings.substring(settings.indexOf("private fun startCheck()"), settings.indexOf("private fun showMicReport()"))
        assertTrue(check.indexOf("if (!HudhudCheck.available(ctx))") in 0 until check.indexOf("swCheck.isEnabled = false"))
        // The switch, Share and Clear each ask again at the tap, and Clear once more after its question.
        assertEquals(5, Regex("stillOwner\\(\\)").findAll(check).count())
    }

    @Test
    fun theShopsWordsStayWithTheShopTheyWereReadFrom() {
        val store = read("data/AliasPrefs.kt")
        assertTrue("one shop for as long as the store is held", store.contains("val shop by lazy { Businesses.active("))
        assertTrue("and a new store for each use", read("ui/HudhudSheet.kt").contains("AliasStore get() ="))
    }
}
