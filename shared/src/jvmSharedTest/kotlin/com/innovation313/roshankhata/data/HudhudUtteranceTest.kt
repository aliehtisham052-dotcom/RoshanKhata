package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudUtterance.Kind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * The first stage ([HudhudUtterance], wp32): what kind of thing was said, with no book. The floors are BELOW what was measured on 23 Dec 2026
 * (second set, never seen by the training: 75.6%); they catch a broken file or a drifted feature, they are not the stage's figure.
 */
class HudhudUtteranceTest {
    private fun file(p: String): File = listOf(File(p), File("../$p")).first { it.exists() }
    private fun rows(name: String) = file("shared/src/jvmSharedTest/resources/hudhud/mind/$name").readLines().filter { it.isNotBlank() && it[0] != '#' }.map { it.split('\t') }

    @Before fun load() = HudhudUtterance.useModel(file("app/src/main/assets/hudhud/kind.bin").readBytes())
    @After fun unload() = HudhudUtterance.useModel(null as ByteArray?)

    @Test fun freshSentencesKeepTheirFloor() {
        val r = rows("heldout2.tsv")
        val right = r.count { HudhudUtterance.read(it[2])?.kind?.name == it[0] }
        assertTrue("$right of ${r.size}", right >= r.size * 70 / 100)
    }

    /** The fourth set, written after the reader was frozen: 92 of 121 (76.0%) on 24 Dec 2026. */
    @Test fun theFourthSetKeepsItsFloor() {
        val r = rows("heldout4.tsv")
        val right = r.count { HudhudUtterance.read(it[2])?.kind?.name == it[0] }
        assertTrue("$right of ${r.size}", right >= r.size * 70 / 100)
    }

    /** The app's way of reading it: from a loader, once, on the first sentence; a loader that throws is silence. */
    @Test fun theFileIsReadOnceAndOnTheFirstSentence() {
        var reads = 0
        val bytes = file("app/src/main/assets/hudhud/kind.bin").readBytes()
        HudhudUtterance.useModel { reads++; bytes }
        assertEquals(0, reads)
        assertNotNull(HudhudUtterance.read("salam")); assertNotNull(HudhudUtterance.read("salam"))
        assertEquals(1, reads)
        HudhudUtterance.useModel { throw java.io.IOException("gone") }
        assertNull(HudhudUtterance.read("salam")); assertNull(HudhudUtterance.read("salam"))
    }

    @Test fun nobodyInTheBookCanChangeAKind() {
        // The stage has no way to be given a book: the name is an unknown word, whoever it is.
        for ((a, b) in listOf("Zarmina ko 500 diye" to "Qutbuddin ko 500 diye", "Zarmina ka hisaab batao" to "Qutbuddin ka hisaab batao"))
            assertEquals(HudhudUtterance.read(a), HudhudUtterance.read(b))
    }

    @Test fun oneSentenceIsOneKindInThreeScripts() {
        for (same in listOf(
            listOf("yaar thak gaya hoon", "یار تھک گیا ہوں", "यार थक गया हूँ") to Kind.SOCIAL,
            listOf("mujhe samajh nahi aa rahi", "مجھے سمجھ نہیں آ رہی", "मुझे समझ नहीं आ रही") to Kind.HOWTO,
            listOf("Zarmina ko 500 diye", "زرمینہ کو 500 دیے", "ज़रमीना को 500 दिए") to Kind.ENTRY
        )) for (s in same.first) assertEquals(s, same.second, HudhudUtterance.read(s)?.kind)
    }

    @Test fun aMissingOrBrokenFileIsSilence() {
        HudhudUtterance.useModel(null as ByteArray?); assertNull(HudhudUtterance.read("salam"))
        HudhudUtterance.useModel(byteArrayOf(1, 2, 3)); assertNull(HudhudUtterance.read("salam"))
        HudhudUtterance.useModel(file("app/src/main/assets/hudhud/kind.bin").readBytes().copyOf(9000)); assertNull(HudhudUtterance.read("salam"))
        load(); assertNotNull(HudhudUtterance.read("salam")); assertNull(HudhudUtterance.read("  ")); assertNull(HudhudUtterance.read("?!"))
    }

    @Test fun aNameOpensOnlyFromItsPlace() {
        fun ws(s: String) = VoiceQuestion.normalise(s).split(' ')
        // "Umeed hai": a word. "Umeed ka hisaab": a man. "Umeed" alone: a man, when it is no sound-alike.
        assertFalse(HudhudUtterance.mayOpenName(Kind.FIGURE, ws("umeed hai kal acha hoga"), 0, 1, whole = false))
        assertTrue(HudhudUtterance.mayOpenName(Kind.FIGURE, ws("umeed ka hisaab"), 0, 1, whole = false))
        assertTrue(HudhudUtterance.mayOpenName(Kind.INCOMPLETE, ws("umeed"), 0, 1, whole = false))
        assertFalse(HudhudUtterance.mayOpenName(Kind.INCOMPLETE, ws("umeed"), 0, 1, whole = false, bySound = true))
        assertTrue(HudhudUtterance.mayOpenName(Kind.FIGURE, ws("batao khush muhammad"), 1, 3, whole = true))
        // In talk only a whole name with its case mark.
        assertFalse(HudhudUtterance.mayOpenName(Kind.SOCIAL, ws("khush hoon aaj"), 0, 1, whole = false))
        assertFalse(HudhudUtterance.mayOpenName(Kind.SOCIAL, ws("salam dost muhammad"), 1, 3, whole = true))
        assertTrue(HudhudUtterance.mayOpenName(Kind.SOCIAL, ws("dost muhammad ka batao"), 0, 2, whole = true))
        assertTrue(HudhudUtterance.mayOpenName(Kind.ENTRY, ws("راشد کو 500 دیے"), 0, 1, whole = false))
    }
}
