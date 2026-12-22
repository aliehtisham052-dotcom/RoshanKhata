package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * BC-1242 (15 Dec 2026): the chips beside a knowledge card ([AnswerKnowledge.next]) are the first three atoms that ANSWER, not the
 * answering ones among the first three. Invented example of the class: a module of six atoms whose second is RETIRED; the card for
 * its first atom must still show three chips (its next three that answer), not two.
 */
class AnswerKnowledgeBesideTest {

    private val base = HudhudKnowledgeAtoms.ALL.first { it.id == "K402" }

    private fun atom(id: String, status: KnowStatus = KnowStatus.ACTIVE) = base.copy(id = id, module = 9, status = status)

    private val module = listOf(
        atom("K901"), atom("K902", KnowStatus.RETIRED), atom("K903", KnowStatus.DRAFT), atom("K904"), atom("K905"), atom("K906"),
        atom("K907", KnowStatus.REVIEWED), atom("K908")
    )

    private fun beside(of: String) = AnswerKnowledge.beside(module.first { it.id == of }, module) { it.answers }

    @Test fun `atoms that do not answer are dropped before the three are taken`() {
        // Before the fix: K902, K903, K904 were taken, two of them dropped, and the card showed one chip.
        assertEquals(listOf("K904", "K905", "K906"), beside("K901"))
    }

    @Test fun `never more than three, never the atom itself, never an atom of another module`() {
        val other = listOf(atom("K901"), atom("K904"), atom("K905"), atom("K906"), atom("K908"), base.copy(id = "K801", module = 8))
        val got = AnswerKnowledge.beside(other.first(), other) { it.answers }
        assertEquals(listOf("K904", "K905", "K906"), got)
        assertFalse("K901" in beside("K901"))
        assertFalse("K801" in got)
    }

    @Test fun `a module with fewer than three that answer gives only those`() {
        val few = listOf(atom("K901"), atom("K902", KnowStatus.RETIRED), atom("K903"))
        assertEquals(listOf("K903"), AnswerKnowledge.beside(few.first(), few) { it.answers })
    }

    @Test fun `by default the shipped table decides, and in modules 1 to 8 all but the DRAFT answer`() {
        for (a in HudhudKnowledgeAtoms.ALL.filter { it.module != 9 }) {
            val got = AnswerKnowledge.beside(a)
            assertEquals(a.id, HudhudKnowledgeAtoms.ALL.filter { it.module == a.module && it.id != a.id }.map { it.id }.take(3), got)
        }
    }

    @Test fun `a retired atom of the shipped table is not named, and the others still are`() {
        val retired = HudhudKnowledgeAtoms.ALL.map { if (it.id == "K401") it.copy(status = KnowStatus.RETIRED) else it }
        HudhudKnowledge.withTable(retired) {
            val k402 = HudhudKnowledgeAtoms.ALL.first { it.id == "K402" }
            // Module 4 now holds K401..K413 (K5 cards): the two after K402 and the next one, K401 left out (BC-1398).
            assertEquals(listOf("K403", "K404", "K405"), AnswerKnowledge.beside(k402))
        }
    }
}
