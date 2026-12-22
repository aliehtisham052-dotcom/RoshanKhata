package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plan section 15.5 (14 Dec 2026): a shop's own word the owner confirmed ("Pappu" is the customer Kamran Ali) says WHO a sentence
 * means, and nothing else. Held here: it is used only as an exact run of whole words, never a near spelling; a name the book holds
 * always wins; it never makes or changes the money of a draft; a kind that may not open a name ignores it; it asks to be confirmed
 * again after six months unused (M1-04) or when its row was renamed; the owner can clear the whole list; and with no alias given
 * every reading is the plain one. Invented names and amounts only.
 */
class HudhudAliasTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    private val book = listOf(
        Hudhud.Name(1L, "Kamran Ali"), Hudhud.Name(2L, "Bilal Ahmad"), Hudhud.Name(3L, "Saleem Raza"), Hudhud.Name(4L, "Saleem Butt"),
        Hudhud.Name(5L, "Usman Tariq")
    )
    private val goods = listOf(Hudhud.Name(11L, "Urea"), Hudhud.Name(12L, "DAP Sona"), Hudhud.Name(13L, "Potash"))

    private fun alias(said: String, target: Long, kind: AliasKind = AliasKind.PARTY, id: Long = 100L + target): Alias {
        val name = (if (kind == AliasKind.PARTY) book else goods).first { it.id == target }.name
        return Alias(id, kind, target, AliasBook.normalise(said), said, name, 0L, 0L, 0L, true)
    }

    private val pappu = alias("Pappu", 1L)

    private fun plain(s: String, names: List<Hudhud.Name> = book): Ask = Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList())
    private fun read(s: String, aliases: List<Alias>, names: List<Hudhud.Name> = book): Ask =
        Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList(), aliases)

    private fun entry(a: Ask): Ask.Entry = a as? Ask.Entry ?: throw AssertionError("not one entry: $a")

    /** Every entry a reading drafts, however deep. */
    private fun drafts(a: Ask): List<Ask.Entry> = when (a) {
        is Ask.Entry -> listOf(a)
        is Ask.Entries -> a.entries
        is Ask.DidYouMean -> a.options.flatMap { drafts(it) }
        is Ask.Guessed -> drafts(a.ask)
        is Ask.Both -> drafts(a.first) + drafts(a.second)
        else -> emptyList()
    }

    @Test fun `an alias said exactly names its man`() {
        val gave = entry(read("Pappu ko 500 diye", listOf(pappu)))
        assertEquals(listOf(1L), gave.ids); assertEquals(500.0, gave.amount, 0.0); assertTrue(gave.isGiven)
        val got = entry(read("Pappu ne 300 diye", listOf(pappu)))
        assertEquals(listOf(1L), got.ids); assertEquals(300.0, got.amount, 0.0); assertFalse(got.isGiven)
        assertEquals(Ask.Parties(listOf(1L)), read("Pappu ka balance", listOf(pappu)))
        assertEquals(Ask.Parties(listOf(1L)), read("PAPPU ka khata dikhao", listOf(pappu)))
        // "Who is Pappu": the man's details, as "Kamran Ali kaun hai" reads.
        assertEquals(Ask.Person(listOf(1L), Hudhud.Facet.DETAILS), read("Pappu kaun hai", listOf(pappu)))
        assertEquals(plain("Kamran Ali kaun hai"), read("Pappu kaun hai", listOf(pappu)))
        assertEquals(entry(plain("Kamran Ali ko 500 diye")).ids, entry(read("gave Pappu 500", listOf(pappu))).ids)
        // The recogniser's guesses, best first: the same.
        assertEquals(listOf(1L), entry(Hudhud.understand(listOf("Pappu ko 500 diye"), book, emptyList(), null, goods, null, emptyList(), listOf(pappu)).second).ids)
    }

    @Test fun `an alias of several words and of another script`() {
        val chhote = alias("chhote wale", 2L)
        assertEquals(listOf(2L), entry(read("chhote wale ko 700 diye", listOf(chhote))).ids)
        val urdu = alias("پپو", 1L)
        assertEquals(listOf(1L), entry(read("پپو کو 500 دیے", listOf(urdu))).ids)
        // The Latin alias is not the Urdu word, nor the Urdu one the Latin: exact, as kept.
        assertEquals(plain("پپو کو 500 دیے"), read("پپو کو 500 دیے", listOf(pappu)))
        assertEquals(plain("Pappu ko 500 diye"), read("Pappu ko 500 diye", listOf(urdu)))
    }

    @Test fun `a product alias names its product`() {
        val sona = alias("sunehri bori", 12L, AliasKind.GOODS)
        assertEquals(plain("DAP Sona ka rate"), read("sunehri bori ka rate", listOf(sona)))
        assertEquals(Ask.Goods(listOf(12L), Hudhud.GoodsFacet.PRICE), read("sunehri bori ka rate", listOf(sona)))
        // A product's alias never names a man, a man's never a product.
        val wrong = Alias(7L, AliasKind.GOODS, 1L, "pappu", "Pappu", "Kamran Ali", 0L, 0L, 0L, true)
        assertEquals(plain("Pappu ko 500 diye"), read("Pappu ko 500 diye", listOf(wrong)))
    }

    @Test fun `never fuzzy - a near spelling is not the alias`() {
        for (s in listOf("Pappo ko 500 diye", "Papu ko 500 diye", "Pappuu ko 500 diye", "Pappus ko 500 diye", "Pappu-wala ka balance",
            "Pappuko 500 diye", "Bappu ko 500 diye", "Pappy ka balance", "papp ka balance")) {
            assertEquals(s, plain(s), read(s, listOf(pappu)))
            assertFalse(s, HudhudAlias.said(s, listOf(pappu)))
        }
        // Half of a two-word alias is not the alias.
        val chhote = alias("chhote wale", 2L)
        for (s in listOf("chhote ko 700 diye", "wale ko 700 diye", "chhote bare wale ko 700 diye")) assertEquals(s, plain(s), read(s, listOf(chhote)))
    }

    @Test fun `a name the book holds always wins`() {
        // The book has a customer whose whole name is the word: he is the man, whatever an alias says.
        val withPappu = book + Hudhud.Name(9L, "Pappu")
        for (s in listOf("Pappu ko 500 diye", "Pappu ka balance", "Pappu ne 300 diye")) assertEquals(s, plain(s, withPappu), read(s, listOf(pappu), withPappu))
        // A name said in full beside the word is the book's reading: "Pappu Butt" is not Kamran Ali, "Saleem Raza" never Saleem Butt.
        val saleem = alias("Saleem", 4L)
        for (s in listOf("Saleem Raza ko 500 diye", "Saleem Raza ka balance", "Pappu Butt ko 500 diye", "Bilal Ahmad ko 500 diye", "Kamran Ali ka balance"))
            assertEquals(s, plain(s), read(s, listOf(pappu, saleem)))
        // A product of the book said with the word that is its name: the product.
        val urea = Alias(8L, AliasKind.PARTY, 1L, "urea", "Urea", "Kamran Ali", 0L, 0L, 0L, true)
        for (s in listOf("urea ka rate", "urea ka stock kitna hai")) assertEquals(s, plain(s), read(s, listOf(urea)))
        // And the list refuses to learn the whole of a book name at all.
        assertEquals(AliasBook.Result.BookName, AliasBook.add(emptyList(), AliasKind.PARTY, 1L, "Saleem Butt", 1L, book, goods) { _, _ -> SAFE }.second)
        assertEquals(AliasBook.Result.BookName, AliasBook.add(emptyList(), AliasKind.PARTY, 1L, "urea", 1L, book, goods) { _, _ -> SAFE }.second)
    }

    @Test fun `a word several men share chooses only among them, and only the confirmed one`() {
        val asked = plain("Saleem ko 500 diye") as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.PERSON, asked.unsure)
        val butt = alias("Saleem", 4L)
        val e = entry(read("Saleem ko 500 diye", listOf(butt)))
        assertEquals(listOf(4L), e.ids); assertEquals(500.0, e.amount, 0.0); assertTrue(e.isGiven)
        assertEquals(Ask.Parties(listOf(4L)), read("Saleem ka balance", listOf(butt)))
        // An alias for a man the word does not fit chooses nobody: the question stands.
        val kamran = alias("Saleem", 1L)
        assertEquals(asked, read("Saleem ko 500 diye", listOf(kamran)))
        // With a customer who IS "Saleem" in the book, the book decides.
        val three = book + Hudhud.Name(9L, "Saleem")
        assertEquals(plain("Saleem ko 500 diye", three), read("Saleem ko 500 diye", listOf(butt), three))
    }

    @Test fun `an alias alone never makes or changes a draft`() {
        val aliases = listOf(pappu)
        // No amount, no verb: nobody's entry.
        for (s in listOf("Pappu", "Pappu ka balance", "Pappu ka number", "Pappu kab paise dega", "Pappu ne kal kitna diya"))
            assertTrue(s, drafts(read(s, aliases)).isEmpty())
        // What is drafted is what was drafted without it, man aside.
        for (s in listOf("Pappu ko 500 diye", "Pappu ne 300 diye", "Pappu se 200 liye", "Pappu ko kal 400 diye", "Pappu ko 2 bori urea di",
            "gave Pappu 500", "Pappu paid 300", "Pappu ko 500 dene hain", "Pappu ko 500 diye the wapas kar diye", "Pappu ko 500,600 diye",
            "Pappu ko 500 diye aur Bilal Ahmad se 300 liye", "maine Pappu ko 500 diye Bilal Ahmad ne 300 diye")) {
            val with = drafts(read(s, aliases)).map { it.copy(ids = emptyList(), nameWords = emptyList()) }.toSet()
            val without = drafts(plain(s)).map { it.copy(ids = emptyList(), nameWords = emptyList()) }.toSet()
            assertEquals(s, without, with)
        }
        // A row whose book name carries a figure is never put into a sentence: no money from a name.
        val shop = book + Hudhud.Name(9L, "Gali 500 Store")
        val gali = Alias(9L, AliasKind.PARTY, 9L, "nukkar", "nukkar", "Gali 500 Store", 0L, 0L, 0L, true)
        for (s in listOf("nukkar ko diye", "nukkar ka balance", "nukkar ko 300 diye")) assertEquals(s, plain(s, shop), read(s, listOf(gali), shop))
    }

    @Test fun `a kind that may not open a name ignores an alias`() {
        val aliases = listOf(pappu, alias("munafa wala", 2L), alias("sunehri bori", 12L, AliasKind.GOODS))
        for (s in listOf("Pappu ka matlab kya hai", "Pappu kya hota hai", "what does Pappu mean", "munafa wala kya hota hai",
            "sunehri bori ka matlab kya hai", "Pappu mausam kaisa hai", "aap Pappu ke liye kya kar sakte hain")) {
            val got = read(s, aliases)
            assertEquals(s, plain(s), got)
            assertTrue("$s opened an account: $got", !got.toString().contains("ids=[1]") && !got.toString().contains("ids=[2]") && !got.toString().contains("ids=[12]"))
        }
        // A sentence past the length guard is read no further, alias or not.
        val long = (1..70).joinToString(" ") { "Pappu" }
        assertEquals(Ask.Unknown, read(long, aliases))
    }

    @Test fun `the row must be in the book under the name confirmed`() {
        // The row left the book.
        val gone = Alias(5L, AliasKind.PARTY, 77L, "pappu", "Pappu", "Kamran Ali", 0L, 0L, 0L, true)
        assertEquals(plain("Pappu ko 500 diye"), read("Pappu ko 500 diye", listOf(gone)))
        // The id now names somebody else (another phone's book, a merge): not used.
        val moved = Alias(5L, AliasKind.PARTY, 2L, "pappu", "Pappu", "Kamran Ali", 0L, 0L, 0L, true)
        assertEquals(plain("Pappu ko 500 diye"), read("Pappu ko 500 diye", listOf(moved)))
        // Marked to be asked again: not used.
        assertEquals(plain("Pappu ko 500 diye"), read("Pappu ko 500 diye", listOf(pappu.copy(confirmed = false))))
    }

    @Test fun `two aliases in one sentence are not resolved`() {
        val guddu = alias("Guddu", 2L)
        val s = "Pappu ko 500 diye aur Guddu se 300 liye"
        assertEquals(plain(s), read(s, listOf(pappu, guddu)))
        assertEquals(plain("Pappu ne Pappu ko 500 diye"), read("Pappu ne Pappu ko 500 diye", listOf(pappu)))
        // Each alone is.
        assertEquals(listOf(2L), entry(read("Guddu se 300 liye", listOf(pappu, guddu))).ids)
    }

    @Test fun `no alias given is the plain reading, and an alias not said changes nothing`() {
        val aliases = listOf(pappu, alias("chhote wale", 2L), alias("sunehri bori", 12L, AliasKind.GOODS))
        for ((s, _) in HudhudGolden.rows) {
            val p = Hudhud.understand(s, HudhudGolden.names, emptyList(), null, HudhudGolden.goods, null, emptyList())
            assertEquals(s, p, Hudhud.understand(s, HudhudGolden.names, emptyList(), null, HudhudGolden.goods, null, emptyList(), emptyList()))
            assertFalse(s, HudhudAlias.said(s, aliases))
            assertEquals(s, p, Hudhud.understand(s, HudhudGolden.names, emptyList(), null, HudhudGolden.goods, null, emptyList(), aliases))
        }
    }

    @Test fun `used tells the screen which alias answered`() {
        val u = HudhudAlias.used("Pappu ko 500 diye", book, emptyList(), null, goods, null, emptyList(), listOf(pappu))
        assertEquals(pappu.id, u?.alias?.id); assertEquals(HudhudAlias.Mode.NAMED, u?.mode); assertEquals("Kamran Ali ko 500 diye", u?.readAs)
        val c = HudhudAlias.used("Saleem ko 500 diye", book, emptyList(), null, goods, null, emptyList(), listOf(alias("Saleem", 4L)))
        assertEquals(HudhudAlias.Mode.CHOSEN, c?.mode)
        assertNull(HudhudAlias.used("Bilal Ahmad ko 500 diye", book, emptyList(), null, goods, null, emptyList(), listOf(pappu)))
        assertNull(HudhudAlias.used("Pappu ka matlab kya hai", book, emptyList(), null, goods, null, emptyList(), listOf(pappu)))
    }

    // ---- the list's own rules ----

    private val DAY = 86_400_000L
    private val T0 = 1_800_000_000_000L

    private fun added(r: Pair<List<Alias>, AliasBook.Result>): List<Alias> { assertTrue(r.second.toString(), r.second is AliasBook.Result.Added); return r.first }

    @Test fun `an alias unused for six months asks again, and a use or a yes starts its clock again`() {
        val list = added(AliasBook.add(emptyList(), AliasKind.PARTY, 1L, "Pappu", T0, book, goods) { _, _ -> SAFE })
        val a = list.single()
        assertEquals(AliasBook.State.ACTIVE, AliasBook.stateOf(a, T0, book, goods))
        assertEquals(AliasBook.State.ACTIVE, AliasBook.stateOf(a, T0 + 182 * DAY, book, goods))
        assertEquals(AliasBook.State.UNUSED, AliasBook.stateOf(a, T0 + 183 * DAY, book, goods))
        assertTrue(AliasBook.usable(list, T0 + 183 * DAY, book, goods).isEmpty())
        assertEquals(listOf(a to AliasBook.State.UNUSED), AliasBook.due(list, T0 + 200 * DAY, book, goods))
        // The engine is given only the usable ones: the stale word names nobody.
        assertEquals(plain("Pappu ko 500 diye"), read("Pappu ko 500 diye", AliasBook.usable(list, T0 + 200 * DAY, book, goods)))
        assertEquals(listOf(1L), entry(read("Pappu ko 500 diye", AliasBook.usable(list, T0 + 100 * DAY, book, goods))).ids)
        // Used on day 100: six months count from there.
        val touched = AliasBook.touch(list, a.id, T0 + 100 * DAY)
        assertEquals(AliasBook.State.ACTIVE, AliasBook.stateOf(touched.single(), T0 + 250 * DAY, book, goods))
        assertEquals(AliasBook.State.UNUSED, AliasBook.stateOf(touched.single(), T0 + 283 * DAY, book, goods))
        // A second use the same day writes nothing.
        assertTrue(AliasBook.touch(touched, a.id, T0 + 100 * DAY + 3_600_000L) === touched)
        // Swept: marked, and a clock set back does not bring it into use.
        val swept = AliasBook.sweep(list, T0 + 200 * DAY, book, goods)
        assertFalse(swept.single().confirmed)
        assertEquals(AliasBook.State.UNCONFIRMED, AliasBook.stateOf(swept.single(), T0 + DAY, book, goods))
        assertTrue(AliasBook.usable(swept, T0 + DAY, book, goods).isEmpty())
        assertTrue(AliasBook.sweep(list, T0 + DAY, book, goods) === list)
        // The owner's yes: in use again, for six months more.
        val (again, r) = AliasBook.reconfirm(swept, a.id, T0 + 200 * DAY, book, goods)
        assertTrue(r is AliasBook.Result.Reconfirmed)
        assertEquals(AliasBook.State.ACTIVE, AliasBook.stateOf(again.single(), T0 + 382 * DAY, book, goods))
        assertEquals(AliasBook.State.UNUSED, AliasBook.stateOf(again.single(), T0 + 383 * DAY, book, goods))
    }

    @Test fun `a renamed or removed row asks again`() {
        val list = added(AliasBook.add(emptyList(), AliasKind.PARTY, 1L, "Pappu", T0, book, goods) { _, _ -> SAFE })
        val renamed = book.map { if (it.id == 1L) it.copy(name = "Rehan Javed") else it }
        assertEquals(AliasBook.State.RENAMED, AliasBook.stateOf(list.single(), T0, renamed, goods))
        assertTrue(AliasBook.usable(list, T0, renamed, goods).isEmpty())
        assertEquals(AliasBook.State.GONE, AliasBook.stateOf(list.single(), T0, book.filter { it.id != 1L }, goods))
        val (again, r) = AliasBook.reconfirm(list, list.single().id, T0 + DAY, renamed, goods)
        assertEquals("Rehan Javed", (r as AliasBook.Result.Reconfirmed).alias.targetName)
        assertEquals(AliasBook.State.ACTIVE, AliasBook.stateOf(again.single(), T0 + DAY, renamed, goods))
        assertEquals(AliasBook.Result.NoTarget, AliasBook.reconfirm(list, list.single().id, T0, book.filter { it.id != 1L }, goods).second)
    }

    @Test fun `what the list refuses`() {
        fun add(said: String, list: List<Alias> = emptyList(), target: Long = 1L) = AliasBook.add(list, AliasKind.PARTY, target, said, T0, book, goods) { _, _ -> SAFE }
        assertEquals(AliasBook.Result.Blank, add("   ").second)
        assertEquals(AliasBook.Result.Blank, add("?!").second)
        assertEquals(AliasBook.Result.TooLong, add("ek do teen chaar paanch").second)
        assertEquals(AliasBook.Result.TooLong, add("a".repeat(41)).second)
        assertEquals(AliasBook.Result.HasDigits, add("Pappu 500").second)
        assertEquals(AliasBook.Result.HasDigits, add("پپو ۵۰۰").second)
        assertEquals(AliasBook.Result.NoTarget, add("Pappu", target = 77L).second)
        for (w in listOf("ko", "bhai", "kal", "the", "balance")) assertEquals(w, AliasBook.Result.OrdinaryWord, add(w).second)
        val one = added(add("Pappu"))
        assertTrue(add("pappu", one).second is AliasBook.Result.Reconfirmed)
        assertEquals(1, add("PAPPU", one).first.size)
        assertTrue(add("Pappu", one, target = 2L).second is AliasBook.Result.Clash)
        // Full: the next is refused, nothing is dropped.
        var full: List<Alias> = emptyList()
        for (i in 0 until AliasBook.MAX_ALIASES) full = added(AliasBook.add(full, AliasKind.PARTY, 1L, "laqab" + letters(i), T0 + i, book, goods) { _, _ -> SAFE })
        assertEquals(AliasBook.MAX_ALIASES, full.size)
        val (same, r) = add("Pappu", full)
        assertEquals(AliasBook.Result.Full, r); assertTrue(same === full)
        // The golden set's no is final.
        val no = AliasBook.add(emptyList(), AliasKind.PARTY, 1L, "Pappu", T0, book, goods) { _, _ -> HudhudAliasGate.Verdict(false, 200, 3, "aaj ki sale") }
        assertEquals(AliasBook.Result.Harmful(3, 200, "aaj ki sale"), no.second); assertTrue(no.first.isEmpty())
    }

    private fun letters(i: Int): String = buildString { var n = i; do { append('a' + n % 26); n /= 26 } while (n > 0) }

    @Test fun `the list is written and read back whole, and a damaged line is skipped`() {
        var list: List<Alias> = emptyList()
        list = added(AliasBook.add(list, AliasKind.PARTY, 1L, "Pappu", T0, book, goods) { _, _ -> SAFE })
        list = added(AliasBook.add(list, AliasKind.GOODS, 12L, "sunehri | bori", T0 + 1, book, goods) { _, _ -> SAFE })
        list = added(AliasBook.add(list, AliasKind.PARTY, 2L, "چھوٹے والے", T0 + 2, book, goods) { _, _ -> SAFE })
        assertEquals(list, AliasBook.decode(AliasBook.encode(list)))
        assertEquals("sunehri bori", list[1].said)
        val text = AliasBook.encode(list)
        val damaged = text + "\nrubbish\n9|PARTY|1|0|0|0|C|Not Normal|x|Kamran Ali\n8|PARTY|1|0|0|0|C|pappu|again|Kamran Ali\n7|PARTY|1|0|0|0|X|guddu|g|Kamran Ali\n6|PARTY|1|0|0|0|C|guddu 5|g|Kamran Ali"
        assertEquals(list, AliasBook.decode(damaged))
        assertTrue(AliasBook.decode("").isEmpty())
    }

    private class Memory(var text: String = "", var broken: Boolean = false) : AliasStorage {
        override fun read(): String { if (broken) throw IllegalStateException("no disk"); return text }
        override fun write(text: String) { if (broken) throw IllegalStateException("no disk"); this.text = text }
    }

    @Test fun `the store - confirm, use, clear all, backup and a failing disk`() {
        val disk = Memory()
        val store = AliasStore(disk)
        assertTrue(store.all().isEmpty())
        // The real golden set decides here.
        val r = store.confirm(AliasKind.PARTY, 1L, "Pappu", T0, book, goods)
        assertTrue(r.toString(), r is AliasBook.Result.Added)
        assertTrue(store.confirm(AliasKind.PARTY, 2L, "ko", T0, book, goods) is AliasBook.Result.OrdinaryWord)
        assertEquals(1, store.all().size)
        assertEquals(listOf(1L), entry(read("Pappu ko 500 diye", store.usable(T0 + DAY, book, goods))).ids)
        // Six months on: out of use and marked on the disk, until he says yes.
        assertTrue(store.usable(T0 + 190 * DAY, book, goods).isEmpty())
        assertFalse(store.all().single().confirmed)
        assertEquals(AliasBook.State.UNCONFIRMED, store.due(T0 + 190 * DAY, book, goods).single().second)
        assertTrue(store.reconfirm(store.all().single().id, T0 + 190 * DAY, book, goods) is AliasBook.Result.Reconfirmed)
        assertEquals(1, store.usable(T0 + 191 * DAY, book, goods).size)
        assertTrue(store.touch(store.all().single().id, T0 + 300 * DAY))
        assertEquals(T0 + 300 * DAY, store.all().single().lastUsedAt)
        // A backup's text comes back as it went.
        val copy = requireNotNull(store.backupText())
        val other = AliasStore(Memory())
        // BC-1062: every word of it comes back to be asked again, never confirmed.
        assertTrue(other.restoreFrom(copy)); assertEquals(store.all().map { it.copy(confirmed = false) }, other.all())
        // Clear all: nothing is kept, nothing is used.
        assertTrue(store.clearAll())
        assertTrue(store.all().isEmpty()); assertEquals("", disk.text)
        assertEquals(plain("Pappu ko 500 diye"), read("Pappu ko 500 diye", store.usable(T0 + 300 * DAY, book, goods)))
        // A disk that fails never throws and never claims a change.
        val bad = AliasStore(Memory(broken = true))
        assertTrue(bad.all().isEmpty()); assertTrue(bad.usable(T0, book, goods).isEmpty())
        assertEquals(AliasBook.Result.Failed, bad.confirm(AliasKind.PARTY, 1L, "Pappu", T0, book, goods))
        assertFalse(bad.clearAll()); assertFalse(bad.delete(1L)); assertFalse(bad.touch(1L, T0)); assertNull(bad.backupText())
    }

    @Test fun `the offer after a which-man tap`() {
        val asked = plain("Saleem ko 500 diye")
        val offer = HudhudAlias.offerAfterTap(asked, 4L, book, goods, emptyList(), emptyList())
        assertEquals(HudhudAlias.Offer("saleem", AliasKind.PARTY, 4L, "Saleem Butt"), offer)
        // Confirmed (the real golden set), the same sentence drafts for him and asks nothing.
        val store = AliasStore(Memory())
        val r = store.confirm(offer!!.kind, offer.targetId, offer.said, T0, book, goods)
        assertTrue(r.toString(), r is AliasBook.Result.Added)
        assertEquals(listOf(4L), entry(read("Saleem ko 500 diye", store.usable(T0, book, goods))).ids)
        // Already kept: not offered again. A man who was not one of the choice, or a reading that asked nothing: no offer.
        assertNull(HudhudAlias.offerAfterTap(asked, 4L, book, goods, emptyList(), store.all()))
        assertNull(HudhudAlias.offerAfterTap(asked, 1L, book, goods, emptyList(), emptyList()))
        assertNull(HudhudAlias.offerAfterTap(plain("Kamran Ali ko 500 diye"), 1L, book, goods, emptyList(), emptyList()))
        assertNull(HudhudAlias.offerAfterTap(plain("Saleem ka balance"), 4L, book, goods, emptyList(), emptyList()))
        assertNotEquals(asked, read("Saleem ko 500 diye", store.usable(T0, book, goods)))
    }

    /** The repository root, found from wherever the tests run. */
    private fun repo(): java.io.File {
        var dir: java.io.File? = java.io.File("").absoluteFile
        while (dir != null) {
            if (java.io.File(dir, "settings.gradle.kts").isFile && java.io.File(dir, "app").isDirectory) return dir
            dir = dir.parentFile
        }
        throw AssertionError("repository root not found")
    }

    /**
     * The list is the owner's own, kept by the notebook's rule (BC-813): only in a copy with secrets, never kept by a helper's
     * read-only phone, deleted with its shop. Held on the source's own lines (the phone's code is not compiled here), as
     * HudhudWriteAsksTest holds the notebook's.
     */
    @Test fun `the list follows the notebook's rule in backups and is deleted with its shop`() {
        val codec = java.io.File(repo(), "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/BackupCodec.kt").readText()
        assertTrue("only a copy with secrets carries the list", "if (secrets) aliases?.let { root.put(ALIASES_KEY, it) }" in codec)
        assertTrue("a copy without the key restores nothing", "if (root.has(ALIASES_KEY) && !root.isNull(ALIASES_KEY)) root.optString(ALIASES_KEY) else null" in codec)
        val backup = java.io.File(repo(), "app/src/main/java/com/innovation313/roshankhata/data/Backup.kt").readText()
        assertTrue("the phone's export passes the list only with secrets", "aliases = if (secrets) AliasPrefs.backupText(context) else null" in backup)
        assertTrue("a helper's phone keeps no list", "if (ViewerMode.isOn(context)) null else data.hudhudAliases" in backup)
        val shops = java.io.File(repo(), "app/src/main/java/com/innovation313/roshankhata/data/Businesses.kt").readText()
        assertTrue("deleted with its shop", "context.deleteSharedPreferences(\"hudhud_aliases_b\$id\")" in shops)
        val prefs = java.io.File(repo(), "app/src/main/java/com/innovation313/roshankhata/data/AliasPrefs.kt").readText()
        assertTrue("kept per shop", "getSharedPreferences(PREFS + Businesses.suffixFor(businessId), Context.MODE_PRIVATE)" in prefs)
        // One shop for as long as the store is held (22 Dec 2026, BC-1614).
        assertTrue("val shop by lazy { Businesses.active(context.applicationContext ?: context).id }" in prefs)
    }

    private companion object {
        val SAFE = HudhudAliasGate.Verdict(true, 0, 0, null)
    }
}
