package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2 Jan 2027: the phone's sheet and the computer's panel take a sentence in by the same door ([MeantRead]), teach only where the shop's words may
 * be taught, and load the understanding model off the screen's thread. Neither platform compiles in this module, so their sources are read.
 */
class HudhudMeantDoorSourceTest {

    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main/java").isDirectory && File(it, "desktop/src/main/kotlin").isDirectory }
    private fun text(rel: String) = File(root, rel).readText().replace("\r\n", "\n")
    private val sheet by lazy { text("app/src/main/java/com/innovation313/roshankhata/ui/HudhudSheet.kt") }
    private val pane by lazy { text("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/HudhudPane.kt") }

    @Test
    fun bothComeInByTheOneDoor() {
        for (t in listOf(sheet, pane)) {
            assertEquals(1, Regex("MeantRead\\.read\\(").findAll(t).count())
            assertFalse("the rules are not read past the door", t.contains("HudhudAliasRead.read("))
            assertTrue("the next sentence is told what the card said", t.contains("meant.shown("))
        }
    }

    @Test
    fun onlyWhoMayTeachTheShopsWordsTeachesOrClears() {
        val learns = { t: String -> t.split('\n').filter { it.contains(".learn(place") } }
        assertTrue(learns(sheet).single().contains("if (mayTeachWords())"))
        assertTrue(learns(pane).single().contains("if (DeskAliases.mayTeach())"))
        assertTrue(sheet.contains("MeantRead.forgets(ask) && mayTeachWords() && meantStore().forget()"))
        assertTrue(pane.contains("MeantRead.forgets(q) && DeskAliases.mayTeach() && learnt?.forget() == true"))
    }

    @Test
    fun noneOfTheseBringsTheRestFirst() {
        assertTrue(sheet.contains("meant.none(card)"))
        assertTrue(pane.contains("meant.none(choices)") && pane.contains("none = true"))
    }

    @Test
    fun theModelIsLoadedAsideAndGivenBack() {
        val phone = text("app/src/main/java/com/innovation313/roshankhata/data/MeantPhone.kt")
        assertTrue(phone.contains("AppScope.launch { MeantModel.prepare(timed = true)"))
        assertTrue(phone.contains("isLowRamDevice") && phone.contains("totalMem >= LEAST_MEMORY"))
        assertTrue(phone.contains("AppScope.launch { MeantModel.release() }"))
        assertTrue(sheet.contains("MeantPhone.prepare(ctx)"))
        assertTrue(pane.contains("AppScope.launch { DeskMeant.prepare() }"))
        assertTrue(text("app/src/main/java/com/innovation313/roshankhata/RoshanKhataApp.kt").contains("MeantPhone.trim(level)"))
        assertTrue(text("app/build.gradle.kts").contains("noCompress += \"bin\""))
        assertTrue(text("desktop/build.gradle.kts").contains("\"meaning.bin\""))
    }
}
