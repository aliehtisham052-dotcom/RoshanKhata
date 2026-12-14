package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.words.Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screens' reading with the shop's confirmed words (plan section 15.5, P155-1 wired 14 Dec 2026) while the owner's P155-2 is
 * not decided: BC-930 stands — two men the words fit are always asked, the confirmed man only put first; an alias is taken only
 * where it chose nobody; a shop with no list, or a sentence with no alias, reads exactly as before. Also held: the quick gate
 * gives the full gate's verdict, the store's confirm reads the gate outside its lock with the same results, and the card's words
 * after a failed or full save say so. Invented names and amounts only.
 */
class HudhudAliasReadTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    private val book = listOf(
        Hudhud.Name(1L, "Kamran Ali"), Hudhud.Name(2L, "Bilal Ahmad"), Hudhud.Name(3L, "Saleem Raza"), Hudhud.Name(4L, "Saleem Butt"),
        Hudhud.Name(5L, "Usman Tariq")
    )
    private val goods = listOf(Hudhud.Name(11L, "Urea"), Hudhud.Name(12L, "DAP Sona"))
    private val talk = HudhudDialogue.State()

    private fun alias(said: String, target: Long, kind: AliasKind = AliasKind.PARTY): Alias {
        val name = (if (kind == AliasKind.PARTY) book else goods).first { it.id == target }.name
        return Alias(100L + target, kind, target, AliasBook.normalise(said), said, name, 0L, 0L, 0L, true)
    }

    private fun read(s: String, aliases: List<Alias>, names: List<Hudhud.Name> = book, state: HudhudDialogue.State = talk) =
        HudhudAliasRead.read(listOf(s), names, emptyList(), null, goods, emptyList(), state, aliases)

    private fun plain(s: String, names: List<Hudhud.Name> = book, state: HudhudDialogue.State = talk) =
        HudhudDialogue.read(listOf(s), names, emptyList(), null, goods, emptyList(), state)

    @Test fun `no list, or no alias said, is the plain reading`() {
        for (s in listOf("Pappu ko 500 diye", "Saleem ko 500 diye", "Kamran Ali ka balance", "aaj ki sale", "Saleem ka balance")) {
            val r = read(s, emptyList())
            assertEquals(s, plain(s), r.heard to r.ask); assertNull(r.taken); assertNull(r.first)
        }
        // Words no golden sentence says (HudhudAliasTest holds that): every golden reading as it was.
        val list = listOf(alias("Pappu", 1L), alias("chhote wale", 2L), alias("sunehri bori", 12L, AliasKind.GOODS))
        for ((s, _) in HudhudGolden.rows) {
            assertFalse(s, HudhudAlias.said(s, list))
            val r = read(s, list, HudhudGolden.names)
            assertEquals(s, plain(s, HudhudGolden.names), r.heard to r.ask); assertNull(s, r.taken); assertNull(s, r.first)
        }
    }

    @Test fun `a word the book does not hold is taken as its man, and the card says so`() {
        val pappu = alias("Pappu", 1L)
        val r = read("Pappu ko 500 diye", listOf(pappu))
        val e = r.ask as Ask.Entry
        assertEquals(listOf(1L), e.ids); assertEquals(500.0, e.amount, 0.0)
        assertSame(pappu, r.taken); assertNull(r.first)
        assertEquals(Ask.Parties(listOf(1L)), read("Pappu ka balance", listOf(pappu)).ask)
        // A kind that may not open a name: plain, nothing taken.
        val m = read("Pappu ka matlab kya hai", listOf(pappu))
        assertEquals(plain("Pappu ka matlab kya hai").second, m.ask); assertNull(m.taken)
    }

    @Test fun `BC-930 stands - the which-man question is kept, the confirmed man first`() {
        val asked = plain("Saleem ko 500 diye").second as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.PERSON, asked.unsure)
        assertEquals(setOf(3L, 4L), asked.men.toSet())
        // The man the plain question lists second, confirmed: he comes first, the other after him.
        val second = asked.men[1]
        val confirmed = alias("Saleem", second)
        val r = read("Saleem ko 500 diye", listOf(confirmed))
        val q = r.ask as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.PERSON, q.unsure)
        assertEquals(listOf(second, asked.men[0]), q.men)
        // The same two entries, each for its own man: nothing drafted, nothing changed but the order.
        assertEquals(asked.options.toSet(), q.options.toSet())
        assertEquals(asked.options[1], q.options[0])
        assertEquals(asked.options[0], q.options[1])
        assertNull(r.taken); assertSame(confirmed, r.first)
        // The man already first: the question as it was, the alias still marked used.
        val already = alias("Saleem", asked.men[0])
        val r3 = read("Saleem ko 500 diye", listOf(already))
        assertEquals(asked, r3.ask); assertSame(already, r3.first)
        val butt = alias("Saleem", 4L)
        // A list of both men ("Saleem ka balance"): the plain reading, both shown.
        val bal = read("Saleem ka balance", listOf(butt))
        assertEquals(plain("Saleem ka balance").second, bal.ask); assertNull(bal.taken); assertNull(bal.first)
        // An alias for a man the word does not fit: the question as it was, nobody first.
        val wrong = read("Saleem ko 500 diye", listOf(alias("Saleem", 1L)))
        assertEquals(asked, wrong.ask); assertNull(wrong.taken); assertNull(wrong.first)
    }

    @Test fun `twins of one full name are still asked, never chosen by an alias`() {
        val twins = book + Hudhud.Name(6L, "Kamran Ali")
        val pappu = Alias(101L, AliasKind.PARTY, 1L, "pappu", "Pappu", "Kamran Ali", 0L, 0L, 0L, true)
        val r = read("Pappu ko 500 diye", listOf(pappu), twins)
        assertEquals(plain("Pappu ko 500 diye", twins).second, r.ask)
        assertNull(r.taken)
    }

    @Test fun `the reorder only touches a which-man question`() {
        val q = Ask.DidYouMean(listOf(Ask.Parties(listOf(3L)), Ask.Parties(listOf(4L))), Hudhud.Unsure.PERSON, men = listOf(3L, 4L))
        assertEquals(listOf(4L, 3L), (HudhudAliasRead.firstIn(q, 4L) as Ask.DidYouMean).men)
        assertNull(HudhudAliasRead.firstIn(q, 9L))
        assertNull(HudhudAliasRead.firstIn(q.copy(unsure = Hudhud.Unsure.SIDE), 4L))
        assertNull(HudhudAliasRead.firstIn(Ask.Parties(listOf(3L, 4L)), 4L))
    }

    @Test fun `six months on, the word said asks again with the name the book writes now`() {
        val day = 86_400_000L
        val t0 = 1_800_000_000_000L
        val list = AliasBook.add(emptyList(), AliasKind.PARTY, 1L, "Pappu", t0, book, goods) { _, _ -> SAFE }.first
        val due = AliasBook.due(list, t0 + 200 * day, book, goods)
        assertEquals(list.single() to "Kamran Ali", HudhudAliasRead.askAgain("Pappu ko 500 diye", due, book, goods))
        assertNull(HudhudAliasRead.askAgain("Bilal Ahmad ko 500 diye", due, book, goods))
        // Marked unconfirmed by the sweep: still asked.
        val swept = AliasBook.sweep(list, t0 + 200 * day, book, goods)
        assertNotNull(HudhudAliasRead.askAgain("Pappu ka balance", AliasBook.due(swept, t0 + 200 * day, book, goods), book, goods))
        // Renamed: asked with the new name.
        val renamed = book.map { if (it.id == 1L) it.copy(name = "Rehan Javed") else it }
        assertEquals("Rehan Javed", HudhudAliasRead.askAgain("Pappu ko 500 diye", AliasBook.due(list, t0, renamed, goods), renamed, goods)?.second)
        // Gone from the book, or in use: not asked.
        val gone = book.filter { it.id != 1L }
        assertNull(HudhudAliasRead.askAgain("Pappu ko 500 diye", AliasBook.due(list, t0, gone, goods), gone, goods))
        assertNull(HudhudAliasRead.askAgain("Pappu ko 500 diye", AliasBook.due(list, t0 + day, book, goods), book, goods))
    }

    @Test fun `the quick gate gives the full gate's verdict`() {
        for (w in listOf("ko", "bhai", "Pappu", "chhote wale", "aaj ki", "saleem")) {
            for (k in AliasKind.values()) {
                val full = HudhudAliasGate.check(w, k, full = true)
                val quick = HudhudAliasGate.quick(w, k)
                assertEquals("$w $k", full.safe, quick.safe); assertEquals("$w $k", full.changed, quick.changed)
            }
        }
    }

    private class Memory(var text: String = "") : AliasStorage {
        var writes = 0
        override fun read(): String = text
        override fun write(text: String) { writes++; this.text = text }
    }

    @Test fun `confirm refuses by the list's rules without reading the gate, and keeps its verdict`() {
        val disk = Memory()
        val store = AliasStore(disk)
        var gateRuns = 0
        val counting: (String, AliasKind) -> HudhudAliasGate.Verdict = { s, k -> gateRuns++; HudhudAliasGate.check(s, k) }
        assertTrue(store.confirm(AliasKind.PARTY, 1L, "ko", 1L, book, goods, gate = counting) is AliasBook.Result.OrdinaryWord)
        assertTrue(store.confirm(AliasKind.PARTY, 1L, "Saleem Butt", 1L, book, goods, gate = counting) is AliasBook.Result.BookName)
        assertEquals(0, gateRuns); assertEquals(0, disk.writes)
        assertTrue(store.confirm(AliasKind.PARTY, 1L, "Pappu", 1L, book, goods, gate = counting) is AliasBook.Result.Added)
        assertEquals(1, gateRuns); assertEquals(1, disk.writes)
        // The gate's no is kept: nothing written.
        val no = store.confirm(AliasKind.PARTY, 2L, "Guddu", 1L, book, goods) { _, _ -> HudhudAliasGate.Verdict(false, 200, 2, "aaj ki sale") }
        assertEquals(AliasBook.Result.Harmful(2, 200, "aaj ki sale"), no); assertEquals(1, disk.writes)
        // A gate that throws: failed, nothing written.
        assertEquals(AliasBook.Result.Failed, store.confirm(AliasKind.PARTY, 2L, "Guddu", 1L, book, goods) { _, _ -> throw IllegalStateException("x") })
        assertEquals(1, store.all().size)
        // The quick gate through the store: the same as the full one.
        assertTrue(store.confirm(AliasKind.PARTY, 2L, "chhote wale", 2L, book, goods, gate = HudhudAliasGate::quick) is AliasBook.Result.Added)
        assertTrue(store.confirm(AliasKind.PARTY, 2L, "bhai", 2L, book, goods, gate = HudhudAliasGate::quick) is AliasBook.Result.OrdinaryWord)
        // "A man": refused by the list's own rule since BC-1061 (an anybody-word), before the gate is read.
        assertTrue(store.confirm(AliasKind.PARTY, 2L, "ek aadmi", 2L, book, goods, gate = HudhudAliasGate::quick).let { it is AliasBook.Result.Harmful || it is AliasBook.Result.OrdinaryWord })
    }

    /** Each key and its arguments, so the card's choice of words is seen without the app's strings. */
    private object Keys : Words {
        override fun text(name: String, vararg args: Any): String = name + args.joinToString("|", "(", ")")
        override fun plural(name: String, count: Int, vararg args: Any): String = name
        override fun list(name: String): List<String> = emptyList()
    }

    @Test fun `the card's words after a save say what happened`() {
        val a = alias("Pappu", 1L)
        assertEquals("hudhud_alias_saved(Pappu|Kamran Ali)", HudhudAliasWords.result(Keys, "Pappu", "Kamran Ali", AliasBook.Result.Added(a)))
        assertEquals("hudhud_alias_failed(Pappu)", HudhudAliasWords.result(Keys, "Pappu", "Kamran Ali", AliasBook.Result.Failed))
        assertEquals("hudhud_alias_full(200)", HudhudAliasWords.result(Keys, "Pappu", "Kamran Ali", AliasBook.Result.Full))
        assertEquals("hudhud_alias_clash(Pappu|Kamran Ali)", HudhudAliasWords.result(Keys, "Pappu", "Bilal Ahmad", AliasBook.Result.Clash(a)))
        assertEquals("hudhud_alias_refused(ko)", HudhudAliasWords.result(Keys, "ko", "Kamran Ali", AliasBook.Result.OrdinaryWord))
        assertFalse(HudhudAliasWords.result(Keys, "x", "y", AliasBook.Result.Harmful(1, 2, "z")).contains("saved"))
    }

    @Test fun `the row's question - the offer after a tap, again for a due word, and what yes and no do`() {
        val day = 86_400_000L
        val t0 = 1_800_000_000_000L
        val store = AliasStore(Memory())
        val asked = plain("Saleem ko 500 diye").second
        val offer = HudhudAliasRead.cardAfter(asked to 4L, "Saleem Butt", book, goods, emptyList(), store, t0) as HudhudAliasRead.Card.Offer
        assertEquals("hudhud_alias_offer(saleem|Saleem Butt)", HudhudAliasRead.text(Keys, offer))
        // No: nothing kept.
        assertFalse(HudhudAliasRead.no(store, offer)); assertTrue(store.all().isEmpty())
        // Yes (the quick gate, as the phone runs it): kept, and said so.
        val r = HudhudAliasRead.yes(store, offer, t0, HudhudAliasGate::quick)
        assertTrue(r.toString(), r is AliasBook.Result.Added)
        assertEquals("hudhud_alias_saved(saleem|Saleem Butt)", HudhudAliasRead.yesText(Keys, offer, r))
        // Kept: not offered again; a man not in the question: no offer.
        assertNull(HudhudAliasRead.cardAfter(asked to 4L, "Saleem Butt", book, goods, emptyList(), store, t0))
        assertNull(HudhudAliasRead.cardAfter(asked to 1L, "Kamran Ali", book, goods, emptyList(), store, t0))
        // A sentence while the word is in use: no question.
        assertNull(HudhudAliasRead.cardAfter(null, "Saleem ko 500 diye", book, goods, emptyList(), store, t0 + day))
        // Six months on: asked again; yes puts it back in use.
        val again = HudhudAliasRead.cardAfter(null, "Saleem ko 500 diye", book, goods, emptyList(), store, t0 + 200 * day) as HudhudAliasRead.Card.Again
        assertEquals("hudhud_alias_reconfirm(saleem|Saleem Butt)", HudhudAliasRead.text(Keys, again))
        assertTrue(HudhudAliasRead.yes(store, again, t0 + 200 * day) is AliasBook.Result.Reconfirmed)
        assertNull(HudhudAliasRead.cardAfter(null, "Saleem ko 500 diye", book, goods, emptyList(), store, t0 + 201 * day))
        // Asked again later and answered no: the word is deleted.
        val later = HudhudAliasRead.cardAfter(null, "Saleem ka balance", book, goods, emptyList(), store, t0 + 500 * day) as HudhudAliasRead.Card.Again
        assertTrue(HudhudAliasRead.no(store, later)); assertTrue(store.all().isEmpty())
    }

    private companion object {
        val SAFE = HudhudAliasGate.Verdict(true, 0, 0, null)
    }
}
