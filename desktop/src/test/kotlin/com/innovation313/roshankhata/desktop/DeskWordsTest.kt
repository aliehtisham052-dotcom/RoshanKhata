package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.PaymentRadar
import com.innovation313.roshankhata.data.ReminderLadder
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * The computer's own words for the words it shares with the phone (17 Nov 2026, [DeskWords]): Hudhud's answers and the
 * Radar's reasons named "this phone" on the computer. A twin is picked by its name alone, so each must take the same
 * arguments as the word it stands for — in every language — or a formatted answer would fail on the computer only.
 */
class DeskWordsTest {

    private val languages = listOf("en", "ur", "ur-Latn", "sd", "ar", "fa", "hi", "bn", "in")

    /** The twins this change added: shared words that said "this phone" (or "a counter phone") on the computer. */
    private val added = listOf(
        "hudhud_privacy_once", "hudhud_hello", "hudhud_chat_who", "hudhud_chat_bye", "hudhud_about_app",
        "hudhud_about_privacy", "hudhud_counted_since", "radar_private", "hudhud_limit_manager", "hudhud_limit_owner",
        "hudhud_about_languages"
    )

    private fun placeholders(s: String): List<String> =
        Regex("%(\\d+\\$)?[sdf]").findAll(s).map { it.value }.sorted().toList()

    @Test
    fun `every twin takes the same arguments as its word, in all nine languages`() {
        for (tag in languages) {
            val words = desktopWords(Locale.forLanguageTag(tag))
            val names = words.names()
            val twins = names.filter { it.endsWith(DeskWords.PC) && it.removeSuffix(DeskWords.PC) in names }
            assertTrue("$tag: the twins are read", twins.size >= added.size)
            for (twin in twins) {
                val base = twin.removeSuffix(DeskWords.PC)
                assertEquals("$tag $twin", placeholders(words.textRaw(base)), placeholders(words.textRaw(twin)))
            }
        }
    }

    @Test
    fun `each added twin is in all nine languages and in the computer's words`() {
        for (tag in languages) {
            val names = desktopWords(Locale.forLanguageTag(tag)).names()
            for (k in added) assertTrue("$tag has ${k}_pc", (k + DeskWords.PC) in names)
        }
        val en = desktopWords(Locale.US)
        for (k in added) {
            val text = en.textRaw(k + DeskWords.PC)
            assertFalse("$k: $text", text.contains("phone", ignoreCase = true))
        }
    }

    @Test
    fun `a word with a twin says the twin, any other word is as it was`() {
        val en = desktopWords(Locale.US)
        val desk = DeskWords.of(en)
        assertEquals(en.text(W.hudhud_privacy_once_pc), desk.text(W.hudhud_privacy_once))
        assertEquals(en.text(W.hudhud_counted_since_pc, "1 Nov"), desk.text(W.hudhud_counted_since, "1 Nov"))
        // A twin asked for by its own name is not looked for again ("_pc_pc").
        assertEquals(en.text(W.hudhud_intro_pc), desk.text(W.hudhud_intro_pc))
        // A word with no twin, a plural and a list pass through untouched.
        assertEquals(en.text(W.radar_title), desk.text(W.radar_title))
        assertSame(desk, DeskWords.of(desk))
        // Words that are not the strings files (a test's stand-in) are handed back as they are.
        val stub = object : Words {
            override fun text(name: String, vararg args: Any) = name
            override fun plural(name: String, count: Int, vararg args: Any) = name
            override fun list(name: String) = listOf(name)
        }
        assertSame(stub, DeskWords.of(stub))
    }

    @Test
    fun `the Radar dialog and Hudhud say the reasons by one rule, on this computer`() {
        // One text for both (17 Nov 2026: two copies). The lines as the dialog always said them, the last now the computer's.
        val desk = DeskWords.of(desktopWords(Locale.US))
        val r = PaymentRadar.Reading(
            light = PaymentRadar.Light.AMBER, repaid = 5, typicalDays = 12, shopDays = 1, oldestOpenDays = 40, payDay = 5,
            nextFrom = null, nextTo = null, promiseOverdue = false, balance = 100.0, behindHabit = true,
            promisesKept = 1, promisesBroken = 2
        )
        val text = radarReasonsText(desk, r, null, ReminderLadder.PLAIN)
        assertEquals(
            listOf(
                "• Often pays late",
                "• Usually pays back in 12 days",
                "• Your customers usually take 1 day",
                "• Oldest unpaid amount has waited 40 days",
                "• Usually pays around day 5 of the month",
                "• " + desktopWords(Locale.US).text(W.radar_behind),
                "• Promises kept: 1 of 3",
                "• Reminder that worked last: Plain",
                "",
                desktopWords(Locale.US).text(W.radar_private_pc)
            ),
            text.split("\n")
        )
    }

    @Test
    fun `the computer's own pages name the computer's words`() {
        // 22 Dec 2026, the audit: Help sent the owner to "the home screen", the report said "saved on your phone".
        val rel = "src/main/kotlin/com/innovation313/roshankhata/desktop"
        val dir = listOf(java.io.File(rel), java.io.File("desktop/$rel")).first { it.isDirectory }
        val pages = mapOf(
            "HelpPane.kt" to "faq_a_delete", "ReportProblem.kt" to "report_crash_included", "LiveDesk.kt" to "live_title",
            "BackupLock.kt" to "backup_prot_explain", "ShopDetailsPane.kt" to "bp_qr_help"
        )
        for ((page, key) in pages) {
            val src = dir.resolve(page).readText()
            assertTrue("$page: W.${key}_pc", src.contains("W.${key}_pc"))
            assertFalse("$page still says the phone's $key", Regex("""W\.$key\b(?!_)""").containsMatchIn(src))
        }
    }

    /** BC-2590: he has no settings page here, no voice and no morning greeting; what he says of them must be true on a computer. */
    @Test
    fun `Hudhud sends nobody to a settings page the computer does not have`() {
        val en = desktopWords(Locale.US)
        val desk = DeskWords.of(en) as DeskWords
        for (k in listOf(W.hudhud_owner_unnamed, W.hudhud_owner_named, W.hudhud_about_set_voice, W.hudhud_faith_offer, W.hudhud_page_greeting, W.hudhud_can_look, W.hudhud_faith_device)) {
            val said = en.textRaw(desk.own(k))
            assertTrue("$k has the computer's words", desk.own(k).endsWith(DeskWords.PC))
            assertFalse("$k: $said", Regex("my (voice )?settings|Hudhud's settings|this phone", RegexOption.IGNORE_CASE).containsMatchIn(said))
        }
        assertTrue("where the name is changed, as it works here", desk.text(W.hudhud_owner_named, "Test Name").contains("my name is"))
        // The box he is sent to is there under its own name, in every language.
        for (tag in languages) desktopWords(Locale.forLanguageTag(tag)).let { w ->
            assertTrue(tag, w.textRaw(W.hudhud_faith_offer_pc).contains(w.textRaw(W.hudhud_faith_mode_title)))
        }
        assertFalse("the long text is gone here too", DeskSource.of("HudhudPane.kt").contains("hudhud_faith_mode_help"))
    }

    /** BC-2581: `word()` does not look for a twin, so a page that names the phone's word shows it. Six places did, with the twin written. */
    @Test
    fun `no page names a word that has the computer's own twin`() {
        // Read through DeskWords, which takes the twin by itself.
        val throughDesk = setOf("HudhudPane.kt: hudhud_privacy_once", "Radar.kt: radar_private")
        val twins = desktopWords(Locale.US).names().filter { it.endsWith(DeskWords.PC) }.map { it.removeSuffix(DeskWords.PC) }.toSet()
        val dir = java.io.File(DeskSource.module, "src/main/kotlin")
        val found = dir.walkTopDown().filter { it.name.endsWith(".kt") }.flatMap { f ->
            Regex("""\bW\.(\w+)""").findAll(f.readText()).map { it.groupValues[1] }.filter { it in twins }.map { f.name + ": " + it }
        }.toSet()
        assertEquals(emptySet<String>(), found - throughDesk)
        assertEquals("the switch's own page names the twin", 1, Regex("""W\.radar_private\b""").findAll(DeskSource.of("Radar.kt")).count())
    }
}
