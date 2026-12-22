package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What a customer reads and which posters are offered follow the owner's one choice (22 Dec 2026, FAI-09, BC-2450, BC-2451). Invented names. */
class CustomerFaithTest {

    private val root = listOf(File(".."), File(".")).first { File(it, "app/src/main/java").isDirectory }
    private val locales = listOf("values", "values-b+ur+Latn", "values-ur", "values-sd", "values-ar", "values-fa", "values-hi", "values-bn", "values-in")
    private fun code(path: String) = File(root, path).readText().replace(Regex("(?s)/\\*.*?\\*/"), "").replace(Regex("//[^\n]*"), "")
    private fun text(locale: String, key: String): String {
        val all = File(root, "app/src/main/res/$locale/strings.xml").readText()
        return requireNotNull(Regex("""(?s)<string name="$key">(.*?)</string>""").find(all)) { "$locale has no $key" }.groupValues[1]
    }

    private val words = object : Words {
        override fun text(name: String, vararg args: Any) = name + args.joinToString(",", prefix = "(", postfix = ")")
        override fun plural(name: String, count: Int, vararg args: Any) = name
        override fun list(name: String) = emptyList<String>()
    }

    @Test fun `Pakistan keeps its words and posters, elsewhere they wait for the owner`() {
        for (c in ShopCountry.entries) for (m in FaithMode.entries) {
            val home = c == ShopCountry.PAKISTAN
            assertEquals("${c.name} $m words", home || m == FaithMode.FULL, CustomerFaith.words(c, m))
            assertEquals("${c.name} $m posters", home || m != FaithMode.QUIET, CustomerFaith.posters(c, m))
        }
    }

    /** The plain twins hold no word of faith in any language, and say the same things: every argument of the first is in the second. */
    @Test fun `the plain messages are plain in all nine`() {
        val faith = Regex("salaam|salam|assalam|allah|insha|namaste|السلام|الله|اللہ|شاء|नमस्ते|अल्लाह|सलाम|আল্লাহ|সালাম|ইনশা", RegexOption.IGNORE_CASE)
        val arg = Regex("%\\d+\\\$s")
        for (l in locales) for ((full, plain) in listOf("promo_message" to "promo_message_plain", "biz_card_qr_message_default" to "biz_card_qr_message_plain",
            "reminder_i_owe" to "reminder_i_owe_plain")) {
            val p = text(l, plain)
            assertFalse("$l $plain: $p", faith.containsMatchIn(p))
            assertEquals("$l $plain", arg.findAll(text(l, full)).map { it.value }.toList(), arg.findAll(p).map { it.value }.toList())
            // Farsi's "salaam" is everybody's hello there; the other Arabic-letter languages have a word of their own.
            if (l != "values-fa") assertFalse("$l $plain: $p", "سلام" in p)
        }
        // The pattern bites: what these stand in for has such words where the review found them.
        assertTrue(faith.containsMatchIn(text("values-b+ur+Latn", "promo_message")))
        assertTrue(faith.containsMatchIn(text("values-ur", "reminder_i_owe")))
    }

    @Test fun `what the shop owes is said by the choice, what it asks for never changes`() {
        assertTrue(ReminderText.body(words, "Seeds Co.", -1_200.0).startsWith("reminder_i_owe("))
        assertTrue(ReminderText.body(words, "Seeds Co.", -1_200.0, faithWords = false).startsWith("reminder_i_owe_plain("))
        assertEquals(ReminderText.body(words, "Aslam", 5_000.0), ReminderText.body(words, "Aslam", 5_000.0, faithWords = false))
    }

    /** A card saved with the app's own greeting never typed it: it follows the choice; his own words stay. */
    @Test fun `a saved default follows the choice and typed words stay`() {
        for (l in listOf("values-ur", "values-b+ur+Latn")) assertEquals("plain", CardQrMessage.shown(text(l, "biz_card_qr_message_default"), "plain"))
        assertEquals("Salaam, main Kamran hoon", CardQrMessage.shown("Salaam, main Kamran hoon", "plain"))
    }

    /** Every place that writes such a message asks the choice, on the phone and on the computer. */
    @Test fun `no screen writes a word of faith unasked`() {
        val d = "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop"
        val a = "app/src/main/java/com/innovation313/roshankhata"
        var met = 0
        for (dir in listOf(a, d, "shared/src/jvmSharedMain/kotlin")) File(root, dir).walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            val lines = code(f.relativeTo(root).path).lines()
            lines.forEachIndexed { i, line ->
                if (Regex("""\.(promo_message|biz_card_qr_message_default|reminder_i_owe)\b(?!_)""").containsMatchIn(line)) {
                    met++
                    val near = lines.subList(maxOf(0, i - 2), minOf(lines.size, i + 2)).joinToString("\n")
                    assertTrue("${f.name}: $line", Regex("customerFaithWords|DeskFaith\\.customerWords|if \\(faithWords\\)").containsMatchIn(near))
                }
            }
        }
        assertEquals("the places that write them", 5, met)
        assertTrue(code("$a/ui/Reminder.kt").contains("faithWords = HudhudPrefs.customerFaithWords(context)"))
        assertTrue(code("$d/ReminderDialog.kt").contains("faithWords = DeskFaith.customerWords"))
        assertTrue(code("$d/Main.kt").contains("DeskFaith.attach("))
    }

    /** BC-2451: the strip, the pages, the arrows and the count are one list, so a design left out of one is left out of all. */
    @Test fun `the poster screens show one list of designs`() {
        val phone = code("app/src/main/java/com/innovation313/roshankhata/PosterActivity.kt")
        assertFalse("the poster screen reads every occasion again", Regex("PosterOccasion\\.(values\\(\\)|entries)").containsMatchIn(phone))
        assertTrue(Regex("designs = PosterOccasion\\.offered\\([^\n]*faithPosters\\(this\\), occasion\\)").containsMatchIn(phone))
        // Known before the first list is built from it.
        assertTrue(phone.indexOf("designs = PosterOccasion.offered(") < phone.indexOf("        buildDesignRow()"))
        val pc = code("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/PosterPane.kt")
        assertTrue(pc.contains("PosterOccasion.offered(DeskFaith.posters, occasion)"))
        for (p in listOf("app/src/main/java/com/innovation313/roshankhata/data/Poster.kt", "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/poster/Poster.kt"))
            assertTrue(p, code(p).contains("this == EID_FITR || this == EID_ADHA || this == RAMAZAN || this == JUMMA"))
    }
}
