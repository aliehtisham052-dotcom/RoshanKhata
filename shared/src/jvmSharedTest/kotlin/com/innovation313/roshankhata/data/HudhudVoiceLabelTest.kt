package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudVoiceLabel.Grade
import com.innovation313.roshankhata.data.HudhudVoiceLabel.Told
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Hudhud's voices are told apart by what the phone says of them, and by nothing else (22 Dec 2026, MIC-13, BC-2452). */
class HudhudVoiceLabelTest {

    @Test fun `what differs is told, what is the same is not`() {
        assertEquals(listOf(Told("PK", null), Told("IN", null)), HudhudVoiceLabel.of(listOf("PK" to 400, "IN" to 400)))
        assertEquals(listOf(Told(null, Grade.HIGH), Told(null, null), Told(null, Grade.LOW)), HudhudVoiceLabel.of(listOf("PK" to 500, "PK" to 300, "PK" to 100)))
        assertEquals(listOf(Told("PK", Grade.HIGH), Told("IN", null)), HudhudVoiceLabel.of(listOf("pk" to 400, "IN" to 300)))
        // Two voices of one country and one grade: the phone tells nothing apart, so nothing is claimed.
        assertEquals(listOf(Told(null, null), Told(null, null)), HudhudVoiceLabel.of(listOf("PK" to 400, "PK" to 500)))
        assertEquals(emptyList<Told>(), HudhudVoiceLabel.of(emptyList()))
        // A voice that names no country says none, beside one that does.
        assertEquals(listOf(Told("PK", null), Told(null, null)), HudhudVoiceLabel.of(listOf("PK" to 300, "" to 300)))
    }

    /** One language is spoken or none (14 Nov 2026): the note about a voice of another language could never show, and is gone from everywhere. */
    @Test fun `no trace of a voice in another language`() {
        val root = listOf(File(".."), File(".")).first { File(it, "app/src/main/java").isDirectory }
        val ui = File(root, "app/src/main/java/com/innovation313/roshankhata/ui")
        for (f in listOf("HudhudVoice.kt", "HudhudVoiceSheet.kt", "HudhudSheet.kt")) {
            val t = File(ui, f).readText()
            assertFalse(f, "hudhud_voice_fallback" in t || "plan.fallback" in t || "fallbackNote" in t)
        }
        File(root, "app/src/main/res").listFiles { d -> d.name.startsWith("values") && File(d, "strings.xml").isFile }!!.forEach {
            assertFalse(it.name, "hudhud_voice_fallback" in File(it, "strings.xml").readText())
        }
        assertTrue(File(ui, "HudhudVoiceSheet.kt").readText().contains("HudhudVoiceLabel.of(shown.map { it.country to it.quality })"))
    }
}
