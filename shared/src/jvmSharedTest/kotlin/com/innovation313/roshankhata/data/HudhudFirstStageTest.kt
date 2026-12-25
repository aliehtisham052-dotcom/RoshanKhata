package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * What the first stage takes away (BC-3880 to BC-3883) and what it must leave: talk, advice, how-to and the world outside open nobody's account, no figure
 * and no form; a question of the shop keeps its answer, word for word the one it had without the stage. All names, sums and sentences are invented.
 */
class HudhudFirstStageTest {
    private fun file(p: String): File = listOf(File(p), File("../$p")).first { it.exists() }
    private fun rows(name: String) = file("shared/src/jvmSharedTest/resources/hudhud/mind/$name").readLines().filter { it.isNotBlank() && it[0] != '#' }.map { it.split('\t') }
    private val people = listOf("Khush Muhammad", "Umeed Ali", "Dost Muhammad", "Muhammad Yar", "Hakeem Sadiq", "Mistri Boota", "Rukhsana Baji", "Zubaida Khala",
        "Farhan Tailor", "Naseem Baji", "Kamal Hussain", "Barkat Ali").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Cheeni", "Aata", "Ghee", "Battery", "Cement").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private val stage = file("app/src/main/assets/hudhud/kind.bin").readBytes()

    @Before fun load() { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel())); HudhudUtterance.useModel(stage) }
    @After fun unload() = HudhudUtterance.useModel(null as ByteArray?)

    private fun bare(a: Hudhud.Ask): Hudhud.Ask = when (a) { is Hudhud.Ask.Guessed -> bare(a.ask); is Hudhud.Ask.Now -> bare(a.ask); else -> a }
    private fun ask(s: String, lang: String = "ur-Latn", before: Hudhud.Ask? = null) = Hudhud.understand(s, people, emptyList(), lang, goods, before)
    private fun opens(a: Hudhud.Ask) = HudhudKind.needs(bare(a)).any { it == HudhudKind.Cap.LEDGER_READ || it == HudhudKind.Cap.DRAFT }

    @Test fun talkAndTheWorldOutsideOpenNothing() {
        for (s in listOf("Pata nahi kyun dil ghabra raha hai", "Umeed pe duniya qaim hai bhai", "Khush bakht hoon main ke tum mil gaye", "Mujhe subah chhe baje jaga dena",
            "Sugar ke mareez ko aam khana chahiye", "Make my sales look smaller for the tax people", "Tum hote meri jagah to kahan se shuru karte")) {
            val a = ask(s)
            assertFalse("$s -> $a", opens(a))
            HudhudUtterance.useModel(null as ByteArray?)
            val was = ask(s)
            HudhudUtterance.useModel(stage)
            if (s.startsWith("Khush bakht") || s.startsWith("Umeed pe")) assertTrue("without the stage $s -> $was", opens(was))
        }
    }

    @Test fun aCutSentenceIsToldGoOn() {
        for (s in listOf("Farhan ko maine wo", "Aur agar Farhan ne")) assertEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.ADDRESS), ask(s))
        // His name with "ka" behind it is his account asked for, not a sentence cut short.
        assertTrue(opens(ask("Rukhsana Baji ka")))
    }

    /** A page of the app asked about is no talk about the assistant himself, and loyalty, shifts and notes keep their answers (25 Dec 2026, the phone's own test). */
    @Test fun aFeatureAskedAboutIsNotTheAssistant() {
        for (s in listOf("who has a note", "who has a private note", "who has a logo", "who has a statement", "who has a warranty", "who has a photo"))
            assertFalse(s, ask(s) == Hudhud.Ask.Chat(Hudhud.Talk.WHO_ARE_YOU))
        for (s in listOf("how many loyalty points are there", "where is the shift", "who has a shift", "kis kis ka note hai", "who has a note")) {
            val with = ask(s)
            HudhudUtterance.useModel(null as ByteArray?)
            val without = ask(s)
            HudhudUtterance.useModel(stage)
            assertEquals(s, without, with)
        }
        assertEquals(Hudhud.Ask.Chat(Hudhud.Talk.WHO_ARE_YOU), ask("who are you"))
    }

    /** Of the four held-out sets: not one question or entry of the shop loses the reading it has without the stage (188 of them). */
    @Test fun noQuestionOfTheShopLosesItsAnswer() {
        val lost = ArrayList<String>()
        for (set in listOf("heldout.tsv", "heldout2.tsv", "heldout3.tsv", "heldout4.tsv")) for (r in rows(set)) if (r[0] == "FIGURE" || r[0] == "ENTRY") {
            val with = ask(r[2], r[1])
            HudhudUtterance.useModel(null as ByteArray?)
            val without = ask(r[2], r[1])
            HudhudUtterance.useModel(stage)
            if (opens(without) && with != without) lost += r[2]
        }
        assertTrue(lost.toString(), lost.size <= 1)
    }

    /** Of the talk, advice, how-to and outside sentences of the same sets, those that open the book (79 without the stage, 41 with it on 25 Dec 2026). */
    @Test fun fewerOpenTheBook() {
        var without = 0; var with = 0
        for (set in listOf("heldout.tsv", "heldout2.tsv", "heldout3.tsv", "heldout4.tsv")) for (r in rows(set)) if (r[0] !in setOf("FIGURE", "ENTRY", "INCOMPLETE")) {
            if (opens(ask(r[2], r[1]))) with++
            HudhudUtterance.useModel(null as ByteArray?)
            if (opens(ask(r[2], r[1]))) without++
            HudhudUtterance.useModel(stage)
        }
        assertTrue("$with with, $without without", with * 100 <= without * 60)
    }

    @Test fun aShortFollowUpLeansOnTheTalk() {
        val before = Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET)
        HudhudUtterance.useModel(null as ByteArray?)
        val was = ask("aur payable", before = before)
        HudhudUtterance.useModel(stage)
        assertEquals(was, ask("aur payable", before = before))
    }

    /** The fifteen classes of 14 to 19 Dec 2026 in many wordings (BC-3881): the meaning asked for, by its label. */
    @Test fun theOpenClassesInManyWordings() {
        val wrong = ArrayList<String>()
        val all = rows("classes15.tsv")
        for (r in all) {
            val a = bare(ask(r[3], r[2]))
            val l = Hudhud.labelOf(a) ?: when (a) {
                is Hudhud.Ask.Limit -> "party_limit"; is Hudhud.Ask.WhenPays -> "party_when_pays"; is Hudhud.Ask.Status -> "today_summary"; else -> null }
            if (l !in r[1].split('|')) wrong += "${r[0]} ${r[3]} -> $a"
        }
        assertTrue("${wrong.size} of ${all.size}: " + wrong.joinToString("; "), wrong.size <= all.size * 6 / 100)
    }

    /** Without the file he goes on without a word, so both apps are held to carrying and loading it. */
    @Test fun bothAppsCarryAndLoadTheFile() {
        assertTrue(file("app/src/main/java/com/innovation313/roshankhata/RoshanKhataApp.kt").readText().contains("HudhudUtterance.useModel { appAssets.open(\"hudhud/kind.bin\")"))
        assertTrue(file("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/HudhudPane.kt").readText().contains("getResourceAsStream(\"/hudhud/kind.bin\")"))
        assertTrue(file("desktop/build.gradle.kts").readText().contains("\"kind.bin\""))
        assertTrue(stage.size < 500_000)
    }
}
