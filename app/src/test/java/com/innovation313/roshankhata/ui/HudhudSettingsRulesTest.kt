package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.ui.HudhudSettingsRules.Button
import com.innovation313.roshankhata.ui.HudhudSettingsRules.Ears
import com.innovation313.roshankhata.ui.HudhudSettingsRules.Line
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Hudhud's settings page decides (23 Dec 2026, BC-2720 on): run without a phone. */
class HudhudSettingsRulesTest {

    private val online = setOf(Line.ALLOW_BOX, Line.ONLINE, Line.ONLINE_PACK)

    @Test fun `until the owner says yes to Google, no state of the phone names the internet or the search box`() {
        for (mode in listOf(ListenChoice.Mode.UNDECIDED, ListenChoice.Mode.PHONE)) for (ears in Ears.values()) for (asked in listOf(true, false)) {
            assertFalse("$mode $ears", HudhudSettingsRules.listening(ears, mode, asked).line in online)
        }
    }

    @Test fun `only on this phone, without the language on it, says so`() {
        assertEquals(Line.LOCAL_NONE, HudhudSettingsRules.listening(Ears.NONE_HERE, ListenChoice.Mode.PHONE).line)
        assertEquals(Line.ONLINE, HudhudSettingsRules.listening(Ears.NONE_HERE, ListenChoice.Mode.ONLINE).line)
        assertEquals(Line.LOCAL_TRY, HudhudSettingsRules.listening(Ears.CANNOT_SAY, ListenChoice.Mode.PHONE).line)
    }

    @Test fun `nothing chosen yet is told as a question to come, not as a microphone that does not work`() {
        assertEquals(Line.ASK_ONCE, HudhudSettingsRules.listening(Ears.NONE_HERE, ListenChoice.Mode.UNDECIDED).line)
    }

    @Test fun `the page says the voice goes to Google exactly when it does`() {
        for (mode in ListenChoice.Mode.values()) for (ears in Ears.values()) for (asked in listOf(true, false)) {
            val goes = mode == ListenChoice.Mode.ONLINE && ears in setOf(Ears.NEEDS_PACK, Ears.NONE_HERE, Ears.CANNOT_SAY)
            assertEquals("$mode $ears", goes, HudhudSettingsRules.listening(ears, mode, asked).google)
        }
    }

    @Test fun `bringing the original voice back touches the voice and nothing else he was told`() {
        for (k in listOf("voice_style", "voice_pace", "bird_calls", "voice_name_ur", "name_way_en", "pron_way_ALHAMDULILLAH_ur")) assertTrue(k, HudhudSettingsRules.isVoice(k))
        for (k in listOf("call_me", "faith_mode", "faith_offer_told", "listen_mode", "listen_local_only", "mic_denied", "hello_day", "privacy_told", "guest_less", "guest_day_MORNING")) {
            assertFalse(k, HudhudSettingsRules.isVoice(k))
        }
        // The names are the ones HudhudPrefs really keeps, every one of them on one side or the other.
        val prefs = listOf(java.io.File("src/main"), java.io.File("app/src/main")).first { it.isDirectory }
            .resolve("java/com/innovation313/roshankhata/ui/HudhudPrefs.kt").readText()
        val keys = Regex("private const val KEY_\\w+ = \"(\\w+)\"").findAll(prefs).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("voice_style", "voice_pace", "bird_calls", "voice_name_", "name_way_", "pron_way_"), keys.filter { HudhudSettingsRules.isVoice(it) }.toSet())
        // 12 since 66ed8ab14: "listen_local_only" moved to ListenChoiceStore, its only reader.
        // 14 since 31 Dec 2026: "guest_less" and "guest_day_" (how often he comes on the other screens) are not his voice.
        assertEquals("a new key: say whether it is his voice", 14, keys.size)
    }

    @Test fun `the pack is offered where the phone can have it, and not twice while it downloads`() {
        for (mode in ListenChoice.Mode.values()) {
            assertEquals(Button.DOWNLOAD, HudhudSettingsRules.listening(Ears.NEEDS_PACK, mode).button)
            val on = HudhudSettingsRules.listening(Ears.NEEDS_PACK, mode, packAsked = true)
            assertEquals(Line.PACK_STARTED, on.line)
            assertEquals(Button.NONE, on.button)
            // In: the download is over, whatever was asked.
            assertEquals(Line.READY, HudhudSettingsRules.listening(Ears.READY, mode, packAsked = true).line)
        }
    }

    @Test fun `only a phone without the permission has the allow button`() {
        for (mode in ListenChoice.Mode.values()) for (ears in Ears.values()) {
            assertEquals("$ears", ears == Ears.NO_MIC, HudhudSettingsRules.listening(ears, mode).button == Button.ALLOW)
        }
    }

    @Test fun `the voice he speaks in is always among the voices shown`() {
        val all = ('a'..'j').map { it.toString() }
        assertEquals(all.take(6), HudhudSettingsRules.shown(all, 6) { it == "b" })
        assertEquals(all.take(6), HudhudSettingsRules.shown(all, 6) { false })
        assertEquals(listOf("a", "b", "c", "d", "e", "i"), HudhudSettingsRules.shown(all, 6) { it == "i" })
        assertEquals(listOf("a"), HudhudSettingsRules.shown(listOf("a"), 6) { it == "gone" })
        assertTrue(HudhudSettingsRules.shown(emptyList<String>(), 6) { true }.isEmpty())
    }

    @Test fun `a name is one line, thirty letters at most and never half a letter`() {
        assertNull(HudhudSettingsRules.name(null, 30))
        assertNull(HudhudSettingsRules.name("  \n ", 30))
        assertEquals("Kamran Bhai", HudhudSettingsRules.name("  Kamran \n  Bhai ", 30))
        assertEquals(30, HudhudSettingsRules.name("K".repeat(80), 30)!!.length)
        // A picture letter is two chars: cut between them it would be a broken one.
        assertEquals("K".repeat(29), HudhudSettingsRules.name("K".repeat(29) + "\uD83D\uDE00", 30))
        assertEquals("کامران بھائی", HudhudSettingsRules.name("کامران بھائی", 30))
    }
}
