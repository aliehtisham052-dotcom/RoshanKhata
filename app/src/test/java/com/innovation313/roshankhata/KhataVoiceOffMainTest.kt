package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The ANR audit of 2 Dec 2026, C1: the Khata microphone read the whole book on the main thread — the candidate chosen
 * by scoring every name, the sentence read against every name, the confident match, the names met across scripts and
 * the picker's order — seconds of a frozen screen on a wholesaler's 10,000 customers. A SOURCE check, as
 * BusinessSwitchOffMainTest (Robolectric's main looper is the test thread, so "which thread ran it" cannot tell a hop
 * to Default from none). Holds that handleSpoken hands the work to Dispatchers.Default, that every whole-book call of
 * the microphone lives only in the functions run there, and that those touch nothing of the screen.
 */
class KhataVoiceOffMainTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private val source: String = File(root, "com/innovation313/roshankhata/KhataActivity.kt").readText()

    /** A member function's text, from its declaration to the closing brace at the class's member indent. */
    private fun body(name: String): String {
        val start = source.indexOf("private fun $name(")
        assertTrue("KhataActivity has no $name", start >= 0)
        val end = source.indexOf("\n    }\n", start)
        assertTrue("$name has no end", end > start)
        return source.substring(start, end)
    }

    /** The functions that run on Dispatchers.Default for the microphone. */
    private val offMain = listOf("readSpoken", "chooseSpoken", "pickOrder")

    /** Every call that goes over the whole book. */
    private val wholeBook = listOf(
        "VoiceEntry.parse(", "NameSearch.confidentMatch(", "acrossScriptsOf(", "NameSearch.rankSpoken(", "NameSearch.scoreSpoken(",
        "SpokenParties.met(", "KhataMicDraft.agreed("
    )

    @Test fun `handleSpoken reads the sentence on the Default dispatcher`() {
        val handle = body("handleSpoken")
        val hop = handle.substringAfter("withContext(Dispatchers.Default)", "")
        assertTrue("handleSpoken does not hop to Dispatchers.Default", hop.isNotEmpty())
        assertTrue("readSpoken runs inside the hop", hop.substringBefore("}").contains("readSpoken("))
        for (call in wholeBook + listOf("chooseSpoken(", "pickOrder(")) {
            assertFalse("handleSpoken calls $call on the main thread", handle.contains(call))
        }
        // Shown only while the screen is there.
        assertTrue(handle.contains("isFinishing || isDestroyed"))
    }

    @Test fun `every whole-book call of the microphone is inside the functions run off the main thread`() {
        var rest = source
        for (name in offMain) rest = rest.replace(body(name), "")
        for (call in wholeBook) {
            assertFalse("KhataActivity calls $call outside ${offMain.joinToString()}", rest.contains(call))
        }
    }

    @Test fun `the microphone decides who was named by the shared same-name rule and never cuts the picker`() {
        // W2 (7 Dec 2026): the confident match alone opened Haji Ahmad's page for "Haji Adnan ko 500 diye"; the shared rule
        // (SpokenParties, HudhudKhataMicNamesTest) narrows by the place, father's name, title and phone start as Hudhud does.
        val read = body("readSpoken")
        assertTrue("readSpoken does not use SpokenParties.met", read.contains("SpokenParties.met(") && read.contains("met.sure"))
        assertFalse("readSpoken decides with the confident match alone again", read.contains("NameSearch.confidentMatch("))
        // Every customer stays reachable in the picker: no fixed cut of the list.
        for (name in listOf("readSpoken", "pickOrder")) {
            val text = body(name)
            for (cut in listOf(".take(", ".subList(", ".dropLast(")) assertFalse("$name cuts the list with $cut", text.contains(cut))
        }
    }

    @Test fun `the functions run off the main thread touch nothing of the screen`() {
        val screen = listOf("getString(", "findViewById", "allParties", "Toast", "startActivity(", "showVoiceStrip(", "ChoiceSheet.show(")
        for (name in offMain) {
            val text = body(name)
            for (touch in screen) assertFalse("$name touches $touch off the main thread", text.contains(touch))
        }
    }

    @Test fun `the microphone fills in an amount only when Hudhud's own reading agrees (BC-927)`() {
        val read = body("readSpoken")
        assertTrue("readSpoken does not ask KhataMicDraft.agreed", read.contains("KhataMicDraft.agreed("))
        // What is shown and opened is the checked amount and side, never parse's own.
        assertTrue(read.contains("SpokenRead.One(heard, party, safeAmount, safeSide"))
        assertTrue(read.contains("SpokenRead.Pick(heard, safeAmount, safeSide ?: true"))
    }
}
