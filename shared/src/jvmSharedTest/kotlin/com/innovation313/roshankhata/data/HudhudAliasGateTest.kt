package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The golden gate of plan section 15.5 (14 Dec 2026): the golden set reads as kept on the shipped model; a word of the language
 * offered as an alias changes one of its readings and is refused; a shop's own word changes none and is let in; and reading only
 * the rows that say the word gives the same verdict as reading them all. Invented names only.
 */
class HudhudAliasGateTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    @Test fun `the golden set is about two hundred rows, each once, and reads as kept`() {
        val rows = HudhudGolden.rows
        assertTrue("rows: ${rows.size}", rows.size in 200..260)
        assertEquals(rows.size, rows.map { it.first }.distinct().size)
        val off = rows.mapNotNull { (s, kept) ->
            val got = HudhudGolden.shown(Hudhud.understand(s, HudhudGolden.names, emptyList(), null, HudhudGolden.goods, null, emptyList()))
            if (got == kept) null else "$s\n   kept $kept\n   got  $got"
        }
        assertTrue("golden rows that read differently now (update HudhudGolden in the same commit if meant):\n" + off.joinToString("\n"), off.isEmpty())
        assertTrue(HudhudAliasGate.selfCheck().isEmpty())
    }

    @Test fun `no golden sentence says a word of the spare rows`() {
        val spare = (AliasBook.normalise(HudhudGolden.SPARE_PARTY.name) + " " + AliasBook.normalise(HudhudGolden.SPARE_GOODS.name)).split(' ').toSet()
        for ((s, _) in HudhudGolden.rows) assertTrue(s, AliasBook.normalise(s).split(' ').none { it in spare })
    }

    @Test fun `a word of the language is refused`() {
        for (w in listOf("ko", "ne", "se", "bhai", "us", "wale", "customer", "party", "aadmi", "sahab", "him", "he", "کو", "اس", "بھائی", "को", "भाई",
            "aaj ki", "bhai sahab", "ek aadmi", "my brother", "kis kis")) {
            val v = HudhudAliasGate.check(w, AliasKind.PARTY)
            assertFalse("$w was let in: $v", v.safe)
            assertTrue(w, v.changed > 0 && v.example != null)
            // Since BC-1061 a word of the language is refused before a row is read (no reading can show it: it never names a man).
            assertTrue(w, v.checked == HudhudGolden.rows.size || (v.checked == 0 && AliasBook.plainWords(AliasBook.normalise(w))))
        }
        for (w in listOf("bori", "wali bori", "maal", "stock", "rate")) assertFalse(w, HudhudAliasGate.check(w, AliasKind.GOODS).safe)
    }

    @Test fun `a shop's own word is let in`() {
        for (w in listOf("Pappu", "Guddu", "chhote wale", "doodh wala", "nukkar wali dukan", "پپو", "पप्पू", "lambu"))
            assertTrue(w, HudhudAliasGate.check(w, AliasKind.PARTY).safe)
        for (w in listOf("sunehri bori", "peeli khaad", "neela thela")) assertTrue(w, HudhudAliasGate.check(w, AliasKind.GOODS).safe)
    }

    @Test fun `reading only the rows that say the word gives the same verdict`() {
        for (w in listOf("ko", "bhai", "Pappu", "chhote wale", "aaj ki", "customer", "sale", "urea", "kamran", "saleem", "the")) {
            for (k in AliasKind.values()) {
                val all = HudhudAliasGate.check(w, k, full = true)
                val some = HudhudAliasGate.check(w, k, full = false)
                assertEquals("$w $k", all.safe, some.safe); assertEquals("$w $k", all.changed, some.changed); assertEquals("$w $k", all.example, some.example)
                assertTrue("$w $k", some.checked <= all.checked)
            }
        }
    }

    @Test fun `the gate's no keeps the word out of the list`() {
        val (list, r) = AliasBook.add(emptyList(), AliasKind.PARTY, 1L, "ek aadmi", 1L, HudhudGolden.names, HudhudGolden.goods)
        // Refused before the golden rows are read since BC-1061 (a phrase of the language's own words), or by them.
        assertTrue(r.toString(), r is AliasBook.Result.Harmful || r is AliasBook.Result.OrdinaryWord); assertTrue(list.isEmpty())
        val (kept, ok) = AliasBook.add(emptyList(), AliasKind.PARTY, 1L, "Pappu", 1L, HudhudGolden.names, HudhudGolden.goods)
        assertTrue(ok.toString(), ok is AliasBook.Result.Added); assertEquals(1, kept.size)
    }
}
