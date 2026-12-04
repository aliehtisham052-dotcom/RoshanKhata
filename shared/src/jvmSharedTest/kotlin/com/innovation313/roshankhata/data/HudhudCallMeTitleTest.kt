package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.AboutTopic
import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-749 (4 Dec 2026): "mujhe Bhaijaan kaho" / "call me Bhaijaan" could not set the name he is called by — "Bhaijaan" is a calling
 * word, never a name, so the call-me reader dropped it. An explicit "call me X" / "mujhe X kaho" / "mera naam X hai" now takes an
 * address title (Bhaijaan, Bhai, Sahab, Haji Sahab...) and offers it like any name (never saved here: save = false). A bare calling
 * ("Bhaijaan, kitna baqaya hai?") is still no name, and "mujhe Bhaijaan kehna, mera naam nahi lena" stays the voice settings (BC-732).
 */
class HudhudCallMeTitleTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"))
    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `an explicit call-me with a title offers the title as his name`() {
        val cases = listOf(
            "mujhe Bhaijaan kaho" to "Bhaijaan", "mujhe bhaijaan kehna" to "Bhaijaan", "call me Bhaijaan" to "Bhaijaan",
            "mujhe Haji Sahab kaho" to "Haji Sahab", "call me Sir" to "Sir", "mujhe Bhai kaho" to "Bhai",
            "mujhe Ustad ji kaho" to "Ustad",
            "مجھے بھائی جان کہو" to "بھائی جان", "मुझे भाईजान कहो" to "भाईजान", "मुझे हाजी साहब कहना" to "हाजी साहब"
        )
        for ((s, name) in cases) assertEquals(s, Ask.CallMe(name, save = false), read(s))
    }

    @Test fun `the reader alone takes the title`() {
        assertEquals("Bhaijaan", Hudhud.callMeName("call me bhaijaan"))
        assertEquals("Haji Sahab", Hudhud.callMeName("mujhe haji sahab bulao"))
        assertEquals("Ali Bhai", Hudhud.callMeName("mujhe Ali bhai kaho"))
    }

    @Test fun `a bare calling is never a name`() {
        for (s in listOf("Bhaijaan, kitna baqaya hai?", "Bhaijaan kitna baqaya hai", "bhai jaan Ali Raza ka khata", "भाईजान कितना बकाया है",
            "Sahab ji aaj ki sale batao")) {
            assertNull(s, Hudhud.callMeName(s))
            assertFalse(s, read(s) is Ask.CallMe)
        }
        // "Mujhe Bhaijaan ne bulaya": somebody called him, he set nothing.
        assertNull(Hudhud.callMeName("mujhe Bhaijaan ne bulaya"))
    }

    @Test fun `don't use my name stays the voice settings`() {
        for (s in listOf("mujhe bhaijaan kehna mera naam nahi lena", "mujhe Bhaijaan kehna, mera naam nahi lena", "मुझे भाईजान कहना मेरा नाम नहीं लेना",
            "مجھے بھائی جان کہنا میرا نام نہیں لینا"))
            assertEquals(s, Ask.About(AboutTopic.SETTING_VOICE), read(s))
    }

    @Test fun `a plain name still works and nothing is saved`() {
        assertEquals(Ask.CallMe("Imran", save = false), read("mera naam Imran hai"))
        val a = read("call me Bhaijaan")
        assertTrue(a is Ask.CallMe && !a.save)
    }
}
