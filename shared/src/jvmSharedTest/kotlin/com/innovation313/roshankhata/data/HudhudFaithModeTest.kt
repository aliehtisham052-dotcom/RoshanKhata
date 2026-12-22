package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Faith content is asked for, never imposed (22 Dec 2026, BC-1589..BC-1592): the mode, the greeting's table, and where the choice is kept. */
class HudhudFaithModeTest {

    @Test fun `a device that never chose is quiet, and only full speaks as a believer`() {
        for (k in listOf(null, "", "quiet", "YES", "REVEALED ")) assertEquals("[$k]", FaithMode.QUIET, FaithMode.of(k))
        for (m in FaithMode.entries) assertEquals(m, FaithMode.of(m.name))
        assertEquals(listOf(false, true, true), FaithMode.entries.map { it.showsPersonal })
        assertEquals(listOf(false, false, true), FaithMode.entries.map { it.devotional })
    }

    @Test fun `every country by every mode and hour`() {
        for (c in ShopCountry.entries) for (m in FaithMode.entries) for (h in 0..23) {
            val want = when {
                c == ShopCountry.PAKISTAN || m == FaithMode.FULL -> Hudhud.Greeting.SALAAM
                h in 4..11 -> Hudhud.Greeting.MORNING
                h in 12..16 -> Hudhud.Greeting.AFTERNOON
                else -> Hudhud.Greeting.EVENING
            }
            assertEquals("${c.name} $m $h", want, Hudhud.greeting(c, h, GreetingStyle.of(c, m)))
        }
    }

    /** Whichever mode: a question of faith is read the same (the mode is no part of the reader), and asking is what brings the answer. */
    @Test fun `a direct question is still a question`() {
        assertEquals(HudhudFaith.Topic.TAWHEED, HudhudFaith.read("Allah kaun hai"))
        assertEquals(HudhudFaith.Topic.HAMD, HudhudFaith.read("hamd o sana"))
        assertEquals(HudhudFaith.Topic.RISALAT, HudhudFaith.read("Nabi kareem kaun hain"))
    }

    /**
     * FaithPrefsNotInBackup: the choice lives in the phone's "hudhud" preferences and the computer's app.properties, and no code that
     * makes a backup, a sync parcel, the shop's settings or a log knows its name.
     */
    @Test fun `the choice is in no backup, no sync, no book setting and no log`() {
        val root = listOf(File(".."), File(".")).first { File(it, "app/src/main/java").isDirectory }
        val may = setOf("HudhudPrefs.kt", "AppPrefs.kt", "AnswerEnv.kt", "HudhudPhoneEnv.kt", "HudhudPane.kt", "HudhudSheet.kt", "HudhudVoiceSheet.kt",
            "HudhudFaithMode.kt", "AnswerBook.kt", "AnswerFacts.kt", "Hudhud.kt", "HudhudAvatar.kt")
        val names = Regex("\\b(FaithMode|faithMode|setFaithMode|faith_mode|faith_offer_told|faithOfferDue|faithOfferTold|hudhud_faith_mode_choice)\\b")
        var read = 0
        for (dir in listOf("app/src/main/java", "shared/src/jvmSharedMain", "shared/src/androidMain", "shared/src/desktopMain", "desktop/src/main")) {
            val base = File(root, dir)
            if (!base.isDirectory) continue
            base.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.forEach { f ->
                read++
                if (f.name !in may) assertFalse("${f.name} knows the faith choice", names.containsMatchIn(f.readText()))
            }
        }
        assertTrue("only $read files read: the folders moved", read > 300)
    }
}
