package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Assert.fail

/**
 * The knowledge atoms' lifecycle (Marhala 5, step 2; plan gate "only an ACTIVE card answers; every card has its source"; BC-1240):
 * DRAFT, REVIEWED, ACTIVE, RETIRED. The step is behaviour-preserving: today's 30 cards are all ACTIVE and each answers its own
 * question exactly as before; a card that is not ACTIVE never answers, however the question is asked. The checker's own failures
 * (no source, no status, ACTIVE with reviewed_by pending) are proven by `check_knowledge_atoms.py --self-test` in Strings CI.
 * Names and figures are invented.
 */
class HudhudKnowledgeLifecycleTest {

    /** One question for each atom, the sentence its own test reads as that atom (the 10 of modules 1-2, then the 20 of 3-8). */
    private val own: Map<String, String> = linkedMapOf(
        "K101" to "what does accounts receivable mean", "K102" to "apa itu utang usaha", "K103" to "net balance kya hota hai",
        "K104" to "what does credit concentration mean", "K201" to "margin kya hota hai", "K202" to "markup kya hai",
        "K203" to "margin aur markup mein farq", "K204" to "what is contribution margin", "K205" to "break-even kaise nikalein",
        "K206" to "discount aur markup mein farq",
        "K301" to "cash aur munafa mein farq", "K302" to "cash cycle kya hota hai", "K303" to "udhaar sale kya hoti hai",
        "K401" to "stock cover kya hota hai", "K402" to "reorder point kya hai", "K403" to "dead stock kya hota hai",
        "K404" to "fefo kya hai", "K501" to "credit limit kya hoti hai", "K502" to "ageing kya hoti hai",
        "K503" to "reminder ka lehja kaisa hona chahiye", "K504" to "qarz e hasna kya hota hai", "K601" to "sales tax kya hai",
        "K602" to "withholding tax kya hota hai", "K603" to "tax inclusive ka matlab", "K701" to "nisab kya hota hai",
        "K702" to "qarz e hasna par zakat", "K703" to "doubtful udhaar par zakat", "K801" to "unit price kya hota hai",
        "K802" to "batch number kya hota hai", "K803" to "price list kya hoti hai"
    )

    /** The 30 cards of 14 Dec 2026; the 60 K5 cards of 16 Dec 2026 have their own test ([HudhudKnowledgeK5Test]). */
    private val first30 get() = HudhudKnowledgeAtoms.ALL.filter { it.id in own.keys }

    private val worked = "800 ki cheez 1000 mein bechi margin kitna"
    private val review = "claude-review 14 Dec 2026 (sources checked)"
    private val scholar = setOf("K504", "K701", "K702", "K703", "K803")
    private val reworded = setOf("K104", "K502", "K601", "K703", "K803")

    private fun withStatus(id: String, status: KnowStatus) =
        HudhudKnowledgeAtoms.ALL.map { if (it.id == id) it.copy(status = status) else it }

    // ------------------------------------------------------------------------------------------------ today's 30, unchanged

    @Test fun `today's 30 cards are ACTIVE, checked by the review of 14 Dec, none verified by a person`() {
        assertEquals(30, first30.size)
        for (a in first30) {
            assertEquals(a.id, KnowStatus.ACTIVE, a.status)
            assertEquals(a.id, review, a.reviewedBy)
            assertEquals(a.id, "2026-12-14", a.reviewDate)
            assertTrue(a.id, a.aiReviewed)
            // An AI's checked-sources note never turns "general guidance" into "verified": the card is as it was.
            assertFalse(a.id, a.reviewed)
            assertEquals(a.id, KnowKind.GENERAL_GUIDANCE, a.kind)
            assertTrue(a.id, a.sources.isNotEmpty() && a.sources.size == a.tiers.size)
        }
    }

    @Test fun `the five scholar flags stay on their cards and the five reworded cards are among the active`() {
        assertEquals(scholar, HudhudKnowledgeAtoms.ALL.filter { it.flag == "scholar" }.map { it.id }.toSet())
        assertTrue(first30.filter { it.flag != "scholar" }.all { it.flag == null })
        for (id in reworded) assertEquals(id, KnowStatus.ACTIVE, HudhudKnowledge.atom(id)?.status)
    }

    @Test fun `every active card answers its own question exactly as before`() {
        assertEquals(own.keys, first30.map { it.id }.toSet())
        for ((id, said) in own) {
            assertEquals("$id: $said", Hudhud.Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = id), HudhudKnowledge.read(said))
        }
        assertEquals(KnowKind.CALCULATED, HudhudKnowledge.read(worked)?.kind)
    }

    @Test fun `an atom of the shipped table is reachable by id when ACTIVE`() {
        for (id in own.keys) assertNotNull(id, HudhudKnowledge.atom(id))
        assertNull(HudhudKnowledge.atom(null))
        assertNull(HudhudKnowledge.atom("K999"))
    }

    // ------------------------------------------------------------------------------------------------ only ACTIVE answers

    @Test fun `a DRAFT, REVIEWED or RETIRED card never answers its question, and the others still do`() {
        for (status in listOf(KnowStatus.DRAFT, KnowStatus.REVIEWED, KnowStatus.RETIRED)) {
            assertFalse(status.name, status.answers)
            for ((id, said) in own) {
                HudhudKnowledge.withTable(withStatus(id, status)) {
                    assertNull("$id as $status is no atom", HudhudKnowledge.atom(id))
                    // Its own words are not told; the app's own card of the same figure may be (K103 asleep: "net balance kya hota hai" is K901).
                    val got = HudhudKnowledge.read(said)?.atom
                    assertTrue("$id as $status must not answer: $said -> $got", got == null || got != id && got.startsWith("K9"))
                    // The rest of the table is untouched: another card still answers its own question.
                    val other = own.entries.first { it.key != id && it.key[1] != id[1] }
                    assertEquals("${other.key} while $id is $status", other.key, HudhudKnowledge.read(other.value)?.atom)
                }
            }
        }
        assertTrue(KnowStatus.ACTIVE.answers)
    }

    @Test fun `a card that is not ACTIVE answers in no language and by no cue`() {
        // K201 rests on the pair and the single cue alike: in each wording the reading is the same null, never a neighbour's card.
        for (said in listOf("margin kya hota hai", "what does margin mean", "مارجن کیا ہوتا ہے", "मार्जिन क्या होता है", "apa itu margin")) {
            assertEquals(said, "K201", HudhudKnowledge.read(said)?.atom)
            HudhudKnowledge.withTable(withStatus("K201", KnowStatus.DRAFT)) { assertNull(said, HudhudKnowledge.read(said)) }
        }
        // A pair that names one atom (K203, K303, K404): the atom is withdrawn, the pair says nothing.
        for ((id, said) in listOf("K203" to "margin aur markup mein farq", "K303" to "udhaar sale kya hoti hai", "K404" to "fifo aur fefo mein farq")) {
            assertEquals(said, id, HudhudKnowledge.read(said)?.atom)
            HudhudKnowledge.withTable(withStatus(id, KnowStatus.RETIRED)) { assertNull(said, HudhudKnowledge.read(said)) }
        }
    }

    @Test fun `a worked margin or markup needs its atom ACTIVE, else the sentence is read as before`() {
        assertEquals("K201", HudhudKnowledge.read(worked)?.atom)
        for (id in listOf("K201", "K202")) for (status in listOf(KnowStatus.DRAFT, KnowStatus.REVIEWED, KnowStatus.RETIRED)) {
            HudhudKnowledge.withTable(withStatus(id, status)) {
                val said = if (id == "K201") worked else "800 ki cheez 1000 mein bechi markup kitna"
                assertNull("$id $status: $said", HudhudKnowledge.read(said))
            }
        }
        // A question back (roles not said apart) holds no atom and is not held back by one.
        assertEquals(KnowKind.NEEDS_CLARIFICATION, HudhudKnowledge.read("800 aur 1000 margin kitna")?.kind)
    }

    @Test fun `the limits do not wait for a status, a refusal never reads an atom`() {
        HudhudKnowledge.withTable(HudhudKnowledgeAtoms.ALL.map { it.copy(status = KnowStatus.DRAFT) }) {
            assertEquals(KnowLimit.RULING, HudhudKnowledge.read("is sood halal hai")?.limit)
            assertNull(HudhudKnowledge.read("margin kya hota hai"))
        }
    }

    @Test fun `the table the reader uses goes back to the shipped one after a test`() {
        HudhudKnowledge.withTable(emptyList()) { assertNull(HudhudKnowledge.atom("K201")) }
        assertNotNull(HudhudKnowledge.atom("K201"))
        try {
            HudhudKnowledge.withTable(emptyList()) { throw IllegalStateException("x") }
            fail()
        } catch (e: IllegalStateException) {
            assertNotNull(HudhudKnowledge.atom("K201"))
        }
    }

    // ------------------------------------------------------------------------------------------------ the loader and the reviewer

    private fun row(status: String = "ACTIVE", reviewedBy: String = review, day: String = "2026-12-14", flag: String = "-") =
        listOf("K999", "9", "x", "t", "d", "-", "-", "-", "Src", "https://example.org/a", "2", "2026-11-26", reviewedBy, status, day, flag)
            .joinToString("\t")

    private val header = KnowledgeAtom.COLUMNS.joinToString("\t")

    @Test fun `the loader reads status, review day and flag, and refuses an unknown status`() {
        val a = KnowledgeAtom.parse(listOf(header, row(flag = "scholar"))).single()
        assertEquals(KnowStatus.ACTIVE, a.status)
        assertEquals("2026-12-14", a.reviewDate)
        assertEquals("scholar", a.flag)
        val draft = KnowledgeAtom.parse(listOf(header, row(status = "DRAFT", reviewedBy = "pending", day = "-"))).single()
        assertEquals(KnowStatus.DRAFT, draft.status)
        assertEquals("", draft.reviewDate)
        assertNull(draft.flag)
        for (bad in listOf("", "LIVE", "active")) {
            try {
                KnowledgeAtom.parse(listOf(header, row(status = bad)))
                fail("status '$bad' must be refused")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message!!, e.message!!.contains("status"))
            }
        }
    }

    @Test fun `a person's review verifies a card, an AI's and a pending one do not`() {
        val k = HudhudKnowledge.atom("K201")!!
        assertEquals(KnowKind.VERIFIED, k.copy(reviewedBy = "owner:2026-12-14").kind)
        assertEquals(KnowKind.GENERAL_GUIDANCE, k.copy(reviewedBy = review).kind)
        assertEquals(KnowKind.GENERAL_GUIDANCE, k.copy(reviewedBy = KnowledgeAtom.PENDING).kind)
    }
}
