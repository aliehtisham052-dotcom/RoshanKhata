package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudEntities.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-941 (14 Dec 2026, from docs/seed-instability-14dec2026.md): eleven rows got the wrong money side under a single learnt seed because the
 * RULES had no side word ("milne", "chukana", "dabaya hua", Arabic "علي من ديون", Bengali "পড়ে আছে", Indonesian "catat utang … untuk"), so the
 * learnt sense decided and a shuffle could turn it. Each class is held three ways: the rules say a side ([VoiceQuestion.sideSaid]),
 * the shipped sense reads it, and single learnt seeds read it too (the seeds that gave the most wrong sides). Controls prove the sentences
 * that read right before still read right. Invented names and amounts only.
 */
class HudhudSideWordGapsTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

    private val book = listOf("Kamran", "Ali Raza", "Bashir Ahmad", "Tariq Butt", "Naeem Khan", "Saleem Bhai", "Kamran Traders")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun carried(s: String) = HudhudEntities.of(Hudhud.understand(s, book, emptyList(), null, emptyList(), null))

    private fun sides(s: String): Set<Side> = carried(s).sides

    private val get = setOf(Side.RECEIVE)
    private val give = setOf(Side.PAY)

    private val toGet = listOf(
        "Mujhe kitne paise milne hain", "मुझे कितने पैसे मिलने हैं", "مجھے کتنے پیسے ملنے ہیں", "mujhe kitni raqam milni hai",
        "logon ne mera kitna paisa dabaya hua hai", "لوگوں نے میرا کتنا پیسہ دبایا ہوا ہے", "logon ne mera paisa dabaya hua hai",
        "বাজারে আমার কত টাকা পড়ে আছে"
    )
    private val toGive = listOf(
        "Mujhe kitna chukana hai", "main ne aage kitna chukana hai", "मुझे कितना चुकाना है", "مجھے کتنا چکانا ہے",
        "كم علي من ديون", "كم علي ديون"
    )

    @Test fun `the rules say the side of every gap sentence`() {
        for (s in toGet + toGive) assertTrue("[$s] sideSaid", VoiceQuestion.sideSaid(s))
        for (s in toGet) assertEquals("[$s]", VoiceQuestion.Kind.TO_GET, VoiceQuestion.classify(s))
        for (s in toGive) assertEquals("[$s]", VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.classify(s))
        assertEquals(VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.classify("maine Bashir Ahmad ka paisa dabaya hua hai"))
        assertTrue(VoiceQuestion.payableSaid("maine Bashir Ahmad ka paisa dabaya hua hai"))
    }

    @Test fun `the shipped sense reads each gap sentence on its side`() {
        for (s in toGet) assertEquals("[$s]", get, sides(s))
        for (s in toGive) assertEquals("[$s]", give, sides(s))
    }

    @Test fun `total baqaya is what the shop gets and baqaya is no banaya`() {
        for (s in listOf("Total baqaya batao", "Total baqaya kitna hai", "Total bakaya batao")) assertEquals("[$s]", get, sides(s))
        val bag = HudhudMind.read(listOf("total", "baqaya", "batao"))
        assertFalse("baqaya heard as MADE", bag.has(HudhudMind.C.MADE))
        assertTrue(bag.has(HudhudMind.C.PENDING))
        // Control: "banaya" itself is still "made".
        assertTrue(HudhudMind.read(listOf("bill", "banaya", "kitni", "dafa")).has(HudhudMind.C.MADE))
    }

    @Test fun `indonesian note a debt for somebody is credit the shop gave`() {
        assertEquals(setOf(Side.OUT), sides("catat utang 75000 untuk Naeem Khan"))
        assertEquals(true, VoiceEntry.parse("catat utang 75000 untuk Naeem Khan", listOf("Naeem Khan"), "id").isGiven)
        // Controls: no "untuk" or "my debt" is not forced to a side by the new shape; money got stays the shop getting.
        assertEquals(null, VoiceEntry.parse("catat utang 75000 dari Naeem Khan", listOf("Naeem Khan"), "id").isGiven)
        assertEquals(null, VoiceEntry.parse("catat utang saya 75000 untuk Naeem Khan", listOf("Naeem Khan"), "id").isGiven)
        assertEquals(setOf(Side.IN), sides("catat bayar 75000 dari Naeem Khan"))
    }

    @Test fun `sentences that read right before still read right`() {
        // To meet is no money; a person who is to receive is the shop giving; the old words keep their side.
        for (s in listOf("Kamran se milne ki umeed hai", "Kamran se milne ja raha hoon", "Kamran ko 500 milne chahiye")) {
            assertFalse("[$s] read a side: ${sides(s)}", VoiceQuestion.sideSaid(s))
            assertEquals("[$s]", emptySet<Side>(), sides(s))
        }
        // "mujhe Kamran se 500 milne hain": the shop is to get (a figure or the person), never to pay.
        assertEquals(VoiceQuestion.Kind.TO_GET, VoiceQuestion.classify("mujhe Kamran se 500 milne hain"))
        assertFalse(Side.PAY in sides("mujhe Kamran se 500 milne hain"))
        // "Kamran ko 500 chukane hain" / "mujhe Kamran Traders ko kitne paise chukane hain": the shop gives; "Tariq Butt ne ... chukane hain": he gives.
        assertEquals(VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.classify("Kamran ko 500 chukane hain"))
        assertEquals(VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.classify("mujhe Kamran Traders ko kitne paise chukane hain"))
        assertEquals(VoiceQuestion.Kind.TO_GET, VoiceQuestion.classify("Tariq Butt ne 500 chukane hain"))
        assertFalse(Side.PAY in sides("Kamran ko 500 chukane hain") && Side.RECEIVE in sides("Kamran ko 500 chukane hain"))
        // "dabaya hua": the man who holds the shop's money owes it; the shop that holds his money owes him.
        assertEquals(VoiceQuestion.Kind.TO_GET, VoiceQuestion.classify("Tariq Butt ne mera paisa dabaya hua hai"))
        assertEquals(VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.classify("maine Bashir Ahmad ka paisa dabaya hua hai"))
        assertEquals(setOf(4L), carried("Tariq Butt ne mera paisa dabaya hua hai").people)
        assertEquals(setOf(3L), carried("maine Bashir Ahmad ka paisa dabaya hua hai").people)
        // Arabic: "how much do I owe" vs "how much do the customers owe me"; Persian-less controls.
        assertEquals(get, sides("كم لي من ديون على الزبائن"))
        assertEquals(get, sides("mujhe kitne paise lene hain"))
        assertEquals(give, sides("mujhe kitne paise dene hain"))
        // "chuka diya" (paid already) is no "chukana": it keeps the person and no side word of the new list.
        assertEquals(setOf(2L), carried("Ali Raza ne kitna chuka diya").people)
        assertEquals(emptySet<Side>(), sides("Ali Raza ne kitna chuka diya"))
        // The two sentences that name no side stay without one (never forced).
        assertFalse(VoiceQuestion.sideSaid("Naqad ka total batao"))
        assertFalse(VoiceQuestion.sideSaid("Aaj ki total ada-shuda raqam batao"))
    }

    /** The seeds that gave most wrong sides on the 14 Dec probe, learnt alone: the rules must now lock each gap sentence's side. */
    @Test fun `single learnt seeds read the gap sentences on their side`() {
        val bank = HudhudModelTest.bank()
        val bad = ArrayList<String>()
        try {
            for (seed in listOf(316L, 320L, 321L, 325L, 326L, 327L)) {
                HudhudSense.use(HudhudSense.train(bank, seed))
                for (s in toGet) if (sides(s) != get) bad += "seed $seed [$s] read ${sides(s)}"
                for (s in toGive) if (sides(s) != give) bad += "seed $seed [$s] read ${sides(s)}"
                for (s in listOf("Total baqaya batao")) if (sides(s) != get) bad += "seed $seed [$s] read ${sides(s)}"
                if (sides("catat utang 75000 untuk Naeem Khan") != setOf(Side.OUT)) bad += "seed $seed catat read ${sides("catat utang 75000 untuk Naeem Khan")}"
            }
        } finally {
            HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()))
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }
}
